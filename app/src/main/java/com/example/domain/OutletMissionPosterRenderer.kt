package com.example.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.data.local.OutletFollowUpEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class OutletMissionPosterResult(
    val files: List<File>,
    val pageCount: Int,
    val outletCount: Int
)

/**
 * Renderer Kartu Misi Outlet Multi-Halaman Ultra-HD (Grid 2 Kolom 2160px, Bergaya Kartu).
 *
 * - Untuk >= 2 toko: menyusun kartu putih bersih 2 kolom ke samping (1034px/kolom) dan mengalir ke bawah
 *   mengikuti jumlah toko, dengan penyamaan tinggi kartu per baris serta pemisahan halaman otomatis.
 * - Untuk 1 toko tunggal: memakai kanvas 1 kolom 1240px agar proporsional tanpa ruang kosong.
 * - Halaman 1 menampilkan banner ringkas Forest Slate + 4 KPI + bar judul, diikuti grid kartu 2 kolom.
 * - Setiap kartu bergaya kartu terpisah (bukan tabel):
 *   1. "01. Nama Toko ★" (Hijau jika OA, Merah jika NON OA)
 *   2. "Retail · OA" / "Retail · NON OA"
 *   3. "GAP: -1JT" (Merah jika minus, Hijau jika surplus)
 *   4. "Order terakhir: 15 hari lalu (02/02/2026)"
 *   5. "AVG 5W: 2JT | AVG 13W: 3JT | LM: 2.5JT | MTD: 12JT"
 *   6. Daftar bernomor 1–4 berbasis nama aturan Pengaturan (zero truncation)
 *   7. Kotak Insight kuning lembut (#FFF6D3) dengan ikon bohlam vektor tajam.
 */
object OutletMissionPosterRenderer {

    const val CANVAS_WIDTH_TWO_COL = 2160
    const val CANVAS_WIDTH_SINGLE_COL = 1240

    private const val MAX_PAGE_HEIGHT = 2820f
    private const val OUTER_PAD_TWO_COL = 36f
    private const val OUTER_PAD_SINGLE_COL = 28f
    private const val COL_GAP = 20f
    private const val ROW_GAP = 18f
    private const val CARD_PAD_X = 22f
    private const val CARD_PAD_Y = 18f
    private const val MISSION_LINE_H = 25f
    private const val MISSION_CONT_INDENT = 24f
    private const val INSIGHT_LINE_H = 23f
    private const val INSIGHT_PAD_X = 14f
    private const val INSIGHT_PAD_Y = 11f
    private const val INSIGHT_ICON_GAP = 24f
    private const val NOTE_LINE_H = 20f

    // Cool Mist page backdrop + Pure White cards + M245 Forest Slate header + Warm Yellow Insight
    private val COLOR_PRIMARY = Color.rgb(31, 78, 70)
    private val COLOR_BG_PAGE = Color.rgb(236, 239, 241)
    private val COLOR_CARD = Color.WHITE
    private val COLOR_CARD_SHADOW = Color.argb(18, 15, 23, 42)
    private val COLOR_BORDER = Color.rgb(220, 225, 229)
    private val COLOR_BORDER_PRIORITY = Color.rgb(224, 166, 58)
    private val COLOR_INK = Color.rgb(26, 34, 32)
    private val COLOR_SUBTITLE = Color.rgb(84, 97, 104)
    private val COLOR_MUTED = Color.rgb(106, 118, 125)
    private val COLOR_BANNER_SUB = Color.rgb(215, 236, 229)
    private val COLOR_BADGE_BG = Color.argb(46, 255, 255, 255)

    private val COLOR_POS = Color.rgb(22, 121, 75)
    private val COLOR_WARN = Color.rgb(154, 93, 10)
    private val COLOR_NEG = Color.rgb(198, 40, 40)

    private val COLOR_INSIGHT_BG = Color.rgb(255, 246, 211)
    private val COLOR_INSIGHT_BORDER = Color.rgb(241, 223, 151)
    private val COLOR_INSIGHT_INK = Color.rgb(46, 38, 16)
    private val COLOR_BULB_FILL = Color.rgb(244, 180, 0)
    private val COLOR_BULB_HIGHLIGHT = Color.rgb(255, 232, 130)
    private val COLOR_BULB_STROKE = Color.rgb(176, 121, 0)
    private val COLOR_BULB_BASE = Color.rgb(110, 106, 92)

    private data class InlineWrappedBlock(
        val prefixText: String,
        val prefixWidth: Float,
        val firstLineRemainder: String,
        val continuationLines: List<String>,
        val lineCount: Int
    )

    private data class PillarLineLayout(
        val isComplete: Boolean,
        val block: InlineWrappedBlock,
        val height: Float
    )

    private data class MeasuredOutletCard(
        val indexNumber: Int,
        val row: OutletMonitoringRow,
        val followUp: OutletFollowUpEntity?,
        val showSalesmanMeta: Boolean,
        val pillarLines: List<PillarLineLayout>,
        val insightBlock: InlineWrappedBlock?,
        val insightBoxHeight: Float,
        val noteLines: List<String>,
        val cardHeight: Float
    )

