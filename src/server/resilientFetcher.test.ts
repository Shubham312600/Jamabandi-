import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  buildFailoverUrls,
  calculateBackoffMs,
  CircuitBreaker,
  CoalescedRequestTracker,
  isRetryableHttpStatus,
  isRetryableNetworkError,
  normalizeSnapshotKey,
  parseRetryAfterMs,
  runWithResilience,
  sanitizePageForSnapshotCache,
  SnapshotCache,
} from './resilientFetcher.ts';
import {
  advanceRetryQueueAfterFailure,
  calculateRetryQueueDelaySeconds,
  createRetryQueueItem,
  formatSnapshotAge,
  loadRetryQueueItem,
  saveRetryQueueItem,
  stripPageForBrowserCache,
} from '../utils/resilience.ts';
import { validatePortalUrl } from './portalEngine.ts';
import type { NativePortalPage } from '../shared/types.ts';

const SAMPLE_PAGE: NativePortalPage = {
  currentUrl: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
  formActionUrl: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
  pageTitle: 'Jamabandi Nakal',
  hiddenFields: { __VIEWSTATE: 'secret-stale-token' },
  selectFields: [
    {
      name: 'ddlDistrict',
      id: 'ddlDistrict',
      label: 'District',
      options: [{ value: '01', label: 'Ambala', selected: true }],
      selectedValue: '01',
      triggersPostBack: true,
    },
  ],
  radioGroups: [],
  textFields: [],
  submitButtons: [{ name: 'btnSubmit', value: 'View', label: 'View' }],
  captchaImageDataUrl: 'data:image/png;base64,AAAA',
  captchaImageUrl: 'https://jamabandi.nic.in/captcha.ashx',
  captchaTextPrompt: 'ABCD',
  captchaRefreshTarget: 'lnkRefresh',
  captchaRefreshArgument: '',
  captchaState: 'challenge_available',
  captchaChallengeRevision: 1,
  fetchDurationMs: 120,
  cachedDropdownCount: 0,
  tables: [{ title: 'Result', headers: ['Col'], rows: [['Val']] }],
  actionLinks: [],
  serverNotice: 'Notice',
};

