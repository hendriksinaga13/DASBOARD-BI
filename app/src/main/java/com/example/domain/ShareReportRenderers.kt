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
 * Native offline renderer untuk dokumen A4 PDF dan poster gambar PNG HD
 * menggunakan Android Canvas & PdfDocument tanpa dependensi eksternal.
 */
object ShareReportRenderers {

    private val COLOR_PRIMARY = Color.rgb(31, 78, 70)        // Deep Forest Slate
    private val COLOR_PRIMARY_DARK = Color.rgb(18, 51, 45)
    private val COLOR_BG_LIGHT = Color.rgb(246, 244, 239)    // Warm Linen
    private val COLOR_CARD = Color.rgb(255, 253, 249)        // Warm Ivory
    private val COLOR_BORDER = Color.rgb(230, 225, 214)      // Warm Linen Hairline
    private val COLOR_ZEBRA = Color.rgb(250, 248, 243)       // Soft Oat Zebra
    private val COLOR_INK = Color.rgb(28, 35, 33)            // Deep Pine Charcoal
    private val COLOR_SUB = Color.rgb(85, 97, 93)            // Warm Moss
    private val COLOR_MUTED = Color.rgb(110, 122, 117)
    private val COLOR_POS = Color.rgb(27, 122, 90)           // Sage Emerald
    private val COLOR_NEG = Color.rgb(184, 59, 59)           // Warm Brick Red
    private val COLOR_NOTE_BG = Color.rgb(253, 242, 226)     // Warm Amber Tint
    private val COLOR_NOTE_BORDER = Color.rgb(184, 107, 29)
    private val COLOR_BANNER_SUB = Color.rgb(215, 236, 229)  // Soft Sage Banner Text

