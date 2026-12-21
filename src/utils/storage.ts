import { jsPDF } from 'jspdf';
import type { AppLanguage, ParsedResultTable, PlotPreset, SavedRecord } from '../shared/types.ts';
import { clampSyncTokenTimerSeconds } from './calculator.ts';

const STORAGE_KEYS = {
  RECORDS: 'jamabandi_vault_records_v1',
  PRESETS: 'jamabandi_plot_presets_v1',
  PREFS: 'jamabandi_preferences_v1',
  SESSION_ID: 'jamabandi_portal_session_v1',
} as const;

export type AppTheme = 'light' | 'dark';

export interface AppPreferences {
  language: AppLanguage;
  theme: AppTheme;
  desktopViewport: boolean;
  webPortalEnabled: boolean;
  syncTokenTimerSeconds: number;
  autoFallbackSnapshot: boolean;
  autoQueueOnTraffic: boolean;
}

export const DEFAULT_PREFERENCES: AppPreferences = {
  language: 'en',
  theme: 'light',
  desktopViewport: true,
  webPortalEnabled: true,
  syncTokenTimerSeconds: 0,
  autoFallbackSnapshot: true,
  autoQueueOnTraffic: true,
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
    desktopViewport: typeof raw.desktopViewport === 'boolean' ? raw.desktopViewport : DEFAULT_PREFERENCES.desktopViewport,
    webPortalEnabled: typeof raw.webPortalEnabled === 'boolean' ? raw.webPortalEnabled : DEFAULT_PREFERENCES.webPortalEnabled,
    syncTokenTimerSeconds:
      typeof raw.syncTokenTimerSeconds === 'number'
        ? clampSyncTokenTimerSeconds(raw.syncTokenTimerSeconds)
        : DEFAULT_PREFERENCES.syncTokenTimerSeconds,
    autoFallbackSnapshot:
      typeof raw.autoFallbackSnapshot === 'boolean'
        ? raw.autoFallbackSnapshot
        : DEFAULT_PREFERENCES.autoFallbackSnapshot,
    autoQueueOnTraffic:
      typeof raw.autoQueueOnTraffic === 'boolean'
        ? raw.autoQueueOnTraffic
        : DEFAULT_PREFERENCES.autoQueueOnTraffic,
  };
}

export function savePreferences(prefs: AppPreferences): void {
  safeWriteJson(STORAGE_KEYS.PREFS, prefs);
}

export function loadVaultRecords(): SavedRecord[] {
  const list = safeReadJson<unknown>(STORAGE_KEYS.RECORDS, []);
  if (!Array.isArray(list)) return [];
  return list.filter(
    (item): item is SavedRecord =>
      Boolean(item) &&
      typeof item === 'object' &&
      typeof (item as SavedRecord).id === 'string' &&
      typeof (item as SavedRecord).title === 'string',
  );
}

export function saveVaultRecords(records: SavedRecord[]): void {
  safeWriteJson(STORAGE_KEYS.RECORDS, records);
}

export function loadPlotPresets(): PlotPreset[] {
  const stored = safeReadJson<unknown>(STORAGE_KEYS.PRESETS, []);
  if (!Array.isArray(stored)) return [];
  const filtered = stored.filter(
    (item): item is PlotPreset =>
      Boolean(item) &&
      typeof item === 'object' &&
      typeof (item as PlotPreset).id === 'string' &&
      typeof (item as PlotPreset).label === 'string' &&
      (item as PlotPreset).id !== 'preset_demo_palwal',
  );
  if (filtered.length !== stored.length) {
    safeWriteJson(STORAGE_KEYS.PRESETS, filtered);
  }
  return filtered;
}

