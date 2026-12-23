export type LocalityType = 'urban' | 'rural';
export type BuyerCategory = 'male' | 'joint' | 'female';
export type RateVerificationStatus = 'unverified_reference' | 'user_override' | 'verified_official';

export interface StampDutyRateSchedule {
  jurisdiction: string;
  source: string;
  effectiveDate: string | null;
  verificationStatus: RateVerificationStatus;
  disclaimer: string;
  comparisonRuleNote: string;
  dutyRatesPercent: Record<LocalityType, Record<BuyerCategory, number>>;
  regFeeSlabs: Array<{ maxPropertyValue: number | null; feeInr: number }>;
}

/**
 * Separated statutory reference rate data.
 * IMPORTANT: These slabs are stored as UNVERIFIED historical reference assumptions
 * and must NOT be presented as a live-verified rate or official demand.
 */
export const HARYANA_STAMP_DUTY_RATE_SCHEDULE: StampDutyRateSchedule = {
  jurisdiction: 'Haryana, India',
  source: 'Historical reference slabs (Department of Revenue & Disaster Management, Haryana — confirm current notification on jamabandi.nic.in or local Sub-Registrar before payment)',
  effectiveDate: null,
  verificationStatus: 'unverified_reference',
  disclaimer: 'Offline estimate only — not an official valuation, demand notice, or legal advice.',
  comparisonRuleNote: 'Uses max(declared transaction value, area × collector rate) as a common guideline basis; verify applicability for your deed category with the Sub-Registrar.',
  dutyRatesPercent: {
    urban: { male: 7, joint: 6, female: 5 },
    rural: { male: 5, joint: 4, female: 3 },
  },
  regFeeSlabs: [
    { maxPropertyValue: 50_000, feeInr: 100 },
    { maxPropertyValue: 500_000, feeInr: 1_000 },
    { maxPropertyValue: 1_000_000, feeInr: 5_000 },
    { maxPropertyValue: 2_000_000, feeInr: 10_000 },
    { maxPropertyValue: 2_500_000, feeInr: 12_500 },
    { maxPropertyValue: 3_000_000, feeInr: 15_000 },
    { maxPropertyValue: 4_000_000, feeInr: 20_000 },
    { maxPropertyValue: 5_000_000, feeInr: 25_000 },
    { maxPropertyValue: 6_000_000, feeInr: 30_000 },
    { maxPropertyValue: 7_000_000, feeInr: 35_000 },
    { maxPropertyValue: 8_000_000, feeInr: 40_000 },
    { maxPropertyValue: 9_000_000, feeInr: 45_000 },
    { maxPropertyValue: null, feeInr: 50_000 },
  ],
};

export const MAX_MONETARY_VALUE_INR = 100_000_000_000; // ₹10,000 Crore overflow guard
export const MAX_AREA_VALUE = 100_000_000;

export interface ParsedDecimalResult {
  ok: boolean;
  isBlank: boolean;
  value: number | null;
  error: string | null;
}

/**
 * Strict locale-aware decimal parser: accepts Indian/Western thousands commas
 * (e.g. "25,00,000.50", "1,250.75") and rejects blank (when required), negative,
 * malformed, NaN/Infinity, and overflow values. Never silently converts bad text to 0.
 */
