package com.example.domain

import com.example.data.local.OutletMasterEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UploadedFileEntity
import com.example.data.parser.ParseError
import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.HkRangeSummary
import com.example.domain.settings.IncentiveRule
import com.example.domain.settings.NplRule
import com.example.domain.settings.PromoProgramRule
import com.example.domain.settings.SettingModule
import com.example.domain.settings.SettingModuleSummary
import com.example.domain.settings.SharedCatalog
import com.example.domain.settings.TargetEvaluationResult
import com.example.domain.settings.TargetPeriodConfig
import com.example.domain.settings.TargetRule
import com.example.domain.settings.TargetRuleEvaluation
import com.example.domain.settings.TargetSettingSubTab

enum class AppTab(val label: String, val subtitle: String) {
    OVERVIEW("Beranda", "Dashboard Executive & Overview penjualan"),
    OUTLET("Outlet", "Aktif, belum transaksi, target 5W/13W/LM"),
    SALESMAN("Salesman", "Produktivitas & kontribusi salesman"),
    PRODUK("Produk", "Kontribusi SKU & pergerakan karton"),
    PENGATURAN("Atur", "Pengaturan murni Target, Insentif, NPL, Must Have, Fokus & Program"),
    DATA("Data", "Impor LBP/DMP offline, validasi & ekspor")
}

enum class HomeSubTab(val label: String) {
    EXECUTIVE("Executive"),
    OVERVIEW("Overview")
}

enum class ExecutiveFilterType(val label: String) {
    ALL("Semua"),
    TARGET("Target"),
    INSENTIF("Insentif"),
    NPL("NPL"),
    FOKUS("Fokus"),
    PROGRAM("Program")
}

enum class FilterDimension(
    val key: String,
    val label: String,
    val isTime: Boolean = false,
    val isProduct: Boolean = false
) {
    PERIODE("periode", "Periode", isTime = true),
    WEEK("week", "Week", isTime = true),
    TANGGAL("tanggal", "Tanggal", isTime = true),
    RAYON("rayon", "Rayon"),
    SALESMAN("salesman", "Salesman"),
    SALES_TEAM("salesTeam", "Sales Team"),
    DIVISI("divisi", "Divisi", isProduct = true),
    SUBBRAND("subbrand", "Subbrand", isProduct = true),
    PRODUK("produk", "Produk", isProduct = true),
    KABUPATEN("kabupaten", "Kabupaten"),
    KECAMATAN("kecamatan", "Kecamatan"),
    TIPE_OUTLET("tipe", "Tipe Outlet"),
    CHANNEL("channel", "Channel");

    fun extractFromTx(r: TransactionEntity): String = when (this) {
        PERIODE -> r.periode
        WEEK -> r.week
        TANGGAL -> r.day
        RAYON -> r.rayon
        SALESMAN -> r.salesman
        SALES_TEAM -> r.salesTeam
        DIVISI -> r.divisi
        SUBBRAND -> r.subbrand
        PRODUK -> r.product
        KABUPATEN -> r.kabupaten
        KECAMATAN -> r.kecamatan
        TIPE_OUTLET -> r.tipe
        CHANNEL -> r.channel
    }

    fun extractFromOutlet(o: OutletMasterEntity): String = when (this) {
        RAYON -> o.rayon
        SALESMAN -> o.salesman
        SALES_TEAM -> o.salesTeam
        KABUPATEN -> o.kabupaten
        KECAMATAN -> o.kecamatan
        TIPE_OUTLET -> o.tipe
        CHANNEL -> o.channel
        else -> ""
    }
}

enum class TransTypeFilter(val code: String, val label: String) {
    ALL("ALL", "Semua"),
    FAKTUR("F", "Faktur (F)"),
    RETURN("R", "Return (R)")
}

data class FilterState(
    val fromDate: String = "",
    val toDate: String = "",
    val transType: TransTypeFilter = TransTypeFilter.ALL,
    val query: String = "",
    val activeMonths: Set<String> = emptySet(),
    val selections: Map<FilterDimension, Set<String>> = emptyMap()
) {
    val activeFilterCount: Int
        get() {
            var count = 0
            if (fromDate.isNotBlank()) count++
            if (toDate.isNotBlank()) count++
            if (transType != TransTypeFilter.ALL) count++
            if (query.isNotBlank()) count++
            count += selections.values.count { it.isNotEmpty() }
            return count
        }
}

