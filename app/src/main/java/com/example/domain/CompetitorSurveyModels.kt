package com.example.domain

import com.example.data.local.CompetitorSurveyEntity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class SurveyPriceUnit(val code: String, val label: String) {
    PCS("PCS", "Pcs"),
    RENCENG("RENCENG", "Renceng"),
    PACK("PACK", "Pack"),
    KARTON("KARTON", "Karton");

    companion object {
        fun fromCode(code: String): SurveyPriceUnit =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: KARTON
    }
}

enum class SurveyPromoType(val code: String, val label: String) {
    TIDAK_ADA("TIDAK_ADA", "Tidak Ada"),
    DISKON_HARGA("DISKON_HARGA", "Diskon Harga"),
    BONUS_BARANG("BONUS_BARANG", "Bonus Barang"),
    DISPLAY_SEWA("DISPLAY_SEWA", "Sewa Display"),
    PROGRAM_POIN("PROGRAM_POIN", "Program Poin"),
    LAINNYA("LAINNYA", "Lainnya");

    companion object {
        fun fromCode(code: String): SurveyPromoType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TIDAK_ADA
    }
}

enum class SurveyStockStatus(val code: String, val label: String) {
    MELIMPAH("MELIMPAH", "Melimpah"),
    NORMAL("NORMAL", "Normal"),
    MENIPIS("MENIPIS", "Menipis"),
    KOSONG("KOSONG", "Kosong");

    companion object {
        fun fromCode(code: String): SurveyStockStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NORMAL
    }
}

enum class SurveyShelfVisibility(val code: String, val label: String) {
    DOMINAN("DOMINAN", "Dominan"),
    SEIMBANG("SEIMBANG", "Seimbang"),
    MINIM("MINIM", "Minim");

    companion object {
        fun fromCode(code: String): SurveyShelfVisibility =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SEIMBANG
    }
}

enum class SurveyThreatLevel(val code: String, val label: String) {
    TINGGI("TINGGI", "Tinggi"),
    SEDANG("SEDANG", "Sedang"),
    RENDAH("RENDAH", "Rendah");

    companion object {
        fun fromCode(code: String): SurveyThreatLevel =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SEDANG
    }
}

enum class CompetitorSurveyFilter(val label: String) {
    ALL("Semua"),
    HIGH_THREAT("Ancaman Tinggi"),
    WITH_PROMO("Ada Promo"),
    CHEAPER("Lebih Murah"),
    WITH_PHOTO("Ada Foto")
}

data class CompetitorBrandStat(
    val brand: String,
    val count: Int,
    val activePromoCount: Int,
    val highThreatCount: Int,
    val avgPriceGapPct: Double?
)

data class CompetitorSurveySummary(
    val totalSurveys: Int = 0,
    val uniqueBrands: Int = 0,
    val uniqueOutlets: Int = 0,
    val activePromoCount: Int = 0,
    val highThreatCount: Int = 0,
    val cheaperCount: Int = 0,
    val withPhotoCount: Int = 0,
    val topBrands: List<CompetitorBrandStat> = emptyList()
)

data class CompetitorSurveyPrefill(
    val outletKey: String = "",
    val outletNo: String = "",
    val outletName: String = "",
    val salesman: String = "—",
    val rayon: String = "—",
    val kabupaten: String = "—",
    val notes: String = "",
    val photoPath: String = ""
)

object CompetitorSurveyAnalytics {

    fun priceGapRp(competitorPrice: Double, ownPrice: Double): Double? {
        if (competitorPrice <= 0.0 || ownPrice <= 0.0) return null
        return competitorPrice - ownPrice
    }

    fun priceGapPct(competitorPrice: Double, ownPrice: Double): Double? {
        if (competitorPrice <= 0.0 || ownPrice <= 0.0) return null
        return ((competitorPrice - ownPrice) / ownPrice) * 100.0
    }

    fun isCompetitorCheaper(survey: CompetitorSurveyEntity): Boolean {
        return survey.competitorPrice > 0.0 && survey.ownPrice > 0.0 && survey.competitorPrice < survey.ownPrice
    }

    fun hasActivePromo(survey: CompetitorSurveyEntity): Boolean {
        return !survey.promoType.equals(SurveyPromoType.TIDAK_ADA.code, ignoreCase = true)
    }

