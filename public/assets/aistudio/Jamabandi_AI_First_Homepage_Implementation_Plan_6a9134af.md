# Jamabandi — Make the AI Assistant the First/Home Screen

**Repository:** `Shubham312600/Jamabandi-`  
**Platform:** Android (Jetpack Compose)  
**Implementation environment:** Google AI Studio  
**Task type:** App navigation and homepage implementation  
**Priority:** High

## 1. Objective

Change the app's initial landing page so that **AI Assistant & Nakal Intelligence is the first page users see when they launch Jamabandi**.

The AI Assistant screen becomes the app's Home destination and default launch destination. Do not show the old general dashboard or a separate landing page before it. The screen should follow the supplied AI Assistant reference: a premium navy/blue/cyan identity banner, clear AI workspace, useful land-record quick actions, a clean chat composer and the app's shared navigation.

This is a real implementation task. Modify the existing Kotlin/Jetpack Compose source code and navigation state. Do not stop after producing a mockup or documentation-only change.

## 2. Expected launch experience

On a fresh app launch:

1. The app opens directly to **AI Assistant & Nakal Intelligence**.
2. The AI Assistant destination is selected in the bottom navigation.
3. The shared Jamabandi app header remains visible.
4. The AI page shows the Chat tab by default, unless the app already has a valid persisted AI sub-tab preference.
5. The user can immediately ask a question or choose a land-record action.
6. Existing destinations remain available through the bottom navigation and drawer.

On subsequent launches, the default should still be the AI Assistant page. Do not silently restore an old non-AI dashboard as the start destination.

## 3. AI page visual structure

Use the supplied AI Assistant screenshot as the primary reference and maintain the app-wide navy, royal-blue, cyan and pale-blue visual language.

### A. Shared app header

- Reuse the existing global Jamabandi header from `JamabandiApp.kt`.
- Keep the app emblem, title, back/home/menu controls and system-bar insets consistent with other screens.
- Do not create a duplicate header inside `AiAssistantScreen.kt`.
- Prevent the app title and controls from clipping on narrow devices.

### B. AI identity card

At the top of the AI page, show a compact dark navy-to-blue gradient card containing:

- Cyan AI icon tile.
- Title: **AI Assistant & Nakal Intelligence**.
- Short factual subtitle: **Allowlisted tools · Approval-gated · Offline calculations ready**.
- A status indicator only when the underlying service state is known. Never show a fake “Online” or “Connected” status.

The title and subtitle must wrap cleanly on small phones and at larger font scales.

### C. AI workspace tabs

Show a horizontally scrollable, accessible tab row:

- Chat
- Nakal
- AI Tools
- Memory

Requirements:
- Chat is selected by default on launch.
- Preserve the existing tab state and tab-specific content.
- Selected tab uses a soft cyan/blue fill with readable contrast.
- Unselected tabs use a restrained outline or neutral surface.
- Ensure tabs remain usable on narrow screens and do not clip their labels.

### D. Model and assistant persona selectors

- Display model selection and persona selection as two clearly labelled, compact selector rows.
- Keep the existing model list, availability checks and selection callbacks.
- Keep the existing persona options and selection callbacks.
- Do not advertise unavailable models as active or ready.
- Use horizontally scrollable pills or a segmented selector where appropriate.
- Do not let these selectors dominate the screen or push the chat composer off-screen.

### E. First-use welcome panel

When there are no messages in the current conversation, show a welcome card with a concise invitation:

**Ask Jamabandi AI or open Smart Fetch**

Suggested prompt actions:
- Explain Khewat & Khasra
- Read a Jamabandi Nakal
- Compare two land records
- Explain Mutation / Intkal
- Explain Girdawari
- Estimate Stamp Duty

Each action must use the existing prompt submission/population flow. Do not display fabricated answers, fake records or invented activity.

When a conversation already exists, prioritize the message thread rather than continuing to show the first-use welcome panel.

### F. Conversation thread

- Show user and assistant messages in visually distinct, readable surfaces.
- Preserve existing message order, streaming/loading behavior, retry behavior and error handling.
- Keep long answers readable with suitable line spacing and width.
- Show document provenance and uncertainty/caution notes where supported by the current AI response data.
- Keep copy/share actions only where they already exist.
- Distinguish tool proposals, tool execution results and ordinary assistant messages.

### G. Approval-gated AI tools

- Keep tool proposals visually separate from normal chat messages.
- Show the tool name, plain-language purpose and relevant arguments in a collapsible detail area.
- Preserve explicit **Approve** and **Reject** actions.
- Do not auto-approve tools.
- Keep the existing allowlist, approval coordinator, authorization checks and tool execution flow.
- Never add unrestricted shell, arbitrary network or arbitrary code execution.

