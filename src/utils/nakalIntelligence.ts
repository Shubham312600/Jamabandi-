import type {
  AiAppContextSnapshot,
  AiAttachment,
  AiToolDefinition,
  NakalAreaTotalResult,
  NakalComparisonResult,
  NakalComparisonRowDiff,
  NakalShareCalculationResult,
} from '../shared/aiTypes.ts';
import type { SavedRecord } from '../shared/types.ts';
import {
  type BighaBasis,
  type LandUnit,
  parseLocalePositiveDecimal,
  unitToSqMeters,
} from './calculator.ts';

export const AI_MAX_ATTACHMENTS = 4;
export const AI_MAX_ATTACHMENT_BYTES = 5 * 1024 * 1024; // 5 MB per file
export const AI_ALLOWED_ATTACHMENT_MIMES = new Set([
  'application/pdf',
  'image/png',
  'image/jpeg',
  'image/webp',
]);

export function validateAiAttachments(
  attachments: unknown,
): { ok: boolean; items: AiAttachment[]; error: string | null } {
  if (attachments === undefined || attachments === null) {
    return { ok: true, items: [], error: null };
  }
  if (!Array.isArray(attachments)) {
    return { ok: false, items: [], error: 'Attachments must be an array.' };
  }
  if (attachments.length > AI_MAX_ATTACHMENTS) {
    return {
      ok: false,
      items: [],
      error: `Maximum ${AI_MAX_ATTACHMENTS} attachments allowed per message.`,
    };
  }
  const validated: AiAttachment[] = [];
  for (let i = 0; i < attachments.length; i += 1) {
    const raw = attachments[i] as Partial<AiAttachment> | null;
    if (!raw || typeof raw !== 'object') {
      return { ok: false, items: [], error: `Attachment ${i + 1} is invalid.` };
    }
    const mimeType = typeof raw.mimeType === 'string' ? raw.mimeType.trim().toLowerCase() : '';
    if (!AI_ALLOWED_ATTACHMENT_MIMES.has(mimeType)) {
      return {
        ok: false,
        items: [],
        error: `Unsupported attachment type "${mimeType || 'unknown'}". Allowed: PDF, PNG, JPEG, WebP.`,
      };
    }
    const name =
      typeof raw.name === 'string'
        ? raw.name.replace(/[/\\]/g, '_').slice(0, 120).trim() || `attachment_${i + 1}`
        : `attachment_${i + 1}`;
    const base64Data =
      typeof raw.base64Data === 'string'
        ? raw.base64Data.replace(/^data:[^;]+;base64,/i, '').replace(/\s+/g, '')
        : '';
    if (!base64Data || !/^[A-Za-z0-9+/=]+$/.test(base64Data)) {
      return { ok: false, items: [], error: `Attachment "${name}" has invalid base64 content.` };
    }
    const decodedBytes = Math.floor((base64Data.length * 3) / 4);
    if (decodedBytes <= 0 || decodedBytes > AI_MAX_ATTACHMENT_BYTES) {
      return {
        ok: false,
        items: [],
        error: `Attachment "${name}" exceeds the 5 MB limit or is empty.`,
      };
    }
    validated.push({
      id: typeof raw.id === 'string' && raw.id.length <= 80 ? raw.id : `att_${i + 1}`,
      name,
      mimeType,
      sizeBytes: decodedBytes,
      base64Data,
    });
  }
  return { ok: true, items: validated, error: null };
}

/**
 * Strips cookies, session tokens, hidden ASP.NET fields, and CAPTCHA answers
 * before app state is ever forwarded to Gemini.
 */
