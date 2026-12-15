package com.example.domain

import com.example.data.local.TransactionEntity
import java.util.Calendar
import kotlin.math.max

/**
 * Hasil agregat 5W, 13W, dan LM untuk 1 entitas (Outlet / Salesman / Produk)
 * berbasis Nomor Week (W) dan Periode (P) dari file LBP.
 */
data class EntityAggregateMetrics(
    val avg5wOmset: Double = 0.0,
    val avg13wOmset: Double = 0.0,
    val avgLmOmset: Double = 0.0,
    val totalLmOmset: Double = 0.0,
    val avg5wCarton: Double = 0.0,
    val avg13wCarton: Double = 0.0,
    val avgLmCarton: Double = 0.0,
    val totalLmCarton: Double = 0.0,
    val currentWeeklyOmset: Double = 0.0,
    val delta5wPct: Double? = null,
    val delta13wPct: Double? = null,
    val deltaLmPct: Double? = null
)

/**
 * Ringkasan agregat 5W, 13W, LM, dan LY tingkat layar/keseluruhan berbasis Week & Periode LBP.
 */
data class AggregateBenchmarkSummary(
    val anchorLabel: String = "—",
    val activeWeek: Int? = null,
    val activePeriode: Int? = null,
    val prevPeriode: Int? = null,
    val currentOmset: Double = 0.0,
    val currentWeeklyOmset: Double = 0.0,
    val currentCarton: Double = 0.0,
    val currentWeeklyCarton: Double = 0.0,
    val currentWeeks: Int = 1,
    val avg5wOmset: Double? = null,
    val avg5wCarton: Double? = null,
    val delta5wPct: Double? = null,
    val availableW5Count: Int = 0,
    val avg13wOmset: Double? = null,
    val avg13wCarton: Double? = null,
    val delta13wPct: Double? = null,
    val availableW13Count: Int = 0,
    val totalLmOmset: Double? = null,
    val avgLmWeeklyOmset: Double? = null,
    val totalLmCarton: Double? = null,
    val avgLmWeeklyCarton: Double? = null,
    val lmWeeks: Int = 0,
    val deltaLmPct: Double? = null,
    val totalLyOmset: Double? = null,
    val lyWeeks: Int = 0,
    val deltaLyPct: Double? = null
)

data class AggregateAnchor(
    val activeYear: Int,
    val activeWeekKey: Long?,
    val activeWeekNum: Int?,
    val activePeriodeKey: Long?,
    val activePeriodeNum: Int?,
    val w5Keys: Set<Long>,
    val w13Keys: Set<Long>,
    val lmPeriodeKey: Long?,
    val lmPeriodeNum: Int?,
    val lyPeriodeKey: Long?,
    val anchorLabel: String
)

/**
 * 1 Mesin Agregat Bersama untuk 5W, 13W, dan LM berbasis Nomor Week & Periode LBP.
 * Dipakai seragam oleh Overview, Outlet, Salesman, Produk, dan Dashboard Executive.
 */
object AggregateBenchmarkEngine {

    private val numRegex = Regex("\\d+")

    fun extractFirstInt(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        return numRegex.find(raw)?.value?.toIntOrNull()
    }

    private fun extractYear(day: String): Int? =
        day.trim().takeIf { it.length >= 4 }?.substring(0, 4)?.toIntOrNull()

    private fun packKey(year: Int, number: Int): Long = year.toLong() * 100L + number.toLong()

    /** Neto omset (canonical standard). */
    private fun rowOmset(r: TransactionEntity): Double = M245CanonicalMath.netOmset(r)

    private fun rowCarton(r: TransactionEntity): Double {
        val ctn = M245CanonicalMath.netCarton(r)
        return if (ctn.isFinite()) ctn else 0.0
    }

    private fun weekKeyOf(r: TransactionEntity, fallbackYear: Int): Long? {
        val day = r.day.takeIf { extractYear(it) != null } ?: "$fallbackYear"
        val k = M245CanonicalMath.weekKey(r.week, day) ?: return null
        return if (k >= 10_000) k.toLong() else packKey(fallbackYear, k)
    }

