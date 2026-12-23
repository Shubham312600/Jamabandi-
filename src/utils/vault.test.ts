import test from 'node:test';
import assert from 'node:assert/strict';
import type { SavedRecord } from '../shared/types.ts';
import {
  auditVaultStorage,
  buildVaultBackupManifest,
  filterAndSortVaultRecords,
  moveVaultRecords,
  permanentlyDeleteVaultRecords,
  renameVaultRecord,
  resolveUniqueVaultFilename,
  restoreVaultRecords,
  sanitizeVaultFilename,
  toggleVaultFavorite,
  trashVaultRecords,
  updateVaultNotesAndTags,
  validateVaultBackupManifestJson,
} from './vault.ts';

function sampleRecords(): SavedRecord[] {
  return [
    {
      id: 'rec_1',
      title: 'Sample Nakal Alpha',
      recordType: 'NAKAL',
      district: 'Sample District',
      tehsil: 'Sample Tehsil',
      village: 'Alpha',
      khewatNumber: '101',
      khasraNumber: '0//12',
      ownerName: 'Synthetic Owner A',
      sourceUrl: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
      fileSizeBytes: 24_000,
      savedAtMillis: 1_700_000_000_000,
      folder: 'General',
      isFavorite: false,
      notes: 'Private note alpha',
      tags: ['alpha', '2026'],
      fileKey: 'alpha_nakal.pdf',
    },
    {
      id: 'rec_2',
      title: 'Sample Mutation Beta',
      recordType: 'MUTATION',
      district: 'Sample District',
      tehsil: 'Sample Tehsil',
      village: 'Beta',
      khewatNumber: '202',
      khasraNumber: '5//8',
      ownerName: 'Synthetic Owner B',
      sourceUrl: 'https://jamabandi.nic.in/land%20records/MutationStatus',
      fileSizeBytes: 48_000,
      savedAtMillis: 1_700_000_100_000,
      folder: 'Pending',
      isFavorite: true,
      notes: '',
      tags: ['mutation'],
      fileKey: 'shared_copy.pdf',
    },
    {
      id: 'rec_3',
      title: 'Duplicate Reference Copy',
      recordType: 'MUTATION',
      district: 'Sample District',
      tehsil: 'Sample Tehsil',
      village: 'Beta',
      khewatNumber: '202',
      khasraNumber: '5//8',
      ownerName: 'Synthetic Owner B',
      sourceUrl: 'https://jamabandi.nic.in/land%20records/MutationStatus',
      fileSizeBytes: 48_000,
      savedAtMillis: 1_700_000_200_000,
      folder: 'Pending',
      isFavorite: false,
      tags: [],
      fileKey: 'shared_copy.pdf',
    },
  ];
}

test('sanitizeVaultFilename prevents path traversal and resolveUniqueVaultFilename avoids silent overwrite', () => {
  assert.equal(sanitizeVaultFilename('../../etc/passwd.pdf'), 'passwd.pdf');
  assert.equal(sanitizeVaultFilename('..\\..\\secret\\nakal..copy.pdf'), 'nakal_copy.pdf');
  assert.equal(sanitizeVaultFilename('///', 'pdf'), 'jamabandi_record.pdf');

  const existing = ['nakal_alpha.pdf', 'nakal_alpha_1.pdf'];
  assert.equal(resolveUniqueVaultFilename(existing, 'nakal_alpha.pdf'), 'nakal_alpha_2.pdf');
  assert.equal(resolveUniqueVaultFilename(existing, 'NAKAL_ALPHA.PDF'), 'NAKAL_ALPHA_2.pdf');
  assert.equal(resolveUniqueVaultFilename(existing, 'fresh_copy.pdf'), 'fresh_copy.pdf');
});

