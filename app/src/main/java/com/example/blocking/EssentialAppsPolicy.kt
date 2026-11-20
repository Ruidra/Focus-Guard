package com.example.blocking

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Telephony
import android.telecom.TelecomManager

data class TargetSocialAppSpec(
  val packageName: String,
  val fallbackDisplayName: String,
)

data class InstalledTargetApp(
  val packageName: String,
  val displayName: String,
)

object EssentialAppsPolicy {
  const val YOUTUBE_PACKAGE = "com.google.android.youtube"
  const val INSTAGRAM_PACKAGE = "com.instagram.android"
  const val FACEBOOK_PACKAGE = "com.facebook.katana"
  const val WHATSAPP_PACKAGE = "com.whatsapp"

  val FEATURED_SOCIAL_SPECS =
    listOf(
      TargetSocialAppSpec(INSTAGRAM_PACKAGE, "Instagram"),
      TargetSocialAppSpec(FACEBOOK_PACKAGE, "Facebook"),
      TargetSocialAppSpec(WHATSAPP_PACKAGE, "WhatsApp"),
    )

  private val protectedSystemPackages =
    setOf(
      "com.android.phone",
      "com.android.server.telecom",
      "com.android.incallui",
      "com.google.android.dialer",
      "com.android.dialer",
      "com.samsung.android.dialer",
      "com.samsung.android.incallui",
      "com.samsung.android.contacts",
      "com.android.emergency",
      "com.google.android.apps.safetyhub",
      "com.android.systemui",
      "com.sec.android.app.launcher",
      "com.android.mms",
      "com.google.android.apps.messaging",
      "com.samsung.android.messaging",
      "com.android.settings",
    )

  fun getProtectedPackages(context: Context): Set<String> {
    val result = protectedSystemPackages.toMutableSet()
    result.add(context.packageName)

    runCatching {
      val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
      telecomManager?.defaultDialerPackage?.let { result.add(it) }
    }

    runCatching {
      Telephony.Sms.getDefaultSmsPackage(context)?.let { result.add(it) }
    }

    runCatching {
      val dialIntent = Intent(Intent.ACTION_DIAL)
      val resolveInfo =
        context.packageManager.resolveActivity(dialIntent, PackageManager.MATCH_DEFAULT_ONLY)
      resolveInfo?.activityInfo?.packageName?.let { result.add(it) }
    }

    return result
  }

  fun isEssentialPackage(packageName: String, protectedPackages: Set<String>): Boolean =
    packageName in protectedPackages

  /**
   * Checks via PackageManager whether Instagram, Facebook, and WhatsApp are actually installed
   * on the device before returning them. Uses package IDs rather than hardcoded display names.
   */
  fun getInstalledFeaturedSocialApps(context: Context): List<InstalledTargetApp> {
    val pm = context.packageManager
    return FEATURED_SOCIAL_SPECS.mapNotNull { spec ->
      val appInfo =
        runCatching {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(
              spec.packageName,
              PackageManager.ApplicationInfoFlags.of(0L),
            )
          } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo(spec.packageName, 0)
          }
        }.getOrNull() ?: return@mapNotNull null

      val label =
        runCatching { pm.getApplicationLabel(appInfo)?.toString() }.getOrNull()
          ?.takeIf { it.isNotBlank() } ?: spec.fallbackDisplayName

      InstalledTargetApp(
        packageName = spec.packageName,
        displayName = label,
      )
    }
  }
}
