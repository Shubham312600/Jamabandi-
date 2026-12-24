import express from 'express';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import type { FormSubmitButton, NativePortalPage } from './src/shared/types.ts';
import { PORTAL_MODULES } from './src/data/catalog.ts';
import {
  classifyPortalError,
  createCorrelationId,
  logPortalDiagnostic,
  runPortalDiagnostics,
} from './src/server/diagnostics.ts';
import {
  assertSupportedSessionStoreConfig,
  hasPersistentEncryptionKey,
} from './src/server/sessionStore.ts';
import {
  isOriginAllowedForCsrf,
  securityHeadersMiddleware,
} from './src/server/securityHeaders.ts';
import {
  anonymizeActorForLogs,
  extractBearerToken,
  isStrictUserAuthRequired,
  stripUntrustedIdentityFields,
  verifyFirebaseIdToken,
  type VerifiedFirebaseUser,
} from './src/server/auth.ts';
import {
  buildTokenState,
  buildTruthfulPortalStatusSnapshot,
  deriveSessionStatus,
  fetchCaptchaImageAsDataUrl,
  fetchLiveEmbedFrame,
  fetchLiveFormPageResilient,
  fetchLivePortalAsset,
  fetchLivePortalMenu,
  getOrCreateSession,
  getPortalResilienceStatus,
  PORTAL_HOME_URL,
  PORTAL_NAKAL_URL,
  recordSessionTokenRefresh,
  renderFrameUnavailableHtml,
  resetSessionTokens,
  resyncPortalSession,
  submitLivePostBack,
  validatePortalUrl,
  warmupNakalForSession,
} from './src/server/portalEngine.ts';

import {
  continueAiToolTurn,
  extractNakalDocument,
  getAiStatus,
  isAiAuthRequired,
  isAiKeyConfigured,
  runAiBuildDocument,
  runAiChatTurn,
  runAiDraft,
  runAiGenerateVisual,
  verifyAiAuthHeader,
} from './src/server/aiAgent.ts';
import { AiQuotaGuard } from './src/server/aiQuota.ts';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const app = express();
app.disable('x-powered-by');
app.set('trust proxy', 1);
app.use(securityHeadersMiddleware);
app.use('/api/ai', express.json({ limit: '24mb' }));
const defaultJsonParser = express.json({ limit: '1mb' });
app.use((req, res, next) => {
  if (req.path.startsWith('/api/ai')) {
    next();
    return;
  }
  defaultJsonParser(req, res, next);
});

function sanitizeFieldRecord(input: unknown): Record<string, string> {
  if (!input || typeof input !== 'object' || Array.isArray(input)) return {};
  const entries = Object.entries(input as Record<string, unknown>).slice(0, 80);
  const out: Record<string, string> = {};
  for (const [k, v] of entries) {
    if (typeof k === 'string' && typeof v === 'string' && k.length <= 200 && v.length <= 2000) {
      out[k] = v;
    }
  }
  return out;
}

const VALID_MODULE_IDS = new Set(PORTAL_MODULES.map((m) => m.id));

function createRateLimiter(maxRequests: number, windowMs: number) {
  const buckets = new Map<string, { count: number; resetAt: number }>();
  return (req: express.Request, res: express.Response, next: express.NextFunction) => {
    const key = req.ip || req.socket.remoteAddress || 'unknown';
    const now = Date.now();
    if (buckets.size > 500) {
      for (const [k, v] of buckets.entries()) {
        if (v.resetAt <= now) buckets.delete(k);
      }
    }
    let entry = buckets.get(key);
    if (!entry || entry.resetAt <= now) {
      entry = { count: 0, resetAt: now + windowMs };
      buckets.set(key, entry);
    }
    entry.count += 1;
    if (entry.count > maxRequests) {
      const retryAfterSec = Math.max(1, Math.ceil((entry.resetAt - now) / 1000));
      res.set('Retry-After', String(retryAfterSec)).status(429).json({
        reachable: false,
        correlationId: createCorrelationId(),
        errorCode: 'HTTP_RATE_LIMITED',
        errorMessage: `Rate limit reached. Please wait ${retryAfterSec}s before retrying.`,
      });
      return;
    }
    next();
  };
}

const portalRateLimiter = createRateLimiter(60, 60_000);
const diagnosticsRateLimiter = createRateLimiter(12, 60_000);
const aiStatusRateLimiter = createRateLimiter(60, 60_000);
const aiQuotaGuard = new AiQuotaGuard();

function readCookieValue(req: express.Request, name: string): string | undefined {
  const header = req.header('cookie');
  if (!header) return undefined;
  const pairs = header.split(';');
  for (const pair of pairs) {
    const eqIdx = pair.indexOf('=');
    if (eqIdx <= 0) continue;
    const k = pair.slice(0, eqIdx).trim();
    if (k === name) {
      try {
        return decodeURIComponent(pair.slice(eqIdx + 1).trim());
      } catch {
        return pair.slice(eqIdx + 1).trim();
      }
    }
  }
  return undefined;
}

function writeSessionOwnerCookie(req: express.Request, res: express.Response, token: string): void {
  const isSecure = req.secure || req.header('x-forwarded-proto') === 'https';
  const attrs = [
    `jb_session_tok=${encodeURIComponent(token)}`,
    'HttpOnly',
    'Path=/api/portal',
    'Max-Age=7200',
    ...(isSecure ? ['SameSite=None', 'Secure', 'Partitioned'] : ['SameSite=Lax']),
  ];
  res.append('Set-Cookie', attrs.join('; '));
}

