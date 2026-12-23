# JAMABANDI — PART 8: FINAL TESTING & PRODUCTION RELEASE

**Repository:** `Shubham312600/Jamabandi-`  
**Target branch:** `main`

## Mission
Verify the completed application end-to-end and produce a trustworthy release. This is a verification gate, not a feature-expansion phase.

## Freeze and baseline
Fetch latest SHA; review Parts 1–7 reports and unresolved items; ensure clean working tree and no unreviewed conflicts; record versionName, versionCode, applicationId and signing identity. Freeze scope. Do not change app identity/signing key.

## Automated testing
Run Kotlin/JVM unit tests, Android UI/instrumented tests, Room migration tests, portal/parser/security tests, TypeScript/backend tests, lint/static analysis, dependency scans and web production build. Record exact commands/environment/results. Never skip or weaken failing tests.

## End-to-end journeys
Test fresh install, first launch, language switching, navigation, every advertised module, portal opening, CAPTCHA/auth, verified native lookup, offline/timeouts/connection reset, saving records, PDF open/rename/move/share/delete, Vault after restart, calculators, theme/font scaling/accessibility and upgrade from previous supported release.

Use synthetic records unless lawful user test data is explicitly provided. Never put personal land records in test artifacts.

## Device matrix
Test representative supported Android versions, small/current phones and tablets if supported. Check install/upgrade, back, keyboard, network transitions, rotation, storage full/permission denial, Hindi, background behavior, crash and ANR. Do not claim device testing if only CI/emulator ran.

## Live portal verification
For each `verified_live` module, make a real authorized request and record date/time, environment, sanitized evidence and actual fields. Respect CAPTCHA/auth. If network or authorization is blocked, mark it honestly and preserve WebView access.

## Release artifact
Build intended release APK/AAB; verify applicationId, version, signature certificate and established release identity; ensure not Debug; compute SHA-256; install and smoke-test; verify upgrade compatibility, permissions and artifact size. Never expose signing secrets.

## CI/release gate
Require tests and lint before publication. Publish only the verified signed artifact. Use immutable names with version/code, preserve reports, least-privilege workflow permissions and trusted branches only.

## Go/no-go
Release only if required tests pass, no release-blocking crash/security issue remains, identity/signature are verified, critical journeys and upgrade tests pass, limitations are documented and artifact is installed/smoke-tested in a supported environment. Otherwise issue NO-GO and fix blockers.

## Deliverables
Create `docs/PART_8_FINAL_RELEASE_REPORT.md`, release notes, test matrix, limitations, CI link, artifact link/size/SHA-256 and explicit GO/NO-GO decision. Distinguish source implementation, automated tests, emulator/device verification, live portal verification and publication. Never call a started workflow a successful release.
