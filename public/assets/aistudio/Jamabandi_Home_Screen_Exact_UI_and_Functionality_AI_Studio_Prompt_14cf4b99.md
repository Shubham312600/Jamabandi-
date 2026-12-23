# Jamabandi Home Screen — Exact UI Recreation & Functional Implementation Brief

**Purpose:** Redesign the Jamabandi Android app Home screen so it matches the reference screenshot supplied alongside this document as closely as possible. The screenshot is the visual source of truth. Do not invent a different layout, add extra sections, or reinterpret the design.

## 1. Mandatory instruction to the AI Studio implementation agent

You must inspect the existing project first, identify the current Home screen implementation and its navigation/state architecture, and then implement the redesign in the existing app.

Use the attached reference screenshot as the exact visual target. Reproduce its:
- component order and placement;
- dimensions, spacing, alignment and proportions;
- light-blue background and white cards;
- typography hierarchy, colors, borders, corner radii and shadows;
- Haryana emblem and green agricultural landscape header;
- AI assistant card and Recent Activity card;
- bottom query composer and four-item bottom navigation.

**Do not merely create a static mockup.** Every visible control must be connected to the app's real functionality. Do not fabricate successful fetches, AI responses, notification counts, land-record data, connectivity, or history entries. Where a feature is not implemented or cannot complete, show a truthful loading, empty, unavailable, or error state.

Do not remove existing backend, authentication, WebView, session, portal-fetch, document, AI, or persistence logic just to achieve the screenshot. Reuse the existing implementation and wire the redesigned UI to it.

## 2. Exact target screen structure

The screen is a single vertically composed Home page. From top to bottom, the order must be:

1. Android status bar (system-owned; do not draw a duplicate).
2. Jamabandi app header with hamburger menu, Haryana emblem, title/subtitle, green field landscape on the right, Home shortcut and notification button.
3. Jamabandi AI Assistant card.
4. Recent Activity card directly below the AI Assistant card.
5. Flexible light-blue empty/background area. Do not fill this space with invented widgets, banners, shortcuts, promotional panels, or checklists.
6. Bottom AI query composer with attachment and send controls.
7. Bottom navigation with exactly four destinations: Home, Smart Fetch, Web Portal, Settings.
8. Android system navigation/gesture area (system-owned; do not draw a duplicate).

The Recent Activity card must be **below** the AI Assistant card. It must not be moved above the AI Assistant or to the bottom of the screen.

## 3. Remove unwanted UI completely

Remove the following from the Home screen layout if they currently exist:
- the large “Your Land Records, Now Smarter with AI” promotional/banner card;
- the old four quick-action tiles (Fetch Nakal, Read Nakal, Compare Records, Ask AI) if shown as a separate tile row on this Home screen;
- the “Quick Access” section and its six shortcut rows/cards;
- the “Secure & Trusted” promotional banner;
- any “Required Steps” panel, onboarding checklist, progress checklist or duplicate instruction panel;
- duplicate Home/notification icons or duplicate headers;
- decorative thin lines, divider strips, borders, placeholder bars, empty cards, ornamental separators or visual remnants that are not present in the reference screenshot;
- any extra bottom tabs, floating action buttons, persistent chips, banners, or content sections not shown in the reference.

Do not remove a useful function merely because its old shortcut is being removed from this screen. Keep the underlying function reachable through the appropriate existing screen, drawer, or AI assistant flow. In particular, do not delete Smart Fetch, document reading, record comparison, portal access, settings, history storage, or notification handling.

Do not leave blank card containers, unused margins reserved for deleted widgets, black/red annotation marks, or placeholder rectangles. After removing the unwanted sections, the screen should flow naturally from the AI Assistant card to Recent Activity and then the flexible background area.

## 4. Visual specification — follow the screenshot

