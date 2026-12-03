package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class FocusTypeConverters {
  @TypeConverter fun fromAppCategory(value: AppCategory): String = value.name

  @TypeConverter fun toAppCategory(value: String): AppCategory =
    AppCategory.entries.firstOrNull { it.name == value } ?: AppCategory.OTHER

  @TypeConverter fun fromAppBlockMode(value: AppBlockMode): String = value.name

  @TypeConverter fun toAppBlockMode(value: String): AppBlockMode =
    AppBlockMode.entries.firstOrNull { it.name == value } ?: AppBlockMode.ALLOW

  @TypeConverter fun fromSessionStatus(value: SessionStatus): String = value.name

  @TypeConverter fun toSessionStatus(value: String): SessionStatus =
    SessionStatus.entries.firstOrNull { it.name == value } ?: SessionStatus.COMPLETED

  @TypeConverter fun fromBlockReason(value: BlockReason): String = value.name

  @TypeConverter fun toBlockReason(value: String): BlockReason =
    BlockReason.entries.firstOrNull { it.name == value } ?: BlockReason.BLOCKED_APP
}

@Database(
  entities = [
    TrackedAppEntity::class,
    BlockProfileEntity::class,
    FocusSessionEntity::class,
    BlockedAttemptEntity::class,
    ScheduledSessionEntity::class,
  ],
  version = 3,
  exportSchema = false,
)
@TypeConverters(FocusTypeConverters::class)
abstract class FocusDatabase : RoomDatabase() {
  abstract fun trackedAppDao(): TrackedAppDao

  abstract fun blockProfileDao(): BlockProfileDao

  abstract fun focusSessionDao(): FocusSessionDao

  abstract fun blockedAttemptDao(): BlockedAttemptDao

  abstract fun scheduledSessionDao(): ScheduledSessionDao

  companion object {
    @Volatile private var INSTANCE: FocusDatabase? = null

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE focus_sessions ADD COLUMN studyModeName TEXT NOT NULL DEFAULT 'CUSTOM_TIMER'"
          )
          db.execSQL(
            "ALTER TABLE scheduled_sessions ADD COLUMN studyModeName TEXT NOT NULL DEFAULT 'CUSTOM_TIMER'"
          )
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("CREATE INDEX IF NOT EXISTS index_tracked_apps_category ON tracked_apps(category)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_tracked_apps_blockMode ON tracked_apps(blockMode)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_focus_sessions_startTimeMillis ON focus_sessions(startTimeMillis)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_focus_sessions_status ON focus_sessions(status)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_blocked_attempts_timestampMillis ON blocked_attempts(timestampMillis)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_blocked_attempts_packageName ON blocked_attempts(packageName)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_blocked_attempts_sessionId ON blocked_attempts(sessionId)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_scheduled_sessions_isEnabled_hourOfDay_minute ON scheduled_sessions(isEnabled, hourOfDay, minute)")
        }
      }

    fun getInstance(context: Context): FocusDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                FocusDatabase::class.java,
                "focus_guard_db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
              .fallbackToDestructiveMigration(dropAllTables = false)
              .build()
              .also { INSTANCE = it }
        }
  }
}
