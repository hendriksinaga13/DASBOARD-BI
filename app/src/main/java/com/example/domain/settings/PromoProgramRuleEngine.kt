package com.example.domain.settings

import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import org.json.JSONArray
import org.json.JSONObject

enum class ProgramBasisUnit(val key: String, val label: String) {
    OMSET_RP("RP", "Omset (Rp)"),
    CARTON("CARTON", "Karton (CTN)");

    companion object {
        fun fromKey(key: String?): ProgramBasisUnit =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: OMSET_RP
    }
}

enum class ProgramRewardType(val key: String, val label: String) {
    DISCOUNT_PCT("DISCOUNT_PCT", "Diskon %"),
    CASHBACK_RP("CASHBACK_RP", "Cashback Rp"),
    GIFT_ITEM("GIFT_ITEM", "Hadiah");

    companion object {
        fun fromKey(key: String?): ProgramRewardType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DISCOUNT_PCT
    }
}

data class PromoStrataTier(
    val id: String = UUID.randomUUID().toString().take(8),
    val label: String = "Strata 1",
    val minValue: Double = 0.0,
    val maxValue: Double? = null,
    val rewardType: ProgramRewardType = ProgramRewardType.DISCOUNT_PCT,
    val rewardValue: Double = 0.0,
    val giftDescription: String = ""
) {
    fun rewardDisplayText(): String = when (rewardType) {
        ProgramRewardType.DISCOUNT_PCT -> {
            val pctStr = if (rewardValue % 1.0 == 0.0) "${rewardValue.toInt()}%" else String.format(Locale.US, "%.1f%%", rewardValue)
            "Diskon $pctStr"
        }
        ProgramRewardType.CASHBACK_RP -> "Cashback Rp ${rewardValue.toLong()}"
        ProgramRewardType.GIFT_ITEM -> giftDescription.ifBlank { "Hadiah (${rewardValue.toInt()}x)" }
    }
}

/**
 * Konfigurasi murni Program Berjalan berbasis strata diskon, cashback, atau hadiah per outlet.
 */
