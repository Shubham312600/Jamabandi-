# Jamabandi — Smart Fetch Page: Complete UI, Button Behavior, Navigation & Integration Specification

**Repository:** `Shubham312600/Jamabandi-`  
**Platform:** Android (Jetpack Compose)  
**Implementation environment:** Google AI Studio  
**Screen:** Smart Fetch (second page / bottom-navigation destination)  
**Primary source reference:** User-provided Smart Fetch screenshot and the newly generated Smart Fetch redesign  
**Priority:** High

---

## 1. Objective

Rebuild the Jamabandi Smart Fetch screen to match the approved redesigned reference while preserving the real portal-fetching functionality already present in the app.

This document is an implementation specification, not permission to replace working portal code with mock data. Google AI Studio must inspect the existing source, connect every visible control to the correct ViewModel/repository/navigation action, and implement missing UI wiring without inventing portal endpoints or bypassing portal security.

### Non-negotiable requirements

1. The **Required Steps** checklist/panel must be completely removed from the Smart Fetch UI. Do not hide it, collapse it, or move it elsewhere on this screen.
2. Do not replace the removed panel with another checklist, progress wizard or mandatory-step card.
3. Keep the actual required field validation in code. Removing the visual checklist does **not** mean removing validation of District, Tehsil, Village, Year, search criteria or CAPTCHA when the portal requires them.
4. Keep manual CAPTCHA completion by the user. Do not solve, bypass, automate, or evade CAPTCHA.
5. Keep official portal requests restricted to approved HTTPS hosts and safe redirect/form-action validation.
6. Do not show a fake Connected state, fake CAPTCHA, fake portal result, or fake successful fetch.
7. Keep the AI Assistant as the first/home page. Smart Fetch is the second destination and must remain accessible from bottom navigation and relevant AI actions.
8. Preserve the existing portal session, cookies, request protections, retry safety, PDF saving and local-import behavior.
9. The UI must work on narrow Android phones, large font settings, light/dark themes and keyboard-open states.
10. Do not change signing configuration, application ID, backend URLs or unrelated app features.

---

## 2. Screen structure and visual hierarchy

The screen is vertically scrollable. The shared app shell owns the top app bar and bottom navigation. Smart Fetch must not create duplicate copies of either.

Recommended screen order:

1. Shared Jamabandi top app bar.
2. Live Backend Fetcher banner.
3. Fetch mode selector: Official Portal / Local Import / Backend Fetch.
4. Module selector: Jamabandi Nakal / Nakal Verification / Khasra Girdawari / Mutation (Intkal).
5. Portal connection/session card (only where relevant to the selected mode).
6. Search Parameters card.
7. CAPTCHA Verification card (only when the selected official portal flow requires it).
8. Primary Search action.
9. Live Results card, shown only when actual results exist.
10. Portal Document Links.
11. Shared bottom navigation.

### Visual design language

- Primary background: very light blue/ice-blue in light theme.
- Header: navy to royal-blue gradient with cyan accent line.
- Main cards: white or pale-blue surfaces, thin blue-grey border, 18–24 dp radius.
- Primary action: blue-to-cyan gradient with high-contrast white label.
- Selected mode/module: blue/cyan filled surface with a clear selected indicator.
- Secondary action: white surface, navy text, thin outline.
- Success: restrained green with icon and text.
- Warning/error: amber/red with readable text, never color alone.
- Avoid excessive neon glow, stacked borders and heavy shadows.
- Use real Compose text and vector icons; do not bake labels into images.
- The official portal identity must not imply that this independent app is an official government app.

---

## 3. Shared app bar

The app bar is supplied by the shared app shell.

### A. Back button

**Design**
- Circular/rounded navy-blue button with white back arrow and cyan rim.
- At least 48 dp touch target.

**Behavior**
- Follow the existing navigation back-stack behavior.
- If Smart Fetch was opened from AI’s “Fetch Nakal” action, Back should return to the prior AI screen and preserve its conversation state.
- If Smart Fetch was opened from bottom navigation, Back must follow the app’s existing root-navigation/exit policy; it must not navigate to a duplicate Smart Fetch instance.
- Do not clear search form values or CAPTCHA/session state just because the user navigated away, unless the existing security/session policy requires it.

### B. Jamabandi emblem and title

- Display the approved app mark and “Jamabandi” with subtitle “Haryana Land Record”.
- The title area is branding unless the current app already assigns it a navigation action.
- Do not use an unofficial government seal or imply government ownership.

### C. Home button

- Navigates to the AI Assistant & Nakal Intelligence homepage.
- Selects Home in bottom navigation.
- Does not create duplicate AI routes.
- Preserve AI conversation state when returning.

### D. Drawer/menu button

- Opens the redesigned navigation drawer.
- Drawer routes must continue to work: Portal Home, Nakal, Intkal, Naksha, session refresh, Desktop Fit, Print, PDF, About and other supported items.
- The selected drawer item must reflect the actual destination.
- Do not add dead drawer rows.

