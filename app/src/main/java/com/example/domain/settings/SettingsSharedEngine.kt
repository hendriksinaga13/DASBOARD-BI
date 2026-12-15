package com.example.domain.settings

import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import com.example.domain.M245AnalyticsEngine
import kotlin.math.abs
import kotlin.math.max

/**
 * Modul Pengaturan Komersial M245 yang digerakkan oleh 1 Mesin Bersama (SharedRuleEngine):
 * 1 Studio KPI Dinamis (config-driven tanpa coding) + 6 modul preset standar bawaan.
 */
enum class SettingModule(
    val key: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val isImplemented: Boolean
) {
    DYNAMIC_KPI(
        key = "DYNAMIC_KPI",
        title = "Studio KPI Dinamis",
        shortTitle = "KPI Studio",
        subtitle = "Buat & ubah aturan KPI visual tanpa coding — otomatis hidup di Executive, Target, Salesman, Outlet & PNG",
        isImplemented = true
    ),
    TARGET(
        key = "TARGET",
        title = "Target Setting",
        shortTitle = "Target",
        subtitle = "Target omset global & salesman, EC/OA/IPT, KPI manual & pace HK",
        isImplemented = true
    ),
    INSENTIF(
        key = "INSENTIF",
        title = "Insentif Setting",
        shortTitle = "Insentif",
        subtitle = "Skema tier pencapaian target & bonus nominal per KPI salesman",
        isImplemented = true
    ),
    NPL(
        key = "NPL",
        title = "New Produk Launching",
        shortTitle = "NPL",
        subtitle = "Target distribusi toko baru (OA), repeat order & volume karton",
        isImplemented = true
    ),
    MUST_HAVE(
        key = "MUST_HAVE",
        title = "Must Have SKU",
        shortTitle = "Must Have",
        subtitle = "Wajib SKU/Subbrand per tipe outlet, min N dari M, Merge PCode & satuan CTN/RCG/PCS/Rp",
        isImplemented = true
    ),
    PRODUK_FOKUS(
        key = "PRODUK_FOKUS",
        title = "Produk Fokus",
        shortTitle = "Fokus",
        subtitle = "Prioritas SKU unggulan: target omset, karton, OA & kontribusi",
        isImplemented = true
    ),
    PROGRAM_BERJALAN(
        key = "PROGRAM_BERJALAN",
        title = "Program Berjalan",
        shortTitle = "Program",
        subtitle = "Skema strata diskon/cashback/hadiah & deteksi outlet lolos program",
        isImplemented = true
    );

    companion object {
        fun fromKey(key: String): SettingModule? = entries.firstOrNull { it.key == key }
    }
}

enum class SharedMetricUnit(val code: String, val label: String) {
    RP("rp", "Rp"),
    CARTON("crtn", "CTN"),
    PCS("pcs", "PCS"),
    RCG("rcg", "RCG"),
    SKU("sku", "SKU"),
    OA("oa", "OA"),
    EC("ec", "EC"),
    IPT("ipt", "IPT"),
    NUMBER("num", "Nilai")
}

enum class AchievementBand {
    ACHIEVED,  // >= 100%
    ON_TRACK,  // >= 85%
    BEHIND     // < 85%
}

data class SharedScopeFilter(
    val periodKey: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val salesmen: Set<String> = emptySet(),
    val divisi: Set<String> = emptySet(),
    val subbrands: Set<String> = emptySet(),
    val products: Set<String> = emptySet(),
    val channels: Set<String> = emptySet(),
    val outletTypes: Set<String> = emptySet(),
    val outlets: Set<String> = emptySet()
)

data class SharedTierRule(
    val min: Double,
    val max: Double?,
    val rewardValue: Double,
    val isPercent: Boolean = false
)

data class SharedAchievementResult(
    val target: Double,
    val actual: Double,
    val pct: Double,
    val gap: Double,
    val targetHarian: Double,
    val pace: Double,
    val sisaTarget: Double,
    val sisaHk: Int,
    val estPerDay: Double,
    val band: AchievementBand
)

/**
 * Hasil perhitungan standar metrik produktivitas di Mesin Bersama (TT = "F"):
 * - OA  = Jumlah outlet unik bertransaksi faktur
 * - EC  = Jumlah pasangan unik (Tanggal | Outlet) ÷ HK aktif
 * - IPT = Total SKU unik (Pcode / Produk) per faktur ÷ Jumlah faktur unik
 */
