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
    OMSET("OMSET", "Omset"),
    PRODUCTIVITY("PRODUCTIVITY", "Productivity");

    companion object {
        fun fromKey(key: String?): TargetType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: OMSET
    }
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
 * - OMSET: Nama Target, Start/End Date, Salesman dropdown, Divisi -> Subrandname -> Produk, Target Omset & Karton
 * - PRODUCTIVITY: Nama Target, Start/End Date, Salesman dropdown, + kolom dinamis target (EC, IPT, OA, HHT, VIR, MUST HAVE SKU, dll)
 */
data class TargetRule(
    val id: String = "TGT-${UUID.randomUUID().toString().take(8).uppercase()}",
    val type: TargetType = TargetType.OMSET,
    val name: String = "",
    val startDate: String = todayIso(),
    val endDate: String = todayIso(),
    val salesman: String = "", // "" artinya Semua Salesman
    val divisi: Set<String> = emptySet(),
    val subbrands: Set<String> = emptySet(),
    val products: Set<String> = emptySet(),
    val targetOmset: Double = 0.0,
    val targetCarton: Double = 0.0,
    val productivityMetrics: List<ProductivityMetricEntry> = emptyList(),
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toScopeFilter(overrideSalesman: String? = null): SharedScopeFilter {
        val effSalesman = overrideSalesman ?: salesman
        return when (type) {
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
    val productivityEvals: List<ProductivityMetricEval>,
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
    val activeFocusEvals: List<FocusProductEvaluation> = emptyList(),
    val activeProgramEvals: List<PromoProgramEvaluation> = emptyList(),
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
            activeFocusEvals.size +
            activeProgramEvals.size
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
            put("targetOmset", rule.targetOmset)
            put("targetCarton", rule.targetCarton)
            put("productivityMetrics", metricsArr)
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
                productivityMetrics = metrics,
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
        overrideSalesman: String? = null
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

        for (r in matched) {
            actualOmset += SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
            if (r.netCarton.isFinite()) actualCarton += r.netCarton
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

        val omsetAch = SharedRuleEngine.computeAchievement(
            target = rule.targetOmset,
            actual = actualOmset,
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

        val scoredMetrics = prodEvals.filter { it.entry.targetValue > 0.0 && it.isSupportedFormula }
        val overallProdPct = if (scoredMetrics.isNotEmpty()) {
            scoredMetrics.map { it.achievement.pct }.average()
        } else {
            0.0
        }

        return TargetRuleEvaluation(
            rule = rule,
            matchedLines = matched.size,
            hkRealized = hkReal,
            targetHk = targetHk,
            hkSummary = hkSummary,
            dmpCount = dmpCount,
            omsetAchievement = omsetAch,
            cartonAchievement = cartonAch,
            productivityEvals = prodEvals,
            overallProductivityPct = overallProdPct,
            actualEc = actualEc,
            actualOa = actualOa,
            actualIpt = actualIpt,
            actualHht = actualHht,
            actualVir = actualVir,
            actualMustHaveSku = actualMustHaveSku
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
        focusEvals: List<FocusProductEvaluation> = emptyList(),
        programEvals: List<PromoProgramEvaluation> = emptyList()
    ): ExecutiveDashboardSummary {
        val activeEvals = evaluations.filter { it.rule.isActive }
        val activeOmset = activeEvals.filter { it.rule.type == TargetType.OMSET }
        val activeProd = activeEvals.filter { it.rule.type == TargetType.PRODUCTIVITY }
        val activeIncentives = incentiveEvals.filter { it.rule.isActive }
        val activeNpl = nplEvals.filter { it.rule.isActive }
        val activeFocus = focusEvals.filter { it.rule.isActive }
        val activePrograms = programEvals.filter { it.rule.isActive }

        val incentiveBySalesman = HashMap<String, Double>()
        for (inc in activeIncentives) {
            for (p in inc.salesmanPayouts) {
                incentiveBySalesman[p.salesman] = (incentiveBySalesman[p.salesman] ?: 0.0) + p.totalIncentiveRp
            }
        }

        val totalTargetOmset = activeOmset.sumOf { it.rule.targetOmset }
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

            val smTargetOmset = directOmset.sumOf { it.rule.targetOmset }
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
            activeFocusEvals = activeFocus,
            activeProgramEvals = activePrograms,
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
