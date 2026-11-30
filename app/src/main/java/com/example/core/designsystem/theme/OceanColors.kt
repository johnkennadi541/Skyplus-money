package com.example.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ============================================================================================
// SKYPLUS MONEY palette — Stage 1
//
// Navy foundation, teal secondary, YELLOW accent. Gold is gone: the previous #D4AF37 gold read
// as luxury branding and is explicitly not part of this identity. The accent is #FACC15 yellow
// with a deep amber (#A16207) reserved for light-mode text and icons where pure yellow would
// fail contrast on white.
// ============================================================================================

// Brand & structural navy
val DeepOceanNavy = Color(0xFF1F1F1F)
val DeepOceanSurface = Color(0xFF262626)
val SubtleOceanBlue = Color(0xFF303030)
val SubtleOceanBlueElevated = Color(0xFF3A3A3A)
val OceanBorderBlue = Color(0xFF4A4A4A)

val DeepOceanBlue = Color(0xFF174EA6)
val OceanPrimaryLightMode = Color(0xFF1A73E8)
val OceanPrimaryDarkMode = Color(0xFF8AB4F8)

val OceanTeal = Color(0xFF1967D2)
val OceanTealBright = Color(0xFF8AB4F8)

// Accent — yellow. No gold anywhere in the system.
val SkyplusYellow = Color(0xFFF9AB00)
val SkyplusYellowBright = Color(0xFFFDD663)
val SkyplusYellowDeep = Color(0xFF8F5000)
val SkyplusYellowContainerLight = Color(0xFFFEF7E0)
val SkyplusYellowContainerDark = Color(0xFF3E2E00)
val SkyplusOnYellow = Color(0xFF202124)

/** @deprecated Gold is not part of the SKYPLUS identity. Use [SkyplusYellow]. */
@Deprecated("Gold is not part of the SKYPLUS identity. Use SkyplusYellow.")
val OceanGold = SkyplusYellow

/** @deprecated Gold is not part of the SKYPLUS identity. Use [SkyplusYellowBright]. */
@Deprecated("Gold is not part of the SKYPLUS identity. Use SkyplusYellowBright.")
val OceanGoldBright = SkyplusYellowBright

/** @deprecated Gold is not part of the SKYPLUS identity. Use [SkyplusYellowDeep]. */
@Deprecated("Gold is not part of the SKYPLUS identity. Use SkyplusYellowDeep.")
val OceanGoldDeep = SkyplusYellowDeep

// Light theme surfaces
val OceanMistBackground = Color(0xFFF8F9FA)
val OceanMistSurface = Color(0xFFFFFFFF)
val OceanMistCardSubtle = Color(0xFFFFFFFF)
val OceanMistBorder = Color(0xFFDADCE0)
val OceanTextDark = Color(0xFF202124)
val OceanTextMutedLight = Color(0xFF5F6368)

// Dark theme text
val OceanTextLight = Color(0xFFE8EAED)
val OceanTextMutedDark = Color(0xFF9AA0A6)

// Semantic status colours
val OceanPositive = Color(0xFF81C995)
val OceanPositiveContainerDark = Color(0xFF1E3A22)
val OceanPositiveContainerLight = Color(0xFFE6F4EA)

val OceanWarning = Color(0xFFFDD663)
val OceanWarningContainerDark = Color(0xFF3E2E00)
val OceanWarningContainerLight = Color(0xFFFEF7E0)

val OceanNegative = Color(0xFFF28B82)
val OceanNegativeContainerDark = Color(0xFF3C1F1E)
val OceanNegativeContainerLight = Color(0xFFFCE8E6)

val OceanInfo = Color(0xFF8AB4F8)
val OceanInfoContainerDark = Color(0xFF1A2B45)
val OceanInfoContainerLight = Color(0xFFE8F0FE)