describe('Resilient Fetching Engine (Traffic & Downtime Protection)', () => {
  it('transitions circuit breaker across closed -> open -> half_open -> closed', () => {
    const cb = new CircuitBreaker({ failureThreshold: 2, cooldownMs: 5000 });
    assert.equal(cb.canAttempt(1000), true);

    cb.recordFailure('HTTP 503', 1000);
    assert.equal(cb.snapshot(1000).state, 'closed');

    cb.recordFailure('HTTP 503', 2000);
    assert.equal(cb.snapshot(2000).state, 'open');
    assert.equal(cb.canAttempt(3000), false);
    assert.equal(cb.snapshot(3000).cooldownRemainingSeconds, 4);

    assert.equal(cb.canAttempt(7500), true);
    assert.equal(cb.snapshot(7500).state, 'half_open');

    cb.recordSuccess(7600);
    assert.equal(cb.snapshot(7600).state, 'closed');
    assert.equal(cb.snapshot(7600).consecutiveFailures, 0);
  });

  it('builds strictly validated official failover host URLs', () => {
    const urls = buildFailoverUrls(
      'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
      validatePortalUrl,
    );
    assert.deepEqual(urls, [
      'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
      'https://www.jamabandi.nic.in/land%20records/NakalRecord.aspx',
    ]);
    assert.equal(
      normalizeSnapshotKey('https://www.jamabandi.nic.in/land%20records/NakalRecord.aspx/'),
      'https://jamabandi.nic.in/land%20records/nakalrecord.aspx',
    );
  });

  it('retries with failover host, jittered backoff, and respects Retry-After parsing', async () => {
    assert.equal(isRetryableHttpStatus(429), true);
    assert.equal(isRetryableHttpStatus(503), true);
    assert.equal(isRetryableHttpStatus(404), false);
    assert.equal(isRetryableNetworkError(new Error('Host not in Haryana Jamabandi allowlist')), false);
    assert.equal(isRetryableNetworkError(new Error('Connection timed out')), true);
    assert.equal(parseRetryAfterMs('2'), 2000);
    assert.equal(parseRetryAfterMs('99', 4000), 4000);
    assert.equal(calculateBackoffMs(0, { baseMs: 400, maxMs: 2000, randomFn: () => 0 }), 200);
    assert.equal(calculateBackoffMs(1, { baseMs: 400, maxMs: 2000, randomFn: () => 1 }), 800);

    const cb = new CircuitBreaker({ failureThreshold: 3, cooldownMs: 5000 });
    const visited: string[] = [];
    const sleeps: number[] = [];

    const result = await runWithResilience({
      urls: [
        'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
        'https://www.jamabandi.nic.in/land%20records/NakalRecord.aspx',
      ],
      circuitBreaker: cb,
      maxAttempts: 3,
      sleepFn: async (ms) => {
        sleeps.push(ms);
      },
      randomFn: () => 0.5,
      executeAttempt: async (url, _timeout, attempt) => {
        visited.push(url);
        if (attempt === 1) throw new Error('HTTP 429 (Retry-After 2s)');
        return { value: 'ok' };
      },
    });

    assert.equal(result.value, 'ok');
    assert.equal(result.attempts, 2);
    assert.equal(result.failoverHostUsed, 'www.jamabandi.nic.in');
    assert.deepEqual(sleeps, [2000]);
    assert.equal(visited.length, 2);
  });

  it('coalesces concurrent identical requests into one outbound call', async () => {
    const tracker = new CoalescedRequestTracker<string>();
    let calls = 0;
    const runOne = () =>
      tracker.run('same-key', async () => {
        calls += 1;
        await new Promise((r) => setTimeout(r, 15));
        return 'shared';
      });
    const [a, b, c] = await Promise.all([runOne(), runOne(), runOne()]);
    assert.equal(a, 'shared');
    assert.equal(b, 'shared');
    assert.equal(c, 'shared');
    assert.equal(calls, 1);
    assert.equal(tracker.activeCount, 0);
  });

  it('evicts oldest snapshots and strips volatile tokens/captcha from cached form shells', () => {
    const cache = new SnapshotCache<string>({ maxEntries: 2, maxAgeMs: 60_000 });
    cache.set('k1', 'v1', 100);
    cache.set('k2', 'v2', 200);
    cache.set('k3', 'v3', 300);
    assert.equal(cache.get('k1', 350), null);
    assert.equal(cache.get('k2', 350)?.value, 'v2');
    assert.equal(cache.get('k3', 350)?.value, 'v3');

    const sanitized = sanitizePageForSnapshotCache(SAMPLE_PAGE);
    assert.deepEqual(sanitized.hiddenFields, {});
    assert.equal(sanitized.captchaImageDataUrl, null);
    assert.equal(sanitized.tables.length, 0);
    assert.equal(sanitized.cachedDropdownCount, 1);
    assert.equal(sanitized.captchaState, 'not_requested');
    assert.equal(sanitized.captchaChallengeRevision, 0);

    const browserStripped = stripPageForBrowserCache(SAMPLE_PAGE);
    assert.equal(browserStripped.captchaImageDataUrl, null);
    assert.deepEqual(browserStripped.hiddenFields, {});
  });

  it('schedules escalating Auto-Retry Queue intervals and formats snapshot ages cleanly', () => {
    assert.equal(calculateRetryQueueDelaySeconds(1), 10);
    assert.equal(calculateRetryQueueDelaySeconds(2), 18);
    assert.equal(calculateRetryQueueDelaySeconds(3), 30);
    assert.equal(calculateRetryQueueDelaySeconds(10), 60);

    assert.equal(formatSnapshotAge(45), '45s');
    assert.equal(formatSnapshotAge(180), '3m');
    assert.equal(formatSnapshotAge(7200), '2h');

    const initial = createRetryQueueItem({
      sectionId: 'nakal',
      url: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
      label: 'Jamabandi Nakal',
      maxAttempts: 2,
      now: 1000,
    });
    assert.equal(initial.status, 'waiting');
    assert.equal(initial.nextRetryAtMillis, 11_000);

    const after1 = advanceRetryQueueAfterFailure(initial, 'HTTP 503', 11_000);
    assert.equal(after1.status, 'waiting');
    assert.equal(after1.attempts, 1);
    assert.equal(after1.nextRetryAtMillis, 29_000);

    const after2 = advanceRetryQueueAfterFailure(after1, 'HTTP 503', 29_000);
    assert.equal(after2.status, 'failed');
    assert.equal(after2.attempts, 2);
  });

  it('persists and restores retry queue items and resets stale probing status on reload', () => {
    const store = new Map<string, string>();
    (globalThis as unknown as { window?: unknown }).window = {
      localStorage: {
        getItem: (k: string) => store.get(k) ?? null,
        setItem: (k: string, v: string) => store.set(k, v),
        removeItem: (k: string) => store.delete(k),
      },
    };
    try {
      const item = createRetryQueueItem({
        sectionId: 'nakal',
        url: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
        label: 'Jamabandi Nakal',
        now: 1000,
      });
      saveRetryQueueItem({ ...item, status: 'probing' });
      const restored = loadRetryQueueItem();
      assert.ok(restored);
      assert.equal(restored.sectionId, 'nakal');
      assert.equal(restored.status, 'waiting');

      saveRetryQueueItem(null);
      assert.equal(loadRetryQueueItem(), null);
    } finally {
      delete (globalThis as unknown as { window?: unknown }).window;
    }
  });
});
