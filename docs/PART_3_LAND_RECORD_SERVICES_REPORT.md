# JAMABANDI — Part 3: Land-Record Services Completion Report

- **Date:** 2026-12-23
- **Application:** Jamabandi Haryana (`com.aistudio.jamabandiharyana.mvrkpx`)
- **Repository:** `https://github.com/Shubham312600/Jamabandi-`
- **Version:** `v1.1.41` (`versionCode = 43`, bumped from `1.1.40` / `versionCode = 42`)
- **Official Portal:** `https://jamabandi.nic.in/`
- **Authorization Document:** `docs/NIC_HARYANA_AUTHORIZATION_REQUEST.md` (**DRAFT — NOT SENT / NOT AUTHORIZED**)

> **Truthfulness Statement:** No land-record service is marked `verified_live` or `complete/verified` in this report. Cloud Run egress to `jamabandi.nic.in` and `www.jamabandi.nic.in` (`164.100.137.138`) resolves DNS but times out on TCP `:443` (`TCP_CONNECTION_FAILED`), as verified in Part 2 on `2026-12-23`. No fabricated government data, live verification date, git SHA, or Android Gradle build result is claimed.

---

## 1. Complete Land-Record Service Matrix (All 12 Catalog Entries)

Covers all modules defined in `src/data/catalog.ts` and `app/src/main/java/com/example/data/portal/PortalCatalog.kt`.

