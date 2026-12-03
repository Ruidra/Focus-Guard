package com.example.statistics

import com.example.database.BlockedAppStat
import com.example.database.FocusSessionEntity
import com.example.database.SessionStatus
import com.example.database.StudyMode
import com.example.utils.TimeFormatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

data class DailyFocusPoint(
  val dayLabel: String,
  val minutesFocused: Int,
  val isToday: Boolean,
)

data class TimelineSessionPoint(
  val title: String,
  val startHourFraction: Float,
  val durationMinutes: Int,
  val completed: Boolean,
  val startTimeLabel: String,
)

data class StreakDayCell(
  val dayOfMonth: Int,
  val minutesFocused: Int,
  val isToday: Boolean,
)

data class FocusStatisticsSummary(
  val totalFocusMinutes: Int = 0,
  val todayFocusMinutes: Int = 0,
  val weeklyFocusMinutes: Int = 0,
  val monthlyFocusMinutes: Int = 0,
  val completedSessionsCount: Int = 0,
  val interruptedSessionsCount: Int = 0,
  val totalSessionsCount: Int = 0,
  val pomodoroCompletedCount: Int = 0,
  val pomodoroTotalCount: Int = 0,
  val pomodoroCompletionRatePercent: Int = 0,
  val totalBlockedToday: Int = 0,
  val totalBlockedAllTime: Int = 0,
  val currentStreakDays: Int = 0,
  val longestStreakDays: Int = 0,
  val weeklyDailyBreakdown: List<DailyFocusPoint> = emptyList(),
  val monthlyDailyBreakdown: List<DailyFocusPoint> = emptyList(),
  val todayTimeline: List<TimelineSessionPoint> = emptyList(),
  val streakCalendarDays: List<StreakDayCell> = emptyList(),
  val topBlockedApps: List<BlockedAppStat> = emptyList(),
  val recentSessions: List<FocusSessionEntity> = emptyList(),
)

object StatisticsCalculator {

  fun sessionFocusedMinutes(session: FocusSessionEntity): Int {
    val effectiveEnd = session.actualEndTimeMillis.coerceAtLeast(session.startTimeMillis)
    val activeSpan =
      (effectiveEnd - session.startTimeMillis - session.pausedAccumulatedMillis)
        .coerceAtLeast(0L)
    return (activeSpan / 60_000L).toInt().coerceAtLeast(
      if (session.status == SessionStatus.COMPLETED) session.durationMinutes else 0
    )
  }

