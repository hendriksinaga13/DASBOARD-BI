package com.example.domain

import com.example.data.local.FilterPresetEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import org.json.JSONArray
import org.json.JSONObject

const val LAST_USED_FILTER_PRESET_ID = "__LAST_GLOBAL_FILTER__"

enum class FilterDimensionGroup(
    val title: String,
    val dimensions: List<FilterDimension>
) {
    WILAYAH(
        title = "Wilayah",
        dimensions = listOf(
            FilterDimension.RAYON,
            FilterDimension.KABUPATEN,
            FilterDimension.KECAMATAN
        )
    ),
    TIM_SALES(
        title = "Tim & Sales",
        dimensions = listOf(
            FilterDimension.SALESMAN,
            FilterDimension.SALES_TEAM
        )
    ),
    OUTLET(
        title = "Outlet",
        dimensions = listOf(
            FilterDimension.TIPE_OUTLET,
            FilterDimension.CHANNEL
        )
    ),
    PRODUK(
        title = "Produk",
        dimensions = listOf(
            FilterDimension.DIVISI,
            FilterDimension.SUBBRAND,
            FilterDimension.PRODUK
        )
    ),
    WAKTU(
        title = "Waktu",
        dimensions = listOf(
            FilterDimension.PERIODE,
            FilterDimension.WEEK,
            FilterDimension.TANGGAL
        )
    )
}

enum class QuickDateRangePreset(val label: String) {
    ALL("Semua"),
    TODAY("Hari Terakhir"),
    LAST_7D("7 Hari"),
    LAST_14D("14 Hari"),
    LAST_30D("30 Hari"),
    THIS_MONTH("Bulan Terakhir")
}

data class FilterPresetItem(
    val id: String,
    val name: String,
    val filterState: FilterState,
    val activeCount: Int,
    val updatedAt: Long
)

object FilterStateCodec {

    private val shortMonthsId = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    fun encode(state: FilterState): String {
        val root = JSONObject()
        root.put("fromDate", state.fromDate.trim())
        root.put("toDate", state.toDate.trim())
        root.put("transType", state.transType.code)
        root.put("query", state.query.trim())

        val monthsArr = JSONArray()
        state.activeMonths.sorted().forEach { monthsArr.put(it) }
        root.put("activeMonths", monthsArr)

        val selObj = JSONObject()
        for ((dim, values) in state.selections) {
            if (values.isEmpty()) continue
            val arr = JSONArray()
            values.sorted().forEach { arr.put(it) }
            selObj.put(dim.key, arr)
        }
        root.put("selections", selObj)
        return root.toString()
    }

