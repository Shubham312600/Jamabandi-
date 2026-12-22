# JAMABANDI v1.1.23 --- BUILD REPAIR, STATUS ACCURACY & VERIFICATION MASTER PLAN

**Target repository:** `Shubham312600/Jamabandi-`\
**Current reported baseline:** v1.1.22, `versionCode = 24`\
**Android application ID:** `com.aistudio.jamabandiharyana.mvrkpx`\
**Next target:** v1.1.23, `versionCode = 25`\
**Execution environment:** Google AI Studio\
**Mission:** Repair the current repository in place, resolve the
verified Kotlin compilation failure, correct misleading capability
labels, and obtain reliable Android build and test evidence. Preserve
all working features.

------------------------------------------------------------------------

## 1. Role and non-negotiable instructions

Act as the senior Android/Kotlin, React/TypeScript, Node.js, QA,
security and release engineer for this existing application.

Before editing:

1.  Inspect the actual latest repository state and identify the current
    branch/commit and version values.
2.  Read the relevant source files and existing tests. Do not rely only
    on this plan or an earlier delivery report.
3.  Confirm whether the known failures below still exist. If the
    repository has moved on, adapt to the actual current code.
4.  Record a baseline of the current build and test results.

**Do not rebuild the application from scratch. Do not replace the portal
engine. Do not remove existing screens or functionality to make tests
pass. Do not fabricate test results, government records, CAPTCHA states,
session cookies, API responses, permissions, or release artifacts.**

Keep the implementation compatible with the existing architecture and
coding conventions. Make focused, reviewable changes.

## 2. Verified critical failure to investigate first

The latest inspected GitHub Actions run was:

-   Run ID: `50790746408`
-   Commit: `f5e07ed8430d1cec6c474ce9818fdac6bf89cb0e`
-   Resolved build metadata in log: `v1.1.22`, `versionCode 24`
-   Failed task: `:app:compileDebugKotlin`

The Kotlin compiler reported these unresolved references:

  ---------------------------------------------------------------------------------------------------------------------
  File                                                                  Line in failed run Missing `AppStrings`
                                                                                           property
  ----------------------------------------------------------- ---------------------------- ----------------------------
  `app/src/main/java/com/example/ui/screens/GuideScreen.kt`                            259 `sessionCookieActiveLabel`

  `app/src/main/java/com/example/ui/screens/GuideScreen.kt`                            259 `sessionCookieNoneLabel`

  `app/src/main/java/com/example/ui/screens/HomeScreen.kt`                             338 `sessionCookieActiveLabel`

  `app/src/main/java/com/example/ui/screens/HomeScreen.kt`                             338 `sessionCookieNoneLabel`
  ---------------------------------------------------------------------------------------------------------------------

The exact compiler error was:

`Unresolved reference 'sessionCookieActiveLabel' on receiver of type 'AppStrings'`

and

`Unresolved reference 'sessionCookieNoneLabel' on receiver of type 'AppStrings'`.

### Required repair

1.  Locate the `AppStrings` model/interface and all English/Hindi string
    implementations.
2.  Locate every use and any equivalent existing session-cookie labels.
3.  Prefer adding the two missing typed properties to the canonical
    `AppStrings` definition and supplying correct translations in every
    supported language implementation.
4.  If equivalent properties already exist under different names, update
    call sites consistently rather than duplicating labels.
5.  Preserve the existing session status UI in both Home and Guide
    screens.
6.  Ensure active and inactive labels are semantically accurate:
    -   Active: a portal session cookie is currently available in the
        app's own session context.
    -   None: no active portal session cookie is available.
7.  Do not imply that the user is authenticated merely because a cookie
    exists.
8.  Search the entire repository for similar unresolved references or
    incomplete localization implementations.
9.  Add or update tests for string model completeness and language
    mappings if the project has a suitable test pattern.

Do not solve this by hardcoding strings inside composables, deleting the
labels, suppressing compiler errors, or weakening type safety.

## 3. Capability status accuracy --- Stamp Duty

The current report identifies a semantic error:

-   `src/data/catalog.ts` marks `stamp_duty` as `verified_live`.
-   The feature is an offline local calculator.
-   Unit-tested local arithmetic does not prove live portal connectivity
    or government data retrieval.

### Required changes

1.  Inspect the shared capability-status type and every frontend/Android
    parser or enum mapping.
