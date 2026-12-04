package com.example.utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TimeFormatters {

  fun formatCountdown(remainingMillis: Long): String {
    val totalSeconds = (remainingMillis.coerceAtLeast(0L) + 999L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
      String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
  }

  fun formatDurationMinutes(minutes: Int): String {
    val clamped = minutes.coerceAtLeast(0)
    val h = clamped / 60
    val m = clamped % 60
    return when {
      h > 0 && m > 0 -> "${h}h ${m}m"
      h > 0 -> "${h}h"
      else -> "${m}m"
    }
  }

  fun formatTimeOfDay(timeMillis: Long): String {
    val sdf = SimpleDateFormat("h:mm a", Locale.getDefault())
    return sdf.format(Date(timeMillis))
  }

  fun formatDateHeader(timeMillis: Long = System.currentTimeMillis()): String {
    val sdf = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
    return sdf.format(Date(timeMillis))
  }

  fun formatSessionDate(timeMillis: Long): String {
    val sdf = SimpleDateFormat("MMM d • h:mm a", Locale.getDefault())
    return sdf.format(Date(timeMillis))
  }

  fun greetingForHour(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String =
    when (hourOfDay) {
      in 5..11 -> "Good morning"
      in 12..16 -> "Good afternoon"
      in 17..21 -> "Good evening"
      else -> "Late night focus"
    }

  fun startOfDayMillis(timeMillis: Long = System.currentTimeMillis()): Long {
    val cal =
      Calendar.getInstance().apply {
        this.timeInMillis = timeMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    return cal.timeInMillis
  }

  fun startOfWeekDaysAgoMillis(daysBack: Int = 6, nowMillis: Long = System.currentTimeMillis()): Long {
    val cal =
      Calendar.getInstance().apply {
        this.timeInMillis = startOfDayMillis(nowMillis)
        add(Calendar.DAY_OF_YEAR, -daysBack)
      }
    return cal.timeInMillis
  }

  fun dateKeyForMillis(timeMillis: Long = System.currentTimeMillis()): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date(timeMillis))
  }

  fun formatHoursDecimal(minutes: Int): String {
    val hours = minutes.coerceAtLeast(0) / 60f
    return String.format(Locale.US, "%.1fh", hours)
  }
}
