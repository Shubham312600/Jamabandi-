import type {
  CircuitState,
  DiscoveredMenuLink,
  NativePortalPage,
} from '../shared/types.ts';

const RETRYABLE_HTTP_STATUSES = new Set([408, 425, 429, 500, 502, 503, 504, 520, 521, 522, 523, 524]);

const FAILOVER_HOST_MAP: Record<string, string[]> = {
  'jamabandi.nic.in': ['jamabandi.nic.in', 'www.jamabandi.nic.in'],
  'www.jamabandi.nic.in': ['www.jamabandi.nic.in', 'jamabandi.nic.in'],
};

export interface CircuitBreakerConfig {
  failureThreshold: number;
  cooldownMs: number;
}

export interface CircuitSnapshot {
  state: CircuitState;
  consecutiveFailures: number;
  cooldownRemainingSeconds: number;
  lastSuccessAtMillis: number | null;
  lastFailureAtMillis: number | null;
  lastFailureMessage: string | null;
}

export class CircuitBreaker {
  private readonly failureThreshold: number;
  private readonly cooldownMs: number;
  private state: CircuitState = 'closed';
  private consecutiveFailures = 0;
  private openedAtMillis = 0;
  private lastSuccessAtMillis: number | null = null;
  private lastFailureAtMillis: number | null = null;
  private lastFailureMessage: string | null = null;

  constructor(config?: Partial<CircuitBreakerConfig>) {
    this.failureThreshold = Math.max(1, config?.failureThreshold ?? 3);
    this.cooldownMs = Math.max(1000, config?.cooldownMs ?? 20_000);
  }

  canAttempt(now = Date.now()): boolean {
    if (this.state === 'closed') return true;
    if (this.state === 'open') {
      if (now - this.openedAtMillis >= this.cooldownMs) {
        this.state = 'half_open';
        return true;
      }
      return false;
    }
    return true;
  }

  recordSuccess(now = Date.now()): void {
    this.state = 'closed';
    this.consecutiveFailures = 0;
    this.openedAtMillis = 0;
    this.lastSuccessAtMillis = now;
    this.lastFailureMessage = null;
  }

  recordFailure(message: string, now = Date.now()): void {
    this.consecutiveFailures += 1;
    this.lastFailureAtMillis = now;
    this.lastFailureMessage = message.slice(0, 240);
    if (this.state === 'half_open' || this.consecutiveFailures >= this.failureThreshold) {
      this.state = 'open';
      this.openedAtMillis = now;
    }
  }

  reset(): void {
    this.state = 'closed';
    this.consecutiveFailures = 0;
    this.openedAtMillis = 0;
    this.lastFailureMessage = null;
  }

  snapshot(now = Date.now()): CircuitSnapshot {
    if (this.state === 'open' && now - this.openedAtMillis >= this.cooldownMs) {
      this.state = 'half_open';
    }
    const cooldownRemainingMs =
      this.state === 'open' ? Math.max(0, this.cooldownMs - (now - this.openedAtMillis)) : 0;
    return {
      state: this.state,
      consecutiveFailures: this.consecutiveFailures,
      cooldownRemainingSeconds: Math.ceil(cooldownRemainingMs / 1000),
      lastSuccessAtMillis: this.lastSuccessAtMillis,
      lastFailureAtMillis: this.lastFailureAtMillis,
      lastFailureMessage: this.lastFailureMessage,
    };
  }
}

export interface CacheEntry<T> {
  value: T;
  storedAtMillis: number;
}

export class SnapshotCache<T> {
  private readonly maxEntries: number;
  private readonly maxAgeMs: number;
  private readonly store = new Map<string, CacheEntry<T>>();

  constructor(options?: { maxEntries?: number; maxAgeMs?: number }) {
    this.maxEntries = Math.max(1, options?.maxEntries ?? 24);
    this.maxAgeMs = Math.max(60_000, options?.maxAgeMs ?? 1000 * 60 * 60 * 24 * 7);
  }

  set(key: string, value: T, now = Date.now()): void {
    if (this.store.has(key)) {
      this.store.delete(key);
    }
    while (this.store.size >= this.maxEntries) {
      const oldestKey = this.store.keys().next().value;
      if (oldestKey === undefined) break;
      this.store.delete(oldestKey);
    }
    this.store.set(key, { value, storedAtMillis: now });
  }

  get(key: string, now = Date.now()): CacheEntry<T> | null {
    const entry = this.store.get(key);
    if (!entry) return null;
    if (now - entry.storedAtMillis > this.maxAgeMs) {
      this.store.delete(key);
      return null;
    }
    // Touch LRU order
    this.store.delete(key);
    this.store.set(key, entry);
    return entry;
  }

  size(now = Date.now()): number {
    for (const [k, v] of this.store.entries()) {
      if (now - v.storedAtMillis > this.maxAgeMs) {
        this.store.delete(k);
      }
    }
    return this.store.size;
  }

