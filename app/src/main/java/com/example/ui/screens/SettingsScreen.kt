package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.accessibility.YouTubeShortsDetector
import com.example.permissions.PermissionStatusHelper
import com.example.settings.ThemeMode
import com.example.ui.FocusUiState
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.FocusSurfaceCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CoralDanger
import com.example.utils.TimeFormatters
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
  uiState: FocusUiState,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetDefaultDuration: (Int) -> Unit,
  onSetDailyGoalMinutes: (Int) -> Unit,
  onSetNotificationsEnabled: (Boolean) -> Unit,
  onSetNotificationPreferences: (Boolean, Boolean, Boolean, Boolean) -> Unit,
  onSetSmartYoutubeShorts: (Boolean) -> Unit,
  onSetSmartSocialReels: (Boolean) -> Unit,
  onSetSmartBrowserShorts: (Boolean) -> Unit,
  onSetYoutubeAutoBack: (Boolean) -> Unit,
  onSetYoutubeStrictFallback: (Boolean) -> Unit,
  onSetStrictModeDefault: (Boolean) -> Unit,
  onSetStrictRecoveryConfig: (String, Int) -> Unit,
  onRefreshPermissions: () -> Unit,
  onResetAllData: () -> Unit,
  onOpenPrivacyAndAbout: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var showResetDialog by remember { mutableStateOf(false) }

  var phraseDraft by remember(uiState.settings.strictRecoveryPhrase) {
    mutableStateOf(uiState.settings.strictRecoveryPhrase)
  }
  var holdSlider by remember(uiState.settings.strictEmergencyHoldSeconds) {
    mutableFloatStateOf(uiState.settings.strictEmergencyHoldSeconds.toFloat())
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) onRefreshPermissions()
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val notificationLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
      onResult = { onRefreshPermissions() },
    )

  AtmosphericBackdrop(modifier = modifier) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("settings_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Settings",
              style = MaterialTheme.typography.headlineMedium,
              modifier = Modifier.testTag("settings_title"),
            )
            Text(
              text = "Customize themes, smart Shorts/Reels filters, alerts, and protection diagnostics.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Appearance, Daily Focus Goal & Default Duration
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(text = "Appearance & Goals", style = MaterialTheme.typography.titleMedium)
              SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { idx, mode ->
                  SegmentedButton(
                    selected = uiState.settings.themeMode == mode,
                    onClick = { onSetThemeMode(mode) },
                    shape =
                      SegmentedButtonDefaults.itemShape(index = idx, count = ThemeMode.entries.size),
                    modifier = Modifier.testTag("settings_theme_${mode.name}"),
                  ) {
                    Text(mode.label)
                  }
                }
              }

              Spacer(modifier = Modifier.height(4.dp))
              Text(text = "Daily Study Goal", style = MaterialTheme.typography.titleSmall)
              val goals = listOf(60, 120, 180, 240)
              SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                goals.forEachIndexed { idx, mins ->
                  SegmentedButton(
                    selected = uiState.settings.dailyGoalMinutes == mins,
                    onClick = { onSetDailyGoalMinutes(mins) },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = goals.size),
                    modifier = Modifier.testTag("settings_goal_$mins"),
                  ) {
                    Text(TimeFormatters.formatDurationMinutes(mins), maxLines = 1)
                  }
                }
              }

              Spacer(modifier = Modifier.height(4.dp))
              Text(text = "Default Session Duration", style = MaterialTheme.typography.titleSmall)
              val durations = listOf(25, 45, 60, 90, 120)
              SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                durations.forEachIndexed { idx, mins ->
                  SegmentedButton(
                    selected = uiState.settings.defaultDurationMinutes == mins,
                    onClick = { onSetDefaultDuration(mins) },
                    shape =
                      SegmentedButtonDefaults.itemShape(index = idx, count = durations.size),
                    modifier = Modifier.testTag("settings_duration_$mins"),
                  ) {
                    Text(TimeFormatters.formatDurationMinutes(mins), maxLines = 1)
                  }
                }
              }
            }
          }
        }

        // Smart Shorts & Reels Detection Config
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                text = "Smart Shorts & Reels Blocker",
                style = MaterialTheme.typography.titleMedium,
              )
              ToggleSettingRow(
                title = "YouTube Shorts Blocker",
                subtitle = "Blocks Shorts feed while allowing educational videos, playlists & search.",
                checked = uiState.settings.smartYoutubeShortsEnabled,
                onCheckedChange = onSetSmartYoutubeShorts,
                testTag = "settings_smart_youtube_switch",
              )
              ToggleSettingRow(
                title = "Social Media Reels & TikTok Blocker",
                subtitle = "Blocks Instagram Reels, Facebook Reels & TikTok feed when in Reels mode.",
                checked = uiState.settings.smartSocialReelsEnabled,
                onCheckedChange = onSetSmartSocialReels,
                testTag = "settings_smart_reels_switch",
              )
              ToggleSettingRow(
                title = "Browser Short-Form URL Blocker",
                subtitle = "Blocks /shorts, /reels, and tiktok.com URLs inside mobile browsers.",
                checked = uiState.settings.smartBrowserShortsEnabled,
                onCheckedChange = onSetSmartBrowserShorts,
                testTag = "settings_smart_browser_switch",
              )
              ToggleSettingRow(
                title = "Auto-Navigate Back from Feeds",
                subtitle = "Automatically exits the Shorts/Reels screen before showing Focus Guard.",
                checked = uiState.settings.youtubeShortsAutoBack,
                onCheckedChange = onSetYoutubeAutoBack,
                testTag = "settings_youtube_autoback_switch",
              )
              ToggleSettingRow(
                title = "Strict Fallback on Unrecognized Reels",
                subtitle = "Increases Shorts sensitivity while still protecting standard watch pages.",
                checked = uiState.settings.youtubeShortsStrictFallback,
                onCheckedChange = onSetYoutubeStrictFallback,
                testTag = "settings_youtube_strict_fallback_switch",
              )
              Text(
                text = YouTubeShortsDetector.SUPPORTED_VERSIONS_SUMMARY,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Granular Notifications
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(text = "Notifications", style = MaterialTheme.typography.titleMedium)
              ToggleSettingRow(
                title = "Master Notifications",
                subtitle = "Live session timer notification & completion alerts.",
                checked = uiState.settings.notificationsEnabled,
                onCheckedChange = onSetNotificationsEnabled,
                testTag = "settings_notifications_switch",
              )
              if (uiState.settings.notificationsEnabled) {
                ToggleSettingRow(
                  title = "Study Session Started",
                  subtitle = "Notify when a manual or scheduled session begins.",
                  checked = uiState.settings.notifySessionStarted,
                  onCheckedChange = { v ->
                    onSetNotificationPreferences(
                      v,
                      uiState.settings.notifyBreaks,
                      uiState.settings.notifyDistractionBlocked,
                      uiState.settings.notifySessionComplete,
                    )
                  },
                  testTag = "settings_notify_started_switch",
                )
                ToggleSettingRow(
                  title = "Break Started & Finished",
                  subtitle = "Notify when Pomodoro or interval breaks start and end.",
                  checked = uiState.settings.notifyBreaks,
                  onCheckedChange = { v ->
                    onSetNotificationPreferences(
                      uiState.settings.notifySessionStarted,
                      v,
                      uiState.settings.notifyDistractionBlocked,
                      uiState.settings.notifySessionComplete,
                    )
                  },
                  testTag = "settings_notify_breaks_switch",
                )
                ToggleSettingRow(
                  title = "Distraction Blocked",
                  subtitle = "Quiet notification when a blocked feed or app is intercepted.",
                  checked = uiState.settings.notifyDistractionBlocked,
                  onCheckedChange = { v ->
                    onSetNotificationPreferences(
                      uiState.settings.notifySessionStarted,
                      uiState.settings.notifyBreaks,
                      v,
                      uiState.settings.notifySessionComplete,
                    )
                  },
                  testTag = "settings_notify_blocked_switch",
                )
                ToggleSettingRow(
                  title = "Session Completed",
                  subtitle = "Celebrate completion when the focus timer reaches zero.",
                  checked = uiState.settings.notifySessionComplete,
                  onCheckedChange = { v ->
                    onSetNotificationPreferences(
                      uiState.settings.notifySessionStarted,
                      uiState.settings.notifyBreaks,
                      uiState.settings.notifyDistractionBlocked,
                      v,
                    )
                  },
                  testTag = "settings_notify_complete_switch",
                )
              }
            }
          }
        }

        // Strict Mode & Emergency Access Configuration
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(text = "Strict Mode & Emergency Access", style = MaterialTheme.typography.titleMedium)
              ToggleSettingRow(
                title = "Default to Strict Focus Mode",
                subtitle = "Disables Pause and requires phrase + hold confirmation to exit early.",
                checked = uiState.settings.strictModeDefault,
                onCheckedChange = onSetStrictModeDefault,
                testTag = "settings_strict_default_switch",
              )
              OutlinedTextField(
                value = phraseDraft,
                onValueChange = { phraseDraft = it.take(32) },
                label = { Text("Emergency Recovery Phrase") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("settings_strict_phrase_input"),
              )
              val holdInt = holdSlider.roundToInt().coerceIn(0, 15)
              Text(
                text = "Emergency Hold-to-Unlock Duration: ${holdInt}s",
                style = MaterialTheme.typography.bodyMedium,
              )
              Slider(
                value = holdSlider,
                onValueChange = { holdSlider = it },
                valueRange = 0f..15f,
                steps = 14,
                modifier = Modifier.fillMaxWidth().testTag("settings_strict_hold_slider"),
              )
              OutlinedButton(
                onClick = { onSetStrictRecoveryConfig(phraseDraft, holdInt) },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_strict_save_button"),
                shape = MaterialTheme.shapes.small,
              ) {
                Text("Save Strict Emergency Rules")
              }
            }
          }
        }

        // Protection & System Diagnostics Card
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth().testTag("settings_diagnostics_card")) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.HealthAndSafety,
                  contentDescription = "System Diagnostics",
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(text = "Protection & Battery Diagnostics", style = MaterialTheme.typography.titleMedium)
              }

              val diag = uiState.diagnostics
              val lastCheckLabel =
                if (diag.lastSuccessfulCheckMillis > 0L)
                  TimeFormatters.formatTimeOfDay(diag.lastSuccessfulCheckMillis)
                else "Standby"

              DiagnosticRow(
                label = "Monitor Foreground Service",
                value = if (diag.monitorServiceActive) "Running" else "Standby",
              )
              DiagnosticRow(
                label = "Active Schedules",
                value =
                  "${uiState.schedules.count { it.isEnabled }} enabled" +
                    (uiState.nextSchedule?.let { " • Next: ${it.formattedTime}" } ?: ""),
              )
              DiagnosticRow(
                label = "Last Successful Service Check",
                value = "$lastCheckLabel (${diag.accessibilityEventsInspected} scans)",
              )
              DiagnosticRow(
                label = "Last Guard Event",
                value = diag.lastEventNote,
              )

              Spacer(modifier = Modifier.height(4.dp))
              PermissionActionRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Accessibility Service",
                statusLabel = if (uiState.permissions.accessibilityEnabled) "Active" else "Off",
                isReady = uiState.permissions.accessibilityEnabled,
                onClick = {
                  PermissionStatusHelper.openSettingsSafely(
                    context,
                    PermissionStatusHelper.accessibilitySettingsIntent(),
                  )
                },
                testTag = "settings_accessibility_row",
              )
              PermissionActionRow(
                icon = Icons.Rounded.QueryStats,
                title = "Usage Access (Fallback)",
                statusLabel = if (uiState.permissions.usageAccessGranted) "Granted" else "Off",
                isReady = uiState.permissions.usageAccessGranted,
                onClick = {
                  PermissionStatusHelper.openSettingsSafely(
                    context,
                    PermissionStatusHelper.usageAccessSettingsIntent(),
                  )
                },
                testTag = "settings_usage_row",
              )
              PermissionActionRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Notifications",
                statusLabel = if (uiState.permissions.notificationsGranted) "Allowed" else "Off",
                isReady = uiState.permissions.notificationsGranted,
                onClick = {
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !uiState.permissions.notificationsGranted
                  ) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  } else {
                    PermissionStatusHelper.openSettingsSafely(
                      context,
                      PermissionStatusHelper.appNotificationSettingsIntent(context),
                    )
                  }
                },
                testTag = "settings_notifications_row",
              )
              PermissionActionRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Battery Optimization",
                statusLabel =
                  if (uiState.permissions.batteryOptimizationIgnored) "Unrestricted" else "Review",
                isReady = uiState.permissions.batteryOptimizationIgnored,
                onClick = {
                  PermissionStatusHelper.openSettingsSafely(
                    context,
                    PermissionStatusHelper.batteryOptimizationSettingsIntent(),
                  )
                },
                testTag = "settings_battery_row",
              )
              Text(
                text =
                  "Battery tip (Android 8.1 / Samsung): Add only Focus Guard to 'Unmonitored / Unrestricted apps' in Battery settings rather than turning off global device battery saving.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Privacy Policy & Data Reset
        item {
          FocusSurfaceCard(
            onClick = onOpenPrivacyAndAbout,
            modifier = Modifier.fillMaxWidth().testTag("settings_privacy_about_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PrivacyTip,
                  contentDescription = "Privacy Policy & About",
                  tint = MaterialTheme.colorScheme.primary,
                )
                Column {
                  Text(
                    text = "Privacy Policy & About Focus Guard",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = "Local-only storage, zero network tracking & permissions scope",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        item {
          OutlinedButton(
            onClick = { showResetDialog = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralDanger),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_reset_data_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(imageVector = Icons.Rounded.DeleteForever, contentDescription = null)
            Spacer(modifier = Modifier.padding(4.dp))
            Text("Reset All Local History & Settings")
          }
          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    }
  }

  if (showResetDialog) {
    AlertDialog(
      onDismissRequest = { showResetDialog = false },
      title = { Text("Reset Local Data?") },
      text = {
        Text(
          "This clears all local focus history, blocked attempt counts, schedules, profiles, and resets settings to defaults."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showResetDialog = false
            onResetAllData()
          },
          colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
          modifier = Modifier.testTag("settings_reset_confirm_button"),
        ) {
          Text("Reset Everything")
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun ToggleSettingRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun PermissionActionRow(
  icon: ImageVector,
  title: String,
  statusLabel: String,
  isReady: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.weight(1f),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = MaterialTheme.colorScheme.primary,
      )
      Text(text = title, style = MaterialTheme.typography.bodyLarge)
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      StatusPill(label = statusLabel, isReady = isReady)
      TextButton(onClick = onClick, modifier = Modifier.testTag(testTag)) {
        Text("Configure")
      }
    }
  }
}
