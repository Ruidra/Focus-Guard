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
import com.example.database.TrackedAppEntity
import com.example.permissions.PermissionStatusHelper
import com.example.permissions.PermissionSummary
import com.example.repository.FocusRepository
import com.example.settings.ThemeMode
import com.example.settings.UserSettings
import com.example.statistics.FocusStatisticsSummary
import com.example.timer.LiveTimerSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FeaturedSocialAppUi(
  val packageName: String,
  val displayName: String,
  val isBlocked: Boolean,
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
  val selectedPresetMinutes: Int = 120,
  val searchQuery: String = "",
  val selectedCategory: AppCategory? = null,
) {
  val blockedApps: List<TrackedAppEntity>
    get() = apps.filter { it.blockMode == AppBlockMode.BLOCK && !it.isSystemEssential }

  val featuredSocialApps: List<FeaturedSocialAppUi>
    get() {
      val appMap = apps.associateBy { it.packageName }
      return installedFeaturedPackages.map { installed ->
        val tracked = appMap[installed.packageName]
        FeaturedSocialAppUi(
          packageName = installed.packageName,
          displayName = tracked?.appName ?: installed.displayName,
          isBlocked = tracked?.blockMode == AppBlockMode.BLOCK,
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
      selectedPresetMinutesFlow,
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
        selectedPresetMinutes = values[8] as Int,
        searchQuery = values[9] as String,
        selectedCategory = values[10] as AppCategory?,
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

  fun startFocusSession(
    title: String,
    goalNote: String,
    durationMinutes: Int,
    strictMode: Boolean,
    onStarted: () -> Unit = {},
  ) {
    viewModelScope.launch {
      repository.startFocusSession(
        title = title,
        goalNote = goalNote,
        durationMinutes = durationMinutes,
        strictMode = strictMode,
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
  ) {
    viewModelScope.launch {
      repository.addScheduledSession(title, hourOfDay, minute, durationMinutes, daysCsv, strictMode)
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

  fun setNotificationsEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setNotificationsEnabled(enabled) }
  }

  fun setSmartYoutubeShortsEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setSmartYoutubeShortsEnabled(enabled) }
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

  fun resetAllLocalData() {
    viewModelScope.launch { repository.resetAllLocalData() }
  }
}