---

## 4. Live Backend Fetcher banner

### Appearance

A prominent horizontal rounded banner:
- Deep navy-to-blue-to-teal gradient.
- Lightning icon inside a cyan outlined circular tile.
- Title: **Live Backend Fetcher**.
- Subtitle: **Fetch real-time data from jamabandi.nic.in**.
- Two icon actions at the right:
  - Refresh/session action.
  - Open official portal action.

Do not label the backend as “live” or “connected” unless the displayed status is based on a real request/session check. The title can remain the feature name, but status text must be factual.

### A. Refresh icon

**Tap behavior**
1. Check the current selected mode.
2. If mode is Official Portal, refresh/check the existing portal session through the current approved session-refresh flow.
3. If mode is Backend Fetch, call the existing backend health/session endpoint only if one is already implemented and configured.
4. If mode is Local Import, do not make a network request; show a short explanation that local import does not require a portal session.
5. Show a loading indicator and prevent repeated taps while the same refresh is in progress.
6. On success, update the real session/health state and timestamp.
7. On failure, show the actual error category and a retry action.
8. Never clear cookies/session silently or claim that a refresh succeeded when it did not.

**Session safety**
- Use the existing portal session manager/cookie jar.
- Never print cookies, CAPTCHA values, tokens or session identifiers to logs.
- Do not create a new unauthorised session by guessing endpoints.
- Preserve host-only/domain/path/secure cookie matching rules already implemented.

### B. Open official portal icon

**Tap behavior**
- Open exactly `https://jamabandi.nic.in/` through the app's existing safe WebView/external-browser navigation route.
- If the app uses an in-app WebView, keep its existing strict host allowlist, HTTPS-only policy, redirect validation and external-link handling.
- Do not accept a URL supplied by an untrusted page or arbitrary text field.
- If the portal cannot be opened, show a clear connection error and allow retry.
- Do not claim that opening the portal means the backend fetch is available.

---

## 5. Fetch mode selector

Three equal-width selectable cards:

1. **Official Portal**
2. **Local Import**
3. **Backend Fetch**

Each card has an icon, label, selected background and accessibility selected state.

### A. Official Portal mode

**Purpose**
Use the official portal flow from the user's device/WebView or the app's existing approved portal client.

**Tap behavior**
- Set the selected mode to Official Portal.
- Display portal-specific module choices and search form.
- Show actual portal session status.
- Show CAPTCHA only when required by the selected portal workflow.
- Require the user to complete CAPTCHA manually.
- Keep all field values that remain valid for the selected module.
- Do not submit a search automatically when changing mode.

**Connection**
- Reuse the existing `AspNetPortalClient` or current equivalent; do not create a second HTTP client.
- Reuse the existing `PortalUrlPolicy`, cookie/session handling and safe GET/POST helpers.
- Keep form action and redirect URL validation against the approved official host policy.
- Do not replay an uncertain POST automatically after a connection timeout, because the server may already have processed it.

### B. Local Import mode

**Purpose**
Allow the user to work with a Nakal or supported land-record document already on their device.

**Tap behavior**
1. Select Local Import.
2. Hide portal-only connection/session status and CAPTCHA controls.
3. Display an **Choose Document** action.
4. Open Android's Storage Access Framework document picker (or existing document picker abstraction).
5. Accept only the file types supported by the existing parser/viewer, normally PDF and supported image formats.
6. Validate MIME type, file size and readable URI permission.
7. Display selected file name, size and page count if available.
8. Provide Open/Preview and Remove/Change actions.
9. On user action, pass the selected document to the existing local parser/OCR/Nakal analysis flow.
10. Show extracted content only after successful processing.
11. Never pretend that a local document was fetched from the official portal.

**Error states**
- Unsupported file type.
- File too large.
- URI permission lost.
- Corrupt/encrypted PDF.
- No readable text/image.
- OCR/parser failure.

Each error must explain how to recover.

### C. Backend Fetch mode

**Purpose**
Use the app's configured backend fetch service only where it is actually deployed, reachable and authorised to perform the supported portal workflow.

**Tap behavior**
1. Select Backend Fetch.
2. Show actual backend health state, not a hardcoded green badge.
3. Check that the backend base URL is configured for the current build/environment.
4. Use the existing typed API client and request models.
5. Send only the fields required by the supported backend contract.
6. If the backend requires a portal session or user CAPTCHA, provide a supported user-controlled handoff. Never bypass the challenge.
7. Show request progress and a cancellable state only if the underlying operation supports safe cancellation.
8. Parse and display only the real response schema.
9. If unavailable, show “Backend unavailable” with the actual reason where safe, and offer Official Portal or Local Import.
10. Do not silently fall back to a different source while continuing to label the mode Backend Fetch.

**Important**
- Do not invent endpoints, credentials, API keys or Cloud Run URLs.
- Do not claim Cloud Run can reach the portal unless verified from a real deployment test.
- Keep development and production configuration separated.
- Never put secrets in the Android app or repository.

