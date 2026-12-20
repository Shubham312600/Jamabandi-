import {
  Activity,
  Archive,
  Clock,
  Pause,
  Play,
  RefreshCw,
  X,
} from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import type { PortalSectionId, ResilienceMeta, RetryQueueItem } from '../shared/types.ts';
import { formatSnapshotAge } from '../utils/resilience.ts';
import { formatCountdownMmSs } from '../utils/calculator.ts';

interface ResilienceBannerProps {
  strings: AppStrings;
  resilience: ResilienceMeta | null;
  retryItem: RetryQueueItem | null;
  retryCountdownSeconds: number | null;
  isBusy: boolean;
  onQueueRetry: () => void;
  onRetryNow: () => void;
  onTogglePause: () => void;
  onCancelRetry: () => void;
}

export function ResilienceBanner({
  strings,
  resilience,
  retryItem,
  retryCountdownSeconds,
  isBusy,
  onQueueRetry,
  onRetryNow,
  onTogglePause,
  onCancelRetry,
}: ResilienceBannerProps) {
  const isSnapshot =
    resilience?.source === 'stale_cache' || resilience?.source === 'browser_cache';
  const showLiveFailover = resilience?.source === 'live' && Boolean(resilience.failoverHostUsed);
  const showCircuitBanner = resilience?.circuitState === 'open' && !isSnapshot && !retryItem;

  if (!isSnapshot && !retryItem && !showLiveFailover && !showCircuitBanner) {
    return null;
  }

  return (
    <div className="space-y-2.5" data-testid="resilience-banner-container">
      {/* Live Failover Confirmation */}
      {showLiveFailover && (
        <div
          role="status"
          className="flex flex-wrap items-center gap-2 rounded-xl border border-[var(--color-primary)]/30 bg-[var(--color-primary-container)]/50 px-3.5 py-2 text-xs font-medium text-[var(--color-on-primary-container)]"
        >
          <Activity className="h-3.5 w-3.5 shrink-0" />
          <span>
            {strings.resilienceLiveReady} · {strings.resilienceFailoverPrefix}{' '}
            <strong className="font-semibold">{resilience?.failoverHostUsed}</strong>
          </span>
        </div>
      )}

      {/* Cached Snapshot Fallback Notice */}
      {isSnapshot && (
        <div
          role="status"
          data-testid="snapshot-fallback-banner"
          className="space-y-2 rounded-xl border border-[var(--color-secondary)]/45 bg-[var(--color-secondary-container)]/85 p-3.5 text-[var(--color-on-secondary-container)]"
        >
          <div className="flex flex-wrap items-start justify-between gap-2.5">
            <div className="flex items-start gap-2.5">
              <Archive className="mt-0.5 h-4 w-4 shrink-0" />
              <div className="space-y-0.5">
                <div className="flex flex-wrap items-center gap-2">
                  <p className="text-xs font-bold">{strings.resilienceSnapshotTitle}</p>
                  {typeof resilience?.cacheAgeSeconds === 'number' && (
                    <span className="tabular-nums rounded border border-[var(--color-on-secondary-container)]/25 bg-[var(--color-surface)]/70 px-1.5 py-0.5 text-[10px] font-semibold">
                      {formatSnapshotAge(resilience.cacheAgeSeconds)} ago
                    </span>
                  )}
                </div>
                <p className="text-xs leading-relaxed opacity-90">
                  {strings.resilienceSnapshotBody}
                </p>
                <p className="text-[11px] font-semibold opacity-85">
                  {strings.resilienceSnapshotReadOnlyHint}
                </p>
              </div>
            </div>

            {!retryItem && (
              <button
                type="button"
                data-testid="snapshot-queue-retry-btn"
                onClick={onQueueRetry}
                className="inline-flex shrink-0 items-center gap-1.5 rounded-lg bg-[var(--color-primary)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95"
              >
                <Clock className="h-3.5 w-3.5" />
                <span>{strings.resilienceQueueBtn}</span>
              </button>
            )}
          </div>
        </div>
      )}

      {/* Circuit Breaker Cooldown Notice */}
      {showCircuitBanner && (
        <div
          role="status"
          className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[var(--color-secondary)]/40 bg-[var(--color-secondary-container)]/70 px-3.5 py-2.5 text-xs font-medium text-[var(--color-on-secondary-container)]"
        >
          <span>{strings.resilienceCircuitOpenNote}</span>
          <button
            type="button"
            onClick={onQueueRetry}
            className="inline-flex shrink-0 items-center gap-1.5 rounded-lg bg-[var(--color-primary)] px-3 py-1 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95"
          >
            <Clock className="h-3.5 w-3.5" />
            <span>{strings.resilienceQueueBtn}</span>
          </button>
        </div>
      )}

      {/* Active Auto-Retry Queue Bar */}
      {retryItem && (
        <div
          role="status"
          data-testid="auto-retry-queue-bar"
          className={`flex flex-wrap items-center justify-between gap-3 rounded-xl border px-3.5 py-3 text-xs ${
            retryItem.status === 'failed'
              ? 'border-[var(--color-error)]/40 bg-[var(--color-error-container)]/80 text-[var(--color-on-error-container)]'
              : 'border-[var(--color-primary)]/35 bg-[var(--color-surface)] text-[var(--color-on-surface)]'
          }`}
        >
          <div className="flex min-w-0 items-center gap-2.5">
            <RefreshCw
              className={`h-4 w-4 shrink-0 text-[var(--color-primary)] ${
                retryItem.status === 'probing' || (retryItem.status === 'waiting' && isBusy)
                  ? 'animate-spin'
                  : ''
              }`}
            />
            <div className="min-w-0">
              <p className="truncate font-semibold">
                {retryItem.status === 'paused'
                  ? strings.resilienceQueuePausedTitle
                  : retryItem.status === 'failed'
                    ? strings.resilienceQueueFailedTitle
                    : strings.resilienceQueueActiveTitle}
                {' · '}
                {strings.services[retryItem.sectionId as Exclude<PortalSectionId, 'home'>]?.title ||
                  retryItem.label}
              </p>
              <p className="tabular-nums text-[11px] text-[var(--color-on-surface-variant)]">
                {strings.resilienceQueueAttemptPrefix} {retryItem.attempts}/{retryItem.maxAttempts}
                {retryItem.status === 'waiting' && retryCountdownSeconds !== null
                  ? ` · ${strings.resilienceQueueNextIn} ${formatCountdownMmSs(retryCountdownSeconds)}`
                  : ''}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              data-testid="retry-queue-try-now-btn"
              onClick={onRetryNow}
              disabled={isBusy}
              className="inline-flex items-center gap-1 rounded-lg bg-[var(--color-primary)] px-2.5 py-1.5 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95 disabled:opacity-50"
            >
              <RefreshCw className="h-3 w-3" />
              <span>{strings.resilienceQueueTryNow}</span>
            </button>
            {retryItem.status !== 'failed' && (
              <button
                type="button"
                data-testid="retry-queue-pause-btn"
                onClick={onTogglePause}
                className="inline-flex items-center gap-1 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-2.5 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
              >
                {retryItem.status === 'paused' ? (
                  <>
                    <Play className="h-3 w-3" />
                    <span>{strings.resilienceQueueResume}</span>
                  </>
                ) : (
                  <>
                    <Pause className="h-3 w-3" />
                    <span>{strings.resilienceQueuePause}</span>
                  </>
                )}
              </button>
            )}
            <button
              type="button"
              data-testid="retry-queue-cancel-btn"
              onClick={onCancelRetry}
              aria-label={strings.resilienceQueueCancel}
              className="inline-flex items-center gap-1 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-2 py-1.5 text-xs font-semibold text-[var(--color-on-surface-variant)] hover:text-[var(--color-error)]"
            >
              <X className="h-3.5 w-3.5" />
              <span className="hidden sm:inline">{strings.resilienceQueueCancel}</span>
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
