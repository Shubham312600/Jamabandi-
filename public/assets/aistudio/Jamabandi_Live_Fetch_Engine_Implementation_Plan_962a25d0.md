# JAMABANDI --- COMPLETE LIVE FETCH ENGINE REPAIR & IMPLEMENTATION PLAN

**Repository:** `Shubham312600/Jamabandi-`\
**Target:** Existing Android application and its Express backend\
**Official portal:** https://jamabandi.nic.in/\
**Development workflow:** Google AI Studio\
**Deployment target:** Google Cloud Run (verify the actual deployed
environment before changing configuration)

------------------------------------------------------------------------

## 1. Mission

Act as the senior Android, React, TypeScript, Node.js, Express, ASP.NET
integration, cloud infrastructure, security and QA engineer responsible
for completing the existing Jamabandi application.

The objective is to repair and complete the existing Live Fetching
System---not to replace it or create a separate demonstration
implementation.

The repository already contains substantial fetching functionality,
including:

-   Express backend and portal API routes.
-   `src/server/portalEngine.ts`.
-   `src/server/resilientFetcher.ts`.
-   ASP.NET form parsing and postback handling.
-   Cookie and session handling.
-   CAPTCHA image retrieval.
-   Retry and circuit-breaker logic.
-   Native live lookup UI.
-   Official portal WebView/interface.
-   Module catalog and shared types.
-   Result parsing and PDF export.

Treat these as existing implementation to audit, test and improve. Do
not assume that a feature works merely because a function or UI control
exists.

### Current reported problem

-   The official Jamabandi website opens in Chrome on the user's Android
    phone.
-   The app's Live Fetcher reports `Connection reset`.
-   The app has been developed using Google AI Studio.
-   The backend environment may involve Cloud Run; verify whether the
    failing request comes from the local emulator, deployed Cloud Run
    service, Android WebView, or another runtime.
-   The repository uses an existing native fetching flow. Preserve it
    wherever it is correct.

### Non-negotiable requirements

1.  Use genuine portal responses and genuine records only.
2.  Never fabricate CAPTCHA tokens, cookies, ViewState, records or
    successful responses.
3.  Never bypass CAPTCHA, authentication, authorization, rate limits or
    other portal access controls.
4.  Do not invent API endpoints or assume undocumented internal
    endpoints are public APIs.
5.  Respect the portal's terms, access policies and any written
    permissions.
6.  Preserve existing working features and UI.
7.  Do not claim a module is complete without executable verification.
8.  Do not replace a real failure with mock data or a fake success
    state.

------------------------------------------------------------------------

## 2. Phase 0 --- Repository audit and baseline

Before editing any file:

1.  Inspect the full repository and current branch.
2.  Read `README.md`, `package.json`, backend entry points and
    environment examples.
3.  Locate all portal-related routes, services, components, types and
    tests.
4.  Trace the real request lifecycle from Android UI to the portal.
5.  Identify which runtime makes each outbound request.
6.  Identify local-development and deployed Cloud Run differences.
7.  Run the existing test suite and record the baseline.
8.  Record existing build errors, lint errors and failing tests.
9.  Identify duplicate implementations and avoid adding another fetching
    engine.
10. Record all relevant files and their current responsibilities.

### Required request-flow map

Document the actual flow, based on code:

`Android UI → Express API → session lookup → portal engine → official portal → parser → validated response → Android UI`

If the real flow differs, document the actual flow instead of forcing
this design.

### Baseline report

Provide:

-   Current branch and commit.
-   Frameworks and versions.
-   Backend entry point.
-   Existing portal API routes.
-   Existing session-storage mechanism.
-   Existing CAPTCHA implementation.
-   Existing module list.
-   Existing tests and their results.
-   Exact location where `Connection reset` occurs, if reproducible.

Do not modify code until the baseline has been recorded.

------------------------------------------------------------------------

## 3. Phase 1 --- Repair the existing portal engine

Primary file: `src/server/portalEngine.ts`

Inspect all request, session, cookie, CAPTCHA, form parsing and postback
functions.

