# Jamabandi --- Single-User Repair & Upgrade Plan

**Repository:** `Shubham312600/Jamabandi-`\
**Audit baseline:** `main` at
`e10bab686f8a0c1b80d36ef13d103a5f26c46340`\
**Observed app version:** `3.0.8` · **Android versionCode:** `75`\
**Target:** Existing Android app, web UI and backend, developed through
Google AI Studio.

## 1. Important decision: the AI is for one owner

The AI assistant is intended for your personal use, not as a public
multi-user service. This changes the recommended architecture:

-   Do not spend time building multi-tenant accounts, organization
    roles, public onboarding or enterprise infrastructure.
-   Do not make Redis, Kubernetes or a distributed quota service
    mandatory for a genuinely single-instance deployment.
-   A simple owner-only access gate is sufficient when the backend is
    remotely reachable.
-   Keep provider API keys on the backend. Never embed them in the
    Android APK, `BuildConfig`, browser bundle or logs.
-   Keep sensible request, tool-call and spending limits to prevent
    accidental loops or unexpected provider bills.
-   An in-memory quota is acceptable for one process if its
    reset-on-restart limitation is documented. Use
    provider/account-level spending limits as the hard financial
    safeguard.
-   The AI identity and Jamabandi portal session are separate concerns.
    Single-user AI does not remove the need for correct portal cookies
    and session handling.

## 2. Audit context and limitations

The audit reviewed key Android, backend, AI, portal, Firestore, backup
and GitHub Actions source files. The latest observed Actions run, Build
#102, passed all three jobs. That confirms the checked workflow passed;
it does **not** prove that live portal fetching, every screen, or every
production integration works.

Historical diagnostics recorded DNS success but TCP port 443 timeouts
from the backend environment. Re-test from the actual deployment before
claiming the portal is reachable. Do not treat historical results as
current.

This is a source-review repair plan, not a claim that every runtime bug
has already been reproduced.

## 3. Priority order

  -----------------------------------------------------------------------
  Priority                Workstream              Outcome
  ----------------------- ----------------------- -----------------------
  P0                      Portal capability truth No false connected or
                          and live-fetch          successful states
                          diagnostics             

  P0                      Single-user AI privacy  Private AI and
                          and cost safeguards     protected provider keys

  P0                      Portal session and      Recoverable multi-step
                          cookie correctness      fetches

  P1                      Nakal OCR and           Traceable,
                          structured extraction   evidence-based analysis

  P1                      Rich AI response        Tables, charts,
                          renderer                workflows and citations

  P1                      Backup, restore and     No accidental loss or
                          local-data checks       exposure

  P1                      Android emulator        Catch UI failures
                          regression tests        before release

  P2                      Image/video generation  Real provider-backed
                          integrations            generation

  P2                      Release workflow and    Reproducible, truthful
                          documentation           releases
  -----------------------------------------------------------------------

------------------------------------------------------------------------

# Part A --- Fix existing functionality

## 4. P0: Make portal status truthful

**Inspect:** `PortalCatalog.kt`, `src/data/catalog.ts`,
`src/server/portalEngine.ts`, `AspNetPortalClient.kt`, Smart Fetch
status UI and catalog parity tests.

A module being implemented in code does not prove the official portal is
reachable or that a lookup succeeded. A configured URL, successful DNS
lookup or started request must never be shown as a successful session.

Implement separate status fields:

-   `implementationStatus`: `implemented`, `partial`, `not_implemented`
-   `networkStatus`: `reachable`, `unreachable`, `unknown`
-   `sessionStatus`: `active`, `expired`, `not_started`, `unknown`
-   `captchaStatus`: `not_required`, `required`, `user_input_required`,
    `submitted`, `accepted`, `rejected`, `expired`, `unknown`
-   `lastCheckedAt`, `lastSuccessfulFetchAt`
-   `lastErrorCode` and safe user-readable `lastErrorMessage`
-   `sourceUrl` and `requiresManualUserAction`

Only show **Connected / Ready to fetch** after a real session check
confirms the expected portal response.

A successful fetch must verify: 1. The destination host is allowlisted.
2. The request completes within its timeout. 3. The response is from the
expected official host. 4. The response is not a CAPTCHA, login,
maintenance or error page mistaken for data. 5. Required fields are
present and parsed successfully. 6. The result is tied to the selected
module and search parameters.

