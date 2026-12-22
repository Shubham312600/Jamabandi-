import assert from 'node:assert/strict';
import { test } from 'node:test';
import {
  computeDampedPullOffset,
  computePullProgress,
  PULL_MAX_VISUAL_PX,
  PULL_TRIGGER_PX,
  shouldBeginPull,
  shouldTriggerPullReload,
} from './pullToRefresh.ts';
import { rewriteHtmlForEmbed } from '../server/portalEngine.ts';

test('pull-to-refresh requires deliberate single-finger downward swipe from top of page', () => {
  assert.equal(shouldBeginPull({ canScrollUp: false, touchCount: 1, dx: 4, dy: 30 }), true);
  assert.equal(shouldBeginPull({ canScrollUp: true, touchCount: 1, dx: 0, dy: 80 }), false);
  assert.equal(shouldBeginPull({ canScrollUp: false, touchCount: 2, dx: 0, dy: 80 }), false);
  assert.equal(shouldBeginPull({ canScrollUp: false, touchCount: 1, dx: 25, dy: 30 }), false);
  assert.equal(shouldBeginPull({ canScrollUp: false, touchCount: 1, dx: 0, dy: 12 }), false);
});

test('pull-to-refresh resists light swipes and triggers reload past hard threshold', () => {
  const light = computeDampedPullOffset(90);
  assert.equal(shouldTriggerPullReload(light), false);
  assert.ok(computePullProgress(light) > 0 && computePullProgress(light) < 0.5);

  const hard = computeDampedPullOffset(PULL_TRIGGER_PX / 0.48 + 40);
  assert.equal(shouldTriggerPullReload(hard), true);
  assert.equal(computePullProgress(hard), 1);
  assert.ok(hard <= PULL_MAX_VISUAL_PX);
});

test('rewriteHtmlForEmbed includes same-origin pull-to-refresh bridge for proxied iframes', () => {
  const html = rewriteHtmlForEmbed(
    '<html><head><title>Test</title></head><body>Portal</body></html>',
    'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    'sess-ptr',
  );
  assert.match(html, /jamabandi:pull-refresh/);
  assert.match(html, /postMessage\(/);
  assert.match(html, /scrollTop>0/);
});
