# Jamabandi AI Assistant --- Home Page Chat Integration & UI Restructuring

## 1. Objective

Make the **main Jamabandi Home page the primary AI chat screen**.

Users must be able to start a conversation, continue an existing
conversation, switch Gemini models, open chat history, and access
AI-related tools directly from the Home page.

The separate AI Assistant redirect page must no longer be the
destination for normal AI chatting. Its useful functionality should be
integrated into the Home page instead of making users leave the main
screen.

This is a functional implementation requirement, not merely a visual
redesign.

## 2. Final Home Page Layout

Keep the existing Jamabandi branding and overall light-blue visual
direction:

1.  Existing status bar and Jamabandi header.
2.  Jamabandi AI Assistant information card with Online status.
3.  A compact feature-tab row:
    -   Chat
    -   Nakal
    -   AI Tools
    -   Recent Activity
4.  A compact Gemini model selector on the left and a Chat History
    action on the right.
5.  The active chat conversation, using the remaining available vertical
    space.
6.  A message composer anchored immediately above the existing bottom
    navigation.
7.  Existing bottom navigation:
    -   Home
    -   Smart Fetch
    -   Web Portal
    -   Settings

The chat area should be clean and visually integrated into the page. Do
not wrap the whole conversation in a large, heavy, separately bordered
AI Assistant panel.

## 3. Feature Tabs and Tap Behaviour

### 3.1 Chat

**Purpose:** Main conversation view and default Home-page state.

**When tapped:** - Show the active AI conversation in the Home page. -
Keep the message composer available at the bottom of the chat area. -
Allow the user to send a new message and receive the AI response in the
same screen. - Do not redirect to a separate AI Assistant page.

### 3.2 Nakal

**Purpose:** Provide the existing Nakal-related AI functionality.

**When tapped:** - Open or activate the existing Nakal tools/workflow
within the integrated Home-page experience. - Preserve the current Nakal
functionality and its existing validation, fetching, and result
handling. - Do not replace working Nakal logic with a visual-only
placeholder.

### 3.3 AI Tools

**Purpose:** Provide access to the existing AI tools.

**When tapped:** - Show the available AI tools in the Home-page content
area or an appropriately compact in-page panel. - Each tool must invoke
its real existing action. - Preserve tool-specific inputs, outputs,
errors, and loading states. - Do not send the user to the old AI
Assistant redirect page merely to access these tools.

### 3.4 Recent Activity

**Purpose:** Replace the former Memory tab and provide access to
previously completed or generated activity.

**When tapped:** - Open the Recent Activity view/list. - Show relevant
previous activity, including Nakal records and their available status,
village/details, and date/time. - Let the user open an activity item to
view its corresponding result/details using the existing result-opening
flow. - Provide an appropriate empty state when there is no activity. -
Provide loading and error states where required.

**Important:** Recent Activity is a compact tab/action in the feature
row. Do not restore the large Recent Activity card that was previously
displayed below the composer.

## 4. Gemini Model Selector

Place a small, compact Gemini selector directly below the feature tabs,
aligned to the left.

**Visual requirements:** - Use a compact pill/dropdown control. -
Display the currently selected provider/model in a short label. -
Include a dropdown arrow. - Do not use a large row of model chips or
horizontally overflowing model buttons.

**When tapped:** - Open a dropdown or compact selection menu containing
the Gemini models that are actually configured and supported by the
app. - Selecting a model updates the model used for subsequent AI
requests. - Clearly indicate the currently selected model. - Close the
menu after selection.

**Conversation requirements:** - Switching models must not clear the
current conversation. - Preserve the existing conversation context and
message history when switching models. - Do not claim a model is
available unless it is supported by the current API/configuration. -
Handle unavailable models and API errors with clear feedback.

## 5. Chat History Action

Place **Chat History** on the same horizontal row as the Gemini
selector, aligned to the right.

**Visual requirements:** - Use a simple clock/history icon, the text
`Chat History`, and a small arrow. - Keep it visually lightweight; it
must not become a large card or button. - Keep the Gemini selector on
the left and Chat History on the right.

**When tapped:** - Open the existing conversation-history screen,
drawer, or compact history panel. - Display previously saved
conversations with useful titles and dates where available. - Selecting
a conversation restores that conversation in the Home-page chat area. -
Starting a new conversation must not silently delete older
conversations. - Preserve conversation history according to the app's
existing persistence mechanism.

