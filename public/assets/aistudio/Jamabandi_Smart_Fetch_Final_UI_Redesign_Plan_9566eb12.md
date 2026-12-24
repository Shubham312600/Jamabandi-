# Jamabandi Smart Fetch UI Redesign — Final Layout Specification

**Repository:** `Shubham312600/Jamabandi-`  
**Platform:** Android  
**Screen:** Smart Fetch  
**Implementation environment:** Google AI Studio

## 1. Objective

Update the existing Smart Fetch screen to match the approved reference layout. The module selector must sit **directly below the Portal Connection card and above Search Parameters**.

This is a real layout reorder, not a visual-only mockup. Preserve the existing data, state, navigation, search handlers, validation and portal connection logic.

## 2. Mandatory final section order

Below the existing Jamabandi header, render these sections in exactly this top-to-bottom order:

1. **Portal Connection**
2. **Select a module to fetch**
3. **Search Parameters**
4. **Search Records** primary action

Do not put Search Parameters above the module selector. Do not put the module selector above Portal Connection.

## 3. Remove unwanted controls

Completely remove the following from the Smart Fetch screen:

- **Official Portal** button.
- **Local Import** button.
- The source-selection row/container that holds those buttons.
- The **“No Physical visit is required”** information banner/card, if it remains in the screen.
- Any spacer, reserved height, divider or blank gap that exists only for the removed controls.

Do not merely hide the buttons while retaining their layout space. Remove the corresponding screen-level UI and obsolete spacing. Do not delete unrelated portal/import features or navigation elsewhere in the application.

## 4. Preserve the Jamabandi header

Keep the current header unchanged:
- Hamburger/navigation drawer action.
- Jamabandi emblem and title.
- Haryana Land Record Documents subtitle.
- Home action.
- Notification action.
- Existing header artwork and status/system bar behavior.

Do not redesign the header as part of this task.

## 5. Section 1 — Portal Connection

Place the existing Portal Connection card immediately below the header.

Preserve:
- Heading: **Portal connection**
- Live connection status badge.
- Portal identity: **WEB-HALRIS Haryana | Jamabandi.nic.in**
- Session status and explanatory text.
- Existing expand/collapse interaction, if implemented.
- Existing accessibility semantics.

**Data integrity requirement:** Never hardcode a green “Connected” badge or “Session active and ready to fetch data” message. Show those states only after the existing backend/session checker confirms them. Continue to display accurate not-checked, connecting, disconnected, timeout and error states where applicable. Do not change backend connectivity behavior as part of this UI task.

## 6. Section 2 — Select a module to fetch

Move the existing module selector so it appears immediately below Portal Connection.

Keep all four existing modules:
- **Jamabandi Nakal**
- **Nakal Verification**
- **Khasra Girdawari**
- **Mutation (Intkal)**

Requirements:
- Preserve each module's existing ID, action, availability and navigation/fetch behavior.
- Preserve the selected module across recompositions and ordinary layout changes.
- Make the selected module visually distinct using the existing blue selection treatment.
- Keep module tiles evenly spaced, with readable labels and icons.
- Support horizontal scrolling on narrow devices if all four tiles do not fit.
- Do not clip tile labels or icons.
- Do not invent availability or make an unsupported module appear functional.

The section heading should remain **Select a module to fetch:**.

## 7. Section 3 — Search Parameters

Place Search Parameters immediately below the module selector.

Preserve all existing search controls and behavior:
- District selector, including existing Hindi prompt/label.
- Search By options: **Khewat**, **Khatauni** and **Khasra**.
- Existing dependent inputs and selection logic.
- Existing validation and error messages.
- Existing selected values and state.

Layout guidance:
- Keep the Search Parameters title and search icon.
- Make the district selector use the available card width.
- Keep the three Search By choices in one row when space allows.
- On narrow screens, allow safe horizontal scrolling or wrapping; never clip controls.
- Maintain accessible touch targets and readable text.
- Do not clear the district, search type or entered values merely because the composable recomposes or the layout is reordered.

## 8. Section 4 — Search Records

Place the existing **Search Records** primary button directly below Search Parameters.

Preserve:
- Existing click handler and real search request/navigation.
- Validation before submission.
- Loading and disabled states.
- Error, timeout and empty-result handling.
- Any existing progress indicator.

Do not replace the real action with a mock/demo handler. Do not allow a search with incomplete or invalid required parameters.

## 9. Bottom navigation

Keep the existing bottom navigation unchanged and in this exact order:

1. Home
2. Smart Fetch
3. Web Portal
4. Settings

