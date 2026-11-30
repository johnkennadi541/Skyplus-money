package com.example.feature.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.core.common.parseAmountToMinor
import com.example.core.designsystem.component.SkyplusPrimaryButton
import com.example.core.designsystem.theme.OceanSpacing
import com.example.domain.model.RecurrenceFrequency
import com.example.domain.model.TransactionType

/**
 * The add form for a repeating entry.
 *
 * Kept as a dialog on purpose: a rule has six fields, and a full screen for six fields is more
 * navigation than the job deserves. Validation is deliberately light here — the repository refuses
 * a non-positive amount and a day outside 1..28, so the same rules hold whichever screen writes.
 */
@Composable
fun RecurringFormDialog(
  accounts: List<Pair<String, String>>,
  currencyCode: String,
  onDismiss: () -> Unit,
  onSave: (
    accountId: String,
    type: TransactionType,
    category: String,
    merchant: String?,
    amountMinor: Long,
    currencyCode: String,
    frequency: RecurrenceFrequency,
    dayOfMonth: Int,
  ) -> Unit,
) {
  var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.first.orEmpty()) }
  var type by remember { mutableStateOf(TransactionType.EXPENSE) }
  var amountText by remember { mutableStateOf("") }
  var category by remember { mutableStateOf("") }
  var merchant by remember { mutableStateOf("") }
  var frequency by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
  var dayText by remember { mutableStateOf("1") }

  val amountMinor = parseAmountToMinor(amountText, currencyCode) ?: 0L
  val day = dayText.toIntOrNull()?.coerceIn(1, 28) ?: 1
  val canSave = amountMinor > 0L && category.isNotBlank() && selectedAccountId.isNotBlank()

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("recurring_form_dialog"),
    title = { Text("Repeating entry") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(OceanSpacing.xs),
      ) {
        if (accounts.isEmpty()) {
          Text(
            text = "Add an account first — a repeating entry has to post into one.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Text(
            text = "Account",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(OceanSpacing.xxs)) {
            accounts.take(3).forEach { (id, name) ->
              if (id == selectedAccountId) {
                SkyplusPrimaryButton(text = name, onClick = { selectedAccountId = id })
              } else {
                OutlinedButton(onClick = { selectedAccountId = id }) { Text(name) }
              }
            }
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(OceanSpacing.xxs)) {
          if (type == TransactionType.EXPENSE) {
            SkyplusPrimaryButton(text = "Expense", onClick = { type = TransactionType.EXPENSE })
          } else {
            OutlinedButton(onClick = { type = TransactionType.EXPENSE }) { Text("Expense") }
          }
          if (type == TransactionType.INCOME) {
            SkyplusPrimaryButton(text = "Income", onClick = { type = TransactionType.INCOME })
          } else {
            OutlinedButton(onClick = { type = TransactionType.INCOME }) { Text("Income") }
          }
        }

        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it },
          label = { Text("Amount ($currencyCode)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("recurring_amount_field"),
        )
        OutlinedTextField(
          value = category,
          onValueChange = { category = it },
          label = { Text("Category, for example Housing") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("recurring_category_field"),
        )
        OutlinedTextField(
          value = merchant,
          onValueChange = { merchant = it },
          label = { Text("Paid to, for example Landlord") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("recurring_merchant_field"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(OceanSpacing.xxs)) {
          if (frequency == RecurrenceFrequency.MONTHLY) {
            SkyplusPrimaryButton(text = "Monthly", onClick = { frequency = RecurrenceFrequency.MONTHLY })
          } else {
            OutlinedButton(onClick = { frequency = RecurrenceFrequency.MONTHLY }) { Text("Monthly") }
          }
          if (frequency == RecurrenceFrequency.WEEKLY) {
            SkyplusPrimaryButton(text = "Weekly", onClick = { frequency = RecurrenceFrequency.WEEKLY })
          } else {
            OutlinedButton(onClick = { frequency = RecurrenceFrequency.WEEKLY }) { Text("Weekly") }
          }
        }

        if (frequency == RecurrenceFrequency.MONTHLY) {
          OutlinedTextField(
            value = dayText,
            onValueChange = { dayText = it },
            label = { Text("Day of the month, 1 to 28") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().testTag("recurring_day_field"),
          )
        }
        Spacer(modifier = Modifier.height(OceanSpacing.xxs))
        Text(
          text =
            "It posts on its own. If it is wrong, edit the posted entry in Transactions like any other.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 2.dp),
        )
      }
    },
    confirmButton = {
      SkyplusPrimaryButton(
        text = "Save",
        onClick = {
          onSave(
            selectedAccountId,
            type,
            category.trim(),
            merchant.trim().takeIf { it.isNotBlank() },
            amountMinor,
            currencyCode,
            frequency,
            day,
          )
        },
        modifier = Modifier.testTag("recurring_save_button"),
        enabled = canSave,
      )
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
