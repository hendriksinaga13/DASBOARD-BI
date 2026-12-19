package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.domain.AggregateBenchmarkSummary
import com.example.domain.FilterDimension
import com.example.domain.FilterScope
import com.example.domain.FilterState
import com.example.domain.FilterStateCodec
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

/**
 * Strip Filter Khusus per layar (komposisi AND di atas Filter Global).
 * Menampilkan nilai terpilih, hapus satuan (×), dan aksi Salin ke Global.
 */
@Composable
fun ScreenLocalFilterStrip(
    scope: FilterScope,
    globalFilter: FilterState,
    localFilter: LocalFilterState,
    onOpenDimension: (FilterDimension) -> Unit,
    onResetLocal: () -> Unit,
    onRemoveLocalDimension: (FilterDimension) -> Unit = {},
    onPromoteToGlobal: () -> Unit = {},
    onOpenGlobalFilter: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val globalCount = globalFilter.activeFilterCount
    val localCount = localFilter.activeCount

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = 1.dp,
            color = if (localCount > 0) bi.purple.copy(alpha = 0.45f) else bi.borderSubtle
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("local_filter_strip_${scope.key}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterAlt,
                        contentDescription = null,
                        tint = if (localCount > 0) bi.purple else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Filter Khusus · ${scope.label}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (localCount > 0) bi.purple else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (localCount > 0) {
                        Surface(
                            color = bi.purpleContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "$localCount aktif",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = bi.purple,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (globalCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenGlobalFilter)
                                .testTag("local_strip_global_badge_${scope.key}")
                        ) {
                            Text(
                                text = "+$globalCount Global",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (localCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onPromoteToGlobal)
                                .testTag("local_filter_promote_${scope.key}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 30.dp)
                                    .padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NorthEast,
                                    contentDescription = "Salin ke Filter Global",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Global",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Surface(
                            color = bi.negativeContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onResetLocal)
                                .testTag("local_filter_reset_${scope.key}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 30.dp)
                                    .padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = "Reset filter khusus ${scope.label}",
                                    tint = bi.negative,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = bi.negative
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                scope.quickDimensions.forEach { dim ->
                    val selectedSet = localFilter.selections[dim].orEmpty()
                    val isSelected = selectedSet.isNotEmpty()
                    val chipText = if (isSelected) {
                        "${dim.label}: ${FilterStateCodec.summarizeSelection(selectedSet, 12)}"
                    } else {
                        dim.label
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { onOpenDimension(dim) },
                        label = {
                            Text(
                                text = chipText,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = if (isSelected) {
                            {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .clickable { onRemoveLocalDimension(dim) }
                                        .testTag("local_filter_remove_${scope.key}_${dim.key}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Hapus filter ${dim.label}",
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = bi.purpleContainer,
                            selectedLabelColor = bi.purple,
                            selectedTrailingIconColor = bi.purple
                        ),
                        modifier = Modifier.testTag("local_filter_chip_${scope.key}_${dim.key}")
                    )
                }
            }
        }
    }
}

/**
 * Kartu ringkasan Mesin Agregat Tunggal 5W, 13W, LM & MTD berbasis Periode (Jan–Des) & Week LBP.
 */
@Composable
fun AggregateBenchmarkCard(
    title: String,
    benchmark: AggregateBenchmarkSummary,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    if (benchmark.currentOmset <= 0.0 &&
        benchmark.avg5wOmset == null &&
        benchmark.avg13wOmset == null &&
        benchmark.avgLmWeeklyOmset == null &&
        benchmark.activePeriodLabel == "—"
    ) {
        return
    }

    val lmLabel = benchmark.prevPeriode?.let {
        "LM (${M245Formatters.formatPeriodNumberLabel(it)})"
    } ?: "LM"

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("aggregate_benchmark_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Timeline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val mtdLabel = if (benchmark.isDateRangeMode) "Rentang" else "MTD"
                        Text(
                            text = "$mtdLabel: ${M245Formatters.compactRp(benchmark.currentOmset)} · ${M245Formatters.compactRp(benchmark.currentWeeklyOmset)}/mgg (${benchmark.currentWeeks} mgg)",
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (benchmark.scopeFilterSummary.isNotBlank()) {
                            Text(
                                text = "Filter: ${benchmark.scopeFilterSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = if (benchmark.isDateRangeMode) bi.warningContainer else MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = benchmark.anchorLabel,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (benchmark.isDateRangeMode) bi.warning else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AggregateMetricTile(
                    label = if (benchmark.availableW5Count in 1..4) "AVG 5W (${benchmark.availableW5Count}/5)" else "AVG 5W",
                    value = benchmark.avg5wOmset?.let { M245Formatters.compactRp(it, false) } ?: "—",
                    subLabel = if (benchmark.w5RangeLabel.isNotBlank()) benchmark.w5RangeLabel else "/mgg",
                    deltaPct = benchmark.delta5wPct,
                    modifier = Modifier.weight(1f)
                )
                AggregateMetricTile(
                    label = if (benchmark.availableW13Count in 1..12) "AVG 13W (${benchmark.availableW13Count}/13)" else "AVG 13W",
                    value = benchmark.avg13wOmset?.let { M245Formatters.compactRp(it, false) } ?: "—",
                    subLabel = if (benchmark.w13RangeLabel.isNotBlank()) benchmark.w13RangeLabel else "/mgg",
                    deltaPct = benchmark.delta13wPct,
                    modifier = Modifier.weight(1f)
                )
                AggregateMetricTile(
                    label = lmLabel,
                    value = benchmark.avgLmWeeklyOmset?.let { M245Formatters.compactRp(it, false) } ?: "—",
                    subLabel = if (benchmark.lmWeeks > 0) "/mgg (${benchmark.lmWeeks}w)" else "/mgg",
                    deltaPct = benchmark.deltaLmPct,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AggregateMetricTile(
    label: String,
    value: String,
    subLabel: String,
    deltaPct: Double?,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(9.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = subLabel,
                    fontFamily = JetBrainsMono,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (deltaPct != null) {
                    DeltaPill(deltaPct = deltaPct)
                }
            }
        }
    }
}
