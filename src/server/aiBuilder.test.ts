import test from 'node:test';
import assert from 'node:assert/strict';
import {
  extractRawSvgMarkup,
  normalizeBuiltDocumentPayload,
  normalizeBuiltDocumentType,
  resolveVisualDimensions,
  sanitizeSvgMarkup,
} from './aiBuilder';
import {
  runAiBuildDocument,
  runAiGenerateVisual,
  type InteractionsClientLike,
} from './aiAgent';

test('resolveVisualDimensions supports valid ratios and falls back to 1:1', () => {
  assert.deepEqual(resolveVisualDimensions('16:9'), { aspectRatio: '16:9', width: 1280, height: 720 });
  assert.deepEqual(resolveVisualDimensions('4:3'), { aspectRatio: '4:3', width: 960, height: 720 });
  assert.deepEqual(resolveVisualDimensions('3:4'), { aspectRatio: '3:4', width: 720, height: 960 });
  assert.deepEqual(resolveVisualDimensions('unknown'), { aspectRatio: '1:1', width: 800, height: 800 });
});

test('extractRawSvgMarkup extracts SVG from fenced markdown code block', () => {
  const input = 'Here is your diagram:\n```svg\n<svg viewBox="0 0 100 100"><circle cx="50" cy="50" r="40"/></svg>\n```';
  assert.equal(
    extractRawSvgMarkup(input),
    '<svg viewBox="0 0 100 100"><circle cx="50" cy="50" r="40"/></svg>',
  );
  assert.equal(extractRawSvgMarkup('no svg here'), null);
});

test('sanitizeSvgMarkup strips scripts, event handlers, foreignObject, and external links', () => {
  const dirty = `
    <svg width="200" height="200" onload="alert(1)">
      <script>alert('xss')</script>
      <foreignObject><div>bad</div></foreignObject>
      <a href="javascript:alert(2)"><rect width="100" height="100" onclick="evil()" fill="url(https://evil.com/x)"/></a>
      <text x="10" y="20">Safe Label</text>
    </svg>
  `;
  const clean = sanitizeSvgMarkup(dirty, 800, 800);
  assert.ok(clean);
  assert.ok(clean.includes('xmlns="http://www.w3.org/2000/svg"'));
  assert.ok(clean.includes('viewBox="0 0 800 800"'));
  assert.ok(clean.includes('Safe Label'));
  assert.ok(!/script/i.test(clean));
  assert.ok(!/foreignObject/i.test(clean));
  assert.ok(!/onload|onclick|javascript:/i.test(clean));
  assert.ok(!/evil\.com/i.test(clean));
});

test('normalizeBuiltDocumentType & normalizeBuiltDocumentPayload produce clean structure', () => {
  assert.equal(normalizeBuiltDocumentType('application'), 'application');
  assert.equal(normalizeBuiltDocumentType('invalid'), 'report');

  const doc = normalizeBuiltDocumentPayload(
    {
      title: 'Farm Budget 2026',
      subtitle: 'Seasonal estimate',
      sections: [
        { heading: 'Overview', paragraphs: ['Planned crop expenses.'], bullets: ['Seeds', 'Irrigation'] },
      ],
      tables: [
        { title: 'Costs', headers: ['Item', 'Amount'], rows: [['Seeds', '₹12,000']] },
      ],
      footerNote: 'Draft only.',
    },
    'Fallback',
    'table',
    'gemini-helium',
  );

  assert.ok(doc);
  assert.equal(doc.title, 'Farm Budget 2026');
  assert.equal(doc.docType, 'table');
  assert.equal(doc.sections.length, 1);
  assert.equal(doc.tables.length, 1);
  assert.equal(doc.tables[0].rows[0][1], '₹12,000');

  assert.equal(
    normalizeBuiltDocumentPayload({ title: 'Empty', sections: [], tables: [] }, 'Empty', 'report', 'gemini-helium'),
    null,
  );
});

test('runAiGenerateVisual validates input and sanitizes mocked model SVG', async () => {
  const emptyRes = await runAiGenerateVisual({ prompt: '' });
  assert.equal(emptyRes.ok, false);
  assert.equal(emptyRes.errorCode, 'INVALID_INPUT');

  const mockClient: InteractionsClientLike = {
    interactions: {
      create: async () => ({
        output_text: '<svg viewBox="0 0 960 720"><script>bad()</script><rect width="960" height="720" fill="#E6F4FE"/></svg>',
      }),
    },
  };
  const okRes = await runAiGenerateVisual(
    { prompt: 'Plot layout diagram', aspectRatio: '4:3' },
    mockClient,
  );
  assert.equal(okRes.ok, true);
  assert.ok(okRes.visual);
  assert.equal(okRes.visual.width, 960);
  assert.equal(okRes.visual.height, 720);
  assert.ok(!/script/i.test(okRes.visual.svg));
});

test('runAiBuildDocument parses mocked JSON response cleanly', async () => {
  const mockClient: InteractionsClientLike = {
    interactions: {
      create: async () => ({
        output_text: JSON.stringify({
          title: 'Project Plan',
          subtitle: 'Q1 Roadmap',
          sections: [{ heading: 'Goals', paragraphs: ['Deliver v3.0.7'], bullets: ['Drive', 'AI Builder'] }],
          tables: [{ title: 'Tasks', headers: ['Task', 'Status'], rows: [['Google Drive', 'Ready']] }],
          footerNote: 'Draft for review.',
        }),
      }),
    },
  };
  const res = await runAiBuildDocument({ prompt: 'Create a project plan', docType: 'report' }, mockClient);
  assert.equal(res.ok, true);
  assert.ok(res.document);
  assert.equal(res.document.title, 'Project Plan');
  assert.equal(res.document.tables[0].rows[0][0], 'Google Drive');
});
