package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.RocketLaunch
import com.example.domain.BusinessInsightItem
import com.example.domain.DashboardUiState
import com.example.domain.ExecutiveFilterType
import com.example.domain.FilterDimension
import com.example.domain.FilterScope
import com.example.domain.HomeCommandCenterEngine
import com.example.domain.LocalFilterState
import com.example.domain.EveningRecapSummary
import com.example.domain.M245Formatters
import com.example.domain.MorningBriefingSummary
import com.example.domain.settings.AchievementBand
import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.domain.settings.ExecutiveSalesmanScorecard
import com.example.domain.settings.ProductivityMetricEval
import com.example.domain.settings.SettingModule
import com.example.domain.settings.TargetRuleEvaluation
import com.example.ui.components.AggregateBenchmarkCard
import com.example.ui.components.BiKpiCard
import com.example.ui.components.BiSectionCard
import com.example.ui.components.CollapsibleHomeSectionCard
import com.example.ui.components.EmptyDashboardState
import com.example.ui.components.ExecutiveCategoryFilterBar
import com.example.ui.components.ExecutiveDynamicKpiCard
import com.example.ui.components.ExecutiveFocusProductCard
import com.example.ui.components.ExecutiveIncentiveCard
import com.example.ui.components.ExecutiveMustHaveCard
import com.example.ui.components.ExecutiveNplCard
import com.example.ui.components.ExecutiveProgramCard
import com.example.ui.components.HomeInsightSummaryCard
import com.example.ui.components.HomeUnifiedCommandCard
import com.example.ui.components.KpiAccent
import com.example.ui.components.MorningBriefingExecutiveCard
import com.example.ui.components.NplMonthlyTrendCard
import com.example.ui.components.formatCompactMetric
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import kotlin.math.roundToInt

