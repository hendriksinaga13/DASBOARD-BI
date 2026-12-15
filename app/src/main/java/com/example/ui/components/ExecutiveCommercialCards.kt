package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.RocketLaunch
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ExecutiveFilterType
import com.example.domain.M245Formatters
import com.example.domain.settings.AchievementBand
import com.example.domain.settings.DynamicKpiAccent
import com.example.domain.settings.DynamicKpiEvaluation
import com.example.domain.settings.DynamicKpiRuleEngine
import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.domain.settings.FocusProductEvaluation
import com.example.domain.settings.IncentiveRuleEvaluation
import com.example.domain.settings.NplRuleEvaluation
import com.example.domain.settings.ProgramBasisUnit
import com.example.domain.settings.PromoProgramEvaluation
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import kotlin.math.roundToInt

@Composable
fun ExecutiveCategoryFilterBar(
    selected: ExecutiveFilterType,
    summary: ExecutiveDashboardSummary,
    onSelect: (ExecutiveFilterType) -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("executive_category_filter_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ExecutiveFilterType.entries.forEach { type ->
            val count = when (type) {
                ExecutiveFilterType.ALL -> summary.totalCommercialActiveCount
                ExecutiveFilterType.TARGET -> summary.totalActiveRules
                ExecutiveFilterType.INSENTIF -> summary.activeIncentiveEvals.size
                ExecutiveFilterType.NPL -> summary.activeNplEvals.size
                ExecutiveFilterType.MUST_HAVE -> summary.activeMustHaveEvals.size
                ExecutiveFilterType.FOKUS -> summary.activeFocusEvals.size
                ExecutiveFilterType.PROGRAM -> summary.activeProgramEvals.size
                ExecutiveFilterType.DYNAMIC_KPI -> summary.activeDynamicKpiEvals.size
            }
            val accent = when (type) {
                ExecutiveFilterType.ALL, ExecutiveFilterType.TARGET -> MaterialTheme.colorScheme.primary
                ExecutiveFilterType.INSENTIF -> bi.positive
                ExecutiveFilterType.NPL -> bi.purple
                ExecutiveFilterType.MUST_HAVE -> bi.info
                ExecutiveFilterType.FOKUS -> bi.warning
                ExecutiveFilterType.PROGRAM -> bi.info
                ExecutiveFilterType.DYNAMIC_KPI -> bi.purple
            }
            val container = when (type) {
                ExecutiveFilterType.ALL, ExecutiveFilterType.TARGET -> MaterialTheme.colorScheme.primaryContainer
                ExecutiveFilterType.INSENTIF -> bi.positiveContainer
                ExecutiveFilterType.NPL -> bi.purpleContainer
                ExecutiveFilterType.MUST_HAVE -> bi.infoContainer
                ExecutiveFilterType.FOKUS -> bi.warningContainer
                ExecutiveFilterType.PROGRAM -> bi.infoContainer
                ExecutiveFilterType.DYNAMIC_KPI -> bi.purpleContainer
            }
            FilterChip(
                selected = selected == type,
                onClick = { onSelect(type) },
                label = {
                    Text(
                        text = if (count > 0) "${type.label} ($count)" else type.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected == type) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = container,
                    selectedLabelColor = accent
                ),
                modifier = Modifier.testTag("exec_filter_chip_${type.name.lowercase()}")
            )
        }
    }
}

