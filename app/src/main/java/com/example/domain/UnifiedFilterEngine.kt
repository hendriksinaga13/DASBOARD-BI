package com.example.domain

import com.example.data.local.CompetitorSurveyEntity
import com.example.data.local.OutletMasterEntity
import com.example.data.local.TransactionEntity
import java.util.Locale

/**
 * Scope layar untuk Mesin Filter Khusus (menambah saringan AND di atas Filter Global).
 */
enum class FilterScope(
    val key: String,
    val label: String,
    val quickDimensions: List<FilterDimension>
) {
    EXECUTIVE(
        key = "executive",
        label = "Executive",
        quickDimensions = listOf(
            FilterDimension.RAYON,
            FilterDimension.SALESMAN,
            FilterDimension.SALES_TEAM,
            FilterDimension.DIVISI,
            FilterDimension.SUBBRAND,
            FilterDimension.CHANNEL
        )
    ),
    OVERVIEW(
        key = "overview",
        label = "Overview",
        quickDimensions = listOf(
            FilterDimension.RAYON,
            FilterDimension.SALESMAN,
            FilterDimension.DIVISI,
            FilterDimension.SUBBRAND,
            FilterDimension.CHANNEL,
            FilterDimension.KABUPATEN
        )
    ),
    OUTLET(
        key = "outlet",
        label = "Outlet",
        quickDimensions = listOf(
            FilterDimension.RAYON,
            FilterDimension.SALESMAN,
            FilterDimension.TIPE_OUTLET,
            FilterDimension.CHANNEL,
            FilterDimension.KABUPATEN,
            FilterDimension.KECAMATAN
        )
    ),
    SALESMAN(
        key = "salesman",
        label = "Salesman",
        quickDimensions = listOf(
            FilterDimension.RAYON,
            FilterDimension.SALES_TEAM,
            FilterDimension.DIVISI,
            FilterDimension.SUBBRAND,
            FilterDimension.CHANNEL,
            FilterDimension.KABUPATEN
        )
    ),
    PRODUK(
        key = "produk",
        label = "Produk",
        quickDimensions = listOf(
            FilterDimension.DIVISI,
            FilterDimension.SUBBRAND,
            FilterDimension.PRODUK,
            FilterDimension.RAYON,
            FilterDimension.SALESMAN,
            FilterDimension.CHANNEL
        )
    )
}

/**
 * State Filter Khusus per-layar yang dikomposisikan (AND) di atas Filter Global.
 */
data class LocalFilterState(
    val query: String = "",
    val transType: TransTypeFilter = TransTypeFilter.ALL,
    val selections: Map<FilterDimension, Set<String>> = emptyMap()
) {
    val activeCount: Int
        get() {
            var count = 0
            if (query.isNotBlank()) count++
            if (transType != TransTypeFilter.ALL) count++
            count += selections.values.count { it.isNotEmpty() }
            return count
        }

    val isEmpty: Boolean
        get() = activeCount == 0
}

/**
 * Target dialog multi-pilih dimensi: apakah sedang mengubah Filter Global atau Filter Khusus layar tertentu.
 */
data class DimensionPickerRequest(
    val dimension: FilterDimension,
    val localScope: FilterScope? = null // null = Filter Global
)

/**
 * Mesin Filter Terpadu:
 * 1) Filter Global berlaku di seluruh layar.
 * 2) Filter Khusus menambahkan saringan (irisan / AND) khusus untuk layar aktif.
 */
object UnifiedFilterEngine {

    fun matchTransaction(
        r: TransactionEntity,
        global: FilterState,
        local: LocalFilterState = LocalFilterState(),
        ignoreTime: Boolean = false
    ): Boolean {
        if (!matchGlobalTransaction(r, global, ignoreTime)) return false
        if (!matchLocalTransaction(r, local, ignoreTime)) return false
        return true
    }

    fun matchOutlet(
        o: OutletMasterEntity,
        global: FilterState,
        local: LocalFilterState = LocalFilterState()
    ): Boolean {
        if (!matchGlobalOutlet(o, global)) return false
        if (!matchLocalOutlet(o, local)) return false
        return true
    }

