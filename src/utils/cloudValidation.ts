import type { PlotPreset, RecordType, SavedRecord } from '../shared/types.ts';
import type { AppPreferences } from './storage.ts';

/** Verbatim synced with firebase-blueprint.json and firestore.rules */
export const CLOUD_ID_PATTERN = /^[a-zA-Z0-9_-]+$/;

export const CLOUD_LIMITS = {
  ID_MAX: 128,
  TITLE_MAX: 200,
  LABEL_MAX: 120,
  DISTRICT_MAX: 100,
  TEHSIL_MAX: 100,
  VILLAGE_MAX: 120,
  KHEWAT_MAX: 64,
  KHASRA_MAX: 64,
  OWNER_NAME_MAX: 200,
  SOURCE_URL_MAX: 500,
  FOLDER_MAX: 80,
  NOTES_MAX: 1000,
  TAG_MAX_LEN: 40,
  TAGS_MAX_COUNT: 10,
  DRIVE_NAME_MAX: 255,
  DRIVE_MIME_MAX: 150,
  DRIVE_URL_MAX: 600,
  FILE_SIZE_MAX: 100_000_000,
  DRIVE_SIZE_MAX: 10_000_000_000,
  SYNC_TIMER_MAX: 3600,
} as const;

export const ALLOWED_RECORD_TYPES: ReadonlyArray<RecordType> = [
  'NAKAL',
  'MUTATION',
  'MAP',
  'DEED',
  'OTHER',
];

export interface PickedDriveFile {
  id: string;
  name: string;
  mimeType: string;
  url: string;
  sizeBytes?: number | null;
  pickedAtMillis: number;
}

export function sanitizeCloudId(raw: string, fallbackPrefix = 'item'): string {
  const cleaned = raw
    .trim()
    .replace(/[^a-zA-Z0-9_-]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, CLOUD_LIMITS.ID_MAX);
  if (cleaned.length >= 1 && CLOUD_ID_PATTERN.test(cleaned)) {
    return cleaned;
  }
  return `${fallbackPrefix}_${Date.now()}`;
}

export function sanitizeHttpsUrl(raw: string | null | undefined, maxLen: number): string {
  if (!raw) return '';
  const trimmed = raw.trim();
  if (!trimmed.startsWith('https://')) return '';
  return trimmed.slice(0, maxLen);
}

function clampString(val: string | undefined | null, maxLen: number): string {
  return (val ?? '').trim().slice(0, maxLen);
}

function clampNumber(val: number | undefined | null, min: number, max: number, fallback = 0): number {
  if (typeof val !== 'number' || !Number.isFinite(val)) return fallback;
  return Math.min(max, Math.max(min, val));
}

export function sanitizePreferencesForCloud(ownerId: string, prefs: AppPreferences) {
  return {
    ownerId: sanitizeCloudId(ownerId, 'user'),
    language: prefs.language === 'hi' ? ('hi' as const) : ('en' as const),
    theme: prefs.theme === 'dark' ? ('dark' as const) : ('light' as const),
    desktopViewport: Boolean(prefs.desktopViewport),
    webPortalEnabled: Boolean(prefs.webPortalEnabled),
    syncTokenTimerSeconds: Math.round(
      clampNumber(prefs.syncTokenTimerSeconds, 0, CLOUD_LIMITS.SYNC_TIMER_MAX, 0),
    ),
    autoFallbackSnapshot: Boolean(prefs.autoFallbackSnapshot),
    autoQueueOnTraffic: Boolean(prefs.autoQueueOnTraffic),
  };
}

