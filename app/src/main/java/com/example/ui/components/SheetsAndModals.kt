package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.AppThemeMode
import com.example.domain.EntityDetail
import com.example.domain.FilterDimension
import com.example.domain.FilterState
import com.example.domain.M245Formatters
import com.example.domain.TransTypeFilter
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

@Composable
fun GlobalFilterPanel(
    filterState: FilterState,
    availableOptions: Map<FilterDimension, List<String>>,
    onQueryChange: (String) -> Unit,
    onDateRangeChange: (String, String) -> Unit,
    onTransTypeChange: (TransTypeFilter) -> Unit,
    onOpenDimension: (FilterDimension) -> Unit,
    onResetFilters: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = filterState.query,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = "Cari outlet, produk, faktur, salesman…",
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
                        .weight(1f)
                        .testTag("global_search_input")
                )

                if (filterState.activeFilterCount > 0) {
                    TextButton(
                        onClick = onResetFilters,
                        modifier = Modifier.testTag("reset_filters_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SegmentedSelector(
                    options = TransTypeFilter.entries,
                    selected = filterState.transType,
                    labelOf = { it.label },
                    onSelect = onTransTypeChange
                )

                OutlinedTextField(
                    value = filterState.fromDate,
                    onValueChange = { onDateRangeChange(it, filterState.toDate) },
                    label = { Text("Dari (YYYY-MM-DD)", fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.width(148.dp)
                )

                OutlinedTextField(
                    value = filterState.toDate,
                    onValueChange = { onDateRangeChange(filterState.fromDate, it) },
                    label = { Text("Sampai (YYYY-MM-DD)", fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.width(148.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (dim in FilterDimension.entries) {
                    val optionsCount = availableOptions[dim]?.size ?: 0
                    val selectedCount = filterState.selections[dim]?.size ?: 0
                    val isActive = selectedCount > 0
                    FilterChip(
                        selected = isActive,
                        onClick = { onOpenDimension(dim) },
                        enabled = optionsCount > 0 || isActive,
                        label = {
                            Text(
                                text = if (isActive) "${dim.label} ($selectedCount)" else dim.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DimensionMultiSelectSheet(
    dimension: FilterDimension,
    options: List<String>,
    initialSelected: Set<String>,
    onApply: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    scopeLabel: String? = null
) {
    var search by remember(dimension) { mutableStateOf("") }
    var draft by remember(dimension, initialSelected) { mutableStateOf(initialSelected) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filteredOptions = remember(options, search) {
        if (search.isBlank()) options
        else options.filter { it.contains(search.trim(), ignoreCase = true) }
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
                    Text(
                        text = if (scopeLabel != null) {
                            "Filter Khusus $scopeLabel · ${dimension.label}"
                        } else {
                            "Filter Global · ${dimension.label}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${draft.size} dipilih dari ${options.size} opsi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { draft = filteredOptions.toSet() }) {
                        Text("Semua")
                    }
                    TextButton(onClick = { draft = emptySet() }) {
                        Text("Reset")
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dimension_filter_close_button")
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
                placeholder = { Text("Cari ${dimension.label.lowercase()}…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            val dimListState = rememberLazyListState()
            val dimPaging = rememberAutoInfiniteScroll(
                listState = dimListState,
                totalCount = filteredOptions.size,
                resetKey = Triple(dimension, search, filteredOptions.size),
                initialPageSize = 50,
                pageSize = 50
            )
            val visibleOptions = remember(filteredOptions, dimPaging.visibleCount) {
                filteredOptions.take(dimPaging.visibleCount)
            }

            LazyColumn(
                state = dimListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
            ) {
                items(visibleOptions, key = { it }) { opt ->
                    val checked = draft.contains(opt)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                draft = if (checked) draft - opt else draft + opt
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                draft = if (isChecked) draft + opt else draft - opt
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = opt,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item(key = "dim_picker_load_more") {
                    LazyLoadMoreFooter(
                        loadedCount = visibleOptions.size,
                        totalCount = filteredOptions.size,
                        isLoadingMore = dimPaging.isLoadingMore,
                        itemLabel = "opsi"
                    )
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
                        .testTag("cancel_dimension_filter_button")
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = { onApply(draft) },
                    modifier = Modifier
                        .weight(0.6f)
                        .height(48.dp)
                        .testTag("apply_dimension_filter_button")
                ) {
                    Text("Terapkan (${draft.size})")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthPickerDialog(
    allMonths: List<String>,
    selectedMonths: Set<String>,
    onApply: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val reversedMonths = remember(allMonths) { allMonths.reversed() }
    var draft by remember(selectedMonths) { mutableStateOf(selectedMonths) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pilih Bulan / Periode")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1 to "1 Bln", 3 to "3 Bln", 6 to "6 Bln", 12 to "12 Bln").forEach { (n, lbl) ->
                        OutlinedButton(
                            onClick = { draft = reversedMonths.take(n).toSet() },
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(lbl, fontSize = 11.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = { draft = reversedMonths.toSet() },
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Semua", fontSize = 11.sp)
                    }
                    TextButton(
                        onClick = { draft = emptySet() },
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Kosongkan", fontSize = 11.sp)
                    }
                }

                HorizontalDivider()

                LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                    items(reversedMonths) { m ->
                        val isChecked = draft.contains(m)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    draft = if (isChecked) draft - m else draft + m
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    draft = if (checked) draft + m else draft - m
                                }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = M245Formatters.formatMonthLabel(m),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Text(
                    text = "${draft.size} periode dipilih",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(draft) },
                enabled = draft.isNotEmpty()
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionsSheet(
    hasData: Boolean,
    fileCount: Int = 0,
    surveyCount: Int = 0,
    insightActiveCount: Int = 0,
    insightCriticalCount: Int = 0,
    rayonAuditIssueCount: Int = 0,
    rayonHealthPct: Double = 100.0,
    dailyActivityTodayCount: Int = 0,
    stockCardTodayCount: Int = 0,
    productMasterCount: Int = 0,
    hkSummaryLabel: String,
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onOpenShareReport: () -> Unit,
    onOpenRayonAudit: () -> Unit = {},
    onNavigateDailyActivity: () -> Unit = {},
    onNavigateStockCard: () -> Unit = {},
    onImportProducts: () -> Unit = {},
    onNavigateInsight: () -> Unit,
    onNavigateSurvey: () -> Unit,
    onOpenImportDb: () -> Unit,
    onExportDatabaseBackup: () -> Unit,
    onNavigateData: () -> Unit,
    onExportTransactions: () -> Unit,
    onResetFilters: () -> Unit,
    onNavigateSettings: () -> Unit,
    onResetDatabase: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmResetDb by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bi = LocalBiColors.current

    LockedModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.GridView,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.menu_sheet_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.menu_sheet_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("quick_actions_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Category 1: Laporan & Navigasi
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuCategoryLabel(text = "LAPORAN & NAVIGASI")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MenuActionTile(
                            title = "Insight Cerdas",
                            subtitle = "Risiko, peluang & aksi",
                            icon = Icons.Default.AutoAwesome,
                            iconTint = if (insightCriticalCount > 0) bi.negative else MaterialTheme.colorScheme.primary,
                            iconContainer = if (insightCriticalCount > 0) bi.negativeContainer else MaterialTheme.colorScheme.primaryContainer,
                            badgeText = when {
                                insightCriticalCount > 0 -> "$insightCriticalCount kritis"
                                insightActiveCount > 0 -> "$insightActiveCount aktif"
                                else -> "Offline"
                            },
                            onClick = {
                                onDismiss()
                                onNavigateInsight()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_insight")
                        )
                        MenuActionTile(
                            title = "Survey Kompetitor",
                            subtitle = "Harga, promo & foto",
                            icon = Icons.Default.FactCheck,
                            iconTint = bi.purple,
                            iconContainer = bi.purpleContainer,
                            badgeText = if (surveyCount > 0) "$surveyCount data" else null,
                            onClick = {
                                onDismiss()
                                onNavigateSurvey()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_competitor_survey")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MenuActionTile(
                            title = "Share Report",
                            subtitle = "WA · PDF · PNG · CSV",
                            icon = Icons.Default.Share,
                            enabled = hasData,
                            isPrimary = true,
                            onClick = {
                                onDismiss()
                                onOpenShareReport()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_share_report")
                        )
                        MenuActionTile(
                            title = "Kelola Data",
                            subtitle = "Impor LBP & DMP",
                            icon = Icons.Default.UploadFile,
                            badgeText = if (fileCount > 0) "$fileCount file" else null,
                            onClick = {
                                onDismiss()
                                onNavigateData()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_manage_data")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MenuActionTile(
                            title = "Pengaturan",
                            subtitle = "6 modul komersial",
                            icon = Icons.Default.Tune,
                            onClick = {
                                onDismiss()
                                onNavigateSettings()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_settings")
                        )
                        MenuActionTile(
                            title = "Ekspor CSV",
                            subtitle = "Transaksi terfilter",
                            icon = Icons.Default.Download,
                            enabled = hasData,
                            onClick = {
                                onDismiss()
                                onExportTransactions()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_export_csv")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MenuActionTile(
                            title = stringResource(R.string.daily_activity_title),
                            subtitle = "Data, Training, SPV & Tagih",
                            icon = Icons.Default.AssignmentTurnedIn,
                            iconTint = MaterialTheme.colorScheme.primary,
                            iconContainer = MaterialTheme.colorScheme.primaryContainer,
                            badgeText = if (dailyActivityTodayCount > 0) "$dailyActivityTodayCount hari ini" else "Catat",
                            onClick = {
                                onDismiss()
                                onNavigateDailyActivity()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_daily_activity")
                        )
                        MenuActionTile(
                            title = stringResource(R.string.rayon_audit_title),
                            subtitle = "Fallback DMP & alias DB",
                            icon = Icons.Default.VerifiedUser,
                            iconTint = if (rayonAuditIssueCount > 0) bi.warning else bi.positive,
                            iconContainer = if (rayonAuditIssueCount > 0) bi.warningContainer else bi.positiveContainer,
                            badgeText = when {
                                !hasData -> "Siap"
                                rayonAuditIssueCount > 0 -> "$rayonAuditIssueCount temuan"
                                else -> "Skor ${M245Formatters.pct(rayonHealthPct)}"
                            },
                            onClick = {
                                onDismiss()
                                onOpenRayonAudit()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_rayon_audit")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MenuActionTile(
                            title = stringResource(R.string.tab_stock_card),
                            subtitle = "Stok, saran & foto WA",
                            icon = Icons.Default.FactCheck,
                            iconTint = bi.info,
                            iconContainer = bi.infoContainer,
                            badgeText = if (stockCardTodayCount > 0) "$stockCardTodayCount hari ini" else "Catat",
                            onClick = {
                                onDismiss()
                                onNavigateStockCard()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_stock_card")
                        )
                        MenuActionTile(
                            title = "Impor Produk",
                            subtitle = "Master SKU .xlsx / .csv",
                            icon = Icons.Default.UploadFile,
                            iconTint = bi.positive,
                            iconContainer = bi.positiveContainer,
                            badgeText = if (productMasterCount > 0) "$productMasterCount SKU" else "Impor",
                            onClick = {
                                onDismiss()
                                onImportProducts()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_import_products")
                        )
                    }
                }

                // Category 2: Database Offline (2-Column Grid)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuCategoryLabel(text = "DATABASE OFFLINE")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MenuActionTile(
                            title = "Impor DB",
                            subtitle = ".db · .sqlite · .json",
                            icon = Icons.Default.Storage,
                            iconTint = bi.info,
                            iconContainer = bi.infoContainer,
                            onClick = {
                                onDismiss()
                                onOpenImportDb()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_import_db")
                        )
                        MenuActionTile(
                            title = "Backup DB",
                            subtitle = "Ekspor file .db utuh",
                            icon = Icons.Default.Backup,
                            iconTint = bi.positive,
                            iconContainer = bi.positiveContainer,
                            enabled = hasData,
                            onClick = {
                                onDismiss()
                                onExportDatabaseBackup()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_backup_db")
                        )
                    }
                }

                // Category 3: Tampilan & Kalender HK
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuCategoryLabel(text = "TAMPILAN & KALENDER HK")
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.75.dp, bi.borderSubtle.copy(alpha = 0.8f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Mode Tema Aplikasi",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                ThemeModeSelector(
                                    selected = themeMode,
                                    onSelect = onSelectThemeMode
                                )
                            }

                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = bi.borderSubtle.copy(alpha = 0.75f)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarMonth,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Kalender HK Bersama",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = hkSummaryLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onNavigateSettings()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("quick_actions_open_hk_settings")
                                ) {
                                    Text("Atur")
                                }
                            }
                        }
                    }
                }

                // Category 4: Pemeliharaan & Reset
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuCategoryLabel(text = "PEMELIHARAAN & RESET")
                    if (!confirmResetDb) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MenuActionTile(
                                title = "Reset Filter",
                                subtitle = "Bersihkan filter aktif",
                                icon = Icons.Default.RestartAlt,
                                enabled = hasData,
                                onClick = {
                                    onDismiss()
                                    onResetFilters()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_reset_filter")
                            )
                            MenuActionTile(
                                title = "Reset DB",
                                subtitle = "Hapus data lokal HP",
                                icon = Icons.Default.DeleteForever,
                                isDestructive = true,
                                onClick = { confirmResetDb = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_reset_db")
                            )
                        }
                    } else {
                        Surface(
                            color = bi.negativeContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, bi.negative.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Konfirmasi Hapus Database Lokal",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = bi.negative
                                )
                                Text(
                                    text = "Seluruh transaksi, master outlet, dan riwayat file di perangkat ini akan dihapus permanen.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { confirmResetDb = false },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("quick_action_cancel_reset_db")
                                    ) {
                                        Text("Batal")
                                    }
                                    Button(
                                        onClick = {
                                            onResetDatabase()
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = bi.negative
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("quick_action_confirm_reset_db")
                                    ) {
                                        Text("Hapus Total")
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun MenuCategoryLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 2.dp)
    )
}

@Composable
private fun MenuActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = false,
    isDestructive: Boolean = false,
    badgeText: String? = null,
    iconTint: Color? = null,
    iconContainer: Color? = null
) {
    val bi = LocalBiColors.current

    val cardColor = when {
        isPrimary && enabled -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        isDestructive -> bi.negativeContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
    }
    val borderColor = when {
        isPrimary && enabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        isDestructive -> bi.negative.copy(alpha = 0.28f)
        else -> bi.borderSubtle.copy(alpha = 0.85f)
    }
    val resolvedIconBg = when {
        iconContainer != null -> iconContainer
        isPrimary && enabled -> MaterialTheme.colorScheme.primary
        isDestructive -> bi.negativeContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val resolvedIconTint = when {
        iconTint != null -> iconTint
        isPrimary && enabled -> MaterialTheme.colorScheme.onPrimary
        isDestructive -> bi.negative
        else -> MaterialTheme.colorScheme.primary
    }
    val titleColor = when {
        isDestructive -> bi.negative
        isPrimary && enabled -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        color = cardColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.75.dp, borderColor),
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 98.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    color = resolvedIconBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = resolvedIconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape
                    ) {
                        Text(
                            text = badgeText,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntityDetailBottomSheet(
    detail: EntityDetail,
    onFilterToEntity: () -> Unit,
    onOpenSalesmanReport: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bi = LocalBiColors.current

    LockedModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DETAIL ${detail.dimension.label.uppercase()} · SEPANJANG MASA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = detail.value,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("entity_detail_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (detail.metadata.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for ((k, v) in detail.metadata) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "$k: $v",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BiKpiCard(
                    label = "Omset Total",
                    value = M245Formatters.compactRp(detail.lifetimeOmset),
                    accent = KpiAccent.POSITIVE,
                    modifier = Modifier.weight(1f)
                )
                BiKpiCard(
                    label = "Qty Karton",
                    value = M245Formatters.fmtKtn(detail.lifetimeCarton),
                    accent = KpiAccent.PURPLE,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BiKpiCard(
                    label = "Faktur",
                    value = M245Formatters.fmtInt(detail.lifetimeInvoices),
                    accent = KpiAccent.INFO,
                    modifier = Modifier.weight(1f)
                )
                BiKpiCard(
                    label = "Return",
                    value = M245Formatters.compactRp(detail.lifetimeReturn),
                    accent = KpiAccent.NEGATIVE,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Transaksi Terbaru (${detail.recentTransactions.size} baris)",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp)
            ) {
                items(detail.recentTransactions) { tx ->
                    val isRet = tx.tt == "R"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${M245Formatters.fmtDateId(tx.day)} · ${tx.invoice}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${tx.outlet} · ${tx.product}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${if (isRet) "-" else "+"}${M245Formatters.compactRp(tx.amount)}",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isRet) bi.negative else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = M245Formatters.fmtKtn(tx.netCarton),
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = bi.borderSubtle)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            if (detail.dimension == FilterDimension.SALESMAN && onOpenSalesmanReport != null) {
                Button(
                    onClick = { onOpenSalesmanReport(detail.value) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("detail_send_salesman_report_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Kirim Laporan Salesman (Tabel + Rincian)")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onFilterToEntity,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.FilterAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Filter Dashboard ke ${detail.value}")
                }
            } else {
                Button(
                    onClick = onFilterToEntity,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.FilterAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Filter Dashboard ke ${detail.value}")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
