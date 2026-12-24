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

export function rotateSessionId(): string {
  const fresh =
    typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
      ? crypto.randomUUID()
      : `sess_${Date.now()}_${Math.random().toString(36).slice(2, 10)}`;
  try {
    if (typeof window !== 'undefined' && window.localStorage) {
      window.localStorage.setItem(STORAGE_KEYS.SESSION_ID, fresh);
    }
  } catch {
    // Ignore storage write errors in private contexts
  }
  return fresh;
}

export function generatePdfDataUrlFromTables(params: {
  title: string;
  sourceUrl: string;
  tables: ParsedResultTable[];
  serverNotice?: string | null;
  metadataLine?: string;
}): { dataUrl: string; sizeBytes: number; hasDevanagariWarning: boolean } {
  const doc = new jsPDF({ orientation: 'landscape', unit: 'pt', format: 'a4' });
  const pageWidth = doc.internal.pageSize.getWidth();
  const pageHeight = doc.internal.pageSize.getHeight();
  const margin = 24;
  const footerReserve = 38;
  const usableWidth = pageWidth - margin * 2;
  const stampTs = new Date().toLocaleString('en-IN');
  const devanagariRegex = /\p{Script=Devanagari}/u;
  const hasDevanagariWarning =
    devanagariRegex.test(params.title) ||
    devanagariRegex.test(params.serverNotice || '') ||
    devanagariRegex.test(params.metadataLine || '') ||
    params.tables.some(
      (t) =>
        devanagariRegex.test(t.title) ||
        t.headers.some((h) => devanagariRegex.test(h)) ||
        t.rows.some((r) => r.some((c) => devanagariRegex.test(c))),
    );
  let y = 26;

  const drawHeaderTitle = () => {
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(13.5);
    doc.setTextColor(22, 36, 53);
    const titleLines = doc.splitTextToSize(
      params.title || 'Jamabandi Nakal (Online Informational Copy - Not Valid for Legal Use)',
      usableWidth
    ) as string[];
    doc.text(titleLines, pageWidth / 2, y + 8, { align: 'center' });
    y += titleLines.length * 16 + 4;

    doc.setDrawColor(42, 65, 88);
    doc.setLineWidth(1.4);
    doc.line(margin, y, margin + usableWidth, y);
    y += 9;

    const metaText =
      params.metadataLine || `Source: ${params.sourceUrl}  |  Generated: ${stampTs}`;
    const metaLines = doc.splitTextToSize(metaText, usableWidth - 16) as string[];
    const boxH = metaLines.length * 11 + 10;
    doc.setFillColor(238, 243, 247);
    doc.setDrawColor(194, 210, 224);
    doc.setLineWidth(0.7);
    doc.rect(margin, y, usableWidth, boxH, 'FD');
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(8);
    doc.setTextColor(24, 38, 52);
    doc.text(metaLines, margin + 8, y + 12);
    y += boxH + 10;
  };

  const ensureSpace = (needed: number, onNewPage?: () => void) => {
    if (y + needed > pageHeight - footerReserve) {
      doc.addPage();
      y = 24;
      if (onNewPage) onNewPage();
    }
  };

  drawHeaderTitle();

  if (params.serverNotice) {
    ensureSpace(24);
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(8);
    doc.setTextColor(156, 101, 20);
    const noticeLines = doc.splitTextToSize(`Notice: ${params.serverNotice}`, usableWidth) as string[];
    doc.text(noticeLines, margin, y);
    y += noticeLines.length * 11 + 8;
  }

  for (const table of params.tables) {
    const colCount = Math.max(table.headers.length, ...table.rows.map((r) => r.length), 1);
    const colWidth = usableWidth / colCount;

    const drawBannerAndHeaders = () => {
      if (table.title) {
        doc.setFillColor(92, 128, 158);
        doc.setDrawColor(122, 150, 174);
        doc.setLineWidth(0.7);
        doc.rect(margin, y, usableWidth, 18, 'FD');
        doc.setFont('helvetica', 'bold');
        doc.setFontSize(8.8);
        doc.setTextColor(255, 255, 255);
        doc.text(table.title, pageWidth / 2, y + 12, { align: 'center' });
        y += 18;
      }
      if (table.headers.length > 0) {
        const wrapped = Array.from({ length: colCount }, (_, idx) => {
          const txt = (table.headers[idx] ?? `Col ${idx + 1}`).trim() || `Col ${idx + 1}`;
          return doc.splitTextToSize(txt, colWidth - 6) as string[];
        });
        const maxLines = Math.max(...wrapped.map((l) => l.length), 1);
        const h = Math.max(20, maxLines * 9.5 + 8);
        doc.setFillColor(109, 143, 170);
        doc.setDrawColor(122, 150, 174);
        doc.rect(margin, y, usableWidth, h, 'FD');
        doc.setFont('helvetica', 'bold');
        doc.setFontSize(7.4);
        doc.setTextColor(255, 255, 255);
        wrapped.forEach((lines, idx) => {
          doc.text(lines, margin + idx * colWidth + colWidth / 2, y + 11, { align: 'center' });
          if (idx > 0) {
            doc.setDrawColor(255, 255, 255);
            doc.line(margin + idx * colWidth, y, margin + idx * colWidth, y + h);
          }
        });
        y += h;
      }
    };

    ensureSpace(54);
    drawBannerAndHeaders();

    table.rows.forEach((row, rIdx) => {
      const wrappedCells = Array.from({ length: colCount }, (_, idx) => {
        const txt = (row[idx] ?? '').trim() || '-';
        return doc.splitTextToSize(txt, colWidth - 6) as string[];
      });
      const maxLines = Math.max(...wrappedCells.map((l) => l.length), 1);
      const rowHeight = Math.max(16, maxLines * 9.5 + 7);
      ensureSpace(rowHeight + 2, drawBannerAndHeaders);

      if (rIdx % 2 === 1) {
        doc.setFillColor(248, 250, 252);
        doc.rect(margin, y, usableWidth, rowHeight, 'F');
      }
      doc.setDrawColor(178, 196, 211);
      doc.setLineWidth(0.5);
      doc.rect(margin, y, usableWidth, rowHeight, 'S');
      doc.setFont('helvetica', 'normal');
      doc.setFontSize(7.3);
      doc.setTextColor(24, 38, 52);

      wrappedCells.forEach((lines, idx) => {
        doc.text(lines, margin + idx * colWidth + 3, y + 10);
        if (idx > 0) {
          doc.line(margin + idx * colWidth, y, margin + idx * colWidth, y + rowHeight);
        }
      });
      y += rowHeight;
    });
    y += 12;
  }

  // Stamp subtle DRAFT watermark & footer "Page X of Y" across all pages
  const totalPages = doc.getNumberOfPages();
  const websiteLabel = params.sourceUrl.toLowerCase().includes('revenueharyana.gov.in')
    ? 'revenueharyana.gov.in'
    : 'jamabandi.nic.in';

  for (let p = 1; p <= totalPages; p++) {
    doc.setPage(p);
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(72);
    doc.setTextColor(225, 234, 241);
    doc.text('DRAFT', pageWidth / 2, pageHeight / 2 + 12, { align: 'center', angle: 24 });

    const fy = pageHeight - 32;
    doc.setDrawColor(122, 150, 174);
    doc.setLineWidth(0.6);
    doc.line(margin, fy, margin + usableWidth, fy);
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(6.8);
    doc.setTextColor(58, 75, 92);
    doc.text(`Generated On: ${stampTs}`, margin, fy + 10);
    doc.text('Generated By: Jamabandi Utility (Informational)', pageWidth / 2, fy + 10, { align: 'center' });
    doc.text(`Website: ${websiteLabel}    Page ${p} of ${totalPages}`, margin + usableWidth, fy + 10, {
      align: 'right',
    });
    doc.setFontSize(6.4);
    doc.setTextColor(198, 40, 40);
    doc.text(
      'Note: Informational copy only based on portal records; not a certified copy and not valid for legal use.',
      margin,
      fy + 19
    );
    if (hasDevanagariWarning) {
      doc.setTextColor(156, 101, 20);
      doc.text(
        'Font notice: Browser PDF Helvetica supports Latin/ASCII only; use Official Web Portal Print-to-PDF or Android app PDF for full Hindi script.',
        margin,
        fy + 27
      );
    }
  }

  const dataUrl = doc.output('datauristring');
  const approxBytes = Math.round((dataUrl.length * 3) / 4);
  return { dataUrl, sizeBytes: approxBytes, hasDevanagariWarning };
}

