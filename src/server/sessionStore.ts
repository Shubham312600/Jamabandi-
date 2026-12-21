import crypto from 'node:crypto';
import type { StoredCookie } from './cookieJar.ts';

/**
 * Envelope format for encrypting portal cookies at rest in shared/multi-instance session stores.
 * Uses AES-256-GCM with a key derived from SESSION_ENCRYPTION_KEY (or ephemeral runtime CSPRNG key).
 */
export interface EncryptedCookieEnvelope {
  v: 1;
  iv: string;
  tag: string;
  ct: string;
}

const RAW_ENC_KEY = process.env.SESSION_ENCRYPTION_KEY;

/**
 * Validates and derives a 32-byte AES-256-GCM key.
 * Fails closed when an explicit key is supplied but too short/invalid,
 * or when requireExplicit is true and no key is configured.
 */
export function resolveEncryptionKey(rawKey?: string, requireExplicit = false): Buffer {
  const trimmed = rawKey?.trim();
  if (!trimmed) {
    if (requireExplicit) {
      throw new Error(
        'SESSION_ENCRYPTION_KEY is required when persistent/shared session encryption is enabled.',
      );
    }
    return crypto.randomBytes(32);
  }
  if (trimmed.length < 32) {
    throw new Error(
      'SESSION_ENCRYPTION_KEY must be at least 32 characters long (fail-closed validation).',
    );
  }
  return crypto.createHash('sha256').update(trimmed).digest();
}

/**
 * Fails closed if deployment requests an external/multi-instance session store
 * before a Redis/database adapter is wired into portalEngine.
 */
export function assertSupportedSessionStoreConfig(env: NodeJS.ProcessEnv = process.env): 'in_memory_single_instance' {
  const mode = env.SESSION_STORE_MODE?.trim().toLowerCase();
  const requireExternal = env.REQUIRE_EXTERNAL_SESSION_STORE?.trim().toLowerCase() === 'true';
  if (requireExternal || (mode && mode !== 'in_memory' && mode !== 'memory')) {
    throw new Error(
      `Unsupported SESSION_STORE_MODE="${mode || 'external'}": configure a shared Redis/database SessionStore adapter before multi-instance Cloud Run use.`,
    );
  }
  return 'in_memory_single_instance';
}

const REQUIRE_PERSISTENT_KEY =
  process.env.REQUIRE_PERSISTENT_SESSION_KEY?.trim().toLowerCase() === 'true';
const DERIVED_ENC_KEY = resolveEncryptionKey(RAW_ENC_KEY, REQUIRE_PERSISTENT_KEY);

export function hasPersistentEncryptionKey(): boolean {
  return Boolean(RAW_ENC_KEY && RAW_ENC_KEY.trim().length >= 32);
}

export function encryptCookiesEnvelope(
  cookies: StoredCookie[],
  keyOverride?: Buffer,
): EncryptedCookieEnvelope {
  const key = keyOverride ?? DERIVED_ENC_KEY;
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', key, iv);
  const plaintext = Buffer.from(JSON.stringify(cookies), 'utf8');
  const ct = Buffer.concat([cipher.update(plaintext), cipher.final()]);
  const tag = cipher.getAuthTag();
  return {
    v: 1,
    iv: iv.toString('base64url'),
    tag: tag.toString('base64url'),
    ct: ct.toString('base64url'),
  };
}

export function decryptCookiesEnvelope(
  envelope: EncryptedCookieEnvelope,
  keyOverride?: Buffer,
): StoredCookie[] {
  if (!envelope || envelope.v !== 1) {
    throw new Error('Unsupported encrypted session envelope version');
  }
  const key = keyOverride ?? DERIVED_ENC_KEY;
  const iv = Buffer.from(envelope.iv, 'base64url');
  const tag = Buffer.from(envelope.tag, 'base64url');
  const ct = Buffer.from(envelope.ct, 'base64url');
  const decipher = crypto.createDecipheriv('aes-256-gcm', key, iv);
  decipher.setAuthTag(tag);
  const plaintext = Buffer.concat([decipher.update(ct), decipher.final()]).toString('utf8');
  const parsed: unknown = JSON.parse(plaintext);
  return Array.isArray(parsed) ? (parsed as StoredCookie[]) : [];
}

/**
 * Shared SessionStore interface so deployments running multiple Cloud Run instances can swap in
 * a Redis-compatible or encrypted database-backed adapter without changing portalEngine callers.
 */
export interface SessionStore<T extends { updatedAt: number }> {
  readonly kind: 'in_memory' | 'external';
  get(id: string): T | undefined;
  set(id: string, record: T): void;
  delete(id: string): boolean;
  entries(): IterableIterator<[string, T]>;
  readonly size: number;
  evictExpired(ttlMs: number, nowMs?: number): number;
}

export class InMemorySessionStore<T extends { updatedAt: number }> implements SessionStore<T> {
  readonly kind = 'in_memory' as const;
  private readonly map = new Map<string, T>();
  private readonly maxEntries: number;

  constructor(maxEntries = 200) {
    this.maxEntries = maxEntries;
  }

  get(id: string): T | undefined {
    return this.map.get(id);
  }

  set(id: string, record: T): void {
    if (!this.map.has(id) && this.map.size >= this.maxEntries) {
      const oldestKey = this.map.keys().next().value;
      if (oldestKey) this.map.delete(oldestKey);
    }
    this.map.set(id, record);
  }

  delete(id: string): boolean {
    return this.map.delete(id);
  }

  entries(): IterableIterator<[string, T]> {
    return this.map.entries();
  }

  get size(): number {
    return this.map.size;
  }

  evictExpired(ttlMs: number, nowMs = Date.now()): number {
    let removed = 0;
    for (const [key, val] of this.map.entries()) {
      if (nowMs - val.updatedAt > ttlMs) {
        this.map.delete(key);
        removed += 1;
      }
    }
    return removed;
  }
}

/**
 * Per-session async mutex with TTL timeout to serialize stateful ASP.NET WebForms operations
 * (dropdown postbacks, CAPTCHA refreshes, submissions) for the same session while allowing
 * independent users to execute concurrently.
 */
export class SessionOperationLock {
  private readonly tails = new Map<string, Promise<void>>();

  async runExclusive<T>(
    sessionKey: string,
    fn: () => Promise<T>,
    timeoutMs = 20_000,
  ): Promise<T> {
    const prev = this.tails.get(sessionKey) ?? Promise.resolve();
    let release!: () => void;
    const gate = new Promise<void>((resolve) => {
      release = resolve;
    });
    const nextTail = prev.then(() => gate);
    this.tails.set(sessionKey, nextTail);

    await prev;
    let released = false;
    const safeRelease = () => {
      if (released) return;
      released = true;
      release();
      if (this.tails.get(sessionKey) === nextTail) {
        this.tails.delete(sessionKey);
      }
    };

    const lockTimer = setTimeout(safeRelease, Math.max(1000, timeoutMs));
    try {
      return await fn();
    } finally {
      clearTimeout(lockTimer);
      safeRelease();
    }
  }

  get activeKeyCount(): number {
    return this.tails.size;
  }
}