### 3.1 Remove fake CAPTCHA token generation

The existing code contains a local `nextCaptchaToken()` function that
generates values in a `CAP-...` format.

These values are not proof of a government-issued CAPTCHA challenge or
successful CAPTCHA verification.

Required changes:

-   Remove locally generated values from all CAPTCHA-related UI and API
    responses.
-   Keep internal session IDs separate from CAPTCHA state.
-   Represent CAPTCHA state explicitly, for example:
    -   `not_requested`
    -   `challenge_available`
    -   `user_input_required`
    -   `submitted`
    -   `accepted`
    -   `rejected`
    -   `expired`
    -   `unknown`
-   Only report `challenge_available` after successfully retrieving and
    validating the actual portal CAPTCHA image or challenge.
-   Only report `accepted` when the official portal response
    demonstrates acceptance.
-   Never infer successful verification from a locally generated token.
-   Do not automatically solve or bypass CAPTCHA.
-   Handle CAPTCHA refresh and expiry through the portal's genuine
    workflow.

Update shared types, API responses, frontend components and tests
together.

### 3.2 Correct session lifecycle

Inspect:

-   `getOrCreateSession()`
-   `buildTokenState()`
-   `recordSessionTokenRefresh()`
-   `resetSessionTokens()`
-   Session expiration and cleanup.
-   Session identifiers supplied by clients.

Requirements:

-   Generate cryptographically secure opaque session identifiers.
-   Bind each session to an authenticated application user.
-   Validate session ownership on every operation.
-   Do not trust a client-provided session ID as authorization.
-   Expire sessions according to a documented TTL.
-   Invalidate sessions safely on logout, reset and user revocation.
-   Prevent one user from accessing another user's portal session.
-   Handle concurrent operations on the same session safely.
-   Do not expose session cookies or CAPTCHA answers in API responses.

### 3.3 Standards-compliant cookie handling

The current manual cookie parsing in `saveSetCookies()` must be reviewed
and replaced or hardened using a maintained standards-compliant
cookie-jar implementation compatible with the project's runtime.

Requirements:

-   Correctly process multiple `Set-Cookie` headers.
-   Respect cookie domain and path matching.
-   Respect expiry and `Max-Age`.
-   Respect `Secure`, `HttpOnly` and `SameSite` attributes.
-   Prevent cookies from being sent to unrelated hosts.
-   Correctly handle cookie replacement and deletion.
-   Preserve cookies issued during redirects.
-   Correctly handle host aliases only when the portal's actual cookie
    scope permits it.
-   Never forward cookies to arbitrary redirect destinations.
-   Add unit tests for cookie scope, expiry, replacement, deletion and
    redirect behavior.

Do not manually concatenate cookies across unrelated domains.

### 3.4 Redirect handling

Review the current `redirect: 'follow'` behavior in
`fetchWithTimeout()`.

If intermediate redirect responses issue cookies or require validation,
use explicit, bounded redirect handling.

Requirements:

-   Validate every redirect destination.
-   Allow only approved portal hosts and explicitly approved
    dependencies.
-   Capture permitted cookies from intermediate responses.
-   Limit redirect count.
-   Detect redirect loops.
-   Preserve method semantics correctly for 301, 302, 303, 307 and 308.
-   Do not forward sensitive headers to an unapproved host.
-   Record redirect diagnostics without recording secrets.

### 3.5 ASP.NET WebForms correctness

Preserve the portal's actual form lifecycle where access is permitted.

Verify:

-   Initial GET establishes the correct session.
-   Hidden fields are parsed from the current response.
-   `__VIEWSTATE` is preserved exactly.
-   `__EVENTVALIDATION` is preserved when present.
-   `__VIEWSTATEGENERATOR` and other required hidden fields are
    preserved when present.
-   CSRF fields are preserved when present.
-   Form action is resolved against the actual page URL.
-   Event target and event argument are encoded correctly.
-   Submit button name and value are included when required.
-   Dropdown and radio selections use actual portal field names and
    values.
-   Text fields use the expected encoding.
-   Referer and Origin are correct for the permitted workflow.
-   The response is checked for portal errors and session expiry.

