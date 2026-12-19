package com.example.domain

import com.example.domain.settings.ExecutiveDashboardSummary
import java.util.Locale

data class HomeCommandSnapshot(
    val omset: Double = 0.0,
    val targetOmset: Double = 0.0,
    val hasTarget: Boolean = false,
    val achPct: Double = 0.0,
    val gapOmset: Double = 0.0,
    val qtyCarton: Double = 0.0,
    val oaCount: Int = 0,
    val dmpCount: Int = 0,
    val coveragePct: Double = 0.0,
    val returnPct: Double = 0.0,
    val returnCritical: Boolean = false,
    val elapsedHk: Int = 0,
    val workingDaysHk: Int = 25,
    val dropOutletCount: Int = 0,
    val notYetOutletCount: Int = 0,
    val criticalSalesmanCount: Int = 0,
    val fallingSkuCount: Int = 0,
    val highReturnSkuCount: Int = 0,
    val insightAlertCount: Int = 0,
    val insightCriticalCount: Int = 0,
    val activeCommercialCount: Int = 0,
    val headlineAlertText: String = "",
    val isHeadlineUrgent: Boolean = false
)

object HomeCommandCenterEngine {

    fun buildSnapshot(
        computed: DashboardComputedData,
        executiveSummary: ExecutiveDashboardSummary,
        insightSummary: InsightSummary,
        workingDaysHk: Int
    ): HomeCommandSnapshot {
        val kpi = computed.kpi
        val smKpi = computed.salesmanPortfolioKpi
        val prodKpi = computed.productPortfolioKpi

        val dropCount = computed.outletRowsSemua.count { row ->
            OutletDropRiskEngine.assess(row, null).isDrop30
        }
        val notYetCount = computed.outletRowsBelum.size
        val criticalSalesmen = smKpi.criticalPaceCount
        val fallingSkus = prodKpi.fallingSkuCount
        val highRetSkus = prodKpi.highReturnSkuCount
        val insightCritical = insightSummary.criticalCount
        val insightAlerts = if (insightSummary.criticalCount + insightSummary.warningCount > 0) {
            insightSummary.criticalCount + insightSummary.warningCount
        } else {
            insightSummary.totalCount
        }

        val hasTarget = executiveSummary.totalTargetOmset > 0.0
        val effectiveOmset = if (hasTarget && executiveSummary.totalActualOmset > 0.0) {
            executiveSummary.totalActualOmset
        } else {
            kpi.omset
        }
        val achPct = if (hasTarget) {
            (effectiveOmset / executiveSummary.totalTargetOmset) * 100.0
        } else {
            0.0
        }
        val gapOmset = if (hasTarget) effectiveOmset - executiveSummary.totalTargetOmset else 0.0

        val dmpCount = smKpi.totalDmpCount
        val oaCount = if (kpi.oa > 0) kpi.oa else smKpi.totalOaCount
        val covPct = when {
            dmpCount > 0 -> (oaCount.toDouble() / dmpCount.toDouble()) * 100.0
            else -> smKpi.teamCoverageDmpPct
        }
        val returnPct = if (prodKpi.returnPct > 0.0) prodKpi.returnPct else smKpi.returnPct
        val returnCritical = returnPct >= 5.0 || highRetSkus > 0

        val (headline, urgent) = buildFiveSecondHeadline(
            hasTarget = hasTarget,
            achPct = achPct,
            gapOmset = gapOmset,
            criticalSalesmen = criticalSalesmen,
            dropCount = dropCount,
            notYetCount = notYetCount,
            fallingSkus = fallingSkus,
            highRetSkus = highRetSkus,
            insightCritical = insightCritical
        )

        return HomeCommandSnapshot(
            omset = effectiveOmset,
            targetOmset = executiveSummary.totalTargetOmset,
            hasTarget = hasTarget,
            achPct = achPct,
            gapOmset = gapOmset,
            qtyCarton = kpi.qtyCarton,
            oaCount = oaCount,
            dmpCount = dmpCount,
            coveragePct = covPct,
            returnPct = returnPct,
            returnCritical = returnCritical,
            elapsedHk = smKpi.elapsedHk,
            workingDaysHk = workingDaysHk.coerceAtLeast(1),
            dropOutletCount = dropCount,
            notYetOutletCount = notYetCount,
            criticalSalesmanCount = criticalSalesmen,
            fallingSkuCount = fallingSkus,
            highReturnSkuCount = highRetSkus,
            insightAlertCount = insightAlerts,
            insightCriticalCount = insightCritical,
            activeCommercialCount = executiveSummary.totalCommercialActiveCount,
            headlineAlertText = headline,
            isHeadlineUrgent = urgent
        )
    }

