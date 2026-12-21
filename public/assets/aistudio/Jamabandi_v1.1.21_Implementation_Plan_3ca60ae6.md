# JAMABANDI v1.1.21 — IMPLEMENTATION PLAN

**Repository:** `Shubham312600/Jamabandi-`  
**Baseline:** v1.1.20 / versionCode 22  
**Target:** v1.1.21 / versionCode 23  
**Environment:** Google AI Studio

## 1. Mission

Continue from the existing v1.1.20 codebase. Do not rebuild the app or replace the repaired portal engine.

Complete:
1. Android catalog capability parity.
2. Android compilation and physical-device verification.
3. WebView, CAPTCHA, cookie and session continuity testing.
4. An authorized route for any server-side access to `https://jamabandi.nic.in/`.
5. Real Nakal end-to-end verification, where permitted.
6. Shared session storage before multi-instance Cloud Run use.
7. Signed and verified v1.1.21 release candidate.

**Truthfulness rule:** A build, unit test, simulated test, health endpoint, DNS lookup, or portal page display does not prove live record retrieval. Never show mock records or claim a module is live without a successful, repeatable, authorized end-to-end test.

## 2. Baseline audit and non-regression

Before editing:
- Inspect the current branch, commit, version metadata, package scripts, Gradle configuration, CI workflow, and v1.1.20 changes.
- Confirm `package.json` is 1.1.20 and Android `versionCode` is 22. If not, report the discrepancy before changing anything.
- Inspect the existing catalog, shared types, portal engine, cookie jar, session store, diagnostics, LiveLookup/Portal screens, and Android `PortalCatalog.kt`, backend models, client, screen and ViewModel.
- Run current tests, typecheck, lint and production build; record baseline output.
- Preserve signing configuration, secrets, existing screens, routes and working features.
- Find actual source paths and commands; do not assume paths or invent scripts.
- If a test cannot run due to missing JDK, SDK, device, credentials or authorization, mark it BLOCKED / NOT RUN, never PASS.

Do not add fake APIs, fabricated records, synthetic CAPTCHA tokens, undocumented endpoints, or fake success states. Do not change portal URLs without evidence.

## 3. Phase 1 — Android catalog parity

Bring `PortalCatalog.kt` into parity with `src/data/catalog.ts`.

Required fields:
- `capabilityStatus`
- `requiresCaptcha`
- `requiresAuth`
- `lastVerifiedAt`
- `statusNote`

Requirements:
- Reuse the existing `ModuleCapabilityStatus` values and types.
- Keep module IDs, labels, URLs, access methods and ordering consistent.
- Safely handle unknown/future status values; never map unknown values to `verified_live`.
- Derive displayed status from actual catalog/API data, not hardcoded assumptions.
- Add parity tests covering all module IDs, status mappings, CAPTCHA/auth flags and unknown values.
- Ensure configuring a native fetcher does not automatically imply live capability.

**Acceptance:** Android and TypeScript catalogs match, and a test detects future drift.

## 4. Phase 2 — Android build and physical-device testing

Use the repository's Gradle wrapper and configured JDK/Android SDK.

Build checks:
- Run available Gradle compile, test and lint tasks.
- Fix Kotlin compilation, serialization, exhaustive `when`, manifest and dependency issues.
- Verify application ID, version name/code, SDK settings and signing configuration.
- Do not weaken release signing or modify signing secrets.

Physical-device test matrix:
1. Install and launch the app.
2. Navigate all existing screens.
3. Open the official Jamabandi portal in WebView.
4. Verify HTTPS origin/domain handling.
5. Open the Nakal workflow.
6. Confirm the real portal CAPTCHA is shown when required.
7. Submit user-entered CAPTCHA through the normal portal flow.
8. Verify accepted, rejected, expired and unknown CAPTCHA states.
9. Verify first-party session continuity across supported navigation.
10. Confirm third-party cookies remain disabled unless a documented requirement is tested and justified.
11. Test back navigation, rotation, background/resume and network switching.
12. Test offline, slow network, DNS failure, timeout, HTTP error and maintenance states.
13. Confirm logs do not expose cookies, CAPTCHA answers, personal records or sensitive headers.
14. Test document/PDF import or viewing if included.

Record device model, Android version, app build, steps, expected/actual result and PASS/FAIL/BLOCKED. Sanitize screenshots and logs. Do not capture real landowner data, plot identifiers, CAPTCHA answers or session cookies.

**Acceptance:** Android build succeeds; app installs and launches; WebView/CAPTCHA/session behavior is physically tested. Anything not tested remains explicitly marked NOT DEVICE TESTED.

## 5. Phase 3 — Authorized portal connectivity

### Known baseline from v1.1.20

- DNS resolution succeeds.
- Cloud Run TCP connection to port 443 times out.
- Failure occurs before an HTTP response.
- Phone Chrome/WebView connects directly through the phone's network.
- No server-side access permission or static-IP allowlisting has been established.

Re-run the existing diagnostics from the actual backend runtime. Record DNS, TCP, TLS, HTTP, redirect and response stages separately. Use bounded timeouts and low request rates.

