package com.example.database

import androidx.room.Entity
import androidx.room.Index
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
  SMART_REELS_ONLY("Block Reels / Short Feed"),
}

enum class StudyMode(val displayName: String, val defaultWorkMinutes: Int, val defaultBreakMinutes: Int) {
  CUSTOM_TIMER("Study Timer", 60, 0),
  POMODORO_25_5("Pomodoro 25/5", 25, 5),
  DEEP_50_10("Deep 50/10", 50, 10),
  CUSTOM_INTERVALS("Custom Intervals", 45, 10),
}

enum class SessionPhase(val displayName: String) {
  FOCUS("Focus"),
  BREAK("Break"),
}

enum class SessionStatus(val displayName: String) {
  COMPLETED("Completed"),
  CANCELLED("Ended Early"),
  INTERRUPTED("Interrupted"),
}

enum class BlockReason(val displayName: String) {
  BLOCKED_APP("Blocked App"),
  YOUTUBE_SHORTS("YouTube Shorts"),
  INSTAGRAM_REELS("Instagram Reels"),
  FACEBOOK_REELS("Facebook Reels"),
  TIKTOK_FEED("TikTok For You"),
  BROWSER_SHORT_FORM("Short-Form Video URL"),
}

@Entity(
  tableName = "tracked_apps",
  indices = [
    Index(value = ["category"]),
    Index(value = ["blockMode"]),
  ],
)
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

@Entity(
  tableName = "focus_sessions",
  indices = [
    Index(value = ["startTimeMillis"]),
    Index(value = ["status"]),
  ],
)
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
  val studyModeName: String = StudyMode.CUSTOM_TIMER.name,
)

@Entity(
  tableName = "blocked_attempts",
  indices = [
    Index(value = ["timestampMillis"]),
    Index(value = ["packageName"]),
    Index(value = ["sessionId"]),
  ],
)
data class BlockedAttemptEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val packageName: String,
  val appName: String,
  val reason: BlockReason,
  val timestampMillis: Long = System.currentTimeMillis(),
  val sessionId: Long = 0L,
)

@Entity(
  tableName = "scheduled_sessions",
  indices = [
    Index(value = ["isEnabled", "hourOfDay", "minute"]),
  ],
)
data class ScheduledSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val hourOfDay: Int,
  val minute: Int,
  val durationMinutes: Int,
  val daysOfWeekCsv: String,
  val isEnabled: Boolean = true,
  val strictMode: Boolean = false,
  val studyModeName: String = StudyMode.CUSTOM_TIMER.name,
)

@Entity(
  tableName = "study_tasks",
  indices = [
    Index(value = ["isCompleted", "createdAtMillis"]),
  ],
)
data class StudyTaskEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val isCompleted: Boolean = false,
  val createdAtMillis: Long = System.currentTimeMillis(),
  val completedAtMillis: Long = 0L,
)

@Entity(
  tableName = "daily_study_goals",
  indices = [
    Index(value = ["updatedAtMillis"]),
  ],
)
data class DailyStudyGoalEntity(
  @PrimaryKey val dateKey: String,
  val targetHours: Float = 2.0f,
  val loggedMinutes: Int = 0,
  val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class BlockedAppStat(
  val packageName: String,
  val appName: String,
  val attemptCount: Int,
)
