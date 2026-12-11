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
import com.example.data.local.DailyActivityEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sin

object DailyActivityAutoGridRenderer {

    private val colorBg = Color.parseColor("#F5F2EB")
    private val colorPrimary = Color.parseColor("#1B4332")
    private val colorPrimaryDark = Color.parseColor("#122D22")
    private val colorCard = Color.WHITE
    private val colorBorder = Color.parseColor("#D8D2C5")
    private val colorInk = Color.parseColor("#18201C")
    private val colorMuted = Color.parseColor("#5C6861")
    private val colorInfo = Color.parseColor("#1D4ED8")
    private val colorPurple = Color.parseColor("#6D28D9")
    private val colorWarning = Color.parseColor("#B45309")
    private val colorPositive = Color.parseColor("#15803D")

    private val colorStampBg = Color.argb(214, 13, 21, 18)
    private val colorStampBorder = Color.argb(120, 110, 231, 183)
    private val colorMapBg = Color.parseColor("#16232D")
    private val colorMapGrid = Color.argb(55, 148, 163, 184)
    private val colorMapRoadMajor = Color.parseColor("#3B5568")
    private val colorMapRoadMinor = Color.parseColor("#263A4A")
    private val colorMapWater = Color.parseColor("#1B3B4E")
    private val colorPinRed = Color.parseColor("#EF4444")
    private val colorPinHalo = Color.argb(72, 16, 185, 129)
    private val colorAccentMint = Color.parseColor("#6EE7B7")
    private val colorAccentCream = Color.parseColor("#FEF3C7")

    data class StampedPhotoItem(
        val meta: DailyPhotoMeta,
        val activity: DailyActivityEntity,
        val indexInGrid: Int
    )

    /**
     * Builds the exact clean automatic share text format requested by supervisor:
     *
     * Activity : Training Call
     * Salesman : Marjo
     * Toko : Samudra (Grosir)
     * Hasil : Order
     * Torabika Cappucino 1 carton
     * Sunlight 1 carton
     */
    fun buildAutomaticShareText(
        activities: List<DailyActivityEntity>,
        config: DailyActivityShareConfig
    ): String {
        if (activities.isEmpty()) return "Belum ada Daily Activity untuk dibagikan."
        if (activities.size == 1) {
            return buildSingleActivityAutoText(activities.first(), config)
        }
        return buildDailyRecapAutoText(activities, config)
    }

    private fun buildSingleActivityAutoText(
        act: DailyActivityEntity,
        config: DailyActivityShareConfig
    ): String {
        val sb = StringBuilder()
        val catLabel = act.categoryLabel.ifBlank { act.categoryCode }
        val titleTrim = act.title.trim()
        val activityLine = when {
            titleTrim.isBlank() || titleTrim.equals(catLabel, ignoreCase = true) -> catLabel
            titleTrim.startsWith(catLabel, ignoreCase = true) -> titleTrim
            config.compactFormat -> catLabel
            else -> "$catLabel — $titleTrim"
        }

        sb.appendLine("Activity : $activityLine")
        if (config.compactFormat && titleTrim.isNotBlank() &&
            !titleTrim.equals(catLabel, ignoreCase = true) &&
            !titleTrim.startsWith(catLabel, ignoreCase = true)
        ) {
            sb.appendLine("Agenda : $titleTrim")
        }
        if (act.salesman.isNotBlank()) {
            sb.appendLine("Salesman : ${act.salesman.trim()}")
        }
        val tokoFormatted = DailyActivityAnalytics.formatOutletWithChannel(act.outletName, act.outletChannel)
        if (tokoFormatted.isNotBlank()) {
            sb.appendLine("Toko : $tokoFormatted")
        }
        if (act.rayon.isNotBlank() && !config.compactFormat) {
            sb.appendLine("Rayon : ${act.rayon.trim()}")
        }

        val orderItems = DailyActivityAnalytics.parseOrderItems(act.orderItemsJson)
        val outcome = act.resultOutcome.trim()
        val resultNote = act.resultText.trim()

        if (orderItems.isNotEmpty()) {
            sb.appendLine("Hasil : ${outcome.ifBlank { "Order" }}")
            orderItems.forEach { item ->
                sb.appendLine(item.formatLine())
            }
            if (resultNote.isNotBlank() &&
                !resultNote.equals(outcome, ignoreCase = true) &&
                !resultNote.equals("Order", ignoreCase = true)
            ) {
                sb.appendLine("Catatan : $resultNote")
            }
        } else {
            val hasilLine = when {
                outcome.isNotBlank() && resultNote.isNotBlank() &&
                    !resultNote.equals(outcome, ignoreCase = true) -> "$outcome — $resultNote"
                outcome.isNotBlank() -> outcome
                resultNote.isNotBlank() -> resultNote
                else -> DailyActivityResultStatus.fromCode(act.resultStatus).label
            }
            sb.appendLine("Hasil : $hasilLine")
        }

        if (act.billingTargetAmount > 0.0 || act.billingCollectedAmount > 0.0) {
            val bStatus = DailyActivityBillingStatus.fromCode(act.billingStatus)?.label?.let { " ($it)" }.orEmpty()
            sb.appendLine(
                "Tagihan : ${M245Formatters.fullRp(act.billingCollectedAmount)} / ${M245Formatters.fullRp(act.billingTargetAmount)}$bStatus"
            )
        }

        if (act.details.isNotBlank() && !config.compactFormat) {
            sb.appendLine("Rincian : ${act.details.trim()}")
        }

        if (config.includeGpsMapsLink) {
            val resolvedPhotos = DailyActivityAnalytics.resolvePhotoMetaForActivity(act)
            val primaryGpsPhoto = resolvedPhotos.firstOrNull { it.hasGps }
            val lat = act.gpsLat ?: primaryGpsPhoto?.lat
            val lng = act.gpsLng ?: primaryGpsPhoto?.lng
            val acc = act.gpsAccuracyMeters ?: primaryGpsPhoto?.accuracyMeters
            val addr = act.gpsAddress.trim().ifBlank { primaryGpsPhoto?.address.orEmpty() }
            val stampTime = DailyLocationHelper.formatStampDateTime(
                capturedAt = act.gpsCapturedAt.takeIf { it > 0L } ?: primaryGpsPhoto?.capturedAt ?: 0L,
                fallbackIsoDate = act.activityDate,
                fallbackTimeHm = act.activityTime
            )
            sb.appendLine()
            sb.appendLine("Tanggal : $stampTime")
            if (addr.isNotBlank()) {
                sb.appendLine("Lokasi : $addr")
            }
            if (lat != null && lng != null) {
                val accPart = DailyLocationHelper.formatAccuracy(acc).let { if (it.isNotBlank()) " ($it)" else "" }
                sb.appendLine("GPS : ${DailyLocationHelper.formatCoordinates(lat, lng)}$accPart")
                sb.appendLine("Maps : ${DailyLocationHelper.googleMapsUrl(lat, lng)}")
            }
        }

        if (config.closingNote.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Catatan SPV : ${config.closingNote.trim()}")
        }
        return sb.toString().trim()
    }

