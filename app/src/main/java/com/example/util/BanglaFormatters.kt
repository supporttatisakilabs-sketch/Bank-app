package com.example.util

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object BanglaFormatters {

    private val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun isBanglaActive(context: Context? = null): Boolean {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) {
            val tag = appLocales[0]?.language ?: "bn"
            return tag.startsWith("bn", ignoreCase = true)
        }
        val sysLang = context?.resources?.configuration?.locales?.get(0)?.language
            ?: Locale.getDefault().language
        return sysLang.startsWith("bn", ignoreCase = true)
    }

    fun toLocalizedDigits(input: String, isBangla: Boolean): String {
        if (!isBangla) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(banglaDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = banglaDigits.indexOf(ch)
            if (idx >= 0) sb.append(('0'.code + idx).toChar()) else sb.append(ch)
        }
        return sb.toString()
    }

    /**
     * Formats numbers using Bangladeshi comma grouping (e.g., 12,34,567.89)
     * and converts digits to Bengali (০-৯) when Bangla is active.
     */
    fun formatBangladeshiNumber(value: Double, isBangla: Boolean, decimals: Int = 0): String {
        val negative = value < 0
        val absVal = abs(value)
        val factor = when (decimals) {
            1 -> 10.0
            2 -> 100.0
            else -> 1.0
        }
        val scaled = (absVal * factor).roundToLong()
        val integerPart = scaled / factor.toLong()
        val fractionPart = scaled % factor.toLong()

        val intStr = integerPart.toString()
        val grouped = if (intStr.length <= 3) {
            intStr
        } else {
            val lastThree = intStr.takeLast(3)
            val rest = intStr.dropLast(3)
            val restGrouped = rest.reversed().chunked(2).joinToString(",").reversed()
            "$restGrouped,$lastThree"
        }

        val withDecimal = if (decimals > 0) {
            val fracStr = fractionPart.toString().padStart(decimals, '0')
            "$grouped.$fracStr"
        } else {
            grouped
        }
        val signed = if (negative) "-$withDecimal" else withDecimal
        return toLocalizedDigits(signed, isBangla)
    }

    fun formatTaka(value: Double, isBangla: Boolean, showDecimals: Boolean = false): String {
        val decimals = if (showDecimals) 2 else 0
        return "৳ ${formatBangladeshiNumber(value, isBangla, decimals)}"
    }

    fun formatPercent(value: Double, isBangla: Boolean): String {
        val formatted = String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        return toLocalizedDigits(formatted, isBangla)
    }

    fun formatInt(value: Int, isBangla: Boolean): String {
        return toLocalizedDigits(value.toString(), isBangla)
    }

    fun formatDate(epochMillis: Long, isBangla: Boolean): String {
        val locale = if (isBangla) Locale("bn", "BD") else Locale.ENGLISH
        val sdf = SimpleDateFormat("dd MMM yyyy", locale)
        val raw = sdf.format(Date(epochMillis))
        return toLocalizedDigits(raw, isBangla)
    }

    fun formatShortDate(epochMillis: Long, isBangla: Boolean): String {
        val locale = if (isBangla) Locale("bn", "BD") else Locale.ENGLISH
        val sdf = SimpleDateFormat("dd MMM", locale)
        val raw = sdf.format(Date(epochMillis))
        return toLocalizedDigits(raw, isBangla)
    }

    fun monthKey(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }
}
