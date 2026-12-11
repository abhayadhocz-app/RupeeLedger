package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.BurnRateMetrics
import com.example.domain.BurnRateStatus
import com.example.domain.CategoryBreakdownItem
import com.example.domain.DayOfWeekSpend
import com.example.domain.PaymentModeSplitItem
import com.example.ui.theme.LedgerTextStyles
import com.example.ui.theme.LocalRupeeColors
import com.example.util.IndianCurrencyFormatter
import kotlin.math.max

@Composable
fun CategoryDonutChart(
    items: List<CategoryBreakdownItem>,
    totalSpent: Double,
    hideAmount: Boolean,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier.size(196.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(184.dp)) {
            val strokePx = 28.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            if (items.isEmpty() || totalSpent <= 0.0) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx)
                )
            } else {
                var startAngle = -90f
                val gapDegrees = if (items.size > 1) 2.5f else 0f
                items.forEach { slice ->
                    val rawSweep = (slice.percentage / 100f) * 360f
                    val sweep = max(1.5f, rawSweep - gapDegrees)
                    drawArc(
                        color = Color(slice.colorHex),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                    startAngle += rawSweep
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Total Spent",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (hideAmount) "₹••••" else IndianCurrencyFormatter.formatCompact(totalSpent),
                style = LedgerTextStyles.cardAmount,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun DayOfWeekBarChart(
    days: List<DayOfWeekSpend>,
    modifier: Modifier = Modifier
) {
    val maxSpend = (days.maxOfOrNull { it.amount } ?: 0.0).coerceAtLeast(1.0)
    val primaryColor = MaterialTheme.colorScheme.primary
    val peakColor = LocalRupeeColors.current.creditCard
    val weekendColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    val weekdayColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(modifier = modifier.fillMaxWidth()) {
        // Value labels above bars
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            days.forEach { day ->
                Text(
                    text = if (day.amount > 0.0) IndianCurrencyFormatter.formatCompact(day.amount) else "–",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (day.isPeak) peakColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (day.isPeak) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
        ) {
            val count = days.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.52f).coerceAtMost(32.dp.toPx())
            val cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())

            // Subtle horizontal guide lines
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { fraction ->
                val y = size.height * fraction
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            days.forEachIndexed { idx, day ->
                val ratio = (day.amount / maxSpend).toFloat().coerceIn(0f, 1f)
                val barHeight = if (day.amount > 0.0) {
                    max(8.dp.toPx(), size.height * ratio * 0.94f)
                } else {
                    4.dp.toPx()
                }
                val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight
                val color = when {
                    day.amount <= 0.0 -> gridColor
                    day.isPeak -> peakColor
                    day.isWeekend -> weekendColor
                    else -> if (ratio > 0.65f) primaryColor else weekdayColor
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = cornerRadius
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            days.forEach { day ->
                Text(
                    text = day.shortLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (day.isPeak) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        day.isPeak -> peakColor
                        day.isWeekend -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun BurnRateComparisonBar(
    burnRate: BurnRateMetrics,
    modifier: Modifier = Modifier
) {
    val rupeeColors = LocalRupeeColors.current
    val spendFraction = (burnRate.incomeSpentPercent / 100f).coerceIn(0f, 1f)
    val daysFraction = (burnRate.monthDaysElapsedPercent / 100f).coerceIn(0f, 1f)

    val spendBarColor = when (burnRate.status) {
        BurnRateStatus.ON_TRACK -> rupeeColors.income
        BurnRateStatus.CAUTION -> rupeeColors.warning
        BurnRateStatus.HIGH_BURN -> rupeeColors.expense
        BurnRateStatus.NO_INCOME -> MaterialTheme.colorScheme.outline
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val markerColor = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Track 1: Monthly Income Spent % with vertical Days Elapsed pace marker
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Income Spent",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${burnRate.incomeSpentPercent.toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = spendBarColor
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            ) {
                val radius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                drawRoundRect(
                    color = trackColor,
                    size = size,
                    cornerRadius = radius
                )
                if (spendFraction > 0f) {
                    drawRoundRect(
                        color = spendBarColor,
                        size = Size(size.width * spendFraction, size.height),
                        cornerRadius = radius
                    )
                }
                // Vertical pace marker indicating % of month elapsed
                val markerX = (size.width * daysFraction).coerceIn(2.dp.toPx(), size.width - 2.dp.toPx())
                drawLine(
                    color = markerColor,
                    start = Offset(markerX, -2.dp.toPx()),
                    end = Offset(markerX, size.height + 2.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Track 2: Days Elapsed in Month %
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Month Elapsed (Day ${burnRate.currentDayOfMonth} of ${burnRate.totalDaysInMonth})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${burnRate.monthDaysElapsedPercent.toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(daysFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                )
            }
        }
    }
}

@Composable
fun PaymentModeSplitBar(
    splits: List<PaymentModeSplitItem>,
    modifier: Modifier = Modifier
) {
    val active = splits.filter { it.amount > 0.0 }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (active.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth()) {
                active.forEach { item ->
                    val weight = (item.percentage / 100f).coerceAtLeast(0.02f)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .padding(end = if (active.size > 1) 1.5.dp else 0.dp)
                            .background(Color(item.colorHex))
                    )
                }
            }
        }
    }
}
