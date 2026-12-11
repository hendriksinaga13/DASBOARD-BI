package com.example.domain

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.local.StockCardEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sin

/**
 * Renders Kartu Stok Outlet (Nama Outlet + Tipe Outlet + Foto Confident with GPS Maps authenticity stamp
 * + structured Table [No, Produk/SKU, Stok, Saran, Order, Sat] + Totals) into a crisp 1080px PNG
 * ready for 1-tap WhatsApp sharing, plus formatted WA caption text.
 */
object StockCardShareRenderer {

    private val colorBg = Color.parseColor("#F5F2EB")
    private val colorPrimary = Color.parseColor("#1B4332")
    private val colorPrimaryDark = Color.parseColor("#122D22")
    private val colorCard = Color.WHITE
    private val colorRowAlt = Color.parseColor("#FAF8F4")
    private val colorRowOos = Color.parseColor("#FEF2F2")
    private val colorRowOk = Color.parseColor("#F0FDF4")
    private val colorRowWarn = Color.parseColor("#FFFBEB")
    private val colorBorder = Color.parseColor("#D8D2C5")
    private val colorInk = Color.parseColor("#18201C")
    private val colorMuted = Color.parseColor("#5C6861")
    private val colorPositive = Color.parseColor("#15803D")
    private val colorWarning = Color.parseColor("#B45309")
    private val colorNegative = Color.parseColor("#B91C1C")
    private val colorAccentMint = Color.parseColor("#6EE7B7")
    private val colorAccentCream = Color.parseColor("#FEF3C7")
    private val colorStampBg = Color.argb(214, 13, 21, 18)
    private val colorStampBorder = Color.argb(120, 110, 231, 183)
    private val colorMapBg = Color.parseColor("#16232D")
    private val colorMapGrid = Color.argb(55, 148, 163, 184)
    private val colorMapRoadMajor = Color.parseColor("#3B5568")
    private val colorMapRoadMinor = Color.parseColor("#263A4A")
    private val colorMapWater = Color.parseColor("#1B3B4E")
    private val colorPinRed = Color.parseColor("#EF4444")
    private val colorPinHalo = Color.argb(72, 16, 185, 129)

    fun buildWhatsAppCaption(card: StockCardEntity): String {
        val items = StockCardEngine.parseItems(card.itemsJson)
        val photos = StockCardEngine.resolvePhotoMeta(card)
        val primaryGps = photos.firstOrNull { it.hasGps }
        val lat = card.gpsLat ?: primaryGps?.lat
        val lng = card.gpsLng ?: primaryGps?.lng
        val addr = card.gpsAddress.trim().ifBlank { primaryGps?.address.orEmpty() }

        val sb = StringBuilder()
        sb.appendLine("*KARTU STOK & SARAN ORDER*")
        val outletLine = if (card.outletType.isNotBlank() && card.outletType != "—") {
            "${card.outletName} (${card.outletType})"
        } else {
            card.outletName
        }
        sb.appendLine("Toko : $outletLine")
        if (card.salesman.isNotBlank() && card.salesman != "—") {
            sb.appendLine("Salesman : ${card.salesman}")
        }
        if (card.rayon.isNotBlank() && card.rayon != "—") {
            sb.appendLine("Rayon : ${card.rayon}")
        }
        sb.appendLine("Tanggal : ${M245Formatters.fmtDateId(card.visitDate)}${if (card.visitTime.isNotBlank()) " • ${card.visitTime}" else ""}")
        sb.appendLine()

        if (items.isNotEmpty()) {
            sb.appendLine("Rincian (${items.size} SKU):")
            items.forEachIndexed { idx, item ->
                val sat = StockCardEngine.shortUnit(item.unit)
                sb.appendLine(
                    "${idx + 1}. ${item.productName} — Stok: ${StockCardEngine.formatQty(item.currentStock)} | Saran: ${StockCardEngine.formatQty(item.suggestedOrder)} | Order: ${StockCardEngine.formatQty(item.actualOrder)} $sat"
                )
            }
            val totStok = items.sumOf { it.currentStock }
            val totSaran = items.sumOf { it.suggestedOrder }
            val totOrder = items.sumOf { it.actualOrder }
            sb.appendLine("Total : Stok ${StockCardEngine.formatQty(totStok)} | Saran ${StockCardEngine.formatQty(totSaran)} | Order ${StockCardEngine.formatQty(totOrder)}")
        }
        if (card.notes.isNotBlank()) {
            sb.appendLine("Catatan : ${card.notes.trim()}")
        }
        if (lat != null && lng != null) {
            sb.appendLine()
            sb.appendLine("Keabsahan GPS : ${DailyLocationHelper.formatCoordinates(lat, lng)}")
            if (addr.isNotBlank()) sb.appendLine("Lokasi : $addr")
            sb.appendLine("Maps : ${DailyLocationHelper.googleMapsUrl(lat, lng)}")
        }
        return sb.toString().trim()
    }

