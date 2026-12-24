# Jamabandi AI Assistant --- Home Chat UI and Interaction Specification

**Document type:** UI restructuring and functional implementation
specification\
**Platform:** Jamabandi Android application

## 1. Objective

Make the **Jamabandi Home page the primary AI chat screen**. Users must
be able to chat with Gemini, switch models, open saved conversations,
access Nakal and AI tools, view recent activity, and expand the chat to
full screen without navigating to a separate AI Assistant redirect page.

This is a functional implementation specification, not merely a visual
mock-up.

## 2. Final Home page layout

Preserve the existing Jamabandi branding, header, light-blue visual
theme, AI Assistant information card, and bottom navigation.

Arrange the Home page in this order:

1.  Android status bar.
2.  Jamabandi header with menu, logo/title, Home shortcut, and
    notifications.
3.  AI Assistant information card and Online status.
4.  Compact feature tabs: **Chat, Nakal, AI Tools, Recent Activity**.
5.  Compact control row: **Gemini dropdown on the left → Chat History →
    Full Screen at the far right**.
6.  Scrollable conversation area.
7.  Message composer anchored immediately above bottom navigation.
8.  Existing bottom navigation: Home, Smart Fetch, Web Portal, Settings.

The conversation should blend into the Home background. Do not surround
the entire chat with a large, heavy bordered card.

## 3. Feature tabs and tap behaviour

### Chat

-   Default selected tab when Home opens.
-   Displays the active AI conversation.
-   Allows sending and receiving messages directly on Home.
-   Must not redirect to the old separate AI Assistant page.

### Nakal

-   Opens or activates the existing Nakal workflow within the Home
    experience.
-   Preserves real fetching, validation, result display, and error
    handling.
-   Allows users to open generated Nakal results through the existing
    result flow.
-   Must not be a decorative or dummy button.

### AI Tools

-   Displays the app's existing supported AI tools in the Home content
    area or a compact in-page panel.
-   Each tool must invoke its real action and preserve its inputs,
    outputs, loading, and error states.
-   Must not send users to the old AI Assistant redirect page.

### Recent Activity

-   Opens the activity list/view.
-   Shows available app operations and generated results, including
    Nakal records, with status, village/details, and date/time where
    available.
-   Allows an activity item to open its associated result.
-   Includes proper empty, loading, and error states.
-   This is a compact tab. **Do not restore the large Recent Activity
    card** formerly shown below the composer.

## 4. Gemini model selector

**Position:** Left side of the compact control row, directly below the
feature tabs.

**Appearance:** A small rounded dropdown/pill showing Gemini identity, a
short `Gemini` label, and a dropdown arrow. Do not use large model chips
or a large model-selection panel.

**When tapped:** 1. Open a compact dropdown. 2. List only Gemini models
actually supported by the app's current configuration/API. 3. Mark the
currently selected model. 4. Selecting a model changes the model used
for subsequent AI requests. 5. Close the dropdown after selection.

**State requirements:** - Switching models must not clear the current
conversation. - Preserve conversation ID and message history. - Preserve
context using the app's existing conversation mechanism where
supported. - Do not list unsupported models. - Show clear feedback for
unavailable models or API errors.

## 5. Chat History action

**Position:** Immediately to the right of Gemini and before Full Screen.

**Appearance:** A lightweight history/clock icon, the text
`Chat History`, and a small right arrow. It must not become a large
card.

**When tapped:** 1. Open the saved-conversation history screen, drawer,
or compact panel. 2. Show saved AI conversations with titles and dates
where available. 3. Let the user select a conversation. 4. Restore the
selected conversation's messages and conversation identity in the Home
chat area. 5. Allow return to the active conversation without deleting
or overwriting older conversations.

**Important distinction:** - Chat History = saved AI conversations. -
Recent Activity = app operations/results such as Nakal activity.

Do not merge these data sets or confuse their labels.

## 6. Full Screen button

**Position:** At the far right of the compact control row, immediately
after Chat History.

**Appearance:** Compact rounded-square or pill button with a clear
expand icon (four outward-facing arrows), consistent with the
blue-and-white theme.

