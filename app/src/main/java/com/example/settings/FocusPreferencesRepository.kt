package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.database.SessionPhase
import com.example.database.StudyMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.focusDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "focus_guard_settings")

enum class ThemeMode(val label: String) {
  DARK("Dark"),
  LIGHT("Light"),
  SYSTEM("System"),
}

data class UserSettings(
  val onboardingCompleted: Boolean = false,
  val themeMode: ThemeMode = ThemeMode.DARK,
  val defaultDurationMinutes: Int = 60,
  val dailyGoalMinutes: Int = 120,
  val customWorkMinutes: Int = 45,
  val customBreakMinutes: Int = 10,
  val customCycles: Int = 4,
  val notificationsEnabled: Boolean = true,
  val notifySessionStarted: Boolean = true,
  val notifyBreaks: Boolean = true,
  val notifyDistractionBlocked: Boolean = true,
  val notifySessionComplete: Boolean = true,
  val smartYoutubeShortsEnabled: Boolean = true,
  val smartSocialReelsEnabled: Boolean = true,
  val smartBrowserShortsEnabled: Boolean = true,
  val youtubeShortsAutoBack: Boolean = true,
  val youtubeShortsStrictFallback: Boolean = false,
  val strictModeDefault: Boolean = false,
  val strictRecoveryPhrase: String = "FOCUS GUARD",
  val strictEmergencyHoldSeconds: Int = 5,
)

data class ActiveSessionState(
  val isActive: Boolean = false,
  val sessionId: Long = 0L,
  val title: String = "Deep Study",
  val goalNote: String = "Stay focused on your coursework",
  val studyMode: StudyMode = StudyMode.CUSTOM_TIMER,
  val currentPhase: SessionPhase = SessionPhase.FOCUS,
  val currentCycle: Int = 1,
  val totalCycles: Int = 1,
  val workDurationMinutes: Int = 60,
  val breakDurationMinutes: Int = 0,
  val startTimeMillis: Long = 0L,
  val phaseStartTimeMillis: Long = 0L,
  val endTimeMillis: Long = 0L,
  val totalDurationMillis: Long = 0L,
  val isPaused: Boolean = false,
  val pausedAtMillis: Long = 0L,
  val pausedAccumulatedMillis: Long = 0L,
  val strictMode: Boolean = false,
  val isShortBreakActive: Boolean = false,
  val shortBreakEndTimeMillis: Long = 0L,
  val shortBreakDurationMinutes: Int = 5,
  val blockedPackages: Set<String> = emptySet(),
  val reelsOnlyPackages: Set<String> = emptySet(),
  val smartYoutubeShortsBlocked: Boolean = true,
  val smartSocialReelsBlocked: Boolean = true,
  val smartBrowserShortsBlocked: Boolean = true,
  val blockedAttemptsCount: Int = 0,
) {
  val isBreakActive: Boolean
    get() = isActive && currentPhase == SessionPhase.BREAK

  val shortBreakRemainingMillis: Long
    get() = if (!isShortBreakActive) 0L else (shortBreakEndTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)

  fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long {
    if (!isActive) return 0L
    val effectiveNow = if (isPaused && pausedAtMillis > 0L) pausedAtMillis else nowMillis
    return (endTimeMillis - effectiveNow).coerceAtLeast(0L)
  }

  fun progressFraction(nowMillis: Long = System.currentTimeMillis()): Float {
    if (!isActive || totalDurationMillis <= 0L) return 0f
    val remaining = remainingMillis(nowMillis)
    val elapsed = (totalDurationMillis - remaining).coerceIn(0L, totalDurationMillis)
    return (elapsed.toFloat() / totalDurationMillis.toFloat()).coerceIn(0f, 1f)
  }
}

class FocusPreferencesRepository(private val context: Context) {

