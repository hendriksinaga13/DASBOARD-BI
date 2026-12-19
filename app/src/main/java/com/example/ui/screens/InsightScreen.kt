package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BusinessInsightItem
import com.example.domain.InsightActionStatus
import com.example.domain.InsightCategory
import com.example.domain.InsightSeverity
import com.example.domain.InsightStatusFilter
import com.example.domain.InsightSummary
import com.example.ui.components.InsightListHeaderBar
import com.example.ui.components.InsightUnifiedIndicatorCard
import com.example.ui.components.LazyLoadMoreFooter
import com.example.ui.components.QuickInsightActivityDialog
import com.example.ui.components.insightSeverityColors
import com.example.ui.components.rememberAutoInfiniteScroll
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightScreen(
    insights: List<BusinessInsightItem>,
    summary: InsightSummary,
    hasSourceData: Boolean,
    onInsightClick: (BusinessInsightItem) -> Unit,
    onQuickToggleDone: (BusinessInsightItem) -> Unit = {},
    onQuickCycleStatus: (BusinessInsightItem) -> Unit = onQuickToggleDone,
    onShareSingleWhatsApp: (BusinessInsightItem) -> Unit = {},
    onSaveQuickInsightActivity: (BusinessInsightItem, String, Boolean) -> Unit = { _, _, _ -> },
    onJumpToTarget: (BusinessInsightItem) -> Unit,
    onShareBriefingWhatsApp: (List<BusinessInsightItem>) -> Unit,
    onExportCsv: (List<BusinessInsightItem>) -> Unit,
    onNavigateData: () -> Unit,
    selectedInsightKeys: Set<String> = emptySet(),
    onStartInsightSelection: (String) -> Unit = {},
    onToggleInsightSelection: (String) -> Unit = {},
    onClearInsightSelection: () -> Unit = {},
    onFilteredInsightsChange: (List<BusinessInsightItem>) -> Unit = {}
) {
    val bi = LocalBiColors.current
    var selectedCategory by remember { mutableStateOf<InsightCategory?>(null) }
    var statusFilter by remember { mutableStateOf(InsightStatusFilter.ACTIVE) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterPanel by remember { mutableStateOf(false) }
    var quickActivityInsight by remember { mutableStateOf<BusinessInsightItem?>(null) }

    val isSelectionMode = selectedInsightKeys.isNotEmpty()
    BackHandler(enabled = isSelectionMode) {
        onClearInsightSelection()
    }

    val filteredInsights = remember(insights, selectedCategory, statusFilter, searchQuery) {
        val term = searchQuery.trim().lowercase(Locale.ROOT)
        insights.filter { item ->
            val matchCat = selectedCategory == null || item.category == selectedCategory
            val matchStatus = when (statusFilter) {
                InsightStatusFilter.ACTIVE -> item.isActive
                InsightStatusFilter.CRITICAL -> item.isActive && item.severity == InsightSeverity.KRITIS
                InsightStatusFilter.WARNING -> item.isActive && item.severity == InsightSeverity.PERHATIAN
                InsightStatusFilter.OPPORTUNITY -> item.isActive && item.severity == InsightSeverity.PELUANG
                InsightStatusFilter.IN_PROGRESS -> item.status == InsightActionStatus.IN_PROGRESS
                InsightStatusFilter.DONE -> item.status == InsightActionStatus.DONE
                InsightStatusFilter.ALL -> true
            }
            val matchQuery = if (term.isEmpty()) true else {
                item.title.lowercase(Locale.ROOT).contains(term) ||
                    item.description.lowercase(Locale.ROOT).contains(term) ||
                    item.recommendation.lowercase(Locale.ROOT).contains(term) ||
                    item.note.lowercase(Locale.ROOT).contains(term) ||
                    item.category.label.lowercase(Locale.ROOT).contains(term)
            }
            matchCat && matchStatus && matchQuery
        }
    }

    LaunchedEffect(filteredInsights) {
        onFilteredInsightsChange(filteredInsights)
    }

    val activeFilterCount = remember(selectedCategory, statusFilter, searchQuery) {
        var c = 0
        if (statusFilter != InsightStatusFilter.ACTIVE) c++
        if (selectedCategory != null) c++
        if (searchQuery.isNotBlank()) c++
        c
    }

    val activeFilterLabel = remember(selectedCategory, statusFilter) {
        val parts = mutableListOf(statusFilter.label)
        selectedCategory?.let { parts.add(it.label) }
        parts.joinToString(" · ")
    }

    val listState = rememberLazyListState()
    val paging = rememberAutoInfiniteScroll(
        listState = listState,
        totalCount = filteredInsights.size,
        resetKey = listOf(selectedCategory, statusFilter, searchQuery, filteredInsights.size),
        initialPageSize = 30,
        pageSize = 30
    )
    val visibleInsights = remember(filteredInsights, paging.visibleCount) {
        filteredInsights.take(paging.visibleCount)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .testTag("insight_screen_list"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Unified Clickable Insight Indicator Card
            item(key = "insight_unified_indicator") {
                InsightUnifiedIndicatorCard(
                    summary = summary,
                    activeStatusFilter = statusFilter,
                    activeCategory = selectedCategory,
                    onSelectStatusFilter = { statusFilter = it },
                    onSelectCategory = { selectedCategory = it },
                    onReset = {
                        statusFilter = InsightStatusFilter.ACTIVE
                        selectedCategory = null
                        searchQuery = ""
                    }
                )
            }

            // 2. Compact White Search Bar + Collapsible Filter & Action Panel
            item(key = "insight_search_and_filter") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Cari temuan, outlet, sales, SKU…",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Cari insight",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Hapus pencarian",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = bi.borderSubtle
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("insight_search_input")
                        )

                        Surface(
                            onClick = { showFilterPanel = !showFilterPanel },
                            color = if (showFilterPanel || activeFilterCount > 0) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = 0.85.dp,
                                color = if (showFilterPanel || activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    bi.borderSubtle
                                }
                            ),
                            modifier = Modifier
                                .heightIn(min = 56.dp)
                                .testTag("insight_filter_toggle_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Buka filter dan aksi insight",
                                    tint = if (showFilterPanel || activeFilterCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (activeFilterCount > 0) "Filter ($activeFilterCount)" else "Filter",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (showFilterPanel || activeFilterCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showFilterPanel,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(0.85.dp, bi.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("insight_collapsible_filter_panel")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Saring Status Temuan",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    InsightStatusFilter.entries.forEach { sf ->
                                        FilterChip(
                                            selected = statusFilter == sf,
                                            onClick = { statusFilter = sf },
                                            label = {
                                                Text(
                                                    text = sf.label,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("insight_status_filter_${sf.name.lowercase()}")
                                        )
                                    }
                                }

                                HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.75f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onShareBriefingWhatsApp(filteredInsights.ifEmpty { insights }) },
                                        enabled = insights.isNotEmpty(),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .heightIn(min = 48.dp)
                                            .testTag("insight_share_briefing_wa_button")
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Briefing WA", maxLines = 1, fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { onExportCsv(filteredInsights.ifEmpty { insights }) },
                                        enabled = insights.isNotEmpty(),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("insight_export_csv_button")
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("CSV", maxLines = 1, fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            selectedCategory = null
                                            statusFilter = InsightStatusFilter.ACTIVE
                                            searchQuery = ""
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("insight_filter_reset_button")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Reset filter", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. List Header Bar
            item(key = "insight_list_header") {
                InsightListHeaderBar(
                    totalCount = filteredInsights.size,
                    activeFilterLabel = activeFilterLabel,
                    isSelectionMode = isSelectionMode
                )
            }

            // 4. Empty State or Insight Cards
            if (filteredInsights.isEmpty()) {
                item(key = "insight_empty_state") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.85.dp, bi.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = when {
                                    !hasSourceData && insights.isEmpty() -> "Belum Ada Data untuk Dianalisis"
                                    insights.isEmpty() -> "Semua Indikator Terpantau Stabil"
                                    else -> "Tidak Ada Insight pada Filter Ini"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    !hasSourceData && insights.isEmpty() ->
                                        "Muat file transaksi LBP/DMP atau catat Survey Kompetitor agar mesin Insight otomatis memindai peluang & risiko."
                                    insights.isEmpty() ->
                                        "Tidak ada anomali signifikan, drop tajam, atau ancaman kompetitor yang terdeteksi pada periode aktif."
                                    else ->
                                        "Ketuk tombol di bawah untuk menampilkan semua temuan insight."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!hasSourceData && insights.isEmpty()) {
                                Button(
                                    onClick = onNavigateData,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Buka Kelola Data")
                                }
                            } else if (insights.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        selectedCategory = null
                                        statusFilter = InsightStatusFilter.ALL
                                        searchQuery = ""
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Tampilkan Semua Insight")
                                }
                            }
                        }
                    }
                }
            } else {
                items(visibleInsights, key = { it.key }) { item ->
                    val isSelected = item.key in selectedInsightKeys
                    InsightItemCard(
                        item = item,
                        isSelected = isSelected,
                        isSelectionMode = isSelectionMode,
                        onOpenDetail = { onInsightClick(item) },
                        onLongPressSelect = { onStartInsightSelection(item.key) },
                        onToggleSelect = { onToggleInsightSelection(item.key) },
                        onQuickCycleStatus = { onQuickCycleStatus(item) },
                        onShareWhatsApp = { onShareSingleWhatsApp(item) },
                        onJumpToTarget = { onJumpToTarget(item) },
                        onLogActivity = { quickActivityInsight = item }
                    )
                }
                item(key = "insight_load_more") {
                    LazyLoadMoreFooter(
                        loadedCount = visibleInsights.size,
                        totalCount = filteredInsights.size,
                        isLoadingMore = paging.isLoadingMore,
                        itemLabel = "insight"
                    )
                }
            }
        }
    }

    quickActivityInsight?.let { targetInsight ->
        QuickInsightActivityDialog(
            item = targetInsight,
            onDismiss = { quickActivityInsight = null },
            onSave = { note, markDone ->
                onSaveQuickInsightActivity(targetInsight, note, markDone)
                quickActivityInsight = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InsightItemCard(
    item: BusinessInsightItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onOpenDetail: () -> Unit,
    onLongPressSelect: () -> Unit,
    onToggleSelect: () -> Unit,
    onQuickCycleStatus: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onJumpToTarget: () -> Unit,
    onLogActivity: () -> Unit
) {
    val bi = LocalBiColors.current
    val haptic = LocalHapticFeedback.current
    val (sevBg, sevFg) = insightSeverityColors(item.severity)

    val cardContainer = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardBorderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        bi.borderSubtle
    }
    val cardBorderWidth = if (isSelected) 1.5.dp else 0.85.dp

    val statusCycleLabel = when (item.status) {
        InsightActionStatus.OPEN -> "Proses"
        InsightActionStatus.IN_PROGRESS -> "Selesai"
        InsightActionStatus.DONE -> "Selesai"
        InsightActionStatus.DISMISSED -> "Buka"
    }
    val statusCycleIcon = when (item.status) {
        InsightActionStatus.OPEN -> Icons.Default.PendingActions
        InsightActionStatus.IN_PROGRESS -> Icons.Default.CheckCircleOutline
        InsightActionStatus.DONE -> Icons.Default.CheckCircle
        InsightActionStatus.DISMISSED -> Icons.Default.Refresh
    }
    val statusCycleTint = when (item.status) {
        InsightActionStatus.DONE -> bi.positive
        InsightActionStatus.IN_PROGRESS -> bi.info
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        color = cardContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(cardBorderWidth, cardBorderColor),
        shadowElevation = if (isSelected) 1.5.dp else 0.6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) onToggleSelect() else onOpenDetail()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (isSelectionMode) onToggleSelect() else onLongPressSelect()
                }
            )
            .testTag("insight_card_${item.key}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Top badges: Selection indicator, Severity, Category, Status, Metric
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isSelectionMode) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.CheckCircleOutline,
                            contentDescription = if (isSelected) "Terpilih" else "Belum dipilih",
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Surface(color = sevBg, shape = CircleShape) {
                        Text(
                            text = item.severity.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = sevFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape
                    ) {
                        Text(
                            text = item.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (item.status != InsightActionStatus.OPEN) {
                        val (stBg, stFg) = when (item.status) {
                            InsightActionStatus.DONE -> bi.positiveContainer to bi.positive
                            InsightActionStatus.IN_PROGRESS -> bi.infoContainer to bi.info
                            else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(color = stBg, shape = CircleShape) {
                            Text(
                                text = item.status.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = stFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = item.metricBadge,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = sevFg,
                    maxLines = 1
                )
            }

            // Title & Description
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Recommendation box
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Aksi: ${item.recommendation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            if (item.note.isNotBlank()) {
                Text(
                    text = "Catatan: ${item.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            // 4 Clean 1-Tap Action Buttons (hidden while in multi-select mode)
            if (!isSelectionMode) {
                HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InsightQuickActionChip(
                        icon = statusCycleIcon,
                        label = statusCycleLabel,
                        tint = statusCycleTint,
                        onClick = onQuickCycleStatus,
                        testTag = "insight_cycle_status_${item.key}",
                        modifier = Modifier.weight(1f)
                    )
                    InsightQuickActionChip(
                        icon = Icons.Default.Share,
                        label = "WA",
                        tint = bi.positive,
                        onClick = onShareWhatsApp,
                        testTag = "insight_share_wa_${item.key}",
                        modifier = Modifier.weight(0.85f)
                    )
                    InsightQuickActionChip(
                        icon = Icons.Default.OpenInNew,
                        label = "Buka",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onJumpToTarget,
                        testTag = "insight_jump_${item.key}",
                        modifier = Modifier.weight(0.9f)
                    )
                    InsightQuickActionChip(
                        icon = Icons.Default.EditNote,
                        label = "Catat",
                        tint = bi.purple,
                        onClick = onLogActivity,
                        testTag = "insight_log_activity_${item.key}",
                        modifier = Modifier.weight(0.95f)
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightQuickActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
