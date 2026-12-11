package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.settings.AchievementBand
import com.example.domain.settings.MustHaveComplianceStatus
import com.example.domain.settings.MustHaveOutletStatus
import com.example.domain.settings.MustHaveRuleEvaluation
import com.example.domain.settings.MustHaveSalesmanBreakdown
import com.example.domain.settings.MustHaveSlotSummary
import com.example.ui.screens.formatMustHaveValue
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale
import kotlin.math.roundToLong

private enum class MustHaveDetailTab(val label: String) {
    SLOTS("Per Slot"),
    SALESMAN("Salesman"),
    OUTLET_GAP("Gap Outlet")
}

@Composable
fun ExecutiveMustHaveCard(
    eval: MustHaveRuleEvaluation,
    onSelectSalesman: (String) -> Unit,
    onSelectOutlet: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val r = eval.rule
    val bandColor = when (eval.overallBand) {
        AchievementBand.ACHIEVED -> bi.positive
        AchievementBand.ON_TRACK -> bi.warning
        AchievementBand.BEHIND -> bi.negative
    }
    val bandContainer = when (eval.overallBand) {
        AchievementBand.ACHIEVED -> bi.positiveContainer
        AchievementBand.ON_TRACK -> bi.warningContainer
        AchievementBand.BEHIND -> bi.negativeContainer
    }
    val bandLabel = when (eval.overallBand) {
        AchievementBand.ACHIEVED -> "TERCAPAI"
        AchievementBand.ON_TRACK -> "ON TRACK"
        AchievementBand.BEHIND -> "PERLU DORONGAN"
    }

    var activeTabName by rememberSaveable(r.id) { mutableStateOf(MustHaveDetailTab.SLOTS.name) }
    val activeTab = remember(activeTabName) {
        MustHaveDetailTab.entries.firstOrNull { it.name == activeTabName } ?: MustHaveDetailTab.SLOTS
    }
    var outletStatusFilterName by rememberSaveable(r.id) {
        mutableStateOf(
            if (eval.nearMissCount > 0) MustHaveComplianceStatus.NEAR_MISS.name
            else MustHaveComplianceStatus.NON_COMPLIANT.name
        )
    }
    val outletStatusFilter = remember(outletStatusFilterName) {
        MustHaveComplianceStatus.entries.firstOrNull { it.name == outletStatusFilterName }
            ?: MustHaveComplianceStatus.NEAR_MISS
    }
    var showAllOutlets by remember(r.id, outletStatusFilterName) { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bi.info.copy(alpha = 0.38f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("exec_must_have_card_${r.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header aturan Must Have
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = bi.infoContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = "Must Have SKU",
                            tint = bi.info,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = r.name.ifBlank { "Must Have SKU" },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${M245Formatters.fmtDateId(r.startDate)} – ${M245Formatters.fmtDateId(r.endDate)}",
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "· HK ${eval.hkRealized}/${eval.targetHk}",
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = bandContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = bandLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = bandColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Hero 3 KPI kepatuhan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MustHaveHeroStat(
                    label = "OUTLET LOLOS",
                    value = "${eval.compliantCount}/${eval.baseOutletCount}",
                    sub = "${String.format(Locale.US, "%.1f%%", eval.compliancePct)} (Tgt ${r.targetCompliancePct.roundToLong()}%)",
                    accent = bandColor,
                    modifier = Modifier.weight(1.1f)
                )
                MustHaveHeroStat(
                    label = "HAMPIR LOLOS",
                    value = "${eval.nearMissCount} toko",
                    sub = "Kurang 1 slot",
                    accent = bi.warning,
                    modifier = Modifier.weight(0.95f)
                )
                MustHaveHeroStat(
                    label = "RATA SLOT",
                    value = "${String.format(Locale.US, "%.1f", eval.avgFulfilledSlots)}/${r.slots.size}",
                    sub = "Syarat min ${r.effectiveRequiredSlots}",
                    accent = bi.info,
                    modifier = Modifier.weight(0.95f)
                )
            }

            LinearProgressIndicator(
                progress = { (eval.compliancePct / 100.0).toFloat().coerceIn(0f, 1f) },
                color = bandColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )

            // Tab rincian: Per Slot | Salesman | Gap Outlet
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    MustHaveDetailTab.entries.forEach { tab ->
                        val isSel = tab == activeTab
                        val tabText = when (tab) {
                            MustHaveDetailTab.SLOTS -> "Slot (${eval.slotSummaries.size})"
                            MustHaveDetailTab.SALESMAN -> "Salesman (${eval.salesmanBreakdowns.size})"
                            MustHaveDetailTab.OUTLET_GAP -> "Gap (${eval.nearMissCount + eval.nonCompliantCount})"
                        }
                        Surface(
                            color = if (isSel) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                            shadowElevation = if (isSel) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { activeTabName = tab.name }
                                .heightIn(min = 42.dp)
                                .testTag("exec_mh_${r.id}_tab_${tab.name.lowercase(Locale.US)}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = tabText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) bi.info else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "exec_mh_tab_content"
            ) { tab ->
                when (tab) {
                    MustHaveDetailTab.SLOTS -> MustHaveSlotListSection(
                        slots = eval.slotSummaries
                    )
                    MustHaveDetailTab.SALESMAN -> MustHaveSalesmanListSection(
                        salesmen = eval.salesmanBreakdowns,
                        totalSlots = r.slots.size,
                        onSelectSalesman = onSelectSalesman
                    )
                    MustHaveDetailTab.OUTLET_GAP -> MustHaveOutletGapSection(
                        ruleId = r.id,
                        outlets = eval.outletStatuses,
                        compliantCount = eval.compliantCount,
                        nearMissCount = eval.nearMissCount,
                        nonCompliantCount = eval.nonCompliantCount,
                        selectedStatus = outletStatusFilter,
                        showAll = showAllOutlets,
                        onSelectStatus = { outletStatusFilterName = it.name },
                        onToggleShowAll = { showAllOutlets = !showAllOutlets },
                        onSelectOutlet = onSelectOutlet
                    )
                }
            }
        }
    }
}

@Composable
private fun MustHaveHeroStat(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        color = bi.tableHeaderBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MustHaveSlotListSection(
    slots: List<MustHaveSlotSummary>
) {
    val bi = LocalBiColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        slots.forEach { item ->
            val pctColor = when {
                item.compliancePct >= 80.0 -> bi.positive
                item.compliancePct >= 50.0 -> bi.warning
                else -> bi.negative
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = item.slot.displayTitle,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.slot.isMergedPcode) {
                            Surface(
                                color = bi.purpleContainer,
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MergeType,
                                        contentDescription = "Merge PCode",
                                        tint = bi.purple,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "${item.slot.products.size}",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = bi.purple
                                    )
                                }
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = "≥${formatMustHaveValue(item.slot.minValue, item.slot.unit)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${item.fulfilledOutlets}/${item.baseOutlets} (${String.format(Locale.US, "%.0f%%", item.compliancePct)})",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = pctColor
                    )
                }
                LinearProgressIndicator(
                    progress = { (item.compliancePct / 100.0).toFloat().coerceIn(0f, 1f) },
                    color = pctColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                )
            }
        }
    }
}