If the portal is unavailable, show a retryable error and keep Official
Portal and Local Import usable. Never bypass CAPTCHA, OTP, login or
other portal access controls.

**Tests:** DNS failure, TCP timeout, TLS failure, HTTP errors,
maintenance page, CAPTCHA, expired session, unexpected redirect/host,
malformed HTML, valid empty result versus failed result, valid result,
and manual CAPTCHA completion followed by resuming the same operation.

**Done when:** No green connected/ready state can appear merely because
a URL exists or a request has started.

## 5. P0: Stabilize portal sessions and cookies

**Inspect:** `src/server/sessionStore.ts`, `src/server/cookieJar.ts`,
`src/server/portalEngine.ts`, `src/server/resilientFetcher.ts`, native
portal client and WebView integration.

For a genuinely single-instance deployment, an in-memory session store
may be acceptable if its limitations are explicit. If sessions must
survive backend restarts, use a small encrypted persistent store. Do not
introduce Redis solely for a one-owner app.

Required behavior: - Scope cookies to the official Jamabandi host and
permitted subdomains only. - Preserve domain, path, expiry, Secure,
HttpOnly and SameSite behavior. - Never log cookie values, session IDs,
CAPTCHA answers or authorization headers. - Prevent two operations for
the same session from interleaving incorrectly. - Bound lock waits and
return useful timeout errors. - Expire stale sessions and locks. -
Handle restart by marking the session as needing refresh. - Never copy
WebView cookies to unrelated hosts. - Keep CAPTCHA completion manual.

**Tests:** Host-only and domain cookies, path matching, Secure handling,
expiry/deletion, multiple Set-Cookie headers, refresh, same-session
concurrency, separate sessions, lock timeout and restart recovery.

**Done when:** An expired or lost session produces a clear recovery
state, not corrupted data or a false success.

## 6. P0: Private single-user AI access and spending safeguards

**Inspect:** `src/server/aiAgent.ts`, `src/server/aiQuota.ts`,
`server.ts`, `.env.example`, Android AI repository and Settings.

Use a lightweight owner-only access mechanism suitable for the actual
deployment. Do not build a multi-user account platform.

Required safeguards: - Provider API keys remain backend-only. - No real
`.env` files or secrets committed to Git. - No provider key in Android
resources, `BuildConfig`, JavaScript bundles or logs. - Protect remotely
reachable AI endpoints with an owner-only access gate. - Use HTTPS for
remote traffic. - Set request-size limits and timeouts. - Bound agent
steps, tool calls, retries, image dimensions, video duration and output
size. - Add a hard provider/account spending limit. - Prevent recursive
tool calls and unbounded retries. - Provide a visible **Stop
generation** action. - Redact secrets and private land-record content
from routine logs. - Let the owner clear AI history and generated
assets.

Review `AI_REQUIRE_AUTH`, `SESSION_STORE_MODE` and related environment
defaults. Local development may allow requests only when bound to
localhost or otherwise isolated from remote access. Do not silently
leave a remotely reachable AI endpoint public.

**Tests:** unauthorized request rejected, owner request accepted, no
provider key returned to client, request-size/time limits, max tool
steps, quota exhaustion, cancellation, and errors without stack traces
or secrets.

**Done when:** Only the owner can reach a remotely deployed AI endpoint,
and accidental agent loops cannot create unlimited provider usage.

## 7. P1: Improve Nakal OCR and land-record intelligence

**Inspect:** OCR/Nakal parsing modules, `src/shared/aiTypes.ts`,
`AiModels.kt`, AI tool registry, import and export flows.

For every extracted field, retain: - Original document name. - Page
number. - Source text or bounding region when available. - Normalized
value. - OCR confidence. - User correction, if any. - Whether the value
was directly present or derived.

Support extraction of owner/person names, Khewat, Khatauni, Khasra, land
area and units, share/portion entries, mutation references, dates,
remarks, village, tehsil and district.

Correctness rules: - Never invent missing names, numbers, area, shares
or mutation entries. - Use **Not found in document** when evidence is
absent. - OCR confidence is not legal certainty. - Do not claim legal
ownership, title validity or document authenticity. - Show the source
page beside important extracted fields. - Mark calculations as derived
and show the formula. - Let the owner correct OCR before saving. -
Preserve the original uploaded file unchanged.

