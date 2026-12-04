package com.example.ui

import android.app.Application
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FocusGuardApplication
import com.example.audio.FocusSoundscapeEngine
import com.example.audio.SoundscapePreset
import com.example.audio.SoundscapeState
import com.example.blocking.EssentialAppsPolicy
import com.example.blocking.InstalledTargetApp
import com.example.database.AppBlockMode
import com.example.database.AppCategory
import com.example.database.BlockProfileEntity
import com.example.database.DailyStudyGoalEntity
import com.example.database.ScheduledSessionEntity
import com.example.database.StudyMode
import com.example.database.StudyTaskEntity
import com.example.database.TrackedAppEntity
import com.example.permissions.PermissionStatusHelper
import com.example.permissions.PermissionSummary
import com.example.repository.FocusRepository
import com.example.services.FocusNotificationHelper
import com.example.services.ScheduleAlarmScheduler
import com.example.services.ScheduleConflict
import com.example.services.ScheduleConflictDetector
import com.example.services.ServiceDiagnosticsSnapshot
import com.example.settings.ThemeMode
import com.example.settings.UserSettings
import com.example.statistics.FocusStatisticsSummary
import com.example.timer.LiveTimerSnapshot
import com.example.utils.TimeFormatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class FocusSessionState {
  data object Idle : FocusSessionState()

  data class Active(
    val sessionId: Long,
    val title: String,
    val goalNote: String,
    val isPaused: Boolean,
    val isBreakActive: Boolean,
    val strictMode: Boolean,
    val remainingMillis: Long,
    val progressFraction: Float,
    val currentCycle: Int,
    val totalCycles: Int,
    val blockedAppsCount: Int,
  ) : FocusSessionState()
}

