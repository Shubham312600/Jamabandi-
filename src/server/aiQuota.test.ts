import assert from 'node:assert/strict';
import test from 'node:test';
import { AiQuotaGuard, getAiQuotaConfigFromEnv, resolveAiAccessMode } from './aiQuota.ts';

test('resolveAiAccessMode defaults to public_anonymous and honors AI_REQUIRE_AUTH=true', () => {
  assert.equal(resolveAiAccessMode({}), 'public_anonymous');
  assert.equal(resolveAiAccessMode({ AI_REQUIRE_AUTH: 'false' }), 'public_anonymous');
  assert.equal(resolveAiAccessMode({ AI_REQUIRE_AUTH: 'true' }), 'bearer_protected');
  assert.equal(resolveAiAccessMode({ AI_REQUIRE_AUTH: ' TRUE ' }), 'bearer_protected');
});

test('getAiQuotaConfigFromEnv applies safe bounds and defaults', () => {
  const defaults = getAiQuotaConfigFromEnv({});
  assert.equal(defaults.perMinutePerIp, 12);
  assert.equal(defaults.perDayPerIp, 60);
  assert.equal(defaults.globalDaily, 1000);
  assert.equal(defaults.maxConcurrent, 6);

  const custom = getAiQuotaConfigFromEnv({
    AI_RATE_LIMIT_PER_MIN: '5',
    AI_DAILY_LIMIT_PER_IP: '25',
    AI_GLOBAL_DAILY_LIMIT: '200',
    AI_MAX_CONCURRENT: '999', // capped to 100
  });
  assert.equal(custom.perMinutePerIp, 5);
  assert.equal(custom.perDayPerIp, 25);
  assert.equal(custom.globalDaily, 200);
  assert.equal(custom.maxConcurrent, 100);
});

test('AiQuotaGuard enforces per-IP minute limit, weighted cost, and resets after 60s', () => {
  const guard = new AiQuotaGuard(() => ({
    perMinutePerIp: 3,
    perDayPerIp: 10,
    globalDaily: 50,
    maxConcurrent: 5,
  }));
  const t0 = Date.UTC(2026, 11, 23, 10, 0, 0);

  const r1 = guard.acquire('1.2.3.4', 1, t0);
  assert.equal(r1.allowed, true);
  r1.release();

  // Weighted request (cost 2) uses remaining 2 units of 3/min budget
  const r2 = guard.acquire('1.2.3.4', 2, t0 + 1000);
  assert.equal(r2.allowed, true);
  r2.release();

  const blocked = guard.acquire('1.2.3.4', 1, t0 + 2000);
  assert.equal(blocked.allowed, false);
  assert.equal(blocked.reason, 'RATE_LIMIT_MINUTE');
  assert.ok((blocked.retryAfterSeconds ?? 0) > 0);

  // Different IP is unaffected
  const otherIp = guard.acquire('5.6.7.8', 1, t0 + 2000);
  assert.equal(otherIp.allowed, true);
  otherIp.release();

  // After 60s window expires, 1.2.3.4 is allowed again
  const afterWindow = guard.acquire('1.2.3.4', 1, t0 + 61_000);
  assert.equal(afterWindow.allowed, true);
  afterWindow.release();
});

test('AiQuotaGuard enforces per-IP daily limit, global daily budget, and UTC day rollover', () => {
  const guard = new AiQuotaGuard(() => ({
    perMinutePerIp: 100,
    perDayPerIp: 2,
    globalDaily: 3,
    maxConcurrent: 10,
  }));
  const day1 = Date.UTC(2026, 11, 23, 23, 50, 0);
  const day2 = Date.UTC(2026, 11, 24, 0, 1, 0);

  guard.acquire('ip-a', 1, day1).release();
  guard.acquire('ip-a', 1, day1 + 1000).release();
  const ipBlocked = guard.acquire('ip-a', 1, day1 + 2000);
  assert.equal(ipBlocked.allowed, false);
  assert.equal(ipBlocked.reason, 'RATE_LIMIT_DAILY_IP');

  guard.acquire('ip-b', 1, day1 + 3000).release();
  const globalBlocked = guard.acquire('ip-c', 1, day1 + 4000);
  assert.equal(globalBlocked.allowed, false);
  assert.equal(globalBlocked.reason, 'GLOBAL_DAILY_BUDGET');

  // Next UTC day resets both per-IP and global quotas
  const nextDayOk = guard.acquire('ip-a', 1, day2);
  assert.equal(nextDayOk.allowed, true);
  nextDayOk.release();
});

test('AiQuotaGuard enforces concurrency cap and double-release safety', () => {
  const guard = new AiQuotaGuard(() => ({
    perMinutePerIp: 50,
    perDayPerIp: 50,
    globalDaily: 50,
    maxConcurrent: 2,
  }));
  const t = Date.UTC(2026, 11, 23, 12, 0, 0);
  const s1 = guard.acquire('ip-1', 1, t);
  const s2 = guard.acquire('ip-2', 1, t);
  assert.equal(guard.getActiveConcurrent(), 2);

  const s3 = guard.acquire('ip-3', 1, t);
  assert.equal(s3.allowed, false);
  assert.equal(s3.reason, 'CONCURRENCY_LIMIT');

  s1.release();
  s1.release(); // idempotent
  assert.equal(guard.getActiveConcurrent(), 1);

  const s4 = guard.acquire('ip-3', 1, t);
  assert.equal(s4.allowed, true);
  s2.release();
  s4.release();
  assert.equal(guard.getActiveConcurrent(), 0);
});
