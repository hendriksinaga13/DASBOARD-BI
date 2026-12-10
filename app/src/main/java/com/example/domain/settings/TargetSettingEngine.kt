package com.example.domain.settings

import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import kotlin.math.max
import kotlin.math.round
import org.json.JSONArray
import org.json.JSONObject

enum class TargetLevel(val key: String, val label: String) {
    ALL("all", "Total (All)"),
    DIVISI("divisi", "By Divisi"),
    SUBBRAND("subbrand", "By Subbrand"),
    PRODUK("produk", "By Produk");

    companion object {
        fun fromKey(key: String?): TargetLevel =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: ALL
    }
}

enum class TargetGlobalMode(val key: String, val label: String) {
    MANUAL("manual", "Input Manual"),
    ACCUMULATE("accumulate", "Akumulasi Salesman");

    companion object {
        fun fromKey(key: String?): TargetGlobalMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: MANUAL
    }
}

data class SalesmanTargetConfig(
    val omsetTotal: Double = 0.0,
    val omsetByDivisi: Map<String, Double> = emptyMap(),
    val omsetBySubbrand: Map<String, Double> = emptyMap(),
    val omsetByProduk: Map<String, Double> = emptyMap(),
    val ecTarget: Double = 0.0,
    val oaTarget: Double? = null, // null -> fallback ke jumlah Master DMP salesman
    val iptTarget: Double = 1.0,
    val manualTargets: Map<String, Double> = emptyMap(),
    val manualActuals: Map<String, Double> = emptyMap()
) {
    fun omsetMapFor(level: TargetLevel): Map<String, Double> = when (level) {
        TargetLevel.ALL -> mapOf("ALL" to omsetTotal)
        TargetLevel.DIVISI -> omsetByDivisi
        TargetLevel.SUBBRAND -> omsetBySubbrand
        TargetLevel.PRODUK -> omsetByProduk
    }

    fun effectiveOmset(level: TargetLevel): Double = when (level) {
        TargetLevel.ALL -> omsetTotal
        TargetLevel.DIVISI -> omsetByDivisi.values.sum().takeIf { it > 0.0 } ?: omsetTotal
        TargetLevel.SUBBRAND -> omsetBySubbrand.values.sum().takeIf { it > 0.0 } ?: omsetTotal
        TargetLevel.PRODUK -> omsetByProduk.values.sum().takeIf { it > 0.0 } ?: omsetTotal
    }
}

data class TargetPeriodConfig(
    val periodKey: String,
    val globalMode: TargetGlobalMode = TargetGlobalMode.MANUAL,
    val globalLevel: TargetLevel = TargetLevel.ALL,
    val globalAll: Double = 0.0,
    val globalDivisi: Map<String, Double> = emptyMap(),
    val globalSubbrand: Map<String, Double> = emptyMap(),
    val globalProduk: Map<String, Double> = emptyMap(),
    val salesmanLevel: TargetLevel = TargetLevel.ALL,
    val manualKpis: List<String> = listOf("HHT", "VIR"),
    val salesmen: Map<String, SalesmanTargetConfig> = emptyMap()
) {
    fun globalMapFor(level: TargetLevel): Map<String, Double> = when (level) {
        TargetLevel.ALL -> mapOf("ALL" to globalAll)
        TargetLevel.DIVISI -> globalDivisi
        TargetLevel.SUBBRAND -> globalSubbrand
        TargetLevel.PRODUK -> globalProduk
    }
}

data class TargetBreakdownRow(
    val key: String,
    val label: String,
    val unit: SharedMetricUnit,
    val achievement: SharedAchievementResult,
    val isManualKpi: Boolean = false
)

data class SalesmanTargetEval(
    val salesman: String,
    val rayon: String,
    val dmpCount: Int,
    val hkRealized: Int,
    val omsetTotal: SharedAchievementResult,
    val omsetBreakdown: List<TargetBreakdownRow>,
    val ecEval: SharedAchievementResult,
    val oaEval: SharedAchievementResult,
    val iptEval: SharedAchievementResult,
    val manualEvals: List<TargetBreakdownRow>
)

