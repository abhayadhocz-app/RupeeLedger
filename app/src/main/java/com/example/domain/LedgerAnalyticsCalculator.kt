package com.example.domain

import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.CategoryEntity
import com.example.data.local.PaymentMode
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import java.util.Calendar
import kotlin.math.max

enum class AnalyticsTimeRange(val label: String) {
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    LAST_3_MONTHS("Last 3M"),
    CUSTOM("Custom")
}

enum class BurnRateStatus {
    ON_TRACK,
    CAUTION,
    HIGH_BURN,
    NO_INCOME
}

data class DashboardSummary(
    val trueLiquidBalance: Double = 0.0,
    val totalBankBalance: Double = 0.0,
    val cashInHand: Double = 0.0,
    val creditCardOutstanding: Double = 0.0,
    val totalCreditLimit: Double = 0.0,
    val currentMonthIncome: Double = 0.0,
    val currentMonthExpense: Double = 0.0
)

data class BurnRateMetrics(
    val incomeSpentPercent: Float,
    val monthDaysElapsedPercent: Float,
    val currentDayOfMonth: Int,
    val totalDaysInMonth: Int,
    val monthlyIncome: Double,
    val monthlyExpense: Double,
    val status: BurnRateStatus
)

data class CategoryBreakdownItem(
    val category: String,
    val amount: Double,
    val percentage: Float,
    val transactionCount: Int,
    val colorHex: Long
)

data class DayOfWeekSpend(
    val dayIndex: Int, // 0 = Mon .. 6 = Sun
    val shortLabel: String,
    val amount: Double,
    val isWeekend: Boolean,
    val isPeak: Boolean
)

data class UpiMicroSpendMetrics(
    val totalAmount: Double,
    val transactionCount: Int,
    val averageTicket: Double
)

data class PaymentModeSplitItem(
    val label: String,
    val amount: Double,
    val percentage: Float,
    val count: Int,
    val colorHex: Long
)

data class AnalyticsReport(
    val rangeLabel: String,
    val totalIncome: Double,
    val totalExpense: Double,
    val netSaved: Double,
    val savingsRatePercent: Float,
    val burnRate: BurnRateMetrics,
    val categoryBreakdown: List<CategoryBreakdownItem>,
    val dayOfWeekSpending: List<DayOfWeekSpend>,
    val peakDayLabel: String?,
    val weekendVsWeekdayInsight: String,
    val upiMicroSpend: UpiMicroSpendMetrics,
    val paymentModeSplit: List<PaymentModeSplitItem>
)

object LedgerAnalyticsCalculator {

    private val fallbackPalette = listOf(
        0xFF0E7460L,
        0xFFD9922AL,
        0xFF2980B9L,
        0xFF8E44ADL,
        0xFFE67E22L,
        0xFFC0392BL,
        0xFF16A085L,
        0xFF5C6BC0L
    )

