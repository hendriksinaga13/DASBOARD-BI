package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveShoppingCart
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AggregateBenchmarkSummary
import com.example.domain.KpiSummary
import com.example.domain.M245Formatters
import com.example.domain.ParetoClass
import com.example.domain.ProductContributionRow
import com.example.domain.ProductPortfolioKpi
import com.example.domain.ProductPushEngine
import com.example.domain.ProductQuickFilter
import com.example.domain.ProductReturnStatus
import com.example.domain.ProductTab
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale

/**
 * 1 Kartu Indikator Produk & SKU Terpadu (putih bersih di atas latar abu-abu terang):
 * Menyatukan 4 metrik inti (SKU Aktif, Omset Netto, Penetrasi DMP/OA, Rasio Retur),
 * 6 indikator klik (Turun, Retur >=5%, Belum Terjual, Program, Pareto A, Naik),
 * serta footer Benchmark 5W · 13W · LM.
 */
@Composable
fun ProductUnifiedIndicatorCard(
    kpi: KpiSummary,
    portfolio: ProductPortfolioKpi,
    benchmark: AggregateBenchmarkSummary,
    totalSkuCount: Int,
    zeroSalesCount: Int,
    activeTab: ProductTab,
    activeFilter: ProductQuickFilter,
    onSelectScopeAndFilter: (ProductTab, ProductQuickFilter) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val hasActiveFilter = activeTab != ProductTab.SKU || activeFilter != ProductQuickFilter.ALL
    val basisLabel = if (portfolio.usesDmpBasis) "DMP" else "OA"
    val basisCount = if (portfolio.usesDmpBasis) portfolio.dmpBaseCount else portfolio.activeOaBaseCount

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.85.dp, bi.borderSubtle),
        shadowElevation = 0.75.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("product_unified_indicator_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = "Indikator Produk dan SKU",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Indikator Produk & SKU",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ketuk indikator untuk saring SKU · Pareto A ${portfolio.paretoACount} SKU (${M245Formatters.pct(portfolio.paretoASharePct)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (hasActiveFilter) {
                    Surface(
                        onClick = onReset,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("product_indicator_reset_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset filter indikator produk",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Row 1: 4 Core Portfolio Metrics (SKU Aktif, Omset, Penetrasi, Retur)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProductScopeTile(
                    label = "SKU Aktif",
                    value = M245Formatters.fmtInt(totalSkuCount),
                    subLabel = if (portfolio.masterSkuCount > 0) "Mst ${portfolio.masterSkuCount}" else "Semua",
                    accent = bi.info,
                    selected = activeTab == ProductTab.SKU && activeFilter == ProductQuickFilter.ALL,
                    testTag = "product_indicator_all",
                    onClick = { onSelectScopeAndFilter(ProductTab.SKU, ProductQuickFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
                ProductScopeTile(
                    label = "Omset Netto",
                    value = M245Formatters.compactRp(kpi.omset, withPrefix = false),
                    subLabel = M245Formatters.fmtKtn(kpi.qtyCarton),
                    accent = MaterialTheme.colorScheme.primary,
                    selected = false,
                    testTag = "product_indicator_omset",
                    onClick = { onSelectScopeAndFilter(ProductTab.SKU, ProductQuickFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
                ProductScopeTile(
                    label = "Penetrasi",
                    value = M245Formatters.pct(portfolio.avgPenetrationPct),
                    subLabel = "$basisLabel ${M245Formatters.fmtInt(basisCount)}",
                    accent = bi.positive,
                    selected = false,
                    testTag = "product_indicator_penetrasi",
                    onClick = { onSelectScopeAndFilter(ProductTab.SKU, ProductQuickFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
                ProductScopeTile(
                    label = "Retur",
                    value = M245Formatters.pct(portfolio.returnPct),
                    subLabel = "${portfolio.highReturnSkuCount} Kritis",
                    accent = when (portfolio.returnStatus) {
                        ProductReturnStatus.KRITIS -> bi.negative
                        ProductReturnStatus.WASPADA -> bi.warning
                        ProductReturnStatus.NORMAL -> bi.purple
                    },
                    selected = false,
                    testTag = "product_indicator_retur_kpi",
                    onClick = { onSelectScopeAndFilter(ProductTab.SKU, ProductQuickFilter.RETUR_TINGGI) },
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.75f))

            // Row 2 & 3: 6 Clickable Product Status Indicators (3x2 grid)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProductStatusTile(
                        icon = Icons.Default.TrendingDown,
                        label = "Turun",
                        count = portfolio.fallingSkuCount,
                        accent = bi.negative,
                        container = bi.negativeContainer,
                        selected = activeTab == ProductTab.SKU && activeFilter == ProductQuickFilter.TURUN,
                        testTag = "product_indicator_turun",
                        onClick = {
                            val next = if (activeTab == ProductTab.SKU && activeFilter == ProductQuickFilter.TURUN) {
                                ProductQuickFilter.ALL
                            } else {
                                ProductQuickFilter.TURUN
                            }
                            onSelectScopeAndFilter(ProductTab.SKU, next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ProductStatusTile(
                        icon = Icons.Default.WarningAmber,
                        label = "Retur ≥5%",
                        count = portfolio.highReturnSkuCount,
                        accent = bi.warning,
                        container = bi.warningContainer,
                        selected = activeTab == ProductTab.SKU && activeFilter == ProductQuickFilter.RETUR_TINGGI,
                        testTag = "product_indicator_retur",
                        onClick = {
                            val next = if (activeTab == ProductTab.SKU && activeFilter == ProductQuickFilter.RETUR_TINGGI) {
                                ProductQuickFilter.ALL
                            } else {
                                ProductQuickFilter.RETUR_TINGGI
                            }
                            onSelectScopeAndFilter(ProductTab.SKU, next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ProductStatusTile(
                        icon = Icons.Default.RemoveShoppingCart,
                        label = "Blm Terjual",
                        count = zeroSalesCount,
                        accent = bi.purple,
                        container = bi.purpleContainer,
                        selected = activeTab == ProductTab.BELUM_TERJUAL,
                        testTag = "product_indicator_zero_sales",
                        onClick = {
                            if (activeTab == ProductTab.BELUM_TERJUAL) {
                                onSelectScopeAndFilter(ProductTab.SKU, ProductQuickFilter.ALL)
                            } else {
                                onSelectScopeAndFilter(ProductTab.BELUM_TERJUAL, ProductQuickFilter.ALL)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProductStatusTile(
                        icon = Icons.Default.LocalOffer,
                        label = "Program",
                        count = portfolio.programSkuCount,
                        accent = bi.info,
                        container = bi.infoContainer,
                        selected = activeTab == ProductTab.SKU && activeFilter == ProductQuickFilter.PROGRAM,
                        testTag = "product_indicator_program",
                        onClick = {
                            val next = if (activeTab == ProductTab.SKU && activeFilter == ProductQuickFilter.PROGRAM) {
                                ProductQuickFilter.ALL
                            } else {
                                ProductQuickFilter.PROGRAM
                            }
                            onSelectScopeAndFilter(ProductTab.SKU, next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ProductStatusTile(
                        icon = Icons.Default.Star,
                        label = "Pareto A",
                        count = portfolio.paretoACount,
                        accent = MaterialTheme.colorScheme.primary,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        selected = activeTab == ProductTab.SKU && activeFilter == ProductQuickFilter.PARETO_A,
                        testTag = "product_indicator_pareto_a",
                        onClick = {
                            val next = if (activeTab == ProductTab.SKU && activeFilter == ProductQuickFilter.PARETO_A) {
                                ProductQuickFilter.ALL
                            } else {
                                ProductQuickFilter.PARETO_A
                            }
                            onSelectScopeAndFilter(ProductTab.SKU, next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ProductStatusTile(
                        icon = Icons.Default.TrendingUp,
                        label = "Naik",
                        count = portfolio.risingSkuCount,
                        accent = bi.positive,
                        container = bi.positiveContainer,
                        selected = activeTab == ProductTab.SKU && activeFilter == ProductQuickFilter.NAIK,
                        testTag = "product_indicator_naik",
                        onClick = {
                            val next = if (activeTab == ProductTab.SKU && activeFilter == ProductQuickFilter.NAIK) {
                                ProductQuickFilter.ALL
                            } else {
                                ProductQuickFilter.NAIK
                            }
                            onSelectScopeAndFilter(ProductTab.SKU, next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Footer: Compact 5W · 13W · LM Benchmark Strip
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
                    ProductBenchmarkMiniCell(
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
                    ProductBenchmarkMiniCell(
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
                    ProductBenchmarkMiniCell(
                        label = "LM",
                        value = benchmark.totalLmOmset?.let { M245Formatters.compactRp(it, false) } ?: "—",
                        deltaPct = benchmark.deltaLmPct,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductScopeTile(
    label: String,
    value: String,
    subLabel: String,
    accent: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.75.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else bi.borderSubtle
        ),
        modifier = modifier
            .heightIn(min = 60.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant,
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
                color = if (selected) MaterialTheme.colorScheme.onPrimary else accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProductStatusTile(
    icon: ImageVector,
    label: String,
    count: Int,
    accent: Color,
    container: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent else container.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.75.dp,
            color = if (selected) accent else accent.copy(alpha = 0.25f)
        ),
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
                tint = if (selected) Color.White else accent,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = M245Formatters.fmtInt(count),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (selected) Color.White else accent,
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (selected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProductBenchmarkMiniCell(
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
fun ProductSkuListHeaderBar(
    totalCount: Int,
    activeFilterLabel: String,
    isSelectionMode: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$activeFilterLabel · ${M245Formatters.fmtInt(totalCount)} SKU",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (isSelectionMode) "Ketuk untuk pilih SKU" else "Tekan lama untuk pilih banyak",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
    }
}

/**
 * Dialog Catat Dorongan SKU cepat langsung ke Aktivitas Harian.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickSkuPushDialog(
    row: ProductContributionRow,
    onDismiss: () -> Unit,
    onSave: (focusPoint: String, note: String, isDone: Boolean) -> Unit
) {
    var selectedFocus by remember(row.product) {
        mutableStateOf(
            when {
                row.returnStatus == ProductReturnStatus.KRITIS -> ProductPushEngine.PUSH_FOCUS_PRESETS[3]
                row.trendStatus == com.example.domain.ProductTrendStatus.TURUN -> ProductPushEngine.PUSH_FOCUS_PRESETS[1]
                row.programTags.isNotEmpty() -> ProductPushEngine.PUSH_FOCUS_PRESETS[2]
                else -> ProductPushEngine.PUSH_FOCUS_PRESETS[0]
            }
        )
    }
    var noteText by remember(row.product) { mutableStateOf("") }
    var isDone by remember(row.product) { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.EditNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Catat Dorongan SKU",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = row.product,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Fokus Arahan ke Tim Sales",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProductPushEngine.PUSH_FOCUS_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = selectedFocus == preset,
                            onClick = { selectedFocus = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Catatan instruksi (opsional)") },
                    placeholder = { Text("Misal: Wajib tawarkan minimal 2 ktn ke toko pareto...") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_sku_push_note_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isDone) "Status: Sudah Disampaikan" else "Status: Tindak Lanjut",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = isDone,
                        onCheckedChange = { isDone = it },
                        modifier = Modifier.testTag("quick_sku_push_done_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedFocus, noteText, isDone) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_sku_push_save_btn")
            ) {
                Text("Simpan ke Aktivitas")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}

/**
 * Halaman Ringkasan Khusus SKU Terpilih (dari Menu Titik Tiga Multi-Select Produk).
 */
@Composable
fun SelectedSkusSummaryPage(
    selectedRows: List<ProductContributionRow>,
    onBack: () -> Unit,
    onRemoveFromSelection: (String) -> Unit,
    onOpenSkuProfile: (ProductContributionRow) -> Unit,
    onShareWhatsApp: (List<ProductContributionRow>) -> Unit,
    onExportCsv: (List<ProductContributionRow>) -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val summary = remember(selectedRows) {
        ProductPushEngine.summarizeSelectedSkus(selectedRows)
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .testTag("selected_skus_summary_page")
    ) {
        // Dedicated Clean White TopBar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("selected_skus_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali ke daftar produk"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ringkasan ${summary.count} SKU Terpilih",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (summary.divisions.isNotEmpty()) {
                            summary.divisions.take(3).joinToString(" · ")
                        } else {
                            "Paket dorongan jualan & distribusi"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        HorizontalDivider(color = bi.borderSubtle)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Aggregate KPI Card
            item(key = "selected_skus_kpi_card") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.85.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Total Paket Dorongan (${summary.count} SKU)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SelectedSkuKpiPill(
                                label = "Total Omset",
                                value = M245Formatters.compactRp(summary.totalOmset, false),
                                sub = "Share ${M245Formatters.pct(summary.totalSharePct)}",
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            SelectedSkuKpiPill(
                                label = "Total Karton",
                                value = M245Formatters.fmtKtn(summary.totalCarton),
                                sub = "Pareto A: ${summary.paretoACount}",
                                accent = bi.info,
                                modifier = Modifier.weight(1f)
                            )
                            SelectedSkuKpiPill(
                                label = "Avg Penetrasi",
                                value = M245Formatters.pct(summary.avgPenetrationPct),
                                sub = "Ret ${M245Formatters.pct(summary.avgReturnPct)}",
                                accent = if (summary.avgReturnPct >= 5.0) bi.negative else bi.positive,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Action Buttons Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onShareWhatsApp(summary.rankedRows) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("selected_skus_share_wa_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share WA Paket", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onExportCsv(summary.rankedRows) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("selected_skus_export_csv_btn")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("CSV")
                            }
                        }
                    }
                }
            }

            item(key = "selected_skus_list_header") {
                Text(
                    text = "Daftar SKU Terpilih (Urut Omset Tertinggi)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }

            itemsIndexed(
                items = summary.rankedRows,
                key = { idx, row -> "sel_sku_${ProductPushEngine.skuKeyOf(row)}_$idx" }
            ) { index, row ->
                val skuKey = ProductPushEngine.skuKeyOf(row)
                Surface(
                    onClick = { onOpenSkuProfile(row) },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.85.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${index + 1} · ${row.product}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOf(row.pcode, row.divisi, row.subbrand)
                                        .filter { it.isNotBlank() && it != "—" }
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onRemoveFromSelection(skuKey) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("remove_selected_sku_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Hapus ${row.product} dari pilihan",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bi.tableAltRowBg, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Omset ${M245Formatters.compactRp(row.omset, false)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = M245Formatters.fmtKtn(row.qtyCarton),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Pen ${M245Formatters.pct(row.penetrationPct)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (row.penetrationPct / 100.0).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = if (row.paretoClass == ParetoClass.A) MaterialTheme.colorScheme.primary else bi.info,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedSkuKpiPill(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