@Composable
private fun MustHaveSalesmanListSection(
    salesmen: List<MustHaveSalesmanBreakdown>,
    totalSlots: Int,
    onSelectSalesman: (String) -> Unit
) {
    val bi = LocalBiColors.current
    if (salesmen.isEmpty()) {
        Text(
            text = "Belum ada data salesman dalam cakupan aturan ini.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        salesmen.take(10).forEach { sm ->
            val pctColor = when {
                sm.compliancePct >= 80.0 -> bi.positive
                sm.compliancePct >= 50.0 -> bi.warning
                else -> bi.negative
            }
            Surface(
                color = bi.tableHeaderBg,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, bi.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { if (sm.salesman != "—") onSelectSalesman(sm.salesman) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = sm.salesman,
                        tint = bi.info,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sm.salesman,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Lolos ${sm.compliantOutlets}/${sm.baseOutlets} · Hampir ${sm.nearMissOutlets} · Rata ${String.format(Locale.US, "%.1f", sm.avgFulfilledSlots)}/$totalSlots",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.0f%%", sm.compliancePct),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = pctColor
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MustHaveOutletGapSection(
    ruleId: String,
    outlets: List<MustHaveOutletStatus>,
    compliantCount: Int,
    nearMissCount: Int,
    nonCompliantCount: Int,
    selectedStatus: MustHaveComplianceStatus,
    showAll: Boolean,
    onSelectStatus: (MustHaveComplianceStatus) -> Unit,
    onToggleShowAll: () -> Unit,
    onSelectOutlet: (String) -> Unit
) {
    val bi = LocalBiColors.current
    val filtered = remember(outlets, selectedStatus) {
        outlets.filter { it.status == selectedStatus }
    }
    val visible = if (showAll) filtered else filtered.take(8)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple(MustHaveComplianceStatus.NEAR_MISS, nearMissCount, bi.warning to bi.warningContainer),
                Triple(MustHaveComplianceStatus.NON_COMPLIANT, nonCompliantCount, bi.negative to bi.negativeContainer),
                Triple(MustHaveComplianceStatus.COMPLIANT, compliantCount, bi.positive to bi.positiveContainer)
            ).forEach { (status, count, colors) ->
                FilterChip(
                    selected = selectedStatus == status,
                    onClick = { onSelectStatus(status) },
                    label = { Text("${status.label} ($count)", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.second,
                        selectedLabelColor = colors.first
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("exec_mh_${ruleId}_status_${status.name.lowercase(Locale.US)}")
                )
            }
        }

        if (visible.isEmpty()) {
            Text(
                text = "Tidak ada outlet pada kategori ${selectedStatus.label}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            visible.forEach { o ->
                val statusColor = when (o.status) {
                    MustHaveComplianceStatus.COMPLIANT -> bi.positive
                    MustHaveComplianceStatus.NEAR_MISS -> bi.warning
                    MustHaveComplianceStatus.NON_COMPLIANT -> bi.negative
                }
                Surface(
                    color = bi.tableHeaderBg,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, bi.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelectOutlet(o.outletName) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = o.outletName,
                                tint = statusColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = o.outletName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${o.salesman} · ${o.outletType}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = statusColor.copy(alpha = 0.14f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${o.fulfilledCount}/${o.requiredCount} slot",
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (o.missingSlotLabels.isNotEmpty() && o.status != MustHaveComplianceStatus.COMPLIANT) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Kurang:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = bi.negative,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                o.missingSlotLabels.take(4).forEach { missing ->
                                    Surface(
                                        color = bi.negativeContainer.copy(alpha = 0.75f),
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        Text(
                                            text = missing,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = bi.negative,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (o.missingSlotLabels.size > 4) {
                                    Text(
                                        text = "+${o.missingSlotLabels.size - 4} lagi",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = bi.negative,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filtered.size > 8) {
                TextButton(
                    onClick = onToggleShowAll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(if (showAll) "Ringkas Daftar" else "Lihat Semua (${filtered.size} outlet)")
                }
            }
        }
    }
}
