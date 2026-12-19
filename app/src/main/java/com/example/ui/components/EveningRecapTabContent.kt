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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.domain.BriefingPaceStatus
import com.example.domain.EveningCommercialPillarRow
import com.example.domain.EveningFieldHighlight
import com.example.domain.EveningRecapOptions
import com.example.domain.EveningRecapSummary
import com.example.domain.EveningSalesmanRankItem
import com.example.domain.M245Formatters
import com.example.domain.settings.AchievementBand
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

/**
 * Konten Tab Evaluasi Sore di dalam Pusat Harian Supervisor.
 * Merangkum Omset/Target/Gap, Ranking Salesman, NPL/Fokus/Program/KPI Dinamis,
 * dan Rekap Lapangan Hari Ini (Aktivitas, Stok Kritis, Kompetitor) dengan kirim 1-ketuk ke Atasan.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EveningRecapTabContent(
    summary: EveningRecapSummary,
    supervisorNote: String,
    options: EveningRecapOptions,
    isSending: Boolean,
    onNoteChange: (String) -> Unit,
    onOptionsChange: (EveningRecapOptions) -> Unit,
    onToggleSentToday: () -> Unit,
    onSendPosterPng: () -> Unit,
    onSendWhatsAppText: () -> Unit,
    onOpenDailyActivity: () -> Unit,
    onOpenStockCard: () -> Unit,
    onOpenCompetitorSurvey: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("evening_recap_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Kartu Aksi Utama 1-Ketuk Laporan Evaluasi Sore ke Atasan
        item(key = "evening_hero_action_card") {
            EveningBossActionHeroCard(
                summary = summary,
                supervisorNote = supervisorNote,
                options = options,
                isSending = isSending,
                onNoteChange = onNoteChange,
                onOptionsChange = onOptionsChange,
                onToggleSentToday = onToggleSentToday,
                onSendPosterPng = onSendPosterPng,
                onSendWhatsAppText = onSendWhatsAppText
            )
        }

        // 2. Kartu Ranking Performa Salesman
        if (summary.salesmanRanking.isNotEmpty()) {
            item(key = "evening_salesman_ranking_header") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(0.75.dp, bi.borderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ranking Performa Salesman",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "On-Track ${summary.onTrackSalesmenCount} · Kritis/Kejar ${summary.behindSalesmenCount} · Briefing Pagi ${summary.briefingSentCount}/${summary.totalSalesmen}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${summary.salesmanRanking.size} Sales",
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = bi.borderSubtle)

                        summary.salesmanRanking.forEachIndexed { idx, item ->
                            if (idx > 0) {
                                HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.5f))
                            }
                            EveningSalesmanRankRow(item = item)
                        }
                    }
                }
            }
        }

        // 3. Kartu Ringkasan NPL, Produk Fokus, Program & Studio KPI Dinamis
        item(key = "evening_commercial_pillars") {
            EveningCommercialPillarsCard(
                pillars = summary.commercialPillars,
                weightedDynamicKpiPct = summary.weightedDynamicKpiPct,
                hasDynamicKpi = summary.hasDynamicKpi
            )
        }

        // 4. Kartu Rekap Lapangan Hari Ini (Aktivitas, Kartu Stok Kritis, Survey Kompetitor)
        item(key = "evening_field_recap") {
            EveningFieldRecapCard(
                field = summary.fieldHighlight,
                onOpenDailyActivity = onOpenDailyActivity,
                onOpenStockCard = onOpenStockCard,
                onOpenCompetitorSurvey = onOpenCompetitorSurvey
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EveningBossActionHeroCard(
    summary: EveningRecapSummary,
    supervisorNote: String,
    options: EveningRecapOptions,
    isSending: Boolean,
    onNoteChange: (String) -> Unit,
    onOptionsChange: (EveningRecapOptions) -> Unit,
    onToggleSentToday: () -> Unit,
    onSendPosterPng: () -> Unit,
    onSendWhatsAppText: () -> Unit
) {
    val bi = LocalBiColors.current
    val bandColor = when {
        summary.targetOmsetRp <= 0.0 -> MaterialTheme.colorScheme.primary
        summary.overallBand == AchievementBand.ACHIEVED -> bi.positive
        summary.overallBand == AchievementBand.ON_TRACK -> MaterialTheme.colorScheme.primary
        else -> bi.negative
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("evening_boss_hero_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (summary.isSentToday) bi.positive.copy(alpha = 0.45f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (summary.isSentToday) bi.positiveContainer else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = if (summary.isSentToday) Icons.Default.CheckCircle else Icons.Default.WbTwilight,
                        contentDescription = "Evaluasi Sore Atasan",
                        tint = if (summary.isSentToday) bi.positive else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(9.dp)
                            .size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Laporan Evaluasi Sore ke Atasan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${summary.dateDisplay} · Periode ${summary.periodLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (summary.isSentToday) bi.positiveContainer else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = if (summary.isSentToday) "Terkirim" else "Siap Kirim",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (summary.isSentToday) bi.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 3-Column KPI Strip (Omset MTD, Target/%, Gap)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EveningMetricPill(
                    label = "MTD Omset",
                    value = M245Formatters.compactRp(summary.mtdOmsetRp, false),
                    sub = "${M245Formatters.fmtInt(summary.oaCount)} OA",
                    accent = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                EveningMetricPill(
                    label = "Target",
                    value = if (summary.targetOmsetRp > 0.0) M245Formatters.pct(summary.achievementPct) else "—",
                    sub = if (summary.targetOmsetRp > 0.0) M245Formatters.compactRp(summary.targetOmsetRp, false) else "Belum diset",
                    accent = bandColor,
                    modifier = Modifier.weight(1f)
                )
                EveningMetricPill(
                    label = "Gap Omset",
                    value = if (summary.gapOmsetRp > 0.0) M245Formatters.compactRp(summary.gapOmsetRp, false) else "0",
                    sub = if (summary.gapOmsetRp > 0.0) "Perlu kejar" else "Aman",
                    accent = if (summary.gapOmsetRp > 0.0) bi.negative else bi.positive,
                    modifier = Modifier.weight(1f)
                )
            }

            // Benchmark single-engine micro-strip
            val benchParts = buildList {
                summary.avg5wOmset?.let { add("5W ${M245Formatters.compactRp(it, false)}/mgg") }
                summary.avg13wOmset?.let { add("13W ${M245Formatters.compactRp(it, false)}/mgg") }
                summary.totalLmOmset?.let { add("LM ${M245Formatters.compactRp(it, false)}") }
            }
            if (benchParts.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "Acuan: ${benchParts.joinToString(" · ")}",
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Isi laporan chips (toggle cepat tanpa pindah layar)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = options.includeSalesmanRanking,
                    onClick = { onOptionsChange(options.copy(includeSalesmanRanking = !options.includeSalesmanRanking)) },
                    label = { Text("Ranking Sales", fontSize = 12.sp) },
                    modifier = Modifier.testTag("evening_opt_salesman")
                )
                FilterChip(
                    selected = options.includeCommercialPillars,
                    onClick = { onOptionsChange(options.copy(includeCommercialPillars = !options.includeCommercialPillars)) },
                    label = { Text("NPL·Fokus·KPI", fontSize = 12.sp) },
                    modifier = Modifier.testTag("evening_opt_commercial")
                )
                FilterChip(
                    selected = options.includeFieldSummary,
                    onClick = { onOptionsChange(options.copy(includeFieldSummary = !options.includeFieldSummary)) },
                    label = { Text("Rekap Lapangan", fontSize = 12.sp) },
                    modifier = Modifier.testTag("evening_opt_field")
                )
            }

            // Catatan Supervisor & Rencana Aksi Besok
            OutlinedTextField(
                value = supervisorNote,
                onValueChange = onNoteChange,
                label = { Text("Catatan kendala & rencana aksi besok (opsional)") },
                placeholder = { Text("Contoh: Fokus kejar gap Rayon 2 & restock SKU kosong besok pagi") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("evening_supervisor_note_input")
            )

            // Dual 1-Tap Action Buttons (48dp+ touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSendPosterPng,
                    enabled = !isSending,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("evening_send_poster_button")
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = "Kirim Poster PNG Eksekutif",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Poster PNG", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onSendWhatsAppText,
                    enabled = !isSending,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("evening_send_wa_text_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "Kirim Teks WA ke Atasan",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Teks WA", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            // Manual toggle sent status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onToggleSentToday,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("evening_toggle_sent_button")
                ) {
                    Icon(
                        imageVector = if (summary.isSentToday) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = "Ubah status kirim laporan sore",
                        tint = if (summary.isSentToday) bi.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (summary.isSentToday) "Laporan sore sudah terkirim hari ini" else "Tandai sudah dikirim ke atasan",
                        fontSize = 12.sp,
                        color = if (summary.isSentToday) bi.positive else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EveningMetricPill(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
                fontSize = 14.sp,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EveningSalesmanRankRow(item: EveningSalesmanRankItem) {
    val bi = LocalBiColors.current
    val paceColor = when (item.paceStatus) {
        BriefingPaceStatus.KRITIS -> bi.negative
        BriefingPaceStatus.KEJAR -> bi.warning
        BriefingPaceStatus.ON_TRACK -> bi.positive
        BriefingPaceStatus.TANPA_TARGET -> MaterialTheme.colorScheme.primary
    }
    val progress = if (item.targetOmsetRp > 0.0) {
        (item.achievementPct / 100.0).toFloat().coerceIn(0f, 1f)
    } else 0f

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = paceColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "#${item.rank}",
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = paceColor,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.salesmanName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.briefingSentToday) {
                        Text(
                            text = "Briefing ✓",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = bi.positive
                        )
                    }
                }
                Text(
                    text = buildString {
                        append("MTD ${M245Formatters.compactRp(item.mtdOmsetRp, false)}")
                        if (item.gapOmsetRp > 0.0) append(" · Gap ${M245Formatters.compactRp(item.gapOmsetRp, false)}")
                        append(" · OA ${item.oaCount}/${item.callCount}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (item.targetOmsetRp > 0.0) M245Formatters.pct(item.achievementPct) else item.paceStatus.label,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = paceColor
                )
                Text(
                    text = item.paceStatus.label,
                    fontSize = 10.sp,
                    color = paceColor
                )
            }
        }
        if (item.targetOmsetRp > 0.0) {
            LinearProgressIndicator(
                progress = { progress },
                color = paceColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun EveningCommercialPillarsCard(
    pillars: List<EveningCommercialPillarRow>,
    weightedDynamicKpiPct: Double,
    hasDynamicKpi: Boolean
) {
    val bi = LocalBiColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.75.dp, bi.borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "NPL, Fokus, Program & KPI Dinamis",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (hasDynamicKpi && weightedDynamicKpiPct > 0.0) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "KPI ${M245Formatters.pct(weightedDynamicKpiPct)}",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (pillars.isEmpty()) {
                Text(
                    text = "Belum ada aturan NPL, Produk Fokus, Program, atau Studio KPI Dinamis yang aktif pada periode ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                HorizontalDivider(color = bi.borderSubtle)
                pillars.forEachIndexed { idx, row ->
                    if (idx > 0) {
                        HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.5f))
                    }
                    val accent = if (row.isBehind) bi.negative else bi.positive
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = accent.copy(alpha = 0.13f)
                        ) {
                            Text(
                                text = row.badge,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = row.metricDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = M245Formatters.pct(row.achievementPct),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EveningFieldRecapCard(
    field: EveningFieldHighlight,
    onOpenDailyActivity: () -> Unit,
    onOpenStockCard: () -> Unit,
    onOpenCompetitorSurvey: () -> Unit
) {
    val bi = LocalBiColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.75.dp, bi.borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Rekap Lapangan Hari Ini",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FieldShortcutTile(
                    icon = Icons.Default.AssignmentTurnedIn,
                    title = "Aktivitas",
                    stat = "${field.totalActivitiesToday}",
                    sub = "Selesai ${field.completedActivitiesToday}",
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = onOpenDailyActivity,
                    testTag = "evening_jump_daily_activity",
                    modifier = Modifier.weight(1f)
                )
                FieldShortcutTile(
                    icon = Icons.Default.Inventory,
                    title = "Stok OOS",
                    stat = "${field.totalOosSkuCount}",
                    sub = "${field.stockCardsToday} cek hari ini",
                    accent = if (field.totalOosSkuCount > 0) bi.negative else bi.positive,
                    onClick = onOpenStockCard,
                    testTag = "evening_jump_stock_card",
                    modifier = Modifier.weight(1f)
                )
                FieldShortcutTile(
                    icon = Icons.Default.FactCheck,
                    title = "Kompetitor",
                    stat = "${field.competitorSurveysToday}",
                    sub = "Tinggi ${field.highThreatCompetitorCount}",
                    accent = if (field.highThreatCompetitorCount > 0) bi.warning else bi.positive,
                    onClick = onOpenCompetitorSurvey,
                    testTag = "evening_jump_competitor",
                    modifier = Modifier.weight(1f)
                )
            }

            if (field.topActivityHighlights.isNotEmpty()) {
                HighlightBulletBlock(
                    title = "Ringkasan Aktivitas Hari Ini",
                    lines = field.topActivityHighlights,
                    dotColor = MaterialTheme.colorScheme.primary
                )
            }
            if (field.topOosAlerts.isNotEmpty()) {
                HighlightBulletBlock(
                    title = "Peringatan SKU Kosong (OOS)",
                    lines = field.topOosAlerts,
                    dotColor = bi.negative
                )
            }
            if (field.topCompetitorHighlights.isNotEmpty()) {
                HighlightBulletBlock(
                    title = "Temuan Kompetitor Terbaru",
                    lines = field.topCompetitorHighlights,
                    dotColor = bi.warning
                )
            }
            if (!field.hasAnyTodayActivity && field.topOosAlerts.isEmpty() && field.topCompetitorHighlights.isEmpty()) {
                Text(
                    text = "Belum ada catatan lapangan hari ini. Ketuk salah satu kotak di atas bila ingin menambah log cepat sebelum kirim ke atasan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FieldShortcutTile(
    icon: ImageVector,
    title: String,
    stat: String,
    sub: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(0.75.dp, LocalBiColors.current.borderSubtle),
        modifier = modifier
            .heightIn(min = 84.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = stat,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = accent
            )
            Text(
                text = sub,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HighlightBulletBlock(
    title: String,
    lines: List<String>,
    dotColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        lines.forEach { line ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