---

## 6. Module selector

Heading: **Select a module to fetch**

Four module cards:

1. Jamabandi Nakal
2. Nakal Verification
3. Khasra Girdawari
4. Mutation (Intkal)

Each card must show an icon, short label, selected state and accessible description.

### A. Jamabandi Nakal

**Tap behavior**
- Set module ID to the existing Jamabandi Nakal catalog entry.
- Load its actual field schema and portal route from the app's module catalog.
- Display District, Tehsil/Sub-Tehsil, Village, Jamabandi Year and the search criteria supported by this module.
- Keep CAPTCHA only if required by the actual portal flow.
- Search returns the official response only after a successful request.
- On success, show actual Nakal/result details and a Save/Open action.
- Offer “Read with AI” only after a result/document is available; pass the actual document/result reference to AI.

### B. Nakal Verification

**Tap behavior**
- Select the existing verification module only if it is supported by the current portal catalog.
- Display exactly the fields required by the real verification form.
- Do not assume the same search fields as Jamabandi Nakal; inspect the actual portal form schema.
- If the portal module is unavailable or unsupported, show an honest unavailable message and an official portal link.
- Never display “Verified” unless the official service returns a clear verification result.
- Distinguish document readability/OCR from official record verification.

### C. Khasra Girdawari

**Tap behavior**
- Select the existing Girdawari catalog module.
- Render only fields actually required by its form.
- Reuse district/tehsil/village cascading selections if the portal uses the same real option sources.
- Display season/year/crop or other fields only if required by the portal's actual form.
- Show the real result schema and source details.
- Do not invent crop, cultivation, possession or seasonal information.

### D. Mutation (Intkal)

**Tap behavior**
- Select the existing Mutation catalog module.
- Render the fields supported by the real portal form.
- If a mutation reference/number is required, validate it according to the actual form.
- Show the returned status and dates exactly as provided by the portal.
- Do not infer that a person owns land or that title has legally transferred based only on a mutation result.

### Module switching rules

- Switching modules must update the visible field schema from the existing typed catalog.
- Clear only fields that are not valid for the new module.
- Ask before discarding unsaved user-entered values when practical.
- Do not carry CAPTCHA values across different portal challenges.
- Do not issue a network request merely because the module selection changed.
- Keep module IDs stable; do not hardcode display labels as backend identifiers.

---

## 7. Portal connection and session card

### Appearance

A compact white/pale-blue card with:
- Shield/check icon.
- Heading: **Portal connection**.
- Status chip: Connected / Checking / Disconnected / Session expired / Unknown.
- Host display: `WEB-HALRIS Haryana | jamabandi.nic.in`.
- Concise session detail.
- Expand/collapse chevron.

### Status behavior

**Connected**
- Show only after a real successful session/health check appropriate to the selected mode.
- Do not treat DNS resolution alone as a successful portal connection.
- Do not show green Connected merely because cookies exist.

**Checking**
- Show while an actual check is running.

**Disconnected**
- Show when the actual check fails.
- Display safe error detail and a retry option.

**Session expired**
- Show when the portal/session response establishes expiry or the current session is invalid.
- Provide a user-controlled refresh/open portal action.

**Unknown**
- Use when no reliable check has been performed.

### Expand/collapse

When expanded, show only safe diagnostics:
- Official host.
- Last successful check time.
- Session state.
- Current mode.
- Safe response category.

Never display:
- Cookie values.
- Session tokens.
- CAPTCHA answer.
- Authorization headers.
- Secret backend configuration.

---

## 8. Search Parameters card

### Appearance

- White card with rounded corners and thin blue border.
- Heading: **Search Parameters** with magnifying-glass icon.
- Each field is a full-width outlined dropdown/text field with leading icon.
- Use compact field labels above or inside the field, and a clear selected value.
- Show required markers only where the real module schema requires them.
- Do not include the removed Required Steps checklist.

### A. District dropdown

**Behavior**
1. Load district options from the existing portal catalog/API/source.
2. Show loading state while options load.
3. Display a searchable list if the option count is large.
4. On selection, store the stable portal district value/ID, not just the visible label.
5. Clear dependent Tehsil and Village selections when District changes.
6. Load the real Tehsil/Sub-Tehsil options for that district.
7. Show an actionable error if options cannot be loaded.
8. Do not use a fake hardcoded district list unless it is the verified local catalog used by the existing implementation.

### B. Tehsil / Sub-Tehsil dropdown

**Behavior**
- Disabled until a District is selected.
- Load only options belonging to the selected District.
- Preserve the portal's actual option IDs/value attributes.
- When changed, clear Village and reload real village options.
- Support Sub-Tehsil labels when the portal returns them.
- Do not let a stale Tehsil selection remain after District changes.

### C. Village dropdown

**Behavior**
- Disabled until a valid Tehsil/Sub-Tehsil is selected.
- Load villages for the selected administrative hierarchy.
- Search/filter large lists.
- Store the exact portal option value/ID.
- Clear the selected Village if the parent Tehsil changes.
- Never guess a village based on similar spelling.

