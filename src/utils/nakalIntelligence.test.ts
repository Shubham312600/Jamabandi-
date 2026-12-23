import assert from 'node:assert/strict';
import test from 'node:test';
import {
  AI_MAX_ATTACHMENT_BYTES,
  calculateNakalAreaTotals,
  calculateRecordedShare,
  compareJamabandiRecords,
  describeToolRiskTier,
  parseShareFraction,
  sanitizeAppContextForAi,
  validateAiAttachments,
} from './nakalIntelligence.ts';
import type { SavedRecord } from '../shared/types.ts';

test('validateAiAttachments enforces count, MIME, base64, and 5MB size caps', () => {
  const validPdf = {
    id: 'a1',
    name: 'nakal.pdf',
    mimeType: 'application/pdf',
    sizeBytes: 12,
    base64Data: Buffer.from('%PDF-1.4').toString('base64'),
  };
  assert.equal(validateAiAttachments([validPdf]).ok, true);
  assert.equal(validateAiAttachments([]).ok, true);

  // Reject unsupported MIME
  const badMime = { ...validPdf, mimeType: 'application/x-msdownload' };
  assert.equal(validateAiAttachments([badMime]).ok, false);

  // Reject > 4 attachments
  assert.equal(validateAiAttachments([validPdf, validPdf, validPdf, validPdf, validPdf]).ok, false);

  // Reject invalid base64
  assert.equal(validateAiAttachments([{ ...validPdf, base64Data: '!!!not-base64!!!' }]).ok, false);

  // Reject > 5MB
  const bigBase64 = 'A'.repeat(Math.ceil(((AI_MAX_ATTACHMENT_BYTES + 1024) * 4) / 3));
  assert.equal(validateAiAttachments([{ ...validPdf, base64Data: bigBase64 }]).ok, false);
});

test('sanitizeAppContextForAi strips unexpected secrets, cookies, and CAPTCHA text', () => {
  const dirty = {
    currentScreen: 'lookup',
    language: 'hi',
    theme: 'dark',
    activeModuleId: 'nakal',
    cookies: 'ASP.NET_SessionId=SECRET',
    viewState: 'HUGE_VIEWSTATE',
    captchaAnswer: 'D0pqn6',
    sessionToken: 'tok_secret',
    formFields: [
      {
        name: 'ctl00$ContentPlaceHolder1$ddldname',
        label: 'District',
        selectedValue: '01',
        optionCount: 2,
        sampleOptions: [{ value: '01', label: 'Ambala' }],
        triggersPostBack: true,
        secretAttr: 'drop_me',
      },
    ],
  };
  const clean = sanitizeAppContextForAi(dirty);
  assert.ok(clean);
  const raw = JSON.stringify(clean);
  assert.equal(raw.includes('SECRET'), false);
  assert.equal(raw.includes('HUGE_VIEWSTATE'), false);
  assert.equal(raw.includes('D0pqn6'), false);
  assert.equal(raw.includes('tok_secret'), false);
  assert.equal(raw.includes('drop_me'), false);
  assert.equal(clean?.language, 'hi');
  assert.equal(clean?.formFields.length, 1);
});

test('parseShareFraction handles valid fractions and rejects bad inputs', () => {
  const ok = parseShareFraction('3 / 1581');
  assert.equal(ok.ok, true);
  assert.equal(ok.numerator, 3);
  assert.equal(ok.denominator, 1581);

  assert.equal(parseShareFraction('3/0').ok, false);
  assert.equal(parseShareFraction('half').ok, false);
  assert.equal(parseShareFraction('').ok, false);
});

test('calculateRecordedShare computes deterministic Haryana share areas and warns on >100%', () => {
  const halfOf10Kanal = calculateRecordedShare({
    totalAreaInput: '10',
    areaUnit: 'kanal',
    shareInput: '1/2',
  });
  assert.equal(halfOf10Kanal.valid, true);
  assert.equal(halfOf10Kanal.shareAreaValue, 5);
  assert.equal(halfOf10Kanal.shareKanal, 5);
  assert.equal(halfOf10Kanal.shareMarla, 100);
  assert.equal(halfOf10Kanal.sharePercent, 50);

  const over = calculateRecordedShare({
    totalAreaInput: '4',
    areaUnit: 'kanal',
    shareInput: '5/4',
  });
  assert.equal(over.valid, true);
  assert.ok(over.warnings.some((w) => w.includes('numerator is greater')));
});

test('calculateNakalAreaTotals sums mixed units and flags skipped rows', () => {
  const res = calculateNakalAreaTotals(
    [
      { value: '1', unit: 'kanal' },
      { value: '10', unit: 'marla' },
      { value: 'abc', unit: 'marla' },
      { value: '2', unit: 'unknown_unit' },
    ],
    'marla',
  );
  assert.equal(res.valid, true);
  assert.equal(res.includedRowCount, 2);
  assert.equal(res.skippedRows.length, 2);
  assert.equal(res.totalAreaInTargetUnit, 30); // 1 kanal (20 marla) + 10 marla
});

test('compareJamabandiRecords highlights changed fields and warns on different Khewat numbers', () => {
  const base: SavedRecord = {
    id: 'r1',
    title: 'Record 2019',
    recordType: 'NAKAL',
    district: 'Palwal',
    tehsil: 'Palwal',
    village: 'Sample',
    khewatNumber: '101',
    khasraNumber: '12//4',
    ownerName: 'Owner A',
    sourceUrl: 'https://jamabandi.nic.in/',
    savedAtMillis: 1,
    fileSizeBytes: 0,
    tables: [{ title: 'Nakal', headers: ['Khasra', 'Area'], rows: [['12//4', '8 Kanal']] }],
  };
  const updated: SavedRecord = {
    ...base,
    id: 'r2',
    title: 'Record 2024',
    khewatNumber: '205',
    ownerName: 'Owner A, Owner B',
    tables: [{ title: 'Nakal', headers: ['Khasra', 'Area'], rows: [['12//4', '6 Kanal']] }],
  };
  const diff = compareJamabandiRecords(base, updated);
  assert.equal(diff.comparable, true);
  assert.ok(diff.diffs.some((d) => d.key === 'Khewat' && d.status === 'changed'));
  assert.ok(diff.diffs.some((d) => d.key === 'Owner' && d.status === 'changed'));
  assert.ok(diff.warnings.some((w) => w.includes('Different Khewat')));
});

test('describeToolRiskTier returns clear labels for Tier 0 through 3', () => {
  assert.equal(describeToolRiskTier(0), 'Read-only');
  assert.equal(describeToolRiskTier(1), 'Reversible');
  assert.equal(describeToolRiskTier(2), 'Confirm action');
  assert.match(describeToolRiskTier(3), /Explicit confirm/);
});
