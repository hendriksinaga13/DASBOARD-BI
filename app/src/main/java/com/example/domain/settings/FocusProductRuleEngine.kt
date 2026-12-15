package com.example.domain.settings

import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import java.util.UUID
import kotlin.math.max
import org.json.JSONArray
import org.json.JSONObject

/**
 * Konfigurasi murni Produk Fokus:
 * Fleksibel mendukung Target Omset (Rp), Target Karton, dan Target Cakupan OA sekaligus.
 */
data class FocusProductRule(
    val id: String = "FKS-${UUID.randomUUID().toString().take(8).uppercase()}",
    val name: String = "",
    val startDate: String = todayIso(),
    val endDate: String = todayIso(),
    val salesman: String = "", // "" = Semua Salesman
    val divisi: Set<String> = emptySet(),
    val subbrands: Set<String> = emptySet(),
    val products: Set<String> = emptySet(),
    val targetOmset: Double = 0.0,
    val targetCarton: Double = 0.0,
    val targetOa: Int = 0,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

data class FocusProductEvaluation(
    val rule: FocusProductRule,
    val hkRealized: Int,
    val targetHk: Int,
    val matchedLines: Int,
    val totalScopeOmset: Double,
    val contributionSharePct: Double,
    val omsetAchievement: SharedAchievementResult,
    val cartonAchievement: SharedAchievementResult,
    val oaAchievement: SharedAchievementResult,
    val overallPct: Double,
    val overallBand: AchievementBand
)

object FocusProductRuleEngine {

    private const val RULE_ID_PREFIX = "PRODUK_FOKUS::RULE::"

    fun isFocusRuleEntity(entity: SettingConfigEntity): Boolean {
        return entity.moduleKey == SettingModule.PRODUK_FOKUS.key &&
            entity.configId.startsWith(RULE_ID_PREFIX)
    }

    fun toEntity(rule: FocusProductRule): SettingConfigEntity {
        val periodKey = if (rule.startDate.length >= 7) rule.startDate.substring(0, 7) else "CUSTOM"
        val payload = JSONObject().apply {
            put("id", rule.id)
            put("name", rule.name)
            put("startDate", rule.startDate)
            put("endDate", rule.endDate)
            put("salesman", rule.salesman)
            put("divisi", JSONArray(rule.divisi.sorted()))
            put("subbrands", JSONArray(rule.subbrands.sorted()))
            put("products", JSONArray(rule.products.sorted()))
            put("targetOmset", rule.targetOmset)
            put("targetCarton", rule.targetCarton)
            put("targetOa", rule.targetOa)
        }
        return SettingConfigEntity(
            configId = "$RULE_ID_PREFIX${rule.id}",
            moduleKey = SettingModule.PRODUK_FOKUS.key,
            periodKey = periodKey,
            title = rule.name.ifBlank { "Produk Fokus" },
            isActive = rule.isActive,
            startDate = rule.startDate,
            endDate = rule.endDate,
            payloadJson = payload.toString(),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun fromEntity(entity: SettingConfigEntity): FocusProductRule? {
        if (!isFocusRuleEntity(entity)) return null
        return try {
            val obj = JSONObject(entity.payloadJson)
            FocusProductRule(
                id = obj.optString("id").ifBlank { entity.configId.removePrefix(RULE_ID_PREFIX) },
                name = obj.optString("name", entity.title),
                startDate = obj.optString("startDate", entity.startDate),
                endDate = obj.optString("endDate", entity.endDate),
                salesman = obj.optString("salesman", ""),
                divisi = jsonSet(obj.optJSONArray("divisi")),
                subbrands = jsonSet(obj.optJSONArray("subbrands")),
                products = jsonSet(obj.optJSONArray("products")),
                targetOmset = obj.optDouble("targetOmset", 0.0).takeIf { it.isFinite() } ?: 0.0,
                targetCarton = obj.optDouble("targetCarton", 0.0).takeIf { it.isFinite() } ?: 0.0,
                targetOa = obj.optInt("targetOa", 0),
                isActive = entity.isActive,
                updatedAt = entity.updatedAt
            )
        } catch (_: Exception) {
            null
        }
    }

    fun evaluateRule(
        rule: FocusProductRule,
        allTransactions: List<TransactionEntity>,
        hkConfig: HkCalendarConfig,
        activeTargetRules: List<TargetRule> = emptyList()
    ): FocusProductEvaluation {
        val hkSummary = HkCalendarEngine.calculateRange(rule.startDate, rule.endDate, hkConfig)
        val targetHk = max(1, hkSummary.workingDays)

        val resolvedTargets = TargetRuleEngine.resolveEffectiveFocusTargets(rule, activeTargetRules)
        val effectiveRule = if (resolvedTargets.isFromTargetSetting) {
            rule.copy(
                targetOmset = resolvedTargets.targetOmset,
                targetCarton = resolvedTargets.targetCarton,
                targetOa = resolvedTargets.targetOa
            )
        } else {
            rule
        }

        // Total omset in the same period & salesman scope (denominator for contribution %)
        val periodScopeTx = SharedRuleEngine.filterTransactionsByScope(
            transactions = allTransactions,
            scope = SharedScopeFilter(
                startDate = rule.startDate,
                endDate = rule.endDate,
                salesmen = if (rule.salesman.isBlank()) emptySet() else setOf(rule.salesman)
            )
        )
        var totalScopeOmset = 0.0
        for (r in periodScopeTx) {
            totalScopeOmset += SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
        }

        val matched = SharedRuleEngine.filterTransactionsByScope(
            transactions = periodScopeTx,
            scope = SharedScopeFilter(
                divisi = rule.divisi,
                subbrands = rule.subbrands,
                products = rule.products
            )
        )

        var actualOmset = 0.0
        var actualCarton = 0.0
        for (r in matched) {
            actualOmset += SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
            if (r.netCarton.isFinite()) actualCarton += r.netCarton
        }
        val prod = SharedRuleEngine.computeProductivityMetrics(matched)
        val hkReal = prod.hkRealized

        val omsetAch = SharedRuleEngine.computeAchievement(
            target = effectiveRule.targetOmset,
            actual = actualOmset,
            hkTarget = targetHk,
            hkRealized = hkReal
        )
        val cartonAch = SharedRuleEngine.computeAchievement(
            target = effectiveRule.targetCarton,
            actual = actualCarton,
            hkTarget = targetHk,
            hkRealized = hkReal
        )
        val oaAch = SharedRuleEngine.computeAchievement(
            target = effectiveRule.targetOa.toDouble(),
            actual = prod.oa.toDouble(),
            hkTarget = targetHk,
            hkRealized = hkReal
        )

        val scored = ArrayList<Double>(3)
        if (effectiveRule.targetOmset > 0.0) scored.add(omsetAch.pct)
        if (effectiveRule.targetCarton > 0.0) scored.add(cartonAch.pct)
        if (effectiveRule.targetOa > 0) scored.add(oaAch.pct)
        val overallPct = if (scored.isNotEmpty()) scored.average() else 0.0
        val overallBand = when {
            overallPct >= 100.0 -> AchievementBand.ACHIEVED
            overallPct >= 85.0 -> AchievementBand.ON_TRACK
            else -> AchievementBand.BEHIND
        }

        val sharePct = if (totalScopeOmset > 0.0) (actualOmset / totalScopeOmset) * 100.0 else 0.0

        return FocusProductEvaluation(
            rule = effectiveRule,
            hkRealized = hkReal,
            targetHk = targetHk,
            matchedLines = matched.size,
            totalScopeOmset = totalScopeOmset,
            contributionSharePct = sharePct,
            omsetAchievement = omsetAch,
            cartonAchievement = cartonAch,
            oaAchievement = oaAch,
            overallPct = overallPct,
            overallBand = overallBand
        )
    }

    private fun jsonSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val set = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            val v = arr.optString(i).trim()
            if (v.isNotEmpty()) set.add(v)
        }
        return set
    }
}