### D. Jamabandi Year dropdown

**Behavior**
- Populate from the actual supported years returned by the portal/module or verified app catalog.
- Default to a year only if the portal or product rules define a valid default.
- Display the year in the same format the portal uses.
- Validate that the selected year is still supported before submission.
- Do not assume that the year shown in the mockup is universally available.

### E. Khasra field

**Behavior**
- Display only for modules/search modes that require or support Khasra.
- Accept the portal's supported Khasra notation, including separators where valid.
- Trim leading/trailing whitespace without silently changing the user's number.
- Validate format using the actual portal rules; do not reject valid local notation based on an invented regex.
- Provide a clear inline error if invalid.
- If the selected search-by option does not use Khasra, hide or disable the field and explain why.

### Field validation

- Validate all required fields before a request.
- Show inline errors next to the specific invalid field.
- Scroll/focus the first invalid field.
- Do not show a separate Required Steps checklist.
- Do not submit if required parameters are missing.
- Validation must be driven by the selected module's actual schema.

---

## 9. Search By selector

The Jamabandi Nakal form may offer search modes such as:
- By Owner Name
- By Khewat
- By Khasra

Render only modes supported by the selected module and current portal form.

### A. By Owner Name

**Behavior**
- Selects the owner-name search mode.
- Show the owner name input field.
- Validate non-empty input and the portal's supported character/length constraints.
- Preserve Hindi and English input.
- Do not silently transliterate or alter spelling.
- Submit the exact user-entered value according to the portal's expected form encoding.

### B. By Khewat

**Behavior**
- Selects the Khewat search mode.
- Show the Khewat number input.
- Validate using the actual portal rule.
- Keep the Khewat field hidden when another search mode is selected unless the form genuinely requires it.
- Do not infer owner details from the number.

### C. By Khasra

**Behavior**
- Selects the Khasra search mode.
- Show the Khasra number input.
- Validate using the actual portal rule.
- Keep the selected Khasra number visible on validation errors.
- Do not silently switch search mode after user input.

### Search mode state

- Only one mode is selected at a time.
- Selected state must be visually obvious and exposed to accessibility services.
- Changing search mode must not clear unrelated administrative selections.
- Clear only the input that belongs exclusively to the previous mode if the user confirms or if the UI can preserve each mode's draft safely.

---

## 10. CAPTCHA Verification card

### Appearance

- Separate rounded card with shield icon and title **CAPTCHA Verification**.
- Show the CAPTCHA image only when supplied by the actual portal flow.
- Show a refresh icon/button.
- Show a text input labelled **Enter CAPTCHA**.
- Show Paste as a secondary action where clipboard permission/platform behavior permits.
- Do not render a fake sample CAPTCHA from the design mockup.

### A. CAPTCHA image

- Display the exact image returned by the current portal session.
- Preserve image aspect ratio and ensure legibility.
- Do not use OCR or an automated solver to complete it.
- If the image cannot be loaded, show an error and a Refresh CAPTCHA action.
- Do not cache/share CAPTCHA images between unrelated sessions.

### B. Refresh CAPTCHA

**Tap behavior**
1. Verify that the selected mode uses the official portal CAPTCHA flow.
2. Request a fresh CAPTCHA through the existing approved portal session mechanism.
3. Preserve the relevant session cookies and referer requirements.
4. Replace the displayed image only after a valid response is received.
5. Clear the previous CAPTCHA text because it belongs to the old challenge.
6. Show loading and disable repeated taps while refreshing.
7. On failure, retain a truthful error state and allow retry.
8. Never claim a new CAPTCHA was obtained if the request failed.

### C. CAPTCHA input

- Accept the text entered by the user.
- Preserve case only if the portal's challenge is case-sensitive; otherwise apply the exact normalization used by the existing portal form.
- Do not auto-fill from image OCR.
- Do not store the CAPTCHA value in persistent storage or logs.
- Clear it after successful submission, challenge refresh, session reset or challenge expiry.
- Keep the text available after a local validation error so the user does not have to retype unnecessarily, unless the challenge itself is invalidated.

### D. Paste button

**Tap behavior**
- Read clipboard content only after explicit user tap.
- Paste into the CAPTCHA field.
- Trim surrounding whitespace and line breaks only.
- Do not read clipboard automatically on screen open.
- Do not transmit clipboard contents until the user explicitly submits the form.
- If clipboard is empty or inaccessible, show a small nonblocking message.

### CAPTCHA requirement rules

- If the selected portal module does not require CAPTCHA, do not show the CAPTCHA card.
- If CAPTCHA is required, Search stays disabled until the user enters a non-empty value.
- A CAPTCHA error returned by the portal must be shown clearly and must allow the user to refresh and re-enter.
- Do not automate CAPTCHA solving or bypass it.

---

## 11. Primary Search button

### Appearance