function readSessionToken(req: express.Request): string | undefined {
  const headerToken = req.header('x-session-token');
  if (typeof headerToken === 'string' && headerToken.trim().length > 0) {
    return headerToken.trim();
  }
  const bodyToken = (req.body as { sessionToken?: unknown } | undefined)?.sessionToken;
  if (typeof bodyToken === 'string' && bodyToken.trim().length > 0) {
    return bodyToken.trim();
  }
  const cookieToken = readCookieValue(req, 'jb_session_tok');
  if (typeof cookieToken === 'string' && cookieToken.trim().length > 0) {
    return cookieToken.trim();
  }
  return undefined;
}

function getVerifiedUser(res: express.Response): VerifiedFirebaseUser | null {
  const user = res.locals.verifiedUser as VerifiedFirebaseUser | undefined;
  return user ?? null;
}

function getActorKey(req: express.Request, res: express.Response): string {
  const user = getVerifiedUser(res);
  if (user) return `uid:${user.uid}`;
  return `ip:${req.ip || req.socket.remoteAddress || 'unknown'}`;
}

function logAiAuditEvent(entry: {
  correlationId: string;
  route: string;
  actorKey: string;
  status: number;
  durationMs: number;
  errorCode?: string | null;
}): void {
  console.info(
    '[ai-audit]',
    JSON.stringify({
      ts: new Date().toISOString(),
      cid: entry.correlationId,
      actor: anonymizeActorForLogs(entry.actorKey),
      route: entry.route,
      status: entry.status,
      ms: entry.durationMs,
      code: entry.errorCode ?? null,
    }),
  );
}

/**
 * Verifies any presented Bearer token strictly as a Firebase ID token (never downgrading
 * a bad/expired/forged token to anonymous), strips untrusted ownership/identity body fields,
 * and rejects unauthenticated requests when REQUIRE_USER_AUTH=true.
 */
async function resolveRequestPrincipal(
  req: express.Request,
  res: express.Response,
  options: { allowLegacyOpsToken?: boolean; requireAuth?: boolean },
): Promise<boolean> {
  if (req.body && typeof req.body === 'object' && !Array.isArray(req.body)) {
    req.body = stripUntrustedIdentityFields(req.body);
  }
  const authHeader = req.header('authorization');
  const bearer = extractBearerToken(authHeader);

  if (bearer) {
    if (options.allowLegacyOpsToken && isAiAuthRequired() && verifyAiAuthHeader(authHeader)) {
      res.locals.opsTokenAuthorized = true;
      return true;
    }
    const verified = await verifyFirebaseIdToken(bearer);
    if (!verified.ok || !verified.user) {
      res.status(401).json({
        ok: false,
        reachable: false,
        correlationId: createCorrelationId(),
        errorCode: verified.errorCode ?? 'AUTH_INVALID_SIGNATURE',
        errorMessage: verified.errorMessage ?? 'Invalid authentication token.',
      });
      return false;
    }
    res.locals.verifiedUser = verified.user;
    return true;
  }

  if (options.requireAuth) {
    res.status(401).json({
      ok: false,
      reachable: false,
      correlationId: createCorrelationId(),
      errorCode: 'AUTH_MISSING',
      errorMessage: 'Sign in required. Missing authentication token.',
    });
    return false;
  }

  return true;
}

function resolveAuthorizedSession(
  req: express.Request,
  res: express.Response,
  sessionId?: string,
) {
  const user = getVerifiedUser(res);
  const result = getOrCreateSession(sessionId, readSessionToken(req), user?.uid ?? null);
  if (result.forbidden) {
    res.status(403).json({
      reachable: false,
      errorCode: 'HTTP_ACCESS_DENIED',
      errorMessage: 'Session ownership mismatch. Reset session to start a new isolated session.',
    });
    return null;
  }
  if (result.sessionToken) {
    writeSessionOwnerCookie(req, res, result.sessionToken);
  }
  return result;
}

function validateModuleIdIfPresent(moduleId: unknown): boolean {
  if (moduleId === undefined || moduleId === null || moduleId === '') return true;
  if (typeof moduleId !== 'string') return false;
  return VALID_MODULE_IDS.has(moduleId as (typeof PORTAL_MODULES)[number]['id']);
}

// Simple health endpoints
app.get('/api/health', (_req, res) => {
  res.json({
    ok: true,
    service: 'jamabandi-companion',
    runtime: process.env.K_SERVICE ? `Cloud Run (${process.env.K_SERVICE})` : `Node.js ${process.version}`,
    timestamp: Date.now(),
  });
});

const SESSION_STORE_MODE = assertSupportedSessionStoreConfig();

app.get('/api/portal/health', (_req, res) => {
  res.json({
    ok: true,
    service: 'jamabandi-portal-backend',
    runtime: process.env.K_SERVICE ? `Cloud Run (${process.env.K_SERVICE})` : `Node.js ${process.version}`,
    sessionStoreMode: SESSION_STORE_MODE,
    encryptionKeyConfigured: hasPersistentEncryptionKey(),
    timestamp: Date.now(),
  });
});

app.use('/api/portal', portalRateLimiter);

// CSRF defense-in-depth for cookie-authenticated state-changing JSON endpoints.
// `/api/portal/frame` is explicitly exempted because the sandboxed iframe omits
// `allow-same-origin` and sends `Origin: null` on proxied ASP.NET form POSTs.
app.use('/api/portal', (req, res, next) => {
  const isStateChanging =
    req.method === 'POST' ||
    req.method === 'PUT' ||
    req.method === 'PATCH' ||
    req.method === 'DELETE';
  if (!isStateChanging || req.path === '/frame') {
    next();
    return;
  }
  const allowed = isOriginAllowedForCsrf(
    req.header('origin'),
    req.header('host'),
    req.header('x-forwarded-host'),
  );
  if (!allowed) {
    res.status(403).json({
      reachable: false,
      correlationId: createCorrelationId(),
      errorCode: 'HTTP_ACCESS_DENIED',
      errorMessage: 'Cross-origin request rejected.',
    });
    return;
  }
  next();
});

