package com.example.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.database.FocusSessionDao
import com.example.database.FocusSessionEntity
import com.example.database.SessionStatus
import com.example.services.FocusMonitorService
import com.example.services.FocusNotificationHelper
import com.example.services.SessionAlarmReceiver
import com.example.settings.ActiveSessionState
import com.example.settings.FocusPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LiveTimerSnapshot(
  val session: ActiveSessionState = ActiveSessionState(),
  val remainingMillis: Long = 0L,
  val progressFraction: Float = 0f,
)

class FocusTimerEngine(
  private val context: Context,
  private val preferences: FocusPreferencesRepository,
  private val sessionDao: FocusSessionDao,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _liveSnapshot = MutableStateFlow(LiveTimerSnapshot())
  val liveSnapshot: StateFlow<LiveTimerSnapshot> = _liveSnapshot.asStateFlow()

  private var tickerJob: Job? = null

  init {
    scope.launch {
      preferences.activeSessionFlow.collect { state ->
        updateSnapshotFromState(state)
        if (state.isActive && !state.isPaused) {
          ensureTickerRunning()
        } else {
          tickerJob?.cancel()
          tickerJob = null
        }
      }
    }
  }

  suspend fun startSession(
    title: String,
    goalNote: String,
    durationMinutes: Int,
    blockedPackages: Set<String>,
    smartYoutubeShortsBlocked: Boolean,
    strictMode: Boolean,
  ): Long {
    val now = System.currentTimeMillis()
    val clampedMinutes = durationMinutes.coerceIn(1, 720)
    val durationMillis = clampedMinutes * 60_000L
    val endMillis = now + durationMillis

    val entity =
      FocusSessionEntity(
        title = title.ifBlank { "Deep Study" },
        goalNote = goalNote.ifBlank { "Stay focused on your study session" },
        durationMinutes = clampedMinutes,
        startTimeMillis = now,
        plannedEndTimeMillis = endMillis,
        actualEndTimeMillis = endMillis,
        status = SessionStatus.INTERRUPTED,
        blockedAppsCount = blockedPackages.size + if (smartYoutubeShortsBlocked) 1 else 0,
        blockedAttemptsCount = 0,
        strictMode = strictMode,
      )
    val sessionId = sessionDao.insertSession(entity)

    val activeState =
      ActiveSessionState(
        isActive = true,
        sessionId = sessionId,
        title = entity.title,
        goalNote = entity.goalNote,
        startTimeMillis = now,
        endTimeMillis = endMillis,
        totalDurationMillis = durationMillis,
        isPaused = false,
        pausedAtMillis = 0L,
        pausedAccumulatedMillis = 0L,
        strictMode = strictMode,
        blockedPackages = blockedPackages,
        smartYoutubeShortsBlocked = smartYoutubeShortsBlocked,
        blockedAttemptsCount = 0,
      )

    preferences.setActiveSession(activeState)
    scheduleCompletionAlarm(endMillis)
    FocusMonitorService.start(context)
    return sessionId
  }

  suspend fun pauseSession() {
    val current = preferences.getActiveSessionOnce()
    if (!current.isActive || current.isPaused || current.strictMode) return
    val now = System.currentTimeMillis()
    preferences.setActiveSession(current.copy(isPaused = true, pausedAtMillis = now))
    cancelCompletionAlarm()
  }

  suspend fun resumeSession() {
    val current = preferences.getActiveSessionOnce()
    if (!current.isActive || !current.isPaused) return
    val now = System.currentTimeMillis()
    val pausedSpan = (now - current.pausedAtMillis).coerceAtLeast(0L)
    val newEnd = current.endTimeMillis + pausedSpan
    val updated =
      current.copy(
        isPaused = false,
        pausedAtMillis = 0L,
        pausedAccumulatedMillis = current.pausedAccumulatedMillis + pausedSpan,
        endTimeMillis = newEnd,
      )
    preferences.setActiveSession(updated)
    scheduleCompletionAlarm(newEnd)
    FocusMonitorService.start(context)
  }

  suspend fun stopSessionEarly(): Boolean {
    val current = preferences.getActiveSessionOnce()
    if (!current.isActive) return false
    val now = System.currentTimeMillis()
    finalizeSessionRecord(current, SessionStatus.CANCELLED, now)
    preferences.clearActiveSession()
    cancelCompletionAlarm()
    FocusMonitorService.stop(context)
    return true
  }

  suspend fun completeExpiredSessionIfNeeded(): Boolean {
    val current = preferences.getActiveSessionOnce()
    if (!current.isActive || current.isPaused) return false
    val now = System.currentTimeMillis()
    if (now < current.endTimeMillis) return false

    finalizeSessionRecord(current, SessionStatus.COMPLETED, current.endTimeMillis)
    preferences.clearActiveSession()
    cancelCompletionAlarm()
    FocusMonitorService.stop(context)
    FocusNotificationHelper.showCompletionNotification(context, current.title)
    return true
  }

  suspend fun restoreAfterBootOrRestart() {
    val current = preferences.getActiveSessionOnce()
    if (!current.isActive) return
    val now = System.currentTimeMillis()
    if (!current.isPaused && now >= current.endTimeMillis) {
      finalizeSessionRecord(current, SessionStatus.COMPLETED, current.endTimeMillis)
      preferences.clearActiveSession()
      FocusMonitorService.stop(context)
      FocusNotificationHelper.showCompletionNotification(context, current.title)
    } else {
      if (!current.isPaused) {
        scheduleCompletionAlarm(current.endTimeMillis)
      }
      FocusMonitorService.start(context)
    }
  }

  private suspend fun finalizeSessionRecord(
    state: ActiveSessionState,
    status: SessionStatus,
    actualEndMillis: Long,
  ) {
    val existing = sessionDao.getSessionById(state.sessionId) ?: return
    sessionDao.updateSession(
      existing.copy(
        actualEndTimeMillis = actualEndMillis,
        pausedAccumulatedMillis = state.pausedAccumulatedMillis,
        status = status,
        blockedAttemptsCount = state.blockedAttemptsCount,
      )
    )
  }

  private fun ensureTickerRunning() {
    if (tickerJob?.isActive == true) return
    tickerJob =
      scope.launch {
        while (true) {
          val state = preferences.getActiveSessionOnce()
          if (!state.isActive || state.isPaused) break
          val now = System.currentTimeMillis()
          if (now >= state.endTimeMillis) {
            completeExpiredSessionIfNeeded()
            break
          }
          updateSnapshotFromState(state, now)
          delay(500L)
        }
      }
  }

  private fun updateSnapshotFromState(
    state: ActiveSessionState,
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    _liveSnapshot.value =
      LiveTimerSnapshot(
        session = state,
        remainingMillis = state.remainingMillis(nowMillis),
        progressFraction = state.progressFraction(nowMillis),
      )
  }

  private fun scheduleCompletionAlarm(triggerAtMillis: Long) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val intent = Intent(context, SessionAlarmReceiver::class.java)
    val pendingIntent =
      PendingIntent.getBroadcast(
        context,
        ALARM_REQUEST_CODE,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
  }

  private fun cancelCompletionAlarm() {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val intent = Intent(context, SessionAlarmReceiver::class.java)
    val pendingIntent =
      PendingIntent.getBroadcast(
        context,
        ALARM_REQUEST_CODE,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    alarmManager.cancel(pendingIntent)
  }

  companion object {
    private const val ALARM_REQUEST_CODE = 4401
  }
}
