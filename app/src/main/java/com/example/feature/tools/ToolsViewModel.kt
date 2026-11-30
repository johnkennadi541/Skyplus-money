package com.example.feature.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AuthSessionState
import com.example.domain.model.LoanStatus
import com.example.domain.model.Money
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.BudgetRepository
import com.example.domain.repository.FinancialAccountRepository
import com.example.domain.repository.LoanRepository
import com.example.domain.repository.RecurringTransactionRepository
import com.example.domain.usecase.FormatMoneyUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn

/**
 * The one-line state shown under each row in Tools.
 *
 * A hub that lists links is a menu. A hub that says "3 accounts · ₹2,48,650" is a product: it tells
 * the user something before they tap. Every field is a pre-formatted string on purpose — formatting
 * money belongs in one place, and a composable that receives a number will eventually format it
 * differently.
 */
data class ToolsSummary(
  val accountsLine: String? = null,
  val budgetsLine: String? = null,
  val recurringLine: String? = null,
  val loansLine: String? = null,
  val categoriesLine: String? = null,
)

/**
 * Builds [ToolsSummary] from repositories the app already has.
 *
 * Read-only: it observes and formats, and never writes. Signed out, every line is null and the rows
 * render without a subtitle rather than showing a zero that looks like data.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ToolsViewModel
@Inject
constructor(
  authRepository: AuthRepository,
  accountRepository: FinancialAccountRepository,
  budgetRepository: BudgetRepository,
  loanRepository: LoanRepository,
  recurringRepository: RecurringTransactionRepository,
) : ViewModel() {

  private val formatter = FormatMoneyUseCase()

  private val uid =
    authRepository.observeAuthSession().mapNotNull { session ->
      (session as? AuthSessionState.Authenticated)?.user?.uid
    }

  val summary: StateFlow<ToolsSummary> =
    uid
      .flatMapLatest { userId ->
        combine(
          accountRepository.getAccounts(userId),
          budgetRepository.getBudgets(userId),
          loanRepository.getLoans(userId),
          recurringRepository.observeRules(userId),
        ) { accounts, budgets, loans, rules ->
          val now = System.currentTimeMillis()
          val currency = accounts.firstOrNull()?.currencyCode ?: "INR"
          val activeAccounts = accounts.filter { it.isActive }
          val totalMinor = activeAccounts.sumOf { it.currentBalanceMinor }
          val activeLoans = loans.filter { it.status == LoanStatus.ACTIVE }
          val outstandingMinor = activeLoans.sumOf { it.outstandingPrincipalMinor }
          // A budget is active when its window covers today; "isActive" does not exist on Budget.
          val activeBudgets = budgets.count { it.startDate <= now && it.endDate >= now }
          val activeRules = rules.count { it.isActive }

          ToolsSummary(
            accountsLine =
              when {
                accounts.isEmpty() -> "Add your first account"
                else -> "${accounts.size} accounts · ${format(totalMinor, currency)}"
              },
            budgetsLine =
              when (activeBudgets) {
                0 -> "No budget for this month"
                1 -> "1 budget running"
                else -> "$activeBudgets budgets running"
              },
            recurringLine =
              when (activeRules) {
                0 -> "Nothing repeating yet"
                1 -> "1 repeating entry"
                else -> "$activeRules repeating entries"
              },
            loansLine =
              when {
                activeLoans.isEmpty() -> "No active loan"
                activeLoans.size == 1 -> "1 loan · ${format(outstandingMinor, currency)} left"
                else -> "${activeLoans.size} loans · ${format(outstandingMinor, currency)} left"
              },
            categoriesLine = "What you spend on",
          )
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ToolsSummary())

  private fun format(minor: Long, currencyCode: String): String =
    runCatching { formatter.format(Money.fromMinorUnits(minor, currencyCode)) }.getOrDefault("—")
}
