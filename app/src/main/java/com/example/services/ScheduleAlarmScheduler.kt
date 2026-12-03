package com.example.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.database.ScheduledSessionEntity
import java.util.Calendar

object ScheduleAlarmScheduler {

  private const val ACTION_TRIGGER_SCHEDULED_SESSION = "com.example.action.TRIGGER_SCHEDULED_SESSION"
  const val EXTRA_SCHEDULE_ID = "extra_schedule_id"

  fun scheduleNextOccurrence(context: Context, schedule: ScheduledSessionEntity) {
    cancelSchedule(context, schedule.id)
    if (!schedule.isEnabled) return

    val triggerMillis = computeNextTriggerMillis(schedule, System.currentTimeMillis()) ?: return
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val pendingIntent = buildPendingIntent(context, schedule.id)
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
  }

  fun cancelSchedule(context: Context, scheduleId: Long) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    alarmManager.cancel(buildPendingIntent(context, scheduleId))
  }

  suspend fun rescheduleAll(context: Context, schedules: List<ScheduledSessionEntity>) {
    schedules.forEach { schedule ->
      if (schedule.isEnabled) {
        scheduleNextOccurrence(context, schedule)
      } else {
        cancelSchedule(context, schedule.id)
      }
    }
  }

  fun computeNextTriggerMillis(
    schedule: ScheduledSessionEntity,
    nowMillis: Long = System.currentTimeMillis(),
  ): Long? {
    val allowedDays = parseDaysOfWeek(schedule.daysOfWeekCsv)
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }

    for (offsetDays in 0..7) {
      val candidate =
        (cal.clone() as Calendar).apply {
          add(Calendar.DAY_OF_YEAR, offsetDays)
          set(Calendar.HOUR_OF_DAY, schedule.hourOfDay.coerceIn(0, 23))
          set(Calendar.MINUTE, schedule.minute.coerceIn(0, 59))
          set(Calendar.SECOND, 0)
          set(Calendar.MILLISECOND, 0)
        }
      if (candidate.timeInMillis <= nowMillis) continue
      val dayConst = candidate.get(Calendar.DAY_OF_WEEK)
      if (allowedDays.isEmpty() || dayConst in allowedDays) {
        return candidate.timeInMillis
      }
    }
    return null
  }

  private fun parseDaysOfWeek(csv: String): Set<Int> {
    if (csv.isBlank()) return emptySet()
    return csv
      .split(',')
      .mapNotNull { token ->
        when (token.trim().lowercase().take(3)) {
          "sun" -> Calendar.SUNDAY
          "mon" -> Calendar.MONDAY
          "tue" -> Calendar.TUESDAY
          "wed" -> Calendar.WEDNESDAY
          "thu" -> Calendar.THURSDAY
          "fri" -> Calendar.FRIDAY
          "sat" -> Calendar.SATURDAY
          else -> null
        }
      }
      .toSet()
  }

  private fun buildPendingIntent(context: Context, scheduleId: Long): PendingIntent {
    val intent =
      Intent(context, ScheduledSessionReceiver::class.java).apply {
        action = ACTION_TRIGGER_SCHEDULED_SESSION
        putExtra(EXTRA_SCHEDULE_ID, scheduleId)
      }
    val reqCode = 50_000 + (scheduleId.toInt() and 0x0FFF)
    return PendingIntent.getBroadcast(
      context,
      reqCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}
