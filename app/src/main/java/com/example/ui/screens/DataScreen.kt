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
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OfflinePin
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
import com.example.data.local.UploadedFileEntity
import com.example.domain.DashboardUiState
import com.example.domain.M245Formatters
import com.example.ui.components.BiKpiCard
import com.example.ui.components.BiSectionCard
import com.example.ui.components.KpiAccent
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

@Composable
fun DataScreen(
    uiState: DashboardUiState,
    onOpenFilePicker: () -> Unit,
    onLoadDemoData: () -> Unit,
    onDeleteFile: (String) -> Unit,
    onExportFilteredCsv: () -> Unit,
    onResetDatabase: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val computed = uiState.computed
    var confirmReset by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("data_screen_list"),
        contentPadding = PaddingValues(14.dp),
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
                        text = "Sedang memproses dan memvalidasi baris ke database lokal…",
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
            BiSectionCard(
                title = "Ekspor & Pemeliharaan Database",
                subtitle = "Bagikan data transaksi terfilter ke Excel/WhatsApp atau bersihkan penyimpanan"
            ) {
                OutlinedButton(
                    onClick = onExportFilteredCsv,
                    enabled = computed.filteredRowCount > 0,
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
                        enabled = uiState.files.isNotEmpty() || computed.totalRowCount > 0,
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