Never invent hidden-field values. Never replay stale ViewState against a
different page/session.

### 3.6 Response validation

Before parsing a response as a successful page:

-   Check HTTP status.
-   Check final URL and redirect destination.
-   Check content type.
-   Check response size limits.
-   Detect portal error pages.
-   Detect login/session-expired pages.
-   Detect CAPTCHA pages.
-   Detect unexpected HTML or proxy error pages.
-   Confirm that expected form or result structures exist.
-   Distinguish an empty legitimate result from a failed request.

Do not treat any HTTP 200 response as a successful land-record lookup.

------------------------------------------------------------------------

## 4. Phase 2 --- Network diagnostics and `Connection reset`

Add a dedicated diagnostic layer. It must identify the stage of failure
instead of reporting every error as `Connection reset`.

### 4.1 Diagnostic stages

Record:

1.  DNS lookup.
2.  TCP connection.
3.  TLS handshake.
4.  HTTP request start.
5.  Time to response headers.
6.  HTTP status.
7.  Redirect sequence.
8.  Response content type.
9.  Response parsing.
10. Portal session validation.

Where the runtime does not expose a precise low-level stage, report the
limitation honestly rather than guessing.

### 4.2 Standard error codes

Use structured error codes, including:

-   `DNS_FAILURE`
-   `TCP_CONNECTION_FAILED`
-   `TLS_HANDSHAKE_FAILED`
-   `CONNECTION_RESET`
-   `REQUEST_TIMEOUT`
-   `HTTP_ACCESS_DENIED`
-   `HTTP_RATE_LIMITED`
-   `HTTP_SERVER_ERROR`
-   `REDIRECT_REJECTED`
-   `SESSION_EXPIRED`
-   `CAPTCHA_REQUIRED`
-   `CAPTCHA_REJECTED`
-   `INVALID_PORTAL_RESPONSE`
-   `UNSUPPORTED_PORTAL_RESPONSE`
-   `PORTAL_MAINTENANCE`
-   `UNKNOWN_NETWORK_ERROR`

Include a safe, user-readable message and a correlation ID.

### 4.3 Timeout and retry policy

-   Use explicit connection and request timeouts appropriate to the
    runtime.
-   Use bounded retries with exponential backoff and jitter for
    transient GET failures.
-   Respect `Retry-After`.
-   Do not blindly retry POST operations that may have side effects.
-   Do not repeat a CAPTCHA submission with an expired challenge.
-   Do not create retry storms.
-   Keep circuit-breaker behavior observable and testable.
-   Make cache use explicit in response metadata.

### 4.4 Diagnostic logging

Log:

-   Correlation ID.
-   Module identifier.
-   Request stage.
-   Sanitized host.
-   Duration.
-   HTTP status where available.
-   Error class/code.
-   Retry attempt.
-   Whether the response was live or cached.

Never log:

-   Cookie values.
-   Authorization headers.
-   CAPTCHA answers.
-   Full land-record details.
-   Personal identifiers.
-   Passwords or API secrets.

------------------------------------------------------------------------

## 5. Phase 3 --- Cloud Run and multi-instance session architecture

Primary areas: backend entry point, session service, configuration and
deployment documentation.

The existing in-memory `Map` session store is not reliable for a
multi-instance Cloud Run deployment because separate instances do not
share memory and instances may restart.

### 5.1 Shared session store

Implement a shared, production-appropriate session store only after
confirming the project's current infrastructure and constraints.

Possible choices include a managed Redis-compatible service or an
encrypted database-backed session store.

Requirements:

-   Store sessions centrally when multi-instance persistence is
    required.
-   Encrypt sensitive portal cookies at rest using managed secrets/key
    management.
-   Store an opaque session reference in the client.
-   Bind session records to authenticated user IDs.
-   Apply TTL and automatic expiry.
-   Support revocation and logout.
-   Prevent cross-user access.
-   Avoid storing unnecessary portal data.
-   Do not put encryption keys in source code or client bundles.

### 5.2 Concurrency and locking