### H. Chat composer

Place a compact, polished composer immediately above the shared bottom navigation:

- Attachment button.
- Voice input button if the current implementation supports it.
- Multiline text field.
- Send button with clear enabled/loading/disabled states.

Preserve:
- Existing message-send callback.
- Attachment picker and consent gate.
- Current attachment MIME restrictions and size/count limits.
- Attachment chips and remove behavior.
- Voice input permissions and error states.
- Keyboard and IME insets so the composer is not hidden by the keyboard.

Do not create a second bottom navigation bar inside the AI screen.

### I. Nakal tab

The Nakal tab must retain and clearly present existing Nakal/document intelligence functionality, including where currently implemented:

- Import/select a Nakal document.
- Identify the active document.
- Read/extract document content.
- Ask questions grounded in the selected document.
- Explain extracted land-record fields.
- Compare documents when supported.
- Offline share/area calculations using deterministic application logic.

Never claim a document was fetched, read or verified unless the corresponding operation actually succeeded. Do not claim legal certification or guaranteed ownership.

### J. AI Tools tab

- Present tools from the existing typed tool registry.
- Use searchable/filterable tool cards if supported by the current registry data.
- Show category, plain-language description and safety/approval status.
- Keep tool availability and permission information sourced from the real registry.
- Do not invent tools or claim unavailable tools are operational.

### K. Memory tab

- Preserve current memory opt-in and memory-note behavior.
- Explain what is stored and when it may be used.
- Make enable/disable state explicit.
- When disabled, do not send memory notes as AI context.
- Keep only the add/edit/delete actions supported by the existing persistence implementation.

## 4. Make AI Assistant the default route

Inspect the actual route and navigation implementation before editing. Likely files include:

- `app/src/main/java/com/example/ui/JamabandiApp.kt`
- `app/src/main/java/com/example/ui/screens/AiAssistantScreen.kt`
- Shared navigation components and route constants.
- Existing navigation and Compose UI tests.

Implementation requirements:

1. Identify the current start destination / initial selected tab / initial route.
2. Change the initial destination to the existing AI Assistant route.
3. Make the AI Assistant bottom-navigation item the selected item on first launch.
4. Ensure process recreation and configuration changes do not unexpectedly navigate away from AI.
5. If navigation state is persisted, update the default for new installs and handle any old persisted non-AI route safely. Do not delete user data.
6. If the old Home route is still required by internal links, keep it reachable through the drawer or an appropriate navigation action. Do not break deep links or existing route IDs.
7. Do not create duplicate AI destinations or duplicate instances of the AI screen.
8. Keep Back behavior sensible: pressing Back from the AI launch destination should follow the app's existing exit/navigation policy rather than returning to an obsolete dashboard.
9. Keep Settings, Smart Fetch, Web Portal, Vault and other existing destinations accessible.
10. Update the visible navigation label/icon as needed so the selected AI destination clearly communicates that it is the app's first page. Do not leave an obsolete Home tab selected while AI content is displayed.

If the app currently uses a four-item bottom navigation (Web Portal, Smart Fetch, AI, Settings), preserve the existing destinations and make AI the selected initial destination. Do not replace or reorder destinations unless the existing navigation architecture requires it.

## 5. Data and behavior rules

This is a homepage/navigation/UI task, not a backend rewrite.

- Preserve all existing ViewModels, repositories, state flows, callbacks and API contracts.
- Preserve live portal fetch behavior and manual CAPTCHA entry.
- Preserve local document import and PDF handling.
- Preserve Nakal extraction, OCR and document provenance.
- Preserve the typed AI tool registry and approval requirements.
- Preserve memory consent and privacy behavior.
- Never substitute hardcoded sample records or fake server responses.
- Do not mark the assistant online unless a real service health/status response supports that state.
- Do not change signing configuration, application ID, backend URLs, security allowlists or portal request logic.

## 6. Responsive and accessibility requirements

Test and support:

- 360 dp, 393 dp and 430 dp phone widths.
- Short-height devices.
- Tablet layout.
- Portrait and landscape.
- Light and dark themes.
- English and Hindi.
- Large font scaling.
- Keyboard-open composer.
- Empty, loading, offline, error and no-document states.

All icon-only actions need content descriptions. Controls must have practical touch targets and readable contrast. Horizontal scrolling must not conceal the selected tab or make controls inaccessible.

## 7. Required tests

