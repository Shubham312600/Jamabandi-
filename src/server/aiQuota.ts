export interface AiQuotaConfig {
  perMinutePerIp: number;
  perDayPerIp: number;
  perMonthPerUser?: number;
  maxConcurrentPerUser?: number;
  globalDaily: number;
  maxConcurrent: number;
  killSwitchEnabled?: boolean;
  maxBuckets?: number;
}

export interface AiQuotaCheckResult {
  allowed: boolean;
  reason?:
    | 'KILL_SWITCH_ACTIVE'
    | 'RATE_LIMIT_MINUTE'
    | 'RATE_LIMIT_DAILY_IP'
    | 'RATE_LIMIT_MONTHLY_USER'
    | 'USER_CONCURRENCY_LIMIT'
    | 'GLOBAL_DAILY_BUDGET'
    | 'CONCURRENCY_LIMIT';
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
    perMonthPerUser: parsePositiveIntEnv(env.AI_MONTHLY_LIMIT_PER_USER, 1200, 1, 100_000),
    maxConcurrentPerUser: parsePositiveIntEnv(env.AI_MAX_CONCURRENT_PER_USER, 2, 1, 20),
    globalDaily: parsePositiveIntEnv(env.AI_GLOBAL_DAILY_LIMIT, 1000, 1, 100_000),
    maxConcurrent: parsePositiveIntEnv(env.AI_MAX_CONCURRENT, 6, 1, 100),
    killSwitchEnabled: env.AI_KILL_SWITCH?.trim().toLowerCase() === 'true',
    maxBuckets: 2000,
  };
}

function utcDayKey(nowMs: number): string {
  return new Date(nowMs).toISOString().slice(0, 10);
}

function utcMonthKey(nowMs: number): string {
  return new Date(nowMs).toISOString().slice(0, 7);
}

function secondsUntilNextUtcDay(nowMs: number): number {
  const d = new Date(nowMs);
  const nextMidnight = Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate() + 1, 0, 0, 0, 0);
  return Math.max(1, Math.ceil((nextMidnight - nowMs) / 1000));
}

function secondsUntilNextUtcMonth(nowMs: number): number {
  const d = new Date(nowMs);
  const nextMonth = Date.UTC(d.getUTCFullYear(), d.getUTCMonth() + 1, 1, 0, 0, 0, 0);
  return Math.max(1, Math.ceil((nextMonth - nowMs) / 1000));
}

/**
 * Abuse-protection and fairness guard for multi-user `/api/ai/*` endpoints.
 * Enforces isolated per-actor keys (`uid:<firebaseUid>` for signed-in users,
 * `ip:<addr>` only in anonymous beta mode):
 * - Emergency global kill switch (`AI_KILL_SWITCH=true`)
 * - Global max concurrent in-flight AI calls
 * - Per-user max concurrent in-flight AI calls
 * - Global UTC daily spend circuit-breaker
 * - Per-actor UTC monthly & daily quotas
 * - Per-actor rolling 1-minute rate limit
 */