    private data class CardRowPair(
        val left: MeasuredOutletCard,
        val right: MeasuredOutletCard?,
        val rowHeight: Float
    )

    private data class CardPage(
        val pageIndex: Int,
        val isFirstPage: Boolean,
        val startIndex: Int,
        val endIndexExclusive: Int,
        val rowPairs: List<CardRowPair>,
        val totalHeight: Int
    )

    fun estimatePageCount(rows: List<OutletMonitoringRow>): Int {
        if (rows.isEmpty()) return 0
        if (rows.size == 1) return 1
        val totalPairs = (rows.size + 1) / 2
        val avgRowH = 368f + ROW_GAP
        val firstAvail = MAX_PAGE_HEIGHT - 384f
        val nextAvail = MAX_PAGE_HEIGHT - 156f
        val firstPairs = max(1, (firstAvail / avgRowH).toInt())
        if (totalPairs <= firstPairs) return 1
        val remPairs = totalPairs - firstPairs
        val perNextPairs = max(1, (nextAvail / avgRowH).toInt())
        return 1 + ceil(remPairs.toDouble() / perNextPairs.toDouble()).toInt()
    }

    fun renderPages(
        outputDir: File,
        title: String,
        filterSummary: String,
        rows: List<OutletMonitoringRow>,
        followUps: Map<String, OutletFollowUpEntity>
    ): OutletMissionPosterResult {
        outputDir.mkdirs()
        val useTwoColumns = rows.size >= 2
        val canvasWidth = if (useTwoColumns) CANVAS_WIDTH_TWO_COL else CANVAS_WIDTH_SINGLE_COL
        val outerPad = if (useTwoColumns) OUTER_PAD_TWO_COL else OUTER_PAD_SINGLE_COL
        val innerWidth = canvasWidth - outerPad * 2f
        val cardWidth = if (useTwoColumns) (innerWidth - COL_GAP) / 2f else innerWidth

        val paints = PosterPaints(isWideCanvas = useTwoColumns)
        val generatedAt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(Date())
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val baseName = "m245_misi_outlet_$stamp"

        val showSalesmanMeta = rows
            .map { it.salesman.trim() }
            .filter { it.isNotEmpty() && it != "—" }
            .distinct()
            .size > 1

        val measuredCards = rows.mapIndexed { idx, row ->
            measureCard(
                indexNumber = idx + 1,
                row = row,
                followUp = followUps[row.key],
                showSalesmanMeta = showSalesmanMeta,
                cardWidth = cardWidth,
                paints = paints
            )
        }

        val rowPairs = buildRowPairs(measuredCards, useTwoColumns)
        val pages = paginateRowPairs(rowPairs, outerPad, useTwoColumns)
        val totalPages = pages.size
        val digitW = if (totalPages >= 100) 3 else 2
        val outFiles = ArrayList<File>(totalPages)

        val totalOmset = rows.sumOf { it.capaiOms }
        val totalGap = rows.sumOf { it.gapOms }
        val totalItems = rows.sumOf { it.mission.totalItems }
        val totalFulfilled = rows.sumOf { it.mission.totalFulfilled }
        val missionPct = if (totalItems > 0) (totalFulfilled.toDouble() / totalItems.toDouble()) * 100.0 else 0.0
        val pendingOutlets = rows.count { it.mission.hasPendingMission }

        val kpis = listOf(
            "Total MTD (${rows.size} Toko)" to M245Formatters.compactRp(totalOmset),
            "Total Gap Omset" to "${if (totalGap >= 0.0) "+" else ""}${M245Formatters.compactRp(totalGap)}",
            "Kepatuhan Misi" to if (totalItems > 0) "${M245Formatters.pct(missionPct)} ($totalFulfilled/$totalItems)" else "Belum Ada Rule",
            "Toko Masih Ada PR" to "${M245Formatters.fmtInt(pendingOutlets)} dari ${M245Formatters.fmtInt(rows.size)} toko"
        )

        for (page in pages) {
            val fileName = if (totalPages == 1) {
                "$baseName.png"
            } else {
                val pNum = (page.pageIndex + 1).toString().padStart(digitW, '0')
                "${baseName}_hal$pNum.png"
            }
            val file = File(outputDir, fileName)
            renderSinglePage(
                outFile = file,
                canvasWidth = canvasWidth,
                outerPad = outerPad,
                innerWidth = innerWidth,
                cardWidth = cardWidth,
                useTwoColumns = useTwoColumns,
                title = title,
                filterSummary = filterSummary,
                generatedAt = generatedAt,
                kpis = kpis,
                page = page,
                totalPages = totalPages,
                totalOutlets = rows.size,
                paints = paints
            )
            outFiles.add(file)
        }

        return OutletMissionPosterResult(
            files = outFiles,
            pageCount = totalPages,
            outletCount = rows.size
        )
    }

