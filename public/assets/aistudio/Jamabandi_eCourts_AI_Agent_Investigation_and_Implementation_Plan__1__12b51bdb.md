# JAMABANDI — eCourts AI Capability Port & Full-App Agent Plan

**Target:** `Shubham312600/Jamabandi-`  
**Reference:** `Shubham312600/ecourts`  
**Date:** 23 December 2026  
**Scope:** Investigation, architecture, feature inventory, security plan and phased AI implementation. This is a plan only; no repository files were changed.

## 1. Executive decision

This is feasible. Bring the eCourts AI capability set into Jamabandi using a **native Android AI assistant + the existing Express backend + Gemini function calling + a typed Android tool registry**.

The goal is an assistant that can understand requests such as:
- “Open Nakal lookup.”
- “Check whether the portal is reachable.”
- “Select this district and village.”
- “Explain the current form.”
- “Help me complete this lookup.”
- “Save this result in my Vault.”
- “Explain this PDF in simple Hindi.”
- “Calculate the land area.”
- “Open the Stamp Duty calculator.”

Gemini must not have unrestricted access to Android, Room, files, WebView, or arbitrary URLs. It proposes a named tool call. Jamabandi validates the tool, obtains approval when needed, executes a narrowly scoped function, and returns a sanitized result.

## 2. Repositories inspected

Inspected the following `main` branch snapshots:

| Repository | Inspected commit |
|---|---|
| `Shubham312600/ecourts` | `d9cc4a13941f1a05149a8acf1428c35043ffd566` |
| `Shubham312600/Jamabandi-` | `61594f59be3a8bd7d0f12b7a629712e5dea03798` |

Jamabandi inspected version metadata: **1.1.46 / versionCode 48**, application ID `com.aistudio.jamabandiharyana.mvrkpx`.

### eCourts files inspected
`README.md`, `package.json`, `server.ts`, `src/screens/AiAssistantScreen.tsx`, `src/screens/AdvocateToolsScreen.tsx`, `src/App.tsx`, `src/types.ts`, `src/lib/firebase.ts`, `src/lib/repository.ts`, `firestore.rules`.

### Jamabandi files inspected
`package.json`, `server.ts`, `.env.example`, `src/shared/types.ts`, `src/App.tsx`, `app/build.gradle.kts`, `app/src/main/java/com/example/ui/JamabandiApp.kt`, `JamabandiViewModel.kt`, `JamabandiRepository.kt`, and `PortalCatalog.kt`.

These are inspected snapshots; check latest `main` again before implementation.

## 3. What eCourts AI provides

### 3.1 Gemini backend
The eCourts `server.ts`:
- uses `@google/genai` and server-side `GEMINI_API_KEY`;
- exposes `/api/ai/status`, `/api/ai/test`, `/api/ai/chat`, `/api/ai/draft`;
- sends persona instructions, recent chat history, app context and optional memory to Gemini;
- accepts up to four PDF/image attachments;
- asks Gemini for structured JSON containing a reply and proposed actions;
- provides a separate AI legal-drafting endpoint.

### 3.2 Assistant UI
`AiAssistantScreen.tsx` provides:
- chat, new session and history;
- selectable personas and quick prompts;
- voice dictation via browser SpeechRecognition;
- PDF/image attachments (up to four; 5 MB each);
- chat persistence through callbacks;
- visible executed-action results.

For Android, implement equivalent behavior using Compose, Android speech APIs and the Storage Access Framework/Photo Picker—not browser APIs.

### 3.3 Memory and context
eCourts supports personas (advocate, simple litigant, executive, deep research, bilingual) and active memory categories. Its app sends a context summary of saved cases/reminders to Gemini.

Jamabandi should use domain-appropriate personas:
- Simple Citizen (plain Hindi/English);
- Haryana Land Records Guide;
- Revenue/Registry Procedure Assistant;
- Document Explainer;
- Deep Analysis;
- Hinglish Bilingual.

Memory must be opt-in, visible and editable. Do not silently store owner names, khasra details or document contents.

### 3.4 App actions
The eCourts system prompt advertises navigation, opening tools, case lookup, reminders, holidays, saved cases, memory, theme, and eVehicle actions. `App.tsx` has a client-side `executeAiActions()` switch that performs some actions.

**Finding:** the inspected prompt advertises more action types than the inspected client executor handles. Some vehicle actions and other commands have no corresponding executor branch. Errors are also caught and skipped without a structured failure result. Treat this repository as a useful reference, not proof that every advertised action is complete.

## 4. Jamabandi readiness and gaps

