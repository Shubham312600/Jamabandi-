import type {
  DiscoveredMenuLink,
  FormSelectField,
  NativePortalPage,
  PortalSectionId,
  RetryQueueItem,
} from '../shared/types.ts';

export const RESILIENCE_STORAGE_KEYS = {
  PAGE_CACHE: 'jamabandi_snapshot_pages_v1',
  MENU_CACHE: 'jamabandi_snapshot_menu_v1',
  RETRY_QUEUE: 'jamabandi_retry_queue_v1',
} as const;

export interface CachedPortalPageSnapshot {
  url: string;
  page: NativePortalPage;
  savedAtMillis: number;
}

export interface CachedPortalMenuSnapshot {
  links: DiscoveredMenuLink[];
  savedAtMillis: number;
}

const MAX_BROWSER_PAGE_SNAPSHOTS = 12;

export function calculateRetryQueueDelaySeconds(attemptNumber: number): number {
  const safeAttempt = Math.max(1, Math.floor(attemptNumber));
  // Smooth escalating retry interval: 10s, 18s, 30s, 45s, 60s (capped)
  const schedule = [10, 18, 30, 45, 60];
  return schedule[Math.min(schedule.length - 1, safeAttempt - 1)];
}

export function formatSnapshotAge(ageSeconds: number): string {
  const s = Math.max(0, Math.floor(ageSeconds));
  if (s < 60) return `${s}s`;
  const m = Math.floor(s / 60);
  if (m < 60) return `${m}m`;
  const h = Math.floor(m / 60);
  if (h < 48) return `${h}h`;
  return `${Math.floor(h / 24)}d`;
}

export function stripPageForBrowserCache(page: NativePortalPage): NativePortalPage {
  return {
    ...page,
    hiddenFields: {},
    captchaImageDataUrl: null,
    captchaImageUrl: null,
    captchaTextPrompt: null,
    captchaRefreshTarget: null,
    captchaRefreshArgument: '',
    captchaState: 'not_requested',
    captchaChallengeRevision: 0,
    tables: [],
    serverNotice: null,
    cachedDropdownCount: page.selectFields.reduce((acc, f) => acc + f.options.length, 0),
  };
}

export function isLanguageSelectField(
  field: Pick<FormSelectField, 'label' | 'id' | 'name'>,
): boolean {
  const hay = `${field.label} ${field.id} ${field.name}`.toLowerCase();
  return hay.includes('language') || hay.includes('lang') || hay.includes('भाषा');
}

export function shouldDisableSelectField(
  selectFields: FormSelectField[],
  index: number,
  isBusy: boolean,
): boolean {
  if (isBusy) return true;
  const field = selectFields[index];
  if (!field || isLanguageSelectField(field)) return false;
  const nonLangBefore = selectFields
    .slice(0, index)
    .some((prev) => !isLanguageSelectField(prev));
  return nonLangBefore && field.options.length <= 1;
}

export function resetDependentSelectState(
  page: NativePortalPage,
  selectValues: Record<string, string>,
  changedFieldName: string,
  newValue: string,
): { updatedSelects: Record<string, string>; updatedPage: NativePortalPage } {
  const updatedSelects = { ...selectValues, [changedFieldName]: newValue };
  const changedIdx = page.selectFields.findIndex((f) => f.name === changedFieldName);
  if (changedIdx < 0) {
    return { updatedSelects, updatedPage: page };
  }
  const changedField = page.selectFields[changedIdx];
  if (isLanguageSelectField(changedField)) {
    return { updatedSelects, updatedPage: page };
  }

  let clearedAnyChild = false;
  const nextFields = page.selectFields.map((f, idx) => {
    if (idx <= changedIdx || isLanguageSelectField(f)) return f;
    delete updatedSelects[f.name];
    clearedAnyChild = true;
    const placeholder = f.options[0];
    return {
      ...f,
      options: placeholder ? [{ ...placeholder, selected: true }] : [],
      selectedValue: placeholder?.value ?? '',
    };
  });

  const updatedPage: NativePortalPage = clearedAnyChild
    ? {
        ...page,
        selectFields: nextFields,
        tables: [],
        actionLinks: [],
        captchaImageDataUrl: null,
        captchaTextPrompt: null,
      }
    : {
        ...page,
        tables: [],
        actionLinks: [],
      };

  return { updatedSelects, updatedPage };
}

export function createRetryQueueItem(params: {
  sectionId: PortalSectionId;
  url: string;
  label: string;
  maxAttempts?: number;
  now?: number;
}): RetryQueueItem {
  const now = params.now ?? Date.now();
  const initialDelaySec = calculateRetryQueueDelaySeconds(1);
  return {
    id: `retry_${params.sectionId}_${now}`,
    sectionId: params.sectionId,
    url: params.url,
    label: params.label,
    attempts: 0,
    maxAttempts: Math.max(1, Math.min(20, params.maxAttempts ?? 12)),
    nextRetryAtMillis: now + initialDelaySec * 1000,
    status: 'waiting',
    lastError: null,
  };
}