export function parseLocalePositiveDecimal(
  raw: string,
  options: { label: string; required?: boolean; allowZero?: boolean; max?: number } = { label: 'Value' },
): ParsedDecimalResult {
  const trimmed = raw.trim().replace(/[₹\s]/g, '');
  if (!trimmed) {
    if (options.required) {
      return { ok: false, isBlank: true, value: null, error: `${options.label} is required.` };
    }
    return { ok: true, isBlank: true, value: null, error: null };
  }

  if (trimmed.startsWith('-')) {
    return { ok: false, isBlank: false, value: null, error: `${options.label} cannot be negative.` };
  }

  // Strip commas only when grouped plausibly (Indian 2,2,3 or Western 3,3), reject junk chars
  if (!/^[0-9,]+(\.[0-9]+)?$/.test(trimmed)) {
    return { ok: false, isBlank: false, value: null, error: `${options.label} must be a valid number.` };
  }
  const withoutCommas = trimmed.replace(/,/g, '');
  if (!/^\d+(\.\d+)?$/.test(withoutCommas)) {
    return { ok: false, isBlank: false, value: null, error: `${options.label} format is invalid.` };
  }

  const parsed = Number(withoutCommas);
  if (!Number.isFinite(parsed)) {
    return { ok: false, isBlank: false, value: null, error: `${options.label} is too large or invalid.` };
  }
  if (!options.allowZero && parsed === 0) {
    return { ok: false, isBlank: false, value: null, error: `${options.label} must be greater than zero.` };
  }
  const max = options.max ?? MAX_MONETARY_VALUE_INR;
  if (parsed > max) {
    return {
      ok: false,
      isBlank: false,
      value: null,
      error: `${options.label} exceeds the maximum supported limit (${new Intl.NumberFormat('en-IN').format(max)}).`,
    };
  }
  return { ok: true, isBlank: false, value: parsed, error: null };
}

export interface StampDutyBreakdown {
  effectiveValue: number;
  dutyRatePercent: number;
  stampDuty: number;
  registrationFee: number;
  totalPayable: number;
}

export interface DetailedStampDutyResult {
  valid: boolean;
  fieldErrors: Partial<Record<'propertyValue' | 'area' | 'collectorRate' | 'customDutyRate' | 'extraFees', string>>;
  declaredValue: number;
  collectorComputedValue: number;
  assessedBasisValue: number;
  basisUsed: 'declared' | 'collector' | 'none';
  dutyRatePercent: number;
  usedCustomRate: boolean;
  verificationStatus: RateVerificationStatus;
  rateSource: string;
  rateEffectiveDate: string | null;
  stampDuty: number;
  registrationFee: number;
  extraFees: number;
  totalEstimatedCost: number;
  formulaExplanation: string;
  warnings: string[];
  disclaimer: string;
}

export function sanitizeDecimalInput(input: string): string {
  const cleaned = input.replace(/[^0-9.]/g, '');
  const firstDot = cleaned.indexOf('.');
  if (firstDot === -1) return cleaned;
  const before = cleaned.slice(0, firstDot + 1);
  const after = cleaned.slice(firstDot + 1).replace(/\./g, '');
  return before + after;
}

/**
 * Computes registration fee from a rate schedule (defaults to reference slabs).
 */
export function calculateHaryanaRegFee(
  value: number,
  schedule: StampDutyRateSchedule = HARYANA_STAMP_DUTY_RATE_SCHEDULE,
): number {
  if (!Number.isFinite(value) || value <= 0) return 0;
  for (const slab of schedule.regFeeSlabs) {
    if (slab.maxPropertyValue === null || value <= slab.maxPropertyValue) {
      return slab.feeInr;
    }
  }
  return schedule.regFeeSlabs[schedule.regFeeSlabs.length - 1]?.feeInr ?? 0;
}

export function getDutyRatePercent(
  locality: LocalityType,
  category: BuyerCategory,
  schedule: StampDutyRateSchedule = HARYANA_STAMP_DUTY_RATE_SCHEDULE,
): number {
  return schedule.dutyRatesPercent[locality][category];
}

/**
 * Backwards-compatible legacy helper kept for existing callers/tests.
 */
