package com.example.domain

import com.example.data.local.OutletFollowUpEntity
import com.example.data.local.OutletMasterEntity
import com.example.data.local.TransactionEntity
import com.example.domain.settings.AchievementBand
import com.example.domain.settings.DynamicKpiRule
import com.example.domain.settings.DynamicKpiRuleEngine
import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.domain.settings.SharedRuleEngine
import com.example.domain.settings.SharedScopeFilter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class BriefingPaceStatus(val label: String) {
    KRITIS("Kritis"),
    KEJAR("Kejar"),
    ON_TRACK("On-Track"),
    TANPA_TARGET("Pantau")
}

enum class MorningBriefingFilter(val label: String) {
    SEMUA("Semua"),
    BELUM_KIRIM("Belum Kirim"),
    BUTUH_KEJAR("Kritis/Kejar"),
    SUDAH_KIRIM("Terkirim")
}

data class PriorityVisitOutlet(
    val rank: Int,
    val outletKey: String,
    val identityKey: String,
    val outletNo: String,
    val outletName: String,
    val rayon: String,
    val tipe: String,
    val isOa: Boolean,
    val isSupervisorStarred: Boolean,
    val priorityScore: Int,
    val priorityTierLabel: String,
    val headlineTargetRp: Double,
    val mtdRp: Double,
    val gapRp: Double,
    val w5Rp: Double,
    val w13Rp: Double,
    val daysSinceLastOrder: Int?,
    val lastOrderDateDisplay: String,
    val focusPendingCount: Int,
    val focusTotalCount: Int,
    val nplPendingCount: Int,
    val nplTotalCount: Int,
    val programPendingCount: Int,
    val programTotalCount: Int,
    val dynamicKpiPendingBadges: List<String>,
    val dynamicKpiTotalCount: Int,
    val reasonTags: List<String>,
    val pitchSummary: String,
    val dailyTargetCard: DailyTargetOutletCard
)

data class SalesmanBriefingCardData(
    val salesmanName: String,
    val selectedRayon: String,
    val availableRayons: List<String>,
    val paceStatus: BriefingPaceStatus,
    val isSentToday: Boolean,
    val periodLabel: String,
    val targetOmsetRp: Double,
    val mtdOmsetRp: Double,
    val gapOmsetRp: Double,
    val achievementPct: Double,
    val avg5wOmset: Double?,
    val avg13wOmset: Double?,
    val callOutletCount: Int,
    val oaCount: Int,
    val zeroOrderCount: Int,
    val highPriorityOutletCount: Int,
    val focusNotYetCount: Int,
    val nplNotYetCount: Int,
    val programNotYetCount: Int,
    val dynamicKpiNotYetCount: Int,
    val dynamicKpiGapList: List<DailyTargetRuleGapCount>,
    val priorityRoute: List<PriorityVisitOutlet>,
    val dailyTargetPayload: SalesmanDailyTargetPayload
)

data class MorningBriefingSummary(
    val dateKey: String = "",
    val dateDisplay: String = "",
    val periodLabel: String = "—",
    val totalSalesmen: Int = 0,
    val sentSalesmenCount: Int = 0,
    val criticalOrBehindCount: Int = 0,
    val totalPriorityOutletsCount: Int = 0,
    val totalZeroOrderOutletsCount: Int = 0,
    val salesmen: List<SalesmanBriefingCardData> = emptyList()
)

/**
 * Mesin Paket Briefing Pagi 1-Ketuk & Rute Kunjungan Prioritas untuk Supervisor/ASM.
 * Menggabungkan Mesin Tunggal 5W/13W/MTD, Target, NPL, Produk Fokus, Program Berjalan,
 * dan Studio KPI Dinamis menjadi skor prioritas kunjungan 0–100 per toko + kiriman WA/Poster.
 */
object MorningBriefingEngine {

    fun todayDateKey(now: Date = Date()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)

    fun todayDateDisplay(now: Date = Date()): String =
        SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(now)

