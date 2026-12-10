package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.TrackChanges
import com.example.R
import com.example.domain.AppTab
import com.example.domain.DashboardUiState
import com.example.domain.FilterScope
import com.example.domain.HomeSubTab
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.settings.SettingModule
import com.example.ui.components.DimensionMultiSelectSheet
import com.example.ui.components.EntityDetailBottomSheet
import com.example.ui.components.GlobalFilterPanel
import com.example.ui.components.MonthPickerDialog
import com.example.ui.components.QuickActionsSheet
import com.example.ui.screens.DataScreen
import com.example.ui.screens.ExecutiveDashboardScreen
import com.example.ui.screens.FocusProductSettingScreen
import com.example.ui.screens.IncentiveSettingScreen
import com.example.ui.screens.NplSettingScreen
import com.example.ui.screens.OutletScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.ProductScreen
import com.example.ui.screens.ProgramSettingScreen
import com.example.ui.screens.SalesmanScreen
import com.example.ui.screens.SettingsHubScreen
import com.example.ui.screens.TargetSettingScreen
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

private val COMPACT_BOTTOM_TABS = listOf(
    AppTab.OVERVIEW,
    AppTab.OUTLET,
    AppTab.SALESMAN,
    AppTab.PRODUK,
    AppTab.PENGATURAN
)

