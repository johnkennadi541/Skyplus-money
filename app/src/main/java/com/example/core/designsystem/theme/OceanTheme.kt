package com.example.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.example.domain.model.ThemePreference

private val DarkOceanColorScheme =
  darkColorScheme(
    primary = OceanPrimaryDarkMode,
    onPrimary = DeepOceanNavy,
    primaryContainer = DeepOceanBlue,
    onPrimaryContainer = OceanTextLight,
    secondary = OceanTealBright,
    onSecondary = DeepOceanNavy,
    secondaryContainer = Color(0xFF174EA6),
    onSecondaryContainer = Color(0xFFD3E3FD),
    // tertiary carries the yellow accent
    tertiary = SkyplusYellowBright,
    onTertiary = SkyplusOnYellow,
    tertiaryContainer = SkyplusYellowContainerDark,
    onTertiaryContainer = SkyplusYellowBright,
    background = DeepOceanNavy,
    onBackground = OceanTextLight,
    surface = DeepOceanSurface,
    onSurface = OceanTextLight,
    surfaceVariant = SubtleOceanBlue,
    onSurfaceVariant = OceanTextMutedDark,
    surfaceContainerLow = DeepOceanSurface,
    surfaceContainer = SubtleOceanBlue,
    surfaceContainerHigh = SubtleOceanBlueElevated,
    outline = OceanBorderBlue,
    outlineVariant = Color(0xFF3A3A3A),
    error = OceanNegative,
    onError = Color.White,
  )

private val LightOceanColorScheme =
  lightColorScheme(
    primary = OceanPrimaryLightMode,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF0B2E6F),
    secondary = OceanTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E3FD),
    onSecondaryContainer = Color(0xFF0B2E6F),
    // deep amber keeps yellow readable on white surfaces
    tertiary = SkyplusYellowDeep,
    onTertiary = Color.White,
    tertiaryContainer = SkyplusYellowContainerLight,
    onTertiaryContainer = Color(0xFF3C2F00),
    background = OceanMistBackground,
    onBackground = OceanTextDark,
    surface = OceanMistSurface,
    onSurface = OceanTextDark,
    surfaceVariant = OceanMistCardSubtle,
    onSurfaceVariant = OceanTextMutedLight,
    surfaceContainerLow = OceanMistSurface,
    surfaceContainer = OceanMistCardSubtle,
    surfaceContainerHigh = Color(0xFFE8EAED),
    outline = OceanMistBorder,
    outlineVariant = Color(0xFFE8EAED),
    error = Color(0xFFC5221F),
    onError = Color.White,
  )

object OceanTheme {
  val colors: OceanExtendedColors
    @Composable @ReadOnlyComposable get() = LocalOceanColors.current

  val chartPalette: SkyplusChartPalette
    @Composable @ReadOnlyComposable get() = LocalSkyplusChartPalette.current
}

@Composable
fun SkyplusOceanTheme(
  themePreference: ThemePreference = ThemePreference.DARK,
  content: @Composable () -> Unit,
) {
  val useDarkTheme =
    when (themePreference) {
      ThemePreference.DARK -> true
      ThemePreference.LIGHT -> false
      ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

  val colorScheme = if (useDarkTheme) DarkOceanColorScheme else LightOceanColorScheme
  val extendedColors = if (useDarkTheme) DarkOceanExtendedColors else LightOceanExtendedColors
  val chartPalette = if (useDarkTheme) DarkSkyplusChartPalette else LightSkyplusChartPalette

  // A theme switch is a change of state, not a blink. 420ms is long enough to read as a change and
  // short enough that nobody waits for it. Crossfade follows the system "remove animations" setting.
  Crossfade(
    targetState = useDarkTheme,
    animationSpec = tween(durationMillis = SkyplusMotion.durationLong, easing = SkyplusMotion.standard),
    label = "theme_crossfade",
  ) { _ ->
    CompositionLocalProvider(
      LocalOceanColors provides extendedColors,
      LocalSkyplusChartPalette provides chartPalette,
    ) {
      MaterialTheme(
        colorScheme = colorScheme,
        typography = OceanTypography,
        shapes = OceanShapes,
        content = content,
      )
    }
  }
}
