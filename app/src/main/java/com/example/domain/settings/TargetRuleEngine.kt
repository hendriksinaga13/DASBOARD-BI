package com.example.domain.settings

import com.example.data.local.OutletMasterEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import com.example.domain.AggregateBenchmarkSummary
import com.example.domain.EntityAggregateMetrics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.max
import org.json.JSONArray
import org.json.JSONObject

enum class TargetType(val key: String, val label: String) {
    UNIFIED("UNIFIED", "Target Salesman"),
    OMSET("OMSET", "Omset"),
    PRODUCTIVITY("PRODUCTIVITY", "Productivity");

    companion object {
        fun fromKey(key: String?): TargetType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: OMSET
    }
}

data class DivisionTargetEntry(
    val division: String,
    val targetOmset: Double = 0.0
)

enum class LinkedSettingCategory(val key: String, val label: String, val module: SettingModule) {
    PRODUK_FOKUS("PRODUK_FOKUS", "Produk Fokus", SettingModule.PRODUK_FOKUS),
    NPL("NPL", "NPL", SettingModule.NPL),
    MUST_HAVE("MUST_HAVE", "Must Have SKU", SettingModule.MUST_HAVE),
    PROGRAM_BERJALAN("PROGRAM_BERJALAN", "Program Berjalan", SettingModule.PROGRAM_BERJALAN),
    DYNAMIC_KPI("DYNAMIC_KPI", "KPI Dinamis", SettingModule.DYNAMIC_KPI);

    companion object {
        fun fromKey(key: String?): LinkedSettingCategory =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: PRODUK_FOKUS
    }
}

data class LinkedSettingTargetEntry(
    val category: LinkedSettingCategory,
    val ruleId: String,
    val ruleName: String,
    val targetOmset: Double = 0.0,
    val targetCarton: Double = 0.0,
    val targetOa: Double = 0.0,
    val targetEc: Double = 0.0,
    val targetRepeatOrder: Int = 0,
    val targetValue: Double = 0.0
) {
    val hasAnyTarget: Boolean
        get() = targetOmset > 0.0 ||
            targetCarton > 0.0 ||
            targetOa > 0.0 ||
            targetEc > 0.0 ||
            targetRepeatOrder > 0 ||
            targetValue > 0.0
}

/**
 * Konfigurasi murni 1 kolom dinamis pada Target Productivity.
 * Nilai aktual & pencapaian TIDAK disimpan manual — seluruhnya dihitung otomatis dari data LBP & DMP.
 */
data class ProductivityMetricEntry(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val targetValue: Double = 0.0
)

/**
 * Model Target Setting berbasis rule fleksibel (konfigurasi murni) di atas Mesin Bersama (SharedRuleEngine):
 * - UNIFIED (Modul Target Setting terpadu): Salesman + Periode, Omset per Divisi (auto-total) + Produktivitas 5-Pilar (Global, Produk Fokus, NPL, Must Have SKU, Program Berjalan)
 * - OMSET: Target Omset & Karton bertingkat Divisi -> Subrandname -> Produk
 * - PRODUCTIVITY: Kolom dinamis target produktivitas (EC, IPT, OA, HHT, VIR, MUST HAVE SKU)
 */
data class TargetRule(
    val id: String = "TGT-${UUID.randomUUID().toString().take(8).uppercase()}",
    val type: TargetType = TargetType.UNIFIED,
    val name: String = "",
    val startDate: String = todayIso(),
    val endDate: String = todayIso(),
    val salesman: String = "", // "" artinya Semua Salesman
    val divisi: Set<String> = emptySet(),
    val subbrands: Set<String> = emptySet(),
    val products: Set<String> = emptySet(),
    val targetOmset: Double = 0.0,
    val targetCarton: Double = 0.0,
    val divisionTargets: List<DivisionTargetEntry> = emptyList(),
    val productivityMetrics: List<ProductivityMetricEntry> = emptyList(),
    val linkedSettingTargets: List<LinkedSettingTargetEntry> = emptyList(),
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val effectiveTotalOmset: Double
        get() = if (divisionTargets.isNotEmpty()) {
            divisionTargets.sumOf { if (it.targetOmset.isFinite() && it.targetOmset > 0.0) it.targetOmset else 0.0 }
        } else {
            if (targetOmset.isFinite() && targetOmset > 0.0) targetOmset else 0.0
        }

    val hasAnyProductivityTarget: Boolean
        get() = productivityMetrics.any { it.targetValue > 0.0 } || linkedSettingTargets.any { it.hasAnyTarget }

    fun toScopeFilter(overrideSalesman: String? = null): SharedScopeFilter {
        val effSalesman = overrideSalesman ?: salesman
        return when (type) {
            TargetType.UNIFIED -> SharedScopeFilter(
                startDate = startDate,
                endDate = endDate,
                salesmen = if (effSalesman.isBlank()) emptySet() else setOf(effSalesman)
            )
            TargetType.OMSET -> SharedScopeFilter(
                startDate = startDate,
                endDate = endDate,
                salesmen = if (effSalesman.isBlank()) emptySet() else setOf(effSalesman),
                divisi = divisi,
                subbrands = subbrands,
                products = products
            )
            TargetType.PRODUCTIVITY -> SharedScopeFilter(
                startDate = startDate,
                endDate = endDate,
                salesmen = if (effSalesman.isBlank()) emptySet() else setOf(effSalesman)
            )
        }
    }
}

data class DivisionTargetEval(
    val division: String,
    val targetOmset: Double,
    val actualOmset: Double,
    val achievement: SharedAchievementResult
)

data class LinkedSettingTargetEval(
    val entry: LinkedSettingTargetEntry,
    val actualOmset: Double = 0.0,
    val actualCarton: Double = 0.0,
    val actualOa: Int = 0,
    val actualEc: Double = 0.0,
    val actualRepeatOrder: Int = 0,
    val actualDynamicValue: Double = 0.0,
    val omsetPct: Double? = null,
    val cartonPct: Double? = null,
    val oaPct: Double? = null,
    val ecPct: Double? = null,
    val repeatOrderPct: Double? = null,
    val dynamicPct: Double? = null,
    val overallPct: Double = 0.0,
    val band: AchievementBand = AchievementBand.BEHIND
)

data class ResolvedFocusTargets(
    val targetOmset: Double,
    val targetCarton: Double,
    val targetOa: Int,
    val targetEc: Double,
    val linkedSalesmenCount: Int,
    val isFromTargetSetting: Boolean
)

data class ResolvedNplTargets(
    val targetOa: Int,
    val targetRepeatOrder: Int,
    val targetCarton: Double,
    val targetEc: Double,
    val linkedSalesmenCount: Int,
    val isFromTargetSetting: Boolean
)

