package com.example.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

data class FullTableImageRenderResult(
    val files: List<File>,
    val pageCount: Int,
    val totalRows: Int,
    val totalDataColumns: Int,
    val canvasWidth: Int
)

/**
 * Audited full-table PNG rendering engine for M245 active tabs.
 *
 * Guarantees:
 * - 100% of table columns rendered (auto-expanding canvas width + prepended continuous "No" column).
 * - 100% of table rows rendered (auto multi-page HD pagination, zero row truncation).
 * - Thin horizontal & vertical cell gridlines, repeated Forest Slate table headers,
 *   continuous row numbering, and per-page bitmap recycling to prevent OOM and WhatsApp blur.
 */
object FullTableImageRenderer {

    private const val MIN_CANVAS_WIDTH = 1160f
    private const val MAX_CANVAS_WIDTH = 3200f
    private const val MAX_PAGE_HEIGHT = 2520f
    private const val MAX_BITMAP_PIXELS = 8_200_000L

    private const val OUTER_PAD = 34f
    private const val CELL_PAD_X = 12f
    private const val CELL_PAD_Y = 9f
    private const val HEADER_PAD_Y = 11f
    private const val LINE_SPACING_BODY = 22f
    private const val LINE_SPACING_HEADER = 23f
    private const val MIN_ROW_HEIGHT = 42f
    private const val MIN_HEADER_HEIGHT = 54f
    private const val MAX_HEADER_LINES = 2
    private const val MAX_CELL_LINES = 3

    // M245 Warm Linen & Forest Slate palette
    private val COLOR_PRIMARY = Color.rgb(31, 78, 70)           // Deep Forest Slate
    private val COLOR_PRIMARY_DARK = Color.rgb(22, 59, 53)      // Deep Slate Edge
    private val COLOR_BG_LINEN = Color.rgb(246, 244, 239)       // Warm Linen
    private val COLOR_CARD = Color.rgb(255, 253, 249)           // Warm Ivory
    private val COLOR_ZEBRA = Color.rgb(248, 245, 238)          // Soft Oat Zebra
    private val COLOR_INDEX_EVEN = Color.rgb(241, 237, 228)     // Row-index tint (even)
    private val COLOR_INDEX_ODD = Color.rgb(235, 230, 219)      // Row-index tint (odd)
    private val COLOR_BORDER_OUTER = Color.rgb(205, 196, 181)   // Crisp table frame border
    private val COLOR_GRID_LINE = Color.rgb(218, 211, 198)      // Thin cell gridlines
    private val COLOR_HEADER_DIVIDER = Color.argb(64, 255, 255, 255)
    private val COLOR_KPI_BORDER = Color.rgb(224, 218, 206)
    private val COLOR_INK = Color.rgb(28, 35, 33)               // Deep Pine Charcoal
    private val COLOR_MUTED = Color.rgb(94, 106, 101)           // Muted Moss
    private val COLOR_BANNER_SUB = Color.rgb(215, 236, 229)     // Soft Sage
    private val COLOR_BADGE_BG = Color.argb(46, 255, 255, 255)

    private enum class ColAlignment { LEFT, CENTER, RIGHT }

    private data class ColumnSpec(
        val header: String,
        val isIndexCol: Boolean,
        val isNumeric: Boolean,
        val isPercent: Boolean,
        val alignment: ColAlignment,
        var width: Float
    )

    private data class MeasuredRow(
        val rowNumber: Int,
        val cellLines: List<List<String>>,
        val height: Float
    )

    private data class PageSlice(
        val pageIndex: Int,
        val isFirstPage: Boolean,
        val startRowIdx: Int,
        val endRowExclusive: Int,
        val rows: List<MeasuredRow>,
        val tableHeight: Float,
        val totalHeight: Int
    )

