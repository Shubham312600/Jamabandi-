export type LocalityType = 'urban' | 'rural';
export type BuyerCategory = 'male' | 'joint' | 'female';

export interface StampDutyBreakdown {
  effectiveValue: number;
  dutyRatePercent: number;
  stampDuty: number;
  registrationFee: number;
  totalPayable: number;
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
 * Haryana statutory property registration fee slab schedule
 * (stepped slabs capped at ₹50,000 for ₹90 Lakh and above).
 */
export function calculateHaryanaRegFee(value: number): number {
  if (!Number.isFinite(value) || value <= 0) return 0;
  if (value <= 50_000) return 100;
  if (value <= 500_000) return 1_000;
  if (value <= 1_000_000) return 5_000;
  if (value <= 2_000_000) return 10_000;
  if (value <= 2_500_000) return 12_500;
  if (value <= 3_000_000) return 15_000;
  if (value <= 4_000_000) return 20_000;
  if (value <= 5_000_000) return 25_000;
  if (value <= 6_000_000) return 30_000;
  if (value <= 7_000_000) return 35_000;
  if (value <= 8_000_000) return 40_000;
  if (value <= 9_000_000) return 45_000;
  return 50_000;
}

export function getDutyRatePercent(locality: LocalityType, category: BuyerCategory): number {
  if (locality === 'urban') {
    if (category === 'male') return 7;
    if (category === 'joint') return 6;
    return 5;
  }
  if (category === 'male') return 5;
  if (category === 'joint') return 4;
  return 3;
}

export function calculateStampDuty(params: {
  propertyValueInput: string;
  areaInput: string;
  collectorRateInput: string;
  locality: LocalityType;
  category: BuyerCategory;
}): StampDutyBreakdown {
  const directValue = Number.parseFloat(params.propertyValueInput) || 0;
  const area = Number.parseFloat(params.areaInput) || 0;
  const rate = Number.parseFloat(params.collectorRateInput) || 0;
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
