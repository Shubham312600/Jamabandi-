# Jamabandi Web Portal Page — Complete UI & Functional Implementation Specification

**Target:** Android Jamabandi app | **Environment:** Google AI Studio  
**Page:** Web Portal / Official Jamabandi Website  
**Reference:** The approved screenshot with a slim navy-blue/cyan app header and slim bottom navigation. The official Jamabandi website remains embedded and unchanged. Bottom tabs are **Home, Smart Fetch, AI, Settings**. AI replaces Vault.

## 1. Non-negotiable design rule

This screen has two separate layers:

1. **Native app shell:** slim header, WebView container, slim bottom navigation.
2. **Official portal:** existing Jamabandi website inside the existing WebView.

Redesign only the native app shell. Do not rebuild, restyle, recolor, translate, hide, or reposition the official website's own header, statistics, controls, footer, or links. Reuse the existing WebView, cookie/session handling, URL policy and navigation implementation. Do not create a second WebView or a second cookie store.

The WebView fills all available space between the native header and bottom navigation. The native bars must never cover website content or controls.

## 2. Visual design system

- Deep navy: `#06285F` / `#073B82`.
- Cyan accent: `#13D9F2`.
- Blue action accent: `#087FE0`.
- White/light neutral content background.
- Clean, premium Haryana utility aesthetic.
- Avoid oversized banners, large hero artwork, excessive glow, bulky cards or decorative content on this page.
- Give the embedded portal maximum vertical space.

### 2.1 Slim header

Target height: **64–72 dp**, excluding the Android status bar.

Left-to-right arrangement:
1. Hamburger icon.
2. Haryana emblem/app mark.
3. Thin vertical divider.
4. Two-line title: **Jamabandi** / **Haryana Land Record Documents**.
5. Home icon button.
6. Notification bell with a real unread-count badge.

Styling and behavior:
- Navy background with a subtle 1–2 dp cyan lower divider.
- White title; first line medium/semibold, subtitle smaller and muted.
- 12–16 dp horizontal padding.
- Minimum 48 × 48 dp touch targets.
- Use the approved app asset; do not imply government endorsement of the app.
- Notification badge is driven by real unread notifications; hide at zero and cap at `99+`.
- Header is shared across Home, Smart Fetch, Web Portal, AI and Settings.

### 2.2 WebView container

- Occupies all remaining height between header and bottom bar.
- White/light neutral background; optional subtle 1 dp boundary.
- No native hero banner or AI panel on this screen.
- WebView handles its own scrolling; avoid wrapping it in a competing vertical scroll container.
- Preserve responsive viewport behavior and portal footer access.
- Recalculate dimensions on orientation/inset changes without unnecessary page reloads.

### 2.3 Slim bottom navigation

Four equal-width destinations, in this exact order:

| Tab | Icon | Label | Destination |
|---|---|---|---|
| 1 | Home | Home | AI-first app Home |
| 2 | Lightning | Smart Fetch | Smart Fetch page |
| 3 | Sparkles | AI | AI Assistant |
| 4 | Settings | Settings | Settings page |

**Vault must be removed from the bottom navigation and replaced by AI.** Update labels, icons, route mapping, selected state, accessibility descriptions and tests.

Styling:
- Target height: 60–68 dp, excluding Android system navigation/gesture area.
- Navy background matching header.
- Icons 22–24 dp; labels 11–12 sp.
- Active tab: cyan icon/text and a compact underline or small pill.
- Inactive tabs: white/pale blue with lower emphasis.
- Do not use oversized glowing tiles.
- Respect system navigation insets; never draw over Android navigation controls.
- Keep the WebView viewport above this bar.

## 3. Header controls and behavior

### 3.1 Hamburger

- Opens the existing app navigation drawer from the left.
- Drawer overlays the WebView; dim the content behind it.
- Opening/closing must not reload the portal or discard its current form/page state.
- Close on close icon, outside tap or Android Back.
- Reuse the existing drawer and real routes. Suggested entries, only when implemented: Portal Home, Nakal, Intkal, Naksha, Refresh Session Token, Desktop Fit, Print, PDF, About App, Rate App, Share App, Privacy Policy.
- Do not show dead buttons or placeholder destinations.

### 3.2 Emblem and title

- Branding area; not a separate action unless the app already defines one.
- Keep the same branding and sizing on all top-level app pages.
- Do not represent the app as an official government application.

### 3.3 Header Home button