data class TargetEvaluationResult(
    val periodKey: String,
    val hkTarget: Int,
    val hkRealized: Int,
    val globalSummary: SharedAchievementResult,
    val globalBreakdown: List<TargetBreakdownRow>,
    val globalKpiSummary: List<TargetBreakdownRow>,
    val salesmanEvals: List<SalesmanTargetEval>
)

enum class TargetSettingSubTab(val label: String) {
    GLOBAL("Global"),
    SALESMAN("Salesman"),
    MANUAL_PACE("KPI & Pace")
}

object TargetSettingEngine {

    fun toEntity(config: TargetPeriodConfig): SettingConfigEntity {
        return SettingConfigEntity(
            configId = SharedRuleEngine.makeConfigId(SettingModule.TARGET, config.periodKey),
            moduleKey = SettingModule.TARGET.key,
            periodKey = config.periodKey,
            title = "Target Periode ${config.periodKey}",
            isActive = true,
            payloadJson = encodeConfig(config),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun fromEntity(entity: SettingConfigEntity): TargetPeriodConfig {
        return decodeConfig(entity.periodKey, entity.payloadJson)
    }

    fun encodeConfig(config: TargetPeriodConfig): String {
        val root = JSONObject()
        root.put("globalMode", config.globalMode.key)
        root.put("globalLevel", config.globalLevel.key)
        root.put("globalAll", config.globalAll)
        root.put("globalDivisi", mapToJson(config.globalDivisi))
        root.put("globalSubbrand", mapToJson(config.globalSubbrand))
        root.put("globalProduk", mapToJson(config.globalProduk))
        root.put("salesmanLevel", config.salesmanLevel.key)

        val kpiArr = JSONArray()
        config.manualKpis.forEach { kpiArr.put(it) }
        root.put("manualKpis", kpiArr)

        val smObj = JSONObject()
        for ((sm, sc) in config.salesmen) {
            val item = JSONObject()
            item.put("omsetTotal", sc.omsetTotal)
            item.put("omsetByDivisi", mapToJson(sc.omsetByDivisi))
            item.put("omsetBySubbrand", mapToJson(sc.omsetBySubbrand))
            item.put("omsetByProduk", mapToJson(sc.omsetByProduk))
            item.put("ecTarget", sc.ecTarget)
            if (sc.oaTarget != null) item.put("oaTarget", sc.oaTarget)
            item.put("iptTarget", sc.iptTarget)
            item.put("manualTargets", mapToJson(sc.manualTargets))
            item.put("manualActuals", mapToJson(sc.manualActuals))
            smObj.put(sm, item)
        }
        root.put("salesmen", smObj)
        return root.toString()
    }

    fun decodeConfig(periodKey: String, jsonText: String): TargetPeriodConfig {
        return try {
            val root = JSONObject(jsonText)
            val kpiList = ArrayList<String>()
            val arr = root.optJSONArray("manualKpis")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty() && !kpiList.contains(v)) kpiList.add(v)
                }
            }

            val smMap = LinkedHashMap<String, SalesmanTargetConfig>()
            val smObj = root.optJSONObject("salesmen")
            if (smObj != null) {
                val keys = smObj.keys()
                while (keys.hasNext()) {
                    val sm = keys.next()
                    val item = smObj.optJSONObject(sm) ?: continue
                    smMap[sm] = SalesmanTargetConfig(
                        omsetTotal = item.optDouble("omsetTotal", 0.0).takeIf { it.isFinite() } ?: 0.0,
                        omsetByDivisi = jsonToMap(item.optJSONObject("omsetByDivisi")),
                        omsetBySubbrand = jsonToMap(item.optJSONObject("omsetBySubbrand")),
                        omsetByProduk = jsonToMap(item.optJSONObject("omsetByProduk")),
                        ecTarget = item.optDouble("ecTarget", 0.0).takeIf { it.isFinite() } ?: 0.0,
                        oaTarget = if (item.has("oaTarget") && !item.isNull("oaTarget")) {
                            item.optDouble("oaTarget", 0.0).takeIf { it.isFinite() }
                        } else null,
                        iptTarget = item.optDouble("iptTarget", 1.0).takeIf { it.isFinite() } ?: 1.0,
                        manualTargets = jsonToMap(item.optJSONObject("manualTargets")),
                        manualActuals = jsonToMap(item.optJSONObject("manualActuals"))
                    )
                }
            }

            TargetPeriodConfig(
                periodKey = periodKey,
                globalMode = TargetGlobalMode.fromKey(root.optString("globalMode")),
                globalLevel = TargetLevel.fromKey(root.optString("globalLevel")),
                globalAll = root.optDouble("globalAll", 0.0).takeIf { it.isFinite() } ?: 0.0,
                globalDivisi = jsonToMap(root.optJSONObject("globalDivisi")),
                globalSubbrand = jsonToMap(root.optJSONObject("globalSubbrand")),
                globalProduk = jsonToMap(root.optJSONObject("globalProduk")),
                salesmanLevel = TargetLevel.fromKey(root.optString("salesmanLevel")),
                manualKpis = if (arr != null) kpiList else listOf("HHT", "VIR"),
                salesmen = smMap
            )
        } catch (_: Exception) {
            TargetPeriodConfig(periodKey = periodKey)
        }
    }

    fun computeAccumulatedGlobal(config: TargetPeriodConfig): Map<TargetLevel, Map<String, Double>> {
        var totalAll = 0.0
        val divAcc = HashMap<String, Double>()
        val subAcc = HashMap<String, Double>()
        val prodAcc = HashMap<String, Double>()

        for (sc in config.salesmen.values) {
            sc.omsetByDivisi.forEach { (k, v) -> divAcc[k] = (divAcc[k] ?: 0.0) + v }
            sc.omsetBySubbrand.forEach { (k, v) -> subAcc[k] = (subAcc[k] ?: 0.0) + v }
            sc.omsetByProduk.forEach { (k, v) -> prodAcc[k] = (prodAcc[k] ?: 0.0) + v }
            totalAll += sc.effectiveOmset(config.salesmanLevel)
        }

        return mapOf(
            TargetLevel.ALL to mapOf("ALL" to totalAll),
            TargetLevel.DIVISI to divAcc,
            TargetLevel.SUBBRAND to subAcc,
            TargetLevel.PRODUK to prodAcc
        )
    }

    fun effectiveGlobalTarget(config: TargetPeriodConfig): Double {
        return if (config.globalMode == TargetGlobalMode.ACCUMULATE) {
            computeAccumulatedGlobal(config)[TargetLevel.ALL]?.get("ALL") ?: 0.0
        } else {
            when (config.globalLevel) {
                TargetLevel.ALL -> config.globalAll
                TargetLevel.DIVISI -> config.globalDivisi.values.sum().takeIf { it > 0.0 } ?: config.globalAll
                TargetLevel.SUBBRAND -> config.globalSubbrand.values.sum().takeIf { it > 0.0 } ?: config.globalAll
                TargetLevel.PRODUK -> config.globalProduk.values.sum().takeIf { it > 0.0 } ?: config.globalAll
            }
        }
    }

    fun evaluateTargetPeriod(
        config: TargetPeriodConfig,
        allTransactions: List<TransactionEntity>,
        catalog: SharedCatalog,
        workingDaysHk: Int
    ): TargetEvaluationResult {
        val periodTx = SharedRuleEngine.filterTransactionsByScope(
            transactions = allTransactions,
            scope = SharedScopeFilter(periodKey = config.periodKey)
        )

        val safeHk = max(1, workingDaysHk)
        val globalHkDays = HashSet<String>()
        var globalActualOmset = 0.0
        val globalActualByLevel = HashMap<String, Double>()

        class SmActualAcc {
            var omset = 0.0
            val ecKeys = HashSet<String>()
            val oaKeys = HashSet<String>()
            val hkDays = HashSet<String>()
            val invoiceSkus = HashMap<String, HashSet<String>>()
            val itemOmset = HashMap<String, Double>()
        }

        val smActuals = HashMap<String, SmActualAcc>()

        for (r in periodTx) {
            val signedAmt = SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
            globalActualOmset += signedAmt

            val gKey = when (config.globalLevel) {
                TargetLevel.ALL -> "ALL"
                TargetLevel.DIVISI -> r.divisi.ifBlank { "—" }
                TargetLevel.SUBBRAND -> r.subbrand.ifBlank { "—" }
                TargetLevel.PRODUK -> r.product.ifBlank { "—" }
            }
            globalActualByLevel[gKey] = (globalActualByLevel[gKey] ?: 0.0) + signedAmt

            if (r.tt == "F" && r.day.isNotBlank()) {
                globalHkDays.add(r.day)
            }

            val sm = r.salesman.trim()
            if (sm.isNotEmpty() && sm != "—") {
                val acc = smActuals.getOrPut(sm) { SmActualAcc() }
                acc.omset += signedAmt
                if (config.salesmanLevel != TargetLevel.ALL) {
                    val sKey = when (config.salesmanLevel) {
                        TargetLevel.DIVISI -> r.divisi.ifBlank { "—" }
                        TargetLevel.SUBBRAND -> r.subbrand.ifBlank { "—" }
                        TargetLevel.PRODUK -> r.product.ifBlank { "—" }
                        TargetLevel.ALL -> "ALL"
                    }
                    acc.itemOmset[sKey] = (acc.itemOmset[sKey] ?: 0.0) + signedAmt
                }
                if (r.tt == "F") {
                    if (r.day.isNotBlank()) acc.hkDays.add(r.day)
                    if (r.outletKey.isNotBlank()) {
                        acc.oaKeys.add(r.outletKey)
                        if (r.day.isNotBlank()) acc.ecKeys.add("${r.day}|${r.outletKey}")
                    }
                    val inv = r.invoice.trim()
                    if (inv.isNotEmpty()) {
                        val skus = acc.invoiceSkus.getOrPut(inv) { HashSet() }
                        val skuKey = SharedRuleEngine.skuKeyFor(r)
                        if (skuKey.isNotEmpty()) skus.add(skuKey)
                    }
                }
            }
        }

        val globalHkReal = globalHkDays.size
        val globalTarget = effectiveGlobalTarget(config)
        val globalSummary = SharedRuleEngine.computeAchievement(
            target = globalTarget,
            actual = globalActualOmset,
            hkTarget = safeHk,
            hkRealized = globalHkReal,
            isDailyMetric = false
        )

        // Global level breakdown rows
        val globalTargetMap: Map<String, Double> = if (config.globalMode == TargetGlobalMode.ACCUMULATE) {
            computeAccumulatedGlobal(config)[config.globalLevel].orEmpty()
        } else {
            config.globalMapFor(config.globalLevel)
        }

        val globalKeys = LinkedHashSet<String>()
        if (config.globalLevel == TargetLevel.ALL) {
            globalKeys.add("ALL")
        } else {
            globalKeys.addAll(globalTargetMap.keys)
            globalKeys.addAll(globalActualByLevel.keys)
            when (config.globalLevel) {
                TargetLevel.DIVISI -> globalKeys.addAll(catalog.divisi)
                TargetLevel.SUBBRAND -> globalKeys.addAll(catalog.subbrands)
                TargetLevel.PRODUK -> globalKeys.addAll(catalog.products.map { it.name })
                TargetLevel.ALL -> Unit
            }
            globalKeys.remove("ALL")
        }

        val globalBreakdown = globalKeys.sorted().map { key ->
            val tgt = globalTargetMap[key] ?: 0.0
            val act = if (key == "ALL") globalActualOmset else (globalActualByLevel[key] ?: 0.0)
            TargetBreakdownRow(
                key = key,
                label = if (key == "ALL") "TOTAL OMSET" else key,
                unit = SharedMetricUnit.RP,
                achievement = SharedRuleEngine.computeAchievement(tgt, act, safeHk, globalHkReal)
            )
        }.sortedByDescending { max(it.achievement.target, it.achievement.actual) }

        // Per-salesman evaluations
        val allSalesmenNames = LinkedHashSet<String>()
        catalog.salesmen.forEach { allSalesmenNames.add(it.name) }
        allSalesmenNames.addAll(config.salesmen.keys)
        allSalesmenNames.addAll(smActuals.keys)
        val catalogBySm = catalog.salesmen.associateBy { it.name }

        var sumTgtEc = 0.0
        var sumActEc = 0.0
        var sumTgtOa = 0.0
        var sumActOa = 0.0
        var sumTgtIpt = 0.0
        var sumActIpt = 0.0
        val sumManualTgt = HashMap<String, Double>()
        val sumManualAct = HashMap<String, Double>()

        val salesmanEvals = allSalesmenNames.sorted().map { sm ->
            val cat = catalogBySm[sm]
            val dmpCount = cat?.dmpCount ?: 0
            val rayon = cat?.rayon ?: "—"
            val sc = config.salesmen[sm] ?: SalesmanTargetConfig()
            val acc = smActuals[sm] ?: SmActualAcc()
            val smHkReal = acc.hkDays.size

            val smTotalTarget = sc.effectiveOmset(config.salesmanLevel)
            val omsetTotalEval = SharedRuleEngine.computeAchievement(
                target = smTotalTarget,
                actual = acc.omset,
                hkTarget = safeHk,
                hkRealized = smHkReal
            )

            val omsetBreakdown = if (config.salesmanLevel == TargetLevel.ALL) {
                emptyList()
            } else {
                val tMap = sc.omsetMapFor(config.salesmanLevel)
                val itemKeys = (tMap.keys + acc.itemOmset.keys).sorted()
                itemKeys.map { k ->
                    TargetBreakdownRow(
                        key = k,
                        label = k,
                        unit = SharedMetricUnit.RP,
                        achievement = SharedRuleEngine.computeAchievement(
                            target = tMap[k] ?: 0.0,
                            actual = acc.itemOmset[k] ?: 0.0,
                            hkTarget = safeHk,
                            hkRealized = smHkReal
                        )
                    )
                }
            }

            val actualEc = if (smHkReal > 0) acc.ecKeys.size.toDouble() / smHkReal.toDouble() else 0.0
            val actualOa = acc.oaKeys.size.toDouble()
            val totalSkus = acc.invoiceSkus.values.sumOf { it.size }
            val actualIpt = if (acc.invoiceSkus.isNotEmpty()) totalSkus.toDouble() / acc.invoiceSkus.size.toDouble() else 0.0

            val targetOa = sc.oaTarget ?: dmpCount.toDouble()
            val ecEval = SharedRuleEngine.computeAchievement(sc.ecTarget, actualEc, safeHk, smHkReal, isDailyMetric = true)
            val oaEval = SharedRuleEngine.computeAchievement(targetOa, actualOa, safeHk, smHkReal, isDailyMetric = false)
            val iptEval = SharedRuleEngine.computeAchievement(sc.iptTarget, actualIpt, safeHk, smHkReal, isDailyMetric = true)

            sumTgtEc += sc.ecTarget
            sumActEc += actualEc
            sumTgtOa += targetOa
            sumActOa += actualOa
            sumTgtIpt += sc.iptTarget
            sumActIpt += actualIpt

            val manualEvals = config.manualKpis.map { kpi ->
                val mTgt = sc.manualTargets[kpi] ?: 0.0
                val mAct = sc.manualActuals[kpi] ?: 0.0
                sumManualTgt[kpi] = (sumManualTgt[kpi] ?: 0.0) + mTgt
                sumManualAct[kpi] = (sumManualAct[kpi] ?: 0.0) + mAct
                TargetBreakdownRow(
                    key = kpi,
                    label = kpi,
                    unit = SharedMetricUnit.NUMBER,
                    achievement = SharedRuleEngine.computeAchievement(mTgt, mAct, safeHk, smHkReal),
                    isManualKpi = true
                )
            }

            SalesmanTargetEval(
                salesman = sm,
                rayon = rayon,
                dmpCount = dmpCount,
                hkRealized = smHkReal,
                omsetTotal = omsetTotalEval,
                omsetBreakdown = omsetBreakdown,
                ecEval = ecEval,
                oaEval = oaEval,
                iptEval = iptEval,
                manualEvals = manualEvals
            )
        }.sortedByDescending { max(it.omsetTotal.target, it.omsetTotal.actual) }

        val smCount = max(1, salesmanEvals.size).toDouble()
        val globalKpis = buildList {
            add(
                TargetBreakdownRow(
                    key = "ec",
                    label = "Avg EC (Call/HK)",
                    unit = SharedMetricUnit.EC,
                    achievement = SharedRuleEngine.computeAchievement(
                        sumTgtEc / smCount,
                        sumActEc / smCount,
                        safeHk,
                        globalHkReal,
                        isDailyMetric = true
                    )
                )
            )
            add(
                TargetBreakdownRow(
                    key = "oa",
                    label = "Total OA (Outlet Aktif)",
                    unit = SharedMetricUnit.OA,
                    achievement = SharedRuleEngine.computeAchievement(sumTgtOa, sumActOa, safeHk, globalHkReal)
                )
            )
            add(
                TargetBreakdownRow(
                    key = "ipt",
                    label = "Avg IPT (Item/Trx)",
                    unit = SharedMetricUnit.IPT,
                    achievement = SharedRuleEngine.computeAchievement(
                        sumTgtIpt / smCount,
                        sumActIpt / smCount,
                        safeHk,
                        globalHkReal,
                        isDailyMetric = true
                    )
                )
            )
            for (kpi in config.manualKpis) {
                add(
                    TargetBreakdownRow(
                        key = kpi,
                        label = "Total $kpi",
                        unit = SharedMetricUnit.NUMBER,
                        achievement = SharedRuleEngine.computeAchievement(
                            sumManualTgt[kpi] ?: 0.0,
                            sumManualAct[kpi] ?: 0.0,
                            safeHk,
                            globalHkReal
                        ),
                        isManualKpi = true
                    )
                )
            }
        }

        return TargetEvaluationResult(
            periodKey = config.periodKey,
            hkTarget = safeHk,
            hkRealized = globalHkReal,
            globalSummary = globalSummary,
            globalBreakdown = globalBreakdown,
            globalKpiSummary = globalKpis,
            salesmanEvals = salesmanEvals
        )
    }

    /**
     * Auto-isi baseline target (+10% dari realisasi periode atau rata-rata historis) agar setup cepat.
     */
    fun autoSeedFromTransactions(
        current: TargetPeriodConfig,
        allTransactions: List<TransactionEntity>,
        catalog: SharedCatalog,
        growthFactor: Double = 1.10
    ): TargetPeriodConfig {
        val periodTx = SharedRuleEngine.filterTransactionsByScope(
            allTransactions,
            SharedScopeFilter(periodKey = current.periodKey)
        )
        val sourceTx = periodTx.ifEmpty { allTransactions }
        if (sourceTx.isEmpty()) return current

        val periodCount = max(1, sourceTx.map { SharedRuleEngine.extractPeriodKeyFromTx(it) }.distinct().size).toDouble()
        val scale = growthFactor / periodCount

        val divMap = HashMap<String, Double>()
        val subMap = HashMap<String, Double>()
        val prodMap = HashMap<String, Double>()
        val smOmset = HashMap<String, Double>()
        val smDiv = HashMap<String, MutableMap<String, Double>>()
        val smSub = HashMap<String, MutableMap<String, Double>>()
        val smProd = HashMap<String, MutableMap<String, Double>>()
        val smEcDays = HashMap<String, HashSet<String>>()
        val smEcCalls = HashMap<String, HashSet<String>>()

        var totalOmset = 0.0
        for (r in sourceTx) {
            val amt = SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
            totalOmset += amt
            if (r.divisi.isNotBlank() && r.divisi != "—") divMap[r.divisi] = (divMap[r.divisi] ?: 0.0) + amt
            if (r.subbrand.isNotBlank() && r.subbrand != "—") subMap[r.subbrand] = (subMap[r.subbrand] ?: 0.0) + amt
            if (r.product.isNotBlank() && r.product != "—") prodMap[r.product] = (prodMap[r.product] ?: 0.0) + amt

            val sm = r.salesman.trim()
            if (sm.isNotEmpty() && sm != "—") {
                smOmset[sm] = (smOmset[sm] ?: 0.0) + amt
                if (r.divisi.isNotBlank() && r.divisi != "—") {
                    val m = smDiv.getOrPut(sm) { HashMap() }
                    m[r.divisi] = (m[r.divisi] ?: 0.0) + amt
                }
                if (r.subbrand.isNotBlank() && r.subbrand != "—") {
                    val m = smSub.getOrPut(sm) { HashMap() }
                    m[r.subbrand] = (m[r.subbrand] ?: 0.0) + amt
                }
                if (r.product.isNotBlank() && r.product != "—") {
                    val m = smProd.getOrPut(sm) { HashMap() }
                    m[r.product] = (m[r.product] ?: 0.0) + amt
                }
                if (r.tt == "F" && r.day.isNotBlank()) {
                    smEcDays.getOrPut(sm) { HashSet() }.add(r.day)
                    if (r.outletKey.isNotBlank()) {
                        smEcCalls.getOrPut(sm) { HashSet() }.add("${r.day}|${r.outletKey}")
                    }
                }
            }
        }

        fun roundRp(v: Double): Double = round(max(0.0, v * scale) / 100_000.0) * 100_000.0

        val dmpBySm = catalog.salesmen.associate { it.name to it.dmpCount }
        val newSalesmen = LinkedHashMap<String, SalesmanTargetConfig>()
        val allSm = (catalog.salesmen.map { it.name } + smOmset.keys).distinct().sorted()
        for (sm in allSm) {
            val prev = current.salesmen[sm] ?: SalesmanTargetConfig()
            val days = max(1, smEcDays[sm]?.size ?: 1)
            val avgEc = (smEcCalls[sm]?.size ?: 0).toDouble() / days.toDouble()
            val seedEc = max(5.0, round(avgEc * 1.05))
            val seedOa = dmpBySm[sm]?.takeIf { it > 0 }?.toDouble() ?: prev.oaTarget
            newSalesmen[sm] = prev.copy(
                omsetTotal = roundRp(smOmset[sm] ?: 0.0),
                omsetByDivisi = smDiv[sm]?.mapValues { roundRp(it.value) }.orEmpty(),
                omsetBySubbrand = smSub[sm]?.mapValues { roundRp(it.value) }.orEmpty(),
                omsetByProduk = smProd[sm]?.mapValues { roundRp(it.value) }.orEmpty(),
                ecTarget = seedEc,
                oaTarget = seedOa,
                iptTarget = if (prev.iptTarget > 0.0) prev.iptTarget else 2.5
            )
        }

        return current.copy(
            globalAll = roundRp(totalOmset),
            globalDivisi = divMap.mapValues { roundRp(it.value) },
            globalSubbrand = subMap.mapValues { roundRp(it.value) },
            globalProduk = prodMap.mapValues { roundRp(it.value) },
            salesmen = newSalesmen
        )
    }

    private fun mapToJson(map: Map<String, Double>): JSONObject {
        val obj = JSONObject()
        for ((k, v) in map) {
            if (v.isFinite()) obj.put(k, v)
        }
        return obj
    }

    private fun jsonToMap(obj: JSONObject?): Map<String, Double> {
        if (obj == null) return emptyMap()
        val result = LinkedHashMap<String, Double>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optDouble(k, 0.0)
            if (v.isFinite()) result[k] = v
        }
        return result
    }
}
