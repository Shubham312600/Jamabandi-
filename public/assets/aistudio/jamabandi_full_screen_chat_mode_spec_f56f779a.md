# Jamabandi AI Assistant --- Full-Screen Chat Mode Specification

**Document type:** UI and functional implementation specification\
**Platform:** Jamabandi Android application\
**Feature:** Full-screen mode for the Home-page AI chat

## 1. Objective

When the user taps the **Full Screen** button in the Home-page AI chat
control row, the app must switch to the compact full-screen chat layout
described in this document.

The supplied full-screen design is the target appearance for the
expanded chat mode. It is not a separate page or a new chat
implementation. It is an expanded presentation of the same Home-page AI
conversation.

The full-screen mode removes the Jamabandi AI Assistant information card
and the feature-tab row to create more room for the conversation. The
remaining controls move upward to occupy the freed space.

## 2. Full-screen layout

In full-screen mode, arrange the screen in this order:

1.  Android status bar.
2.  Existing Jamabandi header, including menu, logo/title, Home
    shortcut, and notifications.
3.  Compact feature/action row:
    -   Chat
    -   Nakal
    -   AI Tools
    -   Recent Activity
4.  Compact chat-control row:
    -   Gemini model dropdown on the left.
    -   Chat History action to its right.
    -   Full Screen/restore control at the far right.
5.  Scrollable AI conversation area.
6.  Message composer anchored above the existing bottom navigation.
7.  Existing bottom navigation:
    -   Home
    -   Smart Fetch
    -   Web Portal
    -   Settings.
8.  Android system navigation area, respecting device insets.

### Elements hidden in full-screen mode

Hide these Home-page elements while full-screen mode is active:

-   The large **Jamabandi AI Assistant** information card containing the
    robot image, description, and Online badge.
-   The large/standard Home-page spacing reserved for that information
    card.
-   Any extra content or decorative container that belongs only to the
    normal Home presentation and is not needed for chat.

Do not hide the Jamabandi header, compact feature/action row, Gemini
selector, Chat History, Full Screen/restore control, composer, or bottom
navigation in this specified design.

## 3. Full Screen button --- tap behaviour

**Location:** Far right of the compact control row, after Chat History.

When the user taps the Full Screen button in normal Home chat mode:

1.  Activate full-screen chat mode.
2.  Hide the Jamabandi AI Assistant information card.
3.  Remove the vertical space previously occupied by that card.
4.  Move the feature/action row upward so it sits directly below the
    Jamabandi header.
5.  Keep the feature/action row compact and visible.
6.  Keep the Gemini, Chat History, and Full Screen controls visible in
    the same row.
7.  Expand the conversation area into the newly available vertical
    space.
8.  Keep the message composer anchored above the bottom navigation.
9.  Preserve the active conversation and all current UI state.

The transition should be smooth and should not cause the screen to
reload or create a new conversation.

## 4. Control order and behaviour

### 4.1 Feature/action row

Keep these actions in this order:

1.  **Chat**
    -   Activates the current AI conversation.
    -   Shows the message thread and composer.
    -   Does not navigate to a separate AI Assistant page.
2.  **Nakal**
    -   Opens or activates the existing Nakal workflow.
    -   Must use the real existing functionality, validation, fetching,
        and result handling.
3.  **AI Tools**
    -   Opens the existing supported AI tools.
    -   Each tool must perform its real action and show its actual
        result, loading, and error states.
4.  **Recent Activity**
    -   Opens the activity list containing available app operations and
        generated results, such as Nakal records.
    -   Allows the user to open an activity item and view its associated
        result.
    -   Must not restore the large Recent Activity card that was removed
        from the Home layout.

These actions should remain compact and usable in full-screen mode. On
narrow devices, use responsive sizing or horizontal scrolling rather
than allowing buttons to overlap or clip.

### 4.2 Gemini selector

**Position:** Left side of the control row.

When tapped: - Open a compact dropdown of Gemini models actually
supported by the app configuration/API. - Indicate the currently
selected model. - Apply a newly selected model to subsequent requests. -
Close the dropdown after selection.

