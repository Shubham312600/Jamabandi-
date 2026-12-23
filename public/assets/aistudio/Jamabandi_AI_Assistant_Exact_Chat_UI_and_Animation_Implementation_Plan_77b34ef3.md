# Jamabandi AI Assistant — Exact Chat UI, Response Cards & Animation Specification

**Target:** Google AI Studio implementation of the Jamabandi AI Assistant conversation screen.

**Reference image:** Use the AI conversation screenshot supplied with this brief (the generated portrait mockup showing a user asking “Meri Khewat number 1234 ki jankari do” and the assistant returning a structured land-record response). Treat that image as the visual source of truth for the chat layout, colors, spacing, card structure, buttons, and overall appearance.

**Important:** The screenshot contains illustrative sample land-record values. They are visual placeholders only. Never present them as real user land data. The app must populate the response from a real selected/uploaded document or a successfully fetched, validated portal result.

---

## 1. Non-negotiable implementation instructions

1. Inspect the existing Jamabandi project and identify the current AI Assistant screen, chat state, AI service, document pipeline, navigation, theme system, persistence and PDF export implementation.
2. Implement this UI in the existing architecture. Do not create a disconnected demo screen.
3. Match the reference image as closely as possible: exact content order, card proportions, alignment, typography hierarchy, icon placement, colors, rounded corners, shadows and spacing.
4. Keep the same Soft Blue theme as the redesigned Home screen.
5. The AI Assistant must respond using the same structured visual language shown in the reference image, not plain unformatted paragraphs for supported land-record answers.
6. Every visible button must perform its real action. No dead buttons, fake loading completion, fabricated records or hardcoded sample chat messages in production.
7. The chat must support Hindi, English and Hinglish.
8. Preserve existing authentication, privacy, backend, portal session, WebView, CAPTCHA and document-security rules.
9. Do not bypass CAPTCHA, OTP, access controls or official portal restrictions.
10. Do not claim that a record is authentic, legally conclusive or proof of ownership merely because AI has interpreted it.

## 2. Screen layout — reproduce the reference

The conversation screen is a full-screen chat experience in the existing Jamabandi app shell.

### Vertical order

1. Android status bar (system-owned).
2. Jamabandi branded header with Haryana emblem/title, subtitle, green agricultural landscape on the right, Home shortcut and notification icon, consistent with the approved Home screen.
3. AI Assistant identity card:
   - circular robot illustration on the left;
   - “Jamabandi AI Assistant” title;
   - green availability pill on the right;
   - description: “Ask anything about your land records in Hindi, English or Hinglish”.
4. Recent Activity card, directly below the AI Assistant identity card, consistent with the approved Home layout. It may be omitted from the active conversation view only if the existing chat design intentionally uses the full conversation viewport; do not insert it between chat messages.
5. Conversation message list:
   - user message aligned to the right;
   - assistant message aligned to the left with a small robot avatar;
   - structured assistant response card for land-record answers.
6. Bottom AI query composer:
   - attachment button;
   - rounded text input;
   - circular send button.
7. Bottom navigation with exactly four items: Home, Smart Fetch, Web Portal, Settings.
8. Android gesture/navigation area (system-owned).

**Chat layout priority:** Once a conversation starts, the message list is the primary content. Do not let a static Recent Activity card or other Home-only content interrupt the sequence of messages. If Recent Activity is present in the initial assistant landing state, it must sit above the first message list, not between a user message and its reply. On a compact screen, the conversation list should receive the available height and scroll independently.

## 3. Visual design system

Use the same approved Soft Blue palette and visual style as the Home screen and reference image.

| Token | Suggested color | Usage |
|---|---|---|
| Primary light blue | `#A9DDF8` | Soft accents and highlights |
| Light sky blue | `#DDF3FF` | User bubble tint, selected surfaces |
| Ice blue | `#EAF8FE` | Main screen background |
| Aqua blue | `#55C8E8` | Interactive accents |
| Deep slate blue | `#245778` | Primary text and icons |
| Secondary blue-grey | `#54758A` | Timestamps and secondary text |
| White | `#FFFFFF` | Assistant response cards |
| Border blue | `#C8E5F4` | Card and input outlines |
| Success green | `#20A879` | Verified operation state only |
| Warning amber | `#E9A23B` | Caution / incomplete data |
| Error red | `#D9535D` | Errors |