function dataUrlToBlob(dataUrl: string): Blob | null {
  try {
    const commaIdx = dataUrl.indexOf(',');
    if (commaIdx < 0) return null;
    const header = dataUrl.slice(0, commaIdx);
    const body = dataUrl.slice(commaIdx + 1);
    const mimeMatch = header.match(/^data:([^;,]+)/i);
    const mimeType = mimeMatch?.[1] || 'application/pdf';
    if (/;base64/i.test(header)) {
      const binary = atob(body);
      const bytes = new Uint8Array(binary.length);
      for (let i = 0; i < binary.length; i += 1) {
        bytes[i] = binary.charCodeAt(i);
      }
      return new Blob([bytes], { type: mimeType });
    }
    return new Blob([decodeURIComponent(body)], { type: mimeType });
  } catch {
    return null;
  }
}

export function downloadDataUrlAsPdf(dataUrl: string, filenameBase: string): boolean {
  try {
    const safeName = `${filenameBase.replace(/[^a-zA-Z0-9_-]+/g, '_').slice(0, 60) || 'jamabandi_record'}.pdf`;
    const blob = dataUrlToBlob(dataUrl);
    const link = document.createElement('a');
    if (blob && typeof URL !== 'undefined' && typeof URL.createObjectURL === 'function') {
      const objectUrl = URL.createObjectURL(blob);
      link.href = objectUrl;
      link.download = safeName;
      link.rel = 'noopener';
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      setTimeout(() => {
        try {
          URL.revokeObjectURL(objectUrl);
        } catch {
          // ignore revoke failures
        }
      }, 15_000);
      return true;
    }
    link.href = dataUrl;
    link.download = safeName;
    link.rel = 'noopener';
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    return true;
  } catch {
    return false;
  }
}