- Navigates to the app's AI-first Home page, not to a second portal WebView.
- Uses the single existing navigation controller/router.
- Preserves portal session and WebView state according to existing lifecycle policy.
- Bottom Home tab becomes selected when Home is the active destination.

### 3.4 Notification button

- Opens the actual app notification screen/panel.
- Supported notification examples: session expiry, fetch completion/failure, PDF export completion/failure, security/permission notices and user-enabled reminders.
- Badge count must come from real notification state, never a hard-coded number.
- A notification may deep-link to its related app page/result.
- If notifications are not implemented, hide the button or show a genuine empty state; do not fabricate alerts.

## 4. Embedded official Jamabandi website

### 4.1 URL and implementation

Initial URL: `https://jamabandi.nic.in/`

Use the current official-portal WebView and its existing cookie/session strategy. A successful WebView page load does not prove that a separate backend fetch service works.

### 4.2 Website content that must remain untouched

The reference page shows:
- Complaint/suggestion contact strip.
- Jamabandi heading and portal emblem.
- Portal's own hamburger menu.
- Hadbast number.
- Total Khewat, Khatauni and Khasra figures.
- Khasra selector.
- Record-availability notice.
- ROR hit statistics.
- Website links: Home, FAQ, Website Policies, Terms & Conditions, About Us, Contact Us and Help.
- Portal copyright footer.

All of these are website-owned. Render them from the live website; do not hard-code, replace or restyle them in native code.

Values visible in the screenshot (for example Hadbast `73`, Khewat `6143`, Khatauni `6451`, Khasra `13806`, and Khasra `1//17/1`) are examples only, never app defaults.

### 4.3 Website-owned controls

- The portal hamburger remains a WebView control.
- Khasra dropdown remains a website form control.
- Portal footer links remain clickable and follow portal navigation.
- Forms, counts, selectors and notices come from live portal content.
- Do not intercept these controls unless required for a documented security rule.

### 4.4 WebView navigation and security

- Keep approved official Jamabandi hosts inside the trusted WebView.
- Open unrelated external sites in the system browser or a safe external-link flow after user action.
- Require HTTPS for trusted portal navigation.
- Validate hostnames using exact matching or dot-boundary subdomain matching. Never use unsafe checks such as `host.endsWith("nic.in")`.
- Validate every redirect and popup destination.
- Block `javascript:`, `file:`, `content:`, `intent:` and unknown schemes unless a narrowly scoped reviewed handler is necessary.
- Do not expose privileged JavaScript bridges to arbitrary origins.
- Enable JavaScript/DOM storage only as required by the official portal.
- Disallow mixed content by default; enable Safe Browsing where supported.
- Disable file/content access unless a specific reviewed portal requirement exists.
- Apply the same origin policy to popup/new-window WebViews.
- Never bypass CAPTCHA, OTP, authentication, rate limits or portal restrictions.
- Never log cookies, CAPTCHA values, OTPs, auth tokens or sensitive record contents.
- Never bypass SSL/certificate errors.

## 5. Bottom navigation — exact behavior

### 5.1 Home
- Opens the AI-first app Home page.
- Home includes the approved AI dashboard and entry points such as Fetch Nakal, Read Nakal, Compare Records and Ask AI.
- Do not open a duplicate Activity/WebView unnecessarily.

### 5.2 Smart Fetch
- Opens the Smart Fetch page described in `Jamabandi_Smart_Fetch_Complete_Implementation_Plan.md`.
- Keeps the official portal search/fetch workflow separate from this WebView.
- Do not claim a live fetch succeeded unless the actual portal request succeeded and its result was validated.
- CAPTCHA/OTP must be completed by the user through the supported human-verification flow.

### 5.3 AI — replaces Vault
- Opens the AI Assistant & Nakal Intelligence page.
- Provides only implemented features, such as:
  - Ask questions about a selected Nakal.
  - Read/explain an imported or fetched Nakal.
  - Compare two selected records.
  - Explain Khewat, Khatauni, Khasra, Girdawari and mutation terms.
  - Call only allowlisted app tools through the typed tool registry and permission checks.
- Answers about a record must be grounded in the selected document or verified portal result. Show uncertainty when OCR/extraction confidence is low.
- AI must not invent official data or bypass portal controls.
- Remove Vault from bottom-tab route mapping. If a separate document Vault feature exists, it may remain elsewhere as a distinct feature, but not as a bottom tab.

