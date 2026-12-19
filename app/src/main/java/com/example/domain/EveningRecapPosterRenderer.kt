package com.example.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.domain.settings.AchievementBand
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.max

/**
 * Merender Poster PNG Eksekutif Laporan Evaluasi Sore (1080px, tajam untuk WhatsApp Atasan).
 * Berisi Header Eksekutif, KPI Omset/Target/Gap/5W/13W/LM, Ranking Salesman,
 * Ringkasan NPL/Fokus/Program/KPI Dinamis, Rekap Lapangan Hari Ini, dan Catatan Supervisor.
 */
object EveningRecapPosterRenderer {

    private const val WIDTH = 1080
    private const val PAD = 40f

    fun renderPosterPng(
        outputDir: File,
        summary: EveningRecapSummary,
        supervisorNote: String = "",
        options: EveningRecapOptions = EveningRecapOptions()
    ): File {
        val showSalesmen = options.includeSalesmanRanking && summary.salesmanRanking.isNotEmpty()
        val shownSalesmen = if (showSalesmen) summary.salesmanRanking.take(8) else emptyList()
        val showPillars = options.includeCommercialPillars && summary.commercialPillars.isNotEmpty()
        val shownPillars = if (showPillars) summary.commercialPillars.take(6) else emptyList()
        val showField = options.includeFieldSummary
        val cleanNote = if (options.includeSupervisorNote) supervisorNote.trim() else ""

        // Hitung tinggi dinamis poster agar tidak terpotong & tidak terlalu kosong
        var totalH = 260f // Hero header
        totalH += 210f    // KPI 2x2 / 3-col strip + benchmark line
        if (shownSalesmen.isNotEmpty()) {
            totalH += 82f + shownSalesmen.size * 76f + 24f
        }
        if (shownPillars.isNotEmpty()) {
            val rows = ceil(shownPillars.size / 2.0).toInt()
            totalH += 82f + rows * 96f + 24f
        }
        if (showField) {
            totalH += 245f
        }
        if (cleanNote.isNotEmpty()) {
            val noteLines = wrapLines(cleanNote, 62).take(4)
            totalH += 72f + noteLines.size * 30f + 26f
        }
        totalH += 72f // Footer

        val bitmapHeight = max(920, totalH.toInt() + 24)
        val bitmap = Bitmap.createBitmap(WIDTH, bitmapHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Background canvas
        canvas.drawColor(Color.parseColor("#F4F6FA"))

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 40f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 23f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sectionHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 25f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 19f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }

        // 1. Hero Header Gradient (Executive Slate-Navy)
        val headerRect = RectF(0f, 0f, WIDTH.toFloat(), 238f)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, WIDTH.toFloat(), 238f,
                Color.parseColor("#0F172A"),
                Color.parseColor("#1E3A5F"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(headerRect, headerPaint)

        // Accent pill top-left
        val tagRect = RectF(PAD, 32f, PAD + 315f, 68f)
        canvas.drawRoundRect(tagRect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2563EB")
        })
        canvas.drawText(
            "EVALUASI SORE · LAPORAN ATASAN",
            PAD + 18f,
            56f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 16f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )

        canvas.drawText("Ringkasan Performa Tim Sales", PAD, 120f, titlePaint)
        val scopePart = if (summary.scopeSummary.isNotBlank()) " · ${ellipsize(summary.scopeSummary, 34)}" else ""
        canvas.drawText(
            "${summary.dateDisplay} · Periode ${summary.periodLabel}$scopePart",
            PAD,
            158f,
            subtitlePaint
        )
        canvas.drawText(
            "Tim: ${summary.totalSalesmen} Salesman (On-Track ${summary.onTrackSalesmenCount} · Kejar/Kritis ${summary.behindSalesmenCount}) · Briefing Pagi ${summary.briefingSentCount}/${summary.totalSalesmen}",
            PAD,
            196f,
            Paint(subtitlePaint).apply { textSize = 19f; color = Color.parseColor("#93C5FD") }
        )

        // Achievement Badge Top-Right
        if (summary.targetOmsetRp > 0.0) {
            val badgeBg = when (summary.overallBand) {
                AchievementBand.ACHIEVED -> Color.parseColor("#16A34A")
                AchievementBand.ON_TRACK -> Color.parseColor("#2563EB")
                AchievementBand.BEHIND -> Color.parseColor("#DC2626")
            }
            val badgeRect = RectF(WIDTH - PAD - 210f, 36f, WIDTH - PAD, 134f)
            canvas.drawRoundRect(badgeRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeBg })
            canvas.drawText(
                M245Formatters.pct(summary.achievementPct),
                badgeRect.left + 22f,
                92f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 36f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                }
            )
            canvas.drawText(
                "CAPAI TARGET",
                badgeRect.left + 22f,
                119f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#E2E8F0")
                    textSize = 15f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
        }

