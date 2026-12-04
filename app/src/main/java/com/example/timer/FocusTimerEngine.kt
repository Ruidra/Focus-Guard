package com.example.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.database.FocusSessionDao
import com.example.database.FocusSessionEntity
import com.example.database.SessionPhase
import com.example.database.SessionStatus
import com.example.database.StudyMode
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
  private val stateMutex = Mutex()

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
    reelsOnlyPackages: Set<String> = emptySet(),
    smartSocialReelsBlocked: Boolean = true,
    smartBrowserShortsBlocked: Boolean = true,
    studyMode: StudyMode = StudyMode.CUSTOM_TIMER,
    breakMinutes: Int = 0,
    totalCycles: Int = 1,
  ): Long =
    stateMutex.withLock {
      val now = System.currentTimeMillis()
      val clampedWork = durationMinutes.coerceIn(1, 720)
      val clampedBreak = if (studyMode == StudyMode.CUSTOM_TIMER) 0 else breakMinutes.coerceIn(0, 60)
      val clampedCycles = if (clampedBreak > 0) totalCycles.coerceIn(1, 12) else 1

      val phaseDurationMillis = clampedWork * 60_000L
      val plannedTotalMinutes =
        clampedWork * clampedCycles + clampedBreak * (clampedCycles - 1).coerceAtLeast(0)
      val phaseEndMillis = now + phaseDurationMillis
      val plannedOverallEndMillis = now + plannedTotalMinutes * 60_000L

      val entity =
        FocusSessionEntity(
          title = title.ifBlank { "Deep Study" },
          goalNote = goalNote.ifBlank { "Stay focused on your study session" },
          durationMinutes = clampedWork * clampedCycles,
          startTimeMillis = now,
          plannedEndTimeMillis = plannedOverallEndMillis,
          actualEndTimeMillis = phaseEndMillis,
          status = SessionStatus.INTERRUPTED,
          blockedAppsCount = blockedPackages.size + reelsOnlyPackages.size + if (smartYoutubeShortsBlocked) 1 else 0,
          blockedAttemptsCount = 0,
          strictMode = strictMode,
          studyModeName = studyMode.name,
        )
      val sessionId = sessionDao.insertSession(entity)

      val activeState =
        ActiveSessionState(
          isActive = true,
          sessionId = sessionId,
          title = entity.title,
          goalNote = entity.goalNote,
          studyMode = studyMode,
          currentPhase = SessionPhase.FOCUS,
          currentCycle = 1,
          totalCycles = clampedCycles,
          workDurationMinutes = clampedWork,
          breakDurationMinutes = clampedBreak,
          startTimeMillis = now,
          phaseStartTimeMillis = now,
          endTimeMillis = phaseEndMillis,
          totalDurationMillis = phaseDurationMillis,
          isPaused = false,
          pausedAtMillis = 0L,
          pausedAccumulatedMillis = 0L,
          strictMode = strictMode,
          blockedPackages = blockedPackages,
          reelsOnlyPackages = reelsOnlyPackages,
          smartYoutubeShortsBlocked = smartYoutubeShortsBlocked,
          smartSocialReelsBlocked = smartSocialReelsBlocked,
          smartBrowserShortsBlocked = smartBrowserShortsBlocked,
          blockedAttemptsCount = 0,
        )

      preferences.setActiveSession(activeState)
      updateSnapshotFromState(activeState, now)
      scheduleCompletionAlarm(phaseEndMillis)
      FocusMonitorService.start(context)

      val settings = preferences.getSettingsOnce()
      FocusNotificationHelper.showSessionStartedNotification(
        context = context,
        settings = settings,
        title = entity.title,
        durationMinutes = clampedWork,
      )
      sessionId
    }

  suspend fun pauseSession() {
    stateMutex.withLock {
      val current = preferences.getActiveSessionOnce()
      if (!current.isActive || current.isPaused || current.strictMode) return
      val now = System.currentTimeMillis()
      val updated = current.copy(isPaused = true, pausedAtMillis = now)
      preferences.setActiveSession(updated)
      updateSnapshotFromState(updated, now)
      cancelCompletionAlarm()
    }
  }

  suspend fun resumeSession() {
    stateMutex.withLock {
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
      updateSnapshotFromState(updated, now)
      scheduleCompletionAlarm(newEnd)
      FocusMonitorService.start(context)
    }
  }

  suspend fun startShortBreak(minutes: Int = 5) {
    stateMutex.withLock {
      val current = preferences.getActiveSessionOnce()
      if (!current.isActive || current.isPaused || current.isBreakActive || current.isShortBreakActive) return
      val now = System.currentTimeMillis()
      val clampedMins = minutes.coerceIn(1, 5)
      val breakMillis = clampedMins * 60_000L
      val shortBreakEnd = now + breakMillis
      val updated =
        current.copy(
          isShortBreakActive = true,
          shortBreakEndTimeMillis = shortBreakEnd,
          shortBreakDurationMinutes = clampedMins,
        )
      preferences.setActiveSession(updated)
      updateSnapshotFromState(updated, now)
      scheduleCompletionAlarm(shortBreakEnd)
    }
  }

  suspend fun endShortBreak() {
    stateMutex.withLock {
      val current = preferences.getActiveSessionOnce()
      if (!current.isActive || !current.isShortBreakActive) return
      val now = System.currentTimeMillis()
      val breakStart = current.shortBreakEndTimeMillis - (current.shortBreakDurationMinutes * 60_000L)
      val elapsedBreak = (now - breakStart).coerceAtLeast(0L)
      val newEnd = current.endTimeMillis + elapsedBreak
      val updated =
        current.copy(
          isShortBreakActive = false,
          shortBreakEndTimeMillis = 0L,
          endTimeMillis = newEnd,
        )
      preferences.setActiveSession(updated)
      updateSnapshotFromState(updated, now)
      scheduleCompletionAlarm(newEnd)
      FocusMonitorService.start(context)
    }
  }

  suspend fun skipBreak(): Boolean =
    stateMutex.withLock {
      val current = preferences.getActiveSessionOnce()
      if (!current.isActive || current.currentPhase != SessionPhase.BREAK) return false
      val now = System.currentTimeMillis()
      val nextCycle = (current.currentCycle + 1).coerceAtMost(current.totalCycles)
      val workMillis = current.workDurationMinutes.coerceAtLeast(1) * 60_000L
      val nextEnd = now + workMillis
      val updated =
        current.copy(
          currentPhase = SessionPhase.FOCUS,
          currentCycle = nextCycle,
          phaseStartTimeMillis = now,
          endTimeMillis = nextEnd,
          totalDurationMillis = workMillis,
          isPaused = false,
          pausedAtMillis = 0L,
        )
      preferences.setActiveSession(updated)
      updateSnapshotFromState(updated, now)
      scheduleCompletionAlarm(nextEnd)
      FocusMonitorService.start(context)
      val settings = preferences.getSettingsOnce()
      FocusNotificationHelper.showBreakFinishedNotification(
        context = context,
        settings = settings,
        title = updated.title,
        cycle = nextCycle,
        totalCycles = updated.totalCycles,
      )
      true
    }

  suspend fun extendActiveSession(extraMinutes: Int): Boolean =
    stateMutex.withLock {
      val current = preferences.getActiveSessionOnce()
      if (!current.isActive) return false
      val extraMillis = extraMinutes.coerceIn(1, 120) * 60_000L
      val now = System.currentTimeMillis()
      val newEnd = current.endTimeMillis + extraMillis
      val newTotal = current.totalDurationMillis + extraMillis
      val updated =
        current.copy(
          endTimeMillis = newEnd,
          totalDurationMillis = newTotal,
          workDurationMinutes =
            if (current.currentPhase == SessionPhase.FOCUS)
              current.workDurationMinutes + extraMinutes.coerceIn(1, 120)
            else current.workDurationMinutes,
        )
      preferences.setActiveSession(updated)
      updateSnapshotFromState(updated, now)
      if (!updated.isPaused) {
        scheduleCompletionAlarm(newEnd)
      }
      sessionDao.getSessionById(current.sessionId)?.let { existing ->
        sessionDao.updateSession(
          existing.copy(
            durationMinutes = existing.durationMinutes + extraMinutes.coerceIn(1, 120),
            plannedEndTimeMillis = existing.plannedEndTimeMillis + extraMillis,
          )
        )
      }
      true
    }

  suspend fun stopSessionEarly(): Boolean =
    stateMutex.withLock {
      val current = preferences.getActiveSessionOnce()
      if (!current.isActive) return false
      val now = System.currentTimeMillis()
      finalizeSessionRecord(current, SessionStatus.CANCELLED, now)
      preferences.clearActiveSession()
      _liveSnapshot.value = LiveTimerSnapshot()
      cancelCompletionAlarm()
      FocusMonitorService.stop(context)
      com.example.audio.FocusSoundscapeEngine.stop()
      true
    }

  suspend fun completeExpiredSessionIfNeeded(): Boolean =
    stateMutex.withLock {
      advanceOrCompleteLocked(System.currentTimeMillis())
    }

  suspend fun restoreAfterBootOrRestart() {
    stateMutex.withLock {
      val current = preferences.getActiveSessionOnce()
      if (!current.isActive) return
      val now = System.currentTimeMillis()
      if (!current.isPaused && now >= current.endTimeMillis) {
        val transitioned = advanceOrCompleteLocked(now)
        val after = preferences.getActiveSessionOnce()
        if (after.isActive && transitioned) {
          FocusMonitorService.start(context)
        }
      } else {
        updateSnapshotFromState(current, now)
        if (!current.isPaused) {
          scheduleCompletionAlarm(current.endTimeMillis)
        }
        FocusMonitorService.start(context)
      }
    }
  }

  private suspend fun advanceOrCompleteLocked(now: Long): Boolean {
    var current = preferences.getActiveSessionOnce()
    if (!current.isActive || current.isPaused) return false

    if (current.isShortBreakActive) {
      if (now >= current.shortBreakEndTimeMillis) {
        val breakStart = current.shortBreakEndTimeMillis - (current.shortBreakDurationMinutes * 60_000L)
        val elapsedBreak = (current.shortBreakEndTimeMillis - breakStart).coerceAtLeast(0L)
        val newEnd = current.endTimeMillis + elapsedBreak
        current =
          current.copy(
            isShortBreakActive = false,
            shortBreakEndTimeMillis = 0L,
            endTimeMillis = newEnd,
          )
        preferences.setActiveSession(current)
        updateSnapshotFromState(current, now)
        scheduleCompletionAlarm(newEnd)
        FocusMonitorService.start(context)
        return true
      }
      return false
    }

    if (now < current.endTimeMillis) return false

    val settings = preferences.getSettingsOnce()
    var progressed = false

    // Fast-forward through any phases whose endTimeMillis already elapsed (e.g. while device was off)
    while (current.isActive && now >= current.endTimeMillis) {
      progressed = true
      if (
        current.currentPhase == SessionPhase.FOCUS &&
          current.breakDurationMinutes > 0 &&
          current.currentCycle < current.totalCycles
      ) {
        val breakStart = current.endTimeMillis
        val breakMillis = current.breakDurationMinutes * 60_000L
        val breakEnd = breakStart + breakMillis
        current =
          current.copy(
            currentPhase = SessionPhase.BREAK,
            phaseStartTimeMillis = breakStart,
            endTimeMillis = breakEnd,
            totalDurationMillis = breakMillis,
          )
        if (now < breakEnd) {
          preferences.setActiveSession(current)
          updateSnapshotFromState(current, now)
          scheduleCompletionAlarm(breakEnd)
          FocusNotificationHelper.showBreakStartedNotification(
            context = context,
            settings = settings,
            title = current.title,
            breakMinutes = current.breakDurationMinutes,
            cycle = current.currentCycle,
            totalCycles = current.totalCycles,
          )
          return true
        }
      } else if (
        current.currentPhase == SessionPhase.BREAK && current.currentCycle < current.totalCycles
      ) {
        val focusStart = current.endTimeMillis
        val workMillis = current.workDurationMinutes.coerceAtLeast(1) * 60_000L
        val focusEnd = focusStart + workMillis
        val nextCycle = current.currentCycle + 1
        current =
          current.copy(
            currentPhase = SessionPhase.FOCUS,
            currentCycle = nextCycle,
            phaseStartTimeMillis = focusStart,
            endTimeMillis = focusEnd,
            totalDurationMillis = workMillis,
          )
        if (now < focusEnd) {
          preferences.setActiveSession(current)
          updateSnapshotFromState(current, now)
          scheduleCompletionAlarm(focusEnd)
          FocusNotificationHelper.showBreakFinishedNotification(
            context = context,
            settings = settings,
            title = current.title,
            cycle = nextCycle,
            totalCycles = current.totalCycles,
          )
          return true
        }
      } else {
        // Final focus cycle completed
        finalizeSessionRecord(current, SessionStatus.COMPLETED, current.endTimeMillis)
        preferences.clearActiveSession()
        _liveSnapshot.value = LiveTimerSnapshot()
        cancelCompletionAlarm()
        FocusMonitorService.stop(context)
        com.example.audio.FocusSoundscapeEngine.stop()
        FocusNotificationHelper.showCompletionNotification(context, current.title, settings)
        return true
      }
    }
    return progressed
  }

  private suspend fun finalizeSessionRecord(
    state: ActiveSessionState,
    status: SessionStatus,
    actualEndMillis: Long,
  ) {
    val existing = sessionDao.getSessionById(state.sessionId) ?: return
    val breakElapsedMillis =
      if (state.totalCycles > 1 && state.breakDurationMinutes > 0) {
        val completedBreaks =
          when {
            state.currentPhase == SessionPhase.BREAK -> state.currentCycle - 1
            else -> (state.currentCycle - 1).coerceAtLeast(0)
          }
        completedBreaks * state.breakDurationMinutes * 60_000L
      } else 0L

    sessionDao.updateSession(
      existing.copy(
        actualEndTimeMillis = actualEndMillis,
        pausedAccumulatedMillis = state.pausedAccumulatedMillis + breakElapsedMillis,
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
            val refreshed = preferences.getActiveSessionOnce()
            if (!refreshed.isActive) break
          } else {
            updateSnapshotFromState(state, now)
          }
          delay(1000L)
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
