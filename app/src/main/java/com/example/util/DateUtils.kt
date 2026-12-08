package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateUtils {
    const val DAY_MILLIS = 86_400_000L
    private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")

    fun todayUtcMidnight(): Long {
        val local = Calendar.getInstance()
        return utcMidnight(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun utcMidnight(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
        val cal = Calendar.getInstance(utcTimeZone)
        cal.clear()
        cal.set(year, monthZeroBased, dayOfMonth, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun normalizeToUtcMidnight(utcMillis: Long): Long {
        val cal = Calendar.getInstance(utcTimeZone)
        cal.timeInMillis = utcMillis
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return utcMidnight(year, month, day)
    }

    fun firstDayOfCurrentMonthUtc(): Long {
        val local = Calendar.getInstance()
        return utcMidnight(local.get(Calendar.YEAR), local.get(Calendar.MONTH), 1)
    }

    fun lastDayOfCurrentMonthUtc(): Long {
        val local = Calendar.getInstance()
        val lastDay = local.getActualMaximum(Calendar.DAY_OF_MONTH)
        return utcMidnight(local.get(Calendar.YEAR), local.get(Calendar.MONTH), lastDay)
    }

    fun addDays(utcMillis: Long, days: Int): Long {
        val cal = Calendar.getInstance(utcTimeZone)
        cal.timeInMillis = normalizeToUtcMidnight(utcMillis)
        cal.add(Calendar.DAY_OF_MONTH, days)
        return cal.timeInMillis
    }

    fun endOfMonthFor(utcMillis: Long): Long {
        val cal = Calendar.getInstance(utcTimeZone)
        cal.timeInMillis = normalizeToUtcMidnight(utcMillis)
        val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, lastDay)
        return cal.timeInMillis
    }

    fun currentMonthYear(): String {
        val sdf = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH)
        return sdf.format(Date())
    }

    fun currentDateDash(): String {
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH)
        return sdf.format(Date())
    }

    fun formatSlashDate(utcMillis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH)
        sdf.timeZone = utcTimeZone
        return sdf.format(Date(utcMillis))
    }

    fun formatShortDate(utcMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM", Locale.ENGLISH)
        sdf.timeZone = utcTimeZone
        return sdf.format(Date(utcMillis))
    }

    fun formatMediumDate(utcMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        sdf.timeZone = utcTimeZone
        return sdf.format(Date(utcMillis))
    }

    fun formatTimestamp(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        return sdf.format(Date(millis))
    }

    fun formatPeriodRange(startUtc: Long, endUtc: Long): String {
        val startCal = Calendar.getInstance(utcTimeZone).apply { timeInMillis = startUtc }
        val endCal = Calendar.getInstance(utcTimeZone).apply { timeInMillis = endUtc }
        return if (startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR)) {
            "${formatShortDate(startUtc)} – ${formatMediumDate(endUtc)}"
        } else {
            "${formatMediumDate(startUtc)} – ${formatMediumDate(endUtc)}"
        }
    }

    fun bengaliDayName(utcMillis: Long): String {
        val cal = Calendar.getInstance(utcTimeZone).apply { timeInMillis = utcMillis }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "রবিবার"
            Calendar.MONDAY -> "সোমবার"
            Calendar.TUESDAY -> "মঙ্গলবার"
            Calendar.WEDNESDAY -> "বুধবার"
            Calendar.THURSDAY -> "বৃহস্পতিবার"
            Calendar.FRIDAY -> "শুক্রবার"
            Calendar.SATURDAY -> "শনিবার"
            else -> ""
        }
    }

    fun formatDateWithBengaliDay(utcMillis: Long): String {
        return "${formatSlashDate(utcMillis)} (${bengaliDayName(utcMillis)})"
    }

    fun isWithinRange(dateUtc: Long, startUtc: Long, endUtc: Long): Boolean {
        val d = normalizeToUtcMidnight(dateUtc)
        return d in normalizeToUtcMidnight(startUtc)..normalizeToUtcMidnight(endUtc)
    }

    fun rangesOverlap(start1: Long, end1: Long, start2: Long, end2: Long): Boolean {
        val s1 = normalizeToUtcMidnight(start1)
        val e1 = normalizeToUtcMidnight(end1)
        val s2 = normalizeToUtcMidnight(start2)
        val e2 = normalizeToUtcMidnight(end2)
        return s1 <= e2 && s2 <= e1
    }
}
