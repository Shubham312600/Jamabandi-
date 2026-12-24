import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { isSafeHttpsUrl, parseRichResponse, stripInlineMarkers } from './richResponse.ts';

describe('richResponse parser and validator', () => {
  it('parses structured schemaVersion 1 JSON blocks and strips invalid source references', () => {
    const payload = JSON.stringify({
      schemaVersion: 1,
      sources: [{ id: 'src-1', displayName: 'Uploaded Nakal', page: 1 }],
      blocks: [
        { type: 'heading', level: 1, text: 'Your Jamabandi Record Explained' },
        {
          type: 'info_card',
          title: 'Overview',
          fields: [
            { label: 'Village', value: 'Badhra', sourceId: 'src-1' },
            { label: 'Khewat', value: '124', sourceId: 'missing-src' },
          ],
        },
        {
          type: 'table',
          columns: ['Field', 'Value'],
          rows: [['Khatauni', '56'], ['Khasra', '']],
          sourceIds: ['src-1', 'bad-src'],
        },
        {
          type: 'chart',
          title: 'Area breakdown',
          chartType: 'bar',
          unit: 'marla',
          data: [
            { label: 'Plot A', value: 12 },
            { label: 'Plot B', value: 8 },
          ],
        },
        { type: 'source', sourceId: 'src-1', page: 1 },
        { type: 'source', sourceId: 'unverified-src', page: 9 },
        { type: 'unknown_widget', text: 'Safe fallback text' },
      ],
    });

    const parsed = parseRichResponse(payload);
    assert.equal(parsed.isRichLayout, true);
    assert.equal(parsed.blocks[0].type, 'heading');
    const card = parsed.blocks[1];
    assert.equal(card.type, 'info_card');
    if (card.type === 'info_card') {
      assert.equal(card.fields[0].sourceId, 'src-1');
      assert.equal(card.fields[1].sourceId, undefined);
    }
    const table = parsed.blocks[2];
    assert.equal(table.type, 'table');
    if (table.type === 'table') {
      assert.equal(table.rows[1][1], 'Not available');
      assert.deepEqual(table.sourceIds, ['src-1']);
    }
    assert.equal(parsed.blocks[3].type, 'chart');
    // Only the verified source badge is kept
    assert.equal(parsed.blocks.filter((b) => b.type === 'source').length, 1);
    const fallback = parsed.blocks.find((b) => b.type === 'fallback');
    assert.ok(fallback && fallback.type === 'fallback' && fallback.text === 'Safe fallback text');
  });

  it('converts Markdown headings, bold/code spans, lists, tables, callouts, and workflows cleanly', () => {
    const md = [
      '## Record Summary',
      'This explains **Khewat 123** and `Khatauni 45` with [official portal](https://jamabandi.nic.in).',
      '',
      '| Field | Value |',
      '| --- | --- |',
      '| Village | Badhra |',
      '| Year | 2024-25 |',
      '',
      'Select District -> Select Tehsil -> Select Village -> Enter CAPTCHA',
      '',
      'Note: Always verify final records on jamabandi.nic.in.',
    ].join('\n');

    const parsed = parseRichResponse(md);
    assert.equal(parsed.blocks[0].type, 'heading');
    const para = parsed.blocks[1];
    assert.equal(para.type, 'paragraph');
    if (para.type === 'paragraph') {
      assert.ok(para.spans.some((s) => s.bold && s.text === 'Khewat 123'));
      assert.ok(para.spans.some((s) => s.code && s.text === 'Khatauni 45'));
      assert.ok(para.spans.some((s) => s.href === 'https://jamabandi.nic.in'));
    }
    assert.ok(parsed.blocks.some((b) => b.type === 'table'));
    assert.ok(parsed.blocks.some((b) => b.type === 'workflow'));
    assert.ok(parsed.blocks.some((b) => b.type === 'callout' && b.variant === 'info'));
  });

  it('blocks unsafe non-HTTPS links and preserves Hindi Devanagari text', () => {
    assert.equal(isSafeHttpsUrl('javascript:alert(1)'), false);
    assert.equal(isSafeHttpsUrl('http://example.com'), false);
    assert.equal(isSafeHttpsUrl('https://jamabandi.nic.in/landrecords'), true);

    const hindi = '### जमाबंदी सारांश\n**खेवट संख्या**: 104\n- मालिक: सत्यापन आवश्यक';
    const parsed = parseRichResponse(hindi);
    assert.equal(parsed.blocks[0].type, 'heading');
    assert.equal(stripInlineMarkers('**खेवट** `104`'), 'खेवट 104');
  });

  it('rejects invalid chart data with fewer than 2 finite numeric points', () => {
    const payload = JSON.stringify({
      schemaVersion: 1,
      blocks: [
        { type: 'chart', title: 'Bad chart', data: [{ label: 'Only one', value: 5 }] },
        { type: 'paragraph', text: 'Valid text remains.' },
      ],
    });
    const parsed = parseRichResponse(payload);
    assert.equal(parsed.blocks.some((b) => b.type === 'chart'), false);
    assert.equal(parsed.blocks[0].type, 'paragraph');
  });
});
