package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.DashboardUiState
import com.example.domain.FilterDimension
import com.example.domain.FilterScope
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.OutletMonitoringRow
import com.example.domain.OutletTab
import com.example.ui.components.AggregateBenchmarkCard
import com.example.ui.components.BiKpiCard
import com.example.ui.components.EmptyDashboardState
import com.example.ui.components.KpiAccent
import com.example.ui.components.ScreenLocalFilterStrip
import com.example.ui.components.SegmentedSelector
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import kotlin.math.roundToInt

private val COL_NAME_W = 190.dp
private val COL_UNIT_W = 68.dp
private val COL_NUM_W = 92.dp

@Composable
fun OutletScreen(
    uiState: DashboardUiState,
    onOutletTabChange: (OutletTab) -> Unit,
    onExportCsv: () -> Unit,
    onOutletClick: (String) -> Unit,
    onOpenFilePicker: () -> Unit,
    onLoadDemoData: () -> Unit,
    onOpenLocalDimension: (FilterDimension) -> Unit,
    onResetLocalFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val computed = uiState.computed
    val kpi = computed.outletKpi
    val bi = LocalBiColors.current
    val localFilter = uiState.localFilters[FilterScope.OUTLET] ?: LocalFilterState()

    if (computed.totalRowCount == 0 && uiState.files.isEmpty()) {
        Box(modifier = modifier.padding(14.dp)) {
            EmptyDashboardState(
                onOpenFilePicker = onOpenFilePicker,
                onLoadDemoData = onLoadDemoData
            )
        }
        return
    }

    val activeRows = when (uiState.outletTab) {
        OutletTab.AKTIF -> computed.outletRowsAktif
        OutletTab.BELUM -> computed.outletRowsBelum
        OutletTab.SEMUA -> computed.outletRowsSemua
    }

    var displayLimit by remember(uiState.outletTab, activeRows.size) { mutableIntStateOf(60) }
    val visibleRows = remember(activeRows, displayLimit) { activeRows.take(displayLimit) }
    val horizScroll = rememberScrollState()
    val totalWeeks = kotlin.math.max(1, (uiState.workingDaysHk / 6.0).roundToInt())

    val totals = remember(activeRows) {
        OutletTotals(
            avg5wOms = activeRows.sumOf { it.avg5wOms },
            avg13wOms = activeRows.sumOf { it.avg13wOms },
            avgLmOms = activeRows.sumOf { it.avgLmOms },
            tgtOms = activeRows.sumOf { it.tgtOms },
            capaiOms = activeRows.sumOf { it.capaiOms },
            gapOms = activeRows.sumOf { it.gapOms },
            avg5wCtn = activeRows.sumOf { it.avg5wCtn },
            avg13wCtn = activeRows.sumOf { it.avg13wCtn },
            avgLmCtn = activeRows.sumOf { it.avgLmCtn },
            tgtCtn = activeRows.sumOf { it.tgtCtn },
            capaiCtn = activeRows.sumOf { it.capaiCtn },
            gapCtn = activeRows.sumOf { it.gapCtn }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("outlet_screen_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "outlet_local_filter") {
            ScreenLocalFilterStrip(
                scope = FilterScope.OUTLET,
                globalFilter = uiState.filterState,
                localFilter = localFilter,
                onOpenDimension = onOpenLocalDimension,
                onResetLocal = onResetLocalFilter
            )
        }

        item(key = "outlet_benchmark_card") {
            AggregateBenchmarkCard(
                title = "Agregat Outlet (5W · 13W · LM)",
                benchmark = computed.outletBenchmark
            )
        }

        item(key = "outlet_kpis") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiKpiCard(
                        label = "Master Outlet (DMP)",
                        value = if (kpi.masterCount > 0) M245Formatters.fmtInt(kpi.masterCount) else "—",
                        subtitle = if (kpi.masterCount > 0) "Salesman aktif LBP" else "Muat file DMP",
                        accent = KpiAccent.INFO,
                        modifier = Modifier.weight(1f)
                    )
                    BiKpiCard(
                        label = "Outlet Aktif (OA)",
                        value = M245Formatters.fmtInt(kpi.oa),
                        subtitle = if (kpi.masterCount > 0) {
                            "Coverage ${M245Formatters.pct(kpi.coveragePct)}"
                        } else {
                            "Toko bertransaksi"
                        },
                        accent = KpiAccent.POSITIVE,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiKpiCard(
                        label = "Belum Transaksi",
                        value = if (kpi.masterCount > 0) M245Formatters.fmtInt(kpi.notYetCount) else "—",
                        subtitle = "Potensi kunjungan salesman",
                        accent = KpiAccent.WARNING,
                        modifier = Modifier.weight(1f)
                    )
                    BiKpiCard(
                        label = "Avg Omset / OA",
                        value = M245Formatters.compactRp(kpi.avgOmsetPerOa),
                        subtitle = "HK ${uiState.workingDaysHk} hari ($totalWeeks mgg)",
                        accent = KpiAccent.BRAND,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "outlet_controls") {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, bi.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Monitoring Outlet (${activeRows.size} toko)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "TGT Bulanan = max(5W, 13W, LM) × $totalWeeks mgg · Geser tabel ke kanan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onExportCsv,
                            modifier = Modifier.testTag("export_outlet_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("CSV")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    SegmentedSelector(
                        options = OutletTab.entries,
                        selected = uiState.outletTab,
                        labelOf = { tab ->
                            when (tab) {
                                OutletTab.AKTIF -> "Aktif (${computed.outletRowsAktif.size})"
                                OutletTab.BELUM -> "Belum (${computed.outletRowsBelum.size})"
                                OutletTab.SEMUA -> "Semua (${computed.outletRowsSemua.size})"
                            }
                        },
                        onSelect = onOutletTabChange
                    )
                }
            }
        }

        item(key = "outlet_table_header") {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(horizScroll)
                        .padding(vertical = 10.dp, horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderCell("NAMA OUTLET", COL_NAME_W, TextAlign.Start)
                    HeaderCell("SATUAN", COL_UNIT_W, TextAlign.Center)
                    HeaderCell("AVG 5W", COL_NUM_W, TextAlign.End)
                    HeaderCell("AVG 13W", COL_NUM_W, TextAlign.End)
                    HeaderCell("AVG LM", COL_NUM_W, TextAlign.End)
                    HeaderCell("TGT BLN", COL_NUM_W, TextAlign.End)
                    HeaderCell("CAPAI", COL_NUM_W, TextAlign.End)
                    HeaderCell("GAP", COL_NUM_W, TextAlign.End)
                }
            }
        }

        if (visibleRows.isEmpty()) {
            item(key = "outlet_empty_rows") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (uiState.outletTab == OutletTab.BELUM && kpi.masterCount == 0) {
                            "Muat file Master Outlet (DMP) pada tab Data untuk mendeteksi outlet yang belum bertransaksi."
                        } else {
                            "Tidak ada data outlet untuk filter aktif."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            itemsIndexed(visibleRows, key = { _, row -> row.key }) { index, row ->
                OutletDualRowCard(
                    row = row,
                    isAlt = index % 2 == 1,
                    scrollState = horizScroll,
                    onClick = { onOutletClick(row.name) }
                )
            }

            if (activeRows.size > displayLimit) {
                item(key = "outlet_load_more") {
                    OutlinedButton(
                        onClick = { displayLimit += 60 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Tampilkan Lebih Banyak (${visibleRows.size} dari ${activeRows.size} outlet)")
                    }
                }
            }

            item(key = "outlet_totals_footer") {
                OutletTotalFooterCard(totals = totals, scrollState = horizScroll)
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: Dp, align: TextAlign) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        textAlign = align,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun OutletDualRowCard(
    row: OutletMonitoringRow,
    isAlt: Boolean,
    scrollState: androidx.compose.foundation.ScrollState,
    onClick: () -> Unit
) {
    val bi = LocalBiColors.current
    val bgColor = if (isAlt) bi.tableAltRowBg else MaterialTheme.colorScheme.surface

    Surface(
        color = bgColor,
        border = BorderStroke(0.5.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(COL_NAME_W)
                    .padding(end = 6.dp)
            ) {
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (row.outletNo.isNotBlank()) append("#${row.outletNo} · ")
                        append(row.salesman.ifBlank { "—" })
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                // Row 1: IN OMS
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UnitBadge("IN OMS", isCarton = false)
                    NumCell(M245Formatters.compactRp(row.avg5wOms, false))
                    NumCell(M245Formatters.compactRp(row.avg13wOms, false))
                    NumCell(M245Formatters.compactRp(row.avgLmOms, false))
                    NumCell(M245Formatters.compactRp(row.tgtOms, false), bold = true)
                    NumCell(M245Formatters.compactRp(row.capaiOms, false), bold = true)
                    GapCell(
                        text = "${if (row.gapOms > 0) "+" else ""}${M245Formatters.compactRp(row.gapOms, false)}",
                        isPositive = row.gapOms >= 0.0
                    )
                }
                HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.6f))
                // Row 2: IN CTN
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UnitBadge("IN CTN", isCarton = true)
                    NumCell(M245Formatters.fmtDec1(row.avg5wCtn))
                    NumCell(M245Formatters.fmtDec1(row.avg13wCtn))
                    NumCell(M245Formatters.fmtDec1(row.avgLmCtn))
                    NumCell(M245Formatters.fmtDec1(row.tgtCtn), bold = true)
                    NumCell(M245Formatters.fmtDec1(row.capaiCtn), bold = true)
                    GapCell(
                        text = "${if (row.gapCtn > 0) "+" else ""}${M245Formatters.fmtDec1(row.gapCtn)}",
                        isPositive = row.gapCtn >= 0.0
                    )
                }
            }
        }
    }
}

