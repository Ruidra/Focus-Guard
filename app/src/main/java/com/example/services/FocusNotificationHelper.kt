package com.example.services

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.FocusGuardApplication
import com.example.MainActivity
import com.example.R
import com.example.database.BlockReason
import com.example.permissions.PermissionStatusHelper
import com.example.settings.UserSettings
import com.example.ui.blocking.BlockingActivity
import com.example.utils.TimeFormatters

object FocusNotificationHelper {

  private const val NOTIFICATION_ID_STARTED = 2000
  private const val NOTIFICATION_ID_COMPLETE = 2002
  private const val NOTIFICATION_ID_BLOCK_ALERT = 2003
  private const val NOTIFICATION_ID_BREAK = 2004
  const val NOTIFICATION_ID_SYSTEM_FOCUS = 2010

  private fun mainActivityPendingIntent(context: Context, requestCode: Int): PendingIntent =
    PendingIntent.getActivity(
      context,
      requestCode,
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

  fun showSystemWideFocusNotification(
    context: Context,
    settings: UserSettings,
    title: String,
    goalNote: String,
    remainingMillis: Long,
    isPaused: Boolean,
    isBreakActive: Boolean,
    blockedAppsCount: Int,
  ) {
    if (!settings.notificationsEnabled) return
    if (!PermissionStatusHelper.isNotificationPermissionGranted(context)) return

    val remainingText = TimeFormatters.formatCountdown(remainingMillis)
    val contentTitle =
      when {
        isPaused -> "Focus Session Paused: $title"
        isBreakActive -> "Break Active: $title"
        else -> "Focus Session Active: $title"
      }
    val goalSuffix = if (goalNote.isNotBlank()) " • $goalNote" else ""
    val contentText =
      when {
        isPaused -> "$remainingText remaining (paused)$goalSuffix"
        isBreakActive -> "$remainingText break left • Shield paused"
        else -> "$remainingText remaining • $blockedAppsCount apps shielded$goalSuffix"
      }

    val notification =
      NotificationCompat.Builder(context, FocusGuardApplication.CHANNEL_ACTIVE_SESSION)
        .setSmallIcon(R.drawable.ic_stat_focus_shield)
        .setContentTitle(contentTitle)
        .setContentText(contentText)
        .setOngoing(!isPaused)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setContentIntent(mainActivityPendingIntent(context, 110))
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .build()

    context.getSystemService(NotificationManager::class.java)
      ?.notify(NOTIFICATION_ID_SYSTEM_FOCUS, notification)
  }

  fun clearSystemWideFocusNotification(context: Context) {
    context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID_SYSTEM_FOCUS)
  }