### 5.4 Settings
- Opens the existing Settings page.
- Preserve implemented settings such as language, appearance, desktop-fit, PDF save folder, portal session reset and token refresh timer.
- Session reset uses the existing session manager and explains that the user may need to verify/sign in again.
- Reset-to-defaults requires confirmation and must not delete user documents or saved PDFs.

### 5.5 Selection and Android Back

- Exactly one bottom tab is selected at a time; derive selection from the current navigation destination.
- Back order:
  1. Close drawer/dialog/popup.
  2. If on Web Portal and WebView has history, navigate back within the WebView.
  3. Otherwise navigate to app Home.
  4. On Home, use the app's existing exit behavior.
- Do not unexpectedly exit while the WebView can navigate back.

## 6. Navigation map

Use existing route names/framework where available; do not create a parallel navigation system.

| Control | Action |
|---|---|
| Header hamburger | Open app drawer |
| Header Home | App Home |
| Header notification bell | Notifications/panel |
| Bottom Home | App Home |
| Bottom Smart Fetch | Smart Fetch |
| Bottom AI | AI Assistant |
| Bottom Settings | Settings |
| Portal hamburger | Website-owned menu inside WebView |
| Portal Khasra selector | Website-owned form control |
| Portal footer links | Website-owned navigation |
| Drawer Portal Home | Existing WebView navigates to approved portal home |
| Drawer Nakal/Intkal/Naksha | Existing supported module route |
| Drawer Print/PDF | Existing print/PDF workflow |

If a route is not implemented, do not present it as a working action. Connect it to the real feature or omit it.

## 7. Architecture and integration

### 7.1 Reuse before creating

Before editing, inspect the repository and identify:
- Existing Web Portal screen/WebView.
- Header and bottom navigation components.
- Navigation graph/router and drawer.
- Cookie/session manager.
- Portal URL policy and redirect handling.
- Notification state/repository.

Reuse existing components and services. Do not duplicate WebView, cookie jar, session store, portal client or navigation state. This is primarily a UI-shell and navigation integration task; do not rewrite the portal fetch engine.

### 7.2 Responsibilities

- **App shell:** status/system insets, compact header, content host, compact bottom bar.
- **Navigation controller:** single source of truth for current destination.
- **Portal WebView screen:** WebView lifecycle, page history, loading/error state.
- **Portal session manager:** cookies/session lifecycle and controlled refresh.
- **Portal URL policy:** initial URL, link, redirect and popup validation.
- **Notification repository:** actual notification list and unread count.
- **AI screen/ViewModel:** AI assistant features, separate from WebView.
- **Settings screen/ViewModel:** existing settings and persistence.

Use the project's existing architecture (Compose/XML/Fragments and current navigation library). Do not introduce a new architecture solely for this change.

### 7.3 Suggested destination model

If the project needs an explicit route model, use an equivalent of:

```kotlin
sealed interface AppDestination {
    data object Home : AppDestination
    data object SmartFetch : AppDestination
    data object WebPortal : AppDestination
    data object AiAssistant : AppDestination
    data object Settings : AppDestination
    data object Notifications : AppDestination
}
```

Adapt to existing route names rather than duplicating destinations.

### 7.4 WebView lifecycle

- Keep one WebView instance for the portal destination where feasible.
- Preserve cookies through the existing CookieManager/session implementation.
- Avoid reloads caused by recomposition or tab redraw.
- Release resources when the owning screen is permanently removed.
- Handle renderer process death with a safe recovery/reload action.
- Do not restore authenticated content after session reset.
- Tab changes must not create duplicate portal sessions.

## 8. Loading, failure and offline states

**Loading**
- Keep header and bottom navigation visible.
- Use a subtle progress line or compact indicator.
- Stop progress on page completion or terminal error.

**Offline**
- Message: `No internet connection. Check your connection and try again.`
- Provide Retry.
- Do not present stale content as live.

**Portal timeout/unavailable**
- Message: `The Jamabandi portal is not responding right now. Please try again later.`
- Provide Retry and, if implemented, Open in Browser.
- Do not claim the portal is globally unavailable based on one device's failure.

**SSL/security error**
- Stop loading. Never bypass certificate validation.
- Show a clear security error and retry option.

**HTTP error**
- Show a recoverable error; do not treat an error page as a successful portal load.

**Retry**
- User-triggered or bounded by a safe retry policy.
- No infinite reload loop.
- Never automatically replay a state-changing POST after an uncertain network failure.

## 9. Accessibility and responsive behavior