- Full-width blue-to-cyan gradient button.
- Magnifying-glass icon, label **Search**, right chevron.
- Height around 52–56 dp.
- Show progress spinner and “Searching…” while a request is in progress.
- Disable during duplicate/in-flight submission.

### Tap behavior

1. Validate the selected mode.
2. Validate the selected module.
3. Validate all required administrative/search fields using the module's actual form schema.
4. Validate search-by input if required.
5. Validate CAPTCHA only if required by this flow.
6. If Local Import mode is selected, route to local document processing instead of issuing a portal request.
7. If Official Portal mode is selected, submit through the existing approved portal client.
8. If Backend Fetch mode is selected, submit through the existing configured backend API contract.
9. Show the correct progress state and preserve the form during the request.
10. Parse the actual response and classify success, no results, CAPTCHA failure, session expiry, portal error, network failure or backend failure.
11. Display actual returned records/results only.
12. Record activity only when the corresponding operation reaches a real state.
13. Never report success merely because the request was queued or an HTTP response was received; verify that the response contains the expected portal result.
14. Prevent accidental double submission.
15. Do not automatically replay a POST after an uncertain timeout. Provide a safe user-controlled retry only when the operation is known not to have been processed or the portal flow makes retry safe.

### Result navigation

- A successful Nakal result can be opened in the result viewer.
- If a PDF is returned, use the existing PDF/document viewer and save pipeline.
- “Read with AI” passes the selected real document/result ID to the AI Assistant.
- Returning from AI should restore the Smart Fetch state where possible.
- Do not create a second copy of a document unless the user chooses Save/Import.

---

## 12. Live Results card

### Visibility

- Hide the result card before any real result exists.
- Show a loading skeleton while fetching only if useful; do not show fabricated rows.
- Show a clear “No records found” state when the portal successfully returns no matches.
- Show error details separately from an empty result.

### Result contents

Render only fields present in the actual response. Depending on the module, this may include:
- Khewat.
- Khatauni.
- Khasra.
- Owner/record identifiers.
- Area/share.
- Mutation reference/status.
- Document title/URL.
- Source timestamp or portal response metadata.

Do not hardcode the sample values visible in the reference image.

### A. Result row/card

- Tap opens the result detail/document viewer.
- Provide an explicit back action to return to the result list.
- Show source provenance when available.
- Distinguish raw portal data from AI explanations.
- Do not make legal ownership/authenticity claims.

### B. Save Result PDF button

**Appearance**
- Small outlined/filled pill at the top-right of Live Results.
- Download icon and label **Save Result PDF**.

**Tap behavior**
1. Confirm that a real PDF/document result exists and is downloadable through the current response.
2. If the portal returns a PDF URL, validate it against the approved host policy before requesting it.
3. Use the existing download/PDF pipeline and Android storage APIs.
4. Ask the user to choose a destination only if the app's current folder/SAF design requires it.
5. Show progress and allow cancellation only when the download implementation safely supports it.
6. Validate the downloaded content type/size and confirm that the file is a usable PDF.
7. Save to the user's configured PDF folder or selected SAF destination.
8. Show the actual saved filename and an Open action after successful save.
9. If save fails, preserve the result and show an actionable error.
10. Do not show a “Saved” success message before the file is written and verified.

**Security**
- Do not download arbitrary external URLs from untrusted result content.
- Do not overwrite an existing file without a safe duplicate-name/confirmation policy.
- Do not expose private filesystem paths unnecessarily.

---

## 13. Portal Document Links

Show a section heading **Portal Document Links** and only links that exist in the current supported portal catalog/configuration.

Potential actions shown in the reference:
- **Jamabandi Nakal for Checking**
- **Get Verifiable** (only if this is a real, verified portal destination and its meaning is confirmed)

### Link behavior

- Each link opens its exact configured HTTPS destination.
- Validate hostname and scheme through the existing safe URL policy.
- Prefer in-app WebView when the existing product flow expects it; otherwise open the external browser.
- Handle redirects through the same allowlist policy.
- Do not invent or guess portal URLs.
- If a destination is unavailable or unverified, hide the link or display a disabled row with an explanation.
- Opening a link does not mean a record has been fetched or verified.

---

## 14. Bottom navigation

Use the shared app bottom navigation; do not duplicate it in Smart Fetch.

The four destinations in the redesigned app should be:

1. **Home** — AI Assistant & Nakal Intelligence.
2. **Smart Fetch** — this screen.
3. **Vault** — saved/imported documents.
4. **Settings** — app settings.

If the existing implementation still labels the AI destination separately, reconcile labels without creating duplicate routes. Smart Fetch is selected while this screen is visible.

### A. Home

- Opens AI Assistant Chat.
- Preserves the AI conversation.
- Does not clear Smart Fetch state.

### B. Smart Fetch

- Remains on the current screen.
- If already selected, tapping again may scroll to top but must not reset the form or trigger a fetch.

### C. Vault