@Composable
fun M245App(
    viewModel: DashboardViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.state.collectAsStateWithLifecycle()
    val settingsSnackbar by settingsViewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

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

    val canHandleBack = (uiState.activeTab == AppTab.PENGATURAN && settingsState.activeModule != null) ||
        uiState.isFilterExpanded ||
        uiState.activeTab != AppTab.OVERVIEW

    BackHandler(enabled = canHandleBack) {
        when {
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column {
                    M245TopBar(
                        uiState = uiState,
                        showCompactDataButton = !useNavigationRail,
                        onOpenData = { viewModel.selectTab(AppTab.DATA) },
                        onOpenMonthPicker = { viewModel.setShowMonthPicker(true) },
                        onToggleFilter = { viewModel.toggleFilterBar() },
                        onOpenQuickActions = { viewModel.setShowQuickActions(true) }
                    )
                    if (uiState.isComputing) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                    }
                    AnimatedVisibility(visible = uiState.isFilterExpanded) {
                        GlobalFilterPanel(
                            filterState = uiState.filterState,
                            availableOptions = uiState.computed.availableOptions,
                            onQueryChange = viewModel::setSearchQuery,
                            onDateRangeChange = viewModel::setDateRange,
                            onTransTypeChange = viewModel::setTransType,
                            onOpenDimension = { dim -> viewModel.openDimensionFilter(dim, null) },
                            onResetFilters = viewModel::resetFilters
                        )
                    }
                    HorizontalDivider(color = LocalBiColors.current.borderSubtle)
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    M245BottomBar(
                        activeTab = uiState.activeTab,
                        onSelectTab = viewModel::selectTab
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    M245SideRail(
                        activeTab = uiState.activeTab,
                        onSelectTab = viewModel::selectTab
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (uiState.activeTab) {
                        AppTab.OVERVIEW -> Column(modifier = Modifier.fillMaxSize()) {
                            HomeSubTabSwitcherBar(
                                selected = uiState.homeSubTab,
                                activeTargetCount = settingsState.executiveSummary.totalCommercialActiveCount,
                                onSelect = viewModel::setHomeSubTab
                            )
                            HorizontalDivider(color = LocalBiColors.current.borderSubtle)
                            when (uiState.homeSubTab) {
                                HomeSubTab.EXECUTIVE -> ExecutiveDashboardScreen(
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
                                    onOpenFilePicker = openDocumentPicker,
                                    onLoadDemoData = viewModel::loadDemoData,
                                    modifier = Modifier.weight(1f)
                                )

                                HomeSubTab.OVERVIEW -> OverviewScreen(
                                    uiState = uiState,
                                    onOpenFilePicker = openDocumentPicker,
                                    onLoadDemoData = viewModel::loadDemoData,
                                    onPvmDimChange = viewModel::setPvmDim,
                                    onTrendMetricChange = viewModel::setTrendMetric,
                                    onTrendModeChange = viewModel::setTrendMode,
                                    onSalesmanChartTypeChange = viewModel::setSalesmanChartType,
                                    onOpenEntityDetail = viewModel::openEntityDetail,
                                    onOpenLocalDimension = { dim -> viewModel.openDimensionFilter(dim, FilterScope.OVERVIEW) },
                                    onResetLocalFilter = { viewModel.resetLocalFilter(FilterScope.OVERVIEW) },
                                    onNavigateTab = viewModel::selectTab,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        AppTab.OUTLET -> OutletScreen(
                            uiState = uiState,
                            onOutletTabChange = viewModel::setOutletTab,
                            onExportCsv = viewModel::exportOutletMonitoringCsv,
                            onOutletClick = viewModel::openOutletDetail,
                            onOpenLocalDimension = { dim -> viewModel.openDimensionFilter(dim, FilterScope.OUTLET) },
                            onResetLocalFilter = { viewModel.resetLocalFilter(FilterScope.OUTLET) },
                            onOpenFilePicker = openDocumentPicker,
                            onLoadDemoData = viewModel::loadDemoData
                        )

                        AppTab.SALESMAN -> SalesmanScreen(
                            uiState = uiState,
                            onExportCsv = viewModel::exportSalesmanCsv,
                            onOpenEntityDetail = viewModel::openEntityDetail,
                            onOpenLocalDimension = { dim -> viewModel.openDimensionFilter(dim, FilterScope.SALESMAN) },
                            onResetLocalFilter = { viewModel.resetLocalFilter(FilterScope.SALESMAN) },
                            onOpenFilePicker = openDocumentPicker,
                            onLoadDemoData = viewModel::loadDemoData
                        )

                        AppTab.PRODUK -> ProductScreen(
                            uiState = uiState,
                            onExportCsv = viewModel::exportProductCsv,
                            onOpenEntityDetail = viewModel::openEntityDetail,
                            onOpenLocalDimension = { dim -> viewModel.openDimensionFilter(dim, FilterScope.PRODUK) },
                            onResetLocalFilter = { viewModel.resetLocalFilter(FilterScope.PRODUK) },
                            onOpenFilePicker = openDocumentPicker,
                            onLoadDemoData = viewModel::loadDemoData
                        )

                        AppTab.PENGATURAN -> {
                            when (settingsState.activeModule) {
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
                                    onExportConfigCsv = settingsViewModel::exportTargetConfigCsv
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
                                    onExportConfigCsv = settingsViewModel::exportNplConfigCsv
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
                                    onExportConfigCsv = settingsViewModel::exportFocusConfigCsv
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
                                    onOpenModule = settingsViewModel::openModule,
                                    onSelectWorkWeekPattern = settingsViewModel::setWorkWeekPattern,
                                    onToggleHolidayDate = settingsViewModel::toggleHolidayDate,
                                    onAddHoliday = settingsViewModel::addHoliday,
                                    onRemoveHoliday = settingsViewModel::removeHoliday,
                                    onNavigateData = { viewModel.selectTab(AppTab.DATA) }
                                )
                            }
                        }

                        AppTab.DATA -> DataScreen(
                            uiState = uiState,
                            onOpenFilePicker = openDocumentPicker,
                            onLoadDemoData = viewModel::loadDemoData,
                            onDeleteFile = viewModel::deleteFile,
                            onExportFilteredCsv = viewModel::exportFilteredTransactionsCsv,
                            onResetDatabase = viewModel::resetDatabase
                        )
                    }
                }
            }
        }
    }

    // Overlays & Modal Sheets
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

    if (uiState.showQuickActions) {
        val hkSummaryLabel = "${uiState.workingDaysHk} HK/bln · ${uiState.hkConfig.pattern.shortLabel} · ${uiState.hkConfig.holidays.size} tgl merah"
        QuickActionsSheet(
            hasData = uiState.computed.totalRowCount > 0 || uiState.files.isNotEmpty(),
            hkSummaryLabel = hkSummaryLabel,
            onNavigateData = { viewModel.selectTab(AppTab.DATA) },
            onExportTransactions = viewModel::exportFilteredTransactionsCsv,
            onResetFilters = viewModel::resetFilters,
            onNavigateSettings = {
                settingsViewModel.openModule(null)
                viewModel.selectTab(AppTab.PENGATURAN)
            },
            onResetDatabase = viewModel::resetDatabase,
            onDismiss = { viewModel.setShowQuickActions(false) }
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
            onDismiss = viewModel::closeEntityDetail
        )
    }
}

@Composable
private fun M245TopBar(
    uiState: DashboardUiState,
    showCompactDataButton: Boolean,
    onOpenData: () -> Unit,
    onOpenMonthPicker: () -> Unit,
    onToggleFilter: () -> Unit,
    onOpenQuickActions: () -> Unit
) {
    val bi = LocalBiColors.current
    val filterCount = uiState.filterState.activeFilterCount
    val hasMonths = uiState.computed.allMonths.isNotEmpty()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "M2",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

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
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
                val topSubtitle = when {
                    uiState.activeTab == AppTab.OVERVIEW && uiState.homeSubTab == HomeSubTab.EXECUTIVE ->
                        "Ringkasan Target & Pencapaian otomatis"
                    uiState.activeTab == AppTab.OVERVIEW ->
                        "Ringkasan operasional & tren penjualan"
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

            if (hasMonths && uiState.activeTab != AppTab.PENGATURAN && uiState.activeTab != AppTab.DATA) {
                OutlinedButton(
                    onClick = onOpenMonthPicker,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("topbar_month_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = stringResource(R.string.action_pick_month),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${uiState.filterState.activeMonths.size}/${uiState.computed.allMonths.size}",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            if (showCompactDataButton) {
                IconButton(
                    onClick = onOpenData,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("topbar_data_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (uiState.files.isNotEmpty()) {
                                Badge {
                                    Text(uiState.files.size.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = stringResource(R.string.nav_data),
                            tint = if (uiState.activeTab == AppTab.DATA) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleFilter,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("topbar_filter_toggle_button")
            ) {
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
                        tint = if (uiState.isFilterExpanded || filterCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            IconButton(
                onClick = onOpenQuickActions,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("topbar_quick_actions_button")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.action_quick)
                )
            }
        }
    }
}

@Composable
private fun M245BottomBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    NavigationBar(
        windowInsets = WindowInsets.navigationBars,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        COMPACT_BOTTOM_TABS.forEach { tab ->
            val selected = tab == activeTab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = iconForTab(tab),
                        contentDescription = tab.label
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun M245SideRail(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxHeight()
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        AppTab.entries.forEach { tab ->
            NavigationRailItem(
                selected = tab == activeTab,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = iconForTab(tab),
                        contentDescription = tab.label
                    )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun HomeSubTabSwitcherBar(
    selected: HomeSubTab,
    activeTargetCount: Int,
    onSelect: (HomeSubTab) -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomeSubTab.entries.forEach { tab ->
                val isSelected = tab == selected
                Surface(
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else BorderStroke(1.dp, bi.borderSubtle),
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
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = activeTargetCount.toString(),
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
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

private fun iconForTab(tab: AppTab): ImageVector = when (tab) {
    AppTab.OVERVIEW -> Icons.Default.Dashboard
    AppTab.OUTLET -> Icons.Default.Storefront
    AppTab.SALESMAN -> Icons.Default.Badge
    AppTab.PRODUK -> Icons.Default.Inventory2
    AppTab.PENGATURAN -> Icons.Default.Tune
    AppTab.DATA -> Icons.Default.Storage
}