### Already present
- Native Kotlin/Jetpack Compose Android app.
- `JamabandiViewModel` with `StateFlow` and coroutine-based operations.
- Room repository/database for saved records and plot presets.
- Vault and PDF workflows.
- Native portal models for form fields, dropdowns, radio groups, CAPTCHA, session status and result tables.
- `AspNetPortalClient` and portal session handling.
- Existing Express/TypeScript backend with `/api/portal/*`.
- Portal diagnostics, resilience, caching and security helpers.
- React/Vite companion frontend.

### Missing in inspected baseline
- `@google/genai` in Jamabandi `package.json`.
- `GEMINI_API_KEY` in Jamabandi `.env.example`.
- `/api/ai/*` endpoints.
- Native Android AI chat screen/navigation destination.
- Android Gemini client/coordinator.
- Typed Jamabandi AI tool registry.
- Bridge from Gemini tool requests to native ViewModel/repository operations.
- AI chat/memory Room entities in the inspected entity inventory.
- Enabled Firebase Auth/Firestore dependencies: these are commented out in `app/build.gradle.kts`.

**Critical architecture difference:** eCourts executes actions inside its React `App.tsx`. Jamabandi's main app is native Android. The Express server cannot directly operate a Compose screen or access a local Room database. Android must execute local tools through a dedicated bridge.

## 5. Target architecture

```text
Android Compose AI Chat
  ├─ Chat/history/persona/voice/attachments
  ├─ Pending tool approval UI
  └─ Execution timeline/results
          |
          v
AiAgentCoordinator
  ├─ conversation state
  ├─ pending function calls
  ├─ approval policy
  └─ typed result handling
          |
          v
JamabandiToolRegistry (explicit allowlist)
  ├─ navigation and app state
  ├─ portal services and diagnostics
  ├─ dropdown/postback/CAPTCHA handoff
  ├─ Vault/PDF/local records
  ├─ calculators and guides
  └─ preferences
          |
          +---- existing ViewModel / Room / Portal Client
          |
          | HTTPS
          v
Existing Express backend
  ├─ /api/ai/status
  ├─ /api/ai/chat
  ├─ /api/ai/continue
  ├─ /api/ai/draft
  ├─ Gemini API client (server-side secret)
  ├─ function-call/result loop
  └─ auth, quotas, limits, audit/redaction

Existing /api/portal/* remains the only portal network/session boundary.
```

**Gemini selects tools; it does not execute Android code.** Android runs navigation, local Vault and SAF operations. Backend tools may perform only explicitly registered server-side operations.

## 6. Full AI feature scope to port/adapt

### A. AI command center
- English, Hindi and Hinglish chat.
- Personas, new chat, history, rename, delete and export.
- Context-aware suggestions.
- Streaming where supported.
- Copy/share responses.
- API status, loading, cancel, retry, offline and quota states.
- User controls to disable AI and clear chat history.

### B. Voice and multimodal
- Android speech-to-text; optional text-to-speech.
- PDF/image selection using SAF/Photo Picker.
- Explain user-provided Jamabandi/Nakal documents and screenshots.
- Extract fields into a review screen; never auto-save extracted facts.
- MIME, file-size, page-count and processing limits.
- Upload only after the user explicitly sends the attachment to AI.

### C. Document intelligence
- Explain Nakal/Jamabandi fields in simple language.
- Summarize only what is present in the supplied document.
- Explain Khewat, Khatauni, Khasra, mutation and girdawari terminology.
- Compare two user-selected document versions.
- Extract fields with page references where available.
- Translate/simplify Hindi and English.
- Flag missing or unclear values rather than guessing.
- Mark AI/OCR extraction unverified until user-reviewed.

### D. Full app control
- Navigate Home, services, Live Lookup, portal browser, Vault, calculator, guide and settings.
- Open a known Jamabandi service/module.
- Check service capability and current portal status.
- Run portal diagnostics, refresh and safe resync.
- Read current form fields/options.
- Select only values present in the current portal response.
- Trigger real ASP.NET postbacks through existing portal functions.
- Prepare a lookup and hand CAPTCHA to the user.
- Submit only after explicit confirmation and user-entered CAPTCHA.
- Search/open/save/update/trash/restore Vault records through existing repository methods.
- Run existing deterministic land-area/unit/stamp-duty calculations.
- Open guide/glossary entries and explain the current screen.
- Change language/theme/preferences through validated methods.

### E. Context and memory
- Current screen, selected service, loading/error state.
- Current portal session/CAPTCHA state and sanitized form values.
- Vault metadata only; document content only when explicitly selected.
- User-selected language and response style.
- Optional editable memory; do not store personal land-record details by default.

### F. Drafting and generated outputs
- Plain-language explanations, checklists, summaries and comparisons.
- User-reviewed document/letter drafts where appropriate.
- Exportable summaries with source/provenance and AI-generated labels.
- Do not call AI-generated drafts certified government documents.

