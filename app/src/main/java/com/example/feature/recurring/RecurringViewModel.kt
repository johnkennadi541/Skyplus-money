package com.example.feature.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.recurring.RecurringSchedule
import com.example.domain.model.AuthSessionState
import com.example.domain.model.FinancialAccount
import com.example.domain.model.RecurrenceFrequency
import com.example.domain.model.RecurringTransaction
import com.example.domain.model.TransactionType
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.FinancialAccountRepository
import com.example.domain.repository.RecurringTransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecurringUiState(
  val isLoading: Boolean = true,
  val rules: List<RecurringTransaction> = emptyList(),
  val accounts: List<FinancialAccount> = emptyList(),
  val message: String? = null,
  val isErrorMessage: Boolean = false,
) {
  val isEmpty: Boolean
    get() = !isLoading && rules.isEmpty()
}

/**
 * State and actions for the recurring transactions screen.
 *
 * The screen never builds a rule by hand: [createRule] takes the fields the user typed and does the
 * date arithmetic here, so the same code decides the first due date for every caller.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RecurringViewModel
@Inject
constructor(
  private val authRepository: AuthRepository,
  private val recurringRepository: RecurringTransactionRepository,
  private val accountRepository: FinancialAccountRepository,
) : ViewModel() {

  private val feedback = MutableStateFlow<Pair<String, Boolean>?>(null)
  private val currentUid = MutableStateFlow<String?>(null)

  private val userId =
    authRepository.observeAuthSession()
      .mapNotNull { session -> (session as? AuthSessionState.Authenticated)?.user?.uid }
      .onEach { uid -> currentUid.value = uid }

  val uiState: StateFlow<RecurringUiState> =
    userId
      .flatMapLatest { uid ->
        combine(
          recurringRepository.observeRules(uid),
          accountRepository.getAccounts(uid),
          feedback,
        ) { rules, accounts, message ->
          RecurringUiState(
            isLoading = false,
            rules = rules,
            accounts = accounts,
            message = message?.first,
            isErrorMessage = message?.second ?: false,
          )
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecurringUiState())

  /**
   * Creates a rule and computes its first due date from the frequency.
   *
   * The first due date is the next occurrence after now, so a rule added today for the 5th starts
   * on the 5th of the coming month rather than posting immediately.
   */
  fun createRule(
    accountId: String,
    type: TransactionType,
    category: String,
    merchantOrPayee: String?,
    amountMinor: Long,
    currencyCode: String,
    frequency: RecurrenceFrequency,
    dayOfMonth: Int,
    notes: String? = null,
  ) {
    val uid = userIdValue() ?: return
    if (accountId.isBlank()) {
      feedback.value = "Choose an account" to true
      return
    }
    if (amountMinor <= 0L) {
      feedback.value = "Enter an amount greater than zero" to true
      return
    }

    val now = System.currentTimeMillis()
    val zone = TimeZone.getDefault()
    val calendar = Calendar.getInstance(zone).apply { timeInMillis = now }
    val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
    val nextDue =
      RecurringSchedule.nextOccurrence(
        fromMillis = now,
        frequency = frequency.name,
        dayOfMonth = dayOfMonth,
        dayOfWeek = dayOfWeek,
        zone = zone,
      )

    val rule =
      RecurringTransaction(
        id = UUID.randomUUID().toString(),
        userId = uid,
        accountId = accountId,
        type = type,
        category = category,
        merchantOrPayee = merchantOrPayee?.takeIf { it.isNotBlank() },
        amountMinor = amountMinor,
        currencyCode = currencyCode,
        notes = notes?.takeIf { it.isNotBlank() },
        frequency = frequency,
        dayOfMonth = dayOfMonth.coerceIn(1, 28),
        dayOfWeek = dayOfWeek,
        nextDueMillis = nextDue,
        isActive = true,
        createdAt = now,
        updatedAt = now,
      )

    viewModelScope.launch {
      recurringRepository
        .createRule(uid, rule)
        .onSuccess { feedback.value = "Repeating entry saved" to false }
        .onFailure { feedback.value = (it.message ?: "Could not save the entry") to true }
    }
  }

  fun toggleActive(rule: RecurringTransaction) {
    val uid = userIdValue() ?: return
    viewModelScope.launch { recurringRepository.setActive(uid, rule.id, !rule.isActive) }
  }

  fun deleteRule(rule: RecurringTransaction) {
    val uid = userIdValue() ?: return
    viewModelScope.launch {
      recurringRepository
        .deleteRule(uid, rule.id)
        .onSuccess { feedback.value = "Repeating entry removed" to false }
        .onFailure { feedback.value = (it.message ?: "Could not remove the entry") to true }
    }
  }

  fun dismissMessage() {
    feedback.value = null
  }

  private fun userIdValue(): String? =
    currentUid.value
      ?: run {
        feedback.value = "Sign in to manage repeating entries" to true
        null
      }
}