    private fun buildRowPairs(
        cards: List<MeasuredOutletCard>,
        useTwoColumns: Boolean
    ): List<CardRowPair> {
        if (cards.isEmpty()) return emptyList()
        if (!useTwoColumns) {
            return cards.map { CardRowPair(left = it, right = null, rowHeight = it.cardHeight) }
        }
        val pairs = ArrayList<CardRowPair>((cards.size + 1) / 2)
        var i = 0
        while (i < cards.size) {
            val left = cards[i]
            val right = cards.getOrNull(i + 1)
            val rowH = max(left.cardHeight, right?.cardHeight ?: 0f)
            pairs.add(CardRowPair(left = left, right = right, rowHeight = rowH))
            i += 2
        }
        return pairs
    }

    private fun measureCard(
        indexNumber: Int,
        row: OutletMonitoringRow,
        followUp: OutletFollowUpEntity?,
        showSalesmanMeta: Boolean,
        cardWidth: Float,
        paints: PosterPaints
    ): MeasuredOutletCard {
        val contentW = cardWidth - CARD_PAD_X * 2f

        val activePillars = buildList {
            if (row.mission.focus.isApplicable) add("Produk Fokus" to row.mission.focus)
            if (row.mission.npl.isApplicable) add("NPL" to row.mission.npl)
            if (row.mission.program.isApplicable) add("Program Berjalan" to row.mission.program)
            if (row.mission.mustHave.isApplicable) add("Must Have SKU" to row.mission.mustHave)
            row.mission.customPillars.forEach { custom ->
                if (custom.status.isApplicable) add(custom.title to custom.status)
            }
        }

        val pillars = activePillars.mapIndexed { idx, (title, status) ->
            val prefix = "${idx + 1}. $title ${status.scoreText}: "
            val bodyText = if (status.isComplete) "-" else status.missingText
            val block = wrapInlinePrefixed(
                prefix = prefix,
                prefixPaint = paints.missionLabel,
                body = bodyText,
                bodyPaint = paints.missionValue,
                totalWidth = contentW,
                contIndent = MISSION_CONT_INDENT
            )
            PillarLineLayout(
                isComplete = status.isComplete,
                block = block,
                height = max(MISSION_LINE_H, block.lineCount * MISSION_LINE_H)
            )
        }

        val resolvedInsight = row.mission.actionInsight.ifBlank {
            if (row.mission.hasAnyApplicable) {
                OutletMissionEngine.synthesizeInsight(row.mission, row.gapOms).first
            } else {
                ""
            }
        }
        val insightTextMaxW = contentW - INSIGHT_PAD_X * 2f
        val insightBlock = if (resolvedInsight.isNotBlank()) {
            wrapInlinePrefixedWithFirstLineIndent(
                firstLineIndent = INSIGHT_ICON_GAP,
                prefix = "Insight: ",
                prefixPaint = paints.insightLabel,
                body = resolvedInsight,
                bodyPaint = paints.insightBody,
                totalWidth = insightTextMaxW
            )
        } else {
            null
        }
        val insightBoxH = if (insightBlock != null) {
            INSIGHT_PAD_Y * 2f + insightBlock.lineCount * INSIGHT_LINE_H
        } else {
            0f
        }

        val noteRaw = buildString {
            if (followUp != null) {
                val st = OutletFollowUpStatus.fromCode(followUp.status)
                if (st != OutletFollowUpStatus.NONE) append("[${st.label}] ")
                if (followUp.note.isNotBlank()) append(followUp.note.trim())
                if (followUp.nextVisitDate.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append("Kunjungi: ${M245Formatters.fmtDateSlash(followUp.nextVisitDate)}")
                }
            }
        }
        val noteLines = if (noteRaw.isNotBlank()) {
            wrapTextUnlimited("Catatan: $noteRaw", paints.noteText, contentW)
        } else {
            emptyList()
        }

        val row1H = 29f // 01. Toko Indah ★
        val row2H = 23f // Retail · OA
        val row3H = 25f // GAP: -1JT
        val row4H = 22f // Order terakhir: ...
        val row5H = 26f // AVG 5W: ... | AVG 13W: ... | LM: ... | MTD: ...
        val pillarsH = if (pillars.isNotEmpty()) {
            7f + pillars.sumOf { it.height.toDouble() }.toFloat()
        } else {
            0f
        }
        val insightSectionH = if (insightBoxH > 0f) 10f + insightBoxH else 0f
        val noteH = if (noteLines.isNotEmpty()) 8f + noteLines.size * NOTE_LINE_H else 0f

        val totalH = CARD_PAD_Y +
            row1H + 3f +
            row2H + 4f +
            row3H + 3f +
            row4H + 5f +
            row5H +
            pillarsH +
            insightSectionH +
            noteH +
            CARD_PAD_Y

        return MeasuredOutletCard(
            indexNumber = indexNumber,
            row = row,
            followUp = followUp,
            showSalesmanMeta = showSalesmanMeta,
            pillarLines = pillars,
            insightBlock = insightBlock,
            insightBoxHeight = insightBoxH,
            noteLines = noteLines,
            cardHeight = totalH
        )
    }

