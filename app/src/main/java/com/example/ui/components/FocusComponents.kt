package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.database.StudyTaskEntity
import com.example.statistics.DailyFocusPoint
import com.example.statistics.FocusRankInfo
import com.example.ui.DailyStudyGoalProgress
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalFocusSessionVisualMode
import com.example.ui.theme.MonoFontFamily
import com.example.utils.TimeFormatters
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun AtmosphericBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val sessionVisual = LocalFocusSessionVisualMode.current
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val tertiary = MaterialTheme.colorScheme.tertiary

  val auraTransition = rememberInfiniteTransition(label = "focus_aura")
  val auraPulse by
    auraTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(3600, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "aura_pulse",
    )

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .drawBehind {
          val activeBoost = if (sessionVisual.isActive) 0.12f * auraPulse + 0.08f else 0f
          val shiftX = if (sessionVisual.isActive) (auraPulse - 0.5f) * size.width * 0.08f else 0f
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.17f + activeBoost), Color.Transparent),
                center = Offset(size.width * 0.22f + shiftX, size.height * 0.06f),
                radius = size.maxDimension * (0.58f + if (sessionVisual.isActive) 0.08f * auraPulse else 0f),
              )
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = 0.12f + activeBoost * 0.7f), Color.Transparent),
                center = Offset(size.width * 0.88f - shiftX, size.height * 0.20f),
                radius = size.maxDimension * 0.48f,
              )
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(tertiary.copy(alpha = 0.07f + activeBoost * 0.6f), Color.Transparent),
                center = Offset(size.width * 0.50f, size.height * 0.82f),
                radius = size.maxDimension * 0.52f,
              )
          )
          if (sessionVisual.isActive) {
            val haloAlpha = 0.10f + 0.12f * (1f - auraPulse)
            drawCircle(
              color = (if (sessionVisual.isBreak) EmeraldSuccess else CyanGlow).copy(alpha = haloAlpha),
              radius = size.minDimension * (0.42f + 0.12f * auraPulse),
              center = Offset(size.width * 0.5f, size.height * 0.26f),
              style = Stroke(width = 1.4.dp.toPx()),
            )
          }
        },
    content = content,
  )
}

@Composable
fun FocusSurfaceCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
  containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f),
  content: @Composable ColumnScope.() -> Unit,
) {
  var isHovered by remember { mutableStateOf(false) }
  val resolvedBorder =
    if (isHovered && onClick != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    else borderColor

  val hoverModifier =
    if (onClick != null) {
      modifier.pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            val event = awaitPointerEvent()
            when (event.type) {
              PointerEventType.Enter -> isHovered = true
              PointerEventType.Exit -> isHovered = false
            }
          }
        }
      }
    } else modifier

  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = hoverModifier,
      shape = MaterialTheme.shapes.large,
      color = containerColor,
      border = BorderStroke(1.dp, resolvedBorder),
      tonalElevation = 3.dp,
    ) {
      Column(modifier = Modifier.padding(18.dp), content = content)
    }
  } else {
    Surface(
      modifier = hoverModifier,
      shape = MaterialTheme.shapes.large,
      color = containerColor,
      border = BorderStroke(1.dp, resolvedBorder),
      tonalElevation = 1.dp,
    ) {
      Column(modifier = Modifier.padding(18.dp), content = content)
    }
  }
}

@Composable
fun FocusRankBadgePill(
  rank: FocusRankInfo,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
) {
  val content = @Composable {
    Row(
      modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.MilitaryTech,
        contentDescription = "Focus level ${rank.level}",
        tint = CyanGlow,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = "Lv.${rank.level} ${rank.rankTitle}",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "• ${rank.score} XP",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
        color = CyanGlow,
      )
    }
  }

  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = modifier,
      shape = RoundedCornerShape(50),
      color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
      border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.4f)),
    ) {
      content()
    }
  } else {
    Surface(
      modifier = modifier,
      shape = RoundedCornerShape(50),
      color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
      border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.4f)),
    ) {
      content()
    }
  }
}