@Composable
fun ExecutiveDashboardScreen(
    uiState: DashboardUiState,
    summary: ExecutiveDashboardSummary,
    onFilterTypeChange: (ExecutiveFilterType) -> Unit,
    onOpenSettingModule: (SettingModule) -> Unit,
    onExportExecutiveCsv: () -> Unit,
    onOpenSalesmanDetail: (FilterDimension, String) -> Unit,
    onOpenOutletDetail: (String) -> Unit,
    onOpenLocalDimension: (FilterDimension) -> Unit,
    onResetLocalFilter: () -> Unit,
    onRemoveLocalDimension: (FilterDimension) -> Unit = {},
    onPromoteLocalToGlobal: () -> Unit = {},
    onOpenGlobalFilter: () -> Unit = {},
    onOpenFilePicker: () -> Unit,
    onLoadDemoData: () -> Unit,
    onInsightClick: (BusinessInsightItem) -> Unit = {},
    onOpenAllInsights: () -> Unit = {},
    morningBriefingSummary: MorningBriefingSummary = MorningBriefingSummary(),
    eveningRecapSummary: EveningRecapSummary = EveningRecapSummary(),
    onOpenMorningBriefing: () -> Unit = {},
    onOpenEveningRecap: () -> Unit = {},
    onJumpOutletDrop: () -> Unit = {},
    onJumpOutletNotYet: () -> Unit = {},
    onJumpSalesmanCritical: () -> Unit = {},
    onJumpProductFalling: () -> Unit = {},
    onJumpProductHighReturn: () -> Unit = {},
    onShareExecutiveWhatsApp: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val computed = uiState.computed
    val filterType = uiState.executiveFilterType
    val showTarget = filterType == ExecutiveFilterType.ALL || filterType == ExecutiveFilterType.TARGET
    val showInsentif = filterType == ExecutiveFilterType.ALL || filterType == ExecutiveFilterType.INSENTIF
    val showNpl = filterType == ExecutiveFilterType.ALL || filterType == ExecutiveFilterType.NPL
    val showMustHave = filterType == ExecutiveFilterType.ALL || filterType == ExecutiveFilterType.MUST_HAVE
    val showFokus = filterType == ExecutiveFilterType.ALL || filterType == ExecutiveFilterType.FOKUS
    val showProgram = filterType == ExecutiveFilterType.ALL || filterType == ExecutiveFilterType.PROGRAM
    val showDynamicKpi = filterType == ExecutiveFilterType.ALL || filterType == ExecutiveFilterType.DYNAMIC_KPI

    val commandSnapshot = remember(computed, summary, uiState.insightSummary, uiState.workingDaysHk) {
        HomeCommandCenterEngine.buildSnapshot(
            computed = computed,
            executiveSummary = summary,
            insightSummary = uiState.insightSummary,
            workingDaysHk = uiState.workingDaysHk
        )
    }
    val effectiveBenchmark = if (summary.benchmark.avg5wOmset != null) summary.benchmark else computed.overviewBenchmark

    var isBriefingInsightExpanded by remember { mutableStateOf(false) }
    var isCommercialExpanded by remember { mutableStateOf(false) }
    var isScorecardExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("executive_dashboard_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (computed.totalRowCount == 0 && uiState.files.isEmpty()) {
            item(key = "exec_empty_data") {
                EmptyDashboardState(
                    onOpenFilePicker = onOpenFilePicker,
                    onLoadDemoData = onLoadDemoData
                )
            }
            return@LazyColumn
        }

        // 1. Unified 5-Second Command Center Card (Metrics + 6 Critical Shortcuts + 5W/13W/LM + 4 1-Tap Actions)
        item(key = "exec_unified_command_card") {
            HomeUnifiedCommandCard(
                title = "Ringkasan Eksekutif Hari Ini",
                snapshot = commandSnapshot,
                benchmark = effectiveBenchmark,
                onJumpOutletDrop = onJumpOutletDrop,
                onJumpOutletNotYet = onJumpOutletNotYet,
                onJumpSalesmanCritical = onJumpSalesmanCritical,
                onJumpProductFalling = onJumpProductFalling,
                onJumpProductHighReturn = onJumpProductHighReturn,
                onJumpInsights = onOpenAllInsights,
                onShareWhatsApp = onShareExecutiveWhatsApp,
                onOpenMorningBriefing = onOpenMorningBriefing,
                onOpenEveningRecap = onOpenEveningRecap,
                onOpenTargetSettings = { onOpenSettingModule(SettingModule.TARGET) },
                onExportCsv = onExportExecutiveCsv
            )
        }

        // 2. Collapsible Section: Briefing Pagi, Rekap Sore & Insight Utama
        val hasBriefingOrInsights = morningBriefingSummary.totalSalesmen > 0 ||
            eveningRecapSummary.fieldHighlight.hasAnyLoggedFieldData ||
            uiState.insightSummary.totalCount > 0
        if (hasBriefingOrInsights) {
            item(key = "exec_collapsible_briefing_insight") {
                val insightSubtitle = when {
                    uiState.insightSummary.criticalCount > 0 -> "${uiState.insightSummary.criticalCount} insight kritis · ${uiState.insightSummary.totalCount} total temuan"
                    uiState.insightSummary.totalCount > 0 -> "${uiState.insightSummary.totalCount} insight & briefing harian siap dilihat"
                    else -> "Briefing pagi & rekap aktivitas lapangan hari ini"
                }
                CollapsibleHomeSectionCard(
                    icon = Icons.Default.Lightbulb,
                    title = "Briefing Harian & Insight Utama",
                    subtitle = insightSubtitle,
                    badgeText = if (uiState.insightSummary.totalCount > 0) "${uiState.insightSummary.totalCount}" else null,
                    expanded = isBriefingInsightExpanded,
                    onToggle = { isBriefingInsightExpanded = !isBriefingInsightExpanded },
                    testTag = "exec_section_briefing_insight"
                ) {
                    if (morningBriefingSummary.totalSalesmen > 0 || eveningRecapSummary.fieldHighlight.hasAnyLoggedFieldData) {
                        MorningBriefingExecutiveCard(
                            briefingSummary = morningBriefingSummary,
                            eveningSummary = eveningRecapSummary,
                            onOpenMorningBriefing = onOpenMorningBriefing,
                            onOpenEveningRecap = onOpenEveningRecap
                        )
                    }
                    if (uiState.insightSummary.totalCount > 0) {
                        HomeInsightSummaryCard(
                            insights = uiState.insights,
                            summary = uiState.insightSummary,
                            onInsightClick = onInsightClick,
                            onOpenAllInsights = onOpenAllInsights
                        )
                    }
                }
            }
        }

        // 3. Collapsible Section: Evaluasi Target & Program Komersial
        item(key = "exec_collapsible_commercial") {
            val commercialSubtitle = if (summary.totalCommercialActiveCount == 0) {
                "Belum ada aturan target · ketuk untuk atur Target & Program"
            } else {
                buildString {
                    if (summary.totalTargetOmset > 0.0) {
                        append("Ach ${M245Formatters.pct(commandSnapshot.achPct)} · ")
                    }
                    append("${summary.totalCommercialActiveCount} aturan aktif")
                    if (summary.totalEstimatedIncentiveRp > 0.0) {
                        append(" · Insentif ${M245Formatters.compactRp(summary.totalEstimatedIncentiveRp, false)}")
                    }
                }
            }
            CollapsibleHomeSectionCard(
                icon = Icons.Default.TrackChanges,
                title = "Evaluasi Target & Program Komersial",
                subtitle = commercialSubtitle,
                badgeText = if (summary.totalCommercialActiveCount > 0) "${summary.totalCommercialActiveCount}" else null,
                expanded = isCommercialExpanded,
                onToggle = { isCommercialExpanded = !isCommercialExpanded },
                testTag = "exec_section_commercial"
            ) {
                if (summary.totalCommercialActiveCount == 0) {
                    ExecutiveNoTargetsCard(onOpenTargetSettings = { onOpenSettingModule(SettingModule.TARGET) })
                } else {
                    ExecutiveCategoryFilterBar(
                        selected = filterType,
                        summary = summary,
                        onSelect = onFilterTypeChange
                    )

                    if (summary.activeIncentiveEvals.isNotEmpty() || summary.activeProgramEvals.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BiKpiCard(
                                label = "Estimasi Insentif Tim",
                                value = M245Formatters.compactRp(summary.totalEstimatedIncentiveRp),
                                subtitle = "${summary.activeIncentiveEvals.size} skema aktif",
                                accent = KpiAccent.POSITIVE,
                                modifier = Modifier.weight(1f)
                            )
                            BiKpiCard(
                                label = "Estimasi Klaim Program",
                                value = M245Formatters.compactRp(summary.totalProgramEstimatedClaimRp),
                                subtitle = "${summary.activeProgramEvals.sumOf { it.qualifiedOutletsCount }} outlet lolos",
                                accent = KpiAccent.INFO,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (showTarget && summary.activeOmsetEvals.isNotEmpty()) {
                        SectionMiniHeader(
                            icon = Icons.Default.TrendingUp,
                            title = "Target Omset (${summary.activeOmsetEvals.size})",
                            tint = MaterialTheme.colorScheme.primary,
                            actionLabel = "Atur",
                            onAction = { onOpenSettingModule(SettingModule.TARGET) }
                        )
                        summary.activeOmsetEvals.forEach { ev ->
                            ExecutiveOmsetTargetCard(eval = ev)
                        }
                    }

                    if (showTarget && summary.activeProductivityEvals.isNotEmpty()) {
                        SectionMiniHeader(
                            icon = Icons.Default.Speed,
                            title = "Target Productivity (${summary.activeProductivityEvals.size})",
                            tint = LocalBiColors.current.purple,
                            actionLabel = "Atur",
                            onAction = { onOpenSettingModule(SettingModule.TARGET) }
                        )
                        summary.activeProductivityEvals.forEach { ev ->
                            ExecutiveProductivityTargetCard(eval = ev)
                        }
                    }

                    if (showInsentif && summary.activeIncentiveEvals.isNotEmpty()) {
                        SectionMiniHeader(
                            icon = Icons.Default.Payments,
                            title = "Insentif Setting (${summary.activeIncentiveEvals.size})",
                            tint = LocalBiColors.current.positive,
                            actionLabel = "Atur",
                            onAction = { onOpenSettingModule(SettingModule.INSENTIF) }
                        )
                        summary.activeIncentiveEvals.forEach { ev ->
                            ExecutiveIncentiveCard(
                                eval = ev,
                                onSelectSalesman = { name -> onOpenSalesmanDetail(FilterDimension.SALESMAN, name) }
                            )
                        }
                    }

                    if (showNpl && summary.activeNplEvals.isNotEmpty()) {
                        SectionMiniHeader(
                            icon = Icons.Default.RocketLaunch,
                            title = "New Produk Launching / NPL (${summary.activeNplEvals.size})",
                            tint = LocalBiColors.current.purple,
                            actionLabel = "Atur",
                            onAction = { onOpenSettingModule(SettingModule.NPL) }
                        )
                        NplMonthlyTrendCard(
                            evaluations = summary.activeNplEvals,
                            onOpenNplSettings = { onOpenSettingModule(SettingModule.NPL) },
                            testTagPrefix = "exec_npl_trend",
                            showEmptyPrompt = false
                        )
                        summary.activeNplEvals.forEach { ev ->
                            ExecutiveNplCard(
                                eval = ev,
                                onSelectSalesman = { name -> onOpenSalesmanDetail(FilterDimension.SALESMAN, name) }
                            )
                        }
                    } else if (filterType == ExecutiveFilterType.NPL) {
                        NplMonthlyTrendCard(
                            evaluations = emptyList(),
                            onOpenNplSettings = { onOpenSettingModule(SettingModule.NPL) },
                            testTagPrefix = "exec_npl_trend",
                            showEmptyPrompt = true
                        )
                    }

                    if (showMustHave && summary.activeMustHaveEvals.isNotEmpty()) {
                        SectionMiniHeader(
                            icon = Icons.Default.Checklist,
                            title = "Must Have SKU (${summary.activeMustHaveEvals.size})",
                            tint = LocalBiColors.current.info,
                            actionLabel = "Atur",
                            onAction = { onOpenSettingModule(SettingModule.MUST_HAVE) }
                        )
                        summary.activeMustHaveEvals.forEach { ev ->
                            ExecutiveMustHaveCard(
                                eval = ev,
                                onSelectSalesman = { name -> onOpenSalesmanDetail(FilterDimension.SALESMAN, name) },
                                onSelectOutlet = onOpenOutletDetail
                            )
                        }
                    } else if (filterType == ExecutiveFilterType.MUST_HAVE) {
                        BiSectionCard(
                            title = "Must Have SKU",
                            subtitle = "Belum ada aturan Must Have SKU aktif",
                            headerAction = {
                                TextButton(onClick = { onOpenSettingModule(SettingModule.MUST_HAVE) }) {
                                    Text("Atur Must Have")
                                }
                            }
                        ) {
                            Text(
                                text = "Tambahkan aturan Must Have SKU di Pengaturan untuk memantau kepatuhan outlet, Merge PCode, dan daftar gap outlet maupun salesman secara otomatis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (showFokus && summary.activeFocusEvals.isNotEmpty()) {
                        SectionMiniHeader(
                            icon = Icons.Default.CenterFocusStrong,
                            title = "Produk Fokus (${summary.activeFocusEvals.size})",
                            tint = LocalBiColors.current.warning,
                            actionLabel = "Atur",
                            onAction = { onOpenSettingModule(SettingModule.PRODUK_FOKUS) }
                        )
                        summary.activeFocusEvals.forEach { ev ->
                            ExecutiveFocusProductCard(eval = ev)
                        }
                    }

                    if (showProgram && summary.activeProgramEvals.isNotEmpty()) {
                        SectionMiniHeader(
                            icon = Icons.Default.Campaign,
                            title = "Program Berjalan (${summary.activeProgramEvals.size})",
                            tint = LocalBiColors.current.info,
                            actionLabel = "Atur",
                            onAction = { onOpenSettingModule(SettingModule.PROGRAM_BERJALAN) }
                        )
                        summary.activeProgramEvals.forEach { ev ->
                            ExecutiveProgramCard(
                                eval = ev,
                                onSelectOutlet = onOpenOutletDetail
                            )
                        }
                    }

                    if (showDynamicKpi && summary.activeDynamicKpiEvals.isNotEmpty()) {
                        val weightInfo = if (summary.totalDynamicKpiWeightPct > 0.0) {
                            " · Skor ${M245Formatters.pct(summary.weightedDynamicKpiScorePct)} (${summary.totalDynamicKpiWeightPct.roundToInt()}%)"
                        } else {
                            ""
                        }
                        SectionMiniHeader(
                            icon = Icons.Default.AutoAwesome,
                            title = "KPI Dinamis (${summary.activeDynamicKpiEvals.size})$weightInfo",
                            tint = LocalBiColors.current.purple,
                            actionLabel = "Studio",
                            onAction = { onOpenSettingModule(SettingModule.DYNAMIC_KPI) }
                        )
                        summary.activeDynamicKpiEvals.forEach { ev ->
                            ExecutiveDynamicKpiCard(
                                eval = ev,
                                onOpenTargetSettings = { onOpenSettingModule(SettingModule.TARGET) }
                            )
                        }
                    } else if (filterType == ExecutiveFilterType.DYNAMIC_KPI) {
                        BiSectionCard(
                            title = "Studio KPI Dinamis",
                            subtitle = "Belum ada KPI dinamis aktif yang ditampilkan di Executive",
                            headerAction = {
                                TextButton(onClick = { onOpenSettingModule(SettingModule.DYNAMIC_KPI) }) {
                                    Text("Buka Studio")
                                }
                            }
                        ) {
                            Text(
                                text = "Rancang KPI custom (Repeat Order 3x, Min Omset Toko, Multi-SKU Combo, dll.) langsung dari Studio KPI Dinamis tanpa ubah kode.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 4. Collapsible Section: Scorecard Salesman
        if (summary.salesmanScorecards.isNotEmpty()) {
            item(key = "exec_collapsible_scorecard") {
                val topName = summary.salesmanScorecards.firstOrNull()?.salesman.orEmpty()
                CollapsibleHomeSectionCard(
                    icon = Icons.Default.Person,
                    title = "Scorecard Pencapaian Salesman",
                    subtitle = if (topName.isNotBlank()) "Peringkat #1: $topName · ketuk untuk lihat semua" else "Evaluasi target per salesman",
                    badgeText = "${summary.salesmanScorecards.size}",
                    expanded = isScorecardExpanded,
                    onToggle = { isScorecardExpanded = !isScorecardExpanded },
                    testTag = "exec_section_scorecard"
                ) {
                    ExecutiveSalesmanScorecardCard(
                        scorecards = summary.salesmanScorecards,
                        onSelectSalesman = { name ->
                            onOpenSalesmanDetail(FilterDimension.SALESMAN, name)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExecutiveHeroCard(
    summary: ExecutiveDashboardSummary,
    onExportCsv: () -> Unit,
    onOpenTargetSettings: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    val statusText = when (summary.overallBand) {
        AchievementBand.ACHIEVED -> "TERCAPAI"
        AchievementBand.ON_TRACK -> "ON TRACK"
        AchievementBand.BEHIND -> "PERLU DORONGAN"
    }

    Card(
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("executive_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            primary,
                            primary.copy(alpha = 0.82f)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DASHBOARD EXECUTIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = onPrimary.copy(alpha = 0.8f),
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "Target & Pencapaian Otomatis",
                            style = MaterialTheme.typography.titleMedium,
                            color = onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onExportCsv,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("executive_export_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Ekspor CSV Executive",
                            tint = onPrimary
                        )
                    }
                    Surface(
                        color = onPrimary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenTargetSettings)
                            .testTag("executive_manage_targets_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Atur Target",
                                tint = onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Atur",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = onPrimary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "SKOR CAPAIAN KESELURUHAN",
                            style = MaterialTheme.typography.labelSmall,
                            color = onPrimary.copy(alpha = 0.78f)
                        )
                        Text(
                            text = M245Formatters.pct(summary.overallExecutiveScorePct),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 30.sp,
                            color = onPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Surface(
                            color = onPrimary.copy(alpha = 0.2f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "HK Berjalan: ${summary.maxHkRealized}/${summary.primaryTargetHk} · ${summary.hkConfig.pattern.shortLabel}",
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            color = onPrimary.copy(alpha = 0.85f)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { (summary.overallExecutiveScorePct / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = onPrimary,
                    trackColor = onPrimary.copy(alpha = 0.22f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroMiniTile(
                        label = "Target Tercapai",
                        value = "${summary.achievedRulesCount}/${summary.totalActiveRules}",
                        tint = onPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    HeroMiniTile(
                        label = "Capai Omset",
                        value = if (summary.totalTargetOmset > 0.0) M245Formatters.pct(summary.overallOmsetPct) else "—",
                        tint = onPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    HeroMiniTile(
                        label = "Productivity",
                        value = if (summary.activeProductivityEvals.isNotEmpty()) {
                            M245Formatters.pct(summary.overallProductivityPct)
                        } else {
                            "—"
                        },
                        tint = onPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMiniTile(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = tint,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ExecutiveNoTargetsCard(onOpenTargetSettings: () -> Unit) {
    val bi = LocalBiColors.current
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("executive_no_targets_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(60.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.TrackChanges,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Belum Ada Target Aktif",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Atur target Omset atau Productivity di menu Pengaturan. Dashboard Executive akan menghitung realisasi dan pencapaian secara otomatis dari data LBP & DMP.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onOpenTargetSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("executive_setup_target_button")
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Atur Target di Pengaturan")
            }
        }
    }
}

@Composable
private fun SectionMiniHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    tint: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = tint)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExecutiveOmsetTargetCard(
    eval: TargetRuleEvaluation
) {
    val bi = LocalBiColors.current
    val r = eval.rule
    val omsetAch = eval.omsetAchievement
    val ctnAch = eval.cartonAchievement

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exec_omset_card_${r.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = r.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${M245Formatters.fmtDateId(r.startDate)} – ${M245Formatters.fmtDateId(r.endDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                ExecAchievementPill(pct = eval.primaryPct, band = eval.primaryBand)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ExecScopeChip(icon = Icons.Default.Person, text = r.salesman.ifBlank { "Semua Salesman" })
                if (r.divisi.isNotEmpty()) ExecScopeChip(text = "Div: ${r.divisi.size}")
                if (r.subbrands.isNotEmpty()) ExecScopeChip(text = "Sub: ${r.subbrands.size}")
                if (r.products.isNotEmpty()) ExecScopeChip(text = "SKU: ${r.products.size}")
            }

            HorizontalDivider(color = bi.borderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "CAPAI / TARGET OMSET",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${M245Formatters.compactRp(omsetAch.actual)} / ${M245Formatters.compactRp(omsetAch.target)}",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "KARTON",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (r.targetCarton > 0.0) {
                            "${M245Formatters.fmtDec1(ctnAch.actual)} / ${M245Formatters.fmtDec1(r.targetCarton)}"
                        } else {
                            M245Formatters.fmtKtn(ctnAch.actual)
                        },
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (eval.omsetAchievement.pct / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape),
                color = execBandColor(eval.omsetAchievement.band),
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            if (eval.divisionEvals.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    eval.divisionEvals.forEach { dEval ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text(
                                text = "${com.example.ui.components.formatDivLabel(dEval.division)}: ${M245Formatters.compactRp(dEval.actualOmset)} / ${M245Formatters.compactRp(dEval.targetOmset)} (${M245Formatters.pct(dEval.achievement.pct)})",
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = execBandColor(dEval.achievement.band),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (omsetAch.sisaTarget > 0.0) {
                            "Sisa: ${M245Formatters.compactRp(omsetAch.sisaTarget)}"
                        } else {
                            "Target terlampaui"
                        },
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (omsetAch.sisaTarget > 0.0) MaterialTheme.colorScheme.onSurface else bi.positive
                    )
                    Text(
                        text = if (omsetAch.sisaTarget > 0.0) {
                            "Perlu ${M245Formatters.compactRp(omsetAch.estPerDay)}/HK · HK ${eval.hkRealized}/${eval.targetHk}"
                        } else {
                            "HK ${eval.hkRealized}/${eval.targetHk}"
                        },
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExecutiveProductivityTargetCard(eval: TargetRuleEvaluation) {
    val bi = LocalBiColors.current
    val r = eval.rule

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bi.purple.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exec_prod_card_${r.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = r.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${M245Formatters.fmtDateId(r.startDate)} – ${M245Formatters.fmtDateId(r.endDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                ExecAchievementPill(pct = eval.overallProductivityPct, band = eval.primaryBand)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ExecScopeChip(icon = Icons.Default.Person, text = r.salesman.ifBlank { "Semua Salesman" })
                ExecScopeChip(text = "DMP: ${eval.dmpCount} toko")
                ExecScopeChip(text = "HK: ${eval.hkRealized}/${eval.targetHk}")
            }

            LinearProgressIndicator(
                progress = { (eval.overallProductivityPct / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape),
                color = execBandColor(eval.primaryBand),
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            HorizontalDivider(color = bi.borderSubtle)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                eval.productivityEvals.filter { it.entry.targetValue > 0.0 }.forEach { mEval ->
                    ExecutiveProductivityMetricRow(mEval = mEval)
                }
                if (eval.linkedSettingEvals.isNotEmpty()) {
                    HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))
                    eval.linkedSettingEvals.forEach { lEval ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${lEval.entry.category.label} · ${lEval.entry.ruleName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val detailParts = buildList {
                                        if (lEval.entry.targetValue > 0.0) {
                                            add("Capai ${M245Formatters.fmtDec1(lEval.actualDynamicValue)}/${M245Formatters.fmtDec1(lEval.entry.targetValue)}")
                                        }
                                        if (lEval.entry.targetOmset > 0.0) {
                                            add("Oms ${M245Formatters.compactRp(lEval.actualOmset)}/${M245Formatters.compactRp(lEval.entry.targetOmset)}")
                                        }
                                        if (lEval.entry.targetOa > 0.0) {
                                            add("OA ${lEval.actualOa}/${lEval.entry.targetOa.toInt()}")
                                        }
                                        if (lEval.entry.targetEc > 0.0) {
                                            add("EC ${M245Formatters.fmtDec1(lEval.actualEc)}/${M245Formatters.fmtDec1(lEval.entry.targetEc)}")
                                        }
                                    }
                                    Text(
                                        text = detailParts.joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMono,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                ExecAchievementPill(pct = lEval.overallPct, band = lEval.band)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExecutiveProductivityMetricRow(mEval: ProductivityMetricEval) {
    val bi = LocalBiColors.current
    val hasTarget = mEval.entry.targetValue > 0.0 && mEval.isSupportedFormula

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mEval.entry.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = mEval.formulaLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (mEval.isSupportedFormula) {
                        "${formatCompactMetric(mEval.actualValue, mEval.isPercentUnit)} / ${formatCompactMetric(mEval.entry.targetValue, mEval.isPercentUnit)}"
                    } else {
                        "— / ${formatCompactMetric(mEval.entry.targetValue, mEval.isPercentUnit)}"
                    },
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (hasTarget) {
                ExecAchievementPill(
                    pct = mEval.achievement.pct,
                    band = mEval.achievement.band
                )
            } else {
                Surface(
                    color = bi.borderSubtle,
                    shape = CircleShape
                ) {
                    Text(
                        text = "—",
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExecutiveSalesmanScorecardCard(
    scorecards: List<ExecutiveSalesmanScorecard>,
    onSelectSalesman: (String) -> Unit
) {
    val bi = LocalBiColors.current
    BiSectionCard(
        title = "Scorecard Salesman (Target vs Capai)",
        subtitle = "Evaluasi otomatis per salesman · Ketuk nama untuk detail transaksi"
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bi.tableHeaderBg, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SALESMAN", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.35f))
            Text("OMSET CAPAI", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.weight(1.05f))
            Text("PROD %", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.weight(0.65f))
            Text("SKOR", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.weight(0.65f))
        }

        scorecards.forEach { sc ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable { onSelectSalesman(sc.salesman) }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .testTag("exec_salesman_row_${sc.salesman}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1.35f)) {
                    Text(
                        text = sc.salesman,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(sc.rayon)
                            if (sc.dmpCount > 0) append(" · DMP ${sc.dmpCount}")
                            if (sc.actualOa > 0) append(" · OA ${sc.actualOa}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (sc.avg5wOmset > 0.0 || sc.avgLmOmset > 0.0) {
                        Text(
                            text = buildString {
                                if (sc.avg5wOmset > 0.0) append("5W ${M245Formatters.compactRp(sc.avg5wOmset, false)}")
                                if (sc.avg5wOmset > 0.0 && sc.avgLmOmset > 0.0) append(" · ")
                                if (sc.avgLmOmset > 0.0) append("LM ${M245Formatters.compactRp(sc.avgLmOmset, false)}")
                            },
                            fontFamily = JetBrainsMono,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (sc.estimatedIncentiveRp > 0.0) {
                        Text(
                            text = "Est. Insentif: ${M245Formatters.compactRp(sc.estimatedIncentiveRp)}",
                            fontFamily = JetBrainsMono,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = bi.positive,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.weight(1.05f)
                ) {
                    Text(
                        text = M245Formatters.compactRp(sc.actualOmset, false),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                    Text(
                        text = if (sc.hasOmsetTarget) {
                            "/${M245Formatters.compactRp(sc.targetOmset, false)} (${M245Formatters.pct(sc.omsetPct)})"
                        } else {
                            "Realisasi"
                        },
                        fontFamily = JetBrainsMono,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = if (sc.hasProductivityTarget) M245Formatters.pct(sc.productivityAvgPct) else "—",
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    textAlign = TextAlign.End,
                    color = if (sc.hasProductivityTarget) bi.purple else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.65f)
                )

                Box(
                    contentAlignment = Alignment.CenterEnd,
                    modifier = Modifier.weight(0.65f)
                ) {
                    if (sc.hasOmsetTarget || sc.hasProductivityTarget) {
                        ExecAchievementPill(pct = sc.overallScorePct, band = sc.overallBand)
                    } else {
                        Text(
                            text = "—",
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            HorizontalDivider(color = bi.borderSubtle)
        }
    }
}

@Composable
private fun ExecScopeChip(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(7.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExecAchievementPill(pct: Double, band: AchievementBand) {
    Surface(
        color = execBandContainerColor(band),
        shape = CircleShape
    ) {
        Text(
            text = M245Formatters.pct(pct),
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = execBandColor(band),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun execBandColor(band: AchievementBand): Color = when (band) {
    AchievementBand.ACHIEVED -> LocalBiColors.current.positive
    AchievementBand.ON_TRACK -> LocalBiColors.current.warning
    AchievementBand.BEHIND -> LocalBiColors.current.negative
}

@Composable
private fun execBandContainerColor(band: AchievementBand): Color = when (band) {
    AchievementBand.ACHIEVED -> LocalBiColors.current.positiveContainer
    AchievementBand.ON_TRACK -> LocalBiColors.current.warningContainer
    AchievementBand.BEHIND -> LocalBiColors.current.negativeContainer
}
