package com.example.domain

import com.example.data.local.OutletMasterEntity
import com.example.data.local.TransactionEntity
import com.example.domain.settings.SharedRuleEngine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

object M245AnalyticsEngine {

    private val numRegex = Regex("\\d+")

    private fun rowOmset(r: TransactionEntity): Double =
        if (r.tt == "F") r.amount else -r.amount

    private fun extractFirstInt(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        return numRegex.find(raw)?.value?.toIntOrNull()
    }

    fun computeDashboard(
        allRows: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        filterState: FilterState,
        localFilters: Map<FilterScope, LocalFilterState> = emptyMap(),
        workingDaysHk: Int,
        pvmDim: PvmDim,
        trendMode: TrendMode,
        trendMetric: TrendMetric
    ): DashboardComputedData {
        if (allRows.isEmpty() && allMasterOutlets.isEmpty()) {
            return DashboardComputedData()
        }

        val allMonths = allRows.asSequence()
            .map { it.periode.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedWith { a, b -> comparePeriods(a, b) }
            .toList()

        val effectiveActiveMonths = if (filterState.activeMonths.isNotEmpty()) {
            filterState.activeMonths
        } else {
            allMonths.toSet()
        }

        val monthScopedRows = if (allMonths.isNotEmpty() && effectiveActiveMonths.isNotEmpty()) {
            allRows.filter { effectiveActiveMonths.contains(it.periode.trim()) }
        } else {
            allRows
        }

        // Available filter options from monthScopedRows
        val availableOptions = EnumMapBuilder.buildFilterOptions(monthScopedRows, allMasterOutlets)

        // Compose Global Filter ∩ Local Filter Khusus per screen scope
        val overviewLocal = localFilters[FilterScope.OVERVIEW] ?: LocalFilterState()
        val outletLocal = localFilters[FilterScope.OUTLET] ?: LocalFilterState()
        val salesmanLocal = localFilters[FilterScope.SALESMAN] ?: LocalFilterState()
        val productLocal = localFilters[FilterScope.PRODUK] ?: LocalFilterState()

        val globalFilteredRows = monthScopedRows.filter { r ->
            UnifiedFilterEngine.matchTransaction(r, filterState)
        }
        val overviewRows = if (overviewLocal.isEmpty) {
            globalFilteredRows
        } else {
            globalFilteredRows.filter { r -> UnifiedFilterEngine.matchTransaction(r, filterState, overviewLocal) }
        }
        val outletScopedRows = if (outletLocal.isEmpty) {
            globalFilteredRows
        } else {
            globalFilteredRows.filter { r -> UnifiedFilterEngine.matchTransaction(r, filterState, outletLocal) }
        }
        val salesmanScopedRows = if (salesmanLocal.isEmpty) {
            globalFilteredRows
        } else {
            globalFilteredRows.filter { r -> UnifiedFilterEngine.matchTransaction(r, filterState, salesmanLocal) }
        }
        val productScopedRows = if (productLocal.isEmpty) {
            globalFilteredRows
        } else {
            globalFilteredRows.filter { r -> UnifiedFilterEngine.matchTransaction(r, filterState, productLocal) }
        }

        // Period warning (< 3 periods in entire loaded LBP dataset)
        val distinctFPeriods = allRows.asSequence()
            .filter { it.tt == "F" && it.periode.isNotBlank() }
            .map { it.periode.trim() }
            .distinct()
            .sortedWith { a, b -> comparePeriods(a, b) }
            .toList()
        val periodWarning = if (distinctFPeriods.size in 1..2) {
            distinctFPeriods.size to distinctFPeriods.joinToString(", ") { M245Formatters.formatMonthLabel(it) }
        } else {
            null
        }

        // Allowed salesmen active in LBP
        val allowedSalesmen = allRows.asSequence()
            .map { it.salesman.trim() }
            .filter { it.isNotEmpty() && it != "—" }
            .toHashSet()

        val (overviewMasterCount, overviewNotYet) = computeMasterAndNotYet(
            filteredRows = overviewRows,
            masterOutlets = allMasterOutlets,
            allowedSalesmen = allowedSalesmen,
            filterState = filterState,
            localFilter = overviewLocal
        )

        val kpi = computeKpiSummary(
            rows = overviewRows,
            masterCount = overviewMasterCount,
            notYetCount = overviewNotYet.size
        )

        val dailySnapshot = computeDailySnapshot(overviewRows, kpi)
        val pvm = computePvm(allRows, overviewRows, filterState, pvmDim)

        // Unified 5W / 13W / LM Aggregate Benchmark for Overview (LBP Week & Periode basis)
        val overviewBenchmark = AggregateBenchmarkEngine.computeOverallBenchmark(
            allRows = allRows,
            filteredRows = overviewRows,
            globalFilter = filterState,
            localFilter = overviewLocal
        )
        val comparison = if (overviewRows.isEmpty()) {
            null
        } else {
            ComparisonSummary(
                currentOmset = overviewBenchmark.currentOmset,
                currentWeekly = overviewBenchmark.currentWeeklyOmset,
                currentWeeks = overviewBenchmark.currentWeeks,
                prevPeriode = overviewBenchmark.prevPeriode,
                lastMonth = overviewBenchmark.totalLmOmset,
                lastMonthWeeks = max(1, overviewBenchmark.lmWeeks),
                deltaLmPct = overviewBenchmark.deltaLmPct,
                lastYear = overviewBenchmark.totalLyOmset,
                lastYearWeeks = max(1, overviewBenchmark.lyWeeks),
                deltaLyPct = overviewBenchmark.deltaLyPct,
                avg5w = overviewBenchmark.avg5wOmset,
                delta5wPct = overviewBenchmark.delta5wPct,
                avg13w = overviewBenchmark.avg13wOmset,
                delta13wPct = overviewBenchmark.delta13wPct,
                anchorLabel = overviewBenchmark.anchorLabel,
                availableW5Count = overviewBenchmark.availableW5Count,
                availableW13Count = overviewBenchmark.availableW13Count
            )
        }

        val trend = computeTrend(overviewRows, trendMode, trendMetric)

        // Channel Donut (Overview scope)
        val totalOverviewOmset = kpi.omset
        val channelMap = HashMap<String, Double>()
        for (r in overviewRows) {
            val ch = r.channel.ifBlank { "—" }
            channelMap[ch] = (channelMap[ch] ?: 0.0) + rowOmset(r)
        }
        val channels = channelMap.entries
            .sortedByDescending { it.value }
            .take(6)
            .map { (label, value) ->
                ChannelSlice(
                    label = label,
                    value = value,
                    sharePct = if (totalOverviewOmset > 0) (value / totalOverviewOmset) * 100.0 else 0.0
                )
            }

        // Overview top charts
        val overviewSalesmanTable = computeSalesmanPerformance(overviewRows, totalOverviewOmset, emptyMap())
        val topSalesmen = overviewSalesmanTable.take(8).map {
            RankedBarItem(
                key = it.salesman,
                label = it.salesman,
                subtitle = "EC ${M245Formatters.fmtDec1(it.efektifCall)} · ${it.oa} OA",
                value = it.omset,
                sharePct = it.sharePct
            )
        }
        val salesmanScatter = computeSalesmanScatter(overviewRows)

        val overviewProductTable = computeProductContribution(overviewRows, totalOverviewOmset, emptyMap())
        val topProducts = overviewProductTable.take(8).map {
            RankedBarItem(
                key = it.product,
                label = it.product,
                subtitle = "${it.pcode} · ${M245Formatters.fmtKtn(it.qtyCarton)}",
                value = it.omset,
                sharePct = it.sharePct
            )
        }
        val regions = computeRegions(overviewRows, totalOverviewOmset)

        // Salesman screen scope + Unified 5W / 13W / LM per Salesman
        val (salesmanMasterCount, salesmanNotYet) = if (salesmanLocal == overviewLocal) {
            overviewMasterCount to overviewNotYet
        } else {
            computeMasterAndNotYet(salesmanScopedRows, allMasterOutlets, allowedSalesmen, filterState, salesmanLocal)
        }
        val salesmanKpi = if (salesmanLocal == overviewLocal) {
            kpi
        } else {
            computeKpiSummary(salesmanScopedRows, salesmanMasterCount, salesmanNotYet.size)
        }
        val (salesmanBenchmark, salesmanAggMap) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = salesmanScopedRows,
            globalFilter = filterState,
            localFilter = salesmanLocal,
            fakturOnly = false,
            keyExtractor = { it.salesman.ifBlank { "—" } }
        )
        val salesmanTable = computeSalesmanPerformance(salesmanScopedRows, salesmanKpi.omset, salesmanAggMap)
        val activeSalesmanCount = salesmanScopedRows.asSequence().map { it.salesman }.filter { it.isNotBlank() }.distinct().count()

        // Product screen scope + Unified 5W / 13W / LM per SKU
        val productKpi = if (productLocal == overviewLocal) {
            kpi
        } else {
            computeKpiSummary(productScopedRows, 0, 0)
        }
        val (productBenchmark, productAggMap) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = productScopedRows,
            globalFilter = filterState,
            localFilter = productLocal,
            fakturOnly = false,
            keyExtractor = { it.pcode.ifBlank { it.product } }
        )
        val productTable = computeProductContribution(productScopedRows, productKpi.omset, productAggMap)
        val activeSkus = productScopedRows.asSequence().map { it.pcode }.filter { it.isNotBlank() }.distinct().count()
        val activeSubbrands = productScopedRows.asSequence().map { it.subbrand }.filter { it.isNotBlank() }.distinct().count()

