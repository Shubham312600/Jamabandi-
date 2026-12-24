# Jamabandi --- Public Multi-User Repair, Security & Upgrade Plan

**Repository:** `Shubham312600/Jamabandi-`\
**Audit baseline previously reviewed:** `main` at
`e10bab686f8a0c1b80d36ef13d103a5f26c46340`\
**Previously observed app version:** `3.0.8` · Android `versionCode 75`\
**Target:** A public Android/web application where multiple independent
users can register, use, and test the Jamabandi AI assistant and related
app features.

> **Important correction:** This is a multi-user product. Do not
> implement the single-owner-only access model. Every user must have an
> independent identity, data space, AI history, files, portal session
> and usage accounting. Public availability does not mean unrestricted
> anonymous access to expensive or sensitive backend operations.

## 1. Product goal

Build a reliable public application that lets multiple users:

-   Use the Jamabandi AI assistant.
-   Ask questions in Hindi, English and Hinglish.
-   Import and analyze their own Jamabandi Nakal documents.
-   Use Smart Fetch and official portal navigation where available.
-   View rich AI answers containing tables, charts, workflows, source
    references and media.
-   Generate images and videos through configured providers.
-   Save, revisit, export and delete their own conversations and
    documents.
-   Test the app without seeing another user's data or consuming another
    user's private session.

The app must clearly distinguish features that are implemented,
configured, reachable and actually verified. Do not show fake successful
fetches, fabricated land records, simulated generated media or
unverified portal status.

## 2. Architecture principles

1.  **Multi-user isolation:** Every private record is owned by a user ID
    and enforced on the server.
2.  **Server-side authorization:** Never rely on a client-supplied user
    ID as proof of ownership.
3.  **Provider secrets stay on the backend:** No Gemini/image/video
    provider keys in APKs or browser bundles.
4.  **Separate user sessions:** Jamabandi cookies and portal state must
    never be shared across users.
5.  **Usage fairness:** Per-user limits plus global provider safeguards.
6.  **Data minimization:** Store only what the app needs; make retention
    and deletion clear.
7.  **Truthful capability states:** No green success state without a
    real verified success.
8.  **Safe AI tools:** Tool allowlists, schemas, timeouts, bounded steps
    and audit events.
9.  **Graceful degradation:** If portal or a media provider is
    unavailable, other app features continue working.
10. **Test before release:** Automated tests must include two or more
    users attempting to access each other's resources.

## 3. P0 --- Multi-user authentication and authorization

Inspect the existing Firebase Auth or other authentication
implementation before changing it. Reuse the current provider if sound;
do not add a second identity system without a concrete need.

### Required behavior

-   Sign up/sign in using the currently supported authentication
    methods.
-   Verify Firebase ID tokens or the chosen identity provider's access
    tokens on the backend.
-   Create or resolve a stable server-side user identity from the
    verified token.
-   Require authentication for private AI, document, history,
    portal-session and media-generation endpoints.
-   Add sign-out and session revocation behavior.
-   Handle expired tokens and refresh safely.
-   Do not trust `userId`, email, role or ownership fields sent in
    request bodies.
-   Do not expose admin or service-account credentials to clients.
-   Keep public health/status endpoints separate from private user
    endpoints.
-   Add account deletion and data deletion workflows, subject to clearly
    disclosed legal/operational retention requirements.

### Authorization rule

For every private resource operation, the server must derive the
authenticated user from the verified token and enforce ownership in the
database query itself.

Example:

``` ts
const user = requireAuthenticatedUser(request);

const document = await db.documents.findFirst({
  where: {
    id: documentId,
    ownerUserId: user.id
  }
});

if (!document) {
  return reply.code(404).send({ error: "DOCUMENT_NOT_FOUND" });
}
```

Never fetch by document ID alone and then assume the client is entitled
to it.

### Required tests

-   User A cannot read, update, export or delete User B's document.
-   User A cannot read User B's AI conversation or generated media.
-   User A cannot use User B's portal session.
-   Missing, invalid, expired and revoked tokens are rejected.
-   Changing a client-supplied user ID does not change authorization.
-   Account deletion removes or schedules deletion of all owned data
    correctly.