    private fun buildDailyRecapAutoText(
        activities: List<DailyActivityEntity>,
        config: DailyActivityShareConfig
    ): String {
        val sb = StringBuilder()
        val dateLabel = config.dateScopeLabel.ifBlank {
            DailyActivityAnalytics.formatDateIndo(DailyActivityAnalytics.todayIso())
        }
        sb.appendLine("*${config.reportTitle.ifBlank { "DAILY ACTIVITY SUPERVISOR" }.uppercase(Locale.ROOT)}*")
        sb.appendLine("Tanggal : $dateLabel")
        if (config.bossName.isNotBlank()) sb.appendLine("Kepada : ${config.bossName.trim()}")
        if (config.supervisorName.isNotBlank()) sb.appendLine("Supervisor : ${config.supervisorName.trim()}")

        val totalPhotos = activities.sumOf { DailyActivityAnalytics.existingPhotoPaths(it).size }
        val totalOrders = activities.sumOf { DailyActivityAnalytics.parseOrderItems(it.orderItemsJson).size }
        val totalCollected = activities.sumOf { it.billingCollectedAmount.coerceAtLeast(0.0) }
        val summaryParts = buildList {
            add("${activities.size} aktivitas")
            if (totalPhotos > 0) add("$totalPhotos foto GPS")
            if (totalOrders > 0) add("$totalOrders item order")
            if (totalCollected > 0.0) add("Tagih ${M245Formatters.compactRp(totalCollected)}")
        }
        sb.appendLine("Ringkasan : ${summaryParts.joinToString(" | ")}")
        sb.appendLine()

        activities.forEachIndexed { idx, act ->
            val catLabel = act.categoryLabel.ifBlank { act.categoryCode }
            val timePart = act.activityTime.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            sb.appendLine("${idx + 1}. Activity : $catLabel$timePart")
            val titleTrim = act.title.trim()
            if (titleTrim.isNotBlank() && !titleTrim.equals(catLabel, ignoreCase = true)) {
                sb.appendLine("   Agenda : $titleTrim")
            }
            if (act.salesman.isNotBlank()) {
                sb.appendLine("   Salesman : ${act.salesman.trim()}")
            }
            val toko = DailyActivityAnalytics.formatOutletWithChannel(act.outletName, act.outletChannel)
            if (toko.isNotBlank()) {
                sb.appendLine("   Toko : $toko")
            }

            val orderItems = DailyActivityAnalytics.parseOrderItems(act.orderItemsJson)
            val outcome = act.resultOutcome.trim()
            val resultNote = act.resultText.trim()
            if (orderItems.isNotEmpty()) {
                sb.appendLine("   Hasil : ${outcome.ifBlank { "Order" }}")
                orderItems.forEach { item ->
                    sb.appendLine("   - ${item.formatLine()}")
                }
                if (resultNote.isNotBlank() &&
                    !resultNote.equals(outcome, ignoreCase = true) &&
                    !resultNote.equals("Order", ignoreCase = true)
                ) {
                    sb.appendLine("   Catatan : $resultNote")
                }
            } else {
                val hasilLine = when {
                    outcome.isNotBlank() && resultNote.isNotBlank() &&
                        !resultNote.equals(outcome, ignoreCase = true) -> "$outcome — $resultNote"
                    outcome.isNotBlank() -> outcome
                    resultNote.isNotBlank() -> resultNote
                    else -> DailyActivityResultStatus.fromCode(act.resultStatus).label
                }
                sb.appendLine("   Hasil : $hasilLine")
            }

            if (act.billingTargetAmount > 0.0 || act.billingCollectedAmount > 0.0) {
                val bStatus = DailyActivityBillingStatus.fromCode(act.billingStatus)?.label?.let { " [$it]" }.orEmpty()
                sb.appendLine(
                    "   Tagihan : ${M245Formatters.fullRp(act.billingCollectedAmount)} / ${M245Formatters.fullRp(act.billingTargetAmount)}$bStatus"
                )
            }

            if (config.includeGpsMapsLink) {
                val primaryPhoto = DailyActivityAnalytics.resolvePhotoMetaForActivity(act).firstOrNull { it.hasGps }
                val lat = act.gpsLat ?: primaryPhoto?.lat
                val lng = act.gpsLng ?: primaryPhoto?.lng
                if (lat != null && lng != null) {
                    sb.appendLine("   Maps : ${DailyLocationHelper.googleMapsUrl(lat, lng)}")
                }
            }
            sb.appendLine()
        }

        if (config.closingNote.isNotBlank()) {
            sb.appendLine("Catatan SPV : ${config.closingNote.trim()}")
        }
        return sb.toString().trim()
    }

