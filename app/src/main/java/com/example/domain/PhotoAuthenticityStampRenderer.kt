package com.example.domain

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class PhotoStampData(
    val lat: Double? = null,
    val lng: Double? = null,
    val accuracyMeters: Float? = null,
    val altitudeMeters: Double? = null,
    val compassDegrees: Float? = null,
    val address: String = "",
    val capturedAt: Long = 0L,
    val fallbackIsoDate: String = "",
    val fallbackTimeHm: String = "",
    val contextLabel: String = "",
    val badgeTopIndex: String = ""
) {
    val hasGps: Boolean
        get() = lat != null && lng != null && lat.isFinite() && lng.isFinite()
}

/**
 * Unified Timemark-inspired GPS & Field Authenticity Stamp Renderer for all M245 photo modules:
 * - Daily Activity Photo Grid
 * - Kartu Stok Outlet (Foto Confident)
 * - Survey Kompetitor (Standalone Stamped Proof Photo)
 *
 * Clean M245 branding with zero third-party trademarks.
 */
object PhotoAuthenticityStampRenderer {

    private val mapBaseBg = Color.parseColor("#EEF2EE")
    private val mapParkGreen = Color.parseColor("#CBE6BE")
    private val mapWaterBlue = Color.parseColor("#AAD3DF")
    private val mapRoadCasing = Color.parseColor("#CBD5E1")
    private val mapRoadMajor = Color.parseColor("#FFFFFF")
    private val mapRoadAccent = Color.parseColor("#FDE68A")
    private val mapLabelInk = Color.parseColor("#334155")
    private val mapPinBlue = Color.parseColor("#2563EB")
    private val mapCompassGreen = Color.argb(128, 34, 197, 94)
    private val mapCompassGreenEdge = Color.argb(195, 22, 163, 74)
    private val cardGlassBg = Color.argb(138, 15, 23, 28)
    private val cardGlassBorder = Color.argb(95, 255, 255, 255)
    private val shadowColor = Color.argb(170, 0, 0, 0)

    /**
     * Draws the full authenticity stamp overlay directly onto [canvas] inside [rect].
     * Scales proportionally from compact 3-column grid tiles (~330px) up to full HD standalone photos (1080px+).
     */
    fun drawAuthenticityStampOnCanvas(
        canvas: Canvas,
        rect: RectF,
        data: PhotoStampData
    ) {
        val w = rect.width()
        val h = rect.height()
        if (w < 120f || h < 120f) return

        // Base scale factor relative to a 1080px reference photo
        val scale = (min(w, h) / 760f).coerceIn(0.42f, 1.35f)
        val pad = (18f * scale).coerceAtLeast(8f)

        // 1. Subtle bottom gradient scrim so white clock, address, and telemetry remain razor-sharp
        val scrimH = (h * 0.44f).coerceAtLeast(130f * scale)
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left,
                rect.bottom - scrimH,
                rect.left,
                rect.bottom,
                Color.TRANSPARENT,
                Color.argb(165, 8, 15, 18),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect.left, rect.bottom - scrimH, rect.right, rect.bottom, scrimPaint)

        // 2. Top-Left Bright Rounded Vector Mini-Map Card with blue pin & directional green compass cone
        val mapSize = (min(w * 0.255f, h * 0.255f)).coerceIn(72f, 200f)
        val mapRect = RectF(rect.left + pad, rect.top + pad, rect.left + pad + mapSize, rect.top + pad + mapSize)
        drawBrightMiniMap(canvas = canvas, mapRect = mapRect, data = data, scale = scale)