## 4. P0 --- Database model and tenant isolation

Use the project's existing database if it can support the required
ownership constraints. If Firestore is already used, apply strict
Security Rules and still enforce authorization in backend code. If SQL
is used, add ownership columns and indexes. Do not migrate databases
just for fashion.

Every user-owned collection/table must have an owner identifier:

-   `users`
-   `user_preferences`
-   `ai_conversations`
-   `ai_messages`
-   `documents`
-   `document_extractions`
-   `portal_sessions`
-   `fetch_jobs`
-   `generated_assets`
-   `usage_events`
-   `user_api_settings` only if securely supported and genuinely
    required

Recommended ownership fields:

``` ts
type OwnedResource = {
  id: string;
  ownerUserId: string;
  createdAt: string;
  updatedAt: string;
};
```

Add indexes for common owner-scoped queries, such as
`(ownerUserId, updatedAt)` and `(ownerUserId, id)`.

Never put all users' data into one shared unpartitioned history or
cache. Cache keys must include the user and relevant resource identity.
Background jobs must retain the initiating owner ID and re-check
authorization before writing results.

## 5. P0 --- Per-user portal sessions and live fetch correctness

Inspect `src/server/sessionStore.ts`, `src/server/cookieJar.ts`,
`src/server/portalEngine.ts`, `src/server/resilientFetcher.ts`, native
portal client and WebView integration.

### Isolation requirements

-   Each user receives a distinct portal session identifier.
-   Cookies are stored and retrieved only within that user's session.
-   A session ID supplied by a client must be checked against the
    authenticated owner.
-   Never use a global cookie jar shared by all app users.
-   Scope cookies to the official Jamabandi host and permitted
    subdomains only.
-   Never forward cookies, authorization headers or CAPTCHA data to
    unrelated hosts.
-   Encrypt persisted session cookies and sensitive session state at
    rest.
-   Redact cookies, session IDs and CAPTCHA answers from logs.
-   Apply per-user concurrency limits and lock by user/session.
-   Expire idle sessions and provide a clear refresh/recovery flow.
-   Handle backend restarts without assigning one user's session to
    another user.
-   Keep CAPTCHA/OTP/manual portal steps user-driven; do not bypass
    access controls.

For multiple backend instances, do not rely on process-local memory as
the authoritative session store. Use a shared durable store with
encryption and ownership checks. If the deployment is deliberately one
instance during beta, document that limitation and make session storage
safe for that topology.

### Truthful status model

Keep these states separate:

-   `implementationStatus`: `implemented`, `partial`, `not_implemented`
-   `networkStatus`: `reachable`, `unreachable`, `unknown`
-   `sessionStatus`: `active`, `expired`, `not_started`, `unknown`
-   `captchaStatus`: `not_required`, `required`, `user_input_required`,
    `submitted`, `accepted`, `rejected`, `expired`, `unknown`
-   `lastCheckedAt`
-   `lastSuccessfulFetchAt`
-   `lastErrorCode`
-   `lastErrorMessage`
-   `sourceUrl`
-   `requiresManualUserAction`

Only show **Connected / Ready to fetch** after an actual session check
confirms the expected official portal response.

A successful fetch must verify the allowlisted host, response type,
redirects, expected page structure and required parsed fields.
Distinguish a valid empty result from a failed request or error page.

### Tests

Run simultaneous portal sessions for User A and User B and prove cookies
never cross. Test session expiry, backend restart, concurrent fetches,
lock timeout, CAPTCHA handoff, unexpected redirects, TLS/network
failures, maintenance pages and malformed responses.

## 6. P0 --- Public AI backend security

Inspect `src/server/aiAgent.ts`, `src/server/aiQuota.ts`, `server.ts`,
`.env.example`, Android AI repository and all AI endpoints.

