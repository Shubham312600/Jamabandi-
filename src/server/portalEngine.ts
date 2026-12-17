import * as cheerio from 'cheerio';
import crypto from 'node:crypto';
import net from 'node:net';
import type {
  CaptchaTokenState,
  DiscoveredMenuLink,
  FormRadioGroup,
  FormRadioOption,
  FormSelectField,
  FormSubmitButton,
  FormTextField,
  NativePortalPage,
  ParsedActionLink,
  ParsedResultTable,
  SelectOption,
} from '../shared/types.ts';

const ALLOWED_PORTAL_HOSTS = new Set([
  'jamabandi.nic.in',
  'www.jamabandi.nic.in',
  'haris.jamabandi.nic.in',
  'halris.jamabandi.nic.in',
]);

export const PORTAL_HOME_URL = 'https://jamabandi.nic.in/DefaultPages/Default.aspx';

const DESKTOP_USER_AGENT =
  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36';

interface StoredCookie {
  name: string;
  value: string;
  domain: string;
  path: string;
  expiresAt: number;
}

export interface SessionRecord {
  cookies: StoredCookie[];
  refreshCount: number;
  lastToken: string;
  lastRefreshedAtMillis: number;
  updatedAt: number;
}

const sessions = new Map<string, SessionRecord>();
let globalTokenSeq = 0;

const MAX_SESSIONS = 200;
const SESSION_TTL_MS = 1000 * 60 * 60 * 2;

export function nextCaptchaToken(): string {
  globalTokenSeq += 1;
  const nonce = crypto.randomBytes(2).toString('hex').toUpperCase();
  return `CAP-${String(globalTokenSeq).padStart(4, '0')}-${nonce}`;
}

export function getOrCreateSession(sessionId?: string): { id: string; session: SessionRecord } {
  const now = Date.now();
  for (const [key, val] of sessions.entries()) {
    if (now - val.updatedAt > SESSION_TTL_MS) {
      sessions.delete(key);
    }
  }
  if (sessions.size >= MAX_SESSIONS) {
    const oldestKey = sessions.keys().next().value;
    if (oldestKey) sessions.delete(oldestKey);
  }

  const cleanId =
    sessionId && /^[a-zA-Z0-9_-]{8,64}$/.test(sessionId) ? sessionId : crypto.randomUUID();
  let session = sessions.get(cleanId);
  if (!session) {
    session = {
      cookies: [],
      refreshCount: 1,
      lastToken: nextCaptchaToken(),
      lastRefreshedAtMillis: now,
      updatedAt: now,
    };
    sessions.set(cleanId, session);
  } else {
    session.updatedAt = now;
  }
  return { id: cleanId, session };
}

export function buildTokenState(session: SessionRecord): CaptchaTokenState {
  return {
    token: session.lastToken,
    refreshCount: session.refreshCount,
    lastRefreshedAtMillis: session.lastRefreshedAtMillis,
    hasActiveSessionCookie: session.cookies.length > 0,
  };
}

export function recordSessionTokenRefresh(session: SessionRecord, token?: string): CaptchaTokenState {
  session.lastToken = token || nextCaptchaToken();
  session.refreshCount += 1;
  session.lastRefreshedAtMillis = Date.now();
  session.updatedAt = Date.now();
  return buildTokenState(session);
}

export function resetSessionTokens(session: SessionRecord): CaptchaTokenState {
  session.cookies = [];
  session.lastToken = nextCaptchaToken();
  session.refreshCount += 1;
  session.lastRefreshedAtMillis = Date.now();
  session.updatedAt = Date.now();
  return buildTokenState(session);
}

/**
 * Strictly validates that any outbound URL targets the official Haryana Jamabandi NIC domain
 * over HTTP/HTTPS without embedded credentials, non-standard ports, or IP literals.
 */
