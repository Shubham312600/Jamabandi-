# PART 7: Security, Privacy & Data Protection Report — Jamabandi Haryana

- **Version:** `v1.1.43` (`versionCode = 45`)
- **Scope:** Threat model, Android manifest & WebView review, backend session/CSRF/header hardening, local storage & backup policy, privacy disclosure, dependency audit, and automated regression tests.

---

## 1. Threat Model Summary

| Asset / Boundary | Threat | Primary Mitigation |
|---|---|---|
| Official Portal Proxy (`jamabandi.nic.in`) | SSRF, open proxy, host suffix spoofing, HTTP downgrade | Exact HTTPS host allowlist (`jamabandi.nic.in`, `www.jamabandi.nic.in`, `haris.jamabandi.nic.in`, `halris.jamabandi.nic.in`), private/reserved IP blocking (`isPrivateOrReservedIp`), HTTPS-only enforcement inside `performSingleHttpsGet`, redirect loop cap. |
| User Sessions & Cookies | Cross-user session bleed, CSRF on state-changing routes, hijacking | Per-user isolated RFC 6265 cookie jars, `HttpOnly` + `SameSite` (`Lax` local / `None; Secure; Partitioned` HTTPS) owner tokens, AES-256-GCM encryption support (`SESSION_ENCRYPTION_KEY`), Origin-based CSRF validation middleware on state-changing `/api/portal/*` JSON routes. |
| Android WebView & Device Storage | Mixed content, file-URI access, MitM via user CAs, cloud backup leakage | `network_security_config.xml` (cleartext disabled, system CAs only), `usesCleartextTraffic="false"`, `allowFileAccess=false`, `allowContentAccess=false`, `allowFileAccessFromFileURLs=false`, `allowUniversalAccessFromFileURLs=false`, `mixedContentMode=MIXED_CONTENT_NEVER_ALLOW`, `setAcceptThirdPartyCookies(..., false)`, unconditional SSL error cancellation, zero `addJavascriptInterface` bridges, backup/extraction rules excluding `records/`, Room DB, and `app_webview/`. |
| Local Vault & Backups | Path traversal filenames, oversized imports, prototype pollution, embedded keys | `sanitizeVaultFilename`, 5 MB import cap, strict schema check, rejection of nested secret/token/prototype-pollution keys (`__proto__`, `constructor`, `prototype`, `encryptionKey`, `privateKey`, `sessionToken`, `apiKey`, `password`, `secret`). |
| Diagnostics & Logs | Leakage of cookies, CAPTCHA answers, query tokens, or stack traces | Sanitized structured diagnostic logs, `redactUrlForLogs` helper, centralized Express error handler returning clean JSON (400/413/500) without stack traces. |

---

## 2. Findings & Remediations Applied in `v1.1.43`

| ID | Severity | Finding | Remediation Applied | Status |
|---|---|---|---|---|
| P7-01 | Medium | Android manifest relied solely on `usesCleartextTraffic="false"` without an explicit `network_security_config.xml` restricting trust anchors to system CAs. | Added `app/src/main/res/xml/network_security_config.xml` (cleartext off globally and per portal domain; `<certificates src="system" />` only) and wired `android:networkSecurityConfig` in `AndroidManifest.xml`. | Fixed |
| P7-02 | Medium | Express backend lacked global baseline security headers (`X-Content-Type-Options`, `Referrer-Policy`, `Permissions-Policy`, `Cross-Origin-Opener-Policy`, conditional HSTS) and disabled `X-Powered-By`. | Added `securityHeadersMiddleware` in `src/server/securityHeaders.ts`, disabled `x-powered-by`, and mounted globally in `server.ts`. Deliberately omitted `X-Frame-Options: DENY` so embedded preview iframes continue working. | Fixed |
| P7-03 | Medium | Cookie-authenticated JSON `POST` routes under `/api/portal/*` did not validate the `Origin` header against `Host`/`X-Forwarded-Host`. | Added `isOriginAllowedForCsrf` middleware on state-changing `/api/portal/*` routes. Explicitly exempted `/api/portal/frame` because `PortalScreen.tsx` sandboxes the iframe without `allow-same-origin` (emitting `Origin: null` on ASP.NET form POSTs). | Fixed |
| P7-04 | Low | `performSingleHttpsGet()` in `src/server/diagnostics.ts` retained an `http` fallback branch. | Removed the `http` import and rejected non-HTTPS URLs inside `performSingleHttpsGet()` as defense-in-depth. | Fixed |
| P7-05 | Low | Express had no centralized error handler for malformed JSON (`400`), oversized bodies (`413`), or unexpected exceptions (`500`). | Added centralized JSON error middleware in `server.ts` suppressing stack traces and internal paths. | Fixed |
| P7-06 | Low | `validateVaultBackupManifestJson()` in `src/utils/vault.ts` checked top-level `encryptionKey`/`privateKey` only and did not guard nested records or prototype-pollution keys. | Extended validation to reject nested secret/token keys and `__proto__`/`constructor`/`prototype`. | Fixed |
| P7-07 | Info | Web Settings lacked a visible Privacy & Data Protection disclosure panel matching Android's Privacy Policy dialog. | Added localized EN/HI Privacy & Data Protection section (`data-testid="settings-privacy-section"`) in `src/screens/SettingsScreen.tsx`. | Fixed |

