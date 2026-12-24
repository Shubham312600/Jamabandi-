import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';

export interface VerifiedFirebaseUser {
  uid: string;
  email: string | null;
  emailVerified: boolean;
  authTime: number;
  issuedAt: number;
  expiresAt: number;
  provider: 'firebase';
}

export type AuthVerificationFailureCode =
  | 'AUTH_MISSING'
  | 'AUTH_MALFORMED'
  | 'AUTH_UNKNOWN_KID'
  | 'AUTH_INVALID_SIGNATURE'
  | 'AUTH_EXPIRED'
  | 'AUTH_NOT_YET_VALID'
  | 'AUTH_WRONG_ISSUER'
  | 'AUTH_WRONG_AUDIENCE'
  | 'AUTH_INVALID_SUBJECT'
  | 'AUTH_REVOKED'
  | 'AUTH_UNAVAILABLE';

export interface AuthVerificationResult {
  ok: boolean;
  user?: VerifiedFirebaseUser;
  errorCode?: AuthVerificationFailureCode;
  errorMessage?: string;
}

export interface FirebaseTokenVerifierOptions {
  projectId?: string;
  nowMs?: () => number;
  fetchCerts?: () => Promise<Record<string, string>>;
  isRevoked?: (uid: string, authTimeSec: number) => Promise<boolean> | boolean;
  clockSkewSeconds?: number;
}

const GOOGLE_CERTS_URL =
  'https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com';

let cachedCerts: { certs: Record<string, string>; expiresAt: number } | null = null;
let cachedProjectId: string | null | undefined;

export function resolveFirebaseProjectId(env: NodeJS.ProcessEnv = process.env): string {
  const explicit = env.FIREBASE_PROJECT_ID?.trim();
  if (explicit) return explicit;
  if (cachedProjectId !== undefined && env === process.env) {
    return cachedProjectId ?? '';
  }
  try {
    const cfgPath = path.resolve(process.cwd(), 'firebase-applet-config.json');
    const raw = fs.readFileSync(cfgPath, 'utf8');
    const parsed = JSON.parse(raw) as { projectId?: unknown };
    const id = typeof parsed.projectId === 'string' ? parsed.projectId.trim() : '';
    if (env === process.env) cachedProjectId = id;
    return id;
  } catch {
    if (env === process.env) cachedProjectId = '';
    return '';
  }
}

export function isStrictUserAuthRequired(env: NodeJS.ProcessEnv = process.env): boolean {
  return env.REQUIRE_USER_AUTH?.trim().toLowerCase() === 'true';
}

function parseMaxAgeSeconds(cacheControl: string | null): number {
  if (!cacheControl) return 3600;
  const match = cacheControl.match(/max-age=(\d+)/i);
  if (!match) return 3600;
  const seconds = Number.parseInt(match[1], 10);
  if (!Number.isFinite(seconds) || seconds < 60) return 60;
  return Math.min(seconds, 86_400);
}

async function fetchGooglePublicCerts(): Promise<Record<string, string>> {
  const now = Date.now();
  if (cachedCerts && cachedCerts.expiresAt > now) {
    return cachedCerts.certs;
  }
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 5000);
  try {
    const res = await fetch(GOOGLE_CERTS_URL, { signal: controller.signal });
    if (!res.ok) {
      throw new Error(`Google certs endpoint returned HTTP ${res.status}`);
    }
    const json = (await res.json()) as Record<string, unknown>;
    const certs: Record<string, string> = {};
    for (const [k, v] of Object.entries(json)) {
      if (typeof k === 'string' && typeof v === 'string' && v.includes('BEGIN CERTIFICATE')) {
        certs[k] = v;
      }
    }
    if (Object.keys(certs).length === 0) {
      throw new Error('No valid certificates returned by Google securetoken endpoint');
    }
    const maxAgeSec = parseMaxAgeSeconds(res.headers.get('cache-control'));
    cachedCerts = {
      certs,
      expiresAt: now + maxAgeSec * 1000,
    };
    return certs;
  } finally {
    clearTimeout(timer);
  }
}

function decodeBase64UrlJson(segment: string): Record<string, unknown> | null {
  try {
    const buf = Buffer.from(segment, 'base64url');
    const parsed: unknown = JSON.parse(buf.toString('utf8'));
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return null;
    return parsed as Record<string, unknown>;
  } catch {
    return null;
  }
}

export function extractBearerToken(authHeader: string | undefined): string | null {
  if (!authHeader || typeof authHeader !== 'string') return null;
  const trimmed = authHeader.trim();
  if (!trimmed.toLowerCase().startsWith('bearer ')) return null;
  const token = trimmed.slice(7).trim();
  return token.length > 0 ? token : null;
}

/**
 * Cryptographically verifies a Firebase ID token (RS256) against Google's public X.509 certs.
 * Checks algorithm, key ID, signature, issuer, audience, expiry, issued-at, subject UID,
 * and optional revocation check. Never trusts client-supplied user IDs or roles.
 */
