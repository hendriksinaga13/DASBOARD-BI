package com.example.domain

import com.example.data.local.OutletFollowUpEntity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class OutletRiskSeverity(val label: String) {
    KRITIS("Kritis"),
    WASPADA("Waspada"),
    AMAN("Aman")
}

data class OutletDropRiskAssessment(
    val urgencyScore: Int,
    val severity: OutletRiskSeverity,
    val baselineRp: Double,
    val dropPct: Double,
    val isDrop30: Boolean,
    val isDormant14d: Boolean,
    val isUrgent: Boolean,
    val riskBadges: List<String>,
    val primaryReason: String
)

data class OutletDropRadarCounts(
    val drop30Count: Int = 0,
    val dormant14dCount: Int = 0,
    val urgentTotalCount: Int = 0,
    val priorityCount: Int = 0,
    val totalDropRiskGapRp: Double = 0.0
)

/**
 * Mesin deteksi otomatis Toko Drop Omset (>= 30% dari acuan 5W/LM/Target) dan
 * Toko Lama Tidak Order (>= 14 hari), plus skor urgensi 0-100 dan format instruksi WA 1-ketuk ke Salesman.
 */
object OutletDropRiskEngine {

    const val DROP_THRESHOLD_PCT = 30.0
    const val DORMANT_THRESHOLD_DAYS = 14

    fun assess(
        row: OutletMonitoringRow,
        followUp: OutletFollowUpEntity? = null
    ): OutletDropRiskAssessment {
        val baselineRp = max(row.avgLmOms, max(row.avg5wOms, row.tgtOms)).coerceAtLeast(0.0)
        val dropPct = if (baselineRp > 0.0 && row.capaiOms < baselineRp) {
            ((baselineRp - row.capaiOms) / baselineRp) * 100.0
        } else {
            0.0
        }

        val isDrop30 = baselineRp > 0.0 && dropPct >= DROP_THRESHOLD_PCT
        val days = row.daysSinceLastOrder
        val isDormant14d = (days != null && days >= DORMANT_THRESHOLD_DAYS) ||
            (row.isNotYet && days == null && baselineRp > 0.0)
        val isPriority = followUp?.isPriority == true
        val followStatus = OutletFollowUpStatus.fromCode(followUp?.status)
        val isDone = followStatus == OutletFollowUpStatus.SELESAI
        val negativeGap = if (row.gapOms < 0.0) abs(row.gapOms) else 0.0

        var score = 0
        if (isDrop30) {
            score += when {
                dropPct >= 75.0 -> 34
                dropPct >= 50.0 -> 28
                else -> 22
            }
        }
        if (isDormant14d) {
            score += when {
                days != null && days >= 30 -> 26
                days != null && days >= 21 -> 22
                else -> 18
            }
        }
        if (row.isNotYet) {
            score += 14
        }
        if (negativeGap > 0.0) {
            score += when {
                negativeGap >= 3_000_000.0 -> 16
                negativeGap >= 1_000_000.0 -> 11
                else -> 6
            }
        }
        if (row.mission.hasPendingMission) {
            val pendingPillars = countPendingMissions(row.mission)
            score += min(12, pendingPillars * 4)
        }
        if (isPriority) {
            score += 12
        }
        if (isDone) {
            score = (score * 0.45).roundToInt()
        }

        val finalScore = score.coerceIn(0, 100)
        val severity = when {
            finalScore >= 60 || (isDrop30 && isDormant14d) -> OutletRiskSeverity.KRITIS
            finalScore >= 30 || isDrop30 || isDormant14d || isPriority -> OutletRiskSeverity.WASPADA
            else -> OutletRiskSeverity.AMAN
        }
        val isUrgent = severity != OutletRiskSeverity.AMAN

        val badges = buildList {
            if (isDrop30) add("Drop -${dropPct.roundToInt()}%")
            if (days != null && days >= DORMANT_THRESHOLD_DAYS) {
                add("Lama ${days}h")
            } else if (row.isNotYet) {
                add("Belum Beli")
            }
            if (row.mission.hasPendingMission) {
                val mTags = buildList {
                    if (row.mission.npl.hasGap) add("NPL")
                    if (row.mission.focus.hasGap) add("Fokus")
                    if (row.mission.program.hasGap) add("Program")
                    if (row.mission.mustHave.hasGap) add("MHS")
                    row.mission.customPillars.filter { it.status.hasGap }.take(2).forEach { add(it.badge) }
                }
                if (mTags.isNotEmpty()) add("Misi: ${mTags.take(3).joinToString("/")}")
            }
        }

        val primaryReason = when {
            isDrop30 && days != null && days >= DORMANT_THRESHOLD_DAYS ->
                "Omset turun ${dropPct.roundToInt()}% & belum order ${days} hari"
            isDrop30 ->
                "Omset turun ${dropPct.roundToInt()}% dari acuan ${M245Formatters.compactRp(baselineRp, false)}"
            days != null && days >= DORMANT_THRESHOLD_DAYS ->
                "Sudah ${days} hari belum order sejak ${M245Formatters.fmtDateSlash(row.lastOrderDate)}"
            row.isNotYet ->
                "Belum ada transaksi periode ini"
            negativeGap > 0.0 ->
                "Masih ada gap omset ${M245Formatters.compactRp(negativeGap, false)}"
            else -> "Pantau repeat order & jaga stok"
        }

        return OutletDropRiskAssessment(
            urgencyScore = finalScore,
            severity = severity,
            baselineRp = baselineRp,
            dropPct = dropPct,
            isDrop30 = isDrop30,
            isDormant14d = isDormant14d,
            isUrgent = isUrgent,
            riskBadges = badges,
            primaryReason = primaryReason
        )
    }

