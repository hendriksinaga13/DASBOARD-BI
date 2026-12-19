package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AggregateBenchmarkSummary
import com.example.domain.AppTab
import com.example.domain.BusinessInsightItem
import com.example.domain.ComparisonSummary
import com.example.domain.DailySnapshot
import com.example.domain.DashboardUiState
import com.example.domain.FilterDimension
import com.example.domain.FilterScope
import com.example.domain.HomeCommandCenterEngine
import com.example.domain.KpiSummary
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.PvmAnalysis
import com.example.domain.PvmDim
import com.example.domain.RegionSummaryRow
import com.example.domain.SalesmanChartType
import com.example.domain.TrendAnalytics
import com.example.domain.TrendMetric
import com.example.domain.TrendMode
import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.domain.settings.NplRuleEvaluation
import com.example.ui.components.BiKpiCard
import com.example.ui.components.BiSectionCard
import com.example.ui.components.ChannelDonutChart
import com.example.ui.components.CollapsibleHomeSectionCard
import com.example.ui.components.DeltaPill
import com.example.ui.components.EmptyDashboardState
import com.example.ui.components.HomeInsightSummaryCard
import com.example.ui.components.HomeUnifiedCommandCard
import com.example.ui.components.KpiAccent
import com.example.ui.components.NplMonthlyTrendCard
import com.example.ui.components.RankedHorizontalBarList
import com.example.ui.components.SalesmanProductivityChart
import com.example.ui.components.SegmentedSelector
import com.example.ui.components.TrendAreaLineChart
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

