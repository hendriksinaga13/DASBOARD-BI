package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.DashboardUiState
import com.example.domain.FilterDimension
import com.example.domain.FilterScope
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.OutletHealthFilter
import com.example.domain.OutletHealthStatus
import com.example.domain.OutletMonitoringRow
import com.example.domain.OutletSortBy
import com.example.domain.OutletTab
import com.example.domain.OutletViewMode
import com.example.ui.components.AggregateBenchmarkCard
import com.example.ui.components.BiKpiCard
import com.example.ui.components.EmptyDashboardState
import com.example.ui.components.KpiAccent
import com.example.ui.components.LazyLoadMoreFooter
import com.example.ui.components.OutletDualRowCard
import com.example.ui.components.OutletSummaryCard
import com.example.ui.components.OutletTableHeader
import com.example.ui.components.OutletTotalFooterCard
import com.example.ui.components.OutletTotals
import com.example.ui.components.ScreenLocalFilterStrip
import com.example.ui.components.SegmentedSelector
import com.example.ui.components.rememberAutoInfiniteScroll
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import kotlin.math.roundToInt

@Composable
fun OutletScreen(
    uiState: DashboardUiState,
    onOutletTabChange: (OutletTab) -> Unit,
    onViewModeChange: (OutletViewMode) -> Unit,
    onSortByChange: (OutletSortBy) -> Unit,
    onHealthFilterChange: (OutletHealthFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTogglePriority: (OutletMonitoringRow) -> Unit,
    onShareFollowUpWhatsApp: (List<OutletMonitoringRow>) -> Unit,
    onExportCsv: (List<OutletMonitoringRow>) -> Unit,
    onOutletClick: (String) -> Unit,
    onOpenFilePicker: () -> Unit,
    onLoadDemoData: () -> Unit,
    onOpenLocalDimension: (FilterDimension) -> Unit,
    onResetLocalFilter: () -> Unit,
    onRemoveLocalDimension: (FilterDimension) -> Unit = {},
    onPromoteLocalToGlobal: () -> Unit = {},
    onOpenGlobalFilter: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val computed = uiState.computed
    val kpi = computed.outletKpi
    val bi = LocalBiColors.current
    val localFilter = uiState.localFilters[FilterScope.OUTLET] ?: LocalFilterState()
    val followUps = uiState.outletFollowUps

    if (computed.totalRowCount == 0 && uiState.files.isEmpty()) {
        Box(modifier = modifier.padding(14.dp)) {
            EmptyDashboardState(
                onOpenFilePicker = onOpenFilePicker,
                onLoadDemoData = onLoadDemoData
            )
        }
        return
    }

    val baseRows = when (uiState.outletTab) {
        OutletTab.AKTIF -> computed.outletRowsAktif
        OutletTab.BELUM -> computed.outletRowsBelum
        OutletTab.SEMUA -> computed.outletRowsSemua
    }

    val healthCounts = remember(computed.outletRowsSemua, followUps) {
        val all = computed.outletRowsSemua
        OutletHealthCounts(
            tercapai = all.count { it.healthStatus == OutletHealthStatus.TERCAPAI },
            diBawahTarget = all.count { it.healthStatus == OutletHealthStatus.DI_BAWAH_TARGET },
            belumBeli = all.count { it.healthStatus == OutletHealthStatus.BELUM_BELI },
            prioritas = all.count { followUps[it.key]?.isPriority == true }
        )
    }

    val filteredAndSortedRows = remember(
        baseRows,
        uiState.outletHealthFilter,
        uiState.outletSearchQuery,
        uiState.outletSortBy,
        followUps
    ) {
        val q = uiState.outletSearchQuery.trim()
        val filtered = baseRows.filter { row ->
            val matchHealth = when (uiState.outletHealthFilter) {
                OutletHealthFilter.ALL -> true
                OutletHealthFilter.TERCAPAI -> row.healthStatus == OutletHealthStatus.TERCAPAI
                OutletHealthFilter.DI_BAWAH_TARGET -> row.healthStatus == OutletHealthStatus.DI_BAWAH_TARGET
                OutletHealthFilter.PRIORITAS -> followUps[row.key]?.isPriority == true
            }
            if (!matchHealth) return@filter false
            if (q.isEmpty()) return@filter true
            row.name.contains(q, ignoreCase = true) ||
                row.outletNo.contains(q, ignoreCase = true) ||
                row.salesman.contains(q, ignoreCase = true) ||
                row.rayon.contains(q, ignoreCase = true) ||
                row.kabupaten.contains(q, ignoreCase = true) ||
                row.tipe.contains(q, ignoreCase = true)
        }
        when (uiState.outletSortBy) {
            OutletSortBy.OMSET_DESC -> filtered.sortedWith(
                compareByDescending<OutletMonitoringRow> { it.capaiOms }.thenByDescending { it.tgtOms }
            )
            OutletSortBy.GAP_WORST -> filtered.sortedWith(
                compareBy<OutletMonitoringRow> { it.gapOms }.thenByDescending { it.tgtOms }
            )
            OutletSortBy.TARGET_DESC -> filtered.sortedByDescending { it.tgtOms }
            OutletSortBy.LAST_ORDER_OLDEST -> filtered.sortedWith(
                compareBy<OutletMonitoringRow> { it.lastOrderDate.ifBlank { "9999-99-99" } }
                    .thenByDescending { it.tgtOms }
            )
            OutletSortBy.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
        }
    }

    val listState = rememberLazyListState()
    val paging = rememberAutoInfiniteScroll(
        listState = listState,
        totalCount = filteredAndSortedRows.size,
        resetKey = listOf(
            uiState.outletTab,
            uiState.outletHealthFilter,
            uiState.outletSearchQuery,
            uiState.outletSortBy,
            uiState.outletViewMode,
            filteredAndSortedRows.size
        ),
        initialPageSize = 35,
        pageSize = 35
    )

    val visibleRows = remember(filteredAndSortedRows, paging.visibleCount) {
        filteredAndSortedRows.take(paging.visibleCount)
    }
    val horizScroll = rememberScrollState()
    val totalWeeks = kotlin.math.max(1, (uiState.workingDaysHk / 6.0).roundToInt())

    val totals = remember(filteredAndSortedRows) {
        OutletTotals(
            avg5wOms = filteredAndSortedRows.sumOf { it.avg5wOms },
            avg13wOms = filteredAndSortedRows.sumOf { it.avg13wOms },
            avgLmOms = filteredAndSortedRows.sumOf { it.avgLmOms },
            tgtOms = filteredAndSortedRows.sumOf { it.tgtOms },
            capaiOms = filteredAndSortedRows.sumOf { it.capaiOms },
            gapOms = filteredAndSortedRows.sumOf { it.gapOms },
            avg5wCtn = filteredAndSortedRows.sumOf { it.avg5wCtn },
            avg13wCtn = filteredAndSortedRows.sumOf { it.avg13wCtn },
            avgLmCtn = filteredAndSortedRows.sumOf { it.avgLmCtn },
            tgtCtn = filteredAndSortedRows.sumOf { it.tgtCtn },
            capaiCtn = filteredAndSortedRows.sumOf { it.capaiCtn },
            gapCtn = filteredAndSortedRows.sumOf { it.gapCtn }
        )
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("outlet_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "outlet_local_filter") {
            ScreenLocalFilterStrip(
                scope = FilterScope.OUTLET,
                globalFilter = uiState.filterState,
                localFilter = localFilter,
                onOpenDimension = onOpenLocalDimension,
                onResetLocal = onResetLocalFilter,
                onRemoveLocalDimension = onRemoveLocalDimension,
                onPromoteToGlobal = onPromoteLocalToGlobal,
                onOpenGlobalFilter = onOpenGlobalFilter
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

        // Health Summary Strip
        item(key = "outlet_health_strip") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.75.dp, bi.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HealthStatPill(
                        label = "Tercapai",
                        count = healthCounts.tercapai,
                        container = bi.positiveContainer,
                        content = bi.positive,
                        modifier = Modifier.weight(1f)
                    )
                    HealthStatPill(
                        label = "Di Bawah",
                        count = healthCounts.diBawahTarget,
                        container = bi.warningContainer,
                        content = bi.warning,
                        modifier = Modifier.weight(1f)
                    )
                    HealthStatPill(
                        label = "Belum Beli",
                        count = healthCounts.belumBeli,
                        container = bi.negativeContainer,
                        content = bi.negative,
                        modifier = Modifier.weight(1f)
                    )
                    HealthStatPill(
                        label = "Prioritas",
                        count = healthCounts.prioritas,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Controls Panel
        item(key = "outlet_controls") {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.75.dp, bi.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Monitoring Outlet (${filteredAndSortedRows.size} toko)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "TGT Bulanan = (50% 5W + 30% 13W + 20% LM) × $totalWeeks mgg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Action Buttons Row: Share WA Follow-Up & Export CSV
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onShareFollowUpWhatsApp(filteredAndSortedRows) },
                            enabled = filteredAndSortedRows.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("share_outlet_wa_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Kirim WA Follow-Up",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { onExportCsv(filteredAndSortedRows) },
                            enabled = filteredAndSortedRows.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(0.85f)
                                .height(48.dp)
                                .testTag("export_outlet_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("CSV")
                        }
                    }

                    // Quick Search Bar
                    OutlinedTextField(
                        value = uiState.outletSearchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = "Cari nama toko, no outlet, salesman, rayon…",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Cari outlet", modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (uiState.outletSearchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("outlet_search_clear_button")
                                ) {
                                    Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian", modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("outlet_search_input")
                    )

                    // Aktif / Belum / Semua Tabs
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

                    // Mode Toggle (Kartu vs Tabel 5W/13W)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutletViewMode.entries.forEach { mode ->
                            val selected = uiState.outletViewMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onViewModeChange(mode) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (mode == OutletViewMode.CARD) Icons.Default.ViewAgenda else Icons.Default.TableRows,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp)
                                    .testTag("outlet_view_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    // Health Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutletHealthFilter.entries.forEach { hf ->
                            val selected = uiState.outletHealthFilter == hf
                            FilterChip(
                                selected = selected,
                                onClick = { onHealthFilterChange(hf) },
                                label = {
                                    val suffix = if (hf == OutletHealthFilter.PRIORITAS && healthCounts.prioritas > 0) {
                                        " (${healthCounts.prioritas})"
                                    } else ""
                                    Text("${hf.label}$suffix", style = MaterialTheme.typography.labelMedium)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("outlet_health_chip_${hf.name.lowercase()}")
                            )
                        }
                    }

                    // Sort Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sort,
                            contentDescription = "Urutkan",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        OutletSortBy.entries.forEach { sort ->
                            val selected = uiState.outletSortBy == sort
                            FilterChip(
                                selected = selected,
                                onClick = { onSortByChange(sort) },
                                label = { Text(sort.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.testTag("outlet_sort_chip_${sort.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Empty State or Active View Mode
        if (visibleRows.isEmpty()) {
            item(key = "outlet_empty_rows") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.75.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            uiState.outletTab == OutletTab.BELUM && kpi.masterCount == 0 ->
                                "Muat file Master Outlet (DMP) pada menu Kelola Data untuk mendeteksi outlet yang belum bertransaksi."
                            uiState.outletHealthFilter == OutletHealthFilter.PRIORITAS ->
                                "Belum ada outlet yang ditandai sebagai Prioritas. Ketuk ikon bintang pada kartu outlet untuk menandainya."
                            else ->
                                "Tidak ada data outlet yang cocok dengan pencarian atau filter aktif."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else if (uiState.outletViewMode == OutletViewMode.CARD) {
            itemsIndexed(visibleRows, key = { _, row -> "card_${row.key}" }) { _, row ->
                OutletSummaryCard(
                    row = row,
                    followUp = followUps[row.key],
                    onClick = { onOutletClick(row.key) },
                    onTogglePriority = { onTogglePriority(row) }
                )
            }

            item(key = "outlet_load_more_cards") {
                LazyLoadMoreFooter(
                    loadedCount = visibleRows.size,
                    totalCount = filteredAndSortedRows.size,
                    isLoadingMore = paging.isLoadingMore,
                    itemLabel = "outlet"
                )
            }

            item(key = "outlet_card_summary_footer") {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "TOTAL ${filteredAndSortedRows.size} OUTLET",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Capai ${M245Formatters.compactRp(totals.capaiOms)} · ${M245Formatters.fmtKtn(totals.capaiCtn)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "TGT ${M245Formatters.compactRp(totals.tgtOms)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Gap ${if (totals.gapOms >= 0) "+" else ""}${M245Formatters.compactRp(totals.gapOms)}",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (totals.gapOms >= 0.0) bi.positive else bi.negative
                            )
                        }
                    }
                }
            }
        } else {
            // Table Mode (5W / 13W / LM Dual-Row)
            item(key = "outlet_table_header") {
                OutletTableHeader(scrollState = horizScroll)
            }

            itemsIndexed(visibleRows, key = { _, row -> "tbl_${row.key}" }) { index, row ->
                OutletDualRowCard(
                    row = row,
                    isPriority = followUps[row.key]?.isPriority == true,
                    isAlt = index % 2 == 1,
                    scrollState = horizScroll,
                    onClick = { onOutletClick(row.key) }
                )
            }

            item(key = "outlet_load_more_table") {
                LazyLoadMoreFooter(
                    loadedCount = visibleRows.size,
                    totalCount = filteredAndSortedRows.size,
                    isLoadingMore = paging.isLoadingMore,
                    itemLabel = "outlet"
                )
            }

            item(key = "outlet_totals_footer") {
                OutletTotalFooterCard(totals = totals, scrollState = horizScroll)
            }
        }
    }
}

@Composable
private fun HealthStatPill(
    label: String,
    count: Int,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = M245Formatters.fmtInt(count),
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = content,
                maxLines = 1
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class OutletHealthCounts(
    val tercapai: Int,
    val diBawahTarget: Int,
    val belumBeli: Int,
    val prioritas: Int
)