2.  Introduce a clearly named status such as `offline_calculator` or
    `local_only` if that is the best fit for the existing model.
3.  If a new status is introduced, update all cross-platform mappings,
    parsers, tests, UI labels and fallback behavior.
4.  Ensure unknown values still fall back safely to `NOT_TESTED` (or the
    existing equivalent), never to a positive verification state.
5.  Update Stamp Duty's catalog record and status note to explain that
    calculations are performed locally and are not fetched from the
    government portal.
6.  Use accurate UI wording in English and Hindi.
7.  Search for every other place where `verified_live` is assigned or
    displayed. Require actual, documented live end-to-end evidence
    before using that status.
8.  Keep offline Stamp Duty calculations working; do not remove or
    unnecessarily redesign the calculator.

**Acceptance criterion:** No offline-only feature is presented as live
government data.

## 4. Re-audit the 11 module capability records

Inspect `src/data/catalog.ts`, Android `PortalCatalog.kt`, shared types,
UI status rendering and tests.

Verify these modules individually:

-   `nakal`
-   `nakal_verify`
-   `girdawari`
-   `mutation`
-   `court_cases`
-   `deed`
-   `appointment_slots`
-   `collector_rates`
-   `stamp_duty`
-   `map`
-   `deed_templates`

For each module, verify:

-   Stable module ID and order.
-   Default URL and access method.
-   `supportsNativeFetcher`.
-   `capabilityStatus`.
-   `requiresCaptcha`.
-   `requiresAuth`.
-   `lastVerifiedAt`.
-   `statusNote`.
-   English and Hindi status labels.
-   Android/TypeScript parity.
-   Unknown-status fallback.

Do not mark any remote module `verified_live` unless an actual permitted
live transaction was completed and evidence is recorded. Unit tests,
mocked responses, static inspection, WebView availability, and DNS
success are not live end-to-end verification.

Use honest states such as `captcha_required`, `browser_only`,
`not_tested`, `temporarily_unavailable`, `permission_required`, or the
project's equivalent where appropriate.

## 5. Session architecture and Cloud Run safety audit

The current implementation reportedly uses `InMemorySessionStore` and
exposes:

`sessionStoreMode: "in_memory_single_instance"`

This is not a shared production session store.

### Required work

1.  Inspect `src/server/sessionStore.ts`, `server.ts`, `.env.example`,
    and `/docs/CLOUD_RUN_NETWORKING.md`.
2.  Confirm startup fails closed when an unsupported external store mode
    is requested.
3.  Confirm the application never claims Redis/database persistence when
    only in-memory storage is active.
4.  Ensure health output reveals configuration state only; never expose
    keys, cookies, tokens, record data or sensitive values.
5.  Verify `SESSION_ENCRYPTION_KEY` validation and AES-256-GCM tamper
    rejection.
6.  Ensure production configuration cannot silently fall back to an
    ephemeral encryption key when persistent encryption is required.
7.  Keep the single-instance mode clearly documented as limited/testing
    mode.
8.  Do not claim multi-instance readiness until a real shared adapter
    and distributed lock have been implemented and tested.

If no managed Redis/database credentials or approved infrastructure are
available, do not invent an adapter or pretend the work is complete.
Document the exact prerequisites and leave the system in a safe
fail-closed state.

## 6. Portal connectivity --- diagnose, do not bypass

The latest reported Cloud Run diagnostics showed:

-   DNS: PASS.
-   TCP port 443: `TCP_CONNECTION_FAILED` / timeout.
-   TLS, HTTPS, redirects and portal response: not reached.
-   No evidence that the request reached the portal application.
-   NIC Haryana authorization request: draft only, not sent.

### Required work

1.  Preserve the existing diagnostic stages and correlation IDs.
2.  Re-run diagnostics from the actual configured backend runtime.
3.  Record DNS, TCP, TLS, HTTP, redirect and response stages separately.
4.  Do not label a TCP timeout as a CAPTCHA failure, invalid portal
    response or successful portal request.
5.  Do not invent an official API endpoint.
6.  Do not bypass CAPTCHA, access controls, rate limits, IP restrictions
    or other portal protections.
7.  Keep official portal WebView/browser access and user-assisted
    document import available.
8.  Keep `/docs/NIC_HARYANA_AUTHORIZATION_REQUEST.md` clearly marked as
    a draft until the user actually submits it and receives a response.
9.  If written authorization is later received, implement only the
    approved integration method and network configuration.