export function validatePortalUrl(rawUrl: string): string {
  const parsed = new URL(rawUrl);
  if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
    throw new Error('Only HTTP/HTTPS portal URLs are allowed');
  }
  if (parsed.username || parsed.password) {
    throw new Error('Portal URLs must not contain credentials');
  }
  if (parsed.port) {
    throw new Error('Custom ports are not allowed for portal URLs');
  }
  const host = parsed.hostname.toLowerCase();
  if (net.isIP(host) !== 0) {
    throw new Error('Direct IP portal hosts are not allowed');
  }
  if (!ALLOWED_PORTAL_HOSTS.has(host)) {
    throw new Error(`Host not in Haryana Jamabandi allowlist: ${host}`);
  }
  return parsed.toString();
}

export function isOfficialMenuUrl(rawUrl: string): boolean {
  try {
    const parsed = new URL(rawUrl);
    if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') return false;
    if (parsed.username || parsed.password || parsed.port) return false;
    const host = parsed.hostname.toLowerCase();
    if (net.isIP(host) !== 0) return false;
    return (
      host === 'jamabandi.nic.in' ||
      host.endsWith('.jamabandi.nic.in') ||
      host === 'nic.in' ||
      host.endsWith('.nic.in') ||
      host === 'haryana.gov.in' ||
      host.endsWith('.haryana.gov.in')
    );
  } catch {
    return false;
  }
}

function saveSetCookies(session: SessionRecord, urlStr: string, headers: Headers): void {
  const parsedUrl = new URL(urlStr);
  const host = parsedUrl.hostname.toLowerCase();
  const getSetCookie = (headers as unknown as { getSetCookie?: () => string[] }).getSetCookie;
  const rawList: string[] =
    typeof getSetCookie === 'function'
      ? getSetCookie.call(headers)
      : headers.get('set-cookie')
        ? [headers.get('set-cookie') as string]
        : [];

  for (const raw of rawList) {
    const parts = raw.split(';').map((p) => p.trim());
    const first = parts[0];
    if (!first) continue;
    const eqIdx = first.indexOf('=');
    if (eqIdx <= 0) continue;
    const name = first.slice(0, eqIdx).trim();
    const value = first.slice(eqIdx + 1).trim();
    let domain = host;
    let path = '/';
    let expiresAt = Number.MAX_SAFE_INTEGER;
    for (const attr of parts.slice(1)) {
      const [k, ...rest] = attr.split('=');
      const key = k.trim().toLowerCase();
      const val = rest.join('=').trim();
      if (key === 'domain' && val) {
        domain = val.replace(/^\./, '').toLowerCase();
      } else if (key === 'path' && val) {
        path = val;
      } else if (key === 'max-age' && val) {
        const secs = Number(val);
        if (!Number.isNaN(secs)) expiresAt = Date.now() + secs * 1000;
      } else if (key === 'expires' && val) {
        const ts = Date.parse(val);
        if (!Number.isNaN(ts)) expiresAt = ts;
      }
    }
    session.cookies = session.cookies.filter(
      (c) => !(c.name === name && c.domain === domain && c.path === path),
    );
    if (expiresAt > Date.now()) {
      session.cookies.push({ name, value, domain, path, expiresAt });
    }
  }
}

function cookieHeaderForUrl(session: SessionRecord, urlStr: string): string {
  const parsed = new URL(urlStr);
  const host = parsed.hostname.toLowerCase();
  const pathname = parsed.pathname || '/';
  const now = Date.now();
  session.cookies = session.cookies.filter((c) => c.expiresAt > now);
  return session.cookies
    .filter((c) => (host === c.domain || host.endsWith(`.${c.domain}`)) && pathname.startsWith(c.path))
    .map((c) => `${c.name}=${c.value}`)
    .join('; ');
}