**When tapped:** - Expand the AI chat into a full-screen chat view. -
Use the available display area for the conversation and composer. - Hide
normal Home-only elements while expanded: Jamabandi header, AI Assistant
information card, feature tabs, Gemini/Chat History control row, and
bottom navigation. - Keep the conversation and composer visible. -
Provide a clear close/restore control in full-screen mode. - Tapping
close/restore returns to the normal Home layout.

**State requirements:** - Do not start a new conversation when entering
or leaving full screen. - Preserve conversation ID, messages, selected
Gemini model, and unsent draft where practical. - Avoid unnecessary
scroll-position resets. - Respect Android system bars and keyboard
insets. - Ensure usability on smaller devices.

## 7. Conversation area

The conversation area is the main Home-page chat surface.

-   Distinguish user and assistant messages visually.
-   Support vertical scrolling for long conversations.
-   Keep the latest message visible after sending/receiving when the
    user is already near the bottom.
-   Do not force-scroll when the user is reading older messages.
-   Show timestamps/status where supported.
-   Show a typing/loading indicator during generation.
-   Provide useful error and retry states.
-   Preserve Hindi, English, and Hinglish support.
-   Preserve existing message rendering and supported attachment
    features.

Use the available height between the control row and composer. Avoid
large empty regions caused by incorrect fixed sizing.

## 8. Message composer and floating-bar correction

The composer must **not float in the middle** of the screen.

**Normal Home mode:** - Anchor it immediately above the existing bottom
navigation. - Keep it visible while the message list scrolls
independently. - Include the existing attachment control if supported, a
text field, and send button. - Use a compact rounded design consistent
with the theme.

**Keyboard behaviour:** - Tapping the field focuses it and opens the
keyboard. - Resize/move the chat layout so the composer stays visible
above the keyboard. - Avoid overlap with system bars, keyboard, or
bottom navigation. - Restore the normal layout when the keyboard closes.

**Sending behaviour:** - Send through the currently selected Gemini
model. - Prevent duplicate sends while a request is in progress. -
Follow existing safe input-clearing/error behaviour. - Support multiline
and long text where appropriate.

In full-screen mode, anchor the composer to the bottom of the chat view
and keep it above the keyboard. It must not cover messages or be hidden
behind system UI.

## 9. Changes made to the previous UI

  -----------------------------------------------------------------------
  Previous element                    Final change
  ----------------------------------- -----------------------------------
  Separate AI Assistant redirect page Home becomes the primary AI chat
  used for normal chatting            destination.

  Large Recent Activity card below    Removed from Home.
  the composer                        

  Memory tab                          Replaced with Recent Activity.

  Large Gemini model-chip rows        Replaced with one compact Gemini
                                      dropdown.

  Chat History control                Added a lightweight icon + text +
  absent/oversized                    arrow action.

  Floating composer/search bar in the Replaced with a composer anchored
  middle                              above bottom navigation.

  Heavy border around the whole chat  Removed; chat blends into the Home
  area                                background.

  Full Screen button initially before Repositioned to the far right,
  Chat History                        after Chat History.
  -----------------------------------------------------------------------

Replacing the Memory tab is a UI change only. Do not delete existing
memory data or remove underlying memory functionality unintentionally.

## 10. Navigation and integration

This is the central requirement: **Home itself must be the AI chat
destination.**

-   Home opens with Chat active.
-   Any existing AI Assistant entry point navigates to Home and
    activates Chat, rather than opening the old separate page.
-   Selecting Chat while already on Home must not reload the screen or
    clear the conversation.
-   Returning to Home restores the active conversation where
    appropriate.
-   Update old navigation references/deep links safely.
-   Avoid two independent chat implementations.
-   Reuse existing Gemini/API service, authentication, message models,
    persistence, attachments, and error handling.
-   Remove obsolete redirect code only after checking that no other
    feature depends on it.

Integrate the old page's useful capabilities; do not discard working
functionality.

## 11. State and persistence

Preserve and correctly manage: - Current conversation ID and messages. -
Selected Gemini model. - Saved conversation history. - Current Home
feature tab. - Loading/sending state. - Message draft where practical. -
Attachment state where supported. - Recent Activity records and result
references. - Full-screen/normal layout state.