    fun decode(json: String): FilterState {
        if (json.isBlank()) return FilterState()
        return runCatching {
            val root = JSONObject(json)
            val fromDate = root.optString("fromDate", "").trim()
            val toDate = root.optString("toDate", "").trim()
            val ttCode = root.optString("transType", "ALL").trim()
            val transType = TransTypeFilter.entries.firstOrNull {
                it.code.equals(ttCode, ignoreCase = true)
            } ?: TransTypeFilter.ALL
            val query = root.optString("query", "").trim()

            val activeMonths = LinkedHashSet<String>()
            val monthsArr = root.optJSONArray("activeMonths")
            if (monthsArr != null) {
                for (i in 0 until monthsArr.length()) {
                    val m = monthsArr.optString(i, "").trim()
                    if (m.isNotEmpty()) activeMonths.add(m)
                }
            }

            val selections = LinkedHashMap<FilterDimension, Set<String>>()
            val selObj = root.optJSONObject("selections")
            if (selObj != null) {
                val keys = selObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val dim = FilterDimension.entries.firstOrNull {
                        it.key.equals(key, ignoreCase = true)
                    } ?: continue
                    val arr = selObj.optJSONArray(key) ?: continue
                    val set = LinkedHashSet<String>()
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i, "").trim()
                        if (v.isNotEmpty()) set.add(v)
                    }
                    if (set.isNotEmpty()) selections[dim] = set
                }
            }

            FilterState(
                fromDate = fromDate,
                toDate = toDate,
                transType = transType,
                query = query,
                activeMonths = activeMonths,
                selections = selections
            )
        }.getOrElse { FilterState() }
    }

    fun toItem(entity: FilterPresetEntity): FilterPresetItem {
        val state = decode(entity.payloadJson)
        return FilterPresetItem(
            id = entity.presetId,
            name = entity.name,
            filterState = state,
            activeCount = state.activeFilterCount,
            updatedAt = entity.updatedAt
        )
    }

    fun sanitizeAgainstDataset(
        saved: FilterState,
        allMonths: List<String>,
        availableOptions: Map<FilterDimension, List<String>>
    ): FilterState {
        val validMonths = if (allMonths.isEmpty()) {
            saved.activeMonths
        } else {
            val intersection = saved.activeMonths.intersect(allMonths.toSet())
            if (intersection.isNotEmpty()) intersection else allMonths.toSet()
        }

        val cleanedSelections = LinkedHashMap<FilterDimension, Set<String>>()
        for ((dim, chosen) in saved.selections) {
            val availList = availableOptions[dim].orEmpty()
            if (availList.isEmpty()) {
                if (chosen.isNotEmpty()) cleanedSelections[dim] = chosen
                continue
            }
            val availByKey = availList.associateBy { opt ->
                if (dim == FilterDimension.RAYON) RayonNormalizationEngine.normalizeKey(opt)
                else opt.trim().lowercase(Locale.ROOT)
            }
            val valid = LinkedHashSet<String>()
            for (c in chosen) {
                val key = if (dim == FilterDimension.RAYON) RayonNormalizationEngine.normalizeKey(c)
                else c.trim().lowercase(Locale.ROOT)
                availByKey[key]?.let { valid.add(it) }
            }
            if (valid.isNotEmpty()) cleanedSelections[dim] = valid
        }

        return saved.copy(
            activeMonths = validMonths,
            selections = cleanedSelections
        )
    }

    fun summarizeSelection(values: Set<String>, maxFirstLen: Int = 14): String {
        if (values.isEmpty()) return ""
        val sorted = values.sorted()
        val first = sorted.first()
        val clipped = if (first.length > maxFirstLen) {
            first.take(maxFirstLen - 1) + "…"
        } else {
            first
        }
        return if (sorted.size == 1) clipped else "$clipped +${sorted.size - 1}"
    }

    fun formatDateShort(isoDate: String): String {
        val parts = isoDate.trim().split("-")
        if (parts.size != 3) return isoDate.trim()
        val monthIdx = (parts[1].toIntOrNull() ?: return isoDate) - 1
        val day = parts[2].toIntOrNull() ?: return isoDate
        val mon = shortMonthsId.getOrNull(monthIdx) ?: parts[1]
        return String.format(Locale.US, "%02d %s", day, mon)
    }

    fun formatDateRangeChip(fromDate: String, toDate: String): String {
        val f = fromDate.trim()
        val t = toDate.trim()
        return when {
            f.isNotEmpty() && t.isNotEmpty() && f == t -> formatDateShort(f)
            f.isNotEmpty() && t.isNotEmpty() -> "${formatDateShort(f)} – ${formatDateShort(t)}"
            f.isNotEmpty() -> "≥ ${formatDateShort(f)}"
            t.isNotEmpty() -> "≤ ${formatDateShort(t)}"
            else -> ""
        }
    }

    fun isoToUtcMillis(iso: String): Long? {
        val clean = iso.trim()
        if (clean.length < 10) return null
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            sdf.parse(clean.take(10))?.time
        }.getOrNull()
    }

    fun utcMillisToIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(millis))
    }

    fun resolveQuickDateRange(
        preset: QuickDateRangePreset,
        availableDays: List<String>
    ): Pair<String, String> {
        if (preset == QuickDateRangePreset.ALL) return "" to ""
        val anchorIso = availableDays.filter { it.length >= 10 }.maxOrNull()
            ?: utcMillisToIso(System.currentTimeMillis())
        val anchorMillis = isoToUtcMillis(anchorIso) ?: System.currentTimeMillis()
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = anchorMillis
        }

        return when (preset) {
            QuickDateRangePreset.ALL -> "" to ""
            QuickDateRangePreset.TODAY -> anchorIso to anchorIso
            QuickDateRangePreset.LAST_7D -> {
                cal.add(Calendar.DAY_OF_MONTH, -6)
                utcMillisToIso(cal.timeInMillis) to anchorIso
            }
            QuickDateRangePreset.LAST_14D -> {
                cal.add(Calendar.DAY_OF_MONTH, -13)
                utcMillisToIso(cal.timeInMillis) to anchorIso
            }
            QuickDateRangePreset.LAST_30D -> {
                cal.add(Calendar.DAY_OF_MONTH, -29)
                utcMillisToIso(cal.timeInMillis) to anchorIso
            }
            QuickDateRangePreset.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                utcMillisToIso(cal.timeInMillis) to anchorIso
            }
        }
    }

    fun detectActiveQuickDatePreset(
        fromDate: String,
        toDate: String,
        availableDays: List<String>
    ): QuickDateRangePreset? {
        if (fromDate.isBlank() && toDate.isBlank()) return QuickDateRangePreset.ALL
        for (preset in QuickDateRangePreset.entries) {
            if (preset == QuickDateRangePreset.ALL) continue
            val (f, t) = resolveQuickDateRange(preset, availableDays)
            if (f == fromDate.trim() && t == toDate.trim()) return preset
        }
        return null
    }
}
