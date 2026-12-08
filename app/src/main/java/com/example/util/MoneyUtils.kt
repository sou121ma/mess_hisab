package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object MoneyUtils {
    private val indianSymbols = DecimalFormatSymbols(Locale.ENGLISH)

    fun parseDecimal(input: String): BigDecimal? {
        val cleaned = input.trim().replace(",", "").replace("₹", "")
        if (cleaned.isEmpty()) return null
        return cleaned.toBigDecimalOrNull()
    }

    fun roundDisplay(amount: BigDecimal): BigDecimal {
        return amount.setScale(2, RoundingMode.HALF_UP)
    }

    fun formatRupee(amount: BigDecimal, showDecimalsAlways: Boolean = true): String {
        val rounded = roundDisplay(amount)
        val isNegative = rounded < BigDecimal.ZERO
        val absVal = rounded.abs()
        val formattedNumber = formatIndianNumber(absVal, showDecimalsAlways)
        return if (isNegative) "-₹$formattedNumber" else "₹$formattedNumber"
    }

    fun formatCompactRupee(amount: BigDecimal): String {
        val rounded = roundDisplay(amount)
        val hasFraction = rounded.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) != 0
        return formatRupee(rounded, showDecimalsAlways = hasFraction)
    }

    fun formatSignedBalance(dueAmount: BigDecimal): String {
        val rounded = roundDisplay(dueAmount)
        return when {
            rounded < BigDecimal.ZERO -> "-₹${formatIndianNumber(rounded.abs(), true)} (Get)"
            rounded > BigDecimal.ZERO -> "+₹${formatIndianNumber(rounded, true)} (Pay)"
            else -> "₹0.00 (Settled)"
        }
    }

    fun formatPlainAmount(amount: BigDecimal, showDecimalsAlways: Boolean = true): String {
        val rounded = roundDisplay(amount)
        val isNegative = rounded < BigDecimal.ZERO
        val formatted = formatIndianNumber(rounded.abs(), showDecimalsAlways)
        return if (isNegative) "-$formatted" else formatted
    }

    private fun formatIndianNumber(absAmount: BigDecimal, showDecimalsAlways: Boolean): String {
        val scaled = absAmount.setScale(2, RoundingMode.HALF_UP)
        val wholePart = scaled.toBigInteger().toString()
        val fracPart = scaled.remainder(BigDecimal.ONE).abs()
        val hasFrac = fracPart.compareTo(BigDecimal.ZERO) != 0

        val formattedWhole = if (wholePart.length <= 3) {
            wholePart
        } else {
            val lastThree = wholePart.takeLast(3)
            val rest = wholePart.dropLast(3)
            val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
            "$groupedRest,$lastThree"
        }

        return if (showDecimalsAlways || hasFrac) {
            val df = DecimalFormat(".00", indianSymbols)
            "$formattedWhole${df.format(fracPart)}"
        } else {
            formattedWhole
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.ENGLISH, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.ENGLISH, "%.2f MB", mb)
    }
}
