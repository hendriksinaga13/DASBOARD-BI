package com.example.domain.settings

import com.example.data.local.OutletMasterEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import org.json.JSONArray
import org.json.JSONObject

/**
 * 1 baris tier persentase pencapaian target omset pada skema Insentif.
 * Contoh: Min 85% – Max 99.9% => Rp 500.000 (atau 0.5% dari omset).
 */
data class IncentiveTierItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val minPct: Double = 100.0,
    val maxPct: Double? = null,
    val rewardValue: Double = 0.0,
    val isPercentOfOmset: Boolean = false
)

/**
 * 1 baris bonus nominal per KPI produktivitas (EC, OA, IPT, HHT, KARTON, RO, VIR).
 */
data class IncentiveKpiBonus(
    val id: String = UUID.randomUUID().toString().take(8),
    val metricName: String = "OA",
    val minTarget: Double = 0.0,
    val bonusRp: Double = 0.0
)

/**
 * Konfigurasi murni Insentif Setting (Kombinasi Tier % Target + Bonus Nominal per KPI).
 */
data class IncentiveRule(
    val id: String = "INS-${UUID.randomUUID().toString().take(8).uppercase()}",
    val name: String = "",
    val startDate: String = todayIso(),
    val endDate: String = todayIso(),
    val salesman: String = "", // "" = Semua Salesman
    val divisi: Set<String> = emptySet(),
    val subbrands: Set<String> = emptySet(),
    val products: Set<String> = emptySet(),
    val referenceTargetOmset: Double = 0.0, // Fallback target omset per salesman jika belum ada Target Omset terpisah
    val tiers: List<IncentiveTierItem> = listOf(
        IncentiveTierItem(minPct = 85.0, maxPct = 99.9, rewardValue = 300_000.0, isPercentOfOmset = false),
        IncentiveTierItem(minPct = 100.0, maxPct = 114.9, rewardValue = 600_000.0, isPercentOfOmset = false),
        IncentiveTierItem(minPct = 115.0, maxPct = null, rewardValue = 1_000_000.0, isPercentOfOmset = false)
    ),
    val kpiBonuses: List<IncentiveKpiBonus> = emptyList(),
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

data class IncentiveKpiEval(
    val bonus: IncentiveKpiBonus,
    val actualValue: Double,
    val qualified: Boolean,
    val earnedRp: Double,
    val isPercentUnit: Boolean = false
)

data class IncentiveSalesmanPayout(
    val salesman: String,
    val rayon: String,
    val actualOmset: Double,
    val targetOmset: Double,
    val omsetPct: Double,
    val matchedTierLabel: String?,
    val tierRewardRp: Double,
    val kpiEvals: List<IncentiveKpiEval>,
    val kpiRewardRp: Double,
    val totalIncentiveRp: Double
) {
    val isQualified: Boolean get() = totalIncentiveRp > 0.0
}

data class IncentiveRuleEvaluation(
    val rule: IncentiveRule,
    val hkRealized: Int,
    val targetHk: Int,
    val totalPayoutRp: Double,
    val totalTierPayoutRp: Double,
    val totalKpiPayoutRp: Double,
    val qualifiedSalesmenCount: Int,
    val totalSalesmenCount: Int,
    val salesmanPayouts: List<IncentiveSalesmanPayout>
)

object IncentiveRuleEngine {

    private const val RULE_ID_PREFIX = "INSENTIF::RULE::"

    val KPI_PRESETS: List<String> = listOf(
        "OA",
        "EC",
        "IPT",
        "HHT",
        "KARTON",
        "RO",
        "VIR"
    )

    fun isIncentiveRuleEntity(entity: SettingConfigEntity): Boolean {
        return entity.moduleKey == SettingModule.INSENTIF.key &&
            entity.configId.startsWith(RULE_ID_PREFIX)
    }

    fun toEntity(rule: IncentiveRule): SettingConfigEntity {
        val periodKey = if (rule.startDate.length >= 7) rule.startDate.substring(0, 7) else "CUSTOM"
        val tiersArr = JSONArray()
        for (t in rule.tiers) {
            tiersArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("minPct", t.minPct)
                    if (t.maxPct != null) put("maxPct", t.maxPct) else put("maxPct", JSONObject.NULL)
                    put("rewardValue", t.rewardValue)
                    put("isPercentOfOmset", t.isPercentOfOmset)
                }
            )
        }
        val kpiArr = JSONArray()
        for (k in rule.kpiBonuses) {
            kpiArr.put(
                JSONObject().apply {
                    put("id", k.id)
                    put("metricName", k.metricName)
                    put("minTarget", k.minTarget)
                    put("bonusRp", k.bonusRp)
                }
            )
        }
        val payload = JSONObject().apply {
            put("id", rule.id)
            put("name", rule.name)
            put("startDate", rule.startDate)
            put("endDate", rule.endDate)
            put("salesman", rule.salesman)
            put("divisi", JSONArray(rule.divisi.sorted()))
            put("subbrands", JSONArray(rule.subbrands.sorted()))
            put("products", JSONArray(rule.products.sorted()))
            put("referenceTargetOmset", rule.referenceTargetOmset)
            put("tiers", tiersArr)
            put("kpiBonuses", kpiArr)
        }
        return SettingConfigEntity(
            configId = "$RULE_ID_PREFIX${rule.id}",
            moduleKey = SettingModule.INSENTIF.key,
            periodKey = periodKey,
            title = rule.name.ifBlank { "Skema Insentif" },
            isActive = rule.isActive,
            startDate = rule.startDate,
            endDate = rule.endDate,
            payloadJson = payload.toString(),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun fromEntity(entity: SettingConfigEntity): IncentiveRule? {
        if (!isIncentiveRuleEntity(entity)) return null
        return try {
            val obj = JSONObject(entity.payloadJson)
            val tiers = ArrayList<IncentiveTierItem>()
            val tArr = obj.optJSONArray("tiers")
            if (tArr != null) {
                for (i in 0 until tArr.length()) {
                    val item = tArr.optJSONObject(i) ?: continue
                    val maxVal = if (item.isNull("maxPct")) null else item.optDouble("maxPct", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
                    tiers.add(
                        IncentiveTierItem(
                            id = item.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
                            minPct = item.optDouble("minPct", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            maxPct = maxVal,
                            rewardValue = item.optDouble("rewardValue", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            isPercentOfOmset = item.optBoolean("isPercentOfOmset", false)
                        )
                    )
                }
            }
            val bonuses = ArrayList<IncentiveKpiBonus>()
            val kArr = obj.optJSONArray("kpiBonuses")
            if (kArr != null) {
                for (i in 0 until kArr.length()) {
                    val item = kArr.optJSONObject(i) ?: continue
                    val mName = item.optString("metricName").trim()
                    if (mName.isEmpty()) continue
                    bonuses.add(
                        IncentiveKpiBonus(
                            id = item.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
                            metricName = mName,
                            minTarget = item.optDouble("minTarget", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            bonusRp = item.optDouble("bonusRp", 0.0).takeIf { it.isFinite() } ?: 0.0
                        )
                    )
                }
            }
            IncentiveRule(
                id = obj.optString("id").ifBlank { entity.configId.removePrefix(RULE_ID_PREFIX) },
                name = obj.optString("name", entity.title),
                startDate = obj.optString("startDate", entity.startDate),
                endDate = obj.optString("endDate", entity.endDate),
                salesman = obj.optString("salesman", ""),
                divisi = jsonSet(obj.optJSONArray("divisi")),
                subbrands = jsonSet(obj.optJSONArray("subbrands")),
                products = jsonSet(obj.optJSONArray("products")),
                referenceTargetOmset = obj.optDouble("referenceTargetOmset", 0.0).takeIf { it.isFinite() } ?: 0.0,
                tiers = tiers,
                kpiBonuses = bonuses,
                isActive = entity.isActive,
                updatedAt = entity.updatedAt
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Evaluasi skema Insentif otomatis berbasis:
     * 1. Tier persentase pencapaian omset (sinkron dengan Target Omset aktif atau referenceTargetOmset).
     * 2. Bonus nominal per KPI produktivitas (EC, OA, IPT, HHT, Karton, RO, VIR).
     */
    fun evaluateRule(
        rule: IncentiveRule,
        allTransactions: List<TransactionEntity>,
        masterOutlets: List<OutletMasterEntity>,
        activeTargetEvaluations: List<TargetRuleEvaluation>,
        catalog: SharedCatalog,
        hkConfig: HkCalendarConfig
    ): IncentiveRuleEvaluation {
        val hkSummary = HkCalendarEngine.calculateRange(rule.startDate, rule.endDate, hkConfig)
        val targetHk = max(1, hkSummary.workingDays)

        val scopedTx = SharedRuleEngine.filterTransactionsByScope(
            transactions = allTransactions,
            scope = SharedScopeFilter(
                startDate = rule.startDate,
                endDate = rule.endDate,
                salesmen = if (rule.salesman.isBlank()) emptySet() else setOf(rule.salesman),
                divisi = rule.divisi,
                subbrands = rule.subbrands,
                products = rule.products
            )
        )
        val txBySalesman = scopedTx.groupBy { it.salesman.trim() }.filterKeys { it.isNotEmpty() && it != "—" }
        val catalogByName = catalog.salesmen.associateBy { it.name }

        val candidateSalesmen = LinkedHashSet<String>()
        if (rule.salesman.isNotBlank()) {
            candidateSalesmen.add(rule.salesman)
        } else {
            txBySalesman.keys.sorted().forEach { candidateSalesmen.add(it) }
            catalog.salesmen.forEach { candidateSalesmen.add(it.name) }
        }

        val dmpPerSalesman = HashMap<String, Int>()
        val seenDmp = HashSet<String>()
        for (o in masterOutlets) {
            val key = o.outletNo.trim().ifEmpty { o.outlet.trim() }
            if (key.isEmpty() || !seenDmp.add(key)) continue
            val sm = o.salesman.trim()
            if (sm.isNotEmpty() && sm != "—") {
                dmpPerSalesman[sm] = (dmpPerSalesman[sm] ?: 0) + 1
            }
        }

        // Index active omset targets per salesman for automatic percentage resolution
        val activeOmsetTargets = activeTargetEvaluations.filter {
            it.rule.isActive &&
                (it.rule.type == TargetType.OMSET || it.rule.type == TargetType.UNIFIED) &&
                it.rule.effectiveTotalOmset > 0.0
        }
        val globalOmsetTargetPerSalesman = run {
            val globalTotal = activeOmsetTargets.filter { it.rule.salesman.isBlank() }.sumOf { it.rule.effectiveTotalOmset }
            val count = max(1, candidateSalesmen.size)
            if (globalTotal > 0.0) globalTotal / count.toDouble() else 0.0
        }

        val sharedTiers = rule.tiers.sortedBy { it.minPct }.map {
            SharedTierRule(
                min = it.minPct,
                max = it.maxPct,
                rewardValue = it.rewardValue,
                isPercent = it.isPercentOfOmset
            )
        }

        var maxHkRealized = 0
        val payouts = candidateSalesmen.map { sm ->
            val rows = txBySalesman[sm].orEmpty()
            var actualOmset = 0.0
            var actualCarton = 0.0
            for (r in rows) {
                actualOmset += SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
                actualCarton += SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.CARTON)
            }
            val prod = SharedRuleEngine.computeProductivityMetrics(rows)
            if (prod.hkRealized > maxHkRealized) maxHkRealized = prod.hkRealized

            val dmpCount = dmpPerSalesman[sm] ?: catalogByName[sm]?.dmpCount ?: 0
            val actualHht = if (dmpCount > 0) (prod.oa.toDouble() / dmpCount.toDouble()) * 100.0 else 0.0
            val actualVir = if (prod.oa > 0) prod.invoiceCount.toDouble() / prod.oa.toDouble() else 0.0

            // Resolve salesman target omset: explicit direct omset target -> rule reference target -> pro-rated global target
            val directTargetOmset = activeOmsetTargets
                .filter { it.rule.salesman.equals(sm, ignoreCase = true) }
                .sumOf { it.rule.effectiveTotalOmset }
            val targetOmset = when {
                directTargetOmset > 0.0 -> directTargetOmset
                rule.referenceTargetOmset > 0.0 -> rule.referenceTargetOmset
                globalOmsetTargetPerSalesman > 0.0 -> globalOmsetTargetPerSalesman
                else -> 0.0
            }
            val omsetPct = if (targetOmset > 0.0) (actualOmset / targetOmset) * 100.0 else 0.0

            val matchedTier = if (targetOmset > 0.0 && sharedTiers.isNotEmpty()) {
                SharedRuleEngine.evaluateTier(omsetPct, sharedTiers)
            } else {
                null
            }
            val tierRewardRp = if (matchedTier != null) {
                if (matchedTier.isPercent) max(0.0, actualOmset) * (matchedTier.rewardValue / 100.0)
                else matchedTier.rewardValue
            } else {
                0.0
            }
            val matchedTierLabel = matchedTier?.let { t ->
                val minTxt = formatPctCompact(t.min)
                val maxTxt = t.max?.let { "–${formatPctCompact(it)}" } ?: "+"
                "Tier $minTxt$maxTxt"
            }

            val kpiEvals = rule.kpiBonuses.map { bonus ->
                val (actualVal, isPercent) = resolveKpiActual(
                    metricName = bonus.metricName,
                    actualOa = prod.oa,
                    actualEc = prod.ec,
                    actualIpt = prod.ipt,
                    actualHht = actualHht,
                    actualVir = actualVir,
                    actualCarton = actualCarton,
                    actualRo = prod.repeatOrderOutlets,
                    actualOmset = actualOmset
                )
                val qualified = bonus.minTarget > 0.0 && actualVal >= bonus.minTarget
                IncentiveKpiEval(
                    bonus = bonus,
                    actualValue = actualVal,
                    qualified = qualified,
                    earnedRp = if (qualified) bonus.bonusRp else 0.0,
                    isPercentUnit = isPercent
                )
            }
            val kpiRewardRp = kpiEvals.sumOf { it.earnedRp }

            IncentiveSalesmanPayout(
                salesman = sm,
                rayon = catalogByName[sm]?.rayon ?: "—",
                actualOmset = actualOmset,
                targetOmset = targetOmset,
                omsetPct = omsetPct,
                matchedTierLabel = matchedTierLabel,
                tierRewardRp = tierRewardRp,
                kpiEvals = kpiEvals,
                kpiRewardRp = kpiRewardRp,
                totalIncentiveRp = tierRewardRp + kpiRewardRp
            )
        }.sortedWith(
            compareByDescending<IncentiveSalesmanPayout> { it.totalIncentiveRp }
                .thenByDescending { it.omsetPct }
                .thenByDescending { it.actualOmset }
        )

        return IncentiveRuleEvaluation(
            rule = rule,
            hkRealized = maxHkRealized,
            targetHk = targetHk,
            totalPayoutRp = payouts.sumOf { it.totalIncentiveRp },
            totalTierPayoutRp = payouts.sumOf { it.tierRewardRp },
            totalKpiPayoutRp = payouts.sumOf { it.kpiRewardRp },
            qualifiedSalesmenCount = payouts.count { it.isQualified },
            totalSalesmenCount = payouts.size,
            salesmanPayouts = payouts
        )
    }

    private fun resolveKpiActual(
        metricName: String,
        actualOa: Int,
        actualEc: Double,
        actualIpt: Double,
        actualHht: Double,
        actualVir: Double,
        actualCarton: Double,
        actualRo: Int,
        actualOmset: Double
    ): Pair<Double, Boolean> {
        return when (metricName.trim().uppercase(Locale.US)) {
            "OA", "OUTLET AKTIF" -> actualOa.toDouble() to false
            "EC", "EFEKTIF CALL" -> actualEc to false
            "IPT", "ITEM/TRX" -> actualIpt to false
            "HHT", "COVERAGE", "HIT RATE" -> actualHht to true
            "VIR", "FREKUENSI" -> actualVir to false
            "KARTON", "CTN", "KTN" -> actualCarton to false
            "RO", "REPEAT ORDER" -> actualRo.toDouble() to false
            "OMSET", "SALES" -> actualOmset to false
            else -> 0.0 to false
        }
    }

    private fun formatPctCompact(v: Double): String {
        return if (v % 1.0 == 0.0) "${v.toInt()}%" else String.format(Locale.US, "%.1f%%", v)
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
