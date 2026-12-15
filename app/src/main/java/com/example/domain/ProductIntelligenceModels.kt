package com.example.domain

import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.MustHaveRule
import com.example.domain.settings.NplRule

enum class ProductTab(val label: String) {
    SKU("SKU"),
    SUBBRAND("Subbrand"),
    DIVISI("Divisi"),
    BELUM_TERJUAL("Belum Terjual")
}

enum class ProductViewMode(val label: String) {
    CARD("Kartu"),
    TABLE("Tabel")
}

enum class ProductSortBy(val label: String) {
    OMSET_DESC("Omset Tertinggi"),
    CARTON_DESC("Karton Tertinggi"),
    PENETRATION_DESC("Penetrasi Tertinggi"),
    DELTA_5W_DESC("Tren Naik Tertinggi"),
    DELTA_5W_ASC("Tren Turun Terdalam"),
    RETURN_DESC("Retur % Tertinggi"),
    NAME_ASC("Nama A–Z")
}

enum class ProductQuickFilter(val label: String) {
    ALL("Semua"),
    PARETO_A("Pareto A"),
    NAIK("Naik"),
    TURUN("Turun"),
    RETUR_TINGGI("Retur ≥5%"),
    PROGRAM("Program")
}

enum class ParetoClass(val code: String, val label: String) {
    A("A", "Pareto A"),
    B("B", "Pareto B"),
    C("C", "Pareto C")
}

enum class ProductTrendStatus(val label: String) {
    NAIK("Naik"),
    STABIL("Stabil"),
    TURUN("Turun"),
    BARU("Baru")
}

enum class ProductReturnStatus(val label: String) {
    NORMAL("Normal"),
    WASPADA("Waspada"),
    KRITIS("Kritis")
}

enum class ProductProgramTag(val label: String) {
    FOKUS("FOKUS"),
    NPL("NPL"),
    MUST_HAVE("MUST-HAVE")
}

data class ProductProgramRuleSet(
    val focusRules: List<FocusProductRule> = emptyList(),
    val nplRules: List<NplRule> = emptyList(),
    val mustHaveRules: List<MustHaveRule> = emptyList()
) {
    val activeFocusRules: List<FocusProductRule>
        get() = focusRules.filter { it.isActive }
    val activeNplRules: List<NplRule>
        get() = nplRules.filter { it.isActive }
    val activeMustHaveRules: List<MustHaveRule>
        get() = mustHaveRules.filter { it.isActive }
}

data class ProductGroupSummaryRow(
    val name: String,
    val isDivision: Boolean,
    val divisionOrder: Int = Int.MAX_VALUE,
    val activeSkuCount: Int = 0,
    val omset: Double = 0.0,
    val sharePct: Double = 0.0,
    val qtyCarton: Double = 0.0,
    val grossOmset: Double = 0.0,
    val returnAmount: Double = 0.0,
    val returnPct: Double = 0.0,
    val returnStatus: ProductReturnStatus = ProductReturnStatus.NORMAL,
    val oaCount: Int = 0,
    val dmpBaseCount: Int = 0,
    val penetrationPct: Double = 0.0,
    val usesDmpBasis: Boolean = true,
    val avg5wOmset: Double = 0.0,
    val avgLmOmset: Double = 0.0,
    val delta5wPct: Double? = null,
    val trendStatus: ProductTrendStatus = ProductTrendStatus.STABIL,
    val lineCount: Int = 0
)

data class ZeroSalesProductRow(
    val pcode: String,
    val productName: String,
    val divisi: String,
    val divisionOrder: Int,
    val subbrand: String,
    val kemasan: String,
    val unit: String,
    val programTags: Set<ProductProgramTag> = emptySet()
)

data class ProductPortfolioKpi(
    val activeSkuCount: Int = 0,
    val masterSkuCount: Int = 0,
    val activeSubbrandCount: Int = 0,
    val activeDivisionCount: Int = 0,
    val dmpBaseCount: Int = 0,
    val activeOaBaseCount: Int = 0,
    val usesDmpBasis: Boolean = true,
    val avgPenetrationPct: Double = 0.0,
    val grossOmset: Double = 0.0,
    val returnAmount: Double = 0.0,
    val returnPct: Double = 0.0,
    val returnStatus: ProductReturnStatus = ProductReturnStatus.NORMAL,
    val risingSkuCount: Int = 0,
    val fallingSkuCount: Int = 0,
    val paretoACount: Int = 0,
    val paretoASharePct: Double = 0.0,
    val highReturnSkuCount: Int = 0,
    val warningReturnSkuCount: Int = 0,
    val programSkuCount: Int = 0,
    val zeroSalesSkuCount: Int = 0,
    val salesmanCoverageNote: String = ""
)

data class SkuOutletBoughtRow(
    val outletKey: String,
    val outletNo: String,
    val outletName: String,
    val salesman: String,
    val rayon: String,
    val tipe: String,
    val omset: Double,
    val qtyCarton: Double,
    val invoiceCount: Int,
    val lastOrderDate: String
)

data class SkuOutletUnboughtRow(
    val outletKey: String,
    val outletNo: String,
    val outletName: String,
    val salesman: String,
    val rayon: String,
    val tipe: String,
    val isActiveInPeriod: Boolean
)

data class SkuProfileDetail(
    val skuKey: String,
    val row: ProductContributionRow,
    val usesDmpBasis: Boolean,
    val periodTrend: List<TrendPoint>,
    val boughtOutlets: List<SkuOutletBoughtRow>,
    val unboughtOutlets: List<SkuOutletUnboughtRow>,
    val filterSummary: String
) {
    val activeUnboughtCount: Int
        get() = unboughtOutlets.count { it.isActiveInPeriod }
}
