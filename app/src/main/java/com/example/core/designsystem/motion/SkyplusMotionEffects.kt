package com.example.core.designsystem.motion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import com.example.core.designsystem.theme.SkyplusMotion

/**
 * Motion foundation for Stage 1.
 *
 * Three rules keep this app calm: nothing moves longer than 420ms, nothing loops except the
 * skeleton pulse, and every animation has a static fallback when the system disables animations.
 */

/**
 * Press feedback for a tappable card or tile: a 2% shrink, nothing more. Pass the same
 * [interactionSource] the `clickable` modifier uses, otherwise the pressed state never changes.
 */
fun Modifier.skyplusPressScale(
  interactionSource: MutableInteractionSource,
  pressedScale: Float = 0.98f,
): Modifier = composed {
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (pressed) pressedScale else 1f,
      animationSpec = SkyplusMotion.standardSpec(SkyplusMotion.durationShort),
      label = "pressScale",
    )
  this.graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}

/** Fade plus a short upward slide, used when a list or a card first appears. */
@Composable
fun SkyplusFadeSlideIn(
  visible: Boolean,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  AnimatedVisibility(
    visible = visible,
    modifier = modifier,
    enter =
      fadeIn(animationSpec = SkyplusMotion.standardSpec(SkyplusMotion.durationMedium)) +
        slideInVertically(
          animationSpec = SkyplusMotion.emphasizedSpec(SkyplusMotion.durationMedium),
          initialOffsetY = { fullHeight -> fullHeight / 12 },
        ),
    exit =
      fadeOut(animationSpec = SkyplusMotion.standardSpec(SkyplusMotion.durationShort)) +
        slideOutVertically(
          animationSpec = SkyplusMotion.standardSpec(SkyplusMotion.durationShort),
          targetOffsetY = { fullHeight -> -fullHeight / 12 },
        ),
  ) {
    content()
  }
}

/**
 * Fades and lifts an item into place once, when it first composes.
 *
 * Used by every list in the app so that a screen arriving does not read as a flash of content.
 * The stagger is capped at the first six rows on purpose: staggering a long list makes the bottom
 * of the screen arrive visibly later than the top, which looks like jank rather than motion.
 *
 * Honours the system "remove animations" setting, because animateFloatAsState does.
 */
@Composable
fun Modifier.skyplusEnter(index: Int = 0): Modifier {
  var entered by remember { mutableStateOf(false) }
  val fraction by
    animateFloatAsState(
      targetValue = if (entered) 1f else 0f,
      animationSpec =
        tween(
          durationMillis = SkyplusMotion.durationMedium,
          delayMillis = index.coerceIn(0, 5) * 40,
          easing = SkyplusMotion.standard,
        ),
      label = "enter_$index",
    )
  LaunchedEffect(Unit) { entered = true }
  return this.graphicsLayer {
    alpha = fraction
    translationY = (1f - fraction) * 16f
  }
}