export function saveVaultSafePresets(presets: PlotPreset[]): void {
  safeWriteJson(STORAGE_KEYS.PRESETS, presets);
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

export function generatePdfDataUrlFromTables(params: {
  title: string;
  sourceUrl: string;
  tables: ParsedResultTable[];
  serverNotice?: string | null;
  metadataLine?: string;
}): { dataUrl: string; sizeBytes: number } {
  const doc = new jsPDF({ orientation: 'portrait', unit: 'pt', format: 'a4' });
  const pageWidth = doc.internal.pageSize.getWidth();
  const pageHeight = doc.internal.pageSize.getHeight();
  const margin = 36;
  const usableWidth = pageWidth - margin * 2;
  let y = 44;

  const ensureSpace = (needed: number) => {
    if (y + needed > pageHeight - 40) {
      doc.addPage();
      y = 44;
    }
  };

  // Header
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(14);
  doc.setTextColor(20, 90, 50);
  const titleLines = doc.splitTextToSize(params.title || 'Jamabandi Haryana Record', usableWidth) as string[];
  doc.text(titleLines, margin, y);
  y += titleLines.length * 17 + 4;

  doc.setFont('helvetica', 'normal');
  doc.setFontSize(8.5);
  doc.setTextColor(82, 99, 88);
  const meta = params.metadataLine || `Source: ${params.sourceUrl} · Saved ${new Date().toLocaleString('en-IN')}`;
  const metaLines = doc.splitTextToSize(meta, usableWidth) as string[];
  doc.text(metaLines, margin, y);
  y += metaLines.length * 11 + 8;

  if (params.serverNotice) {
    ensureSpace(24);
    doc.setFontSize(9);
    doc.setTextColor(156, 101, 20);
    const noticeLines = doc.splitTextToSize(`Notice: ${params.serverNotice}`, usableWidth) as string[];
    doc.text(noticeLines, margin, y);
    y += noticeLines.length * 12 + 8;
  }

  for (const table of params.tables) {
    if (table.title) {
      ensureSpace(24);
      doc.setFont('helvetica', 'bold');
      doc.setFontSize(10.5);
      doc.setTextColor(26, 36, 30);
      const tLines = doc.splitTextToSize(table.title, usableWidth) as string[];
      doc.text(tLines, margin, y);
      y += tLines.length * 13 + 4;
    }

    const colCount = Math.max(table.headers.length, ...table.rows.map((r) => r.length), 1);
    const colWidth = usableWidth / colCount;

    const drawRow = (cells: string[], isHeader: boolean) => {
      const wrappedCells = Array.from({ length: colCount }, (_, idx) => {
        const txt = (cells[idx] ?? '').trim() || '-';
        return doc.splitTextToSize(txt, colWidth - 8) as string[];
      });
      const maxLines = Math.max(...wrappedCells.map((l) => l.length), 1);
      const rowHeight = Math.max(18, maxLines * 11 + 8);
      ensureSpace(rowHeight + 2);

      if (isHeader) {
        doc.setFillColor(213, 237, 224);
        doc.rect(margin, y, usableWidth, rowHeight, 'F');
        doc.setFont('helvetica', 'bold');
        doc.setFontSize(8.2);
        doc.setTextColor(10, 51, 28);
      } else {
        doc.setDrawColor(221, 212, 197);
        doc.rect(margin, y, usableWidth, rowHeight, 'S');
        doc.setFont('helvetica', 'normal');
        doc.setFontSize(8);
        doc.setTextColor(26, 36, 30);
      }

      wrappedCells.forEach((lines, idx) => {
        doc.text(lines, margin + idx * colWidth + 4, y + 11);
      });
      y += rowHeight;
    };

    if (table.headers.length > 0) {
      drawRow(table.headers, true);
    }
    for (const row of table.rows) {
      drawRow(row, false);
    }
    y += 14;
  }

  const dataUrl = doc.output('datauristring');
  const approxBytes = Math.round((dataUrl.length * 3) / 4);
  return { dataUrl, sizeBytes: approxBytes };
}

export function downloadDataUrlAsPdf(dataUrl: string, filenameBase: string): void {
  const safeName = `${filenameBase.replace(/[^a-zA-Z0-9_-]+/g, '_').slice(0, 60) || 'jamabandi_record'}.pdf`;
  const link = document.createElement('a');
  link.href = dataUrl;
  link.download = safeName;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
}
