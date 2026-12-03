package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlarm
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.database.StudyMode
import com.example.services.ScheduleConflict
import com.example.services.ScheduleConflictDetector
import com.example.ui.FocusUiState
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocusSurfaceCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import com.example.utils.TimeFormatters
import java.util.Locale

private val WEEK_DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@Composable
fun ScheduleScreen(
  uiState: FocusUiState,
  onStartModeSession: (StudyMode, Int, Int, Int, Boolean) -> Unit,
  onSaveCustomIntervals: (Int, Int, Int) -> Unit,
  onAddSchedule: (String, Int, Int, Int, String, Boolean, StudyMode) -> Unit,
  onToggleSchedule: (Long, Boolean) -> Unit,
  onDeleteSchedule: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAddScheduleDialog by remember { mutableStateOf(false) }
  var showCustomIntervalsDialog by remember { mutableStateOf(false) }

  AtmosphericBackdrop(modifier = modifier) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("schedule_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "Study Schedule",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag("schedule_title"),
              )
              Text(
                text = "Pomodoro intervals, custom cycles, and automated study alarms.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Next Upcoming Scheduled Session Info
        uiState.nextSchedule?.let { next ->
          item {
            FocusSurfaceCard(
              borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
              containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
              modifier = Modifier.fillMaxWidth().testTag("schedule_next_session_card"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Alarm,
                  contentDescription = "Next scheduled study session",
                  tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Next Scheduled Session",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text = "${next.title} • ${next.formattedTime}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text = "Duration: ${TimeFormatters.formatDurationMinutes(next.durationMinutes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        // Study Interval Modes (Pomodoro 25/5, 50/10, Custom)
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Timer,
                  contentDescription = "Pomodoro & Focus Intervals",
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(text = "Pomodoro & Focus Intervals", style = MaterialTheme.typography.titleMedium)
              }

              IntervalLaunchRow(
                title = "Pomodoro Classic (25 / 5)",
                subtitle = "25m focus • 5m break × ${uiState.settings.customCycles} cycles",
                buttonTag = "schedule_start_pomodoro_25",
                onStart = {
                  onStartModeSession(
                    StudyMode.POMODORO_25_5,
                    25,
                    5,
                    uiState.settings.customCycles,
                    uiState.settings.strictModeDefault,
                  )
                },
              )

              IntervalLaunchRow(
                title = "Deep Work (50 / 10)",
                subtitle = "50m focus • 10m break × ${uiState.settings.customCycles} cycles",
                buttonTag = "schedule_start_deep_50",
                onStart = {
                  onStartModeSession(
                    StudyMode.DEEP_50_10,
                    50,
                    10,
                    uiState.settings.customCycles,
                    uiState.settings.strictModeDefault,
                  )
                },
              )

              IntervalLaunchRow(
                title =
                  "Custom (${uiState.settings.customWorkMinutes} / ${uiState.settings.customBreakMinutes})",
                subtitle =
                  "${uiState.settings.customWorkMinutes}m focus • ${uiState.settings.customBreakMinutes}m break × ${uiState.settings.customCycles} cycles",
                buttonTag = "schedule_start_custom_intervals",
                onStart = {
                  onStartModeSession(
                    StudyMode.CUSTOM_INTERVALS,
                    uiState.settings.customWorkMinutes,
                    uiState.settings.customBreakMinutes,
                    uiState.settings.customCycles,
                    uiState.settings.strictModeDefault,
                  )
                },
              )

              OutlinedButton(
                onClick = { showCustomIntervalsDialog = true },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("schedule_edit_intervals_button"),
                shape = MaterialTheme.shapes.small,
              ) {
                Icon(imageVector = Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Customize Work / Break Cycles")
              }
            }
          }
        }

        // Scheduled Study Blocks Header
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(text = "Scheduled Sessions", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Auto-starts blocking on selected days",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Button(
              onClick = { showAddScheduleDialog = true },
              modifier = Modifier.height(48.dp).testTag("schedule_add_button"),
              shape = MaterialTheme.shapes.small,
            ) {
              Icon(imageVector = Icons.Rounded.AddAlarm, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.size(6.dp))
              Text("Add Block")
            }
          }
        }

        if (uiState.schedules.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.Alarm,
              title = "No recurring schedules yet",
              subtitle = "Add daily or weekday study alarms to activate distraction blocking automatically.",
            )
          }
        } else {
          items(uiState.schedules, key = { it.id }) { schedule ->
            val mode =
              StudyMode.entries.firstOrNull { it.name == schedule.studyModeName }
                ?: StudyMode.CUSTOM_TIMER
            FocusSurfaceCard(
              modifier = Modifier.fillMaxWidth().testTag("schedule_item_${schedule.id}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = schedule.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text =
                      "${String.format(Locale.US, "%02d:%02d", schedule.hourOfDay, schedule.minute)} • ${TimeFormatters.formatDurationMinutes(schedule.durationMinutes)} • ${mode.displayName}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text =
                      "${schedule.daysOfWeekCsv}${if (schedule.strictMode) " • Strict" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (schedule.strictMode) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                  Switch(
                    checked = schedule.isEnabled,
                    onCheckedChange = { onToggleSchedule(schedule.id, it) },
                    modifier = Modifier.testTag("schedule_switch_${schedule.id}"),
                  )
                  IconButton(
                    onClick = { onDeleteSchedule(schedule.id) },
                    modifier = Modifier.testTag("schedule_delete_${schedule.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.DeleteOutline,
                      contentDescription = "Delete schedule ${schedule.title}",
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCustomIntervalsDialog) {
    CustomIntervalsDialog(
      initialWork = uiState.settings.customWorkMinutes,
      initialBreak = uiState.settings.customBreakMinutes,
      initialCycles = uiState.settings.customCycles,
      onDismiss = { showCustomIntervalsDialog = false },
      onSave = { work, brk, cycles ->
        onSaveCustomIntervals(work, brk, cycles)
        showCustomIntervalsDialog = false
      },
    )
  }

  if (showAddScheduleDialog) {
    AddScheduleFullDialog(
      defaultStrict = uiState.settings.strictModeDefault,
      existingSchedules = uiState.schedules,
      onDismiss = { showAddScheduleDialog = false },
      onSave = { title, hour, min, dur, days, strict, mode ->
        onAddSchedule(title, hour, min, dur, days, strict, mode)
        showAddScheduleDialog = false
      },
    )
  }
}

@Composable
private fun IntervalLaunchRow(
  title: String,
  subtitle: String,
  buttonTag: String,
  onStart: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Button(
        onClick = onStart,
        modifier = Modifier.height(48.dp).testTag(buttonTag),
        shape = MaterialTheme.shapes.small,
      ) {
        Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.size(4.dp))
        Text("Start")
      }
    }
  }
}

