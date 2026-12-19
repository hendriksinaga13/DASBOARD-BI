package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.OutletFollowUpStatus
import com.example.domain.OutletMonitoringRow
import com.example.domain.PendingShareBatch
import com.example.domain.ShareDetectedKind
import com.example.domain.ShareImportTarget
import com.example.domain.ShareReceiverEngine
import com.example.domain.ShareReceiverMode
import com.example.domain.StagedShareItem
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareReceiverSheet(
    batch: PendingShareBatch,
    onChangeTarget: (itemId: String, target: ShareImportTarget) -> Unit,
    onRemoveItem: (itemId: String) -> Unit,
    onConfirmDataImport: () -> Unit,
    onRouteToDailyActivity: () -> Unit,
    onRouteToCompetitorSurvey: () -> Unit,
    onRouteToOutletNote: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bi = LocalBiColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (batch.mode == ShareReceiverMode.FIELD_MEDIA) {
                                    Icons.Default.Image
                                } else {
                                    Icons.Default.FileDownload
                                },
                                contentDescription = "Kiriman Masuk",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (batch.mode == ShareReceiverMode.FIELD_MEDIA) {
                                "Kiriman Lapangan Masuk"
                            } else {
                                "Pratinjau File Kiriman"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                batch.isScanning -> batch.statusMessage.ifBlank { "Memindai jenis file masuk…" }
                                batch.mode == ShareReceiverMode.FIELD_MEDIA -> "Pilih modul tujuan untuk menyimpan foto atau catatan"
                                else -> "Otomatis membuka Kelola Data setelah impor selesai"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("share_receiver_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup pratinjau kiriman"
                    )
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            if (batch.isScanning) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.75.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = batch.statusMessage.ifBlank { "Menyalin & mendeteksi format file…" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Mendukung Excel (.xlsx), CSV, TXT, Backup DB, JSON, SQL, dan Foto.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (batch.mode == ShareReceiverMode.FIELD_MEDIA) {
                FieldMediaRoutingContent(
                    batch = batch,
                    onRouteToDailyActivity = onRouteToDailyActivity,
                    onRouteToCompetitorSurvey = onRouteToCompetitorSurvey,
                    onRouteToOutletNote = onRouteToOutletNote,
                    onDismiss = onDismiss
                )
            } else {
                DataFilesPreviewContent(
                    batch = batch,
                    onChangeTarget = onChangeTarget,
                    onRemoveItem = onRemoveItem,
                    onConfirmDataImport = onConfirmDataImport,
                    onDismiss = onDismiss
                )
            }
        }
    }
}

