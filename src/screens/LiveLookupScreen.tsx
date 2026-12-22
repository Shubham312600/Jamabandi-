import { useRef, useState } from 'react';
import {
  Activity,
  AlertCircle,
  CheckCircle2,
  Copy,
  Download,
  ExternalLink,
  FileUp,
  Globe,
  RefreshCw,
  ShieldCheck,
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

  const isSnapshotMode =
    resilience?.source === 'stale_cache' || resilience?.source === 'browser_cache';
  const nativeModules = PORTAL_MODULES.filter((m) => m.supportsNativeFetcher);
  const nonCaptchaTextFields = page?.textFields.filter((f) => !f.isCaptchaField) ?? [];
  const captchaFields = page?.textFields.filter((f) => f.isCaptchaField) ?? [];
  const triggerFilePicker = () => fileInputRef.current?.click();
  const modeOptions: Array<{ id: FetchMode; label: string; desc: string }> = [
    { id: 'official_portal', label: strings.fetchModeOfficial, desc: strings.fetchModeOfficialDesc },
    { id: 'browser_assisted', label: strings.fetchModeAssisted, desc: strings.fetchModeAssistedDesc },
    { id: 'backend_integration', label: strings.fetchModeBackend, desc: strings.fetchModeBackendDesc },
  ];

  return (
    <div
      className={`mx-auto space-y-5 px-4 py-6 pb-24 md:pb-10 ${
        wideTableView ? 'max-w-7xl' : 'max-w-4xl'
      }`}
    >
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-[var(--color-primary)]">
            {strings.lookupTitle}
          </h1>
          <p className="text-sm text-[var(--color-on-surface-variant)]">{strings.lookupSubtitle}</p>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            data-testid="lookup-reload-btn"
            onClick={onReloadPage}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-2 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${isLoading ? 'animate-spin' : ''}`} />
            <span>{strings.retryConnection}</span>
          </button>
          {page && (
            <button
              type="button"
              onClick={() => onOpenInWebPortal(page.currentUrl, sectionId)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-2 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-surface-variant)]"
            >
              <ExternalLink className="h-3.5 w-3.5" />
              <span>{strings.lookupOpenWebViewCta}</span>
            </button>
          )}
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

      {/* 3 Fetch Modes Selector (Mode A / Mode B / Mode C) */}
      <div
        role="group"
        aria-label="Fetch mode"
        className="grid gap-2.5 sm:grid-cols-3"
      >
        {modeOptions.map((opt) => {
          const active = opt.id === fetchMode;
          const Icon =
            opt.id === 'official_portal'
              ? Globe
              : opt.id === 'browser_assisted'
                ? FileUp
                : Activity;
          return (
            <button
              key={opt.id}
              type="button"
              data-testid={`fetch-mode-${opt.id}`}
              aria-pressed={active}
              onClick={() => onSelectFetchMode(opt.id)}
              className={`flex flex-col items-start gap-1 rounded-xl border p-3.5 text-left transition-colors ${
                active
                  ? 'border-[var(--color-primary)] bg-[var(--color-primary-container)]/65 text-[var(--color-on-primary-container)]'
                  : 'border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]'
              }`}
            >
              <span className="inline-flex items-center gap-1.5 text-xs font-bold">
                <Icon className="h-3.5 w-3.5 shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
                <span>{opt.label}</span>
              </span>
              <span className="text-[11px] leading-snug text-[var(--color-on-surface-variant)]">
                {opt.desc}
              </span>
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

      {/* Module Selector Strip */}
      <div className="space-y-2">
        <p className="text-xs font-semibold text-[var(--color-on-surface-variant)]">
          {strings.lookupSwitchServiceHint}
        </p>
        <div className="no-scrollbar flex gap-2 overflow-x-auto pb-1 md:flex-wrap md:overflow-visible">
          {nativeModules.map((mod) => {
            const label = strings.services[mod.id as Exclude<PortalSectionId, 'home'>].title;
            const active = mod.id === sectionId;
            return (
              <button
                key={mod.id}
                type="button"
                data-testid={`lookup-module-${mod.id}`}
                onClick={() => onSelectModule(mod.id)}
                className={`inline-flex shrink-0 items-center gap-1.5 rounded-lg border px-3 py-1.5 text-xs font-semibold transition-colors ${
                  active
                    ? 'border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                    : 'border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]'
                }`}
              >
                {mod.isHighestPriority && <Zap className="h-3.5 w-3.5 shrink-0" />}
                <span>{label}</span>
              </button>
            );
          })}
        </div>
        {(() => {
          const activeMod = PORTAL_MODULES.find((m) => m.id === sectionId);
          if (!activeMod) return null;
          return (
            <p
              data-testid="active-module-capability"
              className="text-[11px] leading-snug text-[var(--color-on-surface-variant)]"
            >
              <span className="font-mono font-semibold text-[var(--color-primary)]">
                {activeMod.capabilityStatus}
              </span>
              {activeMod.requiresCaptcha ? ' · manual CAPTCHA' : ''}
              {activeMod.statusNote ? ` — ${activeMod.statusNote}` : ''}
            </p>
          );
        })()}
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

      {/* Session Token & Sync Timer Card */}
      <div className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-primary-container)]/70 p-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-start gap-2.5">
            <ShieldCheck className="mt-0.5 h-5 w-5 shrink-0 text-[var(--color-on-primary-container)]" />
            <div>
              <div className="flex flex-wrap items-center gap-2 text-sm font-bold text-[var(--color-on-primary-container)]">
                <span>{page?.pageTitle || strings.lookupLiveBadge}</span>
                {sectionId === 'nakal' && (
                  <span
                    data-testid="lookup-priority-badge"
                    className="inline-flex items-center gap-1 rounded-md border border-[var(--color-on-primary-container)]/25 bg-[var(--color-surface)] px-2 py-0.5 text-[11px] font-bold text-[var(--color-primary)]"
                  >
                    <Zap className="h-3 w-3" />
                    <span>{strings.priorityFastestBadge}</span>
                  </span>
                )}
              </div>
              <div className="tabular-nums mt-0.5 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-[var(--color-on-primary-container)]/90">
                <span>
                  {tokenState.hasActiveSessionCookie
                    ? strings.sessionCookieActiveLabel
                    : strings.sessionCookieNoneLabel}
                </span>
                {page && page.fetchDurationMs > 0 && <span>{(page.fetchDurationMs / 1000).toFixed(2)}s</span>}
                <button
                  type="button"
                  data-testid="lookup-timer-badge"
                  onClick={onOpenTimerSettings}
                  className="inline-flex items-center gap-1 font-semibold underline decoration-dotted underline-offset-2 hover:opacity-80"
                >
                  <Timer className="h-3.5 w-3.5" />
                  {syncTokenTimerSeconds > 0 && syncTokenRemainingSeconds !== null
                    ? `${strings.syncTokenTimerNextPrefix}: ${formatCountdownMmSs(syncTokenRemainingSeconds)}`
                    : `${strings.syncTokenTimerTitle}: ${strings.syncTokenTimerOff}`}
                </button>
              </div>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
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
              className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-on-primary-container)]/30 bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-primary)] hover:opacity-95 disabled:opacity-50"
            >
              <ShieldCheck className="h-3.5 w-3.5" />
              <span>{strings.resetSessionTokenAction}</span>
            </button>
          </div>
        </div>
      </div>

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
              {page.selectFields.map((field) => {
                const value = selectValues[field.name] ?? field.selectedValue ?? '';
                const selectDomId = `select_${field.id || field.name.replace(/[^a-zA-Z0-9]/g, '_')}`;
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
                      disabled={isPostingBack}
                      onChange={(e) => onSelectDropdownChange(field, e.target.value)}
                      className="w-full rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2.5 text-sm text-[var(--color-on-surface)] focus:border-[var(--color-primary)] focus:outline-none disabled:opacity-60"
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
                        onClick={() => (hasServerCaptcha ? onRefreshCaptcha() : onReloadPage())}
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
                        <div key={cf.name} className="max-w-sm">
                          <label
                            htmlFor={capDomId}
                            className="mb-1 block text-xs font-semibold text-[var(--color-on-surface-variant)]"
                          >
                            {strings.lookupCaptchaInputHint} *
                          </label>
                          <input
                            id={capDomId}
                            data-testid={idx === 0 ? 'lookup-captcha-input' : `lookup-captcha-input-${idx}`}
                            type="text"
                            value={textValues[cf.name] ?? ''}
                            onChange={(e) => onTextChange(cf.name, e.target.value)}
                            placeholder={cf.placeholder}
                            className="w-full rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-2 text-sm font-semibold tracking-widest text-[var(--color-on-surface)] focus:border-[var(--color-primary)] focus:outline-none"
                          />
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

                {/* Submit Buttons */}
                {page.submitButtons.length > 0 && (
                  <div className="flex flex-wrap items-center gap-3 pt-1">
                    {page.submitButtons.map((btn, idx) => {
                      const lowerLbl = btn.label.toLowerCase();
                      const isResetAction =
                        lowerLbl.includes('reset') ||
                        lowerLbl.includes('clear') ||
                        lowerLbl.includes('back') ||
                        lowerLbl.includes('cancel');
                      const isDisabled =
                        isPostingBack ||
                        isSnapshotMode ||
                        (!isResetAction && idx === 0 && requireCaptchaBeforeSubmit);
                      return (
                        <button
                          key={`${btn.name}-${btn.label}-${idx}`}
                          type="button"
                          data-testid={`lookup-submit-${idx}`}
                          disabled={isDisabled}
                          onClick={() => onSubmitForm(btn)}
                          className={`rounded-xl px-5 py-2.5 text-sm font-semibold transition-opacity disabled:opacity-50 ${
                            idx === 0
                              ? 'bg-[var(--color-primary)] text-[var(--color-on-primary)] hover:opacity-95'
                              : 'border border-[var(--color-outline)] bg-[var(--color-background)] text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]'
                          }`}
                        >
                          {btn.label}
                        </button>
                      );
                    })}
                    {isSnapshotMode && (
                      <span className="text-xs font-medium text-[var(--color-secondary)]">
                        {strings.resilienceSnapshotBadge}
                      </span>
                    )}
                  </div>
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
                      {filteredRows.map((row, rIdx) => (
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
                      ))}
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
