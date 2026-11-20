package com.example.statistics

import com.example.database.BlockedAppStat
import com.example.database.FocusSessionEntity
import com.example.database.SessionStatus
import com.example.utils.TimeFormatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class DailyFocusPoint(
  val dayLabel: String,
  val minutesFocused: Int,
  val isToday: Boolean,
)

data class FocusStatisticsSummary(
  val todayFocusMinutes: Int = 0,
  val weeklyFocusMinutes: Int = 0,
  val completedSessionsCount: Int = 0,
  val totalSessionsCount: Int = 0,
  val totalBlockedToday: Int = 0,
  val weeklyDailyBreakdown: List<DailyFocusPoint> = emptyList(),
  val topBlockedApps: List<BlockedAppStat> = emptyList(),
  val recentSessions: List<FocusSessionEntity> = emptyList(),
)

object StatisticsCalculator {

  fun compute(
    sessions: List<FocusSessionEntity>,
    topBlockedApps: List<BlockedAppStat>,
    blockedTodayCount: Int,
    nowMillis: Long = System.currentTimeMillis(),
  ): FocusStatisticsSummary {
    val todayStart = TimeFormatters.startOfDayMillis(nowMillis)
    val weekStart = TimeFormatters.startOfWeekDaysAgoMillis(daysBack = 6, nowMillis = nowMillis)

    val completedSessions = sessions.filter { it.status == SessionStatus.COMPLETED }

    fun sessionFocusedMinutes(session: FocusSessionEntity): Int {
      val effectiveEnd = session.actualEndTimeMillis.coerceAtLeast(session.startTimeMillis)
      val activeSpan =
        (effectiveEnd - session.startTimeMillis - session.pausedAccumulatedMillis)
          .coerceAtLeast(0L)
      return (activeSpan / 60_000L).toInt().coerceAtLeast(
        if (session.status == SessionStatus.COMPLETED) session.durationMinutes else 0
      )
    }

    val todayMinutes =
      sessions
        .filter { it.startTimeMillis >= todayStart }
        .sumOf { sessionFocusedMinutes(it) }

    val weeklyMinutes =
      sessions
        .filter { it.startTimeMillis >= weekStart }
        .sumOf { sessionFocusedMinutes(it) }

    val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
    val dailyPoints =
      (6 downTo 0).map { daysAgo ->
        val dayStart = TimeFormatters.startOfWeekDaysAgoMillis(daysBack = daysAgo, nowMillis = nowMillis)
        val cal = Calendar.getInstance().apply {
          timeInMillis = dayStart
          add(Calendar.DAY_OF_YEAR, 1)
        }
        val dayEnd = cal.timeInMillis
        val mins =
          sessions
            .filter { it.startTimeMillis in dayStart until dayEnd }
            .sumOf { sessionFocusedMinutes(it) }
        DailyFocusPoint(
          dayLabel = dayFormat.format(dayStart),
          minutesFocused = mins,
          isToday = daysAgo == 0,
        )
      }

    return FocusStatisticsSummary(
      todayFocusMinutes = todayMinutes,
      weeklyFocusMinutes = weeklyMinutes,
      completedSessionsCount = completedSessions.size,
      totalSessionsCount = sessions.size,
      totalBlockedToday = blockedTodayCount,
      weeklyDailyBreakdown = dailyPoints,
      topBlockedApps = topBlockedApps,
      recentSessions = sessions.take(25),
    )
  }
}