- Opens local document Vault.
- A newly saved PDF should appear there only after it has actually been saved/indexed.
- Returning to Smart Fetch should preserve current search fields/results.

### D. Settings

- Opens the existing redesigned Settings screen.
- Preserve session, language, theme, Desktop Fit, PDF folder and timer preferences.
- Settings changes should update Smart Fetch where relevant (e.g. theme, language, save folder, session refresh policy).

---

## 15. Required Steps removal — explicit implementation instructions

The old screen included a “Required Steps” panel with items such as District, Tehsil, Village, Jamabandi Year, Search By, Search Value and CAPTCHA.

**Remove this panel completely from the UI.**

Implementation:
1. Find the Compose component/function that renders the Required Steps card/list.
2. Remove its invocation from the Smart Fetch screen layout.
3. Remove related decorative progress bars, completion badges and “Done/Required” labels from this screen.
4. Remove unused UI-only state and imports if no longer referenced.
5. Do not delete the actual field validation, validation errors or portal-required parameters.
6. Keep inline validation beside the relevant field or in a concise form-level error.
7. Ensure no other component reintroduces the checklist through a shared include.
8. Update screenshot/UI tests so the text “Required Steps” and its checklist are absent.
9. Reclaim vertical space for Search Parameters and CAPTCHA; do not leave a blank placeholder gap.

The user explicitly considers the panel useless. Do not ask whether it should be removed; this is a fixed requirement.

---

## 16. State management and integration architecture

Use the existing architecture. Do not create duplicate portal clients or parallel state stores.

Suggested state model (adapt to current code rather than blindly adding duplicate classes):

```kotlin
data class SmartFetchUiState(
    val mode: FetchMode,
    val moduleId: String?,
    val districtOptions: List<PortalOption>,
    val selectedDistrict: PortalOption?,
    val tehsilOptions: List<PortalOption>,
    val selectedTehsil: PortalOption?,
    val villageOptions: List<PortalOption>,
    val selectedVillage: PortalOption?,
    val yearOptions: List<PortalOption>,
    val selectedYear: PortalOption?,
    val searchMode: SearchMode?,
    val ownerName: String,
    val khewatNumber: String,
    val khasraNumber: String,
    val captchaImage: CaptchaImageState?,
    val captchaText: String,
    val connectionState: PortalConnectionState,
    val isLoadingOptions: Boolean,
    val isRefreshingCaptcha: Boolean,
    val isSearching: Boolean,
    val results: List<PortalSearchResult>,
    val error: SmartFetchError?
)
```

This is an illustrative shape, not a requirement to duplicate types already present in the project.

### Architecture responsibilities

**Compose screen**
- Renders UI state.
- Sends user actions to the ViewModel.
- Does not perform HTTP requests directly.
- Does not parse portal HTML directly.

**ViewModel**
- Owns screen state and form transitions.
- Validates UI input.
- Coordinates repository operations.
- Exposes loading, error, session and result state.
- Prevents duplicate submissions.

**Repository / use cases**
- Load module definitions and dropdown options.
- Refresh/check session.
- Request CAPTCHA.
- Submit search.
- Save/open returned document.
- Record real activity events.

**Portal client**
- Reuses the existing `AspNetPortalClient` or the project's current portal implementation.
- Handles ASP.NET form state, cookies, referer, redirects and response parsing.
- Uses approved URL policy for every request/redirect/form action.
- Never solves CAPTCHA.

**Backend API client**
- Uses only existing documented/configured API contracts.
- Does not contain portal secrets.
- Reports backend unavailable separately from official portal unavailable.

**Document layer**
- Uses Android SAF/content resolver and existing Vault/document storage.
- Keeps local document URI permissions as needed.
- Does not upload a file without the user's consent and the relevant AI workflow.

### UI event mapping

Create or reuse a single action/event contract, for example:

```kotlin
sealed interface SmartFetchAction {
    data object RefreshConnection : SmartFetchAction
    data object OpenOfficialPortal : SmartFetchAction
    data class SelectMode(val mode: FetchMode) : SmartFetchAction
    data class SelectModule(val moduleId: String) : SmartFetchAction
    data class SelectDistrict(val option: PortalOption) : SmartFetchAction
    data class SelectTehsil(val option: PortalOption) : SmartFetchAction
    data class SelectVillage(val option: PortalOption) : SmartFetchAction
    data class SelectYear(val option: PortalOption) : SmartFetchAction
    data class SelectSearchMode(val mode: SearchMode) : SmartFetchAction
    data class UpdateOwnerName(val value: String) : SmartFetchAction
    data class UpdateKhewat(val value: String) : SmartFetchAction
    data class UpdateKhasra(val value: String) : SmartFetchAction
    data object RefreshCaptcha : SmartFetchAction
    data class UpdateCaptcha(val value: String) : SmartFetchAction
    data object PasteCaptcha : SmartFetchAction
    data object Search : SmartFetchAction
    data object SaveResultPdf : SmartFetchAction
    data class OpenResult(val resultId: String) : SmartFetchAction
    data class OpenPortalLink(val linkId: String) : SmartFetchAction
}
```

