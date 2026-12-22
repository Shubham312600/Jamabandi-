# Jamabandi — Premium Live Backend Fetcher UI Redesign
## Google AI Studio implementation prompt

**Repository:** `Shubham312600/Jamabandi-`  
**Target:** Existing Android application  
**Scope:** UI/UX redesign of the Jamabandi Live Backend Fetcher screen  
**Priority:** Visual redesign only, while preserving existing functionality and behavior.

---

## 1. Mission

Act as a senior Android UI/UX designer and Android engineer. Inspect the existing repository and redesign the **Jamabandi Live Backend Fetcher** screen so it looks like a polished, premium, production-quality Android application.

The current screen looks visually cluttered and basic. Improve its visual hierarchy, spacing, typography, cards, controls, status presentation, and overall layout.

Use the recently approved redesigned UI mockup as the visual direction. Do not redesign unrelated screens unless a shared component must be updated for consistency.

**Do not merely describe the changes. Implement them in the existing project.**

## 2. Non-negotiable preservation rules

Before editing:

1. Inspect the current screen, its ViewModel/state, navigation, theme, reusable components, and existing tests.
2. Identify every control and behavior currently available on this screen.
3. Preserve all existing functionality, including:
   - Portal/backend connection status.
   - Live-fetch action and loading state.
   - District, tehsil, village, and other existing selectors.
   - Search and lookup actions.
   - CAPTCHA display and user input, where currently supported.
   - Session/cookie status, if present.
   - Error, timeout, retry, and offline states.
   - Navigation to the official portal and related pages.
4. Keep existing API contracts, request parameters, ViewModel events, state models, and backend behavior unchanged unless a UI integration bug makes a minimal change necessary.
5. Do not remove, rename, or silently disable any existing feature.
6. Do not add fake backend responses, sample search results, fake CAPTCHA values, or fabricated connection-success indicators.
7. Do not claim that the official portal is connected merely because the UI has been redesigned.
8. Do not change application ID, signing configuration, release workflow, or unrelated version metadata.

If the mockup and existing behavior differ, preserve the existing behavior and adapt the visual design around it.

---

## 3. Visual design system

Create a consistent visual language inspired by a premium government-services application.

### Color palette

Use the existing app theme as the starting point and align the screen around:

| Purpose | Suggested color |
|---|---|
| Primary background | Deep navy `#071426` |
| Secondary background | `#0D1F35` |
| Card surface | `#122943` |
| Elevated surface | `#183653` |
| Primary blue | `#2878E5` |
| Turquoise accent | `#20C7C2` |
| Main text | `#F4F8FC` |
| Secondary text | `#A9B9CA` |
| Divider/border | `#29445F` |
| Success | `#35C98A` |
| Warning | `#F2B84B` |
| Error | `#F16B70` |

Use colors through theme tokens or centralized resources rather than scattering hard-coded values across composables.

### Typography

- Use a clear, modern Android type scale.
- Screen title: prominent but not oversized.
- Section headings: medium/semibold.
- Field labels: compact and readable.
- Helper and status text: smaller, with sufficient contrast.
- Avoid excessive uppercase text and unnecessary letter spacing.
- Maintain readable Hindi and English text.

### Shape and elevation

- Use consistent rounded corners, approximately 16–22dp for major cards.
- Use 10–14dp rounding for fields and smaller controls.
- Prefer subtle tonal separation over heavy outlines.
- Use restrained elevation only where it improves hierarchy.
- Avoid stacking multiple borders around the same component.
- Keep spacing consistent, generally using an 8dp spacing rhythm.

---

## 4. Required screen structure

Reorganize the screen into the following visual hierarchy. Adapt the exact content to the features already implemented in the repository.

### A. Header

Create a clean top section containing:

- Jamabandi title and a concise subtitle such as “Haryana Land Records”.
- A small, appropriate government-services or land-records icon.
- A compact connection indicator only if a real connection state is available.
- Any existing navigation or menu action must remain accessible.

Avoid a tall, crowded header. The main task should be visible without excessive scrolling.

### B. Connection status card

Create one clear connection-status card instead of multiple competing status panels.

It should display:

- Status title, such as “Portal connection”.
- Actual current state: Connected, Connecting, Unavailable, or Unknown.
- A short explanation of the current state.
- Last checked time only if the app actually records it.
- A refresh/check action only if that action already exists or can be connected to a real implemented operation.

