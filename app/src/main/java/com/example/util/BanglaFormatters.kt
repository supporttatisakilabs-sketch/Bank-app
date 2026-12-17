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
        val factor = if (showDecimals) 100.0 else 1.0
        val roundedAbs = (abs(value) * factor).roundToLong()
        val isNegative = value < 0.0 && roundedAbs > 0L
        val formattedAbs = formatBangladeshiNumber(abs(value), isBangla, decimals)
        return if (isNegative) "-৳ $formattedAbs" else "৳ $formattedAbs"
    }

    fun formatTakaMaybeMasked(
        value: Double,
        isBangla: Boolean,
        hideBalances: Boolean,
        showDecimals: Boolean = false
    ): String {
        return if (hideBalances) "৳ ••••••" else formatTaka(value, isBangla, showDecimals)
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

    fun formatDateTime(epochMillis: Long, isBangla: Boolean): String {
        val locale = if (isBangla) Locale("bn", "BD") else Locale.ENGLISH
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", locale)
        val raw = sdf.format(Date(epochMillis))
        return toLocalizedDigits(raw, isBangla)
    }

    fun formatByteSize(bytes: Long, isBangla: Boolean): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> toLocalizedDigits("$safe B", isBangla)
            safe < 1024L * 1024L -> {
                val kb = String.format(Locale.US, "%.1f KB", safe / 1024.0)
                toLocalizedDigits(kb, isBangla)
            }
            else -> {
                val mb = String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
                toLocalizedDigits(mb, isBangla)
            }
        }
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

    fun formatMonthYear(epochMillis: Long, isBangla: Boolean): String {
        val locale = if (isBangla) Locale("bn", "BD") else Locale.ENGLISH
        val sdf = SimpleDateFormat("MMM yyyy", locale)
        return toLocalizedDigits(sdf.format(Date(epochMillis)), isBangla)
    }

    /**
     * Normalizes user-entered account number (4..32 digits, ASCII letters, or hyphens)
     * matching Firestore validation rules without truncating full account numbers.
     */
    fun sanitizeAccountNumber(raw: String): String {
        val cleaned = toAsciiDigits(raw)
            .trim()
            .filter { it.isDigit() || it in 'A'..'Z' || it in 'a'..'z' || it == '-' }
            .take(32)
        return if (cleaned.length >= 4) cleaned else cleaned.padStart(4, '0')
    }

    /**
     * Extracts the trailing 4 digits (or characters) for safe masked display on cards & SMS matching.
     */
    fun maskedLast4(rawAccountNumber: String): String {
        val ascii = toAsciiDigits(rawAccountNumber).trim()
        val digitsOnly = ascii.filter { it.isDigit() }
        val source = if (digitsOnly.length >= 4) digitsOnly else ascii.filter { it != '-' }
        return source.takeLast(4).padStart(4, '0')
    }

    /**
     * Formats total tenure months into human-readable Years + Months breakdown (e.g., "৫ বছর (৬০ মাস)").
     */
    fun formatTenureYearsMonths(totalMonths: Int, isBangla: Boolean): String {
        val safeMonths = totalMonths.coerceAtLeast(0)
        val years = safeMonths / 12
        val remMonths = safeMonths % 12
        return if (isBangla) {
            when {
                years > 0 && remMonths > 0 ->
                    "${formatInt(years, true)} বছর ${formatInt(remMonths, true)} মাস (${formatInt(safeMonths, true)} মাস)"
                years > 0 ->
                    "${formatInt(years, true)} বছর (${formatInt(safeMonths, true)} মাস)"
                else ->
                    "${formatInt(safeMonths, true)} মাস"
            }
        } else {
            when {
                years > 0 && remMonths > 0 ->
                    "$years yr${if (years > 1) "s" else ""} $remMonths mo${if (remMonths > 1) "s" else ""} ($safeMonths mos)"
                years > 0 ->
                    "$years year${if (years > 1) "s" else ""} ($safeMonths months)"
                else ->
                    "$safeMonths month${if (safeMonths == 1) "" else "s"}"
            }
        }
    }
}


