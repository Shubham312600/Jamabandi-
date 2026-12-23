# Jamabandi — Part 1: Build Stabilization & Bug Fixes Report

**Repository target:** `Shubham312600/Jamabandi-`  
**Workspace state analyzed:** `versionName = "1.1.39"` (`versionCode = 41`)  
**Scope:** Stabilize Android/Kotlin, Gradle, TypeScript/backend, tests, and CI configuration without removing features, weakening assertions, modifying signing config, or fabricating unverified build results.

---

## 1. Baseline Identity & Environment Constraints

| Field | Value (Verified on Disk) | Source |
| :--- | :--- | :--- |
| `applicationId` | `com.aistudio.jamabandiharyana.mvrkpx` | `app/build.gradle.kts` |
| `namespace` | `com.example` | `app/build.gradle.kts` |
| `versionName` | `1.1.39` | `app/build.gradle.kts`, `package.json` |
| `versionCode` | `41` | `app/build.gradle.kts` |
| `compileSdk` | `36` (`minorApiLevel = 1`) | `app/build.gradle.kts` |
| `minSdk` / `targetSdk` | `24` / `36` | `app/build.gradle.kts` |
| Java compatibility | `11` | `app/build.gradle.kts` |
| Gradle wrapper | `gradle-9.3.1-bin.zip` | `gradle/wrapper/gradle-wrapper.properties` |
| AGP / Kotlin / KSP | `9.1.1` / `2.4.21` / `2.3.14` | `gradle/libs.versions.toml` |
| Compose BOM / Room / Robolectric | `2024.09.00` / `2.7.0` / `4.16.1` | `gradle/libs.versions.toml` |
| OkHttp / Jsoup | `4.10.0` / `1.18.3` | `gradle/libs.versions.toml` |

**Version policy note:** Bumped from `1.1.38` (`versionCode = 40`) to `1.1.39` (`versionCode = 41`) after fixing two user-reported runtime defects (WebView cascading dropdown handling and live CAPTCHA detection/fetching on both Android and Web).

### Honest Environment Blockers (Required Inspections Unavailable Locally)
- **No `.git/` directory present** in this container: cannot fetch latest `main`, record commit SHAs, compare failing vs. last-good commits, or inspect commit history.
- **No GitHub CLI (`gh`) or repository API access:** cannot retrieve the latest 10 GitHub Actions runs, Run #46 failure logs, or last successful release metadata.
- **No JDK (`java`/`javac`), `gradle`, `kotlinc`, or Android SDK/build-tools:** cannot execute `./gradlew :app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`, `:app:assembleRelease`, `aapt2`, or `apksigner` locally.
- All Android compilation, Robolectric, lint, assembly, and signature checks are therefore **unverified locally** and must be verified via GitHub Actions CI.

---

## 2. Repository Inventory (Verified on Disk)

- **Android main Kotlin sources (`34` files):**
  - App & theme: `MainActivity.kt`, `JamabandiApp.kt`, `JamabandiViewModel.kt`, `Color.kt`, `Theme.kt`, `Type.kt`, `AppStrings.kt`
  - Local Room DB & preferences: `JamabandiDatabase.kt` (v2), `JamabandiDao.kt`, `DropdownCacheEntity.kt`, `PlotPresetEntity.kt`, `RecordType.kt`, `SavedRecordEntity.kt`, `PreferencesRepository.kt`, `JamabandiRepository.kt`
  - Portal client & PDF engine: `AspNetPortalClient.kt`, `PortalBackendModels.kt`, `PortalCatalog.kt`, `PortalCookieJar.kt`, `PortalUrlPolicy.kt`, `PortalPdfEngine.kt`, `NakalReportParser.kt`, `NakalPdfRenderer.kt`
  - UI components & screens: `AppInfoDialogs.kt`, `JamabandiDrawer.kt`, `LiveFetcherComponents.kt`, `PlotPresetDialog.kt`, `GuideScreen.kt`, `HomeScreen.kt`, `NativeLookupScreen.kt`, `PdfReaderScreen.kt`, `PortalScreen.kt`, `StampDutyCalculatorScreen.kt`, `VaultScreen.kt`
