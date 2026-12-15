package com.example.domain.settings

import com.example.data.local.OutletMasterEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import com.example.domain.M245CanonicalMath
import com.example.domain.M245Formatters
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

/**
 * Metrik utama yang dapat dihitung otomatis oleh Studio KPI Dinamis
 * langsung dari data transaksi LBP & Master Outlet DMP tanpa perlu ubah kode.
 */
enum class DynamicKpiMetric(
    val key: String,
    val label: String,
    val unitLabel: String,
    val isDecimal: Boolean = false
) {
    OMSET_RP("OMSET_RP", "Omset Neto (Rp)", "Rp", isDecimal = false),
    CARTON("CARTON", "Volume Karton", "Ktn", isDecimal = true),
    QTY_PCS("QTY_PCS", "Volume Pcs / RCG", "Pcs", isDecimal = false),
    OA("OA", "Outlet Aktif (OA)", "OA", isDecimal = false),
    QUALIFIED_OUTLETS("QUALIFIED_OUTLETS", "Toko Lolos Syarat", "Toko", isDecimal = false),
    REPEAT_ORDER("REPEAT_ORDER", "Repeat Order (RO)", "RO", isDecimal = false),
    EC("EC", "Efektif Call (EC)", "EC/HK", isDecimal = true),
    UNIQUE_SKU("UNIQUE_SKU", "SKU Unik Terjual", "SKU", isDecimal = false),
    COVERAGE_DMP_PCT("COVERAGE_DMP_PCT", "Coverage DMP (%)", "%", isDecimal = true);

    companion object {
        fun fromKey(key: String?): DynamicKpiMetric =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: QUALIFIED_OUTLETS
    }
}

/**
 * Metrik kelayakan per outlet agar satu toko dinyatakan LULUS / TUNTAS pada KPI dinamis ini.
 */
enum class OutletQualifyMetric(
    val key: String,
    val label: String,
    val shortUnit: String,
    val isDecimal: Boolean = false
) {
    OMSET_RP("OMSET_RP", "Omset Toko (Rp)", "Rp", isDecimal = false),
    CARTON("CARTON", "Karton Toko", "Ktn", isDecimal = true),
    QTY_PCS("QTY_PCS", "Qty Pcs Toko", "Pcs", isDecimal = false),
    INVOICE_COUNT("INVOICE_COUNT", "Jumlah Faktur (RO)", "Faktur", isDecimal = false),
    UNIQUE_SKU("UNIQUE_SKU", "Jumlah SKU Unik", "SKU", isDecimal = false);

    companion object {
        fun fromKey(key: String?): OutletQualifyMetric =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CARTON
    }
}

enum class QualifyOperator(
    val key: String,
    val label: String,
    val symbol: String
) {
    GTE("GTE", "Minimal (≥)", "≥"),
    GT("GT", "Lebih dari (>)", ">"),
    EQ("EQ", "Tepat (=)", "=");

    fun evaluate(actual: Double, threshold: Double): Boolean = when (this) {
        GTE -> actual + 1e-6 >= threshold
        GT -> actual > threshold + 1e-6
        EQ -> abs(actual - threshold) <= 1e-6
    }

    companion object {
        fun fromKey(key: String?): QualifyOperator =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: GTE
    }
}

enum class DynamicKpiAccent(val key: String, val label: String) {
    PRIMARY("PRIMARY", "Hijau Utama"),
    POSITIVE("POSITIVE", "Emerald Sukses"),
    WARNING("WARNING", "Amber Prioritas"),
    PURPLE("PURPLE", "Ungu Strategis"),
    CYAN("CYAN", "Biru Cyan"),
    NEGATIVE("NEGATIVE", "Merah Fokus");

    companion object {
        fun fromKey(key: String?): DynamicKpiAccent =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: PRIMARY
    }
}