        // Optional small photo index badge right below mini-map when inside multi-photo grid
        if (data.badgeTopIndex.isNotBlank()) {
            val idxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (13.5f * scale).coerceIn(10f, 17f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bw = idxPaint.measureText(data.badgeTopIndex) + 14f * scale
            val bh = idxPaint.textSize + 9f * scale
            val bRect = RectF(
                mapRect.left,
                mapRect.bottom + 6f * scale,
                mapRect.left + bw,
                mapRect.bottom + 6f * scale + bh
            )
            canvas.drawRoundRect(
                bRect,
                7f * scale,
                7f * scale,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 15, 23, 30) }
            )
            canvas.drawText(data.badgeTopIndex, bRect.left + 7f * scale, bRect.bottom - 5.5f * scale, idxPaint)
        }

        // 3. Top-Right M245 Mark Badge
        val markTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (26f * scale).coerceIn(12f, 34f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            setShadowLayer(4f * scale, 1f, 1.5f, shadowColor)
        }
        val markSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(238, 240, 253, 244)
            textSize = (14.5f * scale).coerceIn(8.5f, 20f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            setShadowLayer(3f * scale, 1f, 1f, shadowColor)
        }
        val markX = rect.right - pad
        val markY = rect.top + pad + markTitlePaint.textSize
        canvas.drawText("M245 Mark", markX, markY, markTitlePaint)
        canvas.drawText("Foto 100% Akurat", markX, markY + markSubPaint.textSize + 3f * scale, markSubPaint)

        // 4. Right Vertical Edge Verification Hash Code (rotated 90° clockwise)
        val verCode = DailyLocationHelper.buildVerificationCode(
            capturedAt = data.capturedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
            lat = data.lat,
            lng = data.lng
        )
        val verText = "$verCode   •   M245 Verified"
        val verPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = (12.5f * scale).coerceIn(8f, 16f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(2.5f * scale, 0.8f, 0.8f, shadowColor)
        }
        canvas.save()
        val vx = rect.right - (10f * scale).coerceAtLeast(6f)
        val vy = rect.centerY() - verPaint.measureText(verText) / 2f
        canvas.rotate(90f, vx, vy)
        canvas.drawText(verText, vx, vy, verPaint)
        canvas.restore()

        // 5. Bottom-Left Block: Telemetry Card + Address + Large Clock/Date/Day
        val rightGuard = (24f * scale).coerceAtLeast(14f)
        val maxTextW = (w - pad - rightGuard - pad).coerceAtLeast(100f)
        val leftX = rect.left + pad

        // Prepare telemetry card lines
        val telePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (15.5f * scale).coerceIn(9.5f, 21f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val coordValue = if (data.hasGps && data.lat != null && data.lng != null) {
            val accStr = DailyLocationHelper.formatAccuracy(data.accuracyMeters)
            val base = DailyLocationHelper.formatDecimalHemisphere(data.lat, data.lng)
            if (accStr.isNotBlank()) "$base ($accStr)" else base
        } else {
            "GPS belum dikunci"
        }
        val teleLines = buildList {
            add("Koordinat: $coordValue")
            add("Ketinggian: ${DailyLocationHelper.formatAltitude(data.altitudeMeters)}")
            add("Kompas: ${DailyLocationHelper.formatCompass(data.compassDegrees)}")
        }

        val cardPadH = (11f * scale).coerceAtLeast(6f)
        val cardPadV = (8f * scale).coerceAtLeast(5f)
        val teleLineH = telePaint.textSize * 1.32f
        val cardH = cardPadV * 2f + teleLines.size * teleLineH
        val maxTeleW = teleLines.maxOf { telePaint.measureText(it) }
        val cardW = (maxTeleW + cardPadH * 2f).coerceAtMost(maxTextW)
        val cardBottom = rect.bottom - pad
        val cardTop = cardBottom - cardH
        val cardRect = RectF(leftX, cardTop, leftX + cardW, cardBottom)

        canvas.drawRoundRect(
            cardRect,
            10f * scale,
            10f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardGlassBg }
        )
        canvas.drawRoundRect(
            cardRect,
            10f * scale,
            10f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cardGlassBorder
                style = Paint.Style.STROKE
                strokeWidth = (1.2f * scale).coerceAtLeast(1f)
            }
        )
        var teleY = cardTop + cardPadV + telePaint.textSize * 0.92f
        teleLines.forEach { line ->
            canvas.drawText(
                truncateToWidth(line, telePaint, cardW - cardPadH * 2f),
                leftX + cardPadH,
                teleY,
                telePaint
            )
            teleY += teleLineH
        }

        // Full multi-line address right above telemetry card
        val addrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (18f * scale).coerceIn(10.5f, 24f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(3.5f * scale, 1f, 1.2f, shadowColor)
        }
        val rawAddr = data.address.trim().ifBlank {
            data.contextLabel.trim().ifBlank { "Lokasi Lapangan M245" }
        }
        val addrLines = wrapText(rawAddr, addrPaint, maxTextW).take(2)
        val addrLineH = addrPaint.textSize * 1.26f
        val addrGapAboveCard = (8f * scale).coerceAtLeast(4f)
        val addrBlockTop = cardTop - addrGapAboveCard - (addrLines.size * addrLineH)

        var ay = addrBlockTop + addrPaint.textSize
        addrLines.forEach { line ->
            canvas.drawText(line, leftX, ay, addrPaint)
            ay += addrLineH
        }

        // Large Clock + Vertical Bar + Date & Indonesian Day right above address
        val (clockText, dateText, dayText) = resolveClockDateDay(
            capturedAt = data.capturedAt,
            fallbackIsoDate = data.fallbackIsoDate,
            fallbackTimeHm = data.fallbackTimeHm
        )
        val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (54f * scale).coerceIn(26f, 70f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(4.5f * scale, 1f, 1.5f, shadowColor)
        }
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (19f * scale).coerceIn(11f, 26f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(3.5f * scale, 1f, 1f, shadowColor)
        }
        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(242, 248, 250, 252)
            textSize = (19f * scale).coerceIn(11f, 26f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            setShadowLayer(3.5f * scale, 1f, 1f, shadowColor)
        }

        val clockBaseline = addrBlockTop - (10f * scale).coerceAtLeast(5f)
        canvas.drawText(clockText, leftX, clockBaseline, clockPaint)

        val clockW = clockPaint.measureText(clockText)
        val barX = leftX + clockW + (11f * scale).coerceAtLeast(5f)
        val barTop = clockBaseline - clockPaint.textSize * 0.78f
        val barBottom = clockBaseline - clockPaint.textSize * 0.04f
        canvas.drawLine(
            barX,
            barTop,
            barX,
            barBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                strokeWidth = (3f * scale).coerceAtLeast(1.8f)
                strokeCap = Paint.Cap.ROUND
                setShadowLayer(3f * scale, 1f, 1f, shadowColor)
            }
        )

        val metaX = barX + (11f * scale).coerceAtLeast(5f)
        val dateBaseline = barTop + datePaint.textSize * 0.92f
        val dayBaseline = barBottom - (2f * scale)
        canvas.drawText(dateText, metaX, dateBaseline, datePaint)
        canvas.drawText(dayText, metaX, dayBaseline, dayPaint)
    }

    /**
     * Renders a standalone proof photo (e.g. Survey Kompetitor) with the full M245 authenticity stamp burned in.
     */
    fun renderStampedStandalonePhoto(
        outDir: File,
        sourcePhotoPath: String,
        stampData: PhotoStampData,
        filePrefix: String = "m245_proof"
    ): File {
        outDir.mkdirs()
        val decoded = decodeSampledBitmap(sourcePhotoPath, 1280, 1280)
            ?: throw IllegalStateException("Foto sumber tidak ditemukan untuk distempel.")

        // Scale to comfortable HD width (~1080px max dim) so WhatsApp preserves crisp stamp typography
        val maxDim = 1080
        val srcW = decoded.width
        val srcH = decoded.height
        val ratio = min(1f, maxDim.toFloat() / max(srcW, srcH).toFloat())
        val outW = (srcW * ratio).toInt().coerceAtLeast(540)
        val outH = (srcH * ratio).toInt().coerceAtLeast(540)

        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val destRect = RectF(0f, 0f, outW.toFloat(), outH.toFloat())
        canvas.drawBitmap(decoded, null, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
        decoded.recycle()

        drawAuthenticityStampOnCanvas(canvas = canvas, rect = destRect, data = stampData)

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(outDir, "${filePrefix}_$stamp.png")
        FileOutputStream(outFile).use { fos ->
            result.compress(Bitmap.CompressFormat.PNG, 94, fos)
        }
        result.recycle()
        return outFile
    }

    private fun drawBrightMiniMap(
        canvas: Canvas,
        mapRect: RectF,
        data: PhotoStampData,
        scale: Float
    ) {
        val radius = (14f * scale).coerceAtLeast(8f)
        val save = canvas.save()
        val clip = Path().apply { addRoundRect(mapRect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(clip)

        // Bright clean street-map background
        canvas.drawRect(mapRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mapBaseBg })

        val seed = if (data.lat != null && data.lng != null) {
            abs(data.lat * 1000.0 + data.lng * 1000.0)
        } else {
            137.0
        }
        val shiftX = ((sin(seed) * 0.5) * mapRect.width() * 0.16).toFloat()
        val shiftY = ((cos(seed * 1.3) * 0.5) * mapRect.height() * 0.16).toFloat()

        // Park / green zone polygons
        val parkPath = Path().apply {
            moveTo(mapRect.left, mapRect.top)
            lineTo(mapRect.left + mapRect.width() * 0.45f + shiftX, mapRect.top)
            lineTo(mapRect.left + mapRect.width() * 0.28f + shiftX, mapRect.top + mapRect.height() * 0.44f)
            lineTo(mapRect.left, mapRect.top + mapRect.height() * 0.36f)
            close()
        }
        canvas.drawPath(parkPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mapParkGreen })

        val park2 = Path().apply {
            moveTo(mapRect.right, mapRect.bottom)
            lineTo(mapRect.right - mapRect.width() * 0.42f, mapRect.bottom)
            lineTo(mapRect.right - mapRect.width() * 0.24f, mapRect.bottom - mapRect.height() * 0.35f)
            lineTo(mapRect.right, mapRect.bottom - mapRect.height() * 0.28f)
            close()
        }
        canvas.drawPath(park2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mapParkGreen })

        // Stylized river band
        val riverPath = Path().apply {
            moveTo(mapRect.left, mapRect.top + mapRect.height() * 0.68f + shiftY * 0.3f)
            quadTo(
                mapRect.centerX(),
                mapRect.top + mapRect.height() * 0.55f,
                mapRect.right,
                mapRect.top + mapRect.height() * 0.78f
            )
            lineTo(mapRect.right, mapRect.top + mapRect.height() * 0.87f)
            quadTo(
                mapRect.centerX(),
                mapRect.top + mapRect.height() * 0.64f,
                mapRect.left,
                mapRect.top + mapRect.height() * 0.77f + shiftY * 0.3f
            )
            close()
        }
        canvas.drawPath(riverPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mapWaterBlue })

        // Road network with clean casing + white fill
        val casingW = (7f * scale).coerceIn(3.5f, 9f)
        val innerW = (4.5f * scale).coerceIn(2.2f, 6f)
        val casingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mapRoadCasing
            strokeWidth = casingW
            strokeCap = Paint.Cap.ROUND
        }
        val roadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mapRoadMajor
            strokeWidth = innerW
            strokeCap = Paint.Cap.ROUND
        }
        val mainArteryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mapRoadAccent
            strokeWidth = innerW * 1.1f
            strokeCap = Paint.Cap.ROUND
        }

        val road1StartY = mapRect.centerY() - mapRect.height() * 0.10f + shiftY * 0.4f
        val road1EndY = mapRect.centerY() + mapRect.height() * 0.14f
        val road2StartX = mapRect.centerX() - mapRect.width() * 0.08f + shiftX * 0.4f
        val road2EndX = mapRect.centerX() + mapRect.width() * 0.12f

        // Casing pass
        canvas.drawLine(mapRect.left, road1StartY, mapRect.right, road1EndY, casingPaint)
        canvas.drawLine(road2StartX, mapRect.top, road2EndX, mapRect.bottom, casingPaint)
        canvas.drawLine(
            mapRect.left,
            mapRect.top + mapRect.height() * 0.28f,
            mapRect.right,
            mapRect.top + mapRect.height() * 0.22f,
            casingPaint
        )

        // Road fill pass
        canvas.drawLine(mapRect.left, road1StartY, mapRect.right, road1EndY, mainArteryPaint)
        canvas.drawLine(road2StartX, mapRect.top, road2EndX, mapRect.bottom, roadPaint)
        canvas.drawLine(
            mapRect.left,
            mapRect.top + mapRect.height() * 0.28f,
            mapRect.right,
            mapRect.top + mapRect.height() * 0.22f,
            roadPaint
        )

        // Local area label inside mini-map
        val areaLabel = extractShortAreaName(data.address, data.contextLabel)
        if (areaLabel.isNotBlank()) {
            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mapLabelInk
                textSize = (mapRect.width() * 0.105f).coerceIn(8.5f, 15f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val haloPaint = Paint(lblPaint).apply {
                color = Color.argb(220, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            val clipped = truncateToWidth(areaLabel, lblPaint, mapRect.width() * 0.84f)
            val lx = mapRect.left + mapRect.width() * 0.08f
            val ly = mapRect.bottom - mapRect.height() * 0.12f
            canvas.drawText(clipped, lx, ly, haloPaint)
            canvas.drawText(clipped, lx, ly, lblPaint)
        }

        // Directional green compass cone (rotated by real azimuth when available, default SE 125°)
        val cx = mapRect.centerX()
        val cy = mapRect.centerY()
        val headingDeg = data.compassDegrees ?: 125f
        val coneRadius = mapRect.width() * 0.30f
        val coneRect = RectF(cx - coneRadius, cy - coneRadius, cx + coneRadius, cy + coneRadius)
        // Android drawArc 0° is East (3 o'clock); Compass 0° is North (-90° in drawArc)
        val startAngle = (headingDeg - 90f) - 28f
        canvas.drawArc(
            coneRect,
            startAngle,
            56f,
            true,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mapCompassGreen }
        )
        canvas.drawArc(
            coneRect,
            startAngle,
            56f,
            true,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mapCompassGreenEdge
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
            }
        )

        // Crisp Blue Location Dot with white outer ring
        val dotR = (mapRect.width() * 0.082f).coerceIn(5.5f, 12f)
        canvas.drawCircle(cx, cy, dotR * 1.45f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawCircle(
            cx,
            cy,
            dotR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (data.hasGps) mapPinBlue else Color.parseColor("#D97706")
            }
        )

        // Tiny "N" compass indicator top-right
        val nPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mapLabelInk
            textSize = (mapRect.width() * 0.105f).coerceIn(8f, 13f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("N", mapRect.right - nPaint.measureText("N") - 5f, mapRect.top + nPaint.textSize + 4f, nPaint)

        canvas.restoreToCount(save)

        // Clean white border around mini-map card
        canvas.drawRoundRect(
            mapRect,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(235, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = (2.2f * scale).coerceIn(1.5f, 3f)
            }
        )
    }

    private fun extractShortAreaName(address: String, contextLabel: String): String {
        val parts = address.split(",").map { it.trim() }.filter { it.isNotBlank() }
        if (parts.size >= 2) return parts[1].take(18)
        if (parts.size == 1) return parts[0].take(18)
        return contextLabel.trim().take(18)
    }

    private fun resolveClockDateDay(
        capturedAt: Long,
        fallbackIsoDate: String,
        fallbackTimeHm: String
    ): Triple<String, String, String> {
        val idLocale = Locale("id", "ID")
        val targetDate: Date? = when {
            capturedAt > 0L -> Date(capturedAt)
            fallbackIsoDate.length >= 10 -> runCatching {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(fallbackIsoDate.take(10))
            }.getOrNull()
            else -> Date()
        }

        val clock = when {
            capturedAt > 0L -> SimpleDateFormat("HH:mm", Locale.US).format(Date(capturedAt))
            fallbackTimeHm.isNotBlank() -> fallbackTimeHm.trim().take(5)
            else -> SimpleDateFormat("HH:mm", Locale.US).format(Date())
        }
        val dateStr = if (targetDate != null) {
            SimpleDateFormat("dd/MM/yyyy", Locale.US).format(targetDate)
        } else {
            fallbackIsoDate.ifBlank { "—" }
        }
        val dayStr = if (targetDate != null) {
            val raw = SimpleDateFormat("EEEE", idLocale).format(targetDate)
            raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(idLocale) else it.toString() }
        } else {
            ""
        }
        return Triple(clock, dateStr, dayStr)
    }

    private fun decodeSampledBitmap(path: String, reqW: Int, reqH: Int): Bitmap? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return@runCatching null
            var sample = 1
            while ((opts.outWidth / sample) > reqW * 2 && (opts.outHeight / sample) > reqH * 2) {
                sample *= 2
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return emptyList()
        val lines = mutableListOf<String>()
        text.split('\n').forEach { para ->
            val words = para.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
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
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }
}