### 4.1 Overall visual language
- Use the screenshot's soft, airy blue-and-white theme.
- Main background: very pale ice blue / sky blue, with a subtle soft gradient if the existing design system supports it.
- Cards: white or near-white, rounded corners, subtle light-blue outline and restrained soft shadow.
- Primary text: deep blue/navy with strong contrast.
- Secondary text: muted blue-grey.
- Interactive accents: clear medium/aqua blue.
- Online status: green dot and pale green pill.
- Success status: green circular check icon.
- Avoid large dark navy blocks, harsh black outlines, heavy gradients, excessive glow, and dense decoration.
- Preserve readable text sizes and Android accessibility touch targets.

Suggested palette to align with the existing Soft Blue theme:
- Primary light blue: `#A9DDF8`
- Light sky blue: `#DDF3FF`
- Ice blue background: `#EAF8FE`
- Aqua accent: `#55C8E8`
- Deep slate blue text: `#245778`
- Secondary text: `#54758A`
- White card: `#FFFFFF`
- Border blue: `#C8E5F4`
- Success green: `#20A879`
- Error red: `#D9535D`

The screenshot is authoritative if a suggested color differs slightly from the rendered reference.

### 4.2 App header
Recreate the compact header shown in the screenshot:
- Left: hamburger/menu icon.
- Center-left: Haryana emblem.
- Beside emblem: “Jamabandi” title and “Haryana Land Record Documents” subtitle.
- Right: a scenic green agricultural field with trees integrated into the header background.
- On the right side over the landscape: circular Home shortcut and circular notification button.
- Notification button shows a small red badge only when the app has a real unread count. Do not hardcode `3`; the screenshot's number is illustrative unless the app's actual unread count is 3.
- Header should be compact and must not consume excessive vertical space.
- Respect status-bar insets and do not overlap system status icons.
- Keep emblem and landscape assets crisp; use actual project assets if available. Do not replace the official emblem with an invented or inaccurate logo.

### 4.3 Jamabandi AI Assistant card
Place immediately below the header:
- White rounded card with a subtle blue border/shadow.
- Left: circular AI assistant/robot illustration, using the approved existing project asset if available.
- Main title: “Jamabandi AI Assistant”.
- Status pill at upper right: green dot and “Online” only when the AI service is genuinely reachable/available.
- Description: “Ask anything about your land records in Hindi, English or Hinglish”.
- The card itself is an entry point to the AI Assistant conversation screen.
- Keep text and artwork aligned as in the screenshot; do not make the card excessively tall.

### 4.4 Recent Activity card
Place directly under the AI Assistant card with a consistent small vertical gap:
- White rounded card with subtle blue border/shadow.
- Header row: history/clock icon and “Recent Activity” title on the left; “View All” with right arrow on the right.
- Below header: one or more compact recent-activity rows, based on actual persisted activity.
- Each activity row may show a status icon, concise event title, contextual details and a document/action icon.
- The screenshot's sample row reads:
  - “Nakal Fetched Successfully”
  - “Village: Badhra • 23 Dec 2026, 07:20 PM”
  This is a visual example only. Render it only if this event actually exists in the user's history. Never hardcode this sample as real activity.
- If there is no activity, show a concise empty state inside the card, such as “No recent activity yet”, without a large placeholder panel.
- If history is loading, show a small in-card loading state.
- If history cannot be loaded, show a retry affordance and a clear message; do not show fake entries.

### 4.5 Flexible empty/background region
- The area after Recent Activity and before the bottom composer should remain visually calm and spacious, as in the reference.
- It may expand or contract with screen size.
- Do not put removed banners, Quick Access, extra tiles, tips, checklist, or filler text here.
- Do not create a fixed giant blank card. It is simply the screen background/available space.

### 4.6 Bottom AI query composer
Keep the composer above the bottom navigation:
- Separate circular attachment button on the left.
- Long rounded text input in the center.
- Circular blue send button on the right, visually integrated with the input container.
- Placeholder: “Ask about Khewat, Nakal, Land...”
- Respect keyboard insets. When the keyboard opens, the composer must remain usable and must not be hidden behind the keyboard or bottom navigation.
- Input supports Hindi, English and Hinglish text.
- Sending a message opens/continues the AI conversation and sends the user's actual text to the configured AI backend/service.
- Do not show a fabricated answer or success toast.
- Disable send when input is empty or a request is already being submitted.
- Show a loading state while the request is in progress.
- Preserve the user's draft if navigation or a transient network error occurs, where appropriate.

