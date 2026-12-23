import type {
  AiAppContextSnapshot,
  AiMemoryItem,
  AiPersonaId,
  AiToolExecutionResult,
} from '../shared/aiTypes.ts';
import type {
  AppLanguage,
  FormSelectField,
  NativePortalPage,
  PortalSectionId,
  SavedRecord,
} from '../shared/types.ts';
import { getModuleMeta, PORTAL_MODULES, resolvePortalUrl } from '../data/catalog.ts';
import {
  type BighaBasis,
  type BuyerCategory,
  calculatePlotShapesTotal,
  convertLandArea,
  estimateStampDutyDetailed,
  formatInr,
  type LandUnit,
  type LinearUnit,
  type LocalityType,
} from './calculator.ts';
import {
  calculateNakalAreaTotals,
  calculateRecordedShare,
  compareJamabandiRecords,
} from './nakalIntelligence.ts';
import {
  filterAndSortVaultRecords,
  renameVaultRecord,
  restoreVaultRecords,
  toggleVaultFavorite,
  trashVaultRecords,
  moveVaultRecords,
} from './vault.ts';

export interface AiExecutorRuntime {
  appContext: AiAppContextSnapshot;
  lookupPage: NativePortalPage | null;
  vaultRecords: SavedRecord[];
  selectedRecordId: string | null;
  persona: AiPersonaId;
  memoryEnabled: boolean;
  memoryItems: AiMemoryItem[];
  onNavigateTab: (tab: 'portal' | 'lookup' | 'ai' | 'tools' | 'settings') => void;
  onOpenService: (moduleId: PortalSectionId, destination: 'lookup' | 'portal') => void;
  onSelectDropdownOption: (field: FormSelectField, optionValue: string) => void;
  onRunDiagnostics: (moduleId?: PortalSectionId) => Promise<boolean>;
  onRefreshPortalPage: (moduleId?: PortalSectionId) => Promise<boolean>;
  onResyncSession: () => Promise<boolean>;
  onExportCurrentResultPdf: (customTitle?: string) => boolean;
  onUpdateVaultRecords: (next: SavedRecord[]) => void;
  onSelectVaultRecord: (recordId: string) => void;
  onSetLanguage: (language: AppLanguage) => void;
  onSetTheme: (theme: 'light' | 'dark') => void;
  onSetPersona: (persona: AiPersonaId) => void;
  onNotify: (message: string) => void;
}

const VALID_MODULE_ID_SET = new Set<string>(PORTAL_MODULES.map((m) => m.id));

const GLOSSARY_ENTRIES: Record<string, { title: string; meaning: string }> = {
  jamabandi: {
    title: 'Jamabandi (Record of Rights)',
    meaning:
      'Primary revenue record updated every five years showing land ownership, shares, cultivation, Khewat, Khatauni, and Khasra details in Haryana.',
  },
  nakal: {
    title: 'Nakal / Fard',
    meaning:
      'Copy of a Jamabandi entry. Online copies fetched from jamabandi.nic.in are informational; certified copies for court/bank use require official e-Disha / revenue issuance.',
  },
  khewat: {
    title: 'Khewat Number',
    meaning:
      'Ownership account number grouping co-owners of joint land within a village estate. Khewat numbers can change after consolidation or fresh Jamabandi.',
  },
  khatauni: {
    title: 'Khatauni Number',
    meaning:
      'Cultivation/holding account number under a Khewat describing who cultivates each parcel.',
  },
  khasra: {
    title: 'Khasra / Rectangle / Killa Number',
    meaning:
      'Unique survey number identifying an individual plot or field parcel in revenue maps (Shajra).',
  },
  mutation: {
    title: 'Mutation / Intkal',
    meaning:
      'Process of recording a change of ownership (sale, inheritance, gift, mortgage, partition) in the revenue register after verification.',
  },
  girdawari: {
    title: 'Khasra Girdawari',
    meaning:
      'Seasonal crop inspection entry recorded by the Patwari twice a year (Rabi and Kharif) showing who is cultivating the plot.',
  },
  collector: {
    title: 'Collector Rate / Circle Rate',
    meaning:
      'Minimum property valuation per unit area notified by the district administration for Stamp Duty calculation.',
  },
};

