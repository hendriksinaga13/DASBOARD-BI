package com.example.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * High-Resolution (1440px) 3-Column Salesman Daily Target Poster Renderer
 * Styled in M245 signature Forest Slate (#1F4E46) & Warm Linen (#F6F4EF).
 */
object SalesmanDailyTargetPosterRenderer {

    private const val CANVAS_WIDTH = 1440
    private const val OUTER_PAD = 34f
    private const val COL_GAP = 18f
    private const val ROW_GAP = 16f
    private const val MAX_RENDER_OUTLETS = 60

    // M245 Forest Slate & Warm Linen Palette
    private val linenCanvasBg = Color.parseColor("#F6F4EF")
    private val cardIvoryBg = Color.parseColor("#FFFDF9")
    private val cardBorder = Color.parseColor("#D8D2C5")
    private val forestDark = Color.parseColor("#14352F")
    private val forestPrimary = Color.parseColor("#1F4E46")
    private val forestMid = Color.parseColor("#2A6359")
    private val inkPrimary = Color.parseColor("#152420")
    private val inkSecondary = Color.parseColor("#475550")
    private val inkMuted = Color.parseColor("#64746E")
    private val pillBlue = Color.parseColor("#2563EB")
    private val pillTeal = Color.parseColor("#0F766E")
    private val pillAmber = Color.parseColor("#D97706")
    private val oaActiveBg = Color.parseColor("#E3F2EC")
    private val oaActiveInk = Color.parseColor("#1F4E46")
    private val oaZeroBg = Color.parseColor("#FDECE8")
    private val oaZeroInk = Color.parseColor("#B91C1C")
    private val gapNegativeInk = Color.parseColor("#C53030")
    private val gapPositiveInk = Color.parseColor("#15803D")

    fun renderPosterPng(
        outputDir: File,
        payload: SalesmanDailyTargetPayload,
        supervisorNote: String = ""
    ): File {
        outputDir.mkdirs()

        val visibleOutlets = payload.outlets.take(MAX_RENDER_OUTLETS)
        val overflowCount = max(0, payload.outlets.size - visibleOutlets.size)

        // Layout heights
        val headerH = if (payload.rayonFilter.isNotBlank()) 174f else 150f
        val maxSummaryRows = maxOf(
            payload.focusNotYetList.size,
            payload.nplNotYetList.size,
            payload.programNotYetList.size,
            1
        ).coerceAtMost(8)
        val summaryCardH = 54f + maxSummaryRows * 32f + 18f
        val sectionBarH = 56f
        val outletCardH = 178f
        val rowsCount = if (visibleOutlets.isEmpty()) 1 else ceil(visibleOutlets.size / 3.0).toInt()
        val gridH = rowsCount * outletCardH + max(0, rowsCount - 1) * ROW_GAP
        val overflowBannerH = if (overflowCount > 0) 44f else 0f
        val noteBannerH = if (supervisorNote.isNotBlank()) 54f else 0f
        val footerH = 48f

        val totalHeight = (
            headerH +
                22f + summaryCardH +
                22f + sectionBarH +
                18f + gridH +
                (if (overflowBannerH > 0f) 14f + overflowBannerH else 0f) +
                (if (noteBannerH > 0f) 14f + noteBannerH else 0f) +
                24f + footerH
            ).toInt().coerceIn(720, 4600)

        val bitmap = Bitmap.createBitmap(CANVAS_WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(linenCanvasBg)

        // 1. Top Forest Slate Banner
        drawHeaderBanner(canvas, payload, headerH)

        // 2. 3 Summary Cards (Produk Fokus - Toko Belum Order | NPL | Program Berjalan)
        var cursorY = headerH + 22f
        val cardW = (CANVAS_WIDTH - OUTER_PAD * 2f - COL_GAP * 2f) / 3f
        drawSummaryCard(
            canvas = canvas,
            rect = RectF(OUTER_PAD, cursorY, OUTER_PAD + cardW, cursorY + summaryCardH),
            title = "Produk Fokus - Toko Belum Order",
            items = payload.focusNotYetList,
            emptyText = "Belum ada aturan Produk Fokus aktif"
        )
        drawSummaryCard(
            canvas = canvas,
            rect = RectF(OUTER_PAD + cardW + COL_GAP, cursorY, OUTER_PAD + cardW * 2f + COL_GAP, cursorY + summaryCardH),
            title = "NPL",
            items = payload.nplNotYetList,
            emptyText = "Belum ada aturan NPL aktif"
        )
        drawSummaryCard(
            canvas = canvas,
            rect = RectF(OUTER_PAD + (cardW + COL_GAP) * 2f, cursorY, CANVAS_WIDTH - OUTER_PAD, cursorY + summaryCardH),
            title = "Program Berjalan",
            items = payload.programNotYetList,
            emptyText = "Belum ada aturan Program aktif"
        )

        // 3. Section Bar: RINCIAN PER OUTLET (X TOKO) + summary pills
        cursorY += summaryCardH + 22f
        drawSectionDividerBar(
            canvas = canvas,
            rect = RectF(OUTER_PAD, cursorY, CANVAS_WIDTH - OUTER_PAD, cursorY + sectionBarH),
            payload = payload
        )

        // 4. 3-Column Outlet Cards Grid
        cursorY += sectionBarH + 18f
        if (visibleOutlets.isEmpty()) {
            drawEmptyOutletPlaceholder(
                canvas = canvas,
                rect = RectF(OUTER_PAD, cursorY, CANVAS_WIDTH - OUTER_PAD, cursorY + outletCardH),
                payload = payload
            )
            cursorY += outletCardH
        } else {
            visibleOutlets.forEachIndexed { idx, outlet ->
                val col = idx % 3
                val row = idx / 3
                val left = OUTER_PAD + col * (cardW + COL_GAP)
                val top = cursorY + row * (outletCardH + ROW_GAP)
                drawOutletCard(
                    canvas = canvas,
                    rect = RectF(left, top, left + cardW, top + outletCardH),
                    outlet = outlet
                )
            }
            cursorY += gridH
        }

        // Optional overflow notice
        if (overflowCount > 0) {
            cursorY += 14f
            val ovRect = RectF(OUTER_PAD, cursorY, CANVAS_WIDTH - OUTER_PAD, cursorY + overflowBannerH)
            canvas.drawRoundRect(ovRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = oaActiveBg })
            val ovPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = forestPrimary
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                "+ $overflowCount outlet lainnya termasuk dalam daftar kunjungan (filter Rayon untuk rincian lebih fokus)",
                ovRect.centerX(),
                ovRect.centerY() + 7f,
                ovPaint
            )
            cursorY += overflowBannerH
        }

        // Optional supervisor note strip
        if (supervisorNote.isNotBlank()) {
            cursorY += 14f
            val noteRect = RectF(OUTER_PAD, cursorY, CANVAS_WIDTH - OUTER_PAD, cursorY + noteBannerH)
            canvas.drawRoundRect(noteRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF3C7") })
            canvas.drawRoundRect(
                noteRect,
                10f,
                10f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#F59E0B")
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f
                }
            )
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#78350F")
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val cleanNote = "ARAHAN SUPERVISOR: ${supervisorNote.trim().replace("\n", " ")}"
            canvas.drawText(
                truncateToWidth(cleanNote, notePaint, noteRect.width() - 32f),
                noteRect.left + 16f,
                noteRect.centerY() + 7f,
                notePaint
            )
            cursorY += noteBannerH
        }

        // 5. Bottom Forest Slate Footer Bar
        val footerTop = (totalHeight - footerH).coerceAtLeast(cursorY + 20f)
        drawFooterBar(
            canvas = canvas,
            rect = RectF(0f, footerTop, CANVAS_WIDTH.toFloat(), totalHeight.toFloat()),
            payload = payload
        )

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val slugSm = payload.salesmanName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').take(24)
            .ifBlank { "salesman" }
        val slugRayon = if (payload.rayonFilter.isNotBlank()) {
            "_" + payload.rayonFilter.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').take(16)
        } else {
            ""
        }
        val outFile = File(outputDir, "target_harian_${slugSm}${slugRayon}_$stamp.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bitmap.recycle()
        return outFile
    }

    fun buildWhatsAppCaption(
        payload: SalesmanDailyTargetPayload,
        supervisorNote: String = ""
    ): String {
        val sb = StringBuilder()
        val smUpper = payload.salesmanName.uppercase(Locale.ROOT)
        sb.append("*TARGET ").append(smUpper).append(" HARI INI*\n")
        if (payload.rayonFilter.isNotBlank()) {
            sb.append("Rayon: *").append(payload.rayonFilter).append("* · ")
        }
        sb.append(payload.generatedDateLabel).append(" (").append(payload.periodLabel).append(")\n")
        sb.append("• Call Kunjungan: *").append(payload.callOutletCount).append(" Toko* (OA: ")
            .append(payload.oaCount).append(")\n")
        sb.append("• Target EC: *").append(formatTargetEc(payload.targetEc)).append("*\n")
        sb.append("• Target Omset: *").append(M245Formatters.fullRp(payload.targetOmsetRp)).append("*\n")
        if (payload.focusNotYetList.isNotEmpty()) {
            val topFocus = payload.focusNotYetList.take(3).joinToString(", ") { "${it.ruleName} (${it.notOrderedCount} blm)" }
            sb.append("• Fokus Belum Order: ").append(topFocus).append("\n")
        }
        if (payload.nplNotYetList.isNotEmpty()) {
            val topNpl = payload.nplNotYetList.take(2).joinToString(", ") { "${it.ruleName} (${it.notOrderedCount} blm)" }
            sb.append("• NPL Belum Order: ").append(topNpl).append("\n")
        }
        if (payload.programNotYetList.isNotEmpty()) {
            val topProg = payload.programNotYetList.take(2).joinToString(", ") { "${it.ruleName} (${it.notOrderedCount} blm)" }
            sb.append("• Program Berjalan: ").append(topProg).append("\n")
        }
        if (supervisorNote.isNotBlank()) {
            sb.append("\n*Arahan Supervisor:*\n").append(supervisorNote.trim()).append("\n")
        }
        sb.append("\nSemangat jualan! _M245 Sales Intelligence_")
        return sb.toString()
    }

    private fun drawHeaderBanner(
        canvas: Canvas,
        payload: SalesmanDailyTargetPayload,
        headerH: Float
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                CANVAS_WIDTH.toFloat(),
                headerH,
                forestDark,
                forestPrimary,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CANVAS_WIDTH.toFloat(), headerH, bgPaint)

        // Subtle linen accent stripe at bottom of header
        canvas.drawRect(
            0f,
            headerH - 4f,
            CANVAS_WIDTH.toFloat(),
            headerH,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C7A76B") }
        )

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val headline = "TARGET ${payload.salesmanName.uppercase(Locale.ROOT)} HARI INI • LAPORAN SALES HARIAN"
        canvas.drawText(
            truncateToWidth(headline, titlePaint, CANVAS_WIDTH - 80f),
            CANVAS_WIDTH / 2f,
            62f,
            titlePaint
        )

        var pillTop = 84f
        if (payload.rayonFilter.isNotBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D1FAE5")
                textSize = 21f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                "RAYON: ${payload.rayonFilter.uppercase(Locale.ROOT)}  •  ${payload.generatedDateLabel.uppercase(Locale.ROOT)}  •  ${payload.periodLabel}",
                CANVAS_WIDTH / 2f,
                94f,
                subPaint
            )
            pillTop = 109f
        }

        // 3 Centered Pills: CALL | TGT EC | TGT OMSET
        val pills = listOf(
            Triple("CALL: ${payload.callOutletCount} TOKO", pillBlue, Color.WHITE),
            Triple("TGT EC: ${formatTargetEc(payload.targetEc)}", pillTeal, Color.WHITE),
            Triple("TGT OMSET: ${M245Formatters.fullRp(payload.targetOmsetRp)}", pillAmber, Color.WHITE)
        )
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pillPadH = 22f
        val pillGap = 16f
        val pillH = 44f
        val widths = pills.map { pillTextPaint.measureText(it.first) + pillPadH * 2f }
        val totalW = widths.sum() + pillGap * (pills.size - 1)
        var px = (CANVAS_WIDTH - totalW) / 2f
        pills.forEachIndexed { i, (label, bg, fg) ->
            val w = widths[i]
            val rect = RectF(px, pillTop, px + w, pillTop + pillH)
            canvas.drawRoundRect(rect, 11f, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
            pillTextPaint.color = fg
            canvas.drawText(label, px + pillPadH, pillTop + 30f, pillTextPaint)
            px += w + pillGap
        }
    }

    private fun drawSummaryCard(
        canvas: Canvas,
        rect: RectF,
        title: String,
        items: List<DailyTargetRuleGapCount>,
        emptyText: String
    ) {
        val radius = 14f
        // Card body
        canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardIvoryBg })

        // Top Forest Slate header bar clipped to card top rounded corners
        val barH = 44f
        val save = canvas.save()
        val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(clip)
        canvas.drawRect(
            rect.left,
            rect.top,
            rect.right,
            rect.top + barH,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = forestMid }
        )
        canvas.restoreToCount(save)

        // Card border
        canvas.drawRoundRect(
            rect,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cardBorder
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
        )

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            truncateToWidth(title, headerPaint, rect.width() - 28f),
            rect.left + 16f,
            rect.top + 30f,
            headerPaint
        )

        val rowLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val rowRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        if (items.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }
            canvas.drawText(
                truncateToWidth(emptyText, emptyPaint, rect.width() - 32f),
                rect.left + 16f,
                rect.top + barH + 34f,
                emptyPaint
            )
            return
        }

        var ry = rect.top + barH + 30f
        items.take(8).forEach { item ->
            val countStr = item.notOrderedCount.toString()
            val countW = rowRightPaint.measureText(countStr)
            val maxNameW = rect.width() - 36f - countW - 12f
            canvas.drawText(
                truncateToWidth(item.ruleName, rowLeftPaint, maxNameW),
                rect.left + 16f,
                ry,
                rowLeftPaint
            )
            canvas.drawText(countStr, rect.right - 16f, ry, rowRightPaint)
            ry += 32f
        }
    }

    private fun drawSectionDividerBar(
        canvas: Canvas,
        rect: RectF,
        payload: SalesmanDailyTargetPayload
    ) {
        canvas.drawRoundRect(
            rect,
            12f,
            12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = forestDark }
        )
        val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val leftTitle = if (payload.rayonFilter.isNotBlank()) {
            "RINCIAN PER OUTLET (${payload.callOutletCount} TOKO · ${payload.rayonFilter.uppercase(Locale.ROOT)})"
        } else {
            "RINCIAN PER OUTLET (${payload.callOutletCount} TOKO)"
        }

        val pills = listOf(
            Triple("CALL: ${payload.callOutletCount} TOKO", pillBlue, Color.WHITE),
            Triple("TGT EC: ${formatTargetEc(payload.targetEc)}", pillTeal, Color.WHITE),
            Triple("TGT OMSET: ${M245Formatters.fullRp(payload.targetOmsetRp)}", pillAmber, Color.WHITE)
        )
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val padH = 14f
        val gap = 10f
        val pillH = 34f
        val pillTop = rect.centerY() - pillH / 2f
        val widths = pills.map { pillPaint.measureText(it.first) + padH * 2f }
        val totalPillsW = widths.sum() + gap * (pills.size - 1)

        val maxLeftW = (rect.width() - totalPillsW - 44f).coerceAtLeast(180f)
        canvas.drawText(
            truncateToWidth(leftTitle, leftPaint, maxLeftW),
            rect.left + 18f,
            rect.centerY() + 8f,
            leftPaint
        )

        var px = rect.right - 16f - totalPillsW
        pills.forEachIndexed { i, (label, bg, fg) ->
            val w = widths[i]
            val pRect = RectF(px, pillTop, px + w, pillTop + pillH)
            canvas.drawRoundRect(pRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
            pillPaint.color = fg
            canvas.drawText(label, px + padH, pillTop + 23.5f, pillPaint)
            px += w + gap
        }
    }

    private fun drawOutletCard(
        canvas: Canvas,
        rect: RectF,
        outlet: DailyTargetOutletCard
    ) {
        val radius = 14f
        // Subtle drop shadow
        val shadowRect = RectF(rect.left, rect.top + 2f, rect.right, rect.bottom + 3f)
        canvas.drawRoundRect(
            shadowRect,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(18, 20, 53, 47) }
        )

        // Ivory surface + border
        canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardIvoryBg })
        canvas.drawRoundRect(
            rect,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cardBorder
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
        )

        // Thin Forest Slate left accent bar for OA: 1, muted amber for OA: 0
        val accentSave = canvas.save()
        val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(clip)
        canvas.drawRect(
            rect.left,
            rect.top,
            rect.left + 5f,
            rect.bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (outlet.isOa) forestPrimary else Color.parseColor("#D97706")
            }
        )
        canvas.restoreToCount(accentSave)

        val padL = rect.left + 16f
        val padR = rect.right - 14f
        val contentW = padR - padL

        // --- LINE 1: "01. Nama Toko" | [OA: 1] | "13jt" ---
        val numStr = String.format(Locale.US, "%02d. %s", outlet.index, outlet.outletName)
        val valText = SalesmanDailyTargetEngine.formatPosterCompactRp(outlet.headlineTargetRp, uppercaseSuffix = false)

        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val valW = valPaint.measureText(valText)

        val oaText = if (outlet.isOa) "OA: 1" else "OA: 0"
        val oaTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (outlet.isOa) oaActiveInk else oaZeroInk
            textSize = 15.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val oaW = oaTextPaint.measureText(oaText) + 14f
        val oaH = 24f
        val oaRight = padR - valW - 10f
        val oaLeft = oaRight - oaW
        val oaTop = rect.top + 13f
        canvas.drawRoundRect(
            RectF(oaLeft, oaTop, oaRight, oaTop + oaH),
            6f,
            6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (outlet.isOa) oaActiveBg else oaZeroBg }
        )
        canvas.drawText(oaText, oaLeft + 7f, oaTop + 17.5f, oaTextPaint)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 22.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val maxNameW = (oaLeft - padL - 8f).coerceAtLeast(80f)
        canvas.drawText(truncateToWidth(numStr, namePaint, maxNameW), padL, rect.top + 32f, namePaint)
        canvas.drawText(valText, padR, rect.top + 33f, valPaint)

        // --- LINE 2: "Order Terakhir: 15 hari lalu (02/02/2026)" ---
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkSecondary
            textSize = 16.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val lastOrderText = if (outlet.daysSinceLastOrder != null && outlet.lastOrderDateDisplay.isNotBlank()) {
            "Order Terakhir: ${outlet.daysSinceLastOrder} hari lalu (${outlet.lastOrderDateDisplay})"
        } else {
            "Order Terakhir: Belum ada transaksi"
        }
        canvas.drawText(
            truncateToWidth(lastOrderText, subPaint, contentW),
            padL,
            rect.top + 57f,
            subPaint
        )

        // --- LINE 3: "W5: 2JT | W13: 3JT | MTD: 12JT (-3JT)" ---
        val metricBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 16.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val w5Str = SalesmanDailyTargetEngine.formatPosterCompactRp(outlet.w5Rp, uppercaseSuffix = true)
        val w13Str = SalesmanDailyTargetEngine.formatPosterCompactRp(outlet.w13Rp, uppercaseSuffix = true)
        val mtdStr = SalesmanDailyTargetEngine.formatPosterCompactRp(outlet.mtdRp, uppercaseSuffix = true)
        val baseMetrics = "W5: $w5Str  |  W13: $w13Str  |  MTD: $mtdStr "

        val gapSign = if (outlet.gapRp > 0.0) "+" else ""
        val gapText = if (outlet.headlineTargetRp > 0.0) {
            "($gapSign${SalesmanDailyTargetEngine.formatPosterCompactRp(outlet.gapRp, uppercaseSuffix = true)})"
        } else {
            ""
        }
        val gapPaint = Paint(metricBoldPaint).apply {
            color = if (outlet.gapRp < 0.0) gapNegativeInk else gapPositiveInk
        }

        // Fit smoothly inside card width
        var fittedBase = baseMetrics
        val gapW = if (gapText.isNotEmpty()) gapPaint.measureText(gapText) else 0f
        if (metricBoldPaint.measureText(fittedBase) + gapW > contentW) {
            metricBoldPaint.textSize = 15f
            gapPaint.textSize = 15f
            fittedBase = "W5:$w5Str | W13:$w13Str | MTD:$mtdStr "
        }
        val line3Y = rect.top + 82f
        val clippedBase = truncateToWidth(fittedBase, metricBoldPaint, (contentW - gapW).coerceAtLeast(80f))
        canvas.drawText(clippedBase, padL, line3Y, metricBoldPaint)
        if (gapText.isNotEmpty()) {
            canvas.drawText(gapText, padL + metricBoldPaint.measureText(clippedBase), line3Y, gapPaint)
        }

        // Subtle divider before rules rows
        canvas.drawLine(
            padL,
            rect.top + 93f,
            padR,
            rect.top + 93f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E6E1D6")
                strokeWidth = 1.2f
            }
        )

        // --- LINES 4, 5, 6: Fokus / NPL / Prog ---
        val labelBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valueNormPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkSecondary
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        drawRuleLine(
            canvas = canvas,
            x = padL,
            y = rect.top + 114f,
            maxW = contentW,
            prefix = "Fokus ${outlet.focusDone}/${outlet.focusTotal}: ",
            detail = outlet.focusDetailLabel,
            labelPaint = labelBoldPaint,
            valuePaint = valueNormPaint
        )
        drawRuleLine(
            canvas = canvas,
            x = padL,
            y = rect.top + 138f,
            maxW = contentW,
            prefix = "NPL ${outlet.nplDone}/${outlet.nplTotal}: ",
            detail = outlet.nplDetailLabel,
            labelPaint = labelBoldPaint,
            valuePaint = valueNormPaint
        )
        drawRuleLine(
            canvas = canvas,
            x = padL,
            y = rect.top + 162f,
            maxW = contentW,
            prefix = "Prog ${outlet.progDone}/${outlet.progTotal}: ",
            detail = outlet.progDetailLabel,
            labelPaint = labelBoldPaint,
            valuePaint = valueNormPaint
        )
    }

    private fun drawRuleLine(
        canvas: Canvas,
        x: Float,
        y: Float,
        maxW: Float,
        prefix: String,
        detail: String,
        labelPaint: Paint,
        valuePaint: Paint
    ) {
        canvas.drawText(prefix, x, y, labelPaint)
        val prefixW = labelPaint.measureText(prefix)
        val remW = (maxW - prefixW).coerceAtLeast(40f)
        canvas.drawText(truncateToWidth(detail, valuePaint, remW), x + prefixW, y, valuePaint)
    }

    private fun drawEmptyOutletPlaceholder(
        canvas: Canvas,
        rect: RectF,
        payload: SalesmanDailyTargetPayload
    ) {
        canvas.drawRoundRect(rect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardIvoryBg })
        canvas.drawRoundRect(
            rect,
            14f,
            14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cardBorder
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
        )
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val msg = if (payload.rayonFilter.isNotBlank()) {
            "Tidak ada outlet ditemukan untuk ${payload.salesmanName} di Rayon ${payload.rayonFilter}"
        } else {
            "Belum ada data outlet untuk ${payload.salesmanName}"
        }
        canvas.drawText(msg, rect.centerX(), rect.centerY() + 8f, p)
    }

    private fun drawFooterBar(
        canvas: Canvas,
        rect: RectF,
        payload: SalesmanDailyTargetPayload
    ) {
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = forestDark })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val footerText =
            "TARGET ${payload.salesmanName.uppercase(Locale.ROOT)} HARI INI • ${payload.callOutletCount} OUTLET KUNJUNGAN • SEMANGAT JUALAN!"
        canvas.drawText(
            truncateToWidth(footerText, p, CANVAS_WIDTH - 64f),
            rect.centerX(),
            rect.centerY() + 7f,
            p
        )
    }

    private fun formatTargetEc(ec: Double?): String {
        if (ec == null || !ec.isFinite() || ec <= 0.0) return "-"
        return if (ec % 1.0 == 0.0) ec.toInt().toString() else M245Formatters.fmtDec1(ec)
    }

    private fun truncateToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }
}
