package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RayonAliasEntity
import com.example.domain.M245Formatters
import com.example.domain.RayonAuditReport
import com.example.domain.RayonConflictFinding
import com.example.domain.RayonDistributionRow
import com.example.domain.RayonNormalizationEngine
import com.example.domain.RayonUnmappedFinding
import com.example.domain.RayonVariantFinding
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RayonAuditSheet(
    report: RayonAuditReport,
    aliases: List<RayonAliasEntity>,
    activeSelectedRayons: Set<String>,
    onApplyRayonFilter: (String) -> Unit,
    onSaveAlias: (rawLabel: String, canonicalRayon: String, note: String) -> Unit,
    onDeleteAlias: (rawKey: String) -> Unit,
    onExportAuditCsv: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bi = LocalBiColors.current
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Ringkasan, 1 = Temuan, 2 = Alias DB

    var rawInput by remember { mutableStateOf("") }
    var canonicalInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    LockedModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.rayon_audit_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${report.canonicalRayonCount} Rayon Kanonik · Skor ${M245Formatters.pct(report.healthScorePct)} terpetakan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("rayon_audit_close_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup audit filter rayon")
                }
            }

            Spacer(Modifier.height(8.dp))

            // 3 Sub-tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AuditTabChip(
                    label = "Ringkasan",
                    icon = Icons.Default.Map,
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rayon_audit_tab_summary")
                )
                AuditTabChip(
                    label = "Temuan (${report.totalFindingsBadgeCount})",
                    icon = Icons.Default.FactCheck,
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rayon_audit_tab_findings")
                )
                AuditTabChip(
                    label = "Alias (${aliases.size})",
                    icon = Icons.Default.Rule,
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rayon_audit_tab_aliases")
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 320.dp, max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    0 -> SummaryTabContent(
                        report = report,
                        activeSelectedRayons = activeSelectedRayons,
                        onApplyRayonFilter = onApplyRayonFilter,
                        onJumpToFindings = { activeTab = 1 }
                    )

                    1 -> FindingsTabContent(
                        report = report,
                        onMergeConflictToDmp = { conflict ->
                            onSaveAlias(
                                conflict.lbpRayon,
                                conflict.dmpRayon,
                                "Disamakan dari konflik LBP vs DMP (${conflict.outletName})"
                            )
                        },
                        onMergeVariants = { variant ->
                            variant.rawVariants
                                .filter { !it.equals(variant.canonicalRayon, ignoreCase = true) }
                                .forEach { raw ->
                                    onSaveAlias(raw, variant.canonicalRayon, "Penggabungan varian format Rayon")
                                }
                        },
                        onPrefillAlias = { raw, canonical ->
                            rawInput = raw
                            canonicalInput = canonical
                            activeTab = 2
                        }
                    )

                    else -> AliasesTabContent(
                        report = report,
                        aliases = aliases,
                        rawInput = rawInput,
                        canonicalInput = canonicalInput,
                        noteInput = noteInput,
                        onRawChange = { rawInput = it },
                        onCanonicalChange = { canonicalInput = it },
                        onNoteChange = { noteInput = it },
                        onSave = {
                            if (rawInput.isNotBlank() && canonicalInput.isNotBlank()) {
                                onSaveAlias(rawInput.trim(), canonicalInput.trim(), noteInput.trim())
                                rawInput = ""
                                canonicalInput = ""
                                noteInput = ""
                            }
                        },
                        onDelete = onDeleteAlias
                    )
                }
            }

            // Bottom Footer Bar
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onExportAuditCsv,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("rayon_audit_export_csv_btn")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ekspor CSV Audit")
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("rayon_audit_done_btn")
                ) {
                    Text("Selesai")
                }
            }
        }
    }
}

