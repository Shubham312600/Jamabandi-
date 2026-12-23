import type express from 'express';

/**
 * Pure helper evaluating whether an incoming HTTP Origin header is permitted
 * for state-changing cookie-authenticated requests (CSRF defense-in-depth).
 *
 * Rules:
 * - Absent Origin header: allowed (native OkHttp / CLI / same-origin non-fetch).
 * - Sandbox frame route (`/api/portal/frame`): caller must exempt it before calling,
 *   because sandboxed iframes without `allow-same-origin` emit `Origin: null` on form POSTs.
 * - Explicit `null` origin on JSON API routes: rejected.
 * - Explicit http(s) origin: must match `X-Forwarded-Host` (first hop) or `Host`.
 */
export function isOriginAllowedForCsrf(
  originHeader: string | undefined,
  hostHeader: string | undefined,
  forwardedHostHeader?: string | undefined,
): boolean {
  if (!originHeader || originHeader.trim() === '') return true;
  const trimmedOrigin = originHeader.trim();
  if (trimmedOrigin.toLowerCase() === 'null') return false;

  let parsedOrigin: URL;
  try {
    parsedOrigin = new URL(trimmedOrigin);
  } catch {
    return false;
  }
  if (parsedOrigin.protocol !== 'https:' && parsedOrigin.protocol !== 'http:') {
    return false;
  }

  const originHost = parsedOrigin.host.toLowerCase();
  const candidates = new Set<string>();
  if (forwardedHostHeader) {
    const first = forwardedHostHeader.split(',')[0]?.trim().toLowerCase();
    if (first) candidates.add(first);
  }
  if (hostHeader) {
    const h = hostHeader.trim().toLowerCase();
    if (h) candidates.add(h);
  }
  if (candidates.size === 0) return false;
  return candidates.has(originHost);
}

/**
 * Redacts sensitive query parameter values and fragments from URLs before logging or display.
 */
export function redactUrlForLogs(rawUrl: string): string {
  try {
    const parsed = new URL(rawUrl);
    const sensitiveKeys = /token|session|cookie|auth|secret|key|password|captcha|sig/i;
    for (const key of [...parsed.searchParams.keys()]) {
      if (sensitiveKeys.test(key)) {
        parsed.searchParams.set(key, '[REDACTED]');
      }
    }
    parsed.hash = '';
    return parsed.toString();
  } catch {
    return '[INVALID_URL]';
  }
}

/**
 * Validates that a JSON backup/import payload does not contain forbidden secret keys
 * or unsafe prototype-pollution keys (`__proto__`, `constructor`, `prototype`).
 */
export function hasUnsafeOrSecretImportKeys(value: unknown, depth = 0): boolean {
  if (depth > 8 || !value || typeof value !== 'object') return false;
  const forbiddenKeys = new Set(['__proto__', 'constructor', 'prototype']);
  const secretKeyPattern = /(session[_-]?token|encryption[_-]?key|private[_-]?key|api[_-]?key|secret|password|cookie|authorization)/i;

  if (Array.isArray(value)) {
    return value.some((item) => hasUnsafeOrSecretImportKeys(item, depth + 1));
  }

  for (const [k, v] of Object.entries(value as Record<string, unknown>)) {
    if (forbiddenKeys.has(k)) return true;
    if (secretKeyPattern.test(k)) return true;
    if (hasUnsafeOrSecretImportKeys(v, depth + 1)) return true;
  }
  return false;
}

/**
 * Applies baseline HTTP security headers without breaking embedded preview iframes.
 */
export function securityHeadersMiddleware(
  req: express.Request,
  res: express.Response,
  next: express.NextFunction,
): void {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('Referrer-Policy', 'strict-origin-when-cross-origin');
  res.setHeader('Permissions-Policy', 'camera=(), microphone=(), geolocation=()');
  res.setHeader('Cross-Origin-Opener-Policy', 'same-origin-allow-popups');
  const isSecure = req.secure || req.header('x-forwarded-proto') === 'https';
  if (isSecure) {
    res.setHeader('Strict-Transport-Security', 'max-age=31536000; includeSubDomains');
  }
  next();
}
