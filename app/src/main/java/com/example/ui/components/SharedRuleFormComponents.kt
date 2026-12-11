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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.settings.SalesmanCatalogItem
import com.example.domain.settings.SharedCatalog
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class MultiCheckOption(
    val value: String,
    val label: String,
    val subtitle: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedDatePickerField(
    label: String,
    isoDate: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTagName: String = ""
) {
    var showDialog by remember { mutableStateOf(false) }
    val bi = LocalBiColors.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { showDialog = true }
            .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isoDate.isNotBlank()) M245Formatters.fmtDateId(isoDate) else "Pilih tanggal",
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (isoDate.isNotBlank()) MaterialTheme.colorScheme.onSurface else bi.borderSubtle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showDialog) {
        val initialMillis = remember(isoDate) { isoToUtcMillis(isoDate) }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                Button(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onDateSelected(utcMillisToIso(millis))
                        }
                        showDialog = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedSalesmanDropdown(
    selectedSalesman: String,
    salesmen: List<SalesmanCatalogItem>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowAllOption: Boolean = true,
    label: String = "Salesman"
) {
    var expanded by remember { mutableStateOf(false) }
    val displayText = when {
        selectedSalesman.isNotBlank() -> selectedSalesman
        allowAllOption -> "Semua Salesman"
        else -> "Pilih Salesman"
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = displayText,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .testTag("shared_salesman_dropdown")
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            if (allowAllOption) {
                DropdownMenuItem(
                    text = {
                        Column {
                            Text("Semua Salesman", fontWeight = FontWeight.Bold)
                            Text(
                                text = "Berlaku untuk seluruh tim (${salesmen.size} salesman)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        onSelect("")
                        expanded = false
                    }
                )
            }
            if (salesmen.isEmpty()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Belum ada data salesman (muat file LBP/DMP)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    onClick = { expanded = false }
                )
            } else {
                salesmen.forEach { sm ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(sm.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${sm.rayon} · DMP ${sm.dmpCount} toko",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        onClick = {
                            onSelect(sm.name)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SharedMultiCheckDropdownField(
    label: String,
    placeholder: String,
    options: List<MultiCheckOption>,
    selectedValues: Set<String>,
    enabled: Boolean = true,
    helperText: String = "",
    onApplySelection: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
    testTagName: String = ""
) {
    var showSheet by remember { mutableStateOf(false) }

    val summaryText = when {
        !enabled -> placeholder
        selectedValues.isEmpty() -> placeholder
        selectedValues.size == 1 -> selectedValues.first()
        else -> "${selectedValues.size} dipilih · ${selectedValues.take(2).joinToString(", ")}"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = if (enabled) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (selectedValues.isNotEmpty()) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = enabled) { showSheet = true }
                .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$label (${selectedValues.size}/${options.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedValues.isNotEmpty()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedValues.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (enabled && selectedValues.isNotEmpty()) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Buka pilihan $label",
                    tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (helperText.isNotBlank()) {
            Text(
                text = helperText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        if (selectedValues.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                selectedValues.sorted().take(8).forEach { value ->
                    InputChip(
                        selected = true,
                        onClick = { onApplySelection(selectedValues - value) },
                        label = {
                            Text(
                                text = value,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Hapus $value",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    )
                }
                if (selectedValues.size > 8) {
                    Text(
                        text = "+${selectedValues.size - 8} lainnya",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
        }
    }

    if (showSheet) {
        SharedMultiCheckBottomSheet(
            title = "Pilih $label",
            options = options,
            initialSelected = selectedValues,
            onApply = {
                onApplySelection(it)
                showSheet = false
            },
            onDismiss = { showSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharedMultiCheckBottomSheet(
    title: String,
    options: List<MultiCheckOption>,
    initialSelected: Set<String>,
    onApply: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var draft by remember(initialSelected) { mutableStateOf(initialSelected) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filtered = remember(options, search) {
        if (search.isBlank()) options
        else options.filter {
            it.label.contains(search.trim(), ignoreCase = true) ||
                it.subtitle.contains(search.trim(), ignoreCase = true)
        }
    }

    LockedModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${draft.size} dicentang dari ${options.size} opsi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { draft = filtered.map { it.value }.toSet() }) {
                        Text("Semua")
                    }
                    TextButton(onClick = { draft = emptySet() }) {
                        Text("Hapus")
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("shared_multicheck_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Cari…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                Text(
                    text = "Tidak ada opsi yang cocok.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(filtered, key = { it.value }) { opt ->
                        val checked = draft.contains(opt.value)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    draft = if (checked) draft - opt.value else draft + opt.value
                                }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    draft = if (isChecked) draft + opt.value else draft - opt.value
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = opt.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal
                                )
                                if (opt.subtitle.isNotBlank()) {
                                    Text(
                                        text = opt.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(0.4f)
                        .height(48.dp)
                        .testTag("shared_multicheck_cancel_button")
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = { onApply(draft) },
                    modifier = Modifier
                        .weight(0.6f)
                        .height(48.dp)
                        .testTag("shared_multicheck_apply_button")
                ) {
                    Text("Terapkan (${draft.size})")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Komponen Hierarki Cascading Mesin Bersama (dipakai oleh Target, Insentif, NPL, Must Have, Produk Fokus & Program):
 * Divisi (multi centang) -> Subrandname (hanya yang masuk Divisi terpilih) -> Produk (hanya yang masuk Subrandname terpilih).
 */
@Composable
fun SharedCascadingProductHierarchy(
    catalog: SharedCatalog,
    selectedDivisi: Set<String>,
    selectedSubbrands: Set<String>,
    selectedProducts: Set<String>,
    onHierarchyChanged: (divisi: Set<String>, subbrands: Set<String>, products: Set<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val divisiOptions = remember(catalog.divisi) {
        catalog.divisi.map { MultiCheckOption(value = it, label = it) }
    }

    val availableSubbrands = remember(catalog, selectedDivisi) {
        catalog.subbrandsForDivisi(selectedDivisi)
    }
    val subbrandOptions = remember(availableSubbrands) {
        availableSubbrands.map { MultiCheckOption(value = it, label = it) }
    }

    val availableProducts = remember(catalog, selectedDivisi, selectedSubbrands) {
        catalog.productsForSubbrands(selectedDivisi, selectedSubbrands)
    }
    val productOptions = remember(availableProducts) {
        availableProducts.map { prod ->
            MultiCheckOption(
                value = prod.name,
                label = prod.name,
                subtitle = buildString {
                    if (prod.pcode.isNotBlank()) append("${prod.pcode} · ")
                    append(prod.subbrand)
                    if (prod.kemasan.isNotBlank()) append(" · ${prod.kemasan}")
                }
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Divisi (multi centang)
        SharedMultiCheckDropdownField(
            label = "Divisi",
            placeholder = if (divisiOptions.isEmpty()) "Belum ada data divisi" else "Pilih Divisi (multi centang)",
            options = divisiOptions,
            selectedValues = selectedDivisi,
            enabled = divisiOptions.isNotEmpty(),
            onApplySelection = { newDivisi ->
                val validSubs = catalog.subbrandsForDivisi(newDivisi).toSet()
                val prunedSubs = selectedSubbrands.filter { validSubs.contains(it) }.toSet()
                val validProds = catalog.productsForSubbrands(newDivisi, prunedSubs).map { it.name }.toSet()
                val prunedProds = selectedProducts.filter { validProds.contains(it) }.toSet()
                onHierarchyChanged(newDivisi, prunedSubs, prunedProds)
            },
            testTagName = "shared_divisi_dropdown"
        )

        // 2. Subrandname (multi centang, hanya tampil sesuai Divisi yang dipilih)
        SharedMultiCheckDropdownField(
            label = "Subrandname",
            placeholder = when {
                selectedDivisi.isEmpty() -> "Pilih Divisi terlebih dahulu"
                subbrandOptions.isEmpty() -> "Tidak ada Subrandname pada Divisi terpilih"
                else -> "Pilih Subrandname (multi centang)"
            },
            options = subbrandOptions,
            selectedValues = selectedSubbrands,
            enabled = selectedDivisi.isNotEmpty() && subbrandOptions.isNotEmpty(),
            helperText = if (selectedDivisi.isNotEmpty()) {
                "Menampilkan ${subbrandOptions.size} Subrandname dari ${selectedDivisi.size} Divisi terpilih"
            } else {
                "Subrandname otomatis mengikuti Divisi yang dicentang"
            },
            onApplySelection = { newSubs ->
                val validProds = catalog.productsForSubbrands(selectedDivisi, newSubs).map { it.name }.toSet()
                val prunedProds = selectedProducts.filter { validProds.contains(it) }.toSet()
                onHierarchyChanged(selectedDivisi, newSubs, prunedProds)
            },
            testTagName = "shared_subbrand_dropdown"
        )

        // 3. Produk (multi centang, turunan dari Subrandname yang dipilih)
        SharedMultiCheckDropdownField(
            label = "Produk",
            placeholder = when {
                selectedSubbrands.isEmpty() -> "Pilih Subrandname terlebih dahulu"
                productOptions.isEmpty() -> "Tidak ada Produk pada Subrandname terpilih"
                else -> "Pilih Produk (multi centang)"
            },
            options = productOptions,
            selectedValues = selectedProducts,
            enabled = selectedSubbrands.isNotEmpty() && productOptions.isNotEmpty(),
            helperText = if (selectedSubbrands.isNotEmpty()) {
                "Menampilkan ${productOptions.size} Produk turunan dari ${selectedSubbrands.size} Subrandname terpilih"
            } else {
                "Produk otomatis mengikuti Subrandname yang dicentang"
            },
            onApplySelection = { newProds ->
                onHierarchyChanged(selectedDivisi, selectedSubbrands, newProds)
            },
            testTagName = "shared_product_dropdown"
        )
    }
}

private fun isoToUtcMillis(isoDate: String): Long? {
    if (isoDate.length < 10) return null
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        sdf.parse(isoDate.take(10))?.time
    } catch (_: Exception) {
        null
    }
}

private fun utcMillisToIso(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(Date(millis))
}