@Composable
private fun CustomIntervalsDialog(
  initialWork: Int,
  initialBreak: Int,
  initialCycles: Int,
  onDismiss: () -> Unit,
  onSave: (Int, Int, Int) -> Unit,
) {
  var work by remember { mutableStateOf(initialWork.toString()) }
  var brk by remember { mutableStateOf(initialBreak.toString()) }
  var cycles by remember { mutableStateOf(initialCycles.toString()) }

  val parsedWork = (work.toIntOrNull() ?: initialWork).coerceIn(5, 180)
  val parsedBreak = (brk.toIntOrNull() ?: initialBreak).coerceIn(1, 60)
  val parsedCycles = (cycles.toIntOrNull() ?: initialCycles).coerceIn(1, 12)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Custom Study Intervals") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = work,
          onValueChange = { work = it.filter(Char::isDigit).take(3) },
          label = { Text("Focus duration (minutes)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("interval_work_input"),
        )
        OutlinedTextField(
          value = brk,
          onValueChange = { brk = it.filter(Char::isDigit).take(2) },
          label = { Text("Break duration (minutes)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("interval_break_input"),
        )
        OutlinedTextField(
          value = cycles,
          onValueChange = { cycles = it.filter(Char::isDigit).take(2) },
          label = { Text("Cycles count") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("interval_cycles_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(parsedWork, parsedBreak, parsedCycles) },
        modifier = Modifier.testTag("interval_save_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddScheduleFullDialog(
  defaultStrict: Boolean,
  existingSchedules: List<com.example.database.ScheduledSessionEntity>,
  onDismiss: () -> Unit,
  onSave: (String, Int, Int, Int, String, Boolean, StudyMode) -> Unit,
) {
  var title by remember { mutableStateOf("Evening Study") }
  var hour by remember { mutableStateOf("19") }
  var minute by remember { mutableStateOf("00") }
  var duration by remember { mutableStateOf("90") }
  var selectedDays by remember { mutableStateOf(setOf("Mon", "Tue", "Wed", "Thu", "Fri")) }
  var strictMode by remember { mutableStateOf(defaultStrict) }
  var studyMode by remember { mutableStateOf(StudyMode.CUSTOM_TIMER) }

  val parsedHour = (hour.toIntOrNull() ?: 19).coerceIn(0, 23)
  val parsedMin = (minute.toIntOrNull() ?: 0).coerceIn(0, 59)
  val parsedDur = (duration.toIntOrNull() ?: 60).coerceIn(5, 480)
  val daysCsv = WEEK_DAYS.filter { it in selectedDays }.ifEmpty { WEEK_DAYS }.joinToString(",")

  val conflict: ScheduleConflict? =
    remember(parsedHour, parsedMin, parsedDur, daysCsv, existingSchedules) {
      ScheduleConflictDetector.findConflict(
        candidateHour = parsedHour,
        candidateMinute = parsedMin,
        candidateDurationMinutes = parsedDur,
        candidateDaysCsv = daysCsv,
        existingSchedules = existingSchedules,
      )
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Schedule Study Session") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Session Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("schedule_dialog_title"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = hour,
            onValueChange = { hour = it.filter(Char::isDigit).take(2) },
            label = { Text("Hour (0-23)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = minute,
            onValueChange = { minute = it.filter(Char::isDigit).take(2) },
            label = { Text("Min (0-59)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = duration,
          onValueChange = { duration = it.filter(Char::isDigit).take(3) },
          label = { Text("Duration (minutes)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          WEEK_DAYS.forEach { day ->
            val picked = day in selectedDays
            FilterChip(
              selected = picked,
              onClick = {
                selectedDays =
                  if (picked && selectedDays.size > 1) selectedDays - day else selectedDays + day
              },
              label = { Text(day) },
            )
          }
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          StudyMode.entries.forEach { mode ->
            FilterChip(
              selected = studyMode == mode,
              onClick = { studyMode = mode },
              label = { Text(mode.displayName) },
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Enable Strict Mode", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = strictMode, onCheckedChange = { strictMode = it })
        }

        if (conflict != null) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = AmberWarning.copy(alpha = 0.14f),
            modifier = Modifier.fillMaxWidth().testTag("schedule_conflict_warning"),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = "Schedule conflict detected",
                tint = AmberWarning,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text =
                  "Overlaps \"${conflict.conflictingSchedule.title}\" on ${conflict.sharedDays.joinToString(", ")}. Adjust time to avoid conflicts.",
                style = MaterialTheme.typography.labelSmall,
                color = AmberWarning,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            title,
            parsedHour,
            parsedMin,
            parsedDur,
            daysCsv,
            strictMode,
            studyMode,
          )
        },
        enabled = conflict == null,
        modifier = Modifier.testTag("schedule_dialog_save_button"),
      ) {
        Text("Save Schedule")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
