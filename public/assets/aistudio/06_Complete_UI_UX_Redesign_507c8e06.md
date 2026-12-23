# JAMABANDI — PART 6: COMPLETE UI/UX REDESIGN

**Repository:** `Shubham312600/Jamabandi-`  
**Design direction:** Premium, trustworthy Haryana land-record utility; blue/turquoise accents; clean surfaces and strong hierarchy.

## Mission
Redesign the existing app, not just create mockups. Preserve all real workflows and data behavior.

## Inspect first
Run the app where possible; inventory navigation, screens, dialogs, drawers, forms, reusable components, theme tokens, English/Hindi layouts and all visible controls. Capture current screenshots when possible. Do not change areas based on ambiguous markings; clarify if needed.

## Design system
Define consistent color, typography, spacing, radius, elevation, icon, divider, focus and light/dark theme tokens. Use restrained color, strong contrast and consistent components. Avoid excessive gradients, oversized cards, decorative lines and unnecessary animation.

## Screens
Review and improve Home/dashboard, drawer/bottom navigation, services directory, lookup forms, portal WebView, CAPTCHA/session area, search/results, Vault/PDF viewer, Stamp Duty calculator, guide/glossary and settings. Improve loading, empty, error and offline states. Do not add duplicate screens unnecessarily.

## Functional requirements
Every visible control must work. Loading reflects real work and stops on cancel/completion. Forms preserve appropriate state; validation identifies fields; prevent accidental double-submit; distinguish live/cached/offline; confirm destructive actions; ensure keyboard/back/system bars work. No fake loading or success.

## Accessibility/responsive/localization
Support TalkBack semantics, logical focus, touch targets, font scaling, narrow/large screens and tablets where supported. Avoid clipped Hindi. Check keyboard-open layouts and color contrast. Audit every user-facing string; no hardcoded English on Hindi screens; use existing localization architecture; verify dates, numbers, units and long labels.

## Performance and tests
Avoid expensive main-thread work and unnecessary recomposition. Use lazy lists for large collections and efficient previews. Add/update Compose UI tests for navigation, forms, validation, dialogs, loading/errors, language, theme and accessibility. Capture before/after screenshots where possible.

## Acceptance and report
Coherent design, no inert or removed controls, existing workflows preserved, both languages readable, small screens/font scaling supported. Create `docs/PART_6_UI_UX_REDESIGN_REPORT.md` with screen inventory, tokens, screenshots, tests and remaining work.
