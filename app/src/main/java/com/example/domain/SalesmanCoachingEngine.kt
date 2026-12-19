package com.example.domain

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class SelectedSalesmenComparisonSummary(
    val count: Int = 0,
    val totalOmset: Double = 0.0,
    val totalTargetOmset: Double = 0.0,
    val hasAnyTarget: Boolean = false,
    val overallAchPct: Double = 0.0,
    val totalGapOmset: Double = 0.0,
    val totalGapPerHk: Double = 0.0,
    val totalCarton: Double = 0.0,
    val totalOa: Int = 0,
    val totalDmp: Int = 0,
    val totalNotYet: Int = 0,
    val overallCoveragePct: Double = 0.0,
    val avgEc: Double = 0.0,
    val avgIpt: Double = 0.0,
    val avgVir: Double = 0.0,
    val avgReturnPct: Double = 0.0,
    val criticalCount: Int = 0,
    val onTrackCount: Int = 0,
    val topPerformer: SalesmanPerformanceRow? = null,
    val needsAttention: SalesmanPerformanceRow? = null,
    val rankedRows: List<SalesmanPerformanceRow> = emptyList()
)

object SalesmanCoachingEngine {

    val COACHING_FOCUS_PRESETS: List<String> = listOf(
        "Kejar Gap Harian",
        "Buka Toko Belum Beli",
        "Tekan Rasio Retur",
        "Dorong Produk Fokus & NPL",
        "Naikkan EC & IPT"
    )

    fun summarizeSelectedSalesmen(
        rows: List<SalesmanPerformanceRow>,
        isSinglePeriodScope: Boolean = true
    ): SelectedSalesmenComparisonSummary {
        if (rows.isEmpty()) return SelectedSalesmenComparisonSummary()

        var totalOmset = 0.0
        var totalTarget = 0.0
        var hasAnyTarget = false
        var totalGapPerHk = 0.0
        var totalCarton = 0.0
        var totalOa = 0
        var totalDmp = 0
        var totalNotYet = 0
        var sumEc = 0.0
        var sumIpt = 0.0
        var sumVir = 0.0
        var totalGross = 0.0
        var totalReturn = 0.0
        var criticalCount = 0
        var onTrackCount = 0

        for (r in rows) {
            totalOmset += r.omset
            if (r.hasTarget) {
                hasAnyTarget = true
                totalTarget += r.targetOmset
                if (isSinglePeriodScope && r.gapPerRemainingHk > 0.0) {
                    totalGapPerHk += r.gapPerRemainingHk
                }
            }
            totalCarton += r.qtyCarton
            totalOa += r.oa
            totalDmp += r.dmpCount
            totalNotYet += r.notYetCount
            sumEc += r.efektifCall
            sumIpt += r.ipt
            sumVir += r.vir
            totalGross += r.grossOmset
            totalReturn += r.returnAmount
            if (r.paceStatus == SalesmanPaceStatus.KRITIS || r.returnStatus == ProductReturnStatus.KRITIS) {
                criticalCount++
            }
            if (r.paceStatus == SalesmanPaceStatus.ON_TRACK) {
                onTrackCount++
            }
        }

        val count = rows.size
        val overallAchPct = if (totalTarget > 0.0) (totalOmset / totalTarget) * 100.0 else 0.0
        val totalGapOmset = if (hasAnyTarget) totalOmset - totalTarget else 0.0
        val overallCoveragePct = if (totalDmp > 0) (totalOa.toDouble() / totalDmp) * 100.0 else 0.0
        val avgReturnPct = if (totalGross > 0.0) (totalReturn / totalGross) * 100.0
        else rows.sumOf { it.returnPct } / count

        val ranked = rows.sortedWith(
            compareByDescending<SalesmanPerformanceRow> { if (hasAnyTarget && it.hasTarget) it.achPct else -1.0 }
                .thenByDescending { it.omset }
        )
        val topPerformer = ranked.firstOrNull()
        val needsAttention = rows.sortedWith(
            compareBy<SalesmanPerformanceRow> {
                when (it.paceStatus) {
                    SalesmanPaceStatus.KRITIS -> 0
                    SalesmanPaceStatus.PERLU_KEJAR -> 1
                    SalesmanPaceStatus.TURUN -> 2
                    else -> 3
                }
            }.thenBy { if (it.hasTarget) it.achPct else Double.MAX_VALUE }
                .thenBy { it.omset }
        ).firstOrNull()

        return SelectedSalesmenComparisonSummary(
            count = count,
            totalOmset = totalOmset,
            totalTargetOmset = totalTarget,
            hasAnyTarget = hasAnyTarget,
            overallAchPct = overallAchPct,
            totalGapOmset = totalGapOmset,
            totalGapPerHk = totalGapPerHk,
            totalCarton = totalCarton,
            totalOa = totalOa,
            totalDmp = totalDmp,
            totalNotYet = totalNotYet,
            overallCoveragePct = overallCoveragePct,
            avgEc = sumEc / count,
            avgIpt = sumIpt / count,
            avgVir = sumVir / count,
            avgReturnPct = avgReturnPct,
            criticalCount = criticalCount,
            onTrackCount = onTrackCount,
            topPerformer = topPerformer,
            needsAttention = needsAttention,
            rankedRows = ranked
        )
    }

