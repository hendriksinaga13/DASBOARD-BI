package com.example.domain

import com.example.data.local.TransactionEntity
import kotlin.math.max

/**
 * Hasil agregat MTD, 5W, 13W, dan LM untuk 1 entitas (Outlet / Salesman / Produk)
 * dari satu mesin perhitungan tunggal berbasis kolom Periode (1..12) dan Week (1..53).
 */
data class EntityAggregateMetrics(
    val currentOmset: Double = 0.0,
    val currentCarton: Double = 0.0,
    val hasCurrentFaktur: Boolean = false,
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
 * Ringkasan agregat tunggal untuk MTD, 5W, 13W, dan LM tingkat layar/keseluruhan
 * berbasis kolom Periode (1..12 -> Jan..Des) dan Week (1..53) tanpa pencocokan tanggal ISO.
 */
data class AggregateBenchmarkSummary(
    val anchorLabel: String = "—",
    val activePeriodLabel: String = "—",
    val isDateRangeMode: Boolean = false,
    val scopeFilterSummary: String = "",
    val activeWeek: Int? = null,
    val minAnchorWeek: Int? = null,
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
    val activePeriodeNums: List<Int>,
    val activePeriodLabel: String,
    val isDateRangeMode: Boolean,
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
 * SATU MESIN PERHITUNGAN TUNGGAL (Single Source of Truth) untuk MTD, 5W, 13W, dan LM.
 *
 * Aturan mutlak:
 * 1) Periode murni angka 1..12 (periode 0 / kosong diabaikan), ditampilkan sebagai Jan..Des.
 * 2) Week murni nomor week 1..53 dari kolom Week impor — ZERO pencocokan tanggal/minggu ISO.
 * 3) Jejeran tombol Periode menentukan periode aktif secara penuh (misal pilih 1..3 -> MTD = 1..3).
 * 4) 5W & 13W selalu mundur 5 dan 13 week tepat sebelum minWeek (week terkecil) dari periode terpilih.
 * 5) Seluruh layar (Executive, Overview, Outlet, Salesman, Produk, Target Harian, Laporan) memakai mesin ini.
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
     * Menghasilkan hingga [count] nomor week murni mundur persis sebelum [startWeek] (1..53).
     * Tidak melakukan wrap ke tahun ISO sebelumnya — week < 1 tidak ada.
     */
    fun stepBackWeekKeys(
        anchorYear: Int = 0,
        startWeek: Int,
        count: Int,
        allWeekKeys: Set<Long> = emptySet()
    ): List<Long> {
        if (count <= 0 || startWeek <= 1) return emptyList()
        val out = ArrayList<Long>(count)
        var w = startWeek - 1
        while (w >= 1 && out.size < count) {
            out.add(w.toLong())
            w -= 1
        }
        return out
    }

    private fun formatWeekRangeLabel(keys: Collection<Long>): String {
        if (keys.isEmpty()) return ""
        val sorted = keys.sorted()
        val firstW = sorted.first().toInt()
        val lastW = sorted.last().toInt()
        return if (firstW == lastW) "W$firstW" else "W$firstW–W$lastW"
    }

    /** Neto omset (canonical standard). */
    private fun rowOmset(r: TransactionEntity): Double = M245CanonicalMath.netOmset(r)

    private fun rowCarton(r: TransactionEntity): Double {
        val ctn = M245CanonicalMath.netCarton(r)
        return if (ctn.isFinite()) ctn else 0.0
    }

    /** Pure Week number (1..53) strictly from the imported Week column. Zero ISO date derivation. */
    fun weekNumberOf(r: TransactionEntity): Int? = M245CanonicalMath.weekKey(r.week, null)

    /** Pure Period number (1..12) strictly from the imported Periode column. Period 0 / blank -> null. */
    fun periodNumberOf(r: TransactionEntity): Int? = M245Formatters.extractFiscalPeriodNumber(r.periode)

    /** Pure week key (`1..53` as Long) kept for API compatibility. */
    fun weekKeyOf(r: TransactionEntity, fallbackYear: Int = 0): Long? = weekNumberOf(r)?.toLong()

    /** Pure period key (`1..12` as Long) kept for API compatibility. */
    fun periodeKeyOf(r: TransactionEntity, fallbackYear: Int = 0): Long? = periodNumberOf(r)?.toLong()

    /** Compact summary of active non-time global filters (e.g., "Salesman: Budi · Rayon: Medan"). */
    fun buildScopeFilterSummary(
        globalFilter: FilterState,
        localFilter: LocalFilterState = LocalFilterState()
    ): String {
        val parts = ArrayList<String>()
        val salesmen = (globalFilter.selections[FilterDimension.SALESMAN].orEmpty() +
            localFilter.selections[FilterDimension.SALESMAN].orEmpty()).filter { it.isNotBlank() }.toSet()
        if (salesmen.isNotEmpty()) {
            parts.add("Salesman: ${FilterStateCodec.summarizeSelection(salesmen, 16)}")
        }
        val otherDims = listOf(
            FilterDimension.RAYON,
            FilterDimension.DIVISI,
            FilterDimension.SUBBRAND,
            FilterDimension.CHANNEL,
            FilterDimension.SALES_TEAM,
            FilterDimension.PRODUK,
            FilterDimension.KABUPATEN,
            FilterDimension.KECAMATAN,
            FilterDimension.TIPE_OUTLET
        )
        for (dim in otherDims) {
            val sel = (globalFilter.selections[dim].orEmpty() +
                localFilter.selections[dim].orEmpty()).filter { it.isNotBlank() }.toSet()
            if (sel.isNotEmpty()) {
                parts.add("${dim.label}: ${FilterStateCodec.summarizeSelection(sel, 14)}")
            }
        }
        if (globalFilter.transType != TransTypeFilter.ALL) {
            parts.add(globalFilter.transType.label)
        }
        if (globalFilter.query.isNotBlank()) {
            parts.add("Cari: \"${globalFilter.query.trim().take(12)}\"")
        }
        return parts.take(3).joinToString(" · ")
    }

    /**
     * Menentukan acuan Periode Aktif & Min Week murni dari kolom Periode (1..12) dan Week (1..53):
     * - Periode Aktif = seluruh tombol periode yang dipilih (mis. Jan–Mar -> [1, 2, 3]).
     * - minWeek = week paling kecil (awal) dari seluruh periode yang dipilih.
     * - 5W = tepat 5 week sebelum minWeek (minWeek-1 .. minWeek-5).
     * - 13W = tepat 13 week sebelum minWeek (minWeek-1 .. minWeek-13).
     * - LM = 1 periode tersedia tepat sebelum periode paling awal yang dipilih.
     */
    fun resolveAnchor(
        allRows: List<TransactionEntity>,
        filteredRows: List<TransactionEntity>,
        globalFilter: FilterState,
        localFilter: LocalFilterState = LocalFilterState()
    ): AggregateAnchor? {
        if (allRows.isEmpty() && filteredRows.isEmpty()) return null

        val isDateRangeMode = globalFilter.fromDate.isNotBlank() || globalFilter.toDate.isNotBlank()

        // Bangun peta Periode (1..12) <-> Week (1..53) murni dari data impor (abaikan periode 0 / kosong)
        val allWeekKeySet = HashSet<Long>()
        val allPeriodeSet = HashSet<Int>()
        val periodToWeeksMut = HashMap<Int, HashSet<Int>>()

        for (r in allRows) {
            val wk = weekNumberOf(r)
            val pk = periodNumberOf(r)
            if (wk != null) allWeekKeySet.add(wk.toLong())
            if (pk != null) allPeriodeSet.add(pk)
            if (pk != null && wk != null) {
                periodToWeeksMut.getOrPut(pk) { HashSet() }.add(wk)
            }
        }

        val allWeekKeys = allWeekKeySet.sorted()
        val allPeriodeNums = allPeriodeSet.sorted()
        val periodToWeeks: Map<Int, List<Int>> = periodToWeeksMut.mapValues { (_, s) -> s.sorted() }

        val explicitWeeks = (globalFilter.selections[FilterDimension.WEEK].orEmpty() +
            localFilter.selections[FilterDimension.WEEK].orEmpty())
            .mapNotNull { M245CanonicalMath.weekKey(it, null) }
            .distinct()
            .sorted()

        val filteredWeekNums = filteredRows.asSequence()
            .mapNotNull(::weekNumberOf)
            .distinct()
            .sorted()
            .toList()

        val filteredPeriodeNums = filteredRows.asSequence()
            .mapNotNull(::periodNumberOf)
            .distinct()
            .sorted()
            .toList()

        // Periode aktif:
        // - Jika mode Rentang Tanggal Lintas Periode aktif -> ambil periode yang muncul pada filteredRows.
        // - Mode normal -> ikuti persis tombol Bar Periode (globalFilter.activeMonths).
        val explicitPeriodNums = globalFilter.activeMonths
            .mapNotNull { M245Formatters.extractFiscalPeriodNumber(it) }
            .distinct()
            .sorted()

        val activePeriodeNums: List<Int> = when {
            isDateRangeMode -> filteredPeriodeNums
            explicitPeriodNums.isNotEmpty() -> explicitPeriodNums
            filteredPeriodeNums.isNotEmpty() -> filteredPeriodeNums
            allPeriodeNums.isNotEmpty() -> listOf(allPeriodeNums.last())
            else -> emptyList()
        }

        val firstActivePeriode = activePeriodeNums.firstOrNull()
        val lastActivePeriode = activePeriodeNums.lastOrNull()

        val activeWeekNum: Int? = when {
            filteredWeekNums.isNotEmpty() -> filteredWeekNums.last()
            explicitWeeks.isNotEmpty() -> explicitWeeks.last()
            activePeriodeNums.isNotEmpty() -> activePeriodeNums
                .flatMap { periodToWeeks[it].orEmpty() }
                .maxOrNull()
            allWeekKeys.isNotEmpty() -> allWeekKeys.last().toInt()
            else -> null
        }

        // minWeek dari periode terpilih (aturan: 5W & 13W mundur tepat sebelum minWeek)
        val observedWeeksInActivePeriods = activePeriodeNums
            .flatMap { periodToWeeks[it].orEmpty() }
            .distinct()
            .sorted()

        val minWeekNum: Int? = when {
            explicitWeeks.isNotEmpty() -> explicitWeeks.first()
            isDateRangeMode -> filteredWeekNums.firstOrNull()
                ?: observedWeeksInActivePeriods.firstOrNull()
                ?: firstActivePeriode?.let(::startWeek445)
            observedWeeksInActivePeriods.isNotEmpty() -> observedWeeksInActivePeriods.first()
            filteredWeekNums.isNotEmpty() -> filteredWeekNums.first()
            firstActivePeriode != null -> startWeek445(firstActivePeriode)
            else -> activeWeekNum
        }

        val w5TargetKeys: List<Long> = if (minWeekNum != null) {
            stepBackWeekKeys(startWeek = minWeekNum, count = 5, allWeekKeys = allWeekKeySet)
        } else {
            emptyList()
        }
        val w13TargetKeys: List<Long> = if (minWeekNum != null) {
            stepBackWeekKeys(startWeek = minWeekNum, count = 13, allWeekKeys = allWeekKeySet)
        } else {
            emptyList()
        }

        val w5Keys = w5TargetKeys.filterTo(HashSet()) { it in allWeekKeySet }
        val w13Keys = w13TargetKeys.filterTo(HashSet()) { it in allWeekKeySet }
        val w5RangeLabel = formatWeekRangeLabel(if (w5Keys.isNotEmpty()) w5Keys else w5TargetKeys)
        val w13RangeLabel = formatWeekRangeLabel(if (w13Keys.isNotEmpty()) w13Keys else w13TargetKeys)

        // Expected weeks for active selection (respects 4-4-5 variable weeks per period & actual data)
        val latestKnownPeriode = allPeriodeNums.lastOrNull()
        val activePeriodExpectedWeeks = when {
            explicitWeeks.isNotEmpty() -> max(1, explicitWeeks.size)
            isDateRangeMode && filteredWeekNums.isNotEmpty() -> max(1, filteredWeekNums.size)
            activePeriodeNums.isNotEmpty() -> activePeriodeNums.sumOf { pNum ->
                val observedCount = periodToWeeks[pNum]?.size ?: 0
                val std445 = weeksInPeriod445(pNum)
                if (pNum == latestKnownPeriode) {
                    max(observedCount, std445)
                } else {
                    if (observedCount > 0) observedCount else std445
                }
            }.coerceAtLeast(1)
            else -> 4
        }

        // LM: 1 periode tersedia tepat sebelum periode paling awal yang dipilih
        val lmPeriodeNum: Int? = firstActivePeriode?.let { first ->
            allPeriodeNums.lastOrNull { it < first } ?: if (first > 1) first - 1 else null
        }

        val activePeriodLabel = if (isDateRangeMode) {
            FilterStateCodec.formatDateRangeChip(globalFilter.fromDate, globalFilter.toDate)
        } else if (activePeriodeNums.isNotEmpty()) {
            M245Formatters.formatActivePeriodsSummary(activePeriodeNums.map { "P%02d".format(it) })
        } else {
            "—"
        }

        val activeWeeksRangeLabel = when {
            filteredWeekNums.isNotEmpty() -> formatWeekRangeLabel(filteredWeekNums.map(Int::toLong))
            observedWeeksInActivePeriods.isNotEmpty() -> formatWeekRangeLabel(observedWeeksInActivePeriods.map(Int::toLong))
            minWeekNum != null -> "W$minWeekNum"
            else -> ""
        }

        val anchorLabel = buildString {
            if (activePeriodLabel != "—") append(activePeriodLabel)
            if (activeWeeksRangeLabel.isNotEmpty()) {
                if (isNotEmpty()) append(" · ")
                append(activeWeeksRangeLabel)
            }
            if (isEmpty()) append("—")
        }

        return AggregateAnchor(
            activeYear = 0,
            activeWeekKey = activeWeekNum?.toLong(),
            activeWeekNum = activeWeekNum,
            activePeriodeKey = lastActivePeriode?.toLong(),
            activePeriodeNum = lastActivePeriode,
            activePeriodeNums = activePeriodeNums,
            activePeriodLabel = activePeriodLabel,
            isDateRangeMode = isDateRangeMode,
            mtdStartWeekKey = minWeekNum?.toLong(),
            activePeriodExpectedWeeks = activePeriodExpectedWeeks,
            w5TargetKeys = w5TargetKeys,
            w13TargetKeys = w13TargetKeys,
            w5Keys = w5Keys,
            w13Keys = w13Keys,
            w5RangeLabel = w5RangeLabel,
            w13RangeLabel = w13RangeLabel,
            lmPeriodeKey = lmPeriodeNum?.toLong(),
            lmPeriodeNum = lmPeriodeNum,
            lyPeriodeKey = null,
            anchorLabel = anchorLabel
        )
    }

    /**
     * Menghitung ringkasan agregat MTD / 5W / 13W / LM keseluruhan (tanpa breakdown entitas).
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
     * SATU-SATUNYA fungsi perhitungan MTD, 5W, 13W, dan LM tingkat layar sekaligus per entitas
     * (Outlet, Salesman, Produk/SKU, Target Harian) dalam satu lintasan.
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
            var carton = 0.0
            var hasFaktur = false
            val weeks = HashSet<Long>()
        }

        val entityCurMap = if (keyExtractor != null) HashMap<String, EntCurAcc>() else null

        for (r in activeSource) {
            val oms = rowOmset(r)
            val ctn = rowCarton(r)
            currentOmset += oms
            currentCarton += ctn
            val wk = weekNumberOf(r)?.toLong()
            if (wk != null) curWeekSet.add(wk)

            if (keyExtractor != null && entityCurMap != null) {
                val key = keyExtractor(r)
                if (key.isNotEmpty()) {
                    val acc = entityCurMap.getOrPut(key) { EntCurAcc() }
                    acc.omset += oms
                    acc.carton += ctn
                    if (r.tt == "F" && oms > 0.0) acc.hasFaktur = true
                    if (wk != null) acc.weeks.add(wk)
                }
            }
        }

        val currentWeeks = max(1, curWeekSet.size)
        val currentWeeklyOmset = if (activeSource.isEmpty()) 0.0 else currentOmset / currentWeeks.toDouble()
        val currentWeeklyCarton = if (activeSource.isEmpty()) 0.0 else currentCarton / currentWeeks.toDouble()

        // Non-time filtered rows (mengikuti Salesman & semua dimensi non-waktu) untuk riwayat 5W / 13W / LM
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
            val wk = weekNumberOf(r)?.toLong()
            val pk = periodNumberOf(r)?.toLong()
            val oms = rowOmset(r)
            val ctn = rowCarton(r)

            val in5w = wk != null && anchor.w5Keys.contains(wk)
            val in13w = wk != null && anchor.w13Keys.contains(wk)
            val inLm = pk != null && anchor.lmPeriodeKey != null && pk == anchor.lmPeriodeKey

            if (in5w) {
                w5Omset += oms
                w5Carton += ctn
                w5SeenWeeks.add(wk)
            }
            if (in13w) {
                w13Omset += oms
                w13Carton += ctn
                w13SeenWeeks.add(wk)
            }
            if (inLm) {
                lmOmset += oms
                lmCarton += ctn
                if (wk != null) lmSeenWeeks.add(wk)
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
        val hasLm = lmSeenWeeks.isNotEmpty() || (anchor.lmPeriodeKey != null && lmOmset != 0.0)

        val lmWeeks = max(1, lmSeenWeeks.size)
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

        val summary = AggregateBenchmarkSummary(
            anchorLabel = anchor.anchorLabel,
            activePeriodLabel = anchor.activePeriodLabel,
            isDateRangeMode = anchor.isDateRangeMode,
            scopeFilterSummary = buildScopeFilterSummary(globalFilter, localFilter),
            activeWeek = anchor.activeWeekNum,
            minAnchorWeek = anchor.mtdStartWeekKey?.toInt(),
            activePeriode = anchor.activePeriodeNum,
            prevPeriode = anchor.lmPeriodeNum,
            activePeriodExpectedWeeks = anchor.activePeriodExpectedWeeks,
            currentOmset = currentOmset,
            currentWeeklyOmset = currentWeeklyOmset,
            currentCarton = currentCarton,
            currentWeeklyCarton = currentWeeklyCarton,
            currentWeeks = if (activeSource.isEmpty()) 0 else currentWeeks,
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
            totalLyOmset = null,
            lyWeeks = 0,
            deltaLyPct = null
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
            val curOms = cur?.omset ?: 0.0
            val curCtn = cur?.carton ?: 0.0
            val curW = if (cur != null) curOms / currentWeeks.toDouble() else 0.0
            val a5Oms = if (has5w) (hist?.oms5w ?: 0.0) / w5Divisor else 0.0
            val a13Oms = if (has13w) (hist?.oms13w ?: 0.0) / w13Divisor else 0.0
            val totLmOms = hist?.omsLm ?: 0.0
            val aLmOms = if (hasLm) totLmOms / lmWeeks.toDouble() else 0.0
            val a5Ctn = if (has5w) (hist?.ctn5w ?: 0.0) / w5Divisor else 0.0
            val a13Ctn = if (has13w) (hist?.ctn13w ?: 0.0) / w13Divisor else 0.0
            val totLmCtn = hist?.ctnLm ?: 0.0
            val aLmCtn = if (hasLm) totLmCtn / lmWeeks.toDouble() else 0.0

            perEntity[key] = EntityAggregateMetrics(
                currentOmset = curOms,
                currentCarton = curCtn,
                hasCurrentFaktur = cur?.hasFaktur == true,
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
