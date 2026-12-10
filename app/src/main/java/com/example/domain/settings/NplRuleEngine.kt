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
    val salesmanBreakdowns: List<NplSalesmanBreakdown>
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
        hkConfig: HkCalendarConfig
    ): NplRuleEvaluation {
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
            target = rule.targetOa.toDouble(),
            actual = actualOa.toDouble(),
            hkTarget = targetHk,
            hkRealized = hkReal
        )
        val roAch = SharedRuleEngine.computeAchievement(
            target = rule.targetRepeatOrder.toDouble(),
            actual = actualRo.toDouble(),
            hkTarget = targetHk,
            hkRealized = hkReal
        )
        val ctnAch = SharedRuleEngine.computeAchievement(
            target = rule.targetCarton,
            actual = actualCarton,
            hkTarget = targetHk,
            hkRealized = hkReal
        )

        val scoredPcts = ArrayList<Double>(3)
        if (rule.targetOa > 0) scoredPcts.add(oaAch.pct)
        if (rule.targetRepeatOrder > 0) scoredPcts.add(roAch.pct)
        if (rule.targetCarton > 0.0) scoredPcts.add(ctnAch.pct)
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

        return NplRuleEvaluation(
            rule = rule,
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
            salesmanBreakdowns = breakdowns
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
