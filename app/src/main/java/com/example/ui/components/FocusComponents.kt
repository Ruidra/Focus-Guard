package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.statistics.DailyFocusPoint
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun AtmosphericBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .drawBehind {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(size.width * 0.25f, size.height * 0.08f),
                radius = size.maxDimension * 0.55f,
              )
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.22f),
                radius = size.maxDimension * 0.45f,
              )
          )
        },
    content = content,
  )
}

@Composable
fun FocusSurfaceCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
  containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
  content: @Composable ColumnScope.() -> Unit,
) {
  var isHovered by remember { mutableStateOf(false) }
  val resolvedBorder =
    if (isHovered && onClick != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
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
      tonalElevation = 2.dp,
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
fun FocusTimerRing(
  progress: Float,
  timeText: String,
  subtitle: String,
  isActive: Boolean,
  modifier: Modifier = Modifier,
  isBreakPhase: Boolean = false,
  size: Dp = 250.dp,
) {
  val animatedProgress by
    animateFloatAsState(
      targetValue = progress.coerceIn(0f, 1f),
      animationSpec = spring(stiffness = 160f),
      label = "timer_ring_progress",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "timer_pulse")
  val pulseAlpha by
    infiniteTransition.animateFloat(
      initialValue = 0.08f,
      targetValue = 0.22f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(2200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_alpha",
    )

  val primary = if (isBreakPhase) EmeraldSuccess else MaterialTheme.colorScheme.primary
  val secondary = if (isBreakPhase) CyanGlow else MaterialTheme.colorScheme.secondary
  val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.34f)
  val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)

  Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val strokeWidth = 14.dp.toPx()
      val pad = strokeWidth / 2f + 16.dp.toPx()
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
      }

      val outerTickRadius = radius + 11.dp.toPx()
      for (i in 0 until 60) {
        val angleRad = (-90.0 + i * 6.0) * PI / 180.0
        val isMajor = i % 5 == 0
        val len = if (isMajor) 5.dp.toPx() else 2.5.dp.toPx()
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
        drawLine(
          color = if (isMajor) tickColor.copy(alpha = 0.45f) else tickColor,
          start = start,
          end = end,
          strokeWidth = if (isMajor) 1.6.dp.toPx() else 1.dp.toPx(),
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

      val remainingRatio =
        if (isActive) (1f - animatedProgress).coerceIn(0.015f, 1f) else 1f
      val sweep = remainingRatio * 360f
      val arcBrush =
        if (isActive) {
          Brush.sweepGradient(colors = listOf(primary, secondary, CyanGlow, primary))
        } else {
          Brush.linearGradient(
            colors = listOf(primary.copy(alpha = 0.72f), secondary.copy(alpha = 0.72f))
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
        drawCircle(color = Color.White, radius = 4.dp.toPx(), center = tipCenter)
      }
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(horizontal = 24.dp),
    ) {
      Text(
        text = timeText,
        style = MaterialTheme.typography.displayLarge.copy(fontFamily = MonoFontFamily),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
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
