package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.settings.ThemeMode

data class FocusThemeSessionMode(
  val isActive: Boolean = false,
  val isBreak: Boolean = false,
)

val LocalFocusSessionVisualMode = compositionLocalOf { FocusThemeSessionMode() }

private val FocusDarkColorScheme =
  darkColorScheme(
    primary = SapphirePrimary,
    onPrimary = Color.White,
    primaryContainer = SapphireSoft,
    onPrimaryContainer = InkLight,
    secondary = VioletAccent,
    onSecondary = Color.White,
    secondaryContainer = VioletSoft,
    onSecondaryContainer = InkLight,
    tertiary = CyanGlow,
    background = NavyDeep,
    onBackground = InkLight,
    surface = NavySurface,
    onSurface = InkLight,
    surfaceVariant = NavyCard,
    onSurfaceVariant = InkMuted,
    surfaceContainerHigh = NavyCardElevated,
    outline = NavyOutline,
    outlineVariant = NavyOutline.copy(alpha = 0.55f),
    error = CoralDanger,
    onError = Color.White,
  )

private val FocusActiveDarkColorScheme =
  darkColorScheme(
    primary = FocusTealPrimary,
    onPrimary = Color.White,
    primaryContainer = FocusTealSoft,
    onPrimaryContainer = InkLight,
    secondary = FocusIndigoSecondary,
    onSecondary = Color.White,
    secondaryContainer = FocusIndigoSoft,
    onSecondaryContainer = InkLight,
    tertiary = CyanGlow,
    background = FocusObsidianBg,
    onBackground = InkLight,
    surface = FocusObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = FocusObsidianCard,
    onSurfaceVariant = InkMuted,
    surfaceContainerHigh = FocusObsidianElevated,
    outline = FocusObsidianOutline,
    outlineVariant = FocusObsidianOutline.copy(alpha = 0.65f),
    error = CoralDanger,
    onError = Color.White,
  )

private val BreakActiveDarkColorScheme =
  darkColorScheme(
    primary = BreakMintPrimary,
    onPrimary = Color.White,
    primaryContainer = BreakMintSoft,
    onPrimaryContainer = InkLight,
    secondary = CyanGlow,
    onSecondary = Color.White,
    secondaryContainer = FocusTealSoft,
    onSecondaryContainer = InkLight,
    tertiary = EmeraldSuccess,
    background = BreakForestBg,
    onBackground = InkLight,
    surface = BreakForestSurface,
    onSurface = InkLight,
    surfaceVariant = BreakForestCard,
    onSurfaceVariant = InkMuted,
    surfaceContainerHigh = BreakForestCard,
    outline = BreakForestOutline,
    outlineVariant = BreakForestOutline.copy(alpha = 0.65f),
    error = CoralDanger,
    onError = Color.White,
  )

private val FocusLightColorScheme =
  lightColorScheme(
    primary = SapphireLightPrimary,
    onPrimary = Color.White,
    primaryContainer = SapphireLightSoft,
    onPrimaryContainer = InkDark,
    secondary = VioletLightAccent,
    onSecondary = Color.White,
    secondaryContainer = VioletLightSoft,
    onSecondaryContainer = InkDark,
    tertiary = SapphireLightPrimary,
    background = AlabasterBg,
    onBackground = InkDark,
    surface = WhiteSurface,
    onSurface = InkDark,
    surfaceVariant = SlateCard,
    onSurfaceVariant = InkDarkMuted,
    surfaceContainerHigh = WhiteSurface,
    outline = SlateOutline,
    outlineVariant = SlateOutline.copy(alpha = 0.7f),
    error = CoralDanger,
    onError = Color.White,
  )

private val FocusActiveLightColorScheme =
  lightColorScheme(
    primary = FocusLightPrimary,
    onPrimary = Color.White,
    primaryContainer = FocusLightSoft,
    onPrimaryContainer = InkDark,
    secondary = SapphireLightPrimary,
    onSecondary = Color.White,
    secondaryContainer = SapphireLightSoft,
    onSecondaryContainer = InkDark,
    tertiary = FocusTealPrimary,
    background = FocusLightBg,
    onBackground = InkDark,
    surface = FocusLightSurface,
    onSurface = InkDark,
    surfaceVariant = FocusLightCard,
    onSurfaceVariant = InkDarkMuted,
    surfaceContainerHigh = FocusLightSurface,
    outline = FocusLightOutline,
    outlineVariant = FocusLightOutline.copy(alpha = 0.75f),
    error = CoralDanger,
    onError = Color.White,
  )

val FocusShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
private fun animateSchemeColor(target: Color, label: String): Color {
  val color by animateColorAsState(targetValue = target, animationSpec = tween(550), label = label)
  return color
}

@Composable
private fun rememberAnimatedColorScheme(target: ColorScheme): ColorScheme =
  target.copy(
    primary = animateSchemeColor(target.primary, "theme_primary"),
    primaryContainer = animateSchemeColor(target.primaryContainer, "theme_primary_container"),
    secondary = animateSchemeColor(target.secondary, "theme_secondary"),
    secondaryContainer = animateSchemeColor(target.secondaryContainer, "theme_secondary_container"),
    tertiary = animateSchemeColor(target.tertiary, "theme_tertiary"),
    background = animateSchemeColor(target.background, "theme_background"),
    surface = animateSchemeColor(target.surface, "theme_surface"),
    surfaceVariant = animateSchemeColor(target.surfaceVariant, "theme_surface_variant"),
    surfaceContainerHigh = animateSchemeColor(target.surfaceContainerHigh, "theme_surface_high"),
    outline = animateSchemeColor(target.outline, "theme_outline"),
  )

@Composable
fun FocusGuardTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  isFocusSessionActive: Boolean = false,
  isBreakActive: Boolean = false,
  content: @Composable () -> Unit,
) {
  val useDark =
    when (themeMode) {
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

  val targetScheme =
    when {
      useDark && isFocusSessionActive && isBreakActive -> BreakActiveDarkColorScheme
      useDark && isFocusSessionActive -> FocusActiveDarkColorScheme
      useDark -> FocusDarkColorScheme
      isFocusSessionActive -> FocusActiveLightColorScheme
      else -> FocusLightColorScheme
    }

  val animatedScheme = rememberAnimatedColorScheme(targetScheme)

  CompositionLocalProvider(
    LocalFocusSessionVisualMode provides
      FocusThemeSessionMode(isActive = isFocusSessionActive, isBreak = isBreakActive)
  ) {
    MaterialTheme(
      colorScheme = animatedScheme,
      typography = FocusTypography,
      shapes = FocusShapes,
      content = content,
    )
  }
}
