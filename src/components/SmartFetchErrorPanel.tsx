import { useState } from 'react';
import {
  Activity,
  AlertTriangle,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  CloudOff,
  ExternalLink,
  FileUp,
  RefreshCw,
  ShieldAlert,
  ShieldCheck,
  XCircle,
} from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import type {
  DiagnosticStageName,
  FetchMode,
  PortalDiagnosticsReport,
  PortalErrorCode,
  SessionStatus,
} from '../shared/types.ts';

interface SmartFetchErrorPanelProps {
  strings: AppStrings;
  targetUrl: string;
  fetchMode: FetchMode;
  backendReachable: boolean | null;
  portalReachable: boolean;
  sessionStatus: SessionStatus;
  lastLiveSuccessAtMillis: number | null;
  errorCode: PortalErrorCode | null;
  errorStage: DiagnosticStageName | null;
  errorMessage: string | null;
  isBusy: boolean;
  isRunningDiagnostics: boolean;
  diagnosticsReport: PortalDiagnosticsReport | null;
  onRetry: () => void;
  onResetSession: () => void;
  onOpenOfficialPortal: () => void;
  onRunDiagnostics: () => void;
  onImportDocument: () => void;
}

function formatTimestamp(ms: number | null, neverLabel: string): string {
  if (!ms || ms <= 0) return neverLabel;
  try {
    return new Date(ms).toLocaleString();
  } catch {
    return neverLabel;
  }
}

function sessionStatusLabel(status: SessionStatus, strings: AppStrings): string {
  switch (status) {
    case 'active':
      return strings.sessionStatusActive;
    case 'expired':
      return strings.sessionStatusExpired;
    case 'captcha_required':
      return strings.sessionStatusCaptcha;
    case 'reset':
      return strings.sessionStatusReset;
    default:
      return strings.sessionStatusUninitialized;
  }
}

function fetchModeLabel(mode: FetchMode, strings: AppStrings): string {
  switch (mode) {
    case 'official_portal':
      return strings.fetchModeOfficial;
    case 'browser_assisted':
      return strings.fetchModeAssisted;
    default:
      return strings.fetchModeBackend;
  }
}

function stageLabel(stage: DiagnosticStageName, strings: AppStrings): string {
  switch (stage) {
    case 'dns':
      return strings.diagStageDns;
    case 'tcp':
      return strings.diagStageTcp;
    case 'tls':
      return strings.diagStageTls;
    case 'https':
      return strings.diagStageHttps;
    case 'redirect':
      return strings.diagStageRedirect;
    case 'content':
      return strings.diagStageContent;
  }
}