  fun compute(
    sessions: List<FocusSessionEntity>,
    topBlockedApps: List<BlockedAppStat>,
    blockedTodayCount: Int,
    totalBlockedAllTime: Int = blockedTodayCount,
    nowMillis: Long = System.currentTimeMillis(),
  ): FocusStatisticsSummary {
    val todayStart = TimeFormatters.startOfDayMillis(nowMillis)
    val weekStart = TimeFormatters.startOfWeekDaysAgoMillis(daysBack = 6, nowMillis = nowMillis)
    val monthStart = TimeFormatters.startOfWeekDaysAgoMillis(daysBack = 29, nowMillis = nowMillis)

    val completedSessions = sessions.filter { it.status == SessionStatus.COMPLETED }
    val interruptedSessions =
      sessions.filter {
        it.status == SessionStatus.CANCELLED || it.status == SessionStatus.INTERRUPTED
      }

    val pomodoroSessions =
      sessions.filter {
        it.studyModeName == StudyMode.POMODORO_25_5.name ||
          it.studyModeName == StudyMode.DEEP_50_10.name ||
          it.studyModeName == StudyMode.CUSTOM_INTERVALS.name
      }
    val pomodoroCompleted = pomodoroSessions.count { it.status == SessionStatus.COMPLETED }
    val pomodoroRate =
      if (pomodoroSessions.isEmpty()) 0
      else ((pomodoroCompleted.toFloat() / pomodoroSessions.size.toFloat()) * 100f).roundToInt().coerceIn(0, 100)

    val totalMinutes = sessions.sumOf { sessionFocusedMinutes(it) }
    val todayMinutes =
      sessions.filter { it.startTimeMillis >= todayStart }.sumOf { sessionFocusedMinutes(it) }
    val weeklyMinutes =
      sessions.filter { it.startTimeMillis >= weekStart }.sumOf { sessionFocusedMinutes(it) }
    val monthlyMinutes =
      sessions.filter { it.startTimeMillis >= monthStart }.sumOf { sessionFocusedMinutes(it) }

    val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
    val shortDateFormat = SimpleDateFormat("d", Locale.getDefault())

    val dailyPoints =
      (6 downTo 0).map { daysAgo ->
        val dayStart = TimeFormatters.startOfWeekDaysAgoMillis(daysBack = daysAgo, nowMillis = nowMillis)
        val cal = Calendar.getInstance().apply { timeInMillis = dayStart; add(Calendar.DAY_OF_YEAR, 1) }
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

    val monthlyPoints =
      (29 downTo 0).map { daysAgo ->
        val dayStart = TimeFormatters.startOfWeekDaysAgoMillis(daysBack = daysAgo, nowMillis = nowMillis)
        val cal = Calendar.getInstance().apply { timeInMillis = dayStart; add(Calendar.DAY_OF_YEAR, 1) }
        val dayEnd = cal.timeInMillis
        val mins =
          sessions
            .filter { it.startTimeMillis in dayStart until dayEnd }
            .sumOf { sessionFocusedMinutes(it) }
        DailyFocusPoint(
          dayLabel = shortDateFormat.format(dayStart),
          minutesFocused = mins,
          isToday = daysAgo == 0,
        )
      }

    val streakCalendar =
      (27 downTo 0).map { daysAgo ->
        val dayStart = TimeFormatters.startOfWeekDaysAgoMillis(daysBack = daysAgo, nowMillis = nowMillis)
        val cal = Calendar.getInstance().apply { timeInMillis = dayStart }
        val dom = cal.get(Calendar.DAY_OF_MONTH)
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val dayEnd = cal.timeInMillis
        val mins =
          sessions
            .filter { it.startTimeMillis in dayStart until dayEnd }
            .sumOf { sessionFocusedMinutes(it) }
        StreakDayCell(
          dayOfMonth = dom,
          minutesFocused = mins,
          isToday = daysAgo == 0,
        )
      }

    val tomorrowStart =
      Calendar.getInstance().apply { timeInMillis = todayStart; add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
    val todayTimeline =
      sessions
        .filter { it.startTimeMillis in todayStart until tomorrowStart }
        .sortedBy { it.startTimeMillis }
        .map { session ->
          val cal = Calendar.getInstance().apply { timeInMillis = session.startTimeMillis }
          val hourFrac = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
          TimelineSessionPoint(
            title = session.title,
            startHourFraction = hourFrac.coerceIn(0f, 24f),
            durationMinutes = sessionFocusedMinutes(session).coerceAtLeast(1),
            completed = session.status == SessionStatus.COMPLETED,
            startTimeLabel = TimeFormatters.formatTimeOfDay(session.startTimeMillis),
          )
        }

    val activeDayStarts =
      sessions
        .filter { sessionFocusedMinutes(it) > 0 || it.status == SessionStatus.COMPLETED }
        .map { TimeFormatters.startOfDayMillis(it.startTimeMillis) }
        .toSortedSet()

    val (currentStreak, longestStreak) = computeStreaks(activeDayStarts, todayStart)

    return FocusStatisticsSummary(
      totalFocusMinutes = totalMinutes,
      todayFocusMinutes = todayMinutes,
      weeklyFocusMinutes = weeklyMinutes,
      monthlyFocusMinutes = monthlyMinutes,
      completedSessionsCount = completedSessions.size,
      interruptedSessionsCount = interruptedSessions.size,
      totalSessionsCount = sessions.size,
      pomodoroCompletedCount = pomodoroCompleted,
      pomodoroTotalCount = pomodoroSessions.size,
      pomodoroCompletionRatePercent = pomodoroRate,
      totalBlockedToday = blockedTodayCount,
      totalBlockedAllTime = totalBlockedAllTime,
      currentStreakDays = currentStreak,
      longestStreakDays = longestStreak,
      weeklyDailyBreakdown = dailyPoints,
      monthlyDailyBreakdown = monthlyPoints,
      todayTimeline = todayTimeline,
      streakCalendarDays = streakCalendar,
      topBlockedApps = topBlockedApps,
      recentSessions = sessions.take(25),
    )
  }

  private fun computeStreaks(
    sortedActiveDays: Set<Long>,
    todayStartMillis: Long,
  ): Pair<Int, Int> {
    if (sortedActiveDays.isEmpty()) return 0 to 0

    val ordered = sortedActiveDays.toList().sorted()
    var longest = 1
    var run = 1
    for (i in 1 until ordered.size) {
      val prevCal = Calendar.getInstance().apply { timeInMillis = ordered[i - 1]; add(Calendar.DAY_OF_YEAR, 1) }
      if (TimeFormatters.startOfDayMillis(prevCal.timeInMillis) == ordered[i]) {
        run++
        if (run > longest) longest = run
      } else {
        run = 1
      }
    }

    val yesterdayStart =
      Calendar.getInstance()
        .apply {
          timeInMillis = todayStartMillis
          add(Calendar.DAY_OF_YEAR, -1)
        }
        .timeInMillis
        .let { TimeFormatters.startOfDayMillis(it) }

    var cursor =
      when {
        todayStartMillis in sortedActiveDays -> todayStartMillis
        yesterdayStart in sortedActiveDays -> yesterdayStart
        else -> return 0 to longest
      }

    var current = 0
    while (cursor in sortedActiveDays) {
      current++
      val prev =
        Calendar.getInstance()
          .apply {
            timeInMillis = cursor
            add(Calendar.DAY_OF_YEAR, -1)
          }
          .timeInMillis
      cursor = TimeFormatters.startOfDayMillis(prev)
    }
    return current to longest.coerceAtLeast(current)
  }
}