  private object Keys {
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DEFAULT_DURATION_MINUTES = intPreferencesKey("default_duration_minutes")
    val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
    val CUSTOM_WORK_MINUTES = intPreferencesKey("custom_work_minutes")
    val CUSTOM_BREAK_MINUTES = intPreferencesKey("custom_break_minutes")
    val CUSTOM_CYCLES = intPreferencesKey("custom_cycles")
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    val NOTIFY_SESSION_STARTED = booleanPreferencesKey("notify_session_started")
    val NOTIFY_BREAKS = booleanPreferencesKey("notify_breaks")
    val NOTIFY_DISTRACTION_BLOCKED = booleanPreferencesKey("notify_distraction_blocked")
    val NOTIFY_SESSION_COMPLETE = booleanPreferencesKey("notify_session_complete")
    val SMART_YOUTUBE_SHORTS = booleanPreferencesKey("smart_youtube_shorts")
    val SMART_SOCIAL_REELS = booleanPreferencesKey("smart_social_reels")
    val SMART_BROWSER_SHORTS = booleanPreferencesKey("smart_browser_shorts")
    val YOUTUBE_SHORTS_AUTO_BACK = booleanPreferencesKey("youtube_shorts_auto_back")
    val YOUTUBE_SHORTS_STRICT_FALLBACK = booleanPreferencesKey("youtube_shorts_strict_fallback")
    val STRICT_MODE_DEFAULT = booleanPreferencesKey("strict_mode_default")
    val STRICT_RECOVERY_PHRASE = stringPreferencesKey("strict_recovery_phrase")
    val STRICT_EMERGENCY_HOLD_SECONDS = intPreferencesKey("strict_emergency_hold_seconds")

    val ACTIVE_IS_ACTIVE = booleanPreferencesKey("active_is_active")
    val ACTIVE_SESSION_ID = longPreferencesKey("active_session_id")
    val ACTIVE_TITLE = stringPreferencesKey("active_title")
    val ACTIVE_GOAL = stringPreferencesKey("active_goal")
    val ACTIVE_STUDY_MODE = stringPreferencesKey("active_study_mode")
    val ACTIVE_PHASE = stringPreferencesKey("active_phase")
    val ACTIVE_CURRENT_CYCLE = intPreferencesKey("active_current_cycle")
    val ACTIVE_TOTAL_CYCLES = intPreferencesKey("active_total_cycles")
    val ACTIVE_WORK_DURATION_MINUTES = intPreferencesKey("active_work_duration_minutes")
    val ACTIVE_BREAK_DURATION_MINUTES = intPreferencesKey("active_break_duration_minutes")
    val ACTIVE_START_MILLIS = longPreferencesKey("active_start_millis")
    val ACTIVE_PHASE_START_MILLIS = longPreferencesKey("active_phase_start_millis")
    val ACTIVE_END_MILLIS = longPreferencesKey("active_end_millis")
    val ACTIVE_TOTAL_DURATION_MILLIS = longPreferencesKey("active_total_duration_millis")
    val ACTIVE_IS_PAUSED = booleanPreferencesKey("active_is_paused")
    val ACTIVE_PAUSED_AT_MILLIS = longPreferencesKey("active_paused_at_millis")
    val ACTIVE_PAUSED_ACCUMULATED_MILLIS = longPreferencesKey("active_paused_accumulated_millis")
    val ACTIVE_STRICT_MODE = booleanPreferencesKey("active_strict_mode")
    val ACTIVE_IS_SHORT_BREAK = booleanPreferencesKey("active_is_short_break")
    val ACTIVE_SHORT_BREAK_END_MILLIS = longPreferencesKey("active_short_break_end_millis")
    val ACTIVE_SHORT_BREAK_DURATION = intPreferencesKey("active_short_break_duration")
    val ACTIVE_BLOCKED_PACKAGES = stringSetPreferencesKey("active_blocked_packages")
    val ACTIVE_REELS_ONLY_PACKAGES = stringSetPreferencesKey("active_reels_only_packages")
    val ACTIVE_YOUTUBE_SHORTS_BLOCKED = booleanPreferencesKey("active_youtube_shorts_blocked")
    val ACTIVE_SOCIAL_REELS_BLOCKED = booleanPreferencesKey("active_social_reels_blocked")
    val ACTIVE_BROWSER_SHORTS_BLOCKED = booleanPreferencesKey("active_browser_shorts_blocked")
    val ACTIVE_BLOCKED_ATTEMPTS_COUNT = intPreferencesKey("active_blocked_attempts_count")
  }

