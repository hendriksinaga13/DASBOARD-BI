package com.example.domain

import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.domain.settings.MustHaveComplianceStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ShareReportFormat(
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val mimeType: String,
    val actionLabel: String
) {
    WHATSAPP_TEXT(
        label = "Teks WA",
        shortLabel = "Teks WA",
        subtitle = "Ringkas & rapi untuk grup WhatsApp",
        mimeType = "text/plain",
        actionLabel = "Kirim Teks WA"
    ),
    PDF(
        label = "PDF Rapi",
        shortLabel = "PDF",
        subtitle = "Dokumen A4 siap cetak & arsip",
        mimeType = "application/pdf",
        actionLabel = "Bagikan PDF"
    ),
    IMAGE_PNG(
        label = "Gambar PNG",
        shortLabel = "PNG",
        subtitle = "Poster visual HD siap kirim",
        mimeType = "image/png",
        actionLabel = "Bagikan PNG"
    ),
    CSV(
        label = "Data CSV",
        shortLabel = "CSV",
        subtitle = "Tabel terstruktur siap olah Excel",
        mimeType = "text/csv",
        actionLabel = "Bagikan CSV"
    )
}

enum class ShareReportSection(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    KPI_DAILY(
        label = "KPI Utama & Snapshot Harian",
        shortLabel = "KPI & Harian",
        description = "Omset, Karton, OA, Coverage, EC, IPT, Retur & performa harian"
    ),
    BENCHMARK_AGG(
        label = "Benchmark 5W · 13W · LM",
        shortLabel = "Benchmark",
        description = "Perbandingan rata-rata 5 minggu, 13 minggu, dan bulan lalu"
    ),
    EXECUTIVE_COMMERCIAL(
        label = "Executive & 6 Modul Komersial",
        shortLabel = "Executive",
        description = "Target, Insentif, NPL, Must Have SKU, Produk Fokus & Program"
    ),
    TOP_SALESMEN(
        label = "Top Salesman",
        shortLabel = "Top Salesman",
        description = "Peringkat omset dan kontribusi salesman terbaik"
    ),
    TOP_PRODUCTS(
        label = "Top Produk / SKU",
        shortLabel = "Top Produk",
        description = "SKU kontributor terbesar berdasarkan omset & karton"
    ),
    OUTLET_MUST_HAVE_GAP(
        label = "Gap Outlet & Must Have SKU",
        shortLabel = "Gap Outlet",
        description = "Prioritas outlet belum beli & outlet kurang slot Must Have"
    )
}

enum class ShareReportPreset(
    val label: String,
    val sections: Set<ShareReportSection>
) {
    WA_RINGKAS(
        label = "Ringkas WA",
        sections = setOf(
            ShareReportSection.KPI_DAILY,
            ShareReportSection.BENCHMARK_AGG,
            ShareReportSection.TOP_SALESMEN
        )
    ),
    EXECUTIVE(
        label = "Executive",
        sections = setOf(
            ShareReportSection.KPI_DAILY,
            ShareReportSection.BENCHMARK_AGG,
            ShareReportSection.EXECUTIVE_COMMERCIAL,
            ShareReportSection.OUTLET_MUST_HAVE_GAP
        )
    ),
    LENGKAP(
        label = "Lengkap",
        sections = ShareReportSection.entries.toSet()
    )
}

data class ShareReportConfig(
    val title: String,
    val leaderNote: String = "",
    val format: ShareReportFormat = ShareReportFormat.WHATSAPP_TEXT,
    val selectedSections: Set<ShareReportSection> = ShareReportPreset.EXECUTIVE.sections
)

data class ShareKpiItem(
    val label: String,
    val value: String,
    val sub: String = ""
)

data class ShareBenchmarkRow(
    val label: String,
    val baselineText: String,
    val deltaText: String,
    val isPositive: Boolean?
)

data class ShareCommercialLine(
    val moduleLabel: String,
    val title: String,
    val metricText: String,
    val statusLabel: String
)

data class ShareRankedRow(
    val rank: Int,
    val name: String,
    val primaryMetric: String,
    val secondaryMetric: String
)

data class ShareGapRow(
    val category: String,
    val title: String,
    val detail: String,
    val actionHint: String
)

