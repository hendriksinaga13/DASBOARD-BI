package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.M245Formatters
import com.example.domain.settings.NplMonthlyTrendPoint
import com.example.domain.settings.NplRuleEngine
import com.example.domain.settings.NplRuleEvaluation
import com.example.domain.settings.NplTrendMode
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun NplMonthlyTrendCard(
    evaluations: List<NplRuleEvaluation>,
    onOpenNplSettings: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "npl_trend",
    showEmptyPrompt: Boolean = true
) {
    val bi = LocalBiColors.current
    val title = stringResource(R.string.npl_trend_title)
    val subtitle = stringResource(R.string.npl_trend_subtitle)
    val manageLabel = stringResource(R.string.npl_trend_action_manage)

    if (evaluations.isEmpty()) {
        if (!showEmptyPrompt) return
        BiSectionCard(
            title = title,
            subtitle = subtitle,
            modifier = modifier.testTag("${testTagPrefix}_empty_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = bi.purpleContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.RocketLaunch,
                            contentDescription = stringResource(R.string.npl_trend_empty_title),
                            tint = bi.purple,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.npl_trend_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.npl_trend_empty_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onOpenNplSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_empty_setup_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = manageLabel,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = manageLabel)
            }
        }
        return
    }

    var selectedRuleId by rememberSaveable { mutableStateOf<String?>(null) }
    var trendModeName by rememberSaveable { mutableStateOf(NplTrendMode.MONTHLY.name) }
    val trendMode = remember(trendModeName) {
        NplTrendMode.entries.firstOrNull { it.name == trendModeName } ?: NplTrendMode.MONTHLY
    }

    // Validasi ruleId terpilih ketika daftar proyek NPL aktif berubah
    val effectiveRuleId = remember(evaluations, selectedRuleId) {
        when {
            evaluations.size == 1 -> evaluations.first().rule.id
            selectedRuleId != null && evaluations.any { it.rule.id == selectedRuleId } -> selectedRuleId
            else -> null
        }
    }

    val selectedEval = remember(evaluations, effectiveRuleId) {
        if (effectiveRuleId == null) null else evaluations.firstOrNull { it.rule.id == effectiveRuleId }
    }

    val trendPoints = remember(evaluations, selectedEval) {
        if (selectedEval != null) {
            selectedEval.monthlyTrend
        } else {
            NplRuleEngine.aggregateMonthlyTrend(evaluations)
        }
    }

    val defaultSelectedIdx = remember(trendPoints) {
        val lastActive = trendPoints.indexOfLast {
            it.monthlyOa > 0 || it.monthlyRepeatOrder > 0 || it.monthlyCarton > 0.0
        }
        if (lastActive >= 0) lastActive else max(trendPoints.lastIndex, 0)
    }

    var selectedMonthIndex by remember(effectiveRuleId, trendPoints.size) {
        mutableIntStateOf(defaultSelectedIdx)
    }
    LaunchedEffect(defaultSelectedIdx, trendPoints.size) {
        if (selectedMonthIndex !in trendPoints.indices) {
            selectedMonthIndex = defaultSelectedIdx
        }
    }

    val targetOa = remember(evaluations, selectedEval) {
        selectedEval?.rule?.targetOa ?: evaluations.sumOf { it.rule.targetOa }
    }
    val targetRo = remember(evaluations, selectedEval) {
        selectedEval?.rule?.targetRepeatOrder ?: evaluations.sumOf { it.rule.targetRepeatOrder }
    }
    val targetCarton = remember(evaluations, selectedEval) {
        selectedEval?.rule?.targetCarton ?: evaluations.sumOf { it.rule.targetCarton }
    }

    BiSectionCard(
        title = title,
        subtitle = subtitle,
        modifier = modifier.testTag("${testTagPrefix}_card"),
        headerAction = {
            TextButton(
                onClick = onOpenNplSettings,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_open_settings_button")
            ) {
                Text(text = manageLabel)
            }
        }
    ) {
        // Pemilih proyek NPL jika lebih dari 1 aturan aktif, atau lencana ringkas jika hanya 1 proyek
        if (evaluations.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val allSelected = effectiveRuleId == null
                FilterChip(
                    selected = allSelected,
                    onClick = { selectedRuleId = null },
                    label = {
                        Text(
                            text = "${stringResource(R.string.npl_trend_all_projects)} (${evaluations.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = bi.purpleContainer,
                        selectedLabelColor = bi.purple
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_project_chip_all")
                )
                evaluations.forEach { ev ->
                    val isSel = effectiveRuleId == ev.rule.id
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedRuleId = ev.rule.id },
                        label = {
                            Text(
                                text = ev.rule.name.ifBlank { "Proyek NPL" },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = bi.purpleContainer,
                            selectedLabelColor = bi.purple
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${testTagPrefix}_project_chip_${ev.rule.id}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        } else {
            val single = evaluations.first()
            Surface(
                color = bi.purpleContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.RocketLaunch,
                        contentDescription = single.rule.name,
                        tint = bi.purple,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = single.rule.name.ifBlank { "New Produk Launching" },
                        style = MaterialTheme.typography.labelLarge,
                        color = bi.purple,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${single.rule.startDate} – ${single.rule.endDate}",
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Kontrol mode Bulanan / Kumulatif + Legenda metrik
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            NplTrendModeToggle(
                selected = trendMode,
                onSelect = { trendModeName = it.name },
                testTagPrefix = testTagPrefix
            )
            Text(
                text = if (trendMode == NplTrendMode.MONTHLY) "Murni / bln" else "Akumulasi",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Legenda warna dua sumbu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NplLegendItem(color = bi.purple, label = "OA (Toko)", isLine = false)
            NplLegendItem(color = MaterialTheme.colorScheme.primary, label = "Repeat Order", isLine = false)
            NplLegendItem(color = bi.positive, label = "Karton (sumbu kanan)", isLine = true)
        }

        Spacer(modifier = Modifier.height(10.dp))

        val hasAnyActivity = remember(trendPoints) {
            trendPoints.any {
                it.monthlyOa > 0 || it.monthlyRepeatOrder > 0 || it.monthlyCarton > 0.0 ||
                    it.cumulativeOa > 0 || it.cumulativeCarton > 0.0
            }
        }

        if (trendPoints.isEmpty()) {
            Text(
                text = stringResource(R.string.npl_trend_no_data_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            NplComboTrendChart(
                points = trendPoints,
                mode = trendMode,
                selectedIndex = selectedMonthIndex.coerceIn(0, trendPoints.lastIndex),
                onSelectMonth = { idx -> selectedMonthIndex = idx },
                testTagPrefix = testTagPrefix
            )

            if (!hasAnyActivity) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.npl_trend_no_data_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val activePoint = trendPoints[selectedMonthIndex.coerceIn(0, trendPoints.lastIndex)]
            AnimatedContent(
                targetState = activePoint to trendMode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "npl_selected_month_detail"
            ) { (pt, activeMode) ->
                NplSelectedMonthStrip(
                    point = pt,
                    mode = activeMode,
                    targetOa = targetOa,
                    targetRo = targetRo,
                    targetCarton = targetCarton
                )
            }
        }
    }
}

@Composable
private fun NplTrendModeToggle(
    selected: NplTrendMode,
    onSelect: (NplTrendMode) -> Unit,
    testTagPrefix: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            NplTrendMode.entries.forEach { mode ->
                val isSelected = mode == selected
                Surface(
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shape = RoundedCornerShape(8.dp),
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelect(mode) }
                        .heightIn(min = 40.dp)
                        .testTag("${testTagPrefix}_mode_${mode.name.lowercase(Locale.US)}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NplLegendItem(
    color: Color,
    label: String,
    isLine: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (isLine) {
            Box(
                modifier = Modifier.width(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NplComboTrendChart(
    points: List<NplMonthlyTrendPoint>,
    mode: NplTrendMode,
    selectedIndex: Int,
    onSelectMonth: (Int) -> Unit,
    testTagPrefix: String
) {
    val bi = LocalBiColors.current
    val oaColor = bi.purple
    val roColor = MaterialTheme.colorScheme.primary
    val cartonColor = bi.positive
    val gridColor = bi.borderSubtle
    val highlightColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    val maxBarRaw = remember(points, mode) {
        points.maxOfOrNull { max(it.oa(mode), it.repeatOrder(mode)) } ?: 0
    }
    val maxBarScale = remember(maxBarRaw) { niceIntCeil(maxBarRaw) }

    val maxCartonRaw = remember(points, mode) {
        points.maxOfOrNull { max(it.carton(mode), 0.0) } ?: 0.0
    }
    val maxCartonScale = remember(maxCartonRaw) { niceDoubleCeil(maxCartonRaw) }

    val leftTicks = remember(maxBarScale) {
        listOf(
            maxBarScale,
            ((maxBarScale * 2) / 3.0).roundToInt(),
            (maxBarScale / 3.0).roundToInt(),
            0
        )
    }
    val rightTicks = remember(maxCartonScale) {
        listOf(
            maxCartonScale,
            maxCartonScale * (2.0 / 3.0),
            maxCartonScale * (1.0 / 3.0),
            0.0
        )
    }

    val chartHeight = 176.dp
    val leftAxisWidth = 34.dp
    val rightAxisWidth = 42.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_combo_chart"),
        verticalAlignment = Alignment.Top
    ) {
        // Sumbu kiri: OA & Repeat Order (Toko)
        Column(
            modifier = Modifier
                .width(leftAxisWidth)
                .height(chartHeight)
                .padding(end = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            leftTicks.forEach { tick ->
                Text(
                    text = formatAxisInt(tick),
                    fontFamily = JetBrainsMono,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        // Area plot tengah (scroll horizontal otomatis jika > 5 bulan)
        BoxWithConstraints(
            modifier = Modifier.weight(1f)
        ) {
            val minSlotWidth = 60.dp
            val neededWidth = minSlotWidth * points.size
            val plotWidth = if (neededWidth > maxWidth) neededWidth else maxWidth
            val scrollState = rememberScrollState()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            ) {
                Column(modifier = Modifier.width(plotWidth)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(chartHeight)
                            .pointerInput(points) {
                                detectTapGestures { tapOffset ->
                                    if (points.isNotEmpty() && size.width > 0) {
                                        val slotW = size.width.toFloat() / points.size.toFloat()
                                        val tappedIdx = (tapOffset.x / slotW)
                                            .toInt()
                                            .coerceIn(0, points.lastIndex)
                                        onSelectMonth(tappedIdx)
                                    }
                                }
                            }
                    ) {
                        val topPad = 12.dp.toPx()
                        val bottomPad = 6.dp.toPx()
                        val usableHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                        val baselineY = size.height - bottomPad

                        // Garis grid horizontal 4 tingkat
                        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        for (i in 0..3) {
                            val y = topPad + usableHeight * (i / 3f)
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = if (i == 3) 1.2.dp.toPx() else 0.8.dp.toPx(),
                                pathEffect = if (i == 3) null else dash
                            )
                        }

                        val slotWidth = size.width / points.size.toFloat()

                        // Sorotan kolom bulan terpilih
                        val selLeft = selectedIndex * slotWidth + 3.dp.toPx()
                        drawRoundRect(
                            color = highlightColor,
                            topLeft = Offset(selLeft, 2.dp.toPx()),
                            size = Size((slotWidth - 6.dp.toPx()).coerceAtLeast(4f), baselineY - 2.dp.toPx()),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )

                        // Batang berdampingan: OA (kiri) & Repeat Order (kanan)
                        val pairGap = 3.dp.toPx()
                        val barWidth = ((slotWidth * 0.62f - pairGap) / 2f)
                            .coerceIn(6.dp.toPx(), 18.dp.toPx())
                        val cornerR = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                        val lineOffsets = ArrayList<Offset>(points.size)

                        points.forEachIndexed { idx, pt ->
                            val centerX = (idx + 0.5f) * slotWidth
                            val oaVal = pt.oa(mode).coerceAtLeast(0)
                            val roVal = pt.repeatOrder(mode).coerceAtLeast(0)
                            val ctnVal = pt.carton(mode).coerceAtLeast(0.0)

                            val oaRatio = if (maxBarScale > 0) oaVal.toFloat() / maxBarScale.toFloat() else 0f
                            val roRatio = if (maxBarScale > 0) roVal.toFloat() / maxBarScale.toFloat() else 0f

                            val oaHeight = if (oaVal > 0) max(oaRatio * usableHeight, 3.dp.toPx()) else 0f
                            val roHeight = if (roVal > 0) max(roRatio * usableHeight, 3.dp.toPx()) else 0f

                            val leftBarX = centerX - pairGap / 2f - barWidth
                            val rightBarX = centerX + pairGap / 2f

                            if (oaHeight > 0f) {
                                drawRoundRect(
                                    color = oaColor,
                                    topLeft = Offset(leftBarX, baselineY - oaHeight),
                                    size = Size(barWidth, oaHeight),
                                    cornerRadius = cornerR
                                )
                            }
                            if (roHeight > 0f) {
                                drawRoundRect(
                                    color = roColor,
                                    topLeft = Offset(rightBarX, baselineY - roHeight),
                                    size = Size(barWidth, roHeight),
                                    cornerRadius = cornerR
                                )
                            }

                            val ctnRatio = if (maxCartonScale > 0.0) {
                                (ctnVal / maxCartonScale).toFloat().coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val lineY = baselineY - (ctnRatio * usableHeight)
                            lineOffsets.add(Offset(centerX, lineY))
                        }

                        // Garis tren Karton (sumbu kanan)
                        if (lineOffsets.size >= 2) {
                            val linePath = Path().apply {
                                moveTo(lineOffsets.first().x, lineOffsets.first().y)
                                for (i in 1 until lineOffsets.size) {
                                    val prev = lineOffsets[i - 1]
                                    val cur = lineOffsets[i]
                                    val midX = (prev.x + cur.x) / 2f
                                    cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                                }
                            }
                            drawPath(
                                path = linePath,
                                color = cartonColor,
                                style = Stroke(
                                    width = 2.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        // Titik simpul Karton bercincin
                        lineOffsets.forEachIndexed { idx, ptOffset ->
                            val isSelected = idx == selectedIndex
                            val outerRadius = if (isSelected) 6.dp.toPx() else 4.5.dp.toPx()
                            val innerRadius = if (isSelected) 2.6.dp.toPx() else 2.dp.toPx()
                            drawCircle(
                                color = cartonColor,
                                radius = outerRadius,
                                center = ptOffset
                            )
                            drawCircle(
                                color = surfaceColor,
                                radius = innerRadius,
                                center = ptOffset
                            )
                        }
                    }

                    // Label sumbu X (bulan) yang dapat diketuk langsung
                    Row(modifier = Modifier.fillMaxWidth()) {
                        points.forEachIndexed { idx, pt ->
                            val isSel = idx == selectedIndex
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onSelectMonth(idx) }
                                    .heightIn(min = 32.dp)
                                    .testTag("${testTagPrefix}_month_${pt.monthKey}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = pt.monthLabel,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 9.5.sp,
                                    color = if (isSel) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sumbu kanan: Karton
        Column(
            modifier = Modifier
                .width(rightAxisWidth)
                .height(chartHeight)
                .padding(start = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            rightTicks.forEach { tick ->
                Text(
                    text = formatCompactCarton(tick),
                    fontFamily = JetBrainsMono,
                    fontSize = 9.sp,
                    color = cartonColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun NplSelectedMonthStrip(
    point: NplMonthlyTrendPoint,
    mode: NplTrendMode,
    targetOa: Int,
    targetRo: Int,
    targetCarton: Double
) {
    val bi = LocalBiColors.current
    val oa = point.oa(mode)
    val ro = point.repeatOrder(mode)
    val carton = point.carton(mode)
    val omset = point.omset(mode)
    val roRate = point.repeatRatePct(mode)

    val oaSub = if (mode == NplTrendMode.CUMULATIVE && targetOa > 0) {
        val pct = (oa.toDouble() / targetOa.toDouble()) * 100.0
        "${String.format(Locale.US, "%.0f%%", pct)} dr $targetOa"
    } else {
        "Toko aktif"
    }

    val roSub = if (mode == NplTrendMode.CUMULATIVE && targetRo > 0) {
        val pct = (ro.toDouble() / targetRo.toDouble()) * 100.0
        "RO ${String.format(Locale.US, "%.0f%%", roRate)} · ${String.format(Locale.US, "%.0f%%", pct)} tgt"
    } else {
        "RO Rate ${String.format(Locale.US, "%.1f%%", roRate)}"
    }

    val ctnSub = if (mode == NplTrendMode.CUMULATIVE && targetCarton > 0.0) {
        val pct = (carton / targetCarton) * 100.0
        "${String.format(Locale.US, "%.0f%%", pct)} dr ${formatCompactCarton(targetCarton)}"
    } else {
        "Karton bersih"
    }

    Surface(
        color = bi.tableHeaderBg,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (mode == NplTrendMode.MONTHLY) {
                        "Detail Bulan ${point.monthLabel}"
                    } else {
                        "Akumulasi s/d ${point.monthLabel}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = M245Formatters.compactRp(omset),
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = bi.borderSubtle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NplMetricMiniCell(
                    label = "OA (Toko)",
                    value = M245Formatters.fmtInt(oa),
                    subtitle = oaSub,
                    accent = bi.purple,
                    modifier = Modifier.weight(1f)
                )
                NplMetricMiniCell(
                    label = "Repeat Order",
                    value = M245Formatters.fmtInt(ro),
                    subtitle = roSub,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                NplMetricMiniCell(
                    label = "Karton",
                    value = formatCartonValue(carton),
                    subtitle = ctnSub,
                    accent = bi.positive,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun NplMetricMiniCell(
    label: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun niceIntCeil(value: Int): Int {
    if (value <= 3) return 3
    val step = when {
        value <= 12 -> 3
        value <= 30 -> 6
        value <= 60 -> 15
        value <= 150 -> 30
        value <= 600 -> 60
        else -> 150
    }
    return ((value + step - 1) / step) * step
}

private fun niceDoubleCeil(value: Double): Double {
    if (!value.isFinite() || value <= 0.0) return 3.0
    val raw = ceil(value * 1.12)
    return when {
        raw <= 3.0 -> 3.0
        raw <= 15.0 -> ceil(raw / 3.0) * 3.0
        raw <= 60.0 -> ceil(raw / 15.0) * 15.0
        raw <= 300.0 -> ceil(raw / 30.0) * 30.0
        raw <= 1500.0 -> ceil(raw / 150.0) * 150.0
        else -> ceil(raw / 300.0) * 300.0
    }
}

private fun formatAxisInt(v: Int): String = when {
    v >= 1_000_000 -> String.format(Locale.US, "%.1fM", v / 1_000_000.0)
    v >= 1_000 -> String.format(Locale.US, "%.1fK", v / 1_000.0)
    else -> v.toString()
}

private fun formatCompactCarton(v: Double): String {
    if (!v.isFinite() || v <= 0.0) return "0"
    return when {
        v >= 1_000_000.0 -> String.format(Locale.US, "%.1fM", v / 1_000_000.0)
        v >= 1_000.0 -> String.format(Locale.US, "%.1fK", v / 1_000.0)
        v >= 100.0 -> String.format(Locale.US, "%.0f", v)
        v == v.toLong().toDouble() -> v.toLong().toString()
        else -> String.format(Locale.US, "%.1f", v)
    }
}

private fun formatCartonValue(v: Double): String {
    if (!v.isFinite()) return "0"
    return if (v >= 1000.0) {
        formatCompactCarton(v)
    } else if (v == v.toLong().toDouble()) {
        M245Formatters.fmtInt(v.toInt())
    } else {
        String.format(Locale.US, "%.1f", v)
    }
}