    /**
     * Pesan WhatsApp coaching 1 ketuk untuk satu salesman lengkap dengan performa, gap harian,
     * dan daftar top 3 outlet belum beli / drop paling mendesak.
     */
    fun formatSingleSalesmanCoachingWhatsApp(
        row: SalesmanPerformanceRow,
        isSinglePeriodScope: Boolean,
        periodLabel: String,
        urgentOutlets: List<OutletMonitoringRow> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("*COACHING & ARAHAN SALESMAN · M245*")
        if (periodLabel.isNotBlank()) {
            sb.appendLine("Periode: $periodLabel")
        }
        sb.appendLine("Salesman: *${row.salesman}*" + if (row.salesTeam.isNotBlank()) " (${row.salesTeam})" else "")
        sb.appendLine("Status: *${row.paceStatus.label}*")
        sb.appendLine()

        sb.appendLine("*RINGKASAN CAPAIAN*")
        sb.appendLine("• Omset MTD: *${M245Formatters.compactRp(row.omset)}* (${M245Formatters.fmtKtn(row.qtyCarton)})")
        if (row.hasTarget) {
            sb.appendLine("• Target: ${M245Formatters.compactRp(row.targetOmset)} · Ach *${M245Formatters.pct(row.achPct)}*")
            val gapSign = if (row.gapOmset >= 0.0) "+" else ""
            sb.appendLine("• Gap Omset: $gapSign${M245Formatters.compactRp(row.gapOmset)}")
            if (isSinglePeriodScope && row.gapPerRemainingHk > 0.0) {
                sb.appendLine("• Kebutuhan Kejar / Sisa HK: *${M245Formatters.compactRp(row.gapPerRemainingHk)}/hari*")
            }
        }
        if (row.dmpCount > 0) {
            sb.appendLine(
                "• Coverage DMP: ${row.oa}/${row.dmpCount} (${M245Formatters.pct(row.hhtCoveragePct)}) · Belum Beli: *${row.notYetCount} toko*"
            )
        } else {
            sb.appendLine("• Outlet Aktif: ${row.oa} OA · Faktur: ${row.invoices}")
        }
        sb.appendLine(
            "• EC ${M245Formatters.fmtDec1(row.efektifCall)} · IPT ${M245Formatters.fmtDec1(row.ipt)} · VIR ${String.format(Locale.US, "%.2fx", row.vir)} · Retur ${M245Formatters.pct(row.returnPct)}"
        )
        row.delta5wPct?.let { d5 ->
            val sign = if (d5 >= 0.0) "+" else ""
            sb.appendLine("• Tren vs 5W: $sign${M245Formatters.fmtDec1(d5)}%")
        }

        val actionPoints = buildList {
            if (row.hasTarget && row.gapPerRemainingHk > 0.0 && isSinglePeriodScope) {
                add("Kejar minimal ${M245Formatters.compactRp(row.gapPerRemainingHk)} per hari kerja tersisa.")
            }
            if (row.notYetCount > 0) {
                add("Prioritaskan kunjungan ${row.notYetCount} toko yang belum transaksi bulan ini.")
            }
            if (row.returnStatus != ProductReturnStatus.NORMAL) {
                add("Cek penyebab retur (${M245Formatters.pct(row.returnPct)}) dan perketat kontrol stok/ED toko.")
            }
            if (row.ipt > 0.0 && row.ipt < 3.0) {
                add("Tingkatkan IPT (saat ini ${M245Formatters.fmtDec1(row.ipt)}) dengan tawarkan Produk Fokus & NPL di setiap faktur.")
            }
            if (isEmpty()) {
                add("Pertahankan ritme kunjungan, jaga coverage OA, dan kawal produk fokus/NPL.")
            }
        }

        sb.appendLine()
        sb.appendLine("*FOKUS EKSEKUSI HARI INI*")
        actionPoints.forEachIndexed { idx, point ->
            sb.appendLine("${idx + 1}. $point")
        }

        if (urgentOutlets.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("*PRIORITAS TOKO DROP / BELUM BELI*")
            urgentOutlets.take(3).forEachIndexed { idx, outlet ->
                val statusTag = if (outlet.isNotYet) "Belum Beli" else "Gap ${M245Formatters.compactRp(abs(outlet.gapOms), false)}"
                sb.appendLine("${idx + 1}. ${outlet.name} ($statusTag · Rayon ${outlet.rayon})")
            }
        }

        sb.appendLine()
        sb.appendLine("Mohon konfirmasi progres kunjungan hari ini. Semangat capai target!")
        return sb.toString().trim()
    }

