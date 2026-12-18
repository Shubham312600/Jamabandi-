import { useState } from 'react';
import {
  ExternalLink,
  Languages,
  Monitor,
  Moon,
  RefreshCw,
  ShieldCheck,
  Sun,
  Timer,
} from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import type { AppLanguage, CaptchaTokenState } from '../shared/types.ts';
import type { AppTheme } from '../utils/storage.ts';
import { PORTAL_HOME_URL } from '../data/catalog.ts';
import { clampSyncTokenTimerSeconds } from '../utils/calculator.ts';

interface SettingsScreenProps {
  strings: AppStrings;
  language: AppLanguage;
  theme: AppTheme;
  desktopViewport: boolean;
  syncTokenTimerSeconds: number;
  tokenState: CaptchaTokenState;
  onSelectLanguage: (lang: AppLanguage) => void;
  onSelectTheme: (theme: AppTheme) => void;
  onToggleDesktopViewport: (enabled: boolean) => void;
  onUpdateSyncTokenTimer: (seconds: number) => void;
  onResetSessionToken: () => void;
}

export function SettingsScreen({
  strings,
  language,
  theme,
  desktopViewport,
  syncTokenTimerSeconds,
  tokenState,
  onSelectLanguage,
  onSelectTheme,
  onToggleDesktopViewport,
  onUpdateSyncTokenTimer,
  onResetSessionToken,
}: SettingsScreenProps) {
  const [draftCustomSeconds, setDraftCustomSeconds] = useState<string | null>(null);
  const customSecondsInput =
    draftCustomSeconds !== null
      ? draftCustomSeconds
      : syncTokenTimerSeconds > 0
        ? String(syncTokenTimerSeconds)
        : '';

  const timerPresets: { seconds: number; label: string }[] = [
    { seconds: 0, label: strings.syncTokenTimerOff },
    { seconds: 30, label: '30s' },
    { seconds: 60, label: '1m' },
    { seconds: 120, label: '2m' },
    { seconds: 300, label: '5m' },
  ];

  const handleApplyCustomTimer = (e: React.FormEvent) => {
    e.preventDefault();
    const parsed = Number.parseInt(customSecondsInput, 10);
    if (Number.isNaN(parsed)) return;
    setDraftCustomSeconds(null);
    onUpdateSyncTokenTimer(clampSyncTokenTimerSeconds(parsed));
  };

  return (
    <div className="mx-auto max-w-4xl space-y-6 px-4 py-6 pb-24 md:pb-10">
      <div>
        <h1 className="font-display text-2xl font-bold text-[var(--color-primary)]">
          {strings.settingsTitle}
        </h1>
        <p className="text-sm text-[var(--color-on-surface-variant)]">{strings.settingsSubtitle}</p>
      </div>

      {/* Preferences & Settings Card */}
      <section className="divide-y divide-[var(--color-outline-variant)] rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)]">
        {/* Language */}
        <div className="flex flex-wrap items-center justify-between gap-3 p-4">
          <div className="flex items-start gap-3">
            <Languages className="mt-0.5 h-5 w-5 text-[var(--color-primary)]" />
            <div>
              <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                {strings.languageSettingTitle}
              </h2>
              <p className="text-xs text-[var(--color-on-surface-variant)]">
                {strings.languageSettingSubtitle}
              </p>
            </div>
          </div>
          <div className="flex gap-2">
            {(['en', 'hi'] as AppLanguage[]).map((lang) => (
              <button
                key={lang}
                type="button"
                data-testid={`settings-lang-${lang}`}
                onClick={() => onSelectLanguage(lang)}
                className={`rounded-lg border px-3 py-1.5 text-xs font-semibold ${
                  language === lang
                    ? 'border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                    : 'border-[var(--color-outline)] bg-[var(--color-background)]'
                }`}
              >
                {lang === 'en' ? 'English' : 'हिन्दी'}
              </button>
            ))}
          </div>
        </div>

        {/* Theme */}
        <div className="flex flex-wrap items-center justify-between gap-3 p-4">
          <div className="flex items-start gap-3">
            {theme === 'dark' ? (
              <Moon className="mt-0.5 h-5 w-5 text-[var(--color-secondary)]" />
            ) : (
              <Sun className="mt-0.5 h-5 w-5 text-[var(--color-secondary)]" />
            )}
            <div>
              <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                {strings.themeSettingTitle}
              </h2>
              <p className="text-xs text-[var(--color-on-surface-variant)]">
                {strings.themeSettingSubtitle}
              </p>
            </div>
          </div>
          <div className="flex gap-2">
            {(['light', 'dark'] as AppTheme[]).map((mode) => (
              <button
                key={mode}
                type="button"
                data-testid={`settings-theme-${mode}`}
                onClick={() => onSelectTheme(mode)}
                className={`rounded-lg border px-3 py-1.5 text-xs font-semibold ${
                  theme === mode
                    ? 'border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                    : 'border-[var(--color-outline)] bg-[var(--color-background)]'
                }`}
              >
                {mode === 'light' ? strings.themeLightLabel : strings.themeDarkLabel}
              </button>
            ))}
          </div>
        </div>

        {/* Wide Table / Desktop View */}
        <div className="flex items-center justify-between gap-4 p-4">
          <div className="flex items-start gap-3">
            <Monitor className="mt-0.5 h-5 w-5 text-[var(--color-primary)]" />
            <div>
              <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                {strings.desktopSettingTitle}
              </h2>
              <p className="text-xs text-[var(--color-on-surface-variant)]">
                {strings.desktopSettingSubtitle}
              </p>
            </div>
          </div>
          <button
            type="button"
            role="switch"
            aria-checked={desktopViewport}
            aria-label={strings.desktopSettingTitle}
            data-testid="settings-desktop-switch"
            onClick={() => onToggleDesktopViewport(!desktopViewport)}
            className={`relative h-6 w-11 shrink-0 rounded-full transition-colors ${
              desktopViewport ? 'bg-[var(--color-primary)]' : 'bg-[var(--color-outline)]'
            }`}
          >
            <span
              className={`block h-5 w-5 rounded-full bg-white shadow transition-transform ${
                desktopViewport ? 'translate-x-5' : 'translate-x-0.5'
              }`}
            />
          </button>
        </div>

        {/* Active Session Token */}
        <div className="flex flex-wrap items-center justify-between gap-3 p-4">
          <div className="flex items-start gap-3">
            <ShieldCheck className="mt-0.5 h-5 w-5 text-[var(--color-primary)]" />
            <div>
              <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                {strings.captchaTokenLabel}
              </h2>
              <p className="tabular-nums text-xs text-[var(--color-on-surface-variant)]">
                {tokenState.token} · #{tokenState.refreshCount}
              </p>
            </div>
          </div>
          <button
            type="button"
            data-testid="settings-reset-token-btn"
            onClick={onResetSessionToken}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-1.5 text-xs font-semibold hover:bg-[var(--color-surface-variant)]"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            <span>{strings.resetSessionTokenAction}</span>
          </button>
        </div>

        {/* Custom Sync Token Refresh Timer */}
        <div className="space-y-3 p-4">
          <div className="flex items-start gap-3">
            <Timer className="mt-0.5 h-5 w-5 text-[var(--color-secondary)]" />
            <div>
              <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                {strings.syncTokenTimerTitle}
              </h2>
              <p className="text-xs text-[var(--color-on-surface-variant)]">
                {strings.syncTokenTimerSubtitle}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap gap-2 pl-8">
            {timerPresets.map((preset) => (
              <button
                key={preset.seconds}
                type="button"
                data-testid={`settings-timer-preset-${preset.seconds}`}
                onClick={() => {
                  setDraftCustomSeconds(null);
                  onUpdateSyncTokenTimer(preset.seconds);
                }}
                className={`rounded-lg border px-3 py-1.5 text-xs font-semibold transition-colors ${
                  syncTokenTimerSeconds === preset.seconds
                    ? 'border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                    : 'border-[var(--color-outline)] bg-[var(--color-background)] hover:bg-[var(--color-surface-variant)]'
                }`}
              >
                {preset.label}
              </button>
            ))}
          </div>

          <form onSubmit={handleApplyCustomTimer} className="flex flex-wrap items-center gap-2 pl-8">
            <label htmlFor="custom-sync-timer-input" className="sr-only">
              {strings.syncTokenTimerCustomHint}
            </label>
            <input
              id="custom-sync-timer-input"
              data-testid="settings-timer-custom-input"
              type="text"
              inputMode="numeric"
              value={customSecondsInput}
              onChange={(e) =>
                setDraftCustomSeconds(e.target.value.replace(/[^0-9]/g, '').slice(0, 4))
              }
              placeholder={strings.syncTokenTimerCustomHint}
              className="tabular-nums w-48 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-1.5 text-xs font-semibold focus:border-[var(--color-primary)] focus:outline-none"
            />
            <button
              type="submit"
              data-testid="settings-timer-apply-btn"
              className="rounded-lg bg-[var(--color-primary)] px-3.5 py-1.5 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95"
            >
              {strings.syncTokenTimerApply}
            </button>
          </form>
        </div>
      </section>

      {/* Official Source Link */}
      <a
        href={PORTAL_HOME_URL}
        target="_blank"
        rel="noopener noreferrer"
        className="flex items-center justify-between gap-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface-variant)]/60 p-4 transition-colors hover:border-[var(--color-primary)]"
      >
        <div>
          <p className="text-sm font-bold text-[var(--color-primary)]">{strings.officialSourceLabel}</p>
          <p className="mt-0.5 text-xs text-[var(--color-on-surface-variant)]">{strings.transparencyBody}</p>
        </div>
        <ExternalLink className="h-4 w-4 shrink-0 text-[var(--color-primary)]" />
      </a>
    </div>
  );
}