export function sanitizeAppContextForAi(
  raw: unknown,
): AiAppContextSnapshot | null {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return null;
  const ctx = raw as Partial<AiAppContextSnapshot>;
  const safeScreen =
    ctx.currentScreen === 'home' ||
    ctx.currentScreen === 'portal' ||
    ctx.currentScreen === 'lookup' ||
    ctx.currentScreen === 'ai' ||
    ctx.currentScreen === 'tools' ||
    ctx.currentScreen === 'settings'
      ? ctx.currentScreen
      : 'ai';
  const safeFields = Array.isArray(ctx.formFields)
    ? ctx.formFields.slice(0, 20).map((f) => ({
        name: String(f?.name ?? '').slice(0, 100),
        label: String(f?.label ?? '').slice(0, 100),
        selectedValue: String(f?.selectedValue ?? '').slice(0, 100),
        optionCount: Number.isFinite(f?.optionCount) ? Math.max(0, Number(f.optionCount)) : 0,
        sampleOptions: Array.isArray(f?.sampleOptions)
          ? f.sampleOptions.slice(0, 25).map((o) => ({
              value: String(o?.value ?? '').slice(0, 80),
              label: String(o?.label ?? '').slice(0, 100),
            }))
          : [],
        triggersPostBack: Boolean(f?.triggersPostBack),
      }))
    : [];
  const safeVaultSummary = Array.isArray(ctx.vaultSummary)
    ? ctx.vaultSummary.slice(0, 25).map((r) => ({
        id: String(r?.id ?? '').slice(0, 80),
        title: String(r?.title ?? '').slice(0, 120),
        recordType: String(r?.recordType ?? 'OTHER').slice(0, 30),
        village: String(r?.village ?? '').slice(0, 80),
        khewatNumber: String(r?.khewatNumber ?? '').slice(0, 40),
        khasraNumber: String(r?.khasraNumber ?? '').slice(0, 40),
        savedAtMillis: Number.isFinite(r?.savedAtMillis) ? Number(r.savedAtMillis) : 0,
        trashed: Boolean(r?.trashed),
      }))
    : undefined;

  return {
    currentScreen: safeScreen,
    language: ctx.language === 'hi' ? 'hi' : 'en',
    theme: ctx.theme === 'dark' ? 'dark' : 'light',
    activeModuleId: (typeof ctx.activeModuleId === 'string'
      ? ctx.activeModuleId.slice(0, 40)
      : 'nakal') as AiAppContextSnapshot['activeModuleId'],
    fetchMode:
      ctx.fetchMode === 'official_portal' ||
      ctx.fetchMode === 'browser_assisted' ||
      ctx.fetchMode === 'backend_integration'
        ? ctx.fetchMode
        : 'backend_integration',
    sessionStatus:
      ctx.sessionStatus === 'active' ||
      ctx.sessionStatus === 'expired' ||
      ctx.sessionStatus === 'captcha_required' ||
      ctx.sessionStatus === 'reset'
        ? ctx.sessionStatus
        : 'uninitialized',
    captchaState:
      typeof ctx.captchaState === 'string'
        ? (ctx.captchaState.slice(0, 40) as AiAppContextSnapshot['captchaState'])
        : 'not_requested',
    captchaChallengePresent: Boolean(ctx.captchaChallengePresent),
    pageRevision: Number.isFinite(ctx.pageRevision) ? Number(ctx.pageRevision) : 0,
    formFields: safeFields,
    hasResultTables: Boolean(ctx.hasResultTables),
    resultTableTitles: Array.isArray(ctx.resultTableTitles)
      ? ctx.resultTableTitles.slice(0, 12).map((t) => String(t).slice(0, 100))
      : [],
    vaultCount: Number.isFinite(ctx.vaultCount) ? Math.max(0, Number(ctx.vaultCount)) : 0,
    ...(safeVaultSummary ? { vaultSummary: safeVaultSummary } : {}),
    selectedRecord:
      ctx.selectedRecord && typeof ctx.selectedRecord === 'object'
        ? {
            id: String(ctx.selectedRecord.id ?? '').slice(0, 80),
            title: String(ctx.selectedRecord.title ?? '').slice(0, 120),
            district: String(ctx.selectedRecord.district ?? '').slice(0, 80),
            tehsil: String(ctx.selectedRecord.tehsil ?? '').slice(0, 80),
            village: String(ctx.selectedRecord.village ?? '').slice(0, 80),
            khewatNumber: String(ctx.selectedRecord.khewatNumber ?? '').slice(0, 40),
            khasraNumber: String(ctx.selectedRecord.khasraNumber ?? '').slice(0, 40),
            tables: Array.isArray(ctx.selectedRecord.tables)
              ? ctx.selectedRecord.tables.slice(0, 6).map((tbl) => ({
                  title: String(tbl?.title ?? '').slice(0, 100),
                  headers: Array.isArray(tbl?.headers)
                    ? tbl.headers.slice(0, 15).map((h) => String(h).slice(0, 60))
                    : [],
                  rows: Array.isArray(tbl?.rows)
                    ? tbl.rows.slice(0, 60).map((row) =>
                        Array.isArray(row)
                          ? row.slice(0, 15).map((c) => String(c).slice(0, 120))
                          : [],
                      )
                    : [],
                }))
              : undefined,
          }
        : null,
  };
}