@Composable
private fun OutletTotalFooterCard(
    totals: OutletTotals,
    scrollState: androidx.compose.foundation.ScrollState
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.width(COL_NAME_W)) {
                Text(
                    text = "TOTAL AKUMULASI",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Ringkasan tab aktif",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UnitBadge("IN OMS", isCarton = false)
                    NumCell(M245Formatters.compactRp(totals.avg5wOms, false), bold = true)
                    NumCell(M245Formatters.compactRp(totals.avg13wOms, false), bold = true)
                    NumCell(M245Formatters.compactRp(totals.avgLmOms, false), bold = true)
                    NumCell(M245Formatters.compactRp(totals.tgtOms, false), bold = true)
                    NumCell(M245Formatters.compactRp(totals.capaiOms, false), bold = true)
                    GapCell(
                        text = "${if (totals.gapOms > 0) "+" else ""}${M245Formatters.compactRp(totals.gapOms, false)}",
                        isPositive = totals.gapOms >= 0.0
                    )
                }
                HorizontalDivider(color = bi.borderSubtle)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UnitBadge("IN CTN", isCarton = true)
                    NumCell(M245Formatters.fmtDec1(totals.avg5wCtn), bold = true)
                    NumCell(M245Formatters.fmtDec1(totals.avg13wCtn), bold = true)
                    NumCell(M245Formatters.fmtDec1(totals.avgLmCtn), bold = true)
                    NumCell(M245Formatters.fmtDec1(totals.tgtCtn), bold = true)
                    NumCell(M245Formatters.fmtDec1(totals.capaiCtn), bold = true)
                    GapCell(
                        text = "${if (totals.gapCtn > 0) "+" else ""}${M245Formatters.fmtDec1(totals.gapCtn)}",
                        isPositive = totals.gapCtn >= 0.0
                    )
                }
            }
        }
    }
}

@Composable
private fun UnitBadge(label: String, isCarton: Boolean) {
    val bi = LocalBiColors.current
    Box(
        modifier = Modifier.width(COL_UNIT_W),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = if (isCarton) bi.purpleContainer else bi.infoContainer,
            shape = RoundedCornerShape(5.dp)
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = if (isCarton) bi.purple else bi.info,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun NumCell(value: String, bold: Boolean = false) {
    Text(
        text = value,
        fontFamily = JetBrainsMono,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontSize = 11.sp,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier
            .width(COL_NUM_W)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun GapCell(text: String, isPositive: Boolean) {
    val bi = LocalBiColors.current
    Text(
        text = text,
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        color = if (isPositive) bi.positive else bi.negative,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier
            .width(COL_NUM_W)
            .padding(horizontal = 4.dp)
    )
}

private data class OutletTotals(
    val avg5wOms: Double,
    val avg13wOms: Double,
    val avgLmOms: Double,
    val tgtOms: Double,
    val capaiOms: Double,
    val gapOms: Double,
    val avg5wCtn: Double,
    val avg13wCtn: Double,
    val avgLmCtn: Double,
    val tgtCtn: Double,
    val capaiCtn: Double,
    val gapCtn: Double
)