enum class DynamicKpiPreset(
    val title: String,
    val subtitle: String,
    val shortBadge: String,
    val accent: DynamicKpiAccent
) {
    REPEAT_ORDER_BOOSTER(
        title = "Repeat Order Booster",
        subtitle = "Hitung toko yang repeat order ≥ 3 faktur dalam periode",
        shortBadge = "RO3X",
        accent = DynamicKpiAccent.PURPLE
    ),
    MIN_OMSET_TOKO(
        title = "Min Omset Per Toko",
        subtitle = "Outlet lulus jika belanja neto ≥ Rp 500.000",
        shortBadge = "BIGB",
        accent = DynamicKpiAccent.WARNING
    ),
    VOLUME_KARTON_SUBBRAND(
        title = "Volume Karton Subbrand",
        subtitle = "Fokus volume karton & misi minimal 2 Ktn per toko",
        shortBadge = "KTN",
        accent = DynamicKpiAccent.PRIMARY
    ),
    MULTI_SKU_COMBO(
        title = "Multi-SKU Combo",
        subtitle = "Outlet lulus jika membeli minimal 2 SKU unik",
        shortBadge = "COMBO",
        accent = DynamicKpiAccent.CYAN
    ),
    COVERAGE_DMP(
        title = "Coverage DMP Target",
        subtitle = "Persentase cakupan outlet DMP aktif bertransaksi",
        shortBadge = "COV",
        accent = DynamicKpiAccent.POSITIVE
    ),
    BLANK(
        title = "Mulai Kosong (Custom)",
        subtitle = "Susun sendiri metrik, syarat toko, produk & bobot",
        shortBadge = "KPI",
        accent = DynamicKpiAccent.PRIMARY
    )
}

data class OutletQualifyRule(
    val metric: OutletQualifyMetric = OutletQualifyMetric.CARTON,
    val operator: QualifyOperator = QualifyOperator.GTE,
    val threshold: Double = 1.0
) {
    fun matches(actual: Double): Boolean {
        val safeThreshold = if (threshold.isFinite() && threshold >= 0.0) threshold else 0.0
        return if (safeThreshold <= 0.0 && operator == QualifyOperator.GTE) {
            actual > 0.0
        } else {
            operator.evaluate(actual, safeThreshold)
        }
    }

    fun formatCondition(): String {
        val t = if (threshold.isFinite()) threshold else 0.0
        val valText = when (metric) {
            OutletQualifyMetric.OMSET_RP -> M245Formatters.compactRp(t)
            OutletQualifyMetric.CARTON -> "${M245Formatters.fmtDec1(t)} Ktn"
            OutletQualifyMetric.QTY_PCS -> "${M245Formatters.fmtInt(t.roundToInt())} Pcs"
            OutletQualifyMetric.INVOICE_COUNT -> "${t.roundToInt()} Faktur"
            OutletQualifyMetric.UNIQUE_SKU -> "${t.roundToInt()} SKU"
        }
        return "${metric.label} ${operator.symbol} $valText"
    }

    fun formatGap(actual: Double): String {
        val gap = max(0.0, threshold - actual)
        if (gap <= 0.0) return ""
        return when (metric) {
            OutletQualifyMetric.OMSET_RP -> M245Formatters.compactRp(gap)
            OutletQualifyMetric.CARTON -> "${M245Formatters.fmtDec1(gap)} Ktn"
            OutletQualifyMetric.QTY_PCS -> "${M245Formatters.fmtInt(gap.roundToInt())} Pcs"
            OutletQualifyMetric.INVOICE_COUNT -> "${max(1, kotlin.math.ceil(gap).toInt())} Faktur"
            OutletQualifyMetric.UNIQUE_SKU -> "${max(1, kotlin.math.ceil(gap).toInt())} SKU"
        }
    }
}

/**
 * Definisi 1 aturan KPI Dinamis (config-driven) yang tersimpan di Room `setting_configs`.
 * Target per salesman diatur terpusat di Target Setting (anti-double omset).
 */
