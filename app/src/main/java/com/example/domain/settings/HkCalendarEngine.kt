package com.example.domain.settings

import com.example.data.local.SettingConfigEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pola hari kerja mingguan pada Mesin Kalender HK Bersama.
 */
enum class WorkWeekPattern(
    val key: String,
    val label: String,
    val shortLabel: String
) {
    MON_SAT(
        key = "MON_SAT",
        label = "Senin – Sabtu (Minggu Libur)",
        shortLabel = "Senin–Sabtu"
    ),
    MON_FRI(
        key = "MON_FRI",
        label = "Senin – Jumat (Sabtu & Minggu Libur)",
        shortLabel = "Senin–Jumat"
    );

    companion object {
        fun fromKey(key: String?): WorkWeekPattern =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: MON_SAT
    }
}

data class HolidayEntry(
    val date: String, // ISO YYYY-MM-DD
    val label: String = ""
)

data class HkCalendarConfig(
    val pattern: WorkWeekPattern = WorkWeekPattern.MON_SAT,
    val holidays: List<HolidayEntry> = emptyList()
)

data class HkRangeSummary(
    val startDate: String = "",
    val endDate: String = "",
    val totalCalendarDays: Int = 0,
    val weekendDays: Int = 0,
    val holidayDays: Int = 0,
    val workingDays: Int = 0,
    val matchedHolidays: List<HolidayEntry> = emptyList(),
    val pattern: WorkWeekPattern = WorkWeekPattern.MON_SAT
) {
    val isValidRange: Boolean
        get() = totalCalendarDays > 0
}

/**
 * 1 Mesin Kalender HK Bersama yang menyatukan HK, Start Date, dan End Date
 * untuk Target Setting, Dashboard Executive, Monitoring Outlet, dan 5 modul komersial berikutnya.
 */
object HkCalendarEngine {

    const val CONFIG_ID = "HK_CALENDAR::GLOBAL"
    const val MODULE_KEY = "HK_CALENDAR"

    private const val MAX_RANGE_DAYS = 731

    fun toEntity(config: HkCalendarConfig): SettingConfigEntity {
        val sortedHolidays = config.holidays
            .filter { it.date.length >= 10 }
            .distinctBy { it.date.take(10) }
            .sortedBy { it.date }

        val holArr = JSONArray()
        for (h in sortedHolidays) {
            holArr.put(
                JSONObject().apply {
                    put("date", h.date.take(10))
                    put("label", h.label.trim())
                }
            )
        }

        val payload = JSONObject().apply {
            put("pattern", config.pattern.key)
            put("holidays", holArr)
        }

        return SettingConfigEntity(
            configId = CONFIG_ID,
            moduleKey = MODULE_KEY,
            periodKey = "GLOBAL",
            title = "Mesin Kalender HK Bersama",
            isActive = true,
            startDate = "",
            endDate = "",
            payloadJson = payload.toString(),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun fromEntities(entities: List<SettingConfigEntity>): HkCalendarConfig {
        val entity = entities.firstOrNull { it.configId == CONFIG_ID || it.moduleKey == MODULE_KEY }
            ?: return HkCalendarConfig()
        return try {
            val obj = JSONObject(entity.payloadJson)
            val pattern = WorkWeekPattern.fromKey(obj.optString("pattern", WorkWeekPattern.MON_SAT.key))
            val holidays = ArrayList<HolidayEntry>()
            val arr = obj.optJSONArray("holidays")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val date = item.optString("date").trim().take(10)
                    if (date.length == 10) {
                        holidays.add(
                            HolidayEntry(
                                date = date,
                                label = item.optString("label").trim()
                            )
                        )
                    }
                }
            }
            HkCalendarConfig(
                pattern = pattern,
                holidays = holidays.distinctBy { it.date }.sortedBy { it.date }
            )
        } catch (_: Exception) {
            HkCalendarConfig()
        }
    }