data class DailyStudyGoalProgress(
  val dateKey: String = "",
  val targetHours: Float = 2.0f,
  val targetMinutes: Int = 120,
  val sessionStudiedMinutes: Int = 0,
  val manualLoggedMinutes: Int = 0,
  val totalStudiedMinutes: Int = 0,
) {
  val progressFraction: Float
    get() =
      (totalStudiedMinutes.toFloat() / targetMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

  val progressPercent: Int
    get() = (progressFraction * 100f).toInt().coerceIn(0, 100)

  val isGoalReached: Boolean
    get() = totalStudiedMinutes >= targetMinutes
}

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
  val focusSessionState: FocusSessionState = FocusSessionState.Idle,
  val apps: List<TrackedAppEntity> = emptyList(),
  val installedFeaturedPackages: List<InstalledTargetApp> = emptyList(),
  val profiles: List<BlockProfileEntity> = emptyList(),
  val schedules: List<ScheduledSessionEntity> = emptyList(),
  val studyTasks: List<StudyTaskEntity> = emptyList(),
  val dailyStudyGoal: DailyStudyGoalProgress = DailyStudyGoalProgress(),
  val soundscape: SoundscapeState = SoundscapeState(),
  val statistics: FocusStatisticsSummary = FocusStatisticsSummary(),
  val permissions: PermissionSummary = PermissionSummary(),
  val diagnostics: ServiceDiagnosticsSnapshot = ServiceDiagnosticsSnapshot(),
  val selectedPresetMinutes: Int = 60,
  val selectedStudyMode: StudyMode = StudyMode.CUSTOM_TIMER,
  val quickGoalNote: String = "",
  val searchQuery: String = "",
  val selectedCategory: AppCategory? = null,
) {
  val isFocusSessionActive: Boolean
    get() = focusSessionState is FocusSessionState.Active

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
  private val quickGoalNoteFlow = MutableStateFlow("")
  private val searchQueryFlow = MutableStateFlow("")
  private val selectedCategoryFlow = MutableStateFlow<AppCategory?>(null)

  private data class NotificationKey(
    val isActive: Boolean,
    val sessionId: Long,
    val isPaused: Boolean,
    val isBreakActive: Boolean,
    val remainingMinuteBucket: Long,
    val notificationsEnabled: Boolean,
  )

  val focusSessionState: StateFlow<FocusSessionState> =
    repository.liveTimerSnapshot
      .map { snapshot -> toFocusSessionState(snapshot) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = FocusSessionState.Idle,
      )

  init {
    viewModelScope.launch {
      repository.settingsFlow.collect { settings ->
        if (!uiState.value.isLoaded) {
          selectedPresetMinutesFlow.value = settings.defaultDurationMinutes
        }
      }
    }

    // Trigger/update or clear the system-wide notification whenever FocusSessionState transitions
    viewModelScope.launch {
      var wasActive = false
      combine(repository.liveTimerSnapshot, repository.settingsFlow) { snapshot, settings ->
        val state = toFocusSessionState(snapshot)
        val key =
          when (state) {
            is FocusSessionState.Idle ->
              NotificationKey(
                isActive = false,
                sessionId = -1L,
                isPaused = false,
                isBreakActive = false,
                remainingMinuteBucket = -1L,
                notificationsEnabled = settings.notificationsEnabled,
              )
            is FocusSessionState.Active ->
              NotificationKey(
                isActive = true,
                sessionId = state.sessionId,
                isPaused = state.isPaused,
                isBreakActive = state.isBreakActive,
                remainingMinuteBucket = (state.remainingMillis + 59_999L) / 60_000L,
                notificationsEnabled = settings.notificationsEnabled,
              )
          }
        Triple(key, state, settings)
      }
        .distinctUntilChangedBy { it.first }
        .collect { (_, state, settings) ->
          when (state) {
            is FocusSessionState.Active -> {
              wasActive = true
              FocusNotificationHelper.showSystemWideFocusNotification(
                context = app,
                settings = settings,
                title = state.title,
                goalNote = state.goalNote,
                remainingMillis = state.remainingMillis,
                isPaused = state.isPaused,
                isBreakActive = state.isBreakActive,
                blockedAppsCount = state.blockedAppsCount,
              )
            }
            is FocusSessionState.Idle -> {
              if (wasActive) {
                wasActive = false
                FocusNotificationHelper.clearSystemWideFocusNotification(app)
              }
            }
          }
        }
    }
  }

  private fun toFocusSessionState(snapshot: LiveTimerSnapshot): FocusSessionState {
    val s = snapshot.session
    if (!s.isActive) return FocusSessionState.Idle
    return FocusSessionState.Active(
      sessionId = s.sessionId,
      title = s.title,
      goalNote = s.goalNote,
      isPaused = s.isPaused,
      isBreakActive = s.isBreakActive,
      strictMode = s.strictMode,
      remainingMillis = snapshot.remainingMillis,
      progressFraction = snapshot.progressFraction,
      currentCycle = s.currentCycle,
      totalCycles = s.totalCycles,
      blockedAppsCount = s.blockedPackages.size + s.reelsOnlyPackages.size,
    )
  }

  private val baseDataFlow =
    combine(
      repository.settingsFlow,
      repository.liveTimerSnapshot,
      repository.trackedAppsFlow,
      installedFeaturedFlow,
      repository.blockProfilesFlow,
      repository.schedulesFlow,
      repository.studyTasksFlow,
      FocusSoundscapeEngine.state,
    ) { values ->
      val settings = values[0] as UserSettings
      val timer = values[1] as LiveTimerSnapshot
      @Suppress("UNCHECKED_CAST")
      FocusUiState(
        isLoaded = true,
        settings = settings,
        liveTimer = timer,
        focusSessionState = toFocusSessionState(timer),
        apps = values[2] as List<TrackedAppEntity>,
        installedFeaturedPackages = values[3] as List<InstalledTargetApp>,
        profiles = values[4] as List<BlockProfileEntity>,
        schedules = values[5] as List<ScheduledSessionEntity>,
        studyTasks = values[6] as List<StudyTaskEntity>,
        soundscape = values[7] as SoundscapeState,
      )
    }

  private val analyticsAndGoalsFlow =
    combine(
      repository.statisticsFlow,
      repository.todayStudyGoalFlow,
      permissionsFlow,
      repository.diagnosticsFlow,
    ) { stats, goalEntity, perms, diags ->
      val targetHours = goalEntity?.targetHours ?: 2.0f
      val targetMinutes = (targetHours * 60f).toInt().coerceAtLeast(30)
      val manualMinutes = goalEntity?.loggedMinutes ?: 0
      val goalProgress =
        DailyStudyGoalProgress(
          dateKey = goalEntity?.dateKey ?: "",
          targetHours = targetHours,
          targetMinutes = targetMinutes,
          sessionStudiedMinutes = stats.todayFocusMinutes,
          manualLoggedMinutes = manualMinutes,
          totalStudiedMinutes = stats.todayFocusMinutes + manualMinutes,
        )
      listOf(stats, goalProgress, perms, diags)
    }

  val uiState: StateFlow<FocusUiState> =
    combine(
      baseDataFlow,
      analyticsAndGoalsFlow,
      selectedPresetMinutesFlow,
      selectedStudyModeFlow,
      quickGoalNoteFlow,
      searchQueryFlow,
      selectedCategoryFlow,
    ) { values ->
      val base = values[0] as FocusUiState
      @Suppress("UNCHECKED_CAST")
      val analyticsBundle = values[1] as List<Any>
      val stats = analyticsBundle[0] as FocusStatisticsSummary
      val syncedGoal =
        (analyticsBundle[1] as DailyStudyGoalProgress).let { gp ->
          val targetHours =
            if (gp.dateKey.isNotBlank()) gp.targetHours
            else (base.settings.dailyGoalMinutes.coerceAtLeast(30) / 60f).coerceIn(0.5f, 12f)
          val targetMinutes = (targetHours * 60f).toInt().coerceAtLeast(30)
          gp.copy(targetHours = targetHours, targetMinutes = targetMinutes)
        }
      base.copy(
        statistics = stats,
        dailyStudyGoal = syncedGoal,
        permissions = analyticsBundle[2] as PermissionSummary,
        diagnostics = analyticsBundle[3] as ServiceDiagnosticsSnapshot,
        selectedPresetMinutes = values[2] as Int,
        selectedStudyMode = values[3] as StudyMode,
        quickGoalNote = values[4] as String,
        searchQuery = values[5] as String,
        selectedCategory = values[6] as AppCategory?,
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

  fun updateQuickGoalNote(note: String) {
    quickGoalNoteFlow.value = note.take(120)
  }

  fun updateSearchQuery(query: String) {
    searchQueryFlow.value = query
  }

  fun selectSoundscape(preset: SoundscapePreset) {
    FocusSoundscapeEngine.selectPreset(preset)
  }

  fun setSoundscapeVolume(volume: Float) {
    FocusSoundscapeEngine.setVolume(volume)
  }

  fun addStudyTask(title: String) {
    viewModelScope.launch { repository.addStudyTask(title) }
  }

  fun toggleStudyTask(id: Long, completed: Boolean) {
    viewModelScope.launch { repository.toggleStudyTask(id, completed) }
  }

  fun deleteStudyTask(id: Long) {
    viewModelScope.launch { repository.deleteStudyTask(id) }
  }

  fun clearCompletedStudyTasks() {
    viewModelScope.launch { repository.clearCompletedStudyTasks() }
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

  fun startShortBreak(minutes: Int = 5) {
    viewModelScope.launch { repository.timerEngine.startShortBreak(minutes) }
  }

  fun endShortBreak() {
    viewModelScope.launch { repository.timerEngine.endShortBreak() }
  }

  fun skipBreak() {
    viewModelScope.launch { repository.timerEngine.skipBreak() }
  }

  fun extendActiveSession(extraMinutes: Int) {
    viewModelScope.launch { repository.timerEngine.extendActiveSession(extraMinutes) }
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

  fun setDailyStudyGoalHours(targetHours: Float) {
    viewModelScope.launch { repository.setDailyStudyGoalHours(targetHours) }
  }

  fun logManualStudyMinutes(deltaMinutes: Int) {
    viewModelScope.launch { repository.logManualStudyMinutes(deltaMinutes) }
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