Smart Fetch must remain selected on this screen. Do not add a fifth tab or change tab destinations. Preserve the existing navigation implementation and styling.

Ensure the scrollable content has sufficient bottom inset/padding so Search Records and other content are not hidden behind the bottom navigation or Android system navigation bar.

## 10. Visual design and responsive behavior

Use the existing Jamabandi soft-blue and white visual language:
- Pale blue screen background and subtle blue accents.
- White/light cards with soft borders, rounded corners and restrained shadows.
- Deep blue headings and icons.
- Green only for a genuinely confirmed connected state.
- Consistent card margins, padding and vertical spacing.

Implementation requirements:
- Use one vertically scrollable content column below the fixed header.
- Keep consistent horizontal margins and vertical gaps between the four sections.
- Remove obsolete top padding/spacers left by the deleted source row and banner.
- Avoid overlapping cards, clipping, excessive empty space and content hidden behind fixed navigation.
- Respect status-bar, display cutout, gesture/navigation-bar and bottom-navigation insets.
- Verify on compact and large Android screens and with increased font/display scaling.
- Keep the existing header and bottom navigation fixed if that is how the current screen works; only the content region should scroll.

## 11. Google AI Studio implementation prompt

Paste this prompt into Google AI Studio:

> Inspect the existing Jamabandi Android repository and identify the current Smart Fetch screen composable, state holders, connection-status source, module selector, search controls and Search Records handler. Modify the existing screen in place. Do not create a duplicate screen, redesign unrelated screens or replace working behavior with mock data.
>
> Implement this exact top-to-bottom content order below the existing Jamabandi header:
>
> 1. Portal Connection card.
> 2. Select a module to fetch.
> 3. Search Parameters card.
> 4. Search Records primary button.
>
> The module selector must be directly below Portal Connection and directly above Search Parameters. This ordering is mandatory.
>
> Completely remove the Official Portal and Local Import buttons and their entire source-selection row/container from this Smart Fetch screen. Remove the “No Physical visit is required” information banner if it is present. Remove all reserved height, spacers and blank gaps belonging only to these removed elements; do not simply hide them.
>
> Preserve the Jamabandi header and the exact bottom navigation: Home, Smart Fetch, Web Portal, Settings. Preserve all four module choices and their current behavior: Jamabandi Nakal, Nakal Verification, Khasra Girdawari and Mutation (Intkal). Preserve the district selector, Khewat/Khatauni/Khasra options, dependent fields, current values, validation and the actual Search Records action.
>
> Preserve the real Portal Connection status logic. Never hardcode “Connected” or “Session active”; show these only when confirmed by the existing connection/session checker. Keep accurate loading, disconnected, timeout and error states.
>
> Retain the app's soft-blue visual theme, accessible touch targets, responsive cards, horizontal module scrolling on narrow screens and correct Android system insets. Keep the content vertically scrollable and ensure it is not obscured by bottom navigation.
>
> Do not change backend fetching, authentication, official embedded Web Portal internals, app version, signing configuration or unrelated features. Add or update UI tests to verify the section order, removal of the two source buttons and information banner, retained module/search behavior, real connection-state rendering and unchanged bottom navigation. Run relevant tests and the Android build. Fix failures and report exact files changed and actual verification results. Do not claim success unless the commands/build have completed successfully.

## 12. Acceptance checklist

- [ ] Portal Connection is the first content card below the header.
- [ ] Module selector is directly below Portal Connection.
- [ ] Search Parameters is directly below the module selector.
- [ ] Search Records is below Search Parameters.
- [ ] Official Portal button is completely removed from Smart Fetch.
- [ ] Local Import button is completely removed from Smart Fetch.
- [ ] Their source-selection row and unused layout space are removed.
- [ ] “No Physical visit is required” banner is removed if present.
- [ ] All four module options remain present and functional.
- [ ] District, Khewat, Khatauni and Khasra controls remain functional.
- [ ] Existing selections and entered values survive recomposition/layout changes.
- [ ] Connection status reflects the actual connection/session state.
- [ ] Search validation, request, loading and error behavior remain intact.
- [ ] Bottom navigation remains Home / Smart Fetch / Web Portal / Settings.
- [ ] No content is clipped or obscured by system bars or bottom navigation.
- [ ] No unrelated screen, backend, authentication or Web Portal behavior changed.
- [ ] UI tests pass.
- [ ] Android build completes successfully.

---

**Critical ordering rule:** `Portal Connection → Module Selector → Search Parameters → Search Records`. The module selector must remain between Portal Connection and Search Parameters exactly as in the approved reference.
