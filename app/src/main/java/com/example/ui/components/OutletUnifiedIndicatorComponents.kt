package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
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
import com.example.data.local.OutletFollowUpEntity
import com.example.domain.AggregateBenchmarkSummary
import com.example.domain.M245Formatters
import com.example.domain.OutletDropRadarCounts
import com.example.domain.OutletDropRiskEngine
import com.example.domain.OutletFollowUpStatus
import com.example.domain.OutletHealthFilter
import com.example.domain.KpiSummary
import com.example.domain.OutletMonitoringRow
import com.example.domain.OutletTab
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import kotlin.math.roundToInt

/**
 * 1 Kartu Indikator Toko Terpadu (putih bersih di atas latar abu-abu terang):
 * Menyatukan Master DMP, OA, Belum Beli, Avg/OA, seluruh indikator klik (Drop >=30%, Lama >=14h,
 * Prioritas, Tercapai, Time Gone, Di Bawah Target) dan ringkasan Benchmark 5W · 13W · LM.
 * Setiap ubin dapat diklik untuk langsung memperbarui Rincian Per Outlet di bawahnya.
 */
@Composable
fun OutletUnifiedIndicatorCard(
    kpi: KpiSummary,
    benchmark: AggregateBenchmarkSummary,
    radar: OutletDropRadarCounts,
    tercapaiCount: Int,
    timeGoneCount: Int,
    diBawahCount: Int,
    priorityCount: Int,
    activeTab: OutletTab,
    activeHealthFilter: OutletHealthFilter,
    workingDaysHk: Int,
    onSelectScopeAndFilter: (OutletTab, OutletHealthFilter) -> Unit,
    onResetIndicators: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val hasActiveIndicator = activeHealthFilter != OutletHealthFilter.ALL || activeTab != OutletTab.AKTIF
    val totalWeeks = kotlin.math.max(1, (workingDaysHk / 6.0).roundToInt())

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.85.dp, bi.borderSubtle),
        shadowElevation = 0.75.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("outlet_unified_indicator_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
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
                                imageVector = Icons.Default.Storefront,
                                contentDescription = "Indikator Toko",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Indikator Toko",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ketuk indikator untuk menyaring rincian toko · HK ${workingDaysHk}h ($totalWeeks mgg)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (hasActiveIndicator) {
                    Surface(
                        onClick = onResetIndicators,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("outlet_indicator_reset_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset filter indikator",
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

            // Row 1: 4 Clickable Executive Metrics (Master, OA, Belum Beli, Avg/OA)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScopeMetricTile(
                    label = "Semua",
                    value = if (kpi.masterCount > 0) M245Formatters.fmtInt(kpi.masterCount) else M245Formatters.fmtInt(kpi.oa),
                    subLabel = if (kpi.masterCount > 0) "DMP" else "Total",
                    accent = bi.info,
                    selected = activeTab == OutletTab.SEMUA && activeHealthFilter == OutletHealthFilter.ALL,
                    testTag = "indicator_scope_semua",
                    onClick = { onSelectScopeAndFilter(OutletTab.SEMUA, OutletHealthFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
                ScopeMetricTile(
                    label = "OA Aktif",
                    value = M245Formatters.fmtInt(kpi.oa),
                    subLabel = if (kpi.masterCount > 0) "${kpi.coveragePct.roundToInt()}%" else "Aktif",
                    accent = bi.positive,
                    selected = activeTab == OutletTab.AKTIF && activeHealthFilter == OutletHealthFilter.ALL,
                    testTag = "indicator_scope_aktif",
                    onClick = { onSelectScopeAndFilter(OutletTab.AKTIF, OutletHealthFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
                ScopeMetricTile(
                    label = "Belum Beli",
                    value = if (kpi.masterCount > 0) M245Formatters.fmtInt(kpi.notYetCount) else "0",
                    subLabel = "Non OA",
                    accent = bi.negative,
                    selected = activeTab == OutletTab.BELUM && activeHealthFilter == OutletHealthFilter.ALL,
                    testTag = "indicator_scope_belum",
                    onClick = { onSelectScopeAndFilter(OutletTab.BELUM, OutletHealthFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
                ScopeMetricTile(
                    label = "Avg / OA",
                    value = M245Formatters.compactRp(kpi.avgOmsetPerOa, withPrefix = false),
                    subLabel = "Omset",
                    accent = MaterialTheme.colorScheme.primary,
                    selected = false,
                    testTag = "indicator_avg_oa",
                    onClick = { onSelectScopeAndFilter(OutletTab.AKTIF, OutletHealthFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.75f))

            // Row 2 & 3: 6 Interactive Risk & Health Filter Tiles (3x2 grid)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusIndicatorTile(
                        icon = Icons.Default.TrendingDown,
                        label = "Drop ≥30%",
                        count = radar.drop30Count,
                        accent = bi.negative,
                        container = bi.negativeContainer,
                        selected = activeHealthFilter == OutletHealthFilter.DROP_30,
                        testTag = "indicator_filter_drop30",
                        onClick = {
                            val next = if (activeHealthFilter == OutletHealthFilter.DROP_30) {
                                OutletHealthFilter.ALL
                            } else {
                                OutletHealthFilter.DROP_30
                            }
                            onSelectScopeAndFilter(activeTab, next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    StatusIndicatorTile(
                        icon = Icons.Default.EventBusy,
                        label = "Lama ≥14h",
                        count = radar.dormant14dCount,
                        accent = bi.warning,
                        container = bi.warningContainer,
                        selected = activeHealthFilter == OutletHealthFilter.LAMA_14H,
                        testTag = "indicator_filter_lama14h",
                        onClick = {
                            val next = if (activeHealthFilter == OutletHealthFilter.LAMA_14H) {
                                OutletHealthFilter.ALL
                            } else {
                                OutletHealthFilter.LAMA_14H
                            }
                            onSelectScopeAndFilter(activeTab, next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    StatusIndicatorTile(
                        icon = Icons.Default.Star,
                        label = "Prioritas",
                        count = priorityCount,
                        accent = MaterialTheme.colorScheme.primary,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        selected = activeHealthFilter == OutletHealthFilter.PRIORITAS,
                        testTag = "indicator_filter_prioritas",
                        onClick = {
                            val next = if (activeHealthFilter == OutletHealthFilter.PRIORITAS) {
                                OutletHealthFilter.ALL
                            } else {
                                OutletHealthFilter.PRIORITAS
                            }
                            onSelectScopeAndFilter(activeTab, next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusIndicatorTile(
                        icon = Icons.Default.CheckCircle,
                        label = "Tercapai",
                        count = tercapaiCount,
                        accent = bi.positive,
                        container = bi.positiveContainer,
                        selected = activeHealthFilter == OutletHealthFilter.TERCAPAI,
                        testTag = "indicator_filter_tercapai",
                        onClick = {
                            val next = if (activeHealthFilter == OutletHealthFilter.TERCAPAI) {
                                OutletHealthFilter.ALL
                            } else {
                                OutletHealthFilter.TERCAPAI
                            }
                            onSelectScopeAndFilter(activeTab, next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    StatusIndicatorTile(
                        icon = Icons.Default.Schedule,
                        label = "Time Gone",
                        count = timeGoneCount,
                        accent = bi.info,
                        container = bi.infoContainer,
                        selected = activeHealthFilter == OutletHealthFilter.TIME_GONE,
                        testTag = "indicator_filter_timegone",
                        onClick = {
                            val next = if (activeHealthFilter == OutletHealthFilter.TIME_GONE) {
                                OutletHealthFilter.ALL
                            } else {
                                OutletHealthFilter.TIME_GONE
                            }
                            onSelectScopeAndFilter(activeTab, next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    StatusIndicatorTile(
                        icon = Icons.Default.WarningAmber,
                        label = "Di Bawah",
                        count = diBawahCount,
                        accent = bi.warning,
                        container = bi.warningContainer,
                        selected = activeHealthFilter == OutletHealthFilter.DI_BAWAH_TARGET,
                        testTag = "indicator_filter_dibawah",
                        onClick = {
                            val next = if (activeHealthFilter == OutletHealthFilter.DI_BAWAH_TARGET) {
                                OutletHealthFilter.ALL
                            } else {
                                OutletHealthFilter.DI_BAWAH_TARGET
                            }
                            onSelectScopeAndFilter(activeTab, next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Footer: Compact Benchmark Strip (5W · 13W · LM)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BenchmarkMiniCell(
                        label = "AVG 5W",
                        value = benchmark.avg5wOmset?.let { M245Formatters.compactRp(it, false) } ?: "—",
                        deltaPct = benchmark.delta5wPct,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(bi.borderSubtle)
                    )
                    BenchmarkMiniCell(
                        label = "AVG 13W",
                        value = benchmark.avg13wOmset?.let { M245Formatters.compactRp(it, false) } ?: "—",
                        deltaPct = benchmark.delta13wPct,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(bi.borderSubtle)
                    )
                    BenchmarkMiniCell(
                        label = "LM",
                        value = benchmark.totalLmOmset?.let { M245Formatters.compactRp(it, false) } ?: "—",
                        deltaPct = benchmark.deltaLmPct,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScopeMetricTile(
    label: String,
    value: String,
    subLabel: String,
    accent: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.75.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else bi.borderSubtle
        ),
        modifier = modifier
            .heightIn(min = 60.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subLabel,
                fontFamily = JetBrainsMono,
                fontSize = 9.5.sp,
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StatusIndicatorTile(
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
    val bi = LocalBiColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent else container.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (selected) 1.25.dp else 0.75.dp,
            color = if (selected) accent else bi.borderSubtle.copy(alpha = 0.9f)
        ),
        modifier = modifier
            .heightIn(min = 54.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) Color.White else accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${M245Formatters.fmtInt(count)} Toko",
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                color = if (selected) Color.White else accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BenchmarkMiniCell(
    label: String,
    value: String,
    deltaPct: Double?,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        if (deltaPct != null) {
            val sign = if (deltaPct >= 0.0) "+" else ""
            Text(
                text = "$sign${M245Formatters.fmtDec1(deltaPct)}%",
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.5.sp,
                color = if (deltaPct >= 0.0) bi.positive else bi.negative,
                maxLines = 1
            )
        }
    }
}

/**
 * Dialog aksi massal untuk menandai prioritas dan memperbarui status kunjungan seluruh outlet terpilih.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkOutletStatusDialog(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onApply: (status: OutletFollowUpStatus, isPriority: Boolean, note: String) -> Unit
) {
    var selectedStatus by remember { mutableStateOf(OutletFollowUpStatus.PRIORITAS) }
    var isPriority by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.EditNote,
                contentDescription = "Ubah Status Massal",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Ubah Status ($selectedCount Outlet)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pilih status tindak lanjut untuk diterapkan serentak ke semua outlet terpilih:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        OutletFollowUpStatus.PRIORITAS,
                        OutletFollowUpStatus.DIKUNJUNGI,
                        OutletFollowUpStatus.JANJI_ORDER,
                        OutletFollowUpStatus.SELESAI
                    ).forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = {
                                selectedStatus = st
                                if (st == OutletFollowUpStatus.PRIORITAS) isPriority = true
                            },
                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("bulk_status_chip_${st.code.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tandai semua sebagai Prioritas (★)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = isPriority,
                        onCheckedChange = { isPriority = it },
                        modifier = Modifier.testTag("bulk_priority_switch")
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan tambahan (opsional)") },
                    placeholder = { Text("Contoh: Fokus kejar order minggu ini") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bulk_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(selectedStatus, isPriority, note) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("bulk_status_confirm_btn")
            ) {
                Text("Terapkan ($selectedCount)")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("bulk_status_cancel_btn")
            ) {
                Text("Batal")
            }
        }
    )
}

/**
 * Halaman Ringkasan Khusus Outlet Terpilih:
 * Menampilkan angka agregat gabungan khusus outlet pilihan, aksi cepat (WA, PNG, CSV, Status Massal),
 * dan daftar bernomor yang dapat diklik atau dikurangi langsung.
 */
@Composable
fun SelectedOutletsSummaryPage(
    selectedRows: List<OutletMonitoringRow>,
    followUps: Map<String, OutletFollowUpEntity>,
    isSharingMissionImages: Boolean,
    onBack: () -> Unit,
    onRemoveFromSelection: (String) -> Unit,
    onOpenOutletProfile: (String) -> Unit,
    onShareWhatsApp: (List<OutletMonitoringRow>) -> Unit,
    onShareMissionImages: (List<OutletMonitoringRow>) -> Unit,
    onExportCsv: (List<OutletMonitoringRow>) -> Unit,
    onOpenBulkStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val bi = LocalBiColors.current
    val summary = remember(selectedRows, followUps) {
        OutletDropRiskEngine.summarizeSelectedOutlets(selectedRows, followUps)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .testTag("selected_outlets_summary_page")
    ) {
        // Sub-page Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, bi.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("selected_summary_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali ke daftar outlet"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ringkasan ${summary.count} Outlet Terpilih",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = buildString {
                            append("OA ${summary.oaCount} · Non OA ${summary.nonOaCount}")
                            if (summary.salesmen.isNotEmpty()) {
                                append(" · ${summary.salesmen.size} Salesman")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Aggregate Executive Summary Card
            item(key = "selected_summary_hero") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(0.85.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL OMSET MTD TERPILIH",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = M245Formatters.compactRp(summary.totalCapaiOms),
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 22.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Target ${M245Formatters.compactRp(summary.totalTgtOms)}",
                                    fontFamily = JetBrainsMono,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Gap ${if (summary.totalGapOms >= 0) "+" else ""}${M245Formatters.compactRp(summary.totalGapOms)}",
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (summary.totalGapOms >= 0.0) bi.positive else bi.negative
                                )
                            }
                        }

                        // Compact 5W · 13W · LM + Risk Badges
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BenchmarkMiniCell(
                                    label = "5W",
                                    value = M245Formatters.compactRp(summary.totalAvg5wOms, false),
                                    deltaPct = null,
                                    modifier = Modifier.weight(1f)
                                )
                                BenchmarkMiniCell(
                                    label = "13W",
                                    value = M245Formatters.compactRp(summary.totalAvg13wOms, false),
                                    deltaPct = null,
                                    modifier = Modifier.weight(1f)
                                )
                                BenchmarkMiniCell(
                                    label = "LM",
                                    value = M245Formatters.compactRp(summary.totalAvgLmOms, false),
                                    deltaPct = null,
                                    modifier = Modifier.weight(1f)
                                )
                                BenchmarkMiniCell(
                                    label = "PR MISI",
                                    value = "${summary.pendingMissionCount} Toko",
                                    deltaPct = null,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Quick Share & Bulk Action Buttons (48dp+ touch targets)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onShareMissionImages(selectedRows) },
                                enabled = selectedRows.isNotEmpty() && !isSharingMissionImages,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .heightIn(min = 48.dp)
                                    .testTag("selected_summary_share_png_btn")
                            ) {
                                if (isSharingMissionImages) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(17.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Gambar Misi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onShareWhatsApp(selectedRows) },
                                enabled = selectedRows.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("selected_summary_share_wa_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("WA Teks", maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onExportCsv(selectedRows) },
                                enabled = selectedRows.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("selected_summary_export_csv_btn")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Export CSV", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenBulkStatus,
                                enabled = selectedRows.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("selected_summary_bulk_status_btn")
                            ) {
                                Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Status Massal", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Numbered List of Selected Outlets
            itemsIndexed(selectedRows, key = { _, row -> "sel_summary_${row.key}" }) { index, row ->
                val fu = followUps[row.key]
                Surface(
                    onClick = { onOpenOutletProfile(row.key) },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.75.dp, bi.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("selected_summary_row_${row.key}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "${(index + 1).toString().padStart(2, '0')}. ${row.name}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${row.salesman} · Rayon ${row.rayon} · MTD ${M245Formatters.compactRp(row.capaiOms, false)} · Gap ${M245Formatters.compactFieldAmount(row.gapOms, uppercaseSuffix = true, showPlus = true)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val fuStatus = OutletFollowUpStatus.fromCode(fu?.status)
                            if (fu?.isPriority == true || fuStatus != OutletFollowUpStatus.NONE) {
                                Text(
                                    text = buildString {
                                        if (fu?.isPriority == true) append("★ Prioritas ")
                                        if (fuStatus != OutletFollowUpStatus.NONE) append("[${fuStatus.label}] ")
                                        if (!fu?.note.isNullOrBlank()) append(fu!!.note)
                                    }.trim(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = { onRemoveFromSelection(row.key) },
                            modifier = Modifier.testTag("selected_summary_remove_${row.key}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Keluarkan dari pilihan",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
