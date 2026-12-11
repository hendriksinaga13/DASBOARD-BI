package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.example.domain.DAILY_ORDER_UNIT_PRESETS
import com.example.domain.DailyLocationHelper
import com.example.domain.DailyOrderItem
import com.example.domain.DailyOutcomePreset
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyOrderItemsSection(
    resultOutcome: String,
    onResultOutcomeChange: (String) -> Unit,
    orderItems: List<DailyOrderItem>,
    onOrderItemsChange: (List<DailyOrderItem>) -> Unit,
    productOptions: List<String>,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    var draftProduct by remember { mutableStateOf("") }
    var draftQty by remember { mutableStateOf("1") }
    var draftUnit by remember { mutableStateOf("carton") }
    var showSkuPicker by remember { mutableStateOf(false) }
    var showOrderEditor by remember(orderItems.isNotEmpty(), resultOutcome) {
        mutableStateOf(
            orderItems.isNotEmpty() ||
                resultOutcome.equals(DailyOutcomePreset.ORDER.label, ignoreCase = true)
        )
    }

    fun addDraftItem() {
        val name = draftProduct.trim()
        val parsedQty = draftQty.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
        if (name.isEmpty() || parsedQty <= 0.0) return
        val cleanUnit = draftUnit.trim().ifBlank { "carton" }
        val existingIdx = orderItems.indexOfFirst {
            it.productName.equals(name, ignoreCase = true) &&
                it.unit.equals(cleanUnit, ignoreCase = true)
        }
        val updated = if (existingIdx >= 0) {
            orderItems.mapIndexed { idx, item ->
                if (idx == existingIdx) item.copy(qty = item.qty + parsedQty) else item
            }
        } else {
            orderItems + DailyOrderItem(productName = name, qty = parsedQty, unit = cleanUnit)
        }
        onOrderItemsChange(updated)
        if (resultOutcome.isBlank()) {
            onResultOutcomeChange(DailyOutcomePreset.ORDER.label)
        }
        draftProduct = ""
        draftQty = "1"
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "HASIL KUNJUNGAN & RINCIAN ORDER SKU",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = MaterialTheme.colorScheme.primary
            )

            // Quick Outcome Preset Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DailyOutcomePreset.entries.forEach { preset ->
                    val selected = resultOutcome.equals(preset.label, ignoreCase = true)
                    val (fg, bg) = when (preset) {
                        DailyOutcomePreset.ORDER, DailyOutcomePreset.TAGIH_LUNAS -> bi.positive to bi.positiveContainer
                        DailyOutcomePreset.NO_ORDER -> bi.negative to bi.negativeContainer
                        DailyOutcomePreset.JANJI_BAYAR, DailyOutcomePreset.FOLLOW_UP -> bi.warning to bi.warningContainer
                        DailyOutcomePreset.AUDIT_DISPLAY -> bi.info to bi.infoContainer
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (selected) {
                                onResultOutcomeChange("")
                            } else {
                                onResultOutcomeChange(preset.label)
                                if (preset == DailyOutcomePreset.ORDER) {
                                    showOrderEditor = true
                                }
                            }
                        },
                        label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = bg,
                            selectedLabelColor = fg
                        ),
                        modifier = Modifier.testTag("daily_outcome_${preset.name.lowercase()}")
                    )
                }
            }

            // Toggle Order Builder button when collapsed
            if (!showOrderEditor) {
                OutlinedButton(
                    onClick = {
                        showOrderEditor = true
                        if (resultOutcome.isBlank()) onResultOutcomeChange(DailyOutcomePreset.ORDER.label)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("daily_form_expand_order_btn")
                ) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Rincian Produk Order (SKU LBP/DMP / Manual)")
                }
            } else {
                // Added Order Items List
                if (orderItems.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        orderItems.forEachIndexed { idx, item ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, bi.positive.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.productName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.formatQty()} ${item.unit}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold,
                                            color = bi.positive
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                val nextQty = item.qty - 1.0
                                                onOrderItemsChange(
                                                    if (nextQty <= 0.0) {
                                                        orderItems.filterIndexed { i, _ -> i != idx }
                                                    } else {
                                                        orderItems.mapIndexed { i, it -> if (i == idx) it.copy(qty = nextQty) else it }
                                                    }
                                                )
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Kurangi qty", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                onOrderItemsChange(
                                                    orderItems.mapIndexed { i, it -> if (i == idx) it.copy(qty = it.qty + 1.0) else it }
                                                )
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Tambah qty", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                onOrderItemsChange(orderItems.filterIndexed { i, _ -> i != idx })
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Hapus item",
                                                tint = bi.negative,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Product picker + manual entry row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = draftProduct,
                        onValueChange = { draftProduct = it },
                        label = { Text("Produk / SKU") },
                        placeholder = { Text("Mis. Torabika Cappucino") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("daily_order_product_input")
                    )
                    if (productOptions.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showSkuPicker = true },
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("daily_order_pick_sku_btn")
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("SKU", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Qty + Unit + Add Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draftQty,
                        onValueChange = { raw ->
                            draftQty = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
                        },
                        label = { Text("Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .width(86.dp)
                            .testTag("daily_order_qty_input")
                    )
                    OutlinedTextField(
                        value = draftUnit,
                        onValueChange = { if (it.length <= 14) draftUnit = it },
                        label = { Text("Satuan") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("daily_order_unit_input")
                    )
                    Button(
                        onClick = { addDraftItem() },
                        enabled = draftProduct.isNotBlank() && (draftQty.replace(",", ".").toDoubleOrNull() ?: 0.0) > 0.0,
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("daily_order_add_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Add")
                    }
                }

                // Unit Preset Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DAILY_ORDER_UNIT_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = draftUnit.equals(preset, ignoreCase = true),
                            onClick = { draftUnit = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }
    }

    if (showSkuPicker) {
        SkuCatalogPickerDialog(
            products = productOptions,
            onSelect = { picked ->
                draftProduct = picked
                showSkuPicker = false
            },
            onDismiss = { showSkuPicker = false }
        )
    }
}

@Composable
fun DailyGpsProofCard(
    gpsLat: Double?,
    gpsLng: Double?,
    gpsAccuracyMeters: Float?,
    gpsAddress: String,
    gpsCapturedAt: Long,
    isCapturingGps: Boolean,
    activityDate: String,
    activityTime: String,
    onAddressChange: (String) -> Unit,
    onCaptureGpsClick: () -> Unit,
    modifier: Modifier = Modifier,
    gpsAltitudeMeters: Double? = null,
    compassDegrees: Float? = null
) {
    val bi = LocalBiColors.current
    val hasGps = gpsLat != null && gpsLng != null && gpsLat.isFinite() && gpsLng.isFinite()

    Surface(
        color = if (hasGps) bi.positiveContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (hasGps) bi.positive.copy(alpha = 0.45f) else bi.borderSubtle
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (hasGps) Icons.Default.CheckCircle else Icons.Default.GpsFixed,
                        contentDescription = null,
                        tint = if (hasGps) bi.positive else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                    Column {
                        Text(
                            text = if (hasGps) "KEABSAHAN GPS MAPS TERKUNCI" else "KEABSAHAN GPS MAPS & KOMPAS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                            color = if (hasGps) bi.positive else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (hasGps) {
                                val acc = DailyLocationHelper.formatAccuracy(gpsAccuracyMeters)
                                "${DailyLocationHelper.formatDecimalHemisphere(gpsLat!!, gpsLng!!)}${if (acc.isNotBlank()) " · $acc" else ""}"
                            } else {
                                "Stempel peta mini, jam, koordinat, ketinggian & kompas di foto"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = if (hasGps) JetBrainsMono else MaterialTheme.typography.labelSmall.fontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onCaptureGpsClick,
                    enabled = !isCapturingGps,
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("daily_form_capture_gps_btn")
                ) {
                    if (isCapturingGps) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GPS…", style = MaterialTheme.typography.labelSmall)
                    } else {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(if (hasGps) "Perbarui" else "Ambil GPS", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (hasGps) {
                val altStr = DailyLocationHelper.formatAltitude(gpsAltitudeMeters)
                val compStr = DailyLocationHelper.formatCompass(compassDegrees)
                Text(
                    text = "Cap Waktu: ${DailyLocationHelper.formatStampDateTime(gpsCapturedAt, activityDate, activityTime)}  •  Alt: $altStr  •  Kompas: $compStr",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = gpsAddress,
                onValueChange = onAddressChange,
                label = { Text("Alamat / Titik Lokasi Stempel") },
                placeholder = { Text("Terisi otomatis dari GPS atau ketik nama lokasi/pasar…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_form_gps_address_input")
            )
        }
    }
}

@Composable
fun SkuCatalogPickerDialog(
    products: List<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(products, query) {
        val term = query.trim().lowercase(Locale.ROOT)
        if (term.isEmpty()) products.take(100)
        else products.filter { it.lowercase(Locale.ROOT).contains(term) }.take(100)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih SKU dari LBP / DMP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari SKU (mis. Torabika, Sunlight)…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (query.isNotBlank() && filtered.none { it.equals(query.trim(), ignoreCase = true) }) {
                    OutlinedButton(
                        onClick = { onSelect(query.trim()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pakai Manual: \"${query.trim()}\"")
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                ) {
                    items(filtered) { sku ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(sku) }
                        ) {
                            Text(
                                text = sku,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
