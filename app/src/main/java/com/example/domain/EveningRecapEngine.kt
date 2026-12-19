package com.example.domain

import com.example.domain.settings.AchievementBand
import com.example.domain.settings.ExecutiveDashboardSummary
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class DailyHubTab(val label: String) {
    PAGI("Briefing Pagi"),
    SORE("Evaluasi Sore")
}

data class EveningRecapOptions(
    val includeSalesmanRanking: Boolean = true,
    val includeCommercialPillars: Boolean = true,
    val includeFieldSummary: Boolean = true,
    val includeSupervisorNote: Boolean = true
)

data class EveningSalesmanRankItem(
    val rank: Int,
    val salesmanName: String,
    val paceStatus: BriefingPaceStatus,
    val mtdOmsetRp: Double,
    val targetOmsetRp: Double,
    val gapOmsetRp: Double,
    val achievementPct: Double,
    val oaCount: Int,
    val callCount: Int,
    val zeroOrderCount: Int,
    val briefingSentToday: Boolean,
    val topPriorityOutletName: String
)

data class EveningCommercialPillarRow(
    val category: String,
    val name: String,
    val badge: String,
    val achievementPct: Double,
    val statusLabel: String,
    val metricDetail: String,
    val isBehind: Boolean
)

data class EveningFieldHighlight(
    val totalActivitiesToday: Int = 0,
    val completedActivitiesToday: Int = 0,
    val followUpActivitiesToday: Int = 0,
    val billingCollectedTodayRp: Double = 0.0,
    val topActivityHighlights: List<String> = emptyList(),
    val totalActivitiesLogged: Int = 0,
    val stockCardsToday: Int = 0,
    val totalStockCardsLogged: Int = 0,
    val totalOosSkuCount: Int = 0,
    val totalNeedsOrderSkuCount: Int = 0,
    val topOosAlerts: List<String> = emptyList(),
    val competitorSurveysToday: Int = 0,
    val totalCompetitorSurveysLogged: Int = 0,
    val highThreatCompetitorCount: Int = 0,
    val activePromoCompetitorCount: Int = 0,
    val topCompetitorHighlights: List<String> = emptyList()
) {
    val hasAnyTodayActivity: Boolean
        get() = totalActivitiesToday > 0 || stockCardsToday > 0 || competitorSurveysToday > 0

    val hasAnyLoggedFieldData: Boolean
        get() = totalActivitiesLogged > 0 || totalStockCardsLogged > 0 || totalCompetitorSurveysLogged > 0
}

data class EveningRecapSummary(
    val dateKey: String = "",
    val dateDisplay: String = "",
    val periodLabel: String = "—",
    val scopeSummary: String = "",
    val isSentToday: Boolean = false,
    val mtdOmsetRp: Double = 0.0,
    val targetOmsetRp: Double = 0.0,
    val gapOmsetRp: Double = 0.0,
    val achievementPct: Double = 0.0,
    val overallBand: AchievementBand = AchievementBand.BEHIND,
    val avg5wOmset: Double? = null,
    val avg13wOmset: Double? = null,
    val totalLmOmset: Double? = null,
    val oaCount: Int = 0,
    val invoiceCount: Int = 0,
    val cartonTotal: Double = 0.0,
    val briefingSentCount: Int = 0,
    val totalSalesmen: Int = 0,
    val onTrackSalesmenCount: Int = 0,
    val behindSalesmenCount: Int = 0,
    val salesmanRanking: List<EveningSalesmanRankItem> = emptyList(),
    val commercialPillars: List<EveningCommercialPillarRow> = emptyList(),
    val weightedDynamicKpiPct: Double = 0.0,
    val hasDynamicKpi: Boolean = false,
    val fieldHighlight: EveningFieldHighlight = EveningFieldHighlight()
) {
    val topPerformers: List<EveningSalesmanRankItem>
        get() = salesmanRanking.take(5)

    val coachingPrioritySalesmen: List<EveningSalesmanRankItem>
        get() = salesmanRanking
            .filter { it.paceStatus == BriefingPaceStatus.KRITIS || it.paceStatus == BriefingPaceStatus.KEJAR }
            .sortedWith(compareBy<EveningSalesmanRankItem> { it.achievementPct }.thenByDescending { it.gapOmsetRp })
}

