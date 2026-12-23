package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.AboutAppDialog
import com.example.ui.components.AppBottomDestination
import com.example.ui.components.JamabandiAppHeader
import com.example.ui.components.JamabandiBottomNav
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.theme.JamabandiTheme
import org.junit.Assert.assertEquals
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
    fun bottomNavSwitchesSelectionAndExposesAccessibilityState() {
        var selectedRoute = "portal"
        val strings = stringsFor(AppLanguage.ENGLISH)
        val destinations = listOf(
            AppBottomDestination("portal", strings.navPortal, Icons.Filled.Public, Icons.Outlined.Public, "nav_portal"),
            AppBottomDestination("lookup", strings.navLookup, Icons.Filled.Bolt, Icons.Outlined.Bolt, "nav_lookup"),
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
        composeRule.onNodeWithTag("nav_lookup").assertIsDisplayed().performClick()
        assertEquals("lookup", selectedRoute)
        composeRule.onNodeWithTag("nav_guide").assertIsDisplayed().performClick()
        assertEquals("guide", selectedRoute)
    }

    @Test
    fun headerButtonsExposeLocalizedContentDescriptionsInHindiAndDarkMode() {
        val strings = stringsFor(AppLanguage.HINDI)
        var homeClicked = false
        var menuClicked = false

        composeRule.setContent {
            JamabandiTheme(darkTheme = true) {
                JamabandiAppHeader(
                    title = strings.headerTitle,
                    subtitle = strings.headerSubtitle,
                    canNavigateBack = true,
                    backContentDescription = strings.headerBackDesc,
                    homeContentDescription = strings.headerHomeDesc,
                    menuContentDescription = strings.headerMenuDesc,
                    onBackClick = {},
                    onHomeClick = { homeClicked = true },
                    onMenuClick = { menuClicked = true }
                )
            }
        }

        composeRule.onNodeWithText(strings.headerTitle).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(strings.headerHomeDesc).assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription(strings.headerMenuDesc).assertIsDisplayed().performClick()
        assertTrue(homeClicked)
        assertTrue(menuClicked)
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
}
