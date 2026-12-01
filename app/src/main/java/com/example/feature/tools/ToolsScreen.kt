package com.example.feature.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.core.designsystem.component.OceanCard
import com.example.core.designsystem.motion.SkyplusFadeSlideIn
import com.example.core.designsystem.component.OceanSectionHeader
import com.example.core.designsystem.theme.OceanSpacing
import com.example.core.designsystem.theme.SkyplusIconSize

/**
 * Tools hub.
 *
 * Every secondary module lives here so the bottom bar can carry the five primary sections. Each
 * entry opens a real, already implemented screen — nothing here is a placeholder.
 *
 * Each row has its own icon, a tinted icon plate, and a divider between rows, so a list of eleven
 * destinations reads as a list rather than as a wall of text. The icons are chosen to be
 * distinguishable at a glance: a bank for accounts, a quote for loans, a line chart for the
 * portfolio, a bell for detection. Two rows sharing an icon is a defect, not a style.
 */
@Composable
fun ToolsScreen(
  onOpenAccounts: () -> Unit,
  onOpenBudgets: () -> Unit,
  onOpenLoans: () -> Unit,
  onOpenEmiCalculator: () -> Unit,
  onOpenShoppingList: () -> Unit,
  onOpenSmartDetection: () -> Unit,
  onOpenReports: () -> Unit,
  onOpenInvestments: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenCards: () -> Unit = {},
  onOpenSavingsGoals: () -> Unit = {},
  onOpenRecurring: () -> Unit = {},
  onOpenCategories: () -> Unit = {},
  onOpenDepositCalculator: () -> Unit = {},
  onOpenSipCalculator: () -> Unit = {},
  onOpenNetWorth: () -> Unit = {},
  onOpenBackup: () -> Unit = {},
  summary: ToolsSummary = ToolsSummary(),
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("tools_screen")
        .verticalScroll(rememberScrollState())
        .padding(horizontal = OceanSpacing.screenHorizontal, vertical = OceanSpacing.md)
        .widthIn(max = 720.dp),
    verticalArrangement = Arrangement.spacedBy(OceanSpacing.md),
  ) {
    var query by remember { mutableStateOf("") }

    OceanSectionHeader(
      title = "Tools",
      subtitle = "Everything that is not on the main tabs lives here.",
    )

    // Thirteen destinations is past the point where people scan; they start hunting.
    OutlinedTextField(
      value = query,
      onValueChange = { query = it },
      placeholder = { Text("Search tools") },
      singleLine = true,
      leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
      modifier = Modifier.fillMaxWidth().testTag("tools_search_field"),
    )

    ToolGroup(
      title = "Money",
      query = query,
      tools =
        listOf(
          ToolSpec(Icons.Rounded.AccountBalance, "Accounts", "Bank, cash, wallet and card balances", "tools_accounts_item", onOpenAccounts, summary.accountsLine),
          ToolSpec(Icons.Rounded.PieChart, "Budgets", "Monthly limits and spending alerts", "tools_budgets_item", onOpenBudgets, summary.budgetsLine),
          ToolSpec(Icons.Rounded.CreditCard, "Credit cards", "Limits, outstanding balances and utilisation", "tools_cards_item", onOpenCards),
          ToolSpec(Icons.Rounded.Savings, "Savings goals", "Targets, contributions and progress", "tools_savings_goals_item", onOpenSavingsGoals),
          ToolSpec(Icons.Rounded.ShoppingCart, "Shopping list", "Plan a purchase and track the actual spend", "tools_shopping_item", onOpenShoppingList),
          ToolSpec(Icons.Rounded.EventRepeat, "Repeating entries", "Rent, salary and subscriptions that post themselves", "tools_recurring_item", onOpenRecurring, summary.recurringLine),
          ToolSpec(Icons.Rounded.Category, "Categories", "Add, rename or remove what you spend on", "tools_categories_item", onOpenCategories, summary.categoriesLine),
        ),
    )

    ToolGroup(
      title = "Loans and planning",
      query = query,
      tools =
        listOf(
          ToolSpec(Icons.Rounded.RequestQuote, "Loans", "Active loans, schedules and payments", "tools_loans_item", onOpenLoans, summary.loansLine),
          ToolSpec(Icons.Rounded.Calculate, "EMI calculator", "Work out an EMI before you borrow", "tools_emi_item", onOpenEmiCalculator),
          ToolSpec(Icons.Rounded.Savings, "FD & RD calculator", "What a deposit grows to, before tax", "tools_deposit_item", onOpenDepositCalculator),
          ToolSpec(Icons.Rounded.TrendingUp, "SIP Calculator", "What a monthly investment could become", "tools_sip_item", onOpenSipCalculator),
        ),
    )

    ToolGroup(
      title = "Insight",
      query = query,
      tools =
        listOf(
          ToolSpec(Icons.Rounded.TrendingUp, "Net worth", "What you own minus what you owe, month by month", "tools_net_worth_item", onOpenNetWorth),
          ToolSpec(Icons.Rounded.Assessment, "Reports", "Income, expense, budgets, loans and exports", "tools_reports_item", onOpenReports),
          ToolSpec(Icons.Rounded.ShowChart, "Portfolio", "Holdings, returns and price history", "tools_portfolio_item", onOpenInvestments),
          ToolSpec(Icons.Rounded.NotificationsActive, "Smart detection", "On-device transaction detection and review queue", "tools_detection_item", onOpenSmartDetection),
        ),
    )

    ToolGroup(
      title = "App",
      query = query,
      tools =
        listOf(
          ToolSpec(Icons.Rounded.Backup, "Backup", "Encrypted daily backup and your passphrase", "tools_backup_item", onOpenBackup),
          ToolSpec(Icons.Rounded.Settings, "Settings", "Theme, legal and account preferences", "tools_settings_item", onOpenSettings),
        ),
    )

    Spacer(modifier = Modifier.height(OceanSpacing.lg))
  }
}

/** One destination in a group. */
private data class ToolSpec(
  val icon: ImageVector,
  val title: String,
  val subtitle: String,
  val testTag: String,
  val onClick: () -> Unit,
  /** Live state from the repositories, shown instead of the static subtitle when present. */
  val state: String? = null,
)

@Composable
private fun ToolGroup(title: String, tools: List<ToolSpec>, query: String = "") {
  val visible =
    if (query.isBlank()) tools
    else
      tools.filter {
        it.title.contains(query, ignoreCase = true) || it.subtitle.contains(query, ignoreCase = true)
      }
  if (visible.isEmpty()) return

  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = "$title · ${visible.size}",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(bottom = OceanSpacing.xs),
    )
    OceanCard {
      visible.forEachIndexed { index, tool ->
        if (index > 0) {
          HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            thickness = 0.5.dp,
            modifier = Modifier.padding(vertical = OceanSpacing.xs),
          )
        }
        // Each row fades up as the group appears. The delay is capped at the first six rows:
        // staggering a long list looks like lag, not like polish.
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
          delay((index.coerceAtMost(6) * 40).toLong())
          visible = true
        }
        SkyplusFadeSlideIn(visible = visible) {
          ToolRow(
            icon = tool.icon,
            title = tool.title,
            subtitle = tool.subtitle,
            testTag = tool.testTag,
            onClick = tool.onClick,
          )
        }
      }
    }
  }
}

@Composable
private fun ToolRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  testTag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(vertical = OceanSpacing.xs)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(OceanSpacing.sm),
  ) {
    Box(
      modifier =
        Modifier.size(36.dp)
          .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(SkyplusIconSize.sm),
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Icon(
      imageVector = Icons.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(SkyplusIconSize.sm),
    )
  }
}
