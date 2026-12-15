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
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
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
import com.example.domain.DashboardUiState
import com.example.domain.FilterDimension
import com.example.domain.FilterScope
import com.example.domain.HomeSubTab
import com.example.domain.InsightTarget
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.OutletTab
import com.example.domain.StockCardPrefill
import com.example.domain.TransTypeFilter
import com.example.domain.settings.SettingModule
import com.example.ui.components.ActiveFilterBar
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
import com.example.ui.components.ShareReportSheet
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
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.state.collectAsStateWithLifecycle()
    val settingsSnackbar by settingsViewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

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
            AppTab.INSIGHT
        )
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
    val activePageName = remember(uiState.activeTab, uiState.homeSubTab, uiState.outletTab, settingsState.activeModule) {
        ActivePageExportEngine.activePageDisplayName(uiState, settingsState.activeModule)
    }
    val showFloatingShare = !(uiState.activeTab == AppTab.PENGATURAN && settingsState.hasActiveEditor)

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isShareMenuExpanded,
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
                    Column {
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
                        if (showQuickMonthStrip) {
                            QuickMonthPillStrip(
                                allMonths = uiState.computed.allMonths,
                                activeMonths = uiState.filterState.activeMonths,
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
                        AnimatedVisibility(visible = showActiveFilterStrip) {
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
                                        onExportExecutiveCsv = settingsViewModel::exportExecutiveAchievementCsv,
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
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        AppTab.OUTLET -> if (uiState.isInitialLoading || uiState.computingTabs.contains(AppTab.OUTLET)) {
                            M245TableScreenSkeleton(subtitle = "Menyiapkan daftar Outlet & 5W/13W…")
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
                                onOpenFilePicker = openDocumentPicker,
                                onLoadDemoData = viewModel::loadDemoData
                            )
                        }

                        AppTab.SALESMAN -> if (uiState.isInitialLoading || uiState.computingTabs.contains(AppTab.SALESMAN)) {
                            M245TableScreenSkeleton(subtitle = "Menyiapkan performa tim Salesman…")
                        } else {
                            SalesmanScreen(
                                uiState = uiState,
                                onSalesmanTabChange = viewModel::setSalesmanTab,
                                onQuickFilterChange = viewModel::setSalesmanQuickFilter,
                                onToggleSort = viewModel::toggleSalesmanSort,
                                onSearchQueryChange = viewModel::setSalesmanSearchQuery,
                                onSalesmanClick = viewModel::openSalesmanProfile,
                                onTeamDrillDown = viewModel::drillDownSalesmanTeamOrDivision,
                                onExportCsv = viewModel::exportSalesmanCsv,
                                onOpenSalesmanReport = viewModel::openSalesmanReport,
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
                        } else {
                            InsightScreen(
                                insights = uiState.insights,
                                summary = uiState.insightSummary,
                                hasSourceData = uiState.computed.totalRowCount > 0 || uiState.competitorSurveys.isNotEmpty(),
                                onInsightClick = viewModel::openInsightDetail,
                                onQuickToggleDone = viewModel::quickToggleInsightDone,
                                onJumpToTarget = jumpToInsightTarget,
                                onShareBriefingWhatsApp = viewModel::shareInsightBriefingWhatsApp,
                                onExportCsv = viewModel::exportInsightsCsv,
                                onNavigateData = { viewModel.selectTab(AppTab.DATA) }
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
                            onArchiveOldMonths = { viewModel.archiveOldPeriods(keepHotMonths = 4) },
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

            if (hasMonths && uiState.activeTab != AppTab.PENGATURAN && uiState.activeTab != AppTab.DATA && uiState.activeTab != AppTab.SURVEY && uiState.activeTab != AppTab.STOCK_CARD) {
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