data class SharedProductivityMetrics(
    val hkRealized: Int = 0,
    val oa: Int = 0,
    val ec: Double = 0.0,
    val ipt: Double = 0.0,
    val invoiceCount: Int = 0,
    val activeSkuCount: Int = 0,
    val repeatOrderOutlets: Int = 0
)

data class SalesmanCatalogItem(
    val name: String,
    val rayon: String,
    val dmpCount: Int
)

data class ProductCatalogItem(
    val pcode: String,
    val name: String,
    val subbrand: String,
    val divisi: String,
    val kemasan: String
)

data class SharedCatalog(
    val periodKeys: List<String> = emptyList(),
    val salesmen: List<SalesmanCatalogItem> = emptyList(),
    val divisi: List<String> = emptyList(),
    val subbrands: List<String> = emptyList(),
    val products: List<ProductCatalogItem> = emptyList(),
    val divisiToSubbrands: Map<String, List<String>> = emptyMap(),
    val subbrandToProducts: Map<String, List<ProductCatalogItem>> = emptyMap(),
    val channels: List<String> = emptyList(),
    val outletTypes: List<String> = emptyList()
) {
    /**
     * Mengembalikan daftar Subrandname yang hanya termasuk dalam Divisi terpilih.
     */
    fun subbrandsForDivisi(selectedDivisi: Set<String>): List<String> {
        if (selectedDivisi.isEmpty()) return emptyList()
        val result = LinkedHashSet<String>()
        for (d in selectedDivisi) {
            divisiToSubbrands[d]?.let { result.addAll(it) }
        }
        return result.sorted()
    }

    /**
     * Mengembalikan daftar Produk turunan dari Subrandname terpilih (dan Divisi jika ada).
     */
    fun productsForSubbrands(
        selectedDivisi: Set<String>,
        selectedSubbrands: Set<String>
    ): List<ProductCatalogItem> {
        if (selectedSubbrands.isEmpty()) return emptyList()
        val result = LinkedHashMap<String, ProductCatalogItem>()
        for (sub in selectedSubbrands) {
            subbrandToProducts[sub]?.forEach { prod ->
                val matchesDiv = selectedDivisi.isEmpty() || selectedDivisi.contains(prod.divisi)
                if (matchesDiv) {
                    val key = prod.pcode.ifBlank { prod.name }
                    result[key] = prod
                }
            }
        }
        return result.values.sortedBy { it.name }
    }
}

data class SettingModuleSummary(
    val module: SettingModule,
    val configCount: Int,
    val activeCount: Int,
    val latestPeriod: String?,
    val lastUpdatedAt: Long?,
    val statusText: String
)

/**
 * Mesin Bersama (Shared Commercial Rules Engine) yang dipakai oleh seluruh 6 modul Pengaturan:
 * - Resolusi katalog master (Periode, Salesman + DMP count, Divisi, Subbrand, SKU, Channel, Tipe)
 * - Filter cakupan transaksi lintas periode/tanggal/dimensi
 * - Ekstraksi unit standar (Rp, Karton, PCS, RCG/Renceng)
 * - Evaluasi pencapaian & pace HK seragam
 * - Evaluasi tier/strata seragam (Insentif & Program Berjalan)
 */
object SharedRuleEngine {

    private val RCG_REGEX = Regex("""(?:RCG\s*/\s*|RENCENG\s+)(\d+)""", RegexOption.IGNORE_CASE)

    private val whitespaceRun = Regex("\\s+")