| # | Service ID | Official Entry Point | Purpose & Record Type | Required Inputs & Dropdown Dependencies | CAPTCHA / Auth | Validation, Submit & Cancel | States (Loading / Empty / Error / Success) | Result Structure, Timestamp & Export | Truthful Part 3 Status |
|---|---|---|---|---|---|---|---|---|---|
| 1 | `home` | `https://jamabandi.nic.in/` | Portal entry & live menu discovery | None | None / No | Allowlisted URL discovery (`isAllowedCatalogUrl`) | Loading banner, cached-menu fallback with age, error banner | Menu link list; cached snapshot age shown | **Blocked by network/authorization** (TCP `:443` timeout; DNS OK) |
| 2 | `nakal` | `https://jamabandi.nic.in/land%20records/NakalRecord.aspx` | Jamabandi Nakal / Fard (`NAKAL`) | District → Tehsil → Village → Jamabandi Year → Search By (`Owner` / `Khewat` / `Khasra`) + value | Manual CAPTCHA / No | Dependent dropdown disabling + parent-change reset; cancelable `activeLookupJob` / AbortController; no blind POST replay | Loading spinner, empty-filter row, session-expired/error banner, parsed table success | Form No. 10 (12-col), 5-col nested, or generic fallback; timestamped PDF (Android HarfBuzz Devanagari; Web jsPDF with Latin font notice) | **Implemented but unverified live — blocked by network/authorization** |
| 3 | `nakal_verify` | `https://jamabandi.nic.in/land%20records/NakalVerification` | Nakal reference verification (`NAKAL`) | Official verification reference fields parsed dynamically from WebForms HTML | Manual CAPTCHA / No | Generic WebForms validation + CAPTCHA required + cancelable fetch | Loading, empty table/no-result notice, error/session expiry, parsed result | Parsed HTML tables + source URL/timestamp + informational PDF export | **Implemented but unverified live — blocked by network/authorization** |
| 4 | `girdawari` | `https://jamabandi.nic.in/land%20records/KhasraGirdawari` | Seasonal crop inspection / Khasra Girdawari (`NAKAL`) | Dependent location/period dropdowns parsed from portal HTML | Manual CAPTCHA / No | Dependent dropdown disabling + reset on parent change; manual CAPTCHA only | Loading, empty/no-result, session expiry/error, parsed tables | Parsed seasonal crop tables + timestamp + non-certified PDF export | **Implemented but unverified live — blocked by network/authorization** |
| 5 | `mutation` | `https://jamabandi.nic.in/land%20records/MutationStatus` | Mutation / Intkal status (`MUTATION`) | Location/mutation search fields parsed dynamically from portal HTML | Manual CAPTCHA / No | Dependent reset + CAPTCHA check + cancelable request | Loading, empty/no-result, error/timeout, parsed mutation table | Parsed mutation status rows + source URL/timestamp + PDF export | **Implemented but unverified live — blocked by network/authorization** |
| 6 | `court_cases` | `https://jamabandi.nic.in/CourtCases/CourtCases` | Revenue / civil court case status (`OTHER`) | Court/district/case fields parsed dynamically from portal HTML | Manual CAPTCHA / No | Dependent dropdown reset + manual CAPTCHA | Loading, empty/no-result, error/session expiry, parsed case table | Parsed court status table + source URL/timestamp + PDF export | **Implemented but unverified live — blocked by network/authorization** |
| 7 | `deed` | `https://jamabandi.nic.in/DSNakal/ShowDeedFileNew` | Registered deeds lookup (`DEED`) | Tehsil/registration date/deed number parsed dynamically | Manual CAPTCHA / No | Dependent reset + manual CAPTCHA; download URL allowlist check | Loading, empty/no-result, error/timeout, parsed deed table/links | Parsed deed table + safe external PDF/download links | **Implemented but unverified live — blocked by network/authorization** |
| 8 | `appointment_slots` | `https://jamabandi.nic.in/HARIS/AMSAptSlotsNew` | Sub-Tehsil deed appointment slots (`DEED`) | District/Tehsil/date dropdowns parsed dynamically | Manual CAPTCHA / No | Dependent reset + active session + manual CAPTCHA | Loading, empty slots message, error/session expiry, slot table | Parsed slot table + source timestamp + informational export | **Implemented but unverified live — blocked by network/authorization** |
| 9 | `collector_rates` | `https://jamabandi.nic.in/land%20records/CollectorRate` | Collector circle rates (`OTHER`) | District/Tehsil/Village/period parsed dynamically | No / No | Dependent dropdown disabling & reset; cancelable fetch | Loading, empty/no-result, error/timeout, parsed rate table | Parsed circle-rate tables + timestamp + PDF export | **Implemented but unverified live — blocked by network/authorization** |
| 10 | `stamp_duty` | Local on-device engine (`PORTAL_HOME_URL` attribution only) | Statutory Stamp Duty & registration fee estimator (`OTHER`) | Property value, category/gender/area inputs validated locally | None / No | Fully offline; deterministic calculation; no network call | Immediate calculation / validation feedback | Local statutory estimate only (clearly flagged as offline estimate, not official assessment) | **Offline calculator** (never fetches live portal data) |
| 11 | `map` | `https://jamabandi.nic.in/CadastralMaps/CadastralMaps` | Interactive cadastral maps / Shajra (`MAP`) | Interactive browser map controls hosted by `jamabandi.nic.in` | None / No | Opens directly in WebView/browser; TLS errors canceled; download URLs allowlisted | Browser/WebView loading & error states | Interactive map viewport directly on official portal | **WebView-only** (`browser_only`) |
| 12 | `deed_templates` | `https://jamabandi.nic.in/DefaultPages/DeedTemplates` | Public deed format templates & SOPs (`DEED`) | Template links parsed from official portal HTML | No / No | Allowlisted URL verification on all template links | Loading, empty list, error/timeout, template link list | Action links to official templates (not mirrored locally) | **Implemented but unverified live — blocked by network/authorization** |

*(Additional offline workflow supported across lookup modules: **Local Document Import** for user-downloaded `.html`/`.htm`/`.csv`/`.txt` files up to `2 MB`, with zero script execution and no fabricated data.)*

---

## 2. Selection & Data Integrity Audit

