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
  val notificationsEnabled: Boolean = true,
  val smartYoutubeShortsEnabled: Boolean = true,
  val youtubeShortsAutoBack: Boolean = true,
  val youtubeShortsStrictFallback: Boolean = false,
  val strictModeDefault: Boolean = false,
  val strictRecoveryPhrase: String = "FOCUS GUARD",
)

data class ActiveSessionState(
  val isActive: Boolean = false,
  val sessionId: Long = 0L,
  val title: String = "Deep Study",
  val goalNote: String = "Stay focused on your coursework",
  val startTimeMillis: Long = 0L,
  val endTimeMillis: Long = 0L,
  val totalDurationMillis: Long = 0L,
  val isPaused: Boolean = false,
  val pausedAtMillis: Long = 0L,
  val pausedAccumulatedMillis: Long = 0L,
  val strictMode: Boolean = false,
  val blockedPackages: Set<String> = emptySet(),
  val smartYoutubeShortsBlocked: Boolean = true,
  val blockedAttemptsCount: Int = 0,
) {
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
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    val SMART_YOUTUBE_SHORTS = booleanPreferencesKey("smart_youtube_shorts")
    val YOUTUBE_SHORTS_AUTO_BACK = booleanPreferencesKey("youtube_shorts_auto_back")
    val YOUTUBE_SHORTS_STRICT_FALLBACK = booleanPreferencesKey("youtube_shorts_strict_fallback")
    val STRICT_MODE_DEFAULT = booleanPreferencesKey("strict_mode_default")
    val STRICT_RECOVERY_PHRASE = stringPreferencesKey("strict_recovery_phrase")

    val ACTIVE_IS_ACTIVE = booleanPreferencesKey("active_is_active")
    val ACTIVE_SESSION_ID = longPreferencesKey("active_session_id")
    val ACTIVE_TITLE = stringPreferencesKey("active_title")
    val ACTIVE_GOAL = stringPreferencesKey("active_goal")
    val ACTIVE_START_MILLIS = longPreferencesKey("active_start_millis")
    val ACTIVE_END_MILLIS = longPreferencesKey("active_end_millis")
    val ACTIVE_TOTAL_DURATION_MILLIS = longPreferencesKey("active_total_duration_millis")
    val ACTIVE_IS_PAUSED = booleanPreferencesKey("active_is_paused")
    val ACTIVE_PAUSED_AT_MILLIS = longPreferencesKey("active_paused_at_millis")
    val ACTIVE_PAUSED_ACCUMULATED_MILLIS = longPreferencesKey("active_paused_accumulated_millis")
    val ACTIVE_STRICT_MODE = booleanPreferencesKey("active_strict_mode")
    val ACTIVE_BLOCKED_PACKAGES = stringSetPreferencesKey("active_blocked_packages")
    val ACTIVE_YOUTUBE_SHORTS_BLOCKED = booleanPreferencesKey("active_youtube_shorts_blocked")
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
        notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
        smartYoutubeShortsEnabled = prefs[Keys.SMART_YOUTUBE_SHORTS] ?: true,
        youtubeShortsAutoBack = prefs[Keys.YOUTUBE_SHORTS_AUTO_BACK] ?: true,
        youtubeShortsStrictFallback = prefs[Keys.YOUTUBE_SHORTS_STRICT_FALLBACK] ?: false,
        strictModeDefault = prefs[Keys.STRICT_MODE_DEFAULT] ?: false,
        strictRecoveryPhrase = prefs[Keys.STRICT_RECOVERY_PHRASE] ?: "FOCUS GUARD",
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

  suspend fun setNotificationsEnabled(enabled: Boolean) {
    context.focusDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
  }

  suspend fun setSmartYoutubeShortsEnabled(enabled: Boolean) {
    context.focusDataStore.edit { it[Keys.SMART_YOUTUBE_SHORTS] = enabled }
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

  suspend fun setActiveSession(state: ActiveSessionState) {
    context.focusDataStore.edit { prefs ->
      prefs[Keys.ACTIVE_IS_ACTIVE] = state.isActive
      prefs[Keys.ACTIVE_SESSION_ID] = state.sessionId
      prefs[Keys.ACTIVE_TITLE] = state.title
      prefs[Keys.ACTIVE_GOAL] = state.goalNote
      prefs[Keys.ACTIVE_START_MILLIS] = state.startTimeMillis
      prefs[Keys.ACTIVE_END_MILLIS] = state.endTimeMillis
      prefs[Keys.ACTIVE_TOTAL_DURATION_MILLIS] = state.totalDurationMillis
      prefs[Keys.ACTIVE_IS_PAUSED] = state.isPaused
      prefs[Keys.ACTIVE_PAUSED_AT_MILLIS] = state.pausedAtMillis
      prefs[Keys.ACTIVE_PAUSED_ACCUMULATED_MILLIS] = state.pausedAccumulatedMillis
      prefs[Keys.ACTIVE_STRICT_MODE] = state.strictMode
      prefs[Keys.ACTIVE_BLOCKED_PACKAGES] = state.blockedPackages
      prefs[Keys.ACTIVE_YOUTUBE_SHORTS_BLOCKED] = state.smartYoutubeShortsBlocked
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

  private fun Preferences.toActiveSessionState(): ActiveSessionState =
    ActiveSessionState(
      isActive = this[Keys.ACTIVE_IS_ACTIVE] ?: false,
      sessionId = this[Keys.ACTIVE_SESSION_ID] ?: 0L,
      title = this[Keys.ACTIVE_TITLE] ?: "Deep Study",
      goalNote = this[Keys.ACTIVE_GOAL] ?: "Stay focused on your coursework",
      startTimeMillis = this[Keys.ACTIVE_START_MILLIS] ?: 0L,
      endTimeMillis = this[Keys.ACTIVE_END_MILLIS] ?: 0L,
      totalDurationMillis = this[Keys.ACTIVE_TOTAL_DURATION_MILLIS] ?: 0L,
      isPaused = this[Keys.ACTIVE_IS_PAUSED] ?: false,
      pausedAtMillis = this[Keys.ACTIVE_PAUSED_AT_MILLIS] ?: 0L,
      pausedAccumulatedMillis = this[Keys.ACTIVE_PAUSED_ACCUMULATED_MILLIS] ?: 0L,
      strictMode = this[Keys.ACTIVE_STRICT_MODE] ?: false,
      blockedPackages = this[Keys.ACTIVE_BLOCKED_PACKAGES] ?: emptySet(),
      smartYoutubeShortsBlocked = this[Keys.ACTIVE_YOUTUBE_SHORTS_BLOCKED] ?: true,
      blockedAttemptsCount = this[Keys.ACTIVE_BLOCKED_ATTEMPTS_COUNT] ?: 0,
    )
}