Use status colors carefully:
- Green only for a confirmed successful connection.
- Amber for pending or uncertain states.
- Red for a confirmed failure.
- Neutral for unknown/not checked.

Never show “Connected” as a decorative default.

### C. Main lookup form

Place the land-record lookup controls in one well-organized card.

Requirements:

- Give the form a clear section heading, such as “Find land records”.
- Keep labels visible above or inside fields consistently.
- Use full-width selectors where appropriate.
- Keep dependent selectors in the correct order.
- Preserve the existing district, tehsil, village, and other lookup fields.
- Show loading or disabled states when dependencies are being fetched.
- Display field validation and errors close to the relevant field.
- Do not place unrelated controls side by side on narrow screens.

Use consistent field heights, padding, corner radius, and dropdown indicators.

### D. CAPTCHA section

If the existing workflow requires CAPTCHA:

- Put it in a clearly separated, compact section.
- Display the real CAPTCHA image/content returned by the existing supported flow.
- Provide an accessible refresh action if already supported.
- Provide a clearly labeled input field.
- Preserve user-entered text and existing validation behavior.
- Do not generate or substitute a fake CAPTCHA.
- Do not attempt to bypass CAPTCHA or automate its solution.

If CAPTCHA is not currently available, show the actual unavailable/unsupported state rather than a placeholder pretending it is available.

### E. Primary actions

Create a clear action hierarchy:

- One visually dominant primary action for the main existing lookup/fetch operation.
- Secondary actions should be less prominent.
- Keep button labels concise and descriptive.
- Show a loading indicator and disable duplicate taps while a request is genuinely running.
- Prevent accidental repeated submissions through UI state, without changing backend request semantics.
- Preserve existing error handling and retry behavior.

Do not introduce a new retry mechanism that replays uncertain POST requests.

### F. Result and feedback area

Present real results and messages in a readable area below the form.

Support the existing states:

- Initial/idle.
- Loading.
- Success with actual returned data.
- Empty result.
- Validation error.
- Network failure.
- Portal unavailable.
- Session expired or authentication required, if applicable.
- CAPTCHA required or invalid, if applicable.

Use compact status panels and clear explanatory messages. Avoid showing raw stack traces or large technical payloads directly to ordinary users. Preserve useful diagnostic details in logs or the existing developer diagnostics flow.

### G. Session information

If the current screen exposes cookie/session information, make it a compact expandable or secondary information row.

- Show only truthful session state.
- Do not display raw cookie values, session secrets, tokens, or other sensitive information.
- Keep technical details out of the primary task flow.
- Preserve any existing safe session diagnostics.

---

## 5. Layout and responsive behavior

- Use a vertically scrollable layout where needed.
- Respect Android status bars, navigation bars, and display cutouts.
- Keep content usable on narrow phones.
- Avoid horizontal overflow and clipped text.
- Use adaptive widths and sensible maximum widths on larger screens.
- Ensure the primary action remains easy to locate.
- Do not make the screen unnecessarily tall.
- Support Android font scaling and accessibility settings.
- Keep touch targets approximately 48dp or larger.
- Ensure keyboard appearance does not hide the active input or primary form controls.
- Use proper IME actions and keyboard types for existing fields.

---

## 6. Interaction and motion

Use restrained, purposeful motion:

- Short transitions for expanding/collapsing secondary information.
- Subtle loading feedback for actual asynchronous operations.
- Clear pressed, focused, disabled, and selected states.
- Avoid excessive animations, decorative glowing effects, or distracting gradients.
- Ensure animations do not interfere with TalkBack or input.

Do not add animations that imply a request has succeeded before the actual result arrives.

---

## 7. Accessibility and localization

- Preserve the app's existing English/Hindi localization architecture.
- Add translations for any new visible strings in all currently supported languages.
- Do not hard-code user-facing text in composables if the project uses string resources.
- Add meaningful content descriptions to icons and image controls.
- Ensure text and controls have adequate contrast.
- Ensure state is communicated through text/icons as well as color.
- Test large font sizes and TalkBack navigation.

---

## 8. Architecture and implementation requirements

