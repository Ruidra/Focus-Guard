package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAlarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.database.BlockProfileEntity
import com.example.ui.FocusUiState
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.FocusSurfaceCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.MonoFontFamily
import com.example.utils.TimeFormatters
import java.util.Locale
import kotlinx.coroutines.delay

private val SETUP_PRESETS = listOf(25, 30, 45, 60, 120, 180, 240)

@Composable
fun FocusSetupScreen(
  uiState: FocusUiState,
  onApplyProfile: (BlockProfileEntity) -> Unit,
  onStartSession: (title: String, goal: String, durationMinutes: Int, strictMode: Boolean) -> Unit,
  onAddSchedule: (title: String, hour: Int, minute: Int, durationMinutes: Int, daysCsv: String, strict: Boolean) -> Unit,
  onToggleSchedule: (Long, Boolean) -> Unit,
  onDeleteSchedule: (Long) -> Unit,
  onOpenAppSelection: () -> Unit,
  onBack: () -> Unit,
) {
  var sessionTitle by remember { mutableStateOf("Deep Study Session") }
  var goalNote by remember { mutableStateOf("Complete core reading & practice problems") }
  var hoursInput by remember(uiState.selectedPresetMinutes) {
    mutableStateOf((uiState.selectedPresetMinutes / 60).toString())
  }
  var minutesInput by remember(uiState.selectedPresetMinutes) {
    mutableStateOf((uiState.selectedPresetMinutes % 60).toString())
  }
  var strictMode by remember(uiState.settings.strictModeDefault) {
    mutableStateOf(uiState.settings.strictModeDefault)
  }
  var showStrictWarningDialog by remember { mutableStateOf(false) }
  var showScheduleDialog by remember { mutableStateOf(false) }

  var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(15_000L)
      nowMillis = System.currentTimeMillis()
    }
  }

  val parsedHours = (hoursInput.toIntOrNull() ?: 0).coerceIn(0, 12)
  val parsedMinutes = (minutesInput.toIntOrNull() ?: 0).coerceIn(0, 59)
  val totalMinutes = (parsedHours * 60 + parsedMinutes).coerceIn(5, 720)
  val endMillis = nowMillis + totalMinutes * 60_000L

  AtmosphericBackdrop(modifier = Modifier.navigationBarsPadding()) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("setup_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back",
            )
          }
          Text(
            text = "Focus Session Setup",
            style = MaterialTheme.typography.headlineMedium,
          )
        }
      }

      // Title & Goal Note
      item {
        FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = "Session Details", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
              value = sessionTitle,
              onValueChange = { sessionTitle = it },
              label = { Text("Session Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("setup_title_input"),
            )
            OutlinedTextField(
              value = goalNote,
              onValueChange = { goalNote = it },
              label = { Text("Study Goal (shown on blocking screen)") },
              maxLines = 2,
              modifier = Modifier.fillMaxWidth().testTag("setup_goal_input"),
            )
          }
        }
      }

      // Duration & Custom Hours/Minutes
      item {
        FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = "Duration", style = MaterialTheme.typography.titleMedium)

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(SETUP_PRESETS) { preset ->
                FilterChip(
                  selected = totalMinutes == preset,
                  onClick = {
                    hoursInput = (preset / 60).toString()
                    minutesInput = (preset % 60).toString()
                  },
                  label = { Text(TimeFormatters.formatDurationMinutes(preset)) },
                  modifier = Modifier.testTag("setup_preset_$preset"),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              OutlinedTextField(
                value = hoursInput,
                onValueChange = { v -> hoursInput = v.filter { it.isDigit() }.take(2) },
                label = { Text("Hours") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("setup_hours_input"),
              )
              OutlinedTextField(
                value = minutesInput,
                onValueChange = { v -> minutesInput = v.filter { it.isDigit() }.take(2) },
                label = { Text("Minutes") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("setup_minutes_input"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text(
                  text = "Start Time",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = TimeFormatters.formatTimeOfDay(nowMillis),
                  style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "Ends At",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = TimeFormatters.formatTimeOfDay(endMillis),
                  style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }

      // Blocklist Profile & Blocked Apps Review
      item {
        FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(text = "Active Blocklist", style = MaterialTheme.typography.titleMedium)
              TextButton(onClick = onOpenAppSelection) { Text("Edit Apps") }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(uiState.profiles, key = { it.id }) { profile ->
                OutlinedButton(
                  onClick = { onApplyProfile(profile) },
                  shape = MaterialTheme.shapes.small,
                ) {
                  Text(profile.name)
                }
              }
            }

            Text(
              text =
                "${uiState.blockedApps.size} apps blocked • Smart YouTube Shorts: ${if (uiState.smartYoutubeEnabled) "ON" else "OFF"} • Phone & SMS allowed",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (uiState.isWhatsAppBlocked) {
              Text(
                text =
                  "WhatsApp is set to Block: opening WhatsApp to read or send messages will also be blocked during this session.",
                style = MaterialTheme.typography.labelSmall,
                color = AmberWarning,
                modifier = Modifier.testTag("setup_whatsapp_warning"),
              )
            }
          }
        }
      }

      // Strict Mode Option
      item {
        FocusSurfaceCard(
          modifier = Modifier.fillMaxWidth(),
          borderColor =
            if (strictMode) AmberWarning.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = "Strict Focus Mode",
              tint = if (strictMode) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Strict Focus Mode",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  "Disables Pause and requires typing \"${uiState.settings.strictRecoveryPhrase}\" to exit early. Calls & emergency dialer remain available.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = strictMode,
              onCheckedChange = { enable ->
                if (enable) showStrictWarningDialog = true else strictMode = false
              },
              modifier = Modifier.testTag("setup_strict_mode_switch"),
            )
          }
        }
      }

      // Optional Scheduled Sessions
      item {
        FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(text = "Scheduled Study Blocks", style = MaterialTheme.typography.titleMedium)
              TextButton(
                onClick = { showScheduleDialog = true },
                modifier = Modifier.testTag("setup_add_schedule_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AddAlarm,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text("Add")
              }
            }

            if (uiState.schedules.isEmpty()) {
              Text(
                text = "Optional: save recurring daily study blocks for quick reminders.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              uiState.schedules.forEach { schedule ->
                Row(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text =
                        "${schedule.title} • ${String.format(Locale.US, "%02d:%02d", schedule.hourOfDay, schedule.minute)}",
                      style = MaterialTheme.typography.bodyLarge,
                      fontWeight = FontWeight.Medium,
                    )
                    Text(
                      text =
                        "${TimeFormatters.formatDurationMinutes(schedule.durationMinutes)} • ${schedule.daysOfWeekCsv}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                      checked = schedule.isEnabled,
                      onCheckedChange = { onToggleSchedule(schedule.id, it) },
                    )
                    IconButton(onClick = { onDeleteSchedule(schedule.id) }) {
                      Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete schedule",
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Start Session CTA
      item {
        Button(
          onClick = { onStartSession(sessionTitle, goalNote, totalMinutes, strictMode) },
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("setup_start_session_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.size(8.dp))
          Text(
            text = "Start ${TimeFormatters.formatDurationMinutes(totalMinutes)} Focus Session",
            style = MaterialTheme.typography.labelLarge,
          )
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
    }
  }

  if (showStrictWarningDialog) {
    AlertDialog(
      onDismissRequest = { showStrictWarningDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Rounded.Shield,
          contentDescription = null,
          tint = AmberWarning,
        )
      },
      title = { Text("Enable Strict Focus Mode?") },
      text = {
        Text(
          "Strict Mode prevents accidental pauses or one-tap cancellations during your study session. To exit early, you must type \"${uiState.settings.strictRecoveryPhrase}\".\n\nNote: Focus Guard respects Android platform limits—incoming calls, emergency calling, SMS, and device power/uninstall controls always remain accessible.",
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            strictMode = true
            showStrictWarningDialog = false
          },
          modifier = Modifier.testTag("strict_warning_confirm_button"),
        ) {
          Text("Enable Strict Mode")
        }
      },
      dismissButton = {
        TextButton(onClick = { showStrictWarningDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showScheduleDialog) {
    AddScheduleDialog(
      onDismiss = { showScheduleDialog = false },
      onSave = { title, hour, min, dur, days ->
        onAddSchedule(title, hour, min, dur, days, strictMode)
        showScheduleDialog = false
      },
    )
  }
}

@Composable
private fun AddScheduleDialog(
  onDismiss: () -> Unit,
  onSave: (String, Int, Int, Int, String) -> Unit,
) {
  var title by remember { mutableStateOf("Evening Study") }
  var hour by remember { mutableStateOf("19") }
  var minute by remember { mutableStateOf("00") }
  var duration by remember { mutableStateOf("90") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Scheduled Study Block") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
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
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            title,
            (hour.toIntOrNull() ?: 19).coerceIn(0, 23),
            (minute.toIntOrNull() ?: 0).coerceIn(0, 59),
            (duration.toIntOrNull() ?: 60).coerceIn(5, 480),
            "Mon,Tue,Wed,Thu,Fri",
          )
        }
      ) {
        Text("Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
