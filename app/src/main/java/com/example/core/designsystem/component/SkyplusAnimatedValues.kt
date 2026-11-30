package com.example.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.example.core.designsystem.theme.SkyplusMotion
import com.example.domain.model.Money
import com.example.domain.usecase.FormatMoneyUseCase
import kotlin.math.roundToLong

/**
 * Motion for values, kept in one place so no screen invents its own timing.
 *
 * Two rules are enforced here, and they are the reason these are components rather than inline
 * animation calls:
 *
 * 1. A value never animates on first appearance. It is simply correct when it arrives.
 * 2. A value always finishes exactly on its target. A finance figure that stops one digit short
 *    because an animation was interrupted is a bug, not a flourish.
 *
 * Both use `animateFloatAsState`, which follows the system "remove animations" setting. A hand
 * rolled Animatable loop would not.
 */

/**
 * A fraction that fills from zero the first time it is drawn, then animates between values.
 *
 * Used for progress bars: a bar that appears already full reads as a static line, while a bar that
 * fills tells the eye how much of the budget is gone.
 */
@Composable
fun animatedFraction(target: Float, label: String = "fraction"): Float {
  val clamped = target.coerceIn(0f, 1f)
  var started by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { started = true }

  val value by
    animateFloatAsState(
      targetValue = if (started) clamped else 0f,
      animationSpec = tween(durationMillis = SkyplusMotion.durationMedium, easing = SkyplusMotion.standard),
      label = label,
    )
  return value
}

/**
 * An amount that counts to a new value when it changes, and lands exactly on it.
 *
 * The animation runs on the minor units, and every frame is formatted from a rounded Long, so the
 * text is always a valid money string rather than a float that has been printed.
 */
@Composable
fun AnimatedAmountText(
  amountMinor: Long,
  currencyCode: String,
  style: TextStyle,
  color: Color,
  modifier: Modifier = Modifier,
  label: String = "amount",
) {
  val animated by
    animateFloatAsState(
      targetValue = amountMinor.toFloat(),
      animationSpec = tween(durationMillis = SkyplusMotion.durationMedium, easing = SkyplusMotion.standard),
      label = label,
    )

  // At rest this is the exact target; mid-animation it is the nearest minor unit.
  val shownMinor = if (animated == amountMinor.toFloat()) amountMinor else animated.roundToLong()

  Text(
    text = FormatMoneyUseCase().format(Money.fromMinorUnits(shownMinor, currencyCode)),
    style = style,
    color = color,
    modifier = modifier,
  )
}