- Follow the project's existing UI framework and architecture. Do not migrate frameworks for this redesign.
- If the screen uses Jetpack Compose, use reusable composables and the existing theme system.
- If it uses XML layouts, follow the existing ViewBinding/DataBinding patterns.
- Keep UI state driven by the existing ViewModel/state holder.
- Do not put network calls or business logic directly in UI components.
- Do not create a second source of truth for connection or request state.
- Keep existing navigation routes and event handling intact.
- Extract reusable UI components only where it improves maintainability.
- Avoid unnecessary dependencies.

Potential reusable components, adapted to project conventions:

- `PortalHeader`
- `PortalConnectionCard`
- `LandRecordLookupCard`
- `PortalFormField`
- `CaptchaSection`
- `PrimaryFetchButton`
- `PortalResultPanel`
- `SessionInfoRow`

These are suggestions, not mandatory names. Reuse existing components where appropriate rather than duplicating them.

---

## 9. Security and backend truthfulness

This task is a UI redesign, not permission to weaken the portal integration security.

Preserve and respect:

- Strict official-host allowlisting.
- HTTPS-only navigation and redirects.
- Existing cookie/session isolation.
- CAPTCHA and authentication requirements.
- Safe handling of portal errors.
- No external form-action submission of portal session data.
- No automatic replay of uncertain POST submissions.
- No fabricated live data or connection status.

The UI must accurately represent the backend's actual capabilities. If Cloud Run cannot reach the official portal, show a truthful unavailable/network error state and keep the official portal browser/WebView path available as currently implemented.

---

## 10. Testing and verification

After implementation, run the checks supported by the environment.

### UI checks

- Screen renders without crashes.
- All original controls remain present and functional.
- Dropdowns and dependent fields work.
- CAPTCHA flow remains unchanged.
- Loading, success, empty, and error states render correctly.
- Buttons cannot trigger unintended duplicate UI submissions.
- Scrolling and keyboard behavior work on narrow devices.
- Hindi and English text fit correctly.
- Dark/light theme behavior remains consistent with the app's existing theme policy.
- Accessibility labels and touch targets are verified.

### Build and regression checks

Run the repository's actual available commands, such as:

- Unit tests.
- Android lint.
- Kotlin compilation.
- Debug build.
- Release build, if the required signing environment is available.

Do not report a check as passed if it was not executed. If Android SDK/JDK or another dependency is unavailable, state that clearly.

Do not change the release version solely for a visual redesign unless the repository's release process requires it.

---

## 11. Visual acceptance criteria

The redesign is complete only when:

1. The screen looks substantially more polished and organized than the current implementation.
2. The header is compact and visually balanced.
3. The connection state is clear, truthful, and not repeated in several places.
4. Lookup fields are grouped logically in a single coherent form.
5. CAPTCHA is easy to understand and use.
6. The main action is visually obvious.
7. Result and error states are readable and consistent.
8. Spacing, typography, colors, and corner radii are consistent.
9. No existing feature has been removed or made non-functional.
10. The screen works on common Android phone sizes and with larger text.
11. The UI does not imply that live backend fetching works unless it has been genuinely verified.

---

## 12. Required implementation workflow

Complete the work in this order:

1. Inspect the current screen and identify its source files and dependencies.
2. Record the existing controls, states, and behaviors so none are lost.
3. Review the approved redesign mockup and map its visual hierarchy to the actual screen.
4. Implement the new layout and reusable components.
5. Connect every control to the existing state and event handlers.
6. Add or update localized strings.
7. Add/update UI tests where the project supports them.
8. Run available tests, lint, and build checks.
9. Inspect the final screen at phone-sized dimensions and fix clipping, overflow, and spacing issues.
10. Review the diff to confirm that unrelated functionality and security code were not changed.

Do not stop after producing a plan or mockup. Implement the changes in the repository.

---

## 13. Final delivery report

After implementation, provide a concise but complete report with:

- Files created.
- Files modified.
- Main UI improvements completed.
- Existing behaviors preserved.
- Localization changes.
- Tests executed and exact results.
- Build result.
- Any checks that could not be run and why.
- Screenshots of the actual implemented screen, if the environment supports them.
- Any remaining issues.

Clearly distinguish:
- Implemented.
- Build-verified.
- Test-verified.
- Device-verified.
- Live-portal-verified.

**Final instruction:** Redesign the existing Jamabandi Live Backend Fetcher screen to match the approved premium mockup as closely as the current app architecture allows. Prioritize clarity, usability, consistency, and truthful status reporting. Preserve all existing working features and security protections. Do not fabricate functionality or claim verification that did not happen.