@Composable
fun ExecutiveIncentiveCard(
    eval: IncentiveRuleEvaluation,
    onSelectSalesman: (String) -> Unit
) {
    val bi = LocalBiColors.current
    val r = eval.rule
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bi.positive.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exec_incentive_card_${r.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Default.Payments, contentDescription = null, tint = bi.positive, modifier = Modifier.size(16.dp))
                        Text(
                            text = r.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DateHkSubtitle(r.startDate, r.endDate, eval.hkRealized, eval.targetHk)
                }
                Surface(color = bi.positiveContainer, shape = CircleShape) {
                    Text(
                        text = M245Formatters.compactRp(eval.totalPayoutRp),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = bi.positive,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactSummaryTile(
                    label = "TIER OMSET",
                    value = M245Formatters.compactRp(eval.totalTierPayoutRp, false),
                    modifier = Modifier.weight(1f)
                )
                CompactSummaryTile(
                    label = "BONUS KPI",
                    value = M245Formatters.compactRp(eval.totalKpiPayoutRp, false),
                    modifier = Modifier.weight(1f)
                )
                CompactSummaryTile(
                    label = "LOLOS",
                    value = "${eval.qualifiedSalesmenCount}/${eval.totalSalesmenCount}",
                    modifier = Modifier.weight(0.85f)
                )
            }

            if (eval.salesmanPayouts.isNotEmpty()) {
                HorizontalDivider(color = bi.borderSubtle)
                eval.salesmanPayouts.take(6).forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectSalesman(p.salesman) }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = p.salesman,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("Capai ${M245Formatters.pct(p.omsetPct)}")
                                    if (p.matchedTierLabel != null) append(" · ${p.matchedTierLabel}")
                                    val kpiHit = p.kpiEvals.count { it.qualified }
                                    if (p.kpiEvals.isNotEmpty()) append(" · KPI $kpiHit/${p.kpiEvals.size}")
                                },
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (p.totalIncentiveRp > 0.0) M245Formatters.compactRp(p.totalIncentiveRp) else "—",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (p.totalIncentiveRp > 0.0) bi.positive else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExecutiveNplCard(
    eval: NplRuleEvaluation,
    onSelectSalesman: (String) -> Unit
) {
    val bi = LocalBiColors.current
    val r = eval.rule
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bi.purple.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exec_npl_card_${r.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = bi.purple, modifier = Modifier.size(16.dp))
                        Text(
                            text = r.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DateHkSubtitle(r.startDate, r.endDate, eval.hkRealized, eval.targetHk)
                }
                BandPill(pct = eval.overallPct, band = eval.overallBand)
            }

            MetricProgressRow(
                label = "Distribusi Toko (OA)",
                actualText = "${eval.actualOa} toko (Cov ${M245Formatters.pct(eval.coverageDmpPct)})",
                targetText = if (r.targetOa > 0) "Tgt ${r.targetOa}" else "DMP ${eval.dmpCount}",
                pct = if (r.targetOa > 0) eval.oaAchievement.pct else eval.coverageDmpPct,
                barColor = bi.purple
            )
            MetricProgressRow(
                label = "Repeat Order (≥2x)",
                actualText = "${eval.actualRepeatOrder} toko (${M245Formatters.pct(eval.repeatRatePct)} dr OA)",
                targetText = if (r.targetRepeatOrder > 0) "Tgt ${r.targetRepeatOrder}" else "—",
                pct = if (r.targetRepeatOrder > 0) eval.repeatAchievement.pct else eval.repeatRatePct,
                barColor = MaterialTheme.colorScheme.primary
            )
            MetricProgressRow(
                label = "Volume Karton NPL",
                actualText = "${M245Formatters.fmtKtn(eval.actualCarton)} (${M245Formatters.compactRp(eval.actualOmset, false)})",
                targetText = if (r.targetCarton > 0.0) "Tgt ${M245Formatters.fmtDec1(r.targetCarton)}" else "—",
                pct = eval.cartonAchievement.pct,
                barColor = bi.positive
            )

            Surface(
                color = bi.purpleContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sisa DMP belum beli: ${M245Formatters.fmtInt(eval.remainingDmpOutlets)} toko",
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = bi.purple
                    )
                    if (eval.salesmanBreakdowns.isNotEmpty()) {
                        val topSm = eval.salesmanBreakdowns.first()
                        Text(
                            text = "Top: ${topSm.salesman} (${topSm.actualOa} OA)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { onSelectSalesman(topSm.salesman) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExecutiveFocusProductCard(eval: FocusProductEvaluation) {
    val bi = LocalBiColors.current
    val r = eval.rule
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bi.warning.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exec_focus_card_${r.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = null, tint = bi.warning, modifier = Modifier.size(16.dp))
                        Text(
                            text = r.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DateHkSubtitle(r.startDate, r.endDate, eval.hkRealized, eval.targetHk)
                }
                BandPill(pct = eval.overallPct, band = eval.overallBand)
            }

            if (r.targetOmset > 0.0 || eval.omsetAchievement.actual > 0.0) {
                MetricProgressRow(
                    label = "Omset Fokus",
                    actualText = M245Formatters.compactRp(eval.omsetAchievement.actual),
                    targetText = if (r.targetOmset > 0.0) "Tgt ${M245Formatters.compactRp(r.targetOmset)}" else "—",
                    pct = eval.omsetAchievement.pct,
                    barColor = bi.warning
                )
            }
            if (r.targetCarton > 0.0 || eval.cartonAchievement.actual > 0.0) {
                MetricProgressRow(
                    label = "Volume Karton",
                    actualText = M245Formatters.fmtKtn(eval.cartonAchievement.actual),
                    targetText = if (r.targetCarton > 0.0) "Tgt ${M245Formatters.fmtKtn(r.targetCarton)}" else "—",
                    pct = eval.cartonAchievement.pct,
                    barColor = MaterialTheme.colorScheme.primary
                )
            }
            if (r.targetOa > 0 || eval.oaAchievement.actual > 0.0) {
                MetricProgressRow(
                    label = "Cakupan OA",
                    actualText = "${eval.oaAchievement.actual.toInt()} toko",
                    targetText = if (r.targetOa > 0) "Tgt ${r.targetOa} toko" else "—",
                    pct = eval.oaAchievement.pct,
                    barColor = bi.positive
                )
            }

            Surface(
                color = bi.warningContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Kontribusi Omset: ${M245Formatters.pct(eval.contributionSharePct)}",
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = bi.warning
                    )
                    Text(
                        text = if (r.targetOmset > 0.0 && eval.omsetAchievement.sisaTarget > 0.0) {
                            "Perlu ${M245Formatters.compactRp(eval.omsetAchievement.estPerDay, false)}/HK"
                        } else {
                            "${M245Formatters.fmtInt(eval.matchedLines)} baris LBP"
                        },
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExecutiveProgramCard(
    eval: PromoProgramEvaluation,
    onSelectOutlet: (String) -> Unit
) {
    val bi = LocalBiColors.current
    val r = eval.rule
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bi.info.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exec_program_card_${r.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Default.Campaign, contentDescription = null, tint = bi.info, modifier = Modifier.size(16.dp))
                        Text(
                            text = r.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DateHkSubtitle(r.startDate, r.endDate, eval.hkRealized, eval.targetHk)
                }
                Surface(color = bi.infoContainer, shape = CircleShape) {
                    Text(
                        text = "${eval.qualifiedOutletsCount} LOLOS",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = bi.info,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactSummaryTile(
                    label = "EST. KLAIM",
                    value = M245Formatters.compactRp(eval.totalEstimatedClaimRp, false),
                    modifier = Modifier.weight(1.1f)
                )
                CompactSummaryTile(
                    label = "OMSET PRG",
                    value = M245Formatters.compactRp(eval.totalProgramOmset, false),
                    modifier = Modifier.weight(1f)
                )
                CompactSummaryTile(
                    label = "HAMPIR LOLOS",
                    value = "${eval.nearMissOutletsCount} toko",
                    modifier = Modifier.weight(0.9f)
                )
            }

            if (eval.tierCounts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    eval.tierCounts.forEach { tc ->
                        Surface(
                            color = bi.infoContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text(
                                text = "${tc.tier.label}: ${tc.outletCount} toko (${tc.tier.rewardDisplayText()})",
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = bi.info,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (eval.nearMissOutlets.isNotEmpty()) {
                HorizontalDivider(color = bi.borderSubtle)
                Text(
                    text = "Outlet Hampir Lolos Strata Berikutnya (≥75%)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = bi.warning
                )
                eval.nearMissOutlets.take(4).forEach { o ->
                    val gapTxt = if (r.basisUnit == ProgramBasisUnit.OMSET_RP) {
                        "Kurang ${M245Formatters.compactRp(o.gapToNextTier, false)}"
                    } else {
                        "Kurang ${M245Formatters.fmtDec1(o.gapToNextTier)} Ctn"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectOutlet(o.outletName) }
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = null,
                            tint = bi.warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = o.outletName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${o.salesman} · Menuju ${o.nextTierLabel ?: "Strata"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = M245Formatters.pct(o.progressToNextPct),
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = bi.warning
                            )
                            Text(
                                text = gapTxt,
                                fontFamily = JetBrainsMono,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateHkSubtitle(startDate: String, endDate: String, hkRealized: Int, targetHk: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            imageVector = Icons.Default.CalendarMonth,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = "${M245Formatters.fmtDateId(startDate)} – ${M245Formatters.fmtDateId(endDate)} · HK $hkRealized/$targetHk",
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactSummaryTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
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
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MetricProgressRow(
    label: String,
    actualText: String,
    targetText: String,
    pct: Double,
    barColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                text = "$actualText / $targetText",
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        LinearProgressIndicator(
            progress = { (pct / 100.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun BandPill(pct: Double, band: AchievementBand) {
    val bi = LocalBiColors.current
    val fg = when (band) {
        AchievementBand.ACHIEVED -> bi.positive
        AchievementBand.ON_TRACK -> bi.warning
        AchievementBand.BEHIND -> bi.negative
    }
    val bg = when (band) {
        AchievementBand.ACHIEVED -> bi.positiveContainer
        AchievementBand.ON_TRACK -> bi.warningContainer
        AchievementBand.BEHIND -> bi.negativeContainer
    }
    Surface(color = bg, shape = CircleShape) {
        Text(
            text = M245Formatters.pct(pct),
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ExecutiveDynamicKpiCard(
    eval: DynamicKpiEvaluation,
    onOpenTargetSettings: () -> Unit = {}
) {
    val bi = LocalBiColors.current
    val r = eval.rule
    val accent = when (r.accentToken) {
        DynamicKpiAccent.PRIMARY -> MaterialTheme.colorScheme.primary
        DynamicKpiAccent.POSITIVE -> bi.positive
        DynamicKpiAccent.WARNING -> bi.warning
        DynamicKpiAccent.PURPLE -> bi.purple
        DynamicKpiAccent.CYAN -> bi.info
        DynamicKpiAccent.NEGATIVE -> bi.negative
    }
    val container = when (r.accentToken) {
        DynamicKpiAccent.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
        DynamicKpiAccent.POSITIVE -> bi.positiveContainer
        DynamicKpiAccent.WARNING -> bi.warningContainer
        DynamicKpiAccent.PURPLE -> bi.purpleContainer
        DynamicKpiAccent.CYAN -> bi.infoContainer
        DynamicKpiAccent.NEGATIVE -> bi.negativeContainer
    }
    val actualText = DynamicKpiRuleEngine.formatMetricValue(r.primaryMetric, eval.actualValue)
    val targetText = if (eval.targetValue > 0.0) {
        "Tgt ${DynamicKpiRuleEngine.formatMetricValue(r.primaryMetric, eval.targetValue)}"
    } else {
        "Belum ada target"
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exec_dynamic_kpi_card_${r.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(color = container, shape = RoundedCornerShape(6.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = r.cleanBadge,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = accent
                                )
                            }
                        }
                        Text(
                            text = r.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    DateHkSubtitle(r.startDate, r.endDate, eval.hkRealized, eval.targetHk)
                }
                Spacer(modifier = Modifier.width(8.dp))
                BandPill(pct = eval.overallPct, band = eval.overallBand)
            }

            MetricProgressRow(
                label = r.primaryMetric.label,
                actualText = actualText,
                targetText = targetText,
                pct = eval.overallPct,
                barColor = accent
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactSummaryTile(
                    label = "TOKO LULUS",
                    value = "${eval.qualifiedOutletsCount}/${eval.baseOutletCount}",
                    modifier = Modifier.weight(1f)
                )
                CompactSummaryTile(
                    label = "BELUM LULUS",
                    value = "${eval.unqualifiedOutletsCount} toko",
                    modifier = Modifier.weight(1f)
                )
                CompactSummaryTile(
                    label = "BOBOT KPI",
                    value = if (r.weightPct > 0.0) "${r.weightPct.roundToInt()}%" else "—",
                    modifier = Modifier.weight(0.8f)
                )
            }

            Surface(
                color = container.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Syarat: ${r.outletQualifyRule.formatCondition()}",
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!eval.isTargetFromSetting && r.showInTargetSetting) {
                        TextButton(
                            onClick = onOpenTargetSettings,
                            modifier = Modifier.heightIn(min = 32.dp)
                        ) {
                            Text(
                                text = "Atur Target",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                    } else if (eval.isTargetFromSetting) {
                        Text(
                            text = "${eval.linkedSalesmenCount} salesman",
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