// Resolve verified Firebase ID token for private /api/portal JSON endpoints
app.use('/api/portal', (req, res, next) => {
  const isPublicPortalRoute =
    req.path === '/health' ||
    req.path === '/status' ||
    req.path === '/menu' ||
    req.path === '/frame' ||
    req.path === '/asset';
  if (isPublicPortalRoute) {
    next();
    return;
  }
  void resolveRequestPrincipal(req, res, {
    requireAuth: isStrictUserAuthRequired(),
  }).then((allowed) => {
    if (allowed) next();
  });
});

// Traffic resilience & circuit breaker status endpoint
app.get('/api/portal/status', (_req, res) => {
  res.json(getPortalResilienceStatus());
});

// Live backend network diagnostics (DNS -> TCP -> TLS -> HTTPS -> Redirect -> Content)
async function handleDiagnosticsRequest(req: express.Request, res: express.Response) {
  const rawUrl =
    typeof req.body?.url === 'string'
      ? req.body.url
      : typeof req.query.url === 'string'
        ? req.query.url
        : PORTAL_NAKAL_URL;
  const moduleId = req.body?.moduleId ?? req.query.moduleId;
  if (!validateModuleIdIfPresent(moduleId)) {
    res.status(400).json({ error: 'Invalid module identifier' });
    return;
  }
  let safeUrl: string;
  try {
    safeUrl = validatePortalUrl(rawUrl);
  } catch (err) {
    res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid portal URL' });
    return;
  }
  const report = await runPortalDiagnostics(safeUrl, validatePortalUrl);
  res.json(report);
}

app.get('/api/portal/diagnostics', diagnosticsRateLimiter, (req, res) => {
  void handleDiagnosticsRequest(req, res);
});

app.post('/api/portal/diagnostics', diagnosticsRateLimiter, (req, res) => {
  void handleDiagnosticsRequest(req, res);
});

// Initialize or retrieve isolated server session + pre-warm highest-priority Jamabandi Nakal
app.get('/api/portal/session', (req, res) => {
  const sessionId = typeof req.query.sessionId === 'string' ? req.query.sessionId : undefined;
  const auth = resolveAuthorizedSession(req, res, sessionId);
  if (!auth) return;
  void warmupNakalForSession(auth.session);
  res.json({
    sessionId: auth.id,
    ...(auth.sessionToken ? { sessionToken: auth.sessionToken } : {}),
    sessionStatus: deriveSessionStatus(auth.session),
    portalStatus: buildTruthfulPortalStatusSnapshot(auth.session),
    fetchMode: 'backend_integration',
    tokenState: buildTokenState(auth.session),
    lastLiveSuccessAtMillis: auth.session.lastLiveSuccessAtMillis,
  });
});

// Live menu discovery from jamabandi.nic.in (with resilient stale-while-error fallback)
app.get('/api/portal/menu', async (_req, res) => {
  const result = await fetchLivePortalMenu();
  if (result.reachable && result.links.length > 0) {
    res.json({
      reachable: true,
      links: result.links,
      errorCode: null,
      resilience: result.resilience,
    });
    return;
  }
  res.json({
    reachable: false,
    links: result.links,
    errorCode: result.errorCode ?? null,
    resilience: result.resilience,
    errorMessage:
      result.errorMessage ||
      'jamabandi.nic.in is currently unreachable from this network. Check your connection or open the official service links below.',
  });
});

// Load an ASP.NET portal page directly from jamabandi.nic.in (with failover, backoff & snapshot cache)
app.post('/api/portal/page', async (req, res) => {
  const {
    url = PORTAL_HOME_URL,
    moduleId,
    sessionId,
    forceFresh = false,
    allowStaleCache = true,
  } = (req.body || {}) as {
    url?: string;
    moduleId?: string;
    sessionId?: string;
    forceFresh?: boolean;
    allowStaleCache?: boolean;
  };
  if (!validateModuleIdIfPresent(moduleId)) {
    res.status(400).json({ error: 'Invalid module identifier' });
    return;
  }
  const auth = resolveAuthorizedSession(req, res, sessionId);
  if (!auth) return;
  const { id, session, sessionToken } = auth;

  let safeUrl: string;
  try {
    safeUrl = validatePortalUrl(typeof url === 'string' ? url : PORTAL_HOME_URL);
  } catch (err) {
    res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid portal URL' });
    return;
  }

  const correlationId = createCorrelationId();
  try {
    const result = await fetchLiveFormPageResilient(session, safeUrl, {
      forceFresh: Boolean(forceFresh),
      allowStaleCache: Boolean(allowStaleCache),
    });
    logPortalDiagnostic({
      correlationId,
      moduleId: typeof moduleId === 'string' ? moduleId : 'portal',
      stage: result.errorStage ?? 'content',
      host: new URL(safeUrl).hostname,
      durationMs: result.page?.fetchDurationMs ?? null,
      errorCode: result.errorCode ?? null,
      attempt: result.resilience?.attempts ?? null,
      source: result.resilience?.source === 'stale_cache' ? 'stale_cache' : 'live',
    });
    res.json({
      reachable: result.reachable,
      correlationId,
      sessionId: id,
      ...(sessionToken ? { sessionToken } : {}),
      sessionStatus: result.sessionStatus,
      portalStatus: buildTruthfulPortalStatusSnapshot(session, {
        reachable: result.reachable,
        page: result.page,
        sourceUrl: safeUrl,
        errorCode: result.errorCode ?? null,
      }),
      captchaState: result.page?.captchaState ?? session.captchaState,
      fetchMode: 'backend_integration',
      page: result.page,
      tokenState: buildTokenState(session),
      lastLiveSuccessAtMillis: session.lastLiveSuccessAtMillis,
      errorCode: result.errorCode ?? null,
      errorStage: result.errorStage ?? null,
      durationMs: result.page?.fetchDurationMs ?? null,
      resilience: result.resilience,
      ...(result.errorMessage ? { errorMessage: result.errorMessage } : {}),
    });
  } catch (err) {
    const classified = classifyPortalError(err, 'https');
    logPortalDiagnostic({
      correlationId,
      moduleId: typeof moduleId === 'string' ? moduleId : 'portal',
      stage: classified.stage,
      host: new URL(safeUrl).hostname,
      errorCode: classified.code,
      source: 'live',
    });
    res.json({
      reachable: false,
      correlationId,
      sessionId: id,
      ...(sessionToken ? { sessionToken } : {}),
      sessionStatus: deriveSessionStatus(session),
      portalStatus: buildTruthfulPortalStatusSnapshot(session, {
        reachable: false,
        sourceUrl: safeUrl,
        errorCode: classified.code,
      }),
      captchaState: session.captchaState,
      fetchMode: 'backend_integration',
      page: null,
      tokenState: buildTokenState(session),
      lastLiveSuccessAtMillis: session.lastLiveSuccessAtMillis,
      errorCode: classified.code,
      errorStage: classified.stage,
      errorMessage: classified.explanation,
    });
  }
});

