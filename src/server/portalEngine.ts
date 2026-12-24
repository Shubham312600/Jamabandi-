import * as cheerio from 'cheerio';
import crypto from 'node:crypto';
import net from 'node:net';
import type {
  CaptchaState,
  CaptchaTokenState,
  DiagnosticStageName,
  DiscoveredMenuLink,
  FormRadioGroup,
  FormRadioOption,
  FormSelectField,
  FormSubmitButton,
  FormTextField,
  NativePortalPage,
  ParsedActionLink,
  ParsedResultTable,
  PortalErrorCode,
  PortalStatusResponse,
  ResilienceMeta,
  SelectOption,
  SessionStatus,
} from '../shared/types.ts';
import {
  APEX_PORTAL_PAIR,
  applySetCookies,
  buildCookieHeader,
  hostsSharePortalSession,
  type StoredCookie,
} from './cookieJar.ts';
import { classifyPortalError } from './diagnostics.ts';
import { InMemorySessionStore, SessionOperationLock } from './sessionStore.ts';
import {
  buildFailoverUrls,
  isRetryableHttpStatus,
  isTrafficBusyMessage,
  menuCoalescer,
  normalizeSnapshotKey,
  pageCoalescer,
  parseRetryAfterMs,
  portalCircuitBreaker,
  portalMenuSnapshotCache,
  portalPageSnapshotCache,
  runWithResilience,
  sanitizePageForSnapshotCache,
} from './resilientFetcher.ts';
import {
  extractAspNetPostBack,
  isKhasraOrRecordSelectField,
  normalizeSelectOptionValue,
} from '../utils/aspNetForm.ts';

export { hostsSharePortalSession };

const ALLOWED_PORTAL_HOSTS = new Set([
  'jamabandi.nic.in',
  'www.jamabandi.nic.in',
  'haris.jamabandi.nic.in',
  'halris.jamabandi.nic.in',
]);

export const PORTAL_HOME_URL = 'https://jamabandi.nic.in/';
export const PORTAL_NAKAL_URL = 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx';

const WARM_NAKAL_TTL_MS = 45_000;

const DESKTOP_USER_AGENT =
  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36';

const MAX_HTML_BYTES = 12 * 1024 * 1024;

export interface SessionRecord {
  id: string;
  ownerUserId: string | null;
  cookies: StoredCookie[];
  ownerTokenHash: string;
  preferredHost?: string | null;
  refreshCount: number;
  captchaState: CaptchaState;
  challengePresent: boolean;
  challengeRevision: number;
  lastRefreshedAtMillis: number;
  lastLiveSuccessAtMillis: number | null;
  lastErrorCode: PortalErrorCode | null;
  sessionStatus: SessionStatus;
  updatedAt: number;
  warmNakalPage?: { fetchedAt: number; page: NativePortalPage } | null;
  warmNakalInFlight?: Promise<NativePortalPage> | null;
  activeControllers: Set<AbortController>;
}

export interface TruthfulPortalStatus {
  implementationStatus: 'implemented' | 'partial' | 'not_implemented';
  networkStatus: 'reachable' | 'unreachable' | 'unknown';
  sessionStatus: 'active' | 'expired' | 'not_started' | 'unknown';
  captchaStatus:
    | 'not_required'
    | 'required'
    | 'user_input_required'
    | 'submitted'
    | 'accepted'
    | 'rejected'
    | 'expired'
    | 'unknown';
  lastCheckedAt: number | null;
  lastSuccessfulFetchAt: number | null;
  lastErrorCode: PortalErrorCode | null;
  sourceUrl: string | null;
  requiresManualUserAction: boolean;
}

export const UNCERTAIN_POST_MESSAGE =
  'The portal connection was interrupted. We cannot confirm whether the request was processed. Return to the portal page and check its current state before submitting again.';

export const INVALID_ACTION_SENTINEL = 'invalid:unsafe-form-action';

export class PortalErrorPageError extends Error {
  constructor(message: string, options?: { cause?: unknown }) {
    super(message, options);
    this.name = 'PortalErrorPageError';
  }
}

export class UncertainPostOutcomeError extends Error {
  constructor(message = UNCERTAIN_POST_MESSAGE, options?: { cause?: unknown }) {
    super(message, options);
    this.name = 'UncertainPostOutcomeError';
  }
}

export function isNakalPriorityUrl(rawUrl?: string | null): boolean {
  if (!rawUrl) return false;
  const lower = rawUrl.toLowerCase();
  return lower.includes('nakalrecord') || (lower.includes('nakal') && !lower.includes('verif'));
}

export function isPortalErrorUrlPath(rawUrl?: string | null): boolean {
  if (!rawUrl) return false;
  const lower = rawUrl.toLowerCase();
  return (
    lower.includes('/errorpage') ||
    lower.includes('/error.aspx') ||
    lower.includes('/customerror') ||
    lower.includes('aspxerrorpath=')
  );
}

export function isPortalErrorPage($: cheerio.CheerioAPI, currentUrl: string): boolean {
  if (isPortalErrorUrlPath(currentUrl)) return true;
  const title = $('title').text().replace(/\s+/g, ' ').trim().toLowerCase();
  if (
    title === 'error page' ||
    title.includes('error page') ||
    title.includes('runtime error') ||
    title.includes('server error') ||
    title.includes('session expired') ||
    title.includes('service unavailable') ||
    title.includes('404 - file')
  ) {
    return true;
  }
  const bodyText = ($('body').text() || '').replace(/\s+/g, ' ').trim().toLowerCase();
  const hasErrorCue =
    bodyText.includes("server error in '/' application") ||
    bodyText.includes('an error has occurred') ||
    bodyText.includes('unexpected error occurred') ||
    bodyText.includes('session has expired') ||
    bodyText.includes('customerror');
  if (!hasErrorCue && !title.includes('error')) return false;

  const hasInteractiveControls =
    $('select, input[type="submit" i], button[type="submit" i]').length > 0;
  let hasDataTable = false;
  $('table').each((_, el) => {
    const t = $(el);
    if (t.find('table, select').length === 0 && t.find('tr').length >= 2) {
      hasDataTable = true;
      return false;
    }
    return undefined;
  });
  return !hasInteractiveControls && !hasDataTable;
}

const MAX_SESSIONS = 200;
const parsedTtlMin = Number(process.env.SESSION_TTL_MINUTES);
const SESSION_TTL_MS =
  Number.isFinite(parsedTtlMin) && parsedTtlMin >= 5 && parsedTtlMin <= 1440
    ? Math.round(parsedTtlMin * 60_000)
    : 1000 * 60 * 60 * 2;

const sessions = new InMemorySessionStore<SessionRecord>(MAX_SESSIONS);
const sessionLock = new SessionOperationLock();

const SESSION_HMAC_KEY = process.env.SESSION_SECRET || crypto.randomBytes(32).toString('hex');
let lastGlobalErrorCode: PortalErrorCode | null = null;

function stageForErrorCode(code: PortalErrorCode): DiagnosticStageName {
  if (code === 'DNS_FAILURE') return 'dns';
  if (code === 'TCP_CONNECTION_FAILED') return 'tcp';
  if (code === 'TLS_HANDSHAKE_FAILED') return 'tls';
  if (code === 'REDIRECT_REJECTED') return 'redirect';
  if (
    code === 'SESSION_EXPIRED' ||
    code === 'CAPTCHA_REQUIRED' ||
    code === 'CAPTCHA_REJECTED' ||
    code === 'PORTAL_MAINTENANCE' ||
    code === 'UNSUPPORTED_PORTAL_RESPONSE'
  ) {
    return 'content';
  }
  return 'https';
}

function classifyResilientFailure(err: unknown): {
  code: PortalErrorCode;
  stage: DiagnosticStageName;
  explanation: string;
} {
  const rawMsg = err instanceof Error ? err.message : String(err ?? '');
  const isCircuitCooldown =
    /pausing briefly before retrying/i.test(rawMsg) ||
    (isTrafficBusyMessage(rawMsg) && portalCircuitBreaker.snapshot().state === 'open');
  if (
    isCircuitCooldown &&
    lastGlobalErrorCode !== null &&
    lastGlobalErrorCode !== 'INVALID_PORTAL_RESPONSE'
  ) {
    return {
      code: lastGlobalErrorCode,
      stage: stageForErrorCode(lastGlobalErrorCode),
      explanation: /pausing briefly before retrying/i.test(rawMsg)
        ? `${rawMsg} Last recorded failure: ${lastGlobalErrorCode}.`
        : classifyPortalError(err, stageForErrorCode(lastGlobalErrorCode)).explanation,
    };
  }
  const classified = classifyPortalError(err, 'https');
  return {
    code: classified.code,
    stage: classified.stage,
    explanation: classified.explanation,
  };
}

function hashOwnerToken(token: string): string {
  return crypto.createHmac('sha256', SESSION_HMAC_KEY).update(token).digest('hex');
}

function safeHashEqual(hexA: string, hexB: string): boolean {
  try {
    const a = Buffer.from(hexA, 'hex');
    const b = Buffer.from(hexB, 'hex');
    if (a.length !== b.length || a.length === 0) return false;
    return crypto.timingSafeEqual(a, b);
  } catch {
    return false;
  }
}

function isCaptchaRejectedNotice(text?: string | null): boolean {
  if (!text) return false;
  const lower = text.toLowerCase();
  return (
    lower.includes('invalid captcha') ||
    lower.includes('wrong captcha') ||
    lower.includes('incorrect captcha') ||
    lower.includes('captcha mismatch') ||
    lower.includes('captcha does not match') ||
    lower.includes('enter valid captcha') ||
    lower.includes('enter correct captcha')
  );
}

export function deriveCaptchaState(
  page: Pick<
    NativePortalPage,
    'captchaImageDataUrl' | 'captchaImageUrl' | 'captchaTextPrompt' | 'textFields' | 'tables' | 'serverNotice'
  > | null | undefined,
  options?: { hadSubmittedCaptcha?: boolean; sessionExpired?: boolean },
): CaptchaState {
  if (options?.sessionExpired) return 'expired';
  if (!page) return 'unknown';
  if (isCaptchaRejectedNotice(page.serverNotice)) return 'rejected';
  const hasCaptchaInput = page.textFields.some((f) => f.isCaptchaField);
  const hasRealChallenge = Boolean(
    (page.captchaImageDataUrl && page.captchaImageDataUrl.startsWith('data:image/')) ||
      page.captchaTextPrompt,
  );
  if (options?.hadSubmittedCaptcha && page.tables.length > 0 && !isCaptchaRejectedNotice(page.serverNotice)) {
    return 'accepted';
  }
  if (hasRealChallenge) return 'challenge_available';
  if (hasCaptchaInput) return 'user_input_required';
  return 'not_requested';
}

export function getOrCreateSession(
  sessionId?: string,
  ownerToken?: string,
  ownerUserId?: string | null,
): { id: string; session: SessionRecord; sessionToken?: string; forbidden?: boolean } {
  const now = Date.now();
  sessions.evictExpired(SESSION_TTL_MS, now);

  const cleanOwner =
    typeof ownerUserId === 'string' && ownerUserId.trim().length > 0 ? ownerUserId.trim() : null;
  const cleanId =
    sessionId && /^[a-zA-Z0-9_-]{8,64}$/.test(sessionId) ? sessionId : crypto.randomUUID();
  const existing = sessions.get(cleanId);
  if (existing) {
    // Hard cross-user boundary: a session bound to a verified user ID can NEVER be
    // read, mutated, or hijacked by a different user or anonymous caller even with a stolen token.
    if (existing.ownerUserId !== null && existing.ownerUserId !== cleanOwner) {
      return { id: cleanId, session: existing, forbidden: true };
    }
    if (existing.ownerUserId === null && cleanOwner !== null && existing.cookies.length > 0) {
      return { id: cleanId, session: existing, forbidden: true };
    }
    if (ownerToken && !safeHashEqual(existing.ownerTokenHash, hashOwnerToken(ownerToken))) {
      return { id: cleanId, session: existing, forbidden: true };
    }
    if (!ownerToken) {
      // Never allow hijacking an existing session that has active cookies without its ownership token
      if (existing.cookies.length > 0) {
        return { id: cleanId, session: existing, forbidden: true };
      }
      // Rotate a fresh ownership token only for empty, cookie-less sessions
      const freshToken = crypto.randomBytes(24).toString('base64url');
      existing.ownerTokenHash = hashOwnerToken(freshToken);
      if (existing.ownerUserId === null && cleanOwner !== null) {
        existing.ownerUserId = cleanOwner;
      }
      existing.updatedAt = now;
      return { id: cleanId, session: existing, sessionToken: freshToken };
    }
    existing.updatedAt = now;
    return { id: cleanId, session: existing };
  }

  const issuedToken = crypto.randomBytes(24).toString('base64url');
  const session: SessionRecord = {
    id: cleanId,
    ownerUserId: cleanOwner,
    cookies: [],
    ownerTokenHash: hashOwnerToken(issuedToken),
    refreshCount: 0,
    captchaState: 'not_requested',
    challengePresent: false,
    challengeRevision: 0,
    lastRefreshedAtMillis: now,
    lastLiveSuccessAtMillis: null,
    lastErrorCode: null,
    sessionStatus: 'uninitialized',
    updatedAt: now,
    warmNakalPage: null,
    warmNakalInFlight: null,
    activeControllers: new Set<AbortController>(),
  };
  sessions.set(cleanId, session);
  return { id: cleanId, session, sessionToken: issuedToken };
}

export function buildTokenState(session: SessionRecord): CaptchaTokenState {
  return {
    captchaState: session.captchaState,
    challengePresent: session.challengePresent,
    refreshCount: session.refreshCount,
    lastRefreshedAtMillis: session.lastRefreshedAtMillis,
    hasActiveSessionCookie: session.cookies.length > 0,
  };
}

export function deriveSessionStatus(session: SessionRecord, page?: NativePortalPage | null): SessionStatus {
  if (page && (page.captchaImageDataUrl || page.captchaImageUrl || page.captchaTextPrompt || page.textFields.some((f) => f.isCaptchaField))) {
    return 'captcha_required';
  }
  if (session.lastErrorCode === 'SESSION_EXPIRED') return 'expired';
  if (session.sessionStatus === 'reset' && session.cookies.length === 0) return 'reset';
  if (session.cookies.length > 0) return 'active';
  return session.sessionStatus;
}

