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
    val activePeriodExpectedWeeks: Int = 4,
    val currentOmset: Double = 0.0,
    val currentWeeklyOmset: Double = 0.0,
    val currentCarton: Double = 0.0,
    val currentWeeklyCarton: Double = 0.0,
    val currentWeeks: Int = 1,
    val avg5wOmset: Double? = null,
    val avg5wCarton: Double? = null,
    val delta5wPct: Double? = null,
    val availableW5Count: Int = 0,
    val w5RangeLabel: String = "",
    val avg13wOmset: Double? = null,
    val avg13wCarton: Double? = null,
    val delta13wPct: Double? = null,
    val availableW13Count: Int = 0,
    val w13RangeLabel: String = "",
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
    val mtdStartWeekKey: Long?,
    val activePeriodExpectedWeeks: Int,
    val w5TargetKeys: List<Long>,
    val w13TargetKeys: List<Long>,
    val w5Keys: Set<Long>,
    val w13Keys: Set<Long>,
    val w5RangeLabel: String,
    val w13RangeLabel: String,
    val lmPeriodeKey: Long?,
    val lmPeriodeNum: Int?,
    val lyPeriodeKey: Long?,
    val anchorLabel: String
)

/**
 * 1 Mesin Agregat Bersama untuk 5W, 13W, dan LM berbasis kolom Periode & Week LBP
 * (dengan fallback skema kalender fiskal 4-4-5 per kuartal untuk periode belum penuh).
 * Dipakai seragam oleh Overview, Outlet, Salesman, Produk, Kartu Stok, Poster Harian, dan Executive.
 */
object AggregateBenchmarkEngine {

    private val numRegex = Regex("\\d+")

    fun extractFirstInt(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        return numRegex.find(raw)?.value?.toIntOrNull()
    }

    /** Minggu awal standar skema fiskal 4-4-5 per kuartal (P1=W1, P2=W5, P3=W9, ..., P12=W48). */
    fun startWeek445(periodNum: Int): Int = when (periodNum.coerceIn(1, 12)) {
        1 -> 1
        2 -> 5
        3 -> 9
        4 -> 14
        5 -> 18
        6 -> 22
        7 -> 27
        8 -> 31
        9 -> 35
        10 -> 40
        11 -> 44
        else -> 48
    }

    /** Jumlah minggu per periode standar skema fiskal 4-4-5 per kuartal (4-4-5, 4-4-5, 4-4-5, 4-4-5). */
    fun weeksInPeriod445(periodNum: Int): Int = when (periodNum.coerceIn(1, 12)) {
        3, 6, 9, 12 -> 5
        else -> 4
    }

    /**
     * Menghasilkan tepat [count] week key kalender mundur persis sebelum ([anchorYear], [startWeek]),
     * mendukung pergeseran lintas tahun (misal W1 -> W52/W53 tahun sebelumnya).
     */
    fun stepBackWeekKeys(
        anchorYear: Int,
        startWeek: Int,
        count: Int,
        allWeekKeys: Set<Long> = emptySet()
    ): List<Long> {
        if (count <= 0) return emptyList()
        val out = ArrayList<Long>(count)
        var y = anchorYear
        var w = startWeek
        repeat(count) {
            w -= 1
            if (w < 1) {
                y -= 1
                w = if (allWeekKeys.contains(packKey(y, 53))) 53 else 52
            }
            out.add(packKey(y, w))
        }
        return out
    }

    private fun formatWeekRangeLabel(keys: Collection<Long>): String {
        if (keys.isEmpty()) return ""
        val sorted = keys.sorted()
        val firstW = (sorted.first() % 100L).toInt()
        val lastW = (sorted.last() % 100L).toInt()
        return if (firstW == lastW) "W$firstW" else "W$firstW–W$lastW"
    }

    private fun extractYear(day: String): Int? =
        day.trim().takeIf { it.length >= 4 }?.substring(0, 4)?.toIntOrNull()

    private fun extractCalendarMonth(day: String): Int? =
        day.trim().takeIf { it.length >= 7 && it[4] == '-' }?.substring(5, 7)?.toIntOrNull()

    private fun packKey(year: Int, number: Int): Long = year.toLong() * 100L + number.toLong()

    /** Neto omset (canonical standard). */
    private fun rowOmset(r: TransactionEntity): Double = M245CanonicalMath.netOmset(r)