data class DynamicKpiRule(
    val id: String = "DKPI-${UUID.randomUUID().toString().take(8).uppercase()}",
    val name: String = "",
    val shortBadge: String = "KPI",
    val description: String = "",
    val accentToken: DynamicKpiAccent = DynamicKpiAccent.PRIMARY,
    val sortOrder: Int = 0,
    val startDate: String = todayIso(),
    val endDate: String = todayIso(),
    val salesman: String = "", // "" = Semua Salesman
    val divisi: Set<String> = emptySet(),
    val subbrands: Set<String> = emptySet(),
    val products: Set<String> = emptySet(),
    val channels: Set<String> = emptySet(),
    val outletTypes: Set<String> = emptySet(),
    val primaryMetric: DynamicKpiMetric = DynamicKpiMetric.QUALIFIED_OUTLETS,
    val minInvoiceForRo: Int = 2,
    val outletQualifyRule: OutletQualifyRule = OutletQualifyRule(),
    val weightPct: Double = 0.0,
    val showInExecutive: Boolean = true,
    val showInOutletMission: Boolean = true,
    val showInTargetSetting: Boolean = true,
    val showInSalesmanIntel: Boolean = true,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val cleanBadge: String
        get() = shortBadge.trim().uppercase(Locale.ROOT).take(6).ifBlank { "KPI" }

    val effectiveRoMin: Int
        get() = minInvoiceForRo.coerceIn(2, 30)
}

data class ResolvedDynamicKpiTarget(
    val targetValue: Double,
    val linkedSalesmenCount: Int,
    val isFromTargetSetting: Boolean
)

data class DynamicKpiOutletCheck(
    val passed: Boolean,
    val actualMetricValue: Double,
    val gapToThreshold: Double
)

data class DynamicKpiEvaluation(
    val rule: DynamicKpiRule,
    val hkRealized: Int,
    val targetHk: Int,
    val matchedLines: Int,
    val actualValue: Double,
    val targetValue: Double,
    val isTargetFromSetting: Boolean,
    val linkedSalesmenCount: Int,
    val achievement: SharedAchievementResult,
    val baseOutletCount: Int,
    val qualifiedOutletsCount: Int,
    val unqualifiedOutletsCount: Int,
    val actualOmset: Double,
    val actualCarton: Double,
    val actualQtyPcs: Double,
    val actualOa: Int,
    val actualEc: Double,
    val actualRepeatOrder: Int,
    val actualUniqueSku: Int,
    val coverageDmpPct: Double,
    val overallPct: Double,
    val overallBand: AchievementBand
)

object DynamicKpiRuleEngine {

    private const val RULE_ID_PREFIX = "DYNAMIC_KPI::RULE::"
    private const val TEMPLATE_SCHEMA = "m245_dynamic_kpi_template_v1"

    fun isDynamicKpiRuleEntity(entity: SettingConfigEntity): Boolean {
        return entity.moduleKey == SettingModule.DYNAMIC_KPI.key &&
            entity.configId.startsWith(RULE_ID_PREFIX)
    }

