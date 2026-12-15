package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.ProductReturnStatus
import com.example.domain.SalesmanBriefingMode
import com.example.domain.SalesmanOmsetGapRow
import com.example.domain.SalesmanOutletDetailRow
import com.example.domain.SalesmanPaceStatus
import com.example.domain.SalesmanProfileDetail
import com.example.domain.SalesmanProgramCategory
import com.example.domain.SalesmanProgramEvalRow
import com.example.domain.SalesmanQualityMetricRow
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SalesmanProfileDetailSheet(
    detail: SalesmanProfileDetail,
    onDismiss: () -> Unit,
    onShareBriefing: (SalesmanBriefingMode) -> Unit,
    onOpenFormalReport: () -> Unit,
    onFilterSalesman: () -> Unit,
    onOpenOutlet: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bi = LocalBiColors.current
    val r = detail.row

    var activeSectionTab by remember(detail.salesman) { mutableIntStateOf(0) } // 0=Omset&Gap, 1=Program, 2=Tren, 3=BelumBeli, 4=OutletAktif
    var omsetSubLevel by remember(detail.salesman) { mutableIntStateOf(0) } // 0=Divisi, 1=Subbrand, 2=Produk
    var searchQuery by remember(detail.salesman, activeSectionTab, omsetSubLevel) { mutableStateOf("") }
    var outletSortFalling by remember(detail.salesman) { mutableStateOf(false) }
    var visibleLimit by remember(detail.salesman, activeSectionTab, omsetSubLevel, searchQuery) { mutableIntStateOf(30) }
    var showBriefingModeDialog by remember { mutableStateOf(false) }

    if (showBriefingModeDialog) {
        AlertDialog(
            onDismissRequest = { showBriefingModeDialog = false },
            title = { Text("Pilih Mode Briefing WA", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SalesmanBriefingMode.entries.forEach { mode ->
                        Surface(
                            color = bi.tableAltRowBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, bi.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showBriefingModeDialog = false
                                    onShareBriefing(mode)
                                }
                                .testTag("briefing_mode_${mode.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBriefingModeDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = detail.salesman,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = buildString {
                            if (detail.salesTeam.isNotBlank()) append("${detail.salesTeam} · ")
                            append("Coveran: ${detail.coverageLabel} · Rayon: ${detail.rayonLabel}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = buildString {
                            append(detail.filterSummary)
                            if (detail.isSinglePeriodScope) {
                                append(" · HK ${detail.elapsedHk}/${detail.workingDaysHk} (Sisa ${detail.remainingHk} HK)")
                            } else {
                                append(" · ${detail.periodCount} Periode")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_salesman_detail_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup detail salesman")
                }
            }

            // Status Badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SalesmanPaceBadge(r.paceStatus)
                if (r.returnPct > 0.0) {
                    ReturnRateBadge(returnPct = r.returnPct, status = r.returnStatus)
                }
                if (detail.estimatedIncentiveRp > 0.0) {
                    ProductTagPill(
                        text = "Insentif ${M245Formatters.compactRp(detail.estimatedIncentiveRp, false)}",
                        bgColor = bi.positiveContainer,
                        fgColor = bi.positive
                    )
                }
            }

            // Action Buttons (Briefing WA, Laporan PDF/PNG, Filter Salesman)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { showBriefingModeDialog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 48.dp)
                        .testTag("salesman_detail_wa_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Briefing WA", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenFormalReport,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("salesman_detail_report_button")
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Laporan", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onFilterSalesman,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .testTag("salesman_detail_filter_button")
                ) {
                    Icon(Icons.Default.FilterAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Filter", maxLines = 1)
                }
            }

            // Target, Pace HK & Estimasi Insentif Panel
            TargetPaceSummaryCard(detail = detail)

            // Quality & Gap Matrix (EC, IPT, HHT, VIR, OA, Drop Size, Retur)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Kualitas & Gap Produktivitas",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                val rowsChunked = detail.qualityMetrics.chunked(2)
                rowsChunked.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { m ->
                            QualityGapTile(metric = m, modifier = Modifier.weight(1f))
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            // 5 Sub-Tabs
            val tabSpecs = listOf(
                Triple(0, "Omset & Gap", detail.divisionGaps.size),
                Triple(1, "Program", detail.programEvals.size),
                Triple(2, "Tren 4-4-5", detail.periodTrend.size),
                Triple(3, "Belum Beli", detail.unboughtOutlets.size),
                Triple(4, "Outlet Aktif", detail.boughtOutlets.size)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tabSpecs.forEach { (idx, label, cnt) ->
                    val selected = activeSectionTab == idx
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { activeSectionTab = idx }
                            .testTag("salesman_detail_tab_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "$label ($cnt)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Tab Content
            when (activeSectionTab) {
                0 -> {
                    // Omset & Gap: 3-level toggle Divisi | Subbrand | Produk
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple(0, "Divisi", detail.divisionGaps.size),
                            Triple(1, "Subbrand", detail.subbrandGaps.size),
                            Triple(2, "Produk", detail.productGaps.size)
                        ).forEach { (lvl, lbl, c) ->
                            FilterChip(
                                selected = omsetSubLevel == lvl,
                                onClick = { omsetSubLevel = lvl },
                                label = { Text("$lbl ($c)", maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("salesman_gap_level_$lvl")
                            )
                        }
                    }

                    val sourceList = when (omsetSubLevel) {
                        0 -> detail.divisionGaps
                        1 -> detail.subbrandGaps
                        else -> detail.productGaps
                    }
                    if (sourceList.size > 6) {
                        DetailSearchField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = when (omsetSubLevel) {
                                0 -> "Cari divisi…"
                                1 -> "Cari subbrandname…"
                                else -> "Cari produk atau PCode…"
                            }
                        )
                    }
                    val filtered = remember(sourceList, searchQuery) {
                        val q = searchQuery.trim()
                        if (q.isEmpty()) sourceList
                        else sourceList.filter {
                            it.name.contains(q, ignoreCase = true) ||
                                it.code.contains(q, ignoreCase = true) ||
                                it.subtitle.contains(q, ignoreCase = true)
                        }
                    }
                    if (filtered.isEmpty()) {
                        Text(
                            text = "Belum ada data pada level ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            filtered.take(visibleLimit).forEach { item ->
                                OmsetGapDetailRow(item = item, isSinglePeriodScope = detail.isSinglePeriodScope)
                            }
                            if (filtered.size > visibleLimit) {
                                OutlinedButton(
                                    onClick = { visibleLimit += 30 },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Muat lebih banyak (${filtered.size - visibleLimit} tersisa)")
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Commercial Programs: Produk Fokus, NPL, Must Have SKU, Program Berjalan
                    if (detail.programEvals.isEmpty()) {
                        Surface(
                            color = bi.tableAltRowBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.6.dp, bi.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Belum ada aturan Produk Fokus, NPL, Must Have SKU, atau Program Berjalan yang aktif untuk salesman ini. Atur melalui menu Pengaturan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            detail.programEvals.forEach { prog ->
                                ProgramEvalDetailCard(prog = prog)
                            }
                        }
                    }
                }

                2 -> {
                    // 4-4-5 Period Trend + 5W/13W/LM Pace
                    Surface(
                        color = bi.tableAltRowBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.6.dp, bi.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Tren Omset per Periode (4-4-5)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            if (detail.periodTrend.isEmpty()) {
                                Text("Belum ada histori periode.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                val maxVal = max(1.0, detail.periodTrend.maxOf { max(0.0, it.value) })
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(108.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    detail.periodTrend.forEach { pt ->
                                        val ratio = (max(0.0, pt.value) / maxVal).toFloat().coerceIn(0.06f, 1f)
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Bottom
                                        ) {
                                            Text(
                                                text = M245Formatters.compactRp(pt.value, false),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMono,
                                                    fontSize = 9.sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.72f)
                                                    .height((62.dp * ratio).coerceAtLeast(5.dp))
                                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = pt.label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                textAlign = TextAlign.Center,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = bi.borderSubtle)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                PaceMiniMetric("5W / Mgg", if (r.avg5wOmset > 0) M245Formatters.compactRp(r.avg5wOmset, false) else "—", r.delta5wPct)
                                PaceMiniMetric("13W / Mgg", if (r.avg13wOmset > 0) M245Formatters.compactRp(r.avg13wOmset, false) else "—", null)
                                PaceMiniMetric("LM / Mgg", if (r.avgLmOmset > 0) M245Formatters.compactRp(r.avgLmOmset, false) else "—", r.deltaLmPct)
                            }
                        }
                    }
                }

                3 -> {
                    // Outlet Belum Beli
                    DetailSearchField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Cari outlet belum beli, kode, rayon…"
                    )
                    val filteredUnbought = remember(detail.unboughtOutlets, searchQuery) {
                        val q = searchQuery.trim()
                        if (q.isEmpty()) detail.unboughtOutlets
                        else detail.unboughtOutlets.filter {
                            it.outletName.contains(q, ignoreCase = true) ||
                                it.outletNo.contains(q, ignoreCase = true) ||
                                it.rayon.contains(q, ignoreCase = true)
                        }
                    }
                    if (filteredUnbought.isEmpty()) {
                        Text(
                            text = if (detail.unboughtOutlets.isEmpty()) "Seluruh outlet DMP salesman ini sudah bertransaksi."
                            else "Tidak ada outlet yang cocok.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            filteredUnbought.take(visibleLimit).forEach { outlet ->
                                SalesmanOutletRowCard(outlet = outlet, onClick = { onOpenOutlet(outlet.outletKey) })
                            }
                            if (filteredUnbought.size > visibleLimit) {
                                OutlinedButton(
                                    onClick = { visibleLimit += 35 },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Muat lebih banyak (${filteredUnbought.size - visibleLimit} tersisa)")
                                }
                            }
                        }
                    }
                }

                4 -> {
                    // Outlet Aktif (with toggle Top Omset vs Outlet Turun)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !outletSortFalling,
                            onClick = { outletSortFalling = false },
                            label = { Text("Omset Tertinggi") }
                        )
                        FilterChip(
                            selected = outletSortFalling,
                            onClick = { outletSortFalling = true },
                            label = { Text("Prioritas Outlet Turun") }
                        )
                    }
                    DetailSearchField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Cari outlet aktif, kode, rayon…"
                    )
                    val filteredBought = remember(detail.boughtOutlets, searchQuery, outletSortFalling) {
                        val q = searchQuery.trim()
                        val base = if (q.isEmpty()) detail.boughtOutlets
                        else detail.boughtOutlets.filter {
                            it.outletName.contains(q, ignoreCase = true) ||
                                it.outletNo.contains(q, ignoreCase = true) ||
                                it.rayon.contains(q, ignoreCase = true)
                        }
                        if (outletSortFalling) base.sortedBy { it.delta5wPct ?: Double.POSITIVE_INFINITY }
                        else base
                    }
                    if (filteredBought.isEmpty()) {
                        Text(
                            text = "Belum ada outlet aktif pada cakupan ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            filteredBought.take(visibleLimit).forEach { outlet ->
                                SalesmanOutletRowCard(outlet = outlet, onClick = { onOpenOutlet(outlet.outletKey) })
                            }
                            if (filteredBought.size > visibleLimit) {
                                OutlinedButton(
                                    onClick = { visibleLimit += 35 },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Muat lebih banyak (${filteredBought.size - visibleLimit} tersisa)")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun TargetPaceSummaryCard(detail: SalesmanProfileDetail) {
    val bi = LocalBiColors.current
    val r = detail.row
    val (_, statusColor) = salesmanPaceColors(r.paceStatus)

    Surface(
        color = bi.tableAltRowBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.8.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (r.hasTarget) "Pencapaian Target Omset" else "Performa Omset Netto",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = M245Formatters.compactRp(r.omset),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (r.hasTarget) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = M245Formatters.pct(r.achPct),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = statusColor
                        )
                        Text(
                            text = "Target ${M245Formatters.compactRp(r.targetOmset, false)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (r.hasTarget) {
                LinearProgressIndicator(
                    progress = { (r.achPct / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (r.hasTarget) {
                    val gapSign = if (r.gapOmset >= 0) "+" else "-"
                    MiniStatBlock(
                        label = "Gap Total",
                        value = "$gapSign${M245Formatters.compactRp(kotlin.math.abs(r.gapOmset), false)}",
                        color = if (r.gapOmset >= 0) bi.positive else bi.negative,
                        modifier = Modifier.weight(1f)
                    )
                    MiniStatBlock(
                        label = if (detail.isSinglePeriodScope) "Butuh / Sisa HK" else "Rata-rata / Prd",
                        value = if (detail.isSinglePeriodScope) {
                            if (r.gapPerRemainingHk > 0) M245Formatters.compactRp(r.gapPerRemainingHk, false) else "Tercapai"
                        } else {
                            M245Formatters.compactRp(detail.avgPerPeriodOmset, false)
                        },
                        color = if (detail.isSinglePeriodScope && r.gapPerRemainingHk > 0) bi.warning else bi.positive,
                        modifier = Modifier.weight(1f)
                    )
                }
                MiniStatBlock(
                    label = if (detail.isSinglePeriodScope) "Proyeksi EOM" else "Qty Karton",
                    value = if (detail.isSinglePeriodScope) {
                        M245Formatters.compactRp(detail.projectedEomOmset, false)
                    } else {
                        "${M245Formatters.fmtDec1(r.qtyCarton)} Ktn"
                    },
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (detail.estimatedIncentiveRp > 0.0) {
                Surface(
                    color = bi.positiveContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Estimasi Insentif Aktif",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = bi.positive
                            )
                            if (detail.incentiveDetailLabel.isNotBlank()) {
                                Text(
                                    text = detail.incentiveDetailLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = bi.positive.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = M245Formatters.compactRp(detail.estimatedIncentiveRp),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = bi.positive
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatBlock(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QualityGapTile(
    metric: SalesmanQualityMetricRow,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val (_, statusColor) = salesmanPaceColors(metric.status)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(0.7.dp, bi.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = metric.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = metric.gapText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    ),
                    color = statusColor
                )
            }
            Text(
                text = metric.actualText,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (metric.hasTarget) {
                    "Tgt ${metric.targetText} · Ach ${M245Formatters.pct(metric.achPct ?: 0.0)}"
                } else {
                    "Tim ${metric.teamAvgText} · ${metric.formulaHint}"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OmsetGapDetailRow(
    item: SalesmanOmsetGapRow,
    isSinglePeriodScope: Boolean
) {
    val bi = LocalBiColors.current
    val (_, statusColor) = salesmanPaceColors(item.paceStatus)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(0.7.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        if (item.code.isNotBlank()) append("${item.code} · ")
                        if (item.subtitle.isNotBlank()) append("${item.subtitle} · ")
                        append("${M245Formatters.fmtDec1(item.qtyCarton)} Ktn · ${item.oaCount} OA")
                        if (item.returnPct >= 2.0) append(" · Ret ${M245Formatters.pct(item.returnPct)}")
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = M245Formatters.compactRp(item.actualOmset, false),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (item.hasTarget) {
                        Text(
                            text = "Ach ${M245Formatters.pct(item.achPct)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = statusColor
                        )
                    } else if (item.delta5wPct != null) {
                        Text(
                            text = String.format(Locale.US, "Δ5W %+.0f%%", item.delta5wPct),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = statusColor
                        )
                    }
                }
            }

            if (item.hasTarget) {
                LinearProgressIndicator(
                    progress = { (item.achPct / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val gapSign = if (item.gapOmset >= 0) "+" else "-"
                    Text(
                        text = "Tgt ${M245Formatters.compactRp(item.targetOmset, false)} · Gap $gapSign${M245Formatters.compactRp(kotlin.math.abs(item.gapOmset), false)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontSize = 10.sp),
                        color = if (item.gapOmset >= 0) bi.positive else bi.negative
                    )
                    if (isSinglePeriodScope && item.gapPerRemainingHk > 0.0) {
                        Text(
                            text = "Butuh ${M245Formatters.compactRp(item.gapPerRemainingHk, false)}/HK",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = bi.warning
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgramEvalDetailCard(prog: SalesmanProgramEvalRow) {
    val bi = LocalBiColors.current
    val (_, statusColor) = salesmanPaceColors(prog.paceStatus)
    val (catBg, catFg) = when (prog.category) {
        SalesmanProgramCategory.PRODUK_FOKUS -> bi.purpleContainer to bi.purple
        SalesmanProgramCategory.NPL -> bi.infoContainer to bi.info
        SalesmanProgramCategory.MUST_HAVE -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        SalesmanProgramCategory.PROGRAM_BERJALAN -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        SalesmanProgramCategory.DYNAMIC_KPI -> bi.warningContainer to bi.warning
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.8.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProductTagPill(text = prog.category.label.uppercase(), bgColor = catBg, fgColor = catFg)
                if (prog.hasTarget) {
                    Text(
                        text = "Ach ${M245Formatters.pct(prog.achPct)}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = statusColor
                    )
                }
            }
            Text(
                text = prog.ruleName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bi.tableAltRowBg, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStatBlock(
                    label = "Omset",
                    value = if (prog.targetOmset > 0.0) {
                        "${M245Formatters.compactRp(prog.actualOmset, false)} / ${M245Formatters.compactRp(prog.targetOmset, false)}"
                    } else {
                        M245Formatters.compactRp(prog.actualOmset, false)
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.2f)
                )
                MiniStatBlock(
                    label = if (prog.targetOa > 0) "OA (Gap ${if (prog.gapOa >= 0) "+${prog.gapOa}" else prog.gapOa})" else "Sebaran",
                    value = if (prog.targetOa > 0) "${prog.actualOa}/${prog.targetOa} OA" else "${prog.actualOa} OA",
                    color = if (prog.targetOa > 0 && prog.gapOa < 0) bi.negative else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (prog.extraSummary.isNotBlank()) {
                Text(
                    text = prog.extraSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (prog.unsoldSkus.isNotEmpty()) {
                Text(
                    text = "Belum terjual (${prog.unsoldSkus.size}):",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = bi.negative
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    prog.unsoldSkus.take(6).forEach { sku ->
                        ProductTagPill(
                            text = sku,
                            bgColor = bi.negativeContainer,
                            fgColor = bi.negative
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaceMiniMetric(label: String, value: String, deltaPct: Double?) {
    val bi = LocalBiColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
        )
        if (deltaPct != null) {
            Text(
                text = String.format(Locale.US, "%+.0f%%", deltaPct),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                color = if (deltaPct >= 0) bi.positive else bi.negative
            )
        }
    }
}

@Composable
private fun DetailSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                }
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SalesmanOutletRowCard(
    outlet: SalesmanOutletDetailRow,
    onClick: () -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.6.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = outlet.outletName,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (outlet.outletNo.isNotBlank()) append("${outlet.outletNo} · ")
                        append(outlet.rayon)
                        if (outlet.tipe.isNotBlank() && outlet.tipe != "—") append(" · ${outlet.tipe}")
                        if (outlet.isActiveBuyer) append(" · ${outlet.invoiceCount} faktur")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (outlet.isActiveBuyer) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = M245Formatters.compactRp(outlet.omset, false),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    val d5w = outlet.delta5wPct
                    if (d5w != null) {
                        Text(
                            text = String.format(Locale.US, "%+.0f%% vs 5W", d5w),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontSize = 10.sp),
                            color = if (d5w >= 0) bi.positive else bi.negative
                        )
                    } else {
                        Text(
                            text = "${M245Formatters.fmtDec1(outlet.qtyCarton)} Ktn",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                ProductTagPill(
                    text = "BELUM BELI",
                    bgColor = bi.warningContainer,
                    fgColor = bi.warning
                )
            }
        }
    }
}
