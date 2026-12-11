package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.HkCalendarEngine
import com.example.domain.settings.HkDynamicPeriod
import com.example.domain.settings.HkRangeSummary
import com.example.domain.settings.todayIso
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

@Composable
fun HkDynamicPeriodSection(
    hkConfig: HkCalendarConfig,
    activeSummary: HkRangeSummary,
    onSaveDynamicPeriod: (name: String, startDate: String, endDate: String, manualHkOverride: Int?) -> Unit,
    onActivateDynamicPeriod: (periodId: String?) -> Unit,
    onDeleteDynamicPeriod: (periodId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hk_dynamic_period_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RENTANG TANGGAL HK DINAMIS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Atur periode HK bebas (mis. cut-off cabang) & simpan daftar periode",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("hk_add_dynamic_period_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Periode")
            }
        }

        // Mode Otomatis Bulan Kalender vs Periode Dinamis Aktif
        val isAutoCalendar = hkConfig.activePeriodId == null
        Surface(
            color = if (isAutoCalendar) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(
                width = if (isAutoCalendar) 1.5.dp else 1.dp,
                color = if (isAutoCalendar) MaterialTheme.colorScheme.primary else bi.borderSubtle
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { onActivateDynamicPeriod(null) }
                .testTag("hk_mode_auto_calendar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isAutoCalendar) Icons.Default.CheckCircle else Icons.Default.Autorenew,
                    contentDescription = null,
                    tint = if (isAutoCalendar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Otomatis Bulan Kalender",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isAutoCalendar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Mengikuti bulan transaksi LBP terbaru (tgl 1 s/d akhir bulan)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isAutoCalendar) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "AKTIF",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        if (hkConfig.customPeriods.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Belum ada periode HK dinamis tersimpan. Tekan \"+ Periode\" untuk membuat rentang tanggal kustom.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                hkConfig.customPeriods.forEach { period ->
                    val isActive = hkConfig.activePeriodId == period.id
                    val summary = remember(period, hkConfig.pattern, hkConfig.holidays) {
                        HkCalendarEngine.calculatePeriodSummary(period, hkConfig)
                    }
                    DynamicHkPeriodRow(
                        period = period,
                        summary = summary,
                        isActive = isActive,
                        onActivate = { onActivateDynamicPeriod(period.id) },
                        onDelete = { onDeleteDynamicPeriod(period.id) }
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateDynamicHkPeriodDialog(
            hkConfig = hkConfig,
            initialStart = activeSummary.startDate.takeIf { it.length >= 10 } ?: todayIso(),
            initialEnd = activeSummary.endDate.takeIf { it.length >= 10 } ?: todayIso(),
            onSave = { name, start, end, manualOverride ->
                onSaveDynamicPeriod(name, start, end, manualOverride)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }
}

@Composable
private fun DynamicHkPeriodRow(
    period: HkDynamicPeriod,
    summary: HkRangeSummary,
    isActive: Boolean,
    onActivate: () -> Unit,
    onDelete: () -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else bi.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onActivate)
            .testTag("hk_dynamic_period_item_${period.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "${summary.workingDays} HK",
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    color = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = period.name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isActive) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "AKTIF",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${M245Formatters.fmtDateId(period.startDate)} – ${M245Formatters.fmtDateId(period.endDate)}" +
                        if (summary.isManualOverride) " · HK manual" else " · ${summary.totalCalendarDays}h (−${summary.weekendDays} wknd, −${summary.holidayDays} libur)",
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("hk_dynamic_period_delete_${period.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Hapus periode ${period.name}",
                    tint = bi.negative,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CreateDynamicHkPeriodDialog(
    hkConfig: HkCalendarConfig,
    initialStart: String,
    initialEnd: String,
    onSave: (name: String, startDate: String, endDate: String, manualHkOverride: Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val bi = LocalBiColors.current
    var name by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf(initialStart) }
    var endDate by remember { mutableStateOf(initialEnd) }
    var manualHkText by remember { mutableStateOf("") }

    val preview = remember(startDate, endDate, hkConfig) {
        HkCalendarEngine.calculateRange(startDate, endDate, hkConfig)
    }
    val parsedManual = manualHkText.trim().toIntOrNull()?.takeIf { it in 1..366 }
    val effectiveHk = parsedManual ?: preview.workingDays
    val canSave = preview.isValidRange && effectiveHk > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Periode HK Dinamis") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pilih rentang tanggal bebas. Sistem otomatis menghitung HK efektif sesuai pola kerja & tanggal merah, lalu mengaktifkannya ke seluruh modul.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(48) },
                    label = { Text("Nama Periode") },
                    placeholder = { Text("Mis: Periode Des (26 Nov – 25 Des)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hk_dynamic_name_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SharedDatePickerField(
                        label = "Mulai",
                        isoDate = startDate,
                        onDateSelected = { startDate = it },
                        modifier = Modifier.weight(1f),
                        testTagName = "hk_dynamic_start_picker"
                    )
                    SharedDatePickerField(
                        label = "Selesai",
                        isoDate = endDate,
                        onDateSelected = { endDate = it },
                        modifier = Modifier.weight(1f),
                        testTagName = "hk_dynamic_end_picker"
                    )
                }

                Surface(
                    color = if (preview.isValidRange) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        bi.negativeContainer
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (preview.isValidRange) {
                            Text(
                                text = "Hasil Hitung: $effectiveHk HK Efektif" + if (parsedManual != null) " (Manual)" else "",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${preview.totalCalendarDays} hari kalender − ${preview.weekendDays} akhir pekan − ${preview.holidayDays} tgl merah",
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Tanggal Selesai harus sama dengan atau setelah Tanggal Mulai.",
                                style = MaterialTheme.typography.labelSmall,
                                color = bi.negative
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = manualHkText,
                    onValueChange = { raw -> manualHkText = raw.filter { it.isDigit() }.take(3) },
                    label = { Text("Koreksi HK Manual (Opsional)") },
                    placeholder = { Text("Kosongkan untuk pakai otomatis (${preview.workingDays} HK)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hk_dynamic_manual_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalName = name.trim().ifBlank {
                        "${M245Formatters.fmtDateId(startDate)} – ${M245Formatters.fmtDateId(endDate)}"
                    }
                    onSave(finalName, startDate, endDate, parsedManual)
                },
                enabled = canSave,
                modifier = Modifier.testTag("hk_dynamic_save_button")
            ) {
                Text("Simpan & Aktifkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
