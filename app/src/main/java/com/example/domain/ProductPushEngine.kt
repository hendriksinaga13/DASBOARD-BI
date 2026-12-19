package com.example.domain

import java.util.Locale
import kotlin.math.roundToLong

data class SelectedSkusSummary(
    val count: Int = 0,
    val totalOmset: Double = 0.0,
    val totalCarton: Double = 0.0,
    val totalSharePct: Double = 0.0,
    val totalAvg5wOmset: Double = 0.0,
    val totalAvgLmOmset: Double = 0.0,
    val avgPenetrationPct: Double = 0.0,
    val avgReturnPct: Double = 0.0,
    val paretoACount: Int = 0,
    val fallingCount: Int = 0,
    val highReturnCount: Int = 0,
    val programCount: Int = 0,
    val divisions: List<String> = emptyList(),
    val rankedRows: List<ProductContributionRow> = emptyList()
)

object ProductPushEngine {

    val PUSH_FOCUS_PRESETS: List<String> = listOf(
        "Dorong Distribusi / Buka OA",
        "Pulihkan SKU Turun",
        "Kawal Produk Fokus & NPL",
        "Tekan Retur & Cek ED",
        "Naikkan Drop Size Karton"
    )

    fun skuKeyOf(row: ProductContributionRow): String {
        val code = row.pcode.trim()
        val name = row.product.trim()
        return if (code.isNotEmpty()) "$code|$name" else name
    }

    fun summarizeSelectedSkus(rows: List<ProductContributionRow>): SelectedSkusSummary {
        if (rows.isEmpty()) return SelectedSkusSummary()

        var totalOmset = 0.0
        var totalCarton = 0.0
        var totalShare = 0.0
        var total5w = 0.0
        var totalLm = 0.0
        var sumPenetration = 0.0
        var totalGross = 0.0
        var totalReturn = 0.0
        var paretoA = 0
        var falling = 0
        var highRet = 0
        var program = 0
        val divisions = LinkedHashSet<String>()

        for (r in rows) {
            totalOmset += r.omset
            totalCarton += r.qtyCarton
            totalShare += r.sharePct
            total5w += r.avg5wOmset
            totalLm += r.avgLmOmset
            sumPenetration += r.penetrationPct
            totalGross += r.grossOmset
            totalReturn += r.returnAmount
            if (r.paretoClass == ParetoClass.A) paretoA++
            if (r.trendStatus == ProductTrendStatus.TURUN) falling++
            if (r.returnStatus == ProductReturnStatus.KRITIS) highRet++
            if (r.programTags.isNotEmpty()) program++
            if (r.divisi.isNotBlank() && r.divisi != "—") divisions.add(r.divisi.trim())
        }

        val count = rows.size
        val avgReturn = if (totalGross > 0.0) (totalReturn / totalGross) * 100.0
        else rows.sumOf { it.returnPct } / count
        val ranked = rows.sortedByDescending { it.omset }

        return SelectedSkusSummary(
            count = count,
            totalOmset = totalOmset,
            totalCarton = totalCarton,
            totalSharePct = totalShare,
            totalAvg5wOmset = total5w,
            totalAvgLmOmset = totalLm,
            avgPenetrationPct = sumPenetration / count,
            avgReturnPct = avgReturn,
            paretoACount = paretoA,
            fallingCount = falling,
            highReturnCount = highRet,
            programCount = program,
            divisions = divisions.toList(),
            rankedRows = ranked
        )
    }

    /**
     * Pesan WhatsApp dorongan jualan 1 ketuk untuk 1 SKU lengkap dengan penetrasi,
     * tren 5W, retur, dan daftar target toko yang belum beli.
     */
    fun formatSingleSkuPushWhatsApp(
        row: ProductContributionRow,
        periodLabel: String,
        unboughtOutlets: List<SkuOutletUnboughtRow> = emptyList()
    ): String {
        val basisLabel = if (row.usesDmpBasis) "DMP" else "OA Aktif"
        val basisCount = if (row.usesDmpBasis) row.dmpBaseCount else row.activeOaBaseCount
        val sb = StringBuilder()
        sb.appendLine("*DORONGAN JUALAN SKU · M245*")
        if (periodLabel.isNotBlank()) {
            sb.appendLine("Periode: $periodLabel")
        }
        val codeSuffix = if (row.pcode.isNotBlank()) " (${row.pcode})" else ""
        sb.appendLine("SKU: *${row.product}*$codeSuffix")
        val meta = listOf(row.divisi, row.subbrand, row.kemasan)
            .filter { it.isNotBlank() && it != "—" }
            .joinToString(" · ")
        if (meta.isNotBlank()) {
            sb.appendLine("Kategori: $meta")
        }
        if (row.programTags.isNotEmpty()) {
            sb.appendLine("Program: *${row.programTags.joinToString(", ") { it.label }}*")
        }
        sb.appendLine()

        sb.appendLine("*STATUS PERFORMA SKU*")
        sb.appendLine("• Omset: *${M245Formatters.compactRp(row.omset)}* · Qty: *${M245Formatters.fmtKtn(row.qtyCarton)}* (${row.paretoClass.label})")
        sb.appendLine("• Penetrasi $basisLabel: *${M245Formatters.pct(row.penetrationPct)}* (${row.oaCount}/$basisCount toko) · Drop ${M245Formatters.fmtDec1(row.dropSizeCarton)} Ktn/OA")
        row.delta5wPct?.let { d5 ->
            val sign = if (d5 >= 0.0) "+" else ""
            sb.appendLine("• Tren vs 5W: *${row.trendStatus.label}* ($sign${M245Formatters.fmtDec1(d5)}%)")
        }
        if (row.returnPct > 0.0) {
            sb.appendLine("• Rasio Retur: ${M245Formatters.pct(row.returnPct)} (${row.returnStatus.label})")
        }

        sb.appendLine()
        sb.appendLine("*ARAHAN EKSEKUSI TIM SALES*")
        val actions = buildList {
            if (row.penetrationPct < 50.0) {
                add("Perluas distribusi & tawarkan SKU ini ke toko yang belum order bulan ini.")
            }
            if (row.trendStatus == ProductTrendStatus.TURUN) {
                add("Kejar ulang repeat order di toko langganan karena tren sedang turun vs 5W.")
            }
            if (row.returnStatus != ProductReturnStatus.NORMAL) {
                add("Cek rotasi display & tanggal ED di toko untuk menekan retur (${M245Formatters.pct(row.returnPct)}).")
            }
            if (row.programTags.isNotEmpty()) {
                add("Wajib kawal pencapaian program ${row.programTags.joinToString("/") { it.label }}.")
            }
            if (isEmpty()) {
                add("Jaga ketersediaan stok display & tingkatkan drop size per faktur.")
            }
        }
        actions.forEachIndexed { idx, act ->
            sb.appendLine("${idx + 1}. $act")
        }

        if (unboughtOutlets.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("*CONTOH TARGET TOKO BELUM BELI (${unboughtOutlets.size} toko)*")
            unboughtOutlets.take(5).forEachIndexed { idx, outlet ->
                sb.appendLine("${idx + 1}. ${outlet.outletName} (${outlet.salesman} · Rayon ${outlet.rayon})")
            }
        }

        sb.appendLine()
        sb.appendLine("Mohon tim salesman fokus dorong SKU ini di kunjungan hari ini. Terima kasih!")
        return sb.toString().trim()
    }

