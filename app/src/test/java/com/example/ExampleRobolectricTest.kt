package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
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
    composeTestRule.onNodeWithTag("home_rank_pill").assertIsDisplayed()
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
    composeTestRule.onNodeWithTag("stats_list").performScrollToNode(hasTestTag("stats_rank_card"))
    composeTestRule.onNodeWithTag("stats_rank_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("stats_list").performScrollToNode(hasTestTag("stats_peak_hours_card"))
    composeTestRule.onNodeWithTag("stats_peak_hours_card").assertIsDisplayed()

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

    // Start focus session and verify Active Focus screen + Soundscape + +5m flow extension
    composeTestRule.onNodeWithTag("home_start_focus_button").performScrollTo().performClick()

    composeTestRule.waitUntil(timeoutMillis = 5000L) {
      composeTestRule.onAllNodesWithTag("active_stop_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("active_timer_ring").assertIsDisplayed()
    composeTestRule.onNodeWithText("Phase Started").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Phase Ends").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("active_extend_5_button").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("active_soundscape_card").performScrollTo().assertIsDisplayed()

    // Navigate back to Home while session is active to confirm visual UI transformation banner
    composeTestRule.onNodeWithTag("active_back_button").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 5000L) {
      composeTestRule.onAllNodesWithTag("home_list").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("home_list").performScrollToIndex(0)
    composeTestRule.waitUntil(timeoutMillis = 5000L) {
      composeTestRule.onAllNodesWithTag("home_active_transform_banner").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("home_active_transform_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_open_active_button").performScrollTo().performClick()

    composeTestRule.waitUntil(timeoutMillis = 5000L) {
      composeTestRule.onAllNodesWithTag("active_stop_button").fetchSemanticsNodes().isNotEmpty()
    }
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

    // Verify Daily Study Hours Goal card with circular progress indicator, setter, and logger
    composeTestRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("home_daily_goal_card"))
    composeTestRule.onNodeWithTag("daily_study_goal_circle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("daily_goal_edit_button").performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000L) {
      composeTestRule.onAllNodesWithTag("daily_goal_chip_4").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("daily_goal_chip_4").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("daily_goal_save_button").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 5000L) {
      composeTestRule.onAllNodesWithText("0.0h / 4.0h").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("daily_goal_log_60m").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 5000L) {
      composeTestRule.onAllNodesWithText("1.0h / 4.0h").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithText("1.0h / 4.0h").assertIsDisplayed()
    composeTestRule.onNodeWithText("25%").assertIsDisplayed()

    // Add a real study checklist task on Home
    composeTestRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("study_checklist_card"))
    composeTestRule.onNodeWithTag("study_task_input").performTextInput("Solve Calculus Set 1")
    composeTestRule.onNodeWithTag("study_task_add_button").performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000L) {
      composeTestRule.onAllNodesWithText("Solve Calculus Set 1").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithText("Solve Calculus Set 1").assertIsDisplayed()
  }
}
