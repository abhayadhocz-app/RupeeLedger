package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AnalyticsTimeRange
import com.example.domain.BurnRateStatus
import com.example.ui.LedgerUiState
import com.example.ui.components.BurnRateComparisonBar
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.DayOfWeekBarChart
import com.example.ui.components.PaymentModeSplitBar
import com.example.ui.theme.LedgerTextStyles
import com.example.ui.theme.LocalRupeeColors
import com.example.util.IndianCurrencyFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    uiState: LedgerUiState,
    onSelectRange: (AnalyticsTimeRange) -> Unit,
    onSelectCustomRange: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val report = uiState.analytics
    val rupeeColors = LocalRupeeColors.current
    var showCustomPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("analytics_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Title + Time Range Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Spending Analytics",
                    style = MaterialTheme.typography.headlineMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalyticsTimeRange.entries.forEach { range ->
                        val isSelected = uiState.selectedAnalyticsRange == range
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (range == AnalyticsTimeRange.CUSTOM) {
                                    showCustomPicker = true
                                } else {
                                    onSelectRange(range)
                                }
                            },
                            label = { Text(range.label, maxLines = 1) },
                            modifier = Modifier.testTag("analytics_range_${range.name.lowercase()}")
                        )
                    }
                }
                if (uiState.selectedAnalyticsRange == AnalyticsTimeRange.CUSTOM &&
                    uiState.customStartMs != null && uiState.customEndMs != null
                ) {
                    Text(
                        text = "Custom: ${IndianCurrencyFormatter.formatShortDate(uiState.customStartMs)} – ${IndianCurrencyFormatter.formatShortDate(uiState.customEndMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 1. Income vs. Expense Summary Card
        item {
            AnalyticsCard(title = "Income vs. Expense", icon = Icons.Rounded.TrendingUp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricBlock(
                        label = "Total Income",
                        value = IndianCurrencyFormatter.formatInr(report.totalIncome, hideAmount = uiState.hideBalances),
                        color = rupeeColors.income,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBlock(
                        label = "Total Spent",
                        value = IndianCurrencyFormatter.formatInr(report.totalExpense, hideAmount = uiState.hideBalances),
                        color = rupeeColors.expense,
                        alignment = Alignment.End,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = rupeeColors.cardBorder.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Net Saved",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = IndianCurrencyFormatter.formatInr(
                                report.netSaved,
                                showPlusSign = true,
                                hideAmount = uiState.hideBalances
                            ),
                            style = LedgerTextStyles.cardAmount,
                            color = if (report.netSaved >= 0.0) rupeeColors.income else rupeeColors.expense
                        )
                    }

                    val rateColor = when {
                        report.totalIncome <= 0.0 -> MaterialTheme.colorScheme.onSurfaceVariant
                        report.savingsRatePercent >= 25f -> rupeeColors.income
                        report.savingsRatePercent >= 10f -> rupeeColors.warning
                        else -> rupeeColors.expense
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = rateColor.copy(alpha = 0.14f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Savings Rate",
                                style = MaterialTheme.typography.labelSmall,
                                color = rateColor
                            )
                            Text(
                                text = if (report.totalIncome > 0.0) {
                                    "${String.format(Locale.US, "%.1f", report.savingsRatePercent)}%"
                                } else "—",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = rateColor
                            )
                        }
                    }
                }
            }
        }

        // 2. Monthly Burn Rate Indicator
        item {
            val burn = report.burnRate
            val (badgeText, badgeColor) = when (burn.status) {
                BurnRateStatus.ON_TRACK -> "On Track" to rupeeColors.income
                BurnRateStatus.CAUTION -> "Slightly Ahead" to rupeeColors.warning
                BurnRateStatus.HIGH_BURN -> "High Burn" to rupeeColors.expense
                BurnRateStatus.NO_INCOME -> "Log Income" to MaterialTheme.colorScheme.onSurfaceVariant
            }

            AnalyticsCard(
                title = "Monthly Burn Rate",
                icon = Icons.Rounded.LocalFireDepartment,
                badgeText = badgeText,
                badgeColor = badgeColor
            ) {
                BurnRateComparisonBar(burnRate = burn)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = when (burn.status) {
                        BurnRateStatus.NO_INCOME ->
                            "Log this month's income to track your burn rate against the calendar."
                        BurnRateStatus.ON_TRACK ->
                            "Great discipline! You have spent ${burn.incomeSpentPercent.toInt()}% of monthly income with ${burn.monthDaysElapsedPercent.toInt()}% of the month elapsed."
                        BurnRateStatus.CAUTION ->
                            "Spending (${burn.incomeSpentPercent.toInt()}%) is slightly outpacing days elapsed (${burn.monthDaysElapsedPercent.toInt()}%). Watch discretionary spends."
                        BurnRateStatus.HIGH_BURN ->
                            "High burn alert: ${burn.incomeSpentPercent.toInt()}% of monthly income is spent while only ${burn.monthDaysElapsedPercent.toInt()}% of the month has passed."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. Category Breakdown (Donut + Sorted List)
        item {
            AnalyticsCard(title = "Category Breakdown", icon = Icons.Rounded.PieChart) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CategoryDonutChart(
                        items = report.categoryBreakdown,
                        totalSpent = report.totalExpense,
                        hideAmount = uiState.hideBalances
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (report.categoryBreakdown.isEmpty()) {
                    Text(
                        text = "No expenses logged in this time range yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        report.categoryBreakdown.forEach { slice ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(slice.colorHex))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = slice.category,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${slice.transactionCount} txn${if (slice.transactionCount == 1) "" else "s"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = IndianCurrencyFormatter.formatInr(
                                            slice.amount,
                                            hideAmount = uiState.hideBalances,
                                            includeDecimals = false
                                        ),
                                        style = LedgerTextStyles.rowAmount
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", slice.percentage)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Day-of-Week Spending Bar Chart
        item {
            AnalyticsCard(
                title = "Day-of-Week Spending",
                icon = Icons.Rounded.CalendarMonth,
                badgeText = report.peakDayLabel?.let { "Peak: $it" },
                badgeColor = rupeeColors.creditCard
            ) {
                DayOfWeekBarChart(days = report.dayOfWeekSpending)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = report.weekendVsWeekdayInsight,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 5. UPI Micro-Spend Tracker (< ₹200)
        item {
            val micro = report.upiMicroSpend
            AnalyticsCard(
                title = "UPI Micro-Spend Tracker (< ₹200)",
                icon = Icons.Rounded.Bolt,
                badgeText = "${micro.transactionCount} txns",
                badgeColor = MaterialTheme.colorScheme.primary
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Monthly Small UPI Leaks",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = IndianCurrencyFormatter.formatInr(
                                micro.totalAmount,
                                hideAmount = uiState.hideBalances
                            ),
                            style = LedgerTextStyles.cardAmount,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Avg. Ticket",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = IndianCurrencyFormatter.formatInr(
                                micro.averageTicket,
                                hideAmount = uiState.hideBalances,
                                includeDecimals = false
                            ),
                            style = LedgerTextStyles.rowAmount
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tracks small everyday UPI taps under ₹200 (chai, snacks, auto, quick buys) so hidden leaks stay visible.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 6. Payment Mode Split (UPI/Bank vs. Cash vs. Credit Card)
        item {
            AnalyticsCard(title = "Payment Mode Split", icon = Icons.Rounded.PieChart) {
                PaymentModeSplitBar(splits = report.paymentModeSplit)
                Spacer(modifier = Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    report.paymentModeSplit.forEach { split ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(split.colorHex))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${split.label} (${split.count})",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = IndianCurrencyFormatter.formatInr(
                                    split.amount,
                                    hideAmount = uiState.hideBalances,
                                    includeDecimals = false
                                ),
                                style = LedgerTextStyles.rowAmount
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${split.percentage.toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomPicker) {
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = uiState.customStartMs,
            initialSelectedEndDateMillis = uiState.customEndMs
        )
        DatePickerDialog(
            onDismissRequest = { showCustomPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = state.selectedStartDateMillis
                        val e = state.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            onSelectCustomRange(s, e + 86_399_999L)
                        }
                        showCustomPicker = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomPicker = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = state, modifier = Modifier.height(460.dp))
        }
    }
}

@Composable
private fun AnalyticsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeText: String? = null,
    badgeColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalRupeeColors.current.cardBorder.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = badgeColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun MetricBlock(
    label: String,
    value: String,
    color: Color,
    alignment: Alignment.Horizontal = Alignment.Start,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = LedgerTextStyles.cardAmount,
            color = color
        )
    }
}
