package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DailyActivityEntity
import com.example.domain.DailyActivityAutoGridRenderer
import com.example.domain.DailyActivityShareConfig
import com.example.domain.DailyActivityShareFormat
import com.example.domain.DailyActivityShareRenderers
import com.example.domain.M245Formatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyActivityShareSheet(
    activities: List<DailyActivityEntity>,
    dateScopeLabel: String,
    singleActivityId: Long?,
    isSharing: Boolean,
    onShare: (DailyActivityShareConfig, List<DailyActivityEntity>) -> Unit,
    onCopiedMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bi = LocalBiColors.current
    val clipboardManager = LocalClipboardManager.current

    var format by remember { mutableStateOf(DailyActivityShareFormat.AUTO_GRID_WA) }
    var reportTitle by remember(singleActivityId) {
        mutableStateOf(
            if (singleActivityId != null && activities.size == 1) {
                "Laporan Aktivitas: ${activities.first().categoryLabel}"
            } else {
                "Laporan Daily Activity Supervisor"
            }
        )
    }
    var bossName by remember { mutableStateOf("") }
    var supervisorName by remember { mutableStateOf("") }
    var closingNote by remember { mutableStateOf("") }

    val totalPhotoCount = remember(activities) {
        DailyActivityShareRenderers.collectExistingPhotoPaths(activities).size
    }
    val totalBillingCollected = remember(activities) {
        activities.sumOf { it.billingCollectedAmount.coerceAtLeast(0.0) }
    }
    var includePhotos by remember(totalPhotoCount) { mutableStateOf(totalPhotoCount > 0) }
    var includeGpsMapsLink by remember { mutableStateOf(true) }
    var compactFormat by remember { mutableStateOf(true) }

    val currentConfig = remember(
        format, reportTitle, dateScopeLabel, supervisorName, bossName, closingNote,
        includePhotos, includeGpsMapsLink, compactFormat, singleActivityId
    ) {
        DailyActivityShareConfig(
            format = format,
            reportTitle = reportTitle,
            dateScopeLabel = dateScopeLabel,
            supervisorName = supervisorName,
            bossName = bossName,
            closingNote = closingNote,
            includePhotos = includePhotos && totalPhotoCount > 0,
            includeGpsMapsLink = includeGpsMapsLink,
            compactFormat = compactFormat,
            singleActivityId = singleActivityId
        )
    }

    val previewText = remember(activities, currentConfig) {
        if (currentConfig.format == DailyActivityShareFormat.AUTO_GRID_WA) {
            DailyActivityAutoGridRenderer.buildAutomaticShareText(activities, currentConfig)
        } else {
            DailyActivityShareRenderers.buildWhatsAppText(activities, currentConfig)
        }
    }

    LockedModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("daily_activity_share_sheet")
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Share Daily Activity ke Atasan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append("$dateScopeLabel · ${activities.size} aktivitas")
                            if (totalPhotoCount > 0) append(" · $totalPhotoCount foto")
                            if (totalBillingCollected > 0.0) append(" · Tagih ${M245Formatters.compactRp(totalBillingCollected)}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup share")
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Format Selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PILIH FORMAT LAPORAN",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DailyActivityShareFormat.entries.forEach { item ->
                        val selected = format == item
                        val icon = when (item) {
                            DailyActivityShareFormat.AUTO_GRID_WA -> Icons.Default.GridView
                            DailyActivityShareFormat.WHATSAPP_TEXT_PHOTOS -> Icons.Default.Chat
                            DailyActivityShareFormat.PDF_DOCUMENT -> Icons.Default.PictureAsPdf
                            DailyActivityShareFormat.PNG_CARD -> Icons.Default.Image
                        }
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else bi.borderSubtle
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { format = item }
                                .testTag("daily_share_format_${item.code.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape,
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Include Photos Toggle
                if (totalPhotoCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, bi.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sertakan Bukti Foto ($totalPhotoCount foto)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = when (format) {
                                        DailyActivityShareFormat.AUTO_GRID_WA -> "Gabungkan otomatis jadi Foto Grid berstempel GPS Maps di tiap foto"
                                        DailyActivityShareFormat.WHATSAPP_TEXT_PHOTOS -> "Kirim teks WA sekaligus lampiran foto bukti terpisah"
                                        DailyActivityShareFormat.PDF_DOCUMENT -> "Cetak grid dokumentasi foto di halaman PDF"
                                        DailyActivityShareFormat.PNG_CARD -> "Tampilkan kolase foto di bagian bawah kartu PNG"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = includePhotos,
                                onCheckedChange = { includePhotos = it },
                                modifier = Modifier.testTag("daily_share_include_photos_switch")
                            )
                        }
                    }
                }

                // 2b. GPS & Compact Text Toggles for Automatic Grid WA Format
                if (format == DailyActivityShareFormat.AUTO_GRID_WA) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, bi.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sertakan Link GPS Maps & Tanggal",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Tambahkan koordinat, alamat & tautan Google Maps di teks WA",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = includeGpsMapsLink,
                                    onCheckedChange = { includeGpsMapsLink = it }
                                )
                            }
                            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Format Teks Ringkas Lapangan",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Activity, Salesman, Toko (Channel), Hasil & daftar SKU order",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = compactFormat,
                                    onCheckedChange = { compactFormat = it }
                                )
                            }
                        }
                    }
                }

                // 3. Report Identity & Closing Note
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "IDENTITAS & CATATAN LAPORAN",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = reportTitle,
                        onValueChange = { reportTitle = it },
                        label = { Text("Judul Laporan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = bossName,
                            onValueChange = { bossName = it },
                            label = { Text("Kepada Atasan") },
                            placeholder = { Text("Area Manager") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = supervisorName,
                            onValueChange = { supervisorName = it },
                            label = { Text("Nama Supervisor") },
                            placeholder = { Text("Nama Anda") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = closingNote,
                        onValueChange = { closingNote = it },
                        label = { Text("Catatan / Kendala / Rencana Besok (Opsional)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 4. Live Text Preview
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "PRATINJAU RINGKASAN",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, bi.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            maxLines = 14,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            // Footer Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(previewText))
                        onCopiedMessage("Teks laporan Daily Activity disalin ke clipboard")
                    },
                    enabled = !isSharing && activities.isNotEmpty(),
                    modifier = Modifier
                        .weight(0.42f)
                        .heightIn(min = 48.dp)
                        .testTag("daily_share_copy_text_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Salin Teks", maxLines = 1)
                }
                Button(
                    onClick = { onShare(currentConfig, activities) },
                    enabled = !isSharing && activities.isNotEmpty(),
                    modifier = Modifier
                        .weight(0.58f)
                        .heightIn(min = 48.dp)
                        .testTag("daily_share_send_btn")
                ) {
                    if (isSharing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Menyiapkan…")
                    } else {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kirim ke Atasan", maxLines = 1)
                    }
                }
            }
        }
    }
}