data class ShareReportPayload(
    val title: String,
    val generatedAtLabel: String,
    val periodFilterSummary: String,
    val hkSummary: String,
    val rowCountSummary: String,
    val leaderNote: String,
    val kpiItems: List<ShareKpiItem>,
    val dailyHeadline: String?,
    val dailySubline: String?,
    val benchmarkAnchor: String,
    val benchmarkCurrentLabel: String,
    val benchmarkRows: List<ShareBenchmarkRow>,
    val executiveHeadline: String,
    val executiveScoreLabel: String,
    val commercialLines: List<ShareCommercialLine>,
    val topSalesmen: List<ShareRankedRow>,
    val topProducts: List<ShareRankedRow>,
    val gapRows: List<ShareGapRow>
)

object ShareReportBuilder {

    fun defaultTitle(uiState: DashboardUiState): String {
        val periodLabel = resolvePeriodTag(uiState)
        return "Laporan Penjualan M245 · $periodLabel"
    }

    fun buildFilterSummary(uiState: DashboardUiState): String {
        val parts = mutableListOf<String>()
        val f = uiState.filterState
        if (f.activeMonths.isNotEmpty()) {
            parts.add(
                "Periode: " + f.activeMonths.sorted().joinToString(", ") {
                    M245Formatters.formatMonthLabel(it)
                }
            )
        } else {
            parts.add("Periode: Semua (${uiState.computed.allMonths.size} bln)")
        }
        if (f.fromDate.isNotBlank() || f.toDate.isNotBlank()) {
            val from = f.fromDate.ifBlank { "Awal" }
            val to = f.toDate.ifBlank { "Akhir" }
            parts.add("Tgl: $from s/d $to")
        }
        if (f.transType != TransTypeFilter.ALL) {
            parts.add("Tipe: ${f.transType.label}")
        }
        f.selections.forEach { (dim, values) ->
            if (values.isNotEmpty()) {
                val preview = values.take(2).joinToString(", ") + if (values.size > 2) " +${values.size - 2}" else ""
                parts.add("${dim.label}: $preview")
            }
        }
        if (f.query.isNotBlank()) {
            parts.add("Cari: \"${f.query}\"")
        }
        return parts.joinToString(" · ")
    }

