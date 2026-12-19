package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.domain.DatabaseStorageHealth
import com.example.domain.M245Formatters
import com.example.domain.PeriodStorageItem
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

enum class DataPanelSection {
    IMPORT,
    RETENTION,
    FILES,
    BACKUP
}

@Composable
fun DataHealthUnifiedCard(
    health: DatabaseStorageHealth,
    fileCount: Int,
    productMasterCount: Int,
    expandedSection: DataPanelSection?,
    isBusy: Boolean,
    isCheckingIntegrity: Boolean,
    hasAnyData: Boolean,
    onSelectSection: (DataPanelSection) -> Unit,
    onOpenFilePicker: () -> Unit,
    onExportDatabaseBackup: () -> Unit,
    onCheckIntegrity: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val heapRatio = remember(health.heapUsedMb, health.heapMaxMb) {
        (health.heapUsedMb.toFloat() / health.heapMaxMb.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    }
    val ramBarColor = when {
        heapRatio >= 0.85f -> bi.negative
        heapRatio >= 0.70f -> bi.warning
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("data_health_unified_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row: Offline Engine Status + 1-tap Integrity Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kesehatan Data Offline",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "SQLite ${health.journalMode} · Hybrid ${health.hotMonthsLimit} Bln RAM + Rollup",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = onCheckIntegrity,
                    enabled = !isBusy && !isCheckingIntegrity,
                    color = if (health.integrityOk) bi.positiveContainer else bi.negativeContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        (if (health.integrityOk) bi.positive else bi.negative).copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("data_health_integrity_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (health.integrityOk) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                            contentDescription = "Cek integritas SQLite",
                            tint = if (health.integrityOk) bi.positive else bi.negative,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = when {
                                isCheckingIntegrity -> "Cek…"
                                health.integrityOk -> "SQLite OK"
                                else -> "Perlu Cek"
                            },
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (health.integrityOk) bi.positive else bi.negative
                        )
                    }
                }
            }

            // Telemetry bar: RAM heap + Loaded vs Total rows + DB Size
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.75.dp, bi.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Memori RAM: ${health.heapUsedMb}/${health.heapMaxMb} MB",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "DB: ${M245Formatters.fmtBytes(health.totalDbBytes)}",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    LinearProgressIndicator(
                        progress = { heapRatio },
                        color = ramBarColor,
                        trackColor = bi.borderSubtle.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Di RAM: ${M245Formatters.fmtInt(health.loadedRamTxCount)} / ${M245Formatters.fmtInt(health.transactionCount)} baris",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (health.coldPeriodCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${health.coldPeriodCount} bln di Rollup",
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 6 Clickable Indicator Tiles (2 rows x 3 cols)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DataHealthTile(
                        label = "File",
                        value = M245Formatters.fmtInt(fileCount),
                        accentColor = MaterialTheme.colorScheme.primary,
                        isActive = expandedSection == DataPanelSection.FILES,
                        onClick = { onSelectSection(DataPanelSection.FILES) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("data_tile_files")
                    )
                    DataHealthTile(
                        label = "Baris LBP",
                        value = formatCompactCount(health.transactionCount),
                        accentColor = bi.info,
                        isActive = expandedSection == DataPanelSection.IMPORT,
                        onClick = { onSelectSection(DataPanelSection.IMPORT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("data_tile_rows")
                    )
                    DataHealthTile(
                        label = "Master DMP",
                        value = formatCompactCount(health.outletCount),
                        accentColor = bi.purple,
                        isActive = expandedSection == DataPanelSection.FILES,
                        onClick = { onSelectSection(DataPanelSection.FILES) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("data_tile_dmp")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DataHealthTile(
                        label = "SKU Master",
                        value = formatCompactCount(productMasterCount),
                        accentColor = MaterialTheme.colorScheme.secondary,
                        isActive = expandedSection == DataPanelSection.FILES,
                        onClick = { onSelectSection(DataPanelSection.FILES) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("data_tile_sku")
                    )
                    DataHealthTile(
                        label = "RAM Panas",
                        value = "${health.hotPeriodCount}/${health.hotMonthsLimit} Bln",
                        accentColor = if (health.hasArchivableOldMonths) bi.warning else bi.positive,
                        isActive = expandedSection == DataPanelSection.RETENTION,
                        onClick = { onSelectSection(DataPanelSection.RETENTION) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("data_tile_retention")
                    )
                    DataHealthTile(
                        label = "Bisa Dihemat",
                        value = M245Formatters.fmtBytes(health.reclaimableBytes),
                        accentColor = if (health.reclaimableBytes > 1024L * 1024L) bi.warning else bi.positive,
                        isActive = expandedSection == DataPanelSection.BACKUP,
                        onClick = { onSelectSection(DataPanelSection.BACKUP) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("data_tile_reclaim")
                    )
                }
            }

            // Quick 1-tap Primary Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenFilePicker,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("data_quick_import_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Impor File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onExportDatabaseBackup,
                    enabled = !isBusy && hasAnyData,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("data_quick_backup_button")
                ) {
                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Backup ZIP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun DataHealthTile(
    label: String,
    value: String,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        onClick = onClick,
        color = if (isActive) accentColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (isActive) 1.25.dp else 0.75.dp,
            color = if (isActive) accentColor.copy(alpha = 0.7f) else bi.borderSubtle
        ),
        modifier = modifier.defaultMinSize(minHeight = 56.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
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
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CollapsibleDataPanel(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeText: String? = null,
    badgeColor: Color = MaterialTheme.colorScheme.primary,
    expanded: Boolean,
    onToggle: () -> Unit,
    headerTestTag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag(headerTestTag),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = badgeColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!badgeText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = badgeColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Lipat $title" else "Buka $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))
                    content()
                }
            }
        }
    }
}

@Composable
fun PeriodRetentionManagerContent(
    health: DatabaseStorageHealth,
    hotMonthsRetention: Int,
    isBusy: Boolean,
    isArchivingOldMonths: Boolean,
    onChangeRetention: (Int) -> Unit,
    onArchiveOldMonths: () -> Unit,
    onArchiveSinglePeriod: (String) -> Unit,
    onDeletePeriodData: (String) -> Unit
) {
    val bi = LocalBiColors.current
    val options = remember { listOf(3, 4, 6, 12) }
    var confirmBulkArchive by remember { mutableStateOf(false) }
    var pendingDeletePeriod by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Batas Bulan Panas di Memori RAM",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Muat bulan terbaru ke RAM agar cepat & hemat memori. Bulan lebih lama tetap aman di SQLite & dimuat otomatis jika dipilih di filter bulan.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { months ->
                val selected = hotMonthsRetention == months
                Surface(
                    onClick = { if (!selected) onChangeRetention(months) },
                    enabled = !isBusy,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else bi.borderSubtle
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("data_retention_${months}m_chip")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "$months Bln",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Rollup table stats row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactRollupStat(
                label = "Rollup Bulanan",
                value = M245Formatters.fmtInt(health.monthlyRollupCount),
                modifier = Modifier.weight(1f)
            )
            CompactRollupStat(
                label = "Mingguan 13W",
                value = M245Formatters.fmtInt(health.weeklyRollupCount),
                modifier = Modifier.weight(1f)
            )
            CompactRollupStat(
                label = "Katalog SKU",
                value = M245Formatters.fmtInt(health.skuRecencyCount),
                modifier = Modifier.weight(1f)
            )
        }

        // Bulk archive older than retention limit
        if (health.hasArchivableOldMonths) {
            if (!confirmBulkArchive) {
                Button(
                    onClick = { confirmBulkArchive = true },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_archive_old_months_button")
                ) {
                    Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isArchivingOldMonths) {
                            "Mengarsipkan Bulan Lama…"
                        } else {
                            "Rekap ${health.archivablePeriodCount} Bulan Lama (> $hotMonthsRetention Bln)"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Surface(
                    color = bi.warningContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, bi.warning.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Kunci rekap bulanan untuk ${health.archivablePeriodCount} periode lama (${M245Formatters.fmtInt(health.archivableRowCount)} baris) dan kompres SQLite? Detail transaksi tetap disimpan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { confirmBulkArchive = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Batal")
                            }
                            Button(
                                onClick = {
                                    confirmBulkArchive = false
                                    onArchiveOldMonths()
                                },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("data_confirm_archive_old_months_button")
                            ) {
                                Text("Ya, Arsipkan")
                            }
                        }
                    }
                }
            }
        }

        // Per-period storage table
        if (health.periodItems.isNotEmpty()) {
            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))
            Text(
                text = "Daftar Periode di Database (${health.periodItems.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            health.periodItems.forEach { item ->
                PeriodStorageRow(
                    item = item,
                    isBusy = isBusy,
                    isConfirmingDelete = pendingDeletePeriod == item.periode,
                    onArchive = { onArchiveSinglePeriod(item.periode) },
                    onRequestDelete = { pendingDeletePeriod = item.periode },
                    onCancelDelete = { pendingDeletePeriod = null },
                    onConfirmDelete = {
                        pendingDeletePeriod = null
                        onDeletePeriodData(item.periode)
                    }
                )
            }
        }
    }
}

