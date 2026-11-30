package com.example.feature.networth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AccountType
import com.example.domain.model.AuthSessionState
import com.example.domain.model.LoanStatus
import com.example.domain.model.NetWorthSnapshot
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.FinancialAccountRepository
import com.example.domain.repository.InvestmentRepository
import com.example.domain.repository.LoanRepository
import com.example.domain.repository.NetWorthRepository
import com.example.domain.usecase.NetWorthCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NetWorthUiState(
  val isLoading: Boolean = true,
  val snapshots: List<NetWorthSnapshot> = emptyList(),
  val currencyCode: String = "INR",
  val message: String? = null,
) {
  val latest: NetWorthSnapshot?
    get() = snapshots.lastOrNull()

  val previous: NetWorthSnapshot?
    get() = if (snapshots.size >= 2) snapshots[snapshots.size - 2] else null

  /** Change since the previous month, or null when there is nothing to compare against. */
  val changeMinor: Long?
    get() {
      val now = latest ?: return null
      val before = previous ?: return null
      return now.netWorthMinor - before.netWorthMinor
    }
}

/**
 * Records one net worth snapshot per month and exposes the history.
 *
 * The snapshot is written when the screen opens, not by a background job: that keeps the battery
 * promise, and it is the moment the user is looking at the number anyway. Because
 * [NetWorthRepository.recordIfAbsent] is idempotent, opening the screen five times in a month writes
 * one row and keeps the first number.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NetWorthViewModel
@Inject
constructor(
  authRepository: AuthRepository,
  private val netWorthRepository: NetWorthRepository,
  private val accountRepository: FinancialAccountRepository,
  private val investmentRepository: InvestmentRepository,
  private val loanRepository: LoanRepository,
) : ViewModel() {

  private val currentUid = MutableStateFlow<String?>(null)
  private val writeError = MutableStateFlow<String?>(null)

  private val uid =
    authRepository.observeAuthSession()
      .mapNotNull { session -> (session as? AuthSessionState.Authenticated)?.user?.uid }
      .onEach { id ->
        currentUid.value = id
        writeThisMonthIfNeeded(id)
      }

  val uiState: StateFlow<NetWorthUiState> =
    uid
      .flatMapLatest { userId ->
        combine(
          netWorthRepository.observeSnapshots(userId),
          accountRepository.getAccounts(userId),
          writeError,
        ) { snapshots, accounts, error ->
          NetWorthUiState(
            isLoading = false,
            snapshots = snapshots,
            currencyCode = accounts.firstOrNull()?.currencyCode ?: "INR",
            message = error,
          )
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NetWorthUiState())

  /**
   * Computes this month's assets and liabilities and writes the snapshot if it is missing.
   *
   * A credit card account is a liability, not an asset: its balance is what is owed. It is excluded
   * from assets for that reason — counting it in both places would double the debt.
   */
  private fun writeThisMonthIfNeeded(userId: String) {
    viewModelScope.launch {
      runCatching {
          val accounts = accountRepository.getAccounts(userId).first()
          val holdings = investmentRepository.getHoldings(userId).first()
          val loans = loanRepository.getLoans(userId).first()

          val activeAccounts = accounts.filter { it.isActive }
          val cardAccounts = activeAccounts.filter { it.type == AccountType.CREDIT_CARD }
          val ownedAccounts = activeAccounts.filter { it.type != AccountType.CREDIT_CARD }

          val assetAmounts =
            ownedAccounts.map { it.currentBalanceMinor } +
              holdings.map { it.currentValuationMinor }
          val liabilityAmounts =
            loans.filter { it.status == LoanStatus.ACTIVE }.map { it.outstandingPrincipalMinor } +
              cardAccounts.map { kotlin.math.abs(it.currentBalanceMinor) }

          val summary = NetWorthCalculator.summarise(assetAmounts, liabilityAmounts)
          netWorthRepository.recordIfAbsent(
            authenticatedUserId = userId,
            monthKey = currentMonthKey(),
            currencyCode = accounts.firstOrNull()?.currencyCode ?: "INR",
            assetsMinor = summary.assetsMinor,
            liabilitiesMinor = summary.liabilitiesMinor,
          )
        }
        .onFailure { error ->
          // A failed snapshot must not break the screen: the history simply does not gain a point.
          writeError.value = "Could not record this month's net worth: ${error.message}"
        }
    }
  }

  private fun currentMonthKey(): String {
    val calendar = Calendar.getInstance()
    return String.format(
      Locale.US,
      "%04d-%02d",
      calendar.get(Calendar.YEAR),
      calendar.get(Calendar.MONTH) + 1,
    )
  }

  fun dismissMessage() {
    writeError.value = null
  }
}
