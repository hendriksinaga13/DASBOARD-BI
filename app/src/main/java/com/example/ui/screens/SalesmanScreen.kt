package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.domain.ProductReturnStatus
import com.example.domain.SalesmanPaceStatus
import com.example.domain.SalesmanPerformanceRow
import com.example.domain.SalesmanQuickFilter
import com.example.domain.SalesmanSortCol
import com.example.domain.SalesmanTab
import com.example.domain.SalesmanTeamSummaryRow
import com.example.domain.SalesmanViewMode
import com.example.ui.components.EmptyDashboardState
import com.example.ui.components.LazyLoadMoreFooter
import com.example.ui.components.QuickSalesmanCoachingDialog
import com.example.ui.components.SalesmanCoachingCard
import com.example.ui.components.SalesmanCoachingListHeaderBar
import com.example.ui.components.SalesmanStickyTableHeader
import com.example.ui.components.SalesmanStickyTableRow
import com.example.ui.components.SalesmanTeamSummaryCard
import com.example.ui.components.SalesmanUnifiedIndicatorCard
import com.example.ui.components.SegmentedSelector
import com.example.ui.components.rememberAutoInfiniteScroll
import com.example.ui.theme.LocalBiColors

private val COMPACT_SALESMAN_SORT_OPTIONS = listOf(
    SalesmanSortCol.OMSET,
    SalesmanSortCol.ACH_PCT,
    SalesmanSortCol.GAP_PER_HK,
    SalesmanSortCol.BELUM_BELI,
    SalesmanSortCol.DELTA_5W,
    SalesmanSortCol.RETUR_PCT,
    SalesmanSortCol.NAME
)

