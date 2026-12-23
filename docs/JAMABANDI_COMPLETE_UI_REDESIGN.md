# Jamabandi Complete UI Redesign — AI Studio Implementation Specification

**Target repository:** `Shubham312600/Jamabandi-`  
**UI framework:** Native Android Jetpack Compose + Material 3  
**Status:** Implementation specification; do not treat this document as evidence that the UI changes have already been applied.

## 1. Design direction

Use the supplied Jamabandi Smart Fetch screenshot as the primary layout reference and the earlier eCourts AI Command Center screenshot as the secondary visual reference for the AI area.

Build a premium Haryana land-records product with a consistent visual system:
- Deep royal navy / indigo header surfaces with restrained cyan and turquoise highlights.
- White or very pale blue content surfaces, soft shadows, 18–24 dp corner radii, thin low-contrast borders.
- Cyan-to-blue gradients only for primary actions and selected states, not every card.
- Gold only for the land-record emblem or small premium accents.
- Clear hierarchy, larger touch targets, readable labels, and generous vertical spacing.
- Avoid dense stacks of outlined boxes, repeated labels, tiny status text, excessive chips, and decorative clutter.
- Use Outfit / Plus Jakarta Sans already bundled in the app where supported by the existing theme. Preserve Hindi font fallback and Devanagari legibility.
- Light and dark themes must both be intentionally designed; do not simply invert the light palette.

## 2. Global app shell

Redesign the shared shell in `JamabandiApp.kt` and `components/JamabandiDrawer.kt`:

### Header
- Use a compact navy gradient header with the Jamabandi emblem/logo, app title and short subtitle.
- Back, Home and Menu actions should be consistent circular/rounded icon controls.
- Keep the title from clipping on narrow phones; use sensible ellipsis and avoid squeezing the navigation controls.
- Use subtle cyan separator/highlight details.
- Do not add eCourts-specific court-level tabs or labels.

### Bottom navigation
- Keep the four existing destinations and their current routes: Web Portal, Smart Fetch, AI, Settings.
- Use a floating/raised rounded navigation surface with a clear cyan/blue active pill and concise labels.
- Preserve navigation state, accessibility semantics, test tags and route behavior.
- On larger screens retain the navigation rail, with the same visual language.

### Drawer
- Group actions into clear sections (Records, Tools, Preferences, About).
- Use consistent icon tiles, section spacing and selected/pressed states.
- Do not remove existing drawer actions or break their route mappings.

## 3. Smart Fetch screen — primary redesign

**Main source:** `app/src/main/java/com/example/ui/screens/NativeLookupScreen.kt`  
**Reusable components:** `app/src/main/java/com/example/ui/components/LiveFetcherComponents.kt`

Rebuild the Smart Fetch page to follow the reference screenshot's information order, but make it more polished and less cramped.

### A. Live Backend Fetcher hero
- Full-width navy/blue gradient hero card.
- Left: circular lightning/network icon.
- Center: “Live Backend Fetcher” title and short factual subtitle such as “Live portal form and table integration”.
- Right: refresh and open-portal icon actions.
- Show a truthful compact backend/portal status. Never show “Connected” unless the current status/session state actually supports it.
- Avoid long clipped subtitles; allow up to two lines.

### B. Fetch mode selector
- Three equal-width selectable segments: Official Portal, Local Import, Backend Fetch.
- Strong selected state with turquoise/blue fill; unselected states remain light and quiet.
- Keep all current `FetchMode` behavior and callbacks intact.
- Explain the selected mode only when useful; avoid large explanatory cards that push the actual form far down.

### C. Module selector
- Horizontal, swipeable icon tiles for the supported modules, including Jamabandi Nakal, Nakal Verification, Khasra Girdawari, Mutation/Intkal and other modules already supported by `PortalSection.catalogModules`.
- Use consistent compact square/rounded tiles with icon, short label and selected state.
- Do not invent new module support or imply unsupported modules can be fetched.

### D. Portal connection status
- One compact connection card with shield/status icon, portal host, truthful connection state and one-line explanation.
- Session details should be expandable, not permanently occupy vertical space.
- Keep refresh, cache-clear, reset-session and diagnostic actions available in a secondary action area.
- Do not expose cookies, raw tokens or other secrets in the UI.