data class ProductivityMetricEval(
    val entry: ProductivityMetricEntry,
    val actualValue: Double,
    val achievement: SharedAchievementResult,
    val formulaLabel: String,
    val isPercentUnit: Boolean = false,
    val isSupportedFormula: Boolean = true
)

data class TargetRuleEvaluation(
    val rule: TargetRule,
    val matchedLines: Int,
    val hkRealized: Int,
    val targetHk: Int,
    val hkSummary: HkRangeSummary,
    val dmpCount: Int,
    val omsetAchievement: SharedAchievementResult,
    val cartonAchievement: SharedAchievementResult,
    val divisionEvals: List<DivisionTargetEval> = emptyList(),
    val productivityEvals: List<ProductivityMetricEval>,
    val linkedSettingEvals: List<LinkedSettingTargetEval> = emptyList(),
    val overallProductivityPct: Double,
    val actualEc: Double,
    val actualOa: Int,
    val actualIpt: Double,
    val actualHht: Double,
    val actualVir: Double,
    val actualMustHaveSku: Int
) {
    val primaryPct: Double
        get() = when (rule.type) {
            TargetType.UNIFIED -> when {
                rule.effectiveTotalOmset > 0.0 && rule.hasAnyProductivityTarget ->
                    (omsetAchievement.pct + overallProductivityPct) / 2.0
                rule.effectiveTotalOmset > 0.0 -> omsetAchievement.pct
                else -> overallProductivityPct
            }
            TargetType.OMSET -> if (rule.targetOmset > 0.0) omsetAchievement.pct else cartonAchievement.pct
            TargetType.PRODUCTIVITY -> overallProductivityPct
        }

    val primaryBand: AchievementBand
        get() = when {
            primaryPct >= 100.0 -> AchievementBand.ACHIEVED
            primaryPct >= 85.0 -> AchievementBand.ON_TRACK
            else -> AchievementBand.BEHIND
        }
}

data class ExecutiveSalesmanScorecard(
    val salesman: String,
    val rayon: String,
    val dmpCount: Int,
    val targetOmset: Double,
    val actualOmset: Double,
    val omsetPct: Double,
    val hasOmsetTarget: Boolean,
    val productivityMetricCount: Int,
    val productivityAvgPct: Double,
    val hasProductivityTarget: Boolean,
    val actualEc: Double,
    val actualOa: Int,
    val actualHht: Double,
    val overallScorePct: Double,
    val overallBand: AchievementBand,
    val avg5wOmset: Double = 0.0,
    val avg13wOmset: Double = 0.0,
    val avgLmOmset: Double = 0.0,
    val estimatedIncentiveRp: Double = 0.0
)

data class ExecutiveDashboardSummary(
    val activeOmsetEvals: List<TargetRuleEvaluation> = emptyList(),
    val activeProductivityEvals: List<TargetRuleEvaluation> = emptyList(),
    val activeIncentiveEvals: List<IncentiveRuleEvaluation> = emptyList(),
    val activeNplEvals: List<NplRuleEvaluation> = emptyList(),
    val activeMustHaveEvals: List<MustHaveRuleEvaluation> = emptyList(),
    val activeFocusEvals: List<FocusProductEvaluation> = emptyList(),
    val activeProgramEvals: List<PromoProgramEvaluation> = emptyList(),
    val activeDynamicKpiEvals: List<DynamicKpiEvaluation> = emptyList(),
    val weightedDynamicKpiScorePct: Double = 0.0,
    val totalDynamicKpiWeightPct: Double = 0.0,
    val totalActiveRules: Int = 0,
    val achievedRulesCount: Int = 0,
    val onTrackRulesCount: Int = 0,
    val behindRulesCount: Int = 0,
    val totalTargetOmset: Double = 0.0,
    val totalActualOmset: Double = 0.0,
    val overallOmsetPct: Double = 0.0,
    val overallProductivityPct: Double = 0.0,
    val overallExecutiveScorePct: Double = 0.0,
    val overallBand: AchievementBand = AchievementBand.BEHIND,
    val totalEstimatedIncentiveRp: Double = 0.0,
    val totalProgramEstimatedClaimRp: Double = 0.0,
    val maxHkRealized: Int = 0,
    val primaryTargetHk: Int = 24,
    val hkConfig: HkCalendarConfig = HkCalendarConfig(),
    val currentMonthHkSummary: HkRangeSummary = HkRangeSummary(),
    val benchmark: AggregateBenchmarkSummary = AggregateBenchmarkSummary(),
    val salesmanScorecards: List<ExecutiveSalesmanScorecard> = emptyList()
) {
    val totalCommercialActiveCount: Int
        get() = totalActiveRules +
            activeIncentiveEvals.size +
            activeNplEvals.size +
            activeMustHaveEvals.size +
            activeFocusEvals.size +
            activeProgramEvals.size +
            activeDynamicKpiEvals.size
}

object TargetRuleEngine {

    private const val RULE_ID_PREFIX = "TARGET::RULE::"

    val PRODUCTIVITY_PRESETS: List<String> = listOf(
        "EC",
        "IPT",
        "OA",
        "HHT",
        "VIR",
        "MUST HAVE SKU"
    )

    fun isTargetRuleEntity(entity: SettingConfigEntity): Boolean {
        return entity.moduleKey == SettingModule.TARGET.key &&
            entity.configId.startsWith(RULE_ID_PREFIX)
    }