    fun buildPayload(
        uiState: DashboardUiState,
        executiveSummary: ExecutiveDashboardSummary,
        config: ShareReportConfig
    ): ShareReportPayload {
        val nowLabel = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        val computed = uiState.computed
        val kpi = computed.kpi
        val daily = computed.dailySnapshot
        val bench = computed.overviewBenchmark

        val kpiItems = listOf(
            ShareKpiItem(
                label = "Total Omset",
                value = M245Formatters.compactRp(kpi.omset),
                sub = M245Formatters.fullRp(kpi.omset)
            ),
            ShareKpiItem(
                label = "Total Karton",
                value = M245Formatters.fmtKtn(kpi.qtyCarton),
                sub = "${M245Formatters.fmtInt(kpi.invoices)} Faktur"
            ),
            ShareKpiItem(
                label = "Outlet Aktif (OA)",
                value = M245Formatters.fmtInt(kpi.oa),
                sub = if (kpi.masterCount > 0) {
                    "Cov ${M245Formatters.pct(kpi.coveragePct)} (${M245Formatters.fmtInt(kpi.notYetCount)} blm)"
                } else {
                    "Avg ${M245Formatters.compactRp(kpi.avgOmsetPerOa)}/OA"
                }
            ),
            ShareKpiItem(
                label = "Efektif Call (EC)",
                value = M245Formatters.fmtDec1(kpi.efektifCall),
                sub = "IPT ${M245Formatters.fmtDec1(kpi.avgIpt)}"
            ),
            ShareKpiItem(
                label = "Retur Rate",
                value = M245Formatters.pct(kpi.retRate),
                sub = "Gross R ${M245Formatters.compactRp(kpi.grossR)}"
            ),
            ShareKpiItem(
                label = "Hari Kerja (HK)",
                value = "${kpi.hkDays} / ${uiState.workingDaysHk} HK",
                sub = "${M245Formatters.fmtInt(computed.filteredRowCount)} baris aktif"
            )
        )

        val dailyHeadline = daily?.let {
            val tag = if (it.isLiveToday) "Hari Ini" else M245Formatters.fmtDateId(it.refDate)
            val delta = it.deltaVsAvgPct?.let { d -> " (${M245Formatters.signedPct(d)} vs rata-rata)" } ?: ""
            "$tag: ${M245Formatters.compactRp(it.omset)}$delta"
        }
        val dailySubline = daily?.let {
            "${M245Formatters.fmtKtn(it.qtyCarton)} · ${M245Formatters.fmtInt(it.oa)} OA · ${M245Formatters.fmtInt(it.invoices)} Faktur · Avg Harian ${M245Formatters.compactRp(it.avgDailyOmset)}"
        }

        val benchmarkRows = buildList {
            bench.avg5wOmset?.let { avg ->
                add(
                    ShareBenchmarkRow(
                        label = "Avg 5W (${bench.availableW5Count} wk)",
                        baselineText = M245Formatters.compactRp(avg),
                        deltaText = bench.delta5wPct?.let { M245Formatters.signedPct(it) } ?: "—",
                        isPositive = bench.delta5wPct?.let { it >= 0.0 }
                    )
                )
            }
            bench.avg13wOmset?.let { avg ->
                add(
                    ShareBenchmarkRow(
                        label = "Avg 13W (${bench.availableW13Count} wk)",
                        baselineText = M245Formatters.compactRp(avg),
                        deltaText = bench.delta13wPct?.let { M245Formatters.signedPct(it) } ?: "—",
                        isPositive = bench.delta13wPct?.let { it >= 0.0 }
                    )
                )
            }
            bench.avgLmWeeklyOmset?.let { avg ->
                add(
                    ShareBenchmarkRow(
                        label = "Last Month (${bench.lmWeeks} wk)",
                        baselineText = "${M245Formatters.compactRp(avg)}/wk",
                        deltaText = bench.deltaLmPct?.let { M245Formatters.signedPct(it) } ?: "—",
                        isPositive = bench.deltaLmPct?.let { it >= 0.0 }
                    )
                )
            }
            bench.totalLyOmset?.let { ly ->
                add(
                    ShareBenchmarkRow(
                        label = "Last Year (LY)",
                        baselineText = M245Formatters.compactRp(ly),
                        deltaText = bench.deltaLyPct?.let { M245Formatters.signedPct(it) } ?: "—",
                        isPositive = bench.deltaLyPct?.let { it >= 0.0 }
                    )
                )
            }
        }

        val commercialLines = buildCommercialLines(executiveSummary)
        val execHeadline = if (executiveSummary.totalCommercialActiveCount > 0) {
            "Skor Executive ${M245Formatters.pct(executiveSummary.overallExecutiveScorePct)} · ${executiveSummary.totalCommercialActiveCount} aturan aktif"
        } else {
            "Belum ada aturan komersial aktif di Pengaturan"
        }
        val execScoreLabel = if (executiveSummary.totalTargetOmset > 0.0) {
            "Target Omset: ${M245Formatters.compactRp(executiveSummary.totalActualOmset)} / ${M245Formatters.compactRp(executiveSummary.totalTargetOmset)} (${M245Formatters.pct(executiveSummary.overallOmsetPct)})"
        } else {
            "HK Realisasi: ${executiveSummary.maxHkRealized}/${executiveSummary.primaryTargetHk} HK"
        }

        val topSalesmen = computed.topSalesmen.take(7).mapIndexed { idx, item ->
            ShareRankedRow(
                rank = idx + 1,
                name = item.label,
                primaryMetric = M245Formatters.compactRp(item.value),
                secondaryMetric = "${M245Formatters.pct(item.sharePct)}${if (item.subtitle.isNotBlank()) " · ${item.subtitle}" else ""}"
            )
        }

        val topProducts = computed.topProducts.take(7).mapIndexed { idx, item ->
            ShareRankedRow(
                rank = idx + 1,
                name = item.label,
                primaryMetric = M245Formatters.compactRp(item.value),
                secondaryMetric = "${M245Formatters.pct(item.sharePct)}${if (item.subtitle.isNotBlank()) " · ${item.subtitle}" else ""}"
            )
        }

        val gapRows = buildGapRows(computed, executiveSummary)

        return ShareReportPayload(
            title = config.title.trim().ifBlank { defaultTitle(uiState) },
            generatedAtLabel = nowLabel,
            periodFilterSummary = buildFilterSummary(uiState),
            hkSummary = "HK ${kpi.hkDays}/${uiState.workingDaysHk} (${uiState.hkConfig.pattern.shortLabel})",
            rowCountSummary = "${M245Formatters.fmtInt(computed.filteredRowCount)} / ${M245Formatters.fmtInt(computed.totalRowCount)} transaksi",
            leaderNote = config.leaderNote.trim(),
            kpiItems = kpiItems,
            dailyHeadline = dailyHeadline,
            dailySubline = dailySubline,
            benchmarkAnchor = bench.anchorLabel,
            benchmarkCurrentLabel = "${M245Formatters.compactRp(bench.currentWeeklyOmset)}/wk (${bench.currentWeeks} wk)",
            benchmarkRows = benchmarkRows,
            executiveHeadline = execHeadline,
            executiveScoreLabel = execScoreLabel,
            commercialLines = commercialLines,
            topSalesmen = topSalesmen,
            topProducts = topProducts,
            gapRows = gapRows
        )
    }