    /**
     * Hitung skor prioritas gabungan (0–100) untuk 1 toko dalam Rute Kunjungan Prioritas:
     * - Belum Beli / Zero Order (MTD = 0) + bonus toko aktif historis 5W/13W
     * - Gap Omset terhadap target / rata-rata 5W-13W-LM
     * - NPL belum ambil
     * - Produk Fokus belum order
     * - Studio KPI Dinamis belum lulus
     * - Program Berjalan belum lolos strata
     * - Tanda Prioritas Supervisor & lama tidak order (>= 14 hari)
     */
    fun computePriorityScore(
        isOa: Boolean,
        gapRp: Double,
        headlineTargetRp: Double,
        w5Rp: Double,
        w13Rp: Double,
        nplPending: Int,
        focusPending: Int,
        dynamicKpiPending: Int,
        programPending: Int,
        isSupervisorStarred: Boolean,
        daysSinceLastOrder: Int?
    ): Int {
        var score = 0

        if (!isOa) {
            score += 28
            if (w5Rp > 0.0 || w13Rp > 0.0 || headlineTargetRp > 0.0) {
                score += 8
            }
        }

        if (gapRp > 0.0) {
            val baseDenom = max(headlineTargetRp, 500_000.0)
            val ratioPts = ((gapRp / baseDenom).coerceIn(0.0, 1.0) * 18.0).roundToInt()
            val scalePts = when {
                gapRp >= 2_500_000.0 -> 6
                gapRp >= 1_000_000.0 -> 4
                else -> 2
            }
            score += min(24, ratioPts + scalePts)
        }

        if (nplPending > 0) score += 15
        if (focusPending > 0) score += 10
        if (dynamicKpiPending > 0) score += 10
        if (programPending > 0) score += 5
        if (isSupervisorStarred) score += 8
        if (daysSinceLastOrder != null && daysSinceLastOrder >= 14) score += 5

        return score.coerceIn(0, 100)
    }

