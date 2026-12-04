package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.database.AppBlockMode
import com.example.database.BlockProfileEntity
import com.example.database.StudyMode
import com.example.ui.FeaturedSocialAppUi
import com.example.ui.FocusUiState
import com.example.ui.components.AppDrawableIcon
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.DailyStudyGoalCard
import com.example.ui.components.FocusRankBadgePill
import com.example.ui.components.FocusSurfaceCard
import com.example.ui.components.FocusTimerRing
import com.example.ui.components.StatusPill
import com.example.ui.components.StudyTaskChecklistCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import com.example.utils.TimeFormatters

private val QUICK_PRESET_MINUTES = listOf(25, 30, 45, 60, 120, 180, 240)

@Composable
fun HomeScreen(
  uiState: FocusUiState,
  getAppIcon: (String) -> Drawable?,
  onSelectPresetMinutes: (Int) -> Unit,
  onSelectStudyMode: (StudyMode) -> Unit,
  onSetAppBlockMode: (String, AppBlockMode) -> Unit,
  onQuickStartSession: (Int) -> Unit,
  onEndActiveSession: () -> Unit,
  onOpenFocusSetup: () -> Unit,
  onOpenActiveSession: () -> Unit,
  onOpenAppSelection: () -> Unit,
  onOpenSchedule: () -> Unit,
  onOpenSettings: () -> Unit,
  onUpdateQuickGoal: (String) -> Unit = {},
  onApplyProfile: (BlockProfileEntity) -> Unit = {},
  onAddStudyTask: (String) -> Unit = {},
  onToggleStudyTask: (Long, Boolean) -> Unit = { _, _ -> },
  onDeleteStudyTask: (Long) -> Unit = {},
  onClearCompletedTasks: () -> Unit = {},
  onOpenStatistics: () -> Unit = {},
  onUpdateDailyGoalHours: (Float) -> Unit = {},
  onLogManualStudyMinutes: (Int) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val session = uiState.liveTimer.session
  val isRunning = uiState.isFocusSessionActive || session.isActive
  val displayMillis =
    if (isRunning) uiState.liveTimer.remainingMillis
    else uiState.selectedPresetMinutes * 60_000L

  val todayMinutes = uiState.statistics.todayFocusMinutes

  var showCustomDurationDialog by remember { mutableStateOf(false) }
  var showQuickGoalField by remember { mutableStateOf(false) }
  val haptics = LocalHapticFeedback.current
  val pulseTransition = rememberInfiniteTransition(label = "home_beacon")
  val beaconAlpha by
    pulseTransition.animateFloat(
      initialValue = 0.45f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(1100, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "beacon_alpha",
    )

  AtmosphericBackdrop(modifier = modifier) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("home_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Header, Focus Rank Badge & Shield Status
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top,
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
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
                    isRunning && session.isBreakActive -> "Break Active"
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

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FocusRankBadgePill(
                rank = uiState.statistics.rank,
                onClick = onOpenStatistics,
                modifier = Modifier.testTag("home_rank_pill"),
              )
              Text(
                text = "${uiState.blockedApps.size} blocked • ${uiState.reelsProtectedApps.size} Reels",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            AnimatedVisibility(
              visible = isRunning,
              enter = expandVertically() + fadeIn(),
              exit = shrinkVertically() + fadeOut(),
            ) {
              val accent = if (session.isBreakActive) EmeraldSuccess else CyanGlow
              Surface(
                onClick = onOpenActiveSession,
                shape = MaterialTheme.shapes.medium,
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("home_active_transform_banner"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(10.dp)
                        .alpha(beaconAlpha)
                        .clip(CircleShape)
                        .background(accent)
                  )
                  Text(
                    text =
                      if (session.isBreakActive) "Break Sanctuary Active • ${session.title}"
                      else "Focus Sanctuary Active • System Notification On",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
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
                      "Required to detect distracting apps, YouTube Shorts, and social Reels automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        // Hero Study Timer + Mode Chips + Inline Goal + Presets + START / END CTA
        item {
          FocusSurfaceCard(
            borderColor =
              if (isRunning) CyanGlow.copy(alpha = 0.55f)
              else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              if (!isRunning) {
                LazyRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxWidth().testTag("home_study_mode_row"),
                ) {
                  items(StudyMode.entries) { mode ->
                    val selected = uiState.selectedStudyMode == mode
                    FilterChip(
                      selected = selected,
                      onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectStudyMode(mode)
                      },
                      label = { Text(mode.displayName) },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                          selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                      modifier = Modifier.testTag("home_mode_${mode.name}"),
                    )
                  }
                }
              }

              FocusTimerRing(
                progress = if (isRunning) uiState.liveTimer.progressFraction else 0f,
                timeText = TimeFormatters.formatCountdown(displayMillis),
                modeBadge =
                  when {
                    isRunning && session.isBreakActive -> "Break Time"
                    isRunning -> session.studyMode.displayName
                    else -> uiState.selectedStudyMode.displayName
                  },
                subtitle =
                  when {
                    isRunning && session.isBreakActive ->
                      "Break • Cycle ${session.currentCycle}/${session.totalCycles}"
                    isRunning && session.isPaused -> "${session.title} • Paused"
                    isRunning ->
                      "${session.title} • Ends ${TimeFormatters.formatTimeOfDay(session.endTimeMillis)}"
                    uiState.selectedStudyMode == StudyMode.POMODORO_25_5 ->
                      "25m Focus / 5m Break • ${uiState.settings.customCycles} cycles"
                    uiState.selectedStudyMode == StudyMode.DEEP_50_10 ->
                      "50m Focus / 10m Break • ${uiState.settings.customCycles} cycles"
                    uiState.selectedStudyMode == StudyMode.CUSTOM_INTERVALS ->
                      "${uiState.settings.customWorkMinutes}m Focus / ${uiState.settings.customBreakMinutes}m Break"
                    else ->
                      "${TimeFormatters.formatDurationMinutes(uiState.selectedPresetMinutes)} Focus Duration"
                  },
                isActive = isRunning && !session.isPaused,
                isBreakPhase = session.isBreakActive,
                modifier = Modifier.testTag("home_timer_ring"),
              )

              if (!isRunning && uiState.selectedStudyMode == StudyMode.CUSTOM_TIMER) {
                LazyRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxWidth().testTag("home_preset_row"),
                ) {
                  items(QUICK_PRESET_MINUTES) { minutes ->
                    val selected = uiState.selectedPresetMinutes == minutes
                    FilterChip(
                      selected = selected,
                      onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectPresetMinutes(minutes)
                      },
                      label = {
                        Text(
                          text = TimeFormatters.formatDurationMinutes(minutes),
                          fontFamily = MonoFontFamily,
                        )
                      },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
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

              // Inline Study Goal / Intent Pill
              if (!isRunning) {
                Surface(
                  onClick = { showQuickGoalField = !showQuickGoalField },
                  shape = MaterialTheme.shapes.medium,
                  color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                  modifier = Modifier.fillMaxWidth().testTag("home_quick_goal_toggle"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.EditNote,
                      contentDescription = "Set study goal",
                      tint = CyanGlow,
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text =
                        uiState.quickGoalNote.ifBlank {
                          "Set focus intention (shown on blocking screen)"
                        },
                      style = MaterialTheme.typography.bodyMedium,
                      color =
                        if (uiState.quickGoalNote.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }

                AnimatedVisibility(visible = showQuickGoalField) {
                  OutlinedTextField(
                    value = uiState.quickGoalNote,
                    onValueChange = onUpdateQuickGoal,
                    label = { Text("What are you focusing on?") },
                    placeholder = { Text("e.g., Finish Organic Chemistry Ch. 5") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("home_quick_goal_input"),
                  )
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
                    Text("Open Cockpit", style = MaterialTheme.typography.labelLarge)
                  }

                  if (!session.strictMode) {
                    OutlinedButton(
                      onClick = onEndActiveSession,
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralDanger),
                      modifier = Modifier.height(54.dp).testTag("home_end_session_button"),
                      shape = MaterialTheme.shapes.medium,
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "End study session",
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.size(4.dp))
                      Text("End")
                    }
                  }
                } else {
                  Button(
                    onClick = {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      onQuickStartSession(uiState.selectedPresetMinutes)
                    },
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
                                CyanGlow,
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

        // Quick Shield Profiles Carousel
        if (uiState.profiles.isNotEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Quick Shield Profiles",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "1-tap rule presets",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("home_profiles_row"),
              ) {
                items(uiState.profiles, key = { it.id }) { profile ->
                  FocusSurfaceCard(
                    onClick = {
                      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      onApplyProfile(profile)
                    },
                    modifier = Modifier.widthIn(min = 165.dp, max = 210.dp).testTag("home_profile_${profile.id}"),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(16.dp),
                      )
                      Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                      )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                      text = profile.description,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 2,
                    )
                  }
                }
              }
            }
          }
        }

        // Daily Study Hours Goal Progress (Circular Indicator + Room Persistence)
        item {
          DailyStudyGoalCard(
            goal = uiState.dailyStudyGoal,
            onUpdateGoalHours = onUpdateDailyGoalHours,
            onLogManualMinutes = onLogManualStudyMinutes,
            modifier = Modifier.testTag("home_daily_goal_card"),
          )
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            MetricTile(
              icon = Icons.Rounded.Timer,
              accent = MaterialTheme.colorScheme.primary,
              label = "Focused Today",
              value = TimeFormatters.formatDurationMinutes(todayMinutes),
              modifier = Modifier.weight(1f).testTag("home_metric_focused_today"),
            )
            MetricTile(
              icon = Icons.Rounded.Bolt,
              accent = CoralDanger,
              label = "Blocked Today",
              value = "${uiState.statistics.totalBlockedToday}",
              modifier = Modifier.weight(1f).testTag("home_metric_blocked_today"),
            )
            MetricTile(
              icon = Icons.Rounded.LocalFireDepartment,
              accent = AmberWarning,
              label = "Study Streak",
              value = "${uiState.statistics.currentStreakDays}d",
              modifier = Modifier.weight(1f).testTag("home_metric_streak"),
            )
          }
        }

        // Inline Study Checklist
        item {
          StudyTaskChecklistCard(
            tasks = uiState.studyTasks,
            onAddTask = onAddStudyTask,
            onToggleTask = onToggleStudyTask,
            onDeleteTask = onDeleteStudyTask,
            onClearCompleted = onClearCompletedTasks,
          )
        }

        // Shortcuts to App Management & Schedules (+ Next Scheduled Session info)
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            FocusSurfaceCard(
              onClick = onOpenAppSelection,
              modifier = Modifier.weight(1f).testTag("home_shortcut_apps"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Apps,
                  contentDescription = "Manage blocked apps",
                  tint = MaterialTheme.colorScheme.primary,
                )
                Column {
                  Text(text = "App Rules", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = "${uiState.blockedApps.size} blocked • ${uiState.reelsProtectedApps.size} Reels",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            FocusSurfaceCard(
              onClick = onOpenSchedule,
              modifier = Modifier.weight(1f).testTag("home_shortcut_schedule"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CalendarMonth,
                  contentDescription = "Manage schedules",
                  tint = MaterialTheme.colorScheme.secondary,
                )
                Column {
                  Text(text = "Schedule", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text =
                      uiState.nextSchedule?.formattedTime
                        ?: "${uiState.schedules.count { it.isEnabled }} active blocks",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        // YouTube Smart Guard Summary
        item {
          FocusSurfaceCard(
            onClick = onOpenAppSelection,
            modifier = Modifier.fillMaxWidth().testTag("home_guarded_apps_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.SmartDisplay,
                contentDescription = "Smart YouTube Guard",
                tint =
                  if (uiState.smartYoutubeEnabled) EmeraldSuccess
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    if (uiState.smartYoutubeEnabled)
                      "YouTube Shorts Blocked • Normal Videos Open"
                    else "Smart YouTube Shorts Guard Off",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Calls, SMS & educational playlists stay accessible.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        // Social Media & Reels Guard Quick Cards (Instagram, Facebook, TikTok, WhatsApp)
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
                text = "Block full apps or selectively block Reels / short feeds",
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
                    text = "No featured social apps installed",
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
              onSetMode = { mode -> onSetAppBlockMode(socialApp.packageName, mode) },
            )
          }
        }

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
  onSetMode: (AppBlockMode) -> Unit,
) {
  val borderColor =
    when (app.blockMode) {
      AppBlockMode.BLOCK -> CoralDanger.copy(alpha = 0.45f)
      AppBlockMode.SMART_REELS_ONLY -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
      else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    }

  FocusSurfaceCard(
    borderColor = borderColor,
    modifier = Modifier.fillMaxWidth().testTag("featured_app_card_${app.packageName}"),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        AppDrawableIcon(
          drawable = iconDrawable,
          contentDescription = "${app.displayName} icon",
          modifier = Modifier.size(42.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = app.displayName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text =
              when (app.blockMode) {
                AppBlockMode.BLOCK -> "Full app blocked during focus"
                AppBlockMode.SMART_REELS_ONLY -> "Reels / short-video feed blocked • Messages open"
                else -> "Allowed during focus • ${app.packageName}"
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              when (app.blockMode) {
                AppBlockMode.BLOCK -> CoralDanger
                AppBlockMode.SMART_REELS_ONLY -> EmeraldSuccess
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
          )
        }
      }

      if (app.supportsSelectiveReels) {
        val modes =
          listOf(
            AppBlockMode.ALLOW to "Allow",
            AppBlockMode.SMART_REELS_ONLY to "Reels",
            AppBlockMode.BLOCK to "Block",
          )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          modes.forEachIndexed { idx, (mode, label) ->
            SegmentedButton(
              selected = app.blockMode == mode,
              onClick = { onSetMode(mode) },
              shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
              modifier = Modifier.testTag("featured_mode_${app.packageName}_${mode.name}"),
            ) {
              Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
          }
        }
      } else {
        val modes = listOf(AppBlockMode.ALLOW to "Allow", AppBlockMode.BLOCK to "Block App")
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          modes.forEachIndexed { idx, (mode, label) ->
            SegmentedButton(
              selected = app.blockMode == mode,
              onClick = { onSetMode(mode) },
              shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
              modifier = Modifier.testTag("featured_mode_${app.packageName}_${mode.name}"),
            ) {
              Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
          }
        }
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
  var hoursText by remember { mutableStateOf((initialMinutes / 60).toString()) }
  var minutesText by remember { mutableStateOf((initialMinutes % 60).toString()) }
  val h = (hoursText.toIntOrNull() ?: 0).coerceIn(0, 12)
  val m = (minutesText.toIntOrNull() ?: 0).coerceIn(0, 59)
  val total = (h * 60 + m).coerceIn(5, 720)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Custom Focus Duration") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Set any study duration between 5 minutes and 12 hours.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = hoursText,
            onValueChange = { hoursText = it.filter(Char::isDigit).take(2) },
            label = { Text("Hours") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("custom_hours_input"),
          )
          OutlinedTextField(
            value = minutesText,
            onValueChange = { minutesText = it.filter(Char::isDigit).take(2) },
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