  clear(): void {
    this.store.clear();
  }
}

export function normalizeSnapshotKey(rawUrl: string): string {
  try {
    const parsed = new URL(rawUrl);
    const canonicalHost =
      parsed.hostname.toLowerCase() === 'www.jamabandi.nic.in'
        ? 'jamabandi.nic.in'
        : parsed.hostname.toLowerCase();
    const pathname = parsed.pathname.toLowerCase().replace(/\/+$/, '') || '/';
    return `https://${canonicalHost}${pathname}`;
  } catch {
    return rawUrl.trim().toLowerCase();
  }
}

/**
 * Strips volatile session-bound tokens and expired captcha bytes before storing
 * a public portal form shell as a stale-while-error fallback snapshot.
 */
export function sanitizePageForSnapshotCache(page: NativePortalPage): NativePortalPage {
  return {
    ...page,
    hiddenFields: {},
    captchaImageDataUrl: null,
    captchaImageUrl: null,
    captchaTextPrompt: null,
    captchaRefreshTarget: null,
    captchaRefreshArgument: '',
    captchaState: 'not_requested',
    captchaChallengeRevision: 0,
    cachedDropdownCount: page.selectFields.reduce((acc, f) => acc + f.options.length, 0),
    tables: [],
    actionLinks: page.actionLinks.slice(0, 12),
    serverNotice: null,
  };
}

export function buildFailoverUrls(rawUrl: string, validateFn: (u: string) => string): string[] {
  const safePrimary = validateFn(rawUrl);
  const parsed = new URL(safePrimary);
  const host = parsed.hostname.toLowerCase();
  const candidates = FAILOVER_HOST_MAP[host] ?? [host];
  const out: string[] = [];
  for (const candidateHost of candidates) {
    const clone = new URL(safePrimary);
    clone.hostname = candidateHost;
    try {
      const validated = validateFn(clone.toString());
      if (!out.includes(validated)) {
        out.push(validated);
      }
    } catch {
      // Skip any disallowed candidate host
    }
  }
  return out.length > 0 ? out : [safePrimary];
}

export function isRetryableHttpStatus(status: number): boolean {
  return RETRYABLE_HTTP_STATUSES.has(status);
}

export function isRetryableNetworkError(err: unknown): boolean {
  if (!(err instanceof Error)) return false;
  const msg = `${err.name} ${err.message}`.toLowerCase();
  if (
    msg.includes('not in haryana jamabandi allowlist') ||
    msg.includes('credentials') ||
    msg.includes('custom ports') ||
    msg.includes('direct ip')
  ) {
    return false;
  }
  return (
    msg.includes('timed out') ||
    msg.includes('timeout') ||
    msg.includes('abort') ||
    msg.includes('econnreset') ||
    msg.includes('econnrefused') ||
    msg.includes('enotfound') ||
    msg.includes('ehostunreach') ||
    msg.includes('etimedout') ||
    msg.includes('fetch failed') ||
    msg.includes('socket') ||
    msg.includes('http 429') ||
    msg.includes('http 5') ||
    msg.includes('http 408')
  );
}

export function parseRetryAfterMs(headerValue: string | null, maxMs = 4000): number | null {
  if (!headerValue) return null;
  const trimmed = headerValue.trim();
  const seconds = Number(trimmed);
  if (Number.isFinite(seconds) && seconds >= 0) {
    return Math.min(maxMs, Math.round(seconds * 1000));
  }
  const parsedDate = Date.parse(trimmed);
  if (!Number.isNaN(parsedDate)) {
    const delta = parsedDate - Date.now();
    if (delta > 0) return Math.min(maxMs, delta);
  }
  return null;
}

export function calculateBackoffMs(
  attemptIndex: number,
  options?: { baseMs?: number; maxMs?: number; randomFn?: () => number },
): number {
  const baseMs = options?.baseMs ?? 350;
  const maxMs = options?.maxMs ?? 2400;
  const randomFn = options?.randomFn ?? Math.random;
  const exp = Math.min(maxMs, baseMs * Math.pow(2, Math.max(0, attemptIndex)));
  // Equal jitter: guarantees minimum breathing room while spreading traffic bursts
  const half = exp * 0.5;
  return Math.round(half + half * Math.max(0, Math.min(1, randomFn())));
}

export function isTrafficBusyMessage(message: string | null | undefined): boolean {
  if (!message) return false;
  return /(timed out|timeout|429|502|503|504|52\d|unavailable|busy|econnreset|etimedout|fetch failed|circuit)/i.test(
    message,
  );
}

function defaultSleep(ms: number): Promise<void> {
  if (ms <= 0) return Promise.resolve();
  return new Promise((resolve) => setTimeout(resolve, ms));
}

export class CoalescedRequestTracker<T> {
  private readonly inFlight = new Map<string, Promise<T>>();