enum class PvmDim(val label: String) {
    DIVISI("Divisi"),
    SUBBRAND("Subbrand"),
    PRODUCT("SKU")
}

enum class TrendMode(val label: String) {
    DAY("Hari"),
    WEEK("Mgg"),
    MONTH("Bln"),
    PERIOD("Periode")
}

enum class TrendMetric(val label: String) {
    RUPIAH("Rp"),
    CARTON("Ktn")
}

enum class SalesmanChartType(val label: String) {
    SCATTER("Scatter"),
    BAR("Bar"),
    RADAR("Radar")
}

enum class OutletTab(val label: String) {
    AKTIF("Aktif (OA)"),
    BELUM("Belum"),
    SEMUA("Semua")
}

data class KpiSummary(
    val lines: Int = 0,
    val omset: Double = 0.0,
    val grossF: Double = 0.0,
    val grossR: Double = 0.0,
    val retRate: Double = 0.0,
    val oa: Int = 0,
    val masterCount: Int = 0,
    val notYetCount: Int = 0,
    val invoices: Int = 0,
    val qtyCarton: Double = 0.0,
    val efektifCall: Double = 0.0,
    val avgIpt: Double = 0.0,
    val medianTrx: Double = 0.0,
    val stdDevTrx: Double = 0.0,
    val hkDays: Int = 0
) {
    val coveragePct: Double
        get() = if (masterCount > 0) (oa.toDouble() / masterCount.toDouble()) * 100.0 else 0.0
    val avgOmsetPerOa: Double
        get() = if (oa > 0) omset / oa.toDouble() else 0.0
}

data class DailySnapshot(
    val refDate: String,
    val isLiveToday: Boolean,
    val hkDays: Int,
    val omset: Double,
    val avgDailyOmset: Double,
    val deltaVsYesterdayPct: Double?,
    val deltaVsAvgPct: Double?,
    val invoices: Int,
    val yesterdayInvoices: Int,
    val oa: Int,
    val yesterdayOa: Int,
    val qtyCarton: Double,
    val yesterdayCarton: Double,
    val avgIpt: Double,
    val overallAvgIpt: Double,
    val deltaIptPct: Double?,
    val efektifCall: Double,
    val yesterdayEc: Double,
    val retRate: Double,
    val yesterdayRetRate: Double
)

data class PvmMover(
    val key: String,
    val name: String,
    val delta: Double,
    val qtyPrev: Double,
    val qtyCur: Double,
    val pricePrev: Double,
    val priceCur: Double
)

data class PvmAnalysis(
    val dim: PvmDim,
    val currentPeriode: Int,
    val prevPeriode: Int,
    val filteredPeriodCount: Int,
    val totalChange: Double,
    val totalQtyPrev: Double,
    val totalQtyCur: Double,
    val priceEffect: Double,
    val volumeEffect: Double,
    val mixEffect: Double,
    val pctPrice: Double,
    val pctVolume: Double,
    val pctMix: Double,
    val topMovers: List<PvmMover>
)

data class ComparisonSummary(
    val currentOmset: Double,
    val currentWeekly: Double,
    val currentWeeks: Int,
    val prevPeriode: Int?,
    val lastMonth: Double?,
    val lastMonthWeeks: Int,
    val deltaLmPct: Double?,
    val lastYear: Double?,
    val lastYearWeeks: Int,
    val deltaLyPct: Double?,
    val avg5w: Double?,
    val delta5wPct: Double?,
    val avg13w: Double?,
    val delta13wPct: Double?,
    val anchorLabel: String = "—",
    val availableW5Count: Int = 0,
    val availableW13Count: Int = 0
)

data class TrendPoint(
    val key: String,
    val label: String,
    val value: Double
)