    fun calculateDashboardSummary(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): DashboardSummary {
        val totalBank = accounts.filter { it.type == AccountType.BANK }.sumOf { it.balance }
        val totalCash = accounts.filter { it.type == AccountType.CASH }.sumOf { it.balance }
        val totalCcDue = accounts.filter { it.type == AccountType.CREDIT_CARD }.sumOf { it.balance }
        val totalCcLimit = accounts
            .filter { it.type == AccountType.CREDIT_CARD }
            .sumOf { it.creditLimit ?: 0.0 }

        val trueLiquid = (totalBank + totalCash) - totalCcDue

        val (monthStart, monthEnd) = currentMonthBounds(nowMs)
        val monthTxs = transactions.filter { it.timestamp in monthStart..monthEnd }
        val monthIncome = monthTxs
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amount }
        val monthExpense = monthTxs
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amount }

        return DashboardSummary(
            trueLiquidBalance = trueLiquid,
            totalBankBalance = totalBank,
            cashInHand = totalCash,
            creditCardOutstanding = totalCcDue,
            totalCreditLimit = totalCcLimit,
            currentMonthIncome = monthIncome,
            currentMonthExpense = monthExpense
        )
    }

    fun calculateAnalytics(
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        timeRange: AnalyticsTimeRange,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): AnalyticsReport {
        val (startMs, endMs) = resolveTimeBounds(timeRange, customStartMs, customEndMs, nowMs)
        val filtered = transactions.filter { it.timestamp in startMs..endMs }

        val expenses = filtered.filter { it.type == TransactionType.EXPENSE }
        val incomes = filtered.filter { it.type == TransactionType.INCOME }

        val totalIncome = incomes.sumOf { it.amount }
        val totalExpense = expenses.sumOf { it.amount }
        val netSaved = totalIncome - totalExpense
        val savingsRate = if (totalIncome > 0.0) {
            ((netSaved / totalIncome) * 100.0).toFloat()
        } else {
            0f
        }

        // Burn rate is always measured against current calendar month
        val burnRate = calculateBurnRate(transactions, nowMs)

        // Category breakdown (Expenses only — never double-counts transfers or CC bill payments)
        val categoryColorMap = categories.filter { !it.isIncome }.associate { it.name to it.colorHex }
        val groupedByCategory = expenses.groupBy { it.category }
        val breakdown = groupedByCategory.entries
            .mapIndexed { idx, (catName, txs) ->
                val sum = txs.sumOf { it.amount }
                val pct = if (totalExpense > 0.0) ((sum / totalExpense) * 100.0).toFloat() else 0f
                CategoryBreakdownItem(
                    category = catName,
                    amount = sum,
                    percentage = pct,
                    transactionCount = txs.size,
                    colorHex = categoryColorMap[catName] ?: fallbackPalette[idx % fallbackPalette.size]
                )
            }
            .sortedByDescending { it.amount }

        // Day-of-week spending bar chart (Mon = 0 .. Sun = 6)
        val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val dayTotals = DoubleArray(7)
        val cal = Calendar.getInstance()
        for (tx in expenses) {
            cal.timeInMillis = tx.timestamp
            val dow = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                Calendar.SUNDAY -> 6
                else -> 0
            }
            dayTotals[dow] += tx.amount
        }
        val maxDaySpend = dayTotals.maxOrNull() ?: 0.0
        val dayItems = dayTotals.mapIndexed { index, amount ->
            DayOfWeekSpend(
                dayIndex = index,
                shortLabel = dayLabels[index],
                amount = amount,
                isWeekend = index >= 5,
                isPeak = maxDaySpend > 0.0 && amount == maxDaySpend
            )
        }
        val peakDay = dayItems.firstOrNull { it.isPeak }?.shortLabel
        val weekdayAvg = (0..4).sumOf { dayTotals[it] } / 5.0
        val weekendAvg = (5..6).sumOf { dayTotals[it] } / 2.0
        val weekendInsight = when {
            maxDaySpend <= 0.0 -> "Log expenses to uncover your weekly spending rhythm."
            weekendAvg > weekdayAvg * 1.15 -> {
                val pctMore = if (weekdayAvg > 0.0) (((weekendAvg - weekdayAvg) / weekdayAvg) * 100).toInt() else 100
                "Weekend daily spend is $pctMore% higher than weekdays."
            }
            weekdayAvg > weekendAvg * 1.15 -> {
                val pctMore = if (weekendAvg > 0.0) (((weekdayAvg - weekendAvg) / weekendAvg) * 100).toInt() else 100
                "Weekday daily spend is $pctMore% higher than weekends."
            }
            else -> "Your spending stays fairly steady across weekdays and weekends."
        }

        // UPI Micro-Spend Tracker (UPI expenses under ₹200 for the current month or active range)
        val (monthStart, monthEnd) = currentMonthBounds(nowMs)
        val microSource = if (timeRange == AnalyticsTimeRange.THIS_MONTH) {
            expenses
        } else {
            transactions.filter {
                it.type == TransactionType.EXPENSE && it.timestamp in monthStart..monthEnd
            }
        }
        val microTxs = microSource.filter {
            it.paymentMode == PaymentMode.UPI && it.amount < 200.0
        }
        val microTotal = microTxs.sumOf { it.amount }
        val microAvg = if (microTxs.isNotEmpty()) microTotal / microTxs.size else 0.0

        // Payment Mode Split (UPI/Bank vs. Cash vs. Credit Card)
        val upiBankTxs = expenses.filter {
            it.paymentMode == PaymentMode.UPI || it.paymentMode == PaymentMode.BANK_TRANSFER
        }
        val cashTxs = expenses.filter { it.paymentMode == PaymentMode.CASH }
        val ccTxs = expenses.filter { it.paymentMode == PaymentMode.CREDIT_CARD }

        val modeSplits = listOf(
            PaymentModeSplitItem(
                label = "UPI / Bank",
                amount = upiBankTxs.sumOf { it.amount },
                percentage = if (totalExpense > 0.0) ((upiBankTxs.sumOf { it.amount } / totalExpense) * 100.0).toFloat() else 0f,
                count = upiBankTxs.size,
                colorHex = 0xFF0E7460L
            ),
            PaymentModeSplitItem(
                label = "Cash",
                amount = cashTxs.sumOf { it.amount },
                percentage = if (totalExpense > 0.0) ((cashTxs.sumOf { it.amount } / totalExpense) * 100.0).toFloat() else 0f,
                count = cashTxs.size,
                colorHex = 0xFF15803DL
            ),
            PaymentModeSplitItem(
                label = "Credit Card",
                amount = ccTxs.sumOf { it.amount },
                percentage = if (totalExpense > 0.0) ((ccTxs.sumOf { it.amount } / totalExpense) * 100.0).toFloat() else 0f,
                count = ccTxs.size,
                colorHex = 0xFFD9922AL
            )
        )

        return AnalyticsReport(
            rangeLabel = timeRange.label,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netSaved = netSaved,
            savingsRatePercent = savingsRate,
            burnRate = burnRate,
            categoryBreakdown = breakdown,
            dayOfWeekSpending = dayItems,
            peakDayLabel = peakDay,
            weekendVsWeekdayInsight = weekendInsight,
            upiMicroSpend = UpiMicroSpendMetrics(
                totalAmount = microTotal,
                transactionCount = microTxs.size,
                averageTicket = microAvg
            ),
            paymentModeSplit = modeSplits
        )
    }

    private fun calculateBurnRate(
        transactions: List<TransactionEntity>,
        nowMs: Long
    ): BurnRateMetrics {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val currentDay = cal.get(Calendar.DAY_OF_MONTH)
        val totalDays = max(1, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        val daysElapsedPct = (currentDay.toFloat() / totalDays.toFloat()) * 100f

        val (monthStart, monthEnd) = currentMonthBounds(nowMs)
        val monthTxs = transactions.filter { it.timestamp in monthStart..monthEnd }
        val monthIncome = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val monthExpense = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }

        val incomeSpentPct = if (monthIncome > 0.0) {
            ((monthExpense / monthIncome) * 100.0).toFloat()
        } else {
            0f
        }

        val status = when {
            monthIncome <= 0.0 -> BurnRateStatus.NO_INCOME
            incomeSpentPct <= daysElapsedPct -> BurnRateStatus.ON_TRACK
            incomeSpentPct <= daysElapsedPct + 15f -> BurnRateStatus.CAUTION
            else -> BurnRateStatus.HIGH_BURN
        }

        return BurnRateMetrics(
            incomeSpentPercent = incomeSpentPct,
            monthDaysElapsedPercent = daysElapsedPct,
            currentDayOfMonth = currentDay,
            totalDaysInMonth = totalDays,
            monthlyIncome = monthIncome,
            monthlyExpense = monthExpense,
            status = status
        )
    }

    fun currentMonthBounds(nowMs: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val startCal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return startCal.timeInMillis to endCal.timeInMillis
    }

    fun resolveTimeBounds(
        range: AnalyticsTimeRange,
        customStartMs: Long?,
        customEndMs: Long?,
        nowMs: Long
    ): Pair<Long, Long> {
        return when (range) {
            AnalyticsTimeRange.THIS_WEEK -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    firstDayOfWeek = Calendar.MONDAY
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (cal.timeInMillis > nowMs) {
                    cal.add(Calendar.DAY_OF_YEAR, -7)
                }
                cal.timeInMillis to nowMs
            }

            AnalyticsTimeRange.THIS_MONTH -> currentMonthBounds(nowMs)

            AnalyticsTimeRange.LAST_3_MONTHS -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    add(Calendar.MONTH, -2)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                cal.timeInMillis to nowMs
            }

            AnalyticsTimeRange.CUSTOM -> {
                val fallback = currentMonthBounds(nowMs)
                val start = customStartMs ?: fallback.first
                val end = customEndMs ?: fallback.second
                minOf(start, end) to maxOf(start, end)
            }
        }
    }
}