Changing models must not clear the current conversation or its messages.

### 4.3 Chat History

**Position:** Immediately to the right of Gemini and before the Full
Screen/restore control.

When tapped: - Open saved AI conversations. - Show titles and dates
where available. - Let the user select a conversation. - Restore the
selected conversation in the same Home chat experience. - Keep Chat
History distinct from Recent Activity.

### 4.4 Full Screen/restore control

In full-screen mode, the control must remain visible at the far right of
the control row.

-   Use an appropriate restore/exit-full-screen icon or clearly
    distinguishable toggle state.
-   Tapping it exits full-screen mode and restores the normal Home
    layout.
-   Do not navigate away from Home.
-   Do not create a new conversation or clear the current messages.

## 5. Conversation area

The conversation area must use the additional space created by hiding
the AI Assistant information card.

Requirements: - Display user and assistant messages with clear visual
distinction. - Support vertical scrolling for long conversations. - Keep
the latest message visible after sending/receiving when the user is
already near the bottom. - Do not force-scroll when the user is reading
older messages. - Show timestamps and delivery status where supported. -
Show a typing/loading indicator while Gemini is responding. - Show
useful error and retry states. - Preserve supported Hindi, English, and
Hinglish interactions. - Preserve existing message rendering and
supported attachments.

Do not leave the former information-card area as an empty gap. The
conversation layout should expand to use the available height.

## 6. Message composer

The composer must remain anchored immediately above the bottom
navigation.

It should contain the existing supported controls: - Attachment button
on the left. - Message input in the centre. - Microphone control if
voice input is already supported. - Send button on the right.

Behaviour: - Tapping the input focuses it and opens the keyboard. - The
composer remains visible above the keyboard. - The message list resizes
and scrolls independently. - Sending submits to the currently selected
Gemini model. - Prevent duplicate sends while a request is in
progress. - Preserve the existing attachment and voice-input behaviour
where supported. - Do not position the composer as a floating bar in the
middle of the screen.

When the keyboard closes, restore the full-screen layout without losing
the conversation or draft.

## 7. Exiting full-screen mode

When the user taps the restore/exit-full-screen control:

1.  Deactivate full-screen mode.
2.  Restore the Jamabandi AI Assistant information card in its normal
    Home position.
3.  Restore the standard Home-page spacing and layout.
4.  Keep the feature/action row in its normal position below the
    information card.
5.  Keep Gemini, Chat History, and Full Screen in their normal control
    row.
6.  Preserve the same active conversation, selected Gemini model,
    message history, and draft where practical.
7.  Keep the user on Home.

The normal Home layout should be restored without reinitializing the AI
session or re-fetching messages unnecessarily.

## 8. State preservation

Entering and exiting full-screen mode must preserve:

-   Current conversation ID.
-   Current conversation messages.
-   Selected Gemini model.
-   Chat History data.
-   Current selected feature/action tab.
-   Message draft where practical.
-   Attachment state where supported.
-   Loading/sending state where safe to retain.
-   Conversation scroll position where practical.

Full-screen mode is a layout state, not a separate chat session.

## 9. Responsive layout and Android behaviour

-   Support different Android screen sizes and aspect ratios.
-   Respect status-bar, navigation-bar, display-cutout, and keyboard
    insets.
-   Keep all controls reachable and avoid clipped labels.
-   Ensure the feature/action row adapts to narrow screens.
-   Keep the conversation list independently scrollable.
-   Keep the composer above the bottom navigation and keyboard.
-   Avoid excessive empty space, unnecessary borders, or oversized
    cards.
-   Maintain the existing Jamabandi light-blue/white visual identity and
    readable contrast.
-   Use accessible touch targets and clear selected/pressed states.

## 10. Relationship to normal Home chat mode

