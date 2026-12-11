package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.AppThemeMode
import com.example.domain.ChannelSlice
import com.example.domain.M245Formatters
import com.example.domain.RankedBarItem
import com.example.domain.SalesmanChartType
import com.example.domain.SalesmanScatterPoint
import com.example.domain.TrendPoint
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class KpiAccent {
    BRAND, POSITIVE, NEGATIVE, WARNING, PURPLE, INFO
}

@Composable
fun accentColorFor(accent: KpiAccent): Color {
    val bi = LocalBiColors.current
    return when (accent) {
        KpiAccent.BRAND -> MaterialTheme.colorScheme.primary
        KpiAccent.POSITIVE -> bi.positive
        KpiAccent.NEGATIVE -> bi.negative
        KpiAccent.WARNING -> bi.warning
        KpiAccent.PURPLE -> bi.purple
        KpiAccent.INFO -> bi.info
    }
}

@Composable
fun BiKpiCard(
    label: String,
    value: String,
    subtitle: String = "",
    accent: KpiAccent = KpiAccent.BRAND,
    modifier: Modifier = Modifier
) {
    val barColor = accentColorFor(accent)
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.75.dp, LocalBiColors.current.borderSubtle.copy(alpha = 0.85f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Row(
            modifier = Modifier
                .height(IntrinsicSize.Min)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp)
                    .clip(CircleShape)
                    .background(barColor.copy(alpha = 0.88f))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = value,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun DeltaPill(deltaPct: Double?) {
    val bi = LocalBiColors.current
    if (deltaPct == null || !deltaPct.isFinite()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = CircleShape
        ) {
            Text(
                text = "—",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
        return
    }

    val isUp = deltaPct >= 0.0
    val bg = if (isUp) bi.positiveContainer else bi.negativeContainer
    val fg = if (isUp) bi.positive else bi.negative
    val arrow = if (isUp) "▲" else "▼"

    Surface(
        color = bg,
        shape = CircleShape
    ) {
        Text(
            text = "$arrow ${M245Formatters.signedPct(deltaPct)}",
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun BiSectionCard(
    title: String,
    subtitle: String = "",
    modifier: Modifier = Modifier,
    headerAction: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.75.dp, LocalBiColors.current.borderSubtle.copy(alpha = 0.85f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (headerAction != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    headerAction()
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
fun ThemeModeSelector(
    selected: AppThemeMode,
    onSelect: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppThemeMode.entries.forEach { mode ->
                val isSelected = mode == selected
                val icon = when (mode) {
                    AppThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                    AppThemeMode.LIGHT -> Icons.Default.LightMode
                    AppThemeMode.DARK -> Icons.Default.DarkMode
                }
                Surface(
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(mode) }
                        .testTag("theme_mode_${mode.code.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.label,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun <T> SegmentedSelector(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (item in options) {
                val isSelected = item == selected
                Surface(
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shape = RoundedCornerShape(7.dp),
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier.clickable { onSelect(item) }
                ) {
                    Text(
                        text = labelOf(item),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyDashboardState(
    onOpenFilePicker: () -> Unit,
    onLoadDemoData: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("empty_dashboard_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, LocalBiColors.current.borderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.empty_no_data_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.empty_no_data_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onOpenFilePicker,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_pick_file_button")
            ) {
                Icon(
                    imageVector = Icons.Default.UploadFile,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.action_import_files))
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onLoadDemoData,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_load_demo_button")
            ) {
                Text(text = stringResource(R.string.action_load_demo))
            }
        }
    }
}

@Composable
fun TrendAreaLineChart(
    points: List<TrendPoint>,
    isCarton: Boolean,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        Text(
            text = "Tidak ada data tren untuk filter aktif.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 24.dp)
        )
        return
    }

    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = LocalBiColors.current.borderSubtle
    val maxVal = max(1.0, points.maxOf { it.value })
    val minVal = min(0.0, points.minOf { it.value })
    val span = max(1.0, maxVal - minVal)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Puncak: ${if (isCarton) M245Formatters.fmtKtn(maxVal) else M245Formatters.compactRp(maxVal)}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMono,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${points.size} titik",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(185.dp)
        ) {
            val padLeft = 8.dp.toPx()
            val padRight = 8.dp.toPx()
            val padTop = 10.dp.toPx()
            val padBottom = 10.dp.toPx()
            val w = size.width - padLeft - padRight
            val h = size.height - padTop - padBottom

            for (g in 0..3) {
                val y = padTop + (h * g / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(padLeft, y),
                    end = Offset(size.width - padRight, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (points.size == 1) {
                val cx = padLeft + w / 2f
                val cy = padTop + h / 2f
                drawCircle(color = lineColor, radius = 5.dp.toPx(), center = Offset(cx, cy))
                return@Canvas
            }

            val coords = points.mapIndexed { index, pt ->
                val x = padLeft + (index.toFloat() / (points.size - 1).toFloat()) * w
                val norm = ((pt.value - minVal) / span).toFloat().coerceIn(0f, 1f)
                val y = padTop + h - (norm * h)
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    lineTo(coords[i].x, coords[i].y)
                }
            }

            val areaPath = Path().apply {
                moveTo(coords.first().x, padTop + h)
                for (pt in coords) {
                    lineTo(pt.x, pt.y)
                }
                lineTo(coords.last().x, padTop + h)
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.24f), lineColor.copy(alpha = 0.01f)),
                    startY = padTop,
                    endY = padTop + h
                )
            )

            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            val dotStep = max(1, coords.size / 14)
            coords.forEachIndexed { idx, pt ->
                if (idx % dotStep == 0 || idx == coords.lastIndex) {
                    drawCircle(
                        color = Color.White,
                        radius = 4.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = lineColor,
                        radius = 2.8.dp.toPx(),
                        center = pt
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = points.first().label,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMono,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (points.size > 2) {
                Text(
                    text = points[points.size / 2].label,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = points.last().label,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMono,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ChannelDonutChart(
    slices: List<ChannelSlice>,
    modifier: Modifier = Modifier,
    onSliceClick: ((String) -> Unit)? = null
) {
    if (slices.isEmpty()) {
        Text(
            text = "Tidak ada data channel.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val palette = LocalBiColors.current.chartPalette
    val total = max(1.0, slices.sumOf { max(0.0, it.value) })

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(132.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(124.dp)) {
                val stroke = 20.dp.toPx()
                var startAngle = -90f
                slices.forEachIndexed { idx, slice ->
                    val sweep = ((max(0.0, slice.value) / total) * 360.0).toFloat()
                    drawArc(
                        color = palette[idx % palette.size],
                        startAngle = startAngle,
                        sweepAngle = max(1.5f, sweep - 1.5f),
                        useCenter = false,
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${slices.size}",
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "CHANNEL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            slices.forEachIndexed { idx, s ->
                val color = palette[idx % palette.size]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = onSliceClick != null) { onSliceClick?.invoke(s.label) }
                        .padding(vertical = 3.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(color)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = s.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = M245Formatters.pct(s.sharePct),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun RankedHorizontalBarList(
    items: List<RankedBarItem>,
    barColor: Color = MaterialTheme.colorScheme.primary,
    onItemClick: (RankedBarItem) -> Unit
) {
    if (items.isEmpty()) {
        Text(
            text = "Belum ada data.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val maxVal = max(1.0, items.maxOf { absOrZero(it.value) })

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (item in items) {
            val ratio = (absOrZero(item.value) / maxVal).toFloat().coerceIn(0.02f, 1f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onItemClick(item) }
                    .padding(vertical = 4.dp, horizontal = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.subtitle.isNotBlank()) {
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = M245Formatters.compactRp(item.value),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = M245Formatters.pct(item.sharePct),
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
            }
        }
    }
}

@Composable
fun SalesmanProductivityChart(
    points: List<SalesmanScatterPoint>,
    chartType: SalesmanChartType,
    onSelectSalesman: (String) -> Unit
) {
    if (points.isEmpty()) {
        Text(
            text = "Belum ada data salesman aktif.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val bi = LocalBiColors.current
    val palette = bi.chartPalette

    when (chartType) {
        SalesmanChartType.BAR -> {
            val total = max(1.0, points.sumOf { it.omset })
            RankedHorizontalBarList(
                items = points.take(8).map {
                    RankedBarItem(
                        key = it.salesman,
                        label = it.salesman,
                        subtitle = "EC ${M245Formatters.fmtDec1(it.ec)} toko/HK · IPT ${M245Formatters.fmtDec1(it.ipt)}",
                        value = it.omset,
                        sharePct = (it.omset / total) * 100.0
                    )
                },
                barColor = bi.info,
                onItemClick = { onSelectSalesman(it.key) }
            )
        }

        SalesmanChartType.SCATTER -> {
            val maxEc = max(1.0, points.maxOf { it.ec })
            val maxOms = max(1.0, points.maxOf { it.omset })
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Sumbu X: Efektif Call (EC) · Sumbu Y: Total Omset",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    val pad = 16.dp.toPx()
                    val w = size.width - pad * 2
                    val h = size.height - pad * 2

                    // Quadrant reference lines
                    drawLine(
                        color = bi.borderSubtle,
                        start = Offset(pad, pad + h / 2f),
                        end = Offset(pad + w, pad + h / 2f),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = bi.borderSubtle,
                        start = Offset(pad + w / 2f, pad),
                        end = Offset(pad + w / 2f, pad + h),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawRoundRect(
                        color = bi.borderSubtle,
                        topLeft = Offset(pad, pad),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(8.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )

                    points.forEachIndexed { idx, pt ->
                        val nx = (pt.ec / maxEc).toFloat().coerceIn(0.05f, 0.95f)
                        val ny = (pt.omset / maxOms).toFloat().coerceIn(0.05f, 0.95f)
                        val cx = pad + nx * w
                        val cy = pad + h - (ny * h)
                        val c = palette[idx % palette.size]
                        drawCircle(color = c.copy(alpha = 0.25f), radius = 11.dp.toPx(), center = Offset(cx, cy))
                        drawCircle(color = c, radius = 5.5.dp.toPx(), center = Offset(cx, cy))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    points.take(6).forEachIndexed { idx, pt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onSelectSalesman(pt.salesman) }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(palette[idx % palette.size])
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pt.salesman,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "EC ${M245Formatters.fmtDec1(pt.ec)} · ${M245Formatters.compactRp(pt.omset)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        SalesmanChartType.RADAR -> {
            val top = points.take(4)
            val maxOms = max(1.0, points.maxOf { it.omset })
            val maxEc = max(1.0, points.maxOf { it.ec })
            val maxOa = max(1, points.maxOf { it.oa }).toDouble()
            val maxIpt = max(1.0, points.maxOf { it.ipt })
            val maxCtn = max(1.0, points.maxOf { it.carton })

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "5 Dimensi Top 4 Salesman: Omset · EC · OA · IPT · Karton",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = min(cx, cy) - 18.dp.toPx()
                    val axes = 5

                    for (ring in 1..3) {
                        val r = radius * (ring / 3f)
                        val webPath = Path()
                        for (a in 0 until axes) {
                            val angle = -PI / 2.0 + (2.0 * PI * a / axes)
                            val px = cx + (r * cos(angle)).toFloat()
                            val py = cy + (r * sin(angle)).toFloat()
                            if (a == 0) webPath.moveTo(px, py) else webPath.lineTo(px, py)
                        }
                        webPath.close()
                        drawPath(webPath, color = bi.borderSubtle, style = Stroke(width = 1.dp.toPx()))
                    }

                    top.forEachIndexed { idx, pt ->
                        val norms = listOf(
                            (pt.omset / maxOms).coerceIn(0.1, 1.0),
                            (pt.ec / maxEc).coerceIn(0.1, 1.0),
                            (pt.oa / maxOa).coerceIn(0.1, 1.0),
                            (pt.ipt / maxIpt).coerceIn(0.1, 1.0),
                            (pt.carton / maxCtn).coerceIn(0.1, 1.0)
                        )
                        val poly = Path()
                        norms.forEachIndexed { a, nVal ->
                            val angle = -PI / 2.0 + (2.0 * PI * a / axes)
                            val r = radius * nVal.toFloat()
                            val px = cx + (r * cos(angle)).toFloat()
                            val py = cy + (r * sin(angle)).toFloat()
                            if (a == 0) poly.moveTo(px, py) else poly.lineTo(px, py)
                        }
                        poly.close()
                        val c = palette[idx % palette.size]
                        drawPath(poly, color = c.copy(alpha = 0.16f))
                        drawPath(poly, color = c, style = Stroke(width = 2.dp.toPx()))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    top.forEachIndexed { idx, pt ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onSelectSalesman(pt.salesman) }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(palette[idx % palette.size])
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = pt.salesman, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

private fun absOrZero(v: Double): Double = if (v.isFinite()) kotlin.math.abs(v) else 0.0