Do not:
- Rotate IPs or use proxies, tunnels or residential IPs to evade restrictions.
- Bypass CAPTCHA, authentication, rate limits or access controls.
- Perform load testing or repeated aggressive probing.
- Assume a static egress IP will solve the timeout.

### Authorization request

Prepare an integration request for NIC Haryana / the authorized portal operator containing:
- App and developer identity.
- Purpose and user benefit.
- Requested modules and data fields.
- User-initiated versus scheduled request behavior.
- Expected volume and proposed rate limits.
- Data retention/deletion policy.
- Security controls and user consent.
- Cloud Run region and proposed fixed egress IP, if requested.
- Request for official API documentation, sandbox access, approved authentication, CAPTCHA policy and written network permission.

Do not claim authorization until written approval or official documentation is received.

### Decision paths

**Official API supplied:** Implement only the documented authorized interface.

**Server egress allowlisted:** Configure the approved Cloud Run networking design only after written approval. Re-test DNS → TCP → TLS → HTTP, then perform a low-volume user-initiated test.

**No approval / access remains unavailable:** Keep official portal WebView/browser-assisted access as the supported route. Offer user-directed document import where appropriate. Clearly mark server-side fetching unavailable, blocked or not tested.

**Acceptance:** Permission basis and actual access route are documented; no restrictions are bypassed; diagnostics accurately identify failure stages.

## 6. Phase 4 — Real Nakal end-to-end test

Start with `nakal` only. Do not expand to other modules until this passes.

Test procedure:
1. Use an authorized test case or a real user-initiated lookup with consent.
2. Open the official Nakal workflow.
3. Obtain the actual portal session and challenge.
4. Let the user solve CAPTCHA manually where required.
5. Submit once through the supported flow.
6. Preserve ASP.NET cookies and WebForms state.
7. Never blindly replay a submitted CAPTCHA or form POST.
8. Validate the HTTP response and parsed page structure.
9. Reject login pages, CAPTCHA pages, validation errors, maintenance pages, generic landing pages, empty responses and stale cached content as successful results.
10. Compare important fields against the official portal display/document.
11. Verify any returned PDF/document opens and its source is clear.
12. Record sanitized evidence only.

Data integrity:
- Never fabricate owner names, khasra numbers, areas, mutation details, dates or document references.
- Distinguish missing fields from empty values.
- Never convert parsing failures into successful empty results.
- Show source URL, retrieval time and verification state where appropriate.
- Follow applicable permission and retention requirements for sensitive land records.

A module may be marked `verified_live` only after a successful, repeatable, authorized end-to-end test with real portal data and validated parsing. Simulated tests do not qualify.

## 7. Phase 5 — Cloud Run session architecture

`InMemorySessionStore` is suitable only for constrained single-instance/test use. It is not shared across Cloud Run instances and loses state on restart.

Before multi-instance use:
- Inspect the existing `SessionStore` interface and call sites.
- Select a managed shared store (for example, managed Redis-compatible storage or a database) only after confirming availability, network connectivity, credentials and cost.
- Implement a production adapter behind the existing interface.
- Preserve TTL/expiry behavior.
- Use distributed locking or atomic operations; an in-process mutex does not coordinate separate instances.
- Ensure locks expire safely and cannot remain stuck.
- Bind sessions to authenticated owners; prevent cross-user access.
- Encrypt sensitive cookie/session envelopes.
- Never log cookies, CAPTCHA answers, land records or keys.
- Test concurrent operations through separate store clients, expiry, owner isolation, encryption, tamper rejection and process restart.
- Keep Cloud Run instance limits/concurrency conservative until shared storage is verified.

Secrets:
- Never commit secrets or put production secrets in `.env.example`.
- Use the platform's secret manager.
- Validate key format/length at startup.
- Fail closed if required encryption configuration is missing or invalid.
- Document rotation and session invalidation.

If shared storage is not configured, label deployment single-instance/test-only.

## 8. Phase 6 — Module-by-module verification

After Nakal passes, test each module independently.

| Module | Verification required |
|---|---|
| `nakal` | Authorized live lookup and validated result |
| `nakal_verify` | Official verification workflow |
| `girdawari` | Official Khasra Girdawari workflow |
| `mutation` | Official mutation status workflow |
| `court_cases` | Official court-case lookup |
| `deed` | Official deed document workflow |
| `appointment_slots` | Current official slots and session handling |
| `collector_rates` | Current rates and source date |
| `stamp_duty` | Offline calculation correctness; label as local calculator |
| `map` | Browser-only interactive map behavior |
| `deed_templates` | Official template listing/download |

For each module record access method, CAPTCHA/auth/permission requirements, last verification time, evidence, limitations and current `capabilityStatus`. Never infer that one module's success proves another module works.

## 9. Phase 7 — UI and diagnostics accuracy

Review all screens showing portal capability or fetch state.

- Distinguish official portal, browser-assisted lookup, native backend fetch and document import.
- Display actual module capability status.
- Explain when the user must solve CAPTCHA on the official portal.
- Show useful error stage and correlation ID.
- Never expose secrets or sensitive session data.
- Never display “Live”, “Verified”, “Fetched” or “Success” without evidence.
- Label cached data as cached and show retrieval date.
- Do not call a local parse or preview an official verification.

