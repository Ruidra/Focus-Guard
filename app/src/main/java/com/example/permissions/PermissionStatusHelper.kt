package com.example.permissions

import android.Manifest
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.accessibility.FocusAccessibilityService

data class PermissionSummary(
  val accessibilityEnabled: Boolean = false,
  val usageAccessGranted: Boolean = false,
  val notificationsGranted: Boolean = true,
  val batteryOptimizationIgnored: Boolean = false,
) {
  val coreBlockingReady: Boolean
    get() = accessibilityEnabled || usageAccessGranted

  val allRecommendedReady: Boolean
    get() = accessibilityEnabled && usageAccessGranted && notificationsGranted
}

object PermissionStatusHelper {

  fun getPermissionSummary(context: Context): PermissionSummary =
    PermissionSummary(
      accessibilityEnabled = isAccessibilityServiceEnabled(context),
      usageAccessGranted = isUsageStatsPermissionGranted(context),
      notificationsGranted = isNotificationPermissionGranted(context),
      batteryOptimizationIgnored = isBatteryOptimizationIgnored(context),
    )

  fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expectedComponent =
      ComponentName(context, FocusAccessibilityService::class.java).flattenToString()
    val enabledServices =
      Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      ) ?: return false

    return enabledServices
      .split(':')
      .any { it.equals(expectedComponent, ignoreCase = true) }
  }

  fun isUsageStatsPermissionGranted(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
    val mode =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(
          AppOpsManager.OPSTR_GET_USAGE_STATS,
          Process.myUid(),
          context.packageName,
        )
      } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(
          AppOpsManager.OPSTR_GET_USAGE_STATS,
          Process.myUid(),
          context.packageName,
        )
      }
    return mode == AppOpsManager.MODE_ALLOWED
  }

  fun isNotificationPermissionGranted(context: Context): Boolean {
    val notificationsEnabled =
      runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
        .getOrDefault(true)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      return notificationsEnabled
    }
    val runtimeGranted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    return runtimeGranted && notificationsEnabled
  }

  fun isBatteryOptimizationIgnored(context: Context): Boolean {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return powerManager.isIgnoringBatteryOptimizations(context.packageName)
  }

  fun accessibilitySettingsIntent(): Intent =
    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  fun usageAccessSettingsIntent(): Intent =
    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  fun batteryOptimizationSettingsIntent(): Intent =
    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  fun appNotificationSettingsIntent(context: Context): Intent {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    } else {
      // Android 7.0 / 7.1 (API 24-25, e.g., Samsung Galaxy J7 Nougat) fallback
      appDetailsSettingsIntent(context)
    }
  }

  fun appDetailsSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
      data = Uri.fromParts("package", context.packageName, null)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

  fun openSettingsSafely(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent) }.onFailure {
      runCatching { context.startActivity(appDetailsSettingsIntent(context)) }
    }
  }
}