    fun createFromPreset(
        preset: DynamicKpiPreset,
        startDate: String,
        endDate: String
    ): DynamicKpiRule {
        return when (preset) {
            DynamicKpiPreset.REPEAT_ORDER_BOOSTER -> DynamicKpiRule(
                name = "Repeat Order 3x",
                shortBadge = preset.shortBadge,
                description = "Toko melakukan pembelian minimal 3 faktur dalam periode aktif.",
                accentToken = preset.accent,
                startDate = startDate,
                endDate = endDate,
                primaryMetric = DynamicKpiMetric.REPEAT_ORDER,
                minInvoiceForRo = 3,
                outletQualifyRule = OutletQualifyRule(
                    metric = OutletQualifyMetric.INVOICE_COUNT,
                    operator = QualifyOperator.GTE,
                    threshold = 3.0
                ),
                weightPct = 20.0
            )
            DynamicKpiPreset.MIN_OMSET_TOKO -> DynamicKpiRule(
                name = "Min Omset Toko 500rb",
                shortBadge = preset.shortBadge,
                description = "Outlet dinyatakan lulus jika omset neto minimal Rp 500.000.",
                accentToken = preset.accent,
                startDate = startDate,
                endDate = endDate,
                primaryMetric = DynamicKpiMetric.QUALIFIED_OUTLETS,
                outletQualifyRule = OutletQualifyRule(
                    metric = OutletQualifyMetric.OMSET_RP,
                    operator = QualifyOperator.GTE,
                    threshold = 500_000.0
                ),
                weightPct = 20.0
            )
            DynamicKpiPreset.VOLUME_KARTON_SUBBRAND -> DynamicKpiRule(
                name = "Volume Karton Fokus",
                shortBadge = preset.shortBadge,
                description = "Akumulasi volume karton neto dengan misi minimal 2 karton per toko.",
                accentToken = preset.accent,
                startDate = startDate,
                endDate = endDate,
                primaryMetric = DynamicKpiMetric.CARTON,
                outletQualifyRule = OutletQualifyRule(
                    metric = OutletQualifyMetric.CARTON,
                    operator = QualifyOperator.GTE,
                    threshold = 2.0
                ),
                weightPct = 25.0
            )
            DynamicKpiPreset.MULTI_SKU_COMBO -> DynamicKpiRule(
                name = "Multi-SKU Combo 2+",
                shortBadge = preset.shortBadge,
                description = "Mendorong variasi distribusi minimal 2 SKU unik per toko.",
                accentToken = preset.accent,
                startDate = startDate,
                endDate = endDate,
                primaryMetric = DynamicKpiMetric.QUALIFIED_OUTLETS,
                outletQualifyRule = OutletQualifyRule(
                    metric = OutletQualifyMetric.UNIQUE_SKU,
                    operator = QualifyOperator.GTE,
                    threshold = 2.0
                ),
                weightPct = 15.0
            )
            DynamicKpiPreset.COVERAGE_DMP -> DynamicKpiRule(
                name = "Coverage DMP Aktif",
                shortBadge = preset.shortBadge,
                description = "Persentase toko Master DMP yang berhasil aktif bertransaksi (OA).",
                accentToken = preset.accent,
                startDate = startDate,
                endDate = endDate,
                primaryMetric = DynamicKpiMetric.COVERAGE_DMP_PCT,
                outletQualifyRule = OutletQualifyRule(
                    metric = OutletQualifyMetric.INVOICE_COUNT,
                    operator = QualifyOperator.GTE,
                    threshold = 1.0
                ),
                weightPct = 20.0
            )
            DynamicKpiPreset.BLANK -> DynamicKpiRule(
                name = "",
                shortBadge = "KPI",
                accentToken = DynamicKpiAccent.PRIMARY,
                startDate = startDate,
                endDate = endDate,
                primaryMetric = DynamicKpiMetric.QUALIFIED_OUTLETS,
                outletQualifyRule = OutletQualifyRule(
                    metric = OutletQualifyMetric.CARTON,
                    operator = QualifyOperator.GTE,
                    threshold = 1.0
                ),
                weightPct = 0.0
            )
        }
    }

    fun toJsonObject(rule: DynamicKpiRule): JSONObject {
        val qualifyObj = JSONObject().apply {
            put("metric", rule.outletQualifyRule.metric.key)
            put("operator", rule.outletQualifyRule.operator.key)
            put("threshold", rule.outletQualifyRule.threshold)
        }
        return JSONObject().apply {
            put("id", rule.id)
            put("name", rule.name)
            put("shortBadge", rule.cleanBadge)
            put("description", rule.description)
            put("accentToken", rule.accentToken.key)
            put("sortOrder", rule.sortOrder)
            put("startDate", rule.startDate)
            put("endDate", rule.endDate)
            put("salesman", rule.salesman)
            put("divisi", JSONArray(rule.divisi.sorted()))
            put("subbrands", JSONArray(rule.subbrands.sorted()))
            put("products", JSONArray(rule.products.sorted()))
            put("channels", JSONArray(rule.channels.sorted()))
            put("outletTypes", JSONArray(rule.outletTypes.sorted()))
            put("primaryMetric", rule.primaryMetric.key)
            put("minInvoiceForRo", rule.effectiveRoMin)
            put("outletQualifyRule", qualifyObj)
            put("weightPct", rule.weightPct.coerceIn(0.0, 100.0))
            put("showInExecutive", rule.showInExecutive)
            put("showInOutletMission", rule.showInOutletMission)
            put("showInTargetSetting", rule.showInTargetSetting)
            put("showInSalesmanIntel", rule.showInSalesmanIntel)
            put("isActive", rule.isActive)
        }
    }