    fun generateStockCardPng(
        outDir: File,
        card: StockCardEntity
    ): File {
        val items = StockCardEngine.parseItems(card.itemsJson)
        val validPhotos = StockCardEngine.resolvePhotoMeta(card)
            .filter { it.path.isNotBlank() && File(it.path).exists() }
            .take(4)

        val width = 1080
        val pad = 32f
        val contentW = width - pad * 2f

        val headerH = 220f
        val photoCols = when {
            validPhotos.isEmpty() -> 0
            validPhotos.size == 1 -> 1
            else -> 2
        }
        val photoRows = if (photoCols == 0) 0 else ceil(validPhotos.size.toDouble() / photoCols.toDouble()).toInt()
        val photoGap = 14f
        val cellW = if (photoCols > 0) (contentW - photoGap * (photoCols - 1)) / photoCols else 0f
        val cellH = when (photoCols) {
            1 -> 440f
            2 -> 340f
            else -> 0f
        }
        val photoSectionH = if (photoRows > 0) {
            38f + photoRows * cellH + (photoRows - 1) * photoGap + 20f
        } else {
            0f
        }

        val tableTitleH = 44f
        val tableHeaderH = 48f
        val rowH = 54f
        val effectiveRows = max(1, items.size)
        val totalRowH = 56f
        val tableH = tableTitleH + tableHeaderH + effectiveRows * rowH + totalRowH + 16f

        val notesH = if (card.notes.isNotBlank()) 88f else 0f
        val footerH = 68f

        val totalHeight = (headerH + 22f + photoSectionH + tableH + notesH + footerH + 34f)
            .toInt()
            .coerceIn(760, 4200)

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(colorBg)

        val primaryGps = validPhotos.firstOrNull { it.hasGps }
        val headerLat = card.gpsLat ?: primaryGps?.lat
        val headerLng = card.gpsLng ?: primaryGps?.lng
        val headerAcc = card.gpsAccuracyMeters ?: primaryGps?.accuracyMeters
        val headerAddr = card.gpsAddress.trim().ifBlank { primaryGps?.address.orEmpty() }
        val hasValidGps = headerLat != null && headerLng != null

        // 1. Forest Slate Header
        val headerGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, width.toFloat(), headerH, colorPrimary, colorPrimaryDark, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, width.toFloat(), headerH, headerGrad)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorAccentMint
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 240, 245, 242)
            textSize = 21f
        }
        val monoWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorAccentCream
            textSize = 18f
            typeface = Typeface.MONOSPACE
        }

        canvas.drawText("KARTU STOK & SARAN ORDER • M245", pad, 46f, labelPaint)

        // GPS Badge top-right
        val badgeText = if (hasValidGps) "GPS MAPS VALID ✓" else "TANPA KOORDINAT GPS"
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (hasValidGps) colorPrimaryDark else Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val badgeW = badgeTextPaint.measureText(badgeText) + 30f
        val badgeRect = RectF(width - pad - badgeW, 20f, width - pad, 56f)
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (hasValidGps) colorAccentMint else Color.argb(90, 255, 255, 255)
        }
        canvas.drawRoundRect(badgeRect, 18f, 18f, badgeBg)
        canvas.drawText(badgeText, badgeRect.left + 15f, badgeRect.top + 24f, badgeTextPaint)

        // Outlet Name + Tipe Outlet pill
        val outletTitle = ellipsize(card.outletName.ifBlank { "Outlet" }, titlePaint, contentW - 220f)
        canvas.drawText(outletTitle, pad, 96f, titlePaint)
        val outletW = titlePaint.measureText(outletTitle)
        if (card.outletType.isNotBlank() && card.outletType != "—") {
            val typeTag = card.outletType.uppercase(Locale.ROOT).take(18)
            val typeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorPrimaryDark
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val tw = typeTextPaint.measureText(typeTag) + 24f
            val tx = (pad + outletW + 14f).coerceAtMost(width - pad - tw)
            val typeRect = RectF(tx, 68f, tx + tw, 102f)
            canvas.drawRoundRect(typeRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorAccentCream })
            canvas.drawText(typeTag, typeRect.left + 12f, typeRect.top + 23f, typeTextPaint)
        }

        // Metadata line
        val metaParts = buildList {
            if (card.salesman.isNotBlank() && card.salesman != "—") add("Sales: ${card.salesman}")
            if (card.rayon.isNotBlank() && card.rayon != "—") add("Rayon: ${card.rayon}")
            if (card.kabupaten.isNotBlank() && card.kabupaten != "—") add(card.kabupaten)
        }.joinToString("  •  ")
        canvas.drawText(
            ellipsize(metaParts.ifBlank { "Audit Stok Lapangan Supervisor" }, subPaint, contentW),
            pad,
            134f,
            subPaint
        )

        // Date/Time + GPS Line
        val stampStr = DailyLocationHelper.formatStampDateTime(
            capturedAt = card.gpsCapturedAt.takeIf { it > 0L } ?: card.createdAt,
            fallbackIsoDate = card.visitDate,
            fallbackTimeHm = card.visitTime
        )
        val gpsLine = if (hasValidGps) {
            val coord = DailyLocationHelper.formatCoordinates(headerLat!!, headerLng!!)
            val accStr = headerAcc?.let { " ±${it.toInt()}m" }.orEmpty()
            val addrShort = if (headerAddr.isNotBlank()) " • $headerAddr" else ""
            "$stampStr  |  GPS $coord$accStr$addrShort"
        } else {
            "$stampStr  |  Foto Confident: ${validPhotos.size} lampiran"
        }
        canvas.drawText(ellipsize(gpsLine, monoWhite, contentW), pad, 174f, monoWhite)

        // Small summary bar inside header bottom
        val totStok = items.sumOf { it.currentStock }
        val totSaran = items.sumOf { it.suggestedOrder }
        val totOrder = items.sumOf { it.actualOrder }
        val summaryLine = "SKU: ${items.size}   •   Total Stok: ${StockCardEngine.formatQty(totStok)}   •   Saran Order: ${StockCardEngine.formatQty(totSaran)}   •   Order: ${StockCardEngine.formatQty(totOrder)}"
        canvas.drawText(ellipsize(summaryLine, monoWhite, contentW), pad, 204f, monoWhite)

        var y = headerH + 20f

        // 2. Foto Confident Section with GPS Maps Authenticity Stamp
        if (validPhotos.isNotEmpty()) {
            val secTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorPrimary
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("FOTO CONFIDENT & KEABSAHAN GPS (${validPhotos.size})", pad, y + 24f, secTitlePaint)
            y += 38f

            validPhotos.forEachIndexed { idx, meta ->
                val row = idx / photoCols
                val col = idx % photoCols
                val left = pad + col * (cellW + photoGap)
                val top = y + row * (cellH + photoGap)
                val rect = RectF(left, top, left + cellW, top + cellH)
                drawStampedPhotoTile(canvas, rect, meta, card, idx + 1)
            }
            y += photoRows * cellH + (photoRows - 1) * photoGap + 20f
        }

        // 3. Structured Stock Card Table Card
        val tableCardTop = y
        val tableCardBottom = y + tableH
        val cardRect = RectF(pad, tableCardTop, width - pad, tableCardBottom)
        canvas.drawRoundRect(cardRect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorCard })
        canvas.drawRoundRect(
            cardRect,
            18f,
            18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorBorder
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        )

        val tableSecPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("TABEL STOK, SARAN ORDER & REALISASI ORDER (${items.size} SKU)", pad + 18f, tableCardTop + 30f, tableSecPaint)

        // Column X positions inside card
        val txLeft = pad + 12f
        val txRight = width - pad - 12f
        val tw = txRight - txLeft
        val colNoW = 62f
        val colStokW = 104f
        val colSaranW = 108f
        val colOrderW = 108f
        val colSatW = 78f
        val colProdW = tw - colNoW - colStokW - colSaranW - colOrderW - colSatW

        val xNo = txLeft
        val xProd = xNo + colNoW
        val xStok = xProd + colProdW
        val xSaran = xStok + colStokW
        val xOrder = xSaran + colSaranW
        val xSat = xOrder + colOrderW

        var ty = tableCardTop + tableTitleH

        // Table Header Row
        val thRect = RectF(txLeft, ty, txRight, ty + tableHeaderH)
        canvas.drawRoundRect(thRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimary })
        val thPaintLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val thPaintCenter = Paint(thPaintLeft).apply { textAlign = Paint.Align.CENTER }
        val thPaintRight = Paint(thPaintLeft).apply { textAlign = Paint.Align.RIGHT }

        val thBase = ty + 31f
        canvas.drawText("No", xNo + colNoW / 2f, thBase, thPaintCenter)
        canvas.drawText("Nama Produk / SKU", xProd + 10f, thBase, thPaintLeft)
        canvas.drawText("Stok", xStok + colStokW - 12f, thBase, thPaintRight)
        canvas.drawText("Saran", xSaran + colSaranW - 12f, thBase, thPaintRight)
        canvas.drawText("Order", xOrder + colOrderW - 12f, thBase, thPaintRight)
        canvas.drawText("Sat", xSat + colSatW / 2f, thBase, thPaintCenter)
        ty += tableHeaderH

        val cellText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val cellBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 21f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val centerMono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 18f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val gridLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorBorder
            strokeWidth = 1.5f
        }

        if (items.isEmpty()) {
            canvas.drawText("Belum ada item SKU dicatat pada Kartu Stok ini.", xProd + 10f, ty + 34f, cellText)
            ty += rowH
        } else {
            items.forEachIndexed { idx, item ->
                val rowBgColor = when {
                    item.isOos -> colorRowOos
                    item.isOrderFulfilled -> colorRowOk
                    item.needsOrder -> colorRowWarn
                    idx % 2 == 1 -> colorRowAlt
                    else -> colorCard
                }
                canvas.drawRect(txLeft, ty, txRight, ty + rowH, Paint().apply { color = rowBgColor })
                val baseY = ty + 34f

                canvas.drawText("${idx + 1}", xNo + colNoW / 2f, baseY, centerMono)
                canvas.drawText(ellipsize(item.productName, cellBold, colProdW - 18f), xProd + 10f, baseY, cellBold)

                numPaint.color = if (item.isOos) colorNegative else colorInk
                canvas.drawText(StockCardEngine.formatQty(item.currentStock), xStok + colStokW - 12f, baseY, numPaint)

                numPaint.color = if (item.suggestedOrder > 0.0) colorWarning else colorMuted
                canvas.drawText(StockCardEngine.formatQty(item.suggestedOrder), xSaran + colSaranW - 12f, baseY, numPaint)

                numPaint.color = when {
                    item.actualOrder > 0.0 && item.actualOrder >= item.suggestedOrder -> colorPositive
                    item.actualOrder > 0.0 -> colorPrimary
                    else -> colorMuted
                }
                canvas.drawText(StockCardEngine.formatQty(item.actualOrder), xOrder + colOrderW - 12f, baseY, numPaint)

                canvas.drawText(StockCardEngine.shortUnit(item.unit), xSat + colSatW / 2f, baseY, centerMono)

                ty += rowH
                canvas.drawLine(txLeft, ty, txRight, ty, gridLine)
            }
        }

        // Vertical column dividers
        val tableBodyTop = tableCardTop + tableTitleH + tableHeaderH
        val tableBodyBottom = ty
        listOf(xProd, xStok, xSaran, xOrder, xSat).forEach { vx ->
            canvas.drawLine(vx, tableBodyTop, vx, tableBodyBottom, gridLine)
        }

        // Bold TOTAL Row
        val totRect = RectF(txLeft, ty + 2f, txRight, ty + totalRowH)
        canvas.drawRoundRect(totRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E6EFEA") })
        val totLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimaryDark
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimaryDark
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val totBase = ty + 36f
        canvas.drawText("TOTAL (${items.size} SKU)", xNo + 14f, totBase, totLabelPaint)
        canvas.drawText(StockCardEngine.formatQty(totStok), xStok + colStokW - 12f, totBase, totNumPaint)
        canvas.drawText(StockCardEngine.formatQty(totSaran), xSaran + colSaranW - 12f, totBase, totNumPaint)
        canvas.drawText(StockCardEngine.formatQty(totOrder), xOrder + colOrderW - 12f, totBase, totNumPaint)

        y = tableCardBottom + 16f

        // 4. Optional Notes box
        if (card.notes.isNotBlank()) {
            val nRect = RectF(pad, y, width - pad, y + notesH - 12f)
            canvas.drawRoundRect(nRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorCard })
            canvas.drawRoundRect(
                nRect,
                14f,
                14f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorBorder
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
            )
            val noteLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorPrimary
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("CATATAN SUPERVISOR:", nRect.left + 16f, nRect.top + 28f, noteLabel)
            canvas.drawText(ellipsize(card.notes.trim(), cellText, contentW - 32f), nRect.left + 16f, nRect.top + 56f, cellText)
            y += notesH
        }

        // 5. Footer
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 17f
            typeface = Typeface.MONOSPACE
        }
        val genTime = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date())
        canvas.drawText("M245 Sales Intelligence • Kartu Stok Terverifikasi", pad, y + 28f, footPaint)
        footPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Dicetak $genTime", width - pad, y + 28f, footPaint)

        outDir.mkdirs()
        val safeOutlet = card.outletName.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(24).ifBlank { "outlet" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(outDir, "kartu_stok_${safeOutlet}_$stamp.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bitmap.recycle()
        return outFile
    }

    private fun drawStampedPhotoTile(
        canvas: Canvas,
        rect: RectF,
        meta: DailyPhotoMeta,
        card: StockCardEntity,
        index: Int
    ) {
        val saveCount = canvas.save()
        val clipPath = Path().apply { addRoundRect(rect, 16f, 16f, Path.Direction.CW) }
        canvas.clipPath(clipPath)

        val decoded = decodeSampledBitmap(meta.path, rect.width().toInt(), rect.height().toInt())
        if (decoded != null) {
            drawBitmapCenterCrop(canvas, decoded, rect)
            decoded.recycle()
        } else {
            canvas.drawRect(rect, Paint().apply { color = Color.parseColor("#CBD5E1") })
        }

        val fallbackArea = listOf(card.outletName, card.rayon, card.kabupaten)
            .filter { it.isNotBlank() && it != "—" }
            .joinToString(", ")

        PhotoAuthenticityStampRenderer.drawAuthenticityStampOnCanvas(
            canvas = canvas,
            rect = rect,
            data = PhotoStampData(
                lat = meta.lat ?: card.gpsLat,
                lng = meta.lng ?: card.gpsLng,
                accuracyMeters = meta.accuracyMeters ?: card.gpsAccuracyMeters,
                altitudeMeters = meta.altitudeMeters ?: card.gpsAltitudeMeters,
                compassDegrees = meta.compassDegrees ?: card.compassDegrees,
                address = meta.address.ifBlank { card.gpsAddress }.ifBlank { fallbackArea },
                capturedAt = meta.capturedAt.takeIf { it > 0L } ?: card.gpsCapturedAt,
                fallbackIsoDate = card.visitDate,
                fallbackTimeHm = card.visitTime,
                contextLabel = fallbackArea.ifBlank { card.outletName },
                badgeTopIndex = "CONFIDENT #$index"
            )
        )

        canvas.restoreToCount(saveCount)

        canvas.drawRoundRect(
            rect,
            16f,
            16f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorBorder
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        )
    }

    private fun drawVectorMiniMap(canvas: Canvas, rect: RectF, lat: Double?, lng: Double?) {
        val save = canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(rect, 8f, 8f, Path.Direction.CW) })
        canvas.drawRect(rect, Paint().apply { color = colorMapBg })

        val seed = ((lat ?: -6.2) * 1000.0 + (lng ?: 106.8) * 1000.0)
        val waterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorMapWater }
        canvas.drawCircle(
            rect.left + rect.width() * (0.2f + 0.5f * abs(sin(seed)).toFloat()),
            rect.top + rect.height() * 0.25f,
            rect.width() * 0.34f,
            waterPaint
        )

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMapGrid
            strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
        }
        for (i in 1..3) {
            val gx = rect.left + rect.width() * (i / 4f)
            val gy = rect.top + rect.height() * (i / 4f)
            canvas.drawLine(gx, rect.top, gx, rect.bottom, gridPaint)
            canvas.drawLine(rect.left, gy, rect.right, gy, gridPaint)
        }

        val roadMinor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMapRoadMinor
            strokeWidth = 3f
        }
        canvas.drawLine(rect.left, rect.top + rect.height() * 0.3f, rect.right, rect.top + rect.height() * 0.72f, roadMinor)
        canvas.drawLine(rect.left + rect.width() * 0.25f, rect.top, rect.left + rect.width() * 0.75f, rect.bottom, roadMinor)

        val roadMajor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMapRoadMajor
            strokeWidth = 5f
        }
        canvas.drawLine(rect.left, rect.top + rect.height() * 0.65f, rect.right, rect.top + rect.height() * 0.35f, roadMajor)

        val cx = rect.centerX()
        val cy = rect.centerY()
        canvas.drawCircle(cx, cy, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPinHalo })
        canvas.drawCircle(cx, cy, 6.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPinRed })
        canvas.drawCircle(cx, cy, 2.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        canvas.restoreToCount(save)
    }

    private fun decodeSampledBitmap(path: String, reqW: Int, reqH: Int): Bitmap? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            var sample = 1
            while ((opts.outWidth / sample) > reqW * 2 && (opts.outHeight / sample) > reqH * 2) {
                sample *= 2
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    private fun drawBitmapCenterCrop(canvas: Canvas, bitmap: Bitmap, dest: RectF) {
        val srcW = bitmap.width.toFloat()
        val srcH = bitmap.height.toFloat()
        if (srcW <= 0f || srcH <= 0f) return
        val destRatio = dest.width() / dest.height()
        val srcRatio = srcW / srcH
        val srcRect = if (srcRatio > destRatio) {
            val newW = srcH * destRatio
            val left = ((srcW - newW) / 2f).toInt()
            Rect(left, 0, (left + newW).toInt(), bitmap.height)
        } else {
            val newH = srcW / destRatio
            val top = ((srcH - newH) / 2f).toInt()
            Rect(0, top, bitmap.width, (top + newH).toInt())
        }
        canvas.drawBitmap(bitmap, srcRect, dest, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }
}
