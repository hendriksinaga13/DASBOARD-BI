package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.OutletFollowUpEntity
import com.example.domain.M245Formatters
import com.example.domain.OutletFollowUpStatus
import com.example.domain.OutletHealthStatus
import com.example.domain.OutletProfileDetail
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OutletProfileSheet(
    profile: OutletProfileDetail,
    followUp: OutletFollowUpEntity?,
    onTogglePriority: () -> Unit,
    onSaveFollowUp: (status: OutletFollowUpStatus, isPriority: Boolean, note: String, nextVisitDate: String) -> Unit,
    onShareWhatsApp: () -> Unit,
    onFilterDashboard: () -> Unit,
    surveyCount: Int = 0,
    onOpenCompetitorSurvey: () -> Unit,
    stockCardCount: Int = 0,
    onOpenStockCard: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bi = LocalBiColors.current

    var draftStatus by remember(profile.key, followUp?.updatedAt) {
        mutableStateOf(OutletFollowUpStatus.fromCode(followUp?.status))
    }
    var draftPriority by remember(profile.key, followUp?.updatedAt) {
        mutableStateOf(followUp?.isPriority == true)
    }
    var draftNote by remember(profile.key, followUp?.updatedAt) {
        mutableStateOf(followUp?.note.orEmpty())
    }
    var draftNextVisit by remember(profile.key, followUp?.updatedAt) {
        mutableStateOf(followUp?.nextVisitDate.orEmpty())
    }
    var showAllTransactions by remember(profile.key) { mutableStateOf(false) }

    val mon = profile.monitoring
    val health = mon?.healthStatus ?: if (profile.lifetimeOmset > 0.0) {
        OutletHealthStatus.TERCAPAI
    } else {
        OutletHealthStatus.BELUM_BELI
    }
    val (healthBg, healthFg) = when (health) {
        OutletHealthStatus.TERCAPAI -> bi.positiveContainer to bi.positive
        OutletHealthStatus.TIME_GONE -> bi.infoContainer to bi.info
        OutletHealthStatus.DI_BAWAH_TARGET -> bi.warningContainer to bi.warning
        OutletHealthStatus.BELUM_BELI -> bi.negativeContainer to bi.negative
    }

    LockedModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(color = healthBg, shape = CircleShape) {
                                Text(
                                    text = health.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = healthFg,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                            if (profile.outletNo.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "#${profile.outletNo}",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("outlet_profile_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Metadata Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetaTagChip("Salesman", profile.salesman)
                    if (profile.rayon != "—") MetaTagChip("Rayon", profile.rayon)
                    if (profile.kabupaten != "—") MetaTagChip("Kab", profile.kabupaten)
                    if (profile.kecamatan != "—") MetaTagChip("Kec", profile.kecamatan)
                    if (profile.channel != "—") MetaTagChip("Channel", profile.channel)
                    if (profile.tipe != "—") MetaTagChip("Tipe", profile.tipe)
                    if (profile.kreditLimit > 0.0) {
                        MetaTagChip("Kredit", M245Formatters.compactRp(profile.kreditLimit))
                    }
                    if (profile.lastOrderDate.isNotBlank()) {
                        MetaTagChip("Terakhir Order", M245Formatters.fmtDateId(profile.lastOrderDate))
                    }
                }

                // Quick Action Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            draftPriority = !draftPriority
                            onTogglePriority()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("outlet_profile_priority_toggle")
                    ) {
                        Icon(
                            imageVector = if (draftPriority) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Prioritas",
                            tint = if (draftPriority) bi.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (draftPriority) "Prioritas" else "Tandai",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 12.sp
                        )
                    }
                    OutlinedButton(
                        onClick = onShareWhatsApp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("outlet_profile_share_wa")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Kirim WA",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kirim WA", maxLines = 1, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onFilterDashboard,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("outlet_profile_filter_dashboard")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterAlt,
                            contentDescription = "Filter",
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Filter BI", maxLines = 1, fontSize = 12.sp)
                    }
                }

                // Quick Entry to Kartu Stok & Competitor Survey (Pre-filled for this Outlet)
                OutlinedButton(
                    onClick = onOpenStockCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, bi.info.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("outlet_profile_stock_card")
                ) {
                    Icon(
                        imageVector = Icons.Default.Inventory,
                        contentDescription = null,
                        tint = bi.info,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (stockCardCount > 0) {
                            "Isi Kartu Stok & Saran Order ($stockCardCount tercatat)"
                        } else {
                            "Isi Kartu Stok & Foto Confident di Outlet Ini"
                        },
                        color = bi.info,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onOpenCompetitorSurvey,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, bi.purple.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("outlet_profile_competitor_survey")
                ) {
                    Icon(
                        imageVector = Icons.Default.FactCheck,
                        contentDescription = null,
                        tint = bi.purple,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (surveyCount > 0) {
                            "Catat Survey Kompetitor ($surveyCount tercatat)"
                        } else {
                            "Catat Survey Kompetitor di Outlet Ini"
                        },
                        color = bi.purple,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Target vs Realisasi (Active Period)
                if (mon != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.75.dp, bi.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Target vs Realisasi Periode Aktif",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TargetProgressRow(
                                label = "Omset (Rp)",
                                actualLabel = M245Formatters.compactRp(mon.capaiOms),
                                targetLabel = M245Formatters.compactRp(mon.tgtOms),
                                gapLabel = "${if (mon.gapOms >= 0) "+" else ""}${M245Formatters.compactRp(mon.gapOms)}",
                                progress = if (mon.tgtOms > 0.0) (mon.capaiOms / mon.tgtOms).toFloat().coerceIn(0f, 1f) else if (mon.capaiOms > 0.0) 1f else 0f,
                                isPositive = mon.gapOms >= 0.0
                            )
                            TargetProgressRow(
                                label = "Volume (Karton)",
                                actualLabel = M245Formatters.fmtKtn(mon.capaiCtn),
                                targetLabel = M245Formatters.fmtKtn(mon.tgtCtn),
                                gapLabel = "${if (mon.gapCtn >= 0) "+" else ""}${M245Formatters.fmtDec1(mon.gapCtn)} Ktn",
                                progress = if (mon.tgtCtn > 0.0) (mon.capaiCtn / mon.tgtCtn).toFloat().coerceIn(0f, 1f) else if (mon.capaiCtn > 0.0) 1f else 0f,
                                isPositive = mon.gapCtn >= 0.0
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MiniBenchmarkPill("AVG 5W", M245Formatters.compactRp(mon.avg5wOms, false), Modifier.weight(1f))
                                MiniBenchmarkPill("AVG 13W", M245Formatters.compactRp(mon.avg13wOms, false), Modifier.weight(1f))
                                MiniBenchmarkPill("AVG LM", M245Formatters.compactRp(mon.avgLmOms, false), Modifier.weight(1f))
                            }
                        }
                    }

                    OutletMissionDetailCard(
                        mission = mon.mission,
                        tipe = profile.tipe,
                        monitoring = mon
                    )
                }

                // Lifetime KPI Summary
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BiKpiCard(
                            label = "Omset Sepanjang Masa",
                            value = M245Formatters.compactRp(profile.lifetimeOmset),
                            accent = KpiAccent.POSITIVE,
                            modifier = Modifier.weight(1f)
                        )
                        BiKpiCard(
                            label = "Total Karton",
                            value = M245Formatters.fmtKtn(profile.lifetimeCarton),
                            accent = KpiAccent.PURPLE,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BiKpiCard(
                            label = "Total Faktur",
                            value = M245Formatters.fmtInt(profile.lifetimeInvoices),
                            accent = KpiAccent.INFO,
                            modifier = Modifier.weight(1f)
                        )
                        BiKpiCard(
                            label = "Total Return",
                            value = M245Formatters.compactRp(profile.lifetimeReturn),
                            accent = KpiAccent.NEGATIVE,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Monthly Trend Mini Bar Chart
                if (profile.monthlyTrend.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.75.dp, bi.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Tren Omset (${profile.monthlyTrend.size} Periode Terakhir)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val maxVal = max(1.0, profile.monthlyTrend.maxOf { max(0.0, it.value) })
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(124.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                profile.monthlyTrend.forEachIndexed { idx, pt ->
                                    val isLatest = idx == profile.monthlyTrend.lastIndex
                                    val ratio = (max(0.0, pt.value) / maxVal).toFloat().coerceIn(0.06f, 1f)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Bottom
                                    ) {
                                        Text(
                                            text = M245Formatters.compactRp(pt.value, false),
                                            fontFamily = JetBrainsMono,
                                            fontSize = 9.sp,
                                            fontWeight = if (isLatest) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isLatest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.68f)
                                                .height((74f * ratio).dp)
                                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                                .background(
                                                    if (isLatest) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
                                                    }
                                                )
                                        )
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = pt.label.take(7),
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Top SKUs Purchased
                if (profile.topSkus.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.75.dp, bi.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Produk Terbeli Utama (Top ${profile.topSkus.size} SKU)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            profile.topSkus.take(6).forEachIndexed { idx, sku ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = CircleShape,
                                            modifier = Modifier.size(22.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "${idx + 1}",
                                                    fontFamily = JetBrainsMono,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sku.product,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${sku.subbrand} · ${M245Formatters.fmtKtn(sku.qtyCarton)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = M245Formatters.compactRp(sku.omset),
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = M245Formatters.pct(sku.sharePct),
                                                fontFamily = JetBrainsMono,
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { (sku.sharePct / 100.0).toFloat().coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Visit Notes & Follow-Up Form (Room DB)
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Catatan Kunjungan & Tindak Lanjut",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutletFollowUpStatus.entries.forEach { st ->
                                val selected = draftStatus == st
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        draftStatus = st
                                        if (st == OutletFollowUpStatus.PRIORITAS) {
                                            draftPriority = true
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = st.label,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("outlet_followup_status_${st.code.lowercase()}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = draftNote,
                            onValueChange = { draftNote = it },
                            label = { Text("Catatan Kunjungan / Alasan Belum Order") },
                            placeholder = {
                                Text("Contoh: Toko tutup Selasa, janji repeat order Jumat 5 Ktn…")
                            },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("outlet_followup_note_input")
                        )

                        OutlinedTextField(
                            value = draftNextVisit,
                            onValueChange = { draftNextVisit = it },
                            label = { Text("Jadwal Kunjungan Berikutnya (YYYY-MM-DD)") },
                            leadingIcon = {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("outlet_followup_date_input")
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            QuickDateChip("Besok") { draftNextVisit = isoDaysFromNow(1) }
                            QuickDateChip("+3 Hari") { draftNextVisit = isoDaysFromNow(3) }
                            QuickDateChip("+7 Hari") { draftNextVisit = isoDaysFromNow(7) }
                            if (draftNextVisit.isNotBlank()) {
                                TextButton(onClick = { draftNextVisit = "" }) {
                                    Text("Kosongkan")
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onSaveFollowUp(
                                    draftStatus,
                                    draftPriority,
                                    draftNote.trim(),
                                    draftNextVisit.trim()
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("outlet_followup_save_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Simpan Catatan ke Database")
                        }
                    }
                }

                // Recent Transactions
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Riwayat Transaksi (${profile.recentTransactions.size} baris)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (profile.recentTransactions.size > 10) {
                            TextButton(onClick = { showAllTransactions = !showAllTransactions }) {
                                Text(if (showAllTransactions) "Ringkas" else "Lihat Semua")
                            }
                        }
                    }

                    if (profile.recentTransactions.isEmpty()) {
                        Text(
                            text = "Belum ada riwayat transaksi untuk outlet ini di database.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val txList = if (showAllTransactions) {
                            profile.recentTransactions
                        } else {
                            profile.recentTransactions.take(10)
                        }
                        txList.forEach { tx ->
                            val isRet = tx.tt == "R"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${M245Formatters.fmtDateId(tx.day)} · ${tx.invoice}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = tx.product,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${if (isRet) "-" else "+"}${M245Formatters.compactRp(tx.amount)}",
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (isRet) bi.negative else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = M245Formatters.fmtKtn(tx.netCarton),
                                        fontFamily = JetBrainsMono,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.65f))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun MetaTagChip(label: String, value: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun TargetProgressRow(
    label: String,
    actualLabel: String,
    targetLabel: String,
    gapLabel: String,
    progress: Float,
    isPositive: Boolean
) {
    val bi = LocalBiColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Gap $gapLabel",
                fontFamily = JetBrainsMono,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isPositive) bi.positive else bi.negative
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape),
            color = if (isPositive) bi.positive else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Capai $actualLabel",
                fontFamily = JetBrainsMono,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "TGT $targetLabel",
                fontFamily = JetBrainsMono,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MiniBenchmarkPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickDateChip(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.height(34.dp)
    ) {
        Text(text = label, fontSize = 11.sp)
    }
}

private fun isoDaysFromNow(days: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_MONTH, days)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}
