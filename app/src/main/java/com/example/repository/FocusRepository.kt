package com.example.repository

import android.content.Context
import android.graphics.drawable.Drawable
import com.example.blocking.AppCatalogManager
import com.example.blocking.EssentialAppsPolicy
import com.example.database.AppBlockMode
import com.example.database.AppCategory
import com.example.database.BlockProfileEntity
import com.example.database.BlockReason
import com.example.database.BlockedAttemptEntity
import com.example.database.DailyStudyGoalEntity
import com.example.database.FocusDatabase
import com.example.database.ScheduledSessionEntity
import com.example.database.StudyMode
import com.example.database.StudyTaskEntity
import com.example.database.TrackedAppEntity
import com.example.services.ScheduleAlarmScheduler
import com.example.services.ScheduleConflict
import com.example.services.ScheduleConflictDetector
import com.example.services.ServiceDiagnosticsSnapshot
import com.example.services.ServiceDiagnosticsTracker
import com.example.settings.ActiveSessionState
import com.example.settings.FocusPreferencesRepository
import com.example.settings.ThemeMode
import com.example.settings.UserSettings
import com.example.statistics.FocusStatisticsSummary
import com.example.statistics.StatisticsCalculator
import com.example.statistics.StatisticsCsvExporter
import com.example.timer.FocusTimerEngine
import com.example.timer.LiveTimerSnapshot
import com.example.utils.TimeFormatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class FocusRepository(
  private val appContext: Context,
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
  private val studyTaskDao = database.studyTaskDao()
  private val dailyStudyGoalDao = database.dailyStudyGoalDao()

  val settingsFlow: Flow<UserSettings> = preferences.settingsFlow
  val activeSessionFlow: Flow<ActiveSessionState> = preferences.activeSessionFlow
  val liveTimerSnapshot: StateFlow<LiveTimerSnapshot> = timerEngine.liveSnapshot
  val trackedAppsFlow: Flow<List<TrackedAppEntity>> = appDao.observeAllApps()
  val blockProfilesFlow: Flow<List<BlockProfileEntity>> = profileDao.observeProfiles()
  val schedulesFlow: Flow<List<ScheduledSessionEntity>> = scheduleDao.observeSchedules()
  val studyTasksFlow: Flow<List<StudyTaskEntity>> = studyTaskDao.observeTasks()
  val todayStudyGoalFlow: Flow<DailyStudyGoalEntity?> =
    dailyStudyGoalDao.observeGoalForDate(TimeFormatters.dateKeyForMillis())
  val recentStudyGoalsFlow: Flow<List<DailyStudyGoalEntity>> =
    dailyStudyGoalDao.observeRecentGoals()
  val diagnosticsFlow: StateFlow<ServiceDiagnosticsSnapshot> = ServiceDiagnosticsTracker.diagnostics

  val statisticsFlow: Flow<FocusStatisticsSummary> =
    combine(
      sessionDao.observeAllSessions(),
      attemptDao.observeTopBlockedApps(),
      attemptDao.observeBlockedCountSince(TimeFormatters.startOfDayMillis()),
      attemptDao.observeTotalBlockedCount(),
      studyTaskDao.observeCompletedCount(),
    ) { sessions, topApps, blockedToday, totalBlocked, completedTasks ->
      StatisticsCalculator.compute(
        sessions = sessions,
        topBlockedApps = topApps,
        blockedTodayCount = blockedToday,
        totalBlockedAllTime = totalBlocked,
        tasksCompletedCount = completedTasks,
      )
    }

  suspend fun initializeAndSyncApps() {
    seedDefaultProfilesIfEmpty()
    ensureTodayStudyGoalExists()
    val installed = catalogManager.loadLaunchableApps()
    val existingMap = appDao.getAllAppsOnce().associateBy { it.packageName }
    val merged = catalogManager.mergeWithExisting(installed, existingMap)
    if (merged.isNotEmpty()) {
      appDao.upsertApps(merged)
    }
    rescheduleAllEnabledSchedules()
  }

  private suspend fun ensureTodayStudyGoalExists() {
    val todayKey = TimeFormatters.dateKeyForMillis()
    val existing = dailyStudyGoalDao.getGoalForDateOnce(todayKey)
    if (existing == null) {
      val settings = preferences.getSettingsOnce()
      val defaultHours = (settings.dailyGoalMinutes.coerceAtLeast(30) / 60f).coerceIn(0.5f, 12f)
      dailyStudyGoalDao.upsertGoal(
        DailyStudyGoalEntity(
          dateKey = todayKey,
          targetHours = defaultHours,
          loggedMinutes = 0,
          updatedAtMillis = System.currentTimeMillis(),
        )
      )
    }
  }

  suspend fun rescheduleAllEnabledSchedules() {
    val enabled = scheduleDao.getEnabledSchedulesOnce()
    ScheduleAlarmScheduler.rescheduleAll(appContext, enabled)
  }

  private suspend fun seedDefaultProfilesIfEmpty() {
    if (profileDao.getProfilesOnce().isNotEmpty()) return
    val defaults =
      listOf(
        BlockProfileEntity(
          name = "Deep Study",
          description =
            "Blocks Reels & YouTube Shorts while keeping calls, SMS, and educational videos open.",
          blockedPackagesCsv = "",
          smartYoutubeShortsEnabled = true,
          isDefault = true,
        ),
        BlockProfileEntity(
          name = "Exam Lock-In",
          description =
            "Strict distraction shield for intense exam prep. Blocks social, games, and entertainment apps.",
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

  suspend fun applyRecommendedDistractions() {
    val allApps = appDao.getAllAppsOnce()
    val updated =
      allApps.map { app ->
        when {
          app.isSystemEssential -> app.copy(blockMode = AppBlockMode.ALLOW)
          app.packageName == EssentialAppsPolicy.YOUTUBE_PACKAGE ->
            app.copy(blockMode = AppBlockMode.SMART_YOUTUBE_SHORTS)
          EssentialAppsPolicy.supportsSelectiveReels(app.packageName) ->
            app.copy(blockMode = AppBlockMode.SMART_REELS_ONLY)
          app.category == AppCategory.GAMES ->
            app.copy(blockMode = AppBlockMode.BLOCK)
          app.category == AppCategory.SOCIAL || app.category == AppCategory.ENTERTAINMENT ->
            app.copy(blockMode = AppBlockMode.BLOCK)
          else -> app.copy(blockMode = AppBlockMode.ALLOW)
        }
      }
    appDao.upsertApps(updated)
    syncActiveBlockedSetIfNeeded()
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
    if (profile.isDefault && profile.name == "Deep Study") {
      applyRecommendedDistractions()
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
          EssentialAppsPolicy.supportsSelectiveReels(app.packageName) ->
            app.copy(blockMode = AppBlockMode.SMART_REELS_ONLY)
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
    studyMode: StudyMode = StudyMode.CUSTOM_TIMER,
    breakMinutes: Int = 0,
    totalCycles: Int = 1,
  ): Long {
    val allApps = appDao.getAllAppsOnce()
    val settings = preferences.getSettingsOnce()
    val blockedPackages =
      allApps
        .filter { it.blockMode == AppBlockMode.BLOCK && !it.isSystemEssential }
        .map { it.packageName }
        .toSet()

    val reelsOnlyPackages =
      allApps
        .filter {
          it.blockMode == AppBlockMode.SMART_REELS_ONLY &&
            !it.isSystemEssential &&
            EssentialAppsPolicy.supportsSelectiveReels(it.packageName)
        }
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
      reelsOnlyPackages = reelsOnlyPackages,
      smartSocialReelsBlocked = settings.smartSocialReelsEnabled,
      smartBrowserShortsBlocked = settings.smartBrowserShortsEnabled,
      studyMode = studyMode,
      breakMinutes = breakMinutes,
      totalCycles = totalCycles,
    )
  }

  suspend fun logBlockedAttempt(
    packageName: String,
    reason: BlockReason,
  ) {
    val active = preferences.getActiveSessionOnce()
    val appName =
      appDao.getApp(packageName)?.appName ?: catalogManager.getAppDisplayName(packageName)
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

  suspend fun findScheduleConflict(
    hourOfDay: Int,
    minute: Int,
    durationMinutes: Int,
    daysCsv: String,
    ignoreId: Long = -1L,
  ): ScheduleConflict? {
    val existing = scheduleDao.getEnabledSchedulesOnce()
    return ScheduleConflictDetector.findConflict(
      candidateHour = hourOfDay,
      candidateMinute = minute,
      candidateDurationMinutes = durationMinutes,
      candidateDaysCsv = daysCsv,
      existingSchedules = existing,
      ignoreScheduleId = ignoreId,
    )
  }

  suspend fun exportStatisticsCsv(): String {
    val sessions = sessionDao.observeAllSessions().first()
    val summary = statisticsFlow.first()
    return StatisticsCsvExporter.buildCsv(summary = summary, sessions = sessions)
  }

  suspend fun addScheduledSession(
    title: String,
    hourOfDay: Int,
    minute: Int,
    durationMinutes: Int,
    daysCsv: String,
    strictMode: Boolean,
    studyMode: StudyMode = StudyMode.CUSTOM_TIMER,
  ) {
    val entity =
      ScheduledSessionEntity(
        title = title.trim().ifBlank { "Scheduled Study" },
        hourOfDay = hourOfDay.coerceIn(0, 23),
        minute = minute.coerceIn(0, 59),
        durationMinutes = durationMinutes.coerceIn(5, 480),
        daysOfWeekCsv = daysCsv.ifBlank { "Mon,Tue,Wed,Thu,Fri" },
        isEnabled = true,
        strictMode = strictMode,
        studyModeName = studyMode.name,
      )
    val id = scheduleDao.insertSchedule(entity)
    ScheduleAlarmScheduler.scheduleNextOccurrence(appContext, entity.copy(id = id))
  }

  suspend fun toggleSchedule(id: Long, enabled: Boolean) {
    scheduleDao.setScheduleEnabled(id, enabled)
    val schedule = scheduleDao.getScheduleById(id) ?: return
    if (enabled) {
      ScheduleAlarmScheduler.scheduleNextOccurrence(appContext, schedule)
    } else {
      ScheduleAlarmScheduler.cancelSchedule(appContext, id)
    }
  }

  suspend fun deleteSchedule(id: Long) {
    ScheduleAlarmScheduler.cancelSchedule(appContext, id)
    scheduleDao.deleteSchedule(id)
  }

  suspend fun setOnboardingCompleted(completed: Boolean) =
    preferences.setOnboardingCompleted(completed)

  suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)

  suspend fun setDefaultDurationMinutes(minutes: Int) =
    preferences.setDefaultDurationMinutes(minutes)

  suspend fun setDailyGoalMinutes(minutes: Int) {
    val clampedMinutes = minutes.coerceIn(30, 720)
    preferences.setDailyGoalMinutes(clampedMinutes)
    val todayKey = TimeFormatters.dateKeyForMillis()
    val existing = dailyStudyGoalDao.getGoalForDateOnce(todayKey)
    dailyStudyGoalDao.upsertGoal(
      DailyStudyGoalEntity(
        dateKey = todayKey,
        targetHours = (clampedMinutes / 60f).coerceIn(0.5f, 12f),
        loggedMinutes = existing?.loggedMinutes ?: 0,
        updatedAtMillis = System.currentTimeMillis(),
      )
    )
  }

  suspend fun setDailyStudyGoalHours(targetHours: Float) {
    val clampedHours = (kotlin.math.round(targetHours * 2f) / 2f).coerceIn(0.5f, 12f)
    val minutes = (clampedHours * 60f).toInt().coerceIn(30, 720)
    preferences.setDailyGoalMinutes(minutes)
    val todayKey = TimeFormatters.dateKeyForMillis()
    val existing = dailyStudyGoalDao.getGoalForDateOnce(todayKey)
    dailyStudyGoalDao.upsertGoal(
      DailyStudyGoalEntity(
        dateKey = todayKey,
        targetHours = clampedHours,
        loggedMinutes = existing?.loggedMinutes ?: 0,
        updatedAtMillis = System.currentTimeMillis(),
      )
    )
  }

  suspend fun logManualStudyMinutes(deltaMinutes: Int) {
    val todayKey = TimeFormatters.dateKeyForMillis()
    val existing = dailyStudyGoalDao.getGoalForDateOnce(todayKey)
    val settings = preferences.getSettingsOnce()
    val defaultHours = (settings.dailyGoalMinutes.coerceAtLeast(30) / 60f).coerceIn(0.5f, 12f)
    val nextLogged = ((existing?.loggedMinutes ?: 0) + deltaMinutes).coerceIn(0, 1440)
    dailyStudyGoalDao.upsertGoal(
      DailyStudyGoalEntity(
        dateKey = todayKey,
        targetHours = existing?.targetHours ?: defaultHours,
        loggedMinutes = nextLogged,
        updatedAtMillis = System.currentTimeMillis(),
      )
    )
  }

  suspend fun setCustomIntervals(workMinutes: Int, breakMinutes: Int, cycles: Int) =
    preferences.setCustomIntervals(workMinutes, breakMinutes, cycles)

  suspend fun setNotificationsEnabled(enabled: Boolean) =
    preferences.setNotificationsEnabled(enabled)

  suspend fun setNotificationPreferences(
    sessionStarted: Boolean,
    breaks: Boolean,
    distractionBlocked: Boolean,
    sessionComplete: Boolean,
  ) =
    preferences.setNotificationPreferences(
      sessionStarted = sessionStarted,
      breaks = breaks,
      distractionBlocked = distractionBlocked,
      sessionComplete = sessionComplete,
    )

  suspend fun setSmartYoutubeShortsEnabled(enabled: Boolean) {
    preferences.setSmartYoutubeShortsEnabled(enabled)
    syncActiveBlockedSetIfNeeded()
  }

  suspend fun setSmartSocialReelsEnabled(enabled: Boolean) {
    preferences.setSmartSocialReelsEnabled(enabled)
    syncActiveBlockedSetIfNeeded()
  }

  suspend fun setSmartBrowserShortsEnabled(enabled: Boolean) {
    preferences.setSmartBrowserShortsEnabled(enabled)
    syncActiveBlockedSetIfNeeded()
  }

  suspend fun setYoutubeShortsAutoBack(enabled: Boolean) =
    preferences.setYoutubeShortsAutoBack(enabled)

  suspend fun setYoutubeShortsStrictFallback(enabled: Boolean) =
    preferences.setYoutubeShortsStrictFallback(enabled)

  suspend fun setStrictModeDefault(enabled: Boolean) =
    preferences.setStrictModeDefault(enabled)

  suspend fun setStrictRecoveryConfig(phrase: String, holdSeconds: Int) =
    preferences.setStrictRecoveryConfig(phrase, holdSeconds)

  suspend fun addStudyTask(title: String) {
    val clean = title.trim()
    if (clean.isEmpty()) return
    studyTaskDao.insertTask(StudyTaskEntity(title = clean))
  }

  suspend fun toggleStudyTask(id: Long, completed: Boolean) {
    studyTaskDao.setCompleted(
      id = id,
      completed = completed,
      completedAt = if (completed) System.currentTimeMillis() else 0L,
    )
  }

  suspend fun deleteStudyTask(id: Long) {
    studyTaskDao.deleteTask(id)
  }

  suspend fun clearCompletedStudyTasks() {
    studyTaskDao.clearCompleted()
  }

  suspend fun resetAllLocalData() {
    timerEngine.stopSessionEarly()
    val schedules = scheduleDao.getEnabledSchedulesOnce()
    schedules.forEach { ScheduleAlarmScheduler.cancelSchedule(appContext, it.id) }
    sessionDao.deleteAll()
    attemptDao.deleteAll()
    scheduleDao.deleteAll()
    studyTaskDao.deleteAll()
    dailyStudyGoalDao.deleteAll()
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
    val reelsOnlyPackages =
      allApps
        .filter {
          it.blockMode == AppBlockMode.SMART_REELS_ONLY &&
            !it.isSystemEssential &&
            EssentialAppsPolicy.supportsSelectiveReels(it.packageName)
        }
        .map { it.packageName }
        .toSet()
    val ytApp = allApps.firstOrNull { it.packageName == EssentialAppsPolicy.YOUTUBE_PACKAGE }
    val smartShorts =
      settings.smartYoutubeShortsEnabled &&
        (ytApp == null || ytApp.blockMode == AppBlockMode.SMART_YOUTUBE_SHORTS)
    preferences.setActiveSession(
      active.copy(
        blockedPackages = blockedPackages,
        reelsOnlyPackages = reelsOnlyPackages,
        smartYoutubeShortsBlocked = smartShorts,
        smartSocialReelsBlocked = settings.smartSocialReelsEnabled,
        smartBrowserShortsBlocked = settings.smartBrowserShortsEnabled,
      )
    )
  }
}