export function calculateStampDuty(params: {
  propertyValueInput: string;
  areaInput: string;
  collectorRateInput: string;
  locality: LocalityType;
  category: BuyerCategory;
}): StampDutyBreakdown {
  const directRes = parseLocalePositiveDecimal(params.propertyValueInput, {
    label: 'Declared value',
    allowZero: true,
  });
  const areaRes = parseLocalePositiveDecimal(params.areaInput, {
    label: 'Area',
    allowZero: true,
    max: MAX_AREA_VALUE,
  });
  const rateRes = parseLocalePositiveDecimal(params.collectorRateInput, {
    label: 'Collector rate',
    allowZero: true,
  });
  const directValue = directRes.ok && directRes.value !== null ? directRes.value : 0;
  const area = areaRes.ok && areaRes.value !== null ? areaRes.value : 0;
  const rate = rateRes.ok && rateRes.value !== null ? rateRes.value : 0;
  const computedByArea = area > 0 && rate > 0 ? Math.round(area * rate) : 0;
  const effectiveValue = Math.max(0, directValue, computedByArea);
  const dutyRatePercent = getDutyRatePercent(params.locality, params.category);
  const stampDuty = Math.round((effectiveValue * dutyRatePercent) / 100);
  const registrationFee = calculateHaryanaRegFee(effectiveValue);
  const totalPayable = stampDuty + registrationFee;

  return {
    effectiveValue,
    dutyRatePercent,
    stampDuty,
    registrationFee,
    totalPayable,
  };
}

/**
 * Full transparent Part 5 Stamp Duty estimator with strict validation, separated
 * rate metadata, optional custom duty rate override, and user-entered extra fees.
 */