Visual rules:
- Main background is a pale blue gradient or very subtle blue surface, matching the screenshot.
- Assistant response cards are white with soft blue borders, rounded corners and restrained shadows.
- User messages are right-aligned, pale-blue filled rounded bubbles with a blue border.
- Assistant messages are left-aligned; show a small robot avatar outside or beside the response card.
- Use the same robot illustration style as the Home screen. Reuse the approved project asset if available.
- Use deep blue for readable body text; do not use low-contrast pale text for important information.
- Icons should be consistent in size and stroke weight.
- Avoid black panels, neon glow, heavy glass effects, large gradients, excessive decoration and thin decorative divider lines.
- Preserve enough internal padding for long Hindi/Hinglish text and large font settings.

## 4. User message bubble

### Appearance
- Right aligned.
- Light-blue fill with a subtle border.
- Rounded rectangle, with a slightly stronger blue outline than the assistant card.
- User/avatar icon near the right edge as shown in the reference.
- Message text in deep blue, left aligned within the bubble.
- Timestamp and sent/read indicator at the lower right.
- Bubble width should adapt to message length, up to a comfortable maximum width; it must not span the entire screen for short messages.

### Example text (illustrative only)
“Meri Khewat number 1234 ki jankari do”

### Behavior
- Display the exact text submitted by the user.
- Preserve Hindi, English, Hinglish, punctuation and line breaks.
- Show a sending state only while the message is actually being submitted.
- Show sent/failed status based on the real message transport result.
- If the request fails, retain the message and offer retry.
- Do not display a double-tick or delivered state unless supported by the actual messaging/request lifecycle.
- Tapping/copying a user message may expose a small contextual action if supported by the existing app, but do not clutter the default design.

## 5. Assistant response — structured land-record card

For a land-record question where reliable source data is available, render a structured assistant card matching the reference.

### 5.1 Assistant avatar
- Small circular robot avatar at the left of the assistant response.
- Vertically aligned near the top of the response card.
- Use the same character artwork as the Home AI Assistant card, scaled down.
- Decorative avatar should not intercept taps.

### 5.2 Assistant card container
- White surface.
- Rounded corners, soft blue border and subtle shadow.
- Responsive width, occupying most of the available content width while leaving room for the assistant avatar.
- Padding consistent with the screenshot.
- The card must expand vertically for longer records and scroll as part of the conversation list.
- Do not truncate important land-record values without an explicit expand control.

### 5.3 Introductory response
At the top, show a short natural-language introduction in the language chosen by the user.

Illustrative Hinglish example:
“Aapki Khewat Number 1234 ke baare mein jankari nimnalikhit hai:”

Do not hardcode this exact sentence for all answers. Generate a concise introduction that matches the user's language and the actual data returned.

### 5.4 Structured data rows
Display the fields that are actually available in the selected/fetched source, using an icon, field label and value. Examples include:
- Khewat Number
- Khatauni Number
- Village
- Tehsil
- District
- Jamabandi year
- Khasra number(s)
- Owner / recorded-person name(s), where present in the source
- Area
- Share / hissa
- Land classification
- Girdawari details
- Mutation / Intkal details

Row behavior and layout:
- Small blue icon on the left.
- Field label in deep blue.
- Value aligned in a clear second column or responsive label/value arrangement.
- Long values wrap naturally.
- Multiple values appear as a readable list, not compressed into a single line.
- Hide fields that are not present in the source; never fill missing values with guesses.
- If a field exists but cannot be read confidently, display “Could not read clearly” or an equivalent localized message and mark it for review.
- If the source uses different terminology, preserve the source term and optionally explain it.

### 5.5 Source and confidence note
Under the data rows, include a soft-blue information panel, visually similar to the note box in the reference.