    fun fromJsonObject(obj: JSONObject, fallbackId: String = "", fallbackActive: Boolean = true, fallbackUpdatedAt: Long = System.currentTimeMillis()): DynamicKpiRule? {
        return try {
            val qObj = obj.optJSONObject("outletQualifyRule")
            val qualify = if (qObj != null) {
                OutletQualifyRule(
                    metric = OutletQualifyMetric.fromKey(qObj.optString("metric")),
                    operator = QualifyOperator.fromKey(qObj.optString("operator")),
                    threshold = qObj.optDouble("threshold", 1.0).takeIf { it.isFinite() && it >= 0.0 } ?: 1.0
                )
            } else {
                OutletQualifyRule()
            }
            val parsedId = obj.optString("id").trim().ifBlank {
                fallbackId.ifBlank { "DKPI-${UUID.randomUUID().toString().take(8).uppercase()}" }
            }
            DynamicKpiRule(
                id = parsedId,
                name = obj.optString("name", "").trim(),
                shortBadge = obj.optString("shortBadge", "KPI").trim().uppercase(Locale.ROOT).take(6).ifBlank { "KPI" },
                description = obj.optString("description", "").trim(),
                accentToken = DynamicKpiAccent.fromKey(obj.optString("accentToken")),
                sortOrder = obj.optInt("sortOrder", 0),
                startDate = obj.optString("startDate", todayIso()),
                endDate = obj.optString("endDate", todayIso()),
                salesman = obj.optString("salesman", "").trim(),
                divisi = jsonSet(obj.optJSONArray("divisi")),
                subbrands = jsonSet(obj.optJSONArray("subbrands")),
                products = jsonSet(obj.optJSONArray("products")),
                channels = jsonSet(obj.optJSONArray("channels")),
                outletTypes = jsonSet(obj.optJSONArray("outletTypes")),
                primaryMetric = DynamicKpiMetric.fromKey(obj.optString("primaryMetric")),
                minInvoiceForRo = obj.optInt("minInvoiceForRo", 2).coerceIn(2, 30),
                outletQualifyRule = qualify,
                weightPct = obj.optDouble("weightPct", 0.0).takeIf { it.isFinite() }?.coerceIn(0.0, 100.0) ?: 0.0,
                showInExecutive = obj.optBoolean("showInExecutive", true),
                showInOutletMission = obj.optBoolean("showInOutletMission", true),
                showInTargetSetting = obj.optBoolean("showInTargetSetting", true),
                showInSalesmanIntel = obj.optBoolean("showInSalesmanIntel", true),
                isActive = obj.optBoolean("isActive", fallbackActive),
                updatedAt = fallbackUpdatedAt
            )
        } catch (_: Exception) {
            null
        }
    }