Switching tabs, models, conversations, or full-screen mode must not
accidentally erase the active conversation. Use the existing
storage/backend architecture; do not create a conflicting second
persistence system.

## 12. Visual and responsive requirements

-   Preserve Jamabandi branding and the light-blue/white visual
    direction.
-   Keep existing header and bottom navigation.
-   Keep four feature tabs readable on narrow screens.
-   Keep Gemini, Chat History, and Full Screen in the specified order;
    use responsive spacing/compact layout if needed.
-   Do not allow controls to overlap or clip.
-   Make message history independently scrollable.
-   Keep the composer above bottom navigation in normal mode and above
    system UI in full-screen mode.
-   Avoid unnecessary borders, nested cards, excessive shadows, and
    large empty gaps.
-   Maintain accessible touch targets, contrast, and selected/pressed
    states.

## 13. Implementation constraints

1.  Inspect the repository, Home screen, old AI Assistant page,
    navigation, Gemini integration, and persistence before editing.
2.  Reuse existing working services/components where practical.
3.  Do not rewrite unrelated screens or replace the project.
4.  Do not create fake AI responses, fake model options, dummy history,
    or nonfunctional buttons.
5.  Do not expose API keys or credentials in UI, logs, or client source.
6.  Preserve authentication and API security.
7.  Keep loading, error, empty, offline, and retry states functional.
8.  Do not delete conversations, memory data, or activity records as a
    side effect.
9.  Update relevant tests and documentation.
10. Report functionality that cannot be completed because required
    API/backend support is missing.

## 14. Verification checklist

### Home and navigation

-   [ ] Home opens with Chat active.
-   [ ] AI Assistant entry points open Home's Chat tab.
-   [ ] Normal chat does not redirect to the old separate page.
-   [ ] Home, Smart Fetch, Web Portal, and Settings still work.

### Feature tabs

-   [ ] Chat displays and sends messages.
-   [ ] Nakal opens the real existing workflow.
-   [ ] AI Tools invoke supported real actions.
-   [ ] Recent Activity opens the activity list.
-   [ ] Activity items open associated results.
-   [ ] Large Recent Activity card is absent.

### Gemini and Chat History

-   [ ] Gemini dropdown is compact and on the left.
-   [ ] Only supported models are listed.
-   [ ] Model selection affects subsequent requests.
-   [ ] Model switching preserves the conversation.
-   [ ] Chat History is immediately to the right of Gemini.
-   [ ] Chat History restores saved conversations.
-   [ ] Chat History and Recent Activity remain distinct.

### Full Screen

-   [ ] Full Screen is at the far right, after Chat History.
-   [ ] Tapping it expands the chat.
-   [ ] Home-only header, tabs, control row, and bottom navigation are
    hidden while expanded.
-   [ ] Close/restore returns to normal Home.
-   [ ] Conversation and selected model are preserved.

### Composer and layout

-   [ ] Composer is anchored above bottom navigation in normal mode.
-   [ ] Composer is anchored above system UI in full-screen mode.
-   [ ] Composer never floats in the middle.
-   [ ] Keyboard does not cover composer.
-   [ ] Chat scrolls independently.
-   [ ] Narrow screens do not clip/overlap controls.
-   [ ] Send, loading, error, and retry states work.

### Regression

-   [ ] Gemini authentication/API integration still works.
-   [ ] Supported attachments still work.
-   [ ] No conversation, memory, or activity data is unintentionally
    deleted.
-   [ ] Relevant tests, lint, and builds pass.
-   [ ] Emulator/device-only behaviour is identified if not verified
    automatically.

## 15. Definition of done

Complete only when Home is the real AI chat screen, the old redirect
page is no longer used for ordinary chatting, and all feature tabs work.

The compact control row must be in this exact order:

**Gemini dropdown (left) → Chat History → Full Screen (far right).**

The conversation must scroll independently, and the composer must stay
anchored above bottom navigation and behave correctly with the keyboard.
Existing AI functionality and stored data must be preserved.

A screenshot that merely resembles the design is not sufficient. Every
visible control must perform its specified action using the
application's real functionality.
