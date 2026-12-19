package com.example.domain

import com.example.data.local.CompetitorSurveyEntity
import com.example.data.local.DailyActivityCategoryEntity
import com.example.data.local.DailyActivityEntity
import com.example.data.local.DbTransferLogEntity
import com.example.data.local.InsightActionEntity
import com.example.data.local.OutletFollowUpEntity
import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.RayonAliasEntity
import com.example.data.local.SalesmanReportLogEntity
import com.example.data.local.SkuRecencySummaryEntity
import com.example.data.local.StockCardEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UploadedFileEntity
import com.example.data.parser.ParseError
import com.example.domain.settings.DynamicKpiEvaluation
import com.example.domain.settings.DynamicKpiRule
import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.HkRangeSummary
import com.example.domain.settings.IncentiveRule
import com.example.domain.settings.MustHaveRule
import com.example.domain.settings.MustHaveRuleEvaluation
import com.example.domain.settings.NplRule
import com.example.domain.settings.NplRuleEvaluation
import com.example.domain.settings.PromoProgramRule
import com.example.domain.settings.SettingModule
import com.example.domain.settings.SettingModuleSummary
import com.example.domain.settings.SharedCatalog
import com.example.domain.settings.TargetRule
import com.example.domain.settings.TargetRuleEvaluation

enum class AppTab(val label: String, val subtitle: String) {
    OVERVIEW("Beranda", "Dashboard Executive & Overview penjualan"),
    OUTLET("Outlet", "Aktif, belum transaksi, target 5W/13W/LM"),
    SALESMAN("Salesman", "Produktivitas & kontribusi salesman"),
    PRODUK("Produk", "Kontribusi SKU & pergerakan karton"),
    PENGATURAN("Atur", "Pengaturan murni Target, Insentif, NPL, Must Have, Fokus & Program"),
    INSIGHT("Insight", "Analisis otomatis, risiko & rekomendasi aksi"),
    SURVEY("Survey", "Survey harga, promo, stok & foto kompetitor"),
    DAILY_ACTIVITY("Daily", "Daily Activity supervisor & share laporan ke atasan"),
    MORNING_BRIEFING("Pusat Harian", "Briefing pagi tim & evaluasi sore atasan"),
    STOCK_CARD("Kartu Stok", "Kartu stok outlet, foto confident, saran order & export WA"),
    DATA("Data", "Impor LBP/DMP offline, validasi & ekspor")
}

enum class HomeSubTab(val label: String) {
    EXECUTIVE("Executive"),
    OVERVIEW("Overview")
}

enum class AppThemeMode(val code: String, val label: String) {
    SYSTEM("SYSTEM", "Sistem"),
    LIGHT("LIGHT", "Terang"),
    DARK("DARK", "Gelap");

    companion object {
        fun fromCode(code: String?): AppThemeMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SYSTEM
    }
}

