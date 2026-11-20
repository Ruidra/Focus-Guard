package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.database.SessionStatus
import com.example.ui.FocusUiState
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocusSurfaceCard
import com.example.ui.components.WeeklyFocusChart
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import com.example.utils.TimeFormatters

@Composable
fun StatisticsScreen(
  uiState: FocusUiState,
  modifier: Modifier = Modifier,
) {
  val stats = uiState.statistics
  val maxBlockedCount = (stats.topBlockedApps.maxOfOrNull { it.attemptCount } ?: 1).coerceAtLeast(1)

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
              text = "Focus Insights",
              style = MaterialTheme.typography.headlineMedium,
              modifier = Modifier.testTag("stats_title"),
            )
            Text(
              text = "All metrics are calculated locally from your real study history.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // KPI Summary Row
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            FocusSurfaceCard(modifier = Modifier.weight(1f).testTag("stats_today_card")) {
              Text(
                text = TimeFormatters.formatDurationMinutes(stats.todayFocusMinutes),
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Today",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            FocusSurfaceCard(modifier = Modifier.weight(1f).testTag("stats_week_card")) {
              Text(
                text = TimeFormatters.formatDurationMinutes(stats.weeklyFocusMinutes),
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
              )
              Text(
                text = "7-Day Total",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            FocusSurfaceCard(modifier = Modifier.weight(1f).testTag("stats_completed_card")) {
              Text(
                text = "${stats.completedSessionsCount}",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = EmeraldSuccess,
              )
              Text(
                text = "Completed",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Interactive Weekly Progress Chart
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
              Text(text = "Weekly Progress", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(10.dp))
            WeeklyFocusChart(points = stats.weeklyDailyBreakdown)
          }
        }

        // Most Frequently Blocked Apps
        item {
          Text(
            text = "Most Frequently Blocked",
            style = MaterialTheme.typography.titleMedium,
          )
        }

        if (stats.topBlockedApps.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.Block,
              title = "No distractions intercepted yet",
              subtitle =
                "When you open a blocked app or YouTube Shorts during focus mode, it will appear here.",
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
                    Text(
                      text = stat.appName,
                      style = MaterialTheme.typography.titleMedium,
                    )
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
          Text(
            text = "Session History",
            style = MaterialTheme.typography.titleMedium,
          )
        }

        if (stats.recentSessions.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.Timer,
              title = "No completed sessions yet",
              subtitle = "Start a study timer from the Focus tab to begin tracking your progress.",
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
                  Text(
                    text = session.title,
                    style = MaterialTheme.typography.titleMedium,
                  )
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
