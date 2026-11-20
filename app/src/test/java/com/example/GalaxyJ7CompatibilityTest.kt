package com.example

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.blocking.BlockingDecision
import com.example.blocking.BlockingPolicyEngine
import com.example.blocking.EssentialAppsPolicy
import com.example.permissions.PermissionStatusHelper
import com.example.settings.ActiveSessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * Verifies API 24 (Android 7.0 Nougat) compatibility paths relevant to Samsung Galaxy J7 devices.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class GalaxyJ7CompatibilityTest {

  @Test
  fun `notification settings intent falls back to app details on API 24`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val intent = PermissionStatusHelper.appNotificationSettingsIntent(context)
    assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
    assertTrue(PermissionStatusHelper.isNotificationPermissionGranted(context))
  }

  @Test
  fun `social package detection and Samsung dialer allowlist work on API 24`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val shadowPm = Shadows.shadowOf(context.packageManager)
    listOf(
      EssentialAppsPolicy.INSTAGRAM_PACKAGE to "Instagram",
      EssentialAppsPolicy.FACEBOOK_PACKAGE to "Facebook",
      EssentialAppsPolicy.WHATSAPP_PACKAGE to "WhatsApp",
    ).forEach { (pkg, label) ->
      shadowPm.installPackage(
        PackageInfo().apply {
          packageName = pkg
          applicationInfo =
            ApplicationInfo().apply {
              packageName = pkg
              nonLocalizedLabel = label
            }
        }
      )
    }

    val detected = EssentialAppsPolicy.getInstalledFeaturedSocialApps(context)
    assertEquals(3, detected.size)

    val now = 1_700_000_000_000L
    val session =
      ActiveSessionState(
        isActive = true,
        startTimeMillis = now,
        endTimeMillis = now + 120 * 60_000L,
        totalDurationMillis = 120 * 60_000L,
        blockedPackages = detected.map { it.packageName }.toSet(),
      )
    val policy = BlockingPolicyEngine()
    val protected = EssentialAppsPolicy.getProtectedPackages(context)

    assertTrue(
      policy.evaluateForegroundPackage(
        EssentialAppsPolicy.WHATSAPP_PACKAGE,
        session,
        protected,
        now,
      ) is BlockingDecision.BlockApp
    )
    assertEquals(
      BlockingDecision.Allow,
      policy.evaluateForegroundPackage("com.samsung.android.dialer", session, protected, now),
    )
    assertEquals(
      BlockingDecision.Allow,
      policy.evaluateForegroundPackage("com.samsung.android.messaging", session, protected, now),
    )
  }
}
