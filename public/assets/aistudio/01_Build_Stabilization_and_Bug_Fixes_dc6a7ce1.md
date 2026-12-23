# JAMABANDI — PART 1: BUILD STABILIZATION & BUG FIXES

**Repository:** `Shubham312600/Jamabandi-`  
**Environment:** Google AI Studio. Work in the existing repository; do not replace it with a new app.

## Mission
Stabilize the current Android/Kotlin, Gradle, TypeScript/backend and CI code before adding features.

## Required inspection
1. Fetch latest `main`, record commit SHA, versionName, versionCode and applicationId.
2. Inspect the latest 10 GitHub Actions runs, all failed job logs, recent commits and last successful release.
3. Inspect Gradle wrapper, root/app build files, package manifests/lockfiles, source sets, manifests, tests and release workflow.
4. Compare the latest failing commit with the last known successful commit.
5. Inventory existing features and tests before editing.

## Known regressions to re-check
Earlier builds reported an oversized `AppStrings` constructor causing `ClassFormatError`; a subsequent map-backed conversion accidentally emptied multiline `howToSteps` and `glossaryTerms` collections. Later changes restored these collections. Verify the current source and tests; do not assume the fixes remain correct.
- Confirm all English/Hindi string properties are initialized.
- Confirm guide steps and glossary entries are complete in both languages.
- Check duplicate/missing map keys, wrong types and unresolved property references.
- Confirm the implementation avoids oversized JVM constructor/method signatures.

## Audit and repair
Inspect Kotlin compilation, Compose state/lifecycle, coroutines, null handling, Room entities/DAOs/migrations, resources, manifest, Gradle/dependency compatibility, TypeScript types, backend routes, error handling and CI.
Search for TODO/FIXME, placeholders, empty handlers, swallowed exceptions, fake results and unreachable code. Classify each finding; do not blindly delete markers.

## Build/test gates
Run actual repository commands for dependency install, TS tests, web build, lint, Android unit tests, Android lint, debug assembly and release assembly/signature verification where supported. If JDK/SDK/secrets are unavailable, state exactly what cannot be run and rely on CI for that check.

## Rules
- Never delete tests, weaken assertions or skip failures just to obtain green CI.
- Add regression tests for every repaired defect.
- Preserve user data, app identity and signing configuration.
- Do not bump versions without a release reason.
- Never commit signing keys, tokens or credentials.
- Do not publish a Debug APK as stable.

## Acceptance criteria
All known failures have root causes; unit tests and lint pass; backend/web checks pass; debug/release assembly succeeds in a supported environment; package identity and signing are verified; no working feature was silently removed.

## Deliverable
Create `docs/PART_1_BUILD_STABILIZATION_REPORT.md` with baseline/fix commits, exact root causes, changed files, commands/results, CI links, blockers and unverified items. A source edit is not proof of a successful build.