Add or update tests to verify:

1. Fresh app launch opens the AI Assistant screen.
2. AI is selected in the bottom navigation at launch.
3. Chat is the default AI sub-tab.
4. Switching to Smart Fetch, Web Portal and Settings still works.
5. Returning to AI preserves or resets the sub-tab according to the app's intended state policy.
6. Existing conversation messages render in the correct order.
7. Suggested prompts use the real send/populate callback.
8. Composer sends through the existing ViewModel flow.
9. Attachment consent and attachment restrictions remain enforced.
10. Voice input remains permission-gated.
11. Tool proposals still require explicit approval or rejection.
12. Memory-disabled state does not attach memory notes to requests.
13. Nakal actions preserve existing document context and provenance.
14. No fabricated “Online”, fetched-record or successful-operation state is shown.
15. No duplicate header or duplicate bottom navigation appears.

## 8. Build and delivery checklist

Run the full existing CI/build pipeline, including:

- Web/backend tests and type checks where applicable.
- Android unit tests.
- Compose UI/instrumentation tests where configured.
- Android lint.
- Debug APK assembly.
- Release APK assembly.
- Signing and APK metadata verification.
- GitHub Actions release workflow.

Do not report success while a workflow is queued or running. Fix any build/test failures before declaring completion.

The implementation report must include:
- Exact files changed.
- Exact route/start-destination change.
- Confirmation that AI is the first page after a fresh launch.
- Confirmation that all other destinations remain accessible.
- Test/build results.
- Exact commit SHA.
- GitHub Actions run URL.
- Screenshots of the actual implemented AI launch page on a phone-sized viewport.

## 9. Definition of done

The task is complete only when a fresh installation or cleared app-navigation state opens directly to the **AI Assistant & Nakal Intelligence** page, AI is visibly selected in the bottom navigation, the chat is ready to use, and all existing app destinations and AI safety/approval behavior continue to work.

A design mockup or this Markdown file alone does not count as implementation.


---

# 10. Detailed Homepage Specification — Every Visible Element, Button and Interaction

This section defines the exact behavior and visual treatment of every control in the generated Jamabandi homepage mockup. Google AI Studio must implement these behaviors using the app's existing navigation, ViewModels, repositories, portal client, document store and AI coordinator. **Do not create decorative controls that look clickable but do nothing.** If a feature is not yet implemented or cannot complete its operation, show an honest unavailable/error state and a useful next step; never fake a success.

## 10.1 Homepage layout map

The screen is vertically scrollable and contains these areas in this order:

1. Shared Jamabandi top app bar.
2. Haryana land-record hero banner.
3. Jamabandi AI Assistant card.
4. Quick Access section.
5. Secure & Trusted official-source banner.
6. Recent Activity section.
7. Fixed AI quick-question composer.
8. Shared bottom navigation.

The shared top app bar and bottom navigation must be rendered by the app shell, not duplicated inside the Home/AI page. The composer may be anchored above the bottom navigation, but it must not cover the last scrollable card. Add the correct content padding/insets and ensure the keyboard moves or resizes the composer correctly.

## 10.2 Top app bar — exact control behavior

### A. Haryana emblem / app identity

**Appearance**
- Haryana/state emblem or the app's approved Jamabandi mark at the left.
- “Jamabandi” title and “Haryana Land Record” subtitle.
- Navy-to-royal-blue background with a restrained cyan divider/highlight.
- Keep the title readable on narrow phones; subtitle may ellipsize.

**Behavior**
- The emblem and title are branding, not a fake navigation control.
- If the app currently treats the title area as a Home action, preserve that behavior and add an accessible content description.
- Do not use an unofficial seal or imply government endorsement. The About screen must retain the disclaimer that Jamabandi is not an official government app.

### B. Home icon button

**Appearance**
- Rounded-square/circular blue button with white home icon, subtle cyan outline and pressed-state scale/ripple.
- Minimum 48 dp touch target.

**Tap behavior**
- Navigate to the app's configured first destination: **AI Assistant & Nakal Intelligence**.
- Select the AI item in bottom navigation.
- Open the Chat sub-tab by default only if there is no valid current AI sub-tab state.
- If already on AI, scroll to the top and focus the composer only when doing so does not unexpectedly open the keyboard.
- Must not create a duplicate AI screen on the back stack.

### C. Notification bell button

**Appearance**
- Rounded-square button with bell icon and a small unread-count badge only when unread notifications exist.
- Hide the badge when the unread count is zero; do not show the mockup's “3” unless three real unread items exist.