    /**
     * Resolves `yyyyMM` for the row. Previously `extractFirstInt("2025-11")` returned 2025,
     * so the `YYYY-MM` fallback periode produced keys like 202525 and broke LM/LY.
     */
    private fun periodeKeyOf(r: TransactionEntity, fallbackYear: Int): Long? {
        val day = r.day.takeIf { extractYear(it) != null } ?: "$fallbackYear"
        val k = M245CanonicalMath.periodKey(r.periode, day) ?: return null
        return if (k >= 10_000) k.toLong() else packKey(fallbackYear, k)
    }

    /**
     * Menentukan acuan kronologis Week & Periode LBP dari data aktif,
     * lalu menyusun jendela 5W (5 week sebelum acuan), 13W (13 week sebelum acuan),
     * LM (1 periode sebelum acuan), dan LY (periode sama tahun lalu).
     */
    fun resolveAnchor(
        allRows: List<TransactionEntity>,
        filteredRows: List<TransactionEntity>,
        globalFilter: FilterState,
        localFilter: LocalFilterState = LocalFilterState()
    ): AggregateAnchor? {
        val sourceForYear = filteredRows.ifEmpty { allRows }
        if (sourceForYear.isEmpty()) return null

        val fallbackYear = sourceForYear.asSequence()
            .mapNotNull { extractYear(it.day) }
            .maxOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)

        // All chronological week keys & periode keys in the entire LBP dataset
        val allWeekKeys = allRows.asSequence()
            .mapNotNull { weekKeyOf(it, fallbackYear) }
            .distinct()
            .sorted()
            .toList()

        val allPeriodeKeys = allRows.asSequence()
            .mapNotNull { periodeKeyOf(it, fallbackYear) }
            .distinct()
            .sorted()
            .toList()

        val activeYear = filteredRows.asSequence()
            .mapNotNull { extractYear(it.day) }
            .maxOrNull() ?: fallbackYear

        // Active Week: respect explicit WEEK filter if present, else max chronological week in filteredRows
        val explicitWeeks = (globalFilter.selections[FilterDimension.WEEK].orEmpty() +
            localFilter.selections[FilterDimension.WEEK].orEmpty())
            .mapNotNull(::extractFirstInt)
        val filteredWeekKeys = filteredRows.asSequence()
            .mapNotNull { weekKeyOf(it, activeYear) }
            .distinct()
            .sorted()
            .toList()

        val activeWeekKey: Long? = when {
            filteredWeekKeys.isNotEmpty() -> filteredWeekKeys.last()
            explicitWeeks.isNotEmpty() -> packKey(activeYear, explicitWeeks.max())
            allWeekKeys.isNotEmpty() -> allWeekKeys.last()
            else -> null
        }
        val activeWeekNum = activeWeekKey?.let { (it % 100L).toInt() }

        // Active Periode: respect explicit PERIODE filter / activeMonths, else max chronological periode in filteredRows
        val filteredPeriodeKeys = filteredRows.asSequence()
            .mapNotNull { periodeKeyOf(it, activeYear) }
            .distinct()
            .sorted()
            .toList()

        val activePeriodeKey: Long? = when {
            filteredPeriodeKeys.isNotEmpty() -> filteredPeriodeKeys.last()
            allPeriodeKeys.isNotEmpty() -> allPeriodeKeys.last()
            else -> null
        }
        val activePeriodeNum = activePeriodeKey?.let { (it % 100L).toInt() }

        // 5W & 13W windows: strictly before the FIRST week of the active selection, so the
        // baseline never overlaps the weeks being evaluated (e.g. a full-month PERIODE filter).
        // With a single week selected this equals "< selectedWeekKey".
        val windowReferenceKey: Long? = filteredWeekKeys.firstOrNull() ?: activeWeekKey
        val priorWeeks = if (windowReferenceKey != null) {
            allWeekKeys.filter { it < windowReferenceKey }
        } else {
            emptyList()
        }
        val w5Keys = priorWeeks.takeLast(5).toHashSet()
        val w13Keys = priorWeeks.takeLast(13).toHashSet()

