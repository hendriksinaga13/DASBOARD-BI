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
const val LAST_FILTER_SESSION_SETTING_KEY = "last_filter_session_v2"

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
                    val m = M245Formatters.normalizeFiscalPeriod(monthsArr.optString(i, ""))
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
                        val rawV = arr.optString(i, "").trim()
                        val v = if (dim == FilterDimension.PERIODE) {
                            M245Formatters.normalizeFiscalPeriod(rawV)
                        } else {
                            rawV
                        }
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
        availableOptions: Map<FilterDimension, List<String>>,
        explicitAllMonths: Boolean = false
    ): FilterState {
        val normalizedSavedMonths = saved.activeMonths
            .mapNotNull { M245Formatters.normalizeFiscalPeriod(it).takeIf { p -> p.isNotEmpty() } }
            .toSet()

        val validMonths = when {
            allMonths.isEmpty() -> normalizedSavedMonths
            explicitAllMonths -> allMonths.toSet()
            else -> {
                val intersection = normalizedSavedMonths.intersect(allMonths.toSet())
                if (intersection.isNotEmpty()) {
                    intersection
                } else {
                    allMonths.lastOrNull()?.let(::setOf) ?: emptySet()
                }
            }
        }

        val cleanedSelections = sanitizeSelectionsMap(saved.selections, availableOptions)

        return saved.copy(
            activeMonths = validMonths,
            selections = cleanedSelections
        )
    }

    fun sanitizeSelectionsMap(
        selections: Map<FilterDimension, Set<String>>,
        availableOptions: Map<FilterDimension, List<String>>
    ): Map<FilterDimension, Set<String>> {
        val cleaned = LinkedHashMap<FilterDimension, Set<String>>()
        for ((dim, chosen) in selections) {
            val normalizedChosen = if (dim == FilterDimension.PERIODE) {
                chosen.mapNotNull { M245Formatters.normalizeFiscalPeriod(it).takeIf { p -> p.isNotEmpty() } }.toSet()
            } else {
                chosen
            }
            val availList = availableOptions[dim].orEmpty()
            if (availList.isEmpty()) {
                if (normalizedChosen.isNotEmpty()) cleaned[dim] = normalizedChosen
                continue
            }
            val availByKey = availList.associateBy { opt ->
                if (dim == FilterDimension.RAYON) RayonNormalizationEngine.normalizeKey(opt)
                else opt.trim().lowercase(Locale.ROOT)
            }
            val valid = LinkedHashSet<String>()
            for (c in normalizedChosen) {
                val key = if (dim == FilterDimension.RAYON) RayonNormalizationEngine.normalizeKey(c)
                else c.trim().lowercase(Locale.ROOT)
                availByKey[key]?.let { valid.add(it) }
            }
            if (valid.isNotEmpty()) cleaned[dim] = valid
        }
        return cleaned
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

/**
 * Snapshot lengkap pengaturan filter & kontrol tampilan lintas sesi aplikasi.
 * Disimpan langsung (0ms delay) ke app_settings agar setelah app ditutup & dibuka lagi,
 * seluruh filter global, filter khusus per-tab, dan preferensi view tetap identik.
 */
data class FilterSessionSnapshot(
    val globalFilter: FilterState = FilterState(),
    val explicitAllMonths: Boolean = false,
    val localFilters: Map<FilterScope, LocalFilterState> = emptyMap(),
    val activePresetId: String? = null,
    val executiveFilterType: ExecutiveFilterType = ExecutiveFilterType.ALL,
    val pvmDim: PvmDim = PvmDim.SUBBRAND,
    val trendMode: TrendMode = TrendMode.DAY,
    val trendMetric: TrendMetric = TrendMetric.RUPIAH,
    val salesmanChartType: SalesmanChartType = SalesmanChartType.SCATTER,
    val outletTab: OutletTab = OutletTab.AKTIF,
    val outletViewMode: OutletViewMode = OutletViewMode.CARD,
    val outletSortBy: OutletSortBy = OutletSortBy.OMSET_DESC,
    val outletHealthFilter: OutletHealthFilter = OutletHealthFilter.ALL,
    val outletMissionFilter: OutletMissionFilter = OutletMissionFilter.ALL,
    val outletSearchQuery: String = "",
    val productTab: ProductTab = ProductTab.SKU,
    val productViewMode: ProductViewMode = ProductViewMode.CARD,
    val productSortBy: ProductSortBy = ProductSortBy.OMSET_DESC,
    val productQuickFilter: ProductQuickFilter = ProductQuickFilter.ALL,
    val productSearchQuery: String = "",
    val salesmanTab: SalesmanTab = SalesmanTab.SALESMAN,
    val salesmanQuickFilter: SalesmanQuickFilter = SalesmanQuickFilter.ALL,
    val salesmanSortCol: SalesmanSortCol = SalesmanSortCol.OMSET,
    val salesmanSortDesc: Boolean = true,
    val salesmanSearchQuery: String = ""
)

object FilterSessionCodec {

    fun encode(snapshot: FilterSessionSnapshot): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("globalFilter", JSONObject(FilterStateCodec.encode(snapshot.globalFilter)))
        root.put("explicitAllMonths", snapshot.explicitAllMonths)
        if (!snapshot.activePresetId.isNullOrBlank()) {
            root.put("activePresetId", snapshot.activePresetId)
        }

        val localsObj = JSONObject()
        for ((scope, local) in snapshot.localFilters) {
            if (local.isEmpty) continue
            val item = JSONObject()
            item.put("query", local.query.trim())
            item.put("transType", local.transType.code)
            val selObj = JSONObject()
            for ((dim, values) in local.selections) {
                if (values.isEmpty()) continue
                val arr = JSONArray()
                values.sorted().forEach { arr.put(it) }
                selObj.put(dim.key, arr)
            }
            item.put("selections", selObj)
            localsObj.put(scope.name, item)
        }
        root.put("localFilters", localsObj)

        root.put("executiveFilterType", snapshot.executiveFilterType.name)
        root.put("pvmDim", snapshot.pvmDim.name)
        root.put("trendMode", snapshot.trendMode.name)
        root.put("trendMetric", snapshot.trendMetric.name)
        root.put("salesmanChartType", snapshot.salesmanChartType.name)
        root.put("outletTab", snapshot.outletTab.name)
        root.put("outletViewMode", snapshot.outletViewMode.name)
        root.put("outletSortBy", snapshot.outletSortBy.name)
        root.put("outletHealthFilter", snapshot.outletHealthFilter.name)
        root.put("outletMissionFilter", snapshot.outletMissionFilter.name)
        root.put("outletSearchQuery", snapshot.outletSearchQuery)
        root.put("productTab", snapshot.productTab.name)
        root.put("productViewMode", snapshot.productViewMode.name)
        root.put("productSortBy", snapshot.productSortBy.name)
        root.put("productQuickFilter", snapshot.productQuickFilter.name)
        root.put("productSearchQuery", snapshot.productSearchQuery)
        root.put("salesmanTab", snapshot.salesmanTab.name)
        root.put("salesmanQuickFilter", snapshot.salesmanQuickFilter.name)
        root.put("salesmanSortCol", snapshot.salesmanSortCol.name)
        root.put("salesmanSortDesc", snapshot.salesmanSortDesc)
        root.put("salesmanSearchQuery", snapshot.salesmanSearchQuery)
        return root.toString()
    }

    fun decode(json: String): FilterSessionSnapshot? {
        if (json.isBlank()) return null
        return runCatching {
            val root = JSONObject(json)
            val globalObj = root.optJSONObject("globalFilter")
            val globalFilter = if (globalObj != null) {
                FilterStateCodec.decode(globalObj.toString())
            } else {
                FilterStateCodec.decode(json)
            }
            val explicitAllMonths = root.optBoolean("explicitAllMonths", false)
            val activePresetId = root.optString("activePresetId", "").trim().ifBlank { null }

            val localFilters = LinkedHashMap<FilterScope, LocalFilterState>()
            val localsObj = root.optJSONObject("localFilters")
            if (localsObj != null) {
                val scopeKeys = localsObj.keys()
                while (scopeKeys.hasNext()) {
                    val scopeName = scopeKeys.next()
                    val scope = FilterScope.entries.firstOrNull {
                        it.name.equals(scopeName, ignoreCase = true)
                    } ?: continue
                    val item = localsObj.optJSONObject(scopeName) ?: continue
                    val q = item.optString("query", "").trim()
                    val ttCode = item.optString("transType", "ALL").trim()
                    val tt = TransTypeFilter.entries.firstOrNull {
                        it.code.equals(ttCode, ignoreCase = true)
                    } ?: TransTypeFilter.ALL
                    val selMap = LinkedHashMap<FilterDimension, Set<String>>()
                    val selObj = item.optJSONObject("selections")
                    if (selObj != null) {
                        val dimKeys = selObj.keys()
                        while (dimKeys.hasNext()) {
                            val dk = dimKeys.next()
                            val dim = FilterDimension.entries.firstOrNull {
                                it.key.equals(dk, ignoreCase = true)
                            } ?: continue
                            val arr = selObj.optJSONArray(dk) ?: continue
                            val set = LinkedHashSet<String>()
                            for (i in 0 until arr.length()) {
                                val rawV = arr.optString(i, "").trim()
                                val v = if (dim == FilterDimension.PERIODE) {
                                    M245Formatters.normalizeFiscalPeriod(rawV)
                                } else {
                                    rawV
                                }
                                if (v.isNotEmpty()) set.add(v)
                            }
                            if (set.isNotEmpty()) selMap[dim] = set
                        }
                    }
                    val local = LocalFilterState(query = q, transType = tt, selections = selMap)
                    if (!local.isEmpty) localFilters[scope] = local
                }
            }

            fun <T : Enum<T>> parseEnum(entries: List<T>, key: String, fallback: T): T {
                val raw = root.optString(key, "").trim()
                if (raw.isEmpty()) return fallback
                return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
            }

            FilterSessionSnapshot(
                globalFilter = globalFilter,
                explicitAllMonths = explicitAllMonths,
                localFilters = localFilters,
                activePresetId = activePresetId,
                executiveFilterType = parseEnum(ExecutiveFilterType.entries, "executiveFilterType", ExecutiveFilterType.ALL),
                pvmDim = parseEnum(PvmDim.entries, "pvmDim", PvmDim.SUBBRAND),
                trendMode = parseEnum(TrendMode.entries, "trendMode", TrendMode.DAY),
                trendMetric = parseEnum(TrendMetric.entries, "trendMetric", TrendMetric.RUPIAH),
                salesmanChartType = parseEnum(SalesmanChartType.entries, "salesmanChartType", SalesmanChartType.SCATTER),
                outletTab = parseEnum(OutletTab.entries, "outletTab", OutletTab.AKTIF),
                outletViewMode = parseEnum(OutletViewMode.entries, "outletViewMode", OutletViewMode.CARD),
                outletSortBy = parseEnum(OutletSortBy.entries, "outletSortBy", OutletSortBy.OMSET_DESC),
                outletHealthFilter = parseEnum(OutletHealthFilter.entries, "outletHealthFilter", OutletHealthFilter.ALL),
                outletMissionFilter = parseEnum(OutletMissionFilter.entries, "outletMissionFilter", OutletMissionFilter.ALL),
                outletSearchQuery = root.optString("outletSearchQuery", ""),
                productTab = parseEnum(ProductTab.entries, "productTab", ProductTab.SKU),
                productViewMode = parseEnum(ProductViewMode.entries, "productViewMode", ProductViewMode.CARD),
                productSortBy = parseEnum(ProductSortBy.entries, "productSortBy", ProductSortBy.OMSET_DESC),
                productQuickFilter = parseEnum(ProductQuickFilter.entries, "productQuickFilter", ProductQuickFilter.ALL),
                productSearchQuery = root.optString("productSearchQuery", ""),
                salesmanTab = parseEnum(SalesmanTab.entries, "salesmanTab", SalesmanTab.SALESMAN),
                salesmanQuickFilter = parseEnum(SalesmanQuickFilter.entries, "salesmanQuickFilter", SalesmanQuickFilter.ALL),
                salesmanSortCol = parseEnum(SalesmanSortCol.entries, "salesmanSortCol", SalesmanSortCol.OMSET),
                salesmanSortDesc = root.optBoolean("salesmanSortDesc", true),
                salesmanSearchQuery = root.optString("salesmanSearchQuery", "")
            )
        }.getOrNull()
    }

    fun sanitizeLocalFilters(
        localFilters: Map<FilterScope, LocalFilterState>,
        availableOptions: Map<FilterDimension, List<String>>
    ): Map<FilterScope, LocalFilterState> {
        if (localFilters.isEmpty()) return emptyMap()
        val cleaned = LinkedHashMap<FilterScope, LocalFilterState>()
        for ((scope, local) in localFilters) {
            val nextSel = FilterStateCodec.sanitizeSelectionsMap(local.selections, availableOptions)
            val nextLocal = local.copy(selections = nextSel)
            if (!nextLocal.isEmpty) cleaned[scope] = nextLocal
        }
        return cleaned
    }
}
