package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.OutletFollowUpEntity
import com.example.domain.M245Formatters
import com.example.domain.OutletDropRadarCounts
import com.example.domain.OutletDropRiskEngine
import com.example.domain.OutletFollowUpStatus
import com.example.domain.OutletHealthFilter
import com.example.domain.OutletMonitoringRow
import com.example.domain.OutletRiskSeverity
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

/**
 * Radar ringkas Toko Drop (>=30%) dan Lama Tidak Order (>=14h) di puncak layar Outlet.
 * Ketuk salah satu kotak untuk langsung menyaring daftar toko bermasalah dalam 1 ketuk.
 */
@Composable
fun OutletDropRadarCard(
    radar: OutletDropRadarCounts,
    activeFilter: OutletHealthFilter,
    onSelectFilter: (OutletHealthFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    if (radar.drop30Count == 0 && radar.dormant14dCount == 0 && radar.priorityCount == 0) return

    val bi = LocalBiColors.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("outlet_drop_radar_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (radar.drop30Count > 0 || radar.dormant14dCount > 0) {
                bi.negative.copy(alpha = 0.35f)
            } else {
                bi.borderSubtle
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Radar Toko Drop",
                        tint = if (radar.drop30Count > 0) bi.negative else bi.warning,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Radar Toko Perlu Tindakan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (radar.totalDropRiskGapRp > 0.0) {
                    Surface(
                        color = bi.negativeContainer,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "Potensi Gap ${M245Formatters.compactRp(radar.totalDropRiskGapRp, false)}",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = bi.negative,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RadarFilterTile(
                    icon = Icons.Default.TrendingDown,
                    label = "Drop ≥30%",
                    count = radar.drop30Count,
                    accent = bi.negative,
                    selected = activeFilter == OutletHealthFilter.DROP_30,
                    onClick = {
                        onSelectFilter(
                            if (activeFilter == OutletHealthFilter.DROP_30) OutletHealthFilter.ALL else OutletHealthFilter.DROP_30
                        )
                    },
                    testTag = "radar_filter_drop30",
                    modifier = Modifier.weight(1f)
                )
                RadarFilterTile(
                    icon = Icons.Default.EventBusy,
                    label = "Lama ≥14h",
                    count = radar.dormant14dCount,
                    accent = bi.warning,
                    selected = activeFilter == OutletHealthFilter.LAMA_14H,
                    onClick = {
                        onSelectFilter(
                            if (activeFilter == OutletHealthFilter.LAMA_14H) OutletHealthFilter.ALL else OutletHealthFilter.LAMA_14H
                        )
                    },
                    testTag = "radar_filter_lama14h",
                    modifier = Modifier.weight(1f)
                )
                RadarFilterTile(
                    icon = Icons.Default.Star,
                    label = "Prioritas",
                    count = radar.priorityCount,
                    accent = MaterialTheme.colorScheme.primary,
                    selected = activeFilter == OutletHealthFilter.PRIORITAS,
                    onClick = {
                        onSelectFilter(
                            if (activeFilter == OutletHealthFilter.PRIORITAS) OutletHealthFilter.ALL else OutletHealthFilter.PRIORITAS
                        )
                    },
                    testTag = "radar_filter_prioritas",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RadarFilterTile(
    icon: ImageVector,
    label: String,
    count: Int,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.75.dp,
            color = if (selected) accent else bi.borderSubtle
        ),
        modifier = modifier
            .heightIn(min = 66.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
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
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    fontSize = 10.5.sp,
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
                fontSize = 13.5.sp,
                color = if (selected) Color.White else accent,
                maxLines = 1
            )
        }
    }
}

/**
 * Popup cepat 1 layar untuk update Status Kunjungan, Catatan Lapangan, Prioritas,
 * dan opsional langsung masuk ke Aktivitas Harian Supervisor.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickOutletActionDialog(
    row: OutletMonitoringRow,
    existingFollowUp: OutletFollowUpEntity?,
    initialStatus: OutletFollowUpStatus,
    onDismiss: () -> Unit,
    onSave: (
        status: OutletFollowUpStatus,
        isPriority: Boolean,
        note: String,
        alsoLogToDailyActivity: Boolean
    ) -> Unit
) {
    val bi = LocalBiColors.current
    val risk = remember(row, existingFollowUp) { OutletDropRiskEngine.assess(row, existingFollowUp) }

    var selectedStatus by remember(row.key, initialStatus) { mutableStateOf(initialStatus) }
    var isPriority by remember(row.key, existingFollowUp, initialStatus) {
        mutableStateOf(
            (existingFollowUp?.isPriority == true) || initialStatus == OutletFollowUpStatus.PRIORITAS
        )
    }
    var note by remember(row.key, existingFollowUp) {
        mutableStateOf(existingFollowUp?.note.orEmpty())
    }
    var logToDailyActivity by remember(row.key, initialStatus) {
        mutableStateOf(
            initialStatus == OutletFollowUpStatus.DIKUNJUNGI ||
                initialStatus == OutletFollowUpStatus.JANJI_ORDER ||
                initialStatus == OutletFollowUpStatus.SELESAI
        )
    }

    val quickNotePresets = listOf(
        "Janji order minggu ini",
        "Stok di toko masih cukup",
        "Sudah masuk order baru",
        "Pemilik tidak di tempat"
    )

    val riskColor = when (risk.severity) {
        OutletRiskSeverity.KRITIS -> bi.negative
        OutletRiskSeverity.WASPADA -> bi.warning
        OutletRiskSeverity.AMAN -> bi.positive
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (selectedStatus == OutletFollowUpStatus.DIKUNJUNGI || selectedStatus == OutletFollowUpStatus.SELESAI) {
                    Icons.Default.CheckCircle
                } else {
                    Icons.Default.EditNote
                },
                contentDescription = "Aksi Cepat Toko",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${row.salesman} · Rayon ${row.rayon}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = riskColor.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${risk.severity.label}: ${risk.primaryReason}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = riskColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                Text(
                    text = "Status Kunjungan",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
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
                                if (st == OutletFollowUpStatus.DIKUNJUNGI || st == OutletFollowUpStatus.JANJI_ORDER || st == OutletFollowUpStatus.SELESAI) {
                                    logToDailyActivity = true
                                }
                            },
                            label = { Text(st.label, fontSize = 12.sp) },
                            modifier = Modifier.testTag("quick_status_${st.code.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan lapangan / hasil kunjungan") },
                    placeholder = { Text("Tulis hasil diskusi, kendala, atau janji order…") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_outlet_note_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickNotePresets.forEach { preset ->
                        FilterChip(
                            selected = note.equals(preset, ignoreCase = true),
                            onClick = { note = preset },
                            label = { Text(preset, fontSize = 11.sp) }
                        )
                    }
                }

                Surface(
                    onClick = { logToDailyActivity = !logToDailyActivity },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("quick_log_daily_activity_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = logToDailyActivity,
                            onCheckedChange = { logToDailyActivity = it }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "Simpan juga ke Aktivitas Harian",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Otomatis masuk rekap Evaluasi Sore atasan",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(selectedStatus, isPriority, note, logToDailyActivity)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_outlet_save_button")
            ) {
                Text("Simpan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}