@Composable
fun FocusTimerRing(
  progress: Float,
  timeText: String,
  subtitle: String,
  isActive: Boolean,
  modifier: Modifier = Modifier,
  modeBadge: String? = null,
  isBreakPhase: Boolean = false,
  size: Dp = 258.dp,
) {
  val animatedProgress by
    animateFloatAsState(
      targetValue = progress.coerceIn(0f, 1f),
      animationSpec = spring(stiffness = 150f),
      label = "timer_ring_progress",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "timer_pulse")
  val pulseAlpha by
    infiniteTransition.animateFloat(
      initialValue = 0.10f,
      targetValue = 0.28f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(2100, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_alpha",
    )
  val radarAngle by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(8000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "radar_angle",
    )

  val primary = if (isBreakPhase) EmeraldSuccess else MaterialTheme.colorScheme.primary
  val secondary = if (isBreakPhase) CyanGlow else MaterialTheme.colorScheme.secondary
  val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.34f)
  val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)

  Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val strokeWidth = 14.dp.toPx()
      val pad = strokeWidth / 2f + 18.dp.toPx()
      val arcSize = Size(this.size.width - pad * 2f, this.size.height - pad * 2f)
      val topLeft = Offset(pad, pad)
      val radius = arcSize.minDimension / 2f

      if (isActive) {
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(primary.copy(alpha = pulseAlpha), Color.Transparent),
              center = center,
              radius = this.size.minDimension / 2f,
            )
        )
        // Subtle outer orbital radar accent
        drawArc(
          color = CyanGlow.copy(alpha = 0.28f),
          startAngle = radarAngle,
          sweepAngle = 52f,
          useCenter = false,
          topLeft = Offset(pad - 14.dp.toPx(), pad - 14.dp.toPx()),
          size = Size(arcSize.width + 28.dp.toPx(), arcSize.height + 28.dp.toPx()),
          style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
        )
      }

      // Inner subtle dial plate gradient
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                primary.copy(alpha = if (isActive) 0.08f else 0.04f),
                Color.Transparent,
              ),
            center = center,
            radius = radius - strokeWidth,
          ),
        radius = (radius - strokeWidth).coerceAtLeast(10f),
        center = center,
      )

      val outerTickRadius = radius + 11.dp.toPx()
      val remainingRatio =
        if (isActive) (1f - animatedProgress).coerceIn(0.015f, 1f) else 1f
      val litTickThreshold = (remainingRatio * 60f).toInt()

      for (i in 0 until 60) {
        val angleRad = (-90.0 + i * 6.0) * PI / 180.0
        val isMajor = i % 5 == 0
        val len = if (isMajor) 5.5.dp.toPx() else 2.5.dp.toPx()
        val start =
          Offset(
            x = center.x + ((outerTickRadius - len) * cos(angleRad)).toFloat(),
            y = center.y + ((outerTickRadius - len) * sin(angleRad)).toFloat(),
          )
        val end =
          Offset(
            x = center.x + (outerTickRadius * cos(angleRad)).toFloat(),
            y = center.y + (outerTickRadius * sin(angleRad)).toFloat(),
          )
        val isLit = isActive && i <= litTickThreshold
        drawLine(
          color =
            when {
              isLit && isMajor -> CyanGlow.copy(alpha = 0.8f)
              isLit -> primary.copy(alpha = 0.55f)
              isMajor -> tickColor.copy(alpha = 0.45f)
              else -> tickColor
            },
          start = start,
          end = end,
          strokeWidth = if (isMajor) 1.7.dp.toPx() else 1.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }

      drawArc(
        color = trackColor,
        startAngle = -90f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
      )

      val sweep = remainingRatio * 360f
      val arcBrush =
        if (isActive) {
          Brush.sweepGradient(colors = listOf(primary, secondary, CyanGlow, primary))
        } else {
          Brush.linearGradient(
            colors = listOf(primary.copy(alpha = 0.78f), secondary.copy(alpha = 0.78f))
          )
        }

      drawArc(
        brush = arcBrush,
        startAngle = -90f,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
      )

      if (isActive) {
        val tipAngleRad = (-90.0 + sweep) * PI / 180.0
        val tipCenter =
          Offset(
            x = center.x + (radius * cos(tipAngleRad)).toFloat(),
            y = center.y + (radius * sin(tipAngleRad)).toFloat(),
          )
        drawCircle(color = CyanGlow.copy(alpha = 0.45f), radius = 8.dp.toPx(), center = tipCenter)
        drawCircle(color = Color.White, radius = 4.dp.toPx(), center = tipCenter)
      }
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(horizontal = 24.dp),
    ) {
      if (!modeBadge.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(50),
          color =
            (if (isBreakPhase) EmeraldSuccess else MaterialTheme.colorScheme.primary)
              .copy(alpha = 0.16f),
          modifier = Modifier.padding(bottom = 6.dp),
        ) {
          Text(
            text = modeBadge.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isBreakPhase) EmeraldSuccess else CyanGlow,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
          )
        }
      }

      Text(
        text = timeText,
        style = MaterialTheme.typography.headlineLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelMedium,
        color = if (isBreakPhase) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 2,
      )
    }
  }
}