export function advanceRetryQueueAfterFailure(
  item: RetryQueueItem,
  errorMessage: string,
  now = Date.now(),
): RetryQueueItem {
  const nextAttempts = item.attempts + 1;
  if (nextAttempts >= item.maxAttempts) {
    return {
      ...item,
      attempts: nextAttempts,
      status: 'failed',
      nextRetryAtMillis: now,
      lastError: errorMessage,
    };
  }
  const delaySec = calculateRetryQueueDelaySeconds(nextAttempts + 1);
  return {
    ...item,
    attempts: nextAttempts,
    status: 'waiting',
    nextRetryAtMillis: now + delaySec * 1000,
    lastError: errorMessage,
  };
}

export function loadBrowserPageSnapshots(): Record<string, CachedPortalPageSnapshot> {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return {};
    const raw = window.localStorage.getItem(RESILIENCE_STORAGE_KEYS.PAGE_CACHE);
    if (!raw) return {};
    const parsed = JSON.parse(raw) as unknown;
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return {};
    const out: Record<string, CachedPortalPageSnapshot> = {};
    for (const [key, val] of Object.entries(parsed as Record<string, unknown>)) {
      if (
        val &&
        typeof val === 'object' &&
        typeof (val as CachedPortalPageSnapshot).savedAtMillis === 'number' &&
        (val as CachedPortalPageSnapshot).page &&
        typeof (val as CachedPortalPageSnapshot).page === 'object'
      ) {
        out[key] = val as CachedPortalPageSnapshot;
      }
    }
    return out;
  } catch {
    return {};
  }
}

export function saveBrowserPageSnapshot(
  sectionId: PortalSectionId,
  url: string,
  page: NativePortalPage,
  now = Date.now(),
): void {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return;
    const existing = loadBrowserPageSnapshots();
    existing[sectionId] = {
      url,
      page: stripPageForBrowserCache(page),
      savedAtMillis: now,
    };
    const sortedEntries = Object.entries(existing)
      .sort((a, b) => b[1].savedAtMillis - a[1].savedAtMillis)
      .slice(0, MAX_BROWSER_PAGE_SNAPSHOTS);
    window.localStorage.setItem(
      RESILIENCE_STORAGE_KEYS.PAGE_CACHE,
      JSON.stringify(Object.fromEntries(sortedEntries)),
    );
  } catch {
    // Ignore storage quota errors gracefully
  }
}

export function loadBrowserPageSnapshot(sectionId: PortalSectionId): CachedPortalPageSnapshot | null {
  const all = loadBrowserPageSnapshots();
  return all[sectionId] ?? null;
}

export function saveBrowserMenuSnapshot(links: DiscoveredMenuLink[], now = Date.now()): void {
  if (links.length === 0) return;
  try {
    if (typeof window === 'undefined' || !window.localStorage) return;
    const payload: CachedPortalMenuSnapshot = {
      links: links.slice(0, 60),
      savedAtMillis: now,
    };
    window.localStorage.setItem(RESILIENCE_STORAGE_KEYS.MENU_CACHE, JSON.stringify(payload));
  } catch {
    // Ignore quota errors
  }
}

export function loadBrowserMenuSnapshot(): CachedPortalMenuSnapshot | null {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return null;
    const raw = window.localStorage.getItem(RESILIENCE_STORAGE_KEYS.MENU_CACHE);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as CachedPortalMenuSnapshot;
    if (!parsed || !Array.isArray(parsed.links) || typeof parsed.savedAtMillis !== 'number') {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

export function saveRetryQueueItem(item: RetryQueueItem | null): void {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return;
    if (!item) {
      window.localStorage.removeItem(RESILIENCE_STORAGE_KEYS.RETRY_QUEUE);
      return;
    }
    window.localStorage.setItem(RESILIENCE_STORAGE_KEYS.RETRY_QUEUE, JSON.stringify(item));
  } catch {
    // Ignore storage quota errors
  }
}

export function loadRetryQueueItem(): RetryQueueItem | null {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return null;
    const raw = window.localStorage.getItem(RESILIENCE_STORAGE_KEYS.RETRY_QUEUE);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as RetryQueueItem;
    if (
      !parsed ||
      typeof parsed.id !== 'string' ||
      typeof parsed.sectionId !== 'string' ||
      typeof parsed.url !== 'string' ||
      typeof parsed.attempts !== 'number' ||
      typeof parsed.maxAttempts !== 'number' ||
      typeof parsed.nextRetryAtMillis !== 'number'
    ) {
      return null;
    }
    return parsed.status === 'probing' ? { ...parsed, status: 'waiting' } : parsed;
  } catch {
    return null;
  }
}