- Minimum 48 dp touch targets.
- Content descriptions for hamburger, Home, notifications and each bottom tab.
- Expose selected tab state to accessibility services.
- Maintain strong contrast and support Hindi/English.
- Support system font scaling without header overlap.
- Ellipsize the subtitle only when necessary.
- Support small/large screens, landscape, cutouts and gesture navigation.
- Keep bars compact on tablets/landscape; let WebView use available width.

## 10. Implementation phases

### Phase 1 — Audit
Inspect existing WebView, routes, app shell, drawer, session/cookies, URL policy and notification state. List files to modify.

### Phase 2 — Shared app shell
Implement the slim shared header and four-item bottom navigation. Replace Vault with AI in labels, icons, routes, selection and accessibility. Apply system insets.

### Phase 3 — Web Portal integration
Place the existing WebView between the bars. Preserve website rendering, controls, links, scroll and session. Ensure drawer overlay does not reload the page.

### Phase 4 — Header actions
Connect hamburger to the drawer, Home to app Home, and notification icon to real notification state. Remove dead/placeholder actions.

### Phase 5 — Tab navigation
Connect Home, Smart Fetch, AI and Settings. Verify selected state, Back behavior and WebView restoration. Avoid duplicate Activities/WebViews.

### Phase 6 — Reliability/security
Verify HTTPS/host/redirect policy, external links, SSL handling, no CAPTCHA bypass and safe logging.

### Phase 7 — Visual QA
Compare actual device screenshots with the approved reference. Tune heights, spacing, typography, icon alignment and insets. Confirm the official portal itself is unchanged and receives maximum screen space.

## 11. Acceptance criteria

### Design
- [ ] Header is slim, navy/cyan and shared across app pages.
- [ ] Bottom bar is slim and visually consistent with header.
- [ ] Tabs are exactly Home, Smart Fetch, AI, Settings.
- [ ] Vault is absent from bottom navigation.
- [ ] WebView gets maximum available height.
- [ ] No oversized app-created banner on this page.
- [ ] Native bars do not overlap portal content.

### Website preservation
- [ ] Official Jamabandi website remains embedded.
- [ ] Website's own styling and layout are unchanged.
- [ ] Portal menu, Khasra selector and footer links remain usable.
- [ ] Website content comes from the live portal, not hard-coded screenshot values.

### Functionality
- [ ] Hamburger opens/closes the app drawer.
- [ ] Header Home opens app Home.
- [ ] Notification icon opens real notifications or is hidden if unsupported.
- [ ] Bottom Home, Smart Fetch, AI and Settings open the correct destinations.
- [ ] AI replaces Vault in all bottom-nav mappings.
- [ ] Back closes overlays before navigating.
- [ ] Tab changes do not needlessly reload WebView.

### Reliability/security
- [ ] Offline and timeout states are clear and recoverable.
- [ ] SSL errors are never bypassed.
- [ ] Host and redirect validation use safe hostname boundaries.
- [ ] Untrusted pages cannot invoke privileged native APIs.
- [ ] CAPTCHA/OTP remain user-completed.
- [ ] Sensitive cookies, tokens and record data are not logged.

### Tests
- [ ] Unit tests cover route mapping and selected-tab state.
- [ ] UI tests cover all four bottom tabs.
- [ ] UI test confirms AI is present and Vault absent.
- [ ] UI test covers drawer open/close.
- [ ] WebView test verifies official URL load and navigation policy.
- [ ] Device test covers scrolling, portal controls, Back, rotation and gesture insets.
- [ ] Relevant test suites and CI build pass.

## 12. Explicit non-goals

Do not:
- Rebuild the Jamabandi website in native Android UI.
- Change the website's own header, statistics, Khasra control, portal footer or website links.
- Hard-code values visible in the screenshot.
- Add fake connection indicators, records or notifications.
- Claim backend fetch works merely because WebView loads.
- Bypass CAPTCHA, OTP, authentication or portal restrictions.
- Remove security validation to make navigation appear to work.
- Add Vault as a bottom tab.
- Make the native header or bottom navigation tall.

## 13. Required implementation delivery report

After implementation, report:
1. Exact files changed.
2. Existing components reused and new components created.
3. Actual route mappings for Home, Smart Fetch, AI and Settings.
4. Confirmation Vault was removed from bottom navigation.
5. Confirmation official website remains embedded and unchanged.
6. WebView security policy retained or improved.
7. Tests actually executed and their results.
8. CI run URL and actual status.
9. Any incomplete item and its reason.

Do not claim completion unless build, tests and device checks support it.
