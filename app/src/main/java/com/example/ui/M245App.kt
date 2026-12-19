package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.domain.ActivePageExportEngine
import com.example.domain.AppTab
import com.example.domain.BusinessInsightItem
import com.example.domain.CompetitorSurveyPrefill
import com.example.domain.DailyHubTab
import com.example.domain.DashboardUiState
import com.example.domain.EveningRecapSummary
import com.example.domain.FilterDimension
import com.example.domain.FilterScope
import com.example.domain.FilterStateCodec
import com.example.domain.HomeSubTab
import com.example.domain.IncomingShareIntentPayload
import com.example.domain.InsightTarget
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.MorningBriefingSummary
import com.example.domain.OutletMonitoringRow
import com.example.domain.OutletTab
import com.example.domain.ProductContributionRow
import com.example.domain.ProductPushEngine
import com.example.domain.SalesmanPerformanceRow
import com.example.domain.StockCardPrefill
import com.example.domain.TransTypeFilter
import com.example.domain.settings.SettingModule
import com.example.ui.components.ActiveFilterBar
import com.example.ui.components.BulkInsightStatusDialog
import com.example.ui.components.BulkOutletStatusDialog
import com.example.ui.components.CompetitorSurveyFormSheet
import com.example.ui.components.DailyActivityFormSheet
import com.example.ui.components.DailyActivityShareSheet
import com.example.ui.components.DimensionMultiSelectSheet
import com.example.ui.components.EntityDetailBottomSheet
import com.example.ui.components.FloatingCenterShareOverlay
import com.example.ui.components.GlobalFilterBottomSheet
import com.example.ui.components.ImportDbSheet
import com.example.ui.components.InsightActionSheet
import com.example.ui.components.M245DashboardSkeleton
import com.example.ui.components.M245HydrationProgressPill
import com.example.ui.components.M245NavigationDrawerSheet
import com.example.ui.components.M245TableScreenSkeleton
import com.example.ui.components.MonthPickerDialog
import com.example.ui.components.OutletProfileSheet
import com.example.ui.components.QuickMonthPillStrip
import com.example.ui.components.RayonAuditSheet
import com.example.ui.components.SalesmanProfileDetailSheet
import com.example.ui.components.SalesmanReportSheet
import com.example.ui.components.SelectedInsightsSummaryPage
import com.example.ui.components.SelectedOutletsSummaryPage
import com.example.ui.components.SelectedSalesmenComparisonPage
import com.example.ui.components.SelectedSkusSummaryPage
import com.example.ui.components.ShareReceiverSheet
import com.example.ui.components.ShareReportSheet
import com.example.ui.components.SharedOutletNotePickerDialog
import com.example.ui.components.SkuProfileDetailSheet
import com.example.ui.components.StockCardFormSheet
import com.example.ui.screens.CompetitorSurveyScreen
import com.example.ui.screens.DailyActivityScreen
import com.example.ui.screens.DataScreen
import com.example.ui.screens.DynamicKpiSettingScreen
import com.example.ui.screens.ExecutiveDashboardScreen
import com.example.ui.screens.FocusProductSettingScreen
import com.example.ui.screens.IncentiveSettingScreen
import com.example.ui.screens.InsightScreen
import com.example.ui.screens.MorningBriefingScreen
import com.example.ui.screens.MustHaveSettingScreen
import com.example.ui.screens.NplSettingScreen
import com.example.ui.screens.OutletScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.ProductScreen
import com.example.ui.screens.ProgramSettingScreen
import com.example.ui.screens.SalesmanScreen
import com.example.ui.screens.SettingsHubScreen
import com.example.ui.screens.StockCardScreen
import com.example.ui.screens.TargetSettingScreen
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import com.example.ui.theme.M245Theme
import kotlinx.coroutines.launch

