package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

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
  version = 1,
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

    fun getInstance(context: Context): FocusDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                FocusDatabase::class.java,
                "focus_guard_db",
              )
              .fallbackToDestructiveMigration(dropAllTables = false)
              .build()
              .also { INSTANCE = it }
        }
  }
}