        // Outlet screen scope + Unified 5W / 13W / LM per Outlet (LBP Week & Periode basis)
        val (outletMasterCount, outletNotYet) = if (outletLocal == overviewLocal) {
            overviewMasterCount to overviewNotYet
        } else {
            computeMasterAndNotYet(outletScopedRows, allMasterOutlets, allowedSalesmen, filterState, outletLocal)
        }
        val outletKpi = if (outletLocal == overviewLocal) {
            kpi
        } else {
            computeKpiSummary(outletScopedRows, outletMasterCount, outletNotYet.size)
        }
        val (outletBenchmark, outletAggMap) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = outletScopedRows,
            globalFilter = filterState,
            localFilter = outletLocal,
            fakturOnly = false,
            keyExtractor = { it.outletNo.trim().ifEmpty { it.outlet.trim() } }
        )
        val (outAktif, outBelum, outSemua) = computeOutletMonitoring(
            allRows = allRows,
            filteredRows = outletScopedRows,
            notYetOutlets = outletNotYet,
            outletBenchmark = outletBenchmark,
            outletAggregates = outletAggMap,
            workingDaysHk = workingDaysHk
        )

        return DashboardComputedData(
            allMonths = allMonths,
            activePeriodWarnings = periodWarning,
            availableOptions = availableOptions,
            filteredRowCount = globalFilteredRows.size,
            totalRowCount = allRows.size,
            kpi = kpi,
            outletKpi = outletKpi,
            salesmanKpi = salesmanKpi,
            productKpi = productKpi,
            overviewBenchmark = overviewBenchmark,
            outletBenchmark = outletBenchmark,
            salesmanBenchmark = salesmanBenchmark,
            productBenchmark = productBenchmark,
            dailySnapshot = dailySnapshot,
            pvm = pvm,
            comparison = comparison,
            trend = trend,
            channels = channels,
            topSalesmen = topSalesmen,
            topProducts = topProducts,
            regions = regions,
            salesmanScatter = salesmanScatter,
            salesmanTable = salesmanTable,
            activeSalesmanCount = activeSalesmanCount,
            outletRowsAktif = outAktif,
            outletRowsBelum = outBelum,
            outletRowsSemua = outSemua,
            notYetOutletsRaw = outletNotYet,
            productTable = productTable,
            activeSkuCount = activeSkus,
            activeSubbrandCount = activeSubbrands
        )
    }

    // ═════════════════════════════════════════════════════════════════════════
    // LAZY PER-TAB ANALYTICS PIPELINE (Base Context + On-Demand Tab Slices)
    // ═════════════════════════════════════════════════════════════════════════

    data class DashboardBaseContext(
        val allMonths: List<String>,
        val activePeriodWarnings: Pair<Int, String>?,
        val availableOptions: Map<FilterDimension, List<String>>,
        val globalFilteredRows: List<TransactionEntity>,
        val allowedSalesmen: Set<String>,
        val totalRowCount: Int
    )

    data class OverviewSliceData(
        val kpi: KpiSummary,
        val overviewBenchmark: AggregateBenchmarkSummary,
        val dailySnapshot: DailySnapshot?,
        val pvm: PvmAnalysis?,
        val comparison: ComparisonSummary?,
        val trend: TrendAnalytics,
        val channels: List<ChannelSlice>,
        val topSalesmen: List<RankedBarItem>,
        val topProducts: List<RankedBarItem>,
        val regions: List<RegionSummaryRow>,
        val salesmanScatter: List<SalesmanScatterPoint>
    )

    data class SalesmanSliceData(
        val salesmanKpi: KpiSummary,
        val salesmanBenchmark: AggregateBenchmarkSummary,
        val salesmanTable: List<SalesmanPerformanceRow>,
        val activeSalesmanCount: Int
    )

    data class ProductSliceData(
        val productKpi: KpiSummary,
        val productBenchmark: AggregateBenchmarkSummary,
        val productTable: List<ProductContributionRow>,
        val activeSkuCount: Int,
        val activeSubbrandCount: Int
    )

    data class OutletSliceData(
        val outletKpi: KpiSummary,
        val outletBenchmark: AggregateBenchmarkSummary,
        val outletRowsAktif: List<OutletMonitoringRow>,
        val outletRowsBelum: List<OutletMonitoringRow>,
        val outletRowsSemua: List<OutletMonitoringRow>,
        val notYetOutletsRaw: List<OutletMasterEntity>
    )

    fun buildBaseContext(
        allRows: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        filterState: FilterState,
        knownMonths: List<String> = emptyList(),
        cachedAvailableOptions: Map<FilterDimension, List<String>>? = null
    ): DashboardBaseContext {
        if (allRows.isEmpty() && allMasterOutlets.isEmpty()) {
            return DashboardBaseContext(
                allMonths = knownMonths,
                activePeriodWarnings = null,
                availableOptions = emptyMap(),
                globalFilteredRows = emptyList(),
                allowedSalesmen = emptySet(),
                totalRowCount = 0
            )
        }

        val allMonths = if (knownMonths.isNotEmpty()) {
            knownMonths
        } else {
            allRows.asSequence()
                .map { it.periode.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sortedWith { a, b -> comparePeriods(a, b) }
                .toList()
        }

        val effectiveActiveMonths = if (filterState.activeMonths.isNotEmpty()) {
            filterState.activeMonths
        } else {
            allMonths.toSet()
        }

        val monthScopedRows = if (allMonths.isNotEmpty() && effectiveActiveMonths.isNotEmpty()) {
            allRows.filter { effectiveActiveMonths.contains(it.periode.trim()) }
        } else {
            allRows
        }

        val availableOptions = cachedAvailableOptions
            ?: EnumMapBuilder.buildFilterOptions(monthScopedRows, allMasterOutlets)

        val globalFilteredRows = monthScopedRows.filter { r ->
            UnifiedFilterEngine.matchTransaction(r, filterState)
        }

        val distinctFPeriods = allRows.asSequence()
            .filter { it.tt == "F" && it.periode.isNotBlank() }
            .map { it.periode.trim() }
            .distinct()
            .sortedWith { a, b -> comparePeriods(a, b) }
            .toList()
        val periodWarning = if (distinctFPeriods.size in 1..2 && knownMonths.size <= 2) {
            distinctFPeriods.size to distinctFPeriods.joinToString(", ") { M245Formatters.formatMonthLabel(it) }
        } else {
            null
        }

        val allowedSalesmen = allRows.asSequence()
            .map { it.salesman.trim() }
            .filter { it.isNotEmpty() && it != "—" }
            .toHashSet()

        return DashboardBaseContext(
            allMonths = allMonths,
            activePeriodWarnings = periodWarning,
            availableOptions = availableOptions,
            globalFilteredRows = globalFilteredRows,
            allowedSalesmen = allowedSalesmen,
            totalRowCount = allRows.size
        )
    }

    fun computeOverviewSlice(
        base: DashboardBaseContext,
        allRows: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        filterState: FilterState,
        overviewLocal: LocalFilterState,
        pvmDim: PvmDim,
        trendMode: TrendMode,
        trendMetric: TrendMetric
    ): OverviewSliceData {
        val overviewRows = if (overviewLocal.isEmpty) {
            base.globalFilteredRows
        } else {
            base.globalFilteredRows.filter { r ->
                UnifiedFilterEngine.matchTransaction(r, filterState, overviewLocal)
            }
        }
        val (overviewMasterCount, overviewNotYet) = computeMasterAndNotYet(
            filteredRows = overviewRows,
            masterOutlets = allMasterOutlets,
            allowedSalesmen = base.allowedSalesmen,
            filterState = filterState,
            localFilter = overviewLocal
        )
        val kpi = computeKpiSummary(
            rows = overviewRows,
            masterCount = overviewMasterCount,
            notYetCount = overviewNotYet.size
        )
        val dailySnapshot = computeDailySnapshot(overviewRows, kpi)
        val pvm = computePvm(allRows, overviewRows, filterState, pvmDim)
        val overviewBenchmark = AggregateBenchmarkEngine.computeOverallBenchmark(
            allRows = allRows,
            filteredRows = overviewRows,
            globalFilter = filterState,
            localFilter = overviewLocal
        )
        val comparison = if (overviewRows.isEmpty()) {
            null
        } else {
            ComparisonSummary(
                currentOmset = overviewBenchmark.currentOmset,
                currentWeekly = overviewBenchmark.currentWeeklyOmset,
                currentWeeks = overviewBenchmark.currentWeeks,
                prevPeriode = overviewBenchmark.prevPeriode,
                lastMonth = overviewBenchmark.totalLmOmset,
                lastMonthWeeks = max(1, overviewBenchmark.lmWeeks),
                deltaLmPct = overviewBenchmark.deltaLmPct,
                lastYear = overviewBenchmark.totalLyOmset,
                lastYearWeeks = max(1, overviewBenchmark.lyWeeks),
                deltaLyPct = overviewBenchmark.deltaLyPct,
                avg5w = overviewBenchmark.avg5wOmset,
                delta5wPct = overviewBenchmark.delta5wPct,
                avg13w = overviewBenchmark.avg13wOmset,
                delta13wPct = overviewBenchmark.delta13wPct,
                anchorLabel = overviewBenchmark.anchorLabel,
                availableW5Count = overviewBenchmark.availableW5Count,
                availableW13Count = overviewBenchmark.availableW13Count
            )
        }
        val trend = computeTrend(overviewRows, trendMode, trendMetric)
        val totalOverviewOmset = kpi.omset
        val channelMap = HashMap<String, Double>()
        for (r in overviewRows) {
            val ch = r.channel.ifBlank { "—" }
            channelMap[ch] = (channelMap[ch] ?: 0.0) + rowOmset(r)
        }
        val channels = channelMap.entries
            .sortedByDescending { it.value }
            .take(6)
            .map { (label, value) ->
                ChannelSlice(
                    label = label,
                    value = value,
                    sharePct = if (totalOverviewOmset > 0) (value / totalOverviewOmset) * 100.0 else 0.0
                )
            }

        val overviewSalesmanTable = computeSalesmanPerformance(overviewRows, totalOverviewOmset, emptyMap())
        val topSalesmen = overviewSalesmanTable.take(8).map {
            RankedBarItem(
                key = it.salesman,
                label = it.salesman,
                subtitle = "EC ${M245Formatters.fmtDec1(it.efektifCall)} · ${it.oa} OA",
                value = it.omset,
                sharePct = it.sharePct
            )
        }
        val salesmanScatter = computeSalesmanScatter(overviewRows)

        val overviewProductTable = computeProductContribution(overviewRows, totalOverviewOmset, emptyMap())
        val topProducts = overviewProductTable.take(8).map {
            RankedBarItem(
                key = it.product,
                label = it.product,
                subtitle = "${it.pcode} · ${M245Formatters.fmtKtn(it.qtyCarton)}",
                value = it.omset,
                sharePct = it.sharePct
            )
        }
        val regions = computeRegions(overviewRows, totalOverviewOmset)

        return OverviewSliceData(
            kpi = kpi,
            overviewBenchmark = overviewBenchmark,
            dailySnapshot = dailySnapshot,
            pvm = pvm,
            comparison = comparison,
            trend = trend,
            channels = channels,
            topSalesmen = topSalesmen,
            topProducts = topProducts,
            regions = regions,
            salesmanScatter = salesmanScatter
        )
    }

    fun computeSalesmanSlice(
        base: DashboardBaseContext,
        allRows: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        filterState: FilterState,
        salesmanLocal: LocalFilterState
    ): SalesmanSliceData {
        val salesmanScopedRows = if (salesmanLocal.isEmpty) {
            base.globalFilteredRows
        } else {
            base.globalFilteredRows.filter { r ->
                UnifiedFilterEngine.matchTransaction(r, filterState, salesmanLocal)
            }
        }
        val (salesmanMasterCount, salesmanNotYet) = computeMasterAndNotYet(
            filteredRows = salesmanScopedRows,
            masterOutlets = allMasterOutlets,
            allowedSalesmen = base.allowedSalesmen,
            filterState = filterState,
            localFilter = salesmanLocal
        )
        val salesmanKpi = computeKpiSummary(salesmanScopedRows, salesmanMasterCount, salesmanNotYet.size)
        val (salesmanBenchmark, salesmanAggMap) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = salesmanScopedRows,
            globalFilter = filterState,
            localFilter = salesmanLocal,
            fakturOnly = false,
            keyExtractor = { it.salesman.ifBlank { "—" } }
        )
        val salesmanTable = computeSalesmanPerformance(salesmanScopedRows, salesmanKpi.omset, salesmanAggMap)
        val activeSalesmanCount = salesmanScopedRows.asSequence()
            .map { it.salesman }
            .filter { it.isNotBlank() }
            .distinct()
            .count()

        return SalesmanSliceData(
            salesmanKpi = salesmanKpi,
            salesmanBenchmark = salesmanBenchmark,
            salesmanTable = salesmanTable,
            activeSalesmanCount = activeSalesmanCount
        )
    }

    fun computeProductSlice(
        base: DashboardBaseContext,
        allRows: List<TransactionEntity>,
        filterState: FilterState,
        productLocal: LocalFilterState
    ): ProductSliceData {
        val productScopedRows = if (productLocal.isEmpty) {
            base.globalFilteredRows
        } else {
            base.globalFilteredRows.filter { r ->
                UnifiedFilterEngine.matchTransaction(r, filterState, productLocal)
            }
        }
        val productKpi = computeKpiSummary(productScopedRows, 0, 0)
        val (productBenchmark, productAggMap) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = productScopedRows,
            globalFilter = filterState,
            localFilter = productLocal,
            fakturOnly = false,
            keyExtractor = { it.pcode.ifBlank { it.product } }
        )
        val productTable = computeProductContribution(productScopedRows, productKpi.omset, productAggMap)
        val activeSkus = productScopedRows.asSequence().map { it.pcode }.filter { it.isNotBlank() }.distinct().count()
        val activeSubbrands = productScopedRows.asSequence().map { it.subbrand }.filter { it.isNotBlank() }.distinct().count()

        return ProductSliceData(
            productKpi = productKpi,
            productBenchmark = productBenchmark,
            productTable = productTable,
            activeSkuCount = activeSkus,
            activeSubbrandCount = activeSubbrands
        )
    }

    fun computeOutletSlice(
        base: DashboardBaseContext,
        allRows: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        filterState: FilterState,
        outletLocal: LocalFilterState,
        workingDaysHk: Int
    ): OutletSliceData {
        val outletScopedRows = if (outletLocal.isEmpty) {
            base.globalFilteredRows
        } else {
            base.globalFilteredRows.filter { r ->
                UnifiedFilterEngine.matchTransaction(r, filterState, outletLocal)
            }
        }
        val (outletMasterCount, outletNotYet) = computeMasterAndNotYet(
            filteredRows = outletScopedRows,
            masterOutlets = allMasterOutlets,
            allowedSalesmen = base.allowedSalesmen,
            filterState = filterState,
            localFilter = outletLocal
        )
        val outletKpi = computeKpiSummary(outletScopedRows, outletMasterCount, outletNotYet.size)
        val (outletBenchmark, outletAggMap) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = outletScopedRows,
            globalFilter = filterState,
            localFilter = outletLocal,
            fakturOnly = false,
            keyExtractor = { it.outletNo.trim().ifEmpty { it.outlet.trim() } }
        )
        val (outAktif, outBelum, outSemua) = computeOutletMonitoring(
            allRows = allRows,
            filteredRows = outletScopedRows,
            notYetOutlets = outletNotYet,
            outletBenchmark = outletBenchmark,
            outletAggregates = outletAggMap,
            workingDaysHk = workingDaysHk
        )

        return OutletSliceData(
            outletKpi = outletKpi,
            outletBenchmark = outletBenchmark,
            outletRowsAktif = outAktif,
            outletRowsBelum = outBelum,
            outletRowsSemua = outSemua,
            notYetOutletsRaw = outletNotYet
        )
    }

    fun matchTransaction(
        r: TransactionEntity,
        f: FilterState,
        ignoreTime: Boolean = false,
        localFilter: LocalFilterState = LocalFilterState()
    ): Boolean = UnifiedFilterEngine.matchTransaction(r, f, localFilter, ignoreTime = ignoreTime)

    private fun matchOutlet(
        o: OutletMasterEntity,
        f: FilterState,
        localFilter: LocalFilterState = LocalFilterState()
    ): Boolean = UnifiedFilterEngine.matchOutlet(o, f, localFilter)

    private fun computeMasterAndNotYet(
        filteredRows: List<TransactionEntity>,
        masterOutlets: List<OutletMasterEntity>,
        allowedSalesmen: Set<String>,
        filterState: FilterState,
        localFilter: LocalFilterState = LocalFilterState()
    ): Pair<Int, List<OutletMasterEntity>> {
        if (masterOutlets.isEmpty()) return 0 to emptyList()

        val txNo = HashSet<String>()
        val txNameUpper = HashSet<String>()
        val txKey = HashSet<String>()

        for (r in filteredRows) {
            if (r.tt != "F") continue
            val no = r.outletNo.trim()
            val nm = r.outlet.trim()
            if (no.isNotEmpty()) txNo.add(no)
            if (nm.isNotEmpty()) txNameUpper.add(nm.uppercase(Locale.ROOT))
            if (no.isNotEmpty() && nm.isNotEmpty()) txKey.add("$no|$nm")
            if (r.outletKey.isNotEmpty()) txKey.add(r.outletKey)
        }

        var masterCount = 0
        val notYet = ArrayList<OutletMasterEntity>()
        val seen = HashSet<String>()

        for (o in masterOutlets) {
            val no = o.outletNo.trim()
            val nm = o.outlet.trim()
            val dedupId = no.ifEmpty { nm }
            if (dedupId.isEmpty() || !seen.add(dedupId)) continue

            val sm = o.salesman.trim()
            if (sm.isNotEmpty() && sm != "—" && allowedSalesmen.isNotEmpty() && !allowedSalesmen.contains(sm)) {
                continue
            }
            if (!matchOutlet(o, filterState, localFilter)) continue

            masterCount++

            val matchedNo = no.isNotEmpty() && txNo.contains(no)
            val matchedName = nm.isNotEmpty() && txNameUpper.contains(nm.uppercase(Locale.ROOT))
            val matchedKey = (no.isNotEmpty() && nm.isNotEmpty() && txKey.contains("$no|$nm")) ||
                (no.isNotEmpty() && txKey.contains(no)) ||
                (nm.isNotEmpty() && txKey.contains(nm))

            if (!matchedNo && !matchedName && !matchedKey) {
                notYet.add(o)
            }
        }

        return masterCount to notYet
    }

    fun computeKpiSummary(
        rows: List<TransactionEntity>,
        masterCount: Int = 0,
        notYetCount: Int = 0
    ): KpiSummary {
        if (rows.isEmpty()) {
            return KpiSummary(masterCount = masterCount, notYetCount = notYetCount)
        }

        var omset = 0.0
        var grossF = 0.0
        var grossR = 0.0
        var qtyCarton = 0.0
        val fAmounts = ArrayList<Double>(rows.size)

        for (r in rows) {
            omset += rowOmset(r)
            if (r.netCarton.isFinite()) qtyCarton += r.netCarton
            if (r.tt == "F") {
                grossF += r.amount
                fAmounts.add(r.amount)
            } else if (r.tt == "R") {
                grossR += r.amount
            }
        }

        val prod = SharedRuleEngine.computeProductivityMetrics(rows)
        val retRate = if (grossF > 0.0) (grossR / grossF) * 100.0 else 0.0
        val medianTrx = computeMedian(fAmounts)
        val stdDevTrx = computeStdDev(fAmounts)

        return KpiSummary(
            lines = rows.size,
            omset = omset,
            grossF = grossF,
            grossR = grossR,
            retRate = retRate,
            oa = prod.oa,
            masterCount = masterCount,
            notYetCount = notYetCount,
            invoices = prod.invoiceCount,
            qtyCarton = qtyCarton,
            efektifCall = prod.ec,
            avgIpt = prod.ipt,
            medianTrx = medianTrx,
            stdDevTrx = stdDevTrx,
            hkDays = prod.hkRealized
        )
    }

    private fun computeDailySnapshot(
        filteredRows: List<TransactionEntity>,
        overallKpi: KpiSummary
    ): DailySnapshot? {
        val days = filteredRows.asSequence().map { it.day }.filter { it.length >= 10 }.distinct().sorted().toList()
        if (days.isEmpty()) return null

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayStr = sdf.format(Calendar.getInstance().time)
        val isLive = days.contains(todayStr)
        val refDate = if (isLive) todayStr else days.last()
        val yestDate = shiftIsoDay(refDate, -1)

        val todayRows = filteredRows.filter { it.day == refDate }
        val yestRows = filteredRows.filter { it.day == yestDate }

        val todayKpi = computeKpiSummary(todayRows)
        val yestKpi = computeKpiSummary(yestRows)
        val avgDaily = if (overallKpi.hkDays > 0) overallKpi.omset / overallKpi.hkDays.toDouble() else 0.0

        val dPrev = if (yestKpi.omset > 0.0) ((todayKpi.omset - yestKpi.omset) / yestKpi.omset) * 100.0 else null
        val dAvg = if (avgDaily > 0.0) ((todayKpi.omset - avgDaily) / avgDaily) * 100.0 else null
        val dIpt = if (yestKpi.avgIpt > 0.0) ((todayKpi.avgIpt - yestKpi.avgIpt) / yestKpi.avgIpt) * 100.0 else null

        return DailySnapshot(
            refDate = refDate,
            isLiveToday = isLive,
            hkDays = overallKpi.hkDays,
            omset = todayKpi.omset,
            avgDailyOmset = avgDaily,
            deltaVsYesterdayPct = dPrev,
            deltaVsAvgPct = dAvg,
            invoices = todayKpi.invoices,
            yesterdayInvoices = yestKpi.invoices,
            oa = todayKpi.oa,
            yesterdayOa = yestKpi.oa,
            qtyCarton = todayKpi.qtyCarton,
            yesterdayCarton = yestKpi.qtyCarton,
            avgIpt = todayKpi.avgIpt,
            overallAvgIpt = overallKpi.avgIpt,
            deltaIptPct = dIpt,
            efektifCall = todayKpi.efektifCall,
            yesterdayEc = yestKpi.efektifCall,
            retRate = todayKpi.retRate,
            yesterdayRetRate = yestKpi.retRate
        )
    }

    private fun computePvm(
        allRows: List<TransactionEntity>,
        filteredRows: List<TransactionEntity>,
        filterState: FilterState,
        dim: PvmDim
    ): PvmAnalysis? {
        val selectedPeriods = filterState.selections[FilterDimension.PERIODE].orEmpty()
        val periodNumsFromFilter = selectedPeriods.mapNotNull(::extractFirstInt)
        val filteredPeriodNums = filteredRows.mapNotNull { extractFirstInt(it.periode) }.distinct()

        val activePeriode = when {
            periodNumsFromFilter.isNotEmpty() -> periodNumsFromFilter.maxOrNull()
            filteredPeriodNums.isNotEmpty() -> filteredPeriodNums.maxOrNull()
            else -> null
        } ?: return null

        if (activePeriode <= 1) return null
        val prevPeriode = activePeriode - 1

        val currRows = allRows.filter {
            extractFirstInt(it.periode) == activePeriode &&
                it.tt == "F" &&
                matchTransaction(it, filterState, ignoreTime = true)
        }
        val prevRows = allRows.filter {
            extractFirstInt(it.periode) == prevPeriode &&
                it.tt == "F" &&
                matchTransaction(it, filterState, ignoreTime = true)
        }

        if (currRows.isEmpty() || prevRows.isEmpty()) return null

        data class Bucket(var qty: Double = 0.0, var rev: Double = 0.0, var label: String = "")

        fun aggregate(list: List<TransactionEntity>): Map<String, Bucket> {
            val map = HashMap<String, Bucket>()
            for (r in list) {
                val (key, lbl) = when (dim) {
                    PvmDim.DIVISI -> r.divisi to r.divisi
                    PvmDim.PRODUCT -> r.pcode.ifBlank { r.product } to r.product
                    PvmDim.SUBBRAND -> r.subbrand to r.subbrand
                }
                if (key.isBlank()) continue
                val b = map.getOrPut(key) { Bucket(label = lbl) }
                if (r.netCarton.isFinite() && r.netCarton > 0.0) b.qty += r.netCarton
                b.rev += r.amount
            }
            return map
        }

        val curMap = aggregate(currRows)
        val prevMap = aggregate(prevRows)
        val totalCur = curMap.values.sumOf { it.rev }
        val totalPrev = prevMap.values.sumOf { it.rev }
        if (totalPrev <= 0.0) return null

        var priceEffect = 0.0
        var volumeEffect = 0.0
        var mixEffect = 0.0
        val movers = ArrayList<PvmMover>()

        val allKeys = HashSet<String>().apply {
            addAll(curMap.keys)
            addAll(prevMap.keys)
        }

        for (k in allKeys) {
            val c = curMap[k] ?: Bucket(label = prevMap[k]?.label.orEmpty())
            val p = prevMap[k] ?: Bucket(label = c.label)

            val curPrice = if (c.qty > 0.0) c.rev / c.qty else 0.0
            val prevPrice = if (p.qty > 0.0) p.rev / p.qty else 0.0

            val pEff = (curPrice - prevPrice) * c.qty
            val vEff = (c.qty - p.qty) * prevPrice
            val delta = c.rev - p.rev
            val mEff = delta - pEff - vEff

            priceEffect += pEff
            volumeEffect += vEff
            mixEffect += mEff

            if (abs(delta) > 0.0) {
                movers.add(
                    PvmMover(
                        key = k,
                        name = c.label.ifBlank { p.label.ifBlank { k } },
                        delta = delta,
                        qtyPrev = p.qty,
                        qtyCur = c.qty,
                        pricePrev = prevPrice,
                        priceCur = curPrice
                    )
                )
            }
        }

        movers.sortByDescending { abs(it.delta) }

        return PvmAnalysis(
            dim = dim,
            currentPeriode = activePeriode,
            prevPeriode = prevPeriode,
            filteredPeriodCount = filteredPeriodNums.size,
            totalChange = totalCur - totalPrev,
            totalQtyPrev = prevMap.values.sumOf { it.qty },
            totalQtyCur = curMap.values.sumOf { it.qty },
            priceEffect = priceEffect,
            volumeEffect = volumeEffect,
            mixEffect = mixEffect,
            pctPrice = (priceEffect / totalPrev) * 100.0,
            pctVolume = (volumeEffect / totalPrev) * 100.0,
            pctMix = (mixEffect / totalPrev) * 100.0,
            topMovers = movers.take(5)
        )
    }

    private fun computeTrend(
        rows: List<TransactionEntity>,
        mode: TrendMode,
        metric: TrendMetric
    ): TrendAnalytics {
        if (rows.isEmpty()) {
            return TrendAnalytics(emptyList(), "FLAT", "Belum ada data", null, null, 0)
        }

        val map = HashMap<String, Double>()
        for (r in rows) {
            val key = when (mode) {
                TrendMode.DAY -> r.day
                TrendMode.WEEK -> r.week
                TrendMode.MONTH -> if (r.day.length >= 7) r.day.take(7) else ""
                TrendMode.PERIOD -> r.periode
            }
            if (key.isBlank()) continue
            val value = if (metric == TrendMetric.CARTON) {
                if (r.netCarton.isFinite()) r.netCarton else 0.0
            } else {
                rowOmset(r)
            }
            map[key] = (map[key] ?: 0.0) + value
        }

        val sortedEntries = map.entries.sortedWith { a, b ->
            when (mode) {
                TrendMode.WEEK, TrendMode.PERIOD -> comparePeriods(a.key, b.key)
                else -> a.key.compareTo(b.key)
            }
        }

        val points = sortedEntries.map { (k, v) ->
            val label = if (mode == TrendMode.DAY && k.length >= 10) {
                "${k.substring(8, 10)}/${k.substring(5, 7)}"
            } else {
                k
            }
            TrendPoint(key = k, label = label, value = v)
        }

        val values = points.map { it.value }
        if (values.size < 5) {
            return TrendAnalytics(points, "FLAT", "Data < 5 titik", null, null, 0)
        }

        // Linear regression slope for 7-step forecast & trend direction
        val n = values.size
        val meanX = (n - 1) / 2.0
        val meanY = values.average()
        var num = 0.0
        var den = 0.0
        for (i in values.indices) {
            val dx = i - meanX
            num += dx * (values[i] - meanY)
            den += dx * dx
        }
        val slope = if (den > 0.0) num / den else 0.0
        val intercept = meanY - slope * meanX

        var projection7 = 0.0
        for (step in 0 until 7) {
            projection7 += max(0.0, intercept + slope * (n + step))
        }

        val relSlopePct = if (abs(meanY) > 0.0) (slope / abs(meanY)) * 100.0 else 0.0
        val (dir, interp) = when {
            relSlopePct > 1.2 -> "UP" to "Tren Naik Signifikan"
            relSlopePct < -1.2 -> "DOWN" to "Tren Menurun"
            else -> "FLAT" to "Tren Stabil"
        }

        val half = max(2, minOf(7, n / 2))
        val recentAvg = values.takeLast(half).average()
        val priorAvg = values.dropLast(half).takeLast(half).let { if (it.isEmpty()) meanY else it.average() }
        val velocityPct = if (abs(priorAvg) > 0.0) ((recentAvg - priorAvg) / abs(priorAvg)) * 100.0 else null

        val sd = computeStdDev(values)
        val anomalyCount = if (sd > 0.0) {
            values.count { abs(it - meanY) / sd > 2.1 }
        } else {
            0
        }

        return TrendAnalytics(
            points = points,
            direction = dir,
            interpretation = interp,
            projection7Steps = projection7,
            velocityPct = velocityPct,
            anomalyCount = anomalyCount
        )
    }

    private fun computeSalesmanPerformance(
        rows: List<TransactionEntity>,
        totalOmset: Double,
        aggregates: Map<String, EntityAggregateMetrics>
    ): List<SalesmanPerformanceRow> {
        class Acc {
            var omset = 0.0
            var carton = 0.0
            var lines = 0
            val hkDays = HashSet<String>()
            val outlets = HashSet<String>()
            val invoices = HashSet<String>()
            val ecCalls = HashSet<String>()
        }

        val map = HashMap<String, Acc>()
        for (r in rows) {
            val sm = r.salesman.ifBlank { "—" }
            val acc = map.getOrPut(sm) { Acc() }
            acc.omset += rowOmset(r)
            if (r.netCarton.isFinite()) acc.carton += r.netCarton
            acc.lines++
            if (r.tt == "F") {
                val day = r.day.trim()
                val outlet = r.outletKey.trim()
                if (day.isNotEmpty()) acc.hkDays.add(day)
                if (outlet.isNotEmpty()) {
                    acc.outlets.add(outlet)
                    if (day.isNotEmpty()) acc.ecCalls.add("$day|$outlet")
                }
                if (r.invoice.isNotBlank()) acc.invoices.add(r.invoice.trim())
            }
        }

        return map.entries.map { (sm, acc) ->
            val ec = if (acc.hkDays.isNotEmpty()) acc.ecCalls.size.toDouble() / acc.hkDays.size.toDouble() else 0.0
            val agg = aggregates[sm]
            SalesmanPerformanceRow(
                salesman = sm,
                omset = acc.omset,
                sharePct = if (totalOmset > 0.0) (acc.omset / totalOmset) * 100.0 else 0.0,
                qtyCarton = acc.carton,
                oa = acc.outlets.size,
                efektifCall = ec,
                invoices = acc.invoices.size,
                lineCount = acc.lines,
                avg5wOmset = agg?.avg5wOmset ?: 0.0,
                avg13wOmset = agg?.avg13wOmset ?: 0.0,
                avgLmOmset = agg?.avgLmOmset ?: 0.0,
                delta5wPct = agg?.delta5wPct,
                deltaLmPct = agg?.deltaLmPct
            )
        }.sortedByDescending { it.omset }
    }

    private fun computeSalesmanScatter(rows: List<TransactionEntity>): List<SalesmanScatterPoint> {
        class Acc {
            var omset = 0.0
            var carton = 0.0
            val days = HashSet<String>()
            val outlets = HashSet<String>()
            val ecCalls = HashSet<String>()
            val invoiceSkus = HashMap<String, HashSet<String>>()
        }

        val map = HashMap<String, Acc>()
        for (r in rows) {
            if (r.tt != "F") continue
            val acc = map.getOrPut(r.salesman) { Acc() }
            acc.omset += r.amount
            if (r.netCarton.isFinite()) acc.carton += r.netCarton
            val day = r.day.trim()
            val outlet = r.outletKey.trim()
            val inv = r.invoice.trim()
            val skuKey = SharedRuleEngine.skuKeyFor(r)
            if (day.isNotEmpty()) acc.days.add(day)
            if (outlet.isNotEmpty()) {
                acc.outlets.add(outlet)
                if (day.isNotEmpty()) acc.ecCalls.add("$day|$outlet")
            }
            if (inv.isNotEmpty()) {
                val skus = acc.invoiceSkus.getOrPut(inv) { HashSet() }
                if (skuKey.isNotEmpty()) skus.add(skuKey)
            }
        }

        return map.entries.mapNotNull { (name, acc) ->
            val ec = if (acc.days.isNotEmpty()) acc.ecCalls.size.toDouble() / acc.days.size.toDouble() else 0.0
            val totalSkus = acc.invoiceSkus.values.sumOf { it.size }
            val ipt = if (acc.invoiceSkus.isNotEmpty()) totalSkus.toDouble() / acc.invoiceSkus.size.toDouble() else 0.0
            if (ec > 0.0 && acc.omset > 0.0) {
                SalesmanScatterPoint(
                    salesman = name,
                    ec = ec,
                    omset = acc.omset,
                    oa = acc.outlets.size,
                    ipt = ipt,
                    carton = acc.carton
                )
            } else {
                null
            }
        }.sortedByDescending { it.omset }
    }

    private fun weightedWeeklyBaseline(
        avg5w: Double,
        has5w: Boolean,
        avg13w: Double,
        has13w: Boolean,
        avgLm: Double,
        hasLm: Boolean
    ): Double {
        var weightSum = 0.0
        var weightedVal = 0.0
        if (has5w) {
            weightSum += 0.50
            weightedVal += 0.50 * avg5w
        }
        if (has13w) {
            weightSum += 0.30
            weightedVal += 0.30 * avg13w
        }
        if (hasLm) {
            weightSum += 0.20
            weightedVal += 0.20 * avgLm
        }
        if (weightSum <= 0.0) return 0.0
        return max(0.0, weightedVal / weightSum)
    }

    private fun computeOutletMonitoring(
        allRows: List<TransactionEntity>,
        filteredRows: List<TransactionEntity>,
        notYetOutlets: List<OutletMasterEntity>,
        outletBenchmark: AggregateBenchmarkSummary,
        outletAggregates: Map<String, EntityAggregateMetrics>,
        workingDaysHk: Int
    ): Triple<List<OutletMonitoringRow>, List<OutletMonitoringRow>, List<OutletMonitoringRow>> {
        if (filteredRows.isEmpty() && notYetOutlets.isEmpty()) {
            return Triple(emptyList(), emptyList(), emptyList())
        }

        val effectiveHk = max(1, workingDaysHk)
        val exactWeeks = effectiveHk / 6.0

        val distinctPeriods = HashSet<String>()
        val distinctFakturDays = HashSet<String>()
        for (r in filteredRows) {
            if (r.periode.isNotBlank()) distinctPeriods.add(r.periode.trim())
            if (r.tt == "F" && r.day.isNotBlank()) distinctFakturDays.add(r.day.trim())
        }
        val elapsedHk = when {
            distinctFakturDays.isEmpty() -> 0
            distinctPeriods.size <= 1 -> distinctFakturDays.size.coerceIn(1, effectiveHk)
            else -> effectiveHk
        }
        val pacingRatio = if (distinctPeriods.size <= 1 && elapsedHk > 0) {
            elapsedHk.toDouble() / effectiveHk.toDouble()
        } else {
            1.0
        }

        val has5w = outletBenchmark.availableW5Count > 0
        val has13w = outletBenchmark.availableW13Count > 0
        val hasLm = outletBenchmark.lmWeeks > 0

        val lastOrderByKey = HashMap<String, String>()
        for (r in allRows) {
            if (r.tt != "F") continue
            val key = r.outletNo.trim().ifEmpty { r.outlet.trim() }
            val day = r.day.trim()
            if (key.isEmpty() || day.isEmpty()) continue
            val prev = lastOrderByKey[key]
            if (prev == null || day > prev) {
                lastOrderByKey[key] = day
            }
        }

        class OutHist(
            var outletNo: String = "",
            var name: String = "Tanpa Nama",
            var salesman: String = "—",
            var rayon: String = "—",
            var tipe: String = "—",
            var kabupaten: String = "—",
            var kecamatan: String = "—",
            var channel: String = "—",
            var capOms: Double = 0.0,
            var capCtn: Double = 0.0,
            val invoices: HashSet<String> = HashSet(),
            val skus: HashSet<String> = HashSet()
        )

        val outMap = LinkedHashMap<String, OutHist>()
        val notYetKeys = HashSet<String>()

        for (r in filteredRows) {
            val key = r.outletNo.trim().ifEmpty { r.outlet.trim() }
            if (key.isEmpty()) continue
            val h = outMap.getOrPut(key) {
                OutHist(
                    outletNo = r.outletNo,
                    name = r.outlet.ifBlank { "Tanpa Nama" },
                    salesman = r.salesman,
                    rayon = r.rayon,
                    tipe = r.tipe,
                    kabupaten = r.kabupaten.ifBlank { "—" },
                    kecamatan = r.kecamatan.ifBlank { "—" },
                    channel = r.channel.ifBlank { "—" }
                )
            }
            // Net Sales (Faktur - Return) for fair anti-loading evaluation
            h.capOms += rowOmset(r)
            val rawCtn = if (r.netCarton.isFinite()) r.netCarton else r.qtyCarton
            if (rawCtn.isFinite()) {
                h.capCtn += if (r.tt == "F") rawCtn else -rawCtn
            }
            if (r.tt == "F") {
                if (r.invoice.isNotBlank()) h.invoices.add(r.invoice.trim())
                val skuKey = r.pcode.ifBlank { r.product }.trim()
                if (skuKey.isNotEmpty()) h.skus.add(skuKey)
            }
        }

        for (o in notYetOutlets) {
            val key = o.outletNo.trim().ifEmpty { o.outlet.trim() }
            if (key.isEmpty()) continue
            notYetKeys.add(key)
            outMap.getOrPut(key) {
                OutHist(
                    outletNo = o.outletNo,
                    name = o.outlet.ifBlank { "Tanpa Nama" },
                    salesman = o.salesman,
                    rayon = o.rayon,
                    tipe = o.tipe,
                    kabupaten = o.kabupaten.ifBlank { "—" },
                    kecamatan = o.kecamatan.ifBlank { "—" },
                    channel = o.channel.ifBlank { "—" }
                )
            }
        }

        val allUi = outMap.entries.map { (key, h) ->
            val agg = outletAggregates[key] ?: EntityAggregateMetrics()
            val avg5wOms = agg.avg5wOmset
            val avg13wOms = agg.avg13wOmset
            val avgLmOms = agg.avgLmOmset
            val avg5wCtn = agg.avg5wCarton
            val avg13wCtn = agg.avg13wCarton
            val avgLmCtn = agg.avgLmCarton

            val tgtWeeklyOms = weightedWeeklyBaseline(
                avg5w = avg5wOms, has5w = has5w,
                avg13w = avg13wOms, has13w = has13w,
                avgLm = avgLmOms, hasLm = hasLm
            )
            val tgtWeeklyCtn = weightedWeeklyBaseline(
                avg5w = avg5wCtn, has5w = has5w,
                avg13w = avg13wCtn, has13w = has13w,
                avgLm = avgLmCtn, hasLm = hasLm
            )

            val tgtMonthlyOms = tgtWeeklyOms * exactWeeks
            val tgtMonthlyCtn = tgtWeeklyCtn * exactWeeks
            val pacingTgtOms = tgtMonthlyOms * pacingRatio

            OutletMonitoringRow(
                key = key,
                outletNo = h.outletNo,
                name = h.name,
                salesman = h.salesman,
                rayon = h.rayon,
                tipe = h.tipe,
                avg5wOms = avg5wOms,
                avg13wOms = avg13wOms,
                avgLmOms = avgLmOms,
                tgtOms = tgtMonthlyOms,
                capaiOms = h.capOms,
                gapOms = h.capOms - tgtMonthlyOms,
                avg5wCtn = avg5wCtn,
                avg13wCtn = avg13wCtn,
                avgLmCtn = avgLmCtn,
                tgtCtn = tgtMonthlyCtn,
                capaiCtn = h.capCtn,
                gapCtn = h.capCtn - tgtMonthlyCtn,
                isNotYet = notYetKeys.contains(key),
                kabupaten = h.kabupaten,
                kecamatan = h.kecamatan,
                channel = h.channel,
                lastOrderDate = lastOrderByKey[key].orEmpty(),
                invoiceCount = h.invoices.size,
                skuCount = h.skus.size,
                pacingTgtOms = pacingTgtOms,
                pacingGapOms = h.capOms - pacingTgtOms,
                elapsedHk = elapsedHk,
                targetHk = effectiveHk
            )
        }.sortedWith(compareByDescending<OutletMonitoringRow> { it.capaiOms }.thenByDescending { it.tgtOms })

        val aktif = allUi.filter { !it.isNotYet }
        val belum = allUi.filter { it.isNotYet }
        return Triple(aktif, belum, allUi)
    }

    private fun computeProductContribution(
        rows: List<TransactionEntity>,
        totalOmset: Double,
        aggregates: Map<String, EntityAggregateMetrics>
    ): List<ProductContributionRow> {
        class Acc(
            val pcode: String,
            val product: String,
            val subbrand: String,
            val divisi: String,
            val kemasan: String
        ) {
            var omset = 0.0
            var carton = 0.0
            var count = 0
        }

        val map = HashMap<String, Acc>()
        for (r in rows) {
            val key = r.pcode.ifBlank { r.product }
            if (key.isBlank()) continue
            val acc = map.getOrPut(key) {
                Acc(r.pcode, r.product, r.subbrand, r.divisi, r.kemasan)
            }
            acc.omset += rowOmset(r)
            if (r.netCarton.isFinite()) acc.carton += r.netCarton
            acc.count++
        }

        return map.entries.map { (key, acc) ->
            val agg = aggregates[key]
            ProductContributionRow(
                pcode = acc.pcode,
                product = acc.product,
                subbrand = acc.subbrand,
                divisi = acc.divisi,
                kemasan = acc.kemasan,
                qtyCarton = acc.carton,
                omset = acc.omset,
                sharePct = if (totalOmset > 0.0) (acc.omset / totalOmset) * 100.0 else 0.0,
                lineCount = acc.count,
                avg5wOmset = agg?.avg5wOmset ?: 0.0,
                avg13wOmset = agg?.avg13wOmset ?: 0.0,
                avgLmOmset = agg?.avgLmOmset ?: 0.0,
                delta5wPct = agg?.delta5wPct,
                deltaLmPct = agg?.deltaLmPct
            )
        }.sortedByDescending { it.omset }
    }

    private fun computeRegions(
        rows: List<TransactionEntity>,
        totalOmset: Double
    ): List<RegionSummaryRow> {
        class Acc {
            var omset = 0.0
            var count = 0
            val outlets = HashSet<String>()
        }

        val map = HashMap<String, Acc>()
        for (r in rows) {
            val kab = r.kabupaten.ifBlank { "—" }
            val acc = map.getOrPut(kab) { Acc() }
            acc.omset += rowOmset(r)
            acc.count++
            if (r.tt == "F" && r.outletKey.isNotBlank()) acc.outlets.add(r.outletKey)
        }

        return map.entries.map { (kab, acc) ->
            RegionSummaryRow(
                kabupaten = kab,
                omset = acc.omset,
                sharePct = if (totalOmset > 0.0) (acc.omset / totalOmset) * 100.0 else 0.0,
                oa = acc.outlets.size,
                lineCount = acc.count
            )
        }.sortedByDescending { it.omset }
    }

    fun buildEntityDetail(
        allRows: List<TransactionEntity>,
        dimension: FilterDimension,
        targetValue: String
    ): EntityDetail {
        val matched = allRows.filter {
            dimension.extractFromTx(it).equals(targetValue, ignoreCase = true) ||
                (dimension == FilterDimension.TIPE_OUTLET && it.outlet.equals(targetValue, ignoreCase = true))
        }

        var omset = 0.0
        var grossR = 0.0
        var carton = 0.0
        val invoices = HashSet<String>()
        val outlets = HashSet<String>()

        for (r in matched) {
            omset += rowOmset(r)
            if (r.netCarton.isFinite()) carton += r.netCarton
            if (r.tt == "F") {
                if (r.invoice.isNotBlank()) invoices.add(r.invoice)
                if (r.outletKey.isNotBlank()) outlets.add(r.outletKey)
            } else if (r.tt == "R") {
                grossR += r.amount
            }
        }

        val sample = matched.firstOrNull()
        val meta = buildList {
            if (sample != null) {
                if (dimension != FilterDimension.DIVISI && sample.divisi != "—") add("Divisi" to sample.divisi)
                if (dimension != FilterDimension.SUBBRAND && sample.subbrand != "—") add("Subbrand" to sample.subbrand)
                if (dimension != FilterDimension.SALESMAN && sample.salesman != "—") add("Salesman" to sample.salesman)
                if (dimension != FilterDimension.RAYON && sample.rayon != "—") add("Rayon" to sample.rayon)
                if (dimension != FilterDimension.KABUPATEN && sample.kabupaten != "—") add("Kabupaten" to sample.kabupaten)
                if (dimension != FilterDimension.CHANNEL && sample.channel != "—") add("Channel" to sample.channel)
            }
        }.take(6)

        val recent = matched.sortedByDescending { it.day }.take(100)

        return EntityDetail(
            dimension = dimension,
            value = targetValue,
            metadata = meta,
            lifetimeOmset = omset,
            lifetimeInvoices = invoices.size,
            lifetimeCarton = carton,
            lifetimeOutlets = outlets.size,
            lifetimeReturn = grossR,
            recentTransactions = recent
        )
    }

    fun buildOutletEntityDetail(
        allRows: List<TransactionEntity>,
        outletNameOrNo: String
    ): EntityDetail {
        val matched = allRows.filter {
            it.outlet.equals(outletNameOrNo, ignoreCase = true) ||
                it.outletNo.equals(outletNameOrNo, ignoreCase = true)
        }
        val displayName = matched.firstOrNull()?.outlet ?: outletNameOrNo
        var omset = 0.0
        var grossR = 0.0
        var carton = 0.0
        val invoices = HashSet<String>()

        for (r in matched) {
            omset += rowOmset(r)
            if (r.netCarton.isFinite()) carton += r.netCarton
            if (r.tt == "F" && r.invoice.isNotBlank()) invoices.add(r.invoice)
            if (r.tt == "R") grossR += r.amount
        }

        val sample = matched.firstOrNull()
        val meta = buildList {
            if (sample != null) {
                if (sample.outletNo.isNotBlank()) add("No Outlet" to sample.outletNo)
                if (sample.salesman != "—") add("Salesman" to sample.salesman)
                if (sample.rayon != "—") add("Rayon" to sample.rayon)
                if (sample.kabupaten != "—") add("Kabupaten" to sample.kabupaten)
                if (sample.channel != "—") add("Channel" to sample.channel)
                if (sample.tipe != "—") add("Tipe" to sample.tipe)
            }
        }

        return EntityDetail(
            dimension = FilterDimension.RAYON, // informational header
            value = displayName,
            metadata = meta,
            lifetimeOmset = omset,
            lifetimeInvoices = invoices.size,
            lifetimeCarton = carton,
            lifetimeOutlets = if (matched.isNotEmpty()) 1 else 0,
            lifetimeReturn = grossR,
            recentTransactions = matched.sortedByDescending { it.day }.take(100)
        )
    }

    fun buildOutletProfileDetail(
        allRows: List<TransactionEntity>,
        masterOutlets: List<OutletMasterEntity>,
        monitoringRows: List<OutletMonitoringRow>,
        outletKeyOrName: String
    ): OutletProfileDetail {
        val query = outletKeyOrName.trim()
        val mon = monitoringRows.firstOrNull {
            it.key.equals(query, ignoreCase = true) ||
                it.outletNo.equals(query, ignoreCase = true) ||
                it.name.equals(query, ignoreCase = true)
        }
        val master = masterOutlets.firstOrNull {
            val mk = it.outletNo.trim().ifEmpty { it.outlet.trim() }
            mk.equals(mon?.key ?: query, ignoreCase = true) ||
                it.outletNo.equals(query, ignoreCase = true) ||
                it.outlet.equals(query, ignoreCase = true)
        }
        val targetNo = mon?.outletNo?.trim().orEmpty().ifBlank { master?.outletNo?.trim().orEmpty() }
        val targetName = mon?.name?.trim().orEmpty().ifBlank { master?.outlet?.trim().orEmpty() }

        val matched = allRows.filter { r ->
            val rk = r.outletNo.trim().ifEmpty { r.outlet.trim() }
            (mon != null && rk.equals(mon.key, ignoreCase = true)) ||
                (targetNo.isNotBlank() && r.outletNo.trim().equals(targetNo, ignoreCase = true)) ||
                (targetName.isNotBlank() && r.outlet.trim().equals(targetName, ignoreCase = true)) ||
                r.outlet.trim().equals(query, ignoreCase = true) ||
                r.outletNo.trim().equals(query, ignoreCase = true)
        }

        var omset = 0.0
        var grossR = 0.0
        var carton = 0.0
        val invoices = HashSet<String>()
        var lastOrderDate = ""

        val monthMap = HashMap<String, Double>()
        class SkuAcc(val pcode: String, val product: String, val subbrand: String) {
            var oms = 0.0
            var ctn = 0.0
        }
        val skuMap = HashMap<String, SkuAcc>()

        for (r in matched) {
            val rowOms = rowOmset(r)
            omset += rowOms
            if (r.netCarton.isFinite()) carton += r.netCarton
            if (r.tt == "F") {
                if (r.invoice.isNotBlank()) invoices.add(r.invoice.trim())
                if (r.day.isNotBlank() && r.day > lastOrderDate) lastOrderDate = r.day
            } else if (r.tt == "R") {
                grossR += r.amount
            }

            val periodKey = r.periode.trim().ifBlank { r.day.take(7) }
            if (periodKey.isNotBlank()) {
                monthMap[periodKey] = (monthMap[periodKey] ?: 0.0) + rowOms
            }

            val sKey = r.pcode.ifBlank { r.product }.trim()
            if (sKey.isNotEmpty()) {
                val acc = skuMap.getOrPut(sKey) { SkuAcc(r.pcode, r.product.ifBlank { sKey }, r.subbrand) }
                acc.oms += rowOms
                if (r.netCarton.isFinite()) acc.ctn += r.netCarton
            }
        }

        val monthlyTrend = monthMap.entries
            .sortedWith { a, b -> comparePeriods(a.key, b.key) }
            .takeLast(6)
            .map { (k, v) ->
                TrendPoint(key = k, label = M245Formatters.formatMonthLabel(k), value = v)
            }

        val totalPositiveSkuOms = skuMap.values.sumOf { if (it.oms > 0.0) it.oms else 0.0 }
        val topSkus = skuMap.values
            .sortedByDescending { it.oms }
            .take(10)
            .map { acc ->
                OutletTopSku(
                    pcode = acc.pcode,
                    product = acc.product,
                    subbrand = acc.subbrand,
                    qtyCarton = acc.ctn,
                    omset = acc.oms,
                    sharePct = if (totalPositiveSkuOms > 0.0) (acc.oms / totalPositiveSkuOms) * 100.0 else 0.0
                )
            }

        val sample = matched.firstOrNull()
        val resolvedNo = targetNo.ifBlank { sample?.outletNo.orEmpty() }
        val resolvedName = targetName.ifBlank { sample?.outlet.orEmpty().ifBlank { query } }
        val resolvedKey = mon?.key ?: resolvedNo.ifBlank { resolvedName }

        return OutletProfileDetail(
            key = resolvedKey,
            outletNo = resolvedNo,
            name = resolvedName,
            salesman = mon?.salesman?.takeIf { it != "—" }
                ?: master?.salesman?.takeIf { it != "—" }
                ?: sample?.salesman ?: "—",
            rayon = mon?.rayon?.takeIf { it != "—" }
                ?: master?.rayon?.takeIf { it != "—" }
                ?: sample?.rayon ?: "—",
            kabupaten = mon?.kabupaten?.takeIf { it != "—" }
                ?: master?.kabupaten?.takeIf { it != "—" }
                ?: sample?.kabupaten ?: "—",
            kecamatan = mon?.kecamatan?.takeIf { it != "—" }
                ?: master?.kecamatan?.takeIf { it != "—" }
                ?: sample?.kecamatan ?: "—",
            channel = mon?.channel?.takeIf { it != "—" }
                ?: master?.channel?.takeIf { it != "—" }
                ?: sample?.channel ?: "—",
            tipe = mon?.tipe?.takeIf { it != "—" }
                ?: master?.tipe?.takeIf { it != "—" }
                ?: sample?.tipe ?: "—",
            kreditLimit = master?.kreditLimit ?: 0.0,
            monitoring = mon,
            lifetimeOmset = omset,
            lifetimeCarton = carton,
            lifetimeInvoices = invoices.size,
            lifetimeReturn = grossR,
            lastOrderDate = lastOrderDate.ifBlank { mon?.lastOrderDate.orEmpty() },
            monthlyTrend = monthlyTrend,
            topSkus = topSkus,
            recentTransactions = matched.sortedByDescending { it.day }.take(60)
        )
    }

    private fun computeMedian(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }

    private fun computeStdDev(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val avg = values.average()
        val variance = values.sumOf { (it - avg) * (it - avg) } / values.size.toDouble()
        return sqrt(variance)
    }

    private fun shiftIsoDay(isoDate: String, deltaDays: Int): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = sdf.parse(isoDate.take(10)) ?: return isoDate
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                time = parsed
                add(Calendar.DAY_OF_MONTH, deltaDays)
            }
            sdf.format(cal.time)
        } catch (_: Exception) {
            isoDate
        }
    }

    private fun shiftIsoMonthPrefix(isoDate: String, deltaMonths: Int): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = sdf.parse(isoDate.take(10)) ?: return "9999-12"
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                time = parsed
                add(Calendar.MONTH, deltaMonths)
            }
            String.format(
                Locale.US,
                "%04d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1
            )
        } catch (_: Exception) {
            "9999-12"
        }
    }

    fun comparePeriods(a: String, b: String): Int {
        val na = extractFirstInt(a)
        val nb = extractFirstInt(b)
        if (na != null && nb != null && a.trim().all { it.isDigit() || it == 'P' || it == 'p' || it == 'W' || it == 'w' }) {
            return na.compareTo(nb)
        }
        return a.compareTo(b)
    }
}

private object EnumMapBuilder {
    fun buildFilterOptions(
        rows: List<TransactionEntity>,
        outlets: List<OutletMasterEntity>
    ): Map<FilterDimension, List<String>> {
        val sets = HashMap<FilterDimension, HashSet<String>>()
        for (dim in FilterDimension.entries) {
            sets[dim] = HashSet()
        }
        for (r in rows) {
            for (dim in FilterDimension.entries) {
                val v = dim.extractFromTx(r).trim()
                if (v.isNotEmpty() && v != "—") {
                    sets[dim]?.add(v)
                }
            }
        }
        for (o in outlets) {
            for (dim in FilterDimension.entries) {
                if (dim.isTime || dim.isProduct) continue
                val v = dim.extractFromOutlet(o).trim()
                if (v.isNotEmpty() && v != "—") {
                    sets[dim]?.add(v)
                }
            }
        }
        return sets.mapValues { (dim, set) ->
            if (dim == FilterDimension.PERIODE || dim == FilterDimension.WEEK) {
                set.sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
            } else {
                set.sorted()
            }
        }
    }
}
