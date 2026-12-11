package com.example.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Native offline renderer untuk Laporan Salesman (Tabel + Rincian)
 * ke format dokumen A4 PDF multi-halaman dan gambar PNG HD 1080px.
 */
object SalesmanReportRenderers {

    private val COLOR_PRIMARY = Color.rgb(31, 78, 70)        // Deep Forest Slate
    private val COLOR_PRIMARY_SOFT = Color.rgb(236, 245, 241)
    private val COLOR_BG_LIGHT = Color.rgb(246, 244, 239)    // Warm Linen
    private val COLOR_CARD = Color.rgb(255, 253, 249)        // Warm Ivory
    private val COLOR_BORDER = Color.rgb(230, 225, 214)      // Hairline
    private val COLOR_ZEBRA = Color.rgb(250, 248, 243)       // Soft Oat Zebra
    private val COLOR_HIGHLIGHT = Color.rgb(232, 244, 239)   // Active Salesman Row Highlight
    private val COLOR_INK = Color.rgb(28, 35, 33)            // Deep Pine Charcoal
    private val COLOR_SUB = Color.rgb(85, 97, 93)
    private val COLOR_MUTED = Color.rgb(110, 122, 117)
    private val COLOR_POS = Color.rgb(27, 122, 90)           // Sage Emerald
    private val COLOR_NEG = Color.rgb(184, 59, 59)           // Warm Brick Red
    private val COLOR_NOTE_BG = Color.rgb(253, 242, 226)     // Warm Amber Tint
    private val COLOR_NOTE_BORDER = Color.rgb(184, 107, 29)
    private val COLOR_BANNER_SUB = Color.rgb(215, 236, 229)

    private data class TableColumnSpec(
        val header: String,
        val weight: Float,
        val alignRight: Boolean = false
    )

