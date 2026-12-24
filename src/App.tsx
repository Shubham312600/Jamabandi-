import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { CheckCircle2 } from 'lucide-react';
import type { User } from 'firebase/auth';
import { TopNav, type WebNotificationItem, type WebTab } from './components/TopNav.tsx';
import { TokenRefreshDialog } from './components/TokenRefreshDialog.tsx';
import { PortalScreen } from './screens/PortalScreen.tsx';
import { LiveLookupScreen } from './screens/LiveLookupScreen.tsx';
import { SettingsScreen } from './screens/SettingsScreen.tsx';
import { UtilitiesScreen } from './screens/UtilitiesScreen.tsx';
import { AiAssistantScreen } from './screens/AiAssistantScreen.tsx';
import {
  deleteJamabandiDriveFile,
  DRIVE_FOLDER_NAME,
  DriveAuthExpiredError,
  getInMemoryDriveToken,
  getVerifiedAuthHeaders,
  initGoogleAuth,
  listJamabandiDriveFiles,
  signInWithGoogleForDrive,
  signOutGoogleAccount,
  uploadFileToJamabandiDrive,
  type DriveFileItem,
} from './services/googleAuthDrive.ts';
import {
  deleteCloudPickedDriveFile,
  isQuotaExceededError,
  listCloudPickedDriveFiles,
  listCloudRecords,
  loadCloudPreferences,
  saveCloudPickedDriveFile,
  saveCloudPreferences,
  saveCloudRecordMeta,
} from './services/firebase.ts';
import { openGoogleDrivePicker } from './services/googlePicker.ts';
import { mergeCloudAndLocalRecords, type PickedDriveFile } from './utils/cloudValidation.ts';
import { isErrorPageUrl, PORTAL_HOME_URL, resolvePortalUrl } from './data/catalog.ts';
import { stringsFor } from './i18n/strings.ts';
import type {
  CaptchaTokenState,
  DiagnosticStageName,
  DiscoveredMenuLink,
  FetchMode,
  FormRadioGroup,
  FormRadioOption,
  FormSelectField,
  FormSubmitButton,
  ImportedDocumentResult,
  NativePortalPage,
  PortalCaptchaResponse,
  PortalDiagnosticsReport,
  PortalErrorCode,
  PortalMenuResponse,
  PortalPageResponse,
  PortalSectionId,
  ResilienceMeta,
  RetryQueueItem,
  SavedRecord,
  SessionStatus,
} from './shared/types.ts';
import type { AiAppContextSnapshot } from './shared/aiTypes.ts';
import { parseImportedOfficialDocument } from './utils/documentImport.ts';
import {
  dataUrlToBytes,
  DOCX_MIME,
  downloadBytesAsFile,
  generateDocxBytes,
  generateXlsxBytes,
  sanitizeExportFileName,
  shareFileDirectly,
  XLSX_MIME,
} from './utils/documentExport.ts';
import {
  DEFAULT_PREFERENCES,
  downloadDataUrlAsPdf,
  generatePdfDataUrlFromTables,
  loadOrCreateSessionId,
  loadPlotPresets,
  loadPreferences,
  loadVaultRecords,
  rotateSessionId,
  savePreferences,
  saveVaultRecords,
  type AppPreferences,
  type AppTheme,
} from './utils/storage.ts';
import { clampSyncTokenTimerSeconds } from './utils/calculator.ts';
import {
  advanceRetryQueueAfterFailure,
  createRetryQueueItem,
  loadBrowserMenuSnapshot,
  loadBrowserPageSnapshot,
  loadRetryQueueItem,
  resetDependentSelectState,
  saveBrowserMenuSnapshot,
  saveBrowserPageSnapshot,
  saveRetryQueueItem,
} from './utils/resilience.ts';
import { resolveSelectPostBackEvent } from './utils/aspNetForm.ts';

interface ToastMessage {
  id: number;
  text: string;
}

