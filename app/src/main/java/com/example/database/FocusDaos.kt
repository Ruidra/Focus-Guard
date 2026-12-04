package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackedAppDao {
  @Query("SELECT * FROM tracked_apps ORDER BY appName COLLATE NOCASE ASC")
  fun observeAllApps(): Flow<List<TrackedAppEntity>>

  @Query("SELECT * FROM tracked_apps")
  suspend fun getAllAppsOnce(): List<TrackedAppEntity>

  @Query("SELECT * FROM tracked_apps WHERE packageName = :packageName LIMIT 1")
  suspend fun getApp(packageName: String): TrackedAppEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertApps(apps: List<TrackedAppEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertApp(app: TrackedAppEntity)

  @Query("UPDATE tracked_apps SET blockMode = :mode, userOverridden = 1, lastUpdatedAt = :now WHERE packageName = :packageName AND isSystemEssential = 0")
  suspend fun updateBlockMode(packageName: String, mode: AppBlockMode, now: Long = System.currentTimeMillis())

  @Query("UPDATE tracked_apps SET category = :category, userOverridden = 1, lastUpdatedAt = :now WHERE packageName = :packageName")
  suspend fun updateCategory(packageName: String, category: AppCategory, now: Long = System.currentTimeMillis())

  @Query("UPDATE tracked_apps SET blockMode = :mode, userOverridden = 1, lastUpdatedAt = :now WHERE category IN (:categories) AND isSystemEssential = 0 AND packageName != :youtubePackage")
  suspend fun updateBlockModeByCategories(
    categories: List<AppCategory>,
    mode: AppBlockMode,
    youtubePackage: String = "com.google.android.youtube",
    now: Long = System.currentTimeMillis(),
  )

  @Query("UPDATE tracked_apps SET blockMode = :mode, userOverridden = 1, lastUpdatedAt = :now WHERE isSystemEssential = 0")
  suspend fun updateAllNonEssentialBlockMode(mode: AppBlockMode, now: Long = System.currentTimeMillis())

  @Query("DELETE FROM tracked_apps")
  suspend fun deleteAll()
}

@Dao
interface BlockProfileDao {
  @Query("SELECT * FROM block_profiles ORDER BY isDefault DESC, createdAt ASC")
  fun observeProfiles(): Flow<List<BlockProfileEntity>>

  @Query("SELECT * FROM block_profiles")
  suspend fun getProfilesOnce(): List<BlockProfileEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertProfile(profile: BlockProfileEntity): Long

  @Update
  suspend fun updateProfile(profile: BlockProfileEntity)

  @Query("DELETE FROM block_profiles WHERE id = :id AND isDefault = 0")
  suspend fun deleteProfile(id: Long)

  @Query("DELETE FROM block_profiles")
  suspend fun deleteAll()
}

@Dao
interface FocusSessionDao {
  @Query("SELECT * FROM focus_sessions ORDER BY startTimeMillis DESC")
  fun observeAllSessions(): Flow<List<FocusSessionEntity>>

  @Query("SELECT * FROM focus_sessions WHERE id = :id LIMIT 1")
  suspend fun getSessionById(id: Long): FocusSessionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSession(session: FocusSessionEntity): Long

  @Update
  suspend fun updateSession(session: FocusSessionEntity)

  @Query("DELETE FROM focus_sessions")
  suspend fun deleteAll()
}

@Dao
interface BlockedAttemptDao {
  @Query("SELECT * FROM blocked_attempts ORDER BY timestampMillis DESC LIMIT 100")
  fun observeRecentAttempts(): Flow<List<BlockedAttemptEntity>>

  @Query(
    """
    SELECT packageName, appName, COUNT(*) AS attemptCount
    FROM blocked_attempts
    GROUP BY packageName, appName
    ORDER BY attemptCount DESC
    LIMIT 8
    """
  )
  fun observeTopBlockedApps(): Flow<List<BlockedAppStat>>

  @Query("SELECT COUNT(*) FROM blocked_attempts")
  fun observeTotalBlockedCount(): Flow<Int>

  @Query("SELECT COUNT(*) FROM blocked_attempts WHERE timestampMillis >= :sinceMillis")
  fun observeBlockedCountSince(sinceMillis: Long): Flow<Int>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAttempt(attempt: BlockedAttemptEntity): Long

  @Query("DELETE FROM blocked_attempts")
  suspend fun deleteAll()
}

@Dao
interface ScheduledSessionDao {
  @Query("SELECT * FROM scheduled_sessions ORDER BY hourOfDay ASC, minute ASC")
  fun observeSchedules(): Flow<List<ScheduledSessionEntity>>

  @Query("SELECT * FROM scheduled_sessions WHERE isEnabled = 1")
  suspend fun getEnabledSchedulesOnce(): List<ScheduledSessionEntity>

  @Query("SELECT * FROM scheduled_sessions WHERE id = :id LIMIT 1")
  suspend fun getScheduleById(id: Long): ScheduledSessionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSchedule(schedule: ScheduledSessionEntity): Long

  @Query("UPDATE scheduled_sessions SET isEnabled = :enabled WHERE id = :id")
  suspend fun setScheduleEnabled(id: Long, enabled: Boolean)

  @Query("DELETE FROM scheduled_sessions WHERE id = :id")
  suspend fun deleteSchedule(id: Long)

  @Query("DELETE FROM scheduled_sessions")
  suspend fun deleteAll()
}

@Dao
interface StudyTaskDao {
  @Query("SELECT * FROM study_tasks ORDER BY isCompleted ASC, createdAtMillis DESC")
  fun observeTasks(): Flow<List<StudyTaskEntity>>

  @Query("SELECT COUNT(*) FROM study_tasks WHERE isCompleted = 1")
  fun observeCompletedCount(): Flow<Int>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTask(task: StudyTaskEntity): Long

  @Query("UPDATE study_tasks SET isCompleted = :completed, completedAtMillis = :completedAt WHERE id = :id")
  suspend fun setCompleted(id: Long, completed: Boolean, completedAt: Long)

  @Query("DELETE FROM study_tasks WHERE id = :id")
  suspend fun deleteTask(id: Long)

  @Query("DELETE FROM study_tasks WHERE isCompleted = 1")
  suspend fun clearCompleted()

  @Query("DELETE FROM study_tasks")
  suspend fun deleteAll()
}

@Dao
interface DailyStudyGoalDao {
  @Query("SELECT * FROM daily_study_goals WHERE dateKey = :dateKey LIMIT 1")
  fun observeGoalForDate(dateKey: String): Flow<DailyStudyGoalEntity?>

  @Query("SELECT * FROM daily_study_goals WHERE dateKey = :dateKey LIMIT 1")
  suspend fun getGoalForDateOnce(dateKey: String): DailyStudyGoalEntity?

  @Query("SELECT * FROM daily_study_goals ORDER BY dateKey DESC LIMIT 14")
  fun observeRecentGoals(): Flow<List<DailyStudyGoalEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertGoal(goal: DailyStudyGoalEntity)

  @Query("DELETE FROM daily_study_goals")
  suspend fun deleteAll()
}