**Tap behavior**
- Open the app's existing notifications/activity screen if implemented.
- If no notifications screen exists, open a compact notifications panel listing actual app events supported by the app (fetch completion/failure, document import/export, session expiry, relevant sync events).
- Each item shows title, concise description, date/time and read/unread state only when those fields exist.
- Tapping a notification opens its related record/result when the referenced item still exists.
- “Mark all read” updates the real notification store and badge.
- If notification functionality is not yet implemented, do not show a live badge or a dead bell button; either implement a minimal local event inbox or omit the control until it can work.
- Ask for Android notification permission only when a real feature needs OS notifications; do not ask on first launch merely to decorate the UI.

## 10.3 Haryana land-record hero banner

**Appearance**
- Full-width rounded banner, deep navy background with cyan edge glow.
- Left: stylized Haryana map outline or a locally bundled, licensed map illustration.
- Right/background: subtle rural Haryana farmland/landscape image with a dark overlay behind text.
- Headline: **“Your Land Records, Now Smarter with AI”**.
- Supporting line: **“Fetch · Understand · Analyze”**.
- Ensure text contrast and wrap cleanly; no text embedded in a raster image.

**Tap behavior**
- The banner as a whole opens the AI Assistant Chat page and inserts a suggested starter prompt such as “How can I find and understand my Haryana land records?” into the composer.
- Do not auto-send without the user's explicit send action.
- If the user taps a dedicated CTA (if added), that CTA uses the same action.
- Hero image is decorative; it must not intercept touches from the banner action.
- Do not present the landscape/map as a live cadastral map or actual parcel boundary.

## 10.4 Jamabandi AI Assistant card

**Appearance**
- Large pale-blue/white rounded card with subtle cyan border and soft elevation.
- Left side: friendly assistant illustration/avatar; use a bundled asset or generated static artwork, not a remote image that can disappear offline.
- Title: **“Jamabandi AI Assistant”**.
- Subtitle: **“Ask anything about your land records in Hindi, English or Hinglish”**.
- Status chip such as “Ready” or “Online” only when grounded in actual service health. If the AI service has not been checked, use neutral “AI Assistant” without a status claim.
- Four equal quick-action tiles: Fetch Nakal, Read Nakal, Compare Records, Ask AI.

**Card behavior**
- Tapping the title/intro area opens AI Assistant Chat.
- Each quick-action tile has its own exact action below.
- The card must not imply the assistant has already fetched a record or is continuously monitoring land records.

### A. Fetch Nakal tile

**Visual design**
- Document/search icon.
- Label on two lines: “Fetch Nakal”.
- Blue icon and selected/pressed cyan surface.

**Tap behavior**
1. Navigate to Smart Fetch.
2. Select the Jamabandi Nakal module if it is available in the current catalog.
3. Select the appropriate live fetch mode based on the user's existing preference; do not silently force an unsupported backend mode.
4. Keep the user in control of district, tehsil, village, year and search-by details.
5. If the required portal session/CAPTCHA is missing, show the real portal challenge and let the user complete it manually.
6. Do not automatically submit a search with missing values.
7. After a successful portal response, show the actual result and allow the user to save/open the Nakal.
8. If live fetching fails, show the real error and offer Official Portal/WebView or Local Import alternatives. Never show a fake Nakal.

**Return behavior**
- When the user returns to AI, preserve the prior chat and active document context where current state architecture supports it.

### B. Read Nakal tile

**Visual design**
- Open-book/document icon.
- Label: “Read Nakal”.

**Tap behavior**
1. Open a document source chooser: Select from Vault, Import PDF, Choose image/photo, or use the currently active Nakal if one is already selected.
2. Restrict file selection to supported document/image types.
3. Show the selected file name, size and page count (when available) before processing.
4. Ask for any required consent before uploading a document to a remote AI service.
5. Prefer on-device OCR when supported; otherwise explain when document content must be sent to the configured AI service.
6. Extract text and structured land-record fields with confidence/provenance where supported.
7. Display extracted content for review; low-confidence values must be marked uncertain and editable by the user.
8. Open the Nakal tab or document analysis view with the selected document context.
9. Never state “verified” or “authentic” merely because OCR succeeded.

**Error handling**
- Corrupt, encrypted, oversized, unsupported or unreadable documents must produce a specific actionable error.
- Do not create a blank document or a fake successful analysis.

### C. Compare Records tile

**Visual design**
- Balance/compare icon.
- Label: “Compare Records”.