data class PromoProgramRule(
    val id: String = "PRG-${UUID.randomUUID().toString().take(8).uppercase()}",
    val name: String = "",
    val startDate: String = todayIso(),
    val endDate: String = todayIso(),
    val salesman: String = "",
    val channels: Set<String> = emptySet(),
    val outletTypes: Set<String> = emptySet(),
    val divisi: Set<String> = emptySet(),
    val subbrands: Set<String> = emptySet(),
    val products: Set<String> = emptySet(),
    val basisUnit: ProgramBasisUnit = ProgramBasisUnit.OMSET_RP,
    val strata: List<PromoStrataTier> = listOf(
        PromoStrataTier(label = "Bronze", minValue = 2_000_000.0, maxValue = 4_999_999.0, rewardType = ProgramRewardType.DISCOUNT_PCT, rewardValue = 2.0),
        PromoStrataTier(label = "Silver", minValue = 5_000_000.0, maxValue = 9_999_999.0, rewardType = ProgramRewardType.DISCOUNT_PCT, rewardValue = 3.5),
        PromoStrataTier(label = "Gold", minValue = 10_000_000.0, maxValue = null, rewardType = ProgramRewardType.DISCOUNT_PCT, rewardValue = 5.0)
    ),
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

data class ProgramOutletEval(
    val outletKey: String,
    val outletName: String,
    val salesman: String,
    val channel: String,
    val tipe: String,
    val actualBasisValue: Double,
    val actualOmset: Double,
    val actualCarton: Double,
    val matchedTier: PromoStrataTier?,
    val estimatedClaimRp: Double,
    val nextTierLabel: String?,
    val nextTierMinValue: Double?,
    val gapToNextTier: Double,
    val progressToNextPct: Double
) {
    val isQualified: Boolean get() = matchedTier != null
    val isNearMiss: Boolean get() = nextTierMinValue != null && gapToNextTier > 0.0 && progressToNextPct >= 75.0
}

data class ProgramTierCount(
    val tier: PromoStrataTier,
    val outletCount: Int,
    val totalClaimRp: Double
)

data class PromoProgramEvaluation(
    val rule: PromoProgramRule,
    val hkRealized: Int,
    val targetHk: Int,
    val totalParticipatingOutlets: Int,
    val qualifiedOutletsCount: Int,
    val nearMissOutletsCount: Int,
    val totalProgramOmset: Double,
    val totalProgramCarton: Double,
    val totalEstimatedClaimRp: Double,
    val tierCounts: List<ProgramTierCount>,
    val qualifiedOutlets: List<ProgramOutletEval>,
    val nearMissOutlets: List<ProgramOutletEval>
)

object PromoProgramRuleEngine {

    private const val RULE_ID_PREFIX = "PROGRAM_BERJALAN::RULE::"

    fun isProgramRuleEntity(entity: SettingConfigEntity): Boolean {
        return entity.moduleKey == SettingModule.PROGRAM_BERJALAN.key &&
            entity.configId.startsWith(RULE_ID_PREFIX)
    }

    fun toEntity(rule: PromoProgramRule): SettingConfigEntity {
        val periodKey = if (rule.startDate.length >= 7) rule.startDate.substring(0, 7) else "CUSTOM"
        val strataArr = JSONArray()
        for (s in rule.strata) {
            strataArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("label", s.label)
                    put("minValue", s.minValue)
                    if (s.maxValue != null) put("maxValue", s.maxValue) else put("maxValue", JSONObject.NULL)
                    put("rewardType", s.rewardType.key)
                    put("rewardValue", s.rewardValue)
                    put("giftDescription", s.giftDescription)
                }
            )
        }
        val payload = JSONObject().apply {
            put("id", rule.id)
            put("name", rule.name)
            put("startDate", rule.startDate)
            put("endDate", rule.endDate)
            put("salesman", rule.salesman)
            put("channels", JSONArray(rule.channels.sorted()))
            put("outletTypes", JSONArray(rule.outletTypes.sorted()))
            put("divisi", JSONArray(rule.divisi.sorted()))
            put("subbrands", JSONArray(rule.subbrands.sorted()))
            put("products", JSONArray(rule.products.sorted()))
            put("basisUnit", rule.basisUnit.key)
            put("strata", strataArr)
        }
        return SettingConfigEntity(
            configId = "$RULE_ID_PREFIX${rule.id}",
            moduleKey = SettingModule.PROGRAM_BERJALAN.key,
            periodKey = periodKey,
            title = rule.name.ifBlank { "Program Berjalan" },
            isActive = rule.isActive,
            startDate = rule.startDate,
            endDate = rule.endDate,
            payloadJson = payload.toString(),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun fromEntity(entity: SettingConfigEntity): PromoProgramRule? {
        if (!isProgramRuleEntity(entity)) return null
        return try {
            val obj = JSONObject(entity.payloadJson)
            val strata = ArrayList<PromoStrataTier>()
            val sArr = obj.optJSONArray("strata")
            if (sArr != null) {
                for (i in 0 until sArr.length()) {
                    val item = sArr.optJSONObject(i) ?: continue
                    val maxVal = if (item.isNull("maxValue")) null else item.optDouble("maxValue", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
                    strata.add(
                        PromoStrataTier(
                            id = item.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
                            label = item.optString("label", "Strata ${i + 1}").ifBlank { "Strata ${i + 1}" },
                            minValue = item.optDouble("minValue", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            maxValue = maxVal,
                            rewardType = ProgramRewardType.fromKey(item.optString("rewardType")),
                            rewardValue = item.optDouble("rewardValue", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            giftDescription = item.optString("giftDescription", "")
                        )
                    )
                }
            }
            PromoProgramRule(
                id = obj.optString("id").ifBlank { entity.configId.removePrefix(RULE_ID_PREFIX) },
                name = obj.optString("name", entity.title),
                startDate = obj.optString("startDate", entity.startDate),
                endDate = obj.optString("endDate", entity.endDate),
                salesman = obj.optString("salesman", ""),
                channels = jsonSet(obj.optJSONArray("channels")),
                outletTypes = jsonSet(obj.optJSONArray("outletTypes")),
                divisi = jsonSet(obj.optJSONArray("divisi")),
                subbrands = jsonSet(obj.optJSONArray("subbrands")),
                products = jsonSet(obj.optJSONArray("products")),
                basisUnit = ProgramBasisUnit.fromKey(obj.optString("basisUnit")),
                strata = strata,
                isActive = entity.isActive,
                updatedAt = entity.updatedAt
            )
        } catch (_: Exception) {
            null
        }
    }

    fun evaluateRule(
        rule: PromoProgramRule,
        allTransactions: List<TransactionEntity>,
        hkConfig: HkCalendarConfig
    ): PromoProgramEvaluation {
        val hkSummary = HkCalendarEngine.calculateRange(rule.startDate, rule.endDate, hkConfig)
        val targetHk = max(1, hkSummary.workingDays)

        val matched = SharedRuleEngine.filterTransactionsByScope(
            transactions = allTransactions,
            scope = SharedScopeFilter(
                startDate = rule.startDate,
                endDate = rule.endDate,
                salesmen = if (rule.salesman.isBlank()) emptySet() else setOf(rule.salesman),
                divisi = rule.divisi,
                subbrands = rule.subbrands,
                products = rule.products,
                channels = rule.channels,
                outletTypes = rule.outletTypes
            )
        )

        val hkDays = HashSet<String>()
        val outletAgg = HashMap<String, OutletAcc>()
        var totalOmset = 0.0
        var totalCarton = 0.0

        for (r in matched) {
            val oms = SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
            val ctn = if (r.netCarton.isFinite()) r.netCarton else 0.0
            totalOmset += oms
            totalCarton += ctn
            if (r.tt == "F" && r.day.isNotBlank()) hkDays.add(r.day.trim())

            val oKey = r.outletKey.trim()
            if (oKey.isEmpty()) continue
            val acc = outletAgg.getOrPut(oKey) {
                OutletAcc(
                    outletKey = oKey,
                    outletName = r.outlet.ifBlank { oKey },
                    salesman = r.salesman.ifBlank { "—" },
                    channel = r.channel.ifBlank { "—" },
                    tipe = r.tipe.ifBlank { "—" }
                )
            }
            acc.omset += oms
            acc.carton += ctn
        }

        val sortedStrata = rule.strata.filter { it.minValue > 0.0 }.sortedBy { it.minValue }
        val tierCountMap = LinkedHashMap<String, Pair<Int, Double>>()
        for (tier in sortedStrata) {
            tierCountMap[tier.id] = 0 to 0.0
        }

        val allEvals = ArrayList<ProgramOutletEval>(outletAgg.size)
        for (acc in outletAgg.values) {
            val basisVal = when (rule.basisUnit) {
                ProgramBasisUnit.OMSET_RP -> max(0.0, acc.omset)
                ProgramBasisUnit.CARTON -> max(0.0, acc.carton)
            }
            if (basisVal <= 0.0) continue

            val matchedTier = sortedStrata.lastOrNull { basisVal >= it.minValue }
            val claimRp = if (matchedTier != null) {
                when (matchedTier.rewardType) {
                    ProgramRewardType.DISCOUNT_PCT -> max(0.0, acc.omset) * (matchedTier.rewardValue / 100.0)
                    ProgramRewardType.CASHBACK_RP -> matchedTier.rewardValue
                    ProgramRewardType.GIFT_ITEM -> 0.0
                }
            } else {
                0.0
            }

            if (matchedTier != null) {
                val prev = tierCountMap[matchedTier.id] ?: (0 to 0.0)
                tierCountMap[matchedTier.id] = (prev.first + 1) to (prev.second + claimRp)
            }

            val nextTier = sortedStrata.firstOrNull { it.minValue > basisVal }
            val gapToNext = if (nextTier != null) max(0.0, nextTier.minValue - basisVal) else 0.0
            val progressPct = if (nextTier != null && nextTier.minValue > 0.0) {
                (basisVal / nextTier.minValue) * 100.0
            } else {
                if (matchedTier != null) 100.0 else 0.0
            }

            allEvals.add(
                ProgramOutletEval(
                    outletKey = acc.outletKey,
                    outletName = acc.outletName,
                    salesman = acc.salesman,
                    channel = acc.channel,
                    tipe = acc.tipe,
                    actualBasisValue = basisVal,
                    actualOmset = acc.omset,
                    actualCarton = acc.carton,
                    matchedTier = matchedTier,
                    estimatedClaimRp = claimRp,
                    nextTierLabel = nextTier?.label,
                    nextTierMinValue = nextTier?.minValue,
                    gapToNextTier = gapToNext,
                    progressToNextPct = progressPct
                )
            )
        }

        val qualifiedOutlets = allEvals
            .filter { it.isQualified }
            .sortedByDescending { it.actualBasisValue }
        val nearMissOutlets = allEvals
            .filter { it.isNearMiss }
            .sortedByDescending { it.progressToNextPct }
        val tierCounts = sortedStrata.map { tier ->
            val pair = tierCountMap[tier.id] ?: (0 to 0.0)
            ProgramTierCount(tier = tier, outletCount = pair.first, totalClaimRp = pair.second)
        }

        return PromoProgramEvaluation(
            rule = rule,
            hkRealized = hkDays.size,
            targetHk = targetHk,
            totalParticipatingOutlets = allEvals.size,
            qualifiedOutletsCount = qualifiedOutlets.size,
            nearMissOutletsCount = nearMissOutlets.size,
            totalProgramOmset = totalOmset,
            totalProgramCarton = totalCarton,
            totalEstimatedClaimRp = qualifiedOutlets.sumOf { it.estimatedClaimRp },
            tierCounts = tierCounts,
            qualifiedOutlets = qualifiedOutlets,
            nearMissOutlets = nearMissOutlets
        )
    }

    private data class OutletAcc(
        val outletKey: String,
        val outletName: String,
        val salesman: String,
        val channel: String,
        val tipe: String,
        var omset: Double = 0.0,
        var carton: Double = 0.0
    )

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