    private fun paginateRowPairs(
        rowPairs: List<CardRowPair>,
        outerPad: Float,
        useTwoColumns: Boolean
    ): List<CardPage> {
        val firstBannerH = if (useTwoColumns) 126f else 120f
        val kpiRowH = if (useTwoColumns) 78f else 74f
        val sectionBarH = 52f
        val contBarH = 58f
        val gap = 14f
        val footerH = 46f

        if (rowPairs.isEmpty()) {
            val totalH = (outerPad + firstBannerH + gap + kpiRowH + gap + sectionBarH + gap + 90f + footerH).toInt()
            return listOf(CardPage(0, true, 0, 0, emptyList(), totalH))
        }

        val pages = mutableListOf<CardPage>()
        var cursor = 0
        while (cursor < rowPairs.size) {
            val isFirst = pages.isEmpty()
            val topChromeH = if (isFirst) {
                outerPad + firstBannerH + gap + kpiRowH + gap + sectionBarH + gap
            } else {
                outerPad + contBarH + gap
            }
            val avail = (MAX_PAGE_HEIGHT - topChromeH - footerH).coerceAtLeast(380f)
            val pagePairs = mutableListOf<CardRowPair>()
            var usedH = 0f

            while (cursor < rowPairs.size) {
                val cand = rowPairs[cursor]
                val extraGap = if (pagePairs.isEmpty()) 0f else ROW_GAP
                if (pagePairs.isNotEmpty() && usedH + extraGap + cand.rowHeight > avail) {
                    break
                }
                pagePairs.add(cand)
                usedH += extraGap + cand.rowHeight
                cursor++
            }

            val firstCardIdx = pagePairs.first().left.indexNumber - 1
            val lastPair = pagePairs.last()
            val endExclusive = (lastPair.right ?: lastPair.left).indexNumber
            val pageTotalH = ceil((topChromeH + usedH + footerH).toDouble()).toInt()
            pages.add(
                CardPage(
                    pageIndex = pages.size,
                    isFirstPage = isFirst,
                    startIndex = firstCardIdx,
                    endIndexExclusive = endExclusive,
                    rowPairs = pagePairs,
                    totalHeight = pageTotalH
                )
            )
        }
        return pages
    }