**Tap behavior**
1. Open a two-document selection screen.
2. Let the user choose Record A and Record B from Vault or import supported files.
3. If a document is already active, offer it as Record A without silently choosing a second record.
4. Validate that both documents have extractable content.
5. Compare only fields actually present in both records, such as owner names, Khewat, Khatauni, Khasra, area, share, mutation references and dates.
6. Present a side-by-side comparison with Added, Removed, Changed and Not Available states.
7. Show source page/row references and confidence when available.
8. Distinguish “not present in source” from “value changed”.
9. Never infer a legal transfer, title or ownership conclusion from differences alone.
10. Save/export the comparison only through existing supported document/export actions.

### D. Ask AI tile

**Visual design**
- Chat bubbles icon.
- Label: “Ask AI”.

**Tap behavior**
- Navigate to AI Assistant Chat.
- Focus the message composer if the user tapped this tile directly.
- Keep the keyboard closed until focus/IME behavior is appropriate for the platform.
- If a Nakal is active, show a small “Using [document name]” context chip above the composer.
- The assistant must answer from available context and clearly state when it lacks the required record or information.
- Send only after the user explicitly presses Send.

## 10.5 Quick Access section

**Appearance**
- White/pale-blue card with “Quick Access” title and lightning icon.
- “View All” text action aligned to the right.
- Four shortcut rows/tiles in a two-column grid on phones when width allows:
  1. Khewat & Khatauni
  2. Girdawari
  3. Mutation Details
  4. Land Guide
- Each tile has a clear icon, short label, chevron and ripple/pressed state.
- On narrow screens, stack tiles or use a responsive grid; do not clip labels.

### A. Quick Access — Khewat & Khatauni

**Tap behavior**
- Open a dedicated explainer/search entry point for Khewat and Khatauni.
- Offer “Explain these terms” in AI Chat and “Find a record” in Smart Fetch.
- If the current Nakal contains Khewat/Khatauni data, show the extracted values with source page/row references.
- If no document is selected, explain the terms and offer a route to Fetch Nakal.
- Never invent a Khewat or Khatauni number.

**Expected content**
- Plain-language explanation in English/Hindi/Hinglish.
- Explain that actual meanings/record structure should be interpreted from the relevant official record and local context.
- Clearly distinguish a general explanation from a value extracted from the user's document.

### B. Quick Access — Girdawari

**Tap behavior**
- Open the Girdawari information/record module.
- If the portal catalog supports live Girdawari search, route to the matching Smart Fetch module and preserve the real portal form.
- If the module is unavailable for the selected district/portal state, explain that limitation and offer the official portal route.
- If a Girdawari document is selected, show extracted crop/season/area entries with source references.
- Do not fabricate crop, season, cultivation or possession entries.

### C. Quick Access — Mutation Details

**Tap behavior**
- Open the Mutation/Intkal module or a guided explainer.
- If live mutation lookup exists in the portal catalog, open the matching Smart Fetch module.
- Allow a user to enter/select a mutation reference only when the real portal form supports it.
- If the user has imported a mutation document, explain its extracted fields and status exactly as printed.
- Distinguish “mutation entry/status shown in this document” from a legal conclusion about title.
- Never claim that a mutation has been approved, rejected or completed unless the source record explicitly shows that status.

### D. Quick Access — Land Guide

**Tap behavior**
- Open the existing Land Guide screen.
- Present searchable topics, language selection if already supported, and clear sections for land-record terms and navigation help.
- Topics may include Jamabandi/Nakal, Khewat, Khatauni, Khasra, Girdawari, Mutation/Intkal, area units and reading a record.
- Each topic should have a “Ask AI about this” action that opens Chat with the selected topic prefilled.
- Keep educational explanations distinct from legal advice and official record data.

### E. Quick Access — View All

**Tap behavior**
- Open the full tools/modules directory.
- Show only features actually supported by the current app/module catalog.
- Group by Records, Document Tools, AI Tools and Calculators where appropriate.
- Show unavailable features as disabled with an honest explanation only if the product owner wants discoverability; do not make them appear operational.
- Search/filter must operate on the real module list.
- Tapping a result opens the same route as the corresponding shortcut.

## 10.6 Secure & Trusted official-source banner

**Appearance**
- Dark navy card with cyan shield/check icon and restrained official-building line illustration.
- Text:
  - **“Secure & Trusted”**
  - **“Official Data from jamabandi.nic.in”**
- Do not use wording or a seal that implies the app itself is a government app.