enum class ExecutiveFilterType(val label: String) {
    ALL("Semua"),
    TARGET("Target"),
    DYNAMIC_KPI("KPI Dinamis"),
    INSENTIF("Insentif"),
    NPL("NPL"),
    MUST_HAVE("Must Have"),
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
            if (fromDate.isNotBlank() || toDate.isNotBlank()) count++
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
    val deltaLmPct: Double? = null,
    val salesTeam: String = "",
    val coverageLabel: String = "—",
    val rayonLabel: String = "—",
    val grossOmset: Double = 0.0,
    val returnAmount: Double = 0.0,
    val returnPct: Double = 0.0,
    val returnStatus: ProductReturnStatus = ProductReturnStatus.NORMAL,
    val dmpCount: Int = 0,
    val notYetCount: Int = 0,
    val hhtCoveragePct: Double = 0.0,
    val ipt: Double = 0.0,
    val vir: Double = 0.0,
    val dropSizeRp: Double = 0.0,
    val dropSizeCarton: Double = 0.0,
    val hkActiveDays: Int = 0,
    val targetOmset: Double = 0.0,
    val hasTarget: Boolean = false,
    val achPct: Double = 0.0,
    val gapOmset: Double = 0.0,
    val gapPerRemainingHk: Double = 0.0,
    val projectedEomOmset: Double = 0.0,
    val estimatedIncentiveRp: Double = 0.0,
    val paceStatus: SalesmanPaceStatus = SalesmanPaceStatus.STABIL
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
    val isNotYet: Boolean,
    val kabupaten: String = "—",
    val kecamatan: String = "—",
    val channel: String = "—",
    val lastOrderDate: String = "",
    val invoiceCount: Int = 0,
    val skuCount: Int = 0,
    val pacingTgtOms: Double = tgtOms,
    val pacingGapOms: Double = capaiOms - tgtOms,
    val elapsedHk: Int = 0,
    val targetHk: Int = 25,
    val daysSinceLastOrder: Int? = null,
    val mission: OutletMissionSummary = OutletMissionSummary.EMPTY
) {
    val oaFlag: Int
        get() = if (!isNotYet && (invoiceCount > 0 || capaiOms > 0.0)) 1 else 0

    val achievementPct: Double
        get() = when {
            tgtOms > 0.0 -> (capaiOms / tgtOms) * 100.0
            capaiOms > 0.0 -> 100.0
            else -> 0.0
        }

    val pacingPct: Double
        get() = when {
            pacingTgtOms > 0.0 -> (capaiOms / pacingTgtOms) * 100.0
            capaiOms > 0.0 -> 100.0
            else -> 0.0
        }

    val healthStatus: OutletHealthStatus
        get() = when {
            isNotYet -> OutletHealthStatus.BELUM_BELI
            tgtOms <= 0.0 -> OutletHealthStatus.TERCAPAI
            capaiOms >= tgtOms -> OutletHealthStatus.TERCAPAI
            pacingTgtOms > 0.0 && pacingTgtOms < tgtOms && capaiOms >= pacingTgtOms -> OutletHealthStatus.TIME_GONE
            else -> OutletHealthStatus.DI_BAWAH_TARGET
        }
}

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
    val deltaLmPct: Double? = null,
    val grossOmset: Double = 0.0,
    val returnAmount: Double = 0.0,
    val returnPct: Double = 0.0,
    val returnStatus: ProductReturnStatus = ProductReturnStatus.NORMAL,
    val oaCount: Int = 0,
    val dmpBaseCount: Int = 0,
    val activeOaBaseCount: Int = 0,
    val penetrationPct: Double = 0.0,
    val activeOaPenetrationPct: Double = 0.0,
    val usesDmpBasis: Boolean = true,
    val dropSizeCarton: Double = 0.0,
    val paretoClass: ParetoClass = ParetoClass.C,
    val cumulativeSharePct: Double = 0.0,
    val trendStatus: ProductTrendStatus = ProductTrendStatus.STABIL,
    val programTags: Set<ProductProgramTag> = emptySet()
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
    val salesmanTeamSummaries: List<SalesmanTeamSummaryRow> = emptyList(),
    val salesmanPortfolioKpi: SalesmanPortfolioKpi = SalesmanPortfolioKpi(),
    val activeSalesmanCount: Int = 0,
    val outletRowsAktif: List<OutletMonitoringRow> = emptyList(),
    val outletRowsBelum: List<OutletMonitoringRow> = emptyList(),
    val outletRowsSemua: List<OutletMonitoringRow> = emptyList(),
    val notYetOutletsRaw: List<OutletMasterEntity> = emptyList(),
    val productTable: List<ProductContributionRow> = emptyList(),
    val productDivisionSummaries: List<ProductGroupSummaryRow> = emptyList(),
    val productSubbrandSummaries: List<ProductGroupSummaryRow> = emptyList(),
    val zeroSalesProducts: List<ZeroSalesProductRow> = emptyList(),
    val productPortfolioKpi: ProductPortfolioKpi = ProductPortfolioKpi(),
    val activeSkuCount: Int = 0,
    val activeSubbrandCount: Int = 0
)

