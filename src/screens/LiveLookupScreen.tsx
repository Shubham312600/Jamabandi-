import { useRef, useState } from 'react';
import {
  AlertCircle,
  ArrowLeftRight,
  BarChart3,
  Calendar,
  CheckCircle2,
  ChevronDown,
  ChevronRight,
  ChevronUp,
  ClipboardPaste,
  Copy,
  Download,
  ExternalLink,
  FileSpreadsheet,
  FileText,
  FileUp,
  FolderOpen,
  Globe,
  Hash,
  Home,
  Keyboard,
  Landmark,
  Layers,
  LayoutGrid,
  MapPin,
  RefreshCw,
  Scale,
  Search,
  Share2,
  Shield,
  ShieldCheck,
  Sprout,
  Timer,
  Trash2,
  Zap,
} from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import { PORTAL_MODULES } from '../data/catalog.ts';
import { ResilienceBanner } from '../components/ResilienceBanner.tsx';
import { SmartFetchErrorPanel } from '../components/SmartFetchErrorPanel.tsx';
import type {
  CaptchaTokenState,
  DiagnosticStageName,
  FetchMode,
  FormRadioGroup,
  FormRadioOption,
  FormSelectField,
  FormSubmitButton,
  ImportedDocumentResult,
  NativePortalPage,
  PlotPreset,
  PortalDiagnosticsReport,
  PortalErrorCode,
  PortalSectionId,
  ResilienceMeta,
  RetryQueueItem,
  SessionStatus,
} from '../shared/types.ts';
import { formatCountdownMmSs } from '../utils/calculator.ts';
import { shouldDisableSelectField } from '../utils/resilience.ts';
import {
  hasSelectableDropdownOptions,
  isKhasraOrRecordSelectField,
} from '../utils/aspNetForm.ts';

interface LiveLookupScreenProps {
  strings: AppStrings;
  sectionId: PortalSectionId;
  targetUrl: string;
  fetchMode: FetchMode;
  backendReachable: boolean | null;
  sessionStatus: SessionStatus;
  lastLiveSuccessAtMillis: number | null;
  page: NativePortalPage | null;
  selectValues: Record<string, string>;
  radioValues: Record<string, string>;
  textValues: Record<string, string>;
  isLoading: boolean;
  isPostingBack: boolean;
  errorMessage: string | null;
  errorCode: PortalErrorCode | null;
  errorStage: DiagnosticStageName | null;
  diagnosticsReport: PortalDiagnosticsReport | null;
  isRunningDiagnostics: boolean;
  importedDoc: ImportedDocumentResult | null;
  importError: string | null;
  resilience: ResilienceMeta | null;
  retryItem: RetryQueueItem | null;
  retryCountdownSeconds: number | null;
  tokenState: CaptchaTokenState;
  syncTokenTimerSeconds: number;
  syncTokenRemainingSeconds: number | null;
  wideTableView: boolean;
  presets: PlotPreset[];
  onSelectFetchMode: (mode: FetchMode) => void;
  onSelectModule: (id: PortalSectionId) => void;
  onReloadPage: () => void;
  onResyncApi: () => void;
  onRunDiagnostics: () => void;
  onImportFile: (file: File) => void;
  onClearImport: () => void;
  onExportImportedPdf: () => void;
  onExportImportedDocx?: () => void;
  onExportImportedXlsx?: () => void;
  onShareImportedDoc?: (format: 'pdf' | 'docx' | 'xlsx') => void;
  onQueueAutoRetry: () => void;
  onRetryQueueNow: () => void;
  onToggleRetryPause: () => void;
  onCancelRetryQueue: () => void;
  onSelectDropdownChange: (field: FormSelectField, newValue: string) => void;
  onSelectRadioChange: (group: FormRadioGroup, opt: FormRadioOption) => void;
  onTextChange: (fieldName: string, value: string) => void;
  onRefreshCaptcha: () => void;
  onResetSessionToken: () => void;
  onSubmitForm: (button: FormSubmitButton) => void;
  onExportPdf: () => void;
  onExportDocx?: () => void;
  onExportXlsx?: () => void;
  onShareRecord?: (format: 'pdf' | 'docx' | 'xlsx') => void;
  onSavePdfToDrive?: () => void;
  isSavingToDrive?: boolean;
  onOpenInWebPortal: (url: string, section: PortalSectionId) => void;
  onApplyPreset: (preset: PlotPreset) => void;
  onOpenTimerSettings: () => void;
}

