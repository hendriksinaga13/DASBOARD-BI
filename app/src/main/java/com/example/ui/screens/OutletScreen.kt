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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TextButton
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
import com.example.domain.FilterScope
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.OutletDropRiskEngine
import com.example.domain.OutletFollowUpStatus
import com.example.domain.OutletHealthFilter
import com.example.domain.OutletHealthStatus
import com.example.domain.OutletMissionFilter
import com.example.domain.OutletMissionPosterRenderer
import com.example.domain.OutletMonitoringRow
import com.example.domain.OutletSortBy
import com.example.domain.OutletTab
import com.example.domain.OutletViewMode
import com.example.ui.components.EmptyDashboardState
import com.example.ui.components.LazyLoadMoreFooter
import com.example.ui.components.OutletDualRowCard
import com.example.ui.components.OutletMissionListHeaderBar
import com.example.ui.components.OutletSummaryCard
import com.example.ui.components.OutletTableHeader
import com.example.ui.components.OutletTotalFooterCard
import com.example.ui.components.OutletTotals
import com.example.ui.components.OutletUnifiedIndicatorCard
import com.example.ui.components.QuickOutletActionDialog
import com.example.ui.components.SegmentedSelector
import com.example.ui.components.rememberAutoInfiniteScroll
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import kotlin.math.roundToInt

