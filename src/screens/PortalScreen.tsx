import { useEffect, useRef, useState } from 'react';
import {
  ExternalLink,
  Info,
  Lock,
  Monitor,
  Printer,
  RefreshCw,
  RotateCw,
  ShieldCheck,
  Smartphone,
} from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import type { AppLanguage, CaptchaTokenState, PortalSectionId } from '../shared/types.ts';
import type { AppTheme } from '../utils/storage.ts';
import { formatCountdownMmSs } from '../utils/calculator.ts';
import {
  computeDampedPullOffset,
  computePullProgress,
  shouldBeginPull,
  shouldTriggerPullReload,
} from '../utils/pullToRefresh.ts';

interface PortalScreenProps {
  strings: AppStrings;
  language: AppLanguage;
  theme: AppTheme;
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
  language,
  theme,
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
  const [timedOutKey, setTimedOutKey] = useState<string>('');
  const [pullProgress, setPullProgress] = useState<number>(0);
  const iframeRef = useRef<HTMLIFrameElement | null>(null);
  const pullOffsetRef = useRef<number>(0);
  const touchStateRef = useRef({
    active: false,
    cancelled: false,
    startX: 0,
    startY: 0,
    originY: 0,
  });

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
      ? `/api/portal/frame?sessionId=${encodeURIComponent(sessionId)}&url=${encodeURIComponent(currentUrl)}&lang=${encodeURIComponent(language)}&theme=${encodeURIComponent(theme)}&_r=${reloadNonce}`
      : currentUrl;

  const frameKey = `${embedMode}:${currentUrl}:${language}:${theme}:${reloadNonce}`;
  const isFrameLoading = loadedKey !== frameKey && timedOutKey !== frameKey;

  useEffect(() => {
    if (embedMode !== 'direct' || loadedKey === frameKey) {
      return;
    }
    const timer = window.setTimeout(() => {
      setTimedOutKey(frameKey);
    }, 8000);
    return () => window.clearTimeout(timer);
  }, [embedMode, frameKey, loadedKey]);

  const handleReloadFrame = () => {
    setTimedOutKey('');
    setReloadNonce((n) => n + 1);
  };

  useEffect(() => {
    const onMessage = (ev: MessageEvent) => {
      if (ev.origin !== window.location.origin) return;
      if (ev.source !== iframeRef.current?.contentWindow) return;
      const data = ev.data as { type?: string; phase?: string; dy?: number } | null;
      if (!data || data.type !== 'jamabandi:pull-refresh') return;
      if (data.phase === 'pull' && typeof data.dy === 'number') {
        const damped = computeDampedPullOffset(data.dy);
        pullOffsetRef.current = damped;
        setPullProgress(computePullProgress(damped));
      } else if (data.phase === 'release') {
        const shouldReload = shouldTriggerPullReload(pullOffsetRef.current);
        pullOffsetRef.current = 0;
        setPullProgress(0);
        if (shouldReload) {
          setTimedOutKey('');
          setReloadNonce((n) => n + 1);
        }
      } else if (data.phase === 'cancel') {
        pullOffsetRef.current = 0;
        setPullProgress(0);
      }
    };
    window.addEventListener('message', onMessage);
    return () => window.removeEventListener('message', onMessage);
  }, []);

  const handleContainerTouchStart = (ev: React.TouchEvent<HTMLElement>) => {
    if (ev.touches.length !== 1) {
      touchStateRef.current.cancelled = true;
      pullOffsetRef.current = 0;
      setPullProgress(0);
      return;
    }
    const t = ev.touches[0];
    touchStateRef.current = {
      active: false,
      cancelled: window.scrollY > 0,
      startX: t.clientX,
      startY: t.clientY,
      originY: t.clientY,
    };
  };