    fun buildWhatsAppText(payload: ShareReportPayload, config: ShareReportConfig): String {
        val sb = StringBuilder()
        sb.append("*").append(payload.title).append("*\n")
        sb.append("_").append(payload.generatedAtLabel).append(" · ").append(payload.hkSummary).append("_\n")
        sb.append("Filter: ").append(payload.periodFilterSummary).append("\n")

        if (ShareReportSection.KPI_DAILY in config.selectedSections) {
            sb.append("\n*1. RINGKASAN KPI*\n")
            payload.kpiItems.forEach { item ->
                sb.append("• ").append(item.label).append(": *").append(item.value).append("*")
                if (item.sub.isNotBlank() && item.label != "Total Omset") {
                    sb.append(" (").append(item.sub).append(")")
                }
                sb.append("\n")
            }
            if (!payload.dailyHeadline.isNullOrBlank()) {
                sb.append("• Snapshot: ").append(payload.dailyHeadline).append("\n")
                if (!payload.dailySubline.isNullOrBlank()) {
                    sb.append("  ").append(payload.dailySubline).append("\n")
                }
            }
        }

        if (ShareReportSection.BENCHMARK_AGG in config.selectedSections) {
            sb.append("\n*2. BENCHMARK AGREGAT (").append(payload.benchmarkAnchor).append(")*\n")
            sb.append("• Mingguan Aktif: *").append(payload.benchmarkCurrentLabel).append("*\n")
            if (payload.benchmarkRows.isEmpty()) {
                sb.append("• Data pembanding historis belum tersedia.\n")
            } else {
                payload.benchmarkRows.forEach { row ->
                    sb.append("• vs ").append(row.label).append(": ")
                        .append(row.baselineText).append(" -> *").append(row.deltaText).append("*\n")
                }
            }
        }

        if (ShareReportSection.EXECUTIVE_COMMERCIAL in config.selectedSections) {
            sb.append("\n*3. EXECUTIVE & KOMERSIAL*\n")
            sb.append("• ").append(payload.executiveHeadline).append("\n")
            sb.append("• ").append(payload.executiveScoreLabel).append("\n")
            payload.commercialLines.take(8).forEach { line ->
                sb.append("• [").append(line.moduleLabel).append("] ").append(line.title)
                    .append(": ").append(line.metricText).append(" (").append(line.statusLabel).append(")\n")
            }
        }

        if (ShareReportSection.TOP_SALESMEN in config.selectedSections && payload.topSalesmen.isNotEmpty()) {
            sb.append("\n*4. TOP SALESMAN*\n")
            payload.topSalesmen.take(5).forEach { row ->
                sb.append(row.rank).append(". ").append(row.name)
                    .append(" — *").append(row.primaryMetric).append("* (")
                    .append(row.secondaryMetric).append(")\n")
            }
        }

        if (ShareReportSection.TOP_PRODUCTS in config.selectedSections && payload.topProducts.isNotEmpty()) {
            sb.append("\n*5. TOP PRODUK / SKU*\n")
            payload.topProducts.take(5).forEach { row ->
                sb.append(row.rank).append(". ").append(row.name)
                    .append(" — *").append(row.primaryMetric).append("* (")
                    .append(row.secondaryMetric).append(")\n")
            }
        }

        if (ShareReportSection.OUTLET_MUST_HAVE_GAP in config.selectedSections && payload.gapRows.isNotEmpty()) {
            sb.append("\n*6. PRIORITAS GAP OUTLET & MUST HAVE*\n")
            payload.gapRows.take(6).forEach { gap ->
                sb.append("• [").append(gap.category).append("] ").append(gap.title)
                    .append(" — ").append(gap.detail)
                    .append(" (").append(gap.actionHint).append(")\n")
            }
        }

        if (payload.leaderNote.isNotBlank()) {
            sb.append("\n*CATATAN PIMPINAN:*\n")
            sb.append(payload.leaderNote).append("\n")
        }

        sb.append("\n_Dikirim dari M245 Sales Intelligence_")
        return sb.toString()
    }

