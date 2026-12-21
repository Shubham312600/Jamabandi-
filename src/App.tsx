import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { CheckCircle2 } from 'lucide-react';
import { TopNav, type WebTab } from './components/TopNav.tsx';
import { TokenRefreshDialog } from './components/TokenRefreshDialog.tsx';
import { PortalScreen } from './screens/PortalScreen.tsx';
import { SettingsScreen } from './screens/SettingsScreen.tsx';
import { PORTAL_HOME_URL, resolvePortalUrl } from './data/catalog.ts';
import { stringsFor } from './i18n/strings.ts';
import type {
  CaptchaTokenState,
  DiscoveredMenuLink,
  PortalCaptchaResponse,
  PortalMenuResponse,
  PortalSectionId,
} from './shared/types.ts';
import {
  DEFAULT_PREFERENCES,
  loadOrCreateSessionId,
  loadPreferences,
  savePreferences,
  type AppPreferences,
  type AppTheme,
} from './utils/storage.ts';
import { clampSyncTokenTimerSeconds } from './utils/calculator.ts';
import {
  loadBrowserMenuSnapshot,
  saveBrowserMenuSnapshot,
} from './utils/resilience.ts';

interface ToastMessage {
  id: number;
  text: string;
}

export function App() {
  const [prefs, setPrefs] = useState<AppPreferences>(() => loadPreferences());
  const [activeTab, setActiveTab] = useState<WebTab>('portal');
  const [sessionId] = useState<string>(() => loadOrCreateSessionId());

  const [discoveredMenu, setDiscoveredMenu] = useState<DiscoveredMenuLink[]>([]);
  const [portalSection, setPortalSection] = useState<PortalSectionId>('home');
  const [portalUrl, setPortalUrl] = useState<string>(PORTAL_HOME_URL);

  const [tokenState, setTokenState] = useState<CaptchaTokenState>(() => ({
    token: '--',
    refreshCount: 0,
    lastRefreshedAtMillis: 0,
    hasActiveSessionCookie: false,
  }));
  const [isRefreshingToken, setIsRefreshingToken] = useState(false);

  const [toast, setToast] = useState<ToastMessage | null>(null);
  const timerAnchorRef = useRef<number>(0);
  const [syncTokenRemainingSeconds, setSyncTokenRemainingSeconds] = useState<number | null>(
    prefs.syncTokenTimerSeconds > 0 ? prefs.syncTokenTimerSeconds : null,
  );
  const [showTokenRefreshPopup, setShowTokenRefreshPopup] = useState(false);

  const strings = useMemo(() => stringsFor(prefs.language), [prefs.language]);

  const showToast = useCallback((text: string) => {
    setToast({ id: Date.now(), text });
  }, []);

  useEffect(() => {
    if (!toast) return;
    const t = window.setTimeout(() => setToast(null), 3800);
    return () => window.clearTimeout(t);
  }, [toast]);

  // Sync dark mode class on <html> and persist preferences
  useEffect(() => {
    const root = document.documentElement;
    if (prefs.theme === 'dark') {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
    savePreferences(prefs);
  }, [prefs]);

  // Initialize backend portal session and resilient menu discovery on mount
  useEffect(() => {
    let cancelled = false;

    fetch(`/api/portal/session?sessionId=${encodeURIComponent(sessionId)}`)
      .then(async (res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return (await res.json()) as { sessionId: string; tokenState: CaptchaTokenState };
      })
      .then((data) => {
        if (!cancelled && data.tokenState) {
          setTokenState(data.tokenState);
        }
      })
      .catch(() => {
        // Keep placeholder until first user-triggered portal action
      });

    fetch('/api/portal/menu')
      .then(async (res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return (await res.json()) as PortalMenuResponse;
      })
      .then((data) => {
        if (cancelled) return;
        if (data.links && data.links.length > 0) {
          setDiscoveredMenu(data.links);
          if (data.reachable) {
            saveBrowserMenuSnapshot(data.links);
          }
          return;
        }
        if (prefs.autoFallbackSnapshot) {
          const cached = loadBrowserMenuSnapshot();
          if (cached && cached.links.length > 0) {
            setDiscoveredMenu(cached.links);
          }
        }
      })
      .catch(() => {
        if (cancelled || !prefs.autoFallbackSnapshot) return;
        const cached = loadBrowserMenuSnapshot();
        if (cached && cached.links.length > 0) {
          setDiscoveredMenu(cached.links);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [prefs.autoFallbackSnapshot, sessionId]);

  // Sync token refresh timer ticker while viewing the Web Portal
  useEffect(() => {
    const intervalSec = prefs.syncTokenTimerSeconds;
    if (intervalSec <= 0 || activeTab !== 'portal') {
      return;
    }

    timerAnchorRef.current = Date.now();
    const id = window.setInterval(() => {
      const elapsed = Math.max(0, Math.floor((Date.now() - timerAnchorRef.current) / 1000));
      const remaining = Math.max(0, intervalSec - elapsed);
      setSyncTokenRemainingSeconds(remaining);
      if (remaining === 0) {
        setShowTokenRefreshPopup(true);
      }
    }, 1000);

    return () => window.clearInterval(id);
  }, [activeTab, prefs.syncTokenTimerSeconds]);

  const resetTimerCountdown = useCallback((seconds: number) => {
    timerAnchorRef.current = Date.now();
    setShowTokenRefreshPopup(false);
    setSyncTokenRemainingSeconds(seconds > 0 ? seconds : null);
  }, []);

  const handleSelectTab = useCallback(
    (tab: WebTab) => {
      setActiveTab(tab);
      if (tab === 'portal') {
        resetTimerCountdown(prefs.syncTokenTimerSeconds);
      } else {
        setShowTokenRefreshPopup(false);
      }
    },
    [prefs.syncTokenTimerSeconds, resetTimerCountdown],
  );

  const handleSelectSection = useCallback(
    (section: PortalSectionId) => {
      setPortalSection(section);
      setPortalUrl(resolvePortalUrl(section, discoveredMenu));
    },
    [discoveredMenu],
  );

  const handleRefreshCaptchaToken = useCallback(async () => {
    setIsRefreshingToken(true);
    try {
      const res = await fetch('/api/portal/captcha', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          sessionId,
          refererUrl: portalUrl,
        }),
      });
      const data = (await res.json()) as PortalCaptchaResponse & { error?: string };
      if (!res.ok) throw new Error(data.error || `HTTP ${res.status}`);
      if (data.tokenState) {
        setTokenState(data.tokenState);
        showToast(`${strings.captchaTokenRefreshedToast} (${data.tokenState.token})`);
      }
      resetTimerCountdown(prefs.syncTokenTimerSeconds);
    } catch {
      showToast(strings.lookupCaptchaUnavailable);
    } finally {
      setIsRefreshingToken(false);
    }
  }, [
    portalUrl,
    prefs.syncTokenTimerSeconds,
    resetTimerCountdown,
    sessionId,
    showToast,
    strings.captchaTokenRefreshedToast,
    strings.lookupCaptchaUnavailable,
  ]);

  const handleResetSessionToken = useCallback(async () => {
    setIsRefreshingToken(true);
    try {
      const res = await fetch('/api/portal/reset-session', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ sessionId }),
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = (await res.json()) as { tokenState: CaptchaTokenState };
      if (data.tokenState) {
        setTokenState(data.tokenState);
        showToast(`${strings.sessionTokenResetToast} (${data.tokenState.token})`);
      }
      resetTimerCountdown(prefs.syncTokenTimerSeconds);
    } catch {
      showToast(strings.saveErrorToast);
    } finally {
      setIsRefreshingToken(false);
    }
  }, [
    prefs.syncTokenTimerSeconds,
    resetTimerCountdown,
    sessionId,
    showToast,
    strings.saveErrorToast,
    strings.sessionTokenResetToast,
  ]);

  const handleUpdateSyncTokenTimer = useCallback(
    (rawSeconds: number) => {
      const clamped = clampSyncTokenTimerSeconds(rawSeconds);
      setPrefs((prev) => ({ ...prev, syncTokenTimerSeconds: clamped }));
      resetTimerCountdown(clamped);
      showToast(
        `${strings.syncTokenTimerSavedToast}: ${
          clamped > 0 ? `${clamped}s` : strings.syncTokenTimerOff
        }`,
      );
    },
    [resetTimerCountdown, showToast, strings.syncTokenTimerOff, strings.syncTokenTimerSavedToast],
  );

  const handleResetDefaults = useCallback(() => {
    setPrefs(DEFAULT_PREFERENCES);
    resetTimerCountdown(DEFAULT_PREFERENCES.syncTokenTimerSeconds);
    showToast(stringsFor(DEFAULT_PREFERENCES.language).settingsResetDefaultsToast);
  }, [resetTimerCountdown, showToast]);

  return (
    <div className="min-h-screen bg-[var(--color-background)] text-[var(--color-on-background)]">
      <TopNav
        activeTab={activeTab}
        strings={strings}
        onSelectTab={handleSelectTab}
        onToggleLanguage={() =>
          setPrefs((p) => ({ ...p, language: p.language === 'en' ? 'hi' : 'en' }))
        }
      />

      <main>
        {activeTab === 'portal' && (
          <PortalScreen
            strings={strings}
            language={prefs.language}
            theme={prefs.theme}
            sessionId={sessionId}
            currentUrl={portalUrl}
            activeSection={portalSection}
            tokenState={tokenState}
            syncTokenTimerSeconds={prefs.syncTokenTimerSeconds}
            syncTokenRemainingSeconds={syncTokenRemainingSeconds}
            desktopViewport={prefs.desktopViewport}
            isRefreshingToken={isRefreshingToken}
            onToggleDesktopViewport={() =>
              setPrefs((p) => ({ ...p, desktopViewport: !p.desktopViewport }))
            }
            onSelectSection={handleSelectSection}
            onRefreshCaptchaToken={() => void handleRefreshCaptchaToken()}
            onResetSessionToken={() => void handleResetSessionToken()}
          />
        )}

        {activeTab === 'settings' && (
          <SettingsScreen
            strings={strings}
            language={prefs.language}
            theme={prefs.theme}
            desktopViewport={prefs.desktopViewport}
            syncTokenTimerSeconds={prefs.syncTokenTimerSeconds}
            tokenState={tokenState}
            isRefreshingToken={isRefreshingToken}
            onSelectLanguage={(lang) => setPrefs((p) => ({ ...p, language: lang }))}
            onSelectTheme={(t: AppTheme) => setPrefs((p) => ({ ...p, theme: t }))}
            onToggleDesktopViewport={(enabled) =>
              setPrefs((p) => ({ ...p, desktopViewport: enabled }))
            }
            onUpdateSyncTokenTimer={handleUpdateSyncTokenTimer}
            onResetSessionToken={() => void handleResetSessionToken()}
            onResetDefaults={handleResetDefaults}
          />
        )}
      </main>

      {showTokenRefreshPopup && activeTab === 'portal' && (
        <TokenRefreshDialog
          strings={strings}
          tokenState={tokenState}
          intervalSeconds={prefs.syncTokenTimerSeconds}
          isRefreshing={isRefreshingToken}
          onRefreshNow={() => void handleRefreshCaptchaToken()}
          onSnooze={() => resetTimerCountdown(prefs.syncTokenTimerSeconds)}
          onOpenSettings={() => handleSelectTab('settings')}
        />
      )}

      {toast && (
        <div
          role="status"
          aria-live="polite"
          data-testid="app-toast"
          className="no-print fixed bottom-18 left-1/2 z-40 flex max-w-[92vw] -translate-x-1/2 items-center gap-2 rounded-xl border border-[var(--color-outline)] bg-[var(--color-on-background)] px-4 py-2.5 text-xs font-semibold text-[var(--color-background)] shadow-lg md:bottom-6"
        >
          <CheckCircle2 className="h-4 w-4 shrink-0 text-[#7CD69D]" aria-hidden="true" />
          <span className="truncate">{toast.text}</span>
        </div>
      )}
    </div>
  );
}

export default App;