    fun filterTransactions(
        allRows: List<TransactionEntity>,
        global: FilterState,
        local: LocalFilterState = LocalFilterState(),
        allMonths: List<String> = emptyList(),
        ignoreTime: Boolean = false
    ): List<TransactionEntity> {
        val hasDateRange = global.fromDate.isNotBlank() || global.toDate.isNotBlank()
        val effectiveMonths: Set<String> = when {
            ignoreTime || hasDateRange -> emptySet()
            global.activeMonths.isNotEmpty() -> global.activeMonths
                .mapNotNull { M245Formatters.normalizeFiscalPeriod(it).takeIf(String::isNotEmpty) }
                .toSet()
            allMonths.isNotEmpty() -> allMonths
                .mapNotNull { M245Formatters.normalizeFiscalPeriod(it).takeIf(String::isNotEmpty) }
                .toSet()
            else -> emptySet()
        }

        return allRows.filter { r ->
            if (!ignoreTime && !hasDateRange && effectiveMonths.isNotEmpty()) {
                val p = M245Formatters.normalizeFiscalPeriod(r.periode)
                if (p.isEmpty() || !effectiveMonths.contains(p)) {
                    return@filter false
                }
            }
            matchTransaction(r, global, local, ignoreTime = ignoreTime)
        }
    }

    fun filterMasterOutlets(
        outlets: List<OutletMasterEntity>,
        global: FilterState,
        local: LocalFilterState = LocalFilterState()
    ): List<OutletMasterEntity> {
        return outlets.filter { matchOutlet(it, global, local) }
    }

    fun filterSurveys(
        surveys: List<CompetitorSurveyEntity>,
        global: FilterState
    ): List<CompetitorSurveyEntity> {
        if (surveys.isEmpty()) return emptyList()
        return surveys.filter { matchSurvey(it, global) }
    }

    fun matchSurvey(s: CompetitorSurveyEntity, f: FilterState): Boolean {
        if (f.fromDate.isNotBlank() && s.surveyDate.isNotBlank() && s.surveyDate < f.fromDate) return false
        if (f.toDate.isNotBlank() && s.surveyDate.isNotBlank() && s.surveyDate > f.toDate) return false
        f.selections[FilterDimension.RAYON]?.takeIf { it.isNotEmpty() }?.let { sel ->
            if (!matchesSelectedValue(FilterDimension.RAYON, s.rayon, sel)) return false
        }
        f.selections[FilterDimension.SALESMAN]?.takeIf { it.isNotEmpty() }?.let { sel ->
            if (!matchesSelectedValue(FilterDimension.SALESMAN, s.salesman, sel)) return false
        }
        f.selections[FilterDimension.KABUPATEN]?.takeIf { it.isNotEmpty() }?.let { sel ->
            if (!matchesSelectedValue(FilterDimension.KABUPATEN, s.kabupaten, sel)) return false
        }
        if (f.query.isNotBlank()) {
            val q = f.query.trim().lowercase(Locale.ROOT)
            val hit = s.outletName.lowercase(Locale.ROOT).contains(q) ||
                s.outletNo.lowercase(Locale.ROOT).contains(q) ||
                s.salesman.lowercase(Locale.ROOT).contains(q) ||
                s.rayon.lowercase(Locale.ROOT).contains(q) ||
                s.kabupaten.lowercase(Locale.ROOT).contains(q) ||
                s.competitorBrand.lowercase(Locale.ROOT).contains(q) ||
                s.competitorProduct.lowercase(Locale.ROOT).contains(q) ||
                s.ownProductRef.lowercase(Locale.ROOT).contains(q)
            if (!hit) return false
        }
        return true
    }