    fun buildSummary(
        allTransactions: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        uiState: DashboardUiState,
        executiveSummary: ExecutiveDashboardSummary,
        sentSalesmenToday: Set<String> = emptySet(),
        selectedRayonBySalesman: Map<String, String> = emptyMap(),
        now: Date = Date()
    ): MorningBriefingSummary {
        val dateKey = todayDateKey(now)
        val dateDisplay = todayDateDisplay(now)

        // Kumpulkan semua nama salesman yang relevan sesuai filter aktif
        val activeSalesmenSet = LinkedHashSet<String>()
        uiState.computed.salesmanTable.forEach { row ->
            val name = row.salesman.trim()
            if (name.isNotEmpty() && name != "—") activeSalesmenSet.add(name)
        }
        val selectedGlobalSalesmen = uiState.filterState.selections[FilterDimension.SALESMAN].orEmpty()
        if (activeSalesmenSet.isEmpty()) {
            if (selectedGlobalSalesmen.isNotEmpty()) {
                selectedGlobalSalesmen.forEach { s -> if (s.isNotBlank()) activeSalesmenSet.add(s.trim()) }
            } else {
                allTransactions.forEach { t ->
                    val name = t.salesman.trim()
                    if (name.isNotEmpty() && name != "—") activeSalesmenSet.add(name)
                }
                allMasterOutlets.forEach { o ->
                    val name = o.salesman.trim()
                    if (name.isNotEmpty() && name != "—") activeSalesmenSet.add(name)
                }
            }
        }

        val periodLabel = when {
            uiState.filterState.fromDate.isNotBlank() || uiState.filterState.toDate.isNotBlank() ->
                FilterStateCodec.formatDateRangeChip(uiState.filterState.fromDate, uiState.filterState.toDate)
            uiState.filterState.activeMonths.isNotEmpty() ->
                M245Formatters.formatActivePeriodsSummary(uiState.filterState.activeMonths)
            uiState.computed.allMonths.isNotEmpty() ->
                M245Formatters.formatActivePeriodsSummary(listOf(uiState.computed.allMonths.last()))
            else -> dateDisplay
        }

        if (activeSalesmenSet.isEmpty()) {
            return MorningBriefingSummary(
                dateKey = dateKey,
                dateDisplay = dateDisplay,
                periodLabel = periodLabel
            )
        }

        val sentNormalized = sentSalesmenToday.map { it.trim().lowercase(Locale.ROOT) }.toSet()
        val salesmanStatsByKey = uiState.computed.salesmanTable.associateBy {
            it.salesman.trim().lowercase(Locale.ROOT)
        }
        val scorecardByKey = executiveSummary.salesmanScorecards.associateBy {
            it.salesman.trim().lowercase(Locale.ROOT)
        }
        val activeDynamicRules: List<DynamicKpiRule> = executiveSummary.activeDynamicKpiEvals
            .map { it.rule }
            .filter { it.isActive && it.showInOutletMission }

        val starredIdentityKeys = HashSet<String>()
        for ((k, fu) in uiState.outletFollowUps) {
            if (fu.isPriority) {
                starredIdentityKeys.add(k.trim().uppercase(Locale.ROOT))
                val norm = normalizeIdentity(k, "", "")
                if (norm.isNotEmpty()) starredIdentityKeys.add(norm)
            }
        }

        val cards = activeSalesmenSet.map { smName ->
            val smKey = smName.lowercase(Locale.ROOT)
            val availableRayons = SalesmanDailyTargetEngine.availableRayonsForSalesman(
                salesmanName = smName,
                allMasterOutlets = allMasterOutlets,
                allTransactions = allTransactions
            )
            val requestedRayon = selectedRayonBySalesman[smName].orEmpty().trim()
            val effectiveRayon = if (requestedRayon.isNotBlank() &&
                availableRayons.any { it.equals(requestedRayon, ignoreCase = true) }
            ) requestedRayon else ""

            buildSalesmanBriefingCard(
                salesmanName = smName,
                selectedRayon = effectiveRayon,
                availableRayons = availableRayons,
                isSentToday = smKey in sentNormalized,
                salesmanRow = salesmanStatsByKey[smKey],
                scorecard = scorecardByKey[smKey],
                activeDynamicRules = activeDynamicRules,
                starredIdentityKeys = starredIdentityKeys,
                allTransactions = allTransactions,
                allMasterOutlets = allMasterOutlets,
                uiState = uiState,
                executiveSummary = executiveSummary
            )
        }.sortedWith(
            compareBy<SalesmanBriefingCardData> { it.isSentToday }
                .thenBy { paceOrder(it.paceStatus) }
                .thenByDescending { it.gapOmsetRp }
                .thenByDescending { it.zeroOrderCount }
                .thenBy { it.salesmanName.lowercase(Locale.ROOT) }
        )

        return MorningBriefingSummary(
            dateKey = dateKey,
            dateDisplay = dateDisplay,
            periodLabel = periodLabel,
            totalSalesmen = cards.size,
            sentSalesmenCount = cards.count { it.isSentToday },
            criticalOrBehindCount = cards.count {
                it.paceStatus == BriefingPaceStatus.KRITIS || it.paceStatus == BriefingPaceStatus.KEJAR
            },
            totalPriorityOutletsCount = cards.sumOf { it.highPriorityOutletCount },
            totalZeroOrderOutletsCount = cards.sumOf { it.zeroOrderCount },
            salesmen = cards
        )
    }