/**
 * Mesin Evaluasi Sore & Laporan Rekap Atasan 1-Ketuk.
 * Menggabungkan:
 * 1) Pencapaian Omset, Target, Gap, acuan 5W/13W/LM (Mesin Tunggal), dan ranking salesman
 * 2) Ringkasan NPL, Produk Fokus, Program Berjalan, dan Studio KPI Dinamis
 * 3) Rekap Aktivitas Harian, Kartu Stok Kritis (OOS/Order), dan Survey Kompetitor hari ini
 */
object EveningRecapEngine {

    fun buildSummary(
        uiState: DashboardUiState,
        executiveSummary: ExecutiveDashboardSummary,
        morningBriefingSummary: MorningBriefingSummary,
        isSentToday: Boolean = false,
        now: Date = Date(),
        stockItemParser: (String?) -> List<StockCardItem> = StockCardEngine::parseItems
    ): EveningRecapSummary {
        val dateKey = MorningBriefingEngine.todayDateKey(now)
        val dateDisplay = MorningBriefingEngine.todayDateDisplay(now)
        val benchmark = executiveSummary.benchmark
        val kpi = uiState.computed.kpi

        val periodLabel = when {
            morningBriefingSummary.periodLabel.isNotBlank() && morningBriefingSummary.periodLabel != "—" ->
                morningBriefingSummary.periodLabel
            benchmark.activePeriodLabel.isNotBlank() && benchmark.activePeriodLabel != "—" ->
                benchmark.activePeriodLabel
            else -> dateDisplay
        }

        val mtdOmset = when {
            executiveSummary.totalActualOmset > 0.0 -> executiveSummary.totalActualOmset
            benchmark.currentOmset > 0.0 -> benchmark.currentOmset
            else -> kpi.omset
        }
        val targetOmset = executiveSummary.totalTargetOmset.coerceAtLeast(0.0)
        val gapOmset = if (targetOmset > 0.0) max(0.0, targetOmset - mtdOmset) else 0.0
        val achPct = if (targetOmset > 0.0) {
            (mtdOmset / targetOmset) * 100.0
        } else {
            executiveSummary.overallOmsetPct
        }
        val overallBand = when {
            targetOmset > 0.0 && achPct >= 100.0 -> AchievementBand.ACHIEVED
            targetOmset > 0.0 && achPct >= 85.0 -> AchievementBand.ON_TRACK
            targetOmset > 0.0 -> AchievementBand.BEHIND
            else -> executiveSummary.overallBand
        }

        // 1. Ranking salesman dari MorningBriefingSummary (diurutkan prestasi terbaik -> terendah)
        val hasAnyTarget = morningBriefingSummary.salesmen.any { it.targetOmsetRp > 0.0 }
        val rankedSalesmen = morningBriefingSummary.salesmen
            .sortedWith(
                if (hasAnyTarget) {
                    compareByDescending<SalesmanBriefingCardData> { it.targetOmsetRp > 0.0 }
                        .thenByDescending { it.achievementPct }
                        .thenByDescending { it.mtdOmsetRp }
                        .thenBy { it.salesmanName.lowercase(Locale.ROOT) }
                } else {
                    compareByDescending<SalesmanBriefingCardData> { it.mtdOmsetRp }
                        .thenByDescending { it.oaCount }
                        .thenBy { it.salesmanName.lowercase(Locale.ROOT) }
                }
            )
            .mapIndexed { idx, sm ->
                EveningSalesmanRankItem(
                    rank = idx + 1,
                    salesmanName = sm.salesmanName,
                    paceStatus = sm.paceStatus,
                    mtdOmsetRp = sm.mtdOmsetRp,
                    targetOmsetRp = sm.targetOmsetRp,
                    gapOmsetRp = sm.gapOmsetRp,
                    achievementPct = sm.achievementPct,
                    oaCount = sm.oaCount,
                    callCount = sm.callOutletCount,
                    zeroOrderCount = sm.zeroOrderCount,
                    briefingSentToday = sm.isSentToday,
                    topPriorityOutletName = sm.priorityRoute.firstOrNull()?.outletName.orEmpty()
                )
            }

        val onTrackCount = rankedSalesmen.count { it.paceStatus == BriefingPaceStatus.ON_TRACK }
        val behindCount = rankedSalesmen.count {
            it.paceStatus == BriefingPaceStatus.KRITIS || it.paceStatus == BriefingPaceStatus.KEJAR
        }

        // 2. Ringkasan Pilar Komersial: NPL, Produk Fokus, Program Berjalan, Studio KPI Dinamis
        val pillars = buildCommercialPillars(executiveSummary)

        // 3. Rekap Lapangan Hari Ini: Aktivitas Harian, Kartu Stok Kritis, Survey Kompetitor
        val fieldHighlight = buildFieldHighlight(uiState, dateKey, stockItemParser)

        return EveningRecapSummary(
            dateKey = dateKey,
            dateDisplay = dateDisplay,
            periodLabel = periodLabel,
            scopeSummary = benchmark.scopeFilterSummary,
            isSentToday = isSentToday,
            mtdOmsetRp = mtdOmset,
            targetOmsetRp = targetOmset,
            gapOmsetRp = gapOmset,
            achievementPct = achPct,
            overallBand = overallBand,
            avg5wOmset = benchmark.avg5wOmset?.takeIf { it > 0.0 },
            avg13wOmset = benchmark.avg13wOmset?.takeIf { it > 0.0 },
            totalLmOmset = benchmark.totalLmOmset?.takeIf { it > 0.0 },
            oaCount = kpi.oa,
            invoiceCount = kpi.invoices,
            cartonTotal = kpi.qtyCarton,
            briefingSentCount = morningBriefingSummary.sentSalesmenCount,
            totalSalesmen = morningBriefingSummary.totalSalesmen,
            onTrackSalesmenCount = onTrackCount,
            behindSalesmenCount = behindCount,
            salesmanRanking = rankedSalesmen,
            commercialPillars = pillars,
            weightedDynamicKpiPct = executiveSummary.weightedDynamicKpiScorePct,
            hasDynamicKpi = executiveSummary.activeDynamicKpiEvals.isNotEmpty(),
            fieldHighlight = fieldHighlight
        )
    }

