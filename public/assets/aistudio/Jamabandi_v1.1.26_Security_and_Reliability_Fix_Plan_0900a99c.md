# Jamabandi Haryana --- v1.1.26 Security, Reliability & Portal-Flow Repair Plan

**Repository:** `Shubham312600/Jamabandi-`\
**Target branch:** `main`\
**Baseline:** v1.1.26 / versionCode 28\
**Goal:** Fix the security and reliability findings from the v1.1.26
review before adding new features.

## 1. Mission and mandatory rules

Inspect the latest repository before editing. Implement the applicable
fixes in the existing architecture. Preserve working features, UI,
application ID, signing configuration, catalog, and release workflow
unless a change is required.

-   Do not bypass CAPTCHA, authentication, rate limits, access controls,
    or portal security.
-   Do not invent undocumented government APIs or endpoints.
-   Never send cookies, ASP.NET hidden fields, or session data to an
    unapproved host.
-   Never automatically replay a POST after an uncertain network
    failure.
-   Do not claim live fetching works without a real authorized test.
-   Keep official portal WebView/browser access and existing fallback
    paths functional.
-   Never fabricate success or land-record data after a network,
    CAPTCHA, login, or parsing failure.
-   Do not weaken TLS, hostname checks, cookie protections, or Android
    security to make tests pass.
-   Do not change or expose signing secrets.

First confirm that each finding still applies to the current `main`; do
not blindly patch stale line numbers.

## 2. Findings and priorities

  -----------------------------------------------------------------------
  Priority                Area                    Required correction
  ----------------------- ----------------------- -----------------------
  P0                      WebView host checks     Replace broad suffix
                                                  matching with exact
                                                  host or dot-boundary
                                                  subdomain matching;
                                                  HTTPS only

  P0                      ASP.NET form actions    Validate the resolved
                                                  form destination before
                                                  sending cookies or
                                                  hidden fields

  P0                      Cookies                 Enforce
                                                  host-only/domain,
                                                  path-boundary, Secure,
                                                  and expiry semantics

  P0                      POST retries            Never automatically
                                                  replay a POST when
                                                  transmission or
                                                  processing may have
                                                  occurred

  P1                      Redirects               Validate every hop,
                                                  reject unapproved hosts
                                                  and HTTPS downgrade

  P1                      WebView mixed content   Disable by default;
                                                  allow only a
                                                  documented, narrowly
                                                  scoped exception if
                                                  essential

  P1                      Popup WebView           Apply the same
                                                  navigation policy as
                                                  the main WebView

  P1                      Tests                   Add regression tests
                                                  for all security
                                                  boundaries
  -----------------------------------------------------------------------

## 3. P0 --- Centralize URL and hostname validation

Inspect `AspNetPortalClient.kt`, `PortalScreen.kt`, `JamabandiApp.kt`,
download handling, and all portal URL entry points.

Create one shared validator, or reuse
`AspNetPortalClient.isAllowedGovernmentHost()` if it is already
suitable. Avoid multiple inconsistent allowlists.

The validator must: - Parse URLs using a standards-compliant parser. -
Normalize hostnames safely (lowercase; handle trailing DNS dot
consistently). - Reject malformed URLs, blank hosts, user-info tricks,
and unapproved IP literals. - Allow only explicitly approved portal
hosts and only the subdomains actually needed. - Use
`host == domain || host.endsWith("." + domain)`, never raw
`endsWith("nic.in")`. - Require HTTPS for navigation, form submission,
downloads, and every redirect. - Reject unexpected ports unless
explicitly documented and approved. - Avoid allowing every `nic.in` or
`gov.in` host just because it shares a suffix.

Apply this policy to main and popup WebViews, `window.open()`, native
HTTP requests, form actions, redirects, action links, and downloads.
External links must not inherit portal cookies or hidden form data.

