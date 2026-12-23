import { useState } from 'react';
import {
  Archive,
  Clock,
  ExternalLink,
  Languages,
  Monitor,
  Moon,
  RefreshCw,
  RotateCcw,
  ShieldCheck,
  Sun,
  Timer,
} from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import type { AppLanguage, CaptchaTokenState } from '../shared/types.ts';
import type { AppTheme } from '../utils/storage.ts';
import type { User } from 'firebase/auth';
import type { DriveFileItem } from '../services/googleAuthDrive.ts';
import type { PickedDriveFile } from '../utils/cloudValidation.ts';
import { GoogleAccountDriveCard } from '../components/GoogleAccountDriveCard.tsx';
import { PORTAL_HOME_URL } from '../data/catalog.ts';
import { clampSyncTokenTimerSeconds } from '../utils/calculator.ts';

interface SettingsScreenProps {
  strings: AppStrings;
  language: AppLanguage;
  theme: AppTheme;
  desktopViewport: boolean;
  autoFallbackSnapshot: boolean;
  autoQueueOnTraffic: boolean;
  syncTokenTimerSeconds: number;
  tokenState: CaptchaTokenState;
  isRefreshingToken?: boolean;
  onSelectLanguage: (lang: AppLanguage) => void;
  onSelectTheme: (theme: AppTheme) => void;
  onToggleDesktopViewport: (enabled: boolean) => void;
  onToggleAutoFallbackSnapshot: (enabled: boolean) => void;
  onToggleAutoQueueOnTraffic: (enabled: boolean) => void;
  onUpdateSyncTokenTimer: (seconds: number) => void;
  onResetSessionToken: () => void;
  onResetDefaults: () => void;
  authUser: User | null;
  isCheckingAuth: boolean;
  isSigningIn: boolean;
  authNotice: string | null;
  driveFiles: DriveFileItem[];
  pickedDriveFiles: PickedDriveFile[];
  isLoadingDriveFiles: boolean;
  driveError: string | null;
  isUploadingToDrive: boolean;
  isOpeningPicker: boolean;
  isSyncingCloud: boolean;
  cloudSyncStatus: string | null;
  cloudSyncError: string | null;
  onGoogleSignIn: () => Promise<void>;
  onGoogleSignOut: () => Promise<void>;
  onRefreshDriveFiles: () => Promise<void>;
  onUploadFileToDrive: (file: File) => Promise<void>;
  onDeleteDriveFile: (fileId: string) => Promise<void>;
  onOpenGooglePicker: () => Promise<void>;
  onRemovePickedDriveFile: (linkId: string) => Promise<void>;
  onSyncCloudNow: () => Promise<void>;
}