        var y = 262f

        // 2. KPI Summary Card (3 Columns + Single-Engine Benchmark Bar)
        val kpiCardRect = RectF(PAD, y, WIDTH - PAD, y + 186f)
        canvas.drawRoundRect(kpiCardRect, 22f, 22f, cardFill)
        canvas.drawRoundRect(kpiCardRect, 22f, 22f, cardBorder)

        val colW = (WIDTH - PAD * 2) / 3f
        drawKpiCol(
            canvas = canvas,
            x = PAD + 24f,
            y = y + 36f,
            label = "OMSET MTD",
            value = M245Formatters.compactRp(summary.mtdOmsetRp),
            sub = "${M245Formatters.fmtInt(summary.oaCount)} OA · ${M245Formatters.fmtDec1(summary.cartonTotal)} Ktn",
            valueColor = Color.parseColor("#0F172A")
        )
        drawKpiCol(
            canvas = canvas,
            x = PAD + colW + 16f,
            y = y + 36f,
            label = "TARGET OMSET",
            value = if (summary.targetOmsetRp > 0.0) M245Formatters.compactRp(summary.targetOmsetRp) else "Belum Diset",
            sub = if (summary.targetOmsetRp > 0.0) "Tercapai ${M245Formatters.pct(summary.achievementPct)}" else "Pantau realisasi",
            valueColor = Color.parseColor("#1D4ED8")
        )
        drawKpiCol(
            canvas = canvas,
            x = PAD + colW * 2 + 12f,
            y = y + 36f,
            label = "GAP OMSET",
            value = if (summary.gapOmsetRp > 0.0) M245Formatters.compactRp(summary.gapOmsetRp) else "Tercapai",
            sub = if (summary.gapOmsetRp > 0.0) "Perlu dikejar" else "Di atas target",
            valueColor = if (summary.gapOmsetRp > 0.0) Color.parseColor("#DC2626") else Color.parseColor("#16A34A")
        )

        // Benchmark divider strip
        canvas.drawLine(PAD + 20f, y + 128f, WIDTH - PAD - 20f, y + 128f, cardBorder)
        val benchText = buildString {
            append("Acuan Single Engine:  ")
            append("5W ${summary.avg5wOmset?.let { M245Formatters.compactRp(it, false) + "/mgg" } ?: "—"}   ·   ")
            append("13W ${summary.avg13wOmset?.let { M245Formatters.compactRp(it, false) + "/mgg" } ?: "—"}   ·   ")
            append("LM ${summary.totalLmOmset?.let { M245Formatters.compactRp(it, false) } ?: "—"}")
        }
        canvas.drawText(benchText, PAD + 24f, y + 164f, Paint(bodyPaint).apply {
            textSize = 18f
            color = Color.parseColor("#334155")
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })

        y += 208f

