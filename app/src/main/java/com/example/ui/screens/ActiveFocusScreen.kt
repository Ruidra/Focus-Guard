package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.FocusUiState
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.FocusSurfaceCard
import com.example.ui.components.FocusTimerRing
import com.example.ui.components.StrictModeExitDialog
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import com.example.utils.TimeFormatters
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveFocusScreen(
  uiState: FocusUiState,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onSkipBreak: () -> Unit,
  onStopSession: () -> Unit,
  onBackToHome: () -> Unit,
) {
  val session = uiState.liveTimer.session
  val progressPct = (uiState.liveTimer.progressFraction * 100f).roundToInt().coerceIn(0, 100)
  var showStandardStopDialog by remember { mutableStateOf(false) }
  var showStrictExitDialog by remember { mutableStateOf(false) }

  val blockedAppNames =
    remember(uiState.apps, session.blockedPackages) {
      val nameMap = uiState.apps.associateBy({ it.packageName }, { it.appName })
      session.blockedPackages.map { pkg ->
        nameMap[pkg] ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
      }.sorted()
    }

  val reelsAppNames =
    remember(uiState.apps, session.reelsOnlyPackages) {
      val nameMap = uiState.apps.associateBy({ it.packageName }, { it.appName })
      session.reelsOnlyPackages.map { pkg ->
        nameMap[pkg] ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
      }.sorted()
    }

  LaunchedEffect(session.isActive) {
    if (!session.isActive) {
      onBackToHome()
    }
  }

  AtmosphericBackdrop {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      Image(
        painter = painterResource(id = R.drawable.img_focus_calm),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().alpha(0.12f),
      )

      Column(
        modifier =
          Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          IconButton(
            onClick = onBackToHome,
            modifier = Modifier.testTag("active_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back to dashboard",
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (session.totalCycles > 1) {
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Text(
                  text = "Cycle ${session.currentCycle}/${session.totalCycles}",
                  style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).testTag("active_cycle_badge"),
                )
              }
            }

            Surface(
              shape = MaterialTheme.shapes.small,
              color =
                when {
                  session.isBreakActive -> EmeraldSuccess.copy(alpha = 0.16f)
                  session.strictMode -> AmberWarning.copy(alpha = 0.16f)
                  else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                if (session.isBreakActive) {
                  Icon(
                    imageVector = Icons.Rounded.Coffee,
                    contentDescription = "Break active",
                    tint = EmeraldSuccess,
                    modifier = Modifier.size(14.dp),
                  )
                } else if (session.strictMode) {
                  Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Strict mode active",
                    tint = AmberWarning,
                    modifier = Modifier.size(14.dp),
                  )
                }
                Text(
                  text =
                    when {
                      session.isBreakActive -> "Break Active"
                      session.strictMode -> "Strict Mode"
                      else -> "Focus Active"
                    },
                  style = MaterialTheme.typography.labelMedium,
                  color =
                    when {
                      session.isBreakActive -> EmeraldSuccess
                      session.strictMode -> AmberWarning
                      else -> MaterialTheme.colorScheme.primary
                    },
                )
              }
            }
          }
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = if (session.isBreakActive) "Earned Break — ${session.title}" else session.title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("active_session_title"),
          )
          Text(
            text =
              if (session.isBreakActive)
                "App blocking is paused until your break finishes."
              else session.goalNote,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }

        FocusTimerRing(
          progress = uiState.liveTimer.progressFraction,
          timeText = TimeFormatters.formatCountdown(uiState.liveTimer.remainingMillis),
          subtitle =
            when {
              session.isBreakActive -> "Break • $progressPct% complete"
              session.isPaused -> "Session Paused • $progressPct% complete"
              else -> "$progressPct% complete"
            },
          isActive = session.isActive && !session.isPaused,
          isBreakPhase = session.isBreakActive,
          size = 250.dp,
          modifier = Modifier.testTag("active_timer_ring"),
        )

        // Session Start, End & Linear Progress Card
        FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text(
                  text = "Phase Started",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = TimeFormatters.formatTimeOfDay(session.phaseStartTimeMillis.takeIf { it > 0 } ?: session.startTimeMillis),
                  style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = if (session.isBreakActive) "Focus Resumes" else "Phase Ends",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = TimeFormatters.formatTimeOfDay(session.endTimeMillis),
                  style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                  color = if (session.isBreakActive) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                )
              }
            }

            LinearProgressIndicator(
              progress = { uiState.liveTimer.progressFraction.coerceIn(0f, 1f) },
              color = if (session.isBreakActive) EmeraldSuccess else MaterialTheme.colorScheme.primary,
              modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.SmartDisplay,
                  contentDescription = null,
                  tint =
                    if (session.smartYoutubeShortsBlocked) EmeraldSuccess
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text =
                    if (session.smartYoutubeShortsBlocked) "YouTube Shorts Blocked"
                    else "YouTube Shorts Allowed",
                  style = MaterialTheme.typography.labelMedium,
                  color =
                    if (session.smartYoutubeShortsBlocked) EmeraldSuccess
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = "${session.blockedAttemptsCount} blocked in session",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Guarded Apps & Feeds
        FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Block,
                contentDescription = "Selected guarded apps",
                tint = CoralDanger,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Blocked Apps (${blockedAppNames.size}) & Reels (${reelsAppNames.size})",
                style = MaterialTheme.typography.titleMedium,
              )
            }

            if (blockedAppNames.isEmpty() && reelsAppNames.isEmpty()) {
              Text(
                text = "Smart Shorts & Browser URL guards active.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                blockedAppNames.forEach { appName ->
                  Surface(
                    shape = MaterialTheme.shapes.small,
                    color = CoralDanger.copy(alpha = 0.14f),
                  ) {
                    Text(
                      text = appName,
                      style = MaterialTheme.typography.labelMedium,
                      color = CoralDanger,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                  }
                }
                reelsAppNames.forEach { appName ->
                  Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                  ) {
                    Text(
                      text = "$appName Reels",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                  }
                }
              }
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.PhoneInTalk,
                contentDescription = null,
                tint = EmeraldSuccess,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = "Calls, emergency calling & SMS notifications remain active.",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldSuccess,
              )
            }
          }
        }

        // Controls
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (session.isBreakActive) {
            OutlinedButton(
              onClick = onSkipBreak,
              modifier = Modifier.weight(1f).height(52.dp).testTag("active_skip_break_button"),
              shape = MaterialTheme.shapes.medium,
            ) {
              Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.size(6.dp))
              Text("Skip Break")
            }
          } else if (!session.strictMode) {
            OutlinedButton(
              onClick = { if (session.isPaused) onResume() else onPause() },
              modifier = Modifier.weight(1f).height(52.dp).testTag("active_pause_resume_button"),
              shape = MaterialTheme.shapes.medium,
            ) {
              Icon(
                imageVector =
                  if (session.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.size(6.dp))
              Text(if (session.isPaused) "Resume" else "Pause")
            }
          }

          Button(
            onClick = {
              if (session.strictMode) showStrictExitDialog = true
              else showStandardStopDialog = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
            modifier = Modifier.weight(1f).height(52.dp).testTag("active_stop_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(
              imageVector = Icons.Rounded.Stop,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text("End Session")
          }
        }
      }
    }
  }

  if (showStandardStopDialog) {
    AlertDialog(
      onDismissRequest = { showStandardStopDialog = false },
      title = { Text("End Focus Session Early?") },
      text = {
        Text(
          "Your blocked apps will become accessible again and this session will be marked as Ended Early."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showStandardStopDialog = false
            onStopSession()
          },
          colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
          modifier = Modifier.testTag("confirm_end_session_button"),
        ) {
          Text("End Session")
        }
      },
      dismissButton = {
        TextButton(onClick = { showStandardStopDialog = false }) { Text("Keep Focusing") }
      },
    )
  }

  if (showStrictExitDialog) {
    StrictModeExitDialog(
      recoveryPhrase = uiState.settings.strictRecoveryPhrase,
      holdSeconds = uiState.settings.strictEmergencyHoldSeconds,
      onDismiss = { showStrictExitDialog = false },
      onConfirmExit = {
        showStrictExitDialog = false
        onStopSession()
      },
    )
  }
}
