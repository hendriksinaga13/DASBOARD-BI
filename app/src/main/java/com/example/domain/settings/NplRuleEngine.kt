package com.example.domain.settings

import com.example.data.local.OutletMasterEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import org.json.JSONArray
import org.json.JSONObject

/**
 * Konfigurasi murni New Produk Launching (NPL):
 * Memantau 3 pilar utama: Distribusi Toko Baru (OA), Repeat Order (RO >= 2 faktur), dan Volume Karton.
 */
data class NplRule(
    val id: String = "NPL-${UUID.randomUUID().toString().take(8).uppercase()}",
    val name: String = "",
    val startDate: String = todayIso(),
    val endDate: String = todayIso(),
    val salesman: String = "", // "" = Semua Salesman
    val divisi: Set<String> = emptySet(),
    val subbrands: Set<String> = emptySet(),
    val products: Set<String> = emptySet(),
    val targetOa: Int = 0,
    val targetRepeatOrder: Int = 0,
    val targetCarton: Double = 0.0,
    val minCartonPerOutlet: Double = 0.0, // Opsional batas minimal karton agar outlet dihitung sah distribusi
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

data class NplSalesmanBreakdown(
    val salesman: String,
    val rayon: String,
    val dmpCount: Int,
    val actualOa: Int,
    val repeatOrderOutlets: Int,
    val actualCarton: Double,
    val coveragePct: Double
)

enum class NplTrendMode(val label: String) {
    MONTHLY("Bulanan"),
    CUMULATIVE("Kumulatif")
}

data class NplMonthlyTrendPoint(
    val monthKey: String,
    val monthLabel: String,
    val monthlyOa: Int,
    val monthlyRepeatOrder: Int,
    val monthlyCarton: Double,
    val monthlyOmset: Double,
    val cumulativeOa: Int,
    val cumulativeRepeatOrder: Int,
    val cumulativeCarton: Double,
    val cumulativeOmset: Double
) {
    fun oa(mode: NplTrendMode): Int = if (mode == NplTrendMode.MONTHLY) monthlyOa else cumulativeOa

    fun repeatOrder(mode: NplTrendMode): Int =
        if (mode == NplTrendMode.MONTHLY) monthlyRepeatOrder else cumulativeRepeatOrder

    fun carton(mode: NplTrendMode): Double =
        if (mode == NplTrendMode.MONTHLY) monthlyCarton else cumulativeCarton

    fun omset(mode: NplTrendMode): Double =
        if (mode == NplTrendMode.MONTHLY) monthlyOmset else cumulativeOmset

    fun repeatRatePct(mode: NplTrendMode): Double {
        val currentOa = oa(mode)
        return if (currentOa > 0) (repeatOrder(mode).toDouble() / currentOa.toDouble()) * 100.0 else 0.0
    }
}

data class NplRuleEvaluation(
    val rule: NplRule,
    val hkRealized: Int,
    val targetHk: Int,
    val dmpCount: Int,
    val actualOa: Int,
    val coverageDmpPct: Double,
    val remainingDmpOutlets: Int,
    val actualRepeatOrder: Int,
    val repeatRatePct: Double,
    val actualCarton: Double,
    val actualOmset: Double,
    val oaAchievement: SharedAchievementResult,
    val repeatAchievement: SharedAchievementResult,
    val cartonAchievement: SharedAchievementResult,
    val overallPct: Double,
    val overallBand: AchievementBand,
    val salesmanBreakdowns: List<NplSalesmanBreakdown>,
    val monthlyTrend: List<NplMonthlyTrendPoint> = emptyList()
)

object NplRuleEngine {

    private const val RULE_ID_PREFIX = "NPL::RULE::"

    fun isNplRuleEntity(entity: SettingConfigEntity): Boolean {
        return entity.moduleKey == SettingModule.NPL.key &&
            entity.configId.startsWith(RULE_ID_PREFIX)
    }

    fun toEntity(rule: NplRule): SettingConfigEntity {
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
            put("targetOa", rule.targetOa)
            put("targetRepeatOrder", rule.targetRepeatOrder)
            put("targetCarton", rule.targetCarton)
            put("minCartonPerOutlet", rule.minCartonPerOutlet)
        }
        return SettingConfigEntity(
            configId = "$RULE_ID_PREFIX${rule.id}",
            moduleKey = SettingModule.NPL.key,
            periodKey = periodKey,
            title = rule.name.ifBlank { "New Produk Launching" },
            isActive = rule.isActive,
            startDate = rule.startDate,
            endDate = rule.endDate,
            payloadJson = payload.toString(),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun fromEntity(entity: SettingConfigEntity): NplRule? {
        if (!isNplRuleEntity(entity)) return null
        return try {
            val obj = JSONObject(entity.payloadJson)
            NplRule(
                id = obj.optString("id").ifBlank { entity.configId.removePrefix(RULE_ID_PREFIX) },
                name = obj.optString("name", entity.title),
                startDate = obj.optString("startDate", entity.startDate),
                endDate = obj.optString("endDate", entity.endDate),
                salesman = obj.optString("salesman", ""),
                divisi = jsonSet(obj.optJSONArray("divisi")),
                subbrands = jsonSet(obj.optJSONArray("subbrands")),
                products = jsonSet(obj.optJSONArray("products")),
                targetOa = obj.optInt("targetOa", 0),
                targetRepeatOrder = obj.optInt("targetRepeatOrder", 0),
                targetCarton = obj.optDouble("targetCarton", 0.0).takeIf { it.isFinite() } ?: 0.0,
                minCartonPerOutlet = obj.optDouble("minCartonPerOutlet", 0.0).takeIf { it.isFinite() } ?: 0.0,
                isActive = entity.isActive,
                updatedAt = entity.updatedAt
            )
        } catch (_: Exception) {
            null
        }
    }

    fun evaluateRule(
        rule: NplRule,
        allTransactions: List<TransactionEntity>,
        masterOutlets: List<OutletMasterEntity>,
        catalog: SharedCatalog,
        hkConfig: HkCalendarConfig,
        activeTargetRules: List<TargetRule> = emptyList()
    ): NplRuleEvaluation {
        val hkSummary = HkCalendarEngine.calculateRange(rule.startDate, rule.endDate, hkConfig)
        val targetHk = max(1, hkSummary.workingDays)

        val resolvedTargets = TargetRuleEngine.resolveEffectiveNplTargets(rule, activeTargetRules)
        val effectiveRule = if (resolvedTargets.isFromTargetSetting) {
            rule.copy(
                targetOa = resolvedTargets.targetOa,
                targetRepeatOrder = resolvedTargets.targetRepeatOrder,
                targetCarton = resolvedTargets.targetCarton
            )
        } else {
            rule
        }

        val matched = SharedRuleEngine.filterTransactionsByScope(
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

        val activeLbpSalesmen = HashSet<String>()
        for (r in allTransactions) {
            val sm = r.salesman.trim()
            if (sm.isNotEmpty() && sm != "—") activeLbpSalesmen.add(sm)
        }

        val dmpPerSalesman = HashMap<String, Int>()
        val seenDmp = HashSet<String>()
        for (o in masterOutlets) {
            val key = o.outletNo.trim().ifEmpty { o.outlet.trim() }
            if (key.isEmpty() || !seenDmp.add(key)) continue
            val sm = o.salesman.trim()
            val matchSm = if (rule.salesman.isNotBlank()) {
                sm.equals(rule.salesman, ignoreCase = true)
            } else {
                activeLbpSalesmen.isEmpty() || activeLbpSalesmen.contains(sm)
            }
            if (matchSm && sm.isNotEmpty()) {
                dmpPerSalesman[sm] = (dmpPerSalesman[sm] ?: 0) + 1
            }
        }
        val totalDmp = dmpPerSalesman.values.sum()

        var actualOmset = 0.0
        var actualCarton = 0.0
        val hkDays = HashSet<String>()
        val outletCarton = HashMap<String, Double>()
        val outletInvoices = HashMap<String, HashSet<String>>()
        val outletSalesman = HashMap<String, String>()

        for (r in matched) {
            actualOmset += SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
            if (r.netCarton.isFinite()) actualCarton += r.netCarton
            if (r.tt != "F") continue

            val day = r.day.trim()
            if (day.isNotEmpty()) hkDays.add(day)
            val oKey = r.outletKey.trim()
            if (oKey.isEmpty()) continue

            val ctn = if (r.netCarton.isFinite()) abs(r.netCarton) else 0.0
            outletCarton[oKey] = (outletCarton[oKey] ?: 0.0) + ctn
            val inv = r.invoice.trim()
            if (inv.isNotEmpty()) {
                outletInvoices.getOrPut(oKey) { HashSet() }.add(inv)
            }
            if (!outletSalesman.containsKey(oKey) && r.salesman.isNotBlank()) {
                outletSalesman[oKey] = r.salesman.trim()
            }
        }

        val qualifiedOutlets = outletCarton.entries
            .filter { it.value >= rule.minCartonPerOutlet }
            .map { it.key }
            .toSet()

        val actualOa = qualifiedOutlets.size
        val actualRo = qualifiedOutlets.count { (outletInvoices[it]?.size ?: 0) >= 2 }
        val hkReal = hkDays.size
        val coverageDmpPct = if (totalDmp > 0) (actualOa.toDouble() / totalDmp.toDouble()) * 100.0 else 0.0
        val remainingDmp = max(totalDmp - actualOa, 0)
        val repeatRatePct = if (actualOa > 0) (actualRo.toDouble() / actualOa.toDouble()) * 100.0 else 0.0

        val oaAch = SharedRuleEngine.computeAchievement(
            target = effectiveRule.targetOa.toDouble(),
            actual = actualOa.toDouble(),
            hkTarget = targetHk,
            hkRealized = hkReal
        )
        val roAch = SharedRuleEngine.computeAchievement(
            target = effectiveRule.targetRepeatOrder.toDouble(),
            actual = actualRo.toDouble(),
            hkTarget = targetHk,
            hkRealized = hkReal
        )
        val ctnAch = SharedRuleEngine.computeAchievement(
            target = effectiveRule.targetCarton,
            actual = actualCarton,
            hkTarget = targetHk,
            hkRealized = hkReal
        )

        val scoredPcts = ArrayList<Double>(3)
        if (effectiveRule.targetOa > 0) scoredPcts.add(oaAch.pct)
        if (effectiveRule.targetRepeatOrder > 0) scoredPcts.add(roAch.pct)
        if (effectiveRule.targetCarton > 0.0) scoredPcts.add(ctnAch.pct)
        val overallPct = if (scoredPcts.isNotEmpty()) scoredPcts.average() else coverageDmpPct
        val overallBand = when {
            overallPct >= 100.0 -> AchievementBand.ACHIEVED
            overallPct >= 85.0 -> AchievementBand.ON_TRACK
            else -> AchievementBand.BEHIND
        }

        // Breakdown per salesman
        val catalogByName = catalog.salesmen.associateBy { it.name }
        val smSet = LinkedHashSet<String>()
        if (rule.salesman.isNotBlank()) {
            smSet.add(rule.salesman)
        } else {
            outletSalesman.values.forEach { smSet.add(it) }
            dmpPerSalesman.keys.forEach { smSet.add(it) }
        }

        val breakdowns = smSet.map { sm ->
            val smOutlets = qualifiedOutlets.filter { outletSalesman[it] == sm }
            val smOa = smOutlets.size
            val smRo = smOutlets.count { (outletInvoices[it]?.size ?: 0) >= 2 }
            val smCtn = smOutlets.sumOf { outletCarton[it] ?: 0.0 }
            val smDmp = dmpPerSalesman[sm] ?: catalogByName[sm]?.dmpCount ?: 0
            val smCov = if (smDmp > 0) (smOa.toDouble() / smDmp.toDouble()) * 100.0 else 0.0
            NplSalesmanBreakdown(
                salesman = sm,
                rayon = catalogByName[sm]?.rayon ?: "—",
                dmpCount = smDmp,
                actualOa = smOa,
                repeatOrderOutlets = smRo,
                actualCarton = smCtn,
                coveragePct = smCov
            )
        }.sortedWith(
            compareByDescending<NplSalesmanBreakdown> { it.actualOa }
                .thenByDescending { it.repeatOrderOutlets }
                .thenByDescending { it.actualCarton }
        )

        val monthlyTrend = buildMonthlyTrend(rule = rule, matched = matched)

        return NplRuleEvaluation(
            rule = effectiveRule,
            hkRealized = hkReal,
            targetHk = targetHk,
            dmpCount = totalDmp,
            actualOa = actualOa,
            coverageDmpPct = coverageDmpPct,
            remainingDmpOutlets = remainingDmp,
            actualRepeatOrder = actualRo,
            repeatRatePct = repeatRatePct,
            actualCarton = actualCarton,
            actualOmset = actualOmset,
            oaAchievement = oaAch,
            repeatAchievement = roAch,
            cartonAchievement = ctnAch,
            overallPct = overallPct,
            overallBand = overallBand,
            salesmanBreakdowns = breakdowns,
            monthlyTrend = monthlyTrend
        )
    }

    fun aggregateMonthlyTrend(evaluations: List<NplRuleEvaluation>): List<NplMonthlyTrendPoint> {
        if (evaluations.isEmpty()) return emptyList()
        if (evaluations.size == 1) return evaluations.first().monthlyTrend

        val allMonthKeys = sortedSetOf<String>()
        val evalMaps = evaluations.map { ev ->
            val map = LinkedHashMap<String, NplMonthlyTrendPoint>(ev.monthlyTrend.size)
            for (pt in ev.monthlyTrend) {
                allMonthKeys.add(pt.monthKey)
                map[pt.monthKey] = pt
            }
            ev to map
        }
        if (allMonthKeys.isEmpty()) return emptyList()

        return allMonthKeys.map { monthKey ->
            var sumMonthlyOa = 0
            var sumMonthlyRo = 0
            var sumMonthlyCtn = 0.0
            var sumMonthlyOmset = 0.0

            var sumCumOa = 0
            var sumCumRo = 0
            var sumCumCtn = 0.0
            var sumCumOmset = 0.0

            for ((ev, ptMap) in evalMaps) {
                val exact = ptMap[monthKey]
                if (exact != null) {
                    sumMonthlyOa += exact.monthlyOa
                    sumMonthlyRo += exact.monthlyRepeatOrder
                    sumMonthlyCtn += exact.monthlyCarton
                    sumMonthlyOmset += exact.monthlyOmset

                    sumCumOa += exact.cumulativeOa
                    sumCumRo += exact.cumulativeRepeatOrder
                    sumCumCtn += exact.cumulativeCarton
                    sumCumOmset += exact.cumulativeOmset
                } else {
                    // Jika proyek NPL selesai sebelum bulan ini, pertahankan capaian kumulatif terakhirnya
                    val lastBefore = ev.monthlyTrend.lastOrNull { it.monthKey < monthKey }
                    if (lastBefore != null) {
                        sumCumOa += lastBefore.cumulativeOa
                        sumCumRo += lastBefore.cumulativeRepeatOrder
                        sumCumCtn += lastBefore.cumulativeCarton
                        sumCumOmset += lastBefore.cumulativeOmset
                    }
                }
            }

            NplMonthlyTrendPoint(
                monthKey = monthKey,
                monthLabel = formatMonthLabel(monthKey),
                monthlyOa = sumMonthlyOa,
                monthlyRepeatOrder = sumMonthlyRo,
                monthlyCarton = sumMonthlyCtn,
                monthlyOmset = sumMonthlyOmset,
                cumulativeOa = sumCumOa,
                cumulativeRepeatOrder = sumCumRo,
                cumulativeCarton = sumCumCtn,
                cumulativeOmset = sumCumOmset
            )
        }
    }

    private fun buildMonthlyTrend(
        rule: NplRule,
        matched: List<TransactionEntity>
    ): List<NplMonthlyTrendPoint> {
        val rowsByMonth = LinkedHashMap<String, MutableList<TransactionEntity>>()
        val monthKeys = sortedSetOf<String>()

        for (m in enumerateMonthKeys(rule.startDate, rule.endDate)) {
            monthKeys.add(m)
        }
        for (row in matched) {
            val mk = extractMonthKey(row) ?: continue
            monthKeys.add(mk)
            rowsByMonth.getOrPut(mk) { ArrayList() }.add(row)
        }
        if (monthKeys.isEmpty()) return emptyList()

        val cumOutletCarton = HashMap<String, Double>()
        val cumOutletInvoices = HashMap<String, HashSet<String>>()
        val priorQualifiedOutlets = HashSet<String>()
        var cumCarton = 0.0
        var cumOmset = 0.0

        val points = ArrayList<NplMonthlyTrendPoint>(monthKeys.size)
        for (mk in monthKeys) {
            val monthRows = rowsByMonth[mk].orEmpty()
            var mOmset = 0.0
            var mCarton = 0.0
            val mOutletCarton = HashMap<String, Double>()
            val mOutletInvoices = HashMap<String, HashSet<String>>()

            for (r in monthRows) {
                val omset = SharedRuleEngine.extractRowMetric(r, SharedMetricUnit.RP)
                mOmset += omset
                if (r.netCarton.isFinite()) {
                    mCarton += r.netCarton
                }
                if (r.tt != "F") continue

                val oKey = r.outletKey.trim()
                if (oKey.isEmpty()) continue
                val ctn = if (r.netCarton.isFinite()) abs(r.netCarton) else 0.0
                mOutletCarton[oKey] = (mOutletCarton[oKey] ?: 0.0) + ctn
                cumOutletCarton[oKey] = (cumOutletCarton[oKey] ?: 0.0) + ctn

                val inv = r.invoice.trim()
                if (inv.isNotEmpty()) {
                    mOutletInvoices.getOrPut(oKey) { HashSet() }.add(inv)
                    cumOutletInvoices.getOrPut(oKey) { HashSet() }.add(inv)
                }
            }

            cumOmset += mOmset
            cumCarton += mCarton

            // Bulanan murni: toko yang memenuhi batas min karton di bulan M (atau toko kembali yang sudah sah)
            val mQualified = mOutletCarton.entries
                .filter { (oKey, ctn) ->
                    ctn >= rule.minCartonPerOutlet ||
                        (priorQualifiedOutlets.contains(oKey) && (cumOutletCarton[oKey] ?: 0.0) >= rule.minCartonPerOutlet)
                }
                .map { it.key }
                .toSet()

            val mOa = mQualified.size
            val mRo = mQualified.count { oKey ->
                val invCountThisMonth = mOutletInvoices[oKey]?.size ?: 0
                val isReturningBuyer = priorQualifiedOutlets.contains(oKey)
                invCountThisMonth >= 2 || isReturningBuyer
            }

            // Kumulatif launching: akumulasi sejak awal periode launching s/d bulan M
            val cumQualified = cumOutletCarton.entries
                .filter { it.value >= rule.minCartonPerOutlet }
                .map { it.key }
                .toSet()

            val cOa = cumQualified.size
            val cRo = cumQualified.count { (cumOutletInvoices[it]?.size ?: 0) >= 2 }

            priorQualifiedOutlets.addAll(cumQualified)

            points.add(
                NplMonthlyTrendPoint(
                    monthKey = mk,
                    monthLabel = formatMonthLabel(mk),
                    monthlyOa = mOa,
                    monthlyRepeatOrder = mRo,
                    monthlyCarton = mCarton,
                    monthlyOmset = mOmset,
                    cumulativeOa = cOa,
                    cumulativeRepeatOrder = cRo,
                    cumulativeCarton = cumCarton,
                    cumulativeOmset = cumOmset
                )
            )
        }
        return points
    }

    private fun extractMonthKey(row: TransactionEntity): String? {
        val day = row.day.trim()
        if (day.length >= 7 && day[4] == '-') {
            val mk = day.substring(0, 7)
            if (isValidMonthKey(mk)) return mk
        }
        val periode = row.periode.trim()
        if (periode.length >= 7 && periode[4] == '-') {
            val mk = periode.substring(0, 7)
            if (isValidMonthKey(mk)) return mk
        }
        return null
    }

    private fun enumerateMonthKeys(startDate: String, endDate: String): List<String> {
        val startMk = startDate.trim().take(7)
        val endMk = endDate.trim().take(7)
        if (!isValidMonthKey(startMk) || !isValidMonthKey(endMk)) return emptyList()

        val sy = startMk.substring(0, 4).toIntOrNull() ?: return emptyList()
        val sm = startMk.substring(5, 7).toIntOrNull() ?: return emptyList()
        val ey = endMk.substring(0, 4).toIntOrNull() ?: return emptyList()
        val em = endMk.substring(5, 7).toIntOrNull() ?: return emptyList()
        if (sm !in 1..12 || em !in 1..12) return emptyList()

        val startTotal = sy * 12 + (sm - 1)
        val endTotal = ey * 12 + (em - 1)
        if (endTotal < startTotal) return listOf(startMk)

        // Batasi aman maksimal 36 bulan agar rentang ekstrem tetap ringan dirender
        val clampedEnd = minOf(endTotal, startTotal + 35)
        val result = ArrayList<String>(clampedEnd - startTotal + 1)
        for (m in startTotal..clampedEnd) {
            val y = m / 12
            val mo = (m % 12) + 1
            result.add(String.format("%04d-%02d", y, mo))
        }
        return result
    }

    private fun isValidMonthKey(key: String): Boolean {
        if (key.length != 7 || key[4] != '-') return false
        val y = key.substring(0, 4).toIntOrNull() ?: return false
        val m = key.substring(5, 7).toIntOrNull() ?: return false
        return y in 2000..2100 && m in 1..12
    }

    private fun formatMonthLabel(monthKey: String): String {
        if (!isValidMonthKey(monthKey)) return monthKey
        val months = arrayOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
        val y = monthKey.substring(2, 4)
        val m = monthKey.substring(5, 7).toIntOrNull() ?: return monthKey
        val name = months.getOrElse(m - 1) { monthKey.substring(5, 7) }
        return "$name $y"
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