10. Do not claim that a static egress IP or Cloud NAT alone guarantees
    access; portal-operator approval and actual connectivity
    verification are required.

## 7. Android build and test verification

The previous container did not have a JDK or Android SDK, but the
inspected GitHub Actions runner did have JDK 21 and Android build
tooling. Use CI or a suitable local Android environment to obtain actual
build evidence.

Run:

``` bash
./gradlew :app:clean :app:testDebugUnitTest :app:lintDebug --no-daemon --console=plain
```

Then build a debug APK for install/smoke testing:

``` bash
./gradlew :app:assembleDebug --no-daemon --console=plain
```

If release signing secrets and release configuration are correctly
available, run:

``` bash
./gradlew :app:assembleRelease --no-daemon --console=plain
```

Do not make release build success depend on exposing signing secrets in
logs or source files.

### Important Google Services configuration

The previous CI log emitted:

`File google-services.json is missing.`

Inspect whether Firebase/Google Services is required for this build
variant and whether the repository intentionally obtains the file
through a secure CI secret.

-   If required, configure a secure and documented CI provisioning step.
-   Never commit service-account private keys or production secrets.
-   If a non-Firebase build variant is intentionally supported,
    configure it explicitly and safely.
-   Do not silently replace Firebase behavior with mock authentication
    or fake success.
-   Distinguish a warning from a fatal build error; the known fatal
    error was the Kotlin unresolved reference.

### APK verification

For a produced APK, verify:

``` bash
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
aapt2 dump badging app/build/outputs/apk/release/app-release.apk | head -n 1
sha256sum app/build/outputs/apk/release/app-release.apk
```

Confirm:

-   Application ID is `com.aistudio.jamabandiharyana.mvrkpx`.
-   Version name and version code match the intended release.
-   Stable release APK is signed with the configured release
    certificate.
-   Debug-signed APK is never published as a stable release.
-   APK file exists and is installable.
-   SHA-256 is recorded from the actual artifact.

If signing secrets are unavailable, report release signing as blocked.
Do not publish an unsigned or debug-signed APK as stable.

## 8. Physical-device test matrix

After building and installing the APK on a real Android phone, test and
record each item:

1.  App installs and launches without crashing.
2.  Home screen renders correctly.
3.  Guide screen renders correctly.
4.  English language labels render correctly.
5.  Hindi language labels render correctly.
6.  Session-cookie active label appears only when a session cookie
    actually exists.
7.  Session-cookie none label appears when no cookie exists.
8.  CAPTCHA challenge is displayed accurately when returned by the
    portal.
9.  User-entered CAPTCHA submission is handled without fabricated
    tokens.
10. Failed CAPTCHA is reported as rejected, not as a network reset.
11. WebView opens the official Jamabandi domain.
12. Portal navigation and redirects remain restricted to approved hosts
    where applicable.
13. User-assisted document import works and validates file type/size
    safely.
14. Backend TCP failure displays the correct diagnostic stage and
    correlation ID.
15. App remains usable through browser/WebView flow when backend
    fetching is unavailable.
16. App does not display fake government records or false success
    messages.

For every item, record `PASS`, `FAIL`, `BLOCKED`, or `NOT_TESTED`, plus
device/Android version and evidence. Do not mark a test as passed based
only on source inspection.

## 9. Release versioning

Before changing versions, inspect the actual repository baseline.

If the repository is still at v1.1.22 / versionCode 24, set:

-   `package.json`: `1.1.23`
-   `app/build.gradle.kts`: `versionName = "1.1.23"`
-   `app/build.gradle.kts`: `versionCode = 25`

If the repository has already advanced, do not downgrade or overwrite a
newer version. Increment from the actual latest version using the
project's established versioning convention.

Keep signing configuration and secrets unchanged unless a specific
verified issue requires a change.

## 10. CI workflow repair and validation

Inspect `.github/workflows/android-release.yml` and any other Android
workflows.

Verify that:

-   CI checks out the intended commit.
-   JDK 21 and Android SDK are configured.
-   Gradle wrapper is executable.
-   Unit tests and lint run before packaging.
-   Build failures stop release publication.
-   Release signing secrets are required for stable releases.
-   `apksigner` rejects debug certificates for stable release.
-   `aapt2` metadata matches package/version expectations.
-   Debug APKs, if built, are CI-only artifacts and never stable
    releases.
