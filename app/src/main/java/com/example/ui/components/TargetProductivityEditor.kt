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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.settings.ProductivityMetricEntry
import com.example.domain.settings.TargetRuleEngine
import com.example.domain.settings.TargetType
import com.example.ui.theme.LocalBiColors
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun TargetTypeSwitcher(
    selected: TargetType,
    onSelect: (TargetType) -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TargetTypeOptionCard(
                title = "Omset",
                subtitle = "Filter produk & omset",
                icon = Icons.Default.TrendingUp,
                selected = selected == TargetType.OMSET,
                onClick = { onSelect(TargetType.OMSET) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("target_type_omset")
            )
            TargetTypeOptionCard(
                title = "Productivity",
                subtitle = "Kolom target dinamis",
                icon = Icons.Default.Speed,
                selected = selected == TargetType.PRODUCTIVITY,
                onClick = { onSelect(TargetType.PRODUCTIVITY) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("target_type_productivity")
            )
        }
        Surface(
            color = if (selected == TargetType.OMSET) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                bi.purpleContainer.copy(alpha = 0.5f)
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (selected == TargetType.OMSET) {
                    "Mode Omset: atur filter Divisi → Subrandname → Produk dan angka Target Omset/Karton. Aktual dihitung otomatis di Dashboard Executive."
                } else {
                    "Mode Productivity: tambah kolom target dinamis (EC, IPT, OA, HHT, VIR, MUST HAVE SKU). Aktual dihitung otomatis dari data LBP & DMP."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun TargetTypeOptionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else bi.borderSubtle
        ),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Pengaturan murni kolom dinamis Target Productivity.
 * Hanya menerima angka TARGET; aktual & capaian dihitung otomatis di Dashboard Executive.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductivityDynamicColumnsCard(
    metrics: List<ProductivityMetricEntry>,
    onUpdateMetrics: (List<ProductivityMetricEntry>) -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    var showAddDialog by remember { mutableStateOf(false) }
    var customColumnName by remember { mutableStateOf("") }

    val existingNamesUpper = remember(metrics) { metrics.map { it.name.trim().uppercase() }.toSet() }
    val missingPresets = remember(existingNamesUpper) {
        TargetRuleEngine.PRODUCTIVITY_PRESETS.filter { !existingNamesUpper.contains(it.uppercase()) }
    }

    BiSectionCard(
        title = "Kolom Target Productivity",
        subtitle = "Isi angka target saja · Realisasi dihitung otomatis dari data LBP & DMP",
        modifier = modifier
    ) {
        Text(
            text = "PILIH PRESET OTOMATIS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TargetRuleEngine.PRODUCTIVITY_PRESETS.forEach { preset ->
                val isAdded = existingNamesUpper.contains(preset.uppercase())
                FilterChip(
                    selected = isAdded,
                    onClick = {
                        if (isAdded) {
                            onUpdateMetrics(
                                metrics.filterNot { it.name.trim().equals(preset, ignoreCase = true) }
                            )
                        } else {
                            onUpdateMetrics(metrics + ProductivityMetricEntry(name = preset))
                        }
                    },
                    label = {
                        Text(
                            text = preset,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isAdded) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isAdded) Icons.Default.Check else Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = bi.purpleContainer,
                        selectedLabelColor = bi.purple,
                        selectedLeadingIconColor = bi.purple
                    ),
                    modifier = Modifier.testTag(
                        "prod_preset_${preset.lowercase(Locale.US).replace(" ", "_")}"
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    customColumnName = ""
                    showAddDialog = true
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("target_add_dynamic_column_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tambah Kolom Lain", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (missingPresets.isNotEmpty()) {
                TextButton(
                    onClick = {
                        val added = missingPresets.map { ProductivityMetricEntry(name = it) }
                        onUpdateMetrics(metrics + added)
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("target_add_all_presets_button")
                ) {
                    Icon(Icons.Default.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Semua Preset")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (metrics.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, bi.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Belum ada kolom target productivity. Ketuk preset di atas (EC, IPT, OA, HHT, VIR, MUST HAVE SKU) atau klik 'Tambah Kolom Lain'.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                metrics.forEach { entry ->
                    key(entry.id) {
                        ProductivityMetricConfigRow(
                            entry = entry,
                            onChange = { updated ->
                                onUpdateMetrics(
                                    metrics.map { if (it.id == entry.id) updated else it }
                                )
                            },
                            onRemove = {
                                onUpdateMetrics(metrics.filterNot { it.id == entry.id })
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val trimmed = customColumnName.trim()
        val duplicate = existingNamesUpper.contains(trimmed.uppercase())
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Tambah Kolom Target") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Masukkan nama metrik target baru (contoh: RO, FAKTUR, KARTON, SKU). Sistem akan memetakan aktual otomatis dari LBP & DMP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customColumnName,
                        onValueChange = { customColumnName = it },
                        label = { Text("Nama Kolom") },
                        placeholder = { Text("Contoh: RO / FAKTUR") },
                        singleLine = true,
                        isError = duplicate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_column_name_input")
                    )
                    if (duplicate) {
                        Text(
                            text = "Kolom \"$trimmed\" sudah ada di daftar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = bi.negative
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = trimmed.isNotEmpty() && !duplicate,
                    onClick = {
                        onUpdateMetrics(
                            metrics + ProductivityMetricEntry(name = trimmed.uppercase(Locale.US))
                        )
                        showAddDialog = false
                    },
                    modifier = Modifier.testTag("custom_column_confirm_button")
                ) {
                    Text("Tambah")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun ProductivityMetricConfigRow(
    entry: ProductivityMetricEntry,
    onChange: (ProductivityMetricEntry) -> Unit,
    onRemove: () -> Unit
) {
    val bi = LocalBiColors.current
    var targetText by remember(entry.id) { mutableStateOf(formatInputNumber(entry.targetValue)) }
    val isPercent = isPercentMetricName(entry.name)
    val formulaHint = autoFormulaHintFor(entry.name)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("prod_metric_row_${entry.name.lowercase(Locale.US).replace(" ", "_")}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = bi.purpleContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = bi.purple,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formulaHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Hapus kolom ${entry.name}",
                        tint = bi.negative
                    )
                }
            }

            OutlinedTextField(
                value = targetText,
                onValueChange = { raw ->
                    val cleaned = sanitizeDecimalInput(raw)
                    targetText = cleaned
                    onChange(entry.copy(targetValue = cleaned.toDoubleOrNull() ?: 0.0))
                },
                label = {
                    Text(
                        text = if (isPercent) "Target ${entry.name} (%)" else "Angka Target ${entry.name}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 12.sp
                    )
                },
                placeholder = { Text(if (isPercent) "Contoh: 80" else "0") },
                suffix = if (isPercent) ({ Text("%") }) else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

fun isPercentMetricName(name: String): Boolean =
    when (name.trim().uppercase(Locale.US)) {
        "HHT", "HIT RATE", "COVERAGE", "COV" -> true
        else -> false
    }

private fun autoFormulaHintFor(name: String): String =
    when (name.trim().uppercase(Locale.US)) {
        "EC", "EFEKTIF CALL", "EFFECTIVE CALL" -> "Auto: Outlet/HK (LBP)"
        "IPT", "ITEM PER TRX", "ITEM/TRX", "SKU/FAKTUR" -> "Auto: SKU Unik/Faktur (LBP)"
        "OA", "OUTLET AKTIF", "OUTLET ACTIVE" -> "Auto: Outlet Aktif (LBP)"
        "HHT", "HIT RATE", "COVERAGE", "COV" -> "Auto: OA ÷ DMP (%)"
        "VIR", "VISIT RATIO", "FREKUENSI", "FREQ" -> "Auto: Faktur ÷ OA (LBP)"
        "MUST HAVE SKU", "MUST HAVE", "MHSKU", "SKU", "SKU AKTIF" -> "Auto: SKU Aktif Terjual"
        "RO", "REPEAT ORDER" -> "Auto: Repeat Order ≥2x"
        "FAKTUR", "INVOICE", "TRX", "CALL" -> "Auto: Total Faktur"
        "KARTON", "CTN", "KTN" -> "Auto: Net Karton"
        "OMSET", "SALES" -> "Auto: Net Omset"
        else -> "Kolom target kustom"
    }

fun formatCompactMetric(value: Double, isPercent: Boolean = false): String {
    if (!value.isFinite()) return if (isPercent) "0%" else "0"
    val num = if (value % 1.0 == 0.0) {
        value.roundToLong().toString()
    } else {
        M245Formatters.fmtDec1(value)
    }
    return if (isPercent) "$num%" else num
}

private fun formatInputNumber(value: Double): String {
    if (!value.isFinite() || value <= 0.0) return ""
    return if (value % 1.0 == 0.0) {
        value.roundToLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

private fun sanitizeDecimalInput(raw: String): String {
    var dotSeen = false
    val sb = StringBuilder()
    for (ch in raw.replace(',', '.')) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !dotSeen) {
            dotSeen = true
            sb.append(ch)
        }
    }
    return sb.toString()
}