export function parseShareFraction(
  raw: string,
): { ok: boolean; numerator: number; denominator: number; error: string | null } {
  const cleaned = raw.trim().replace(/\s+/g, '');
  if (!cleaned) {
    return { ok: false, numerator: 0, denominator: 0, error: 'Share fraction is required.' };
  }
  const match = cleaned.match(/^(\d+(?:\.\d+)?)\s*\/\s*(\d+(?:\.\d+)?)$/);
  if (!match) {
    return {
      ok: false,
      numerator: 0,
      denominator: 0,
      error: 'Enter share as a fraction like 1/2 or 3/1581.',
    };
  }
  const numerator = Number(match[1]);
  const denominator = Number(match[2]);
  if (!Number.isFinite(numerator) || !Number.isFinite(denominator) || denominator <= 0) {
    return {
      ok: false,
      numerator: 0,
      denominator: 0,
      error: 'Denominator must be greater than zero.',
    };
  }
  if (numerator < 0) {
    return { ok: false, numerator: 0, denominator: 0, error: 'Numerator cannot be negative.' };
  }
  return { ok: true, numerator, denominator, error: null };
}

export function calculateRecordedShare(params: {
  totalAreaInput: string;
  areaUnit: LandUnit;
  shareInput: string;
  bighaBasis?: BighaBasis;
  customBighaSqYd?: number;
}): NakalShareCalculationResult {
  const bighaBasis = params.bighaBasis ?? 'pucca_bigha';
  const empty = (error: string): NakalShareCalculationResult => ({
    valid: false,
    error,
    shareNumerator: 0,
    shareDenominator: 0,
    shareFractionText: params.shareInput,
    sharePercent: 0,
    totalAreaValue: 0,
    areaUnit: params.areaUnit,
    shareAreaValue: 0,
    shareSqMeters: 0,
    shareSqYards: 0,
    shareKanal: 0,
    shareMarla: 0,
    formula: '',
    warnings: [],
  });

  const share = parseShareFraction(params.shareInput);
  if (!share.ok) return empty(share.error || 'Invalid share fraction.');

  const area = parseLocalePositiveDecimal(params.totalAreaInput, {
    label: 'Total area',
    required: true,
    allowZero: false,
    max: 100_000_000,
  });
  if (!area.ok || area.value === null) return empty(area.error || 'Invalid total area.');

  const warnings: string[] = [];
  if (share.numerator > share.denominator) {
    warnings.push(
      'Share numerator is greater than denominator — verify the original Nakal row before relying on this result.',
    );
  }
  if (params.areaUnit === 'bigha') {
    warnings.push(
      `Uses ${bighaBasis.replace('_', ' ')} basis; Bigha size varies by district — confirm locally.`,
    );
  }

  const ratio = share.numerator / share.denominator;
  const shareAreaValue = area.value * ratio;
  const sqMetersPerUnit = unitToSqMeters(params.areaUnit, bighaBasis, params.customBighaSqYd);
  const shareSqMeters = shareAreaValue * sqMetersPerUnit;
  const shareSqYards = shareSqMeters / unitToSqMeters('sq_yd', bighaBasis, params.customBighaSqYd);
  const shareKanal = shareSqMeters / unitToSqMeters('kanal', bighaBasis, params.customBighaSqYd);
  const shareMarla = shareSqMeters / unitToSqMeters('marla', bighaBasis, params.customBighaSqYd);
  const sharePercent = ratio * 100;

  return {
    valid: true,
    error: null,
    shareNumerator: share.numerator,
    shareDenominator: share.denominator,
    shareFractionText: `${share.numerator}/${share.denominator}`,
    sharePercent: Number(sharePercent.toFixed(4)),
    totalAreaValue: area.value,
    areaUnit: params.areaUnit,
    shareAreaValue: Number(shareAreaValue.toFixed(4)),
    shareSqMeters: Number(shareSqMeters.toFixed(4)),
    shareSqYards: Number(shareSqYards.toFixed(4)),
    shareKanal: Number(shareKanal.toFixed(4)),
    shareMarla: Number(shareMarla.toFixed(4)),
    formula: `${area.value} ${params.areaUnit} × (${share.numerator} / ${share.denominator}) = ${shareAreaValue.toFixed(4)} ${params.areaUnit} (${shareSqMeters.toFixed(2)} sq m / ${shareMarla.toFixed(2)} marla)`,
    warnings,
  };
}

