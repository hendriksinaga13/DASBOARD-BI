package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.ParetoClass
import com.example.domain.ProductContributionRow
import com.example.domain.ProductGroupSummaryRow
import com.example.domain.ProductProgramTag
import com.example.domain.ProductReturnStatus
import com.example.domain.ProductSortBy
import com.example.domain.ProductTrendStatus
import com.example.domain.ZeroSalesProductRow
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale

@Composable
fun ProductTagPill(
    text: String,
    bgColor: Color,
    fgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            ),
            color = fgColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun ParetoBadge(pareto: ParetoClass) {
    val bi = LocalBiColors.current
    val (bg, fg) = when (pareto) {
        ParetoClass.A -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ParetoClass.B -> bi.infoContainer to bi.info
        ParetoClass.C -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    ProductTagPill(text = "Kelas ${pareto.code}", bgColor = bg, fgColor = fg)
}

@Composable
fun ProgramTagBadge(tag: ProductProgramTag) {
    val bi = LocalBiColors.current
    val (bg, fg) = when (tag) {
        ProductProgramTag.FOKUS -> bi.purpleContainer to bi.purple
        ProductProgramTag.NPL -> bi.infoContainer to bi.info
        ProductProgramTag.MUST_HAVE -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    ProductTagPill(text = tag.label, bgColor = bg, fgColor = fg)
}

@Composable
fun TrendDeltaBadge(
    status: ProductTrendStatus,
    delta5wPct: Double?
) {
    val bi = LocalBiColors.current
    val (bg, fg, label) = when (status) {
        ProductTrendStatus.NAIK -> Triple(
            bi.positiveContainer,
            bi.positive,
            delta5wPct?.let { String.format(Locale.US, "▲ +%.0f%%", it) } ?: "▲ Naik"
        )
        ProductTrendStatus.TURUN -> Triple(
            bi.negativeContainer,
            bi.negative,
            delta5wPct?.let { String.format(Locale.US, "▼ %.0f%%", it) } ?: "▼ Turun"
        )
        ProductTrendStatus.BARU -> Triple(
            bi.infoContainer,
            bi.info,
            "Baru"
        )
        ProductTrendStatus.STABIL -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            delta5wPct?.let { String.format(Locale.US, "• %+.0f%%", it) } ?: "• Stabil"
        )
    }
    ProductTagPill(text = label, bgColor = bg, fgColor = fg)
}

@Composable
fun ReturnRateBadge(
    returnPct: Double,
    status: ProductReturnStatus
) {
    val bi = LocalBiColors.current
    val (bg, fg) = when (status) {
        ProductReturnStatus.KRITIS -> bi.negativeContainer to bi.negative
        ProductReturnStatus.WASPADA -> bi.warningContainer to bi.warning
        ProductReturnStatus.NORMAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    ProductTagPill(
        text = "Retur ${M245Formatters.pct(returnPct)}",
        bgColor = bg,
        fgColor = fg
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ProductSummaryCard(
    row: ProductContributionRow,
    rank: Int,
    onClick: () -> Unit,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onQuickPushWhatsApp: (() -> Unit)? = null,
    onQuickUnboughtOutlets: (() -> Unit)? = null,
    onQuickLogPush: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val haptic = LocalHapticFeedback.current
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        row.returnStatus == ProductReturnStatus.KRITIS -> bi.negative.copy(alpha = 0.45f)
        row.paretoClass == ParetoClass.A -> MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
        else -> bi.borderSubtle
    }
    val cardContainer = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val basisCount = if (row.usesDmpBasis) row.dmpBaseCount else row.activeOaBaseCount
    val basisLabel = if (row.usesDmpBasis) "DMP" else "OA"
    val hasQuickActions = !isSelectionMode && (
        onQuickPushWhatsApp != null || onQuickUnboughtOutlets != null || onQuickLogPush != null
    )

    Surface(
        color = cardContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (isSelected) 1.5.dp else 0.9.dp, borderColor),
        shadowElevation = if (isSelected) 1.5.dp else 0.5.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let { handler ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        handler()
                    }
                }
            )
            .testTag("product_card_${row.pcode.ifBlank { rank.toString() }}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header: Optional selection icon + Rank + Product Name + Trend Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isSelectionMode) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = if (isSelected) "SKU terpilih" else "SKU belum dipilih",
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp)
                        )
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "#$rank · ${row.product}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                if (row.pcode.isNotBlank()) append("${row.pcode} · ")
                                if (row.kemasan.isNotBlank()) append("${row.kemasan} · ")
                                append(row.divisi.ifBlank { "—" })
                                if (row.subbrand.isNotBlank() && row.subbrand != "—") {
                                    append(" · ${row.subbrand}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TrendDeltaBadge(status = row.trendStatus, delta5wPct = row.delta5wPct)
            }

            // Badge strip: Pareto + Program tags + Return alert
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ParetoBadge(row.paretoClass)
                row.programTags.forEach { tag ->
                    ProgramTagBadge(tag)
                }
                if (row.returnPct > 0.0) {
                    ReturnRateBadge(returnPct = row.returnPct, status = row.returnStatus)
                }
            }

            // 3-Column Metrics Grid (Zero horizontal scrolling on mobile)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bi.tableAltRowBg, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProductMetricBox(
                    label = "Omset Netto",
                    value = M245Formatters.compactRp(row.omset, false),
                    subValue = "Share ${M245Formatters.pct(row.sharePct)}",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.1f)
                )
                ProductMetricBox(
                    label = "Qty Karton",
                    value = "${M245Formatters.fmtDec1(row.qtyCarton)} Ktn",
                    subValue = "Drop ${M245Formatters.fmtDec1(row.dropSizeCarton)}/OA",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                ProductMetricBox(
                    label = "Penetrasi $basisLabel",
                    value = M245Formatters.pct(row.penetrationPct),
                    subValue = "${M245Formatters.fmtInt(row.oaCount)}/${M245Formatters.fmtInt(basisCount)} toko",
                    valueColor = if (row.penetrationPct >= 30.0) bi.positive else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Compact Penetration Progress Bar
            LinearProgressIndicator(
                progress = { (row.penetrationPct / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = if (row.paretoClass == ParetoClass.A) MaterialTheme.colorScheme.primary else bi.info,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            // Footer: 5W / LM weekly pace
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buildString {
                        append("5W: ")
                        append(if (row.avg5wOmset > 0.0) M245Formatters.compactRp(row.avg5wOmset, false) else "—")
                        append(" · LM: ")
                        append(if (row.avgLmOmset > 0.0) M245Formatters.compactRp(row.avgLmOmset, false) else "—")
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!hasQuickActions) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isSelectionMode) {
                                if (isSelected) "Terpilih" else "Ketuk pilih"
                            } else {
                                "Detail & Belum Beli"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!isSelectionMode) {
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

            // 3 Clean 1-Tap Action Buttons (Dorong WA, Toko Blm Beli, Catat)
            if (hasQuickActions) {
                HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onQuickPushWhatsApp != null) {
                        ProductQuickActionChip(
                            icon = Icons.Default.Share,
                            label = "Dorong WA",
                            tint = bi.positive,
                            container = bi.positiveContainer.copy(alpha = 0.75f),
                            testTag = "product_quick_wa_${row.pcode.ifBlank { rank.toString() }}",
                            onClick = onQuickPushWhatsApp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (onQuickUnboughtOutlets != null) {
                        ProductQuickActionChip(
                            icon = Icons.Default.Storefront,
                            label = "Blm Beli",
                            tint = MaterialTheme.colorScheme.primary,
                            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            testTag = "product_quick_unbought_${row.pcode.ifBlank { rank.toString() }}",
                            onClick = onQuickUnboughtOutlets,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (onQuickLogPush != null) {
                        ProductQuickActionChip(
                            icon = Icons.Default.EditNote,
                            label = "Catat",
                            tint = bi.info,
                            container = bi.infoContainer.copy(alpha = 0.7f),
                            testTag = "product_quick_log_${row.pcode.ifBlank { rank.toString() }}",
                            onClick = onQuickLogPush,
                            modifier = Modifier.weight(0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductQuickActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    container: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = container,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.75.dp, tint.copy(alpha = 0.25f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProductMetricBox(
    label: String,
    value: String,
    subValue: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(1.dp)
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
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subValue,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ProductGroupSummaryCard(
    group: ProductGroupSummaryRow,
    rank: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val basisLabel = if (group.usesDmpBasis) "DMP" else "OA"
    val drillHint = if (group.isDivision) "Lihat Subbrand" else "Lihat SKU"

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.9.dp, bi.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("product_group_card_${if (group.isDivision) "div" else "sub"}_$rank")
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
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${M245Formatters.fmtInt(group.activeSkuCount)} SKU aktif · Share ${M245Formatters.pct(group.sharePct)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrendDeltaBadge(status = group.trendStatus, delta5wPct = group.delta5wPct)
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
                ProductMetricBox(
                    label = "Omset Netto",
                    value = M245Formatters.compactRp(group.omset, false),
                    subValue = "5W ${if (group.avg5wOmset > 0.0) M245Formatters.compactRp(group.avg5wOmset, false) else "—"}",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.1f)
                )
                ProductMetricBox(
                    label = "Qty Karton",
                    value = "${M245Formatters.fmtDec1(group.qtyCarton)} Ktn",
                    subValue = "Retur ${M245Formatters.pct(group.returnPct)}",
                    valueColor = if (group.returnStatus == ProductReturnStatus.KRITIS) bi.negative else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                ProductMetricBox(
                    label = "Penetrasi $basisLabel",
                    value = M245Formatters.pct(group.penetrationPct),
                    subValue = "${M245Formatters.fmtInt(group.oaCount)} toko",
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LinearProgressIndicator(
                    progress = { (group.sharePct / 100.0).toFloat().coerceIn(0f, 1f) },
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
                        text = drillHint,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZeroSalesProductCard(
    item: ZeroSalesProductRow,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val isProgram = item.programTags.isNotEmpty()
    val border = if (isProgram) bi.warning.copy(alpha = 0.55f) else bi.borderSubtle

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.9.dp, border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        if (isProgram) bi.warningContainer else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isProgram) Icons.Default.WarningAmber else Icons.Default.Inventory2,
                    contentDescription = null,
                    tint = if (isProgram) bi.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.productName,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (item.pcode.isNotBlank()) append("${item.pcode} · ")
                        append(item.divisi)
                        if (item.subbrand.isNotBlank() && item.subbrand != "—") append(" · ${item.subbrand}")
                        if (item.kemasan.isNotBlank()) append(" · ${item.kemasan}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.programTags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        item.programTags.forEach { ProgramTagBadge(it) }
                    }
                }
            }
            ProductTagPill(
                text = "Rp 0",
                bgColor = bi.negativeContainer,
                fgColor = bi.negative
            )
        }
    }
}

@Composable
fun ProductSyncedTableHeader(
    horizScroll: ScrollState,
    sortBy: ProductSortBy,
    usesDmpBasis: Boolean,
    onSelectSort: (ProductSortBy) -> Unit
) {
    val bi = LocalBiColors.current
    val penHeader = if (usesDmpBasis) "PEN. DMP" else "PEN. OA"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(horizScroll)
            .background(bi.tableHeaderBg, RoundedCornerShape(8.dp))
            .padding(vertical = 8.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProductTableHeaderCell(
            text = "PRODUK / PCODE",
            width = 185.dp,
            align = TextAlign.Start,
            active = sortBy == ProductSortBy.NAME_ASC,
            onClick = { onSelectSort(ProductSortBy.NAME_ASC) }
        )
        ProductTableHeaderCell("KELAS", 62.dp, TextAlign.Center, false) {}
        ProductTableHeaderCell(
            text = "OMSET",
            width = 100.dp,
            align = TextAlign.End,
            active = sortBy == ProductSortBy.OMSET_DESC,
            onClick = { onSelectSort(ProductSortBy.OMSET_DESC) }
        )
        ProductTableHeaderCell(
            text = "KARTON",
            width = 82.dp,
            align = TextAlign.End,
            active = sortBy == ProductSortBy.CARTON_DESC,
            onClick = { onSelectSort(ProductSortBy.CARTON_DESC) }
        )
        ProductTableHeaderCell(
            text = penHeader,
            width = 88.dp,
            align = TextAlign.End,
            active = sortBy == ProductSortBy.PENETRATION_DESC,
            onClick = { onSelectSort(ProductSortBy.PENETRATION_DESC) }
        )
        ProductTableHeaderCell(
            text = "Δ 5W",
            width = 78.dp,
            align = TextAlign.End,
            active = sortBy == ProductSortBy.DELTA_5W_DESC || sortBy == ProductSortBy.DELTA_5W_ASC,
            onClick = {
                onSelectSort(
                    if (sortBy == ProductSortBy.DELTA_5W_DESC) ProductSortBy.DELTA_5W_ASC
                    else ProductSortBy.DELTA_5W_DESC
                )
            }
        )
        ProductTableHeaderCell(
            text = "RETUR %",
            width = 78.dp,
            align = TextAlign.End,
            active = sortBy == ProductSortBy.RETURN_DESC,
            onClick = { onSelectSort(ProductSortBy.RETURN_DESC) }
        )
        ProductTableHeaderCell("5W/MGG", 88.dp, TextAlign.End, false) {}
        ProductTableHeaderCell("LM/MGG", 88.dp, TextAlign.End, false) {}
        ProductTableHeaderCell("SHARE %", 74.dp, TextAlign.End, false) {}
    }
}

@Composable
private fun ProductTableHeaderCell(
    text: String,
    width: Dp,
    align: TextAlign,
    active: Boolean,
    onClick: () -> Unit
) {
    Text(
        text = if (active) "$text ↓" else text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
        ),
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        maxLines = 1,
        modifier = Modifier
            .width(width)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
fun ProductSyncedTableRow(
    row: ProductContributionRow,
    index: Int,
    horizScroll: ScrollState,
    onClick: () -> Unit
) {
    val bi = LocalBiColors.current
    val deltaColor = when (row.trendStatus) {
        ProductTrendStatus.NAIK -> bi.positive
        ProductTrendStatus.TURUN -> bi.negative
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val retColor = when (row.returnStatus) {
        ProductReturnStatus.KRITIS -> bi.negative
        ProductReturnStatus.WASPADA -> bi.warning
        ProductReturnStatus.NORMAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val basisCount = if (row.usesDmpBasis) row.dmpBaseCount else row.activeOaBaseCount

    Surface(
        color = if (index % 2 == 1) bi.tableAltRowBg else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.5.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(horizScroll)
                .padding(horizontal = 8.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(185.dp)
                    .padding(end = 6.dp)
            ) {
                Text(
                    text = row.product,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (row.pcode.isNotBlank()) append("${row.pcode} · ")
                        append(row.subbrand.ifBlank { row.divisi })
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier.width(62.dp),
                contentAlignment = Alignment.Center
            ) {
                ParetoBadge(row.paretoClass)
            }
            ProductMonoCell(M245Formatters.compactRp(row.omset, false), 100.dp, bold = true)
            ProductMonoCell(M245Formatters.fmtDec1(row.qtyCarton), 82.dp)
            Column(
                modifier = Modifier
                    .width(88.dp)
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = M245Formatters.pct(row.penetrationPct),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${row.oaCount}/$basisCount",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ProductMonoCell(
                text = row.delta5wPct?.let { String.format(Locale.US, "%+.0f%%", it) } ?: "—",
                width = 78.dp,
                bold = row.trendStatus == ProductTrendStatus.NAIK || row.trendStatus == ProductTrendStatus.TURUN,
                color = deltaColor
            )
            ProductMonoCell(
                text = M245Formatters.pct(row.returnPct),
                width = 78.dp,
                bold = row.returnStatus != ProductReturnStatus.NORMAL,
                color = retColor
            )
            ProductMonoCell(
                text = if (row.avg5wOmset > 0.0) M245Formatters.compactRp(row.avg5wOmset, false) else "—",
                width = 88.dp
            )
            ProductMonoCell(
                text = if (row.avgLmOmset > 0.0) M245Formatters.compactRp(row.avgLmOmset, false) else "—",
                width = 88.dp
            )
            ProductMonoCell(M245Formatters.pct(row.sharePct), 74.dp)
        }
    }
}

@Composable
private fun ProductMonoCell(
    text: String,
    width: Dp,
    bold: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = JetBrainsMono,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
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