The full-screen mode is an expanded version of the existing Home chat.

  -----------------------------------------------------------------------
  Element                 Normal Home mode        Full-screen chat mode
  ----------------------- ----------------------- -----------------------
  Jamabandi header        Visible                 Visible

  AI Assistant            Visible                 Hidden
  information card                                

  Feature/action row      Visible below           Visible directly below
                          information card        header

  Gemini selector         Visible                 Visible

  Chat History            Visible                 Visible

  Full Screen control     Enter full-screen       Restore/exit
                                                  full-screen

  Conversation            Visible                 Expanded into freed
                                                  space

  Composer                Anchored above bottom   Anchored above bottom
                          navigation              navigation

  Bottom navigation       Visible                 Visible
  -----------------------------------------------------------------------

Do not create a second AI chat page or duplicate conversation state for
full-screen mode.

## 11. Implementation constraints

1.  Inspect the existing Home layout, AI chat components, navigation,
    Gemini service, and state management before editing.
2.  Implement full-screen mode as a state/layout change within the
    existing Home chat experience.
3.  Reuse the existing conversation component, Gemini/API service,
    authentication, message models, persistence, and attachment
    handling.
4.  Do not create fake messages, fake model options, dummy history, or
    nonfunctional controls.
5.  Do not expose API keys or credentials in the UI, logs, or
    client-side source.
6.  Preserve existing security and authentication.
7.  Do not delete conversations, memory data, or Recent Activity
    records.
8.  Do not reload the entire Home page when toggling full-screen mode.
9.  Update relevant tests and documentation.
10. Clearly report any behaviour that cannot be implemented because
    required backend/API support is missing.

## 12. Verification checklist

### Entering full-screen mode

-   [ ] Tapping Full Screen activates the expanded layout.
-   [ ] AI Assistant information card is hidden.
-   [ ] Space occupied by the card is reclaimed.
-   [ ] Feature/action row moves directly below the Jamabandi header.
-   [ ] Gemini, Chat History, and Full Screen controls remain visible.
-   [ ] Conversation area expands into the available space.
-   [ ] Composer remains anchored above bottom navigation.
-   [ ] No blank gap remains where the information card was.

### Controls

-   [ ] Chat activates the current conversation.
-   [ ] Nakal opens the real existing workflow.
-   [ ] AI Tools invoke supported real actions.
-   [ ] Recent Activity opens the actual activity list.
-   [ ] Gemini dropdown lists only supported models.
-   [ ] Model switching preserves the conversation.
-   [ ] Chat History restores saved conversations.
-   [ ] Full Screen control changes to a restore/exit action in expanded
    mode.

### Exiting full-screen mode

-   [ ] Tapping restore returns to normal Home layout.
-   [ ] AI Assistant information card reappears.
-   [ ] Feature/action row returns to its normal position.
-   [ ] Current conversation and selected model are preserved.
-   [ ] No unnecessary reload or duplicate conversation is created.

### Composer and device behaviour

-   [ ] Composer remains above bottom navigation.
-   [ ] Keyboard does not cover the composer.
-   [ ] Message list scrolls independently.
-   [ ] Long conversations remain usable.
-   [ ] Small screens do not clip or overlap controls.
-   [ ] Status and navigation system insets are respected.

### Regression

-   [ ] Existing Gemini API/authentication continues to work.
-   [ ] Existing supported attachments and voice input continue to work.
-   [ ] Chat History and Recent Activity remain separate.
-   [ ] No saved data is unintentionally deleted.
-   [ ] Relevant tests, lint, and builds pass.
-   [ ] Emulator/device-only behaviour is identified if not verified
    automatically.

## 13. Definition of done

The feature is complete when tapping the Full Screen button transforms
the existing Home chat into the compact expanded layout:

-   The Jamabandi AI Assistant information card is hidden.
-   The feature/action row moves up to directly below the Jamabandi
    header.
-   Gemini remains on the left.
-   Chat History remains to its right.
-   Full Screen/restore remains at the far right.
-   The conversation expands into the available space.
-   The composer remains anchored above bottom navigation.
-   The same conversation and selected model survive entering and
    exiting full-screen mode.
-   Tapping restore returns to the normal Home layout.

The supplied full-screen screenshot is the visual reference for this
expanded mode. Functional behaviour and state preservation are
mandatory; matching the screenshot alone is not sufficient.