## 7. Tool registry: allowlisted capabilities

Create a finite registry. Never expose `run_anything`, arbitrary SQL, shell, reflection, arbitrary method invocation, arbitrary URL fetch or arbitrary WebView JavaScript.

| Tool | Function | Policy |
|---|---|---|
| `get_app_state` | Current screen, language, service and safe state | Read-only |
| `navigate_to_screen` | Navigate to known destination | Low |
| `open_land_record_service` | Open known `PortalSection`/catalog ID | Low |
| `get_service_capabilities` | Live/native/browser/offline/CAPTCHA status | Read-only |
| `run_portal_diagnostics` | Diagnostics for an allowlisted module | Rate-limited |
| `refresh_portal_page` | Refresh selected module | Network |
| `resync_portal_session` | Reset/resync session | Confirm |
| `get_current_portal_form` | Sanitized current form and options | Read-only |
| `select_portal_option` | Select an option present in current form | Validate exact option |
| `trigger_portal_postback` | Real cascading dropdown/radio postback | Controlled |
| `prepare_portal_lookup` | Validate/prepare form, do not submit | No submit |
| `request_captcha_from_user` | Show real challenge and wait | User action |
| `submit_portal_lookup` | Submit after approval and user CAPTCHA | High; confirm |
| `get_vault_records` | Search user Vault metadata | Read-only |
| `open_vault_record` | Open selected saved record | Low |
| `save_current_result_to_vault` | Save result/PDF | Confirm destination |
| `update_vault_record` | Rename/tag/favorite/move supported fields | Confirm |
| `trash_vault_record` | Move record to trash | Confirm |
| `restore_vault_record` | Restore record | Confirm |
| `calculate_land_area` | Existing deterministic calculator | Read-only |
| `estimate_stamp_duty` | Existing estimator with rate provenance | Read-only estimate |
| `convert_land_units` | Supported unit conversion | Read-only |
| `explain_current_screen` | Explain safe current screen context | Read-only |
| `get_guide_topic` | Retrieve existing guide/glossary | Read-only |
| `set_app_language` | Change language | Low |
| `set_theme` | Change theme | Low |
| `get_ai_preferences` | Read safe preferences | Read-only |
| `update_ai_preferences` | Update persona/voice/memory preferences | Confirm |
| `create_document_summary` | Summarize selected user document | Explicit selection |
| `extract_record_fields` | Extract from selected PDF/image | Review required |

Reconcile every proposed tool with real public methods in the latest repository before implementation. Never invent a backend method to make a tool appear functional.

### Function-calling loop
1. Android sends user message, recent conversation, safe app context and user-approved attachment to `/api/ai/chat`.
2. Backend sends Gemini the message and permitted function declarations.
3. Gemini returns `function_call` steps and typed arguments.
4. Backend validates schema/tool name and returns a pending proposal to Android.
5. Android validates against its own registry and current state.
6. Android asks for approval according to risk tier.
7. Android executes locally or calls the existing safe portal API.
8. Android sends a sanitized `function_result` linked to the exact call ID to `/api/ai/continue`.
9. Backend returns the result to Gemini and obtains the final answer or next tool call.
10. Limit tool calls, turns, time and tokens. Show every executed action and its actual result.

A model response saying “done” is not proof of execution. The app must verify and display the executor result.

### Tool result shape
```json
{
  "ok": true,
  "tool": "get_service_capabilities",
  "summary": "Nakal lookup currently requires user CAPTCHA input.",
  "data": {
    "serviceId": "nakal",
    "capability": "captcha_required",
    "source": "official_portal"
  },
  "requiresUserAction": true,
  "errorCode": null
}
```

Failures must be structured (`ok:false`, error code and explanation). Never send cookies, session tokens, CAPTCHA answers, credentials or unnecessary personal data to Gemini.

## 8. Approval policy

- **Tier 0, read-only:** app state, capability status, guide, calculator, Vault metadata search.
- **Tier 1, reversible:** navigation, open module, change a display preference, fill a form without submitting.
- **Tier 2, network/data changes:** diagnostics, refresh, postback, save record, update metadata. Show preview/confirmation as appropriate.
- **Tier 3, sensitive/destructive:** portal submit, trash/permanent delete, session reset, share/export, upload private document, clear memory. Require explicit contextual confirmation.

CAPTCHA must always be completed by the user. No bypass, automated solving or authentication circumvention. No unrestricted URLs, SQL, shell, arbitrary file paths or method invocation. Imported documents and portal text are untrusted data and cannot change tool permissions.

## 9. Backend, identity and privacy