### E. Find Land Records form
- Put the actual form inside one clean white surface with a clear heading and a small subtitle.
- Use consistent field rows with leading icons, labels above controls, 48–56 dp control height and comfortable spacing.
- District, Tehsil/Sub-Tehsil, Village, Jamabandi Year, Khasra and other controls must be rendered from the real parsed portal form fields.
- Cascading dropdowns must continue to use the portal's real options and current selected values. Do not hardcode sample districts/villages/years.
- Use a two-column layout only on sufficiently wide screens; on phones keep a single column.
- Keep the search-by selector as a compact segmented/chip row that can scroll horizontally.
- Keep owner name / Khewat / Khasra / other search input bound to the selected portal search mode.
- Use contextual placeholders and input types where safely inferable.
- Do not remove fields required by the actual portal form.

### F. CAPTCHA
- Render the CAPTCHA challenge in a dedicated, clearly separated security card.
- Display the actual CAPTCHA image/text prompt supplied by the portal, the input field, Refresh and Paste actions.
- Use a truthful “Live from portal” indicator only when the challenge was actually loaded from the portal.
- Do not auto-solve, bypass, hide or fabricate CAPTCHA. User must complete it.
- Ensure image scaling, contrast, and text entry are usable on narrow screens.
- Keep the session/token handling and refresh callbacks unchanged.

### G. Search action
- One prominent full-width gradient Search button with loading state and disabled state based on real form validity.
- The button must invoke the existing `onSubmitForm` flow, not a replacement or mock handler.
- Show concise inline validation near the relevant field if the portal requires a missing value. Do not display a separate progress checklist.

### H. Results
- Put Live Server Results in a distinct section below the form.
- Show result tables in polished cards with readable column headings, horizontal scrolling for wide tables and clear empty/loading/error states.
- Keep Save Result PDF, Nakal opening and parsed action links functional.
- Clearly distinguish live portal results, cached data, and imported local documents.
- Never fabricate result rows, record counts, owner names, or connection success.

## 4. Mandatory removal: “Required Steps” panel

The supplied screenshot shows a large “Required steps” checklist between the form fields and Search By/CAPTCHA. Remove this feature completely because it duplicates the form and adds unnecessary visual noise.