    fun renderPages(
        outputDir: File,
        baseFileNameWithoutExt: String,
        doc: ActivePageExportDocument
    ): FullTableImageRenderResult {
        outputDir.mkdirs()

        val paints = RenderPaints()
        val dataColCount = doc.headers.size

        // 1. Build column metadata (prepend "No" column + 100% of doc.headers)
        val colSpecs = buildColumnSpecs(doc)

        // 2. Pre-format every cell across 100% of rows and 100% of columns
        val formattedRows = buildFormattedRows(doc, colSpecs)

        // 3. Auto-measure ideal width for every column and expand canvas width cleanly
        val canvasWidth = computeColumnWidthsAndCanvasWidth(
            colSpecs = colSpecs,
            formattedRows = formattedRows,
            paints = paints
        )
        val innerWidth = canvasWidth - OUTER_PAD * 2f

        // 4. Wrap headers & every row's cells to determine exact heights
        val wrappedHeaders = colSpecs.map { spec ->
            wrapText(
                text = spec.header,
                paint = paints.tableHeader,
                maxWidth = max(24f, spec.width - CELL_PAD_X * 2f),
                maxLines = MAX_HEADER_LINES
            )
        }
        val maxHeaderLines = wrappedHeaders.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val tableHeaderHeight = max(
            MIN_HEADER_HEIGHT,
            maxHeaderLines * LINE_SPACING_HEADER + HEADER_PAD_Y * 2f
        )

        val measuredRows = formattedRows.mapIndexed { rowIdx, cells ->
            val linesPerCol = cells.mapIndexed { colIdx, text ->
                val spec = colSpecs[colIdx]
                val paint = when {
                    spec.isIndexCol -> paints.cellIndex
                    spec.isNumeric -> paints.cellNumeric
                    else -> paints.cellText
                }
                val maxLines = if (spec.isIndexCol || spec.isNumeric) 1 else MAX_CELL_LINES
                wrapText(
                    text = text,
                    paint = paint,
                    maxWidth = max(24f, spec.width - CELL_PAD_X * 2f),
                    maxLines = maxLines
                )
            }
            val maxLines = linesPerCol.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
            val rowHeight = max(MIN_ROW_HEIGHT, maxLines * LINE_SPACING_BODY + CELL_PAD_Y * 2f)
            MeasuredRow(
                rowNumber = rowIdx + 1,
                cellLines = linesPerCol,
                height = rowHeight
            )
        }

        // 5. Compute responsive KPI layout & slice all rows into safe HD pages
        val kpiCols = when {
            innerWidth >= 1860f -> min(6, max(1, doc.kpis.size))
            innerWidth >= 1100f -> min(3, max(1, doc.kpis.size))
            else -> min(2, max(1, doc.kpis.size))
        }
        val kpiRowsCount = if (doc.kpis.isEmpty()) 0 else ceil(doc.kpis.size.toDouble() / kpiCols).toInt()
        val kpiTileH = 88f
        val kpiGap = 14f
        val kpiSectionH = if (kpiRowsCount > 0) {
            kpiRowsCount * kpiTileH + (kpiRowsCount - 1) * kpiGap + 20f
        } else {
            0f
        }

        val safeMaxPageHeight = min(
            MAX_PAGE_HEIGHT,
            (MAX_BITMAP_PIXELS / canvasWidth.toLong().coerceAtLeast(1L)).toFloat()
        ).coerceAtLeast(1400f)

        val pages = paginateRows(
            measuredRows = measuredRows,
            tableHeaderHeight = tableHeaderHeight,
            kpiSectionH = kpiSectionH,
            maxPageHeight = safeMaxPageHeight
        )

        // 6. Render each page to an HD PNG file and recycle bitmap immediately
        val totalPages = pages.size
        val digitWidth = if (totalPages >= 100) 3 else 2
        val outputFiles = ArrayList<File>(totalPages)
        val bitmapWidthInt = canvasWidth.toInt()

        for (page in pages) {
            val fileName = if (totalPages == 1) {
                "$baseFileNameWithoutExt.png"
            } else {
                val pageNum = (page.pageIndex + 1).toString().padStart(digitWidth, '0')
                "${baseFileNameWithoutExt}_hal$pageNum.png"
            }
            val outFile = File(outputDir, fileName)
            renderSinglePage(
                outFile = outFile,
                bitmapWidth = bitmapWidthInt,
                innerWidth = innerWidth,
                doc = doc,
                colSpecs = colSpecs,
                wrappedHeaders = wrappedHeaders,
                tableHeaderHeight = tableHeaderHeight,
                kpiCols = kpiCols,
                kpiTileH = kpiTileH,
                kpiGap = kpiGap,
                page = page,
                totalPages = totalPages,
                totalRows = measuredRows.size,
                paints = paints
            )
            outputFiles.add(outFile)
        }

        return FullTableImageRenderResult(
            files = outputFiles,
            pageCount = totalPages,
            totalRows = measuredRows.size,
            totalDataColumns = dataColCount,
            canvasWidth = bitmapWidthInt
        )
    }