    fun normStr(value: String?): String {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "—" || trimmed == "-") return ""
        return trimmed.uppercase(java.util.Locale.ROOT).replace(whitespaceRun, " ")
    }

    /**
     * Identitas SKU standar per baris transaksi: prioritas Pcode, fallback nama produk ternormalisasi.
     */
    fun skuKeyFor(row: TransactionEntity): String {
        val pcode = row.pcode.trim()
        if (pcode.isNotEmpty() && pcode != "—" && pcode != "-") return pcode.uppercase()
        return normStr(row.product)
    }

    /**
     * Perhitungan standar OA, EC, dan IPT (SKU unik per faktur) untuk seluruh modul aplikasi.
     */
    fun computeProductivityMetrics(rows: List<TransactionEntity>): SharedProductivityMetrics {
        if (rows.isEmpty()) return SharedProductivityMetrics()

        val hkDays = HashSet<String>()
        val oaOutlets = HashSet<String>()
        val ecCalls = HashSet<String>()
        val invoiceSkus = HashMap<String, HashSet<String>>()
        val activeSkus = HashSet<String>()
        val outletInvoices = HashMap<String, HashSet<String>>()

        for (r in rows) {
            if (r.tt != "F") continue
            val day = r.day.trim()
            val outlet = r.outletKey.trim()
            // Blank / "-" placeholders are not real fakturs (otherwise they merge into one).
            val invoice = r.invoice.trim().takeIf { com.example.domain.M245CanonicalMath.isRealInvoice(it) }.orEmpty()
            val skuKey = skuKeyFor(r)

            if (day.isNotEmpty()) hkDays.add(day)
            if (outlet.isNotEmpty()) {
                oaOutlets.add(outlet)
                if (day.isNotEmpty()) ecCalls.add("$day|$outlet")
                if (invoice.isNotEmpty()) {
                    outletInvoices.getOrPut(outlet) { HashSet() }.add(invoice)
                }
            }
            if (skuKey.isNotEmpty()) activeSkus.add(skuKey)
            if (invoice.isNotEmpty()) {
                val skus = invoiceSkus.getOrPut(invoice) { HashSet() }
                if (skuKey.isNotEmpty()) skus.add(skuKey)
            }
        }

        val hkReal = hkDays.size
        val ec = if (hkReal > 0) ecCalls.size.toDouble() / hkReal.toDouble() else 0.0
        val totalUniqueSkuAcrossInvoices = invoiceSkus.values.sumOf { it.size }
        val ipt = if (invoiceSkus.isNotEmpty()) {
            totalUniqueSkuAcrossInvoices.toDouble() / invoiceSkus.size.toDouble()
        } else {
            0.0
        }

        return SharedProductivityMetrics(
            hkRealized = hkReal,
            oa = oaOutlets.size,
            ec = ec,
            ipt = ipt,
            invoiceCount = invoiceSkus.size,
            activeSkuCount = activeSkus.size,
            repeatOrderOutlets = outletInvoices.values.count { it.size >= 2 }
        )
    }

    fun makeConfigId(module: SettingModule, periodKey: String, suffix: String = ""): String {
        val cleanPeriod = periodKey.trim().ifEmpty { "GLOBAL" }
        return if (suffix.isBlank()) {
            "${module.key}::$cleanPeriod"
        } else {
            "${module.key}::${cleanPeriod}::${suffix.trim()}"
        }
    }

    fun extractPeriodKeyFromTx(row: TransactionEntity): String {
        val day = row.day.trim()
        if (day.length >= 7 && day[4] == '-') {
            return day.substring(0, 7)
        }
        return row.periode.trim()
    }

    fun buildCatalog(
        transactions: List<TransactionEntity>,
        masterOutlets: List<OutletMasterEntity>,
        savedConfigs: List<SettingConfigEntity>,
        productMaster: List<ProductMasterEntity> = emptyList()
    ): SharedCatalog {
        val periodSet = LinkedHashSet<String>()
        val salesmanRayon = HashMap<String, String>()
        val activeLbpSalesmen = HashSet<String>()
        val divisiSet = HashSet<String>()
        val subbrandSet = HashSet<String>()
        val productMap = LinkedHashMap<String, ProductCatalogItem>()
        val channelSet = HashSet<String>()
        val outletTypeSet = HashSet<String>()

        val divisiSubMap = HashMap<String, HashSet<String>>()
        val subProdMap = HashMap<String, LinkedHashMap<String, ProductCatalogItem>>()

        // Resolve best descriptive subrandname per product key across transactions & product master
        // so code-like subbrand strings ("0102", "SB01") never override readable subrandname values.
        val bestSubbrandByKey = HashMap<String, String>()
        for (r in transactions) {
            val prodName = r.product.trim()
            val key = r.pcode.trim().ifEmpty { prodName }
            if (key.isEmpty() || key == "—") continue
            val sub = r.subbrand.trim()
            if (sub.isNotEmpty() && sub != "—") {
                val existing = bestSubbrandByKey[key]
                bestSubbrandByKey[key] = if (existing == null) sub else preferSubbrandName(existing, sub)
            }
        }
        for (p in productMaster) {
            val prodName = p.productName.trim()
            val key = p.pcode.trim().ifEmpty { prodName }
            if (key.isEmpty() || key == "—") continue
            val sub = p.subbrand.trim()
            if (sub.isNotEmpty() && sub != "—") {
                val existing = bestSubbrandByKey[key]
                bestSubbrandByKey[key] = if (existing == null) sub else preferSubbrandName(existing, sub)
            }
        }

        for (r in transactions) {
            val pk = extractPeriodKeyFromTx(r)
            if (pk.isNotBlank()) periodSet.add(pk)

            val sm = r.salesman.trim()
            if (sm.isNotEmpty() && sm != "—") {
                activeLbpSalesmen.add(sm)
                if (!salesmanRayon.containsKey(sm) && r.rayon.isNotBlank() && r.rayon != "—") {
                    salesmanRayon[sm] = r.rayon.trim()
                }
            }

            val prodName = r.product.trim()
            val key = r.pcode.trim().ifEmpty { prodName }
            val div = r.divisi.trim()
            val rawSub = r.subbrand.trim()
            val sub = bestSubbrandByKey[key]?.takeIf { it.isNotEmpty() && it != "—" } ?: rawSub
            if (div.isNotEmpty() && div != "—") {
                divisiSet.add(div)
                if (sub.isNotEmpty() && sub != "—") {
                    divisiSubMap.getOrPut(div) { HashSet() }.add(sub)
                }
            }
            if (sub.isNotEmpty() && sub != "—") subbrandSet.add(sub)
            if (r.channel.isNotBlank() && r.channel != "—") channelSet.add(r.channel.trim())
            if (r.tipe.isNotBlank() && r.tipe != "—") outletTypeSet.add(normStr(r.tipe))

            if (prodName.isNotEmpty() && prodName != "—") {
                val prodItem = ProductCatalogItem(
                    pcode = r.pcode.trim(),
                    name = prodName,
                    subbrand = sub,
                    divisi = div,
                    kemasan = r.kemasan.trim()
                )
                if (!productMap.containsKey(key)) {
                    productMap[key] = prodItem
                }
                if (sub.isNotEmpty() && sub != "—") {
                    val pm = subProdMap.getOrPut(sub) { LinkedHashMap() }
                    if (!pm.containsKey(key)) pm[key] = prodItem
                }
            }
        }

        // Merge imported Master Data Produk (product_master) so SKUs are available even before LBP upload
        for (p in productMaster) {
            val prodName = p.productName.trim()
            if (prodName.isEmpty() || prodName == "—") continue
            val key = p.pcode.trim().ifEmpty { prodName }
            val div = p.divisi.trim()
            val rawSub = p.subbrand.trim()
            val sub = bestSubbrandByKey[key]?.takeIf { it.isNotEmpty() && it != "—" } ?: rawSub
            if (div.isNotEmpty() && div != "—") {
                divisiSet.add(div)
                if (sub.isNotEmpty() && sub != "—") {
                    divisiSubMap.getOrPut(div) { HashSet() }.add(sub)
                }
            }
            if (sub.isNotEmpty() && sub != "—") subbrandSet.add(sub)

            val existingProd = productMap[key]
            val prodItem = ProductCatalogItem(
                pcode = p.pcode.trim(),
                name = prodName,
                subbrand = sub.ifBlank { existingProd?.subbrand ?: "—" },
                divisi = div.ifBlank { existingProd?.divisi ?: "—" },
                kemasan = p.kemasan.trim().ifBlank { existingProd?.kemasan ?: "" }
            )
            productMap[key] = prodItem
            if (sub.isNotEmpty() && sub != "—") {
                subProdMap.getOrPut(sub) { LinkedHashMap() }[key] = prodItem
            }
        }

        // DMP count restricted to active LBP salesmen (matching M245 rule)
        val dmpCountPerSalesman = HashMap<String, Int>()
        val seenDmpKey = HashSet<String>()
        for (o in masterOutlets) {
            val key = o.outletNo.trim().ifEmpty { o.outlet.trim() }
            if (key.isEmpty() || !seenDmpKey.add(key)) continue

            val sm = o.salesman.trim()
            if (sm.isNotEmpty() && sm != "—" && (activeLbpSalesmen.isEmpty() || activeLbpSalesmen.contains(sm))) {
                dmpCountPerSalesman[sm] = (dmpCountPerSalesman[sm] ?: 0) + 1
                if (!salesmanRayon.containsKey(sm) && o.rayon.isNotBlank() && o.rayon != "—") {
                    salesmanRayon[sm] = o.rayon.trim()
                }
            }
            if (o.channel.isNotBlank() && o.channel != "—") channelSet.add(o.channel.trim())
            if (o.tipe.isNotBlank() && o.tipe != "—") outletTypeSet.add(normStr(o.tipe))
        }

        for (cfg in savedConfigs) {
            val pk = cfg.periodKey.trim()
            if (pk.isNotEmpty() && pk != "GLOBAL") {
                periodSet.add(pk)
            }
        }

        val sortedPeriods = periodSet.sortedWith { a, b ->
            M245AnalyticsEngine.comparePeriods(a, b)
        }

        val salesmen = activeLbpSalesmen.sorted().map { sm ->
            SalesmanCatalogItem(
                name = sm,
                rayon = salesmanRayon[sm] ?: "—",
                dmpCount = dmpCountPerSalesman[sm] ?: 0
            )
        }

        return SharedCatalog(
            periodKeys = sortedPeriods,
            salesmen = salesmen,
            divisi = divisiSet.sorted(),
            subbrands = subbrandSet.sorted(),
            products = productMap.values.sortedBy { it.name },
            divisiToSubbrands = divisiSubMap.mapValues { (_, set) -> set.sorted() },
            subbrandToProducts = subProdMap.mapValues { (_, map) -> map.values.sortedBy { it.name } },
            channels = channelSet.sorted(),
            outletTypes = outletTypeSet.filter { it.isNotEmpty() }.sorted()
        )
    }

    fun filterTransactionsByScope(
        transactions: List<TransactionEntity>,
        scope: SharedScopeFilter
    ): List<TransactionEntity> {
        fun norm(values: Collection<String>) = values.map { normStr(it) }.filter { it.isNotEmpty() }.toSet()
        // All scope comparisons are trimmed + case-insensitive (previously only channel/type were).
        val normChannels = norm(scope.channels)
        val normTypes = norm(scope.outletTypes)
        val normSalesmen = norm(scope.salesmen)
        val normDivisi = norm(scope.divisi)
        val normSubbrands = norm(scope.subbrands)
        val normProducts = norm(scope.products)
        val normOutlets = norm(scope.outlets)

        return transactions.filter { r ->
            if (scope.periodKey.isNotBlank()) {
                val txPeriod = extractPeriodKeyFromTx(r)
                val matchPeriod = txPeriod == scope.periodKey || r.periode.trim() == scope.periodKey
                if (!matchPeriod) return@filter false
            }
            if (scope.startDate.isNotBlank() && r.day < scope.startDate) return@filter false
            if (scope.endDate.isNotBlank() && r.day > scope.endDate) return@filter false
            if (normSalesmen.isNotEmpty() && !normSalesmen.contains(normStr(r.salesman))) return@filter false
            if (normDivisi.isNotEmpty() && !normDivisi.contains(normStr(r.divisi))) return@filter false
            if (normSubbrands.isNotEmpty() && !normSubbrands.contains(normStr(r.subbrand))) return@filter false
            if (normProducts.isNotEmpty() && !normProducts.contains(normStr(r.product)) && !normProducts.contains(normStr(r.pcode))) {
                return@filter false
            }
            if (normChannels.isNotEmpty() && !normChannels.contains(normStr(r.channel))) return@filter false
            if (normTypes.isNotEmpty() && !normTypes.contains(normStr(r.tipe))) return@filter false
            if (normOutlets.isNotEmpty() &&
                !normOutlets.contains(normStr(r.outlet)) &&
                !normOutlets.contains(normStr(r.outletKey)) &&
                !normOutlets.contains(normStr(r.outletNo))
            ) {
                return@filter false
            }
            true
        }
    }

    private fun signedPcs(row: TransactionEntity): Double {
        val q = if (row.netQty != 0.0 || row.qty == 0.0) row.netQty else row.qty
        val mag = abs(q)
        return if (row.tt.equals("R", ignoreCase = true)) -mag else mag
    }

    fun extractRowMetric(row: TransactionEntity, unit: SharedMetricUnit): Double {
        return when (unit) {
            // All units are signed: return rows (tt = R) reduce achievement instead of adding to it.
            SharedMetricUnit.RP -> com.example.domain.M245CanonicalMath.netOmset(row)
            SharedMetricUnit.CARTON -> com.example.domain.M245CanonicalMath.netCarton(row).takeIf { it.isFinite() } ?: 0.0
            SharedMetricUnit.PCS -> signedPcs(row)
            SharedMetricUnit.RCG -> {
                val match = RCG_REGEX.find(row.kemasan)
                val factor = match?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0
                if (factor > 0.0) signedPcs(row) / factor else 0.0
            }
            else -> 0.0
        }
    }

    fun computeAchievement(
        target: Double,
        actual: Double,
        hkTarget: Int,
        hkRealized: Int,
        isDailyMetric: Boolean = false
    ): SharedAchievementResult {
        val safeHk = max(1, hkTarget)
        val pct = if (target > 0.0) (actual / target) * 100.0 else 0.0
        val gap = actual - target

        val totalTarget = if (isDailyMetric) target * safeHk else target
        val totalActual = if (isDailyMetric) actual * hkRealized else actual
        val sisaTarget = max(totalTarget - totalActual, 0.0)
        val sisaHk = max(safeHk - hkRealized, 1)
        val estPerDay = if (sisaTarget > 0.0) sisaTarget / sisaHk.toDouble() else 0.0
        val targetHarian = if (isDailyMetric) target else target / safeHk.toDouble()
        val pace = targetHarian * hkRealized.toDouble()

        val band = when {
            pct >= 100.0 -> AchievementBand.ACHIEVED
            pct >= 85.0 -> AchievementBand.ON_TRACK
            else -> AchievementBand.BEHIND
        }

        return SharedAchievementResult(
            target = target,
            actual = actual,
            pct = pct,
            gap = gap,
            targetHarian = targetHarian,
            pace = pace,
            sisaTarget = sisaTarget,
            sisaHk = sisaHk,
            estPerDay = estPerDay,
            band = band
        )
    }

    fun evaluateTier(value: Double, tiers: List<SharedTierRule>): SharedTierRule? {
        val sorted = tiers.sortedBy { it.min }
        for (i in sorted.indices.reversed()) {
            val t = sorted[i]
            val withinMax = t.max == null || t.max <= 0.0 || value <= t.max
            if (value >= t.min && withinMax) return t
        }
        return sorted.lastOrNull { value >= it.min }
    }

    fun buildModuleSummaries(savedConfigs: List<SettingConfigEntity>): List<SettingModuleSummary> {
        val grouped = savedConfigs.groupBy { it.moduleKey }
        return SettingModule.entries.map { mod ->
            val list = grouped[mod.key].orEmpty()
            val active = list.count { it.isActive }
            val latest = list.maxByOrNull { it.updatedAt }
            val statusText = when {
                !mod.isImplemented -> "Siap di mesin bersama · Tahap berikutnya"
                list.isEmpty() -> "Belum ada konfigurasi tersimpan"
                else -> "$active konfigurasi aktif · Periode ${latest?.periodKey ?: "—"}"
            }
            SettingModuleSummary(
                module = mod,
                configCount = list.size,
                activeCount = active,
                latestPeriod = latest?.periodKey,
                lastUpdatedAt = latest?.updatedAt,
                statusText = statusText
            )
        }
    }

    /**
     * Heuristic to distinguish short subbrand codes ("0102", "SB01", "S02")
     * from descriptive human-readable subrandname strings ("Roma Biskuit", "Energen").
     */
    fun isLikelySubbrandCode(value: String): Boolean {
        val s = value.trim()
        if (s.isEmpty() || s == "—") return true
        if (s.all { it.isDigit() || it == '-' || it == '_' || it == '.' }) return true
        val hasSpace = s.any { it.isWhitespace() }
        val hasDigit = s.any { it.isDigit() }
        return !hasSpace && hasDigit && s.length <= 5
    }

    fun preferSubbrandName(current: String, candidate: String): String {
        val cur = current.trim()
        val cand = candidate.trim()
        if (cand.isEmpty() || cand == "—") return cur
        if (cur.isEmpty() || cur == "—") return cand
        val curIsCode = isLikelySubbrandCode(cur)
        val candIsCode = isLikelySubbrandCode(cand)
        return when {
            curIsCode && !candIsCode -> cand
            !curIsCode && candIsCode -> cur
            else -> cur
        }
    }
}