-   Require authenticated user identity for private AI operations.
-   Keep all model provider keys on the backend.
-   Validate request schemas and maximum prompt/document sizes.
-   Enforce timeouts and cancellation.
-   Bound agent steps, tool calls, retries, recursion and parallel tool
    execution.
-   Use a strict allowlist of tools.
-   Validate tool arguments and tool outputs.
-   Prevent prompt injection in uploaded documents and fetched portal
    content from changing system policy or authorizing privileged
    actions.
-   Do not allow the model to execute arbitrary shell commands,
    arbitrary SQL or unrestricted network requests.
-   Separate user-visible conversation content from trusted
    system/developer instructions.
-   Redact secrets and sensitive document content from logs.
-   Add per-user request quotas, concurrency limits and daily/monthly
    usage limits.
-   Add global provider spending alerts and hard provider-side spending
    safeguards where supported.
-   Add abuse detection for automated traffic and repeated expensive
    requests.
-   Provide Stop generation and cancellation propagation.
-   Return safe error messages without stack traces or secrets.

### Public beta controls

Provide configurable limits, not hardcoded assumptions:

-   Maximum concurrent AI jobs per user.
-   Maximum requests per minute per user.
-   Maximum input size.
-   Maximum tool steps per response.
-   Maximum generated image/video jobs.
-   Maximum media duration and output size.
-   Daily and monthly usage ceilings.
-   Global provider budget alerts and emergency kill switch.

Do not silently promise unlimited AI usage. Explain limits in the UI and
make them configurable for testing/beta.

## 7. P1 --- Rich AI responses with structured content

Inspect `RichMessageRenderer.kt`, `AiAssistantScreen.kt`, web chat
renderer and shared AI response types.

Support typed, validated blocks:

-   Headings and paragraphs.
-   Bold, italic, underline and semantic text colors.
-   Bulleted and numbered lists.
-   Responsive, horizontally scrollable tables.
-   Statistic cards.
-   Bar, line and pie charts using structured values.
-   Workflows, step sequences and timelines.
-   Info, success, warning and error notices.
-   Citations and source page references.
-   Image and video previews.
-   Code/formula blocks where appropriate.
-   Expandable details and copy/share/export actions.

Use the app's existing soft-blue, white and turquoise visual theme. Use
multiple font weights and semantic colors with accessible contrast.
Support Hindi text, font scaling, small screens and long content.

Do not render arbitrary model-generated HTML, CSS or JavaScript.
Validate every block against a typed schema. Unknown or invalid blocks
should safely fall back to plain text.

Example:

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

AI responses about a user's land records must be grounded in that user's
uploaded or successfully fetched records. Never fabricate names,
Khewat/Khasra numbers, areas, mutations or legal conclusions. Show page
provenance and confidence where available.

## 8. P1 --- Nakal OCR and record analysis

Inspect OCR, Nakal parsing, `src/shared/aiTypes.ts`, `AiModels.kt`, AI
tool registry, import and export.

For each extracted field preserve:

-   Original file ID and document name.
-   Page number and source region/text where available.
-   Normalized value.
-   OCR confidence.
-   User correction and correction timestamp.
-   Whether the value is directly extracted or derived.

Support owner/person names, Khewat, Khatauni, Khasra, land area and
units, shares, mutation references, dates, remarks, village, tehsil and
district.

Rules: - Never invent absent values. - Mark absent information as **Not
found in document**. - Do not equate OCR confidence with legal
certainty. - Do not claim legal ownership, title validity or
authenticity. - Show source pages beside important fields. - Label
calculations as derived and show formulas. - Preserve the original
uploaded document. - Keep each document private to its owner.

Add record comparison with source-linked changes, user corrections and
export.

## 9. P1 --- Storage, files and account lifecycle

-   Scope every file path/object key by user ID.
-   Use private storage buckets/containers by default.
-   Do not expose permanent public URLs for private Nakals.
-   Use short-lived signed URLs after server-side ownership checks.
-   Validate file type, extension, size and actual content.
-   Scan or safely process untrusted uploads.
-   Store OCR output and generated assets under the same owner boundary.
-   Add retention controls for temporary uploads and failed jobs.
-   Add user export and account deletion.
-   Ensure deletion covers conversations, files, OCR, portal sessions,
    generated media and derived indexes.
