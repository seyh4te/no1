package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CurrencyCode
import com.example.ui.components.DailySpendingTrendChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IncomeVsExpenseBarChart
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.components.MyMoneyCard
import com.example.ui.theme.LocalMoneyColors
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import com.example.viewmodel.StatisticsUiState
import java.util.Locale

@Composable
fun StatisticsScreen(
    uiState: StatisticsUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectCurrency: (CurrencyCode) -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current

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
                .testTag("statistics_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.stats_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.showCurrencySwitch) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CurrencyCode.entries.forEach { code ->
                                FilterChip(
                                    selected = uiState.activeCurrency == code,
                                    onClick = { onSelectCurrency(code) },
                                    label = { Text("${code.name} ${code.symbol}") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MonthSwitcherBar(
                        monthKey = uiState.monthKey,
                        onPrevMonth = onPrevMonth,
                        onNextMonth = onNextMonth
                    )
                }
            }

            // Summary Row: Income, Expense, Net Savings
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            label = stringResource(R.string.home_total_income),
                            value = CurrencyUtils.formatMoney(uiState.monthlyIncomeMinor, uiState.activeCurrency),
                            accent = moneyColors.income,
                            deltaPercent = uiState.incomeDeltaPercent,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            label = stringResource(R.string.home_total_expenses),
                            value = CurrencyUtils.formatMoney(uiState.monthlyExpenseMinor, uiState.activeCurrency),
                            accent = moneyColors.expense,
                            deltaPercent = uiState.expenseDeltaPercent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    MyMoneyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.stats_net_savings),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = moneyColors.textSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = CurrencyUtils.formatMoney(
                                        uiState.netSavingsMinor,
                                        uiState.activeCurrency,
                                        showPlusSign = true
                                    ),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (uiState.netSavingsMinor >= 0L) moneyColors.income else moneyColors.expense
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = stringResource(R.string.stats_savings_rate),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = moneyColors.textSecondary
                                    )
                                    Text(
                                        text = "${uiState.savingsRatePercent}%",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6-Month Income vs Expense Chart
            item {
                MyMoneyCard {
                    Text(
                        text = stringResource(R.string.stats_income_vs_expense),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    IncomeVsExpenseBarChart(points = uiState.monthlyComparison)
                }
            }

            if (!uiState.hasTransactionsThisMonth) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.BarChart,
                        title = stringResource(R.string.home_no_transactions_title),
                        description = stringResource(R.string.stats_empty_desc)
                    )
                }
            } else {
                // Daily Spending Trend
                item {
                    MyMoneyCard {
                        Text(
                            text = stringResource(R.string.stats_spending_trend),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        DailySpendingTrendChart(points = uiState.dailySpendingTrend)
                    }
                }

                // Category Breakdown
                if (uiState.categoryBreakdown.isNotEmpty()) {
                    item {
                        MyMoneyCard {
                            Text(
                                text = stringResource(R.string.stats_category_breakdown),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                uiState.categoryBreakdown.forEach { slice ->
                                    val sliceColor = CategoryIconMapper.adaptiveColor(slice.colorHex, moneyColors.isDark)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(sliceColor.copy(alpha = 0.18f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = CategoryIconMapper.iconFor(slice.iconKey),
                                                    contentDescription = slice.categoryName,
                                                    tint = sliceColor,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = slice.categoryName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${CurrencyUtils.formatMoney(slice.amountMinor, slice.currencyCode)} (${String.format(Locale.US, "%.1f", slice.percentage)}%)",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (slice.percentage / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = sliceColor,
                                            trackColor = moneyColors.cardBorder.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetricCard(
    label: String,
    value: String,
    accent: Color,
    deltaPercent: Int?,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    MyMoneyCard(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = moneyColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (deltaPercent == null) {
            Text(
                text = stringResource(R.string.stats_no_prev_data),
                style = MaterialTheme.typography.labelSmall,
                color = moneyColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            val deltaText = when {
                deltaPercent > 0 -> "+$deltaPercent% ${stringResource(R.string.stats_prev_month_comparison)}"
                deltaPercent < 0 -> "$deltaPercent% ${stringResource(R.string.stats_prev_month_comparison)}"
                else -> stringResource(R.string.stats_no_change)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (deltaPercent >= 0) {
                        Icons.AutoMirrored.Rounded.TrendingUp
                    } else {
                        Icons.AutoMirrored.Rounded.TrendingDown
                    },
                    contentDescription = null,
                    tint = moneyColors.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = moneyColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