    /**
     * Menghitung jumlah HK efektif secara inklusif dari startIso hingga endIso
     * berdasarkan pola hari kerja dan daftar tanggal merah bersama.
     */
    fun calculateRange(
        startIso: String,
        endIso: String,
        config: HkCalendarConfig
    ): HkRangeSummary {
        val startCal = parseIsoToUtcCalendar(startIso) ?: return HkRangeSummary(
            startDate = startIso,
            endDate = endIso,
            pattern = config.pattern
        )
        val endCal = parseIsoToUtcCalendar(endIso) ?: return HkRangeSummary(
            startDate = startIso,
            endDate = endIso,
            pattern = config.pattern
        )
        if (endCal.before(startCal)) {
            return HkRangeSummary(
                startDate = startIso,
                endDate = endIso,
                pattern = config.pattern
            )
        }

        val holidayMap = config.holidays.associateBy { it.date.take(10) }
        val sdf = utcIsoFormat()

        var totalDays = 0
        var weekendDays = 0
        var holidayDays = 0
        var workingDays = 0
        val matchedHolidays = ArrayList<HolidayEntry>()

        val cursor = startCal.clone() as Calendar
        while (!cursor.after(endCal) && totalDays < MAX_RANGE_DAYS) {
            totalDays++
            val dow = cursor.get(Calendar.DAY_OF_WEEK)
            val isWeekend = when (config.pattern) {
                WorkWeekPattern.MON_SAT -> dow == Calendar.SUNDAY
                WorkWeekPattern.MON_FRI -> dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
            }
            if (isWeekend) {
                weekendDays++
            } else {
                val iso = sdf.format(cursor.time)
                val hol = holidayMap[iso]
                if (hol != null) {
                    holidayDays++
                    matchedHolidays.add(hol)
                } else {
                    workingDays++
                }
            }
            cursor.add(Calendar.DAY_OF_MONTH, 1)
        }

        return HkRangeSummary(
            startDate = startIso.take(10),
            endDate = endIso.take(10),
            totalCalendarDays = totalDays,
            weekendDays = weekendDays,
            holidayDays = holidayDays,
            workingDays = workingDays,
            matchedHolidays = matchedHolidays,
            pattern = config.pattern
        )
    }

    /**
     * Menghitung HK untuk 1 bulan penuh berformat "YYYY-MM".
     */
    fun calculateMonthSummary(
        yearMonthIso: String,
        config: HkCalendarConfig
    ): HkRangeSummary {
        val cleanYm = yearMonthIso.trim()
        if (cleanYm.length < 7 || cleanYm[4] != '-') {
            val todayYm = todayIso().take(7)
            return calculateMonthSummary(todayYm, config)
        }
        val startIso = "${cleanYm.substring(0, 7)}-01"
        val cal = parseIsoToUtcCalendar(startIso) ?: return HkRangeSummary(pattern = config.pattern)
        val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val endIso = String.format(Locale.US, "%s-%02d", cleanYm.substring(0, 7), lastDay)
        return calculateRange(startIso, endIso, config)
    }

    /**
     * Menentukan HK bulan aktif berdasarkan tanggal transaksi terakhir di database (fallback bulan hari ini).
     */
    fun inferCurrentMonthHk(
        latestTransactionDay: String?,
        config: HkCalendarConfig
    ): HkRangeSummary {
        val ym = latestTransactionDay
            ?.trim()
            ?.takeIf { it.length >= 7 && it[4] == '-' }
            ?.substring(0, 7)
            ?: todayIso().take(7)
        return calculateMonthSummary(ym, config)
    }

    /**
     * Membangun grid kalender bulanan interaktif (Senin–Minggu, 7 kolom) untuk Mesin HK by Calendar.
     */
    fun calculateMonthGrid(
        yearMonthIso: String,
        config: HkCalendarConfig
    ): HkCalendarMonthGrid {
        val cleanYm = yearMonthIso.trim().takeIf { it.length >= 7 && it[4] == '-' }?.substring(0, 7)
            ?: todayIso().substring(0, 7)
        val startIso = "$cleanYm-01"
        val startCal = parseIsoToUtcCalendar(startIso) ?: parseIsoToUtcCalendar("${todayIso().substring(0, 7)}-01")!!
        val year = startCal.get(Calendar.YEAR)
        val monthZero = startCal.get(Calendar.MONTH)
        val monthOne = monthZero + 1
        val lastDay = startCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val endIso = String.format(Locale.US, "%04d-%02d-%02d", year, monthOne, lastDay)

        val firstDow = startCal.get(Calendar.DAY_OF_WEEK)
        // Monday = 0, Tuesday = 1, ..., Sunday = 6
        val leadingEmptySlots = when (firstDow) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }

        val holidayMap = config.holidays.associateBy { it.date.take(10) }
        val todayStr = todayIso()
        val cells = ArrayList<HkCalendarDayCell>(lastDay)

        val cursor = startCal.clone() as Calendar
        for (day in 1..lastDay) {
            val iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthOne, day)
            val dow = cursor.get(Calendar.DAY_OF_WEEK)
            val isWeekend = when (config.pattern) {
                WorkWeekPattern.MON_SAT -> dow == Calendar.SUNDAY
                WorkWeekPattern.MON_FRI -> dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
            }
            val hol = holidayMap[iso]
            val status = when {
                isWeekend -> HkDayStatus.WEEKEND
                hol != null -> HkDayStatus.HOLIDAY
                else -> HkDayStatus.WORKING
            }
            cells.add(
                HkCalendarDayCell(
                    isoDate = iso,
                    dayOfMonth = day,
                    dayOfWeek = dow,
                    status = status,
                    holidayLabel = hol?.label.orEmpty(),
                    isToday = iso == todayStr
                )
            )
            cursor.add(Calendar.DAY_OF_MONTH, 1)
        }

        val summary = calculateRange(startIso, endIso, config)
        val monthName = INDONESIAN_MONTHS.getOrElse(monthZero) { "Bulan $monthOne" }

        return HkCalendarMonthGrid(
            yearMonth = String.format(Locale.US, "%04d-%02d", year, monthOne),
            year = year,
            month = monthOne,
            monthTitle = "$monthName $year",
            leadingEmptySlots = leadingEmptySlots,
            cells = cells,
            summary = summary
        )
    }

    fun shiftYearMonth(yearMonthIso: String, deltaMonths: Int): String {
        val cleanYm = yearMonthIso.trim().takeIf { it.length >= 7 && it[4] == '-' }?.substring(0, 7)
            ?: todayIso().substring(0, 7)
        val cal = parseIsoToUtcCalendar("$cleanYm-01") ?: return cleanYm
        cal.add(Calendar.MONTH, deltaMonths)
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    /**
     * Toggle tanggal merah dari ketukan langsung di kalender bulanan.
     * Mengembalikan Pair(configBaru, isAdded).
     */
    fun toggleHoliday(
        dateIso: String,
        config: HkCalendarConfig,
        defaultLabel: String = ""
    ): Pair<HkCalendarConfig, Boolean> {
        val clean = dateIso.trim().take(10)
        if (clean.length < 10) return config to false
        val exists = config.holidays.any { it.date == clean }
        return if (exists) {
            config.copy(holidays = config.holidays.filterNot { it.date == clean }) to false
        } else {
            val next = (config.holidays + HolidayEntry(date = clean, label = defaultLabel.trim()))
                .distinctBy { it.date }
                .sortedBy { it.date }
            config.copy(holidays = next) to true
        }
    }

    private val INDONESIAN_MONTHS = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    private fun utcIsoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }

    private fun parseIsoToUtcCalendar(iso: String): Calendar? {
        val clean = iso.trim().take(10)
        if (clean.length < 10) return null
        return try {
            val date = utcIsoFormat().parse(clean) ?: return null
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                time = date
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        } catch (_: Exception) {
            null
        }
    }
}

enum class HkDayStatus {
    WORKING,
    WEEKEND,
    HOLIDAY
}

data class HkCalendarDayCell(
    val isoDate: String,
    val dayOfMonth: Int,
    val dayOfWeek: Int,
    val status: HkDayStatus,
    val holidayLabel: String = "",
    val isToday: Boolean = false
)

data class HkCalendarMonthGrid(
    val yearMonth: String,
    val year: Int,
    val month: Int,
    val monthTitle: String,
    val leadingEmptySlots: Int,
    val cells: List<HkCalendarDayCell>,
    val summary: HkRangeSummary
)