### 4.7 Bottom navigation
Exactly four items, in this order:
1. **Home** — house icon.
2. **Smart Fetch** — lightning icon.
3. **Web Portal** — globe icon.
4. **Settings** — gear icon.

Design:
- White rounded navigation container with subtle blue outline/shadow.
- Four equal-width touch targets.
- Icon above label.
- Active tab uses the primary blue and a clear active indicator similar to the screenshot.
- Inactive tabs use deep slate blue.
- Do not add AI Assistant or Vault as a fifth tab.
- AI Assistant is accessed from the Home AI Assistant card or query composer.
- Web Portal is the third tab and opens the existing embedded official Jamabandi portal.

## 5. Exact behavior of every visible button and interactive element

### 5.1 Hamburger menu
- Opens the existing navigation drawer.
- Preserve current drawer destinations and their existing working behavior.
- Do not show drawer items that are placeholders or do nothing.
- Drawer should close on selecting a destination, tapping outside, or pressing Back.
- Do not create a second navigation system if the project already has one.

### 5.2 Haryana emblem / Jamabandi header
- The emblem and title are branding, not a fake button.
- If the current app already defines a portal-home action for the header, retain it; otherwise keep the branding non-clickable.
- Do not make the emblem trigger an unrelated action.

### 5.3 Home shortcut (house icon)
- Navigates to the Home destination.
- If already on Home, it should leave the user on Home and optionally scroll to the top.
- It must not open a second Home instance or reset user data.

### 5.4 Notification button and unread badge
- Opens the app's real notifications screen/panel.
- Badge reflects the real unread notification count.
- Hide the badge when unread count is zero.
- Mark notifications read only when the user actually views/marks them read according to existing app behavior.
- If notifications are not implemented, show a truthful “Notifications are not available yet” state rather than a fake notification list.

### 5.5 AI Assistant card
- Opens the AI Assistant conversation screen.
- Retains the supported languages: Hindi, English and Hinglish.
- AI must answer land-record questions using relevant user-provided or successfully fetched records where available.
- Clearly distinguish sourced record facts from general explanations.
- If no Nakal/document is attached or selected, ask the user to provide/select one or explain what data is needed.
- Do not claim legal ownership, authenticity, or official verification based solely on AI interpretation.
- Do not fabricate owners, Khewat/Khatauni/Khasra values, areas, shares, mutations, dates, or other land facts.
- Keep AI request errors visible and recoverable.

### 5.6 Online status pill
- Reflects a real service health/availability state.
- “Online” only when the relevant AI service is reachable and ready.
- Provide a suitable “Connecting”, “Offline” or “Unavailable” state when not ready.
- Do not infer AI availability from the phone having internet access alone.

### 5.7 Recent Activity heading
- It is a section label, not a button.

### 5.8 View All + right arrow
- Opens the full Activity/History screen.
- Displays real persisted events with useful filters or grouping if already supported.
- Support opening a history item to view its details/document where available.
- If there are no entries, show a clear empty state.
- Do not generate sample history records.

### 5.9 Individual activity row
- Tapping the row opens the relevant event details.
- For a fetched Nakal, open the saved/fetched document or its result details if available.
- Document icon opens the same document/details action.
- If the source document has been deleted or is unavailable, explain that clearly and offer only valid recovery options.
- Do not treat a failed fetch as a successful activity.

### 5.10 Attachment button
- Opens Android's system document/photo picker using the existing supported picker/SAF implementation.
- Accept only file types supported by the AI/document workflow (for example PDF and supported image formats).
- Show selected filename and allow removal/reselection before sending if the existing UX supports it.
- Validate file size and type; handle permission and picker cancellation safely.
- Do not upload or transmit a document before the user submits it, unless the existing app explicitly explains and obtains consent for that action.
- Never expose private document contents in logs.

### 5.11 Query input
- Accepts free-form text in Hindi, English and Hinglish.
- Supports multiline input as appropriate.
- Keep placeholder text exactly as shown in the reference unless localization is active.
- Maintain sensible maximum length and validation.
- Do not send empty or whitespace-only messages.

