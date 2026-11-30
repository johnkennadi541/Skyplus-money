package com.example.feature.recurring

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.component.OceanCard
import com.example.core.designsystem.motion.skyplusEnter
import androidx.compose.foundation.lazy.itemsIndexed
import com.example.core.designsystem.component.OceanSectionHeader
import com.example.core.designsystem.component.OceanStatusBadge
import com.example.core.designsystem.component.BadgeTone
import com.example.core.designsystem.component.SkyplusEmptyState
import com.example.core.designsystem.component.SkyplusInlineMessage
import com.example.core.designsystem.component.SkyplusMessageTone
import com.example.core.designsystem.component.SkyplusPrimaryButton
import com.example.core.designsystem.component.SkyplusSkeletonCard
import com.example.core.designsystem.theme.OceanSpacing
import com.example.core.designsystem.theme.OceanTheme
import com.example.domain.model.RecurrenceFrequency
import com.example.domain.model.RecurringTransaction
import com.example.domain.model.TransactionType
import com.example.domain.usecase.FormatMoneyUseCase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Repeating entries: rent, salary, subscriptions.
 *
 * The screen only collects and edits rules. The posting is done by the worker, and a posted entry
 * appears in Transactions as a normal entry that can be corrected like any other — which is why
 * this screen shows "next due" rather than pretending to be the ledger.
 */
@Composable
fun RecurringScreen(
  viewModel: RecurringViewModel,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  var showForm by remember { mutableStateOf(false) }
  BackHandler(onBack = onNavigateBack)

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("recurring_screen")
        .padding(horizontal = OceanSpacing.md, vertical = OceanSpacing.sm)
        .widthIn(max = 720.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(OceanSpacing.xs),
    ) {
      IconButton(
        onClick = onNavigateBack,
        modifier = Modifier.testTag("recurring_back_button"),
      ) {
        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
      }
      OceanSectionHeader(
        title = "Repeating entries",
        subtitle = "These post themselves on the day they are due.",
        modifier = Modifier.weight(1f),
      )
    }

    state.message?.let { message ->
      SkyplusInlineMessage(
        text = message,
        tone = if (state.isErrorMessage) SkyplusMessageTone.ERROR else SkyplusMessageTone.SUCCESS,
        action = {
          SkyplusPrimaryButton(text = "Dismiss", onClick = viewModel::dismissMessage)
        },
      )
      Spacer(modifier = Modifier.height(OceanSpacing.sm))
    }

    when {
      state.isLoading -> {
        SkyplusSkeletonCard()
        SkyplusSkeletonCard()
      }
      state.isEmpty -> {
        SkyplusEmptyState(
          title = "No repeating entries",
          message =
            "Add rent, salary or a subscription once and it will post itself every month or week.",
          icon = Icons.Rounded.EventRepeat,
          action = {
            SkyplusPrimaryButton(
              text = "Add a repeating entry",
              onClick = { showForm = true },
              modifier = Modifier.testTag("recurring_empty_add_button"),
            )
          },
        )
      }
      else -> {
        LazyColumn(
          modifier = Modifier.fillMaxSize().testTag("recurring_list"),
          verticalArrangement = Arrangement.spacedBy(OceanSpacing.xs),
        ) {
          itemsIndexed(state.rules, key = { _, rule -> rule.id }) { index, rule ->
            RecurringRuleCard(
              rule = rule,
              onToggle = { viewModel.toggleActive(rule) },
              onDelete = { viewModel.deleteRule(rule) },
              modifier = Modifier.skyplusEnter(index),
            )
          }
          item {
            Spacer(modifier = Modifier.height(OceanSpacing.sm))
            SkyplusPrimaryButton(
              text = "Add a repeating entry",
              onClick = { showForm = true },
              modifier = Modifier.testTag("recurring_add_button"),
            )
            Spacer(modifier = Modifier.height(OceanSpacing.lg))
          }
        }
      }
    }
  }

  if (showForm) {
    RecurringFormDialog(
      accounts = state.accounts.map { it.id to it.name },
      currencyCode = state.accounts.firstOrNull()?.currencyCode ?: "INR",
      onDismiss = { showForm = false },
      onSave = { accountId, type, category, merchant, amountMinor, currency, frequency, day ->
        viewModel.createRule(
          accountId = accountId,
          type = type,
          category = category,
          merchantOrPayee = merchant,
          amountMinor = amountMinor,
          currencyCode = currency,
          frequency = frequency,
          dayOfMonth = day,
        )
        showForm = false
      },
    )
  }
}

@Composable
private fun RecurringRuleCard(
  rule: RecurringTransaction,
  onToggle: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val dateFormatter = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }
  val amount = FormatMoneyUseCase().format(rule.money)
  val schedule =
    when (rule.frequency) {
      RecurrenceFrequency.MONTHLY -> "Every month on the ${rule.dayOfMonth}"
      RecurrenceFrequency.WEEKLY -> "Every week"
    }

  OceanCard(modifier = modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = rule.merchantOrPayee ?: rule.category,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "$schedule · next ${dateFormatter.format(Date(rule.nextDueMillis))}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(OceanSpacing.xxs))
        OceanStatusBadge(
          text = if (rule.isActive) "Active" else "Paused",
          tone = if (rule.isActive) BadgeTone.POSITIVE else BadgeTone.WARNING,
        )
      }
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = amount,
          style = MaterialTheme.typography.titleMedium,
          color =
            if (rule.type == TransactionType.INCOME) OceanTheme.colors.positive
            else MaterialTheme.colorScheme.onSurface,
        )
        Row {
          IconButton(
            onClick = onToggle,
            modifier = Modifier.testTag("recurring_toggle_${rule.id}"),
          ) {
            Icon(
              imageVector = if (rule.isActive) Icons.Rounded.PauseCircle else Icons.Rounded.PlayCircle,
              contentDescription = if (rule.isActive) "Pause" else "Resume",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("recurring_delete_${rule.id}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Delete,
              contentDescription = "Delete",
              tint = OceanTheme.colors.negative,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}