export function SmartFetchErrorPanel({
  strings,
  targetUrl,
  fetchMode,
  backendReachable,
  portalReachable,
  sessionStatus,
  lastLiveSuccessAtMillis,
  errorCode,
  errorStage,
  errorMessage,
  isBusy,
  isRunningDiagnostics,
  diagnosticsReport,
  onRetry,
  onResetSession,
  onOpenOfficialPortal,
  onRunDiagnostics,
  onImportDocument,
}: SmartFetchErrorPanelProps) {
  const [showDetails, setShowDetails] = useState(false);
  const effectiveCode = diagnosticsReport?.primaryErrorCode ?? errorCode;
  const effectiveStage = diagnosticsReport?.failingStage ?? errorStage;
  const effectiveExplanation =
    errorMessage || diagnosticsReport?.explanation || strings.lookupNetworkNote;

  const backendLabel =
    backendReachable === true
      ? strings.statusOnline
      : backendReachable === false
        ? strings.statusOffline
        : strings.statusChecking;

  const portalLabel = portalReachable ? strings.statusOnline : strings.statusUnreachable;
  const connectionLabel = portalReachable
    ? strings.statusConnected
    : effectiveCode || strings.statusDisconnected;

  return (
    <section
      data-testid="smart-fetch-error-panel"
      className="space-y-4 rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5 shadow-sm"
    >
      {/* Header */}
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="flex items-start gap-3">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[var(--color-error-container)] text-[var(--color-on-error-container)]">
            <CloudOff className="h-5 w-5" aria-hidden="true" />
          </div>
          <div className="space-y-1">
            <h2 className="font-display text-base font-bold text-[var(--color-on-surface)]">
              {strings.lookupErrorTitle}
            </h2>
            <div className="flex flex-wrap items-center gap-2 text-xs">
              {effectiveCode && (
                <span
                  data-testid="smart-fetch-error-code"
                  className="inline-flex items-center gap-1 rounded-md border border-[var(--color-error)]/30 bg-[var(--color-error-container)] px-2 py-0.5 font-mono text-[11px] font-bold text-[var(--color-on-error-container)]"
                >
                  <ShieldAlert className="h-3 w-3" aria-hidden="true" />
                  <span>{effectiveCode}</span>
                </span>
              )}
              {effectiveStage && (
                <span className="inline-flex items-center rounded-md border border-[var(--color-outline)] bg-[var(--color-surface-variant)] px-2 py-0.5 text-[11px] font-semibold text-[var(--color-on-surface-variant)]">
                  {strings.diagFailingStageLabel}: {stageLabel(effectiveStage, strings)}
                </span>
              )}
              {diagnosticsReport?.correlationId && (
                <span className="inline-flex items-center rounded-md border border-[var(--color-outline-variant)] bg-[var(--color-background)] px-2 py-0.5 font-mono text-[10px] text-[var(--color-on-surface-variant)]">
                  ID: {diagnosticsReport.correlationId}
                </span>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Actual Error Explanation */}
      <div className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-primary-container)]/35 px-3.5 py-2.5 text-xs leading-relaxed text-[var(--color-on-surface)]">
        <span className="font-bold text-[var(--color-primary)]">
          {strings.statusErrorExplanationLabel}:{' '}
        </span>
        <span>{effectiveExplanation}</span>
      </div>

      {/* Expandable Technical Details */}
      <div className="space-y-2.5">
        <button
          type="button"
          data-testid="error-panel-details-toggle"
          aria-expanded={showDetails}
          onClick={() => setShowDetails((prev) => !prev)}
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[var(--color-on-surface-variant)] hover:text-[var(--color-primary)]"
        >
          {showDetails ? (
            <ChevronUp className="h-3.5 w-3.5" aria-hidden="true" />
          ) : (
            <ChevronDown className="h-3.5 w-3.5" aria-hidden="true" />
          )}
          <span>{showDetails ? 'Hide technical details' : 'Technical details'}</span>
        </button>

        {showDetails && (
          <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
            <div className="rounded-xl border border-[var(--color-outline-variant)] bg-[var(--color-background)] px-3 py-2.5">
              <p className="text-[11px] font-semibold text-[var(--color-on-surface-variant)]">
                {strings.statusConnectionLabel}
              </p>
              <p className="mt-0.5 text-xs font-bold text-[var(--color-error)]">{connectionLabel}</p>
            </div>

            <div className="rounded-xl border border-[var(--color-outline-variant)] bg-[var(--color-background)] px-3 py-2.5">
              <p className="text-[11px] font-semibold text-[var(--color-on-surface-variant)]">
                {strings.statusFetchModeLabel}
              </p>
              <p className="mt-0.5 text-xs font-bold text-[var(--color-primary)]">
                {fetchModeLabel(fetchMode, strings)}
              </p>
            </div>

            <div className="rounded-xl border border-[var(--color-outline-variant)] bg-[var(--color-background)] px-3 py-2.5">
              <p className="text-[11px] font-semibold text-[var(--color-on-surface-variant)]">
                {strings.statusBackendLabel}
              </p>
              <p
                data-testid="status-backend-connectivity"
                className={`mt-0.5 inline-flex items-center gap-1 text-xs font-bold ${
                  backendReachable === true
                    ? 'text-[var(--color-primary)]'
                    : backendReachable === false
                      ? 'text-[var(--color-error)]'
                      : 'text-[var(--color-on-surface-variant)]'
                }`}
              >
                {backendReachable === true ? (
                  <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                ) : (
                  <AlertTriangle className="h-3.5 w-3.5" aria-hidden="true" />
                )}
                <span>{backendLabel}</span>
              </p>
            </div>

            <div className="rounded-xl border border-[var(--color-outline-variant)] bg-[var(--color-background)] px-3 py-2.5">
              <p className="text-[11px] font-semibold text-[var(--color-on-surface-variant)]">
                {strings.statusPortalLabel}
              </p>
              <p
                data-testid="status-portal-connectivity"
                className={`mt-0.5 text-xs font-bold ${
                  portalReachable ? 'text-[var(--color-primary)]' : 'text-[var(--color-error)]'
                }`}
              >
                {portalLabel}
              </p>
            </div>

            <div className="rounded-xl border border-[var(--color-outline-variant)] bg-[var(--color-background)] px-3 py-2.5">
              <p className="text-[11px] font-semibold text-[var(--color-on-surface-variant)]">
                {strings.statusSessionLabel}
              </p>
              <p
                data-testid="status-session-state"
                className="mt-0.5 text-xs font-bold text-[var(--color-on-surface)]"
              >
                {sessionStatusLabel(sessionStatus, strings)}
              </p>
            </div>

            <div className="rounded-xl border border-[var(--color-outline-variant)] bg-[var(--color-background)] px-3 py-2.5">
              <p className="text-[11px] font-semibold text-[var(--color-on-surface-variant)]">
                {strings.statusLastSuccessLabel}
              </p>
              <p className="tabular-nums mt-0.5 text-xs font-bold text-[var(--color-on-surface)]">
                {formatTimestamp(lastLiveSuccessAtMillis, strings.statusNeverLabel)}
              </p>
            </div>
          </div>
        )}
      </div>

      {/* 5 Required Action Buttons */}
      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          data-testid="error-panel-retry-btn"
          disabled={isBusy}
          onClick={onRetry}
          className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--color-primary)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-primary)] transition-opacity hover:opacity-95 disabled:opacity-50"
        >
          <RefreshCw className={`h-3.5 w-3.5 ${isBusy ? 'animate-spin' : ''}`} aria-hidden="true" />
          <span>{strings.actionRetry}</span>
        </button>

        <button
          type="button"
          data-testid="error-panel-reset-session-btn"
          disabled={isBusy}
          onClick={onResetSession}
          className="inline-flex items-center gap-1.5 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
        >
          <ShieldCheck className="h-3.5 w-3.5 text-[var(--color-primary)]" aria-hidden="true" />
          <span>{strings.resetSessionTokenAction}</span>
        </button>

        <button
          type="button"
          data-testid="error-panel-open-portal-btn"
          onClick={onOpenOfficialPortal}
          className="inline-flex items-center gap-1.5 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3.5 py-2 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-surface-variant)]"
        >
          <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
          <span>{strings.actionOpenOfficialPortal}</span>
        </button>

        <button
          type="button"
          data-testid="error-panel-run-diagnostics-btn"
          disabled={isRunningDiagnostics}
          onClick={onRunDiagnostics}
          className="inline-flex items-center gap-1.5 rounded-xl border border-[var(--color-secondary)]/45 bg-[var(--color-secondary-container)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-secondary-container)] hover:opacity-95 disabled:opacity-50"
        >
          <Activity
            className={`h-3.5 w-3.5 ${isRunningDiagnostics ? 'animate-pulse' : ''}`}
            aria-hidden="true"
          />
          <span>
            {isRunningDiagnostics ? strings.diagRunningLabel : strings.actionRunDiagnostics}
          </span>
        </button>

        <button
          type="button"
          data-testid="error-panel-import-doc-btn"
          onClick={onImportDocument}
          className="inline-flex items-center gap-1.5 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
        >
          <FileUp className="h-3.5 w-3.5 text-[var(--color-secondary)]" aria-hidden="true" />
          <span>{strings.actionImportRecord}</span>
        </button>
      </div>

      {/* Inline Target Hint */}
      <p className="truncate text-[11px] text-[var(--color-on-surface-variant)]">
        <a
          href={targetUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="font-medium text-[var(--color-primary)] underline decoration-dotted underline-offset-2"
        >
          {targetUrl}
        </a>
      </p>

      {/* Diagnostics Report Stage Table */}
      {diagnosticsReport && (
        <div
          data-testid="diagnostics-report-panel"
          className="space-y-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] p-4"
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 className="font-display text-xs font-bold uppercase tracking-wider text-[var(--color-primary)]">
              {strings.diagReportTitle}
            </h3>
            <span className="tabular-nums text-[11px] font-medium text-[var(--color-on-surface-variant)]">
              {diagnosticsReport.runtime} · {diagnosticsReport.totalDurationMs} ms
            </span>
          </div>

          {diagnosticsReport.dnsAddresses.length > 0 && (
            <p className="font-mono text-[11px] text-[var(--color-on-surface-variant)]">
              DNS: {diagnosticsReport.host} → {diagnosticsReport.dnsAddresses.join(', ')}
            </p>
          )}

          <div className="overflow-x-auto">
            <table className="w-full border-collapse text-left text-xs">
              <thead>
                <tr className="border-b border-[var(--color-outline)] text-[11px] text-[var(--color-on-surface-variant)]">
                  <th className="py-1.5 pr-3 font-semibold">{strings.diagColStage}</th>
                  <th className="py-1.5 pr-3 font-semibold">{strings.diagColResult}</th>
                  <th className="py-1.5 pr-3 font-semibold">{strings.diagColTime}</th>
                  <th className="py-1.5 font-semibold">{strings.diagColDetail}</th>
                </tr>
              </thead>
              <tbody>
                {diagnosticsReport.stages.map((st, idx) => (
                  <tr
                    key={`${st.stage}-${idx}`}
                    className="border-b border-[var(--color-outline-variant)]/70 last:border-b-0"
                  >
                    <td className="py-2 pr-3 font-semibold text-[var(--color-on-surface)]">
                      {stageLabel(st.stage, strings)}
                    </td>
                    <td className="py-2 pr-3 whitespace-nowrap">
                      {st.ok ? (
                        <span className="inline-flex items-center gap-1 font-semibold text-[var(--color-primary)]">
                          <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                          <span>{strings.diagPass}</span>
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1 font-semibold text-[var(--color-error)]">
                          <XCircle className="h-3.5 w-3.5" aria-hidden="true" />
                          <span>{st.errorCode || strings.diagFail}</span>
                        </span>
                      )}
                    </td>
                    <td className="tabular-nums py-2 pr-3 whitespace-nowrap text-[var(--color-on-surface-variant)]">
                      {st.durationMs} ms
                    </td>
                    <td className="py-2 text-[var(--color-on-surface-variant)]">{st.detail}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </section>
  );
}
