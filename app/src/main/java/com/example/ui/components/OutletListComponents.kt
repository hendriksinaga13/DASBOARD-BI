package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Send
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.OutletFollowUpEntity
import com.example.domain.M245Formatters
import com.example.domain.OutletDropRiskEngine
import com.example.domain.OutletFollowUpStatus
import com.example.domain.OutletHealthStatus
import com.example.domain.OutletMissionEngine
import com.example.domain.OutletMissionPillarStatus
import com.example.domain.OutletMissionSummary
import com.example.domain.OutletMonitoringRow
import com.example.domain.OutletRiskSeverity
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

private val OUTLET_COL_NAME_W = 196.dp
private val OUTLET_COL_UNIT_W = 68.dp
private val OUTLET_COL_NUM_W = 92.dp
private val OUTLET_COL_MISSION_W = 160.dp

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
fun OutletMissionListHeaderBar(
    totalCount: Int,
    activeFilterLabel: String = "",
    isSelectionMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag("outlet_mission_list_header"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Rincian Per Outlet (${M245Formatters.fmtInt(totalCount)} toko)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = when {
                    isSelectionMode -> "Ketuk outlet lain untuk memilih · Tekan titik 3 di atas untuk aksi"
                    activeFilterLabel.isNotBlank() -> "Filter aktif: $activeFilterLabel · Tekan lama untuk multi-select"
                    else -> "Tekan lama pada outlet untuk mengaktifkan multi-select"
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OutletSummaryCard(
    row: OutletMonitoringRow,
    followUp: OutletFollowUpEntity?,
    onClick: () -> Unit,
    onTogglePriority: () -> Unit,
    indexNumber: Int = 0,
    showSalesmanMeta: Boolean = true,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onQuickWhatsApp: (() -> Unit)? = null,
    onQuickNote: (() -> Unit)? = null,
    onQuickVisit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val haptic = LocalHapticFeedback.current
    val isPriority = followUp?.isPriority == true
    val followStatus = OutletFollowUpStatus.fromCode(followUp?.status)
    val hasNote = !followUp?.note.isNullOrBlank() || !followUp?.nextVisitDate.isNullOrBlank()
    val risk = OutletDropRiskEngine.assess(row, followUp)

    val isOaActive = row.oaFlag == 1
    val oaLabel = if (isOaActive) "OA" else "NON OA"
    val oaBg = if (isOaActive) bi.positiveContainer else bi.negativeContainer
    val oaFg = if (isOaActive) bi.positive else bi.negative
    val gapColor = if (row.gapOms >= 0.0) bi.positive else bi.negative
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val inkColor = MaterialTheme.colorScheme.onSurface

    val w5Str = M245Formatters.compactFieldAmount(row.avg5wOms, uppercaseSuffix = true)
    val w13Str = M245Formatters.compactFieldAmount(row.avg13wOms, uppercaseSuffix = true)
    val lmStr = M245Formatters.compactFieldAmount(row.avgLmOms, uppercaseSuffix = true)
    val mtdStr = M245Formatters.compactFieldAmount(row.capaiOms, uppercaseSuffix = true)
    val gapStr = M245Formatters.compactFieldAmount(row.gapOms, uppercaseSuffix = true, showPlus = true)

    val numPrefix = if (indexNumber > 0) "${indexNumber.toString().padStart(2, '0')}. " else ""
    val recencyText = M245Formatters.formatOrderRecency(row.lastOrderDate, row.daysSinceLastOrder)
    val resolvedInsight = row.mission.actionInsight.ifBlank {
        if (row.mission.hasAnyApplicable) {
            OutletMissionEngine.synthesizeInsight(row.mission, row.gapOms).first
        } else {
            ""
        }
    }

    Surface(
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = when {
                isSelected -> 1.5.dp
                isPriority -> 1.15.dp
                else -> 0.75.dp
            },
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
                isPriority -> bi.warning.copy(alpha = 0.65f)
                else -> bi.borderSubtle.copy(alpha = 0.95f)
            }
        ),
        shadowElevation = if (isSelected) 1.5.dp else 0.5.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    if (onLongClick != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                }
            )
            .testTag("outlet_card_${row.key}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 13.dp, end = 4.dp, top = 3.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // Row 1: "01. Nama Toko [Tipe]" + "[OA/NON OA]" + "GAP: -1JT" + Priority Star (48dp touch target)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "$numPrefix${row.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = inkColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (row.tipe.isNotBlank() && row.tipe != "—") {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = row.tipe,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    color = oaBg,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = oaLabel,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = oaFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = mutedColor, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp)) {
                            append("GAP:")
                        }
                        withStyle(SpanStyle(color = gapColor, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)) {
                            append(gapStr)
                        }
                    },
                    fontFamily = JetBrainsMono,
                    maxLines = 1
                )

                if (isSelectionMode) {
                    IconButton(
                        onClick = onClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("outlet_select_checkbox_${row.key}")
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = if (isSelected) "Terpilih" else "Pilih outlet",
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else mutedColor.copy(alpha = 0.7f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = onTogglePriority,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("outlet_priority_btn_${row.key}")
                    ) {
                        Icon(
                            imageVector = if (isPriority) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (isPriority) "Hapus prioritas" else "Tandai prioritas",
                            tint = if (isPriority) bi.warning else mutedColor.copy(alpha = 0.7f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Row 2: Order Terakhir: X hari lalu (dd/MM/yyyy) + optional Salesman/FollowUp meta
            val metaLine = buildString {
                append(recencyText)
                if (showSalesmanMeta && row.salesman.isNotBlank() && row.salesman != "—") {
                    append(" · ${row.salesman}")
                }
                if (followStatus != OutletFollowUpStatus.NONE) {
                    append(" · [${followStatus.label}]")
                }
            }
            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.5.sp,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 9.dp)
            )

            // Risk Badges for Drop >=30% or Lama >=14h
            if (risk.isDrop30 || risk.isDormant14d) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, end = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (risk.isDrop30) {
                        Surface(
                            color = bi.negativeContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Drop -${risk.dropPct.toInt()}%",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = bi.negative,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (risk.isDormant14d) {
                        val dormantLabel = if (row.daysSinceLastOrder != null && row.daysSinceLastOrder >= 14) {
                            "Lama ${row.daysSinceLastOrder}h"
                        } else {
                            "Belum Beli"
                        }
                        Surface(
                            color = bi.warningContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = dormantLabel,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = bi.warning,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (risk.severity == OutletRiskSeverity.KRITIS) {
                        Surface(
                            color = bi.negative,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "KRITIS",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Row 3: Single-line benchmark & MTD strip
            // "AVG 5W: 2JT | 13W: 3JT | LM: 2.5JT | MTD: 12JT"
            val metricsLine = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = inkColor)) {
                    append("AVG 5W:$w5Str")
                }
                withStyle(SpanStyle(color = mutedColor.copy(alpha = 0.55f))) { append(" | ") }
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = inkColor)) {
                    append("13W:$w13Str")
                }
                withStyle(SpanStyle(color = mutedColor.copy(alpha = 0.55f))) { append(" | ") }
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = inkColor)) {
                    append("LM:$lmStr")
                }
                withStyle(SpanStyle(color = mutedColor.copy(alpha = 0.55f))) { append(" | ") }
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)) {
                    append("MTD:$mtdStr")
                }
            }
            Text(
                text = metricsLine,
                fontFamily = JetBrainsMono,
                fontSize = 10.5.sp,
                letterSpacing = (-0.25).sp,
                lineHeight = 15.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 1.dp, end = 9.dp)
            )

            // Rows 4-7: Numbered 1-4 Mission Checklist (PRODUK FOKUS, NPL, PROGRAM BERJALAN, MUST HAVE SKU)
            if (row.mission.hasAnyApplicable) {
                HorizontalDivider(
                    color = bi.borderSubtle.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 3.dp, bottom = 2.dp, end = 9.dp)
                )
                OutletMissionChecklistPanel(
                    mission = row.mission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 9.dp)
                )
            }

            // Row 8: Actionable Cross-Pillar Insight Callout
            if (resolvedInsight.isNotBlank()) {
                OutletMissionInsightBox(
                    insightText = resolvedInsight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, end = 9.dp)
                )
            }

            // Optional compact Visit Note Preview (only when saved)
            if (followUp != null && hasNote) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, end = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.EditNote,
                        contentDescription = null,
                        tint = bi.warning,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = buildString {
                            if (followUp.note.isNotBlank()) append(followUp.note.trim())
                            if (followUp.nextVisitDate.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append("Jadwal ${M245Formatters.fmtDateSlash(followUp.nextVisitDate)}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = bi.warning,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 1-Tap Quick Action Strip (hidden during Multi-Select so tapping card cleanly toggles selection)
            if (!isSelectionMode && (onQuickWhatsApp != null || onQuickNote != null || onQuickVisit != null)) {
                HorizontalDivider(
                    color = bi.borderSubtle.copy(alpha = 0.65f),
                    modifier = Modifier.padding(top = 5.dp, bottom = 3.dp, end = 9.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onQuickWhatsApp != null) {
                        OutletCardQuickActionPill(
                            icon = Icons.Default.Send,
                            label = "WA Sales",
                            accent = MaterialTheme.colorScheme.primary,
                            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            onClick = onQuickWhatsApp,
                            testTag = "outlet_quick_wa_${row.key}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (onQuickNote != null) {
                        OutletCardQuickActionPill(
                            icon = Icons.Default.EditNote,
                            label = if (hasNote) "Catatan ✓" else "Catatan",
                            accent = if (hasNote) bi.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            container = if (hasNote) bi.warningContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            onClick = onQuickNote,
                            testTag = "outlet_quick_note_${row.key}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (onQuickVisit != null) {
                        val visited = followStatus == OutletFollowUpStatus.DIKUNJUNGI || followStatus == OutletFollowUpStatus.SELESAI
                        OutletCardQuickActionPill(
                            icon = Icons.Default.CheckCircle,
                            label = if (visited) followStatus.label else "Kunjungi",
                            accent = if (visited) bi.positive else MaterialTheme.colorScheme.onSurface,
                            container = if (visited) bi.positiveContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            onClick = onQuickVisit,
                            testTag = "outlet_quick_visit_${row.key}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OutletCardQuickActionPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = container,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
            OutletHeaderCell("PRODUK FOKUS", OUTLET_COL_MISSION_W, TextAlign.Start)
            OutletHeaderCell("NPL", OUTLET_COL_MISSION_W, TextAlign.Start)
            OutletHeaderCell("PROGRAM", OUTLET_COL_MISSION_W, TextAlign.Start)
            OutletHeaderCell("MUST HAVE SKU", OUTLET_COL_MISSION_W, TextAlign.Start)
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

            OutletMissionTableCell(row.mission.focus)
            OutletMissionTableCell(row.mission.npl)
            OutletMissionTableCell(row.mission.program)
            OutletMissionTableCell(row.mission.mustHave)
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
            Spacer(modifier = Modifier.width(OUTLET_COL_MISSION_W * 4))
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

@Composable
private fun OutletMissionTableCell(status: OutletMissionPillarStatus) {
    val bi = LocalBiColors.current
    val fg = when {
        !status.isApplicable -> MaterialTheme.colorScheme.onSurfaceVariant
        status.isComplete -> bi.positive
        status.fulfilledCount > 0 -> bi.warning
        else -> bi.negative
    }
    Column(
        modifier = Modifier
            .width(OUTLET_COL_MISSION_W)
            .padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = status.scoreText,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            color = fg
        )
        Text(
            text = if (status.isApplicable) status.missingText else "—",
            style = MaterialTheme.typography.bodySmall,
            fontSize = 10.5.sp,
            lineHeight = 13.5.sp,
            color = if (status.isComplete) bi.positive else MaterialTheme.colorScheme.onSurface,
            softWrap = true
        )
    }
}

@Composable
fun OutletMissionChecklistPanel(
    mission: OutletMissionSummary,
    modifier: Modifier = Modifier
) {
    val activePillars = buildList {
        if (mission.focus.isApplicable) add("PRODUK FOKUS" to mission.focus)
        if (mission.npl.isApplicable) add("NPL" to mission.npl)
        if (mission.program.isApplicable) add("PROGRAM BERJALAN" to mission.program)
        if (mission.mustHave.isApplicable) add("MUST HAVE SKU" to mission.mustHave)
        mission.customPillars.forEach { custom ->
            if (custom.status.isApplicable) add(custom.title.uppercase() to custom.status)
        }
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.5.dp)
    ) {
        activePillars.forEachIndexed { idx, (label, status) ->
            MissionNumberedPillarRow(
                number = idx + 1,
                title = label,
                status = status
            )
        }
    }
}

@Composable
private fun MissionNumberedPillarRow(
    number: Int,
    title: String,
    status: OutletMissionPillarStatus
) {
    val bi = LocalBiColors.current
    val inkColor = MaterialTheme.colorScheme.onSurface
    val labelColor = if (status.isComplete) bi.positive else inkColor
    val bodyColor = if (status.isComplete) bi.positive else inkColor

    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = labelColor
                )
            ) {
                append("$number. $title ${status.scoreText} : ")
            }
            withStyle(
                SpanStyle(
                    fontWeight = if (status.isComplete) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 11.5.sp,
                    color = bodyColor
                )
            ) {
                append(if (status.isComplete) "-" else status.missingText)
            }
        },
        lineHeight = 16.sp,
        softWrap = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun OutletMissionInsightBox(
    insightText: String,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer

    Surface(
        color = container,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.75.dp, primary.copy(alpha = 0.28f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lightbulb,
                contentDescription = "Insight",
                tint = primary,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(14.dp)
            )
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = primary)) {
                        append("Insight: ")
                    }
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = onContainer)) {
                        append(insightText)
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                softWrap = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun OutletMissionDetailCard(
    mission: OutletMissionSummary,
    tipe: String,
    monitoring: OutletMonitoringRow? = null,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val resolvedInsight = mission.actionInsight.ifBlank {
        if (mission.hasAnyApplicable) {
            OutletMissionEngine.synthesizeInsight(mission, monitoring?.gapOms ?: 0.0).first
        } else {
            ""
        }
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("outlet_mission_detail_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kartu Misi Outlet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (tipe.isNotBlank() && tipe != "—") {
                            "Program & MHS sesuai Tipe: $tipe · Fokus & NPL berlaku umum"
                        } else {
                            "Evaluasi Produk Fokus, NPL, Program Berjalan & Must Have SKU"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (monitoring != null) {
                    val isOa = monitoring.oaFlag == 1
                    val gapStr = M245Formatters.compactFieldAmount(monitoring.gapOms, uppercaseSuffix = true, showPlus = true)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = if (isOa) bi.positiveContainer else bi.negativeContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isOa) "OA" else "NON OA",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = if (isOa) bi.positive else bi.negative,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "GAP:$gapStr",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.5.sp,
                            color = if (monitoring.gapOms >= 0.0) bi.positive else bi.negative
                        )
                    }
                } else if (mission.hasAnyApplicable) {
                    val isDone = !mission.hasPendingMission
                    Surface(
                        color = if (isDone) bi.positiveContainer else bi.warningContainer,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "${mission.totalFulfilled}/${mission.totalItems}",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (isDone) bi.positive else bi.warning,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (monitoring != null) {
                val w5Str = M245Formatters.compactFieldAmount(monitoring.avg5wOms, uppercaseSuffix = true)
                val w13Str = M245Formatters.compactFieldAmount(monitoring.avg13wOms, uppercaseSuffix = true)
                val lmStr = M245Formatters.compactFieldAmount(monitoring.avgLmOms, uppercaseSuffix = true)
                val mtdStr = M245Formatters.compactFieldAmount(monitoring.capaiOms, uppercaseSuffix = true)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "AVG 5W:$w5Str | 13W:$w13Str | LM:$lmStr | MTD:$mtdStr",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = (-0.2).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            if (!mission.hasAnyApplicable) {
                Text(
                    text = "Belum ada aturan Produk Fokus, NPL, Program Berjalan, atau Must Have SKU yang aktif untuk outlet ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val activePillars = buildList {
                    if (mission.focus.isApplicable) add("PRODUK FOKUS" to mission.focus)
                    if (mission.npl.isApplicable) add("NPL" to mission.npl)
                    if (mission.program.isApplicable) add("PROGRAM BERJALAN" to mission.program)
                    if (mission.mustHave.isApplicable) add("MUST HAVE SKU" to mission.mustHave)
                    mission.customPillars.forEach { custom ->
                        if (custom.status.isApplicable) add(custom.title.uppercase() to custom.status)
                    }
                }
                activePillars.forEachIndexed { idx, (title, st) ->
                    MissionDetailPillarBlock(
                        number = idx + 1,
                        title = title,
                        status = st
                    )
                }
                if (resolvedInsight.isNotBlank()) {
                    OutletMissionInsightBox(insightText = resolvedInsight)
                }
            }
        }
    }
}

@Composable
private fun MissionDetailPillarBlock(
    number: Int,
    title: String,
    status: OutletMissionPillarStatus
) {
    val bi = LocalBiColors.current
    val (bg, fg) = when {
        status.isComplete -> bi.positiveContainer to bi.positive
        status.fulfilledCount > 0 -> bi.warningContainer to bi.warning
        else -> bi.negativeContainer to bi.negative
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$number. $title",
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(color = bg, shape = CircleShape) {
                    Text(
                        text = status.scoreText,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = if (status.isComplete) {
                    "Belum Tercapai: - (Semua terpenuhi)"
                } else {
                    "Belum Tercapai: ${status.missingText}"
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (status.isComplete) bi.positive else bi.negative,
                softWrap = true
            )
            if (status.fulfilledLabels.isNotEmpty()) {
                Text(
                    text = "Sudah Tercapai: ${status.fulfilledLabels.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    softWrap = true
                )
            }
        }
    }
}