    private fun buildCommercialPillars(
        executiveSummary: ExecutiveDashboardSummary
    ): List<EveningCommercialPillarRow> = buildList {
        executiveSummary.activeNplEvals.forEach { ev ->
            val targetOa = ev.oaAchievement.target.roundToInt()
            val detail = buildString {
                append("OA ${ev.actualOa}")
                if (targetOa > 0) append("/$targetOa")
                append(" · RO ${ev.actualRepeatOrder}")
                if (ev.actualCarton > 0.0) append(" · ${M245Formatters.fmtDec1(ev.actualCarton)} Ktn")
            }
            add(
                EveningCommercialPillarRow(
                    category = "NPL",
                    name = ev.rule.name,
                    badge = "NPL",
                    achievementPct = ev.overallPct,
                    statusLabel = bandLabel(ev.overallBand),
                    metricDetail = detail,
                    isBehind = ev.overallBand == AchievementBand.BEHIND
                )
            )
        }

        executiveSummary.activeFocusEvals.forEach { ev ->
            val detail = buildString {
                append("Omset ${M245Formatters.compactRp(ev.omsetAchievement.actual, false)}")
                if (ev.omsetAchievement.target > 0.0) {
                    append(" / ${M245Formatters.compactRp(ev.omsetAchievement.target, false)}")
                }
                append(" · OA ${ev.oaAchievement.actual.roundToInt()}")
            }
            add(
                EveningCommercialPillarRow(
                    category = "Fokus",
                    name = ev.rule.name,
                    badge = "FOKUS",
                    achievementPct = ev.overallPct,
                    statusLabel = bandLabel(ev.overallBand),
                    metricDetail = detail,
                    isBehind = ev.overallBand == AchievementBand.BEHIND
                )
            )
        }

        executiveSummary.activeProgramEvals.forEach { ev ->
            val qualPct = if (ev.totalParticipatingOutlets > 0) {
                (ev.qualifiedOutletsCount.toDouble() / ev.totalParticipatingOutlets.toDouble()) * 100.0
            } else 0.0
            val detail = buildString {
                append("Lolos ${ev.qualifiedOutletsCount} toko")
                if (ev.nearMissOutletsCount > 0) append(" · Hampir ${ev.nearMissOutletsCount}")
                if (ev.totalProgramOmset > 0.0) {
                    append(" · ${M245Formatters.compactRp(ev.totalProgramOmset, false)}")
                }
            }
            add(
                EveningCommercialPillarRow(
                    category = "Program",
                    name = ev.rule.name,
                    badge = "PROG",
                    achievementPct = qualPct,
                    statusLabel = if (ev.qualifiedOutletsCount > 0) "Aktif" else "Pantau",
                    metricDetail = detail,
                    isBehind = ev.qualifiedOutletsCount == 0 && ev.nearMissOutletsCount > 0
                )
            )
        }

        executiveSummary.activeDynamicKpiEvals.forEach { ev ->
            val detail = buildString {
                append("Capai ${formatDynamicMetricValue(ev.actualValue)}")
                if (ev.targetValue > 0.0) append(" / ${formatDynamicMetricValue(ev.targetValue)}")
                if (ev.baseOutletCount > 0) {
                    append(" · Lolos ${ev.qualifiedOutletsCount}/${ev.baseOutletCount} toko")
                }
            }
            add(
                EveningCommercialPillarRow(
                    category = "KPI Dinamis",
                    name = ev.rule.name,
                    badge = ev.rule.cleanBadge,
                    achievementPct = ev.overallPct,
                    statusLabel = bandLabel(ev.overallBand),
                    metricDetail = detail,
                    isBehind = ev.overallBand == AchievementBand.BEHIND
                )
            )
        }
    }

