# JAMABANDI — Part 4: Advanced Vault & PDF Management Report

- **Date:** 2026-12-23
- **Application:** Jamabandi Haryana (`com.aistudio.jamabandiharyana.mvrkpx`)
- **Repository:** `https://github.com/Shubham312600/Jamabandi-`
- **Version:** `v1.1.42` (`versionCode = 44`, bumped from `1.1.41` / `versionCode = 43`)

> **Truthfulness Statement:** All web TypeScript logic tests, TypeScript compilation, ESLint, Vite build, and static Kotlin delimiter validation are executed in this environment. Android Room runtime migrations, `PdfRenderer`, `FileProvider` intent grants, and Gradle compilation/tests cannot execute here because no `.git/`, JDK, Gradle, or Android SDK is installed.

---

## 1. Existing Architecture & Findings

| Component | Path | Finding Before Part 4 | Action Taken |
|---|---|---|---|
| **Backup Rules** | `app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml` | Both files were default empty templates while `AndroidManifest.xml` had `android:allowBackup="true"`, allowing saved land records and Room DB to be included in cloud backups silently. | Explicitly excluded `records/`, `jamabandi_vault.db` (`-wal`, `-shm`), and `app_webview/` from legacy Auto Backup, Android 12+ cloud backup, and device-to-device transfer. |
| **Room Schema & DAO** | `SavedRecordEntity.kt`, `JamabandiDatabase.kt`, `JamabandiDao.kt` | DB `version = 2` lacked folder, favorites, notes, tags, recycle-bin (`trashedAtMillis`), and `updatedAtMillis` columns; lacked reference-count queries. | Upgraded to `version = 3` with `MIGRATION_2_3` preserving all existing records. Added active/trash observers, rename, move, favorite, notes/tags, bulk trash/restore/delete, and `countReferencesToFile()` queries. |
| **Repository Lifecycle** | `JamabandiRepository.kt` | `deleteRecord()` deleted physical files unconditionally even if another record referenced the same path; no orphan/missing file audit existed. | Added reference-counted deletion inside canonical `records/` dir, rename/move/favorite/notes/tags/trash/restore/bulk methods, `auditVaultStorage()`, and `removeOrphanFiles()`. |
| **PDF Capture & FileProvider** | `PortalPdfEngine.kt`, `file_paths.xml` | `captureWebViewToPdf()` silently clamped output to `viewWidth * 18` height and `20` pages; `downloadPortalFile()` had no size cap, disk space check, or partial-file cleanup; `shareSavedFile()`/`printSavedPdf()` lacked canonical containment checks and boolean failure returns. | Added `WebViewPdfCaptureResult` + `captureWebViewToPdfDetailed()` exposing truncation metadata, `safeResolveRecordFile()` canonical path check, `generateUniqueRecordFile()`, `50 MB` download cap + `usableSpace` check + partial-file cleanup, print cancellation checks, `ClipData` + `FLAG_GRANT_READ_URI_PERMISSION`, and `openSavedFileExternally()`. `file_paths.xml` remains narrowly scoped to `files-path path="records/"`. |
| **PDF Reader** | `PdfReaderScreen.kt` | Eagerly decoded up to `30` full page bitmaps into RAM at once (OOM risk & silent truncation beyond page 30); lumped missing/empty/password/corrupt errors together. | Replaced with single-page bounded-memory paging (one active recycled bitmap in memory at a time), full `renderer.pageCount` navigation with zero silent page cap, and distinct errors for invalid path, missing file, 0-page empty PDF, password-protected (`SecurityException`), corrupt PDF, and `OutOfMemoryError`, plus **Open in External Viewer**, Print, and Share controls. |
| **Vault UI** | `VaultScreen.kt` | Missing rename, move, favorites, notes/tags, sort, multi-select bulk actions, recycle/restore, missing-file indicator, and share/print failure callbacks. | Implemented all controls directly (Active/Trash chips, Favorites toggle, Sort cycling, Rename/Move/Notes+Tags dialogs, multi-select bulk Move/Trash/Restore/Delete with confirmation, missing-file warning badge, honest Share/Print error callbacks). |
| **Web Vault Helpers** | `src/utils/vault.ts`, `src/shared/types.ts` | Web `SavedRecord` lacked optional organization fields and testable Vault lifecycle/backup logic. | Added optional fields on `SavedRecord` and created pure `src/utils/vault.ts` (traversal-safe filenames, duplicate-avoiding naming, filter/search/sort, rename/move/favorite/notes/tags, trash/restore, reference-safe permanent delete, missing/orphan audit, metadata-only backup export with explicit `includeNotes` opt-in, and strict restore validator). |