  val settingsFlow: Flow<UserSettings> =
    context.focusDataStore.data.map { prefs ->
      val theme =
        ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.DARK
      UserSettings(
        onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        themeMode = theme,
        defaultDurationMinutes = prefs[Keys.DEFAULT_DURATION_MINUTES] ?: 60,
        dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 120,
        customWorkMinutes = prefs[Keys.CUSTOM_WORK_MINUTES] ?: 45,
        customBreakMinutes = prefs[Keys.CUSTOM_BREAK_MINUTES] ?: 10,
        customCycles = prefs[Keys.CUSTOM_CYCLES] ?: 4,
        notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
        notifySessionStarted = prefs[Keys.NOTIFY_SESSION_STARTED] ?: true,
        notifyBreaks = prefs[Keys.NOTIFY_BREAKS] ?: true,
        notifyDistractionBlocked = prefs[Keys.NOTIFY_DISTRACTION_BLOCKED] ?: true,
        notifySessionComplete = prefs[Keys.NOTIFY_SESSION_COMPLETE] ?: true,
        smartYoutubeShortsEnabled = prefs[Keys.SMART_YOUTUBE_SHORTS] ?: true,
        smartSocialReelsEnabled = prefs[Keys.SMART_SOCIAL_REELS] ?: true,
        smartBrowserShortsEnabled = prefs[Keys.SMART_BROWSER_SHORTS] ?: true,
        youtubeShortsAutoBack = prefs[Keys.YOUTUBE_SHORTS_AUTO_BACK] ?: true,
        youtubeShortsStrictFallback = prefs[Keys.YOUTUBE_SHORTS_STRICT_FALLBACK] ?: false,
        strictModeDefault = prefs[Keys.STRICT_MODE_DEFAULT] ?: false,
        strictRecoveryPhrase = prefs[Keys.STRICT_RECOVERY_PHRASE] ?: "FOCUS GUARD",
        strictEmergencyHoldSeconds = prefs[Keys.STRICT_EMERGENCY_HOLD_SECONDS] ?: 5,
      )
    }

  val activeSessionFlow: Flow<ActiveSessionState> =
    context.focusDataStore.data.map { prefs -> prefs.toActiveSessionState() }

  suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

  suspend fun getActiveSessionOnce(): ActiveSessionState = activeSessionFlow.first()

  suspend fun setOnboardingCompleted(completed: Boolean) {
    context.focusDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.focusDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setDefaultDurationMinutes(minutes: Int) {
    context.focusDataStore.edit { it[Keys.DEFAULT_DURATION_MINUTES] = minutes.coerceIn(5, 720) }
  }

  suspend fun setDailyGoalMinutes(minutes: Int) {
    context.focusDataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(15, 720) }
  }

  suspend fun setCustomIntervals(workMinutes: Int, breakMinutes: Int, cycles: Int) {
    context.focusDataStore.edit { prefs ->
      prefs[Keys.CUSTOM_WORK_MINUTES] = workMinutes.coerceIn(5, 240)
      prefs[Keys.CUSTOM_BREAK_MINUTES] = breakMinutes.coerceIn(1, 60)
      prefs[Keys.CUSTOM_CYCLES] = cycles.coerceIn(1, 12)
    }
  }

  suspend fun setNotificationsEnabled(enabled: Boolean) {
    context.focusDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
  }

  suspend fun setNotificationPreferences(
    sessionStarted: Boolean,
    breaks: Boolean,
    distractionBlocked: Boolean,
    sessionComplete: Boolean,
  ) {
    context.focusDataStore.edit { prefs ->
      prefs[Keys.NOTIFY_SESSION_STARTED] = sessionStarted
      prefs[Keys.NOTIFY_BREAKS] = breaks
      prefs[Keys.NOTIFY_DISTRACTION_BLOCKED] = distractionBlocked
      prefs[Keys.NOTIFY_SESSION_COMPLETE] = sessionComplete
    }
  }

  suspend fun setSmartYoutubeShortsEnabled(enabled: Boolean) {
    context.focusDataStore.edit { it[Keys.SMART_YOUTUBE_SHORTS] = enabled }
  }