### Record comparison

Allow selection of two saved Nakals; align normalized identifiers;
highlight added, removed and changed values; show both source pages;
separate textual differences from AI explanations; and export a
comparison report.

**Tests:** Hindi, English and mixed scripts; blurry/rotated scans;
multipage PDFs; duplicate pages; missing fields; similar names; Indian
number formats; area conversions; conflicting OCR candidates; corrected
values; and absent source text.

**Done when:** Every important factual claim can be traced to a document
page or is explicitly marked as explanation/calculation.

## 8. P1: Build a safe rich AI response renderer

**Inspect:** `RichMessageRenderer.kt`, `AiAssistantScreen.kt`, web chat
renderer and shared AI response types.

Support validated response blocks: - Headings and paragraphs. - Bold,
italic, underline and approved semantic color tokens. - Bulleted and
numbered lists. - Mobile-scrollable tables. - Statistic cards. - Bar,
line and pie charts backed by structured data. - Step-by-step workflows
and timelines. - Info, success, warning and error notices. - Source
citations and document page references. - Image and video previews. -
Code/formula blocks where relevant. - Expandable details and
copy/share/export actions.

Keep the Jamabandi soft-blue, white and turquoise theme. Use semantic
colors consistently; do not color text randomly. Ensure Hindi
typography, font scaling, contrast, scrolling and aspect ratios work on
mobile.

Do not render arbitrary model-generated HTML or JavaScript. Validate
every block against a typed schema. Unknown blocks must safely fall back
to text.

Example shared schema:

``` ts
type RichBlock =
  | { type: "heading"; level: 1 | 2 | 3; text: string }
  | { type: "paragraph"; spans: TextSpan[] }
  | { type: "table"; columns: string[]; rows: string[][] }
  | { type: "chart"; chartType: "bar" | "line" | "pie"; data: ChartData }
  | { type: "workflow"; steps: WorkflowStep[] }
  | { type: "timeline"; events: TimelineEvent[] }
  | { type: "notice"; tone: "info" | "success" | "warning" | "error"; text: string }
  | { type: "image"; assetId: string; alt: string }
  | { type: "video"; assetId: string; alt: string }
  | { type: "citation"; sourceId: string; page?: number };
```

**Tests:** large tables, empty/invalid charts, long paragraphs, Hindi
text, missing assets, malformed JSON, unknown blocks, accessibility
scaling, copy/export, rotation and process recreation.

**Done when:** Rich responses render consistently on Android and web
without unsafe executable content or crashes.

## 9. P1: Verify backup, restore and local storage

**Inspect:** `AndroidManifest.xml`, `backup_rules.xml`,
`data_extraction_rules.xml`, Room database, file storage and export
code.

-   Inventory every location used for records, PDFs, OCR text,
    preferences and portal data.
-   Verify backup exclusions against actual paths.
-   Decide which non-sensitive preferences may be backed up.
-   Exclude portal cookies, tokens, provider credentials and temporary
    CAPTCHA data.
-   Test every supported Room migration.
-   Add owner-controlled encrypted export/restore if device transfer is
    needed.
-   Show a restore preview and detect duplicates.
-   Never overwrite saved records silently.

**Tests:** backup exclusions, each migration, empty-database restore,
duplicate restore, interrupted restore, large attachments, upgrade
without data loss, and clearing temporary session data without deleting
saved records.

**Done when:** App updates do not lose saved records, and private
session data is not included in device backup.

## 10. P1: Add Android UI regression tests

The current workflow passing compilation and unit tests does not verify
real mobile interactions. Add emulator instrumentation tests for:

-   App launch and bottom navigation.
-   Half-screen drawer open/close, width, outside tap and Android Back.
-   Smart Fetch module, district and search-type selection.
-   Portal loading, connected, unreachable, CAPTCHA, expired and retry
    states.
-   AI rich response blocks and Stop generation.
-   Nakal import, viewer and PDF export.
-   Settings and preference persistence.
-   Web Portal navigation and WebView recovery.

Cover a small phone, standard phone and large phone, plus the minimum
and current supported Android API levels. Test Hindi text, font scaling,
keyboard overlap, rotation and gesture navigation.

