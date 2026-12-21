/**
 * Standards-compliant RFC 6265 cookie jar tailored for the official Haryana Jamabandi portal.
 * Enforces exact domain/host-only matching (with explicit jamabandi.nic.in <-> www.jamabandi.nic.in
 * apex-pair sharing only), path boundary matching, Max-Age/Expires handling, Secure enforcement,
 * HttpOnly/SameSite attribute retention, replacement/deletion, and redirect cookie scoping.
 */

export type CookieSameSite = 'Strict' | 'Lax' | 'None';

export interface StoredCookie {
  name: string;
  value: string;
  domain: string;
  hostOnly: boolean;
  path: string;
  expiresAt: number;
  secure: boolean;
  httpOnly: boolean;
  sameSite?: CookieSameSite;
}

export const APEX_PORTAL_PAIR = new Set(['jamabandi.nic.in', 'www.jamabandi.nic.in']);

const MAX_COOKIES_PER_SESSION = 64;
const MAX_COOKIE_VALUE_LEN = 4096;

/**
 * Checks whether a target host is allowed to share a portal session cookie with a cookie domain.
 * Prevents leaking cookies to unrelated subdomains (e.g. sub.jamabandi.nic.in) or other hosts.
 */
export function hostsSharePortalSession(hostA: string, hostB: string): boolean {
  const a = hostA.toLowerCase().replace(/^\./, '');
  const b = hostB.toLowerCase().replace(/^\./, '');
  if (!a || !b) return false;
  if (a === b) return true;
  if (APEX_PORTAL_PAIR.has(a) && APEX_PORTAL_PAIR.has(b)) return true;
  return false;
}

/**
 * RFC 6265 section 5.1.3 domain-matching check.
 */
export function domainMatchesCookie(requestHost: string, cookie: StoredCookie): boolean {
  const host = requestHost.toLowerCase();
  const domain = cookie.domain.toLowerCase();
  if (!host || !domain) return false;
  if (cookie.hostOnly) {
    return hostsSharePortalSession(host, domain);
  }
  if (host === domain) return true;
  if (APEX_PORTAL_PAIR.has(host) && APEX_PORTAL_PAIR.has(domain)) return true;
  return host.endsWith(`.${domain}`);
}

/**
 * RFC 6265 section 5.1.4 default-path algorithm.
 */
export function computeDefaultCookiePath(requestPathname: string): string {
  if (!requestPathname || !requestPathname.startsWith('/')) return '/';
  if (requestPathname === '/') return '/';
  const lastSlash = requestPathname.lastIndexOf('/');
  if (lastSlash <= 0) return '/';
  return requestPathname.slice(0, lastSlash);
}

/**
 * RFC 6265 section 5.1.4 path-matching algorithm.
 */
export function pathMatchesCookie(requestPathname: string, cookiePath: string): boolean {
  const reqPath = requestPathname || '/';
  const cPath = cookiePath || '/';
  if (reqPath === cPath) return true;
  if (!reqPath.startsWith(cPath)) return false;
  if (cPath.endsWith('/')) return true;
  return reqPath.charAt(cPath.length) === '/';
}

/**
 * Splits a combined Set-Cookie header string without breaking `Expires=Wed, 21 Oct ...` dates.
 */
export function splitCombinedSetCookieHeader(header: string): string[] {
  const out: string[] = [];
  let start = 0;
  let inExpires = false;

  for (let i = 0; i < header.length; i += 1) {
    const ch = header[i];
    if (ch === ';') {
      inExpires = false;
      continue;
    }
    if (ch === '=') {
      const lookback = header.slice(Math.max(0, i - 8), i).toLowerCase();
      if (lookback.endsWith('expires')) {
        inExpires = true;
      }
      continue;
    }
    if (ch === ',') {
      if (inExpires) {
        inExpires = false;
        continue;
      }
      const nextChunk = header.slice(i + 1);
      if (/^\s*[^;=,\s]+=/.test(nextChunk)) {
        const piece = header.slice(start, i).trim();
        if (piece) out.push(piece);
        start = i + 1;
      }
    }
  }

  const tail = header.slice(start).trim();
  if (tail) out.push(tail);
  return out;
}

export function extractRawSetCookies(headers: Headers): string[] {
  const getSetCookie = (headers as unknown as { getSetCookie?: () => string[] }).getSetCookie;
  if (typeof getSetCookie === 'function') {
    return getSetCookie.call(headers).filter((v) => typeof v === 'string' && v.trim().length > 0);
  }
  const combined = headers.get('set-cookie');
  if (!combined) return [];
  return splitCombinedSetCookieHeader(combined);
}

/**
 * Parses a single RFC 6265 Set-Cookie header against the response URL.
 * Returns null if invalid or rejected because Domain does not match the issuing host.
 */
