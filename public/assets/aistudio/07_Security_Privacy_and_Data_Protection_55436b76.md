# JAMABANDI — PART 7: SECURITY, PRIVACY & DATA PROTECTION

**Repository:** `Shubham312600/Jamabandi-`

## Mission
Harden Android and backend security while preserving legitimate portal behavior.

## Threat model
Document sensitive data, storage locations, trust boundaries (Android/WebView/backend/portal), third-party SDKs, retention and realistic threats. Minimize collection of personal land data.

## Android review
Inspect exported components, intents/deep links, permissions, FileProvider, WebView, JavaScript bridges, mixed content, cleartext traffic, backup/data-extraction rules, network security config, PendingIntents and release/debug flags.

## WebView
Use exact host boundary checks; reject lookalike suffix domains and HTTP downgrade redirects. Validate popups/downloads. Disable file/content access unless needed. Minimize mixed content. Do not expose powerful bridges to untrusted pages. Prevent cookie leakage to external hosts.

## Sessions and backend
Use secure random identifiers, expiry, cleanup and user isolation. Protect persisted cookies, enforce HTTPS, validate every redirect/form action and never log credentials, cookies, CAPTCHA or personal land data. Review backend authentication/authorization, ownership, validation, body limits, rate limits, CORS/CSRF, SSRF, timeouts, concurrency, errors, secrets and dependencies. Do not expose arbitrary URL fetch endpoints.

## Local data
Decide encryption-at-rest requirements. Use Android Keystore-backed key management where appropriate. Never hardcode keys or store keys beside encrypted data. Define backup exclusions or consent-based encrypted backup. Protect PDFs/metadata, clean temporary files and provide predictable deletion/export.

## Privacy
Explain what is stored locally, sent to backend/portal, analytics/crash reporting, retention, deletion/export and optional integrations. Do not claim end-to-end encryption or zero collection unless verified.

## Security tests
Test hostname suffix attacks, HTTP downgrade, external form actions, cookie/session isolation, path traversal, malicious/oversized imports, unauthorized API access, SSRF, secret leakage, backup/restore and replay prevention. Run static/dependency scans and classify findings.

## Acceptance and report
No unresolved high-severity issue without mitigation; no committed secrets; strict trust boundaries; explicit retention/backup behavior; tests cover security boundaries. Create `docs/PART_7_SECURITY_PRIVACY_REPORT.md` with threat model, findings, severity, fixes, tests and residual risks.
