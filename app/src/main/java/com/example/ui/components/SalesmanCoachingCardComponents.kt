package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.ProductReturnStatus
import com.example.domain.SalesmanPaceStatus
import com.example.domain.SalesmanPerformanceRow
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale

@Composable
fun SalesmanCoachingListHeaderBar(
    totalCount: Int,
    activeFilterLabel: String = "",
    isSelectionMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag("salesman_coaching_list_header"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Rincian Per Salesman (${M245Formatters.fmtInt(totalCount)} org)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = when {
                    isSelectionMode -> "Ketuk salesman lain untuk memilih · Tekan titik 3 di atas untuk aksi"
                    activeFilterLabel.isNotBlank() -> "Filter aktif: $activeFilterLabel · Tekan lama untuk multi-select"
                    else -> "Tekan lama pada salesman untuk multi-select & bandingkan"
                },
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Kartu Coaching Salesman ringkas (putih bersih) dengan 4 tombol aksi 1 ketuk
 * (WA Coaching, Rapor, Toko Belum Beli/Drop, Catat Coaching) serta dukungan tekan lama multi-select.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SalesmanCoachingCard(
    row: SalesmanPerformanceRow,
    rank: Int,
    isSinglePeriodScope: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onQuickWhatsApp: () -> Unit,
    onQuickReport: () -> Unit,
    onQuickUrgentOutlets: () -> Unit,
    onQuickLogCoaching: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val haptic = LocalHapticFeedback.current

    val paceAccent = when (row.paceStatus) {
        SalesmanPaceStatus.ON_TRACK, SalesmanPaceStatus.NAIK -> bi.positive
        SalesmanPaceStatus.KRITIS -> bi.negative
        SalesmanPaceStatus.PERLU_KEJAR, SalesmanPaceStatus.TURUN -> bi.warning
        SalesmanPaceStatus.STABIL -> bi.info
    }
    val paceBg = when (row.paceStatus) {
        SalesmanPaceStatus.ON_TRACK, SalesmanPaceStatus.NAIK -> bi.positiveContainer
        SalesmanPaceStatus.KRITIS -> bi.negativeContainer
        SalesmanPaceStatus.PERLU_KEJAR, SalesmanPaceStatus.TURUN -> bi.warningContainer
        SalesmanPaceStatus.STABIL -> bi.infoContainer
    }

    val cardColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardBorder = if (isSelected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(0.8.dp, bi.borderSubtle)
    }

    Surface(
        color = cardColor,
        shape = RoundedCornerShape(16.dp),
        border = cardBorder,
        shadowElevation = if (isSelected) 1.5.dp else 0.5.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .testTag("salesman_coaching_card_${row.salesman}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header Row: Rank + Name + Team/Rayon + Pace Badge / Selection Check
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "#${rank.toString().padStart(2, '0')}",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.salesman,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        if (row.salesTeam.isNotBlank()) append(row.salesTeam)
                        if (row.rayonLabel.isNotBlank() && row.rayonLabel != "—") {
                            if (isNotEmpty()) append(" · ")
                            append("Rayon ${row.rayonLabel}")
                        }
                        if (isEmpty()) append("${row.invoices} faktur · ${M245Formatters.fmtKtn(row.qtyCarton)}")
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = paceBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = row.paceStatus.shortLabel,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = paceAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (isSelectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "Terpilih" else "Belum dipilih",
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Core Sales & Gap Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = M245Formatters.compactRp(row.omset),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (row.hasTarget) {
                            "Target ${M245Formatters.compactRp(row.targetOmset)} · Ach ${M245Formatters.pct(row.achPct)}"
                        } else {
                            "${M245Formatters.fmtKtn(row.qtyCarton)} · Share ${M245Formatters.pct(row.sharePct)}"
                        },
                        fontFamily = JetBrainsMono,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (row.hasTarget) {
                        val gapColor = if (row.gapOmset >= 0.0) bi.positive else bi.negative
                        Text(
                            text = if (isSinglePeriodScope && row.gapPerRemainingHk > 0.0) {
                                "Kejar ${M245Formatters.compactRp(row.gapPerRemainingHk, false)}/HK"
                            } else {
                                "Gap ${if (row.gapOmset >= 0.0) "+" else ""}${M245Formatters.compactRp(row.gapOmset, false)}"
                            },
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = gapColor
                        )
                    }
                    row.delta5wPct?.let { d5 ->
                        val sign = if (d5 >= 0.0) "+" else ""
                        Text(
                            text = "vs 5W $sign${M245Formatters.fmtDec1(d5)}%",
                            fontFamily = JetBrainsMono,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (d5 >= 0.0) bi.positive else bi.negative
                        )
                    }
                }
            }

            // Target Achievement Progress Bar
            if (row.hasTarget && row.targetOmset > 0.0) {
                LinearProgressIndicator(
                    progress = { (row.achPct / 100.0).toFloat().coerceIn(0f, 1f) },
                    color = paceAccent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }

            // Compact Field Execution Strip (OA, Belum Beli, EC, IPT, VIR, Retur)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MiniMetricCell(
                        label = "OA / DMP",
                        value = if (row.dmpCount > 0) "${row.oa}/${row.dmpCount}" else "${row.oa}",
                        accent = MaterialTheme.colorScheme.onSurface
                    )
                    MiniMetricCell(
                        label = "Belum",
                        value = "${row.notYetCount}",
                        accent = if (row.notYetCount > 0) bi.warning else bi.positive
                    )
                    MiniMetricCell(
                        label = "EC · IPT",
                        value = "${M245Formatters.fmtDec1(row.efektifCall)}·${M245Formatters.fmtDec1(row.ipt)}",
                        accent = MaterialTheme.colorScheme.onSurface
                    )
                    MiniMetricCell(
                        label = "Retur",
                        value = M245Formatters.pct(row.returnPct),
                        accent = when (row.returnStatus) {
                            ProductReturnStatus.KRITIS -> bi.negative
                            ProductReturnStatus.WASPADA -> bi.warning
                            ProductReturnStatus.NORMAL -> bi.positive
                        }
                    )
                }
            }

            // 4 1-Tap Coaching Action Buttons (hidden during multi-select)
            if (!isSelectionMode) {
                HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.65f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SalesmanCardActionChip(
                        icon = Icons.Default.Share,
                        label = "WA",
                        accent = bi.positive,
                        container = bi.positiveContainer.copy(alpha = 0.7f),
                        testTag = "salesman_quick_wa_${row.salesman}",
                        onClick = onQuickWhatsApp,
                        modifier = Modifier.weight(1f)
                    )
                    SalesmanCardActionChip(
                        icon = Icons.Default.Description,
                        label = "Rapor",
                        accent = MaterialTheme.colorScheme.primary,
                        container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        testTag = "salesman_quick_rapor_${row.salesman}",
                        onClick = onQuickReport,
                        modifier = Modifier.weight(1f)
                    )
                    SalesmanCardActionChip(
                        icon = Icons.Default.Storefront,
                        label = if (row.notYetCount > 0) "Toko (${row.notYetCount})" else "Toko",
                        accent = bi.warning,
                        container = bi.warningContainer.copy(alpha = 0.7f),
                        testTag = "salesman_quick_outlets_${row.salesman}",
                        onClick = onQuickUrgentOutlets,
                        modifier = Modifier.weight(1.15f)
                    )
                    SalesmanCardActionChip(
                        icon = Icons.Default.EditNote,
                        label = "Catat",
                        accent = bi.info,
                        container = bi.infoContainer.copy(alpha = 0.7f),
                        testTag = "salesman_quick_log_${row.salesman}",
                        onClick = onQuickLogCoaching,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniMetricCell(
    label: String,
    value: String,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun SalesmanCardActionChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    container: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = container,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