    private fun buildSalesmanBriefingCard(
        salesmanName: String,
        selectedRayon: String,
        availableRayons: List<String>,
        isSentToday: Boolean,
        salesmanRow: SalesmanPerformanceRow?,
        scorecard: com.example.domain.settings.ExecutiveSalesmanScorecard?,
        activeDynamicRules: List<DynamicKpiRule>,
        starredIdentityKeys: Set<String>,
        allTransactions: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        uiState: DashboardUiState,
        executiveSummary: ExecutiveDashboardSummary
    ): SalesmanBriefingCardData {
        // 1. Bangun payload dasar harian (sudah pakai Single Engine AggregateBenchmarkEngine)
        val basePayload = SalesmanDailyTargetEngine.buildPayload(
            salesmanName = salesmanName,
            rayonFilter = selectedRayon,
            allMasterOutlets = allMasterOutlets,
            allTransactions = allTransactions,
            uiState = uiState,
            executiveSummary = executiveSummary
        )

        // 2. Evaluasi Studio KPI Dinamis per toko untuk salesman ini
        val smDynamicRules = activeDynamicRules.filter {
            it.salesman.isBlank() || it.salesman.equals(salesmanName, ignoreCase = true)
        }
        val smAllTx = allTransactions.filter { it.salesman.trim().equals(salesmanName, ignoreCase = true) }
        val dynamicPassedByRule: List<Pair<DynamicKpiRule, Set<String>>> = smDynamicRules.map { rule ->
            val scoped = SharedRuleEngine.filterTransactionsByScope(
                transactions = smAllTx,
                scope = SharedScopeFilter(
                    startDate = rule.startDate,
                    endDate = rule.endDate,
                    salesmen = setOf(salesmanName),
                    divisi = rule.divisi,
                    subbrands = rule.subbrands,
                    products = rule.products,
                    channels = rule.channels,
                    outletTypes = rule.outletTypes
                )
            )
            val groupedByOutlet = scoped.groupBy { normalizeIdentity(it.outletKey, it.outletNo, it.outlet) }
            val passedIds = HashSet<String>()
            for ((idKey, txList) in groupedByOutlet) {
                if (idKey.isEmpty()) continue
                if (DynamicKpiRuleEngine.evaluateOutletRows(rule, txList).passed) {
                    passedIds.add(idKey)
                }
            }
            rule to passedIds
        }

        // 3. Hitung Skor Gabungan & susun Rute Kunjungan Prioritas
        val scoredDrafts = basePayload.outlets.map { card ->
            val idKey = normalizeIdentity(card.outletKey, card.outletNo, card.outletName)
            val isStarred = card.outletKey.trim().uppercase(Locale.ROOT) in starredIdentityKeys ||
                idKey in starredIdentityKeys

            val focusPending = max(0, card.focusTotal - card.focusDone)
            val nplPending = max(0, card.nplTotal - card.nplDone)
            val progPending = max(0, card.progTotal - card.progDone)
            val kpiPendingBadges = dynamicPassedByRule.mapNotNull { (rule, passedSet) ->
                if (idKey !in passedSet) rule.cleanBadge else null
            }

            val score = computePriorityScore(
                isOa = card.isOa,
                gapRp = card.gapRp,
                headlineTargetRp = card.headlineTargetRp,
                w5Rp = card.w5Rp,
                w13Rp = card.w13Rp,
                nplPending = nplPending,
                focusPending = focusPending,
                dynamicKpiPending = kpiPendingBadges.size,
                programPending = progPending,
                isSupervisorStarred = isStarred,
                daysSinceLastOrder = card.daysSinceLastOrder
            )

            val tierLabel = when {
                score >= 65 -> "PRIORITAS 1"
                score >= 40 -> "PRIORITAS 2"
                else -> "PANTAU"
            }

            val tags = buildList {
                if (isStarred) add("★ Prioritas")
                if (!card.isOa) add("Belum Beli")
                if (card.gapRp > 0.0) add("Gap ${M245Formatters.compactRp(card.gapRp, false)}")
                if (nplPending > 0) add("NPL ${card.nplDone}/${card.nplTotal}")
                if (focusPending > 0) add("Fokus ${card.focusDone}/${card.focusTotal}")
                if (kpiPendingBadges.isNotEmpty()) {
                    val label = if (kpiPendingBadges.size == 1) kpiPendingBadges.first() else "${kpiPendingBadges.size} KPI"
                    add("KPI: $label")
                }
                if (progPending > 0) add("Program ${card.progDone}/${card.progTotal}")
                if (card.daysSinceLastOrder != null && card.daysSinceLastOrder >= 14) {
                    add("Lama ${card.daysSinceLastOrder}h")
                }
            }

            val pitch = buildString {
                if (!card.isOa) {
                    append("Follow-up order perdana periode ini")
                } else if (card.gapRp > 0.0) {
                    append("Kejar gap ${M245Formatters.compactRp(card.gapRp)}")
                } else {
                    append("Pertahankan repeat order")
                }
                val pushes = mutableListOf<String>()
                if (nplPending > 0) pushes.add("NPL")
                if (focusPending > 0) pushes.add("Fokus")
                if (kpiPendingBadges.isNotEmpty()) pushes.add(kpiPendingBadges.joinToString("/"))
                if (progPending > 0) pushes.add("Program")
                if (pushes.isNotEmpty()) {
                    append(" · tawarkan ")
                    append(pushes.joinToString(", "))
                }
            }

            PriorityVisitOutlet(
                rank = 0,
                outletKey = card.outletKey,
                identityKey = idKey,
                outletNo = card.outletNo,
                outletName = card.outletName,
                rayon = card.rayon,
                tipe = card.tipe,
                isOa = card.isOa,
                isSupervisorStarred = isStarred,
                priorityScore = score,
                priorityTierLabel = tierLabel,
                headlineTargetRp = card.headlineTargetRp,
                mtdRp = card.mtdRp,
                gapRp = card.gapRp,
                w5Rp = card.w5Rp,
                w13Rp = card.w13Rp,
                daysSinceLastOrder = card.daysSinceLastOrder,
                lastOrderDateDisplay = card.lastOrderDateDisplay,
                focusPendingCount = focusPending,
                focusTotalCount = card.focusTotal,
                nplPendingCount = nplPending,
                nplTotalCount = card.nplTotal,
                programPendingCount = progPending,
                programTotalCount = card.progTotal,
                dynamicKpiPendingBadges = kpiPendingBadges,
                dynamicKpiTotalCount = smDynamicRules.size,
                reasonTags = tags,
                pitchSummary = pitch,
                dailyTargetCard = card
            )
        }.sortedWith(
            compareByDescending<PriorityVisitOutlet> { it.priorityScore }
                .thenByDescending { it.gapRp }
                .thenBy { it.isOa }
                .thenBy { it.outletName.lowercase(Locale.ROOT) }
        ).mapIndexed { idx, item ->
            item.copy(
                rank = idx + 1,
                dailyTargetCard = item.dailyTargetCard.copy(index = idx + 1)
            )
        }

        // Re-order outlets on DailyTargetPayload so PNG Poster ALSO follows the Priority Visit Route!
        val prioritizedPayload = basePayload.copy(
            outlets = scoredDrafts.map { it.dailyTargetCard }
        )

        val targetOmset = when {
            scorecard != null && scorecard.targetOmset > 0.0 -> scorecard.targetOmset
            basePayload.targetOmsetRp > 0.0 -> basePayload.targetOmsetRp
            else -> 0.0
        }
        val mtdOmset = when {
            selectedRayon.isNotBlank() -> basePayload.totalMtdOmsetRp
            salesmanRow != null -> salesmanRow.omset
            else -> basePayload.totalMtdOmsetRp
        }
        val gapOmset = if (targetOmset > 0.0) max(0.0, targetOmset - mtdOmset) else 0.0
        val achPct = if (targetOmset > 0.0) (mtdOmset / targetOmset) * 100.0 else 0.0

        val paceStatus = when {
            targetOmset <= 0.0 -> BriefingPaceStatus.TANPA_TARGET
            scorecard != null -> when (scorecard.overallBand) {
                AchievementBand.ACHIEVED, AchievementBand.ON_TRACK -> BriefingPaceStatus.ON_TRACK
                AchievementBand.BEHIND -> if (achPct < 55.0) BriefingPaceStatus.KRITIS else BriefingPaceStatus.KEJAR
            }
            achPct >= 85.0 -> BriefingPaceStatus.ON_TRACK
            achPct >= 55.0 -> BriefingPaceStatus.KEJAR
            else -> BriefingPaceStatus.KRITIS
        }

        val dynamicKpiGapList = dynamicPassedByRule.map { (rule, passedSet) ->
            val pending = scoredDrafts.count { it.identityKey !in passedSet }
            DailyTargetRuleGapCount(
                ruleName = "${rule.cleanBadge} · ${rule.name}",
                notOrderedCount = pending
            )
        }

        return SalesmanBriefingCardData(
            salesmanName = salesmanName,
            selectedRayon = selectedRayon,
            availableRayons = availableRayons,
            paceStatus = paceStatus,
            isSentToday = isSentToday,
            periodLabel = basePayload.periodLabel,
            targetOmsetRp = targetOmset,
            mtdOmsetRp = mtdOmset,
            gapOmsetRp = gapOmset,
            achievementPct = achPct,
            avg5wOmset = salesmanRow?.avg5wOmset?.takeIf { it > 0.0 },
            avg13wOmset = salesmanRow?.avg13wOmset?.takeIf { it > 0.0 },
            callOutletCount = basePayload.callOutletCount,
            oaCount = basePayload.oaCount,
            zeroOrderCount = max(0, basePayload.callOutletCount - basePayload.oaCount),
            highPriorityOutletCount = scoredDrafts.count { it.priorityScore >= 55 },
            focusNotYetCount = scoredDrafts.count { it.focusPendingCount > 0 },
            nplNotYetCount = scoredDrafts.count { it.nplPendingCount > 0 },
            programNotYetCount = scoredDrafts.count { it.programPendingCount > 0 },
            dynamicKpiNotYetCount = scoredDrafts.count { it.dynamicKpiPendingBadges.isNotEmpty() },
            dynamicKpiGapList = dynamicKpiGapList,
            priorityRoute = scoredDrafts,
            dailyTargetPayload = prioritizedPayload
        )
    }