    private fun buildFieldHighlight(
        uiState: DashboardUiState,
        todayDateKey: String,
        stockItemParser: (String?) -> List<StockCardItem> = StockCardEngine::parseItems
    ): EveningFieldHighlight {
        // 1. Aktivitas Harian
        val todayActivities = uiState.dailyActivities.filter { it.activityDate.trim() == todayDateKey }
        val completedToday = todayActivities.count { it.resultStatus.equals("SELESAI", ignoreCase = true) }
        val followUpToday = todayActivities.count {
            it.resultStatus.equals("TINDAK_LANJUT", ignoreCase = true) ||
                it.resultStatus.equals("TERTUNDA", ignoreCase = true)
        }
        val billingToday = todayActivities.sumOf { it.billingCollectedAmount.coerceAtLeast(0.0) }
        val actHighlights = todayActivities.take(3).map { act ->
            val outletPart = if (act.outletName.isNotBlank()) " @ ${act.outletName}" else ""
            val outcomePart = when {
                act.resultOutcome.isNotBlank() -> " (${act.resultOutcome})"
                act.resultText.isNotBlank() -> " — ${act.resultText.take(45)}"
                else -> ""
            }
            "${act.categoryLabel}: ${act.title}$outletPart$outcomePart"
        }

        // 2. Kartu Stok Kritis (prioritaskan kunjungan hari ini; jika kosong tetap rangkum OOS dari semua kartu aktif)
        val todayCards = uiState.stockCards.filter { it.visitDate.trim() == todayDateKey }
        val stockScopeCards = if (todayCards.isNotEmpty()) todayCards else uiState.stockCards.take(15)
        var oosCount = 0
        var needsOrderCount = 0
        val oosAlertList = mutableListOf<String>()
        for (card in stockScopeCards) {
            val items = stockItemParser(card.itemsJson)
            for (item in items) {
                if (item.isOos) {
                    oosCount++
                    if (oosAlertList.size < 4) {
                        val prod = item.productName.ifBlank { item.pcode }
                        oosAlertList.add("$prod @ ${card.outletName} (Stok 0)")
                    }
                } else if (item.needsOrder) {
                    needsOrderCount++
                }
            }
        }

        // 3. Survey Kompetitor
        val todaySurveys = uiState.competitorSurveys.filter { it.surveyDate.trim() == todayDateKey }
        val surveyScope = if (todaySurveys.isNotEmpty()) todaySurveys else uiState.competitorSurveys.take(10)
        val highThreatCount = surveyScope.count { it.threatLevel.equals("TINGGI", ignoreCase = true) }
        val promoCount = surveyScope.count { !it.promoType.equals("TIDAK_ADA", ignoreCase = true) && it.promoType.isNotBlank() }
        val compHighlights = surveyScope
            .sortedByDescending { it.threatLevel.equals("TINGGI", ignoreCase = true) }
            .take(3)
            .map { sv ->
                val promoTag = if (!sv.promoType.equals("TIDAK_ADA", ignoreCase = true) && sv.promoDetail.isNotBlank()) {
                    " · ${sv.promoDetail.take(38)}"
                } else ""
                val threatTag = if (sv.threatLevel.equals("TINGGI", ignoreCase = true)) "[Tinggi] " else ""
                "$threatTag${sv.competitorBrand} ${sv.competitorProduct} @ ${sv.outletName}$promoTag"
            }

        return EveningFieldHighlight(
            totalActivitiesToday = todayActivities.size,
            completedActivitiesToday = completedToday,
            followUpActivitiesToday = followUpToday,
            billingCollectedTodayRp = billingToday,
            topActivityHighlights = actHighlights,
            totalActivitiesLogged = uiState.dailyActivities.size,
            stockCardsToday = todayCards.size,
            totalStockCardsLogged = uiState.stockCards.size,
            totalOosSkuCount = oosCount,
            totalNeedsOrderSkuCount = needsOrderCount,
            topOosAlerts = oosAlertList,
            competitorSurveysToday = todaySurveys.size,
            totalCompetitorSurveysLogged = uiState.competitorSurveys.size,
            highThreatCompetitorCount = highThreatCount,
            activePromoCompetitorCount = promoCount,
            topCompetitorHighlights = compHighlights
        )
    }

