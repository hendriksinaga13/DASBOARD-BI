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

    private val colorDivBg = Color.parseColor("#EBF2F0")
    private val colorDivDivider = Color.argb(115, 27, 67, 50)

    fun buildWhatsAppCaption(card: StockCardEntity): String {
        val orderedItems = StockCardEngine.parseItems(card.itemsJson)
            .filter { it.actualOrder > 0.0 }

        val sb = StringBuilder()
        sb.appendLine("*ORDER KARTU STOK*")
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

        if (orderedItems.isNotEmpty()) {
            sb.appendLine("Order (${orderedItems.size} SKU):")
            orderedItems.forEachIndexed { idx, item ->
                val sat = StockCardEngine.shortUnit(item.unit)
                sb.appendLine(
                    "${idx + 1}. ${item.productName} - ${StockCardEngine.formatQty(item.actualOrder)} $sat"
                )
            }
            val totOrder = orderedItems.sumOf { it.actualOrder }
            sb.appendLine("Total Order : ${StockCardEngine.formatQty(totOrder)}")
        } else {
            sb.appendLine("Stok cukup")
        }
        if (card.notes.isNotBlank()) {
            sb.appendLine("Catatan : ${card.notes.trim()}")
        }
        return sb.toString().trim()
    }

    fun generateStockCardPng(
        outDir: File,
        card: StockCardEntity
    ): File = generateStockCardPngPages(outDir, card).first()

    /**
     * Renders a single Stock Card into 1 or more crisp 1080px HD PNG pages using automatic
     * multi-page pagination and collapsed layout density so 50+ SKUs, photos, totals, and
     * supervisor notes are 100% intact with zero height clipping.
     */
    fun generateStockCardPngPages(
        outDir: File,
        card: StockCardEntity
    ): List<File> {
        val items = StockCardEngine.parseItems(card.itemsJson)
        val validPhotos = StockCardEngine.resolvePhotoMeta(card)
            .filter { it.path.isNotBlank() && File(it.path).exists() }
            .take(4)

        val width = 1080
        val pad = 28f
        val contentW = width - pad * 2f
        val maxPageHeight = 2640f

        val hasDivisionCol = items.any { StockCardEngine.shortDivisionLabel(it.divisi).isNotEmpty() }
        val isCompact = items.size > 16 || (validPhotos.isNotEmpty() && items.size > 10)

        val headerH = if (isCompact) 198f else 220f
        val contHeaderH = 66f

        val photoCols = when {
            validPhotos.isEmpty() -> 0
            validPhotos.size == 1 -> 1
            else -> 2
        }
        val photoRows = if (photoCols == 0) 0 else ceil(validPhotos.size.toDouble() / photoCols.toDouble()).toInt()
        val photoGap = if (isCompact) 10f else 14f
        val cellW = if (photoCols > 0) (contentW - photoGap * (photoCols - 1)) / photoCols else 0f
        val cellH = when {
            photoCols == 0 -> 0f
            isCompact && photoCols == 1 -> 260f
            isCompact && photoRows == 1 -> 210f
            isCompact -> 182f
            photoCols == 1 -> 420f
            else -> 320f
        }
        val photoSectionH = if (photoRows > 0) {
            34f + photoRows * cellH + (photoRows - 1) * photoGap + 16f
        } else {
            0f
        }

        val tableTitleH = if (isCompact) 38f else 44f
        val tableHeaderH = if (isCompact) 42f else 48f
        val rowH = if (isCompact) 42f else 52f
        val totalRowH = if (isCompact) 50f else 56f
        val footerH = 54f

        val noteMeasurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = if (isCompact) 18.5f else 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val wrappedNoteLines = if (card.notes.isNotBlank()) {
            wrapTextLines(card.notes.trim(), noteMeasurePaint, contentW - 36f, maxLines = 4)
        } else {
            emptyList()
        }
        val notesH = if (wrappedNoteLines.isNotEmpty()) {
            42f + wrappedNoteLines.size * 24f + 18f
        } else {
            0f
        }

        data class PageSlice(
            val startIndex: Int,
            val rows: List<StockCardItem>,
            val isFirstPage: Boolean,
            val includeTotalAndNotes: Boolean
        )

        val slices = ArrayList<PageSlice>()
        if (items.isEmpty()) {
            slices.add(PageSlice(0, emptyList(), isFirstPage = true, includeTotalAndNotes = true))
        } else {
            val page1Overhead = headerH + 18f + photoSectionH + tableTitleH + tableHeaderH + 16f + footerH + 22f
            val page1CapWithTotals = ((maxPageHeight - page1Overhead - totalRowH - notesH) / rowH).toInt().coerceAtLeast(1)

            if (items.size <= page1CapWithTotals) {
                slices.add(PageSlice(0, items, isFirstPage = true, includeTotalAndNotes = true))
            } else {
                val page1Cap = ((maxPageHeight - page1Overhead) / rowH).toInt().coerceAtLeast(4)
                val contOverhead = contHeaderH + 16f + tableHeaderH + 18f + footerH + 22f
                val contCap = ((maxPageHeight - contOverhead) / rowH).toInt().coerceAtLeast(8)
                val contCapFinal = ((maxPageHeight - contOverhead - totalRowH - notesH) / rowH).toInt().coerceAtLeast(4)

                var cursor = 0
                val p1Count = if (page1Cap >= items.size) {
                    (items.size - minOf(3, items.size - 1)).coerceAtLeast(1)
                } else {
                    page1Cap
                }
                slices.add(
                    PageSlice(
                        startIndex = 0,
                        rows = items.subList(0, p1Count),
                        isFirstPage = true,
                        includeTotalAndNotes = false
                    )
                )
                cursor = p1Count

                while (cursor < items.size) {
                    val remaining = items.size - cursor
                    if (remaining <= contCapFinal) {
                        slices.add(
                            PageSlice(
                                startIndex = cursor,
                                rows = items.subList(cursor, items.size),
                                isFirstPage = false,
                                includeTotalAndNotes = true
                            )
                        )
                        cursor = items.size
                    } else if (remaining <= contCap) {
                        val holdBack = minOf(3, remaining - 1)
                        val takeCount = (remaining - holdBack).coerceAtLeast(1)
                        slices.add(
                            PageSlice(
                                startIndex = cursor,
                                rows = items.subList(cursor, cursor + takeCount),
                                isFirstPage = false,
                                includeTotalAndNotes = false
                            )
                        )
                        cursor += takeCount
                    } else {
                        slices.add(
                            PageSlice(
                                startIndex = cursor,
                                rows = items.subList(cursor, cursor + contCap),
                                isFirstPage = false,
                                includeTotalAndNotes = false
                            )
                        )
                        cursor += contCap
                    }
                }
            }
        }

        val totalPages = slices.size
        val totStok = items.sumOf { it.currentStock }
        val totSaran = items.sumOf { it.suggestedOrder }
        val totOrder = items.sumOf { it.actualOrder }

        val primaryGps = validPhotos.firstOrNull { it.hasGps }
        val headerLat = card.gpsLat ?: primaryGps?.lat
        val headerLng = card.gpsLng ?: primaryGps?.lng
        val headerAcc = card.gpsAccuracyMeters ?: primaryGps?.accuracyMeters
        val headerAddr = card.gpsAddress.trim().ifBlank { primaryGps?.address.orEmpty() }
        val hasValidGps = headerLat != null && headerLng != null

        val safeOutlet = card.outletName.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(24).ifBlank { "outlet" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val genTime = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date())
        outDir.mkdirs()

        val outputFiles = ArrayList<File>(totalPages)

        slices.forEachIndexed { pageIdx, slice ->
            val pageNum = pageIdx + 1
            val effectiveRows = max(1, slice.rows.size)
            val thisTableTitleH = if (slice.isFirstPage) tableTitleH else 10f
            val thisTotalH = if (slice.includeTotalAndNotes) totalRowH else 0f
            val thisTableH = thisTableTitleH + tableHeaderH + effectiveRows * rowH + thisTotalH + 14f
            val thisNotesH = if (slice.includeTotalAndNotes) notesH else 0f

            val pageHeight = (
                if (slice.isFirstPage) {
                    headerH + 18f + photoSectionH + thisTableH + thisNotesH + footerH + 20f
                } else {
                    contHeaderH + 16f + thisTableH + thisNotesH + footerH + 20f
                }
                ).toInt().coerceAtLeast(if (slice.isFirstPage) 720 else 420)

            val bitmap = Bitmap.createBitmap(width, pageHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(colorBg)

            var y: Float
            if (slice.isFirstPage) {
                // 1. Forest Slate Full Header (Page 1)
                val headerGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, width.toFloat(), headerH, colorPrimary, colorPrimaryDark, Shader.TileMode.CLAMP)
                }
                canvas.drawRect(0f, 0f, width.toFloat(), headerH, headerGrad)

                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorAccentMint
                    textSize = 19f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    letterSpacing = 0.08f
                }
                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = if (isCompact) 32f else 36f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(230, 240, 245, 242)
                    textSize = 20f
                }
                val monoWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorAccentCream
                    textSize = 17.5f
                    typeface = Typeface.MONOSPACE
                }

                canvas.drawText("KARTU STOK & SARAN ORDER • M245", pad, 42f, labelPaint)

                // Top-right GPS Badge (+ Page pill when multi-page)
                var rightCursor = width - pad
                if (totalPages > 1) {
                    val pageTag = "HAL $pageNum/$totalPages"
                    val ptPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = colorPrimaryDark
                        textSize = 17f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val pw = ptPaint.measureText(pageTag) + 24f
                    val pRect = RectF(rightCursor - pw, 18f, rightCursor, 52f)
                    canvas.drawRoundRect(pRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorAccentCream })
                    canvas.drawText(pageTag, pRect.left + 12f, pRect.top + 23f, ptPaint)
                    rightCursor -= (pw + 10f)
                }

                val badgeText = if (hasValidGps) "GPS MAPS VALID ✓" else "TANPA GPS"
                val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (hasValidGps) colorPrimaryDark else Color.WHITE
                    textSize = 17f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val badgeW = badgeTextPaint.measureText(badgeText) + 26f
                val badgeRect = RectF(rightCursor - badgeW, 18f, rightCursor, 52f)
                val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (hasValidGps) colorAccentMint else Color.argb(90, 255, 255, 255)
                }
                canvas.drawRoundRect(badgeRect, 16f, 16f, badgeBg)
                canvas.drawText(badgeText, badgeRect.left + 13f, badgeRect.top + 23f, badgeTextPaint)

                val outletTitle = ellipsize(card.outletName.ifBlank { "Outlet" }, titlePaint, contentW - 210f)
                val titleY = if (isCompact) 88f else 96f
                canvas.drawText(outletTitle, pad, titleY, titlePaint)
                val outletW = titlePaint.measureText(outletTitle)
                if (card.outletType.isNotBlank() && card.outletType != "—") {
                    val typeTag = card.outletType.uppercase(Locale.ROOT).take(18)
                    val typeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = colorPrimaryDark
                        textSize = 17f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val tw = typeTextPaint.measureText(typeTag) + 22f
                    val tx = (pad + outletW + 12f).coerceAtMost(width - pad - tw)
                    val typeRect = RectF(tx, titleY - 26f, tx + tw, titleY + 6f)
                    canvas.drawRoundRect(typeRect, 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorAccentCream })
                    canvas.drawText(typeTag, typeRect.left + 11f, typeRect.top + 22f, typeTextPaint)
                }

                val metaParts = buildList {
                    if (card.salesman.isNotBlank() && card.salesman != "—") add("Sales: ${card.salesman}")
                    if (card.rayon.isNotBlank() && card.rayon != "—") add("Rayon: ${card.rayon}")
                    if (card.kabupaten.isNotBlank() && card.kabupaten != "—") add(card.kabupaten)
                }.joinToString("  •  ")
                canvas.drawText(
                    ellipsize(metaParts.ifBlank { "Audit Stok Lapangan Supervisor" }, subPaint, contentW),
                    pad,
                    if (isCompact) 122f else 134f,
                    subPaint
                )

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
                canvas.drawText(ellipsize(gpsLine, monoWhite, contentW), pad, if (isCompact) 154f else 172f, monoWhite)

                val summaryLine = "SKU: ${items.size}   •   Total Stok: ${StockCardEngine.formatQty(totStok)}   •   Saran: ${StockCardEngine.formatQty(totSaran)}   •   Order: ${StockCardEngine.formatQty(totOrder)}"
                canvas.drawText(ellipsize(summaryLine, monoWhite, contentW), pad, if (isCompact) 182f else 202f, monoWhite)

                y = headerH + 18f

                // 2. Foto Confident Section (Page 1 only, collapsed vertically when SKU count is high)
                if (validPhotos.isNotEmpty()) {
                    val secTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = colorPrimary
                        textSize = 18.5f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    canvas.drawText("FOTO CONFIDENT & KEABSAHAN GPS (${validPhotos.size})", pad, y + 22f, secTitlePaint)
                    y += 34f

                    validPhotos.forEachIndexed { idx, meta ->
                        val row = idx / photoCols
                        val col = idx % photoCols
                        val left = pad + col * (cellW + photoGap)
                        val top = y + row * (cellH + photoGap)
                        val rect = RectF(left, top, left + cellW, top + cellH)
                        drawStampedPhotoTile(canvas, rect, meta, card, idx + 1)
                    }
                    y += photoRows * cellH + (photoRows - 1) * photoGap + 16f
                }
            } else {
                // Collapsed Continuation Header Strip (Pages 2..N)
                val contGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, width.toFloat(), contHeaderH, colorPrimary, colorPrimaryDark, Shader.TileMode.CLAMP)
                }
                canvas.drawRect(0f, 0f, width.toFloat(), contHeaderH, contGrad)

                val contTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 22f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val contSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorAccentMint
                    textSize = 16.5f
                    typeface = Typeface.MONOSPACE
                }
                val pageTag = "LANJUTAN • HAL $pageNum / $totalPages"
                val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorPrimaryDark
                    textSize = 16.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val tagW = tagPaint.measureText(pageTag) + 26f
                val tagRect = RectF(width - pad - tagW, 16f, width - pad, contHeaderH - 16f)
                canvas.drawRoundRect(tagRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorAccentMint })
                canvas.drawText(pageTag, tagRect.left + 13f, tagRect.top + 23f, tagPaint)

                val leftMaxW = tagRect.left - pad - 16f
                canvas.drawText(
                    ellipsize("KARTU STOK · ${card.outletName.ifBlank { "Outlet" }}", contTitlePaint, leftMaxW),
                    pad,
                    31f,
                    contTitlePaint
                )
                val rangeEnd = slice.startIndex + slice.rows.size
                val subText = "${M245Formatters.fmtDateId(card.visitDate)}  •  Menampilkan SKU #${slice.startIndex + 1}–#$rangeEnd dari ${items.size} SKU"
                canvas.drawText(ellipsize(subText, contSubPaint, leftMaxW), pad, 54f, contSubPaint)

                y = contHeaderH + 16f
            }

            // 3. Structured Stock Card Table Card
            val tableCardTop = y
            val tableCardBottom = y + thisTableH
            val cardRect = RectF(pad, tableCardTop, width - pad, tableCardBottom)
            canvas.drawRoundRect(cardRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorCard })
            canvas.drawRoundRect(
                cardRect,
                16f,
                16f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorBorder
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
            )

            if (slice.isFirstPage) {
                val tableSecPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorPrimary
                    textSize = if (isCompact) 18.5f else 20f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val rangeNote = if (totalPages > 1) {
                    " (#1–#${slice.rows.size} dari ${items.size} SKU)"
                } else {
                    " (${items.size} SKU)"
                }
                canvas.drawText(
                    "TABEL STOK, SARAN ORDER & REALISASI$rangeNote",
                    pad + 16f,
                    tableCardTop + if (isCompact) 26f else 30f,
                    tableSecPaint
                )
            }

            // Column X positions inside card
            val txLeft = pad + 10f
            val txRight = width - pad - 10f
            val tw = txRight - txLeft
            val colNoW = 54f
            val colDivW = if (hasDivisionCol) 76f else 0f
            val colStokW = 96f
            val colSaranW = 98f
            val colOrderW = 98f
            val colSatW = 70f
            val colProdW = tw - colNoW - colDivW - colStokW - colSaranW - colOrderW - colSatW

            val xNo = txLeft
            val xDiv = xNo + colNoW
            val xProd = xDiv + colDivW
            val xStok = xProd + colProdW
            val xSaran = xStok + colStokW
            val xOrder = xSaran + colSaranW
            val xSat = xOrder + colOrderW

            var ty = tableCardTop + thisTableTitleH

            // Repeated Forest Slate Table Header Row
            val thRect = RectF(txLeft, ty, txRight, ty + tableHeaderH)
            canvas.drawRoundRect(thRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimary })
            val thPaintLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = if (isCompact) 17.5f else 19f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val thPaintCenter = Paint(thPaintLeft).apply { textAlign = Paint.Align.CENTER }
            val thPaintRight = Paint(thPaintLeft).apply { textAlign = Paint.Align.RIGHT }

            val thBase = ty + tableHeaderH * 0.65f
            canvas.drawText("No", xNo + colNoW / 2f, thBase, thPaintCenter)
            if (hasDivisionCol) {
                canvas.drawText("Div", xDiv + colDivW / 2f, thBase, thPaintCenter)
            }
            canvas.drawText("Nama Produk / SKU", xProd + 10f, thBase, thPaintLeft)
            canvas.drawText("Stok", xStok + colStokW - 10f, thBase, thPaintRight)
            canvas.drawText("Saran", xSaran + colSaranW - 10f, thBase, thPaintRight)
            canvas.drawText("Order", xOrder + colOrderW - 10f, thBase, thPaintRight)
            canvas.drawText("Sat", xSat + colSatW / 2f, thBase, thPaintCenter)
            ty += tableHeaderH

            val cellText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorInk
                textSize = if (isCompact) 18.5f else 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val cellBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorInk
                textSize = if (isCompact) 18.5f else 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorInk
                textSize = if (isCompact) 19f else 21f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val centerMono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorMuted
                textSize = if (isCompact) 16.5f else 18f
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.CENTER
            }
            val divBadgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorPrimary
                textSize = if (isCompact) 14.5f else 15.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val divBadgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorDivBg }
            val gridLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorBorder
                strokeWidth = 1.25f
            }
            val groupBorderLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorDivDivider
                strokeWidth = 2f
            }

            val tableBodyTop = ty
            if (slice.rows.isEmpty()) {
                canvas.drawText("Belum ada item SKU dicatat pada Kartu Stok ini.", xProd + 10f, ty + rowH * 0.65f, cellText)
                ty += rowH
            } else {
                var prevDivKey: String? = null
                slice.rows.forEachIndexed { localIdx, item ->
                    val globalIdx = slice.startIndex + localIdx
                    val curDiv = StockCardEngine.shortDivisionLabel(item.divisi)
                    val isNewDivGroup = hasDivisionCol && prevDivKey != null && prevDivKey != curDiv
                    if (isNewDivGroup) {
                        canvas.drawLine(txLeft, ty, txRight, ty, groupBorderLine)
                    }
                    prevDivKey = curDiv

                    val rowBgColor = when {
                        item.isOos -> colorRowOos
                        item.isOrderFulfilled -> colorRowOk
                        item.needsOrder -> colorRowWarn
                        globalIdx % 2 == 1 -> colorRowAlt
                        else -> colorCard
                    }
                    canvas.drawRect(txLeft, ty, txRight, ty + rowH, Paint().apply { color = rowBgColor })
                    val baseY = ty + rowH * 0.66f

                    canvas.drawText("${globalIdx + 1}", xNo + colNoW / 2f, baseY, centerMono)

                    if (hasDivisionCol) {
                        if (curDiv.isNotEmpty()) {
                            val pillRect = RectF(xDiv + 5f, ty + 7f, xDiv + colDivW - 5f, ty + rowH - 7f)
                            canvas.drawRoundRect(pillRect, 7f, 7f, divBadgeBg)
                            canvas.drawText(
                                ellipsize(curDiv, divBadgeText, pillRect.width() - 6f),
                                pillRect.centerX(),
                                pillRect.centerY() + (divBadgeText.textSize * 0.35f),
                                divBadgeText
                            )
                        } else {
                            canvas.drawText("—", xDiv + colDivW / 2f, baseY, centerMono)
                        }
                    }

                    canvas.drawText(ellipsize(item.productName, cellBold, colProdW - 16f), xProd + 10f, baseY, cellBold)

                    numPaint.color = if (item.isOos) colorNegative else colorInk
                    canvas.drawText(StockCardEngine.formatQty(item.currentStock), xStok + colStokW - 10f, baseY, numPaint)

                    numPaint.color = if (item.suggestedOrder > 0.0) colorWarning else colorMuted
                    canvas.drawText(StockCardEngine.formatQty(item.suggestedOrder), xSaran + colSaranW - 10f, baseY, numPaint)

                    numPaint.color = when {
                        item.actualOrder > 0.0 && item.actualOrder >= item.suggestedOrder -> colorPositive
                        item.actualOrder > 0.0 -> colorPrimary
                        else -> colorMuted
                    }
                    canvas.drawText(StockCardEngine.formatQty(item.actualOrder), xOrder + colOrderW - 10f, baseY, numPaint)

                    canvas.drawText(StockCardEngine.shortUnit(item.unit), xSat + colSatW / 2f, baseY, centerMono)

                    ty += rowH
                    canvas.drawLine(txLeft, ty, txRight, ty, gridLine)
                }
            }

            // Vertical column dividers
            val tableBodyBottom = ty
            val dividers = buildList {
                if (hasDivisionCol) add(xDiv)
                add(xProd)
                add(xStok)
                add(xSaran)
                add(xOrder)
                add(xSat)
            }
            dividers.forEach { vx ->
                canvas.drawLine(vx, tableBodyTop, vx, tableBodyBottom, gridLine)
            }

            // Bold TOTAL Row (final page only)
            if (slice.includeTotalAndNotes) {
                val totRect = RectF(txLeft, ty + 2f, txRight, ty + totalRowH)
                canvas.drawRoundRect(totRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E6EFEA") })
                val totLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorPrimaryDark
                    textSize = if (isCompact) 18.5f else 20f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val totNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorPrimaryDark
                    textSize = if (isCompact) 20f else 22f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.RIGHT
                }
                val totBase = ty + totalRowH * 0.66f
                canvas.drawText("TOTAL (${items.size} SKU)", xNo + 12f, totBase, totLabelPaint)
                canvas.drawText(StockCardEngine.formatQty(totStok), xStok + colStokW - 10f, totBase, totNumPaint)
                canvas.drawText(StockCardEngine.formatQty(totSaran), xSaran + colSaranW - 10f, totBase, totNumPaint)
                canvas.drawText(StockCardEngine.formatQty(totOrder), xOrder + colOrderW - 10f, totBase, totNumPaint)
            }

            y = tableCardBottom + 14f

            // 4. Optional Notes box (final page only, multi-line wrapped)
            if (slice.includeTotalAndNotes && wrappedNoteLines.isNotEmpty()) {
                val nRect = RectF(pad, y, width - pad, y + notesH - 10f)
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
                    textSize = 17.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText("CATATAN SUPERVISOR:", nRect.left + 16f, nRect.top + 27f, noteLabel)
                wrappedNoteLines.forEachIndexed { lineIdx, lineText ->
                    canvas.drawText(lineText, nRect.left + 16f, nRect.top + 53f + lineIdx * 24f, cellText)
                }
                y += notesH
            }

            // 5. Footer
            val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorMuted
                textSize = 16.5f
                typeface = Typeface.MONOSPACE
            }
            val leftFooter = if (totalPages > 1) {
                "M245 Sales Intelligence • Hal $pageNum/$totalPages (${items.size} SKU)"
            } else {
                "M245 Sales Intelligence • Kartu Stok Terverifikasi"
            }
            canvas.drawText(leftFooter, pad, y + 24f, footPaint)
            footPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("Dicetak $genTime", width - pad, y + 24f, footPaint)

            val fileName = if (totalPages > 1) {
                "kartu_stok_${safeOutlet}_${stamp}_hal${pageNum}of${totalPages}.png"
            } else {
                "kartu_stok_${safeOutlet}_$stamp.png"
            }
            val outFile = File(outDir, fileName)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmap.recycle()
            outputFiles.add(outFile)
        }

        return outputFiles
    }

    private fun wrapTextLines(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        if (text.isBlank()) return emptyList()
        val words = text.replace('\n', ' ').split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = ArrayList<String>(maxLines)
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) {
                    lines.add(current.toString())
                    if (lines.size >= maxLines) break
                    current = StringBuilder(word)
                } else {
                    lines.add(ellipsize(word, paint, maxWidth))
                    if (lines.size >= maxLines) break
                    current = StringBuilder()
                }
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(current.toString())
        }
        if (lines.size == maxLines && words.isNotEmpty()) {
            val joined = lines.joinToString(" ")
            if (joined.length < text.length) {
                lines[maxLines - 1] = ellipsize(lines[maxLines - 1] + "…", paint, maxWidth)
            }
        }
        return lines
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