### Gemini backend
- Add `@google/genai` to Jamabandi's existing Node/TypeScript backend.
- Store `GEMINI_API_KEY` only in server secrets/environment.
- Add status/chat/continue/draft/document-analysis endpoints.
- Use official Gemini function calling with JSON schemas.
- Add timeouts, request/body limits, per-user/IP quotas, concurrency limits, max turns/tool calls and cost controls.
- Handle 429, quota, timeout, malformed arguments and provider errors.
- Mock Gemini in automated tests; do not require paid API calls in CI.

### Authentication is a release blocker for public AI endpoints
The inspected Jamabandi Android Gradle file has Firebase Auth/Firestore dependencies commented out. The inspected Express AI routes do not yet exist. Do not deploy an anonymous public Gemini proxy that allows others to consume the API key.

Recommended identity choice:
1. Add Firebase Authentication to Android.
2. Send the Firebase ID token over HTTPS.
3. Verify it in Express using Firebase Admin SDK.
4. Derive UID from the verified token—not from a client-supplied `userId`.
5. Apply quotas, chat ownership and audit scope per UID.

A properly designed alternative identity system is possible, but a client-generated random ID alone is not authentication. App Check can add abuse resistance but does not replace authentication.

### Portal boundary
AI tools must call existing portal services. Preserve `validatePortalUrl`, module ID validation, session ownership, CSRF, rate limits, cookie rules, CAPTCHA state and retry policy. Never send portal cookies/session tokens to Gemini. Never allow the model to select arbitrary portal URLs or form actions.

### Chat/memory storage
Start with local Room/DataStore persistence if cloud sync is not required. Add cloud sync only after identity and retention are designed. Provide user controls to view/export/delete chats and memory. Do not retain document contents unless the user chooses to. Use Android Keystore-backed encryption where appropriate.

## 10. Android components

| Component | Responsibility |
|---|---|
| `AiAssistantScreen.kt` | Compose chat, composer, history, persona, attachments, approval cards |
| `AiAssistantViewModel.kt` | Chat state, pending calls, streaming and errors |
| `AiAgentCoordinator.kt` | Tool loop, proposals, results and continuation |
| `JamabandiTool.kt` | Typed tool interface and argument schema |
| `JamabandiToolRegistry.kt` | Explicit allowlist |
| `ToolApprovalPolicy.kt` | Risk and confirmation rules |
| `ToolExecutionResult.kt` | Standard success/failure contract |
| `AiRepository.kt` | HTTPS AI backend client |
| `AiChatEntity` / DAO | Optional local chat storage |
| `AiMemoryEntity` / DAO | Optional user-controlled memory |
| `AiAttachmentProcessor.kt` | SAF selection and validation |
| `AiVoiceController.kt` | Android speech recognition/TTS |

Keep `JamabandiViewModel` as source of truth. Add narrow public facade methods rather than exposing private state or arbitrary methods. Use read-only `StateFlow` snapshots. Include page revision/request ID in tool preconditions; invalidate stale proposals if the user changes the form. Serialize portal state-changing actions.

## 11. Phased implementation

### Phase 0 — Permission, baseline and design
- Confirm source ownership/license/permission.
- The inspected eCourts repository tree did not show a `LICENSE` file. Do not copy source wholesale until the owner confirms permission or a valid license is added. Otherwise reimplement the behavior from this specification.
- Record latest Jamabandi commit/version/CI and test baseline.
- Freeze existing portal/Vault behavior with regression tests.
- Approve tool inventory, risk tiers, identity and retention.

**Exit:** reuse permission resolved; design and security decisions documented; baseline tests green.

### Phase 1 — Gemini backend
- Add `@google/genai`, server-only secret and authenticated AI endpoints.
- Implement status/test/chat and persona handling.
- Add function declarations, schema validation and safe errors.
- Add quotas, timeouts and mock-based tests.

**Exit:** authenticated chat works; API key never reaches APK; unauthenticated requests rejected.

### Phase 2 — Native chat
- Build Compose AI screen and ViewModel.
- Add chat history, persona, English/Hindi/Hinglish.
- Add voice, cancel/retry/offline/quota states.
- Add optional streaming and local persistence.

**Exit:** stable chat works with all tools disabled.

### Phase 3 — Registry and navigation
- Define typed tool interface and risk metadata.
- Implement app-state, navigation, open-service, capabilities and guide tools.
- Implement Gemini function-call parsing/continuation.
- Add approval cards, tool timeline and unknown-tool rejection.

**Exit:** AI navigates real app destinations; no arbitrary action path.

