package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object M245Formatters {
    private val idSymbols = DecimalFormatSymbols(Locale("id", "ID")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    private val intFmt = DecimalFormat("#,##0", idSymbols)
    private val dec1Fmt = DecimalFormat("#,##0.0", idSymbols)

    fun compactRp(value: Double, withPrefix: Boolean = true): String {
        if (!value.isFinite()) return "—"
        val sign = if (value < 0) "-" else ""
        val prefix = if (withPrefix) "Rp " else ""
        val absVal = abs(value)
        val formatted = when {
            absVal >= 1_000_000_000.0 -> "${dec1Fmt.format(absVal / 1_000_000_000.0)} M"
            absVal >= 1_000_000.0 -> "${dec1Fmt.format(absVal / 1_000_000.0)} jt"
            absVal >= 1_000.0 -> "${dec1Fmt.format(absVal / 1_000.0)} rb"
            else -> intFmt.format(absVal.roundToLong())
        }
        return "$sign$prefix$formatted"
    }

    fun fullRp(value: Double): String {
        if (!value.isFinite()) return "—"
        val sign = if (value < 0) "-" else ""
        return "${sign}Rp ${intFmt.format(abs(value).roundToLong())}"
    }

    fun fmtKtn(value: Double, withSuffix: Boolean = true): String {
        if (!value.isFinite()) return "0,0"
        val suffix = if (withSuffix) " ktn" else ""
        return "${dec1Fmt.format(value)}$suffix"
    }

    fun fmtInt(value: Int): String = intFmt.format(value.toLong())

    fun fmtDec1(value: Double): String = if (value.isFinite()) dec1Fmt.format(value) else "0,0"

    fun pct(value: Double): String {
        if (!value.isFinite()) return "0,0%"
        return "${dec1Fmt.format(value)}%"
    }

    fun signedPct(value: Double): String {
        if (!value.isFinite()) return "0,0%"
        val plus = if (value > 0) "+" else ""
        return "$plus${dec1Fmt.format(value)}%"
    }

    fun fmtBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "${dec1Fmt.format(kb)} KB"
        val mb = kb / 1024.0
        return "${dec1Fmt.format(mb)} MB"
    }

    fun fmtDateId(isoDate: String): String {
        if (isoDate.length < 10) return isoDate.ifBlank { "—" }
        val parts = isoDate.take(10).split('-')
        if (parts.size < 3) return isoDate
        val months = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
            "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
        )
        val m = parts[1].toIntOrNull() ?: return isoDate
        val mName = if (m in 1..12) months[m - 1] else parts[1]
        return "${parts[2]} $mName ${parts[0]}"
    }

    fun formatMonthLabel(rawMonth: String): String {
        val trimmed = rawMonth.trim()
        val n = trimmed.toIntOrNull()
        val months = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
            "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
        )
        if (n != null && n in 1..12) {
            return "P$n (${months[n - 1]})"
        }
        return trimmed
    }
}
