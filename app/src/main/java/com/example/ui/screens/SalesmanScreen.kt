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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.domain.SalesmanPerformanceRow
import com.example.ui.components.AggregateBenchmarkCard
import com.example.ui.components.BiKpiCard
import com.example.ui.components.BiSectionCard
import com.example.ui.components.EmptyDashboardState
import com.example.ui.components.KpiAccent
import com.example.ui.components.LazyLoadMoreFooter
import com.example.ui.components.ScreenLocalFilterStrip
import com.example.ui.components.rememberAutoInfiniteScroll
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

private enum class SalesmanSortCol {
    NAME, OMSET, SHARE, AVG_5W, AVG_13W, AVG_LM, CARTON, OA, EC, INVOICE
}

@Composable
fun SalesmanScreen(
    uiState: DashboardUiState,
    onExportCsv: () -> Unit,
    onOpenSalesmanReport: (String?) -> Unit = {},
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
    val kpi = computed.salesmanKpi
    val localFilter = uiState.localFilters[FilterScope.SALESMAN] ?: LocalFilterState()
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

    var sortCol by remember { mutableStateOf(SalesmanSortCol.OMSET) }
    var sortDesc by remember { mutableStateOf(true) }
    val horizScroll = rememberScrollState()

    val sortedRows = remember(computed.salesmanTable, sortCol, sortDesc) {
        val comparator = when (sortCol) {
            SalesmanSortCol.NAME -> compareBy<SalesmanPerformanceRow> { it.salesman }
            SalesmanSortCol.OMSET -> compareBy { it.omset }
            SalesmanSortCol.SHARE -> compareBy { it.sharePct }
            SalesmanSortCol.AVG_5W -> compareBy { it.avg5wOmset }
            SalesmanSortCol.AVG_13W -> compareBy { it.avg13wOmset }
            SalesmanSortCol.AVG_LM -> compareBy { it.avgLmOmset }
            SalesmanSortCol.CARTON -> compareBy { it.qtyCarton }
            SalesmanSortCol.OA -> compareBy { it.oa }
            SalesmanSortCol.EC -> compareBy { it.efektifCall }
            SalesmanSortCol.INVOICE -> compareBy { it.invoices }
        }
        if (sortDesc) computed.salesmanTable.sortedWith(comparator.reversed())
        else computed.salesmanTable.sortedWith(comparator)
    }

    val listState = rememberLazyListState()
    val paging = rememberAutoInfiniteScroll(
        listState = listState,
        totalCount = sortedRows.size,
        resetKey = Triple(sortedRows.size, sortCol, sortDesc),
        initialPageSize = 35,
        pageSize = 35
    )
    val visibleRows = remember(sortedRows, paging.visibleCount) {
        sortedRows.take(paging.visibleCount)
    }

    fun toggleSort(col: SalesmanSortCol) {
        if (sortCol == col) {
            sortDesc = !sortDesc
        } else {
            sortCol = col
            sortDesc = col != SalesmanSortCol.NAME
        }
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiKpiCard(
                        label = "Salesman Aktif",
                        value = M245Formatters.fmtInt(computed.activeSalesmanCount),
                        subtitle = "Memiliki transaksi aktif",
                        accent = KpiAccent.INFO,
                        modifier = Modifier.weight(1f)
                    )
                    BiKpiCard(
                        label = "Total Omset",
                        value = M245Formatters.compactRp(kpi.omset),
                        subtitle = "Kontribusi seluruh tim",
                        accent = KpiAccent.BRAND,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiKpiCard(
                        label = "Qty Karton",
                        value = M245Formatters.fmtKtn(kpi.qtyCarton),
                        subtitle = "Volume karton bersih",
                        accent = KpiAccent.PURPLE,
                        modifier = Modifier.weight(1f)
                    )
                    BiKpiCard(
                        label = "Item / Trx (IPT)",
                        value = M245Formatters.fmtDec1(kpi.avgIpt),
                        subtitle = "EC rata-rata ${M245Formatters.fmtDec1(kpi.efektifCall)} toko/HK",
                        accent = KpiAccent.POSITIVE,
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

        item(key = "salesman_header_card") {
            BiSectionCard(
                title = "Tabel Performa Salesman (${sortedRows.size})",
                subtitle = "Ketuk judul kolom untuk mengurutkan · Ketuk baris untuk detail",
                headerAction = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { onOpenSalesmanReport(null) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("open_salesman_report_button")
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Laporan")
                        }
                        OutlinedButton(
                            onClick = onExportCsv,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("export_salesman_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("CSV")
                        }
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
                    SortableHeaderCell("SALESMAN", 165.dp, TextAlign.Start, sortCol == SalesmanSortCol.NAME, sortDesc) {
                        toggleSort(SalesmanSortCol.NAME)
                    }
                    SortableHeaderCell("OMSET", 104.dp, TextAlign.End, sortCol == SalesmanSortCol.OMSET, sortDesc) {
                        toggleSort(SalesmanSortCol.OMSET)
                    }
                    SortableHeaderCell("SHARE %", 78.dp, TextAlign.End, sortCol == SalesmanSortCol.SHARE, sortDesc) {
                        toggleSort(SalesmanSortCol.SHARE)
                    }
                    SortableHeaderCell("5W/MGG", 92.dp, TextAlign.End, sortCol == SalesmanSortCol.AVG_5W, sortDesc) {
                        toggleSort(SalesmanSortCol.AVG_5W)
                    }
                    SortableHeaderCell("13W/MGG", 92.dp, TextAlign.End, sortCol == SalesmanSortCol.AVG_13W, sortDesc) {
                        toggleSort(SalesmanSortCol.AVG_13W)
                    }
                    SortableHeaderCell("LM/MGG", 92.dp, TextAlign.End, sortCol == SalesmanSortCol.AVG_LM, sortDesc) {
                        toggleSort(SalesmanSortCol.AVG_LM)
                    }
                    SortableHeaderCell("KARTON", 88.dp, TextAlign.End, sortCol == SalesmanSortCol.CARTON, sortDesc) {
                        toggleSort(SalesmanSortCol.CARTON)
                    }
                    SortableHeaderCell("OA", 64.dp, TextAlign.End, sortCol == SalesmanSortCol.OA, sortDesc) {
                        toggleSort(SalesmanSortCol.OA)
                    }
                    SortableHeaderCell("EC", 68.dp, TextAlign.End, sortCol == SalesmanSortCol.EC, sortDesc) {
                        toggleSort(SalesmanSortCol.EC)
                    }
                    SortableHeaderCell("FAKTUR", 76.dp, TextAlign.End, sortCol == SalesmanSortCol.INVOICE, sortDesc) {
                        toggleSort(SalesmanSortCol.INVOICE)
                    }
                }
            }
        }

        itemsIndexed(visibleRows, key = { _, item -> item.salesman }) { index, row ->
            Surface(
                color = if (index % 2 == 1) bi.tableAltRowBg else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.5.dp, bi.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenEntityDetail(FilterDimension.SALESMAN, row.salesman) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(horizScroll)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.width(165.dp)) {
                        Text(
                            text = "${index + 1}. ${row.salesman}",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${M245Formatters.fmtInt(row.lineCount)} baris",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    MonoTableCell(M245Formatters.compactRp(row.omset, false), 104.dp, bold = true)
                    MonoTableCell(M245Formatters.pct(row.sharePct), 78.dp)
                    MonoTableCell(if (row.avg5wOmset > 0.0) M245Formatters.compactRp(row.avg5wOmset, false) else "—", 92.dp)
                    MonoTableCell(if (row.avg13wOmset > 0.0) M245Formatters.compactRp(row.avg13wOmset, false) else "—", 92.dp)
                    MonoTableCell(if (row.avgLmOmset > 0.0) M245Formatters.compactRp(row.avgLmOmset, false) else "—", 92.dp)
                    MonoTableCell(M245Formatters.fmtDec1(row.qtyCarton), 88.dp)
                    MonoTableCell(M245Formatters.fmtInt(row.oa), 64.dp)
                    MonoTableCell(M245Formatters.fmtDec1(row.efektifCall), 68.dp)
                    MonoTableCell(M245Formatters.fmtInt(row.invoices), 76.dp)
                }
            }
        }

        item(key = "salesman_load_more") {
            LazyLoadMoreFooter(
                loadedCount = visibleRows.size,
                totalCount = sortedRows.size,
                isLoadingMore = paging.isLoadingMore,
                itemLabel = "salesman"
            )
        }
    }
}

@Composable
internal fun SortableHeaderCell(
    label: String,
    width: Dp,
    align: TextAlign,
    active: Boolean,
    desc: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .width(width)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (align == TextAlign.Start) Arrangement.Start else Arrangement.End
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (active) {
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = if (desc) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
internal fun MonoTableCell(
    text: String,
    width: Dp,
    bold: Boolean = false
) {
    Text(
        text = text,
        fontFamily = JetBrainsMono,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontSize = 12.sp,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}
