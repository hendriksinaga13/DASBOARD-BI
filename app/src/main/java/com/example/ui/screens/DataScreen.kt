package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.DbTransferLogEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.UploadedFileEntity
import com.example.domain.DashboardUiState
import com.example.domain.DbSourceFormat
import com.example.domain.M245Formatters
import com.example.ui.components.CollapsibleDataPanel
import com.example.ui.components.DataHealthUnifiedCard
import com.example.ui.components.DataPanelSection
import com.example.ui.components.PeriodRetentionManagerContent
import com.example.ui.components.ProductMasterManagerSheet
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DataScreen(
    uiState: DashboardUiState,
    onOpenFilePicker: () -> Unit,
    onCancelImport: () -> Unit = {},
    onExportParseErrorsCsv: () -> Unit = {},
    onOpenProductImportPicker: () -> Unit = {},
    onSaveProductMaster: (ProductMasterEntity) -> Unit = {},
    onDeleteProductMaster: (String) -> Unit = {},
    onClearProductMaster: () -> Unit = {},
    onOpenDbPicker: () -> Unit,
    onExportDatabaseBackup: () -> Unit,
    onLoadDemoData: () -> Unit,
    onDeleteFile: (String) -> Unit,
    onExportFilteredCsv: () -> Unit,
    onOptimizeDatabase: () -> Unit = {},
    onRebuildRollups: () -> Unit = {},
    onArchiveOldMonths: () -> Unit = {},
    onChangeHotMonthsRetention: (Int) -> Unit = {},
    onCheckIntegrity: () -> Unit = {},
    onArchiveSinglePeriod: (String) -> Unit = {},
    onDeletePeriodData: (String) -> Unit = {},
    onResetDatabase: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val computed = uiState.computed
    val health = uiState.dbStorageHealth
    var confirmReset by remember { mutableStateOf(false) }
    var showProductManager by remember { mutableStateOf(false) }

    var expandedSection by remember {
        mutableStateOf<DataPanelSection?>(
            if (uiState.files.isEmpty() || uiState.isImporting || uiState.recentParseErrors.isNotEmpty()) {
                DataPanelSection.IMPORT
            } else {
                null
            }
        )
    }

    LaunchedEffect(uiState.isImporting, uiState.recentParseErrors.size) {
        if (uiState.isImporting || uiState.recentParseErrors.isNotEmpty()) {
            expandedSection = DataPanelSection.IMPORT
        }
    }

    LaunchedEffect(uiState.isInspectingDb, uiState.isExportingDb, uiState.isOptimizingDb, uiState.isCheckingIntegrity) {
        if (uiState.isInspectingDb || uiState.isExportingDb || uiState.isOptimizingDb || uiState.isCheckingIntegrity) {
            expandedSection = DataPanelSection.BACKUP
        }
    }

    val isBusyAny = uiState.isImporting ||
        uiState.isInspectingDb ||
        uiState.isExportingDb ||
        uiState.isOptimizingDb ||
        uiState.isArchivingOldMonths ||
        uiState.isRebuildingRollups ||
        uiState.isCheckingIntegrity

    val hasAnyData = uiState.files.isNotEmpty() || computed.totalRowCount > 0 || computed.kpi.masterCount > 0

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("data_screen_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Unified Clickable Data Health Indicator Card
        item(key = "data_health_unified_card") {
            DataHealthUnifiedCard(
                health = health,
                fileCount = uiState.files.size,
                productMasterCount = uiState.productMasterList.size,
                expandedSection = expandedSection,
                isBusy = isBusyAny,
                isCheckingIntegrity = uiState.isCheckingIntegrity,
                hasAnyData = hasAnyData,
                onSelectSection = { target ->
                    expandedSection = if (expandedSection == target) null else target
                },
                onOpenFilePicker = {
                    expandedSection = DataPanelSection.IMPORT
                    onOpenFilePicker()
                },
                onExportDatabaseBackup = {
                    expandedSection = DataPanelSection.BACKUP
                    onExportDatabaseBackup()
                },
                onCheckIntegrity = onCheckIntegrity
            )
        }

        // 2. Collapsible Panel: Impor File Besar & Validasi Error CSV
        item(key = "panel_import") {
            val importBadge = when {
                uiState.isImporting -> "STREAM"
                uiState.recentParseErrors.isNotEmpty() -> "${uiState.recentParseErrors.size} ERR"
                uiState.lastImportRowsPerSec > 0 -> "${M245Formatters.fmtInt(uiState.lastImportRowsPerSec)}/dtk"
                else -> "XLSX/CSV"
            }
            val importBadgeColor = when {
                uiState.recentParseErrors.isNotEmpty() -> bi.negative
                uiState.isImporting -> MaterialTheme.colorScheme.primary
                else -> bi.positive
            }
            CollapsibleDataPanel(
                title = "Impor File Besar & Validasi",
                subtitle = "Streaming XLSX/CSV/TSV · Anti-duplikat faktur · Ekspor Error CSV",
                icon = Icons.Default.UploadFile,
                badgeText = importBadge,
                badgeColor = importBadgeColor,
                expanded = expandedSection == DataPanelSection.IMPORT,
                onToggle = {
                    expandedSection = if (expandedSection == DataPanelSection.IMPORT) null else DataPanelSection.IMPORT
                },
                headerTestTag = "data_panel_import_header"
            ) {
                if (uiState.isImporting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = uiState.importProgressText.ifBlank {
                            "Memproses streaming baris ke SQLite lokal…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (uiState.canCancelImport) {
                        OutlinedButton(
                            onClick = onCancelImport,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = bi.negative),
                            border = BorderStroke(1.dp, bi.negative.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("data_cancel_import_button")
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Batalkan Impor & Bersihkan Data Sementara")
                        }
                    }
                }

                if (!uiState.isImporting && (uiState.lastImportRowsPerSec > 0 || uiState.lastImportDuplicatesSkipped > 0)) {
                    Surface(
                        color = bi.positiveContainer.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.75.dp, bi.positive.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Impor terakhir: ${M245Formatters.fmtInt(uiState.lastImportRowsPerSec)} baris/dtk",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = bi.positive
                            )
                            if (uiState.lastImportDuplicatesSkipped > 0) {
                                Text(
                                    text = "${M245Formatters.fmtInt(uiState.lastImportDuplicatesSkipped)} duplikat dilewati",
                                    fontFamily = JetBrainsMono,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = bi.warning
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onOpenFilePicker,
                    enabled = !isBusyAny,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_import_file_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_import_files))
                }

                OutlinedButton(
                    onClick = onLoadDemoData,
                    enabled = !isBusyAny,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_load_demo_button")
                ) {
                    Icon(Icons.Default.Dataset, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_load_demo))
                }

                if (uiState.recentParseErrors.isNotEmpty()) {
                    HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Error Validasi Impor (${M245Formatters.fmtInt(uiState.recentParseErrors.size)})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = bi.negative
                            )
                            Text(
                                text = "Baris yang dilewati karena tanggal atau nominal tidak valid",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onExportParseErrorsCsv,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = bi.negative),
                        border = BorderStroke(1.dp, bi.negative.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("data_export_errors_csv_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ekspor ${M245Formatters.fmtInt(uiState.recentParseErrors.size)} Error Validasi ke CSV")
                    }

                    uiState.recentParseErrors.take(8).forEach { err ->
                        Column(modifier = Modifier.padding(vertical = 3.dp)) {
                            Text(
                                text = "${err.fileName} · Baris #${err.line}: ${err.reason}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = bi.negative
                            )
                            if (err.raw.isNotBlank()) {
                                Text(
                                    text = err.raw,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.5f))
                    }
                }
            }
        }

        // 3. Collapsible Panel: Retensi Memori RAM & Kelola Periode
        item(key = "panel_retention") {
            CollapsibleDataPanel(
                title = "Retensi RAM & Kelola Periode",
                subtitle = "${health.hotPeriodCount} periode panas di RAM · ${health.periodItems.size} total periode",
                icon = Icons.Default.Memory,
                badgeText = "${uiState.hotMonthsRetention} BLN",
                badgeColor = if (health.hasArchivableOldMonths) bi.warning else MaterialTheme.colorScheme.primary,
                expanded = expandedSection == DataPanelSection.RETENTION,
                onToggle = {
                    expandedSection = if (expandedSection == DataPanelSection.RETENTION) null else DataPanelSection.RETENTION
                },
                headerTestTag = "data_panel_retention_header"
            ) {
                PeriodRetentionManagerContent(
                    health = health,
                    hotMonthsRetention = uiState.hotMonthsRetention,
                    isBusy = isBusyAny,
                    isArchivingOldMonths = uiState.isArchivingOldMonths,
                    onChangeRetention = onChangeHotMonthsRetention,
                    onArchiveOldMonths = onArchiveOldMonths,
                    onArchiveSinglePeriod = onArchiveSinglePeriod,
                    onDeletePeriodData = onDeletePeriodData
                )
            }
        }

        // 4. Collapsible Panel: Master Produk & Daftar File Tersimpan
        item(key = "panel_files") {
            CollapsibleDataPanel(
                title = "Master Produk & Daftar File",
                subtitle = "${uiState.files.size} file LBP/DMP · ${M245Formatters.fmtInt(uiState.productMasterList.size)} SKU master",
                icon = Icons.Default.FolderOpen,
                badgeText = "${uiState.files.size} FILE",
                badgeColor = bi.purple,
                expanded = expandedSection == DataPanelSection.FILES,
                onToggle = {
                    expandedSection = if (expandedSection == DataPanelSection.FILES) null else DataPanelSection.FILES
                },
                headerTestTag = "data_panel_files_header"
            ) {
                // Master Produk quick block
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.75.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Master Produk: ${M245Formatters.fmtInt(uiState.productMasterList.size)} SKU",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onOpenProductImportPicker,
                                enabled = !isBusyAny,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("data_import_product_button")
                            ) {
                                Text("Impor Produk", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { showProductManager = true },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("data_manage_product_button")
                            ) {
                                Text("Kelola Manual", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))

                Text(
                    text = "File Tersimpan (${uiState.files.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (uiState.files.isEmpty()) {
                    Text(
                        text = "Belum ada file yang dimuat. Ketuk Impor File atau muat Data Contoh 3 Periode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.files.forEach { file ->
                        UploadedFileRow(
                            file = file,
                            onDelete = { onDeleteFile(file.fileName) }
                        )
                    }
                }
            }
        }

        // 5. Collapsible Panel: Backup ZIP Terkompresi & Pemeliharaan Database
        item(key = "panel_backup") {
            CollapsibleDataPanel(
                title = "Backup ZIP & Pemeliharaan DB",
                subtitle = "${health.integritySummary} · ${M245Formatters.fmtBytes(health.totalDbBytes)}",
                icon = Icons.Default.Storage,
                badgeText = if (health.integrityOk) "OK" else "CEK",
                badgeColor = if (health.integrityOk) bi.positive else bi.negative,
                expanded = expandedSection == DataPanelSection.BACKUP,
                onToggle = {
                    expandedSection = if (expandedSection == DataPanelSection.BACKUP) null else DataPanelSection.BACKUP
                },
                headerTestTag = "data_panel_backup_header"
            ) {
                if (uiState.isInspectingDb || uiState.isExportingDb || uiState.isOptimizingDb ||
                    uiState.isRebuildingRollups || uiState.isCheckingIntegrity
                ) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = when {
                            uiState.isInspectingDb -> "Memeriksa struktur tabel & isi file backup…"
                            uiState.isExportingDb -> "Menyusun & mengompresi backup SQLite (.m245.zip)…"
                            uiState.isCheckingIntegrity -> "Menjalankan PRAGMA quick_check integritas SQLite…"
                            uiState.isRebuildingRollups -> "Menyusun ulang 3 tabel Rollup cepat di SQLite…"
                            else -> "Menjalankan WAL checkpoint, VACUUM & pembersihan cache…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Backup & Restore buttons
                Button(
                    onClick = onExportDatabaseBackup,
                    enabled = !isBusyAny && hasAnyData,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_export_db_button")
                ) {
                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Backup Database Terkompresi (.m245.zip)")
                }

                OutlinedButton(
                    onClick = onOpenDbPicker,
                    enabled = !isBusyAny,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_import_db_button")
                ) {
                    Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pulihkan Backup (.zip / .db / .sql / .json)")
                }

                HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))

                // Maintenance tools (2-column compact grid)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCheckIntegrity,
                        enabled = !isBusyAny,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("data_check_integrity_button")
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Cek Integritas", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = onRebuildRollups,
                        enabled = !isBusyAny && health.transactionCount > 0,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("data_rebuild_rollups_button")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Segarkan Rollup", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Button(
                    onClick = onOptimizeDatabase,
                    enabled = !isBusyAny,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_optimize_db_button")
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (uiState.isOptimizingDb) "Mengompresi Database…"
                        else "Kompres & Optimalkan DB (VACUUM)"
                    )
                }

                OutlinedButton(
                    onClick = onExportFilteredCsv,
                    enabled = computed.filteredRowCount > 0 && !isBusyAny,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_export_csv_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Ekspor Filter (${M245Formatters.fmtInt(computed.filteredRowCount)} baris) CSV",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (uiState.dbTransferLogs.isNotEmpty()) {
                    HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))
                    Text(
                        text = "Riwayat Backup & Pulihkan (${uiState.dbTransferLogs.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    uiState.dbTransferLogs.take(5).forEachIndexed { idx, log ->
                        DbTransferLogRow(log = log)
                        if (idx < uiState.dbTransferLogs.take(5).lastIndex) {
                            HorizontalDivider(
                                color = bi.borderSubtle.copy(alpha = 0.6f),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))

                if (!confirmReset) {
                    OutlinedButton(
                        onClick = { confirmReset = true },
                        enabled = hasAnyData && !isBusyAny,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = bi.negative),
                        border = BorderStroke(1.dp, bi.negative.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("data_reset_db_button")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_reset_db))
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { confirmReset = false },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Batal")
                        }
                        Button(
                            onClick = {
                                confirmReset = false
                                onResetDatabase()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = bi.negative),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .testTag("data_confirm_reset_db_button")
                        ) {
                            Text("Ya, Hapus Semua")
                        }
                    }
                }
            }
        }
    }

    if (showProductManager) {
        ProductMasterManagerSheet(
            products = uiState.productMasterList,
            onImportProductsClick = {
                showProductManager = false
                onOpenProductImportPicker()
            },
            onSaveProduct = onSaveProductMaster,
            onDeleteProduct = onDeleteProductMaster,
            onClearAllProducts = onClearProductMaster,
            onDismiss = { showProductManager = false }
        )
    }
}