---

## 2. Database-to-File Mapping & Integrity Controls

- **Physical Root:** Android `context.filesDir/records/` (exposed solely via `FileProvider` `<files-path name="saved_records" path="records/" />`).
- **Path-Traversal Guard:** `PortalPdfEngine.safeResolveRecordFile()` checks `canonicalFile.startsWith(canonicalDir + File.separator)` before opening, sharing, printing, or deleting any file.
- **Duplicate-Name Safety:** `generateUniqueRecordFile()` (Android) and `resolveUniqueVaultFilename()` (Web) append `_1`, `_2`, ... rather than silently overwriting existing records.
- **Shared-Reference Safety:** Both `JamabandiRepository.deleteRecord()` / `deleteRecordsPermanently()` and `permanentlyDeleteVaultRecords()` refuse to delete any physical file still referenced by another DB row.
- **Missing & Orphan Detection:** `auditVaultStorage()` on Android and Web flags DB rows whose physical file is missing/moved externally and lists unreferenced orphan files with exact byte totals.

---

## 3. Backup & Privacy Policy (Explicit)

- **Android Auto Backup & Device Transfer:** Disabled for sensitive records, `jamabandi_vault.db`, and WebView cookies/storage (`backup_rules.xml`, `data_extraction_rules.xml`).
- **Metadata Backup Manifest (`jamabandi_vault_metadata_backup_v1`):**
  - `includesDocumentBytes` is strictly `false` — raw PDFs are never embedded inside JSON manifests.
  - `includesNotes` defaults to `false` (explicit user opt-in required to include personal notes).
  - Restore validator (`validateVaultBackupManifestJson()`) rejects empty/corrupt/oversized (`> 5 MB`) files, wrong schema versions, non-HTTPS `sourceUrl` values, negative file sizes, and any manifest containing `encryptionKey` or `privateKey` fields.

---

## 4. PDF Fidelity & Limits Summary

- **Android Structured Nakal PDF (`NakalPdfRenderer.kt`):** Uses Android `StaticLayout` (HarfBuzz) for full Hindi/Devanagari + English shaping, repeating headers, `DRAFT` watermark, `"Page X of Y"`, and non-certified notice.
- **Android WebView Fallback Capture (`PortalPdfEngine.kt`):** Explicitly capped at `20` pages for memory safety, **now reporting** `wasTruncated`, `renderedPages`, `estimatedTotalPages`, and `truncationReason` via `captureWebViewToPdfDetailed()` instead of silently omitting pages.
- **Web Browser PDF (`src/utils/storage.ts`, from Part 3):** Detects Devanagari script and warns that `jsPDF` built-in Helvetica renders Latin/ASCII only (directing users to Official Web Portal Print-to-PDF or Android app PDF).

---

## 5. Tests & Remaining Verification Blockers

- **Executed in This Environment:**
  - `src/utils/vault.test.ts`: sanitized tests for filename traversal, unique naming, rename, move, favorite, notes/tags, search/filter/sort, trash/restore, reference-safe deletion, orphan/missing audit, and backup export/restore validation.
  - `src/utils/landRecordServices.test.ts` (Part 3): PDF Devanagari warning, multi-page output, and non-certified footer disclaimers.
- **Pending Android SDK / Device Verification (No JDK/Gradle/SDK/git in container):**
  - `VaultAndUtilitiesTest.kt` (filename traversal & deduplication)
  - Room `MIGRATION_2_3` instrumentation test against an exported v2 database
  - Live Android device tests for `PdfRenderer` with password-protected/corrupt/50+ page PDFs, external viewer sharing, print cancellation, and low-storage handling.
  - Note: `VaultScreen.kt` exists in the codebase and is hardened, while the primary Android bottom navigation in `JamabandiApp.kt` currently exposes `portal`, `lookup`, and `guide`. Connecting a direct Vault tab entry point remains an optional product navigation follow-up if desired.