    fun computeRadarCounts(
        rows: List<OutletMonitoringRow>,
        followUps: Map<String, OutletFollowUpEntity>
    ): OutletDropRadarCounts {
        var drop30 = 0
        var dormant14d = 0
        var urgent = 0
        var priority = 0
        var totalGap = 0.0
        for (row in rows) {
            val fu = followUps[row.key]
            val risk = assess(row, fu)
            if (risk.isDrop30) drop30++
            if (risk.isDormant14d) dormant14d++
            if (risk.isUrgent) {
                urgent++
                if (row.gapOms < 0.0) totalGap += abs(row.gapOms)
            }
            if (fu?.isPriority == true) priority++
        }
        return OutletDropRadarCounts(
            drop30Count = drop30,
            dormant14dCount = dormant14d,
            urgentTotalCount = urgent,
            priorityCount = priority,
            totalDropRiskGapRp = totalGap
        )
    }

    /**
     * Format instruksi tindak lanjut WA 1-ketuk ke Salesman untuk 1 toko spesifik.
     */
    fun formatSalesmanOutletFollowUpWhatsApp(
        row: OutletMonitoringRow,
        followUp: OutletFollowUpEntity? = null,
        periodLabel: String = ""
    ): String = buildString {
        val risk = assess(row, followUp)
        val smLabel = row.salesman.takeIf { it.isNotBlank() && it != "—" } ?: "Tim Sales"
        appendLine("*INSTRUKSI TINDAK LANJUT OUTLET*")
        appendLine("Kepada: *$smLabel*")
        if (periodLabel.isNotBlank()) {
            appendLine("Periode: $periodLabel")
        }
        appendLine()
        val codePart = if (row.outletNo.isNotBlank() && row.outletNo != "—") " (${row.outletNo})" else ""
        val rayonPart = if (row.rayon.isNotBlank() && row.rayon != "—") " · Rayon ${row.rayon}" else ""
        appendLine("Toko: *${row.name}*$codePart$rayonPart")
        appendLine("Status: *${risk.severity.label}* — ${risk.primaryReason}")
        appendLine()
        appendLine("*RINGKASAN ANGKA*")
        appendLine("• MTD Omset: *${M245Formatters.compactRp(row.capaiOms)}*")
        if (row.tgtOms > 0.0) {
            appendLine("• Target / Acuan: ${M245Formatters.compactRp(row.tgtOms)} · Gap *${M245Formatters.compactRp(row.gapOms)}*")
        }
        appendLine(
            "• Benchmark: 5W ${M245Formatters.compactRp(row.avg5wOms, false)} | 13W ${M245Formatters.compactRp(row.avg13wOms, false)} | LM ${M245Formatters.compactRp(row.avgLmOms, false)}"
        )
        appendLine("• ${M245Formatters.formatOrderRecency(row.lastOrderDate, row.daysSinceLastOrder)}")

        val pendingMissions = buildList<String> {
            if (row.mission.focus.hasGap) add("Produk Fokus (${row.mission.focus.formatInlineValue()})")
            if (row.mission.npl.hasGap) add("NPL (${row.mission.npl.formatInlineValue()})")
            if (row.mission.program.hasGap) add("Program (${row.mission.program.formatInlineValue()})")
            if (row.mission.mustHave.hasGap) add("Must Have SKU (${row.mission.mustHave.formatInlineValue()})")
            row.mission.customPillars.filter { it.status.hasGap }.forEach { p ->
                add("KPI ${p.title} (${p.status.formatInlineValue()})")
            }
        }
        if (pendingMissions.isNotEmpty()) {
            appendLine()
            appendLine("*MISI WAJIB DI TOKO INI*")
            pendingMissions.forEach { appendLine("• $it") }
        }

        val note = followUp?.note?.trim().orEmpty()
        val status = OutletFollowUpStatus.fromCode(followUp?.status)
        if (note.isNotBlank() || status != OutletFollowUpStatus.NONE) {
            appendLine()
            appendLine("*CATATAN SUPERVISOR*")
            if (status != OutletFollowUpStatus.NONE) {
                appendLine("• Status Follow-Up: ${status.label}")
            }
            if (note.isNotBlank()) {
                appendLine("• Catatan: $note")
            }
        }

        appendLine()
        append("Mohon segera dikunjungi & update hasilnya hari ini. Terima kasih.")
    }