  fun showSessionStartedNotification(
    context: Context,
    settings: UserSettings,
    title: String,
    durationMinutes: Int,
  ) {
    if (!settings.notificationsEnabled || !settings.notifySessionStarted) return
    if (!PermissionStatusHelper.isNotificationPermissionGranted(context)) return

    val notification =
      NotificationCompat.Builder(context, FocusGuardApplication.CHANNEL_SESSION_ALERTS)
        .setSmallIcon(R.drawable.ic_stat_focus_shield)
        .setContentTitle("Study session started: $title")
        .setContentText(
          "Focus Guard is active for ${TimeFormatters.formatDurationMinutes(durationMinutes)}."
        )
        .setAutoCancel(true)
        .setContentIntent(mainActivityPendingIntent(context, 100))
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .build()

    context.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID_STARTED, notification)
  }

  fun showBreakStartedNotification(
    context: Context,
    settings: UserSettings,
    title: String,
    breakMinutes: Int,
    cycle: Int,
    totalCycles: Int,
  ) {
    if (!settings.notificationsEnabled || !settings.notifyBreaks) return
    if (!PermissionStatusHelper.isNotificationPermissionGranted(context)) return

    val notification =
      NotificationCompat.Builder(context, FocusGuardApplication.CHANNEL_SESSION_COMPLETE)
        .setSmallIcon(R.drawable.ic_stat_focus_shield)
        .setContentTitle("Break time! ($breakMinutes min)")
        .setContentText("Cycle $cycle/$totalCycles of \"$title\" finished. App blocking is paused during break.")
        .setAutoCancel(true)
        .setContentIntent(mainActivityPendingIntent(context, 104))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .build()

    context.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID_BREAK, notification)
  }

  fun showBreakFinishedNotification(
    context: Context,
    settings: UserSettings,
    title: String,
    cycle: Int,
    totalCycles: Int,
  ) {
    if (!settings.notificationsEnabled || !settings.notifyBreaks) return
    if (!PermissionStatusHelper.isNotificationPermissionGranted(context)) return

    val notification =
      NotificationCompat.Builder(context, FocusGuardApplication.CHANNEL_SESSION_COMPLETE)
        .setSmallIcon(R.drawable.ic_stat_focus_shield)
        .setContentTitle("Break finished — Back to Focus")
        .setContentText("Cycle $cycle/$totalCycles of \"$title\" resumed. Distraction shield is active.")
        .setAutoCancel(true)
        .setContentIntent(mainActivityPendingIntent(context, 105))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .build()

    context.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID_BREAK, notification)
  }

  fun showDistractionBlockedNotification(
    context: Context,
    settings: UserSettings,
    appName: String,
    reason: BlockReason,
    sessionTitle: String,
  ) {
    if (!settings.notificationsEnabled || !settings.notifyDistractionBlocked) return
    if (!PermissionStatusHelper.isNotificationPermissionGranted(context)) return

    val targetLabel =
      if (reason == BlockReason.BLOCKED_APP) appName else reason.displayName

    val notification =
      NotificationCompat.Builder(context, FocusGuardApplication.CHANNEL_SESSION_ALERTS)
        .setSmallIcon(R.drawable.ic_stat_focus_shield)
        .setContentTitle("Distraction blocked: $targetLabel")
        .setContentText("Stay focused during \"$sessionTitle\". Your goals are waiting.")
        .setAutoCancel(true)
        .setOnlyAlertOnce(true)
        .setContentIntent(mainActivityPendingIntent(context, 106))
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()

    context.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID_BLOCK_ALERT, notification)
  }

  fun showCompletionNotification(
    context: Context,
    title: String,
    settings: UserSettings = UserSettings(),
  ) {
    if (!settings.notificationsEnabled || !settings.notifySessionComplete) return
    if (!PermissionStatusHelper.isNotificationPermissionGranted(context)) return

    val notification =
      NotificationCompat.Builder(context, FocusGuardApplication.CHANNEL_SESSION_COMPLETE)
        .setSmallIcon(R.drawable.ic_stat_focus_shield)
        .setContentTitle("Focus Session Complete")
        .setContentText("Great work finishing \"$title\". Blocked apps are now unlocked.")
        .setAutoCancel(true)
        .setContentIntent(mainActivityPendingIntent(context, 102))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .build()

    context.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID_COMPLETE, notification)
  }

  fun showBlockedFallbackNotification(
    context: Context,
    blockedPackage: String,
    reason: BlockReason,
    sessionTitle: String,
    goalNote: String,
    endTimeMillis: Long,
  ) {
    if (!PermissionStatusHelper.isNotificationPermissionGranted(context)) return
    val overlayIntent =
      Intent(context, BlockingActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
        putExtra(BlockingActivity.EXTRA_BLOCKED_PACKAGE, blockedPackage)
        putExtra(BlockingActivity.EXTRA_BLOCK_REASON, reason.name)
        putExtra(BlockingActivity.EXTRA_SESSION_TITLE, sessionTitle)
        putExtra(BlockingActivity.EXTRA_GOAL_NOTE, goalNote)
        putExtra(BlockingActivity.EXTRA_END_MILLIS, endTimeMillis)
      }

    val pendingIntent =
      PendingIntent.getActivity(
        context,
        103,
        overlayIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val appName =
      runCatching {
        val info = context.packageManager.getApplicationInfo(blockedPackage, 0)
        context.packageManager.getApplicationLabel(info).toString()
      }.getOrElse { blockedPackage }

    val notification =
      NotificationCompat.Builder(context, FocusGuardApplication.CHANNEL_SESSION_COMPLETE)
        .setSmallIcon(R.drawable.ic_stat_focus_shield)
        .setContentTitle("FOCUS GUARD — Stay focused.")
        .setContentText("$appName (${reason.displayName}) is blocked during $sessionTitle. Tap to return.")
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .build()

    context.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID_BLOCK_ALERT, notification)
  }
}