  const handleContainerTouchMove = (ev: React.TouchEvent<HTMLElement>) => {
    if (ev.touches.length !== 1) {
      touchStateRef.current.cancelled = true;
      touchStateRef.current.active = false;
      pullOffsetRef.current = 0;
      setPullProgress(0);
      return;
    }
    const st = touchStateRef.current;
    if (st.cancelled) return;
    const t = ev.touches[0];
    const dx = t.clientX - st.startX;
    const dy = t.clientY - st.startY;
    if (!st.active) {
      if (window.scrollY > 0 || dy < -10 || (Math.abs(dx) > 10 && Math.abs(dx) > Math.abs(dy))) {
        st.cancelled = true;
        return;
      }
      if (
        shouldBeginPull({
          canScrollUp: window.scrollY > 0,
          touchCount: ev.touches.length,
          dx,
          dy,
        })
      ) {
        st.active = true;
        st.originY = t.clientY;
      }
    }
    if (st.active) {
      const damped = computeDampedPullOffset(Math.max(0, t.clientY - st.originY));
      pullOffsetRef.current = damped;
      setPullProgress(computePullProgress(damped));
    }
  };

  const handleContainerTouchEnd = () => {
    const st = touchStateRef.current;
    const shouldReload = st.active && shouldTriggerPullReload(pullOffsetRef.current);
    st.active = false;
    st.cancelled = false;
    pullOffsetRef.current = 0;
    setPullProgress(0);
    if (shouldReload) {
      handleReloadFrame();
    }
  };

  const handlePrint = () => {
    try {
      const frameWin = iframeRef.current?.contentWindow;
      if (frameWin) {
        frameWin.focus();
        frameWin.print();
        return;
      }
    } catch {
      // Cross-origin or sandboxed iframe print fallback
    }
    window.print();
  };