@Composable
fun OverviewScreen(
    uiState: DashboardUiState,
    executiveSummary: ExecutiveDashboardSummary = ExecutiveDashboardSummary(),
    nplEvaluations: List<NplRuleEvaluation>,
    onOpenNplSettings: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onLoadDemoData: () -> Unit,
    onPvmDimChange: (PvmDim) -> Unit,
    onTrendMetricChange: (TrendMetric) -> Unit,
    onTrendModeChange: (TrendMode) -> Unit,
    onSalesmanChartTypeChange: (SalesmanChartType) -> Unit,
    onOpenEntityDetail: (FilterDimension, String) -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onOpenLocalDimension: (FilterDimension) -> Unit,
    onResetLocalFilter: () -> Unit,
    onRemoveLocalDimension: (FilterDimension) -> Unit = {},
    onPromoteLocalToGlobal: () -> Unit = {},
    onOpenGlobalFilter: () -> Unit = {},
    onInsightClick: (BusinessInsightItem) -> Unit = {},
    onOpenAllInsights: () -> Unit = {},
    onJumpOutletDrop: () -> Unit = {},
    onJumpOutletNotYet: () -> Unit = {},
    onJumpSalesmanCritical: () -> Unit = {},
    onJumpProductFalling: () -> Unit = {},
    onJumpProductHighReturn: () -> Unit = {},
    onShareHomeWhatsApp: () -> Unit = {},
    onOpenMorningBriefing: () -> Unit = {},
    onOpenEveningRecap: () -> Unit = {},
    onOpenTargetSettings: () -> Unit = {},
    onExportCsv: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val computed = uiState.computed
    val bi = LocalBiColors.current

    val commandSnapshot = remember(computed, executiveSummary, uiState.insightSummary, uiState.workingDaysHk) {
        HomeCommandCenterEngine.buildSnapshot(
            computed = computed,
            executiveSummary = executiveSummary,
            insightSummary = uiState.insightSummary,
            workingDaysHk = uiState.workingDaysHk
        )
    }

    var isSnapshotInsightExpanded by remember { mutableStateOf(false) }
    var isPvmComparisonExpanded by remember { mutableStateOf(false) }
    var isTrendsExpanded by remember { mutableStateOf(false) }
    var isCompositionExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("overview_screen_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (computed.totalRowCount == 0 && uiState.files.isEmpty()) {
            item(key = "empty_state") {
                EmptyDashboardState(
                    onOpenFilePicker = onOpenFilePicker,
                    onLoadDemoData = onLoadDemoData
                )
            }
            return@LazyColumn
        }

        computed.activePeriodWarnings?.let { (periodCount, periodLabel) ->
            item(key = "period_warning") {
                Surface(
                    color = bi.warningContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.9.dp, bi.warning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "Peringatan periode",
                            tint = bi.warning
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Data < 3 Periode ($periodCount periode: $periodLabel)",
                                style = MaterialTheme.typography.titleSmall,
                                color = bi.warning
                            )
                            Text(
                                text = "Muat minimal 3 periode LBP agar rata-rata 5W / 13W / Bulan Lalu terhitung utuh.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 1. Unified 5-Second Command Center Card (Metrics + 6 Critical Shortcuts + 5W/13W/LM + 4 1-Tap Actions)
        item(key = "overview_unified_command_card") {
            HomeUnifiedCommandCard(
                title = "Ringkasan Operasional Hari Ini",
                snapshot = commandSnapshot,
                benchmark = computed.overviewBenchmark,
                onJumpOutletDrop = onJumpOutletDrop,
                onJumpOutletNotYet = onJumpOutletNotYet,
                onJumpSalesmanCritical = onJumpSalesmanCritical,
                onJumpProductFalling = onJumpProductFalling,
                onJumpProductHighReturn = onJumpProductHighReturn,
                onJumpInsights = onOpenAllInsights,
                onShareWhatsApp = onShareHomeWhatsApp,
                onOpenMorningBriefing = onOpenMorningBriefing,
                onOpenEveningRecap = onOpenEveningRecap,
                onOpenTargetSettings = onOpenTargetSettings,
                onExportCsv = onExportCsv
            )
        }

        // 2. Collapsible Section: Snapshot Harian, KPI Rinci & Insight Bisnis
        item(key = "overview_section_snapshot") {
            val snapDate = computed.dailySnapshot?.let { M245Formatters.fmtDateId(it.refDate) }
            val subtitle = buildString {
                if (!snapDate.isNullOrBlank()) append("Update $snapDate · ")
                append("Faktur ${M245Formatters.fmtInt(computed.kpi.invoices)} · IPT ${M245Formatters.fmtDec1(computed.kpi.avgIpt)}")
            }
            CollapsibleHomeSectionCard(
                icon = Icons.Default.Bolt,
                title = "Snapshot Harian, KPI & Insight",
                subtitle = subtitle,
                badgeText = if (uiState.insightSummary.totalCount > 0) "${uiState.insightSummary.totalCount}" else null,
                expanded = isSnapshotInsightExpanded,
                onToggle = { isSnapshotInsightExpanded = !isSnapshotInsightExpanded },
                testTag = "overview_section_snapshot_insight"
            ) {
                if (uiState.insightSummary.totalCount > 0) {
                    HomeInsightSummaryCard(
                        insights = uiState.insights,
                        summary = uiState.insightSummary,
                        onInsightClick = onInsightClick,
                        onOpenAllInsights = onOpenAllInsights
                    )
                }
                computed.dailySnapshot?.let { snap ->
                    DailySnapshotCard(snap = snap)
                }
                OverviewKpiGrid(kpi = computed.kpi)
            }
        }

        // 3. Collapsible Section: Analisis PVM & Perbandingan Periode
        if (computed.pvm != null || computed.comparison != null) {
            item(key = "overview_section_pvm_comp") {
                val subtitle = computed.pvm?.let { pvm ->
                    val prefix = if (pvm.totalChange >= 0.0) "+" else ""
                    "Selisih Omset $prefix${M245Formatters.compactRp(pvm.totalChange, false)} · Price/Volume/Mix"
                } ?: "Perbandingan performa antar periode aktif"
                CollapsibleHomeSectionCard(
                    icon = Icons.Default.CompareArrows,
                    title = "Analisis PVM & Perbandingan Periode",
                    subtitle = subtitle,
                    expanded = isPvmComparisonExpanded,
                    onToggle = { isPvmComparisonExpanded = !isPvmComparisonExpanded },
                    testTag = "overview_section_pvm_comparison"
                ) {
                    computed.pvm?.let { pvm ->
                        PvmAnalysisCard(
                            pvm = pvm,
                            selectedDim = uiState.pvmDim,
                            onDimChange = onPvmDimChange,
                            onMoverClick = { moverName ->
                                val dim = when (pvm.dim) {
                                    PvmDim.DIVISI -> FilterDimension.DIVISI
                                    PvmDim.SUBBRAND -> FilterDimension.SUBBRAND
                                    PvmDim.PRODUCT -> FilterDimension.PRODUK
                                }
                                onOpenEntityDetail(dim, moverName)
                            }
                        )
                    }
                    computed.comparison?.let { comp ->
                        ComparisonCard(
                            comp = comp,
                            benchmark = computed.overviewBenchmark,
                            onNavigateSalesman = { onNavigateTab(AppTab.SALESMAN) }
                        )
                    }
                }
            }
        }

        // 4. Collapsible Section: Grafik Tren Omset & NPL Bulanan
        item(key = "overview_section_trends") {
            val periodCount = computed.trend.points.size
            CollapsibleHomeSectionCard(
                icon = Icons.Default.ShowChart,
                title = "Grafik Tren Omset & NPL Bulanan",
                subtitle = "$periodCount titik periode · ${nplEvaluations.size} evaluasi NPL aktif",
                expanded = isTrendsExpanded,
                onToggle = { isTrendsExpanded = !isTrendsExpanded },
                testTag = "overview_section_trends_npl"
            ) {
                TrendSectionCard(
                    trend = computed.trend,
                    trendMetric = uiState.trendMetric,
                    trendMode = uiState.trendMode,
                    onTrendMetricChange = onTrendMetricChange,
                    onTrendModeChange = onTrendModeChange
                )
                NplMonthlyTrendCard(
                    evaluations = nplEvaluations,
                    onOpenNplSettings = onOpenNplSettings,
                    testTagPrefix = "overview_npl_trend",
                    showEmptyPrompt = true
                )
            }
        }

        // 5. Collapsible Section: Komposisi Channel, Top Salesman, SKU & Wilayah
        item(key = "overview_section_composition") {
            val topSalesman = computed.topSalesmen.firstOrNull()?.label.orEmpty()
            val topChannel = computed.channels.firstOrNull()?.label.orEmpty()
            val subtitle = buildString {
                if (topChannel.isNotBlank()) append("Channel #1: $topChannel")
                if (topSalesman.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append("Sales #1: $topSalesman")
                }
                if (isEmpty()) append("Distribusi channel, top salesman, SKU & wilayah")
            }
            CollapsibleHomeSectionCard(
                icon = Icons.Default.PieChart,
                title = "Channel, Top Salesman, SKU & Wilayah",
                subtitle = subtitle,
                expanded = isCompositionExpanded,
                onToggle = { isCompositionExpanded = !isCompositionExpanded },
                testTag = "overview_section_composition"
            ) {
                BiSectionCard(
                    title = "Komposisi Channel",
                    subtitle = "Distribusi omset bersih per channel pelanggan"
                ) {
                    ChannelDonutChart(
                        slices = computed.channels,
                        onSliceClick = { channel ->
                            onOpenEntityDetail(FilterDimension.CHANNEL, channel)
                        }
                    )
                }

                BiSectionCard(
                    title = "Top 8 Salesman",
                    subtitle = "Klik nama salesman untuk melihat detail transaksi sepanjang masa",
                    headerAction = {
                        TextButton(onClick = { onNavigateTab(AppTab.SALESMAN) }) {
                            Text("Semua")
                        }
                    }
                ) {
                    RankedHorizontalBarList(
                        items = computed.topSalesmen,
                        barColor = MaterialTheme.colorScheme.primary,
                        onItemClick = { item ->
                            onOpenEntityDetail(FilterDimension.SALESMAN, item.key)
                        }
                    )
                }

                BiSectionCard(
                    title = "Top 8 Produk (SKU)",
                    subtitle = "Kontribusi SKU tertinggi berdasarkan omset bersih",
                    headerAction = {
                        TextButton(onClick = { onNavigateTab(AppTab.PRODUK) }) {
                            Text("Semua")
                        }
                    }
                ) {
                    RankedHorizontalBarList(
                        items = computed.topProducts,
                        barColor = bi.purple,
                        onItemClick = { item ->
                            onOpenEntityDetail(FilterDimension.PRODUK, item.key)
                        }
                    )
                }

                RegionSummaryCard(
                    regions = computed.regions,
                    onRegionClick = { kab ->
                        onOpenEntityDetail(FilterDimension.KABUPATEN, kab)
                    }
                )

                BiSectionCard(
                    title = "Analisis Produktivitas Salesman",
                    subtitle = "Perbandingan EC, Omset, OA, IPT, dan Karton",
                    headerAction = {
                        SegmentedSelector(
                            options = SalesmanChartType.entries,
                            selected = uiState.salesmanChartType,
                            labelOf = { it.label },
                            onSelect = onSalesmanChartTypeChange
                        )
                    }
                ) {
                    SalesmanProductivityChart(
                        points = computed.salesmanScatter,
                        chartType = uiState.salesmanChartType,
                        onSelectSalesman = { name ->
                            onOpenEntityDetail(FilterDimension.SALESMAN, name)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DailySnapshotCard(snap: DailySnapshot) {
    val bi = LocalBiColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_snapshot_card"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Snapshot Harian · ${M245Formatters.fmtDateId(snap.refDate)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${snap.hkDays} Hari Kerja aktif dalam filter",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = if (snap.isLiveToday) bi.positiveContainer else MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (snap.isLiveToday) bi.positive else MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (snap.isLiveToday) "LIVE" else "TERAKHIR",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (snap.isLiveToday) bi.positive else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SnapshotMetricBox(
                    label = "Omset Hari Ini",
                    value = M245Formatters.compactRp(snap.omset),
                    sub = "vs H-1",
                    deltaPct = snap.deltaVsYesterdayPct,
                    modifier = Modifier.weight(1f)
                )
                SnapshotMetricBox(
                    label = "Rata-rata / HK",
                    value = M245Formatters.compactRp(snap.avgDailyOmset),
                    sub = "Hari ini vs Avg",
                    deltaPct = snap.deltaVsAvgPct,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStatChip("Faktur", "${snap.invoices} (H-1: ${snap.yesterdayInvoices})", Modifier.weight(1f))
                MiniStatChip("OA", "${snap.oa} (H-1: ${snap.yesterdayOa})", Modifier.weight(1f))
                MiniStatChip("Karton", M245Formatters.fmtKtn(snap.qtyCarton, false), Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStatChip("IPT", M245Formatters.fmtDec1(snap.avgIpt), Modifier.weight(1f))
                MiniStatChip("EC", M245Formatters.fmtDec1(snap.efektifCall), Modifier.weight(1f))
                MiniStatChip("Return", M245Formatters.pct(snap.retRate), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SnapshotMetricBox(
    label: String,
    value: String,
    sub: String,
    deltaPct: Double?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.small
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DeltaPill(deltaPct = deltaPct)
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MiniStatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun OverviewKpiGrid(kpi: KpiSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BiKpiCard(
                label = "Omset Bersih",
                value = M245Formatters.compactRp(kpi.omset),
                subtitle = "${M245Formatters.fmtInt(kpi.lines)} baris transaksi",
                accent = KpiAccent.BRAND,
                modifier = Modifier.weight(1f)
            )
            BiKpiCard(
                label = "Gross Bruto (F)",
                value = M245Formatters.compactRp(kpi.grossF),
                subtitle = "Return: ${M245Formatters.compactRp(kpi.grossR)}",
                accent = KpiAccent.POSITIVE,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BiKpiCard(
                label = "Outlet Aktif (OA)",
                value = M245Formatters.fmtInt(kpi.oa),
                subtitle = if (kpi.masterCount > 0) {
                    "Cov ${M245Formatters.pct(kpi.coveragePct)} dari ${kpi.masterCount} DMP"
                } else {
                    "Avg ${M245Formatters.compactRp(kpi.avgOmsetPerOa)} / OA"
                },
                accent = KpiAccent.INFO,
                modifier = Modifier.weight(1f)
            )
            BiKpiCard(
                label = "Belum Transaksi",
                value = if (kpi.masterCount > 0) M245Formatters.fmtInt(kpi.notYetCount) else "—",
                subtitle = if (kpi.masterCount > 0) "Toko master DMP belum beli" else "Muat file DMP",
                accent = KpiAccent.WARNING,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BiKpiCard(
                label = "Total Faktur",
                value = M245Formatters.fmtInt(kpi.invoices),
                subtitle = "${kpi.hkDays} Hari Kerja aktif",
                accent = KpiAccent.INFO,
                modifier = Modifier.weight(1f)
            )
            BiKpiCard(
                label = "Qty Karton",
                value = M245Formatters.fmtKtn(kpi.qtyCarton),
                subtitle = "Netto (Faktur - Return)",
                accent = KpiAccent.PURPLE,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BiKpiCard(
                label = "Efektif Call (EC)",
                value = M245Formatters.fmtDec1(kpi.efektifCall),
                subtitle = "Rata-rata toko / HK",
                accent = KpiAccent.POSITIVE,
                modifier = Modifier.weight(1f)
            )
            BiKpiCard(
                label = "Item / Trx (IPT)",
                value = M245Formatters.fmtDec1(kpi.avgIpt),
                subtitle = "Rata-rata SKU unik per faktur",
                accent = KpiAccent.PURPLE,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BiKpiCard(
                label = "Median Trx",
                value = M245Formatters.compactRp(kpi.medianTrx),
                subtitle = "StdDev: ${M245Formatters.compactRp(kpi.stdDevTrx)}",
                accent = KpiAccent.INFO,
                modifier = Modifier.weight(1f)
            )
            BiKpiCard(
                label = "Return Rate",
                value = M245Formatters.pct(kpi.retRate),
                subtitle = if (kpi.retRate > 3.0) "Perlu perhatian (>3%)" else "Terkendali",
                accent = if (kpi.retRate > 3.0) KpiAccent.NEGATIVE else KpiAccent.POSITIVE,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PvmAnalysisCard(
    pvm: PvmAnalysis,
    selectedDim: PvmDim,
    onDimChange: (PvmDim) -> Unit,
    onMoverClick: (String) -> Unit
) {
    val bi = LocalBiColors.current
    val curLabel = M245Formatters.formatPeriodNumberLabel(pvm.currentPeriode)
    val prevLabel = M245Formatters.formatPeriodNumberLabel(pvm.prevPeriode)
    BiSectionCard(
        title = "Analisis PVM (Karton)",
        subtitle = "Dekomposisi $curLabel vs $prevLabel · Harga/Ktn, Qty Ktn & Mix",
        headerAction = {
            SegmentedSelector(
                options = PvmDim.entries,
                selected = selectedDim,
                labelOf = { it.label },
                onSelect = onDimChange
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "TOTAL PERUBAHAN OMSET",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${if (pvm.totalChange >= 0) "+" else ""}${M245Formatters.compactRp(pvm.totalChange)}",
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (pvm.totalChange >= 0) bi.positive else bi.negative
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "PERGESERAN KARTON",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${M245Formatters.fmtKtn(pvm.totalQtyPrev, false)} → ${M245Formatters.fmtKtn(pvm.totalQtyCur)}",
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PvmEffectBox("Efek Harga/Ktn", pvm.priceEffect, pvm.pctPrice, Modifier.weight(1f))
            PvmEffectBox("Efek Qty Ktn", pvm.volumeEffect, pvm.pctVolume, Modifier.weight(1f))
            PvmEffectBox("Efek Mix", pvm.mixEffect, pvm.pctMix, Modifier.weight(1f))
        }

        if (pvm.topMovers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Top Penggerak Perubahan (${pvm.dim.label})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            pvm.topMovers.forEach { mover ->
                val isPos = mover.delta >= 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onMoverClick(mover.name) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mover.name,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Ktn: ${M245Formatters.fmtDec1(mover.qtyPrev)} → ${M245Formatters.fmtDec1(mover.qtyCur)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${if (isPos) "+" else ""}${M245Formatters.compactRp(mover.delta)}",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (isPos) bi.positive else bi.negative
                    )
                }
                HorizontalDivider(color = bi.borderSubtle)
            }
        }
    }
}

@Composable
private fun PvmEffectBox(
    title: String,
    effectValue: Double,
    pctShare: Double,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val isPos = effectValue >= 0
    Surface(
        modifier = modifier,
        color = if (isPos) bi.positiveContainer.copy(alpha = 0.55f) else bi.negativeContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "${if (isPos) "+" else ""}${M245Formatters.compactRp(effectValue, false)}",
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (isPos) bi.positive else bi.negative
            )
            Text(
                text = M245Formatters.signedPct(pctShare),
                fontFamily = JetBrainsMono,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ComparisonCard(
    comp: ComparisonSummary,
    benchmark: AggregateBenchmarkSummary,
    onNavigateSalesman: () -> Unit
) {
    val activePeriodTitle = if (benchmark.isDateRangeMode) {
        "Rentang Tanggal (${comp.currentWeeks} mgg)"
    } else if (benchmark.activePeriodLabel != "—") {
        "MTD ${benchmark.activePeriodLabel} (${comp.currentWeeks} mgg)"
    } else {
        "Periode Aktif (${comp.currentWeeks} mgg)"
    }
    val lmSuffix = comp.prevPeriode?.let { " (${M245Formatters.formatPeriodNumberLabel(it)})" }.orEmpty()
    val subtitleText = buildString {
        append("Acuan ${comp.anchorLabel}")
        if (benchmark.scopeFilterSummary.isNotBlank()) {
            append(" · ")
            append(benchmark.scopeFilterSummary)
        }
    }
    val w5Sub = if (benchmark.w5RangeLabel.isNotBlank()) {
        "5 week sebelum periode aktif (${benchmark.w5RangeLabel})"
    } else {
        "5 week sebelum periode aktif"
    }
    val w13Sub = if (benchmark.w13RangeLabel.isNotBlank()) {
        "13 week sebelum periode aktif (${benchmark.w13RangeLabel})"
    } else {
        "13 week sebelum periode aktif"
    }

    BiSectionCard(
        title = "Agregat Perbandingan (5W · 13W · LM)",
        subtitle = subtitleText,
        headerAction = {
            TextButton(onClick = onNavigateSalesman) {
                Text("Rincian Tim")
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ComparisonRowItem(
                label = activePeriodTitle,
                value = M245Formatters.compactRp(comp.currentOmset),
                subValue = "Avg ${M245Formatters.compactRp(comp.currentWeekly)} / mgg",
                deltaPct = null
            )
            ComparisonRowItem(
                label = "Bulan Lalu / LM$lmSuffix",
                value = comp.lastMonth?.let { M245Formatters.compactRp(it) } ?: "—",
                subValue = if (comp.lastMonthWeeks > 0) "${comp.lastMonthWeeks} minggu aktif di LBP" else "Data periode sebelumnya belum tersedia",
                deltaPct = comp.deltaLmPct
            )
            ComparisonRowItem(
                label = if (comp.availableW5Count in 1..4) "Rata-rata 5W (${comp.availableW5Count}/5 mgg)" else "Rata-rata 5 Minggu (5W)",
                value = comp.avg5w?.let { "${M245Formatters.compactRp(it)} /mgg" } ?: "—",
                subValue = w5Sub,
                deltaPct = comp.delta5wPct
            )
            ComparisonRowItem(
                label = if (comp.availableW13Count in 1..12) "Rata-rata 13W (${comp.availableW13Count}/13 mgg)" else "Rata-rata 13 Minggu (13W)",
                value = comp.avg13w?.let { "${M245Formatters.compactRp(it)} /mgg" } ?: "—",
                subValue = w13Sub,
                deltaPct = comp.delta13wPct
            )
        }
    }
}

@Composable
private fun ComparisonRowItem(
    label: String,
    value: String,
    subValue: String,
    deltaPct: Double?
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(9.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, style = MaterialTheme.typography.labelLarge)
                Text(
                    text = subValue,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = value,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                if (deltaPct != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    DeltaPill(deltaPct = deltaPct)
                }
            }
        }
    }
}

@Composable
private fun TrendSectionCard(
    trend: TrendAnalytics,
    trendMetric: TrendMetric,
    trendMode: TrendMode,
    onTrendMetricChange: (TrendMetric) -> Unit,
    onTrendModeChange: (TrendMode) -> Unit
) {
    val bi = LocalBiColors.current
    val isCarton = trendMetric == TrendMetric.CARTON

    BiSectionCard(
        title = if (isCarton) "Tren Qty Karton" else "Tren Omset Penjualan",
        subtitle = "Agregasi ${trendMode.label.lowercase()} beserta proyeksi & deteksi anomali"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SegmentedSelector(
                options = TrendMetric.entries,
                selected = trendMetric,
                labelOf = { it.label },
                onSelect = onTrendMetricChange
            )
            SegmentedSelector(
                options = TrendMode.entries,
                selected = trendMode,
                labelOf = { it.label },
                onSelect = onTrendModeChange
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        TrendAreaLineChart(
            points = trend.points,
            isCarton = isCarton
        )

        if (trend.points.size >= 2) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.small
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val icon = when (trend.direction) {
                                "UP" -> Icons.Default.TrendingUp
                                "DOWN" -> Icons.Default.TrendingDown
                                else -> Icons.Default.TrendingFlat
                            }
                            val tint = when (trend.direction) {
                                "UP" -> bi.positive
                                "DOWN" -> bi.negative
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Arah Tren: ${trend.interpretation}",
                                style = MaterialTheme.typography.titleSmall,
                                color = tint
                            )
                        }
                        if (trend.anomalyCount > 0) {
                            Surface(color = bi.warningContainer, shape = CircleShape) {
                                Text(
                                    text = "${trend.anomalyCount} Anomali",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = bi.warning,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Proyeksi 7 Langkah: ${
                                trend.projection7Steps?.let {
                                    if (isCarton) M245Formatters.fmtKtn(it) else M245Formatters.compactRp(it)
                                } ?: "—"
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMono
                        )
                        Text(
                            text = "Velocity: ${trend.velocityPct?.let { M245Formatters.signedPct(it) } ?: "—"}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMono
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RegionSummaryCard(
    regions: List<RegionSummaryRow>,
    onRegionClick: (String) -> Unit
) {
    val bi = LocalBiColors.current
    BiSectionCard(
        title = "Ringkasan Wilayah (Kabupaten)",
        subtitle = "Kontribusi omset dan cakupan OA per kabupaten"
    ) {
        if (regions.isEmpty()) {
            Text(
                text = "Tidak ada data wilayah.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@BiSectionCard
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bi.tableHeaderBg, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            Text("KABUPATEN", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.4f))
            Text("OA", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.weight(0.5f))
            Text("OMSET", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            Text("%", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.weight(0.6f))
        }

        regions.take(12).forEach { r ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onRegionClick(r.kabupaten) }
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = r.kabupaten,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.4f)
                )
                Text(
                    text = M245Formatters.fmtInt(r.oa),
                    fontFamily = JetBrainsMono,
                    fontSize = 12.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.5f)
                )
                Text(
                    text = M245Formatters.compactRp(r.omset, false),
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = M245Formatters.pct(r.sharePct),
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.6f)
                )
            }
            HorizontalDivider(color = bi.borderSubtle)
        }
    }
}