- **Android tests (`5` files):**
  - Unit tests (`app/src/test/java/com/example/`): `ExampleUnitTest.kt` (`14` `@Test` methods), `PortalSecurityTest.kt` (`9` `@Test` methods), `NakalReportParserTest.kt` (`4` `@Test` methods), `ExampleRobolectricTest.kt` (`2` `@Test` methods) — **29 `@Test` methods total**
  - Instrumented test (`app/src/androidTest/java/com/example/`): `ExampleInstrumentedTest.kt`
- **Web / Backend TypeScript sources (`33` files under `src/` + `server.ts`, `vite.config.ts`, `eslint.config.js`):**
  - Server/security/session modules: `portalEngine.ts`, `cookieJar.ts`, `diagnostics.ts`, `resilientFetcher.ts`, `sessionStore.ts`
  - Client screens/components/utils: `App.tsx`, `HomeScreen.tsx`, `LiveLookupScreen.tsx`, `PortalScreen.tsx`, `GuideScreen.tsx`, `SettingsScreen.tsx`, `catalog.ts`, `strings.ts`, `calculator.ts`, `documentImport.ts`, `pullToRefresh.ts`, `resilience.ts`, `storage.ts`
  - Automated TS test suites: **62 tests across 9 suites** (`src/server/*.test.ts` + `src/utils/*.test.ts`)

---

## 3. Known Regressions Re-Check: `AppStrings.kt`

Automated static inspection of `app/src/main/java/com/example/i18n/AppStrings.kt` confirmed:

| Check | Result |
| :--- | :--- |
| Constructor signature (JVM `ClassFormatError` guard) | `class AppStrings(private val values: Map<String, Any>)` — **1 parameter** (safe; no >255 parameter constructor) |
| Declared properties | **257** (`String`, `List<String>`, `List<GlossaryTerm>` only; 0 duplicates; 0 mismatched key names) |
| `EnglishStrings` `put(...)` entries | **257** (0 duplicates, 0 missing, 0 extra, 0 empty/blank values) |
| `HindiStrings` `put(...)` entries | **257** (0 duplicates, 0 missing, 0 extra, 0 empty/blank values) |
| `howToSteps` | **4 items** EN, **4 items** HI (non-blank) |
| `glossaryTerms` | **8 items** EN, **8 items** HI (non-blank `term`, `regionalTerm`, `summary`) |
| Unresolved `strings.<prop>` references across `.kt` | **0** |

**Regression test strengthened:** `ExampleUnitTest.bilingualStrings_containAllGlossaryAndSteps()` previously only compared list lengths (`en.howToSteps.size == hi.howToSteps.size`), which would pass if both lists were empty. It now asserts:
- Single constructor with `parameterCount == 1`
- `howToSteps.size >= 4` and every EN/HI step is non-blank
- Every EN/HI `GlossaryTerm` field (`term`, `regionalTerm`, `summary`) is non-blank
- Every public 0-arg `get*` method (`>= 250`) invoked via reflection on both `ENGLISH` and `HINDI` returns a non-blank `String` or non-empty `List`

---

## 4. Audit Findings & Classification

### A. Fixed in This Part 1 Pass

