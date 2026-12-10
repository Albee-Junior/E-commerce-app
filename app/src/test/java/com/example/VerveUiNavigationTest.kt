package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VerveUiNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `clicking bag tab stays on bag screen even after visiting explore`() {
        composeRule.waitForIdle()

        // Tap Bag tab directly from Home
        composeRule.onNodeWithTag("nav_tab_bag").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Your Bag Is Empty").assertIsDisplayed()

        // Navigate to Explore from empty Bag, verify Categories screen shows
        composeRule.onNodeWithTag("empty_cart_explore_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Categories & Collections").assertIsDisplayed()

        // Tap Bag tab again — must stay on Bag, never jump back to Explore
        composeRule.onNodeWithTag("nav_tab_bag").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Your Bag Is Empty").assertIsDisplayed()
    }

    @Test
    fun `home dark light mode toggle and wishlist navigation work`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_theme_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_wishlist_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Saved Items (0)").assertIsDisplayed()
    }

    @Test
    fun `profile opens merchant dashboard for signed in user`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_profile").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("profile_lazy_column").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("profile_lazy_column").performScrollToNode(hasTestTag("profile_merchant_row"))
        composeRule.onNodeWithTag("profile_merchant_row").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Launch Your Multi-Tenant Store").assertIsDisplayed()
    }

    @Test
    fun `profile opens privacy policy and terms screen and switches tabs`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_profile").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("profile_lazy_column").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("profile_lazy_column").performScrollToNode(hasTestTag("profile_legal_row"))
        composeRule.onNodeWithTag("profile_legal_row").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Legal & Consent Center").assertIsDisplayed()
        composeRule.onNodeWithTag("legal_tab_terms").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1. Acceptance of Terms").assertIsDisplayed()
    }
}
