package com.example.repository

import android.graphics.drawable.Drawable
import com.example.database.AppBlockMode
import com.example.database.AppCategory
import com.example.database.BlockProfileEntity
import com.example.database.BlockReason
import com.example.database.BlockedAttemptEntity
import com.example.database.FocusDatabase
import com.example.database.FocusSessionEntity
import com.example.database.ScheduledSessionEntity
import com.example.database.TrackedAppEntity
import com.example.blocking.AppCatalogManager
import com.example.blocking.EssentialAppsPolicy
import com.example.settings.ActiveSessionState
import com.example.settings.FocusPreferencesRepository
import com.example.settings.ThemeMode
import com.example.settings.UserSettings
import com.example.statistics.FocusStatisticsSummary
import com.example.statistics.StatisticsCalculator
import com.example.timer.FocusTimerEngine
import com.example.timer.LiveTimerSnapshot
import com.example.utils.TimeFormatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class FocusRepository(
  private val database: FocusDatabase,
  val preferences: FocusPreferencesRepository,
  val catalogManager: AppCatalogManager,
  val timerEngine: FocusTimerEngine,
) {
  private val appDao = database.trackedAppDao()
  private val profileDao = database.blockProfileDao()
  private val sessionDao = database.focusSessionDao()
  private val attemptDao = database.blockedAttemptDao()
  private val scheduleDao = database.scheduledSessionDao()

  val settingsFlow: Flow<UserSettings> = preferences.settingsFlow
  val activeSessionFlow: Flow<ActiveSessionState> = preferences.activeSessionFlow
  val liveTimerSnapshot: StateFlow<LiveTimerSnapshot> = timerEngine.liveSnapshot
  val trackedAppsFlow: Flow<List<TrackedAppEntity>> = appDao.observeAllApps()
  val blockProfilesFlow: Flow<List<BlockProfileEntity>> = profileDao.observeProfiles()
  val schedulesFlow: Flow<List<ScheduledSessionEntity>> = scheduleDao.observeSchedules()

  val statisticsFlow: Flow<FocusStatisticsSummary> =
    combine(
      sessionDao.observeAllSessions(),
      attemptDao.observeTopBlockedApps(),
      attemptDao.observeBlockedCountSince(TimeFormatters.startOfDayMillis()),
    ) { sessions, topApps, blockedToday ->
      StatisticsCalculator.compute(
        sessions = sessions,
        topBlockedApps = topApps,
        blockedTodayCount = blockedToday,
      )
    }

  suspend fun initializeAndSyncApps() {
    seedDefaultProfilesIfEmpty()
    val installed = catalogManager.loadLaunchableApps()
    val existingMap = appDao.getAllAppsOnce().associateBy { it.packageName }
    val merged = catalogManager.mergeWithExisting(installed, existingMap)
    if (merged.isNotEmpty()) {
      appDao.upsertApps(merged)
    }
  }

  private suspend fun seedDefaultProfilesIfEmpty() {
    if (profileDao.getProfilesOnce().isNotEmpty()) return
    val defaults =
      listOf(
        BlockProfileEntity(
          name = "Deep Study",
          description = "Blocks selected distractions & YouTube Shorts while keeping calls, SMS, and educational YouTube open.",
          blockedPackagesCsv = "",
          smartYoutubeShortsEnabled = true,
          isDefault = true,
        ),
        BlockProfileEntity(
          name = "Exam Lock-In",
          description = "Strict distraction shield for intense exam prep. Blocks social, games, and entertainment apps.",
          blockedPackagesCsv = "",
          smartYoutubeShortsEnabled = true,
          isDefault = true,
        ),
      )
    defaults.forEach { profileDao.insertProfile(it) }
  }

  fun getAppIcon(packageName: String): Drawable? = catalogManager.getAppIcon(packageName)

  suspend fun setAppBlockMode(packageName: String, mode: AppBlockMode) {
    appDao.updateBlockMode(packageName, mode)
    syncActiveBlockedSetIfNeeded()
  }

  suspend fun setAppCategory(packageName: String, category: AppCategory) {
    appDao.updateCategory(packageName, category)
  }

  suspend fun selectAllDistractingApps() {
    appDao.updateBlockModeByCategories(
      categories = listOf(AppCategory.SOCIAL, AppCategory.ENTERTAINMENT, AppCategory.GAMES),
      mode = AppBlockMode.BLOCK,
      youtubePackage = EssentialAppsPolicy.YOUTUBE_PACKAGE,
    )
    val yt = appDao.getApp(EssentialAppsPolicy.YOUTUBE_PACKAGE)
    if (yt != null && yt.blockMode == AppBlockMode.ALLOW) {
      appDao.updateBlockMode(EssentialAppsPolicy.YOUTUBE_PACKAGE, AppBlockMode.SMART_YOUTUBE_SHORTS)
    }
    syncActiveBlockedSetIfNeeded()
  }

  suspend fun allowAllApps() {
    appDao.updateAllNonEssentialBlockMode(AppBlockMode.ALLOW)
    syncActiveBlockedSetIfNeeded()
  }

  suspend fun createCustomProfile(name: String, description: String) {
    val currentlyBlocked =
      appDao.getAllAppsOnce()
        .filter { it.blockMode == AppBlockMode.BLOCK }
        .joinToString(",") { it.packageName }
    val smartShorts =
      appDao.getApp(EssentialAppsPolicy.YOUTUBE_PACKAGE)?.blockMode ==
        AppBlockMode.SMART_YOUTUBE_SHORTS
    profileDao.insertProfile(
      BlockProfileEntity(
        name = name.trim(),
        description = description.trim().ifBlank { "Custom distraction blocklist" },
        blockedPackagesCsv = currentlyBlocked,
        smartYoutubeShortsEnabled = smartShorts,
        isDefault = false,
      )
    )
  }

  suspend fun applyProfile(profile: BlockProfileEntity) {
    val allApps = appDao.getAllAppsOnce()
    if (profile.isDefault && profile.name == "Exam Lock-In") {
      selectAllDistractingApps()
      return
    }
    val packageSet =
      profile.blockedPackagesCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    val updated =
      allApps.map { app ->
        when {
          app.isSystemEssential -> app.copy(blockMode = AppBlockMode.ALLOW)
          app.packageName == EssentialAppsPolicy.YOUTUBE_PACKAGE ->
            app.copy(
              blockMode =
                if (packageSet.contains(app.packageName)) AppBlockMode.BLOCK
                else if (profile.smartYoutubeShortsEnabled) AppBlockMode.SMART_YOUTUBE_SHORTS
                else AppBlockMode.ALLOW
            )
          packageSet.contains(app.packageName) -> app.copy(blockMode = AppBlockMode.BLOCK)
          else -> app.copy(blockMode = AppBlockMode.ALLOW)
        }
      }
    appDao.upsertApps(updated)
    syncActiveBlockedSetIfNeeded()
  }

  suspend fun deleteProfile(profileId: Long) {
    profileDao.deleteProfile(profileId)
  }

  suspend fun startFocusSession(
    title: String,
    goalNote: String,
    durationMinutes: Int,
    strictMode: Boolean,
  ): Long {
    val allApps = appDao.getAllAppsOnce()
    val settings = preferences.getSettingsOnce()
    val blockedPackages =
      allApps
        .filter { it.blockMode == AppBlockMode.BLOCK && !it.isSystemEssential }
        .map { it.packageName }
        .toSet()

    val ytApp = allApps.firstOrNull { it.packageName == EssentialAppsPolicy.YOUTUBE_PACKAGE }
    val smartShorts =
      settings.smartYoutubeShortsEnabled &&
        (ytApp == null || ytApp.blockMode == AppBlockMode.SMART_YOUTUBE_SHORTS)

    return timerEngine.startSession(
      title = title,
      goalNote = goalNote,
      durationMinutes = durationMinutes,
      blockedPackages = blockedPackages,
      smartYoutubeShortsBlocked = smartShorts,
      strictMode = strictMode,
    )
  }

  suspend fun logBlockedAttempt(
    packageName: String,
    reason: BlockReason,
  ) {
    val active = preferences.getActiveSessionOnce()
    val appName =
      appDao.getApp(packageName)?.appName
        ?: if (packageName == EssentialAppsPolicy.YOUTUBE_PACKAGE) "YouTube" else packageName
    attemptDao.insertAttempt(
      BlockedAttemptEntity(
        packageName = packageName,
        appName = appName,
        reason = reason,
        timestampMillis = System.currentTimeMillis(),
        sessionId = active.sessionId,
      )
    )
    if (active.isActive) {
      preferences.incrementActiveBlockedCount()
    }
  }

  suspend fun addScheduledSession(
    title: String,
    hourOfDay: Int,
    minute: Int,
    durationMinutes: Int,
    daysCsv: String,
    strictMode: Boolean,
  ) {
    scheduleDao.insertSchedule(
      ScheduledSessionEntity(
        title = title.trim().ifBlank { "Scheduled Study" },
        hourOfDay = hourOfDay.coerceIn(0, 23),
        minute = minute.coerceIn(0, 59),
        durationMinutes = durationMinutes.coerceIn(5, 480),
        daysOfWeekCsv = daysCsv.ifBlank { "Mon,Tue,Wed,Thu,Fri" },
        isEnabled = true,
        strictMode = strictMode,
      )
    )
  }

  suspend fun toggleSchedule(id: Long, enabled: Boolean) {
    scheduleDao.setScheduleEnabled(id, enabled)
  }

  suspend fun deleteSchedule(id: Long) {
    scheduleDao.deleteSchedule(id)
  }

  suspend fun setOnboardingCompleted(completed: Boolean) =
    preferences.setOnboardingCompleted(completed)

  suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)

  suspend fun setDefaultDurationMinutes(minutes: Int) =
    preferences.setDefaultDurationMinutes(minutes)

  suspend fun setNotificationsEnabled(enabled: Boolean) =
    preferences.setNotificationsEnabled(enabled)

  suspend fun setSmartYoutubeShortsEnabled(enabled: Boolean) {
    preferences.setSmartYoutubeShortsEnabled(enabled)
    syncActiveBlockedSetIfNeeded()
  }

  suspend fun setYoutubeShortsAutoBack(enabled: Boolean) =
    preferences.setYoutubeShortsAutoBack(enabled)

  suspend fun setYoutubeShortsStrictFallback(enabled: Boolean) =
    preferences.setYoutubeShortsStrictFallback(enabled)

  suspend fun setStrictModeDefault(enabled: Boolean) =
    preferences.setStrictModeDefault(enabled)

  suspend fun resetAllLocalData() {
    timerEngine.stopSessionEarly()
    sessionDao.deleteAll()
    attemptDao.deleteAll()
    scheduleDao.deleteAll()
    profileDao.deleteAll()
    appDao.deleteAll()
    preferences.resetAllSettingsAndSession()
    preferences.setOnboardingCompleted(true)
    initializeAndSyncApps()
  }

  private suspend fun syncActiveBlockedSetIfNeeded() {
    val active = preferences.getActiveSessionOnce()
    if (!active.isActive) return
    val allApps = appDao.getAllAppsOnce()
    val settings = preferences.getSettingsOnce()
    val blockedPackages =
      allApps
        .filter { it.blockMode == AppBlockMode.BLOCK && !it.isSystemEssential }
        .map { it.packageName }
        .toSet()
    val ytApp = allApps.firstOrNull { it.packageName == EssentialAppsPolicy.YOUTUBE_PACKAGE }
    val smartShorts =
      settings.smartYoutubeShortsEnabled &&
        (ytApp == null || ytApp.blockMode == AppBlockMode.SMART_YOUTUBE_SHORTS)
    preferences.setActiveSession(
      active.copy(
        blockedPackages = blockedPackages,
        smartYoutubeShortsBlocked = smartShorts,
      )
    )
  }
}
