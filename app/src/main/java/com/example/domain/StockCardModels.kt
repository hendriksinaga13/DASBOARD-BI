package com.example.domain

import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.SkuRecencySummaryEntity
import com.example.data.local.StockCardEntity
import com.example.data.local.TransactionEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import org.json.JSONArray
import org.json.JSONObject

enum class SalesmanCoverageSource {
    SALESMAN_LBP,
    SALES_TEAM_FALLBACK,
    GLOBAL_FALLBACK
}

data class SalesmanDivisionCoverage(
    val salesmanName: String = "",
    val salesTeam: String = "",
    val coveredDivisions: List<String> = emptyList(),
    val coveredMatchKeys: Set<String> = emptySet(),
    val source: SalesmanCoverageSource = SalesmanCoverageSource.GLOBAL_FALLBACK
) {
    val isFiltered: Boolean
        get() = coveredMatchKeys.isNotEmpty() && source != SalesmanCoverageSource.GLOBAL_FALLBACK

    val shortDivisionsLabel: String
        get() = coveredDivisions
            .map { StockCardEngine.shortDivisionLabel(it).ifEmpty { it.trim() } }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(", ")
            .ifBlank { "Semua Divisi" }

    val badgeText: String
        get() = when (source) {
            SalesmanCoverageSource.SALESMAN_LBP ->
                "Coveran ${salesmanName.ifBlank { "Salesman" }}: $shortDivisionsLabel"
            SalesmanCoverageSource.SALES_TEAM_FALLBACK ->
                "Coveran Tim ${salesTeam.ifBlank { salesmanName }}: $shortDivisionsLabel"
            SalesmanCoverageSource.GLOBAL_FALLBACK ->
                "Semua Divisi (Global LBP)"
        }

    fun matchesDivision(divisi: String?): Boolean {
        if (!isFiltered) return true
        val keys = StockCardEngine.divisionMatchKeys(divisi)
        if (keys.isEmpty()) return false
        return keys.any { it in coveredMatchKeys }
    }
}

data class StockCardItem(
    val pcode: String = "",
    val productName: String = "",
    val divisi: String = "",
    val unit: String = "carton",
    val avgWeeklyQty: Double = 0.0,
    val targetMonthlyQty: Double = 0.0,
    val mtdNetQty: Double = 0.0,
    val currentStock: Double = 0.0,
    val suggestedOrder: Double = 0.0,
    val actualOrder: Double = 0.0,
    val manualSuggestionOverride: Boolean = false,
    val note: String = ""
) {
    val isOos: Boolean get() = currentStock <= 0.0
    val isOrderFulfilled: Boolean get() = suggestedOrder > 0.0 && actualOrder >= suggestedOrder
    val needsOrder: Boolean get() = suggestedOrder > 0.0 && actualOrder < suggestedOrder
}

data class StockCardPrefill(
    val outletKey: String = "",
    val outletNo: String = "",
    val outletName: String = "",
    val outletType: String = "",
    val salesman: String = "",
    val rayon: String = "",
    val kabupaten: String = ""
)

data class StockCardKpiSummary(
    val totalCards: Int = 0,
    val todayCards: Int = 0,
    val uniqueOutlets: Int = 0,
    val totalSkuRows: Int = 0,
    val totalCurrentStock: Double = 0.0,
    val totalSuggestedOrder: Double = 0.0,
    val totalActualOrder: Double = 0.0,
    val oosCount: Int = 0,
    val gpsVerifiedCount: Int = 0
)

object StockCardEngine {

    const val DEFAULT_BUFFER_WEEKS = 2.0
    const val DEFAULT_MAX_AUTO_SKUS = 50
    private val DIVISION_NUMBER_REGEX = Regex("\\d+")

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun nowTimeHm(): String = SimpleDateFormat("HH:mm", Locale.US).format(Date())

