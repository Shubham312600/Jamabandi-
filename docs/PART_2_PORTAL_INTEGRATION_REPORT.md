# JAMABANDI — Part 2: Official Portal Integration & Live Fetching Report

- **Date:** 2026-12-23
- **Application:** Jamabandi Haryana (`com.aistudio.jamabandiharyana.mvrkpx`)
- **Repository:** `https://github.com/Shubham312600/Jamabandi-`
- **Version:** `v1.1.40` (`versionCode = 42`, bumped from `1.1.39` / `versionCode = 41`)
- **Official Portal:** `https://jamabandi.nic.in/`
- **Authorization Document:** `docs/NIC_HARYANA_AUTHORIZATION_REQUEST.md` (**DRAFT — NOT SENT / NOT AUTHORIZED**)

> **Truthfulness Statement:** Backend live fetching against `jamabandi.nic.in` is **NOT verified working** in this environment. Live diagnostics from the Cloud Run preview runtime consistently resolve DNS to `164.100.137.138` and time out at TCP port `443` (`TCP_CONNECTION_FAILED`). No live portal success, git SHA, CI run, or Android Gradle build result is claimed without direct execution evidence.

---

## 1. Live Network Diagnostics Evidence

Direct probes were executed using `runPortalDiagnostics(url, validatePortalUrl, { tcpTimeoutMs: 4500 })` from `Cloud Run (ais-dev-qbdn73lgtldbt35vkga4qn)` on `2026-12-23`:

| Timestamp (UTC) | Correlation ID | Target URL | DNS Stage | Resolved IP | TCP `:443` Stage | Error Code | Total Duration |
|---|---|---|---|---|---|---|---|
| `2026-12-23T05:13:25.116Z` | `688e6f4ef2b2` | `https://jamabandi.nic.in/land%20records/NakalRecord.aspx` | OK (`20 ms`) | `164.100.137.138` | FAIL (`4503 ms`) | `TCP_CONNECTION_FAILED` | `4530 ms` |
| `2026-12-23T05:14:33.732Z` | `b49f196ce22f` | `https://jamabandi.nic.in/` | OK (`13 ms`) | `164.100.137.138` | FAIL (`4505 ms`) | `TCP_CONNECTION_FAILED` | `4525 ms` |
| `2026-12-23T05:14:38.236Z` | `a52692035410` | `https://www.jamabandi.nic.in/` | OK (`1 ms`) | `164.100.137.138` | FAIL (`4502 ms`) | `TCP_CONNECTION_FAILED` | `4503 ms` |

- `httpStatus`, `tlsProtocol`, `tlsAuthorized`, and `contentType` were all `null` because TCP handshake did not complete.
- **Root-Cause Scope:** Both apex (`jamabandi.nic.in`) and `www` (`www.jamabandi.nic.in`) resolve to the same IP (`164.100.137.138`) and time out on TCP `:443` from dynamic cloud egress. This is an **external network/firewall egress blocker**, **not** an Android client parsing or WebView defect.
- All diagnostic output was sanitized via `logPortalDiagnostic` (no cookies, headers, CAPTCHA inputs, or land-record payloads).

---

## 2. Complete Module Capability Matrix (12 Entries)

Matches `src/data/catalog.ts` and `app/src/main/java/com/example/data/portal/PortalCatalog.kt` (`home` + all 11 `catalogModules`). No module is marked `verified_live`.