data class SettingsHubUiState(
    val isComputing: Boolean = false,
    val activeModule: SettingModule? = null,
    val hkConfig: HkCalendarConfig = HkCalendarConfig(),
    val currentMonthHkSummary: HkRangeSummary = HkRangeSummary(),
    val catalog: SharedCatalog = SharedCatalog(),
    val moduleSummaries: List<SettingModuleSummary> = emptyList(),
    val targetRules: List<TargetRule> = emptyList(),
    val targetRuleEvaluations: List<TargetRuleEvaluation> = emptyList(),
    val incentiveRules: List<IncentiveRule> = emptyList(),
    val nplRules: List<NplRule> = emptyList(),
    val mustHaveRules: List<MustHaveRule> = emptyList(),
    val focusRules: List<FocusProductRule> = emptyList(),
    val programRules: List<PromoProgramRule> = emptyList(),
    val dynamicKpiRules: List<DynamicKpiRule> = emptyList(),
    val executiveSummary: ExecutiveDashboardSummary = ExecutiveDashboardSummary(),
    val overviewNplEvals: List<NplRuleEvaluation> = emptyList(),
    val editingTargetRule: TargetRule? = null,
    val editingIncentiveRule: IncentiveRule? = null,
    val editingNplRule: NplRule? = null,
    val editingMustHaveRule: MustHaveRule? = null,
    val previewMustHaveEvaluation: MustHaveRuleEvaluation? = null,
    val editingFocusRule: FocusProductRule? = null,
    val editingProgramRule: PromoProgramRule? = null,
    val editingDynamicKpiRule: DynamicKpiRule? = null,
    val previewDynamicKpiEvaluation: DynamicKpiEvaluation? = null,
) {
    val hasActiveEditor: Boolean
        get() = editingTargetRule != null ||
            editingIncentiveRule != null ||
            editingNplRule != null ||
            editingMustHaveRule != null ||
            editingFocusRule != null ||
            editingProgramRule != null ||
            editingDynamicKpiRule != null
}

data class PeriodStorageItem(
    val periode: String,
    val rawRowCount: Int = 0,
    val netOmset: Double = 0.0,
    val isHotInRam: Boolean = false,
    val isArchived: Boolean = false,
    val hasRollup: Boolean = false
)

data class DatabaseIntegrityReport(
    val isOk: Boolean = true,
    val summary: String = "Sehat (OK)",
    val checkedAtMs: Long = 0L
)

data class DatabaseStorageHealth(
    val dbFileBytes: Long = 0L,
    val walFileBytes: Long = 0L,
    val freelistBytes: Long = 0L,
    val exportCacheBytes: Long = 0L,
    val journalMode: String = "WAL",
    val transactionCount: Int = 0,
    val loadedRamTxCount: Int = 0,
    val outletCount: Int = 0,
    val heapUsedMb: Int = 0,
    val heapMaxMb: Int = 0,
    val monthlyRollupCount: Int = 0,
    val weeklyRollupCount: Int = 0,
    val skuRecencyCount: Int = 0,
    val archivedPeriodCount: Int = 0,
    val hotMonthsLimit: Int = 4,
    val hotPeriodCount: Int = 0,
    val coldPeriodCount: Int = 0,
    val archivablePeriodCount: Int = 0,
    val archivableRowCount: Int = 0,
    val archivablePeriodsLabel: String = "",
    val integrityOk: Boolean = true,
    val integritySummary: String = "Sehat (OK)",
    val periodItems: List<PeriodStorageItem> = emptyList()
) {
    val totalDbBytes: Long get() = dbFileBytes + walFileBytes
    val reclaimableBytes: Long get() = freelistBytes + exportCacheBytes
    val totalRollupRows: Int get() = monthlyRollupCount + weeklyRollupCount + skuRecencyCount
    val hasArchivableOldMonths: Boolean get() = archivablePeriodCount > 0 && archivableRowCount > 0
}

data class DatabaseOptimizeResult(
    val beforeBytes: Long,
    val afterBytes: Long,
    val reclaimedBytes: Long,
    val clearedExportFiles: Int,
    val durationMs: Long,
    val health: DatabaseStorageHealth
)