  return (
    <div
      className={`mx-auto space-y-3 px-4 py-4 pb-20 md:pb-6 ${
        desktopViewport ? 'max-w-7xl' : 'max-w-3xl'
      }`}
    >
      {/* Workspace Header + Action Strip */}
      <div className="no-print flex flex-wrap items-end justify-between gap-3">
        <div className="min-w-0">
          <h1 className="font-display text-xl font-bold tracking-tight text-[var(--color-primary)] sm:text-2xl">
            {strings.navPortal}
          </h1>
          <p className="mt-0.5 tabular-nums text-xs text-[var(--color-on-surface-variant)]">
            <span>{strings.portalLiveBadge}</span>
            <span className="mx-1.5 opacity-60">·</span>
            <span>
              {tokenState.hasActiveSessionCookie
                ? strings.sessionCookieActiveLabel
                : strings.sessionCookieNoneLabel}
            </span>
            {syncTokenTimerSeconds > 0 && syncTokenRemainingSeconds !== null && (
              <>
                <span className="mx-1.5 opacity-60">·</span>
                <span data-testid="portal-timer-readout">
                  {strings.syncTokenTimerNextPrefix}: {formatCountdownMmSs(syncTokenRemainingSeconds)}
                </span>
              </>
            )}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          <button
            type="button"
            data-testid="portal-reload-frame-btn"
            onClick={handleReloadFrame}
            className="inline-flex h-8 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2.5 text-xs font-semibold text-[var(--color-on-surface)] transition-colors hover:bg-[var(--color-surface-variant)]"
          >
            <RotateCw
              className={`h-3.5 w-3.5 text-[var(--color-primary)] ${
                isFrameLoading ? 'animate-spin' : ''
              }`}
              aria-hidden="true"
            />
            <span>{strings.portalReloadFrame}</span>
          </button>

          <button
            type="button"
            data-testid="portal-refresh-captcha-btn"
            disabled={isRefreshingToken}
            onClick={() => {
              onRefreshCaptchaToken();
              handleReloadFrame();
            }}
            className="inline-flex h-8 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2.5 text-xs font-semibold text-[var(--color-on-surface)] transition-colors hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
          >
            <RefreshCw
              className={`h-3.5 w-3.5 text-[var(--color-primary)] ${
                isRefreshingToken ? 'animate-spin' : ''
              }`}
              aria-hidden="true"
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
            className="inline-flex h-8 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2.5 text-xs font-semibold text-[var(--color-on-surface)] transition-colors hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
          >
            <ShieldCheck className="h-3.5 w-3.5 text-[var(--color-secondary)]" aria-hidden="true" />
            <span>{strings.resetSessionTokenAction}</span>
          </button>

          <button
            type="button"
            data-testid="portal-viewport-toggle-btn"
            onClick={onToggleDesktopViewport}
            className="hidden h-8 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2.5 text-xs font-semibold text-[var(--color-on-surface)] transition-colors hover:bg-[var(--color-surface-variant)] md:inline-flex"
          >
            {desktopViewport ? (
              <Monitor className="h-3.5 w-3.5" aria-hidden="true" />
            ) : (
              <Smartphone className="h-3.5 w-3.5" aria-hidden="true" />
            )}
            <span>{desktopViewport ? strings.desktopViewOn : strings.desktopViewOff}</span>
          </button>

          <button
            type="button"
            data-testid="portal-print-btn"
            onClick={handlePrint}
            className="inline-flex h-8 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2.5 text-xs font-semibold text-[var(--color-on-surface)] transition-colors hover:bg-[var(--color-surface-variant)]"
          >
            <Printer className="h-3.5 w-3.5" aria-hidden="true" />
            <span>{strings.printAction}</span>
          </button>
        </div>
      </div>

      {/* Unified Civic Browser Window */}
      <section
        onTouchStart={handleContainerTouchStart}
        onTouchMove={handleContainerTouchMove}
        onTouchEnd={handleContainerTouchEnd}
        onTouchCancel={handleContainerTouchEnd}
        className="overflow-hidden rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)]"
      >
        {/* Bookmark / Quick Section Strip */}
        <div
          role="navigation"
          aria-label="Portal sections"
          className="no-print no-scrollbar flex flex-nowrap items-center gap-1 overflow-x-auto border-b border-[var(--color-outline-variant)] bg-[var(--color-background)]/75 px-2.5 py-1.5 md:flex-wrap"
        >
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
                aria-current={isActive ? 'location' : undefined}
                onClick={() => {
                  if (sec === activeSection) {
                    handleReloadFrame();
                  } else {
                    setTimedOutKey('');
                    onSelectSection(sec);
                  }
                }}
                className={`shrink-0 whitespace-nowrap rounded-md px-2.5 py-1 text-xs font-semibold transition-colors ${
                  isActive
                    ? 'bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                    : 'text-[var(--color-on-surface-variant)] hover:bg-[var(--color-surface-variant)] hover:text-[var(--color-on-surface)]'
                }`}
              >
                {label}
              </button>
            );
          })}
        </div>

        {/* Browser Omnibox & Mode Switcher */}
        <div className="no-print flex flex-col gap-2 border-b border-[var(--color-outline)] bg-[var(--color-surface-variant)]/45 px-2.5 py-2 sm:px-3 lg:flex-row lg:items-center lg:justify-between">
          <div className="flex min-w-0 flex-1 items-center gap-2 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-2.5 py-1.5">
            <Lock className="h-3.5 w-3.5 shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
            <span
              data-testid="portal-active-url"
              title={currentUrl}
              className="truncate text-xs font-medium text-[var(--color-on-surface)]"
            >
              {currentUrl}
            </span>
          </div>

          <div className="flex items-center justify-between gap-2 lg:justify-end">
            <div
              role="group"
              aria-label="Embed mode"
              className="inline-flex overflow-hidden rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] p-0.5 text-[11px] font-semibold"
            >
              <button
                type="button"
                data-testid="portal-mode-proxy"
                aria-pressed={embedMode === 'proxy'}
                onClick={() => {
                  setTimedOutKey('');
                  setEmbedMode('proxy');
                }}
                className={`whitespace-nowrap rounded-md px-2 py-1 transition-colors sm:px-2.5 ${
                  embedMode === 'proxy'
                    ? 'bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                    : 'text-[var(--color-on-surface-variant)] hover:text-[var(--color-on-surface)]'
                }`}
              >
                {strings.portalProxyMode}
              </button>
              <button
                type="button"
                data-testid="portal-mode-direct"
                aria-pressed={embedMode === 'direct'}
                onClick={() => {
                  setTimedOutKey('');
                  setEmbedMode('direct');
                }}
                className={`whitespace-nowrap rounded-md px-2 py-1 transition-colors sm:px-2.5 ${
                  embedMode === 'direct'
                    ? 'bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                    : 'text-[var(--color-on-surface-variant)] hover:text-[var(--color-on-surface)]'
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
              className="inline-flex h-7 shrink-0 items-center gap-1 whitespace-nowrap rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2 text-[11px] font-semibold text-[var(--color-primary)] transition-colors hover:bg-[var(--color-surface-variant)] sm:px-2.5 sm:text-xs"
            >
              <ExternalLink className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
              <span>{strings.portalOpenExternal}</span>
            </a>
          </div>
        </div>

        {/* Inline Notice when Direct Frame Mode is active */}
        {embedMode === 'direct' && (
          <div
            data-testid="portal-direct-hint"
            className="no-print flex flex-wrap items-center justify-between gap-2 border-b border-[var(--color-outline)] bg-[var(--color-secondary-container)]/50 px-3.5 py-2 text-xs text-[var(--color-on-secondary-container)]"
          >
            <div className="flex min-w-0 flex-1 items-center gap-2">
              <Info className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{strings.portalDirectFrameHint}</span>
            </div>
            <button
              type="button"
              onClick={() => {
                setTimedOutKey('');
                setEmbedMode('proxy');
              }}
              className="shrink-0 whitespace-nowrap rounded-md bg-[var(--color-primary)] px-2.5 py-1 text-[11px] font-semibold text-[var(--color-on-primary)] hover:opacity-95"
            >
              {strings.portalSwitchToProxy}
            </button>
          </div>
        )}

        {/* Compositor-only top progress bar while frame loads */}
        <div className="no-print relative h-0.5 w-full overflow-hidden bg-[var(--color-outline-variant)]">
          {isFrameLoading && (
            <div
              role="progressbar"
              aria-label={strings.portalLoadingFrame}
              className="portal-progress-bar h-full w-1/3 bg-[var(--color-primary)]"
            />
          )}
        </div>

        {/* Live Embedded Iframe */}
        <div className="relative w-full bg-[var(--color-surface)]">
          {pullProgress > 0.02 && (
            <div
              data-testid="portal-pull-to-refresh-indicator"
              aria-hidden="true"
              className={`pointer-events-none absolute left-1/2 top-0 z-20 flex h-11 w-11 -translate-x-1/2 items-center justify-center rounded-full border shadow-md transition-colors ${
                pullProgress >= 1
                  ? 'border-[var(--color-primary)] bg-[var(--color-primary-container)] text-[var(--color-primary)]'
                  : 'border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface-variant)]'
              }`}
              style={{
                transform: `translate(-50%, ${Math.round(-44 + pullProgress * 92)}px) scale(${0.85 + pullProgress * 0.15})`,
                opacity: Math.max(0.35, pullProgress),
              }}
            >
              <RotateCw
                className="h-5 w-5"
                style={{ transform: `rotate(${Math.round(pullProgress * 300)}deg)` }}
              />
            </div>
          )}
          <iframe
            ref={iframeRef}
            key={frameKey}
            data-testid="portal-embed-iframe"
            title="Jamabandi Haryana Official Website"
            src={frameSrc}
            sandbox="allow-forms allow-scripts allow-modals allow-popups allow-popups-to-escape-sandbox allow-downloads"
            onLoad={() => setLoadedKey(frameKey)}
            onError={() => setLoadedKey(frameKey)}
            className="block h-[calc(100vh-230px)] min-h-[560px] w-full border-0"
          />
        </div>
      </section>
    </div>
  );
}