function okResult(
  tool: string,
  summary: string,
  data?: Record<string, unknown>,
  options?: { callId?: string; requiresUserAction?: boolean },
): AiToolExecutionResult {
  return {
    callId: options?.callId,
    ok: true,
    tool,
    summary,
    data,
    requiresUserAction: Boolean(options?.requiresUserAction),
    errorCode: null,
    executedAtMillis: Date.now(),
  };
}

function failResult(
  tool: string,
  summary: string,
  errorCode: string,
  callId?: string,
): AiToolExecutionResult {
  return {
    callId,
    ok: false,
    tool,
    summary,
    requiresUserAction: false,
    errorCode,
    executedAtMillis: Date.now(),
  };
}

function asModuleId(raw: unknown, fallback: PortalSectionId): PortalSectionId {
  if (typeof raw === 'string' && VALID_MODULE_ID_SET.has(raw)) {
    return raw as PortalSectionId;
  }
  return fallback;
}

export async function executeJamabandiTool(
  toolName: string,
  args: Record<string, unknown>,
  runtime: AiExecutorRuntime,
  callId?: string,
): Promise<AiToolExecutionResult> {
  try {
    switch (toolName) {
      case 'get_app_state': {
        return okResult(
          toolName,
          `Screen: ${runtime.appContext.currentScreen}, Module: ${runtime.appContext.activeModuleId}, Language: ${runtime.appContext.language.toUpperCase()}, Vault: ${runtime.vaultRecords.filter((r) => r.trashedAtMillis == null).length} active.`,
          {
            ...runtime.appContext,
            persona: runtime.persona,
            memoryEnabled: runtime.memoryEnabled,
          },
          { callId },
        );
      }

      case 'get_service_capabilities': {
        const moduleId = asModuleId(args.moduleId, runtime.appContext.activeModuleId);
        const meta = getModuleMeta(moduleId);
        return okResult(
          toolName,
          `${moduleId}: status ${meta.capabilityStatus}, CAPTCHA required: ${meta.requiresCaptcha ? 'Yes' : 'No'}.`,
          {
            moduleId: meta.id,
            url: meta.defaultUrl,
            capabilityStatus: meta.capabilityStatus,
            requiresCaptcha: meta.requiresCaptcha,
            supportsNativeFetcher: meta.supportsNativeFetcher,
            statusNote: meta.statusNote ?? null,
          },
          { callId },
        );
      }

      case 'get_current_portal_form': {
        return okResult(
          toolName,
          runtime.appContext.formFields.length > 0
            ? `Loaded form has ${runtime.appContext.formFields.length} dropdown field(s).`
            : 'No live Smart Fetch form is currently loaded.',
          {
            activeModuleId: runtime.appContext.activeModuleId,
            sessionStatus: runtime.appContext.sessionStatus,
            captchaState: runtime.appContext.captchaState,
            captchaChallengePresent: runtime.appContext.captchaChallengePresent,
            formFields: runtime.appContext.formFields,
            hasResultTables: runtime.appContext.hasResultTables,
          },
          { callId },
        );
      }

      case 'get_nakal_fetch_status': {
        const meta = getModuleMeta('nakal');
        const statusSummary = runtime.appContext.hasResultTables
          ? 'Nakal result table is currently loaded in Smart Fetch.'
          : runtime.appContext.captchaChallengePresent
            ? 'Live CAPTCHA is ready — user must enter the CAPTCHA text manually before submitting.'
            : `No live Nakal loaded yet. Status: ${meta.capabilityStatus}.`;
        return okResult(
          toolName,
          statusSummary,
          {
            capabilityStatus: meta.capabilityStatus,
            sessionStatus: runtime.appContext.sessionStatus,
            captchaState: runtime.appContext.captchaState,
            hasResultTables: runtime.appContext.hasResultTables,
            portalUrl: resolvePortalUrl('nakal', []),
          },
          { callId, requiresUserAction: runtime.appContext.captchaChallengePresent },
        );
      }

      case 'get_vault_records': {
        const query = typeof args.query === 'string' ? args.query : '';
        const includeTrashed = Boolean(args.includeTrashed);
        const matches = filterAndSortVaultRecords(runtime.vaultRecords, {
          query,
          includeTrash: includeTrashed,
          sortBy: 'newest',
        }).slice(0, 25);
        return okResult(
          toolName,
          `Found ${matches.length} saved Vault record(s)${query ? ` matching "${query}"` : ''}.`,
          {
            count: matches.length,
            records: matches.map((r) => ({
              id: r.id,
              title: r.title,
              recordType: r.recordType,
              village: r.village,
              khewatNumber: r.khewatNumber,
              khasraNumber: r.khasraNumber,
              isFavorite: r.isFavorite,
              folder: r.folder,
              trashed: r.trashedAtMillis != null,
            })),
          },
          { callId },
        );
      }

      case 'calculate_land_area': {
        const length = String(args.length ?? '');
        const width = String(args.width ?? '');
        const linearUnit = (args.linearUnit === 'm' || args.linearUnit === 'yd' ? args.linearUnit : 'ft') as LinearUnit;
        const bighaBasis = (
          args.bighaBasis === 'kacha_bigha' || args.bighaBasis === 'custom_bigha'
            ? args.bighaBasis
            : 'pucca_bigha'
        ) as BighaBasis;
        const result = calculatePlotShapesTotal(
          [
            {
              id: 'ai_rect',
              label: 'Plot',
              operation: 'add',
              mode: 'dimensions',
              lengthInput: length,
              widthInput: width,
              linearUnit,
              areaInput: '',
              areaUnit: 'sq_yd',
            },
          ],
          bighaBasis,
        );
        if (!result.valid) {
          return failResult(toolName, Object.values(result.errors).join(' ') || 'Invalid dimensions.', 'INVALID_INPUT', callId);
        }
        return okResult(
          toolName,
          `Plot ${length} × ${width} ${linearUnit} = ${result.convertedTotals.sq_yd.toFixed(2)} sq yd (${result.convertedTotals.marla.toFixed(2)} marla, ${result.convertedTotals.kanal.toFixed(3)} kanal).`,
          {
            kind: 'calculation_card',
            title: 'Plot Area Calculation',
            rows: [
              { label: 'Dimensions', value: `${length} × ${width} ${linearUnit}` },
              { label: 'Sq Yard (Gaj)', value: result.convertedTotals.sq_yd.toFixed(2) },
              { label: 'Sq Foot', value: result.convertedTotals.sq_ft.toFixed(2) },
              { label: 'Sq Metre', value: result.totalSqMeters.toFixed(2) },
              { label: 'Marla', value: result.convertedTotals.marla.toFixed(3) },
              { label: 'Kanal', value: result.convertedTotals.kanal.toFixed(4) },
              { label: 'Acre', value: result.convertedTotals.acre.toFixed(5) },
            ],
            note: result.disclaimer,
          },
          { callId },
        );
      }

      case 'estimate_stamp_duty': {
        const locality: LocalityType = args.locality === 'rural' ? 'rural' : 'urban';
        const category: BuyerCategory =
          args.category === 'female' || args.category === 'joint' ? args.category : 'male';
        const res = estimateStampDutyDetailed({
          propertyValueInput: typeof args.propertyValue === 'string' ? args.propertyValue : '',
          areaInput: typeof args.areaSqYd === 'string' ? args.areaSqYd : '',
          collectorRateInput: typeof args.collectorRate === 'string' ? args.collectorRate : '',
          locality,
          category,
          customDutyRateInput: typeof args.customDutyRate === 'string' ? args.customDutyRate : undefined,
        });
        if (!res.valid) {
          return failResult(
            toolName,
            Object.values(res.fieldErrors).join(' ') || 'Provide property value or area × collector rate.',
            'INVALID_INPUT',
            callId,
          );
        }
        return okResult(
          toolName,
          `Reference estimate (${locality}, ${category}): Duty ${formatInr(res.stampDuty)} (${res.dutyRatePercent}%) + Reg fee ${formatInr(res.registrationFee)} = ${formatInr(res.totalEstimatedCost)}.`,
          {
            kind: 'calculation_card',
            title: 'Haryana Stamp Duty Reference Estimate',
            rows: [
              { label: 'Effective Value', value: formatInr(res.assessedBasisValue) },
              { label: 'Applicable Rate', value: `${res.dutyRatePercent}% (${locality}/${category})` },
              { label: 'Stamp Duty', value: formatInr(res.stampDuty) },
              { label: 'Registration Fee', value: formatInr(res.registrationFee) },
              { label: 'Estimated Total', value: formatInr(res.totalEstimatedCost) },
            ],
            note: 'Unverified historical reference estimate only — confirm latest rates with the local Sub-Registrar before payment.',
          },
          { callId },
        );
      }

      case 'convert_land_units': {
        const value = String(args.value ?? '');
        const fromUnit = (typeof args.fromUnit === 'string' ? args.fromUnit : 'kanal') as LandUnit;
        const bighaBasis = (
          args.bighaBasis === 'kacha_bigha' || args.bighaBasis === 'custom_bigha'
            ? args.bighaBasis
            : 'pucca_bigha'
        ) as BighaBasis;
        const conv = convertLandArea(value, fromUnit, { bighaBasis });
        if (!conv.valid) {
          return failResult(toolName, conv.error || 'Invalid land conversion input.', 'INVALID_INPUT', callId);
        }
        return okResult(
          toolName,
          `${value} ${fromUnit} = ${conv.values.marla.toFixed(2)} marla, ${conv.values.kanal.toFixed(3)} kanal, ${conv.values.sq_yd.toFixed(2)} sq yd, ${conv.values.sq_m.toFixed(2)} sq m.`,
          {
            kind: 'calculation_card',
            title: 'Land Unit Conversion',
            rows: [
              { label: 'Input', value: `${value} ${fromUnit}` },
              { label: 'Acre', value: conv.values.acre.toFixed(5) },
              { label: 'Kanal', value: conv.values.kanal.toFixed(4) },
              { label: 'Marla', value: conv.values.marla.toFixed(3) },
              { label: 'Sq Yard (Gaj)', value: conv.values.sq_yd.toFixed(2) },
              { label: 'Sq Foot', value: conv.values.sq_ft.toFixed(2) },
              { label: 'Sq Metre', value: conv.values.sq_m.toFixed(2) },
              { label: 'Hectare', value: conv.values.hectare.toFixed(5) },
              { label: 'Bigha', value: conv.values.bigha.toFixed(4) },
            ],
            note: conv.basisAssumptionNote,
          },
          { callId },
        );
      }

      case 'calculate_recorded_share': {
        const res = calculateRecordedShare({
          totalAreaInput: String(args.totalArea ?? ''),
          areaUnit: (typeof args.areaUnit === 'string' ? args.areaUnit : 'kanal') as LandUnit,
          shareInput: String(args.shareFraction ?? ''),
          bighaBasis: (
            args.bighaBasis === 'kacha_bigha' || args.bighaBasis === 'custom_bigha'
              ? args.bighaBasis
              : 'pucca_bigha'
          ) as BighaBasis,
        });
        if (!res.valid) {
          return failResult(toolName, res.error || 'Invalid share inputs.', 'INVALID_INPUT', callId);
        }
        return okResult(
          toolName,
          res.formula,
          {
            kind: 'calculation_card',
            title: 'Recorded Share Area Calculation',
            rows: [
              { label: 'Total Area', value: `${res.totalAreaValue} ${res.areaUnit}` },
              { label: 'Share Fraction', value: `${res.shareFractionText} (${res.sharePercent.toFixed(4)}%)` },
              { label: 'Share Area', value: `${res.shareAreaValue} ${res.areaUnit}` },
              { label: 'In Kanal / Marla', value: `${res.shareKanal} kanal / ${res.shareMarla} marla` },
              { label: 'In Sq Yd / Sq M', value: `${res.shareSqYards} sq yd / ${res.shareSqMeters} sq m` },
            ],
            note: res.warnings.join(' ') || 'Deterministic math — verify source Nakal row values manually.',
          },
          { callId },
        );
      }

      case 'calculate_nakal_area_totals': {
        const rawRows = Array.isArray(args.rows) ? args.rows : [];
        const rows = rawRows
          .filter((r) => r && typeof r === 'object')
          .map((r) => {
            const obj = r as Record<string, unknown>;
            return {
              value: String(obj.value ?? ''),
              unit: String(obj.unit ?? ''),
              label: typeof obj.label === 'string' ? obj.label : undefined,
            };
          });
        const targetUnit = (typeof args.targetUnit === 'string' ? args.targetUnit : 'marla') as LandUnit;
        const total = calculateNakalAreaTotals(rows, targetUnit);
        return okResult(
          toolName,
          total.formula,
          {
            kind: 'calculation_card',
            title: 'Nakal Area Row Total',
            rows: [
              { label: 'Included Rows', value: String(total.includedRowCount) },
              { label: 'Skipped Rows', value: String(total.skippedRows.length) },
              { label: `Total (${total.targetUnit})`, value: String(total.totalAreaInTargetUnit) },
              { label: 'Total (sq m)', value: String(total.totalSqMeters) },
            ],
            note: total.warnings.join(' ') || 'Deterministic sum of verified input rows.',
            skippedRows: total.skippedRows,
          },
          { callId },
        );
      }

      case 'explain_current_screen': {
        const screen = runtime.appContext.currentScreen;
        const descriptions: Record<string, string> = {
          home: 'AI-first Homepage with hero banner, AI Assistant quick actions (Fetch, Read, Compare, Ask), Quick Access shortcuts, official source trust badge, real recent saved records, and quick-question composer.',
          portal: 'Web Portal embeds official jamabandi.nic.in services directly with desktop viewport and CAPTCHA guidance.',
          lookup: 'Smart Fetch loads ASP.NET forms with cascading dropdowns, manual CAPTCHA Paste button, live results table, and PDF export.',
          ai: 'AI Assistant provides grounded Q&A, Nakal Intelligence (Fetch, Read, Compare, Ask), allowlisted tools, and approval cards.',
          tools: 'Calculators provide offline Haryana Stamp Duty estimates, land unit conversion, and multi-shape plot measurement.',
          settings: 'Settings manages English/Hindi language, Light/Dark theme, session reset, and timer defaults.',
        };
        return okResult(toolName, descriptions[screen] ?? descriptions.ai, { screen }, { callId });
      }

      case 'get_guide_topic': {
        const topic = String(args.topic ?? '').trim().toLowerCase();
        const key = Object.keys(GLOSSARY_ENTRIES).find((k) => topic.includes(k) || k.includes(topic));
        if (!key) {
          return okResult(
            toolName,
            `Available glossary topics: ${Object.keys(GLOSSARY_ENTRIES).join(', ')}.`,
            { availableTopics: Object.keys(GLOSSARY_ENTRIES) },
            { callId },
          );
        }
        const entry = GLOSSARY_ENTRIES[key];
        return okResult(toolName, `${entry.title}: ${entry.meaning}`, entry, { callId });
      }

      case 'get_ai_preferences': {
        return okResult(
          toolName,
          `Persona: ${runtime.persona}, Memory: ${runtime.memoryEnabled ? 'On' : 'Off'} (${runtime.memoryItems.length} note(s)), Language: ${runtime.appContext.language.toUpperCase()}.`,
          {
            persona: runtime.persona,
            memoryEnabled: runtime.memoryEnabled,
            memoryCount: runtime.memoryItems.length,
            language: runtime.appContext.language,
          },
          { callId },
        );
      }

      case 'analyze_girdawari':
      case 'explain_mutation_entry':
      case 'answer_nakal_question': {
        const selected = runtime.vaultRecords.find((r) => r.id === runtime.selectedRecordId) ?? null;
        return okResult(
          toolName,
          selected
            ? `Loaded metadata for "${selected.title}" (${selected.village || 'village unspecified'}, Khewat ${selected.khewatNumber || 'N/A'}) for grounded explanation.`
            : 'No Vault record selected yet; answer strictly from the text provided by the user.',
          {
            selectedRecord: selected
              ? {
                  id: selected.id,
                  title: selected.title,
                  village: selected.village,
                  khewatNumber: selected.khewatNumber,
                  khasraNumber: selected.khasraNumber,
                  tableCount: selected.tables?.length ?? 0,
                }
              : null,
          },
          { callId },
        );
      }

      case 'navigate_to_screen': {
        const screen =
          args.screen === 'portal' ||
          args.screen === 'lookup' ||
          args.screen === 'ai' ||
          args.screen === 'tools' ||
          args.screen === 'settings'
            ? args.screen
            : 'ai';
        runtime.onNavigateTab(screen);
        return okResult(toolName, `Switched screen to ${screen}.`, { screen }, { callId });
      }

      case 'open_land_record_service': {
        const moduleId = asModuleId(args.moduleId, 'nakal');
        const destination = args.destination === 'portal' ? 'portal' : 'lookup';
        runtime.onOpenService(moduleId, destination);
        return okResult(
          toolName,
          `Opened "${moduleId}" in ${destination === 'portal' ? 'Web Portal' : 'Smart Fetch'}.`,
          { moduleId, destination },
          { callId },
        );
      }

      case 'open_vault_record': {
        const recordId = String(args.recordId ?? '');
        const found = runtime.vaultRecords.find((r) => r.id === recordId);
        if (!found) return failResult(toolName, 'Vault record not found.', 'NOT_FOUND', callId);
        runtime.onSelectVaultRecord(recordId);
        return okResult(toolName, `Selected Vault record "${found.title}".`, { recordId, title: found.title }, { callId });
      }

      case 'open_retrieved_nakal': {
        if (!runtime.appContext.hasResultTables) {
          return failResult(toolName, 'No live Nakal result is currently loaded in Smart Fetch.', 'NO_RESULT', callId);
        }
        runtime.onNavigateTab('lookup');
        return okResult(toolName, 'Opened Smart Fetch to view the retrieved Nakal result.', undefined, { callId });
      }

      case 'prepare_portal_lookup': {
        const moduleId = asModuleId(args.moduleId, 'nakal');
        runtime.onOpenService(moduleId, 'lookup');
        return okResult(
          toolName,
          `Prepared "${moduleId}" lookup screen. User must review fields and enter CAPTCHA manually.`,
          { moduleId },
          { callId, requiresUserAction: true },
        );
      }

      case 'prepare_nakal_search': {
        runtime.onOpenService('nakal', 'lookup');
        return okResult(
          toolName,
          'Opened Jamabandi Nakal lookup with your criteria summary. Select exact dropdown values and enter CAPTCHA manually to search.',
          { criteria: args },
          { callId, requiresUserAction: true },
        );
      }

      case 'select_portal_option': {
        const fieldName = String(args.fieldName ?? '');
        const optionValue = String(args.optionValue ?? '');
        const field = runtime.lookupPage?.selectFields.find((s) => s.name === fieldName);
        if (!field) {
          return failResult(toolName, `Field "${fieldName}" is not present on the current form.`, 'FIELD_NOT_FOUND', callId);
        }
        const match = field.options.find((o) => o.value === optionValue);
        if (!match) {
          return failResult(
            toolName,
            `Option "${optionValue}" does not exist in "${field.label || fieldName}".`,
            'INVALID_OPTION',
            callId,
          );
        }
        runtime.onSelectDropdownOption(field, match.value);
        return okResult(
          toolName,
          `Selected "${match.label}" in "${field.label || fieldName}".`,
          { fieldName, optionValue: match.value, optionLabel: match.label },
          { callId },
        );
      }

      case 'request_captcha_from_user': {
        runtime.onNavigateTab('lookup');
        const reason =
          typeof args.reason === 'string' && args.reason.trim()
            ? args.reason.trim()
            : 'Please read and enter the official CAPTCHA text manually in Smart Fetch (or use Paste if copied).';
        runtime.onNotify(reason);
        return okResult(toolName, reason, { requiresManualCaptcha: true }, { callId, requiresUserAction: true });
      }

      case 'set_app_language': {
        const lang: AppLanguage = args.language === 'hi' ? 'hi' : 'en';
        runtime.onSetLanguage(lang);
        return okResult(toolName, `Switched language to ${lang === 'hi' ? 'Hindi' : 'English'}.`, { language: lang }, { callId });
      }

      case 'set_theme': {
        const theme = args.theme === 'dark' ? 'dark' : 'light';
        runtime.onSetTheme(theme);
        return okResult(toolName, `Switched theme to ${theme}.`, { theme }, { callId });
      }

      case 'run_portal_diagnostics': {
        const moduleId = asModuleId(args.moduleId, runtime.appContext.activeModuleId);
        const ok = await runtime.onRunDiagnostics(moduleId);
        return ok
          ? okResult(toolName, `Ran backend diagnostics for "${moduleId}".`, { moduleId }, { callId })
          : failResult(toolName, 'Diagnostics could not complete.', 'DIAGNOSTICS_FAILED', callId);
      }

      case 'refresh_portal_page': {
        const moduleId = asModuleId(args.moduleId, runtime.appContext.activeModuleId);
        const ok = await runtime.onRefreshPortalPage(moduleId);
        return ok
          ? okResult(toolName, `Refreshed "${moduleId}" in Smart Fetch.`, { moduleId }, { callId })
          : failResult(toolName, 'Refresh did not succeed — portal may be unreachable or blocked.', 'PORTAL_UNREACHABLE', callId);
      }

      case 'save_current_result_to_vault': {
        const customTitle = typeof args.title === 'string' ? args.title : undefined;
        const ok = runtime.onExportCurrentResultPdf(customTitle);
        return ok
          ? okResult(toolName, 'Exported current Smart Fetch result table as PDF.', { title: customTitle ?? null }, { callId })
          : failResult(toolName, 'No live result tables are available to export right now.', 'NO_RESULT', callId);
      }

      case 'update_vault_record': {
        const recordId = String(args.recordId ?? '');
        const found = runtime.vaultRecords.find((r) => r.id === recordId);
        if (!found) return failResult(toolName, 'Vault record not found.', 'NOT_FOUND', callId);
        let next = runtime.vaultRecords;
        if (typeof args.newTitle === 'string' && args.newTitle.trim()) {
          next = renameVaultRecord(next, recordId, args.newTitle.trim());
        }
        if (typeof args.folder === 'string' && args.folder.trim()) {
          next = moveVaultRecords(next, [recordId], args.folder.trim());
        }
        if (args.toggleFavorite) {
          next = toggleVaultFavorite(next, recordId);
        }
        runtime.onUpdateVaultRecords(next);
        return okResult(toolName, `Updated Vault record "${found.title}".`, { recordId }, { callId });
      }

      case 'compare_jamabandi_records': {
        const recA = runtime.vaultRecords.find((r) => r.id === String(args.recordAId ?? ''));
        const recB = runtime.vaultRecords.find((r) => r.id === String(args.recordBId ?? ''));
        if (!recA || !recB) {
          return failResult(toolName, 'Both Vault record IDs must exist to compare.', 'NOT_FOUND', callId);
        }
        const comparison = compareJamabandiRecords(recA, recB);
        return okResult(toolName, comparison.summary, { kind: 'comparison_card', comparison }, { callId });
      }

      case 'update_ai_preferences': {
        const persona = args.persona as AiPersonaId | undefined;
        if (persona) {
          runtime.onSetPersona(persona);
          return okResult(toolName, `Updated AI persona to "${persona}".`, { persona }, { callId });
        }
        return okResult(toolName, 'No preference changes specified.', undefined, { callId });
      }

      case 'resync_portal_session': {
        const ok = await runtime.onResyncSession();
        return ok
          ? okResult(toolName, 'Reset and resynced isolated portal session.', undefined, { callId })
          : failResult(toolName, 'Session resync failed — portal may be unreachable.', 'RESYNC_FAILED', callId);
      }

      case 'submit_portal_lookup': {
        runtime.onNavigateTab('lookup');
        return okResult(
          toolName,
          'Opened Smart Fetch for final review. Please enter the live CAPTCHA and press Search yourself.',
          { summary: typeof args.summary === 'string' ? args.summary : null },
          { callId, requiresUserAction: true },
        );
      }

      case 'fetch_jamabandi_nakal': {
        runtime.onOpenService('nakal', 'lookup');
        return okResult(
          toolName,
          'Opened official Jamabandi Nakal lookup. Confirm your District/Tehsil/Village selection and enter CAPTCHA manually to fetch.',
          { requested: args },
          { callId, requiresUserAction: true },
        );
      }

      case 'trash_vault_record': {
        const recordId = String(args.recordId ?? '');
        if (!runtime.vaultRecords.some((r) => r.id === recordId)) {
          return failResult(toolName, 'Vault record not found.', 'NOT_FOUND', callId);
        }
        runtime.onUpdateVaultRecords(trashVaultRecords(runtime.vaultRecords, [recordId]));
        return okResult(toolName, 'Moved Vault record to Trash (recoverable).', { recordId }, { callId });
      }

      case 'restore_vault_record': {
        const recordId = String(args.recordId ?? '');
        if (!runtime.vaultRecords.some((r) => r.id === recordId)) {
          return failResult(toolName, 'Vault record not found.', 'NOT_FOUND', callId);
        }
        runtime.onUpdateVaultRecords(restoreVaultRecords(runtime.vaultRecords, [recordId]));
        return okResult(toolName, 'Restored Vault record from Trash.', { recordId }, { callId });
      }

      default:
        return failResult(
          toolName,
          `Tool "${toolName}" is not allowlisted and was blocked.`,
          'TOOL_NOT_ALLOWED',
          callId,
        );
    }
  } catch (err) {
    return failResult(
      toolName,
      err instanceof Error ? err.message : 'Unexpected tool execution error.',
      'TOOL_ERROR',
      callId,
    );
  }
}