data class TrendAnalytics(
    val points: List<TrendPoint>,
    val direction: String, // "UP", "DOWN", "FLAT"
    val interpretation: String,
    val projection7Steps: Double?,
    val velocityPct: Double?,
    val anomalyCount: Int
)

data class ChannelSlice(
    val label: String,
    val value: Double,
    val sharePct: Double
)

data class RankedBarItem(
    val key: String,
    val label: String,
    val subtitle: String = "",
    val value: Double,
    val sharePct: Double
)

data class SalesmanScatterPoint(
    val salesman: String,
    val ec: Double,
    val omset: Double,
    val oa: Int,
    val ipt: Double,
    val carton: Double
)

data class SalesmanPerformanceRow(
    val salesman: String,
    val omset: Double,
    val sharePct: Double,
    val qtyCarton: Double,
    val oa: Int,
    val efektifCall: Double,
    val invoices: Int,
    val lineCount: Int,
    val avg5wOmset: Double = 0.0,
    val avg13wOmset: Double = 0.0,
    val avgLmOmset: Double = 0.0,
    val delta5wPct: Double? = null,
    val deltaLmPct: Double? = null
)

data class OutletMonitoringRow(
    val key: String,
    val outletNo: String,
    val name: String,
    val salesman: String,
    val rayon: String,
    val tipe: String,
    val avg5wOms: Double,
    val avg13wOms: Double,
    val avgLmOms: Double,
    val tgtOms: Double,
    val capaiOms: Double,
    val gapOms: Double,
    val avg5wCtn: Double,
    val avg13wCtn: Double,
    val avgLmCtn: Double,
    val tgtCtn: Double,
    val capaiCtn: Double,
    val gapCtn: Double,
    val isNotYet: Boolean
)

data class ProductContributionRow(
    val pcode: String,
    val product: String,
    val subbrand: String,
    val divisi: String,
    val kemasan: String,
    val qtyCarton: Double,
    val omset: Double,
    val sharePct: Double,
    val lineCount: Int,
    val avg5wOmset: Double = 0.0,
    val avg13wOmset: Double = 0.0,
    val avgLmOmset: Double = 0.0,
    val delta5wPct: Double? = null,
    val deltaLmPct: Double? = null
)

data class RegionSummaryRow(
    val kabupaten: String,
    val omset: Double,
    val sharePct: Double,
    val oa: Int,
    val lineCount: Int
)

data class EntityDetail(
    val dimension: FilterDimension,
    val value: String,
    val metadata: List<Pair<String, String>>,
    val lifetimeOmset: Double,
    val lifetimeInvoices: Int,
    val lifetimeCarton: Double,
    val lifetimeOutlets: Int,
    val lifetimeReturn: Double,
    val recentTransactions: List<TransactionEntity>
)

data class DashboardComputedData(
    val allMonths: List<String> = emptyList(),
    val activePeriodWarnings: Pair<Int, String>? = null,
    val availableOptions: Map<FilterDimension, List<String>> = emptyMap(),
    val filteredRowCount: Int = 0,
    val totalRowCount: Int = 0,
    val kpi: KpiSummary = KpiSummary(),
    val outletKpi: KpiSummary = KpiSummary(),
    val salesmanKpi: KpiSummary = KpiSummary(),
    val productKpi: KpiSummary = KpiSummary(),
    val overviewBenchmark: AggregateBenchmarkSummary = AggregateBenchmarkSummary(),
    val outletBenchmark: AggregateBenchmarkSummary = AggregateBenchmarkSummary(),
    val salesmanBenchmark: AggregateBenchmarkSummary = AggregateBenchmarkSummary(),
    val productBenchmark: AggregateBenchmarkSummary = AggregateBenchmarkSummary(),
    val dailySnapshot: DailySnapshot? = null,
    val pvm: PvmAnalysis? = null,
    val comparison: ComparisonSummary? = null,
    val trend: TrendAnalytics = TrendAnalytics(emptyList(), "FLAT", "Stabil", null, null, 0),
    val channels: List<ChannelSlice> = emptyList(),
    val topSalesmen: List<RankedBarItem> = emptyList(),
    val topProducts: List<RankedBarItem> = emptyList(),
    val regions: List<RegionSummaryRow> = emptyList(),
    val salesmanScatter: List<SalesmanScatterPoint> = emptyList(),
    val salesmanTable: List<SalesmanPerformanceRow> = emptyList(),
    val activeSalesmanCount: Int = 0,
    val outletRowsAktif: List<OutletMonitoringRow> = emptyList(),
    val outletRowsBelum: List<OutletMonitoringRow> = emptyList(),
    val outletRowsSemua: List<OutletMonitoringRow> = emptyList(),
    val notYetOutletsRaw: List<OutletMasterEntity> = emptyList(),
    val productTable: List<ProductContributionRow> = emptyList(),
    val activeSkuCount: Int = 0,
    val activeSubbrandCount: Int = 0
)