**Done when:** Unit tests, lint, emulator UI tests and a physical-device
smoke test pass before release.

## 11. P1: Add a private diagnostics screen

Show: - App version and versionCode. - Backend health without secrets. -
AI provider configured/unconfigured status. - AI latency and last error
category. - Jamabandi DNS/TLS/HTTP reachability. - Portal session
status. - Last successful fetch. - Local database and storage status. -
Last synchronization attempt. - Feature capability status.

Add **Copy diagnostic report** with automatic redaction. Never include
cookies, bearer tokens, API keys, CAPTCHA data or full land-record
contents.

## 12. P2: Configure real image and video generation

The audit baseline indicates image and video providers are not
configured. Do not show these features as operational until end-to-end
provider tests pass.

### Image

-   Backend-only provider interface and credentials.
-   Text-to-image and image editing where supported.
-   Aspect ratio and quality selection.
-   Progress, cancellation and error states.
-   Save locally and optionally export to Drive.
-   History and delete action.
-   Usage/cost visibility where provider data permits.

### Video

-   Provider interface and capability check.
-   Text-to-video and image-to-video only where supported.
-   Prompt, duration, aspect ratio and quality.
-   Progress polling/callbacks.
-   Cancellation where supported.
-   Download and playback.
-   File-size warnings and optional Drive export.

Never simulate an output. If no provider is configured, display **Not
configured** with setup guidance. Keep generated media separate from
original land-record documents and follow provider terms and applicable
law.

------------------------------------------------------------------------

# Part B --- Build, release and documentation

## 13. Build and dependency checks

Run: 1. Lockfile consistency check. 2. TypeScript type checking. 3.
Backend unit and integration tests. 4. ESLint. 5. Web production build.
6. Android unit tests. 7. Android lint. 8. Android emulator
instrumentation tests. 9. Dependency vulnerability review. 10. Release
APK/AAB build and artifact validation.

Do not upgrade Kotlin, Compose, Gradle, AGP or major libraries as a side
effect of unrelated repairs. Make compatibility upgrades separately.

Preserve app ID and signing configuration. Synchronize `package.json`
version and Android `versionName`; increment `versionCode` for a
release. Never publish a Debug APK as stable.

## 14. GitHub Actions release gate

Use explicit stages: checkout/toolchain, dependency install with
lockfile enforcement, typecheck, backend tests, lint, web build, Android
unit tests, Android lint, emulator tests, release build, artifact
validation and upload.

Do not let a cache skip required tests. Preserve logs and test reports
on failure. No stable artifact should be published unless all required
stages pass.

## 15. Documentation to maintain

-   `README.md` --- architecture, local development and build.
-   `docs/ARCHITECTURE.md` --- Android, web, backend, portal and AI
    boundaries.
-   `docs/PORTAL_CAPABILITY_MATRIX.md` --- module status and
    verification date.
-   `docs/AI_PRIVATE_DEPLOYMENT.md` --- owner-only AI and secret
    handling.
-   `docs/NAKAL_EXTRACTION.md` --- fields, provenance and limitations.
-   `docs/RELEASE_CHECKLIST.md` --- release gates.
-   `docs/KNOWN_LIMITATIONS.md` --- verified limitations.

Keep the NIC Haryana authorization request marked as a draft until
actually submitted and authorization is received.

------------------------------------------------------------------------

# Part C --- Google AI Studio implementation prompt

## 16. Instructions for the coding agent

Paste this section into Google AI Studio with the plan:

