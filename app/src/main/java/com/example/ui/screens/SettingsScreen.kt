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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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

@Composable
fun SettingsScreen(
  uiState: FocusUiState,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetDefaultDuration: (Int) -> Unit,
  onSetNotificationsEnabled: (Boolean) -> Unit,
  onSetSmartYoutubeShorts: (Boolean) -> Unit,
  onSetYoutubeAutoBack: (Boolean) -> Unit,
  onSetYoutubeStrictFallback: (Boolean) -> Unit,
  onSetStrictModeDefault: (Boolean) -> Unit,
  onRefreshPermissions: () -> Unit,
  onResetAllData: () -> Unit,
  onOpenPrivacyAndAbout: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var showResetDialog by remember { mutableStateOf(false) }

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
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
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
              text = "Configure blocking rules, YouTube Shorts guard, and device permissions.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Theme & Default Duration
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(text = "Appearance", style = MaterialTheme.typography.titleMedium)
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
              Text(text = "Default Focus Duration", style = MaterialTheme.typography.titleMedium)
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

        // Smart YouTube Shorts Blocking Config + Supported Versions & Limitations
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                text = "Smart YouTube Shorts Engine",
                style = MaterialTheme.typography.titleMedium,
              )
              ToggleSettingRow(
                title = "Block YouTube Shorts Only",
                subtitle = "Keeps normal educational videos, search, and playlists open.",
                checked = uiState.settings.smartYoutubeShortsEnabled,
                onCheckedChange = onSetSmartYoutubeShorts,
                testTag = "settings_smart_youtube_switch",
              )
              ToggleSettingRow(
                title = "Auto-Navigate Back from Shorts",
                subtitle = "Exits the Shorts reel screen before showing the Focus Guard screen.",
                checked = uiState.settings.youtubeShortsAutoBack,
                onCheckedChange = onSetYoutubeAutoBack,
                testTag = "settings_youtube_autoback_switch",
              )
              ToggleSettingRow(
                title = "Strict Fallback on Unrecognized Reels",
                subtitle =
                  "Increases Shorts sensitivity while still protecting standard long-form watch pages.",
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

        // Notifications & Strict Mode Default
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(text = "Focus Behavior", style = MaterialTheme.typography.titleMedium)
              ToggleSettingRow(
                title = "Session Notifications",
                subtitle = "Show live timer and completion alerts.",
                checked = uiState.settings.notificationsEnabled,
                onCheckedChange = onSetNotificationsEnabled,
                testTag = "settings_notifications_switch",
              )
              ToggleSettingRow(
                title = "Default to Strict Focus Mode",
                subtitle =
                  "Require recovery phrase \"${uiState.settings.strictRecoveryPhrase}\" to exit early.",
                checked = uiState.settings.strictModeDefault,
                onCheckedChange = onSetStrictModeDefault,
                testTag = "settings_strict_default_switch",
              )
            }
          }
        }

        // System Permissions & Battery Guidance
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                text = "Android Permissions & Reliability",
                style = MaterialTheme.typography.titleMedium,
              )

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
                    text = "Local-only processing, Accessibility scope & YouTube coverage",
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
          "This clears all local focus history, blocked attempt counts, custom profiles, and resets settings to defaults."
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
