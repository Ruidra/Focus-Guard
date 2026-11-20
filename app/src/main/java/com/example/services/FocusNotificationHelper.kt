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
import com.example.ui.blocking.BlockingActivity

object FocusNotificationHelper {

  private const val NOTIFICATION_ID_COMPLETE = 2002
  private const val NOTIFICATION_ID_BLOCK_ALERT = 2003

  fun showCompletionNotification(context: Context, title: String) {
    if (!PermissionStatusHelper.isNotificationPermissionGranted(context)) return
    val openIntent =
      PendingIntent.getActivity(
        context,
        102,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(context, FocusGuardApplication.CHANNEL_SESSION_COMPLETE)
        .setSmallIcon(R.drawable.ic_stat_focus_shield)
        .setContentTitle("Focus Session Complete")
        .setContentText("Great work finishing \"$title\". Blocked apps are now unlocked.")
        .setAutoCancel(true)
        .setContentIntent(openIntent)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .build()

    val manager = context.getSystemService(NotificationManager::class.java)
    manager?.notify(NOTIFICATION_ID_COMPLETE, notification)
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
        .setContentTitle("Stay focused. Your study session is still running.")
        .setContentText("$appName is blocked during $sessionTitle. Tap to return to study.")
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .build()

    val manager = context.getSystemService(NotificationManager::class.java)
    manager?.notify(NOTIFICATION_ID_BLOCK_ALERT, notification)
  }
}