    private fun countPendingMissions(mission: OutletMissionSummary): Int {
        var count = 0
        if (mission.focus.hasGap) count++
        if (mission.npl.hasGap) count++
        if (mission.program.hasGap) count++
        if (mission.mustHave.hasGap) count++
        count += mission.customPillars.count { it.status.hasGap }
        return count
    }

    /**
     * Merangkum metrik gabungan untuk sekumpulan outlet yang dipilih pada mode Multi-Select.
     */
    fun summarizeSelectedOutlets(
        rows: List<OutletMonitoringRow>,
        followUps: Map<String, OutletFollowUpEntity> = emptyMap()
    ): SelectedOutletsSummary {
        if (rows.isEmpty()) return SelectedOutletsSummary()
        var oa = 0
        var nonOa = 0
        var capaiOms = 0.0
        var tgtOms = 0.0
        var gapOms = 0.0
        var w5Oms = 0.0
        var w13Oms = 0.0
        var lmOms = 0.0
        var capaiCtn = 0.0
        var pendingMission = 0
        var drop30 = 0
        var dormant14d = 0
        var priority = 0
        val salesmen = LinkedHashSet<String>()

        for (row in rows) {
            if (row.oaFlag == 1) oa++ else nonOa++
            capaiOms += row.capaiOms
            tgtOms += row.tgtOms
            gapOms += row.gapOms
            w5Oms += row.avg5wOms
            w13Oms += row.avg13wOms
            lmOms += row.avgLmOms
            capaiCtn += row.capaiCtn
            if (row.mission.hasPendingMission) pendingMission++
            val fu = followUps[row.key]
            val risk = assess(row, fu)
            if (risk.isDrop30) drop30++
            if (risk.isDormant14d) dormant14d++
            if (fu?.isPriority == true) priority++
            if (row.salesman.isNotBlank() && row.salesman != "—") {
                salesmen.add(row.salesman.trim())
            }
        }

        val achPct = if (tgtOms > 0.0) (capaiOms / tgtOms) * 100.0 else if (capaiOms > 0.0) 100.0 else 0.0
        return SelectedOutletsSummary(
            count = rows.size,
            oaCount = oa,
            nonOaCount = nonOa,
            totalCapaiOms = capaiOms,
            totalTgtOms = tgtOms,
            totalGapOms = gapOms,
            achievementPct = achPct,
            totalAvg5wOms = w5Oms,
            totalAvg13wOms = w13Oms,
            totalAvgLmOms = lmOms,
            totalCapaiCtn = capaiCtn,
            pendingMissionCount = pendingMission,
            drop30Count = drop30,
            dormant14dCount = dormant14d,
            priorityCount = priority,
            salesmen = salesmen.toList()
        )
    }
}

data class SelectedOutletsSummary(
    val count: Int = 0,
    val oaCount: Int = 0,
    val nonOaCount: Int = 0,
    val totalCapaiOms: Double = 0.0,
    val totalTgtOms: Double = 0.0,
    val totalGapOms: Double = 0.0,
    val achievementPct: Double = 0.0,
    val totalAvg5wOms: Double = 0.0,
    val totalAvg13wOms: Double = 0.0,
    val totalAvgLmOms: Double = 0.0,
    val totalCapaiCtn: Double = 0.0,
    val pendingMissionCount: Int = 0,
    val drop30Count: Int = 0,
    val dormant14dCount: Int = 0,
    val priorityCount: Int = 0,
    val salesmen: List<String> = emptyList()
)