    fun cleanDivision(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "—" || trimmed == "-" || trimmed.equals("null", ignoreCase = true)) {
            return ""
        }
        val pureNumber = trimmed.toIntOrNull()
        return if (pureNumber != null) "Div $pureNumber" else trimmed
    }

    /**
     * Extracts the smallest leading numeric division identifier (e.g. "Div 5" -> 5, "06-Biskuit" -> 6,
     * "Div 16" -> 16) so division groups sort numerically ascending instead of alphabetically.
     */
    fun extractDivisionNumber(divisi: String?): Int {
        val cleaned = cleanDivision(divisi)
        if (cleaned.isEmpty()) return Int.MAX_VALUE
        return DIVISION_NUMBER_REGEX.find(cleaned)?.value?.toIntOrNull() ?: Int.MAX_VALUE
    }

    fun shortDivisionLabel(divisi: String?): String {
        val cleaned = cleanDivision(divisi)
        if (cleaned.isEmpty()) return ""
        val num = DIVISION_NUMBER_REGEX.find(cleaned)?.value?.toIntOrNull()
        return if (num != null) "Div $num" else cleaned.take(10)
    }

    fun sortItemsByDivision(items: List<StockCardItem>): List<StockCardItem> {
        return items.sortedWith(
            compareBy<StockCardItem>(
                { extractDivisionNumber(it.divisi) },
                { cleanDivision(it.divisi).lowercase(Locale.ROOT) },
                { -it.avgWeeklyQty },
                { it.productName.lowercase(Locale.ROOT) }
            )
        )
    }

    fun formatQty(value: Double): String {
        if (!value.isFinite()) return "0"
        val rounded = value.toLong()
        return if (abs(value - rounded.toDouble()) < 0.005) {
            rounded.toString()
        } else {
            String.format(Locale("id", "ID"), "%.1f", value)
        }
    }

    fun shortUnit(unit: String): String {
        return when (unit.trim().lowercase(Locale.ROOT)) {
            "carton", "karton", "ctn", "krt", "dus", "box" -> "ktn"
            "pack", "pak" -> "pak"
            "renceng", "rcg" -> "rcg"
            "pcs", "biji" -> "pcs"
            "lusin", "lsn" -> "lsn"
            else -> unit.trim().take(5).ifBlank { "ktn" }
        }
    }

    fun parseItems(json: String?): List<StockCardItem> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val list = ArrayList<StockCardItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("productName", o.optString("name", "")).trim()
                if (name.isEmpty()) continue
                list.add(
                    StockCardItem(
                        pcode = o.optString("pcode", "").trim(),
                        productName = name,
                        divisi = cleanDivision(o.optString("divisi", "")),
                        unit = o.optString("unit", "carton").trim().ifBlank { "carton" },
                        avgWeeklyQty = o.optDouble("avgWeeklyQty", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
                        targetMonthlyQty = o.optDouble("targetMonthlyQty", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
                        mtdNetQty = o.optDouble("mtdNetQty", 0.0).takeIf { it.isFinite() } ?: 0.0,
                        currentStock = o.optDouble("currentStock", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
                        suggestedOrder = o.optDouble("suggestedOrder", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
                        actualOrder = o.optDouble("actualOrder", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
                        manualSuggestionOverride = o.optBoolean("manualSuggestionOverride", false),
                        note = o.optString("note", "").trim()
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    fun encodeItems(items: List<StockCardItem>): String {
        val arr = JSONArray()
        items.filter { it.productName.isNotBlank() }.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("pcode", item.pcode.trim())
                    put("productName", item.productName.trim())
                    val cleanDiv = cleanDivision(item.divisi)
                    if (cleanDiv.isNotEmpty()) put("divisi", cleanDiv)
                    put("unit", item.unit.trim().ifBlank { "carton" })
                    put("avgWeeklyQty", item.avgWeeklyQty.coerceAtLeast(0.0))
                    if (item.targetMonthlyQty > 0.0) put("targetMonthlyQty", item.targetMonthlyQty)
                    if (item.mtdNetQty != 0.0) put("mtdNetQty", item.mtdNetQty)
                    put("currentStock", item.currentStock.coerceAtLeast(0.0))
                    put("suggestedOrder", item.suggestedOrder.coerceAtLeast(0.0))
                    put("actualOrder", item.actualOrder.coerceAtLeast(0.0))
                    put("manualSuggestionOverride", item.manualSuggestionOverride)
                    if (item.note.isNotBlank()) put("note", item.note.trim())
                }
            )
        }
        return arr.toString()
    }

    fun resolvePhotoMeta(card: StockCardEntity): List<DailyPhotoMeta> {
        val existing = DailyActivityAnalytics.parsePhotoMeta(card.photoMetaJson)
        val rawPaths = DailyActivityAnalytics.parsePhotoPaths(card.photoPathsJson)
        val byPath = existing.associateBy { it.path }
        val ordered = LinkedHashMap<String, DailyPhotoMeta>()

        rawPaths.forEach { path ->
            val found = byPath[path]
            ordered[path] = found?.copy(
                lat = found.lat ?: card.gpsLat,
                lng = found.lng ?: card.gpsLng,
                accuracyMeters = found.accuracyMeters ?: card.gpsAccuracyMeters,
                altitudeMeters = found.altitudeMeters ?: card.gpsAltitudeMeters,
                compassDegrees = found.compassDegrees ?: card.compassDegrees,
                address = found.address.ifBlank { card.gpsAddress }
            ) ?: DailyPhotoMeta(
                path = path,
                capturedAt = card.gpsCapturedAt.takeIf { it > 0L } ?: card.createdAt,
                lat = card.gpsLat,
                lng = card.gpsLng,
                accuracyMeters = card.gpsAccuracyMeters,
                altitudeMeters = card.gpsAltitudeMeters,
                compassDegrees = card.compassDegrees,
                address = card.gpsAddress
            )
        }
        existing.forEach { m ->
            if (!ordered.containsKey(m.path)) {
                ordered[m.path] = m.copy(
                    altitudeMeters = m.altitudeMeters ?: card.gpsAltitudeMeters,
                    compassDegrees = m.compassDegrees ?: card.compassDegrees
                )
            }
        }
        return ordered.values.toList()
    }

    fun divisionMatchKeys(divisi: String?): Set<String> {
        val cleaned = cleanDivision(divisi)
        if (cleaned.isEmpty()) return emptySet()
        val keys = LinkedHashSet<String>(3)
        keys.add(cleaned.lowercase(Locale.ROOT))
        val num = DIVISION_NUMBER_REGEX.find(cleaned)?.value?.toIntOrNull()
        if (num != null) {
            keys.add("div $num")
            keys.add(num.toString())
        }
        return keys
    }

    fun resolveSalesmanDivisionCoverage(
        salesmanName: String,
        outletKey: String,
        outletName: String,
        transactions: List<TransactionEntity>,
        masterOutlets: List<OutletMasterEntity>,
        productMaster: List<ProductMasterEntity>
    ): SalesmanDivisionCoverage {
        val normKey = outletKey.trim().lowercase(Locale.ROOT)
        val normName = outletName.trim().lowercase(Locale.ROOT)

        var resolvedSalesman = salesmanName.trim().takeIf { it.isNotEmpty() && it != "—" }.orEmpty()
        if (resolvedSalesman.isEmpty() && (normKey.isNotEmpty() || normName.isNotEmpty())) {
            resolvedSalesman = masterOutlets.firstOrNull { o ->
                (normKey.isNotEmpty() && (o.outletKey.trim().lowercase(Locale.ROOT) == normKey || o.outletNo.trim().lowercase(Locale.ROOT) == normKey)) ||
                    (normName.isNotEmpty() && o.outlet.trim().lowercase(Locale.ROOT) == normName)
            }?.salesman?.trim().takeIf { !it.isNullOrEmpty() && it != "—" }.orEmpty()
        }
        if (resolvedSalesman.isEmpty() && (normKey.isNotEmpty() || normName.isNotEmpty())) {
            resolvedSalesman = transactions.asReversed().firstOrNull { tx ->
                tx.salesman.isNotBlank() && tx.salesman.trim() != "—" &&
                    ((normKey.isNotEmpty() && (tx.outletKey.trim().lowercase(Locale.ROOT) == normKey || tx.outletNo.trim().lowercase(Locale.ROOT) == normKey)) ||
                        (normName.isNotEmpty() && tx.outlet.trim().lowercase(Locale.ROOT) == normName))
            }?.salesman?.trim().orEmpty()
        }
        if (resolvedSalesman.isEmpty()) {
            return SalesmanDivisionCoverage(source = SalesmanCoverageSource.GLOBAL_FALLBACK)
        }

        val smNorm = resolvedSalesman.lowercase(Locale.ROOT)
        val masterDivByPcode = HashMap<String, String>(productMaster.size)
        val masterDivByName = HashMap<String, String>(productMaster.size)
        for (pm in productMaster) {
            val d = cleanDivision(pm.divisi)
            if (d.isEmpty()) continue
            val pc = pm.pcode.trim().uppercase(Locale.ROOT)
            if (pc.isNotEmpty()) masterDivByPcode[pc] = d
            val pn = pm.productName.trim().lowercase(Locale.ROOT)
            if (pn.isNotEmpty()) masterDivByName[pn] = d
        }

        fun resolveTxDiv(tx: TransactionEntity): String {
            val d = cleanDivision(tx.divisi)
            if (d.isNotEmpty()) return d
            val pc = tx.pcode.trim().uppercase(Locale.ROOT)
            if (pc.isNotEmpty()) masterDivByPcode[pc]?.let { return it }
            val pn = tx.product.trim().lowercase(Locale.ROOT)
            if (pn.isNotEmpty()) masterDivByName[pn]?.let { return it }
            return ""
        }

        val directDivs = LinkedHashMap<String, String>()
        var detectedTeam = ""
        for (tx in transactions) {
            if (!tx.salesman.trim().equals(resolvedSalesman, ignoreCase = true)) continue
            if (detectedTeam.isEmpty() && tx.salesTeam.isNotBlank() && tx.salesTeam.trim() != "—") {
                detectedTeam = tx.salesTeam.trim()
            }
            val d = resolveTxDiv(tx)
            if (d.isNotEmpty()) {
                directDivs.putIfAbsent(d.lowercase(Locale.ROOT), d)
            }
        }
        if (directDivs.isNotEmpty()) {
            val sortedDivs = directDivs.values.sortedWith(
                compareBy<String>({ extractDivisionNumber(it) }, { it.lowercase(Locale.ROOT) })
            )
            val keys = sortedDivs.flatMapTo(LinkedHashSet()) { divisionMatchKeys(it) }
            return SalesmanDivisionCoverage(
                salesmanName = resolvedSalesman,
                salesTeam = detectedTeam,
                coveredDivisions = sortedDivs,
                coveredMatchKeys = keys,
                source = SalesmanCoverageSource.SALESMAN_LBP
            )
        }

        if (detectedTeam.isNotEmpty()) {
            val teamDivs = LinkedHashMap<String, String>()
            for (tx in transactions) {
                if (!tx.salesTeam.trim().equals(detectedTeam, ignoreCase = true)) continue
                val d = resolveTxDiv(tx)
                if (d.isNotEmpty()) {
                    teamDivs.putIfAbsent(d.lowercase(Locale.ROOT), d)
                }
            }
            if (teamDivs.isNotEmpty()) {
                val sortedDivs = teamDivs.values.sortedWith(
                    compareBy<String>({ extractDivisionNumber(it) }, { it.lowercase(Locale.ROOT) })
                )
                val keys = sortedDivs.flatMapTo(LinkedHashSet()) { divisionMatchKeys(it) }
                return SalesmanDivisionCoverage(
                    salesmanName = resolvedSalesman,
                    salesTeam = detectedTeam,
                    coveredDivisions = sortedDivs,
                    coveredMatchKeys = keys,
                    source = SalesmanCoverageSource.SALES_TEAM_FALLBACK
                )
            }
        }

        return SalesmanDivisionCoverage(
            salesmanName = resolvedSalesman,
            salesTeam = detectedTeam,
            source = SalesmanCoverageSource.GLOBAL_FALLBACK
        )
    }

    fun recomputeSuggestedOrderForStock(
        item: StockCardItem,
        newStock: Double
    ): Double {
        if (item.manualSuggestionOverride) return item.suggestedOrder
        val safeStock = newStock.coerceAtLeast(0.0)
        if (item.targetMonthlyQty > 0.0) {
            val remaining = max(0.0, item.targetMonthlyQty - item.mtdNetQty - safeStock)
            return ceil(remaining)
        }
        if (item.avgWeeklyQty > 0.0) {
            return computeAutoSuggestedOrder(item.avgWeeklyQty, safeStock)
        }
        return 0.0
    }

    fun enrichManualItem(
        outletKey: String,
        outletName: String,
        pcode: String,
        productName: String,
        divisi: String,
        unit: String,
        transactions: List<TransactionEntity>,
        productMaster: List<ProductMasterEntity>
    ): StockCardItem {
        val normKey = outletKey.trim().lowercase(Locale.ROOT)
        val normName = outletName.trim().lowercase(Locale.ROOT)
        val targetPc = pcode.trim().uppercase(Locale.ROOT)
        val targetNm = productName.trim().lowercase(Locale.ROOT)

        val master = productMaster.firstOrNull {
            (targetPc.isNotEmpty() && it.pcode.trim().uppercase(Locale.ROOT) == targetPc) ||
                (targetNm.isNotEmpty() && it.productName.trim().lowercase(Locale.ROOT) == targetNm)
        }
        val resolvedDiv = cleanDivision(divisi).ifEmpty { cleanDivision(master?.divisi) }
        val resolvedUnit = unit.trim().ifBlank { master?.unit?.trim().orEmpty() }.ifBlank { "carton" }

        var latestPeriod = ""
        for (tx in transactions) {
            val p = tx.periode.trim()
            if (p.isNotEmpty() && (latestPeriod.isEmpty() || M245AnalyticsEngine.comparePeriods(p, latestPeriod) > 0)) {
                latestPeriod = p
            }
        }

        var totalQty = 0.0
        var mtdQty = 0.0
        val weeks = HashSet<String>()
        val histPeriods = HashSet<String>()
        var histQty = 0.0

        if (normKey.isNotEmpty() || normName.isNotEmpty()) {
            for (tx in transactions) {
                val matchOutlet = (normKey.isNotEmpty() && (tx.outletKey.trim().lowercase(Locale.ROOT) == normKey || tx.outletNo.trim().lowercase(Locale.ROOT) == normKey)) ||
                    (normName.isNotEmpty() && tx.outlet.trim().lowercase(Locale.ROOT) == normName)
                if (!matchOutlet) continue
                val txPc = tx.pcode.trim().uppercase(Locale.ROOT)
                val txNm = tx.product.trim().lowercase(Locale.ROOT)
                val matchSku = (targetPc.isNotEmpty() && txPc == targetPc) || (targetNm.isNotEmpty() && txNm == targetNm)
                if (!matchSku) continue

                val qty = resolveTxCartonQty(tx)
                totalQty += qty
                val w = tx.week.trim()
                if (w.isNotEmpty()) weeks.add("${tx.periode}|$w")
                else if (tx.day.length >= 7) weeks.add(tx.day.take(7))

                val p = tx.periode.trim()
                if (latestPeriod.isNotEmpty() && p == latestPeriod) {
                    mtdQty += qty
                } else if (p.isNotEmpty()) {
                    histPeriods.add(p)
                    histQty += qty
                }
            }
        }

        val roundedAvg = if (totalQty > 0.0) {
            val avg = (totalQty / weeks.size.coerceAtLeast(1).toDouble()).coerceAtLeast(0.5)
            kotlin.math.round(avg * 10.0) / 10.0
        } else {
            0.0
        }
        val latestPeriodWeeks = M245CanonicalMath.periodKey(latestPeriod)
            ?.let { AggregateBenchmarkEngine.weeksInPeriod445(it % 100) }
            ?.toDouble() ?: 4.0
        val targetMonthly = when {
            histPeriods.isNotEmpty() && histQty > 0.0 ->
                kotlin.math.round((histQty / histPeriods.size.toDouble()) * 10.0) / 10.0
            roundedAvg > 0.0 ->
                kotlin.math.round(roundedAvg * latestPeriodWeeks * 10.0) / 10.0
            else -> 0.0
        }
        val baseItem = StockCardItem(
            pcode = pcode.trim().ifBlank { master?.pcode?.trim().orEmpty() },
            productName = productName.trim(),
            divisi = resolvedDiv,
            unit = resolvedUnit,
            avgWeeklyQty = roundedAvg,
            targetMonthlyQty = targetMonthly,
            mtdNetQty = kotlin.math.round(mtdQty * 10.0) / 10.0,
            currentStock = 0.0,
            actualOrder = 0.0,
            manualSuggestionOverride = false
        )
        return baseItem.copy(
            suggestedOrder = recomputeSuggestedOrderForStock(baseItem, 0.0)
        )
    }

    fun computeAutoSuggestedOrder(
        avgWeeklyQty: Double,
        currentStock: Double,
        bufferWeeks: Double = DEFAULT_BUFFER_WEEKS
    ): Double {
        if (!avgWeeklyQty.isFinite() || avgWeeklyQty <= 0.0) return 0.0
        val targetStock = avgWeeklyQty * bufferWeeks
        val needed = max(0.0, targetStock - currentStock.coerceAtLeast(0.0))
        return ceil(needed)
    }

    /**
     * Fast Stage 2 rollup path: reads pre-indexed newest <=50 LBP SKUs directly from SQLite
     * [skuRecencyRollup] (zero full-dataset catalog scan), enriches with outlet-specific weekly
     * velocity & monthly target/MTD when an outlet is chosen, respects salesman division coverage,
     * and sorts ascending by smallest numeric division.
     */
    fun buildSuggestedItemsFromRollup(
        outletKey: String,
        outletName: String,
        skuRecencyRollup: List<SkuRecencySummaryEntity>,
        transactions: List<TransactionEntity>,
        productMaster: List<ProductMasterEntity>,
        maxAutoRows: Int = DEFAULT_MAX_AUTO_SKUS,
        coverage: SalesmanDivisionCoverage = SalesmanDivisionCoverage()
    ): List<StockCardItem> {
        val scopedRollup = if (coverage.isFiltered) {
            skuRecencyRollup.filter { coverage.matchesDivision(it.divisi) }
        } else {
            skuRecencyRollup
        }
        if (scopedRollup.isEmpty()) {
            return buildSuggestedItemsForOutlet(
                outletKey = outletKey,
                outletName = outletName,
                transactions = transactions,
                productMaster = productMaster,
                maxAutoRows = maxAutoRows,
                coverage = coverage
            )
        }

        val normKey = outletKey.trim().lowercase(Locale.ROOT)
        val normName = outletName.trim().lowercase(Locale.ROOT)
        val masterByPcode = productMaster.associateBy { it.pcode.trim().uppercase(Locale.ROOT) }
        val masterByName = productMaster.associateBy { it.productName.trim().lowercase(Locale.ROOT) }

        val outletCartonByKey = HashMap<String, Double>()
        var activeWeeks = 1
        if (normKey.isNotEmpty() || normName.isNotEmpty()) {
            val weekSet = HashSet<String>()
            var hasFakturForOutlet = false
            for (tx in transactions) {
                val matchOutlet = (normKey.isNotEmpty() && tx.outletKey.trim().lowercase(Locale.ROOT) == normKey) ||
                    (normName.isNotEmpty() && tx.outlet.trim().lowercase(Locale.ROOT) == normName)
                if (!matchOutlet) continue
                if (tx.tt == "F") {
                    hasFakturForOutlet = true
                }
            }
            for (tx in transactions) {
                if (hasFakturForOutlet && tx.tt != "F") continue
                val matchOutlet = (normKey.isNotEmpty() && tx.outletKey.trim().lowercase(Locale.ROOT) == normKey) ||
                    (normName.isNotEmpty() && tx.outlet.trim().lowercase(Locale.ROOT) == normName)
                if (!matchOutlet) continue
                val pName = tx.product.trim()
                if (pName.isEmpty() || pName == "—") continue
                val w = tx.week.trim()
                if (w.isNotEmpty()) weekSet.add("${tx.periode}|$w")
                else if (tx.day.length >= 7) weekSet.add(tx.day.take(7))
                val pcode = tx.pcode.trim()
                val key = pcode.uppercase(Locale.ROOT).ifBlank { pName.lowercase(Locale.ROOT) }
                outletCartonByKey[key] = (outletCartonByKey[key] ?: 0.0) + resolveTxCartonQty(tx)
            }
            // Divide by the real number of weeks summed (capping at 8 inflated the weekly average).
            activeWeeks = weekSet.size.coerceAtLeast(1)
        }

        val topNewest = scopedRollup
            .take(maxAutoRows)
            .sortedWith(
                compareBy<SkuRecencySummaryEntity>(
                    { it.divisiOrder },
                    { cleanDivision(it.divisi).lowercase(Locale.ROOT) },
                    { -(outletCartonByKey[it.skuKey] ?: 0.0) },
                    { it.productName.lowercase(Locale.ROOT) }
                )
            )

        return topNewest.map { sku ->
            val master = masterByPcode[sku.pcode.trim().uppercase(Locale.ROOT)]
                ?: masterByName[sku.productName.trim().lowercase(Locale.ROOT)]
            val resolvedUnit = master?.unit?.trim()?.ifBlank { sku.unit } ?: sku.unit.ifBlank { "carton" }
            val resolvedDiv = cleanDivision(sku.divisi).ifEmpty { cleanDivision(master?.divisi) }
            val outletQty = outletCartonByKey[sku.skuKey] ?: 0.0
            val roundedAvg = if (outletQty > 0.0) {
                val avgWeekly = (outletQty / activeWeeks.toDouble()).coerceAtLeast(0.5)
                kotlin.math.round(avgWeekly * 10.0) / 10.0
            } else {
                0.0
            }
            val suggested = if (roundedAvg > 0.0) {
                computeAutoSuggestedOrder(roundedAvg, currentStock = 0.0)
            } else {
                0.0
            }
            StockCardItem(
                pcode = sku.pcode.trim(),
                productName = sku.productName.trim(),
                divisi = resolvedDiv,
                unit = resolvedUnit,
                avgWeeklyQty = roundedAvg,
                currentStock = 0.0,
                suggestedOrder = suggested,
                actualOrder = 0.0,
                manualSuggestionOverride = false
            )
        }
    }

    /**
     * Loads up to [maxAutoRows] (default 50) newest distinct SKUs across LBP transactions,
     * enriches each SKU with outlet-specific weekly average & auto-computed Saran Order where
     * outlet history exists, and sorts the final list ascending by smallest numeric division group.
     */
    fun buildSuggestedItemsForOutlet(
        outletKey: String,
        outletName: String,
        transactions: List<TransactionEntity>,
        productMaster: List<ProductMasterEntity>,
        maxAutoRows: Int = DEFAULT_MAX_AUTO_SKUS,
        coverage: SalesmanDivisionCoverage = SalesmanDivisionCoverage()
    ): List<StockCardItem> {
        val normKey = outletKey.trim().lowercase(Locale.ROOT)
        val normName = outletName.trim().lowercase(Locale.ROOT)

        val masterByPcode = productMaster.associateBy { it.pcode.trim().uppercase(Locale.ROOT) }
        val masterByName = productMaster.associateBy { it.productName.trim().lowercase(Locale.ROOT) }

        val lbpFaktur = transactions.filter { it.tt == "F" }.ifEmpty { transactions }

        if (lbpFaktur.isEmpty()) {
            if (productMaster.isEmpty()) return emptyList()
            return productMaster
                .filter { it.productName.isNotBlank() && it.productName.trim() != "—" }
                .filter { !coverage.isFiltered || coverage.matchesDivision(it.divisi) }
                .take(maxAutoRows)
                .map { m ->
                    StockCardItem(
                        pcode = m.pcode.trim(),
                        productName = m.productName.trim(),
                        divisi = cleanDivision(m.divisi),
                        unit = m.unit.trim().ifBlank { "carton" }
                    )
                }
                .let { sortItemsByDivision(it) }
        }

        // Compute outlet-specific history for accurate avgWeeklyQty & Saran Order per SKU
        val outletTx = if (normKey.isNotEmpty() || normName.isNotEmpty()) {
            lbpFaktur.filter { tx ->
                (normKey.isNotEmpty() && tx.outletKey.trim().lowercase(Locale.ROOT) == normKey) ||
                    (normName.isNotEmpty() && tx.outlet.trim().lowercase(Locale.ROOT) == normName)
            }
        } else {
            emptyList()
        }

        val activeWeeks = outletTx
            .mapNotNull { tx ->
                val w = tx.week.trim()
                if (w.isNotEmpty()) "${tx.periode}|$w" else tx.day.take(7).takeIf { it.isNotEmpty() }
            }
            .distinct()
            .size
            .coerceAtLeast(1)

        val outletCartonByKey = HashMap<String, Double>()
        outletTx.forEach { tx ->
            val pName = tx.product.trim()
            if (pName.isEmpty() || pName == "—") return@forEach
            val pcode = tx.pcode.trim()
            val key = pcode.uppercase(Locale.ROOT).ifBlank { pName.lowercase(Locale.ROOT) }
            val qty = resolveTxCartonQty(tx)
            outletCartonByKey[key] = (outletCartonByKey[key] ?: 0.0) + qty
        }

        data class LbpSkuAcc(
            val key: String,
            var pcode: String,
            var productName: String,
            var divisi: String,
            var unit: String,
            var latestDateKey: String = "",
            var latestTxId: Long = 0L,
            var totalLbpCarton: Double = 0.0
        )

        val accMap = LinkedHashMap<String, LbpSkuAcc>()
        lbpFaktur.forEach { tx ->
            val pName = tx.product.trim()
            if (pName.isEmpty() || pName == "—") return@forEach
            val pcode = tx.pcode.trim()
            val key = pcode.uppercase(Locale.ROOT).ifBlank { pName.lowercase(Locale.ROOT) }
            val master = masterByPcode[pcode.uppercase(Locale.ROOT)] ?: masterByName[pName.lowercase(Locale.ROOT)]
            val unit = master?.unit?.trim()?.ifBlank { "carton" } ?: "carton"
            val txDiv = cleanDivision(tx.divisi).ifEmpty { cleanDivision(master?.divisi) }
            val dateKey = tx.day.trim().ifBlank { tx.periode.trim() }
            val qty = resolveTxCartonQty(tx)

            val existing = accMap[key]
            if (existing == null) {
                accMap[key] = LbpSkuAcc(
                    key = key,
                    pcode = pcode,
                    productName = master?.productName?.trim()?.ifBlank { pName } ?: pName,
                    divisi = txDiv,
                    unit = unit,
                    latestDateKey = dateKey,
                    latestTxId = tx.id,
                    totalLbpCarton = qty
                )
            } else {
                existing.totalLbpCarton += qty
                if (dateKey > existing.latestDateKey || (dateKey == existing.latestDateKey && tx.id > existing.latestTxId)) {
                    existing.latestDateKey = dateKey
                    existing.latestTxId = tx.id
                    if (txDiv.isNotEmpty()) existing.divisi = txDiv
                } else if (existing.divisi.isEmpty() && txDiv.isNotEmpty()) {
                    existing.divisi = txDiv
                }
                if (existing.pcode.isEmpty() && pcode.isNotEmpty()) existing.pcode = pcode
            }
        }

        // 1. Pick up to maxAutoRows (50) newest SKUs from LBP (latest transaction date DESC, volume DESC)
        val newestSkus = accMap.values
            .filter { !coverage.isFiltered || coverage.matchesDivision(it.divisi) }
            .sortedWith(
                compareByDescending<LbpSkuAcc> { it.latestDateKey }
                    .thenByDescending { it.latestTxId }
                    .thenByDescending { it.totalLbpCarton }
                    .thenBy { it.productName.lowercase(Locale.ROOT) }
            )
            .take(maxAutoRows)

        // 2. Sort the selected <=50 newest SKUs ascending by smallest numeric division group
        val divisionSorted = newestSkus.sortedWith(
            compareBy<LbpSkuAcc>(
                { extractDivisionNumber(it.divisi) },
                { cleanDivision(it.divisi).lowercase(Locale.ROOT) },
                { -(outletCartonByKey[it.key] ?: 0.0) },
                { it.productName.lowercase(Locale.ROOT) }
            )
        )

        return divisionSorted.map { acc ->
            val outletQty = outletCartonByKey[acc.key] ?: 0.0
            val roundedAvg = if (outletQty > 0.0) {
                val avgWeekly = (outletQty / activeWeeks.toDouble()).coerceAtLeast(0.5)
                kotlin.math.round(avgWeekly * 10.0) / 10.0
            } else {
                0.0
            }
            val suggested = if (roundedAvg > 0.0) {
                computeAutoSuggestedOrder(roundedAvg, currentStock = 0.0)
            } else {
                0.0
            }
            StockCardItem(
                pcode = acc.pcode,
                productName = acc.productName,
                divisi = cleanDivision(acc.divisi),
                unit = acc.unit,
                avgWeeklyQty = roundedAvg,
                currentStock = 0.0,
                suggestedOrder = suggested,
                actualOrder = 0.0,
                manualSuggestionOverride = false
            )
        }
    }

    private fun resolveTxCartonQty(tx: TransactionEntity): Double {
        // Signed cartons (returns reduce the average). Pieces are NOT used as a fallback because
        // mixing pcs into a carton average inflated SKUs without a carton factor.
        val ctn = M245CanonicalMath.netCarton(tx)
        return if (ctn.isFinite()) ctn else 0.0
    }

    fun summarize(cards: List<StockCardEntity>): StockCardKpiSummary {
        if (cards.isEmpty()) return StockCardKpiSummary()
        val today = todayIso()
        val uniqueOutlets = HashSet<String>()
        var todayCount = 0
        var totalSku = 0
        var totalStock = 0.0
        var totalSaran = 0.0
        var totalOrder = 0.0
        var oos = 0
        var gpsVerified = 0

        cards.forEach { card ->
            if (card.visitDate == today) todayCount++
            uniqueOutlets.add(card.outletKey.ifBlank { card.outletName.lowercase(Locale.ROOT) })
            val items = parseItems(card.itemsJson)
            totalSku += items.size
            items.forEach { item ->
                totalStock += item.currentStock
                totalSaran += item.suggestedOrder
                totalOrder += item.actualOrder
                if (item.isOos) oos++
            }
            val hasGps = (card.gpsLat != null && card.gpsLng != null) ||
                resolvePhotoMeta(card).any { it.hasGps }
            if (hasGps) gpsVerified++
        }

        return StockCardKpiSummary(
            totalCards = cards.size,
            todayCards = todayCount,
            uniqueOutlets = uniqueOutlets.size,
            totalSkuRows = totalSku,
            totalCurrentStock = totalStock,
            totalSuggestedOrder = totalSaran,
            totalActualOrder = totalOrder,
            oosCount = oos,
            gpsVerifiedCount = gpsVerified
        )
    }
}
