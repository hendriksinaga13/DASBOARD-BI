package com.example.domain.settings

import com.example.data.local.OutletMasterEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import com.example.domain.M245CanonicalMath
import java.util.UUID
import kotlin.math.max
import org.json.JSONArray
import org.json.JSONObject

/**
 * Satuan batas minimal pembelian per slot Must Have SKU:
 * Fleksibel mendukung Karton (CTN), Renceng (RCG), Satuan (PCS), atau Omset (Rp).
 */
enum class MustHaveUnit(
    val code: String,
    val shortLabel: String,
    val fullLabel: String,
    val sharedUnit: SharedMetricUnit
) {
    CARTON("CTN", "CTN", "Karton (CTN)", SharedMetricUnit.CARTON),
    RCG("RCG", "RCG", "Renceng (RCG)", SharedMetricUnit.RCG),
    PCS("PCS", "PCS", "Satuan (PCS)", SharedMetricUnit.PCS),
    RP("RP", "Rp", "Omset (Rp)", SharedMetricUnit.RP);

    companion object {
        fun fromCode(code: String?): MustHaveUnit =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: CARTON
    }
}

enum class MustHaveComplianceStatus(val label: String) {
    COMPLIANT("Lolos"),
    NEAR_MISS("Hampir Lolos"),
    NON_COMPLIANT("Belum Lengkap")
}

/**
 * Satu slot syarat wajib dalam aturan Must Have SKU.
 * - Jika `products.size > 1`, seluruh PCode/SKU di dalam slot ini digabung (Merge PCode) sebagai 1 syarat wajib.
 * - Dapat juga mencocokkan berdasarkan Subbrand (`subbrands`).
 */
data class MustHaveSlot(
    val id: String = "SLOT-${UUID.randomUUID().toString().take(6).uppercase()}",
    val label: String = "",
    val products: Set<String> = emptySet(),
    val subbrands: Set<String> = emptySet(),
    val unit: MustHaveUnit = MustHaveUnit.CARTON,
    val minValue: Double = 1.0
) {
    val isMergedPcode: Boolean
        get() = products.size > 1

    val displayTitle: String
        get() = label.trim().ifEmpty {
            when {
                products.size > 1 -> "Merge ${products.size} PCode"
                products.size == 1 -> products.first()
                subbrands.isNotEmpty() -> subbrands.joinToString(", ")
                else -> "Slot Wajib"
            }
        }
}

/**
 * Konfigurasi modul Must Have SKU:
 * Menilai kepatuhan outlet dengan syarat minimal N dari M slot wajib + batas minimal pembelian per slot.
 */
data class MustHaveRule(
    val id: String = "MH-${UUID.randomUUID().toString().take(8).uppercase()}",
    val name: String = "",
    val startDate: String = todayIso(),
    val endDate: String = todayIso(),
    val salesman: String = "",
    val channels: Set<String> = emptySet(),
    val outletTypes: Set<String> = emptySet(),
    val slots: List<MustHaveSlot> = emptyList(),
    val minRequiredSlots: Int = 1,
    val targetCompliancePct: Double = 80.0,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val effectiveRequiredSlots: Int
        get() = if (slots.isEmpty()) 0 else minRequiredSlots.coerceIn(1, slots.size)
}

data class MustHaveSlotSummary(
    val slot: MustHaveSlot,
    val fulfilledOutlets: Int,
    val missingOutlets: Int,
    val baseOutlets: Int,
    val compliancePct: Double,
    val totalActualValue: Double
)

data class MustHaveOutletStatus(
    val outletKey: String,
    val outletNo: String,
    val outletName: String,
    val salesman: String,
    val outletType: String,
    val channel: String,
    val fulfilledCount: Int,
    val requiredCount: Int,
    val totalSlots: Int,
    val missingToPassCount: Int,
    val status: MustHaveComplianceStatus,
    val fulfilledSlotLabels: List<String>,
    val missingSlotLabels: List<String>,
    val isActiveBuyer: Boolean
)

data class MustHaveSalesmanBreakdown(
    val salesman: String,
    val rayon: String,
    val baseOutlets: Int,
    val compliantOutlets: Int,
    val nearMissOutlets: Int,
    val nonCompliantOutlets: Int,
    val compliancePct: Double,
    val avgFulfilledSlots: Double
)

