import type { RecordType, SavedRecord } from '../shared/types.ts';

export type VaultSortOption = 'newest' | 'oldest' | 'title_asc' | 'size_desc';

export interface VaultFilterOptions {
  query?: string;
  recordType?: RecordType | null;
  folder?: string | null;
  favoritesOnly?: boolean;
  includeTrash?: boolean;
  trashOnly?: boolean;
  sortBy?: VaultSortOption;
}

export interface VaultStorageAudit {
  missingRecords: SavedRecord[];
  orphanFileKeys: string[];
  totalReferencedBytes: number;
  totalOrphanBytes: number;
}

export interface VaultBackupRecordMeta {
  id: string;
  title: string;
  recordType: RecordType;
  district: string;
  tehsil: string;
  village: string;
  khewatNumber: string;
  khasraNumber: string;
  ownerName: string;
  folder: string;
  isFavorite: boolean;
  tags: string[];
  notes?: string;
  sourceUrl: string;
  fileSizeBytes: number;
  savedAtMillis: number;
  updatedAtMillis: number;
  trashedAtMillis: number | null;
}

export interface VaultBackupManifest {
  schemaVersion: 1;
  format: 'jamabandi_vault_metadata_backup_v1';
  exportedAtIso: string;
  includesNotes: boolean;
  includesDocumentBytes: false;
  records: VaultBackupRecordMeta[];
}

const VALID_RECORD_TYPES = new Set<RecordType>(['NAKAL', 'MUTATION', 'MAP', 'DEED', 'OTHER']);
const MAX_IMPORT_BACKUP_BYTES = 5 * 1024 * 1024;

export function sanitizeVaultFilename(rawName: string, extension = 'pdf'): string {
  const safeExt = extension.toLowerCase().replace(/[^a-z0-9]/g, '') || 'pdf';
  // Strip any path separators or traversal segments before sanitizing.
  const leaf = rawName.replaceAll('\\', '/').split('/').pop() ?? '';
  const withoutExt = leaf.replace(/\.[a-z0-9]{1,8}$/i, '');
  const cleaned = withoutExt
    .replace(/\.\.+/g, '_')
    .replace(/[^a-zA-Z0-9._-]+/g, '_')
    .replace(/^[._-]+|[._-]+$/g, '')
    .slice(0, 64);
  return `${cleaned || 'jamabandi_record'}.${safeExt}`;
}

export function resolveUniqueVaultFilename(existingNames: Iterable<string>, desiredName: string, extension = 'pdf'): string {
  const normalizedExisting = new Set(Array.from(existingNames, (n) => n.toLowerCase()));
  const baseFile = sanitizeVaultFilename(desiredName, extension);
  if (!normalizedExisting.has(baseFile.toLowerCase())) {
    return baseFile;
  }
  const dotIdx = baseFile.lastIndexOf('.');
  const stem = dotIdx > 0 ? baseFile.slice(0, dotIdx) : baseFile;
  const ext = dotIdx > 0 ? baseFile.slice(dotIdx) : '';
  for (let i = 1; i <= 9999; i += 1) {
    const candidate = `${stem}_${i}${ext}`;
    if (!normalizedExisting.has(candidate.toLowerCase())) {
      return candidate;
    }
  }
  return `${stem}_${Date.now()}${ext}`;
}