    private fun renderSinglePage(
        outFile: File,
        canvasWidth: Int,
        outerPad: Float,
        innerWidth: Float,
        cardWidth: Float,
        useTwoColumns: Boolean,
        title: String,
        filterSummary: String,
        generatedAt: String,
        kpis: List<Pair<String, String>>,
        page: CardPage,
        totalPages: Int,
        totalOutlets: Int,
        paints: PosterPaints
    ) {
        val bitmap = Bitmap.createBitmap(canvasWidth, page.totalHeight, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(COLOR_BG_PAGE)

            var y = outerPad
            val pageLabel = "Hal ${page.pageIndex + 1}/$totalPages"
            val gap = 14f
            val firstBannerH = if (useTwoColumns) 126f else 120f
            val kpiTileH = if (useTwoColumns) 78f else 74f

            if (page.isFirstPage) {
                // 1. Top Forest Slate Banner
                paints.fill.color = COLOR_PRIMARY
                canvas.drawRoundRect(
                    RectF(outerPad, y, outerPad + innerWidth, y + firstBannerH),
                    16f,
                    16f,
                    paints.fill
                )

                val tagText = if (useTwoColumns) {
                    "M245 SALES INTELLIGENCE · KARTU MISI OUTLET ULTRA-HD (2 KOLOM)"
                } else {
                    "M245 SALES INTELLIGENCE · KARTU MISI OUTLET"
                }
                canvas.drawText(tagText, outerPad + 24f, y + 32f, paints.bannerTag)
                val tsW = paints.bannerTag.measureText(generatedAt)
                canvas.drawText(generatedAt, outerPad + innerWidth - 24f - tsW, y + 32f, paints.bannerTag)

                val badgeText = "$totalOutlets Toko · $pageLabel"
                val badgeW = paints.bannerBadge.measureText(badgeText) + 28f
                val badgeLeft = outerPad + innerWidth - 24f - badgeW
                val badgeTop = y + 48f
                paints.fill.color = COLOR_BADGE_BG
                canvas.drawRoundRect(RectF(badgeLeft, badgeTop, badgeLeft + badgeW, badgeTop + 34f), 17f, 17f, paints.fill)
                canvas.drawText(badgeText, badgeLeft + 14f, badgeTop + 23f, paints.bannerBadge)

                val titleMaxW = max(240f, badgeLeft - (outerPad + 24f) - 18f)
                canvas.drawText(truncateText(title, paints.bannerTitle, titleMaxW), outerPad + 24f, y + 79f, paints.bannerTitle)
                canvas.drawText(
                    truncateText(filterSummary.ifBlank { "Semua Filter Aktif" }, paints.bannerSub, innerWidth - 48f),
                    outerPad + 24f,
                    y + 109f,
                    paints.bannerSub
                )

                y += firstBannerH + gap

                // 2. 4 White KPI Tiles
                val kpiGap = 14f
                val tileW = (innerWidth - kpiGap * 3f) / 4f
                kpis.forEachIndexed { i, (label, value) ->
                    val left = outerPad + i * (tileW + kpiGap)
                    val rect = RectF(left, y, left + tileW, y + kpiTileH)
                    paints.fill.color = COLOR_CARD_SHADOW
                    canvas.drawRoundRect(RectF(left, y + 2f, left + tileW, y + kpiTileH + 3f), 12f, 12f, paints.fill)
                    paints.fill.color = COLOR_CARD
                    canvas.drawRoundRect(rect, 12f, 12f, paints.fill)
                    paints.stroke.color = COLOR_BORDER
                    paints.stroke.strokeWidth = 1.3f
                    canvas.drawRoundRect(rect, 12f, 12f, paints.stroke)

                    canvas.drawText(truncateText(label, paints.kpiLabel, tileW - 28f), left + 16f, y + 27f, paints.kpiLabel)
                    canvas.drawText(truncateText(value, paints.kpiValue, tileW - 28f), left + 16f, y + 60f, paints.kpiValue)
                }
                y += kpiTileH + gap

                // 3. Section Bar: RINCIAN PER OUTLET (N TOKO)
                val sectionBarH = 52f
                paints.fill.color = COLOR_PRIMARY
                canvas.drawRoundRect(RectF(outerPad, y, outerPad + innerWidth, y + sectionBarH), 12f, 12f, paints.fill)
                canvas.drawText(
                    "RINCIAN PER OUTLET (${M245Formatters.fmtInt(totalOutlets)} TOKO)",
                    outerPad + 24f,
                    y + 34f,
                    paints.sectionBarTitle
                )
                val rangeFirst = formatOutletRange(page.startIndex + 1, page.endIndexExclusive)
                val subBadge = "Toko $rangeFirst"
                val subBadgeW = paints.bannerBadge.measureText(subBadge) + 24f
                val subBadgeLeft = outerPad + innerWidth - 18f - subBadgeW
                val subBadgeTop = y + (sectionBarH - 30f) / 2f
                paints.fill.color = COLOR_BADGE_BG
                canvas.drawRoundRect(RectF(subBadgeLeft, subBadgeTop, subBadgeLeft + subBadgeW, subBadgeTop + 30f), 15f, 15f, paints.fill)
                canvas.drawText(subBadge, subBadgeLeft + 12f, subBadgeTop + 20.5f, paints.bannerBadge)
                y += sectionBarH + gap
            } else {
                // Continuation Dark Header Bar
                val contBarH = 58f
                paints.fill.color = COLOR_PRIMARY
                canvas.drawRoundRect(RectF(outerPad, y, outerPad + innerWidth, y + contBarH), 12f, 12f, paints.fill)

                val rangeStr = formatOutletRange(page.startIndex + 1, page.endIndexExclusive)
                val badgeText = "Toko $rangeStr dari $totalOutlets · $pageLabel"
                val badgeW = paints.bannerBadge.measureText(badgeText) + 28f
                val badgeLeft = outerPad + innerWidth - 18f - badgeW
                val badgeTop = y + (contBarH - 34f) / 2f
                paints.fill.color = COLOR_BADGE_BG
                canvas.drawRoundRect(RectF(badgeLeft, badgeTop, badgeLeft + badgeW, badgeTop + 34f), 17f, 17f, paints.fill)
                canvas.drawText(badgeText, badgeLeft + 14f, badgeTop + 23f, paints.bannerBadge)

                val leftMaxW = max(240f, badgeLeft - (outerPad + 24f) - 16f)
                canvas.drawText(
                    truncateText("RINCIAN PER OUTLET · LANJUTAN", paints.sectionBarTitle, leftMaxW),
                    outerPad + 24f,
                    y + 37f,
                    paints.sectionBarTitle
                )
                y += contBarH + gap
            }

            // Mission Cards (2-column paired rows or 1-column single card)
            page.rowPairs.forEachIndexed { localIdx, pair ->
                if (localIdx > 0) y += ROW_GAP
                drawMissionCard(
                    canvas = canvas,
                    left = outerPad,
                    top = y,
                    width = cardWidth,
                    renderHeight = pair.rowHeight,
                    card = pair.left,
                    paints = paints
                )
                if (pair.right != null) {
                    drawMissionCard(
                        canvas = canvas,
                        left = outerPad + cardWidth + COL_GAP,
                        top = y,
                        width = cardWidth,
                        renderHeight = pair.rowHeight,
                        card = pair.right,
                        paints = paints
                    )
                }
                y += pair.rowHeight
            }

            // Footer
            val footerBaseline = page.totalHeight - 15f
            val footerLeft = if (useTwoColumns) {
                "M245 Sales Intelligence · Kartu Misi Ultra-HD 2 Kolom & Insight Utuh Tanpa Pemotongan"
            } else {
                "M245 Sales Intelligence · Kartu Misi & Insight Utuh Tanpa Pemotongan"
            }
            val rangeStrFooter = formatOutletRange(page.startIndex + 1, page.endIndexExclusive)
            val footerRight = "Halaman ${page.pageIndex + 1} / $totalPages · Toko $rangeStrFooter dari $totalOutlets"
            val rightW = paints.footerBold.measureText(footerRight)
            canvas.drawText(truncateText(footerLeft, paints.footer, innerWidth - rightW - 24f), outerPad + 4f, footerBaseline, paints.footer)
            canvas.drawText(footerRight, outerPad + innerWidth - 4f - rightW, footerBaseline, paints.footerBold)

            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawMissionCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        renderHeight: Float,
        card: MeasuredOutletCard,
        paints: PosterPaints
    ) {
        val row = card.row
        val isPriority = card.followUp?.isPriority == true
        val isOaActive = row.oaFlag == 1
        val rect = RectF(left, top, left + width, top + renderHeight)

        // Subtle drop shadow + Pure White card surface
        paints.fill.color = COLOR_CARD_SHADOW
        canvas.drawRoundRect(
            RectF(left, top + 3f, left + width, top + renderHeight + 4f),
            14f,
            14f,
            paints.fill
        )
        paints.fill.color = COLOR_CARD
        canvas.drawRoundRect(rect, 14f, 14f, paints.fill)
        paints.stroke.color = if (isPriority) COLOR_BORDER_PRIORITY else COLOR_BORDER
        paints.stroke.strokeWidth = if (isPriority) 2.0f else 1.3f
        canvas.drawRoundRect(rect, 14f, 14f, paints.stroke)

        val contentLeft = left + CARD_PAD_X
        val contentRight = left + width - CARD_PAD_X
        val contentW = contentRight - contentLeft
        var curY = top + CARD_PAD_Y

        // 1. Line 1: "01. Nama Toko ★" — Green when OA, Red when NON OA
        val numPrefix = "${card.indexNumber.toString().padStart(2, '0')}. "
        val prioritySuffix = if (isPriority) " ★" else ""
        val titleColor = if (isOaActive) COLOR_POS else COLOR_NEG
        paints.cardTitle.color = titleColor
        val suffixW = if (prioritySuffix.isNotEmpty()) paints.cardTitle.measureText(prioritySuffix) else 0f
        val baseTitle = truncateText("$numPrefix${row.name}", paints.cardTitle, max(180f, contentW - suffixW))
        canvas.drawText("$baseTitle$prioritySuffix", contentLeft, curY + 22f, paints.cardTitle)
        curY += 29f + 3f

        // 2. Line 2: "Retail · OA" / "Grosir · NON OA" (+ optional Salesman if multi-salesman)
        val tipeClean = row.tipe.trim().takeIf { it.isNotEmpty() && it != "—" }
        val oaText = if (isOaActive) "OA" else "NON OA"
        val subtitleParts = buildList {
            if (tipeClean != null) add(tipeClean)
            add(oaText)
            if (card.showSalesmanMeta && row.salesman.isNotBlank() && row.salesman != "—") {
                add(row.salesman.trim())
            }
        }
        val subtitleText = subtitleParts.joinToString(" · ")
        canvas.drawText(
            truncateText(subtitleText, paints.cardSubtitle, contentW),
            contentLeft,
            curY + 17f,
            paints.cardSubtitle
        )
        curY += 23f + 4f

        // 3. Line 3: "GAP: -1JT" (Red) / "GAP: +2JT" (Green)
        val gapText = "GAP: ${M245Formatters.compactFieldAmount(row.gapOms, uppercaseSuffix = true, showPlus = true)}"
        paints.cardGap.color = if (row.gapOms >= 0.0) COLOR_POS else COLOR_NEG
        canvas.drawText(gapText, contentLeft, curY + 19f, paints.cardGap)
        curY += 25f + 3f

        // 4. Line 4: "Order terakhir: 15 hari lalu (02/02/2026)"
        val recencyRaw = M245Formatters.formatOrderRecency(row.lastOrderDate, row.daysSinceLastOrder)
        val recencyDisplay = recencyRaw.replaceFirst("Order Terakhir:", "Order terakhir:")
        canvas.drawText(
            truncateText(recencyDisplay, paints.cardMeta, contentW),
            contentLeft,
            curY + 16f,
            paints.cardMeta
        )
        curY += 22f + 5f

        // 5. Line 5: "AVG 5W: 2JT | AVG 13W: 3JT | LM: 2.5JT | MTD: 12JT" (auto-fit single line)
        val metricsLine = buildString {
            append("AVG 5W: ")
            append(M245Formatters.compactFieldAmount(row.avg5wOms, uppercaseSuffix = true))
            append(" | AVG 13W: ")
            append(M245Formatters.compactFieldAmount(row.avg13wOms, uppercaseSuffix = true))
            append(" | LM: ")
            append(M245Formatters.compactFieldAmount(row.avgLmOms, uppercaseSuffix = true))
            append(" | MTD: ")
            append(M245Formatters.compactFieldAmount(row.capaiOms, uppercaseSuffix = true))
        }
        val origMetricSize = paints.metricLine.textSize
        var fitSize = origMetricSize
        while (fitSize > 14f && paints.metricLine.measureText(metricsLine) > contentW) {
            fitSize -= 0.5f
            paints.metricLine.textSize = fitSize
        }
        canvas.drawText(metricsLine, contentLeft, curY + 19f, paints.metricLine)
        paints.metricLine.textSize = origMetricSize
        curY += 26f

        // 6. Lines 6–9: Numbered 1–4 Mission Checklist (ZERO TRUNCATION)
        if (card.pillarLines.isNotEmpty()) {
            curY += 7f
            for (pillar in card.pillarLines) {
                paints.missionLabel.color = if (pillar.isComplete) COLOR_POS else COLOR_INK
                paints.missionValue.color = if (pillar.isComplete) COLOR_POS else COLOR_INK
                drawInlineWrappedBlock(
                    canvas = canvas,
                    block = pillar.block,
                    startX = contentLeft,
                    firstLineIndent = 0f,
                    topY = curY,
                    lineHeight = MISSION_LINE_H,
                    baselineOffset = 18.5f,
                    contIndent = MISSION_CONT_INDENT,
                    prefixPaint = paints.missionLabel,
                    bodyPaint = paints.missionValue
                )
                curY += pillar.height
            }
        }

        // 7. Bottom Soft Yellow Insight Callout Box with crisp Canvas Vector Lightbulb
        val insightBlock = card.insightBlock
        if (insightBlock != null && card.insightBoxHeight > 0f) {
            curY += 10f
            val boxRect = RectF(contentLeft, curY, contentRight, curY + card.insightBoxHeight)
            paints.fill.color = COLOR_INSIGHT_BG
            canvas.drawRoundRect(boxRect, 8f, 8f, paints.fill)
            paints.stroke.color = COLOR_INSIGHT_BORDER
            paints.stroke.strokeWidth = 1.2f
            canvas.drawRoundRect(boxRect, 8f, 8f, paints.stroke)

            val textStartX = contentLeft + INSIGHT_PAD_X
            val textTopY = curY + INSIGHT_PAD_Y
            drawLightbulbIcon(
                canvas = canvas,
                cx = textStartX + 8.5f,
                cy = textTopY + 10.5f,
                paints = paints
            )

            drawInlineWrappedBlock(
                canvas = canvas,
                block = insightBlock,
                startX = textStartX,
                firstLineIndent = INSIGHT_ICON_GAP,
                topY = textTopY,
                lineHeight = INSIGHT_LINE_H,
                baselineOffset = 17f,
                contIndent = 0f,
                prefixPaint = paints.insightLabel,
                bodyPaint = paints.insightBody
            )
            curY += card.insightBoxHeight
        }

        // 8. Optional Follow-Up Note
        if (card.noteLines.isNotEmpty()) {
            curY += 8f
            var noteBase = curY + 15.5f
            for (line in card.noteLines) {
                canvas.drawText(line, contentLeft, noteBase, paints.noteText)
                noteBase += NOTE_LINE_H
            }
        }
    }

    private fun drawLightbulbIcon(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        paints: PosterPaints
    ) {
        // Warm golden bulb circle
        paints.fill.color = COLOR_BULB_FILL
        canvas.drawCircle(cx, cy - 1.5f, 6.2f, paints.fill)

        // Bright specular highlight inside bulb
        paints.fill.color = COLOR_BULB_HIGHLIGHT
        canvas.drawCircle(cx - 1.8f, cy - 3.3f, 2.0f, paints.fill)

        // Crisp dark-gold bulb rim
        paints.stroke.color = COLOR_BULB_STROKE
        paints.stroke.strokeWidth = 1.1f
        canvas.drawCircle(cx, cy - 1.5f, 6.2f, paints.stroke)

        // Small tapered neck + metallic base
        paints.fill.color = COLOR_BULB_BASE
        canvas.drawRoundRect(RectF(cx - 3.0f, cy + 4.2f, cx + 3.0f, cy + 7.4f), 1.4f, 1.4f, paints.fill)
        canvas.drawRoundRect(RectF(cx - 2.0f, cy + 7.6f, cx + 2.0f, cy + 9.2f), 1.0f, 1.0f, paints.fill)
    }

    private fun drawInlineWrappedBlock(
        canvas: Canvas,
        block: InlineWrappedBlock,
        startX: Float,
        firstLineIndent: Float,
        topY: Float,
        lineHeight: Float,
        baselineOffset: Float,
        contIndent: Float,
        prefixPaint: Paint,
        bodyPaint: Paint
    ) {
        var baseline = topY + baselineOffset
        val firstX = startX + firstLineIndent
        canvas.drawText(block.prefixText, firstX, baseline, prefixPaint)
        if (block.firstLineRemainder.isNotEmpty()) {
            canvas.drawText(block.firstLineRemainder, firstX + block.prefixWidth, baseline, bodyPaint)
        }
        baseline += lineHeight
        for (line in block.continuationLines) {
            canvas.drawText(line, startX + contIndent, baseline, bodyPaint)
            baseline += lineHeight
        }
    }

    private fun wrapInlinePrefixed(
        prefix: String,
        prefixPaint: Paint,
        body: String,
        bodyPaint: Paint,
        totalWidth: Float,
        contIndent: Float
    ): InlineWrappedBlock {
        return wrapInlinePrefixedInternal(
            firstLineIndent = 0f,
            prefix = prefix,
            prefixPaint = prefixPaint,
            body = body,
            bodyPaint = bodyPaint,
            totalWidth = totalWidth,
            contIndent = contIndent
        )
    }

    private fun wrapInlinePrefixedWithFirstLineIndent(
        firstLineIndent: Float,
        prefix: String,
        prefixPaint: Paint,
        body: String,
        bodyPaint: Paint,
        totalWidth: Float
    ): InlineWrappedBlock {
        return wrapInlinePrefixedInternal(
            firstLineIndent = firstLineIndent,
            prefix = prefix,
            prefixPaint = prefixPaint,
            body = body,
            bodyPaint = bodyPaint,
            totalWidth = totalWidth,
            contIndent = 0f
        )
    }

    private fun wrapInlinePrefixedInternal(
        firstLineIndent: Float,
        prefix: String,
        prefixPaint: Paint,
        body: String,
        bodyPaint: Paint,
        totalWidth: Float,
        contIndent: Float
    ): InlineWrappedBlock {
        val clean = body.replace('\n', ' ').replace(Regex("\\s+"), " ").trim().ifEmpty { "-" }
        val prefixW = prefixPaint.measureText(prefix)
        val firstLineAvail = (totalWidth - firstLineIndent - prefixW).coerceAtLeast(0f)
        val contAvail = (totalWidth - contIndent).coerceAtLeast(120f)

        if (firstLineAvail >= 40f && bodyPaint.measureText(clean) <= firstLineAvail) {
            return InlineWrappedBlock(
                prefixText = prefix,
                prefixWidth = prefixW,
                firstLineRemainder = clean,
                continuationLines = emptyList(),
                lineCount = 1
            )
        }

        val words = clean.split(' ')
        val firstBuilder = StringBuilder()
        var wordIdx = 0

        if (firstLineAvail >= 40f) {
            while (wordIdx < words.size) {
                val word = words[wordIdx]
                val candidate = if (firstBuilder.isEmpty()) word else "$firstBuilder $word"
                if (bodyPaint.measureText(candidate) <= firstLineAvail) {
                    firstBuilder.clear()
                    firstBuilder.append(candidate)
                    wordIdx++
                } else {
                    break
                }
            }
        }

        val contLines = if (wordIdx < words.size) {
            wrapTextUnlimited(words.subList(wordIdx, words.size).joinToString(" "), bodyPaint, contAvail)
        } else {
            emptyList()
        }

        return InlineWrappedBlock(
            prefixText = prefix,
            prefixWidth = prefixW,
            firstLineRemainder = firstBuilder.toString(),
            continuationLines = contLines,
            lineCount = 1 + contLines.size
        )
    }

    private fun formatOutletRange(start: Int, end: Int): String =
        if (start >= end) "$start" else "$start–$end"

    private fun wrapTextUnlimited(text: String, paint: Paint, maxWidth: Float): List<String> {
        val clean = text.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return listOf("-")
        if (maxWidth <= 20f || paint.measureText(clean) <= maxWidth) return listOf(clean)

        val words = clean.split(' ')
        val lines = ArrayList<String>()
        val current = StringBuilder()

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
                    lines.add(current.toString())
                    current.clear()
                } else {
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
            lines.add(current.toString())
        }
        return if (lines.isEmpty()) listOf("-") else lines
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 8f) return ""
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val avail = (maxWidth - paint.measureText(ellipsis)).coerceAtLeast(0f)
        val count = paint.breakText(text, true, avail, null).coerceAtLeast(1)
        return text.substring(0, min(count, text.length)).trimEnd() + ellipsis
    }

    private class PosterPaints(isWideCanvas: Boolean) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        val bannerTag = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BANNER_SUB
            textSize = if (isWideCanvas) 16.5f else 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bannerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (isWideCanvas) 31f else 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bannerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BANNER_SUB
            textSize = if (isWideCanvas) 17.5f else 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bannerBadge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (isWideCanvas) 17f else 15.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sectionBarTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (isWideCanvas) 23.5f else 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val kpiLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = if (isWideCanvas) 15.5f else 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val kpiValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = if (isWideCanvas) 24f else 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        // Lampiran 2 Card Typography
        val cardTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_POS
            textSize = 23.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cardSubtitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SUBTITLE
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cardGap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NEG
            textSize = 18.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cardMeta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val metricLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val missionLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 17.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val missionValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 17.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val insightLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INSIGHT_INK
            textSize = 16.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val insightBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INSIGHT_INK
            textSize = 16.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val noteText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WARN
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
}
