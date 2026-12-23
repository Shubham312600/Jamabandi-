export interface AiQuotaConfig {
  perMinutePerIp: number;
  perDayPerIp: number;
  globalDaily: number;
  maxConcurrent: number;
  maxBuckets?: number;
}

export interface AiQuotaCheckResult {
  allowed: boolean;
  reason?: 'RATE_LIMIT_MINUTE' | 'RATE_LIMIT_DAILY_IP' | 'GLOBAL_DAILY_BUDGET' | 'CONCURRENCY_LIMIT';
  retryAfterSeconds?: number;
  message?: string;
}

export type AiAccessMode = 'public_anonymous' | 'bearer_protected';

function parsePositiveIntEnv(
  raw: string | undefined,
  fallback: number,
  min: number,
  max: number,
): number {
  if (!raw || !raw.trim()) return fallback;
  const parsed = Number.parseInt(raw.trim(), 10);
  if (!Number.isFinite(parsed) || parsed < min) return fallback;
  return Math.min(parsed, max);
}

export function resolveAiAccessMode(env: NodeJS.ProcessEnv = process.env): AiAccessMode {
  return env.AI_REQUIRE_AUTH?.trim().toLowerCase() === 'true'
    ? 'bearer_protected'
    : 'public_anonymous';
}

export function getAiQuotaConfigFromEnv(env: NodeJS.ProcessEnv = process.env): AiQuotaConfig {
  return {
    perMinutePerIp: parsePositiveIntEnv(env.AI_RATE_LIMIT_PER_MIN, 12, 1, 120),
    perDayPerIp: parsePositiveIntEnv(env.AI_DAILY_LIMIT_PER_IP, 60, 1, 5000),
    globalDaily: parsePositiveIntEnv(env.AI_GLOBAL_DAILY_LIMIT, 1000, 1, 100_000),
    maxConcurrent: parsePositiveIntEnv(env.AI_MAX_CONCURRENT, 6, 1, 100),
    maxBuckets: 2000,
  };
}

function utcDayKey(nowMs: number): string {
  return new Date(nowMs).toISOString().slice(0, 10);
}

function secondsUntilNextUtcDay(nowMs: number): number {
  const d = new Date(nowMs);
  const nextMidnight = Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate() + 1, 0, 0, 0, 0);
  return Math.max(1, Math.ceil((nextMidnight - nowMs) / 1000));
}

/**
 * In-memory abuse-protection guard for public anonymous `/api/ai/*` endpoints.
 * Enforces:
 * - per-IP rolling 1-minute limit
 * - per-IP UTC daily quota
 * - global UTC daily spend circuit-breaker
 * - max concurrent in-flight AI calls
 *
 * Weighted requests (e.g. `extract-nakal` PDF/image analysis = 2 units) consume
 * proportionally more quota than standard text turns (= 1 unit).
 */
export class AiQuotaGuard {
  private readonly minuteBuckets = new Map<string, { count: number; resetAt: number }>();
  private readonly dailyIpBuckets = new Map<string, { day: string; count: number }>();
  private globalDay = '';
  private globalCount = 0;
  private activeConcurrent = 0;
  private readonly getConfig: () => AiQuotaConfig;

  constructor(getConfig: () => AiQuotaConfig = getAiQuotaConfigFromEnv) {
    this.getConfig = getConfig;
  }

  getLimitsSnapshot(): Omit<AiQuotaConfig, 'maxBuckets'> {
    const cfg = this.getConfig();
    return {
      perMinutePerIp: cfg.perMinutePerIp,
      perDayPerIp: cfg.perDayPerIp,
      globalDaily: cfg.globalDaily,
      maxConcurrent: cfg.maxConcurrent,
    };
  }

  getActiveConcurrent(): number {
    return this.activeConcurrent;
  }