// Force hard API resync: abort stale requests, reset cookies & token, bypass circuit cooldown cleanly
app.post('/api/portal/resync', async (req, res) => {
  const { url = PORTAL_NAKAL_URL, moduleId, sessionId } = (req.body || {}) as {
    url?: string;
    moduleId?: string;
    sessionId?: string;
  };
  if (!validateModuleIdIfPresent(moduleId)) {
    res.status(400).json({ error: 'Invalid module identifier' });
    return;
  }
  const auth = resolveAuthorizedSession(req, res, sessionId);
  if (!auth) return;
  const { id, session, sessionToken } = auth;

  let safeUrl: string;
  try {
    safeUrl = validatePortalUrl(typeof url === 'string' ? url : PORTAL_NAKAL_URL);
  } catch (err) {
    res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid portal URL' });
    return;
  }

  try {
    const { page, tokenState, resilience } = await resyncPortalSession(session, safeUrl);
    res.json({
      reachable: true,
      sessionId: id,
      ...(sessionToken ? { sessionToken } : {}),
      sessionStatus: deriveSessionStatus(session, page),
      portalStatus: buildTruthfulPortalStatusSnapshot(session, {
        reachable: true,
        page,
        sourceUrl: safeUrl,
      }),
      fetchMode: 'backend_integration',
      page,
      tokenState,
      lastLiveSuccessAtMillis: session.lastLiveSuccessAtMillis,
      errorCode: null,
      errorStage: null,
      resilience,
    });
  } catch (err) {
    const classified = classifyPortalError(err, 'https');
    res.json({
      reachable: false,
      sessionId: id,
      ...(sessionToken ? { sessionToken } : {}),
      sessionStatus: deriveSessionStatus(session),
      portalStatus: buildTruthfulPortalStatusSnapshot(session, {
        reachable: false,
        sourceUrl: safeUrl,
        errorCode: classified.code,
      }),
      fetchMode: 'backend_integration',
      page: null,
      tokenState: buildTokenState(session),
      lastLiveSuccessAtMillis: session.lastLiveSuccessAtMillis,
      errorCode: classified.code,
      errorStage: classified.stage,
      errorMessage: classified.explanation,
    });
  }
});

// Submit ASP.NET postback (cascading dropdown, radio, captcha refresh, or search submit)
app.post('/api/portal/postback', async (req, res) => {
  const {
    sessionId,
    page,
    eventTarget = '',
    eventArgument = '',
    selectValues,
    radioValues,
    textValues,
    submitButton = null,
    fetchCaptchaImage = false,
    sourceModuleUrl,
  } = (req.body || {}) as {
    sessionId?: string;
    page?: NativePortalPage;
    eventTarget?: string;
    eventArgument?: string;
    selectValues?: unknown;
    radioValues?: unknown;
    textValues?: unknown;
    submitButton?: FormSubmitButton | null;
    fetchCaptchaImage?: boolean;
    sourceModuleUrl?: string;
  };

  if (!page || typeof page !== 'object' || typeof page.currentUrl !== 'string') {
    res.status(400).json({ error: 'Missing page context for postback' });
    return;
  }

  try {
    validatePortalUrl(page.currentUrl);
    if (page.formActionUrl) validatePortalUrl(page.formActionUrl);
    if (sourceModuleUrl) validatePortalUrl(sourceModuleUrl);
  } catch (err) {
    res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid portal URL' });
    return;
  }

  const auth = resolveAuthorizedSession(req, res, sessionId);
  if (!auth) return;
  const { id, session, sessionToken } = auth;

  try {
    const updated = await submitLivePostBack(session, page, {
      eventTarget: typeof eventTarget === 'string' ? eventTarget.slice(0, 200) : '',
      eventArgument: typeof eventArgument === 'string' ? eventArgument.slice(0, 200) : '',
      selectValues: sanitizeFieldRecord(selectValues),
      radioValues: sanitizeFieldRecord(radioValues),
      textValues: sanitizeFieldRecord(textValues),
      submitButton:
        submitButton && typeof submitButton === 'object' ? submitButton : null,
      fetchCaptchaImage: Boolean(fetchCaptchaImage),
      sourceModuleUrl: typeof sourceModuleUrl === 'string' ? sourceModuleUrl : undefined,
    });
    res.json({
      reachable: true,
      sessionId: id,
      ...(sessionToken ? { sessionToken } : {}),
      sessionStatus: deriveSessionStatus(session, updated),
      portalStatus: buildTruthfulPortalStatusSnapshot(session, {
        reachable: true,
        page: updated,
        sourceUrl: updated.currentUrl,
      }),
      fetchMode: 'backend_integration',
      page: updated,
      tokenState: buildTokenState(session),
      lastLiveSuccessAtMillis: session.lastLiveSuccessAtMillis,
      errorCode: null,
    });
  } catch (err) {
    const classified = classifyPortalError(err, 'https');
    res.json({
      reachable: false,
      sessionId: id,
      ...(sessionToken ? { sessionToken } : {}),
      sessionStatus: classified.code === 'SESSION_EXPIRED' ? 'expired' : deriveSessionStatus(session),
      portalStatus: buildTruthfulPortalStatusSnapshot(session, {
        reachable: false,
        sourceUrl: page.currentUrl,
        errorCode: classified.code,
      }),
      fetchMode: 'backend_integration',
      page: null,
      tokenState: buildTokenState(session),
      lastLiveSuccessAtMillis: session.lastLiveSuccessAtMillis,
      errorCode: classified.code,
      errorStage: classified.stage,
      errorMessage: classified.explanation,
    });
  }
});