    /**
     * Pesan WhatsApp paket dorongan jualan untuk beberapa SKU terpilih (Multi-Select).
     */
    fun formatSelectedSkusPushWhatsApp(
        rows: List<ProductContributionRow>,
        periodLabel: String
    ): String {
        val summary = summarizeSelectedSkus(rows)
        val sb = StringBuilder()
        sb.appendLine("*PAKET DORONGAN ${summary.count} SKU PRIORITAS · M245*")
        if (periodLabel.isNotBlank()) {
            sb.appendLine("Periode: $periodLabel")
        }
        sb.appendLine(
            "Total Omset: *${M245Formatters.compactRp(summary.totalOmset)}* · Qty: *${M245Formatters.fmtKtn(summary.totalCarton)}* · Share ${M245Formatters.pct(summary.totalSharePct)}"
        )
        sb.appendLine(
            "Rata-rata Penetrasi: ${M245Formatters.pct(summary.avgPenetrationPct)} · Retur: ${M245Formatters.pct(summary.avgReturnPct)}"
        )
        sb.appendLine()
        sb.appendLine("*DAFTAR SKU FOKUS DORONGAN*")
        summary.rankedRows.forEachIndexed { idx, r ->
            val tags = buildList {
                add(r.paretoClass.label)
                if (r.trendStatus == ProductTrendStatus.TURUN) add("Turun")
                if (r.returnStatus == ProductReturnStatus.KRITIS) add("Retur ${M245Formatters.pct(r.returnPct)}")
                r.programTags.forEach { add(it.label) }
            }.joinToString(" · ")
            sb.appendLine("${idx + 1}. *${r.product}* [$tags]")
            sb.appendLine(
                "   Omset ${M245Formatters.compactRp(r.omset)} · ${M245Formatters.fmtKtn(r.qtyCarton)} · Penetrasi ${M245Formatters.pct(r.penetrationPct)} (${r.oaCount} OA)"
            )
        }
        sb.appendLine()
        sb.appendLine("Mohon seluruh salesman wajib menawarkan daftar SKU di atas pada setiap kunjungan toko hari ini!")
        return sb.toString().trim()
    }

    fun buildSelectedSkusCsv(
        rows: List<ProductContributionRow>
    ): Pair<List<String>, List<List<String>>> {
        val headers = listOf(
            "PCode", "NamaProduk", "Divisi", "Subbrand", "Kemasan",
            "Pareto", "Tren5W", "Delta5WPct", "OmsetNetto", "SharePct",
            "QtyKarton", "OA", "PenetrasiPct", "DropSizeKtn",
            "ReturPct", "StatusRetur", "Program", "Avg5W_Oms", "Avg13W_Oms", "AvgLM_Oms"
        )
        val csvRows = rows.map { r ->
            listOf(
                r.pcode,
                r.product,
                r.divisi,
                r.subbrand,
                r.kemasan,
                r.paretoClass.code,
                r.trendStatus.label,
                r.delta5wPct?.let { String.format(Locale.US, "%.2f", it) } ?: "",
                r.omset.roundToLong().toString(),
                String.format(Locale.US, "%.2f", r.sharePct),
                String.format(Locale.US, "%.2f", r.qtyCarton),
                r.oaCount.toString(),
                String.format(Locale.US, "%.2f", r.penetrationPct),
                String.format(Locale.US, "%.2f", r.dropSizeCarton),
                String.format(Locale.US, "%.2f", r.returnPct),
                r.returnStatus.label,
                r.programTags.joinToString("/") { it.label },
                r.avg5wOmset.roundToLong().toString(),
                r.avg13wOmset.roundToLong().toString(),
                r.avgLmOmset.roundToLong().toString()
            )
        }
        return headers to csvRows
    }
}