export function App() {
  const [prefs, setPrefs] = useState<AppPreferences>(() => loadPreferences());
  const [activeTab, setActiveTab] = useState<WebTab>('home');
  const [aiLaunchIntent] = useState<{
    id: number;
    subTab?: 'chat' | 'nakal' | 'tools' | 'memory';
    draft?: string;
    persona?: 'land_guide' | 'simple_citizen';
    autoFocus?: boolean;
    openAttachmentPicker?: boolean;
    focusSection?: 'extract' | 'compare';
  } | null>(null);
  const [sessionId, setSessionId] = useState<string>(() => loadOrCreateSessionId());
  const [presets] = useState(() => loadPlotPresets());
  const [vaultRecords, setVaultRecords] = useState<SavedRecord[]>(() => loadVaultRecords());
  const [selectedVaultRecordId, setSelectedVaultRecordId] = useState<string | null>(null);

  const [discoveredMenu, setDiscoveredMenu] = useState<DiscoveredMenuLink[]>([]);
  const [portalSection, setPortalSection] = useState<PortalSectionId>('home');
  const [portalUrl, setPortalUrl] = useState<string>(PORTAL_HOME_URL);

  // Smart Resilient Fetch state
  const [lookupSection, setLookupSection] = useState<PortalSectionId>('nakal');
  const [lookupPage, setLookupPage] = useState<NativePortalPage | null>(null);
  const [lookupResilience, setLookupResilience] = useState<ResilienceMeta | null>(null);
  const [retryItem, setRetryItem] = useState<RetryQueueItem | null>(() => loadRetryQueueItem());
  const [retryCountdownSeconds, setRetryCountdownSeconds] = useState<number | null>(() => {
    const initial = loadRetryQueueItem();
    if (!initial || initial.status !== 'waiting') return null;
    return Math.max(0, Math.ceil((initial.nextRetryAtMillis - Date.now()) / 1000));
  });
  const [selectValues, setSelectValues] = useState<Record<string, string>>({});
  const [radioValues, setRadioValues] = useState<Record<string, string>>({});
  const [textValues, setTextValues] = useState<Record<string, string>>({});
  const [isLookupLoading, setIsLookupLoading] = useState(false);
  const [isPostingBack, setIsPostingBack] = useState(false);
  const [lookupError, setLookupError] = useState<string | null>(null);
  const [lookupErrorCode, setLookupErrorCode] = useState<PortalErrorCode | null>(null);
  const [lookupErrorStage, setLookupErrorStage] = useState<DiagnosticStageName | null>(null);
  const [fetchMode, setFetchMode] = useState<FetchMode>('backend_integration');
  const [backendReachable, setBackendReachable] = useState<boolean | null>(null);
  const [sessionStatus, setSessionStatus] = useState<SessionStatus>('uninitialized');
  const [lastLiveSuccessAtMillis, setLastLiveSuccessAtMillis] = useState<number | null>(null);
  const [diagnosticsReport, setDiagnosticsReport] = useState<PortalDiagnosticsReport | null>(null);
  const [isRunningDiagnostics, setIsRunningDiagnostics] = useState(false);
  const [importedDoc, setImportedDoc] = useState<ImportedDocumentResult | null>(null);
  const [importError, setImportError] = useState<string | null>(null);

  const [tokenState, setTokenState] = useState<CaptchaTokenState>(() => ({
    captchaState: 'not_requested',
    challengePresent: false,
    refreshCount: 0,
    lastRefreshedAtMillis: 0,
    hasActiveSessionCookie: false,
  }));
  const [isRefreshingToken, setIsRefreshingToken] = useState(false);

  // Google Account & Drive Backup state (in-memory access token only)
  const [authUser, setAuthUser] = useState<User | null>(null);
  const [isCheckingAuth, setIsCheckingAuth] = useState(true);
  const [isSigningIn, setIsSigningIn] = useState(false);
  const [authNotice, setAuthNotice] = useState<string | null>(null);
  const [driveFiles, setDriveFiles] = useState<DriveFileItem[]>([]);
  const [pickedDriveFiles, setPickedDriveFiles] = useState<PickedDriveFile[]>([]);
  const [isLoadingDriveFiles, setIsLoadingDriveFiles] = useState(false);
  const [driveError, setDriveError] = useState<string | null>(null);
  const [isUploadingToDrive, setIsUploadingToDrive] = useState(false);
  const [isSavingToDrive, setIsSavingToDrive] = useState(false);
  const [isOpeningPicker, setIsOpeningPicker] = useState(false);
  const [isSyncingCloud, setIsSyncingCloud] = useState(false);
  const [cloudSyncStatus, setCloudSyncStatus] = useState<string | null>(null);
  const [cloudSyncError, setCloudSyncError] = useState<string | null>(null);

  const [toast, setToast] = useState<ToastMessage | null>(null);
  const [notifications, setNotifications] = useState<WebNotificationItem[]>([]);
  const sessionTokenRef = useRef<string | null>(null);
  const lastAuthUidRef = useRef<string | null>(null);
  const timerAnchorRef = useRef<number>(0);
  const requestSeqRef = useRef(0);
  const isBusyRef = useRef(false);
  const retryItemRef = useRef<RetryQueueItem | null>(retryItem);

  const buildPortalHeaders = useCallback(async (extra?: Record<string, string>) => {
    const headers = await getVerifiedAuthHeaders(extra);
    if (sessionTokenRef.current) {
      headers.set('X-Session-Token', sessionTokenRef.current);
    }
    return headers;
  }, []);

  const resetLocalPortalSession = useCallback(() => {
    requestSeqRef.current += 1;
    sessionTokenRef.current = null;
    setSessionStatus('uninitialized');
    setLastLiveSuccessAtMillis(null);
    setLookupPage(null);
    setLookupResilience(null);
    setLookupError(null);
    setLookupErrorCode(null);
    setLookupErrorStage(null);
    setDiagnosticsReport(null);
    setSelectValues({});
    setRadioValues({});
    setTextValues({});
    setTokenState({
      captchaState: 'not_requested',
      challengePresent: false,
      refreshCount: 0,
      lastRefreshedAtMillis: 0,
      hasActiveSessionCookie: false,
    });
    setSessionId(rotateSessionId());
  }, []);

  const [syncTokenRemainingSeconds, setSyncTokenRemainingSeconds] = useState<number | null>(
    prefs.syncTokenTimerSeconds > 0 ? prefs.syncTokenTimerSeconds : null,
  );
  const [showTokenRefreshPopup, setShowTokenRefreshPopup] = useState(false);

  const strings = useMemo(() => stringsFor(prefs.language), [prefs.language]);

  useEffect(() => {
    isBusyRef.current = isLookupLoading || isPostingBack || isRefreshingToken;
  }, [isLookupLoading, isPostingBack, isRefreshingToken]);

  useEffect(() => {
    retryItemRef.current = retryItem;
    saveRetryQueueItem(retryItem);
  }, [retryItem]);

  const showToast = useCallback((text: string) => {
    setToast({ id: Date.now(), text });
    const nowLabel = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    setNotifications((prev) =>
      [
        {
          id: `${Date.now()}-${prev.length}`,
          title: 'Jamabandi',
          message: text,
          timeLabel: nowLabel,
          isRead: false,
        },
        ...prev,
      ].slice(0, 20),
    );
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

  const resetTimerCountdown = useCallback((seconds: number) => {
    timerAnchorRef.current = Date.now();
    setShowTokenRefreshPopup(false);
    setSyncTokenRemainingSeconds(seconds > 0 ? seconds : null);
  }, []);

  // Initialize backend portal session and resilient menu discovery on mount
  useEffect(() => {
    let cancelled = false;

    fetch('/api/portal/health')
      .then((res) => {
        if (!cancelled) setBackendReachable(res.ok);
      })
      .catch(() => {
        if (!cancelled) setBackendReachable(false);
      });

    void (async () => {
      try {
        const headers = await buildPortalHeaders();
        if (cancelled) return;
        const res = await fetch(`/api/portal/session?sessionId=${encodeURIComponent(sessionId)}`, {
          headers,
        });
        if (res.status === 403) {
          sessionTokenRef.current = null;
          return;
        }
        if (!res.ok) return;
        const data = (await res.json()) as {
          sessionId: string;
          sessionToken?: string;
          sessionStatus?: SessionStatus;
          lastLiveSuccessAtMillis?: number | null;
          tokenState: CaptchaTokenState;
        };
        if (cancelled) return;
        if (data.sessionToken) sessionTokenRef.current = data.sessionToken;
        if (data.sessionStatus) setSessionStatus(data.sessionStatus);
        if (data.lastLiveSuccessAtMillis) {
          setLastLiveSuccessAtMillis(data.lastLiveSuccessAtMillis);
        }
        if (data.tokenState) {
          setTokenState(data.tokenState);
        }
      } catch {
        // Keep placeholder until first user-triggered portal action
      }
    })();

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
  }, [buildPortalHeaders, prefs.autoFallbackSnapshot, sessionId]);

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

      setRadioValues((prev) => {
        const nextRadios: Record<string, string> = {};
        for (const g of page.radioGroups) {
          const prevVal = prev[g.name] || '';
          const hasExplicitChecked = g.options.some((o) => o.checked);
          if (hasExplicitChecked && g.selectedValue) {
            nextRadios[g.name] = g.selectedValue;
          } else if (
            options?.preserveExistingText &&
            prevVal &&
            g.options.some((o) => o.value === prevVal)
          ) {
            nextRadios[g.name] = prevVal;
          } else {
            nextRadios[g.name] = g.selectedValue;
          }
        }
        return nextRadios;
      });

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
        resetTimerCountdown(prefs.syncTokenTimerSeconds);
      }
    },
    [prefs.syncTokenTimerSeconds, resetTimerCountdown],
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
    async (sectionId: PortalSectionId, explicitUrl?: string, forceFresh = false): Promise<boolean> => {
      const seq = ++requestSeqRef.current;
      const canonicalUrl = resolvePortalUrl(sectionId, discoveredMenu);
      const targetUrl =
        explicitUrl && !isErrorPageUrl(explicitUrl) ? explicitUrl : canonicalUrl;
      setLookupSection(sectionId);
      setIsLookupLoading(true);
      setLookupError(null);
      setLookupErrorCode(null);
      setLookupErrorStage(null);
      try {
        const res = await fetch('/api/portal/page', {
          method: 'POST',
          headers: await buildPortalHeaders({ 'Content-Type': 'application/json' }),
          body: JSON.stringify({
            url: targetUrl,
            moduleId: sectionId,
            sessionId,
            forceFresh,
            allowStaleCache: prefs.autoFallbackSnapshot,
          }),
        });
        setBackendReachable(true);
        const data = (await res.json()) as PortalPageResponse & { error?: string };
        if (seq !== requestSeqRef.current) return false;
        if (res.status === 403) {
          sessionTokenRef.current = null;
        }
        if (data.sessionToken) {
          sessionTokenRef.current = data.sessionToken;
        }
        if (data.sessionStatus) {
          setSessionStatus(data.sessionStatus);
        }
        if (data.lastLiveSuccessAtMillis) {
          setLastLiveSuccessAtMillis(data.lastLiveSuccessAtMillis);
        }
        if (data.tokenState) {
          setTokenState(data.tokenState);
        }
        if (res.ok && data.reachable && data.page) {
          setLookupResilience(data.resilience ?? { source: 'live', attempts: 1, circuitState: 'closed' });
          setLookupErrorCode(null);
          setLookupErrorStage(null);
          setLastLiveSuccessAtMillis(data.lastLiveSuccessAtMillis ?? Date.now());
          setRetryItem(null);
          setRetryCountdownSeconds(null);
          saveBrowserPageSnapshot(sectionId, targetUrl, data.page);
          applyServerPage(data.page, data.tokenState, { resetTimer: true });
          return true;
        }
        // Server returned a stale cached snapshot preview while portal is busy/down
        if (data.page && prefs.autoFallbackSnapshot) {
          setLookupErrorCode(data.errorCode ?? null);
          setLookupErrorStage(data.errorStage ?? null);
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
          return false;
        }
        // Client-side offline browser snapshot fallback
        if (prefs.autoFallbackSnapshot) {
          const browserSnap = loadBrowserPageSnapshot(sectionId);
          if (browserSnap) {
            setLookupErrorCode(data.errorCode ?? null);
            setLookupErrorStage(data.errorStage ?? null);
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
            return false;
          }
        }
        setLookupPage(null);
        setLookupResilience(data.resilience ?? null);
        setLookupErrorCode(data.errorCode ?? null);
        setLookupErrorStage(data.errorStage ?? null);
        setSelectValues({});
        setRadioValues({});
        setTextValues({});
        setLookupError(data.errorMessage || data.error || strings.lookupErrorTitle);
        if (prefs.autoQueueOnTraffic && !forceFresh && res.status !== 403) {
          queueAutoRetryFor(sectionId, targetUrl, false);
        }
        return false;
      } catch (err) {
        if (seq !== requestSeqRef.current) return false;
        setBackendReachable(false);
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
            return false;
          }
        }
        setLookupPage(null);
        setLookupErrorCode('TCP_CONNECTION_FAILED');
        setLookupErrorStage('https');
        setLookupError(errMsg);
        if (prefs.autoQueueOnTraffic && !forceFresh) {
          queueAutoRetryFor(sectionId, targetUrl, false);
        }
        return false;
      } finally {
        if (seq === requestSeqRef.current) {
          setIsLookupLoading(false);
        }
      }
    },
    [
      applyServerPage,
      buildPortalHeaders,
      discoveredMenu,
      prefs.autoFallbackSnapshot,
      prefs.autoQueueOnTraffic,
      queueAutoRetryFor,
      sessionId,
      strings.lookupErrorTitle,
      tokenState,
    ],
  );

  const handleResyncApi = useCallback(async (): Promise<boolean> => {
    const seq = ++requestSeqRef.current;
    const targetUrl = resolvePortalUrl(lookupSection, discoveredMenu);
    setIsLookupLoading(true);
    setIsPostingBack(false);
    setLookupError(null);
    try {
      const res = await fetch('/api/portal/resync', {
        method: 'POST',
        headers: await buildPortalHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ url: targetUrl, moduleId: lookupSection, sessionId }),
      });
      setBackendReachable(true);
      const data = (await res.json()) as PortalPageResponse & { error?: string };
      if (seq !== requestSeqRef.current) return false;
      if (res.status === 403) sessionTokenRef.current = null;
      if (data.sessionToken) sessionTokenRef.current = data.sessionToken;
      if (data.sessionStatus) setSessionStatus(data.sessionStatus);
      if (data.lastLiveSuccessAtMillis) setLastLiveSuccessAtMillis(data.lastLiveSuccessAtMillis);
      if (data.tokenState) {
        setTokenState(data.tokenState);
      }
      resetTimerCountdown(prefs.syncTokenTimerSeconds);
      if (!res.ok || !data.reachable || !data.page) {
        setLookupResilience(data.resilience ?? null);
        setLookupErrorCode(data.errorCode ?? null);
        setLookupErrorStage(data.errorStage ?? null);
        if (!prefs.autoFallbackSnapshot) {
          setLookupPage(null);
          setSelectValues({});
          setRadioValues({});
          setTextValues({});
        }
        setLookupError(data.errorMessage || data.error || strings.lookupErrorTitle);
        return false;
      }
      setLookupResilience(data.resilience ?? { source: 'live', attempts: 1, circuitState: 'closed' });
      setLookupErrorCode(null);
      setLookupErrorStage(null);
      setRetryItem(null);
      setRetryCountdownSeconds(null);
      saveBrowserPageSnapshot(lookupSection, targetUrl, data.page);
      applyServerPage(data.page, data.tokenState, { resetTimer: true });
      showToast(strings.resyncApiSuccessToast);
      return true;
    } catch (err) {
      if (seq !== requestSeqRef.current) return false;
      setBackendReachable(false);
      setLookupError(err instanceof Error ? err.message : strings.lookupErrorTitle);
      return false;
    } finally {
      if (seq === requestSeqRef.current) {
        setIsLookupLoading(false);
      }
    }
  }, [
    applyServerPage,
    buildPortalHeaders,
    discoveredMenu,
    lookupSection,
    prefs.autoFallbackSnapshot,
    prefs.syncTokenTimerSeconds,
    resetTimerCountdown,
    sessionId,
    showToast,
    strings.lookupErrorTitle,
    strings.resyncApiSuccessToast,
  ]);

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
          headers: await buildPortalHeaders({ 'Content-Type': 'application/json' }),
          body: JSON.stringify({
            url: item.url,
            moduleId: item.sectionId,
            sessionId,
            forceFresh: true,
            allowStaleCache: false,
          }),
        });
        const data = (await res.json()) as PortalPageResponse & { error?: string };
        if (data.sessionToken) sessionTokenRef.current = data.sessionToken;
        if (data.sessionStatus) setSessionStatus(data.sessionStatus);
        if (data.lastLiveSuccessAtMillis) setLastLiveSuccessAtMillis(data.lastLiveSuccessAtMillis);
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
      buildPortalHeaders,
      sessionId,
      showToast,
      strings.lookupErrorTitle,
      strings.resilienceQueueRecoveredToast,
    ],
  );

  // Background ticker for active auto-retry queue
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

  // Sync token refresh timer ticker while viewing Web Portal or Smart Fetch
  const isFetcherActive = activeTab === 'portal' || activeTab === 'lookup';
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

  const handleSelectTab = useCallback(
    (tab: WebTab) => {
      setActiveTab(tab);
      if (tab === 'portal' || tab === 'lookup') {
        resetTimerCountdown(prefs.syncTokenTimerSeconds);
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
    [
      isLookupLoading,
      loadLookupModule,
      lookupPage,
      lookupSection,
      prefs.syncTokenTimerSeconds,
      resetTimerCountdown,
      retryItem,
    ],
  );

  const handleSelectSection = useCallback(
    (section: PortalSectionId) => {
      setPortalSection(section);
      setPortalUrl(resolvePortalUrl(section, discoveredMenu));
    },
    [discoveredMenu],
  );

  const handleSelectDropdownChange = async (field: FormSelectField, newValue: string) => {
    if (!lookupPage) return;
    const { updatedSelects, updatedPage } = resetDependentSelectState(
      lookupPage,
      selectValues,
      field.name,
      newValue,
    );
    setSelectValues(updatedSelects);
    setLookupPage(updatedPage);
    if (!field.triggersPostBack) return;

    const seq = ++requestSeqRef.current;
    setIsPostingBack(true);
    setLookupError(null);
    try {
      const { eventTarget, eventArgument } = resolveSelectPostBackEvent(field);
      const res = await fetch('/api/portal/postback', {
        method: 'POST',
        headers: await buildPortalHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
          sessionId,
          // Send updatedPage so cleared dependent selects never post stale old Khasra/Year values
          page: updatedPage,
          eventTarget,
          eventArgument,
          selectValues: updatedSelects,
          radioValues,
          textValues,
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
    const mergedSelects: Record<string, string> = {};
    for (const sf of lookupPage.selectFields) {
      if (sf.selectedValue) mergedSelects[sf.name] = sf.selectedValue;
    }
    Object.assign(mergedSelects, selectValues);
    try {
      const res = await fetch('/api/portal/postback', {
        method: 'POST',
        headers: await buildPortalHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
          sessionId,
          page: lookupPage,
          eventTarget: opt.postBackTarget || group.name,
          eventArgument: opt.postBackArgument || '',
          selectValues: mergedSelects,
          radioValues: updatedRadios,
          textValues,
          fetchCaptchaImage: true,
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

  const handleRefreshCaptchaToken = useCallback(async () => {
    setIsRefreshingToken(true);
    try {
      const res = await fetch('/api/portal/captcha', {
        method: 'POST',
        headers: await buildPortalHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
          sessionId,
          imageUrl: activeTab === 'lookup' ? lookupPage?.captchaImageUrl : undefined,
          refererUrl: activeTab === 'lookup' && lookupPage ? lookupPage.currentUrl : portalUrl,
          page: activeTab === 'lookup' ? lookupPage ?? undefined : undefined,
          selectValues: activeTab === 'lookup' ? selectValues : undefined,
          radioValues: activeTab === 'lookup' ? radioValues : undefined,
          textValues: activeTab === 'lookup' ? textValues : undefined,
        }),
      });
      const data = (await res.json()) as PortalCaptchaResponse & {
        page?: NativePortalPage;
        error?: string;
      };
      if (!res.ok) throw new Error(data.error || `HTTP ${res.status}`);
      if (data.tokenState) {
        setTokenState(data.tokenState);
      }
      if (activeTab === 'lookup' && data.page) {
        applyServerPage(data.page, data.tokenState, {
          resetTimer: true,
          preserveExistingText: true,
          clearCaptcha: true,
        });
        showToast(strings.captchaTokenRefreshedToast);
        return;
      }
      if (activeTab === 'lookup' && lookupPage) {
        setLookupPage((prev) =>
          prev
            ? {
                ...prev,
                captchaImageDataUrl: data.captchaImageDataUrl,
                captchaState: data.captchaState ?? data.tokenState?.captchaState ?? 'unknown',
                captchaChallengeRevision: (prev.captchaChallengeRevision ?? 0) + 1,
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
      }
      if (data.tokenState) {
        showToast(strings.captchaTokenRefreshedToast);
      }
      resetTimerCountdown(prefs.syncTokenTimerSeconds);
    } catch {
      showToast(strings.lookupCaptchaUnavailable);
    } finally {
      setIsRefreshingToken(false);
    }
  }, [
    activeTab,
    applyServerPage,
    buildPortalHeaders,
    lookupPage,
    portalUrl,
    prefs.syncTokenTimerSeconds,
    radioValues,
    resetTimerCountdown,
    selectValues,
    sessionId,
    showToast,
    strings.captchaTokenRefreshedToast,
    strings.lookupCaptchaUnavailable,
    textValues,
  ]);

  const handleResetSessionToken = useCallback(async () => {
    setIsRefreshingToken(true);
    try {
      const res = await fetch('/api/portal/reset-session', {
        method: 'POST',
        headers: await buildPortalHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ sessionId }),
      });
      if (res.status === 403) {
        sessionTokenRef.current = null;
        setSessionStatus('reset');
        setLookupPage(null);
        showToast(strings.sessionTokenResetToast);
        return;
      }
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = (await res.json()) as {
        sessionToken?: string;
        sessionStatus?: SessionStatus;
        tokenState: CaptchaTokenState;
      };
      if (data.sessionToken) sessionTokenRef.current = data.sessionToken;
      setSessionStatus(data.sessionStatus || 'reset');
      setLookupErrorCode(null);
      setLookupErrorStage(null);
      if (data.tokenState) {
        setTokenState(data.tokenState);
        showToast(strings.sessionTokenResetToast);
      }
      resetTimerCountdown(prefs.syncTokenTimerSeconds);
      if (activeTab === 'lookup' && fetchMode === 'backend_integration') {
        await loadLookupModule(lookupSection, undefined, true);
      }
    } catch {
      showToast(strings.saveErrorToast);
    } finally {
      setIsRefreshingToken(false);
    }
  }, [
    activeTab,
    buildPortalHeaders,
    fetchMode,
    loadLookupModule,
    lookupSection,
    prefs.syncTokenTimerSeconds,
    resetTimerCountdown,
    sessionId,
    showToast,
    strings.saveErrorToast,
    strings.sessionTokenResetToast,
  ]);

  const handleSubmitLookupForm = async (button: FormSubmitButton) => {
    if (!lookupPage) return;
    const seq = ++requestSeqRef.current;
    setIsPostingBack(true);
    setLookupError(null);
    try {
      const res = await fetch('/api/portal/postback', {
        method: 'POST',
        headers: await buildPortalHeaders({ 'Content-Type': 'application/json' }),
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
      if (data.sessionToken) sessionTokenRef.current = data.sessionToken;
      if (data.sessionStatus) setSessionStatus(data.sessionStatus);
      if (data.lastLiveSuccessAtMillis) setLastLiveSuccessAtMillis(data.lastLiveSuccessAtMillis);
      if (data.tokenState) setTokenState(data.tokenState);
      if (!res.ok || !data.reachable || !data.page) {
        setLookupErrorCode(data.errorCode ?? null);
        setLookupErrorStage(data.errorStage ?? null);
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

  const handleRunDiagnostics = useCallback(async (moduleId?: PortalSectionId): Promise<boolean> => {
    const activeModule = moduleId ?? lookupSection;
    const targetUrl = resolvePortalUrl(activeModule, discoveredMenu);
    setIsRunningDiagnostics(true);
    try {
      const healthRes = await fetch('/api/portal/health').catch(() => null);
      setBackendReachable(Boolean(healthRes && healthRes.ok));

      const res = await fetch('/api/portal/diagnostics', {
        method: 'POST',
        headers: await buildPortalHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ url: targetUrl, moduleId: activeModule }),
      });
      if (!res.ok) {
        const errBody = (await res.json().catch(() => ({}))) as { error?: string };
        throw new Error(errBody.error || `Diagnostics HTTP ${res.status}`);
      }
      const report = (await res.json()) as PortalDiagnosticsReport;
      setDiagnosticsReport(report);
      if (report.primaryErrorCode) {
        setLookupErrorCode(report.primaryErrorCode);
        setLookupErrorStage(report.failingStage);
      } else {
        setLookupErrorCode(null);
        setLookupErrorStage(null);
      }
      return true;
    } catch (err) {
      setLookupError(err instanceof Error ? err.message : strings.lookupErrorTitle);
      return false;
    } finally {
      setIsRunningDiagnostics(false);
    }
  }, [buildPortalHeaders, discoveredMenu, lookupSection, strings.lookupErrorTitle]);

  const handleImportDocumentFile = useCallback(async (file: File) => {
    setImportError(null);
    try {
      const content = await file.text();
      const parsed = parseImportedOfficialDocument({
        fileName: file.name,
        content,
        sizeBytes: file.size,
      });
      setImportedDoc(parsed);
      setFetchMode('browser_assisted');
      showToast(`${strings.modeBImportedLabel}: ${parsed.fileName}`);
    } catch (err) {
      setImportedDoc(null);
      setImportError(err instanceof Error ? err.message : 'Unable to parse selected file.');
    }
  }, [showToast, strings.modeBImportedLabel]);

  const handleExportImportedPdf = useCallback(() => {
    if (!importedDoc || importedDoc.tables.length === 0) return;
    const { dataUrl, hasDevanagariWarning } = generatePdfDataUrlFromTables({
      title: importedDoc.title,
      sourceUrl: PORTAL_HOME_URL,
      tables: importedDoc.tables,
      serverNotice: `Imported locally from ${importedDoc.fileName}`,
      metadataLine: `Source: Local Import (${importedDoc.fileName})  |  Imported: ${new Date(importedDoc.importedAtMillis).toLocaleString('en-IN')}`,
    });
    const ok = downloadDataUrlAsPdf(dataUrl, importedDoc.title);
    if (!ok) {
      showToast('Unable to trigger PDF download in this browser.');
      return;
    }
    showToast(
      hasDevanagariWarning
        ? `${strings.downloadPdfAction} (Note: use Print-to-PDF for full Hindi script)`
        : strings.downloadPdfAction,
    );
  }, [importedDoc, showToast, strings.downloadPdfAction]);

  const handleExportLookupPdf = () => {
    if (!lookupPage || lookupPage.tables.length === 0) return;
    const title = lookupPage.pageTitle || `Jamabandi ${lookupSection}`;
    const selectedSummary = lookupPage.selectFields
      .map((f) => {
        const val = selectValues[f.name] ?? f.selectedValue;
        const opt = f.options.find((o) => o.value === val);
        return opt && val && val !== '-1' && val !== '0' ? `${f.label}: ${opt.label}` : null;
      })
      .filter((x): x is string => Boolean(x))
      .join('  |  ');
    const sourceLabel = lookupPage.currentUrl || PORTAL_HOME_URL;
    const { dataUrl, hasDevanagariWarning } = generatePdfDataUrlFromTables({
      title,
      sourceUrl: sourceLabel,
      tables: lookupPage.tables,
      serverNotice: lookupPage.serverNotice,
      metadataLine: selectedSummary
        ? `${selectedSummary}  |  Source: ${sourceLabel}`
        : undefined,
    });
    const ok = downloadDataUrlAsPdf(dataUrl, title);
    if (!ok) {
      showToast('Unable to trigger PDF download in this browser.');
      return;
    }
    showToast(
      hasDevanagariWarning
        ? `${strings.downloadPdfAction} (Note: use Print-to-PDF for full Hindi script)`
        : strings.downloadPdfAction,
    );
  };

  const buildLookupExportPayload = () => {
    if (!lookupPage || lookupPage.tables.length === 0) return null;
    const title = lookupPage.pageTitle || `Jamabandi ${lookupSection}`;
    const selectedSummary = lookupPage.selectFields
      .map((f) => {
        const val = selectValues[f.name] ?? f.selectedValue;
        const opt = f.options.find((o) => o.value === val);
        return opt && val && val !== '-1' && val !== '0' ? `${f.label}: ${opt.label}` : null;
      })
      .filter((x): x is string => Boolean(x))
      .join('  |  ');
    const sourceLabel = lookupPage.currentUrl || PORTAL_HOME_URL;
    return {
      title,
      sourceUrl: sourceLabel,
      tables: lookupPage.tables,
      serverNotice: lookupPage.serverNotice,
      metadataLine: selectedSummary
        ? `${selectedSummary}  |  Source: ${sourceLabel}`
        : undefined,
    };
  };

  const handleExportLookupDocx = () => {
    const payload = buildLookupExportPayload();
    if (!payload) return;
    const bytes = generateDocxBytes(payload);
    const filename = sanitizeExportFileName(payload.title, 'docx');
    const ok = downloadBytesAsFile(bytes, filename, DOCX_MIME);
    showToast(ok ? `Downloaded ${filename}` : 'Unable to trigger DOCX download in this browser.');
  };

  const handleExportLookupXlsx = () => {
    const payload = buildLookupExportPayload();
    if (!payload) return;
    const bytes = generateXlsxBytes(payload);
    const filename = sanitizeExportFileName(payload.title, 'xlsx');
    const ok = downloadBytesAsFile(bytes, filename, XLSX_MIME);
    showToast(ok ? `Downloaded ${filename}` : 'Unable to trigger Excel download in this browser.');
  };

  const handleShareLookupRecord = (format: 'pdf' | 'docx' | 'xlsx') => {
    const payload = buildLookupExportPayload();
    if (!payload) return;
    void (async () => {
      let bytes: Uint8Array | null;
      let mime = 'application/pdf';
      if (format === 'docx') {
        bytes = generateDocxBytes(payload);
        mime = DOCX_MIME;
      } else if (format === 'xlsx') {
        bytes = generateXlsxBytes(payload);
        mime = XLSX_MIME;
      } else {
        const { dataUrl } = generatePdfDataUrlFromTables(payload);
        bytes = dataUrlToBytes(dataUrl);
      }
      if (!bytes) {
        showToast('Unable to prepare file for sharing.');
        return;
      }
      const filename = sanitizeExportFileName(payload.title, format);
      const status = await shareFileDirectly({
        bytes,
        filename,
        mimeType: mime,
        title: payload.title,
      });
      if (status === 'shared') {
        showToast(`Shared ${filename}`);
      } else if (status === 'downloaded') {
        showToast(`Direct share unavailable here — downloaded ${filename}`);
      } else if (status === 'failed') {
        showToast('Unable to share file on this device.');
      }
    })();
  };

  const handleExportImportedDocx = useCallback(() => {
    if (!importedDoc || importedDoc.tables.length === 0) return;
    const bytes = generateDocxBytes({
      title: importedDoc.title,
      sourceUrl: PORTAL_HOME_URL,
      tables: importedDoc.tables,
      serverNotice: `Imported locally from ${importedDoc.fileName}`,
      metadataLine: `Source: Local Import (${importedDoc.fileName})  |  Imported: ${new Date(importedDoc.importedAtMillis).toLocaleString('en-IN')}`,
    });
    const filename = sanitizeExportFileName(importedDoc.title, 'docx');
    const ok = downloadBytesAsFile(bytes, filename, DOCX_MIME);
    showToast(ok ? `Downloaded ${filename}` : 'Unable to trigger DOCX download in this browser.');
  }, [importedDoc, showToast]);

  const handleExportImportedXlsx = useCallback(() => {
    if (!importedDoc || importedDoc.tables.length === 0) return;
    const bytes = generateXlsxBytes({
      title: importedDoc.title,
      sourceUrl: PORTAL_HOME_URL,
      tables: importedDoc.tables,
      serverNotice: `Imported locally from ${importedDoc.fileName}`,
      metadataLine: `Source: Local Import (${importedDoc.fileName})  |  Imported: ${new Date(importedDoc.importedAtMillis).toLocaleString('en-IN')}`,
    });
    const filename = sanitizeExportFileName(importedDoc.title, 'xlsx');
    const ok = downloadBytesAsFile(bytes, filename, XLSX_MIME);
    showToast(ok ? `Downloaded ${filename}` : 'Unable to trigger Excel download in this browser.');
  }, [importedDoc, showToast]);

  const handleShareImportedDoc = useCallback((format: 'pdf' | 'docx' | 'xlsx') => {
    if (!importedDoc || importedDoc.tables.length === 0) return;
    const payload = {
      title: importedDoc.title,
      sourceUrl: PORTAL_HOME_URL,
      tables: importedDoc.tables,
      serverNotice: `Imported locally from ${importedDoc.fileName}`,
      metadataLine: `Source: Local Import (${importedDoc.fileName})  |  Imported: ${new Date(importedDoc.importedAtMillis).toLocaleString('en-IN')}`,
    };
    void (async () => {
      let bytes: Uint8Array | null;
      let mime = 'application/pdf';
      if (format === 'docx') {
        bytes = generateDocxBytes(payload);
        mime = DOCX_MIME;
      } else if (format === 'xlsx') {
        bytes = generateXlsxBytes(payload);
        mime = XLSX_MIME;
      } else {
        const { dataUrl } = generatePdfDataUrlFromTables(payload);
        bytes = dataUrlToBytes(dataUrl);
      }
      if (!bytes) {
        showToast('Unable to prepare file for sharing.');
        return;
      }
      const filename = sanitizeExportFileName(importedDoc.title, format);
      const status = await shareFileDirectly({
        bytes,
        filename,
        mimeType: mime,
        title: importedDoc.title,
      });
      if (status === 'shared') showToast(`Shared ${filename}`);
      else if (status === 'downloaded') showToast(`Direct share unavailable here — downloaded ${filename}`);
      else if (status === 'failed') showToast('Unable to share file on this device.');
    })();
  }, [importedDoc, showToast]);

  const handleApplyPreset = (preset: (typeof presets)[number]) => {
    const token = preset.khasraNumber || preset.khewatNumber || preset.ownerName || preset.village;
    if (token) {
      void navigator.clipboard?.writeText(token).catch(() => {});
      showToast(`${strings.copiedToastPrefix} ${token}`);
      if (lookupPage) {
        const nonCaptcha = lookupPage.textFields.find((f) => !f.isCaptchaField);
        if (nonCaptcha) {
          setTextValues((prev) => ({ ...prev, [nonCaptcha.name]: token }));
        }
      }
    }
  };

  const handleOpenInWebPortal = useCallback(
    (url: string, section: PortalSectionId) => {
      setPortalSection(section);
      setPortalUrl(url);
      setActiveTab('portal');
      resetTimerCountdown(prefs.syncTokenTimerSeconds);
    },
    [prefs.syncTokenTimerSeconds, resetTimerCountdown],
  );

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

  const handleUpdateVaultRecords = useCallback((next: SavedRecord[]) => {
    setVaultRecords(next);
    saveVaultRecords(next);
  }, []);

  const handleSaveExtractedRecord = useCallback((rec: SavedRecord) => {
    setVaultRecords((prev) => {
      const next = [rec, ...prev];
      saveVaultRecords(next);
      return next;
    });
    setSelectedVaultRecordId(rec.id);
  }, []);

  const aiAppContext = useMemo<AiAppContextSnapshot>(() => {
    const selected = vaultRecords.find((r) => r.id === selectedVaultRecordId) ?? null;
    return {
      currentScreen: activeTab,
      language: prefs.language,
      theme: prefs.theme,
      activeModuleId: activeTab === 'portal' ? portalSection : lookupSection,
      fetchMode,
      sessionStatus,
      captchaState: tokenState.captchaState,
      captchaChallengePresent: Boolean(lookupPage?.captchaImageDataUrl || tokenState.challengePresent),
      pageRevision: lastLiveSuccessAtMillis ?? 0,
      formFields: (lookupPage?.selectFields ?? []).slice(0, 20).map((f) => ({
        name: f.name,
        label: f.label || f.name,
        selectedValue: selectValues[f.name] ?? f.selectedValue ?? '',
        optionCount: f.options.length,
        sampleOptions: f.options.slice(0, 25).map((o) => ({ value: o.value, label: o.label })),
        triggersPostBack: f.triggersPostBack,
      })),
      hasResultTables: Boolean(lookupPage?.tables && lookupPage.tables.length > 0),
      resultTableTitles: (lookupPage?.tables ?? []).map((t) => t.title || 'Results'),
      vaultCount: vaultRecords.filter((r) => r.trashedAtMillis == null).length,
      vaultSummary: vaultRecords.slice(0, 20).map((r) => ({
        id: r.id,
        title: r.title,
        recordType: r.recordType,
        village: r.village,
        khewatNumber: r.khewatNumber,
        khasraNumber: r.khasraNumber,
        savedAtMillis: r.savedAtMillis,
        trashed: r.trashedAtMillis != null,
      })),
      selectedRecord: selected
        ? {
            id: selected.id,
            title: selected.title,
            district: selected.district,
            tehsil: selected.tehsil,
            village: selected.village,
            khewatNumber: selected.khewatNumber,
            khasraNumber: selected.khasraNumber,
            tables: selected.tables,
          }
        : null,
    };
  }, [
    activeTab,
    fetchMode,
    lastLiveSuccessAtMillis,
    lookupPage,
    lookupSection,
    portalSection,
    prefs.language,
    prefs.theme,
    selectValues,
    selectedVaultRecordId,
    sessionStatus,
    tokenState.captchaState,
    tokenState.challengePresent,
    vaultRecords,
  ]);

  const handleResetDefaults = useCallback(() => {
    setPrefs(DEFAULT_PREFERENCES);
    resetTimerCountdown(DEFAULT_PREFERENCES.syncTokenTimerSeconds);
    showToast(stringsFor(DEFAULT_PREFERENCES.language).settingsResetDefaultsToast);
  }, [resetTimerCountdown, showToast]);

  const refreshDriveFiles = useCallback(async (tokenOverride?: string) => {
    const token = tokenOverride ?? getInMemoryDriveToken();
    if (!token) {
      setDriveFiles([]);
      setDriveError('Please sign in with Google to access your Drive backup folder.');
      return;
    }
    setIsLoadingDriveFiles(true);
    setDriveError(null);
    try {
      const { files } = await listJamabandiDriveFiles(token);
      setDriveFiles(files);
    } catch (err) {
      if (err instanceof DriveAuthExpiredError) {
        setAuthUser(null);
        setDriveFiles([]);
        setAuthNotice(err.message);
      } else {
        setDriveError(err instanceof Error ? err.message : 'Unable to load Google Drive files.');
      }
    } finally {
      setIsLoadingDriveFiles(false);
    }
  }, []);

  const prefsRef = useRef(prefs);
  const vaultRecordsRef = useRef(vaultRecords);
  useEffect(() => {
    prefsRef.current = prefs;
  }, [prefs]);
  useEffect(() => {
    vaultRecordsRef.current = vaultRecords;
  }, [vaultRecords]);

  const syncWithCloud = useCallback(
    async (userId: string, pushLocal = true): Promise<boolean> => {
      setIsSyncingCloud(true);
      setCloudSyncError(null);
      try {
        const currentPrefs = prefsRef.current;
        const currentRecords = vaultRecordsRef.current;
        const [cloudPrefs, cloudRecords, cloudPicked] = await Promise.all([
          loadCloudPreferences(userId),
          listCloudRecords(userId),
          listCloudPickedDriveFiles(userId),
        ]);

        if (cloudPrefs) {
          setPrefs((prev) => {
            const next = { ...prev, ...cloudPrefs };
            savePreferences(next);
            return next;
          });
        } else if (pushLocal) {
          await saveCloudPreferences(userId, currentPrefs);
        }

        const mergedRecords = mergeCloudAndLocalRecords(currentRecords, cloudRecords);
        setVaultRecords(mergedRecords);
        saveVaultRecords(mergedRecords);
        setPickedDriveFiles(cloudPicked);

        if (pushLocal) {
          const cloudIds = new Set(cloudRecords.map((r) => r.id));
          const toPush = currentRecords.filter((r) => !cloudIds.has(r.id)).slice(0, 20);
          for (const rec of toPush) {
            await saveCloudRecordMeta(userId, rec);
          }
        }

        const timeLabel = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
        setCloudSyncStatus(
          `Synced ${mergedRecords.length} record(s) and ${cloudPicked.length} Picker link(s) at ${timeLabel}.`,
        );
        return true;
      } catch (err) {
        if (isQuotaExceededError(err)) {
          setCloudSyncError(
            'Firestore daily quota exceeded. Quota resets at midnight Pacific time; offline Vault remains available.',
          );
        } else {
          setCloudSyncError(
            err instanceof Error ? 'Cloud sync could not complete right now. Please try again.' : 'Cloud sync error.',
          );
        }
        return false;
      } finally {
        setIsSyncingCloud(false);
      }
    },
    [],
  );

  useEffect(() => {
    const unsubscribe = initGoogleAuth(
      (user, accessToken) => {
        if (lastAuthUidRef.current && lastAuthUidRef.current !== user.uid) {
          resetLocalPortalSession();
        }
        lastAuthUidRef.current = user.uid;
        setAuthUser(user);
        setIsCheckingAuth(false);
        setAuthNotice(null);
        void refreshDriveFiles(accessToken);
        void syncWithCloud(user.uid, false);
      },
      () => {
        if (lastAuthUidRef.current !== null) {
          resetLocalPortalSession();
          lastAuthUidRef.current = null;
        }
        setAuthUser(null);
        setDriveFiles([]);
        setPickedDriveFiles([]);
        setDriveError(null);
        setCloudSyncStatus(null);
        setCloudSyncError(null);
        setIsCheckingAuth(false);
      },
    );
    return unsubscribe;
  }, [refreshDriveFiles, resetLocalPortalSession, syncWithCloud]);

  const handleGoogleSignIn = useCallback(async () => {
    setIsSigningIn(true);
    setAuthNotice(null);
    setDriveError(null);
    setCloudSyncError(null);
    try {
      const { user, accessToken } = await signInWithGoogleForDrive();
      if (lastAuthUidRef.current && lastAuthUidRef.current !== user.uid) {
        resetLocalPortalSession();
      }
      lastAuthUidRef.current = user.uid;
      setAuthUser(user);
      showToast(`Signed in as ${user.email ?? 'Google account'}`);
      await Promise.all([refreshDriveFiles(accessToken), syncWithCloud(user.uid, true)]);
    } catch (err) {
      const code = (err as { code?: string })?.code;
      if (code === 'auth/popup-closed-by-user') {
        setAuthNotice('Sign-in was cancelled before finishing.');
      } else if (code === 'auth/popup-blocked') {
        setAuthNotice('Popup was blocked by the browser. Please allow popups and try again.');
      } else {
        setAuthNotice(err instanceof Error ? err.message : 'Google sign-in failed. Please try again.');
      }
    } finally {
      setIsSigningIn(false);
    }
  }, [refreshDriveFiles, resetLocalPortalSession, showToast, syncWithCloud]);

  const handleGoogleSignOut = useCallback(async () => {
    try {
      await signOutGoogleAccount();
      lastAuthUidRef.current = null;
      resetLocalPortalSession();
      setAuthUser(null);
      setDriveFiles([]);
      setPickedDriveFiles([]);
      setDriveError(null);
      setCloudSyncStatus(null);
      setCloudSyncError(null);
      setAuthNotice(null);
      showToast('Signed out of Google account');
    } catch (err) {
      setAuthNotice(err instanceof Error ? err.message : 'Unable to sign out right now.');
    }
  }, [resetLocalPortalSession, showToast]);

  const handleRefreshDriveFiles = useCallback(async () => {
    await refreshDriveFiles();
  }, [refreshDriveFiles]);

  const handleUploadFileToDrive = useCallback(
    async (file: File) => {
      const token = getInMemoryDriveToken();
      if (!token) {
        setAuthNotice('Please sign in with Google to upload files to Drive.');
        return;
      }
      setIsUploadingToDrive(true);
      setDriveError(null);
      try {
        const created = await uploadFileToJamabandiDrive(
          token,
          file.name,
          file,
          file.type || 'application/octet-stream',
        );
        setDriveFiles((prev) => [created, ...prev.filter((f) => f.id !== created.id)]);
        showToast(`Uploaded "${created.name}" to ${DRIVE_FOLDER_NAME}`);
      } catch (err) {
        if (err instanceof DriveAuthExpiredError) {
          setAuthUser(null);
          setDriveFiles([]);
          setAuthNotice(err.message);
        } else {
          setDriveError(err instanceof Error ? err.message : 'Upload to Google Drive failed.');
        }
      } finally {
        setIsUploadingToDrive(false);
      }
    },
    [showToast],
  );

  const handleDeleteDriveFile = useCallback(
    async (fileId: string) => {
      const token = getInMemoryDriveToken();
      if (!token) {
        setAuthNotice('Please sign in with Google to manage Drive files.');
        return;
      }
      setDriveError(null);
      try {
        await deleteJamabandiDriveFile(token, fileId);
        setDriveFiles((prev) => prev.filter((f) => f.id !== fileId));
        showToast('Removed file from Google Drive');
      } catch (err) {
        if (err instanceof DriveAuthExpiredError) {
          setAuthUser(null);
          setDriveFiles([]);
          setAuthNotice(err.message);
        } else {
          setDriveError(err instanceof Error ? err.message : 'Unable to delete file from Drive.');
        }
      }
    },
    [showToast],
  );

  const handleOpenGooglePicker = useCallback(async () => {
    const token = getInMemoryDriveToken();
    if (!authUser || !token) {
      setAuthNotice('Please sign in with Google to open Google Picker.');
      return;
    }
    setIsOpeningPicker(true);
    setDriveError(null);
    try {
      await openGoogleDrivePicker({
        accessToken: token,
        title:
          prefs.language === 'hi'
            ? 'Google Drive से जमाबंदी फ़ाइल चुनें'
            : 'Select Jamabandi file from Google Drive',
        onPicked: (files) => {
          void (async () => {
            try {
              const saved: PickedDriveFile[] = [];
              for (const file of files) {
                const stored = await saveCloudPickedDriveFile(authUser.uid, file);
                saved.push(stored);
              }
              setPickedDriveFiles((prev) => {
                const existingIds = new Set(saved.map((s) => s.id));
                return [...saved, ...prev.filter((p) => !existingIds.has(p.id))];
              });
              showToast(`Selected ${saved.length} file(s) from Google Drive`);
            } catch (err) {
              if (isQuotaExceededError(err)) {
                setCloudSyncError('Firestore daily quota exceeded. Unable to save picked file reference.');
              } else {
                setDriveError('Selected file could not be saved to your cloud list.');
              }
            }
          })();
        },
      });
    } catch (err) {
      setDriveError(err instanceof Error ? err.message : 'Unable to open Google Picker.');
    } finally {
      setIsOpeningPicker(false);
    }
  }, [authUser, prefs.language, showToast]);

  const handleRemovePickedDriveFile = useCallback(
    async (linkId: string) => {
      if (!authUser) return;
      try {
        await deleteCloudPickedDriveFile(authUser.uid, linkId);
        setPickedDriveFiles((prev) => prev.filter((f) => f.id !== linkId));
        showToast('Removed linked file from your Picker list');
      } catch (err) {
        setCloudSyncError(
          err instanceof Error ? 'Unable to remove linked file right now.' : 'Remove failed.',
        );
      }
    },
    [authUser, showToast],
  );

  const handleSyncCloudNow = useCallback(async () => {
    if (!authUser) {
      setAuthNotice('Sign in with Google to sync with Firebase.');
      return;
    }
    const ok = await syncWithCloud(authUser.uid, true);
    if (ok) {
      showToast('Cloud sync completed');
    }
  }, [authUser, showToast, syncWithCloud]);

  const handleSaveLookupPdfToDrive = useCallback(async () => {
    if (!lookupPage || lookupPage.tables.length === 0) {
      showToast('No result table loaded yet to save.');
      return;
    }
    const token = getInMemoryDriveToken();
    if (!authUser || !token) {
      setActiveTab('settings');
      setAuthNotice('Sign in with Google below to save PDFs directly to your Drive.');
      showToast('Sign in with Google in Settings to save to Drive.');
      return;
    }
    setIsSavingToDrive(true);
    try {
      const title = lookupPage.pageTitle || `Jamabandi_${lookupSection}`;
      const selectedSummary = lookupPage.selectFields
        .map((f) => {
          const val = selectValues[f.name] ?? f.selectedValue;
          const opt = f.options.find((o) => o.value === val);
          return opt && val && val !== '-1' && val !== '0' ? `${f.label}: ${opt.label}` : null;
        })
        .filter((x): x is string => Boolean(x))
        .join('  |  ');
      const sourceLabel = lookupPage.currentUrl || PORTAL_HOME_URL;
      const { dataUrl } = generatePdfDataUrlFromTables({
        title,
        sourceUrl: sourceLabel,
        tables: lookupPage.tables,
        serverNotice: lookupPage.serverNotice,
        metadataLine: selectedSummary
          ? `${selectedSummary}  |  Source: ${sourceLabel}`
          : undefined,
      });
      const safeFileName = `${title.replace(/[\\/:*?"<>|\s]+/g, '_').slice(0, 80)}.pdf`;
      const created = await uploadFileToJamabandiDrive(token, safeFileName, dataUrl, 'application/pdf');
      setDriveFiles((prev) => [created, ...prev.filter((f) => f.id !== created.id)]);
      showToast(`Saved "${created.name}" to Google Drive (${DRIVE_FOLDER_NAME})`);
    } catch (err) {
      if (err instanceof DriveAuthExpiredError) {
        setAuthUser(null);
        setDriveFiles([]);
        setAuthNotice(err.message);
        setActiveTab('settings');
        showToast('Google Drive session expired. Please sign in again.');
      } else {
        showToast(err instanceof Error ? err.message : 'Unable to save PDF to Google Drive.');
      }
    } finally {
      setIsSavingToDrive(false);
    }
  }, [authUser, lookupPage, lookupSection, selectValues, showToast]);

  return (
    <div className="min-h-screen bg-[var(--color-background)] text-[var(--color-on-background)]">
      <TopNav
        activeTab={activeTab}
        strings={strings}
        userEmail={authUser?.email ?? null}
        notifications={notifications}
        onOpenAccount={() => handleSelectTab('settings')}
        onSelectTab={handleSelectTab}
        onMarkNotificationsRead={() =>
          setNotifications((prev) => prev.map((n) => ({ ...n, isRead: true })))
        }
        onClearNotifications={() => setNotifications([])}
        onToggleLanguage={() =>
          setPrefs((p) => ({ ...p, language: p.language === 'en' ? 'hi' : 'en' }))
        }
      />

      <main key={activeTab === 'ai' ? 'home' : activeTab} className="animate-page-enter">
        {(activeTab === 'home' || activeTab === 'ai') && (
          <AiAssistantScreen
            language={prefs.language}
            appContext={aiAppContext}
            vaultRecords={vaultRecords}
            selectedRecordId={selectedVaultRecordId}
            onSelectVaultRecord={(id) => setSelectedVaultRecordId(id || null)}
            onSaveExtractedRecord={handleSaveExtractedRecord}
            onNotify={showToast}
            launchIntent={aiLaunchIntent}
            executorRuntimeBase={{
              appContext: aiAppContext,
              lookupPage,
              vaultRecords,
              selectedRecordId: selectedVaultRecordId,
              onNavigateTab: handleSelectTab,
              onOpenService: (moduleId, destination) => {
                if (destination === 'portal') {
                  handleOpenInWebPortal(resolvePortalUrl(moduleId, discoveredMenu), moduleId);
                } else {
                  setActiveTab('lookup');
                  void loadLookupModule(moduleId);
                }
              },
              onSelectDropdownOption: (field, value) => {
                void handleSelectDropdownChange(field, value);
              },
              onRunDiagnostics: (moduleId) => handleRunDiagnostics(moduleId),
              onRefreshPortalPage: (moduleId) =>
                loadLookupModule(moduleId ?? lookupSection, undefined, true),
              onResyncSession: () => handleResyncApi(),
              onExportCurrentResultPdf: () => {
                if (!lookupPage?.tables || lookupPage.tables.length === 0) return false;
                handleExportLookupPdf();
                return true;
              },
              onUpdateVaultRecords: handleUpdateVaultRecords,
              onSelectVaultRecord: (id) => setSelectedVaultRecordId(id || null),
              onSetLanguage: (lang) => setPrefs((p) => ({ ...p, language: lang })),
              onSetTheme: (t) => setPrefs((p) => ({ ...p, theme: t })),
              onNotify: showToast,
            }}
          />
        )}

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

        {activeTab === 'lookup' && (
          <LiveLookupScreen
            strings={strings}
            sectionId={lookupSection}
            targetUrl={resolvePortalUrl(lookupSection, discoveredMenu)}
            fetchMode={fetchMode}
            backendReachable={backendReachable}
            sessionStatus={sessionStatus}
            lastLiveSuccessAtMillis={lastLiveSuccessAtMillis}
            page={lookupPage}
            selectValues={selectValues}
            radioValues={radioValues}
            textValues={textValues}
            isLoading={isLookupLoading}
            isPostingBack={isPostingBack}
            errorMessage={lookupError}
            errorCode={lookupErrorCode}
            errorStage={lookupErrorStage}
            diagnosticsReport={diagnosticsReport}
            isRunningDiagnostics={isRunningDiagnostics}
            importedDoc={importedDoc}
            importError={importError}
            resilience={lookupResilience}
            retryItem={retryItem}
            retryCountdownSeconds={retryCountdownSeconds}
            tokenState={tokenState}
            syncTokenTimerSeconds={prefs.syncTokenTimerSeconds}
            syncTokenRemainingSeconds={syncTokenRemainingSeconds}
            wideTableView={prefs.desktopViewport}
            presets={presets}
            onSelectFetchMode={setFetchMode}
            onSelectModule={(id) => void loadLookupModule(id)}
            onReloadPage={() => void loadLookupModule(lookupSection, undefined, true)}
            onResyncApi={() => void handleResyncApi()}
            onRunDiagnostics={() => void handleRunDiagnostics()}
            onImportFile={(file) => void handleImportDocumentFile(file)}
            onClearImport={() => {
              setImportedDoc(null);
              setImportError(null);
            }}
            onExportImportedPdf={handleExportImportedPdf}
            onExportImportedDocx={handleExportImportedDocx}
            onExportImportedXlsx={handleExportImportedXlsx}
            onShareImportedDoc={handleShareImportedDoc}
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
            onRefreshCaptcha={() => void handleRefreshCaptchaToken()}
            onResetSessionToken={() => void handleResetSessionToken()}
            onSubmitForm={(btn) => void handleSubmitLookupForm(btn)}
            onExportPdf={handleExportLookupPdf}
            onExportDocx={handleExportLookupDocx}
            onExportXlsx={handleExportLookupXlsx}
            onShareRecord={handleShareLookupRecord}
            onSavePdfToDrive={() => void handleSaveLookupPdfToDrive()}
            isSavingToDrive={isSavingToDrive}
            onOpenInWebPortal={handleOpenInWebPortal}
            onApplyPreset={handleApplyPreset}
            onOpenTimerSettings={() => handleSelectTab('settings')}
          />
        )}

        {activeTab === 'tools' && <UtilitiesScreen language={prefs.language} />}

        {activeTab === 'settings' && (
          <SettingsScreen
            strings={strings}
            language={prefs.language}
            theme={prefs.theme}
            desktopViewport={prefs.desktopViewport}
            autoFallbackSnapshot={prefs.autoFallbackSnapshot}
            autoQueueOnTraffic={prefs.autoQueueOnTraffic}
            syncTokenTimerSeconds={prefs.syncTokenTimerSeconds}
            tokenState={tokenState}
            isRefreshingToken={isRefreshingToken}
            onSelectLanguage={(lang) => setPrefs((p) => ({ ...p, language: lang }))}
            onSelectTheme={(t: AppTheme) => setPrefs((p) => ({ ...p, theme: t }))}
            onToggleDesktopViewport={(enabled) =>
              setPrefs((p) => ({ ...p, desktopViewport: enabled }))
            }
            onToggleAutoFallbackSnapshot={(enabled) =>
              setPrefs((p) => ({ ...p, autoFallbackSnapshot: enabled }))
            }
            onToggleAutoQueueOnTraffic={(enabled) =>
              setPrefs((p) => ({ ...p, autoQueueOnTraffic: enabled }))
            }
            onUpdateSyncTokenTimer={handleUpdateSyncTokenTimer}
            onResetSessionToken={() => void handleResetSessionToken()}
            onResetDefaults={handleResetDefaults}
            authUser={authUser}
            isCheckingAuth={isCheckingAuth}
            isSigningIn={isSigningIn}
            authNotice={authNotice}
            driveFiles={driveFiles}
            pickedDriveFiles={pickedDriveFiles}
            isLoadingDriveFiles={isLoadingDriveFiles}
            driveError={driveError}
            isUploadingToDrive={isUploadingToDrive}
            isOpeningPicker={isOpeningPicker}
            isSyncingCloud={isSyncingCloud}
            cloudSyncStatus={cloudSyncStatus}
            cloudSyncError={cloudSyncError}
            onGoogleSignIn={handleGoogleSignIn}
            onGoogleSignOut={handleGoogleSignOut}
            onRefreshDriveFiles={handleRefreshDriveFiles}
            onUploadFileToDrive={handleUploadFileToDrive}
            onDeleteDriveFile={handleDeleteDriveFile}
            onOpenGooglePicker={handleOpenGooglePicker}
            onRemovePickedDriveFile={handleRemovePickedDriveFile}
            onSyncCloudNow={handleSyncCloudNow}
          />
        )}
      </main>

      {showTokenRefreshPopup && isFetcherActive && (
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
          key={toast.id}
          role="status"
          aria-live="polite"
          data-testid="app-toast"
          className="no-print animate-toast-in fixed bottom-18 left-1/2 z-40 flex max-w-[92vw] -translate-x-1/2 items-center gap-2 rounded-xl border border-[var(--color-outline)] bg-[var(--color-on-background)] px-4 py-2.5 text-xs font-semibold text-[var(--color-background)] shadow-lg md:bottom-6"
        >
          <CheckCircle2 className="h-4 w-4 shrink-0 text-[#7CD69D]" aria-hidden="true" />
          <span className="truncate">{toast.text}</span>
        </div>
      )}
    </div>
  );
}

export default App;