@Composable
private fun SummaryTabContent(
    report: RayonAuditReport,
    activeSelectedRayons: Set<String>,
    onApplyRayonFilter: (String) -> Unit,
    onJumpToFindings: () -> Unit
) {
    val bi = LocalBiColors.current
    val healthColor = when {
        report.healthScorePct >= 95.0 && report.lbpDmpConflicts.isEmpty() -> bi.positive
        report.healthScorePct >= 80.0 -> bi.warning
        else -> bi.negative
    }

    // Health Card
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kesehatan Data Filter Rayon",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${M245Formatters.fmtInt(report.totalTxCount)} baris LBP · ${M245Formatters.fmtInt(report.totalMasterCount)} outlet DMP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = M245Formatters.pct(report.healthScorePct),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.ExtraBold,
                    color = healthColor
                )
            }
            LinearProgressIndicator(
                progress = { (report.healthScorePct / 100.0).toFloat().coerceIn(0f, 1f) },
                color = healthColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AuditMetricTile(
                    label = "Rayon Aktif",
                    value = "${report.canonicalRayonCount}",
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                AuditMetricTile(
                    label = "Fallback Auto",
                    value = "${report.totalFallbackCount}",
                    accentColor = bi.positive,
                    modifier = Modifier.weight(1f)
                )
                AuditMetricTile(
                    label = "Konflik",
                    value = "${report.lbpDmpConflicts.size}",
                    accentColor = if (report.lbpDmpConflicts.isEmpty()) bi.positive else bi.warning,
                    modifier = Modifier.weight(1f)
                )
                AuditMetricTile(
                    label = "Kosong",
                    value = "${report.unmappedTxCount + report.unmappedMasterCount}",
                    accentColor = if (report.unmappedTxCount + report.unmappedMasterCount == 0) bi.positive else bi.negative,
                    modifier = Modifier.weight(1f)
                )
            }

            if (report.totalFallbackCount > 0 || report.totalFindingsBadgeCount > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onJumpToFindings)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (report.totalIssueCount > 0) Icons.Default.WarningAmber else Icons.Default.AutoFixHigh,
                            contentDescription = null,
                            tint = if (report.totalIssueCount > 0) bi.warning else bi.positive,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = buildString {
                                if (report.totalFallbackCount > 0) {
                                    append("${report.fallbackFromDmpTxCount} LBP diisi otomatis dari DMP & ${report.fallbackFromSalesmanTxCount} dari Salesman. ")
                                }
                                if (report.totalFindingsBadgeCount > 0) {
                                    append("Ketuk untuk tinjau ${report.totalFindingsBadgeCount} temuan audit.")
                                }
                            }.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    // Distribution per canonical Rayon
    Text(
        text = "Distribusi per Rayon Kanonik (${report.distribution.size})",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )

    if (report.distribution.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Belum ada data Rayon yang terdeteksi. Muat file LBP/DMP untuk memulai audit.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
    } else {
        report.distribution.forEach { row ->
            val isFiltered = activeSelectedRayons.any {
                RayonNormalizationEngine.normalizeKey(it) == RayonNormalizationEngine.normalizeKey(row.rayon)
            }
            RayonDistributionCard(
                row = row,
                isFiltered = isFiltered,
                onFilterClick = { onApplyRayonFilter(row.rayon) }
            )
        }
    }
}

