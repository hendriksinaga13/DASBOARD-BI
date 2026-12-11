package com.example.domain

import com.example.data.local.ProductMasterEntity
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

data class StockCardItem(
    val pcode: String = "",
    val productName: String = "",
    val unit: String = "carton",
    val avgWeeklyQty: Double = 0.0,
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

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun nowTimeHm(): String = SimpleDateFormat("HH:mm", Locale.US).format(Date())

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
                        unit = o.optString("unit", "carton").trim().ifBlank { "carton" },
                        avgWeeklyQty = o.optDouble("avgWeeklyQty", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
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
                    put("unit", item.unit.trim().ifBlank { "carton" })
                    put("avgWeeklyQty", item.avgWeeklyQty.coerceAtLeast(0.0))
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
     * Builds smart SKU rows with auto-computed Saran Order from LBP transaction history for an outlet.
     */
    fun buildSuggestedItemsForOutlet(
        outletKey: String,
        outletName: String,
        transactions: List<TransactionEntity>,
        productMaster: List<ProductMasterEntity>,
        maxAutoRows: Int = 10
    ): List<StockCardItem> {
        val normKey = outletKey.trim().lowercase(Locale.ROOT)
        val normName = outletName.trim().lowercase(Locale.ROOT)
        if (normKey.isEmpty() && normName.isEmpty()) return emptyList()

        val masterByPcode = productMaster.associateBy { it.pcode.trim().uppercase(Locale.ROOT) }
        val masterByName = productMaster.associateBy { it.productName.trim().lowercase(Locale.ROOT) }

        val outletTx = transactions.filter { tx ->
            tx.tt == "F" && (
                (normKey.isNotEmpty() && tx.outletKey.trim().lowercase(Locale.ROOT) == normKey) ||
                    (normName.isNotEmpty() && tx.outlet.trim().lowercase(Locale.ROOT) == normName)
                )
        }
        if (outletTx.isEmpty()) return emptyList()

        val activeWeeks = outletTx
            .mapNotNull { tx ->
                val w = tx.week.trim()
                if (w.isNotEmpty()) "${tx.periode}|$w" else tx.day.take(7).takeIf { it.isNotEmpty() }
            }
            .distinct()
            .size
            .coerceAtLeast(1)
            .coerceAtMost(8)

        data class SkuAcc(
            val pcode: String,
            val productName: String,
            val unit: String,
            var totalCarton: Double = 0.0,
            var txCount: Int = 0
        )

        val accMap = LinkedHashMap<String, SkuAcc>()
        outletTx.forEach { tx ->
            val pName = tx.product.trim()
            if (pName.isEmpty() || pName == "—") return@forEach
            val pcode = tx.pcode.trim()
            val key = pcode.uppercase(Locale.ROOT).ifBlank { pName.lowercase(Locale.ROOT) }
            val master = masterByPcode[pcode.uppercase(Locale.ROOT)] ?: masterByName[pName.lowercase(Locale.ROOT)]
            val unit = master?.unit?.ifBlank { "carton" } ?: "carton"
            val qty = when {
                tx.netCarton.isFinite() && abs(tx.netCarton) > 0.0 -> abs(tx.netCarton)
                tx.qtyCarton.isFinite() && abs(tx.qtyCarton) > 0.0 -> abs(tx.qtyCarton)
                tx.netQty.isFinite() && abs(tx.netQty) > 0.0 -> abs(tx.netQty)
                else -> 0.0
            }
            val acc = accMap.getOrPut(key) {
                SkuAcc(
                    pcode = pcode,
                    productName = master?.productName?.ifBlank { pName } ?: pName,
                    unit = unit
                )
            }
            acc.totalCarton += qty
            acc.txCount += 1
        }

        return accMap.values
            .sortedByDescending { it.totalCarton }
            .take(maxAutoRows)
            .map { acc ->
                val avgWeekly = (acc.totalCarton / activeWeeks.toDouble()).coerceAtLeast(0.5)
                val roundedAvg = kotlin.math.round(avgWeekly * 10.0) / 10.0
                val suggested = computeAutoSuggestedOrder(roundedAvg, currentStock = 0.0)
                StockCardItem(
                    pcode = acc.pcode,
                    productName = acc.productName,
                    unit = acc.unit,
                    avgWeeklyQty = roundedAvg,
                    currentStock = 0.0,
                    suggestedOrder = suggested,
                    actualOrder = 0.0,
                    manualSuggestionOverride = false
                )
            }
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
