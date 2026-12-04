package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.database.SessionStatus
import com.example.statistics.DailyFocusPoint
import com.example.statistics.StreakDayCell
import com.example.statistics.TimeOfDaySlice
import com.example.statistics.TimelineSessionPoint
import com.example.ui.FocusUiState
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocusSurfaceCard
import com.example.ui.components.WeeklyFocusChart
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import com.example.utils.TimeFormatters
import kotlin.math.roundToInt

@Composable
fun StatisticsScreen(
  uiState: FocusUiState,
  onExportCsvRequested: ((String) -> Unit) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val stats = uiState.statistics
  val maxBlockedCount = (stats.topBlockedApps.maxOfOrNull { it.attemptCount } ?: 1).coerceAtLeast(1)
  var pendingCsvContent by remember { mutableStateOf<String?>(null) }

  val createCsvLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
      val csvText = pendingCsvContent
      pendingCsvContent = null
      if (uri != null && csvText != null) {
        writeTextToUri(context, uri, csvText)
      }
    }

  AtmosphericBackdrop(modifier = modifier) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("stats_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "Statistics",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag("stats_title"),
              )
              Text(
                text = "Real local metrics & session logs.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            OutlinedButton(
              onClick = {
                onExportCsvRequested { csv ->
                  pendingCsvContent = csv
                  createCsvLauncher.launch("focus_guard_statistics.csv")
                }
              },
              modifier = Modifier.height(48.dp).testTag("stats_export_csv_button"),
              shape = MaterialTheme.shapes.small,
            ) {
              Icon(imageVector = Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.size(6.dp))
              Text("CSV")
            }
          }
        }

        // Focus Rank & Mastery Progress Card
        item {
          val rank = stats.rank
          FocusSurfaceCard(
            borderColor = CyanGlow.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth().testTag("stats_rank_card"),
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = CyanGlow.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.MilitaryTech,
                        contentDescription = "Scholar rank",
                        tint = CyanGlow,
                        modifier = Modifier.size(24.dp),
                      )
                    }
                  }
                  Column {
                    Text(
                      text = "Level ${rank.level} • ${rank.rankTitle}",
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                    )
                    Text(
                      text = "Next tier: ${rank.nextRankTitle}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                Text(
                  text = "${rank.score} XP",
                  style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                  fontWeight = FontWeight.Bold,
                  color = CyanGlow,
                )
              }

              LinearProgressIndicator(
                progress = { rank.levelProgress },
                color = CyanGlow,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "${(rank.levelProgress * 100f).roundToInt()}% to ${rank.nextRankTitle}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "${stats.tasksCompletedCount} tasks done",
                  style = MaterialTheme.typography.labelSmall,
                  color = EmeraldSuccess,
                )
              }
            }
          }
        }

        // Daily, Weekly, Monthly Study Time Row
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            KpiStatCard(
              value = TimeFormatters.formatDurationMinutes(stats.todayFocusMinutes),
              label = "Today",
              accent = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f).testTag("stats_today_card"),
            )
            KpiStatCard(
              value = TimeFormatters.formatDurationMinutes(stats.weeklyFocusMinutes),
              label = "7 Days",
              accent = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.weight(1f).testTag("stats_week_card"),
            )
            KpiStatCard(
              value = TimeFormatters.formatDurationMinutes(stats.monthlyFocusMinutes),
              label = "30 Days",
              accent = EmeraldSuccess,
              modifier = Modifier.weight(1f).testTag("stats_month_card"),
            )
          }
        }

        // Study Streak, Total Focus & Pomodoro Completion Card
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth().testTag("stats_streak_card")) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = "Study streak",
                    tint = AmberWarning,
                  )
                  Text(text = "Streaks & Completion", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                  text = "Total: ${TimeFormatters.formatDurationMinutes(stats.totalFocusMinutes)}",
                  style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                  color = MaterialTheme.colorScheme.primary,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                MiniStatMetric(
                  value = "${stats.currentStreakDays}d",
                  label = "Current Streak",
                  color = AmberWarning,
                )
                MiniStatMetric(
                  value = "${stats.longestStreakDays}d",
                  label = "Best Streak",
                  color = MaterialTheme.colorScheme.primary,
                )
                MiniStatMetric(
                  value = "${stats.completedSessionsCount}",
                  label = "Completed",
                  color = EmeraldSuccess,
                )
                MiniStatMetric(
                  value = "${stats.interruptedSessionsCount}",
                  label = "Interrupted",
                  color = CoralDanger,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text =
                    "Pomodoro rate: ${stats.pomodoroCompletionRatePercent}% (${stats.pomodoroCompletedCount}/${stats.pomodoroTotalCount})",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "Blocked: ${stats.totalBlockedToday} today • ${stats.totalBlockedAllTime} total",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        // Peak Focus Hours Breakdown
        if (stats.timeOfDayBreakdown.isNotEmpty()) {
          item {
            FocusSurfaceCard(modifier = Modifier.fillMaxWidth().testTag("stats_peak_hours_card")) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = "Peak study windows",
                    tint = CyanGlow,
                  )
                  Text(text = "Peak Focus Windows", style = MaterialTheme.typography.titleMedium)
                }
                PeakHoursBreakdownView(slices = stats.timeOfDayBreakdown)
              }
            }
          }
        }

        // Weekly Progress Chart
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth().testTag("stats_weekly_chart_card")) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Insights,
                contentDescription = "Weekly progress chart",
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(text = "Weekly Focus Chart", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(10.dp))
            WeeklyFocusChart(points = stats.weeklyDailyBreakdown)
          }
        }

        // Monthly 30-Day Productivity Chart
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth().testTag("stats_monthly_chart_card")) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Insights,
                  contentDescription = "Monthly productivity chart",
                  tint = MaterialTheme.colorScheme.secondary,
                )
                Text(text = "Monthly Productivity (30 Days)", style = MaterialTheme.typography.titleMedium)
              }
              Text(
                text = TimeFormatters.formatDurationMinutes(stats.monthlyFocusMinutes),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.secondary,
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            MonthlyProductivityChart(points = stats.monthlyDailyBreakdown)
          }
        }

        // 28-Day Study Streak Calendar
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth().testTag("stats_streak_calendar_card")) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = "Study streak calendar",
                tint = EmeraldSuccess,
              )
              Text(text = "28-Day Study Streak Calendar", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(10.dp))
            StudyStreakCalendarGrid(days = stats.streakCalendarDays)
          }
        }

        // Daily Focus Timeline
        item {
          FocusSurfaceCard(modifier = Modifier.fillMaxWidth().testTag("stats_daily_timeline_card")) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Timeline,
                contentDescription = "Daily focus timeline",
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(text = "Today's Focus Timeline", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(10.dp))
            DailyFocusTimelineView(events = stats.todayTimeline)
          }
        }

        // App Distraction Breakdown
        item {
          Text(text = "App Distraction Breakdown", style = MaterialTheme.typography.titleMedium)
        }

        if (stats.topBlockedApps.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.Block,
              title = "No distractions intercepted yet",
              subtitle =
                "When Focus Guard blocks a distracting app, Shorts, or Reels during a study session, counts appear here.",
            )
          }
        } else {
          items(stats.topBlockedApps) { stat ->
            val ratio = (stat.attemptCount.toFloat() / maxBlockedCount.toFloat()).coerceIn(0.08f, 1f)
            FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(text = stat.appName, style = MaterialTheme.typography.titleMedium)
                    Text(
                      text = stat.packageName,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                  ) {
                    Text(
                      text = "${stat.attemptCount}x",
                      style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                  }
                }
                Box(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .height(6.dp)
                      .clip(RoundedCornerShape(50))
                      .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                ) {
                  Box(
                    modifier =
                      Modifier
                        .fillMaxWidth(ratio)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                          Brush.horizontalGradient(
                            listOf(
                              MaterialTheme.colorScheme.primary,
                              MaterialTheme.colorScheme.secondary,
                            )
                          )
                        )
                  )
                }
              }
            }
          }
        }

        // Session History
        item {
          Text(text = "Session History", style = MaterialTheme.typography.titleMedium)
        }

        if (stats.recentSessions.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.Timer,
              title = "No recorded sessions yet",
              subtitle = "Start a focus timer or schedule from Home to record real study history.",
            )
          }
        } else {
          items(stats.recentSessions, key = { it.id }) { session ->
            val completed = session.status == SessionStatus.COMPLETED
            FocusSurfaceCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text(text = session.title, style = MaterialTheme.typography.titleMedium)
                  Text(
                    text =
                      "${TimeFormatters.formatSessionDate(session.startTimeMillis)} • ${session.status.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = TimeFormatters.formatDurationMinutes(session.durationMinutes),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                  )
                  Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = session.status.displayName,
                    tint = if (completed) EmeraldSuccess else AmberWarning,
                    modifier = Modifier.size(18.dp),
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

@Composable
private fun PeakHoursBreakdownView(slices: List<TimeOfDaySlice>) {
  val maxMins = (slices.maxOfOrNull { it.minutesFocused } ?: 1).coerceAtLeast(1)
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    slices.forEach { slice ->
      val ratio =
        if (slice.minutesFocused == 0) 0.03f
        else (slice.minutesFocused.toFloat() / maxMins.toFloat()).coerceIn(0.08f, 1f)
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "${slice.label} (${slice.windowHint})",
            style = MaterialTheme.typography.labelMedium,
          )
          Text(
            text = TimeFormatters.formatDurationMinutes(slice.minutesFocused),
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
            color =
              if (slice.minutesFocused > 0) CyanGlow
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(50))
              .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth(ratio)
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(
                  if (slice.minutesFocused > 0)
                    Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary, CyanGlow))
                  else
                    Brush.horizontalGradient(
                      listOf(
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                      )
                    )
                )
          )
        }
      }
    }
  }
}