        // 3. Ranking Salesman Card
        if (shownSalesmen.isNotEmpty()) {
            val blockH = 68f + shownSalesmen.size * 76f + 16f
            val rect = RectF(PAD, y, WIDTH - PAD, y + blockH)
            canvas.drawRoundRect(rect, 22f, 22f, cardFill)
            canvas.drawRoundRect(rect, 22f, 22f, cardBorder)

            canvas.drawText("RANKING PERFORMA SALESMAN", PAD + 24f, y + 44f, sectionHeaderPaint)
            var rowY = y + 66f

            shownSalesmen.forEachIndexed { idx, sm ->
                if (idx > 0) {
                    canvas.drawLine(PAD + 24f, rowY - 6f, WIDTH - PAD - 24f, rowY - 6f, cardBorder)
                }
                val paceColor = when (sm.paceStatus) {
                    BriefingPaceStatus.KRITIS -> Color.parseColor("#DC2626")
                    BriefingPaceStatus.KEJAR -> Color.parseColor("#D97706")
                    BriefingPaceStatus.ON_TRACK -> Color.parseColor("#16A34A")
                    BriefingPaceStatus.TANPA_TARGET -> Color.parseColor("#2563EB")
                }

                // Rank badge
                val rankCircle = RectF(PAD + 24f, rowY + 8f, PAD + 66f, rowY + 50f)
                canvas.drawRoundRect(rankCircle, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paceColor })
                canvas.drawText(
                    "#${sm.rank}",
                    rankCircle.left + 8f,
                    rankCircle.top + 29f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 19f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    }
                )

                // Salesman name & sub-metrics
                canvas.drawText(ellipsize(sm.salesmanName, 26), PAD + 80f, rowY + 28f, bodyBoldPaint)
                val subLine = buildString {
                    append("MTD ${M245Formatters.compactRp(sm.mtdOmsetRp, false)}")
                    if (sm.targetOmsetRp > 0.0) {
                        append(" / ${M245Formatters.compactRp(sm.targetOmsetRp, false)} · Gap ${M245Formatters.compactRp(sm.gapOmsetRp, false)}")
                    }
                    append(" · OA ${sm.oaCount}/${sm.callCount}")
                }
                canvas.drawText(ellipsize(subLine, 54), PAD + 80f, rowY + 54f, bodyPaint)

                // Right-aligned % + progress bar
                val pctLabel = if (sm.targetOmsetRp > 0.0) M245Formatters.pct(sm.achievementPct) else sm.paceStatus.label
                val rightX = WIDTH - PAD - 24f
                val pctPaint = Paint(monoBoldPaint).apply {
                    color = paceColor
                    textAlign = Paint.Align.RIGHT
                    textSize = 22f
                }
                canvas.drawText(pctLabel, rightX, rowY + 28f, pctPaint)