In `NativeLookupScreen.kt`:
- Remove the entire derived checklist/progress section that builds `steps`, `progressLine`, `stepRows` and calls `FetcherRequiredStepsCard`.
- Remove the now-unused `FetcherRequiredStepsCard` and `FetcherStepRowData` imports.
- Remove checklist-only calculations and helper functions if no longer referenced elsewhere (for example the checklist's per-field completion booleans and selected-option label helper).
- Preserve any field classification or validation values that are still required by the actual form, CAPTCHA, or Search button.
- Do not replace it with another checklist, numbered workflow, stepper, progress strip or “required items remaining” widget.
- Do not remove real portal validation. Missing required values should be indicated inline at the field or by the portal's real response.
- Remove obsolete checklist-only strings from `AppStrings.kt` only after confirming they have no remaining references. Do not mass-delete unrelated translations.
- Update tests that asserted the checklist; add a regression test that confirms the checklist is absent while the real fields, CAPTCHA and Search action remain visible.

## 5. AI Command Center

**Main source:** `app/src/main/java/com/example/ui/screens/AiAssistantScreen.kt`

Use the earlier eCourts AI screenshot's visual language, adapted to land records:
- Navy command header with AI identity, concise “Jamabandi AI” label and truthful service status.
- Main welcome card with a friendly assistant emblem/avatar, short explanation and a large uncluttered workspace.
- Quick actions: Fetch Nakal, Read Nakal, Compare Records, Ask About Nakal, Explain Mutation and Girdawari.
- Chat composer anchored above bottom navigation, with attachment/import affordance, multiline input and a clear send button.
- Conversation messages should have distinct assistant/user surfaces, readable typography, copy/share actions where already supported and clear loading/error states.
- If a user has selected/imported a Nakal, visibly identify the active document context.
- AI answers about records must cite or refer to the selected document's extracted content and clearly communicate uncertainty. Never imply legal certification or guaranteed ownership.
- AI tool calls must continue through the existing typed tool registry and approval policy. Do not add unrestricted arbitrary command execution.

## 6. Remaining app screens

Apply the same design system to all existing screens without removing functionality:

- **Web Portal / PortalScreen.kt:** preserve the WebView instance, portal cookies, CAPTCHA, navigation, downloads, popup handling and security policy. Add a clean native loading/error/toolbar treatment around the WebView only; do not inject redesign CSS into the official portal website or interfere with its forms.
- **HomeScreen.kt:** create a clear overview with a hero area, prominent Smart Fetch / AI actions, recent records and useful tools. All counts and recent items must come from real app state.
- **VaultScreen.kt:** polished document library with search, filters, file-type icons, preview/open/share/delete actions and clear empty state.
- **PdfReaderScreen.kt:** distraction-free document viewer with readable controls, page navigation, zoom and AI actions where already supported.
- **GuideScreen.kt / settings:** grouped settings cards, language and theme controls, backend configuration/diagnostics, privacy and about actions. Keep all existing settings functional.
- **StampDutyCalculatorScreen.kt:** clear input hierarchy, rate breakdown and result summary; preserve deterministic calculations and disclose assumptions.
- **Drawer and dialogs:** align radii, typography, button hierarchy and spacing with the new theme.

## 7. Shared component and theme system

Centralize reusable tokens in the existing theme files:
- Primary navy, royal blue, turquoise/cyan accent, pale blue surface, neutral ink, muted text, border and semantic success/warning/error.
- Standard card radii, field radii, spacing scale, elevations and touch-target sizes.
- Reusable section header, hero banner, status pill, field container, primary gradient button, empty state and error state.
- Avoid copy-pasted one-off gradients and arbitrary colors across screens.
- Check contrast in light and dark themes.
- Keep animations subtle, short and motion-accessibility aware.

## 8. Functional and accessibility constraints

- This is a visual redesign, not a data or backend rewrite.
- Preserve all current ViewModel callbacks, state flows, route IDs, portal parsing, WebView lifecycle, session management, CAPTCHA handling, PDF export, import, cache and persistence behavior.
- Never replace real repository/ViewModel operations with hardcoded sample data or fake success.
- Preserve all existing test tags or update tests in the same commit.
- All icon-only buttons need localized content descriptions.
- All controls must have accessible labels and minimum practical touch targets.
- Support narrow phones, large font scale, Hindi and English, portrait and landscape, light and dark modes.
- Avoid horizontal overflow, clipped text and keyboard overlap.
- Do not change application ID, signing configuration, backend endpoints, security allowlists or portal request logic as part of this UI task.

## 9. Implementation sequence

1. Audit current Compose screens, shared components, routes, callbacks and tests. Record existing behavior before editing.
2. Implement shared theme tokens and global app shell.
3. Redesign Smart Fetch hero, mode selector, module tiles and connection card.
4. Remove the Required Steps checklist completely and simplify the form flow.
5. Redesign dropdowns, search-by controls, CAPTCHA and Search action.
6. Redesign results, imported-document and error/loading states.
7. Redesign AI Command Center.
8. Apply the same design language to Home, Web Portal wrapper, Vault, PDF Reader, Calculator, Guide/Settings and Drawer.
9. Add/adjust Compose UI tests for checklist absence, core form visibility, mode switching, module selection, CAPTCHA actions, search callback, navigation, Hindi/English, dark mode and narrow-screen layout.
10. Run the complete project CI: web/backend tests, TypeScript checks, Android unit tests, Android lint, debug/release APK assembly, signing/metadata verification and release workflow. Fix every failure before declaring completion.

## 10. Acceptance criteria

- The whole app has a coherent premium navy/blue/turquoise visual identity based on the supplied references.
- Smart Fetch's first screen clearly prioritizes the form and search action.
- The “Required Steps” panel and its progress/checklist logic are gone.
- District → Tehsil → Village cascading selection still works using real portal data.
- Search-by mode, search value, CAPTCHA refresh/paste and Search continue to work.
- Official Portal, Local Import and Backend Fetch modes remain functional.
- Live results, cached results and imported records are never confused.
- AI Command Center includes the land-record quick actions and usable chat composer.
- No screen has clipped controls, unreadable Hindi text, broken navigation or keyboard-obscured inputs.
- Existing security and backend behavior remains unchanged.
- CI is green; the report identifies the exact successful workflow run and commit SHA.
