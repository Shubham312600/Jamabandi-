import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { CheckCircle2 } from 'lucide-react';
import { TopNav, type WebTab } from './components/TopNav.tsx';
import { TokenRefreshDialog } from './components/TokenRefreshDialog.tsx';
import { PortalScreen } from './screens/PortalScreen.tsx';
import { SettingsScreen } from './screens/SettingsScreen.tsx';
import { PORTAL_HOME_URL, resolvePortalUrl } from './data/catalog.ts';
import { stringsFor } from './i18n/strings.ts';
import type { CaptchaTokenState, PortalSectionId } from './shared/types.ts';
import {
  DEFAULT_PREFERENCES,
  loadOrCreateSessionId,
  loadPreferences,
  savePreferences,
  type AppPreferences,
  type AppTheme,
} from './utils/storage.ts';
import { clampSyncTokenTimerSeconds } from './utils/calculator.ts';

interface ToastMessage {
  id: number;
  text: string;
}

export function App() {
  const [prefs, setPrefs] = useState<AppPreferences>(() => loadPreferences());
  const [activeTab, setActiveTab] = useState<WebTab>('portal');
  const [sessionId] = useState<string>(() => loadOrCreateSessionId());

  const [portalSection, setPortalSection] = useState<PortalSectionId>('home');
  const [portalUrl, setPortalUrl] = useState<string>(PORTAL_HOME_URL);
  const [isRefreshingToken, setIsRefreshingToken] = useState(false);

  const [tokenState, setTokenState] = useState<CaptchaTokenState>(() => ({
    token: '--',
    refreshCount: 0,
    lastRefreshedAtMillis: 0,
    hasActiveSessionCookie: false,
  }));

  const [toast, setToast] = useState<ToastMessage | null>(null);

  const timerAnchorRef = useRef<number>(0);
  const isBusyRef = useRef<boolean>(false);

  useEffect(() => {
    isBusyRef.current = isRefreshingToken;
  }, [isRefreshingToken]);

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
    const t = window.setTimeout(() => setToast(null), 4200);
    return () => window.clearTimeout(t);
  }, [toast]);

  // Sync dark mode class, document language, and local preferences
  useEffect(() => {
    const root = document.documentElement;
    root.lang = prefs.language;
    if (prefs.theme === 'dark') {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
    savePreferences(prefs);
  }, [prefs]);

  // Fetch initial session token state from backend on mount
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
        // Leave default until next portal interaction
      });

    return () => {
      cancelled = true;
    };
  }, [sessionId]);

  const handleSelectTab = useCallback(
    (tab: WebTab) => {
      setActiveTab(tab);
      if (tab === 'portal') {
        timerAnchorRef.current = Date.now();
        setShowTokenRefreshPopup(false);
        setSyncTokenRemainingSeconds(
          prefs.syncTokenTimerSeconds > 0 ? prefs.syncTokenTimerSeconds : null,
        );
      } else {
        setShowTokenRefreshPopup(false);
      }
    },
    [prefs.syncTokenTimerSeconds],
  );

  // Sync Token Refresh Timer Ticker while on Web Portal
  const isPortalActive = activeTab === 'portal';
  useEffect(() => {
    const intervalSec = prefs.syncTokenTimerSeconds;
    if (intervalSec <= 0 || !isPortalActive) {
      return;
    }

    timerAnchorRef.current = Date.now();
    const id = window.setInterval(() => {
      const elapsed = Math.max(0, Math.floor((Date.now() - timerAnchorRef.current) / 1000));
      const remaining = Math.max(0, intervalSec - elapsed);
      setSyncTokenRemainingSeconds(remaining);
      if (remaining === 0 && !isBusyRef.current) {
        setShowTokenRefreshPopup(true);
      }
    }, 1000);

    return () => window.clearInterval(id);
  }, [isPortalActive, prefs.syncTokenTimerSeconds]);

  const handleRefreshCaptchaToken = async () => {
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
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = (await res.json()) as { tokenState?: CaptchaTokenState };
      if (data.tokenState) {
        setTokenState(data.tokenState);
        timerAnchorRef.current = Date.now();
        setShowTokenRefreshPopup(false);
        setSyncTokenRemainingSeconds(
          prefs.syncTokenTimerSeconds > 0 ? prefs.syncTokenTimerSeconds : null,
        );
        showToast(`${strings.captchaTokenRefreshedToast} (${data.tokenState.token})`);
      }
    } catch {
      showToast(strings.saveErrorToast);
    } finally {
      setIsRefreshingToken(false);
    }
  };

  const handleResetSessionToken = async () => {
    setIsRefreshingToken(true);
    try {
      const res = await fetch('/api/portal/reset-session', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ sessionId }),
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = (await res.json()) as { tokenState: CaptchaTokenState };
      setTokenState(data.tokenState);
      timerAnchorRef.current = Date.now();
      setShowTokenRefreshPopup(false);
      setSyncTokenRemainingSeconds(
        prefs.syncTokenTimerSeconds > 0 ? prefs.syncTokenTimerSeconds : null,
      );
      showToast(`${strings.sessionTokenResetToast} (${data.tokenState.token})`);
    } catch {
      showToast(strings.saveErrorToast);
    } finally {
      setIsRefreshingToken(false);
    }
  };

  const handleUpdateSyncTokenTimer = (rawSeconds: number) => {
    const clamped = clampSyncTokenTimerSeconds(rawSeconds);
    timerAnchorRef.current = Date.now();
    setShowTokenRefreshPopup(false);
    setPrefs((prev) => ({ ...prev, syncTokenTimerSeconds: clamped }));
    setSyncTokenRemainingSeconds(clamped > 0 ? clamped : null);
    showToast(
      `${strings.syncTokenTimerSavedToast}: ${clamped > 0 ? `${clamped}s` : strings.syncTokenTimerOff}`,
    );
  };

  const handleResetDefaults = () => {
    timerAnchorRef.current = Date.now();
    setShowTokenRefreshPopup(false);
    setPrefs({ ...DEFAULT_PREFERENCES });
    setSyncTokenRemainingSeconds(
      DEFAULT_PREFERENCES.syncTokenTimerSeconds > 0
        ? DEFAULT_PREFERENCES.syncTokenTimerSeconds
        : null,
    );
    showToast(stringsFor(DEFAULT_PREFERENCES.language).settingsResetDefaultsToast);
  };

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
            onSelectSection={(sec) => {
              setPortalSection(sec);
              setPortalUrl(resolvePortalUrl(sec));
            }}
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

      {showTokenRefreshPopup && (
        <TokenRefreshDialog
          strings={strings}
          tokenState={tokenState}
          intervalSeconds={prefs.syncTokenTimerSeconds}
          isRefreshing={isRefreshingToken}
          onRefreshNow={() => void handleRefreshCaptchaToken()}
          onSnooze={() => {
            timerAnchorRef.current = Date.now();
            setShowTokenRefreshPopup(false);
            setSyncTokenRemainingSeconds(
              prefs.syncTokenTimerSeconds > 0 ? prefs.syncTokenTimerSeconds : null,
            );
          }}
          onOpenSettings={() => {
            setShowTokenRefreshPopup(false);
            setActiveTab('settings');
          }}
        />
      )}

      {/* Toast Notification */}
      {toast && (
        <div
          role="status"
          aria-live="polite"
          data-testid="app-toast"
          className="no-print fixed right-4 bottom-20 z-40 flex max-w-sm items-center gap-2.5 rounded-xl border border-[var(--color-outline)] bg-[var(--color-on-surface)] px-4 py-3 text-xs font-medium text-[var(--color-surface)] shadow-lg md:bottom-6"
        >
          <CheckCircle2 className="h-4 w-4 shrink-0 text-[#7CD69D]" aria-hidden="true" />
          <span className="flex-1">{toast.text}</span>
        </div>
      )}
    </div>
  );
}

export default App;