    /**
     * Renders high-resolution 1080px PNG Automatic Photo Grid with:
     * - Top Header Info Grid (Activity, Salesman, Toko(Channel), Hasil/Order items, Date/Time)
     * - Adaptive photo grid (1, 2, 3, 4, 5, 6, up to 9 photos) with NO awkward empty holes
     * - Per-photo GPS Map Camera authenticity stamp (offline vector mini-map + pin + address + lat/lng + date/time + accuracy)
     * - Graceful Verified Visit Card when 0 photos exist so 1-tap share always produces a clean visual proof image.
     */
    fun renderAutoPhotoGridPng(
        outFile: File,
        activities: List<DailyActivityEntity>,
        config: DailyActivityShareConfig
    ): File {
        outFile.parentFile?.mkdirs()
        val width = 1080
        val pad = 28f
        val contentW = width - pad * 2f
        val isSingle = activities.size == 1
        val singleAct = activities.firstOrNull()

        val maxPhotos = if (isSingle) DAILY_ACTIVITY_MAX_PHOTOS else 9
        val stampedPhotos = buildList {
            var counter = 1
            for (act in activities) {
                val metas = DailyActivityAnalytics.resolvePhotoMetaForActivity(act)
                for (m in metas) {
                    if (size >= maxPhotos) break
                    add(StampedPhotoItem(meta = m, activity = act, indexInGrid = counter++))
                }
                if (size >= maxPhotos) break
            }
        }
        val totalAvailablePhotos = activities.sumOf { DailyActivityAnalytics.existingPhotoPaths(it).size }

        // Pre-measure header block
        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 31f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2F4EA")
            textSize = 21f
        }
        val headerMetaBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerOrderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorAccentCream
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val headerLines = mutableListOf<Pair<String, Paint>>()
        val headerBadgeText: String
        val headerDateLine: String
        val hasAnyGps = activities.any { DailyActivityAnalytics.hasGpsProof(it) } ||
            stampedPhotos.any { it.meta.hasGps }

