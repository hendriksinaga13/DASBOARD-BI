package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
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
import com.example.domain.ParetoClass
import com.example.domain.ProductContributionRow
import com.example.domain.ProductPushEngine
import com.example.domain.ProductQuickFilter
import com.example.domain.ProductReturnStatus
import com.example.domain.ProductSortBy
import com.example.domain.ProductTab
import com.example.domain.ProductTrendStatus
import com.example.domain.ProductViewMode
import com.example.ui.components.EmptyDashboardState
import com.example.ui.components.LazyLoadMoreFooter
import com.example.ui.components.ProductGroupSummaryCard
import com.example.ui.components.ProductSkuListHeaderBar
import com.example.ui.components.ProductSummaryCard
import com.example.ui.components.ProductSyncedTableHeader
import com.example.ui.components.ProductSyncedTableRow
import com.example.ui.components.ProductUnifiedIndicatorCard
import com.example.ui.components.QuickSkuPushDialog
import com.example.ui.components.ZeroSalesProductCard
import com.example.ui.components.rememberAutoInfiniteScroll
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

@Composable
fun ProductScreen(
    uiState: DashboardUiState,
    onProductTabChange: (ProductTab) -> Unit,
    onViewModeChange: (ProductViewMode) -> Unit,
    onSortByChange: (ProductSortBy) -> Unit,
    onQuickFilterChange: (ProductQuickFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSkuClick: (ProductContributionRow) -> Unit,
    onDivisionDrillDown: (String) -> Unit,
    onSubbrandDrillDown: (String) -> Unit,
    onExportCsv: () -> Unit,
    onOpenDataTab: () -> Unit,
    onOpenLocalDimension: (FilterDimension) -> Unit,
    onResetLocalFilter: () -> Unit,
    onRemoveLocalDimension: (FilterDimension) -> Unit = {},
    onPromoteLocalToGlobal: () -> Unit = {},
    onOpenGlobalFilter: () -> Unit = {},
    onQuickPushWhatsApp: (ProductContributionRow) -> Unit = {},
    onSaveQuickSkuPushActivity: (ProductContributionRow, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    selectedSkuKeys: Set<String> = emptySet(),
    onStartSkuSelection: (String) -> Unit = {},
    onToggleSkuSelection: (String) -> Unit = {},
    onClearSkuSelection: () -> Unit = {},
    onFilteredSkusChange: (List<ProductContributionRow>) -> Unit = {},
    onOpenFilePicker: () -> Unit,
    onLoadDemoData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val computed = uiState.computed
    val kpi = computed.productKpi
    val portfolioKpi = computed.productPortfolioKpi
    val bi = LocalBiColors.current

    if (computed.totalRowCount == 0 && uiState.files.isEmpty()) {
        Box(modifier = modifier.padding(14.dp)) {
            EmptyDashboardState(
                onOpenFilePicker = onOpenFilePicker,
                onLoadDemoData = onLoadDemoData
            )
        }
        return
    }

    val activeTab = uiState.productTab
    val viewMode = uiState.productViewMode
    val sortBy = uiState.productSortBy
    val quickFilter = uiState.productQuickFilter
    val searchQuery = uiState.productSearchQuery
    val isSelectionMode = selectedSkuKeys.isNotEmpty()

    val horizScroll = rememberScrollState()
    val listState = rememberLazyListState()
    var isControlsExpanded by remember { mutableStateOf(false) }
    var quickLogSku by remember { mutableStateOf<ProductContributionRow?>(null) }

    BackHandler(enabled = isSelectionMode) {
        onClearSkuSelection()
    }

    val filteredSkus = remember(computed.productTable, quickFilter, searchQuery, sortBy) {
        val q = searchQuery.trim()
        val afterQuick = when (quickFilter) {
            ProductQuickFilter.ALL -> computed.productTable
            ProductQuickFilter.PARETO_A -> computed.productTable.filter { it.paretoClass == ParetoClass.A }
            ProductQuickFilter.NAIK -> computed.productTable.filter { it.trendStatus == ProductTrendStatus.NAIK }
            ProductQuickFilter.TURUN -> computed.productTable.filter { it.trendStatus == ProductTrendStatus.TURUN }
            ProductQuickFilter.RETUR_TINGGI -> computed.productTable.filter { it.returnStatus == ProductReturnStatus.KRITIS }
            ProductQuickFilter.PROGRAM -> computed.productTable.filter { it.programTags.isNotEmpty() }
        }
        val afterSearch = if (q.isEmpty()) {
            afterQuick
        } else {
            afterQuick.filter {
                it.product.contains(q, ignoreCase = true) ||
                    it.pcode.contains(q, ignoreCase = true) ||
                    it.subbrand.contains(q, ignoreCase = true) ||
                    it.divisi.contains(q, ignoreCase = true)
            }
        }
        when (sortBy) {
            ProductSortBy.OMSET_DESC -> afterSearch.sortedByDescending { it.omset }
            ProductSortBy.CARTON_DESC -> afterSearch.sortedByDescending { it.qtyCarton }
            ProductSortBy.PENETRATION_DESC -> afterSearch.sortedByDescending { it.penetrationPct }
            ProductSortBy.DELTA_5W_DESC -> afterSearch.sortedByDescending { it.delta5wPct ?: Double.NEGATIVE_INFINITY }
            ProductSortBy.DELTA_5W_ASC -> afterSearch.sortedBy { it.delta5wPct ?: Double.POSITIVE_INFINITY }
            ProductSortBy.RETURN_DESC -> afterSearch.sortedByDescending { it.returnPct }
            ProductSortBy.NAME_ASC -> afterSearch.sortedBy { it.product.lowercase() }
        }
    }

    LaunchedEffect(filteredSkus) {
        onFilteredSkusChange(filteredSkus)
    }

    val filteredDivisions = remember(computed.productDivisionSummaries, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) computed.productDivisionSummaries
        else computed.productDivisionSummaries.filter { it.name.contains(q, ignoreCase = true) }
    }

    val filteredSubbrands = remember(computed.productSubbrandSummaries, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) computed.productSubbrandSummaries
        else computed.productSubbrandSummaries.filter { it.name.contains(q, ignoreCase = true) }
    }

    val filteredZeroSales = remember(computed.zeroSalesProducts, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) computed.zeroSalesProducts
        else computed.zeroSalesProducts.filter {
            it.productName.contains(q, ignoreCase = true) ||
                it.pcode.contains(q, ignoreCase = true) ||
                it.divisi.contains(q, ignoreCase = true) ||
                it.subbrand.contains(q, ignoreCase = true)
        }
    }

    val currentTotalCount = when (activeTab) {
        ProductTab.SKU -> filteredSkus.size
        ProductTab.DIVISI -> filteredDivisions.size
        ProductTab.SUBBRAND -> filteredSubbrands.size
        ProductTab.BELUM_TERJUAL -> filteredZeroSales.size
    }

    val activeFilterBadgeCount = remember(activeTab, quickFilter, sortBy, viewMode) {
        var c = 0
        if (activeTab != ProductTab.SKU) c++
        if (quickFilter != ProductQuickFilter.ALL) c++
        if (sortBy != ProductSortBy.OMSET_DESC) c++
        if (viewMode != ProductViewMode.CARD) c++
        c
    }

    val activeFilterLabel = when (activeTab) {
        ProductTab.SKU -> if (quickFilter == ProductQuickFilter.ALL) "Semua SKU" else quickFilter.label
        ProductTab.SUBBRAND -> "Ringkasan Subbrand"
        ProductTab.DIVISI -> "Ringkasan Divisi"
        ProductTab.BELUM_TERJUAL -> "SKU Belum Terjual"
    }

    val paging = rememberAutoInfiniteScroll(
        listState = listState,
        totalCount = currentTotalCount,
        resetKey = listOf(activeTab, viewMode, quickFilter, sortBy, searchQuery, currentTotalCount),
        initialPageSize = 35,
        pageSize = 35
    )

    val visibleSkus = remember(filteredSkus, paging.visibleCount) {
        filteredSkus.take(paging.visibleCount)
    }
    val visibleZeroSales = remember(filteredZeroSales, paging.visibleCount) {
        filteredZeroSales.take(paging.visibleCount)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("product_screen_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Single Unified Clickable Product Indicator Card (KPI + 6 Status Tiles + 5W/13W/LM)
        item(key = "product_unified_indicator") {
            ProductUnifiedIndicatorCard(
                kpi = kpi,
                portfolio = portfolioKpi,
                benchmark = computed.productBenchmark,
                totalSkuCount = computed.productTable.size,
                zeroSalesCount = computed.zeroSalesProducts.size,
                activeTab = activeTab,
                activeFilter = quickFilter,
                onSelectScopeAndFilter = { nextTab, nextFilter ->
                    onProductTabChange(nextTab)
                    onQuickFilterChange(nextFilter)
                },
                onReset = {
                    onProductTabChange(ProductTab.SKU)
                    onQuickFilterChange(ProductQuickFilter.ALL)
                }
            )
        }

        // 2. Compact White Search Bar + Collapsible Filter & Sort Panel + 1-Tap Card/Table Toggle
        item(key = "product_compact_search_controls") {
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
                                when (activeTab) {
                                    ProductTab.SKU -> "Cari SKU, PCode, subbrand…"
                                    ProductTab.SUBBRAND -> "Cari subbrand…"
                                    ProductTab.DIVISI -> "Cari divisi…"
                                    ProductTab.BELUM_TERJUAL -> "Cari SKU belum terjual…"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = bi.borderSubtle,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_search_input")
                    )

                    // Collapsible Filter Button
                    Surface(
                        onClick = { isControlsExpanded = !isControlsExpanded },
                        color = if (isControlsExpanded || activeFilterBadgeCount > 0) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = 0.9.dp,
                            color = if (isControlsExpanded || activeFilterBadgeCount > 0) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            } else {
                                bi.borderSubtle
                            }
                        ),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("product_filter_collapse_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Buka atau tutup filter produk",
                                tint = if (isControlsExpanded || activeFilterBadgeCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            if (activeFilterBadgeCount > 0) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = activeFilterBadgeCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (isControlsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // 1-Tap Card / Table Toggle Button (when on SKU tab)
                    if (activeTab == ProductTab.SKU) {
                        Surface(
                            onClick = {
                                onViewModeChange(
                                    if (viewMode == ProductViewMode.CARD) ProductViewMode.TABLE else ProductViewMode.CARD
                                )
                            },
                            color = if (viewMode == ProductViewMode.TABLE) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = 0.9.dp,
                                color = if (viewMode == ProductViewMode.TABLE) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    bi.borderSubtle
                                }
                            ),
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("product_view_mode_toggle")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (viewMode == ProductViewMode.CARD) {
                                        Icons.Default.TableChart
                                    } else {
                                        Icons.Default.ViewAgenda
                                    },
                                    contentDescription = if (viewMode == ProductViewMode.CARD) {
                                        "Ganti ke tampilan tabel"
                                    } else {
                                        "Ganti ke tampilan kartu"
                                    },
                                    tint = if (viewMode == ProductViewMode.TABLE) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Expandable Filter, Tab & Sort Drawer Card
                AnimatedVisibility(
                    visible = isControlsExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.85.dp, bi.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_filter_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Tampilan Level Produk",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ProductLevelTabPill(
                                    label = "SKU",
                                    count = computed.productTable.size,
                                    selected = activeTab == ProductTab.SKU,
                                    onClick = { onProductTabChange(ProductTab.SKU) },
                                    modifier = Modifier.testTag("product_tab_sku")
                                )
                                ProductLevelTabPill(
                                    label = "Subbrand",
                                    count = computed.productSubbrandSummaries.size,
                                    selected = activeTab == ProductTab.SUBBRAND,
                                    onClick = { onProductTabChange(ProductTab.SUBBRAND) },
                                    modifier = Modifier.testTag("product_tab_subbrand")
                                )
                                ProductLevelTabPill(
                                    label = "Divisi",
                                    count = computed.productDivisionSummaries.size,
                                    selected = activeTab == ProductTab.DIVISI,
                                    onClick = { onProductTabChange(ProductTab.DIVISI) },
                                    modifier = Modifier.testTag("product_tab_divisi")
                                )
                                ProductLevelTabPill(
                                    label = "Belum Terjual",
                                    count = computed.zeroSalesProducts.size,
                                    selected = activeTab == ProductTab.BELUM_TERJUAL,
                                    onClick = { onProductTabChange(ProductTab.BELUM_TERJUAL) },
                                    modifier = Modifier.testTag("product_tab_belum_terjual")
                                )
                            }

                            if (activeTab == ProductTab.SKU) {
                                HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))
                                Text(
                                    text = "Urutkan Daftar SKU",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ProductSortBy.entries.forEach { option ->
                                        FilterChip(
                                            selected = sortBy == option,
                                            onClick = { onSortByChange(option) },
                                            label = { Text(option.label, maxLines = 1) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("product_sort_${option.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onExportCsv,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("export_product_csv_button")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export CSV")
                                }
                                if (activeFilterBadgeCount > 0 || searchQuery.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            onProductTabChange(ProductTab.SKU)
                                            onQuickFilterChange(ProductQuickFilter.ALL)
                                            onSortByChange(ProductSortBy.OMSET_DESC)
                                            onViewModeChange(ProductViewMode.CARD)
                                            onSearchQueryChange("")
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("product_controls_reset_btn")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reset")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Content List by Active Level Tab
        when (activeTab) {
            ProductTab.SKU -> {
                if (filteredSkus.isEmpty()) {
                    item(key = "sku_empty") {
                        ProductEmptyNotice(
                            title = "Tidak ada SKU yang cocok",
                            subtitle = "Ubah indikator di kartu atas atau kata kunci pencarian untuk melihat daftar SKU lainnya."
                        )
                    }
                } else {
                    item(key = "sku_list_header") {
                        ProductSkuListHeaderBar(
                            totalCount = filteredSkus.size,
                            activeFilterLabel = activeFilterLabel,
                            isSelectionMode = isSelectionMode
                        )
                    }
                    if (viewMode == ProductViewMode.CARD) {
                        itemsIndexed(
                            items = visibleSkus,
                            key = { idx, p -> "card_${p.pcode}_${p.product}_$idx" }
                        ) { index, row ->
                            val skuKey = ProductPushEngine.skuKeyOf(row)
                            val isSelected = skuKey in selectedSkuKeys
                            ProductSummaryCard(
                                row = row,
                                rank = index + 1,
                                isSelectionMode = isSelectionMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (isSelectionMode) {
                                        onToggleSkuSelection(skuKey)
                                    } else {
                                        onSkuClick(row)
                                    }
                                },
                                onLongClick = {
                                    if (isSelectionMode) {
                                        onToggleSkuSelection(skuKey)
                                    } else {
                                        onStartSkuSelection(skuKey)
                                    }
                                },
                                onQuickPushWhatsApp = { onQuickPushWhatsApp(row) },
                                onQuickUnboughtOutlets = { onSkuClick(row) },
                                onQuickLogPush = { quickLogSku = row }
                            )
                        }
                    } else {
                        item(key = "sku_table_header") {
                            ProductSyncedTableHeader(
                                horizScroll = horizScroll,
                                sortBy = sortBy,
                                usesDmpBasis = portfolioKpi.usesDmpBasis,
                                onSelectSort = onSortByChange
                            )
                        }
                        itemsIndexed(
                            items = visibleSkus,
                            key = { idx, p -> "tbl_${p.pcode}_${p.product}_$idx" }
                        ) { index, row ->
                            ProductSyncedTableRow(
                                row = row,
                                index = index,
                                horizScroll = horizScroll,
                                onClick = { onSkuClick(row) }
                            )
                        }
                    }

                    item(key = "sku_load_more") {
                        LazyLoadMoreFooter(
                            loadedCount = visibleSkus.size,
                            totalCount = filteredSkus.size,
                            isLoadingMore = paging.isLoadingMore,
                            itemLabel = "SKU"
                        )
                    }
                }
            }

            ProductTab.DIVISI -> {
                if (filteredDivisions.isEmpty()) {
                    item(key = "div_empty") {
                        ProductEmptyNotice(
                            title = "Belum ada ringkasan divisi",
                            subtitle = "Tidak ditemukan divisi yang cocok dengan filter atau pencarian aktif."
                        )
                    }
                } else {
                    itemsIndexed(
                        items = filteredDivisions,
                        key = { idx, g -> "div_${g.name}_$idx" }
                    ) { index, group ->
                        ProductGroupSummaryCard(
                            group = group,
                            rank = index + 1,
                            onClick = { onDivisionDrillDown(group.name) }
                        )
                    }
                }
            }

            ProductTab.SUBBRAND -> {
                if (filteredSubbrands.isEmpty()) {
                    item(key = "sub_empty") {
                        ProductEmptyNotice(
                            title = "Belum ada ringkasan subbrand",
                            subtitle = "Tidak ditemukan subbrand yang cocok dengan filter atau pencarian aktif."
                        )
                    }
                } else {
                    itemsIndexed(
                        items = filteredSubbrands,
                        key = { idx, g -> "sub_${g.name}_$idx" }
                    ) { index, group ->
                        ProductGroupSummaryCard(
                            group = group,
                            rank = index + 1,
                            onClick = { onSubbrandDrillDown(group.name) }
                        )
                    }
                }
            }

            ProductTab.BELUM_TERJUAL -> {
                if (portfolioKpi.salesmanCoverageNote.isNotBlank()) {
                    item(key = "zero_sales_coverage_banner") {
                        Surface(
                            color = bi.infoContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.7.dp, bi.info.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = bi.info,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = portfolioKpi.salesmanCoverageNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (uiState.productMasterList.isEmpty()) {
                    item(key = "master_produk_missing") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.9.dp, bi.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "Master Produk Belum Diimpor",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Impor file Master Produk di menu Data agar sistem dapat mendeteksi SKU yang belum terjual pada periode aktif.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onOpenDataTab,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("open_data_import_master_produk")
                                ) {
                                    Text("Buka Menu Data")
                                }
                            }
                        }
                    }
                } else if (filteredZeroSales.isEmpty()) {
                    item(key = "zero_sales_all_sold") {
                        ProductEmptyNotice(
                            title = if (searchQuery.isBlank()) "Seluruh SKU Master Sudah Terjual" else "Tidak ada SKU yang cocok",
                            subtitle = if (searchQuery.isBlank()) {
                                "Semua produk pada cakupan Master Produk telah mencatatkan faktur penjualan."
                            } else {
                                "Coba kata kunci lain untuk mencari SKU belum terjual."
                            }
                        )
                    }
                } else {
                    itemsIndexed(
                        items = visibleZeroSales,
                        key = { idx, item -> "zero_${item.pcode}_${item.productName}_$idx" }
                    ) { _, item ->
                        ZeroSalesProductCard(item = item)
                    }
                    item(key = "zero_load_more") {
                        LazyLoadMoreFooter(
                            loadedCount = visibleZeroSales.size,
                            totalCount = filteredZeroSales.size,
                            isLoadingMore = paging.isLoadingMore,
                            itemLabel = "SKU belum terjual"
                        )
                    }
                }
            }
        }
    }

    quickLogSku?.let { targetSku ->
        QuickSkuPushDialog(
            row = targetSku,
            onDismiss = { quickLogSku = null },
            onSave = { focusPoint, note, isDone ->
                onSaveQuickSkuPushActivity(targetSku, focusPoint, note, isDone)
                quickLogSku = null
            }
        )
    }
}

@Composable
private fun ProductLevelTabPill(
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
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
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
private fun ProductEmptyNotice(
    title: String,
    subtitle: String
) {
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
