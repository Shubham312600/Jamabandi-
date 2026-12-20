import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { CheckCircle2 } from 'lucide-react';
import { TopNav, type WebTab } from './components/TopNav.tsx';
import { PlotPresetModal } from './components/PlotPresetModal.tsx';
import { TokenRefreshDialog } from './components/TokenRefreshDialog.tsx';
import { PdfViewerModal } from './components/PdfViewerModal.tsx';
import { HomeScreen } from './screens/HomeScreen.tsx';
import { LiveLookupScreen } from './screens/LiveLookupScreen.tsx';
import { PortalScreen } from './screens/PortalScreen.tsx';
import { VaultScreen } from './screens/VaultScreen.tsx';
import { StampDutyScreen } from './screens/StampDutyScreen.tsx';
import { GuideScreen } from './screens/GuideScreen.tsx';
import {
  getModuleMeta,
  isErrorPageUrl,
  PORTAL_HOME_URL,
  resolvePortalUrl,
} from './data/catalog.ts';
import { stringsFor } from './i18n/strings.ts';
import type {
  CaptchaTokenState,
  DiscoveredMenuLink,
  FormRadioGroup,
  FormRadioOption,
  FormSelectField,
  FormSubmitButton,
  NativePortalPage,
  PlotPreset,
  PortalCaptchaResponse,
  PortalMenuResponse,
  PortalPageResponse,
  PortalSectionId,
  ResilienceMeta,
  RetryQueueItem,
  SavedRecord,
} from './shared/types.ts';
import {
  downloadDataUrlAsPdf,
  generatePdfDataUrlFromTables,
  loadOrCreateSessionId,
  loadPlotPresets,
  loadPreferences,
  loadVaultRecords,
  savePreferences,
  saveVaultRecords,
  saveVaultSafePresets,
  type AppPreferences,
  type AppTheme,
} from './utils/storage.ts';
import { clampSyncTokenTimerSeconds } from './utils/calculator.ts';
import {
  advanceRetryQueueAfterFailure,
  createRetryQueueItem,
  loadBrowserMenuSnapshot,
  loadBrowserPageSnapshot,
  saveBrowserMenuSnapshot,
  saveBrowserPageSnapshot,
} from './utils/resilience.ts';

interface ToastMessage {
  id: number;
  text: string;
  openVault?: boolean;
}