| Check | Web (`LiveLookupScreen.tsx`, `App.tsx`, `resilience.ts`, `documentImport.ts`) | Android (`NativeLookupScreen.kt`, `JamabandiViewModel.kt`, `JamabandiRepository.kt`, `NakalReportParser.kt`) |
|---|---|---|
| **Dependent dropdown disabling** | **Fixed in Part 3:** `shouldDisableSelectField()` disables non-language dependent `<select>` controls when only the placeholder option exists (`options.length <= 1`), while keeping language selector, parent field, and populated fields enabled. | **Fixed in Part 3:** `NativeLookupScreen.kt` now disables non-language dependent dropdowns when a prior non-language field exists and `options.size <= 1`. |
| **Reset downstream selections on parent change** | **Fixed in Part 3:** `resetDependentSelectState()` truncates downstream non-language dropdown options back to placeholder and clears stale `tables`, `actionLinks`, `captchaImageDataUrl`, and `captchaTextPrompt`. Language changes leave data untouched. | **Fixed in Part 3:** `JamabandiViewModel.onNativeSelectChanged()` now resets downstream non-language dropdown options to placeholder only and clears stale `tables`, `actionLinks`, `captchaImageBytes`, and `captchaTextPrompt` when a child field exists. Language toggles are preserved. |
| **Prevent mixing village records** | Guaranteed on parent change by clearing child options, `tables`, `actionLinks`, and CAPTCHA immediately before postback. | Guaranteed on parent change by clearing child options, `tables`, `actionLinks`, and CAPTCHA immediately before postback. |
| **Cache age & source labeling** | `ResilienceBanner.tsx` already displays `formatSnapshotAge(cacheAgeSeconds)` and cached-snapshot notice. | **Fixed in Part 3:** Added `oldestCachedAtMillis` to `NativePortalPage`, exposed `getCachedBootstrapFieldsWithMeta()` and `hydrateSelectFieldsFromCacheWithMeta()` in `JamabandiRepository.kt`, wired them through `JamabandiViewModel.kt`, and updated `NativeLookupScreen.kt` badge to show `Cached · <1m/Xm/Xh/Xd ago`. |
| **Empty search filter feedback** | **Fixed in Part 3:** `LiveLookupScreen.tsx` displays an explicit `No matching rows for "<query>".` row when filtering hides every row. | `NativeLookupScreen.kt` filters cleanly and preserves raw rows. |
| **Local import validation & safety** | Validates extension (`.html`, `.htm`, `.csv`, `.txt`), rejects empty, binary (`\0`), and `> 2 MB` files; strips `<script>`, `<style>`, `<noscript>`, `<iframe>`, `<object>`, `<embed>`; caps parsed rows at `250`; preserves `NA` and empty strings verbatim; warns when no table is detected. | Same `2 MB` cap, extension check, binary `\0` check, Jsoup stripping of active tags, and `250`-row cap in `JamabandiViewModel.importLocalDocument()`. |
| **Hindi / special chars / joint owners / large tables** | Preserves Devanagari (`खसरा`, `जमाबंदी`), slashes (`0//745`), rupee symbol (`₹`), and multiline joint-owner strings verbatim. Tested with synthetic fixtures in `src/utils/landRecordServices.test.ts`. | `NakalReportParser.kt` handles Form No. 10 (12-column), 5-column nested, and generic fallback tables while preserving Hindi/special chars, joint owners, and categorized remarks without dropping lines. |
| **Distinguish missing / redacted / unavailable** | Preserves `NA`, empty cells, and portal notices verbatim; never backfills missing fields with mock defaults. | Preserves `NA`, empty cells, and remarks lines verbatim; marks unverified modules explicitly. |

---

## 3. PDF Generation & Export Audit

| Aspect | Android (`NakalPdfRenderer.kt`, `PortalPdfEngine.kt`) | Web Browser (`src/utils/storage.ts`, `App.tsx`) |
|---|---|---|
| **Devanagari / Hindi font fidelity** | Uses Android `StaticLayout` (HarfBuzz shaping) — renders Devanagari conjuncts, matras, and English text natively. | **Honest Limitation Flagged in Part 3:** Built-in `jsPDF` `helvetica` font only renders Latin/ASCII glyphs (no bundled Devanagari `.ttf` font exists in `public/assets/fonts/`). `generatePdfDataUrlFromTables()` now detects Devanagari via `/\p{Script=Devanagari}/u`, returns `hasDevanagariWarning: true`, stamps a font notice in the PDF footer, and `App.tsx` hints users to use Official Web Portal Print-to-PDF or the Android app PDF for full Hindi script. |
| **Layout & Pagination** | Landscape A4, repeating steel-blue headers, `DRAFT` watermark, `"Page X of Y"`, metadata header, and official non-certified disclaimer. | Landscape A4, repeating steel-blue headers, `DRAFT` watermark, `"Page X of Y"`, metadata header, and `"not a certified copy and not valid for legal use"` disclaimer. |
| **Provenance & Timestamp** | Includes source URL, generation timestamp, and metadata line. | **Fixed in Part 3:** Captures `stampTs` once so header and footer timestamps always match; `App.tsx` passes District/Tehsil/Village or local import filename/timestamp into `metadataLine`. |
| **Error handling / security** | `PortalPdfEngine.kt` validates download URLs with `PortalUrlPolicy.validatePortalUrl()`, enforces manual redirects (max 5 hops, cycle check), and shares via `FileProvider`. | **Fixed in Part 3:** `downloadDataUrlAsPdf()` wraps DOM download trigger in `try/catch` returning `boolean`; `App.tsx` shows an error toast if download fails. |

