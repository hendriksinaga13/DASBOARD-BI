package com.example.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.domain.settings.AchievementBand
import com.example.domain.settings.SettingModule
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

enum class ActivePageExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    PDF(
        label = "PDF",
        extension = "pdf",
        mimeType = "application/pdf"
    ),
    IMAGE_PNG(
        label = "Gambar",
        extension = "png",
        mimeType = "image/png"
    ),
    EXCEL_XLSX(
        label = "Excel",
        extension = "xlsx",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    )
}

data class ActivePageExportDocument(
    val fileSlug: String,
    val title: String,
    val subtitle: String,
    val sheetName: String,
    val filterSummary: String,
    val generatedAtLabel: String,
    val kpis: List<Pair<String, String>>,
    val headers: List<String>,
    val rows: List<List<Any?>>,
    val decimalColumnIndices: Set<Int> = emptySet(),
    val pdfColIndices: List<Int> = headers.indices.take(6).toList(),
    val pdfColWeights: List<Float> = emptyList(),
    val extraSheets: List<M245ExcelXlsxWriter.XlsxSheet> = emptyList()
)

/**
 * Context-aware export engine for the currently active screen in M245.
 * Builds a single structured document from active tab + active filters, then renders
 * native A4 PDF, HD PNG Poster (Forest Slate & Warm Linen), or genuine Excel (.xlsx).
 */
object ActivePageExportEngine {

    private val COLOR_PRIMARY = Color.rgb(31, 78, 70)        // Deep Forest Slate
    private val COLOR_BG_LIGHT = Color.rgb(246, 244, 239)    // Warm Linen
    private val COLOR_CARD = Color.rgb(255, 253, 249)        // Warm Ivory
    private val COLOR_BORDER = Color.rgb(228, 222, 211)      // Warm Linen Hairline
    private val COLOR_ZEBRA = Color.rgb(250, 248, 243)       // Soft Oat Zebra
    private val COLOR_INK = Color.rgb(28, 35, 33)            // Deep Pine Charcoal
    private val COLOR_MUTED = Color.rgb(98, 110, 105)        // Muted Moss
    private val COLOR_BANNER_SUB = Color.rgb(215, 236, 229)  // Soft Sage Banner Text
    private val COLOR_TABLE_HEAD_BG = Color.rgb(235, 243, 240)

    fun activePageDisplayName(
        uiState: DashboardUiState,
        activeSettingModule: SettingModule?
    ): String = when (uiState.activeTab) {
        AppTab.OVERVIEW -> if (uiState.homeSubTab == HomeSubTab.EXECUTIVE) "Executive" else "Overview"
        AppTab.OUTLET -> "Outlet (${uiState.outletTab.label})"
        AppTab.SALESMAN -> "Salesman"
        AppTab.PRODUK -> "Produk"
        AppTab.INSIGHT -> "Insight"
        AppTab.DAILY_ACTIVITY -> "Daily Activity"
        AppTab.STOCK_CARD -> "Kartu Stok"
        AppTab.SURVEY -> "Survey Kompetitor"
        AppTab.DATA -> "Data & File"
        AppTab.PENGATURAN -> activeSettingModule?.title ?: "Pengaturan"
    }

    fun buildDocument(
        uiState: DashboardUiState,
        settingsState: SettingsHubUiState,
        computed: DashboardComputedData
    ): ActivePageExportDocument {
        val generatedAt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        val filterSummary = buildFilterSummary(uiState, computed)

        return when (uiState.activeTab) {
            AppTab.OVERVIEW -> if (uiState.homeSubTab == HomeSubTab.EXECUTIVE) {
                buildExecutiveDocument(uiState, settingsState, filterSummary, generatedAt)
            } else {
                buildOverviewDocument(computed, filterSummary, generatedAt)
            }
            AppTab.OUTLET -> buildOutletDocument(uiState, computed, filterSummary, generatedAt)
            AppTab.SALESMAN -> buildSalesmanDocument(computed, filterSummary, generatedAt)
            AppTab.PRODUK -> buildProductDocument(computed, filterSummary, generatedAt)
            AppTab.INSIGHT -> buildInsightDocument(uiState, filterSummary, generatedAt)
            AppTab.DAILY_ACTIVITY -> buildDailyActivityDocument(uiState, filterSummary, generatedAt)
            AppTab.STOCK_CARD -> buildStockCardDocument(uiState, filterSummary, generatedAt)
            AppTab.SURVEY -> buildSurveyDocument(uiState, filterSummary, generatedAt)
            AppTab.DATA -> buildDataDocument(uiState, computed, filterSummary, generatedAt)
            AppTab.PENGATURAN -> buildSettingsDocument(settingsState, filterSummary, generatedAt)
        }
    }