@Composable
private fun DataFilesPreviewContent(
    batch: PendingShareBatch,
    onChangeTarget: (String, ShareImportTarget) -> Unit,
    onRemoveItem: (String) -> Unit,
    onConfirmDataImport: () -> Unit,
    onDismiss: () -> Unit
) {
    val bi = LocalBiColors.current
    val validItems = batch.validDataItems
    val invalidCount = batch.items.count { !it.isSupported }
    val isSingleDb = validItems.size == 1 && validItems.first().isDatabaseTarget

    // Quick batch metrics
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = bi.positiveContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "File valid",
                    tint = bi.positive,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${validItems.size} File Siap Impor",
                    fontFamily = JetBrainsMono,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = bi.positive
                )
            }
        }
        if (invalidCount > 0) {
            Surface(
                color = bi.negativeContainer,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "File tidak didukung",
                        tint = bi.negative,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$invalidCount Dilewati",
                        fontFamily = JetBrainsMono,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = bi.negative
                    )
                }
            }
        }
    }

    // Staged files list
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        batch.items.forEach { item ->
            StagedShareItemCard(
                item = item,
                onChangeTarget = { target -> onChangeTarget(item.id, target) },
                onRemove = { onRemoveItem(item.id) }
            )
        }
    }

    // Action bar (48dp+ touch targets)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .weight(0.38f)
                .heightIn(min = 48.dp)
                .testTag("share_receiver_cancel_button")
        ) {
            Text("Batal")
        }
        Button(
            onClick = onConfirmDataImport,
            enabled = validItems.isNotEmpty(),
            modifier = Modifier
                .weight(0.62f)
                .heightIn(min = 48.dp)
                .testTag("share_receiver_confirm_import_button")
        ) {
            Icon(
                imageVector = if (isSingleDb) Icons.Default.Storage else Icons.Default.FileDownload,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = when {
                    validItems.isEmpty() -> "Tidak Ada File Valid"
                    isSingleDb -> "Buka Pratinjau DB"
                    validItems.size == 1 -> "Impor Sekarang"
                    else -> "Impor ${validItems.size} File"
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StagedShareItemCard(
    item: StagedShareItem,
    onChangeTarget: (ShareImportTarget) -> Unit,
    onRemove: () -> Unit
) {
    val bi = LocalBiColors.current
    val (accentColor, badgeContainer, icon) = when (item.detectedKind) {
        ShareDetectedKind.LBP_SALES -> Triple(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, Icons.Default.TableChart)
        ShareDetectedKind.DMP_OUTLET -> Triple(bi.positive, bi.positiveContainer, Icons.Default.Storefront)
        ShareDetectedKind.PRODUCT_MASTER -> Triple(bi.warning, bi.warningContainer, Icons.Default.Inventory2)
        ShareDetectedKind.DATABASE_SQLITE, ShareDetectedKind.DATABASE_JSON -> Triple(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer, Icons.Default.Storage)
        ShareDetectedKind.DATABASE_SQL_DUMP -> Triple(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer, Icons.Default.Code)
        ShareDetectedKind.DYNAMIC_KPI_TEMPLATE -> Triple(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, Icons.Default.Tune)
        ShareDetectedKind.FIELD_PHOTO -> Triple(bi.positive, bi.positiveContainer, Icons.Default.Image)
        ShareDetectedKind.FIELD_TEXT -> Triple(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, Icons.Default.Description)
        ShareDetectedKind.UNSUPPORTED -> Triple(bi.negative, bi.negativeContainer, Icons.Default.ErrorOutline)
    }

    Surface(
        color = if (item.isSupported) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        } else {
            bi.negativeContainer.copy(alpha = 0.4f)
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 0.85.dp,
            color = if (item.isSupported) bi.borderSubtle else bi.negative.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("staged_share_item_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = badgeContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = item.detectedKind.label,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = badgeContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.detectedKind.shortBadge,
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = ShareReceiverEngine.formatFileSize(item.sizeBytes),
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_staged_share_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Hapus file dari antrean",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = item.errorReason ?: item.previewSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (item.isSupported) MaterialTheme.colorScheme.onSurfaceVariant else bi.negative
            )

            // Allow 1-tap override for tabular Excel/CSV/TXT files (LBP/DMP vs Master Produk)
            if (item.canSwitchTabularTarget) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = item.selectedTarget == ShareImportTarget.AUTO_LBP_DMP,
                        onClick = { onChangeTarget(ShareImportTarget.AUTO_LBP_DMP) },
                        label = { Text("Penjualan / Outlet (LBP/DMP)", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("share_target_lbpdmp_${item.id}")
                    )
                    FilterChip(
                        selected = item.selectedTarget == ShareImportTarget.PRODUCT_MASTER,
                        onClick = { onChangeTarget(ShareImportTarget.PRODUCT_MASTER) },
                        label = { Text("Master Produk (SKU)", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = bi.warningContainer,
                            selectedLabelColor = bi.warning
                        ),
                        modifier = Modifier.testTag("share_target_produk_${item.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldMediaRoutingContent(
    batch: PendingShareBatch,
    onRouteToDailyActivity: () -> Unit,
    onRouteToCompetitorSurvey: () -> Unit,
    onRouteToOutletNote: () -> Unit,
    onDismiss: () -> Unit
) {
    val bi = LocalBiColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (batch.photoItems.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                batch.photoItems.take(5).forEach { photo ->
                    StagedPhotoThumbnail(filePath = photo.stagedFilePath, contentDesc = photo.displayName)
                }
            }
        }

        if (batch.sharedText.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.75.dp, bi.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (batch.sharedSubject.isNotBlank()) {
                        Text(
                            text = batch.sharedSubject,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = batch.sharedText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        FieldDestinationCard(
            icon = Icons.Default.Assignment,
            title = "Aktivitas Harian",
            subtitle = "Lampirkan ${if (batch.photoItems.isNotEmpty()) "${batch.photoItems.size} foto bukti" else "catatan"} ke laporan harian Supervisor",
            accent = MaterialTheme.colorScheme.primary,
            container = MaterialTheme.colorScheme.primaryContainer,
            testTag = "share_route_daily_activity",
            onClick = onRouteToDailyActivity
        )

        FieldDestinationCard(
            icon = Icons.Default.Visibility,
            title = "Survei Kompetitor",
            subtitle = "Catat promo, harga, atau foto display kompetitor di lapangan",
            accent = bi.warning,
            container = bi.warningContainer,
            testTag = "share_route_competitor_survey",
            onClick = onRouteToCompetitorSurvey
        )

        FieldDestinationCard(
            icon = Icons.Default.Storefront,
            title = "Catatan Follow-Up Outlet",
            subtitle = "Pilih toko lalu simpan sebagai catatan kunjungan atau tindak lanjut",
            accent = bi.positive,
            container = bi.positiveContainer,
            testTag = "share_route_outlet_note",
            onClick = onRouteToOutletNote
        )

        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("share_media_cancel_button")
        ) {
            Text("Batal")
        }
    }
}

@Composable
private fun FieldDestinationCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    container: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(0.85.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = container,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StagedPhotoThumbnail(
    filePath: String,
    contentDesc: String
) {
    var bitmap by remember(filePath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(filePath) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeFile(filePath, opts)
            }.getOrNull()
        }
    }
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDesc,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(76.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Default.Image,
                contentDescription = contentDesc,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

/**
 * Dialog cepat untuk memilih Outlet saat meneruskan catatan teks/foto dari WhatsApp ke Follow-Up Outlet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SharedOutletNotePickerDialog(
    initialNote: String,
    outlets: List<OutletMonitoringRow>,
    onDismiss: () -> Unit,
    onSave: (
        row: OutletMonitoringRow,
        status: OutletFollowUpStatus,
        isPriority: Boolean,
        note: String,
        alsoLogToDailyActivity: Boolean
    ) -> Unit
) {
    val bi = LocalBiColors.current
    var query by remember { mutableStateOf("") }
    var selectedOutlet by remember { mutableStateOf<OutletMonitoringRow?>(null) }
    var selectedStatus by remember { mutableStateOf(OutletFollowUpStatus.PRIORITAS) }
    var note by remember(initialNote) { mutableStateOf(initialNote) }
    var alsoLogDaily by remember { mutableStateOf(true) }

    val filteredOutlets = remember(query, outlets) {
        val q = query.trim().lowercase()
        val source = if (q.isEmpty()) outlets else outlets.filter {
            it.name.lowercase().contains(q) ||
                it.outletNo.lowercase().contains(q) ||
                it.salesman.lowercase().contains(q) ||
                it.rayon.lowercase().contains(q)
        }
        source.take(40)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Simpan Catatan ke Outlet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari nama toko, kode, atau salesman…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Cari outlet") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shared_outlet_note_search")
                )

                if (selectedOutlet != null) {
                    val chosen = selectedOutlet!!
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = chosen.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${chosen.salesman} · Rayon ${chosen.rayon}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            TextButton(onClick = { selectedOutlet = null }) {
                                Text("Ganti")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredOutlets, key = { it.key }) { row ->
                            Surface(
                                onClick = { selectedOutlet = row },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(0.75.dp, bi.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(
                                        text = row.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${row.salesman} · ${row.rayon}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        OutletFollowUpStatus.PRIORITAS,
                        OutletFollowUpStatus.DIKUNJUNGI,
                        OutletFollowUpStatus.JANJI_ORDER,
                        OutletFollowUpStatus.SELESAI
                    ).forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan dari Share") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shared_outlet_note_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Catat juga ke Aktivitas Harian",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = alsoLogDaily,
                        onCheckedChange = { alsoLogDaily = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = selectedOutlet ?: return@Button
                    onSave(
                        target,
                        selectedStatus,
                        selectedStatus == OutletFollowUpStatus.PRIORITAS,
                        note.trim(),
                        alsoLogDaily
                    )
                },
                enabled = selectedOutlet != null,
                modifier = Modifier.testTag("shared_outlet_note_save_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