    fun toEntity(rule: TargetRule): SettingConfigEntity {
        val periodKey = if (rule.startDate.length >= 7) rule.startDate.substring(0, 7) else "CUSTOM"
        val metricsArr = JSONArray()
        for (m in rule.productivityMetrics) {
            metricsArr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("targetValue", m.targetValue)
                }
            )
        }

        val divTargetsArr = JSONArray()
        for (d in rule.divisionTargets) {
            divTargetsArr.put(
                JSONObject().apply {
                    put("division", d.division)
                    put("targetOmset", d.targetOmset)
                }
            )
        }
        val linkedArr = JSONArray()
        for (l in rule.linkedSettingTargets) {
            linkedArr.put(
                JSONObject().apply {
                    put("category", l.category.key)
                    put("ruleId", l.ruleId)
                    put("ruleName", l.ruleName)
                    put("targetOmset", l.targetOmset)
                    put("targetCarton", l.targetCarton)
                    put("targetOa", l.targetOa)
                    put("targetEc", l.targetEc)
                    put("targetRepeatOrder", l.targetRepeatOrder)
                    put("targetValue", l.targetValue)
                }
            )
        }

        val payload = JSONObject().apply {
            put("id", rule.id)
            put("type", rule.type.key)
            put("name", rule.name)
            put("startDate", rule.startDate)
            put("endDate", rule.endDate)
            put("salesman", rule.salesman)
            put("divisi", JSONArray(rule.divisi.sorted()))
            put("subbrands", JSONArray(rule.subbrands.sorted()))
            put("products", JSONArray(rule.products.sorted()))
            put("targetOmset", rule.effectiveTotalOmset)
            put("targetCarton", rule.targetCarton)
            put("divisionTargets", divTargetsArr)
            put("productivityMetrics", metricsArr)
            put("linkedSettingTargets", linkedArr)
        }
        return SettingConfigEntity(
            configId = "$RULE_ID_PREFIX${rule.id}",
            moduleKey = SettingModule.TARGET.key,
            periodKey = periodKey,
            title = rule.name.ifBlank { "Target Tanpa Nama" },
            isActive = rule.isActive,
            startDate = rule.startDate,
            endDate = rule.endDate,
            payloadJson = payload.toString(),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun fromEntity(entity: SettingConfigEntity): TargetRule? {
        if (!isTargetRuleEntity(entity)) return null
        return try {
            val obj = JSONObject(entity.payloadJson)
            val metrics = ArrayList<ProductivityMetricEntry>()
            val mArr = obj.optJSONArray("productivityMetrics")
            if (mArr != null) {
                for (i in 0 until mArr.length()) {
                    val item = mArr.optJSONObject(i) ?: continue
                    val mName = item.optString("name").trim()
                    if (mName.isEmpty()) continue
                    metrics.add(
                        ProductivityMetricEntry(
                            id = item.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
                            name = mName,
                            targetValue = item.optDouble("targetValue", 0.0).takeIf { it.isFinite() } ?: 0.0
                        )
                    )
                }
            }
            val divTargets = ArrayList<DivisionTargetEntry>()
            val dArr = obj.optJSONArray("divisionTargets")
            if (dArr != null) {
                for (i in 0 until dArr.length()) {
                    val item = dArr.optJSONObject(i) ?: continue
                    val divName = item.optString("division").trim()
                    if (divName.isEmpty()) continue
                    divTargets.add(
                        DivisionTargetEntry(
                            division = divName,
                            targetOmset = item.optDouble("targetOmset", 0.0).takeIf { it.isFinite() } ?: 0.0
                        )
                    )
                }
            }
            val linkedTargets = ArrayList<LinkedSettingTargetEntry>()
            val lArr = obj.optJSONArray("linkedSettingTargets")
            if (lArr != null) {
                for (i in 0 until lArr.length()) {
                    val item = lArr.optJSONObject(i) ?: continue
                    val rId = item.optString("ruleId").trim()
                    val rName = item.optString("ruleName").trim()
                    if (rId.isEmpty() && rName.isEmpty()) continue
                    linkedTargets.add(
                        LinkedSettingTargetEntry(
                            category = LinkedSettingCategory.fromKey(item.optString("category")),
                            ruleId = rId,
                            ruleName = rName,
                            targetOmset = item.optDouble("targetOmset", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            targetCarton = item.optDouble("targetCarton", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            targetOa = item.optDouble("targetOa", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            targetEc = item.optDouble("targetEc", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            targetRepeatOrder = item.optInt("targetRepeatOrder", 0),
                            targetValue = item.optDouble("targetValue", 0.0).takeIf { it.isFinite() } ?: 0.0
                        )
                    )
                }
            }

            TargetRule(
                id = obj.optString("id").ifBlank { entity.configId.removePrefix(RULE_ID_PREFIX) },
                type = TargetType.fromKey(obj.optString("type", TargetType.OMSET.key)),
                name = obj.optString("name", entity.title),
                startDate = obj.optString("startDate", entity.startDate),
                endDate = obj.optString("endDate", entity.endDate),
                salesman = obj.optString("salesman", ""),
                divisi = jsonArrayToSet(obj.optJSONArray("divisi")),
                subbrands = jsonArrayToSet(obj.optJSONArray("subbrands")),
                products = jsonArrayToSet(obj.optJSONArray("products")),
                targetOmset = obj.optDouble("targetOmset", 0.0).takeIf { it.isFinite() } ?: 0.0,
                targetCarton = obj.optDouble("targetCarton", 0.0).takeIf { it.isFinite() } ?: 0.0,
                divisionTargets = divTargets,
                productivityMetrics = metrics,
                linkedSettingTargets = linkedTargets,
                isActive = entity.isActive,
                updatedAt = entity.updatedAt
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Evaluasi 100% otomatis berbasis data LBP (transactions), DMP (masterOutlets),
     * dan Mesin Kalender HK Bersama (Start Date -> End Date).
     */
    fun evaluateRule(
        rule: TargetRule,
        allTransactions: List<TransactionEntity>,
        masterOutlets: List<OutletMasterEntity>,
        hkConfig: HkCalendarConfig,
        overrideSalesman: String? = null,
        focusRules: List<FocusProductRule> = emptyList(),
        nplRules: List<NplRule> = emptyList(),
        mustHaveRules: List<MustHaveRule> = emptyList(),
        programRules: List<PromoProgramRule> = emptyList(),
        dynamicKpiRules: List<DynamicKpiRule> = emptyList()
    ): TargetRuleEvaluation {
        val effSalesman = overrideSalesman ?: rule.salesman
        val matched = SharedRuleEngine.filterTransactionsByScope(
            transactions = allTransactions,
            scope = rule.toScopeFilter(overrideSalesman = effSalesman)
        )

        var actualOmset = 0.0
        var actualCarton = 0.0
        val activeSalesmenInData = HashSet<String>()

        for (r in allTransactions) {
            val sm = r.salesman.trim()
            if (sm.isNotEmpty() && sm != "—") activeSalesmenInData.add(sm)
        }

        val omsetByDiv = HashMap<String, Double>()
        for (r in matched) {
            val rowRp = SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
            actualOmset += rowRp
            if (r.netCarton.isFinite()) actualCarton += r.netCarton
            val normDiv = SharedRuleEngine.normStr(r.divisi)
            if (normDiv.isNotEmpty()) {
                omsetByDiv[normDiv] = (omsetByDiv[normDiv] ?: 0.0) + rowRp
            }
        }

        val prodMetrics = SharedRuleEngine.computeProductivityMetrics(matched)
        val hkSummary = HkCalendarEngine.calculateRange(
            startIso = rule.startDate,
            endIso = rule.endDate,
            config = hkConfig
        )
        val dmpCount = countScopedDmpOutlets(
            masterOutlets = masterOutlets,
            salesman = effSalesman,
            activeLbpSalesmen = activeSalesmenInData
        )

        val hkReal = prodMetrics.hkRealized
        val targetHk = max(1, hkSummary.workingDays)
        val safeHk = targetHk
        val actualEc = prodMetrics.ec
        val actualOa = prodMetrics.oa
        val actualIpt = prodMetrics.ipt
        val actualHht = if (dmpCount > 0) (actualOa.toDouble() / dmpCount.toDouble()) * 100.0 else 0.0
        val actualVir = if (actualOa > 0) prodMetrics.invoiceCount.toDouble() / actualOa.toDouble() else 0.0
        val actualMustHaveSku = prodMetrics.activeSkuCount
        val actualRepeatOrder = prodMetrics.repeatOrderOutlets

        // Per-division evaluation when divisionTargets exist
        val divEvals = rule.divisionTargets
            .filter { it.division.isNotBlank() && it.targetOmset > 0.0 }
            .map { d ->
                val actDiv = matchDivisionOmset(d.division, omsetByDiv)
                val ach = SharedRuleEngine.computeAchievement(
                    target = d.targetOmset,
                    actual = actDiv,
                    hkTarget = safeHk,
                    hkRealized = hkReal
                )
                DivisionTargetEval(
                    division = d.division,
                    targetOmset = d.targetOmset,
                    actualOmset = actDiv,
                    achievement = ach
                )
            }

        val effectiveOmsetTarget = rule.effectiveTotalOmset
        val effectiveOmsetActual = if (divEvals.isNotEmpty()) {
            divEvals.sumOf { it.actualOmset }
        } else {
            actualOmset
        }

        val omsetAch = SharedRuleEngine.computeAchievement(
            target = effectiveOmsetTarget,
            actual = effectiveOmsetActual,
            hkTarget = safeHk,
            hkRealized = hkReal
        )
        val cartonAch = SharedRuleEngine.computeAchievement(
            target = rule.targetCarton,
            actual = actualCarton,
            hkTarget = safeHk,
            hkRealized = hkReal
        )

        val prodEvals = rule.productivityMetrics.map { entry ->
            val resolved = resolveAutoProductivityMetric(
                name = entry.name,
                actualEc = actualEc,
                actualIpt = actualIpt,
                actualOa = actualOa,
                actualHht = actualHht,
                actualVir = actualVir,
                actualMustHaveSku = actualMustHaveSku,
                actualRepeatOrder = actualRepeatOrder,
                actualInvoices = prodMetrics.invoiceCount,
                actualCarton = actualCarton,
                actualOmset = actualOmset,
                dmpCount = dmpCount
            )
            val ach = SharedRuleEngine.computeAchievement(
                target = entry.targetValue,
                actual = resolved.actualValue,
                hkTarget = safeHk,
                hkRealized = hkReal,
                isDailyMetric = resolved.isDailyMetric
            )
            ProductivityMetricEval(
                entry = entry,
                actualValue = resolved.actualValue,
                achievement = ach,
                formulaLabel = resolved.formulaLabel,
                isPercentUnit = resolved.isPercentUnit,
                isSupportedFormula = resolved.isSupported
            )
        }

        // Evaluate linked commercial settings targets (Produk Fokus, NPL, Must Have SKU, Program Berjalan, KPI Dinamis)
        val linkedEvals = evaluateLinkedSettingTargets(
            entries = rule.linkedSettingTargets,
            scopedTransactions = matched,
            masterOutlets = masterOutlets,
            hkConfig = hkConfig,
            overrideSalesman = effSalesman,
            focusRules = focusRules,
            nplRules = nplRules,
            mustHaveRules = mustHaveRules,
            programRules = programRules,
            dynamicKpiRules = dynamicKpiRules
        )

        val scoredPcts = ArrayList<Double>()
        prodEvals
            .filter { it.entry.targetValue > 0.0 && it.isSupportedFormula }
            .forEach { scoredPcts.add(it.achievement.pct) }
        linkedEvals
            .filter { it.entry.hasAnyTarget }
            .forEach { scoredPcts.add(it.overallPct) }

        val overallProdPct = if (scoredPcts.isNotEmpty()) scoredPcts.average() else 0.0

        return TargetRuleEvaluation(
            rule = rule,
            matchedLines = matched.size,
            hkRealized = hkReal,
            targetHk = targetHk,
            hkSummary = hkSummary,
            dmpCount = dmpCount,
            omsetAchievement = omsetAch,
            cartonAchievement = cartonAch,
            divisionEvals = divEvals,
            productivityEvals = prodEvals,
            linkedSettingEvals = linkedEvals,
            overallProductivityPct = overallProdPct,
            actualEc = actualEc,
            actualOa = actualOa,
            actualIpt = actualIpt,
            actualHht = actualHht,
            actualVir = actualVir,
            actualMustHaveSku = actualMustHaveSku
        )
    }

    private fun matchDivisionOmset(divisionLabel: String, omsetByDiv: Map<String, Double>): Double {
        val normTarget = SharedRuleEngine.normStr(divisionLabel)
        if (normTarget.isEmpty()) return 0.0
        omsetByDiv[normTarget]?.let { return it }
        // Support shorthand "Div 5" <-> "5" or "DIV 5"
        val strippedTarget = normTarget.removePrefix("DIVISI ").removePrefix("DIV ").removePrefix("DIV").trim()
        var sum = 0.0
        for ((k, v) in omsetByDiv) {
            val strippedKey = k.removePrefix("DIVISI ").removePrefix("DIV ").removePrefix("DIV").trim()
            if (k == normTarget || strippedKey == strippedTarget) {
                sum += v
            }
        }
        return sum
    }

    private fun evaluateLinkedSettingTargets(
        entries: List<LinkedSettingTargetEntry>,
        scopedTransactions: List<TransactionEntity>,
        masterOutlets: List<OutletMasterEntity>,
        hkConfig: HkCalendarConfig,
        overrideSalesman: String,
        focusRules: List<FocusProductRule>,
        nplRules: List<NplRule>,
        mustHaveRules: List<MustHaveRule>,
        programRules: List<PromoProgramRule>,
        dynamicKpiRules: List<DynamicKpiRule>
    ): List<LinkedSettingTargetEval> {
        if (entries.isEmpty()) return emptyList()
        val focusById = focusRules.associateBy { it.id }
        val nplById = nplRules.associateBy { it.id }
        val mhById = mustHaveRules.associateBy { it.id }
        val progById = programRules.associateBy { it.id }
        val dynById = dynamicKpiRules.associateBy { it.id }

        return entries.filter { it.hasAnyTarget }.map { entry ->
            if (entry.category == LinkedSettingCategory.DYNAMIC_KPI) {
                val dRule = dynById[entry.ruleId]
                val targetVal = resolveEntryDynamicTargetValue(entry, dRule?.primaryMetric)
                if (dRule != null) {
                    val eval = DynamicKpiRuleEngine.evaluateRule(
                        rule = dRule,
                        allTransactions = scopedTransactions,
                        masterOutlets = masterOutlets,
                        catalog = SharedCatalog(),
                        hkConfig = hkConfig,
                        activeTargetRules = emptyList(),
                        overrideSalesman = overrideSalesman
                    )
                    val dynPct = if (targetVal > 0.0) (eval.actualValue / targetVal) * 100.0 else null
                    val pctVal = dynPct ?: 0.0
                    val band = when {
                        pctVal >= 100.0 -> AchievementBand.ACHIEVED
                        pctVal >= 85.0 -> AchievementBand.ON_TRACK
                        else -> AchievementBand.BEHIND
                    }
                    return@map LinkedSettingTargetEval(
                        entry = entry,
                        actualOmset = eval.actualOmset,
                        actualCarton = eval.actualCarton,
                        actualOa = eval.actualOa,
                        actualEc = eval.actualEc,
                        actualRepeatOrder = eval.actualRepeatOrder,
                        actualDynamicValue = eval.actualValue,
                        dynamicPct = dynPct,
                        overallPct = pctVal,
                        band = band
                    )
                } else {
                    return@map LinkedSettingTargetEval(entry = entry)
                }
            }

            val matchedRows: List<TransactionEntity> = when (entry.category) {
                LinkedSettingCategory.PRODUK_FOKUS -> {
                    val fRule = focusById[entry.ruleId]
                    if (fRule != null) {
                        SharedRuleEngine.filterTransactionsByScope(
                            transactions = scopedTransactions,
                            scope = SharedScopeFilter(
                                divisi = fRule.divisi,
                                subbrands = fRule.subbrands,
                                products = fRule.products
                            )
                        )
                    } else emptyList()
                }
                LinkedSettingCategory.NPL -> {
                    val nRule = nplById[entry.ruleId]
                    if (nRule != null) {
                        SharedRuleEngine.filterTransactionsByScope(
                            transactions = scopedTransactions,
                            scope = SharedScopeFilter(
                                divisi = nRule.divisi,
                                subbrands = nRule.subbrands,
                                products = nRule.products
                            )
                        )
                    } else emptyList()
                }
                LinkedSettingCategory.MUST_HAVE -> {
                    val mRule = mhById[entry.ruleId]
                    if (mRule != null) {
                        val allProds = mRule.slots.flatMap { it.products }.toSet()
                        val allSubs = mRule.slots.flatMap { it.subbrands }.toSet()
                        SharedRuleEngine.filterTransactionsByScope(
                            transactions = scopedTransactions,
                            scope = SharedScopeFilter(
                                channels = mRule.channels,
                                outletTypes = mRule.outletTypes,
                                subbrands = allSubs,
                                products = allProds
                            )
                        )
                    } else emptyList()
                }
                LinkedSettingCategory.PROGRAM_BERJALAN -> {
                    val pRule = progById[entry.ruleId]
                    if (pRule != null) {
                        SharedRuleEngine.filterTransactionsByScope(
                            transactions = scopedTransactions,
                            scope = SharedScopeFilter(
                                divisi = pRule.divisi,
                                subbrands = pRule.subbrands,
                                products = pRule.products,
                                channels = pRule.channels,
                                outletTypes = pRule.outletTypes
                            )
                        )
                    } else emptyList()
                }
                LinkedSettingCategory.DYNAMIC_KPI -> emptyList()
            }

            var actOmset = 0.0
            var actCarton = 0.0
            for (r in matchedRows) {
                actOmset += SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
                if (r.netCarton.isFinite()) actCarton += r.netCarton
            }
            val prod = SharedRuleEngine.computeProductivityMetrics(matchedRows)
            val nplMinCtn = if (entry.category == LinkedSettingCategory.NPL) {
                nplById[entry.ruleId]?.minCartonPerOutlet ?: 0.0
            } else {
                0.0
            }
            val (actualOa, actualRo) = if (entry.category == LinkedSettingCategory.NPL && nplMinCtn > 0.0) {
                val outletCtn = HashMap<String, Double>()
                val outletInv = HashMap<String, HashSet<String>>()
                for (r in matchedRows) {
                    if (r.tt != "F") continue
                    val ok = r.outletKey.trim()
                    if (ok.isEmpty()) continue
                    val c = if (r.netCarton.isFinite()) kotlin.math.abs(r.netCarton) else 0.0
                    outletCtn[ok] = (outletCtn[ok] ?: 0.0) + c
                    val inv = r.invoice.trim()
                    if (inv.isNotEmpty()) outletInv.getOrPut(ok) { HashSet() }.add(inv)
                }
                val qualified = outletCtn.entries.filter { it.value >= nplMinCtn }.map { it.key }.toSet()
                qualified.size to qualified.count { (outletInv[it]?.size ?: 0) >= 2 }
            } else {
                prod.oa to prod.repeatOrderOutlets
            }
            val omsetPct = if (entry.targetOmset > 0.0) (actOmset / entry.targetOmset) * 100.0 else null
            val cartonPct = if (entry.targetCarton > 0.0) (actCarton / entry.targetCarton) * 100.0 else null
            val oaPct = if (entry.targetOa > 0.0) (actualOa.toDouble() / entry.targetOa) * 100.0 else null
            val ecPct = if (entry.targetEc > 0.0) (prod.ec / entry.targetEc) * 100.0 else null
            val roPct = if (entry.targetRepeatOrder > 0) {
                (actualRo.toDouble() / entry.targetRepeatOrder.toDouble()) * 100.0
            } else {
                null
            }
            val pcts = listOfNotNull(omsetPct, cartonPct, oaPct, ecPct, roPct)
            val avgPct = if (pcts.isNotEmpty()) pcts.average() else 0.0
            val band = when {
                avgPct >= 100.0 -> AchievementBand.ACHIEVED
                avgPct >= 85.0 -> AchievementBand.ON_TRACK
                else -> AchievementBand.BEHIND
            }
            LinkedSettingTargetEval(
                entry = entry,
                actualOmset = actOmset,
                actualCarton = actCarton,
                actualOa = actualOa,
                actualEc = prod.ec,
                actualRepeatOrder = actualRo,
                omsetPct = omsetPct,
                cartonPct = cartonPct,
                oaPct = oaPct,
                ecPct = ecPct,
                repeatOrderPct = roPct,
                overallPct = avgPct,
                band = band
            )
        }
    }

    private fun resolveEntryDynamicTargetValue(
        entry: LinkedSettingTargetEntry,
        metric: DynamicKpiMetric?
    ): Double {
        if (entry.targetValue > 0.0) return entry.targetValue
        return when (metric) {
            DynamicKpiMetric.OMSET_RP -> entry.targetOmset
            DynamicKpiMetric.CARTON -> entry.targetCarton
            DynamicKpiMetric.OA, DynamicKpiMetric.QUALIFIED_OUTLETS -> entry.targetOa
            DynamicKpiMetric.EC -> entry.targetEc
            DynamicKpiMetric.REPEAT_ORDER -> entry.targetRepeatOrder.toDouble()
            else -> maxOf(entry.targetValue, entry.targetOmset, entry.targetCarton, entry.targetOa, entry.targetEc, entry.targetRepeatOrder.toDouble())
        }
    }

    /**
     * Single Source of Truth for Dynamic KPI targets:
     * Aggregates per-salesman sub-targets from active Target Setting rules without ever inflating Total Division Omset.
     */
    fun resolveEffectiveDynamicKpiTarget(
        rule: DynamicKpiRule,
        activeTargetRules: List<TargetRule>,
        overrideSalesman: String? = null
    ): ResolvedDynamicKpiTarget {
        val effSalesman = overrideSalesman ?: rule.salesman
        val smNorm = SharedRuleEngine.normStr(effSalesman)
        val filteredTargetRules = activeTargetRules.filter { tr ->
            if (!tr.isActive) return@filter false
            if (smNorm.isNotEmpty()) {
                val trSm = SharedRuleEngine.normStr(tr.salesman)
                trSm == smNorm || trSm.isEmpty()
            } else {
                true
            }
        }
        val specificMatched = if (smNorm.isNotEmpty()) {
            filteredTargetRules.filter { SharedRuleEngine.normStr(it.salesman) == smNorm }
                .ifEmpty { filteredTargetRules }
        } else {
            filteredTargetRules
        }

        val linked = specificMatched.flatMap { tr ->
            tr.linkedSettingTargets
                .filter {
                    it.category == LinkedSettingCategory.DYNAMIC_KPI &&
                        it.ruleId == rule.id &&
                        it.hasAnyTarget
                }
                .map { tr.salesman to resolveEntryDynamicTargetValue(it, rule.primaryMetric) }
                .filter { it.second > 0.0 }
        }
        if (linked.isEmpty()) {
            return ResolvedDynamicKpiTarget(
                targetValue = 0.0,
                linkedSalesmenCount = 0,
                isFromTargetSetting = false
            )
        }
        val salesmenCount = linked.map { it.first.ifBlank { "GLOBAL" } }.distinct().size
        val aggregatedTarget = when (rule.primaryMetric) {
            DynamicKpiMetric.COVERAGE_DMP_PCT, DynamicKpiMetric.EC -> linked.map { it.second }.average()
            else -> linked.sumOf { it.second }
        }
        return ResolvedDynamicKpiTarget(
            targetValue = aggregatedTarget,
            linkedSalesmenCount = salesmenCount,
            isFromTargetSetting = true
        )
    }

    /**
     * Single Source of Truth for Produk Fokus targets:
     * Aggregates per-salesman sub-targets from active Target Setting rules.
     * Falls back to legacy rule.target* ONLY if no linked Target Setting entry exists (never sums both).
     */
    fun resolveEffectiveFocusTargets(
        rule: FocusProductRule,
        activeTargetRules: List<TargetRule>
    ): ResolvedFocusTargets {
        val linked = activeTargetRules
            .filter { it.isActive }
            .flatMap { tr ->
                tr.linkedSettingTargets
                    .filter {
                        it.category == LinkedSettingCategory.PRODUK_FOKUS &&
                            it.ruleId == rule.id &&
                            it.hasAnyTarget
                    }
                    .map { tr.salesman to it }
            }
        if (linked.isNotEmpty()) {
            val salesmenCount = linked.map { it.first.ifBlank { "GLOBAL" } }.distinct().size
            return ResolvedFocusTargets(
                targetOmset = linked.sumOf { it.second.targetOmset.coerceAtLeast(0.0) },
                targetCarton = linked.sumOf { it.second.targetCarton.coerceAtLeast(0.0) },
                targetOa = linked.sumOf { it.second.targetOa.coerceAtLeast(0.0) }.toInt(),
                targetEc = linked.sumOf { it.second.targetEc.coerceAtLeast(0.0) },
                linkedSalesmenCount = salesmenCount,
                isFromTargetSetting = true
            )
        }
        return ResolvedFocusTargets(
            targetOmset = rule.targetOmset,
            targetCarton = rule.targetCarton,
            targetOa = rule.targetOa,
            targetEc = 0.0,
            linkedSalesmenCount = 0,
            isFromTargetSetting = false
        )
    }

    /**
     * Single Source of Truth for NPL targets:
     * Aggregates per-salesman sub-targets from active Target Setting rules.
     * Falls back to legacy rule.target* ONLY if no linked Target Setting entry exists (never sums both).
     */
    fun resolveEffectiveNplTargets(
        rule: NplRule,
        activeTargetRules: List<TargetRule>
    ): ResolvedNplTargets {
        val linked = activeTargetRules
            .filter { it.isActive }
            .flatMap { tr ->
                tr.linkedSettingTargets
                    .filter {
                        it.category == LinkedSettingCategory.NPL &&
                            it.ruleId == rule.id &&
                            it.hasAnyTarget
                    }
                    .map { tr.salesman to it }
            }
        if (linked.isNotEmpty()) {
            val salesmenCount = linked.map { it.first.ifBlank { "GLOBAL" } }.distinct().size
            return ResolvedNplTargets(
                targetOa = linked.sumOf { it.second.targetOa.coerceAtLeast(0.0) }.toInt(),
                targetRepeatOrder = linked.sumOf { it.second.targetRepeatOrder.coerceAtLeast(0) },
                targetCarton = linked.sumOf { it.second.targetCarton.coerceAtLeast(0.0) },
                targetEc = linked.sumOf { it.second.targetEc.coerceAtLeast(0.0) },
                linkedSalesmenCount = salesmenCount,
                isFromTargetSetting = true
            )
        }
        return ResolvedNplTargets(
            targetOa = rule.targetOa,
            targetRepeatOrder = rule.targetRepeatOrder,
            targetCarton = rule.targetCarton,
            targetEc = 0.0,
            linkedSalesmenCount = 0,
            isFromTargetSetting = false
        )
    }

    /**
     * Membangun ringkasan Dashboard Executive + Scorecard per Salesman secara otomatis dari seluruh target aktif.
     */
    fun buildExecutiveSummary(
        evaluations: List<TargetRuleEvaluation>,
        allTransactions: List<TransactionEntity>,
        masterOutlets: List<OutletMasterEntity>,
        catalog: SharedCatalog,
        hkConfig: HkCalendarConfig,
        currentMonthHkSummary: HkRangeSummary = HkRangeSummary(),
        benchmark: AggregateBenchmarkSummary = AggregateBenchmarkSummary(),
        salesmanAggregates: Map<String, EntityAggregateMetrics> = emptyMap(),
        incentiveEvals: List<IncentiveRuleEvaluation> = emptyList(),
        nplEvals: List<NplRuleEvaluation> = emptyList(),
        mustHaveEvals: List<MustHaveRuleEvaluation> = emptyList(),
        focusEvals: List<FocusProductEvaluation> = emptyList(),
        programEvals: List<PromoProgramEvaluation> = emptyList(),
        dynamicKpiEvals: List<DynamicKpiEvaluation> = emptyList()
    ): ExecutiveDashboardSummary {
        val activeEvals = evaluations.filter { it.rule.isActive }
        val activeOmset = activeEvals.filter {
            it.rule.type == TargetType.OMSET ||
                (it.rule.type == TargetType.UNIFIED && it.rule.effectiveTotalOmset > 0.0)
        }
        val activeProd = activeEvals.filter {
            it.rule.type == TargetType.PRODUCTIVITY ||
                (it.rule.type == TargetType.UNIFIED && it.rule.hasAnyProductivityTarget)
        }
        val activeIncentives = incentiveEvals.filter { it.rule.isActive }
        val activeNpl = nplEvals.filter { it.rule.isActive }
        val activeMustHave = mustHaveEvals.filter { it.rule.isActive }
        val activeFocus = focusEvals.filter { it.rule.isActive }
        val activePrograms = programEvals.filter { it.rule.isActive }
        val activeDynamicKpis = dynamicKpiEvals
            .filter { it.rule.isActive && it.rule.showInExecutive }
            .sortedWith(compareBy<DynamicKpiEvaluation> { it.rule.sortOrder }.thenByDescending { it.rule.updatedAt })
        val weightedDynamicList = activeDynamicKpis.filter { it.rule.weightPct > 0.0 }
        val totalDynamicWeight = weightedDynamicList.sumOf { it.rule.weightPct }
        val weightedDynamicScore = if (totalDynamicWeight > 0.0) {
            weightedDynamicList.sumOf { it.overallPct * it.rule.weightPct } / totalDynamicWeight
        } else if (activeDynamicKpis.isNotEmpty()) {
            activeDynamicKpis.map { it.overallPct }.average()
        } else {
            0.0
        }

        val incentiveBySalesman = HashMap<String, Double>()
        for (inc in activeIncentives) {
            for (p in inc.salesmanPayouts) {
                incentiveBySalesman[p.salesman] = (incentiveBySalesman[p.salesman] ?: 0.0) + p.totalIncentiveRp
            }
        }

        val totalTargetOmset = activeOmset.sumOf { it.rule.effectiveTotalOmset }
        val totalActualOmset = activeOmset.sumOf { it.omsetAchievement.actual }
        val overallOmsetPct = if (totalTargetOmset > 0.0) {
            (totalActualOmset / totalTargetOmset) * 100.0
        } else {
            0.0
        }

        val overallProdPct = if (activeProd.isNotEmpty()) {
            activeProd.map { it.overallProductivityPct }.average()
        } else {
            0.0
        }

        val overallScore = when {
            activeOmset.isNotEmpty() && activeProd.isNotEmpty() && totalTargetOmset > 0.0 ->
                (overallOmsetPct + overallProdPct) / 2.0
            totalTargetOmset > 0.0 -> overallOmsetPct
            activeProd.isNotEmpty() -> overallProdPct
            else -> 0.0
        }

        val achievedCount = activeEvals.count { it.primaryBand == AchievementBand.ACHIEVED }
        val onTrackCount = activeEvals.count { it.primaryBand == AchievementBand.ON_TRACK }
        val behindCount = activeEvals.count { it.primaryBand == AchievementBand.BEHIND }
        val maxHkRealized = activeEvals.maxOfOrNull { it.hkRealized } ?: 0

        val overallBand = when {
            overallScore >= 100.0 -> AchievementBand.ACHIEVED
            overallScore >= 85.0 -> AchievementBand.ON_TRACK
            else -> AchievementBand.BEHIND
        }

        // Build per-salesman scorecard automatically
        val catalogByName = catalog.salesmen.associateBy { it.name }
        val candidateSalesmen = LinkedHashSet<String>()
        activeEvals.forEach { ev ->
            if (ev.rule.salesman.isNotBlank()) {
                candidateSalesmen.add(ev.rule.salesman)
            }
        }
        val hasGlobalRule = activeEvals.any { it.rule.salesman.isBlank() }
        if (hasGlobalRule || candidateSalesmen.isEmpty()) {
            catalog.salesmen.forEach { candidateSalesmen.add(it.name) }
        }

        val globalProdRules = activeProd.filter { it.rule.salesman.isBlank() }.map { it.rule }
        val globalOmsetRules = activeOmset.filter { it.rule.salesman.isBlank() }.map { it.rule }

        val scorecards = candidateSalesmen.map { sm ->
            val directOmset = activeOmset.filter { it.rule.salesman == sm }
            val directProd = activeProd.filter { it.rule.salesman == sm }

            val smTargetOmset = directOmset.sumOf { it.rule.effectiveTotalOmset }
            val smActualOmset = when {
                directOmset.isNotEmpty() -> directOmset.sumOf { it.omsetAchievement.actual }
                globalOmsetRules.isNotEmpty() -> globalOmsetRules.sumOf { rule ->
                    evaluateRule(rule, allTransactions, masterOutlets, hkConfig, overrideSalesman = sm).omsetAchievement.actual
                }
                else -> allTransactions
                    .asSequence()
                    .filter { it.salesman == sm }
                    .sumOf { SharedRuleEngine.extractRowMetric(it, SharedMetricUnit.RP) }
            }
            val hasOmsetTarget = smTargetOmset > 0.0
            val smOmsetPct = if (hasOmsetTarget) (smActualOmset / smTargetOmset) * 100.0 else 0.0

            val smProdEvals = ArrayList<TargetRuleEvaluation>()
            smProdEvals.addAll(directProd)
            for (gRule in globalProdRules) {
                smProdEvals.add(
                    evaluateRule(gRule, allTransactions, masterOutlets, hkConfig, overrideSalesman = sm)
                )
            }

            val hasProdTarget = smProdEvals.isNotEmpty()
            val smProdPct = if (hasProdTarget) smProdEvals.map { it.overallProductivityPct }.average() else 0.0
            val smProdMetrics = smProdEvals.sumOf { it.productivityEvals.size }

            val latestRefEval = smProdEvals.firstOrNull() ?: directOmset.firstOrNull()
            val refEc = latestRefEval?.actualEc ?: 0.0
            val refOa = latestRefEval?.actualOa ?: 0
            val refHht = latestRefEval?.actualHht ?: 0.0

            val smOverall = when {
                hasOmsetTarget && hasProdTarget -> (smOmsetPct + smProdPct) / 2.0
                hasOmsetTarget -> smOmsetPct
                hasProdTarget -> smProdPct
                else -> 0.0
            }
            val smBand = when {
                smOverall >= 100.0 -> AchievementBand.ACHIEVED
                smOverall >= 85.0 -> AchievementBand.ON_TRACK
                else -> AchievementBand.BEHIND
            }
            val meta = catalogByName[sm]
            val smAgg = salesmanAggregates[sm]
            ExecutiveSalesmanScorecard(
                salesman = sm,
                rayon = meta?.rayon ?: "—",
                dmpCount = meta?.dmpCount ?: 0,
                targetOmset = smTargetOmset,
                actualOmset = smActualOmset,
                omsetPct = smOmsetPct,
                hasOmsetTarget = hasOmsetTarget,
                productivityMetricCount = smProdMetrics,
                productivityAvgPct = smProdPct,
                hasProductivityTarget = hasProdTarget,
                actualEc = refEc,
                actualOa = refOa,
                actualHht = refHht,
                overallScorePct = smOverall,
                overallBand = smBand,
                avg5wOmset = smAgg?.avg5wOmset ?: 0.0,
                avg13wOmset = smAgg?.avg13wOmset ?: 0.0,
                avgLmOmset = smAgg?.avgLmOmset ?: 0.0,
                estimatedIncentiveRp = incentiveBySalesman[sm] ?: 0.0
            )
        }.sortedWith(
            compareByDescending<ExecutiveSalesmanScorecard> { it.hasOmsetTarget || it.hasProductivityTarget || it.estimatedIncentiveRp > 0.0 }
                .thenByDescending { it.overallScorePct }
                .thenByDescending { it.actualOmset }
        )

        val primaryTargetHk = activeEvals.maxOfOrNull { it.targetHk }
            ?: max(1, currentMonthHkSummary.workingDays)

        return ExecutiveDashboardSummary(
            activeOmsetEvals = activeOmset,
            activeProductivityEvals = activeProd,
            activeIncentiveEvals = activeIncentives,
            activeNplEvals = activeNpl,
            activeMustHaveEvals = activeMustHave,
            activeFocusEvals = activeFocus,
            activeProgramEvals = activePrograms,
            activeDynamicKpiEvals = activeDynamicKpis,
            weightedDynamicKpiScorePct = weightedDynamicScore,
            totalDynamicKpiWeightPct = totalDynamicWeight,
            totalActiveRules = activeEvals.size,
            achievedRulesCount = achievedCount,
            onTrackRulesCount = onTrackCount,
            behindRulesCount = behindCount,
            totalTargetOmset = totalTargetOmset,
            totalActualOmset = totalActualOmset,
            overallOmsetPct = overallOmsetPct,
            overallProductivityPct = overallProdPct,
            overallExecutiveScorePct = overallScore,
            overallBand = overallBand,
            totalEstimatedIncentiveRp = activeIncentives.sumOf { it.totalPayoutRp },
            totalProgramEstimatedClaimRp = activePrograms.sumOf { it.totalEstimatedClaimRp },
            maxHkRealized = maxHkRealized,
            primaryTargetHk = primaryTargetHk,
            hkConfig = hkConfig,
            currentMonthHkSummary = currentMonthHkSummary,
            benchmark = benchmark,
            salesmanScorecards = scorecards
        )
    }

    private fun countScopedDmpOutlets(
        masterOutlets: List<OutletMasterEntity>,
        salesman: String,
        activeLbpSalesmen: Set<String>
    ): Int {
        val seen = HashSet<String>()
        for (o in masterOutlets) {
            val key = o.outletNo.trim().ifEmpty { o.outlet.trim() }
            if (key.isEmpty()) continue
            val sm = o.salesman.trim()
            val matchesSalesman = if (salesman.isNotBlank()) {
                sm.equals(salesman, ignoreCase = true)
            } else {
                activeLbpSalesmen.isEmpty() || activeLbpSalesmen.contains(sm)
            }
            if (matchesSalesman) seen.add(key)
        }
        return seen.size
    }

    private data class ResolvedMetric(
        val actualValue: Double,
        val formulaLabel: String,
        val isDailyMetric: Boolean = false,
        val isPercentUnit: Boolean = false,
        val isSupported: Boolean = true
    )

    private fun resolveAutoProductivityMetric(
        name: String,
        actualEc: Double,
        actualIpt: Double,
        actualOa: Int,
        actualHht: Double,
        actualVir: Double,
        actualMustHaveSku: Int,
        actualRepeatOrder: Int,
        actualInvoices: Int,
        actualCarton: Double,
        actualOmset: Double,
        dmpCount: Int
    ): ResolvedMetric {
        return when (name.trim().uppercase(Locale.US)) {
            "EC", "EFEKTIF CALL", "EFFECTIVE CALL" -> ResolvedMetric(
                actualValue = actualEc,
                formulaLabel = "Outlet/HK (LBP)",
                isDailyMetric = true
            )
            "IPT", "ITEM PER TRX", "ITEM/TRX", "SKU/FAKTUR" -> ResolvedMetric(
                actualValue = actualIpt,
                formulaLabel = "SKU Unik/Faktur (LBP)",
                isDailyMetric = true
            )
            "OA", "OUTLET AKTIF", "OUTLET ACTIVE" -> ResolvedMetric(
                actualValue = actualOa.toDouble(),
                formulaLabel = "Outlet Aktif (LBP)"
            )
            "HHT", "HIT RATE", "COVERAGE", "COV" -> ResolvedMetric(
                actualValue = actualHht,
                formulaLabel = if (dmpCount > 0) "OA ÷ $dmpCount DMP" else "Butuh data DMP",
                isPercentUnit = true
            )
            "VIR", "VISIT RATIO", "FREKUENSI", "FREQ" -> ResolvedMetric(
                actualValue = actualVir,
                formulaLabel = "Faktur ÷ OA (LBP)",
                isDailyMetric = true
            )
            "MUST HAVE SKU", "MUST HAVE", "MHSKU", "SKU", "SKU AKTIF" -> ResolvedMetric(
                actualValue = actualMustHaveSku.toDouble(),
                formulaLabel = "SKU Aktif Terjual (LBP)"
            )
            "RO", "REPEAT ORDER" -> ResolvedMetric(
                actualValue = actualRepeatOrder.toDouble(),
                formulaLabel = "Outlet Repeat ≥2x (LBP)"
            )
            "FAKTUR", "INVOICE", "TRX", "CALL" -> ResolvedMetric(
                actualValue = actualInvoices.toDouble(),
                formulaLabel = "Total Faktur (LBP)"
            )
            "KARTON", "CTN", "KTN" -> ResolvedMetric(
                actualValue = actualCarton,
                formulaLabel = "Net Karton (LBP)"
            )
            "OMSET", "SALES" -> ResolvedMetric(
                actualValue = actualOmset,
                formulaLabel = "Net Omset (LBP)"
            )
            else -> ResolvedMetric(
                actualValue = 0.0,
                formulaLabel = "Rumus otomatis belum terpetakan",
                isSupported = false
            )
        }
    }

    private fun jsonArrayToSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val set = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            val v = arr.optString(i).trim()
            if (v.isNotEmpty()) set.add(v)
        }
        return set
    }
}

fun todayIso(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getDefault()
    }
    return sdf.format(Date())
}
