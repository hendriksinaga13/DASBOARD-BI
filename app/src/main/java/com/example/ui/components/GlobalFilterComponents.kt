package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.FilterDimension
import com.example.domain.FilterDimensionGroup
import com.example.domain.FilterPresetItem
import com.example.domain.FilterScope
import com.example.domain.FilterState
import com.example.domain.FilterStateCodec
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.QuickDateRangePreset
import com.example.domain.RayonAuditReport
import com.example.domain.TransTypeFilter
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

/**
 * Strip Filter Aktif ringkas tepat di bawah TopBar.
 * Menampilkan semua Filter Global + Filter Khusus layar aktif dengan hapus satuan (×).
 */
@Composable
fun ActiveFilterBar(
    filterState: FilterState,
    allMonths: List<String>,
    currentScope: FilterScope?,
    currentLocalFilter: LocalFilterState?,
    activePresetName: String?,
    onOpenGlobalFilter: () -> Unit,
    onOpenMonthPicker: () -> Unit,
    onClearQuery: () -> Unit,
    onClearTransType: () -> Unit,
    onClearDateRange: () -> Unit,
    onOpenGlobalDimension: (FilterDimension) -> Unit,
    onRemoveGlobalDimension: (FilterDimension) -> Unit,
    onOpenLocalDimension: (FilterScope, FilterDimension) -> Unit,
    onRemoveLocalDimension: (FilterScope, FilterDimension) -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val isDateRangeActive = filterState.fromDate.isNotBlank() || filterState.toDate.isNotBlank()
    val hasAny = filterState.activeFilterCount > 0
    if (!hasAny) return

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("active_filter_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!activePresetName.isNullOrBlank()) {
                    ActiveFilterChipPill(
                        label = activePresetName,
                        prefix = "★",
                        containerColor = bi.warningContainer,
                        contentColor = bi.warning,
                        borderColor = bi.warning.copy(alpha = 0.35f),
                        onClick = onOpenGlobalFilter,
                        onRemove = null,
                        testTag = "active_chip_preset"
                    )
                }

                if (isDateRangeActive) {
                    val rangeLabel = FilterStateCodec.formatDateRangeChip(
                        filterState.fromDate,
                        filterState.toDate
                    )
                    ActiveFilterChipPill(
                        label = "Tgl Lintas Periode: $rangeLabel",
                        containerColor = bi.warningContainer,
                        contentColor = bi.warning,
                        borderColor = bi.warning.copy(alpha = 0.38f),
                        onClick = onOpenGlobalFilter,
                        onRemove = onClearDateRange,
                        testTag = "active_chip_daterange"
                    )
                }

                // Tampilkan Salesman paling depan jika aktif
                val selectedSalesmen = filterState.selections[FilterDimension.SALESMAN]
                if (!selectedSalesmen.isNullOrEmpty()) {
                    val summary = FilterStateCodec.summarizeSelection(selectedSalesmen, maxFirstLen = 15)
                    ActiveFilterChipPill(
                        label = "Salesman: $summary",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        onClick = { onOpenGlobalDimension(FilterDimension.SALESMAN) },
                        onRemove = { onRemoveGlobalDimension(FilterDimension.SALESMAN) },
                        testTag = "active_chip_global_${FilterDimension.SALESMAN.key}"
                    )
                }

                if (filterState.query.isNotBlank()) {
                    val clipped = filterState.query.trim().let {
                        if (it.length > 14) it.take(13) + "…" else it
                    }
                    ActiveFilterChipPill(
                        label = "Cari: \"$clipped\"",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                        onClick = onOpenGlobalFilter,
                        onRemove = onClearQuery,
                        testTag = "active_chip_query"
                    )
                }

                if (filterState.transType != TransTypeFilter.ALL) {
                    ActiveFilterChipPill(
                        label = filterState.transType.label,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                        onClick = onOpenGlobalFilter,
                        onRemove = onClearTransType,
                        testTag = "active_chip_transtype"
                    )
                }

                for (dim in FilterDimension.entries) {
                    if (dim == FilterDimension.SALESMAN || dim == FilterDimension.PERIODE || dim == FilterDimension.TANGGAL) continue
                    val selected = filterState.selections[dim]
                    if (selected.isNullOrEmpty()) continue
                    val summary = FilterStateCodec.summarizeSelection(selected, maxFirstLen = 13)
                    ActiveFilterChipPill(
                        label = "${dim.label}: $summary",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                        onClick = { onOpenGlobalDimension(dim) },
                        onRemove = { onRemoveGlobalDimension(dim) },
                        testTag = "active_chip_global_${dim.key}"
                    )
                }
            }

            if (filterState.activeFilterCount > 0) {
                Surface(
                    color = bi.negativeContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onResetAll)
                        .testTag("active_filter_reset_all")
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset semua filter aktif",
                            tint = bi.negative,
                            modifier = Modifier.size(13.dp)
                        )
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
}

