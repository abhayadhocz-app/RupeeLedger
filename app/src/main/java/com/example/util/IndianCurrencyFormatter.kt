package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object IndianCurrencyFormatter {

    /**
     * Formats a Rupee amount using strict Indian numbering system grouping:
     * e.g., 124500.0 -> "₹1,24,500.00", -4500.5 -> "-₹4,500.50"
     */
    fun formatInr(
        amount: Double,
        showPlusSign: Boolean = false,
        hideAmount: Boolean = false,
        includeDecimals: Boolean = true
    ): String {
        if (hideAmount) return "₹••••••"

        val isNegative = amount < -0.0001
        val absValue = abs(amount)
        val totalPaise = (absValue * 100.0).roundToLong()
        val rupees = totalPaise / 100L
        val paise = (totalPaise % 100L).toInt()

        val groupedRupees = formatIndianInteger(rupees)
        val signPrefix = when {
            isNegative -> "-"
            showPlusSign && totalPaise > 0L -> "+"
            else -> ""
        }

        return if (includeDecimals) {
            "$signPrefix₹$groupedRupees.${String.format(Locale.US, "%02d", paise)}"
        } else {
            "$signPrefix₹$groupedRupees"
        }
    }

    /**
     * Compact Indian currency formatter for chart labels: ₹1.2Cr, ₹4.5L, ₹12.4k, ₹850
     */
    fun formatCompact(amount: Double): String {
        val absVal = abs(amount)
        val sign = if (amount < -0.0001) "-" else ""
        return when {
            absVal >= 1_00_00_000.0 -> "${sign}₹${trimZeros(absVal / 1_00_00_000.0)}Cr"
            absVal >= 1_00_000.0 -> "${sign}₹${trimZeros(absVal / 1_00_000.0)}L"
            absVal >= 1_000.0 -> "${sign}₹${trimZeros(absVal / 1_000.0)}k"
            else -> "${sign}₹${absVal.roundToLong()}"
        }
    }

    private fun trimZeros(value: Double): String {
        val formatted = String.format(Locale.US, "%.1f", value)
        return if (formatted.endsWith(".0")) formatted.dropLast(2) else formatted
    }

    internal fun formatIndianInteger(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits

        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val sb = StringBuilder()

        var i = remaining.length % 2
        if (i > 0) {
            sb.append(remaining.substring(0, i))
            sb.append(',')
        }
        while (i < remaining.length) {
            sb.append(remaining.substring(i, i + 2))
            sb.append(',')
            i += 2
        }
        sb.append(lastThree)
        return sb.toString()
    }

    fun formatDateHeader(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val targetCal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }

        val sameYear = targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
        val dayDiff = nowCal.get(Calendar.DAY_OF_YEAR) - targetCal.get(Calendar.DAY_OF_YEAR)

        return when {
            sameYear && dayDiff == 0 -> "Today"
            sameYear && dayDiff == 1 -> "Yesterday"
            sameYear -> SimpleDateFormat("EEE, dd MMM", Locale.ENGLISH).format(Date(timestampMs))
            else -> SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(timestampMs))
        }
    }

    fun formatShortDate(timestampMs: Long): String {
        return SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(timestampMs))
    }

    fun formatTime(timestampMs: Long): String {
        return SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(timestampMs))
    }

    fun formatDateTime(timestampMs: Long): String {
        return SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(timestampMs))
    }
}