export function normalizeLandUnitToken(raw: string): LandUnit | null {
  const token = raw.trim().toLowerCase().replace(/[^a-z\s_]/g, '');
  if (!token) return null;
  if (token === 'acre' || token === 'acres') return 'acre';
  if (token === 'kanal' || token === 'kanals') return 'kanal';
  if (token === 'marla' || token === 'marlas') return 'marla';
  if (token === 'sqyd' || token === 'sq yd' || token === 'sq_yd' || token === 'gaj' || token === 'yard') {
    return 'sq_yd';
  }
  if (token === 'sqft' || token === 'sq ft' || token === 'sq_ft' || token === 'foot') return 'sq_ft';
  if (token === 'sqm' || token === 'sq m' || token === 'sq_m' || token === 'meter' || token === 'metre') {
    return 'sq_m';
  }
  if (token === 'hectare' || token === 'hectares' || token === 'ha') return 'hectare';
  if (token === 'bigha' || token === 'bighas') return 'bigha';
  return null;
}

export function calculateNakalAreaTotals(
  rows: Array<{ value: string; unit: string; label?: string }>,
  targetUnit: LandUnit = 'marla',
  bighaBasis: BighaBasis = 'pucca_bigha',
  customBighaSqYd?: number,
): NakalAreaTotalResult {
  let totalSqMeters = 0;
  let includedRowCount = 0;
  const skippedRows: Array<{ index: number; reason: string; rawText: string }> = [];
  const warnings: string[] = [];

  rows.forEach((row, index) => {
    const rawText = `${row.value ?? ''} ${row.unit ?? ''}`.trim();
    const unit = normalizeLandUnitToken(String(row.unit ?? ''));
    if (!unit) {
      skippedRows.push({
        index,
        reason: `Unrecognized or missing unit "${row.unit || ''}"`,
        rawText,
      });
      return;
    }
    const parsed = parseLocalePositiveDecimal(String(row.value ?? ''), {
      label: row.label || `Row ${index + 1}`,
      required: true,
      allowZero: true,
      max: 100_000_000,
    });
    if (!parsed.ok || parsed.value === null) {
      skippedRows.push({
        index,
        reason: parsed.error || 'Invalid numeric area',
        rawText,
      });
      return;
    }
    totalSqMeters += parsed.value * unitToSqMeters(unit, bighaBasis, customBighaSqYd);
    includedRowCount += 1;
  });

  if (skippedRows.length > 0) {
    warnings.push(
      `${skippedRows.length} row(s) were skipped due to missing/unrecognized units or invalid numbers. Verify the source Nakal manually.`,
    );
  }
  const targetSqM = unitToSqMeters(targetUnit, bighaBasis, customBighaSqYd);
  const totalInTarget = totalSqMeters / targetSqM;

  return {
    valid: includedRowCount > 0,
    targetUnit,
    totalAreaInTargetUnit: Number(totalInTarget.toFixed(4)),
    totalSqMeters: Number(totalSqMeters.toFixed(4)),
    includedRowCount,
    skippedRows,
    formula: `Sum of ${includedRowCount} compatible row(s) = ${totalSqMeters.toFixed(2)} sq m ÷ ${targetSqM.toFixed(4)} = ${totalInTarget.toFixed(4)} ${targetUnit}`,
    warnings,
  };
}

