import { RefreshCw, Settings, Timer } from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import type { CaptchaTokenState } from '../shared/types.ts';

interface TokenRefreshDialogProps {
  strings: AppStrings;
  tokenState: CaptchaTokenState;
  intervalSeconds: number;
  onRefreshNow: () => void;
  onSnooze: () => void;
  onOpenSettings: () => void;
}

export function TokenRefreshDialog({
  strings,
  tokenState,
  intervalSeconds,
  onRefreshNow,
  onSnooze,
  onOpenSettings,
}: TokenRefreshDialogProps) {
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="token-refresh-dialog-title"
      data-testid="token-refresh-popup"
    >
      <div className="w-full max-w-md rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5 shadow-xl">
        <div className="mb-3 flex items-start gap-3">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[var(--color-secondary-container)] text-[var(--color-on-secondary-container)]">
            <Timer className="h-5 w-5" />
          </div>
          <div>
            <h2
              id="token-refresh-dialog-title"
              className="font-display text-lg font-bold text-[var(--color-on-surface)]"
            >
              {strings.syncTokenPopupTitle}
            </h2>
            <p className="tabular-nums text-xs text-[var(--color-on-surface-variant)]">
              {strings.captchaTokenLabel}: {tokenState.token} · #{tokenState.refreshCount} ·{' '}
              {intervalSeconds}s
            </p>
          </div>
        </div>

        <p className="mb-5 text-sm leading-relaxed text-[var(--color-on-surface-variant)]">
          {strings.syncTokenPopupBody}
        </p>

        <div className="flex flex-wrap items-center justify-between gap-2">
          <button
            type="button"
            onClick={onOpenSettings}
            className="inline-flex items-center gap-1.5 rounded-lg px-2.5 py-2 text-xs font-medium text-[var(--color-on-surface-variant)] hover:bg-[var(--color-surface-variant)]"
          >
            <Settings className="h-3.5 w-3.5" />
            <span>{strings.syncTokenPopupSettings}</span>
          </button>

          <div className="flex items-center gap-2">
            <button
              type="button"
              data-testid="token-popup-snooze-btn"
              onClick={onSnooze}
              className="rounded-lg border border-[var(--color-outline)] px-3.5 py-2 text-sm font-medium text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
            >
              {strings.syncTokenPopupSnooze}
            </button>
            <button
              type="button"
              data-testid="token-popup-refresh-btn"
              onClick={onRefreshNow}
              className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--color-primary)] px-4 py-2 text-sm font-semibold text-[var(--color-on-primary)] hover:opacity-95"
            >
              <RefreshCw className="h-4 w-4" />
              <span>{strings.syncTokenPopupRefreshNow}</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
