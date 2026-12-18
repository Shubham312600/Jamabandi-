import type { AppLanguage } from '../shared/types.ts';
import { clampSyncTokenTimerSeconds } from './calculator.ts';

const STORAGE_KEYS = {
  PREFS: 'jamabandi_preferences_v1',
  SESSION_ID: 'jamabandi_portal_session_v1',
} as const;

export type AppTheme = 'light' | 'dark';

export interface AppPreferences {
  language: AppLanguage;
  theme: AppTheme;
  desktopViewport: boolean;
  syncTokenTimerSeconds: number;
}

export const DEFAULT_PREFERENCES: AppPreferences = {
  language: 'en',
  theme: 'light',
  desktopViewport: true,
  syncTokenTimerSeconds: 120,
};

function safeReadJson<T>(key: string, fallback: T): T {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return fallback;
    const raw = window.localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

function safeWriteJson<T>(key: string, value: T): void {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return;
    window.localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // Ignore storage quota errors gracefully
  }
}

export function loadPreferences(): AppPreferences {
  const raw = safeReadJson<Partial<AppPreferences>>(STORAGE_KEYS.PREFS, {});
  return {
    language: raw.language === 'hi' ? 'hi' : 'en',
    theme: raw.theme === 'dark' ? 'dark' : 'light',
    desktopViewport:
      typeof raw.desktopViewport === 'boolean'
        ? raw.desktopViewport
        : DEFAULT_PREFERENCES.desktopViewport,
    syncTokenTimerSeconds:
      typeof raw.syncTokenTimerSeconds === 'number'
        ? clampSyncTokenTimerSeconds(raw.syncTokenTimerSeconds)
        : DEFAULT_PREFERENCES.syncTokenTimerSeconds,
  };
}

export function savePreferences(prefs: AppPreferences): void {
  safeWriteJson(STORAGE_KEYS.PREFS, prefs);
}

export function loadOrCreateSessionId(): string {
  try {
    if (typeof window !== 'undefined' && window.localStorage) {
      const existing = window.localStorage.getItem(STORAGE_KEYS.SESSION_ID);
      if (existing && /^[a-zA-Z0-9_-]{8,64}$/.test(existing)) return existing;
      const fresh =
        typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
          ? crypto.randomUUID()
          : `sess_${Date.now()}_${Math.random().toString(36).slice(2, 10)}`;
      window.localStorage.setItem(STORAGE_KEYS.SESSION_ID, fresh);
      return fresh;
    }
  } catch {
    // Fallback ephemeral ID
  }
  return `sess_${Date.now()}`;
}