-   Clearly disclose any backup retention that prevents immediate
    physical deletion.
-   Keep portal cookies and credentials out of backups unless encrypted
    and explicitly required.
-   Test database migrations and restore without cross-user data
    leakage.

## 10. P1 --- Real image and video generation

The app may offer image and video generation only after real providers
are configured and tested end-to-end.

### Image generation

-   Backend-only provider integration.
-   Text-to-image and image editing where supported.
-   Prompt, aspect ratio and quality controls.
-   Progress, cancellation and failure states.
-   Save to the authenticated user's private media library.
-   Preview, download, delete and optional export.
-   Per-user and global usage limits.

### Video generation

-   Provider capability check.
-   Text-to-video and image-to-video only where supported.
-   Prompt, duration, aspect ratio and quality controls.
-   Progress polling/callbacks.
-   Cancellation where supported.
-   Private storage, playback and download.
-   Per-user limits on duration, output size and concurrent jobs.

Never show a fake generated result. If no provider is configured,
display **Not configured** with setup guidance. Keep generated creative
media separate from original land-record files. Follow provider terms
and applicable law.

## 11. P1 --- Observability and user-safe diagnostics

Add structured backend logging and monitoring with correlation IDs.
Every request/job should be attributable to a user internally without
putting personal data in routine logs.

Track: - Request latency and error rates. - AI provider latency,
failures and usage. - Per-user quota events. - Portal
network/session/fetch outcomes. - OCR failures and processing
duration. - Image/video job status and cost/usage where available. -
Database/storage errors. - Queue depth and failed background jobs.

Never log API keys, cookies, authorization headers, CAPTCHA answers,
full Nakal contents or sensitive user prompts by default.

Provide a diagnostic report that redacts sensitive values before the
user can copy or share it.

## 12. P1 --- Background jobs and concurrency

Use a durable job queue for work that may outlive an HTTP request, such
as long OCR, video generation and multi-step fetch tasks.

Every job must contain: - `jobId` - `ownerUserId` - `jobType` -
`status` - `createdAt` - `updatedAt` - bounded retry count -
cancellation state - safe error category

Enforce ownership on job status, cancellation and result retrieval.
Re-check owner identity before storing or returning results. Make
retries idempotent to avoid duplicate charges or duplicate records.

Do not use a queue for simple operations that complete reliably within a
short request. Choose infrastructure proportionate to expected usage.

## 13. P1 --- Automated multi-user security tests

Add automated tests using at least User A and User B.

Required cross-user tests: - Read another user's conversation: denied. -
Update/delete another user's document: denied. - Download another user's
file: denied. - Read another user's generated asset: denied. -
Read/cancel another user's job: denied. - Use another user's portal
session: denied. - Change request `ownerUserId`: denied. - Reuse another
user's signed URL after expiry: denied. - Exhaust one user's quota
without affecting another user's quota. - Verify global provider limits
still protect the service.

Also test: - Missing/invalid/expired/revoked tokens. - Concurrent
requests and duplicate job submissions. - Rate limits and oversized
payloads. - Prompt injection in uploaded documents. - Malformed rich
response blocks. - Provider outages and timeouts. - Account deletion and
retention behavior.

## 14. P1 --- Android and web UI regression tests

Add emulator/instrumentation and web integration tests for:

-   Sign up, sign in, sign out and token refresh.
-   Bottom navigation and drawer.
-   Smart Fetch module and district selection.
-   Portal connected, unreachable, CAPTCHA, expired and retry states.
-   AI rich response blocks and Stop generation.
-   Nakal import, viewer, correction and PDF export.
-   Image/video generation progress, failure and cancellation.
-   Private history and document list.
-   Account deletion and data export.
-   Web Portal navigation and WebView recovery.

Test two separate accounts on the same device/browser profile where
possible, and verify logout/login cannot expose the previous user's
cached private content.