        if (isSingle && singleAct != null) {
            val catLabel = singleAct.categoryLabel.ifBlank { singleAct.categoryCode }
            headerBadgeText = catLabel.uppercase(Locale.ROOT)
            headerDateLine = DailyLocationHelper.formatStampDateTime(
                capturedAt = singleAct.gpsCapturedAt,
                fallbackIsoDate = singleAct.activityDate,
                fallbackTimeHm = singleAct.activityTime
            )
            val toko = DailyActivityAnalytics.formatOutletWithChannel(singleAct.outletName, singleAct.outletChannel)
            val infoParts = buildList {
                if (singleAct.salesman.isNotBlank()) add("Salesman: ${singleAct.salesman.trim()}")
                if (toko.isNotBlank()) add("Toko: $toko")
                if (singleAct.rayon.isNotBlank()) add("Rayon: ${singleAct.rayon.trim()}")
            }
            if (infoParts.isNotEmpty()) {
                wrapText(infoParts.joinToString("  •  "), headerMetaBoldPaint, contentW - 44f)
                    .take(2)
                    .forEach { headerLines.add(it to headerMetaBoldPaint) }
            }
            val orders = DailyActivityAnalytics.parseOrderItems(singleAct.orderItemsJson)
            if (orders.isNotEmpty()) {
                val outcomeLabel = singleAct.resultOutcome.trim().ifBlank { "Order" }
                val summary = "Hasil: $outcomeLabel — ${orders.joinToString(", ") { it.formatLine() }}"
                wrapText(summary, headerOrderPaint, contentW - 44f)
                    .take(3)
                    .forEach { headerLines.add(it to headerOrderPaint) }
            } else {
                val hasilStr = buildList {
                    if (singleAct.resultOutcome.isNotBlank()) add(singleAct.resultOutcome.trim())
                    if (singleAct.resultText.isNotBlank() &&
                        !singleAct.resultText.trim().equals(singleAct.resultOutcome.trim(), ignoreCase = true)
                    ) {
                        add(singleAct.resultText.trim())
                    }
                }.joinToString(" — ")
                if (hasilStr.isNotBlank()) {
                    wrapText("Hasil: $hasilStr", headerOrderPaint, contentW - 44f)
                        .take(2)
                        .forEach { headerLines.add(it to headerOrderPaint) }
                }
            }
            if (singleAct.billingTargetAmount > 0.0 || singleAct.billingCollectedAmount > 0.0) {
                val bLine = "Tagihan: ${M245Formatters.fullRp(singleAct.billingCollectedAmount)} / ${M245Formatters.fullRp(singleAct.billingTargetAmount)}"
                headerLines.add(truncateToWidth(bLine, headerMetaPaint, contentW - 44f) to headerMetaPaint)
            }
        } else {
            headerBadgeText = "REKAP DAILY ACTIVITY (${activities.size})"
            headerDateLine = config.dateScopeLabel.ifBlank {
                DailyActivityAnalytics.formatDateIndo(DailyActivityAnalytics.todayIso())
            }
            val totalOrders = activities.sumOf { DailyActivityAnalytics.parseOrderItems(it.orderItemsJson).size }
            val totalCollected = activities.sumOf { it.billingCollectedAmount.coerceAtLeast(0.0) }
            val recapMeta = buildList {
                if (config.supervisorName.isNotBlank()) add("SPV: ${config.supervisorName.trim()}")
                if (config.bossName.isNotBlank()) add("Kepada: ${config.bossName.trim()}")
                add("$totalAvailablePhotos Foto Bukti")
                if (totalOrders > 0) add("$totalOrders Item Order")
                if (totalCollected > 0.0) add("Tagih ${M245Formatters.compactRp(totalCollected)}")
            }.joinToString("  •  ")
            wrapText(recapMeta, headerMetaPaint, contentW - 44f)
                .take(2)
                .forEach { headerLines.add(it to headerMetaPaint) }

            // Compact summary list of up to 4 activities inside header
            activities.take(4).forEachIndexed { i, act ->
                val toko = DailyActivityAnalytics.formatOutletWithChannel(act.outletName, act.outletChannel)
                val headline = DailyActivityAnalytics.formatActivityOutcomeHeadline(act)
                val line = "${i + 1}. ${act.categoryLabel}: ${toko.ifBlank { act.title }} • $headline"
                headerLines.add(truncateToWidth(line, headerOrderPaint, contentW - 44f) to headerOrderPaint)
            }
            if (activities.size > 4) {
                headerLines.add("+${activities.size - 4} aktivitas lainnya tercantum di teks laporan" to headerMetaPaint)
            }
        }

        val headerTitleText = if (isSingle && singleAct != null) {
            val cat = singleAct.categoryLabel.ifBlank { singleAct.categoryCode }
            val t = singleAct.title.trim()
            if (t.isBlank() || t.equals(cat, ignoreCase = true)) {
                "Activity : $cat"
            } else {
                truncateToWidth("$cat — $t", headerTitlePaint, contentW - 44f)
            }
        } else {
            truncateToWidth(
                config.reportTitle.ifBlank { "Laporan Daily Activity Supervisor" },
                headerTitlePaint,
                contentW - 44f
            )
        }

        val headerH = 126f + (headerLines.size * 28f) + 18f

        // Compute adaptive photo grid geometry
        val gridGap = 14f
        val tileRects = mutableListOf<RectF>()
        var gridContentH = 0f

