package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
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
import com.example.ui.components.BiKpiCard
import com.example.ui.components.BiSectionCard
import com.example.ui.components.KpiAccent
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
    onResetDatabase: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val computed = uiState.computed
    var confirmReset by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }
    var showProductManager by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("data_screen_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "offline_banner") {
            Surface(
                color = bi.positiveContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, bi.positive.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.OfflinePin,
                        contentDescription = null,
                        tint = bi.positive,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mode Lokal Offline Aktif (Tanpa Login)",
                            style = MaterialTheme.typography.titleSmall,
                            color = bi.positive
                        )
                        Text(
                            text = "Seluruh transaksi LBP & master DMP tersimpan permanen di database SQLite HP Anda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item(key = "storage_kpis") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BiKpiCard(
                    label = "File Tersimpan",
                    value = M245Formatters.fmtInt(uiState.files.size),
                    subtitle = "${computed.allMonths.size} periode terdeteksi",
                    accent = KpiAccent.BRAND,
                    modifier = Modifier.weight(1f)
                )
                BiKpiCard(
                    label = "Total Baris LBP",
                    value = M245Formatters.fmtInt(computed.totalRowCount),
                    subtitle = "Master DMP: ${M245Formatters.fmtInt(computed.kpi.masterCount)} toko",
                    accent = KpiAccent.INFO,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "import_section") {
            BiSectionCard(
                title = "Impor File LBP / DMP / Snapshot (.db)",
                subtitle = "Mendukung pemisah Tab, Titik Koma (;), Koma (,), Pipe (|), dan JSON .db"
            ) {
                if (uiState.isImporting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = uiState.importProgressText.ifBlank {
                            "Sedang memproses dan memvalidasi baris ke database lokal…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Button(
                    onClick = onOpenFilePicker,
                    enabled = !uiState.isImporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_import_file_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_import_files))
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onLoadDemoData,
                    enabled = !uiState.isImporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_load_demo_button")
                ) {
                    Icon(Icons.Default.Dataset, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_load_demo))
                }
            }
        }

        item(key = "product_master_section") {
            BiSectionCard(
                title = stringResource(R.string.data_product_section_title),
                subtitle = stringResource(R.string.data_product_section_subtitle)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "${M245Formatters.fmtInt(uiState.productMasterList.size)} SKU Master Tersimpan",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Kolom: Kode/PCODE, Nama Produk, Divisi, Subbrand, Kemasan, Satuan, Harga",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onOpenProductImportPicker,
                    enabled = !uiState.isImporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_import_product_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_import_products))
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = { showProductManager = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_manage_product_button")
                ) {
                    Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Kelola & Tambah Produk Manual (${uiState.productMasterList.size})")
                }
            }
        }

        item(key = "db_transfer_section") {
            val isBusy = uiState.isImporting || uiState.isInspectingDb || uiState.isExportingDb
            val hasAnyData = uiState.files.isNotEmpty() || computed.totalRowCount > 0 || computed.kpi.masterCount > 0
            BiSectionCard(
                title = stringResource(R.string.data_db_section_title),
                subtitle = stringResource(R.string.data_db_section_subtitle)
            ) {
                if (uiState.isInspectingDb || uiState.isExportingDb) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (uiState.isInspectingDb) {
                            "Memeriksa struktur tabel & isi file database…"
                        } else {
                            "Menyusun file cadangan SQLite mandiri (.db)…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Button(
                    onClick = onOpenDbPicker,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_import_db_button")
                ) {
                    Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_import_db))
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onExportDatabaseBackup,
                    enabled = !isBusy && hasAnyData,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_export_db_button")
                ) {
                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_export_db))
                }
            }
        }

        item(key = "files_header") {
            Text(
                text = "Daftar File di Database Lokal (${uiState.files.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (uiState.files.isEmpty()) {
            item(key = "no_files_card") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada file yang dimuat. Gunakan tombol Pilih File di atas atau muat Data Contoh 3 Periode.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(uiState.files, key = { it.fileName }) { file ->
                UploadedFileRow(
                    file = file,
                    onDelete = { onDeleteFile(file.fileName) }
                )
            }
        }

        if (uiState.recentParseErrors.isNotEmpty()) {
            item(key = "parse_errors_card") {
                BiSectionCard(
                    title = "Catatan Validasi Impor (${uiState.recentParseErrors.size})",
                    subtitle = "Baris yang dilewati karena format tanggal/nominal tidak valid"
                ) {
                    uiState.recentParseErrors.take(15).forEach { err ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "${err.fileName} · Baris #${err.line}: ${err.reason}",
                                style = MaterialTheme.typography.labelMedium,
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
                        HorizontalDivider(color = bi.borderSubtle)
                    }
                }
            }
        }

        item(key = "export_and_maintenance") {
            val health = uiState.dbStorageHealth
            val isBusyMaintenance = uiState.isOptimizingDb ||
                uiState.isArchivingOldMonths ||
                uiState.isRebuildingRollups ||
                uiState.isImporting ||
                uiState.isInspectingDb ||
                uiState.isExportingDb
            BiSectionCard(
                title = "Ekspor & Pemeliharaan Database",
                subtitle = "Tabel rekap cepat SQLite (Rollup), arsip > 4 bulan & kompresi VACUUM"
            ) {
                // Storage & Engine Health Summary
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.75.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Mesin: SQLite ${health.journalMode} · Streaming + Rollup",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "RAM ${health.heapUsedMb}/${health.heapMaxMb} MB",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Ukuran DB + WAL: ${formatStorageBytes(health.totalDbBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Bisa dihemat: ${formatStorageBytes(health.reclaimableBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (health.reclaimableBytes > 1024L * 1024L) bi.warning else bi.positive
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Stage 2: Rollup Tables & 4-Month Retention Summary
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        0.75.dp,
                        if (health.hasArchivableOldMonths) bi.warning.copy(alpha = 0.5f) else bi.borderSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tabel Rekap Cepat (Rollup SQLite)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                color = if (health.archivedPeriodCount > 0) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    bi.positiveContainer
                                },
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (health.archivedPeriodCount > 0) {
                                        "Arsip ${health.archivedPeriodCount} bln"
                                    } else {
                                        "3 Tabel Aktif"
                                    },
                                    fontFamily = JetBrainsMono,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (health.archivedPeriodCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        bi.positive
                                    },
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RollupMetricPill(
                                label = "Bulanan",
                                value = M245Formatters.fmtInt(health.monthlyRollupCount),
                                modifier = Modifier.weight(1f)
                            )
                            RollupMetricPill(
                                label = "Mingguan 13W",
                                value = M245Formatters.fmtInt(health.weeklyRollupCount),
                                modifier = Modifier.weight(1f)
                            )
                            RollupMetricPill(
                                label = "Katalog SKU",
                                value = M245Formatters.fmtInt(health.skuRecencyCount),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))

                        if (health.hasArchivableOldMonths) {
                            Text(
                                text = "Retensi 4 bln panas: ${health.hotPeriodCount} bln aktif · ${health.archivablePeriodCount} bln lama (${M245Formatters.fmtInt(health.archivableRowCount)} baris) siap diarsipkan",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = bi.warning
                            )
                            if (health.archivablePeriodsLabel.isNotBlank()) {
                                Text(
                                    text = "Periode lama (> 4 bln): ${health.archivablePeriodsLabel}",
                                    fontFamily = JetBrainsMono,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = buildString {
                                    append("Retensi 4 bln optimal · ${health.hotPeriodCount} periode aktif detail penuh")
                                    if (health.archivedPeriodCount > 0) {
                                        append(" · ${health.archivedPeriodCount} periode lama sudah terarsip")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = bi.positive
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (uiState.isArchivingOldMonths || uiState.isRebuildingRollups || uiState.isOptimizingDb) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when {
                            uiState.isArchivingOldMonths ->
                                "Meringkas periode > 4 bulan ke arsip permanen & menjalankan VACUUM…"
                            uiState.isRebuildingRollups ->
                                "Menyusun ulang 3 tabel rekap cepat langsung di SQLite…"
                            else ->
                                "Menjalankan WAL checkpoint, VACUUM & pembersihan cache…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // 2-step Manual Archive > 4 Months Control
                if (!confirmArchive) {
                    Button(
                        onClick = { confirmArchive = true },
                        enabled = !isBusyMaintenance && health.hasArchivableOldMonths,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (health.hasArchivableOldMonths) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("data_archive_old_months_button")
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                uiState.isArchivingOldMonths -> "Mengarsipkan Bulan Lama…"
                                health.hasArchivableOldMonths ->
                                    "Arsipkan ${health.archivablePeriodCount} Bulan Lama (> 4 Bln)"
                                else -> "Arsipkan Bulan Lama (> 4 Bulan)"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Surface(
                        color = bi.warningContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, bi.warning.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Konfirmasi Arsip Bulan Lama",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = bi.warning
                            )
                            Text(
                                text = "Ringkas ${health.archivablePeriodCount} periode lama (${M245Formatters.fmtInt(health.archivableRowCount)} baris faktur) ke rekap bulanan & kompres DB (VACUUM)? Detail transaksi tetap disimpan agar perbandingan LM/LY & 13W tetap akurat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { confirmArchive = false },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Batal")
                                }
                                Button(
                                    onClick = {
                                        confirmArchive = false
                                        onArchiveOldMonths()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .height(48.dp)
                                        .testTag("data_confirm_archive_old_months_button")
                                ) {
                                    Text("Ya, Arsipkan")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onRebuildRollups,
                    enabled = !isBusyMaintenance && health.transactionCount > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_rebuild_rollups_button")
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (uiState.isRebuildingRollups) "Menyusun Tabel Rekap…"
                        else "Segarkan Tabel Rekap (Rollup)"
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onOptimizeDatabase,
                    enabled = !isBusyMaintenance,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_optimize_db_button")
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (uiState.isOptimizingDb) "Mengoptimalkan Database…"
                        else "Optimalkan & Kompres Database (VACUUM)"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onExportFilteredCsv,
                    enabled = computed.filteredRowCount > 0 && !isBusyMaintenance,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("data_export_csv_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ekspor Transaksi Filter (${M245Formatters.fmtInt(computed.filteredRowCount)} baris) ke CSV")
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!confirmReset) {
                    OutlinedButton(
                        onClick = { confirmReset = true },
                        enabled = (uiState.files.isNotEmpty() || computed.totalRowCount > 0) && !isBusyMaintenance,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = bi.negative),
                        border = BorderStroke(1.dp, bi.negative.copy(alpha = 0.7f)),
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

        if (uiState.dbTransferLogs.isNotEmpty()) {
            item(key = "db_transfer_history") {
                BiSectionCard(
                    title = "Riwayat Import & Backup DB (${uiState.dbTransferLogs.size})",
                    subtitle = "Catatan aktivitas pindah & pemulihan database lokal"
                ) {
                    uiState.dbTransferLogs.take(6).forEachIndexed { idx, log ->
                        DbTransferLogRow(log = log)
                        if (idx < uiState.dbTransferLogs.take(6).lastIndex) {
                            HorizontalDivider(
                                color = bi.borderSubtle,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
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
                text = if (isExport) "BACKUP" else log.transferMode,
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
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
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
                            append(" · Periode: ${file.monthsCsv}")
                        }
                        if (file.errorCount > 0) {
                            append(" · ${file.errorCount} skip")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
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

@Composable
private fun RollupMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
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
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatStorageBytes(bytes: Long): String = M245Formatters.fmtBytes(bytes.coerceAtLeast(0L))