export function sanitizeRecordMetaForCloud(
  ownerId: string,
  record: SavedRecord,
  driveMeta?: { fileId?: string; webViewLink?: string },
) {
  const recordType: RecordType = ALLOWED_RECORD_TYPES.includes(record.recordType)
    ? record.recordType
    : 'OTHER';
  const tags = Array.isArray(record.tags)
    ? record.tags
        .map((t) => clampString(String(t), CLOUD_LIMITS.TAG_MAX_LEN))
        .filter((t) => t.length > 0)
        .slice(0, CLOUD_LIMITS.TAGS_MAX_COUNT)
    : [];

  const title = clampString(record.title, CLOUD_LIMITS.TITLE_MAX) || 'Jamabandi Record';

  return {
    id: sanitizeCloudId(record.id, 'rec'),
    ownerId: sanitizeCloudId(ownerId, 'user'),
    title,
    recordType,
    district: clampString(record.district, CLOUD_LIMITS.DISTRICT_MAX),
    tehsil: clampString(record.tehsil, CLOUD_LIMITS.TEHSIL_MAX),
    village: clampString(record.village, CLOUD_LIMITS.VILLAGE_MAX),
    khewatNumber: clampString(record.khewatNumber, CLOUD_LIMITS.KHEWAT_MAX),
    khasraNumber: clampString(record.khasraNumber, CLOUD_LIMITS.KHASRA_MAX),
    ownerName: clampString(record.ownerName, CLOUD_LIMITS.OWNER_NAME_MAX),
    sourceUrl: sanitizeHttpsUrl(record.sourceUrl, CLOUD_LIMITS.SOURCE_URL_MAX),
    fileSizeBytes: clampNumber(record.fileSizeBytes, 0, CLOUD_LIMITS.FILE_SIZE_MAX, 0),
    savedAtMillis: clampNumber(record.savedAtMillis, 0, 9_999_999_999_999, Date.now()),
    folder: clampString(record.folder, CLOUD_LIMITS.FOLDER_MAX) || null,
    isFavorite: Boolean(record.isFavorite),
    notes: clampString(record.notes, CLOUD_LIMITS.NOTES_MAX) || null,
    tags,
    trashedAtMillis:
      typeof record.trashedAtMillis === 'number' && Number.isFinite(record.trashedAtMillis)
        ? clampNumber(record.trashedAtMillis, 0, 9_999_999_999_999, 0)
        : null,
    driveFileId: driveMeta?.fileId ? clampString(driveMeta.fileId, CLOUD_LIMITS.ID_MAX) : null,
    driveWebViewLink: driveMeta?.webViewLink
      ? sanitizeHttpsUrl(driveMeta.webViewLink, CLOUD_LIMITS.SOURCE_URL_MAX) || null
      : null,
  };
}

export function sanitizePlotPresetForCloud(ownerId: string, preset: PlotPreset) {
  return {
    id: sanitizeCloudId(preset.id, 'preset'),
    ownerId: sanitizeCloudId(ownerId, 'user'),
    label: clampString(preset.label, CLOUD_LIMITS.LABEL_MAX) || 'Saved Plot',
    district: clampString(preset.district, CLOUD_LIMITS.DISTRICT_MAX),
    tehsil: clampString(preset.tehsil, CLOUD_LIMITS.TEHSIL_MAX),
    village: clampString(preset.village, CLOUD_LIMITS.VILLAGE_MAX),
    khewatNumber: clampString(preset.khewatNumber, CLOUD_LIMITS.KHEWAT_MAX),
    khasraNumber: clampString(preset.khasraNumber, CLOUD_LIMITS.KHASRA_MAX),
    ownerName: clampString(preset.ownerName, CLOUD_LIMITS.OWNER_NAME_MAX),
    createdAtMillis: clampNumber(preset.createdAtMillis, 0, 9_999_999_999_999, Date.now()),
  };
}

export function sanitizePickedDriveFileForCloud(ownerId: string, file: PickedDriveFile) {
  return {
    id: sanitizeCloudId(file.id, 'drv'),
    ownerId: sanitizeCloudId(ownerId, 'user'),
    name: clampString(file.name, CLOUD_LIMITS.DRIVE_NAME_MAX) || 'Drive File',
    mimeType: clampString(file.mimeType, CLOUD_LIMITS.DRIVE_MIME_MAX) || 'application/octet-stream',
    url: sanitizeHttpsUrl(file.url, CLOUD_LIMITS.DRIVE_URL_MAX),
    sizeBytes:
      typeof file.sizeBytes === 'number' && Number.isFinite(file.sizeBytes)
        ? clampNumber(file.sizeBytes, 0, CLOUD_LIMITS.DRIVE_SIZE_MAX, 0)
        : null,
    pickedAtMillis: clampNumber(file.pickedAtMillis, 0, 9_999_999_999_999, Date.now()),
  };
}

export function mergeCloudAndLocalRecords(
  localRecords: SavedRecord[],
  cloudRecords: SavedRecord[],
): SavedRecord[] {
  const byId = new Map<string, SavedRecord>();
  for (const r of localRecords) {
    byId.set(r.id, r);
  }
  for (const c of cloudRecords) {
    const existing = byId.get(c.id);
    if (!existing) {
      byId.set(c.id, c);
      continue;
    }
    // Preserve local rich offline payload (tables/pdfDataUrl) while taking newer metadata
    const localUpdated = existing.updatedAtMillis ?? existing.savedAtMillis ?? 0;
    const cloudUpdated = c.updatedAtMillis ?? c.savedAtMillis ?? 0;
    if (cloudUpdated >= localUpdated) {
      byId.set(c.id, {
        ...existing,
        ...c,
        tables: existing.tables ?? c.tables,
        pdfDataUrl: existing.pdfDataUrl ?? c.pdfDataUrl,
      });
    }
  }
  return Array.from(byId.values()).sort((a, b) => (b.savedAtMillis ?? 0) - (a.savedAtMillis ?? 0));
}