export class AiQuotaGuard {
  private readonly minuteBuckets = new Map<string, { count: number; resetAt: number }>();
  private readonly dailyIpBuckets = new Map<string, { day: string; count: number }>();
  private readonly monthlyBuckets = new Map<string, { month: string; count: number }>();
  private readonly userConcurrent = new Map<string, number>();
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
      perMonthPerUser: cfg.perMonthPerUser ?? 1200,
      maxConcurrentPerUser: cfg.maxConcurrentPerUser ?? 2,
      globalDaily: cfg.globalDaily,
      maxConcurrent: cfg.maxConcurrent,
      killSwitchEnabled: Boolean(cfg.killSwitchEnabled),
    };
  }

  getActiveConcurrent(): number {
    return this.activeConcurrent;
  }

  getActiveConcurrentForActor(actorKey: string): number {
    return this.userConcurrent.get(actorKey.trim().slice(0, 128) || 'unknown') ?? 0;
  }

  private pruneMap<T>(map: Map<string, T>, maxBuckets: number, isExpired: (val: T) => boolean): void {
    if (map.size <= maxBuckets) return;
    for (const [key, entry] of map.entries()) {
      if (isExpired(entry)) map.delete(key);
    }
    if (map.size > maxBuckets) {
      const overflow = map.size - maxBuckets;
      let removed = 0;
      for (const key of map.keys()) {
        map.delete(key);
        removed += 1;
        if (removed >= overflow) break;
      }
    }
  }

  /**
   * Attempts to reserve quota + per-user/global concurrency slots atomically.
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
    const month = utcMonthKey(nowMs);
    const noop = () => {};

    if (cfg.killSwitchEnabled) {
      return {
        allowed: false,
        reason: 'KILL_SWITCH_ACTIVE',
        retryAfterSeconds: 300,
        message: 'AI assistant is temporarily paused for maintenance. Offline calculators and manual Jamabandi tools remain available.',
        release: noop,
      };
    }

    if (this.globalDay !== day) {
      this.globalDay = day;
      this.globalCount = 0;
    }

    const maxBuckets = cfg.maxBuckets ?? 2000;
    this.pruneMap(this.minuteBuckets, maxBuckets, (e) => e.resetAt <= nowMs);
    this.pruneMap(this.dailyIpBuckets, maxBuckets, (e) => e.day !== day);
    this.pruneMap(this.monthlyBuckets, maxBuckets, (e) => e.month !== month);

    // 1. Global concurrency cap
    if (this.activeConcurrent >= cfg.maxConcurrent) {
      return {
        allowed: false,
        reason: 'CONCURRENCY_LIMIT',
        retryAfterSeconds: 5,
        message: 'AI assistant is handling too many requests right now. Please retry in a few seconds.',
        release: noop,
      };
    }

    // 2. Per-user concurrency cap (prevents one account from saturating shared slots)
    const perUserCap = cfg.maxConcurrentPerUser ?? 2;
    const currentActorInFlight = this.userConcurrent.get(safeClientKey) ?? 0;
    if (currentActorInFlight >= perUserCap) {
      return {
        allowed: false,
        reason: 'USER_CONCURRENCY_LIMIT',
        retryAfterSeconds: 3,
        message: `You already have ${currentActorInFlight} AI request(s) running. Wait for one to finish before starting another.`,
        release: noop,
      };
    }

    // 3. Global daily circuit-breaker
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

    // 4. Per-actor UTC monthly cap
    const monthlyLimit = cfg.perMonthPerUser ?? 1200;
    let actorMonthly = this.monthlyBuckets.get(safeClientKey);
    if (!actorMonthly || actorMonthly.month !== month) {
      actorMonthly = { month, count: 0 };
      this.monthlyBuckets.set(safeClientKey, actorMonthly);
    }
    if (actorMonthly.count + safeCost > monthlyLimit) {
      const retryAfterSeconds = secondsUntilNextUtcMonth(nowMs);
      return {
        allowed: false,
        reason: 'RATE_LIMIT_MONTHLY_USER',
        retryAfterSeconds,
        message: `Monthly AI quota reached (${monthlyLimit}/month). Offline calculators remain available.`,
        release: noop,
      };
    }

    // 5. Per-actor daily cap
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
        message: `Daily limit reached for your account (${cfg.perDayPerIp}/day). Try again tomorrow or use offline calculators.`,
        release: noop,
      };
    }

    // 6. Per-actor rolling 1-minute cap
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
    actorMonthly.count += safeCost;
    this.globalCount += safeCost;
    this.activeConcurrent += 1;
    this.userConcurrent.set(safeClientKey, currentActorInFlight + 1);

    let released = false;
    return {
      allowed: true,
      release: () => {
        if (released) return;
        released = true;
        this.activeConcurrent = Math.max(0, this.activeConcurrent - 1);
        const remaining = (this.userConcurrent.get(safeClientKey) ?? 1) - 1;
        if (remaining <= 0) {
          this.userConcurrent.delete(safeClientKey);
        } else {
          this.userConcurrent.set(safeClientKey, remaining);
        }
      },
    };
  }
}