async function fetchWithTimeout(
  urlStr: string,
  init: RequestInit,
  timeoutMs = 7000,
): Promise<Response> {
  const safeUrl = validatePortalUrl(urlStr);
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(safeUrl, {
      ...init,
      signal: controller.signal,
      redirect: 'follow',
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
  }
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

function resolveAbsUrl(baseUrl: string, relative?: string | null): string | null {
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
    return new URL(trimmed, baseUrl).toString();
  } catch {
    return null;
  }
}

export async function fetchLivePortalMenu(): Promise<{
  reachable: boolean;
  links: DiscoveredMenuLink[];
  errorMessage?: string;
}> {
  try {
    const res = await fetchWithTimeout(
      PORTAL_HOME_URL,
      {
        method: 'GET',
        headers: {
          'User-Agent': DESKTOP_USER_AGENT,
          Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
          'Accept-Language': 'en-US,en;q=0.9',
          'Upgrade-Insecure-Requests': '1',
        },
      },
      6500,
    );
    if (!res.ok) {
      return { reachable: false, links: [], errorMessage: `HTTP ${res.status}` };
    }
    const html = await res.text();
    const finalUrl = res.url || PORTAL_HOME_URL;
    const $ = cheerio.load(html);
    const seen = new Set<string>();
    const links: DiscoveredMenuLink[] = [];

    $('nav a[href], .navbar a[href], #menu a[href], .menu a[href], ul.nav a[href], header a[href], a[href]').each(
      (_, el) => {
        const anchor = $(el);
        const rawHref = (anchor.attr('href') || '').trim();
        const title = anchor.text().replace(/\s+/g, ' ').trim();
        if (title.length < 3 || title.length > 75) return;
        const absUrl = resolveAbsUrl(finalUrl, rawHref);
        if (!absUrl || !isOfficialMenuUrl(absUrl)) return;
        if (seen.has(absUrl)) return;
        seen.add(absUrl);
        links.push({ title, url: absUrl });
      },
    );

    return { reachable: true, links };
  } catch (err) {
    const msg = err instanceof Error ? err.message : 'Unable to reach jamabandi.nic.in';
    return { reachable: false, links: [], errorMessage: msg };
  }
}

export async function fetchLiveFormPage(
  session: SessionRecord,
  targetUrl: string,
): Promise<NativePortalPage> {
  const start = Date.now();
  const safeUrl = validatePortalUrl(targetUrl);
  const cookieHeader = cookieHeaderForUrl(session, safeUrl);
  let res = await fetchWithTimeout(
    safeUrl,
    {
      method: 'GET',
      headers: {
        'User-Agent': DESKTOP_USER_AGENT,
        Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
        'Accept-Language': 'en-US,en;q=0.9',
        'Upgrade-Insecure-Requests': '1',
        ...(cookieHeader ? { Cookie: cookieHeader } : {}),
      },
    },
    7000,
  );
  if (res.status === 404 && !safeUrl.toLowerCase().endsWith('.aspx')) {
    res = await fetchWithTimeout(
      validatePortalUrl(`${safeUrl}.aspx`),
      {
        method: 'GET',
        headers: {
          'User-Agent': DESKTOP_USER_AGENT,
          Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
          'Accept-Language': 'en-US,en;q=0.9',
          'Upgrade-Insecure-Requests': '1',
          ...(cookieHeader ? { Cookie: cookieHeader } : {}),
        },
      },
      7000,
    );
  }
  saveSetCookies(session, res.url || safeUrl, res.headers);
  if (!res.ok) {
    throw new Error(`HTTP ${res.status}`);
  }
  const html = await res.text();
  const finalUrl = res.url || safeUrl;
  const elapsed = Math.max(1, Date.now() - start);
  return parseHtmlToPage(session, html, finalUrl, elapsed, true);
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
  },
): Promise<NativePortalPage> {
  const start = Date.now();
  const postUrl = validatePortalUrl(page.formActionUrl || page.currentUrl);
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

  const origin = new URL(page.currentUrl).origin;
  const cookieHeader = cookieHeaderForUrl(session, postUrl);
  const res = await fetchWithTimeout(
    postUrl,
    {
      method: 'POST',
      headers: {
        'User-Agent': DESKTOP_USER_AGENT,
        'Content-Type': 'application/x-www-form-urlencoded',
        Referer: page.currentUrl,
        Origin: origin,
        Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
        'Accept-Language': 'en-US,en;q=0.9',
        ...(cookieHeader ? { Cookie: cookieHeader } : {}),
      },
      body: body.toString(),
    },
    8000,
  );
  saveSetCookies(session, res.url || postUrl, res.headers);
  if (!res.ok) {
    throw new Error(`HTTP ${res.status}`);
  }
  const html = await res.text();
  const finalUrl = res.url || postUrl;
  const elapsed = Math.max(1, Date.now() - start);
  return parseHtmlToPage(session, html, finalUrl, elapsed, Boolean(params.fetchCaptchaImage));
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
): Promise<string | null> {
  if (/^data:image\/(png|jpeg|jpg|gif|webp|bmp);base64,[A-Za-z0-9+/=]+$/i.test(imageUrl.trim())) {
    return imageUrl.trim();
  }
  try {
    const urlObj = new URL(validatePortalUrl(imageUrl));
    urlObj.searchParams.set('_tok', session.lastToken);
    urlObj.searchParams.set('_t', String(Date.now()));
    const safeReferer = validatePortalUrl(refererUrl);
    const cookieHeader = cookieHeaderForUrl(session, urlObj.toString());
    const res = await fetchWithTimeout(
      urlObj.toString(),
      {
        method: 'GET',
        headers: {
          'User-Agent': DESKTOP_USER_AGENT,
          Referer: safeReferer,
          Accept: 'image/avif,image/webp,image/apng,image/*,*/*;q=0.8',
          ...(cookieHeader ? { Cookie: cookieHeader } : {}),
        },
      },
      6000,
    );
    saveSetCookies(session, res.url || urlObj.toString(), res.headers);
    if (!res.ok) return null;
    const rawType = (res.headers.get('content-type') || 'image/png').split(';')[0].trim().toLowerCase();
    if (!SAFE_IMAGE_MIMES.has(rawType)) return null;
    const buf = Buffer.from(await res.arrayBuffer());
    if (buf.length === 0 || buf.length > 512 * 1024) return null;
    return `data:${rawType};base64,${buf.toString('base64')}`;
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
): Promise<NativePortalPage> {
  const $ = cheerio.load(html);
  const pageTitle = $('title').text().trim() || 'Jamabandi Haryana';

  const form = $('form#aspnetForm, form#form1, form[method="post"], form[method="POST"], form').first();
  const formActionAttr = form.attr('action');
  const formActionUrl = resolveAbsUrl(currentUrl, formActionAttr) || currentUrl;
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
  scope.find('select').each((_, el) => {
    const sel = $(el);
    const name = (sel.attr('name') || '').trim();
    if (!name) return;
    const id = (sel.attr('id') || '').trim();
    const options: SelectOption[] = [];
    sel.find('option').each((__, opt) => {
      const optEl = $(opt);
      options.push({
        value: optEl.attr('value') ?? '',
        label: optEl.text().replace(/\s+/g, ' ').trim(),
        selected: optEl.attr('selected') !== undefined,
      });
    });
    if (options.length === 0) return;
    const selectedValue = (options.find((o) => o.selected) ?? options[0]).value;
    const onChange = sel.attr('onchange') || '';
    selectFields.push({
      name,
      id,
      label: resolveFieldLabel(sel, id, name),
      options,
      selectedValue,
      triggersPostBack: onChange.toLowerCase().includes('__dopostback'),
    });
  });

  const radioMap = new Map<string, { label: string; options: FormRadioOption[] }>();
  scope.find('input').each((_, el) => {
    const radio = $(el);
    if ((radio.attr('type') || '').toLowerCase() !== 'radio') return;
    const name = (radio.attr('name') || '').trim();
    if (!name) return;
    const id = (radio.attr('id') || '').trim();
    const value = radio.attr('value') ?? '';
    const checked = radio.attr('checked') !== undefined;
    const snippet = `${radio.attr('onclick') || ''} ${radio.attr('onchange') || ''}`;
    const triggersPostBack = snippet.toLowerCase().includes('__dopostback');
    const pbMatch = snippet.match(/__doPostBack\(\s*'([^']*)'/i);
    const postBackTarget = pbMatch ? pbMatch[1] : '';
    const optLabel = findLabelForId(id) || cleanIdentifierLabel(value);
    if (!radioMap.has(name)) {
      radioMap.set(name, { label: resolveFieldLabel(radio, id, name), options: [] });
    }
    radioMap.get(name)!.options.push({
      value,
      label: optLabel,
      checked,
      triggersPostBack,
      postBackTarget,
    });
  });

  const radioGroups: FormRadioGroup[] = Array.from(radioMap.entries()).map(([name, info]) => ({
    name,
    label: info.label,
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
    const isCaptchaField =
      name.toLowerCase().includes('captcha') ||
      id.toLowerCase().includes('captcha') ||
      label.toLowerCase().includes('captcha');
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
        .find('a[href]')
        .each((___, a) => {
          const abs = resolveAbsUrl(currentUrl, $(a).attr('href'));
          if (abs) {
            rowLinks.push({ label: $(a).text().trim() || 'Open', url: abs });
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

  // Actionable PDF / Deed / Print links discovered on page
  const actionLinks: ParsedActionLink[] = [];
  const seenActionUrls = new Set<string>();
  $('a[href$=".pdf" i], a[href*="ShowDeed" i], a[href*="Nakal" i], a[href*="Print" i]').each((_, el) => {
    if (actionLinks.length >= 20) return;
    const a = $(el);
    const abs = resolveAbsUrl(currentUrl, a.attr('href'));
    const label = a.text().replace(/\s+/g, ' ').trim();
    if (abs && abs.startsWith('http') && label.length >= 2 && label.length <= 60 && !seenActionUrls.has(abs)) {
      seenActionUrls.add(abs);
      actionLinks.push({ label, url: abs });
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

  $('img').each((_, el) => {
    const img = $(el);
    const meta = `${img.attr('id') || ''} ${img.attr('src') || ''} ${img.attr('alt') || ''} ${img.attr('class') || ''}`.toLowerCase();
    if (
      meta.includes('captcha') ||
      meta.includes('cimage') ||
      meta.includes('verify') ||
      meta.includes('secimg') ||
      meta.includes('random') ||
      meta.includes('capimg') ||
      meta.includes('validate') ||
      meta.includes('image.aspx') ||
      meta.includes('img.aspx') ||
      meta.includes('.ashx')
    ) {
      pushCandidate(img.attr('src') || '');
    }
  });

  // Proximity search near detected captcha input fields
  const decorationTokens = ['logo', 'nic', 'gov', 'header', 'footer', 'banner', 'calendar', 'refresh', 'reload', 'reset', 'arrow', '.svg'];
  for (const field of textFields.filter((f) => f.isCaptchaField)) {
    const inputEl = field.id
      ? $(`#${field.id.replace(/([^\w-])/g, '\\$1')}`).first()
      : $('input').filter((_, el) => $(el).attr('name') === field.name).first();
    let parent = inputEl.parent();
    for (let depth = 0; depth < 5 && parent.length; depth += 1) {
      parent.find('img').each((_, imgEl) => {
        const img = $(imgEl);
        const s = (img.attr('src') || '').toLowerCase();
        const i = (img.attr('id') || '').toLowerCase();
        const a = (img.attr('alt') || '').toLowerCase();
        if (!decorationTokens.some((t) => s.includes(t) || i.includes(t) || a.includes(t))) {
          pushCandidate(img.attr('src') || '');
        }
      });
      parent = parent.parent();
    }
  }

  let captchaImageUrl: string | null = null;
  let captchaImageDataUrl: string | null = null;
  for (const rawSrc of candidateSrcs.slice(0, 2)) {
    const resolved = rawSrc.startsWith('data:image/') ? rawSrc : resolveAbsUrl(currentUrl, rawSrc);
    if (!resolved) continue;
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

  const token = nextCaptchaToken();
  recordSessionTokenRefresh(session, token);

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
    captchaRefreshToken: token,
    fetchDurationMs,
    cachedDropdownCount: 0,
    tables,
    actionLinks,
    serverNotice: notice,
  };
}