@Composable
fun StudyTaskChecklistCard(
  tasks: List<StudyTaskEntity>,
  onAddTask: (String) -> Unit,
  onToggleTask: (Long, Boolean) -> Unit,
  onDeleteTask: (Long) -> Unit,
  onClearCompleted: () -> Unit,
  modifier: Modifier = Modifier,
  title: String = "Study Checklist",
) {
  var newTaskText by remember { mutableStateOf("") }
  val haptics = LocalHapticFeedback.current
  val completedCount = tasks.count { it.isCompleted }

  fun submitTask() {
    val clean = newTaskText.trim()
    if (clean.isNotEmpty()) {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onAddTask(clean)
      newTaskText = ""
    }
  }

  FocusSurfaceCard(modifier = modifier.fillMaxWidth().testTag("study_checklist_card")) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            imageVector = Icons.Rounded.TaskAlt,
            contentDescription = title,
            tint = CyanGlow,
            modifier = Modifier.size(19.dp),
          )
          Text(text = title, style = MaterialTheme.typography.titleMedium)
          if (tasks.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
              Text(
                text = "$completedCount/${tasks.size}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }
        }
        if (completedCount > 0) {
          TextButton(
            onClick = onClearCompleted,
            modifier = Modifier.testTag("study_checklist_clear_button"),
          ) {
            Text("Clear done", style = MaterialTheme.typography.labelSmall)
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = newTaskText,
          onValueChange = { newTaskText = it.take(80) },
          placeholder = { Text("Add a study task (e.g. Ch. 4 problems)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { submitTask() }),
          modifier = Modifier.weight(1f).testTag("study_task_input"),
        )
        Surface(
          onClick = { submitTask() },
          shape = MaterialTheme.shapes.small,
          color =
            if (newTaskText.isNotBlank()) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surface,
          modifier = Modifier.size(52.dp).testTag("study_task_add_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = "Add study task",
              tint =
                if (newTaskText.isNotBlank()) Color.White
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      AnimatedVisibility(visible = tasks.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          tasks.take(8).forEach { task ->
            val rowTint by
              animateColorAsState(
                targetValue =
                  if (task.isCompleted) EmeraldSuccess.copy(alpha = 0.08f)
                  else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                label = "task_row_tint",
              )
            Surface(
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleTask(task.id, !task.isCompleted)
              },
              shape = MaterialTheme.shapes.small,
              color = rowTint,
              modifier = Modifier.fillMaxWidth().testTag("study_task_row_${task.id}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    imageVector =
                      if (task.isCompleted) Icons.Rounded.CheckCircle
                      else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (task.isCompleted) "Completed" else "Incomplete",
                    tint =
                      if (task.isCompleted) EmeraldSuccess
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                  )
                  Text(
                    text = task.title,
                    style =
                      MaterialTheme.typography.bodyMedium.copy(
                        textDecoration =
                          if (task.isCompleted) TextDecoration.LineThrough
                          else TextDecoration.None
                      ),
                    color =
                      if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant
                      else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = { onDeleteTask(task.id) },
                  modifier = Modifier.size(36.dp).testTag("study_task_delete_${task.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove task",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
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
fun DailyStudyGoalCircularIndicator(
  progress: Float,
  percentText: String,
  hoursStudiedText: String,
  isGoalReached: Boolean,
  modifier: Modifier = Modifier,
  size: Dp = 114.dp,
) {
  val animatedProgress by
    animateFloatAsState(
      targetValue = progress.coerceIn(0f, 1f),
      animationSpec = spring(stiffness = 130f),
      label = "daily_goal_circle_progress",
    )

  val primary = if (isGoalReached) EmeraldSuccess else MaterialTheme.colorScheme.primary
  val accent = if (isGoalReached) EmeraldSuccess else CyanGlow
  val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)

  Box(
    modifier =
      modifier
        .size(size)
        .semantics {
          progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
        },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val strokePx = 10.dp.toPx()
      val pad = strokePx / 2f + 4.dp.toPx()
      val arcSize = Size(this.size.width - pad * 2f, this.size.height - pad * 2f)
      val topLeft = Offset(pad, pad)
      val radius = arcSize.minDimension / 2f

      drawArc(
        color = trackColor,
        startAngle = -90f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
      )

      val sweep = (animatedProgress * 360f).coerceAtLeast(if (animatedProgress > 0f) 6f else 0f)
      if (sweep > 0f) {
        drawArc(
          brush = Brush.sweepGradient(colors = listOf(primary, accent, primary)),
          startAngle = -90f,
          sweepAngle = sweep,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        val tipAngleRad = (-90.0 + sweep) * PI / 180.0
        val tipCenter =
          Offset(
            x = center.x + (radius * cos(tipAngleRad)).toFloat(),
            y = center.y + (radius * sin(tipAngleRad)).toFloat(),
          )
        drawCircle(color = accent.copy(alpha = 0.35f), radius = 6.dp.toPx(), center = tipCenter)
        drawCircle(color = Color.White, radius = 3.dp.toPx(), center = tipCenter)
      }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = percentText,
        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
        fontWeight = FontWeight.Bold,
        color = if (isGoalReached) EmeraldSuccess else MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = hoursStudiedText,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun DailyStudyGoalCard(
  goal: DailyStudyGoalProgress,
  onUpdateGoalHours: (Float) -> Unit,
  onLogManualMinutes: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showEditor by remember { mutableStateOf(false) }
  var draftHours by remember(goal.targetHours) { mutableFloatStateOf(goal.targetHours.coerceIn(0.5f, 12f)) }
  val haptics = LocalHapticFeedback.current
  val remainingMinutes = (goal.targetMinutes - goal.totalStudiedMinutes).coerceAtLeast(0)

  FocusSurfaceCard(
    borderColor =
      if (goal.isGoalReached) EmeraldSuccess.copy(alpha = 0.55f)
      else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Daily Study Hours Goal",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text =
              if (goal.isGoalReached) "Target achieved for today"
              else "${TimeFormatters.formatDurationMinutes(remainingMinutes)} remaining to target",
            style = MaterialTheme.typography.labelSmall,
            color =
              if (goal.isGoalReached) EmeraldSuccess
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        TextButton(
          onClick = { showEditor = !showEditor },
          modifier = Modifier.testTag("daily_goal_edit_button"),
        ) {
          Text(if (showEditor) "Close" else "Set Goal")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        DailyStudyGoalCircularIndicator(
          progress = goal.progressFraction,
          percentText = "${goal.progressPercent}%",
          hoursStudiedText = TimeFormatters.formatHoursDecimal(goal.totalStudiedMinutes),
          isGoalReached = goal.isGoalReached,
          modifier = Modifier.testTag("daily_study_goal_circle"),
        )

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text =
              "${TimeFormatters.formatHoursDecimal(goal.totalStudiedMinutes)} / ${String.format(Locale.US, "%.1fh", goal.targetHours)}",
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.Bold,
            color = if (goal.isGoalReached) EmeraldSuccess else MaterialTheme.colorScheme.primary,
          )
          Text(
            text =
              "${TimeFormatters.formatDurationMinutes(goal.sessionStudiedMinutes)} focus • ${TimeFormatters.formatDurationMinutes(goal.manualLoggedMinutes)} logged",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            listOf(15 to "+15m", 30 to "+30m", 60 to "+1h").forEach { (mins, label) ->
              Surface(
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onLogManualMinutes(mins)
                },
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.minimumInteractiveComponentSize().testTag("daily_goal_log_${mins}m"),
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                )
              }
            }
          }
        }
      }

      AnimatedVisibility(visible = showEditor) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth().testTag("daily_goal_editor_panel"),
        ) {
          val snappedHours = (round(draftHours * 2f) / 2f).coerceIn(0.5f, 12f)
          Text(
            text = "Daily Goal Target: ${String.format(Locale.US, "%.1f", snappedHours)} hrs/day",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.primary,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf(1f, 2f, 3f, 4f, 6f).forEach { hrs ->
              FilterChip(
                selected = kotlin.math.abs(snappedHours - hrs) < 0.1f,
                onClick = { draftHours = hrs },
                label = { Text("${hrs.toInt()}h") },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                  ),
                modifier = Modifier.weight(1f).testTag("daily_goal_chip_${hrs.toInt()}"),
              )
            }
          }

          Slider(
            value = draftHours,
            onValueChange = { draftHours = (round(it * 2f) / 2f).coerceIn(0.5f, 12f) },
            valueRange = 0.5f..12.0f,
            steps = 22,
            modifier = Modifier.fillMaxWidth().testTag("daily_goal_hours_slider"),
          )

          Button(
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onUpdateGoalHours(snappedHours)
              showEditor = false
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("daily_goal_save_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Text("Save ${String.format(Locale.US, "%.1f", snappedHours)}h Daily Goal")
          }
        }
      }
    }
  }
}

@Composable
fun ActiveSessionMiniBar(
  title: String,
  remainingText: String,
  isPaused: Boolean,
  isBreak: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent =
    when {
      isPaused -> AmberWarning
      isBreak -> EmeraldSuccess
      else -> MaterialTheme.colorScheme.primary
    }
  Surface(
    onClick = onClick,
    modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).testTag("mini_active_bar"),
    shape = MaterialTheme.shapes.medium,
    color = accent.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(9.dp)
              .clip(CircleShape)
              .background(if (isPaused) AmberWarning else EmeraldSuccess)
        )
        Column {
          Text(
            text =
              when {
                isPaused -> "$title • Paused"
                isBreak -> "$title • Break Active"
                else -> "$title • Focus Active"
              },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Tap to return to timer",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = remainingText,
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
          color = accent,
          fontWeight = FontWeight.Bold,
        )
        Icon(
          imageVector = Icons.Rounded.ArrowForward,
          contentDescription = "Open active session",
          tint = accent,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
fun StatusPill(
  label: String,
  isReady: Boolean,
  modifier: Modifier = Modifier,
) {
  val bg =
    if (isReady) EmeraldSuccess.copy(alpha = 0.14f) else AmberWarning.copy(alpha = 0.14f)
  val fg = if (isReady) EmeraldSuccess else AmberWarning
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = bg,
    border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = if (isReady) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
        contentDescription = label,
        tint = fg,
        modifier = Modifier.size(14.dp),
      )
      Text(text = label, style = MaterialTheme.typography.labelSmall, color = fg)
    }
  }
}

@Composable
fun AppDrawableIcon(
  drawable: Drawable?,
  contentDescription: String,
  modifier: Modifier = Modifier,
) {
  val bitmap = remember(drawable) { drawable?.let { drawableToBitmap(it) } }
  if (bitmap != null) {
    Image(
      bitmap = bitmap.asImageBitmap(),
      contentDescription = contentDescription,
      modifier = modifier.clip(RoundedCornerShape(12.dp)),
    )
  } else {
    Box(
      modifier =
        modifier
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Apps,
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
  if (drawable is BitmapDrawable && drawable.bitmap != null) {
    return drawable.bitmap
  }
  val width = drawable.intrinsicWidth.coerceAtLeast(64).coerceAtMost(144)
  val height = drawable.intrinsicHeight.coerceAtLeast(64).coerceAtMost(144)
  val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  drawable.setBounds(0, 0, canvas.width, canvas.height)
  drawable.draw(canvas)
  return bitmap
}

@Composable
fun WeeklyFocusChart(
  points: List<DailyFocusPoint>,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val muted = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
  val maxMinutes = (points.maxOfOrNull { it.minutesFocused } ?: 60).coerceAtLeast(60)
  var selectedIndex by remember(points) {
    mutableIntStateOf((points.indexOfFirst { it.isToday }).coerceAtLeast(0))
  }

  Column(modifier = modifier.fillMaxWidth()) {
    val selectedPoint = points.getOrNull(selectedIndex)
    if (selectedPoint != null) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (selectedPoint.isToday) "Today (${selectedPoint.dayLabel})" else selectedPoint.dayLabel,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "${selectedPoint.minutesFocused} min focused",
          style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }

    Box(modifier = Modifier.fillMaxWidth().height(152.dp)) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        if (points.isEmpty()) return@Canvas
        val barAreaWidth = size.width / points.size
        val barWidth = (barAreaWidth * 0.44f).coerceAtMost(28.dp.toPx())
        val topPadding = 10.dp.toPx()
        val usableHeight = (size.height - topPadding).coerceAtLeast(16f)

        val goalRatio = (60f / maxMinutes.toFloat()).coerceIn(0.1f, 0.95f)
        val goalY = size.height - (usableHeight * goalRatio)
        drawLine(
          color = muted,
          start = Offset(0f, goalY),
          end = Offset(size.width, goalY),
          strokeWidth = 1.dp.toPx(),
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )

        points.forEachIndexed { index, point ->
          val centerX = barAreaWidth * index + barAreaWidth / 2f
          val left = centerX - barWidth / 2f

          drawRoundRect(
            color = muted.copy(alpha = 0.22f),
            topLeft = Offset(left, topPadding),
            size = Size(barWidth, usableHeight),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
          )

          val ratio = (point.minutesFocused.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
          val fillHeight = (usableHeight * ratio).coerceAtLeast(if (point.minutesFocused > 0) 10f else 0f)
          if (fillHeight > 0f) {
            val isSelected = index == selectedIndex
            drawRoundRect(
              brush =
                Brush.verticalGradient(
                  colors =
                    if (isSelected) listOf(CyanGlow, primary)
                    else listOf(primary.copy(alpha = 0.72f), secondary.copy(alpha = 0.65f))
                ),
              topLeft = Offset(left, size.height - fillHeight),
              size = Size(barWidth, fillHeight),
              cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
      points.forEachIndexed { index, point ->
        val isSelected = index == selectedIndex
        Surface(
          shape = RoundedCornerShape(8.dp),
          color =
            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            else Color.Transparent,
          modifier = Modifier.clickable { selectedIndex = index },
        ) {
          Text(
            text = point.dayLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected || point.isToday) FontWeight.Bold else FontWeight.Normal,
            color =
              if (isSelected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }
    }
  }
}

@Composable
fun EmptyStateCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
) {
  FocusSurfaceCard(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun StrictModeExitDialog(
  recoveryPhrase: String,
  holdSeconds: Int = 5,
  onDismiss: () -> Unit,
  onConfirmExit: () -> Unit,
) {
  var typedPhrase by remember { mutableStateOf("") }
  val phraseMatches = typedPhrase.trim().equals(recoveryPhrase, ignoreCase = true)

  var isHolding by remember { mutableStateOf(false) }
  var holdProgress by remember { mutableFloatStateOf(if (holdSeconds <= 0) 1f else 0f) }

  LaunchedEffect(isHolding, holdSeconds) {
    if (holdSeconds <= 0) {
      holdProgress = 1f
      return@LaunchedEffect
    }
    if (isHolding) {
      val totalMs = holdSeconds * 1000L
      val stepMs = 50L
      var elapsed = (holdProgress * totalMs).toLong()
      while (isHolding && elapsed < totalMs) {
        delay(stepMs)
        elapsed += stepMs
        holdProgress = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
      }
    } else if (holdProgress < 1f) {
      holdProgress = 0f
    }
  }

  val canUnlock = phraseMatches && (holdSeconds <= 0 || holdProgress >= 1f)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Strict Focus Recovery",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text =
            "Strict Focus Mode helps prevent accidental exits. Phone calls, emergency dialer, and allowed messaging remain accessible at all times.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "1. Type recovery phrase: $recoveryPhrase",
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
        )
        OutlinedTextField(
          value = typedPhrase,
          onValueChange = { typedPhrase = it },
          label = { Text("Type $recoveryPhrase") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("strict_recovery_input"),
        )
        if (holdSeconds > 0) {
          Text(
            text = "2. Press & hold unlock bar for ${holdSeconds}s:",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Surface(
            shape = MaterialTheme.shapes.medium,
            color =
              if (holdProgress >= 1f) EmeraldSuccess.copy(alpha = 0.16f)
              else CoralDanger.copy(alpha = 0.12f),
            border =
              BorderStroke(
                1.dp,
                if (holdProgress >= 1f) EmeraldSuccess else CoralDanger.copy(alpha = 0.45f),
              ),
            modifier =
              Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pointerInput(holdSeconds) {
                  detectTapGestures(
                    onPress = {
                      isHolding = true
                      tryAwaitRelease()
                      isHolding = false
                    }
                  )
                }
                .testTag("strict_recovery_hold_bar"),
          ) {
            Column(
              modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
              verticalArrangement = Arrangement.Center,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.TouchApp,
                  contentDescription = null,
                  tint = if (holdProgress >= 1f) EmeraldSuccess else CoralDanger,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text =
                    when {
                      holdProgress >= 1f -> "Hold Verified — Ready to Exit"
                      isHolding -> "Keep Holding..."
                      else -> "Hold Here for ${holdSeconds}s"
                    },
                  style = MaterialTheme.typography.labelLarge,
                  color = if (holdProgress >= 1f) EmeraldSuccess else CoralDanger,
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              LinearProgressIndicator(
                progress = { holdProgress },
                color = if (holdProgress >= 1f) EmeraldSuccess else CoralDanger,
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirmExit,
        enabled = canUnlock,
        colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
        modifier = Modifier.testTag("strict_recovery_confirm_button"),
      ) {
        Text("End Session")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("strict_recovery_cancel_button"),
      ) {
        Text("Stay Focused")
      }
    },
  )
}