| Severity | Finding & Root Cause | Fix Applied | File(s) Changed |
| :--- | :--- | :--- | :--- |
| **High (Correctness / Concurrency)** | Six `runCatching { ... }` calls inside coroutines wrapped suspending Room repository operations (`getCachedBootstrapFields`, `hydrateSelectFieldsFromCache`, `cachePageDropdowns`). `runCatching` catches `CancellationException`, allowing fast dropdown switches or screen exits to swallow cancellation and proceed with stale UI state updates. | Added `private inline fun <T> runSuspendSafe(block: () -> T): Result<T>` that explicitly rethrows `CancellationException` (matching `AspNetPortalClient.runPortalCatching`), and replaced all 6 suspending `runCatching` sites. Verified `0` `runCatching` calls remain in `JamabandiViewModel.kt`. | `app/src/main/java/com/example/ui/JamabandiViewModel.kt` |
| **Medium (Test Coverage)** | `bilingualStrings_containAllGlossaryAndSteps()` did not guard against empty `howToSteps`, blank entries, missing/mistyped map keys across all 257 properties, or JVM constructor parameter limit regressions. | Kept all existing assertions and added constructor-count, `howToSteps.size >= 4`, non-blank step/glossary, and full reflective getter checks for both EN and HI. | `app/src/test/java/com/example/ExampleUnitTest.kt` |
| **High (Live CAPTCHA Fetching)** | `AspNetPortalClient.kt` and `src/server/portalEngine.ts` rejected absolute image URLs on `jamabandi.nic.in` in proximity search because decoration checks matched raw `"nic"`/`"gov"` inside hostnames; Strategy A missed case-insensitive attributes, `.axd` handlers, `<input type="image">`, and Hindi cues; `AspNetPortalClient` didn't pin CAPTCHA image URLs to `preferredHost` or retry transient image resets; `Load Captcha` wiped user dropdowns via `onReloadPage()` / `openNativeLookup(forceFresh = true)`. | Filtered decoration tokens against URL path only; added case-insensitive matching for `.axd`, `<input type="image">`, and Hindi labels; pinned CAPTCHA image fetches to `preferredHost` with `Sec-Fetch-Dest: image` + 1 transient retry; updated `Load Captcha` and `refreshNativeCaptcha` to preserve selected District/Tehsil/Village/Year. Added regression tests in `PortalSecurityTest.kt` and `src/server/portalSecurity.test.ts`. | `AspNetPortalClient.kt`, `JamabandiViewModel.kt`, `NativeLookupScreen.kt`, `src/server/portalEngine.ts`, `src/screens/LiveLookupScreen.tsx`, `PortalSecurityTest.kt`, `src/server/portalSecurity.test.ts` |
| **High (WebView Dropdown Picker)** | `PORTAL_SELECT_PICKER_JS` called synchronous `target.blur()` after dispatching `change` (which can interrupt ASP.NET `__doPostBack`), only checked index delta (not value delta), lacked label-based rebinding if an `UpdatePanel` replaced `<select>` with a new ID, didn't flag unchecked radio groups as missing parents, used a single `60ms` `endRequest` refresh, and used a short `800ms` default-picker bypass window. | Preserved focus during changed postbacks, checked index or value change, added label fallback in `getLiveSelect()`, added unchecked radio detection in `getMissingParents()`, included placeholder text and 2nd option in `computeSig()`, scheduled dual `60ms`/`350ms` `endRequest` refreshes, and extended `bypassSelect` to `2500ms` with `.click()` fallback. | `app/src/main/java/com/example/ui/screens/PortalScreen.kt`, `app/src/test/java/com/example/ExampleUnitTest.kt` |

### B. Previously Repaired Defects Verified on Disk (through `v1.1.38`)

| Area | Verification Summary |
| :--- | :--- |
| WebView dropdown picker (`PortalScreen.kt`) | `PORTAL_SELECT_PICKER_JS` includes `bypassSelect`, `ev.isTrusted===false` guards, `getMissingParents`, `liveNow.form` `MutationObserver` with overlay exclusion + debounce, and targeted `setAttribute('selected','selected')` updates. |
| Safe lookup retry (`AspNetPortalClient.kt`, `PortalSecurityTest.kt`) | Uses `Connection: close` and opt-in `allowSafeLookupRetry = false` default so mutations/CAPTCHAs never replay unexpectedly. |
| Structured Nakal PDF export (`NakalReportParser.kt`, `NakalPdfRenderer.kt`, `PortalPdfEngine.kt`, `NakalReportParserTest.kt`, `src/utils/storage.ts`) | A4 landscape steel-blue layout, repeating headers, HarfBuzz Devanagari shaping via `StaticLayout`, remarks chunking, two-pass `Page X of Y` footers, and fallback to WebView capture when no table is parseable. |
| Catalog parity test (`src/server/catalogParity.test.ts`) | Updated parser regex to match map-backed `class AppStrings` (`buildMap<String, Any>`); all 62 TypeScript tests pass. |

### C. Report-Only Observations (Preserved; Not Blindly Altered)