Do not confuse **Chat History** with **Recent Activity**: - Chat History
contains AI conversations. - Recent Activity contains app
operations/results such as Nakal activity.

## 6. Chat Conversation Area

The main content area between the selector/history row and the composer
is the actual AI conversation.

Requirements: - Display user and assistant messages with clear visual
distinction. - Support long conversations with vertical scrolling. -
Keep the latest message visible when appropriate, without forcing the
user to lose their scroll position while reading older messages. - Show
timestamps or message status where already supported. - Show a
typing/loading indicator while the assistant is responding. - Display
useful error and retry states when a request fails. - Support the app's
existing Hindi, English, and Hinglish interaction capability. - Preserve
existing message rendering, attachments, and response features where
supported.

The conversation area must use available screen space rather than
leaving a large empty region or placing the chat inside an oversized
floating card.

## 7. Message Composer --- Fix the Floating Search Bar

The message composer must not float in the middle of the screen.

**Required placement:** - Anchor the composer to the bottom of the
Home-page chat content. - Position it immediately above the existing
bottom navigation. - Keep it visible while the conversation messages
scroll. - Respect system insets, keyboard visibility, and the bottom
navigation height. - When the keyboard opens, move or resize the
chat/composer layout correctly so the composer is not hidden behind the
keyboard. - When the keyboard closes, restore the normal layout.

**Composer controls:** - Attachment button on the left, if the existing
attachment feature is supported. - Text input in the centre. - Send
button on the right. - Use a compact rounded input design consistent
with the existing light-blue theme.

**Interaction:** - Tapping the input focuses it and opens the
keyboard. - Sending a message submits it to the currently selected
Gemini model. - Prevent accidental duplicate submissions while a request
is in progress. - Clear the input only after the message has been
accepted for sending, following the app's existing send/error
behaviour. - Keep the composer usable for long text and multiline input.

Do not implement the composer as a detached floating search bar
positioned arbitrarily over the page.

## 8. Remove and Replace the Old UI Elements

  -----------------------------------------------------------------------
  Existing element                    Required change
  ----------------------------------- -----------------------------------
  Separate AI Assistant redirect page Stop using it as the primary chat
  as the normal chat destination      destination. Integrate its useful
                                      chat functionality into Home.

  Large Recent Activity card below    Remove it from the Home layout.
  the composer                        

  Memory tab in the feature row       Replace it with Recent Activity.

  Large model-selection chip rows     Replace them with one compact
                                      Gemini dropdown.

  Missing or oversized Chat History   Add a lightweight clock icon +
  control                             `Chat History` text + arrow beside
                                      the Gemini selector.

  Floating composer/search bar in the Replace it with a composer anchored
  middle of the screen                immediately above bottom
                                      navigation.

  Heavy border surrounding the entire Remove it; integrate the chat
  AI chat section                     naturally into the Home background.
  -----------------------------------------------------------------------

### Important distinction about Memory

The Memory tab is replaced by Recent Activity in this Home-page feature
row. Do not accidentally label Chat History as Memory.

If the app has existing Memory functionality or stored memory data, do
not delete that data or silently remove its underlying implementation as
part of this UI change. Only change the requested Home-page tab
placement/label and preserve other functionality unless a separate
requirement explicitly authorizes its removal.

## 9. Main Page Must Become the AI Chat Destination

This is the central architectural and navigation requirement.

-   Home is the default entry point for the integrated AI experience.
-   The Home page must render the chat interface directly.
-   Tapping the AI Assistant entry point from any existing location
    should navigate to Home and activate the Chat tab, rather than
    opening the old separate redirect page.
-   If the user is already on Home, tapping Chat should activate the
    chat view without reloading or losing the current conversation.
-   Returning to Home should restore the current conversation state
    where appropriate.
-   Existing deep links or navigation references to the old AI Assistant
    page should be updated safely.
-   Do not leave duplicate AI chat implementations that can drift out of
    sync.
-   Reuse existing AI service, Gemini configuration, authentication,
    message models, persistence, attachment handling, and error handling
    wherever possible.
-   Remove obsolete redirect/navigation code only after verifying that
    no other feature depends on it.

The old page's useful capabilities should be integrated into Home; this
is not permission to discard working functionality.

## 10. Layout, Responsiveness, and Visual Quality

-   Preserve the Jamabandi identity, header, blue/white palette, and
    existing bottom navigation.
-   Use responsive sizing based on the available device height and
    width.