// Refresh CAPTCHA image for active session
app.post('/api/portal/captcha', async (req, res) => {
  const {
    sessionId,
    imageUrl,
    refererUrl = PORTAL_HOME_URL,
    page,
    selectValues,
    radioValues,
    textValues,
  } = (req.body || {}) as {
    sessionId?: string;
    imageUrl?: string | null;
    refererUrl?: string;
    page?: NativePortalPage;
    selectValues?: unknown;
    radioValues?: unknown;
    textValues?: unknown;
  };

  let safeRef: string;
  try {
    safeRef = validatePortalUrl(typeof refererUrl === 'string' ? refererUrl : PORTAL_HOME_URL);
  } catch (err) {
    res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid referer URL' });
    return;
  }

  const auth = resolveAuthorizedSession(req, res, sessionId);
  if (!auth) return;
  const { id, session, sessionToken } = auth;

  const correlationId = createCorrelationId();
  // If the ASP.NET page exposes a __doPostBack refresh button/link, execute real postback
  if (page && page.captchaRefreshTarget && typeof page.currentUrl === 'string') {
    try {
      validatePortalUrl(page.currentUrl);
      if (page.formActionUrl) validatePortalUrl(page.formActionUrl);
      const updated = await submitLivePostBack(session, page, {
        eventTarget: page.captchaRefreshTarget,
        eventArgument: page.captchaRefreshArgument || '',
        selectValues: sanitizeFieldRecord(selectValues),
        radioValues: sanitizeFieldRecord(radioValues),
        textValues: sanitizeFieldRecord(textValues),
        fetchCaptchaImage: true,
      });
      const hasImage = Boolean(updated.captchaImageDataUrl);
      res.json({
        reachable: true,
        correlationId,
        sessionId: id,
        ...(sessionToken ? { sessionToken } : {}),
        captchaState: hasImage ? 'challenge_available' : updated.captchaState ?? 'unknown',
        captchaImageDataUrl: updated.captchaImageDataUrl,
        page: updated,
        tokenState: buildTokenState(session),
      });
      return;
    } catch (err) {
      const classified = classifyPortalError(err, 'https');
      const tokenState = recordSessionTokenRefresh(session, {
        captchaState: classified.code === 'SESSION_EXPIRED' ? 'expired' : 'unknown',
        challengePresent: false,
      });
      res.json({
        reachable: false,
        correlationId,
        sessionId: id,
        captchaState: tokenState.captchaState,
        captchaImageDataUrl: null,
        tokenState,
        errorCode: classified.code,
        errorMessage: classified.explanation,
      });
      return;
    }
  }

  if (imageUrl && typeof imageUrl === 'string') {
    try {
      const dataUrl = await fetchCaptchaImageAsDataUrl(session, imageUrl, safeRef, {
        cacheBust: true,
      });
      if (dataUrl) {
        const tokenState = recordSessionTokenRefresh(session, {
          captchaState: 'challenge_available',
          challengePresent: true,
        });
        res.json({
          reachable: true,
          correlationId,
          sessionId: id,
          captchaState: 'challenge_available',
          captchaImageDataUrl: dataUrl,
          tokenState,
        });
        return;
      }
    } catch {
      // Handled honestly below
    }
  }

  const tokenState = recordSessionTokenRefresh(session, {
    captchaState: 'unknown',
    challengePresent: false,
  });
  res.json({
    reachable: false,
    correlationId,
    sessionId: id,
    captchaState: 'unknown',
    captchaImageDataUrl: null,
    tokenState,
    errorCode: 'CAPTCHA_REQUIRED',
    errorMessage: 'Live captcha image is unavailable from jamabandi.nic.in right now.',
  });
});

// Reset session & clear isolated cookie jar
app.post('/api/portal/reset-session', (req, res) => {
  const { sessionId } = (req.body || {}) as { sessionId?: string };
  const auth = resolveAuthorizedSession(req, res, sessionId);
  if (!auth) return;
  const tokenState = resetSessionTokens(auth.session);
  res.json({
    sessionId: auth.id,
    ...(auth.sessionToken ? { sessionToken: auth.sessionToken } : {}),
    sessionStatus: 'reset',
    tokenState,
  });
});