> Work in the existing `Shubham312600/Jamabandi-` project. Do not create
> a replacement application.
>
> The AI assistant is for one primary owner. Do not build unnecessary
> multi-tenant infrastructure, organization roles, Redis clusters or
> public onboarding. Still protect remotely reachable endpoints,
> provider keys, private documents and portal sessions.
>
> First inspect the current branch, files and tests. This audit baseline
> may have changed; confirm each file exists and do not blindly apply
> stale line numbers or code snippets.
>
> Implement P0 first: portal capability truth, session correctness,
> private AI access and spending safeguards. Then implement Nakal
> extraction, rich response rendering, storage verification and emulator
> tests.
>
> Preserve the app ID, signing configuration, navigation, existing
> working features and Jamabandi soft-blue/white/turquoise theme. Do not
> redesign unrelated screens.
>
> Never fabricate portal connectivity, land records, OCR values,
> generated media, test results or successful operations. Unconfigured
> or unverified features must be labelled accurately.
>
> Use official portal access only. Never bypass CAPTCHA, OTP, login,
> rate limits or other access controls.
>
> Keep provider API keys on the backend. Do not expose them in Android
> code, web bundles, logs, diagnostic exports or Git history.
>
> Make small, reviewable changes. Run focused tests after each
> workstream, then the full relevant test suite. Fix regressions before
> continuing.
>
> Do not change version numbers until a release candidate is ready. When
> changing them, synchronize package and Android versions, increment
> versionCode and preserve signing configuration.
>
> At completion, report exact files changed, behavior changed, tests
> actually run, results, remaining failures, unverified behavior,
> required secrets/configuration and manual device checks. Never claim a
> test passed if it was not run.

------------------------------------------------------------------------

# Part D --- Execution checklist

## 17. Phased checklist

### Phase 1 --- Reliability and privacy

-   [ ] Re-test portal connectivity from the actual backend environment.
-   [ ] Implement accurate portal capability and connection states.
-   [ ] Verify URL allowlisting and redirect handling.
-   [ ] Verify cookie jar semantics.
-   [ ] Verify session locking and expiry.
-   [ ] Decide whether single-instance in-memory sessions are
    sufficient.
-   [ ] Add owner-only access for remotely reachable AI endpoints.
-   [ ] Confirm provider keys are backend-only.
-   [ ] Add agent-step and tool-call limits.
-   [ ] Add provider-level spending safeguards.
-   [ ] Redact sensitive diagnostics and logs.

### Phase 2 --- Land-record intelligence

-   [ ] Test OCR on real Hindi/English Nakals.
-   [ ] Add field-level provenance and confidence.
-   [ ] Prevent unsupported field inference.
-   [ ] Add editable extraction review.
-   [ ] Add two-record comparison.
-   [ ] Add source-linked PDF report export.
-   [ ] Test calculations and unit conversions.

### Phase 3 --- Rich AI experience

-   [ ] Finalize validated response schema.
-   [ ] Implement Android rich renderer.
-   [ ] Implement web renderer using the same schema.
-   [ ] Add tables, charts, timelines and workflows.
-   [ ] Add citations and page references.
-   [ ] Add safe image/video cards.
-   [ ] Add cancellation and retry states.
-   [ ] Add renderer and accessibility tests.

### Phase 4 --- Storage and testing

-   [ ] Audit private storage paths.
-   [ ] Validate backup exclusions.
-   [ ] Test Room migrations.
-   [ ] Test encrypted export/restore.
-   [ ] Add emulator instrumentation suite.
-   [ ] Add drawer and Smart Fetch UI regression coverage.
-   [ ] Add WebView and portal recovery tests.

### Phase 5 --- Creative generation and release

-   [ ] Select and configure an image provider.
-   [ ] Verify text-to-image end-to-end.
-   [ ] Verify image editing if supported.
-   [ ] Select and configure a video provider.
-   [ ] Verify generation and playback end-to-end.
-   [ ] Add cost, duration and file-size limits.
-   [ ] Update release workflow and documentation.
-   [ ] Run complete release gate.
-   [ ] Perform physical-device smoke test.

## 18. Definition of done

The work is complete only when:

1.  Portal status reflects actual verified connectivity.
2.  Failed/expired sessions recover without corrupting fetches.
3.  Remotely deployed AI access is private to the owner.
4.  Provider keys never reach the client.
5.  Agent loops and accidental spending are bounded.
6.  Nakal facts have source-page provenance or are marked
    unavailable/derived.
7.  Rich AI responses render safely on Android and web.
8.  Saved records survive supported app upgrades.
9.  Backup exclusions match actual storage paths.
10. Android emulator UI tests pass.
11. Backend, web and Android checks pass.
12. Release metadata is synchronized.
13. No feature is called operational without end-to-end verification.

## 19. Final recommendation

Do not turn this into a large public platform. Keep the backend simple
and private for one owner, while making the portal session, data
pipeline, AI reasoning, document extraction and user-facing status
dependable.

**Recommended order: Portal reliability → private AI and cost control →
Nakal intelligence → rich AI responses → automated UI tests →
image/video generation.**