                val barW = 150f
                val barLeft = rightX - barW
                val barTop = rowY + 40f
                canvas.drawRoundRect(
                    RectF(barLeft, barTop, rightX, barTop + 10f),
                    5f, 5f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
                )
                val fillRatio = if (sm.targetOmsetRp > 0.0) (sm.achievementPct / 100.0).toFloat().coerceIn(0f, 1f) else 0.5f
                if (fillRatio > 0f) {
                    canvas.drawRoundRect(
                        RectF(barLeft, barTop, barLeft + barW * fillRatio, barTop + 10f),
                        5f, 5f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paceColor }
                    )
                }

                rowY += 76f
            }
            y += blockH + 22f
        }

        // 4. Commercial Pillars Card (2-column grid)
        if (shownPillars.isNotEmpty()) {
            val rows = ceil(shownPillars.size / 2.0).toInt()
            val blockH = 68f + rows * 96f + 16f
            val rect = RectF(PAD, y, WIDTH - PAD, y + blockH)
            canvas.drawRoundRect(rect, 22f, 22f, cardFill)
            canvas.drawRoundRect(rect, 22f, 22f, cardBorder)

            val kpiScoreSuffix = if (summary.hasDynamicKpi && summary.weightedDynamicKpiPct > 0.0) {
                "  ·  Skor KPI Dinamis ${M245Formatters.pct(summary.weightedDynamicKpiPct)}"
            } else ""
            canvas.drawText("NPL, FOKUS, PROGRAM & KPI DINAMIS$kpiScoreSuffix", PAD + 24f, y + 44f, sectionHeaderPaint)

            val cellW = (WIDTH - PAD * 2 - 48f - 16f) / 2f
            shownPillars.forEachIndexed { idx, pillar ->
                val col = idx % 2
                val row = idx / 2
                val cellX = PAD + 24f + col * (cellW + 16f)
                val cellY = y + 66f + row * 96f
                val cellRect = RectF(cellX, cellY, cellX + cellW, cellY + 84f)
                val accent = if (pillar.isBehind) Color.parseColor("#DC2626") else Color.parseColor("#0F766E")

                canvas.drawRoundRect(cellRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#F8FAFC")
                })
                canvas.drawRoundRect(cellRect, 14f, 14f, cardBorder)

                canvas.drawText(
                    "[${pillar.badge}] ${ellipsize(pillar.name, 22)}",
                    cellX + 14f,
                    cellY + 30f,
                    Paint(bodyBoldPaint).apply { textSize = 19f }
                )
                canvas.drawText(
                    ellipsize(pillar.metricDetail, 34),
                    cellX + 14f,
                    cellY + 60f,
                    Paint(bodyPaint).apply { textSize = 16f }
                )
                canvas.drawText(
                    M245Formatters.pct(pillar.achievementPct),
                    cellRect.right - 14f,
                    cellY + 30f,
                    Paint(monoBoldPaint).apply {
                        color = accent
                        textSize = 19f
                        textAlign = Paint.Align.RIGHT
                    }
                )
            }
            y += blockH + 22f
        }

        // 5. Rekap Lapangan Hari Ini Card (3 Columns: Aktivitas, Kartu Stok, Kompetitor)
        if (showField) {
            val fh = summary.fieldHighlight
            val blockH = 222f
            val rect = RectF(PAD, y, WIDTH - PAD, y + blockH)
            canvas.drawRoundRect(rect, 22f, 22f, cardFill)
            canvas.drawRoundRect(rect, 22f, 22f, cardBorder)

            canvas.drawText("REKAP LAPANGAN HARI INI", PAD + 24f, y + 44f, sectionHeaderPaint)

            val boxW = (WIDTH - PAD * 2 - 48f - 28f) / 3f
            val boxY = y + 64f
            val boxH = 136f

            drawFieldBox(
                canvas = canvas,
                rect = RectF(PAD + 24f, boxY, PAD + 24f + boxW, boxY + boxH),
                title = "AKTIVITAS HARIAN",
                bigStat = "${fh.totalActivitiesToday} Hari Ini",
                line1 = "Selesai ${fh.completedActivitiesToday} · Tindak Lanjut ${fh.followUpActivitiesToday}",
                line2 = if (fh.billingCollectedTodayRp > 0.0) {
                    "Tagih ${M245Formatters.compactRp(fh.billingCollectedTodayRp, false)}"
                } else {
                    "Total log: ${fh.totalActivitiesLogged}"
                },
                accentColor = Color.parseColor("#2563EB")
            )
            drawFieldBox(
                canvas = canvas,
                rect = RectF(PAD + 24f + boxW + 14f, boxY, PAD + 24f + boxW * 2 + 14f, boxY + boxH),
                title = "KARTU STOK KRITIS",
                bigStat = "${fh.totalOosSkuCount} SKU OOS",
                line1 = "${fh.stockCardsToday} cek stok hari ini",
                line2 = "Perlu Order: ${fh.totalNeedsOrderSkuCount} SKU",
                accentColor = if (fh.totalOosSkuCount > 0) Color.parseColor("#DC2626") else Color.parseColor("#16A34A")
            )
            drawFieldBox(
                canvas = canvas,
                rect = RectF(PAD + 24f + (boxW + 14f) * 2, boxY, WIDTH - PAD - 24f, boxY + boxH),
                title = "SURVEY KOMPETITOR",
                bigStat = "${fh.competitorSurveysToday} Temuan",
                line1 = "Ancaman Tinggi: ${fh.highThreatCompetitorCount}",
                line2 = "Promo Aktif: ${fh.activePromoCompetitorCount}",
                accentColor = if (fh.highThreatCompetitorCount > 0) Color.parseColor("#D97706") else Color.parseColor("#0F766E")
            )
            y += blockH + 22f
        }

        // 6. Catatan Supervisor & Rencana Besok
        if (cleanNote.isNotEmpty()) {
            val lines = wrapLines(cleanNote, 62).take(4)
            val blockH = 66f + lines.size * 30f + 16f
            val rect = RectF(PAD, y, WIDTH - PAD, y + blockH)
            canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#EFF6FF")
            })
            canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#BFDBFE")
                style = Paint.Style.STROKE
                strokeWidth = 2f
            })
            canvas.drawText("CATATAN SUPERVISOR & RENCANA BESOK", PAD + 24f, y + 40f, Paint(sectionHeaderPaint).apply {
                color = Color.parseColor("#1E40AF")
                textSize = 21f
            })
            var ny = y + 72f
            lines.forEach { ln ->
                canvas.drawText(ln, PAD + 24f, ny, Paint(bodyPaint).apply {
                    color = Color.parseColor("#1E293B")
                    textSize = 20f
                })
                ny += 30f
            }
            y += blockH + 18f
        }

        // Footer
        canvas.drawText(
            "M245 Sales Intelligence · Evaluasi Sore Otomatis · ${summary.dateDisplay}",
            PAD,
            bitmapHeight - 28f,
            Paint(bodyPaint).apply { textSize = 17f; color = Color.parseColor("#94A3B8") }
        )

        if (!outputDir.exists()) outputDir.mkdirs()
        val file = File(outputDir, "Evaluasi_Sore_${summary.dateKey}_${System.currentTimeMillis() % 10000}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()
        return file
    }

    private fun drawKpiCol(
        canvas: Canvas,
        x: Float,
        y: Float,
        label: String,
        value: String,
        sub: String,
        valueColor: Int
    ) {
        canvas.drawText(label, x, y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        canvas.drawText(value, x, y + 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = valueColor
            textSize = 30f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })
        canvas.drawText(sub, x, y + 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        })
    }

    private fun drawFieldBox(
        canvas: Canvas,
        rect: RectF,
        title: String,
        bigStat: String,
        line1: String,
        line2: String,
        accentColor: Int
    ) {
        canvas.drawRoundRect(rect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
        })
        canvas.drawRoundRect(rect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        })
        // Top accent bar
        canvas.drawRoundRect(
            RectF(rect.left + 14f, rect.top + 12f, rect.left + 68f, rect.top + 18f),
            3f, 3f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        )
        canvas.drawText(title, rect.left + 14f, rect.top + 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        canvas.drawText(bigStat, rect.left + 14f, rect.top + 74f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })
        canvas.drawText(ellipsize(line1, 28), rect.left + 14f, rect.top + 102f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 15f
        })
        canvas.drawText(ellipsize(line2, 28), rect.left + 14f, rect.top + 124f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 15f
        })
    }

    private fun ellipsize(text: String, maxChars: Int): String {
        val clean = text.trim()
        return if (clean.length <= maxChars) clean else clean.take(maxChars - 1).trimEnd() + "…"
    }

    private fun wrapLines(text: String, maxCharsPerLine: Int): List<String> {
        val words = text.replace("\n", " ").split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        val cur = StringBuilder()
        for (w in words) {
            if (cur.isNotEmpty() && cur.length + 1 + w.length > maxCharsPerLine) {
                lines.add(cur.toString())
                cur.clear()
            }
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(w)
        }
        if (cur.isNotEmpty()) lines.add(cur.toString())
        return lines
    }
}
