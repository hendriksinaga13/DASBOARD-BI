package com.example.domain

import com.example.domain.settings.DynamicKpiRule
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.IncentiveRule
import com.example.domain.settings.MustHaveRule
import com.example.domain.settings.NplRule
import com.example.domain.settings.PromoProgramRule
import com.example.domain.settings.TargetRule

enum class SalesmanTab(val label: String) {
    SALESMAN("Salesman"),
    TIM_DIVISI("Tim / Divisi")
}

enum class SalesmanViewMode(val label: String) {
    CARD("Kartu Coaching"),
    TABLE("Tabel Metrik")
}

enum class SalesmanQuickFilter(val label: String) {
    ALL("Semua"),
    ON_TRACK("On-Track"),
    PERLU_KEJAR("Perlu Kejar"),
    KRITIS("Kritis"),
    TREN_TURUN("Tren Turun"),
    RETUR_TINGGI("Retur ≥5%"),
    TANPA_TARGET("Tanpa Target")
}

enum class SalesmanSortCol(val label: String) {
    NAME("Salesman"),
    OMSET("Omset"),
    ACH_PCT("Ach %"),
    GAP_PER_HK("Gap / HK"),
    HHT_COV("HHT %"),
    BELUM_BELI("Belum Beli"),
    EC("EC"),
    IPT("IPT"),
    VIR("VIR"),
    DROP_SIZE("Drop Size"),
    DELTA_5W("Δ 5W"),
    RETUR_PCT("Retur %"),
    CARTON("Karton"),
    INVOICE("Faktur"),
    SHARE("Share %")
}

enum class SalesmanPaceStatus(val label: String, val shortLabel: String) {
    ON_TRACK("On-Track", "On-Track"),
    PERLU_KEJAR("Perlu Kejar", "Kejar"),
    KRITIS("Kritis", "Kritis"),
    NAIK("Tren Naik", "Naik"),
    STABIL("Stabil", "Stabil"),
    TURUN("Tren Turun", "Turun")
}

enum class SalesmanBriefingMode(val label: String, val description: String) {
    RINGKAS_PAGI(
        "Briefing Pagi (Ringkas)",
        "Fokus aksi hari ini: Gap/Sisa HK, EC/IPT/HHT/VIR, Gap NPL & Produk Fokus, serta 10 Outlet Belum Beli."
    ),
    EVALUASI_LENGKAP(
        "Evaluasi Lengkap (1-on-1)",
        "Rapor coaching lengkap: Target & EOM, Estimasi Insentif, Gap per Divisi/Subbrand, Program, Outlet Turun & Belum Beli."
    )
}

data class SalesmanCommercialRuleSet(
    val targetRules: List<TargetRule> = emptyList(),
    val incentiveRules: List<IncentiveRule> = emptyList(),
    val focusRules: List<FocusProductRule> = emptyList(),
    val nplRules: List<NplRule> = emptyList(),
    val mustHaveRules: List<MustHaveRule> = emptyList(),
    val promoRules: List<PromoProgramRule> = emptyList(),
    val dynamicKpiRules: List<DynamicKpiRule> = emptyList()
) {
    val activeTargetRules: List<TargetRule> get() = targetRules.filter { it.isActive }
    val activeIncentiveRules: List<IncentiveRule> get() = incentiveRules.filter { it.isActive }
    val activeFocusRules: List<FocusProductRule> get() = focusRules.filter { it.isActive }
    val activeNplRules: List<NplRule> get() = nplRules.filter { it.isActive }
    val activeMustHaveRules: List<MustHaveRule> get() = mustHaveRules.filter { it.isActive }
    val activePromoRules: List<PromoProgramRule> get() = promoRules.filter { it.isActive }
    val activeDynamicKpiRules: List<DynamicKpiRule>
        get() = dynamicKpiRules
            .filter { it.isActive }
            .sortedWith(compareBy<DynamicKpiRule> { it.sortOrder }.thenByDescending { it.updatedAt })
}

data class SalesmanPortfolioKpi(
    val activeSalesmanCount: Int = 0,
    val onTrackCount: Int = 0,
    val warningPaceCount: Int = 0,
    val criticalPaceCount: Int = 0,
    val fallingTrendCount: Int = 0,
    val highReturnSalesmanCount: Int = 0,
    val noTargetCount: Int = 0,
    val totalTargetOmset: Double = 0.0,
    val totalActualOmset: Double = 0.0,
    val teamAchPct: Double = 0.0,
    val teamGapOmset: Double = 0.0,
    val hasAnyTarget: Boolean = false,
    val totalDmpCount: Int = 0,
    val totalOaCount: Int = 0,
    val teamCoverageDmpPct: Double = 0.0,
    val totalNotYetCount: Int = 0,
    val avgEc: Double = 0.0,
    val avgIpt: Double = 0.0,
    val avgVir: Double = 0.0,
    val avgDropSizeRp: Double = 0.0,
    val avgDropSizeCarton: Double = 0.0,
    val grossOmset: Double = 0.0,
    val returnAmount: Double = 0.0,
    val returnPct: Double = 0.0,
    val returnStatus: ProductReturnStatus = ProductReturnStatus.NORMAL,
    val elapsedHk: Int = 0,
    val workingDaysHk: Int = 24,
    val remainingHk: Int = 0,
    val hkPacePct: Double = 100.0,
    val isSinglePeriodScope: Boolean = true,
    val totalEstimatedIncentiveRp: Double = 0.0
)

