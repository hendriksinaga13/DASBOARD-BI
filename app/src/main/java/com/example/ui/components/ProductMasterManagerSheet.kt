package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.domain.M245Formatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductMasterManagerSheet(
    products: List<ProductMasterEntity>,
    onImportProductsClick: () -> Unit,
    onSaveProduct: (ProductMasterEntity) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onClearAllProducts: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bi = LocalBiColors.current
    var query by remember { mutableStateOf("") }
    var editingProduct by remember { mutableStateOf<ProductMasterEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    val filtered = remember(products, query) {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) products
        else products.filter {
            it.productName.lowercase(Locale.ROOT).contains(q) ||
                it.pcode.lowercase(Locale.ROOT).contains(q) ||
                it.subbrand.lowercase(Locale.ROOT).contains(q) ||
                it.divisi.lowercase(Locale.ROOT).contains(q)
        }
    }

    LockedModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Inventory2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Master Data Produk (${products.size} SKU)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Otomatis tersedia di Kartu Stok, Daily Activity & Pengaturan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("product_master_close_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup")
                }
            }

            HorizontalDivider(color = bi.borderSubtle, modifier = Modifier.padding(top = 4.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onImportProductsClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("product_master_sheet_import_btn")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Impor Excel/CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("product_master_sheet_add_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Manual", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari kode, nama produk, subbrand, divisi…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_master_search_input")
                )
            }

            if (filtered.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = if (products.isEmpty()) {
                            "Belum ada Master Data Produk tersimpan. Impor file Excel (.xlsx) / CSV atau tambah produk manual."
                        } else {
                            "Tidak ada SKU yang cocok dengan pencarian \"$query\"."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                val listState = rememberLazyListState()
                val paging = rememberAutoInfiniteScroll(
                    listState = listState,
                    totalCount = filtered.size,
                    resetKey = query to filtered.size,
                    initialPageSize = 40,
                    pageSize = 40
                )
                val visibleItems = remember(filtered, paging.visibleCount) {
                    filtered.take(paging.visibleCount)
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(visibleItems, key = { it.pcode }) { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, bi.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingProduct = item }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.productName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = buildList {
                                        add(item.pcode)
                                        if (item.subbrand.isNotBlank() && item.subbrand != "—") add(item.subbrand)
                                        if (item.divisi.isNotBlank() && item.divisi != "—") add(item.divisi)
                                        if (item.kemasan.isNotBlank()) add(item.kemasan)
                                        if (item.priceCarton > 0.0) add(M245Formatters.compactRp(item.priceCarton))
                                    }.joinToString(" · ")
                                    Text(
                                        text = meta,
                                        fontFamily = JetBrainsMono,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteProduct(item.pcode) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Hapus ${item.productName}",
                                        tint = bi.negative,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    item(key = "product_master_load_more") {
                        LazyLoadMoreFooter(
                            loadedCount = visibleItems.size,
                            totalCount = filtered.size,
                            isLoadingMore = paging.isLoadingMore,
                            itemLabel = "produk"
                        )
                    }
                }
            }

            if (products.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.testTag("product_master_clear_all_btn")
                    ) {
                        Text("Kosongkan Master Produk", color = bi.negative)
                    }
                }
            }
        }
    }

    if (showAddDialog || editingProduct != null) {
        EditProductMasterDialog(
            initial = editingProduct,
            onSave = { entity ->
                onSaveProduct(entity)
                showAddDialog = false
                editingProduct = null
            },
            onDismiss = {
                showAddDialog = false
                editingProduct = null
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Hapus Semua Master Produk?") },
            text = { Text("Seluruh ${products.size} SKU di tabel Master Produk akan dihapus. Data transaksi LBP tetap aman.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearAllProducts()
                    }
                ) { Text("Ya, Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun EditProductMasterDialog(
    initial: ProductMasterEntity?,
    onSave: (ProductMasterEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var pcode by remember(initial) { mutableStateOf(initial?.pcode.orEmpty()) }
    var name by remember(initial) { mutableStateOf(initial?.productName.orEmpty()) }
    var divisi by remember(initial) { mutableStateOf(initial?.divisi?.takeUnless { it == "—" }.orEmpty()) }
    var subbrand by remember(initial) { mutableStateOf(initial?.subbrand?.takeUnless { it == "—" }.orEmpty()) }
    var kemasan by remember(initial) { mutableStateOf(initial?.kemasan.orEmpty()) }
    var unit by remember(initial) { mutableStateOf(initial?.unit?.ifBlank { "carton" } ?: "carton") }
    var priceText by remember(initial) {
        mutableStateOf(if ((initial?.priceCarton ?: 0.0) > 0.0) initial!!.priceCarton.toLong().toString() else "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Produk Manual" else "Edit Produk Master") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Nama Produk *") },
                    placeholder = { Text("Mis: Torabika Cappucino 25g") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_manual_name_input")
                )
                OutlinedTextField(
                    value = pcode,
                    onValueChange = { pcode = it.take(36) },
                    label = { Text("Kode / PCODE (opsional)") },
                    placeholder = { Text("Otomatis jika dikosongkan") },
                    singleLine = true,
                    enabled = initial == null,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subbrand,
                        onValueChange = { subbrand = it.take(40) },
                        label = { Text("Subbrand") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = divisi,
                        onValueChange = { divisi = it.take(40) },
                        label = { Text("Divisi") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kemasan,
                        onValueChange = { kemasan = it.take(32) },
                        label = { Text("Kemasan") },
                        placeholder = { Text("CAR/12") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it.take(16) },
                        label = { Text("Satuan") },
                        placeholder = { Text("carton") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { raw -> priceText = raw.filter { it.isDigit() }.take(12) },
                    label = { Text("Harga / Karton (Rp, opsional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanCode = pcode.trim().ifBlank {
                        "SKU_" + cleanName.uppercase(Locale.ROOT)
                            .replace(Regex("[^A-Z0-9]+"), "_")
                            .trim('_')
                            .take(24)
                    }
                    onSave(
                        ProductMasterEntity(
                            pcode = cleanCode,
                            productName = cleanName,
                            divisi = divisi.trim().ifBlank { "—" },
                            subbrand = subbrand.trim().ifBlank { "—" },
                            kemasan = kemasan.trim(),
                            unit = unit.trim().ifBlank { "carton" },
                            isiPerCarton = initial?.isiPerCarton ?: 0.0,
                            priceCarton = priceText.toDoubleOrNull() ?: 0.0,
                            sourceFile = initial?.sourceFile?.ifBlank { "Manual" } ?: "Manual",
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("product_manual_save_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