The note must explain where the information came from, for example:
- “Source: Your uploaded Jamabandi Nakal, page 1.”
- “Source: Jamabandi portal result retrieved for the selected village and search details.”
- “Some fields were unclear in the document. Please verify them against the original record.”

Show confidence only when the extraction system actually computes and supplies it. If confidence is displayed:
- use per-field confidence where possible;
- label it as AI extraction confidence, not official certainty;
- allow the user to inspect the source page/region;
- do not turn confidence into a legal/authenticity score.

### 5.6 Assistant timestamp
- Show a small timestamp near the lower portion of the response card.
- Use the actual local message time.
- Do not hardcode the reference screenshot's time.

### 5.7 Response actions
At the bottom of the card, show compact outlined pill buttons matching the reference:
1. Copy
2. Download PDF
3. View Details

Keep their order, icon placement, rounded outline and visual weight consistent with the screenshot. On narrow screens, wrap to a second row cleanly rather than clipping.

## 6. Exact behavior of response buttons

### Copy
- Copies a clean text representation of the assistant's response to the clipboard.
- Include the field labels and values, source note and relevant caveats.
- Do not copy decorative icon names or hidden internal metadata.
- Show a brief “Copied” confirmation only after the clipboard action succeeds.
- If clipboard access fails, show a truthful error.

### Download PDF
- Creates a readable PDF containing the actual response and its source/caveat information.
- Include the Jamabandi app branding without implying that the PDF is an official certified copy.
- Include source document/portal reference details only when available and safe to disclose.
- Preserve Hindi fonts and Unicode text correctly.
- If the source Nakal itself is available and the user chooses to export it, clearly distinguish the original source document from an AI-generated summary.
- Show progress while generating the PDF.
- Open the Android save/share flow or use the user's configured PDF save folder, following existing app settings.
- Do not show “Downloaded” until the file is actually written successfully.
- Handle storage permission, cancellation, insufficient storage and generation errors.

### View Details
- Opens a detailed record view based on the actual source data.
- Show expanded field values, source document/page provenance, extraction confidence if available, and relevant source snippets or page preview.
- Allow the user to inspect the original uploaded/fetched document where available.
- Allow correction of extracted values only through an explicit user-edit flow.
- Preserve original extracted value and user-corrected value distinctly.
- Do not silently overwrite the source document or official portal data.
- If no source document/result is available, explain why details cannot be opened.

## 7. AI response logic and factual grounding

The UI must not make the AI appear more certain than its source.

### Source priority
Use only information from:
1. A document explicitly uploaded or selected by the user.
2. A portal result actually retrieved and validated through the existing authorized flow.
3. Other explicitly connected and authorized sources supported by the app.

If no source is available:
- Ask the user to upload/select a Nakal or complete a Smart Fetch flow.
- Explain which details are needed to answer.
- Do not invent a Khewat, Khatauni, owner, village, area, share or mutation.

### Document reading
For PDFs, scanned PDFs, photographs and screenshots:
- Use the existing OCR/document pipeline where available.
- Extract text and layout, including tables and row/column relationships.
- Keep page number and source-region provenance for extracted fields.
- Identify ambiguous digits and names.
- Ask the user to confirm uncertain values rather than guessing.
- Support Hindi and English text; handle mixed scripts and transliteration carefully.

### Grounded response format
For a structured answer, internally represent the result as typed data, for example:
- response language;
- introductory text;
- list of fields (field key, localized label, value, source page/region, confidence if available);
- source description;
- warnings/caveats;
- timestamp;
- available actions.

Render the typed result into the response card. Do not parse arbitrary model-generated HTML and insert it directly into the app UI.

### Calculations
- Use deterministic app code for arithmetic involving areas, shares, totals or comparisons.
- Do not rely on an LLM to perform legal/financial arithmetic without validation.
- Show units and calculation method.
- If source data is incomplete or inconsistent, explain that a reliable calculation cannot be made.