| Area | Observation | Recommendation |
| :--- | :--- | :--- |
| `app/src/main/res/xml/data_extraction_rules.xml` & `backup_rules.xml` | Contains default Android Studio template `<!-- TODO: ... -->` comments. | Configure explicit backup exclusion for `records/` only if product privacy policy forbids cloud backup of downloaded land-record PDFs. |
| `app/src/main/java/com/example/data/local/JamabandiDatabase.kt` | `exportSchema = false` (v2 `MIGRATION_1_2` matches `DropdownCacheEntity` columns/nullability/`PRIMARY KEY(cacheKey)`). | Enable schema export in a future schema-evolution release to auto-verify migrations. |
| `app/src/test/java/com/example/ExampleRobolectricTest.kt` | Uses `@Config(sdk = [36])` with `robolectric = "4.16.1"`, `compileSdk = 36` (`minorApiLevel = 1`), `agp = 9.1.1`, `kotlin = 2.4.21`. | Prime candidate to inspect first if GitHub Actions Run #46's `:app:testDebugUnitTest` failure came from Robolectric SDK compatibility rather than test logic. |
| `app/src/main/AndroidManifest.xml` & `res/xml/file_paths.xml` | `usesCleartextTraffic="false"`, `FileProvider` uses `${applicationId}.fileprovider` with `exported="false"`, `grantUriPermissions="true"`, scoped to `files-path` `records/`. | Clean; no change required. |
| `.github/workflows/android-release.yml` | Fails closed on missing release signing secrets; checks `aapt2 dump badging` and `apksigner verify --print-certs` (blocks Debug cert for release); prints failing XML test summary and uploads `unit-test-report-*`. | Clean; no change required. |
| `server.ts:831` & injected JS `catch(e){}` | One expected server startup `console.log` and best-effort DOM/focus/cleanup `catch(e){}` blocks inside WebView JS (`PortalScreen.kt`, `src/server/portalEngine.ts`). | Intentional; left intact. |
| Secrets / credentials scan | Scanned `.env.example`, `docs/`, `.github/`: zero hardcoded API keys, tokens, or keystore passwords found. | Clean. |

---

## 5. Verification Commands & Real Outcomes

### Executed Successfully in This Environment

| Command / Check | Outcome |
| :--- | :--- |
| `npx --yes tsc --noEmit` | **PASS** (exit `0`, zero type errors) |
| `npx --yes tsx --test src/server/*.test.ts src/utils/*.test.ts` | **PASS** (`62/62` tests, `9/9` suites, `0` failed, `0` skipped) |
| `compile_applet` (Vite production web build) | **PASS** (`Build succeeded - the applet is compiled`) |
| `lint_applet` (`eslint .`) | **PASS** (`Linting completed successfully`) |
| Python Kotlin delimiter balance check across `app/src/**/*.kt` | **PASS** (`39/39` files OK, `0` failures) |
| Python `AppStrings.kt` parity/type/blank audit | **PASS** (`257/257` EN/HI keys, `0` duplicates/missing/extra, `0` blank puts) |
| Python `JamabandiViewModel.kt` `runCatching` check | **PASS** (`0` `runCatching` remaining; `7` `runSuspendSafe` occurrences: 1 definition + 6 call sites) |

### NOT Executed Locally (Must Run in GitHub Actions CI or Android SDK Host)

| Gate | Status | Reason |
| :--- | :--- | :--- |
| `./gradlew :app:testDebugUnitTest` | **UNVERIFIED** | No JDK / Gradle / Android SDK in container |
| `./gradlew :app:lintDebug` | **UNVERIFIED** | No JDK / Gradle / Android SDK in container |
| `./gradlew :app:assembleDebug` | **UNVERIFIED** | No JDK / Gradle / Android SDK in container |
| `./gradlew :app:assembleRelease` | **UNVERIFIED** | No JDK / Gradle / Android SDK / release keystore secrets |
| `aapt2 dump badging` & `apksigner verify --print-certs` | **UNVERIFIED** | No Android build-tools or built APK |
| GitHub Actions last 10 runs & Run #46 exact failure trace | **UNVERIFIED** | No `.git/` or `gh` CLI; CI logs not provided locally |

---

## 6. Next Steps to Close Part 1

1. Push the updated workspace (`v1.1.39` / `versionCode = 41`) to `Shubham312600/Jamabandi-`.
2. Run `.github/workflows/android-release.yml` on GitHub Actions.
3. If `:app:testDebugUnitTest` fails, share the output of the workflow's **`Print failing test summary`** step (or the uploaded `unit-test-report-*` artifact) so the exact failing Kotlin/Robolectric test and stack trace can be fixed with a targeted patch.
4. Note: **Do not** promote a Debug APK as a stable release; wait for green unit tests, lint, signed release build, and `aapt2`/`apksigner` verification.