    private fun matchGlobalTransaction(
        r: TransactionEntity,
        f: FilterState,
        ignoreTime: Boolean
    ): Boolean {
        if (!ignoreTime) {
            if (f.fromDate.isNotBlank() && r.day < f.fromDate) return false
            if (f.toDate.isNotBlank() && r.day > f.toDate) return false
        }
        if (f.transType != TransTypeFilter.ALL && r.tt != f.transType.code) return false
        if (f.query.isNotBlank() && !matchesTxQuery(r, f.query)) return false
        for ((dim, selectedSet) in f.selections) {
            if (selectedSet.isEmpty()) continue
            if (ignoreTime && dim.isTime) continue
            if (!matchesSelectedValue(dim, dim.extractFromTx(r), selectedSet)) return false
        }
        return true
    }

    private fun matchLocalTransaction(
        r: TransactionEntity,
        local: LocalFilterState,
        ignoreTime: Boolean
    ): Boolean {
        if (local.isEmpty) return true
        if (local.transType != TransTypeFilter.ALL && r.tt != local.transType.code) return false
        if (local.query.isNotBlank() && !matchesTxQuery(r, local.query)) return false
        for ((dim, selectedSet) in local.selections) {
            if (selectedSet.isEmpty()) continue
            if (ignoreTime && dim.isTime) continue
            if (!matchesSelectedValue(dim, dim.extractFromTx(r), selectedSet)) return false
        }
        return true
    }

    private fun matchGlobalOutlet(o: OutletMasterEntity, f: FilterState): Boolean {
        for ((dim, selectedSet) in f.selections) {
            if (selectedSet.isEmpty() || dim.isTime || dim.isProduct) continue
            if (!matchesSelectedValue(dim, dim.extractFromOutlet(o), selectedSet)) return false
        }
        if (f.query.isNotBlank() && !matchesOutletQuery(o, f.query)) return false
        return true
    }

    private fun matchLocalOutlet(o: OutletMasterEntity, local: LocalFilterState): Boolean {
        if (local.isEmpty) return true
        for ((dim, selectedSet) in local.selections) {
            if (selectedSet.isEmpty() || dim.isTime || dim.isProduct) continue
            if (!matchesSelectedValue(dim, dim.extractFromOutlet(o), selectedSet)) return false
        }
        if (local.query.isNotBlank() && !matchesOutletQuery(o, local.query)) return false
        return true
    }

    private fun matchesSelectedValue(
        dim: FilterDimension,
        rawValue: String,
        selectedSet: Set<String>
    ): Boolean {
        if (dim == FilterDimension.RAYON) {
            val normVal = RayonNormalizationEngine.normalizeKey(rawValue)
            if (normVal.isEmpty()) return false
            for (sel in selectedSet) {
                if (RayonNormalizationEngine.normalizeKey(sel) == normVal) return true
            }
            return false
        }
        val trimmed = rawValue.trim()
        if (selectedSet.contains(trimmed) || selectedSet.contains(rawValue)) return true
        return selectedSet.any { it.trim().equals(trimmed, ignoreCase = true) }
    }

    private fun matchesTxQuery(r: TransactionEntity, rawQuery: String): Boolean {
        val q = rawQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return true
        return r.outlet.lowercase(Locale.ROOT).contains(q) ||
            r.product.lowercase(Locale.ROOT).contains(q) ||
            r.invoice.lowercase(Locale.ROOT).contains(q) ||
            r.salesman.lowercase(Locale.ROOT).contains(q) ||
            r.outletNo.lowercase(Locale.ROOT).contains(q) ||
            r.rayon.lowercase(Locale.ROOT).contains(q) ||
            r.kabupaten.lowercase(Locale.ROOT).contains(q) ||
            r.kecamatan.lowercase(Locale.ROOT).contains(q)
    }

    private fun matchesOutletQuery(o: OutletMasterEntity, rawQuery: String): Boolean {
        val q = rawQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return true
        return o.outlet.lowercase(Locale.ROOT).contains(q) ||
            o.outletNo.lowercase(Locale.ROOT).contains(q) ||
            o.salesman.lowercase(Locale.ROOT).contains(q) ||
            o.kabupaten.lowercase(Locale.ROOT).contains(q) ||
            o.rayon.lowercase(Locale.ROOT).contains(q) ||
            o.kecamatan.lowercase(Locale.ROOT).contains(q)
    }
}