@Immutable
data class OceanExtendedColors(
  val cardSubtle: Color,
  val cardBorder: Color,
  /** Yellow accent. Replaces the old `gold`. */
  val accent: Color,
  val onAccent: Color,
  val accentContainer: Color,
  val onAccentContainer: Color,
  val positive: Color,
  val positiveContainer: Color,
  val warning: Color,
  val warningContainer: Color,
  val negative: Color,
  val negativeContainer: Color,
  val info: Color,
  val infoContainer: Color,
  val heroGradientStart: Color,
  val heroGradientEnd: Color,
  val isDark: Boolean,
) {
  /** @deprecated Use [accent]. Kept so screens written before Stage 1 keep compiling. */
  @Deprecated("Use accent")
  val gold: Color
    get() = accent

  /** @deprecated Use [onAccent]. Kept so screens written before Stage 1 keep compiling. */
  @Deprecated("Use onAccent")
  val onGold: Color
    get() = onAccent
}

/** Ordered palette for multi-series charts. Readable in both themes, no gold. */
@Immutable
data class SkyplusChartPalette(
  val series: List<Color>,
  val gridLine: Color,
  val axisLabel: Color,
  val positive: Color,
  val negative: Color,
)

val DarkSkyplusChartPalette =
  SkyplusChartPalette(
    series =
      listOf(
        SkyplusYellow,
        OceanTealBright,
        Color(0xFF8AB4F8),
        Color(0xFFC58AF9),
        Color(0xFFF28B82),
      ),
    gridLine = Color(0xFF4A4A4A).copy(alpha = 0.55f),
    axisLabel = OceanTextMutedDark,
    positive = OceanPositive,
    negative = OceanNegative,
  )

val LightSkyplusChartPalette =
  SkyplusChartPalette(
    series =
      listOf(
        SkyplusYellowDeep,
        OceanTeal,
        Color(0xFF1A73E8),
        Color(0xFF188038),
        Color(0xFF8430CE),
      ),
    gridLine = Color(0xFFDADCE0),
    axisLabel = OceanTextMutedLight,
    positive = Color(0xFF0D652D),
    negative = Color(0xFFC5221F),
  )

val DarkOceanExtendedColors =
  OceanExtendedColors(
    cardSubtle = SubtleOceanBlue,
    cardBorder = OceanBorderBlue,
    accent = SkyplusYellowBright,
    onAccent = SkyplusOnYellow,
    accentContainer = SkyplusYellowContainerDark,
    onAccentContainer = SkyplusYellowBright,
    positive = OceanPositive,
    positiveContainer = OceanPositiveContainerDark,
    warning = OceanWarning,
    warningContainer = OceanWarningContainerDark,
    negative = Color(0xFFF28B82),
    negativeContainer = OceanNegativeContainerDark,
    info = OceanInfo,
    infoContainer = OceanInfoContainerDark,
    heroGradientStart = Color(0x262626),
    heroGradientEnd = Color(0x262626),
    isDark = true,
  )

val LightOceanExtendedColors =
  OceanExtendedColors(
    cardSubtle = OceanMistCardSubtle,
    cardBorder = OceanMistBorder,
    accent = SkyplusYellowDeep,
    onAccent = Color.White,
    accentContainer = SkyplusYellowContainerLight,
    onAccentContainer = Color(0x3C2F00),
    positive = Color(0xFF0D652D),
    positiveContainer = OceanPositiveContainerLight,
    warning = Color(0xFF8F5000),
    warningContainer = OceanWarningContainerLight,
    negative = Color(0xFFC5221F),
    negativeContainer = OceanNegativeContainerLight,
    info = Color(0xFF1967D2),
    infoContainer = OceanInfoContainerLight,
    heroGradientStart = Color(0xFFFFFFFF),
    heroGradientEnd = Color(0xFFFFFFFF),
    isDark = false,
  )

val LocalOceanColors = staticCompositionLocalOf { DarkOceanExtendedColors }

val LocalSkyplusChartPalette = staticCompositionLocalOf { DarkSkyplusChartPalette }
