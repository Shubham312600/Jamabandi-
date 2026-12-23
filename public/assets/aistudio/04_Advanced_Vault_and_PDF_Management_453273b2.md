# JAMABANDI — PART 4: ADVANCED VAULT & PDF MANAGEMENT

**Repository:** `Shubham312600/Jamabandi-`

## Mission
Make the existing local Vault reliable without replacing its architecture unnecessarily.

## Inspect
Review Room entities/DAOs/migrations, repository, Vault screen, PDF renderer, WebView capture, FileProvider, storage permissions and share/export paths. Map database records to physical files.

## Document features
Implement and test save/open, rename, move, favorites, notes/tags, search/filter, sort, multi-select, bulk operations, confirmed delete, recycle/restore if consistent with product design, share and export. Do not leave inert controls.

## File/database integrity
Use transactional or recoverable workflows for coupled DB/file changes. Detect missing and orphan files. Handle external file deletion/moves, duplicate names, insufficient space, cancellation and large files. Never overwrite silently or delete a file still referenced elsewhere. Avoid loading entire large PDFs into memory.

## PDF quality
Test Hindi/English glyphs, long names, large tables, multipage output, repeated headers, page breaks, clipping, orientation, scaling, empty/corrupt/password-protected files, low memory and external viewer/print/share. If capture has page/content limits, never silently omit pages.

## Backup and privacy
Define which metadata and documents are backed up. Exclude sensitive records by default unless a clear, consent-based and protected backup design is implemented. Restore must validate integrity and schema. Never store encryption keys alongside encrypted backups or upload documents without user consent.

## Security and tests
Use narrow FileProvider paths and temporary URI grants. Validate imports, MIME types, size and filenames; prevent path traversal; avoid logging contents. Add Room migration, DAO, storage lifecycle, orphan, duplicate, PDF, FileProvider, large-file and restore tests using synthetic data.

## Acceptance and report
Vault operations are real; DB/files stay consistent; PDFs are not silently truncated; Hindi works; sharing uses secure content URIs; backup behavior is explicit. Create `docs/PART_4_VAULT_PDF_REPORT.md`.
