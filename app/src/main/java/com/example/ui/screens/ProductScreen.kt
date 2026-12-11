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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DashboardUiState
import com.example.domain.FilterDimension
import com.example.domain.FilterScope
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.ProductContributionRow
import com.example.ui.components.AggregateBenchmarkCard
import com.example.ui.components.BiKpiCard
import com.example.ui.components.BiSectionCard
import com.example.ui.components.EmptyDashboardState
import com.example.ui.components.KpiAccent
import com.example.ui.components.LazyLoadMoreFooter
import com.example.ui.components.ScreenLocalFilterStrip
import com.example.ui.components.rememberAutoInfiniteScroll
import com.example.ui.theme.LocalBiColors

private enum class ProductSortCol {
    PRODUCT, SUBBRAND, CARTON, OMSET, SHARE, AVG_5W, AVG_13W, AVG_LM, LINES
}

@Composable
fun ProductScreen(
    uiState: DashboardUiState,
    onExportCsv: () -> Unit,
    onOpenEntityDetail: (FilterDimension, String) -> Unit,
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
    val kpi = computed.productKpi
    val localFilter = uiState.localFilters[FilterScope.PRODUK] ?: LocalFilterState()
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

    var sortCol by remember { mutableStateOf(ProductSortCol.OMSET) }
    var sortDesc by remember { mutableStateOf(true) }
    val horizScroll = rememberScrollState()
    val listState = rememberLazyListState()

    val sortedProducts = remember(computed.productTable, sortCol, sortDesc) {
        val comparator = when (sortCol) {
            ProductSortCol.PRODUCT -> compareBy<ProductContributionRow> { it.product }
            ProductSortCol.SUBBRAND -> compareBy { it.subbrand }
            ProductSortCol.CARTON -> compareBy { it.qtyCarton }
            ProductSortCol.OMSET -> compareBy { it.omset }
            ProductSortCol.SHARE -> compareBy { it.sharePct }
            ProductSortCol.AVG_5W -> compareBy { it.avg5wOmset }
            ProductSortCol.AVG_13W -> compareBy { it.avg13wOmset }
            ProductSortCol.AVG_LM -> compareBy { it.avgLmOmset }
            ProductSortCol.LINES -> compareBy { it.lineCount }
        }
        if (sortDesc) computed.productTable.sortedWith(comparator.reversed())
        else computed.productTable.sortedWith(comparator)
    }

    val paging = rememberAutoInfiniteScroll(
        listState = listState,
        totalCount = sortedProducts.size,
        resetKey = Triple(sortedProducts.size, sortCol, sortDesc),
        initialPageSize = 40,
        pageSize = 40
    )

    val visibleProducts = remember(sortedProducts, paging.visibleCount) {
        sortedProducts.take(paging.visibleCount)
    }

    fun toggleSort(col: ProductSortCol) {
        if (sortCol == col) {
            sortDesc = !sortDesc
        } else {
            sortCol = col
            sortDesc = col != ProductSortCol.PRODUCT && col != ProductSortCol.SUBBRAND
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("product_screen_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "product_local_filter") {
            ScreenLocalFilterStrip(
                scope = FilterScope.PRODUK,
                globalFilter = uiState.filterState,
                localFilter = localFilter,
                onOpenDimension = onOpenLocalDimension,
                onResetLocal = onResetLocalFilter,
                onRemoveLocalDimension = onRemoveLocalDimension,
                onPromoteToGlobal = onPromoteLocalToGlobal,
                onOpenGlobalFilter = onOpenGlobalFilter
            )
        }

        item(key = "product_kpis") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiKpiCard(
                        label = "SKU Aktif",
                        value = M245Formatters.fmtInt(computed.activeSkuCount),
                        subtitle = "Produk bertransaksi",
                        accent = KpiAccent.PURPLE,
                        modifier = Modifier.weight(1f)
                    )
                    BiKpiCard(
                        label = "Total Omset",
                        value = M245Formatters.compactRp(kpi.omset),
                        subtitle = "Nilai bersih SKU",
                        accent = KpiAccent.BRAND,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiKpiCard(
                        label = "Qty Karton",
                        value = M245Formatters.fmtKtn(kpi.qtyCarton),
                        subtitle = "Konversi kemasan CAR/n",
                        accent = KpiAccent.POSITIVE,
                        modifier = Modifier.weight(1f)
                    )
                    BiKpiCard(
                        label = "Subbrand Aktif",
                        value = M245Formatters.fmtInt(computed.activeSubbrandCount),
                        subtitle = "Lini subbrand terjual",
                        accent = KpiAccent.INFO,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "product_benchmark") {
            AggregateBenchmarkCard(
                title = "Agregat Produk / SKU (5W · 13W · LM)",
                benchmark = computed.productBenchmark
            )
        }

        item(key = "product_table_header") {
            BiSectionCard(
                title = "Kontribusi Produk / SKU (${sortedProducts.size})",
                subtitle = "Ketuk kolom untuk urutkan · Ketuk produk untuk rincian transaksi",
                headerAction = {
                    OutlinedButton(
                        onClick = onExportCsv,
                        modifier = Modifier.testTag("export_product_csv_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("CSV")
                    }
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(horizScroll)
                        .background(bi.tableHeaderBg, RoundedCornerShape(8.dp))
                        .padding(vertical = 8.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SortableHeaderCell("PRODUK / PCODE", 195.dp, TextAlign.Start, sortCol == ProductSortCol.PRODUCT, sortDesc) {
                        toggleSort(ProductSortCol.PRODUCT)
                    }
                    SortableHeaderCell("SUBBRAND", 115.dp, TextAlign.Start, sortCol == ProductSortCol.SUBBRAND, sortDesc) {
                        toggleSort(ProductSortCol.SUBBRAND)
                    }
                    SortableHeaderCell("KARTON", 90.dp, TextAlign.End, sortCol == ProductSortCol.CARTON, sortDesc) {
                        toggleSort(ProductSortCol.CARTON)
                    }
                    SortableHeaderCell("OMSET", 105.dp, TextAlign.End, sortCol == ProductSortCol.OMSET, sortDesc) {
                        toggleSort(ProductSortCol.OMSET)
                    }
                    SortableHeaderCell("SHARE %", 80.dp, TextAlign.End, sortCol == ProductSortCol.SHARE, sortDesc) {
                        toggleSort(ProductSortCol.SHARE)
                    }
                    SortableHeaderCell("5W/MGG", 92.dp, TextAlign.End, sortCol == ProductSortCol.AVG_5W, sortDesc) {
                        toggleSort(ProductSortCol.AVG_5W)
                    }
                    SortableHeaderCell("13W/MGG", 92.dp, TextAlign.End, sortCol == ProductSortCol.AVG_13W, sortDesc) {
                        toggleSort(ProductSortCol.AVG_13W)
                    }
                    SortableHeaderCell("LM/MGG", 92.dp, TextAlign.End, sortCol == ProductSortCol.AVG_LM, sortDesc) {
                        toggleSort(ProductSortCol.AVG_LM)
                    }
                    SortableHeaderCell("BARIS", 70.dp, TextAlign.End, sortCol == ProductSortCol.LINES, sortDesc) {
                        toggleSort(ProductSortCol.LINES)
                    }
                }
            }
        }

        itemsIndexed(visibleProducts, key = { idx, p -> "${p.pcode}_${p.product}_$idx" }) { index, row ->
            Surface(
                color = if (index % 2 == 1) bi.tableAltRowBg else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.5.dp, bi.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenEntityDetail(FilterDimension.PRODUK, row.product) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(horizScroll)
                        .padding(horizontal = 8.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .width(195.dp)
                            .padding(end = 6.dp)
                    ) {
                        Text(
                            text = row.product,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                if (row.pcode.isNotBlank()) append("${row.pcode} · ")
                                append(row.kemasan.ifBlank { row.divisi.ifBlank { "—" } })
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = row.subbrand.ifBlank { "—" },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .width(115.dp)
                            .padding(horizontal = 4.dp)
                    )
                    MonoTableCell(M245Formatters.fmtDec1(row.qtyCarton), 90.dp)
                    MonoTableCell(M245Formatters.compactRp(row.omset, false), 105.dp, bold = true)
                    MonoTableCell(M245Formatters.pct(row.sharePct), 80.dp)
                    MonoTableCell(if (row.avg5wOmset > 0.0) M245Formatters.compactRp(row.avg5wOmset, false) else "—", 92.dp)
                    MonoTableCell(if (row.avg13wOmset > 0.0) M245Formatters.compactRp(row.avg13wOmset, false) else "—", 92.dp)
                    MonoTableCell(if (row.avgLmOmset > 0.0) M245Formatters.compactRp(row.avgLmOmset, false) else "—", 92.dp)
                    MonoTableCell(M245Formatters.fmtInt(row.lineCount), 70.dp)
                }
            }
        }

        item(key = "product_load_more") {
            LazyLoadMoreFooter(
                loadedCount = visibleProducts.size,
                totalCount = sortedProducts.size,
                isLoadingMore = paging.isLoadingMore,
                itemLabel = "SKU"
            )
        }
    }
}