    fun summarize(surveys: List<CompetitorSurveyEntity>): CompetitorSurveySummary {
        if (surveys.isEmpty()) return CompetitorSurveySummary()

        val brandGroups = surveys.groupBy { it.competitorBrand.trim().ifBlank { "Lainnya" } }
        val outletKeys = surveys.map { it.outletKey.ifBlank { it.outletName.trim() } }.distinct()

        val topBrands = brandGroups.entries.map { (brand, rows) ->
            val gaps = rows.mapNotNull { priceGapPct(it.competitorPrice, it.ownPrice) }
            CompetitorBrandStat(
                brand = brand,
                count = rows.size,
                activePromoCount = rows.count { hasActivePromo(it) },
                highThreatCount = rows.count { it.threatLevel.equals(SurveyThreatLevel.TINGGI.code, ignoreCase = true) },
                avgPriceGapPct = if (gaps.isNotEmpty()) gaps.average() else null
            )
        }.sortedWith(compareByDescending<CompetitorBrandStat> { it.count }.thenBy { it.brand })
            .take(6)

        return CompetitorSurveySummary(
            totalSurveys = surveys.size,
            uniqueBrands = brandGroups.size,
            uniqueOutlets = outletKeys.size,
            activePromoCount = surveys.count { hasActivePromo(it) },
            highThreatCount = surveys.count { it.threatLevel.equals(SurveyThreatLevel.TINGGI.code, ignoreCase = true) },
            cheaperCount = surveys.count { isCompetitorCheaper(it) },
            withPhotoCount = surveys.count { it.photoPath.isNotBlank() },
            topBrands = topBrands
        )
    }
}

object CompetitorSurveyShareFormatter {

    fun formatRupiah(value: Double): String {
        if (value <= 0.0) return "-"
        val rounded = value.roundToLong()
        return "Rp ${String.format(Locale("in", "ID"), "%,d", rounded).replace(',', '.')}"
    }

    fun formatGapLabel(competitorPrice: Double, ownPrice: Double): String? {
        val gapRp = CompetitorSurveyAnalytics.priceGapRp(competitorPrice, ownPrice) ?: return null
        val gapPct = CompetitorSurveyAnalytics.priceGapPct(competitorPrice, ownPrice) ?: return null
        val rpText = "Rp ${String.format(Locale("in", "ID"), "%,d", abs(gapRp.roundToLong())).replace(',', '.')}"
        val pctText = String.format(Locale.US, "%.1f%%", abs(gapPct))
        return when {
            gapRp < -0.5 -> "Lebih murah $rpText (-$pctText)"
            gapRp > 0.5 -> "Lebih mahal $rpText (+$pctText)"
            else -> "Harga setara (0%)"
        }
    }