@Composable
fun M245App(
    viewModel: DashboardViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel(),
    incomingShare: IncomingShareIntentPayload? = null,
    onConsumeIncomingShare: (Long) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.state.collectAsStateWithLifecycle()
    val settingsSnackbar by settingsViewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(incomingShare?.batchId) {
        val payload = incomingShare
        if (payload != null && payload.hasContent) {
            viewModel.handleIncomingShare(payload)
            onConsumeIncomingShare(payload.batchId)
        }
    }

    M245Theme(themeMode = uiState.themeMode) {

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        viewModel.importFiles(uris)
    }

    val openDocumentPicker = remember(filePickerLauncher) {
        {
            filePickerLauncher.launch(arrayOf("*/*"))
        }
    }

    val dbPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.inspectDatabaseUri(uri)
    }

    val openDbPicker = remember(dbPickerLauncher) {
        {
            dbPickerLauncher.launch(arrayOf("*/*"))
        }
    }

    val productImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        viewModel.importProductMasterUris(uris)
    }

    val openProductImportPicker = remember(productImportLauncher) {
        {
            productImportLauncher.launch(
                arrayOf(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "text/csv",
                    "text/plain",
                    "text/tab-separated-values",
                    "*/*"
                )
            )
        }
    }

    val dynamicKpiJsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        settingsViewModel.importDynamicKpiTemplateJson(uri)
    }

    val openDynamicKpiJsonImportPicker = remember(dynamicKpiJsonImportLauncher) {
        {
            dynamicKpiJsonImportLauncher.launch(
                arrayOf("application/json", "text/plain", "*/*")
            )
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(settingsSnackbar) {
        val msg = settingsSnackbar
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            settingsViewModel.clearSnackbar()
        }
    }

    val executiveLocalFilter = uiState.localFilters[FilterScope.EXECUTIVE] ?: LocalFilterState()
    LaunchedEffect(uiState.filterState, executiveLocalFilter) {
        settingsViewModel.syncExecutiveFilter(uiState.filterState, executiveLocalFilter)
    }

    val overviewLocalFilter = uiState.localFilters[FilterScope.OVERVIEW] ?: LocalFilterState()
    LaunchedEffect(uiState.filterState, overviewLocalFilter) {
        settingsViewModel.syncOverviewFilter(uiState.filterState, overviewLocalFilter)
    }

    // Both Beranda sub-tabs (Executive & Overview) show settings-driven cards (targets, NPL),
    // so evaluation must stay active on either of them.
    val isSettingsEvaluationActive = uiState.activeTab == AppTab.PENGATURAN ||
        uiState.activeTab == AppTab.INSIGHT ||
        uiState.activeTab == AppTab.OVERVIEW ||
        uiState.showSalesmanReport ||
        uiState.showShareReport
    LaunchedEffect(isSettingsEvaluationActive) {
        settingsViewModel.setLazyActive(isSettingsEvaluationActive)
    }

    LaunchedEffect(settingsState.executiveSummary) {
        viewModel.syncExecutiveSummaryForInsights(settingsState.executiveSummary)
    }

    val jumpToInsightTarget: (BusinessInsightItem) -> Unit = { item ->
        viewModel.closeInsightDetail()
        when (val t = item.target) {
            is InsightTarget.OutletProfile -> viewModel.openOutletDetail(t.outletKeyOrName)
            InsightTarget.OutletNotYetTab -> {
                viewModel.setOutletTab(OutletTab.BELUM)
                viewModel.selectTab(AppTab.OUTLET)
            }
            is InsightTarget.SalesmanDetail -> {
                val matchedSm = uiState.computed.salesmanTable.firstOrNull {
                    it.salesman.equals(t.salesman, ignoreCase = true)
                }
                if (matchedSm != null) {
                    viewModel.openSalesmanProfile(matchedSm)
                } else {
                    viewModel.openEntityDetail(FilterDimension.SALESMAN, t.salesman)
                }
            }
            is InsightTarget.ProductDetail -> {
                val matchedSku = uiState.computed.productTable.firstOrNull {
                    it.product.equals(t.product, ignoreCase = true) ||
                        it.pcode.equals(t.product, ignoreCase = true)
                }
                if (matchedSku != null) {
                    viewModel.openSkuProfile(matchedSku)
                } else {
                    viewModel.openEntityDetail(FilterDimension.PRODUK, t.product)
                }
            }
            InsightTarget.CompetitorSurveyTab -> viewModel.selectTab(AppTab.SURVEY)
            InsightTarget.ExecutiveTargetSettings -> {
                settingsViewModel.openModule(SettingModule.TARGET)
                viewModel.selectTab(AppTab.PENGATURAN)
            }
            InsightTarget.OverviewTab -> {
                viewModel.setHomeSubTab(HomeSubTab.OVERVIEW)
                viewModel.selectTab(AppTab.OVERVIEW)
            }
        }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    var isShareMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.activeTab, uiState.homeSubTab, settingsState.activeModule) {
        isShareMenuExpanded = false
    }

    val canHandleBack = isShareMenuExpanded ||
        drawerState.isOpen ||
        (uiState.activeTab == AppTab.PENGATURAN && settingsState.activeModule != null) ||
        uiState.isFilterExpanded ||
        uiState.activeTab != AppTab.OVERVIEW

    BackHandler(enabled = canHandleBack) {
        when {
            isShareMenuExpanded -> {
                isShareMenuExpanded = false
            }
            drawerState.isOpen -> {
                drawerScope.launch { drawerState.close() }
            }
            uiState.activeTab == AppTab.PENGATURAN && settingsState.hasActiveEditor -> {
                settingsViewModel.cancelAnyEditor()
            }
            uiState.activeTab == AppTab.PENGATURAN && settingsState.activeModule != null -> {
                settingsViewModel.openModule(null)
            }
            uiState.isFilterExpanded -> {
                viewModel.toggleFilterBar()
            }
            else -> {
                viewModel.selectTab(AppTab.OVERVIEW)
            }
        }
    }

    val currentFilterScope = when (uiState.activeTab) {
        AppTab.OVERVIEW -> if (uiState.homeSubTab == HomeSubTab.EXECUTIVE) {
            FilterScope.EXECUTIVE
        } else {
            FilterScope.OVERVIEW
        }
        AppTab.OUTLET -> FilterScope.OUTLET
        AppTab.SALESMAN -> FilterScope.SALESMAN
        AppTab.PRODUK -> FilterScope.PRODUK
        else -> null
    }
    val currentLocalFilter = currentFilterScope?.let { uiState.localFilters[it] }
    val activePresetName = remember(uiState.filterPresets, uiState.activePresetId) {
        uiState.filterPresets.firstOrNull { it.id == uiState.activePresetId }?.name
    }
    val showQuickMonthStrip = uiState.computed.allMonths.isNotEmpty() &&
        uiState.activeTab in setOf(
            AppTab.OVERVIEW,
            AppTab.OUTLET,
            AppTab.SALESMAN,
            AppTab.PRODUK,
            AppTab.INSIGHT,
            AppTab.MORNING_BRIEFING
        )
    val shouldComputeMorningBriefing =
        uiState.activeTab == AppTab.MORNING_BRIEFING ||
            (uiState.activeTab == AppTab.OVERVIEW && uiState.homeSubTab == HomeSubTab.EXECUTIVE)
    val morningBriefingSummary = remember(
        shouldComputeMorningBriefing,
        uiState.computed,
        uiState.filterState,
        uiState.morningBriefingSentToday,
        uiState.morningBriefingRayonBySalesman,
        uiState.outletFollowUps,
        settingsState.executiveSummary
    ) {
        if (shouldComputeMorningBriefing) {
            viewModel.buildMorningBriefingSummary(settingsState.executiveSummary)
        } else {
            MorningBriefingSummary()
        }
    }
    val eveningRecapSummary = remember(
        shouldComputeMorningBriefing,
        morningBriefingSummary,
        uiState.computed,
        uiState.dailyActivities,
        uiState.stockCards,
        uiState.competitorSurveys,
        uiState.eveningRecapSentToday,
        settingsState.executiveSummary
    ) {
        if (shouldComputeMorningBriefing) {
            viewModel.buildEveningRecapSummary(
                executiveSummary = settingsState.executiveSummary,
                morningBriefingSummary = morningBriefingSummary
            )
        } else {
            EveningRecapSummary()
        }
    }
    val showActiveFilterStrip = uiState.activeTab != AppTab.PENGATURAN &&
        uiState.activeTab != AppTab.DATA &&
        uiState.activeTab != AppTab.DAILY_ACTIVITY &&
        uiState.activeTab != AppTab.STOCK_CARD &&
        (
            uiState.filterState.activeFilterCount > 0 ||
                (currentLocalFilter?.activeCount ?: 0) > 0 ||
                (
                    !showQuickMonthStrip &&
                        uiState.computed.allMonths.size > 1 &&
                        uiState.filterState.activeMonths.isNotEmpty() &&
                        uiState.filterState.activeMonths.size < uiState.computed.allMonths.size
                    )
            )
    var outletFilteredRows by remember { mutableStateOf<List<OutletMonitoringRow>>(emptyList()) }
    val isOutletSelectionActive = uiState.activeTab == AppTab.OUTLET && uiState.selectedOutletKeys.isNotEmpty()
    val isSelectedOutletsPageVisible = isOutletSelectionActive && uiState.showSelectedOutletsPage
    val selectedOutletRows = remember(uiState.selectedOutletKeys, outletFilteredRows, uiState.computed.outletRowsSemua) {
        if (uiState.selectedOutletKeys.isEmpty()) {
            emptyList()
        } else {
            val byKey = uiState.computed.outletRowsSemua.associateBy { it.key }
            val ordered = mutableListOf<OutletMonitoringRow>()
            val seen = HashSet<String>()
            for (row in outletFilteredRows) {
                if (row.key in uiState.selectedOutletKeys && seen.add(row.key)) {
                    ordered.add(row)
                }
            }
            for (key in uiState.selectedOutletKeys) {
                if (seen.add(key)) {
                    byKey[key]?.let { ordered.add(it) }
                }
            }
            ordered
        }
    }
    val allVisibleOutletsSelected = outletFilteredRows.isNotEmpty() &&
        outletFilteredRows.all { it.key in uiState.selectedOutletKeys }

    var salesmanFilteredRows by remember { mutableStateOf<List<SalesmanPerformanceRow>>(emptyList()) }
    val isSalesmanSelectionActive = uiState.activeTab == AppTab.SALESMAN && uiState.selectedSalesmanNames.isNotEmpty()
    val isSelectedSalesmenPageVisible = isSalesmanSelectionActive && uiState.showSelectedSalesmenPage
    val selectedSalesmanRows = remember(uiState.selectedSalesmanNames, salesmanFilteredRows, uiState.computed.salesmanTable) {
        if (uiState.selectedSalesmanNames.isEmpty()) {
            emptyList()
        } else {
            val byName = uiState.computed.salesmanTable.associateBy { it.salesman }
            val ordered = mutableListOf<SalesmanPerformanceRow>()
            val seen = HashSet<String>()
            for (row in salesmanFilteredRows) {
                if (row.salesman in uiState.selectedSalesmanNames && seen.add(row.salesman)) {
                    ordered.add(row)
                }
            }
            for (name in uiState.selectedSalesmanNames) {
                if (seen.add(name)) {
                    byName[name]?.let { ordered.add(it) }
                }
            }
            ordered
        }
    }
    val allVisibleSalesmenSelected = salesmanFilteredRows.isNotEmpty() &&
        salesmanFilteredRows.all { it.salesman in uiState.selectedSalesmanNames }

    var productFilteredRows by remember { mutableStateOf<List<ProductContributionRow>>(emptyList()) }
    val isProductSelectionActive = uiState.activeTab == AppTab.PRODUK && uiState.selectedSkuKeys.isNotEmpty()
    val isSelectedSkusPageVisible = isProductSelectionActive && uiState.showSelectedSkusPage
    val selectedSkuRows = remember(uiState.selectedSkuKeys, productFilteredRows, uiState.computed.productTable) {
        if (uiState.selectedSkuKeys.isEmpty()) {
            emptyList()
        } else {
            val byKey = uiState.computed.productTable.associateBy { ProductPushEngine.skuKeyOf(it) }
            val ordered = mutableListOf<ProductContributionRow>()
            val seen = HashSet<String>()
            for (row in productFilteredRows) {
                val key = ProductPushEngine.skuKeyOf(row)
                if (key in uiState.selectedSkuKeys && seen.add(key)) {
                    ordered.add(row)
                }
            }
            for (key in uiState.selectedSkuKeys) {
                if (seen.add(key)) {
                    byKey[key]?.let { ordered.add(it) }
                }
            }
            ordered
        }
    }
    val allVisibleSkusSelected = productFilteredRows.isNotEmpty() &&
        productFilteredRows.all { ProductPushEngine.skuKeyOf(it) in uiState.selectedSkuKeys }

    var insightFilteredRows by remember { mutableStateOf<List<BusinessInsightItem>>(emptyList()) }
    val isInsightSelectionActive = uiState.activeTab == AppTab.INSIGHT && uiState.selectedInsightKeys.isNotEmpty()
    val isSelectedInsightsPageVisible = isInsightSelectionActive && uiState.showSelectedInsightsPage
    val selectedInsightRows = remember(uiState.selectedInsightKeys, insightFilteredRows, uiState.insights) {
        if (uiState.selectedInsightKeys.isEmpty()) {
            emptyList()
        } else {
            val byKey = uiState.insights.associateBy { it.key }
            val ordered = mutableListOf<BusinessInsightItem>()
            val seen = HashSet<String>()
            for (row in insightFilteredRows) {
                if (row.key in uiState.selectedInsightKeys && seen.add(row.key)) {
                    ordered.add(row)
                }
            }
            for (key in uiState.selectedInsightKeys) {
                if (seen.add(key)) {
                    byKey[key]?.let { ordered.add(it) }
                }
            }
            ordered
        }
    }
    val allVisibleInsightsSelected = insightFilteredRows.isNotEmpty() &&
        insightFilteredRows.all { it.key in uiState.selectedInsightKeys }

    val isAnySelectionActive = isOutletSelectionActive || isSalesmanSelectionActive || isProductSelectionActive || isInsightSelectionActive
    val isAnySelectedSubPageVisible = isSelectedOutletsPageVisible || isSelectedSalesmenPageVisible || isSelectedSkusPageVisible || isSelectedInsightsPageVisible

    val activePageName = remember(uiState.activeTab, uiState.homeSubTab, uiState.outletTab, settingsState.activeModule) {
        ActivePageExportEngine.activePageDisplayName(uiState, settingsState.activeModule)
    }
    val showFloatingShare = !(uiState.activeTab == AppTab.PENGATURAN && settingsState.hasActiveEditor) &&
        !isAnySelectionActive

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isShareMenuExpanded && !isAnySelectionActive,
        drawerContent = {
            M245NavigationDrawerSheet(
                uiState = uiState,
                activeCommercialCount = settingsState.executiveSummary.totalCommercialActiveCount,
                onSelectTab = { tab ->
                    if (tab == AppTab.PENGATURAN) {
                        settingsViewModel.openModule(null)
                    }
                    viewModel.selectTab(tab)
                    drawerScope.launch { drawerState.close() }
                },
                onCloseDrawer = {
                    drawerScope.launch { drawerState.close() }
                },
                onImportFiles = {
                    drawerScope.launch { drawerState.close() }
                    openDocumentPicker()
                },
                onOpenFullShareReport = {
                    drawerScope.launch { drawerState.close() }
                    viewModel.setShowShareReport(true)
                },
                onOpenRayonAudit = {
                    drawerScope.launch { drawerState.close() }
                    viewModel.setShowRayonAudit(true)
                },
                onExportDatabaseBackup = {
                    drawerScope.launch { drawerState.close() }
                    viewModel.exportDatabaseBackup()
                },
                onResetFilters = {
                    drawerScope.launch { drawerState.close() }
                    viewModel.resetFilters()
                },
                onSelectThemeMode = viewModel::setThemeMode
            )
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (showFloatingShare) 68.dp else 0.dp)
                    )
                },
                topBar = {
                    if (!isAnySelectedSubPageVisible) {
                        Column {
                            when {
                                isOutletSelectionActive -> {
                                    OutletSelectionTopBar(
                                        selectedCount = selectedOutletRows.size,
                                        visibleCount = outletFilteredRows.size,
                                        allVisibleSelected = allVisibleOutletsSelected,
                                        isSharingMissionImages = uiState.isSharingOutletMissionImages,
                                        onClearSelection = viewModel::clearOutletSelection,
                                        onShareWhatsApp = { viewModel.shareOutletFollowUpWhatsApp(selectedOutletRows) },
                                        onShareMissionImages = { viewModel.shareOutletMissionImages(selectedOutletRows, false) },
                                        onExportCsv = { viewModel.exportOutletMonitoringCsv(selectedOutletRows) },
                                        onOpenBulkStatus = { viewModel.setShowBulkOutletStatusDialog(true) },
                                        onToggleSelectAll = {
                                            viewModel.selectAllOrClearOutlets(outletFilteredRows.map { it.key })
                                        },
                                        onOpenSelectedSummaryPage = { viewModel.setShowSelectedOutletsPage(true) }
                                    )
                                }
                                isSalesmanSelectionActive -> {
                                    SalesmanSelectionTopBar(
                                        selectedCount = selectedSalesmanRows.size,
                                        visibleCount = salesmanFilteredRows.size,
                                        allVisibleSelected = allVisibleSalesmenSelected,
                                        onClearSelection = viewModel::clearSalesmanSelection,
                                        onShareWhatsApp = { viewModel.shareSelectedSalesmenRankingWhatsApp(selectedSalesmanRows) },
                                        onOpenComparisonPage = { viewModel.setShowSelectedSalesmenPage(true) },
                                        onExportCsv = { viewModel.exportSelectedSalesmenCsv(selectedSalesmanRows) },
                                        onToggleSelectAll = {
                                            viewModel.selectAllOrClearSalesmen(salesmanFilteredRows.map { it.salesman })
                                        }
                                    )
                                }
                                isProductSelectionActive -> {
                                    ProductSelectionTopBar(
                                        selectedCount = selectedSkuRows.size,
                                        visibleCount = productFilteredRows.size,
                                        allVisibleSelected = allVisibleSkusSelected,
                                        onClearSelection = viewModel::clearSkuSelection,
                                        onShareWhatsApp = { viewModel.shareSelectedSkusPushWhatsApp(selectedSkuRows) },
                                        onOpenSummaryPage = { viewModel.setShowSelectedSkusPage(true) },
                                        onExportCsv = { viewModel.exportSelectedSkusCsv(selectedSkuRows) },
                                        onToggleSelectAll = {
                                            viewModel.selectAllOrClearSkus(
                                                productFilteredRows.map { ProductPushEngine.skuKeyOf(it) }
                                            )
                                        }
                                    )
                                }
                                isInsightSelectionActive -> {
                                    InsightSelectionTopBar(
                                        selectedCount = selectedInsightRows.size,
                                        visibleCount = insightFilteredRows.size,
                                        allVisibleSelected = allVisibleInsightsSelected,
                                        onClearSelection = viewModel::clearInsightSelection,
                                        onShareWhatsApp = { viewModel.shareSelectedInsightsBriefingWhatsApp(selectedInsightRows) },
                                        onOpenBulkStatus = { viewModel.setShowBulkInsightStatusDialog(true) },
                                        onExportCsv = { viewModel.exportSelectedInsightsCsv(selectedInsightRows) },
                                        onToggleSelectAll = {
                                            viewModel.selectAllOrClearInsights(insightFilteredRows.map { it.key })
                                        },
                                        onOpenSummaryPage = { viewModel.setShowSelectedInsightsPage(true) }
                                    )
                                }
                                else -> {
                                    M245TopBar(
                                        uiState = uiState,
                                        currentLocalFilterCount = currentLocalFilter?.activeCount ?: 0,
                                        onOpenDrawer = {
                                            isShareMenuExpanded = false
                                            drawerScope.launch { drawerState.open() }
                                        },
                                        onOpenMonthPicker = { viewModel.setShowMonthPicker(true) },
                                        onToggleFilter = { viewModel.setFilterSheetVisible(true) }
                                    )
                                }
                            }
                            if (showQuickMonthStrip && !isAnySelectionActive) {
                                QuickMonthPillStrip(
                                    allMonths = uiState.computed.allMonths,
                                    activeMonths = uiState.filterState.activeMonths,
                                    isDateRangeActive = uiState.filterState.fromDate.isNotBlank() || uiState.filterState.toDate.isNotBlank(),
                                    dateRangeLabel = if (uiState.filterState.fromDate.isNotBlank() || uiState.filterState.toDate.isNotBlank()) {
                                        FilterStateCodec.formatDateRangeChip(uiState.filterState.fromDate, uiState.filterState.toDate)
                                    } else {
                                        ""
                                    },
                                    onClearDateRange = viewModel::clearGlobalDateRange,
                                    onToggleMonth = viewModel::toggleActiveMonth,
                                    onToggleAllMonths = viewModel::toggleAllActiveMonths
                                )
                            }
                            if (uiState.isComputing) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                )
                            }
                            AnimatedVisibility(visible = showActiveFilterStrip && !isAnySelectionActive) {
                                ActiveFilterBar(
                                    filterState = uiState.filterState,
                                    allMonths = uiState.computed.allMonths,
                                    currentScope = currentFilterScope,
                                    currentLocalFilter = currentLocalFilter,
                                    activePresetName = activePresetName,
                                    onOpenGlobalFilter = { viewModel.setFilterSheetVisible(true) },
                                    onOpenMonthPicker = { viewModel.setShowMonthPicker(true) },
                                    onClearQuery = { viewModel.setSearchQuery("") },
                                    onClearTransType = { viewModel.setTransType(TransTypeFilter.ALL) },
                                    onClearDateRange = viewModel::clearGlobalDateRange,
                                    onOpenGlobalDimension = { dim -> viewModel.openDimensionFilter(dim, null) },
                                    onRemoveGlobalDimension = viewModel::removeGlobalDimension,
                                    onOpenLocalDimension = { scope, dim -> viewModel.openDimensionFilter(dim, scope) },
                                    onRemoveLocalDimension = viewModel::removeLocalDimension,
                                    onResetAll = viewModel::resetFilters
                                )
                            }
                            M245HydrationProgressPill(
                                visible = uiState.isHydratingHistory,
                                progress = uiState.hydrationProgress,
                                loadedRows = uiState.hydratedRowCount,
                                totalRows = uiState.totalHydrationRowCount
                            )
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = LocalBiColors.current.borderSubtle.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (uiState.activeTab) {
                        AppTab.OVERVIEW -> Column(modifier = Modifier.fillMaxSize()) {
                            HomeSubTabSwitcherBar(
                                selected = uiState.homeSubTab,
                                activeTargetCount = settingsState.executiveSummary.totalCommercialActiveCount,
                                onSelect = viewModel::setHomeSubTab
                            )
                            HorizontalDivider(color = LocalBiColors.current.borderSubtle)
                            when (uiState.homeSubTab) {
                                HomeSubTab.EXECUTIVE -> if (uiState.isInitialLoading || settingsState.isComputing) {
                                    M245DashboardSkeleton(
                                        subtitle = "Menyiapkan Ringkasan Executive…",
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    ExecutiveDashboardScreen(
                                        uiState = uiState,
                                        summary = settingsState.executiveSummary,
                                        onFilterTypeChange = viewModel::setExecutiveFilterType,
                                        onOpenSettingModule = { module ->
                                            settingsViewModel.openModule(module)
                                            viewModel.selectTab(AppTab.PENGATURAN)
                                        },
                                        onExportExecutiveCsv = {
                                            if (settingsState.executiveSummary.totalCommercialActiveCount > 0) {
                                                settingsViewModel.exportExecutiveAchievementCsv()
                                            } else {
                                                viewModel.exportFilteredTransactionsCsv()
                                            }
                                        },
                                        onOpenSalesmanDetail = viewModel::openEntityDetail,
                                        onOpenOutletDetail = viewModel::openOutletDetail,
                                        onOpenLocalDimension = { dim -> viewModel.openDimensionFilter(dim, FilterScope.EXECUTIVE) },
                                        onResetLocalFilter = { viewModel.resetLocalFilter(FilterScope.EXECUTIVE) },
                                        onRemoveLocalDimension = { dim -> viewModel.removeLocalDimension(FilterScope.EXECUTIVE, dim) },
                                        onPromoteLocalToGlobal = { viewModel.promoteLocalFilterToGlobal(FilterScope.EXECUTIVE) },
                                        onOpenGlobalFilter = { viewModel.setFilterSheetVisible(true) },
                                        onOpenFilePicker = openDocumentPicker,
                                        onLoadDemoData = viewModel::loadDemoData,
                                        onInsightClick = viewModel::openInsightDetail,
                                        onOpenAllInsights = { viewModel.selectTab(AppTab.INSIGHT) },
                                        morningBriefingSummary = morningBriefingSummary,
                                        eveningRecapSummary = eveningRecapSummary,
                                        onOpenMorningBriefing = { viewModel.openDailyHub(DailyHubTab.PAGI) },
                                        onOpenEveningRecap = { viewModel.openDailyHub(DailyHubTab.SORE) },
                                        onJumpOutletDrop = viewModel::jumpFromHomeToOutletDrop,
                                        onJumpOutletNotYet = viewModel::jumpFromHomeToOutletNotYet,
                                        onJumpSalesmanCritical = viewModel::jumpFromHomeToSalesmanCritical,
                                        onJumpProductFalling = viewModel::jumpFromHomeToProductFalling,
                                        onJumpProductHighReturn = viewModel::jumpFromHomeToProductHighReturn,
                                        onShareExecutiveWhatsApp = {
                                            viewModel.shareHomeExecutiveSummaryWhatsApp(settingsState.executiveSummary)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                HomeSubTab.OVERVIEW -> if (uiState.isInitialLoading || uiState.computingTabs.contains(AppTab.OVERVIEW)) {
                                    M245DashboardSkeleton(
                                        subtitle = "Menyiapkan analitik Overview…",
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    OverviewScreen(
                                        uiState = uiState,
                                        executiveSummary = settingsState.executiveSummary,
                                        nplEvaluations = settingsState.overviewNplEvals,
                                        onOpenNplSettings = {
                                            settingsViewModel.openModule(SettingModule.NPL)
                                            viewModel.selectTab(AppTab.PENGATURAN)
                                        },
                                        onOpenFilePicker = openDocumentPicker,
                                        onLoadDemoData = viewModel::loadDemoData,
                                        onPvmDimChange = viewModel::setPvmDim,
                                        onTrendMetricChange = viewModel::setTrendMetric,
                                        onTrendModeChange = viewModel::setTrendMode,
                                        onSalesmanChartTypeChange = viewModel::setSalesmanChartType,
                                        onOpenEntityDetail = viewModel::openEntityDetail,
                                        onOpenLocalDimension = { dim -> viewModel.openDimensionFilter(dim, FilterScope.OVERVIEW) },
                                        onResetLocalFilter = { viewModel.resetLocalFilter(FilterScope.OVERVIEW) },
                                        onRemoveLocalDimension = { dim -> viewModel.removeLocalDimension(FilterScope.OVERVIEW, dim) },
                                        onPromoteLocalToGlobal = { viewModel.promoteLocalFilterToGlobal(FilterScope.OVERVIEW) },
                                        onOpenGlobalFilter = { viewModel.setFilterSheetVisible(true) },
                                        onNavigateTab = viewModel::selectTab,
                                        onInsightClick = viewModel::openInsightDetail,
                                        onOpenAllInsights = { viewModel.selectTab(AppTab.INSIGHT) },
                                        onJumpOutletDrop = viewModel::jumpFromHomeToOutletDrop,
                                        onJumpOutletNotYet = viewModel::jumpFromHomeToOutletNotYet,
                                        onJumpSalesmanCritical = viewModel::jumpFromHomeToSalesmanCritical,
                                        onJumpProductFalling = viewModel::jumpFromHomeToProductFalling,
                                        onJumpProductHighReturn = viewModel::jumpFromHomeToProductHighReturn,
                                        onShareHomeWhatsApp = {
                                            viewModel.shareHomeExecutiveSummaryWhatsApp(settingsState.executiveSummary)
                                        },
                                        onOpenMorningBriefing = { viewModel.openDailyHub(DailyHubTab.PAGI) },
                                        onOpenEveningRecap = { viewModel.openDailyHub(DailyHubTab.SORE) },
                                        onOpenTargetSettings = {
                                            settingsViewModel.openModule(SettingModule.TARGET)
                                            viewModel.selectTab(AppTab.PENGATURAN)
                                        },
                                        onExportCsv = viewModel::exportFilteredTransactionsCsv,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        AppTab.OUTLET -> if (uiState.isInitialLoading || uiState.computingTabs.contains(AppTab.OUTLET)) {
                            M245TableScreenSkeleton(subtitle = "Menyiapkan daftar Outlet & 5W/13W…")
                        } else if (isSelectedOutletsPageVisible && selectedOutletRows.isNotEmpty()) {
                            SelectedOutletsSummaryPage(
                                selectedRows = selectedOutletRows,
                                followUps = uiState.outletFollowUps,
                                isSharingMissionImages = uiState.isSharingOutletMissionImages,
                                onBack = { viewModel.setShowSelectedOutletsPage(false) },
                                onRemoveFromSelection = viewModel::toggleOutletSelection,
                                onOpenOutletProfile = viewModel::openOutletDetail,
                                onShareWhatsApp = viewModel::shareOutletFollowUpWhatsApp,
                                onShareMissionImages = { rows -> viewModel.shareOutletMissionImages(rows, false) },
                                onExportCsv = viewModel::exportOutletMonitoringCsv,
                                onOpenBulkStatus = { viewModel.setShowBulkOutletStatusDialog(true) }
                            )
                        } else {
                            OutletScreen(
                                uiState = uiState,
                                onOutletTabChange = viewModel::setOutletTab,
                                onViewModeChange = viewModel::setOutletViewMode,
                                onSortByChange = viewModel::setOutletSortBy,
                                onHealthFilterChange = viewModel::setOutletHealthFilter,
                                onMissionFilterChange = viewModel::setOutletMissionFilter,
                                onCustomMissionRuleChange = viewModel::setSelectedCustomMissionRule,
                                onSearchQueryChange = viewModel::setOutletSearchQuery,
                                onTogglePriority = viewModel::toggleOutletPriority,
                                onShareMissionImages = viewModel::shareOutletMissionImages,
                                onShareFollowUpWhatsApp = viewModel::shareOutletFollowUpWhatsApp,
                                onExportCsv = viewModel::exportOutletMonitoringCsv,
                                onOutletClick = viewModel::openOutletDetail,
                                onOpenLocalDimension = { dim -> viewModel.openDimensionFilter(dim, FilterScope.OUTLET) },
                                onResetLocalFilter = { viewModel.resetLocalFilter(FilterScope.OUTLET) },
                                onRemoveLocalDimension = { dim -> viewModel.removeLocalDimension(FilterScope.OUTLET, dim) },
                                onPromoteLocalToGlobal = { viewModel.promoteLocalFilterToGlobal(FilterScope.OUTLET) },
                                onOpenGlobalFilter = { viewModel.setFilterSheetVisible(true) },
                                onQuickWhatsAppOutlet = viewModel::shareSingleOutletInstructionWhatsApp,
                                onSaveQuickOutletAction = viewModel::saveQuickOutletAction,
                                selectedOutletKeys = uiState.selectedOutletKeys,
                                onStartOutletSelection = viewModel::startOutletSelection,
                                onToggleOutletSelection = viewModel::toggleOutletSelection,
                                onClearOutletSelection = viewModel::clearOutletSelection,
                                onFilteredRowsChange = { outletFilteredRows = it },
                                onOpenFilePicker = openDocumentPicker,
                                onLoadDemoData = viewModel::loadDemoData
                            )
                        }

                        AppTab.SALESMAN -> if (uiState.isInitialLoading || uiState.computingTabs.contains(AppTab.SALESMAN)) {
                            M245TableScreenSkeleton(subtitle = "Menyiapkan performa tim Salesman…")
                        } else if (isSelectedSalesmenPageVisible && selectedSalesmanRows.isNotEmpty()) {
                            SelectedSalesmenComparisonPage(
                                selectedRows = selectedSalesmanRows,
                                isSinglePeriodScope = uiState.computed.salesmanPortfolioKpi.isSinglePeriodScope,
                                onBack = { viewModel.setShowSelectedSalesmenPage(false) },
                                onRemoveFromSelection = viewModel::toggleSalesmanSelection,
                                onOpenSalesmanProfile = viewModel::openSalesmanProfile,
                                onShareWhatsApp = viewModel::shareSelectedSalesmenRankingWhatsApp,
                                onExportCsv = viewModel::exportSelectedSalesmenCsv
                            )
                        } else {
                            SalesmanScreen(
                                uiState = uiState,
                                onSalesmanTabChange = viewModel::setSalesmanTab,
                                onSalesmanViewModeChange = viewModel::setSalesmanViewMode,
                                onQuickFilterChange = viewModel::setSalesmanQuickFilter,
                                onToggleSort = viewModel::toggleSalesmanSort,
                                onSearchQueryChange = viewModel::setSalesmanSearchQuery,
                                onSalesmanClick = viewModel::openSalesmanProfile,
                                onTeamDrillDown = viewModel::drillDownSalesmanTeamOrDivision,
                                onExportCsv = viewModel::exportSalesmanCsv,
                                onOpenSalesmanReport = viewModel::openSalesmanReport,
                                onQuickWhatsAppSalesman = viewModel::shareSingleSalesmanCoachingWhatsApp,
                                onQuickUrgentOutlets = viewModel::jumpToSalesmanUrgentOutlets,
                                onSaveQuickCoachingActivity = viewModel::saveQuickSalesmanCoachingActivity,
                                selectedSalesmanNames = uiState.selectedSalesmanNames,
                                onStartSalesmanSelection = viewModel::startSalesmanSelection,
                                onToggleSalesmanSelection = viewModel::toggleSalesmanSelection,
                                onClearSalesmanSelection = viewModel::clearSalesmanSelection,
                                onFilteredSalesmenChange = { salesmanFilteredRows = it },
                                onOpenLocalDimension = { dim -> viewModel.openDimensionFilter(dim, FilterScope.SALESMAN) },
                                onResetLocalFilter = { viewModel.resetLocalFilter(FilterScope.SALESMAN) },
                                onRemoveLocalDimension = { dim -> viewModel.removeLocalDimension(FilterScope.SALESMAN, dim) },
                                onPromoteLocalToGlobal = { viewModel.promoteLocalFilterToGlobal(FilterScope.SALESMAN) },
                                onOpenGlobalFilter = { viewModel.setFilterSheetVisible(true) },
                                onOpenFilePicker = openDocumentPicker,
                                onLoadDemoData = viewModel::loadDemoData
                            )
                        }

                        AppTab.PRODUK -> if (uiState.isInitialLoading || uiState.computingTabs.contains(AppTab.PRODUK)) {
                            M245TableScreenSkeleton(subtitle = "Menyiapkan kontribusi SKU & Produk…")
                        } else if (isSelectedSkusPageVisible && selectedSkuRows.isNotEmpty()) {
                            SelectedSkusSummaryPage(
                                selectedRows = selectedSkuRows,
                                onBack = { viewModel.setShowSelectedSkusPage(false) },
                                onRemoveFromSelection = viewModel::toggleSkuSelection,
                                onOpenSkuProfile = viewModel::openSkuProfile,
                                onShareWhatsApp = viewModel::shareSelectedSkusPushWhatsApp,
                                onExportCsv = viewModel::exportSelectedSkusCsv
                            )
                        } else {
                            ProductScreen(
                                uiState = uiState,
                                onProductTabChange = viewModel::setProductTab,
                                onViewModeChange = viewModel::setProductViewMode,
                                onSortByChange = viewModel::setProductSortBy,
                                onQuickFilterChange = viewModel::setProductQuickFilter,
                                onSearchQueryChange = viewModel::setProductSearchQuery,
                                onSkuClick = viewModel::openSkuProfile,
                                onDivisionDrillDown = viewModel::drillDownProductDivision,
                                onSubbrandDrillDown = viewModel::drillDownProductSubbrand,
                                onExportCsv = viewModel::exportProductCsv,
                                onOpenDataTab = { viewModel.selectTab(AppTab.DATA) },
                                onOpenLocalDimension = { dim -> viewModel.openDimensionFilter(dim, FilterScope.PRODUK) },
                                onResetLocalFilter = { viewModel.resetLocalFilter(FilterScope.PRODUK) },
                                onRemoveLocalDimension = { dim -> viewModel.removeLocalDimension(FilterScope.PRODUK, dim) },
                                onPromoteLocalToGlobal = { viewModel.promoteLocalFilterToGlobal(FilterScope.PRODUK) },
                                onOpenGlobalFilter = { viewModel.setFilterSheetVisible(true) },
                                onQuickPushWhatsApp = viewModel::shareSingleSkuPushWhatsApp,
                                onSaveQuickSkuPushActivity = viewModel::saveQuickSkuPushActivity,
                                selectedSkuKeys = uiState.selectedSkuKeys,
                                onStartSkuSelection = viewModel::startSkuSelection,
                                onToggleSkuSelection = viewModel::toggleSkuSelection,
                                onClearSkuSelection = viewModel::clearSkuSelection,
                                onFilteredSkusChange = { productFilteredRows = it },
                                onOpenFilePicker = openDocumentPicker,
                                onLoadDemoData = viewModel::loadDemoData
                            )
                        }

                        AppTab.PENGATURAN -> {
                            when (settingsState.activeModule) {
                                SettingModule.DYNAMIC_KPI -> DynamicKpiSettingScreen(
                                    settingsState = settingsState,
                                    onBack = { settingsViewModel.openModule(null) },
                                    onStartCreate = settingsViewModel::startCreateDynamicKpiRule,
                                    onStartEdit = settingsViewModel::startEditDynamicKpiRule,
                                    onDuplicate = settingsViewModel::duplicateDynamicKpiRule,
                                    onCancelEdit = settingsViewModel::cancelDynamicKpiRuleEdit,
                                    onUpdateDraft = settingsViewModel::updateEditingDynamicKpiRule,
                                    onSaveDraft = settingsViewModel::saveEditingDynamicKpiRule,
                                    onToggleActive = settingsViewModel::toggleDynamicKpiRuleActive,
                                    onDeleteRule = settingsViewModel::deleteDynamicKpiRule,
                                    onExportTemplateJson = settingsViewModel::exportDynamicKpiTemplateJson,
                                    onImportTemplateJson = openDynamicKpiJsonImportPicker,
                                    onOpenTargetSetting = { settingsViewModel.openModule(SettingModule.TARGET) }
                                )

                                SettingModule.TARGET -> TargetSettingScreen(
                                    settingsState = settingsState,
                                    onBack = { settingsViewModel.openModule(null) },
                                    onStartCreate = settingsViewModel::startCreateTargetRule,
                                    onStartEdit = settingsViewModel::startEditTargetRule,
                                    onCancelEdit = settingsViewModel::cancelTargetRuleEdit,
                                    onUpdateDraft = settingsViewModel::updateEditingTargetRule,
                                    onSaveDraft = settingsViewModel::saveEditingTargetRule,
                                    onToggleActive = settingsViewModel::toggleTargetRuleActive,
                                    onDeleteRule = settingsViewModel::deleteTargetRule,
                                    onExportConfigCsv = settingsViewModel::exportTargetConfigCsv,
                                    onOpenLinkedModule = { targetModule ->
                                        settingsViewModel.cancelTargetRuleEdit()
                                        settingsViewModel.openModule(targetModule)
                                    }
                                )

                                SettingModule.INSENTIF -> IncentiveSettingScreen(
                                    settingsState = settingsState,
                                    onBack = { settingsViewModel.openModule(null) },
                                    onStartCreate = settingsViewModel::startCreateIncentiveRule,
                                    onStartEdit = settingsViewModel::startEditIncentiveRule,
                                    onCancelEdit = settingsViewModel::cancelIncentiveRuleEdit,
                                    onUpdateDraft = settingsViewModel::updateEditingIncentiveRule,
                                    onSaveDraft = settingsViewModel::saveEditingIncentiveRule,
                                    onToggleActive = settingsViewModel::toggleIncentiveRuleActive,
                                    onDeleteRule = settingsViewModel::deleteIncentiveRule,
                                    onExportConfigCsv = settingsViewModel::exportIncentiveConfigCsv
                                )

                                SettingModule.NPL -> NplSettingScreen(
                                    settingsState = settingsState,
                                    onBack = { settingsViewModel.openModule(null) },
                                    onStartCreate = settingsViewModel::startCreateNplRule,
                                    onStartEdit = settingsViewModel::startEditNplRule,
                                    onCancelEdit = settingsViewModel::cancelNplRuleEdit,
                                    onUpdateDraft = settingsViewModel::updateEditingNplRule,
                                    onSaveDraft = settingsViewModel::saveEditingNplRule,
                                    onToggleActive = settingsViewModel::toggleNplRuleActive,
                                    onDeleteRule = settingsViewModel::deleteNplRule,
                                    onExportConfigCsv = settingsViewModel::exportNplConfigCsv,
                                    onOpenTargetSetting = { settingsViewModel.openModule(SettingModule.TARGET) }
                                )

                                SettingModule.MUST_HAVE -> MustHaveSettingScreen(
                                    settingsState = settingsState,
                                    onBack = { settingsViewModel.openModule(null) },
                                    onStartCreate = settingsViewModel::startCreateMustHaveRule,
                                    onStartEdit = settingsViewModel::startEditMustHaveRule,
                                    onCancelEdit = settingsViewModel::cancelMustHaveRuleEdit,
                                    onUpdateDraft = settingsViewModel::updateEditingMustHaveRule,
                                    onSaveDraft = settingsViewModel::saveEditingMustHaveRule,
                                    onToggleActive = settingsViewModel::toggleMustHaveRuleActive,
                                    onDeleteRule = settingsViewModel::deleteMustHaveRule,
                                    onExportConfigCsv = settingsViewModel::exportMustHaveConfigCsv
                                )

                                SettingModule.PRODUK_FOKUS -> FocusProductSettingScreen(
                                    settingsState = settingsState,
                                    onBack = { settingsViewModel.openModule(null) },
                                    onStartCreate = settingsViewModel::startCreateFocusRule,
                                    onStartEdit = settingsViewModel::startEditFocusRule,
                                    onCancelEdit = settingsViewModel::cancelFocusRuleEdit,
                                    onUpdateDraft = settingsViewModel::updateEditingFocusRule,
                                    onSaveDraft = settingsViewModel::saveEditingFocusRule,
                                    onToggleActive = settingsViewModel::toggleFocusRuleActive,
                                    onDeleteRule = settingsViewModel::deleteFocusRule,
                                    onExportConfigCsv = settingsViewModel::exportFocusConfigCsv,
                                    onOpenTargetSetting = { settingsViewModel.openModule(SettingModule.TARGET) }
                                )

                                SettingModule.PROGRAM_BERJALAN -> ProgramSettingScreen(
                                    settingsState = settingsState,
                                    onBack = { settingsViewModel.openModule(null) },
                                    onStartCreate = settingsViewModel::startCreateProgramRule,
                                    onStartEdit = settingsViewModel::startEditProgramRule,
                                    onCancelEdit = settingsViewModel::cancelProgramRuleEdit,
                                    onUpdateDraft = settingsViewModel::updateEditingProgramRule,
                                    onSaveDraft = settingsViewModel::saveEditingProgramRule,
                                    onToggleActive = settingsViewModel::toggleProgramRuleActive,
                                    onDeleteRule = settingsViewModel::deleteProgramRule,
                                    onExportConfigCsv = settingsViewModel::exportProgramConfigCsv
                                )

                                else -> SettingsHubScreen(
                                    settingsState = settingsState,
                                    themeMode = uiState.themeMode,
                                    onSelectThemeMode = viewModel::setThemeMode,
                                    onOpenModule = settingsViewModel::openModule,
                                    onSelectWorkWeekPattern = settingsViewModel::setWorkWeekPattern,
                                    onToggleHolidayDate = settingsViewModel::toggleHolidayDate,
                                    onAddHoliday = settingsViewModel::addHoliday,
                                    onRemoveHoliday = settingsViewModel::removeHoliday,
                                    onSaveDynamicHkPeriod = settingsViewModel::saveDynamicHkPeriod,
                                    onActivateDynamicHkPeriod = settingsViewModel::activateDynamicHkPeriod,
                                    onDeleteDynamicHkPeriod = settingsViewModel::deleteDynamicHkPeriod,
                                    onNavigateData = { viewModel.selectTab(AppTab.DATA) }
                                )
                            }
                        }

                        AppTab.INSIGHT -> if (uiState.isInitialLoading || uiState.isInsightsComputing || uiState.computingTabs.contains(AppTab.INSIGHT)) {
                            M245TableScreenSkeleton(subtitle = "Menyusun insight prioritas cabang…")
                        } else if (isSelectedInsightsPageVisible && selectedInsightRows.isNotEmpty()) {
                            SelectedInsightsSummaryPage(
                                selectedItems = selectedInsightRows,
                                onBack = { viewModel.setShowSelectedInsightsPage(false) },
                                onRemoveFromSelection = viewModel::toggleInsightSelection,
                                onJumpToTarget = { item ->
                                    viewModel.setShowSelectedInsightsPage(false)
                                    viewModel.clearInsightSelection()
                                    jumpToInsightTarget(item)
                                },
                                onShareWhatsApp = viewModel::shareSelectedInsightsBriefingWhatsApp,
                                onOpenBulkStatus = { viewModel.setShowBulkInsightStatusDialog(true) },
                                onExportCsv = viewModel::exportSelectedInsightsCsv
                            )
                        } else {
                            InsightScreen(
                                insights = uiState.insights,
                                summary = uiState.insightSummary,
                                hasSourceData = uiState.computed.totalRowCount > 0 || uiState.competitorSurveys.isNotEmpty(),
                                onInsightClick = viewModel::openInsightDetail,
                                onQuickToggleDone = viewModel::quickToggleInsightDone,
                                onQuickCycleStatus = viewModel::quickCycleInsightStatus,
                                onShareSingleWhatsApp = viewModel::shareSingleInsightWhatsApp,
                                onSaveQuickInsightActivity = viewModel::saveQuickInsightDailyActivity,
                                onJumpToTarget = jumpToInsightTarget,
                                onShareBriefingWhatsApp = viewModel::shareInsightBriefingWhatsApp,
                                onExportCsv = viewModel::exportInsightsCsv,
                                onNavigateData = { viewModel.selectTab(AppTab.DATA) },
                                selectedInsightKeys = uiState.selectedInsightKeys,
                                onStartInsightSelection = viewModel::startInsightSelection,
                                onToggleInsightSelection = viewModel::toggleInsightSelection,
                                onClearInsightSelection = viewModel::clearInsightSelection,
                                onFilteredInsightsChange = { insightFilteredRows = it }
                            )
                        }

                        AppTab.SURVEY -> CompetitorSurveyScreen(
                            surveys = uiState.competitorSurveys,
                            summary = uiState.competitorSurveySummary,
                            onAddSurvey = { viewModel.openNewSurveyForm() },
                            onEditSurvey = viewModel::openEditSurveyForm,
                            onDeleteSurvey = viewModel::deleteCompetitorSurvey,
                            onShareSingleWhatsApp = viewModel::shareSingleSurveyWhatsApp,
                            onShareRecapWhatsApp = viewModel::shareSurveyRecapWhatsApp,
                            onExportCsv = viewModel::exportCompetitorSurveyCsv
                        )

                        AppTab.DAILY_ACTIVITY -> DailyActivityScreen(
                            activities = uiState.dailyActivities,
                            customCategories = uiState.dailyActivityCategories,
                            onAddActivity = viewModel::openNewDailyActivityForm,
                            onEditActivity = viewModel::openEditDailyActivityForm,
                            onDeleteActivity = viewModel::deleteDailyActivity,
                            onAddCustomCategory = { label, tone ->
                                viewModel.addCustomDailyActivityCategory(label, tone)
                            },
                            onDeleteCustomCategory = viewModel::deleteCustomDailyActivityCategory,
                            onQuickAutoShare = viewModel::quickAutoShareDailyActivity,
                            onShareToBoss = viewModel::openDailyActivityShare,
                            isSharing = uiState.isSharingDailyActivity
                        )

                        AppTab.MORNING_BRIEFING -> if (uiState.isInitialLoading || settingsState.isComputing || uiState.computingTabs.contains(AppTab.MORNING_BRIEFING)) {
                            M245DashboardSkeleton(
                                subtitle = "Menyusun Briefing Pagi & Evaluasi Sore…"
                            )
                        } else {
                            MorningBriefingScreen(
                                activeHubTab = uiState.dailyHubTab,
                                onSelectHubTab = viewModel::setDailyHubTab,
                                summary = morningBriefingSummary,
                                eveningSummary = eveningRecapSummary,
                                supervisorNote = uiState.morningBriefingNote,
                                sendingSalesman = uiState.morningBriefingSendingSalesman,
                                eveningNote = uiState.eveningRecapNote,
                                eveningOptions = uiState.eveningRecapOptions,
                                isSendingEveningRecap = uiState.isSendingEveningRecap,
                                onNoteChange = viewModel::setMorningBriefingNote,
                                onSelectSalesmanRayon = viewModel::setMorningBriefingSalesmanRayon,
                                onToggleSent = viewModel::toggleMorningBriefingSent,
                                onResetSentToday = viewModel::resetMorningBriefingSentToday,
                                onSendPosterPng = viewModel::sendMorningBriefingPoster,
                                onSendWhatsAppText = viewModel::sendMorningBriefingText,
                                onShareTeamRecap = viewModel::shareTeamMorningBriefingRecap,
                                onEveningNoteChange = viewModel::setEveningRecapNote,
                                onEveningOptionsChange = viewModel::setEveningRecapOptions,
                                onToggleEveningSentToday = viewModel::toggleEveningRecapSentToday,
                                onSendEveningPosterPng = { viewModel.sendEveningRecapPosterPng(eveningRecapSummary) },
                                onSendEveningWhatsAppText = { viewModel.sendEveningRecapWhatsAppText(eveningRecapSummary) },
                                onOpenDailyActivity = { viewModel.selectTab(AppTab.DAILY_ACTIVITY) },
                                onOpenStockCard = { viewModel.selectTab(AppTab.STOCK_CARD) },
                                onOpenCompetitorSurvey = { viewModel.selectTab(AppTab.SURVEY) },
                                onOpenOutletDetail = viewModel::openOutletDetail,
                                onOpenFilePicker = openDocumentPicker,
                                onLoadDemoData = viewModel::loadDemoData,
                                onBackToExecutive = { viewModel.selectTab(AppTab.OVERVIEW) }
                            )
                        }

                        AppTab.STOCK_CARD -> StockCardScreen(
                            cards = uiState.stockCards,
                            summary = uiState.stockCardSummary,
                            isExporting = uiState.isExportingStockCard,
                            onCreateCard = { viewModel.openCreateStockCard() },
                            onEditCard = viewModel::openEditStockCard,
                            onDeleteCard = viewModel::deleteStockCard,
                            onExportWhatsApp = viewModel::exportStockCardToWhatsApp
                        )

                        AppTab.DATA -> DataScreen(
                            uiState = uiState,
                            onOpenFilePicker = openDocumentPicker,
                            onCancelImport = viewModel::cancelActiveImport,
                            onExportParseErrorsCsv = viewModel::exportParseErrorsCsv,
                            onOpenProductImportPicker = openProductImportPicker,
                            onSaveProductMaster = viewModel::saveProductMaster,
                            onDeleteProductMaster = viewModel::deleteProductMaster,
                            onClearProductMaster = viewModel::clearProductMaster,
                            onOpenDbPicker = openDbPicker,
                            onExportDatabaseBackup = viewModel::exportDatabaseBackup,
                            onLoadDemoData = viewModel::loadDemoData,
                            onDeleteFile = viewModel::deleteFile,
                            onExportFilteredCsv = viewModel::exportFilteredTransactionsCsv,
                            onOptimizeDatabase = viewModel::optimizeDatabase,
                            onRebuildRollups = viewModel::rebuildDatabaseRollups,
                            onArchiveOldMonths = { viewModel.archiveOldPeriods(keepHotMonths = uiState.hotMonthsRetention) },
                            onChangeHotMonthsRetention = viewModel::setHotMonthsRetention,
                            onCheckIntegrity = viewModel::checkDatabaseIntegrity,
                            onArchiveSinglePeriod = viewModel::archiveSinglePeriod,
                            onDeletePeriodData = viewModel::deletePeriodData,
                            onResetDatabase = viewModel::resetDatabase
                        )
                    }
                }
            }

            if (showFloatingShare) {
                FloatingCenterShareOverlay(
                    activePageName = activePageName,
                    expanded = isShareMenuExpanded,
                    isSharing = uiState.isSharingReport,
                    onToggleExpanded = { isShareMenuExpanded = !isShareMenuExpanded },
                    onDismiss = { isShareMenuExpanded = false },
                    onSelectFormat = { format ->
                        isShareMenuExpanded = false
                        viewModel.shareActivePage(format, settingsState)
                    }
                )
            }
        }
    }

    // Overlays & Modal Sheets
    if (uiState.isFilterExpanded) {
        GlobalFilterBottomSheet(
            filterState = uiState.filterState,
            availableOptions = uiState.computed.availableOptions,
            presets = uiState.filterPresets,
            activePresetId = uiState.activePresetId,
            filteredRowCount = uiState.computed.filteredRowCount,
            totalRowCount = uiState.computed.totalRowCount,
            activeOutletCount = uiState.computed.outletRowsAktif.size,
            onQueryChange = viewModel::setSearchQuery,
            onDateRangeChange = viewModel::setDateRange,
            onApplyQuickDateRange = viewModel::applyQuickDateRange,
            onTransTypeChange = viewModel::setTransType,
            onOpenDimension = { dim -> viewModel.openDimensionFilter(dim, null) },
            onRemoveDimension = viewModel::removeGlobalDimension,
            onApplyPreset = viewModel::applyFilterPreset,
            onSavePreset = viewModel::saveFilterPreset,
            onDeletePreset = viewModel::deleteFilterPreset,
            onResetGlobal = viewModel::resetGlobalFiltersOnly,
            rayonAuditReport = uiState.rayonAuditReport,
            onOpenRayonAudit = {
                viewModel.setFilterSheetVisible(false)
                viewModel.setShowRayonAudit(true)
            },
            onDismiss = { viewModel.setFilterSheetVisible(false) }
        )
    }

    uiState.dimensionPickerRequest?.let { req ->
        val dim = req.dimension
        val options = uiState.computed.availableOptions[dim].orEmpty()
        val initial = if (req.localScope != null) {
            uiState.localFilters[req.localScope]?.selections?.get(dim).orEmpty()
        } else {
            uiState.filterState.selections[dim].orEmpty()
        }
        DimensionMultiSelectSheet(
            dimension = dim,
            options = options,
            initialSelected = initial,
            scopeLabel = req.localScope?.label,
            onApply = { selected -> viewModel.updateDimensionSelection(dim, selected, req.localScope) },
            onDismiss = { viewModel.openDimensionFilter(null, null) }
        )
    }

    if (uiState.showMonthPicker) {
        MonthPickerDialog(
            allMonths = uiState.computed.allMonths,
            selectedMonths = uiState.filterState.activeMonths,
            onApply = viewModel::applyActiveMonths,
            onDismiss = { viewModel.setShowMonthPicker(false) }
        )
    }

    uiState.dbImportInspection?.let { inspection ->
        ImportDbSheet(
            inspection = inspection,
            isImporting = uiState.isImporting,
            onConfirmImport = { mode, categories ->
                viewModel.executeDatabaseImport(mode, categories)
            },
            onDismiss = viewModel::dismissDbImportInspection
        )
    }

    uiState.pendingShareBatch?.let { shareBatch ->
        ShareReceiverSheet(
            batch = shareBatch,
            onChangeTarget = viewModel::updateStagedShareTarget,
            onRemoveItem = viewModel::removeStagedShareItem,
            onConfirmDataImport = viewModel::confirmStagedShareDataImport,
            onRouteToDailyActivity = viewModel::routeStagedShareToDailyActivity,
            onRouteToCompetitorSurvey = viewModel::routeStagedShareToCompetitorSurvey,
            onRouteToOutletNote = viewModel::routeStagedShareToOutletNote,
            onDismiss = viewModel::dismissPendingShareBatch
        )
    }

    uiState.sharedOutletNoteDraft?.let { noteDraft ->
        SharedOutletNotePickerDialog(
            initialNote = noteDraft.noteText,
            outlets = uiState.computed.outletRowsSemua,
            onDismiss = viewModel::dismissSharedOutletNoteDraft,
            onSave = { row, status, isPriority, note, alsoLogDaily ->
                viewModel.saveQuickOutletAction(row, status, isPriority, note, alsoLogDaily)
                viewModel.dismissSharedOutletNoteDraft()
            }
        )
    }

    if (uiState.showShareReport) {
        ShareReportSheet(
            uiState = uiState,
            executiveSummary = settingsState.executiveSummary,
            isSharing = uiState.isSharingReport,
            onShare = { config ->
                viewModel.shareReport(config, settingsState.executiveSummary)
            },
            onCopiedMessage = viewModel::notifyMessage,
            onDismiss = { viewModel.setShowShareReport(false) }
        )
    }

    if (uiState.showSalesmanReport) {
        SalesmanReportSheet(
            uiState = uiState,
            initialSalesman = uiState.salesmanReportTarget,
            executiveSummary = settingsState.executiveSummary,
            getRayonsForSalesman = viewModel::getAvailableRayonsForSalesman,
            buildDailyTargetPreview = { salesmanName, rayonFilter ->
                viewModel.buildSalesmanDailyTargetPreview(
                    salesmanName = salesmanName,
                    rayonFilter = rayonFilter,
                    executiveSummary = settingsState.executiveSummary
                )
            },
            buildPayload = { config ->
                viewModel.buildSalesmanReportPayload(config, settingsState.executiveSummary)
            },
            isExporting = uiState.isExportingSalesmanReport,
            onExport = { config ->
                viewModel.exportSalesmanReport(config, settingsState.executiveSummary)
            },
            onDeleteLog = viewModel::deleteSalesmanReportLog,
            onCopiedMessage = viewModel::notifyMessage,
            onDismiss = viewModel::closeSalesmanReport
        )
    }

    if (uiState.showRayonAudit) {
        RayonAuditSheet(
            report = uiState.rayonAuditReport,
            aliases = uiState.rayonAliases,
            activeSelectedRayons = uiState.filterState.selections[FilterDimension.RAYON].orEmpty(),
            onApplyRayonFilter = viewModel::applySingleRayonFilter,
            onSaveAlias = viewModel::saveRayonAlias,
            onDeleteAlias = viewModel::deleteRayonAlias,
            onExportAuditCsv = viewModel::exportRayonAuditCsv,
            onDismiss = { viewModel.setShowRayonAudit(false) }
        )
    }

    if (uiState.showDailyActivityForm) {
        val salesmanOptions = remember(uiState.computed.availableOptions) {
            uiState.computed.availableOptions[FilterDimension.SALESMAN].orEmpty()
        }
        val rayonOptions = remember(uiState.computed.availableOptions) {
            uiState.computed.availableOptions[FilterDimension.RAYON].orEmpty()
        }
        val productOptions = remember(
            uiState.computed.availableOptions,
            uiState.computed.productTable,
            settingsState.catalog.products,
            uiState.productMasterList
        ) {
            (
                uiState.productMasterList.map { it.productName } +
                    uiState.computed.availableOptions[FilterDimension.PRODUK].orEmpty() +
                    uiState.computed.productTable.map { it.product } +
                    settingsState.catalog.products.map { it.name }
                )
                .map { it.trim() }
                .filter { it.isNotBlank() && it != "—" }
                .distinctBy { it.lowercase(java.util.Locale.ROOT) }
                .sorted()
        }
        DailyActivityFormSheet(
            editingActivity = uiState.editingDailyActivity,
            prefillCategoryCode = uiState.dailyActivityPrefillCategory,
            prefill = uiState.dailyActivityPrefill,
            customCategories = uiState.dailyActivityCategories,
            salesmanOptions = salesmanOptions,
            outletOptions = uiState.computed.outletRowsSemua,
            rayonOptions = rayonOptions,
            productOptions = productOptions,
            onCreateCameraTarget = viewModel::createDailyActivityCameraTarget,
            onImportGalleryPhotos = viewModel::importDailyActivityGalleryPhotos,
            onFinalizeCameraPhoto = viewModel::finalizeDailyActivityCameraPhoto,
            onAddCustomCategory = viewModel::addCustomDailyActivityCategory,
            onPhotoMessage = viewModel::notifyMessage,
            onSave = viewModel::saveDailyActivity,
            onSaveAndShare = viewModel::saveAndQuickShareDailyActivity,
            onDismiss = viewModel::closeDailyActivityForm
        )
    }

    if (uiState.showStockCardForm) {
        val fallbackProductNames = remember(
            uiState.computed.availableOptions,
            uiState.computed.productTable,
            settingsState.catalog.products
        ) {
            (
                uiState.computed.availableOptions[FilterDimension.PRODUK].orEmpty() +
                    uiState.computed.productTable.map { it.product } +
                    settingsState.catalog.products.map { it.name }
                )
                .map { it.trim() }
                .filter { it.isNotBlank() && it != "—" }
                .distinctBy { it.lowercase(java.util.Locale.ROOT) }
                .sorted()
        }
        StockCardFormSheet(
            editingCard = uiState.editingStockCard,
            prefill = uiState.stockCardPrefill,
            outletOptions = uiState.computed.outletRowsSemua,
            productMaster = uiState.productMasterList,
            skuRecencyCatalog = uiState.skuRecencyCatalog,
            fallbackProductNames = fallbackProductNames,
            onResolveSalesmanCoverage = viewModel::resolveSalesmanDivisionCoverage,
            onComputeSuggestedItems = viewModel::computeSuggestedStockItems,
            onEnrichManualSku = viewModel::enrichManualStockItem,
            onCreateCameraTarget = viewModel::createStockCardCameraTarget,
            onFinalizeCameraPhoto = viewModel::finalizeStockCardCameraPhoto,
            onImportGalleryPhotos = viewModel::importStockCardGalleryPhotos,
            onMessage = viewModel::notifyMessage,
            onSave = viewModel::saveStockCard,
            onDismiss = viewModel::dismissStockCardForm
        )
    }

    if (uiState.showDailyActivityShare) {
        DailyActivityShareSheet(
            activities = uiState.dailyActivityShareList,
            dateScopeLabel = uiState.dailyActivityShareScopeLabel,
            singleActivityId = uiState.dailyActivityShareSingleId,
            isSharing = uiState.isSharingDailyActivity,
            onShare = viewModel::shareDailyActivityReport,
            onCopiedMessage = viewModel::notifyMessage,
            onDismiss = viewModel::closeDailyActivityShare
        )
    }

    uiState.selectedOutletProfile?.let { profile ->
        val outletSurveyCount = remember(uiState.competitorSurveys, profile.key, profile.name) {
            uiState.competitorSurveys.count {
                (it.outletKey.isNotBlank() && it.outletKey == profile.key) ||
                    it.outletName.equals(profile.name, ignoreCase = true)
            }
        }
        val outletStockCardCount = remember(uiState.stockCards, profile.key, profile.name) {
            uiState.stockCards.count {
                (it.outletKey.isNotBlank() && it.outletKey == profile.key) ||
                    it.outletName.equals(profile.name, ignoreCase = true)
            }
        }
        OutletProfileSheet(
            profile = profile,
            followUp = uiState.outletFollowUps[profile.key],
            onTogglePriority = { viewModel.toggleSelectedOutletPriority(profile) },
            onSaveFollowUp = { status, isPriority, note, nextVisitDate ->
                viewModel.saveOutletFollowUp(profile, status, isPriority, note, nextVisitDate)
            },
            onShareWhatsApp = { viewModel.shareSingleOutletWhatsApp(profile) },
            onFilterDashboard = { viewModel.applyOutletQueryFilter(profile.name) },
            surveyCount = outletSurveyCount,
            onOpenCompetitorSurvey = {
                viewModel.closeOutletProfile()
                viewModel.openNewSurveyForm(
                    CompetitorSurveyPrefill(
                        outletKey = profile.key,
                        outletNo = profile.outletNo,
                        outletName = profile.name,
                        salesman = profile.salesman,
                        rayon = profile.rayon,
                        kabupaten = profile.kabupaten
                    )
                )
            },
            stockCardCount = outletStockCardCount,
            onOpenStockCard = {
                viewModel.closeOutletProfile()
                viewModel.openCreateStockCard(
                    StockCardPrefill(
                        outletKey = profile.key,
                        outletNo = profile.outletNo,
                        outletName = profile.name,
                        outletType = profile.tipe,
                        salesman = profile.salesman,
                        rayon = profile.rayon,
                        kabupaten = profile.kabupaten
                    )
                )
            },
            onDismiss = viewModel::closeOutletProfile
        )
    }

    uiState.selectedSkuProfile?.let { detail ->
        SkuProfileDetailSheet(
            detail = detail,
            onDismiss = viewModel::closeSkuProfile,
            onShareWhatsApp = { viewModel.shareSkuTargetWhatsApp(detail) },
            onFilterProduct = {
                viewModel.closeSkuProfile()
                viewModel.applyEntityDetailAsFilter(FilterDimension.PRODUK, detail.row.product)
            },
            onOpenOutlet = { outletKey ->
                viewModel.closeSkuProfile()
                viewModel.openOutletDetail(outletKey)
            }
        )
    }

    uiState.selectedSalesmanProfile?.let { detail ->
        SalesmanProfileDetailSheet(
            detail = detail,
            onDismiss = viewModel::closeSalesmanProfile,
            onShareBriefing = { mode -> viewModel.shareSalesmanBriefingWhatsApp(detail, mode) },
            onOpenFormalReport = {
                viewModel.closeSalesmanProfile()
                viewModel.openSalesmanReport(detail.salesman)
            },
            onFilterSalesman = {
                viewModel.closeSalesmanProfile()
                viewModel.applyEntityDetailAsFilter(FilterDimension.SALESMAN, detail.salesman)
            },
            onOpenOutlet = { outletKey ->
                viewModel.closeSalesmanProfile()
                viewModel.openOutletDetail(outletKey)
            }
        )
    }

    if (uiState.showSurveyForm) {
        val recentBrands = remember(uiState.competitorSurveys) {
            uiState.competitorSurveys.map { it.competitorBrand.trim() }.filter { it.isNotEmpty() }.distinct()
        }
        val ownProductOptions = remember(uiState.computed.productTable) {
            uiState.computed.productTable.map { it.product }.distinct()
        }
        CompetitorSurveyFormSheet(
            editingSurvey = uiState.editingSurvey,
            prefill = uiState.surveyPrefill,
            outletOptions = uiState.computed.outletRowsSemua,
            ownProductOptions = ownProductOptions,
            recentBrands = recentBrands,
            onCreateCameraTarget = viewModel::createCameraPhotoTarget,
            onImportGalleryPhoto = viewModel::importSurveyGalleryPhoto,
            onFinalizeCameraPhoto = viewModel::finalizeSurveyCameraPhoto,
            onPhotoMessage = viewModel::notifyMessage,
            onSave = viewModel::saveCompetitorSurvey,
            onDismiss = viewModel::dismissSurveyForm
        )
    }

    uiState.selectedInsight?.let { insight ->
        InsightActionSheet(
            item = insight,
            onSaveAction = { status, note ->
                viewModel.saveInsightAction(insight, status, note)
            },
            onJumpToTarget = { jumpToInsightTarget(insight) },
            onShareWhatsApp = { viewModel.shareSingleInsightWhatsApp(insight) },
            onDismiss = viewModel::closeInsightDetail
        )
    }

    uiState.entityDetail?.let { detail ->
        val isKnownDimOption = uiState.computed.availableOptions[detail.dimension]
            ?.contains(detail.value) == true
        EntityDetailBottomSheet(
            detail = detail,
            onFilterToEntity = {
                if (isKnownDimOption) {
                    viewModel.applyEntityDetailAsFilter(detail.dimension, detail.value)
                } else {
                    viewModel.applyOutletQueryFilter(detail.value)
                }
            },
            onOpenSalesmanReport = { salesmanName ->
                viewModel.openSalesmanReport(salesmanName)
            },
            onDismiss = viewModel::closeEntityDetail
        )
    }

    if (uiState.showBulkOutletStatusDialog && selectedOutletRows.isNotEmpty()) {
        BulkOutletStatusDialog(
            selectedCount = selectedOutletRows.size,
            onDismiss = { viewModel.setShowBulkOutletStatusDialog(false) },
            onApply = { status, isPriority, note ->
                viewModel.applyBulkOutletFollowUp(
                    rows = selectedOutletRows,
                    status = status,
                    isPriority = isPriority,
                    note = note
                )
            }
        )
    }

    if (uiState.showBulkInsightStatusDialog && selectedInsightRows.isNotEmpty()) {
        BulkInsightStatusDialog(
            selectedCount = selectedInsightRows.size,
            onDismiss = { viewModel.setShowBulkInsightStatusDialog(false) },
            onApply = { status, note ->
                viewModel.bulkUpdateInsightStatus(
                    items = selectedInsightRows,
                    status = status,
                    note = note
                )
            }
        )
    }
    }
}

@Composable
private fun OutletSelectionTopBar(
    selectedCount: Int,
    visibleCount: Int,
    allVisibleSelected: Boolean,
    isSharingMissionImages: Boolean,
    onClearSelection: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onShareMissionImages: () -> Unit,
    onExportCsv: () -> Unit,
    onOpenBulkStatus: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onOpenSelectedSummaryPage: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("outlet_selection_topbar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onClearSelection,
                modifier = Modifier.testTag("outlet_selection_close_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Batalkan multi-select outlet",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$selectedCount outlet dipilih",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Ketuk titik 3 di kanan atas untuk aksi & ringkasan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("outlet_selection_more_menu_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Menu aksi outlet terpilih",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.testTag("outlet_selection_overflow_menu")
                ) {
                    DropdownMenuItem(
                        text = { Text("Share WA (Teks Follow-Up)") },
                        leadingIcon = {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onShareWhatsApp()
                        },
                        modifier = Modifier.testTag("outlet_menu_share_wa")
                    )
                    DropdownMenuItem(
                        text = {
                            Text(if (isSharingMissionImages) "Merender Gambar Misi…" else "Share Gambar Misi (PNG)")
                        },
                        enabled = !isSharingMissionImages,
                        leadingIcon = {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onShareMissionImages()
                        },
                        modifier = Modifier.testTag("outlet_menu_share_png")
                    )
                    DropdownMenuItem(
                        text = { Text("Export CSV Terpilih") },
                        leadingIcon = {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onExportCsv()
                        },
                        modifier = Modifier.testTag("outlet_menu_export_csv")
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Tandai Prioritas / Status Massal") },
                        leadingIcon = {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenBulkStatus()
                        },
                        modifier = Modifier.testTag("outlet_menu_bulk_status")
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (allVisibleSelected) {
                                    "Batalkan Semua Pilihan"
                                } else {
                                    "Pilih Semua ($visibleCount outlet)"
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (allVisibleSelected) Icons.Default.Deselect else Icons.Default.SelectAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleSelectAll()
                        },
                        modifier = Modifier.testTag("outlet_menu_select_all_toggle")
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Halaman Ringkasan Outlet Terpilih",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.ListAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenSelectedSummaryPage()
                        },
                        modifier = Modifier.testTag("outlet_menu_open_summary_page")
                    )
                }
            }
        }
    }
}

@Composable
private fun SalesmanSelectionTopBar(
    selectedCount: Int,
    visibleCount: Int,
    allVisibleSelected: Boolean,
    onClearSelection: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onOpenComparisonPage: () -> Unit,
    onExportCsv: () -> Unit,
    onToggleSelectAll: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("salesman_selection_topbar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onClearSelection,
                modifier = Modifier.testTag("salesman_selection_close_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Batalkan multi-select salesman",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$selectedCount salesman dipilih",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Ketuk titik 3 di kanan atas untuk share & bandingkan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("salesman_selection_more_menu_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Menu aksi salesman terpilih",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.testTag("salesman_selection_overflow_menu")
                ) {
                    DropdownMenuItem(
                        text = { Text("Share WA Rekap & Coaching") },
                        leadingIcon = {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onShareWhatsApp()
                        },
                        modifier = Modifier.testTag("salesman_menu_share_wa")
                    )
                    DropdownMenuItem(
                        text = { Text("Export CSV Salesman Terpilih") },
                        leadingIcon = {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onExportCsv()
                        },
                        modifier = Modifier.testTag("salesman_menu_export_csv")
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (allVisibleSelected) {
                                    "Batalkan Semua Pilihan"
                                } else {
                                    "Pilih Semua ($visibleCount salesman)"
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (allVisibleSelected) Icons.Default.Deselect else Icons.Default.SelectAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleSelectAll()
                        },
                        modifier = Modifier.testTag("salesman_menu_select_all_toggle")
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Halaman Perbandingan Terpilih",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.ListAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenComparisonPage()
                        },
                        modifier = Modifier.testTag("salesman_menu_open_compare_page")
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductSelectionTopBar(
    selectedCount: Int,
    visibleCount: Int,
    allVisibleSelected: Boolean,
    onClearSelection: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onOpenSummaryPage: () -> Unit,
    onExportCsv: () -> Unit,
    onToggleSelectAll: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_selection_topbar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onClearSelection,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("product_selection_close_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Batalkan pilihan SKU",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$selectedCount SKU dipilih",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Ketuk titik 3 untuk paket dorongan & ringkasan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("product_selection_more_btn")
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Menu aksi SKU terpilih",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.testTag("product_selection_overflow_menu")
                ) {
                    DropdownMenuItem(
                        text = { Text("Share WA Paket Dorongan SKU") },
                        leadingIcon = {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onShareWhatsApp()
                        },
                        modifier = Modifier.testTag("product_menu_share_wa")
                    )
                    DropdownMenuItem(
                        text = { Text("Export CSV SKU Terpilih") },
                        leadingIcon = {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onExportCsv()
                        },
                        modifier = Modifier.testTag("product_menu_export_csv")
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (allVisibleSelected) {
                                    "Batalkan Semua Pilihan"
                                } else {
                                    "Pilih Semua ($visibleCount SKU)"
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (allVisibleSelected) Icons.Default.Deselect else Icons.Default.SelectAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleSelectAll()
                        },
                        modifier = Modifier.testTag("product_menu_select_all_toggle")
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Halaman Ringkasan SKU Terpilih",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.ListAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenSummaryPage()
                        },
                        modifier = Modifier.testTag("product_menu_open_summary_page")
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightSelectionTopBar(
    selectedCount: Int,
    visibleCount: Int,
    allVisibleSelected: Boolean,
    onClearSelection: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onOpenBulkStatus: () -> Unit,
    onExportCsv: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onOpenSummaryPage: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("insight_selection_topbar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onClearSelection,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("insight_selection_close_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Batalkan pilihan insight",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$selectedCount insight dipilih",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Ketuk titik 3 untuk briefing WA & status massal",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("insight_selection_more_btn")
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Menu aksi insight terpilih",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.testTag("insight_selection_overflow_menu")
                ) {
                    DropdownMenuItem(
                        text = { Text("Share WA Briefing Terpilih") },
                        leadingIcon = {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onShareWhatsApp()
                        },
                        modifier = Modifier.testTag("insight_menu_share_wa")
                    )
                    DropdownMenuItem(
                        text = { Text("Ubah Status Massal") },
                        leadingIcon = {
                            Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenBulkStatus()
                        },
                        modifier = Modifier.testTag("insight_menu_bulk_status")
                    )
                    DropdownMenuItem(
                        text = { Text("Export CSV Insight Terpilih") },
                        leadingIcon = {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onExportCsv()
                        },
                        modifier = Modifier.testTag("insight_menu_export_csv")
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (allVisibleSelected) {
                                    "Batalkan Semua Pilihan"
                                } else {
                                    "Pilih Semua ($visibleCount insight)"
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (allVisibleSelected) Icons.Default.Deselect else Icons.Default.SelectAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleSelectAll()
                        },
                        modifier = Modifier.testTag("insight_menu_select_all_toggle")
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Halaman Ringkasan Insight Terpilih",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.ListAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenSummaryPage()
                        },
                        modifier = Modifier.testTag("insight_menu_open_summary_page")
                    )
                }
            }
        }
    }
}

@Composable
private fun M245TopBar(
    uiState: DashboardUiState,
    currentLocalFilterCount: Int,
    onOpenDrawer: () -> Unit,
    onOpenMonthPicker: () -> Unit,
    onToggleFilter: () -> Unit
) {
    val bi = LocalBiColors.current
    val filterCount = uiState.filterState.activeFilterCount + currentLocalFilterCount
    val hasMonths = uiState.computed.allMonths.isNotEmpty()
    val isFilterActive = uiState.isFilterExpanded || filterCount > 0
    val hasCriticalAlert = uiState.insightSummary.criticalCount > 0

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("topbar_drawer_menu_button")
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        BadgedBox(
                            badge = {
                                if (hasCriticalAlert) {
                                    Badge(containerColor = bi.negative)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = stringResource(R.string.action_open_drawer),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val topTitle = when {
                        uiState.activeTab == AppTab.PENGATURAN -> "Pengaturan"
                        uiState.activeTab == AppTab.OVERVIEW && uiState.homeSubTab == HomeSubTab.EXECUTIVE -> "Executive"
                        uiState.activeTab == AppTab.OVERVIEW -> "Overview"
                        else -> uiState.activeTab.label
                    }
                    Text(
                        text = topTitle,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.computed.totalRowCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(bi.positive)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = M245Formatters.fmtInt(uiState.computed.filteredRowCount),
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                val topSubtitle = when {
                    uiState.activeTab == AppTab.OVERVIEW && uiState.homeSubTab == HomeSubTab.EXECUTIVE ->
                        "Target & pencapaian otomatis"
                    uiState.activeTab == AppTab.OVERVIEW ->
                        "Operasional & tren penjualan"
                    else -> uiState.activeTab.subtitle
                }
                Text(
                    text = topSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // TopBar period picker only shown on screens that do NOT already render QuickMonthPillStrip
            val hasQuickPeriodStrip = uiState.activeTab in setOf(
                AppTab.OVERVIEW,
                AppTab.OUTLET,
                AppTab.SALESMAN,
                AppTab.PRODUK,
                AppTab.INSIGHT,
                AppTab.MORNING_BRIEFING
            )
            if (hasMonths && !hasQuickPeriodStrip && uiState.activeTab != AppTab.PENGATURAN && uiState.activeTab != AppTab.DATA && uiState.activeTab != AppTab.SURVEY && uiState.activeTab != AppTab.STOCK_CARD) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenMonthPicker)
                        .testTag("topbar_month_picker_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, bi.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = stringResource(R.string.action_pick_month),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${uiState.filterState.activeMonths.size}/${uiState.computed.allMonths.size}",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onToggleFilter,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("topbar_filter_toggle_button")
            ) {
                Surface(
                    color = if (isFilterActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        BadgedBox(
                            badge = {
                                if (filterCount > 0) {
                                    Badge {
                                        Text(filterCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = stringResource(R.string.action_filter),
                                tint = if (isFilterActive) {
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
        }
    }
}

@Composable
private fun HomeSubTabSwitcherBar(
    selected: HomeSubTab,
    activeTargetCount: Int,
    onSelect: (HomeSubTab) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HomeSubTab.entries.forEach { tab ->
                    val isSelected = tab == selected
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = if (isSelected) 1.5.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(tab) }
                            .testTag("home_subtab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (tab == HomeSubTab.EXECUTIVE) Icons.Default.TrackChanges else Icons.Default.Dashboard,
                                contentDescription = tab.label,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (tab == HomeSubTab.EXECUTIVE && activeTargetCount > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    },
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = activeTargetCount.toString(),
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