// Embedded proxy frame (GET & ASP.NET POST postbacks) with strict host allowlist and safe fallback HTML
async function handlePortalFrameRequest(
  req: express.Request,
  res: express.Response,
  method: 'GET' | 'POST',
) {
  const queryUrl = typeof req.query.url === 'string' ? req.query.url : PORTAL_HOME_URL;
  const querySid = typeof req.query.sessionId === 'string' ? req.query.sessionId : undefined;
  const lang = req.query.lang === 'hi' ? 'hi' : 'en';
  const theme = req.query.theme === 'dark' ? 'dark' : 'light';
  const frameAuth = getOrCreateSession(querySid, readSessionToken(req));
  if (frameAuth.forbidden) {
    res
      .status(403)
      .set('X-Content-Type-Options', 'nosniff')
      .set('Cache-Control', 'no-store')
      .type('text/html; charset=utf-8')
      .send(
        renderFrameUnavailableHtml({
          targetUrl: PORTAL_HOME_URL,
          sessionId: frameAuth.id,
          errorMessage: 'Session token mismatch. Reset session to open an isolated frame.',
          lang,
          theme,
        }),
      );
    return;
  }
  if (frameAuth.sessionToken) {
    writeSessionOwnerCookie(req, res, frameAuth.sessionToken);
  }
  const { id, session } = frameAuth;

  // Append non-proxy query parameters for HTML GET forms (which strip query strings from action)
  let targetRaw = queryUrl;
  if (method === 'GET') {
    try {
      const targetObj = new URL(queryUrl);
      for (const [key, val] of Object.entries(req.query)) {
        if (key === 'sessionId' || key === 'url' || key === 'lang' || key === 'theme' || key === '_r') {
          continue;
        }
        if (typeof val === 'string') {
          targetObj.searchParams.set(key, val);
        }
      }
      targetRaw = targetObj.toString();
    } catch {
      targetRaw = queryUrl;
    }
  }

  let safeUrl: string;
  try {
    safeUrl = validatePortalUrl(targetRaw);
  } catch (err) {
    res
      .status(400)
      .set('X-Content-Type-Options', 'nosniff')
      .set('Cache-Control', 'no-store')
      .type('text/html; charset=utf-8')
      .send(
        renderFrameUnavailableHtml({
          targetUrl: PORTAL_HOME_URL,
          sessionId: id,
          errorMessage: err instanceof Error ? err.message : 'Invalid portal URL',
          lang,
          theme,
        }),
      );
    return;
  }

  try {
    const encodedBody =
      method === 'POST' && req.body && typeof req.body === 'object'
        ? new URLSearchParams(
            Object.entries(req.body as Record<string, unknown>).flatMap(([k, v]) =>
              Array.isArray(v)
                ? v.map((item) => [k, String(item)] as [string, string])
                : v !== undefined
                  ? [[k, String(v)] as [string, string]]
                  : [],
            ),
          ).toString()
        : undefined;

    const frame = await fetchLiveEmbedFrame({
      session,
      sessionId: id,
      targetUrl: safeUrl,
      method,
      body: encodedBody,
    });
    res
      .status(200)
      .set('Content-Type', frame.contentType)
      .set('X-Content-Type-Options', 'nosniff')
      .set('Cache-Control', 'no-store')
      .send(frame.body);
  } catch (err) {
    const message =
      err instanceof Error
        ? err.message
        : 'jamabandi.nic.in is currently busy or unreachable from this network.';
    res
      .status(502)
      .set('X-Content-Type-Options', 'nosniff')
      .set('Cache-Control', 'no-store')
      .type('text/html; charset=utf-8')
      .send(
        renderFrameUnavailableHtml({
          targetUrl: safeUrl,
          sessionId: id,
          errorMessage: message,
          lang,
          theme,
        }),
      );
  }
}

app.get('/api/portal/frame', (req, res) => {
  void handlePortalFrameRequest(req, res, 'GET');
});

app.post(
  '/api/portal/frame',
  express.urlencoded({ extended: false, limit: '2mb' }),
  (req, res) => {
    void handlePortalFrameRequest(req, res, 'POST');
  },
);

// Proxied official assets (CSS, JS, CAPTCHA images, fonts, PDFs) with strict allowlist & MIME checks
app.get('/api/portal/asset', async (req, res) => {
  const rawUrl = typeof req.query.url === 'string' ? req.query.url : '';
  const rawReferer = typeof req.query.referer === 'string' ? req.query.referer : undefined;
  const querySid = typeof req.query.sessionId === 'string' ? req.query.sessionId : undefined;
  let safeUrl: string;
  let safeReferer: string | undefined;
  try {
    safeUrl = validatePortalUrl(rawUrl);
    if (rawReferer) {
      safeReferer = validatePortalUrl(rawReferer);
    }
  } catch (err) {
    res
      .status(400)
      .set('X-Content-Type-Options', 'nosniff')
      .send(err instanceof Error ? err.message : 'Invalid asset URL');
    return;
  }

  const assetAuth = getOrCreateSession(querySid, readSessionToken(req));
  if (assetAuth.forbidden) {
    res.status(403).set('X-Content-Type-Options', 'nosniff').send('Session access denied');
    return;
  }
  if (assetAuth.sessionToken) {
    writeSessionOwnerCookie(req, res, assetAuth.sessionToken);
  }
  const { session } = assetAuth;
  try {
    const asset = await fetchLivePortalAsset(session, safeUrl, safeReferer);
    res
      .status(200)
      .set('Content-Type', asset.contentType)
      .set('X-Content-Type-Options', 'nosniff')
      .set(
        'Cache-Control',
        asset.isDynamic
          ? 'no-store, no-cache, must-revalidate'
          : 'private, max-age=300',
      );
    if (asset.contentType === 'image/svg+xml') {
      res
        .set('Content-Disposition', 'attachment')
        .set('Content-Security-Policy', "default-src 'none'; sandbox");
    }
    if (asset.isDynamic) {
      res.set('Pragma', 'no-cache').set('Expires', '0');
    }
    res.send(asset.buffer);
  } catch {
    res.status(502).set('X-Content-Type-Options', 'nosniff').send('Asset unavailable');
  }
});