    fun formatSingleForWhatsApp(survey: CompetitorSurveyEntity): String {
        val unitLabel = SurveyPriceUnit.fromCode(survey.priceUnit).label
        val promoEnum = SurveyPromoType.fromCode(survey.promoType)
        val stockLabel = SurveyStockStatus.fromCode(survey.stockStatus).label
        val shelfLabel = SurveyShelfVisibility.fromCode(survey.shelfVisibility).label
        val threatLabel = SurveyThreatLevel.fromCode(survey.threatLevel).label
        val gap = formatGapLabel(survey.competitorPrice, survey.ownPrice)

        return buildString {
            appendLine("*LAPORAN SURVEY KOMPETITOR — M245*")
            appendLine("Tanggal: ${survey.surveyDate}")
            appendLine("Outlet: ${survey.outletName}${if (survey.outletNo.isNotBlank()) " (${survey.outletNo})" else ""}")
            appendLine("Salesman / Area: ${survey.salesman} • ${survey.rayon}")
            appendLine("--------------------------------")
            appendLine("*Kompetitor:* ${survey.competitorBrand} — ${survey.competitorProduct}")
            if (survey.ownProductRef.isNotBlank()) {
                appendLine("*Produk Kita:* ${survey.ownProductRef}")
            }
            appendLine("*Harga Kompetitor:* ${formatRupiah(survey.competitorPrice)} / $unitLabel")
            if (survey.ownPrice > 0.0) {
                appendLine("*Harga Kita:* ${formatRupiah(survey.ownPrice)} / $unitLabel")
            }
            if (gap != null) {
                appendLine("*Selisih Harga:* $gap")
            }
            appendLine("*Promo:* ${promoEnum.label}${if (survey.promoDetail.isNotBlank()) " (${survey.promoDetail})" else ""}")
            appendLine("*Stok & Rak:* Stok $stockLabel • Display $shelfLabel")
            appendLine("*Tingkat Ancaman:* $threatLabel")
            if (survey.notes.isNotBlank()) {
                appendLine("*Catatan:* ${survey.notes}")
            }
            if (survey.gpsLat != null && survey.gpsLng != null) {
                appendLine()
                appendLine("*Keabsahan GPS:* ${DailyLocationHelper.formatDecimalHemisphere(survey.gpsLat, survey.gpsLng)}")
                if (survey.gpsAddress.isNotBlank()) {
                    appendLine("*Lokasi:* ${survey.gpsAddress}")
                }
                val extraParts = buildList {
                    if (survey.gpsAltitudeMeters != null) add("Ketinggian ${DailyLocationHelper.formatAltitude(survey.gpsAltitudeMeters)}")
                    if (survey.compassDegrees != null) add("Kompas ${DailyLocationHelper.formatCompass(survey.compassDegrees)}")
                }
                if (extraParts.isNotEmpty()) {
                    appendLine(extraParts.joinToString(" • "))
                }
                appendLine("*Maps:* ${DailyLocationHelper.googleMapsUrl(survey.gpsLat, survey.gpsLng)}")
            }
        }.trim()
    }

    fun formatRecapForWhatsApp(
        surveys: List<CompetitorSurveyEntity>,
        summary: CompetitorSurveySummary
    ): String {
        return buildString {
            appendLine("*REKAP SURVEY KOMPETITOR — M245*")
            appendLine("Total Temuan: ${summary.totalSurveys} survey (${summary.uniqueOutlets} outlet, ${summary.uniqueBrands} brand)")
            appendLine("Promo Aktif: ${summary.activePromoCount} • Ancaman Tinggi: ${summary.highThreatCount} • Lebih Murah: ${summary.cheaperCount}")
            if (summary.topBrands.isNotEmpty()) {
                appendLine()
                appendLine("*Brand Paling Sering Muncul:*")
                summary.topBrands.take(5).forEachIndexed { idx, b ->
                    val gapStr = b.avgPriceGapPct?.let {
                        val sign = if (it > 0) "+" else ""
                        " | Avg Gap $sign${String.format(Locale.US, "%.1f%%", it)}"
                    } ?: ""
                    appendLine("${idx + 1}. ${b.brand}: ${b.count}x (Promo ${b.activePromoCount}x)$gapStr")
                }
            }
            if (surveys.isNotEmpty()) {
                appendLine()
                appendLine("*Daftar Temuan Terbaru (maks. 12):*")
                surveys.take(12).forEachIndexed { idx, s ->
                    val unit = SurveyPriceUnit.fromCode(s.priceUnit).label
                    val promo = SurveyPromoType.fromCode(s.promoType)
                    val threat = SurveyThreatLevel.fromCode(s.threatLevel).label
                    val gap = formatGapLabel(s.competitorPrice, s.ownPrice)
                    appendLine("${idx + 1}. [${s.surveyDate}] *${s.competitorBrand} ${s.competitorProduct}* @ ${s.outletName}")
                    append("   Harga ${formatRupiah(s.competitorPrice)}/$unit")
                    if (gap != null) append(" ($gap)")
                    appendLine()
                    append("   Ancaman: $threat • Stok: ${SurveyStockStatus.fromCode(s.stockStatus).label}")
                    if (promo != SurveyPromoType.TIDAK_ADA) {
                        append(" • Promo: ${promo.label}")
                        if (s.promoDetail.isNotBlank()) append(" (${s.promoDetail})")
                    }
                    appendLine()
                }
                if (surveys.size > 12) {
                    appendLine("... dan ${surveys.size - 12} temuan lainnya (ekspor CSV untuk daftar lengkap).")
                }
            }
        }.trim()
    }
}