@Composable
private fun PeriodStorageRow(
    item: PeriodStorageItem,
    isBusy: Boolean,
    isConfirmingDelete: Boolean,
    onArchive: () -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val bi = LocalBiColors.current
    val statusBg = when {
        item.isHotInRam -> bi.positiveContainer
        item.isArchived -> bi.purpleContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val statusFg = when {
        item.isHotInRam -> bi.positive
        item.isArchived -> bi.purple
        else -> MaterialTheme.colorScheme.primary
    }
    val statusText = when {
        item.isHotInRam -> "Panas · RAM"
        item.isArchived -> "Terarsip"
        else -> "Dingin · Rollup"
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.75.dp, bi.borderSubtle)
                ) {
                    Text(
                        text = item.periode,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(color = statusBg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = statusText,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = statusFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (item.hasRollup) {
                            Text(
                                text = "Rollup Aktif",
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "${M245Formatters.fmtInt(item.rawRowCount)} baris · ${M245Formatters.compactRp(item.netOmset)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!item.isArchived && item.rawRowCount > 0) {
                    IconButton(
                        onClick = onArchive,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("data_archive_period_${item.periode}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Archive,
                            contentDescription = "Arsipkan periode ${item.periode}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onRequestDelete,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("data_delete_period_${item.periode}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Hapus periode ${item.periode}",
                        tint = bi.negative,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            if (isConfirmingDelete) {
                HorizontalDivider(color = bi.borderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Hapus ${item.periode} permanen?",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = bi.negative,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onCancelDelete,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Batal", fontSize = 12.sp)
                    }
                    Button(
                        onClick = onConfirmDelete,
                        colors = ButtonDefaults.buttonColors(containerColor = bi.negative),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("data_confirm_delete_period_${item.periode}")
                    ) {
                        Text("Hapus", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactRollupStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatCompactCount(count: Int): String = when {
    count >= 1_000_000 -> String.format(java.util.Locale("id", "ID"), "%.1f Jt", count / 1_000_000.0)
    count >= 10_000 -> String.format(java.util.Locale("id", "ID"), "%.1f rb", count / 1_000.0)
    else -> M245Formatters.fmtInt(count)
}