    /**
     * Format teks WhatsApp siap kirim 1-ketuk untuk 1 Salesman berisi ringkasan target,
     * gap komersial (NPL, Fokus, KPI Dinamis, Program), dan Top Rute Kunjungan Prioritas.
     */
    fun formatSalesmanWhatsAppText(
        card: SalesmanBriefingCardData,
        supervisorNote: String = "",
        maxOutlets: Int = 10
    ): String = buildString {
        val rayonText = if (card.selectedRayon.isNotBlank()) " · Rayon ${card.selectedRayon}" else ""
        appendLine("*BRIEFING PAGI & RUTE PRIORITAS*")
        appendLine("Salesman: *${card.salesmanName}*$rayonText")
        appendLine("Periode: ${card.periodLabel} · ${card.dailyTargetPayload.generatedDateLabel}")
        appendLine()

        appendLine("*RINGKASAN TARGET & CAPAIAN*")
        appendLine("• MTD Omset: *${M245Formatters.compactRp(card.mtdOmsetRp)}*")
        if (card.targetOmsetRp > 0.0) {
            appendLine(
                "• Target: ${M245Formatters.compactRp(card.targetOmsetRp)} (${M245Formatters.pct(card.achievementPct)}) · Gap *${M245Formatters.compactRp(card.gapOmsetRp)}*"
            )
        }
        appendLine("• Outlet Aktif (OA): *${card.oaCount}/${card.callOutletCount}* · Belum Beli: *${card.zeroOrderCount} toko*")
        val w5 = card.avg5wOmset
        val w13 = card.avg13wOmset
        if (w5 != null || w13 != null) {
            val parts = mutableListOf<String>()
            if (w5 != null) parts.add("Avg 5W ${M245Formatters.compactRp(w5)}/mgg")
            if (w13 != null) parts.add("Avg 13W ${M245Formatters.compactRp(w13)}/mgg")
            appendLine("• Acuan: ${parts.joinToString(" | ")}")
        }

        val commercialAlerts = mutableListOf<String>()
        if (card.nplNotYetCount > 0) commercialAlerts.add("NPL (${card.nplNotYetCount} toko belum)")
        if (card.focusNotYetCount > 0) commercialAlerts.add("Fokus (${card.focusNotYetCount} toko belum)")
        if (card.dynamicKpiNotYetCount > 0) commercialAlerts.add("KPI Dinamis (${card.dynamicKpiNotYetCount} toko belum)")
        if (card.programNotYetCount > 0) commercialAlerts.add("Program (${card.programNotYetCount} toko belum)")
        if (commercialAlerts.isNotEmpty()) {
            appendLine()
            appendLine("*MISI WAJIB HARI INI*")
            commercialAlerts.forEach { appendLine("• $it") }
        }

        val topRoute = card.priorityRoute.take(maxOutlets)
        if (topRoute.isNotEmpty()) {
            appendLine()
            appendLine("*RUTE KUNJUNGAN PRIORITAS (TOP ${topRoute.size})*")
            topRoute.forEach { outlet ->
                val tagsLine = outlet.reasonTags.take(4).joinToString(" · ")
                val rayonTag = if (outlet.rayon.isNotBlank() && outlet.rayon != "—") " (${outlet.rayon})" else ""
                appendLine("${outlet.rank}. *${outlet.outletName}*$rayonTag [Skor ${outlet.priorityScore}]")
                if (tagsLine.isNotBlank()) {
                    appendLine("   ↳ $tagsLine")
                }
            }
            if (card.priorityRoute.size > topRoute.size) {
                appendLine("… +${card.priorityRoute.size - topRoute.size} toko lainnya di daftar Call.")
            }
        }

        if (supervisorNote.isNotBlank()) {
            appendLine()
            appendLine("*CATATAN SUPERVISOR*")
            appendLine(supervisorNote.trim())
        }
        appendLine()
        append("Semangat eksekusi hari ini!")
    }