@Composable
private fun DbTransferLogRow(log: DbTransferLogEntity) {
    val bi = LocalBiColors.current
    val isExport = log.direction.equals("EXPORT", ignoreCase = true)
    val badgeBg = if (isExport) bi.positiveContainer else MaterialTheme.colorScheme.primaryContainer
    val badgeFg = if (isExport) bi.positive else MaterialTheme.colorScheme.primary
    val timeLabel = remember(log.createdAt) {
        SimpleDateFormat("dd MMM HH:mm", Locale("id", "ID")).format(Date(log.createdAt))
    }
    val formatLabel = DbSourceFormat.fromCode(log.sourceFormat).label

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = badgeBg,
            shape = RoundedCornerShape(7.dp)
        ) {
            Text(
                text = if (isExport) "ZIP" else log.transferMode,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = badgeFg,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = log.fileName,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val counts = buildList {
                if (log.transactionCount > 0) add("${M245Formatters.fmtInt(log.transactionCount)} trx")
                if (log.outletCount > 0) add("${M245Formatters.fmtInt(log.outletCount)} outlet")
                if (log.configCount > 0 || log.settingCount > 0) add("${log.configCount + log.settingCount} aturan")
            }.joinToString(" · ")
            Text(
                text = "$formatLabel · ${counts.ifBlank { "Kosong" }} · ${M245Formatters.fmtBytes(log.sizeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = timeLabel,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMono,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun UploadedFileRow(
    file: UploadedFileEntity,
    onDelete: () -> Unit
) {
    val bi = LocalBiColors.current
    val isDmp = file.fileType.equals("DMP", ignoreCase = true)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (isDmp) bi.purpleContainer else MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = file.fileType,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (isDmp) bi.purple else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.fileName,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("${M245Formatters.fmtInt(file.rowCount)} baris · ${M245Formatters.fmtBytes(file.sizeBytes)}")
                        if (file.monthsCsv.isNotBlank()) {
                            append(" · ${file.monthsCsv}")
                        }
                        if (file.errorCount > 0) {
                            append(" · ${file.errorCount} skip")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("data_delete_file_${file.fileName}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Hapus ${file.fileName}",
                    tint = bi.negative
                )
            }
        }
    }
}