    /**
     * Format Teks WhatsApp 1-Ketuk siap kirim ke Atasan (BM / ASM / Area Manager).
     */
    fun formatBossWhatsAppText(
        summary: EveningRecapSummary,
        supervisorNote: String = "",
        options: EveningRecapOptions = EveningRecapOptions()
    ): String = buildString {
        appendLine("*LAPORAN EVALUASI SORE TIM SALES*")
        appendLine("Tanggal: ${summary.dateDisplay} · Periode: *${summary.periodLabel}*")
        if (summary.scopeSummary.isNotBlank()) {
            appendLine("Cakupan: ${summary.scopeSummary}")
        }
        appendLine()

        appendLine("*1. PENCAPAIAN OMSET & BENCHMARK*")
        appendLine("• MTD Omset: *${M245Formatters.compactRp(summary.mtdOmsetRp)}*")
        if (summary.targetOmsetRp > 0.0) {
            appendLine(
                "• Target: ${M245Formatters.compactRp(summary.targetOmsetRp)} (*${M245Formatters.pct(summary.achievementPct)}*) · Gap *${M245Formatters.compactRp(summary.gapOmsetRp)}*"
            )
        }
        appendLine(
            "• Produktivitas: OA *${M245Formatters.fmtInt(summary.oaCount)}* · Faktur ${M245Formatters.fmtInt(summary.invoiceCount)} · ${M245Formatters.fmtDec1(summary.cartonTotal)} Ktn"
        )
        val benchParts = mutableListOf<String>()
        summary.avg5wOmset?.let { benchParts.add("5W ${M245Formatters.compactRp(it, false)}/mgg") }
        summary.avg13wOmset?.let { benchParts.add("13W ${M245Formatters.compactRp(it, false)}/mgg") }
        summary.totalLmOmset?.let { benchParts.add("LM ${M245Formatters.compactRp(it, false)}") }
        if (benchParts.isNotEmpty()) {
            appendLine("• Acuan: ${benchParts.joinToString(" | ")}")
        }
        if (summary.totalSalesmen > 0) {
            appendLine(
                "• Tim: ${summary.totalSalesmen} Salesman (On-Track ${summary.onTrackSalesmenCount}, Kritis/Kejar ${summary.behindSalesmenCount}) · Briefing Pagi ${summary.briefingSentCount}/${summary.totalSalesmen}"
            )
        }

        if (options.includeSalesmanRanking && summary.salesmanRanking.isNotEmpty()) {
            appendLine()
            appendLine("*2. RANKING PERFORMA SALESMAN*")
            summary.salesmanRanking.take(8).forEach { sm ->
                val targetPart = if (sm.targetOmsetRp > 0.0) {
                    " | ${M245Formatters.pct(sm.achievementPct)} | Gap ${M245Formatters.compactRp(sm.gapOmsetRp, false)}"
                } else ""
                appendLine(
                    "${sm.rank}. *${sm.salesmanName}* [${sm.paceStatus.label}] — ${M245Formatters.compactRp(sm.mtdOmsetRp, false)}$targetPart · OA ${sm.oaCount}/${sm.callCount}"
                )
            }
            if (summary.salesmanRanking.size > 8) {
                appendLine("… +${summary.salesmanRanking.size - 8} salesman lainnya.")
            }
        }

        if (options.includeCommercialPillars && summary.commercialPillars.isNotEmpty()) {
            appendLine()
            appendLine("*3. RINGKASAN NPL, FOKUS, PROGRAM & KPI DINAMIS*")
            if (summary.hasDynamicKpi && summary.weightedDynamicKpiPct > 0.0) {
                appendLine("• Skor Tertimbang Studio KPI Dinamis: *${M245Formatters.pct(summary.weightedDynamicKpiPct)}*")
            }
            summary.commercialPillars.take(8).forEach { p ->
                appendLine(
                    "• [${p.category}] *${p.name}* (${M245Formatters.pct(p.achievementPct)} · ${p.statusLabel}) — ${p.metricDetail}"
                )
            }
        }

        if (options.includeFieldSummary) {
            val fh = summary.fieldHighlight
            appendLine()
            appendLine("*4. REKAP LAPANGAN HARI INI*")
            appendLine(
                "• Aktivitas Harian: *${fh.totalActivitiesToday}* hari ini (Selesai ${fh.completedActivitiesToday}, Tindak Lanjut ${fh.followUpActivitiesToday})" +
                    if (fh.billingCollectedTodayRp > 0.0) " · Tagih ${M245Formatters.compactRp(fh.billingCollectedTodayRp, false)}" else ""
            )
            fh.topActivityHighlights.forEach { appendLine("  - $it") }

            appendLine(
                "• Kartu Stok: *${fh.stockCardsToday}* kunjungan hari ini · SKU Kosong (OOS) *${fh.totalOosSkuCount}* · Perlu Order ${fh.totalNeedsOrderSkuCount}"
            )
            fh.topOosAlerts.take(3).forEach { appendLine("  - $it") }

            appendLine(
                "• Survey Kompetitor: *${fh.competitorSurveysToday}* temuan hari ini · Ancaman Tinggi *${fh.highThreatCompetitorCount}* · Promo Aktif ${fh.activePromoCompetitorCount}"
            )
            fh.topCompetitorHighlights.take(2).forEach { appendLine("  - $it") }
        }

        if (options.includeSupervisorNote && supervisorNote.isNotBlank()) {
            appendLine()
            appendLine("*5. CATATAN SUPERVISOR & RENCANA BESOK*")
            appendLine(supervisorNote.trim())
        }

        appendLine()
        append("Demikian laporan evaluasi sore hari ini. Terima kasih.")
    }

