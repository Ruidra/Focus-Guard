package com.example.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.FocusGuardApplication
import com.example.database.StudyMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ScheduledSessionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val scheduleId = intent?.getLongExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_ID, -1L) ?: -1L
    if (scheduleId <= 0L) return

    val pendingResult = goAsync()
    val app = context.applicationContext as? FocusGuardApplication
    if (app == null) {
      pendingResult.finish()
      return
    }

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val now = System.currentTimeMillis()
        synchronized(triggerLock) {
          if (lastScheduleId == scheduleId && (now - lastTriggerMillis) < 55_000L) {
            return@launch
          }
          lastScheduleId = scheduleId
          lastTriggerMillis = now
        }

        val schedule = app.database.scheduledSessionDao().getScheduleById(scheduleId) ?: return@launch
        if (!schedule.isEnabled) return@launch

        // Reschedule the next weekly/daily occurrence right away
        ScheduleAlarmScheduler.scheduleNextOccurrence(context, schedule)

        // Start scheduled study session only if no other focus session is currently active
        val currentSession = app.preferencesRepository.getActiveSessionOnce()
        if (!currentSession.isActive) {
          val mode =
            StudyMode.entries.firstOrNull { it.name == schedule.studyModeName }
              ?: StudyMode.CUSTOM_TIMER
          val settings = app.preferencesRepository.getSettingsOnce()
          val workMins =
            when (mode) {
              StudyMode.POMODORO_25_5 -> 25
              StudyMode.DEEP_50_10 -> 50
              StudyMode.CUSTOM_INTERVALS -> settings.customWorkMinutes
              StudyMode.CUSTOM_TIMER -> schedule.durationMinutes
            }
          val breakMins =
            when (mode) {
              StudyMode.POMODORO_25_5 -> 5
              StudyMode.DEEP_50_10 -> 10
              StudyMode.CUSTOM_INTERVALS -> settings.customBreakMinutes
              StudyMode.CUSTOM_TIMER -> 0
            }
          val cycles =
            if (mode == StudyMode.CUSTOM_TIMER) 1
            else (schedule.durationMinutes / workMins.coerceAtLeast(1)).coerceIn(1, 8)

          app.repository.startFocusSession(
            title = schedule.title,
            goalNote = "Scheduled study session",
            durationMinutes = workMins,
            strictMode = schedule.strictMode,
            studyMode = mode,
            breakMinutes = breakMins,
            totalCycles = cycles,
          )
          ServiceDiagnosticsTracker.markMonitorServiceState(
            active = true,
            note = "Scheduled session started: ${schedule.title}",
          )
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    private val triggerLock = Any()
    private var lastScheduleId: Long = -1L
    private var lastTriggerMillis: Long = 0L
  }
}