Add tests for: - Exact approved host. - Intended approved subdomain. -
`attacker-nic.in` rejected. - `jamabandi.nic.in.attacker.example`
rejected. - `attacker.jamabandi.nic.in` accepted only if subdomains are
intentionally allowed. - `jamabandi.nic.in@attacker.example` rejected. -
HTTP, unexpected ports, malformed URLs, and blank hosts rejected. -
Mixed-case hostnames handled safely.

## 4. P0 --- Correct cookie handling

Inspect the custom `SessionCookieJar` in `AspNetPortalClient.kt`. Remove
ad-hoc path matching such as:

``` kotlin
url.encodedPath.startsWith(cookie.path, ignoreCase = true)
```

Prefer the HTTP library's standards-compliant cookie matching (for
example, `cookie.matches(url)`) so domain, host-only/domain, path,
Secure, and expiry semantics are applied consistently. If the current
design cannot preserve these semantics, replace it with a supported
cookie-jar implementation rather than adding more manual checks.

Verify: - Host-only cookies are sent only to the host that set them. -
Domain cookies go only to valid matching hosts. - `/portal` does not
match `/portal-evil`. - Cookie path matching is case-sensitive. - Secure
cookies are sent only over HTTPS. - Expired cookies are not sent. -
`Max-Age` precedence, deletion, and replacement are correct. - Cookies
are never shared with unrelated hosts. - Apex/`www` sharing occurs only
when authorized by the cookie Domain attribute.

Review WebView-to-native synchronization. `CookieManager.getCookie()`
exposes a request-cookie representation, not the original complete
`Set-Cookie` attributes. Do not pretend it preserves Domain, Path,
Secure, HttpOnly, or SameSite. Preserve full metadata where possible;
otherwise isolate WebView and native sessions rather than inventing
permissive defaults. Never log cookie values or session identifiers.

Add deterministic JVM tests for host-only/domain behavior, apex and
`www`, path boundaries and case, Secure, expiry, deletion/replacement,
unrelated domains, and redirects to unapproved hosts. Use an injectable
clock for expiry tests; avoid sleep-based tests.

## 5. P0 --- Validate ASP.NET form actions before POST

Inspect `parseDocumentToPage()` and the native postback flow, including
`executePostWithFallback()`.

Before sending any request: 1. Resolve the form action against the
current page URL. 2. Use the current URL as a fallback only if that is
valid for the actual portal form. 3. Validate the resolved destination
with the shared HTTPS/host policy. 4. Reject external, malformed, HTTP,
or unapproved destinations. 5. Validate every redirect before following
it. 6. Never forward cookies, view state, event validation, hidden
fields, or session data to an unapproved host. 7. Apply the same
validation to dropdown postbacks, buttons, Nakal links, popup actions,
and downloads. 8. On rejection, show a clear recoverable error; do not
silently submit to another URL.

Tests must prove that valid same-host actions work and that external,
malformed, HTTP, and unapproved redirect destinations are rejected
**before any request is transmitted**. Verify no cookie or hidden-field
body is sent on rejection. Use an injected transport or mock server, not
just a validator unit test.

## 6. P0 --- Prevent duplicate POST submissions

Inspect `executePostWithFallback()` and all retry/interceptor logic.

-   Remove automatic retries of POST requests when the request may have
    reached the server.
-   Never replay CAPTCHA submissions, ASP.NET postbacks,
    report-generation actions, or other state-changing forms after an
    uncertain timeout, connection reset, or response-read failure.
-   Retry only if it is provable that the request was never transmitted,
    or a documented idempotency mechanism is actually implemented.
-   A missing response does not prove the server did not process the
    request.
-   Keep GET retry policy separate, bounded, and subject to the same
    URL/HTTPS policy.

When the outcome is uncertain, show a clear message, for example:

> The portal connection was interrupted. We cannot confirm whether the
> request was processed. Return to the portal page and check its current
> state before submitting again.

Do not automatically press submit again or repeat the POST in the
background.

