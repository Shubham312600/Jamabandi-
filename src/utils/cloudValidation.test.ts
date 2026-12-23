import test from 'node:test';
import assert from 'node:assert/strict';
import {
  CLOUD_ID_PATTERN,
  CLOUD_LIMITS,
  mergeCloudAndLocalRecords,
  sanitizeCloudId,
  sanitizeHttpsUrl,
  sanitizePickedDriveFileForCloud,
  sanitizePlotPresetForCloud,
  sanitizePreferencesForCloud,
  sanitizeRecordMetaForCloud,
} from './cloudValidation';
import type { SavedRecord } from '../shared/types';

test('sanitizeCloudId strips invalid characters and clamps length', () => {
  const dirty = 'rec$123/../../' + 'a'.repeat(200);
  const cleaned = sanitizeCloudId(dirty, 'rec');
  assert.ok(cleaned.length <= CLOUD_LIMITS.ID_MAX);
  assert.match(cleaned, CLOUD_ID_PATTERN);
  assert.ok(sanitizeCloudId('!!!', 'rec').startsWith('rec_'));
});

test('sanitizeHttpsUrl rejects javascript and http URLs', () => {
  assert.equal(sanitizeHttpsUrl('javascript:alert(1)', 500), '');
  assert.equal(sanitizeHttpsUrl('http://example.com/a', 500), '');
  assert.equal(sanitizeHttpsUrl('https://jamabandi.nic.in/nakal', 500), 'https://jamabandi.nic.in/nakal');
});

test('sanitizePreferencesForCloud enforces valid enums and timer bounds', () => {
  const out = sanitizePreferencesForCloud('uid_123', {
    language: 'hi',
    theme: 'dark',
    desktopViewport: true,
    webPortalEnabled: false,
    syncTokenTimerSeconds: 99999,
    autoFallbackSnapshot: true,
    autoQueueOnTraffic: false,
  });
  assert.equal(out.ownerId, 'uid_123');
  assert.equal(out.language, 'hi');
  assert.equal(out.theme, 'dark');
  assert.equal(out.syncTokenTimerSeconds, CLOUD_LIMITS.SYNC_TIMER_MAX);
});

test('sanitizeRecordMetaForCloud drops blobs and bounds tags and strings', () => {
  const rec: SavedRecord = {
    id: 'rec$1',
    title: 'T'.repeat(300),
    recordType: 'NAKAL',
    district: 'Hisar',
    tehsil: 'Hisar',
    village: 'Test',
    khewatNumber: '12',
    khasraNumber: '34/5',
    ownerName: 'Owner',
    sourceUrl: 'http://insecure.example.com',
    fileSizeBytes: -5,
    savedAtMillis: 1700000000000,
    tags: Array.from({ length: 20 }, (_, i) => `tag_${i}` + 'x'.repeat(60)),
    notes: 'N'.repeat(1500),
    pdfDataUrl: 'data:application/pdf;base64,AAAA',
  };
  const out = sanitizeRecordMetaForCloud('user_1', rec, {
    fileId: 'drv_123',
    webViewLink: 'https://drive.google.com/file/d/drv_123/view',
  });
  assert.equal('pdfDataUrl' in out, false);
  assert.equal('tables' in out, false);
  assert.match(out.id, CLOUD_ID_PATTERN);
  assert.equal(out.title.length, CLOUD_LIMITS.TITLE_MAX);
  assert.equal(out.sourceUrl, '');
  assert.equal(out.fileSizeBytes, 0);
  assert.equal(out.tags.length, CLOUD_LIMITS.TAGS_MAX_COUNT);
  assert.equal(out.tags[0].length, CLOUD_LIMITS.TAG_MAX_LEN);
  assert.equal(out.notes?.length, CLOUD_LIMITS.NOTES_MAX);
  assert.equal(out.driveFileId, 'drv_123');
});

test('sanitizePlotPresetForCloud enforces field limits', () => {
  const out = sanitizePlotPresetForCloud('user_1', {
    id: 'preset/1',
    label: 'L'.repeat(200),
    district: 'Gurugram',
    tehsil: 'Sohna',
    village: 'Bhondsi',
    khewatNumber: '1',
    khasraNumber: '2',
    ownerName: 'Farmer',
    createdAtMillis: 1700000000000,
  });
  assert.match(out.id, CLOUD_ID_PATTERN);
  assert.equal(out.label.length, CLOUD_LIMITS.LABEL_MAX);
});

test('sanitizePickedDriveFileForCloud enforces https URL and bounds', () => {
  const out = sanitizePickedDriveFileForCloud('user_1', {
    id: 'file:abc',
    name: 'N'.repeat(300),
    mimeType: 'application/pdf',
    url: 'https://drive.google.com/file/d/abc/view',
    sizeBytes: 2048,
    pickedAtMillis: 1700000000000,
  });
  assert.match(out.id, CLOUD_ID_PATTERN);
  assert.equal(out.name.length, CLOUD_LIMITS.DRIVE_NAME_MAX);
  assert.equal(out.url, 'https://drive.google.com/file/d/abc/view');
});

test('mergeCloudAndLocalRecords preserves local offline pdfDataUrl while merging newer cloud metadata', () => {
  const local: SavedRecord[] = [
    {
      id: 'r1',
      title: 'Old Title',
      recordType: 'NAKAL',
      district: 'Hisar',
      tehsil: 'Hisar',
      village: 'V',
      khewatNumber: '1',
      khasraNumber: '2',
      ownerName: 'A',
      sourceUrl: 'https://jamabandi.nic.in',
      fileSizeBytes: 100,
      savedAtMillis: 100,
      updatedAtMillis: 100,
      pdfDataUrl: 'data:application/pdf;base64,LOCAL',
    },
  ];
  const cloud: SavedRecord[] = [
    {
      id: 'r1',
      title: 'Updated Cloud Title',
      recordType: 'NAKAL',
      district: 'Hisar',
      tehsil: 'Hisar',
      village: 'V',
      khewatNumber: '1',
      khasraNumber: '2',
      ownerName: 'A',
      sourceUrl: 'https://jamabandi.nic.in',
      fileSizeBytes: 100,
      savedAtMillis: 200,
      updatedAtMillis: 200,
    },
  ];
  const merged = mergeCloudAndLocalRecords(local, cloud);
  assert.equal(merged.length, 1);
  assert.equal(merged[0].title, 'Updated Cloud Title');
  assert.equal(merged[0].pdfDataUrl, 'data:application/pdf;base64,LOCAL');
});
