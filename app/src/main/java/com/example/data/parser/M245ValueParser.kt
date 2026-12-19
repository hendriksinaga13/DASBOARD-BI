package com.example.data.parser

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import kotlin.math.abs

/**
 * Single source of truth for low-level value parsing shared by every importer
 * (LBP/DMP CSV, product master, database transfer).
 *
 * Previously each parser carried its own slightly different copy, which produced
 * inconsistent results for the same input (e.g. "0.500" → 500, "1.5E6" → 15e6,
 * "(-100)" → +100, CTN/KRT packaging ignored by the transaction parser).
 */
object M245ValueParser {

    private val currencyRegex = Regex("(?i)rp|idr|\\s|\u00A0")
    private val scientificRegex = Regex("^[+-]?\\d+(?:[.,]\\d+)?[eE][+-]?\\d+$")
    private val cartonRegex = Regex("(?:CAR|CTN|KRT|KARTON|DUS|BOX)\\s*/\\s*(\\d+(?:[.,]\\d+)?)", RegexOption.IGNORE_CASE)
    private val dmyRegex = Regex("^(\\d{1,2})[/\\-.](\\d{1,2})[/\\-.](\\d{2,4})")
    private val ymdRegex = Regex("^(\\d{4})[/\\-.](\\d{1,2})[/\\-.](\\d{1,2})")

    /**
     * Parses Indonesian/International formatted numbers.
     * Returns [Double.NaN] when the value is blank or unparseable.
     *
     * Rules:
     * - `Rp`, `IDR`, spaces are stripped.
     * - Accounting negatives `(100)` and trailing minus `100-` are negative; `(-100)` stays negative.
     * - Scientific notation (`1.5E6`) is parsed as-is.
     * - Both separators present → the right-most one is the decimal separator.
     * - Single separator repeated (`1.234.567`) → thousands separator.
     * - Single separator with exactly 3 trailing digits (`1.500`) → thousands separator,
     *   except when the integer part is `0` (`0.500` → 0.5).
     */
    fun toNum(raw: String?): Double {
        if (raw.isNullOrBlank()) return Double.NaN
        var s = raw.trim()
        if (s == "-" || s == "—" || s == "–") return Double.NaN
        s = s.replace(currencyRegex, "")
        if (s.isEmpty()) return Double.NaN

        var neg = false
        if (s.startsWith("(") && s.endsWith(")") && s.length > 2) {
            neg = true
            s = s.substring(1, s.length - 1).trim()
        }
        if (s.endsWith("-") && s.length > 1) {
            neg = true
            s = s.dropLast(1)
        }
        if (s.startsWith("-")) {
            neg = true
            s = s.substring(1)
        } else if (s.startsWith("+")) {
            s = s.substring(1)
        }
        if (s.isEmpty()) return Double.NaN

        if (scientificRegex.matches(s)) {
            val n = s.replace(',', '.').toDoubleOrNull() ?: return Double.NaN
            return if (neg) -abs(n) else n
        }

        val hasComma = s.contains(',')
        val hasDot = s.contains('.')
        s = when {
            hasComma && hasDot -> if (s.lastIndexOf(',') > s.lastIndexOf('.')) {
                s.replace(".", "").replace(',', '.')
            } else {
                s.replace(",", "")
            }
            hasComma -> normalizeSingleSeparator(s, ',')
            hasDot -> normalizeSingleSeparator(s, '.')
            else -> s
        }
        val n = s.toDoubleOrNull() ?: return Double.NaN
        if (!n.isFinite()) return Double.NaN
        return if (neg) -abs(n) else n
    }

    private fun normalizeSingleSeparator(s: String, sep: Char): String {
        val parts = s.split(sep)
        if (parts.size > 2) return s.replace(sep.toString(), "")
        val intPart = parts[0]
        val frac = parts.getOrElse(1) { "" }
        // A valid single-separator thousands group MUST have 1..3 leading digits (e.g. 1.500, 150.000).
        // Strings with >3 leading digits before a single separator (e.g. ERP "150000.000") are decimals,
        // NOT thousands separators — treating them as thousands inflates values by 1,000x.
        val isThousands = frac.length == 3 &&
            intPart.length in 1..3 &&
            intPart.trimStart('0').isNotEmpty()
        return if (isThousands) intPart + frac else "$intPart.$frac"
    }

    private val pureWeekRegex = Regex(
        "^(?:(?:week|minggu|mgg|wk|w)\\s*[-:.]?\\s*)?0*(\\d{1,2})(?:[.,]0+)?$",
        RegexOption.IGNORE_CASE
    )

    /**
     * Normalizes raw Week column text purely from the imported Week column (1..53).
     * Ignores 0, blank, or invalid values (returns ""). Never computes ISO weeks from dates.
     */
    fun normalizeWeekColumn(rawWeek: String?): String {
        val trimmed = rawWeek?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "-" || trimmed == "—") return ""
        val n = pureWeekRegex.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: return trimmed
        return if (n in 1..53) "W$n" else ""
    }

    /** Same as [toNum] but returns [fallback] when the value is not finite. */
    fun toNumOr(raw: String?, fallback: Double = 0.0): Double {
        val n = toNum(raw)
        return if (n.isFinite()) n else fallback
    }

    /**
     * Parses `d/m/y`, `d-m-y`, `d.m.y` (2 or 4 digit years) and `y-m-d` variants into ISO `yyyy-MM-dd`.
     * Calendar-invalid dates (e.g. 31/02/2025) are rejected.
     */
    fun parseIsoDate(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val s = raw.trim()
        ymdRegex.find(s)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            val d = m.groupValues[3].toIntOrNull() ?: return null
            return formatIfValid(y, mo, d)
        }
        dmyRegex.find(s)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            var y = m.groupValues[3].toIntOrNull() ?: return null
            if (y < 100) y += 2000
            return formatIfValid(y, mo, d)
        }
        return null
    }

    private fun formatIfValid(y: Int, mo: Int, d: Int): String? {
        if (y !in 1900..2999 || mo !in 1..12 || d < 1) return null
        if (d > daysInMonth(y, mo)) return null
        return String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
    }

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
        else -> 0
    }

    /** Pieces-per-carton factor from packaging text (`CAR/12`, `CTN / 24`, `KRT/6`). NaN if absent. */
    fun parseCartonFactor(kemasan: String?): Double {
        if (kemasan.isNullOrBlank()) return Double.NaN
        val m = cartonRegex.find(kemasan) ?: return Double.NaN
        val f = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return Double.NaN
        return if (f > 0.0) f else Double.NaN
    }

    /** True ISO-8601 week label (`W1`..`W53`) for an ISO day string. Empty when invalid. */
    fun isoWeekLabel(dayIso: String): String {
        val parts = dayIso.split('-')
        if (parts.size < 3) return ""
        val y = parts[0].toIntOrNull() ?: return ""
        val m = parts[1].toIntOrNull() ?: return ""
        val d = parts[2].take(2).toIntOrNull() ?: return ""
        val cal = GregorianCalendar(Locale.ROOT).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            clear()
            set(y, m - 1, d)
        }
        return "W${cal.get(Calendar.WEEK_OF_YEAR)}"
    }

    /** Transaction type: anything starting with `R` (R, RETUR, RTN, Return) is a return. */
    fun isReturnType(raw: String?): Boolean =
        raw?.trim()?.uppercase(Locale.ROOT)?.firstOrNull() == 'R'
}
