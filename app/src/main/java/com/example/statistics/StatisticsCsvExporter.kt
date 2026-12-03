package com.example.statistics

import com.example.database.FocusSessionEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StatisticsCsvExporter {

  fun buildCsv(
    summary: FocusStatisticsSummary,
    sessions: List<FocusSessionEntity>,
  ): String {
    val sb = StringBuilder()
    val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    sb.appendLine("# Focus Guard Productivity Summary")
    sb.appendLine("Metric,Value")
    sb.appendLine("Total Focus Minutes,${summary.totalFocusMinutes}")
    sb.appendLine("Today Focus Minutes,${summary.todayFocusMinutes}")
    sb.appendLine("Weekly Focus Minutes,${summary.weeklyFocusMinutes}")
    sb.appendLine("Monthly Focus Minutes,${summary.monthlyFocusMinutes}")
    sb.appendLine("Completed Sessions,${summary.completedSessionsCount}")
    sb.appendLine("Interrupted Sessions,${summary.interruptedSessionsCount}")
    sb.appendLine("Pomodoro Completion Rate,${summary.pomodoroCompletionRatePercent}%")
    sb.appendLine("Current Streak Days,${summary.currentStreakDays}")
    sb.appendLine("Longest Streak Days,${summary.longestStreakDays}")
    sb.appendLine("Distractions Blocked Today,${summary.totalBlockedToday}")
    sb.appendLine("Total Distractions Blocked,${summary.totalBlockedAllTime}")
    sb.appendLine()
    sb.appendLine("# Top Blocked Apps")
    sb.appendLine("App Name,Package Name,Blocked Count")
    summary.topBlockedApps.forEach { stat ->
      sb.appendLine("${escapeCsv(stat.appName)},${escapeCsv(stat.packageName)},${stat.attemptCount}")
    }
    sb.appendLine()
    sb.appendLine("# Study Sessions")
    sb.appendLine("ID,Title,Study Mode,Status,Start Time,End Time,Focused Minutes,Strict Mode,Blocked Attempts")
    sessions.forEach { session ->
      val focused = StatisticsCalculator.sessionFocusedMinutes(session)
      sb.appendLine(
        listOf(
          session.id.toString(),
          escapeCsv(session.title),
          escapeCsv(session.studyModeName),
          escapeCsv(session.status.displayName),
          escapeCsv(dateFmt.format(Date(session.startTimeMillis))),
          escapeCsv(dateFmt.format(Date(session.actualEndTimeMillis))),
          focused.toString(),
          session.strictMode.toString(),
          session.blockedAttemptsCount.toString(),
        ).joinToString(",")
      )
    }

    return sb.toString()
  }

  private fun escapeCsv(value: String): String {
    val sanitized = value.replace("\"", "\"\"")
    return if (sanitized.contains(',') || sanitized.contains('"') || sanitized.contains('\n')) {
      "\"$sanitized\""
    } else {
      sanitized
    }
  }
}