data class SalesmanTeamSummaryRow(
    val groupName: String,
    val isSalesTeam: Boolean,
    val salesmanCount: Int = 0,
    val onTrackCount: Int = 0,
    val omset: Double = 0.0,
    val sharePct: Double = 0.0,
    val targetOmset: Double = 0.0,
    val hasTarget: Boolean = false,
    val achPct: Double = 0.0,
    val gapOmset: Double = 0.0,
    val qtyCarton: Double = 0.0,
    val oaCount: Int = 0,
    val dmpCount: Int = 0,
    val coverageDmpPct: Double = 0.0,
    val notYetCount: Int = 0,
    val avgEc: Double = 0.0,
    val avgIpt: Double = 0.0,
    val avgVir: Double = 0.0,
    val returnPct: Double = 0.0,
    val returnStatus: ProductReturnStatus = ProductReturnStatus.NORMAL,
    val delta5wPct: Double? = null,
    val paceStatus: SalesmanPaceStatus = SalesmanPaceStatus.STABIL
)

data class SalesmanQualityMetricRow(
    val code: String,
    val label: String,
    val formulaHint: String,
    val actualValue: Double,
    val actualText: String,
    val targetValue: Double? = null,
    val targetText: String = "",
    val teamAvgValue: Double = 0.0,
    val teamAvgText: String = "",
    val gapValue: Double? = null,
    val gapText: String = "",
    val achPct: Double? = null,
    val hasTarget: Boolean = false,
    val isLowerBetter: Boolean = false,
    val status: SalesmanPaceStatus = SalesmanPaceStatus.STABIL
)

data class SalesmanOmsetGapRow(
    val name: String,
    val code: String = "",
    val subtitle: String = "",
    val actualOmset: Double = 0.0,
    val targetOmset: Double = 0.0,
    val hasTarget: Boolean = false,
    val gapOmset: Double = 0.0,
    val gapPerRemainingHk: Double = 0.0,
    val achPct: Double = 0.0,
    val qtyCarton: Double = 0.0,
    val oaCount: Int = 0,
    val returnPct: Double = 0.0,
    val delta5wPct: Double? = null,
    val paceStatus: SalesmanPaceStatus = SalesmanPaceStatus.STABIL
)

enum class SalesmanProgramCategory(val label: String) {
    PRODUK_FOKUS("Produk Fokus"),
    NPL("NPL"),
    MUST_HAVE("Must Have SKU"),
    PROGRAM_BERJALAN("Program Berjalan"),
    DYNAMIC_KPI("KPI Dinamis")
}

data class SalesmanProgramEvalRow(
    val category: SalesmanProgramCategory,
    val ruleId: String,
    val ruleName: String,
    val actualOmset: Double = 0.0,
    val targetOmset: Double = 0.0,
    val gapOmset: Double = 0.0,
    val actualOa: Int = 0,
    val targetOa: Int = 0,
    val gapOa: Int = 0,
    val actualEc: Double = 0.0,
    val targetEc: Double = 0.0,
    val actualCarton: Double = 0.0,
    val targetCarton: Double = 0.0,
    val extraSummary: String = "",
    val achPct: Double = 0.0,
    val hasTarget: Boolean = false,
    val paceStatus: SalesmanPaceStatus = SalesmanPaceStatus.STABIL,
    val unsoldSkus: List<String> = emptyList()
)

data class SalesmanOutletDetailRow(
    val outletKey: String,
    val outletNo: String,
    val outletName: String,
    val rayon: String,
    val tipe: String,
    val omset: Double = 0.0,
    val qtyCarton: Double = 0.0,
    val invoiceCount: Int = 0,
    val delta5wPct: Double? = null,
    val lastOrderDate: String = "",
    val isActiveBuyer: Boolean = false
)

data class SalesmanProfileDetail(
    val salesman: String,
    val salesTeam: String,
    val coverageLabel: String,
    val rayonLabel: String,
    val filterSummary: String,
    val isSinglePeriodScope: Boolean,
    val periodCount: Int,
    val row: SalesmanPerformanceRow,
    val elapsedHk: Int,
    val workingDaysHk: Int,
    val remainingHk: Int,
    val hkPacePct: Double,
    val projectedEomOmset: Double,
    val avgPerPeriodOmset: Double,
    val estimatedIncentiveRp: Double,
    val incentiveDetailLabel: String,
    val qualityMetrics: List<SalesmanQualityMetricRow>,
    val divisionGaps: List<SalesmanOmsetGapRow>,
    val subbrandGaps: List<SalesmanOmsetGapRow>,
    val productGaps: List<SalesmanOmsetGapRow>,
    val programEvals: List<SalesmanProgramEvalRow>,
    val periodTrend: List<TrendPoint>,
    val unboughtOutlets: List<SalesmanOutletDetailRow>,
    val boughtOutlets: List<SalesmanOutletDetailRow>
)