ASP.NET WebForms sessions may be stateful. Concurrent postbacks against
one session can invalidate or race page state.

Implement per-session operation serialization or distributed locking
where necessary.

Requirements:

-   Serialize state-changing operations for the same portal session.
-   Allow independent users to operate concurrently.
-   Use lock expiry and safe release.
-   Prevent deadlocks.
-   Handle worker crashes.
-   Do not hold locks during unrelated processing.
-   Test simultaneous dropdown changes and form submissions.

### 5.3 Cloud Run network investigation

Test from the actual deployed service, not just the AI Studio preview or
local emulator.

Verify:

-   Deployed revision and region.
-   DNS resolution.
-   Outbound connectivity.
-   TLS behavior.
-   Portal response.
-   Runtime timeout.
-   Instance scaling behavior.
-   Whether the failure is specific to Cloud Run.

If the portal owner requires source-IP allowlisting and authorizes the
integration, document the appropriate Cloud Run networking design,
potentially including Direct VPC Egress and Cloud NAT with a reserved
static outbound IP.

Do not use rotating proxies, IP rotation or other techniques to evade
restrictions.

A static IP does not guarantee access if the portal does not authorize
the integration.

### 5.4 Environment and deployment safety

-   Keep local and production configuration separate.
-   Update `.env.example`.
-   Validate required environment variables at startup.
-   Never commit secrets.
-   Document any additional paid cloud services before introducing them.
-   Do not silently add infrastructure that the user has not configured.
-   Keep the app usable through the official portal if backend
    integration is unavailable.

------------------------------------------------------------------------

## 6. Phase 4 --- Module-by-module live integration audit

Primary file: `src/data/catalog.ts`, plus the actual module services and
UI.

Audit every existing module and verify its current official portal
workflow.

Modules to inspect, where present:

1.  Jamabandi Nakal.
2.  Nakal Verification.
3.  Mutation / Intkal.
4.  Khasra Girdawari.
5.  Registered Deeds.
6.  Court Cases.
7.  Appointment Slots.
8.  Collector Rates.
9.  Stamp Duty.
10. Cadastral Maps.
11. Deed Templates.
12. Any additional modules already in the repository.

For every module:

-   Verify the current official URL.
-   Verify that the route is reachable.
-   Identify whether it uses server-rendered HTML, WebForms, a
    documented API or another supported mechanism.
-   Identify required session and CAPTCHA steps.
-   Identify whether the user must authenticate.
-   Identify whether the portal owner permits automated integration.
-   Verify form fields and postbacks.
-   Verify the actual result structure.
-   Verify download behavior.
-   Add tests using safe, authorized test cases.

### 6.1 Accurate module capability states

Replace any simplistic assumption such as `supportsNativeFetcher: true`
being equivalent to operational status.

Introduce explicit capability/status information, for example:

-   `verified_live`
-   `browser_only`
-   `authentication_required`
-   `captcha_required`
-   `permission_required`
-   `temporarily_unavailable`
-   `unsupported`
-   `not_tested`

A module may be marked `verified_live` only after a real successful
integration test.

Do not label a module as available merely because its URL exists or its
page can be opened.

------------------------------------------------------------------------

## 7. Phase 5 --- Android UI and WebView improvements

Primary files include:

-   `src/screens/LiveLookupScreen.tsx`
-   `src/screens/PortalScreen.tsx`
-   Relevant shared components and types.
-   Android WebView/native configuration, if present.

Preserve the current visual design and working functionality.

### 7.1 Live Fetcher UI

Show clear states for:

-   Backend connected/disconnected.
-   Portal reachable/unreachable.
-   Current module.
-   Current fetch stage.
-   Session valid/expired/unknown.
-   CAPTCHA challenge available/expired/required.
-   Live response versus cached response.
-   Last successful fetch.
-   Retry state.

### 7.2 Actions

Provide functional actions:

-   Retry.
-   Reset portal session.
-   Open official portal.
-   Run diagnostics.
-   Import downloaded official document.
-   Download or export validated results where permitted.

Every action must perform its stated operation. Do not show success
before the operation succeeds.