        // LM: immediately preceding periode strictly before activePeriodeKey
        val lmPeriodeKey: Long? = if (activePeriodeKey != null) {
            val prevInData = allPeriodeKeys.lastOrNull { it < activePeriodeKey }
            if (prevInData != null) {
                prevInData
            } else if (activePeriodeNum != null && activePeriodeNum > 1) {
                packKey((activePeriodeKey / 100L).toInt(), activePeriodeNum - 1)
            } else if (activePeriodeNum == 1) {
                packKey((activePeriodeKey / 100L).toInt() - 1, 12)
            } else {
                null
            }
        } else {
            null
        }
        val lmPeriodeNum = lmPeriodeKey?.let { (it % 100L).toInt() }

        val lyPeriodeKey: Long? = if (activePeriodeKey != null && activePeriodeNum != null) {
            packKey((activePeriodeKey / 100L).toInt() - 1, activePeriodeNum)
        } else {
            null
        }

        val anchorLabel = buildString {
            if (activeWeekNum != null) append("W$activeWeekNum")
            if (activePeriodeNum != null) {
                if (isNotEmpty()) append(" · ")
                append("P$activePeriodeNum")
            }
            if (isEmpty()) append("—")
        }

        return AggregateAnchor(
            activeYear = activeYear,
            activeWeekKey = activeWeekKey,
            activeWeekNum = activeWeekNum,
            activePeriodeKey = activePeriodeKey,
            activePeriodeNum = activePeriodeNum,
            w5Keys = w5Keys,
            w13Keys = w13Keys,
            lmPeriodeKey = lmPeriodeKey,
            lmPeriodeNum = lmPeriodeNum,
            lyPeriodeKey = lyPeriodeKey,
            anchorLabel = anchorLabel
        )
    }

    /**
     * Menghitung ringkasan agregat 5W / 13W / LM / LY keseluruhan (tanpa breakdown entitas).
     */
    fun computeOverallBenchmark(
        allRows: List<TransactionEntity>,
        filteredRows: List<TransactionEntity>,
        globalFilter: FilterState,
        localFilter: LocalFilterState = LocalFilterState()
    ): AggregateBenchmarkSummary {
        return computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = filteredRows,
            globalFilter = globalFilter,
            localFilter = localFilter,
            fakturOnly = false,
            keyExtractor = null
        ).first
    }

    /**
     * Menghitung ringkasan agregat 5W / 13W / LM tingkat layar sekaligus per entitas
     * (Outlet, Salesman, atau Produk/SKU) dalam satu lintasan berbasis Week & Periode LBP.
     */
    fun computeWithEntityBreakdown(
        allRows: List<TransactionEntity>,
        filteredRows: List<TransactionEntity>,
        globalFilter: FilterState,
        localFilter: LocalFilterState = LocalFilterState(),
        fakturOnly: Boolean = false,
        keyExtractor: ((TransactionEntity) -> String)? = null
    ): Pair<AggregateBenchmarkSummary, Map<String, EntityAggregateMetrics>> {
        val anchor = resolveAnchor(allRows, filteredRows, globalFilter, localFilter)
            ?: return AggregateBenchmarkSummary() to emptyMap()

        val activeSource = if (fakturOnly) filteredRows.filter { it.tt == "F" } else filteredRows
        val curWeekSet = HashSet<Long>()
        var currentOmset = 0.0
        var currentCarton = 0.0

        class EntCurAcc {
            var omset = 0.0
            val weeks = HashSet<Long>()
        }

        val entityCurMap = if (keyExtractor != null) HashMap<String, EntCurAcc>() else null

        for (r in activeSource) {
            val oms = rowOmset(r)
            val ctn = rowCarton(r)
            currentOmset += oms
            currentCarton += ctn
            val wk = weekKeyOf(r, anchor.activeYear)
            if (wk != null) curWeekSet.add(wk)

            if (keyExtractor != null && entityCurMap != null) {
                val key = keyExtractor(r)
                if (key.isNotEmpty()) {
                    val acc = entityCurMap.getOrPut(key) { EntCurAcc() }
                    acc.omset += oms
                    if (wk != null) acc.weeks.add(wk)
                }
            }
        }

        val currentWeeks = max(1, curWeekSet.size)
        val currentWeeklyOmset = currentOmset / currentWeeks.toDouble()
        val currentWeeklyCarton = currentCarton / currentWeeks.toDouble()

        // Non-time filtered rows (Global ∩ Local ignoring time filters) for historical 5W / 13W / LM / LY
        val nonTimeRows = allRows.filter { r ->
            if (fakturOnly && r.tt != "F") return@filter false
            UnifiedFilterEngine.matchTransaction(r, globalFilter, localFilter, ignoreTime = true)
        }

        var w5Omset = 0.0
        var w5Carton = 0.0
        val w5SeenWeeks = HashSet<Long>()

        var w13Omset = 0.0
        var w13Carton = 0.0
        val w13SeenWeeks = HashSet<Long>()

        var lmOmset = 0.0
        var lmCarton = 0.0
        val lmSeenWeeks = HashSet<Long>()

        var lyOmset = 0.0
        val lySeenWeeks = HashSet<Long>()

        class EntHistAcc {
            var oms5w = 0.0
            var ctn5w = 0.0
            var oms13w = 0.0
            var ctn13w = 0.0
            var omsLm = 0.0
            var ctnLm = 0.0
        }

        val entityHistMap = if (keyExtractor != null) HashMap<String, EntHistAcc>() else null

        for (r in nonTimeRows) {
            val wk = weekKeyOf(r, anchor.activeYear)
            val pk = periodeKeyOf(r, anchor.activeYear)
            val oms = rowOmset(r)
            val ctn = rowCarton(r)

            val in5w = wk != null && anchor.w5Keys.contains(wk)
            val in13w = wk != null && anchor.w13Keys.contains(wk)
            val inLm = pk != null && anchor.lmPeriodeKey != null && pk == anchor.lmPeriodeKey
            val inLy = pk != null && anchor.lyPeriodeKey != null && pk == anchor.lyPeriodeKey

            if (in5w) {
                w5Omset += oms
                w5Carton += ctn
                if (wk != null) w5SeenWeeks.add(wk)
            }
            if (in13w) {
                w13Omset += oms
                w13Carton += ctn
                if (wk != null) w13SeenWeeks.add(wk)
            }
            if (inLm) {
                lmOmset += oms
                lmCarton += ctn
                if (wk != null) lmSeenWeeks.add(wk)
            }
            if (inLy) {
                lyOmset += oms
                if (wk != null) lySeenWeeks.add(wk)
            }

            if (keyExtractor != null && entityHistMap != null && (in5w || in13w || inLm)) {
                val key = keyExtractor(r)
                if (key.isNotEmpty()) {
                    val acc = entityHistMap.getOrPut(key) { EntHistAcc() }
                    if (in5w) {
                        acc.oms5w += oms
                        acc.ctn5w += ctn
                    }
                    if (in13w) {
                        acc.oms13w += oms
                        acc.ctn13w += ctn
                    }
                    if (inLm) {
                        acc.omsLm += oms
                        acc.ctnLm += ctn
                    }
                }
            }
        }

        val has5w = w5SeenWeeks.isNotEmpty()
        val has13w = w13SeenWeeks.isNotEmpty()
        val hasLm = lmSeenWeeks.isNotEmpty()
        val hasLy = lySeenWeeks.isNotEmpty()

        val lmWeeks = max(1, lmSeenWeeks.size)
        val lyWeeks = max(1, lySeenWeeks.size)
        val w5Divisor = max(1, minOf(5, anchor.w5Keys.size)).toDouble()
        val w13Divisor = max(1, minOf(13, anchor.w13Keys.size)).toDouble()

        val avg5wOmset = if (has5w) w5Omset / w5Divisor else null
        val avg5wCarton = if (has5w) w5Carton / w5Divisor else null
        val avg13wOmset = if (has13w) w13Omset / w13Divisor else null
        val avg13wCarton = if (has13w) w13Carton / w13Divisor else null
        val totalLmOmset = if (hasLm) lmOmset else null
        val avgLmWeeklyOmset = if (hasLm) lmOmset / lmWeeks.toDouble() else null
        val totalLmCarton = if (hasLm) lmCarton else null
        val avgLmWeeklyCarton = if (hasLm) lmCarton / lmWeeks.toDouble() else null
        val totalLyOmset = if (hasLy) lyOmset else null
        val avgLyWeeklyOmset = if (hasLy) lyOmset / lyWeeks.toDouble() else null

        val summary = AggregateBenchmarkSummary(
            anchorLabel = anchor.anchorLabel,
            activeWeek = anchor.activeWeekNum,
            activePeriode = anchor.activePeriodeNum,
            prevPeriode = anchor.lmPeriodeNum,
            currentOmset = currentOmset,
            currentWeeklyOmset = currentWeeklyOmset,
            currentCarton = currentCarton,
            currentWeeklyCarton = currentWeeklyCarton,
            currentWeeks = currentWeeks,
            avg5wOmset = avg5wOmset,
            avg5wCarton = avg5wCarton,
            delta5wPct = deltaPct(currentWeeklyOmset, avg5wOmset),
            availableW5Count = anchor.w5Keys.size,
            avg13wOmset = avg13wOmset,
            avg13wCarton = avg13wCarton,
            delta13wPct = deltaPct(currentWeeklyOmset, avg13wOmset),
            availableW13Count = anchor.w13Keys.size,
            totalLmOmset = totalLmOmset,
            avgLmWeeklyOmset = avgLmWeeklyOmset,
            totalLmCarton = totalLmCarton,
            avgLmWeeklyCarton = avgLmWeeklyCarton,
            lmWeeks = if (hasLm) lmWeeks else 0,
            deltaLmPct = deltaPct(currentWeeklyOmset, avgLmWeeklyOmset),
            totalLyOmset = totalLyOmset,
            lyWeeks = if (hasLy) lyWeeks else 0,
            deltaLyPct = deltaPct(currentWeeklyOmset, avgLyWeeklyOmset)
        )

        if (keyExtractor == null || entityHistMap == null || entityCurMap == null) {
            return summary to emptyMap()
        }

        val allKeys = HashSet<String>(entityCurMap.keys.size + entityHistMap.keys.size).apply {
            addAll(entityCurMap.keys)
            addAll(entityHistMap.keys)
        }

        val perEntity = HashMap<String, EntityAggregateMetrics>(allKeys.size)
        for (key in allKeys) {
            val cur = entityCurMap[key]
            val hist = entityHistMap[key]
            val curW = if (cur != null) cur.omset / currentWeeks.toDouble() else 0.0
            val a5Oms = if (has5w) (hist?.oms5w ?: 0.0) / w5Divisor else 0.0
            val a13Oms = if (has13w) (hist?.oms13w ?: 0.0) / w13Divisor else 0.0
            val totLmOms = hist?.omsLm ?: 0.0
            val aLmOms = if (hasLm) totLmOms / lmWeeks.toDouble() else 0.0
            val a5Ctn = if (has5w) (hist?.ctn5w ?: 0.0) / w5Divisor else 0.0
            val a13Ctn = if (has13w) (hist?.ctn13w ?: 0.0) / w13Divisor else 0.0
            val totLmCtn = hist?.ctnLm ?: 0.0
            val aLmCtn = if (hasLm) totLmCtn / lmWeeks.toDouble() else 0.0

            perEntity[key] = EntityAggregateMetrics(
                avg5wOmset = a5Oms,
                avg13wOmset = a13Oms,
                avgLmOmset = aLmOms,
                totalLmOmset = totLmOms,
                avg5wCarton = a5Ctn,
                avg13wCarton = a13Ctn,
                avgLmCarton = aLmCtn,
                totalLmCarton = totLmCtn,
                currentWeeklyOmset = curW,
                delta5wPct = deltaPct(curW, if (a5Oms > 0.0) a5Oms else null),
                delta13wPct = deltaPct(curW, if (a13Oms > 0.0) a13Oms else null),
                deltaLmPct = deltaPct(curW, if (aLmOms > 0.0) aLmOms else null)
            )
        }

        return summary to perEntity
    }

    private fun deltaPct(current: Double, baseline: Double?): Double? {
        if (baseline == null || baseline <= 0.0) return null
        return ((current / baseline) - 1.0) * 100.0
    }
}
