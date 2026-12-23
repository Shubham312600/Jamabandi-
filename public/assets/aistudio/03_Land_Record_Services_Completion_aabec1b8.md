# JAMABANDI — PART 3: LAND-RECORD SERVICES COMPLETION

**Repository:** `Shubham312600/Jamabandi-`

## Mission
Audit and complete existing Haryana land-record services using verified official workflows. Do not fabricate government data or claim a service is live without evidence.

## Service inventory
Inspect catalog, screens, navigation, ViewModel, repository, backend and portal workflows. Build a matrix for Jamabandi/Nakal, Mutation/Intkal, Khasra Girdawari, Collector Rates, Court Cases, registered deeds/deed templates, appointment slots and cadastral maps/Shajra where actually supported.

## Workflow completeness
For each existing module document entry point, purpose, required fields, dropdown dependencies, CAPTCHA/auth, validation, submit/cancel, loading/empty/error/success states, result structure, source timestamp and export behavior. Do not create fake endpoints to fill gaps.

## Selection and data integrity
- Reset dependent dropdowns when a parent changes.
- Disable dependent fields until options load.
- Show cache age and source; never silently label cached options as live.
- Preserve user input through navigation and CAPTCHA flow.
- Parse only fields present in official responses.
- Preserve original values/units; distinguish missing, redacted and unavailable.
- Prevent records from different villages/sessions being mixed.
- Handle joint owners, long tables, Hindi/special characters and large results.
- Never infer ownership/legal status from incomplete data.

## PDF/export
Export only data the user is authorized to access. Include source and retrieval timestamp. Preserve Hindi fonts, tables and page breaks. Do not present app-generated copies as certified official copies. Handle cancellation, permissions and storage errors.

## Status and testing
Classify each service as complete/verified, implemented but unverified, WebView-only, blocked by authorization/network, incomplete or missing. Add tests for dropdown dependencies, validation, navigation state, parser fixtures, no-result, expiry, large result, Hindi and export. Use sanitized fixtures only.

## Acceptance and report
Every advertised service has a real tested workflow or honest unavailable state; no mock government records; provenance/timestamps retained; both languages supported. Create `docs/PART_3_LAND_RECORD_SERVICES_REPORT.md` with service matrix, evidence, blockers and unverified items.
