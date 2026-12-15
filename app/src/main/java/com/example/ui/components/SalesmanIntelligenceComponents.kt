package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChevronRight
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.ProductReturnStatus
import com.example.domain.SalesmanPaceStatus
import com.example.domain.SalesmanPerformanceRow
import com.example.domain.SalesmanSortCol
import com.example.domain.SalesmanTeamSummaryRow
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale

private val STICKY_NAME_COL_WIDTH = 148.dp

@Composable
fun salesmanPaceColors(status: SalesmanPaceStatus): Pair<Color, Color> {
    val bi = LocalBiColors.current
    return when (status) {
        SalesmanPaceStatus.ON_TRACK, SalesmanPaceStatus.NAIK -> bi.positiveContainer to bi.positive
        SalesmanPaceStatus.PERLU_KEJAR -> bi.warningContainer to bi.warning
        SalesmanPaceStatus.KRITIS, SalesmanPaceStatus.TURUN -> bi.negativeContainer to bi.negative
        SalesmanPaceStatus.STABIL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
fun SalesmanPaceBadge(
    status: SalesmanPaceStatus,
    compact: Boolean = false
) {
    val (bg, fg) = salesmanPaceColors(status)
    ProductTagPill(
        text = if (compact) status.shortLabel else status.label,
        bgColor = bg,
        fgColor = fg
    )
}

@Composable
fun SalesmanStickyTableHeader(
    horizScroll: ScrollState,
    sortCol: SalesmanSortCol,
    sortDesc: Boolean,
    isSinglePeriodScope: Boolean,
    onToggleSort: (SalesmanSortCol) -> Unit
) {
    val bi = LocalBiColors.current

    Surface(
        color = bi.tableHeaderBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.7.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Sticky Left Column Header (SALESMAN)
            Box(
                modifier = Modifier
                    .width(STICKY_NAME_COL_WIDTH)
                    .fillMaxHeight()
                    .background(bi.tableHeaderBg)
                    .clickable { onToggleSort(SalesmanSortCol.NAME) }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "SALESMAN",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (sortCol == SalesmanSortCol.NAME) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (sortCol == SalesmanSortCol.NAME) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = if (sortDesc) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            // Sticky divider
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(bi.borderSubtle)
            )

            // Scrollable Right Columns
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizScroll)
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StickyMetricHeaderCell("OMSET", 98.dp, sortCol == SalesmanSortCol.OMSET, sortDesc) {
                    onToggleSort(SalesmanSortCol.OMSET)
                }
                StickyMetricHeaderCell("ACH %", 76.dp, sortCol == SalesmanSortCol.ACH_PCT, sortDesc) {
                    onToggleSort(SalesmanSortCol.ACH_PCT)
                }
                StickyMetricHeaderCell(
                    label = if (isSinglePeriodScope) "GAP/HK" else "GAP TOT",
                    width = 92.dp,
                    active = sortCol == SalesmanSortCol.GAP_PER_HK,
                    desc = sortDesc
                ) {
                    onToggleSort(SalesmanSortCol.GAP_PER_HK)
                }
                StickyMetricHeaderCell("HHT %", 82.dp, sortCol == SalesmanSortCol.HHT_COV, sortDesc) {
                    onToggleSort(SalesmanSortCol.HHT_COV)
                }
                StickyMetricHeaderCell("BELUM", 64.dp, sortCol == SalesmanSortCol.BELUM_BELI, sortDesc) {
                    onToggleSort(SalesmanSortCol.BELUM_BELI)
                }
                StickyMetricHeaderCell("EC", 58.dp, sortCol == SalesmanSortCol.EC, sortDesc) {
                    onToggleSort(SalesmanSortCol.EC)
                }
                StickyMetricHeaderCell("IPT", 58.dp, sortCol == SalesmanSortCol.IPT, sortDesc) {
                    onToggleSort(SalesmanSortCol.IPT)
                }
                StickyMetricHeaderCell("VIR", 62.dp, sortCol == SalesmanSortCol.VIR, sortDesc) {
                    onToggleSort(SalesmanSortCol.VIR)
                }
                StickyMetricHeaderCell("DROP", 86.dp, sortCol == SalesmanSortCol.DROP_SIZE, sortDesc) {
                    onToggleSort(SalesmanSortCol.DROP_SIZE)
                }
                StickyMetricHeaderCell("Δ 5W", 72.dp, sortCol == SalesmanSortCol.DELTA_5W, sortDesc) {
                    onToggleSort(SalesmanSortCol.DELTA_5W)
                }
                StickyMetricHeaderCell("RETUR %", 74.dp, sortCol == SalesmanSortCol.RETUR_PCT, sortDesc) {
                    onToggleSort(SalesmanSortCol.RETUR_PCT)
                }
                StickyMetricHeaderCell("KARTON", 76.dp, sortCol == SalesmanSortCol.CARTON, sortDesc) {
                    onToggleSort(SalesmanSortCol.CARTON)
                }
                StickyMetricHeaderCell("FAKTUR", 66.dp, sortCol == SalesmanSortCol.INVOICE, sortDesc) {
                    onToggleSort(SalesmanSortCol.INVOICE)
                }
                StickyMetricHeaderCell("SHARE %", 70.dp, sortCol == SalesmanSortCol.SHARE, sortDesc) {
                    onToggleSort(SalesmanSortCol.SHARE)
                }
            }
        }
    }
}