| # | Module ID | Official URL | Workflow / Record Type | CAPTCHA / Auth | Native Fetcher | Status | `lastVerifiedAt` | Evidence & Limitations |
|---|---|---|---|---|---|---|---|---|
| 1 | `home` | `https://jamabandi.nic.in/` | Portal entry & menu discovery | None / No | Yes (menu/frame) | `not_tested` (runtime blocked) | `null` | DNS OK, TCP `:443` timed out (`cid: b49f196ce22f`). |
| 2 | `nakal` | `https://jamabandi.nic.in/land%20records/NakalRecord.aspx` | Jamabandi Nakal / Fard (`NAKAL`) | Manual CAPTCHA / No | Yes | `captcha_required` | `null` | ASP.NET WebForms; TCP `:443` timed out (`cid: 688e6f4ef2b2`). Use Official Web Portal or Local Import. |
| 3 | `nakal_verify` | `https://jamabandi.nic.in/land%20records/NakalVerification` | Reference verification (`NAKAL`) | Manual CAPTCHA / No | Yes | `captcha_required` | `null` | Requires manual CAPTCHA; unverified live from cloud backend. |
| 4 | `girdawari` | `https://jamabandi.nic.in/land%20records/KhasraGirdawari` | Seasonal crop record (`NAKAL`) | Manual CAPTCHA / No | Yes | `captcha_required` | `null` | Requires active ASP.NET session + manual CAPTCHA; unverified live. |
| 5 | `mutation` | `https://jamabandi.nic.in/land%20records/MutationStatus` | Mutation / Intkal status (`MUTATION`) | Manual CAPTCHA / No | Yes | `captcha_required` | `null` | Requires manual CAPTCHA; unverified live. |
| 6 | `court_cases` | `https://jamabandi.nic.in/CourtCases/CourtCases` | Revenue/civil court status (`OTHER`) | Manual CAPTCHA / No | Yes | `captcha_required` | `null` | Requires manual CAPTCHA; unverified live. |
| 7 | `deed` | `https://jamabandi.nic.in/DSNakal/ShowDeedFileNew` | Registered deed lookup (`DEED`) | Manual CAPTCHA / No | Yes | `captcha_required` | `null` | Requires manual CAPTCHA; unverified live. |
| 8 | `appointment_slots` | `https://jamabandi.nic.in/HARIS/AMSAptSlotsNew` | Sub-Tehsil slot availability (`DEED`) | Manual CAPTCHA / No | Yes | `captcha_required` | `null` | Requires active session; unverified live. |
| 9 | `collector_rates` | `https://jamabandi.nic.in/land%20records/CollectorRate` | Collector circle rates (`OTHER`) | No / No | Yes | `not_tested` | `null` | Not verified live from cloud backend (TCP `:443` timeout). |
| 10 | `stamp_duty` | `https://jamabandi.nic.in/` (local engine) | Statutory Stamp Duty estimator (`OTHER`) | No / No | No | `offline_calculator` | `null` | Computed locally on-device; never fetched from `jamabandi.nic.in`. |
| 11 | `map` | `https://jamabandi.nic.in/CadastralMaps/CadastralMaps` | Interactive cadastral maps (`MAP`) | No / No | No | `browser_only` | `null` | Interactive map viewer requires full browser/WebView session. |
| 12 | `deed_templates` | `https://jamabandi.nic.in/DefaultPages/DeedTemplates` | Public deed templates (`DEED`) | No / No | Yes | `not_tested` | `null` | Not verified live from cloud backend (TCP `:443` timeout). |

---

## 3. URL Allowlist & Consistency Audit

