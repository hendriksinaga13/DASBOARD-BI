package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.EveningRecapSummary
import com.example.domain.MorningBriefingSummary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

/**
 * Kartu aksi cepat Pusat Harian (Briefing Pagi & Evaluasi Sore) di puncak Executive Dashboard.
 * Memberi Supervisor akses 1 ketuk langsung ke Briefing Pagi tim maupun Laporan Evaluasi Sore ke Atasan.
 */
@Composable
fun MorningBriefingExecutiveCard(
    briefingSummary: MorningBriefingSummary,
    eveningSummary: EveningRecapSummary = EveningRecapSummary(),
    onOpenMorningBriefing: () -> Unit,
    onOpenEveningRecap: () -> Unit = onOpenMorningBriefing,
    modifier: Modifier = Modifier
) {
    if (briefingSummary.totalSalesmen <= 0 && !eveningSummary.fieldHighlight.hasAnyLoggedFieldData) return

    val bi = LocalBiColors.current
    val allMorningSent = briefingSummary.sentSalesmenCount >= briefingSummary.totalSalesmen && briefingSummary.totalSalesmen > 0
    val eveningSent = eveningSummary.isSentToday
    val allDoneToday = allMorningSent && eveningSent
    val progress = if (briefingSummary.totalSalesmen > 0) {
        (briefingSummary.sentSalesmenCount.toFloat() / briefingSummary.totalSalesmen.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val topUrgent = briefingSummary.salesmen.firstOrNull { !it.isSentToday } ?: briefingSummary.salesmen.firstOrNull()
    val fieldCountToday = eveningSummary.fieldHighlight.totalActivitiesToday +
        eveningSummary.fieldHighlight.stockCardsToday +
        eveningSummary.fieldHighlight.competitorSurveysToday

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (allDoneToday) bi.positive.copy(alpha = 0.45f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("executive_morning_briefing_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (allDoneToday) bi.positiveContainer else MaterialTheme.colorScheme.primaryContainer
                        )
                ) {
                    Icon(
                        imageVector = if (allDoneToday) Icons.Default.CheckCircle else Icons.Default.Campaign,
                        contentDescription = "Pusat Harian Supervisor",
                        tint = if (allDoneToday) bi.positive else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pusat Harian · Briefing & Laporan Sore",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${briefingSummary.dateDisplay} · Periode ${briefingSummary.periodLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = if (eveningSent) bi.positiveContainer else if (allMorningSent) MaterialTheme.colorScheme.primaryContainer else bi.warningContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = when {
                            allDoneToday -> "Selesai ✓"
                            eveningSent -> "Sore ✓"
                            else -> "Pagi ${briefingSummary.sentSalesmenCount}/${briefingSummary.totalSalesmen}"
                        },
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = when {
                            eveningSent -> bi.positive
                            allMorningSent -> MaterialTheme.colorScheme.primary
                            else -> bi.warning
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            if (briefingSummary.totalSalesmen > 0) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = if (allMorningSent) bi.positive else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BriefingStatMiniChip(
                    label = "Kritis/Kejar",
                    value = "${briefingSummary.criticalOrBehindCount} Sales",
                    highlightWarning = briefingSummary.criticalOrBehindCount > 0,
                    modifier = Modifier.weight(1f)
                )
                BriefingStatMiniChip(
                    label = "Rute Prioritas",
                    value = "${briefingSummary.totalPriorityOutletsCount} Toko",
                    modifier = Modifier.weight(1f)
                )
                BriefingStatMiniChip(
                    label = "Lapangan",
                    value = "$fieldCountToday Log",
                    highlightWarning = eveningSummary.fieldHighlight.totalOosSkuCount > 0,
                    modifier = Modifier.weight(1f)
                )
            }

            if (topUrgent != null && !allMorningSent) {
                val topStore = topUrgent.priorityRoute.firstOrNull()
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = buildString {
                            append("Pagi berikutnya: ${topUrgent.salesmanName}")
                            if (topStore != null) {
                                append(" · #1 ${topStore.outletName} (Skor ${topStore.priorityScore})")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            // Dual 1-Tap Action Buttons (48dp+ touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenMorningBriefing,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_morning_briefing_cta")
                ) {
                    Icon(
                        imageVector = Icons.Default.Campaign,
                        contentDescription = "Buka Briefing Pagi",
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Briefing Pagi",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onOpenEveningRecap,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (eveningSent) bi.positive else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_evening_recap_cta")
                ) {
                    Icon(
                        imageVector = if (eveningSent) Icons.Default.CheckCircle else Icons.Default.WbTwilight,
                        contentDescription = "Buka Evaluasi Sore Atasan",
                        tint = if (eveningSent) bi.positive else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (eveningSent) "Sore ✓" else "Evaluasi Sore",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (eveningSent) bi.positive else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BriefingStatMiniChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlightWarning: Boolean = false
) {
    val bi = LocalBiColors.current
    Surface(
        color = if (highlightWarning) bi.warningContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(9.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (highlightWarning) bi.warning else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
