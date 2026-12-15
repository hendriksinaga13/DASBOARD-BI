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

    /**
     * Format nominal ringkas gaya lapangan (mis. "13jt", "1.5JT", "500K", "-3JT") tanpa awalan "Rp "
     * agar 4 metrik + gap muat tajam dalam satu baris di layar HP & poster WhatsApp.
     */
    fun compactFieldAmount(
        value: Double,
        uppercaseSuffix: Boolean = true,
        showPlus: Boolean = false
    ): String {
        if (!value.isFinite()) return "0"
        val sign = when {
            value < -0.5 -> "-"
            showPlus && value > 0.5 -> "+"
            else -> ""
        }
        val absVal = abs(value)
        val mSuf = if (uppercaseSuffix) "M" else "m"
        val jtSuf = if (uppercaseSuffix) "JT" else "jt"
        val kSuf = if (uppercaseSuffix) "K" else "k"

        fun cleanDec1(n: Double): String {
            val rounded = kotlin.math.round(n * 10.0) / 10.0
            return if (rounded % 1.0 == 0.0) {
                rounded.toLong().toString()
            } else {
                String.format(Locale.US, "%.1f", rounded)
            }
        }

        val body = when {
            absVal >= 1_000_000_000.0 -> "${cleanDec1(absVal / 1_000_000_000.0)}$mSuf"
            absVal >= 1_000_000.0 -> "${cleanDec1(absVal / 1_000_000.0)}$jtSuf"
            absVal >= 1_000.0 -> "${cleanDec1(absVal / 1_000.0)}$kSuf"
            else -> absVal.roundToLong().toString()
        }
        return "$sign$body"
    }

    fun fmtDateSlash(isoDate: String): String {
        val clean = isoDate.trim()
        if (clean.length < 10) return clean.ifBlank { "—" }
        val parts = clean.take(10).split('-')
        if (parts.size < 3) return clean
        return "${parts[2]}/${parts[1]}/${parts[0]}"
    }

    fun formatOrderRecency(lastOrderIso: String, daysAgo: Int?): String {
        val clean = lastOrderIso.trim()
        if (clean.isEmpty()) return "Order Terakhir: Belum pernah transaksi"
        val slash = fmtDateSlash(clean)
        return when {
            daysAgo == null -> "Order Terakhir: ($slash)"
            daysAgo <= 0 -> "Order Terakhir: Hari ini ($slash)"
            else -> "Order Terakhir: $daysAgo hari lalu ($slash)"
        }
    }

    private val yearFirstPeriodRegex = Regex("^(?:19|20)\\d{2}[-/\\s]?[Pp]?(\\d{1,2})$")
    private val yearLastPeriodRegex = Regex("^[Pp]?(\\d{1,2})[-/\\s](?:19|20)\\d{2}$")
    private val purePeriodRegex = Regex("^[Pp]?0*(\\d{1,2})(?:\\s*\\(.*\\))?$")

    /**
     * Extracts fiscal period number (1..13) purely from the Periode column text
     * (e.g. "P01", "P1", "01", "1", "2026-1", "2026-01", "2026-P01", "01-2026").
     * Never derives a period from calendar ISO dates.
     */
    fun extractFiscalPeriodNumber(rawPeriode: String?): Int? {
        val trimmed = rawPeriode?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "—" || trimmed == "-") return null

        yearFirstPeriodRegex.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { n ->
            if (n in 1..13) return n
        }
        yearLastPeriodRegex.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { n ->
            if (n in 1..13) return n
        }
        purePeriodRegex.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { n ->
            if (n in 1..13) return n
        }
        // Handle compact YYYYMM like "202601"
        if (trimmed.length == 6 && trimmed.all { it.isDigit() }) {
            val year = trimmed.substring(0, 4).toIntOrNull()
            val num = trimmed.substring(4, 6).toIntOrNull()
            if (year != null && year in 1900..2199 && num != null && num in 1..13) {
                return num
            }
        }
        return null
    }

    /**
     * Normalizes raw values from the LBP Periode column into a single 4-4-5 fiscal code
     * ("P01".."P12"/"P13"). Never falls back to ISO calendar date.
     */
    fun normalizeFiscalPeriod(rawPeriode: String?): String {
        val trimmed = rawPeriode?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "—" || trimmed == "-") return ""
        val num = extractFiscalPeriodNumber(trimmed)
        if (num != null) {
            return String.format(Locale.US, "P%02d", num)
        }
        return trimmed.uppercase(Locale.ROOT)
    }

    private val shortIndoMonths = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )
    private val yearExtractRegex = Regex("""\b(19\d{2}|20\d{2}|21\d{2})\b""")

    fun formatMonthLabel(rawMonth: String): String {
        val trimmed = rawMonth.trim()
        if (trimmed.isEmpty()) return "—"
        val normalized = normalizeFiscalPeriod(trimmed)
        return normalized.ifEmpty { trimmed }
    }

    fun hasMultipleYears(months: List<String>): Boolean {
        val years = months.mapNotNull { extractYearFromMonth(it) }.distinct()
        return years.size > 1
    }

    private fun extractYearFromMonth(rawMonth: String): Int? {
        val trimmed = rawMonth.trim()
        yearExtractRegex.find(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        if (trimmed.length == 6 && trimmed.all { it.isDigit() }) {
            val y = trimmed.substring(0, 4).toIntOrNull()
            if (y != null && y in 1900..2199) return y
        }
        return null
    }

    /**
     * Converts fiscal/month identifiers ("P01".."P12", "2025-01", "12") into compact
     * Indonesian pill labels ("Jan", "Feb", ..., "Des"), optionally appending "'25"
     * when the dataset spans multiple calendar years.
     */
    fun formatShortMonthPillLabel(rawMonth: String, includeYear: Boolean = false): String {
        val trimmed = rawMonth.trim()
        if (trimmed.isEmpty()) return "—"
        val num = extractFiscalPeriodNumber(trimmed)
        val base = when {
            num != null && num in 1..12 -> shortIndoMonths[num - 1]
            num == 13 -> "P13"
            else -> formatMonthLabel(trimmed)
        }
        if (!includeYear) return base
        val year = extractYearFromMonth(trimmed) ?: return base
        val yy = year % 100
        return String.format(Locale.US, "%s '%02d", base, yy)
    }
}