**Tap behavior**
- Open a source-information panel explaining:
  - Live land-record fetches are sourced from the official Haryana Jamabandi portal when the portal actually returns the data.
  - The app is an independent client and is not an official government app.
  - CAPTCHA/OTP/human verification remains user-controlled.
  - Imported documents are user-provided and are not automatically official or authenticated.
  - PDFs stored locally remain subject to Android storage permissions and the user's chosen folder.
- Provide an “Open Official Portal” action that opens the exact official HTTPS URL `https://jamabandi.nic.in/` through the existing safe external-navigation path.
- Validate the destination; do not accept arbitrary URLs from this banner.
- The banner is not a security certification or guarantee of portal availability.

## 10.7 Recent Activity section

**Appearance**
- Section title with clock/history icon and “View All”.
- Each activity is a compact card with:
  - Event icon/status.
  - Short event title.
  - Relevant village/record/file label only if available.
  - Real date/time if stored.
  - A right-side action icon when the event links to a result.
- Use semantic colors sparingly: green for confirmed success, amber for pending, red for failure, neutral for informational events.

**Data rules**
- Load from the app's actual local activity/event history.
- Do not hardcode the mockup's example “Nakal Fetched Successfully”, village name, date or time.
- If there is no activity history, show an empty state: “Your recent activity will appear here after you fetch or import a record.”
- If history is disabled/not stored, do not show invented activity.

### A. Recent Activity — View All

**Tap behavior**
- Open the full activity history screen.
- Provide filters only for event types actually stored (Fetch, Import, Export, Compare, Session).
- Tapping an event opens its linked record/result if it still exists.
- If the underlying file was deleted, show “This file is no longer available” rather than opening a broken route.
- Provide clear-history only if supported, with confirmation and without deleting the actual documents unless explicitly requested.

### B. Individual activity row

**Tap behavior**
- Open the linked result/document/operation details.
- For a successful fetch, open the saved result if it exists; otherwise show the available operation summary and an action to fetch again.
- For a failed fetch, open the error details and a retry action only when retry is safe.
- For import/export, open the local file or explain that it is unavailable.
- Do not repeat a portal POST automatically after an uncertain network failure; avoid duplicate submissions.

## 10.8 Fixed AI quick-question composer

**Appearance**
- A rounded white/pale-blue input capsule above bottom navigation.
- Attachment button on the left.
- Placeholder: **“Ask about Khewat, Nakal, Land…”**
- Blue circular send button with a white send arrow.
- Use 48–56 dp minimum interactive heights and a clear focus border.
- Keep the composer visible while scrolling, but ensure it does not cover content. On keyboard open, adjust for IME insets.
- On devices with gesture navigation, respect system navigation bar insets.

### A. Attachment button

**Tap behavior**
- Open the existing Android document/photo picker, not an unrestricted filesystem browser.
- Supported options should match the AI attachment pipeline: PDF and supported image types only.
- Respect current file size/count limits and consent policy.
- After selection, show attachment chips with file name/type and remove action.
- Validate file size and MIME type before adding.
- If the attachment cannot be read, show a clear error and do not send it.
- Do not upload until the user submits and any required consent has been granted.

### B. Text input

**Behavior**
- Accept multiline text.
- Keep typed text while the user navigates between AI sub-tabs if the current ViewModel/state architecture supports draft persistence.
- Placeholder disappears when typing.
- Trim whitespace for validation but preserve the user's intended message text.
- Do not send blank text unless an accepted attachment-only prompt is supported.
- Support Hindi, English and Hinglish input and Android keyboard composition.

### C. Send button

**Appearance**
- Blue gradient/cyan accent circle with send icon.
- Disabled when there is no valid text/attachment or while a duplicate submission is in progress.
- Show a progress indicator while the request is being submitted.

**Tap behavior**
1. Validate that the message is not empty or that a valid attachment is present.
2. Check attachment consent and file constraints.
3. Submit through the existing AI ViewModel/coordinator.
4. Append the user message to the conversation once.
5. Show the assistant's actual loading/streaming state.
6. Render the real response or an actionable error.
7. Clear the composer only after the app has accepted the submission; do not clear on a failed local validation.
8. Prevent accidental double-send.
9. If offline, explain whether the selected operation can run offline (for example deterministic local area/share calculation) or requires network access.
10. Do not create fake assistant messages or report success before the service returns a successful result.

### D. Keyboard and composer state

- Composer moves above the keyboard.
- Send button remains reachable.
- The message list scrolls to the latest message only when appropriate.
- Hide or reduce nonessential top content when keyboard space is limited, but never hide the user's current draft.
- Pressing Android Back while the keyboard is open should dismiss the keyboard before navigating away, following standard Android behavior.