### 7.3 WebView behavior

Inspect the existing Android WebView configuration.

Configure only what the official portal actually requires:

-   JavaScript support, if required.
-   First-party cookies.
-   Third-party cookies only if demonstrably required.
-   Correct navigation and redirect handling.
-   Download handling.
-   Session reset.
-   Safe external-link handling.

Requirements:

-   Never disable TLS certificate validation.
-   Never ignore SSL errors.
-   Do not copy Chrome's private cookies or credentials.
-   Do not expose privileged native bridges to untrusted origins.
-   Restrict JavaScript interfaces to trusted origins and necessary
    methods.
-   Keep official portal access available when the backend cannot fetch
    data.

### 7.4 Document import fallback

Allow users to import records they legitimately downloaded from the
official portal.

-   Validate file type and size.
-   Parse supported PDF/document formats.
-   Preserve source filename and import timestamp.
-   Distinguish imported documents from live API results.
-   Do not alter official record contents.
-   Handle malformed or encrypted documents safely.
-   Do not claim that imported documents are freshly fetched.

------------------------------------------------------------------------

## 8. Phase 6 --- Data integrity and result parsing

Inspect the existing Cheerio parser and PDF export implementation.

Requirements:

-   Parse only validated portal responses.
-   Identify result tables using verified selectors and structure.
-   Preserve original text and numeric values.
-   Handle Hindi and English content correctly.
-   Handle empty results.
-   Handle multiple result tables.
-   Handle pagination if the portal supports it.
-   Avoid confusing error-page tables with land-record tables.
-   Preserve source URL/module and fetch timestamp.
-   Label cached, imported and live records distinctly.
-   Do not fabricate missing fields.
-   Do not infer ownership or legal status from incomplete data.

For every exported document:

-   Include source and retrieval timestamp where appropriate.
-   Preserve actual record contents.
-   Clearly identify imported versus live data.
-   Do not add invented government seals, signatures or verification
    claims.

------------------------------------------------------------------------

## 9. Phase 7 --- Security and privacy

Perform a security review of the complete fetching flow.

Requirements:

1.  Restrict outbound destinations to approved government domains and
    explicitly approved dependencies.
2.  Validate every redirect destination.
3.  Prevent SSRF and arbitrary URL fetching.
4.  Authenticate all private API routes.
5.  Authorize every user/session relationship.
6.  Encrypt sensitive stored cookies.
7.  Apply session TTL and revocation.
8.  Apply per-user and per-module rate limits.
9.  Protect against request replay where relevant.
10. Validate uploaded documents.
11. Enforce response-size limits.
12. Sanitize error output.
13. Avoid logging personal land-record data.
14. Keep secrets server-side.
15. Audit dependencies and remove unused insecure packages.
16. Keep security headers and existing authentication protections
    intact.

Do not weaken security to make the portal integration appear to work.

------------------------------------------------------------------------

## 10. Phase 8 --- Automated testing

Add or update tests for the actual existing architecture.

### 10.1 Unit tests

Test:

-   Session ID validation.
-   User/session ownership.
-   Session expiry.
-   Cookie domain/path rules.
-   Cookie expiry and deletion.
-   Multiple Set-Cookie headers.
-   Redirect validation.
-   Redirect limits.
-   ViewState preservation.
-   EventValidation preservation.
-   Form encoding.
-   CAPTCHA state transitions.
-   Error classification.
-   Cache metadata.
-   Parser validation.
-   Module status logic.

### 10.2 Integration tests

Use controlled fixtures or a permitted test environment for:

-   Initial portal GET.
-   Session creation.
-   Dropdown postback.
-   Form submission.
-   CAPTCHA challenge handling.
-   Session expiry.
-   Portal error pages.
-   Redirects.
-   Connection resets.
-   Timeouts.
-   Invalid content types.
-   Empty results.
-   Real result parsing where authorized.

Do not use fabricated records to claim that a live integration test
passed.

### 10.3 Deployment tests

Test the actual deployed Cloud Run service:

-   Health endpoint.
-   DNS and TLS diagnostics.
-   Outbound portal request where permitted.
-   Multiple instances.
-   Session continuity across instances.
-   Concurrent users.
-   Session isolation.
-   Instance restart.
-   Expired session cleanup.
-   Error reporting.

### 10.4 Android tests

Test on a real Android device:

-   Chrome portal access.
-   App WebView portal access.
-   Cookie persistence.
-   Navigation.
-   CAPTCHA image display.
-   Downloads.
-   Session reset.
-   Backend offline state.
-   Network switching between Wi-Fi and mobile data.
-   Document import.

------------------------------------------------------------------------

## 11. Phase 9 --- Implementation order

Work in this order. Do not skip ahead while foundational failures
remain.

### Milestone 1 --- Audit and reproduce

-   Record baseline.
-   Trace request flow.
-   Reproduce `Connection reset`.
-   Identify exact failure stage.
-   Add safe diagnostics.

### Milestone 2 --- Correct CAPTCHA and session behavior

-   Remove fake CAPTCHA token logic.
-   Correct session state.
-   Fix cookie jar.
-   Fix redirect handling.
-   Verify WebForms state preservation.

### Milestone 3 --- Cloud Run compatibility

-   Implement shared session persistence if required.
-   Add authenticated ownership.
-   Add per-session locking.
-   Test multiple instances.

### Milestone 4 --- Verify Jamabandi Nakal

Use Jamabandi Nakal as the first end-to-end module.

Verify the actual workflow from initial page to validated result. Do not
move to broad module expansion until this works reliably or a clearly
documented external permission/access blocker is established.

### Milestone 5 --- Expand supported modules

Audit and implement each additional module individually.

### Milestone 6 --- UI, import and production hardening

Complete diagnostics UI, WebView behavior, document import, security
review and regression tests.

------------------------------------------------------------------------

## 12. Required final delivery report

At completion, provide a factual report containing:

### A. Repository changes

-   Files inspected.
-   Files modified.
-   Files created.
-   Files removed, with reasons.
-   Important architectural changes.

### B. Root cause

-   Exact failure stage.
-   Whether the issue was local, WebView, backend or portal-side.
-   Evidence supporting the diagnosis.
-   Any remaining uncertainty.

### C. Implementation status

For each feature, use one of:

-   `IMPLEMENTED_AND_TESTED`
-   `IMPLEMENTED_NOT_DEVICE_TESTED`
-   `BLOCKED_BY_PERMISSION`
-   `BLOCKED_BY_PORTAL`
-   `NOT_IMPLEMENTED`
-   `NOT_APPLICABLE`

### D. Module report

For each module, report:

-   Official URL verified?
-   Access method?
-   CAPTCHA required?
-   Authentication required?
-   Authorized integration confirmed?
-   Real end-to-end test passed?
-   Remaining blocker?

### E. Test evidence

Include actual test commands, results and relevant sanitized logs.

Separate: - Unit tests. - Integration tests. - Cloud Run tests. -
Android device tests.

### F. Deployment requirements

List: - Required environment variables. - Required Cloud Run settings. -
Any external session-store service. - Required IAM permissions. - Any
costs or paid infrastructure. - Official permissions or credentials
still needed.

------------------------------------------------------------------------

## 13. Final instructions to Google AI Studio

1.  Work directly in the existing repository.
2.  Read files before editing them.
3.  Preserve existing working features.
4.  Make focused, reviewable changes.
5.  Do not replace the app with a sample implementation.
6.  Do not create fake APIs.
7.  Do not create mock records to pass tests.
8.  Do not fabricate CAPTCHA success.
9.  Do not bypass government access controls.
10. Run tests after each milestone.
11. Fix regressions introduced by your changes.
12. Do not mark incomplete modules as complete.
13. Do not claim Cloud Run verification unless tests ran against the
    deployed service.
14. Do not claim Android verification unless tested on a real device.
15. If official permission or an API credential is required, clearly
    identify the blocker and implement the legitimate fallback.

**The final objective is a reliable, secure, genuinely live Jamabandi
application built on the existing codebase---not a simulated fetching
demonstration.**