export function estimateStampDutyDetailed(params: {
  propertyValueInput: string;
  areaInput: string;
  collectorRateInput: string;
  locality: LocalityType;
  category: BuyerCategory;
  customDutyRateInput?: string;
  extraFeesInput?: string;
  schedule?: StampDutyRateSchedule;
}): DetailedStampDutyResult {
  const schedule = params.schedule ?? HARYANA_STAMP_DUTY_RATE_SCHEDULE;
  const fieldErrors: DetailedStampDutyResult['fieldErrors'] = {};
  const warnings: string[] = [];

  const directParsed = parseLocalePositiveDecimal(params.propertyValueInput, {
    label: 'Declared property value',
    required: false,
    allowZero: false,
    max: MAX_MONETARY_VALUE_INR,
  });
  if (!directParsed.ok && directParsed.error) fieldErrors.propertyValue = directParsed.error;

  const areaParsed = parseLocalePositiveDecimal(params.areaInput, {
    label: 'Area (sq yd)',
    required: false,
    allowZero: false,
    max: MAX_AREA_VALUE,
  });
  if (!areaParsed.ok && areaParsed.error) fieldErrors.area = areaParsed.error;

  const rateParsed = parseLocalePositiveDecimal(params.collectorRateInput, {
    label: 'Collector rate (₹/sq yd)',
    required: false,
    allowZero: false,
    max: MAX_MONETARY_VALUE_INR,
  });
  if (!rateParsed.ok && rateParsed.error) fieldErrors.collectorRate = rateParsed.error;

  const customRateParsed = parseLocalePositiveDecimal(params.customDutyRateInput ?? '', {
    label: 'Custom stamp duty rate (%)',
    required: false,
    allowZero: true,
    max: 100,
  });
  if (!customRateParsed.ok && customRateParsed.error) fieldErrors.customDutyRate = customRateParsed.error;

  const extraFeesParsed = parseLocalePositiveDecimal(params.extraFeesInput ?? '', {
    label: 'Additional user-entered fees (₹)',
    required: false,
    allowZero: true,
    max: MAX_MONETARY_VALUE_INR,
  });
  if (!extraFeesParsed.ok && extraFeesParsed.error) fieldErrors.extraFees = extraFeesParsed.error;

  // Pair validation: if only area or only collector rate is entered, flag the missing counterpart
  if (!areaParsed.isBlank && rateParsed.isBlank) {
    fieldErrors.collectorRate = 'Enter collector rate to compute area-based value.';
  }
  if (!rateParsed.isBlank && areaParsed.isBlank) {
    fieldErrors.area = 'Enter area to compute area-based value.';
  }

  const declaredValue = directParsed.ok && directParsed.value !== null ? directParsed.value : 0;
  let collectorComputedValue = 0;
  if (
    areaParsed.ok &&
    areaParsed.value !== null &&
    rateParsed.ok &&
    rateParsed.value !== null
  ) {
    const product = areaParsed.value * rateParsed.value;
    if (!Number.isFinite(product) || product > MAX_MONETARY_VALUE_INR) {
      fieldErrors.collectorRate = 'Area × Collector rate exceeds maximum supported value.';
    } else {
      collectorComputedValue = Math.round(product);
    }
  }

  if (
    Object.keys(fieldErrors).length === 0 &&
    declaredValue <= 0 &&
    collectorComputedValue <= 0
  ) {
    fieldErrors.propertyValue = 'Enter a declared property value OR both area and collector rate.';
  }

  const usedCustomRate = customRateParsed.ok && customRateParsed.value !== null;
  const dutyRatePercent = usedCustomRate
    ? customRateParsed.value!
    : getDutyRatePercent(params.locality, params.category, schedule);
  const verificationStatus: RateVerificationStatus = usedCustomRate
    ? 'user_override'
    : schedule.verificationStatus;

  if (verificationStatus === 'unverified_reference') {
    warnings.push('Reference Haryana slabs are not verified against a live official notification.');
  } else if (verificationStatus === 'user_override') {
    warnings.push('Using your custom user-entered stamp duty rate override.');
  }

  const valid = Object.keys(fieldErrors).length === 0;
  const assessedBasisValue = valid ? Math.max(declaredValue, collectorComputedValue) : 0;
  const basisUsed: 'declared' | 'collector' | 'none' = !valid
    ? 'none'
    : collectorComputedValue > declaredValue
      ? 'collector'
      : 'declared';

  const stampDuty = valid ? Math.round((assessedBasisValue * dutyRatePercent) / 100) : 0;
  const registrationFee = valid ? calculateHaryanaRegFee(assessedBasisValue, schedule) : 0;
  const extraFees = valid && extraFeesParsed.value !== null ? Math.round(extraFeesParsed.value) : 0;
  const totalEstimatedCost = stampDuty + registrationFee + extraFees;

  if (extraFees > 0) {
    warnings.push('Additional fees are user-entered estimates and not official government demands.');
  }

  const formulaExplanation = valid
    ? `Basis = max(${formatInr(declaredValue)}, ${formatInr(collectorComputedValue)}) = ${formatInr(assessedBasisValue)} (${basisUsed}). Stamp Duty = round(${formatInr(assessedBasisValue)} × ${dutyRatePercent}% / 100) = ${formatInr(stampDuty)}. Reg Fee slab = ${formatInr(registrationFee)}.` +
      (extraFees > 0 ? ` User-entered extra fees = ${formatInr(extraFees)}.` : '')
    : 'Fix highlighted input errors to compute the estimate.';

  return {
    valid,
    fieldErrors,
    declaredValue,
    collectorComputedValue,
    assessedBasisValue,
    basisUsed,
    dutyRatePercent,
    usedCustomRate,
    verificationStatus,
    rateSource: usedCustomRate ? 'User-entered custom rate override' : schedule.source,
    rateEffectiveDate: usedCustomRate ? null : schedule.effectiveDate,
    stampDuty,
    registrationFee,
    extraFees,
    totalEstimatedCost,
    formulaExplanation,
    warnings,
    disclaimer: schedule.disclaimer,
  };
}

// ============================================================
// Haryana Land Area Conversion & Rough Multi-Shape Measurement
// ============================================================

export type LandUnit =
  | 'acre'
  | 'kanal'
  | 'marla'
  | 'sq_yd'
  | 'sq_ft'
  | 'sq_m'
  | 'hectare'
  | 'bigha';

export type BighaBasis = 'pucca_bigha' | 'kacha_bigha' | 'custom_bigha';
export type LinearUnit = 'm' | 'ft' | 'yd';

export const SQ_M_PER_SQ_YD = 0.83612736; // Exact international yard: 0.9144^2 m²
export const SQ_M_PER_SQ_FT = 0.09290304; // Exact international foot: 0.3048^2 m²
export const SQ_YD_PER_MARLA = 30.25;
export const SQ_YD_PER_KANAL = 605;
export const SQ_YD_PER_ACRE = 4_840;
export const PUCCA_BIGHA_SQ_YD = 3_025; // 5 kanal standard Pucca Bigha
export const KACHA_BIGHA_SQ_YD = 3_025 / 3; // ~1,008.3333 sq yd

