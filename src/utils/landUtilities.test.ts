import test from 'node:test';
import assert from 'node:assert/strict';
import {
  calculatePlotShapesTotal,
  convertLandArea,
  estimateStampDutyDetailed,
  formatCalculationExportText,
  HARYANA_STAMP_DUTY_RATE_SCHEDULE,
  parseLocalePositiveDecimal,
} from './calculator.ts';

test('parseLocalePositiveDecimal parses Indian/Western commas and rejects blank, negative, malformed, and overflow values', () => {
  const indian = parseLocalePositiveDecimal('25,00,000.50', { label: 'Value', required: true });
  assert.equal(indian.ok, true);
  assert.equal(indian.value, 2500000.5);

  const western = parseLocalePositiveDecimal('₹1,250,000', { label: 'Value', required: true });
  assert.equal(western.ok, true);
  assert.equal(western.value, 1250000);

  // Blank required value is invalid, NOT silently 0
  const blankReq = parseLocalePositiveDecimal('   ', { label: 'Value', required: true });
  assert.equal(blankReq.ok, false);
  assert.equal(blankReq.isBlank, true);

  assert.equal(parseLocalePositiveDecimal('-100', { label: 'Value' }).ok, false);
  assert.equal(parseLocalePositiveDecimal('12abc', { label: 'Value' }).ok, false);
  assert.equal(parseLocalePositiveDecimal('0', { label: 'Value', allowZero: false }).ok, false);
  assert.equal(parseLocalePositiveDecimal('99999999999999', { label: 'Value' }).ok, false);
});

test('estimateStampDutyDetailed separates unverified rate metadata, flags missing inputs, and supports custom overrides/extra fees', () => {
  assert.equal(HARYANA_STAMP_DUTY_RATE_SCHEDULE.verificationStatus, 'unverified_reference');
  assert.equal(HARYANA_STAMP_DUTY_RATE_SCHEDULE.effectiveDate, null);

  // Blank inputs must fail validation rather than silently outputting ₹0
  const emptyRes = estimateStampDutyDetailed({
    propertyValueInput: '',
    areaInput: '',
    collectorRateInput: '',
    locality: 'urban',
    category: 'male',
  });
  assert.equal(emptyRes.valid, false);
  assert.ok(emptyRes.fieldErrors.propertyValue);

  // Half-entered area/rate pair flags missing collector rate
  const pairErr = estimateStampDutyDetailed({
    propertyValueInput: '',
    areaInput: '100',
    collectorRateInput: '',
    locality: 'urban',
    category: 'male',
  });
  assert.equal(pairErr.valid, false);
  assert.ok(pairErr.fieldErrors.collectorRate);

  // Valid estimate with Indian commas, custom duty rate override, and user-entered extra fees
  const customRes = estimateStampDutyDetailed({
    propertyValueInput: '20,00,000',
    areaInput: '100',
    collectorRateInput: '25,000', // collector = 25,00,000 > declared 20,00,000
    locality: 'urban',
    category: 'female',
    customDutyRateInput: '4.5',
    extraFeesInput: '12,500',
  });
  assert.equal(customRes.valid, true);
  assert.equal(customRes.basisUsed, 'collector');
  assert.equal(customRes.assessedBasisValue, 2_500_000);
  assert.equal(customRes.verificationStatus, 'user_override');
  assert.equal(customRes.dutyRatePercent, 4.5);
  assert.equal(customRes.stampDuty, 112_500);
  assert.equal(customRes.registrationFee, 12_500);
  assert.equal(customRes.extraFees, 12_500);
  assert.equal(customRes.totalEstimatedCost, 137_500);
  assert.match(customRes.disclaimer, /not an official valuation/i);
});

test('convertLandArea converts exact Haryana units and keeps Bigha basis explicit and configurable', () => {
  const oneAcre = convertLandArea('1', 'acre', { bighaBasis: 'pucca_bigha' });
  assert.equal(oneAcre.valid, true);
  assert.ok(Math.abs(oneAcre.values.kanal - 8) < 1e-6);
  assert.ok(Math.abs(oneAcre.values.marla - 160) < 1e-6);
  assert.ok(Math.abs(oneAcre.values.sq_yd - 4840) < 1e-6);
  assert.ok(Math.abs(oneAcre.values.sq_ft - 43560) < 1e-4);
  assert.ok(Math.abs(oneAcre.values.bigha - 1.6) < 1e-6); // 4840 / 3025 = 1.6 pucca bigha

  const kacha = convertLandArea('1', 'acre', { bighaBasis: 'kacha_bigha' });
  assert.ok(Math.abs(kacha.values.bigha - 4.8) < 1e-6); // 1.6 * 3 = 4.8 kacha bigha
  assert.match(kacha.basisAssumptionNote, /Kacha Bigha/i);

  const customBad = convertLandArea('1', 'bigha', { bighaBasis: 'custom_bigha', customBighaSqYdInput: '' });
  assert.equal(customBad.valid, false);

  const customOk = convertLandArea('2', 'bigha', { bighaBasis: 'custom_bigha', customBighaSqYdInput: '2000' });
  assert.equal(customOk.valid, true);
  assert.ok(Math.abs(customOk.values.sq_yd - 4000) < 1e-6);
});

test('calculatePlotShapesTotal supports add/subtract shapes, flags negative totals, and exports summary clearly', () => {
  const valid = calculatePlotShapesTotal([
    {
      id: 's1',
      label: 'Main Plot',
      operation: 'add',
      mode: 'dimensions',
      lengthInput: '60',
      widthInput: '45',
      linearUnit: 'ft',
      areaInput: '',
      areaUnit: 'sq_yd',
    },
    {
      id: 's2',
      label: 'Passage Deduction',
      operation: 'subtract',
      mode: 'dimensions',
      lengthInput: '30',
      widthInput: '10',
      linearUnit: 'ft',
      areaInput: '',
      areaUnit: 'sq_yd',
    },
  ]);
  assert.equal(valid.valid, true);
  assert.ok(Math.abs(valid.convertedTotals.sq_ft - 2400) < 1e-3);
  assert.match(valid.disclaimer, /non-survey/i);

  const neg = calculatePlotShapesTotal([
    {
      id: 's1',
      label: 'Main',
      operation: 'add',
      mode: 'direct_area',
      lengthInput: '',
      widthInput: '',
      linearUnit: 'ft',
      areaInput: '100',
      areaUnit: 'sq_yd',
    },
    {
      id: 's2',
      label: 'Too Big Deduction',
      operation: 'subtract',
      mode: 'direct_area',
      lengthInput: '',
      widthInput: '',
      linearUnit: 'ft',
      areaInput: '200',
      areaUnit: 'sq_yd',
    },
  ]);
  assert.equal(neg.valid, false);
  assert.equal(neg.isNegativeNetArea, true);

  const exported = formatCalculationExportText({
    id: 'calc_1',
    kind: 'stamp_duty',
    title: 'Sample Export',
    summary: 'Total ₹1,00,000',
    inputsSnapshot: { Locality: 'urban' },
    createdAtIso: '2026-12-23T06:00:00.000Z',
  });
  assert.match(exported, /Disclaimer: Estimate only/i);
  assert.match(exported, /Locality: urban/);
});
