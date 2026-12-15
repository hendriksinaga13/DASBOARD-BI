package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ProductMasterEntity
import com.example.data.local.SkuRecencySummaryEntity
import com.example.domain.OutletMonitoringRow
import com.example.domain.SalesmanCoverageSource
import com.example.domain.SalesmanDivisionCoverage
import com.example.domain.StockCardEngine
import com.example.domain.StockCardItem
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale

@Composable
fun StockCardItemsTableEditor(
    items: List<StockCardItem>,
    onItemsChange: (List<StockCardItem>) -> Unit,
    onAddSkuClick: () -> Unit,
    onAutoFillSuggestedFromHistory: (() -> Unit)? = null,
    coverage: SalesmanDivisionCoverage = SalesmanDivisionCoverage(),
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val totalStok = remember(items) { items.sumOf { it.currentStock } }
    val totalSaran = remember(items) { items.sumOf { it.suggestedOrder } }
    val totalOrder = remember(items) { items.sumOf { it.actualOrder } }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TABEL STOK, SARAN & ORDER (${items.size} SKU)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Stok diubah → Saran = Sisa Target (Target − MTD − Stok, bisa diedit manual)",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Salesman Division Coverage Badge
            val (covBg, covFg) = when (coverage.source) {
                SalesmanCoverageSource.SALESMAN_LBP ->
                    MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                SalesmanCoverageSource.SALES_TEAM_FALLBACK ->
                    MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                SalesmanCoverageSource.GLOBAL_FALLBACK ->
                    MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                color = covBg,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stock_form_coverage_badge")
            ) {
                Text(
                    text = coverage.badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold,
                    color = covFg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAddSkuClick,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("stock_form_add_sku_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Tambah SKU", fontSize = 12.5.sp)
                }
                if (onAutoFillSuggestedFromHistory != null) {
                    OutlinedButton(
                        onClick = onAutoFillSuggestedFromHistory,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("stock_form_autofill_history_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Saran Target", fontSize = 12.sp)
                    }
                }
            }

            if (items.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.75.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada SKU di tabel. Pilih outlet untuk saran otomatis atau tekan \"Tambah SKU\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEachIndexed { index, item ->
                        StockCardSkuEditableRow(
                            index = index,
                            item = item,
                            onChange = { updated ->
                                val next = items.toMutableList()
                                next[index] = updated
                                onItemsChange(next)
                            },
                            onRemove = {
                                val next = items.toMutableList()
                                next.removeAt(index)
                                onItemsChange(next)
                            }
                        )
                    }
                }

                // Totals Footer Strip
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TOTAL",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Stok: ${StockCardEngine.formatQty(totalStok)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Saran: ${StockCardEngine.formatQty(totalSaran)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = bi.warning
                            )
                            Text(
                                text = "Order: ${StockCardEngine.formatQty(totalOrder)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = bi.positive
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StockCardSkuEditableRow(
    index: Int,
    item: StockCardItem,
    onChange: (StockCardItem) -> Unit,
    onRemove: () -> Unit
) {
    val bi = LocalBiColors.current
    var stockText by remember(item.productName, item.pcode, index) {
        mutableStateOf(formatInputNumber(item.currentStock))
    }
    var saranText by remember(item.productName, item.pcode, index, item.suggestedOrder) {
        mutableStateOf(formatInputNumber(item.suggestedOrder))
    }
    var orderText by remember(item.productName, item.pcode, index, item.actualOrder) {
        mutableStateOf(formatInputNumber(item.actualOrder))
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 0.85.dp,
            color = if (item.isOos) bi.negative.copy(alpha = 0.45f) else bi.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stock_form_sku_row_$index")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${index + 1}. ${item.productName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val divLabel = StockCardEngine.shortDivisionLabel(item.divisi)
                    val meta = buildString {
                        if (divLabel.isNotEmpty()) append("$divLabel · ")
                        if (item.pcode.isNotBlank()) append("${item.pcode} · ")
                        append(StockCardEngine.shortUnit(item.unit))
                        if (item.targetMonthlyQty > 0.0 || item.mtdNetQty != 0.0) {
                            append(" · Tgt ${StockCardEngine.formatQty(item.targetMonthlyQty)}")
                            append(" · MTD ${StockCardEngine.formatQty(item.mtdNetQty)}")
                        } else if (item.avgWeeklyQty > 0.0) {
                            append(" · Avg ${StockCardEngine.formatQty(item.avgWeeklyQty)}/mgg")
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 1-tap copy Saran -> Order
                if (item.suggestedOrder > 0.0) {
                    OutlinedButton(
                        onClick = {
                            orderText = formatInputNumber(item.suggestedOrder)
                            onChange(item.copy(actualOrder = item.suggestedOrder))
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("stock_form_copy_saran_$index")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("= Saran", fontSize = 11.sp)
                    }
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("stock_form_remove_sku_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Hapus SKU ${item.productName}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { raw ->
                        val cleaned = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                        stockText = cleaned
                        val parsed = cleaned.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val nextSaran = StockCardEngine.recomputeSuggestedOrderForStock(item, parsed)
                        if (!item.manualSuggestionOverride) {
                            saranText = formatInputNumber(nextSaran)
                        }
                        onChange(item.copy(currentStock = parsed, suggestedOrder = nextSaran))
                    },
                    label = { Text("Stok", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stock_form_stok_input_$index")
                )
                OutlinedTextField(
                    value = saranText,
                    onValueChange = { raw ->
                        val cleaned = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                        saranText = cleaned
                        val parsed = cleaned.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        onChange(
                            item.copy(
                                suggestedOrder = parsed,
                                manualSuggestionOverride = true
                            )
                        )
                    },
                    label = { Text("Saran", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stock_form_saran_input_$index")
                )
                OutlinedTextField(
                    value = orderText,
                    onValueChange = { raw ->
                        val cleaned = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                        orderText = cleaned
                        val parsed = cleaned.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        onChange(item.copy(actualOrder = parsed))
                    },
                    label = { Text("Order", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stock_form_order_input_$index")
                )
            }
        }
    }
}

private fun formatInputNumber(value: Double): String {
    if (!value.isFinite() || value <= 0.0) return "0"
    val asLong = value.toLong()
    return if (kotlin.math.abs(value - asLong.toDouble()) < 0.005) {
        asLong.toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

@Composable
fun StockCardOutletPickerDialog(
    outlets: List<OutletMonitoringRow>,
    onSelect: (OutletMonitoringRow) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(outlets, query) {
        val term = query.trim().lowercase(Locale.ROOT)
        if (term.isEmpty()) outlets.take(80)
        else outlets.filter {
            it.name.lowercase(Locale.ROOT).contains(term) ||
                it.outletNo.lowercase(Locale.ROOT).contains(term) ||
                it.salesman.lowercase(Locale.ROOT).contains(term) ||
                it.tipe.lowercase(Locale.ROOT).contains(term)
        }.take(80)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Outlet (DMP / LBP)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari nama toko, kode, atau salesman…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Bersihkan")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.key }) { outlet ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(outlet) }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = outlet.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        if (outlet.tipe.isNotBlank() && outlet.tipe != "—") append("${outlet.tipe} · ")
                                        append(outlet.salesman)
                                        if (outlet.rayon.isNotBlank() && outlet.rayon != "—") append(" · ${outlet.rayon}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
fun StockCardSkuPickerDialog(
    productMaster: List<ProductMasterEntity>,
    fallbackProductNames: List<String>,
    onPick: (pcode: String, productName: String, divisi: String, unit: String) -> Unit,
    onDismiss: () -> Unit,
    skuRecencyCatalog: List<SkuRecencySummaryEntity> = emptyList(),
    coverage: SalesmanDivisionCoverage = SalesmanDivisionCoverage()
) {
    var query by remember { mutableStateOf("") }
    var filterByCoverage by remember(coverage) { mutableStateOf(coverage.isFiltered) }

    data class PickCandidate(
        val pcode: String,
        val name: String,
        val divisi: String,
        val sub: String,
        val unit: String
    )

    val allCandidates = remember(productMaster, skuRecencyCatalog, fallbackProductNames) {
        val map = LinkedHashMap<String, PickCandidate>()
        productMaster.forEach { m ->
            val key = m.productName.trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty()) {
                val cleanDiv = StockCardEngine.cleanDivision(m.divisi)
                val sub = listOf(
                    cleanDiv.takeIf { it.isNotEmpty() },
                    m.pcode.takeIf { it.isNotBlank() },
                    m.subbrand.takeIf { it != "—" && it.isNotBlank() },
                    m.kemasan.takeIf { it.isNotBlank() }
                ).filterNotNull().joinToString(" · ")
                map[key] = PickCandidate(
                    pcode = m.pcode,
                    name = m.productName.trim(),
                    divisi = cleanDiv,
                    sub = sub,
                    unit = m.unit.ifBlank { "carton" }
                )
            }
        }
        skuRecencyCatalog.forEach { sku ->
            val cleanName = sku.productName.trim()
            val key = cleanName.lowercase(Locale.ROOT)
            if (cleanName.isNotEmpty() && cleanName != "—") {
                val cleanDiv = StockCardEngine.cleanDivision(sku.divisi)
                val existing = map[key]
                if (existing == null) {
                    val sub = listOf(
                        cleanDiv.takeIf { it.isNotEmpty() },
                        sku.pcode.takeIf { it.isNotBlank() },
                        "Dari LBP"
                    ).filterNotNull().joinToString(" · ")
                    map[key] = PickCandidate(
                        pcode = sku.pcode.trim(),
                        name = cleanName,
                        divisi = cleanDiv,
                        sub = sub,
                        unit = sku.unit.ifBlank { "carton" }
                    )
                } else if (existing.divisi.isEmpty() && cleanDiv.isNotEmpty()) {
                    val mergedSub = listOf(cleanDiv, existing.sub).filter { it.isNotBlank() }.joinToString(" · ")
                    map[key] = existing.copy(
                        pcode = existing.pcode.ifBlank { sku.pcode.trim() },
                        divisi = cleanDiv,
                        sub = mergedSub
                    )
                }
            }
        }
        fallbackProductNames.forEach { raw ->
            val clean = raw.trim()
            val key = clean.lowercase(Locale.ROOT)
            if (clean.isNotEmpty() && !map.containsKey(key)) {
                map[key] = PickCandidate("", clean, "", "Dari data LBP", "carton")
            }
        }
        map.values.sortedWith(
            compareBy<PickCandidate>(
                { StockCardEngine.extractDivisionNumber(it.divisi) },
                { it.name.lowercase(Locale.ROOT) }
            )
        )
    }

    val coverageScoped = remember(allCandidates, coverage, filterByCoverage) {
        if (filterByCoverage && coverage.isFiltered) {
            allCandidates.filter { coverage.matchesDivision(it.divisi) }
        } else {
            allCandidates
        }
    }

    val filtered = remember(coverageScoped, query) {
        val term = query.trim().lowercase(Locale.ROOT)
        if (term.isEmpty()) coverageScoped.take(100)
        else coverageScoped.filter {
            it.name.lowercase(Locale.ROOT).contains(term) ||
                it.pcode.lowercase(Locale.ROOT).contains(term) ||
                it.divisi.lowercase(Locale.ROOT).contains(term) ||
                it.sub.lowercase(Locale.ROOT).contains(term)
        }.take(100)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah SKU ke Kartu Stok") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari SKU, divisi, atau ketik nama produk baru…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (coverage.isFiltered) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filterByCoverage,
                            onClick = { filterByCoverage = true },
                            label = {
                                Text(
                                    text = "Coveran (${coverage.shortDivisionsLabel})",
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sku_picker_coverage_chip")
                        )
                        FilterChip(
                            selected = !filterByCoverage,
                            onClick = { filterByCoverage = false },
                            label = {
                                Text(
                                    text = "Semua Divisi",
                                    fontSize = 11.5.sp,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.testTag("sku_picker_all_div_chip")
                        )
                    }
                }
                if (query.isNotBlank() && filtered.none { it.name.equals(query.trim(), ignoreCase = true) }) {
                    OutlinedButton(
                        onClick = { onPick("", query.trim(), "", "carton") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Manual: \"${query.trim()}\"", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider()
                if (filtered.isEmpty()) {
                    Text(
                        text = if (filterByCoverage && coverage.isFiltered) {
                            "Tidak ada SKU cocok di divisi coveran (${coverage.shortDivisionsLabel}). Coba pilih \"Semua Divisi\"."
                        } else {
                            "Tidak ada SKU yang cocok."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { "${it.pcode}|${it.name}" }) { item ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(item.pcode, item.name, item.divisi, item.unit) }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.sub.isNotBlank()) {
                                        Text(
                                            text = item.sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