// ---- Server-side Gemini AI Assistant & Nakal Intelligence endpoints ----
// Supports verified Firebase multi-user auth (REQUIRE_USER_AUTH=true or whenever Bearer ID token is sent),
// legacy ops token (AI_REQUIRE_AUTH=true), and per-user/per-IP quotas + kill switch.
app.use('/api/ai', (req, res, next) => {
  const isStateChanging =
    req.method === 'POST' ||
    req.method === 'PUT' ||
    req.method === 'PATCH' ||
    req.method === 'DELETE';
  if (isStateChanging) {
    const allowed = isOriginAllowedForCsrf(
      req.header('origin'),
      req.header('host'),
      req.header('x-forwarded-host'),
    );
    if (!allowed) {
      res.status(403).json({
        ok: false,
        errorCode: 'HTTP_ACCESS_DENIED',
        errorMessage: 'Cross-origin AI request rejected.',
      });
      return;
    }
  }
  const isPublicStatusRoute = req.method === 'GET' && (req.path === '/status' || req.path === '/capabilities');
  const strictAuth = isStrictUserAuthRequired();
  const bearerMode = isAiAuthRequired();

  void resolveRequestPrincipal(req, res, {
    allowLegacyOpsToken: true,
    requireAuth: !isPublicStatusRoute && (strictAuth || bearerMode),
  }).then((allowed) => {
    if (!allowed) return;
    if (!isPublicStatusRoute && bearerMode && !strictAuth && !res.locals.opsTokenAuthorized && !res.locals.verifiedUser) {
      res.status(401).json({
        ok: false,
        errorCode: 'AI_UNAUTHORIZED',
        errorMessage: 'Valid bearer authorization token is required.',
      });
      return;
    }
    next();
  });
});

app.get('/api/ai/status', aiStatusRateLimiter, (_req, res) => {
  res.json(getAiStatus());
});

app.get('/api/ai/capabilities', aiStatusRateLimiter, (_req, res) => {
  const aiStatus = getAiStatus();
  const unconfiguredReason =
    'Photorealistic raster image/video generation requires a paid Gemini media API key (not enabled). Free Vector / Diagram SVG Designer and PDF/DOCX/Excel Document Builder are active!';
  res.json({
    ok: true,
    text: {
      available: aiStatus.available,
      models: (aiStatus.availableModels ?? [{ id: aiStatus.model, label: aiStatus.model }]).map((m) => ({
        id: m.id,
        label: m.label,
      })),
    },
    vectorDesigner: {
      configured: aiStatus.available,
      provider: 'gemini-helium-svg',
      aspectRatios: ['1:1', '4:3', '16:9', '3:4'],
      exports: ['svg', 'png'],
    },
    documentBuilder: {
      configured: aiStatus.available,
      provider: 'gemini-helium-docs',
      docTypes: ['report', 'application', 'table', 'checklist', 'summary', 'letter'],
      formats: ['pdf', 'docx', 'xlsx'],
    },
    imageGeneration: {
      configured: false,
      provider: 'gemini-image',
      aspectRatios: ['1:1', '3:4', '4:3', '16:9'],
      reason: unconfiguredReason,
    },
    imageEditing: {
      configured: false,
      provider: 'gemini-image',
      reason: unconfiguredReason,
    },
    videoGeneration: {
      configured: false,
      provider: 'gemini-video',
      reason: unconfiguredReason,
    },
    imageToVideo: {
      configured: false,
      provider: 'gemini-video',
      reason: unconfiguredReason,
    },
    limits: aiStatus.limits,
  });
});

// Abuse-protection & fairness quota gate for all state-changing AI model endpoints
app.use('/api/ai', (req, res, next) => {
  if (req.method !== 'POST') {
    next();
    return;
  }
  const actorKey = getActorKey(req, res);
  const cost = req.path === '/extract-nakal' ? 2 : 1;
  const reservation = aiQuotaGuard.acquire(actorKey, cost);
  if (!reservation.allowed) {
    if (reservation.retryAfterSeconds) {
      res.set('Retry-After', String(reservation.retryAfterSeconds));
    }
    const status = reservation.reason === 'KILL_SWITCH_ACTIVE' ? 503 : 429;
    logAiAuditEvent({
      correlationId: createCorrelationId(),
      route: req.path,
      actorKey,
      status,
      durationMs: 0,
      errorCode: reservation.reason ?? 'AI_RATE_LIMITED',
    });
    res.status(status).json({
      ok: false,
      errorCode: reservation.reason === 'KILL_SWITCH_ACTIVE' ? 'AI_TEMPORARILY_DISABLED' : 'AI_RATE_LIMITED',
      errorMessage: reservation.message || 'AI request limit reached. Please retry shortly.',
    });
    return;
  }
  res.once('finish', reservation.release);
  res.once('close', reservation.release);
  next();
});

app.post('/api/ai/test', async (_req, res) => {
  if (!isAiKeyConfigured()) {
    res.status(503).json({
      ok: false,
      errorCode: 'AI_KEY_MISSING',
      errorMessage: 'Server GEMINI_API_KEY is not configured yet.',
    });
    return;
  }
  const result = await runAiChatTurn({
    message: 'Reply with one short sentence confirming you are ready to assist with Haryana land records.',
    persona: 'simple_citizen',
    ownerUserId: getVerifiedUser(res)?.uid ?? 'anon',
  });
  res.status(result.ok ? 200 : 502).json(result);
});

app.post('/api/ai/chat', async (req, res) => {
  const startedAt = Date.now();
  const correlationId = createCorrelationId();
  const actorKey = getActorKey(req, res);
  const body = (req.body || {}) as Record<string, unknown>;
  const abortController = new AbortController();
  const onClose = () => {
    if (!res.writableEnded) abortController.abort();
  };
  res.once('close', onClose);
  const result = await runAiChatTurn({
    message: body.message,
    persona: body.persona,
    model: body.model,
    history: body.history,
    appContext: body.appContext,
    attachments: body.attachments,
    memoryNotes: body.memoryNotes,
    ownerUserId: getVerifiedUser(res)?.uid ?? actorKey,
    abortSignal: abortController.signal,
  });
  res.removeListener('close', onClose);
  const status = result.ok
    ? 200
    : result.errorCode === 'INVALID_INPUT' || result.errorCode === 'INVALID_ATTACHMENT'
      ? 400
      : result.errorCode === 'AI_KEY_MISSING'
        ? 503
        : result.errorCode === 'AI_RATE_LIMITED'
          ? 429
          : 502;
  logAiAuditEvent({
    correlationId,
    route: '/chat',
    actorKey,
    status,
    durationMs: Math.max(1, Date.now() - startedAt),
    errorCode: result.errorCode ?? null,
  });
  res.status(status).json(result);
});

