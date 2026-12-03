package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `app name matches Focus Guard`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Focus Guard", appName)
  }

  @Test
  fun `onboarding skip navigates to home dashboard, navigates 5 tabs, and runs focus session lifecycle`() {
    composeTestRule.waitUntil(timeoutMillis = 5000L) {
      composeTestRule.onAllNodesWithTag("onboarding_skip_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()

    composeTestRule.waitUntil(timeoutMillis = 5000L) {
      composeTestRule.onAllNodesWithTag("home_start_focus_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("home_timer_ring").assertIsDisplayed()

    // Navigate across all 5 primary bottom tabs
    composeTestRule.onNodeWithTag("nav_apps").performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000L) {
      composeTestRule.onAllNodesWithTag("apps_search_input").fetchSemanticsNodes().isNotEmpty()
    }

    composeTestRule.onNodeWithTag("nav_schedule").performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000L) {
      composeTestRule.onAllNodesWithTag("schedule_list").fetchSemanticsNodes().isNotEmpty()
    }

    composeTestRule.onNodeWithTag("nav_stats").performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000L) {
      composeTestRule.onAllNodesWithTag("stats_list").fetchSemanticsNodes().isNotEmpty()
    }

    composeTestRule.onNodeWithTag("nav_settings").performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000L) {
      composeTestRule.onAllNodesWithTag("settings_list").fetchSemanticsNodes().isNotEmpty()
    }

    composeTestRule.onNodeWithTag("nav_home").performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000L) {
      composeTestRule.onAllNodesWithTag("home_start_focus_button").fetchSemanticsNodes().isNotEmpty()
    }

    // Select 30m and 2h presets
    composeTestRule.onNodeWithTag("home_preset_row").performScrollTo().performScrollToNode(hasTestTag("home_preset_30"))
    composeTestRule.onNodeWithTag("home_preset_30").performClick()
    composeTestRule.onNodeWithTag("home_preset_row").performScrollToNode(hasTestTag("home_preset_120"))
    composeTestRule.onNodeWithTag("home_preset_120").performClick()
    composeTestRule.onNodeWithText("2h Focus Duration").performScrollTo().assertIsDisplayed()

    // Start focus session and verify Active Focus screen
    composeTestRule.onNodeWithTag("home_start_focus_button").performScrollTo().performClick()

    composeTestRule.waitUntil(timeoutMillis = 5000L) {
      composeTestRule.onAllNodesWithTag("active_stop_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("active_timer_ring").assertIsDisplayed()
    composeTestRule.onNodeWithText("Phase Started").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Phase Ends").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("active_stop_button").performScrollTo().performClick()

    composeTestRule.waitUntil(timeoutMillis = 5000L) {
      composeTestRule
        .onAllNodesWithTag("confirm_end_session_button")
        .fetchSemanticsNodes()
        .isNotEmpty()
    }
    composeTestRule.onNodeWithTag("confirm_end_session_button").performClick()

    composeTestRule.waitUntil(timeoutMillis = 5000L) {
      composeTestRule.onAllNodesWithTag("home_start_focus_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("home_start_focus_button").assertIsDisplayed()
  }
}
