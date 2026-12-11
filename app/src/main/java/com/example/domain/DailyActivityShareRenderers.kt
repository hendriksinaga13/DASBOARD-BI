package com.example.domain

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.DailyActivityEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Renderer multi-format laporan Daily Activity Supervisor untuk dibagikan ke atasan:
 * 1. Teks WhatsApp terstruktur + daftar foto bukti
 * 2. Dokumen PDF A4 (Ringkasan KPI + Tabel Rincian Aktivitas + Lampiran Grid Foto)
 * 3. Gambar PNG Kartu Laporan siap kirim ke grup WA pimpinan
 */
object DailyActivityShareRenderers {

    private val colorPrimary = Color.parseColor("#1B4332")
    private val colorPrimarySoft = Color.parseColor("#E6F2EC")
    private val colorBg = Color.parseColor("#F7F4EE")
    private val colorCard = Color.parseColor("#FFFFFF")
    private val colorBorder = Color.parseColor("#DDD7CC")
    private val colorInk = Color.parseColor("#1C2420")
    private val colorMuted = Color.parseColor("#5B6760")
    private val colorInfo = Color.parseColor("#1D5B9B")
    private val colorPurple = Color.parseColor("#6C3EA8")
    private val colorWarning = Color.parseColor("#B4690E")
    private val colorPositive = Color.parseColor("#1E7A46")

    fun collectExistingPhotoPaths(activities: List<DailyActivityEntity>): List<String> =
        activities.flatMap { DailyActivityAnalytics.existingPhotoPaths(it) }.distinct()