@Composable
private fun StickyMetricHeaderCell(
    label: String,
    width: Dp,
    active: Boolean,
    desc: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .width(width)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
            ),
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        if (active) {
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = if (desc) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
fun SalesmanStickyTableRow(
    row: SalesmanPerformanceRow,
    index: Int,
    horizScroll: ScrollState,
    isSinglePeriodScope: Boolean,
    onClick: () -> Unit
) {
    val bi = LocalBiColors.current
    val rowBg = if (index % 2 == 1) bi.tableAltRowBg else MaterialTheme.colorScheme.surface
    val (_, statusColor) = salesmanPaceColors(row.paceStatus)
    val retColor = when (row.returnStatus) {
        ProductReturnStatus.KRITIS -> bi.negative
        ProductReturnStatus.WASPADA -> bi.warning
        ProductReturnStatus.NORMAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val deltaColor = when {
        row.delta5wPct == null -> MaterialTheme.colorScheme.onSurfaceVariant
        row.delta5wPct >= 5.0 -> bi.positive
        row.delta5wPct <= -5.0 -> bi.negative
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = rowBg,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(
            width = if (row.returnStatus == ProductReturnStatus.KRITIS || row.paceStatus == SalesmanPaceStatus.KRITIS) 0.8.dp else 0.5.dp,
            color = if (row.returnStatus == ProductReturnStatus.KRITIS) bi.negative.copy(alpha = 0.45f) else bi.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag("salesman_row_${index + 1}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Sticky Left Name Column
            Column(
                modifier = Modifier
                    .width(STICKY_NAME_COL_WIDTH)
                    .fillMaxHeight()
                    .background(rowBg)
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = "${index + 1}. ${row.salesman}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = buildString {
                        if (row.salesTeam.isNotBlank()) append("${row.salesTeam} · ")
                        append(row.coverageLabel)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Sticky right border
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(bi.borderSubtle)
            )

            // Scrollable Numeric Metrics
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizScroll)
                    .padding(horizontal = 4.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StickyMonoCell(
                    text = M245Formatters.compactRp(row.omset, false),
                    width = 98.dp,
                    bold = true
                )
                StickyMonoCell(
                    text = if (row.hasTarget) M245Formatters.pct(row.achPct) else "—",
                    width = 76.dp,
                    bold = row.hasTarget,
                    color = if (row.hasTarget) statusColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
                StickyMonoCell(
                    text = when {
                        !row.hasTarget -> "—"
                        isSinglePeriodScope && row.gapPerRemainingHk > 0.0 -> M245Formatters.compactRp(row.gapPerRemainingHk, false)
                        isSinglePeriodScope && row.gapOmset >= 0.0 -> "Tercapai"
                        else -> (if (row.gapOmset >= 0) "+" else "-") + M245Formatters.compactRp(kotlin.math.abs(row.gapOmset), false)
                    },
                    width = 92.dp,
                    bold = row.hasTarget,
                    color = when {
                        !row.hasTarget -> MaterialTheme.colorScheme.onSurfaceVariant
                        row.gapOmset >= 0.0 -> bi.positive
                        else -> bi.negative
                    }
                )
                Column(
                    modifier = Modifier
                        .width(82.dp)
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = if (row.dmpCount > 0) M245Formatters.pct(row.hhtCoveragePct) else "—",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Text(
                        text = if (row.dmpCount > 0) "${row.oa}/${row.dmpCount}" else "${row.oa} OA",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                StickyMonoCell(
                    text = if (row.dmpCount > 0) M245Formatters.fmtInt(row.notYetCount) else "—",
                    width = 64.dp,
                    bold = row.notYetCount > 0,
                    color = if (row.notYetCount > 0) bi.warning else MaterialTheme.colorScheme.onSurfaceVariant
                )
                StickyMonoCell(M245Formatters.fmtDec1(row.efektifCall), 58.dp)
                StickyMonoCell(M245Formatters.fmtDec1(row.ipt), 58.dp)
                StickyMonoCell(String.format(Locale.US, "%.2fx", row.vir), 62.dp)
                StickyMonoCell(M245Formatters.compactRp(row.dropSizeRp, false), 86.dp)
                StickyMonoCell(
                    text = row.delta5wPct?.let { String.format(Locale.US, "%+.0f%%", it) } ?: "—",
                    width = 72.dp,
                    bold = row.delta5wPct != null && kotlin.math.abs(row.delta5wPct) >= 5.0,
                    color = deltaColor
                )
                StickyMonoCell(
                    text = M245Formatters.pct(row.returnPct),
                    width = 74.dp,
                    bold = row.returnStatus != ProductReturnStatus.NORMAL,
                    color = retColor
                )
                StickyMonoCell(M245Formatters.fmtDec1(row.qtyCarton), 76.dp)
                StickyMonoCell(M245Formatters.fmtInt(row.invoices), 66.dp)
                StickyMonoCell(M245Formatters.pct(row.sharePct), 70.dp)
            }
        }
    }
}

@Composable
private fun StickyMonoCell(
    text: String,
    width: Dp,
    bold: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = JetBrainsMono,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            fontSize = 11.5.sp
        ),
        color = color,
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@Composable
fun SalesmanTeamSummaryCard(
    group: SalesmanTeamSummaryRow,
    rank: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.9.dp, bi.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("salesman_team_card_$rank")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = group.groupName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${group.salesmanCount} salesman · ${group.onTrackCount} on-track/naik · Share ${M245Formatters.pct(group.sharePct)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SalesmanPaceBadge(status = group.paceStatus, compact = true)
                    if (group.returnPct >= 2.0) {
                        ReturnRateBadge(returnPct = group.returnPct, status = group.returnStatus)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bi.tableAltRowBg, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TeamMetricCol(
                    label = "Omset Netto",
                    value = M245Formatters.compactRp(group.omset, false),
                    sub = if (group.hasTarget) "Ach ${M245Formatters.pct(group.achPct)}" else "${M245Formatters.fmtDec1(group.qtyCarton)} Ktn",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.1f)
                )
                TeamMetricCol(
                    label = "Coverage HHT",
                    value = if (group.dmpCount > 0) M245Formatters.pct(group.coverageDmpPct) else "${group.oaCount} OA",
                    sub = if (group.dmpCount > 0) "${group.oaCount}/${group.dmpCount} · -${group.notYetCount}" else "DMP belum ada",
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TeamMetricCol(
                    label = "EC · IPT · VIR",
                    value = "${M245Formatters.fmtDec1(group.avgEc)} · ${M245Formatters.fmtDec1(group.avgIpt)}",
                    sub = "VIR ${String.format(Locale.US, "%.2fx", group.avgVir)} · Ret ${M245Formatters.pct(group.returnPct)}",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.05f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val barProgress = if (group.hasTarget) {
                    (group.achPct / 100.0).toFloat().coerceIn(0f, 1f)
                } else {
                    (group.sharePct / 100.0).toFloat().coerceIn(0f, 1f)
                }
                LinearProgressIndicator(
                    progress = { barProgress },
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(modifier = Modifier.width(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Lihat Salesman",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamMetricCol(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
