package com.example.domain

import com.example.data.local.DailyActivityCategoryEntity
import com.example.data.local.DailyActivityEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

const val DAILY_ACTIVITY_MAX_PHOTOS = 6

val DAILY_ORDER_UNIT_PRESETS = listOf("carton", "pcs", "box", "pack", "lsn", "dus")

data class DailyOrderItem(
    val productName: String,
    val qty: Double,
    val unit: String = "carton"
) {
    fun formatQty(): String {
        val clean = if (qty.isFinite() && qty > 0.0) qty else 0.0
        val asLong = clean.toLong()
        return if (abs(clean - asLong.toDouble()) < 0.001) {
            asLong.toString()
        } else {
            M245Formatters.fmtDec1(clean)
        }
    }

    fun formatLine(): String {
        val name = productName.trim()
        val u = unit.trim().ifBlank { "carton" }
        return "$name ${formatQty()} $u".trim()
    }
}

data class DailyPhotoMeta(
    val path: String,
    val capturedAt: Long = 0L,
    val lat: Double? = null,
    val lng: Double? = null,
    val accuracyMeters: Float? = null,
    val altitudeMeters: Double? = null,
    val compassDegrees: Float? = null,
    val address: String = "",
    val caption: String = ""
) {
    val hasGps: Boolean
        get() = lat != null && lng != null && lat.isFinite() && lng.isFinite()
}

enum class DailyOutcomePreset(val label: String) {
    ORDER("Order"),
    NO_ORDER("No Order"),
    TAGIH_LUNAS("Tagih Lunas"),
    JANJI_BAYAR("Janji Bayar"),
    FOLLOW_UP("Follow-Up"),
    AUDIT_DISPLAY("Audit / Display")
}

enum class DailyActivityTone(val code: String, val label: String) {
    INFO("INFO", "Biru"),
    PURPLE("PURPLE", "Ungu"),
    PRIMARY("PRIMARY", "Hijau Hutan"),
    WARNING("WARNING", "Amber"),
    POSITIVE("POSITIVE", "Emerald");

    companion object {
        fun fromCode(code: String?): DailyActivityTone =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PRIMARY
    }
}