---

## 3. Existing Safeguards Verified

- **Secret Scan (`src`, `app/src`, `server.ts`):** Zero hardcoded API keys, tokens, or private keys detected.
- **Dangerous DOM/Eval Scan:** Only `innerHTML` usage is safe empty reset (`list.innerHTML=''` inside the in-page dropdown picker); only `new Function` usage is syntax verification inside `src/server/portalSecurity.test.ts`.
- **Android Manifest & Backup Policy:** `FileProvider` is `exported="false"` scoped to `files/records/`. Both `backup_rules.xml` (API 23–30) and `data_extraction_rules.xml` (API 31+) exclude `records/`, `jamabandi_vault.db` (plus `-wal`/`-shm`), and `app_webview/`.
- **WebView Hardening (`PortalScreen.kt` / `JamabandiApp.kt`):** File/content/universal access disabled, `MIXED_CONTENT_NEVER_ALLOW`, `saveFormData = false`, `safeBrowsingEnabled = true`, third-party cookies disabled, SSL errors cancelled unconditionally, zero `addJavascriptInterface` bridges.
- **CAPTCHA Integrity:** Manual user-solved CAPTCHA only; no automation, no synthetic tokens, no blind replay after uncertain POST outcomes.

---

## 4. Dependency Audit (`bun audit --json`, `bun 1.4.5`)

Lockfile is `bun.lock` (no `package-lock.json`). Transitive advisories reported under `cheerio ^1.2.0`:

| Package | Version Range Affected | Severity | Advisories |
|---|---|---|---|
| `domutils` | `>=1.3.0 <=4.0.2` | 2 High, 4 Moderate | `GHSA-42h4-gpjh-8xhf`, `GHSA-67qx-9g9r-35qr` (+ 4 moderate) |
| `parse5` | `>=7.0.0 <8.1.1` | 1 High | `GHSA-wp8c-jm64-5g84` |
| `css-what` | `>=3.0.0 <8.1.0` | 3 Moderate | `GHSA-4x64-245j-54h4`, `GHSA-2xp8-p559-r942`, `GHSA-9j36-46c5-8qff` |

**Mitigation & Residual Risk:** Partially mitigated by `MAX_HTML_BYTES = 5 MB` response cap and exact official-host allowlisting. Destructive `audit fix` was intentionally avoided to preserve runtime stability; upgrading `cheerio` (or pinning patched transitive overrides once upstream releases compatible versions) is tracked as follow-up work.

---

## 5. Automated Security Tests

Added `src/server/securityHardening.test.ts` (6 new tests covering CSRF Origin validation, SSRF IP blocking including mapped IPv6 and cloud metadata, URL suffix/downgrade/IP rejection, external ASP.NET form action neutralization & session isolation, sensitive URL query redaction, path traversal sanitization, and secret/oversized/prototype-pollution backup import rejection).

- `npx --yes tsc --noEmit` — exit `0`.
- `npx --yes tsx --test src/server/*.test.ts src/utils/*.test.ts` — **91/91 tests passed** across 9 suites.
- Kotlin static delimiter check — **42/42 files, 0 issues**.

---

## 6. Honest Residual Risks & Disclosures

- **Local Storage Notice:** This app does **not** claim "end-to-end encryption" or "zero data transmission". Browser companion preferences and saved records live in local browser storage; Android stores saved PDFs and Room metadata in app-private storage excluded from cloud backup by default.
- **Persistent Session Key in Production:** When deploying the Node.js backend in production with multi-instance/persistent sessions, configure `SESSION_ENCRYPTION_KEY` via environment secret management (never commit keys to the repo).
- **Android Device / Gradle Verification:** Not executed locally because JDK, Gradle, `kotlinc`, and Android SDK are unavailable in this container.
- **Official Portal Connectivity & Authorization:** Cloud Run egress TCP `:443` to `jamabandi.nic.in` (`164.100.137.138`) times out (`TCP_CONNECTION_FAILED`). `docs/NIC_HARYANA_AUTHORIZATION_REQUEST.md` remains **DRAFT — NOT SENT / NOT AUTHORIZED**.
