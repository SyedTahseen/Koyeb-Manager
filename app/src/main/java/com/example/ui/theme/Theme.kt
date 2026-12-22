package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class StatusColors(
  val healthy: Color,
  val healthyContainer: Color,
  val warning: Color,
  val warningContainer: Color,
  val error: Color,
  val errorContainer: Color,
  val info: Color,
  val infoContainer: Color,
  val border: Color,
  val isDark: Boolean,
)

private val DarkStatusColors =
  StatusColors(
    healthy = MintEmerald,
    healthyContainer = MintEmeraldDim,
    warning = AmberWarn,
    warningContainer = AmberWarnDim,
    error = CoralError,
    errorContainer = CoralErrorDim,
    info = SkyCyan,
    infoContainer = SkyCyanDim,
    border = ObsidianOutline,
    isDark = true,
  )

private val LightStatusColors =
  StatusColors(
    healthy = DeepEmerald,
    healthyContainer = DeepEmeraldContainer,
    warning = DeepAmber,
    warningContainer = Color(0xFFFEF3C7),
    error = DeepCoral,
    errorContainer = Color(0xFFFFE4E6),
    info = DeepSky,
    infoContainer = DeepSkyContainer,
    border = PaperOutline,
    isDark = false,
  )

val LocalStatusColors = staticCompositionLocalOf { DarkStatusColors }

private val DarkColorScheme =
  darkColorScheme(
    primary = VioletPrimary,
    onPrimary = OnVioletPrimary,
    primaryContainer = VioletPrimaryDim,
    onPrimaryContainer = SlateTextPrimary,
    secondary = SlateTextSecondary,
    onSecondary = OnVioletPrimary,
    secondaryContainer = ObsidianSurfaceHigh,
    onSecondaryContainer = SlateTextSecondary,
    tertiary = SkyCyan,
    tertiaryContainer = SkyCyanDim,
    onTertiaryContainer = SkyCyan,
    background = ObsidianBg,
    onBackground = SlateTextPrimary,
    surface = ObsidianSurface,
    onSurface = SlateTextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = SlateTextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceVariant,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2A2A2F),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = CoralError,
    errorContainer = CoralErrorDim,
    onError = Color(0xFF1A0A0A),
    onErrorContainer = Color(0xFFFCA5A5),
  )

private val LightColorScheme =
  lightColorScheme(
    primary = InkTextPrimary,
    onPrimary = Color.White,
    primaryContainer = PaperSurfaceHigh,
    onPrimaryContainer = InkTextPrimary,
    secondary = InkTextSecondary,
    onSecondary = Color.White,
    secondaryContainer = PaperSurfaceVariant,
    onSecondaryContainer = InkTextSecondary,
    tertiary = DeepSky,
    tertiaryContainer = DeepSkyContainer,
    onTertiaryContainer = OnDeepSkyContainer,
    background = PaperBg,
    onBackground = InkTextPrimary,
    surface = PaperSurface,
    onSurface = InkTextPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkTextSecondary,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperBg,
    surfaceContainer = PaperSurfaceVariant,
    surfaceContainerHigh = PaperSurfaceHigh,
    surfaceContainerHighest = Color(0xFFDDDDE2),
    outline = PaperOutline,
    outlineVariant = Color(0xFFEFEFF1),
    error = DeepCoral,
    errorContainer = Color(0xFFFEE2E2),
    onError = Color.White,
    onErrorContainer = Color(0xFF7F1D1D),
  )

private val KoyebShapes =
  Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
  )

@Composable
fun KoyebDeckTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

  CompositionLocalProvider(LocalStatusColors provides statusColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = KoyebTypography,
      shapes = KoyebShapes,
      content = content,
    )
  }
}

object KoyebThemeExtras {
  val status: StatusColors
    @Composable get() = LocalStatusColors.current
}