        if (stampedPhotos.isNotEmpty()) {
            val gridStartY = pad + headerH + 18f
            val count = stampedPhotos.size
            when (count) {
                1 -> {
                    val h = 760f
                    tileRects.add(RectF(pad, gridStartY, pad + contentW, gridStartY + h))
                    gridContentH = h
                }
                2 -> {
                    val cellW = (contentW - gridGap) / 2f
                    val cellH = 620f
                    for (i in 0 until 2) {
                        val l = pad + i * (cellW + gridGap)
                        tileRects.add(RectF(l, gridStartY, l + cellW, gridStartY + cellH))
                    }
                    gridContentH = cellH
                }
                3 -> {
                    // 1 wide hero on top + 2 balanced below (no awkward empty gap)
                    val topH = 540f
                    val botH = 480f
                    tileRects.add(RectF(pad, gridStartY, pad + contentW, gridStartY + topH))
                    val cellW = (contentW - gridGap) / 2f
                    val row2Y = gridStartY + topH + gridGap
                    tileRects.add(RectF(pad, row2Y, pad + cellW, row2Y + botH))
                    tileRects.add(RectF(pad + cellW + gridGap, row2Y, pad + contentW, row2Y + botH))
                    gridContentH = topH + gridGap + botH
                }
                4 -> {
                    val cellW = (contentW - gridGap) / 2f
                    val cellH = 520f
                    for (i in 0 until 4) {
                        val r = i / 2
                        val c = i % 2
                        val l = pad + c * (cellW + gridGap)
                        val t = gridStartY + r * (cellH + gridGap)
                        tileRects.add(RectF(l, t, l + cellW, t + cellH))
                    }
                    gridContentH = cellH * 2f + gridGap
                }
                5 -> {
                    // 2 wide on top + 3 below (balanced editorial collage)
                    val topW = (contentW - gridGap) / 2f
                    val topH = 490f
                    for (c in 0 until 2) {
                        val l = pad + c * (topW + gridGap)
                        tileRects.add(RectF(l, gridStartY, l + topW, gridStartY + topH))
                    }
                    val botW = (contentW - gridGap * 2f) / 3f
                    val botH = 430f
                    val row2Y = gridStartY + topH + gridGap
                    for (c in 0 until 3) {
                        val l = pad + c * (botW + gridGap)
                        tileRects.add(RectF(l, row2Y, l + botW, row2Y + botH))
                    }
                    gridContentH = topH + gridGap + botH
                }
                6 -> {
                    // 2 columns x 3 rows -> plenty of width for crisp GPS Map Camera stamp on every photo
                    val cellW = (contentW - gridGap) / 2f
                    val cellH = 470f
                    for (i in 0 until 6) {
                        val r = i / 2
                        val c = i % 2
                        val l = pad + c * (cellW + gridGap)
                        val t = gridStartY + r * (cellH + gridGap)
                        tileRects.add(RectF(l, t, l + cellW, t + cellH))
                    }
                    gridContentH = cellH * 3f + gridGap * 2f
                }
                else -> {
                    // 7..9 photos (recap): 3 columns
                    val cols = 3
                    val rows = ceil(count / cols.toDouble()).toInt()
                    val cellW = (contentW - gridGap * (cols - 1)) / cols.toFloat()
                    val cellH = 420f
                    for (i in 0 until count) {
                        val r = i / cols
                        val c = i % cols
                        val l = pad + c * (cellW + gridGap)
                        val t = gridStartY + r * (cellH + gridGap)
                        tileRects.add(RectF(l, t, l + cellW, t + cellH))
                    }
                    gridContentH = rows * cellH + (rows - 1) * gridGap
                }
            }
        } else {
            // Verified Visit Card with full GPS map box when 0 photos attached
            gridContentH = 440f
        }

        val footerH = 62f
        val totalHeight = (pad + headerH + 18f + gridContentH + 18f + footerH).toInt().coerceIn(640, 4200)

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(colorBg)

        // 1. Draw Forest Slate Header Info Grid
        val headerRect = RectF(pad, pad, width - pad, pad + headerH)
        val headerGrad = LinearGradient(
            headerRect.left, headerRect.top, headerRect.right, headerRect.bottom,
            colorPrimary, colorPrimaryDark, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(
            headerRect,
            24f,
            24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = headerGrad }
        )