    /**
     * Pesan WhatsApp rekap ranking & coaching khusus untuk salesman terpilih (Multi-Select).
     */
    fun formatSelectedSalesmenRankingWhatsApp(
        rows: List<SalesmanPerformanceRow>,
        isSinglePeriodScope: Boolean,
        periodLabel: String
    ): String {
        val summary = summarizeSelectedSalesmen(rows, isSinglePeriodScope)
        val sb = StringBuilder()
        sb.appendLine("*REKAP & COACHING ${summary.count} SALESMAN TERPILIH · M245*")
        if (periodLabel.isNotBlank()) {
            sb.appendLine("Periode: $periodLabel")
        }
        sb.appendLine(
            "Total Omset: *${M245Formatters.compactRp(summary.totalOmset)}*" +
                if (summary.hasAnyTarget) " · Ach *${M245Formatters.pct(summary.overallAchPct)}*" else ""
        )
        if (summary.hasAnyTarget) {
            val sign = if (summary.totalGapOmset >= 0.0) "+" else ""
            sb.appendLine("Total Target: ${M245Formatters.compactRp(summary.totalTargetOmset)} · Gap $sign${M245Formatters.compactRp(summary.totalGapOmset)}")
            if (isSinglePeriodScope && summary.totalGapPerHk > 0.0) {
                sb.appendLine("Total Kejar / Sisa HK: *${M245Formatters.compactRp(summary.totalGapPerHk)}/hari*")
            }
        }
        if (summary.totalDmp > 0) {
            sb.appendLine("Coverage OA: ${summary.totalOa}/${summary.totalDmp} (${M245Formatters.pct(summary.overallCoveragePct)}) · Belum Beli: ${summary.totalNotYet} toko")
        }
        sb.appendLine()
        sb.appendLine("*RANKING & ARAHAN PER SALESMAN*")
        summary.rankedRows.forEachIndexed { idx, r ->
            val achPart = if (r.hasTarget) " · Ach ${M245Formatters.pct(r.achPct)}" else ""
            val hkPart = if (isSinglePeriodScope && r.hasTarget && r.gapPerRemainingHk > 0.0) {
                " · Kejar ${M245Formatters.compactRp(r.gapPerRemainingHk, false)}/HK"
            } else ""
            val nonOaPart = if (r.notYetCount > 0) " · Belum ${r.notYetCount}" else ""
            val retPart = if (r.returnStatus != ProductReturnStatus.NORMAL) " · Retur ${M245Formatters.pct(r.returnPct)}" else ""
            sb.appendLine("${idx + 1}. *${r.salesman}* [${r.paceStatus.shortLabel}]")
            sb.appendLine("   Omset ${M245Formatters.compactRp(r.omset)}$achPart$hkPart$nonOaPart$retPart")
        }
        sb.appendLine()
        sb.appendLine("Mohon tim fokus tutup gap harian dan buka toko belum beli. Terima kasih!")
        return sb.toString().trim()
    }

    fun buildSelectedSalesmenCsv(
        rows: List<SalesmanPerformanceRow>
    ): Pair<List<String>, List<List<String>>> {
        val headers = listOf(
            "Salesman", "Tim", "StatusPace", "Omset", "TargetOmset", "AchPct", "GapOmset",
            "GapPerSisaHK", "QtyKarton", "OA", "DMP", "BelumBeli", "CoverageDmpPct",
            "EC", "IPT", "VIR", "DropSizeRp", "ReturPct", "Delta5WPct", "Avg5W_Oms", "Avg13W_Oms", "AvgLM_Oms"
        )
        val csvRows = rows.map { r ->
            listOf(
                r.salesman,
                r.salesTeam,
                r.paceStatus.label,
                r.omset.roundToLong().toString(),
                r.targetOmset.roundToLong().toString(),
                String.format(Locale.US, "%.2f", r.achPct),
                r.gapOmset.roundToLong().toString(),
                r.gapPerRemainingHk.roundToLong().toString(),
                String.format(Locale.US, "%.2f", r.qtyCarton),
                r.oa.toString(),
                r.dmpCount.toString(),
                r.notYetCount.toString(),
                String.format(Locale.US, "%.2f", r.hhtCoveragePct),
                String.format(Locale.US, "%.2f", r.efektifCall),
                String.format(Locale.US, "%.2f", r.ipt),
                String.format(Locale.US, "%.2f", r.vir),
                r.dropSizeRp.roundToLong().toString(),
                String.format(Locale.US, "%.2f", r.returnPct),
                r.delta5wPct?.let { String.format(Locale.US, "%.2f", it) } ?: "",
                r.avg5wOmset.roundToLong().toString(),
                r.avg13wOmset.roundToLong().toString(),
                r.avgLmOmset.roundToLong().toString()
            )
        }
        return headers to csvRows
    }
}