    fun renderToFile(
        outputDir: File,
        doc: ActivePageExportDocument,
        format: ActivePageExportFormat
    ): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "m245_${doc.fileSlug}_$stamp.${format.extension}"
        return when (format) {
            ActivePageExportFormat.EXCEL_XLSX -> renderExcelXlsx(outputDir, fileName, doc)
            ActivePageExportFormat.PDF -> renderPdf(outputDir, fileName, doc)
            ActivePageExportFormat.IMAGE_PNG -> renderPng(outputDir, fileName, doc)
        }
    }

    // ===================== PER-SCREEN DOCUMENT BUILDERS =====================

    private fun buildExecutiveDocument(
        uiState: DashboardUiState,
        settingsState: SettingsHubUiState,
        filterSummary: String,
        generatedAt: String
    ): ActivePageExportDocument {
        val exec = settingsState.executiveSummary
        val scorecards = exec.salesmanScorecards
        val kpis = listOf(
            "Skor Executive" to M245Formatters.pct(exec.overallExecutiveScorePct),
            "Total Omset" to M245Formatters.compactRp(exec.totalActualOmset),
            "Target Omset" to M245Formatters.compactRp(exec.totalTargetOmset),
            "Capai Omset" to M245Formatters.pct(exec.overallOmsetPct),
            "Produktivitas" to M245Formatters.pct(exec.overallProductivityPct),
            "Est. Insentif" to M245Formatters.compactRp(exec.totalEstimatedIncentiveRp)
        )

        val headers: List<String>
        val rows: List<List<Any?>>
        val decimalCols: Set<Int>
        val pdfCols: List<Int>
        val pdfWeights: List<Float>

        if (scorecards.isNotEmpty()) {
            headers = listOf(
                "Salesman", "Rayon", "DMP", "Target Omset", "Actual Omset",
                "Capai %", "Prod %", "EC", "OA", "Skor %", "Est. Insentif"
            )
            rows = scorecards.map { s ->
                listOf(
                    s.salesman,
                    s.rayon.ifBlank { "—" },
                    s.dmpCount,
                    s.targetOmset.roundToLong(),
                    s.actualOmset.roundToLong(),
                    s.omsetPct,
                    s.productivityAvgPct,
                    s.actualEc,
                    s.actualOa,
                    s.overallScorePct,
                    s.estimatedIncentiveRp.roundToLong()
                )
            }
            decimalCols = setOf(5, 6, 7, 9)
            pdfCols = listOf(0, 3, 4, 5, 8, 9)
            pdfWeights = listOf(2.4f, 1.5f, 1.5f, 1.0f, 0.8f, 1.0f)
        } else {
            headers = listOf("Modul", "Nama Aturan", "Target / Basis", "Realisasi", "Pencapaian %", "Status")
            val combined = mutableListOf<List<Any?>>()
            (exec.activeOmsetEvals + exec.activeProductivityEvals).distinctBy { it.rule.id }.forEach { ev ->
                combined.add(
                    listOf(
                        "Target",
                        ev.rule.name,
                        if (ev.rule.effectiveTotalOmset > 0) ev.rule.effectiveTotalOmset.roundToLong() else ev.rule.targetCarton,
                        if (ev.rule.effectiveTotalOmset > 0) ev.omsetAchievement.actual.roundToLong() else ev.cartonAchievement.actual,
                        ev.primaryPct,
                        bandLabel(ev.primaryBand)
                    )
                )
            }
            exec.activeFocusEvals.forEach { f ->
                combined.add(listOf("Produk Fokus", f.rule.name, f.rule.targetOmset.roundToLong(), f.omsetAchievement.actual.roundToLong(), f.overallPct, bandLabel(f.overallBand)))
            }
            exec.activeNplEvals.forEach { n ->
                combined.add(listOf("NPL", n.rule.name, n.rule.targetOa, n.actualOa, n.overallPct, bandLabel(n.overallBand)))
            }
            exec.activeMustHaveEvals.forEach { m ->
                combined.add(listOf("Must Have", m.rule.name, m.baseOutletCount, m.compliantCount, m.compliancePct, bandLabel(m.overallBand)))
            }
            exec.activeProgramEvals.forEach { p ->
                combined.add(listOf("Program", p.rule.name, p.totalParticipatingOutlets, p.qualifiedOutletsCount, p.totalEstimatedClaimRp.roundToLong(), "${p.qualifiedOutletsCount} Lolos"))
            }
            exec.activeIncentiveEvals.forEach { inc ->
                combined.add(listOf("Insentif", inc.rule.name, inc.totalSalesmenCount, inc.qualifiedSalesmenCount, inc.totalPayoutRp.roundToLong(), "${inc.qualifiedSalesmenCount} Qualified"))
            }
            rows = combined
            decimalCols = setOf(4)
            pdfCols = listOf(0, 1, 2, 3, 4, 5)
            pdfWeights = listOf(1.2f, 2.4f, 1.3f, 1.3f, 1.0f, 1.1f)
        }

        val extraSheets = mutableListOf<M245ExcelXlsxWriter.XlsxSheet>()
        val commercialRows = buildCommercialRulesRows(settingsState)
        if (scorecards.isNotEmpty() && commercialRows.isNotEmpty()) {
            extraSheets.add(
                M245ExcelXlsxWriter.XlsxSheet(
                    name = "Modul Komersial",
                    title = "Ringkasan 6 Modul Komersial M245",
                    subtitle = "Filter Executive: ${uiState.executiveFilterType.label}",
                    filterSummary = filterSummary,
                    headers = listOf("Modul", "Nama Aturan", "Salesman", "Periode", "Realisasi", "Pencapaian %", "Status"),
                    rows = commercialRows,
                    decimalColumnIndices = setOf(5)
                )
            )
        }

        return ActivePageExportDocument(
            fileSlug = "executive",
            title = "Laporan Executive Dashboard",
            subtitle = "Target, Produktivitas & Modul Komersial · HK ${exec.maxHkRealized}/${exec.primaryTargetHk}",
            sheetName = "Executive",
            filterSummary = filterSummary,
            generatedAtLabel = generatedAt,
            kpis = kpis,
            headers = headers,
            rows = rows,
            decimalColumnIndices = decimalCols,
            pdfColIndices = pdfCols,
            pdfColWeights = pdfWeights,
            extraSheets = extraSheets
        )
    }

    private fun buildCommercialRulesRows(settingsState: SettingsHubUiState): List<List<Any?>> {
        val exec = settingsState.executiveSummary
        val list = mutableListOf<List<Any?>>()
        (exec.activeOmsetEvals + exec.activeProductivityEvals).distinctBy { it.rule.id }.forEach { ev ->
            list.add(listOf("Target", ev.rule.name, ev.rule.salesman.ifBlank { "Semua" }, "${ev.rule.startDate} s/d ${ev.rule.endDate}", M245Formatters.compactRp(ev.omsetAchievement.actual), ev.primaryPct, bandLabel(ev.primaryBand)))
        }
        exec.activeFocusEvals.forEach { f ->
            list.add(listOf("Produk Fokus", f.rule.name, f.rule.salesman.ifBlank { "Semua" }, "${f.rule.startDate} s/d ${f.rule.endDate}", M245Formatters.compactRp(f.omsetAchievement.actual), f.overallPct, bandLabel(f.overallBand)))
        }
        exec.activeNplEvals.forEach { n ->
            list.add(listOf("NPL", n.rule.name, n.rule.salesman.ifBlank { "Semua" }, "${n.rule.startDate} s/d ${n.rule.endDate}", "OA ${n.actualOa} · RO ${n.actualRepeatOrder}", n.overallPct, bandLabel(n.overallBand)))
        }
        exec.activeMustHaveEvals.forEach { m ->
            list.add(listOf("Must Have", m.rule.name, m.rule.salesman.ifBlank { "Semua" }, "${m.rule.startDate} s/d ${m.rule.endDate}", "${m.compliantCount}/${m.baseOutletCount} Outlet", m.compliancePct, bandLabel(m.overallBand)))
        }
        exec.activeProgramEvals.forEach { p ->
            list.add(listOf("Program", p.rule.name, p.rule.salesman.ifBlank { "Semua" }, "${p.rule.startDate} s/d ${p.rule.endDate}", "${p.qualifiedOutletsCount} Outlet · Klaim ${M245Formatters.compactRp(p.totalEstimatedClaimRp)}", 0.0, "Aktif"))
        }
        exec.activeIncentiveEvals.forEach { inc ->
            list.add(listOf("Insentif", inc.rule.name, inc.rule.salesman.ifBlank { "Semua" }, "${inc.rule.startDate} s/d ${inc.rule.endDate}", M245Formatters.compactRp(inc.totalPayoutRp), 0.0, "${inc.qualifiedSalesmenCount}/${inc.totalSalesmenCount} Qualified"))
        }
        return list
    }

    private fun buildOverviewDocument(
        computed: DashboardComputedData,
        filterSummary: String,
        generatedAt: String
    ): ActivePageExportDocument {
        val k = computed.kpi
        val kpis = listOf(
            "Total Omset" to M245Formatters.compactRp(k.omset),
            "Qty Karton" to "${M245Formatters.fmtDec1(k.qtyCarton)} ktn",
            "Outlet Aktif (OA)" to "${M245Formatters.fmtInt(k.oa)} / ${M245Formatters.fmtInt(k.masterCount)}",
            "Coverage OA" to M245Formatters.pct(k.coveragePct),
            "Efektif Call (EC)" to M245Formatters.fmtDec1(k.efektifCall),
            "Return Rate" to M245Formatters.pct(k.retRate)
        )

        val headers = listOf("Kategori", "Item", "Omset (Rp)", "Kontribusi %", "Detail Tambahan")
        val rows = mutableListOf<List<Any?>>()
        computed.channels.forEach { ch ->
            rows.add(listOf("Channel", ch.label, ch.value.roundToLong(), ch.sharePct, "Distribusi Channel"))
        }
        computed.topSalesmen.take(10).forEachIndexed { idx, s ->
            rows.add(listOf("Top Salesman #${idx + 1}", s.label, s.value.roundToLong(), s.sharePct, s.subtitle))
        }
        computed.topProducts.take(10).forEachIndexed { idx, p ->
            rows.add(listOf("Top Produk #${idx + 1}", p.label, p.value.roundToLong(), p.sharePct, p.subtitle))
        }
        computed.regions.take(10).forEach { r ->
            rows.add(listOf("Wilayah", r.kabupaten, r.omset.roundToLong(), r.sharePct, "OA ${r.oa} · ${r.lineCount} baris"))
        }

        val extraSheets = mutableListOf<M245ExcelXlsxWriter.XlsxSheet>()
        if (computed.trend.points.isNotEmpty()) {
            extraSheets.add(
                M245ExcelXlsxWriter.XlsxSheet(
                    name = "Tren Penjualan",
                    title = "Tren Penjualan Overview",
                    subtitle = "Arah: ${computed.trend.direction} · ${computed.trend.interpretation}",
                    filterSummary = filterSummary,
                    headers = listOf("Periode / Tanggal", "Label", "Nilai"),
                    rows = computed.trend.points.map { pt -> listOf(pt.key, pt.label, pt.value.roundToLong()) }
                )
            )
        }

        return ActivePageExportDocument(
            fileSlug = "overview",
            title = "Laporan Overview Penjualan",
            subtitle = "Ringkasan KPI, Channel, Top Salesman, Top Produk & Wilayah",
            sheetName = "Overview",
            filterSummary = filterSummary,
            generatedAtLabel = generatedAt,
            kpis = kpis,
            headers = headers,
            rows = rows,
            decimalColumnIndices = setOf(3),
            pdfColIndices = listOf(0, 1, 2, 3, 4),
            pdfColWeights = listOf(1.6f, 2.5f, 1.5f, 1.0f, 1.8f),
            extraSheets = extraSheets
        )
    }

    private fun buildOutletDocument(
        uiState: DashboardUiState,
        computed: DashboardComputedData,
        filterSummary: String,
        generatedAt: String
    ): ActivePageExportDocument {
        val baseList = when (uiState.outletTab) {
            OutletTab.AKTIF -> computed.outletRowsAktif
            OutletTab.BELUM -> computed.outletRowsBelum
            OutletTab.SEMUA -> computed.outletRowsSemua
        }
        val q = uiState.outletSearchQuery.trim()
        val matched = baseList.filter { row ->
            val matchHealth = when (uiState.outletHealthFilter) {
                OutletHealthFilter.ALL -> true
                OutletHealthFilter.TERCAPAI -> row.healthStatus == OutletHealthStatus.TERCAPAI
                OutletHealthFilter.DI_BAWAH_TARGET -> row.healthStatus == OutletHealthStatus.DI_BAWAH_TARGET
                OutletHealthFilter.PRIORITAS -> uiState.outletFollowUps[row.key]?.isPriority == true
            }
            if (!matchHealth) return@filter false
            if (q.isEmpty()) return@filter true
            row.name.contains(q, ignoreCase = true) ||
                row.outletNo.contains(q, ignoreCase = true) ||
                row.salesman.contains(q, ignoreCase = true) ||
                row.rayon.contains(q, ignoreCase = true) ||
                row.kabupaten.contains(q, ignoreCase = true) ||
                row.tipe.contains(q, ignoreCase = true)
        }
        val filtered = when (uiState.outletSortBy) {
            OutletSortBy.OMSET_DESC -> matched.sortedWith(
                compareByDescending<OutletMonitoringRow> { it.capaiOms }.thenByDescending { it.tgtOms }
            )
            OutletSortBy.GAP_WORST -> matched.sortedWith(
                compareBy<OutletMonitoringRow> { it.gapOms }.thenByDescending { it.tgtOms }
            )
            OutletSortBy.TARGET_DESC -> matched.sortedByDescending { it.tgtOms }
            OutletSortBy.LAST_ORDER_OLDEST -> matched.sortedWith(
                compareBy<OutletMonitoringRow> { it.lastOrderDate.ifBlank { "9999-99-99" } }
                    .thenByDescending { it.tgtOms }
            )
            OutletSortBy.NAME_ASC -> matched.sortedBy { it.name.lowercase(Locale.ROOT) }
        }

        val totalCapai = filtered.sumOf { it.capaiOms }
        val totalTgt = filtered.sumOf { it.tgtOms }
        val totalGap = filtered.sumOf { it.gapOms }
        val totalCtn = filtered.sumOf { it.capaiCtn }
        val achieved = filtered.count { it.healthStatus == OutletHealthStatus.TERCAPAI }
        val notYet = filtered.count { it.isNotYet }

        val kpis = listOf(
            "Jumlah Outlet" to "${M245Formatters.fmtInt(filtered.size)} (${uiState.outletTab.label})",
            "Capai Omset" to M245Formatters.compactRp(totalCapai),
            "Target 5W/13W" to M245Formatters.compactRp(totalTgt),
            "Total Gap" to M245Formatters.compactRp(totalGap),
            "Capai Karton" to "${M245Formatters.fmtDec1(totalCtn)} ktn",
            "Tercapai / Belum" to "$achieved / $notYet"
        )

        val headers = listOf(
            "No Outlet", "Nama Outlet", "Salesman", "Rayon", "Tipe", "Status",
            "Avg 5W", "Avg 13W", "Avg LM", "Target Omset", "Capai Omset",
            "Gap Omset", "Capai %", "Capai Ktn", "Order Terakhir", "Follow-Up"
        )
        val rows = filtered.map { o ->
            val fu = uiState.outletFollowUps[o.key]
            listOf(
                o.outletNo,
                o.name,
                o.salesman,
                o.rayon,
                o.tipe,
                o.healthStatus.label,
                o.avg5wOms.roundToLong(),
                o.avg13wOms.roundToLong(),
                o.avgLmOms.roundToLong(),
                o.tgtOms.roundToLong(),
                o.capaiOms.roundToLong(),
                o.gapOms.roundToLong(),
                o.achievementPct,
                o.capaiCtn,
                o.lastOrderDate.ifBlank { "—" },
                OutletFollowUpStatus.fromCode(fu?.status).label
            )
        }

        return ActivePageExportDocument(
            fileSlug = "outlet_${uiState.outletTab.name.lowercase(Locale.ROOT)}",
            title = "Monitoring Outlet — ${uiState.outletTab.label}",
            subtitle = "Urutan: ${uiState.outletSortBy.label} · Status: ${uiState.outletHealthFilter.label}",
            sheetName = "Outlet ${uiState.outletTab.label}",
            filterSummary = filterSummary,
            generatedAtLabel = generatedAt,
            kpis = kpis,
            headers = headers,
            rows = rows,
            decimalColumnIndices = setOf(12, 13),
            pdfColIndices = listOf(1, 2, 3, 9, 10, 12),
            pdfColWeights = listOf(2.6f, 1.5f, 1.2f, 1.4f, 1.4f, 0.9f)
        )
    }

    private fun buildSalesmanDocument(
        computed: DashboardComputedData,
        filterSummary: String,
        generatedAt: String
    ): ActivePageExportDocument {
        val list = computed.salesmanTable
        val k = computed.salesmanKpi
        val kpis = listOf(
            "Salesman Aktif" to M245Formatters.fmtInt(computed.activeSalesmanCount),
            "Total Omset" to M245Formatters.compactRp(k.omset),
            "Qty Karton" to "${M245Formatters.fmtDec1(k.qtyCarton)} ktn",
            "Total OA" to M245Formatters.fmtInt(k.oa),
            "Total Faktur" to M245Formatters.fmtInt(k.invoices),
            "Rata-rata EC" to M245Formatters.fmtDec1(k.efektifCall)
        )
        val headers = listOf(
            "Salesman", "Omset (Rp)", "Kontribusi %", "Qty Karton", "OA",
            "EC", "Faktur", "Baris", "Avg 5W", "Avg 13W", "Avg LM"
        )
        val rows = list.map { s ->
            listOf(
                s.salesman,
                s.omset.roundToLong(),
                s.sharePct,
                s.qtyCarton,
                s.oa,
                s.efektifCall,
                s.invoices,
                s.lineCount,
                s.avg5wOmset.roundToLong(),
                s.avg13wOmset.roundToLong(),
                s.avgLmOmset.roundToLong()
            )
        }
        return ActivePageExportDocument(
            fileSlug = "salesman",
            title = "Laporan Performa Salesman",
            subtitle = "Peringkat kontribusi omset, karton, OA, EC & benchmark 5W/13W/LM",
            sheetName = "Salesman",
            filterSummary = filterSummary,
            generatedAtLabel = generatedAt,
            kpis = kpis,
            headers = headers,
            rows = rows,
            decimalColumnIndices = setOf(2, 3, 5),
            pdfColIndices = listOf(0, 1, 2, 3, 4, 5),
            pdfColWeights = listOf(2.5f, 1.7f, 1.0f, 1.1f, 0.8f, 0.8f)
        )
    }

    private fun buildProductDocument(
        computed: DashboardComputedData,
        filterSummary: String,
        generatedAt: String
    ): ActivePageExportDocument {
        val list = computed.productTable
        val k = computed.productKpi
        val kpis = listOf(
            "SKU Aktif" to M245Formatters.fmtInt(computed.activeSkuCount),
            "Subbrand Aktif" to M245Formatters.fmtInt(computed.activeSubbrandCount),
            "Total Omset" to M245Formatters.compactRp(k.omset),
            "Qty Karton" to "${M245Formatters.fmtDec1(k.qtyCarton)} ktn",
            "Total Baris" to M245Formatters.fmtInt(k.lines),
            "Return Rate" to M245Formatters.pct(k.retRate)
        )
        val headers = listOf(
            "Pcode", "Produk / SKU", "Subbrand", "Divisi", "Kemasan",
            "Qty Karton", "Omset (Rp)", "Kontribusi %", "Avg 5W", "Avg 13W", "Avg LM", "Baris"
        )
        val rows = list.map { p ->
            listOf(
                p.pcode,
                p.product,
                p.subbrand,
                p.divisi,
                p.kemasan,
                p.qtyCarton,
                p.omset.roundToLong(),
                p.sharePct,
                p.avg5wOmset.roundToLong(),
                p.avg13wOmset.roundToLong(),
                p.avgLmOmset.roundToLong(),
                p.lineCount
            )
        }
        return ActivePageExportDocument(
            fileSlug = "produk",
            title = "Laporan Kontribusi Produk & SKU",
            subtitle = "Pergerakan karton, omset, share & pembanding historis",
            sheetName = "Produk SKU",
            filterSummary = filterSummary,
            generatedAtLabel = generatedAt,
            kpis = kpis,
            headers = headers,
            rows = rows,
            decimalColumnIndices = setOf(5, 7),
            pdfColIndices = listOf(1, 2, 3, 5, 6, 7),
            pdfColWeights = listOf(2.8f, 1.4f, 1.0f, 1.1f, 1.5f, 0.9f)
        )
    }

    private fun buildInsightDocument(
        uiState: DashboardUiState,
        filterSummary: String,
        generatedAt: String
    ): ActivePageExportDocument {
        val sum = uiState.insightSummary
        val kpis = listOf(
            "Insight Aktif" to M245Formatters.fmtInt(sum.activeCount),
            "Kritis" to M245Formatters.fmtInt(sum.criticalCount),
            "Perhatian" to M245Formatters.fmtInt(sum.warningCount),
            "Peluang" to M245Formatters.fmtInt(sum.opportunityCount),
            "Diproses" to M245Formatters.fmtInt(sum.inProgressCount),
            "Selesai" to M245Formatters.fmtInt(sum.doneCount)
        )
        val headers = listOf(
            "Prioritas", "Kategori", "Judul Insight", "Dampak", "Analisa",
            "Rekomendasi Aksi", "Status", "Catatan"
        )
        val rows = uiState.insights.map { it ->
            listOf(
                it.severity.label,
                it.category.label,
                it.title,
                it.metricBadge,
                it.description,
                it.recommendation,
                it.status.label,
                it.note
            )
        }
        return ActivePageExportDocument(
            fileSlug = "insight",
            title = "Laporan Insight Cerdas M245",
            subtitle = "Prioritas risiko, peluang pertumbuhan & status tindak lanjut",
            sheetName = "Insight",
            filterSummary = filterSummary,
            generatedAtLabel = generatedAt,
            kpis = kpis,
            headers = headers,
            rows = rows,
            pdfColIndices = listOf(0, 1, 2, 3, 6),
            pdfColWeights = listOf(1.0f, 1.1f, 3.0f, 1.5f, 1.0f)
        )
    }

    private fun buildDailyActivityDocument(
        uiState: DashboardUiState,
        filterSummary: String,
        generatedAt: String
    ): ActivePageExportDocument {
        val list = uiState.dailyActivities
        val sum = uiState.dailyActivitySummary
        val kpis = listOf(
            "Total Aktivitas" to M245Formatters.fmtInt(list.size),
            "Hari Ini" to M245Formatters.fmtInt(sum.todayCount),
            "Selesai" to M245Formatters.fmtInt(list.count { it.resultStatus == "SELESAI" }),
            "Tindak Lanjut" to M245Formatters.fmtInt(list.count { it.resultStatus == "TINDAK_LANJUT" }),
            "GPS Terverifikasi" to M245Formatters.fmtInt(list.count { it.gpsLat != null }),
            "Total Tagih Masuk" to M245Formatters.compactRp(list.sumOf { it.billingCollectedAmount })
        )
        val headers = listOf(
            "Tanggal", "Jam", "Kategori", "Aktivitas", "Salesman", "Outlet",
            "Rayon", "Hasil / Outcome", "Status", "Tagih Masuk", "Lokasi GPS"
        )
        val rows = list.map { a ->
            listOf(
                a.activityDate,
                a.activityTime.ifBlank { "—" },
                a.categoryLabel,
                a.title,
                a.salesman.ifBlank { "—" },
                a.outletName.ifBlank { "—" },
                a.rayon.ifBlank { "—" },
                a.resultText.ifBlank { a.resultOutcome.ifBlank { "—" } },
                a.resultStatus,
                a.billingCollectedAmount.roundToLong(),
                a.gpsAddress.ifBlank { if (a.gpsLat != null) "${a.gpsLat}, ${a.gpsLng}" else "—" }
            )
        }
        return ActivePageExportDocument(
            fileSlug = "daily_activity",
            title = "Rekap Daily Activity Supervisor",
            subtitle = "Catatan kegiatan lapangan, hasil kunjungan & validasi GPS",
            sheetName = "Daily Activity",
            filterSummary = filterSummary,
            generatedAtLabel = generatedAt,
            kpis = kpis,
            headers = headers,
            rows = rows,
            pdfColIndices = listOf(0, 2, 3, 5, 7, 8),
            pdfColWeights = listOf(1.2f, 1.3f, 2.2f, 1.5f, 1.8f, 1.0f)
        )
    }

    private fun buildStockCardDocument(
        uiState: DashboardUiState,
        filterSummary: String,
        generatedAt: String
    ): ActivePageExportDocument {
        val cards = uiState.stockCards
        val sum = uiState.stockCardSummary
        val kpis = listOf(
            "Total Kartu Stok" to M245Formatters.fmtInt(sum.totalCards),
            "Hari Ini" to M245Formatters.fmtInt(sum.todayCards),
            "Outlet Dicek" to M245Formatters.fmtInt(sum.uniqueOutlets),
            "Total Baris SKU" to M245Formatters.fmtInt(sum.totalSkuRows),
            "Saran Order" to "${StockCardEngine.formatQty(sum.totalSuggestedOrder)} ktn",
            "SKU Kosong (OOS)" to M245Formatters.fmtInt(sum.oosCount)
        )
        val headers = listOf(
            "Tanggal", "Outlet", "Salesman", "Rayon", "Produk / SKU",
            "Satuan", "Stok Fisik", "Avg/Mgg", "Saran Order", "Order Aktual", "Status"
        )
        val rows = mutableListOf<List<Any?>>()
        cards.forEach { card ->
            val items = StockCardEngine.parseItems(card.itemsJson)
            if (items.isEmpty()) {
                rows.add(
                    listOf(
                        card.visitDate, card.outletName, card.salesman.ifBlank { "—" },
                        card.rayon.ifBlank { "—" }, "(Belum ada item SKU)", "—", 0.0, 0.0, 0.0, 0.0, "Kosong"
                    )
                )
            } else {
                items.forEach { item ->
                    val status = when {
                        item.isOos -> "OOS"
                        item.isOrderFulfilled -> "Terpenuhi"
                        item.needsOrder -> "Perlu Order"
                        else -> "Aman"
                    }
                    rows.add(
                        listOf(
                            card.visitDate,
                            card.outletName,
                            card.salesman.ifBlank { "—" },
                            card.rayon.ifBlank { "—" },
                            item.productName,
                            StockCardEngine.shortUnit(item.unit),
                            item.currentStock,
                            item.avgWeeklyQty,
                            item.suggestedOrder,
                            item.actualOrder,
                            status
                        )
                    )
                }
            }
        }
        return ActivePageExportDocument(
            fileSlug = "kartu_stok",
            title = "Rekap Kartu Stok Outlet",
            subtitle = "Stok fisik, rata-rata mingguan, saran order & realisasi order",
            sheetName = "Kartu Stok",
            filterSummary = filterSummary,
            generatedAtLabel = generatedAt,
            kpis = kpis,
            headers = headers,
            rows = rows,
            decimalColumnIndices = setOf(6, 7, 8, 9),
            pdfColIndices = listOf(0, 1, 4, 6, 8, 9),
            pdfColWeights = listOf(1.2f, 2.0f, 2.4f, 0.9f, 1.0f, 1.0f)
        )
    }

    private fun buildSurveyDocument(
        uiState: DashboardUiState,
        filterSummary: String,
        generatedAt: String
    ): ActivePageExportDocument {
        val list = uiState.competitorSurveys
        val sum = uiState.competitorSurveySummary
        val kpis = listOf(
            "Total Survey" to M245Formatters.fmtInt(list.size),
            "Ancaman Tinggi" to M245Formatters.fmtInt(sum.highThreatCount),
            "Outlet Disurvey" to M245Formatters.fmtInt(sum.uniqueOutlets),
            "Brand Kompetitor" to M245Formatters.fmtInt(sum.uniqueBrands),
            "Ada Promo" to M245Formatters.fmtInt(sum.activePromoCount),
            "Dengan Foto" to M245Formatters.fmtInt(sum.withPhotoCount)
        )
        val headers = listOf(
            "Tanggal", "Outlet", "Salesman", "Rayon", "Brand Kompetitor", "Produk Kompetitor",
            "Harga Kompetitor", "Harga Kita", "Satuan", "Promo", "Stok", "Ancaman", "Catatan"
        )
        val rows = list.map { s ->
            listOf(
                s.surveyDate,
                s.outletName,
                s.salesman,
                s.rayon,
                s.competitorBrand,
                s.competitorProduct,
                s.competitorPrice.roundToLong(),
                s.ownPrice.roundToLong(),
                s.priceUnit,
                if (s.promoDetail.isNotBlank()) "${s.promoType}: ${s.promoDetail}" else s.promoType,
                s.stockStatus,
                s.threatLevel,
                s.notes
            )
        }
        return ActivePageExportDocument(
            fileSlug = "survey_kompetitor",
            title = "Rekap Survey Kompetitor",
            subtitle = "Perbandingan harga, promo, ketersediaan stok & tingkat ancaman",
            sheetName = "Survey Kompetitor",
            filterSummary = filterSummary,
            generatedAtLabel = generatedAt,
            kpis = kpis,
            headers = headers,
            rows = rows,
            pdfColIndices = listOf(0, 1, 4, 6, 7, 11),
            pdfColWeights = listOf(1.2f, 2.2f, 2.0f, 1.3f, 1.3f, 1.0f)
        )
    }

    private fun buildDataDocument(
        uiState: DashboardUiState,
        computed: DashboardComputedData,
        filterSummary: String,
        generatedAt: String
    ): ActivePageExportDocument {
        val kpis = listOf(
            "File Terimpor" to M245Formatters.fmtInt(uiState.files.size),
            "Total Baris LBP" to M245Formatters.fmtInt(computed.totalRowCount),
            "Baris Terfilter" to M245Formatters.fmtInt(computed.filteredRowCount),
            "Master Outlet" to M245Formatters.fmtInt(computed.kpi.masterCount),
            "Master Produk" to M245Formatters.fmtInt(uiState.productMasterList.size),
            "Skor Audit Rayon" to "${uiState.rayonAuditReport.healthScorePct}%"
        )
        val headers = listOf("Nama File", "Tipe", "Jumlah Baris", "Error", "Periode / Bulan", "Ukuran (KB)")
        val rows = uiState.files.map { f ->
            listOf(
                f.fileName,
                f.fileType,
                f.rowCount,
                f.errorCount,
                f.monthsCsv.ifBlank { "—" },
                max(1L, f.sizeBytes / 1024L)
            )
        }
        return ActivePageExportDocument(
            fileSlug = "data_files",
            title = "Ringkasan Dataset & File M245",
            subtitle = "Daftar file transaksi LBP, master DMP & kesehatan database offline",
            sheetName = "Dataset M245",
            filterSummary = filterSummary,
            generatedAtLabel = generatedAt,
            kpis = kpis,
            headers = headers,
            rows = rows,
            pdfColIndices = listOf(0, 1, 2, 3, 4),
            pdfColWeights = listOf(3.0f, 1.0f, 1.2f, 0.9f, 2.0f)
        )
    }

    private fun buildSettingsDocument(
        settingsState: SettingsHubUiState,
        filterSummary: String,
        generatedAt: String
    ): ActivePageExportDocument {
        val activeModule = settingsState.activeModule
        val moduleTitle = activeModule?.title ?: "Semua Modul Komersial"
        val kpis = listOf(
            "Target Aktif" to M245Formatters.fmtInt(settingsState.targetRules.count { it.isActive }),
            "Insentif Aktif" to M245Formatters.fmtInt(settingsState.incentiveRules.count { it.isActive }),
            "NPL Aktif" to M245Formatters.fmtInt(settingsState.nplRules.count { it.isActive }),
            "Must Have Aktif" to M245Formatters.fmtInt(settingsState.mustHaveRules.count { it.isActive }),
            "Produk Fokus" to M245Formatters.fmtInt(settingsState.focusRules.count { it.isActive }),
            "Program Berjalan" to M245Formatters.fmtInt(settingsState.programRules.count { it.isActive })
        )
        val headers = listOf("Modul", "Nama Aturan", "Salesman", "Mulai", "Selesai", "Status", "Detail Target")
        val rows = mutableListOf<List<Any?>>()

        fun include(mod: SettingModule): Boolean = activeModule == null || activeModule == mod

        if (include(SettingModule.TARGET)) {
            settingsState.targetRules.forEach { r ->
                rows.add(
                    listOf(
                        "Target",
                        r.name,
                        r.salesman.ifBlank { "Semua" },
                        r.startDate,
                        r.endDate,
                        if (r.isActive) "Aktif" else "Nonaktif",
                        "Omset ${M245Formatters.compactRp(r.effectiveTotalOmset)} · ${r.productivityMetrics.size} metrik"
                    )
                )
            }
        }
        if (include(SettingModule.INSENTIF)) {
            settingsState.incentiveRules.forEach { r ->
                rows.add(listOf("Insentif", r.name, r.salesman.ifBlank { "Semua" }, r.startDate, r.endDate, if (r.isActive) "Aktif" else "Nonaktif", "${r.tiers.size} tier · ${r.kpiBonuses.size} bonus KPI"))
            }
        }
        if (include(SettingModule.NPL)) {
            settingsState.nplRules.forEach { r ->
                rows.add(listOf("NPL", r.name, r.salesman.ifBlank { "Semua" }, r.startDate, r.endDate, if (r.isActive) "Aktif" else "Nonaktif", "OA ${r.targetOa} · RO ${r.targetRepeatOrder} · ${M245Formatters.fmtDec1(r.targetCarton)} ktn"))
            }
        }
        if (include(SettingModule.MUST_HAVE)) {
            settingsState.mustHaveRules.forEach { r ->
                rows.add(listOf("Must Have", r.name, r.salesman.ifBlank { "Semua" }, r.startDate, r.endDate, if (r.isActive) "Aktif" else "Nonaktif", "${r.slots.size} slot · Target ${r.targetCompliancePct.toInt()}%"))
            }
        }
        if (include(SettingModule.PRODUK_FOKUS)) {
            settingsState.focusRules.forEach { r ->
                rows.add(listOf("Produk Fokus", r.name, r.salesman.ifBlank { "Semua" }, r.startDate, r.endDate, if (r.isActive) "Aktif" else "Nonaktif", "Omset ${M245Formatters.compactRp(r.targetOmset)} · OA ${r.targetOa}"))
            }
        }
        if (include(SettingModule.PROGRAM_BERJALAN)) {
            settingsState.programRules.forEach { r ->
                rows.add(listOf("Program", r.name, r.salesman.ifBlank { "Semua" }, r.startDate, r.endDate, if (r.isActive) "Aktif" else "Nonaktif", "${r.strata.size} strata · Basis ${r.basisUnit.label}"))
            }
        }

        return ActivePageExportDocument(
            fileSlug = "pengaturan_${activeModule?.key?.lowercase(Locale.ROOT) ?: "hub"}",
            title = "Pengaturan Komersial — $moduleTitle",
            subtitle = "Daftar konfigurasi aturan aktif & kalender Hari Kerja (HK)",
            sheetName = moduleTitle.take(31),
            filterSummary = filterSummary,
            generatedAtLabel = generatedAt,
            kpis = kpis,
            headers = headers,
            rows = rows,
            pdfColIndices = listOf(0, 1, 2, 5, 6),
            pdfColWeights = listOf(1.3f, 2.3f, 1.3f, 1.0f, 2.5f)
        )
    }

    // ===================== EXCEL (.XLSX) RENDERER =====================

    private fun renderExcelXlsx(
        outputDir: File,
        fileName: String,
        doc: ActivePageExportDocument
    ): File {
        val mainSheet = M245ExcelXlsxWriter.XlsxSheet(
            name = doc.sheetName,
            title = doc.title,
            subtitle = doc.subtitle,
            filterSummary = doc.filterSummary,
            kpis = doc.kpis,
            headers = doc.headers,
            rows = doc.rows,
            decimalColumnIndices = doc.decimalColumnIndices
        )
        return M245ExcelXlsxWriter.writeWorkbook(
            outputDir = outputDir,
            fileName = fileName,
            sheets = listOf(mainSheet) + doc.extraSheets
        )
    }

    // ===================== PDF RENDERER (A4) =====================

    private fun renderPdf(
        outputDir: File,
        fileName: String,
        doc: ActivePageExportDocument
    ): File {
        outputDir.mkdirs()
        val outFile = File(outputDir, fileName)
        val pdf = PdfDocument()

        val pageW = 595
        val pageH = 842
        val margin = 30f
        val contentW = pageW - margin * 2f
        val footerY = pageH - 26f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
            color = COLOR_BORDER
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bannerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BANNER_SUB
            textSize = 8.5f
            typeface = Typeface.SANS_SERIF
        }
        val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 7.8f
            typeface = Typeface.SANS_SERIF
        }
        val kpiValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY
            textSize = 8.3f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 8.2f
            typeface = Typeface.SANS_SERIF
        }
        val tdNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 8.1f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8f
            typeface = Typeface.SANS_SERIF
        }

        val colIndices = doc.pdfColIndices.filter { it in doc.headers.indices }.ifEmpty { doc.headers.indices.take(6).toList() }
        val rawWeights = if (doc.pdfColWeights.size == colIndices.size) doc.pdfColWeights else List(colIndices.size) { 1f }
        val totalW = rawWeights.sum().coerceAtLeast(1f)
        val colWidths = rawWeights.map { contentW * (it / totalW) }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun drawFooter(c: Canvas, pNum: Int) {
            strokePaint.color = COLOR_BORDER
            c.drawLine(margin, footerY - 8f, pageW - margin, footerY - 8f, strokePaint)
            c.drawText("M245 Sales Intelligence · Diekspor ${doc.generatedAtLabel}", margin, footerY + 4f, mutedPaint)
            val right = "Halaman $pNum"
            c.drawText(right, pageW - margin - mutedPaint.measureText(right), footerY + 4f, mutedPaint)
        }

        fun drawTableHeader() {
            val h = 21f
            fillPaint.color = COLOR_TABLE_HEAD_BG
            canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + h), 4f, 4f, fillPaint)
            var x = margin
            colIndices.forEachIndexed { idx, colIdx ->
                val cw = colWidths[idx]
                val label = truncateText(doc.headers[colIdx], thPaint, cw - 8f)
                canvas.drawText(label, x + 5f, y + 13.5f, thPaint)
                x += cw
            }
            y += h + 2f
        }

        fun startNextPage() {
            drawFooter(canvas, pageNum)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            canvas = page.canvas
            fillPaint.color = COLOR_PRIMARY
            canvas.drawRect(0f, 0f, pageW.toFloat(), 24f, fillPaint)
            val contPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(truncateText(doc.title, contPaint, contentW - 60f), margin, 15.5f, contPaint)
            y = 36f
            drawTableHeader()
        }

        // 1. Forest Slate Header Banner
        val bannerH = 62f
        fillPaint.color = COLOR_PRIMARY
        canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + bannerH), 10f, 10f, fillPaint)
        canvas.drawText("M245 SALES INTELLIGENCE", margin + 12f, y + 16f, bannerSubPaint)
        val tsW = bannerSubPaint.measureText(doc.generatedAtLabel)
        canvas.drawText(doc.generatedAtLabel, margin + contentW - 12f - tsW, y + 16f, bannerSubPaint)
        canvas.drawText(truncateText(doc.title, titlePaint, contentW - 24f), margin + 12f, y + 35f, titlePaint)
        val subLine = listOf(doc.subtitle, doc.filterSummary).filter { it.isNotBlank() }.joinToString(" · ")
        canvas.drawText(truncateText(subLine, bannerSubPaint, contentW - 24f), margin + 12f, y + 51f, bannerSubPaint)
        y += bannerH + 12f

        // 2. KPI Summary Cards (3 per row)
        if (doc.kpis.isNotEmpty()) {
            val cols = 3
            val gap = 7f
            val cardW = (contentW - gap * (cols - 1)) / cols
            val cardH = 38f
            val kpiRows = ceil(doc.kpis.size / cols.toDouble()).toInt()
            doc.kpis.forEachIndexed { idx, (label, value) ->
                val r = idx / cols
                val c = idx % cols
                val left = margin + c * (cardW + gap)
                val top = y + r * (cardH + gap)
                val rect = RectF(left, top, left + cardW, top + cardH)
                fillPaint.color = COLOR_BG_LIGHT
                canvas.drawRoundRect(rect, 6f, 6f, fillPaint)
                strokePaint.color = COLOR_BORDER
                canvas.drawRoundRect(rect, 6f, 6f, strokePaint)
                canvas.drawText(truncateText(label, kpiLabelPaint, cardW - 12f), left + 7f, top + 13f, kpiLabelPaint)
                canvas.drawText(truncateText(value, kpiValPaint, cardW - 12f), left + 7f, top + 29f, kpiValPaint)
            }
            y += kpiRows * (cardH + gap) + 6f
        }

        // 3. Table Rows (up to 450 rows for fast responsive A4 PDF)
        val maxPdfRows = 450
        val exportRows = doc.rows.take(maxPdfRows)
        if (exportRows.isEmpty()) {
            canvas.drawText("Belum ada data pada halaman aktif untuk filter saat ini.", margin, y + 16f, mutedPaint)
        } else {
            drawTableHeader()
            val rowH = 18.5f
            exportRows.forEachIndexed { rIdx, row ->
                if (y + rowH > footerY - 14f) {
                    startNextPage()
                }
                fillPaint.color = if (rIdx % 2 == 0) COLOR_CARD else COLOR_ZEBRA
                canvas.drawRect(RectF(margin, y, margin + contentW, y + rowH), fillPaint)
                var x = margin
                colIndices.forEachIndexed { idx, colIdx ->
                    val cw = colWidths[idx]
                    val raw = row.getOrNull(colIdx)
                    val isNum = raw is Number
                    val display = formatCellForDisplay(raw, colIdx in doc.decimalColumnIndices)
                    val paint = if (isNum) tdNumPaint else tdPaint
                    val txt = truncateText(display, paint, cw - 8f)
                    if (isNum) {
                        val tw = paint.measureText(txt)
                        canvas.drawText(txt, x + cw - 5f - tw, y + 12.5f, paint)
                    } else {
                        canvas.drawText(txt, x + 5f, y + 12.5f, paint)
                    }
                    x += cw
                }
                y += rowH
            }
            if (doc.rows.size > maxPdfRows) {
                y += 10f
                if (y > footerY - 14f) startNextPage()
                canvas.drawText(
                    "Menampilkan $maxPdfRows dari ${doc.rows.size} baris. Gunakan format Excel (.xlsx) untuk seluruh baris lengkap.",
                    margin,
                    y + 10f,
                    mutedPaint
                )
            }
        }

        drawFooter(canvas, pageNum)
        pdf.finishPage(page)

        try {
            FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        } finally {
            pdf.close()
        }
        return outFile
    }

    // ===================== HD PNG POSTER RENDERER =====================

    private fun renderPng(
        outputDir: File,
        fileName: String,
        doc: ActivePageExportDocument
    ): File {
        outputDir.mkdirs()
        val outFile = File(outputDir, fileName)

        val width = 1080
        val pad = 40f
        val innerW = width - pad * 2f

        val colIndices = doc.pdfColIndices.filter { it in doc.headers.indices }.take(5).ifEmpty { doc.headers.indices.take(5).toList() }
        val rawWeights = if (doc.pdfColWeights.size >= colIndices.size) {
            doc.pdfColWeights.take(colIndices.size)
        } else {
            List(colIndices.size) { 1f }
        }
        val totalW = rawWeights.sum().coerceAtLeast(1f)
        val colWidths = rawWeights.map { (innerW - 24f) * (it / totalW) }

        val maxPngRows = 26
        val visibleRows = doc.rows.take(maxPngRows)
        val hasMoreRows = doc.rows.size > maxPngRows

        val bannerH = 152f
        val kpiRowsCount = ceil(doc.kpis.size / 2.0).toInt()
        val kpiSectionH = if (doc.kpis.isNotEmpty()) kpiRowsCount * 116f + 22f else 0f
        val tableHeaderH = 52f
        val rowH = 44f
        val tableCardH = if (visibleRows.isEmpty()) 110f else (tableHeaderH + visibleRows.size * rowH + (if (hasMoreRows) 48f else 22f))
        val totalHeight = (pad + bannerH + 24f + kpiSectionH + tableCardH + 74f).toInt().coerceIn(780, 3200)

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(COLOR_BG_LIGHT)

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = COLOR_BORDER
            }
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BANNER_SUB
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 33f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BANNER_SUB
                textSize = 19f
                typeface = Typeface.SANS_SERIF
            }
            val kpiLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 18f
                typeface = Typeface.SANS_SERIF
            }
            val kpiValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 28f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_PRIMARY
                textSize = 19f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val tdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 18.5f
                typeface = Typeface.SANS_SERIF
            }
            val tdNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 18f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 18f
                typeface = Typeface.SANS_SERIF
            }

            var y = pad

            // 1. Banner Card
            fillPaint.color = COLOR_PRIMARY
            canvas.drawRoundRect(RectF(pad, y, pad + innerW, y + bannerH), 24f, 24f, fillPaint)
            canvas.drawText("M245 SALES INTELLIGENCE", pad + 26f, y + 38f, tagPaint)
            val tsW = tagPaint.measureText(doc.generatedAtLabel)
            canvas.drawText(doc.generatedAtLabel, pad + innerW - 26f - tsW, y + 38f, tagPaint)
            canvas.drawText(truncateText(doc.title, titlePaint, innerW - 52f), pad + 26f, y + 84f, titlePaint)
            val subText = listOf(doc.subtitle, doc.filterSummary).filter { it.isNotBlank() }.joinToString(" · ")
            canvas.drawText(truncateText(subText, subPaint, innerW - 52f), pad + 26f, y + 124f, subPaint)
            y += bannerH + 24f

            // 2. KPI 2-column grid
            if (doc.kpis.isNotEmpty()) {
                val gap = 16f
                val tileW = (innerW - gap) / 2f
                val tileH = 100f
                doc.kpis.forEachIndexed { idx, (label, value) ->
                    val r = idx / 2
                    val c = idx % 2
                    val left = pad + c * (tileW + gap)
                    val top = y + r * (tileH + gap)
                    val rect = RectF(left, top, left + tileW, top + tileH)
                    fillPaint.color = COLOR_CARD
                    canvas.drawRoundRect(rect, 18f, 18f, fillPaint)
                    strokePaint.color = COLOR_BORDER
                    canvas.drawRoundRect(rect, 18f, 18f, strokePaint)
                    canvas.drawText(truncateText(label, kpiLblPaint, tileW - 36f), left + 20f, top + 34f, kpiLblPaint)
                    canvas.drawText(truncateText(value, kpiValPaint, tileW - 36f), left + 20f, top + 76f, kpiValPaint)
                }
                y += kpiSectionH
            }

            // 3. Table Card
            val tableRect = RectF(pad, y, pad + innerW, y + tableCardH)
            fillPaint.color = COLOR_CARD
            canvas.drawRoundRect(tableRect, 22f, 22f, fillPaint)
            strokePaint.color = COLOR_BORDER
            canvas.drawRoundRect(tableRect, 22f, 22f, strokePaint)

            if (visibleRows.isEmpty()) {
                canvas.drawText("Belum ada baris data pada halaman ini.", pad + 26f, y + 62f, mutedPaint)
            } else {
                // Header strip
                val headRect = RectF(pad + 12f, y + 12f, pad + innerW - 12f, y + tableHeaderH)
                fillPaint.color = COLOR_TABLE_HEAD_BG
                canvas.drawRoundRect(headRect, 12f, 12f, fillPaint)
                var hx = pad + 12f
                colIndices.forEachIndexed { idx, colIdx ->
                    val cw = colWidths[idx]
                    val lbl = truncateText(doc.headers[colIdx], thPaint, cw - 16f)
                    canvas.drawText(lbl, hx + 10f, y + 39f, thPaint)
                    hx += cw
                }

                var ry = y + tableHeaderH + 6f
                visibleRows.forEachIndexed { rIdx, row ->
                    if (rIdx % 2 == 1) {
                        fillPaint.color = COLOR_ZEBRA
                        canvas.drawRect(RectF(pad + 12f, ry, pad + innerW - 12f, ry + rowH), fillPaint)
                    }
                    var rx = pad + 12f
                    colIndices.forEachIndexed { idx, colIdx ->
                        val cw = colWidths[idx]
                        val raw = row.getOrNull(colIdx)
                        val isNum = raw is Number
                        val display = formatCellForDisplay(raw, colIdx in doc.decimalColumnIndices)
                        val p = if (isNum) tdNumPaint else tdPaint
                        val txt = truncateText(display, p, cw - 16f)
                        if (isNum) {
                            val tw = p.measureText(txt)
                            canvas.drawText(txt, rx + cw - 10f - tw, ry + 29f, p)
                        } else {
                            canvas.drawText(txt, rx + 10f, ry + 29f, p)
                        }
                        rx += cw
                    }
                    ry += rowH
                }

                if (hasMoreRows) {
                    val moreText = "+${doc.rows.size - maxPngRows} baris lainnya (pilih PDF atau Excel untuk daftar penuh)"
                    canvas.drawText(truncateText(moreText, mutedPaint, innerW - 44f), pad + 22f, ry + 26f, mutedPaint)
                }
            }

            // Footer
            val footer = "M245 Sales Intelligence · Share Cepat Halaman Aktif"
            val fw = mutedPaint.measureText(footer)
            canvas.drawText(footer, (width - fw) / 2f, (totalHeight - 26).toFloat(), mutedPaint)

            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, fos)
            }
        } finally {
            bitmap.recycle()
        }
        return outFile
    }

    // ===================== HELPERS =====================

    private fun buildFilterSummary(
        uiState: DashboardUiState,
        computed: DashboardComputedData
    ): String {
        val parts = mutableListOf<String>()
        val months = uiState.filterState.activeMonths.sorted()
        if (months.isNotEmpty()) {
            parts.add(
                if (months.size == computed.allMonths.size && computed.allMonths.isNotEmpty()) {
                    "Semua Periode (${months.size} bln)"
                } else {
                    "Periode: ${months.take(3).joinToString(", ")}${if (months.size > 3) " +${months.size - 3}" else ""}"
                }
            )
        }
        if (uiState.filterState.fromDate.isNotBlank() || uiState.filterState.toDate.isNotBlank()) {
            parts.add("${uiState.filterState.fromDate.ifBlank { "Awal" }} s/d ${uiState.filterState.toDate.ifBlank { "Akhir" }}")
        }
        uiState.filterState.selections.forEach { (dim, vals) ->
            if (vals.isNotEmpty()) {
                val preview = vals.take(2).joinToString(", ") + if (vals.size > 2) " +${vals.size - 2}" else ""
                parts.add("${dim.label}: $preview")
            }
        }
        return if (parts.isEmpty()) "Semua Data Aktif" else parts.joinToString(" · ")
    }

    private fun formatCellForDisplay(raw: Any?, isDecimal: Boolean): String = when (raw) {
        null -> "—"
        is Int -> M245Formatters.fmtInt(raw)
        is Long -> if (raw >= 1_000_000L || raw <= -1_000_000L) {
            M245Formatters.compactRp(raw.toDouble())
        } else {
            M245Formatters.fmtInt(raw.toInt())
        }
        is Double -> {
            if (!raw.isFinite()) "—"
            else if (isDecimal) String.format(Locale("id", "ID"), "%.1f", raw)
            else if (raw >= 1_000_000.0 || raw <= -1_000_000.0) M245Formatters.compactRp(raw)
            else M245Formatters.fmtInt(raw.roundToLong().toInt())
        }
        is Float -> if (!raw.isFinite()) "—" else String.format(Locale("id", "ID"), "%.1f", raw)
        else -> raw.toString().ifBlank { "—" }
    }

    private fun bandLabel(band: AchievementBand): String = when (band) {
        AchievementBand.ACHIEVED -> "Tercapai"
        AchievementBand.ON_TRACK -> "On Track"
        AchievementBand.BEHIND -> "Perlu Kejar"
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 4f) return ""
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }
}
