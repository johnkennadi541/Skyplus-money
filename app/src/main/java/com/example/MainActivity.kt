package com.example

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.theme.SkyplusOceanTheme
import com.example.core.security.AppLockPolicy
import com.example.core.security.BiometricGate
import com.example.core.security.DatabaseSecurityMonitor
import com.example.feature.accounts.AccountsViewModel
import com.example.feature.authentication.AuthViewModel
import com.example.feature.budgets.BudgetsViewModel
import com.example.feature.cards.CardsViewModel
import com.example.feature.goals.SavingsGoalsViewModel
import com.example.feature.dashboard.HomeDashboardViewModel
import com.example.feature.dashboard.HomeViewModel
import com.example.feature.investments.InvestmentsViewModel
import com.example.feature.lock.AppLockScreen
import com.example.feature.loans.LoansViewModel
import com.example.feature.reports.ReportsViewModel
import com.example.feature.categories.CategoriesViewModel
import com.example.feature.recurring.RecurringViewModel
import com.example.feature.backup.BackupViewModel
import com.example.feature.networth.NetWorthViewModel
import com.example.feature.tools.ToolsViewModel
import com.example.feature.settings.SettingsViewModel
import com.example.feature.shopping.ShoppingViewModel
import com.example.feature.smartdetection.SmartDetectionViewModel
import com.example.feature.transactions.TransactionsViewModel
import com.example.navigation.SkyplusAuthGateRoot
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Extends FragmentActivity rather than ComponentActivity because BiometricPrompt requires it.
 * Everything else is unchanged: the whole UI is Compose and edge to edge.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
  @Inject lateinit var databaseSecurityMonitor: DatabaseSecurityMonitor

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val biometricGate = BiometricGate(this)

    setContent {
      val authViewModel: AuthViewModel = hiltViewModel()
      val homeViewModel: HomeViewModel = hiltViewModel()
      val homeDashboardViewModel: HomeDashboardViewModel = hiltViewModel()
      val cardsViewModel: CardsViewModel = hiltViewModel()
      val savingsGoalsViewModel: SavingsGoalsViewModel = hiltViewModel()
      val recurringViewModel: RecurringViewModel = hiltViewModel()
      val categoriesViewModel: CategoriesViewModel = hiltViewModel()
      val toolsViewModel: ToolsViewModel = hiltViewModel()
      val netWorthViewModel: NetWorthViewModel = hiltViewModel()
      val backupViewModel: BackupViewModel = hiltViewModel()
      val settingsViewModel: SettingsViewModel = hiltViewModel()
      val accountsViewModel: AccountsViewModel = hiltViewModel()
      val transactionsViewModel: TransactionsViewModel = hiltViewModel()
      val smartDetectionViewModel: SmartDetectionViewModel = hiltViewModel()
      val budgetsViewModel: BudgetsViewModel = hiltViewModel()
      val loansViewModel: LoansViewModel = hiltViewModel()
      val investmentsViewModel: InvestmentsViewModel = hiltViewModel()
      val shoppingViewModel: ShoppingViewModel = hiltViewModel()
      val reportsViewModel: ReportsViewModel = hiltViewModel()

      val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
      val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
      val themePreference by settingsViewModel.themePreference.collectAsStateWithLifecycle()
      val databaseSecurityError by databaseSecurityMonitor.securityIssue.collectAsStateWithLifecycle()

      // A device with no biometric hardware, or with nothing enrolled, is never locked out.
      val lockAvailable = remember { biometricGate.isAvailable() }
      var unlocked by remember { mutableStateOf(!lockAvailable) }
      var lockError by remember { mutableStateOf<String?>(null) }

      val lifecycleOwner = LocalLifecycleOwner.current
      DisposableEffect(lifecycleOwner) {
        var backgroundedAt = 0L
        val observer =
          LifecycleEventObserver { _, event ->
            when (event) {
              Lifecycle.Event.ON_STOP -> backgroundedAt = System.currentTimeMillis()
              Lifecycle.Event.ON_START -> {
                val awayMillis =
                  if (backgroundedAt > 0L) System.currentTimeMillis() - backgroundedAt else 0L
                if (AppLockPolicy.requiresUnlock(lockAvailable, unlocked, awayMillis)) {
                  unlocked = false
                }
                backgroundedAt = 0L
              }
              else -> Unit
            }
          }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
      }

      SkyplusOceanTheme(themePreference = themePreference) {
        if (lockAvailable && !unlocked) {
          AppLockScreen(
            errorMessage = lockError,
            onUnlock = {
              biometricGate.authenticate(
                onSuccess = {
                  unlocked = true
                  lockError = null
                },
                onError = { lockError = it },
              )
            },
          )
        } else {
          SkyplusAuthGateRoot(
            authUiState = authUiState,
            homeUiState = homeUiState,
            themePreference = themePreference,
            onContinueWithGoogle = authViewModel::onContinueWithGoogle,
            onDismissAuthFeedback = authViewModel::onDismissFeedback,
            onSignOut = authViewModel::onSignOut,
            onToggleTheme = homeViewModel::toggleDarkLightTheme,
            onSelectTheme = settingsViewModel::onThemeSelected,
            onAcceptConsent = authViewModel::onAcceptConsent,
            onRetryConsentCheck = authViewModel::onRetryConsentCheck,
            databaseSecurityError = databaseSecurityError,
            onRetryDatabaseInit = { databaseSecurityMonitor.retryInitialization() },
            accountsViewModel = accountsViewModel,
            transactionsViewModel = transactionsViewModel,
            smartDetectionViewModel = smartDetectionViewModel,
            budgetsViewModel = budgetsViewModel,
            loansViewModel = loansViewModel,
            investmentsViewModel = investmentsViewModel,
            shoppingViewModel = shoppingViewModel,
            reportsViewModel = reportsViewModel,
            homeDashboardViewModel = homeDashboardViewModel,
            cardsViewModel = cardsViewModel,
            savingsGoalsViewModel = savingsGoalsViewModel,
            recurringViewModel = recurringViewModel,
            categoriesViewModel = categoriesViewModel,
            toolsViewModel = toolsViewModel,
            netWorthViewModel = netWorthViewModel,
            backupViewModel = backupViewModel,
          )
        }
      }
    }
  }
}