export function filterAndSortVaultRecords(records: SavedRecord[], options: VaultFilterOptions = {}): SavedRecord[] {
  const q = (options.query ?? '').trim().toLowerCase();
  const sortBy = options.sortBy ?? 'newest';

  const filtered = records.filter((rec) => {
    const isTrashed = rec.trashedAtMillis != null;
    if (options.trashOnly) {
      if (!isTrashed) return false;
    } else if (!options.includeTrash && isTrashed) {
      return false;
    }

    if (options.recordType && rec.recordType !== options.recordType) return false;
    if (options.favoritesOnly && !rec.isFavorite) return false;
    if (options.folder && (rec.folder ?? 'General').toLowerCase() !== options.folder.toLowerCase()) {
      return false;
    }

    if (q) {
      const hay = [
        rec.title,
        rec.district,
        rec.tehsil,
        rec.village,
        rec.khewatNumber,
        rec.khasraNumber,
        rec.ownerName,
        rec.folder ?? 'General',
        rec.notes ?? '',
        ...(rec.tags ?? []),
      ]
        .join(' ')
        .toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });

  return [...filtered].sort((a, b) => {
    switch (sortBy) {
      case 'oldest':
        return a.savedAtMillis - b.savedAtMillis;
      case 'title_asc':
        return a.title.localeCompare(b.title);
      case 'size_desc':
        return b.fileSizeBytes - a.fileSizeBytes;
      case 'newest':
      default:
        return b.savedAtMillis - a.savedAtMillis;
    }
  });
}

export function renameVaultRecord(records: SavedRecord[], id: string, newTitle: string, now = Date.now()): SavedRecord[] {
  const trimmed = newTitle.trim();
  if (!trimmed) throw new Error('Title cannot be empty.');
  return records.map((rec) =>
    rec.id === id ? { ...rec, title: trimmed.slice(0, 120), updatedAtMillis: now } : rec,
  );
}

export function moveVaultRecords(records: SavedRecord[], ids: Iterable<string>, targetFolder: string, now = Date.now()): SavedRecord[] {
  const idSet = new Set(ids);
  const safeFolder = targetFolder.trim().replace(/[\\/]+/g, ' ').slice(0, 48) || 'General';
  return records.map((rec) =>
    idSet.has(rec.id) ? { ...rec, folder: safeFolder, updatedAtMillis: now } : rec,
  );
}

export function toggleVaultFavorite(records: SavedRecord[], id: string, now = Date.now()): SavedRecord[] {
  return records.map((rec) =>
    rec.id === id ? { ...rec, isFavorite: !rec.isFavorite, updatedAtMillis: now } : rec,
  );
}

export function updateVaultNotesAndTags(
  records: SavedRecord[],
  id: string,
  notes: string,
  tagsInput: string[],
  now = Date.now(),
): SavedRecord[] {
  const cleanTags = Array.from(
    new Set(
      tagsInput
        .map((t) => t.trim())
        .filter((t) => t.length > 0)
        .map((t) => t.slice(0, 32)),
    ),
  ).slice(0, 20);
  return records.map((rec) =>
    rec.id === id
      ? {
          ...rec,
          notes: notes.trim().slice(0, 2000),
          tags: cleanTags,
          updatedAtMillis: now,
        }
      : rec,
  );
}

export function trashVaultRecords(records: SavedRecord[], ids: Iterable<string>, now = Date.now()): SavedRecord[] {
  const idSet = new Set(ids);
  return records.map((rec) =>
    idSet.has(rec.id) ? { ...rec, trashedAtMillis: now, updatedAtMillis: now } : rec,
  );
}

export function restoreVaultRecords(records: SavedRecord[], ids: Iterable<string>, now = Date.now()): SavedRecord[] {
  const idSet = new Set(ids);
  return records.map((rec) =>
    idSet.has(rec.id) ? { ...rec, trashedAtMillis: null, updatedAtMillis: now } : rec,
  );
}

export function permanentlyDeleteVaultRecords(
  records: SavedRecord[],
  ids: Iterable<string>,
): { remainingRecords: SavedRecord[]; deletableFileKeys: string[] } {
  const idSet = new Set(ids);
  const removed = records.filter((r) => idSet.has(r.id));
  const remainingRecords = records.filter((r) => !idSet.has(r.id));

  const stillReferencedKeys = new Set(
    remainingRecords.map((r) => r.fileKey).filter((k): k is string => Boolean(k)),
  );
  const deletableFileKeys = Array.from(
    new Set(
      removed
        .map((r) => r.fileKey)
        .filter((k): k is string => Boolean(k))
        .filter((k) => !stillReferencedKeys.has(k)),
    ),
  );
  return { remainingRecords, deletableFileKeys };
}

export function auditVaultStorage(
  records: SavedRecord[],
  storedFiles: Record<string, number>,
): VaultStorageAudit {
  const referencedKeys = new Set<string>();
  const missingRecords: SavedRecord[] = [];
  let totalReferencedBytes = 0;

  for (const rec of records) {
    const key = rec.fileKey;
    if (!key) continue;
    const firstReference = !referencedKeys.has(key);
    referencedKeys.add(key);
    const actualSize = storedFiles[key];
    if (typeof actualSize !== 'number') {
      missingRecords.push(rec);
    } else if (firstReference) {
      totalReferencedBytes += actualSize;
    }
  }

  const orphanFileKeys: string[] = [];
  let totalOrphanBytes = 0;
  for (const [key, size] of Object.entries(storedFiles)) {
    if (!referencedKeys.has(key)) {
      orphanFileKeys.push(key);
      totalOrphanBytes += Math.max(0, size);
    }
  }

  return { missingRecords, orphanFileKeys, totalReferencedBytes, totalOrphanBytes };
}

/**
 * Exports metadata only by default. Raw document bytes and encryption keys are
 * never placed inside the backup manifest, and personal notes require explicit opt-in.
 */
export function buildVaultBackupManifest(
  records: SavedRecord[],
  options: { includeNotes?: boolean; includeTrashed?: boolean; now?: number } = {},
): VaultBackupManifest {
  const includeNotes = options.includeNotes === true;
  const includeTrashed = options.includeTrashed === true;
  const eligible = includeTrashed ? records : records.filter((r) => r.trashedAtMillis == null);

  return {
    schemaVersion: 1,
    format: 'jamabandi_vault_metadata_backup_v1',
    exportedAtIso: new Date(options.now ?? Date.now()).toISOString(),
    includesNotes: includeNotes,
    includesDocumentBytes: false,
    records: eligible.map((rec) => {
      const base: VaultBackupRecordMeta = {
        id: rec.id,
        title: rec.title,
        recordType: VALID_RECORD_TYPES.has(rec.recordType) ? rec.recordType : 'OTHER',
        district: rec.district ?? '',
        tehsil: rec.tehsil ?? '',
        village: rec.village ?? '',
        khewatNumber: rec.khewatNumber ?? '',
        khasraNumber: rec.khasraNumber ?? '',
        ownerName: rec.ownerName ?? '',
        folder: rec.folder ?? 'General',
        isFavorite: Boolean(rec.isFavorite),
        tags: Array.isArray(rec.tags) ? rec.tags.map(String) : [],
        sourceUrl: rec.sourceUrl ?? '',
        fileSizeBytes: Math.max(0, Number.isFinite(rec.fileSizeBytes) ? rec.fileSizeBytes : 0),
        savedAtMillis: Number.isFinite(rec.savedAtMillis) ? rec.savedAtMillis : 0,
        updatedAtMillis: Number.isFinite(rec.updatedAtMillis) ? rec.updatedAtMillis! : rec.savedAtMillis,
        trashedAtMillis: rec.trashedAtMillis ?? null,
      };
      if (includeNotes && rec.notes) {
        base.notes = rec.notes;
      }
      return base;
    }),
  };
}

export function validateVaultBackupManifestJson(rawJson: string): {
  valid: boolean;
  manifest?: VaultBackupManifest;
  error?: string;
} {
  if (!rawJson || !rawJson.trim()) {
    return { valid: false, error: 'Backup file is empty.' };
  }
  if (rawJson.length > MAX_IMPORT_BACKUP_BYTES) {
    return { valid: false, error: 'Backup manifest exceeds the 5 MB safety limit.' };
  }
  let parsed: unknown;
  try {
    parsed = JSON.parse(rawJson);
  } catch {
    return { valid: false, error: 'Backup file is not valid JSON.' };
  }
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
    return { valid: false, error: 'Invalid backup envelope structure.' };
  }
  const obj = parsed as Record<string, unknown>;
  if (obj.schemaVersion !== 1 || obj.format !== 'jamabandi_vault_metadata_backup_v1') {
    return { valid: false, error: 'Unsupported backup schema version or format.' };
  }
  if (obj.includesDocumentBytes !== false) {
    return { valid: false, error: 'Backup manifest violates metadata-only safety policy.' };
  }
  if (!Array.isArray(obj.records)) {
    return { valid: false, error: 'Backup manifest records list is missing.' };
  }
  if (
    'encryptionKey' in obj ||
    'privateKey' in obj ||
    'sessionToken' in obj ||
    'apiKey' in obj ||
    'secret' in obj ||
    'password' in obj ||
    Object.prototype.hasOwnProperty.call(obj, '__proto__') ||
    Object.prototype.hasOwnProperty.call(obj, 'constructor') ||
    Object.prototype.hasOwnProperty.call(obj, 'prototype')
  ) {
    return { valid: false, error: 'Backup must never embed encryption keys, tokens, or unsafe properties.' };
  }
  const hasForbiddenNestedKey = (val: unknown, depth = 0): boolean => {
    if (depth > 8 || !val || typeof val !== 'object') return false;
    if (Array.isArray(val)) return val.some((item) => hasForbiddenNestedKey(item, depth + 1));
    for (const [k, v] of Object.entries(val as Record<string, unknown>)) {
      if (
        k === '__proto__' ||
        k === 'constructor' ||
        k === 'prototype' ||
        /(encryption[_-]?key|private[_-]?key|session[_-]?token|api[_-]?key|password|secret)/i.test(k)
      ) {
        return true;
      }
      if (hasForbiddenNestedKey(v, depth + 1)) return true;
    }
    return false;
  };
  if (hasForbiddenNestedKey(obj.records)) {
    return { valid: false, error: 'Backup record contains forbidden secret or unsafe keys.' };
  }

  for (let i = 0; i < obj.records.length; i += 1) {
    const item = obj.records[i];
    if (!item || typeof item !== 'object' || Array.isArray(item)) {
      return { valid: false, error: `Invalid record entry at index ${i}.` };
    }
    const r = item as Record<string, unknown>;
    if (typeof r.id !== 'string' || !r.id.trim()) {
      return { valid: false, error: `Record at index ${i} is missing a valid id.` };
    }
    if (typeof r.title !== 'string' || !r.title.trim()) {
      return { valid: false, error: `Record at index ${i} is missing a valid title.` };
    }
    if (typeof r.recordType !== 'string' || !VALID_RECORD_TYPES.has(r.recordType as RecordType)) {
      return { valid: false, error: `Record at index ${i} has an invalid recordType.` };
    }
    if (typeof r.fileSizeBytes !== 'number' || !Number.isFinite(r.fileSizeBytes) || r.fileSizeBytes < 0) {
      return { valid: false, error: `Record at index ${i} has an invalid fileSizeBytes value.` };
    }
    if (typeof r.sourceUrl === 'string' && r.sourceUrl.trim() && !/^https:\/\//i.test(r.sourceUrl.trim())) {
      return { valid: false, error: `Record at index ${i} contains a non-HTTPS sourceUrl.` };
    }
  }

  return { valid: true, manifest: obj as unknown as VaultBackupManifest };
}