  suspend fun setSmartSocialReelsEnabled(enabled: Boolean) {
    context.focusDataStore.edit { it[Keys.SMART_SOCIAL_REELS] = enabled }
  }

  suspend fun setSmartBrowserShortsEnabled(enabled: Boolean) {
    context.focusDataStore.edit { it[Keys.SMART_BROWSER_SHORTS] = enabled }
  }

  suspend fun setYoutubeShortsAutoBack(enabled: Boolean) {
    context.focusDataStore.edit { it[Keys.YOUTUBE_SHORTS_AUTO_BACK] = enabled }
  }

  suspend fun setYoutubeShortsStrictFallback(enabled: Boolean) {
    context.focusDataStore.edit { it[Keys.YOUTUBE_SHORTS_STRICT_FALLBACK] = enabled }
  }

  suspend fun setStrictModeDefault(enabled: Boolean) {
    context.focusDataStore.edit { it[Keys.STRICT_MODE_DEFAULT] = enabled }
  }

  suspend fun setStrictRecoveryConfig(phrase: String, holdSeconds: Int) {
    val normalized = phrase.trim().ifBlank { "FOCUS GUARD" }.take(32)
    context.focusDataStore.edit { prefs ->
      prefs[Keys.STRICT_RECOVERY_PHRASE] = normalized
      prefs[Keys.STRICT_EMERGENCY_HOLD_SECONDS] = holdSeconds.coerceIn(0, 15)
    }
  }

  suspend fun setActiveSession(state: ActiveSessionState) {
    context.focusDataStore.edit { prefs ->
      prefs[Keys.ACTIVE_IS_ACTIVE] = state.isActive
      prefs[Keys.ACTIVE_SESSION_ID] = state.sessionId
      prefs[Keys.ACTIVE_TITLE] = state.title
      prefs[Keys.ACTIVE_GOAL] = state.goalNote
      prefs[Keys.ACTIVE_STUDY_MODE] = state.studyMode.name
      prefs[Keys.ACTIVE_PHASE] = state.currentPhase.name
      prefs[Keys.ACTIVE_CURRENT_CYCLE] = state.currentCycle
      prefs[Keys.ACTIVE_TOTAL_CYCLES] = state.totalCycles
      prefs[Keys.ACTIVE_WORK_DURATION_MINUTES] = state.workDurationMinutes
      prefs[Keys.ACTIVE_BREAK_DURATION_MINUTES] = state.breakDurationMinutes
      prefs[Keys.ACTIVE_START_MILLIS] = state.startTimeMillis
      prefs[Keys.ACTIVE_PHASE_START_MILLIS] = state.phaseStartTimeMillis
      prefs[Keys.ACTIVE_END_MILLIS] = state.endTimeMillis
      prefs[Keys.ACTIVE_TOTAL_DURATION_MILLIS] = state.totalDurationMillis
      prefs[Keys.ACTIVE_IS_PAUSED] = state.isPaused
      prefs[Keys.ACTIVE_PAUSED_AT_MILLIS] = state.pausedAtMillis
      prefs[Keys.ACTIVE_PAUSED_ACCUMULATED_MILLIS] = state.pausedAccumulatedMillis
      prefs[Keys.ACTIVE_STRICT_MODE] = state.strictMode
      prefs[Keys.ACTIVE_IS_SHORT_BREAK] = state.isShortBreakActive
      prefs[Keys.ACTIVE_SHORT_BREAK_END_MILLIS] = state.shortBreakEndTimeMillis
      prefs[Keys.ACTIVE_SHORT_BREAK_DURATION] = state.shortBreakDurationMinutes
      prefs[Keys.ACTIVE_BLOCKED_PACKAGES] = state.blockedPackages
      prefs[Keys.ACTIVE_REELS_ONLY_PACKAGES] = state.reelsOnlyPackages
      prefs[Keys.ACTIVE_YOUTUBE_SHORTS_BLOCKED] = state.smartYoutubeShortsBlocked
      prefs[Keys.ACTIVE_SOCIAL_REELS_BLOCKED] = state.smartSocialReelsBlocked
      prefs[Keys.ACTIVE_BROWSER_SHORTS_BLOCKED] = state.smartBrowserShortsBlocked
      prefs[Keys.ACTIVE_BLOCKED_ATTEMPTS_COUNT] = state.blockedAttemptsCount
    }
  }