app.post('/api/ai/continue', async (req, res) => {
  const startedAt = Date.now();
  const correlationId = createCorrelationId();
  const actorKey = getActorKey(req, res);
  const body = (req.body || {}) as Record<string, unknown>;
  const abortController = new AbortController();
  const onClose = () => {
    if (!res.writableEnded) abortController.abort();
  };
  res.once('close', onClose);
  const result = await continueAiToolTurn({
    turnStateToken: body.turnStateToken,
    toolResults: body.toolResults,
    persona: body.persona,
    model: body.model,
    appContext: body.appContext,
    memoryNotes: body.memoryNotes,
    ownerUserId: getVerifiedUser(res)?.uid ?? actorKey,
    abortSignal: abortController.signal,
  });
  res.removeListener('close', onClose);
  const status = result.ok
    ? 200
    : result.errorCode === 'TURN_NOT_FOUND'
      ? 404
      : result.errorCode === 'INVALID_CALL_ID' ||
          result.errorCode === 'REPLAYED_CALL_ID' ||
          result.errorCode === 'INVALID_TOOL_RESULTS'
        ? 400
        : result.errorCode === 'TURN_STATE_EXPIRED'
          ? 409
          : result.errorCode === 'AI_KEY_MISSING'
            ? 503
            : 502;
  logAiAuditEvent({
    correlationId,
    route: '/continue',
    actorKey,
    status,
    durationMs: Math.max(1, Date.now() - startedAt),
    errorCode: result.errorCode ?? null,
  });
  res.status(status).json(result);
});

app.post('/api/ai/extract-nakal', async (req, res) => {
  const body = (req.body || {}) as Record<string, unknown>;
  const result = await extractNakalDocument({
    attachment: body.attachment,
    userNote: body.userNote,
    model: body.model,
  });
  const status = result.ok
    ? 200
    : result.errorCode === 'INVALID_ATTACHMENT'
      ? 400
      : result.errorCode === 'AI_KEY_MISSING'
        ? 503
        : 502;
  res.status(status).json(result);
});

app.post('/api/ai/draft', async (req, res) => {
  const body = (req.body || {}) as Record<string, unknown>;
  const result = await runAiDraft({
    kind: body.kind,
    details: body.details,
    language: body.language,
    model: body.model,
  });
  const status = result.ok
    ? 200
    : result.errorCode === 'INVALID_INPUT'
      ? 400
      : result.errorCode === 'AI_KEY_MISSING'
        ? 503
        : 502;
  res.status(status).json(result);
});

app.post('/api/ai/generate-visual', async (req, res) => {
  const body = (req.body || {}) as Record<string, unknown>;
  const result = await runAiGenerateVisual({
    prompt: body.prompt,
    aspectRatio: body.aspectRatio,
    style: body.style,
    model: body.model,
  });
  const status = result.ok
    ? 200
    : result.errorCode === 'INVALID_INPUT'
      ? 400
      : result.errorCode === 'AI_KEY_MISSING'
        ? 503
        : 502;
  res.status(status).json(result);
});

app.post('/api/ai/build-document', async (req, res) => {
  const body = (req.body || {}) as Record<string, unknown>;
  const result = await runAiBuildDocument({
    prompt: body.prompt,
    docType: body.docType,
    language: body.language,
    model: body.model,
  });
  const status = result.ok
    ? 200
    : result.errorCode === 'INVALID_INPUT'
      ? 400
      : result.errorCode === 'AI_KEY_MISSING'
        ? 503
        : 502;
  res.status(status).json(result);
});

// Centralized safe error handler (prevents leaking stack traces or internals)
app.use(
  (
    err: unknown,
    _req: express.Request,
    res: express.Response,
    _next: express.NextFunction,
  ) => {
    void _next;
    const status =
      typeof err === 'object' &&
      err !== null &&
      typeof (err as { status?: unknown }).status === 'number'
        ? (err as { status: number }).status
        : 500;
    const type =
      typeof err === 'object' &&
      err !== null &&
      typeof (err as { type?: unknown }).type === 'string'
        ? (err as { type: string }).type
        : '';

    if (res.headersSent) {
      return;
    }
    if (status === 413 || type === 'entity.too.large') {
      res.status(413).json({
        reachable: false,
        correlationId: createCorrelationId(),
        errorCode: 'INVALID_PORTAL_RESPONSE',
        errorMessage: 'Request payload exceeds the allowed size limit.',
      });
      return;
    }
    if (status === 400 || type === 'entity.parse.failed') {
      res.status(400).json({
        reachable: false,
        correlationId: createCorrelationId(),
        errorCode: 'INVALID_PORTAL_RESPONSE',
        errorMessage: 'Malformed JSON request body.',
      });
      return;
    }
    res.status(500).json({
      reachable: false,
      correlationId: createCorrelationId(),
      errorCode: 'UNKNOWN_NETWORK_ERROR',
      errorMessage: 'Unexpected server error.',
    });
  },
);

async function startServer() {
  const port = Number(process.env.PORT) || 3000;

  if (process.env.NODE_ENV !== 'production') {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.join(__dirname, 'dist');
    app.use(express.static(distDir));
    app.get('/{*path}', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  app.listen(port, '0.0.0.0', () => {
    console.log(`Jamabandi Companion server listening on http://localhost:${port}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start server:', err);
  process.exit(1);
});