export function buildTruthfulPortalStatusSnapshot(
  session: SessionRecord,
  options?: {
    reachable?: boolean | null;
    page?: NativePortalPage | null;
    sourceUrl?: string | null;
    errorCode?: PortalErrorCode | null;
  },
): TruthfulPortalStatus {
  const errCode = options?.errorCode ?? session.lastErrorCode ?? null;
  const page = options?.page ?? null;
  const networkStatus: TruthfulPortalStatus['networkStatus'] =
    options?.reachable === true
      ? 'reachable'
      : options?.reachable === false
        ? 'unreachable'
        : session.lastLiveSuccessAtMillis !== null
          ? 'reachable'
          : 'unknown';

  const derived = deriveSessionStatus(session, page);
  const sessionStatus: TruthfulPortalStatus['sessionStatus'] =
    derived === 'active' && session.lastLiveSuccessAtMillis !== null
      ? 'active'
      : derived === 'expired' || errCode === 'SESSION_EXPIRED'
        ? 'expired'
        : session.cookies.length === 0 && session.lastLiveSuccessAtMillis === null
          ? 'not_started'
          : 'unknown';

  const captchaStatus: TruthfulPortalStatus['captchaStatus'] = (() => {
    const cs = page?.captchaState ?? session.captchaState;
    if (cs === 'not_requested') return 'not_required';
    if (cs === 'challenge_available') return 'required';
    if (
      cs === 'user_input_required' ||
      cs === 'submitted' ||
      cs === 'accepted' ||
      cs === 'rejected' ||
      cs === 'expired'
    ) {
      return cs;
    }
    return 'unknown';
  })();

  const requiresManualUserAction =
    captchaStatus === 'required' ||
    captchaStatus === 'user_input_required' ||
    captchaStatus === 'rejected' ||
    sessionStatus === 'expired';

  return {
    implementationStatus: 'implemented',
    networkStatus,
    sessionStatus,
    captchaStatus,
    lastCheckedAt: session.updatedAt,
    lastSuccessfulFetchAt: session.lastLiveSuccessAtMillis,
    lastErrorCode: errCode,
    sourceUrl: options?.sourceUrl ?? page?.currentUrl ?? null,
    requiresManualUserAction,
  };
}

export function recordSessionTokenRefresh(
  session: SessionRecord,
  options?: { captchaState?: CaptchaState; challengePresent?: boolean; bumpRevision?: boolean },
): CaptchaTokenState {
  if (options?.captchaState) session.captchaState = options.captchaState;
  if (typeof options?.challengePresent === 'boolean') {
    session.challengePresent = options.challengePresent;
  }
  if (options?.bumpRevision !== false) {
    session.challengeRevision += 1;
    session.refreshCount += 1;
  }
  const now = Date.now();
  session.lastRefreshedAtMillis = now;
  session.updatedAt = now;
  return buildTokenState(session);
}

export function abortSessionRequests(session: SessionRecord): void {
  for (const ctrl of session.activeControllers) {
    try {
      ctrl.abort();
    } catch {
      // Ignore abort errors on completed controllers
    }
  }
  session.activeControllers.clear();
}

export function resetSessionTokens(session: SessionRecord): CaptchaTokenState {
  abortSessionRequests(session);
  session.warmNakalPage = null;
  session.warmNakalInFlight = null;
  session.cookies = [];
  session.preferredHost = null;
  session.lastErrorCode = null;
  session.sessionStatus = 'reset';
  session.captchaState = 'not_requested';
  session.challengePresent = false;
  session.challengeRevision += 1;
  session.refreshCount += 1;
  session.lastRefreshedAtMillis = Date.now();
  session.updatedAt = Date.now();
  return buildTokenState(session);
}

function normalizeHostname(rawHost: string): string {
  const lower = rawHost.trim().toLowerCase();
  if (!lower || lower.startsWith('.') || lower.includes('..')) return '';
  return lower.endsWith('.') ? lower.slice(0, -1) : lower;
}

/**
 * Strictly validates that any outbound URL targets the official Haryana Jamabandi NIC domain
 * over HTTPS without embedded credentials, non-standard ports, or IP literals.
 */
export function validatePortalUrl(rawUrl: string): string {
  if (!rawUrl || rawUrl.startsWith(INVALID_ACTION_SENTINEL)) {
    throw new Error('Unsafe or invalid portal destination');
  }
  const parsed = new URL(rawUrl);
  if (parsed.protocol !== 'https:') {
    throw new Error('Only HTTPS portal URLs are allowed');
  }
  if (parsed.username || parsed.password) {
    throw new Error('Portal URLs must not contain credentials');
  }
  if (parsed.port && parsed.port !== '443') {
    throw new Error('Custom ports are not allowed for portal URLs');
  }
  const host = normalizeHostname(parsed.hostname);
  if (!host || net.isIP(host) !== 0) {
    throw new Error('Direct IP portal hosts are not allowed');
  }
  if (!ALLOWED_PORTAL_HOSTS.has(host)) {
    throw new Error(`Host not in Haryana Jamabandi allowlist: ${host}`);
  }
  parsed.hostname = host;
  if (parsed.port === '443') parsed.port = '';
  return parsed.toString();
}

export function isOfficialMenuUrl(rawUrl: string): boolean {
  try {
    validatePortalUrl(rawUrl);
    return true;
  } catch {
    return false;
  }
}

/**
 * Safely upgrades plain HTTP asset URLs to HTTPS strictly for the 4 allowlisted official
 * Haryana Jamabandi hosts (default port 80/443 only, no credentials, no IP literals).
 * Navigation and form-action URLs remain strictly HTTPS-only via validatePortalUrl.
 */
export function upgradeOfficialHttpToHttps(rawUrl: string): string | null {
  if (!rawUrl || rawUrl.startsWith(INVALID_ACTION_SENTINEL)) return null;
  try {
    const parsed = new URL(rawUrl.trim());
    if (parsed.username || parsed.password) return null;
    if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') return null;
    if (parsed.protocol === 'http:' && parsed.port && parsed.port !== '80') return null;
    if (parsed.protocol === 'https:' && parsed.port && parsed.port !== '443') return null;
    const host = normalizeHostname(parsed.hostname);
    if (!host || net.isIP(host) !== 0 || !ALLOWED_PORTAL_HOSTS.has(host)) return null;
    parsed.protocol = 'https:';
    parsed.port = '';
    parsed.hostname = host;
    return validatePortalUrl(parsed.toString());
  } catch {
    return null;
  }
}

function saveSetCookies(session: SessionRecord, urlStr: string, headers: Headers): void {
  session.cookies = applySetCookies(session.cookies, urlStr, headers);
}

export function isDynamicPortalAssetUrl(rawUrl: string): boolean {
  const lower = rawUrl.toLowerCase();
  return (
    lower.includes('.ashx') ||
    lower.includes('.axd') ||
    lower.includes('.aspx') ||
    lower.includes('captcha') ||
    lower.includes('cimage') ||
    lower.includes('secimg') ||
    lower.includes('capimg') ||
    lower.includes('verify') ||
    lower.includes('random')
  );
}

function pinSessionHost(session: SessionRecord, rawUrl: string): string {
  const safe = validatePortalUrl(rawUrl);
  if (!session.preferredHost) return safe;
  try {
    const parsed = new URL(safe);
    const currentHost = parsed.hostname.toLowerCase();
    if (APEX_PORTAL_PAIR.has(currentHost) && APEX_PORTAL_PAIR.has(session.preferredHost)) {
      parsed.hostname = session.preferredHost;
      return validatePortalUrl(parsed.toString());
    }
  } catch {
    return safe;
  }
  return safe;
}

export function cookieHeaderForUrl(session: SessionRecord, urlStr: string): string {
  const { header, activeCookies } = buildCookieHeader(session.cookies, urlStr);
  session.cookies = activeCookies;
  return header;
}

function stripSensitiveHeadersForCrossHost(headersInit?: HeadersInit): Record<string, string> {
  const out: Record<string, string> = {};
  if (!headersInit) return out;
  const entries =
    headersInit instanceof Headers
      ? Array.from(headersInit.entries())
      : Array.isArray(headersInit)
        ? headersInit
        : Object.entries(headersInit);
  for (const [k, v] of entries) {
    const lower = k.toLowerCase();
    if (lower === 'cookie' || lower === 'authorization' || lower === 'origin' || lower === 'referer') {
      continue;
    }
    out[k] = String(v);
  }
  return out;
}

function stripBodyHeadersForGetRedirect(headersInit?: HeadersInit): Record<string, string> {
  const out: Record<string, string> = {};
  if (!headersInit) return out;
  const entries =
    headersInit instanceof Headers
      ? Array.from(headersInit.entries())
      : Array.isArray(headersInit)
        ? headersInit
        : Object.entries(headersInit);
  for (const [k, v] of entries) {
    const lower = k.toLowerCase();
    if (
      lower === 'content-type' ||
      lower === 'content-length' ||
      lower === 'content-encoding' ||
      lower === 'transfer-encoding'
    ) {
      continue;
    }
    out[k] = String(v);
  }
  return out;
}

function sniffImageMime(buf: Buffer): string | null {
  if (buf.length >= 8 && buf[0] === 0x89 && buf[1] === 0x50 && buf[2] === 0x4e && buf[3] === 0x47) {
    return 'image/png';
  }
  if (buf.length >= 3 && buf[0] === 0xff && buf[1] === 0xd8 && buf[2] === 0xff) {
    return 'image/jpeg';
  }
  if (buf.length >= 6 && buf.subarray(0, 6).toString('ascii').startsWith('GIF8')) {
    return 'image/gif';
  }
  if (
    buf.length >= 12 &&
    buf.subarray(0, 4).toString('ascii') === 'RIFF' &&
    buf.subarray(8, 12).toString('ascii') === 'WEBP'
  ) {
    return 'image/webp';
  }
  if (buf.length >= 2 && buf[0] === 0x42 && buf[1] === 0x4d) {
    return 'image/bmp';
  }
  return null;
}