enum class BuiltInDailyActivityCategory(
    val code: String,
    val label: String,
    val tone: DailyActivityTone,
    val shortHint: String,
    val titlePlaceholder: String
) {
    DATA(
        code = "DATA",
        label = "Data",
        tone = DailyActivityTone.INFO,
        shortHint = "Analisa data penjualan, OA, target & stok",
        titlePlaceholder = "Contoh: Evaluasi gap omset & OA Rayon Barat"
    ),
    TRAINING_CALL(
        code = "TRAINING_CALL",
        label = "Training Call",
        tone = DailyActivityTone.PURPLE,
        shortHint = "Coaching & pendampingan salesman di lapangan",
        titlePlaceholder = "Contoh: Training call rute pasar bersama Budi"
    ),
    SUPERVISOR_CALL(
        code = "SUPERVISOR_CALL",
        label = "Supervisor Call",
        tone = DailyActivityTone.PRIMARY,
        shortHint = "Kunjungan supervisor, relasi & audit toko",
        titlePlaceholder = "Contoh: Kunjungan nego display Toko Sumber Rejeki"
    ),
    TAGIH_TAGIHAN(
        code = "TAGIH_TAGIHAN",
        label = "Tagih Tagihan",
        tone = DailyActivityTone.WARNING,
        shortHint = "Penagihan piutang, faktur jatuh tempo & konfirmasi bayar",
        titlePlaceholder = "Contoh: Penagihan faktur JT Toko Makmur Jaya"
    );

    companion object {
        fun fromCode(code: String?): BuiltInDailyActivityCategory? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

data class DailyActivityCategoryOption(
    val code: String,
    val label: String,
    val tone: DailyActivityTone,
    val isBuiltIn: Boolean,
    val shortHint: String = ""
)

enum class DailyActivityResultStatus(val code: String, val label: String) {
    SELESAI("SELESAI", "Selesai"),
    TINDAK_LANJUT("TINDAK_LANJUT", "Follow-Up"),
    TERTUNDA("TERTUNDA", "Tertunda");

    companion object {
        fun fromCode(code: String?): DailyActivityResultStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SELESAI
    }
}

enum class DailyActivityBillingStatus(val code: String, val label: String) {
    LUNAS("LUNAS", "Lunas"),
    SEBAGIAN("SEBAGIAN", "Bayar Sebagian"),
    JANJI_BAYAR("JANJI_BAYAR", "Janji Bayar"),
    GAGAL("GAGAL", "Belum Tertagih");

    companion object {
        fun fromCode(code: String?): DailyActivityBillingStatus? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

enum class DailyActivityDateScope(val label: String) {
    TODAY("Hari Ini"),
    YESTERDAY("Kemarin"),
    LAST_7_DAYS("7 Hari"),
    ALL("Semua")
}

enum class DailyActivityShareFormat(val code: String, val label: String, val subtitle: String) {
    AUTO_GRID_WA(
        code = "AUTO_GRID_WA",
        label = "Foto Grid GPS + WA",
        subtitle = "Foto grid otomatis berstempel GPS + teks format ringkas"
    ),
    WHATSAPP_TEXT_PHOTOS(
        code = "WA_TEXT_PHOTOS",
        label = "Teks WA + Foto Terpisah",
        subtitle = "Teks laporan lengkap + lampiran foto asli satu per satu"
    ),
    PDF_DOCUMENT(
        code = "PDF",
        label = "Dokumen PDF",
        subtitle = "Laporan A4 lengkap tabel & grid foto"
    ),
    PNG_CARD(
        code = "PNG",
        label = "Kartu Laporan PNG",
        subtitle = "Ringkasan visual KPI & daftar aktivitas"
    )
}

data class DailyActivityShareConfig(
    val format: DailyActivityShareFormat = DailyActivityShareFormat.AUTO_GRID_WA,
    val reportTitle: String = "Laporan Daily Activity Supervisor",
    val dateScopeLabel: String = "",
    val supervisorName: String = "",
    val bossName: String = "",
    val closingNote: String = "",
    val includePhotos: Boolean = true,
    val includeGpsMapsLink: Boolean = true,
    val compactFormat: Boolean = true,
    val singleActivityId: Long? = null
)

data class DailyActivitySummary(
    val todayDate: String = "",
    val todayCount: Int = 0,
    val totalCount: Int = 0,
    val todayDoneCount: Int = 0,
    val todayFollowUpCount: Int = 0,
    val todayPhotoCount: Int = 0,
    val todayBillingTarget: Double = 0.0,
    val todayBillingCollected: Double = 0.0,
    val todayByCategory: Map<String, Int> = emptyMap(),
    val allPhotoCount: Int = 0,
    val allBillingCollected: Double = 0.0
)

object DailyActivityAnalytics {

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun yesterdayIso(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun daysAgoIso(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun currentTimeHm(): String = SimpleDateFormat("HH:mm", Locale.US).format(Date())

    fun formatDateIndo(isoDate: String): String {
        if (isoDate.length < 10) return isoDate.ifBlank { "—" }
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate.take(10))
            if (parsed != null) {
                SimpleDateFormat("EEE, dd MMM yyyy", Locale("id", "ID")).format(parsed)
            } else {
                isoDate
            }
        } catch (_: Exception) {
            isoDate
        }
    }

    fun mergeCategories(customCategories: List<DailyActivityCategoryEntity>): List<DailyActivityCategoryOption> {
        val builtIns = BuiltInDailyActivityCategory.entries.map {
            DailyActivityCategoryOption(
                code = it.code,
                label = it.label,
                tone = it.tone,
                isBuiltIn = true,
                shortHint = it.shortHint
            )
        }
        val builtInCodes = builtIns.map { it.code.uppercase(Locale.ROOT) }.toSet()
        val customs = customCategories
            .filter { it.code.uppercase(Locale.ROOT) !in builtInCodes && it.label.isNotBlank() }
            .map {
                DailyActivityCategoryOption(
                    code = it.code,
                    label = it.label,
                    tone = DailyActivityTone.fromCode(it.colorTone),
                    isBuiltIn = false,
                    shortHint = "Kategori aktivitas kustom supervisor"
                )
            }
        return builtIns + customs
    }

    fun buildCustomCategoryCode(label: String): String {
        val slug = label.trim()
            .uppercase(Locale.ROOT)
            .replace(Regex("[^A-Z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "AKTIVITAS" }
        return "CUSTOM_${slug}_${System.currentTimeMillis() % 10000}"
    }

    fun resolveTone(
        categoryCode: String,
        customCategories: List<DailyActivityCategoryEntity>
    ): DailyActivityTone {
        BuiltInDailyActivityCategory.fromCode(categoryCode)?.let { return it.tone }
        val custom = customCategories.firstOrNull { it.code.equals(categoryCode, ignoreCase = true) }
        return DailyActivityTone.fromCode(custom?.colorTone)
    }

    fun parsePhotoPaths(photoPathsJson: String?): List<String> {
        if (photoPathsJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(photoPathsJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val path = arr.optString(i).trim()
                    if (path.isNotEmpty()) add(path)
                }
            }
        }.getOrElse { emptyList() }
    }

    fun encodePhotoPaths(paths: List<String>): String {
        val arr = JSONArray()
        paths.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(DAILY_ACTIVITY_MAX_PHOTOS)
            .forEach { arr.put(it) }
        return arr.toString()
    }

    fun existingPhotoPaths(activity: DailyActivityEntity): List<String> =
        parsePhotoPaths(activity.photoPathsJson).filter { path ->
            runCatching {
                val f = File(path)
                f.exists() && f.length() > 0L
            }.getOrDefault(false)
        }

    fun parseOrderItems(orderItemsJson: String?): List<DailyOrderItem> {
        if (orderItemsJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(orderItemsJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("productName", obj.optString("name", "")).trim()
                    val qty = obj.optDouble("qty", 0.0)
                    val unit = obj.optString("unit", "carton").trim().ifBlank { "carton" }
                    if (name.isNotEmpty() && qty.isFinite() && qty > 0.0) {
                        add(DailyOrderItem(productName = name, qty = qty, unit = unit))
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    fun encodeOrderItems(items: List<DailyOrderItem>): String {
        val arr = JSONArray()
        items.filter { it.productName.isNotBlank() && it.qty.isFinite() && it.qty > 0.0 }
            .forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("productName", item.productName.trim())
                        put("qty", item.qty)
                        put("unit", item.unit.trim().ifBlank { "carton" })
                    }
                )
            }
        return arr.toString()
    }

    fun parsePhotoMeta(photoMetaJson: String?): List<DailyPhotoMeta> {
        if (photoMetaJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(photoMetaJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("path", "").trim()
                    if (path.isEmpty()) continue
                    val lat = if (obj.has("lat") && !obj.isNull("lat")) obj.optDouble("lat").takeIf { it.isFinite() } else null
                    val lng = if (obj.has("lng") && !obj.isNull("lng")) obj.optDouble("lng").takeIf { it.isFinite() } else null
                    val acc = if (obj.has("accuracyMeters") && !obj.isNull("accuracyMeters")) {
                        obj.optDouble("accuracyMeters").takeIf { it.isFinite() }?.toFloat()
                    } else null
                    val alt = if (obj.has("altitudeMeters") && !obj.isNull("altitudeMeters")) {
                        obj.optDouble("altitudeMeters").takeIf { it.isFinite() }
                    } else null
                    val compass = if (obj.has("compassDegrees") && !obj.isNull("compassDegrees")) {
                        obj.optDouble("compassDegrees").takeIf { it.isFinite() }?.toFloat()
                    } else null
                    add(
                        DailyPhotoMeta(
                            path = path,
                            capturedAt = obj.optLong("capturedAt", 0L),
                            lat = lat,
                            lng = lng,
                            accuracyMeters = acc,
                            altitudeMeters = alt,
                            compassDegrees = compass,
                            address = obj.optString("address", "").trim(),
                            caption = obj.optString("caption", "").trim()
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    fun encodePhotoMeta(metaList: List<DailyPhotoMeta>): String {
        val arr = JSONArray()
        metaList.filter { it.path.isNotBlank() }
            .distinctBy { it.path.trim() }
            .take(DAILY_ACTIVITY_MAX_PHOTOS)
            .forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("path", m.path.trim())
                        put("capturedAt", m.capturedAt)
                        if (m.lat != null && m.lat.isFinite()) put("lat", m.lat)
                        if (m.lng != null && m.lng.isFinite()) put("lng", m.lng)
                        if (m.accuracyMeters != null && m.accuracyMeters.isFinite()) {
                            put("accuracyMeters", m.accuracyMeters.toDouble())
                        }
                        if (m.altitudeMeters != null && m.altitudeMeters.isFinite()) {
                            put("altitudeMeters", m.altitudeMeters)
                        }
                        if (m.compassDegrees != null && m.compassDegrees.isFinite()) {
                            put("compassDegrees", m.compassDegrees.toDouble())
                        }
                        put("address", m.address.trim())
                        put("caption", m.caption.trim())
                    }
                )
            }
        return arr.toString()
    }

    fun resolvePhotoMetaForActivity(activity: DailyActivityEntity): List<DailyPhotoMeta> {
        val existing = existingPhotoPaths(activity)
        if (existing.isEmpty()) return emptyList()
        val byPath = parsePhotoMeta(activity.photoMetaJson).associateBy { it.path }
        val fallbackAddr = activity.gpsAddress.trim().ifBlank {
            listOf(activity.outletName, activity.rayon).filter { it.isNotBlank() }.joinToString(" · ")
        }
        return existing.map { path ->
            val recorded = byPath[path]
            val fileTime = runCatching { File(path).lastModified() }.getOrDefault(0L)
            if (recorded != null) {
                recorded.copy(
                    capturedAt = recorded.capturedAt.takeIf { it > 0L }
                        ?: activity.gpsCapturedAt.takeIf { it > 0L }
                        ?: fileTime,
                    lat = recorded.lat ?: activity.gpsLat,
                    lng = recorded.lng ?: activity.gpsLng,
                    accuracyMeters = recorded.accuracyMeters ?: activity.gpsAccuracyMeters,
                    altitudeMeters = recorded.altitudeMeters ?: activity.gpsAltitudeMeters,
                    compassDegrees = recorded.compassDegrees ?: activity.compassDegrees,
                    address = recorded.address.ifBlank { fallbackAddr }
                )
            } else {
                DailyPhotoMeta(
                    path = path,
                    capturedAt = activity.gpsCapturedAt.takeIf { it > 0L } ?: fileTime,
                    lat = activity.gpsLat,
                    lng = activity.gpsLng,
                    accuracyMeters = activity.gpsAccuracyMeters,
                    altitudeMeters = activity.gpsAltitudeMeters,
                    compassDegrees = activity.compassDegrees,
                    address = fallbackAddr
                )
            }
        }
    }

    fun hasGpsProof(activity: DailyActivityEntity): Boolean {
        if (activity.gpsLat != null && activity.gpsLng != null &&
            activity.gpsLat.isFinite() && activity.gpsLng.isFinite()
        ) {
            return true
        }
        return parsePhotoMeta(activity.photoMetaJson).any { it.hasGps }
    }

    fun formatOutletWithChannel(outletName: String, outletChannel: String): String {
        val cleanName = outletName.trim()
        val cleanChannel = outletChannel.trim().takeIf { it.isNotBlank() && it != "—" && it != "-" }.orEmpty()
        if (cleanName.isBlank()) return ""
        if (cleanChannel.isBlank()) return cleanName
        if (cleanName.contains("($cleanChannel)", ignoreCase = true)) return cleanName
        return "$cleanName ($cleanChannel)"
    }

    fun formatActivityOutcomeHeadline(activity: DailyActivityEntity): String {
        val orders = parseOrderItems(activity.orderItemsJson)
        val outcome = activity.resultOutcome.trim()
        if (outcome.isNotBlank()) return outcome
        if (orders.isNotEmpty()) return "Order"
        return activity.resultText.trim().lineSequence().firstOrNull()?.trim().orEmpty()
            .ifBlank { DailyActivityResultStatus.fromCode(activity.resultStatus).label }
    }

    fun filterByDateScope(
        activities: List<DailyActivityEntity>,
        scope: DailyActivityDateScope,
        selectedCustomDate: String? = null
    ): List<DailyActivityEntity> {
        if (!selectedCustomDate.isNullOrBlank()) {
            return activities.filter { it.activityDate == selectedCustomDate }
        }
        val today = todayIso()
        return when (scope) {
            DailyActivityDateScope.TODAY -> activities.filter { it.activityDate == today }
            DailyActivityDateScope.YESTERDAY -> {
                val yesterday = yesterdayIso()
                activities.filter { it.activityDate == yesterday }
            }
            DailyActivityDateScope.LAST_7_DAYS -> {
                val start = daysAgoIso(6)
                activities.filter { it.activityDate >= start }
            }
            DailyActivityDateScope.ALL -> activities
        }
    }

    fun summarize(activities: List<DailyActivityEntity>): DailyActivitySummary {
        val today = todayIso()
        val todayList = activities.filter { it.activityDate == today }
        val byCat = LinkedHashMap<String, Int>()
        var todayDone = 0
        var todayFollowUp = 0
        var todayPhotos = 0
        var todayBillTarget = 0.0
        var todayBillCollected = 0.0

        for (act in todayList) {
            byCat[act.categoryCode] = (byCat[act.categoryCode] ?: 0) + 1
            when (DailyActivityResultStatus.fromCode(act.resultStatus)) {
                DailyActivityResultStatus.SELESAI -> todayDone++
                DailyActivityResultStatus.TINDAK_LANJUT -> todayFollowUp++
                DailyActivityResultStatus.TERTUNDA -> Unit
            }
            todayPhotos += existingPhotoPaths(act).size
            todayBillTarget += act.billingTargetAmount.coerceAtLeast(0.0)
            todayBillCollected += act.billingCollectedAmount.coerceAtLeast(0.0)
        }

        var allPhotos = 0
        var allBillCollected = 0.0
        for (act in activities) {
            allPhotos += existingPhotoPaths(act).size
            allBillCollected += act.billingCollectedAmount.coerceAtLeast(0.0)
        }

        return DailyActivitySummary(
            todayDate = today,
            todayCount = todayList.size,
            totalCount = activities.size,
            todayDoneCount = todayDone,
            todayFollowUpCount = todayFollowUp,
            todayPhotoCount = todayPhotos,
            todayBillingTarget = todayBillTarget,
            todayBillingCollected = todayBillCollected,
            todayByCategory = byCat,
            allPhotoCount = allPhotos,
            allBillingCollected = allBillCollected
        )
    }

    fun shiftIsoDate(isoDate: String, deltaDays: Int): String {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = fmt.parse(isoDate.take(10)) ?: Date()
            val cal = Calendar.getInstance().apply {
                time = parsed
                add(Calendar.DAY_OF_YEAR, deltaDays)
            }
            fmt.format(cal.time)
        } catch (_: Exception) {
            todayIso()
        }
    }
}