### Legal and official-data boundaries
- The AI is an explanatory assistant, not a government authority, lawyer or land-record certifier.
- Never claim ownership, title, authenticity, mutation approval or legal validity unless the official source explicitly states the relevant status, and even then describe it as a source-reported status.
- Explain that users should verify important decisions against the original official record and appropriate authorities.

## 8. Animation style — exact motion behavior

Use subtle, polished, lightweight animations that make the assistant feel responsive. Animation must not delay the answer or make the app feel like a game. Respect Android reduced-motion/accessibility settings.

### 8.1 Screen entry
- Header remains stable; do not animate it in a way that shifts the screen.
- AI Assistant identity card may fade in gently when the conversation screen opens.
- Conversation content appears without a large zoom or bounce.
- Use a short, smooth transition (approximately 180–260 ms) where supported.

### 8.2 User sends a message
1. When Send is tapped, disable repeated submission immediately.
2. The user's message bubble appears in the conversation list with a subtle fade/slide upward.
3. Display a small sending indicator while the request is actually being submitted.
4. On accepted submission, update the state to sent.
5. If submission fails, show a small retry state without removing the user's message.

Avoid a large bounce, spinning full-screen loader or artificial typing delay.

### 8.3 Assistant thinking / typing indicator
While the AI request is genuinely in progress:
- Show the robot avatar at the left.
- Beside it, show a compact white rounded typing bubble.
- Animate three small blue dots in sequence (one after another), with a soft opacity/scale pulse.
- Keep the animation subtle and loop only while the request is pending.
- Add a small accessible status description such as “Jamabandi AI is preparing a response”.
- Stop the animation immediately when a response, error or cancellation is received.
- Do not simulate a long delay to make the AI seem thoughtful.

### 8.4 Assistant response arrival
When the response is received and validated:
1. Keep the assistant avatar visible.
2. Fade the response card in.
3. Move it upward by a very small distance as it appears.
4. Reveal the introduction first.
5. Reveal the structured rows in a short staggered sequence, or show all rows together if stagger would make the answer slow.
6. Fade in the source note.
7. Reveal the action buttons last with a subtle opacity/scale transition.

Animation guidance:
- Card entrance: approximately 180–260 ms.
- Row stagger: approximately 35–60 ms between rows, with a sensible cap; do not make long records take several seconds to appear.
- Buttons: approximately 120–180 ms.
- Use native Android animation APIs or the project's existing animation framework.
- Avoid excessive spring overshoot, elastic movement, flashing, shimmer across important text or large scaling.
- Ensure content is fully readable even if animations are disabled.

### 8.5 Copy / PDF / View Details feedback
- Copy: button briefly changes to a check icon and “Copied” after a successful clipboard write.
- PDF: show an inline progress indicator only while the file is being generated/saved; then show a success or error result.
- View Details: use a smooth navigation transition; do not animate the actual land data values as if they are being calculated.

### 8.6 Scroll behavior
- When a new user message is sent, scroll to the new message if the user was already near the bottom.
- When the assistant response arrives, scroll enough to reveal the response without unexpectedly jumping if the user is reading older messages.
- If the user has scrolled up, show a small “New response” / jump-to-latest affordance rather than forcibly moving the scroll.
- Keep the bottom composer visible and account for keyboard insets.

### 8.7 Loading, empty, error and offline animations
- Loading: small inline progress indicator or typing dots.
- Empty conversation: static friendly prompt suggestions may be shown only if the app has approved suggestions; do not add large banners.
- Error: a calm inline error row with Retry; no shaking screen or aggressive red animation.
- Offline: show a clear offline status and explain that live portal retrieval or AI requests may not work. Do not display “Online”.

## 9. Bottom composer

Match the Home screen's approved composer:
- Separate circular paperclip button on the left.
- Long white rounded text input with a pale-blue outline.
- Circular aqua/blue send arrow on the right.
- Placeholder: “Ask about Khewat, Nakal, Land...”
- Hindi, English and Hinglish input support.
- Multiline expansion to a sensible maximum height.
- Keep the composer above the bottom navigation and above the keyboard.
- Do not obscure the last response action buttons while the keyboard is closed.