  suspend fun incrementActiveBlockedCount() {
    context.focusDataStore.edit { prefs ->
      val current = prefs[Keys.ACTIVE_BLOCKED_ATTEMPTS_COUNT] ?: 0
      prefs[Keys.ACTIVE_BLOCKED_ATTEMPTS_COUNT] = current + 1
    }
  }

  suspend fun clearActiveSession() {
    setActiveSession(ActiveSessionState(isActive = false))
  }

  suspend fun resetAllSettingsAndSession() {
    context.focusDataStore.edit { it.clear() }
  }

  private fun Preferences.toActiveSessionState(): ActiveSessionState {
    val mode =
      StudyMode.entries.firstOrNull { it.name == this[Keys.ACTIVE_STUDY_MODE] }
        ?: StudyMode.CUSTOM_TIMER
    val phase =
      SessionPhase.entries.firstOrNull { it.name == this[Keys.ACTIVE_PHASE] }
        ?: SessionPhase.FOCUS
    return ActiveSessionState(
      isActive = this[Keys.ACTIVE_IS_ACTIVE] ?: false,
      sessionId = this[Keys.ACTIVE_SESSION_ID] ?: 0L,
      title = this[Keys.ACTIVE_TITLE] ?: "Deep Study",
      goalNote = this[Keys.ACTIVE_GOAL] ?: "Stay focused on your coursework",
      studyMode = mode,
      currentPhase = phase,
      currentCycle = this[Keys.ACTIVE_CURRENT_CYCLE] ?: 1,
      totalCycles = this[Keys.ACTIVE_TOTAL_CYCLES] ?: 1,
      workDurationMinutes = this[Keys.ACTIVE_WORK_DURATION_MINUTES] ?: 60,
      breakDurationMinutes = this[Keys.ACTIVE_BREAK_DURATION_MINUTES] ?: 0,
      startTimeMillis = this[Keys.ACTIVE_START_MILLIS] ?: 0L,
      phaseStartTimeMillis = this[Keys.ACTIVE_PHASE_START_MILLIS] ?: (this[Keys.ACTIVE_START_MILLIS] ?: 0L),
      endTimeMillis = this[Keys.ACTIVE_END_MILLIS] ?: 0L,
      totalDurationMillis = this[Keys.ACTIVE_TOTAL_DURATION_MILLIS] ?: 0L,
      isPaused = this[Keys.ACTIVE_IS_PAUSED] ?: false,
      pausedAtMillis = this[Keys.ACTIVE_PAUSED_AT_MILLIS] ?: 0L,
      pausedAccumulatedMillis = this[Keys.ACTIVE_PAUSED_ACCUMULATED_MILLIS] ?: 0L,
      strictMode = this[Keys.ACTIVE_STRICT_MODE] ?: false,
      isShortBreakActive = this[Keys.ACTIVE_IS_SHORT_BREAK] ?: false,
      shortBreakEndTimeMillis = this[Keys.ACTIVE_SHORT_BREAK_END_MILLIS] ?: 0L,
      shortBreakDurationMinutes = this[Keys.ACTIVE_SHORT_BREAK_DURATION] ?: 5,
      blockedPackages = this[Keys.ACTIVE_BLOCKED_PACKAGES] ?: emptySet(),
      reelsOnlyPackages = this[Keys.ACTIVE_REELS_ONLY_PACKAGES] ?: emptySet(),
      smartYoutubeShortsBlocked = this[Keys.ACTIVE_YOUTUBE_SHORTS_BLOCKED] ?: true,
      smartSocialReelsBlocked = this[Keys.ACTIVE_SOCIAL_REELS_BLOCKED] ?: true,
      smartBrowserShortsBlocked = this[Keys.ACTIVE_BROWSER_SHORTS_BLOCKED] ?: true,
      blockedAttemptsCount = this[Keys.ACTIVE_BLOCKED_ATTEMPTS_COUNT] ?: 0,
    )
  }
}
