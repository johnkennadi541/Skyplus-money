package com.example.feature.calculators

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.common.parseAmountToMinor
import com.example.core.designsystem.component.OceanCard
import com.example.core.designsystem.component.OceanSectionHeader
import com.example.core.designsystem.component.SkyplusPrimaryButton
import com.example.core.designsystem.motion.skyplusEnter
import com.example.core.designsystem.theme.OceanSpacing
import com.example.core.designsystem.theme.OceanTheme
import com.example.core.finance.SipCalculator
import com.example.domain.model.Money
import com.example.domain.usecase.FormatMoneyUseCase

/**
 * SIP Calculator.
 *
 * Two questions, because people arrive with one of them: "what will my monthly investment become?"
 * and "how much must I invest to reach a target?". The arithmetic is [SipCalculator], which is
 * tested separately.
 *
 * The return rate is an assumption the user types. The screen says so, in a sentence, and it does
 * not disappear when the number looks good — a projection at a fixed rate is a scenario, and an app
 * that implies certainty about the market is lying to the person reading it.
 */
@Composable
fun SipCalculatorScreen(
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var byTarget by remember { mutableStateOf(false) }
  var monthlyText by remember { mutableStateOf("5000") }
  var targetText by remember { mutableStateOf("1000000") }
  var rateText by remember { mutableStateOf("12.0") }
  var monthsText by remember { mutableStateOf("60") }

  BackHandler(onBack = onNavigateBack)

  val currency = "INR"
  val rate = rateText.toDoubleOrNull() ?: 0.0
  val months = monthsText.toIntOrNull()?.coerceIn(0, 720) ?: 0
  val monthlyMinor = parseAmountToMinor(monthlyText, currency) ?: 0L
  val targetMinor = parseAmountToMinor(targetText, currency) ?: 0L

  val projection =
    remember(monthlyMinor, rate, months) { SipCalculator.project(monthlyMinor, rate, months) }
  val requiredMonthly =
    remember(targetMinor, rate, months) {
      if (months <= 0) 0L else SipCalculator.monthlyForTarget(targetMinor, rate, months)
    }

  val formatter = remember { FormatMoneyUseCase() }
  fun money(minor: Long) =
    runCatching { formatter.format(Money.fromMinorUnits(minor, currency)) }.getOrDefault("—")

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("sip_calculator_screen")
        .verticalScroll(rememberScrollState())
        .padding(horizontal = OceanSpacing.md, vertical = OceanSpacing.sm)
        .widthIn(max = 640.dp),
    verticalArrangement = Arrangement.spacedBy(OceanSpacing.sm),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(
        onClick = onNavigateBack,
        modifier = Modifier.testTag("sip_calculator_back_button"),
      ) {
        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
      }
      OceanSectionHeader(
        title = "SIP Calculator",
        subtitle = "What a monthly investment could become.",
        modifier = Modifier.weight(1f),
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(OceanSpacing.xxs)) {
      if (!byTarget) {
        SkyplusPrimaryButton(text = "Monthly to total", onClick = { byTarget = false })
      } else {
        OutlinedButton(onClick = { byTarget = false }) { Text("Monthly to total") }
      }
      if (byTarget) {
        SkyplusPrimaryButton(text = "Target to monthly", onClick = { byTarget = true })
      } else {
        OutlinedButton(onClick = { byTarget = true }) { Text("Target to monthly") }
      }
    }

    if (byTarget) {
      OutlinedTextField(
        value = targetText,
        onValueChange = { targetText = it },
        label = { Text("Amount you want") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag("sip_target_field"),
      )
    } else {
      OutlinedTextField(
        value = monthlyText,
        onValueChange = { monthlyText = it },
        label = { Text("Monthly investment") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag("sip_monthly_field"),
      )
    }

    OutlinedTextField(
      value = rateText,
      onValueChange = { rateText = it },
      label = { Text("Assumed annual return, percent") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      modifier = Modifier.fillMaxWidth().testTag("sip_rate_field"),
    )
    OutlinedTextField(
      value = monthsText,
      onValueChange = { monthsText = it },
      label = { Text("How many months") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      modifier = Modifier.fillMaxWidth().testTag("sip_months_field"),
    )

    Spacer(modifier = Modifier.height(OceanSpacing.xs))

    OceanCard(modifier = Modifier.skyplusEnter(0)) {
      Column(verticalArrangement = Arrangement.spacedBy(OceanSpacing.xxs)) {
        if (byTarget) {
          Text(
            text = "Invest this much every month",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = money(requiredMonthly),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = OceanTheme.colors.positive,
            modifier = Modifier.testTag("sip_required_monthly_value"),
          )
          Spacer(modifier = Modifier.height(OceanSpacing.xs))
          Text(
            text = "That is ${money(requiredMonthly * months.toLong())} of your own money.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        } else {
          Text(
            text = "You invest",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = money(projection.investedMinor),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(OceanSpacing.xs))
          Text(
            text = "Could become",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = money(projection.futureValueMinor),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = OceanTheme.colors.positive,
            modifier = Modifier.testTag("sip_future_value"),
          )
          Spacer(modifier = Modifier.height(OceanSpacing.xs))
          Text(
            text = "Gain ${money(projection.gainMinor)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("sip_gain_value"),
          )
        }
      }
    }

    Text(
      text =
        "This is a scenario, not a forecast. It assumes the same return every month for the whole " +
          "period, with each instalment invested at the start of its month. Real returns do not " +
          "arrive evenly, and a bad decade is still possible. Returns are also taxable.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(OceanSpacing.lg))
  }
}