Reuse existing event classes if equivalent ones already exist. Do not add a second action layer unnecessarily.

---

## 17. Exact redirects and navigation map

| Visible control | Required action | Destination / result |
|---|---|---|
| Header Back | Pop current route according to origin | Previous screen, usually AI |
| Jamabandi title/emblem | Branding or existing home action | No action unless currently defined |
| Header Home icon | Navigate to AI homepage | AI Assistant Chat |
| Header menu | Open shared drawer | Navigation drawer |
| Live Fetcher refresh | Refresh real session/health | Stay on Smart Fetch |
| Open portal icon | Open official HTTPS portal | Web Portal/WebView |
| Official Portal mode | Select portal mode | Same screen, portal controls |
| Local Import mode | Select local mode | Same screen, document picker area |
| Backend Fetch mode | Select backend mode | Same screen, backend status/form |
| Jamabandi Nakal module | Select Nakal module | Same screen, Nakal fields |
| Nakal Verification module | Select verification module | Same screen, module-specific fields |
| Khasra Girdawari module | Select Girdawari module | Same screen, module-specific fields |
| Mutation (Intkal) module | Select mutation module | Same screen, module-specific fields |
| Portal connection chevron | Expand/collapse diagnostics | Same screen |
| District dropdown | Choose district | Reload Tehsil options |
| Tehsil dropdown | Choose tehsil | Reload Village options |
| Village dropdown | Choose village | Update form state |
| Year dropdown | Choose supported year | Update form state |
| Khasra field | Enter Khasra | Update form state |
| Search By Owner Name | Select owner search | Show owner-name input |
| Search By Khewat | Select Khewat search | Show Khewat input |
| Search By Khasra | Select Khasra search | Show Khasra input |
| CAPTCHA image | Display current challenge | No navigation |
| Refresh CAPTCHA | Fetch new challenge | Stay on Smart Fetch |
| CAPTCHA input | Enter challenge text | Update form state |
| Paste | Read clipboard after tap | Fill CAPTCHA input |
| Search | Validate and submit selected flow | Results/error state |
| Save Result PDF | Download and save actual PDF | Vault/file viewer after success |
| Result item | Open actual result | Result/detail/PDF viewer |
| Portal document link | Open validated configured URL | Web Portal/WebView/browser |
| Bottom Home | Navigate to AI | AI Assistant |
| Bottom Smart Fetch | Stay on Smart Fetch | Same screen |
| Bottom Vault | Navigate to Vault | Document library |
| Bottom Settings | Navigate to Settings | Settings screen |

---

## 18. Loading, empty, error and offline states

Every network- or file-dependent area must have explicit state handling.

| Area | Loading | Empty / unavailable | Error |
|---|---|---|---|
| Portal session | “Checking portal session…” | “Not checked” | Show safe connection error |
| Backend health | “Checking backend…” | “Backend not configured/unavailable” | Show safe API error |
| District options | Field-level spinner | “No districts available” | Retry option |
| Tehsil options | Field-level spinner | “Select a district first” | Retry option |
| Village options | Field-level spinner | “Select a tehsil first” | Retry option |
| CAPTCHA | Image placeholder/progress | “CAPTCHA not required” or “Unavailable” | Refresh action |
| Search | Button progress | Form guidance | Field or operation error |
| Results | Skeleton only after actual request | “No records found” | Error with safe retry guidance |
| PDF save | Download progress | “No PDF available” | Save error |
| Local Import | File loading | “No document selected” | File-specific error |

- Do not blank the whole screen when the portal is offline.
- Keep local import, Vault and navigation available offline.
- Never translate a network failure into “No records found”.
- Do not claim a portal outage based only on a client-side timeout; label the observed failure accurately.

---

## 19. Accessibility, responsive layout and localization

Test at:
- 360 dp width.
- 393 dp width.
- 430 dp width.
- Tablet width.
- Short screen height.
- Portrait and landscape.
- English and Hindi.
- Light and dark theme.
- Large font scale.
- Keyboard open for owner/Khewat/Khasra/CAPTCHA fields.

Requirements:
- Minimum 48 dp touch targets.
- Proper content descriptions for icon-only actions.
- Selected mode/module state exposed to TalkBack.
- All labels localized.
- No clipped Devanagari text.
- Dropdown menus must fit above/below the keyboard and remain scrollable.
- Search button must remain reachable when the keyboard is open.
- Use `WindowInsets`/IME handling correctly.
- Do not put the bottom navigation over the last result card.
- Ensure CAPTCHA is readable at the actual rendered size.
- Provide text labels for green/red statuses; color alone is insufficient.

---

## 20. Testing requirements