  run(key: string, factory: () => Promise<T>): Promise<T> {
    const existing = this.inFlight.get(key);
    if (existing) return existing;
    const promise = factory().finally(() => {
      if (this.inFlight.get(key) === promise) {
        this.inFlight.delete(key);
      }
    });
    this.inFlight.set(key, promise);
    return promise;
  }

  get activeCount(): number {
    return this.inFlight.size;
  }
}

export interface ResilientAttemptResult<T> {
  value: T;
  attempts: number;
  failoverHostUsed: string | null;
}

export async function runWithResilience<T>(params: {
  urls: string[];
  circuitBreaker: CircuitBreaker;
  maxAttempts?: number;
  baseTimeoutMs?: number;
  baseBackoffMs?: number;
  maxBackoffMs?: number;
  sleepFn?: (ms: number) => Promise<void>;
  randomFn?: () => number;
  forceBypassCircuit?: boolean;
  executeAttempt: (url: string, timeoutMs: number, attemptNumber: number) => Promise<{
    value: T;
    retryAfterMs?: number | null;
  }>;
}): Promise<ResilientAttemptResult<T>> {
  const {
    urls,
    circuitBreaker,
    maxAttempts = 3,
    baseTimeoutMs = 5500,
    baseBackoffMs = 350,
    maxBackoffMs = 2000,
    sleepFn = defaultSleep,
    randomFn = Math.random,
    forceBypassCircuit = false,
    executeAttempt,
  } = params;

  if (!forceBypassCircuit && !circuitBreaker.canAttempt()) {
    const snap = circuitBreaker.snapshot();
    throw new Error(
      `jamabandi.nic.in was unavailable on the last attempt. Pausing briefly before retrying in ${snap.cooldownRemainingSeconds}s.`,
    );
  }

  const primaryHost = (() => {
    try {
      return new URL(urls[0]).hostname.toLowerCase();
    } catch {
      return '';
    }
  })();

  let lastError: Error = new Error('jamabandi.nic.in is currently unreachable.');
  const totalAttempts = Math.max(1, Math.min(4, maxAttempts));

  for (let i = 0; i < totalAttempts; i += 1) {
    const candidateUrl = urls[i % urls.length];
    const candidateHost = (() => {
      try {
        return new URL(candidateUrl).hostname.toLowerCase();
      } catch {
        return '';
      }
    })();
    const adaptiveTimeoutMs = Math.min(12_000, Math.round(baseTimeoutMs + i * 2500));

    try {
      const result = await executeAttempt(candidateUrl, adaptiveTimeoutMs, i + 1);
      circuitBreaker.recordSuccess();
      return {
        value: result.value,
        attempts: i + 1,
        failoverHostUsed: candidateHost && candidateHost !== primaryHost ? candidateHost : null,
      };
    } catch (err) {
      lastError = err instanceof Error ? err : new Error(String(err));
      const retryable = isRetryableNetworkError(lastError);
      if (!retryable || i === totalAttempts - 1) {
        if (retryable) {
          circuitBreaker.recordFailure(lastError.message);
        }
        throw lastError;
      }
      const retryAfterMatch = /retry-after\s+(\d+)\s*s/i.exec(lastError.message);
      const retryAfterWaitMs = retryAfterMatch
        ? Math.min(4000, Math.max(0, Number(retryAfterMatch[1]) * 1000))
        : null;
      const waitMs =
        retryAfterWaitMs !== null && retryAfterWaitMs > 0
          ? retryAfterWaitMs
          : calculateBackoffMs(i, {
              baseMs: baseBackoffMs,
              maxMs: maxBackoffMs,
              randomFn,
            });
      await sleepFn(waitMs);
    }
  }

  circuitBreaker.recordFailure(lastError.message);
  throw lastError;
}

// Shared singleton state for the Express backend runtime
export const portalCircuitBreaker = new CircuitBreaker({
  failureThreshold: 3,
  cooldownMs: 20_000,
});

export const portalPageSnapshotCache = new SnapshotCache<NativePortalPage>({
  maxEntries: 24,
  maxAgeMs: 1000 * 60 * 60 * 24 * 7,
});

export const portalMenuSnapshotCache = new SnapshotCache<DiscoveredMenuLink[]>({
  maxEntries: 2,
  maxAgeMs: 1000 * 60 * 60 * 24 * 7,
});

export const menuCoalescer = new CoalescedRequestTracker<{
  reachable: boolean;
  links: DiscoveredMenuLink[];
  errorMessage?: string;
  resilience: {
    source: 'live' | 'stale_cache';
    attempts: number;
    circuitState: CircuitState;
    failoverHostUsed?: string | null;
    cachedAtMillis?: number | null;
    cacheAgeSeconds?: number | null;
    isTrafficBusy?: boolean;
    lastError?: string | null;
  };
}>();

export const pageCoalescer = new CoalescedRequestTracker<{
  page: NativePortalPage;
  attempts: number;
  failoverHostUsed: string | null;
}>();