    fun buildWhatsAppText(
        activities: List<DailyActivityEntity>,
        config: DailyActivityShareConfig
    ): String {
        val sb = StringBuilder()
        val nowStamp = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        val dateLabel = config.dateScopeLabel.ifBlank { DailyActivityAnalytics.formatDateIndo(DailyActivityAnalytics.todayIso()) }

        sb.appendLine("*${config.reportTitle.ifBlank { "LAPORAN DAILY ACTIVITY SUPERVISOR" }.uppercase(Locale.ROOT)}*")
        sb.appendLine("Periode/Tanggal : $dateLabel")
        if (config.bossName.isNotBlank()) {
            sb.appendLine("Kepada Yth.     : ${config.bossName.trim()}")
        }
        if (config.supervisorName.isNotBlank()) {
            sb.appendLine("Supervisor      : ${config.supervisorName.trim()}")
        }
        sb.appendLine("Dibuat          : $nowStamp")
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━━")

        val doneCount = activities.count { DailyActivityResultStatus.fromCode(it.resultStatus) == DailyActivityResultStatus.SELESAI }
        val followCount = activities.count { DailyActivityResultStatus.fromCode(it.resultStatus) == DailyActivityResultStatus.TINDAK_LANJUT }
        val totalPhotos = activities.sumOf { DailyActivityAnalytics.existingPhotoPaths(it).size }
        val totalBillTarget = activities.sumOf { it.billingTargetAmount.coerceAtLeast(0.0) }
        val totalBillCollected = activities.sumOf { it.billingCollectedAmount.coerceAtLeast(0.0) }

        sb.appendLine("*RINGKASAN HARIAN*")
        sb.appendLine("• Total Aktivitas : ${activities.size} kegiatan ($doneCount selesai, $followCount follow-up)")
        if (totalPhotos > 0) {
            sb.appendLine("• Bukti Foto      : $totalPhotos foto terlampir")
        }
        if (totalBillTarget > 0.0 || totalBillCollected > 0.0) {
            val pct = if (totalBillTarget > 0.0) " (${M245Formatters.pct(totalBillCollected / totalBillTarget * 100.0)})" else ""
            sb.appendLine("• Tagih Tagihan   : ${M245Formatters.fullRp(totalBillCollected)} / ${M245Formatters.fullRp(totalBillTarget)}$pct")
        }

        val catCounts = activities.groupingBy { it.categoryLabel.ifBlank { it.categoryCode } }.eachCount()
        if (catCounts.isNotEmpty()) {
            val breakdown = catCounts.entries.joinToString(" | ") { "${it.key}: ${it.value}" }
            sb.appendLine("• Kategori        : $breakdown")
        }
        sb.appendLine()
        sb.appendLine("*RINCIAN AKTIVITAS*")

        activities.forEachIndexed { idx, act ->
            val timePart = if (act.activityTime.isNotBlank()) " · ${act.activityTime}" else ""
            val statusLabel = DailyActivityResultStatus.fromCode(act.resultStatus).label
            val photoCount = DailyActivityAnalytics.existingPhotoPaths(act).size
            sb.appendLine("${idx + 1}. *[${act.categoryLabel.ifBlank { act.categoryCode }}] ${act.title}*")
            sb.appendLine("   Waktu   : ${DailyActivityAnalytics.formatDateIndo(act.activityDate)}$timePart ($statusLabel)")

            val contextParts = buildList {
                if (act.salesman.isNotBlank()) add("Sales: ${act.salesman}")
                val toko = DailyActivityAnalytics.formatOutletWithChannel(act.outletName, act.outletChannel)
                if (toko.isNotBlank()) add("Toko: $toko")
                if (act.rayon.isNotBlank()) add("Rayon: ${act.rayon}")
            }
            if (contextParts.isNotEmpty()) {
                sb.appendLine("   Konteks : ${contextParts.joinToString(" | ")}")
            }
            if (act.billingTargetAmount > 0.0 || act.billingCollectedAmount > 0.0) {
                val bStatus = DailyActivityBillingStatus.fromCode(act.billingStatus)?.label?.let { " [$it]" }.orEmpty()
                sb.appendLine(
                    "   Tagihan : Tertagih ${M245Formatters.fullRp(act.billingCollectedAmount)} / Target ${M245Formatters.fullRp(act.billingTargetAmount)}$bStatus"
                )
            }
            if (act.details.isNotBlank()) {
                sb.appendLine("   Rincian : ${act.details.trim()}")
            }
            val orders = DailyActivityAnalytics.parseOrderItems(act.orderItemsJson)
            if (orders.isNotEmpty()) {
                val outcome = act.resultOutcome.ifBlank { "Order" }
                sb.appendLine("   Hasil   : $outcome")
                orders.forEach { item -> sb.appendLine("             • ${item.formatLine()}") }
                if (act.resultText.isNotBlank() && !act.resultText.trim().equals(outcome, ignoreCase = true)) {
                    sb.appendLine("             (${act.resultText.trim()})")
                }
            } else {
                val hasilMerged = listOf(act.resultOutcome.trim(), act.resultText.trim())
                    .filter { it.isNotBlank() }
                    .distinctBy { it.lowercase(Locale.ROOT) }
                    .joinToString(" — ")
                    .ifBlank { "—" }
                sb.appendLine("   Hasil   : $hasilMerged")
            }
            if (act.gpsLat != null && act.gpsLng != null) {
                val locTxt = act.gpsAddress.ifBlank { DailyLocationHelper.formatCoordinates(act.gpsLat, act.gpsLng) }
                sb.appendLine("   GPS     : $locTxt (${DailyLocationHelper.googleMapsUrl(act.gpsLat, act.gpsLng)})")
            }
            if (photoCount > 0) {
                sb.appendLine("   Bukti   : $photoCount foto dokumentasi")
            }
            sb.appendLine()
        }

        if (config.closingNote.isNotBlank()) {
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━━━")
            sb.appendLine("*CATATAN SUPERVISOR*")
            sb.appendLine(config.closingNote.trim())
            sb.appendLine()
        }
        sb.append("_Dikirim via M245 Sales Intelligence_")
        return sb.toString().trim()
    }

    fun renderPdfReport(
        outFile: File,
        activities: List<DailyActivityEntity>,
        config: DailyActivityShareConfig
    ): File {
        outFile.parentFile?.mkdirs()
        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2f

        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun newPage() {
            drawPdfFooter(canvas, pageWidth, pageHeight, pageNum)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            y = margin
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                newPage()
            }
        }

        canvas.drawColor(Color.WHITE)