### 5.12 Send button
- Sends the entered query and any explicitly selected attachment to the AI Assistant flow.
- Prevent duplicate submissions while a request is in progress.
- Show progress while waiting.
- On success, navigate to or update the AI conversation with the actual response.
- On failure, retain the user's message and show a retry option.
- Do not clear the user's draft until the app has safely accepted the message.
- Do not display fabricated AI output.

### 5.13 Bottom navigation: Home
- Selects Home and shows this exact redesigned screen.
- Re-selecting Home may scroll to top; it must not clear data.

### 5.14 Bottom navigation: Smart Fetch
- Opens the existing Smart Fetch screen.
- Preserve existing district, tehsil, village, Jamabandi year, Khasra/search mode, CAPTCHA and Search behavior as implemented.
- Keep manual CAPTCHA/OTP and user verification where the official portal requires them.
- Do not bypass CAPTCHA, OTP, portal restrictions, or access controls.
- Do not claim a fetch succeeded until the real portal response has been received and validated.
- Preserve save/export actions and truthful error handling.

### 5.15 Bottom navigation: Web Portal
- Opens the existing embedded official Jamabandi portal at `https://jamabandi.nic.in/`.
- Reuse the existing WebView, cookies, session, navigation history and URL security policy.
- Do not create a second WebView or separate cookie store.
- Do not visually redesign or cover the official website's own internal content.
- Keep the native app shell/header/navigation behavior consistent with the app's existing portal design.
- External or untrusted navigation must follow the existing safe URL policy.

### 5.16 Bottom navigation: Settings
- Opens the existing Settings screen.
- Preserve all currently implemented settings and their real persistence, including language, appearance/theme, Desktop Fit, PDF save folder, CAPTCHA/session controls, token refresh behavior, reset and app/portal information.
- Do not display controls that are not wired to real behavior.
- Confirm destructive reset actions before executing them.

## 6. Layout, scrolling and responsive behavior

- Use a single coherent Home screen layout; avoid nested scroll containers that fight each other.
- Header and bottom navigation should remain stable according to the app's current navigation architecture.
- The main content must adapt to smaller and larger Android screens.
- The Recent Activity card remains immediately after the AI Assistant card in document/layout order.
- On short screens, allow the content region to scroll while keeping the bottom composer and navigation usable.
- Ensure the keyboard does not cover the query composer.
- Respect status bar, display cutouts, gesture navigation and edge-to-edge insets.
- Use density-independent dimensions and scalable text.
- Avoid clipped text, overlapping icons, horizontal scrolling, and accidental card truncation.
- Touch targets should be comfortably tappable (aim for at least 48dp where practical).
- Support system font scaling without breaking the layout.
- Do not hardcode the screenshot's status bar time, battery percentage, network labels, date, or sample activity data. These are device/runtime values.

## 7. Architecture and implementation constraints

1. Inspect the existing codebase before changing files.
2. Identify the current Home screen, theme tokens, navigation graph, drawer, AI service, history repository, document picker and bottom navigation.
3. Reuse existing components and services wherever possible.
4. Implement reusable UI components for:
   - `JamabandiHomeHeader`
   - `AiAssistantEntryCard`
   - `RecentActivityCard`
   - `AiQueryComposer`
   - `HomeBottomNavigation` (or reuse the existing navigation component).
   Names may be adapted to project conventions.
5. Keep visual state separate from business/data logic.
6. Use lifecycle-aware state collection and avoid leaking Activity/Context references.
7. Persist history through the existing repository/database, not a hardcoded in-memory list.
8. Keep network calls off the main/UI thread.
9. Handle loading, empty, error and offline states.
10. Preserve authentication, authorization, secure storage and document privacy.
11. Do not add unnecessary dependencies or new backend endpoints if existing services already provide the required behavior.
12. Do not add fake/demo data to production builds.
13. Do not weaken URL validation, WebView origin restrictions, cookie handling, CAPTCHA requirements or session security.
14. Keep existing app version/signing configuration unchanged unless a version bump is explicitly required by the project's release workflow.