## 15. P2 --- Release workflow and dependency checks

Run: 1. Lockfile consistency. 2. TypeScript type checking. 3. Backend
unit/integration/security tests. 4. ESLint. 5. Web production build. 6.
Android unit tests. 7. Android lint. 8. Emulator instrumentation tests.
9. Dependency vulnerability review. 10. Release APK/AAB build. 11.
Artifact validation. 12. Staging deployment smoke tests.

Preserve app ID and signing configuration. Synchronize package and
Android versions and increment versionCode for a release. Never publish
a Debug APK as stable.

GitHub Actions should retain test reports and logs on failure. No stable
release should be published unless all required stages pass.

## 16. Deployment design

Choose a deployment topology based on real usage and provider limits.

Minimum production components: - Android app and web client. - Auth
provider. - Backend API. - Database with owner-scoped access. - Private
object storage. - Secret manager/environment secret store. - Durable job
queue for long-running tasks. - Monitoring and backups.

Do not hardcode a provider or platform into application logic. Keep
adapters/interfaces so the backend can be deployed to the selected
hosting platform. Separate development, staging and production
credentials/data.

For an initial public beta, use a modest single-region deployment with
managed database/storage and a small worker. Scale horizontally only
after load tests demonstrate the need. If multiple API instances are
used, use shared durable session/job storage rather than process-local
state.

## 17. Documentation

Maintain: - `README.md` --- setup, architecture and build. -
`docs/ARCHITECTURE.md` --- app/backend/data boundaries. -
`docs/AUTH_AND_AUTHORIZATION.md` --- token verification and ownership
rules. - `docs/DATA_ISOLATION.md` --- owner-scoped collections, files
and caches. - `docs/PORTAL_CAPABILITY_MATRIX.md` --- verified module
capabilities. - `docs/AI_SAFETY_AND_LIMITS.md` --- tools, quotas, cost
controls. - `docs/NAKAL_EXTRACTION.md` --- fields, provenance and
limitations. - `docs/MEDIA_GENERATION.md` --- image/video provider setup
and limitations. - `docs/DEPLOYMENT.md` --- staging and production
setup. - `docs/RELEASE_CHECKLIST.md` --- CI and release gates. -
`docs/PRIVACY_AND_RETENTION.md` --- storage, export and deletion.

Keep the NIC Haryana authorization request marked as a draft until it is
actually submitted and authorization is received.

------------------------------------------------------------------------

# Google AI Studio implementation instructions

## 18. Master prompt

Paste this section into Google AI Studio with the plan:

> Work in the existing `Shubham312600/Jamabandi-` repository. This is a
> public multi-user application. Multiple independent users must be able
> to register/sign in and use the AI and app features without accessing
> one another's conversations, documents, portal sessions, generated
> media or jobs.
>
> Do not apply a single-owner-only architecture. Do not trust
> client-supplied user IDs. Verify identity tokens on the backend and
> derive the user identity from the verified token for every private
> operation.
>
> First inspect the current repository, branch, code and tests. The
> audit baseline in this document may be stale. Confirm actual file
> paths and current implementations before editing. Reuse sound existing
> Firebase/Auth/database infrastructure rather than introducing
> duplicate systems.
>
> Implement in phases. Start with authentication verification,
> server-side ownership enforcement, database/file isolation, per-user
> portal sessions, AI rate limits and secret protection. Add cross-user
> security tests before building more features.
>
> Preserve the existing app ID, signing configuration, working
> navigation and Jamabandi soft-blue/white/turquoise theme. Do not
> redesign unrelated screens.
>
> Keep provider API keys on the backend. Never expose them in Android
> resources, BuildConfig, browser bundles, diagnostics or logs.
>
> Do not fabricate portal connectivity, land records, OCR values,
> generated media, test results or successful operations.
> Unconfigured/unverified features must be labelled accurately.
>
> Use official portal access only. Never bypass CAPTCHA, OTP, login,
> rate limits or other access controls.
>
> Use typed schemas, validated tool arguments, allowlisted AI tools,
> bounded agent steps, timeouts, cancellation, per-user quotas and
> global provider spending safeguards. Do not allow arbitrary shell, SQL
> or network execution by the model.
>
> Make small, reviewable changes. After each phase, run focused tests.
> Run cross-user isolation tests with at least two test accounts. Fix
> regressions before proceeding.
>
> Do not change version numbers until a release candidate is ready. When
> changing them, synchronize package and Android versions, increment
> versionCode and preserve signing configuration.
>
> At completion, report exact files changed, behavior changed, tests
> actually run, results, remaining failures, unverified behavior,
> required secrets/configuration and manual device checks. Never claim a
> test passed if it was not run.

