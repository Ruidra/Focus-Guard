package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.database.AppBlockMode
import com.example.ui.FeaturedSocialAppUi
import com.example.ui.FocusUiState
import com.example.ui.components.AppDrawableIcon
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.FocusSurfaceCard
import com.example.ui.components.FocusTimerRing
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import com.example.utils.TimeFormatters

private val QUICK_PRESET_MINUTES = listOf(25, 30, 45, 60, 120, 180, 240)

@Composable
fun HomeScreen(
  uiState: FocusUiState,
  getAppIcon: (String) -> Drawable?,
  onSelectPresetMinutes: (Int) -> Unit,
  onToggleAppBlock: (String, Boolean) -> Unit,
  onQuickStartSession: (Int) -> Unit,
  onOpenFocusSetup: () -> Unit,
  onOpenActiveSession: () -> Unit,
  onOpenAppSelection: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val session = uiState.liveTimer.session
  val isRunning = session.isActive
  val displayMillis =
    if (isRunning) uiState.liveTimer.remainingMillis
    else uiState.selectedPresetMinutes * 60_000L

  var showCustomDurationDialog by remember { mutableStateOf(false) }

  AtmosphericBackdrop(modifier = modifier) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("home_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Greeting & Active Focus Status Header
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = TimeFormatters.greetingForHour(),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("home_greeting"),
              )
              Text(
                text = TimeFormatters.formatDateHeader(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            StatusPill(
              label =
                when {
                  isRunning && session.isPaused -> "Paused"
                  isRunning -> "Focus Active"
                  uiState.permissions.accessibilityEnabled -> "Shield Ready"
                  uiState.permissions.usageAccessGranted -> "Fallback Ready"
                  else -> "Setup Needed"
                },
              isReady = isRunning || uiState.permissions.coreBlockingReady,
              modifier = Modifier.testTag("home_status_pill"),
            )
          }
        }

        // Accessibility Permission Warning Banner
        if (!uiState.permissions.coreBlockingReady) {
          item {
            FocusSurfaceCard(
              onClick = onOpenSettings,
              borderColor = AmberWarning.copy(alpha = 0.45f),
              containerColor = AmberWarning.copy(alpha = 0.08f),
              modifier = Modifier.fillMaxWidth().testTag("home_permission_banner"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.WarningAmber,
                  contentDescription = "Accessibility permission required",
                  tint = AmberWarning,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Enable Accessibility Service",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  Text(
                    text =
                      "Required to detect foreground apps and block distracting social apps on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        // Large Circular Timer + Presets/Custom + START FOCUS CTA
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              FocusTimerRing(
                progress = if (isRunning) uiState.liveTimer.progressFraction else 0f,
                timeText = TimeFormatters.formatCountdown(displayMillis),
                subtitle =
                  when {
                    isRunning && session.isPaused -> "${session.title} • Paused"
                    isRunning ->
                      "${session.title} • Ends ${TimeFormatters.formatTimeOfDay(session.endTimeMillis)}"
                    else ->
                      "${TimeFormatters.formatDurationMinutes(uiState.selectedPresetMinutes)} Focus Duration"
                  },
                isActive = isRunning && !session.isPaused,
                modifier = Modifier.testTag("home_timer_ring"),
              )

              if (!isRunning) {
                LazyRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxWidth().testTag("home_preset_row"),
                ) {
                  items(QUICK_PRESET_MINUTES) { minutes ->
                    val selected = uiState.selectedPresetMinutes == minutes
                    FilterChip(
                      selected = selected,
                      onClick = { onSelectPresetMinutes(minutes) },
                      label = {
                        Text(
                          text = TimeFormatters.formatDurationMinutes(minutes),
                          fontFamily = MonoFontFamily,
                        )
                      },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                          selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                      modifier = Modifier.testTag("home_preset_$minutes"),
                    )
                  }
                  item {
                    val isCustomSelected = uiState.selectedPresetMinutes !in QUICK_PRESET_MINUTES
                    FilterChip(
                      selected = isCustomSelected,
                      onClick = { showCustomDurationDialog = true },
                      label = {
                        Text(
                          if (isCustomSelected)
                            "Custom (${TimeFormatters.formatDurationMinutes(uiState.selectedPresetMinutes)})"
                          else "Custom"
                        )
                      },
                      modifier = Modifier.testTag("home_preset_custom"),
                    )
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                if (isRunning) {
                  Button(
                    onClick = onOpenActiveSession,
                    modifier =
                      Modifier.weight(1f).height(54.dp).testTag("home_open_active_button"),
                    shape = MaterialTheme.shapes.medium,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Schedule,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Open Active Session", style = MaterialTheme.typography.labelLarge)
                  }
                } else {
                  Button(
                    onClick = { onQuickStartSession(uiState.selectedPresetMinutes) },
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    modifier =
                      Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(
                          Brush.horizontalGradient(
                            colors =
                              listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                              )
                          )
                        )
                        .testTag("home_start_focus_button"),
                    shape = MaterialTheme.shapes.medium,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.PlayArrow,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                      "START FOCUS",
                      style = MaterialTheme.typography.labelLarge,
                      color = Color.White,
                    )
                  }

                  OutlinedButton(
                    onClick = onOpenFocusSetup,
                    modifier = Modifier.height(54.dp).testTag("home_custom_setup_button"),
                    shape = MaterialTheme.shapes.medium,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Tune,
                      contentDescription = "Customize focus setup",
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Setup")
                  }
                }
              }
            }
          }
        }

        // Installed Social Apps Quick Block/Allow Cards (Instagram, Facebook, WhatsApp)
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "Social Media Guard",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "Installed social apps detected on your device",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TextButton(
              onClick = onOpenAppSelection,
              modifier = Modifier.testTag("home_all_apps_button"),
            ) {
              Text("All Apps")
            }
          }
        }

        if (uiState.featuredSocialApps.isEmpty()) {
          item {
            FocusSurfaceCard(
              onClick = onOpenAppSelection,
              modifier = Modifier.fillMaxWidth().testTag("home_no_featured_apps_card"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Apps,
                  contentDescription = "Browse installed apps",
                  tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Instagram, Facebook & WhatsApp not installed",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = "Tap to choose any installed applications on your phone to block.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        } else {
          items(uiState.featuredSocialApps, key = { it.packageName }) { socialApp ->
            FeaturedSocialAppCard(
              app = socialApp,
              iconDrawable = getAppIcon(socialApp.packageName),
              onToggle = { shouldBlock -> onToggleAppBlock(socialApp.packageName, shouldBlock) },
            )
          }
        }

        // Honest WhatsApp Blocking Notice when WhatsApp is set to Block
        if (uiState.isWhatsAppBlocked) {
          item {
            FocusSurfaceCard(
              borderColor = AmberWarning.copy(alpha = 0.45f),
              containerColor = AmberWarning.copy(alpha = 0.08f),
              modifier = Modifier.fillMaxWidth().testTag("home_whatsapp_warning"),
            ) {
              Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Info,
                  contentDescription = "WhatsApp blocking note",
                  tint = AmberWarning,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text =
                    "WhatsApp is set to Block: opening WhatsApp to read or send messages will also be blocked during the session. Incoming phone calls, emergency calls, and SMS notifications remain available.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        // Today's Metrics Strip
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            MetricTile(
              icon = Icons.Rounded.Timer,
              accent = MaterialTheme.colorScheme.primary,
              label = "Focused Today",
              value = TimeFormatters.formatDurationMinutes(uiState.statistics.todayFocusMinutes),
              modifier = Modifier.weight(1f).testTag("home_metric_focused_today"),
            )
            MetricTile(
              icon = Icons.Rounded.CheckCircle,
              accent = EmeraldSuccess,
              label = "Completed",
              value = "${uiState.statistics.completedSessionsCount}",
              modifier = Modifier.weight(1f).testTag("home_metric_completed_sessions"),
            )
            MetricTile(
              icon = Icons.Rounded.Bolt,
              accent = MaterialTheme.colorScheme.secondary,
              label = "Blocked Today",
              value = "${uiState.statistics.totalBlockedToday}",
              modifier = Modifier.weight(1f).testTag("home_metric_blocked_today"),
            )
          }
        }

        // YouTube Smart Guard & Additional Blocked Apps Summary
        item {
          FocusSurfaceCard(
            onClick = onOpenAppSelection,
            modifier = Modifier.fillMaxWidth().testTag("home_guarded_apps_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.SmartDisplay,
                  contentDescription = "Smart YouTube Guard",
                  tint =
                    if (uiState.smartYoutubeEnabled) EmeraldSuccess
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column {
                  Text(
                    text =
                      if (uiState.smartYoutubeEnabled)
                        "YouTube Shorts Blocked • Normal Videos Open"
                      else "Smart YouTube Shorts Guard Off",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = "${uiState.blockedApps.size} total apps selected to block • Calls & SMS always allowed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCustomDurationDialog) {
    CustomDurationDialog(
      initialMinutes = uiState.selectedPresetMinutes,
      onDismiss = { showCustomDurationDialog = false },
      onConfirm = { totalMinutes ->
        onSelectPresetMinutes(totalMinutes)
        showCustomDurationDialog = false
      },
    )
  }
}

@Composable
private fun FeaturedSocialAppCard(
  app: FeaturedSocialAppUi,
  iconDrawable: Drawable?,
  onToggle: (Boolean) -> Unit,
) {
  FocusSurfaceCard(
    borderColor =
      if (app.isBlocked) CoralDanger.copy(alpha = 0.45f)
      else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
    modifier = Modifier.fillMaxWidth().testTag("featured_app_card_${app.packageName}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      AppDrawableIcon(
        drawable = iconDrawable,
        contentDescription = "${app.displayName} icon",
        modifier = Modifier.size(44.dp),
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = app.displayName,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text =
            if (app.isBlocked) "Blocked during focus • ${app.packageName}"
            else "Allowed • ${app.packageName}",
          style = MaterialTheme.typography.labelSmall,
          color =
            if (app.isBlocked) CoralDanger
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = if (app.isBlocked) "Block" else "Allow",
          style = MaterialTheme.typography.labelMedium,
          color = if (app.isBlocked) CoralDanger else EmeraldSuccess,
        )
        Switch(
          checked = app.isBlocked,
          onCheckedChange = onToggle,
          modifier = Modifier.testTag("featured_app_switch_${app.packageName}"),
        )
      }
    }
  }
}

@Composable
private fun CustomDurationDialog(
  initialMinutes: Int,
  onDismiss: () -> Unit,
  onConfirm: (Int) -> Unit,
) {
  var hours by remember { mutableStateOf((initialMinutes / 60).toString()) }
  var minutes by remember { mutableStateOf((initialMinutes % 60).toString()) }

  val parsedH = (hours.toIntOrNull() ?: 0).coerceIn(0, 12)
  val parsedM = (minutes.toIntOrNull() ?: 0).coerceIn(0, 59)
  val total = (parsedH * 60 + parsedM).coerceIn(5, 720)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Custom Focus Duration") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Set your study timer between 5 minutes and 12 hours.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedTextField(
            value = hours,
            onValueChange = { hours = it.filter(Char::isDigit).take(2) },
            label = { Text("Hours") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("custom_hours_input"),
          )
          OutlinedTextField(
            value = minutes,
            onValueChange = { minutes = it.filter(Char::isDigit).take(2) },
            label = { Text("Minutes") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("custom_minutes_input"),
          )
        }
        Text(
          text = "Selected duration: ${TimeFormatters.formatDurationMinutes(total)}",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(total) },
        modifier = Modifier.testTag("custom_duration_confirm_button"),
      ) {
        Text("Set Duration")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun MetricTile(
  icon: ImageVector,
  accent: Color,
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  FocusSurfaceCard(modifier = modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.14f),
        modifier = Modifier.size(28.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(15.dp),
          )
        }
      }
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