---

## 4. Files Modified in Part 3

- `/src/utils/resilience.ts` — exported `isLanguageSelectField`, `shouldDisableSelectField`, and `resetDependentSelectState`.
- `/src/utils/storage.ts` — single `stampTs` consistency, Devanagari font detection + footer warning (`hasDevanagariWarning`), non-certified copy notice, safe `downloadDataUrlAsPdf()` boolean return.
- `/src/screens/LiveLookupScreen.tsx` — wired `shouldDisableSelectField` to disable empty dependent `<select>` fields and added explicit empty-filter row state.
- `/src/App.tsx` — wired `resetDependentSelectState` in `handleSelectDropdownChange`; enriched PDF export metadata, Devanagari Print-to-PDF hint, and error toast handling.
- `/app/src/main/java/com/example/data/portal/PortalBackendModels.kt` — added `oldestCachedAtMillis: Long? = null` to `NativePortalPage`.
- `/app/src/main/java/com/example/data/repository/JamabandiRepository.kt` — added `hydrateSelectFieldsFromCacheWithMeta()` and `getCachedBootstrapFieldsWithMeta()` (delegating existing methods cleanly).
- `/app/src/main/java/com/example/ui/screens/NativeLookupScreen.kt` — cache-age badge formatting (`Cached · <1m/Xm/Xh/Xd ago`) and disabling empty dependent dropdowns.
- `/app/src/main/java/com/example/ui/JamabandiViewModel.kt` — wired `*WithMeta` cache-age methods and added `isLanguageSelectField` + downstream option/result/CAPTCHA reset in `onNativeSelectChanged()`.
- `/src/utils/landRecordServices.test.ts` — new sanitized unit tests covering dropdown disabling/reset, village isolation, import validation & Hindi/special-char parsing, PDF Devanagari warning & pagination, and session-expired error pages.
- `/app/build.gradle.kts`, `/package.json`, `/docs/NIC_HARYANA_AUTHORIZATION_REQUEST.md` — version bumped to **`v1.1.41` (`versionCode = 43`)**; authorization request kept **DRAFT — NOT SENT / NOT AUTHORIZED**.

---

## 5. Verification, Blockers & Unverified Items

### Verified in This Environment
- TypeScript type-checking (`npx --yes tsc --noEmit`).
- Node unit tests (`npx --yes tsx --test src/server/*.test.ts src/utils/*.test.ts`), including the new `src/utils/landRecordServices.test.ts`.
- Static Kotlin delimiter balance check across all `.kt` files.
- Vite production build (`compile_applet`) and ESLint (`lint_applet`).

### Unverified / External Blockers
1. **Live Official Portal Access:** Backend probes from Cloud Run still fail TCP `:443` against `164.100.137.138` (`TCP_CONNECTION_FAILED`). Real E2E lookup verification for all 10 live portal modules (`home`, `nakal`, `nakal_verify`, `girdawari`, `mutation`, `court_cases`, `deed`, `appointment_slots`, `collector_rates`, `deed_templates`) plus `map` WebView verification remains pending on an approved/reachable network (Haryana residential/mobile IP or static Cloud NAT IP if authorized by NIC Haryana).
2. **NIC Haryana Written Authorization:** `docs/NIC_HARYANA_AUTHORIZATION_REQUEST.md` remains **DRAFT — NOT SENT / NOT AUTHORIZED**.
3. **Android Toolchain & Git Absence:** This container has no `.git/`, `gh`, JDK (`java`/`javac`), Gradle, `kotlinc`, or Android SDK. Android compilation, Kotlin unit tests (`ExampleUnitTest.kt`, `PortalSecurityTest.kt`), Android Lint, signed APK/AAB generation, and git commit/push must be run locally or in GitHub Actions CI.
4. **Web Browser Devanagari PDF Shaping:** No Devanagari `.ttf` font asset is bundled under `public/assets/fonts/` for `jsPDF`. Full Hindi PDF rendering on Web currently requires using Official Web Portal Print-to-PDF or the Android app's native HarfBuzz `NakalPdfRenderer`.