-   Signing keystore is cleaned up after the job.
-   Logs never print secrets or private key material.

Run the workflow and inspect the actual job logs. Do not treat a
workflow file edit as proof that CI passed.

## 11. Required automated tests

Add or update tests for:

-   `AppStrings` completeness and English/Hindi mappings.
-   Session cookie active/inactive label mapping.
-   Stamp Duty offline capability status.
-   Unknown capability status fallback.
-   Cross-platform catalog ID/order/URL/status parity.
-   No offline module represented as `verified_live`.
-   Session encryption key validation.
-   Fail-closed external session-store configuration.
-   Diagnostic classification for DNS/TCP/TLS/HTTP failures.
-   Existing CAPTCHA state transitions and no-replay protections.

Run the full existing TypeScript test suite and Android unit tests. Do
not delete or weaken tests simply to obtain a green run.

## 12. Suggested implementation order

### Phase 1 --- Critical Kotlin compile repair

Fix the missing `AppStrings` properties and localization
implementations. Run Kotlin compilation and tests immediately.

### Phase 2 --- Capability status correction

Introduce/use an offline-only status for Stamp Duty and audit all module
status labels.

### Phase 3 --- Cross-platform parity

Update Android catalog parsing, UI labels, translations and parity
tests.

### Phase 4 --- Backend/session safety audit

Verify single-instance limitations, encryption configuration,
fail-closed behavior and health reporting.

### Phase 5 --- Android verification

Run Gradle tests/lint, build APK, install on device and complete the
physical-device matrix.

### Phase 6 --- Connectivity and authorization

Retest diagnostics. Preserve WebView/import flow. Do not attempt
unauthorized access or bypass restrictions.

### Phase 7 --- Release readiness

Increment version only after confirming baseline, validate signing, APK
metadata, checksum and CI workflow.

------------------------------------------------------------------------

## 13. Definition of done

The v1.1.23 repair is complete only when all applicable conditions are
satisfied:

-   [ ] No unresolved Kotlin references.
-   [ ] `:app:compileDebugKotlin` succeeds.
-   [ ] Android unit tests pass.
-   [ ] Android lint passes, or every remaining issue is explicitly
    documented and accepted.
-   [ ] TypeScript typecheck passes.
-   [ ] Production web build passes.
-   [ ] ESLint passes.
-   [ ] Full TypeScript tests pass.
-   [ ] Stamp Duty is clearly labelled offline/local, not live.
-   [ ] Android and web catalogs are in parity.
-   [ ] Unknown statuses safely fall back to not tested.
-   [ ] No fabricated CAPTCHA tokens or government records exist.
-   [ ] Session architecture accurately reports single-instance
    limitations.
-   [ ] No unauthorized portal access or CAPTCHA bypass is implemented.
-   [ ] Debug APK is install-tested on a physical device.
-   [ ] Release APK is signed and verified, if release secrets are
    available.
-   [ ] Package ID and version metadata are verified from the actual
    APK.
-   [ ] CI results are linked in the final report.
-   [ ] Every untested or blocked item remains explicitly marked as
    such.

A blocked external dependency does not justify fake completion. If NIC
authorization, Cloud Run egress approval, Redis credentials, Firebase
configuration, signing secrets, or a physical device are unavailable,
identify the blocker and provide the exact next action.

## 14. Mandatory final delivery report

Return a structured report containing:

1.  Actual baseline commit and branch (if available).
2.  Final commit SHA.
3.  Version name, version code and application ID.
4.  Files created, modified and removed.
5.  Exact Kotlin compiler failure and repair.
6.  English/Hindi localization test evidence.
7.  Stamp Duty status correction and module capability audit.
8.  TypeScript test count and result.
9.  Android unit test and lint results.
10. APK build path/artifact link, if actually produced.
11. APK signature, certificate identity, package metadata and SHA-256,
    if verified.
12. Physical-device test matrix with evidence.
13. Cloud Run diagnostic stages and correlation ID.
14. Session-store mode and whether shared persistence is genuinely
    configured.
15. NIC Haryana authorization status (draft/submitted/approved/denied;
    never assume).
16. Remaining blockers and exact next steps.

**Final instruction:** Work on the existing repository, fix the verified
failures first, preserve all functioning features, and report only
results supported by actual commands, test output, CI logs, device
evidence or written authorization. Never claim an Android build, live
portal fetch, production deployment or release artifact succeeded unless
it was actually verified.