    private fun buildColumnSpecs(doc: ActivePageExportDocument): MutableList<ColumnSpec> {
        val specs = mutableListOf<ColumnSpec>()
        specs.add(
            ColumnSpec(
                header = "No",
                isIndexCol = true,
                isNumeric = true,
                isPercent = false,
                alignment = ColAlignment.CENTER,
                width = 68f
            )
        )

        doc.headers.forEachIndexed { colIdx, header ->
            val lower = header.lowercase(Locale.ROOT)
            val hasNumericValue = doc.rows.any { row -> row.getOrNull(colIdx) is Number }
            val isPercent = lower.contains("%")
            val isNumeric = hasNumericValue ||
                isPercent ||
                lower.contains("omset") ||
                lower.contains("avg") ||
                lower.contains("qty") ||
                lower.contains("karton") ||
                lower.contains("ktn") ||
                lower.contains("harga") ||
                lower.contains("tagih") ||
                lower.contains("insentif") ||
                lower.contains("stok") ||
                lower.contains("order") && !lower.contains("terakhir") ||
                lower == "oa" || lower == "ec" || lower == "dmp" ||
                lower == "faktur" || lower == "baris" || lower == "error" ||
                lower.contains("ukuran")

            val isCentered = !isNumeric && (
                lower.contains("tanggal") ||
                    lower == "jam" ||
                    lower == "mulai" ||
                    lower == "selesai" ||
                    lower == "status" ||
                    lower == "satuan" ||
                    lower == "tipe" ||
                    lower == "divisi" ||
                    lower == "ancaman" ||
                    lower == "prioritas" ||
                    lower == "pcode" ||
                    lower == "no outlet"
                )

            val alignment = when {
                isNumeric -> ColAlignment.RIGHT
                isCentered -> ColAlignment.CENTER
                else -> ColAlignment.LEFT
            }

            specs.add(
                ColumnSpec(
                    header = header,
                    isIndexCol = false,
                    isNumeric = isNumeric,
                    isPercent = isPercent,
                    alignment = alignment,
                    width = 110f
                )
            )
        }
        return specs
    }

    private fun buildFormattedRows(
        doc: ActivePageExportDocument,
        colSpecs: List<ColumnSpec>
    ): List<List<String>> {
        return doc.rows.mapIndexed { rowIdx, row ->
            val formatted = ArrayList<String>(colSpecs.size)
            formatted.add((rowIdx + 1).toString())
            doc.headers.indices.forEach { colIdx ->
                val spec = colSpecs[colIdx + 1]
                val raw = row.getOrNull(colIdx)
                formatted.add(
                    formatCellValue(
                        raw = raw,
                        isDecimal = colIdx in doc.decimalColumnIndices,
                        isPercent = spec.isPercent
                    )
                )
            }
            formatted
        }
    }