@Composable
private fun RayonDistributionCard(
    row: RayonDistributionRow,
    isFiltered: Boolean,
    onFilterClick: () -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isFiltered) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isFiltered) 1.5.dp else 1.dp,
            color = if (isFiltered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rayon_audit_row_${row.rayon}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = row.rayon,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (row.fallbackTxCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = bi.positiveContainer
                            ) {
                                Text(
                                    text = "+${row.fallbackTxCount} auto",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = bi.positive,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${row.salesmanCount} Sales · ${row.oaCount}/${row.masterCount} OA · ${row.notYetCount} Blm Beli" +
                            if (row.surveyCount > 0) " · ${row.surveyCount} Survey" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onFilterClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("rayon_audit_filter_btn_${row.rayon}")
                ) {
                    Icon(Icons.Default.FilterAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isFiltered) "Aktif" else "Filter", style = MaterialTheme.typography.labelMedium)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = M245Formatters.compactRp(row.omset),
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${M245Formatters.fmtKtn(row.carton)} · ${M245Formatters.fmtInt(row.txCount)} baris",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FindingsTabContent(
    report: RayonAuditReport,
    onMergeConflictToDmp: (RayonConflictFinding) -> Unit,
    onMergeVariants: (RayonVariantFinding) -> Unit,
    onPrefillAlias: (raw: String, canonical: String) -> Unit
) {
    val bi = LocalBiColors.current
    val hasAny = report.lbpDmpConflicts.isNotEmpty() ||
        report.variantGroups.isNotEmpty() ||
        report.unmappedEntities.isNotEmpty() ||
        report.totalFallbackCount > 0

    if (!hasAny) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = bi.positiveContainer.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, bi.positive.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = bi.positive,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "Data Rayon Bersih & Konsisten",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = bi.positive
                )
                Text(
                    text = "Tidak ditemukan konflik LBP vs DMP, duplikat nama Rayon, maupun baris tanpa Rayon.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    // 1. Automatic Fallback Info Card
    if (report.totalFallbackCount > 0) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = bi.positiveContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, bi.positive.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = bi.positive)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${M245Formatters.fmtInt(report.totalFallbackCount)} Transaksi LBP Dipulihkan Otomatis",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = bi.positive
                    )
                    Text(
                        text = "${report.fallbackFromDmpTxCount} baris diisi dari Master Outlet DMP dan ${report.fallbackFromSalesmanTxCount} baris dari Rayon dominan Salesman sehingga tetap tampil akurat saat filter Rayon aktif.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    // 2. LBP vs DMP Conflicts
    if (report.lbpDmpConflicts.isNotEmpty()) {
        Text(
            text = "Konflik Rayon LBP vs DMP (${report.lbpDmpConflicts.size})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = bi.warning
        )
        report.lbpDmpConflicts.take(25).forEach { c ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, bi.warning.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = c.outletName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Sales: ${c.salesman} · ${c.txCount} trx · ${M245Formatters.compactRp(c.omset)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(shape = RoundedCornerShape(6.dp), color = bi.negativeContainer) {
                            Text(
                                text = "LBP: ${c.lbpRayon}",
                                style = MaterialTheme.typography.labelSmall,
                                color = bi.negative,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                        Surface(shape = RoundedCornerShape(6.dp), color = bi.positiveContainer) {
                            Text(
                                text = "DMP: ${c.dmpRayon}",
                                style = MaterialTheme.typography.labelSmall,
                                color = bi.positive,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onMergeConflictToDmp(c) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Samakan ke DMP (${c.dmpRayon})", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    // 3. Variant Spelling / Case Groups
    if (report.variantGroups.isNotEmpty()) {
        Text(
            text = "Varian Penulisan / Format Rayon (${report.variantGroups.size})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        report.variantGroups.forEach { v ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Standar: ${v.canonicalRayon}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (v.isAutoMergedByCase) bi.positiveContainer else bi.warningContainer
                        ) {
                            Text(
                                text = if (v.isAutoMergedByCase) "Otomatis Disatukan" else "Mirip / Typo",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (v.isAutoMergedByCase) bi.positive else bi.warning,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = "Varian ditemukan: ${v.rawVariants.joinToString(" · ")} (${v.totalRows} baris)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!v.isAutoMergedByCase) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { onMergeVariants(v) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Satukan ke ${v.canonicalRayon}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    // 4. Unmapped Entities (Still "—")
    if (report.unmappedEntities.isNotEmpty()) {
        Text(
            text = "Entitas Tanpa Rayon (${report.unmappedEntities.size})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = bi.negative
        )
        report.unmappedEntities.take(25).forEach { u ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, bi.negative.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = u.outletName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${u.source} · Sales: ${u.salesman} · Kab: ${u.kabupaten}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = M245Formatters.compactRp(u.omset),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${u.txCount} trx",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (report.unmappedEntities.size > 25) {
            Text(
                text = "…dan ${report.unmappedEntities.size - 25} entitas lainnya tersedia lengkap pada Ekspor CSV Audit.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AliasesTabContent(
    report: RayonAuditReport,
    aliases: List<RayonAliasEntity>,
    rawInput: String,
    canonicalInput: String,
    noteInput: String,
    onRawChange: (String) -> Unit,
    onCanonicalChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: (String) -> Unit
) {
    // Form to add alias rule
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Tambah Aturan Pemetaan Alias Rayon",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Satukan kode atau typo Rayon (mis. \"R-01\" → \"Rayon 1\") secara permanen di database lokal.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = rawInput,
                onValueChange = onRawChange,
                label = { Text("Nama / Kode Rayon Asal (Mentah)") },
                placeholder = { Text("Contoh: R-01 atau RAYON UTARA ") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rayon_alias_raw_input")
            )
            if (report.allRawRayonLabels.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    report.allRawRayonLabels.take(8).forEach { rawOpt ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.clickable { onRawChange(rawOpt) }
                        ) {
                            Text(
                                text = rawOpt,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = canonicalInput,
                onValueChange = onCanonicalChange,
                label = { Text("Rayon Standar (Kanonik Tujuan)") },
                placeholder = { Text("Contoh: Rayon 1") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rayon_alias_canonical_input")
            )
            if (report.allCanonicalRayonLabels.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    report.allCanonicalRayonLabels.take(8).forEach { canOpt ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.clickable { onCanonicalChange(canOpt) }
                        ) {
                            Text(
                                text = canOpt,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteInput,
                onValueChange = onNoteChange,
                label = { Text("Catatan (Opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onSave,
                enabled = rawInput.isNotBlank() && canonicalInput.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("rayon_alias_save_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Simpan Aturan Alias ke DB")
            }
        }
    }

    // List of saved aliases
    Text(
        text = "Aturan Alias Tersimpan (${aliases.size})",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
    if (aliases.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Belum ada aturan alias tersimpan. Normalisasi spasi & huruf besar/kecil tetap berjalan otomatis.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp)
            )
        }
    } else {
        aliases.forEach { alias ->
            val affected = report.aliasUsageCounts[alias.rawKey] ?: 0
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rayon_alias_item_${alias.rawKey}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = alias.rawLabel.ifBlank { alias.rawKey },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("→", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = alias.canonicalRayon,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = buildString {
                                append("$affected baris ternormalisasi")
                                if (alias.note.isNotBlank()) append(" · ${alias.note}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onDelete(alias.rawKey) },
                        modifier = Modifier.testTag("rayon_alias_delete_${alias.rawKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Hapus aturan alias rayon",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditTabChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
            .heightIn(min = 42.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AuditMetricTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}