        // Header banner
        val bannerRect = RectF(margin, y, pageWidth - margin, y + 76f)
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimary }
        canvas.drawRoundRect(bannerRect, 10f, 10f, bannerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8F3DC")
            textSize = 9.5f
        }
        val dateLabel = config.dateScopeLabel.ifBlank { DailyActivityAnalytics.formatDateIndo(DailyActivityAnalytics.todayIso()) }
        canvas.drawText(
            config.reportTitle.ifBlank { "Laporan Daily Activity Supervisor" },
            margin + 16f,
            y + 27f,
            titlePaint
        )
        val metaLine = buildList {
            add("Tanggal: $dateLabel")
            if (config.supervisorName.isNotBlank()) add("SPV: ${config.supervisorName.trim()}")
            if (config.bossName.isNotBlank()) add("Kepada: ${config.bossName.trim()}")
        }.joinToString("  •  ")
        canvas.drawText(truncateToWidth(metaLine, subPaint, contentWidth - 32f), margin + 16f, y + 46f, subPaint)
        val stamp = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date())
        canvas.drawText("M245 Sales Intelligence  •  Dicetak $stamp", margin + 16f, y + 62f, subPaint)
        y += 88f

        // Summary KPI boxes (4 across)
        val doneCount = activities.count { DailyActivityResultStatus.fromCode(it.resultStatus) == DailyActivityResultStatus.SELESAI }
        val totalPhotos = activities.sumOf { DailyActivityAnalytics.existingPhotoPaths(it).size }
        val totalBillCollected = activities.sumOf { it.billingCollectedAmount.coerceAtLeast(0.0) }
        val kpis = listOf(
            "TOTAL AKTIVITAS" to "${activities.size} kegiatan",
            "SELESAI" to "$doneCount / ${activities.size}",
            "BUKTI FOTO" to "$totalPhotos foto",
            "TAGIHAN TERTAGIH" to if (totalBillCollected > 0.0) M245Formatters.compactRp(totalBillCollected) else "Rp 0"
        )
        val boxGap = 8f
        val boxW = (contentWidth - boxGap * 3f) / 4f
        val boxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorBg }
        val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorBorder
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val kpiValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        kpis.forEachIndexed { idx, (label, value) ->
            val left = margin + idx * (boxW + boxGap)
            val rect = RectF(left, y, left + boxW, y + 44f)
            canvas.drawRoundRect(rect, 7f, 7f, boxBg)
            canvas.drawRoundRect(rect, 7f, 7f, boxBorder)
            canvas.drawText(label, left + 9f, y + 16f, kpiLabelPaint)
            canvas.drawText(truncateToWidth(value, kpiValPaint, boxW - 18f), left + 9f, y + 34f, kpiValPaint)
        }
        y += 56f

        // Section heading
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("RINCIAN DAILY ACTIVITY (${activities.size})", margin, y + 10f, secPaint)
        y += 20f

        val cardTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 9f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val smallMutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 8.2f
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val photoEvidenceEntries = mutableListOf<Pair<String, String>>() // caption to path

        activities.forEachIndexed { idx, act ->
            val innerW = contentWidth - 22f
            val titleLines = wrapText("${idx + 1}. ${act.title}", cardTitlePaint, innerW - 95f)
            val contextStr = buildList {
                if (act.salesman.isNotBlank()) add("Salesman: ${act.salesman}")
                val toko = DailyActivityAnalytics.formatOutletWithChannel(act.outletName, act.outletChannel)
                if (toko.isNotBlank()) add("Toko: $toko")
                if (act.rayon.isNotBlank()) add("Rayon: ${act.rayon}")
                if (act.billingTargetAmount > 0.0 || act.billingCollectedAmount > 0.0) {
                    val bSt = DailyActivityBillingStatus.fromCode(act.billingStatus)?.label?.let { " ($it)" }.orEmpty()
                    add("Tagihan: ${M245Formatters.fullRp(act.billingCollectedAmount)} / ${M245Formatters.fullRp(act.billingTargetAmount)}$bSt")
                }
                if (act.gpsLat != null && act.gpsLng != null) {
                    add("GPS: ${DailyLocationHelper.formatCoordinates(act.gpsLat, act.gpsLng)}")
                }
            }.joinToString("  •  ")
            val contextLines = if (contextStr.isNotBlank()) wrapText(contextStr, smallMutedPaint, innerW) else emptyList()
            val detailLines = wrapText("Rincian: ${act.details.trim().ifBlank { "—" }}", bodyPaint, innerW)
            val orders = DailyActivityAnalytics.parseOrderItems(act.orderItemsJson)
            val resultSummary = if (orders.isNotEmpty()) {
                val head = act.resultOutcome.ifBlank { "Order" }
                "$head — ${orders.joinToString(", ") { it.formatLine() }}" +
                    (act.resultText.trim().takeIf { it.isNotBlank() && !it.equals(head, ignoreCase = true) }?.let { " ($it)" }.orEmpty())
            } else {
                listOf(act.resultOutcome.trim(), act.resultText.trim())
                    .filter { it.isNotBlank() }
                    .distinctBy { it.lowercase(Locale.ROOT) }
                    .joinToString(" — ")
                    .ifBlank { "—" }
            }
            val resultLines = wrapText("Hasil: $resultSummary", boldBodyPaint, innerW)
            val actPhotos = DailyActivityAnalytics.existingPhotoPaths(act)
            actPhotos.forEachIndexed { pIdx, p ->
                photoEvidenceEntries.add("${idx + 1}. ${act.title} (Foto ${pIdx + 1})" to p)
            }

            val cardHeight = 20f +
                (titleLines.size * 13f) +
                13f +
                (contextLines.size * 11.5f) +
                (detailLines.size * 12.5f) +
                (resultLines.size * 12.5f) +
                16f

            ensureSpace(cardHeight + 8f)

            val cardRect = RectF(margin, y, pageWidth - margin, y + cardHeight)
            val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorCard }
            canvas.drawRoundRect(cardRect, 8f, 8f, cardFill)
            canvas.drawRoundRect(cardRect, 8f, 8f, boxBorder)

            // Left accent stripe
            val accentColor = categoryAccentColor(act.categoryCode)
            val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
            canvas.drawRoundRect(RectF(margin, y, margin + 4.5f, y + cardHeight), 3f, 3f, stripePaint)

            // Category pill top-right
            val catLabel = act.categoryLabel.ifBlank { act.categoryCode }.uppercase(Locale.ROOT)
            val pillW = min(115f, badgeTextPaint.measureText(catLabel) + 14f)
            val pillRect = RectF(pageWidth - margin - pillW - 10f, y + 9f, pageWidth - margin - 10f, y + 23f)
            canvas.drawRoundRect(pillRect, 99f, 99f, stripePaint)
            canvas.drawText(
                truncateToWidth(catLabel, badgeTextPaint, pillW - 10f),
                pillRect.left + 7f,
                pillRect.top + 10.2f,
                badgeTextPaint
            )

            var cy = y + 19f
            titleLines.forEach { line ->
                canvas.drawText(line, margin + 12f, cy, cardTitlePaint)
                cy += 13f
            }
            val statusStr = DailyActivityResultStatus.fromCode(act.resultStatus).label
            val timeStr = if (act.activityTime.isNotBlank()) " · ${act.activityTime}" else ""
            val photoBadge = if (actPhotos.isNotEmpty()) "  •  ${actPhotos.size} foto bukti" else ""
            canvas.drawText(
                "${DailyActivityAnalytics.formatDateIndo(act.activityDate)}$timeStr  •  Status: $statusStr$photoBadge",
                margin + 12f,
                cy,
                smallMutedPaint
            )
            cy += 13f

            contextLines.forEach { line ->
                canvas.drawText(line, margin + 12f, cy, smallMutedPaint)
                cy += 11.5f
            }
            cy += 2f
            detailLines.forEach { line ->
                canvas.drawText(line, margin + 12f, cy, bodyPaint)
                cy += 12.5f
            }
            cy += 2f
            resultLines.forEach { line ->
                canvas.drawText(line, margin + 12f, cy, boldBodyPaint)
                cy += 12.5f
            }

            y += cardHeight + 8f
        }

        // Closing note if provided
        if (config.closingNote.isNotBlank()) {
            val noteLines = wrapText(config.closingNote.trim(), bodyPaint, contentWidth - 24f)
            val noteH = 26f + noteLines.size * 13f
            ensureSpace(noteH + 10f)
            val noteRect = RectF(margin, y, pageWidth - margin, y + noteH)
            canvas.drawRoundRect(noteRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimarySoft })
            canvas.drawText("CATATAN SUPERVISOR", margin + 12f, y + 16f, boldBodyPaint)
            var ny = y + 30f
            noteLines.forEach { line ->
                canvas.drawText(line, margin + 12f, ny, bodyPaint)
                ny += 13f
            }
            y += noteH + 12f
        }

        // Photo Evidence Grid Section
        if (config.includePhotos && photoEvidenceEntries.isNotEmpty()) {
            ensureSpace(190f)
            y += 4f
            canvas.drawText("LAMPIRAN BUKTI FOTO (${photoEvidenceEntries.size})", margin, y + 10f, secPaint)
            y += 20f

            val gap = 12f
            val colW = (contentWidth - gap) / 2f
            val imgH = 148f
            val cellH = imgH + 26f

            var colIdx = 0
            photoEvidenceEntries.forEach { (caption, path) ->
                if (colIdx == 0) {
                    ensureSpace(cellH + 10f)
                }
                val left = margin + colIdx * (colW + gap)
                val cellRect = RectF(left, y, left + colW, y + cellH)
                canvas.drawRoundRect(cellRect, 8f, 8f, boxBg)
                canvas.drawRoundRect(cellRect, 8f, 8f, boxBorder)

                val bmp = decodeSampledBitmap(path, 640, 480)
                if (bmp != null) {
                    val imgRect = RectF(left + 6f, y + 6f, left + colW - 6f, y + 6f + imgH)
                    drawCenterCropBitmap(canvas, bmp, imgRect)
                    bmp.recycle()
                }
                canvas.drawText(
                    truncateToWidth(caption, smallMutedPaint, colW - 14f),
                    left + 8f,
                    y + imgH + 19f,
                    smallMutedPaint
                )

                if (colIdx == 1) {
                    colIdx = 0
                    y += cellH + 10f
                } else {
                    colIdx = 1
                }
            }
            if (colIdx == 1) {
                y += cellH + 10f
            }
        }

        drawPdfFooter(canvas, pageWidth, pageHeight, pageNum)
        pdf.finishPage(page)
        FileOutputStream(outFile).use { fos ->
            pdf.writeTo(fos)
        }
        pdf.close()
        return outFile
    }

    fun renderPngReportCard(
        outFile: File,
        activities: List<DailyActivityEntity>,
        config: DailyActivityShareConfig
    ): File {
        outFile.parentFile?.mkdirs()
        val width = 1080
        val pad = 42f
        val contentW = width - pad * 2f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8F3DC")
            textSize = 21f
        }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cardTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 20f
        }
        val resultPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 18f
        }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val shownActivities = activities.take(12)
        val photoPaths = if (config.includePhotos) collectExistingPhotoPaths(shownActivities).take(6) else emptyList()

        // Pre-measure blocks to compute exact height
        data class MeasuredCard(
            val act: DailyActivityEntity,
            val titleLines: List<String>,
            val contextLines: List<String>,
            val detailLines: List<String>,
            val resultLines: List<String>,
            val height: Float
        )

        val measuredCards = shownActivities.mapIndexed { idx, act ->
            val innerW = contentW - 44f
            val tLines = wrapText("${idx + 1}. ${act.title}", cardTitlePaint, innerW - 190f)
            val ctxStr = buildList {
                if (act.salesman.isNotBlank()) add("Sales: ${act.salesman}")
                if (act.outletName.isNotBlank()) add("Outlet: ${act.outletName}")
                if (act.rayon.isNotBlank()) add("Rayon: ${act.rayon}")
                if (act.billingTargetAmount > 0.0 || act.billingCollectedAmount > 0.0) {
                    add("Tagihan: ${M245Formatters.compactRp(act.billingCollectedAmount)} / ${M245Formatters.compactRp(act.billingTargetAmount)}")
                }
            }.joinToString("  •  ")
            val cLines = if (ctxStr.isNotBlank()) wrapText(ctxStr, mutedPaint, innerW) else emptyList()
            val dLines = wrapText("Rincian: ${act.details.trim().ifBlank { "—" }}", bodyPaint, innerW).take(3)
            val rLines = wrapText("Hasil: ${act.resultText.trim().ifBlank { "—" }}", resultPaint, innerW).take(3)
            val h = 36f +
                tLines.size * 29f +
                24f +
                cLines.size * 24f +
                dLines.size * 27f +
                rLines.size * 27f +
                28f
            MeasuredCard(act, tLines, cLines, dLines, rLines, h)
        }

        val noteLines = if (config.closingNote.isNotBlank()) {
            wrapText(config.closingNote.trim(), bodyPaint, contentW - 44f).take(4)
        } else emptyList()

        val photoRows = if (photoPaths.isNotEmpty()) ceil(photoPaths.size / 3.0).toInt() else 0
        val photoSectionH = if (photoRows > 0) 48f + photoRows * 220f else 0f
        val noteSectionH = if (noteLines.isNotEmpty()) 58f + noteLines.size * 27f + 24f else 0f
        val overflowNoteH = if (activities.size > shownActivities.size) 36f else 0f

        val totalHeight = (
            pad + // top
                172f + // header banner
                24f +
                104f + // KPI row
                36f +
                34f + // section title
                measuredCards.sumOf { (it.height + 16f).toDouble() }.toFloat() +
                overflowNoteH +
                noteSectionH +
                photoSectionH +
                66f // footer
            ).toInt().coerceIn(720, 4400)

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(colorBg)

        var y = pad

        // Banner
        val bannerRect = RectF(pad, y, width - pad, y + 162f)
        canvas.drawRoundRect(bannerRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimary })
        val dateLabel = config.dateScopeLabel.ifBlank { DailyActivityAnalytics.formatDateIndo(DailyActivityAnalytics.todayIso()) }
        canvas.drawText(
            truncateToWidth(config.reportTitle.ifBlank { "Daily Activity Supervisor" }, titlePaint, contentW - 48f),
            pad + 26f,
            y + 56f,
            titlePaint
        )
        val meta1 = buildList {
            add("Tanggal: $dateLabel")
            if (config.supervisorName.isNotBlank()) add("SPV: ${config.supervisorName.trim()}")
        }.joinToString("  •  ")
        canvas.drawText(truncateToWidth(meta1, subPaint, contentW - 48f), pad + 26f, y + 96f, subPaint)
        val meta2 = buildList {
            if (config.bossName.isNotBlank()) add("Kepada Yth: ${config.bossName.trim()}")
            add("M245 Sales Intelligence")
        }.joinToString("  •  ")
        canvas.drawText(truncateToWidth(meta2, subPaint, contentW - 48f), pad + 26f, y + 132f, subPaint)
        y += 186f

        // KPI Row
        val doneCount = activities.count { DailyActivityResultStatus.fromCode(it.resultStatus) == DailyActivityResultStatus.SELESAI }
        val totalPhotos = activities.sumOf { DailyActivityAnalytics.existingPhotoPaths(it).size }
        val totalBillCollected = activities.sumOf { it.billingCollectedAmount.coerceAtLeast(0.0) }
        val kpis = listOf(
            "AKTIVITAS" to "${activities.size} keg",
            "SELESAI" to "$doneCount / ${activities.size}",
            "BUKTI FOTO" to "$totalPhotos foto",
            "TERTAGIH" to if (totalBillCollected > 0.0) M245Formatters.compactRp(totalBillCollected) else "Rp 0"
        )
        val kGap = 14f
        val kW = (contentW - kGap * 3f) / 4f
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorCard }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorBorder
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val kLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val kValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        kpis.forEachIndexed { idx, (label, value) ->
            val left = pad + idx * (kW + kGap)
            val rect = RectF(left, y, left + kW, y + 96f)
            canvas.drawRoundRect(rect, 16f, 16f, cardFill)
            canvas.drawRoundRect(rect, 16f, 16f, borderPaint)
            canvas.drawText(label, left + 18f, y + 34f, kLabelPaint)
            canvas.drawText(truncateToWidth(value, kValPaint, kW - 32f), left + 18f, y + 74f, kValPaint)
        }
        y += 126f

        canvas.drawText("RINCIAN AKTIVITAS HARIAN", pad, y + 18f, secPaint)
        y += 38f

        measuredCards.forEach { card ->
            if (y + card.height > totalHeight - 80f) return@forEach
            val rect = RectF(pad, y, width - pad, y + card.height)
            canvas.drawRoundRect(rect, 18f, 18f, cardFill)
            canvas.drawRoundRect(rect, 18f, 18f, borderPaint)

            val accent = categoryAccentColor(card.act.categoryCode)
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
            canvas.drawRoundRect(RectF(pad, y, pad + 9f, y + card.height), 5f, 5f, accentPaint)

            // Category pill
            val catText = card.act.categoryLabel.ifBlank { card.act.categoryCode }.uppercase(Locale.ROOT)
            val pillW = min(210f, badgePaint.measureText(catText) + 28f)
            val pillRect = RectF(width - pad - pillW - 18f, y + 18f, width - pad - 18f, y + 48f)
            canvas.drawRoundRect(pillRect, 99f, 99f, accentPaint)
            canvas.drawText(
                truncateToWidth(catText, badgePaint, pillW - 20f),
                pillRect.left + 14f,
                pillRect.top + 21f,
                badgePaint
            )

            var cy = y + 40f
            card.titleLines.forEach { line ->
                canvas.drawText(line, pad + 24f, cy, cardTitlePaint)
                cy += 29f
            }
            val timePart = if (card.act.activityTime.isNotBlank()) " · ${card.act.activityTime}" else ""
            val stLabel = DailyActivityResultStatus.fromCode(card.act.resultStatus).label
            val pCount = DailyActivityAnalytics.existingPhotoPaths(card.act).size
            val pText = if (pCount > 0) "  •  $pCount foto" else ""
            canvas.drawText(
                "${DailyActivityAnalytics.formatDateIndo(card.act.activityDate)}$timePart  •  $stLabel$pText",
                pad + 24f,
                cy,
                mutedPaint
            )
            cy += 26f
            card.contextLines.forEach { line ->
                canvas.drawText(line, pad + 24f, cy, mutedPaint)
                cy += 24f
            }
            cy += 4f
            card.detailLines.forEach { line ->
                canvas.drawText(line, pad + 24f, cy, bodyPaint)
                cy += 27f
            }
            cy += 4f
            card.resultLines.forEach { line ->
                canvas.drawText(line, pad + 24f, cy, resultPaint)
                cy += 27f
            }
            y += card.height + 16f
        }

        if (activities.size > shownActivities.size) {
            canvas.drawText(
                "+ ${activities.size - shownActivities.size} aktivitas lainnya (gunakan format PDF untuk laporan penuh)",
                pad,
                y + 18f,
                mutedPaint
            )
            y += 36f
        }

        if (noteLines.isNotEmpty() && y + noteSectionH < totalHeight - 50f) {
            val noteRect = RectF(pad, y, width - pad, y + 48f + noteLines.size * 27f)
            canvas.drawRoundRect(noteRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimarySoft })
            canvas.drawText("CATATAN SUPERVISOR", pad + 22f, y + 32f, resultPaint)
            var ny = y + 62f
            noteLines.forEach { line ->
                canvas.drawText(line, pad + 22f, ny, bodyPaint)
                ny += 27f
            }
            y += noteSectionH
        }

        if (photoPaths.isNotEmpty() && y + 230f < totalHeight - 40f) {
            canvas.drawText("DOKUMENTASI BUKTI FOTO (${photoPaths.size})", pad, y + 20f, secPaint)
            y += 38f
            val pGap = 14f
            val cellW = (contentW - pGap * 2f) / 3f
            val cellH = 200f
            photoPaths.forEachIndexed { idx, path ->
                val col = idx % 3
                val row = idx / 3
                val left = pad + col * (cellW + pGap)
                val top = y + row * (cellH + pGap)
                if (top + cellH > totalHeight - 44f) return@forEachIndexed
                val imgRect = RectF(left, top, left + cellW, top + cellH)
                canvas.drawRoundRect(imgRect, 14f, 14f, cardFill)
                val bmp = decodeSampledBitmap(path, 420, 320)
                if (bmp != null) {
                    drawCenterCropBitmap(canvas, bmp, RectF(left + 4f, top + 4f, left + cellW - 4f, top + cellH - 4f))
                    bmp.recycle()
                }
                canvas.drawRoundRect(imgRect, 14f, 14f, borderPaint)
            }
        }

        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 17f
        }
        val stamp = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        canvas.drawText("M245 Sales Intelligence  •  Daily Activity Supervisor  •  $stamp", pad, totalHeight - 24f, footPaint)

        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bitmap.recycle()
        return outFile
    }

    private fun categoryAccentColor(categoryCode: String): Int = when (categoryCode.uppercase(Locale.ROOT)) {
        BuiltInDailyActivityCategory.DATA.code -> colorInfo
        BuiltInDailyActivityCategory.TRAINING_CALL.code -> colorPurple
        BuiltInDailyActivityCategory.SUPERVISOR_CALL.code -> colorPrimary
        BuiltInDailyActivityCategory.TAGIH_TAGIHAN.code -> colorWarning
        else -> colorPositive
    }

    private fun drawPdfFooter(canvas: Canvas, pageWidth: Int, pageHeight: Int, pageNum: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 8f
        }
        canvas.drawText("M245 Sales Intelligence — Laporan Daily Activity Supervisor", 32f, pageHeight - 16f, p)
        val rightTxt = "Halaman $pageNum"
        canvas.drawText(rightTxt, pageWidth - 32f - p.measureText(rightTxt), pageHeight - 16f, p)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return emptyList()
        val lines = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return@forEach
            var current = StringBuilder()
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) lines.add(current.toString())
                    current = StringBuilder(truncateToWidth(word, paint, maxWidth))
                }
            }
            if (current.isNotEmpty()) lines.add(current.toString())
        }
        return lines
    }

    private fun truncateToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, max(1, end)) + "…"
    }

    private fun decodeSampledBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        return runCatching {
            val file = File(path)
            if (!file.exists() || file.length() == 0L) return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            var inSampleSize = 1
            if (opts.outHeight > reqHeight || opts.outWidth > reqWidth) {
                val halfH = opts.outHeight / 2
                val halfW = opts.outWidth / 2
                while ((halfH / inSampleSize) >= reqHeight && (halfW / inSampleSize) >= reqWidth) {
                    inSampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            BitmapFactory.decodeFile(path, decodeOpts)
        }.getOrNull()
    }

    private fun drawCenterCropBitmap(canvas: Canvas, bmp: Bitmap, dst: RectF) {
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        val dw = dst.width()
        val dh = dst.height()
        if (bw <= 0f || bh <= 0f || dw <= 0f || dh <= 0f) return
        val dstRatio = dw / dh
        val bmpRatio = bw / bh
        val srcRect = if (bmpRatio > dstRatio) {
            val targetW = (bh * dstRatio).toInt().coerceAtLeast(1)
            val left = ((bmp.width - targetW) / 2).coerceAtLeast(0)
            Rect(left, 0, (left + targetW).coerceAtMost(bmp.width), bmp.height)
        } else {
            val targetH = (bw / dstRatio).toInt().coerceAtLeast(1)
            val top = ((bmp.height - targetH) / 2).coerceAtLeast(0)
            Rect(0, top, bmp.width, (top + targetH).coerceAtMost(bmp.height))
        }
        canvas.drawBitmap(bmp, srcRect, dst, Paint(Paint.FILTER_BITMAP_FLAG))
    }
}
