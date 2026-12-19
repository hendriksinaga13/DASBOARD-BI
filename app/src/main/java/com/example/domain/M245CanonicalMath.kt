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
     * Resolves a period label strictly into pure fiscal period integer `1..12`.
     * Period 0, blank, or invalid values return null. Never derives a period from calendar/ISO dates.
     */
    fun periodKey(periode: String?, dayIso: String? = null): Int? {
        return M245Formatters.extractFiscalPeriodNumber(periode)
    }

    /**
     * Resolves a week label (`1`, `1.0`, `W5`, `Week 5`) strictly into pure week integer `1..53`.
     * Week 0, blank, or invalid values return null. Never computes ISO weeks from dates.
     */
    fun weekKey(week: String?, dayIso: String? = null): Int? {
        val w = week?.trim().orEmpty()
        if (w.isEmpty() || w == "-" || w == "—") return null
        weekRegex.find(w)?.let { m ->
            val wk = m.groupValues[2].toIntOrNull() ?: return null
            return if (wk in 1..53) wk else null
        }
        val cleanNum = w.replace(',', '.').substringBefore('.')
        val n = digitsRegex.find(cleanNum)?.value?.toIntOrNull() ?: return null
        return if (n in 1..53) n else null
    }

    /**
     * Symmetric comparator for period (`1..12`) / week (`1..53`) labels.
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