-   Avoid horizontal overflow in the feature tabs and model selector.
-   Keep all important controls reachable on smaller Android screens.
-   Make the chat message list independently scrollable.
-   Keep the composer above bottom navigation and account for the
    Android keyboard and system bars.
-   Avoid unnecessary nested cards, thick borders, excessive shadows,
    and large empty gaps.
-   Do not make the composer appear as a floating search bar in the
    centre of the page.
-   Maintain readable text, accessible touch targets, and clear
    selected/pressed states.

## 11. State and Persistence Requirements

Preserve and correctly manage: - Current conversation ID. - Current
conversation messages. - Selected Gemini model. - Conversation
history. - Loading and sending state. - Current Home feature tab. -
Attachment state, if supported. - Recent Activity records and their
result references.

Navigating between Home tabs must not accidentally erase the current
conversation. Switching Gemini models must not erase messages. Opening a
historical conversation must load that conversation rather than append
it to an unrelated conversation.

Persist data using the app's existing storage/backend architecture. Do
not introduce a second, conflicting persistence system.

## 12. Implementation and Safety Constraints

1.  Inspect the existing repository, navigation, Home page, AI Assistant
    page, Gemini integration, and persistence before editing.
2.  Reuse existing working components and services where practical.
3.  Do not rewrite unrelated screens or replace the whole project.
4.  Do not create fake AI responses, fake model options, dummy history
    entries, or buttons that do nothing.
5.  Do not expose API keys or credentials in the UI, logs, or
    client-side source.
6.  Preserve authentication and existing API security.
7.  Keep error, loading, empty, and offline states functional.
8.  Do not delete Memory data or historical conversations as a side
    effect of replacing the tab.
9.  Update relevant tests and documentation.
10. Report any feature that cannot be completed because its existing
    backend/API support is missing; do not mark it complete based only
    on its appearance.

## 13. Verification Checklist

### Home and navigation

-   [ ] Home opens with the Chat tab active.
-   [ ] AI Assistant entry points navigate to Home's Chat tab.
-   [ ] Normal chatting does not open the separate redirect page.
-   [ ] Existing Home, Smart Fetch, Web Portal, and Settings navigation
    still works.

### Feature tabs

-   [ ] Chat displays the active conversation.
-   [ ] Nakal opens the real existing Nakal workflow.
-   [ ] AI Tools opens and invokes real supported tools.
-   [ ] Recent Activity opens the activity list.
-   [ ] Recent Activity items open their corresponding results.
-   [ ] No large Recent Activity card appears below the composer.

### Gemini and history

-   [ ] Gemini selector is compact and opens a dropdown.
-   [ ] Only supported/configured models are listed.
-   [ ] Selecting a model changes subsequent requests.
-   [ ] Switching models preserves the current conversation.
-   [ ] Chat History is visible beside the Gemini selector.
-   [ ] Chat History opens saved AI conversations.
-   [ ] Selecting a saved conversation restores its messages.

### Composer and chat layout

-   [ ] Composer is anchored immediately above bottom navigation.
-   [ ] Composer does not float in the middle of the screen.
-   [ ] Keyboard opening does not hide the composer.
-   [ ] Chat messages scroll independently.
-   [ ] Long messages and multiline input work.
-   [ ] Send/loading/error/retry states work.
-   [ ] No overlap with system bars or bottom navigation.

### Regression and quality

-   [ ] Existing AI authentication and Gemini API integration still
    work.
-   [ ] Existing attachments continue to work where supported.
-   [ ] No conversation or activity data is unintentionally deleted.
-   [ ] Small and large Android screens are checked.
-   [ ] Relevant automated tests, build, and lint checks pass.
-   [ ] Device/emulator-only behaviour is clearly identified if it
    cannot be verified in automated tests.

## 14. Definition of Done

The work is complete only when the **Home page itself is the functional
AI chat screen**, the old redirect page is no longer used for ordinary
chatting, and the integrated experience includes:

-   Chat, Nakal, AI Tools, and Recent Activity tabs.
-   A compact Gemini model dropdown.
-   A lightweight Chat History action beside it.
-   A scrollable conversation area.
-   A composer fixed above bottom navigation, correctly handling the
    keyboard.
-   Preserved conversation/model state and existing AI functionality.
-   No large Recent Activity card and no oversized bordered chat
    container.

A screenshot that merely resembles this layout is not sufficient. All
visible controls must perform their specified actions using the existing
real application functionality.