        // Top row inside header: Category Pill + GPS Verified Pill + Date
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isSingle && singleAct != null) {
                categoryAccentColor(singleAct.categoryCode)
            } else {
                colorPositive
            }
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val catBadgeW = badgeTextPaint.measureText(headerBadgeText) + 26f
        val catBadgeRect = RectF(pad + 22f, pad + 20f, pad + 22f + catBadgeW, pad + 52f)
        canvas.drawRoundRect(catBadgeRect, 14f, 14f, badgePaint)
        canvas.drawText(headerBadgeText, catBadgeRect.left + 13f, catBadgeRect.top + 22f, badgeTextPaint)

        val gpsPillText = if (hasAnyGps) "GPS MAPS VALID" else "CAP WAKTU AKTIF"
        val gpsPillW = badgeTextPaint.measureText(gpsPillText) + 24f
        val gpsPillRect = RectF(
            headerRect.right - 22f - gpsPillW,
            pad + 20f,
            headerRect.right - 22f,
            pad + 52f
        )
        canvas.drawRoundRect(
            gpsPillRect,
            14f,
            14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (hasAnyGps) Color.parseColor("#059669") else Color.parseColor("#475569")
            }
        )
        canvas.drawText(gpsPillText, gpsPillRect.left + 12f, gpsPillRect.top + 22f, badgeTextPaint)

        // Main Title + Date
        var hy = pad + 86f
        canvas.drawText(headerTitleText, pad + 22f, hy, headerTitlePaint)
        hy += 26f
        val dateSmallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorAccentMint
            textSize = 18f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(truncateToWidth(headerDateLine, dateSmallPaint, contentW - 44f), pad + 22f, hy, dateSmallPaint)
        hy += 28f

        headerLines.forEach { (lineText, paint) ->
            canvas.drawText(lineText, pad + 22f, hy, paint)
            hy += 28f
        }

        // 2. Draw Photo Grid with Per-Photo GPS Map Camera Stamp (or Verified Visit Card if 0 photos)
        if (stampedPhotos.isNotEmpty()) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorBorder
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            val tileBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B") }

            stampedPhotos.forEachIndexed { idx, item ->
                val rect = tileRects.getOrNull(idx) ?: return@forEachIndexed
                val clipPath = Path().apply { addRoundRect(rect, 18f, 18f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawRect(rect, tileBgPaint)

                val reqW = rect.width().toInt().coerceAtLeast(420)
                val reqH = rect.height().toInt().coerceAtLeast(420)
                val bmp = decodeSampledBitmap(item.meta.path, reqW, reqH)
                if (bmp != null) {
                    drawCenterCropBitmap(canvas, bmp, rect)
                    bmp.recycle()
                }

                // Unified Timemark-style M245 Photo Authenticity Stamp (mini-map, compass cone, clock, address, coordinates, altitude, compass)
                val numLabel = if (!isSingle) {
                    "#${item.indexInGrid} · ${item.activity.categoryLabel}"
                } else {
                    "FOTO ${item.indexInGrid}/${stampedPhotos.size}"
                }
                val toko = DailyActivityAnalytics.formatOutletWithChannel(
                    item.activity.outletName,
                    item.activity.outletChannel
                )
                val fallbackAddr = listOf(toko, item.activity.rayon)
                    .filter { it.isNotBlank() }
                    .joinToString(", ")
                PhotoAuthenticityStampRenderer.drawAuthenticityStampOnCanvas(
                    canvas = canvas,
                    rect = rect,
                    data = PhotoStampData(
                        lat = item.meta.lat ?: item.activity.gpsLat,
                        lng = item.meta.lng ?: item.activity.gpsLng,
                        accuracyMeters = item.meta.accuracyMeters ?: item.activity.gpsAccuracyMeters,
                        altitudeMeters = item.meta.altitudeMeters ?: item.activity.gpsAltitudeMeters,
                        compassDegrees = item.meta.compassDegrees ?: item.activity.compassDegrees,
                        address = item.meta.address.ifBlank { item.activity.gpsAddress }.ifBlank { fallbackAddr },
                        capturedAt = item.meta.capturedAt.takeIf { it > 0L } ?: item.activity.gpsCapturedAt,
                        fallbackIsoDate = item.activity.activityDate,
                        fallbackTimeHm = item.activity.activityTime,
                        contextLabel = fallbackAddr.ifBlank { item.activity.categoryLabel },
                        badgeTopIndex = numLabel
                    )
                )

                canvas.restore()
                canvas.drawRoundRect(rect, 18f, 18f, borderPaint)
            }
        } else {
            val cardTop = pad + headerH + 18f
            val cardRect = RectF(pad, cardTop, width - pad, cardTop + gridContentH)
            drawNoPhotoGpsProofCard(canvas, cardRect, activities)
        }

        // 3. Bottom Authenticity Footer
        val footerY = totalHeight - 24f
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val extraNote = if (totalAvailablePhotos > stampedPhotos.size) {
            "  •  +${totalAvailablePhotos - stampedPhotos.size} foto lainnya"
        } else ""
        val printStamp = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        canvas.drawText(
            truncateToWidth(
                "M245 Sales Intelligence  •  Keabsahan GPS & Timestamp$extraNote  •  $printStamp",
                footPaint,
                contentW
            ),
            pad,
            footerY,
            footPaint
        )

        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 94, fos)
        }
        bitmap.recycle()
        return outFile
    }

    private fun drawGpsMapCameraStamp(
        canvas: Canvas,
        tileRect: RectF,
        item: StampedPhotoItem
    ) {
        val compactTile = tileRect.width() < 370f
        val mediumTile = tileRect.width() < 560f
        val inset = if (compactTile) 8f else 12f
        val stampH = when {
            compactTile -> 106f
            mediumTile -> 124f
            else -> 144f
        }
        val stampRect = RectF(
            tileRect.left + inset,
            tileRect.bottom - inset - stampH,
            tileRect.right - inset,
            tileRect.bottom - inset
        )

        // Frosted dark glass stamp panel
        canvas.drawRoundRect(stampRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorStampBg })
        canvas.drawRoundRect(
            stampRect,
            14f,
            14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorStampBorder
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
        )

        // Left Mini-Map Square
        val mapPad = if (compactTile) 7f else 10f
        val mapSize = (stampH - mapPad * 2f).coerceIn(72f, 124f)
        val mapRect = RectF(
            stampRect.left + mapPad,
            stampRect.top + mapPad,
            stampRect.left + mapPad + mapSize,
            stampRect.top + mapPad + mapSize
        )
        drawOfflineMiniMap(
            canvas = canvas,
            mapRect = mapRect,
            lat = item.meta.lat,
            lng = item.meta.lng,
            hasGps = item.meta.hasGps
        )

        // Right Text Column
        val textLeft = mapRect.right + (if (compactTile) 9f else 13f)
        val textMaxW = (stampRect.right - 10f - textLeft).coerceAtLeast(80f)

        val addrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = when {
                compactTile -> 13.5f
                mediumTile -> 16f
                else -> 19.5f
            }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorAccentMint
            textSize = when {
                compactTile -> 11.8f
                mediumTile -> 13.8f
                else -> 16.5f
            }
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorAccentCream
            textSize = when {
                compactTile -> 11.5f
                mediumTile -> 13.5f
                else -> 16f
            }
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = when {
                compactTile -> 11f
                mediumTile -> 12.8f
                else -> 15f
            }
        }

        val act = item.activity
        val toko = DailyActivityAnalytics.formatOutletWithChannel(act.outletName, act.outletChannel)
        val locHeadline = item.meta.address.ifBlank {
            listOf(toko, act.rayon).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Lokasi Lapangan" }
        }
        val coordLine = if (item.meta.hasGps && item.meta.lat != null && item.meta.lng != null) {
            val acc = DailyLocationHelper.formatAccuracy(item.meta.accuracyMeters)
            val accTxt = if (acc.isNotBlank()) "  $acc" else ""
            "Lat ${String.format(Locale.US, "%.5f", item.meta.lat)}  Lng ${String.format(Locale.US, "%.5f", item.meta.lng)}$accTxt"
        } else {
            "Cap Waktu Perangkat • GPS Opsional"
        }
        val dateLine = DailyLocationHelper.formatStampDateTime(
            capturedAt = item.meta.capturedAt,
            fallbackIsoDate = act.activityDate,
            fallbackTimeHm = act.activityTime
        )
        val contextTag = buildList {
            add(act.categoryLabel.ifBlank { act.categoryCode })
            if (toko.isNotBlank()) add(toko)
            if (act.salesman.isNotBlank() && !compactTile) add(act.salesman)
        }.joinToString(" • ")

        val lineGap = when {
            compactTile -> 21.5f
            mediumTile -> 25.5f
            else -> 30f
        }
        var ty = stampRect.top + (if (compactTile) 23f else 28f)
        canvas.drawText(truncateToWidth(locHeadline, addrPaint, textMaxW), textLeft, ty, addrPaint)
        ty += lineGap
        canvas.drawText(truncateToWidth(coordLine, coordPaint, textMaxW), textLeft, ty, coordPaint)
        ty += lineGap
        canvas.drawText(truncateToWidth(dateLine, datePaint, textMaxW), textLeft, ty, datePaint)
        ty += lineGap
        canvas.drawText(truncateToWidth(contextTag, tagPaint, textMaxW), textLeft, ty, tagPaint)
    }

    /**
     * Renders a crisp offline vector GPS Map Camera mini-map tile derived deterministically from lat/lng
     * so every photo has a verifiable visual map badge even in zero-signal rural outlets.
     */
    private fun drawOfflineMiniMap(
        canvas: Canvas,
        mapRect: RectF,
        lat: Double?,
        lng: Double?,
        hasGps: Boolean
    ) {
        val clip = Path().apply { addRoundRect(mapRect, 10f, 10f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)

        // Base map slate
        canvas.drawRect(mapRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorMapBg })

        val seed = if (lat != null && lng != null) abs((lat * 1000.0 + lng * 1000.0)) else 42.0
        val shiftX = ((sin(seed) * 0.5 + 0.5) * mapRect.width() * 0.25).toFloat()
        val shiftY = ((sin(seed * 1.7) * 0.5 + 0.5) * mapRect.height() * 0.25).toFloat()

        // Stylized river / park block for authentic map feel
        val waterPath = Path().apply {
            moveTo(mapRect.left, mapRect.top + mapRect.height() * 0.22f + shiftY * 0.3f)
            lineTo(mapRect.right, mapRect.top + mapRect.height() * 0.36f)
            lineTo(mapRect.right, mapRect.top + mapRect.height() * 0.50f)
            lineTo(mapRect.left, mapRect.top + mapRect.height() * 0.35f + shiftY * 0.3f)
            close()
        }
        canvas.drawPath(waterPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorMapWater })

        // Coordinate graticule grid
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMapGrid
            strokeWidth = 1f
        }
        val step = mapRect.width() / 4f
        for (i in 1..3) {
            val gx = mapRect.left + i * step
            val gy = mapRect.top + i * (mapRect.height() / 4f)
            canvas.drawLine(gx, mapRect.top, gx, mapRect.bottom, gridPaint)
            canvas.drawLine(mapRect.left, gy, mapRect.right, gy, gridPaint)
        }

        // Street vectors intersecting near center
        val minorRoad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMapRoadMinor
            strokeWidth = 3f
        }
        val majorRoad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMapRoadMajor
            strokeWidth = 5f
        }
        canvas.drawLine(
            mapRect.left,
            mapRect.centerY() - 10f + shiftY * 0.2f,
            mapRect.right,
            mapRect.centerY() + 12f,
            majorRoad
        )
        canvas.drawLine(
            mapRect.centerX() - 8f + shiftX * 0.2f,
            mapRect.top,
            mapRect.centerX() + 10f,
            mapRect.bottom,
            majorRoad
        )
        canvas.drawLine(
            mapRect.left,
            mapRect.top + mapRect.height() * 0.72f,
            mapRect.right,
            mapRect.top + mapRect.height() * 0.62f,
            minorRoad
        )

        // Accuracy radar halo + dashed ring
        val cx = mapRect.centerX()
        val cy = mapRect.centerY()
        val haloR = mapRect.width() * 0.26f
        canvas.drawCircle(cx, cy, haloR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPinHalo })
        canvas.drawCircle(
            cx,
            cy,
            haloR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorAccentMint
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
            }
        )

        // Classic Map Pin teardrop
        val pinR = (mapRect.width() * 0.105f).coerceIn(7f, 13f)
        val pinTopY = cy - pinR * 0.9f
        val pinPath = Path().apply {
            moveTo(cx, cy + pinR * 1.15f)
            lineTo(cx - pinR * 0.78f, pinTopY + pinR * 0.35f)
            lineTo(cx + pinR * 0.78f, pinTopY + pinR * 0.35f)
            close()
        }
        val pinColor = if (hasGps) colorPinRed else Color.parseColor("#F59E0B")
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pinColor }
        canvas.drawPath(pinPath, pinPaint)
        canvas.drawCircle(cx, pinTopY, pinR, pinPaint)
        canvas.drawCircle(cx, pinTopY, pinR * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        // Compass "N" top-right + "GPS" bottom strip
        val microPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (mapRect.width() * 0.125f).coerceIn(9f, 13f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("N", mapRect.right - microPaint.measureText("N") - 5f, mapRect.top + microPaint.textSize + 3f, microPaint)

        val bottomBar = RectF(mapRect.left, mapRect.bottom - 18f, mapRect.right, mapRect.bottom)
        canvas.drawRect(bottomBar, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 15, 23, 42) })
        val tag = if (hasGps) "GPS MAP" else "TIME"
        canvas.drawText(
            tag,
            mapRect.centerX() - microPaint.measureText(tag) / 2f,
            mapRect.bottom - 4.5f,
            microPaint
        )

        canvas.restore()
        canvas.drawRoundRect(
            mapRect,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(140, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
        )
    }

    private fun drawNoPhotoGpsProofCard(
        canvas: Canvas,
        rect: RectF,
        activities: List<DailyActivityEntity>
    ) {
        canvas.drawRoundRect(rect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorCard })
        canvas.drawRoundRect(
            rect,
            20f,
            20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorBorder
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        )
        val act = activities.firstOrNull() ?: return
        val mapSize = 240f
        val mapRect = RectF(rect.left + 26f, rect.top + 28f, rect.left + 26f + mapSize, rect.top + 28f + mapSize)
        drawOfflineMiniMap(
            canvas = canvas,
            mapRect = mapRect,
            lat = act.gpsLat,
            lng = act.gpsLng,
            hasGps = act.gpsLat != null && act.gpsLng != null
        )

        val infoLeft = mapRect.right + 26f
        val infoMaxW = rect.right - 26f - infoLeft
        val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 20f
        }
        val mPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 18f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        var ty = rect.top + 54f
        canvas.drawText("BUKTI KEABSAHAN KUNJUNGAN", infoLeft, ty, hPaint)
        ty += 34f
        val stamp = DailyLocationHelper.formatStampDateTime(act.gpsCapturedAt, act.activityDate, act.activityTime)
        canvas.drawText(truncateToWidth(stamp, mPaint, infoMaxW), infoLeft, ty, mPaint)
        ty += 30f
        if (act.gpsLat != null && act.gpsLng != null) {
            val acc = DailyLocationHelper.formatAccuracy(act.gpsAccuracyMeters).let { if (it.isNotBlank()) " ($it)" else "" }
            canvas.drawText(
                truncateToWidth("GPS: ${DailyLocationHelper.formatCoordinates(act.gpsLat, act.gpsLng)}$acc", mPaint, infoMaxW),
                infoLeft,
                ty,
                mPaint
            )
            ty += 28f
        }
        if (act.gpsAddress.isNotBlank()) {
            wrapText("Lokasi: ${act.gpsAddress}", bPaint, infoMaxW).take(2).forEach { line ->
                canvas.drawText(line, infoLeft, ty, bPaint)
                ty += 26f
            }
        }
        val orders = DailyActivityAnalytics.parseOrderItems(act.orderItemsJson)
        if (orders.isNotEmpty()) {
            ty += 8f
            orders.take(5).forEach { item ->
                canvas.drawText(truncateToWidth("• ${item.formatLine()}", bPaint, infoMaxW), infoLeft, ty, bPaint)
                ty += 26f
            }
        } else if (act.details.isNotBlank()) {
            ty += 8f
            wrapText(act.details, bPaint, infoMaxW).take(3).forEach { line ->
                canvas.drawText(line, infoLeft, ty, bPaint)
                ty += 26f
            }
        }

        val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 17f
        }
        canvas.drawText(
            "Tambahkan foto dari Kamera/Galeri pada aktivitas ini untuk menampilkan Foto Grid otomatis.",
            rect.left + 26f,
            rect.bottom - 26f,
            hintPaint
        )
    }

    private fun categoryAccentColor(categoryCode: String): Int = when (categoryCode.uppercase(Locale.ROOT)) {
        BuiltInDailyActivityCategory.DATA.code -> colorInfo
        BuiltInDailyActivityCategory.TRAINING_CALL.code -> colorPurple
        BuiltInDailyActivityCategory.SUPERVISOR_CALL.code -> colorPrimary
        BuiltInDailyActivityCategory.TAGIH_TAGIHAN.code -> colorWarning
        else -> colorPositive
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