Use a fake transport to test failures before transmission, after request
write, during timeout, and during response reading. Assert request
counts. Confirm GET retry logic cannot accidentally retry POST.

## 7. P1 --- Redirect and transport hardening

-   Validate the initial URL and every redirect target.
-   Require HTTPS at every hop; reject HTTPS-to-HTTP downgrade.
-   Do not forward sensitive headers across origin changes.
-   Let the cookie jar decide cookie eligibility for each destination.
-   Do not manually replay a POST body to another origin.
-   Keep redirect count bounded and detect loops.
-   Use finite connect, read, and call timeouts.
-   Never disable certificate validation or install a permissive trust
    manager.
-   Do not add network workarounds intended to evade portal
    restrictions.

Test approved redirects, unapproved destinations, downgrade attempts,
loops, and redirect limits.

## 8. P1 --- WebView and popup hardening

Apply the shared navigation policy to the main WebView and popup
WebView.

-   Validate `window.open()` and popup destinations.
-   Open external links safely without forwarding portal session data.
-   Review JavaScript dialogs, file chooser, downloads, and external
    intents.
-   Enable JavaScript only where the official portal requires it.
-   Do not expose an unrestricted JavaScript bridge.
-   Do not enable file access, content access, universal file URL
    access, or cross-origin access without a verified requirement.
-   Keep Safe Browsing enabled where supported.
-   Validate download destinations before handing them to Android
    download handling.
-   Do not log sensitive portal content.

For mixed content, prefer `MIXED_CONTENT_NEVER_ALLOW`. Test the official
portal after changing it. If a specific resource genuinely requires
mixed content, document the exact resource and the narrowest exception.
Never allow HTTP navigation or redirects as a workaround.

Blocked destinations must show a clear message and a safe return path,
not a blank screen that appears successful.

## 9. P1 --- Privacy-safe diagnostics

Add structured diagnostics for request stage, host-policy decision, HTTP
status where available, timeout/connection category, POST outcome
certainty, and parser result category.

Never log cookie values, session identifiers, authorization headers,
view state, event-validation values, full POST bodies, personal
land-record data, or sensitive URL query parameters. Redact URLs and
diagnostic exports by default.

## 10. Test and CI acceptance criteria

### Kotlin/JVM tests

-   Host allowlist boundaries and HTTPS/port policy.
-   Cookie domain/path/Secure/expiry semantics.
-   Form action validation.
-   Redirect validation.
-   POST no-replay behavior.
-   Popup URL policy where testable.

### TypeScript tests

-   Preserve existing `nakalPopup.test.ts` behavior.
-   Test malformed, external, and unapproved popup/report links.
-   Ensure extracted links are validated before use.
-   Keep catalog parity and existing server tests passing.

### Integration tests

-   Mock servers for redirects and POST transmission.
-   Prove blocked requests are never sent.
-   Prove sensitive headers/body are not forwarded externally.
-   Verify the uncertain-submission UI state.

Run and report exact outcomes for: - Dependency installation (`npm ci`
or documented equivalent). - TypeScript tests. - ESLint. - Web build. -
Android unit tests. - Android lint. - Release APK assembly. - APK
signature verification. - Version metadata validation. - Artifact
upload/release workflow.

Do not label skipped or unavailable checks as passed. If Android SDK/JDK
or signing secrets are unavailable, state that limitation.

A release candidate is acceptable only after all P0 fixes and regression
tests pass, relevant CI is green, and the release APK is assembled and
signature-verified. Preserve package ID
`com.aistudio.jamabandiharyana.mvrkpx`, signing configuration, and
release policy. Do not publish if a P0 test fails.

## 11. Physical-device verification

