package com.example.services

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.FocusGuardApplication
import com.example.MainActivity
import com.example.R
import com.example.blocking.BlockingDecision
import com.example.blocking.BlockingPolicyEngine
import com.example.blocking.EssentialAppsPolicy
import com.example.database.BlockReason
import com.example.database.SessionPhase
import com.example.permissions.PermissionStatusHelper
import com.example.settings.ActiveSessionState
import com.example.ui.blocking.BlockingActivity
import com.example.utils.TimeFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class FocusMonitorService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val policyEngine = BlockingPolicyEngine(cooldownMillis = 2500L)
  private var monitorJob: Job? = null
  private var lastUsageQueryTimeMillis: Long = 0L
  private var currentForegroundPackage: String? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      isServiceRunning = false
      ServiceDiagnosticsTracker.markMonitorServiceState(false, "Stopped by session end")
      stopForeground(STOP_FOREGROUND_REMOVE)
      stopSelf()
      return START_NOT_STICKY
    }

    isServiceRunning = true
    ServiceDiagnosticsTracker.markMonitorServiceState(true, "Protection active")
    val notification = buildOngoingNotification(ActiveSessionState(isActive = true))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        NOTIFICATION_ID_ONGOING,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(NOTIFICATION_ID_ONGOING, notification)
    }

    startMonitoringLoop()
    return START_STICKY
  }

  private fun startMonitoringLoop() {
    if (monitorJob?.isActive == true) return
    val app = application as FocusGuardApplication
    val protectedPackages = EssentialAppsPolicy.getProtectedPackages(this)
    val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
    lastUsageQueryTimeMillis = System.currentTimeMillis() - 15_000L

    monitorJob =
      serviceScope.launch {
        val notifManager = getSystemService(NotificationManager::class.java)
        while (true) {
          val session = app.preferencesRepository.getActiveSessionOnce()
          if (!session.isActive) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            break
          }

          val now = System.currentTimeMillis()
          if (!session.isPaused && now >= session.endTimeMillis) {
            app.timerEngine.completeExpiredSessionIfNeeded()
            val refreshed = app.preferencesRepository.getActiveSessionOnce()
            if (!refreshed.isActive) break
          }

          val screenInteractive = powerManager?.isInteractive ?: true
          if (screenInteractive) {
            notifManager?.notify(NOTIFICATION_ID_ONGOING, buildOngoingNotification(session, now))
            ServiceDiagnosticsTracker.markMonitorServiceState(
              active = true,
              note = "${session.currentPhase.displayName} cycle ${session.currentCycle}/${session.totalCycles}",
            )
          }

          // Fallback UsageStatsManager foreground check when AccessibilityService is off & screen is awake
          if (
            screenInteractive &&
              !session.isPaused &&
              !session.isBreakActive &&
              !PermissionStatusHelper.isAccessibilityServiceEnabled(this@FocusMonitorService) &&
              PermissionStatusHelper.isUsageStatsPermissionGranted(this@FocusMonitorService)
          ) {
            ServiceDiagnosticsTracker.markUsagePoll("UsageStats fallback check")
            val foregroundPkg = updateAndReadForegroundPackage(now)
            if (foregroundPkg != null) {
              val decision =
                policyEngine.evaluateForegroundPackage(
                  packageName = foregroundPkg,
                  sessionState = session,
                  protectedPackages = protectedPackages,
                  nowMillis = now,
                )
              if (decision is BlockingDecision.BlockApp &&
                policyEngine.shouldTriggerOverlay(foregroundPkg, decision.reason, now)
              ) {
                app.repository.logBlockedAttempt(foregroundPkg, decision.reason)
                launchBlockingFallback(foregroundPkg, decision.reason, session)
              }
            }
          }

          delay(if (screenInteractive) 1200L else 5000L)
        }
      }
  }

  private fun updateAndReadForegroundPackage(nowMillis: Long): String? {
    val usageStatsManager =
      getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
    val queryStart = lastUsageQueryTimeMillis.coerceAtLeast(nowMillis - 60_000L)
    val events = usageStatsManager.queryEvents(queryStart, nowMillis)
    val event = UsageEvents.Event()
    var latestEventTime = queryStart
    while (events.hasNextEvent()) {
      events.getNextEvent(event)
      if (event.timeStamp > latestEventTime) {
        latestEventTime = event.timeStamp
      }
      val isResumed =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
        } else {
          @Suppress("DEPRECATION")
          event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
        }
      if (isResumed && !event.packageName.isNullOrBlank()) {
        currentForegroundPackage = event.packageName
      }
    }
    lastUsageQueryTimeMillis = (latestEventTime + 1L).coerceAtMost(nowMillis)
    return currentForegroundPackage
  }

  private fun launchBlockingFallback(
    pkg: String,
    reason: BlockReason,
    session: ActiveSessionState,
  ) {
    val intent =
      Intent(this, BlockingActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
        putExtra(BlockingActivity.EXTRA_BLOCKED_PACKAGE, pkg)
        putExtra(BlockingActivity.EXTRA_BLOCK_REASON, reason.name)
        putExtra(BlockingActivity.EXTRA_SESSION_TITLE, session.title)
        putExtra(BlockingActivity.EXTRA_GOAL_NOTE, session.goalNote)
        putExtra(BlockingActivity.EXTRA_END_MILLIS, session.endTimeMillis)
      }
    val launched = runCatching { startActivity(intent) }.isSuccess
    if (!launched || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      FocusNotificationHelper.showBlockedFallbackNotification(
        context = this,
        blockedPackage = pkg,
        reason = reason,
        sessionTitle = session.title,
        goalNote = session.goalNote,
        endTimeMillis = session.endTimeMillis,
      )
    }
  }

  private fun buildOngoingNotification(
    session: ActiveSessionState,
    nowMillis: Long = System.currentTimeMillis(),
  ): Notification {
    val openIntent =
      PendingIntent.getActivity(
        this,
        101,
        Intent(this, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val remaining = session.remainingMillis(nowMillis)
    val countdownText = TimeFormatters.formatCountdown(remaining)
    val cycleSuffix =
      if (session.totalCycles > 1) " • Cycle ${session.currentCycle}/${session.totalCycles}" else ""
    val phaseLabel =
      when {
        session.isPaused -> "Paused"
        session.currentPhase == SessionPhase.BREAK -> "Break Active"
        else -> "Focus Mode Active"
      }
    val statusText =
      when {
        session.isPaused -> "Paused • $countdownText remaining$cycleSuffix"
        session.currentPhase == SessionPhase.BREAK -> "$countdownText break remaining$cycleSuffix"
        else -> "$countdownText remaining • ${session.blockedPackages.size} apps guarded$cycleSuffix"
      }

    return NotificationCompat.Builder(this, FocusGuardApplication.CHANNEL_ACTIVE_SESSION)
      .setSmallIcon(R.drawable.ic_stat_focus_shield)
      .setContentTitle("${session.title} — $phaseLabel")
      .setContentText(statusText)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setContentIntent(openIntent)
      .setCategory(NotificationCompat.CATEGORY_PROGRESS)
      .build()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    super.onDestroy()
    isServiceRunning = false
    ServiceDiagnosticsTracker.markMonitorServiceState(false, "Service destroyed")
    monitorJob?.cancel()
    serviceScope.cancel()
  }

  companion object {
    private const val ACTION_START = "com.example.action.START_FOCUS_MONITOR"
    private const val ACTION_STOP = "com.example.action.STOP_FOCUS_MONITOR"
    private const val NOTIFICATION_ID_ONGOING = 2001

    @Volatile var isServiceRunning: Boolean = false
      private set

    fun start(context: Context) {
      if (isServiceRunning) return
      val intent = Intent(context, FocusMonitorService::class.java).apply { action = ACTION_START }
      runCatching { ContextCompat.startForegroundService(context, intent) }
    }

    fun stop(context: Context) {
      isServiceRunning = false
      runCatching { context.stopService(Intent(context, FocusMonitorService::class.java)) }
    }
  }
}