export function SettingsScreen({
  strings,
  language,
  theme,
  desktopViewport,
  autoFallbackSnapshot,
  autoQueueOnTraffic,
  syncTokenTimerSeconds,
  tokenState,
  isRefreshingToken = false,
  onSelectLanguage,
  onSelectTheme,
  onToggleDesktopViewport,
  onToggleAutoFallbackSnapshot,
  onToggleAutoQueueOnTraffic,
  onUpdateSyncTokenTimer,
  onResetSessionToken,
  onResetDefaults,
  authUser,
  isCheckingAuth,
  isSigningIn,
  authNotice,
  driveFiles,
  pickedDriveFiles,
  isLoadingDriveFiles,
  driveError,
  isUploadingToDrive,
  isOpeningPicker,
  isSyncingCloud,
  cloudSyncStatus,
  cloudSyncError,
  onGoogleSignIn,
  onGoogleSignOut,
  onRefreshDriveFiles,
  onUploadFileToDrive,
  onDeleteDriveFile,
  onOpenGooglePicker,
  onRemovePickedDriveFile,
  onSyncCloudNow,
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

  const trimmedCustom = customSecondsInput.trim();
  const parsedCustom = Number.parseInt(trimmedCustom, 10);
  const canApplyCustom = trimmedCustom.length > 0 && !Number.isNaN(parsedCustom);

  const handleApplyCustomTimer = (e: React.FormEvent) => {
    e.preventDefault();
    if (!canApplyCustom) return;
    setDraftCustomSeconds(null);
    onUpdateSyncTokenTimer(clampSyncTokenTimerSeconds(parsedCustom));
  };

  return (
    <div className="mx-auto max-w-6xl px-4 py-6 pb-24 md:pb-10">
      <div className="grid gap-6 lg:grid-cols-[300px_1fr] lg:items-start">
        {/* Left Summary Column */}
        <aside className="space-y-4">
          <div>
            <h1 className="font-display text-2xl font-bold tracking-tight text-[var(--color-primary)]">
              {strings.settingsTitle}
            </h1>
            <p className="mt-1 text-sm leading-relaxed text-[var(--color-on-surface-variant)]">
              {strings.settingsSubtitle}
            </p>
          </div>

          <div className="divide-y divide-[var(--color-outline-variant)] rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] px-4 py-1 text-xs">
            <div className="flex items-center justify-between py-2.5">
              <span className="text-[var(--color-on-surface-variant)]">
                {strings.languageSettingTitle}
              </span>
              <span className="font-semibold text-[var(--color-on-surface)]">
                {language === 'en' ? 'English' : 'हिन्दी'}
              </span>
            </div>
            <div className="flex items-center justify-between py-2.5">
              <span className="text-[var(--color-on-surface-variant)]">
                {strings.themeSettingTitle}
              </span>
              <span className="font-semibold text-[var(--color-on-surface)]">
                {theme === 'light' ? strings.themeLightLabel : strings.themeDarkLabel}
              </span>
            </div>
            <div className="flex items-center justify-between py-2.5">
              <span className="text-[var(--color-on-surface-variant)]">
                {strings.desktopSettingTitle}
              </span>
              <span className="font-semibold text-[var(--color-on-surface)]">
                {desktopViewport ? strings.layoutWideLabel : strings.layoutCompactLabel}
              </span>
            </div>
            <div className="flex items-center justify-between py-2.5">
              <span className="text-[var(--color-on-surface-variant)]">
                {strings.syncTokenTimerTitle}
              </span>
              <span className="tabular-nums font-semibold text-[var(--color-on-surface)]">
                {syncTokenTimerSeconds > 0 ? `${syncTokenTimerSeconds}s` : strings.syncTokenTimerOff}
              </span>
            </div>
          </div>

          <a
            href={PORTAL_HOME_URL}
            target="_blank"
            rel="noopener noreferrer"
            className="flex items-start justify-between gap-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4 transition-colors hover:border-[var(--color-primary)]"
          >
            <div className="min-w-0">
              <p className="text-xs font-bold text-[var(--color-primary)]">
                {strings.officialSourceLabel}
              </p>
              <p className="mt-1 text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
                {strings.transparencyBody}
              </p>
            </div>
            <ExternalLink
              className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-primary)]"
              aria-hidden="true"
            />
          </a>
        </aside>

        {/* Right Column: Google Account & Drive + Settings Sheet */}
        <div className="space-y-6">
          <GoogleAccountDriveCard
            language={language}
            user={authUser}
            isCheckingAuth={isCheckingAuth}
            isSigningIn={isSigningIn}
            authNotice={authNotice}
            driveFiles={driveFiles}
            pickedDriveFiles={pickedDriveFiles}
            isLoadingFiles={isLoadingDriveFiles}
            driveError={driveError}
            isUploading={isUploadingToDrive}
            isOpeningPicker={isOpeningPicker}
            isSyncingCloud={isSyncingCloud}
            cloudSyncStatus={cloudSyncStatus}
            cloudSyncError={cloudSyncError}
            onSignIn={onGoogleSignIn}
            onSignOut={onGoogleSignOut}
            onRefreshFiles={onRefreshDriveFiles}
            onUploadFile={onUploadFileToDrive}
            onDeleteFile={onDeleteDriveFile}
            onOpenPicker={onOpenGooglePicker}
            onRemovePickedFile={onRemovePickedDriveFile}
            onSyncCloudNow={onSyncCloudNow}
          />
          <section className="divide-y divide-[var(--color-outline-variant)] rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)]">
          {/* Language */}
          <div className="flex flex-wrap items-center justify-between gap-3 p-4 sm:p-5">
            <div className="flex items-start gap-3">
              <Languages
                className="mt-0.5 h-5 w-5 shrink-0 text-[var(--color-primary)]"
                aria-hidden="true"
              />
              <div>
                <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                  {strings.languageSettingTitle}
                </h2>
                <p className="text-xs text-[var(--color-on-surface-variant)]">
                  {strings.languageSettingSubtitle}
                </p>
              </div>
            </div>

            <div
              role="group"
              aria-label={strings.languageSettingTitle}
              className="inline-flex rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] p-0.5"
            >
              {(['en', 'hi'] as AppLanguage[]).map((lang) => (
                <button
                  key={lang}
                  type="button"
                  data-testid={`settings-lang-${lang}`}
                  aria-pressed={language === lang}
                  onClick={() => onSelectLanguage(lang)}
                  className={`whitespace-nowrap rounded-md px-3 py-1.5 text-xs font-semibold transition-colors ${
                    language === lang
                      ? 'bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                      : 'text-[var(--color-on-surface-variant)] hover:text-[var(--color-on-surface)]'
                  }`}
                >
                  {lang === 'en' ? 'English' : 'हिन्दी'}
                </button>
              ))}
            </div>
          </div>

          {/* Theme */}
          <div className="flex flex-wrap items-center justify-between gap-3 p-4 sm:p-5">
            <div className="flex items-start gap-3">
              {theme === 'dark' ? (
                <Moon
                  className="mt-0.5 h-5 w-5 shrink-0 text-[var(--color-secondary)]"
                  aria-hidden="true"
                />
              ) : (
                <Sun
                  className="mt-0.5 h-5 w-5 shrink-0 text-[var(--color-secondary)]"
                  aria-hidden="true"
                />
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

            <div
              role="group"
              aria-label={strings.themeSettingTitle}
              className="inline-flex rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] p-0.5"
            >
              {(['light', 'dark'] as AppTheme[]).map((mode) => (
                <button
                  key={mode}
                  type="button"
                  data-testid={`settings-theme-${mode}`}
                  aria-pressed={theme === mode}
                  onClick={() => onSelectTheme(mode)}
                  className={`whitespace-nowrap rounded-md px-3 py-1.5 text-xs font-semibold transition-colors ${
                    theme === mode
                      ? 'bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                      : 'text-[var(--color-on-surface-variant)] hover:text-[var(--color-on-surface)]'
                  }`}
                >
                  {mode === 'light' ? strings.themeLightLabel : strings.themeDarkLabel}
                </button>
              ))}
            </div>
          </div>

          {/* Portal Layout Width */}
          <div className="flex items-center justify-between gap-4 p-4 sm:p-5">
            <div className="flex items-start gap-3">
              <Monitor
                className="mt-0.5 h-5 w-5 shrink-0 text-[var(--color-primary)]"
                aria-hidden="true"
              />
              <div>
                <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                  {strings.desktopSettingTitle}
                </h2>
                <p className="text-xs text-[var(--color-on-surface-variant)]">
                  {strings.desktopSettingSubtitle}
                </p>
              </div>
            </div>

            <div className="flex items-center gap-2.5">
              <span className="text-xs font-semibold text-[var(--color-on-surface-variant)]">
                {desktopViewport ? strings.layoutWideLabel : strings.layoutCompactLabel}
              </span>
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
          </div>

          {/* Saved Snapshot Fallback */}
          <div className="flex items-center justify-between gap-4 p-4 sm:p-5">
            <div className="flex items-start gap-3">
              <Archive
                className="mt-0.5 h-5 w-5 shrink-0 text-[var(--color-primary)]"
                aria-hidden="true"
              />
              <div>
                <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                  {strings.resilienceFallbackSettingTitle}
                </h2>
                <p className="text-xs text-[var(--color-on-surface-variant)]">
                  {strings.resilienceFallbackSettingSubtitle}
                </p>
              </div>
            </div>

            <button
              type="button"
              role="switch"
              aria-checked={autoFallbackSnapshot}
              aria-label={strings.resilienceFallbackSettingTitle}
              data-testid="settings-fallback-snapshot-switch"
              onClick={() => onToggleAutoFallbackSnapshot(!autoFallbackSnapshot)}
              className={`relative h-6 w-11 shrink-0 rounded-full transition-colors ${
                autoFallbackSnapshot ? 'bg-[var(--color-primary)]' : 'bg-[var(--color-outline)]'
              }`}
            >
              <span
                className={`block h-5 w-5 rounded-full bg-white shadow transition-transform ${
                  autoFallbackSnapshot ? 'translate-x-5' : 'translate-x-0.5'
                }`}
              />
            </button>
          </div>

          {/* Auto-Queue on High Traffic */}
          <div className="flex items-center justify-between gap-4 p-4 sm:p-5">
            <div className="flex items-start gap-3">
              <Clock
                className="mt-0.5 h-5 w-5 shrink-0 text-[var(--color-secondary)]"
                aria-hidden="true"
              />
              <div>
                <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                  {strings.resilienceAutoQueueSettingTitle}
                </h2>
                <p className="text-xs text-[var(--color-on-surface-variant)]">
                  {strings.resilienceAutoQueueSettingSubtitle}
                </p>
              </div>
            </div>

            <button
              type="button"
              role="switch"
              aria-checked={autoQueueOnTraffic}
              aria-label={strings.resilienceAutoQueueSettingTitle}
              data-testid="settings-auto-queue-switch"
              onClick={() => onToggleAutoQueueOnTraffic(!autoQueueOnTraffic)}
              className={`relative h-6 w-11 shrink-0 rounded-full transition-colors ${
                autoQueueOnTraffic ? 'bg-[var(--color-primary)]' : 'bg-[var(--color-outline)]'
              }`}
            >
              <span
                className={`block h-5 w-5 rounded-full bg-white shadow transition-transform ${
                  autoQueueOnTraffic ? 'translate-x-5' : 'translate-x-0.5'
                }`}
              />
            </button>
          </div>

          {/* Active Session Token */}
          <div className="flex flex-wrap items-center justify-between gap-3 p-4 sm:p-5">
            <div className="flex items-start gap-3">
              <ShieldCheck
                className="mt-0.5 h-5 w-5 shrink-0 text-[var(--color-primary)]"
                aria-hidden="true"
              />
              <div>
                <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                  {strings.portalSessionMeta}
                </h2>
                <p className="tabular-nums text-xs text-[var(--color-on-surface-variant)]">
                  {tokenState.hasActiveSessionCookie
                    ? strings.sessionCookieActiveLabel
                    : strings.sessionCookieNoneLabel}
                  {` · CAPTCHA: ${(() => {
                    const st = tokenState.captchaState ?? 'not_requested';
                    const isHi = language === 'hi';
                    const labels: Record<typeof st, string> = {
                      not_requested: isHi ? 'अनुरोध नहीं' : 'Not requested',
                      challenge_available: isHi ? 'चुनौती उपलब्ध' : 'Challenge available',
                      user_input_required: isHi ? 'इनपुट आवश्यक' : 'Input required',
                      submitted: isHi ? 'जमा किया गया' : 'Submitted',
                      accepted: isHi ? 'स्वीकृत' : 'Accepted',
                      rejected: isHi ? 'अस्वीकृत' : 'Rejected',
                      expired: isHi ? 'समाप्त' : 'Expired',
                      unknown: isHi ? 'अज्ञात' : 'Unknown',
                    };
                    return labels[st];
                  })()}`}
                </p>
              </div>
            </div>
            <button
              type="button"
              data-testid="settings-reset-token-btn"
              disabled={isRefreshingToken}
              onClick={onResetSessionToken}
              className="inline-flex h-8 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 text-xs font-semibold text-[var(--color-on-surface)] transition-colors hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
            >
              <RefreshCw
                className={`h-3.5 w-3.5 ${isRefreshingToken ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
              <span>{strings.resetSessionTokenAction}</span>
            </button>
          </div>

          {/* Custom Sync Token Refresh Timer */}
          <div className="space-y-3 p-4 sm:p-5">
            <div className="flex items-start gap-3">
              <Timer
                className="mt-0.5 h-5 w-5 shrink-0 text-[var(--color-secondary)]"
                aria-hidden="true"
              />
              <div>
                <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                  {strings.syncTokenTimerTitle}
                </h2>
                <p className="text-xs text-[var(--color-on-surface-variant)]">
                  {strings.syncTokenTimerSubtitle}
                </p>
              </div>
            </div>

            <div className="flex flex-wrap gap-1.5 pl-8">
              {timerPresets.map((preset) => (
                <button
                  key={preset.seconds}
                  type="button"
                  data-testid={`settings-timer-preset-${preset.seconds}`}
                  aria-pressed={syncTokenTimerSeconds === preset.seconds}
                  onClick={() => {
                    setDraftCustomSeconds(null);
                    onUpdateSyncTokenTimer(preset.seconds);
                  }}
                  className={`tabular-nums rounded-lg border px-3 py-1.5 text-xs font-semibold transition-colors ${
                    syncTokenTimerSeconds === preset.seconds
                      ? 'border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                      : 'border-[var(--color-outline)] bg-[var(--color-background)] text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]'
                  }`}
                >
                  {preset.label}
                </button>
              ))}
            </div>

            <div className="space-y-1 pl-8">
              <form onSubmit={handleApplyCustomTimer} className="flex flex-wrap items-center gap-2">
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
                  className="tabular-nums h-8 w-44 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 text-xs font-semibold text-[var(--color-on-surface)] focus:border-[var(--color-primary)] focus:outline-none"
                />
                <button
                  type="submit"
                  data-testid="settings-timer-apply-btn"
                  disabled={!canApplyCustom}
                  className="h-8 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-3.5 text-xs font-semibold text-[var(--color-on-primary)] transition-opacity hover:opacity-95 disabled:cursor-not-allowed disabled:opacity-45"
                >
                  {strings.syncTokenTimerApply}
                </button>
              </form>
              <p className="text-[11px] text-[var(--color-on-surface-variant)]">
                {strings.syncTokenTimerRangeHint}
              </p>
            </div>
          </div>

          {/* Reset to Defaults */}
          <div className="flex flex-wrap items-center justify-between gap-3 p-4 sm:p-5">
            <div className="flex items-start gap-3">
              <RotateCcw
                className="mt-0.5 h-5 w-5 shrink-0 text-[var(--color-on-surface-variant)]"
                aria-hidden="true"
              />
              <div>
                <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                  {strings.settingsResetDefaults}
                </h2>
                <p className="text-xs text-[var(--color-on-surface-variant)]">
                  {strings.settingsResetDefaultsSubtitle}
                </p>
              </div>
            </div>
            <button
              type="button"
              data-testid="settings-reset-defaults-btn"
              onClick={() => {
                setDraftCustomSeconds(null);
                onResetDefaults();
              }}
              className="inline-flex h-8 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 text-xs font-semibold text-[var(--color-on-surface)] transition-colors hover:bg-[var(--color-surface-variant)]"
            >
              <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.settingsResetDefaults}</span>
            </button>
          </div>

          {/* Privacy & Data Protection */}
          <div className="space-y-2 p-4 sm:p-5" data-testid="settings-privacy-section">
            <div className="flex items-start gap-3">
              <ShieldCheck
                className="mt-0.5 h-5 w-5 shrink-0 text-[var(--color-primary)]"
                aria-hidden="true"
              />
              <div className="space-y-1.5">
                <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                  {strings.privacyCardTitle}
                </h2>
                <p className="text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
                  {strings.privacyCardBody}
                </p>
                <ul className="space-y-1 text-xs text-[var(--color-on-surface-variant)]">
                  <li>{strings.privacyLocalStorageNote}</li>
                  <li>{strings.privacyBackendNote}</li>
                  <li>{strings.privacyNoAnalyticsNote}</li>
                  <li>{strings.privacyClearHistoryHint}</li>
                </ul>
              </div>
            </div>
          </div>
        </section>
        </div>
      </div>
    </div>
  );
}
