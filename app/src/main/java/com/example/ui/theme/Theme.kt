package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.settings.ThemeMode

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

val FocusShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun FocusGuardTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  content: @Composable () -> Unit,
) {
  val useDark =
    when (themeMode) {
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

  MaterialTheme(
    colorScheme = if (useDark) FocusDarkColorScheme else FocusLightColorScheme,
    typography = FocusTypography,
    shapes = FocusShapes,
    content = content,
  )
}
