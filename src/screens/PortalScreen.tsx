import { useState } from 'react';
import {
  ExternalLink,
  Globe,
  Loader2,
  Monitor,
  Printer,
  RefreshCw,
  RotateCw,
  ShieldCheck,
  Smartphone,
  Timer,
} from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import type { CaptchaTokenState, PortalSectionId } from '../shared/types.ts';
import { formatCountdownMmSs } from '../utils/calculator.ts';

interface PortalScreenProps {
  strings: AppStrings;
  sessionId: string;
  currentUrl: string;
  activeSection: PortalSectionId;
  tokenState: CaptchaTokenState;
  syncTokenTimerSeconds: number;
  syncTokenRemainingSeconds: number | null;
  desktopViewport: boolean;
  isRefreshingToken: boolean;
  onToggleDesktopViewport: () => void;
  onSelectSection: (section: PortalSectionId) => void;
  onRefreshCaptchaToken: () => void;
  onResetSessionToken: () => void;
}

type EmbedMode = 'proxy' | 'direct';

export function PortalScreen({
  strings,
  sessionId,
  currentUrl,
  activeSection,
  tokenState,
  syncTokenTimerSeconds,
  syncTokenRemainingSeconds,
  desktopViewport,
  isRefreshingToken,
  onToggleDesktopViewport,
  onSelectSection,
  onRefreshCaptchaToken,
  onResetSessionToken,
}: PortalScreenProps) {
  const [embedMode, setEmbedMode] = useState<EmbedMode>('proxy');
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loadedKey, setLoadedKey] = useState<string>('');

  const quickSections: PortalSectionId[] = [
    'home',
    'nakal',
    'nakal_verify',
    'girdawari',
    'mutation',
    'court_cases',
    'deed',
    'appointment_slots',
    'collector_rates',
    'map',
    'deed_templates',
  ];

  const frameSrc =
    embedMode === 'proxy'
      ? `/api/portal/frame?sessionId=${encodeURIComponent(sessionId)}&url=${encodeURIComponent(currentUrl)}&_r=${reloadNonce}`
      : currentUrl;

  const frameKey = `${embedMode}:${currentUrl}:${reloadNonce}`;
  const isFrameLoading = loadedKey !== frameKey;

  const handleReloadFrame = () => {
    setReloadNonce((n) => n + 1);
  };

  return (
    <div
      className={`mx-auto space-y-4 px-4 py-5 pb-24 md:pb-8 ${
        desktopViewport ? 'max-w-7xl' : 'max-w-3xl'
      }`}
    >
      {/* Header & Quick Tools */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-[var(--color-primary)]">
            {strings.navPortal}
          </h1>
          <p className="tabular-nums text-xs text-[var(--color-on-surface-variant)]">
            {strings.portalLiveBadge} · {strings.captchaTokenLabel}: {tokenState.token} (#
            {tokenState.refreshCount})
            {syncTokenTimerSeconds > 0 && syncTokenRemainingSeconds !== null
              ? ` · ${strings.syncTokenTimerNextPrefix}: ${formatCountdownMmSs(syncTokenRemainingSeconds)}`
              : ''}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            data-testid="portal-reload-frame-btn"
            onClick={handleReloadFrame}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
          >
            <RotateCw className={`h-3.5 w-3.5 text-[var(--color-primary)] ${isFrameLoading ? 'animate-spin' : ''}`} />
            <span>{strings.portalReloadFrame}</span>
          </button>
          <button
            type="button"
            data-testid="portal-refresh-captcha-btn"
            disabled={isRefreshingToken}
            onClick={onRefreshCaptchaToken}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
          >
            <RefreshCw
              className={`h-3.5 w-3.5 text-[var(--color-primary)] ${
                isRefreshingToken ? 'animate-spin' : ''
              }`}
            />
            <span>{strings.portalRefreshCaptchaChip}</span>
          </button>
          <button
            type="button"
            data-testid="portal-reset-session-btn"
            disabled={isRefreshingToken}
            onClick={() => {
              onResetSessionToken();
              handleReloadFrame();
            }}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
          >
            <ShieldCheck className="h-3.5 w-3.5 text-[var(--color-secondary)]" />
            <span>{strings.resetSessionTokenAction}</span>
          </button>
          <button
            type="button"
            data-testid="portal-viewport-toggle-btn"
            onClick={onToggleDesktopViewport}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
          >
            {desktopViewport ? <Monitor className="h-3.5 w-3.5" /> : <Smartphone className="h-3.5 w-3.5" />}
            <span>{desktopViewport ? strings.desktopViewOn : strings.desktopViewOff}</span>
          </button>
          <button
            type="button"
            data-testid="portal-print-btn"
            onClick={() => window.print()}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
          >
            <Printer className="h-3.5 w-3.5" />
            <span>{strings.printAction}</span>
          </button>
        </div>
      </div>

      {/* Section Shortcuts */}
      <div className="flex flex-wrap gap-2">
        {quickSections.map((sec) => {
          const label =
            sec === 'home'
              ? strings.portalHomeShortcut
              : strings.services[sec as Exclude<PortalSectionId, 'home'>].title;
          const isActive = sec === activeSection;
          return (
            <button
              key={sec}
              type="button"
              data-testid={`portal-shortcut-${sec}`}
              onClick={() => onSelectSection(sec)}
              className={`shrink-0 rounded-lg border px-3 py-1.5 text-xs font-semibold transition-colors ${
                isActive
                  ? 'border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                  : 'border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]'
              }`}
            >
              {label}
            </button>
          );
        })}
      </div>

      {/* Embedded Official Website Frame */}
      <section className="overflow-hidden rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] shadow-sm">
        {/* Browser Address & Controls Bar */}
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[var(--color-outline)] bg-[var(--color-surface-variant)]/50 px-3.5 py-2.5">
          <div className="flex min-w-0 flex-1 items-center gap-2">
            <Globe className="h-4 w-4 shrink-0 text-[var(--color-primary)]" />
            <span
              data-testid="portal-active-url"
              className="truncate text-xs font-semibold text-[var(--color-on-surface)]"
            >
              {currentUrl}
            </span>
            {isFrameLoading && (
              <span className="inline-flex shrink-0 items-center gap-1 rounded-md bg-[var(--color-primary-container)] px-2 py-0.5 text-[11px] font-medium text-[var(--color-on-primary-container)]">
                <Loader2 className="h-3 w-3 animate-spin" />
                <span>{strings.portalLoadingFrame}</span>
              </span>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {syncTokenTimerSeconds > 0 && syncTokenRemainingSeconds !== null && (
              <div className="inline-flex items-center gap-1 rounded-lg bg-[var(--color-secondary-container)] px-2.5 py-1 text-[11px] font-semibold text-[var(--color-on-secondary-container)] tabular-nums">
                <Timer className="h-3 w-3" />
                <span>{formatCountdownMmSs(syncTokenRemainingSeconds)}</span>
              </div>
            )}

            <div
              role="group"
              aria-label="Embed mode"
              className="inline-flex overflow-hidden rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] text-[11px] font-semibold"
            >
              <button
                type="button"
                data-testid="portal-mode-proxy"
                onClick={() => setEmbedMode('proxy')}
                className={`px-2.5 py-1 transition-colors ${
                  embedMode === 'proxy'
                    ? 'bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                    : 'text-[var(--color-on-surface-variant)] hover:bg-[var(--color-surface-variant)]'
                }`}
              >
                {strings.portalProxyMode}
              </button>
              <button
                type="button"
                data-testid="portal-mode-direct"
                onClick={() => setEmbedMode('direct')}
                className={`px-2.5 py-1 transition-colors ${
                  embedMode === 'direct'
                    ? 'bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                    : 'text-[var(--color-on-surface-variant)] hover:bg-[var(--color-surface-variant)]'
                }`}
              >
                {strings.portalDirectMode}
              </button>
            </div>

            <a
              href={currentUrl}
              target="_blank"
              rel="noopener noreferrer"
              data-testid="portal-open-external-btn"
              className="inline-flex items-center gap-1 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2.5 py-1 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-surface-variant)]"
            >
              <ExternalLink className="h-3.5 w-3.5" />
              <span>{strings.portalOpenExternal}</span>
            </a>
          </div>
        </div>

        {/* Live Embedded Iframe */}
        <div className="relative w-full bg-white">
          <iframe
            key={frameKey}
            data-testid="portal-embed-iframe"
            title="Jamabandi Haryana Official Website"
            src={frameSrc}
            sandbox="allow-forms allow-scripts allow-popups allow-downloads"
            onLoad={() => setLoadedKey(frameKey)}
            className="block h-[72vh] min-h-[540px] w-full border-0"
          />
        </div>
      </section>
    </div>
  );
}