Suggested messages:
- “Browser access available — complete the lookup on the official portal.”
- “CAPTCHA required — enter the challenge shown by the official portal.”
- “Server connection unavailable — DNS succeeded, but the TCP connection timed out.”
- “Permission required — server-side access has not been authorized.”
- “Not tested — this module has not completed a live verification.”
- “Document imported — supplied by the user; not independently verified.”

Use the existing design system; do not redesign unrelated screens.

## 10. Phase 8 — Security and privacy

Audit:
- Session ownership and cross-user isolation.
- Session fixation/leakage.
- Cookie domain/path restrictions.
- HTTPS-only transport.
- Redirect allowlisting and sensitive-header stripping.
- SSRF protections.
- CAPTCHA handling and log redaction.
- Rate limiting and abuse controls.
- Request and HTML size limits.
- File/PDF size and content validation.
- Safe document storage and deletion.
- No unauthorized scraping or high-volume access.
- No secrets in Git.
- No real land-record data in fixtures, logs, screenshots or crash reports.

Add regression tests for issues found.

## 11. Phase 9 — Test and release gate

Inspect actual `package.json` scripts and Gradle tasks; do not invent commands. Run all available:
- TypeScript typecheck.
- ESLint.
- Production web/server build.
- Backend unit tests.
- Cookie jar, session/lock, diagnostics and resilient-fetcher tests.
- Catalog parity tests.
- Android unit tests, Gradle build and lint.

For v1.1.21:
- `package.json` version = `1.1.21`.
- Android `versionName` = `1.1.21`.
- Android `versionCode` = `23`.
- Preserve application ID unless a documented migration requires otherwise.
- Preserve signing configuration.
- Build using intended release signing.
- Verify APK signature, package name and version metadata.
- Ensure stable release workflow cannot publish a debug APK.
- Install release candidate on a physical device and smoke-test it.
- Generate checksums and retain build logs/artifact metadata.
- Do not publish stable release if signing or verification fails.

If Android toolchain is unavailable, provide exact commands for the user's configured environment and mark release BLOCKED until executed.

## 12. Execution order

1. Repository audit and baseline tests.
2. Android catalog parity and tests.
3. Android compile, lint and unit tests.
4. Physical-device WebView/CAPTCHA/session testing.
5. Authorized portal connectivity decision.
6. Authorized Nakal end-to-end test.
7. Shared Cloud Run session storage, if multi-instance deployment is intended and infrastructure is available.
8. Module-by-module verification.
9. Security/privacy regression tests.
10. Version bump and signed release candidate.
11. Final evidence-based delivery report.

If a phase is blocked, complete independent safe work and clearly report the blocker. Never fake completion.

## 13. Mandatory final delivery report

### A. Repository changes
Exact files created/modified/deleted, change summary, branch and commit if available.

### B. Android verification
JDK, Gradle, Android Gradle Plugin and SDK versions; build task/result; device and Android version; PASS/FAIL/BLOCKED test matrix; sanitized evidence.

### C. Portal connectivity
Runtime tested; DNS, TCP, TLS, HTTP and redirect results; permission evidence; correlation IDs; whether the request reached the portal application.

### D. Real module verification
For every module: status, test date, access method, CAPTCHA/auth requirements and whether real data was verified.

### E. Session architecture
Store implementation, single/multi-instance status, locking, encryption, secret configuration, restart/concurrency results.

### F. Test evidence
Exact commands, pass/fail counts, typecheck/build/lint results, tests not run and reasons.

### G. Release artifact
Version/versionCode, APK/AAB artifact reference, signature result, application ID, SHA-256 checksum and physical install/smoke test.

### H. Remaining blockers
Every incomplete item, reason, external action required and next step.

Use these evidence labels precisely: `IMPLEMENTED`, `UNIT_TESTED`, `SIMULATED`, `LIVE_VERIFIED`, `DEVICE_TESTED`, `DEPLOYED`, `NOT_TESTED`.

## 14. Google AI Studio instructions

Act as the senior Android/Kotlin, TypeScript, Node.js, Cloud Run, security and QA engineer for this existing repository.

- Inspect before editing.
- Implement phases in order, directly in the existing project.
- Preserve existing architecture and working features.
- Do not create a replacement app or parallel fetch engine.
- Do not remove or weaken security controls.
- Do not fabricate records, CAPTCHA tokens, endpoints, credentials, permissions or test results.
- Do not bypass government portal controls.
- Do not deploy or alter production infrastructure without explicit authorization and available credentials.
- Do not alter signing secrets or publish without passing release gates.
- After each phase, run relevant tests and report exact output.
- If blocked, explain why and continue only with independent safe tasks.
- Finish with the mandatory report in Section 13.

**Definition of done:** Compilation alone does not complete v1.1.21. Android behavior must be device-tested, live capability must be authorized and evidenced, and release signing must be verified. If government server access remains unavailable, retain the official WebView/browser-assisted workflow and honestly label server-side fetching blocked or unverified.