@Composable
private fun ActiveFilterChipPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?,
    testTag: String,
    prefix: String? = null
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.75.dp, borderColor),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 30.dp)
                .padding(
                    start = 10.dp,
                    end = if (onRemove != null) 4.dp else 10.dp,
                    top = 3.dp,
                    bottom = 3.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!prefix.isNullOrBlank()) {
                Text(
                    text = prefix,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onRemove != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onRemove)
                        .testTag("${testTag}_remove")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Hapus $label",
                        tint = contentColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

/**
 * Modal Bottom Sheet Filter Global modern terkelompok dengan Kalender Tanggal & Preset Tersimpan.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GlobalFilterBottomSheet(
    filterState: FilterState,
    availableOptions: Map<FilterDimension, List<String>>,
    presets: List<FilterPresetItem>,
    activePresetId: String?,
    filteredRowCount: Int,
    totalRowCount: Int,
    activeOutletCount: Int,
    onQueryChange: (String) -> Unit,
    onDateRangeChange: (String, String) -> Unit,
    onApplyQuickDateRange: (QuickDateRangePreset) -> Unit,
    onTransTypeChange: (TransTypeFilter) -> Unit,
    onOpenDimension: (FilterDimension) -> Unit,
    onRemoveDimension: (FilterDimension) -> Unit,
    onApplyPreset: (FilterPresetItem) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (FilterPresetItem) -> Unit,
    onResetGlobal: () -> Unit,
    rayonAuditReport: RayonAuditReport = RayonAuditReport(),
    onOpenRayonAudit: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val bi = LocalBiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var datePickerTarget by remember { mutableStateOf<String?>(null) } // "FROM" or "TO"

    val availableDays = availableOptions[FilterDimension.TANGGAL].orEmpty()
    val activeQuickDate = remember(filterState.fromDate, filterState.toDate, availableDays) {
        FilterStateCodec.detectActiveQuickDatePreset(
            filterState.fromDate,
            filterState.toDate,
            availableDays
        )
    }

    LockedModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("global_filter_bottom_sheet")
        ) {
            // Sticky Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Filter Global",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (filterState.activeFilterCount > 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${filterState.activeFilterCount} aktif",
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (totalRowCount > 0) {
                            "$filteredRowCount / $totalRowCount transaksi · $activeOutletCount outlet cocok"
                        } else {
                            "Filter terakhir otomatis diingat di database"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (filterState.activeFilterCount > 0) {
                        TextButton(
                            onClick = onResetGlobal,
                            modifier = Modifier.testTag("global_sheet_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Reset")
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup Filter Global"
                        )
                    }
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            // Scrollable Body
            val selectedSalesmen = filterState.selections[FilterDimension.SALESMAN].orEmpty()
            val salesmanOptionsCount = availableOptions[FilterDimension.SALESMAN]?.size ?: 0
            val isDateRangeActive = filterState.fromDate.isNotBlank() || filterState.toDate.isNotBlank()
            val advancedActiveCount = remember(filterState) {
                var count = 0
                if (filterState.fromDate.isNotBlank() || filterState.toDate.isNotBlank()) count++
                count += filterState.selections.count { (dim, values) ->
                    dim != FilterDimension.SALESMAN &&
                        dim != FilterDimension.PERIODE &&
                        dim != FilterDimension.TANGGAL &&
                        values.isNotEmpty()
                }
                count
            }
            var showAdvanced by remember { mutableStateOf(false) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. PRIMARY: Salesman Front & Center
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "FILTER UTAMA · SALESMAN",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val salesmanActive = selectedSalesmen.isNotEmpty()
                    Surface(
                        color = if (salesmanActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            width = if (salesmanActive) 1.25.dp else 1.dp,
                            color = if (salesmanActive) MaterialTheme.colorScheme.primary else bi.borderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(enabled = salesmanOptionsCount > 0 || salesmanActive) {
                                onOpenDimension(FilterDimension.SALESMAN)
                            }
                            .testTag("global_dim_chip_${FilterDimension.SALESMAN.key}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = if (salesmanActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "Pilih Salesman",
                                        tint = if (salesmanActive) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (salesmanActive) {
                                        FilterStateCodec.summarizeSelection(selectedSalesmen, maxFirstLen = 24)
                                    } else {
                                        "Semua Salesman"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (salesmanActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (salesmanActive) {
                                        "${selectedSalesmen.size} salesman dipilih · ketuk untuk ubah"
                                    } else {
                                        "$salesmanOptionsCount salesman tersedia · ketuk untuk pilih"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (salesmanActive) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable { onRemoveDimension(FilterDimension.SALESMAN) }
                                        .testTag("global_salesman_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Hapus filter Salesman",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // 2. Search & Transaction Type
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PENCARIAN & JENIS TRANSAKSI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = filterState.query,
                        onValueChange = onQueryChange,
                        placeholder = {
                            Text(
                                text = "Cari outlet, rayon, produk, faktur, salesman…",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Cari",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (filterState.query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Hapus pencarian",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("global_search_input")
                    )

                    SegmentedSelector(
                        options = TransTypeFilter.entries,
                        selected = filterState.transType,
                        labelOf = { it.label },
                        onSelect = onTransTypeChange
                    )
                }

                // 3. Compact Saved Presets (inline bar; chips only shown when saved presets exist)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bookmark,
                                contentDescription = null,
                                tint = bi.warning,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (presets.isEmpty()) "PRESET CEPAT" else "PRESET TERSIMPAN (${presets.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showSavePresetDialog = true }
                                .testTag("open_save_preset_dialog")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Simpan Saat Ini",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (presets.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEach { preset ->
                                val selected = preset.id == activePresetId
                                Surface(
                                    color = if (selected) bi.warningContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        width = if (selected) 1.25.dp else 1.dp,
                                        color = if (selected) bi.warning else bi.borderSubtle
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onApplyPreset(preset) }
                                        .testTag("filter_preset_chip_${preset.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .padding(start = 11.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = preset.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (selected) bi.warning else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Surface(
                                            color = if (selected) {
                                                bi.warning.copy(alpha = 0.18f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = "${preset.activeCount}",
                                                fontFamily = JetBrainsMono,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) bi.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .clickable { onDeletePreset(preset) }
                                                .testTag("delete_preset_${preset.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Hapus preset ${preset.name}",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Collapsible "Filter Lanjutan" Accordion (Cross-Period Date Range + Secondary Dimensions)
                Surface(
                    color = if (advancedActiveCount > 0) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (advancedActiveCount > 0) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                        } else {
                            bi.borderSubtle
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable { showAdvanced = !showAdvanced }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("global_filter_advanced_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Filter Lanjutan",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (advancedActiveCount > 0) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = "$advancedActiveCount aktif",
                                                fontFamily = JetBrainsMono,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "Rentang Tanggal Lintas Periode, Rayon, Divisi, Produk, Channel & lainnya",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showAdvanced) "Tutup Filter Lanjutan" else "Buka Filter Lanjutan",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = showAdvanced) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HorizontalDivider(color = bi.borderSubtle)

                                // 4a. Cross-Period Date Range (for NPL / Programs spanning periods)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DateRange,
                                                contentDescription = null,
                                                tint = if (isDateRangeActive) bi.warning else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "RENTANG TANGGAL LINTAS PERIODE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isDateRangeActive) {
                                            Text(
                                                text = "Hapus Tanggal",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = bi.negative,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable { onDateRangeChange("", "") }
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Untuk pantau NPL atau program lintas periode. Saat aktif, Bar Periode di atas tidak membatasi rentang tanggal ini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        QuickDateRangePreset.entries.forEach { preset ->
                                            val selected = activeQuickDate == preset
                                            FilterChip(
                                                selected = selected,
                                                onClick = { onApplyQuickDateRange(preset) },
                                                label = {
                                                    Text(
                                                        text = preset.label,
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = bi.warningContainer,
                                                    selectedLabelColor = bi.warning
                                                ),
                                                modifier = Modifier.testTag("quick_date_${preset.name.lowercase()}")
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        DatePickerTriggerCard(
                                            label = "Dari Tanggal",
                                            isoDate = filterState.fromDate,
                                            onClick = { datePickerTarget = "FROM" },
                                            onClear = if (filterState.fromDate.isNotBlank()) {
                                                { onDateRangeChange("", filterState.toDate) }
                                            } else null,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("date_picker_from_card")
                                        )
                                        DatePickerTriggerCard(
                                            label = "Sampai Tanggal",
                                            isoDate = filterState.toDate,
                                            onClick = { datePickerTarget = "TO" },
                                            onClear = if (filterState.toDate.isNotBlank()) {
                                                { onDateRangeChange(filterState.fromDate, "") }
                                            } else null,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("date_picker_to_card")
                                        )
                                    }
                                }

                                // 4b. Rayon Audit compact banner
                                if (rayonAuditReport.totalTxCount > 0 || rayonAuditReport.totalMasterCount > 0) {
                                    val hasFindings = rayonAuditReport.totalFindingsBadgeCount > 0
                                    val badgeColor = when {
                                        rayonAuditReport.healthScorePct >= 95.0 && !hasFindings -> bi.positive
                                        rayonAuditReport.healthScorePct >= 80.0 -> bi.warning
                                        else -> bi.negative
                                    }
                                    val badgeBg = when {
                                        rayonAuditReport.healthScorePct >= 95.0 && !hasFindings -> bi.positiveContainer
                                        rayonAuditReport.healthScorePct >= 80.0 -> bi.warningContainer
                                        else -> bi.negativeContainer
                                    }
                                    Surface(
                                        color = badgeBg.copy(alpha = 0.55f),
                                        shape = MaterialTheme.shapes.medium,
                                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.medium)
                                            .clickable { onOpenRayonAudit() }
                                            .testTag("open_rayon_audit_from_filter")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.FactCheck,
                                                contentDescription = null,
                                                tint = badgeColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Audit Rayon · ${rayonAuditReport.canonicalRayonCount} Rayon · Skor ${M245Formatters.pct(rayonAuditReport.healthScorePct)}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val detailText = buildString {
                                                    if (rayonAuditReport.totalFallbackCount > 0) {
                                                        append("${rayonAuditReport.totalFallbackCount} fallback otomatis")
                                                    }
                                                    if (rayonAuditReport.totalFindingsBadgeCount > 0) {
                                                        if (isNotEmpty()) append(" · ")
                                                        append("${rayonAuditReport.totalFindingsBadgeCount} temuan")
                                                    }
                                                    if (isEmpty()) {
                                                        append("Semua transaksi & outlet sudah konsisten")
                                                    }
                                                }
                                                Text(
                                                    text = detailText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(999.dp),
                                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                                            ) {
                                                Text(
                                                    text = "Audit",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeColor,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // 4c. Secondary Dimension Groups
                                FilterDimensionGroup.entries.forEach { group ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = MaterialTheme.shapes.medium,
                                        border = BorderStroke(1.dp, bi.borderSubtle),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = group.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                group.dimensions.forEach { dim ->
                                                    val optionsCount = availableOptions[dim]?.size ?: 0
                                                    val selectedSet = filterState.selections[dim].orEmpty()
                                                    val isActive = selectedSet.isNotEmpty()
                                                    val labelText = if (isActive) {
                                                        "${dim.label}: ${FilterStateCodec.summarizeSelection(selectedSet, 12)}"
                                                    } else {
                                                        dim.label
                                                    }
                                                    FilterChip(
                                                        selected = isActive,
                                                        onClick = { onOpenDimension(dim) },
                                                        enabled = optionsCount > 0 || isActive,
                                                        label = {
                                                            Text(
                                                                text = labelText,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        },
                                                        trailingIcon = if (isActive) {
                                                            {
                                                                Box(
                                                                    contentAlignment = Alignment.Center,
                                                                    modifier = Modifier
                                                                        .size(20.dp)
                                                                        .clip(CircleShape)
                                                                        .clickable { onRemoveDimension(dim) }
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.Close,
                                                                        contentDescription = "Hapus ${dim.label}",
                                                                        modifier = Modifier.size(13.dp)
                                                                    )
                                                                }
                                                            }
                                                        } else null,
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                                            selectedTrailingIconColor = MaterialTheme.colorScheme.primary
                                                        ),
                                                        modifier = Modifier.testTag("global_dim_chip_${dim.key}")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            // Sticky Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showSavePresetDialog = true },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("footer_save_preset_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan Preset", maxLines = 1)
                }

                Button(
                    onClick = onDismiss,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("footer_apply_filter_button")
                ) {
                    Text(
                        text = if (filterState.activeFilterCount > 0) {
                            "Terapkan (${filterState.activeFilterCount})"
                        } else {
                            "Terapkan & Tutup"
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (showSavePresetDialog) {
        SaveFilterPresetDialog(
            filterState = filterState,
            onSave = { name ->
                onSavePreset(name)
                showSavePresetDialog = false
            },
            onDismiss = { showSavePresetDialog = false }
        )
    }

    val activeTarget = datePickerTarget
    if (activeTarget != null) {
        val currentIso = if (activeTarget == "FROM") filterState.fromDate else filterState.toDate
        val fallbackIso = availableDays.maxOrNull().orEmpty()
        val initialMillis = FilterStateCodec.isoToUtcMillis(currentIso)
            ?: FilterStateCodec.isoToUtcMillis(fallbackIso)
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

        DatePickerDialog(
            onDismissRequest = { datePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedMillis = pickerState.selectedDateMillis
                        if (pickedMillis != null) {
                            val pickedIso = FilterStateCodec.utcMillisToIso(pickedMillis)
                            if (activeTarget == "FROM") {
                                onDateRangeChange(pickedIso, filterState.toDate)
                            } else {
                                onDateRangeChange(filterState.fromDate, pickedIso)
                            }
                        }
                        datePickerTarget = null
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerTarget = null }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun DatePickerTriggerCard(
    label: String,
    isoDate: String,
    onClick: () -> Unit,
    onClear: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val hasDate = isoDate.isNotBlank()
    Surface(
        color = if (hasDate) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasDate) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else bi.borderSubtle
        ),
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = if (hasDate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (hasDate) isoDate else "Pilih tgl",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMono,
                        fontWeight = if (hasDate) FontWeight.Bold else FontWeight.Normal,
                        color = if (hasDate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            if (onClear != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClear)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Hapus $label",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveFilterPresetDialog(
    filterState: FilterState,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val suggestedName = remember(filterState) {
        val parts = mutableListOf<String>()
        filterState.selections[FilterDimension.RAYON]?.firstOrNull()?.let { parts.add(it) }
        filterState.selections[FilterDimension.SALES_TEAM]?.firstOrNull()?.let { parts.add(it) }
        filterState.selections[FilterDimension.SALESMAN]?.firstOrNull()?.let { parts.add(it) }
        filterState.selections[FilterDimension.CHANNEL]?.firstOrNull()?.let { parts.add(it) }
        filterState.selections[FilterDimension.DIVISI]?.firstOrNull()?.let { parts.add(it) }
        if (parts.isEmpty() && filterState.transType != TransTypeFilter.ALL) {
            parts.add(filterState.transType.label)
        }
        parts.take(2).joinToString(" · ")
    }
    var presetName by remember(suggestedName) { mutableStateOf(suggestedName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Simpan Preset Filter",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Simpan kombinasi Filter Global saat ini (${filterState.activeFilterCount} kriteria aktif) agar dapat diterapkan ulang dengan 1 ketuk.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Nama Preset") },
                    placeholder = { Text("Contoh: Medan GT · Fokus") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_preset_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(presetName) },
                enabled = presetName.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_save_preset_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