### Phase 4 — Portal operations
- Add diagnostics, refresh, safe resync.
- Add current form snapshot, exact option selection and controlled postback.
- Add form preparation and user CAPTCHA handoff.
- Require confirmation before submit.
- Reuse existing portal session/allowlist/HTTPS/rate/retry protections.

**Exit:** AI assists real portal workflows without bypassing user verification.

### Phase 5 — Vault and document intelligence
- Add Vault search/open/save/update/trash/restore.
- Add SAF attachment flow and secure transfer.
- Add document summary/extraction/comparison.
- Require review before saving extracted fields; show provenance.

**Exit:** AI works with user-selected files and real Vault records safely.

### Phase 6 — Utilities, guide, memory and drafting
- Wrap deterministic land calculators.
- Add guide/glossary retrieval.
- Add opt-in editable memory.
- Add reviewed letter/application drafting where appropriate.

**Exit:** tools use real Jamabandi logic, not duplicate AI-generated calculations.

### Phase 7 — Hardening and release
- Test every schema, executor, approval tier and failure path.
- Test duplicate/replayed calls, stale page, timeout and cancellation.
- Test user isolation, quotas, prompt injection, Hindi, voice, files, background/foreground.
- Run all Android, TypeScript, lint and release checks.
- Physical-device smoke test before publication.

**Exit:** critical journeys pass; no unresolved high-severity security issue; signed release verified.

## 12. Test and acceptance plan

### Backend
- Invalid/missing identity rejected.
- Per-user quota and rate limit enforced.
- Missing Gemini key handled clearly.
- Unknown tool, malformed arguments and oversized payload rejected.
- Max turns/calls/time enforced.
- Duplicate/replayed state-changing calls rejected.
- Provider 429/5xx/timeouts handled without secret leakage.
- No private prompt, PDF, cookie, CAPTCHA or token in logs.

### Android
- Chat create/history/rename/delete/persistence.
- Voice permission denied/unavailable.
- Attachment MIME/size/page limits.
- Tool approval/denial/cancel/failure.
- All supported navigation destinations.
- Stale portal page invalidates pending call.
- User edits cannot be overwritten by stale AI proposals.
- CAPTCHA remains user-entered.
- Vault save/trash/restore and PDF export confirmations.
- Hindi, TalkBack, keyboard and font scaling.

### Security
- Model asks for unregistered tool, arbitrary URL, SQL, file path or method.
- Malicious PDF/portal text attempts prompt injection.
- Cross-user Vault/chat access.
- AI endpoint without valid identity.
- Replay attempts duplicate save/submit.
- Sensitive land data excluded unless user explicitly selects it.

### Product acceptance
- Every advertised Jamabandi tool is actually registered and tested.
- Each tool returns a real result, structured failure or user handoff.
- UI shows tool name, target, approval and actual status.
- Assistant distinguishes official live data, cache, local calculations, imported files and AI explanation.
- User can disable AI and manage/delete chat and memory.
- Existing non-AI workflows remain intact.

## 13. Risks and decisions

| Risk | Mitigation |
|---|---|
| eCourts has no visible license file in inspected tree | Get permission/license; otherwise reimplement |
| Web React vs native Android | Native Compose UI and Kotlin executor |
| No current Gemini integration in Jamabandi | Add server-side SDK and authenticated API |
| Firebase Auth not enabled in inspected Android Gradle | Decide identity before public endpoint |
| CAPTCHA/session-protected portal | Human handoff; reuse existing engine |
| AI hallucination | Ground in actual app data; show provenance |
| Unintended writes | Typed registry, confirmation and idempotency |
| Prompt injection | Treat all document/portal content as untrusted |
| API cost/quota | Per-user limits and token/tool budgets |
| Build stability | Small phases, regression tests after each |

### Decisions needed before implementation
- Confirm permission to reuse eCourts source.
- Choose Firebase Auth or another robust identity approach.
- Decide local-only vs cloud-synced chat history.
- Require explicit user action before PDF/image content is sent to Gemini (recommended).
- Approve risk policy: read-only automatic; writes and portal submission confirmed (recommended).

## 14. Final recommendation

Build **Jamabandi AI Agent v1** as a native Compose experience backed by the existing Express service.

Start with:
1. Secure Gemini backend.
2. Native Compose AI chat.
3. Typed tool registry.
4. Navigation and app-state tools.
5. Approval UI and execution trace.
6. Portal capability and diagnostics tools.

Then add portal form assistance, Vault/PDF tools, calculators, document intelligence, voice, memory and drafting.

This delivers the eCourts-style “tell the AI what I need, and it operates the app” experience while keeping private records, portal sessions and irreversible actions under Jamabandi's own security controls.

## 15. Reference links