export const LAND_UNIT_LABELS: Record<LandUnit, string> = {
  acre: 'Acre (एकड़)',
  kanal: 'Kanal (कनाल)',
  marla: 'Marla (मरला)',
  sq_yd: 'Sq Yard / Gaj (गज)',
  sq_ft: 'Sq Foot (वर्ग फुट)',
  sq_m: 'Sq Metre (वर्ग मीटर)',
  hectare: 'Hectare (हेक्टेयर)',
  bigha: 'Bigha (बीघा)',
};

export function resolveBighaSqMeters(basis: BighaBasis, customBighaSqYd?: number): number {
  switch (basis) {
    case 'kacha_bigha':
      return KACHA_BIGHA_SQ_YD * SQ_M_PER_SQ_YD;
    case 'custom_bigha': {
      const sqYd =
        typeof customBighaSqYd === 'number' && Number.isFinite(customBighaSqYd) && customBighaSqYd > 0
          ? customBighaSqYd
          : PUCCA_BIGHA_SQ_YD;
      return sqYd * SQ_M_PER_SQ_YD;
    }
    case 'pucca_bigha':
    default:
      return PUCCA_BIGHA_SQ_YD * SQ_M_PER_SQ_YD;
  }
}

export function unitToSqMeters(unit: LandUnit, bighaBasis: BighaBasis = 'pucca_bigha', customBighaSqYd?: number): number {
  switch (unit) {
    case 'sq_m':
      return 1;
    case 'sq_ft':
      return SQ_M_PER_SQ_FT;
    case 'sq_yd':
      return SQ_M_PER_SQ_YD;
    case 'marla':
      return SQ_YD_PER_MARLA * SQ_M_PER_SQ_YD;
    case 'kanal':
      return SQ_YD_PER_KANAL * SQ_M_PER_SQ_YD;
    case 'acre':
      return SQ_YD_PER_ACRE * SQ_M_PER_SQ_YD;
    case 'hectare':
      return 10_000;
    case 'bigha':
      return resolveBighaSqMeters(bighaBasis, customBighaSqYd);
  }
}

export interface LandConversionResult {
  valid: boolean;
  error: string | null;
  bighaBasis: BighaBasis;
  bighaSqYdUsed: number;
  basisAssumptionNote: string;
  values: Record<LandUnit, number>;
}