    fun toEntity(rule: DynamicKpiRule): SettingConfigEntity {
        val periodKey = if (rule.startDate.length >= 7) rule.startDate.substring(0, 7) else "CUSTOM"
        return SettingConfigEntity(
            configId = "$RULE_ID_PREFIX${rule.id}",
            moduleKey = SettingModule.DYNAMIC_KPI.key,
            periodKey = periodKey,
            title = rule.name.ifBlank { "KPI Dinamis" },
            isActive = rule.isActive,
            startDate = rule.startDate,
            endDate = rule.endDate,
            payloadJson = toJsonObject(rule).toString(),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun fromEntity(entity: SettingConfigEntity): DynamicKpiRule? {
        if (!isDynamicKpiRuleEntity(entity)) return null
        return try {
            val obj = JSONObject(entity.payloadJson)
            fromJsonObject(
                obj = obj,
                fallbackId = entity.configId.removePrefix(RULE_ID_PREFIX),
                fallbackActive = entity.isActive,
                fallbackUpdatedAt = entity.updatedAt
            )?.copy(
                name = obj.optString("name", entity.title).ifBlank { entity.title },
                isActive = entity.isActive,
                updatedAt = entity.updatedAt
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Ekspor seluruh definisi KPI Dinamis menjadi file template JSON portabel antar perangkat.
     */
    fun exportRulesToJson(rules: List<DynamicKpiRule>): String {
        val arr = JSONArray()
        for (rule in rules) {
            arr.put(toJsonObject(rule))
        }
        return JSONObject().apply {
            put("schema", TEMPLATE_SCHEMA)
            put("exportedAt", System.currentTimeMillis())
            put("count", rules.size)
            put("rules", arr)
        }.toString(2)
    }

    /**
     * Impor definisi KPI Dinamis dari template JSON (mendukung format bundel atau array langsung).
     */
    fun importRulesFromJson(rawJson: String): List<DynamicKpiRule> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        val results = ArrayList<DynamicKpiRule>()
        try {
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    fromJsonObject(item)?.takeIf { it.name.isNotBlank() }?.let { results.add(it) }
                }
            } else {
                val root = JSONObject(trimmed)
                val arr = root.optJSONArray("rules")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        fromJsonObject(item)?.takeIf { it.name.isNotBlank() }?.let { results.add(it) }
                    }
                } else {
                    fromJsonObject(root)?.takeIf { it.name.isNotBlank() }?.let { results.add(it) }
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return results
    }

    /**
     * Evaluasi syarat kelayakan untuk 1 outlet pada daftar transaksi yang sudah masuk scope produk & tanggal.
     * Dipakai bersama oleh DynamicKpiRuleEngine & OutletMissionEngine agar hasilnya 100% identik.
     */
    fun evaluateOutletRows(
        rule: DynamicKpiRule,
        scopedOutletRows: List<TransactionEntity>
    ): DynamicKpiOutletCheck {
        var netOmset = 0.0
        var netCarton = 0.0
        var netPcs = 0.0
        val invoices = HashSet<String>()
        val uniqueSkus = HashSet<String>()

        for (tx in scopedOutletRows) {
            netOmset += SharedRuleEngine.extractRowMetric(tx, SharedMetricUnit.RP)
            netCarton += SharedRuleEngine.extractRowMetric(tx, SharedMetricUnit.CARTON)
            netPcs += SharedRuleEngine.extractRowMetric(tx, SharedMetricUnit.PCS)
            if (tx.tt == "F") {
                val inv = tx.invoice.trim()
                if (M245CanonicalMath.isRealInvoice(inv)) {
                    invoices.add(inv)
                }
                val sku = SharedRuleEngine.skuKeyFor(tx)
                if (sku.isNotEmpty()) uniqueSkus.add(sku)
            }
        }

        val qRule = rule.outletQualifyRule
        val actual = when (qRule.metric) {
            OutletQualifyMetric.OMSET_RP -> max(0.0, netOmset)
            OutletQualifyMetric.CARTON -> max(0.0, netCarton)
            OutletQualifyMetric.QTY_PCS -> max(0.0, netPcs)
            OutletQualifyMetric.INVOICE_COUNT -> invoices.size.toDouble()
            OutletQualifyMetric.UNIQUE_SKU -> uniqueSkus.size.toDouble()
        }
        val passed = qRule.matches(actual)
        val gap = max(0.0, qRule.threshold - actual)
        return DynamicKpiOutletCheck(
            passed = passed,
            actualMetricValue = actual,
            gapToThreshold = gap
        )
    }

    fun evaluateRule(
        rule: DynamicKpiRule,
        allTransactions: List<TransactionEntity>,
        masterOutlets: List<OutletMasterEntity>,
        catalog: SharedCatalog,
        hkConfig: HkCalendarConfig,
        activeTargetRules: List<TargetRule> = emptyList(),
        overrideSalesman: String? = null
    ): DynamicKpiEvaluation {
        val effSalesman = overrideSalesman ?: rule.salesman
        val hkSummary = HkCalendarEngine.calculateRange(rule.startDate, rule.endDate, hkConfig)
        val targetHk = max(1, hkSummary.workingDays)

        val matched = SharedRuleEngine.filterTransactionsByScope(
            transactions = allTransactions,
            scope = SharedScopeFilter(
                startDate = rule.startDate,
                endDate = rule.endDate,
                salesmen = if (effSalesman.isBlank()) emptySet() else setOf(effSalesman),
                divisi = rule.divisi,
                subbrands = rule.subbrands,
                products = rule.products,
                channels = rule.channels,
                outletTypes = rule.outletTypes
            )
        )

        var actualOmset = 0.0
        var actualCarton = 0.0
        var actualPcs = 0.0
        val rowsByOutlet = HashMap<String, MutableList<TransactionEntity>>()
        val outletInvoices = HashMap<String, HashSet<String>>()
        val activeSkus = HashSet<String>()

        for (r in matched) {
            actualOmset += SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
            actualCarton += SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.CARTON)
            actualPcs += SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.PCS)
            val ok = r.outletKey.trim().ifEmpty { r.outletNo.trim().ifEmpty { r.outlet.trim() } }
            if (ok.isNotEmpty()) {
                rowsByOutlet.getOrPut(ok) { ArrayList() }.add(r)
                if (r.tt == "F") {
                    val inv = r.invoice.trim()
                    if (M245CanonicalMath.isRealInvoice(inv)) {
                        outletInvoices.getOrPut(ok) { HashSet() }.add(inv)
                    }
                    val sku = SharedRuleEngine.skuKeyFor(r)
                    if (sku.isNotEmpty()) activeSkus.add(sku)
                }
            }
        }

        val prod = SharedRuleEngine.computeProductivityMetrics(matched)
        val hkReal = prod.hkRealized
        val actualOa = prod.oa
        val actualEc = prod.ec
        val roThreshold = rule.effectiveRoMin
        val actualRepeatOrder = outletInvoices.values.count { it.size >= roThreshold }
        val actualUniqueSku = activeSkus.size

        // Count qualified outlets based on outletQualifyRule
        var qualifiedCount = 0
        for ((_, outletRows) in rowsByOutlet) {
            if (evaluateOutletRows(rule, outletRows).passed) {
                qualifiedCount++
            }
        }

        // Base DMP outlets matching salesman, channel & outletTypes
        val baseOutlets = resolveScopedBaseOutlets(
            rule = rule,
            overrideSalesman = effSalesman,
            masterOutlets = masterOutlets,
            catalog = catalog,
            matchedOutletKeys = rowsByOutlet.keys
        )
        val baseCount = max(baseOutlets, rowsByOutlet.size)
        val unqualifiedCount = max(0, baseCount - qualifiedCount)
        val coverageDmpPct = if (baseOutlets > 0) {
            (actualOa.toDouble() / baseOutlets.toDouble()) * 100.0
        } else {
            0.0
        }

        val actualValue = when (rule.primaryMetric) {
            DynamicKpiMetric.OMSET_RP -> actualOmset
            DynamicKpiMetric.CARTON -> actualCarton
            DynamicKpiMetric.QTY_PCS -> actualPcs
            DynamicKpiMetric.OA -> actualOa.toDouble()
            DynamicKpiMetric.QUALIFIED_OUTLETS -> qualifiedCount.toDouble()
            DynamicKpiMetric.REPEAT_ORDER -> actualRepeatOrder.toDouble()
            DynamicKpiMetric.EC -> actualEc
            DynamicKpiMetric.UNIQUE_SKU -> actualUniqueSku.toDouble()
            DynamicKpiMetric.COVERAGE_DMP_PCT -> coverageDmpPct
        }

        val resolvedTarget = TargetRuleEngine.resolveEffectiveDynamicKpiTarget(
            rule = rule,
            activeTargetRules = activeTargetRules,
            overrideSalesman = overrideSalesman
        )
        val targetValue = resolvedTarget.targetValue
        val achievement = SharedRuleEngine.computeAchievement(
            target = targetValue,
            actual = actualValue,
            hkTarget = targetHk,
            hkRealized = hkReal,
            isDailyMetric = rule.primaryMetric == DynamicKpiMetric.EC
        )

        val overallPct = when {
            targetValue > 0.0 -> achievement.pct
            rule.primaryMetric == DynamicKpiMetric.COVERAGE_DMP_PCT -> coverageDmpPct
            rule.primaryMetric == DynamicKpiMetric.QUALIFIED_OUTLETS && baseCount > 0 ->
                (qualifiedCount.toDouble() / baseCount.toDouble()) * 100.0
            else -> 0.0
        }
        val overallBand = when {
            overallPct >= 100.0 -> AchievementBand.ACHIEVED
            overallPct >= 85.0 -> AchievementBand.ON_TRACK
            else -> AchievementBand.BEHIND
        }

        return DynamicKpiEvaluation(
            rule = rule,
            hkRealized = hkReal,
            targetHk = targetHk,
            matchedLines = matched.size,
            actualValue = actualValue,
            targetValue = targetValue,
            isTargetFromSetting = resolvedTarget.isFromTargetSetting,
            linkedSalesmenCount = resolvedTarget.linkedSalesmenCount,
            achievement = achievement,
            baseOutletCount = baseCount,
            qualifiedOutletsCount = qualifiedCount,
            unqualifiedOutletsCount = unqualifiedCount,
            actualOmset = actualOmset,
            actualCarton = actualCarton,
            actualQtyPcs = actualPcs,
            actualOa = actualOa,
            actualEc = actualEc,
            actualRepeatOrder = actualRepeatOrder,
            actualUniqueSku = actualUniqueSku,
            coverageDmpPct = coverageDmpPct,
            overallPct = overallPct,
            overallBand = overallBand
        )
    }

    private fun resolveScopedBaseOutlets(
        rule: DynamicKpiRule,
        overrideSalesman: String,
        masterOutlets: List<OutletMasterEntity>,
        catalog: SharedCatalog,
        matchedOutletKeys: Set<String>
    ): Int {
        if (masterOutlets.isEmpty()) return matchedOutletKeys.size
        val activeSalesmen = catalog.salesmen.map { SharedRuleEngine.normStr(it.name) }.toSet()
        val smNorm = SharedRuleEngine.normStr(overrideSalesman)
        val chNorm = rule.channels.map { SharedRuleEngine.normStr(it) }.filter { it.isNotEmpty() }.toSet()
        val tpNorm = rule.outletTypes.map { SharedRuleEngine.normStr(it) }.filter { it.isNotEmpty() }.toSet()

        val seen = HashSet<String>()
        for (o in masterOutlets) {
            val key = o.outletNo.trim().ifEmpty { o.outlet.trim() }
            if (key.isEmpty()) continue
            val oSm = SharedRuleEngine.normStr(o.salesman)
            val matchSm = if (smNorm.isNotEmpty()) {
                oSm == smNorm
            } else {
                activeSalesmen.isEmpty() || oSm in activeSalesmen
            }
            if (!matchSm) continue
            if (chNorm.isNotEmpty() && SharedRuleEngine.normStr(o.channel) !in chNorm) continue
            if (tpNorm.isNotEmpty() && SharedRuleEngine.normStr(o.tipe) !in tpNorm) continue
            seen.add(key)
        }
        return seen.size
    }

    fun formatMetricValue(metric: DynamicKpiMetric, value: Double): String {
        val v = if (value.isFinite()) value else 0.0
        return when (metric) {
            DynamicKpiMetric.OMSET_RP -> M245Formatters.compactRp(v)
            DynamicKpiMetric.CARTON -> "${M245Formatters.fmtDec1(v)} Ktn"
            DynamicKpiMetric.QTY_PCS -> "${M245Formatters.fmtInt(v.roundToInt())} Pcs"
            DynamicKpiMetric.OA -> "${M245Formatters.fmtInt(v.roundToInt())} OA"
            DynamicKpiMetric.QUALIFIED_OUTLETS -> "${M245Formatters.fmtInt(v.roundToInt())} Toko"
            DynamicKpiMetric.REPEAT_ORDER -> "${M245Formatters.fmtInt(v.roundToInt())} RO"
            DynamicKpiMetric.EC -> "${M245Formatters.fmtDec1(v)} EC"
            DynamicKpiMetric.UNIQUE_SKU -> "${M245Formatters.fmtInt(v.roundToInt())} SKU"
            DynamicKpiMetric.COVERAGE_DMP_PCT -> M245Formatters.pct(v)
        }
    }

    private fun jsonSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val out = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i).trim()
            if (s.isNotEmpty()) out.add(s)
        }
        return out
    }
}