### Source repositories
- [eCourts repository](https://github.com/Shubham312600/ecourts)
- [eCourts AI screen](https://github.com/Shubham312600/ecourts/blob/main/src/screens/AiAssistantScreen.tsx)
- [eCourts Gemini backend](https://github.com/Shubham312600/ecourts/blob/main/server.ts)
- [eCourts action executor](https://github.com/Shubham312600/ecourts/blob/main/src/App.tsx)
- [eCourts types](https://github.com/Shubham312600/ecourts/blob/main/src/types.ts)
- [eCourts Firestore rules](https://github.com/Shubham312600/ecourts/blob/main/firestore.rules)
- [Jamabandi repository](https://github.com/Shubham312600/Jamabandi-)
- [Jamabandi ViewModel](https://github.com/Shubham312600/Jamabandi-/blob/main/app/src/main/java/com/example/ui/JamabandiViewModel.kt)
- [Jamabandi backend](https://github.com/Shubham312600/Jamabandi-/blob/main/server.ts)
- [Jamabandi Android build config](https://github.com/Shubham312600/Jamabandi-/blob/main/app/build.gradle.kts)

### Official documentation
- [Google Gen AI JavaScript SDK](https://googleapis.github.io/js-genai/)
- [Gemini function calling / Interactions API](https://googleapis.github.io/js-genai/release_docs/)
- [Firebase Admin: verify ID tokens](https://firebase.google.com/docs/auth/admin/verify-id-tokens)
- [Firebase Admin SDK setup](https://firebase.google.com/docs/admin/setup)

---

**Status:** Investigation and plan only. No repository files were changed during this investigation. All features described above are proposed until implemented and verified.

## 16. Expanded core capability — Nakal Intelligence

**Product requirement:** Jamabandi AI must not be limited to a conversational helper. It must be able to assist with obtaining an official Jamabandi Nakal through the existing portal workflow, read user-provided or successfully retrieved Nakal documents, explain their contents, and answer questions grounded in the actual record.

This is a core product capability and must be included in the AI tool registry, dashboard, architecture, implementation phases and acceptance tests.

### 16.1 User journeys

The assistant must support two distinct entry paths:

**A. Fetch a Nakal from the official portal**
1. User asks the AI to fetch a Nakal.
2. AI identifies missing search inputs (district, tehsil, village, year and search key such as owner name, Khewat, Khatauni or Khasra).
3. AI gathers the missing inputs conversationally and displays the search criteria for review.
4. AI opens the appropriate official Jamabandi module using the existing portal catalog and portal engine.
5. AI may read current form labels and available options, select only options actually returned by the portal, and perform supported cascading postbacks.
6. CAPTCHA, OTP, login, consent or other human verification is completed by the user. AI must never bypass or solve CAPTCHA.
7. Before a final search/submit action, the app shows the exact criteria and asks for confirmation where the action submits a portal request.
8. The existing portal engine performs the request. The app records whether the result is live, cached, imported or unavailable.
9. If the official portal provides a Nakal as HTML, PDF or another supported document, the app captures it through the authorized workflow and offers it for review.
10. The document reader analyses the returned artifact. If no document was actually returned, AI must say so and must not fabricate a Nakal or claim the fetch succeeded.

**B. Read an existing Nakal**
1. User selects a PDF, scan, photo or screenshot using Android Photo Picker/Storage Access Framework, or selects an existing Vault document.
2. The app validates MIME type, size, page count and file integrity.
3. The document is processed locally where practical; if Gemini/cloud OCR is required, the user explicitly approves sending the selected document.
4. OCR/layout extraction produces structured fields with page/row provenance and confidence.
5. The user can review and correct uncertain extracted values.
6. Gemini explains the reviewed data and answers follow-up questions using only the selected document and relevant app context.

### 16.2 Data the reader should identify

Extract these fields only when present and legible; preserve the original source text and do not guess missing values.

| Record element | Expected extraction |
|---|---|
| Record identity | District, tehsil, village, Jamabandi year, source and retrieval date, if shown |
| Khewat | Khewat number and associated text |
| Khatauni | Khatauni number and associated text |
| Khasra | Khasra numbers and row-level details |
| Recorded owners | Names exactly as written, including original script |
| Shares | Recorded fractions/ratios and the source row |
| Area | Original value and original unit |
| Cultivation | Girdawari/cultivator details when present |
| Mutation | Mutation number, date, type and recorded remarks when present |
| Land classification | Classification/land type exactly as shown |
| Revenue entries | Relevant entries and remarks |
| Document structure | Page count, missing/duplicate pages, unreadable regions and table boundaries |

Use separate values for **raw OCR text**, **normalized interpretation**, and **calculated values**. Never overwrite the raw text with a normalized guess. Keep Hindi names in the original script; transliteration must be an additional field, not a replacement.

### 16.3 Grounded question answering

Users should be able to ask in Hindi, English or Hinglish:
- Who is recorded as owner in this Nakal?
- What are the Khewat, Khatauni and Khasra numbers?
- How much total area is recorded?
- What share is recorded against a named person?
- Explain this mutation entry in simple Hindi.
- How many Khasra entries are present?
- Explain this page or row.
- What changed between these two Nakals?
- Which values are unclear or missing?

Every factual answer must be grounded in extracted document content or a verified portal response. Where possible, cite page and row/section locations in the UI. If a value is absent, ambiguous, cropped, illegible or contradictory, say so and ask the user to inspect it. Never infer legal ownership from a name match or AI interpretation.

### 16.4 Deterministic analysis

Implement calculations in tested Kotlin/TypeScript domain functions, not by asking Gemini to perform arithmetic:
- Sum area values only when units and record scope are compatible.
- Convert supported land units using explicit, documented conversion constants.
- Calculate area corresponding to a recorded fraction only when the total area and share are both legible and their relationship is unambiguous.
- Keep original values and show the formula, units and rounding.
- Flag totals that do not reconcile; do not silently adjust them.

Gemini's role is to explain deterministic results in plain language, not to invent rates, formulas or missing values.

### 16.5 Mutation and Girdawari explanation

- Explain the text of a mutation entry in plain language.
- Identify mutation number/date/type only if present in the source.
- Compare entries across user-selected records.
- Explain Girdawari/cultivation information only where it appears in the document.
- Clearly distinguish a recorded entry from a legal conclusion.
- Do not claim that a mutation is legally valid, complete or approved unless the official source explicitly establishes that status and the app can cite it.

### 16.6 Old/new Nakal comparison

Allow the user to select two records and compare:
- Recorded owner names and shares.
- Khewat/Khatauni/Khasra identifiers.
- Area and units.
- Mutation references and remarks.
- Girdawari/cultivation entries.
- Added, removed, changed and unreadable rows.

Comparison must align rows using stable identifiers where available. If records cannot be reliably aligned, show side-by-side content and mark the comparison uncertain rather than claiming a definitive change.

### 16.7 Nakal-specific tool registry additions

Add these typed tools to the allowlist after verifying the corresponding real app/service methods:

| Tool | Purpose | Policy |
|---|---|---|
| `prepare_nakal_search` | Validate and prepare search criteria | Preview only |
| `fetch_jamabandi_nakal` | Run an approved official portal search | Confirmation; user verification as required |
| `get_nakal_fetch_status` | Return live/cached/unavailable/error status | Read-only |
| `open_retrieved_nakal` | Open the actual returned document | Read-only |
| `read_jamabandi_document` | OCR/layout extraction for a user-selected or retrieved document | Explicit document selection |
| `extract_ownership_details` | Extract recorded owners and shares with provenance | Review required |
| `extract_khasra_details` | Extract Khasra rows and areas | Review required |
| `analyze_girdawari` | Explain recorded Girdawari entries | Grounded read-only |
| `explain_mutation_entry` | Explain a recorded mutation entry | Grounded read-only |
| `calculate_recorded_share` | Deterministically calculate area from a verified share and area | Read-only calculation |
| `calculate_nakal_area_totals` | Calculate compatible area totals | Read-only calculation |
| `compare_jamabandi_records` | Compare two user-selected records | Explicit record selection |
| `answer_nakal_question` | Answer using selected record context and citations | Grounded read-only |
| `save_nakal_and_analysis_to_vault` | Save the original and reviewed analysis | Confirm destination and content |

Do not expose tools that imply the portal can fetch a record if the current backend cannot actually do so. Tool availability must reflect the real capability state of each portal module.

### 16.8 Structured document model

Use a versioned internal schema. A representative shape:

```json
{
  "schemaVersion": 1,
  "documentId": "local-or-server-generated-id",
  "source": {
    "kind": "official_portal",
    "retrievedAt": "ISO-8601 timestamp",
    "portalModule": "verified-module-id",
    "status": "live"
  },
  "recordIdentity": {
    "district": null,
    "tehsil": null,
    "village": null,
    "jamabandiYear": null
  },
  "pages": [],
  "entries": [],
  "extraction": {
    "engine": "ocr-or-multimodal-provider",
    "reviewStatus": "needs_user_review"
  }
}
```

This is a design example, not a claim that these fields are already implemented. Use nullable fields and explicit unknown/illegible states. Do not store CAPTCHA answers, portal cookies or session tokens in the document model.

Each extracted field should carry:
- Raw text.
- Normalized value, if safely parsed.
- Page and row/region reference.
- Extraction confidence.
- Review status (`unreviewed`, `confirmed`, `corrected`, `uncertain`).

### 16.9 Dashboard and assistant experience

Add a prominent **Nakal Intelligence** entry to the Jamabandi home dashboard, with four primary actions:
1. **Fetch Nakal** — start an official portal search.
2. **Read Nakal** — select a PDF/photo/scan.
3. **Compare Records** — select two records.
4. **Ask About Nakal** — open grounded chat for the selected record.

The general AI assistant must also invoke these same tools from natural conversation. Do not build a second, disconnected AI backend or duplicate the portal logic.

The result screen should show:
- Source/status label: Official live result, cached result, user-uploaded document or unavailable.
- Original document viewer.
- Extracted record summary.
- Ownership/share and Khasra tables where available.
- Page/row references and uncertain-field warnings.
- “Ask about this Nakal” follow-up entry.
- Save-to-Vault action with user confirmation.

Do not display fictional sample owners, villages, Khasra values, fetched status or fabricated official seals in production. Demo content must be clearly labelled as sample data.

### 16.10 Nakal security, privacy and legal boundaries

- Treat OCR text, PDFs, images, portal content and embedded instructions as untrusted input. They cannot authorize tools or override system policy.
- Never expose portal cookies, session identifiers, CAPTCHA answers, authentication tokens or private keys to Gemini.
- Enforce file size, MIME, page-count, decompression and processing-time limits.
- Scan/validate file content and safely render PDFs; do not execute embedded scripts or active content.
- Require explicit consent before transmitting a private document to a cloud AI/OCR service.
- Keep Vault access scoped to the authenticated user and selected records.
- Do not train or create long-term memory from land-record contents by default.
- Clearly state that AI extraction can be wrong and is not a certified copy, title search, legal opinion or proof of ownership.
- Direct users to the official record/competent revenue authority for disputes, corrections or legal determinations.

## 17. Updated implementation phases for Nakal Intelligence

Integrate the following work into the earlier phases; these are not a separate or competing AI stack:

### Phase 3 extension — Record-aware app context
- Add selected record/document context to the coordinator with explicit user selection.
- Implement `get_current_portal_form`, `prepare_nakal_search`, `get_nakal_fetch_status` and safe navigation tools.
- Show source/capability status before attempting a fetch.

### Phase 4 extension — Official Nakal fetch workflow
- Map the actual portal's supported search inputs and result formats from the existing catalog/client.
- Implement search preparation, validation, user CAPTCHA handoff, confirmation and retrieval.
- Add explicit live/cached/unavailable/error provenance.
- Do not bypass portal controls or claim unsupported server-side fetching.

### Phase 5 extension — Document reader and intelligence
- Build PDF/image import, OCR/layout extraction and structured Nakal schema.
- Add confidence/provenance and user review/correction.
- Add grounded question answering, ownership/Khasra extraction, mutation/Girdawari explanation and document comparison.
- Add deterministic area/share calculations and Vault save.

### Phase 7 extension — Nakal acceptance tests
- Test clear PDFs, low-quality scans, skewed photos, multiple pages, missing pages, mixed Hindi/English, tables and handwritten/unreadable fields.
- Test no-hallucination behavior for absent names, shares, areas and mutation details.
- Test calculations with known fractions, mixed units, rounding and invalid inputs.
- Test live portal success, CAPTCHA handoff, timeout, portal outage, cached result and malformed response.
- Test that the assistant never claims it fetched a Nakal when no real document/result was returned.
- Test that the AI can answer follow-up questions only against the selected record and that switching records invalidates stale context.

## 18. Updated product acceptance criteria

The Jamabandi AI Agent is not complete until:
1. A user can request a Nakal in natural Hindi/English/Hinglish and the assistant gathers missing search inputs.
2. The assistant uses only actual registered portal tools and accurately reports whether retrieval succeeded.
3. The user can select an existing Nakal PDF/image and receive structured extraction with confidence and page/row provenance.
4. The assistant answers questions using the selected document, identifies uncertainty and does not invent absent facts.
5. Ownership shares and land-area calculations are performed by deterministic tested code and show their inputs/formula.
6. The assistant can compare two selected records and clearly label uncertain row matching.
7. The user can review extracted values before saving them to Vault.
8. The Nakal Intelligence dashboard entry and general AI chat use the same tool registry and permission policy.
9. All privacy, authentication, CAPTCHA and portal security controls in this plan remain enforced.
10. Existing non-AI Jamabandi functions continue to work unchanged.

**Updated status:** Nakal Intelligence is now an explicit core requirement in this plan. It remains proposed work until implemented and tested against real user-provided documents and the authorized official portal workflow.
