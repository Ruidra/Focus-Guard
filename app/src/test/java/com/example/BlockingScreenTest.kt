package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.blocking.EssentialAppsPolicy
import com.example.blocking.InstalledTargetApp
import com.example.database.AppBlockMode
import com.example.database.AppCategory
import com.example.database.BlockReason
import com.example.database.TrackedAppEntity
import com.example.ui.FocusUiState
import com.example.ui.blocking.BlockingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.FocusGuardTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class BlockingScreenTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `blocking screen displays required FOCUS GUARD message, remaining time, and Return to Study button`() {
    var returnedToStudy = false

    composeTestRule.setContent {
      FocusGuardTheme {
        BlockingScreen(
          blockedAppLabel = "WhatsApp",
          reason = BlockReason.BLOCKED_APP,
          sessionTitle = "2h Study Session",
          goalNote = "Finish organic chemistry notes",
          remainingMillis = 7_199_000L, // 01:59:59
          onReturnToStudy = { returnedToStudy = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("blocking_brand_badge").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("FOCUS GUARD").assertIsDisplayed()
    composeTestRule.onNodeWithText("You're here to learn. Stay focused.").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("blocking_remaining_timer").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("01:59:59").assertIsDisplayed()
    composeTestRule.onNodeWithTag("blocking_return_home_button").performScrollTo().assertIsDisplayed().performClick()
    assertTrue(returnedToStudy)
  }

  @Test
  fun `home screen renders Instagram, Facebook, WhatsApp mode controls and WhatsApp blocking warning`() {
    var updatedPkg: String? = null
    var updatedMode: AppBlockMode? = null

    val installed =
      listOf(
        InstalledTargetApp(
          EssentialAppsPolicy.INSTAGRAM_PACKAGE,
          "Instagram",
          supportsSelectiveReels = true,
        ),
        InstalledTargetApp(
          EssentialAppsPolicy.FACEBOOK_PACKAGE,
          "Facebook",
          supportsSelectiveReels = true,
        ),
        InstalledTargetApp(EssentialAppsPolicy.WHATSAPP_PACKAGE, "WhatsApp"),
      )
    val tracked =
      listOf(
        TrackedAppEntity(
          packageName = EssentialAppsPolicy.INSTAGRAM_PACKAGE,
          appName = "Instagram",
          category = AppCategory.SOCIAL,
          blockMode = AppBlockMode.SMART_REELS_ONLY,
        ),
        TrackedAppEntity(
          packageName = EssentialAppsPolicy.FACEBOOK_PACKAGE,
          appName = "Facebook",
          category = AppCategory.SOCIAL,
          blockMode = AppBlockMode.ALLOW,
        ),
        TrackedAppEntity(
          packageName = EssentialAppsPolicy.WHATSAPP_PACKAGE,
          appName = "WhatsApp",
          category = AppCategory.COMMUNICATION,
          blockMode = AppBlockMode.BLOCK,
        ),
      )

    composeTestRule.setContent {
      FocusGuardTheme {
        HomeScreen(
          uiState =
            FocusUiState(
              isLoaded = true,
              apps = tracked,
              installedFeaturedPackages = installed,
              selectedPresetMinutes = 120,
            ),
          getAppIcon = { null },
          onSelectPresetMinutes = {},
          onSelectStudyMode = {},
          onSetAppBlockMode = { pkg, mode ->
            updatedPkg = pkg
            updatedMode = mode
          },
          onQuickStartSession = {},
          onEndActiveSession = {},
          onOpenFocusSetup = {},
          onOpenActiveSession = {},
          onOpenAppSelection = {},
          onOpenSchedule = {},
          onOpenSettings = {},
        )
      }
    }

    composeTestRule
      .onNodeWithTag("home_list")
      .performScrollToNode(hasTestTag("featured_app_card_${EssentialAppsPolicy.INSTAGRAM_PACKAGE}"))
    composeTestRule
      .onNodeWithTag("featured_app_card_${EssentialAppsPolicy.INSTAGRAM_PACKAGE}")
      .assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("home_list")
      .performScrollToNode(hasTestTag("featured_app_card_${EssentialAppsPolicy.WHATSAPP_PACKAGE}"))
    composeTestRule
      .onNodeWithTag("featured_app_card_${EssentialAppsPolicy.WHATSAPP_PACKAGE}")
      .assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("home_list")
      .performScrollToNode(hasTestTag("home_whatsapp_warning"))
    composeTestRule.onNodeWithTag("home_whatsapp_warning").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("home_list")
      .performScrollToNode(hasTestTag("featured_app_card_${EssentialAppsPolicy.FACEBOOK_PACKAGE}"))
    composeTestRule
      .onNodeWithTag("featured_app_card_${EssentialAppsPolicy.FACEBOOK_PACKAGE}")
      .assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("featured_mode_${EssentialAppsPolicy.FACEBOOK_PACKAGE}_SMART_REELS_ONLY")
      .performClick()
    assertEquals(EssentialAppsPolicy.FACEBOOK_PACKAGE, updatedPkg)
    assertEquals(AppBlockMode.SMART_REELS_ONLY, updatedMode)
  }
}
