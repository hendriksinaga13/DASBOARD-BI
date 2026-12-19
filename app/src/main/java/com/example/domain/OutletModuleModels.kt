package com.example.domain

import com.example.data.local.OutletFollowUpEntity
import com.example.data.local.TransactionEntity

enum class OutletViewMode(val label: String) {
    CARD("Kartu"),
    TABLE("Tabel 5W/13W")
}

enum class OutletSortBy(val label: String) {
    URGENCY_DESC("Paling Mendesak"),
    OMSET_DESC("Omset Tertinggi"),
    GAP_WORST("Gap Terbesar"),
    TARGET_DESC("Target Tertinggi"),
    LAST_ORDER_OLDEST("Terlama Order"),
    NAME_ASC("Nama A–Z")
}

enum class OutletHealthStatus(val label: String) {
    TERCAPAI("Tercapai"),
    TIME_GONE("Time Gone"),
    DI_BAWAH_TARGET("Di Bawah Target"),
    BELUM_BELI("Belum Beli")
}

enum class OutletHealthFilter(val label: String) {
    ALL("Semua Status"),
    DROP_30("Drop ≥30%"),
    LAMA_14H("Lama ≥14h"),
    TERCAPAI("Tercapai"),
    TIME_GONE("Time Gone"),
    DI_BAWAH_TARGET("Di Bawah Target"),
    PRIORITAS("Prioritas")
}

enum class OutletFollowUpStatus(val code: String, val label: String) {
    NONE("NONE", "Normal"),
    PRIORITAS("PRIORITAS", "Prioritas"),
    DIKUNJUNGI("DIKUNJUNGI", "Dikunjungi"),
    JANJI_ORDER("JANJI_ORDER", "Janji Order"),
    SELESAI("SELESAI", "Selesai");

    companion object {
        fun fromCode(code: String?): OutletFollowUpStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NONE
    }
}

data class OutletTopSku(
    val pcode: String,
    val product: String,
    val subbrand: String,
    val qtyCarton: Double,
    val omset: Double,
    val sharePct: Double
)

data class OutletProfileDetail(
    val key: String,
    val outletNo: String,
    val name: String,
    val salesman: String,
    val rayon: String,
    val kabupaten: String,
    val kecamatan: String,
    val channel: String,
    val tipe: String,
    val kreditLimit: Double,
    val monitoring: OutletMonitoringRow?,
    val lifetimeOmset: Double,
    val lifetimeCarton: Double,
    val lifetimeInvoices: Int,
    val lifetimeReturn: Double,
    val lastOrderDate: String,
    val monthlyTrend: List<TrendPoint>,
    val topSkus: List<OutletTopSku>,
    val recentTransactions: List<TransactionEntity>
)

object OutletFollowUpShareFormatter {