    fun buildCsvData(
        payload: ShareReportPayload,
        config: ShareReportConfig
    ): Pair<List<String>, List<List<String>>> {
        val headers = listOf("Bagian", "Kategori", "Item", "Nilai Utama", "Detail / Status")
        val rows = mutableListOf<List<String>>()

        rows.add(listOf("INFO", "Judul", payload.title, payload.generatedAtLabel, payload.hkSummary))
        rows.add(listOf("INFO", "Filter", payload.periodFilterSummary, payload.rowCountSummary, ""))
        if (payload.leaderNote.isNotBlank()) {
            rows.add(listOf("CATATAN", "Pimpinan", "Arahan", payload.leaderNote, ""))
        }

        if (ShareReportSection.KPI_DAILY in config.selectedSections) {
            payload.kpiItems.forEach { k ->
                rows.add(listOf("KPI_HARIAN", "KPI", k.label, k.value, k.sub))
            }
            if (!payload.dailyHeadline.isNullOrBlank()) {
                rows.add(listOf("KPI_HARIAN", "Snapshot", "Harian", payload.dailyHeadline, payload.dailySubline.orEmpty()))
            }
        }

        if (ShareReportSection.BENCHMARK_AGG in config.selectedSections) {
            rows.add(listOf("BENCHMARK", payload.benchmarkAnchor, "Mingguan Aktif", payload.benchmarkCurrentLabel, ""))
            payload.benchmarkRows.forEach { b ->
                rows.add(listOf("BENCHMARK", payload.benchmarkAnchor, b.label, b.baselineText, b.deltaText))
            }
        }

        if (ShareReportSection.EXECUTIVE_COMMERCIAL in config.selectedSections) {
            rows.add(listOf("EXECUTIVE", "Ringkasan", payload.executiveHeadline, payload.executiveScoreLabel, ""))
            payload.commercialLines.forEach { c ->
                rows.add(listOf("EXECUTIVE", c.moduleLabel, c.title, c.metricText, c.statusLabel))
            }
        }

        if (ShareReportSection.TOP_SALESMEN in config.selectedSections) {
            payload.topSalesmen.forEach { s ->
                rows.add(listOf("TOP_SALESMAN", "#${s.rank}", s.name, s.primaryMetric, s.secondaryMetric))
            }
        }

        if (ShareReportSection.TOP_PRODUCTS in config.selectedSections) {
            payload.topProducts.forEach { p ->
                rows.add(listOf("TOP_PRODUK", "#${p.rank}", p.name, p.primaryMetric, p.secondaryMetric))
            }
        }

        if (ShareReportSection.OUTLET_MUST_HAVE_GAP in config.selectedSections) {
            payload.gapRows.forEach { g ->
                rows.add(listOf("GAP_OUTLET", g.category, g.title, g.detail, g.actionHint))
            }
        }

        return headers to rows
    }