data class SettingsHubUiState(
    val activeModule: SettingModule? = null,
    val hkConfig: HkCalendarConfig = HkCalendarConfig(),
    val currentMonthHkSummary: HkRangeSummary = HkRangeSummary(),
    val catalog: SharedCatalog = SharedCatalog(),
    val moduleSummaries: List<SettingModuleSummary> = emptyList(),
    val targetRules: List<TargetRule> = emptyList(),
    val targetRuleEvaluations: List<TargetRuleEvaluation> = emptyList(),
    val incentiveRules: List<IncentiveRule> = emptyList(),
    val nplRules: List<NplRule> = emptyList(),
    val focusRules: List<FocusProductRule> = emptyList(),
    val programRules: List<PromoProgramRule> = emptyList(),
    val executiveSummary: ExecutiveDashboardSummary = ExecutiveDashboardSummary(),
    val editingTargetRule: TargetRule? = null,
    val editingIncentiveRule: IncentiveRule? = null,
    val editingNplRule: NplRule? = null,
    val editingFocusRule: FocusProductRule? = null,
    val editingProgramRule: PromoProgramRule? = null,
    val savedTargetPeriods: List<String> = emptyList(),
    val selectedTargetPeriod: String = "",
    val targetConfig: TargetPeriodConfig = TargetPeriodConfig(periodKey = ""),
    val targetSubTab: TargetSettingSubTab = TargetSettingSubTab.GLOBAL,
    val targetEvaluation: TargetEvaluationResult? = null,
    val hasUnsavedTargetChanges: Boolean = false
) {
    val hasActiveEditor: Boolean
        get() = editingTargetRule != null ||
            editingIncentiveRule != null ||
            editingNplRule != null ||
            editingFocusRule != null ||
            editingProgramRule != null
}

data class DashboardUiState(
    val activeTab: AppTab = AppTab.OVERVIEW,
    val homeSubTab: HomeSubTab = HomeSubTab.EXECUTIVE,
    val executiveFilterType: ExecutiveFilterType = ExecutiveFilterType.ALL,
    val isImporting: Boolean = false,
    val isComputing: Boolean = false,
    val files: List<UploadedFileEntity> = emptyList(),
    val recentParseErrors: List<ParseError> = emptyList(),
    val workingDaysHk: Int = 24,
    val hkConfig: HkCalendarConfig = HkCalendarConfig(),
    val currentMonthHkSummary: HkRangeSummary = HkRangeSummary(),
    val filterState: FilterState = FilterState(),
    val localFilters: Map<FilterScope, LocalFilterState> = emptyMap(),
    val isFilterExpanded: Boolean = false,
    val dimensionPickerRequest: DimensionPickerRequest? = null,
    val showMonthPicker: Boolean = false,
    val showQuickActions: Boolean = false,
    val pvmDim: PvmDim = PvmDim.SUBBRAND,
    val trendMode: TrendMode = TrendMode.DAY,
    val trendMetric: TrendMetric = TrendMetric.RUPIAH,
    val salesmanChartType: SalesmanChartType = SalesmanChartType.SCATTER,
    val outletTab: OutletTab = OutletTab.AKTIF,
    val entityDetail: EntityDetail? = null,
    val computed: DashboardComputedData = DashboardComputedData(),
    val settingsState: SettingsHubUiState = SettingsHubUiState(),
    val snackbarMessage: String? = null
)