## 19. Implementation phases and acceptance checklist

### Phase 1 --- Public multi-user foundation

-   [ ] Confirm current auth provider and verify tokens on backend.
-   [ ] Add server-side owner identity resolution.
-   [ ] Audit every API endpoint for authentication and authorization.
-   [ ] Add owner-scoped database reads/writes.
-   [ ] Add private user-scoped file storage and signed URLs.
-   [ ] Isolate portal sessions and cookies per user.
-   [ ] Add per-user quotas and global spending limits.
-   [ ] Add two-user cross-access tests.

### Phase 2 --- Portal and AI reliability

-   [ ] Re-test portal reachability from deployment.
-   [ ] Correct connection/session status states.
-   [ ] Test concurrent sessions for two users.
-   [ ] Harden AI tools, schema validation and prompt-injection
    handling.
-   [ ] Add bounded steps, timeouts and cancellation.
-   [ ] Redact logs and diagnostic exports.

### Phase 3 --- Land-record intelligence

-   [ ] Test Hindi/English OCR on real documents.
-   [ ] Add field-level provenance and confidence.
-   [ ] Add editable extraction review.
-   [ ] Add record comparison.
-   [ ] Add source-linked PDF export.
-   [ ] Test calculations and unit conversions.

### Phase 4 --- Rich AI experience

-   [ ] Finalize shared typed response schema.
-   [ ] Implement Android and web renderers.
-   [ ] Add tables, charts, timelines and workflows.
-   [ ] Add citations/page references.
-   [ ] Add safe media previews and accessibility tests.

### Phase 5 --- Image/video generation

-   [ ] Select and configure real image provider.
-   [ ] Verify text-to-image and editing where supported.
-   [ ] Select and configure real video provider.
-   [ ] Verify generation, playback and download.
-   [ ] Add private media storage, cancellation and quotas.
-   [ ] Add global cost safeguards.

### Phase 6 --- Public beta and release

-   [ ] Deploy staging environment.
-   [ ] Run tests with multiple independent accounts.
-   [ ] Load-test expected concurrent usage.
-   [ ] Test account deletion and data export.
-   [ ] Run full CI and Android emulator tests.
-   [ ] Perform physical-device smoke test.
-   [ ] Publish only a verified release artifact.
-   [ ] Document known limitations and support/feedback path.

## 20. Definition of done

The public multi-user release is ready only when:

1.  Multiple users can authenticate independently.
2.  Backend verifies every identity token.
3.  Cross-user reads/writes/downloads/jobs are denied.
4.  Files, caches, histories and portal sessions are isolated per user.
5.  Provider keys remain server-side.
6.  AI tool use, rate and spending are bounded.
7.  Portal status reflects actual verified behavior.
8.  Nakal extraction is evidence-grounded and traceable.
9.  Rich AI responses render safely on Android and web.
10. Image/video features work with real configured providers or are
    clearly marked unavailable.
11. Account export/deletion and retention behavior are documented and
    tested.
12. Multi-user security, backend, web and Android tests pass.
13. Staging smoke tests and release gates pass.

## Final recommendation

Build this as a proper public multi-user app, but keep the first
deployment simple: managed authentication, owner-scoped database and
private storage, a backend API, shared durable session/job storage where
needed, and strict per-user/global usage limits. Prove data isolation
with two or more test accounts before inviting public testers.