export function LiveLookupScreen({
  strings,
  sectionId,
  targetUrl,
  fetchMode,
  backendReachable,
  sessionStatus,
  lastLiveSuccessAtMillis,
  page,
  selectValues,
  radioValues,
  textValues,
  isLoading,
  isPostingBack,
  errorMessage,
  errorCode,
  errorStage,
  diagnosticsReport,
  isRunningDiagnostics,
  importedDoc,
  importError,
  resilience,
  retryItem,
  retryCountdownSeconds,
  tokenState,
  syncTokenTimerSeconds,
  syncTokenRemainingSeconds,
  wideTableView,
  presets,
  onSelectFetchMode,
  onSelectModule,
  onReloadPage,
  onResyncApi,
  onRunDiagnostics,
  onImportFile,
  onClearImport,
  onExportImportedPdf,
  onExportImportedDocx,
  onExportImportedXlsx,
  onShareImportedDoc,
  onQueueAutoRetry,
  onRetryQueueNow,
  onToggleRetryPause,
  onCancelRetryQueue,
  onSelectDropdownChange,
  onSelectRadioChange,
  onTextChange,
  onRefreshCaptcha,
  onResetSessionToken,
  onSubmitForm,
  onExportPdf,
  onExportDocx,
  onExportXlsx,
  onShareRecord,
  onSavePdfToDrive,
  isSavingToDrive = false,
  onOpenInWebPortal,
  onApplyPreset,
  onOpenTimerSettings,
}: LiveLookupScreenProps) {
  const filterScopeKey = `${sectionId}::${page?.currentUrl ?? ''}`;
  const [filterState, setFilterState] = useState<{ scope: string; text: string }>({
    scope: filterScopeKey,
    text: '',
  });
  const tableFilter = filterState.scope === filterScopeKey ? filterState.text : '';
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [sessionDetailsOpen, setSessionDetailsOpen] = useState(false);
  const [captchaPasteNote, setCaptchaPasteNote] = useState<string | null>(null);

  const handlePasteCaptcha = async (fieldName: string) => {
    setCaptchaPasteNote(null);
    if (!navigator.clipboard || typeof navigator.clipboard.readText !== 'function') {
      setCaptchaPasteNote(strings.lookupCaptchaPasteDenied);
      return;
    }
    try {
      const raw = await navigator.clipboard.readText();
      const cleaned = raw.replace(/\s+/g, '').trim();
      if (!cleaned) {
        setCaptchaPasteNote(strings.lookupCaptchaPasteEmpty);
        return;
      }
      onTextChange(fieldName, cleaned);
    } catch {
      setCaptchaPasteNote(strings.lookupCaptchaPasteDenied);
    }
  };

  const isSnapshotMode =
    resilience?.source === 'stale_cache' || resilience?.source === 'browser_cache';
  const nativeModules = PORTAL_MODULES.filter((m) => m.supportsNativeFetcher);
  const nonCaptchaTextFields = page?.textFields.filter((f) => !f.isCaptchaField) ?? [];
  const captchaFields = page?.textFields.filter((f) => f.isCaptchaField) ?? [];
  const triggerFilePicker = () => fileInputRef.current?.click();
  const modeOptions: Array<{ id: FetchMode; shortLabel: string; label: string; desc: string }> = [
    { id: 'official_portal', shortLabel: 'Official Portal', label: strings.fetchModeOfficial, desc: strings.fetchModeOfficialDesc },
    { id: 'browser_assisted', shortLabel: 'Local Import', label: strings.fetchModeAssisted, desc: strings.fetchModeAssistedDesc },
    { id: 'backend_integration', shortLabel: 'Backend Fetch', label: strings.fetchModeBackend, desc: strings.fetchModeBackendDesc },
  ];

  // Truthful unified connection state (never show Connected unless confirmed live without errors)
  const connStatus: {
    tone: 'connected' | 'pending' | 'error' | 'neutral';
    badge: string;
    headline: string;
    explanation: string;
  } = (() => {
    if (isLoading || isPostingBack) {
      return {
        tone: 'pending',
        badge: 'Connecting',
        headline: isLoading ? strings.lookupLoadingPage : strings.lookupPostBackProgress,
        explanation: page?.pageTitle || 'Communicating with jamabandi.nic.in…',
      };
    }
    if (errorMessage) {
      return {
        tone: 'error',
        badge: 'Unavailable',
        headline: isSnapshotMode
          ? 'Showing cached data — portal unreachable'
          : 'Could not reach Jamabandi portal',
        explanation: errorMessage,
      };
    }
    if (isSnapshotMode) {
      return {
        tone: 'neutral',
        badge: 'Cached',
        headline: page?.pageTitle || 'Cached snapshot',
        explanation: 'Reconnect to jamabandi.nic.in for live options and CAPTCHA.',
      };
    }
    if (page && tokenState.hasActiveSessionCookie) {
      return {
        tone: 'connected',
        badge: 'Connected',
        headline: page.pageTitle || 'Connected to Jamabandi Portal',
        explanation: 'Live official session active on jamabandi.nic.in.',
      };
    }
    return {
      tone: 'neutral',
      badge: 'Not checked',
      headline: page?.pageTitle || 'Jamabandi Portal',
      explanation: 'Open or refresh to verify live connection with jamabandi.nic.in.',
    };
  })();

  const toneBadgeClasses =
    connStatus.tone === 'connected'
      ? 'border-[#35C98A]/45 bg-[#35C98A]/15 text-[#157A52] dark:text-[#35C98A]'
      : connStatus.tone === 'pending'
        ? 'border-[#F2B84B]/45 bg-[#F2B84B]/15 text-[#9A6500] dark:text-[#F2B84B]'
        : connStatus.tone === 'error'
          ? 'border-[#F16B70]/45 bg-[#F16B70]/15 text-[#B3261E] dark:text-[#F16B70]'
          : 'border-[var(--color-outline)] bg-[var(--color-surface-variant)] text-[var(--color-on-surface-variant)]';

  const getModuleIcon = (id: PortalSectionId) => {
    switch (id) {
      case 'nakal':
        return FileText;
      case 'nakal_verify':
        return CheckCircle2;
      case 'girdawari':
        return Sprout;
      case 'mutation':
        return ArrowLeftRight;
      case 'court_cases':
        return Scale;
      case 'deed':
        return FolderOpen;
      case 'appointment_slots':
        return Calendar;
      case 'collector_rates':
        return Landmark;
      default:
        return FileText;
    }
  };

  return (
    <div
      className={`mx-auto space-y-4 px-4 py-5 pb-24 md:pb-10 ${
        wideTableView ? 'max-w-7xl' : 'max-w-4xl'
      }`}
    >
      {/* Vivid Gradient Hero Header Banner matching redesign */}
      <div className="relative overflow-hidden rounded-[22px] border border-[#4BE8E4]/30 bg-gradient-to-r from-[#063C82] via-[#0B5AA8] to-[#0E94A8] p-4 shadow-md sm:p-5">
        {/* Subtle Haryana civic outline accent */}
        <svg
          aria-hidden="true"
          viewBox="0 0 120 96"
          className="pointer-events-none absolute right-2 top-1/2 hidden h-24 w-28 -translate-y-1/2 opacity-30 sm:block"
        >
          <path
            d="M48 8 L72 14 L84 30 L96 46 L88 68 L70 86 L48 78 L26 64 L18 42 L34 24 Z"
            fill="rgba(75,232,228,0.12)"
            stroke="#4BE8E4"
            strokeWidth="1.8"
            strokeLinejoin="round"
          />
          <line x1="34" y1="36" x2="84" y2="42" stroke="#4BE8E4" strokeOpacity="0.45" strokeWidth="1" />
          <line x1="54" y1="18" x2="66" y2="76" stroke="#4BE8E4" strokeOpacity="0.45" strokeWidth="1" />
        </svg>

        <div className="relative flex items-center justify-between gap-2.5 sm:gap-3">
          <div className="flex min-w-0 items-center gap-2.5 sm:gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full border-2 border-[#4BE8E4]/75 bg-[#4BE8E4]/20 text-white shadow-inner sm:h-12 sm:w-12">
              <Zap className="h-5 w-5 sm:h-6 sm:w-6" aria-hidden="true" />
            </div>
            <div className="min-w-0">
              <h1 className="font-display text-[15px] font-bold leading-tight text-white sm:truncate sm:text-2xl">
                {strings.lookupTitle}
              </h1>
              <p className="line-clamp-2 text-[11px] leading-snug text-[#D8EBFA] sm:text-sm">
                {strings.lookupSubtitle}
              </p>
            </div>
          </div>

          <div className="flex shrink-0 items-center gap-1.5 sm:gap-2">
            <button
              type="button"
              data-testid="lookup-reload-btn"
              onClick={onReloadPage}
              disabled={isLoading}
              aria-label={strings.retryConnection}
              title={strings.retryConnection}
              className="inline-flex h-9 w-9 items-center justify-center rounded-full border border-white/25 bg-white/15 text-white transition-colors hover:bg-white/25 disabled:opacity-75 sm:h-10 sm:w-10"
            >
              <RefreshCw className={`h-4 w-4 ${isLoading ? 'animate-spin' : ''}`} />
            </button>
            <button
              type="button"
              onClick={() => onOpenInWebPortal(page?.currentUrl || targetUrl, sectionId)}
              aria-label={strings.lookupOpenWebViewCta}
              title={strings.lookupOpenWebViewCta}
              className="inline-flex h-9 w-9 items-center justify-center rounded-full border border-[#4BE8E4]/45 bg-white/15 text-[#4BE8E4] transition-colors hover:bg-white/25 sm:h-10 sm:w-10"
            >
              <ExternalLink className="h-4 w-4" />
            </button>
          </div>
        </div>
      </div>

      {/* Hidden Local Import File Input */}
      <input
        ref={fileInputRef}
        type="file"
        accept=".html,.htm,.csv,.txt"
        data-testid="lookup-import-file-input"
        className="hidden"
        onChange={(e) => {
          const file = e.target.files?.[0];
          if (file) onImportFile(file);
          e.currentTarget.value = '';
        }}
      />

      {/* 3 Fetch Modes Equal-Width Cards matching redesign */}
      <div
        role="group"
        aria-label="Fetch mode"
        className="grid grid-cols-3 gap-2.5"
      >
        {modeOptions.map((opt) => {
          const active = opt.id === fetchMode;
          const Icon =
            opt.id === 'official_portal'
              ? Globe
              : opt.id === 'browser_assisted'
                ? FileUp
                : Layers;
          return (
            <button
              key={opt.id}
              type="button"
              data-testid={`fetch-mode-${opt.id}`}
              aria-pressed={active}
              title={opt.desc}
              onClick={() => onSelectFetchMode(opt.id)}
              className={`flex min-h-[58px] flex-col items-center justify-center gap-1 rounded-2xl px-2 py-2.5 text-center text-[11px] font-semibold leading-tight transition-all sm:min-h-[54px] sm:text-xs ${
                active
                  ? 'bg-gradient-to-r from-[#064789] to-[#0E9AB8] text-white shadow-md'
                  : 'border border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface)] shadow-sm hover:bg-[var(--color-surface-variant)]'
              }`}
            >
              <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{opt.shortLabel}</span>
            </button>
          );
        })}
      </div>

      {/* Mode A: Official Web Portal */}
      {fetchMode === 'official_portal' && (
        <section
          data-testid="mode-official-portal-card"
          className="space-y-3 rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5"
        >
          <h2 className="font-display text-base font-bold text-[var(--color-primary)]">
            {strings.modeAInstructionsTitle}
          </h2>
          <p className="text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
            {strings.modeAInstructionsBody}
          </p>
          <div className="flex flex-wrap gap-2.5">
            <a
              href={targetUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--color-primary)] px-4 py-2 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95"
            >
              <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.actionOpenOfficialPortal}</span>
            </a>
            <button
              type="button"
              onClick={() => onOpenInWebPortal(targetUrl, sectionId)}
              className="inline-flex items-center gap-1.5 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-4 py-2 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
            >
              <span>{strings.lookupOpenWebViewCta}</span>
            </button>
          </div>
        </section>
      )}

      {/* Mode B: Browser-Assisted Local Import */}
      {fetchMode === 'browser_assisted' && (
        <section
          data-testid="mode-browser-assisted-card"
          className="space-y-4 rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5"
        >
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div className="space-y-1">
              <h2 className="font-display text-base font-bold text-[var(--color-primary)]">
                {strings.modeBTitle}
              </h2>
              <p className="text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
                {strings.modeBBody}
              </p>
              <p className="text-[11px] font-medium text-[var(--color-secondary)]">
                {strings.modeBSupportedFormats}
              </p>
            </div>
            <button
              type="button"
              data-testid="mode-b-choose-file-btn"
              onClick={triggerFilePicker}
              className="inline-flex shrink-0 items-center gap-1.5 rounded-xl bg-[var(--color-primary)] px-4 py-2 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95"
            >
              <FileUp className="h-4 w-4" aria-hidden="true" />
              <span>{strings.modeBChooseFileBtn}</span>
            </button>
          </div>

          {importError && (
            <div
              data-testid="mode-b-import-error"
              className="flex items-start gap-2 rounded-xl border border-[var(--color-error)]/40 bg-[var(--color-error-container)] p-3 text-xs text-[var(--color-on-error-container)]"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{importError}</span>
            </div>
          )}

          {importedDoc && (
            <div data-testid="mode-b-imported-result" className="space-y-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h3 className="font-display text-sm font-bold text-[var(--color-on-surface)]">
                    {importedDoc.title}
                  </h3>
                  <p className="text-[11px] text-[var(--color-on-surface-variant)]">
                    {strings.modeBImportedLabel}: {importedDoc.fileName} ({importedDoc.fileType.toUpperCase()},{' '}
                    {Math.max(1, Math.round(importedDoc.fileSizeBytes / 1024))} KB)
                  </p>
                </div>
                <div className="flex flex-wrap gap-2">
                  {importedDoc.tables.length > 0 && (
                    <>
                      <button
                        type="button"
                        onClick={onExportImportedPdf}
                        className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--color-primary)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-primary)]"
                      >
                        <Download className="h-3.5 w-3.5" aria-hidden="true" />
                        <span>{strings.lookupExportPdfCta}</span>
                      </button>
                      {onExportImportedDocx && (
                        <button
                          type="button"
                          onClick={onExportImportedDocx}
                          className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)]"
                        >
                          <FileText className="h-3.5 w-3.5" aria-hidden="true" />
                          <span>DOCX</span>
                        </button>
                      )}
                      {onExportImportedXlsx && (
                        <button
                          type="button"
                          onClick={onExportImportedXlsx}
                          className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)]"
                        >
                          <FileSpreadsheet className="h-3.5 w-3.5" aria-hidden="true" />
                          <span>Excel</span>
                        </button>
                      )}
                      {onShareImportedDoc && (
                        <button
                          type="button"
                          onClick={() => onShareImportedDoc('docx')}
                          className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)]"
                        >
                          <Share2 className="h-3.5 w-3.5" aria-hidden="true" />
                          <span>Share</span>
                        </button>
                      )}
                    </>
                  )}
                  <button
                    type="button"
                    onClick={onClearImport}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)]"
                  >
                    <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>{strings.modeBClearImport}</span>
                  </button>
                </div>
              </div>

              {importedDoc.warnings.map((w, idx) => (
                <p key={idx} className="text-xs font-medium text-[var(--color-secondary)]">
                  {w}
                </p>
              ))}

              {importedDoc.tables.length > 0 ? (
                <div className="space-y-3">
                  {importedDoc.tables.map((tbl, tIdx) => (
                    <div
                      key={tIdx}
                      className="overflow-hidden rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)]"
                    >
                      <div className="border-b border-[var(--color-outline)] bg-[var(--color-surface-variant)]/50 px-3 py-2 text-xs font-bold text-[var(--color-primary)]">
                        {tbl.title}
                      </div>
                      <div className="overflow-x-auto">
                        <table className="w-full border-collapse text-left text-xs">
                          <thead>
                            <tr className="bg-[var(--color-primary-container)] text-[var(--color-on-primary-container)]">
                              {tbl.headers.map((h, hIdx) => (
                                <th key={hIdx} className="border-b border-[var(--color-outline)] px-3 py-2 font-bold">
                                  {h}
                                </th>
                              ))}
                            </tr>
                          </thead>
                          <tbody>
                            {tbl.rows.map((row, rIdx) => (
                              <tr
                                key={rIdx}
                                className={
                                  rIdx % 2 === 1 ? 'bg-[var(--color-background)]' : 'bg-[var(--color-surface)]'
                                }
                              >
                                {tbl.headers.map((_, cIdx) => (
                                  <td
                                    key={cIdx}
                                    className="tabular-nums border-b border-[var(--color-outline-variant)] px-3 py-2 text-[var(--color-on-surface)]"
                                  >
                                    {row[cIdx] || '-'}
                                  </td>
                                ))}
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    </div>
                  ))}
                </div>
              ) : (
                <div className="space-y-1">
                  <p className="text-[11px] font-semibold uppercase tracking-wide text-[var(--color-on-surface-variant)]">
                    {strings.modeBPreviewTitle}
                  </p>
                  <pre className="max-h-60 overflow-auto whitespace-pre-wrap rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] p-3 text-xs text-[var(--color-on-surface)]">
                    {importedDoc.textPreview}
                  </pre>
                </div>
              )}
            </div>
          )}
        </section>
      )}

      {/* Horizontal Module Selector Icon Tiles matching redesign */}
      <div className="space-y-2.5">
        <div className="flex items-center gap-2 text-sm font-bold text-[var(--color-on-surface)]">
          <LayoutGrid className="h-4 w-4 text-[var(--color-primary)]" aria-hidden="true" />
          <span>{strings.lookupSwitchServiceHint}</span>
        </div>
        <div className="no-scrollbar flex gap-2 overflow-x-auto pb-1 sm:gap-2.5">
          {nativeModules.map((mod) => {
            const label = strings.services[mod.id as Exclude<PortalSectionId, 'home'>].title;
            const active = mod.id === sectionId;
            const ModIcon = getModuleIcon(mod.id);
            return (
              <button
                key={mod.id}
                type="button"
                data-testid={`lookup-module-${mod.id}`}
                onClick={() => onSelectModule(mod.id)}
                className={`flex min-h-[78px] w-[84px] shrink-0 flex-col items-center justify-center gap-1.5 rounded-2xl border px-1.5 py-2 text-center transition-all sm:min-h-[82px] sm:w-[120px] sm:px-2.5 sm:py-2.5 ${
                  active
                    ? 'border-[1.5px] border-[#1683D8] bg-[#EAF3FE] text-[#063B83] shadow-sm dark:border-[#20C7C2] dark:bg-[#14385A] dark:text-white'
                    : 'border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface-variant)] shadow-sm hover:bg-[var(--color-surface-variant)]'
                }`}
              >
                <ModIcon
                  className={`h-5 w-5 shrink-0 ${active ? 'text-[#063B83] dark:text-[#20C7C2]' : ''}`}
                  aria-hidden="true"
                />
                <span className={`line-clamp-2 text-[10.5px] leading-tight sm:text-[11px] ${active ? 'font-bold' : 'font-medium'}`}>
                  {label}
                </span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Plot Preset Quick Fill Strip */}
      {presets.length > 0 && (
        <div className="no-scrollbar flex items-center gap-2 overflow-x-auto rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-2">
          <span className="shrink-0 text-xs font-medium text-[var(--color-on-surface-variant)]">
            {strings.copyToPasteHint}
          </span>
          {presets.map((preset) => {
            const token = preset.khasraNumber || preset.khewatNumber || preset.village || preset.ownerName;
            return (
              <button
                key={preset.id}
                type="button"
                onClick={() => onApplyPreset(preset)}
                className="inline-flex shrink-0 items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-2.5 py-1 text-xs font-medium text-[var(--color-on-surface)] hover:border-[var(--color-primary)]"
              >
                <Copy className="h-3 w-3 text-[var(--color-primary)]" />
                <span>
                  {preset.label}: {token}
                </span>
              </button>
            );
          })}
        </div>
      )}

      {/* Single Unified Truthful Connection Status Card matching redesign */}
      <section
        data-testid="lookup-connection-status-card"
        className="space-y-2 rounded-[20px] border border-[var(--color-outline)]/75 bg-[var(--color-surface)] p-4 shadow-sm"
      >
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2.5">
            {connStatus.tone === 'error' ? (
              <AlertCircle
                className="h-5 w-5 shrink-0 text-[#B3261E] dark:text-[#F16B70]"
                aria-hidden="true"
              />
            ) : connStatus.tone === 'connected' ? (
              <CheckCircle2
                className="h-5 w-5 shrink-0 text-[#157A52] dark:text-[#35C98A]"
                aria-hidden="true"
              />
            ) : (
              <Shield
                className={`h-5 w-5 shrink-0 ${
                  connStatus.tone === 'pending'
                    ? 'text-[#B37400] dark:text-[#F2B84B]'
                    : 'text-[var(--color-on-surface-variant)]'
                }`}
                aria-hidden="true"
              />
            )}
            <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
              Portal connection
            </h2>
          </div>
          <span
            className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[11px] font-bold ${toneBadgeClasses}`}
          >
            <span className="h-1.5 w-1.5 rounded-full bg-current" aria-hidden="true" />
            <span>{connStatus.badge}</span>
          </span>
        </div>

        <div className="flex items-center gap-2.5">
          <Shield className="h-4 w-4 shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
          <p className="truncate text-sm font-semibold text-[var(--color-on-surface)]">
            {connStatus.headline}
          </p>
        </div>

        <button
          type="button"
          aria-expanded={sessionDetailsOpen}
          onClick={() => setSessionDetailsOpen((prev) => !prev)}
          className="flex w-full items-center justify-between gap-2 text-left text-xs text-[var(--color-on-surface-variant)] hover:text-[var(--color-on-surface)]"
        >
          <span className="flex min-w-0 items-center gap-2.5 truncate">
            <span className="ml-1.5 h-1.5 w-1.5 shrink-0 rounded-full bg-current opacity-65" aria-hidden="true" />
            <span className="truncate">{connStatus.explanation}</span>
          </span>
          <span className="inline-flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-[var(--color-surface-variant)]">
            {sessionDetailsOpen ? (
              <ChevronUp className="h-4 w-4" aria-hidden="true" />
            ) : (
              <ChevronDown className="h-4 w-4" aria-hidden="true" />
            )}
          </span>
        </button>

        {sessionDetailsOpen && (
          <div className="space-y-2.5 border-t border-[var(--color-outline-variant)] pt-2.5">
            <div className="tabular-nums flex flex-wrap items-center gap-x-3 gap-y-1 text-[11px] text-[var(--color-on-surface-variant)]">
              <span className="inline-flex items-center gap-1">
                <ShieldCheck className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                <span>
                  {tokenState.hasActiveSessionCookie && !errorMessage
                    ? strings.sessionCookieActiveLabel
                    : strings.sessionCookieNoneLabel}
                </span>
              </span>
              {sectionId === 'nakal' && (
                <span data-testid="lookup-priority-badge" className="font-semibold text-[var(--color-primary)]">
                  {strings.priorityFastestBadge}
                </span>
              )}
              {page && page.fetchDurationMs > 0 && (
                <span>{(page.fetchDurationMs / 1000).toFixed(2)}s</span>
              )}
              <button
                type="button"
                data-testid="lookup-timer-badge"
                onClick={onOpenTimerSettings}
                className="inline-flex items-center gap-1 font-semibold underline decoration-dotted underline-offset-2 hover:opacity-80"
              >
                <Timer className="h-3 w-3" />
                {syncTokenTimerSeconds > 0 && syncTokenRemainingSeconds !== null
                  ? `${strings.syncTokenTimerNextPrefix}: ${formatCountdownMmSs(syncTokenRemainingSeconds)}`
                  : `${strings.syncTokenTimerTitle}: ${strings.syncTokenTimerOff}`}
              </button>
            </div>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                data-testid="lookup-resync-api-btn"
                onClick={onResyncApi}
                disabled={isLoading}
                className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--color-primary)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95 disabled:opacity-50"
              >
                <RefreshCw className={`h-3.5 w-3.5 ${isLoading ? 'animate-spin' : ''}`} />
                <span>{strings.resyncApiAction}</span>
              </button>
              <button
                type="button"
                data-testid="lookup-reset-token-btn"
                onClick={onResetSessionToken}
                disabled={isLoading}
                className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
              >
                <ShieldCheck className="h-3.5 w-3.5" />
                <span>{strings.resetSessionTokenAction}</span>
              </button>
            </div>
          </div>
        )}
      </section>

      {/* Traffic Resilience & Auto-Retry Queue Status */}
      <ResilienceBanner
        strings={strings}
        resilience={resilience}
        retryItem={retryItem}
        retryCountdownSeconds={retryCountdownSeconds}
        isBusy={isLoading || isPostingBack}
        onQueueRetry={onQueueAutoRetry}
        onRetryNow={onRetryQueueNow}
        onTogglePause={onToggleRetryPause}
        onCancelRetry={onCancelRetryQueue}
      />

      {/* Postback progress only (initial page load is already shown in the unified status card above) */}
      {fetchMode === 'backend_integration' && isPostingBack && (
        <div className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] px-4 py-3">
          <p className="text-xs font-semibold text-[var(--color-primary)]">
            {strings.lookupPostBackProgress}
          </p>
        </div>
      )}

      {/* Upgraded Smart Fetch Error & Diagnostics Panel (Mode C) */}
      {fetchMode === 'backend_integration' && !isLoading && ((!page && errorMessage) || diagnosticsReport) && (
        <SmartFetchErrorPanel
          strings={strings}
          targetUrl={targetUrl}
          fetchMode={fetchMode}
          backendReachable={backendReachable}
          portalReachable={Boolean(page && !isSnapshotMode)}
          sessionStatus={sessionStatus}
          lastLiveSuccessAtMillis={lastLiveSuccessAtMillis}
          errorCode={errorCode}
          errorStage={errorStage}
          errorMessage={errorMessage}
          isBusy={isLoading || isPostingBack}
          isRunningDiagnostics={isRunningDiagnostics}
          diagnosticsReport={diagnosticsReport}
          onRetry={onReloadPage}
          onResetSession={onResetSessionToken}
          onOpenOfficialPortal={() => onOpenInWebPortal(targetUrl, sectionId)}
          onRunDiagnostics={onRunDiagnostics}
          onImportDocument={triggerFilePicker}
        />
      )}

      {/* Server Error / Notice when a page is loaded */}
      {page && (errorMessage || page.serverNotice) && (
        <div
          className={`flex items-start gap-2.5 rounded-xl border p-3.5 text-xs leading-relaxed ${
            errorMessage || (page.serverNotice && page.serverNotice.toLowerCase().includes('invalid'))
              ? 'border-[var(--color-error)]/40 bg-[var(--color-error-container)] text-[var(--color-on-error-container)]'
              : 'border-[var(--color-secondary)]/30 bg-[var(--color-secondary-container)] text-[var(--color-on-secondary-container)]'
          }`}
        >
          {page.tables && page.tables.length > 0 ? (
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
          ) : (
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          )}
          <span className="flex-1">{errorMessage || page.serverNotice}</span>
          {errorMessage && (
            <button
              type="button"
              data-testid="lookup-inline-resync-btn"
              onClick={onResyncApi}
              className="shrink-0 font-bold underline hover:opacity-80"
            >
              {strings.resyncApiAction}
            </button>
          )}
        </div>
      )}

      {/* Dynamic ASP.NET Search Parameters & CAPTCHA Cards (Required Steps checklist intentionally removed) */}
      {fetchMode === 'backend_integration' && page && (() => {
        const hasServerCaptcha = Boolean(
          page.captchaImageDataUrl || page.captchaTextPrompt || captchaFields.length > 0,
        );
        const captchaEntered =
          captchaFields.length > 0 &&
          captchaFields.every((cf) => Boolean((textValues[cf.name] ?? '').trim()));
        const requireCaptchaBeforeSubmit = captchaFields.length > 0 && !captchaEntered;
        const primaryCaptchaField = captchaFields[0];

        const getSelectIcon = (field: FormSelectField) => {
          const hay = `${field.label} ${field.id} ${field.name}`.toLowerCase();
          if (hay.includes('district') || hay.includes('dist') || hay.includes('dname') || hay.includes('जिला')) return MapPin;
          if (hay.includes('tehsil') || hay.includes('teh') || hay.includes('tname') || hay.includes('तहसील')) return Landmark;
          if (hay.includes('village') || hay.includes('vill') || hay.includes('mauza') || hay.includes('vname') || hay.includes('गांव') || hay.includes('ग्राम')) return Home;
          if (hay.includes('year') || hay.includes('period') || hay.includes('yr') || hay.includes('साल') || hay.includes('वर्ष')) return Calendar;
          return Hash;
        };

        return (
          <div className="space-y-4">
            {/* Search Parameters Card matching redesign */}
            <section className="space-y-3.5 rounded-[20px] border border-[var(--color-outline)]/75 bg-[var(--color-surface)] p-4 shadow-sm sm:p-5">
              <div className="flex items-center gap-2">
                <Search className="h-5 w-5 text-[#063B83] dark:text-[#20C7C2]" aria-hidden="true" />
                <h2 className="font-display text-base font-bold text-[var(--color-on-surface)]">
                  Search Parameters
                </h2>
              </div>

              {page.selectFields.length > 0 && (
                <div className="space-y-2.5">
                  {page.selectFields.map((field, fieldIdx) => {
                    const value = selectValues[field.name] ?? field.selectedValue ?? '';
                    const selectDomId = `select_${field.id || field.name.replace(/[^a-zA-Z0-9]/g, '_')}`;
                    const isWaitingForParent = shouldDisableSelectField(page.selectFields, fieldIdx, false);
                    const isDisabled = shouldDisableSelectField(page.selectFields, fieldIdx, isPostingBack);
                    const isRecordField = isKhasraOrRecordSelectField(field);
                    const hasRealOptions = hasSelectableDropdownOptions(field.options);
                    const FieldIcon = getSelectIcon(field);
                    return (
                      <div key={field.name} className="space-y-1">
                        <div className="flex items-center gap-3">
                          <FieldIcon className="h-5 w-5 shrink-0 text-[#063B83] dark:text-[#20C7C2]" aria-hidden="true" />
                          <div className="relative min-w-0 flex-1 rounded-2xl border border-[var(--color-outline)]/80 bg-[var(--color-background)] px-3.5 py-2 focus-within:border-[var(--color-primary)]">
                            <div className="flex items-center justify-between gap-2 pr-6">
                              <label
                                htmlFor={selectDomId}
                                className="block truncate text-[11px] font-semibold text-[var(--color-on-surface)]"
                              >
                                {field.label}
                              </label>
                              {isRecordField && hasRealOptions && (
                                <span className="shrink-0 text-[10px] font-semibold text-[#007CE0] dark:text-[#55BEFF]">
                                  {field.options.length}
                                </span>
                              )}
                            </div>
                            <select
                              id={selectDomId}
                              data-testid={`lookup-select-${field.id || field.name}`}
                              value={value}
                              disabled={isDisabled}
                              title={isWaitingForParent ? 'Select preceding option first' : undefined}
                              onChange={(e) => onSelectDropdownChange(field, e.target.value)}
                              className="w-full appearance-none bg-transparent pr-6 text-sm text-[var(--color-on-surface-variant)] focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
                            >
                              {field.options.map((opt, optIdx) => (
                                <option key={`${optIdx}-${opt.value}-${opt.label}`} value={opt.value}>
                                  {opt.label}
                                </option>
                              ))}
                            </select>
                            <ChevronDown
                              className="pointer-events-none absolute right-3 top-1/2 h-5 w-5 -translate-y-1/2 text-[var(--color-on-surface-variant)]"
                              aria-hidden="true"
                            />
                          </div>
                        </div>
                        {isRecordField && !hasRealOptions && (
                          <div className="flex items-center justify-between gap-2 pl-8 pr-1 text-[11px] text-[var(--color-on-surface-variant)]">
                            <span>
                              Select District, Tehsil, Village, Year &amp; Search By above to load {field.label} options.
                            </span>
                            <button
                              type="button"
                              disabled={isLoading || isPostingBack}
                              onClick={onReloadPage}
                              className="shrink-0 font-semibold text-[#007CE0] hover:underline disabled:opacity-50 dark:text-[#55BEFF]"
                            >
                              Refresh
                            </button>
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}

              {/* Radio Groups */}
              {page.radioGroups.map((grp) => {
                const currentVal = radioValues[grp.name] ?? grp.selectedValue;
                return (
                  <div key={grp.name} className="space-y-2 pt-1">
                    <p className="text-xs font-semibold text-[var(--color-on-surface-variant)]">
                      {grp.label}
                    </p>
                    <div className="flex flex-wrap gap-2">
                      {grp.options.map((opt) => {
                        const checked = currentVal === opt.value;
                        return (
                          <button
                            key={opt.value}
                            type="button"
                            onClick={() => onSelectRadioChange(grp, opt)}
                            className={`rounded-xl border px-3 py-1.5 text-xs font-semibold transition-colors ${
                              checked
                                ? 'border-[#1683D8] bg-[#EAF3FE] text-[#063B83] dark:border-[#20C7C2] dark:bg-[#0E3A4A] dark:text-[#C8F7F5]'
                                : 'border-[var(--color-outline)] bg-[var(--color-background)] text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]'
                            }`}
                          >
                            {opt.label}
                          </button>
                        );
                      })}
                    </div>
                  </div>
                );
              })}

              {/* Non-Captcha Text Inputs */}
              {nonCaptchaTextFields.length > 0 && (
                <div className="space-y-2.5">
                  {nonCaptchaTextFields.map((tf) => {
                    const domId = `txt_${tf.id || tf.name.replace(/[^a-zA-Z0-9]/g, '_')}`;
                    return (
                      <div key={tf.name} className="flex items-center gap-3">
                        <Hash className="h-5 w-5 shrink-0 text-[#063B83] dark:text-[#20C7C2]" aria-hidden="true" />
                        <div className="min-w-0 flex-1 rounded-2xl border border-[var(--color-outline)]/80 bg-[var(--color-background)] px-3.5 py-2 focus-within:border-[var(--color-primary)]">
                          <label
                            htmlFor={domId}
                            className="block truncate text-[11px] font-semibold text-[var(--color-on-surface)]"
                          >
                            {tf.label}
                          </label>
                          <input
                            id={domId}
                            type="text"
                            value={textValues[tf.name] ?? tf.value ?? ''}
                            onChange={(e) => onTextChange(tf.name, e.target.value)}
                            placeholder={tf.placeholder}
                            className="w-full bg-transparent text-sm text-[var(--color-on-surface)] placeholder:text-[var(--color-on-surface-variant)]/70 focus:outline-none"
                          />
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}

              {/* Primary action inside Search Parameters when CAPTCHA is NOT required */}
              {!hasServerCaptcha && (
                <div className="space-y-2.5 pt-1">
                  {page.submitButtons.length > 0 ? (
                    <>
                      <button
                        type="button"
                        data-testid="lookup-submit-0"
                        disabled={isPostingBack || isSnapshotMode}
                        onClick={() => onSubmitForm(page.submitButtons[0])}
                        className="flex min-h-[50px] w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#064789] to-[#0EA3BA] px-5 py-3 text-sm font-bold text-white shadow-sm transition-opacity hover:opacity-95 disabled:bg-none disabled:bg-[var(--color-surface-variant)] disabled:text-[var(--color-on-surface-variant)] disabled:opacity-70"
                      >
                        <Search className="h-4 w-4" aria-hidden="true" />
                        <span>{page.submitButtons[0].label}</span>
                        <ChevronRight className="h-4 w-4" aria-hidden="true" />
                      </button>
                      {page.submitButtons.length > 1 && (
                        <div className="flex flex-wrap gap-2">
                          {page.submitButtons.slice(1).map((btn, idx) => (
                            <button
                              key={`${btn.name}-${btn.label}-${idx + 1}`}
                              type="button"
                              data-testid={`lookup-submit-${idx + 1}`}
                              disabled={isPostingBack || isSnapshotMode}
                              onClick={() => onSubmitForm(btn)}
                              className="min-h-[44px] rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-4 py-2 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
                            >
                              {btn.label}
                            </button>
                          ))}
                        </div>
                      )}
                    </>
                  ) : (
                    <button
                      type="button"
                      onClick={() => onOpenInWebPortal(targetUrl, sectionId)}
                      className="flex min-h-[50px] w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#064789] to-[#0EA3BA] px-5 py-3 text-sm font-bold text-white shadow-sm transition-opacity hover:opacity-95"
                    >
                      <Globe className="h-4 w-4" aria-hidden="true" />
                      <span>{strings.lookupOpenWebViewCta}</span>
                      <ChevronRight className="h-4 w-4" aria-hidden="true" />
                    </button>
                  )}
                </div>
              )}
            </section>

            {/* Separate CAPTCHA Verification Card — shown ONLY when portal requires CAPTCHA */}
            {hasServerCaptcha && (
              <section
                data-testid="lookup-captcha-section"
                className="space-y-3 rounded-[20px] border border-[var(--color-outline)]/75 bg-[var(--color-surface)] p-4 shadow-sm sm:p-5"
              >
                <div className="flex items-center gap-2">
                  <ShieldCheck className="h-5 w-5 text-[#063B83] dark:text-[#20C7C2]" aria-hidden="true" />
                  <h2 className="font-display text-base font-bold text-[var(--color-on-surface)]">
                    CAPTCHA Verification
                  </h2>
                </div>

                {/* Row 1: Real CAPTCHA Image + Refresh Icon + Enter CAPTCHA Input */}
                <div className="flex flex-wrap items-center gap-2.5 sm:flex-nowrap">
                  {page.captchaImageDataUrl ? (
                    <div className="flex h-12 min-w-[128px] shrink-0 items-center justify-center rounded-xl border border-[var(--color-outline)] bg-[#EAF3FC] px-2">
                      <img
                        src={page.captchaImageDataUrl}
                        alt={strings.lookupCaptchaTitle}
                        data-testid="lookup-captcha-img"
                        className="h-10 max-w-full object-contain"
                      />
                    </div>
                  ) : page.captchaTextPrompt ? (
                    <div className="flex h-12 min-w-[128px] shrink-0 items-center justify-center rounded-xl border border-[var(--color-outline)] bg-[#EAF3FC] px-3 font-mono text-sm font-bold tracking-wider text-[#063B83]">
                      {page.captchaTextPrompt}
                    </div>
                  ) : (
                    <button
                      type="button"
                      data-testid="lookup-captcha-placeholder-btn"
                      disabled={isLoading || isPostingBack}
                      onClick={() =>
                        Object.keys(page.hiddenFields ?? {}).length > 0 ? onRefreshCaptcha() : onReloadPage()
                      }
                      className="flex h-12 min-w-[116px] shrink-0 items-center justify-center rounded-xl border border-dashed border-[var(--color-primary)]/50 bg-[var(--color-surface-variant)]/60 px-3 text-[11px] font-semibold text-[var(--color-primary)] transition-colors hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
                    >
                      {isLoading ? 'Loading…' : 'Tap to load'}
                    </button>
                  )}

                  <button
                    type="button"
                    data-testid="lookup-refresh-captcha-btn"
                    onClick={() =>
                      Object.keys(page.hiddenFields ?? {}).length > 0 ? onRefreshCaptcha() : onReloadPage()
                    }
                    disabled={isLoading || isPostingBack}
                    aria-label={strings.lookupCaptchaRefresh}
                    title={strings.lookupCaptchaRefresh}
                    className="inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-[var(--color-surface-variant)]/80 text-[#063B83] transition-colors hover:bg-[var(--color-surface-variant)] disabled:opacity-50 dark:text-[#20C7C2]"
                  >
                    <RefreshCw className={`h-4 w-4 ${isLoading ? 'animate-spin' : ''}`} />
                  </button>

                  {primaryCaptchaField && (
                    <div className="relative min-w-[150px] flex-1">
                      <Keyboard
                        className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--color-on-surface-variant)]"
                        aria-hidden="true"
                      />
                      <input
                        id="lookup-captcha-input-0"
                        data-testid="lookup-captcha-input"
                        type="text"
                        value={textValues[primaryCaptchaField.name] ?? ''}
                        onChange={(e) => {
                          if (captchaPasteNote) setCaptchaPasteNote(null);
                          onTextChange(primaryCaptchaField.name, e.target.value);
                        }}
                        placeholder="Enter CAPTCHA"
                        aria-label={strings.lookupCaptchaInputHint}
                        className="h-12 w-full rounded-2xl border border-[var(--color-outline)] bg-[var(--color-background)] pl-9 pr-3 text-sm font-semibold tracking-wider text-[var(--color-on-surface)] focus:border-[var(--color-primary)] focus:outline-none"
                      />
                    </div>
                  )}
                </div>

                {/* Additional CAPTCHA inputs if portal sends more than one */}
                {captchaFields.slice(1).map((cf, extraIdx) => (
                  <input
                    key={cf.name}
                    data-testid={`lookup-captcha-input-${extraIdx + 1}`}
                    type="text"
                    value={textValues[cf.name] ?? ''}
                    onChange={(e) => onTextChange(cf.name, e.target.value)}
                    placeholder={cf.placeholder || cf.label}
                    className="h-11 w-full rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 text-sm text-[var(--color-on-surface)] focus:border-[var(--color-primary)] focus:outline-none"
                  />
                ))}

                {captchaPasteNote && (
                  <p
                    data-testid="lookup-captcha-paste-note"
                    className="text-[11px] font-medium text-[var(--color-secondary)]"
                  >
                    {captchaPasteNote}
                  </p>
                )}

                {/* Row 2: Side-by-side [Paste] & Gradient [Search >] primary button */}
                <div className="grid grid-cols-12 gap-2.5">
                  {primaryCaptchaField && (
                    <button
                      type="button"
                      data-testid="lookup-captcha-paste-btn"
                      onClick={() => void handlePasteCaptcha(primaryCaptchaField.name)}
                      className="col-span-5 inline-flex min-h-[50px] items-center justify-center gap-2 rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 text-sm font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
                    >
                      <ClipboardPaste className="h-4 w-4 shrink-0 text-[#063B83] dark:text-[#20C7C2]" aria-hidden="true" />
                      <span>{strings.lookupCaptchaPaste}</span>
                    </button>
                  )}

                  {(() => {
                    const colSpan = primaryCaptchaField ? 'col-span-7' : 'col-span-12';
                    if (page.submitButtons.length > 0) {
                      const primaryBtn = page.submitButtons[0];
                      const lowerLbl = primaryBtn.label.toLowerCase();
                      const isResetAction =
                        lowerLbl.includes('reset') ||
                        lowerLbl.includes('clear') ||
                        lowerLbl.includes('back') ||
                        lowerLbl.includes('cancel');
                      const isDisabled =
                        isPostingBack ||
                        isSnapshotMode ||
                        (!isResetAction && requireCaptchaBeforeSubmit);
                      return (
                        <button
                          type="button"
                          data-testid="lookup-submit-0"
                          disabled={isDisabled}
                          onClick={() => onSubmitForm(primaryBtn)}
                          className={`${colSpan} flex min-h-[50px] items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#064789] to-[#0EA3BA] px-4 text-sm font-bold text-white shadow-sm transition-opacity hover:opacity-95 disabled:bg-none disabled:bg-[var(--color-surface-variant)] disabled:text-[var(--color-on-surface-variant)] disabled:opacity-70`}
                        >
                          <Search className="h-4 w-4 shrink-0" aria-hidden="true" />
                          <span className="truncate">{primaryBtn.label}</span>
                          <ChevronRight className="h-4 w-4 shrink-0" aria-hidden="true" />
                        </button>
                      );
                    }
                    return (
                      <button
                        type="button"
                        onClick={() => onOpenInWebPortal(targetUrl, sectionId)}
                        className={`${colSpan} flex min-h-[50px] items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#064789] to-[#0EA3BA] px-4 text-sm font-bold text-white shadow-sm transition-opacity hover:opacity-95`}
                      >
                        <Globe className="h-4 w-4 shrink-0" aria-hidden="true" />
                        <span className="truncate">{strings.lookupOpenWebViewCta}</span>
                        <ChevronRight className="h-4 w-4 shrink-0" aria-hidden="true" />
                      </button>
                    );
                  })()}
                </div>

                {page.submitButtons.length > 1 && (
                  <div className="flex flex-wrap gap-2">
                    {page.submitButtons.slice(1).map((btn, idx) => (
                      <button
                        key={`${btn.name}-${btn.label}-${idx + 1}`}
                        type="button"
                        data-testid={`lookup-submit-${idx + 1}`}
                        disabled={isPostingBack || isSnapshotMode}
                        onClick={() => onSubmitForm(btn)}
                        className="min-h-[42px] rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
                      >
                        {btn.label}
                      </button>
                    ))}
                  </div>
                )}

                {requireCaptchaBeforeSubmit && (
                  <p className="text-[11px] font-medium text-[var(--color-secondary)]">
                    Enter the exact security code shown above before searching.
                  </p>
                )}
              </section>
            )}
          </div>
        );
      })()}

      {/* Live Results Card — hidden before real results exist */}
      {page && page.tables.length > 0 && (
        <section className="space-y-4 rounded-[20px] border border-[var(--color-outline)]/75 bg-[var(--color-surface)] p-4 shadow-sm sm:p-5">
          <div className="flex flex-wrap items-center justify-between gap-2.5">
            <div className="flex items-center gap-2">
              <BarChart3 className="h-5 w-5 text-[#063B83] dark:text-[#20C7C2]" aria-hidden="true" />
              <h2 className="font-display text-base font-bold text-[var(--color-on-surface)] sm:text-lg">
                {strings.lookupResultsTitle}
              </h2>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <input
                type="text"
                value={tableFilter}
                onChange={(e) => setFilterState({ scope: filterScopeKey, text: e.target.value })}
                placeholder={strings.lookupSearchFilterHint}
                className="rounded-full border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-1.5 text-xs focus:border-[var(--color-primary)] focus:outline-none"
              />
              <button
                type="button"
                data-testid="lookup-export-pdf-btn"
                onClick={onExportPdf}
                className="inline-flex items-center gap-1.5 rounded-full border border-[#1683D8] bg-[#EAF3FE] px-3.5 py-1.5 text-xs font-semibold text-[#063B83] hover:bg-[#D8E8FA] dark:border-[#20C7C2] dark:bg-[#0E3A4A] dark:text-[#C8F7F5]"
              >
                <Download className="h-3.5 w-3.5" aria-hidden="true" />
                <span>{strings.lookupExportPdfCta}</span>
              </button>
              {onExportDocx && (
                <button
                  type="button"
                  data-testid="lookup-export-docx-btn"
                  onClick={onExportDocx}
                  className="inline-flex items-center gap-1.5 rounded-full border border-[#1683D8] bg-white px-3 py-1.5 text-xs font-semibold text-[#063B83] hover:bg-[#EAF3FE] dark:border-[#20C7C2] dark:bg-[#102747] dark:text-[#C8F7F5]"
                >
                  <FileText className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>DOCX</span>
                </button>
              )}
              {onExportXlsx && (
                <button
                  type="button"
                  data-testid="lookup-export-xlsx-btn"
                  onClick={onExportXlsx}
                  className="inline-flex items-center gap-1.5 rounded-full border border-[#0E9F58] bg-[#ECFDF5] px-3 py-1.5 text-xs font-semibold text-[#065F46] hover:bg-[#D1FAE5] dark:border-[#10B981] dark:bg-[#0A2E24] dark:text-[#A7F3D0]"
                >
                  <FileSpreadsheet className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Excel</span>
                </button>
              )}
              {onShareRecord && (
                <button
                  type="button"
                  data-testid="lookup-share-record-btn"
                  onClick={() => onShareRecord('pdf')}
                  title="Share directly via WhatsApp, Bluetooth, Quick Share, Gmail"
                  className="inline-flex items-center gap-1.5 rounded-full border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
                >
                  <Share2 className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Share</span>
                </button>
              )}
              {onSavePdfToDrive && (
                <button
                  type="button"
                  data-testid="lookup-save-drive-btn"
                  disabled={isSavingToDrive}
                  onClick={onSavePdfToDrive}
                  className="inline-flex items-center gap-1.5 rounded-full border border-[var(--color-outline)] bg-[var(--color-surface)] px-3.5 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)] disabled:opacity-60"
                >
                  <FileUp className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>{isSavingToDrive ? 'Saving...' : 'Save to Drive'}</span>
                </button>
              )}
            </div>
          </div>

          {page.tables.map((table, idx) => {
            const q = tableFilter.trim().toLowerCase();
            const filteredRows = q
              ? table.rows.filter((row) => row.some((c) => c.toLowerCase().includes(q)))
              : table.rows;
            return (
              <div
                key={idx}
                data-testid="lookup-result-table"
                className="overflow-hidden rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)]"
              >
                {table.title && (
                  <div className="border-b border-[var(--color-outline)] bg-[var(--color-surface-variant)]/50 px-4 py-3">
                    <h3 className="font-display text-sm font-bold text-[var(--color-primary)]">
                      {table.title}
                    </h3>
                  </div>
                )}
                <div className="overflow-x-auto">
                  <table
                    className={`w-full border-collapse text-left text-xs ${
                      wideTableView ? 'min-w-[680px]' : ''
                    }`}
                  >
                    <thead>
                      <tr className="bg-[var(--color-primary-container)] text-[var(--color-on-primary-container)]">
                        {table.headers.map((h, hIdx) => (
                          <th key={hIdx} className="border-b border-[var(--color-outline)] px-3 py-2.5 font-bold">
                            {h}
                          </th>
                        ))}
                      </tr>
                    </thead>
                    <tbody>
                      {filteredRows.length === 0 ? (
                        <tr>
                          <td
                            colSpan={Math.max(1, table.headers.length)}
                            className="px-4 py-6 text-center text-xs text-[var(--color-on-surface-variant)]"
                          >
                            No matching rows for &ldquo;{tableFilter.trim()}&rdquo;.
                          </td>
                        </tr>
                      ) : (
                        filteredRows.map((row, rIdx) => (
                          <tr
                            key={rIdx}
                            className={
                              rIdx % 2 === 1 ? 'bg-[var(--color-background)]' : 'bg-[var(--color-surface)]'
                            }
                          >
                            {table.headers.map((_, cIdx) => (
                              <td
                                key={cIdx}
                                className="tabular-nums border-b border-[var(--color-outline-variant)] px-3 py-2.5 text-[var(--color-on-surface)]"
                              >
                                {row[cIdx] || '-'}
                              </td>
                            ))}
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </div>
              </div>
            );
          })}
        </section>
      )}

      {/* Portal Document Links (only verified HTTPS links discovered from portal) */}
      {page && page.actionLinks.length > 0 && (
        <section className="space-y-2.5 rounded-[20px] border border-[var(--color-outline)]/75 bg-[var(--color-surface)] p-4 shadow-sm">
          <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
            {strings.lookupActionLinksTitle}
          </h2>
          <div className="flex flex-wrap gap-2">
            {page.actionLinks.map((lnk) => (
              <a
                key={lnk.url + lnk.label}
                href={lnk.url}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-1.5 rounded-full border border-[var(--color-outline)] bg-[var(--color-background)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-surface)] hover:border-[var(--color-primary)] hover:text-[var(--color-primary)]"
              >
                <ExternalLink className="h-3.5 w-3.5 text-[var(--color-primary)]" aria-hidden="true" />
                <span>{lnk.label}</span>
              </a>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
