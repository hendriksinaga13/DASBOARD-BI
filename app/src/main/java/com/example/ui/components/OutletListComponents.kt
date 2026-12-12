package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.OutletFollowUpEntity
import com.example.domain.M245Formatters
import com.example.domain.OutletFollowUpStatus
import com.example.domain.OutletHealthStatus
import com.example.domain.OutletMonitoringRow
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

private val OUTLET_COL_NAME_W = 196.dp
private val OUTLET_COL_UNIT_W = 68.dp
private val OUTLET_COL_NUM_W = 92.dp

data class OutletTotals(
    val avg5wOms: Double,
    val avg13wOms: Double,
    val avgLmOms: Double,
    val tgtOms: Double,
    val capaiOms: Double,
    val gapOms: Double,
    val avg5wCtn: Double,
    val avg13wCtn: Double,
    val avgLmCtn: Double,
    val tgtCtn: Double,
    val capaiCtn: Double,
    val gapCtn: Double
)

@Composable
fun OutletSummaryCard(
    row: OutletMonitoringRow,
    followUp: OutletFollowUpEntity?,
    onClick: () -> Unit,
    onTogglePriority: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val isPriority = followUp?.isPriority == true
    val followStatus = OutletFollowUpStatus.fromCode(followUp?.status)
    val hasNote = !followUp?.note.isNullOrBlank() || !followUp?.nextVisitDate.isNullOrBlank()

    val (healthBg, healthFg) = when (row.healthStatus) {
        OutletHealthStatus.TERCAPAI -> bi.positiveContainer to bi.positive
        OutletHealthStatus.DI_BAWAH_TARGET -> bi.warningContainer to bi.warning
        OutletHealthStatus.BELUM_BELI -> bi.negativeContainer to bi.negative
    }
    val progress = when {
        row.tgtOms > 0.0 -> (row.capaiOms / row.tgtOms).toFloat().coerceIn(0f, 1f)
        row.capaiOms > 0.0 -> 1f
        else -> 0f
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isPriority) 1.dp else 0.75.dp,
            color = if (isPriority) bi.warning.copy(alpha = 0.55f) else bi.borderSubtle.copy(alpha = 0.85f)
        ),
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("outlet_card_${row.key}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Row: Name + Metadata + Priority Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(color = healthBg, shape = CircleShape) {
                            Text(
                                text = row.healthStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = healthFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        if (followStatus != OutletFollowUpStatus.NONE) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = followStatus.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = row.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = buildString {
                            if (row.outletNo.isNotBlank()) append("#${row.outletNo} · ")
                            append(row.salesman.ifBlank { "—" })
                            if (row.rayon != "—") append(" · ${row.rayon}")
                            if (row.tipe != "—") append(" · ${row.tipe}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onTogglePriority,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("outlet_priority_btn_${row.key}")
                ) {
                    Icon(
                        imageVector = if (isPriority) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (isPriority) "Hapus prioritas" else "Tandai prioritas",
                        tint = if (isPriority) bi.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Target vs Realisasi Progress
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = M245Formatters.compactRp(row.capaiOms),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "/ ${M245Formatters.compactRp(row.tgtOms)}",
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "${if (row.gapOms >= 0) "+" else ""}${M245Formatters.compactRp(row.gapOms)}",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (row.gapOms >= 0.0) bi.positive else bi.negative
                    )
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = when (row.healthStatus) {
                        OutletHealthStatus.TERCAPAI -> bi.positive
                        OutletHealthStatus.DI_BAWAH_TARGET -> bi.warning
                        OutletHealthStatus.BELUM_BELI -> bi.negative
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            // Bottom Mini Metrics Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricTag("5W ${M245Formatters.compactRp(row.avg5wOms, false)}")
                MetricTag("LM ${M245Formatters.compactRp(row.avgLmOms, false)}")
                if (row.elapsedHk in 1 until row.targetHk && row.pacingTgtOms > 0.0) {
                    MetricTag("MTD ${M245Formatters.compactRp(row.pacingTgtOms, false)}")
                }
                MetricTag("${M245Formatters.fmtDec1(row.capaiCtn)} Ktn", accentPurple = true)
                Spacer(modifier = Modifier.weight(1f))
                if (row.lastOrderDate.isNotBlank()) {
                    Text(
                        text = M245Formatters.fmtDateId(row.lastOrderDate),
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            // Visit Note Preview (if saved)
            if (hasNote && followUp != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = buildString {
                                if (followUp.note.isNotBlank()) append(followUp.note.trim())
                                if (followUp.nextVisitDate.isNotBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append("Jadwal ${M245Formatters.fmtDateId(followUp.nextVisitDate)}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTag(text: String, accentPurple: Boolean = false) {
    val bi = LocalBiColors.current
    Surface(
        color = if (accentPurple) bi.purpleContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (accentPurple) bi.purple else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun OutletTableHeader(scrollState: ScrollState) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(vertical = 10.dp, horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutletHeaderCell("NAMA OUTLET", OUTLET_COL_NAME_W, TextAlign.Start)
            OutletHeaderCell("SATUAN", OUTLET_COL_UNIT_W, TextAlign.Center)
            OutletHeaderCell("AVG 5W", OUTLET_COL_NUM_W, TextAlign.End)
            OutletHeaderCell("AVG 13W", OUTLET_COL_NUM_W, TextAlign.End)
            OutletHeaderCell("AVG LM", OUTLET_COL_NUM_W, TextAlign.End)
            OutletHeaderCell("TGT BLN", OUTLET_COL_NUM_W, TextAlign.End)
            OutletHeaderCell("CAPAI", OUTLET_COL_NUM_W, TextAlign.End)
            OutletHeaderCell("GAP", OUTLET_COL_NUM_W, TextAlign.End)
        }
    }
}

@Composable
fun OutletDualRowCard(
    row: OutletMonitoringRow,
    isPriority: Boolean,
    isAlt: Boolean,
    scrollState: ScrollState,
    onClick: () -> Unit
) {
    val bi = LocalBiColors.current
    val bgColor = if (isAlt) bi.tableAltRowBg else MaterialTheme.colorScheme.surface

    Surface(
        color = bgColor,
        border = BorderStroke(0.5.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(OUTLET_COL_NAME_W)
                    .padding(end = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isPriority) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Prioritas",
                            tint = bi.warning,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = row.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = buildString {
                        if (row.outletNo.isNotBlank()) append("#${row.outletNo} · ")
                        append(row.salesman.ifBlank { "—" })
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutletUnitBadge("IN OMS", isCarton = false)
                    OutletNumCell(M245Formatters.compactRp(row.avg5wOms, false))
                    OutletNumCell(M245Formatters.compactRp(row.avg13wOms, false))
                    OutletNumCell(M245Formatters.compactRp(row.avgLmOms, false))
                    OutletNumCell(M245Formatters.compactRp(row.tgtOms, false), bold = true)
                    OutletNumCell(M245Formatters.compactRp(row.capaiOms, false), bold = true)
                    OutletGapCell(
                        text = "${if (row.gapOms > 0) "+" else ""}${M245Formatters.compactRp(row.gapOms, false)}",
                        isPositive = row.gapOms >= 0.0
                    )
                }
                HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.6f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutletUnitBadge("IN CTN", isCarton = true)
                    OutletNumCell(M245Formatters.fmtDec1(row.avg5wCtn))
                    OutletNumCell(M245Formatters.fmtDec1(row.avg13wCtn))
                    OutletNumCell(M245Formatters.fmtDec1(row.avgLmCtn))
                    OutletNumCell(M245Formatters.fmtDec1(row.tgtCtn), bold = true)
                    OutletNumCell(M245Formatters.fmtDec1(row.capaiCtn), bold = true)
                    OutletGapCell(
                        text = "${if (row.gapCtn > 0) "+" else ""}${M245Formatters.fmtDec1(row.gapCtn)}",
                        isPositive = row.gapCtn >= 0.0
                    )
                }
            }
        }
    }
}

@Composable
fun OutletTotalFooterCard(
    totals: OutletTotals,
    scrollState: ScrollState
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.width(OUTLET_COL_NAME_W)) {
                Text(
                    text = "TOTAL AKUMULASI",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Ringkasan daftar tampil",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutletUnitBadge("IN OMS", isCarton = false)
                    OutletNumCell(M245Formatters.compactRp(totals.avg5wOms, false), bold = true)
                    OutletNumCell(M245Formatters.compactRp(totals.avg13wOms, false), bold = true)
                    OutletNumCell(M245Formatters.compactRp(totals.avgLmOms, false), bold = true)
                    OutletNumCell(M245Formatters.compactRp(totals.tgtOms, false), bold = true)
                    OutletNumCell(M245Formatters.compactRp(totals.capaiOms, false), bold = true)
                    OutletGapCell(
                        text = "${if (totals.gapOms > 0) "+" else ""}${M245Formatters.compactRp(totals.gapOms, false)}",
                        isPositive = totals.gapOms >= 0.0
                    )
                }
                HorizontalDivider(color = bi.borderSubtle)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutletUnitBadge("IN CTN", isCarton = true)
                    OutletNumCell(M245Formatters.fmtDec1(totals.avg5wCtn), bold = true)
                    OutletNumCell(M245Formatters.fmtDec1(totals.avg13wCtn), bold = true)
                    OutletNumCell(M245Formatters.fmtDec1(totals.avgLmCtn), bold = true)
                    OutletNumCell(M245Formatters.fmtDec1(totals.tgtCtn), bold = true)
                    OutletNumCell(M245Formatters.fmtDec1(totals.capaiCtn), bold = true)
                    OutletGapCell(
                        text = "${if (totals.gapCtn > 0) "+" else ""}${M245Formatters.fmtDec1(totals.gapCtn)}",
                        isPositive = totals.gapCtn >= 0.0
                    )
                }
            }
        }
    }
}

@Composable
private fun OutletHeaderCell(text: String, width: Dp, align: TextAlign) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        textAlign = align,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun OutletUnitBadge(label: String, isCarton: Boolean) {
    val bi = LocalBiColors.current
    Box(
        modifier = Modifier.width(OUTLET_COL_UNIT_W),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = if (isCarton) bi.purpleContainer else bi.infoContainer,
            shape = RoundedCornerShape(5.dp)
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = if (isCarton) bi.purple else bi.info,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun OutletNumCell(value: String, bold: Boolean = false) {
    Text(
        text = value,
        fontFamily = JetBrainsMono,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontSize = 11.sp,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier
            .width(OUTLET_COL_NUM_W)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun OutletGapCell(text: String, isPositive: Boolean) {
    val bi = LocalBiColors.current
    Text(
        text = text,
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        color = if (isPositive) bi.positive else bi.negative,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier
            .width(OUTLET_COL_NUM_W)
            .padding(horizontal = 4.dp)
    )
}