@Composable
fun OutletScreen(
    uiState: DashboardUiState,
    onOutletTabChange: (OutletTab) -> Unit,
    onViewModeChange: (OutletViewMode) -> Unit,
    onSortByChange: (OutletSortBy) -> Unit,
    onHealthFilterChange: (OutletHealthFilter) -> Unit,
    onMissionFilterChange: (OutletMissionFilter) -> Unit,
    onCustomMissionRuleChange: (String?) -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onTogglePriority: (OutletMonitoringRow) -> Unit,
    onShareMissionImages: (List<OutletMonitoringRow>, Boolean) -> Unit,
    onShareFollowUpWhatsApp: (List<OutletMonitoringRow>) -> Unit,
    onExportCsv: (List<OutletMonitoringRow>) -> Unit,
    onOutletClick: (String) -> Unit,
    onOpenFilePicker: () -> Unit,
    onLoadDemoData: () -> Unit,
    onOpenLocalDimension: (FilterDimension) -> Unit,
    onResetLocalFilter: () -> Unit,
    onRemoveLocalDimension: (FilterDimension) -> Unit = {},
    onPromoteLocalToGlobal: () -> Unit = {},
    onOpenGlobalFilter: () -> Unit = {},
    onQuickWhatsAppOutlet: (OutletMonitoringRow) -> Unit = {},
    onSaveQuickOutletAction: (
        row: OutletMonitoringRow,
        status: OutletFollowUpStatus,
        isPriority: Boolean,
        note: String,
        alsoLogToDailyActivity: Boolean
    ) -> Unit = { _, _, _, _, _ -> },
    selectedOutletKeys: Set<String> = emptySet(),
    onStartOutletSelection: (String) -> Unit = {},
    onToggleOutletSelection: (String) -> Unit = {},
    onClearOutletSelection: () -> Unit = {},
    onFilteredRowsChange: (List<OutletMonitoringRow>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val computed = uiState.computed
    val kpi = computed.outletKpi
    val bi = LocalBiColors.current
    val localFilter = uiState.localFilters[FilterScope.OUTLET] ?: LocalFilterState()
    val followUps = uiState.outletFollowUps
    val isSelectionMode = selectedOutletKeys.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        onClearOutletSelection()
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

    val baseRows = when (uiState.outletTab) {
        OutletTab.AKTIF -> computed.outletRowsAktif
        OutletTab.BELUM -> computed.outletRowsBelum
        OutletTab.SEMUA -> computed.outletRowsSemua
    }

    val radarCounts = remember(baseRows, followUps) {
        OutletDropRiskEngine.computeRadarCounts(baseRows, followUps)
    }

    val riskByKey = remember(baseRows, followUps) {
        baseRows.associate { row -> row.key to OutletDropRiskEngine.assess(row, followUps[row.key]) }
    }

    val healthCounts = remember(baseRows, radarCounts, followUps) {
        OutletHealthCounts(
            drop30 = radarCounts.drop30Count,
            lama14h = radarCounts.dormant14dCount,
            tercapai = baseRows.count { it.healthStatus == OutletHealthStatus.TERCAPAI },
            timeGone = baseRows.count { it.healthStatus == OutletHealthStatus.TIME_GONE },
            diBawahTarget = baseRows.count { it.healthStatus == OutletHealthStatus.DI_BAWAH_TARGET },
            belumBeli = baseRows.count { it.healthStatus == OutletHealthStatus.BELUM_BELI },
            prioritas = baseRows.count { followUps[it.key]?.isPriority == true }
        )
    }

    val missionCounts = remember(baseRows) {
        OutletMissionCounts(
            anyGap = baseRows.count { it.mission.hasPendingMission },
            mhsGap = baseRows.count { it.mission.mustHave.hasGap },
            focusGap = baseRows.count { it.mission.focus.hasGap },
            nplGap = baseRows.count { it.mission.npl.hasGap },
            programGap = baseRows.count { it.mission.program.hasGap },
            hasAnyRules = baseRows.any { it.mission.hasAnyApplicable }
        )
    }

    val customMissionChipMeta = remember(baseRows) {
        val map = LinkedHashMap<String, Triple<String, String, Int>>() // ruleId -> (title, badge, gapCount)
        for (row in baseRows) {
            for (pillar in row.mission.customPillars) {
                if (!pillar.status.isApplicable) continue
                val prev = map[pillar.ruleId]
                val addGap = if (pillar.status.hasGap) 1 else 0
                map[pillar.ruleId] = if (prev == null) {
                    Triple(pillar.title, pillar.badge, addGap)
                } else {
                    prev.copy(third = prev.third + addGap)
                }
            }
        }
        map.entries.map { (id, info) -> Triple(id, info.first, info.third) }
    }

    val filteredAndSortedRows = remember(
        baseRows,
        riskByKey,
        uiState.outletHealthFilter,
        uiState.outletMissionFilter,
        uiState.selectedCustomMissionRuleId,
        uiState.outletSearchQuery,
        uiState.outletSortBy,
        followUps
    ) {
        val q = uiState.outletSearchQuery.trim()
        val filtered = baseRows.filter { row ->
            val risk = riskByKey[row.key]
            val matchHealth = when (uiState.outletHealthFilter) {
                OutletHealthFilter.ALL -> true
                OutletHealthFilter.DROP_30 -> risk?.isDrop30 == true
                OutletHealthFilter.LAMA_14H -> risk?.isDormant14d == true
                OutletHealthFilter.TERCAPAI -> row.healthStatus == OutletHealthStatus.TERCAPAI
                OutletHealthFilter.TIME_GONE -> row.healthStatus == OutletHealthStatus.TIME_GONE
                OutletHealthFilter.DI_BAWAH_TARGET -> row.healthStatus == OutletHealthStatus.DI_BAWAH_TARGET
                OutletHealthFilter.PRIORITAS -> followUps[row.key]?.isPriority == true
            }
            if (!matchHealth) return@filter false
            if (!row.mission.matchesFilter(uiState.outletMissionFilter)) return@filter false
            if (!row.mission.matchesCustomRuleGap(uiState.selectedCustomMissionRuleId)) return@filter false
            if (q.isEmpty()) return@filter true
            row.name.contains(q, ignoreCase = true) ||
                row.outletNo.contains(q, ignoreCase = true) ||
                row.salesman.contains(q, ignoreCase = true) ||
                row.rayon.contains(q, ignoreCase = true) ||
                row.kabupaten.contains(q, ignoreCase = true) ||
                row.tipe.contains(q, ignoreCase = true)
        }
        when (uiState.outletSortBy) {
            OutletSortBy.URGENCY_DESC -> filtered.sortedWith(
                compareByDescending<OutletMonitoringRow> { riskByKey[it.key]?.urgencyScore ?: 0 }
                    .thenBy { it.gapOms }
                    .thenByDescending { it.tgtOms }
            )
            OutletSortBy.OMSET_DESC -> filtered.sortedWith(
                compareByDescending<OutletMonitoringRow> { it.capaiOms }.thenByDescending { it.tgtOms }
            )
            OutletSortBy.GAP_WORST -> filtered.sortedWith(
                compareBy<OutletMonitoringRow> { it.gapOms }.thenByDescending { it.tgtOms }
            )
            OutletSortBy.TARGET_DESC -> filtered.sortedByDescending { it.tgtOms }
            OutletSortBy.LAST_ORDER_OLDEST -> filtered.sortedWith(
                compareBy<OutletMonitoringRow> { it.lastOrderDate.ifBlank { "9999-99-99" } }
                    .thenByDescending { it.tgtOms }
            )
            OutletSortBy.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
        }
    }

    var showShareMissionDialog by remember { mutableStateOf(false) }
    var shareOnlyPendingMission by remember { mutableStateOf(false) }
    var quickActionTarget by remember { mutableStateOf<Pair<OutletMonitoringRow, OutletFollowUpStatus>?>(null) }
    var isFilterPanelExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(filteredAndSortedRows) {
        onFilteredRowsChange(filteredAndSortedRows)
    }

    val activeExtraFilterCount = remember(
        uiState.outletMissionFilter,
        uiState.selectedCustomMissionRuleId,
        uiState.outletSortBy
    ) {
        var count = 0
        if (uiState.outletMissionFilter != OutletMissionFilter.ALL || uiState.selectedCustomMissionRuleId != null) count++
        if (uiState.outletSortBy != OutletSortBy.URGENCY_DESC) count++
        count
    }

    val activeIndicatorLabel = remember(
        uiState.outletTab,
        uiState.outletHealthFilter,
        uiState.outletMissionFilter,
        uiState.selectedCustomMissionRuleId,
        customMissionChipMeta
    ) {
        val parts = mutableListOf<String>()
        when (uiState.outletTab) {
            OutletTab.AKTIF -> parts.add("OA Aktif")
            OutletTab.BELUM -> parts.add("Belum Beli")
            OutletTab.SEMUA -> parts.add("Semua")
        }
        if (uiState.outletHealthFilter != OutletHealthFilter.ALL) {
            parts.add(uiState.outletHealthFilter.label)
        }
        if (uiState.selectedCustomMissionRuleId != null) {
            val customTitle = customMissionChipMeta.firstOrNull { it.first == uiState.selectedCustomMissionRuleId }?.second
            if (!customTitle.isNullOrBlank()) parts.add(customTitle)
        } else if (uiState.outletMissionFilter != OutletMissionFilter.ALL) {
            parts.add(uiState.outletMissionFilter.label)
        }
        parts.joinToString(" · ")
    }

    val listState = rememberLazyListState()
    val paging = rememberAutoInfiniteScroll(
        listState = listState,
        totalCount = filteredAndSortedRows.size,
        resetKey = listOf(
            uiState.outletTab,
            uiState.outletHealthFilter,
            uiState.outletMissionFilter,
            uiState.selectedCustomMissionRuleId,
            uiState.outletSearchQuery,
            uiState.outletSortBy,
            uiState.outletViewMode,
            filteredAndSortedRows.size
        ),
        initialPageSize = 35,
        pageSize = 35
    )

    val visibleRows = remember(filteredAndSortedRows, paging.visibleCount) {
        filteredAndSortedRows.take(paging.visibleCount)
    }
    val horizScroll = rememberScrollState()
    val totalWeeks = kotlin.math.max(1, (uiState.workingDaysHk / 6.0).roundToInt())

    val totals = remember(filteredAndSortedRows) {
        OutletTotals(
            avg5wOms = filteredAndSortedRows.sumOf { it.avg5wOms },
            avg13wOms = filteredAndSortedRows.sumOf { it.avg13wOms },
            avgLmOms = filteredAndSortedRows.sumOf { it.avgLmOms },
            tgtOms = filteredAndSortedRows.sumOf { it.tgtOms },
            capaiOms = filteredAndSortedRows.sumOf { it.capaiOms },
            gapOms = filteredAndSortedRows.sumOf { it.gapOms },
            avg5wCtn = filteredAndSortedRows.sumOf { it.avg5wCtn },
            avg13wCtn = filteredAndSortedRows.sumOf { it.avg13wCtn },
            avgLmCtn = filteredAndSortedRows.sumOf { it.avgLmCtn },
            tgtCtn = filteredAndSortedRows.sumOf { it.tgtCtn },
            capaiCtn = filteredAndSortedRows.sumOf { it.capaiCtn },
            gapCtn = filteredAndSortedRows.sumOf { it.gapCtn }
        )
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("outlet_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1 Kartu Indikator Toko Terpadu (putih bersih, setiap indikator dapat diklik)
        item(key = "outlet_unified_indicator") {
            OutletUnifiedIndicatorCard(
                kpi = kpi,
                benchmark = computed.outletBenchmark,
                radar = radarCounts,
                tercapaiCount = healthCounts.tercapai,
                timeGoneCount = healthCounts.timeGone,
                diBawahCount = healthCounts.diBawahTarget,
                priorityCount = healthCounts.prioritas,
                activeTab = uiState.outletTab,
                activeHealthFilter = uiState.outletHealthFilter,
                workingDaysHk = uiState.workingDaysHk,
                onSelectScopeAndFilter = { tab, health ->
                    onOutletTabChange(tab)
                    onHealthFilterChange(health)
                },
                onResetIndicators = {
                    onOutletTabChange(OutletTab.AKTIF)
                    onHealthFilterChange(OutletHealthFilter.ALL)
                    onMissionFilterChange(OutletMissionFilter.ALL)
                    onCustomMissionRuleChange(null)
                }
            )
        }

        // Bar Cari Ringkas + Tombol Filter & Urutkan yang Bisa Dilipat
        item(key = "outlet_controls") {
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
                            value = uiState.outletSearchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = {
                                Text(
                                    text = "Cari toko, no outlet, salesman…",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Cari outlet",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (uiState.outletSearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.testTag("outlet_search_clear_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Hapus pencarian",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("outlet_search_input")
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
                                .testTag("outlet_filter_collapse_toggle")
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
                                        contentDescription = "Buka atau tutup filter outlet",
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

                        IconButton(
                            onClick = {
                                val nextMode = if (uiState.outletViewMode == OutletViewMode.CARD) {
                                    OutletViewMode.TABLE
                                } else {
                                    OutletViewMode.CARD
                                }
                                onViewModeChange(nextMode)
                            },
                            modifier = Modifier.testTag("outlet_view_mode_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (uiState.outletViewMode == OutletViewMode.CARD) {
                                    Icons.Default.TableRows
                                } else {
                                    Icons.Default.ViewAgenda
                                },
                                contentDescription = if (uiState.outletViewMode == OutletViewMode.CARD) {
                                    "Ubah ke tampilan tabel"
                                } else {
                                    "Ubah ke tampilan kartu"
                                },
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = isFilterPanelExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.75f))

                            // Aktif / Belum / Semua Tabs
                            SegmentedSelector(
                                options = OutletTab.entries,
                                selected = uiState.outletTab,
                                labelOf = { tab ->
                                    when (tab) {
                                        OutletTab.AKTIF -> "Aktif (${computed.outletRowsAktif.size})"
                                        OutletTab.BELUM -> "Belum (${computed.outletRowsBelum.size})"
                                        OutletTab.SEMUA -> "Semua (${computed.outletRowsSemua.size})"
                                    }
                                },
                                onSelect = onOutletTabChange
                            )

                            // Commercial Mission Filter Chips (MHS · Fokus · NPL · Program · KPI Dinamis)
                            if (missionCounts.hasAnyRules) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutletMissionFilter.entries.forEach { mf ->
                                        val selected = uiState.selectedCustomMissionRuleId == null && uiState.outletMissionFilter == mf
                                        val count = when (mf) {
                                            OutletMissionFilter.ALL -> 0
                                            OutletMissionFilter.ANY_GAP -> missionCounts.anyGap
                                            OutletMissionFilter.MHS_GAP -> missionCounts.mhsGap
                                            OutletMissionFilter.FOCUS_GAP -> missionCounts.focusGap
                                            OutletMissionFilter.NPL_GAP -> missionCounts.nplGap
                                            OutletMissionFilter.PROGRAM_GAP -> missionCounts.programGap
                                        }
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onMissionFilterChange(mf) },
                                            label = {
                                                val suffix = if (mf != OutletMissionFilter.ALL && count > 0) " ($count)" else ""
                                                Text("${mf.label}$suffix", style = MaterialTheme.typography.labelMedium)
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = bi.warningContainer,
                                                selectedLabelColor = bi.warning
                                            ),
                                            modifier = Modifier.testTag("outlet_mission_chip_${mf.name.lowercase()}")
                                        )
                                    }
                                    customMissionChipMeta.forEach { (ruleId, title, gapCount) ->
                                        val selected = uiState.selectedCustomMissionRuleId == ruleId
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onCustomMissionRuleChange(ruleId) },
                                            label = {
                                                val suffix = if (gapCount > 0) " ($gapCount)" else ""
                                                Text("$title$suffix", style = MaterialTheme.typography.labelMedium)
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = bi.purpleContainer,
                                                selectedLabelColor = bi.purple
                                            ),
                                            modifier = Modifier.testTag("outlet_custom_mission_chip_$ruleId")
                                        )
                                    }
                                }
                            }

                            // Sort Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sort,
                                    contentDescription = "Urutkan",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                OutletSortBy.entries.forEach { sort ->
                                    val selected = uiState.outletSortBy == sort
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSortByChange(sort) },
                                        label = { Text(sort.label, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        modifier = Modifier.testTag("outlet_sort_chip_${sort.name.lowercase()}")
                                    )
                                }
                            }

                            // Quick Batch Share & Export Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        shareOnlyPendingMission = false
                                        showShareMissionDialog = true
                                    },
                                    enabled = filteredAndSortedRows.isNotEmpty() && !uiState.isSharingOutletMissionImages,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(48.dp)
                                        .testTag("share_outlet_mission_images_button")
                                ) {
                                    if (uiState.isSharingOutletMissionImages) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(17.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (uiState.isSharingOutletMissionImages) "Merender…" else "Gambar Misi",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onShareFollowUpWhatsApp(filteredAndSortedRows) },
                                    enabled = filteredAndSortedRows.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1.0f)
                                        .height(48.dp)
                                        .testTag("share_outlet_wa_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("WA Teks", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { onExportCsv(filteredAndSortedRows) },
                                    enabled = filteredAndSortedRows.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(0.75f)
                                        .height(48.dp)
                                        .testTag("export_outlet_csv_button")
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

        // Empty State or Active View Mode
        if (visibleRows.isEmpty()) {
            item(key = "outlet_empty_rows") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.75.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            uiState.outletTab == OutletTab.BELUM && kpi.masterCount == 0 ->
                                "Muat file Master Outlet (DMP) pada menu Kelola Data untuk mendeteksi outlet yang belum bertransaksi."
                            uiState.outletHealthFilter == OutletHealthFilter.PRIORITAS ->
                                "Belum ada outlet yang ditandai sebagai Prioritas. Ketuk ikon bintang pada kartu outlet untuk menandainya."
                            uiState.outletHealthFilter == OutletHealthFilter.DROP_30 ->
                                "Tidak ada toko yang terdeteksi drop omset ≥30% pada filter aktif."
                            uiState.outletHealthFilter == OutletHealthFilter.LAMA_14H ->
                                "Tidak ada toko yang terdeteksi lama tidak order ≥14 hari pada filter aktif."
                            else ->
                                "Tidak ada data outlet yang cocok dengan pencarian atau filter aktif."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else if (uiState.outletViewMode == OutletViewMode.CARD) {
            val showSalesmanMeta = filteredAndSortedRows
                .map { it.salesman.trim() }
                .filter { it.isNotEmpty() && it != "—" }
                .distinct()
                .size > 1

            item(key = "outlet_mission_header_bar") {
                OutletMissionListHeaderBar(
                    totalCount = filteredAndSortedRows.size,
                    activeFilterLabel = activeIndicatorLabel,
                    isSelectionMode = isSelectionMode
                )
            }

            itemsIndexed(visibleRows, key = { _, row -> "card_${row.key}" }) { index, row ->
                val fu = followUps[row.key]
                OutletSummaryCard(
                    row = row,
                    followUp = fu,
                    onClick = {
                        if (isSelectionMode) {
                            onToggleOutletSelection(row.key)
                        } else {
                            onOutletClick(row.key)
                        }
                    },
                    onTogglePriority = { onTogglePriority(row) },
                    indexNumber = index + 1,
                    showSalesmanMeta = showSalesmanMeta,
                    isSelectionMode = isSelectionMode,
                    isSelected = row.key in selectedOutletKeys,
                    onLongClick = { onStartOutletSelection(row.key) },
                    onQuickWhatsApp = { onQuickWhatsAppOutlet(row) },
                    onQuickNote = {
                        val initial = OutletFollowUpStatus.fromCode(fu?.status).takeIf { it != OutletFollowUpStatus.NONE }
                            ?: OutletFollowUpStatus.PRIORITAS
                        quickActionTarget = row to initial
                    },
                    onQuickVisit = {
                        quickActionTarget = row to OutletFollowUpStatus.DIKUNJUNGI
                    }
                )
            }

            item(key = "outlet_load_more_cards") {
                LazyLoadMoreFooter(
                    loadedCount = visibleRows.size,
                    totalCount = filteredAndSortedRows.size,
                    isLoadingMore = paging.isLoadingMore,
                    itemLabel = "outlet"
                )
            }

            item(key = "outlet_card_summary_footer") {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "TOTAL ${filteredAndSortedRows.size} OUTLET",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Capai ${M245Formatters.compactRp(totals.capaiOms)} · ${M245Formatters.fmtKtn(totals.capaiCtn)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "TGT ${M245Formatters.compactRp(totals.tgtOms)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Gap ${if (totals.gapOms >= 0) "+" else ""}${M245Formatters.compactRp(totals.gapOms)}",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (totals.gapOms >= 0.0) bi.positive else bi.negative
                            )
                        }
                    }
                }
            }
        } else {
            // Table Mode (5W / 13W / LM Dual-Row)
            item(key = "outlet_table_header") {
                OutletTableHeader(scrollState = horizScroll)
            }

            itemsIndexed(visibleRows, key = { _, row -> "tbl_${row.key}" }) { index, row ->
                OutletDualRowCard(
                    row = row,
                    isPriority = followUps[row.key]?.isPriority == true,
                    isAlt = index % 2 == 1,
                    scrollState = horizScroll,
                    onClick = {
                        if (isSelectionMode) {
                            onToggleOutletSelection(row.key)
                        } else {
                            onOutletClick(row.key)
                        }
                    }
                )
            }

            item(key = "outlet_load_more_table") {
                LazyLoadMoreFooter(
                    loadedCount = visibleRows.size,
                    totalCount = filteredAndSortedRows.size,
                    isLoadingMore = paging.isLoadingMore,
                    itemLabel = "outlet"
                )
            }

            item(key = "outlet_totals_footer") {
                OutletTotalFooterCard(totals = totals, scrollState = horizScroll)
            }
        }
    }

    if (showShareMissionDialog) {
        val pendingRows = remember(filteredAndSortedRows) {
            filteredAndSortedRows.filter { it.mission.hasPendingMission }
        }
        val activeRows = if (shareOnlyPendingMission) pendingRows else filteredAndSortedRows
        val estPages = remember(activeRows) {
            OutletMissionPosterRenderer.estimatePageCount(activeRows)
        }
        AlertDialog(
            onDismissRequest = { showShareMissionDialog = false },
            title = {
                Text(
                    text = "Bagikan Gambar Misi Outlet (HD)",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Kartu disusun 2 kolom Ultra-HD (2160px) mengikuti jumlah toko—memuat OA/NON OA, Gap, AVG 5W/13W/LM/MTD, daftar PR bernomor 1–4, dan Insight otomatis tanpa pemotongan teks, siap dibagikan ke WhatsApp.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !shareOnlyPendingMission,
                            onClick = { shareOnlyPendingMission = false },
                            label = {
                                Text(
                                    text = "Semua Terfilter (${filteredAndSortedRows.size} toko)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("share_mission_scope_all")
                        )
                        if (pendingRows.isNotEmpty() && pendingRows.size < filteredAndSortedRows.size) {
                            FilterChip(
                                selected = shareOnlyPendingMission,
                                onClick = { shareOnlyPendingMission = true },
                                label = {
                                    Text(
                                        text = "Khusus Ada PR Misi (${pendingRows.size} toko)",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_mission_scope_pending")
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val layoutDesc = if (activeRows.size >= 2) {
                            "2 kolom · 2160px Ultra-HD"
                        } else {
                            "1 kolom · 1240px HD"
                        }
                        Text(
                            text = "Estimasi output: ${activeRows.size} toko · ~$estPages lembar PNG ($layoutDesc)",
                            fontFamily = JetBrainsMono,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showShareMissionDialog = false
                        onShareMissionImages(filteredAndSortedRows, shareOnlyPendingMission)
                    },
                    enabled = activeRows.isNotEmpty(),
                    modifier = Modifier.testTag("confirm_share_mission_images")
                ) {
                    Text("Bagikan (${activeRows.size} Toko)")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showShareMissionDialog = false },
                    modifier = Modifier.testTag("cancel_share_mission_images")
                ) {
                    Text("Batal")
                }
            }
        )
    }

    val activeQuickAction = quickActionTarget
    if (activeQuickAction != null) {
        val (targetRow, initialStatus) = activeQuickAction
        QuickOutletActionDialog(
            row = targetRow,
            existingFollowUp = followUps[targetRow.key],
            initialStatus = initialStatus,
            onDismiss = { quickActionTarget = null },
            onSave = { status, isPriority, note, alsoLogToDailyActivity ->
                onSaveQuickOutletAction(targetRow, status, isPriority, note, alsoLogToDailyActivity)
                quickActionTarget = null
            }
        )
    }
}

private data class OutletHealthCounts(
    val drop30: Int,
    val lama14h: Int,
    val tercapai: Int,
    val timeGone: Int,
    val diBawahTarget: Int,
    val belumBeli: Int,
    val prioritas: Int
)

private data class OutletMissionCounts(
    val anyGap: Int,
    val mhsGap: Int,
    val focusGap: Int,
    val nplGap: Int,
    val programGap: Int,
    val hasAnyRules: Boolean
)