### Attachment behavior
- Open the Android system picker.
- Support PDF and supported image types.
- Display selected attachment name/type and allow removal before send.
- Validate file size and format.
- Ask for confirmation before sending sensitive documents if the existing privacy flow requires it.
- Do not transmit documents simply because they were selected; send only when the user submits.
- Handle picker cancellation and permission errors gracefully.

### Send behavior
- Empty/whitespace input: disabled.
- Request in progress: prevent duplicate submission.
- Successful request: clear the input only after the message is safely accepted.
- Failure: retain draft and offer retry.
- If an attachment is included, send it through the existing secure document pipeline.

## 10. Conversation history and persistence

- Persist conversations using the existing user-scoped storage/repository.
- Keep messages associated with the authenticated user and conversation ID.
- Restore the last conversation when the user returns, according to existing product behavior.
- Store source references and document provenance securely; do not store secrets or session cookies in chat text.
- Provide delete/clear conversation actions only if supported by the existing app's privacy and data-management design.
- Ensure one user's conversation or document can never be read by another user.
- Avoid logging full Nakal text, personal land details, uploaded document contents, tokens or cookies.
- Provide a clear empty state for a new conversation.
- Do not seed production history with the screenshot's example query or result.

## 11. Navigation and button behavior

- Back: return to the previous screen or Home according to the existing navigation stack; do not unexpectedly discard an unsent draft.
- Header Home icon: navigate to Home.
- Header notification icon: open the real notification screen/panel; badge reflects actual unread count.
- Hamburger: open the existing navigation drawer.
- AI Assistant identity card: return to or open the assistant conversation landing state.
- Attachment: open system picker.
- Send: submit the current message.
- Copy: copy the response.
- Download PDF: generate and save/share a PDF.
- View Details: open the detailed record/source view.
- Bottom Home: Home screen.
- Bottom Smart Fetch: existing Smart Fetch flow.
- Bottom Web Portal: existing embedded `https://jamabandi.nic.in/` WebView.
- Bottom Settings: existing Settings screen.

Bottom navigation must contain exactly these four items and remain consistent with the approved Home design. Do not add AI Assistant as a fifth tab.

## 12. Responsive layout and accessibility

- Use density-independent dimensions and adaptive widths.
- Match the reference aspect ratio as closely as possible while adapting to real Android screen sizes.
- On smaller devices, let the message list scroll; do not shrink text until unreadable.
- Long labels and Hindi text must wrap cleanly.
- Do not clip action buttons; wrap them when needed.
- Respect status bar, display cutout, gesture navigation and keyboard insets.
- Provide content descriptions for icon-only controls.
- Support screen readers and meaningful focus order.
- Do not rely on color alone for success, error, sent or unread states.
- Respect system font scaling and reduced-motion preferences.
- Maintain at least approximately 48dp touch targets where practical.

## 13. Technical implementation requirements

1. Reuse the existing AI backend/service and authenticated request flow.
2. Reuse the existing document upload, OCR, parsing and extraction pipeline.
3. Use typed response models / sealed UI states rather than rendering arbitrary model HTML.
4. Separate UI rendering, conversation state, data repositories and network operations.
5. Use lifecycle-aware state collection and cancellation.
6. Keep network and file operations off the main thread.
7. Handle request timeout, cancellation, retry and partial response safely.
8. Stream responses only if the existing backend supports safe structured streaming. Do not render incomplete/unvalidated land values as confirmed facts.
9. If streaming is used, progressively reveal text, but wait for structured fields and source references to validate before enabling Copy/PDF/View Details.
10. Ensure PDF generation preserves Hindi Unicode fonts.
11. Do not add unnecessary dependencies or duplicate services.
12. Keep existing portal URL validation, WebView origin restrictions, cookie/session handling and security policies intact.
13. Do not hardcode API keys or credentials.
14. Do not put sensitive document data into analytics or crash logs.
15. Do not change signing configuration or release settings as part of this UI task unless explicitly required.