    fun buildPosterCaption(
        summary: EveningRecapSummary,
        supervisorNote: String = ""
    ): String = buildString {
        appendLine("*LAPORAN EVALUASI SORE — ${summary.dateDisplay}*")
        appendLine("Periode ${summary.periodLabel} · MTD *${M245Formatters.compactRp(summary.mtdOmsetRp)}*")
        if (summary.targetOmsetRp > 0.0) {
            appendLine("Pencapaian: *${M245Formatters.pct(summary.achievementPct)}* (Gap ${M245Formatters.compactRp(summary.gapOmsetRp, false)})")
        }
        val fh = summary.fieldHighlight
        appendLine("Lapangan: ${fh.totalActivitiesToday} Aktivitas · ${fh.totalOosSkuCount} SKU OOS · ${fh.competitorSurveysToday} Survey Kompetitor")
        if (supervisorNote.isNotBlank()) {
            appendLine("Catatan: ${supervisorNote.trim()}")
        }
    }.trim()

    private fun bandLabel(band: AchievementBand): String = when (band) {
        AchievementBand.ACHIEVED -> "Tercapai"
        AchievementBand.ON_TRACK -> "On-Track"
        AchievementBand.BEHIND -> "Kejar"
    }

    private fun formatDynamicMetricValue(v: Double): String {
        return if (v >= 100_000.0) {
            M245Formatters.compactRp(v, false)
        } else if (v % 1.0 == 0.0) {
            M245Formatters.fmtInt(v.roundToInt())
        } else {
            M245Formatters.fmtDec1(v)
        }
    }
}
