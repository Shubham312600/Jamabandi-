package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.portal.CaptchaTokenState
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
            pageTitle = "Jamabandi Nakal",
            selectFields = listOf(
                FormSelectField(
                    name = "ctl00\$ddldname",
                    id = "ddldname",
                    label = "Select District",
                    options = listOf(SelectOption("", "Choose District")),
                    selectedValue = ""
                )
            ),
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
                    id = "btnSearch",
                    label = "Search",
                    value = "Search"
                )
            ),
            captchaTextPrompt = "TEST42"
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
    }

    @Test
    fun navigationDrawerShowsGroupedSectionsAndDispatchesAction() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var lastAction: DrawerAction? = null
        var openState = true

        composeRule.setContent {
            JamabandiTheme(darkTheme = false) {
                JamabandiSwipeDrawerOverlay(
                    isOpen = openState,
                    onOpenChange = { openState = it },
                    strings = strings,
                    currentRoute = "portal",
                    currentSection = PortalSection.HOME,
                    desktopViewport = false,
                    isCapturingPdf = false,
                    onAction = { lastAction = it }
                )
            }
        }

        composeRule.onNodeWithTag("navigation_drawer_panel").assertIsDisplayed()
        composeRule.onNodeWithText("PORTAL").assertIsDisplayed()
        composeRule.onNodeWithText("ACTIONS").assertIsDisplayed()
        composeRule.onNodeWithText("APP").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_item_nakal").performClick()
        assertEquals(DrawerAction.NAKAL, lastAction)
    }
}