data class DatabaseArchiveResult(
    val archivedPeriods: List<String>,
    val prunedRowCount: Int,
    val beforeBytes: Long,
    val afterBytes: Long,
    val reclaimedBytes: Long,
    val durationMs: Long,
    val health: DatabaseStorageHealth
)

data class DashboardUiState(
    val activeTab: AppTab = AppTab.OVERVIEW,
    val homeSubTab: HomeSubTab = HomeSubTab.EXECUTIVE,
    val executiveFilterType: ExecutiveFilterType = ExecutiveFilterType.ALL,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val isInitialLoading: Boolean = true,
    val isHydratingHistory: Boolean = false,
    val hydrationProgress: Float = 0f,
    val hydratedRowCount: Int = 0,
    val totalHydrationRowCount: Int = 0,
    val computingTabs: Set<AppTab> = emptySet(),
    val isInsightsComputing: Boolean = false,
    val isImporting: Boolean = false,
    val canCancelImport: Boolean = false,
    val importProgressText: String = "",
    val lastImportDuplicatesSkipped: Int = 0,
    val lastImportRowsPerSec: Int = 0,
    val hotMonthsRetention: Int = 4,
    val isCheckingIntegrity: Boolean = false,
    val isOptimizingDb: Boolean = false,
    val isArchivingOldMonths: Boolean = false,
    val isRebuildingRollups: Boolean = false,
    val dbStorageHealth: DatabaseStorageHealth = DatabaseStorageHealth(),
    val isComputing: Boolean = false,
    val isInspectingDb: Boolean = false,
    val isExportingDb: Boolean = false,
    val dbImportInspection: DbImportInspection? = null,
    val dbTransferLogs: List<DbTransferLogEntity> = emptyList(),
    val files: List<UploadedFileEntity> = emptyList(),
    val recentParseErrors: List<ParseError> = emptyList(),
    val workingDaysHk: Int = 24,
    val hkConfig: HkCalendarConfig = HkCalendarConfig(),
    val currentMonthHkSummary: HkRangeSummary = HkRangeSummary(),
    val filterState: FilterState = FilterState(),
    val localFilters: Map<FilterScope, LocalFilterState> = emptyMap(),
    val filterPresets: List<FilterPresetItem> = emptyList(),
    val activePresetId: String? = null,
    val isFilterExpanded: Boolean = false,
    val dimensionPickerRequest: DimensionPickerRequest? = null,
    val showMonthPicker: Boolean = false,
    val showShareReport: Boolean = false,
    val isSharingReport: Boolean = false,
    val showSalesmanReport: Boolean = false,
    val salesmanReportTarget: String? = null,
    val isExportingSalesmanReport: Boolean = false,
    val salesmanReportLogs: List<SalesmanReportLogEntity> = emptyList(),
    val morningBriefingSentToday: Set<String> = emptySet(),
    val morningBriefingRayonBySalesman: Map<String, String> = emptyMap(),
    val morningBriefingNote: String = "",
    val morningBriefingSendingSalesman: String? = null,
    val dailyHubTab: DailyHubTab = DailyHubTab.PAGI,
    val eveningRecapSentToday: Boolean = false,
    val eveningRecapNote: String = "",
    val eveningRecapOptions: EveningRecapOptions = EveningRecapOptions(),
    val isSendingEveningRecap: Boolean = false,
    val rayonAliases: List<RayonAliasEntity> = emptyList(),
    val rayonAuditReport: RayonAuditReport = RayonAuditReport(),
    val showRayonAudit: Boolean = false,
    val dailyActivities: List<DailyActivityEntity> = emptyList(),
    val dailyActivityCategories: List<DailyActivityCategoryEntity> = emptyList(),
    val dailyActivitySummary: DailyActivitySummary = DailyActivitySummary(),
    val showDailyActivityForm: Boolean = false,
    val editingDailyActivity: DailyActivityEntity? = null,
    val dailyActivityPrefillCategory: String? = null,
    val dailyActivityPrefill: DailyActivityPrefill? = null,
    val showDailyActivityShare: Boolean = false,
    val dailyActivityShareList: List<DailyActivityEntity> = emptyList(),
    val dailyActivityShareScopeLabel: String = "",
    val dailyActivityShareSingleId: Long? = null,
    val isSharingDailyActivity: Boolean = false,
    val productMasterList: List<ProductMasterEntity> = emptyList(),
    val skuRecencyCatalog: List<SkuRecencySummaryEntity> = emptyList(),
    val stockCards: List<StockCardEntity> = emptyList(),
    val stockCardSummary: StockCardKpiSummary = StockCardKpiSummary(),
    val showStockCardForm: Boolean = false,
    val editingStockCard: StockCardEntity? = null,
    val stockCardPrefill: StockCardPrefill? = null,
    val isExportingStockCard: Boolean = false,
    val pvmDim: PvmDim = PvmDim.SUBBRAND,
    val trendMode: TrendMode = TrendMode.DAY,
    val trendMetric: TrendMetric = TrendMetric.RUPIAH,
    val salesmanChartType: SalesmanChartType = SalesmanChartType.SCATTER,
    val outletTab: OutletTab = OutletTab.AKTIF,
    val outletViewMode: OutletViewMode = OutletViewMode.CARD,
    val outletSortBy: OutletSortBy = OutletSortBy.URGENCY_DESC,
    val outletHealthFilter: OutletHealthFilter = OutletHealthFilter.ALL,
    val outletMissionFilter: OutletMissionFilter = OutletMissionFilter.ALL,
    val selectedCustomMissionRuleId: String? = null,
    val outletSearchQuery: String = "",
    val isSharingOutletMissionImages: Boolean = false,
    val outletFollowUps: Map<String, OutletFollowUpEntity> = emptyMap(),
    val selectedOutletProfile: OutletProfileDetail? = null,
    val selectedOutletKeys: Set<String> = emptySet(),
    val showSelectedOutletsPage: Boolean = false,
    val showBulkOutletStatusDialog: Boolean = false,
    val productTab: ProductTab = ProductTab.SKU,
    val productViewMode: ProductViewMode = ProductViewMode.CARD,
    val productSortBy: ProductSortBy = ProductSortBy.OMSET_DESC,
    val productQuickFilter: ProductQuickFilter = ProductQuickFilter.ALL,
    val productSearchQuery: String = "",
    val selectedSkuProfile: SkuProfileDetail? = null,
    val selectedSkuKeys: Set<String> = emptySet(),
    val showSelectedSkusPage: Boolean = false,
    val salesmanTab: SalesmanTab = SalesmanTab.SALESMAN,
    val salesmanViewMode: SalesmanViewMode = SalesmanViewMode.CARD,
    val salesmanQuickFilter: SalesmanQuickFilter = SalesmanQuickFilter.ALL,
    val salesmanSortCol: SalesmanSortCol = SalesmanSortCol.OMSET,
    val salesmanSortDesc: Boolean = true,
    val salesmanSearchQuery: String = "",
    val selectedSalesmanProfile: SalesmanProfileDetail? = null,
    val selectedSalesmanNames: Set<String> = emptySet(),
    val showSelectedSalesmenPage: Boolean = false,
    val competitorSurveys: List<CompetitorSurveyEntity> = emptyList(),
    val competitorSurveySummary: CompetitorSurveySummary = CompetitorSurveySummary(),
    val showSurveyForm: Boolean = false,
    val editingSurvey: CompetitorSurveyEntity? = null,
    val surveyPrefill: CompetitorSurveyPrefill? = null,
    val insightActions: Map<String, InsightActionEntity> = emptyMap(),
    val insights: List<BusinessInsightItem> = emptyList(),
    val insightSummary: InsightSummary = InsightSummary(),
    val selectedInsight: BusinessInsightItem? = null,
    val selectedInsightKeys: Set<String> = emptySet(),
    val showSelectedInsightsPage: Boolean = false,
    val showBulkInsightStatusDialog: Boolean = false,
    val entityDetail: EntityDetail? = null,
    val computed: DashboardComputedData = DashboardComputedData(),
    val pendingShareBatch: PendingShareBatch? = null,
    val sharedOutletNoteDraft: SharedOutletNoteDraft? = null,
    val snackbarMessage: String? = null
)
