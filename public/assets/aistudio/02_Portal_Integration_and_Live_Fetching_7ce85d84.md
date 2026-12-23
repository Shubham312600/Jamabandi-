# JAMABANDI — PART 2: OFFICIAL PORTAL INTEGRATION & LIVE FETCHING

**Repository:** `Shubham312600/Jamabandi-`  
**Portal:** `https://jamabandi.nic.in/`

## Mission
Make existing portal integration reliable while respecting official portal terms, access controls and security. Never bypass CAPTCHA, authentication, rate limits or restrictions. Never invent APIs/endpoints.

## Inspect
Review `PortalCatalog.kt`, TypeScript catalog, `AspNetPortalClient.kt`, WebView screens, popup/download handling, backend portal engine/routes/fetcher, cookie jar, session store, locks, configuration and diagnostics.

## Network diagnosis
Earlier Cloud Run diagnostics showed DNS resolution but TCP port 443 timeout. Re-test and distinguish DNS, TCP, TLS, HTTP, redirect, portal denial, CAPTCHA/auth and parsing failures. Do not call a timeout an Android defect. Do not claim backend live fetching works without a real successful request from the deployed backend.
If network access requires operator approval/allowlisting, document evidence and prepare an authorization request. Keep the NIC request marked draft until actually sent and approved.

## ASP.NET correctness
Verify ViewState, event validation, `__EVENTTARGET`, `__EVENTARGUMENT`, form action, redirects, content type, charset, session continuity, cancellation and timeout handling. Validate the initial form action and every redirect against exact official-host boundaries and HTTPS before forwarding cookies or form fields. Reject external destinations.
Never blindly replay uncertain POST requests. If delivery status is unknown, tell the user and require deliberate refresh/retry.

## Cookies and sessions
Use standards-compliant host-only/domain/path/Secure/expiry/deletion matching. Prefer the HTTP library's native cookie matching over partial custom rules. Do not lose security attributes during WebView/HTTP synchronization. Test apex and `www`, sibling subdomains, path boundaries/case, Secure, expiry, deletion, redirect behavior and per-user isolation.

## CAPTCHA/auth
Keep CAPTCHA user-completed. Never solve or bypass it. Never log CAPTCHA values, credentials, cookies or personal land details. Distinguish invalid/expired CAPTCHA, expired session, auth-required and network failures.

## Module capability matrix
For every module record exact workflow, URL, CAPTCHA/auth needs, native-fetch support, last real verification date, evidence and limitations. Use truthful statuses such as `webview_only`, `offline_calculator`, `requires_captcha`, `requires_auth`, `blocked_network`, `not_verified` and `verified_live` consistent with existing models. A parser test, cache or portal homepage response is not proof of live service.

## UX and tests
Show connecting/loading, CAPTCHA/auth required, timeout, portal unavailable, expired session, no results, parse/download error and success states. Clearly label live vs cached vs local data.
Add tests for allowlisting, HTTPS downgrade, external form actions, redirects, cookies, session expiry/isolation, no POST replay, postback parsing, catalog parity, popup/download and failure classification.

## Acceptance and report
Every advertised module has an honest capability status; WebView remains usable when backend access is blocked; no restriction is bypassed; no sensitive session data is logged. Create `docs/PART_2_PORTAL_INTEGRATION_REPORT.md` with evidence, module matrix, tests and authorization/infrastructure blockers.