    /**
     * Format rekap singkat seluruh tim untuk dikirim ke grup WA Supervisor/Tim.
     */
    fun formatTeamBriefingRecapWhatsApp(
        summary: MorningBriefingSummary,
        supervisorNote: String = ""
    ): String = buildString {
        appendLine("*REKAP BRIEFING PAGI TIM SALES*")
        appendLine("Tanggal: ${summary.dateDisplay} · Periode: ${summary.periodLabel}")
        appendLine("Tim: ${summary.totalSalesmen} Salesman · Kritis/Kejar: ${summary.criticalOrBehindCount} · Toko Prioritas: ${summary.totalPriorityOutletsCount}")
        appendLine()
        summary.salesmen.forEachIndexed { idx, sm ->
            val pctPart = if (sm.targetOmsetRp > 0.0) {
                " (${M245Formatters.pct(sm.achievementPct)} | Gap ${M245Formatters.compactRp(sm.gapOmsetRp, false)})"
            } else ""
            appendLine("${idx + 1}. *${sm.salesmanName}* [${sm.paceStatus.label}]")
            appendLine("   MTD ${M245Formatters.compactRp(sm.mtdOmsetRp, false)}$pctPart · OA ${sm.oaCount}/${sm.callOutletCount} · Belum Beli ${sm.zeroOrderCount}")
            val topStore = sm.priorityRoute.firstOrNull()
            if (topStore != null) {
                appendLine("   Fokus #1: ${topStore.outletName} (${topStore.reasonTags.take(2).joinToString(", ")})")
            }
        }
        if (supervisorNote.isNotBlank()) {
            appendLine()
            appendLine("*ARAHAN PAGI*")
            appendLine(supervisorNote.trim())
        }
    }

    private fun paceOrder(status: BriefingPaceStatus): Int = when (status) {
        BriefingPaceStatus.KRITIS -> 0
        BriefingPaceStatus.KEJAR -> 1
        BriefingPaceStatus.ON_TRACK -> 2
        BriefingPaceStatus.TANPA_TARGET -> 3
    }

    private fun normalizeIdentity(outletKey: String, outletNo: String, outletName: String): String {
        return M245CanonicalMath.canonicalOutletKey(
            outletNo = outletNo.ifBlank { outletKey.substringBefore("|", "").trim() },
            outletName = outletName.ifBlank { outletKey.substringAfter("|", outletKey).trim() }
        )
    }
}