## 10.9 Bottom navigation — every destination

Use the app's existing shared bottom navigation with four destinations. The screenshot uses Home, Smart Fetch, Vault and Settings. Since AI is now the first page, the **Home destination must open the AI Assistant page**; do not leave a second redundant AI tab unless the existing app architecture explicitly requires it.

Recommended labels:
1. **Home** — opens AI Assistant & Nakal Intelligence.
2. **Smart Fetch** — opens the live/local/backend fetch workflow.
3. **Vault** — opens locally stored/imported/saved documents.
4. **Settings** — opens app settings.

### A. Home

- Selected by default on a fresh launch.
- Routes to AI Assistant Chat.
- Selecting Home while already on AI returns to the top-level AI Chat state without clearing conversation history.
- The visible Home label is intentional: AI Assistant is the new homepage, not a separate secondary feature.

### B. Smart Fetch

- Opens the existing Smart Fetch screen.
- Preserves current FetchMode selection when appropriate.
- Offers Official Portal, Local Import and Backend Fetch according to current availability.
- Preserves the existing portal form, real cascading dropdowns, manual CAPTCHA, search-by fields, Search action, live results and PDF save.
- The removed “Required Steps” checklist must not return.
- Do not change backend request/security logic as part of this homepage implementation.

### C. Vault

- Opens the existing local document library.
- Shows actual saved/imported PDFs and supported documents.
- Provides search, sort/filter, open/preview, share, rename/delete actions only where implemented.
- Empty state explains how to import or save a Nakal.
- Do not show sample documents or pretend a fetch result has been saved.

### D. Settings

- Opens the redesigned Settings screen.
- Preserve language, theme, Desktop Fit, PDF folder, portal session reset, token refresh timer, reset defaults and About/source information.
- Preserve the existing settings state and callbacks.

### E. Navigation selected state

- Selected destination gets a cyan/blue pill or raised background with clear icon/label contrast.
- Unselected destinations remain neutral and readable.
- Animate selection subtly; respect reduced-motion settings.
- Preserve route IDs and deep links.
- Do not duplicate the bottom navigation inside individual screens.

## 10.10 Empty, error, loading and offline states

Every homepage section must have an intentional state:

| Area | Loading | Empty/unavailable | Error |
|---|---|---|---|
| AI service | Subtle progress/“Connecting…” only while checking | Neutral “AI service status unavailable” | “AI could not connect” with retry |
| Recent activity | Small skeleton rows | Helpful empty-state text | Keep last known local events and show a nonblocking error |
| Notifications | Small loading state | No unread badge / “No notifications” | Explain that notifications could not load |
| Quick Access | Render local catalog immediately | Hide unsupported modules or label unavailable | Do not break other shortcuts |
| Vault preview/context | Real file loading | “No document selected” | File-specific error |
| Portal source | No fake connected badge | “Open official portal” | Explain portal connection failure |

A network failure must not blank the entire homepage. Local navigation and offline-capable features should remain usable.

## 10.11 Visual design measurements and component rules

Use these as starting targets; adapt responsively to the existing Compose theme:

- Screen horizontal content padding: 16–20 dp.
- Vertical section spacing: 14–18 dp.
- Main card radius: 20–26 dp.
- Shortcut tile radius: 14–18 dp.
- Input/button height: 48–56 dp minimum.
- Icon-only touch target: at least 48 dp.
- Main title: 20–24 sp, semibold.
- Section title: 17–20 sp, semibold.
- Body: 14–16 sp.
- Supporting labels: 12–14 sp, never too low contrast.
- Use navy/royal blue for the top app bar, hero and high-emphasis actions.
- Use cyan/turquoise for selected/active states and small highlights.
- Use pale blue/white for content surfaces in light theme.
- In dark theme, use elevated dark surfaces with equivalent contrast; do not simply retain white cards.
- Use consistent spacing/radii/typography tokens from the shared theme.
- Prefer vector icons and text labels over emoji.
- All text must remain real Compose text, not embedded in generated background images.
- Use local bundled illustrations; provide vector/shape fallback if an image asset fails.
- Avoid excessive glow, gradients, border stacking and heavy shadows that reduce readability.

## 10.12 Accessibility and localization

- Provide localized English and Hindi strings for every label, content description, error, empty state and confirmation.
- Preserve Hindi/Devanagari font rendering and ensure labels do not clip.
- Add meaningful content descriptions for emblem, notification, hero CTA, quick-action icons, attachment and send.
- Avoid announcing decorative imagery as meaningful content.
- Expose selected tab/navigation state to accessibility services.
- Support TalkBack traversal in visual reading order.
- Support large font scale and 360 dp width without horizontal clipping.
- Ensure the touch target is not limited to a tiny icon inside a larger visual tile.
- Use color plus text/icon to communicate success/error; do not rely on color alone.