## 8. Accessibility and polish

- Provide meaningful content descriptions for icon-only buttons.
- Ensure text/background contrast is readable.
- Do not communicate status by color alone; include labels or accessible descriptions.
- Provide visible pressed, focused, disabled and loading states.
- Ensure the notification badge does not obscure the bell icon.
- Ensure the AI artwork and header landscape are decorative unless they have a defined action.
- Use consistent corner radii, spacing and icon stroke/weight.
- Avoid excessive animation; use subtle transitions only.
- Respect reduced-motion/system accessibility settings where supported.

## 9. Required test plan

### UI and screenshot tests
- Capture the Home screen at the same or closest supported device size/aspect ratio as the supplied reference.
- Compare the implementation screenshot with the reference. Fix differences in spacing, dimensions, alignment, card order, typography, colors and header crop.
- Verify the AI Assistant card is above Recent Activity.
- Verify there is no promotional AI banner, Quick Access section, Secure & Trusted banner, old quick-action tile row, Required Steps panel, decorative placeholder bar, or extra Home content.
- Verify the bottom navigation has exactly four items in the required order.
- Verify the green landscape is in the header's right side behind/around the Home and notification controls.
- Verify no UI element is clipped by system bars or gesture navigation.

### Functional tests
- Hamburger opens and closes the real drawer.
- Home shortcut returns to Home without resetting data.
- Notification button opens the real notification UI; unread badge reflects actual count.
- AI Assistant card opens the AI conversation.
- Online status reflects actual AI service health.
- View All opens actual persisted activity history.
- Activity row and document icon open the relevant record/document.
- Attachment button launches the system picker and handles cancellation, unsupported types and large files.
- Query input accepts Hindi, English and Hinglish.
- Send blocks empty and duplicate submissions, handles loading, success and error, and preserves drafts on failure.
- Smart Fetch opens the existing working Smart Fetch flow.
- Web Portal opens the existing official portal using the existing WebView/session.
- Settings opens the existing settings screen and retains saved values.
- Back navigation behaves correctly.

### Regression tests
- Existing fetch/session/cookie/WebView/security tests continue to pass.
- Existing AI/document parsing tests continue to pass.
- Existing navigation and settings tests continue to pass.
- No existing feature is silently deleted because its Home shortcut was removed.
- No mock data or fake success state is introduced.

## 10. Definition of done

Do not report completion until all of the following are true:

- [ ] The Home screen visually matches the supplied screenshot as closely as the actual device dimensions allow.
- [ ] Header includes the Haryana emblem/title/subtitle and right-side green landscape with Home and notification controls.
- [ ] AI Assistant card appears directly below the header.
- [ ] Recent Activity card appears directly below the AI Assistant card.
- [ ] The old promotional banner has been removed.
- [ ] The old quick-action tile row has been removed from this Home screen.
- [ ] Quick Access has been removed from this Home screen.
- [ ] Secure & Trusted banner has been removed from this Home screen.
- [ ] Required Steps/checklist and decorative thin/empty UI remnants have been removed.
- [ ] The calm flexible background area is retained without filler widgets.
- [ ] The bottom query composer works with real AI functionality.
- [ ] Bottom navigation contains exactly Home, Smart Fetch, Web Portal, Settings.
- [ ] Every visible button has the behavior described in this document.
- [ ] Existing functionality, security and data persistence remain intact.
- [ ] Loading, empty, offline and error states are implemented honestly.
- [ ] Relevant tests pass and a fresh Android build succeeds.

## 11. Required delivery report from the implementation agent

After implementation, provide:
1. Files inspected.
2. Files created, modified and deleted.
3. Exact UI changes made.
4. A button-by-button functionality summary.
5. Any controls that remain unavailable and the reason.
6. Tests executed and their actual results.
7. Android build command and actual build result.
8. Screenshot path or attached screenshot of the implemented Home screen.
9. Any remaining visual differences from the supplied reference.

**Important:** Never claim that tests or builds passed unless they were actually run and passed. If something cannot be verified, state that clearly.