    fun buildSafeFileName(title: String, extension: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val slug = title.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "m245_report" }
        return "${slug}_$stamp.$extension"
    }

    private fun resolvePeriodTag(uiState: DashboardUiState): String {
        val active = uiState.filterState.activeMonths.sorted()
        return when {
            active.size == 1 -> M245Formatters.formatMonthLabel(active.first())
            active.size in 2..3 -> active.joinToString("-") { M245Formatters.formatMonthLabel(it) }
            active.size > 3 -> "${active.size} Periode"
            uiState.computed.allMonths.size == 1 -> M245Formatters.formatMonthLabel(uiState.computed.allMonths.first())
            else -> SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date())
        }
    }

    private fun buildCommercialLines(summary: ExecutiveDashboardSummary): List<ShareCommercialLine> {
        val lines = mutableListOf<ShareCommercialLine>()
        summary.activeOmsetEvals.take(3).forEach { ev ->
            lines.add(
                ShareCommercialLine(
                    moduleLabel = "Target",
                    title = ev.rule.name.ifBlank { "Target Omset" },
                    metricText = "${M245Formatters.compactRp(ev.omsetAchievement.actual)} / ${M245Formatters.compactRp(ev.rule.effectiveTotalOmset)}",
                    statusLabel = M245Formatters.pct(ev.primaryPct)
                )
            )
        }
        summary.activeIncentiveEvals.take(2).forEach { ev ->
            lines.add(
                ShareCommercialLine(
                    moduleLabel = "Insentif",
                    title = ev.rule.name.ifBlank { "Skema Insentif" },
                    metricText = "Est. ${M245Formatters.compactRp(ev.totalPayoutRp)}",
                    statusLabel = "${ev.qualifiedSalesmenCount}/${ev.totalSalesmenCount} sales lolos"
                )
            )
        }
        summary.activeNplEvals.take(2).forEach { ev ->
            lines.add(
                ShareCommercialLine(
                    moduleLabel = "NPL",
                    title = ev.rule.name.ifBlank { "New Produk Launching" },
                    metricText = "${ev.actualOa} OA · ${ev.actualRepeatOrder} RO · ${M245Formatters.fmtKtn(ev.actualCarton)}",
                    statusLabel = M245Formatters.pct(ev.overallPct)
                )
            )
        }
        summary.activeMustHaveEvals.take(2).forEach { ev ->
            lines.add(
                ShareCommercialLine(
                    moduleLabel = "Must Have",
                    title = ev.rule.name.ifBlank { "Must Have SKU" },
                    metricText = "${ev.compliantCount}/${ev.baseOutletCount} patuh (${ev.nearMissCount} hampir)",
                    statusLabel = M245Formatters.pct(ev.compliancePct)
                )
            )
        }
        summary.activeFocusEvals.take(2).forEach { ev ->
            lines.add(
                ShareCommercialLine(
                    moduleLabel = "Fokus",
                    title = ev.rule.name.ifBlank { "Produk Fokus" },
                    metricText = "${M245Formatters.compactRp(ev.omsetAchievement.actual)} · Share ${M245Formatters.pct(ev.contributionSharePct)}",
                    statusLabel = M245Formatters.pct(ev.overallPct)
                )
            )
        }
        summary.activeProgramEvals.take(2).forEach { ev ->
            lines.add(
                ShareCommercialLine(
                    moduleLabel = "Program",
                    title = ev.rule.name.ifBlank { "Program Promo" },
                    metricText = "${ev.qualifiedOutletsCount} lolos · Est. klaim ${M245Formatters.compactRp(ev.totalEstimatedClaimRp)}",
                    statusLabel = "${ev.nearMissOutletsCount} hampir"
                )
            )
        }
        return lines
    }

    private fun buildGapRows(
        computed: DashboardComputedData,
        summary: ExecutiveDashboardSummary
    ): List<ShareGapRow> {
        val rows = mutableListOf<ShareGapRow>()
        val mhGaps = summary.activeMustHaveEvals
            .flatMap { eval ->
                eval.outletStatuses
                    .filter { it.status != MustHaveComplianceStatus.COMPLIANT }
                    .map { eval.rule.name to it }
            }
            .sortedWith(
                compareBy<Pair<String, com.example.domain.settings.MustHaveOutletStatus>> {
                    if (it.second.status == MustHaveComplianceStatus.NEAR_MISS) 0 else 1
                }.thenBy { it.second.missingToPassCount }
            )
            .take(5)

        mhGaps.forEach { (ruleName, st) ->
            val missingPreview = st.missingSlotLabels.take(2).joinToString(", ")
            rows.add(
                ShareGapRow(
                    category = "Must Have",
                    title = st.outletName.ifBlank { st.outletNo },
                    detail = "${st.salesman.ifBlank { "—" }} · ${st.fulfilledCount}/${st.requiredCount} slot ($ruleName)",
                    actionHint = if (missingPreview.isNotBlank()) "Kurang: $missingPreview" else "Kurang ${st.missingToPassCount} slot"
                )
            )
        }

        computed.outletRowsBelum
            .sortedByDescending { it.tgtOms }
            .take(5)
            .forEach { o ->
                rows.add(
                    ShareGapRow(
                        category = "Belum Beli",
                        title = o.name.ifBlank { o.outletNo },
                        detail = "${o.salesman.ifBlank { "—" }} · ${o.rayon.ifBlank { o.tipe }}",
                        actionHint = "Potensi ${M245Formatters.compactRp(o.tgtOms)}"
                    )
                )
            }
        return rows
    }
}