    private fun computeColumnWidthsAndCanvasWidth(
        colSpecs: MutableList<ColumnSpec>,
        formattedRows: List<List<String>>,
        paints: RenderPaints
    ): Float {
        // Measure each column from header + all row values
        colSpecs.forEachIndexed { colIdx, spec ->
            if (spec.isIndexCol) {
                val maxDigitsText = max(99, formattedRows.size).toString()
                val numW = paints.cellIndex.measureText(maxDigitsText) + CELL_PAD_X * 2f + 8f
                val headW = paints.tableHeader.measureText(spec.header) + CELL_PAD_X * 2f
                spec.width = max(62f, max(numW, headW)).coerceAtMost(96f)
            } else {
                val headerSingleW = paints.tableHeader.measureText(spec.header) + CELL_PAD_X * 2f + 4f
                // Header can gracefully wrap onto 2 lines, so use ~62% of long header width as min floor
                val headerFloorW = if (spec.header.contains(' ')) {
                    val longestWord = spec.header.split(' ').maxOfOrNull { paints.tableHeader.measureText(it) } ?: 60f
                    max(longestWord + CELL_PAD_X * 2f + 6f, min(headerSingleW, headerSingleW * 0.64f + 16f))
                } else {
                    headerSingleW
                }

                val cellPaint = if (spec.isNumeric) paints.cellNumeric else paints.cellText
                var maxCellW = 0f
                var sumCellW = 0f
                var sampleCount = 0
                for (row in formattedRows) {
                    val txt = row[colIdx]
                    if (txt.isNotEmpty() && txt != "—") {
                        val w = cellPaint.measureText(txt) + CELL_PAD_X * 2f + 6f
                        if (w > maxCellW) maxCellW = w
                        sumCellW += w
                        sampleCount++
                    }
                }
                val avgCellW = if (sampleCount > 0) sumCellW / sampleCount else 0f

                val minBound: Float
                val maxBound: Float
                val desiredW: Float
                if (spec.isNumeric) {
                    minBound = 88f
                    maxBound = 186f
                    desiredW = max(headerFloorW, maxCellW)
                } else if (spec.alignment == ColAlignment.CENTER) {
                    minBound = 92f
                    maxBound = 190f
                    desiredW = max(headerFloorW, maxCellW)
                } else {
                    minBound = 120f
                    maxBound = 300f
                    // Balance between average content width and max width so long notes wrap cleanly
                    val balancedTextW = if (maxCellW > 260f && avgCellW < 190f) {
                        max(avgCellW * 1.45f, 220f)
                    } else {
                        maxCellW
                    }
                    desiredW = max(headerFloorW, balancedTextW)
                }

                spec.width = desiredW.coerceIn(minBound, maxBound)
            }
        }

        val rawTableWidth = colSpecs.sumOf { it.width.toDouble() }.toFloat()
        val minTableWidth = MIN_CANVAS_WIDTH - OUTER_PAD * 2f
        val maxTableWidth = MAX_CANVAS_WIDTH - OUTER_PAD * 2f

        val finalTableWidth = when {
            rawTableWidth < minTableWidth -> {
                // Expand data columns proportionally to fill the crisp 1160px frame cleanly
                val indexW = colSpecs.first().width
                val dataSum = (rawTableWidth - indexW).coerceAtLeast(1f)
                val targetDataW = minTableWidth - indexW
                val factor = targetDataW / dataSum
                for (i in 1 until colSpecs.size) {
                    colSpecs[i].width *= factor
                }
                minTableWidth
            }
            rawTableWidth > maxTableWidth -> {
                // Fit within MAX_CANVAS_WIDTH safely while keeping every column legible
                val indexW = colSpecs.first().width
                val dataSum = (rawTableWidth - indexW).coerceAtLeast(1f)
                val targetDataW = maxTableWidth - indexW
                val factor = targetDataW / dataSum
                for (i in 1 until colSpecs.size) {
                    colSpecs[i].width = max(78f, colSpecs[i].width * factor)
                }
                colSpecs.sumOf { it.width.toDouble() }.toFloat()
            }
            else -> rawTableWidth
        }

        return ceil((finalTableWidth + OUTER_PAD * 2f).toDouble()).toFloat()
    }

    private fun paginateRows(
        measuredRows: List<MeasuredRow>,
        tableHeaderHeight: Float,
        kpiSectionH: Float,
        maxPageHeight: Float
    ): List<PageSlice> {
        val firstBannerH = 148f
        val contBannerH = 82f
        val bannerGap = 20f
        val footerAreaH = 54f
        val tableBottomPad = 4f

        if (measuredRows.isEmpty()) {
            val emptyTableH = tableHeaderHeight + 76f
            val totalH = (OUTER_PAD + firstBannerH + bannerGap + kpiSectionH + emptyTableH + footerAreaH).toInt()
                .coerceAtLeast(620)
            return listOf(
                PageSlice(
                    pageIndex = 0,
                    isFirstPage = true,
                    startRowIdx = 0,
                    endRowExclusive = 0,
                    rows = emptyList(),
                    tableHeight = emptyTableH,
                    totalHeight = totalH
                )
            )
        }

        val pages = mutableListOf<PageSlice>()
        var cursor = 0
        while (cursor < measuredRows.size) {
            val isFirst = pages.isEmpty()
            val topChromeH = if (isFirst) {
                OUTER_PAD + firstBannerH + bannerGap + kpiSectionH
            } else {
                OUTER_PAD + contBannerH + bannerGap
            }
            val availableForRows = (maxPageHeight - topChromeH - tableHeaderHeight - tableBottomPad - footerAreaH)
                .coerceAtLeast(180f)

            var usedRowH = 0f
            val startIdx = cursor
            val pageRows = mutableListOf<MeasuredRow>()
            while (cursor < measuredRows.size) {
                val candidate = measuredRows[cursor]
                if (pageRows.isNotEmpty() && usedRowH + candidate.height > availableForRows) {
                    break
                }
                pageRows.add(candidate)
                usedRowH += candidate.height
                cursor++
            }

            val tableH = tableHeaderHeight + usedRowH + tableBottomPad
            val totalH = ceil((topChromeH + tableH + footerAreaH).toDouble()).toInt()
            pages.add(
                PageSlice(
                    pageIndex = pages.size,
                    isFirstPage = isFirst,
                    startRowIdx = startIdx,
                    endRowExclusive = cursor,
                    rows = pageRows,
                    tableHeight = tableH,
                    totalHeight = totalH
                )
            )
        }
        return pages
    }

