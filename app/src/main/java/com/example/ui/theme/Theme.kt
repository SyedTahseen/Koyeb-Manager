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
    onPrimaryContainer = VioletPrimary,
    secondary = MintEmerald,
    onSecondary = OnMintEmerald,
    secondaryContainer = MintEmeraldDim,
    onSecondaryContainer = MintEmerald,
    tertiary = VioletAccent,
    tertiaryContainer = VioletDim,
    onTertiaryContainer = VioletAccent,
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
    surfaceContainerHighest = Color(0xFF273248),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = CoralError,
    errorContainer = CoralErrorDim,
    onError = Color.White,
    onErrorContainer = Color(0xFFFDA4AF),
  )

private val LightColorScheme =
  lightColorScheme(
    primary = Color(0xFF6D5BD0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E1FF),
    onPrimaryContainer = Color(0xFF2A1F6B),
    secondary = DeepEmerald,
    onSecondary = Color.White,
    secondaryContainer = DeepEmeraldContainer,
    onSecondaryContainer = OnDeepEmeraldContainer,
    tertiary = Color(0xFF4F46E5),
    tertiaryContainer = Color(0xFFE0E7FF),
    onTertiaryContainer = Color(0xFF312E81),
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
    surfaceContainerHighest = Color(0xFFD5DFEE),
    outline = PaperOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = DeepCoral,
    errorContainer = Color(0xFFFFE4E6),
    onError = Color.White,
    onErrorContainer = Color(0xFF9F1239),
  )

private val KoyebShapes =
  Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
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