test('rename, move, favorite, notes/tags, trash, restore, search, filter, and sort all work cleanly', () => {
  let recs = sampleRecords();

  recs = renameVaultRecord(recs, 'rec_1', 'Renamed Nakal Alpha', 1_800_000_000_000);
  assert.equal(recs.find((r) => r.id === 'rec_1')?.title, 'Renamed Nakal Alpha');
  assert.throws(() => renameVaultRecord(recs, 'rec_1', '   '), /cannot be empty/i);

  recs = moveVaultRecords(recs, ['rec_1', 'rec_2'], 'Family/Plots');
  assert.equal(recs.find((r) => r.id === 'rec_1')?.folder, 'Family Plots');
  assert.equal(recs.find((r) => r.id === 'rec_2')?.folder, 'Family Plots');

  recs = toggleVaultFavorite(recs, 'rec_1');
  assert.equal(recs.find((r) => r.id === 'rec_1')?.isFavorite, true);

  recs = updateVaultNotesAndTags(recs, 'rec_1', 'Updated note', ['  khewat101 ', 'khewat101', 'sale']);
  assert.equal(recs.find((r) => r.id === 'rec_1')?.notes, 'Updated note');
  assert.deepEqual(recs.find((r) => r.id === 'rec_1')?.tags, ['khewat101', 'sale']);

  const favOnly = filterAndSortVaultRecords(recs, { favoritesOnly: true, sortBy: 'size_desc' });
  assert.deepEqual(favOnly.map((r) => r.id), ['rec_2', 'rec_1']);

  const tagSearch = filterAndSortVaultRecords(recs, { query: 'khewat101' });
  assert.deepEqual(tagSearch.map((r) => r.id), ['rec_1']);

  recs = trashVaultRecords(recs, ['rec_1']);
  assert.equal(filterAndSortVaultRecords(recs).some((r) => r.id === 'rec_1'), false);
  assert.deepEqual(filterAndSortVaultRecords(recs, { trashOnly: true }).map((r) => r.id), ['rec_1']);

  recs = restoreVaultRecords(recs, ['rec_1']);
  assert.equal(filterAndSortVaultRecords(recs).some((r) => r.id === 'rec_1'), true);
});

test('permanentlyDeleteVaultRecords never marks a file deletable while referenced elsewhere', () => {
  const recs = sampleRecords();

  // Delete rec_2 only: rec_3 still references shared_copy.pdf
  const afterOne = permanentlyDeleteVaultRecords(recs, ['rec_2']);
  assert.equal(afterOne.remainingRecords.length, 2);
  assert.deepEqual(afterOne.deletableFileKeys, []);

  // Delete rec_3 as well: now shared_copy.pdf is unreferenced and safe to delete
  const afterBoth = permanentlyDeleteVaultRecords(afterOne.remainingRecords, ['rec_3']);
  assert.deepEqual(afterBoth.deletableFileKeys, ['shared_copy.pdf']);
});

test('auditVaultStorage accurately identifies missing files and orphan files', () => {
  const recs = sampleRecords();
  const storedFiles: Record<string, number> = {
    'shared_copy.pdf': 48_000,
    'orphan_leftover.pdf': 12_500,
  };
  const audit = auditVaultStorage(recs, storedFiles);
  assert.deepEqual(audit.missingRecords.map((r) => r.id), ['rec_1']);
  assert.deepEqual(audit.orphanFileKeys, ['orphan_leftover.pdf']);
  assert.equal(audit.totalOrphanBytes, 12_500);
  assert.equal(audit.totalReferencedBytes, 48_000);
});

test('backup manifest excludes notes and document bytes by default and validates restore strictly', () => {
  const recs = sampleRecords();
  const defaultManifest = buildVaultBackupManifest(recs, { now: 1_800_000_000_000 });
  assert.equal(defaultManifest.includesDocumentBytes, false);
  assert.equal(defaultManifest.includesNotes, false);
  assert.equal(defaultManifest.records[0].notes, undefined);

  const validCheck = validateVaultBackupManifestJson(JSON.stringify(defaultManifest));
  assert.equal(validCheck.valid, true);

  const withNotes = buildVaultBackupManifest(recs, { includeNotes: true });
  assert.equal(withNotes.includesNotes, true);
  assert.equal(withNotes.records[0].notes, 'Private note alpha');

  assert.equal(validateVaultBackupManifestJson('').valid, false);
  assert.equal(validateVaultBackupManifestJson('{not json').valid, false);
  assert.equal(
    validateVaultBackupManifestJson(JSON.stringify({ ...defaultManifest, schemaVersion: 99 })).valid,
    false,
  );
  assert.equal(
    validateVaultBackupManifestJson(JSON.stringify({ ...defaultManifest, encryptionKey: 'secret' })).valid,
    false,
  );
  assert.equal(
    validateVaultBackupManifestJson(
      JSON.stringify({
        ...defaultManifest,
        records: [{ ...defaultManifest.records[0], sourceUrl: 'http://insecure.example/x' }],
      }),
    ).valid,
    false,
  );
});
