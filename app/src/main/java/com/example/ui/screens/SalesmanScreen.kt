package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.DashboardUiState
import com.example.domain.FilterDimension
import com.example.domain.FilterScope
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.ProductReturnStatus
import com.example.domain.SalesmanPaceStatus
import com.example.domain.SalesmanPerformanceRow
import com.example.domain.SalesmanQuickFilter
import com.example.domain.SalesmanSortCol
import com.example.domain.SalesmanTab
import com.example.domain.SalesmanTeamSummaryRow
import com.example.ui.components.AggregateBenchmarkCard
import com.example.ui.components.BiKpiCard
import com.example.ui.components.EmptyDashboardState
import com.example.ui.components.KpiAccent
import com.example.ui.components.LazyLoadMoreFooter
import com.example.ui.components.SalesmanStickyTableHeader
import com.example.ui.components.SalesmanStickyTableRow
import com.example.ui.components.SalesmanTeamSummaryCard
import com.example.ui.components.ScreenLocalFilterStrip
import com.example.ui.components.rememberAutoInfiniteScroll
import com.example.ui.theme.LocalBiColors
import java.util.Locale

@Composable
fun SalesmanScreen(
    uiState: DashboardUiState,
    onSalesmanTabChange: (SalesmanTab) -> Unit,
    onQuickFilterChange: (SalesmanQuickFilter) -> Unit,
    onToggleSort: (SalesmanSortCol) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSalesmanClick: (SalesmanPerformanceRow) -> Unit,
    onTeamDrillDown: (SalesmanTeamSummaryRow) -> Unit,
    onExportCsv: () -> Unit,
    onOpenSalesmanReport: (String?) -> Unit = {},
    onOpenLocalDimension: (FilterDimension) -> Unit,
    onResetLocalFilter: () -> Unit,
    onRemoveLocalDimension: (FilterDimension) -> Unit = {},
    onPromoteLocalToGlobal: () -> Unit = {},
    onOpenGlobalFilter: () -> Unit = {},
    onOpenFilePicker: () -> Unit,
    onLoadDemoData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val computed = uiState.computed
    val kpi = computed.salesmanKpi
    val portfolio = computed.salesmanPortfolioKpi
    val localFilter = uiState.localFilters[FilterScope.SALESMAN] ?: LocalFilterState()

    if (computed.totalRowCount == 0 && uiState.files.isEmpty()) {
        Box(modifier = modifier.padding(14.dp)) {
            EmptyDashboardState(
                onOpenFilePicker = onOpenFilePicker,
                onLoadDemoData = onLoadDemoData
            )
        }
        return
    }

    val activeTab = uiState.salesmanTab
    val quickFilter = uiState.salesmanQuickFilter
    val sortCol = uiState.salesmanSortCol
    val sortDesc = uiState.salesmanSortDesc
    val searchQuery = uiState.salesmanSearchQuery

    val horizScroll = rememberScrollState()
    val listState = rememberLazyListState()

    val filteredSalesmen = remember(computed.salesmanTable, quickFilter, searchQuery, sortCol, sortDesc) {
        val q = searchQuery.trim()
        val afterQuick = when (quickFilter) {
            SalesmanQuickFilter.ALL -> computed.salesmanTable
            SalesmanQuickFilter.ON_TRACK -> computed.salesmanTable.filter { it.paceStatus == SalesmanPaceStatus.ON_TRACK }
            SalesmanQuickFilter.PERLU_KEJAR -> computed.salesmanTable.filter { it.paceStatus == SalesmanPaceStatus.PERLU_KEJAR }
            SalesmanQuickFilter.KRITIS -> computed.salesmanTable.filter { it.paceStatus == SalesmanPaceStatus.KRITIS }
            SalesmanQuickFilter.TREN_TURUN -> computed.salesmanTable.filter { (it.delta5wPct ?: 0.0) <= -5.0 }
            SalesmanQuickFilter.RETUR_TINGGI -> computed.salesmanTable.filter { it.returnStatus == ProductReturnStatus.KRITIS }
            SalesmanQuickFilter.TANPA_TARGET -> computed.salesmanTable.filter { !it.hasTarget }
        }
        val afterSearch = if (q.isEmpty()) {
            afterQuick
        } else {
            afterQuick.filter {
                it.salesman.contains(q, ignoreCase = true) ||
                    it.salesTeam.contains(q, ignoreCase = true) ||
                    it.coverageLabel.contains(q, ignoreCase = true) ||
                    it.rayonLabel.contains(q, ignoreCase = true)
            }
        }
        val comparator = when (sortCol) {
            SalesmanSortCol.NAME -> compareBy<SalesmanPerformanceRow> { it.salesman.lowercase() }
            SalesmanSortCol.OMSET -> compareBy { it.omset }
            SalesmanSortCol.ACH_PCT -> compareBy { if (it.hasTarget) it.achPct else -1.0 }
            SalesmanSortCol.GAP_PER_HK -> compareBy {
                if (!it.hasTarget) Double.NEGATIVE_INFINITY
                else if (portfolio.isSinglePeriodScope) it.gapPerRemainingHk
                else -it.gapOmset
            }
            SalesmanSortCol.HHT_COV -> compareBy { it.hhtCoveragePct }
            SalesmanSortCol.BELUM_BELI -> compareBy { it.notYetCount }
            SalesmanSortCol.EC -> compareBy { it.efektifCall }
            SalesmanSortCol.IPT -> compareBy { it.ipt }
            SalesmanSortCol.VIR -> compareBy { it.vir }
            SalesmanSortCol.DROP_SIZE -> compareBy { it.dropSizeRp }
            SalesmanSortCol.DELTA_5W -> compareBy { it.delta5wPct ?: Double.NEGATIVE_INFINITY }
            SalesmanSortCol.RETUR_PCT -> compareBy { it.returnPct }
            SalesmanSortCol.CARTON -> compareBy { it.qtyCarton }
            SalesmanSortCol.INVOICE -> compareBy { it.invoices }
            SalesmanSortCol.SHARE -> compareBy { it.sharePct }
        }
        if (sortDesc) afterSearch.sortedWith(comparator.reversed())
        else afterSearch.sortedWith(comparator)
    }

    val filteredTeams = remember(computed.salesmanTeamSummaries, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) computed.salesmanTeamSummaries
        else computed.salesmanTeamSummaries.filter { it.groupName.contains(q, ignoreCase = true) }
    }

    val paging = rememberAutoInfiniteScroll(
        listState = listState,
        totalCount = filteredSalesmen.size,
        resetKey = listOf(activeTab, quickFilter, sortCol, sortDesc, searchQuery, filteredSalesmen.size),
        initialPageSize = 40,
        pageSize = 40
    )
    val visibleSalesmen = remember(filteredSalesmen, paging.visibleCount) {
        filteredSalesmen.take(paging.visibleCount)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("salesman_screen_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "salesman_local_filter") {
            ScreenLocalFilterStrip(
                scope = FilterScope.SALESMAN,
                globalFilter = uiState.filterState,
                localFilter = localFilter,
                onOpenDimension = onOpenLocalDimension,
                onResetLocal = onResetLocalFilter,
                onRemoveLocalDimension = onRemoveLocalDimension,
                onPromoteToGlobal = onPromoteLocalToGlobal,
                onOpenGlobalFilter = onOpenGlobalFilter
            )
        }

        item(key = "salesman_kpis") {
            val retAccent = when (portfolio.returnStatus) {
                ProductReturnStatus.KRITIS -> KpiAccent.NEGATIVE
                ProductReturnStatus.WASPADA -> KpiAccent.WARNING
                ProductReturnStatus.NORMAL -> KpiAccent.POSITIVE
            }
            val needAttention = portfolio.warningPaceCount + portfolio.criticalPaceCount

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiKpiCard(
                        label = "Salesman Aktif",
                        value = M245Formatters.fmtInt(portfolio.activeSalesmanCount),
                        subtitle = if (portfolio.hasAnyTarget) {
                            "${portfolio.onTrackCount} On-Track · $needAttention Kejar/Kritis"
                        } else {
                            "Memiliki transaksi aktif"
                        },
                        accent = KpiAccent.INFO,
                        modifier = Modifier.weight(1f)
                    )
                    BiKpiCard(
                        label = if (portfolio.hasAnyTarget) "Omset & Ach Tim" else "Total Omset",
                        value = M245Formatters.compactRp(kpi.omset),
                        subtitle = if (portfolio.hasAnyTarget) {
                            "Ach ${M245Formatters.pct(portfolio.teamAchPct)} / ${M245Formatters.compactRp(portfolio.totalTargetOmset, false)}"
                        } else {
                            "Kontribusi seluruh tim"
                        },
                        accent = KpiAccent.BRAND,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiKpiCard(
                        label = "Qty Karton",
                        value = M245Formatters.fmtKtn(kpi.qtyCarton),
                        subtitle = "Drop ${M245Formatters.compactRp(portfolio.avgDropSizeRp, false)}/faktur",
                        accent = KpiAccent.PURPLE,
                        modifier = Modifier.weight(1f)
                    )
                    BiKpiCard(
                        label = "Coverage DMP (HHT)",
                        value = if (portfolio.totalDmpCount > 0) M245Formatters.pct(portfolio.teamCoverageDmpPct) else "${portfolio.totalOaCount} OA",
                        subtitle = if (portfolio.totalDmpCount > 0) {
                            "${portfolio.totalOaCount}/${portfolio.totalDmpCount} · ${portfolio.totalNotYetCount} belum beli"
                        } else {
                            "Data Master DMP kosong"
                        },
                        accent = KpiAccent.POSITIVE,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiKpiCard(
                        label = "EC · IPT · VIR",
                        value = "${M245Formatters.fmtDec1(portfolio.avgEc)} · ${M245Formatters.fmtDec1(portfolio.avgIpt)}",
                        subtitle = "VIR ${String.format(Locale.US, "%.2fx", portfolio.avgVir)} · HK ${portfolio.elapsedHk}/${portfolio.workingDaysHk}",
                        accent = KpiAccent.INFO,
                        modifier = Modifier.weight(1f)
                    )
                    BiKpiCard(
                        label = "Rasio Retur Tim",
                        value = M245Formatters.pct(portfolio.returnPct),
                        subtitle = "${portfolio.highReturnSalesmanCount} salesman kritis (≥5%)",
                        accent = retAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "salesman_benchmark") {
            AggregateBenchmarkCard(
                title = "Agregat Tim Salesman (5W · 13W · LM)",
                benchmark = computed.salesmanBenchmark
            )
        }

        item(key = "salesman_tabs_and_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SalesmanSubTabPill(
                    label = "Salesman",
                    count = computed.salesmanTable.size,
                    selected = activeTab == SalesmanTab.SALESMAN,
                    onClick = { onSalesmanTabChange(SalesmanTab.SALESMAN) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("salesman_tab_list")
                )
                SalesmanSubTabPill(
                    label = "Tim / Divisi",
                    count = computed.salesmanTeamSummaries.size,
                    selected = activeTab == SalesmanTab.TIM_DIVISI,
                    onClick = { onSalesmanTabChange(SalesmanTab.TIM_DIVISI) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("salesman_tab_team")
                )
            }
        }

        item(key = "salesman_search_and_exports") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                if (activeTab == SalesmanTab.SALESMAN) "Cari nama salesman, tim, rayon…"
                                else "Cari nama tim atau divisi…"
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("salesman_search_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onOpenSalesmanReport(null) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("open_salesman_report_button")
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Laporan Tim (PDF/PNG/WA)", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onExportCsv,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("export_salesman_csv_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("CSV")
                    }
                }

                if (activeTab == SalesmanTab.SALESMAN) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SalesmanQuickFilter.entries.forEach { chip ->
                            val count = when (chip) {
                                SalesmanQuickFilter.ALL -> computed.salesmanTable.size
                                SalesmanQuickFilter.ON_TRACK -> portfolio.onTrackCount
                                SalesmanQuickFilter.PERLU_KEJAR -> portfolio.warningPaceCount
                                SalesmanQuickFilter.KRITIS -> portfolio.criticalPaceCount
                                SalesmanQuickFilter.TREN_TURUN -> portfolio.fallingTrendCount
                                SalesmanQuickFilter.RETUR_TINGGI -> portfolio.highReturnSalesmanCount
                                SalesmanQuickFilter.TANPA_TARGET -> portfolio.noTargetCount
                            }
                            FilterChip(
                                selected = quickFilter == chip,
                                onClick = { onQuickFilterChange(chip) },
                                label = { Text("${chip.label} ($count)", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("salesman_quick_${chip.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = "Kolom Nama terkunci di kiri · Geser metrik ke samping · Ketuk baris untuk Rapor Detail & Coaching",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (activeTab == SalesmanTab.SALESMAN) {
            if (filteredSalesmen.isEmpty()) {
                item(key = "salesman_empty") {
                    SalesmanEmptyNotice(
                        title = "Tidak ada salesman yang cocok",
                        subtitle = "Ubah filter cepat atau kata kunci pencarian untuk melihat salesman lainnya."
                    )
                }
            } else {
                item(key = "salesman_sticky_table_header") {
                    SalesmanStickyTableHeader(
                        horizScroll = horizScroll,
                        sortCol = sortCol,
                        sortDesc = sortDesc,
                        isSinglePeriodScope = portfolio.isSinglePeriodScope,
                        onToggleSort = onToggleSort
                    )
                }

                itemsIndexed(
                    items = visibleSalesmen,
                    key = { _, item -> item.salesman }
                ) { index, row ->
                    SalesmanStickyTableRow(
                        row = row,
                        index = index,
                        horizScroll = horizScroll,
                        isSinglePeriodScope = portfolio.isSinglePeriodScope,
                        onClick = { onSalesmanClick(row) }
                    )
                }

                item(key = "salesman_load_more") {
                    LazyLoadMoreFooter(
                        loadedCount = visibleSalesmen.size,
                        totalCount = filteredSalesmen.size,
                        isLoadingMore = paging.isLoadingMore,
                        itemLabel = "salesman"
                    )
                }
            }
        } else {
            if (filteredTeams.isEmpty()) {
                item(key = "team_empty") {
                    SalesmanEmptyNotice(
                        title = "Belum ada ringkasan Tim / Divisi",
                        subtitle = "Tidak ditemukan tim atau divisi yang cocok dengan filter aktif."
                    )
                }
            } else {
                itemsIndexed(
                    items = filteredTeams,
                    key = { idx, g -> "team_${g.groupName}_$idx" }
                ) { index, group ->
                    SalesmanTeamSummaryCard(
                        group = group,
                        rank = index + 1,
                        onClick = { onTeamDrillDown(group) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SalesmanSubTabPill(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else bi.borderSubtle
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = M245Formatters.fmtInt(count),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SalesmanEmptyNotice(title: String, subtitle: String) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.8.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