    fun formatListForWhatsApp(
        tabLabel: String,
        rows: List<OutletMonitoringRow>,
        followUps: Map<String, OutletFollowUpEntity>,
        periodSummary: String,
        maxPerSalesman: Int = 12
    ): String {
        val sb = StringBuilder()
        val totalTgt = rows.sumOf { it.tgtOms }
        val totalCapai = rows.sumOf { it.capaiOms }
        val totalGap = rows.sumOf { it.gapOms }
        val priorityCount = rows.count { followUps[it.key]?.isPriority == true }

        sb.appendLine("*M245 · DAFTAR FOLLOW-UP OUTLET ($tabLabel)*")
        if (periodSummary.isNotBlank()) {
            sb.appendLine("Periode: $periodSummary")
        }
        sb.appendLine("Total Toko: ${M245Formatters.fmtInt(rows.size)} toko" +
            if (priorityCount > 0) " · Prioritas: $priorityCount" else "")
        if (totalTgt > 0.0 || totalCapai > 0.0) {
            sb.appendLine(
                "Target: ${M245Formatters.compactRp(totalTgt)} · Capai: ${M245Formatters.compactRp(totalCapai)} · Gap: ${if (totalGap >= 0) "+" else ""}${M245Formatters.compactRp(totalGap)}"
            )
        }
        sb.appendLine("────────────────────")

        val grouped = rows.groupBy { it.salesman.ifBlank { "Tanpa Salesman" } }
            .entries
            .sortedByDescending { (_, list) -> list.sumOf { kotlin.math.abs(it.gapOms).coerceAtLeast(it.tgtOms) } }

        for ((salesman, items) in grouped) {
            val smGap = items.sumOf { it.gapOms }
            sb.appendLine()
            sb.appendLine("*$salesman* (${items.size} toko · Gap ${if (smGap >= 0) "+" else ""}${M245Formatters.compactRp(smGap)})")
            val prioritized = items.sortedWith(
                compareByDescending<OutletMonitoringRow> { followUps[it.key]?.isPriority == true }
                    .thenBy { it.gapOms }
                    .thenByDescending { it.tgtOms }
            )
            prioritized.take(maxPerSalesman).forEachIndexed { idx, row ->
                val f = followUps[row.key]
                val star = if (f?.isPriority == true) " [PRIORITAS]" else ""
                val noTag = if (row.outletNo.isNotBlank()) "#${row.outletNo} " else ""
                val lastTag = if (row.lastOrderDate.isNotBlank()) {
                    " · Last ${M245Formatters.fmtDateId(row.lastOrderDate)}"
                } else {
                    ""
                }
                val oaTag = if (row.oaFlag == 1) "OA" else "NON OA"
                val gapTxt = M245Formatters.compactFieldAmount(row.gapOms, uppercaseSuffix = true, showPlus = true)
                val w5Txt = M245Formatters.compactFieldAmount(row.avg5wOms, uppercaseSuffix = true)
                val w13Txt = M245Formatters.compactFieldAmount(row.avg13wOms, uppercaseSuffix = true)
                val lmTxt = M245Formatters.compactFieldAmount(row.avgLmOms, uppercaseSuffix = true)
                val mtdTxt = M245Formatters.compactFieldAmount(row.capaiOms, uppercaseSuffix = true)
                sb.appendLine("${idx + 1}. *$noTag${row.name}*$star" + (if (row.tipe.isNotBlank() && row.tipe != "—") " [${row.tipe}]" else "") + " [$oaTag] GAP: $gapTxt")
                sb.appendLine("   AVG 5W: $w5Txt | 13W: $w13Txt | LM: $lmTxt | MTD: $mtdTxt$lastTag")
                if (row.mission.hasAnyApplicable) {
                    val m = row.mission
                    val activePillars = buildList {
                        if (m.focus.isApplicable) add("PRODUK FOKUS" to m.focus)
                        if (m.npl.isApplicable) add("NPL" to m.npl)
                        if (m.program.isApplicable) add("PROGRAM BERJALAN" to m.program)
                        if (m.mustHave.isApplicable) add("MUST HAVE SKU" to m.mustHave)
                    }
                    activePillars.forEachIndexed { pIdx, (pTitle, pStatus) ->
                        sb.appendLine("   ${pIdx + 1}. ${pStatus.formatLabeled(pTitle)}")
                    }
                    val insight = m.actionInsight.ifBlank {
                        OutletMissionEngine.synthesizeInsight(m, row.gapOms).first
                    }
                    if (insight.isNotBlank()) {
                        sb.appendLine("   💡 Insight: $insight")
                    }
                }
                if (f != null) {
                    val fStatus = OutletFollowUpStatus.fromCode(f.status)
                    val noteLine = buildString {
                        if (fStatus != OutletFollowUpStatus.NONE) append("[${fStatus.label}] ")
                        if (f.note.isNotBlank()) append(f.note.trim().take(70))
                        if (f.nextVisitDate.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append("Kunjungi: ${M245Formatters.fmtDateId(f.nextVisitDate)}")
                        }
                    }
                    if (noteLine.isNotBlank()) {
                        sb.appendLine("   Catatan: $noteLine")
                    }
                }
            }
            if (items.size > maxPerSalesman) {
                sb.appendLine("   … dan ${items.size - maxPerSalesman} toko lainnya")
            }
        }

        sb.appendLine()
        sb.append("Dikirim dari M245 Sales Intelligence")
        return sb.toString()
    }