data class MustHaveRuleEvaluation(
    val rule: MustHaveRule,
    val hkRealized: Int,
    val targetHk: Int,
    val baseOutletCount: Int,
    val usedDmpPopulation: Boolean,
    val compliantCount: Int,
    val nearMissCount: Int,
    val nonCompliantCount: Int,
    val compliancePct: Double,
    val targetAchievementPct: Double,
    val avgFulfilledSlots: Double,
    val overallBand: AchievementBand,
    val slotSummaries: List<MustHaveSlotSummary>,
    val salesmanBreakdowns: List<MustHaveSalesmanBreakdown>,
    val outletStatuses: List<MustHaveOutletStatus>
)

object MustHaveRuleEngine {

    private const val RULE_ID_PREFIX = "MUST_HAVE::RULE::"

    fun isMustHaveRuleEntity(entity: SettingConfigEntity): Boolean {
        return entity.moduleKey == SettingModule.MUST_HAVE.key &&
            entity.configId.startsWith(RULE_ID_PREFIX)
    }

    fun toEntity(rule: MustHaveRule): SettingConfigEntity {
        val periodKey = if (rule.startDate.length >= 7) rule.startDate.substring(0, 7) else "CUSTOM"
        val slotsArray = JSONArray()
        for (slot in rule.slots) {
            slotsArray.put(
                JSONObject().apply {
                    put("id", slot.id)
                    put("label", slot.label)
                    put("products", JSONArray(slot.products.sorted()))
                    put("subbrands", JSONArray(slot.subbrands.sorted()))
                    put("unit", slot.unit.code)
                    put("minValue", slot.minValue)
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
            put("slots", slotsArray)
            put("minRequiredSlots", rule.effectiveRequiredSlots)
            put("targetCompliancePct", rule.targetCompliancePct)
        }
        return SettingConfigEntity(
            configId = "$RULE_ID_PREFIX${rule.id}",
            moduleKey = SettingModule.MUST_HAVE.key,
            periodKey = periodKey,
            title = rule.name.ifBlank { "Must Have SKU" },
            isActive = rule.isActive,
            startDate = rule.startDate,
            endDate = rule.endDate,
            payloadJson = payload.toString(),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun fromEntity(entity: SettingConfigEntity): MustHaveRule? {
        if (!isMustHaveRuleEntity(entity)) return null
        return try {
            val obj = JSONObject(entity.payloadJson)
            val slotsArr = obj.optJSONArray("slots")
            val slots = ArrayList<MustHaveSlot>()
            if (slotsArr != null) {
                for (i in 0 until slotsArr.length()) {
                    val sObj = slotsArr.optJSONObject(i) ?: continue
                    val rawMin = sObj.optDouble("minValue", 1.0)
                    slots.add(
                        MustHaveSlot(
                            id = sObj.optString("id").ifBlank { "SLOT-${i + 1}" },
                            label = sObj.optString("label", ""),
                            products = jsonSet(sObj.optJSONArray("products")),
                            subbrands = jsonSet(sObj.optJSONArray("subbrands")),
                            unit = MustHaveUnit.fromCode(sObj.optString("unit", "CTN")),
                            minValue = if (rawMin.isFinite() && rawMin >= 0.0) rawMin else 1.0
                        )
                    )
                }
            }
            val rawTargetPct = obj.optDouble("targetCompliancePct", 80.0)
            MustHaveRule(
                id = obj.optString("id").ifBlank { entity.configId.removePrefix(RULE_ID_PREFIX) },
                name = obj.optString("name", entity.title),
                startDate = obj.optString("startDate", entity.startDate),
                endDate = obj.optString("endDate", entity.endDate),
                salesman = obj.optString("salesman", ""),
                channels = jsonSet(obj.optJSONArray("channels")),
                outletTypes = jsonSet(obj.optJSONArray("outletTypes")),
                slots = slots,
                minRequiredSlots = obj.optInt("minRequiredSlots", max(1, slots.size)),
                targetCompliancePct = if (rawTargetPct.isFinite() && rawTargetPct > 0.0) rawTargetPct else 80.0,
                isActive = entity.isActive,
                updatedAt = entity.updatedAt
            )
        } catch (_: Exception) {
            null
        }
    }

    fun evaluateRule(
        rule: MustHaveRule,
        allTransactions: List<TransactionEntity>,
        masterOutlets: List<OutletMasterEntity>,
        catalog: SharedCatalog,
        hkConfig: HkCalendarConfig
    ): MustHaveRuleEvaluation {
        val hkSummary = HkCalendarEngine.calculateRange(rule.startDate, rule.endDate, hkConfig)
        val targetHk = max(1, hkSummary.workingDays)

        val scopedTx = SharedRuleEngine.filterTransactionsByScope(
            transactions = allTransactions,
            scope = SharedScopeFilter(
                startDate = rule.startDate,
                endDate = rule.endDate,
                salesmen = if (rule.salesman.isBlank()) emptySet() else setOf(rule.salesman),
                channels = rule.channels,
                outletTypes = rule.outletTypes
            )
        )

        val normChannels = rule.channels.map { SharedRuleEngine.normStr(it) }.filter { it.isNotEmpty() }.toSet()
        val normTypes = rule.outletTypes.map { SharedRuleEngine.normStr(it) }.filter { it.isNotEmpty() }.toSet()

        val activeLbpSalesmen = HashSet<String>()
        val txChannelByOutlet = HashMap<String, String>()
        val txTypeByOutlet = HashMap<String, String>()
        val txMetaByOutlet = LinkedHashMap<String, OutletSeed>()

        for (r in allTransactions) {
            val sm = r.salesman.trim()
            if (sm.isNotEmpty() && sm != "—") activeLbpSalesmen.add(sm)
            val oKey = M245CanonicalMath.canonicalOutletKey(r)
            if (oKey.isNotEmpty()) {
                if (!txChannelByOutlet.containsKey(oKey) && r.channel.isNotBlank() && r.channel != "—") {
                    txChannelByOutlet[oKey] = r.channel.trim()
                }
                if (!txTypeByOutlet.containsKey(oKey) && r.tipe.isNotBlank() && r.tipe != "—") {
                    txTypeByOutlet[oKey] = r.tipe.trim()
                }
            }
        }

        // Kumpulkan transaksi faktur yang lolos cakupan + akumulasi nilai tiap slot per outlet
        val hkDays = HashSet<String>()
        val activeBuyers = HashSet<String>()
        val slotMatchers = rule.slots.map { slot ->
            SlotMatcher(
                slot = slot,
                normProducts = slot.products.map { SharedRuleEngine.normStr(it) }.filter { it.isNotEmpty() }.toSet(),
                normSubbrands = slot.subbrands.map { SharedRuleEngine.normStr(it) }.filter { it.isNotEmpty() }.toSet()
            )
        }

        // Map<outletKey, MutableMap<slotId, Double>>
        val outletSlotValues = HashMap<String, HashMap<String, Double>>()
        val totalSlotActual = HashMap<String, Double>()

        for (r in scopedTx) {
            // One canonical identity for LBP & DMP (LBP stores "no|name", DMP stores "no"),
            // otherwise the same outlet was counted twice in the population.
            val oKey = M245CanonicalMath.canonicalOutletKey(r)
            if (oKey.isEmpty()) continue
            val isSale = M245CanonicalMath.isSale(r)
            // Returns net off slot values but never create activity / buyers.
            if (isSale) {
                val day = r.day.trim()
                if (day.isNotEmpty()) hkDays.add(day)
                activeBuyers.add(oKey)
            }

            if (isSale && !txMetaByOutlet.containsKey(oKey)) {
                txMetaByOutlet[oKey] = OutletSeed(
                    outletKey = oKey,
                    outletNo = r.outletNo.trim().ifEmpty { oKey },
                    outletName = r.outlet.trim().ifEmpty { oKey },
                    salesman = r.salesman.trim().ifEmpty { "—" },
                    outletType = r.tipe.trim().ifEmpty { "—" },
                    channel = r.channel.trim().ifEmpty { "—" }
                )
            }

            if (slotMatchers.isEmpty()) continue
            val normPcode = SharedRuleEngine.normStr(r.pcode)
            val normProduct = SharedRuleEngine.normStr(r.product)
            val normSkuKey = SharedRuleEngine.normStr(SharedRuleEngine.skuKeyFor(r))
            val normSubbrand = SharedRuleEngine.normStr(r.subbrand)

            for (matcher in slotMatchers) {
                val matchProd = matcher.normProducts.isNotEmpty() && (
                    (normPcode.isNotEmpty() && matcher.normProducts.contains(normPcode)) ||
                        (normProduct.isNotEmpty() && matcher.normProducts.contains(normProduct)) ||
                        (normSkuKey.isNotEmpty() && matcher.normProducts.contains(normSkuKey))
                    )
                val matchSub = matcher.normSubbrands.isNotEmpty() &&
                    normSubbrand.isNotEmpty() &&
                    matcher.normSubbrands.contains(normSubbrand)

                if (matchProd || matchSub) {
                    val value = SharedRuleEngine.extractRowMetric(r, matcher.slot.unit.sharedUnit)
                    if (value.isFinite() && value != 0.0) {
                        val map = outletSlotValues.getOrPut(oKey) { HashMap() }
                        map[matcher.slot.id] = (map[matcher.slot.id] ?: 0.0) + value
                        totalSlotActual[matcher.slot.id] = (totalSlotActual[matcher.slot.id] ?: 0.0) + value
                    }
                }
            }
        }

        // Bangun populasi basis outlet: DMP sesuai filter + union outlet aktif transaksi
        val population = LinkedHashMap<String, OutletSeed>()
        var dmpMatchedCount = 0

        for (o in masterOutlets) {
            val oKey = M245CanonicalMath.canonicalOutletKey(o.outletNo, o.outlet)
            if (oKey.isEmpty() || population.containsKey(oKey)) continue

            val sm = o.salesman.trim()
            val matchSm = if (rule.salesman.isNotBlank()) {
                sm.equals(rule.salesman, ignoreCase = true)
            } else {
                activeLbpSalesmen.isEmpty() || activeLbpSalesmen.contains(sm)
            }
            if (!matchSm) continue

            val tipe = o.tipe.trim().ifEmpty { txTypeByOutlet[oKey].orEmpty() }
            if (normTypes.isNotEmpty() && !normTypes.contains(SharedRuleEngine.normStr(tipe))) {
                continue
            }

            val channel = o.channel.trim().takeIf { it.isNotEmpty() && it != "—" }
                ?: txChannelByOutlet[oKey].orEmpty()
            if (normChannels.isNotEmpty() && !normChannels.contains(SharedRuleEngine.normStr(channel))) {
                continue
            }

            dmpMatchedCount++
            population[oKey] = OutletSeed(
                outletKey = oKey,
                outletNo = o.outletNo.trim().ifEmpty { oKey },
                outletName = o.outlet.trim().ifEmpty { oKey },
                salesman = sm.ifEmpty { "—" },
                outletType = tipe.ifEmpty { "—" },
                channel = channel.ifEmpty { "—" }
            )
        }

        // Gabungkan outlet yang bertransaksi di LBP meski tidak terdaftar di DMP
        for ((oKey, seed) in txMetaByOutlet) {
            if (!population.containsKey(oKey)) {
                population[oKey] = seed
            }
        }

        val usedDmp = dmpMatchedCount > 0
        val totalSlots = rule.slots.size
        val requiredSlots = rule.effectiveRequiredSlots

        val slotFulfilledCounts = HashMap<String, Int>()
        val outletStatuses = ArrayList<MustHaveOutletStatus>(population.size)
        var compliantCount = 0
        var nearMissCount = 0
        var nonCompliantCount = 0
        var totalFulfilledAcrossOutlets = 0

        for (seed in population.values) {
            val valuesBySlot = outletSlotValues[seed.outletKey].orEmpty()
            val fulfilledLabels = ArrayList<String>()
            val missingLabels = ArrayList<String>()

            for (slot in rule.slots) {
                val actual = valuesBySlot[slot.id] ?: 0.0
                val isMet = if (slot.minValue > 0.0) actual >= slot.minValue else actual > 0.0
                if (isMet) {
                    fulfilledLabels.add(slot.displayTitle)
                    slotFulfilledCounts[slot.id] = (slotFulfilledCounts[slot.id] ?: 0) + 1
                } else {
                    missingLabels.add(slot.displayTitle)
                }
            }

            val fulfilledCount = fulfilledLabels.size
            totalFulfilledAcrossOutlets += fulfilledCount
            val missingToPass = max(requiredSlots - fulfilledCount, 0)
            val status = when {
                requiredSlots > 0 && fulfilledCount >= requiredSlots -> {
                    compliantCount++
                    MustHaveComplianceStatus.COMPLIANT
                }
                requiredSlots > 0 && missingToPass == 1 -> {
                    nearMissCount++
                    MustHaveComplianceStatus.NEAR_MISS
                }
                else -> {
                    nonCompliantCount++
                    MustHaveComplianceStatus.NON_COMPLIANT
                }
            }

            outletStatuses.add(
                MustHaveOutletStatus(
                    outletKey = seed.outletKey,
                    outletNo = seed.outletNo,
                    outletName = seed.outletName,
                    salesman = seed.salesman,
                    outletType = seed.outletType,
                    channel = seed.channel,
                    fulfilledCount = fulfilledCount,
                    requiredCount = requiredSlots,
                    totalSlots = totalSlots,
                    missingToPassCount = missingToPass,
                    status = status,
                    fulfilledSlotLabels = fulfilledLabels,
                    missingSlotLabels = missingLabels,
                    isActiveBuyer = activeBuyers.contains(seed.outletKey)
                )
            )
        }

        // Prioritaskan outlet Hampir Lolos (kurang 1 slot) di urutan teratas
        val sortedOutlets = outletStatuses.sortedWith(
            compareBy<MustHaveOutletStatus> {
                when (it.status) {
                    MustHaveComplianceStatus.NEAR_MISS -> 0
                    MustHaveComplianceStatus.NON_COMPLIANT -> 1
                    MustHaveComplianceStatus.COMPLIANT -> 2
                }
            }
                .thenByDescending { it.fulfilledCount }
                .thenByDescending { it.isActiveBuyer }
                .thenBy { it.outletName }
        )

        val baseCount = population.size
        val compliancePct = if (baseCount > 0) (compliantCount.toDouble() / baseCount.toDouble()) * 100.0 else 0.0
        val avgFulfilledSlots = if (baseCount > 0) totalFulfilledAcrossOutlets.toDouble() / baseCount.toDouble() else 0.0
        val targetAchPct = if (rule.targetCompliancePct > 0.0) {
            (compliancePct / rule.targetCompliancePct) * 100.0
        } else {
            compliancePct
        }
        val overallBand = when {
            targetAchPct >= 100.0 -> AchievementBand.ACHIEVED
            targetAchPct >= 85.0 -> AchievementBand.ON_TRACK
            else -> AchievementBand.BEHIND
        }

        val slotSummaries = rule.slots.map { slot ->
            val met = slotFulfilledCounts[slot.id] ?: 0
            val miss = max(baseCount - met, 0)
            val pct = if (baseCount > 0) (met.toDouble() / baseCount.toDouble()) * 100.0 else 0.0
            MustHaveSlotSummary(
                slot = slot,
                fulfilledOutlets = met,
                missingOutlets = miss,
                baseOutlets = baseCount,
                compliancePct = pct,
                totalActualValue = totalSlotActual[slot.id] ?: 0.0
            )
        }

        val catalogByName = catalog.salesmen.associateBy { it.name }
        val salesmanBreakdowns = outletStatuses
            .groupBy { it.salesman }
            .map { (sm, list) ->
                val total = list.size
                val comp = list.count { it.status == MustHaveComplianceStatus.COMPLIANT }
                val near = list.count { it.status == MustHaveComplianceStatus.NEAR_MISS }
                val nonComp = list.count { it.status == MustHaveComplianceStatus.NON_COMPLIANT }
                val pct = if (total > 0) (comp.toDouble() / total.toDouble()) * 100.0 else 0.0
                val avgSlots = if (total > 0) list.sumOf { it.fulfilledCount }.toDouble() / total.toDouble() else 0.0
                MustHaveSalesmanBreakdown(
                    salesman = sm,
                    rayon = catalogByName[sm]?.rayon ?: "—",
                    baseOutlets = total,
                    compliantOutlets = comp,
                    nearMissOutlets = near,
                    nonCompliantOutlets = nonComp,
                    compliancePct = pct,
                    avgFulfilledSlots = avgSlots
                )
            }
            .sortedWith(
                compareByDescending<MustHaveSalesmanBreakdown> { it.compliancePct }
                    .thenByDescending { it.compliantOutlets }
                    .thenByDescending { it.baseOutlets }
            )

        return MustHaveRuleEvaluation(
            rule = rule,
            hkRealized = hkDays.size,
            targetHk = targetHk,
            baseOutletCount = baseCount,
            usedDmpPopulation = usedDmp,
            compliantCount = compliantCount,
            nearMissCount = nearMissCount,
            nonCompliantCount = nonCompliantCount,
            compliancePct = compliancePct,
            targetAchievementPct = targetAchPct,
            avgFulfilledSlots = avgFulfilledSlots,
            overallBand = overallBand,
            slotSummaries = slotSummaries,
            salesmanBreakdowns = salesmanBreakdowns,
            outletStatuses = sortedOutlets
        )
    }

    private data class SlotMatcher(
        val slot: MustHaveSlot,
        val normProducts: Set<String>,
        val normSubbrands: Set<String>
    )

    private data class OutletSeed(
        val outletKey: String,
        val outletNo: String,
        val outletName: String,
        val salesman: String,
        val outletType: String,
        val channel: String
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
