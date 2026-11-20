package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AppCategory(val displayName: String) {
  SOCIAL("Social Media"),
  ENTERTAINMENT("Entertainment"),
  GAMES("Games"),
  EDUCATION("Education"),
  COMMUNICATION("Communication"),
  PRODUCTIVITY("Productivity"),
  OTHER("Other"),
}

enum class AppBlockMode(val displayName: String) {
  ALLOW("Allow"),
  BLOCK("Block"),
  SMART_YOUTUBE_SHORTS("Block Shorts Only"),
}

enum class SessionStatus(val displayName: String) {
  COMPLETED("Completed"),
  CANCELLED("Ended Early"),
  INTERRUPTED("Interrupted"),
}

enum class BlockReason(val displayName: String) {
  BLOCKED_APP("Blocked App"),
  YOUTUBE_SHORTS("YouTube Shorts"),
}

@Entity(tableName = "tracked_apps")
data class TrackedAppEntity(
  @PrimaryKey val packageName: String,
  val appName: String,
  val category: AppCategory,
  val blockMode: AppBlockMode,
  val isSystemEssential: Boolean = false,
  val userOverridden: Boolean = false,
  val lastUpdatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "block_profiles")
data class BlockProfileEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val description: String,
  val blockedPackagesCsv: String,
  val smartYoutubeShortsEnabled: Boolean = true,
  val isDefault: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val goalNote: String,
  val durationMinutes: Int,
  val startTimeMillis: Long,
  val plannedEndTimeMillis: Long,
  val actualEndTimeMillis: Long,
  val pausedAccumulatedMillis: Long = 0L,
  val status: SessionStatus,
  val blockedAppsCount: Int,
  val blockedAttemptsCount: Int = 0,
  val strictMode: Boolean = false,
)

@Entity(tableName = "blocked_attempts")
data class BlockedAttemptEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val packageName: String,
  val appName: String,
  val reason: BlockReason,
  val timestampMillis: Long = System.currentTimeMillis(),
  val sessionId: Long = 0L,
)

@Entity(tableName = "scheduled_sessions")
data class ScheduledSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val hourOfDay: Int,
  val minute: Int,
  val durationMinutes: Int,
  val daysOfWeekCsv: String,
  val isEnabled: Boolean = true,
  val strictMode: Boolean = false,
)

data class BlockedAppStat(
  val packageName: String,
  val appName: String,
  val attemptCount: Int,
)
