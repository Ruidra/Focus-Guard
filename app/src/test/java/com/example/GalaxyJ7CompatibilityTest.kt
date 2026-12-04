package com.example

import android.app.NotificationManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.provider.Settings
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.example.blocking.BlockingDecision
import com.example.blocking.BlockingPolicyEngine
import com.example.blocking.EssentialAppsPolicy
import com.example.database.FocusDatabase
import com.example.permissions.PermissionStatusHelper
import com.example.settings.ActiveSessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * Verifies backward compatibility across Android 7.0 (API 24) and Android 8.1 Oreo (API 27)
 * devices, including Samsung Galaxy J7 compatibility paths and Room v1 -> v3 migrations.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class GalaxyJ7CompatibilityTest {

  @Test
  fun `notification settings intent falls back to app details on API 24`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val intent = PermissionStatusHelper.appNotificationSettingsIntent(context)
    assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
    assertTrue(PermissionStatusHelper.isNotificationPermissionGranted(context))
  }

  @Test
  @Config(sdk = [27])
  fun `Android 8_1 Oreo creates notification channels and resolves app notification settings`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    assertNotNull(manager.getNotificationChannel(FocusGuardApplication.CHANNEL_ACTIVE_SESSION))
    assertNotNull(manager.getNotificationChannel(FocusGuardApplication.CHANNEL_SESSION_ALERTS))
    assertNotNull(manager.getNotificationChannel(FocusGuardApplication.CHANNEL_SESSION_COMPLETE))

    val intent = PermissionStatusHelper.appNotificationSettingsIntent(context)
    assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, intent.action)
    assertEquals(context.packageName, intent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
  }

  @Test
  @Config(sdk = [27])
  fun `social package detection, dialer allowlist, and Room migrations 1_to_3 work cleanly on Android 8_1`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val shadowPm = Shadows.shadowOf(context.packageManager)
    listOf(
      EssentialAppsPolicy.INSTAGRAM_PACKAGE to "Instagram",
      EssentialAppsPolicy.FACEBOOK_PACKAGE to "Facebook",
      EssentialAppsPolicy.WHATSAPP_PACKAGE to "WhatsApp",
    ).forEach { (pkg, label) ->
      shadowPm.installPackage(
        PackageInfo().apply {
          packageName = pkg
          applicationInfo =
            ApplicationInfo().apply {
              packageName = pkg
              nonLocalizedLabel = label
            }
        }
      )
    }

    val detected = EssentialAppsPolicy.getInstalledFeaturedSocialApps(context)
    assertEquals(3, detected.size)

    val now = 1_700_000_000_000L
    val session =
      ActiveSessionState(
        isActive = true,
        startTimeMillis = now,
        endTimeMillis = now + 120 * 60_000L,
        totalDurationMillis = 120 * 60_000L,
        blockedPackages = detected.map { it.packageName }.toSet(),
      )
    val policy = BlockingPolicyEngine()
    val protected = EssentialAppsPolicy.getProtectedPackages(context)

    assertTrue(
      policy.evaluateForegroundPackage(
        EssentialAppsPolicy.WHATSAPP_PACKAGE,
        session,
        protected,
        now,
      ) is BlockingDecision.BlockApp
    )
    assertEquals(
      BlockingDecision.Allow,
      policy.evaluateForegroundPackage("com.samsung.android.dialer", session, protected, now),
    )
    assertEquals(
      BlockingDecision.Allow,
      policy.evaluateForegroundPackage("com.samsung.android.messaging", session, protected, now),
    )

    // Verify Room v1 -> v2 -> v3 -> v4 schema migrations execute cleanly on API 27 SQLite
    val helper =
      FrameworkSQLiteOpenHelperFactory()
        .create(
          SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(
              object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                  db.execSQL(
                    "CREATE TABLE tracked_apps (packageName TEXT PRIMARY KEY NOT NULL, appName TEXT NOT NULL, category TEXT NOT NULL, blockMode TEXT NOT NULL, isRecommendedDistraction INTEGER NOT NULL, isInstalled INTEGER NOT NULL, lastUpdatedMillis INTEGER NOT NULL)"
                  )
                  db.execSQL(
                    "CREATE TABLE focus_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, goalNote TEXT NOT NULL, durationMinutes INTEGER NOT NULL, startTimeMillis INTEGER NOT NULL, plannedEndTimeMillis INTEGER NOT NULL, actualEndTimeMillis INTEGER NOT NULL, pausedAccumulatedMillis INTEGER NOT NULL, status TEXT NOT NULL, blockedAppsCount INTEGER NOT NULL, blockedAttemptsCount INTEGER NOT NULL, strictMode INTEGER NOT NULL)"
                  )
                  db.execSQL(
                    "CREATE TABLE blocked_attempts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, packageName TEXT NOT NULL, appName TEXT NOT NULL, reason TEXT NOT NULL, timestampMillis INTEGER NOT NULL, sessionId INTEGER NOT NULL)"
                  )
                  db.execSQL(
                    "CREATE TABLE scheduled_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, goalNote TEXT NOT NULL, hourOfDay INTEGER NOT NULL, minute INTEGER NOT NULL, durationMinutes INTEGER NOT NULL, daysOfWeekCsv TEXT NOT NULL, strictMode INTEGER NOT NULL, isEnabled INTEGER NOT NULL, blockYoutubeShorts INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL)"
                  )
                }

                override fun onUpgrade(
                  db: androidx.sqlite.db.SupportSQLiteDatabase,
                  oldVersion: Int,
                  newVersion: Int,
                ) {}
              }
            )
            .build()
        )
    try {
      val db = helper.writableDatabase
      FocusDatabase.MIGRATION_1_2.migrate(db)
      FocusDatabase.MIGRATION_2_3.migrate(db)
      FocusDatabase.MIGRATION_3_4.migrate(db)
      FocusDatabase.MIGRATION_4_5.migrate(db)
      db.query("SELECT studyModeName FROM focus_sessions").close()
      db.query("SELECT studyModeName FROM scheduled_sessions").close()
      db.query("SELECT COUNT(*) FROM study_tasks").close()
      db.query("SELECT COUNT(*) FROM daily_study_goals").close()
    } finally {
      helper.close()
    }
  }
}