### Unit tests
1. Mode selection changes the correct state.
2. Module selection loads the correct schema.
3. District change clears Tehsil and Village.
4. Tehsil change clears Village.
5. Dropdown values retain portal IDs, not just labels.
6. Year validation uses supported options.
7. Search mode changes the correct input visibility.
8. Required fields are validated without rendering a Required Steps checklist.
9. CAPTCHA is required only when the module/flow requires it.
10. CAPTCHA refresh invalidates old CAPTCHA text.
11. Duplicate search submission is prevented.
12. Uncertain POST failure is not automatically replayed.
13. Backend error is not presented as portal no-results.
14. Empty portal response is distinct from network error.
15. PDF save success is emitted only after verified file write.
16. Untrusted result URL is rejected by URL policy.

### Compose UI tests
1. Required Steps panel is absent.
2. No blank gap remains where it used to be.
3. All three mode cards render and switch correctly.
4. All supported module cards render and select correctly.
5. Portal connection card reflects actual state.
6. Each dropdown opens and selection updates dependent dropdowns.
7. Search By options display the correct input.
8. CAPTCHA image/input/refresh/paste actions work.
9. Search button validates and submits once.
10. Results are hidden before a real response.
11. Save Result PDF is disabled/hidden when no PDF exists.
12. Portal links open only configured HTTPS URLs.
13. Bottom navigation reaches Home, Vault and Settings.
14. Back returns to the originating AI conversation when opened from AI.
15. Hindi, dark mode and large text have no clipping.

### Integration tests
- Use mock HTTP responses only in tests, never in production UI.
- Test the ASP.NET portal form flow with safe fixtures.
- Test cookies, redirects, form-action host validation and session handling.
- Test CAPTCHA handoff as a manual user-provided value.
- Test real portal connectivity separately from unit tests.
- Test backend reachability from the actual deployed backend environment; do not infer it from local emulator success.

---

## 21. Suggested implementation sequence for Google AI Studio

### Phase 1 — Inspect before editing
- Find the current Smart Fetch screen Composable.
- Find its ViewModel/state/events.
- Find the current `AspNetPortalClient` and repository.
- Find the module catalog and exact module IDs.
- Find the dropdown option loading logic.
- Find CAPTCHA request/refresh handling.
- Find PDF save and Vault integration.
- Find the shared top app bar and bottom navigation.
- Find the old Required Steps component and all references to it.

Produce a short file map before modifying code.

### Phase 2 — Remove Required Steps
- Remove only the checklist UI and its presentation-only state.
- Keep actual validation and required field behavior.
- Add a UI test asserting the panel is absent.

### Phase 3 — Rebuild the visual hierarchy
- Apply the approved navy/blue/cyan design.
- Build responsive mode cards and module cards.
- Build connection/session card.
- Build Search Parameters and CAPTCHA cards.
- Add results and portal links sections.
- Reuse shared app shell.

### Phase 4 — Wire every interaction
- Connect each button to the ViewModel action contract.
- Connect cascading dropdowns to actual option sources.
- Connect search to the existing portal/backend clients.
- Connect local import to SAF/document parser.
- Connect PDF save to the real file pipeline.
- Connect portal links to the safe URL handler.
- Ensure AI can open Smart Fetch with Jamabandi Nakal preselected.

### Phase 5 — Validate and verify
- Run tests and lint.
- Assemble debug and signed release APKs.
- Test on at least one real Android device.
- Test real portal access separately from mock tests.
- Capture actual screenshots.
- Verify no Required Steps text/card exists.
- Verify all visible buttons do something real.

---

## 22. Acceptance criteria / definition of done

The Smart Fetch redesign is complete only when:

- The UI visually follows the approved reference.
- The Required Steps panel is entirely absent.
- All four supported module selectors work.
- All three fetch modes behave truthfully and route to their actual implementation.
- Cascading District → Tehsil → Village options work from real portal/catalog data.
- Search-by fields update correctly.
- CAPTCHA remains user-controlled and works with the real session.
- Search uses the existing safe portal/backend implementation.
- Results display only actual response data.
- PDF save writes and verifies a real file.
- Portal document links use verified HTTPS destinations.
- Home/AI, Vault and Settings remain reachable.
- Back navigation preserves AI conversation and Smart Fetch state as appropriate.
- No fake connected status, sample CAPTCHA, fake result or fake save success is shipped.
- All unit/UI tests pass.
- Debug and release builds complete successfully.
- CI run URL and commit SHA are recorded.

---

## 23. Required delivery report

When implementation is complete, report:

1. Exact files changed.
2. Old Required Steps component removed and tests proving it is absent.
3. Route/action mapping for every visible control.
4. Which fetch modes are actually functional in this build.
5. Which portal modules are actually supported by the current catalog.
6. Whether live portal access was tested from a real device and the observed result.
7. Whether backend access was tested from its deployed environment.
8. CAPTCHA manual handoff test result.
9. PDF save/open test result.
10. Android unit/UI/lint/build results.
11. Exact commit SHA.
12. GitHub Actions run URL.
13. Actual device screenshots.

Do not claim all features are complete merely because the screen compiles. Distinguish UI implementation, mocked test coverage, local device verification and successful live portal operation.
