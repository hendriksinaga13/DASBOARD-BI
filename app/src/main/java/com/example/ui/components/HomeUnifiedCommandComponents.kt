package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AggregateBenchmarkSummary
import com.example.domain.HomeCommandSnapshot
import com.example.domain.M245Formatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Calendar
import java.util.Locale

/**
 * 1 Kartu Ringkasan Eksekutif / Operasional Terpadu di puncak Beranda (putih bersih di atas latar abu-abu terang):
 * - Headline diagnostik 5 detik untuk langsung tahu masalah utama hari ini
 * - 4 metrik inti: Omset/Ach, Target/Gap (atau Karton), OA/Coverage, Rasio Retur
 * - 6 shortcut masalah kritis yang bisa diklik langsung ke modul terkait:
 *   Toko Drop, Blm Beli, Sales Kritis, SKU Turun, Retur >=5%, Insight
 * - Benchmark footer 5W · 13W · LM
 * - 4 tombol aksi 1 ketuk: Share WA, Briefing/Rekap, Target & Program, Export CSV
 */
@Composable
fun HomeUnifiedCommandCard(
    title: String,
    snapshot: HomeCommandSnapshot,
    benchmark: AggregateBenchmarkSummary,
    onJumpOutletDrop: () -> Unit,
    onJumpOutletNotYet: () -> Unit,
    onJumpSalesmanCritical: () -> Unit,
    onJumpProductFalling: () -> Unit,
    onJumpProductHighReturn: () -> Unit,
    onJumpInsights: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onOpenMorningBriefing: () -> Unit,
    onOpenEveningRecap: () -> Unit,
    onOpenTargetSettings: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val isAfternoonOrLater = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= 15

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.85.dp, bi.borderSubtle),
        shadowElevation = 0.75.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_unified_command_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + 5-Second Headline Diagnostic
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = if (snapshot.isHeadlineUrgent) {
                            bi.negativeContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = title,
                                tint = if (snapshot.isHeadlineUrgent) bi.negative else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = snapshot.headlineAlertText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (snapshot.isHeadlineUrgent) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (snapshot.isHeadlineUrgent) bi.negative else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape
                ) {
                    Text(
                        text = "HK ${snapshot.elapsedHk}/${snapshot.workingDaysHk}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // Row 1: 4 Executive Core Metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HomeCoreMetricTile(
                    label = if (snapshot.hasTarget) "Omset · Ach" else "Omset Netto",
                    value = M245Formatters.compactRp(snapshot.omset, withPrefix = false),
                    subLabel = if (snapshot.hasTarget) {
                        M245Formatters.pct(snapshot.achPct)
                    } else {
                        M245Formatters.fmtKtn(snapshot.qtyCarton)
                    },
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                HomeCoreMetricTile(
                    label = if (snapshot.hasTarget) "Gap Target" else "Qty Karton",
                    value = if (snapshot.hasTarget) {
                        val prefix = if (snapshot.gapOmset >= 0.0) "+" else ""
                        "$prefix${M245Formatters.compactRp(snapshot.gapOmset, withPrefix = false)}"
                    } else {
                        "${M245Formatters.fmtDec1(snapshot.qtyCarton)} Ktn"
                    },
                    subLabel = if (snapshot.hasTarget) {
                        "Tgt ${M245Formatters.compactRp(snapshot.targetOmset, withPrefix = false)}"
                    } else {
                        "${snapshot.activeCommercialCount} Aturan"
                    },
                    accent = if (snapshot.hasTarget && snapshot.gapOmset < 0.0) bi.negative else bi.positive,
                    modifier = Modifier.weight(1f)
                )
                HomeCoreMetricTile(
                    label = "OA · Cov",
                    value = M245Formatters.fmtInt(snapshot.oaCount),
                    subLabel = if (snapshot.dmpCount > 0) {
                        M245Formatters.pct(snapshot.coveragePct)
                    } else {
                        "Aktif"
                    },
                    accent = bi.info,
                    modifier = Modifier.weight(1f)
                )
                HomeCoreMetricTile(
                    label = "Retur",
                    value = M245Formatters.pct(snapshot.returnPct),
                    subLabel = "${snapshot.highReturnSkuCount} SKU ≥5%",
                    accent = if (snapshot.returnCritical) bi.negative else bi.purple,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.75f))

            // 6 Clickable Critical Shortcuts (3x2 grid)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Radar Masalah Kritis · Ketuk untuk langsung tangani",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HomeCriticalShortcutTile(
                        icon = Icons.Default.TrendingDown,
                        label = "Toko Drop",
                        count = snapshot.dropOutletCount,
                        accent = bi.negative,
                        container = bi.negativeContainer,
                        testTag = "home_shortcut_outlet_drop",
                        onClick = onJumpOutletDrop,
                        modifier = Modifier.weight(1f)
                    )
                    HomeCriticalShortcutTile(
                        icon = Icons.Default.Storefront,
                        label = "Blm Beli",
                        count = snapshot.notYetOutletCount,
                        accent = bi.warning,
                        container = bi.warningContainer,
                        testTag = "home_shortcut_outlet_notyet",
                        onClick = onJumpOutletNotYet,
                        modifier = Modifier.weight(1f)
                    )
                    HomeCriticalShortcutTile(
                        icon = Icons.Default.ReportProblem,
                        label = "Sales Kritis",
                        count = snapshot.criticalSalesmanCount,
                        accent = bi.negative,
                        container = bi.negativeContainer,
                        testTag = "home_shortcut_salesman_critical",
                        onClick = onJumpSalesmanCritical,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HomeCriticalShortcutTile(
                        icon = Icons.Default.TrendingDown,
                        label = "SKU Turun",
                        count = snapshot.fallingSkuCount,
                        accent = bi.warning,
                        container = bi.warningContainer,
                        testTag = "home_shortcut_sku_falling",
                        onClick = onJumpProductFalling,
                        modifier = Modifier.weight(1f)
                    )
                    HomeCriticalShortcutTile(
                        icon = Icons.Default.WarningAmber,
                        label = "Retur ≥5%",
                        count = snapshot.highReturnSkuCount,
                        accent = bi.purple,
                        container = bi.purpleContainer,
                        testTag = "home_shortcut_sku_return",
                        onClick = onJumpProductHighReturn,
                        modifier = Modifier.weight(1f)
                    )
                    HomeCriticalShortcutTile(
                        icon = Icons.Default.Lightbulb,
                        label = "Insight",
                        count = snapshot.insightAlertCount,
                        accent = MaterialTheme.colorScheme.primary,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        testTag = "home_shortcut_insights",
                        onClick = onJumpInsights,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Compact 5W · 13W · LM Benchmark Strip
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeBenchmarkMiniCell(
                        label = "AVG 5W",
                        value = benchmark.avg5wOmset?.let { M245Formatters.compactRp(it, false) } ?: "—",
                        deltaPct = benchmark.delta5wPct,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(bi.borderSubtle)
                    )
                    HomeBenchmarkMiniCell(
                        label = "AVG 13W",
                        value = benchmark.avg13wOmset?.let { M245Formatters.compactRp(it, false) } ?: "—",
                        deltaPct = benchmark.delta13wPct,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(bi.borderSubtle)
                    )
                    HomeBenchmarkMiniCell(
                        label = "LM",
                        value = benchmark.totalLmOmset?.let { M245Formatters.compactRp(it, false) } ?: "—",
                        deltaPct = benchmark.deltaLmPct,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.75f))

            // 4 Quick 1-Tap Action Buttons (2x2 clean grid, >= 48.dp touch target)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HomeQuickActionButton(
                        icon = Icons.Default.Share,
                        label = "Share WA Ringkasan",
                        tint = bi.positive,
                        container = bi.positiveContainer.copy(alpha = 0.8f),
                        testTag = "home_action_share_wa",
                        onClick = onShareWhatsApp,
                        modifier = Modifier.weight(1f)
                    )
                    HomeQuickActionButton(
                        icon = if (isAfternoonOrLater) Icons.Default.NightsStay else Icons.Default.WbSunny,
                        label = if (isAfternoonOrLater) "Rekap Sore" else "Briefing Pagi",
                        tint = MaterialTheme.colorScheme.primary,
                        container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                        testTag = "home_action_daily_hub",
                        onClick = if (isAfternoonOrLater) onOpenEveningRecap else onOpenMorningBriefing,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HomeQuickActionButton(
                        icon = Icons.Default.TrackChanges,
                        label = "Target & Program",
                        tint = bi.info,
                        container = bi.infoContainer.copy(alpha = 0.75f),
                        testTag = "home_action_target_settings",
                        onClick = onOpenTargetSettings,
                        modifier = Modifier.weight(1f)
                    )
                    HomeQuickActionButton(
                        icon = Icons.Default.Download,
                        label = "Export CSV",
                        tint = MaterialTheme.colorScheme.onSurface,
                        container = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                        testTag = "home_action_export_csv",
                        onClick = onExportCsv,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Kartu bagian detail yang bisa dilipat/dibuka 1 ketuk agar Beranda tetap bersih dan cepat discan.
 */
@Composable
fun CollapsibleHomeSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bi = LocalBiColors.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.85.dp, bi.borderSubtle),
        shadowElevation = 0.5.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onToggle,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("${testTag}_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = title,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!badgeText.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Tutup $title" else "Buka $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))
                    content()
                }
            }
        }
    }
}

@Composable
private fun HomeCoreMetricTile(
    label: String,
    value: String,
    subLabel: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = modifier.heightIn(min = 60.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeCriticalShortcutTile(
    icon: ImageVector,
    label: String,
    count: Int,
    accent: Color,
    container: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasAlert = count > 0
    val tileBg = if (hasAlert) container.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val tileBorder = if (hasAlert) accent.copy(alpha = 0.30f) else LocalBiColors.current.borderSubtle
    val countColor = if (hasAlert) accent else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = tileBg,
        border = BorderStroke(0.8.dp, tileBorder),
        modifier = modifier
            .heightIn(min = 52.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = countColor,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = M245Formatters.fmtInt(count),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = countColor,
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeBenchmarkMiniCell(
    label: String,
    value: String,
    deltaPct: Double?,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (deltaPct != null) {
            val isPos = deltaPct >= 0.0
            val sign = if (isPos) "+" else ""
            Text(
                text = String.format(Locale.US, "%s%.1f%%", sign, deltaPct),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.5.sp
                ),
                color = if (isPos) bi.positive else bi.negative,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HomeQuickActionButton(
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
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(0.75.dp, tint.copy(alpha = 0.22f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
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