    fun renderPdfFile(
        outputDir: File,
        fileName: String,
        payload: ShareReportPayload,
        config: ShareReportConfig
    ): File {
        outputDir.mkdirs()
        val outFile = File(outputDir, fileName)
        val doc = PdfDocument()

        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2f
        val footerTop = pageHeight - 30f

        var pageNumber = 1
        var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = currentPage.canvas
        var y = margin

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            color = COLOR_BORDER
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subBannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BANNER_SUB
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        val secHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8.5f
            typeface = Typeface.SANS_SERIF
        }
        val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val monoSmallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 9f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        fun drawPageFooter(c: Canvas, pNum: Int) {
            strokePaint.color = COLOR_BORDER
            c.drawLine(margin, footerTop - 6f, pageWidth - margin, footerTop - 6f, strokePaint)
            c.drawText("M245 Sales Intelligence · Laporan Otomatis Offline", margin, footerTop + 8f, mutedPaint)
            val rightText = "Halaman $pNum"
            val w = mutedPaint.measureText(rightText)
            c.drawText(rightText, pageWidth - margin - w, footerTop + 8f, mutedPaint)
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > footerTop - 14f) {
                drawPageFooter(canvas, pageNumber)
                doc.finishPage(currentPage)
                pageNumber++
                currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = currentPage.canvas
                // Compact continuation header
                fillPaint.color = COLOR_PRIMARY
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 26f, fillPaint)
                val contPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 9f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(truncateText(payload.title, contPaint, contentWidth - 80f), margin, 17f, contPaint)
                y = 42f
            }
        }

        fun drawSectionHeading(title: String) {
            ensureSpace(28f)
            fillPaint.color = COLOR_PRIMARY
            canvas.drawRoundRect(RectF(margin, y + 2f, margin + 4f, y + 15f), 2f, 2f, fillPaint)
            canvas.drawText(title, margin + 10f, y + 13f, secHeaderPaint)
            y += 22f
        }

        // 1. Header Banner
        val titleLines = wrapText(payload.title, titlePaint, contentWidth - 28f, maxLines = 2)
        val filterLines = wrapText(payload.periodFilterSummary, subBannerPaint, contentWidth - 28f, maxLines = 2)
        val bannerHeight = 36f + titleLines.size * 18f + filterLines.size * 13f
        fillPaint.color = COLOR_PRIMARY
        canvas.drawRoundRect(RectF(margin, y, margin + contentWidth, y + bannerHeight), 10f, 10f, fillPaint)

        var by = y + 18f
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BANNER_SUB
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("M245 SALES INTELLIGENCE  ·  ${payload.hkSummary.uppercase()}", margin + 14f, by, badgePaint)
        val tsWidth = badgePaint.measureText(payload.generatedAtLabel)
        canvas.drawText(payload.generatedAtLabel, margin + contentWidth - 14f - tsWidth, by, badgePaint)
        by += 18f
        titleLines.forEach { line ->
            canvas.drawText(line, margin + 14f, by, titlePaint)
            by += 18f
        }
        filterLines.forEach { line ->
            canvas.drawText(line, margin + 14f, by, subBannerPaint)
            by += 13f
        }
        y += bannerHeight + 16f

        // 2. KPI & Daily Snapshot
        if (ShareReportSection.KPI_DAILY in config.selectedSections) {
            drawSectionHeading("KPI Utama & Snapshot Harian")
            val cols = 3
            val gap = 8f
            val cardW = (contentWidth - gap * (cols - 1)) / cols
            val cardH = 50f
            val rowsCount = ceil(payload.kpiItems.size / cols.toDouble()).toInt()
            ensureSpace(rowsCount * (cardH + gap) + 34f)

            payload.kpiItems.forEachIndexed { idx, item ->
                val r = idx / cols
                val c = idx % cols
                val left = margin + c * (cardW + gap)
                val top = y + r * (cardH + gap)
                val rect = RectF(left, top, left + cardW, top + cardH)
                fillPaint.color = COLOR_BG_LIGHT
                canvas.drawRoundRect(rect, 7f, 7f, fillPaint)
                strokePaint.color = COLOR_BORDER
                canvas.drawRoundRect(rect, 7f, 7f, strokePaint)

                canvas.drawText(truncateText(item.label, mutedPaint, cardW - 14f), left + 8f, top + 14f, mutedPaint)
                canvas.drawText(truncateText(item.value, monoBoldPaint, cardW - 14f), left + 8f, top + 30f, monoBoldPaint)
                canvas.drawText(truncateText(item.sub, mutedPaint, cardW - 14f), left + 8f, top + 43f, mutedPaint)
            }
            y += rowsCount * (cardH + gap) + 4f

            if (!payload.dailyHeadline.isNullOrBlank()) {
                val snapRect = RectF(margin, y, margin + contentWidth, y + 34f)
                fillPaint.color = COLOR_CARD
                canvas.drawRoundRect(snapRect, 7f, 7f, fillPaint)
                strokePaint.color = COLOR_BORDER
                canvas.drawRoundRect(snapRect, 7f, 7f, strokePaint)
                canvas.drawText(truncateText("Snapshot Harian: ${payload.dailyHeadline}", bodyBoldPaint, contentWidth - 16f), margin + 10f, y + 14f, bodyBoldPaint)
                if (!payload.dailySubline.isNullOrBlank()) {
                    canvas.drawText(truncateText(payload.dailySubline, mutedPaint, contentWidth - 16f), margin + 10f, y + 27f, mutedPaint)
                }
                y += 44f
            } else {
                y += 8f
            }
        }

        // 3. Benchmark Agregat
        if (ShareReportSection.BENCHMARK_AGG in config.selectedSections) {
            drawSectionHeading("Benchmark Agregat (${payload.benchmarkAnchor})")
            val rowH = 20f
            ensureSpace(rowH * (payload.benchmarkRows.size + 2) + 12f)
            canvas.drawText("Performa Mingguan Aktif: ${payload.benchmarkCurrentLabel}", margin, y + 11f, bodyBoldPaint)
            y += 18f

            if (payload.benchmarkRows.isEmpty()) {
                canvas.drawText("Belum ada data historis pembanding untuk filter aktif.", margin, y + 11f, mutedPaint)
                y += 20f
            } else {
                payload.benchmarkRows.forEachIndexed { idx, b ->
                    val rect = RectF(margin, y, margin + contentWidth, y + rowH)
                    fillPaint.color = if (idx % 2 == 0) COLOR_ZEBRA else COLOR_CARD
                    canvas.drawRect(rect, fillPaint)
                    canvas.drawText(b.label, margin + 8f, y + 13.5f, bodyPaint)
                    canvas.drawText(b.baselineText, margin + contentWidth * 0.52f, y + 13.5f, monoSmallPaint)
                    val deltaPaint = Paint(monoSmallPaint).apply {
                        color = when (b.isPositive) {
                            true -> COLOR_POS
                            false -> COLOR_NEG
                            null -> COLOR_SUB
                        }
                    }
                    val dw = deltaPaint.measureText(b.deltaText)
                    canvas.drawText(b.deltaText, margin + contentWidth - 8f - dw, y + 13.5f, deltaPaint)
                    y += rowH
                }
                y += 10f
            }
        }

        // 4. Executive & 6 Modul Komersial
        if (ShareReportSection.EXECUTIVE_COMMERCIAL in config.selectedSections) {
            drawSectionHeading("Executive & 6 Modul Komersial")
            ensureSpace(34f)
            canvas.drawText(truncateText(payload.executiveHeadline, bodyBoldPaint, contentWidth), margin, y + 11f, bodyBoldPaint)
            canvas.drawText(truncateText(payload.executiveScoreLabel, mutedPaint, contentWidth), margin, y + 23f, mutedPaint)
            y += 30f

            payload.commercialLines.forEachIndexed { idx, line ->
                ensureSpace(22f)
                val rowH = 20f
                fillPaint.color = if (idx % 2 == 0) COLOR_ZEBRA else COLOR_CARD
                canvas.drawRect(RectF(margin, y, margin + contentWidth, y + rowH), fillPaint)
                canvas.drawText("[${line.moduleLabel}]", margin + 6f, y + 13.5f, bodyBoldPaint)
                canvas.drawText(truncateText(line.title, bodyPaint, contentWidth * 0.34f), margin + 78f, y + 13.5f, bodyPaint)
                canvas.drawText(truncateText(line.metricText, mutedPaint, contentWidth * 0.34f), margin + contentWidth * 0.52f, y + 13.5f, mutedPaint)
                val sw = monoSmallPaint.measureText(line.statusLabel)
                canvas.drawText(line.statusLabel, margin + contentWidth - 6f - sw, y + 13.5f, monoSmallPaint)
                y += rowH
            }
            y += 10f
        }

        // 5. Top Salesman
        if (ShareReportSection.TOP_SALESMEN in config.selectedSections && payload.topSalesmen.isNotEmpty()) {
            drawSectionHeading("Top Salesman")
            payload.topSalesmen.forEachIndexed { idx, row ->
                ensureSpace(22f)
                val rowH = 20f
                fillPaint.color = if (idx % 2 == 0) COLOR_ZEBRA else COLOR_CARD
                canvas.drawRect(RectF(margin, y, margin + contentWidth, y + rowH), fillPaint)
                canvas.drawText("#${row.rank}", margin + 6f, y + 13.5f, bodyBoldPaint)
                canvas.drawText(truncateText(row.name, bodyPaint, contentWidth * 0.45f), margin + 30f, y + 13.5f, bodyPaint)
                canvas.drawText(truncateText(row.secondaryMetric, mutedPaint, contentWidth * 0.28f), margin + contentWidth * 0.52f, y + 13.5f, mutedPaint)
                val vw = monoSmallPaint.measureText(row.primaryMetric)
                canvas.drawText(row.primaryMetric, margin + contentWidth - 6f - vw, y + 13.5f, monoSmallPaint)
                y += rowH
            }
            y += 10f
        }

        // 6. Top Produk
        if (ShareReportSection.TOP_PRODUCTS in config.selectedSections && payload.topProducts.isNotEmpty()) {
            drawSectionHeading("Top Produk / SKU")
            payload.topProducts.forEachIndexed { idx, row ->
                ensureSpace(22f)
                val rowH = 20f
                fillPaint.color = if (idx % 2 == 0) COLOR_ZEBRA else COLOR_CARD
                canvas.drawRect(RectF(margin, y, margin + contentWidth, y + rowH), fillPaint)
                canvas.drawText("#${row.rank}", margin + 6f, y + 13.5f, bodyBoldPaint)
                canvas.drawText(truncateText(row.name, bodyPaint, contentWidth * 0.45f), margin + 30f, y + 13.5f, bodyPaint)
                canvas.drawText(truncateText(row.secondaryMetric, mutedPaint, contentWidth * 0.28f), margin + contentWidth * 0.52f, y + 13.5f, mutedPaint)
                val vw = monoSmallPaint.measureText(row.primaryMetric)
                canvas.drawText(row.primaryMetric, margin + contentWidth - 6f - vw, y + 13.5f, monoSmallPaint)
                y += rowH
            }
            y += 10f
        }

        // 7. Gap Outlet & Must Have
        if (ShareReportSection.OUTLET_MUST_HAVE_GAP in config.selectedSections && payload.gapRows.isNotEmpty()) {
            drawSectionHeading("Prioritas Gap Outlet & Must Have SKU")
            payload.gapRows.forEachIndexed { idx, gap ->
                ensureSpace(28f)
                val rowH = 26f
                fillPaint.color = if (idx % 2 == 0) COLOR_ZEBRA else COLOR_CARD
                canvas.drawRect(RectF(margin, y, margin + contentWidth, y + rowH), fillPaint)
                canvas.drawText("[${gap.category}] ${truncateText(gap.title, bodyBoldPaint, contentWidth * 0.45f)}", margin + 6f, y + 11.5f, bodyBoldPaint)
                canvas.drawText(truncateText(gap.detail, mutedPaint, contentWidth * 0.62f), margin + 6f, y + 22f, mutedPaint)
                val aw = mutedPaint.measureText(gap.actionHint)
                val hintText = truncateText(gap.actionHint, mutedPaint, contentWidth * 0.34f)
                val hw = mutedPaint.measureText(hintText)
                canvas.drawText(hintText, margin + contentWidth - 6f - min(aw, hw), y + 16f, mutedPaint)
                y += rowH
            }
            y += 10f
        }

        // 8. Catatan Pimpinan
        if (payload.leaderNote.isNotBlank()) {
            val noteLines = wrapText(payload.leaderNote, bodyPaint, contentWidth - 24f, maxLines = 10)
            val boxH = 26f + noteLines.size * 13.5f
            ensureSpace(boxH + 10f)
            val noteRect = RectF(margin, y, margin + contentWidth, y + boxH)
            fillPaint.color = COLOR_NOTE_BG
            canvas.drawRoundRect(noteRect, 8f, 8f, fillPaint)
            strokePaint.color = COLOR_NOTE_BORDER
            canvas.drawRoundRect(noteRect, 8f, 8f, strokePaint)
            val noteHeadPaint = Paint(bodyBoldPaint).apply { color = COLOR_NOTE_BORDER }
            canvas.drawText("CATATAN & ARAHAN PIMPINAN", margin + 12f, y + 15f, noteHeadPaint)
            var ny = y + 30f
            noteLines.forEach { line ->
                canvas.drawText(line, margin + 12f, ny, bodyPaint)
                ny += 13.5f
            }
            y += boxH + 10f
        }

        drawPageFooter(canvas, pageNumber)
        doc.finishPage(currentPage)

        try {
            FileOutputStream(outFile).use { fos ->
                doc.writeTo(fos)
            }
        } finally {
            doc.close()
        }
        return outFile
    }

    fun renderPngFile(
        outputDir: File,
        fileName: String,
        payload: ShareReportPayload,
        config: ShareReportConfig
    ): File {
        outputDir.mkdirs()
        val outFile = File(outputDir, fileName)

        val width = 1080
        val pad = 44f
        val innerW = width - pad * 2f

        // Pre-prepare paints for accurate height measurement
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bannerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BANNER_SUB
            textSize = 21f
            typeface = Typeface.SANS_SERIF
        }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY
            textSize = 25f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 21f
            typeface = Typeface.SANS_SERIF
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 18f
            typeface = Typeface.SANS_SERIF
        }
        val monoValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 30f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val monoSmallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val titleLines = wrapText(payload.title, titlePaint, innerW - 48f, maxLines = 2)
        val filterLines = wrapText(payload.periodFilterSummary, bannerSubPaint, innerW - 48f, maxLines = 2)
        val noteLines = if (payload.leaderNote.isNotBlank()) {
            wrapText(payload.leaderNote, bodyPaint, innerW - 56f, maxLines = 8)
        } else {
            emptyList()
        }

        // Compute dynamic height
        val headerH = 92f + titleLines.size * 44f + filterLines.size * 28f
        var estH = pad + headerH + 28f

        if (ShareReportSection.KPI_DAILY in config.selectedSections) {
            estH += 46f + 3 * 134f + (if (!payload.dailyHeadline.isNullOrBlank()) 98f else 16f)
        }
        if (ShareReportSection.BENCHMARK_AGG in config.selectedSections) {
            estH += 92f + max(1, payload.benchmarkRows.size) * 48f + 26f
        }
        if (ShareReportSection.EXECUTIVE_COMMERCIAL in config.selectedSections) {
            estH += 112f + min(6, payload.commercialLines.size) * 50f + 26f
        }
        if (ShareReportSection.TOP_SALESMEN in config.selectedSections && payload.topSalesmen.isNotEmpty()) {
            estH += 64f + min(5, payload.topSalesmen.size) * 48f + 26f
        }
        if (ShareReportSection.TOP_PRODUCTS in config.selectedSections && payload.topProducts.isNotEmpty()) {
            estH += 64f + min(5, payload.topProducts.size) * 48f + 26f
        }
        if (ShareReportSection.OUTLET_MUST_HAVE_GAP in config.selectedSections && payload.gapRows.isNotEmpty()) {
            estH += 64f + min(5, payload.gapRows.size) * 62f + 26f
        }
        if (noteLines.isNotEmpty()) {
            estH += 72f + noteLines.size * 29f + 26f
        }
        estH += 72f // footer + bottom padding

        val totalHeight = estH.toInt().coerceIn(880, 4400)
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

            var y = pad

            // Header Banner
            fillPaint.color = COLOR_PRIMARY
            canvas.drawRoundRect(RectF(pad, y, pad + innerW, y + headerH), 26f, 26f, fillPaint)
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BANNER_SUB
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            var by = y + 40f
            canvas.drawText("M245 SALES INTELLIGENCE  ·  ${payload.hkSummary.uppercase()}", pad + 26f, by, tagPaint)
            val tsW = tagPaint.measureText(payload.generatedAtLabel)
            canvas.drawText(payload.generatedAtLabel, pad + innerW - 26f - tsW, by, tagPaint)
            by += 44f
            titleLines.forEach { line ->
                canvas.drawText(line, pad + 26f, by, titlePaint)
                by += 44f
            }
            filterLines.forEach { line ->
                canvas.drawText(line, pad + 26f, by, bannerSubPaint)
                by += 28f
            }
            y += headerH + 26f

            fun drawCardContainer(cardH: Float): Float {
                val rect = RectF(pad, y, pad + innerW, y + cardH)
                fillPaint.color = COLOR_CARD
                canvas.drawRoundRect(rect, 22f, 22f, fillPaint)
                strokePaint.color = COLOR_BORDER
                canvas.drawRoundRect(rect, 22f, 22f, strokePaint)
                return y
            }

            // 1. KPI & Daily
            if (ShareReportSection.KPI_DAILY in config.selectedSections) {
                canvas.drawText("KPI UTAMA & SNAPSHOT HARIAN", pad + 6f, y + 26f, secPaint)
                y += 42f
                val gap = 18f
                val tileW = (innerW - gap) / 2f
                val tileH = 116f
                payload.kpiItems.forEachIndexed { idx, item ->
                    val r = idx / 2
                    val c = idx % 2
                    val left = pad + c * (tileW + gap)
                    val top = y + r * (tileH + gap)
                    val rect = RectF(left, top, left + tileW, top + tileH)
                    fillPaint.color = COLOR_CARD
                    canvas.drawRoundRect(rect, 18f, 18f, fillPaint)
                    strokePaint.color = COLOR_BORDER
                    canvas.drawRoundRect(rect, 18f, 18f, strokePaint)

                    canvas.drawText(truncateText(item.label, mutedPaint, tileW - 36f), left + 20f, top + 34f, mutedPaint)
                    canvas.drawText(truncateText(item.value, monoValPaint, tileW - 36f), left + 20f, top + 72f, monoValPaint)
                    canvas.drawText(truncateText(item.sub, mutedPaint, tileW - 36f), left + 20f, top + 100f, mutedPaint)
                }
                y += 3 * (tileH + gap)
                if (!payload.dailyHeadline.isNullOrBlank()) {
                    val cardTop = drawCardContainer(84f)
                    canvas.drawText(truncateText("Snapshot: ${payload.dailyHeadline}", bodyBoldPaint, innerW - 44f), pad + 22f, cardTop + 34f, bodyBoldPaint)
                    if (!payload.dailySubline.isNullOrBlank()) {
                        canvas.drawText(truncateText(payload.dailySubline, mutedPaint, innerW - 44f), pad + 22f, cardTop + 64f, mutedPaint)
                    }
                    y += 104f
                }
            }

            // 2. Benchmark
            if (ShareReportSection.BENCHMARK_AGG in config.selectedSections) {
                val rows = payload.benchmarkRows
                val cardH = 82f + max(1, rows.size) * 46f
                val top = drawCardContainer(cardH)
                canvas.drawText("BENCHMARK AGREGAT (${payload.benchmarkAnchor})", pad + 22f, top + 36f, secPaint)
                canvas.drawText("Aktif: ${payload.benchmarkCurrentLabel}", pad + 22f, top + 64f, mutedPaint)
                var ry = top + 102f
                if (rows.isEmpty()) {
                    canvas.drawText("Data pembanding historis belum tersedia.", pad + 22f, ry, mutedPaint)
                } else {
                    rows.forEach { b ->
                        canvas.drawText(b.label, pad + 22f, ry, bodyPaint)
                        canvas.drawText(b.baselineText, pad + innerW * 0.54f, ry, monoSmallPaint)
                        val dp = Paint(monoSmallPaint).apply {
                            color = when (b.isPositive) {
                                true -> COLOR_POS
                                false -> COLOR_NEG
                                null -> COLOR_SUB
                            }
                        }
                        val dw = dp.measureText(b.deltaText)
                        canvas.drawText(b.deltaText, pad + innerW - 22f - dw, ry, dp)
                        ry += 46f
                    }
                }
                y += cardH + 24f
            }

            // 3. Executive Commercial
            if (ShareReportSection.EXECUTIVE_COMMERCIAL in config.selectedSections) {
                val lines = payload.commercialLines.take(6)
                val cardH = 104f + lines.size * 48f
                val top = drawCardContainer(cardH)
                canvas.drawText("EXECUTIVE & KOMERSIAL", pad + 22f, top + 36f, secPaint)
                canvas.drawText(truncateText(payload.executiveHeadline, bodyBoldPaint, innerW - 44f), pad + 22f, top + 66f, bodyBoldPaint)
                canvas.drawText(truncateText(payload.executiveScoreLabel, mutedPaint, innerW - 44f), pad + 22f, top + 92f, mutedPaint)
                var ry = top + 130f
                lines.forEach { line ->
                    canvas.drawText("[${line.moduleLabel}] ${truncateText(line.title, bodyBoldPaint, innerW * 0.44f)}", pad + 22f, ry, bodyBoldPaint)
                    val sw = monoSmallPaint.measureText(line.statusLabel)
                    canvas.drawText(line.statusLabel, pad + innerW - 22f - sw, ry, monoSmallPaint)
                    ry += 48f
                }
                y += cardH + 24f
            }

            // 4. Top Salesmen
            if (ShareReportSection.TOP_SALESMEN in config.selectedSections && payload.topSalesmen.isNotEmpty()) {
                val rows = payload.topSalesmen.take(5)
                val cardH = 60f + rows.size * 46f
                val top = drawCardContainer(cardH)
                canvas.drawText("TOP SALESMAN", pad + 22f, top + 36f, secPaint)
                var ry = top + 78f
                rows.forEach { row ->
                    canvas.drawText("#${row.rank}  ${truncateText(row.name, bodyBoldPaint, innerW * 0.56f)}", pad + 22f, ry, bodyBoldPaint)
                    val vw = monoSmallPaint.measureText(row.primaryMetric)
                    canvas.drawText(row.primaryMetric, pad + innerW - 22f - vw, ry, monoSmallPaint)
                    ry += 46f
                }
                y += cardH + 24f
            }

            // 5. Top Products
            if (ShareReportSection.TOP_PRODUCTS in config.selectedSections && payload.topProducts.isNotEmpty()) {
                val rows = payload.topProducts.take(5)
                val cardH = 60f + rows.size * 46f
                val top = drawCardContainer(cardH)
                canvas.drawText("TOP PRODUK / SKU", pad + 22f, top + 36f, secPaint)
                var ry = top + 78f
                rows.forEach { row ->
                    canvas.drawText("#${row.rank}  ${truncateText(row.name, bodyBoldPaint, innerW * 0.56f)}", pad + 22f, ry, bodyBoldPaint)
                    val vw = monoSmallPaint.measureText(row.primaryMetric)
                    canvas.drawText(row.primaryMetric, pad + innerW - 22f - vw, ry, monoSmallPaint)
                    ry += 46f
                }
                y += cardH + 24f
            }

            // 6. Gap Outlet & Must Have
            if (ShareReportSection.OUTLET_MUST_HAVE_GAP in config.selectedSections && payload.gapRows.isNotEmpty()) {
                val rows = payload.gapRows.take(5)
                val cardH = 60f + rows.size * 60f
                val top = drawCardContainer(cardH)
                canvas.drawText("PRIORITAS GAP OUTLET & MUST HAVE", pad + 22f, top + 36f, secPaint)
                var ry = top + 74f
                rows.forEach { gap ->
                    canvas.drawText("[${gap.category}] ${truncateText(gap.title, bodyBoldPaint, innerW * 0.54f)}", pad + 22f, ry, bodyBoldPaint)
                    val hw = mutedPaint.measureText(gap.actionHint)
                    val hint = truncateText(gap.actionHint, mutedPaint, innerW * 0.36f)
                    canvas.drawText(hint, pad + innerW - 22f - min(hw, mutedPaint.measureText(hint)), ry, mutedPaint)
                    canvas.drawText(truncateText(gap.detail, mutedPaint, innerW - 44f), pad + 22f, ry + 24f, mutedPaint)
                    ry += 60f
                }
                y += cardH + 24f
            }

            // 7. Leadership Note
            if (noteLines.isNotEmpty()) {
                val boxH = 64f + noteLines.size * 29f
                val rect = RectF(pad, y, pad + innerW, y + boxH)
                fillPaint.color = COLOR_NOTE_BG
                canvas.drawRoundRect(rect, 20f, 20f, fillPaint)
                strokePaint.color = COLOR_NOTE_BORDER
                canvas.drawRoundRect(rect, 20f, 20f, strokePaint)
                val noteHead = Paint(secPaint).apply { color = COLOR_NOTE_BORDER; textSize = 21f }
                canvas.drawText("CATATAN & ARAHAN PIMPINAN", pad + 24f, y + 36f, noteHead)
                var ny = y + 68f
                noteLines.forEach { line ->
                    canvas.drawText(line, pad + 24f, ny, bodyPaint)
                    ny += 29f
                }
                y += boxH + 24f
            }

            // Footer
            val footerText = "M245 Sales Intelligence · Native Offline Report"
            val fw = mutedPaint.measureText(footerText)
            canvas.drawText(footerText, (width - fw) / 2f, (totalHeight - 28).toFloat(), mutedPaint)

            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
        } finally {
            bitmap.recycle()
        }
        return outFile
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val result = mutableListOf<String>()
        val paragraphs = text.replace("\r\n", "\n").split('\n')
        for (para in paragraphs) {
            if (result.size >= maxLines) break
            val words = para.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                if (result.isNotEmpty() && result.size < maxLines) result.add("")
                continue
            }
            var current = StringBuilder()
            for (w in words) {
                val candidate = if (current.isEmpty()) w else "$current $w"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        if (result.size >= maxLines) break
                    }
                    current = StringBuilder(truncateText(w, paint, maxWidth))
                }
            }
            if (current.isNotEmpty() && result.size < maxLines) {
                result.add(current.toString())
            }
        }
        if (result.size == maxLines && text.length > result.joinToString(" ").length + 4) {
            val last = result.last()
            result[result.lastIndex] = truncateText(last, paint, maxWidth)
        }
        return result
    }
}