async function decodeTextWithCharset(res: Response, maxBytes = MAX_HTML_BYTES): Promise<string> {
  const buf = Buffer.from(await res.arrayBuffer());
  if (buf.length > maxBytes) {
    throw new Error('Invalid portal response: exceeded maximum allowed HTML size');
  }
  const ct = res.headers.get('content-type') || '';
  const match = /charset\s*=\s*["']?([^;"'\s]+)/i.exec(ct);
  const rawCharset = match ? match[1].trim().toLowerCase() : 'utf-8';
  const normalizedCharset =
    rawCharset === 'latin1' || rawCharset === 'iso8859-1'
      ? 'iso-8859-1'
      : rawCharset === 'cp1252' || rawCharset === 'win1252'
        ? 'windows-1252'
        : rawCharset;
  try {
    return new TextDecoder(normalizedCharset).decode(buf);
  } catch {
    return new TextDecoder('utf-8').decode(buf);
  }
}

async function fetchWithTimeout(
  urlStr: string,
  init: RequestInit,
  timeoutMs = 7000,
  session?: SessionRecord,
): Promise<{ response: Response; finalUrl: string }> {
  let currentUrl = validatePortalUrl(urlStr);
  let method = (init.method || 'GET').toUpperCase();
  let body = init.body;
  let headers: HeadersInit | undefined = init.headers;
  const visited = new Set<string>([currentUrl]);

  for (let hop = 0; hop < 5; hop += 1) {
    const controller = new AbortController();
    session?.activeControllers.add(controller);
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    let res: Response;
    try {
      res = await fetch(currentUrl, {
        ...init,
        headers,
        method,
        body: method === 'POST' ? body : undefined,
        signal: controller.signal,
        redirect: 'manual',
      });
    } catch (err) {
      if (err instanceof Error && (err.name === 'AbortError' || controller.signal.aborted)) {
        throw new Error(
          `Connection to jamabandi.nic.in timed out after ${Math.round(timeoutMs / 1000)}s`,
          { cause: err },
        );
      }
      throw err;
    } finally {
      clearTimeout(timer);
      session?.activeControllers.delete(controller);
    }
    if (session) {
      saveSetCookies(session, currentUrl, res.headers);
    }
    if (res.status >= 300 && res.status < 400) {
      const loc = res.headers.get('location');
      if (!loc) return { response: res, finalUrl: currentUrl };
      const nextRaw = resolveAbsUrl(currentUrl, loc);
      if (!nextRaw) throw new Error('Invalid redirect target from portal');
      const prevHost = new URL(currentUrl).hostname.toLowerCase();
      const prevOrigin = new URL(currentUrl).origin;
      const nextUrl = validatePortalUrl(nextRaw);
      const nextOrigin = new URL(nextUrl).origin;
      const nextHost = new URL(nextUrl).hostname.toLowerCase();
      if (visited.has(nextUrl)) {
        throw new Error('Redirect loop detected from jamabandi.nic.in');
      }
      visited.add(nextUrl);
      if ((res.status === 307 || res.status === 308) && method === 'POST' && prevOrigin !== nextOrigin) {
        throw new Error('Blocked cross-origin POST redirect from portal');
      }
      if (prevOrigin !== nextOrigin || !hostsSharePortalSession(prevHost, nextHost)) {
        headers = stripSensitiveHeadersForCrossHost(headers);
      }
      currentUrl = nextUrl;
      if (res.status === 303 || ((res.status === 301 || res.status === 302) && method === 'POST')) {
        method = 'GET';
        body = undefined;
        headers = stripBodyHeadersForGetRedirect(headers);
      }
      continue;
    }
    return { response: res, finalUrl: currentUrl };
  }
  throw new Error('Too many redirects from jamabandi.nic.in');
}

function cleanIdentifierLabel(raw: string): string {
  const tail = raw
    .split('$')
    .pop()!
    .split('_')
    .pop()!
    .replace(/^(ddl|txt|rbl|btn)/, '');
  const spaced = tail
    .replace(/([a-z])([A-Z])/g, '$1 $2')
    .replace(/_/g, ' ')
    .trim();
  if (!spaced) return 'Option';
  return spaced.charAt(0).toUpperCase() + spaced.slice(1);
}

export function resolveAbsUrl(baseUrl: string, relative?: string | null): string | null {
  if (!relative) return null;
  const trimmed = relative.trim();
  if (
    !trimmed ||
    trimmed.startsWith('javascript:') ||
    trimmed.startsWith('mailto:') ||
    trimmed.startsWith('tel:') ||
    trimmed === '#'
  ) {
    return null;
  }
  try {
    const safeBase = baseUrl.replace(/ /g, '%20');
    const safeRel = trimmed.replace(/ /g, '%20');
    return new URL(safeRel, safeBase).toString();
  } catch {
    return null;
  }
}

export function getPortalResilienceStatus(): PortalStatusResponse {
  const snap = portalCircuitBreaker.snapshot();
  const cachedMenu = portalMenuSnapshotCache.get('menu');
  return {
    circuitState: snap.state,
    consecutiveFailures: snap.consecutiveFailures,
    cooldownRemainingSeconds: snap.cooldownRemainingSeconds,
    cachedPageCount: portalPageSnapshotCache.size(),
    cachedMenuCount: cachedMenu ? cachedMenu.value.length : 0,
    cachedMenuAtMillis: cachedMenu ? cachedMenu.storedAtMillis : null,
    inFlightRequests: menuCoalescer.activeCount + pageCoalescer.activeCount,
    lastLiveSuccessAtMillis: snap.lastSuccessAtMillis,
    lastFailureAtMillis: snap.lastFailureAtMillis,
    lastFailureMessage: snap.lastFailureMessage,
    lastErrorCode: lastGlobalErrorCode,
  };
}

export async function fetchLivePortalMenu(): Promise<{
  reachable: boolean;
  links: DiscoveredMenuLink[];
  errorMessage?: string;
  errorCode?: PortalErrorCode | null;
  resilience: ResilienceMeta;
}> {
  return menuCoalescer.run('live_menu', async () => {
    const urls = buildFailoverUrls(PORTAL_HOME_URL, validatePortalUrl);
    try {
      const result = await runWithResilience({
        urls,
        circuitBreaker: portalCircuitBreaker,
        maxAttempts: 2,
        baseTimeoutMs: 5000,
        baseBackoffMs: 300,
        maxBackoffMs: 1200,
        executeAttempt: async (candidateUrl, timeoutMs) => {
          const { response: res, finalUrl } = await fetchWithTimeout(
            candidateUrl,
            {
              method: 'GET',
              headers: {
                'User-Agent': DESKTOP_USER_AGENT,
                Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
                'Accept-Language': 'en-US,en;q=0.9',
                'Upgrade-Insecure-Requests': '1',
              },
            },
            timeoutMs,
          );
          const retryAfterMs = parseRetryAfterMs(res.headers.get('retry-after'));
          if (!res.ok) {
            const msg = `HTTP ${res.status}`;
            if (isRetryableHttpStatus(res.status)) {
              throw new Error(retryAfterMs ? `${msg} (Retry-After ${Math.ceil(retryAfterMs / 1000)}s)` : msg);
            }
            throw new Error(msg);
          }
          const html = await res.text();
          const $ = cheerio.load(html);
          const seen = new Set<string>();
          const links: DiscoveredMenuLink[] = [];

          $(
            'nav a[href], .navbar a[href], #menu a[href], .menu a[href], ul.nav a[href], header a[href], a[href]',
          ).each((_, el) => {
            const anchor = $(el);
            const rawHref = (anchor.attr('href') || '').trim();
            const title = anchor.text().replace(/\s+/g, ' ').trim();
            if (title.length < 3 || title.length > 75) return;
            const absUrl = resolveAbsUrl(finalUrl, rawHref);
            if (!absUrl || !isOfficialMenuUrl(absUrl)) return;
            if (seen.has(absUrl)) return;
            seen.add(absUrl);
            links.push({ title, url: absUrl });
          });

          return { value: links, retryAfterMs };
        },
      });

      if (result.value.length > 0) {
        portalMenuSnapshotCache.set('menu', result.value);
      }
      return {
        reachable: true,
        links: result.value,
        resilience: {
          source: 'live' as const,
          attempts: result.attempts,
          circuitState: portalCircuitBreaker.snapshot().state,
          failoverHostUsed: result.failoverHostUsed,
          isTrafficBusy: false,
          lastError: null,
        },
      };
    } catch (err) {
      const classified = classifyResilientFailure(err);
      lastGlobalErrorCode = classified.code;
      const msg = classified.explanation;
      const cached = portalMenuSnapshotCache.get('menu');
      const snap = portalCircuitBreaker.snapshot();
      if (cached && cached.value.length > 0) {
        return {
          reachable: false,
          links: cached.value,
          errorMessage: msg,
          errorCode: classified.code,
          resilience: {
            source: 'stale_cache' as const,
            attempts: 2,
            circuitState: snap.state,
            cachedAtMillis: cached.storedAtMillis,
            cacheAgeSeconds: Math.max(0, Math.floor((Date.now() - cached.storedAtMillis) / 1000)),
            isTrafficBusy: isTrafficBusyMessage(msg) || snap.state === 'open',
            lastError: msg,
          },
        };
      }
      return {
        reachable: false,
        links: [],
        errorMessage: msg,
        errorCode: classified.code,
        resilience: {
          source: 'live' as const,
          attempts: 2,
          circuitState: snap.state,
          isTrafficBusy: isTrafficBusyMessage(msg) || snap.state === 'open',
          lastError: msg,
        },
      };
    }
  });
}

async function performFormPageGet(
  session: SessionRecord,
  safeUrl: string,
  timeoutMs: number,
  options?: { maxAttempts?: number; forceBypassCircuit?: boolean },
): Promise<{ page: NativePortalPage; attempts: number; failoverHostUsed: string | null }> {
  const start = Date.now();
  const doGet = async (urlToFetch: string, attemptTimeoutMs: number) => {
    let fetched = await fetchPortalWithSafeRedirects(
      session,
      urlToFetch,
      {
        method: 'GET',
        headers: {
          Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
          'Upgrade-Insecure-Requests': '1',
        },
      },
      attemptTimeoutMs,
    );
    if (fetched.response.status === 404 && !urlToFetch.toLowerCase().endsWith('.aspx')) {
      fetched = await fetchPortalWithSafeRedirects(
        session,
        validatePortalUrl(`${urlToFetch}.aspx`),
        {
          method: 'GET',
          headers: {
            Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
            'Upgrade-Insecure-Requests': '1',
          },
        },
        attemptTimeoutMs,
      );
    }
    if (!fetched.response.ok) {
      throw new Error(`HTTP ${fetched.response.status}`);
    }
    const html = await fetched.response.text();
    const finalUrl = fetched.finalUrl || urlToFetch;
    return { html, finalUrl };
  };

  const urls = buildFailoverUrls(safeUrl, validatePortalUrl);
  const res = await runWithResilience({
    urls,
    circuitBreaker: portalCircuitBreaker,
    maxAttempts: options?.maxAttempts ?? 3,
    baseTimeoutMs: timeoutMs,
    baseBackoffMs: 350,
    maxBackoffMs: 1800,
    forceBypassCircuit: Boolean(options?.forceBypassCircuit),
    executeAttempt: async (candidateUrl, attemptTimeoutMs) => {
      let { html, finalUrl } = await doGet(candidateUrl, attemptTimeoutMs);
      let $ = cheerio.load(html);
      if (isPortalErrorPage($, finalUrl)) {
        // Auto-recover once from ASP.NET Error Page by clearing stale cookies
        session.cookies = [];
        const retried = await doGet(candidateUrl, attemptTimeoutMs);
        html = retried.html;
        finalUrl = retried.finalUrl;
        $ = cheerio.load(html);
        if (isPortalErrorPage($, finalUrl)) {
          throw new PortalErrorPageError(
            'jamabandi.nic.in returned an Error Page — tap Resync API to establish a fresh session.',
          );
        }
      }
      const elapsed = Math.max(1, Date.now() - start);
      const parsed = await parseHtmlToPage(session, html, finalUrl, elapsed, true);
      return { value: parsed };
    },
  });

  if (
    res.value.selectFields.length > 0 ||
    res.value.textFields.length > 0 ||
    res.value.submitButtons.length > 0
  ) {
    const cacheKey = normalizeSnapshotKey(safeUrl);
    portalPageSnapshotCache.set(cacheKey, sanitizePageForSnapshotCache(res.value));
  }

  try {
    const finalHost = new URL(res.value.currentUrl).hostname.toLowerCase();
    if (APEX_PORTAL_PAIR.has(finalHost)) {
      session.preferredHost = finalHost;
    }
  } catch {
    // Ignore malformed URLs
  }

  return {
    page: res.value,
    attempts: res.attempts,
    failoverHostUsed: res.failoverHostUsed,
  };
}

export async function warmupNakalForSession(session: SessionRecord): Promise<void> {
  if (
    session.warmNakalPage &&
    Date.now() - session.warmNakalPage.fetchedAt <= WARM_NAKAL_TTL_MS &&
    session.cookies.length > 0
  ) {
    return;
  }
  if (session.warmNakalInFlight) return;
  const promise = performFormPageGet(session, PORTAL_NAKAL_URL, 5500, { maxAttempts: 2 })
    .then(({ page }) => {
      if (page.selectFields.length > 0 || page.textFields.length > 0 || page.submitButtons.length > 0) {
        session.warmNakalPage = { fetchedAt: Date.now(), page };
      }
      return page;
    })
    .finally(() => {
      if (session.warmNakalInFlight === promise) {
        session.warmNakalInFlight = null;
      }
    });
  session.warmNakalInFlight = promise;
  try {
    await promise;
  } catch {
    // Non-blocking background warm-up silently yields to foreground requests
  }
}

export async function fetchLiveFormPage(
  session: SessionRecord,
  targetUrl: string,
  options?: { forceFresh?: boolean; forceBypassCircuit?: boolean },
): Promise<NativePortalPage> {
  const result = await fetchLiveFormPageResilient(session, targetUrl, {
    forceFresh: options?.forceFresh,
    forceBypassCircuit: options?.forceBypassCircuit,
    allowStaleCache: false,
  });
  if (!result.page) {
    throw new Error(result.errorMessage || 'Unable to reach jamabandi.nic.in');
  }
  return result.page;
}

export async function fetchLiveFormPageResilient(
  session: SessionRecord,
  targetUrl: string,
  options?: { forceFresh?: boolean; allowStaleCache?: boolean; forceBypassCircuit?: boolean },
): Promise<{
  reachable: boolean;
  page: NativePortalPage | null;
  resilience: ResilienceMeta;
  errorMessage?: string;
  errorCode?: PortalErrorCode | null;
  errorStage?: DiagnosticStageName | null;
  sessionStatus: SessionStatus;
}> {
  const cleanTarget = isPortalErrorUrlPath(targetUrl) ? PORTAL_NAKAL_URL : targetUrl;
  const safeUrl = validatePortalUrl(cleanTarget);
  const priorityNakal = isNakalPriorityUrl(safeUrl);

  if (priorityNakal) {
    if (!options?.forceFresh) {
      const warm = session.warmNakalPage;
      if (warm && Date.now() - warm.fetchedAt <= WARM_NAKAL_TTL_MS && session.cookies.length > 0) {
        session.warmNakalPage = null;
        session.lastLiveSuccessAtMillis = Date.now();
        session.lastErrorCode = null;
        session.sessionStatus = deriveSessionStatus(session, warm.page);
        return {
          reachable: true,
          page: warm.page,
          sessionStatus: session.sessionStatus,
          resilience: {
            source: 'live',
            attempts: 1,
            circuitState: portalCircuitBreaker.snapshot().state,
            isTrafficBusy: false,
            lastError: null,
          },
        };
      }
      if (session.warmNakalInFlight) {
        try {
          const awaited = await session.warmNakalInFlight;
          session.warmNakalPage = null;
          session.lastLiveSuccessAtMillis = Date.now();
          session.lastErrorCode = null;
          session.sessionStatus = deriveSessionStatus(session, awaited);
          return {
            reachable: true,
            page: awaited,
            sessionStatus: session.sessionStatus,
            resilience: {
              source: 'live',
              attempts: 1,
              circuitState: portalCircuitBreaker.snapshot().state,
              isTrafficBusy: false,
              lastError: null,
            },
          };
        } catch {
          // Fall through to foreground priority fetch
        }
      }
    } else {
      session.warmNakalPage = null;
    }
  }

  try {
    const res = await pageCoalescer.run(
      `${options?.forceFresh ? 'fresh' : 'std'}:${normalizeSnapshotKey(safeUrl)}`,
      () =>
        performFormPageGet(session, safeUrl, priorityNakal ? 5500 : 6500, {
          maxAttempts: 3,
          forceBypassCircuit: Boolean(options?.forceBypassCircuit),
        }),
    );
    session.lastLiveSuccessAtMillis = Date.now();
    session.lastErrorCode = null;
    lastGlobalErrorCode = null;
    session.sessionStatus = deriveSessionStatus(session, res.page);
    return {
      reachable: true,
      page: res.page,
      sessionStatus: session.sessionStatus,
      resilience: {
        source: 'live',
        attempts: res.attempts,
        circuitState: portalCircuitBreaker.snapshot().state,
        failoverHostUsed: res.failoverHostUsed,
        isTrafficBusy: false,
        lastError: null,
      },
    };
  } catch (err) {
    const classified = classifyResilientFailure(err);
    session.lastErrorCode = classified.code;
    lastGlobalErrorCode = classified.code;
    if (classified.code === 'SESSION_EXPIRED') {
      session.sessionStatus = 'expired';
    }
    const msg = classified.explanation;
    const snap = portalCircuitBreaker.snapshot();
    const isBusy = isTrafficBusyMessage(msg) || snap.state === 'open';
    if (options?.allowStaleCache !== false) {
      const cached = portalPageSnapshotCache.get(normalizeSnapshotKey(safeUrl));
      if (cached) {
        return {
          reachable: false,
          page: cached.value,
          errorMessage: msg,
          errorCode: classified.code,
          errorStage: classified.stage,
          sessionStatus: session.sessionStatus,
          resilience: {
            source: 'stale_cache',
            attempts: 3,
            circuitState: snap.state,
            cachedAtMillis: cached.storedAtMillis,
            cacheAgeSeconds: Math.max(0, Math.floor((Date.now() - cached.storedAtMillis) / 1000)),
            retryAfterSeconds: snap.cooldownRemainingSeconds > 0 ? snap.cooldownRemainingSeconds : null,
            isTrafficBusy: isBusy,
            lastError: msg,
          },
        };
      }
    }
    return {
      reachable: false,
      page: null,
      errorMessage: msg,
      errorCode: classified.code,
      errorStage: classified.stage,
      sessionStatus: session.sessionStatus,
      resilience: {
        source: 'live',
        attempts: 3,
        circuitState: snap.state,
        retryAfterSeconds: snap.cooldownRemainingSeconds > 0 ? snap.cooldownRemainingSeconds : null,
        isTrafficBusy: isBusy,
        lastError: msg,
      },
    };
  }
}

export async function resyncPortalSession(
  session: SessionRecord,
  targetUrl: string,
): Promise<{ page: NativePortalPage; tokenState: CaptchaTokenState; resilience: ResilienceMeta }> {
  resetSessionTokens(session);
  const cleanTarget = isPortalErrorUrlPath(targetUrl) ? PORTAL_NAKAL_URL : targetUrl;
  const result = await fetchLiveFormPageResilient(session, cleanTarget, {
    forceFresh: true,
    allowStaleCache: false,
    forceBypassCircuit: true,
  });
  if (!result.page) {
    throw new PortalErrorPageError(
      result.errorMessage || 'Resync with jamabandi.nic.in failed right now.',
    );
  }
  return {
    page: result.page,
    tokenState: buildTokenState(session),
    resilience: result.resilience,
  };
}

function buildPostBackBody(
  page: NativePortalPage,
  params: {
    eventTarget: string;
    eventArgument: string;
    selectValues: Record<string, string>;
    radioValues: Record<string, string>;
    textValues: Record<string, string>;
    submitButton?: FormSubmitButton | null;
  },
): URLSearchParams {
  const body = new URLSearchParams();
  for (const [k, v] of Object.entries(page.hiddenFields)) {
    if (k === '__EVENTTARGET') {
      body.set(k, params.eventTarget);
    } else if (k === '__EVENTARGUMENT') {
      body.set(k, params.eventArgument);
    } else {
      body.set(k, v);
    }
  }
  if (!('__EVENTTARGET' in page.hiddenFields)) body.set('__EVENTTARGET', params.eventTarget);
  if (!('__EVENTARGUMENT' in page.hiddenFields)) body.set('__EVENTARGUMENT', params.eventArgument);

  for (const sel of page.selectFields) {
    const val = params.selectValues[sel.name] ?? sel.selectedValue;
    body.set(sel.name, val);
  }
  for (const grp of page.radioGroups) {
    const val = params.radioValues[grp.name] ?? grp.selectedValue;
    if (val) body.set(grp.name, val);
  }
  for (const txt of page.textFields) {
    const val = params.textValues[txt.name] ?? txt.value;
    body.set(txt.name, val);
  }
  if (params.submitButton && !params.submitButton.isPostBackLink && params.submitButton.name) {
    body.set(params.submitButton.name, params.submitButton.value);
  }
  return body;
}

export async function submitLivePostBack(
  session: SessionRecord,
  page: NativePortalPage,
  params: {
    eventTarget: string;
    eventArgument: string;
    selectValues: Record<string, string>;
    radioValues: Record<string, string>;
    textValues: Record<string, string>;
    submitButton?: FormSubmitButton | null;
    fetchCaptchaImage?: boolean;
    sourceModuleUrl?: string;
  },
): Promise<NativePortalPage> {
  return sessionLock.runExclusive(session.id, async () => {
    const start = Date.now();
    const canonicalUrl = validatePortalUrl(
      isPortalErrorUrlPath(params.sourceModuleUrl)
        ? PORTAL_NAKAL_URL
        : params.sourceModuleUrl || (isPortalErrorUrlPath(page.currentUrl) ? PORTAL_NAKAL_URL : page.currentUrl),
    );
    const priorityNakal = isNakalPriorityUrl(canonicalUrl) || isNakalPriorityUrl(page.currentUrl);
    const timeoutMs = priorityNakal ? 20000 : 18000;

    const executeSinglePost = async (basePage: NativePortalPage) => {
      if (basePage.formActionUrl === INVALID_ACTION_SENTINEL) {
        throw new Error('Blocked unsafe or external ASP.NET form action destination.');
      }
      const postTarget = isPortalErrorUrlPath(basePage.formActionUrl)
        ? canonicalUrl
        : basePage.formActionUrl || canonicalUrl;
      const postUrl = validatePortalUrl(postTarget);
      const referer = validatePortalUrl(
        isPortalErrorUrlPath(basePage.currentUrl) ? canonicalUrl : basePage.currentUrl,
      );
      const body = buildPostBackBody(basePage, params);
      const origin = new URL(referer).origin;
      const { response: res, finalUrl } = await fetchPortalWithSafeRedirects(
        session,
        postUrl,
        {
          method: 'POST',
          headers: {
            'Content-Type': 'application/x-www-form-urlencoded',
            Referer: referer,
            Origin: origin,
            Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
          },
          body: body.toString(),
        },
        timeoutMs,
      );
      if (!res.ok) {
        if (res.status >= 500 || res.status === 408) {
          throw new UncertainPostOutcomeError();
        }
        throw new Error(`HTTP ${res.status}`);
      }
      const respMime = (res.headers.get('content-type') || '').split(';')[0].trim().toLowerCase();
      if (
        respMime &&
        respMime !== 'text/html' &&
        respMime !== 'application/xhtml+xml' &&
        respMime !== 'text/plain'
      ) {
        throw new Error(`Unexpected content-type from portal: ${respMime}`);
      }
      const html = await decodeTextWithCharset(res, MAX_HTML_BYTES);
      return { html, finalUrl };
    };

    const hasSubmittedCaptcha = page.textFields
      .filter((f) => f.isCaptchaField)
      .some((f) => Boolean((params.textValues[f.name] ?? f.value ?? '').trim()));

    let postResult: { html: string; finalUrl: string };
    try {
      postResult = await executeSinglePost(page);
    } catch (err) {
      if (err instanceof UncertainPostOutcomeError) {
        session.lastErrorCode = 'SUBMISSION_UNCERTAIN';
        throw err;
      }
      const msg = err instanceof Error ? err.message : String(err ?? '');
      // Never blindly replay a POST after transmission/timeout/reset/5xx — outcome is uncertain.
      if (/timed out|timeout|econnreset|socket hang up|fetch failed|abort|http 5\d\d|http 408/i.test(msg)) {
        session.lastErrorCode = 'SUBMISSION_UNCERTAIN';
        throw new UncertainPostOutcomeError(UNCERTAIN_POST_MESSAGE, { cause: err });
      }
      throw err;
    }

    const $check = cheerio.load(postResult.html);
    const droppedViewState =
      Boolean(page.hiddenFields.__VIEWSTATE) && $check('input[name="__VIEWSTATE"]').length === 0;
    if (isPortalErrorPage($check, postResult.finalUrl) || $check('form').length === 0 || droppedViewState) {
      if (hasSubmittedCaptcha) {
        session.captchaState = 'expired';
      }
      session.lastErrorCode = 'SESSION_EXPIRED';
      throw new PortalErrorPageError(
        'jamabandi.nic.in session expired or returned an error page. Reload the form and check portal state before submitting again.',
      );
    }

    const elapsed = Math.max(1, Date.now() - start);
    const parsed = await parseHtmlToPage(
      session,
      postResult.html,
      postResult.finalUrl,
      elapsed,
      Boolean(params.fetchCaptchaImage),
      { hadSubmittedCaptcha: hasSubmittedCaptcha },
    );
    session.lastLiveSuccessAtMillis = Date.now();
    if (parsed.captchaState === 'rejected') {
      session.lastErrorCode = 'CAPTCHA_REJECTED';
    } else {
      session.lastErrorCode = null;
      lastGlobalErrorCode = null;
    }
    session.sessionStatus = deriveSessionStatus(session, parsed);
    return parsed;
  });
}

const SAFE_IMAGE_MIMES = new Set([
  'image/png',
  'image/jpeg',
  'image/jpg',
  'image/gif',
  'image/webp',
  'image/bmp',
  'image/avif',
]);

export async function fetchCaptchaImageAsDataUrl(
  session: SessionRecord,
  imageUrl: string,
  refererUrl: string,
  options?: { cacheBust?: boolean },
): Promise<string | null> {
  if (/^data:image\/(png|jpeg|jpg|gif|webp|bmp);base64,[A-Za-z0-9+/=]+$/i.test(imageUrl.trim())) {
    return imageUrl.trim();
  }
  const upgraded = upgradeOfficialHttpToHttps(imageUrl);
  if (!upgraded) return null;
  try {
    const pinnedUrl = pinSessionHost(session, upgraded);
    const baseUrlObj = new URL(pinnedUrl);
    if (options?.cacheBust) {
      baseUrlObj.searchParams.delete('_tok');
      baseUrlObj.searchParams.set('_t', String(Date.now()));
    }
    const safeReferer = pinSessionHost(session, refererUrl);
    const candidates = buildFailoverUrls(baseUrlObj.toString(), validatePortalUrl);
    for (const candidateUrl of candidates) {
      try {
        const candidateReferer = (() => {
          try {
            const refObj = new URL(safeReferer);
            const candObj = new URL(candidateUrl);
            if (APEX_PORTAL_PAIR.has(refObj.hostname.toLowerCase()) && APEX_PORTAL_PAIR.has(candObj.hostname.toLowerCase())) {
              refObj.hostname = candObj.hostname;
              return refObj.toString();
            }
          } catch {
            // keep original safeReferer
          }
          return safeReferer;
        })();
        const { response: res } = await fetchPortalWithSafeRedirects(
          session,
          candidateUrl,
          {
            method: 'GET',
            headers: {
              Referer: candidateReferer,
              'Cache-Control': 'no-cache, no-store, must-revalidate',
              Pragma: 'no-cache',
              Accept: 'image/avif,image/webp,image/apng,image/*,*/*;q=0.8',
            },
          },
          10000,
        );
        if (!res.ok) continue;
        const rawType = (res.headers.get('content-type') || '').split(';')[0].trim().toLowerCase();
        const buf = Buffer.from(await res.arrayBuffer());
        if (buf.length === 0 || buf.length > 512 * 1024) continue;
        let resolvedMime: string | null = null;
        if (SAFE_IMAGE_MIMES.has(rawType)) {
          resolvedMime = rawType === 'image/jpg' ? 'image/jpeg' : rawType;
        } else if (!rawType || rawType === 'application/octet-stream') {
          resolvedMime = sniffImageMime(buf);
        }
        if (!resolvedMime) continue;
        return `data:${resolvedMime};base64,${buf.toString('base64')}`;
      } catch {
        // try alternate apex host
      }
    }
    return null;
  } catch {
    return null;
  }
}

function detectCaptchaRefreshControl($: cheerio.CheerioAPI): { target: string; argument: string } | null {
  let detected: { target: string; argument: string } | null = null;
  $('input[type="submit"], input[type="image"], button, a[href*="__doPostBack"], img[onclick*="__doPostBack"]').each(
    (_, el) => {
      if (detected) return;
      const node = $(el);
      const id = (node.attr('id') || '').toLowerCase();
      const name = (node.attr('name') || '').trim();
      const alt = (node.attr('alt') || '').toLowerCase();
      const title = (node.attr('title') || '').toLowerCase();
      const value = (node.attr('value') || '').toLowerCase();
      const text = node.text().toLowerCase();
      const src = (node.attr('src') || '').toLowerCase();
      const onclick = node.attr('onclick') || '';
      const href = node.attr('href') || '';

      const descriptor = `${id} ${name.toLowerCase()} ${alt} ${title} ${value} ${text} ${src}`;
      const looksLikeRefresh =
        descriptor.includes('refresh') ||
        descriptor.includes('reload') ||
        descriptor.includes('regen') ||
        (descriptor.includes('cap') &&
          (descriptor.includes('new') || descriptor.includes('img') || descriptor.includes('btn')));
      if (!looksLikeRefresh) return;

      const pbMatch = /__doPostBack\(\s*'([^']*)'\s*,\s*'([^']*)'\s*\)/i.exec(`${href} ${onclick}`);
      if (pbMatch) {
        detected = { target: pbMatch[1], argument: pbMatch[2] };
      } else if (name) {
        detected = { target: name, argument: '' };
      }
    },
  );
  return detected;
}

export async function parseHtmlToPage(
  session: SessionRecord,
  html: string,
  currentUrl: string,
  fetchDurationMs: number,
  fetchCaptchaImage: boolean,
  parseOptions?: { hadSubmittedCaptcha?: boolean; sessionExpired?: boolean },
): Promise<NativePortalPage> {
  const $ = cheerio.load(html);
  if (isPortalErrorPage($, currentUrl)) {
    throw new PortalErrorPageError(
      'jamabandi.nic.in returned an Error Page — tap Resync API to establish a fresh session.',
    );
  }
  const pageTitle = $('title').text().trim() || 'Jamabandi Haryana';

  const form = $('form#aspnetForm, form#form1, form[method="post"], form[method="POST"], form').first();
  const formActionAttr = (form.attr('action') || '').trim();
  let formActionUrl: string;
  if (!formActionAttr) {
    formActionUrl = tryValidatePortalUrl(currentUrl) ?? INVALID_ACTION_SENTINEL;
  } else {
    const resolvedAction = resolveAbsUrl(currentUrl, formActionAttr);
    const safeAction = resolvedAction ? tryValidatePortalUrl(resolvedAction) : null;
    formActionUrl =
      safeAction && !isPortalErrorUrlPath(safeAction)
        ? safeAction
        : INVALID_ACTION_SENTINEL;
  }
  const scope = form.length ? form : $('body');

  const hiddenFields: Record<string, string> = {};
  scope.find('input').each((_, el) => {
    const type = ($(el).attr('type') || '').toLowerCase();
    if (type !== 'hidden') return;
    const name = ($(el).attr('name') || '').trim();
    if (name) hiddenFields[name] = $(el).attr('value') || '';
  });

  const findLabelForId = (id: string): string => {
    if (!id) return '';
    let matched = '';
    $('label[for]').each((_, el) => {
      if ($(el).attr('for') === id) {
        matched = $(el).text().replace(/\s+/g, ' ').trim();
        return false;
      }
      return undefined;
    });
    return matched;
  };

  const resolveFieldLabel = (el: cheerio.Cheerio<any>, id: string, name: string): string => {
    const direct = findLabelForId(id);
    if (direct) return direct;
    const row = el.closest('tr, div.form-group, div.row');
    if (row.length) {
      const labelText = row
        .find('label, th, span[id*="lbl" i], td:first-child')
        .first()
        .text()
        .replace(/\s+/g, ' ')
        .trim();
      if (labelText && labelText.length <= 50) {
        return labelText.replace(/[:*\s]+$/, '');
      }
    }
    const placeholder = (el.attr('placeholder') || '').trim();
    if (placeholder) return placeholder;
    return cleanIdentifierLabel(name);
  };

  const selectFields: FormSelectField[] = [];
  const selectCandidates = scope.find('select');
  const selectNodes = selectCandidates.length > 0 ? selectCandidates : $('select');
  selectNodes.each((_, el) => {
    const sel = $(el);
    const name = (sel.attr('name') || '').trim();
    if (!name) return;
    const id = (sel.attr('id') || '').trim();
    const label = resolveFieldLabel(sel, id, name);
    const options: SelectOption[] = [];
    sel.find('option').each((__, opt) => {
      const optEl = $(opt);
      const optLabel = optEl.text().replace(/\s+/g, ' ').trim();
      options.push({
        value: normalizeSelectOptionValue(optEl.attr('value'), optLabel),
        label: optLabel,
        selected: optEl.attr('selected') !== undefined,
      });
    });
    if (options.length === 0) {
      if (!isKhasraOrRecordSelectField({ label, id, name })) return;
      const style = (sel.attr('style') || '').toLowerCase().replace(/\s+/g, '');
      if (style.includes('display:none') || style.includes('visibility:hidden')) return;
      options.push({
        value: '',
        label: `Select ${label || 'Option'}`,
        selected: true,
      });
    }
    const selectedValue = (options.find((o) => o.selected) ?? options[0]).value;
    const onChangeSnippet = `${sel.attr('onchange') || ''} ${sel.parent().attr('onchange') || ''}`;
    const pb = extractAspNetPostBack(onChangeSnippet);
    selectFields.push({
      name,
      id,
      label,
      options,
      selectedValue,
      triggersPostBack: pb.triggersPostBack,
      postBackTarget: pb.postBackTarget || undefined,
      postBackArgument: pb.postBackArgument || undefined,
    });
  });

  const radioMap = new Map<string, { firstEl: cheerio.Cheerio<any>; options: FormRadioOption[] }>();
  const radioCandidates = scope.find('input').filter((_, el) => (($(el).attr('type') || '').toLowerCase() === 'radio'));
  const radioNodes = radioCandidates.length > 0
    ? radioCandidates
    : $('input').filter((_, el) => (($(el).attr('type') || '').toLowerCase() === 'radio'));
  radioNodes.each((_, el) => {
    const radio = $(el);
    const style = (radio.attr('style') || '').toLowerCase().replace(/\s+/g, '');
    if (style.includes('display:none') || style.includes('visibility:hidden')) return;
    const name = (radio.attr('name') || '').trim();
    if (!name) return;
    const id = (radio.attr('id') || '').trim();
    const value = radio.attr('value') ?? '';
    const checked = radio.attr('checked') !== undefined;
    const parentSnippet = `${radio.parent().attr('onclick') || ''} ${radio.parent().attr('onchange') || ''}`;
    const snippet = `${radio.attr('onclick') || ''} ${radio.attr('onchange') || ''} ${parentSnippet}`;
    const pb = extractAspNetPostBack(snippet);
    const nextEl = radio.next();
    const nextTag = nextEl.prop('tagName')?.toLowerCase() || '';
    const siblingText =
      (nextTag === 'label' || nextTag === 'span')
        ? nextEl.text().replace(/\s+/g, ' ').trim()
        : (el.nextSibling && el.nextSibling.type === 'text'
            ? String(el.nextSibling.data || '').replace(/\s+/g, ' ').trim()
            : '');
    const wrappedLabel = radio.closest('label').text().replace(/\s+/g, ' ').trim();
    const optLabel = findLabelForId(id) || wrappedLabel || siblingText || cleanIdentifierLabel(value);
    if (!radioMap.has(name)) {
      radioMap.set(name, { firstEl: radio, options: [] });
    }
    radioMap.get(name)!.options.push({
      value,
      label: optLabel,
      checked,
      triggersPostBack: pb.triggersPostBack,
      postBackTarget: pb.postBackTarget,
      postBackArgument: pb.postBackArgument || undefined,
    });
  });

  const resolveRadioGroupLabel = (
    firstRadio: cheerio.Cheerio<any>,
    name: string,
    options: FormRadioOption[],
  ): string => {
    const optionLabels = new Set(options.map((o) => o.label.trim().toLowerCase()));
    const isMeaningfulGroupLabel = (text: string): boolean => {
      if (!text || text.length < 3 || text.length > 50) return false;
      const letterCount = (text.match(/\p{L}/gu) || []).length;
      if (letterCount < 2) return false;
      return !optionLabels.has(text.toLowerCase());
    };
    const radioTable = firstRadio.closest('table');
    const hasMultiRadioTable = radioTable.length > 0 && radioTable.find('input[type="radio" i]').length > 1;
    const anchor = hasMultiRadioTable ? radioTable : firstRadio;
    const prevText = anchor.prev().text().replace(/\s+/g, ' ').trim().replace(/[:*\s]+$/, '');
    if (isMeaningfulGroupLabel(prevText)) {
      return prevText;
    }
    const row = anchor.parent().closest('tr, div.form-group, div.row, fieldset');
    if (row.length) {
      const legend = row.find('legend').first().text().replace(/\s+/g, ' ').trim();
      if (isMeaningfulGroupLabel(legend)) {
        return legend;
      }
      let matched = '';
      row.find('label, th, span[id*="lbl" i], td:first-child').each((_, candidate) => {
        const cand = $(candidate);
        if (hasMultiRadioTable && cand.parents('table').is(radioTable)) return;
        const txt = cand.text().replace(/\s+/g, ' ').trim().replace(/[:*\s]+$/, '');
        if (isMeaningfulGroupLabel(txt)) {
          matched = txt;
          return false;
        }
        return undefined;
      });
      if (matched) return matched;
    }
    const fallback = cleanIdentifierLabel(name);
    return isMeaningfulGroupLabel(fallback) ? fallback : 'Search By';
  };

  const radioGroups: FormRadioGroup[] = Array.from(radioMap.entries()).map(([name, info]) => ({
    name,
    label: resolveRadioGroupLabel(info.firstEl, name, info.options),
    options: info.options,
    selectedValue: (info.options.find((o) => o.checked) ?? info.options[0])?.value || '',
  }));

  const textFields: FormTextField[] = [];
  scope.find('input').each((_, el) => {
    const input = $(el);
    const type = (input.attr('type') || 'text').toLowerCase();
    if (!['text', 'number', 'date', 'search', 'tel'].includes(type)) return;
    if (input.attr('hidden') !== undefined) return;
    const style = (input.attr('style') || '').toLowerCase().replace(/\s+/g, '');
    if (style.includes('display:none') || style.includes('visibility:hidden')) return;
    const name = (input.attr('name') || '').trim();
    if (!name) return;
    const id = (input.attr('id') || '').trim();
    const label = resolveFieldLabel(input, id, name);
    const captchaHay = `${name} ${id} ${label} ${input.attr('placeholder') || ''} ${input.attr('aria-label') || ''} ${input.attr('title') || ''}`.toLowerCase();
    const isCaptchaField =
      captchaHay.includes('captcha') ||
      captchaHay.includes('security code') ||
      captchaHay.includes('verification code') ||
      captchaHay.includes('enter code') ||
      captchaHay.includes('कैप्चा') ||
      captchaHay.includes('सुरक्षा कोड') ||
      captchaHay.includes('सत्यापन कोड') ||
      captchaHay.includes('कोड दर्ज');
    textFields.push({
      name,
      id,
      label,
      value: input.attr('value') || '',
      placeholder: (input.attr('placeholder') || '').trim(),
      isCaptchaField,
    });
  });

  const captchaRefreshControl = detectCaptchaRefreshControl($);
  const submitButtons: FormSubmitButton[] = [];
  const seenBtns = new Set<string>();
  scope.find('input, button').each((_, el) => {
    const btn = $(el);
    const type = (btn.attr('type') || '').toLowerCase();
    if (type !== 'submit') return;
    const style = (btn.attr('style') || '').toLowerCase().replace(/\s+/g, '');
    if (style.includes('display:none') || style.includes('visibility:hidden')) return;
    const name = (btn.attr('name') || '').trim();
    if (captchaRefreshControl && name === captchaRefreshControl.target) return;
    const value = (btn.attr('value') || btn.text() || '').trim();
    const label = value || cleanIdentifierLabel(name);
    if (!label) return;
    const key = `${name}:${value}`;
    if (!seenBtns.has(key)) {
      seenBtns.add(key);
      submitButtons.push({ name, value, label });
    }
  });

  // Also capture ASP.NET postback submit anchor buttons (Search/Submit/View/Show/Check/Nakal)
  $('a[href*="__doPostBack"]').each((_, el) => {
    const link = $(el);
    const href = link.attr('href') || '';
    const match = /__doPostBack\(\s*'([^']*)'\s*,\s*'([^']*)'\s*\)/i.exec(href);
    if (!match) return;
    const target = match[1];
    const arg = match[2];
    if (captchaRefreshControl && target === captchaRefreshControl.target) return;
    const label = link.text().replace(/\s+/g, ' ').trim();
    if (
      label.length >= 2 &&
      label.length <= 40 &&
      /(search|submit|view|show|check|nakal)/i.test(label)
    ) {
      const key = `pb:${target}:${arg}`;
      if (!seenBtns.has(key)) {
        seenBtns.add(key);
        submitButtons.push({
          name: target,
          value: label,
          label,
          isPostBackLink: true,
          postBackTarget: target,
          postBackArgument: arg,
        });
      }
    }
  });

  // Result tables (properly excluding outer layout tables that contain nested tables or form inputs)
  const tables: ParsedResultTable[] = [];
  $('table').each((_, el) => {
    const table = $(el);
    if (table.find('table, select, input[type="text"], input[type="search"]').length > 0) return;
    const rows = table.find('tr');
    if (rows.length < 2) return;
    const headers: string[] = [];
    rows
      .first()
      .find('th, td')
      .each((__, cell) => {
        headers.push($(cell).text().replace(/\s+/g, ' ').trim());
      });
    if (headers.length === 0 || headers.every((h) => !h)) return;
    const dataRows: string[][] = [];
    const rowLinks: ParsedActionLink[] = [];
    rows.slice(1).each((__, tr) => {
      const cells: string[] = [];
      $(tr)
        .find('td, th')
        .each((___, cell) => {
          cells.push($(cell).text().replace(/\s+/g, ' ').trim());
        });
      if (cells.some((c) => Boolean(c))) {
        dataRows.push(cells);
      }
      $(tr)
        .find('a')
        .each((___, a) => {
          const el = $(a);
          const rawHref = el.attr('href') || '';
          const onclick = el.attr('onclick') || '';
          const winOpenMatch = /window\.open\(\s*['"]([^'"]+)['"]/i.exec(`${rawHref} ${onclick}`);
          const abs = winOpenMatch
            ? resolveAbsUrl(currentUrl, winOpenMatch[1])
            : resolveAbsUrl(currentUrl, rawHref);
          const safeAbs = abs ? tryValidatePortalUrl(abs) : null;
          if (safeAbs) {
            rowLinks.push({ label: el.text().trim() || 'Open', url: safeAbs });
          }
        });
    });
    if (dataRows.length > 0) {
      const prevEl = table.prev();
      const prevHeading =
        prevEl.length && ['h1', 'h2', 'h3', 'h4', 'strong'].includes(prevEl.prop('tagName')?.toLowerCase() || '')
          ? prevEl.text().replace(/\s+/g, ' ').trim()
          : '';
      const title = table.find('caption').first().text().trim() || prevHeading;
      tables.push({
        title,
        headers,
        rows: dataRows.slice(0, 250),
        rowLinks: rowLinks.slice(0, 30),
      });
    }
  });

  // Actionable PDF / Deed / Print / window.open Nakal links discovered on page
  const actionLinks: ParsedActionLink[] = [];
  const seenActionUrls = new Set<string>();
  $(
    'a[href$=".pdf" i], a[href*="ShowDeed" i], a[href*="Nakal" i], a[href*="Print" i], a[onclick*="window.open" i], a[href*="window.open" i]',
  ).each((_, el) => {
    if (actionLinks.length >= 20) return;
    const a = $(el);
    const rawHref = a.attr('href') || '';
    const onclick = a.attr('onclick') || '';
    const winOpenMatch = /window\.open\(\s*['"]([^'"]+)['"]/i.exec(`${rawHref} ${onclick}`);
    const abs = winOpenMatch
      ? resolveAbsUrl(currentUrl, winOpenMatch[1])
      : resolveAbsUrl(currentUrl, rawHref);
    const safeAbs = abs ? tryValidatePortalUrl(abs) : null;
    const label = a.text().replace(/\s+/g, ' ').trim();
    if (safeAbs && label.length >= 2 && label.length <= 60 && !seenActionUrls.has(safeAbs)) {
      seenActionUrls.add(safeAbs);
      actionLinks.push({ label, url: safeAbs });
    }
  });

  // Captcha image resolution (explicit selectors, then proximity around captcha input, then text prompt)
  const candidateSrcs: string[] = [];
  const pushCandidate = (src: string) => {
    const trimmed = src.trim();
    if (trimmed && !candidateSrcs.includes(trimmed)) {
      candidateSrcs.push(trimmed);
    }
  };

  // Never match bare "nic"/"gov" against full URLs because jamabandi.nic.in contains "nic"
  const hardDecorationTokens = [
    'logo',
    'emblem',
    'ashoka',
    'header',
    'footer',
    'banner',
    'calendar',
    'audio',
    'speaker',
    'sound',
    'webresource.axd',
    'scriptresource.axd',
    'nic-logo',
    'nic_logo',
    'gov-logo',
    'gov_logo',
    '.svg',
  ];
  const controlTokens = ['refresh', 'reload', 'reset', 'arrow'];
  const explicitCaptchaTokens = [
    'captcha',
    'cimage',
    'verify',
    'verifyimage',
    'secimg',
    'random',
    'randimg',
    'security',
    'turing',
    'generatecaptcha',
    'getcaptcha',
    'getcap',
    'showcaptcha',
    'botdetect',
    'drawtext',
    'drawimage',
    'capimg',
    'cap.aspx',
    'captchacode',
    'captchaimg',
    'codeimg',
    'codeimage',
    'code.aspx',
    'jpegimage',
    'kaptcha',
    'imagehandler',
    'validate',
    'image.aspx',
    'img.aspx',
    'img.ashx',
    '.ashx',
    'captchaimage.axd',
    '.axd',
    'imgcode',
    'imgcap',
  ];
  const urlPathLower = (rawSrc: string) => {
    const trimmed = rawSrc.trim();
    if (/^data:/i.test(trimmed)) return '';
    return trimmed.replace(/^https?:\/\/[^/]+/i, '').toLowerCase();
  };
  const isExplicitCaptcha = (el: cheerio.Cheerio<any>) => {
    const pathPart = urlPathLower(el.attr('src') || '');
    const meta = `${el.attr('id') || ''} ${el.attr('name') || ''} ${pathPart} ${el.attr('class') || ''} ${el.attr('title') || ''}`.toLowerCase();
    if (hardDecorationTokens.some((t) => meta.includes(t))) return false;
    return explicitCaptchaTokens.some((t) => meta.includes(t));
  };
  const isDecorationOrControl = (el: cheerio.Cheerio<any>) => {
    const pathPart = urlPathLower(el.attr('src') || '');
    const idNamePathClass = `${pathPart} ${el.attr('id') || ''} ${el.attr('name') || ''} ${el.attr('class') || ''}`.toLowerCase();
    const metaWithAlt = `${idNamePathClass} ${el.attr('alt') || ''}`.toLowerCase();
    if (hardDecorationTokens.some((t) => metaWithAlt.includes(t))) return true;
    // Allow explicit CAPTCHA images whose alt text says e.g. "Click to reload" / "Refresh code"
    if (explicitCaptchaTokens.some((t) => idNamePathClass.includes(t)) && !controlTokens.some((t) => idNamePathClass.includes(t))) {
      return false;
    }
    return controlTokens.some((t) => metaWithAlt.includes(t));
  };

  $('img, input[type="image"]').each((_, el) => {
    const img = $(el);
    if (isDecorationOrControl(img)) return;
    if (isExplicitCaptcha(img)) {
      pushCandidate(img.attr('src') || '');
    } else {
      const alt = (img.attr('alt') || '').toLowerCase();
      if (explicitCaptchaTokens.some((t) => alt.includes(t))) {
        pushCandidate(img.attr('src') || '');
      }
    }
  });

  // Proximity search near detected captcha input fields
  for (const field of textFields.filter((f) => f.isCaptchaField)) {
    const inputEl = field.id
      ? $(`#${field.id.replace(/([^\w-])/g, '\\$1')}`).first()
      : $('input').filter((_, el) => $(el).attr('name') === field.name).first();
    let parent = inputEl.parent();
    for (let depth = 0; depth < 5 && parent.length; depth += 1) {
      parent.find('img, input[type="image"]').each((_, imgEl) => {
        const img = $(imgEl);
        if (!isDecorationOrControl(img)) {
          pushCandidate(img.attr('src') || '');
        }
      });
      parent = parent.parent();
    }
  }

  let captchaImageUrl: string | null = null;
  let captchaImageDataUrl: string | null = null;
  for (const rawSrc of candidateSrcs.slice(0, 12)) {
    const rawResolved = rawSrc.startsWith('data:image/') ? rawSrc : resolveAbsUrl(currentUrl, rawSrc);
    if (!rawResolved) continue;
    const resolved = rawResolved.startsWith('data:image/')
      ? rawResolved
      : (upgradeOfficialHttpToHttps(rawResolved) ?? rawResolved);
    if (!captchaImageUrl) captchaImageUrl = resolved;
    if (fetchCaptchaImage) {
      const dataUrl = await fetchCaptchaImageAsDataUrl(session, resolved, currentUrl);
      if (dataUrl) {
        captchaImageUrl = resolved;
        captchaImageDataUrl = dataUrl;
        break;
      }
    }
  }

  let captchaTextPrompt: string | null = null;
  if (!captchaImageUrl) {
    $(
      'span[id*="captcha" i], label[id*="captcha" i], div[id*="captcha" i], span[class*="captcha" i], span[id*="lblCode" i], span[id*="lblCap" i]',
    ).each((_, el) => {
      if (captchaTextPrompt) return;
      const text = $(el).text().replace(/\s+/g, ' ').trim();
      if (text.length >= 2 && text.length <= 32 && !text.toLowerCase().includes('enter captcha')) {
        captchaTextPrompt = text;
      }
    });
  }

  const notice =
    $(
      'span[id*="lblMsg" i], span[id*="lblError" i], span[id*="lblMessage" i], .alert-danger, .alert-warning, .alert-info, span[style*="red" i], font[color="red" i]',
    )
      .first()
      .text()
      .replace(/\s+/g, ' ')
      .trim() || null;

  const realChallengePresent = Boolean(
    (captchaImageDataUrl && captchaImageDataUrl.startsWith('data:image/')) || captchaTextPrompt,
  );
  const captchaState = deriveCaptchaState(
    {
      captchaImageDataUrl,
      captchaImageUrl,
      captchaTextPrompt,
      textFields,
      tables,
      serverNotice: notice,
    },
    parseOptions,
  );
  recordSessionTokenRefresh(session, {
    captchaState,
    challengePresent: realChallengePresent,
    bumpRevision: realChallengePresent || Boolean(parseOptions?.hadSubmittedCaptcha),
  });

  return {
    currentUrl,
    formActionUrl,
    pageTitle,
    hiddenFields,
    selectFields,
    radioGroups,
    textFields,
    submitButtons,
    captchaImageDataUrl,
    captchaImageUrl,
    captchaTextPrompt,
    captchaRefreshTarget: captchaRefreshControl?.target ?? null,
    captchaRefreshArgument: captchaRefreshControl?.argument ?? '',
    captchaState,
    captchaChallengeRevision: session.challengeRevision,
    fetchDurationMs,
    cachedDropdownCount: 0,
    tables,
    actionLinks,
    serverNotice: notice,
  };
}

export function escapeHtml(input: string): string {
  return input
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function tryValidatePortalUrl(rawUrl: string): string | null {
  try {
    return validatePortalUrl(rawUrl);
  } catch {
    return null;
  }
}

async function fetchPortalWithSafeRedirects(
  session: SessionRecord,
  initialUrl: string,
  init: {
    method: 'GET' | 'POST';
    headers?: Record<string, string>;
    body?: string;
  },
  timeoutMs = 6000,
): Promise<{ response: Response; finalUrl: string }> {
  let currentUrl = validatePortalUrl(initialUrl);
  let method = init.method;
  let body = init.body;
  let customHeaders: Record<string, string> = { ...(init.headers || {}) };
  const visited = new Set<string>([currentUrl]);

  for (let hop = 0; hop < 5; hop += 1) {
    const cookieHeader = cookieHeaderForUrl(session, currentUrl);
    const controller = new AbortController();
    session.activeControllers.add(controller);
    const timer = setTimeout(() => controller.abort(), timeoutMs);

    let res: Response;
    try {
      res = await fetch(currentUrl, {
        method,
        headers: {
          'User-Agent': DESKTOP_USER_AGENT,
          'Accept-Language': 'en-US,en;q=0.9',
          ...customHeaders,
          ...(cookieHeader ? { Cookie: cookieHeader } : {}),
        },
        body: method === 'POST' ? body : undefined,
        signal: controller.signal,
        redirect: 'manual',
      });
    } catch (err) {
      if (err instanceof Error && (err.name === 'AbortError' || controller.signal.aborted)) {
        throw new Error(
          `Connection to jamabandi.nic.in timed out after ${Math.round(timeoutMs / 1000)}s`,
          { cause: err },
        );
      }
      throw err;
    } finally {
      clearTimeout(timer);
      session.activeControllers.delete(controller);
    }

    saveSetCookies(session, currentUrl, res.headers);

    if (res.status >= 300 && res.status < 400) {
      const loc = res.headers.get('location');
      if (!loc) return { response: res, finalUrl: currentUrl };
      const nextRaw = resolveAbsUrl(currentUrl, loc);
      if (!nextRaw) throw new Error('Invalid redirect target from portal');
      const prevHost = new URL(currentUrl).hostname.toLowerCase();
      const prevOrigin = new URL(currentUrl).origin;
      const nextUrl = validatePortalUrl(nextRaw);
      const nextOrigin = new URL(nextUrl).origin;
      const nextHost = new URL(nextUrl).hostname.toLowerCase();
      if (visited.has(nextUrl)) {
        throw new Error('Redirect loop detected from jamabandi.nic.in');
      }
      visited.add(nextUrl);
      if ((res.status === 307 || res.status === 308) && method === 'POST' && prevOrigin !== nextOrigin) {
        throw new Error('Blocked cross-origin POST redirect from portal');
      }
      if (prevOrigin !== nextOrigin || !hostsSharePortalSession(prevHost, nextHost)) {
        customHeaders = stripSensitiveHeadersForCrossHost(customHeaders);
      }
      currentUrl = nextUrl;
      if (res.status === 303 || ((res.status === 301 || res.status === 302) && method === 'POST')) {
        method = 'GET';
        body = undefined;
        customHeaders = stripBodyHeadersForGetRedirect(customHeaders);
      }
      continue;
    }

    return { response: res, finalUrl: currentUrl };
  }

  throw new Error('Too many redirects from jamabandi.nic.in');
}

export function rewriteHtmlForEmbed(html: string, finalUrl: string, sessionId: string): string {
  const $ = cheerio.load(html);
  const encSession = encodeURIComponent(sessionId);

  $('meta[http-equiv]').each((_, el) => {
    const eq = ($(el).attr('http-equiv') || '').toLowerCase();
    if (eq === 'x-frame-options' || eq === 'content-security-policy') {
      $(el).remove();
    }
  });
  $('base').remove();

  const rewriteFrameHref = (raw?: string | null): { url: string; external: boolean } | null => {
    if (!raw) return null;
    const trimmed = raw.trim();
    if (
      !trimmed ||
      trimmed === '#' ||
      trimmed.startsWith('javascript:') ||
      trimmed.startsWith('mailto:') ||
      trimmed.startsWith('tel:')
    ) {
      return null;
    }
    const abs = resolveAbsUrl(finalUrl, trimmed);
    if (!abs) return null;
    const safe = tryValidatePortalUrl(abs);
    if (safe) {
      return {
        url: `/api/portal/frame?sessionId=${encSession}&url=${encodeURIComponent(safe)}`,
        external: false,
      };
    }
    return { url: abs, external: true };
  };

  const rewriteAssetUrl = (raw?: string | null): string | null => {
    if (!raw) return null;
    const trimmed = raw.trim();
    if (!trimmed || trimmed.startsWith('data:') || trimmed.startsWith('blob:')) return null;
    const abs = resolveAbsUrl(finalUrl, trimmed);
    if (!abs) return null;
    const safe = upgradeOfficialHttpToHttps(abs);
    if (!safe) return null;
    return `/api/portal/asset?sessionId=${encSession}&url=${encodeURIComponent(safe)}`;
  };

  $('a[href], area[href]').each((_, el) => {
    const node = $(el);
    const rewritten = rewriteFrameHref(node.attr('href'));
    if (!rewritten) return;
    node.attr('href', rewritten.url);
    if (rewritten.external) {
      node.attr('target', '_blank');
      node.attr('rel', 'noopener noreferrer');
    } else if (node.attr('target') === '_top' || node.attr('target') === '_parent') {
      node.attr('target', '_self');
    }
  });

  $('form').each((_, el) => {
    const form = $(el);
    const rawAction = form.attr('action') || finalUrl;
    const absAction = resolveAbsUrl(finalUrl, rawAction) || finalUrl;
    const safeAction = tryValidatePortalUrl(absAction);
    if (!safeAction) return;

    const method = (form.attr('method') || 'get').trim().toLowerCase();
    if (method === 'get') {
      // HTML GET forms strip query parameters from `action`, so pass proxy params as hidden inputs
      form.attr('action', '/api/portal/frame');
      form.find('input[name="sessionId"], input[name="url"]').remove();
      form.prepend(
        `<input type="hidden" name="sessionId" value="${escapeHtml(sessionId)}" />` +
          `<input type="hidden" name="url" value="${escapeHtml(safeAction)}" />`,
      );
    } else {
      form.attr(
        'action',
        `/api/portal/frame?sessionId=${encSession}&url=${encodeURIComponent(safeAction)}`,
      );
    }
  });

  $('iframe[src], frame[src]').each((_, el) => {
    const node = $(el);
    const rewritten = rewriteFrameHref(node.attr('src'));
    if (rewritten && !rewritten.external) {
      node.attr('src', rewritten.url);
    }
  });

  $('img[src], input[src], script[src], source[src], embed[src]').each((_, el) => {
    const node = $(el);
    const next = rewriteAssetUrl(node.attr('src'));
    if (next) node.attr('src', next);
  });

  $('link[href]').each((_, el) => {
    const node = $(el);
    const next = rewriteAssetUrl(node.attr('href'));
    if (next) node.attr('href', next);
  });

  $('[style]').each((_, el) => {
    const styleVal = $(el).attr('style');
    if (!styleVal || !styleVal.includes('url(')) return;
    const rewrittenInline = styleVal.replace(/url\(\s*(['"]?)([^)'"\s]+)\1\s*\)/gi, (full, quote, raw) => {
      const next = rewriteAssetUrl(raw);
      return next ? `url(${quote}${next}${quote})` : full;
    });
    $(el).attr('style', rewrittenInline);
  });

  $('style').each((_, el) => {
    const css = $(el).html();
    if (!css) return;
    const rewrittenCss = css.replace(/url\(\s*(['"]?)([^)'"\s]+)\1\s*\)/gi, (full, quote, raw) => {
      const next = rewriteAssetUrl(raw);
      return next ? `url(${quote}${next}${quote})` : full;
    });
    $(el).html(rewrittenCss);
  });

  const safeJsonBase = JSON.stringify(finalUrl).replace(/</g, '\\u003c');
  const safeJsonSid = JSON.stringify(sessionId).replace(/</g, '\\u003c');
  const runtimeShim = `<script data-jamabandi-shim="1">(function(){
var BASE_URL=${safeJsonBase};
var SID=${safeJsonSid};
var HOSTS=['jamabandi.nic.in','www.jamabandi.nic.in','haris.jamabandi.nic.in','halris.jamabandi.nic.in'];
function toProxy(raw,forceFrame){
  if(!raw||typeof raw!=='string')return raw;
  var t=raw.trim();
  if(!t||t.indexOf('/api/portal/')===0||t.indexOf(location.origin+'/api/portal/')===0||t.indexOf('data:')===0||t.indexOf('blob:')===0||t.indexOf('javascript:')===0)return raw;
  try{
    var u=new URL(t,BASE_URL);
    var nh=u.hostname.toLowerCase().replace(/\\.$/,'');
    var p=u.pathname.toLowerCase();
    var isFrame=!!forceFrame||/\\.aspx?$/i.test(p)||p.indexOf('/land')!==-1&&p.indexOf('.ashx')===-1&&p.indexOf('.axd')===-1&&!/\\.(png|jpe?g|gif|webp|svg|css|js|woff2?|ttf|eot)$/i.test(p);
    if(!isFrame&&u.protocol==='http:'&&!u.username&&!u.password&&(!u.port||u.port==='80')&&HOSTS.indexOf(nh)!==-1){
      u.protocol='https:';u.port='';
    }
    if(u.protocol!=='https:'||u.username||u.password||(u.port&&u.port!=='443'))return raw;
    if(HOSTS.indexOf(nh)===-1)return raw;
    var ep=isFrame?'/api/portal/frame':'/api/portal/asset';
    return ep+'?sessionId='+encodeURIComponent(SID)+'&url='+encodeURIComponent(u.toString());
  }catch(e){return raw;}
}
if(typeof window.fetch==='function'){
  var origFetch=window.fetch;
  window.fetch=function(input,init){
    if(typeof input==='string'){
      var m=(init&&init.method?String(init.method):'GET').toUpperCase();
      input=toProxy(input,m==='POST');
    }else if(input&&typeof Request!=='undefined'&&input instanceof Request){
      var rm=(input.method||'GET').toUpperCase();
      var mapped=toProxy(input.url,rm==='POST');
      if(mapped!==input.url){input=new Request(mapped,input);}
    }
    return origFetch.call(this,input,init);
  };
}
if(typeof XMLHttpRequest!=='undefined'){
  var origOpen=XMLHttpRequest.prototype.open;
  XMLHttpRequest.prototype.open=function(method,url){
    var m=(method?String(method):'GET').toUpperCase();
    var args=Array.prototype.slice.call(arguments);
    args[1]=toProxy(url,m==='POST');
    return origOpen.apply(this,args);
  };
}
if(typeof window.open==='function'){
  var origWinOpen=window.open;
  window.open=function(url,name,specs){
    var nextUrl=typeof url==='string'?toProxy(url,true):url;
    return origWinOpen.call(this,nextUrl,name,specs);
  };
}
try{
  var imgDesc=Object.getOwnPropertyDescriptor(HTMLImageElement.prototype,'src');
  if(imgDesc&&imgDesc.set&&imgDesc.get){
    Object.defineProperty(HTMLImageElement.prototype,'src',{
      configurable:true,
      enumerable:true,
      get:function(){return imgDesc.get.call(this);},
      set:function(v){imgDesc.set.call(this,toProxy(v,false));}
    });
  }
}catch(e){}
function hardenInputs(){
  try{
    var inputs=document.querySelectorAll("input[type='text'],input:not([type])");
    for(var i=0;i<inputs.length;i++){
      var inp=inputs[i];
      var m=((inp.id||'')+' '+(inp.name||'')+' '+(inp.placeholder||'')).toLowerCase();
      if(m.indexOf('captcha')!==-1||m.indexOf('txtcode')!==-1||m.indexOf('verif')!==-1){
        inp.setAttribute('autocomplete','off');
        inp.setAttribute('autocorrect','off');
        inp.setAttribute('autocapitalize','off');
        inp.setAttribute('spellcheck','false');
        if(!inp.__jbTrim){
          inp.__jbTrim=true;
          inp.addEventListener('blur',function(){if(typeof this.value==='string'){var tr=this.value.trim();if(tr!==this.value)this.value=tr;}});
        }
      }
    }
  }catch(e){}
}
function upgradeOfficialHttpImages(){
  try{
    var imgs=document.querySelectorAll('img,input[type="image"]');
    for(var i=0;i<imgs.length;i++){
      var img=imgs[i];
      var cur=img.getAttribute('src')||'';
      if(/^http:\\/\\//i.test(cur)){
        var next=toProxy(cur,false);
        if(next&&next!==cur)img.setAttribute('src',next);
      }else if(img.tagName==='IMG'&&img.complete&&img.naturalWidth===0&&!img.__jbCapRetried){
        var meta=((img.id||'')+' '+cur+' '+(img.alt||'')+' '+(img.className||'')).toLowerCase();
        if(meta.indexOf('captcha')!==-1||meta.indexOf('cimage')!==-1||meta.indexOf('verify')!==-1||meta.indexOf('secimg')!==-1||meta.indexOf('capimg')!==-1||meta.indexOf('.ashx')!==-1||meta.indexOf('captchaimage')!==-1){
          img.__jbCapRetried=true;
          if(cur.indexOf('/api/portal/asset')===0){
            var pu=new URL(cur,'https://proxy.local');
            var inner=new URL(pu.searchParams.get('url')||BASE_URL);
            inner.searchParams.set('_t',String(Date.now()));
            pu.searchParams.set('url',inner.toString());
            img.src=pu.pathname+pu.search;
          }else if(cur){
            img.src=toProxy(cur+(cur.indexOf('?')!==-1?'&':'?')+'_t='+Date.now(),false);
          }
        }
      }
    }
  }catch(e){}
}
function onPortalDomReady(){
  hardenInputs();
  upgradeOfficialHttpImages();
  try{
    if(window.Sys&&Sys.WebForms&&Sys.WebForms.PageRequestManager){
      var prm=Sys.WebForms.PageRequestManager.getInstance();
      if(prm&&prm.add_endRequest&&!window.__jbCapPrmBound){
        window.__jbCapPrmBound=true;
        prm.add_endRequest(function(){setTimeout(function(){hardenInputs();upgradeOfficialHttpImages();},180);});
      }
    }
  }catch(e){}
}
window.addEventListener('DOMContentLoaded',onPortalDomReady);
window.addEventListener('load',upgradeOfficialHttpImages);
window.addEventListener('message',function(ev){
  if((ev.origin!==location.origin&&ev.source!==window.parent)||!ev.data||ev.data.type!=='jamabandi:refresh-captcha')return;
  var inputs=document.querySelectorAll("input[type='text'],input:not([type])");
  for(var j=0;j<inputs.length;j++){
    var inp=inputs[j];
    var im=((inp.id||'')+' '+(inp.name||'')+' '+(inp.placeholder||'')).toLowerCase();
    if(im.indexOf('captcha')!==-1||im.indexOf('txtcode')!==-1){inp.value='';}
  }
  var btn=document.querySelector("input[id*='refresh' i],input[name*='refresh' i],img[id*='refresh' i],img[alt*='refresh' i],a[id*='refresh' i],button[id*='refresh' i],a[onclick*='captcha' i],img[onclick*='captcha' i]");
  if(btn){try{btn.click();}catch(e){}return;}
  var imgs=document.querySelectorAll('img');
  for(var i=0;i<imgs.length;i++){
    var img=imgs[i];
    var cur=img.getAttribute('src')||'';
    var idPathClass=((img.id||'')+' '+cur+' '+(img.className||'')).toLowerCase();
    var meta=(idPathClass+' '+(img.alt||'')).toLowerCase();
    if(idPathClass.indexOf('refresh')!==-1||idPathClass.indexOf('reload')!==-1||meta.indexOf('logo')!==-1)continue;
    if(meta.indexOf('captcha')!==-1||meta.indexOf('cimage')!==-1||meta.indexOf('verify')!==-1||meta.indexOf('secimg')!==-1||meta.indexOf('capimg')!==-1||meta.indexOf('.ashx')!==-1||meta.indexOf('captchaimage')!==-1){
      if(cur.indexOf('/api/portal/asset')===0){
        var pu=new URL(cur,'https://proxy.local');
        var inner=new URL(pu.searchParams.get('url')||BASE_URL);
        inner.searchParams.set('_t',String(Date.now()));
        pu.searchParams.set('url',inner.toString());
        img.src=pu.pathname+pu.search;
      }else if(cur){
        img.src=toProxy(cur+(cur.indexOf('?')!==-1?'&':'?')+'_t='+Date.now(),false);
      }
    }
  }
});
(function(){
  if(window.parent===window)return;
  var active=false,armed=false,cancelled=false,sx=0,sy=0,oy=0;
  function send(phase,dy){try{window.parent.postMessage({type:'jamabandi:pull-refresh',phase:phase,dy:dy||0},location.origin);}catch(e){}}
  window.addEventListener('touchstart',function(ev){
    if(document.getElementById('__jb_sel_overlay')){cancelled=true;return;}
    if(ev.touches.length!==1){cancelled=true;if(active){active=false;armed=false;send('cancel',0);}return;}
    active=false;armed=false;
    var scrollTop=window.pageYOffset||document.documentElement.scrollTop||document.body.scrollTop||0;
    cancelled=scrollTop>0;
    sx=ev.touches[0].clientX;sy=ev.touches[0].clientY;
  },{passive:true});
  window.addEventListener('touchmove',function(ev){
    if(document.getElementById('__jb_sel_overlay')){cancelled=true;if(active){active=false;armed=false;send('cancel',0);}return;}
    if(ev.touches.length!==1){cancelled=true;if(active){active=false;armed=false;send('cancel',0);}return;}
    if(cancelled)return;
    var cx=ev.touches[0].clientX,cy=ev.touches[0].clientY;
    var dx=cx-sx,dy=cy-sy;
    if(!active){
      var st=window.pageYOffset||document.documentElement.scrollTop||document.body.scrollTop||0;
      if(st>0||dy<-10||(Math.abs(dx)>10&&Math.abs(dx)>Math.abs(dy))){cancelled=true;return;}
      if(dy>20&&dy>Math.abs(dx)*1.6){active=true;oy=cy;}
    }
    if(active){
      var pullDy=Math.max(0,cy-oy);
      armed=pullDy>0;
      send('pull',pullDy);
    }
  },{passive:true});
  window.addEventListener('touchend',function(){
    if(active&&armed){send('release',0);}else if(active){send('cancel',0);}
    active=false;armed=false;
  },{passive:true});
  window.addEventListener('touchcancel',function(){
    if(active){send('cancel',0);}
    active=false;armed=false;
  },{passive:true});
})();
(function(){
  if(window.__jbSelectPickerReady)return;
  window.__jbSelectPickerReady=true;
  var CHUNK=150;
  var cleanupActive=null;
  function getLabel(sel){
    if(sel.id){var lb=document.querySelector('label[for="'+sel.id.replace(/"/g,'\\\\"')+'"]');if(lb&&lb.textContent)return lb.textContent.trim();}
    var row=sel.closest&&sel.closest('tr,div.form-group,div.row');
    if(row){var l=row.querySelector('label,th,span[id*="lbl" i]');if(l&&l.textContent&&l.textContent.trim().length<=60)return l.textContent.replace(/[:*\\s]+$/,'').trim();}
    var raw=(sel.getAttribute('aria-label')||sel.name||'Select Option').split('$').pop().split('_').pop().replace(/^ddl/,'');
    return raw.replace(/([a-z])([A-Z])/g,'$1 $2').trim()||'Select Option';
  }
  function isAsyncBusy(){
    try{
      if(window.Sys&&Sys.WebForms&&Sys.WebForms.PageRequestManager){
        var prm=Sys.WebForms.PageRequestManager.getInstance();
        return !!(prm&&prm.get_isInAsyncPostBack&&prm.get_isInAsyncPostBack());
      }
    }catch(e){}
    return false;
  }
  function closeOverlay(){
    if(cleanupActive){try{cleanupActive();}catch(e){}cleanupActive=null;}
    var ex=document.getElementById('__jb_sel_overlay');if(ex&&ex.parentNode)ex.parentNode.removeChild(ex);
  }
  function openPicker(initialSel){
    closeOverlay();
    var selId=initialSel.id||'';
    var selName=initialSel.name||'';
    function getLiveSelect(){
      if(initialSel&&initialSel.isConnected)return initialSel;
      if(selId){var byId=document.getElementById(selId);if(byId&&byId.tagName==='SELECT')return byId;}
      if(selName){var byName=document.getElementsByName(selName);if(byName&&byName.length&&byName[0].tagName==='SELECT')return byName[0];}
      return initialSel;
    }
    try{var fs=getLiveSelect();if(fs&&typeof fs.focus==='function')fs.focus({preventScroll:true});}catch(e){}
    function readItems(sel){
      var opts=sel&&sel.options;
      if(!opts||!opts.length)return [];
      var out=[];
      for(var i=0;i<opts.length;i++){out.push({i:i,t:(opts[i].text||'').replace(/\\s+/g,' ').trim(),v:opts[i].value,d:!!opts[i].disabled});}
      return out;
    }
    var overlay=document.createElement('div');
    overlay.id='__jb_sel_overlay';
    overlay.setAttribute('data-jb-select-overlay','1');
    overlay.style.cssText='position:fixed;inset:0;z-index:2147483647;background:rgba(6,29,69,0.58);display:flex;align-items:flex-end;justify-content:center;padding:12px;box-sizing:border-box;font-family:system-ui,-apple-system,sans-serif;color-scheme:light;';
    var sheet=document.createElement('div');
    sheet.style.cssText='width:100%;max-width:520px;max-height:80vh;background:#ffffff;color:#111827;border-radius:16px;box-shadow:0 18px 48px rgba(0,0,0,0.35);display:flex;flex-direction:column;overflow:hidden;border:1px solid #d1d5db;';
    var hdr=document.createElement('div');
    hdr.style.cssText='display:flex;align-items:center;justify-content:space-between;gap:8px;padding:14px 16px;background:#f3f6f4;border-bottom:1px solid #e5e7eb;';
    var titleWrap=document.createElement('div');
    titleWrap.style.cssText='min-width:0;flex:1;';
    var ttl=document.createElement('div');
    ttl.textContent=getLabel(initialSel);
    ttl.style.cssText='font-size:15px;font-weight:700;color:#145a32;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;';
    var sub=document.createElement('div');
    sub.style.cssText='font-size:12px;color:#4b5563;margin-top:2px;';
    titleWrap.appendChild(ttl);titleWrap.appendChild(sub);
    var actions=document.createElement('div');
    actions.style.cssText='display:flex;align-items:center;gap:6px;flex-shrink:0;';
    var refreshBtn=document.createElement('button');
    refreshBtn.type='button';refreshBtn.textContent='Refresh';
    refreshBtn.style.cssText='padding:6px 10px;border-radius:8px;border:1px solid #145a32;background:#f0fdf4;color:#145a32;font-size:12px;font-weight:700;cursor:pointer;';
    var closeBtn=document.createElement('button');
    closeBtn.type='button';closeBtn.textContent='Close';
    closeBtn.style.cssText='padding:6px 12px;border-radius:8px;border:1px solid #cbd5e1;background:#ffffff;color:#111827;font-size:13px;font-weight:600;cursor:pointer;';
    closeBtn.onclick=closeOverlay;
    actions.appendChild(refreshBtn);actions.appendChild(closeBtn);
    hdr.appendChild(titleWrap);hdr.appendChild(actions);
    sheet.appendChild(hdr);
    var sw=document.createElement('div');
    sw.style.cssText='display:none;padding:10px 14px;border-bottom:1px solid #e5e7eb;background:#ffffff;';
    var search=document.createElement('input');
    search.type='search';
    search.setAttribute('autocomplete','off');
    search.style.cssText='width:100%;box-sizing:border-box;padding:10px 12px;border:1.5px solid #145a32;border-radius:10px;font-size:15px;background:#ffffff;color:#111827;outline:none;';
    sw.appendChild(search);sheet.appendChild(sw);
    var list=document.createElement('div');
    list.style.cssText='flex:1;overflow-y:auto;-webkit-overflow-scrolling:touch;padding:6px 8px;background:#ffffff;';
    sheet.appendChild(list);overlay.appendChild(sheet);
    var items=readItems(getLiveSelect());
    var filtered=items,shown=0,lastSig='';
    function computeSig(arr,selIdx){
      if(!arr.length)return '0|'+selIdx+'|'+isAsyncBusy();
      return arr.length+'|'+selIdx+'|'+arr[0].v+'|'+arr[arr.length-1].v+'|'+isAsyncBusy();
    }
    function syncSearchVisibility(){
      if(items.length>8){sw.style.display='block';search.placeholder='Search '+items.length+' options...';}
      else{sw.style.display='none';}
    }
    function render(reset){
      var live=getLiveSelect();
      if(reset){list.innerHTML='';shown=0;}
      var q=(items.length>8&&search)?(search.value||'').trim().toLowerCase():'';
      if(reset){filtered=q?items.filter(function(it){return it.t.toLowerCase().indexOf(q)!==-1;}):items;}
      var end=Math.min(shown+CHUNK,filtered.length);
      var frag=document.createDocumentFragment();
      var oldMore=list.querySelector('[data-jb-more]');if(oldMore)oldMore.remove();
      for(var k=shown;k<end;k++){
        var it=filtered[k];
        var row=document.createElement('button');
        row.type='button';row.disabled=it.d;
        var active=live.selectedIndex===it.i;
        row.style.cssText='width:100%;display:flex;align-items:center;justify-content:space-between;gap:10px;text-align:left;padding:12px 12px;margin:2px 0;border-radius:10px;border:1px solid '+(active?'#145a32':'transparent')+';background:'+(active?'#e8f5ee':'#ffffff')+';color:'+(it.d?'#9ca3af':'#111827')+';font-size:15px;font-weight:'+(active?'700':'400')+';cursor:pointer;';
        var sp=document.createElement('span');sp.textContent=it.t||it.v;sp.style.cssText='flex:1;word-break:break-word;';
        row.appendChild(sp);
        if(active){var mk=document.createElement('span');mk.textContent='✓';mk.style.cssText='color:#145a32;font-weight:800;';row.appendChild(mk);}
        (function(idx,val){
          row.onclick=function(){
            var target=getLiveSelect();
            var prev=target.selectedIndex;
            closeOverlay();
            target.selectedIndex=idx;target.value=val;
            if(prev!==idx){
              target.dispatchEvent(new Event('input',{bubbles:true}));
              target.dispatchEvent(new Event('change',{bubbles:true}));
            }
          };
        })(it.i,it.v);
        frag.appendChild(row);
      }
      shown=end;
      if(filtered.length===0){
        var em=document.createElement('div');em.textContent=q?'No matching options found.':'No options loaded yet.';
        em.style.cssText='padding:24px 12px;text-align:center;color:#6b7280;font-size:14px;';
        frag.appendChild(em);
      }else if(shown<filtered.length){
        var more=document.createElement('button');more.type='button';more.setAttribute('data-jb-more','1');
        more.textContent='Show more ('+(filtered.length-shown)+' remaining)';
        more.style.cssText='width:100%;padding:12px;margin:6px 0;border-radius:10px;border:1px solid #145a32;background:#f0fdf4;color:#145a32;font-size:14px;font-weight:700;cursor:pointer;';
        more.onclick=function(){render(false);};
        frag.appendChild(more);
      }
      if(!q&&items.length<=1){
        var info=document.createElement('div');
        info.style.cssText='margin:8px 2px 4px;padding:12px;border-radius:10px;border:1px solid #cbd5e1;background:#f8fafc;color:#334155;font-size:13px;line-height:1.45;';
        info.textContent=isAsyncBusy()
          ?'Loading options from jamabandi.nic.in… Please wait.'
          :'Only the placeholder option is currently loaded. Wait for the portal to finish updating, tap Refresh, or check that District, Tehsil, Village, Year, and Search By are selected.';
        frag.appendChild(info);
      }
      list.appendChild(frag);
      var optWord=items.length===1?'option':'options';
      sub.textContent=q
        ?(filtered.length+' matching of '+items.length+' '+optWord)
        :(isAsyncBusy()?'Loading from portal… ('+items.length+' '+optWord+')':(items.length+' '+optWord+(shown<filtered.length?' (showing '+shown+')':'')));
    }
    function refreshOptions(force){
      var live=getLiveSelect();
      var next=readItems(live);
      var sig=computeSig(next,live?live.selectedIndex:-1);
      if(!force&&sig===lastSig)return;
      lastSig=sig;items=next;ttl.textContent=getLabel(live);syncSearchVisibility();render(true);
    }
    refreshBtn.onclick=function(){refreshOptions(true);};
    syncSearchVisibility();
    lastSig=computeSig(items,getLiveSelect()?getLiveSelect().selectedIndex:-1);
    render(true);
    var dt=null;
    search.addEventListener('input',function(){clearTimeout(dt);dt=setTimeout(function(){render(true);},90);});
    var observer=null;
    try{
      var liveNow=getLiveSelect();
      if(window.MutationObserver&&liveNow){
        observer=new MutationObserver(function(){refreshOptions(false);});
        observer.observe(liveNow,{childList:true,subtree:true,attributes:true,attributeFilter:['disabled','selected']});
      }
    }catch(e){}
    var prmHandler=null,prmRef=null;
    try{
      if(window.Sys&&Sys.WebForms&&Sys.WebForms.PageRequestManager){
        prmRef=Sys.WebForms.PageRequestManager.getInstance();
        if(prmRef&&prmRef.add_endRequest){
          prmHandler=function(){setTimeout(function(){refreshOptions(true);},50);};
          prmRef.add_endRequest(prmHandler);
        }
      }
    }catch(e){}
    var pollCount=0;
    var pollTimer=setInterval(function(){
      pollCount++;
      if(pollCount>60){clearInterval(pollTimer);return;}
      if(items.length<=1||isAsyncBusy()){refreshOptions(false);}else{clearInterval(pollTimer);}
    },300);
    cleanupActive=function(){
      clearTimeout(dt);clearInterval(pollTimer);
      if(observer){try{observer.disconnect();}catch(e){}}
      if(prmRef&&prmHandler&&prmRef.remove_endRequest){try{prmRef.remove_endRequest(prmHandler);}catch(e){}}
    };
    overlay.addEventListener('click',function(ev){if(ev.target===overlay)closeOverlay();});
    document.body.appendChild(overlay);
    if(items.length>8){setTimeout(function(){try{search.focus();}catch(e){}},60);}
  }
  function shouldIntercept(sel){return sel&&sel.tagName==='SELECT'&&!sel.multiple&&!sel.disabled&&sel.options&&sel.options.length>0&&(sel.size||0)<=1;}
  document.addEventListener('mousedown',function(ev){var sel=ev.target&&ev.target.closest?ev.target.closest('select'):null;if(shouldIntercept(sel)){ev.preventDefault();}},true);
  document.addEventListener('click',function(ev){var sel=ev.target&&ev.target.closest?ev.target.closest('select'):null;if(shouldIntercept(sel)){ev.preventDefault();ev.stopPropagation();openPicker(sel);}},true);
  document.addEventListener('keydown',function(ev){if(ev.key==='Escape'){closeOverlay();return;}var sel=ev.target&&ev.target.closest?ev.target.closest('select'):null;if(shouldIntercept(sel)&&(ev.key==='Enter'||ev.key===' ')){ev.preventDefault();openPicker(sel);}},true);
})();
})();</script>`;

  if ($('head').length) {
    $('head').prepend(runtimeShim);
  } else if ($('body').length) {
    $('body').prepend(runtimeShim);
  } else {
    $.root().prepend(runtimeShim);
  }

  return $.html();
}

export function renderFrameUnavailableHtml(params: {
  targetUrl: string;
  sessionId: string;
  errorMessage: string;
  lang?: 'en' | 'hi';
  theme?: 'light' | 'dark';
}): string {
  const safeTarget = tryValidatePortalUrl(params.targetUrl) || PORTAL_HOME_URL;
  const lang = params.lang === 'hi' ? 'hi' : 'en';
  const isDark = params.theme === 'dark';
  const retryUrl = `/api/portal/frame?sessionId=${encodeURIComponent(params.sessionId)}&url=${encodeURIComponent(safeTarget)}&lang=${lang}&theme=${isDark ? 'dark' : 'light'}`;
  const escapedUrl = escapeHtml(safeTarget);
  const escapedErr = escapeHtml(params.errorMessage);
  const escapedRetry = escapeHtml(retryUrl);

  const heading =
    lang === 'hi'
      ? 'सर्वर से jamabandi.nic.in तक संपर्क नहीं हो सका'
      : 'Unable to reach jamabandi.nic.in from server';
  const body =
    lang === 'hi'
      ? 'एम्बेडेड पोर्टल ने आधिकारिक हरियाणा जमाबंदी पेज लोड करने का प्रयास किया, लेकिन NIC हरियाणा भारत के बाहर के क्लाउड सर्वर IP को सीमित कर सकता है या पोर्टल अस्थायी रूप से अनुपलब्ध हो सकता है।'
      : 'The embedded portal attempted to load the official Haryana Jamabandi page through the server proxy, but NIC Haryana may restrict non-Indian cloud server IPs or be temporarily unavailable.';
  const retryLabel = lang === 'hi' ? 'एम्बेडेड पेज पुनः प्रयास करें' : 'Retry Embedded Page';
  const openLabel = lang === 'hi' ? 'नए टैब में आधिकारिक साइट खोलें' : 'Open Official Site in New Tab';

  const bg = isDark ? '#071426' : '#F3F7FC';
  const cardBg = isDark ? '#122943' : '#FFFFFF';
  const border = isDark ? '#29445F' : '#C5D5E8';
  const titleColor = isDark ? '#20C7C2' : '#063B83';
  const textColor = isDark ? '#A9B9CA' : '#4E6076';
  const urlColor = isDark ? '#66B7FF' : '#0877D1';
  const errBg = isDark ? '#183653' : '#E7EFF8';
  const errColor = isDark ? '#F4F8FC' : '#14243A';
  const btnPrimaryBg = isDark ? '#20C7C2' : '#063B83';
  const btnPrimaryText = isDark ? '#042026' : '#FFFFFF';

  return `<!doctype html>
<html lang="${lang}">
  <head>
    <meta charset="utf-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1" />
    <title>Jamabandi Portal Embed</title>
    <style>
      body {
        margin: 0;
        font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
        background: ${bg};
        color: ${errColor};
        display: flex;
        min-height: 100vh;
        align-items: center;
        justify-content: center;
        padding: 24px;
        box-sizing: border-box;
      }
      .card {
        max-width: 540px;
        width: 100%;
        background: ${cardBg};
        border: 1px solid ${border};
        border-radius: 16px;
        padding: 24px;
      }
      .url {
        font-size: 12px;
        font-weight: 600;
        color: ${urlColor};
        word-break: break-all;
        margin: 0 0 8px;
      }
      h1 {
        font-size: 20px;
        margin: 0 0 10px;
        color: ${titleColor};
      }
      p {
        font-size: 14px;
        line-height: 1.55;
        color: ${textColor};
        margin: 0 0 14px;
      }
      .err {
        background: ${errBg};
        border: 1px solid ${border};
        border-radius: 10px;
        padding: 10px 12px;
        font-size: 12px;
        color: ${errColor};
        margin-bottom: 18px;
      }
      .actions {
        display: flex;
        flex-wrap: wrap;
        gap: 10px;
      }
      a.btn {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        border-radius: 10px;
        padding: 10px 16px;
        font-size: 13px;
        font-weight: 600;
        text-decoration: none;
      }
      a.primary {
        background: ${btnPrimaryBg};
        color: ${btnPrimaryText};
      }
      a.secondary {
        background: ${bg};
        color: ${errColor};
        border: 1px solid ${border};
      }
      @media (max-width: 640px) {
        body {
          align-items: flex-start;
          padding: 14px;
        }
        .card {
          padding: 16px;
          border-radius: 12px;
        }
        h1 {
          font-size: 17px;
          margin-bottom: 8px;
        }
        p {
          font-size: 13px;
          margin-bottom: 10px;
        }
        .err {
          margin-bottom: 12px;
        }
        a.btn {
          width: 100%;
          box-sizing: border-box;
          padding: 9px 14px;
        }
      }
    </style>
  </head>
  <body>
    <div class="card">
      <p class="url">${escapedUrl}</p>
      <h1>${heading}</h1>
      <p>${body}</p>
      <div class="err">${escapedErr}</div>
      <div class="actions">
        <a class="btn primary" href="${escapedRetry}">${retryLabel}</a>
        <a class="btn secondary" href="${escapedUrl}" target="_blank" rel="noopener noreferrer">${openLabel}</a>
      </div>
    </div>
  </body>
</html>`;
}

export async function fetchLiveEmbedFrame(params: {
  session: SessionRecord;
  sessionId: string;
  targetUrl: string;
  method: 'GET' | 'POST';
  body?: string;
  extraHeaders?: Record<string, string>;
}): Promise<{ contentType: string; body: string | Buffer }> {
  const safeUrl = validatePortalUrl(params.targetUrl);
  const requestHeaders: Record<string, string> = {
    Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
    ...(params.extraHeaders || {}),
    ...(params.method === 'POST'
      ? {
          'Content-Type': 'application/x-www-form-urlencoded',
          Referer: safeUrl,
          Origin: new URL(safeUrl).origin,
        }
      : {}),
  };

  let response: Response;
  let finalUrl: string;

  if (params.method === 'GET') {
    const failoverUrls = buildFailoverUrls(safeUrl, validatePortalUrl);
    const resilient = await runWithResilience({
      urls: failoverUrls,
      circuitBreaker: portalCircuitBreaker,
      maxAttempts: 2,
      baseTimeoutMs: 5500,
      baseBackoffMs: 300,
      maxBackoffMs: 1200,
      executeAttempt: async (candidateUrl, timeoutMs) => {
        const result = await fetchPortalWithSafeRedirects(
          params.session,
          candidateUrl,
          { method: 'GET', headers: requestHeaders },
          timeoutMs,
        );
        if (!result.response.ok && isRetryableHttpStatus(result.response.status)) {
          const retryAfterMs = parseRetryAfterMs(result.response.headers.get('retry-after'));
          const msg = `HTTP ${result.response.status}`;
          throw new Error(
            retryAfterMs ? `${msg} (Retry-After ${Math.ceil(retryAfterMs / 1000)}s)` : msg,
          );
        }
        return { value: result };
      },
    });
    response = resilient.value.response;
    finalUrl = resilient.value.finalUrl;
    try {
      const finalHost = new URL(finalUrl).hostname.toLowerCase();
      if (APEX_PORTAL_PAIR.has(finalHost)) {
        params.session.preferredHost = finalHost;
      }
    } catch {
      // Ignore malformed URLs
    }
  } else {
    const pinnedPostUrl = pinSessionHost(params.session, safeUrl);
    const direct = await fetchPortalWithSafeRedirects(
      params.session,
      pinnedPostUrl,
      {
        method: 'POST',
        headers: {
          ...requestHeaders,
          Referer: pinnedPostUrl,
          Origin: new URL(pinnedPostUrl).origin,
        },
        body: params.body,
      },
      20000,
    );
    response = direct.response;
    finalUrl = direct.finalUrl;
  }

  const rawType = (response.headers.get('content-type') || 'text/html')
    .split(';')[0]
    .trim()
    .toLowerCase();
  if (rawType.includes('text/html') || rawType.includes('application/xhtml+xml')) {
    const html = await decodeTextWithCharset(response, MAX_HTML_BYTES);
    return {
      contentType: 'text/html; charset=utf-8',
      body: rewriteHtmlForEmbed(html, finalUrl, params.sessionId),
    };
  }

  if (!SAFE_ASSET_PREFIXES.some((prefix) => rawType.startsWith(prefix))) {
    throw new Error(`Unexpected content-type from portal: ${rawType || 'empty'}`);
  }
  const buf = Buffer.from(await response.arrayBuffer());
  if (buf.length > 10 * 1024 * 1024) {
    throw new Error('Portal response exceeds maximum allowed size');
  }
  return {
    contentType: rawType,
    body: buf,
  };
}

const SAFE_ASSET_PREFIXES = [
  'text/css',
  'application/javascript',
  'text/javascript',
  'application/x-javascript',
  'image/',
  'font/',
  'application/font',
  'application/vnd.ms-fontobject',
  'application/pdf',
];

export async function fetchLivePortalAsset(
  session: SessionRecord,
  assetUrl: string,
  refererUrl?: string,
): Promise<{ contentType: string; buffer: Buffer; isDynamic: boolean }> {
  const upgraded = upgradeOfficialHttpToHttps(assetUrl);
  if (!upgraded) {
    throw new Error('Blocked unsafe portal asset URL');
  }
  const safeUrl = pinSessionHost(session, upgraded);
  const isDynamic = isDynamicPortalAssetUrl(safeUrl);
  const safeReferer = refererUrl
    ? pinSessionHost(session, refererUrl)
    : `${new URL(safeUrl).origin}/`;
  const { response } = await fetchPortalWithSafeRedirects(
    session,
    safeUrl,
    {
      method: 'GET',
      headers: {
        Accept: '*/*',
        Referer: safeReferer,
        ...(isDynamic
          ? {
              'Cache-Control': 'no-cache, no-store, must-revalidate',
              Pragma: 'no-cache',
            }
          : {}),
      },
    },
    12000,
  );
  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`);
  }
  const rawType = (response.headers.get('content-type') || 'application/octet-stream')
    .split(';')[0]
    .trim()
    .toLowerCase();
  if (!SAFE_ASSET_PREFIXES.some((prefix) => rawType.startsWith(prefix))) {
    throw new Error(`Blocked asset content-type: ${rawType}`);
  }
  const buf = Buffer.from(await response.arrayBuffer());
  if (buf.length > 10 * 1024 * 1024) {
    throw new Error('Asset exceeds size limit');
  }
  return { contentType: rawType, buffer: buf, isDynamic };
}
