package com.example.domain

import com.example.data.local.TransactionEntity
import java.util.Locale

/**
 * Canonical business math shared by every engine (Beranda, Overview, Outlet, Must-Have,
 * Target/Insentif, Insight, Laporan Salesman, exports).
 *
 * Standard (approved in audit): **Omset = Neto** = `total` (amount − disc − disc1kh − pro),
 * signed negative for returns (`tt == "R"`). Gross faktur and returns are reported separately.
 */
object M245CanonicalMath {

    private val digitsRegex = Regex("\\d+")
    private val ymRegex = Regex("^(\\d{4})[-/.]?(\\d{1,2})$")
    private val myRegex = Regex("^(\\d{1,2})[-/.](\\d{4})$")
    private val weekRegex = Regex("(?:(\\d{4})\\s*-?\\s*)?[Ww](?:eek)?\\s*-?\\s*(\\d{1,2})")

    /** Signed Neto omset of a single transaction row. */
    fun netOmset(r: TransactionEntity): Double {
        val t = r.total
        if (t.isFinite() && (t != 0.0 || r.amount == 0.0)) return t
        val a = if (r.amount.isFinite()) r.amount else 0.0
        return if (isReturn(r)) -a else a
    }

    /** Gross faktur value (only F rows, before discount). */
    fun grossFaktur(r: TransactionEntity): Double =
        if (isReturn(r)) 0.0 else (if (r.amount.isFinite()) r.amount else 0.0)

    /** Absolute Neto value of a return row (0 for F rows). */
    fun returnValue(r: TransactionEntity): Double =
        if (isReturn(r)) kotlin.math.abs(netOmset(r)) else 0.0

    /** Signed carton quantity (negative for returns). */
    fun netCarton(r: TransactionEntity): Double {
        val c = r.netCarton
        if (c.isFinite() && (c != 0.0 || r.qtyCarton == 0.0)) return c
        return if (isReturn(r)) -r.qtyCarton else r.qtyCarton
    }

    fun isReturn(r: TransactionEntity): Boolean = r.tt.equals("R", ignoreCase = true)

    fun isSale(r: TransactionEntity): Boolean = !isReturn(r)

    /** Invoice numbers that represent a real document (blank / "-" placeholders excluded). */
    fun isRealInvoice(invoice: String?): Boolean {
        val v = invoice?.trim().orEmpty()
        return v.isNotEmpty() && v != "-" && v != "—"
    }

    /**
     * One identity for an outlet across LBP and DMP: the outlet number when present,
     * otherwise the normalised outlet name. LBP stores `"no|name"` and DMP stores `no` (or name),
     * which previously made the same outlet count twice in populations (e.g. Must-Have).
     */
    fun canonicalOutletKey(outletNo: String?, outletName: String?): String {
        val no = outletNo?.trim().orEmpty()
        if (no.isNotEmpty()) return no.uppercase(Locale.ROOT)
        val nm = outletName?.trim()?.replace(Regex("\\s+"), " ")?.uppercase(Locale.ROOT).orEmpty()
        return if (nm.isEmpty()) "" else "NM:$nm"
    }

    fun canonicalOutletKey(r: TransactionEntity): String = canonicalOutletKey(r.outletNo, r.outlet)

    /**
     * Resolves a period label into a sortable `yyyyMM` integer.
     * Supports `YYYY-MM`, `YYYYMM`, `MM-YYYY`, `P11`, `11` (year taken from [dayIso] when given).
     * Returns null when it cannot be resolved.
     */
    fun periodKey(periode: String?, dayIso: String? = null): Int? {
        val p = periode?.trim().orEmpty()
        if (p.isNotEmpty()) {
            ymRegex.matchEntire(p)?.let { m ->
                val y = m.groupValues[1].toInt(); val mo = m.groupValues[2].toInt()
                if (mo in 1..12) return y * 100 + mo
            }
            myRegex.matchEntire(p)?.let { m ->
                val mo = m.groupValues[1].toInt(); val y = m.groupValues[2].toInt()
                if (mo in 1..12) return y * 100 + mo
            }
            val nums = digitsRegex.findAll(p).map { it.value }.toList()
            if (nums.size == 1 && nums[0].length <= 2) {
                val mo = nums[0].toInt()
                val y = dayIso?.take(4)?.toIntOrNull()
                if (mo in 1..12 && y != null) return y * 100 + mo
                if (mo in 1..12) return mo
            }
        }
        val d = dayIso?.trim().orEmpty()
        if (d.length >= 7) {
            val y = d.take(4).toIntOrNull(); val mo = d.substring(5, 7).toIntOrNull()
            if (y != null && mo != null && mo in 1..12) return y * 100 + mo
        }
        return null
    }

    /** Resolves a week label (`W5`, `2025-W05`, `Week 5`) into sortable `yyyyWW` (or `WW` without year). */
    fun weekKey(week: String?, dayIso: String? = null): Int? {
        val w = week?.trim().orEmpty()
        if (w.isEmpty()) return null
        weekRegex.find(w)?.let { m ->
            val wk = m.groupValues[2].toIntOrNull() ?: return null
            val y = m.groupValues[1].toIntOrNull() ?: dayIso?.take(4)?.toIntOrNull()
            return if (y != null) y * 100 + wk else wk
        }
        val n = digitsRegex.find(w)?.value?.toIntOrNull() ?: return null
        val y = dayIso?.take(4)?.toIntOrNull()
        return if (y != null && n in 1..53) y * 100 + n else n
    }

    /**
     * Symmetric comparator for period / week labels. Both sides are resolved with the same
     * rules, so `compare(a, b) == -compare(b, a)` always holds (the previous implementation
     * only inspected the left argument).
     */
    fun comparePeriodLabels(a: String, b: String): Int {
        val ka = periodKey(a) ?: weekKey(a)
        val kb = periodKey(b) ?: weekKey(b)
        return when {
            ka != null && kb != null -> if (ka != kb) ka.compareTo(kb) else a.compareTo(b)
            ka != null -> -1
            kb != null -> 1
            else -> a.compareTo(b)
        }
    }

    /** Median of a list (0 when empty). */
    fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val s = values.sorted()
        val mid = s.size / 2
        return if (s.size % 2 == 0) (s[mid - 1] + s[mid]) / 2.0 else s[mid]
    }

    /** Safe ratio helper: returns 0 when the divisor is not positive. */
    fun safeDiv(num: Double, den: Double): Double = if (den > 0.0 && num.isFinite()) num / den else 0.0
}
