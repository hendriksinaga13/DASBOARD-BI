package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BusinessInsightItem
import com.example.domain.InsightActionStatus
import com.example.domain.InsightCategory
import com.example.domain.InsightShareFormatter
import com.example.domain.InsightStatusFilter
import com.example.domain.InsightSummary
import com.example.domain.M245Formatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

/**
 * 1 Kartu Indikator Insight Bisnis Terpadu (putih bersih di atas latar abu-abu terang):
 * - 6 indikator klik (Aktif, Kritis, Perhatian, Peluang, Diproses, Selesai)
 * - Baris kategori klik (Semua, Penjualan, Outlet, Salesman, Produk, Kompetitor)
 */
@Composable
fun InsightUnifiedIndicatorCard(
    summary: InsightSummary,
    activeStatusFilter: InsightStatusFilter,
    activeCategory: InsightCategory?,
    onSelectStatusFilter: (InsightStatusFilter) -> Unit,
    onSelectCategory: (InsightCategory?) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val hasActiveFilter = activeStatusFilter != InsightStatusFilter.ACTIVE || activeCategory != null

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.85.dp, bi.borderSubtle),
        shadowElevation = 0.75.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("insight_unified_indicator_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Indikator Insight Bisnis",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Indikator Insight Bisnis",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ketuk status atau kategori · ${summary.totalCount} total temuan",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (hasActiveFilter) {
                    Surface(
                        onClick = onReset,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("insight_indicator_reset_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset filter insight",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 6 Clickable Status Indicators (3x2 grid)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InsightStatusTile(
                        icon = Icons.Default.Lightbulb,
                        label = "Aktif",
                        count = summary.activeCount,
                        accent = MaterialTheme.colorScheme.primary,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        selected = activeStatusFilter == InsightStatusFilter.ACTIVE,
                        testTag = "insight_indicator_active",
                        onClick = { onSelectStatusFilter(InsightStatusFilter.ACTIVE) },
                        modifier = Modifier.weight(1f)
                    )
                    InsightStatusTile(
                        icon = Icons.Default.ReportProblem,
                        label = "Kritis",
                        count = summary.criticalCount,
                        accent = bi.negative,
                        container = bi.negativeContainer,
                        selected = activeStatusFilter == InsightStatusFilter.CRITICAL,
                        testTag = "insight_indicator_critical",
                        onClick = {
                            onSelectStatusFilter(
                                if (activeStatusFilter == InsightStatusFilter.CRITICAL) InsightStatusFilter.ACTIVE
                                else InsightStatusFilter.CRITICAL
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    InsightStatusTile(
                        icon = Icons.Default.WarningAmber,
                        label = "Perhatian",
                        count = summary.warningCount,
                        accent = bi.warning,
                        container = bi.warningContainer,
                        selected = activeStatusFilter == InsightStatusFilter.WARNING,
                        testTag = "insight_indicator_warning",
                        onClick = {
                            onSelectStatusFilter(
                                if (activeStatusFilter == InsightStatusFilter.WARNING) InsightStatusFilter.ACTIVE
                                else InsightStatusFilter.WARNING
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InsightStatusTile(
                        icon = Icons.Default.TrendingUp,
                        label = "Peluang",
                        count = summary.opportunityCount,
                        accent = bi.positive,
                        container = bi.positiveContainer,
                        selected = activeStatusFilter == InsightStatusFilter.OPPORTUNITY,
                        testTag = "insight_indicator_opportunity",
                        onClick = {
                            onSelectStatusFilter(
                                if (activeStatusFilter == InsightStatusFilter.OPPORTUNITY) InsightStatusFilter.ACTIVE
                                else InsightStatusFilter.OPPORTUNITY
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    InsightStatusTile(
                        icon = Icons.Default.PendingActions,
                        label = "Diproses",
                        count = summary.inProgressCount,
                        accent = bi.info,
                        container = bi.infoContainer,
                        selected = activeStatusFilter == InsightStatusFilter.IN_PROGRESS,
                        testTag = "insight_indicator_in_progress",
                        onClick = {
                            onSelectStatusFilter(
                                if (activeStatusFilter == InsightStatusFilter.IN_PROGRESS) InsightStatusFilter.ACTIVE
                                else InsightStatusFilter.IN_PROGRESS
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    InsightStatusTile(
                        icon = Icons.Default.CheckCircle,
                        label = "Selesai",
                        count = summary.doneCount,
                        accent = bi.purple,
                        container = bi.purpleContainer,
                        selected = activeStatusFilter == InsightStatusFilter.DONE,
                        testTag = "insight_indicator_done",
                        onClick = {
                            onSelectStatusFilter(
                                if (activeStatusFilter == InsightStatusFilter.DONE) InsightStatusFilter.ACTIVE
                                else InsightStatusFilter.DONE
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.75f))

            // Clickable Category Pill Strip inside the unified card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InsightCategoryMiniPill(
                    label = "Semua",
                    count = summary.totalCount,
                    selected = activeCategory == null,
                    testTag = "insight_cat_all",
                    onClick = { onSelectCategory(null) }
                )
                InsightCategory.entries.forEach { cat ->
                    val count = summary.categoryCounts[cat] ?: 0
                    InsightCategoryMiniPill(
                        label = cat.label,
                        count = count,
                        selected = activeCategory == cat,
                        testTag = "insight_cat_${cat.code.lowercase()}",
                        onClick = {
                            onSelectCategory(if (activeCategory == cat) null else cat)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightStatusTile(
    icon: ImageVector,
    label: String,
    count: Int,
    accent: Color,
    container: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent else container.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.75.dp,
            color = if (selected) accent else accent.copy(alpha = 0.25f)
        ),
        modifier = modifier
            .heightIn(min = 52.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.White else accent,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = M245Formatters.fmtInt(count),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (selected) Color.White else accent,
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (selected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun InsightCategoryMiniPill(
    label: String,
    count: Int,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(
            width = 0.8.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else bi.borderSubtle
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            if (count > 0) {
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                    shape = CircleShape
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun InsightListHeaderBar(
    totalCount: Int,
    activeFilterLabel: String,
    isSelectionMode: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$activeFilterLabel · ${M245Formatters.fmtInt(totalCount)} temuan",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (isSelectionMode) "Ketuk untuk pilih insight" else "Tekan lama untuk pilih banyak",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
    }
}

/**
 * Dialog Catat Tindak Lanjut Insight 1 ketuk ke Aktivitas Harian.
 */
@Composable
fun QuickInsightActivityDialog(
    item: BusinessInsightItem,
    onDismiss: () -> Unit,
    onSave: (note: String, markDone: Boolean) -> Unit
) {
    var noteText by remember(item.key) { mutableStateOf(item.note) }
    var markDone by remember(item.key) { mutableStateOf(item.status != InsightActionStatus.OPEN) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.EditNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Catat Tindak Lanjut Insight",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Rekomendasi: ${item.recommendation}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Catatan tindak lanjut") },
                    placeholder = { Text("Misal: Sudah diinstruksikan ke salesman rayon terkait...") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_insight_activity_note_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (markDone) "Tandai Insight Selesai" else "Tandai Sedang Diproses",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = markDone,
                        onCheckedChange = { markDone = it },
                        modifier = Modifier.testTag("quick_insight_activity_done_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(noteText, markDone) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_insight_activity_save_btn")
            ) {
                Text("Simpan ke Aktivitas")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}

/**
 * Dialog Ubah Status Massal untuk beberapa Insight terpilih.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkInsightStatusDialog(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onApply: (status: InsightActionStatus, note: String) -> Unit
) {
    var selectedStatus by remember { mutableStateOf(InsightActionStatus.DONE) }
    var noteText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.TaskAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Ubah Status $selectedCount Insight",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pilih status tindak lanjut baru:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        InsightActionStatus.IN_PROGRESS,
                        InsightActionStatus.DONE,
                        InsightActionStatus.OPEN,
                        InsightActionStatus.DISMISSED
                    ).forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Catatan massal (opsional)") },
                    placeholder = { Text("Kosongkan jika ingin mempertahankan catatan lama") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(selectedStatus, noteText) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("bulk_insight_status_apply_btn")
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}

/**
 * Halaman Ringkasan Khusus Insight Terpilih (dari Menu Titik Tiga Multi-Select Insight).
 */
@Composable
fun SelectedInsightsSummaryPage(
    selectedItems: List<BusinessInsightItem>,
    onBack: () -> Unit,
    onRemoveFromSelection: (String) -> Unit,
    onJumpToTarget: (BusinessInsightItem) -> Unit,
    onShareWhatsApp: (List<BusinessInsightItem>) -> Unit,
    onOpenBulkStatus: () -> Unit,
    onExportCsv: (List<BusinessInsightItem>) -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val summary = remember(selectedItems) {
        InsightShareFormatter.summarizeSelected(selectedItems)
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .testTag("selected_insights_summary_page")
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("selected_insights_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali ke daftar insight"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ringkasan ${summary.count} Insight Terpilih",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summary.categories.joinToString(" · ") { it.label }.ifBlank { "Briefing & tindak lanjut" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        HorizontalDivider(color = bi.borderSubtle)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "selected_insights_kpi_card") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.85.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SelectedInsightKpiPill("Kritis", "${summary.criticalCount}", bi.negative, Modifier.weight(1f))
                            SelectedInsightKpiPill("Perhatian", "${summary.warningCount}", bi.warning, Modifier.weight(1f))
                            SelectedInsightKpiPill("Peluang", "${summary.opportunityCount}", bi.positive, Modifier.weight(1f))
                            SelectedInsightKpiPill("Selesai", "${summary.doneCount}", bi.info, Modifier.weight(1f))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { onShareWhatsApp(summary.orderedItems) },
                                modifier = Modifier
                                    .weight(1.2f)
                                    .heightIn(min = 48.dp)
                                    .testTag("selected_insights_share_wa_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Share WA", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenBulkStatus,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("selected_insights_bulk_status_btn")
                            ) {
                                Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Status", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onExportCsv(summary.orderedItems) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("selected_insights_export_csv_btn")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            itemsIndexed(
                items = summary.orderedItems,
                key = { _, item -> "sel_ins_${item.key}" }
            ) { index, item ->
                val (sevBg, sevFg) = insightSeverityColors(item.severity)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.85.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(color = sevBg, shape = CircleShape) {
                                Text(
                                    text = item.severity.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = sevFg,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = item.category.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { onRemoveFromSelection(item.key) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("remove_selected_insight_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Hapus insight dari pilihan",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Aksi: ${item.recommendation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { onJumpToTarget(item) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(item.target.actionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedInsightKpiPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
