package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.BusinessInsightItem
import com.example.domain.InsightActionStatus
import com.example.domain.InsightCategory
import com.example.domain.InsightSeverity
import com.example.domain.InsightStatusFilter
import com.example.domain.InsightSummary
import com.example.ui.components.BiKpiCard
import com.example.ui.components.KpiAccent
import com.example.ui.components.LazyLoadMoreFooter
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
    onQuickToggleDone: (BusinessInsightItem) -> Unit,
    onJumpToTarget: (BusinessInsightItem) -> Unit,
    onShareBriefingWhatsApp: (List<BusinessInsightItem>) -> Unit,
    onExportCsv: (List<BusinessInsightItem>) -> Unit,
    onNavigateData: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<InsightCategory?>(null) }
    var statusFilter by remember { mutableStateOf(InsightStatusFilter.ACTIVE) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredInsights = remember(insights, selectedCategory, statusFilter, searchQuery) {
        val term = searchQuery.trim().lowercase(Locale.ROOT)
        insights.filter { item ->
            val matchCat = selectedCategory == null || item.category == selectedCategory
            val matchStatus = when (statusFilter) {
                InsightStatusFilter.ACTIVE -> item.isActive
                InsightStatusFilter.CRITICAL -> item.isActive && item.severity == InsightSeverity.KRITIS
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
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .testTag("insight_screen_list"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header & Export Actions
            item {
                InsightSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.insight_screen_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Analisis 100% offline lintas Penjualan, Outlet, Sales, SKU & Kompetitor",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onShareBriefingWhatsApp(filteredInsights.ifEmpty { insights }) },
                                enabled = insights.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("insight_share_briefing_wa_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Briefing WA", maxLines = 1, fontSize = 12.5.sp)
                            }
                            OutlinedButton(
                                onClick = { onExportCsv(filteredInsights.ifEmpty { insights }) },
                                enabled = insights.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("insight_export_csv_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ekspor CSV", maxLines = 1, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }

            // 4 KPI Summary Cards (2x2)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BiKpiCard(
                            label = "Temuan Aktif",
                            value = "${summary.activeCount}",
                            subtitle = "dari ${summary.totalCount} total analisa",
                            accent = KpiAccent.BRAND,
                            modifier = Modifier.weight(1f)
                        )
                        BiKpiCard(
                            label = "Prioritas Kritis",
                            value = "${summary.criticalCount}",
                            subtitle = "${summary.warningCount} perlu perhatian",
                            accent = KpiAccent.NEGATIVE,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BiKpiCard(
                            label = "Peluang Tumbuh",
                            value = "${summary.opportunityCount}",
                            subtitle = "Momentum & top growth",
                            accent = KpiAccent.POSITIVE,
                            modifier = Modifier.weight(1f)
                        )
                        BiKpiCard(
                            label = "Selesai Ditindak",
                            value = "${summary.doneCount}",
                            subtitle = "${summary.inProgressCount} sedang diproses",
                            accent = KpiAccent.INFO,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Search, Category & Status Filters
            item {
                InsightSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari outlet, salesman, SKU, kompetitor, atau catatan…") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Hapus pencarian", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("insight_search_input")
                        )

                        // Status filter chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            InsightStatusFilter.entries.forEach { sf ->
                                FilterChip(
                                    selected = statusFilter == sf,
                                    onClick = { statusFilter = sf },
                                    label = { Text(sf.label, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("insight_status_filter_${sf.name.lowercase()}")
                                )
                            }
                        }

                        // Category filter chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("Semua Pilar", style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.testTag("insight_cat_all")
                            )
                            InsightCategory.entries.forEach { cat ->
                                val count = summary.categoryCounts[cat] ?: 0
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                    label = {
                                        Text(
                                            text = if (count > 0) "${cat.label} ($count)" else cat.label,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    modifier = Modifier.testTag("insight_cat_${cat.code.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "Menampilkan ${filteredInsights.size} dari ${insights.size} temuan insight",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Empty State or Insight Cards
            if (filteredInsights.isEmpty()) {
                item {
                    InsightSurfaceCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = when {
                                    !hasSourceData && insights.isEmpty() -> "Belum Ada Data untuk Dianalisis"
                                    insights.isEmpty() -> "Semua Indikator Terpantau Stabil"
                                    else -> "Tidak Ada Insight pada Filter Ini"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    !hasSourceData && insights.isEmpty() ->
                                        "Muat file transaksi LBP/DMP atau catat Survey Kompetitor agar mesin Insight otomatis memindai peluang & risiko."
                                    insights.isEmpty() ->
                                        "Tidak ada anomali signifikan, drop tajam, atau ancaman kompetitor yang terdeteksi pada periode aktif."
                                    else ->
                                        "Coba pilih filter 'Semua' atau ubah kategori pilar untuk melihat temuan lainnya."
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
                    InsightItemCard(
                        item = item,
                        onOpenDetail = { onInsightClick(item) },
                        onQuickToggleDone = { onQuickToggleDone(item) },
                        onJumpToTarget = { onJumpToTarget(item) }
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
}

@Composable
private fun InsightItemCard(
    item: BusinessInsightItem,
    onOpenDetail: () -> Unit,
    onQuickToggleDone: () -> Unit,
    onJumpToTarget: () -> Unit
) {
    val bi = LocalBiColors.current
    val (sevBg, sevFg) = insightSeverityColors(item.severity)
    val isDone = item.status == InsightActionStatus.DONE

    InsightSurfaceCard(
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onOpenDetail)
            .testTag("insight_card_${item.key}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            // Top badges: Severity, Category, Status, Metric
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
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

            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))

            // Action Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onQuickToggleDone,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("insight_toggle_done_${item.key}")
                ) {
                    Icon(
                        imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.CheckCircleOutline,
                        contentDescription = null,
                        tint = if (isDone) bi.positive else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isDone) "Selesai" else "Tandai Selesai",
                        color = if (isDone) bi.positive else MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(
                    onClick = onJumpToTarget,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("insight_jump_${item.key}")
                ) {
                    Text(
                        text = item.target.actionLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun InsightSurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.75.dp, LocalBiColors.current.borderSubtle.copy(alpha = 0.85f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            content = content
        )
    }
}
