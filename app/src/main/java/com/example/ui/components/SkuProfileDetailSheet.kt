package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.ProductReturnStatus
import com.example.domain.SkuOutletBoughtRow
import com.example.domain.SkuOutletUnboughtRow
import com.example.domain.SkuProfileDetail
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SkuProfileDetailSheet(
    detail: SkuProfileDetail,
    onDismiss: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onFilterProduct: () -> Unit,
    onOpenOutlet: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bi = LocalBiColors.current
    val r = detail.row
    var selectedOutletTab by remember(detail.skuKey) { mutableIntStateOf(0) } // 0 = Belum Beli, 1 = Sudah Beli
    var outletSearch by remember(detail.skuKey) { mutableStateOf("") }
    var visibleLimit by remember(detail.skuKey, selectedOutletTab, outletSearch) { mutableIntStateOf(30) }

    val filteredUnbought = remember(detail.unboughtOutlets, outletSearch) {
        val q = outletSearch.trim()
        if (q.isEmpty()) detail.unboughtOutlets
        else detail.unboughtOutlets.filter {
            it.outletName.contains(q, ignoreCase = true) ||
                it.outletNo.contains(q, ignoreCase = true) ||
                it.salesman.contains(q, ignoreCase = true) ||
                it.rayon.contains(q, ignoreCase = true)
        }
    }

    val filteredBought = remember(detail.boughtOutlets, outletSearch) {
        val q = outletSearch.trim()
        if (q.isEmpty()) detail.boughtOutlets
        else detail.boughtOutlets.filter {
            it.outletName.contains(q, ignoreCase = true) ||
                it.outletNo.contains(q, ignoreCase = true) ||
                it.salesman.contains(q, ignoreCase = true) ||
                it.rayon.contains(q, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = r.product,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = buildString {
                            if (r.pcode.isNotBlank()) append("${r.pcode} · ")
                            if (r.kemasan.isNotBlank()) append("${r.kemasan} · ")
                            append(r.divisi)
                            if (r.subbrand.isNotBlank() && r.subbrand != "—") append(" · ${r.subbrand}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Periode aktif: ${detail.filterSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_sku_detail_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup detail SKU")
                }
            }

            // Badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ParetoBadge(r.paretoClass)
                TrendDeltaBadge(status = r.trendStatus, delta5wPct = r.delta5wPct)
                ReturnRateBadge(returnPct = r.returnPct, status = r.returnStatus)
                r.programTags.forEach { ProgramTagBadge(it) }
            }

            // Action Buttons (WhatsApp Target + Filter Dashboard)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onShareWhatsApp,
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("share_sku_target_wa_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bagikan Target WA", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onFilterProduct,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("filter_sku_global_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.FilterAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Filter SKU", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // 2x3 KPI Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkuDetailMetricTile(
                        label = "Omset Netto",
                        value = M245Formatters.compactRp(r.omset),
                        subtitle = "Share ${M245Formatters.pct(r.sharePct)} · Kum ${M245Formatters.pct(r.cumulativeSharePct)}",
                        modifier = Modifier.weight(1f)
                    )
                    SkuDetailMetricTile(
                        label = "Volume & Drop Size",
                        value = "${M245Formatters.fmtDec1(r.qtyCarton)} Ktn",
                        subtitle = "Rata-rata ${M245Formatters.fmtDec1(r.dropSizeCarton)} Ktn/OA",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkuDetailMetricTile(
                        label = if (detail.usesDmpBasis) "Penetrasi Master DMP" else "Penetrasi OA",
                        value = M245Formatters.pct(r.penetrationPct),
                        subtitle = "${M245Formatters.fmtInt(r.oaCount)} / ${M245Formatters.fmtInt(if (detail.usesDmpBasis) r.dmpBaseCount else r.activeOaBaseCount)} toko",
                        valueColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SkuDetailMetricTile(
                        label = "Penetrasi OA Aktif",
                        value = M245Formatters.pct(r.activeOaPenetrationPct),
                        subtitle = "${M245Formatters.fmtInt(r.oaCount)} / ${M245Formatters.fmtInt(r.activeOaBaseCount)} OA aktif",
                        valueColor = bi.info,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkuDetailMetricTile(
                        label = "Bruto vs Retur",
                        value = M245Formatters.pct(r.returnPct),
                        subtitle = "Retur ${M245Formatters.compactRp(r.returnAmount, false)} / ${M245Formatters.compactRp(r.grossOmset, false)}",
                        valueColor = when (r.returnStatus) {
                            ProductReturnStatus.KRITIS -> bi.negative
                            ProductReturnStatus.WASPADA -> bi.warning
                            ProductReturnStatus.NORMAL -> bi.positive
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SkuDetailMetricTile(
                        label = "Pace 5W · LM / Mgg",
                        value = if (r.avg5wOmset > 0.0) M245Formatters.compactRp(r.avg5wOmset, false) else "—",
                        subtitle = buildString {
                            append("LM: ")
                            append(if (r.avgLmOmset > 0.0) M245Formatters.compactRp(r.avgLmOmset, false) else "—")
                            r.deltaLmPct?.let { append(String.format(Locale.US, " (%+.0f%%)", it)) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4-4-5 Period Trend Bar Chart
            if (detail.periodTrend.isNotEmpty()) {
                Surface(
                    color = bi.tableAltRowBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.6.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Tren Omset per Periode (4-4-5)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val maxVal = max(1.0, detail.periodTrend.maxOf { max(0.0, it.value) })
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            detail.periodTrend.forEach { pt ->
                                val ratio = (max(0.0, pt.value) / maxVal).toFloat().coerceIn(0.06f, 1f)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Text(
                                        text = M245Formatters.compactRp(pt.value, false),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMono,
                                            fontSize = 9.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.72f)
                                            .height((60.dp * ratio).coerceAtLeast(5.dp))
                                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = pt.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            // Outlet Distribution Tabs: Belum Beli vs Sudah Beli
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutletSubTabPill(
                    title = "Belum Beli (${detail.unboughtOutlets.size})",
                    subtitle = "${detail.activeUnboughtCount} toko aktif",
                    selected = selectedOutletTab == 0,
                    onClick = { selectedOutletTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sku_detail_tab_unbought")
                )
                OutletSubTabPill(
                    title = "Sudah Beli (${detail.boughtOutlets.size})",
                    subtitle = "${M245Formatters.fmtDec1(r.qtyCarton)} Ktn",
                    selected = selectedOutletTab == 1,
                    onClick = { selectedOutletTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sku_detail_tab_bought")
                )
            }

            // Search inside Outlet list
            OutlinedTextField(
                value = outletSearch,
                onValueChange = { outletSearch = it },
                placeholder = { Text("Cari nama toko, kode, salesman, rayon…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (outletSearch.isNotEmpty()) {
                    {
                        IconButton(onClick = { outletSearch = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Outlet list content
            if (selectedOutletTab == 0) {
                if (filteredUnbought.isEmpty()) {
                    Text(
                        text = if (detail.unboughtOutlets.isEmpty()) {
                            "Seluruh outlet pada cakupan filter sudah membeli produk ini."
                        } else {
                            "Tidak ada outlet yang cocok dengan pencarian \"$outletSearch\"."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        filteredUnbought.take(visibleLimit).forEach { outlet ->
                            UnboughtOutletItemRow(
                                outlet = outlet,
                                onClick = { onOpenOutlet(outlet.outletKey) }
                            )
                        }
                        if (filteredUnbought.size > visibleLimit) {
                            OutlinedButton(
                                onClick = { visibleLimit += 40 },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Muat lebih banyak (${filteredUnbought.size - visibleLimit} tersisa)")
                            }
                        }
                    }
                }
            } else {
                if (filteredBought.isEmpty()) {
                    Text(
                        text = "Belum ada outlet pembeli pada filter ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        filteredBought.take(visibleLimit).forEach { outlet ->
                            BoughtOutletItemRow(
                                outlet = outlet,
                                onClick = { onOpenOutlet(outlet.outletKey) }
                            )
                        }
                        if (filteredBought.size > visibleLimit) {
                            OutlinedButton(
                                onClick = { visibleLimit += 40 },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Muat lebih banyak (${filteredBought.size - visibleLimit} tersisa)")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SkuDetailMetricTile(
    label: String,
    value: String,
    subtitle: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        color = bi.tableAltRowBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.6.dp, bi.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OutletSubTabPill(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.6.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else bi.borderSubtle
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun UnboughtOutletItemRow(
    outlet: SkuOutletUnboughtRow,
    onClick: () -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.6.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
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
                    text = outlet.outletName,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (outlet.outletNo.isNotBlank()) append("${outlet.outletNo} · ")
                        append("${outlet.salesman} · ${outlet.rayon}")
                        if (outlet.tipe.isNotBlank() && outlet.tipe != "—") append(" · ${outlet.tipe}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ProductTagPill(
                text = if (outlet.isActiveInPeriod) "AKTIF" else "DMP",
                bgColor = if (outlet.isActiveInPeriod) bi.positiveContainer else MaterialTheme.colorScheme.surfaceVariant,
                fgColor = if (outlet.isActiveInPeriod) bi.positive else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BoughtOutletItemRow(
    outlet: SkuOutletBoughtRow,
    onClick: () -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.6.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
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
                    text = outlet.outletName,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${outlet.salesman} · ${outlet.rayon} · ${outlet.invoiceCount} faktur",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = M245Formatters.compactRp(outlet.omset, false),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${M245Formatters.fmtDec1(outlet.qtyCarton)} Ktn",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