    fun renderPdfFile(
        outputDir: File,
        fileName: String,
        payload: SalesmanReportPayload,
        config: SalesmanReportConfig
    ): File {
        outputDir.mkdirs()
        val outFile = File(outputDir, fileName)
        val doc = PdfDocument()

        val pageWidth = 595
        val pageHeight = 842
        val margin = 28f
        val contentWidth = pageWidth - margin * 2f
        val footerTop = pageHeight - 28f

        var pageNumber = 1
        var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = currentPage.canvas
        var y = margin

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
            color = COLOR_BORDER
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subBannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BANNER_SUB
            textSize = 9f
            typeface = Typeface.SANS_SERIF
        }
        val secHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tblHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 8.2f
            typeface = Typeface.SANS_SERIF
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 8.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 7.8f
            typeface = Typeface.SANS_SERIF
        }
        val monoKpiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val monoCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 7.9f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        fun drawPageFooter(c: Canvas, pNum: Int) {
            strokePaint.color = COLOR_BORDER
            c.drawLine(margin, footerTop - 6f, pageWidth - margin, footerTop - 6f, strokePaint)
            c.drawText(
                "M245 Sales Intelligence · Laporan Salesman (${payload.displaySubject})",
                margin,
                footerTop + 7f,
                mutedPaint
            )
            val rightText = "Halaman $pNum"
            val w = mutedPaint.measureText(rightText)
            c.drawText(rightText, pageWidth - margin - w, footerTop + 7f, mutedPaint)
        }

        fun startNextPage(continuationLabel: String? = null) {
            drawPageFooter(canvas, pageNumber)
            doc.finishPage(currentPage)
            pageNumber++
            currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = currentPage.canvas
            y = margin
            fillPaint.color = COLOR_BG_LIGHT
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 20f), 4f, 4f, fillPaint)
            val headerTxt = buildString {
                append(payload.title)
                if (!continuationLabel.isNullOrBlank()) {
                    append(" · ").append(continuationLabel)
                }
            }
            canvas.drawText(ellipsize(headerTxt, mutedPaint, contentWidth - 16f), margin + 8f, y + 13f, mutedPaint)
            y += 28f
        }

        fun ensureSpace(neededHeight: Float, continuationLabel: String? = null): Boolean {
            if (y + neededHeight > footerTop - 12f) {
                startNextPage(continuationLabel)
                return true
            }
            return false
        }

        fun drawSectionHeader(title: String, countBadge: String? = null) {
            ensureSpace(28f)
            fillPaint.color = COLOR_PRIMARY
            canvas.drawRect(margin, y, margin + 3.5f, y + 13f, fillPaint)
            canvas.drawText(title, margin + 9f, y + 10.5f, secHeaderPaint)
            if (!countBadge.isNullOrBlank()) {
                val bw = mutedPaint.measureText(countBadge) + 12f
                val bx = pageWidth - margin - bw
                fillPaint.color = COLOR_PRIMARY_SOFT
                canvas.drawRoundRect(RectF(bx, y - 1f, pageWidth - margin, y + 13f), 6f, 6f, fillPaint)
                val badgePaint = Paint(mutedPaint).apply { color = COLOR_PRIMARY }
                canvas.drawText(countBadge, bx + 6f, y + 9f, badgePaint)
            }
            y += 19f
        }

        fun drawTable(
            sectionTitle: String,
            columns: List<TableColumnSpec>,
            rows: List<List<String>>,
            highlightRowIndex: Int = -1,
            maxRows: Int = 60,
            overflowHint: String? = null
        ) {
            if (rows.isEmpty()) return
            val totalWeight = columns.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
            val colWidths = columns.map { contentWidth * (it.weight / totalWeight) }
            val headerH = 20f
            val rowH = 17.5f

            fun drawHeaderRow() {
                fillPaint.color = COLOR_PRIMARY
                canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + headerH), 4f, 4f, fillPaint)
                var x = margin
                columns.forEachIndexed { i, col ->
                    val w = colWidths[i]
                    val txt = ellipsize(col.header, tblHeaderPaint, w - 8f)
                    val tx = if (col.alignRight) x + w - 4f - tblHeaderPaint.measureText(txt) else x + 4f
                    canvas.drawText(txt, tx, y + 13f, tblHeaderPaint)
                    x += w
                }
                y += headerH
            }

            ensureSpace(headerH + rowH * 2f, sectionTitle)
            drawHeaderRow()

            val visibleRows = rows.take(maxRows)
            visibleRows.forEachIndexed { rIdx, row ->
                if (ensureSpace(rowH + 4f, sectionTitle)) {
                    drawHeaderRow()
                }
                val isHighlight = rIdx == highlightRowIndex
                fillPaint.color = when {
                    isHighlight -> COLOR_HIGHLIGHT
                    rIdx % 2 == 1 -> COLOR_ZEBRA
                    else -> COLOR_CARD
                }
                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, fillPaint)
                strokePaint.color = COLOR_BORDER
                canvas.drawLine(margin, y + rowH, pageWidth - margin, y + rowH, strokePaint)

                var x = margin
                columns.forEachIndexed { cIdx, col ->
                    val w = colWidths[cIdx]
                    val raw = row.getOrElse(cIdx) { "" }
                    val paint = when {
                        col.alignRight -> monoCellPaint
                        isHighlight || cIdx == 0 -> bodyBoldPaint
                        else -> bodyPaint
                    }
                    val txt = ellipsize(raw, paint, w - 8f)
                    val tx = if (col.alignRight) x + w - 4f - paint.measureText(txt) else x + 4f
                    canvas.drawText(txt, tx, y + 12f, paint)
                    x += w
                }
                y += rowH
            }

            if (rows.size > maxRows) {
                ensureSpace(16f)
                val note = overflowHint ?: "…dan ${rows.size - maxRows} baris lainnya tersedia lengkap pada ekspor CSV."
                canvas.drawText(note, margin + 4f, y + 11f, mutedPaint)
                y += 16f
            }
            y += 10f
        }

        // 1. Header Banner
        val bannerH = 80f
        fillPaint.color = COLOR_PRIMARY
        canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + bannerH), 10f, 10f, fillPaint)
        canvas.drawText(
            ellipsize(payload.title, titlePaint, contentWidth - 24f),
            margin + 14f,
            y + 24f,
            titlePaint
        )
        canvas.drawText(
            ellipsize(
                "Salesman: ${payload.displaySubject}  ·  Rayon: ${payload.rayonLabel}  ·  Tim: ${payload.salesTeamLabel}",
                subBannerPaint,
                contentWidth - 24f
            ),
            margin + 14f,
            y + 42f,
            subBannerPaint
        )
        canvas.drawText(
            ellipsize(
                "Filter: ${payload.periodFilterSummary}",
                subBannerPaint,
                contentWidth - 24f
            ),
            margin + 14f,
            y + 56f,
            subBannerPaint
        )
        canvas.drawText(
            ellipsize(
                "Dicetak: ${payload.generatedAtLabel}  ·  ${payload.hkSummary}",
                subBannerPaint,
                contentWidth - 24f
            ),
            margin + 14f,
            y + 69f,
            subBannerPaint
        )
        y += bannerH + 14f

        // Supervisor Note box right at top if present (high visibility for salesman)
        if (payload.supervisorNote.isNotBlank()) {
            val noteLines = wrapText(payload.supervisorNote, bodyPaint, contentWidth - 24f).take(6)
            val boxH = 26f + noteLines.size * 12.5f
            ensureSpace(boxH + 8f)
            fillPaint.color = COLOR_NOTE_BG
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + boxH), 8f, 8f, fillPaint)
            strokePaint.color = COLOR_NOTE_BORDER
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + boxH), 8f, 8f, strokePaint)
            val noteTitlePaint = Paint(bodyBoldPaint).apply { color = COLOR_NOTE_BORDER; textSize = 9f }
            canvas.drawText("ARAHAN & CATATAN SUPERVISOR", margin + 12f, y + 15f, noteTitlePaint)
            var ny = y + 29f
            noteLines.forEach { line ->
                canvas.drawText(line, margin + 12f, ny, bodyPaint)
                ny += 12.5f
            }
            y += boxH + 12f
        }

        // Section 1: KPI Summary Grid (3 columns x 2 rows)
        if (SalesmanReportSection.KPI_SUMMARY in config.selectedSections && payload.kpiItems.isNotEmpty()) {
            drawSectionHeader("1. RINGKASAN KPI & PRODUKTIVITAS", "${payload.kpiItems.size} Metrik")
            val cols = 3
            val gap = 8f
            val cardW = (contentWidth - gap * (cols - 1)) / cols
            val cardH = 48f
            val rowCount = ceil(payload.kpiItems.size / cols.toDouble()).toInt()
            ensureSpace(rowCount * (cardH + gap) + 6f)

            payload.kpiItems.forEachIndexed { idx, item ->
                val r = idx / cols
                val c = idx % cols
                val cx = margin + c * (cardW + gap)
                val cy = y + r * (cardH + gap)
                fillPaint.color = COLOR_CARD
                canvas.drawRoundRect(RectF(cx, cy, cx + cardW, cy + cardH), 6f, 6f, fillPaint)
                strokePaint.color = COLOR_BORDER
                canvas.drawRoundRect(RectF(cx, cy, cx + cardW, cy + cardH), 6f, 6f, strokePaint)
                canvas.drawText(ellipsize(item.label, mutedPaint, cardW - 14f), cx + 8f, cy + 14f, mutedPaint)
                canvas.drawText(ellipsize(item.value, monoKpiPaint, cardW - 14f), cx + 8f, cy + 30f, monoKpiPaint)
                canvas.drawText(ellipsize(item.sub, mutedPaint, cardW - 14f), cx + 8f, cy + 42f, mutedPaint)
            }
            y += rowCount * (cardH + gap) + 8f
        }

        // Section 2: Target, Insentif & Benchmark 5W/13W/LM
        if (SalesmanReportSection.TARGET_BENCHMARK in config.selectedSections) {
            val t = payload.targetSummary
            drawSectionHeader("2. TARGET KOMERSIAL, INSENTIF & BENCHMARK 5W/13W/LM")
            val boxH = 62f
            ensureSpace(boxH + 10f)
            fillPaint.color = COLOR_BG_LIGHT
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + boxH), 7f, 7f, fillPaint)
            strokePaint.color = COLOR_BORDER
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + boxH), 7f, 7f, strokePaint)

            val colW = contentWidth / 4f
            val metrics = listOf(
                Triple(
                    "Target Omset",
                    if (t.hasTarget) M245Formatters.compactRp(t.targetOmset) else "Belum Diatur",
                    if (t.hasTarget) "Capai ${M245Formatters.pct(t.achievementPct)}" else "DMP ${t.dmpCount} toko"
                ),
                Triple(
                    if (t.hasTarget) "Gap Target" else "Peringkat Tim",
                    if (t.hasTarget) {
                        val sign = if (t.gapOmset >= 0) "+" else ""
                        "$sign${M245Formatters.compactRp(t.gapOmset)}"
                    } else if (t.rankInTeam > 0) "#${t.rankInTeam} / ${t.totalTeamCount}" else "${t.totalTeamCount} Sales",
                    if (t.estimatedIncentiveRp > 0) "Insentif ${M245Formatters.compactRp(t.estimatedIncentiveRp)}" else "Share ${M245Formatters.pct(t.contributionPct)}"
                ),
                Triple(
                    "Benchmark 5W",
                    M245Formatters.compactRp(t.avg5wOmset),
                    t.delta5wPct?.let { d -> "vs 5W ${if (d >= 0) "+" else ""}${M245Formatters.pct(d)}" } ?: "Rata-rata 5 minggu"
                ),
                Triple(
                    "Benchmark 13W / LM",
                    M245Formatters.compactRp(t.avg13wOmset),
                    "LM ${M245Formatters.compactRp(t.avgLmOmset)}"
                )
            )
            metrics.forEachIndexed { idx, (lbl, valTxt, subTxt) ->
                val x = margin + idx * colW + 10f
                if (idx > 0) {
                    strokePaint.color = COLOR_BORDER
                    canvas.drawLine(margin + idx * colW, y + 10f, margin + idx * colW, y + boxH - 10f, strokePaint)
                }
                canvas.drawText(ellipsize(lbl, mutedPaint, colW - 14f), x, y + 18f, mutedPaint)
                val valPaint = Paint(monoKpiPaint).apply {
                    textSize = 10.5f
                    color = when {
                        idx == 1 && t.hasTarget && t.gapOmset < 0 -> COLOR_NEG
                        idx == 1 && t.hasTarget && t.gapOmset >= 0 -> COLOR_POS
                        else -> COLOR_INK
                    }
                }
                canvas.drawText(ellipsize(valTxt, valPaint, colW - 14f), x, y + 36f, valPaint)
                canvas.drawText(ellipsize(subTxt, mutedPaint, colW - 14f), x, y + 51f, mutedPaint)
            }
            y += boxH + 14f
        }

        // Section 3: Team Performance Table
        if (SalesmanReportSection.TEAM_TABLE in config.selectedSections && payload.teamRows.isNotEmpty()) {
            drawSectionHeader("3. TABEL PERFORMA TIM & PERINGKAT", "${payload.teamRows.size} Salesman")
            val highlightIdx = if (payload.scope == SalesmanReportScope.SINGLE) {
                payload.teamRows.indexOfFirst { it.salesman.equals(payload.targetSalesmanName, ignoreCase = true) }
            } else -1

            drawTable(
                sectionTitle = "Tabel Performa Tim",
                columns = listOf(
                    TableColumnSpec("#", 0.55f),
                    TableColumnSpec("Salesman", 2.3f),
                    TableColumnSpec("Omset", 1.55f, alignRight = true),
                    TableColumnSpec("Share", 0.85f, alignRight = true),
                    TableColumnSpec("Karton", 1.1f, alignRight = true),
                    TableColumnSpec("OA", 0.7f, alignRight = true),
                    TableColumnSpec("EC", 0.75f, alignRight = true),
                    TableColumnSpec("5W Avg", 1.35f, alignRight = true)
                ),
                rows = payload.teamRows.map { r ->
                    listOf(
                        r.rank.toString(),
                        r.salesman,
                        M245Formatters.compactRp(r.omset),
                        M245Formatters.pct(r.sharePct),
                        M245Formatters.fmtKtn(r.qtyCarton),
                        r.oa.toString(),
                        M245Formatters.fmtDec1(r.efektifCall),
                        M245Formatters.compactRp(r.avg5wOmset)
                    )
                },
                highlightRowIndex = highlightIdx,
                maxRows = 50
            )
        }

        // Section 4: Active Outlets Table
        if (SalesmanReportSection.ACTIVE_OUTLETS in config.selectedSections && payload.activeOutlets.isNotEmpty()) {
            drawSectionHeader("4. TABEL RINCIAN OUTLET AKTIF", "${payload.activeOutlets.size} Toko")
            val isTeam = payload.scope == SalesmanReportScope.TEAM
            drawTable(
                sectionTitle = "Outlet Aktif",
                columns = if (isTeam) {
                    listOf(
                        TableColumnSpec("#", 0.45f),
                        TableColumnSpec("Outlet", 2.4f),
                        TableColumnSpec("Salesman", 1.35f),
                        TableColumnSpec("Omset", 1.4f, alignRight = true),
                        TableColumnSpec("Karton", 1.0f, alignRight = true),
                        TableColumnSpec("Fkt", 0.6f, alignRight = true),
                        TableColumnSpec("Tgl Akhir", 1.15f, alignRight = true)
                    )
                } else {
                    listOf(
                        TableColumnSpec("#", 0.45f),
                        TableColumnSpec("Outlet", 2.55f),
                        TableColumnSpec("Rayon/Tipe", 1.35f),
                        TableColumnSpec("Omset", 1.4f, alignRight = true),
                        TableColumnSpec("Karton", 1.05f, alignRight = true),
                        TableColumnSpec("Fkt", 0.6f, alignRight = true),
                        TableColumnSpec("Tgl Akhir", 1.15f, alignRight = true)
                    )
                },
                rows = payload.activeOutlets.mapIndexed { idx, o ->
                    listOf(
                        (idx + 1).toString(),
                        o.name,
                        if (isTeam) o.salesman else o.rayon.ifBlank { o.tipe },
                        M245Formatters.compactRp(o.omset),
                        M245Formatters.fmtKtn(o.carton),
                        o.invoices.toString(),
                        o.lastOrderDate.ifBlank { "—" }
                    )
                },
                maxRows = 60
            )
        }

        // Section 5: Not-Yet Outlets Follow-up Table
        if (SalesmanReportSection.NOT_YET_OUTLETS in config.selectedSections && payload.notYetOutlets.isNotEmpty()) {
            drawSectionHeader("5. TABEL RINCIAN OUTLET BELUM BELI (FOLLOW-UP)", "${payload.notYetOutlets.size} Toko")
            val isTeam = payload.scope == SalesmanReportScope.TEAM
            drawTable(
                sectionTitle = "Outlet Belum Beli",
                columns = listOf(
                    TableColumnSpec("#", 0.45f),
                    TableColumnSpec("Outlet (★ Prioritas)", 2.5f),
                    TableColumnSpec(if (isTeam) "Salesman" else "Rayon", 1.35f),
                    TableColumnSpec("Potensi", 1.25f, alignRight = true),
                    TableColumnSpec("Status", 1.15f),
                    TableColumnSpec("Catatan Follow-Up", 1.8f)
                ),
                rows = payload.notYetOutlets.mapIndexed { idx, o ->
                    val prefix = if (o.isPriority) "★ " else ""
                    listOf(
                        (idx + 1).toString(),
                        "$prefix${o.name}",
                        if (isTeam) o.salesman else o.rayon.ifBlank { o.tipe },
                        if (o.target > 0) M245Formatters.compactRp(o.target) else "—",
                        o.followUpStatus.ifBlank { "Belum Beli" },
                        o.note.ifBlank { "—" }
                    )
                },
                maxRows = 60
            )
        }

        // Section 6: Product / SKU Breakdown Table
        if (SalesmanReportSection.PRODUCT_TABLE in config.selectedSections && payload.productRows.isNotEmpty()) {
            drawSectionHeader("6. TABEL RINCIAN PRODUK / SKU", "${payload.productRows.size} SKU")
            drawTable(
                sectionTitle = "Rincian Produk / SKU",
                columns = listOf(
                    TableColumnSpec("#", 0.45f),
                    TableColumnSpec("Produk / SKU", 2.85f),
                    TableColumnSpec("Subbrand", 1.3f),
                    TableColumnSpec("Karton", 1.05f, alignRight = true),
                    TableColumnSpec("Omset", 1.4f, alignRight = true),
                    TableColumnSpec("Share", 0.8f, alignRight = true),
                    TableColumnSpec("OA", 0.65f, alignRight = true)
                ),
                rows = payload.productRows.mapIndexed { idx, p ->
                    listOf(
                        (idx + 1).toString(),
                        p.product,
                        p.subbrand,
                        M245Formatters.fmtKtn(p.qtyCarton),
                        M245Formatters.compactRp(p.omset),
                        M245Formatters.pct(p.sharePct),
                        p.oaCount.toString()
                    )
                },
                maxRows = 50
            )
        }

        // Section 7: Invoice Detail Table
        if (SalesmanReportSection.INVOICE_DETAIL in config.selectedSections && payload.invoiceRows.isNotEmpty()) {
            drawSectionHeader("7. RINCIAN TRANSAKSI / FAKTUR TERBARU", "${payload.invoiceRows.size} Faktur")
            drawTable(
                sectionTitle = "Rincian Faktur",
                columns = listOf(
                    TableColumnSpec("Tanggal", 1.05f),
                    TableColumnSpec("No. Faktur", 1.35f),
                    TableColumnSpec("TT", 0.45f),
                    TableColumnSpec("Outlet", 2.55f),
                    TableColumnSpec("Karton", 1.0f, alignRight = true),
                    TableColumnSpec("Nilai (Rp)", 1.45f, alignRight = true),
                    TableColumnSpec("Item", 0.65f, alignRight = true)
                ),
                rows = payload.invoiceRows.map { inv ->
                    listOf(
                        inv.day,
                        inv.invoice,
                        inv.tt,
                        inv.outlet,
                        M245Formatters.fmtKtn(inv.qtyCarton),
                        M245Formatters.compactRp(inv.total),
                        inv.skuLines.toString()
                    )
                },
                maxRows = 50
            )
        }

        drawPageFooter(canvas, pageNumber)
        doc.finishPage(currentPage)

        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()
        return outFile
    }

    fun renderPngFile(
        outputDir: File,
        fileName: String,
        payload: SalesmanReportPayload,
        config: SalesmanReportConfig
    ): File {
        outputDir.mkdirs()
        val outFile = File(outputDir, fileName)

        val width = 1080
        val pad = 42f
        val contentW = width - pad * 2f

        val maxPngTeam = 8
        val maxPngActive = 8
        val maxPngNotYet = 8
        val maxPngSku = 8
        val maxPngInv = 8

        val bodyPaintMeasure = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 23f
            typeface = Typeface.SANS_SERIF
        }
        val noteLines = if (payload.supervisorNote.isNotBlank()) {
            wrapText(payload.supervisorNote, bodyPaintMeasure, contentW - 48f).take(5)
        } else emptyList()

        // Estimate dynamic height safely
        var estH = 225f // Banner + top pad
        if (noteLines.isNotEmpty()) estH += 82f + noteLines.size * 30f
        if (SalesmanReportSection.KPI_SUMMARY in config.selectedSections && payload.kpiItems.isNotEmpty()) {
            val kpiRows = ceil(payload.kpiItems.size / 3.0).toInt()
            estH += 64f + kpiRows * 124f
        }
        if (SalesmanReportSection.TARGET_BENCHMARK in config.selectedSections) {
            estH += 210f
        }
        fun tableEst(count: Int, cap: Int): Float {
            if (count == 0) return 0f
            val shown = min(count, cap)
            return 68f + 50f + shown * 46f + (if (count > cap) 34f else 0f) + 26f
        }
        if (SalesmanReportSection.TEAM_TABLE in config.selectedSections) {
            estH += tableEst(payload.teamRows.size, maxPngTeam)
        }
        if (SalesmanReportSection.ACTIVE_OUTLETS in config.selectedSections) {
            estH += tableEst(payload.activeOutlets.size, maxPngActive)
        }
        if (SalesmanReportSection.NOT_YET_OUTLETS in config.selectedSections) {
            estH += tableEst(payload.notYetOutlets.size, maxPngNotYet)
        }
        if (SalesmanReportSection.PRODUCT_TABLE in config.selectedSections) {
            estH += tableEst(payload.productRows.size, maxPngSku)
        }
        if (SalesmanReportSection.INVOICE_DETAIL in config.selectedSections) {
            estH += tableEst(payload.invoiceRows.size, maxPngInv)
        }
        estH += 90f // footer

        val height = estH.toInt().coerceIn(760, 5400)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(COLOR_BG_LIGHT)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = COLOR_BORDER
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 33f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subBannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BANNER_SUB
            textSize = 21f
            typeface = Typeface.SANS_SERIF
        }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tblHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 20f
            typeface = Typeface.SANS_SERIF
        }
        val cellBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val monoCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 19.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val kpiValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 18.5f
            typeface = Typeface.SANS_SERIF
        }

        var y = pad

        // Banner
        val bannerH = 166f
        fillPaint.color = COLOR_PRIMARY
        canvas.drawRoundRect(RectF(pad, y, width - pad, y + bannerH), 20f, 20f, fillPaint)
        canvas.drawText(ellipsize(payload.title, titlePaint, contentW - 48f), pad + 26f, y + 52f, titlePaint)
        canvas.drawText(
            ellipsize("${payload.displaySubject} · ${payload.rayonLabel}", subBannerPaint, contentW - 48f),
            pad + 26f,
            y + 88f,
            subBannerPaint
        )
        canvas.drawText(
            ellipsize("Filter: ${payload.periodFilterSummary}", subBannerPaint, contentW - 48f),
            pad + 26f,
            y + 118f,
            subBannerPaint
        )
        canvas.drawText(
            ellipsize("${payload.generatedAtLabel} · ${payload.hkSummary}", subBannerPaint, contentW - 48f),
            pad + 26f,
            y + 146f,
            subBannerPaint
        )
        y += bannerH + 26f

        // Supervisor Note
        if (noteLines.isNotEmpty() && y + 120f < height - 70f) {
            val boxH = 56f + noteLines.size * 30f
            fillPaint.color = COLOR_NOTE_BG
            canvas.drawRoundRect(RectF(pad, y, width - pad, y + boxH), 14f, 14f, fillPaint)
            strokePaint.color = COLOR_NOTE_BORDER
            canvas.drawRoundRect(RectF(pad, y, width - pad, y + boxH), 14f, 14f, strokePaint)
            val ntPaint = Paint(cellBoldPaint).apply { color = COLOR_NOTE_BORDER; textSize = 20f }
            canvas.drawText("ARAHAN SUPERVISOR", pad + 22f, y + 34f, ntPaint)
            var ny = y + 66f
            noteLines.forEach { ln ->
                canvas.drawText(ln, pad + 22f, ny, bodyPaintMeasure.apply { color = COLOR_INK })
                ny += 30f
            }
            y += boxH + 24f
        }

        fun drawPngSectionHeader(title: String, badge: String? = null) {
            fillPaint.color = COLOR_PRIMARY
            canvas.drawRect(pad, y, pad + 7f, y + 28f, fillPaint)
            canvas.drawText(title, pad + 18f, y + 22f, secPaint)
            if (!badge.isNullOrBlank()) {
                val bw = mutedPaint.measureText(badge) + 24f
                fillPaint.color = COLOR_PRIMARY_SOFT
                canvas.drawRoundRect(RectF(width - pad - bw, y - 2f, width - pad, y + 30f), 12f, 12f, fillPaint)
                val bp = Paint(mutedPaint).apply { color = COLOR_PRIMARY }
                canvas.drawText(badge, width - pad - bw + 12f, y + 20f, bp)
            }
            y += 42f
        }

        fun drawPngTable(
            columns: List<TableColumnSpec>,
            rows: List<List<String>>,
            cap: Int,
            highlightIdx: Int = -1
        ) {
            if (rows.isEmpty() || y + 120f > height - 70f) return
            val totalWeight = columns.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
            val colWidths = columns.map { contentW * (it.weight / totalWeight) }
            val headerH = 46f
            val rowH = 44f

            fillPaint.color = COLOR_PRIMARY
            canvas.drawRoundRect(RectF(pad, y, width - pad, y + headerH), 10f, 10f, fillPaint)
            var x = pad
            columns.forEachIndexed { idx, col ->
                val w = colWidths[idx]
                val txt = ellipsize(col.header, tblHeadPaint, w - 16f)
                val tx = if (col.alignRight) x + w - 10f - tblHeadPaint.measureText(txt) else x + 10f
                canvas.drawText(txt, tx, y + 30f, tblHeadPaint)
                x += w
            }
            y += headerH

            val shown = rows.take(cap)
            shown.forEachIndexed { rIdx, row ->
                if (y + rowH > height - 74f) return@forEachIndexed
                val isHl = rIdx == highlightIdx
                fillPaint.color = when {
                    isHl -> COLOR_HIGHLIGHT
                    rIdx % 2 == 1 -> COLOR_ZEBRA
                    else -> COLOR_CARD
                }
                canvas.drawRect(pad, y, width - pad, y + rowH, fillPaint)
                strokePaint.color = COLOR_BORDER
                canvas.drawLine(pad, y + rowH, width - pad, y + rowH, strokePaint)

                var cx = pad
                columns.forEachIndexed { cIdx, col ->
                    val w = colWidths[cIdx]
                    val raw = row.getOrElse(cIdx) { "" }
                    val p = when {
                        col.alignRight -> monoCellPaint
                        isHl || cIdx == 0 -> cellBoldPaint
                        else -> cellPaint
                    }
                    val txt = ellipsize(raw, p, w - 16f)
                    val tx = if (col.alignRight) cx + w - 10f - p.measureText(txt) else cx + 10f
                    canvas.drawText(txt, tx, y + 29f, p)
                    cx += w
                }
                y += rowH
            }

            if (rows.size > cap && y + 30f < height - 60f) {
                canvas.drawText(
                    "+${rows.size - cap} baris lainnya tersedia lengkap di PDF / CSV",
                    pad + 8f,
                    y + 24f,
                    mutedPaint
                )
                y += 32f
            }
            y += 22f
        }

        // KPI Grid
        if (SalesmanReportSection.KPI_SUMMARY in config.selectedSections && payload.kpiItems.isNotEmpty()) {
            drawPngSectionHeader("RINGKASAN KPI & PRODUKTIVITAS")
            val cols = 3
            val gap = 16f
            val cardW = (contentW - gap * (cols - 1)) / cols
            val cardH = 108f
            val rowsCount = ceil(payload.kpiItems.size / cols.toDouble()).toInt()
            payload.kpiItems.forEachIndexed { idx, k ->
                val r = idx / cols
                val c = idx % cols
                val cx = pad + c * (cardW + gap)
                val cy = y + r * (cardH + gap)
                fillPaint.color = COLOR_CARD
                canvas.drawRoundRect(RectF(cx, cy, cx + cardW, cy + cardH), 14f, 14f, fillPaint)
                strokePaint.color = COLOR_BORDER
                canvas.drawRoundRect(RectF(cx, cy, cx + cardW, cy + cardH), 14f, 14f, strokePaint)
                canvas.drawText(ellipsize(k.label, mutedPaint, cardW - 28f), cx + 16f, cy + 30f, mutedPaint)
                canvas.drawText(ellipsize(k.value, kpiValPaint, cardW - 28f), cx + 16f, cy + 68f, kpiValPaint)
                canvas.drawText(ellipsize(k.sub, mutedPaint, cardW - 28f), cx + 16f, cy + 94f, mutedPaint)
            }
            y += rowsCount * (cardH + gap) + 14f
        }

        // Target & 5W/13W/LM
        if (SalesmanReportSection.TARGET_BENCHMARK in config.selectedSections && y + 180f < height - 70f) {
            val t = payload.targetSummary
            drawPngSectionHeader("TARGET & BENCHMARK 5W / 13W / LM")
            val boxH = 128f
            fillPaint.color = COLOR_CARD
            canvas.drawRoundRect(RectF(pad, y, width - pad, y + boxH), 14f, 14f, fillPaint)
            strokePaint.color = COLOR_BORDER
            canvas.drawRoundRect(RectF(pad, y, width - pad, y + boxH), 14f, 14f, strokePaint)

            val colW = contentW / 3f
            val triples = listOf(
                Triple(
                    if (t.hasTarget) "Target Omset" else "Peringkat Tim",
                    if (t.hasTarget) M245Formatters.pct(t.achievementPct) else if (t.rankInTeam > 0) "#${t.rankInTeam}/${t.totalTeamCount}" else "${t.totalTeamCount} Sales",
                    if (t.hasTarget) "Tgt ${M245Formatters.compactRp(t.targetOmset)}" else "Share ${M245Formatters.pct(t.contributionPct)}"
                ),
                Triple(
                    "Benchmark 5W",
                    M245Formatters.compactRp(t.avg5wOmset),
                    t.delta5wPct?.let { d -> "vs 5W ${if (d >= 0) "+" else ""}${M245Formatters.pct(d)}" } ?: "Rata-rata 5W"
                ),
                Triple(
                    "13W & Last Month",
                    M245Formatters.compactRp(t.avg13wOmset),
                    "LM ${M245Formatters.compactRp(t.avgLmOmset)}"
                )
            )
            triples.forEachIndexed { idx, (l, v, s) ->
                val x = pad + idx * colW + 20f
                if (idx > 0) {
                    canvas.drawLine(pad + idx * colW, y + 18f, pad + idx * colW, y + boxH - 18f, strokePaint)
                }
                canvas.drawText(ellipsize(l, mutedPaint, colW - 28f), x, y + 36f, mutedPaint)
                canvas.drawText(ellipsize(v, kpiValPaint, colW - 28f), x, y + 76f, kpiValPaint)
                canvas.drawText(ellipsize(s, mutedPaint, colW - 28f), x, y + 106f, mutedPaint)
            }
            y += boxH + 26f
        }

        // Team Table
        if (SalesmanReportSection.TEAM_TABLE in config.selectedSections && payload.teamRows.isNotEmpty() && y + 140f < height - 70f) {
            drawPngSectionHeader("TABEL PERFORMA TIM", "${payload.teamRows.size} Salesman")
            val hl = if (payload.scope == SalesmanReportScope.SINGLE) {
                payload.teamRows.indexOfFirst { it.salesman.equals(payload.targetSalesmanName, ignoreCase = true) }
            } else -1
            drawPngTable(
                columns = listOf(
                    TableColumnSpec("#", 0.55f),
                    TableColumnSpec("Salesman", 2.5f),
                    TableColumnSpec("Omset", 1.65f, alignRight = true),
                    TableColumnSpec("Karton", 1.15f, alignRight = true),
                    TableColumnSpec("OA", 0.75f, alignRight = true),
                    TableColumnSpec("EC", 0.85f, alignRight = true)
                ),
                rows = payload.teamRows.map { r ->
                    listOf(
                        r.rank.toString(),
                        r.salesman,
                        M245Formatters.compactRp(r.omset),
                        M245Formatters.fmtKtn(r.qtyCarton),
                        r.oa.toString(),
                        M245Formatters.fmtDec1(r.efektifCall)
                    )
                },
                cap = maxPngTeam,
                highlightIdx = hl
            )
        }

        // Active Outlets
        if (SalesmanReportSection.ACTIVE_OUTLETS in config.selectedSections && payload.activeOutlets.isNotEmpty() && y + 140f < height - 70f) {
            drawPngSectionHeader("OUTLET AKTIF", "${payload.activeOutlets.size} Toko")
            drawPngTable(
                columns = listOf(
                    TableColumnSpec("#", 0.5f),
                    TableColumnSpec("Outlet", 2.9f),
                    TableColumnSpec("Omset", 1.6f, alignRight = true),
                    TableColumnSpec("Karton", 1.1f, alignRight = true),
                    TableColumnSpec("Fkt", 0.7f, alignRight = true)
                ),
                rows = payload.activeOutlets.mapIndexed { idx, o ->
                    listOf(
                        (idx + 1).toString(),
                        o.name,
                        M245Formatters.compactRp(o.omset),
                        M245Formatters.fmtKtn(o.carton),
                        o.invoices.toString()
                    )
                },
                cap = maxPngActive
            )
        }

        // Not-Yet Outlets
        if (SalesmanReportSection.NOT_YET_OUTLETS in config.selectedSections && payload.notYetOutlets.isNotEmpty() && y + 140f < height - 70f) {
            drawPngSectionHeader("OUTLET BELUM BELI (FOLLOW-UP)", "${payload.notYetOutlets.size} Toko")
            drawPngTable(
                columns = listOf(
                    TableColumnSpec("#", 0.5f),
                    TableColumnSpec("Outlet", 2.8f),
                    TableColumnSpec("Rayon", 1.4f),
                    TableColumnSpec("Potensi", 1.4f, alignRight = true),
                    TableColumnSpec("Status", 1.25f)
                ),
                rows = payload.notYetOutlets.mapIndexed { idx, o ->
                    listOf(
                        (idx + 1).toString(),
                        (if (o.isPriority) "★ " else "") + o.name,
                        o.rayon.ifBlank { o.tipe },
                        if (o.target > 0) M245Formatters.compactRp(o.target) else "—",
                        o.followUpStatus.ifBlank { "Belum Beli" }
                    )
                },
                cap = maxPngNotYet
            )
        }

        // Product / SKU
        if (SalesmanReportSection.PRODUCT_TABLE in config.selectedSections && payload.productRows.isNotEmpty() && y + 140f < height - 70f) {
            drawPngSectionHeader("RINCIAN PRODUK / SKU", "${payload.productRows.size} SKU")
            drawPngTable(
                columns = listOf(
                    TableColumnSpec("#", 0.5f),
                    TableColumnSpec("Produk / SKU", 3.1f),
                    TableColumnSpec("Karton", 1.15f, alignRight = true),
                    TableColumnSpec("Omset", 1.55f, alignRight = true),
                    TableColumnSpec("OA", 0.7f, alignRight = true)
                ),
                rows = payload.productRows.mapIndexed { idx, p ->
                    listOf(
                        (idx + 1).toString(),
                        p.product,
                        M245Formatters.fmtKtn(p.qtyCarton),
                        M245Formatters.compactRp(p.omset),
                        p.oaCount.toString()
                    )
                },
                cap = maxPngSku
            )
        }

        // Invoice Detail
        if (SalesmanReportSection.INVOICE_DETAIL in config.selectedSections && payload.invoiceRows.isNotEmpty() && y + 140f < height - 70f) {
            drawPngSectionHeader("RINCIAN FAKTUR TERBARU", "${payload.invoiceRows.size} Faktur")
            drawPngTable(
                columns = listOf(
                    TableColumnSpec("Tgl", 1.2f),
                    TableColumnSpec("Faktur", 1.5f),
                    TableColumnSpec("Outlet", 2.7f),
                    TableColumnSpec("Nilai", 1.55f, alignRight = true)
                ),
                rows = payload.invoiceRows.map { inv ->
                    listOf(
                        inv.day,
                        "${inv.invoice} (${inv.tt})",
                        inv.outlet,
                        M245Formatters.compactRp(inv.total)
                    )
                },
                cap = maxPngInv
            )
        }

        // Footer
        val footerY = max(y + 12f, height - 46f)
        strokePaint.color = COLOR_BORDER
        canvas.drawLine(pad, footerY - 22f, width - pad, footerY - 22f, strokePaint)
        canvas.drawText("M245 Sales Intelligence · Laporan Salesman Offline", pad, footerY + 8f, mutedPaint)

        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bitmap.recycle()
        return outFile
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (text.isEmpty() || maxWidth <= 8f) return ""
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val ellW = paint.measureText(ellipsis)
        var lo = 0
        var hi = text.length
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (paint.measureText(text, 0, mid) + ellW <= maxWidth) {
                lo = mid
            } else {
                hi = mid - 1
            }
        }
        return text.substring(0, lo).trimEnd() + ellipsis
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        text.split("\n").forEach { rawPara ->
            val words = rawPara.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                result.add("")
                return@forEach
            }
            var current = words.first()
            for (i in 1 until words.size) {
                val candidate = "$current ${words[i]}"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = candidate
                } else {
                    result.add(current)
                    current = words[i]
                }
            }
            result.add(current)
        }
        return result
    }
}