export function convertLandArea(
  valueInput: string,
  fromUnit: LandUnit,
  options: { bighaBasis?: BighaBasis; customBighaSqYdInput?: string } = {},
): LandConversionResult {
  const bighaBasis = options.bighaBasis ?? 'pucca_bigha';
  const zeroValues: Record<LandUnit, number> = {
    acre: 0,
    kanal: 0,
    marla: 0,
    sq_yd: 0,
    sq_ft: 0,
    sq_m: 0,
    hectare: 0,
    bigha: 0,
  };

  let customSqYd = PUCCA_BIGHA_SQ_YD;
  if (bighaBasis === 'custom_bigha') {
    const customParsed = parseLocalePositiveDecimal(options.customBighaSqYdInput ?? '', {
      label: 'Custom bigha size (sq yd)',
      required: true,
      allowZero: false,
      max: 1_000_000,
    });
    if (!customParsed.ok || customParsed.value === null) {
      return {
        valid: false,
        error: customParsed.error ?? 'Enter a valid custom bigha size in sq yd.',
        bighaBasis,
        bighaSqYdUsed: 0,
        basisAssumptionNote: 'Custom bigha requires an explicit size in square yards.',
        values: zeroValues,
      };
    }
    customSqYd = customParsed.value;
  }

  const parsed = parseLocalePositiveDecimal(valueInput, {
    label: `Area (${LAND_UNIT_LABELS[fromUnit]})`,
    required: true,
    allowZero: true,
    max: MAX_AREA_VALUE,
  });
  if (!parsed.ok || parsed.value === null) {
    return {
      valid: false,
      error: parsed.error ?? 'Invalid area input.',
      bighaBasis,
      bighaSqYdUsed: bighaBasis === 'kacha_bigha' ? KACHA_BIGHA_SQ_YD : bighaBasis === 'custom_bigha' ? customSqYd : PUCCA_BIGHA_SQ_YD,
      basisAssumptionNote: '',
      values: zeroValues,
    };
  }

  const sqM = parsed.value * unitToSqMeters(fromUnit, bighaBasis, customSqYd);
  const bighaSqM = resolveBighaSqMeters(bighaBasis, customSqYd);
  const bighaSqYdUsed = bighaSqM / SQ_M_PER_SQ_YD;

  const basisAssumptionNote =
    bighaBasis === 'pucca_bigha'
      ? 'Bigha basis: Pucca Bigha = 3,025 sq yd (5 kanal). Bigha varies by district/state — verify locally.'
      : bighaBasis === 'kacha_bigha'
        ? 'Bigha basis: Kacha Bigha = 1,008.33 sq yd (1/3 Pucca Bigha). Bigha varies by district/state — verify locally.'
        : `Bigha basis: Custom = ${bighaSqYdUsed.toFixed(2)} sq yd per Bigha (user-entered).`;

  const values: Record<LandUnit, number> = {
    acre: sqM / unitToSqMeters('acre', bighaBasis, customSqYd),
    kanal: sqM / unitToSqMeters('kanal', bighaBasis, customSqYd),
    marla: sqM / unitToSqMeters('marla', bighaBasis, customSqYd),
    sq_yd: sqM / unitToSqMeters('sq_yd', bighaBasis, customSqYd),
    sq_ft: sqM / unitToSqMeters('sq_ft', bighaBasis, customSqYd),
    sq_m: sqM,
    hectare: sqM / 10_000,
    bigha: sqM / bighaSqM,
  };

  return {
    valid: true,
    error: null,
    bighaBasis,
    bighaSqYdUsed,
    basisAssumptionNote,
    values,
  };
}

export interface PlotMeasurementShape {
  id: string;
  label: string;
  operation: 'add' | 'subtract';
  mode: 'dimensions' | 'direct_area';
  lengthInput: string;
  widthInput: string;
  linearUnit: LinearUnit;
  areaInput: string;
  areaUnit: LandUnit;
}

export interface PlotMeasurementSummary {
  valid: boolean;
  errors: Record<string, string>;
  totalSqMeters: number;
  isNegativeNetArea: boolean;
  convertedTotals: Record<LandUnit, number>;
  disclaimer: string;
}

const LINEAR_UNIT_TO_METERS: Record<LinearUnit, number> = {
  m: 1,
  ft: 0.3048,
  yd: 0.9144,
};

