package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.blocking.AppCatalogManager
import com.example.database.FocusDatabase
import com.example.repository.FocusRepository
import com.example.settings.FocusPreferencesRepository
import com.example.timer.FocusTimerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FocusGuardApplication : Application() {

  lateinit var database: FocusDatabase
    private set

  lateinit var preferencesRepository: FocusPreferencesRepository
    private set

  lateinit var appCatalogManager: AppCatalogManager
    private set

  lateinit var timerEngine: FocusTimerEngine
    private set

  lateinit var repository: FocusRepository
    private set

  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onCreate() {
    super.onCreate()
    createNotificationChannels()
    database = FocusDatabase.getInstance(this)
    preferencesRepository = FocusPreferencesRepository(this)
    appCatalogManager = AppCatalogManager(this)
    timerEngine = FocusTimerEngine(this, preferencesRepository, database.focusSessionDao())
    repository =
      FocusRepository(this, database, preferencesRepository, appCatalogManager, timerEngine)

    appScope.launch {
      repository.initializeAndSyncApps()
      timerEngine.restoreAfterBootOrRestart()
    }
  }

  private fun createNotificationChannels() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = getSystemService(NotificationManager::class.java) ?: return

    val activeChannel =
      NotificationChannel(
        CHANNEL_ACTIVE_SESSION,
        "Active Focus Session",
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = "Displays live countdown while a Focus Guard study session or break is running."
        setShowBadge(false)
      }

    val alertsChannel =
      NotificationChannel(
        CHANNEL_SESSION_ALERTS,
        "Study Session & Distraction Alerts",
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = "Notifies when a study session starts or a distracting feed is intercepted."
      }

    val completionChannel =
      NotificationChannel(
        CHANNEL_SESSION_COMPLETE,
        "Session Completion & Breaks",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Notifies you when breaks start, breaks finish, or your study session completes."
      }

    manager.createNotificationChannel(activeChannel)
    manager.createNotificationChannel(alertsChannel)
    manager.createNotificationChannel(completionChannel)
  }

  companion object {
    const val CHANNEL_ACTIVE_SESSION = "focus_guard_active_session"
    const val CHANNEL_SESSION_ALERTS = "focus_guard_session_alerts"
    const val CHANNEL_SESSION_COMPLETE = "focus_guard_session_complete"
  }
}