    private fun renderSinglePage(
        outFile: File,
        bitmapWidth: Int,
        innerWidth: Float,
        doc: ActivePageExportDocument,
        colSpecs: List<ColumnSpec>,
        wrappedHeaders: List<List<String>>,
        tableHeaderHeight: Float,
        kpiCols: Int,
        kpiTileH: Float,
        kpiGap: Float,
        page: PageSlice,
        totalPages: Int,
        totalRows: Int,
        paints: RenderPaints
    ) {
        val bitmap = Bitmap.createBitmap(bitmapWidth, page.totalHeight, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(COLOR_BG_LINEN)

            var y = OUTER_PAD
            val pageLabel = "Hal ${page.pageIndex + 1}/$totalPages"
            val summaryBadge = "$totalRows baris · ${doc.headers.size} kolom · $pageLabel"

            // 1. Top Banner (Full on Page 1, compact continuation header on Page 2..N)
            if (page.isFirstPage) {
                val bannerH = 148f
                val bannerRect = RectF(OUTER_PAD, y, OUTER_PAD + innerWidth, y + bannerH)
                paints.fill.color = COLOR_PRIMARY
                canvas.drawRoundRect(bannerRect, 20f, 20f, paints.fill)

                // Top-left brand eyebrow & top-right timestamp
                canvas.drawText("M245 SALES INTELLIGENCE · TABEL PENUH", OUTER_PAD + 26f, y + 36f, paints.bannerTag)
                val tsW = paints.bannerTag.measureText(doc.generatedAtLabel)
                canvas.drawText(doc.generatedAtLabel, OUTER_PAD + innerWidth - 26f - tsW, y + 36f, paints.bannerTag)

                // Right-side summary badge pill
                val badgeTextW = paints.bannerBadge.measureText(summaryBadge)
                val badgeW = badgeTextW + 28f
                val badgeH = 34f
                val badgeLeft = OUTER_PAD + innerWidth - 26f - badgeW
                val badgeTop = y + 58f
                paints.fill.color = COLOR_BADGE_BG
                canvas.drawRoundRect(
                    RectF(badgeLeft, badgeTop, badgeLeft + badgeW, badgeTop + badgeH),
                    17f,
                    17f,
                    paints.fill
                )
                canvas.drawText(summaryBadge, badgeLeft + 14f, badgeTop + 23f, paints.bannerBadge)

                val titleMaxW = max(220f, badgeLeft - (OUTER_PAD + 26f) - 20f)
                canvas.drawText(truncateText(doc.title, paints.bannerTitle, titleMaxW), OUTER_PAD + 26f, y + 86f, paints.bannerTitle)

                val subText = listOf(doc.subtitle, doc.filterSummary).filter { it.isNotBlank() }.joinToString(" · ")
                canvas.drawText(truncateText(subText, paints.bannerSub, innerWidth - 52f), OUTER_PAD + 26f, y + 124f, paints.bannerSub)

                y += bannerH + 20f

                // 2. KPI Summary Cards (Page 1 only)
                if (doc.kpis.isNotEmpty()) {
                    val tileW = (innerWidth - kpiGap * (kpiCols - 1)) / kpiCols.toFloat()
                    doc.kpis.forEachIndexed { idx, (label, value) ->
                        val r = idx / kpiCols
                        val c = idx % kpiCols
                        val left = OUTER_PAD + c * (tileW + kpiGap)
                        val top = y + r * (kpiTileH + kpiGap)
                        val rect = RectF(left, top, left + tileW, top + kpiTileH)
                        paints.fill.color = COLOR_CARD
                        canvas.drawRoundRect(rect, 14f, 14f, paints.fill)
                        paints.stroke.color = COLOR_KPI_BORDER
                        paints.stroke.strokeWidth = 1.5f
                        canvas.drawRoundRect(rect, 14f, 14f, paints.stroke)

                        canvas.drawText(truncateText(label, paints.kpiLabel, tileW - 28f), left + 16f, top + 30f, paints.kpiLabel)
                        canvas.drawText(truncateText(value, paints.kpiValue, tileW - 28f), left + 16f, top + 68f, paints.kpiValue)
                    }
                    val kpiRows = ceil(doc.kpis.size.toDouble() / kpiCols).toInt()
                    y += kpiRows * kpiTileH + (kpiRows - 1) * kpiGap + 20f
                }
            } else {
                val contH = 82f
                val bannerRect = RectF(OUTER_PAD, y, OUTER_PAD + innerWidth, y + contH)
                paints.fill.color = COLOR_PRIMARY
                canvas.drawRoundRect(bannerRect, 16f, 16f, paints.fill)

                val contBadge = "Lanjutan · Baris ${page.startRowIdx + 1}–${page.endRowExclusive} dari $totalRows · $pageLabel"
                val badgeW = paints.bannerBadge.measureText(contBadge) + 28f
                val badgeH = 34f
                val badgeLeft = OUTER_PAD + innerWidth - 22f - badgeW
                val badgeTop = y + (contH - badgeH) / 2f
                paints.fill.color = COLOR_BADGE_BG
                canvas.drawRoundRect(RectF(badgeLeft, badgeTop, badgeLeft + badgeW, badgeTop + badgeH), 17f, 17f, paints.fill)
                canvas.drawText(contBadge, badgeLeft + 14f, badgeTop + 23f, paints.bannerBadge)

                val leftMaxW = max(200f, badgeLeft - (OUTER_PAD + 24f) - 18f)
                canvas.drawText(truncateText(doc.title, paints.contTitle, leftMaxW), OUTER_PAD + 24f, y + 36f, paints.contTitle)
                canvas.drawText(truncateText(doc.filterSummary, paints.bannerSub, leftMaxW), OUTER_PAD + 24f, y + 63f, paints.bannerSub)

                y += contH + 20f
            }

            // 3. Full-Column Table with Crisp Gridlines & Row Numbers
            val tableLeft = OUTER_PAD
            val tableTop = y
            val tableRight = OUTER_PAD + innerWidth
            val tableBottom = y + page.tableHeight
            val tableRect = RectF(tableLeft, tableTop, tableRight, tableBottom)
            val cornerR = 14f

            // Clip inside rounded frame so header/zebra fills align seamlessly with the outer border
            canvas.save()
            val clipPath = Path().apply {
                addRoundRect(tableRect, cornerR, cornerR, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)

            // Base ivory card fill
            paints.fill.color = COLOR_CARD
            canvas.drawRect(tableRect, paints.fill)

            // Table Header Strip (Forest Slate)
            paints.fill.color = COLOR_PRIMARY
            canvas.drawRect(tableLeft, tableTop, tableRight, tableTop + tableHeaderHeight, paints.fill)

            // Header column labels + subtle vertical dividers
            var colX = tableLeft
            colSpecs.forEachIndexed { colIdx, spec ->
                val colRight = if (colIdx == colSpecs.lastIndex) tableRight else colX + spec.width
                val lines = wrappedHeaders[colIdx]
                val blockH = lines.size * LINE_SPACING_HEADER
                var lineBaseline = tableTop + (tableHeaderHeight - blockH) / 2f + 17f
                lines.forEach { line ->
                    val tw = paints.tableHeader.measureText(line)
                    val tx = when (spec.alignment) {
                        ColAlignment.RIGHT -> colRight - CELL_PAD_X - tw
                        ColAlignment.CENTER -> colX + ((colRight - colX) - tw) / 2f
                        ColAlignment.LEFT -> colX + CELL_PAD_X
                    }
                    canvas.drawText(line, tx, lineBaseline, paints.tableHeader)
                    lineBaseline += LINE_SPACING_HEADER
                }
                if (colIdx < colSpecs.lastIndex) {
                    paints.gridLine.color = COLOR_HEADER_DIVIDER
                    paints.gridLine.strokeWidth = 1.2f
                    canvas.drawLine(colRight, tableTop + 6f, colRight, tableTop + tableHeaderHeight - 6f, paints.gridLine)
                }
                colX = colRight
            }

            // Bottom edge rule under table header
            paints.gridLine.color = COLOR_PRIMARY_DARK
            paints.gridLine.strokeWidth = 1.8f
            canvas.drawLine(tableLeft, tableTop + tableHeaderHeight, tableRight, tableTop + tableHeaderHeight, paints.gridLine)

            // Table Body Rows
            val bodyTop = tableTop + tableHeaderHeight
            if (page.rows.isEmpty()) {
                canvas.drawText(
                    "Belum ada baris data pada halaman aktif.",
                    tableLeft + 24f,
                    bodyTop + 44f,
                    paints.footer
                )
            } else {
                var rowY = bodyTop
                val indexColWidth = colSpecs.first().width

                page.rows.forEachIndexed { localIdx, row ->
                    val isOdd = localIdx % 2 == 1
                    val rowBottom = rowY + row.height

                    // Alternating zebra row fill
                    if (isOdd) {
                        paints.fill.color = COLOR_ZEBRA
                        canvas.drawRect(tableLeft, rowY, tableRight, rowBottom, paints.fill)
                    }

                    // Distinct warm-tinted anchor strip for the "No" column
                    paints.fill.color = if (isOdd) COLOR_INDEX_ODD else COLOR_INDEX_EVEN
                    canvas.drawRect(tableLeft, rowY, tableLeft + indexColWidth, rowBottom, paints.fill)

                    // Draw cell text across all columns
                    var cellX = tableLeft
                    colSpecs.forEachIndexed { colIdx, spec ->
                        val cellRight = if (colIdx == colSpecs.lastIndex) tableRight else cellX + spec.width
                        val cellLines = row.cellLines[colIdx]
                        val paint = when {
                            spec.isIndexCol -> paints.cellIndex
                            spec.isNumeric -> paints.cellNumeric
                            else -> paints.cellText
                        }
                        val blockH = cellLines.size * LINE_SPACING_BODY
                        var baseline = rowY + (row.height - blockH) / 2f + 16f
                        cellLines.forEach { line ->
                            val tw = paint.measureText(line)
                            val tx = when (spec.alignment) {
                                ColAlignment.RIGHT -> cellRight - CELL_PAD_X - tw
                                ColAlignment.CENTER -> cellX + ((cellRight - cellX) - tw) / 2f
                                ColAlignment.LEFT -> cellX + CELL_PAD_X
                            }
                            canvas.drawText(line, tx, baseline, paint)
                            baseline += LINE_SPACING_BODY
                        }
                        cellX = cellRight
                    }

                    // Thin horizontal gridline under each row
                    paints.gridLine.color = COLOR_GRID_LINE
                    paints.gridLine.strokeWidth = 1.15f
                    canvas.drawLine(tableLeft, rowBottom, tableRight, rowBottom, paints.gridLine)

                    rowY = rowBottom
                }

                // Thin vertical gridlines spanning the entire body height for every column boundary
                paints.gridLine.color = COLOR_GRID_LINE
                paints.gridLine.strokeWidth = 1.15f
                var vx = tableLeft
                for (colIdx in 0 until colSpecs.lastIndex) {
                    vx += colSpecs[colIdx].width
                    canvas.drawLine(vx, bodyTop, vx, rowY, paints.gridLine)
                }
            }

            canvas.restore()

            // Crisp outer rounded border frame
            paints.stroke.color = COLOR_BORDER_OUTER
            paints.stroke.strokeWidth = 1.8f
            canvas.drawRoundRect(tableRect, cornerR, cornerR, paints.stroke)

            // 4. Footer Row (Page indicator, row range, total columns)
            val footerBaseline = page.totalHeight - 20f
            val footerLeft = "M245 Sales Intelligence · ${doc.title}"
            val footerRight = if (totalRows == 0) {
                "Halaman ${page.pageIndex + 1} / $totalPages · 0 Baris · ${doc.headers.size} Kolom"
            } else {
                "Halaman ${page.pageIndex + 1} / $totalPages · Baris ${page.startRowIdx + 1}–${page.endRowExclusive} dari $totalRows · ${doc.headers.size} Kolom"
            }
            val rightW = paints.footerBold.measureText(footerRight)
            val leftMaxW = max(160f, innerWidth - rightW - 24f)
            canvas.drawText(truncateText(footerLeft, paints.footer, leftMaxW), OUTER_PAD + 4f, footerBaseline, paints.footer)
            canvas.drawText(footerRight, OUTER_PAD + innerWidth - 4f - rightW, footerBaseline, paints.footerBold)

            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, fos)
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun formatCellValue(
        raw: Any?,
        isDecimal: Boolean,
        isPercent: Boolean
    ): String {
        val localeId = Locale("id", "ID")
        return when (raw) {
            null -> "—"
            is Int -> {
                val base = String.format(localeId, "%,d", raw)
                if (isPercent) "$base%" else base
            }
            is Long -> {
                if (isPercent) {
                    "${String.format(localeId, "%,d", raw)}%"
                } else if (raw >= 1_000_000L || raw <= -1_000_000L) {
                    M245Formatters.compactRp(raw.toDouble())
                } else {
                    String.format(localeId, "%,d", raw)
                }
            }
            is Double -> {
                if (!raw.isFinite()) {
                    "—"
                } else if (isPercent) {
                    "${String.format(localeId, "%.1f", raw)}%"
                } else if (isDecimal) {
                    String.format(localeId, "%.1f", raw)
                } else if (raw >= 1_000_000.0 || raw <= -1_000_000.0) {
                    M245Formatters.compactRp(raw)
                } else {
                    String.format(localeId, "%,d", raw.roundToLong())
                }
            }
            is Float -> {
                if (!raw.isFinite()) {
                    "—"
                } else if (isPercent) {
                    "${String.format(localeId, "%.1f", raw)}%"
                } else {
                    String.format(localeId, "%.1f", raw)
                }
            }
            else -> raw.toString().trim().ifBlank { "—" }
        }
    }

    private fun wrapText(
        text: String,
        paint: Paint,
        maxWidth: Float,
        maxLines: Int
    ): List<String> {
        val clean = text.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return listOf("—")
        if (maxLines <= 1 || paint.measureText(clean) <= maxWidth) {
            return listOf(truncateText(clean, paint, maxWidth))
        }

        val words = clean.split(' ')
        val lines = mutableListOf<String>()
        var current = StringBuilder()

        var idx = 0
        while (idx < words.size) {
            val word = words[idx]
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current.clear()
                current.append(candidate)
                idx++
            } else {
                if (current.isNotEmpty()) {
                    if (lines.size == maxLines - 1) {
                        val rest = (listOf(current.toString()) + words.subList(idx, words.size)).joinToString(" ")
                        lines.add(truncateText(rest, paint, maxWidth))
                        return lines
                    }
                    lines.add(current.toString())
                    current.clear()
                } else {
                    // Single word wider than maxWidth
                    if (lines.size == maxLines - 1) {
                        val rest = words.subList(idx, words.size).joinToString(" ")
                        lines.add(truncateText(rest, paint, maxWidth))
                        return lines
                    }
                    val fitCount = paint.breakText(word, true, maxWidth, null).coerceAtLeast(1)
                    lines.add(word.substring(0, fitCount))
                    val remainder = word.substring(fitCount)
                    if (remainder.isNotEmpty()) {
                        current.append(remainder)
                    }
                    idx++
                }
            }
        }
        if (current.isNotEmpty()) {
            lines.add(truncateText(current.toString(), paint, maxWidth))
        }
        return if (lines.isEmpty()) listOf("—") else lines
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 8f) return ""
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val ellW = paint.measureText(ellipsis)
        val avail = (maxWidth - ellW).coerceAtLeast(0f)
        val count = paint.breakText(text, true, avail, null).coerceAtLeast(1)
        return text.substring(0, min(count, text.length)).trimEnd() + ellipsis
    }

    private class RenderPaints {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val gridLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.15f
            color = COLOR_GRID_LINE
        }
        val bannerTag = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BANNER_SUB
            textSize = 16.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bannerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 31f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val contTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bannerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BANNER_SUB
            textSize = 17.5f
            typeface = Typeface.SANS_SERIF
        }
        val bannerBadge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val kpiLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 15.5f
            typeface = Typeface.SANS_SERIF
        }
        val kpiValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val tableHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellIndex = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 16f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val cellText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 16.5f
            typeface = Typeface.SANS_SERIF
        }
        val cellNumeric = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 16f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 15.5f
            typeface = Typeface.SANS_SERIF
        }
        val footerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY
            textSize = 15.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
}