    private fun rowCarton(r: TransactionEntity): Double {
        val ctn = M245CanonicalMath.netCarton(r)
        return if (ctn.isFinite()) ctn else 0.0
    }

    fun weekKeyOf(r: TransactionEntity, fallbackYear: Int): Long? {
        val k = M245CanonicalMath.weekKey(r.week, null) ?: return null
        if (k >= 10_000) return k.toLong()
        val weekNum = k
        val dayYear = extractYear(r.day)
        val dayMonth = extractCalendarMonth(r.day)
        val resolvedYear = when {
            dayYear == null -> fallbackYear
            weekNum <= 2 && dayMonth == 12 -> dayYear + 1
            weekNum >= 51 && dayMonth == 1 -> dayYear - 1
            else -> dayYear
        }
        return packKey(resolvedYear, weekNum)
    }

    /**
     * Resolves `yyyyMM` for the row, keeping fiscal year boundaries intact
     * (e.g. late-December rows tagged P1 belong to year+1, early-January rows tagged P12 belong to year-1).
     */
    fun periodeKeyOf(r: TransactionEntity, fallbackYear: Int): Long? {
        val raw = M245CanonicalMath.periodKey(r.periode, null)
        if (raw != null && raw >= 10_000) return raw.toLong()
        val periodNum = raw ?: M245CanonicalMath.periodKey(r.periode, r.day)?.let { it % 100 } ?: return null
        val dayYear = extractYear(r.day)
        val dayMonth = extractCalendarMonth(r.day)
        val resolvedYear = when {
            dayYear == null -> fallbackYear
            periodNum == 1 && dayMonth == 12 -> dayYear + 1
            periodNum == 12 && dayMonth == 1 -> dayYear - 1
            else -> dayYear
        }
        return packKey(resolvedYear, periodNum)
    }

