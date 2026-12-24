package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.data.portal.CaptchaTokenState
import com.example.data.portal.FormRadioGroup
import com.example.data.portal.FormRadioOption
import com.example.data.portal.FormSelectField
import com.example.data.portal.FormSubmitButton
import com.example.data.portal.FormTextField
import com.example.data.portal.NativePortalPage
import com.example.data.portal.PortalSection
import com.example.data.portal.SelectOption
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.NativeLookupUiState
import com.example.ui.components.AboutAppDialog
import com.example.ui.components.AppBottomDestination
import com.example.ui.components.DrawerAction
import com.example.ui.components.JamabandiAppHeader
import com.example.ui.components.JamabandiBottomNav
import com.example.ui.components.JamabandiSwipeDrawerOverlay
import com.example.ui.components.NotificationsDialog
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.components.formatUnreadBadgeCount
import com.example.ui.screens.NativeLookupScreen
import com.example.ui.theme.JamabandiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Part 6 UI/UX Redesign Compose smoke tests.
 * Verifies shared navigation chrome, accessibility descriptions, light/dark themes,
 * bilingual EN/HI string rendering, and privacy disclosure dialogs.
 */
class UiRedesignComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bottomNavHasFourExactTabsWithoutVaultAndSwitchesSelection() {
        var selectedRoute = "portal"
        val strings = stringsFor(AppLanguage.ENGLISH)
        val destinations = listOf(
            AppBottomDestination("home", strings.navHomeTab, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            AppBottomDestination("lookup", strings.navLookup, Icons.Filled.Bolt, Icons.Outlined.Bolt, "nav_lookup"),
            AppBottomDestination("portal", strings.navPortal, Icons.Filled.Public, Icons.Outlined.Public, "nav_portal"),
            AppBottomDestination("guide", strings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_guide")
        )

        composeRule.setContent {
            JamabandiTheme(darkTheme = false) {
                JamabandiBottomNav(
                    destinations = destinations,
                    currentRoute = selectedRoute,
                    onSelectDestination = { selectedRoute = it }
                )
            }
        }

        composeRule.onNodeWithTag("nav_portal").assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithText("Smart Fetch").assertIsDisplayed()
        composeRule.onNodeWithText("Web Portal").assertIsDisplayed()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Vault").assertDoesNotExist()
        composeRule.onNodeWithText("AI").assertDoesNotExist()
        composeRule.onNodeWithTag("nav_home").performClick()
        assertEquals("home", selectedRoute)
        composeRule.onNodeWithTag("nav_lookup").performClick()
        assertEquals("lookup", selectedRoute)
        composeRule.onNodeWithTag("nav_portal").performClick()
        assertEquals("portal", selectedRoute)
        composeRule.onNodeWithTag("nav_guide").performClick()
        assertEquals("guide", selectedRoute)
    }

    @Test
    fun headerButtonsExposeLocalizedContentDescriptionsAndHideZeroBadge() {
        assertNull(formatUnreadBadgeCount(0))
        assertNull(formatUnreadBadgeCount(-2))
        assertEquals("1", formatUnreadBadgeCount(1))
        assertEquals("99", formatUnreadBadgeCount(99))
        assertEquals("99+", formatUnreadBadgeCount(120))

        val strings = stringsFor(AppLanguage.HINDI)
        var homeClicked = false
        var menuClicked = false
        var notificationsClicked = false

        composeRule.setContent {
            JamabandiTheme(darkTheme = true) {
                JamabandiAppHeader(
                    title = strings.headerTitle,
                    subtitle = strings.headerSubtitle,
                    canNavigateBack = true,
                    backContentDescription = strings.headerBackDesc,
                    homeContentDescription = strings.headerHomeDesc,
                    menuContentDescription = strings.headerMenuDesc,
                    notificationsContentDescription = strings.headerNotificationsDesc,
                    unreadNotificationsCount = 0,
                    onBackClick = {},
                    onHomeClick = { homeClicked = true },
                    onMenuClick = { menuClicked = true },
                    onNotificationsClick = { notificationsClicked = true }
                )
            }
        }

        composeRule.onNodeWithText(strings.headerTitle).assertIsDisplayed()
        composeRule.onNodeWithText(strings.headerSubtitle).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(strings.headerHomeDesc).assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription(strings.headerMenuDesc).assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription(strings.headerNotificationsDesc).assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("header_notifications_badge").assertDoesNotExist()
        assertTrue(homeClicked)
        assertTrue(menuClicked)
        assertTrue(notificationsClicked)
    }

    @Test
    fun notificationsDialogShowsHonestEmptyState() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var dismissed = false

        composeRule.setContent {
            JamabandiTheme(darkTheme = false) {
                NotificationsDialog(
                    strings = strings,
                    notifications = emptyList(),
                    onClearAll = {},
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithTag("notifications_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText(strings.notificationsEmptyTitle).assertIsDisplayed()
        composeRule.onNodeWithText(strings.notificationsClose).performClick()
        assertTrue(dismissed)
    }

    @Test
    fun privacyPolicyAndAboutDialogsRenderAndDismissCleanly() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var privacyDismissed = false

        composeRule.setContent {
            JamabandiTheme(darkTheme = true) {
                PrivacyPolicyDialog(
                    strings = strings,
                    onDismiss = { privacyDismissed = true }
                )
            }
        }

        composeRule.onNodeWithText(strings.privacyPolicyTitle).assertIsDisplayed()
        composeRule.onNodeWithText(strings.privacyPolicyClose).performClick()
        assertTrue(privacyDismissed)

        var aboutDismissed = false
        composeRule.setContent {
            JamabandiTheme(darkTheme = false) {
                AboutAppDialog(
                    strings = strings,
                    onDismiss = { aboutDismissed = true }
                )
            }
        }

        composeRule.onNodeWithText(strings.aboutDialogTitle).assertIsDisplayed()
        composeRule.onNodeWithText(strings.aboutCloseButton).performClick()
        assertTrue(aboutDismissed)
    }

    @Test
    fun smartFetchOmitsRequiredStepsChecklistAndRendersCaptchaCardWhenPresent() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val samplePage = NativePortalPage(
            currentUrl = PortalSection.NAKAL.officialUrl,
            formActionUrl = PortalSection.NAKAL.officialUrl,
            pageTitle = "Jamabandi Nakal",
            hiddenFields = emptyMap(),
            selectFields = listOf(
                FormSelectField(
                    name = "ctl00\$ddldname",
                    id = "ddldname",
                    label = "Select District",
                    options = listOf(SelectOption("", "Choose District", selected = true)),
                    selectedValue = "",
                    triggersPostBack = false
                )
            ),
            radioGroups = emptyList(),
            textFields = listOf(
                FormTextField(
                    name = "ctl00\$txtCaptcha",
                    id = "txtCaptcha",
                    label = "CAPTCHA",
                    value = "",
                    placeholder = "Enter CAPTCHA",
                    isCaptchaField = true
                )
            ),
            submitButtons = listOf(
                FormSubmitButton(
                    name = "ctl00\$btnSearch",
                    value = "Search",
                    label = "Search"
                )
            ),
            captchaImageBytes = null,
            captchaImageUrl = null,
            captchaTextPrompt = "TEST42",
            tables = emptyList(),
            actionLinks = emptyList(),
            serverNotice = null
        )
        composeRule.setContent {
            JamabandiTheme(darkTheme = false) {
                NativeLookupScreen(
                    strings = strings,
                    uiState = NativeLookupUiState(
                        section = PortalSection.NAKAL,
                        targetUrl = PortalSection.NAKAL.officialUrl,
                        page = samplePage
                    ),
                    captchaTokenState = CaptchaTokenState(),
                    syncTokenRemainingSeconds = null,
                    presets = emptyList(),
                    isExportingPdf = false,
                    onEnsureLoaded = {},
                    onSelectModule = {},
                    onReloadPage = {},
                    onSelectDropdownOption = { _, _ -> },
                    onSelectRadioOption = { _, _ -> },
                    onTextValueChanged = { _, _ -> },
                    onRefreshCaptcha = {},
                    onResetSessionToken = {},
                    onResyncApi = {},
                    onClearDropdownCache = {},
                    onSubmitForm = {},
                    onExportPdf = {},
                    onOpenInWebView = { _, _ -> },
                    onOpenActionLink = {},
                    onSelectFetchMode = {},
                    onRunDiagnostics = {},
                    onImportDocument = { _, _, _ -> },
                    onClearImportedDocument = {},
                    onShowMessage = {}
                )
            }
        }

        composeRule.onNodeWithTag("lookup_cascading_steps_hint").assertDoesNotExist()
        composeRule.onNodeWithText("Required steps", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithTag("lookup_captcha_section").assertIsDisplayed()
        composeRule.onNodeWithText("Official Portal").assertDoesNotExist()
        composeRule.onNodeWithText("Local Import").assertDoesNotExist()
        composeRule.onNodeWithText("No Physical visit", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun smartFetchFollowsMandatoryOrderAndHonestConnectionState() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val livePage = NativePortalPage(
            currentUrl = PortalSection.NAKAL.officialUrl,
            formActionUrl = PortalSection.NAKAL.officialUrl,
            pageTitle = "Jamabandi Nakal",
            hiddenFields = mapOf("__VIEWSTATE" to "mock_state_for_test"),
            selectFields = listOf(
                FormSelectField(
                    name = "ctl00\$ddldname",
                    id = "ddldname",
                    label = "Select District",
                    options = listOf(
                        SelectOption("", "-- जिला चुने --", selected = true),
                        SelectOption("01", "Ambala", selected = false)
                    ),
                    selectedValue = "",
                    triggersPostBack = false
                )
            ),
            radioGroups = listOf(
                FormRadioGroup(
                    name = "ctl00\$rblSearchBy",
                    label = "Search By",
                    options = listOf(
                        FormRadioOption("khewat", "Khewat", checked = true, triggersPostBack = false),
                        FormRadioOption("khatauni", "Khatauni", checked = false, triggersPostBack = false),
                        FormRadioOption("khasra", "Khasra", checked = false, triggersPostBack = false)
                    ),
                    selectedValue = "khewat"
                )
            ),
            textFields = emptyList(),
            submitButtons = listOf(
                FormSubmitButton(
                    name = "ctl00\$btnSearch",
                    value = "Search",
                    label = "Search"
                )
            ),
            captchaImageBytes = null,
            captchaImageUrl = null,
            tables = emptyList(),
            actionLinks = emptyList(),
            serverNotice = null
        )
        var selectedModule: PortalSection? = null

        // Case 1: No active session cookie -> NEVER show "Connected" or "Session active"
        composeRule.setContent {
            JamabandiTheme(darkTheme = false) {
                NativeLookupScreen(
                    strings = strings,
                    uiState = NativeLookupUiState(
                        section = PortalSection.NAKAL,
                        targetUrl = PortalSection.NAKAL.officialUrl,
                        page = livePage
                    ),
                    captchaTokenState = CaptchaTokenState(hasActiveSessionCookie = false),
                    syncTokenRemainingSeconds = null,
                    presets = emptyList(),
                    isExportingPdf = false,
                    onEnsureLoaded = {},
                    onSelectModule = { selectedModule = it },
                    onReloadPage = {},
                    onSelectDropdownOption = { _, _ -> },
                    onSelectRadioOption = { _, _ -> },
                    onTextValueChanged = { _, _ -> },
                    onRefreshCaptcha = {},
                    onResetSessionToken = {},
                    onResyncApi = {},
                    onClearDropdownCache = {},
                    onSubmitForm = {},
                    onExportPdf = {},
                    onOpenInWebView = { _, _ -> },
                    onOpenActionLink = {},
                    onSelectFetchMode = {},
                    onRunDiagnostics = {},
                    onImportDocument = { _, _, _ -> },
                    onClearImportedDocument = {},
                    onShowMessage = {}
                )
            }
        }

        // Exact mandatory vertical section order
        val portalTop = composeRule.onNodeWithTag("smart_fetch_portal_connection_card").fetchSemanticsNode().boundsInRoot.top
        val moduleTop = composeRule.onNodeWithTag("smart_fetch_module_selector_card").fetchSemanticsNode().boundsInRoot.top
        val paramsTop = composeRule.onNodeWithTag("smart_fetch_search_parameters_card").fetchSemanticsNode().boundsInRoot.top
        val searchTop = composeRule.onNodeWithTag("smart_fetch_search_records_button").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Portal Connection ($portalTop) must be above Module Selector ($moduleTop)", portalTop < moduleTop)
        assertTrue("Module Selector ($moduleTop) must be above Search Parameters ($paramsTop)", moduleTop < paramsTop)
        assertTrue("Search Parameters ($paramsTop) must be above Search Records ($searchTop)", paramsTop < searchTop)

        // Removed source buttons & banner must not exist
        composeRule.onNodeWithText("Official Portal").assertDoesNotExist()
        composeRule.onNodeWithText("Local Import").assertDoesNotExist()
        composeRule.onNodeWithTag("fetch_mode_official").assertDoesNotExist()
        composeRule.onNodeWithTag("fetch_mode_assisted").assertDoesNotExist()
        composeRule.onNodeWithText("No Physical visit", substring = true, ignoreCase = true).assertDoesNotExist()

        // Honest unconfirmed state must not claim Connected or Session active
        composeRule.onNodeWithText("Connected").assertDoesNotExist()
        composeRule.onNodeWithText("Session active and ready to fetch data").assertDoesNotExist()
        composeRule.onNodeWithText("Not checked").assertIsDisplayed()
        composeRule.onNodeWithText("WEB-HALRIS Haryana | Jamabandi.nic.in").assertIsDisplayed()

        // All 4 core modules present and selectable
        composeRule.onNodeWithText("Jamabandi Nakal").assertIsDisplayed()
        composeRule.onNodeWithText("Nakal Verification").assertIsDisplayed()
        composeRule.onNodeWithText("Khasra Girdawari").assertIsDisplayed()
        composeRule.onNodeWithText("Mutation (Intkal)").assertIsDisplayed().performClick()
        assertEquals(PortalSection.MUTATION, selectedModule)

        // Search Parameters controls present
        composeRule.onNodeWithText("Search Parameters").assertIsDisplayed()
        composeRule.onNodeWithText("Select District").assertIsDisplayed()
        composeRule.onNodeWithText("Khewat").assertIsDisplayed()
        composeRule.onNodeWithText("Khatauni").assertIsDisplayed()
        composeRule.onNodeWithText("Khasra").assertIsDisplayed()
        composeRule.onNodeWithText("Search Records").assertIsDisplayed()
    }

    @Test
    fun smartFetchShowsConnectedOnlyWhenConfirmedSessionActive() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val livePage = NativePortalPage(
            currentUrl = PortalSection.NAKAL.officialUrl,
            formActionUrl = PortalSection.NAKAL.officialUrl,
            pageTitle = "Jamabandi Nakal",
            hiddenFields = mapOf("__VIEWSTATE" to "live_state"),
            selectFields = emptyList(),
            radioGroups = emptyList(),
            textFields = emptyList(),
            submitButtons = emptyList(),
            captchaImageBytes = null,
            captchaImageUrl = null,
            tables = emptyList(),
            actionLinks = emptyList(),
            serverNotice = null
        )
        composeRule.setContent {
            JamabandiTheme(darkTheme = false) {
                NativeLookupScreen(
                    strings = strings,
                    uiState = NativeLookupUiState(
                        section = PortalSection.NAKAL,
                        targetUrl = PortalSection.NAKAL.officialUrl,
                        page = livePage
                    ),
                    captchaTokenState = CaptchaTokenState(hasActiveSessionCookie = true),
                    syncTokenRemainingSeconds = null,
                    presets = emptyList(),
                    isExportingPdf = false,
                    onEnsureLoaded = {},
                    onSelectModule = {},
                    onReloadPage = {},
                    onSelectDropdownOption = { _, _ -> },
                    onSelectRadioOption = { _, _ -> },
                    onTextValueChanged = { _, _ -> },
                    onRefreshCaptcha = {},
                    onResetSessionToken = {},
                    onResyncApi = {},
                    onClearDropdownCache = {},
                    onSubmitForm = {},
                    onExportPdf = {},
                    onOpenInWebView = { _, _ -> },
                    onOpenActionLink = {},
                    onSelectFetchMode = {},
                    onRunDiagnostics = {},
                    onImportDocument = { _, _, _ -> },
                    onClearImportedDocument = {},
                    onShowMessage = {}
                )
            }
        }

        composeRule.onNodeWithText("Connected").assertIsDisplayed()
        composeRule.onNodeWithText("Session active and ready to fetch data").assertIsDisplayed()
    }

    @Test
    fun navigationDrawerUsesHalfScreenWidthShowsGroupedSectionsAndDispatchesAction() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var lastAction: DrawerAction? = null
        var openState = true

        composeRule.setContent {
            JamabandiTheme(darkTheme = false) {
                Box(modifier = Modifier.width(390.dp)) {
                    JamabandiSwipeDrawerOverlay(
                        isOpen = openState,
                        onOpenChange = { openState = it },
                        strings = strings,
                        currentRoute = "portal",
                        currentSection = PortalSection.HOME,
                        desktopViewport = true,
                        isCapturingPdf = false,
                        onAction = { lastAction = it }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val rootBounds = composeRule.onNodeWithTag("drawer_scrim").fetchSemanticsNode().boundsInRoot
        val panelBounds = composeRule.onNodeWithTag("navigation_drawer_panel").fetchSemanticsNode().boundsInRoot
        assertTrue("Drawer must anchor to left edge", panelBounds.left <= 1f)
        val widthRatio = panelBounds.width / rootBounds.width
        assertTrue("Drawer width ratio ($widthRatio) should be compact half-screen", widthRatio in 0.48f..0.64f)

        composeRule.onNodeWithTag("navigation_drawer_panel").assertIsDisplayed()
        composeRule.onNodeWithText("Smart Fetch App").assertIsDisplayed()
        composeRule.onNodeWithText("Access Haryana Land Records").assertIsDisplayed()
        composeRule.onNodeWithText("Portal").assertIsDisplayed()
        composeRule.onNodeWithText("Actions").assertIsDisplayed()
        composeRule.onNodeWithText("App").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(strings.drawerFooterText).assertIsDisplayed()
        composeRule.onNodeWithText(strings.drawerDesktopFitOnState).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("drawer_item_nakal").performScrollTo().performClick()
        assertEquals(DrawerAction.NAKAL, lastAction)
    }

    @Test
    fun navigationDrawerClosesViaCloseButton() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var openState = true

        composeRule.setContent {
            JamabandiTheme(darkTheme = false) {
                JamabandiSwipeDrawerOverlay(
                    isOpen = openState,
                    onOpenChange = { openState = it },
                    strings = strings,
                    currentRoute = "portal",
                    currentSection = PortalSection.NAKAL,
                    desktopViewport = false,
                    isCapturingPdf = false,
                    onAction = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_close_button").assertIsDisplayed().performClick()
        assertTrue("Close X button must dismiss drawer", !openState)
    }

    @Test
    fun navigationDrawerClosesViaOutsideScrimAndShowsDesktopFitOff() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var openState = true

        composeRule.setContent {
            JamabandiTheme(darkTheme = false) {
                JamabandiSwipeDrawerOverlay(
                    isOpen = openState,
                    onOpenChange = { openState = it },
                    strings = strings,
                    currentRoute = "portal",
                    currentSection = PortalSection.NAKAL,
                    desktopViewport = false,
                    isCapturingPdf = false,
                    onAction = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText(strings.drawerDesktopFitOffState).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_scrim").performClick()
        assertTrue("Outside scrim tap must dismiss drawer", !openState)
    }
}