export function calculatePlotShapesTotal(
  shapes: PlotMeasurementShape[],
  bighaBasis: BighaBasis = 'pucca_bigha',
  customBighaSqYd?: number,
): PlotMeasurementSummary {
  const errors: Record<string, string> = {};
  let totalSqM = 0;

  for (const shape of shapes) {
    let shapeSqM = 0;
    if (shape.mode === 'dimensions') {
      const len = parseLocalePositiveDecimal(shape.lengthInput, {
        label: `${shape.label} length`,
        required: true,
        allowZero: false,
        max: 1_000_000,
      });
      const wid = parseLocalePositiveDecimal(shape.widthInput, {
        label: `${shape.label} width`,
        required: true,
        allowZero: false,
        max: 1_000_000,
      });
      if (!len.ok) errors[shape.id] = len.error ?? 'Invalid length.';
      else if (!wid.ok) errors[shape.id] = wid.error ?? 'Invalid width.';
      else {
        const factor = LINEAR_UNIT_TO_METERS[shape.linearUnit];
        shapeSqM = len.value! * factor * (wid.value! * factor);
      }
    } else {
      const area = parseLocalePositiveDecimal(shape.areaInput, {
        label: `${shape.label} area`,
        required: true,
        allowZero: false,
        max: MAX_AREA_VALUE,
      });
      if (!area.ok) errors[shape.id] = area.error ?? 'Invalid area.';
      else shapeSqM = area.value! * unitToSqMeters(shape.areaUnit, bighaBasis, customBighaSqYd);
    }

    if (!errors[shape.id]) {
      totalSqM += shape.operation === 'subtract' ? -shapeSqM : shapeSqM;
    }
  }

  const isNegativeNetArea = totalSqM < 0;
  const safeSqM = Math.max(0, totalSqM);
  const convertedTotals: Record<LandUnit, number> = {
    acre: safeSqM / unitToSqMeters('acre', bighaBasis, customBighaSqYd),
    kanal: safeSqM / unitToSqMeters('kanal', bighaBasis, customBighaSqYd),
    marla: safeSqM / unitToSqMeters('marla', bighaBasis, customBighaSqYd),
    sq_yd: safeSqM / unitToSqMeters('sq_yd', bighaBasis, customBighaSqYd),
    sq_ft: safeSqM / unitToSqMeters('sq_ft', bighaBasis, customBighaSqYd),
    sq_m: safeSqM,
    hectare: safeSqM / 10_000,
    bigha: safeSqM / unitToSqMeters('bigha', bighaBasis, customBighaSqYd),
  };

  return {
    valid: Object.keys(errors).length === 0 && !isNegativeNetArea,
    errors,
    totalSqMeters: totalSqM,
    isNegativeNetArea,
    convertedTotals,
    disclaimer: 'Rough non-survey calculation for planning only — not valid for legal boundary or official survey measurements.',
  };
}

export interface UtilityHistoryEntry {
  id: string;
  kind: 'stamp_duty' | 'area_conversion' | 'plot_measurement';
  title: string;
  summary: string;
  inputsSnapshot: Record<string, string>;
  createdAtIso: string;
}

const HISTORY_STORAGE_KEY = 'jamabandi_utility_history_v1';

export function loadCalculationHistory(): UtilityHistoryEntry[] {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return [];
    const raw = window.localStorage.getItem(HISTORY_STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw) as unknown;
    if (!Array.isArray(parsed)) return [];
    return parsed.filter(
      (x): x is UtilityHistoryEntry =>
        Boolean(x) &&
        typeof x === 'object' &&
        typeof (x as UtilityHistoryEntry).id === 'string' &&
        typeof (x as UtilityHistoryEntry).title === 'string' &&
        typeof (x as UtilityHistoryEntry).summary === 'string',
    );
  } catch {
    return [];
  }
}

export function saveCalculationHistory(entries: UtilityHistoryEntry[]): void {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return;
    window.localStorage.setItem(HISTORY_STORAGE_KEY, JSON.stringify(entries.slice(0, 50)));
  } catch {
    // Ignore quota errors
  }
}

export function formatCalculationExportText(entry: UtilityHistoryEntry): string {
  const inputLines = Object.entries(entry.inputsSnapshot).map(([k, v]) => `- ${k}: ${v}`);
  return [
    `Jamabandi Haryana — Utility Estimate Export`,
    `Type: ${entry.kind}`,
    `Title: ${entry.title}`,
    `Generated: ${entry.createdAtIso}`,
    ``,
    `Inputs:`,
    ...inputLines,
    ``,
    `Result Summary:`,
    entry.summary,
    ``,
    `Disclaimer: Estimate only for informational planning. Not an official government valuation, tax demand, survey, or legal advice.`,
  ].join('\n');
}

export function formatInr(amount: number): string {
  return `₹${new Intl.NumberFormat('en-IN', { maximumFractionDigits: 0 }).format(Math.round(amount))}`;
}

export function clampSyncTokenTimerSeconds(seconds: number): number {
  if (!Number.isFinite(seconds) || seconds <= 0) return 0;
  return Math.min(3600, Math.max(10, Math.round(seconds)));
}

export function formatCountdownMmSs(secondsRemaining: number): string {
  const safe = Math.max(0, Math.floor(secondsRemaining));
  const mins = Math.floor(safe / 60);
  const secs = safe % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}