export async function verifyFirebaseIdToken(
  rawToken: string | null | undefined,
  options: FirebaseTokenVerifierOptions = {},
): Promise<AuthVerificationResult> {
  const token = typeof rawToken === 'string' ? rawToken.trim() : '';
  if (!token) {
    return {
      ok: false,
      errorCode: 'AUTH_MISSING',
      errorMessage: 'Sign in required. Missing authentication token.',
    };
  }

  const projectId = (options.projectId ?? resolveFirebaseProjectId()).trim();
  if (!projectId) {
    return {
      ok: false,
      errorCode: 'AUTH_UNAVAILABLE',
      errorMessage: 'Authentication project is not configured on the server.',
    };
  }

  const parts = token.split('.');
  if (parts.length !== 3 || !parts[0] || !parts[1] || !parts[2]) {
    return {
      ok: false,
      errorCode: 'AUTH_MALFORMED',
      errorMessage: 'Malformed authentication token.',
    };
  }

  const header = decodeBase64UrlJson(parts[0]);
  const payload = decodeBase64UrlJson(parts[1]);
  if (!header || !payload) {
    return {
      ok: false,
      errorCode: 'AUTH_MALFORMED',
      errorMessage: 'Unable to parse authentication token.',
    };
  }

  if (header.alg !== 'RS256' || typeof header.kid !== 'string' || !header.kid.trim()) {
    return {
      ok: false,
      errorCode: 'AUTH_MALFORMED',
      errorMessage: 'Unsupported authentication token format.',
    };
  }

  let certs: Record<string, string>;
  try {
    certs = await (options.fetchCerts ?? fetchGooglePublicCerts)();
  } catch {
    return {
      ok: false,
      errorCode: 'AUTH_UNAVAILABLE',
      errorMessage: 'Authentication verification service is temporarily unavailable.',
    };
  }

  const certPem = certs[header.kid];
  if (!certPem) {
    return {
      ok: false,
      errorCode: 'AUTH_UNKNOWN_KID',
      errorMessage: 'Authentication token key is unrecognized or rotated. Please sign in again.',
    };
  }

  let sigValid: boolean;
  try {
    const signingInput = `${parts[0]}.${parts[1]}`;
    const signature = Buffer.from(parts[2], 'base64url');
    const verifier = crypto.createVerify('RSA-SHA256');
    verifier.update(signingInput);
    verifier.end();
    sigValid = verifier.verify(certPem, signature);
  } catch {
    sigValid = false;
  }

  if (!sigValid) {
    return {
      ok: false,
      errorCode: 'AUTH_INVALID_SIGNATURE',
      errorMessage: 'Invalid authentication token signature.',
    };
  }

  const nowSec = Math.floor((options.nowMs?.() ?? Date.now()) / 1000);
  const skew = Math.max(0, Math.min(300, options.clockSkewSeconds ?? 60));

  const exp = typeof payload.exp === 'number' ? payload.exp : Number.NaN;
  const iat = typeof payload.iat === 'number' ? payload.iat : Number.NaN;
  const authTime = typeof payload.auth_time === 'number' ? payload.auth_time : iat;

  if (!Number.isFinite(exp) || exp <= nowSec - skew) {
    return {
      ok: false,
      errorCode: 'AUTH_EXPIRED',
      errorMessage: 'Your session token has expired. Please refresh or sign in again.',
    };
  }

  if (!Number.isFinite(iat) || iat > nowSec + skew) {
    return {
      ok: false,
      errorCode: 'AUTH_NOT_YET_VALID',
      errorMessage: 'Authentication token issued-at time is invalid.',
    };
  }

  if (Number.isFinite(authTime) && authTime > nowSec + skew) {
    return {
      ok: false,
      errorCode: 'AUTH_NOT_YET_VALID',
      errorMessage: 'Authentication time is invalid.',
    };
  }

  const expectedIss = `https://securetoken.google.com/${projectId}`;
  if (payload.iss !== expectedIss) {
    return {
      ok: false,
      errorCode: 'AUTH_WRONG_ISSUER',
      errorMessage: 'Authentication token issuer does not match this app.',
    };
  }

  if (payload.aud !== projectId) {
    return {
      ok: false,
      errorCode: 'AUTH_WRONG_AUDIENCE',
      errorMessage: 'Authentication token audience does not match this app.',
    };
  }

  const sub = typeof payload.sub === 'string' ? payload.sub.trim() : '';
  if (!sub || sub.length > 128 || !/^[a-zA-Z0-9_-]+$/.test(sub)) {
    return {
      ok: false,
      errorCode: 'AUTH_INVALID_SUBJECT',
      errorMessage: 'Authentication token is missing a valid user ID.',
    };
  }

  if (options.isRevoked) {
    const revoked = await options.isRevoked(sub, Number.isFinite(authTime) ? authTime : 0);
    if (revoked) {
      return {
        ok: false,
        errorCode: 'AUTH_REVOKED',
        errorMessage: 'This session has been revoked. Please sign in again.',
      };
    }
  }

  const email = typeof payload.email === 'string' && payload.email.includes('@') ? payload.email : null;
  const emailVerified = payload.email_verified === true;

  return {
    ok: true,
    user: {
      uid: sub,
      email,
      emailVerified,
      authTime: Number.isFinite(authTime) ? authTime : iat,
      issuedAt: iat,
      expiresAt: exp,
      provider: 'firebase',
    },
  };
}

/**
 * Produces a short, non-reversible anonymized hash of a user ID or IP for routine logs
 * so operations can correlate usage without logging raw emails, UIDs, or PII.
 */
export function anonymizeActorForLogs(actorKey: string): string {
  return crypto.createHash('sha256').update(actorKey).digest('hex').slice(0, 12);
}

/**
 * Strips untrusted ownership/identity fields from request bodies before handlers run.
 * Authorization must always derive identity from the verified token, never from the body.
 */
export function stripUntrustedIdentityFields(body: unknown): Record<string, unknown> {
  if (!body || typeof body !== 'object' || Array.isArray(body)) return {};
  const forbidden = new Set(['userId', 'ownerId', 'ownerUserId', 'uid', 'email', 'role', 'isAdmin']);
  const out: Record<string, unknown> = {};
  for (const [k, v] of Object.entries(body as Record<string, unknown>)) {
    if (!forbidden.has(k)) out[k] = v;
  }
  return out;
}

export function clearCertCacheForTest(): void {
  cachedCerts = null;
}
