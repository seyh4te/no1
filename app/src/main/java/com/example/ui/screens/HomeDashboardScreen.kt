package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.BudgetAlertLevel
import com.example.domain.model.CategorySlice
import com.example.domain.model.CurrencyCode
import com.example.ui.components.DailySpendingTrendChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InteractiveDonutChart
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.components.MonthlyExpenseTrendChart
import com.example.ui.components.MyMoneyCard
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.IosMotion
import com.example.ui.theme.LocalMoneyColors
import com.example.ui.theme.iosBounceClick
import com.example.ui.theme.iosSpringClickable
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import com.example.utils.DateUtils
import com.example.utils.WalletIconMapper
import com.example.viewmodel.HomeUiState
import com.example.viewmodel.SavingsGoalItemUi
import com.example.viewmodel.WalletSummaryUi
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    uiState: HomeUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onQuickAddIncome: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onSwitchDashboardCurrency: (CurrencyCode) -> Unit,
    onSelectChartCurrency: (CurrencyCode) -> Unit,
    onSelectCategorySlice: (Long) -> Unit,
    onTransactionClick: (Long) -> Unit,
    onViewAllHistory: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenRecurring: () -> Unit = {},
    onOpenSavingsGoals: () -> Unit = {},
    onOpenConverter: () -> Unit = {},
    onOpenWallets: () -> Unit = {},
    onContributeSavingsGoal: (goalId: Long, deltaMinor: Long) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    var quickContributeGoal by remember { mutableStateOf<SavingsGoalItemUi?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("home_dashboard_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Brand + Budgets shortcut
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.my_money_app_icon),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.home_monthly_overview),
                                style = MaterialTheme.typography.labelSmall,
                                color = moneyColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedIconButton(
                            onClick = onOpenWallets,
                            border = BorderStroke(1.dp, moneyColors.cardBorder),
                            modifier = Modifier.testTag("home_wallets_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = stringResource(R.string.wallets_title),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        OutlinedIconButton(
                            onClick = onOpenConverter,
                            border = BorderStroke(1.dp, moneyColors.cardBorder),
                            modifier = Modifier.testTag("home_converter_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CurrencyExchange,
                                contentDescription = stringResource(R.string.converter_title),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        OutlinedIconButton(
                            onClick = onOpenRecurring,
                            border = BorderStroke(1.dp, moneyColors.cardBorder),
                            modifier = Modifier.testTag("home_recurring_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = stringResource(R.string.recurring_title),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        OutlinedIconButton(
                            onClick = onOpenBudgets,
                            border = BorderStroke(1.dp, moneyColors.cardBorder),
                            modifier = Modifier.testTag("home_budgets_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = stringResource(R.string.home_manage_budgets),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Month Switcher
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    MonthSwitcherBar(
                        monthKey = uiState.monthKey,
                        onPrevMonth = onPrevMonth,
                        onNextMonth = onNextMonth
                    )
                }
            }

            // Budget Alerts Banner (if any approaching or exceeded)
            if (uiState.budgetAlerts.isNotEmpty()) {
                item {
                    val topAlert = uiState.budgetAlerts.first()
                    val isExceeded = topAlert.level == BudgetAlertLevel.EXCEEDED
                    val alertColor = if (isExceeded) moneyColors.expense else moneyColors.warning
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenBudgets)
                            .testTag("home_budget_alert_banner"),
                        shape = RoundedCornerShape(18.dp),
                        color = alertColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, alertColor.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = alertColor,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isExceeded) {
                                        stringResource(R.string.budgets_notif_exceeded_title, topAlert.categoryName)
                                    } else {
                                        stringResource(R.string.budgets_notif_approaching_title, topAlert.categoryName)
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = alertColor
                                )
                                Text(
                                    text = stringResource(
                                        R.string.budgets_notif_body,
                                        CurrencyUtils.formatMoney(topAlert.spentMinor, topAlert.currencyCode),
                                        CurrencyUtils.formatMoney(topAlert.limitMinor, topAlert.currencyCode),
                                        topAlert.percentage
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Compact Balance Hero Card + Quick Add Buttons + USD/KHR Toggle
            item {
                BalanceOverviewCard(
                    uiState = uiState,
                    onSwitchDashboardCurrency = onSwitchDashboardCurrency,
                    onQuickAddIncome = onQuickAddIncome,
                    onQuickAddExpense = onQuickAddExpense,
                    onOpenConverter = onOpenConverter
                )
            }

            // Compact Horizontal Wallets Strip with live balances + Transfer shortcut
            item {
                CompactWalletsStrip(
                    wallets = uiState.wallets,
                    onOpenWallets = onOpenWallets
                )
            }

            // Recent Transactions moved higher up for instant scanning
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_recent_transactions),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onViewAllHistory,
                        modifier = Modifier.testTag("home_view_all_button")
                    ) {
                        Text(
                            text = stringResource(R.string.home_view_all),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (uiState.recentTransactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = stringResource(R.string.home_no_transactions_title),
                        description = stringResource(R.string.home_no_transactions_desc),
                        actionLabel = stringResource(R.string.home_quick_add_expense),
                        onActionClick = onQuickAddExpense
                    )
                }
            } else {
                items(
                    items = uiState.recentTransactions.take(5),
                    key = { it.entity.id }
                ) { item ->
                    TransactionRowCard(
                        item = item,
                        onClick = { onTransactionClick(item.entity.id) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(220),
                            fadeOutSpec = tween(180),
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    )
                }
            }

            // Compact Current Budget Status Card
            item {
                CurrentBudgetStatusCard(
                    uiState = uiState,
                    onOpenBudgets = onOpenBudgets
                )
            }

            // Compact Savings Goals Progress Card
            item {
                SavingsGoalsDashboardCard(
                    goals = uiState.savingsGoals,
                    onOpenSavingsGoals = onOpenSavingsGoals,
                    onQuickContribute = { goal -> quickContributeGoal = goal }
                )
            }

            // Interactive Donut Chart + Spending by Category
            item {
                MyMoneyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.home_spending_by_category),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (uiState.showChartCurrencyToggle) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CurrencyCode.entries.forEach { code ->
                                    FilterChip(
                                        selected = uiState.activeChartCurrency == code,
                                        onClick = { onSelectChartCurrency(code) },
                                        label = { Text(code.symbol) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (uiState.expenseSlices.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            InteractiveDonutChart(
                                slices = emptyList(),
                                totalExpenseMinor = 0L,
                                currency = uiState.activeChartCurrency,
                                selectedCategoryId = null,
                                onSelectCategory = {}
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            val locales = LocalConfiguration.current.locales
                            val activeLocale = if (!locales.isEmpty) locales[0] else Locale.getDefault()
                            Text(
                                text = stringResource(
                                    R.string.home_no_expenses_chart,
                                    DateUtils.formatMonthDisplay(uiState.monthKey, activeLocale)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = moneyColors.textSecondary
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            InteractiveDonutChart(
                                slices = uiState.expenseSlices,
                                totalExpenseMinor = uiState.totalChartExpenseMinor,
                                currency = uiState.activeChartCurrency,
                                selectedCategoryId = uiState.selectedCategoryId,
                                onSelectCategory = onSelectCategorySlice
                            )
                        }
                        Text(
                            text = stringResource(R.string.home_tap_slice_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = moneyColors.textSecondary,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.6f))
                        Spacer(modifier = Modifier.height(10.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.expenseSlices.forEach { slice ->
                                CategorySliceRow(
                                    slice = slice,
                                    selected = uiState.selectedCategoryId == slice.categoryId,
                                    onClick = { onSelectCategorySlice(slice.categoryId) }
                                )
                            }
                        }
                    }
                }
            }

            // Monthly Expense Trend Chart Card (6-Month & Daily Spending Patterns)
            item {
                MonthlyExpenseTrendCard(uiState = uiState)
            }
        }
    }

    quickContributeGoal?.let { goal ->
        ContributeSavingsDialog(
            goal = goal,
            initialIsWithdraw = false,
            onDismiss = { quickContributeGoal = null },
            onConfirm = { deltaMinor ->
                onContributeSavingsGoal(goal.entity.id, deltaMinor)
                quickContributeGoal = null
            }
        )
    }
}

@Composable
private fun BalanceOverviewCard(
    uiState: HomeUiState,
    onSwitchDashboardCurrency: (CurrencyCode) -> Unit,
    onQuickAddIncome: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onOpenConverter: () -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    val totals = uiState.totals
    val prefs = uiState.preferences

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_total_balance),
                        style = MaterialTheme.typography.labelLarge,
                        color = moneyColors.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CurrencyCode.entries.forEach { code ->
                            val selected = prefs.preferredCurrency == code
                            val chipBg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primary else moneyColors.cardElevated,
                                animationSpec = tween(200),
                                label = "curr_bg_${code.name}"
                            )
                            val chipFg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                animationSpec = tween(200),
                                label = "curr_fg_${code.name}"
                            )
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .iosSpringClickable(
                                        pressedScale = 0.93f,
                                        enableHaptic = true,
                                        onClick = { onSwitchDashboardCurrency(code) }
                                    )
                                    .testTag("home_currency_toggle_${code.name}"),
                                shape = RoundedCornerShape(50),
                                color = chipBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else moneyColors.cardBorder
                                )
                            ) {
                                Text(
                                    text = "${code.name} ${code.symbol}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = chipFg,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                if (totals.combinedBalanceMinor != null && totals.combinedCurrency != null) {
                    val currency = totals.combinedCurrency
                    AnimatedContent(
                        targetState = CurrencyUtils.formatMoney(totals.combinedBalanceMinor!!, currency),
                        transitionSpec = {
                            (slideInVertically(tween(240, easing = IosMotion.EaseOut)) { h -> h / 3 } +
                                fadeIn(tween(200))) togetherWith
                                (slideOutVertically(tween(180)) { h -> -h / 3 } + fadeOut(tween(150)))
                        },
                        label = "combined_balance_anim"
                    ) { formattedBalance ->
                        Text(
                            text = formattedBalance,
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = moneyColors.cardElevated,
                        border = BorderStroke(1.dp, moneyColors.cardBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenConverter)
                            .testTag("home_converted_rate_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CurrencyExchange,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(
                                    R.string.home_converted_note,
                                    CurrencyUtils.formatExchangeRate(prefs.khrPerUsdRate)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CashFlowPill(
                            label = stringResource(R.string.home_total_income),
                            amount = CurrencyUtils.formatMoney(totals.combinedIncomeMinor ?: 0L, currency),
                            isIncome = true,
                            modifier = Modifier.weight(1f)
                        )
                        CashFlowPill(
                            label = stringResource(R.string.home_total_expenses),
                            amount = CurrencyUtils.formatMoney(totals.combinedExpenseMinor ?: 0L, currency),
                            isIncome = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    // Strict currency separation: show primary preferred currency first, plus secondary if present
                    val showUsd = prefs.preferredCurrency == CurrencyCode.USD || totals.hasUsd
                    val showKhr = prefs.preferredCurrency == CurrencyCode.KHR || totals.hasKhr

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (prefs.preferredCurrency == CurrencyCode.USD) {
                            if (showUsd) {
                                SeparateCurrencySummaryBlock(
                                    currency = CurrencyCode.USD,
                                    balanceMinor = totals.usdBalanceMinor,
                                    incomeMinor = totals.usdIncomeMinor,
                                    expenseMinor = totals.usdExpenseMinor
                                )
                            }
                            if (showKhr && totals.hasKhr) {
                                HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.5f))
                                SeparateCurrencySummaryBlock(
                                    currency = CurrencyCode.KHR,
                                    balanceMinor = totals.khrBalanceMinor,
                                    incomeMinor = totals.khrIncomeMinor,
                                    expenseMinor = totals.khrExpenseMinor
                                )
                            }
                        } else {
                            if (showKhr) {
                                SeparateCurrencySummaryBlock(
                                    currency = CurrencyCode.KHR,
                                    balanceMinor = totals.khrBalanceMinor,
                                    incomeMinor = totals.khrIncomeMinor,
                                    expenseMinor = totals.khrExpenseMinor
                                )
                            }
                            if (showUsd && totals.hasUsd) {
                                HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.5f))
                                SeparateCurrencySummaryBlock(
                                    currency = CurrencyCode.USD,
                                    balanceMinor = totals.usdBalanceMinor,
                                    incomeMinor = totals.usdIncomeMinor,
                                    expenseMinor = totals.usdExpenseMinor
                                )
                            }
                        }
                    }

                    if (totals.hasUsd && totals.hasKhr) {
                        Text(
                            text = stringResource(R.string.home_separate_currencies_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = moneyColors.textSecondary
                        )
                    }
                }

                // Quick Add Income & Expense Buttons
                val addIncInteraction = remember { MutableInteractionSource() }
                val addExpInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onQuickAddIncome,
                        interactionSource = addIncInteraction,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .iosBounceClick(addIncInteraction, pressedScale = 0.95f)
                            .testTag("quick_add_income_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.home_quick_add_income),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onQuickAddExpense,
                        interactionSource = addExpInteraction,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .iosBounceClick(addExpInteraction, pressedScale = 0.95f)
                            .testTag("quick_add_expense_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = moneyColors.cardElevated,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, moneyColors.cardBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.home_quick_add_expense),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeparateCurrencySummaryBlock(
    currency: CurrencyCode,
    balanceMinor: Long,
    incomeMinor: Long,
    expenseMinor: Long
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimatedContent(
            targetState = CurrencyUtils.formatMoney(balanceMinor, currency),
            transitionSpec = {
                (slideInVertically(tween(220, easing = IosMotion.EaseOut)) { h -> h / 3 } +
                    fadeIn(tween(180))) togetherWith
                    (slideOutVertically(tween(160)) { h -> -h / 3 } + fadeOut(tween(140)))
            },
            label = "separate_balance_anim_${currency.name}"
        ) { formatted ->
            Text(
                text = formatted,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CashFlowPill(
                label = stringResource(R.string.home_total_income),
                amount = CurrencyUtils.formatMoney(incomeMinor, currency),
                isIncome = true,
                modifier = Modifier.weight(1f)
            )
            CashFlowPill(
                label = stringResource(R.string.home_total_expenses),
                amount = CurrencyUtils.formatMoney(expenseMinor, currency),
                isIncome = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CompactWalletsStrip(
    wallets: List<WalletSummaryUi>,
    onOpenWallets: () -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.home_wallets_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            TextButton(
                onClick = onOpenWallets,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.testTag("home_wallets_manage_button")
            ) {
                Text(
                    text = stringResource(R.string.wallets_manage),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_wallets_strip"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items = wallets, key = { it.entity.id }) { wallet ->
                val iconTint = CategoryIconMapper.adaptiveColor(wallet.entity.colorHex, moneyColors.isDark)
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .iosSpringClickable(pressedScale = 0.96f, onClick = onOpenWallets)
                        .testTag("home_wallet_chip_${wallet.entity.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, moneyColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(iconTint.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = WalletIconMapper.iconFor(wallet.entity.iconKey),
                                contentDescription = wallet.displayName,
                                tint = iconTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text(
                                text = wallet.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = moneyColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = CurrencyUtils.formatMoney(wallet.balanceMinor, wallet.currency),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (wallet.balanceMinor < 0L) moneyColors.expense else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            item {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .iosSpringClickable(pressedScale = 0.96f, onClick = onOpenWallets)
                        .testTag("home_wallets_transfer_chip"),
                    shape = RoundedCornerShape(16.dp),
                    color = moneyColors.cardElevated,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = stringResource(R.string.home_transfer_action),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_transfer_action),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CashFlowPill(
    label: String,
    amount: String,
    isIncome: Boolean,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val accent = if (isIncome) moneyColors.income else moneyColors.expense
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = moneyColors.cardElevated
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isIncome) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = moneyColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = amount,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CategorySliceRow(
    slice: CategorySlice,
    selected: Boolean,
    onClick: () -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    val sliceColor = CategoryIconMapper.adaptiveColor(slice.colorHex, moneyColors.isDark)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) sliceColor.copy(alpha = 0.14f) else Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(sliceColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIconMapper.iconFor(slice.iconKey),
                    contentDescription = slice.categoryName,
                    tint = sliceColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = slice.categoryName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", slice.percentage)}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = moneyColors.textSecondary
                )
            }
            Text(
                text = CurrencyUtils.formatMoney(slice.amountMinor, slice.currencyCode),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun CurrentBudgetStatusCard(
    uiState: HomeUiState,
    onOpenBudgets: () -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    MyMoneyCard(
        onClick = onOpenBudgets,
        modifier = Modifier.testTag("home_budget_status_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.home_current_budget_status),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.home_manage_budgets),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (uiState.budgetSummaries.isEmpty()) {
            Text(
                text = stringResource(R.string.home_no_budgets_yet),
                style = MaterialTheme.typography.bodySmall,
                color = moneyColors.textSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                uiState.budgetSummaries.take(2).forEach { budget ->
                    val statusColor = when (budget.alertLevel) {
                        BudgetAlertLevel.EXCEEDED -> moneyColors.expense
                        BudgetAlertLevel.APPROACHING -> moneyColors.warning
                        BudgetAlertLevel.NONE -> moneyColors.income
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = budget.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${CurrencyUtils.formatMoney(budget.spentMinor, budget.currency)} / ${CurrencyUtils.formatMoney(budget.entity.limitMinor, budget.currency)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = statusColor
                            )
                        }
                        LinearProgressIndicator(
                            progress = { budget.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = statusColor,
                            trackColor = moneyColors.cardBorder.copy(alpha = 0.55f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavingsGoalsDashboardCard(
    goals: List<SavingsGoalItemUi>,
    onOpenSavingsGoals: () -> Unit,
    onQuickContribute: (SavingsGoalItemUi) -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    MyMoneyCard(
        onClick = onOpenSavingsGoals,
        modifier = Modifier.testTag("home_savings_goals_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.savings_goals_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.savings_goals_manage),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("home_savings_goals_button")
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (goals.isEmpty()) {
            Text(
                text = stringResource(R.string.savings_goals_dashboard_empty),
                style = MaterialTheme.typography.bodySmall,
                color = moneyColors.textSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                goals.take(2).forEach { goal ->
                    val accent = if (goal.isCompleted) {
                        moneyColors.income
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    val animatedProgress by animateFloatAsState(
                        targetValue = goal.progressFraction,
                        animationSpec = tween(durationMillis = 450),
                        label = "home_goal_progress_${goal.entity.id}"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        CategoryIconMapper.adaptiveColor(goal.entity.colorHex, moneyColors.isDark)
                                            .copy(alpha = 0.16f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = CategoryIconMapper.iconFor(goal.entity.iconKey),
                                    contentDescription = goal.entity.name,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = goal.entity.name,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                goal.entity.targetDateMillis?.let { due ->
                                    val locales = LocalConfiguration.current.locales
                                    val activeLocale = if (!locales.isEmpty) locales[0] else Locale.getDefault()
                                    Text(
                                        text = stringResource(
                                            R.string.savings_goals_due_date,
                                            DateUtils.formatDateShort(due, activeLocale)
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = moneyColors.textSecondary
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = accent.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = stringResource(R.string.savings_goals_percent_reached, goal.percentage),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .testTag("home_goal_progress_${goal.entity.id}"),
                            color = accent,
                            trackColor = moneyColors.cardBorder.copy(alpha = 0.55f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.savings_goals_progress_of,
                                    CurrencyUtils.formatMoney(goal.entity.currentAmountMinor, goal.currency),
                                    CurrencyUtils.formatMoney(goal.entity.targetAmountMinor, goal.currency)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = moneyColors.textSecondary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onQuickContribute(goal) }
                                    .testTag("home_goal_contribute_${goal.entity.id}"),
                                shape = RoundedCornerShape(50),
                                color = moneyColors.cardElevated,
                                border = BorderStroke(1.dp, moneyColors.cardBorder)
                            ) {
                                Text(
                                    text = stringResource(R.string.savings_goals_quick_add),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyExpenseTrendCard(uiState: HomeUiState) {
    val moneyColors = LocalMoneyColors.current
    var showDailyMode by remember { mutableStateOf(false) }

    MyMoneyCard(modifier = Modifier.testTag("home_expense_trend_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.home_expense_trend_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = !showDailyMode,
                    onClick = { showDailyMode = false },
                    label = { Text(stringResource(R.string.home_trend_6_months)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("home_trend_mode_monthly")
                )
                FilterChip(
                    selected = showDailyMode,
                    onClick = { showDailyMode = true },
                    label = { Text(stringResource(R.string.home_trend_daily)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("home_trend_mode_daily")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        AnimatedContent(
            targetState = showDailyMode,
            transitionSpec = {
                (fadeIn(tween(240, easing = IosMotion.EaseOut)) +
                    slideInVertically(tween(240, easing = IosMotion.EaseOut)) { h -> h / 6 }) togetherWith
                    fadeOut(tween(160))
            },
            label = "expense_trend_mode"
        ) { dailyMode ->
            if (!dailyMode) {
                val hasAnyMonthlySpend = uiState.monthlyExpenseTrend.any { it.expenseMinor > 0L }
                if (!hasAnyMonthlySpend) {
                    val locales = LocalConfiguration.current.locales
                    val activeLocale = if (!locales.isEmpty) locales[0] else Locale.getDefault()
                    Text(
                        text = stringResource(
                            R.string.home_no_expenses_chart,
                            DateUtils.formatMonthDisplay(uiState.monthKey, activeLocale)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = moneyColors.textSecondary
                    )
                } else {
                    Column {
                        MonthlyExpenseTrendChart(
                            points = uiState.monthlyExpenseTrend,
                            currency = uiState.activeChartCurrency
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val peak = uiState.monthlyExpenseTrend.maxByOrNull { it.expenseMinor }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.home_trend_tap_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = moneyColors.textSecondary
                            )
                            if (peak != null && peak.expenseMinor > 0L) {
                                Text(
                                    text = stringResource(
                                        R.string.home_trend_peak_month,
                                        peak.label,
                                        CurrencyUtils.formatMoney(peak.expenseMinor, uiState.activeChartCurrency)
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            } else {
                val hasAnyDailySpend = uiState.dailySpendTrend.any { it.expenseMinor > 0L }
                if (!hasAnyDailySpend) {
                    val locales = LocalConfiguration.current.locales
                    val activeLocale = if (!locales.isEmpty) locales[0] else Locale.getDefault()
                    Text(
                        text = stringResource(
                            R.string.home_no_expenses_chart,
                            DateUtils.formatMonthDisplay(uiState.monthKey, activeLocale)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = moneyColors.textSecondary
                    )
                } else {
                    DailySpendingTrendChart(points = uiState.dailySpendTrend)
                }
            }
        }
    }
}