function extractRecordRowMap(record: SavedRecord): Map<string, string> {
  const map = new Map<string, string>();
  const tables = record.tables ?? [];
  for (const table of tables) {
    for (let r = 0; r < table.rows.length; r += 1) {
      const cells = table.rows[r] ?? [];
      const rowKey = cells[0]?.trim() || `${table.title}#${r + 1}`;
      map.set(`${table.title}::${rowKey}`, cells.join(' | ').trim());
    }
  }
  return map;
}

export function compareJamabandiRecords(
  recordA: SavedRecord,
  recordB: SavedRecord,
): NakalComparisonResult {
  const diffs: NakalComparisonRowDiff[] = [];
  const warnings: string[] = [];

  const identityFields: Array<[string, string, string]> = [
    ['District', recordA.district, recordB.district],
    ['Tehsil', recordA.tehsil, recordB.tehsil],
    ['Village', recordA.village, recordB.village],
    ['Khewat', recordA.khewatNumber, recordB.khewatNumber],
    ['Khasra', recordA.khasraNumber, recordB.khasraNumber],
    ['Owner', recordA.ownerName, recordB.ownerName],
  ];

  for (const [label, a, b] of identityFields) {
    const cleanA = (a || '').trim();
    const cleanB = (b || '').trim();
    if (!cleanA && !cleanB) continue;
    const status =
      cleanA === cleanB
        ? 'unchanged'
        : !cleanA
          ? 'added'
          : !cleanB
            ? 'removed'
            : 'changed';
    diffs.push({
      key: label,
      category: label === 'Owner' ? 'owner' : label === 'Khasra' ? 'khasra' : 'identity',
      status,
      beforeText: cleanA || null,
      afterText: cleanB || null,
      note:
        status === 'unchanged'
          ? 'Exact match'
          : status === 'changed'
            ? 'Value changed between selected records'
            : status === 'added'
              ? 'Present only in second record'
              : 'Present only in first record',
    });
  }

  const mapA = extractRecordRowMap(recordA);
  const mapB = extractRecordRowMap(recordB);
  const allKeys = new Set([...mapA.keys(), ...mapB.keys()]);

  if (allKeys.size === 0) {
    warnings.push(
      'Neither record has structured table rows stored locally. Metadata-only comparison performed; inspect original PDFs side by side for full line-by-line verification.',
    );
  } else {
    for (const k of allKeys) {
      const valA = mapA.get(k) ?? null;
      const valB = mapB.get(k) ?? null;
      if (valA === valB) continue;
      diffs.push({
        key: k.replace('::', ' • '),
        category: 'khasra',
        status: valA === null ? 'added' : valB === null ? 'removed' : 'changed',
        beforeText: valA,
        afterText: valB,
        note:
          valA === null
            ? 'Row present only in second record'
            : valB === null
              ? 'Row present only in first record'
              : 'Row content differs — verify alignment manually',
      });
    }
    if (recordA.khewatNumber && recordB.khewatNumber && recordA.khewatNumber !== recordB.khewatNumber) {
      warnings.push(
        `Different Khewat numbers (${recordA.khewatNumber} vs ${recordB.khewatNumber}) — row matching may be uncertain.`,
      );
    }
  }

  const changedCount = diffs.filter((d) => d.status !== 'unchanged').length;
  return {
    comparable: true,
    recordATitle: recordA.title,
    recordBTitle: recordB.title,
    diffs,
    summary:
      changedCount === 0
        ? 'No differences detected in the available structured fields.'
        : `Found ${changedCount} difference(s) across metadata/structured rows.`,
    warnings,
  };
}

export function describeToolRiskTier(tier: AiToolDefinition['riskTier']): string {
  switch (tier) {
    case 0:
      return 'Read-only';
    case 1:
      return 'Reversible';
    case 2:
      return 'Confirm action';
    case 3:
      return 'High risk • Explicit confirm';
  }
}
