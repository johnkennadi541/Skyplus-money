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
import com.example.core.finance.DepositCalculator
import com.example.domain.usecase.FormatMoneyUseCase

/**
 * Fixed deposit and recurring deposit calculator.
 *
 * One screen with two modes rather than two screens: they ask for the same amount, rate and tenure,
 * and differ only in whether the amount is a lump sum or a monthly instalment. The arithmetic comes
 * from [DepositCalculator], which is tested on its own, so this file is layout and nothing else.
 *
 * Nothing here is saved and nothing here is advice: it is arithmetic on numbers the user types.
 */
@Composable
fun DepositCalculatorScreen(
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var recurring by remember { mutableStateOf(false) }
  var amountText by remember { mutableStateOf("100000") }
  var rateText by remember { mutableStateOf("7.0") }
  var monthsText by remember { mutableStateOf("12") }

  BackHandler(onBack = onNavigateBack)

  val currency = "INR"
  val amountMinor = parseAmountToMinor(amountText, currency) ?: 0L
  val rate = rateText.toDoubleOrNull() ?: 0.0
  val months = monthsText.toIntOrNull()?.coerceIn(0, 600) ?: 0

  val result =
    remember(amountMinor, rate, months, recurring) {
      if (recurring) DepositCalculator.recurringDeposit(amountMinor, rate, months)
      else DepositCalculator.fixedDeposit(amountMinor, rate, months)
    }

  val formatter = remember { FormatMoneyUseCase() }
  fun money(minor: Long) =
    runCatching { formatter.format(com.example.domain.model.Money.fromMinorUnits(minor, currency)) }
      .getOrDefault("—")

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("deposit_calculator_screen")
        .verticalScroll(rememberScrollState())
        .padding(horizontal = OceanSpacing.md, vertical = OceanSpacing.sm)
        .widthIn(max = 640.dp),
    verticalArrangement = Arrangement.spacedBy(OceanSpacing.sm),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(
        onClick = onNavigateBack,
        modifier = Modifier.testTag("deposit_calculator_back_button"),
      ) {
        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
      }
      OceanSectionHeader(
        title = "FD & RD calculator",
        subtitle = "What a deposit grows to, before tax.",
        modifier = Modifier.weight(1f),
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(OceanSpacing.xxs)) {
      if (!recurring) {
        SkyplusPrimaryButton(text = "Fixed deposit", onClick = { recurring = false })
      } else {
        OutlinedButton(onClick = { recurring = false }) { Text("Fixed deposit") }
      }
      if (recurring) {
        SkyplusPrimaryButton(text = "Recurring deposit", onClick = { recurring = true })
      } else {
        OutlinedButton(onClick = { recurring = true }) { Text("Recurring deposit") }
      }
    }

    OutlinedTextField(
      value = amountText,
      onValueChange = { amountText = it },
      label = { Text(if (recurring) "Monthly instalment" else "Amount deposited") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      modifier = Modifier.fillMaxWidth().testTag("deposit_amount_field"),
    )
    OutlinedTextField(
      value = rateText,
      onValueChange = { rateText = it },
      label = { Text("Annual rate, percent") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      modifier = Modifier.fillMaxWidth().testTag("deposit_rate_field"),
    )
    OutlinedTextField(
      value = monthsText,
      onValueChange = { monthsText = it },
      label = { Text("Tenure in months") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      modifier = Modifier.fillMaxWidth().testTag("deposit_months_field"),
    )

    Spacer(modifier = Modifier.height(OceanSpacing.xs))

    OceanCard(modifier = Modifier.skyplusEnter(0)) {
      Column(verticalArrangement = Arrangement.spacedBy(OceanSpacing.xxs)) {
        Text(
          text = if (recurring) "You will have paid in" else "You deposit",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = money(result.investedMinor),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(OceanSpacing.xs))
        Text(
          text = "At maturity",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = money(result.maturityMinor),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = OceanTheme.colors.positive,
          modifier = Modifier.testTag("deposit_maturity_value"),
        )
        Spacer(modifier = Modifier.height(OceanSpacing.xs))
        Text(
          text = "Interest earned ${money(result.interestMinor)}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.testTag("deposit_interest_value"),
        )
      }
    }

    Text(
      text =
        if (recurring) {
          "Assumes monthly compounding, with each instalment earning for the months it is held. " +
            "Banks round differently, so treat this as close, not exact. Interest is taxable."
        } else {
          "Assumes quarterly compounding, which is how most Indian banks quote a fixed deposit. " +
            "Banks round differently, so treat this as close, not exact. Interest is taxable."
        },
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(OceanSpacing.lg))
  }
}
