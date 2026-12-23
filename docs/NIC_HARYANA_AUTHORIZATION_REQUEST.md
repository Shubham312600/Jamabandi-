# Authorization & Technical Integration Request — Jamabandi Haryana (`jamabandi.nic.in`)

> **Status:** DRAFT — NOT SENT / NOT AUTHORIZED.  
> Complete all bracketed placeholders (`[ ... ]`) before submitting to NIC Haryana / Department of Revenue & Disaster Management, Government of Haryana. Do not claim server-side authorization until written approval or official API documentation is received.

## 1. Applicant & Application Identity
- **Application Name:** Jamabandi Haryana (Civic Land Records Companion)
- **Android Application ID:** `com.aistudio.jamabandiharyana.mvrkpx`
- **Repository:** `https://github.com/Shubham312600/Jamabandi-`
- **Current Version:** `v1.1.41` (`versionCode 43`)
- **Developer / Contact Name:** `[Full Legal Name / Organization]`
- **Official Contact Email:** `[developer@example.com]`
- **Phone Number:** `[+91-XXXXXXXXXX]`

## 2. Purpose & Citizen Benefit
This independent civic utility helps Haryana residents view official land records, understand revenue terminology in English and Hindi, estimate statutory Stamp Duty & registration fees offline, and store user-downloaded record PDFs locally. The app does **not** claim to be an official government app and does **not** modify, resell, or scrape land records in bulk.

## 3. Requested Access & Modules
Please advise which of the following modules are approved for programmatic/API integration versus direct browser/WebView-only citizen access:

| Module | Official URL | Requested Data Scope | Current Status |
|---|---|---|---|
| Jamabandi Nakal (`nakal`) | `https://jamabandi.nic.in/land%20records/NakalRecord.aspx` | User-initiated lookup form & resulting record display/PDF | `captcha_required` |
| Nakal Verification (`nakal_verify`) | `https://jamabandi.nic.in/land%20records/NakalVerification` | Reference verification lookup | `captcha_required` |
| Khasra Girdawari (`girdawari`) | `https://jamabandi.nic.in/land%20records/KhasraGirdawari` | Seasonal crop record lookup | `captcha_required` |
| Mutation / Intkal (`mutation`) | `https://jamabandi.nic.in/land%20records/MutationStatus` | Mutation status lookup | `captcha_required` |
| Court Cases (`court_cases`) | `https://jamabandi.nic.in/CourtCases/CourtCases` | Revenue/civil court status | `captcha_required` |
| Registered Deeds (`deed`) | `https://jamabandi.nic.in/DSNakal/ShowDeedFileNew` | Registered deed lookup | `captcha_required` |
| Appointment Slots (`appointment_slots`) | `https://jamabandi.nic.in/HARIS/AMSAptSlotsNew` | Sub-Tehsil slot availability | `captcha_required` |
| Collector Rates (`collector_rates`) | `https://jamabandi.nic.in/land%20records/CollectorRate` | District/village minimum circle rates | `not_tested` |
| Deed Templates (`deed_templates`) | `https://jamabandi.nic.in/DefaultPages/DeedTemplates` | Public deed format templates/SOPs | `not_tested` |

*(Stamp Duty Calculator runs fully offline locally; Cadastral Map remains browser/WebView-only.)*

## 4. Request Pattern, Volume & Rate Limits
- **Trigger Model:** Strictly **user-initiated** lookups only. No background bulk scraping, crawling, or automated indexing.
- **Proposed Rate Limits:** Max 60 portal requests/minute per client IP globally, max 12 diagnostic requests/minute, strict per-session serialization, and bounded timeouts (no blind replay of submitted CAPTCHAs or POST forms).
- **Estimated Initial Volume:** `[e.g., < 500 user-initiated lookups/day during pilot]`

## 5. Security, Privacy & Data Retention Controls
- **No Credential / Secret Storage:** Application does not store citizen passwords or bypass authentication.
- **Session Isolation:** Per-user isolated RFC 6265 cookie jars (`ASP.NET_SessionId` never shared across users), `HttpOnly` + `SameSite` owner cookie tokens, AES-256-GCM encryption support for session envelopes (`SESSION_ENCRYPTION_KEY`).
- **Transport Security:** Strict HTTPS with TLS certificate verification enabled; host allowlist restricted exclusively to `jamabandi.nic.in`, `www.jamabandi.nic.in`, `haris.jamabandi.nic.in`, and `halris.jamabandi.nic.in`; SSRF blocking of private/reserved IP ranges; redirect loop and cross-host sensitive-header stripping.
- **CAPTCHA Compliance:** Manual user-solved CAPTCHA only; zero automation, zero synthetic tokens, zero bypass attempts.
- **Logging Hygiene:** Logs store correlation IDs, stage names, durations, HTTP status codes, and error codes only — **never** cookies, CAPTCHA answers, headers, or personal land-record details.
- **Data Retention & Deletion:** Backend holds transient session state only for the session TTL and retains zero land-record payloads in a central database. Users may reset sessions and delete locally imported/saved files at any time.

## 6. Cloud Infrastructure & Network Details
- **Current Preview Backend Runtime:** Cloud Run (`asia-east1`)
- **Observed Connectivity Finding (2026-12-21 & re-verified 2026-12-23):**
  - `2026-12-23T05:13:25.116Z` (`cid: 688e6f4ef2b2`) — `https://jamabandi.nic.in/land%20records/NakalRecord.aspx`: DNS resolved to `164.100.137.138` (`20 ms`), TCP `:443` timed out (`4503 ms`, `TCP_CONNECTION_FAILED`).
  - `2026-12-23T05:14:33.732Z` (`cid: b49f196ce22f`) — `https://jamabandi.nic.in/`: DNS resolved to `164.100.137.138` (`13 ms`), TCP `:443` timed out (`4505 ms`, `TCP_CONNECTION_FAILED`).
  - `2026-12-23T05:14:38.236Z` (`cid: a52692035410`) — `https://www.jamabandi.nic.in/`: DNS resolved to `164.100.137.138` (`1 ms`), TCP `:443` timed out (`4502 ms`, `TCP_CONNECTION_FAILED`).
- **Proposed Egress Option (only if approved):** Dedicated Cloud Run **Direct VPC Egress + Cloud NAT** with a reserved static IP address (`[static IP to be provisioned after written confirmation]`).

## 7. Specific Questions / Requests to NIC Haryana
1. Is there an official, documented REST/SOAP API or sandbox environment (e.g., via API Setu / DigiLocker / WEB-HALRIS) available for authorized civic applications?
2. What is the approved authentication, rate-limit, and CAPTCHA policy for mobile/web companion access?
3. If server-side WebForms integration is not permitted, should our app remain strictly on direct device-side browser/WebView navigation plus user-initiated local document import?
4. If server-side access **is** permitted, please confirm the approval process for allowlisting a fixed Cloud Run NAT egress IP.
5. Please provide any attribution, disclaimer, or data-retention conditions required for written approval.

---

**Submission Record (fill once sent):**
- Submitted Date: `[YYYY-MM-DD]`
- Submission Channel / Reference No.: `[e.g., email / ticket ID]`
- Written Approval Received: `[No / Yes — attach reference]`
