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

    private val yearFirstPeriodRegex = Regex("^(?:19|20)\\d{2}[-/\\s]?[Pp]?0*(\\d{1,2})(?:[.,]0+)?$")
    private val yearLastPeriodRegex = Regex("^[Pp]?0*(\\d{1,2})[-/\\s](?:19|20)\\d{2}$")
    private val purePeriodRegex = Regex(
        "^(?:(?:periode|period|prd|per|bln|bulan|p)\\s*[-:.]?\\s*)?0*(\\d{1,2})(?:[.,]0+)?(?:\\s*\\(.*\\))?$",
        RegexOption.IGNORE_CASE
    )
    private val shortIndoMonths = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )
    private val monthNameToPeriod: Map<String, Int> = mapOf(
        "jan" to 1, "januari" to 1, "january" to 1,
        "feb" to 2, "februari" to 2, "february" to 2,
        "mar" to 3, "maret" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "mei" to 5, "may" to 5,
        "jun" to 6, "juni" to 6, "june" to 6,
        "jul" to 7, "juli" to 7, "july" to 7,
        "agu" to 8, "ags" to 8, "agustus" to 8, "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "okt" to 10, "oktober" to 10, "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "des" to 12, "desember" to 12, "dec" to 12, "december" to 12
    )
    private val yearExtractRegex = Regex("""\b(19\d{2}|20\d{2}|21\d{2})\b""")

    /**
     * Extracts fiscal period number strictly in 1..12 purely from the Periode column text
     * (e.g. "1", "1.0", "01", "P1", "P01", "Periode 1", "Jan", "2026-01").
     * Value 0, blank, or values outside 1..12 are ignored (returns null).
     * Never derives a period from calendar/ISO dates.
     */
    fun extractFiscalPeriodNumber(rawPeriode: String?): Int? {
        val trimmed = rawPeriode?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "—" || trimmed == "-") return null

        monthNameToPeriod[trimmed.lowercase(Locale.ROOT)]?.let { return it }

        yearFirstPeriodRegex.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { n ->
            return if (n in 1..12) n else null
        }
        yearLastPeriodRegex.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { n ->
            return if (n in 1..12) n else null
        }
        purePeriodRegex.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { n ->
            return if (n in 1..12) n else null
        }
        // Handle compact YYYYMM like "202601"
        if (trimmed.length == 6 && trimmed.all { it.isDigit() }) {
            val year = trimmed.substring(0, 4).toIntOrNull()
            val num = trimmed.substring(4, 6).toIntOrNull()
            if (year != null && year in 1900..2199 && num != null && num in 1..12) {
                return num
            }
        }
        return null
    }

    /**
     * Normalizes raw values from the LBP Periode column into canonical internal codes "P01".."P12".
     * Returns empty string "" for period 0, blank, or non-1..12 values (ignored as non-period data).
     * Never falls back to calendar/ISO dates.
     */
    fun normalizeFiscalPeriod(rawPeriode: String?): String {
        val num = extractFiscalPeriodNumber(rawPeriode) ?: return ""
        return String.format(Locale.US, "P%02d", num)
    }

    /** Human-readable month name ("Jan".."Des") for period numbers 1..12. */
    fun formatPeriodNumberLabel(periodNum: Int?): String {
        if (periodNum == null || periodNum !in 1..12) return "—"
        return shortIndoMonths[periodNum - 1]
    }

    /**
     * Formats a period code ("P01".."P12", "1".."12") as human-readable "Jan".."Des".
     */
    fun formatMonthLabel(rawMonth: String): String {
        val trimmed = rawMonth.trim()
        if (trimmed.isEmpty()) return "—"
        val num = extractFiscalPeriodNumber(trimmed) ?: return trimmed
        return shortIndoMonths[num - 1]
    }

    /**
     * Formats a set/collection of active period codes into a compact human-readable label:
     * e.g. ["P10"] -> "Okt", ["P01","P02","P03"] -> "Jan–Mar", ["P01","P03","P05"] -> "Jan, Mar, Mei".
     */
    fun formatActivePeriodsSummary(periods: Collection<String>): String {
        val nums = periods.mapNotNull { extractFiscalPeriodNumber(it) }.distinct().sorted()
        if (nums.isEmpty()) return "—"
        if (nums.size == 1) return shortIndoMonths[nums.first() - 1]
        val isContiguous = nums.zipWithNext().all { (a, b) -> b == a + 1 }
        if (isContiguous) {
            return "${shortIndoMonths[nums.first() - 1]}–${shortIndoMonths[nums.last() - 1]}"
        }
        return if (nums.size <= 3) {
            nums.joinToString(", ") { shortIndoMonths[it - 1] }
        } else {
            "${nums.size} Periode (${shortIndoMonths[nums.first() - 1]}–${shortIndoMonths[nums.last() - 1]})"
        }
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
     * Converts fiscal period identifiers ("P01".."P12", "1".."12") into human-readable
     * Indonesian pill labels ("Jan", "Feb", ..., "Des").
     */
    fun formatShortMonthPillLabel(rawMonth: String, includeYear: Boolean = false): String {
        val trimmed = rawMonth.trim()
        if (trimmed.isEmpty()) return "—"
        val num = extractFiscalPeriodNumber(trimmed)
        val base = if (num != null && num in 1..12) {
            shortIndoMonths[num - 1]
        } else {
            formatMonthLabel(trimmed)
        }
        if (!includeYear) return base
        val year = extractYearFromMonth(trimmed) ?: return base
        val yy = year % 100
        return String.format(Locale.US, "%s '%02d", base, yy)
    }
}
