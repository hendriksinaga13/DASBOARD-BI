package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.StockCardEntity
import com.example.domain.M245Formatters
import com.example.domain.StockCardEngine
import com.example.domain.StockCardItem
import com.example.domain.StockCardKpiSummary
import com.example.ui.components.LazyLoadMoreFooter
import com.example.ui.components.loadDailyActivityBitmapState
import com.example.ui.components.rememberAutoInfiniteScroll
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.io.File
import java.util.Locale

private enum class StockCardFilterMode(val label: String) {
    ALL("Semua"),
    TODAY("Hari Ini"),
    HAS_OOS("Ada Stok 0 (OOS)")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StockCardScreen(
    cards: List<StockCardEntity>,
    summary: StockCardKpiSummary,
    isExporting: Boolean,
    onCreateCard: () -> Unit,
    onEditCard: (StockCardEntity) -> Unit,
    onDeleteCard: (StockCardEntity) -> Unit,
    onExportWhatsApp: (StockCardEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(StockCardFilterMode.ALL) }
    var confirmDeleteTarget by remember { mutableStateOf<StockCardEntity?>(null) }

    val todayIso = remember { StockCardEngine.todayIso() }
    val filteredCards = remember(cards, searchQuery, filterMode, todayIso) {
        val term = searchQuery.trim().lowercase(Locale.ROOT)
        cards.filter { card ->
            val items = StockCardEngine.parseItems(card.itemsJson)
            val matchesMode = when (filterMode) {
                StockCardFilterMode.ALL -> true
                StockCardFilterMode.TODAY -> card.visitDate == todayIso
                StockCardFilterMode.HAS_OOS -> items.any { it.isOos }
            }
            val matchesSearch = term.isEmpty() ||
                card.outletName.lowercase(Locale.ROOT).contains(term) ||
                card.outletType.lowercase(Locale.ROOT).contains(term) ||
                card.salesman.lowercase(Locale.ROOT).contains(term) ||
                card.rayon.lowercase(Locale.ROOT).contains(term) ||
                items.any { it.productName.lowercase(Locale.ROOT).contains(term) }
            matchesMode && matchesSearch
        }
    }

    val listState = rememberLazyListState()
    val paging = rememberAutoInfiniteScroll(
        listState = listState,
        totalCount = filteredCards.size,
        resetKey = Triple(filterMode, searchQuery, filteredCards.size),
        initialPageSize = 30,
        pageSize = 30
    )
    val visibleCards = remember(filteredCards, paging.visibleCount) {
        filteredCards.take(paging.visibleCount)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("stock_card_screen_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header banner
        item(key = "stock_card_header") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, bi.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = bi.infoContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Inventory,
                                    contentDescription = null,
                                    tint = bi.info,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kartu Stok & Saran Order",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Nama & tipe outlet, foto confident + GPS, stok, saran order & export foto WA",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onCreateCard,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("stock_card_add_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buat Kartu Stok Baru")
                    }

                    // 4-Metric KPI Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StockKpiTile(
                            label = "Kartu",
                            value = summary.totalCards.toString(),
                            sub = "${summary.todayCards} hr ini",
                            accent = MaterialTheme.colorScheme.primary,
                            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.weight(1f)
                        )
                        StockKpiTile(
                            label = "Total Stok",
                            value = StockCardEngine.formatQty(summary.totalCurrentStock),
                            sub = "${summary.totalSkuRows} SKU",
                            accent = MaterialTheme.colorScheme.onSurface,
                            container = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.weight(1f)
                        )
                        StockKpiTile(
                            label = "Saran",
                            value = StockCardEngine.formatQty(summary.totalSuggestedOrder),
                            sub = "${summary.oosCount} OOS",
                            accent = bi.warning,
                            container = bi.warningContainer.copy(alpha = 0.65f),
                            modifier = Modifier.weight(1f)
                        )
                        StockKpiTile(
                            label = "Order",
                            value = StockCardEngine.formatQty(summary.totalActualOrder),
                            sub = "${summary.gpsVerifiedCount} GPS",
                            accent = bi.positive,
                            container = bi.positiveContainer.copy(alpha = 0.65f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Search & Filter Bar
        item(key = "stock_card_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama outlet, tipe, salesman, atau SKU…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Hapus pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_card_search_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StockCardFilterMode.entries.forEach { mode ->
                        FilterChip(
                            selected = filterMode == mode,
                            onClick = { filterMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("stock_card_filter_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (filteredCards.isEmpty()) {
            item(key = "stock_card_empty") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (cards.isEmpty()) "Belum Ada Kartu Stok" else "Tidak Ada Hasil yang Cocok",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (cards.isEmpty()) {
                                "Catat stok toko, ambil Foto Confident berstempel GPS, lalu kirim tabel Kartu Stok langsung ke WhatsApp."
                            } else {
                                "Coba ubah kata kunci pencarian atau pilih filter Semua."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(visibleCards, key = { it.id }) { card ->
                StockCardEntryCard(
                    card = card,
                    isExporting = isExporting,
                    onExportWhatsApp = { onExportWhatsApp(card) },
                    onEdit = { onEditCard(card) },
                    onDelete = { confirmDeleteTarget = card }
                )
            }
            item(key = "stock_card_load_more") {
                LazyLoadMoreFooter(
                    loadedCount = visibleCards.size,
                    totalCount = filteredCards.size,
                    isLoadingMore = paging.isLoadingMore,
                    itemLabel = "kartu stok"
                )
            }
        }

        item(key = "stock_card_bottom_spacer") {
            Spacer(modifier = Modifier.height(72.dp))
        }
    }

    confirmDeleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteTarget = null },
            title = { Text("Hapus Kartu Stok?") },
            text = {
                Text("Kartu stok untuk ${target.outletName} (${M245Formatters.fmtDateId(target.visitDate)}) beserta fotonya akan dihapus permanen.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteTarget = null
                        onDeleteCard(target)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteTarget = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun StockKpiTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StockCardEntryCard(
    card: StockCardEntity,
    isExporting: Boolean,
    onExportWhatsApp: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val bi = LocalBiColors.current
    val items = remember(card.itemsJson) { StockCardEngine.parseItems(card.itemsJson) }
    val photos = remember(card.photoPathsJson, card.photoMetaJson) {
        StockCardEngine.resolvePhotoMeta(card).filter { it.path.isNotBlank() && File(it.path).exists() }
    }
    val hasGps = (card.gpsLat != null && card.gpsLng != null) || photos.any { it.hasGps }
    val totalStok = remember(items) { items.sumOf { it.currentStock } }
    val totalSaran = remember(items) { items.sumOf { it.suggestedOrder } }
    val totalOrder = remember(items) { items.sumOf { it.actualOrder } }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, bi.borderSubtle),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stock_card_item_${card.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Outlet Name + Tipe + GPS badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (card.outletType.isNotBlank() && card.outletType != "—") {
                            Surface(color = bi.infoContainer, shape = CircleShape) {
                                Text(
                                    text = card.outletType,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = bi.info,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (hasGps) {
                            Surface(color = bi.positiveContainer, shape = CircleShape) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = null,
                                        tint = bi.positive,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "GPS Valid",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = bi.positive
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = card.outletName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(M245Formatters.fmtDateId(card.visitDate))
                            if (card.visitTime.isNotBlank()) append(" • ${card.visitTime}")
                            if (card.salesman.isNotBlank() && card.salesman != "—") append(" · ${card.salesman}")
                            if (card.rayon.isNotBlank() && card.rayon != "—") append(" · ${card.rayon}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (card.gpsAddress.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = bi.positive,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = card.gpsAddress,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stock_card_edit_${card.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit kartu stok",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stock_card_delete_${card.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus kartu stok",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Foto Confident Strip
            if (photos.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(photos, key = { it.path }) { meta ->
                        val bmp by loadDailyActivityBitmapState(meta.path, maxDim = 256)
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            val img = bmp
                            if (img != null) {
                                Image(
                                    bitmap = img,
                                    contentDescription = "Foto confident stok",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (meta.hasGps) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.68f),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(3.dp)
                                ) {
                                    Text(
                                        text = "GPS",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF6EE7B7),
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Compact Preview Table
            if (items.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.75.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Produk / SKU (${items.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Stok",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(46.dp)
                            )
                            Text(
                                text = "Saran",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(50.dp)
                            )
                            Text(
                                text = "Order",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(50.dp)
                            )
                        }
                        items.forEachIndexed { idx, row ->
                            val curDiv = StockCardEngine.shortDivisionLabel(row.divisi)
                            val prevDiv = if (idx > 0) StockCardEngine.shortDivisionLabel(items[idx - 1].divisi) else curDiv
                            if (idx > 0) {
                                val isDivBoundary = curDiv.isNotEmpty() && curDiv != prevDiv
                                HorizontalDivider(
                                    thickness = if (isDivBoundary) 1.dp else 0.5.dp,
                                    color = if (isDivBoundary) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                    } else {
                                        bi.borderSubtle.copy(alpha = 0.6f)
                                    }
                                )
                            }
                            StockPreviewTableRow(index = idx + 1, row = row)
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = bi.borderSubtle)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TOTAL",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = StockCardEngine.formatQty(totalStok),
                                fontFamily = JetBrainsMono,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(46.dp)
                            )
                            Text(
                                text = StockCardEngine.formatQty(totalSaran),
                                fontFamily = JetBrainsMono,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = bi.warning,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(50.dp)
                            )
                            Text(
                                text = StockCardEngine.formatQty(totalOrder),
                                fontFamily = JetBrainsMono,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = bi.positive,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(50.dp)
                            )
                        }
                    }
                }
            }

            if (card.notes.isNotBlank()) {
                Text(
                    text = "Catatan: ${card.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Export Table to WhatsApp Photo Button
            Button(
                onClick = onExportWhatsApp,
                enabled = !isExporting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("stock_card_export_wa_${card.id}")
            ) {
                if (isExporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Menyiapkan Foto Tabel WA…")
                } else {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Tabel ke Foto WA")
                }
            }
        }
    }
}

@Composable
private fun StockPreviewTableRow(index: Int, row: StockCardItem) {
    val bi = LocalBiColors.current
    val divLabel = remember(row.divisi) { StockCardEngine.shortDivisionLabel(row.divisi) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$index.",
            fontFamily = JetBrainsMono,
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(24.dp)
        )
        if (divLabel.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
                shape = RoundedCornerShape(5.dp),
                modifier = Modifier.padding(end = 6.dp)
            ) {
                Text(
                    text = divLabel,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
        Text(
            text = row.productName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = StockCardEngine.formatQty(row.currentStock),
            fontFamily = JetBrainsMono,
            fontSize = 11.5.sp,
            fontWeight = if (row.isOos) FontWeight.Bold else FontWeight.Medium,
            color = if (row.isOos) bi.negative else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.width(46.dp)
        )
        Text(
            text = StockCardEngine.formatQty(row.suggestedOrder),
            fontFamily = JetBrainsMono,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = bi.warning,
            textAlign = TextAlign.End,
            modifier = Modifier.width(50.dp)
        )
        Text(
            text = StockCardEngine.formatQty(row.actualOrder),
            fontFamily = JetBrainsMono,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (row.actualOrder > 0.0) bi.positive else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(50.dp)
        )
    }
}
