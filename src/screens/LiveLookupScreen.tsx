import { useRef, useState } from 'react';
import {
  AlertCircle,
  ArrowLeftRight,
  Calendar,
  CheckCircle2,
  ChevronDown,
  ChevronRight,
  ChevronUp,
  ClipboardPaste,
  Copy,
  Download,
  ExternalLink,
  FileText,
  FileUp,
  FolderOpen,
  Globe,
  Landmark,
  Layers,
  MapPin,
  RefreshCw,
  Scale,
  Search,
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

  const toneDotClasses =
    connStatus.tone === 'connected'
      ? 'bg-[#157A52] dark:bg-[#35C98A]'
      : connStatus.tone === 'pending'
        ? 'bg-[#9A6500] dark:bg-[#F2B84B]'
        : connStatus.tone === 'error'
          ? 'bg-[#B3261E] dark:bg-[#F16B70]'
          : 'bg-[var(--color-on-surface-variant)]';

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
      {/* Compact Hero Header Banner */}
      <div className="relative overflow-hidden rounded-2xl border border-[#20C7C2]/30 bg-gradient-to-r from-[#0E3462] via-[#0D2849] to-[#0B4457] p-4 shadow-md sm:p-5">
        {/* Subtle Haryana civic outline accent */}
        <svg
          aria-hidden="true"
          viewBox="0 0 120 96"
          className="pointer-events-none absolute right-2 top-1/2 hidden h-24 w-28 -translate-y-1/2 opacity-30 sm:block"
        >
          <path
            d="M48 8 L72 14 L84 30 L96 46 L88 68 L70 86 L48 78 L26 64 L18 42 L34 24 Z"
            fill="rgba(32,199,194,0.12)"
            stroke="#20C7C2"
            strokeWidth="1.8"
            strokeLinejoin="round"
          />
          <line x1="34" y1="36" x2="84" y2="42" stroke="#20C7C2" strokeOpacity="0.45" strokeWidth="1" />
          <line x1="54" y1="18" x2="66" y2="76" stroke="#20C7C2" strokeOpacity="0.45" strokeWidth="1" />
        </svg>

        <div className="relative flex flex-wrap items-center justify-between gap-3">
          <div className="flex min-w-0 items-center gap-3">
            <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full border border-[#20C7C2]/70 bg-[#20C7C2]/20 text-white">
              <Zap className="h-6 w-6" aria-hidden="true" />
            </div>
            <div className="min-w-0">
              <h1 className="font-display truncate text-xl font-bold text-white sm:text-2xl">
                {strings.lookupTitle}
              </h1>
              <p className="line-clamp-2 text-xs leading-snug text-[#D0E3F7] sm:text-sm">
                {strings.lookupSubtitle}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              data-testid="lookup-reload-btn"
              onClick={onReloadPage}
              disabled={isLoading}
              aria-label={strings.retryConnection}
              className="inline-flex h-10 items-center gap-1.5 rounded-xl border border-white/15 bg-white/10 px-3 text-xs font-semibold text-white transition-colors hover:bg-white/15 disabled:opacity-50"
            >
              <RefreshCw className={`h-3.5 w-3.5 ${isLoading ? 'animate-spin' : ''}`} />
              <span>{strings.retryConnection}</span>
            </button>
            <button
              type="button"
              onClick={() => onOpenInWebPortal(page?.currentUrl || targetUrl, sectionId)}
              aria-label={strings.lookupOpenWebViewCta}
              className="inline-flex h-10 w-10 items-center justify-center rounded-xl border border-[#20C7C2]/40 bg-white/10 text-[#20C7C2] transition-colors hover:bg-white/15"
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

      {/* 3 Fetch Modes Segmented Bar */}
      <div
        role="group"
        aria-label="Fetch mode"
        className="grid grid-cols-3 gap-2"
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
              className={`flex min-h-[54px] flex-col items-center justify-center gap-1 rounded-xl px-2 py-2 text-center text-[11px] font-semibold leading-tight transition-colors sm:min-h-[48px] sm:flex-row sm:gap-1.5 sm:text-xs ${
                active
                  ? 'bg-[#20C7C2] text-[#042026] shadow-sm'
                  : 'border border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]'
              }`}
            >
              <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span className="sm:hidden">{opt.shortLabel}</span>
              <span className="hidden sm:inline">{opt.label}</span>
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
                    <button
                      type="button"
                      onClick={onExportImportedPdf}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--color-primary)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-primary)]"
                    >
                      <Download className="h-3.5 w-3.5" aria-hidden="true" />
                      <span>{strings.lookupExportPdfCta}</span>
                    </button>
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

      {/* Horizontal Module Selector Icon Tiles */}
      <div className="space-y-2.5">
        <div className="flex items-center gap-1.5 text-sm font-semibold text-[var(--color-on-surface)]">
          <MapPin className="h-4 w-4 text-[var(--color-primary)]" aria-hidden="true" />
          <span>{strings.lookupSwitchServiceHint}</span>
        </div>
        <div className="no-scrollbar flex gap-2.5 overflow-x-auto pb-1">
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
                className={`flex min-h-[82px] w-[96px] shrink-0 flex-col items-center justify-center gap-1.5 rounded-2xl border px-2 py-2.5 text-center transition-colors ${
                  active
                    ? 'border-[var(--color-primary)] bg-[var(--color-primary-container)]/80 text-[var(--color-on-surface)] shadow-sm'
                    : 'border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface-variant)] hover:bg-[var(--color-surface-variant)]'
                }`}
              >
                <ModIcon
                  className={`h-5 w-5 shrink-0 ${active ? 'text-[var(--color-primary)]' : ''}`}
                  aria-hidden="true"
                />
                <span className={`line-clamp-2 text-[11px] leading-tight ${active ? 'font-bold' : 'font-medium'}`}>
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

      {/* Single Unified Truthful Connection Status Card */}
      <section
        data-testid="lookup-connection-status-card"
        className="space-y-3 rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4"
      >
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Shield className="h-4 w-4 shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
            <h2 className="text-sm font-semibold text-[var(--color-on-surface)]">
              Portal connection
            </h2>
          </div>
          <span
            className={`inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1 text-[11px] font-semibold ${toneBadgeClasses}`}
          >
            <span className={`h-1.5 w-1.5 rounded-full ${toneDotClasses}`} aria-hidden="true" />
            <span>{connStatus.badge}</span>
          </span>
        </div>

        <div className="space-y-0.5">
          <p className="text-sm font-semibold text-[var(--color-on-surface)]">
            {connStatus.headline}
          </p>
          <p className="text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
            {connStatus.explanation}
          </p>
        </div>

        {/* Collapsible safe Session Details row (no raw cookies or secrets) */}
        <div className="overflow-hidden rounded-xl bg-[var(--color-surface-variant)]/60">
          <button
            type="button"
            aria-expanded={sessionDetailsOpen}
            onClick={() => setSessionDetailsOpen((prev) => !prev)}
            className="flex w-full items-center justify-between gap-2 px-3 py-2.5 text-left text-xs text-[var(--color-on-surface-variant)] hover:text-[var(--color-on-surface)]"
          >
            <span className="inline-flex min-w-0 items-center gap-1.5 truncate">
              <ShieldCheck className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
              <span className="truncate">
                Session details ·{' '}
                {tokenState.hasActiveSessionCookie && !errorMessage
                  ? strings.sessionCookieActiveLabel
                  : strings.sessionCookieNoneLabel}
              </span>
            </span>
            {sessionDetailsOpen ? (
              <ChevronUp className="h-4 w-4 shrink-0" aria-hidden="true" />
            ) : (
              <ChevronDown className="h-4 w-4 shrink-0" aria-hidden="true" />
            )}
          </button>

          {sessionDetailsOpen && (
            <div className="space-y-2.5 border-t border-[var(--color-outline-variant)] px-3 py-2.5">
              <div className="tabular-nums flex flex-wrap items-center gap-x-3 gap-y-1 text-[11px] text-[var(--color-on-surface-variant)]">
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
        </div>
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

      {/* Loading / Postback Bar (Backend Fetch mode only) */}
      {fetchMode === 'backend_integration' && (isLoading || isPostingBack) && (
        <div className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4">
          <p className="text-xs font-semibold text-[var(--color-primary)]">
            {isLoading ? strings.lookupLoadingPage : strings.lookupPostBackProgress}
          </p>
          <div className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-[var(--color-surface-variant)]">
            <div className="h-full w-2/3 animate-pulse rounded-full bg-[var(--color-primary)]" />
          </div>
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

      {/* Dynamic ASP.NET Form Card (Backend Fetch mode only) */}
      {fetchMode === 'backend_integration' && page && (
        <div className="space-y-5 rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5">
          {/* Cascading Selects */}
          {page.selectFields.length > 0 && (
            <div className="grid gap-4 sm:grid-cols-2">
              {page.selectFields.map((field, fieldIdx) => {
                const value = selectValues[field.name] ?? field.selectedValue ?? '';
                const selectDomId = `select_${field.id || field.name.replace(/[^a-zA-Z0-9]/g, '_')}`;
                const isWaitingForParent = shouldDisableSelectField(page.selectFields, fieldIdx, false);
                const isDisabled = shouldDisableSelectField(page.selectFields, fieldIdx, isPostingBack);
                return (
                  <div key={field.name}>
                    <label
                      htmlFor={selectDomId}
                      className="mb-1.5 block text-xs font-semibold text-[var(--color-on-surface-variant)]"
                    >
                      {field.label}
                    </label>
                    <select
                      id={selectDomId}
                      data-testid={`lookup-select-${field.id || field.name}`}
                      value={value}
                      disabled={isDisabled}
                      title={isWaitingForParent ? 'Select preceding option first' : undefined}
                      onChange={(e) => onSelectDropdownChange(field, e.target.value)}
                      className="w-full rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2.5 text-sm text-[var(--color-on-surface)] focus:border-[var(--color-primary)] focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
                    >
                      {field.options.map((opt) => (
                        <option key={`${opt.value}-${opt.label}`} value={opt.value}>
                          {opt.label}
                        </option>
                      ))}
                    </select>
                  </div>
                );
              })}
            </div>
          )}

          {/* Required steps & checklist (unlocks after Jamabandi Year) */}
          {(() => {
            const isLanguageSelect = (f: FormSelectField): boolean => {
              const hay = `${f.label} ${f.id} ${f.name}`.toLowerCase();
              return hay.includes('language') || hay.includes('lang') || hay.includes('भाषा');
            };
            const isMeaningful = (f?: FormSelectField): boolean => {
              if (!f) return false;
              const chosen = (selectValues[f.name] ?? f.selectedValue ?? '').trim();
              if (!chosen || chosen === '-1' || chosen === '0' || chosen === '00' || chosen === '--') return false;
              const lbl = f.options.find((o) => o.value === chosen)?.label?.trim().toLowerCase() ?? '';
              if (!lbl) return true;
              return (
                !lbl.startsWith('select ') &&
                !lbl.startsWith('please select') &&
                !lbl.startsWith('--select') &&
                !lbl.startsWith('-- select') &&
                !lbl.startsWith('choose ') &&
                lbl !== 'select' &&
                lbl !== '--' &&
                !lbl.includes('चुनें')
              );
            };
            const nonLangSelects = page.selectFields.filter((f) => !isLanguageSelect(f));
            const findSelect = (keywords: string[]): FormSelectField | undefined =>
              nonLangSelects.find((f) => {
                const hay = `${f.label} ${f.id} ${f.name}`.toLowerCase();
                return keywords.some((kw) => hay.includes(kw));
              });
            const districtField = findSelect(['district', 'dist', 'dname', 'dcode', 'जिला']) ?? nonLangSelects[0];
            const tehsilField = findSelect(['tehsil', 'teh', 'tname', 'tcode', 'तहसील']);
            const villageField = findSelect(['village', 'vill', 'mauza', 'vname', 'vcode', 'गांव', 'ग्राम']);
            const yearField = findSelect(['year', 'jamabandi', 'period', 'yr', 'साल', 'वर्ष']);

            const districtDone = isMeaningful(districtField);
            const tehsilDone = isMeaningful(tehsilField);
            const villageDone = isMeaningful(villageField);
            const yearDone = isMeaningful(yearField);
            const searchByDone =
              page.radioGroups.length > 0 &&
              page.radioGroups.some((g) => Boolean((radioValues[g.name] ?? g.selectedValue ?? '').trim()));
            const searchValueDone =
              nonCaptchaTextFields.length > 0 &&
              nonCaptchaTextFields.some((tf) => Boolean((textValues[tf.name] ?? tf.value ?? '').trim()));
            const hasServerCaptcha = Boolean(
              page.captchaImageDataUrl || page.captchaTextPrompt || captchaFields.length > 0,
            );
            const captchaChallengeLoaded = Boolean(page.captchaImageDataUrl || page.captchaTextPrompt);
            const captchaEntered =
              captchaFields.length > 0 &&
              captchaFields.every((cf) => Boolean((textValues[cf.name] ?? '').trim()));
            const labelOf = (f?: FormSelectField): string | null => {
              if (!isMeaningful(f) || !f) return null;
              const chosen = (selectValues[f.name] ?? f.selectedValue ?? '').trim();
              return f.options.find((o) => o.value === chosen)?.label?.trim() || null;
            };

            const steps =
              sectionId === 'nakal'
                ? [
                    { label: 'District', done: districtDone },
                    { label: 'Tehsil', done: tehsilDone },
                    { label: 'Village', done: villageDone },
                    { label: 'Year', done: yearDone },
                    { label: 'Search By', done: searchByDone },
                    { label: 'Details', done: searchValueDone },
                    { label: 'CAPTCHA', done: captchaEntered },
                    { label: 'Fetch', done: page.tables.length > 0 },
                  ]
                : [
                    { label: 'Filters', done: page.selectFields.some((f) => isMeaningful(f)) },
                    { label: 'Details', done: searchValueDone },
                    { label: 'CAPTCHA', done: captchaEntered },
                    { label: 'Fetch', done: page.tables.length > 0 },
                  ];
            const rawActiveIdx = steps.findIndex((s) => !s.done);
            const activeStepIdx = rawActiveIdx < 0 ? steps.length - 1 : rawActiveIdx;
            const requireCaptchaBeforeSubmit = captchaFields.length > 0 && !captchaEntered;

            return (
              <>
                {(sectionId === 'nakal' ||
                  (page.radioGroups.length === 0 &&
                    nonCaptchaTextFields.length === 0 &&
                    page.selectFields.length > 0)) && (
                  <div
                    data-testid="lookup-cascading-steps-hint"
                    className="space-y-2 rounded-xl border border-[var(--color-outline)] bg-[var(--color-secondary-container)]/50 px-3.5 py-3 text-xs text-[var(--color-on-secondary-container)]"
                  >
                    <p className="font-semibold">Required steps (unlocks after Jamabandi Year)</p>
                    <p className="opacity-95">
                      {steps
                        .map((step, idx) =>
                          step.done ? `✓ ${step.label}` : idx === activeStepIdx ? `[${step.label}]` : step.label,
                        )
                        .join(' → ')}
                    </p>
                    {sectionId === 'nakal' && (
                      <div className="space-y-1 border-t border-[var(--color-outline-variant)] pt-2">
                        {[
                          { label: 'District *', ok: districtDone, status: labelOf(districtField) ?? 'Required' },
                          {
                            label: 'Tehsil *',
                            ok: tehsilDone,
                            status: labelOf(tehsilField) ?? (districtDone ? 'Waiting from portal' : 'Select District first'),
                          },
                          {
                            label: 'Village *',
                            ok: villageDone,
                            status: labelOf(villageField) ?? (tehsilDone ? 'Waiting from portal' : 'Select Tehsil first'),
                          },
                          {
                            label: 'Jamabandi Year *',
                            ok: yearDone,
                            status: labelOf(yearField) ?? (villageDone ? 'Waiting from portal' : 'Select Village first'),
                          },
                          {
                            label: 'Search By *',
                            ok: searchByDone,
                            status: searchByDone ? 'Selected' : 'Owner / Khewat / Khasra / Date',
                          },
                          {
                            label: 'Search Value *',
                            ok: searchValueDone,
                            status: searchValueDone ? 'Entered' : 'Enter matching name or number',
                          },
                          {
                            label: 'CAPTCHA Code *',
                            ok: captchaEntered,
                            status: captchaEntered
                              ? 'Entered'
                              : captchaChallengeLoaded
                                ? 'Type code below'
                                : 'Loads after Year / Search By',
                          },
                        ].map((item) => (
                          <div key={item.label} className="flex items-center justify-between gap-2 text-[11px]">
                            <span className="font-medium">{item.label}</span>
                            <span
                              className={
                                item.ok
                                  ? 'font-semibold text-[var(--color-primary)]'
                                  : 'opacity-80'
                              }
                            >
                              {item.ok ? `✓ ${item.status}` : item.status}
                            </span>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                )}

                {/* Radio Groups */}
                {page.radioGroups.map((grp) => {
                  const currentVal = radioValues[grp.name] ?? grp.selectedValue;
                  return (
                    <div key={grp.name} className="space-y-2">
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
                              className={`rounded-lg border px-3 py-1.5 text-xs font-semibold transition-colors ${
                                checked
                                  ? 'border-[var(--color-primary)] bg-[var(--color-primary-container)] text-[var(--color-on-primary-container)]'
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

                {sectionId === 'nakal' && page.radioGroups.length === 0 && page.tables.length === 0 && (
                  <div className="rounded-xl border border-[var(--color-outline-variant)] bg-[var(--color-surface-variant)]/50 px-3.5 py-2.5 text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
                    Search options (By Owner Name, Khewat, Khasra, Date of Mutation) appear after jamabandi.nic.in loads District, Tehsil, Village, and Jamabandi Year above.
                  </div>
                )}

                {/* Non-Captcha Text Inputs */}
                {nonCaptchaTextFields.length > 0 && (
                  <div className="grid gap-4 sm:grid-cols-2">
                    {nonCaptchaTextFields.map((tf) => {
                      const domId = `txt_${tf.id || tf.name.replace(/[^a-zA-Z0-9]/g, '_')}`;
                      return (
                        <div key={tf.name}>
                          <label
                            htmlFor={domId}
                            className="mb-1.5 block text-xs font-semibold text-[var(--color-on-surface-variant)]"
                          >
                            {tf.label}
                          </label>
                          <input
                            id={domId}
                            type="text"
                            value={textValues[tf.name] ?? tf.value ?? ''}
                            onChange={(e) => onTextChange(tf.name, e.target.value)}
                            placeholder={tf.placeholder}
                            className="w-full rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2.5 text-sm text-[var(--color-on-surface)] focus:border-[var(--color-primary)] focus:outline-none"
                          />
                        </div>
                      );
                    })}
                  </div>
                )}

                {/* Dedicated Manual CAPTCHA Verification Card (always visible after Jamabandi Year for Nakal) */}
                {(hasServerCaptcha || sectionId === 'nakal') && (
                  <div
                    data-testid="lookup-captcha-section"
                    className="space-y-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] p-4"
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="text-xs font-semibold text-[var(--color-on-surface)]">
                        {strings.lookupCaptchaTitle} *
                      </span>
                      <span
                        className={`text-xs font-semibold ${
                          captchaChallengeLoaded
                            ? 'text-[var(--color-primary)]'
                            : 'text-[var(--color-secondary)]'
                        }`}
                      >
                        {captchaChallengeLoaded
                          ? 'Live from portal'
                          : errorMessage
                            ? 'Connection error'
                            : !yearDone
                              ? 'After Jamabandi Year'
                              : 'Pending from portal'}
                      </span>
                    </div>

                    <div className="flex flex-wrap items-center gap-3">
                      {page.captchaImageDataUrl ? (
                        <img
                          src={page.captchaImageDataUrl}
                          alt={strings.lookupCaptchaTitle}
                          data-testid="lookup-captcha-img"
                          className="h-12 rounded-lg border border-[var(--color-outline)] bg-white p-1"
                        />
                      ) : page.captchaTextPrompt ? (
                        <div className="rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3.5 py-2 font-mono text-sm font-bold tracking-wider text-[var(--color-primary)]">
                          {page.captchaTextPrompt}
                        </div>
                      ) : (
                        <p className="flex-1 rounded-lg border border-[var(--color-outline-variant)] bg-[var(--color-surface)] px-3 py-2 text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
                          {errorMessage
                            ? 'Live CAPTCHA could not load from jamabandi.nic.in. Tap Retry or complete CAPTCHA in the Web Portal.'
                            : !yearDone
                              ? 'Select District, Tehsil, Village, and Jamabandi Year above to unlock the required Search By options and official CAPTCHA challenge.'
                              : 'Waiting for the official CAPTCHA challenge from jamabandi.nic.in. Choose a Search By option or tap Load / Refresh Captcha.'}
                        </p>
                      )}

                      <button
                        type="button"
                        data-testid="lookup-refresh-captcha-btn"
                        onClick={() =>
                          hasServerCaptcha || Object.keys(page.hiddenFields ?? {}).length > 0
                            ? onRefreshCaptcha()
                            : onReloadPage()
                        }
                        disabled={isLoading || isPostingBack}
                        className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-2 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
                      >
                        <RefreshCw className="h-3.5 w-3.5" />
                        <span>{hasServerCaptcha ? strings.lookupCaptchaRefresh : 'Load Captcha'}</span>
                      </button>
                    </div>

                    {captchaFields.map((cf, idx) => {
                      const capDomId = `lookup-captcha-input-${idx}`;
                      return (
                        <div key={cf.name} className="max-w-md">
                          <label
                            htmlFor={capDomId}
                            className="mb-1 block text-xs font-semibold text-[var(--color-on-surface-variant)]"
                          >
                            {strings.lookupCaptchaInputHint} *
                          </label>
                          <div className="flex items-stretch gap-2">
                            <input
                              id={capDomId}
                              data-testid={idx === 0 ? 'lookup-captcha-input' : `lookup-captcha-input-${idx}`}
                              type="text"
                              value={textValues[cf.name] ?? ''}
                              onChange={(e) => {
                                if (captchaPasteNote) setCaptchaPasteNote(null);
                                onTextChange(cf.name, e.target.value);
                              }}
                              placeholder={cf.placeholder}
                              className="min-w-0 flex-1 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-2 text-sm font-semibold tracking-widest text-[var(--color-on-surface)] focus:border-[var(--color-primary)] focus:outline-none"
                            />
                            <button
                              type="button"
                              data-testid={idx === 0 ? 'lookup-captcha-paste-btn' : `lookup-captcha-paste-btn-${idx}`}
                              onClick={() => void handlePasteCaptcha(cf.name)}
                              className="inline-flex shrink-0 items-center gap-1.5 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-2 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-surface-variant)]"
                            >
                              <ClipboardPaste className="h-3.5 w-3.5" />
                              <span>{strings.lookupCaptchaPaste}</span>
                            </button>
                          </div>
                          {idx === 0 && captchaPasteNote && (
                            <p
                              data-testid="lookup-captcha-paste-note"
                              className="mt-1 text-[11px] font-medium text-[var(--color-secondary)]"
                            >
                              {captchaPasteNote}
                            </p>
                          )}
                        </div>
                      );
                    })}

                    {!hasServerCaptcha ? (
                      <div className="flex flex-wrap gap-2">
                        <button
                          type="button"
                          onClick={onResyncApi}
                          disabled={isLoading || isPostingBack}
                          className="rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
                        >
                          {strings.resyncApiAction}
                        </button>
                        <button
                          type="button"
                          onClick={() => onOpenInWebPortal(targetUrl, sectionId)}
                          className="rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-surface-variant)]"
                        >
                          {strings.lookupOpenWebViewCta}
                        </button>
                      </div>
                    ) : (
                      requireCaptchaBeforeSubmit && (
                        <p className="text-[11px] font-medium text-[var(--color-secondary)]">
                          Enter the exact security code shown above before fetching the record.
                        </p>
                      )
                    )}
                  </div>
                )}

                {/* Primary Action Hierarchy */}
                {page.submitButtons.length > 0 ? (
                  <div className="space-y-2.5 pt-1">
                    {(() => {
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
                          className="flex min-h-[52px] w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#20C7C2] to-[#2878E5] px-5 py-3 text-sm font-bold text-white shadow-sm transition-opacity hover:opacity-95 disabled:bg-none disabled:bg-[var(--color-surface-variant)] disabled:text-[var(--color-on-surface-variant)] disabled:opacity-70"
                        >
                          <Search className="h-4 w-4" aria-hidden="true" />
                          <span>{primaryBtn.label}</span>
                          <ChevronRight className="h-4 w-4" aria-hidden="true" />
                        </button>
                      );
                    })()}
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
                    {isSnapshotMode && (
                      <p className="text-xs font-medium text-[var(--color-secondary)]">
                        {strings.resilienceSnapshotBadge}
                      </p>
                    )}
                  </div>
                ) : (
                  <button
                    type="button"
                    onClick={() => onOpenInWebPortal(targetUrl, sectionId)}
                    className="flex min-h-[52px] w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#20C7C2] to-[#2878E5] px-5 py-3 text-sm font-bold text-white shadow-sm transition-opacity hover:opacity-95"
                  >
                    <Globe className="h-4 w-4" aria-hidden="true" />
                    <span>{strings.lookupOpenWebViewCta}</span>
                    <ChevronRight className="h-4 w-4" aria-hidden="true" />
                  </button>
                )}
              </>
            );
          })()}
        </div>
      )}

      {/* Actionable Portal Document Links */}
      {page && page.actionLinks.length > 0 && (
        <section className="space-y-2 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4">
          <h2 className="text-xs font-bold uppercase tracking-wider text-[var(--color-primary)]">
            {strings.lookupActionLinksTitle}
          </h2>
          <div className="flex flex-wrap gap-2">
            {page.actionLinks.map((lnk) => (
              <a
                key={lnk.url + lnk.label}
                href={lnk.url}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:border-[var(--color-primary)] hover:text-[var(--color-primary)]"
              >
                <ExternalLink className="h-3 w-3 text-[var(--color-primary)]" />
                <span>{lnk.label}</span>
              </a>
            ))}
          </div>
        </section>
      )}

      {/* Results Section */}
      {page && page.tables.length > 0 ? (
        <section className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h2 className="font-display text-xl font-bold text-[var(--color-on-surface)]">
              {strings.lookupResultsTitle}
            </h2>
            <div className="flex flex-wrap items-center gap-2">
              <input
                type="text"
                value={tableFilter}
                onChange={(e) => setFilterState({ scope: filterScopeKey, text: e.target.value })}
                placeholder={strings.lookupSearchFilterHint}
                className="rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs focus:border-[var(--color-primary)] focus:outline-none"
              />
              <button
                type="button"
                data-testid="lookup-export-pdf-btn"
                onClick={onExportPdf}
                className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--color-primary)] px-4 py-2 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95"
              >
                <Download className="h-4 w-4" />
                <span>{strings.lookupExportPdfCta}</span>
              </button>
              {onSavePdfToDrive && (
                <button
                  type="button"
                  data-testid="lookup-save-drive-btn"
                  disabled={isSavingToDrive}
                  onClick={onSavePdfToDrive}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-[var(--color-primary)] bg-[var(--color-surface)] px-3.5 py-2 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-primary-container)] disabled:opacity-60"
                >
                  <FileUp className="h-4 w-4" />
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
      ) : (
        page && (
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4">
            <p className="text-xs text-[var(--color-on-surface-variant)]">{strings.lookupNoTablesYet}</p>
            <button
              type="button"
              onClick={() => onOpenInWebPortal(page.currentUrl, sectionId)}
              className="text-xs font-semibold text-[var(--color-primary)] hover:underline"
            >
              {strings.lookupOpenWebViewCta}
            </button>
          </div>
        )
      )}
    </div>
  );
}