## 14. Suggested typed UI state model

Adapt names to the existing project; do not create a parallel architecture if equivalent models already exist.

Possible conversation states:
- `Idle`
- `Sending`
- `Thinking`
- `Streaming`
- `Success`
- `Error`
- `Offline`

Possible assistant response model:
- `messageId`
- `conversationId`
- `introText`
- `language`
- `fields[]`
  - `key`
  - `label`
  - `value`
  - `unit` (optional)
  - `sourceDocumentId` (optional)
  - `sourcePage` (optional)
  - `sourceRegion` (optional)
  - `confidence` (optional)
  - `isUserCorrected` (optional)
- `sourceDescription`
- `warnings[]`
- `createdAt`
- `availableActions`

Only render optional fields when supplied. Keep all source IDs and provenance in the data model; display user-friendly source descriptions in the UI.

## 15. Required testing

### Visual tests
- Capture a screenshot at the same or closest supported device size as the supplied reference.
- Compare against the reference for:
  - header height and landscape crop;
  - emblem/title alignment;
  - AI Assistant identity card size and spacing;
  - user bubble alignment and width;
  - assistant avatar position;
  - response card width, padding, radius and shadow;
  - field row alignment and icon sizing;
  - note panel;
  - timestamp;
  - Copy / Download PDF / View Details buttons;
  - composer and bottom navigation placement.
- Verify the card remains readable with long Hindi and English values.
- Verify no overlap with status/navigation bars or keyboard.

### Functional tests
- User can send Hindi, English and Hinglish questions.
- User message appears once and duplicate taps do not create duplicate requests.
- Typing dots show only while a request is pending.
- Assistant response renders the actual structured result.
- Missing fields are omitted or explicitly marked unclear; never guessed.
- Source note points to the actual document/page or portal result.
- Copy copies the actual response.
- PDF contains actual response data, Hindi text, source and caveats.
- View Details opens the correct source-backed record.
- Attachment picker accepts supported types and rejects unsupported/oversized files safely.
- Retry works after transient errors.
- Draft is retained on failure.
- Offline state is honest.
- Conversation history is restored for the correct user only.

### Regression tests
- Existing AI, OCR, document parsing, fetch, session, cookie, WebView and security tests still pass.
- Home screen remains consistent with the approved screenshot and exact four-tab navigation.
- Smart Fetch, Web Portal and Settings remain functional.
- No mock land-record values are introduced into production.
- No cross-user data leakage is possible.

## 16. Definition of done

- [ ] Chat screen visually matches the supplied reference image as closely as device constraints allow.
- [ ] Soft Blue theme matches the approved Home screen.
- [ ] User bubble appears on the right.
- [ ] Assistant avatar and structured answer card appear on the left.
- [ ] Structured fields are populated only from real source data.
- [ ] Source note and uncertainty warnings are present when applicable.
- [ ] Copy works.
- [ ] Download PDF creates a real, readable PDF.
- [ ] View Details opens the actual source-backed details.
- [ ] Typing indicator and response entrance animations work as specified.
- [ ] Animations stop on response/error/cancellation and respect reduced-motion settings.
- [ ] Composer and attachment picker work.
- [ ] Bottom navigation is exactly Home, Smart Fetch, Web Portal, Settings.
- [ ] Loading, empty, error and offline states are implemented.
- [ ] Existing app functionality and security remain intact.
- [ ] Relevant tests pass and a fresh Android build succeeds.

## 17. Required implementation report

After implementation, the AI Studio agent must report:
1. Existing architecture inspected.
2. Files created, modified and deleted.
3. Exact visual changes made.
4. Animation behavior and durations implemented.
5. How each button works.
6. How source grounding and uncertain fields are handled.
7. PDF export and document-view behavior.
8. Tests actually run and their results.
9. Android build command and actual result.
10. Screenshot of the final implemented screen.
11. Any differences from the reference image and why they remain.

**Never claim success for a test, build, fetch, AI request, copy action or PDF save unless it actually succeeded.**
