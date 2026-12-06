package com.example.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val OceanShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

object OceanSpacing {
  val xxs = 4.dp
  val xs = 8.dp
  val sm = 12.dp
  val md = 16.dp
  val lg = 24.dp
  val xl = 32.dp
  val xxl = 48.dp

  /** Horizontal gutter used by every screen so content lines up across the app. */
  val screenHorizontal = 24.dp

  /** Inside a card. Larger than the gap between cards, so a card reads as one object. */
  val cardPadding = 20.dp

  /** Between cards in a list. Deliberately smaller than the padding inside them. */
  val cardGap = 12.dp
}
