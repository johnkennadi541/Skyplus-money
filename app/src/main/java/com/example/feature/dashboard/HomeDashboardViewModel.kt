package com.example.feature.dashboard

import androidx.lifecycle.ViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import com.example.widget.WidgetSnapshotStore
import com.example.widget.BalanceWidgetProvider
import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.data.local.DashboardLayoutPreferencesDataSource
import com.example.domain.model.AuthSessionState
import com.example.domain.model.ReportPeriodType
import com.example.domain.repository.AuthRepository
import com.example.domain.usecase.FormatMoneyUseCase
import com.example.domain.usecase.ObserveFinancialReportsUseCase
import com.example.domain.usecase.ReportsCalculationEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Home dashboard state, built on the same [ObserveFinancialReportsUseCase] the Reports screen uses.
 *
 * That use case already scopes every query to the signed-in user's UID and is covered by the
 * existing calculation tests, so the dashboard shows real ledger data and never invents figures.
 *
 * Card layout changes go through [DashboardLayoutEditor], which keeps one working layout per UID
 * and serialises the writes. No action is ever computed from a stale snapshot of the UI state.
 */
@HiltViewModel
class HomeDashboardViewModel
@Inject
constructor(
  @ApplicationContext private val appContext: android.content.Context,
  private val authRepository: AuthRepository,
  private val observeFinancialReportsUseCase: ObserveFinancialReportsUseCase,
  calculationEngine: ReportsCalculationEngine,
  private val formatMoneyUseCase: FormatMoneyUseCase,
  private val layoutPreferences: DashboardLayoutPreferencesDataSource,
) : ViewModel() {

  private val monthlyWindow = calculationEngine.buildDateWindow(ReportPeriodType.MONTHLY)

  private val layoutEditor =
    DashboardLayoutEditor { uid, layout ->
      layoutPreferences.saveLayout(
        userId = uid,
        orderRaw = DashboardLayoutPolicy.encodeOrder(layout.order),
        hiddenRaw = DashboardLayoutPolicy.encodeHidden(layout.hidden),
      )
    }

  /** The UID whose layout the actions should write to. Set by the session flow below. */
  private var activeUid: String? = null

  @OptIn(ExperimentalCoroutinesApi::class)
  val uiState: StateFlow<HomeDashboardUiState> =
    authRepository
      .observeAuthSession()
      .flatMapLatest { session ->
        val user = (session as? AuthSessionState.Authenticated)?.user
        val uid = user?.uid
        activeUid = uid
        // Only the first word: "Good morning, John" reads better than the full legal name, and a
        // Google display name is often the whole thing.
        val firstName =
          user?.displayName?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
        if (uid == null) {
          flowOf(HomeDashboardUiState(isLoading = false, isEmpty = true))
        } else {
          val layoutFlow =
            layoutPreferences
              .observeLayout(uid)
              .onEach { saved -> layoutEditor.seed(uid, DashboardLayoutPolicy.decode(saved)) }
              .flatMapLatest { layoutEditor.observe(uid) }

          combine(
            observeFinancialReportsUseCase(uid, flowOf(monthlyWindow)),
            layoutFlow,
          ) { snapshot, layout ->
            HomeDashboardMapper.map(
              snapshot = snapshot,
              preferredCurrencyCode = null,
              formatMoney = { money -> formatMoneyUseCase(money) },
            )
              .copy(
                cards = layout.order,
                hiddenCards = layout.hidden,
                firstName = firstName,
              )
          }
        }
      }
      .onEach { state ->
        // The widget cannot read the database, so the figure is pushed to it from here — the one
        // place that already knows the balance. Nothing is scheduled; this runs only when the
        // dashboard data actually changes.
        if (!state.isLoading && !state.hasError) {
          WidgetSnapshotStore.write(appContext, state.totalBalanceText, state.netWorthText)
          BalanceWidgetProvider.refresh(appContext)
        }
      }
      .catch { emit(HomeDashboardUiState(isLoading = false, hasError = true)) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeDashboardUiState(),
      )

  fun toggleCardVisibility(card: HomeCardId) {
    val uid = activeUid ?: return
    viewModelScope.launch {
      layoutEditor.update(uid) { layout -> DashboardLayoutPolicy.toggle(layout, card) }
    }
  }

  fun moveCard(card: HomeCardId, moveUp: Boolean) {
    val uid = activeUid ?: return
    viewModelScope.launch {
      layoutEditor.update(uid) { layout -> DashboardLayoutPolicy.move(layout, card, moveUp) }
    }
  }

  /** Restores the default order, shows every card, and writes that reset to disk. */
  fun resetCardLayout() {
    val uid = activeUid ?: return
    viewModelScope.launch {
      layoutEditor.update(uid) { layout -> DashboardLayoutPolicy.reset(layout) }
    }
  }
}