@Composable
fun SalesmanScreen(
    uiState: DashboardUiState,
    onSalesmanTabChange: (SalesmanTab) -> Unit,
    onSalesmanViewModeChange: (SalesmanViewMode) -> Unit = {},
    onQuickFilterChange: (SalesmanQuickFilter) -> Unit,
    onToggleSort: (SalesmanSortCol) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSalesmanClick: (SalesmanPerformanceRow) -> Unit,
    onTeamDrillDown: (SalesmanTeamSummaryRow) -> Unit,
    onExportCsv: () -> Unit,
    onOpenSalesmanReport: (String?) -> Unit = {},
    onQuickWhatsAppSalesman: (SalesmanPerformanceRow) -> Unit = {},
    onQuickUrgentOutlets: (String) -> Unit = {},
    onSaveQuickCoachingActivity: (
        row: SalesmanPerformanceRow,
        focusPoint: String,
        note: String,
        isDone: Boolean
    ) -> Unit = { _, _, _, _ -> },
    selectedSalesmanNames: Set<String> = emptySet(),
    onStartSalesmanSelection: (String) -> Unit = {},
    onToggleSalesmanSelection: (String) -> Unit = {},
    onClearSalesmanSelection: () -> Unit = {},
    onFilteredSalesmenChange: (List<SalesmanPerformanceRow>) -> Unit = {},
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
    val bi = LocalBiColors.current
    val isSelectionMode = selectedSalesmanNames.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        onClearSalesmanSelection()
    }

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
    val activeViewMode = uiState.salesmanViewMode
    val quickFilter = uiState.salesmanQuickFilter
    val sortCol = uiState.salesmanSortCol
    val sortDesc = uiState.salesmanSortDesc
    val searchQuery = uiState.salesmanSearchQuery

    var isFilterPanelExpanded by remember { mutableStateOf(false) }
    var quickCoachingTarget by remember { mutableStateOf<SalesmanPerformanceRow?>(null) }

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

    LaunchedEffect(filteredSalesmen) {
        onFilteredSalesmenChange(filteredSalesmen)
    }

    val filteredTeams = remember(computed.salesmanTeamSummaries, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) computed.salesmanTeamSummaries
        else computed.salesmanTeamSummaries.filter { it.groupName.contains(q, ignoreCase = true) }
    }

    val activeExtraFilterCount = remember(activeTab, sortCol, sortDesc) {
        var count = 0
        if (activeTab != SalesmanTab.SALESMAN) count++
        if (sortCol != SalesmanSortCol.OMSET || !sortDesc) count++
        count
    }

    val activeFilterLabel = remember(quickFilter, sortCol) {
        val parts = mutableListOf<String>()
        if (quickFilter != SalesmanQuickFilter.ALL) parts.add(quickFilter.label)
        if (sortCol != SalesmanSortCol.OMSET) parts.add("Urut ${sortCol.label}")
        parts.joinToString(" · ")
    }

    val paging = rememberAutoInfiniteScroll(
        listState = listState,
        totalCount = filteredSalesmen.size,
        resetKey = listOf(activeTab, activeViewMode, quickFilter, sortCol, sortDesc, searchQuery, filteredSalesmen.size),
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1 Kartu Indikator Tim Salesman Terpadu (putih bersih, klik langsung menyaring daftar)
        item(key = "salesman_unified_indicator") {
            SalesmanUnifiedIndicatorCard(
                kpi = kpi,
                portfolio = portfolio,
                benchmark = computed.salesmanBenchmark,
                totalSalesmanCount = computed.salesmanTable.size,
                activeFilter = quickFilter,
                onSelectFilter = { nextFilter ->
                    if (activeTab != SalesmanTab.SALESMAN) {
                        onSalesmanTabChange(SalesmanTab.SALESMAN)
                    }
                    onQuickFilterChange(nextFilter)
                },
                onResetFilter = {
                    onSalesmanTabChange(SalesmanTab.SALESMAN)
                    onQuickFilterChange(SalesmanQuickFilter.ALL)
                }
            )
        }

        // Bar Cari Ringkas + Tombol Filter Lipat + Ganti Kartu/Tabel
        item(key = "salesman_compact_controls") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.85.dp, bi.borderSubtle),
                shadowElevation = 0.5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                                    text = if (activeTab == SalesmanTab.SALESMAN) {
                                        "Cari salesman, tim, rayon…"
                                    } else {
                                        "Cari nama tim atau divisi…"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Cari salesman",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.testTag("salesman_search_clear_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Hapus pencarian",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("salesman_search_input")
                        )

                        Surface(
                            onClick = { isFilterPanelExpanded = !isFilterPanelExpanded },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isFilterPanelExpanded || activeExtraFilterCount > 0) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            },
                            border = BorderStroke(
                                width = if (isFilterPanelExpanded || activeExtraFilterCount > 0) 1.dp else 0.75.dp,
                                color = if (isFilterPanelExpanded || activeExtraFilterCount > 0) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    bi.borderSubtle
                                }
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("salesman_filter_collapse_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (activeExtraFilterCount > 0) {
                                            Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                                Text(
                                                    text = activeExtraFilterCount.toString(),
                                                    fontSize = 9.sp,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = "Buka atau tutup filter salesman",
                                        tint = if (isFilterPanelExpanded || activeExtraFilterCount > 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = "Filter",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFilterPanelExpanded || activeExtraFilterCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }

                        if (activeTab == SalesmanTab.SALESMAN) {
                            IconButton(
                                onClick = {
                                    val next = if (activeViewMode == SalesmanViewMode.CARD) {
                                        SalesmanViewMode.TABLE
                                    } else {
                                        SalesmanViewMode.CARD
                                    }
                                    onSalesmanViewModeChange(next)
                                },
                                modifier = Modifier.testTag("salesman_view_mode_toggle_btn")
                            ) {
                                Icon(
                                    imageVector = if (activeViewMode == SalesmanViewMode.CARD) {
                                        Icons.Default.TableRows
                                    } else {
                                        Icons.Default.ViewAgenda
                                    },
                                    contentDescription = if (activeViewMode == SalesmanViewMode.CARD) {
                                        "Ubah ke tampilan tabel metrik"
                                    } else {
                                        "Ubah ke tampilan kartu coaching"
                                    },
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = isFilterPanelExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.75f))

                            // Salesman vs Tim/Divisi Switcher
                            SegmentedSelector(
                                options = SalesmanTab.entries,
                                selected = activeTab,
                                labelOf = { tab ->
                                    when (tab) {
                                        SalesmanTab.SALESMAN -> "Salesman (${computed.salesmanTable.size})"
                                        SalesmanTab.TIM_DIVISI -> "Tim / Divisi (${computed.salesmanTeamSummaries.size})"
                                    }
                                },
                                onSelect = onSalesmanTabChange
                            )

                            // Sort Chips (when in Salesman tab)
                            if (activeTab == SalesmanTab.SALESMAN) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sort,
                                        contentDescription = "Urutkan salesman",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    COMPACT_SALESMAN_SORT_OPTIONS.forEach { col ->
                                        val selected = sortCol == col
                                        val dirSuffix = if (selected) (if (sortDesc) " ↓" else " ↑") else ""
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onToggleSort(col) },
                                            label = { Text("${col.label}$dirSuffix", style = MaterialTheme.typography.labelSmall) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            ),
                                            modifier = Modifier.testTag("salesman_sort_chip_${col.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            // Team Report & CSV Export Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onOpenSalesmanReport(null) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(48.dp)
                                        .testTag("open_salesman_report_button")
                                ) {
                                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Laporan Tim (PDF/PNG/WA)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = onExportCsv,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(0.7f)
                                        .height(48.dp)
                                        .testTag("export_salesman_csv_button")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("CSV", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeTab == SalesmanTab.SALESMAN) {
            if (filteredSalesmen.isEmpty()) {
                item(key = "salesman_empty") {
                    SalesmanEmptyNotice(
                        title = "Tidak ada salesman yang cocok",
                        subtitle = "Ubah indikator filter atau kata kunci pencarian untuk melihat salesman lainnya."
                    )
                }
            } else if (activeViewMode == SalesmanViewMode.CARD) {
                item(key = "salesman_coaching_header") {
                    SalesmanCoachingListHeaderBar(
                        totalCount = filteredSalesmen.size,
                        activeFilterLabel = activeFilterLabel,
                        isSelectionMode = isSelectionMode
                    )
                }

                itemsIndexed(
                    items = visibleSalesmen,
                    key = { _, item -> "card_${item.salesman}" }
                ) { index, row ->
                    SalesmanCoachingCard(
                        row = row,
                        rank = index + 1,
                        isSinglePeriodScope = portfolio.isSinglePeriodScope,
                        isSelectionMode = isSelectionMode,
                        isSelected = row.salesman in selectedSalesmanNames,
                        onClick = {
                            if (isSelectionMode) {
                                onToggleSalesmanSelection(row.salesman)
                            } else {
                                onSalesmanClick(row)
                            }
                        },
                        onLongClick = { onStartSalesmanSelection(row.salesman) },
                        onQuickWhatsApp = { onQuickWhatsAppSalesman(row) },
                        onQuickReport = { onOpenSalesmanReport(row.salesman) },
                        onQuickUrgentOutlets = { onQuickUrgentOutlets(row.salesman) },
                        onQuickLogCoaching = { quickCoachingTarget = row }
                    )
                }

                item(key = "salesman_load_more_cards") {
                    LazyLoadMoreFooter(
                        loadedCount = visibleSalesmen.size,
                        totalCount = filteredSalesmen.size,
                        isLoadingMore = paging.isLoadingMore,
                        itemLabel = "salesman"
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
                    key = { _, item -> "tbl_${item.salesman}" }
                ) { index, row ->
                    SalesmanStickyTableRow(
                        row = row,
                        index = index,
                        horizScroll = horizScroll,
                        isSinglePeriodScope = portfolio.isSinglePeriodScope,
                        onClick = {
                            if (isSelectionMode) {
                                onToggleSalesmanSelection(row.salesman)
                            } else {
                                onSalesmanClick(row)
                            }
                        }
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

    val coachingTarget = quickCoachingTarget
    if (coachingTarget != null) {
        QuickSalesmanCoachingDialog(
            row = coachingTarget,
            onDismiss = { quickCoachingTarget = null },
            onSave = { focusPoint, note, isDone ->
                onSaveQuickCoachingActivity(coachingTarget, focusPoint, note, isDone)
                quickCoachingTarget = null
            }
        )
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