  private prune(nowMs: number, day: string, maxBuckets: number): void {
    if (this.minuteBuckets.size > maxBuckets) {
      for (const [key, entry] of this.minuteBuckets.entries()) {
        if (entry.resetAt <= nowMs) this.minuteBuckets.delete(key);
      }
      if (this.minuteBuckets.size > maxBuckets) {
        const overflow = this.minuteBuckets.size - maxBuckets;
        let removed = 0;
        for (const key of this.minuteBuckets.keys()) {
          this.minuteBuckets.delete(key);
          removed += 1;
          if (removed >= overflow) break;
        }
      }
    }
    if (this.dailyIpBuckets.size > maxBuckets) {
      for (const [key, entry] of this.dailyIpBuckets.entries()) {
        if (entry.day !== day) this.dailyIpBuckets.delete(key);
      }
      if (this.dailyIpBuckets.size > maxBuckets) {
        const overflow = this.dailyIpBuckets.size - maxBuckets;
        let removed = 0;
        for (const key of this.dailyIpBuckets.keys()) {
          this.dailyIpBuckets.delete(key);
          removed += 1;
          if (removed >= overflow) break;
        }
      }
    }
  }

  /**
   * Attempts to reserve quota + a concurrency slot.
   * When `allowed` is true, caller MUST invoke `release()` once the request finishes.
   */
  acquire(
    clientKey: string,
    cost = 1,
    nowMs = Date.now(),
  ): AiQuotaCheckResult & { release: () => void } {
    const cfg = this.getConfig();
    const safeCost = Math.max(1, Math.min(10, Math.floor(cost)));
    const safeClientKey = clientKey.trim().slice(0, 128) || 'unknown';
    const day = utcDayKey(nowMs);
    const noop = () => {};

    if (this.globalDay !== day) {
      this.globalDay = day;
      this.globalCount = 0;
    }

    this.prune(nowMs, day, cfg.maxBuckets ?? 2000);

    // 1. Concurrency cap
    if (this.activeConcurrent >= cfg.maxConcurrent) {
      return {
        allowed: false,
        reason: 'CONCURRENCY_LIMIT',
        retryAfterSeconds: 5,
        message: 'AI assistant is handling too many requests right now. Please retry in a few seconds.',
        release: noop,
      };
    }

    // 2. Global daily circuit-breaker
    if (this.globalCount + safeCost > cfg.globalDaily) {
      const retryAfterSeconds = secondsUntilNextUtcDay(nowMs);
      return {
        allowed: false,
        reason: 'GLOBAL_DAILY_BUDGET',
        retryAfterSeconds,
        message: 'Daily public AI quota has been reached. Offline calculators and manual Jamabandi tools remain available.',
        release: noop,
      };
    }

    // 3. Per-IP daily cap
    let ipDaily = this.dailyIpBuckets.get(safeClientKey);
    if (!ipDaily || ipDaily.day !== day) {
      ipDaily = { day, count: 0 };
      this.dailyIpBuckets.set(safeClientKey, ipDaily);
    }
    if (ipDaily.count + safeCost > cfg.perDayPerIp) {
      const retryAfterSeconds = secondsUntilNextUtcDay(nowMs);
      return {
        allowed: false,
        reason: 'RATE_LIMIT_DAILY_IP',
        retryAfterSeconds,
        message: `Daily limit reached for your connection (${cfg.perDayPerIp}/day). Try again tomorrow or use offline calculators.`,
        release: noop,
      };
    }

    // 4. Per-IP rolling 1-minute cap
    let ipMinute = this.minuteBuckets.get(safeClientKey);
    if (!ipMinute || ipMinute.resetAt <= nowMs) {
      ipMinute = { count: 0, resetAt: nowMs + 60_000 };
      this.minuteBuckets.set(safeClientKey, ipMinute);
    }
    if (ipMinute.count + safeCost > cfg.perMinutePerIp) {
      const retryAfterSeconds = Math.max(1, Math.ceil((ipMinute.resetAt - nowMs) / 1000));
      return {
        allowed: false,
        reason: 'RATE_LIMIT_MINUTE',
        retryAfterSeconds,
        message: `Too many AI requests. Please wait ${retryAfterSeconds}s before trying again.`,
        release: noop,
      };
    }

    // Reserve all counters atomically
    ipMinute.count += safeCost;
    ipDaily.count += safeCost;
    this.globalCount += safeCost;
    this.activeConcurrent += 1;

    let released = false;
    return {
      allowed: true,
      release: () => {
        if (released) return;
        released = true;
        this.activeConcurrent = Math.max(0, this.activeConcurrent - 1);
      },
    };
  }
}