- **Runtime Allowlist (4 exact HTTPS hosts):** `jamabandi.nic.in`, `www.jamabandi.nic.in`, `haris.jamabandi.nic.in`, `halris.jamabandi.nic.in` — enforced identically in `PortalUrlPolicy.kt`, `src/server/portalEngine.ts`, and now `src/data/catalog.ts` (`isAllowedCatalogUrl`).
- **Fixed in Part 2:**
  1. `src/data/catalog.ts`: `resolvePortalUrl()` now validates discovered menu links via `isAllowedCatalogUrl()` (matching Android's `PortalCatalog.kt`), rejecting non-HTTPS, credentialed, custom-port, or foreign host links.
  2. `docs/NIC_HARYANA_AUTHORIZATION_REQUEST.md`: Updated Section 5 to accurately list all 4 allowlisted hosts (previously omitted `haris.jamabandi.nic.in` and `halris.jamabandi.nic.in`).

---

## 4. ASP.NET WebForms Correctness & Transport Audit

| Area | Status | Details & Part 2 Fixes |
|---|---|---|
| Hidden fields (`__VIEWSTATE`, `__EVENTVALIDATION`, `__EVENTTARGET`, `__EVENTARGUMENT`) | Verified via unit tests | Extracted from form scope and posted verbatim on postbacks; dropped `__VIEWSTATE` triggers `SESSION_EXPIRED` handling. |
| Form action validation | Verified | External/HTTP/error-path actions are mapped to `INVALID_ACTION_SENTINEL` and blocked with zero outbound requests. Fixed `/api/portal/captcha` in `server.ts` to also validate `page.formActionUrl` and forward newly issued `sessionToken`. |
| Redirect handling (`301`/`302`/`303`/`307`/`308`) | Fixed & hardened | Manual redirect loop (max 5 hops, cycle detection, allowlist re-validation per hop). Cross-origin `307`/`308` POST redirects are blocked. Cross-host redirects strip `Cookie`, `Authorization`, `Origin`, `Referer`. **Part 2 fix:** Added `stripBodyHeadersForGetRedirect()` in both `fetchWithTimeout()` and `fetchPortalWithSafeRedirects()` to strip `Content-Type`, `Content-Length`, `Content-Encoding`, and `Transfer-Encoding` when `303`/`301`/`302` converts `POST` → `GET`. |
| Charset decoding | Fixed | **Part 2 fix:** Added `decodeTextWithCharset()` respecting `Content-Type` `charset` (`windows-1252`, `iso-8859-1`, `latin1`, `utf-8` fallback) in `submitLivePostBack()` and `fetchLiveEmbedFrame()`. |
| Content-Type & payload size guards | Fixed | **Part 2 fix:** `submitLivePostBack()` now rejects non-HTML/binary responses (e.g., `application/pdf`) before `cheerio.load()`. `fetchLiveEmbedFrame()` now enforces `SAFE_ASSET_PREFIXES` and a `10 MB` cap on non-HTML responses. `server.ts` `/api/portal/asset` serves `image/svg+xml` with `Content-Disposition: attachment` and `Content-Security-Policy: default-src 'none'; sandbox`. |
| CAPTCHA MIME validation | Fixed | **Part 2 fix:** `fetchCaptchaImageAsDataUrl()` no longer blindly defaults missing `Content-Type` to `image/png`; it accepts verified `SAFE_IMAGE_MIMES` or magic-byte sniffing (`PNG`, `JPEG`, `GIF`, `WEBP`, `BMP`) only when `Content-Type` is empty/`application/octet-stream`, rejecting HTML error pages. |
| No blind POST replay | Verified | Timeouts, resets, `5xx`, `408`, and error pages transmit **exactly 1 POST** and surface `SUBMISSION_UNCERTAIN` / `SESSION_EXPIRED`. |
| WebView SSL / Downloads / Popups | Verified (static inspection) | `PortalScreen.kt` cancels TLS errors (`handler?.cancel()`), validates download URLs with `PortalUrlPolicy.validatePortalUrl()`, disables third-party cookies on main and popup WebViews, and flushes cookies safely. |

---

## 5. Cookie & Session Isolation Audit

- **Android (`PortalCookieJar.kt`):**
  - Delegates strictly to OkHttp's native `cookie.matches(url)` (standard RFC 6265: host-only cookies on `jamabandi.nic.in` are **not** sent to `www.jamabandi.nic.in`; `Domain=` cookies share per RFC 6265; case-sensitive path boundaries; `Secure`; expiry & `Max-Age=0`).
  - Reverse WebView → HTTP sync is intentionally disabled (`syncCookiesFromWebView` returns `false`) to avoid dropping `Domain`/`Path`/`Secure`/`HttpOnly`/`SameSite` attributes.
- **Node.js Backend (`src/server/cookieJar.ts`):**
  - Enforces path boundary matching, **case-sensitive** path matching (`/Portal/Nakal` does not match `/portal`), `Secure`, `HttpOnly`, `SameSite`, `Max-Age` precedence over `Expires`, deletion, replacement, and rejection of public suffixes (`nic.in`, `gov.in`, `haryana.gov.in`) and foreign domains.
  - **Documented Parity Difference:** Unlike OkHttp's strict host-only matching, `cookieJar.ts` intentionally defines `APEX_PORTAL_PAIR` (`jamabandi.nic.in` ↔ `www.jamabandi.nic.in`) so host-only session cookies survive apex/`www` failover inside the backend proxy; sibling subdomains (`haris.jamabandi.nic.in`, `halris.jamabandi.nic.in`, `other.jamabandi.nic.in`) remain strictly isolated.
- **Per-User Session Isolation (`server.ts`, `portalEngine.ts`, `sessionStore.ts`):**
  - Each session issues a cryptographic ownership token stored as an HMAC-SHA256 hash and verified with `crypto.timingSafeEqual`.
  - Owner cookie `jb_session_tok` is set with `HttpOnly`, `Path=/api/portal`, `Max-Age=7200`, and `SameSite=None; Secure; Partitioned` over HTTPS (`SameSite=Lax` on local HTTP).
  - Requests for an active session missing or mismatching the ownership token return `403` (`HTTP_ACCESS_DENIED`).
  - Concurrent per-session operations are serialized by `SessionOperationLock`.
  - **Deployment Caveat:** Default `InMemorySessionStore` is single-instance volatile memory (max 200 sessions, 2-hour default TTL); multi-instance Cloud Run scaling requires an external encrypted session store if sticky routing is unavailable.

---

## 6. CAPTCHA, Auth & Logging Hygiene Audit

- **CAPTCHA / Auth Compliance:** Strictly manual, user-solved CAPTCHA challenges. Zero OCR, zero auto-solving, zero synthetic tokens, zero rate-limit or auth bypass.
- **Logging Hygiene:** `logPortalDiagnostic()` logs only `ts`, `cid`, `mod`, `stage`, sanitized `host`, `ms`, `status`, `code`, `attempt`, and `src`. Cookies, CAPTCHA values, credentials, headers, and personal land-record payloads are never logged.

---

## 7. Verification & Test Outcomes

### Executed in This Environment
- **Live Cloud Run Network Diagnostics (`runPortalDiagnostics`):** 3 probes completed (`cid: 688e6f4ef2b2`, `b49f196ce22f`, `a52692035410`) — all DNS OK (`164.100.137.138`), all TCP `:443` `TCP_CONNECTION_FAILED`.
- **New/Updated TypeScript Tests Added:**
  - `src/server/cookieJar.test.ts`: case-sensitive path matching & sibling subdomain isolation (`haris` / `halris` / apex / `www`).
  - `src/server/portalSecurity.test.ts`: `resolvePortalUrl()` allowlisting, `303` POST→GET `Content-Type`/`Content-Length` stripping, `windows-1252` decoding, binary PDF rejection on POST, CAPTCHA empty-header HTML rejection + PNG magic-byte sniffing, and `getOrCreateSession()` ownership isolation.
- **Final Verification Commands:** Executed directly after this report (see verification step below: `tsc --noEmit`, `tsx --test src/server/*.test.ts src/utils/*.test.ts`, Kotlin delimiter check, `compile_applet`, and `lint_applet`).

### Not Executable in This Environment (External Tooling Blocker)
- No `.git/`, `gh`, JDK (`java`/`javac`), Gradle, `kotlinc`, or Android SDK is installed in this container.
- Therefore, Android Gradle unit tests (`PortalSecurityTest.kt`, `ExampleUnitTest.kt`), Android Lint, debug/release APK/AAB compilation, and `aapt2`/`apksigner` checks must run in GitHub Actions CI or a local Android SDK environment.
- No git commit or push could be performed from this container because `.git/` is absent.

---

## 8. Authorization & Infrastructure Blockers

1. **NIC Haryana Authorization:** `docs/NIC_HARYANA_AUTHORIZATION_REQUEST.md` remains **DRAFT — NOT SENT / NOT AUTHORIZED**. Complete bracketed contact/volume placeholders and obtain written guidance before claiming authorized server-side integration.
2. **Cloud Run Egress (`TCP_CONNECTION_FAILED` on `:443`):** Dynamic Cloud Run egress is blocked/timed out reaching `164.100.137.138:443`. If NIC Haryana approves server-side access, provision **Direct VPC Egress + Cloud NAT** with a reserved static IP address for allowlisting. Until then, citizens should use the **Official Web Portal** (direct device-side WebView) or **Local Import** fallback.
3. **Device / CI Verification:** Android E2E testing on a real Haryana residential/mobile IP network and Gradle CI verification remain required before releasing `v1.1.40` (`versionCode = 42`).