export function App() {
  const [prefs, setPrefs] = useState<AppPreferences>(() => loadPreferences());
  const [activeTab, setActiveTab] = useState<WebTab>('home');
  const [records, setRecords] = useState<SavedRecord[]>(() => loadVaultRecords());
  const [presets, setPresets] = useState<PlotPreset[]>(() => loadPlotPresets());
  const [sessionId] = useState<string>(() => loadOrCreateSessionId());

  const [discoveredMenu, setDiscoveredMenu] = useState<DiscoveredMenuLink[]>([]);
  const [menuResilience, setMenuResilience] = useState<ResilienceMeta | null>(null);
  const [isMenuLoading, setIsMenuLoading] = useState(false);
  const [menuError, setMenuError] = useState<string | null>(null);

  const [lookupSection, setLookupSection] = useState<PortalSectionId>('nakal');
  const [lookupPage, setLookupPage] = useState<NativePortalPage | null>(null);
  const [lookupResilience, setLookupResilience] = useState<ResilienceMeta | null>(null);
  const [retryItem, setRetryItem] = useState<RetryQueueItem | null>(null);
  const [retryCountdownSeconds, setRetryCountdownSeconds] = useState<number | null>(null);
  const [selectValues, setSelectValues] = useState<Record<string, string>>({});
  const [radioValues, setRadioValues] = useState<Record<string, string>>({});
  const [textValues, setTextValues] = useState<Record<string, string>>({});
  const [isLookupLoading, setIsLookupLoading] = useState(false);
  const [isPostingBack, setIsPostingBack] = useState(false);
  const [lookupError, setLookupError] = useState<string | null>(null);

  const [portalSection, setPortalSection] = useState<PortalSectionId>('home');
  const [portalUrl, setPortalUrl] = useState<string>(PORTAL_HOME_URL);

  const [tokenState, setTokenState] = useState<CaptchaTokenState>(() => ({
    token: '--',
    refreshCount: 0,
    lastRefreshedAtMillis: 0,
    hasActiveSessionCookie: false,
  }));

  const [showPresetModal, setShowPresetModal] = useState(false);
  const [showStampCalculator, setShowStampCalculator] = useState(false);
  const [activePdfRecord, setActivePdfRecord] = useState<SavedRecord | null>(null);
  const [toast, setToast] = useState<ToastMessage | null>(null);

  // Sync Token Refresh Timer state
  const timerAnchorRef = useRef<number>(0);
  const isBusyRef = useRef<boolean>(false);

  useEffect(() => {
    isBusyRef.current = isLookupLoading || isPostingBack;
  }, [isLookupLoading, isPostingBack]);

  const [syncTokenRemainingSeconds, setSyncTokenRemainingSeconds] = useState<number | null>(
    prefs.syncTokenTimerSeconds > 0 ? prefs.syncTokenTimerSeconds : null,
  );
  const [showTokenRefreshPopup, setShowTokenRefreshPopup] = useState(false);
  const requestSeqRef = useRef(0);

  const effectiveTab: WebTab =
    !prefs.webPortalEnabled && activeTab === 'portal' ? 'lookup' : activeTab;

  const strings = useMemo(() => stringsFor(prefs.language), [prefs.language]);

  const showToast = useCallback((text: string, openVault = false) => {
    setToast({ id: Date.now(), text, openVault });
  }, []);

  useEffect(() => {
    if (!toast) return;
    const t = window.setTimeout(() => setToast(null), 4200);
    return () => window.clearTimeout(t);
  }, [toast]);

  // Sync dark mode class on <html>
  useEffect(() => {
    const root = document.documentElement;
    if (prefs.theme === 'dark') {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
    savePreferences(prefs);
  }, [prefs]);

  useEffect(() => {
    saveVaultRecords(records);
  }, [records]);

  useEffect(() => {
    saveVaultSafePresets(presets);
  }, [presets]);

  // Fetch initial session token & live menu from backend on mount
  const refreshLiveMenu = useCallback(async () => {
    setIsMenuLoading(true);
    setMenuError(null);
    try {
      const res = await fetch('/api/portal/menu');
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = (await res.json()) as PortalMenuResponse;
      if (data.reachable && data.links.length > 0) {
        setDiscoveredMenu(data.links);
        setMenuResilience(data.resilience ?? null);
        saveBrowserMenuSnapshot(data.links);
        return;
      }
      if (data.links && data.links.length > 0) {
        setDiscoveredMenu(data.links);
        setMenuResilience(data.resilience ?? null);
        setMenuError(data.errorMessage || strings.liveMenuError);
        return;
      }
      if (prefs.autoFallbackSnapshot) {
        const cached = loadBrowserMenuSnapshot();
        if (cached && cached.links.length > 0) {
          setDiscoveredMenu(cached.links);
          setMenuResilience({
            source: 'browser_cache',
            attempts: data.resilience?.attempts ?? 1,
            circuitState: data.resilience?.circuitState ?? 'open',
            cachedAtMillis: cached.savedAtMillis,
            cacheAgeSeconds: Math.max(0, Math.floor((Date.now() - cached.savedAtMillis) / 1000)),
            isTrafficBusy: true,
            lastError: data.errorMessage || null,
          });
          setMenuError(data.errorMessage || strings.liveMenuError);
          return;
        }
      }
      setDiscoveredMenu([]);
      setMenuResilience(data.resilience ?? null);
      setMenuError(data.errorMessage || strings.liveMenuError);
    } catch (err) {
      const msg = err instanceof Error ? err.message : strings.liveMenuError;
      if (prefs.autoFallbackSnapshot) {
        const cached = loadBrowserMenuSnapshot();
        if (cached && cached.links.length > 0) {
          setDiscoveredMenu(cached.links);
          setMenuResilience({
            source: 'browser_cache',
            attempts: 1,
            circuitState: 'open',
            cachedAtMillis: cached.savedAtMillis,
            cacheAgeSeconds: Math.max(0, Math.floor((Date.now() - cached.savedAtMillis) / 1000)),
            isTrafficBusy: true,
            lastError: msg,
          });
          setMenuError(msg);
          return;
        }
      }
      setMenuError(msg);
    } finally {
      setIsMenuLoading(false);
    }
  }, [prefs.autoFallbackSnapshot, strings.liveMenuError]);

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
        // Leave default until first portal interaction
      });

    fetch('/api/portal/menu')
      .then(async (res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return (await res.json()) as PortalMenuResponse;
      })
      .then((data) => {
        if (cancelled) return;
        if (data.reachable && data.links.length > 0) {
          setDiscoveredMenu(data.links);
          setMenuResilience(data.resilience ?? null);
          saveBrowserMenuSnapshot(data.links);
          return;
        }
        if (data.links.length > 0) {
          setDiscoveredMenu(data.links);
          setMenuResilience(data.resilience ?? null);
          setMenuError(data.errorMessage || null);
          return;
        }
        if (prefs.autoFallbackSnapshot) {
          const cached = loadBrowserMenuSnapshot();
          if (cached && cached.links.length > 0) {
            setDiscoveredMenu(cached.links);
            setMenuResilience({
              source: 'browser_cache',
              attempts: data.resilience?.attempts ?? 1,
              circuitState: data.resilience?.circuitState ?? 'open',
              cachedAtMillis: cached.savedAtMillis,
              cacheAgeSeconds: Math.max(0, Math.floor((Date.now() - cached.savedAtMillis) / 1000)),
              isTrafficBusy: true,
              lastError: data.errorMessage || null,
            });
            setMenuError(data.errorMessage || null);
            return;
          }
        }
        setDiscoveredMenu([]);
        setMenuResilience(data.resilience ?? null);
        if (!data.reachable) {
          setMenuError(data.errorMessage || null);
        }
      })
      .catch((err) => {
        if (cancelled) return;
        if (prefs.autoFallbackSnapshot) {
          const cached = loadBrowserMenuSnapshot();
          if (cached && cached.links.length > 0) {
            setDiscoveredMenu(cached.links);
            setMenuResilience({
              source: 'browser_cache',
              attempts: 1,
              circuitState: 'open',
              cachedAtMillis: cached.savedAtMillis,
              cacheAgeSeconds: Math.max(0, Math.floor((Date.now() - cached.savedAtMillis) / 1000)),
              isTrafficBusy: true,
              lastError: err instanceof Error ? err.message : 'Network error',
            });
          }
        }
        setMenuError(err instanceof Error ? err.message : 'Network error');
      });

    return () => {
      cancelled = true;
    };
  }, [prefs.autoFallbackSnapshot, sessionId]);

  const applyServerPage = useCallback(
    (
      page: NativePortalPage,
      newTokenState: CaptchaTokenState,
      options?: { resetTimer?: boolean; preserveExistingText?: boolean; clearCaptcha?: boolean },
    ) => {
      setLookupPage(page);
      setTokenState(newTokenState);

      const nextSelects: Record<string, string> = {};
      for (const f of page.selectFields) {
        nextSelects[f.name] = f.selectedValue;
      }
      setSelectValues(nextSelects);

      const nextRadios: Record<string, string> = {};
      for (const g of page.radioGroups) {
        nextRadios[g.name] = g.selectedValue;
      }
      setRadioValues(nextRadios);

      setTextValues((prev) => {
        const nextTexts: Record<string, string> = {};
        for (const tf of page.textFields) {
          if (tf.isCaptchaField) {
            nextTexts[tf.name] =
              !options?.clearCaptcha && options?.preserveExistingText ? prev[tf.name] || '' : '';
          } else {
            nextTexts[tf.name] =
              options?.preserveExistingText && prev[tf.name] !== undefined
                ? prev[tf.name]
                : tf.value || '';
          }
        }
        return nextTexts;
      });

      if (options?.resetTimer !== false) {
        timerAnchorRef.current = Date.now();
        setShowTokenRefreshPopup(false);
        setSyncTokenRemainingSeconds(
          prefs.syncTokenTimerSeconds > 0 ? prefs.syncTokenTimerSeconds : null,
        );
      }
    },
    [prefs.syncTokenTimerSeconds],
  );

  const queueAutoRetryFor = useCallback(
    (sectionId: PortalSectionId, explicitUrl?: string, announce = true) => {
      const targetUrl =
        explicitUrl && !isErrorPageUrl(explicitUrl)
          ? explicitUrl
          : resolvePortalUrl(sectionId, discoveredMenu);
      const svcCopy = strings.services[sectionId as Exclude<PortalSectionId, 'home'>];
      const label = svcCopy ? svcCopy.title : sectionId;
      const item = createRetryQueueItem({
        sectionId,
        url: targetUrl,
        label,
      });
      setRetryItem(item);
      setRetryCountdownSeconds(
        Math.max(0, Math.ceil((item.nextRetryAtMillis - Date.now()) / 1000)),
      );
      if (announce) {
        showToast(strings.resilienceQueueStartedToast);
      }
    },
    [discoveredMenu, showToast, strings.resilienceQueueStartedToast, strings.services],
  );

  const loadLookupModule = useCallback(
    async (sectionId: PortalSectionId, explicitUrl?: string, forceFresh = false) => {
      const seq = ++requestSeqRef.current;
      const canonicalUrl = resolvePortalUrl(sectionId, discoveredMenu);
      const targetUrl =
        explicitUrl && !isErrorPageUrl(explicitUrl) ? explicitUrl : canonicalUrl;
      setLookupSection(sectionId);
      setIsLookupLoading(true);
      setLookupError(null);
      try {
        const res = await fetch('/api/portal/page', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            url: targetUrl,
            sessionId,
            forceFresh,
            allowStaleCache: prefs.autoFallbackSnapshot,
          }),
        });
        const data = (await res.json()) as PortalPageResponse & { error?: string };
        if (seq !== requestSeqRef.current) return;
        if (data.tokenState) {
          setTokenState(data.tokenState);
        }
        if (res.ok && data.reachable && data.page) {
          setLookupResilience(data.resilience ?? { source: 'live', attempts: 1, circuitState: 'closed' });
          setRetryItem(null);
          setRetryCountdownSeconds(null);
          saveBrowserPageSnapshot(sectionId, targetUrl, data.page);
          applyServerPage(data.page, data.tokenState, { resetTimer: true });
          return;
        }
        // Server returned a stale cached snapshot preview while portal is busy/down
        if (data.page && prefs.autoFallbackSnapshot) {
          setLookupResilience(
            data.resilience ?? {
              source: 'stale_cache',
              attempts: 1,
              circuitState: 'open',
              isTrafficBusy: true,
              lastError: data.errorMessage || data.error || null,
            },
          );
          applyServerPage(data.page, data.tokenState, { resetTimer: false });
          if (prefs.autoQueueOnTraffic) {
            queueAutoRetryFor(sectionId, targetUrl, false);
          }
          return;
        }
        // Client-side offline browser snapshot fallback
        if (prefs.autoFallbackSnapshot) {
          const browserSnap = loadBrowserPageSnapshot(sectionId);
          if (browserSnap) {
            setLookupResilience({
              source: 'browser_cache',
              attempts: data.resilience?.attempts ?? 1,
              circuitState: data.resilience?.circuitState ?? 'open',
              cachedAtMillis: browserSnap.savedAtMillis,
              cacheAgeSeconds: Math.max(
                0,
                Math.floor((Date.now() - browserSnap.savedAtMillis) / 1000),
              ),
              isTrafficBusy: true,
              lastError: data.errorMessage || data.error || null,
            });
            applyServerPage(browserSnap.page, data.tokenState || tokenState, { resetTimer: false });
            if (prefs.autoQueueOnTraffic) {
              queueAutoRetryFor(sectionId, targetUrl, false);
            }
            return;
          }
        }
        setLookupPage(null);
        setLookupResilience(data.resilience ?? null);
        setSelectValues({});
        setRadioValues({});
        setTextValues({});
        setLookupError(data.errorMessage || data.error || strings.lookupErrorTitle);
        if (prefs.autoQueueOnTraffic && !forceFresh) {
          queueAutoRetryFor(sectionId, targetUrl, false);
        }
      } catch (err) {
        if (seq !== requestSeqRef.current) return;
        const errMsg = err instanceof Error ? err.message : strings.lookupErrorTitle;
        if (prefs.autoFallbackSnapshot) {
          const browserSnap = loadBrowserPageSnapshot(sectionId);
          if (browserSnap) {
            setLookupResilience({
              source: 'browser_cache',
              attempts: 1,
              circuitState: 'open',
              cachedAtMillis: browserSnap.savedAtMillis,
              cacheAgeSeconds: Math.max(
                0,
                Math.floor((Date.now() - browserSnap.savedAtMillis) / 1000),
              ),
              isTrafficBusy: true,
              lastError: errMsg,
            });
            applyServerPage(browserSnap.page, tokenState, { resetTimer: false });
            if (prefs.autoQueueOnTraffic) {
              queueAutoRetryFor(sectionId, targetUrl, false);
            }
            return;
          }
        }
        setLookupPage(null);
        setLookupError(errMsg);
        if (prefs.autoQueueOnTraffic && !forceFresh) {
          queueAutoRetryFor(sectionId, targetUrl, false);
        }
      } finally {
        if (seq === requestSeqRef.current) {
          setIsLookupLoading(false);
        }
      }
    },
    [
      applyServerPage,
      discoveredMenu,
      prefs.autoFallbackSnapshot,
      prefs.autoQueueOnTraffic,
      queueAutoRetryFor,
      sessionId,
      strings.lookupErrorTitle,
      tokenState,
    ],
  );

  const handleResyncApi = useCallback(async () => {
    const seq = ++requestSeqRef.current;
    const targetUrl = resolvePortalUrl(lookupSection, discoveredMenu);
    setIsLookupLoading(true);
    setIsPostingBack(false);
    setLookupError(null);
    try {
      const res = await fetch('/api/portal/resync', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ url: targetUrl, sessionId }),
      });
      const data = (await res.json()) as PortalPageResponse & { error?: string };
      if (seq !== requestSeqRef.current) return;
      if (data.tokenState) {
        setTokenState(data.tokenState);
      }
      timerAnchorRef.current = Date.now();
      setShowTokenRefreshPopup(false);
      if (prefs.syncTokenTimerSeconds > 0) {
        setSyncTokenRemainingSeconds(prefs.syncTokenTimerSeconds);
      }
      if (!res.ok || !data.reachable || !data.page) {
        setLookupResilience(data.resilience ?? null);
        if (!prefs.autoFallbackSnapshot) {
          setLookupPage(null);
          setSelectValues({});
          setRadioValues({});
          setTextValues({});
        }
        const errMsg = data.errorMessage || data.error || strings.lookupErrorTitle;
        setLookupError(errMsg);
        return;
      }
      setLookupResilience(data.resilience ?? { source: 'live', attempts: 1, circuitState: 'closed' });
      setRetryItem(null);
      setRetryCountdownSeconds(null);
      saveBrowserPageSnapshot(lookupSection, targetUrl, data.page);
      applyServerPage(data.page, data.tokenState, { resetTimer: true });
      showToast(`${strings.resyncApiSuccessToast} (${data.tokenState.token})`);
    } catch (err) {
      if (seq !== requestSeqRef.current) return;
      const errMsg = err instanceof Error ? err.message : strings.lookupErrorTitle;
      setLookupError(errMsg);
    } finally {
      if (seq === requestSeqRef.current) {
        setIsLookupLoading(false);
      }
    }
  }, [
    applyServerPage,
    discoveredMenu,
    lookupSection,
    prefs.autoFallbackSnapshot,
    prefs.syncTokenTimerSeconds,
    sessionId,
    showToast,
    strings.lookupErrorTitle,
    strings.resyncApiSuccessToast,
  ]);

  const handleSelectTab = useCallback(
    (tab: WebTab) => {
      setActiveTab(tab);
      if (tab === 'lookup' || tab === 'portal') {
        timerAnchorRef.current = Date.now();
        setShowTokenRefreshPopup(false);
        setSyncTokenRemainingSeconds(
          prefs.syncTokenTimerSeconds > 0 ? prefs.syncTokenTimerSeconds : null,
        );
      } else {
        setShowTokenRefreshPopup(false);
      }
      if (
        tab === 'lookup' &&
        !lookupPage &&
        !isLookupLoading &&
        (!retryItem || retryItem.status !== 'paused')
      ) {
        void loadLookupModule(lookupSection);
      }
    },
    [isLookupLoading, loadLookupModule, lookupPage, lookupSection, prefs.syncTokenTimerSeconds, retryItem],
  );

  // Sync Token Refresh Timer Ticker while on Live Fetch or Web Portal
  const isFetcherActive = effectiveTab === 'lookup' || effectiveTab === 'portal';
  useEffect(() => {
    const intervalSec = prefs.syncTokenTimerSeconds;
    if (intervalSec <= 0 || !isFetcherActive) {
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
  }, [isFetcherActive, prefs.syncTokenTimerSeconds]);

  // Execute one probe attempt for the queued auto-retry item
  const probeRetryQueueItem = useCallback(
    async (item: RetryQueueItem) => {
      if (isBusyRef.current) return;
      setRetryItem((prev) =>
        prev && prev.id === item.id ? { ...prev, status: 'probing' } : prev,
      );
      try {
        const res = await fetch('/api/portal/page', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            url: item.url,
            sessionId,
            forceFresh: true,
            allowStaleCache: false,
          }),
        });
        const data = (await res.json()) as PortalPageResponse & { error?: string };
        if (data.tokenState) {
          setTokenState(data.tokenState);
        }
        if (res.ok && data.reachable && data.page) {
          setLookupSection(item.sectionId);
          setLookupResilience(data.resilience ?? { source: 'live', attempts: 1, circuitState: 'closed' });
          setLookupError(null);
          setRetryItem(null);
          setRetryCountdownSeconds(null);
          saveBrowserPageSnapshot(item.sectionId, item.url, data.page);
          applyServerPage(data.page, data.tokenState, { resetTimer: true });
          showToast(strings.resilienceQueueRecoveredToast);
          return;
        }
        const errMsg = data.errorMessage || data.error || strings.lookupErrorTitle;
        setRetryItem((prev) => {
          if (!prev || prev.id !== item.id) return prev;
          const next = advanceRetryQueueAfterFailure(prev, errMsg);
          setRetryCountdownSeconds(
            next.status === 'waiting'
              ? Math.max(0, Math.ceil((next.nextRetryAtMillis - Date.now()) / 1000))
              : null,
          );
          return next;
        });
      } catch (err) {
        const errMsg = err instanceof Error ? err.message : strings.lookupErrorTitle;
        setRetryItem((prev) => {
          if (!prev || prev.id !== item.id) return prev;
          const next = advanceRetryQueueAfterFailure(prev, errMsg);
          setRetryCountdownSeconds(
            next.status === 'waiting'
              ? Math.max(0, Math.ceil((next.nextRetryAtMillis - Date.now()) / 1000))
              : null,
          );
          return next;
        });
      }
    },
    [
      applyServerPage,
      sessionId,
      showToast,
      strings.lookupErrorTitle,
      strings.resilienceQueueRecoveredToast,
    ],
  );

  const retryItemRef = useRef<RetryQueueItem | null>(null);
  useEffect(() => {
    retryItemRef.current = retryItem;
  }, [retryItem]);

  useEffect(() => {
    if (!retryItem || retryItem.status !== 'waiting') return;
    const id = window.setInterval(() => {
      const current = retryItemRef.current;
      if (!current || current.status !== 'waiting') return;
      const rem = Math.max(0, Math.ceil((current.nextRetryAtMillis - Date.now()) / 1000));
      setRetryCountdownSeconds(rem);
      if (rem === 0 && !isBusyRef.current) {
        void probeRetryQueueItem(current);
      }
    }, 1000);
    return () => window.clearInterval(id);
  }, [probeRetryQueueItem, retryItem]);

  const handleSelectDropdownChange = async (field: FormSelectField, newValue: string) => {
    if (!lookupPage) return;
    const updatedSelects = { ...selectValues, [field.name]: newValue };
    const changedIdx = lookupPage.selectFields.findIndex((f) => f.name === field.name);
    if (changedIdx >= 0) {
      for (let i = changedIdx + 1; i < lookupPage.selectFields.length; i += 1) {
        delete updatedSelects[lookupPage.selectFields[i].name];
      }
    }
    setSelectValues(updatedSelects);
    if (!field.triggersPostBack) return;

    const seq = ++requestSeqRef.current;
    setIsPostingBack(true);
    setLookupError(null);
    try {
      const res = await fetch('/api/portal/postback', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          sessionId,
          page: lookupPage,
          eventTarget: field.name,
          eventArgument: '',
          selectValues: updatedSelects,
          radioValues,
          textValues,
          fetchCaptchaImage: false,
          sourceModuleUrl: resolvePortalUrl(lookupSection, discoveredMenu),
        }),
      });
      const data = (await res.json()) as PortalPageResponse & { error?: string };
      if (seq !== requestSeqRef.current) return;
      if (data.tokenState) setTokenState(data.tokenState);
      if (!res.ok || !data.reachable || !data.page) {
        throw new Error(data.errorMessage || data.error || `HTTP ${res.status}`);
      }
      applyServerPage(data.page, data.tokenState, { resetTimer: false, preserveExistingText: true });
    } catch (err) {
      if (seq === requestSeqRef.current) {
        setLookupError(err instanceof Error ? err.message : 'Postback failed');
      }
    } finally {
      if (seq === requestSeqRef.current) setIsPostingBack(false);
    }
  };

  const handleSelectRadioChange = async (group: FormRadioGroup, opt: FormRadioOption) => {
    const updatedRadios = { ...radioValues, [group.name]: opt.value };
    setRadioValues(updatedRadios);
    if (!lookupPage || !opt.triggersPostBack) return;

    const seq = ++requestSeqRef.current;
    setIsPostingBack(true);
    setLookupError(null);
    try {
      const res = await fetch('/api/portal/postback', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          sessionId,
          page: lookupPage,
          eventTarget: opt.postBackTarget || group.name,
          eventArgument: '',
          selectValues,
          radioValues: updatedRadios,
          textValues,
          sourceModuleUrl: resolvePortalUrl(lookupSection, discoveredMenu),
        }),
      });
      const data = (await res.json()) as PortalPageResponse & { error?: string };
      if (seq !== requestSeqRef.current) return;
      if (data.tokenState) setTokenState(data.tokenState);
      if (!res.ok || !data.reachable || !data.page) {
        setLookupError(data.errorMessage || data.error || `HTTP ${res.status}`);
        return;
      }
      applyServerPage(data.page, data.tokenState, { resetTimer: false, preserveExistingText: true });
    } catch (err) {
      if (seq === requestSeqRef.current) {
        setLookupError(err instanceof Error ? err.message : 'Postback failed');
      }
    } finally {
      if (seq === requestSeqRef.current) setIsPostingBack(false);
    }
  };

  const handleRefreshCaptcha = async () => {
    if (!lookupPage) return;
    const seq = ++requestSeqRef.current;
    setIsPostingBack(true);
    try {
      const res = await fetch('/api/portal/captcha', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          sessionId,
          imageUrl: lookupPage.captchaImageUrl,
          refererUrl: lookupPage.currentUrl,
          page: lookupPage,
          selectValues,
          radioValues,
          textValues,
        }),
      });
      const data = (await res.json()) as PortalCaptchaResponse & {
        page?: NativePortalPage;
        error?: string;
      };
      if (seq !== requestSeqRef.current) return;
      if (!res.ok) throw new Error(data.error || `HTTP ${res.status}`);
      setTokenState(data.tokenState);
      if (data.page) {
        applyServerPage(data.page, data.tokenState, {
          resetTimer: true,
          preserveExistingText: true,
          clearCaptcha: true,
        });
        showToast(`${strings.captchaTokenRefreshedToast} (${data.tokenState.token})`);
        return;
      }
      setLookupPage((prev) =>
        prev
          ? {
              ...prev,
              captchaImageDataUrl: data.captchaImageDataUrl,
              captchaRefreshToken: data.tokenState.token,
            }
          : prev,
      );
      setTextValues((prev) => {
        const next = { ...prev };
        for (const tf of lookupPage.textFields) {
          if (tf.isCaptchaField) next[tf.name] = '';
        }
        return next;
      });
      timerAnchorRef.current = Date.now();
      setShowTokenRefreshPopup(false);
      if (data.reachable && data.captchaImageDataUrl) {
        showToast(`${strings.captchaTokenRefreshedToast} (${data.tokenState.token})`);
      } else {
        showToast(data.errorMessage || strings.lookupCaptchaUnavailable);
      }
    } catch (err) {
      if (seq === requestSeqRef.current) {
        showToast(err instanceof Error ? err.message : strings.lookupCaptchaUnavailable);
      }
    } finally {
      if (seq === requestSeqRef.current) setIsPostingBack(false);
    }
  };

  const handleResetSessionToken = async () => {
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
      if (prefs.syncTokenTimerSeconds > 0) {
        setSyncTokenRemainingSeconds(prefs.syncTokenTimerSeconds);
      }
      showToast(`${strings.sessionTokenResetToast} (${data.tokenState.token})`);
      if (activeTab === 'lookup' || lookupPage) {
        await loadLookupModule(lookupSection, undefined, true);
      }
    } catch {
      showToast(strings.saveErrorToast);
    }
  };

  const handleSubmitLookupForm = async (button: FormSubmitButton) => {
    if (!lookupPage) return;
    const seq = ++requestSeqRef.current;
    setIsPostingBack(true);
    setLookupError(null);
    try {
      const res = await fetch('/api/portal/postback', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          sessionId,
          page: lookupPage,
          eventTarget: button.isPostBackLink ? button.postBackTarget || '' : '',
          eventArgument: button.isPostBackLink ? button.postBackArgument || '' : '',
          selectValues,
          radioValues,
          textValues,
          submitButton: button,
          fetchCaptchaImage: true,
          sourceModuleUrl: resolvePortalUrl(lookupSection, discoveredMenu),
        }),
      });
      const data = (await res.json()) as PortalPageResponse & { error?: string };
      if (seq !== requestSeqRef.current) return;
      if (data.tokenState) setTokenState(data.tokenState);
      if (!res.ok || !data.reachable || !data.page) {
        throw new Error(data.errorMessage || data.error || `HTTP ${res.status}`);
      }
      applyServerPage(data.page, data.tokenState, {
        resetTimer: true,
        preserveExistingText: true,
        clearCaptcha: true,
      });
    } catch (err) {
      if (seq === requestSeqRef.current) {
        setLookupError(err instanceof Error ? err.message : 'Submit failed');
      }
    } finally {
      if (seq === requestSeqRef.current) setIsPostingBack(false);
    }
  };

  const handleExportLookupPdf = () => {
    if (!lookupPage || lookupPage.tables.length === 0) return;
    const title = lookupPage.pageTitle || `Jamabandi ${lookupSection}`;
    const { dataUrl, sizeBytes } = generatePdfDataUrlFromTables({
      title,
      sourceUrl: lookupPage.currentUrl,
      tables: lookupPage.tables,
      serverNotice: lookupPage.serverNotice,
    });
    const distField = lookupPage.selectFields.find((f) => f.label.toLowerCase().includes('district'));
    const tehField = lookupPage.selectFields.find((f) => f.label.toLowerCase().includes('tehsil'));
    const vilField = lookupPage.selectFields.find((f) => f.label.toLowerCase().includes('village'));
    const districtLabel =
      distField?.options.find((o) => o.value === selectValues[distField.name])?.label || '';
    const tehsilLabel =
      tehField?.options.find((o) => o.value === selectValues[tehField.name])?.label || '';
    const villageLabel =
      vilField?.options.find((o) => o.value === selectValues[vilField.name])?.label || '';

    const rec: SavedRecord = {
      id: `rec_${Date.now()}`,
      title,
      recordType: getModuleMeta(lookupSection).recordType,
      district: districtLabel,
      tehsil: tehsilLabel,
      village: villageLabel,
      khewatNumber: '',
      khasraNumber: '',
      ownerName: '',
      sourceUrl: lookupPage.currentUrl,
      fileSizeBytes: sizeBytes,
      savedAtMillis: Date.now(),
      tables: lookupPage.tables,
      serverNotice: lookupPage.serverNotice,
      pdfDataUrl: dataUrl,
    };
    setRecords((prev) => [rec, ...prev]);
    downloadDataUrlAsPdf(dataUrl, title);
    showToast(strings.savedSnapshotToast, true);
  };

  const handleCopyText = async (text: string) => {
    try {
      await navigator.clipboard.writeText(text);
    } catch {
      // Ignore clipboard permission denials in headless browsers
    }
    showToast(`${strings.copiedToastPrefix} ${text}`);
  };

  const handleApplyPresetInLookup = (preset: PlotPreset) => {
    const token = preset.khasraNumber || preset.khewatNumber || preset.ownerName || preset.village;
    if (token) void handleCopyText(token);
    if (lookupPage) {
      const nonCaptcha = lookupPage.textFields.find((f) => !f.isCaptchaField);
      if (nonCaptcha && token) {
        setTextValues((prev) => ({ ...prev, [nonCaptcha.name]: token }));
      }
    }
    handleSelectTab('lookup');
  };

  const handleOpenModule = (sectionId: PortalSectionId) => {
    const meta = getModuleMeta(sectionId);
    if (meta.isOfflineCalculator) {
      setShowStampCalculator(true);
      return;
    }
    if (meta.supportsNativeFetcher) {
      setActiveTab('lookup');
      void loadLookupModule(sectionId);
      return;
    }
    const resolved = resolvePortalUrl(sectionId, discoveredMenu);
    setPortalSection(sectionId);
    setPortalUrl(resolved);
    if (prefs.webPortalEnabled) {
      handleSelectTab('portal');
    } else {
      showToast(strings.webPortalDisabledToast);
    }
  };

  const handleOpenPortalUrl = (url: string, sectionId: PortalSectionId) => {
    setPortalSection(sectionId);
    setPortalUrl(url);
    if (prefs.webPortalEnabled) {
      handleSelectTab('portal');
    } else {
      setActiveTab('lookup');
      void loadLookupModule(sectionId, url);
    }
  };

  const handleUpdateSyncTokenTimer = (rawSeconds: number) => {
    const clamped = clampSyncTokenTimerSeconds(rawSeconds);
    timerAnchorRef.current = Date.now();
    setShowTokenRefreshPopup(false);
    setPrefs((prev) => ({ ...prev, syncTokenTimerSeconds: clamped }));
    setSyncTokenRemainingSeconds(clamped > 0 ? clamped : null);
    showToast(`${strings.syncTokenTimerSavedToast}: ${clamped > 0 ? `${clamped}s` : strings.syncTokenTimerOff}`);
  };

  return (
    <div className="min-h-screen bg-[var(--color-background)] text-[var(--color-on-background)]">
      <TopNav
        activeTab={effectiveTab}
        webPortalEnabled={prefs.webPortalEnabled}
        language={prefs.language}
        strings={strings}
        onSelectTab={handleSelectTab}
        onToggleLanguage={() =>
          setPrefs((p) => ({ ...p, language: p.language === 'en' ? 'hi' : 'en' }))
        }
        onOpenStampCalculator={() => setShowStampCalculator(true)}
      />

      <main>
        {effectiveTab === 'home' && (
          <HomeScreen
            strings={strings}
            webPortalEnabled={prefs.webPortalEnabled}
            tokenState={tokenState}
            syncTokenTimerSeconds={prefs.syncTokenTimerSeconds}
            syncTokenRemainingSeconds={syncTokenRemainingSeconds}
            presets={presets}
            recentRecords={records}
            discoveredMenu={discoveredMenu}
            menuResilience={menuResilience}
            isMenuLoading={isMenuLoading}
            menuError={menuError}
            onOpenModule={handleOpenModule}
            onOpenPortalUrl={handleOpenPortalUrl}
            onOpenStampCalculator={() => setShowStampCalculator(true)}
            onRefreshLiveMenu={() => void refreshLiveMenu()}
            onResetSessionToken={() => void handleResetSessionToken()}
            onAddPreset={() => setShowPresetModal(true)}
            onDeletePreset={(id) => setPresets((p) => p.filter((x) => x.id !== id))}
            onUsePresetInLookup={handleApplyPresetInLookup}
            onOpenRecord={setActivePdfRecord}
            onViewAllVault={() => handleSelectTab('vault')}
            onCopyText={(txt) => void handleCopyText(txt)}
          />
        )}

        {effectiveTab === 'lookup' && (
          <LiveLookupScreen
            strings={strings}
            sectionId={lookupSection}
            targetUrl={resolvePortalUrl(lookupSection, discoveredMenu)}
            page={lookupPage}
            selectValues={selectValues}
            radioValues={radioValues}
            textValues={textValues}
            isLoading={isLookupLoading}
            isPostingBack={isPostingBack}
            errorMessage={lookupError}
            resilience={lookupResilience}
            retryItem={retryItem}
            retryCountdownSeconds={retryCountdownSeconds}
            tokenState={tokenState}
            syncTokenTimerSeconds={prefs.syncTokenTimerSeconds}
            syncTokenRemainingSeconds={syncTokenRemainingSeconds}
            wideTableView={prefs.desktopViewport}
            presets={presets}
            onSelectModule={(id) => void loadLookupModule(id)}
            onReloadPage={() => void loadLookupModule(lookupSection, undefined, true)}
            onResyncApi={() => void handleResyncApi()}
            onQueueAutoRetry={() => queueAutoRetryFor(lookupSection)}
            onRetryQueueNow={() => {
              if (retryItem) void probeRetryQueueItem(retryItem);
            }}
            onToggleRetryPause={() => {
              setRetryItem((prev) => {
                if (!prev) return prev;
                if (prev.status === 'paused') {
                  const nextAt = Date.now() + 5000;
                  setRetryCountdownSeconds(5);
                  return { ...prev, status: 'waiting', nextRetryAtMillis: nextAt };
                }
                setRetryCountdownSeconds(null);
                return { ...prev, status: 'paused' };
              });
            }}
            onCancelRetryQueue={() => {
              setRetryItem(null);
              setRetryCountdownSeconds(null);
            }}
            onSelectDropdownChange={(f, val) => void handleSelectDropdownChange(f, val)}
            onSelectRadioChange={(g, opt) => void handleSelectRadioChange(g, opt)}
            onTextChange={(name, val) => setTextValues((p) => ({ ...p, [name]: val }))}
            onRefreshCaptcha={() => void handleRefreshCaptcha()}
            onResetSessionToken={() => void handleResetSessionToken()}
            onSubmitForm={(btn) => void handleSubmitLookupForm(btn)}
            onExportPdf={handleExportLookupPdf}
            onOpenInWebPortal={handleOpenPortalUrl}
            onApplyPreset={handleApplyPresetInLookup}
            onOpenTimerSettings={() => handleSelectTab('guide')}
          />
        )}

        {effectiveTab === 'portal' && prefs.webPortalEnabled && (
          <PortalScreen
            strings={strings}
            currentUrl={portalUrl}
            activeSection={portalSection}
            tokenState={tokenState}
            syncTokenTimerSeconds={prefs.syncTokenTimerSeconds}
            syncTokenRemainingSeconds={syncTokenRemainingSeconds}
            desktopViewport={prefs.desktopViewport}
            presets={presets}
            onToggleDesktopViewport={() =>
              setPrefs((p) => ({ ...p, desktopViewport: !p.desktopViewport }))
            }
            onSelectSection={(sec) => {
              setPortalSection(sec);
              setPortalUrl(resolvePortalUrl(sec, discoveredMenu));
            }}
            onRefreshCaptchaToken={() => void handleRefreshCaptcha()}
            onResetSessionToken={() => void handleResetSessionToken()}
            onOpenInLiveFetch={(sec) => {
              setActiveTab('lookup');
              void loadLookupModule(sec);
            }}
            onSaveManualRecord={(payload) => {
              const tables = [
                {
                  title: payload.title,
                  headers: ['Field', 'Value'],
                  rows: [
                    ['Category', payload.recordType],
                    ['District', payload.district || '-'],
                    ['Tehsil', payload.tehsil || '-'],
                    ['Village', payload.village || '-'],
                    ['Khewat No.', payload.khewat || '-'],
                    ['Khasra No.', payload.khasra || '-'],
                    ['Owner', payload.owner || '-'],
                  ],
                },
              ];
              const { dataUrl, sizeBytes } = generatePdfDataUrlFromTables({
                title: payload.title,
                sourceUrl: payload.sourceUrl,
                tables,
              });
              const rec: SavedRecord = {
                id: `rec_${Date.now()}`,
                title: payload.title,
                recordType: payload.recordType,
                district: payload.district,
                tehsil: payload.tehsil,
                village: payload.village,
                khewatNumber: payload.khewat,
                khasraNumber: payload.khasra,
                ownerName: payload.owner,
                sourceUrl: payload.sourceUrl,
                fileSizeBytes: sizeBytes,
                savedAtMillis: Date.now(),
                tables,
                pdfDataUrl: dataUrl,
              };
              setRecords((prev) => [rec, ...prev]);
              downloadDataUrlAsPdf(dataUrl, payload.title);
              showToast(strings.savedSnapshotToast, true);
            }}
            onOpenVault={() => handleSelectTab('vault')}
            onCopyText={(txt) => void handleCopyText(txt)}
          />
        )}

        {effectiveTab === 'vault' && (
          <VaultScreen
            strings={strings}
            records={records}
            onOpenRecord={setActivePdfRecord}
            onDeleteRecord={(id) => setRecords((prev) => prev.filter((r) => r.id !== id))}
            onGoToLiveFetch={() => handleSelectTab('lookup')}
          />
        )}

        {effectiveTab === 'guide' && (
          <GuideScreen
            strings={strings}
            language={prefs.language}
            theme={prefs.theme}
            desktopViewport={prefs.desktopViewport}
            webPortalEnabled={prefs.webPortalEnabled}
            autoFallbackSnapshot={prefs.autoFallbackSnapshot}
            autoQueueOnTraffic={prefs.autoQueueOnTraffic}
            syncTokenTimerSeconds={prefs.syncTokenTimerSeconds}
            tokenState={tokenState}
            onSelectLanguage={(lang) => setPrefs((p) => ({ ...p, language: lang }))}
            onSelectTheme={(t: AppTheme) => setPrefs((p) => ({ ...p, theme: t }))}
            onToggleDesktopViewport={(enabled) =>
              setPrefs((p) => ({ ...p, desktopViewport: enabled }))
            }
            onToggleWebPortalEnabled={(enabled) =>
              setPrefs((p) => ({ ...p, webPortalEnabled: enabled }))
            }
            onToggleAutoFallbackSnapshot={(enabled) =>
              setPrefs((p) => ({ ...p, autoFallbackSnapshot: enabled }))
            }
            onToggleAutoQueueOnTraffic={(enabled) =>
              setPrefs((p) => ({ ...p, autoQueueOnTraffic: enabled }))
            }
            onUpdateSyncTokenTimer={handleUpdateSyncTokenTimer}
            onResetSessionToken={() => void handleResetSessionToken()}
          />
        )}
      </main>

      {/* Modals */}
      {showPresetModal && (
        <PlotPresetModal
          strings={strings}
          onClose={() => setShowPresetModal(false)}
          onSave={(presetData) => {
            const newPreset: PlotPreset = {
              ...presetData,
              id: `preset_${Date.now()}`,
              createdAtMillis: Date.now(),
            };
            setPresets((prev) => [newPreset, ...prev]);
          }}
        />
      )}

      {showStampCalculator && (
        <StampDutyScreen
          strings={strings}
          onClose={() => setShowStampCalculator(false)}
          onLookupCollectorRates={() => {
            setShowStampCalculator(false);
            setActiveTab('lookup');
            void loadLookupModule('collector_rates');
          }}
        />
      )}

      {activePdfRecord && (
        <PdfViewerModal
          record={activePdfRecord}
          strings={strings}
          onClose={() => setActivePdfRecord(null)}
        />
      )}

      {showTokenRefreshPopup && (
        <TokenRefreshDialog
          strings={strings}
          tokenState={tokenState}
          intervalSeconds={prefs.syncTokenTimerSeconds}
          onRefreshNow={() => void handleResetSessionToken()}
          onSnooze={() => {
            timerAnchorRef.current = Date.now();
            setShowTokenRefreshPopup(false);
            setSyncTokenRemainingSeconds(
              prefs.syncTokenTimerSeconds > 0 ? prefs.syncTokenTimerSeconds : null,
            );
          }}
          onOpenSettings={() => {
            setShowTokenRefreshPopup(false);
            setActiveTab('guide');
          }}
        />
      )}

      {/* Toast Notification */}
      {toast && (
        <div
          role="status"
          className="fixed right-4 bottom-20 z-40 flex max-w-sm items-center gap-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-on-surface)] px-4 py-3 text-xs font-medium text-[var(--color-surface)] shadow-lg md:bottom-6"
        >
          <CheckCircle2 className="h-4 w-4 shrink-0 text-[#7CD69D]" />
          <span className="flex-1">{toast.text}</span>
          {toast.openVault && (
            <button
              type="button"
              onClick={() => {
                setToast(null);
                setActiveTab('vault');
              }}
              className="shrink-0 font-bold text-[#7CD69D] underline"
            >
              {strings.navVault}
            </button>
          )}
        </div>
      )}
    </div>
  );
}

export default App;