@Composable
private fun KpiStatCard(
  value: String,
  label: String,
  accent: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  FocusSurfaceCard(modifier = modifier) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
      fontWeight = FontWeight.Bold,
      color = accent,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun MiniStatMetric(
  value: String,
  label: String,
  color: androidx.compose.ui.graphics.Color,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
      fontWeight = FontWeight.Bold,
      color = color,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun MonthlyProductivityChart(points: List<DailyFocusPoint>) {
  val primary = MaterialTheme.colorScheme.secondary
  val muted = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
  val maxMinutes = (points.maxOfOrNull { it.minutesFocused } ?: 60).coerceAtLeast(60)

  Box(modifier = Modifier.fillMaxWidth().height(92.dp)) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      if (points.isEmpty()) return@Canvas
      val slot = size.width / points.size
      val barW = (slot * 0.62f).coerceAtLeast(3.dp.toPx())
      points.forEachIndexed { idx, pt ->
        val left = idx * slot + (slot - barW) / 2f
        val ratio = (pt.minutesFocused.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
        val h = (size.height * ratio).coerceAtLeast(if (pt.minutesFocused > 0) 6f else 3f)
        drawRoundRect(
          color = if (pt.minutesFocused > 0) primary else muted,
          topLeft = Offset(left, size.height - h),
          size = Size(barW, h),
          cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )
      }
    }
  }
}

@Composable
private fun StudyStreakCalendarGrid(days: List<StreakDayCell>) {
  val rows = days.chunked(7)
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    rows.forEach { week ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        week.forEach { cell ->
          val intensity =
            when {
              cell.minutesFocused >= 90 -> EmeraldSuccess.copy(alpha = 0.78f)
              cell.minutesFocused >= 30 -> EmeraldSuccess.copy(alpha = 0.45f)
              cell.minutesFocused > 0 -> EmeraldSuccess.copy(alpha = 0.22f)
              else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
            }
          Surface(
            modifier = Modifier.weight(1f).height(30.dp),
            shape = RoundedCornerShape(8.dp),
            color = intensity,
            border =
              if (cell.isToday) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
              else null,
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = cell.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DailyFocusTimelineView(events: List<TimelineSessionPoint>) {
  if (events.isEmpty()) {
    Text(
      text = "No study sessions logged yet today.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    return
  }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    events.forEach { item ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(if (item.completed) EmeraldSuccess else AmberWarning)
          )
          Column {
            Text(text = item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
              text = item.startTimeLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Text(
          text = TimeFormatters.formatDurationMinutes(item.durationMinutes),
          style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
          color = if (item.completed) EmeraldSuccess else AmberWarning,
        )
      }
    }
  }
}

private fun writeTextToUri(context: Context, uri: android.net.Uri, content: String) {
  runCatching {
    context.contentResolver.openOutputStream(uri)?.use { out ->
      out.write(content.toByteArray(Charsets.UTF_8))
      out.flush()
    }
  }.onSuccess {
    Toast.makeText(context, "Statistics exported to CSV.", Toast.LENGTH_SHORT).show()
  }.onFailure {
    Toast.makeText(context, "Unable to export CSV file.", Toast.LENGTH_SHORT).show()
  }
}
