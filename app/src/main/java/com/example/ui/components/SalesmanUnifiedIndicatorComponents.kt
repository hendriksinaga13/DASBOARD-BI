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
import androidx.compose.material.icons.filled.AssignmentLate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AggregateBenchmarkSummary
import com.example.domain.KpiSummary
import com.example.domain.M245Formatters
import com.example.domain.ProductReturnStatus
import com.example.domain.SalesmanCoachingEngine
import com.example.domain.SalesmanPaceStatus
import com.example.domain.SalesmanPerformanceRow
import com.example.domain.SalesmanPortfolioKpi
import com.example.domain.SalesmanQuickFilter
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale

/**
 * 1 Kartu Indikator Tim Salesman Terpadu (putih bersih di atas latar abu-abu terang):
 * Menyatukan 4 metrik inti tim (Salesman, Omset/Ach%, Coverage HHT, EC·IPT·VIR),
 * 6 indikator status yang dapat diklik (Kritis, Perlu Kejar, On-Track, Tren Turun, Retur >=5%, Tanpa Target),
 * serta footer Benchmark 5W · 13W · LM.
 */
@Composable
fun SalesmanUnifiedIndicatorCard(
    kpi: KpiSummary,
    portfolio: SalesmanPortfolioKpi,
    benchmark: AggregateBenchmarkSummary,
    totalSalesmanCount: Int,
    activeFilter: SalesmanQuickFilter,
    onSelectFilter: (SalesmanQuickFilter) -> Unit,
    onResetFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val hasActiveFilter = activeFilter != SalesmanQuickFilter.ALL

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.85.dp, bi.borderSubtle),
        shadowElevation = 0.75.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("salesman_unified_indicator_card")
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
                                imageVector = Icons.Default.Groups,
                                contentDescription = "Indikator Tim Salesman",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Indikator Tim Salesman",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ketuk indikator untuk saring tim · HK ${portfolio.elapsedHk}/${portfolio.workingDaysHk}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (hasActiveFilter) {
                    Surface(
                        onClick = onResetFilter,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("salesman_indicator_reset_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset filter indikator salesman",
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

            // Row 1: 4 Executive Team Metrics (Semua, Omset/Ach, Coverage HHT, EC/IPT)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SalesmanScopeTile(
                    label = "Semua Tim",
                    value = M245Formatters.fmtInt(totalSalesmanCount),
                    subLabel = "${portfolio.onTrackCount} On-Track",
                    accent = bi.info,
                    selected = activeFilter == SalesmanQuickFilter.ALL,
                    testTag = "salesman_indicator_all",
                    onClick = { onSelectFilter(SalesmanQuickFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
                SalesmanScopeTile(
                    label = if (portfolio.hasAnyTarget) "Omset · Ach" else "Total Omset",
                    value = M245Formatters.compactRp(kpi.omset, withPrefix = false),
                    subLabel = if (portfolio.hasAnyTarget) M245Formatters.pct(portfolio.teamAchPct) else M245Formatters.fmtKtn(kpi.qtyCarton),
                    accent = MaterialTheme.colorScheme.primary,
                    selected = false,
                    testTag = "salesman_indicator_omset",
                    onClick = { onSelectFilter(SalesmanQuickFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
                SalesmanScopeTile(
                    label = "Cov HHT",
                    value = if (portfolio.totalDmpCount > 0) M245Formatters.pct(portfolio.teamCoverageDmpPct) else "${portfolio.totalOaCount} OA",
                    subLabel = if (portfolio.totalDmpCount > 0) "${portfolio.totalNotYetCount} Blm" else "Aktif",
                    accent = bi.positive,
                    selected = false,
                    testTag = "salesman_indicator_coverage",
                    onClick = { onSelectFilter(SalesmanQuickFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
                SalesmanScopeTile(
                    label = "EC · IPT",
                    value = "${M245Formatters.fmtDec1(portfolio.avgEc)}·${M245Formatters.fmtDec1(portfolio.avgIpt)}",
                    subLabel = "Ret ${M245Formatters.pct(portfolio.returnPct)}",
                    accent = if (portfolio.returnStatus == ProductReturnStatus.KRITIS) bi.negative else bi.purple,
                    selected = false,
                    testTag = "salesman_indicator_ec_ipt",
                    onClick = { onSelectFilter(SalesmanQuickFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.75f))

            // Row 2 & 3: 6 Clickable Coaching Status Indicators (3x2 grid)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SalesmanStatusTile(
                        icon = Icons.Default.ReportProblem,
                        label = "Kritis",
                        count = portfolio.criticalPaceCount,
                        accent = bi.negative,
                        container = bi.negativeContainer,
                        selected = activeFilter == SalesmanQuickFilter.KRITIS,
                        testTag = "salesman_indicator_kritis",
                        onClick = {
                            onSelectFilter(
                                if (activeFilter == SalesmanQuickFilter.KRITIS) SalesmanQuickFilter.ALL
                                else SalesmanQuickFilter.KRITIS
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SalesmanStatusTile(
                        icon = Icons.Default.Speed,
                        label = "Perlu Kejar",
                        count = portfolio.warningPaceCount,
                        accent = bi.warning,
                        container = bi.warningContainer,
                        selected = activeFilter == SalesmanQuickFilter.PERLU_KEJAR,
                        testTag = "salesman_indicator_kejar",
                        onClick = {
                            onSelectFilter(
                                if (activeFilter == SalesmanQuickFilter.PERLU_KEJAR) SalesmanQuickFilter.ALL
                                else SalesmanQuickFilter.PERLU_KEJAR
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SalesmanStatusTile(
                        icon = Icons.Default.CheckCircle,
                        label = "On-Track",
                        count = portfolio.onTrackCount,
                        accent = bi.positive,
                        container = bi.positiveContainer,
                        selected = activeFilter == SalesmanQuickFilter.ON_TRACK,
                        testTag = "salesman_indicator_ontrack",
                        onClick = {
                            onSelectFilter(
                                if (activeFilter == SalesmanQuickFilter.ON_TRACK) SalesmanQuickFilter.ALL
                                else SalesmanQuickFilter.ON_TRACK
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SalesmanStatusTile(
                        icon = Icons.Default.TrendingDown,
                        label = "Tren Turun",
                        count = portfolio.fallingTrendCount,
                        accent = bi.warning,
                        container = bi.warningContainer,
                        selected = activeFilter == SalesmanQuickFilter.TREN_TURUN,
                        testTag = "salesman_indicator_tren_turun",
                        onClick = {
                            onSelectFilter(
                                if (activeFilter == SalesmanQuickFilter.TREN_TURUN) SalesmanQuickFilter.ALL
                                else SalesmanQuickFilter.TREN_TURUN
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SalesmanStatusTile(
                        icon = Icons.Default.WarningAmber,
                        label = "Retur ≥5%",
                        count = portfolio.highReturnSalesmanCount,
                        accent = bi.negative,
                        container = bi.negativeContainer,
                        selected = activeFilter == SalesmanQuickFilter.RETUR_TINGGI,
                        testTag = "salesman_indicator_retur",
                        onClick = {
                            onSelectFilter(
                                if (activeFilter == SalesmanQuickFilter.RETUR_TINGGI) SalesmanQuickFilter.ALL
                                else SalesmanQuickFilter.RETUR_TINGGI
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SalesmanStatusTile(
                        icon = Icons.Default.AssignmentLate,
                        label = "Tanpa Tgt",
                        count = portfolio.noTargetCount,
                        accent = bi.info,
                        container = bi.infoContainer,
                        selected = activeFilter == SalesmanQuickFilter.TANPA_TARGET,
                        testTag = "salesman_indicator_tanpa_target",
                        onClick = {
                            onSelectFilter(
                                if (activeFilter == SalesmanQuickFilter.TANPA_TARGET) SalesmanQuickFilter.ALL
                                else SalesmanQuickFilter.TANPA_TARGET
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Footer: Compact 5W · 13W · LM Benchmark Strip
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
                    SalesmanBenchmarkMiniCell(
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
                    SalesmanBenchmarkMiniCell(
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
                    SalesmanBenchmarkMiniCell(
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
private fun SalesmanScopeTile(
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
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subLabel,
                fontFamily = JetBrainsMono,
                fontSize = 9.sp,
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SalesmanStatusTile(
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
                text = "${M245Formatters.fmtInt(count)} Org",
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
private fun SalesmanBenchmarkMiniCell(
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
 * Popup cepat mencatat hasil coaching salesman langsung masuk ke Aktivitas Harian.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickSalesmanCoachingDialog(
    row: SalesmanPerformanceRow,
    onDismiss: () -> Unit,
    onSave: (focusPoint: String, note: String, isDone: Boolean) -> Unit
) {
    var selectedFocus by remember(row.salesman) {
        mutableStateOf(
            when {
                row.notYetCount > 0 -> "Buka Toko Belum Beli"
                row.returnStatus == ProductReturnStatus.KRITIS -> "Tekan Rasio Retur"
                row.hasTarget && row.gapPerRemainingHk > 0.0 -> "Kejar Gap Harian"
                else -> SalesmanCoachingEngine.COACHING_FOCUS_PRESETS.first()
            }
        )
    }
    var note by remember(row.salesman) { mutableStateOf("") }
    var markDone by remember(row.salesman) { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.EditNote,
                contentDescription = "Catat Coaching Salesman",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column {
                Text(
                    text = "Catat Coaching · ${row.salesman}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Otomatis tersimpan ke Aktivitas Harian",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pilih fokus coaching:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SalesmanCoachingEngine.COACHING_FOCUS_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = selectedFocus == preset,
                            onClick = { selectedFocus = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("salesman_coaching_preset_${preset.lowercase().replace(" ", "_")}")
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Hasil / Komitmen Coaching") },
                    placeholder = { Text("Contoh: Sepakat kunjungi 5 toko belum beli di Rayon R1 besok pagi") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("salesman_coaching_note_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (markDone) "Status: Selesai" else "Status: Perlu Tindak Lanjut",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = markDone,
                        onCheckedChange = { markDone = it },
                        modifier = Modifier.testTag("salesman_coaching_done_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedFocus, note, markDone) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("salesman_coaching_save_btn")
            ) {
                Text("Simpan ke Aktivitas")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("salesman_coaching_cancel_btn")
            ) {
                Text("Batal")
            }
        }
    )
}

/**
 * Halaman Perbandingan Khusus Salesman Terpilih:
 * Menampilkan agregat gabungan, perbandingan ranking & progress bar pencapaian tiap salesman,
 * serta tombol cepat Share WA Rekap dan Export CSV.
 */
@Composable
fun SelectedSalesmenComparisonPage(
    selectedRows: List<SalesmanPerformanceRow>,
    isSinglePeriodScope: Boolean,
    onBack: () -> Unit,
    onRemoveFromSelection: (String) -> Unit,
    onOpenSalesmanProfile: (SalesmanPerformanceRow) -> Unit,
    onShareWhatsApp: (List<SalesmanPerformanceRow>) -> Unit,
    onExportCsv: (List<SalesmanPerformanceRow>) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val bi = LocalBiColors.current
    val summary = remember(selectedRows, isSinglePeriodScope) {
        SalesmanCoachingEngine.summarizeSelectedSalesmen(selectedRows, isSinglePeriodScope)
    }
    val maxOmset = remember(summary.rankedRows) {
        summary.rankedRows.maxOfOrNull { it.omset }?.coerceAtLeast(1.0) ?: 1.0
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .testTag("selected_salesmen_comparison_page")
    ) {
        // Clean Sub-Page Header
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
                    modifier = Modifier.testTag("selected_salesmen_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali ke daftar salesman"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Perbandingan ${summary.count} Salesman",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${summary.onTrackCount} On-Track · ${summary.criticalCount} Kritis/Retur · OA ${summary.totalOa}",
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
            // Aggregate Hero Comparison Card
            item(key = "selected_salesmen_hero") {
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
                                    text = "TOTAL OMSET TERPILIH",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = M245Formatters.compactRp(summary.totalOmset),
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 22.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (summary.hasAnyTarget) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Ach ${M245Formatters.pct(summary.overallAchPct)}",
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (summary.overallAchPct >= 85.0) bi.positive else bi.warning
                                    )
                                    Text(
                                        text = "Gap ${if (summary.totalGapOmset >= 0) "+" else ""}${M245Formatters.compactRp(summary.totalGapOmset)}",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 11.5.sp,
                                        color = if (summary.totalGapOmset >= 0.0) bi.positive else bi.negative
                                    )
                                }
                            }
                        }

                        // Compact Aggregate Metrics Row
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
                                SalesmanBenchmarkMiniCell(
                                    label = "COV OA",
                                    value = if (summary.totalDmp > 0) M245Formatters.pct(summary.overallCoveragePct) else "${summary.totalOa}",
                                    deltaPct = null,
                                    modifier = Modifier.weight(1f)
                                )
                                SalesmanBenchmarkMiniCell(
                                    label = "BLM BELI",
                                    value = "${summary.totalNotYet}",
                                    deltaPct = null,
                                    modifier = Modifier.weight(1f)
                                )
                                SalesmanBenchmarkMiniCell(
                                    label = "AVG EC·IPT",
                                    value = "${M245Formatters.fmtDec1(summary.avgEc)}·${M245Formatters.fmtDec1(summary.avgIpt)}",
                                    deltaPct = null,
                                    modifier = Modifier.weight(1f)
                                )
                                SalesmanBenchmarkMiniCell(
                                    label = "RETUR",
                                    value = M245Formatters.pct(summary.avgReturnPct),
                                    deltaPct = null,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Top vs Needs Attention Callout
                        if (summary.count >= 2 && summary.topPerformer != null && summary.needsAttention != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = bi.positiveContainer.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = "TERTINGGI",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = bi.positive
                                        )
                                        Text(
                                            text = summary.topPerformer.salesman,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = M245Formatters.compactRp(summary.topPerformer.omset),
                                            fontFamily = JetBrainsMono,
                                            fontSize = 10.5.sp,
                                            color = bi.positive
                                        )
                                    }
                                }
                                Surface(
                                    color = bi.negativeContainer.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = "PERLU COACHING",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = bi.negative
                                        )
                                        Text(
                                            text = summary.needsAttention.salesman,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (summary.needsAttention.hasTarget) {
                                                "Ach ${M245Formatters.pct(summary.needsAttention.achPct)}"
                                            } else {
                                                M245Formatters.compactRp(summary.needsAttention.omset)
                                            },
                                            fontFamily = JetBrainsMono,
                                            fontSize = 10.5.sp,
                                            color = bi.negative
                                        )
                                    }
                                }
                            }
                        }

                        // Action Buttons (48dp+)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onShareWhatsApp(summary.rankedRows) },
                                enabled = summary.rankedRows.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .heightIn(min = 48.dp)
                                    .testTag("selected_salesmen_share_wa_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share WA Rekap", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onExportCsv(summary.rankedRows) },
                                enabled = summary.rankedRows.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .heightIn(min = 48.dp)
                                    .testTag("selected_salesmen_export_csv_btn")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Export CSV", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Ranked Comparison Rows
            itemsIndexed(summary.rankedRows, key = { _, row -> "cmp_${row.salesman}" }) { index, row ->
                val ratio = if (row.hasTarget && row.targetOmset > 0.0) {
                    (row.achPct / 100.0).toFloat().coerceIn(0f, 1f)
                } else {
                    (row.omset / maxOmset).toFloat().coerceIn(0f, 1f)
                }
                val paceAccent = when (row.paceStatus) {
                    SalesmanPaceStatus.ON_TRACK, SalesmanPaceStatus.NAIK -> bi.positive
                    SalesmanPaceStatus.KRITIS -> bi.negative
                    SalesmanPaceStatus.PERLU_KEJAR, SalesmanPaceStatus.TURUN -> bi.warning
                    SalesmanPaceStatus.STABIL -> bi.info
                }

                Surface(
                    onClick = { onOpenSalesmanProfile(row) },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.75.dp, bi.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("selected_salesman_cmp_row_${row.salesman}")
                ) {
                    Column(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "#${index + 1} ${row.salesman}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        color = paceAccent.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = row.paceStatus.shortLabel,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = paceAccent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append("Omset ${M245Formatters.compactRp(row.omset)}")
                                        if (row.hasTarget) append(" · Ach ${M245Formatters.pct(row.achPct)}")
                                        if (isSinglePeriodScope && row.hasTarget && row.gapPerRemainingHk > 0.0) {
                                            append(" · Kejar ${M245Formatters.compactRp(row.gapPerRemainingHk, false)}/HK")
                                        }
                                    },
                                    fontFamily = JetBrainsMono,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onRemoveFromSelection(row.salesman) },
                                modifier = Modifier.testTag("selected_salesman_remove_${row.salesman}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Keluarkan ${row.salesman} dari perbandingan",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { ratio },
                            color = paceAccent,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        Text(
                            text = "OA ${row.oa}/${if (row.dmpCount > 0) row.dmpCount else row.oa} · Belum ${row.notYetCount} · EC ${M245Formatters.fmtDec1(row.efektifCall)} · IPT ${M245Formatters.fmtDec1(row.ipt)} · VIR ${String.format(Locale.US, "%.2fx", row.vir)} · Retur ${M245Formatters.pct(row.returnPct)}",
                            fontFamily = JetBrainsMono,
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