    fun formatSingleOutletForWhatsApp(
        profile: OutletProfileDetail,
        followUp: OutletFollowUpEntity?
    ): String {
        val sb = StringBuilder()
        val m = profile.monitoring
        val noTag = if (profile.outletNo.isNotBlank()) " (#${profile.outletNo})" else ""
        sb.appendLine("*M245 · FOLLOW-UP OUTLET*")
        sb.appendLine("*${profile.name}*$noTag")
        sb.appendLine("Salesman: ${profile.salesman} · Rayon: ${profile.rayon}")
        if (profile.kabupaten != "—" || profile.tipe != "—") {
            sb.appendLine("Wilayah: ${profile.kabupaten} · Tipe: ${profile.tipe}")
        }
        if (profile.lastOrderDate.isNotBlank()) {
            sb.appendLine("Transaksi Terakhir: ${M245Formatters.fmtDateId(profile.lastOrderDate)}")
        }
        if (m != null) {
            sb.appendLine("────────────────────")
            val oaTag = if (m.oaFlag == 1) "OA" else "NON OA"
            val gapTxt = M245Formatters.compactFieldAmount(m.gapOms, uppercaseSuffix = true, showPlus = true)
            sb.appendLine("Status: $oaTag (${m.healthStatus.label}) · GAP: $gapTxt")
            sb.appendLine("Target Bln: ${M245Formatters.compactRp(m.tgtOms)} (${M245Formatters.fmtKtn(m.tgtCtn)})")
            if (m.elapsedHk in 1 until m.targetHk && m.pacingTgtOms > 0.0) {
                sb.appendLine("Target Time Gone (HK ${m.elapsedHk}/${m.targetHk}): ${M245Formatters.compactRp(m.pacingTgtOms)}")
            }
            sb.appendLine(
                "AVG 5W: ${M245Formatters.compactFieldAmount(m.avg5wOms, true)} | " +
                    "13W: ${M245Formatters.compactFieldAmount(m.avg13wOms, true)} | " +
                    "LM: ${M245Formatters.compactFieldAmount(m.avgLmOms, true)} | " +
                    "MTD: ${M245Formatters.compactFieldAmount(m.capaiOms, true)}"
            )
            if (m.mission.hasAnyApplicable) {
                sb.appendLine("────────────────────")
                sb.appendLine("Kartu Misi Toko (Tipe ${profile.tipe}):")
                val activePillars = buildList {
                    if (m.mission.focus.isApplicable) add("PRODUK FOKUS" to m.mission.focus)
                    if (m.mission.npl.isApplicable) add("NPL" to m.mission.npl)
                    if (m.mission.program.isApplicable) add("PROGRAM BERJALAN" to m.mission.program)
                    if (m.mission.mustHave.isApplicable) add("MUST HAVE SKU" to m.mission.mustHave)
                    m.mission.customPillars.forEach { custom ->
                        if (custom.status.isApplicable) add(custom.title.uppercase() to custom.status)
                    }
                }
                activePillars.forEachIndexed { pIdx, (pTitle, pStatus) ->
                    sb.appendLine("${pIdx + 1}. ${pStatus.formatLabeled(pTitle)}")
                }
                val insight = m.mission.actionInsight.ifBlank {
                    OutletMissionEngine.synthesizeInsight(m.mission, m.gapOms).first
                }
                if (insight.isNotBlank()) {
                    sb.appendLine("💡 Insight: $insight")
                }
            }
        }
        if (profile.topSkus.isNotEmpty()) {
            sb.appendLine("────────────────────")
            sb.appendLine("SKU Utama Toko:")
            profile.topSkus.take(3).forEachIndexed { i, sku ->
                sb.appendLine("${i + 1}. ${sku.product} (${M245Formatters.fmtKtn(sku.qtyCarton)} · ${M245Formatters.compactRp(sku.omset)})")
            }
        }
        if (followUp != null) {
            val st = OutletFollowUpStatus.fromCode(followUp.status)
            if (followUp.isPriority || st != OutletFollowUpStatus.NONE || followUp.note.isNotBlank() || followUp.nextVisitDate.isNotBlank()) {
                sb.appendLine("────────────────────")
                sb.appendLine("Tindak Lanjut: ${if (followUp.isPriority) "PRIORITAS · " else ""}${st.label}")
                if (followUp.note.isNotBlank()) sb.appendLine("Catatan: ${followUp.note.trim()}")
                if (followUp.nextVisitDate.isNotBlank()) {
                    sb.appendLine("Jadwal Kunjungan: ${M245Formatters.fmtDateId(followUp.nextVisitDate)}")
                }
            }
        }
        return sb.toString().trim()
    }
}