After CI passes, install the release APK on a real Android device and
verify: 1. Official portal opens over HTTPS. 2. Normal portal navigation
works. 3. Authentication and CAPTCHA remain in the portal's normal
user-controlled flow. 4. Native dropdown postbacks work. 5. Approved
Nakal/report links and popups work. 6. Lookalike/external hosts and HTTP
downgrade are blocked. 7. Legitimate session behavior works without
cookie leakage. 8. Network interruption during POST does not cause
duplicate submission. 9. Uncertain/blocked requests show a clear
message. 10. Downloads come only from validated destinations. 11.
Offline features and user-import workflows still work. 12. No fabricated
record data or false success state appears.

Use redacted logs and avoid including personal land-record details in
test evidence.

## 12. Live portal and backend limitation

Earlier diagnostics reported that Cloud Run resolved the portal host but
TCP connection to port 443 timed out before TLS/HTTP. Re-test from the
actual deployment environment and report DNS, TCP, TLS, HTTP,
authentication/CAPTCHA, and parsing separately.

This network timeout is not proof that the Android client or parser is
defective. Do not claim backend fetching is fixed based only on unit
tests. Do not add scraping workarounds or bypass portal protections.
Keep the official portal route available. Keep the NIC Haryana
authorization/integration request marked as draft until it is actually
submitted and approved. If Cloud Run still cannot reach the portal,
report an environment/network blocker and pursue an authorized
integration route.

## 13. Implementation phases

### Phase 0 --- Baseline

-   Fetch latest `main`; record branch, commit, version, and CI status.
-   Re-check each finding against current source.
-   Run baseline tests.

### Phase 1 --- Host and form security

-   Centralize URL validation.
-   Enforce exact host boundaries and HTTPS.
-   Validate initial form actions and every redirect.
-   Add tests proving blocked requests are not transmitted.

### Phase 2 --- Cookie correctness

-   Replace ad-hoc cookie matching.
-   Correct WebView/native synchronization or isolate sessions safely.
-   Add RFC behavior tests.

### Phase 3 --- POST reliability

-   Remove uncertain POST retries.
-   Add submission-unknown UI state.
-   Add transport fault-injection tests.

### Phase 4 --- WebView and redirect hardening

-   Secure popup handling, downloads, external links, and mixed content.
-   Apply one navigation policy everywhere.
-   Add regression tests.

### Phase 5 --- CI and release

-   Run all available checks.
-   Fix regressions without weakening security.
-   Build and verify the signed release APK.
-   Publish only after acceptance criteria pass.

### Phase 6 --- Device and authorized portal testing

-   Complete the physical-device checklist.
-   Test live backend connectivity separately.
-   Document network and authorization blockers accurately.

## 14. Required final delivery report

Provide: 1. Baseline branch, commit, version name, and version code. 2.
Exact changed file paths and purpose. 3. Host validation, form action,
cookie, redirect, and POST retry fixes. 4. Tests added and what each
proves. 5. Exact checks run with pass/fail/skipped status. 6. APK URL,
package, version, signature status, and SHA-256 if produced. 7.
Physical-device results or explicit "not tested". 8. Live portal status
broken down by DNS, TCP, TLS, HTTP, authentication/CAPTCHA, and parsing.
9. Remaining blockers and authorization dependencies. 10. Known
limitations.

Use these labels accurately: - **Implemented** --- code change exists. -
**Unit-tested** --- automated tests passed. - **CI-verified** ---
relevant CI job passed. - **APK-verified** --- release APK assembled and
signature checked. - **Device-verified** --- tested on a physical
device. - **Live-portal-verified** --- real authorized portal
interaction succeeded. - **Blocked** --- cannot be completed or verified
due to a stated dependency.

One status is not evidence for another. A green CI run or signed APK
does not prove live portal fetching works.

## 15. Final implementation instruction

Start by inspecting the latest repository state and confirming whether
the findings still apply. Then implement all applicable P0 and P1 fixes,
not merely a plan or tests. Run available checks and provide the
complete delivery report.

If safe implementation depends on unavailable portal behavior,
credentials, network access, or authorization, implement fail-closed
behavior and clearly report the blocker. Preserve the existing app. Do
not introduce unrelated redesigns or features in this repair release.