    /**
     * Menentukan acuan kronologis Week & Periode langsung dari kolom Periode & Week LBP
     * (dengan fallback 4-4-5 saat periode belum penuh):
     * - Jendela 5W = 5 week tepat sebelum week pertama periode MTD aktif (cth: P12 mulai W48 -> 47,46,45,44,43)
     * - Jendela 13W = 13 week tepat sebelum week pertama periode MTD aktif (cth: P12 mulai W48 -> 47..35)
     * - LM = 1 periode tepat sebelum periode MTD aktif
     * - LY = periode sama 1 tahun sebelumnya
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

        // Bangun peta Periode <-> Week langsung dari kolom Periode & Week seluruh data LBP impor
        val allWeekKeySet = HashSet<Long>()
        val allPeriodeKeySet = HashSet<Long>()
        val periodToWeeksMut = HashMap<Long, HashSet<Long>>()
        val weekToPeriodsMut = HashMap<Long, HashSet<Long>>()

        for (r in allRows) {
            val wk = weekKeyOf(r, fallbackYear)
            val pk = periodeKeyOf(r, fallbackYear)
            if (wk != null) allWeekKeySet.add(wk)
            if (pk != null) allPeriodeKeySet.add(pk)
            if (pk != null && wk != null) {
                periodToWeeksMut.getOrPut(pk) { HashSet() }.add(wk)
                weekToPeriodsMut.getOrPut(wk) { HashSet() }.add(pk)
            }
        }

        val allWeekKeys = allWeekKeySet.sorted()
        val allPeriodeKeys = allPeriodeKeySet.sorted()
        val periodToWeeks: Map<Long, List<Long>> = periodToWeeksMut.mapValues { (_, s) -> s.sorted() }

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

        // Active Periode: latest chronological periode in filteredRows (fallback allPeriodeKeys)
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

        // Resolve MTD start week directly from imported (Periode -> Week) mapping, with 4-4-5 fallback
        val mtdStartWeekKey: Long? = when {
            explicitWeeks.isNotEmpty() -> filteredWeekKeys.firstOrNull() ?: activeWeekKey
            activePeriodeKey != null -> {
                val pYear = (activePeriodeKey / 100L).toInt()
                val pNum = (activePeriodeKey % 100L).toInt()
                val observedPeriodWeeks = periodToWeeks[activePeriodeKey].orEmpty()
                val expected445Start = if (pNum in 1..12) packKey(pYear, startWeek445(pNum)) else null

                if (observedPeriodWeeks.isNotEmpty()) {
                    val observedMin = observedPeriodWeeks.first()
                    // Data-driven first: jika expected445Start tidak dipakai oleh periode lebih awal di LBP,
                    // gunakan yang lebih awal agar bulan parsial yang baru mulai di W49 tetap beracuan di W48.
                    if (expected445Start != null && expected445Start < observedMin) {
                        val claimedByEarlierPeriod = weekToPeriodsMut[expected445Start]
                            ?.any { it < activePeriodeKey } == true
                        if (claimedByEarlierPeriod) observedMin else expected445Start
                    } else {
                        observedMin
                    }
                } else {
                    expected445Start ?: filteredWeekKeys.firstOrNull() ?: activeWeekKey
                }
            }
            else -> filteredWeekKeys.firstOrNull() ?: activeWeekKey
        }

        // Exact 5W & 13W calendar target windows strictly preceding mtdStartWeekKey
        val w5TargetKeys: List<Long>
        val w13TargetKeys: List<Long>
        if (mtdStartWeekKey != null) {
            val refYear = (mtdStartWeekKey / 100L).toInt()
            val refWeek = (mtdStartWeekKey % 100L).toInt()
            w5TargetKeys = stepBackWeekKeys(refYear, refWeek, 5, allWeekKeySet)
            w13TargetKeys = stepBackWeekKeys(refYear, refWeek, 13, allWeekKeySet)
        } else {
            w5TargetKeys = emptyList()
            w13TargetKeys = emptyList()
        }

        // Intersect exact calendar windows with weeks actually available in imported LBP data
        val w5Keys = w5TargetKeys.filterTo(HashSet()) { it in allWeekKeySet }
        val w13Keys = w13TargetKeys.filterTo(HashSet()) { it in allWeekKeySet }
        val w5RangeLabel = formatWeekRangeLabel(if (w5Keys.isNotEmpty()) w5Keys else w5TargetKeys)
        val w13RangeLabel = formatWeekRangeLabel(if (w13Keys.isNotEmpty()) w13Keys else w13TargetKeys)

        // Expected weeks for active selection (respects 4-4-5 variable weeks per period & actual LBP data)
        val latestKnownPeriodeKey = allPeriodeKeys.lastOrNull()
        val selectedPeriodesForWeeks = filteredPeriodeKeys.ifEmpty { listOfNotNull(activePeriodeKey) }
        val activePeriodExpectedWeeks = if (explicitWeeks.isNotEmpty()) {
            max(1, filteredWeekKeys.size.coerceAtLeast(explicitWeeks.size))
        } else if (selectedPeriodesForWeeks.isNotEmpty()) {
            selectedPeriodesForWeeks.sumOf { pk ->
                val pNum = (pk % 100L).toInt()
                val observedCount = periodToWeeks[pk]?.size ?: 0
                val std445 = if (pNum in 1..12) weeksInPeriod445(pNum) else 4
                if (pk == latestKnownPeriodeKey) {
                    max(observedCount, std445)
                } else {
                    if (observedCount > 0) observedCount else std445
                }
            }.coerceAtLeast(1)
        } else {
            4
        }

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
            mtdStartWeekKey = mtdStartWeekKey,
            activePeriodExpectedWeeks = activePeriodExpectedWeeks,
            w5TargetKeys = w5TargetKeys,
            w13TargetKeys = w13TargetKeys,
            w5Keys = w5Keys,
            w13Keys = w13Keys,
            w5RangeLabel = w5RangeLabel,
            w13RangeLabel = w13RangeLabel,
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
            activePeriodExpectedWeeks = anchor.activePeriodExpectedWeeks,
            currentOmset = currentOmset,
            currentWeeklyOmset = currentWeeklyOmset,
            currentCarton = currentCarton,
            currentWeeklyCarton = currentWeeklyCarton,
            currentWeeks = currentWeeks,
            avg5wOmset = avg5wOmset,
            avg5wCarton = avg5wCarton,
            delta5wPct = deltaPct(currentWeeklyOmset, avg5wOmset),
            availableW5Count = anchor.w5Keys.size,
            w5RangeLabel = anchor.w5RangeLabel,
            avg13wOmset = avg13wOmset,
            avg13wCarton = avg13wCarton,
            delta13wPct = deltaPct(currentWeeklyOmset, avg13wOmset),
            availableW13Count = anchor.w13Keys.size,
            w13RangeLabel = anchor.w13RangeLabel,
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