export function parseSetCookieHeader(
  rawHeader: string,
  responseUrl: string,
  nowMs = Date.now(),
): { cookie: StoredCookie; deleted: boolean } | null {
  const parsedUrl = new URL(responseUrl);
  const requestHost = parsedUrl.hostname.toLowerCase();
  const requestPath = parsedUrl.pathname || '/';

  const segments = rawHeader.split(';').map((s) => s.trim()).filter(Boolean);
  if (segments.length === 0) return null;

  const pair = segments[0];
  const eqIdx = pair.indexOf('=');
  if (eqIdx <= 0) return null;

  const name = pair.slice(0, eqIdx).trim();
  const value = pair.slice(eqIdx + 1).trim();
  if (!name || name.length > 256 || value.length > MAX_COOKIE_VALUE_LEN) return null;
  if (/[\r\n;]/.test(name) || /[\r\n]/.test(value)) return null;

  let domain = requestHost;
  let hostOnly = true;
  let path = computeDefaultCookiePath(requestPath);
  let maxAgeExpiresAt: number | null = null;
  let expiresAttrAt: number | null = null;
  let secure = false;
  let httpOnly = false;
  let sameSite: CookieSameSite | undefined;

  for (const attr of segments.slice(1)) {
    const attrEq = attr.indexOf('=');
    const key = (attrEq >= 0 ? attr.slice(0, attrEq) : attr).trim().toLowerCase();
    const val = attrEq >= 0 ? attr.slice(attrEq + 1).trim() : '';

    if (key === 'domain' && val) {
      const normalized = val.replace(/^\./, '').toLowerCase();
      // Reject cookies trying to set a Domain outside the issuing host (or public suffix like nic.in)
      if (!normalized || !normalized.includes('.')) return null;
      if (normalized === 'nic.in' || normalized === 'gov.in' || normalized === 'haryana.gov.in') {
        return null;
      }
      const matchesIssuer =
        requestHost === normalized ||
        requestHost.endsWith(`.${normalized}`) ||
        (APEX_PORTAL_PAIR.has(requestHost) && APEX_PORTAL_PAIR.has(normalized));
      if (!matchesIssuer) return null;
      domain = normalized;
      hostOnly = false;
    } else if (key === 'path' && val && val.startsWith('/')) {
      path = val;
    } else if (key === 'max-age' && val) {
      if (/^-?\d+$/.test(val)) {
        const secs = Number(val);
        maxAgeExpiresAt = secs <= 0 ? 0 : nowMs + secs * 1000;
      }
    } else if (key === 'expires' && val) {
      const ts = Date.parse(val);
      if (!Number.isNaN(ts)) {
        expiresAttrAt = ts;
      }
    } else if (key === 'secure') {
      secure = true;
    } else if (key === 'httponly') {
      httpOnly = true;
    } else if (key === 'samesite' && val) {
      const lower = val.toLowerCase();
      if (lower === 'strict') sameSite = 'Strict';
      else if (lower === 'lax') sameSite = 'Lax';
      else if (lower === 'none') sameSite = 'None';
    }
  }

  // RFC 6265: Max-Age takes precedence over Expires
  const expiresAt =
    maxAgeExpiresAt !== null
      ? maxAgeExpiresAt
      : expiresAttrAt !== null
        ? expiresAttrAt
        : Number.MAX_SAFE_INTEGER;

  const deleted = expiresAt <= nowMs;
  return {
    cookie: {
      name,
      value,
      domain,
      hostOnly,
      path,
      expiresAt,
      secure,
      httpOnly,
      ...(sameSite ? { sameSite } : {}),
    },
    deleted,
  };
}

/**
 * Applies all Set-Cookie headers from an HTTP response into an existing cookie list.
 */
export function applySetCookies(
  existing: StoredCookie[],
  responseUrl: string,
  headers: Headers,
  nowMs = Date.now(),
): StoredCookie[] {
  const rawHeaders = extractRawSetCookies(headers);
  if (rawHeaders.length === 0) {
    return existing.filter((c) => c.expiresAt > nowMs);
  }

  let next = existing.filter((c) => c.expiresAt > nowMs);
  for (const raw of rawHeaders) {
    const parsed = parseSetCookieHeader(raw, responseUrl, nowMs);
    if (!parsed) continue;
    const { cookie, deleted } = parsed;
    next = next.filter(
      (c) =>
        !(
          c.name === cookie.name &&
          c.path === cookie.path &&
          hostsSharePortalSession(c.domain, cookie.domain)
        ),
    );
    if (!deleted) {
      next.push(cookie);
    }
  }

  if (next.length > MAX_COOKIES_PER_SESSION) {
    next = next.slice(next.length - MAX_COOKIES_PER_SESSION);
  }
  return next;
}

/**
 * Builds the RFC 6265 Cookie header for an outbound request URL.
 * Respects domain, path, expiration, and Secure attributes.
 */
export function buildCookieHeader(
  cookies: StoredCookie[],
  requestUrl: string,
  nowMs = Date.now(),
): { header: string; activeCookies: StoredCookie[] } {
  const parsed = new URL(requestUrl);
  const host = parsed.hostname.toLowerCase();
  const pathname = parsed.pathname || '/';
  const isHttps = parsed.protocol === 'https:';

  const activeCookies = cookies.filter((c) => c.expiresAt > nowMs);
  const matching = activeCookies
    .filter((c) => {
      if (c.secure && !isHttps) return false;
      if (!domainMatchesCookie(host, c)) return false;
      if (!pathMatchesCookie(pathname, c.path)) return false;
      return true;
    })
    // RFC 6265: longer paths are listed first
    .sort((a, b) => b.path.length - a.path.length);

  const seen = new Set<string>();
  const pairs: string[] = [];
  for (const c of matching) {
    const key = `${c.name}|${c.path}`;
    if (seen.has(key)) continue;
    seen.add(key);
    pairs.push(`${c.name}=${c.value}`);
  }
  return { header: pairs.join('; '), activeCookies };
}