## 10.13 Navigation/action contract

Implement a single action mapping (or equivalent sealed navigation events) so each visible control has one predictable destination/action:

| Visible control | Required destination/action |
|---|---|
| App identity/Home icon | AI Assistant Chat homepage |
| Notification bell | Actual notification/activity inbox |
| Hero banner | AI Chat with a suggested prompt prefilled |
| AI card title | AI Assistant Chat |
| Fetch Nakal | Smart Fetch → Jamabandi Nakal module |
| Read Nakal | Document picker/Vault → Nakal analysis |
| Compare Records | Two-document comparison flow |
| Ask AI | AI Chat with composer focus |
| Khewat & Khatauni | Explainer or record-aware AI prompt |
| Girdawari | Girdawari module/explainer |
| Mutation Details | Mutation/Intkal module/explainer |
| Land Guide | Land Guide screen |
| Quick Access View All | Full supported tools/modules directory |
| Secure & Trusted banner | Official source/privacy explanation |
| Open Official Portal | `https://jamabandi.nic.in/` through safe URL handler |
| Recent Activity View All | Activity history |
| Activity row | Linked result/document/operation details |
| Attachment | Android picker → validated attachment |
| Composer text field | Edit current draft |
| Send | Existing AI send flow |
| Home bottom tab | AI Assistant Chat |
| Smart Fetch bottom tab | Smart Fetch |
| Vault bottom tab | Local document Vault |
| Settings bottom tab | Settings |

All route/action mappings must be covered by tests. If a destination does not exist, implement the smallest safe functional destination or remove/disable that control with a clear reason. Never leave a dead button.

## 10.14 Homepage-specific tests

Add Compose UI tests for the following:

1. Fresh launch shows AI Assistant as the first page and Home is selected.
2. Home icon returns to AI without duplicating the back stack.
3. Notification bell count is derived from actual unread data; zero hides the badge.
4. Hero tap opens AI and prefills (but does not auto-send) its starter prompt.
5. Fetch Nakal opens Smart Fetch with the Nakal module selected.
6. Read Nakal opens the document chooser and respects MIME/size/consent constraints.
7. Compare Records requires two valid documents and displays only supported extracted fields.
8. Ask AI opens Chat and focuses the composer appropriately.
9. Khewat & Khatauni shortcut opens the correct explainer/context.
10. Girdawari shortcut opens its supported module or a truthful unavailable explanation.
11. Mutation Details shortcut opens its supported module or a truthful unavailable explanation.
12. Land Guide opens the existing guide content.
13. Quick Access View All opens the supported module directory.
14. Secure & Trusted opens source/privacy details.
15. Official Portal action opens only the official HTTPS portal URL.
16. Recent Activity is sourced from real local history; empty state appears when no events exist.
17. Activity row opens the correct linked result/file or a graceful missing-file state.
18. Attachment picker rejects unsupported/oversized files and enforces consent.
19. Send rejects blank input, prevents duplicate submission and uses the existing AI coordinator.
20. Composer remains visible above the keyboard and does not cover content.
21. Bottom navigation routes to Smart Fetch, Vault and Settings and returns to AI.
22. Hindi, dark mode, large font scale and 360 dp width have no clipping/overflow.
23. No placeholder/sample recent activity, invented notification badge or fake service status is displayed.

## 10.15 Implementation and verification instructions

Before coding:
- Inspect the current route graph, shared app shell, AI ViewModel, Smart Fetch route, Vault, Land Guide, notification/activity model and document picker.
- Map each homepage action to an existing route/callback. Record any missing feature before implementing.
- Reuse current ViewModels and typed actions; do not duplicate repositories or network clients.

During coding:
- Implement the shared homepage composition and action handlers.
- Keep UI state separate from repository/business logic.
- Add loading/error/empty states.
- Add localized strings and accessibility semantics.
- Do not alter portal request security, CAPTCHA, session, signing or backend behavior.

After coding:
- Run Android unit tests, Compose UI tests, lint, debug APK and signed release APK tasks.
- Check screenshots at 360 dp, 393 dp and 430 dp, including keyboard-open state and dark theme.
- Verify every action in the table above with an interaction test.
- Verify no mockup-only example data is shipped.
- Report exact files changed, commit SHA, CI run URL and APK verification. A successful documentation commit alone is not completion.
