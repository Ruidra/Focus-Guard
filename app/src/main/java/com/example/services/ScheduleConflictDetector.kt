package com.example.services

import com.example.database.ScheduledSessionEntity

data class ScheduleConflict(
  val conflictingSchedule: ScheduledSessionEntity,
  val sharedDays: List<String>,
)

object ScheduleConflictDetector {

  private val allDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

  fun findConflict(
    candidateHour: Int,
    candidateMinute: Int,
    candidateDurationMinutes: Int,
    candidateDaysCsv: String,
    existingSchedules: List<ScheduledSessionEntity>,
    ignoreScheduleId: Long = -1L,
  ): ScheduleConflict? {
    val candidateDays = parseDayTokens(candidateDaysCsv)
    val cStart = candidateHour.coerceIn(0, 23) * 60 + candidateMinute.coerceIn(0, 59)
    val cEnd = cStart + candidateDurationMinutes.coerceIn(5, 720)

    for (existing in existingSchedules) {
      if (!existing.isEnabled || existing.id == ignoreScheduleId) continue
      val existingDays = parseDayTokens(existing.daysOfWeekCsv)
      val shared = candidateDays.intersect(existingDays)
      if (shared.isEmpty()) continue

      val eStart = existing.hourOfDay.coerceIn(0, 23) * 60 + existing.minute.coerceIn(0, 59)
      val eEnd = eStart + existing.durationMinutes.coerceIn(5, 720)

      // Check standard overlap or midnight wrap overlap
      val overlapsSameDay = cStart < eEnd && eStart < cEnd
      val wrapsMidnightA = cEnd > 1440 && (eStart < (cEnd - 1440))
      val wrapsMidnightB = eEnd > 1440 && (cStart < (eEnd - 1440))

      if (overlapsSameDay || wrapsMidnightA || wrapsMidnightB) {
        return ScheduleConflict(
          conflictingSchedule = existing,
          sharedDays = shared.toList(),
        )
      }
    }
    return null
  }

  private fun parseDayTokens(csv: String): Set<String> {
    if (csv.isBlank()) return allDays.toSet()
    val parsed =
      csv.split(',').mapNotNull { token ->
        val norm = token.trim().lowercase().take(3)
        allDays.firstOrNull { it.lowercase() == norm }
      }.toSet()
    return parsed.ifEmpty { allDays.toSet() }
  }
}