    private fun buildFiveSecondHeadline(
        hasTarget: Boolean,
        achPct: Double,
        gapOmset: Double,
        criticalSalesmen: Int,
        dropCount: Int,
        notYetCount: Int,
        fallingSkus: Int,
        highRetSkus: Int,
        insightCritical: Int
    ): Pair<String, Boolean> {
        val issues = buildList {
            if (criticalSalesmen > 0) add("$criticalSalesmen salesman kritis")
            if (dropCount > 0) add("$dropCount toko drop")
            if (notYetCount > 0) add("$notYetCount belum beli")
            if (fallingSkus > 0) add("$fallingSkus SKU turun")
            if (highRetSkus > 0) add("$highRetSkus SKU retur ≥5%")
            if (insightCritical > 0) add("$insightCritical insight kritis")
        }
        return when {
            issues.isNotEmpty() -> {
                val top = issues.take(3).joinToString(" · ")
                "Fokus hari ini: $top" to true
            }
            hasTarget && gapOmset < 0.0 -> {
                "Ach ${M245Formatters.pct(achPct)} · kejar gap ${M245Formatters.compactRp(-gapOmset)}" to true
            }
            else -> {
                "Performa terkendali · ketuk indikator untuk cek detail" to false
            }
        }
    }

    /**
     * Format laporan ringkas eksekutif 1 ketuk untuk WhatsApp (atasan atau tim).
     */
    fun formatHomeExecutiveWhatsApp(
        snapshot: HomeCommandSnapshot,
        benchmark: AggregateBenchmarkSummary,
        periodLabel: String,
        topInsights: List<BusinessInsightItem> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("*RINGKASAN EKSEKUTIF HARIAN · M245*")
        if (periodLabel.isNotBlank()) {
            sb.appendLine("Periode: $periodLabel · HK ${snapshot.elapsedHk}/${snapshot.workingDaysHk}")
        }
        sb.appendLine()

        sb.appendLine("*PERFORMA UTAMA*")
        sb.appendLine("• Omset Netto: *${M245Formatters.compactRp(snapshot.omset)}* · Qty: *${M245Formatters.fmtKtn(snapshot.qtyCarton)}*")
        if (snapshot.hasTarget) {
            val gapPrefix = if (snapshot.gapOmset >= 0.0) "+" else ""
            sb.appendLine(
                "• Target: ${M245Formatters.compactRp(snapshot.targetOmset)} · Ach: *${M245Formatters.pct(snapshot.achPct)}* (Gap $gapPrefix${M245Formatters.compactRp(snapshot.gapOmset)})"
            )
        }
        val covText = if (snapshot.dmpCount > 0) {
            "${M245Formatters.fmtInt(snapshot.oaCount)}/${M245Formatters.fmtInt(snapshot.dmpCount)} (${M245Formatters.pct(snapshot.coveragePct)})"
        } else {
            "${M245Formatters.fmtInt(snapshot.oaCount)} OA"
        }
        sb.appendLine("• Outlet Aktif: *$covText* · Rasio Retur: ${M245Formatters.pct(snapshot.returnPct)}")

        val benchParts = buildList {
            benchmark.delta5wPct?.let {
                val s = if (it >= 0.0) "+" else ""
                add("5W $s${String.format(Locale.US, "%.1f", it)}%")
            }
            benchmark.delta13wPct?.let {
                val s = if (it >= 0.0) "+" else ""
                add("13W $s${String.format(Locale.US, "%.1f", it)}%")
            }
            benchmark.deltaLmPct?.let {
                val s = if (it >= 0.0) "+" else ""
                add("LM $s${String.format(Locale.US, "%.1f", it)}%")
            }
        }
        if (benchParts.isNotEmpty()) {
            sb.appendLine("• Benchmark: ${benchParts.joinToString(" · ")}")
        }

        sb.appendLine()
        sb.appendLine("*RADAR MASALAH KRITIS HARI INI*")
        sb.appendLine("• Toko Drop ≥30%: *${snapshot.dropOutletCount}* · Belum Beli: *${snapshot.notYetOutletCount}*")
        sb.appendLine("• Salesman Kritis: *${snapshot.criticalSalesmanCount}* · SKU Turun: *${snapshot.fallingSkuCount}*")
        sb.appendLine("• SKU Retur ≥5%: *${snapshot.highReturnSkuCount}* · Insight Alert: *${snapshot.insightAlertCount}*")

        if (topInsights.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("*PRIORITAS TINDAK LANJUT*")
            topInsights.take(3).forEachIndexed { idx, item ->
                sb.appendLine("${idx + 1}. ${item.title}")
            }
        }

        sb.appendLine()
        sb.appendLine("Ringkasan otomatis dari M245 Sales Intelligence.")
        return sb.toString().trim()
    }
}
