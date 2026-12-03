package com.example.ui

import android.app.Application
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FocusGuardApplication
import com.example.blocking.EssentialAppsPolicy
import com.example.blocking.InstalledTargetApp
import com.example.database.AppBlockMode
import com.example.database.AppCategory
import com.example.database.BlockProfileEntity
import com.example.database.ScheduledSessionEntity
import com.example.database.StudyMode
import com.example.database.TrackedAppEntity
import com.example.permissions.PermissionStatusHelper
import com.example.permissions.PermissionSummary
import com.example.repository.FocusRepository
import com.example.services.ScheduleAlarmScheduler
import com.example.services.ScheduleConflict
import com.example.services.ScheduleConflictDetector
import com.example.services.ServiceDiagnosticsSnapshot
import com.example.settings.ThemeMode
import com.example.settings.UserSettings
import com.example.statistics.FocusStatisticsSummary
import com.example.timer.LiveTimerSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FeaturedSocialAppUi(
  val packageName: String,
  val displayName: String,
  val blockMode: AppBlockMode,
  val supportsSelectiveReels: Boolean,
) {
  val isBlocked: Boolean
    get() = blockMode == AppBlockMode.BLOCK

  val isProtectedOrBlocked: Boolean
    get() = blockMode == AppBlockMode.BLOCK || blockMode == AppBlockMode.SMART_REELS_ONLY
}

data class NextScheduleSummary(
  val title: String,
  val triggerMillis: Long,
  val formattedTime: String,
  val durationMinutes: Int,
)

data class FocusUiState(
  val isLoaded: Boolean = false,
  val settings: UserSettings = UserSettings(),
  val liveTimer: LiveTimerSnapshot = LiveTimerSnapshot(),
  val apps: List<TrackedAppEntity> = emptyList(),
  val installedFeaturedPackages: List<InstalledTargetApp> = emptyList(),
  val profiles: List<BlockProfileEntity> = emptyList(),
  val schedules: List<ScheduledSessionEntity> = emptyList(),
  val statistics: FocusStatisticsSummary = FocusStatisticsSummary(),
  val permissions: PermissionSummary = PermissionSummary(),
  val diagnostics: ServiceDiagnosticsSnapshot = ServiceDiagnosticsSnapshot(),
  val selectedPresetMinutes: Int = 60,
  val selectedStudyMode: StudyMode = StudyMode.CUSTOM_TIMER,
  val searchQuery: String = "",
  val selectedCategory: AppCategory? = null,
) {
  val blockedApps: List<TrackedAppEntity>
    get() = apps.filter { it.blockMode == AppBlockMode.BLOCK && !it.isSystemEssential }

  val reelsProtectedApps: List<TrackedAppEntity>
    get() = apps.filter { it.blockMode == AppBlockMode.SMART_REELS_ONLY && !it.isSystemEssential }

  val nextSchedule: NextScheduleSummary?
    get() {
      val now = System.currentTimeMillis()
      val candidate =
        schedules
          .filter { it.isEnabled }
          .mapNotNull { schedule ->
            val nextMillis = ScheduleAlarmScheduler.computeNextTriggerMillis(schedule, now)
            if (nextMillis != null) schedule to nextMillis else null
          }
          .minByOrNull { it.second } ?: return null
      val fmt = SimpleDateFormat("EEE, h:mm a", Locale.getDefault())
      return NextScheduleSummary(
        title = candidate.first.title,
        triggerMillis = candidate.second,
        formattedTime = fmt.format(Date(candidate.second)),
        durationMinutes = candidate.first.durationMinutes,
      )
    }

  val featuredSocialApps: List<FeaturedSocialAppUi>
    get() {
      val appMap = apps.associateBy { it.packageName }
      return installedFeaturedPackages.map { installed ->
        val tracked = appMap[installed.packageName]
        FeaturedSocialAppUi(
          packageName = installed.packageName,
          displayName = tracked?.appName ?: installed.displayName,
          blockMode =
            tracked?.blockMode
              ?: if (installed.supportsSelectiveReels) AppBlockMode.SMART_REELS_ONLY
              else AppBlockMode.ALLOW,
          supportsSelectiveReels = installed.supportsSelectiveReels,
        )
      }
    }

  val isWhatsAppBlocked: Boolean
    get() = apps.any {
      it.packageName == EssentialAppsPolicy.WHATSAPP_PACKAGE &&
        it.blockMode == AppBlockMode.BLOCK
    }

  val smartYoutubeEnabled: Boolean
    get() =
      settings.smartYoutubeShortsEnabled &&
        apps.none {
          it.packageName == EssentialAppsPolicy.YOUTUBE_PACKAGE &&
            it.blockMode == AppBlockMode.ALLOW
        }
}

class FocusViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as FocusGuardApplication
  private val repository: FocusRepository = app.repository

  private val permissionsFlow =
    MutableStateFlow(PermissionStatusHelper.getPermissionSummary(application))
  private val installedFeaturedFlow =
    MutableStateFlow(EssentialAppsPolicy.getInstalledFeaturedSocialApps(application))
  private val selectedPresetMinutesFlow = MutableStateFlow(60)
  private val selectedStudyModeFlow = MutableStateFlow(StudyMode.CUSTOM_TIMER)
  private val searchQueryFlow = MutableStateFlow("")
  private val selectedCategoryFlow = MutableStateFlow<AppCategory?>(null)

  init {
    viewModelScope.launch {
      repository.settingsFlow.collect { settings ->
        if (!uiState.value.isLoaded) {
          selectedPresetMinutesFlow.value = settings.defaultDurationMinutes
        }
      }
    }
  }

  val uiState: StateFlow<FocusUiState> =
    combine(
      repository.settingsFlow,
      repository.liveTimerSnapshot,
      repository.trackedAppsFlow,
      installedFeaturedFlow,
      repository.blockProfilesFlow,
      repository.schedulesFlow,
      repository.statisticsFlow,
      permissionsFlow,
      repository.diagnosticsFlow,
      selectedPresetMinutesFlow,
      selectedStudyModeFlow,
      searchQueryFlow,
      selectedCategoryFlow,
    ) { values ->
      @Suppress("UNCHECKED_CAST")
      FocusUiState(
        isLoaded = true,
        settings = values[0] as UserSettings,
        liveTimer = values[1] as LiveTimerSnapshot,
        apps = values[2] as List<TrackedAppEntity>,
        installedFeaturedPackages = values[3] as List<InstalledTargetApp>,
        profiles = values[4] as List<BlockProfileEntity>,
        schedules = values[5] as List<ScheduledSessionEntity>,
        statistics = values[6] as FocusStatisticsSummary,
        permissions = values[7] as PermissionSummary,
        diagnostics = values[8] as ServiceDiagnosticsSnapshot,
        selectedPresetMinutes = values[9] as Int,
        selectedStudyMode = values[10] as StudyMode,
        searchQuery = values[11] as String,
        selectedCategory = values[12] as AppCategory?,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = FocusUiState(),
    )

  fun refreshPermissions() {
    permissionsFlow.value = PermissionStatusHelper.getPermissionSummary(app)
  }

  fun refreshInstalledApps() {
    installedFeaturedFlow.value = EssentialAppsPolicy.getInstalledFeaturedSocialApps(app)
    viewModelScope.launch { repository.initializeAndSyncApps() }
  }

  fun getAppIcon(packageName: String): Drawable? = repository.getAppIcon(packageName)

  fun selectPresetMinutes(minutes: Int) {
    selectedPresetMinutesFlow.value = minutes.coerceIn(5, 720)
  }

  fun selectStudyMode(mode: StudyMode) {
    selectedStudyModeFlow.value = mode
    when (mode) {
      StudyMode.POMODORO_25_5 -> selectedPresetMinutesFlow.value = 25
      StudyMode.DEEP_50_10 -> selectedPresetMinutesFlow.value = 50
      StudyMode.CUSTOM_INTERVALS ->
        selectedPresetMinutesFlow.value = uiState.value.settings.customWorkMinutes
      StudyMode.CUSTOM_TIMER -> Unit
    }
  }

  fun updateSearchQuery(query: String) {
    searchQueryFlow.value = query
  }

  fun selectCategoryFilter(category: AppCategory?) {
    selectedCategoryFlow.value = category
  }

  fun setAppBlockMode(packageName: String, mode: AppBlockMode) {
    viewModelScope.launch { repository.setAppBlockMode(packageName, mode) }
  }

  fun setAppCategory(packageName: String, category: AppCategory) {
    viewModelScope.launch { repository.setAppCategory(packageName, category) }
  }

  fun applyRecommendedDistractions() {
    viewModelScope.launch { repository.applyRecommendedDistractions() }
  }

  fun selectAllDistractingApps() {
    viewModelScope.launch { repository.selectAllDistractingApps() }
  }

  fun allowAllApps() {
    viewModelScope.launch { repository.allowAllApps() }
  }

  fun createCustomProfile(name: String, description: String) {
    if (name.isBlank()) return
    viewModelScope.launch { repository.createCustomProfile(name, description) }
  }

  fun applyProfile(profile: BlockProfileEntity) {
    viewModelScope.launch { repository.applyProfile(profile) }
  }

  fun deleteProfile(profileId: Long) {
    viewModelScope.launch { repository.deleteProfile(profileId) }
  }

  fun findScheduleConflict(
    hourOfDay: Int,
    minute: Int,
    durationMinutes: Int,
    daysCsv: String,
  ): ScheduleConflict? {
    return ScheduleConflictDetector.findConflict(
      candidateHour = hourOfDay,
      candidateMinute = minute,
      candidateDurationMinutes = durationMinutes,
      candidateDaysCsv = daysCsv,
      existingSchedules = uiState.value.schedules,
    )
  }

  fun buildCsvReport(onReady: (String) -> Unit) {
    viewModelScope.launch {
      val csv = repository.exportStatisticsCsv()
      onReady(csv)
    }
  }

  fun startFocusSession(
    title: String,
    goalNote: String,
    durationMinutes: Int,
    strictMode: Boolean,
    studyMode: StudyMode = selectedStudyModeFlow.value,
    breakMinutes: Int =
      when (studyMode) {
        StudyMode.POMODORO_25_5 -> 5
        StudyMode.DEEP_50_10 -> 10
        StudyMode.CUSTOM_INTERVALS -> uiState.value.settings.customBreakMinutes
        StudyMode.CUSTOM_TIMER -> 0
      },
    totalCycles: Int =
      when (studyMode) {
        StudyMode.POMODORO_25_5,
        StudyMode.DEEP_50_10,
        StudyMode.CUSTOM_INTERVALS -> uiState.value.settings.customCycles
        StudyMode.CUSTOM_TIMER -> 1
      },
    onStarted: () -> Unit = {},
  ) {
    viewModelScope.launch {
      repository.startFocusSession(
        title = title,
        goalNote = goalNote,
        durationMinutes = durationMinutes,
        strictMode = strictMode,
        studyMode = studyMode,
        breakMinutes = breakMinutes,
        totalCycles = totalCycles,
      )
      onStarted()
    }
  }

  fun pauseSession() {
    viewModelScope.launch { repository.timerEngine.pauseSession() }
  }

  fun resumeSession() {
    viewModelScope.launch { repository.timerEngine.resumeSession() }
  }

  fun skipBreak() {
    viewModelScope.launch { repository.timerEngine.skipBreak() }
  }

  fun stopSessionEarly(onStopped: () -> Unit = {}) {
    viewModelScope.launch {
      repository.timerEngine.stopSessionEarly()
      onStopped()
    }
  }

  fun addSchedule(
    title: String,
    hourOfDay: Int,
    minute: Int,
    durationMinutes: Int,
    daysCsv: String,
    strictMode: Boolean,
    studyMode: StudyMode = StudyMode.CUSTOM_TIMER,
  ) {
    viewModelScope.launch {
      repository.addScheduledSession(
        title = title,
        hourOfDay = hourOfDay,
        minute = minute,
        durationMinutes = durationMinutes,
        daysCsv = daysCsv,
        strictMode = strictMode,
        studyMode = studyMode,
      )
    }
  }

  fun toggleSchedule(id: Long, enabled: Boolean) {
    viewModelScope.launch { repository.toggleSchedule(id, enabled) }
  }

  fun deleteSchedule(id: Long) {
    viewModelScope.launch { repository.deleteSchedule(id) }
  }

  fun completeOnboarding() {
    viewModelScope.launch { repository.setOnboardingCompleted(true) }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { repository.setThemeMode(mode) }
  }

  fun setDefaultDurationMinutes(minutes: Int) {
    viewModelScope.launch {
      repository.setDefaultDurationMinutes(minutes)
      selectedPresetMinutesFlow.value = minutes
    }
  }

  fun setDailyGoalMinutes(minutes: Int) {
    viewModelScope.launch { repository.setDailyGoalMinutes(minutes) }
  }

  fun setCustomIntervals(workMinutes: Int, breakMinutes: Int, cycles: Int) {
    viewModelScope.launch { repository.setCustomIntervals(workMinutes, breakMinutes, cycles) }
  }

  fun setNotificationsEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setNotificationsEnabled(enabled) }
  }

  fun setNotificationPreferences(
    sessionStarted: Boolean,
    breaks: Boolean,
    distractionBlocked: Boolean,
    sessionComplete: Boolean,
  ) {
    viewModelScope.launch {
      repository.setNotificationPreferences(
        sessionStarted = sessionStarted,
        breaks = breaks,
        distractionBlocked = distractionBlocked,
        sessionComplete = sessionComplete,
      )
    }
  }

  fun setSmartYoutubeShortsEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setSmartYoutubeShortsEnabled(enabled) }
  }

  fun setSmartSocialReelsEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setSmartSocialReelsEnabled(enabled) }
  }

  fun setSmartBrowserShortsEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setSmartBrowserShortsEnabled(enabled) }
  }

  fun setYoutubeShortsAutoBack(enabled: Boolean) {
    viewModelScope.launch { repository.setYoutubeShortsAutoBack(enabled) }
  }

  fun setYoutubeShortsStrictFallback(enabled: Boolean) {
    viewModelScope.launch { repository.setYoutubeShortsStrictFallback(enabled) }
  }

  fun setStrictModeDefault(enabled: Boolean) {
    viewModelScope.launch { repository.setStrictModeDefault(enabled) }
  }

  fun setStrictRecoveryConfig(phrase: String, holdSeconds: Int) {
    viewModelScope.launch { repository.setStrictRecoveryConfig(phrase, holdSeconds) }
  }

  fun resetAllLocalData() {
    viewModelScope.launch { repository.resetAllLocalData() }
  }
}
