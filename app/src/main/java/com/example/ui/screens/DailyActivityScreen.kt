package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.DailyActivityCategoryEntity
import com.example.data.local.DailyActivityEntity
import com.example.domain.BuiltInDailyActivityCategory
import com.example.domain.DailyActivityAnalytics
import com.example.domain.DailyActivityBillingStatus
import com.example.domain.DailyActivityCategoryOption
import com.example.domain.DailyActivityDateScope
import com.example.domain.DailyActivityResultStatus
import com.example.domain.DailyActivityTone
import com.example.domain.M245Formatters
import com.example.ui.components.BiKpiCard
import com.example.ui.components.KpiAccent
import com.example.ui.components.LazyLoadMoreFooter
import com.example.ui.components.dailyActivityCategoryIcon
import com.example.ui.components.dailyActivityToneColors
import com.example.ui.components.loadDailyActivityBitmapState
import com.example.ui.components.rememberAutoInfiniteScroll
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyActivityScreen(
    activities: List<DailyActivityEntity>,
    customCategories: List<DailyActivityCategoryEntity>,
    onAddActivity: (String?) -> Unit,
    onEditActivity: (DailyActivityEntity) -> Unit,
    onDeleteActivity: (DailyActivityEntity) -> Unit,
    onAddCustomCategory: (label: String, tone: DailyActivityTone) -> Unit,
    onDeleteCustomCategory: (code: String) -> Unit,
    onQuickAutoShare: (scopedActivities: List<DailyActivityEntity>, scopeLabel: String) -> Unit,
    onShareToBoss: (scopedActivities: List<DailyActivityEntity>, scopeLabel: String, singleActivityId: Long?) -> Unit,
    isSharing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val allCategories = remember(customCategories) {
        DailyActivityAnalytics.mergeCategories(customCategories)
    }

    var dateScope by remember { mutableStateOf(DailyActivityDateScope.TODAY) }
    var customSingleDate by remember { mutableStateOf<String?>(null) }
    var selectedCategoryCode by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    var deletingActivity by remember { mutableStateOf<DailyActivityEntity?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var deletingCustomCategory by remember { mutableStateOf<DailyActivityCategoryOption?>(null) }
    var previewPhotoRequest by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }

    val activeDateLabel = remember(dateScope, customSingleDate) {
        when {
            !customSingleDate.isNullOrBlank() -> DailyActivityAnalytics.formatDateIndo(customSingleDate!!)
            dateScope == DailyActivityDateScope.TODAY -> "Hari Ini · ${DailyActivityAnalytics.formatDateIndo(DailyActivityAnalytics.todayIso())}"
            dateScope == DailyActivityDateScope.YESTERDAY -> "Kemarin · ${DailyActivityAnalytics.formatDateIndo(DailyActivityAnalytics.yesterdayIso())}"
            dateScope == DailyActivityDateScope.LAST_7_DAYS -> "7 Hari Terakhir"
            else -> "Semua Tanggal"
        }
    }

    val dateScopedActivities = remember(activities, dateScope, customSingleDate) {
        DailyActivityAnalytics.filterByDateScope(activities, dateScope, customSingleDate)
    }

    val filteredActivities = remember(dateScopedActivities, selectedCategoryCode, searchQuery) {
        val term = searchQuery.trim().lowercase(Locale.ROOT)
        dateScopedActivities.filter { act ->
            val matchCat = selectedCategoryCode == null ||
                act.categoryCode.equals(selectedCategoryCode, ignoreCase = true)
            val matchQuery = term.isEmpty() ||
                act.title.lowercase(Locale.ROOT).contains(term) ||
                act.details.lowercase(Locale.ROOT).contains(term) ||
                act.resultText.lowercase(Locale.ROOT).contains(term) ||
                act.categoryLabel.lowercase(Locale.ROOT).contains(term) ||
                act.salesman.lowercase(Locale.ROOT).contains(term) ||
                act.outletName.lowercase(Locale.ROOT).contains(term) ||
                act.outletChannel.lowercase(Locale.ROOT).contains(term) ||
                act.resultOutcome.lowercase(Locale.ROOT).contains(term) ||
                act.orderItemsJson.lowercase(Locale.ROOT).contains(term) ||
                act.gpsAddress.lowercase(Locale.ROOT).contains(term) ||
                act.rayon.lowercase(Locale.ROOT).contains(term)
            matchCat && matchQuery
        }
    }

    val scopedDoneCount = remember(filteredActivities) {
        filteredActivities.count { DailyActivityResultStatus.fromCode(it.resultStatus) == DailyActivityResultStatus.SELESAI }
    }
    val scopedFollowUpCount = remember(filteredActivities) {
        filteredActivities.count { DailyActivityResultStatus.fromCode(it.resultStatus) == DailyActivityResultStatus.TINDAK_LANJUT }
    }
    val scopedPhotoCount = remember(filteredActivities) {
        filteredActivities.sumOf { DailyActivityAnalytics.existingPhotoPaths(it).size }
    }
    val scopedBillingCollected = remember(filteredActivities) {
        filteredActivities.sumOf { it.billingCollectedAmount.coerceAtLeast(0.0) }
    }
    val scopedBillingTarget = remember(filteredActivities) {
        filteredActivities.sumOf { it.billingTargetAmount.coerceAtLeast(0.0) }
    }

    val listState = rememberLazyListState()
    val paging = rememberAutoInfiniteScroll(
        listState = listState,
        totalCount = filteredActivities.size,
        resetKey = listOf(dateScope, customSingleDate, selectedCategoryCode, searchQuery, filteredActivities.size),
        initialPageSize = 30,
        pageSize = 30
    )
    val visibleActivities = remember(filteredActivities, paging.visibleCount) {
        filteredActivities.take(paging.visibleCount)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("daily_activity_list"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header & Date Scope Card
            item(key = "daily_header") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.AssignmentTurnedIn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Daily Activity Supervisor",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Catat Data, Training Call, Supervisor Call & Tagihan lalu share ke atasan",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Date Stepper Row
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, bi.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val activeIso = customSingleDate ?: when (dateScope) {
                                    DailyActivityDateScope.YESTERDAY -> DailyActivityAnalytics.yesterdayIso()
                                    else -> DailyActivityAnalytics.todayIso()
                                }
                                IconButton(
                                    onClick = {
                                        customSingleDate = DailyActivityAnalytics.shiftIsoDate(activeIso, -1)
                                    },
                                    modifier = Modifier.testTag("daily_date_prev")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronLeft,
                                        contentDescription = "Hari sebelumnya"
                                    )
                                }
                                Text(
                                    text = activeDateLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = {
                                        val next = DailyActivityAnalytics.shiftIsoDate(activeIso, 1)
                                        if (next == DailyActivityAnalytics.todayIso()) {
                                            customSingleDate = null
                                            dateScope = DailyActivityDateScope.TODAY
                                        } else {
                                            customSingleDate = next
                                        }
                                    },
                                    modifier = Modifier.testTag("daily_date_next")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Hari berikutnya"
                                    )
                                }
                            }
                        }

                        // Quick date scope chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DailyActivityDateScope.entries.forEach { scope ->
                                val selected = customSingleDate == null && dateScope == scope
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        customSingleDate = null
                                        dateScope = scope
                                    },
                                    label = { Text(scope.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("daily_scope_${scope.name.lowercase()}")
                                )
                            }
                        }

                        // Primary actions (Catat + 1-Tap Share WA Otomatis + Atur/PDF)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onAddActivity(selectedCategoryCode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("daily_add_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Catat", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    onQuickAutoShare(filteredActivities, activeDateLabel)
                                },
                                enabled = filteredActivities.isNotEmpty() && !isSharing,
                                modifier = Modifier
                                    .weight(1.25f)
                                    .heightIn(min = 48.dp)
                                    .testTag("daily_share_auto_recap_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Share WA Grid", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, bi.borderSubtle),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = filteredActivities.isNotEmpty()) {
                                        onShareToBoss(filteredActivities, activeDateLabel, null)
                                    }
                                    .testTag("daily_share_boss_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = "Atur format share & PDF",
                                        tint = if (filteredActivities.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. KPI 2x2 Summary
            item(key = "daily_kpis") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BiKpiCard(
                            label = "Total Aktivitas",
                            value = "${filteredActivities.size}",
                            subtitle = "$scopedDoneCount selesai · $scopedFollowUpCount follow-up",
                            accent = KpiAccent.BRAND,
                            modifier = Modifier.weight(1f)
                        )
                        BiKpiCard(
                            label = "Bukti Foto",
                            value = "$scopedPhotoCount foto",
                            subtitle = "${filteredActivities.count { DailyActivityAnalytics.existingPhotoPaths(it).isNotEmpty() }} kegiatan berfoto",
                            accent = KpiAccent.INFO,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (scopedBillingTarget > 0.0 || scopedBillingCollected > 0.0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BiKpiCard(
                                label = "Tagihan Tertagih",
                                value = M245Formatters.compactRp(scopedBillingCollected),
                                subtitle = "Target ${M245Formatters.compactRp(scopedBillingTarget)}",
                                accent = KpiAccent.POSITIVE,
                                modifier = Modifier.weight(1f)
                            )
                            val pct = if (scopedBillingTarget > 0.0) (scopedBillingCollected / scopedBillingTarget) * 100.0 else 100.0
                            BiKpiCard(
                                label = "Rasio Tagih",
                                value = M245Formatters.pct(pct),
                                subtitle = "${filteredActivities.count { it.categoryCode == BuiltInDailyActivityCategory.TAGIH_TAGIHAN.code }} kunjungan tagih",
                                accent = if (pct >= 80.0) KpiAccent.POSITIVE else KpiAccent.WARNING,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 3. Category Filter Chips (+ Custom) & Search
            item(key = "daily_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = selectedCategoryCode == null,
                            onClick = { selectedCategoryCode = null },
                            label = {
                                Text(
                                    "Semua (${dateScopedActivities.size})",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("daily_filter_all")
                        )
                        allCategories.forEach { cat ->
                            val count = dateScopedActivities.count { it.categoryCode.equals(cat.code, ignoreCase = true) }
                            val selected = selectedCategoryCode.equals(cat.code, ignoreCase = true)
                            val (fg, bg) = dailyActivityToneColors(cat.tone)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedCategoryCode = if (selected) null else cat.code
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = dailyActivityCategoryIcon(cat.code),
                                        contentDescription = null,
                                        tint = if (selected) fg else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (count > 0) "${cat.label} ($count)" else cat.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                trailingIcon = if (!cat.isBuiltIn) {
                                    {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .clickable { deletingCustomCategory = cat }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Hapus kategori ${cat.label}",
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = bg,
                                    selectedLabelColor = fg
                                ),
                                modifier = Modifier.testTag("daily_filter_${cat.code.lowercase()}")
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showAddCategoryDialog = true }
                                .testTag("daily_add_category_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
                                    text = "Kategori",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "Cari nama aktivitas, rincian, hasil, salesman, outlet…",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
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
                            .testTag("daily_search_input")
                    )
                }
            }

            // 4. Empty State or Activity List
            if (filteredActivities.isEmpty()) {
                item(key = "daily_empty") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, bi.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AssignmentTurnedIn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp)
                            )
                            Text(
                                text = "Belum Ada Aktivitas Tercatat",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Pilih salah satu kategori cepat di bawah untuk mulai mencatat aktivitas supervisor Anda hari ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                allCategories.forEach { cat ->
                                    val (fg, bg) = dailyActivityToneColors(cat.tone)
                                    Surface(
                                        color = bg,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onAddActivity(cat.code) }
                                            .testTag("daily_empty_quick_${cat.code.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = dailyActivityCategoryIcon(cat.code),
                                                contentDescription = null,
                                                tint = fg,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "+ ${cat.label}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = fg
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(items = visibleActivities, key = { it.id }) { activity ->
                    val tone = DailyActivityAnalytics.resolveTone(activity.categoryCode, customCategories)
                    DailyActivityCard(
                        activity = activity,
                        tone = tone,
                        isSharing = isSharing,
                        onEdit = { onEditActivity(activity) },
                        onQuickShareSingle = {
                            onQuickAutoShare(
                                listOf(activity),
                                DailyActivityAnalytics.formatDateIndo(activity.activityDate)
                            )
                        },
                        onShareSingleOptions = {
                            onShareToBoss(
                                listOf(activity),
                                DailyActivityAnalytics.formatDateIndo(activity.activityDate),
                                activity.id
                            )
                        },
                        onDelete = { deletingActivity = activity },
                        onPhotoClick = { paths, idx -> previewPhotoRequest = paths to idx }
                    )
                }
                item(key = "daily_activity_load_more") {
                    LazyLoadMoreFooter(
                        loadedCount = visibleActivities.size,
                        totalCount = filteredActivities.size,
                        isLoadingMore = paging.isLoadingMore,
                        itemLabel = "aktivitas"
                    )
                }
            }
        }
    }

    // Confirm Delete Activity Dialog
    deletingActivity?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingActivity = null },
            title = { Text("Hapus Aktivitas?") },
            text = {
                Text("Aktivitas \"${target.title}\" beserta foto buktinya akan dihapus permanen dari database lokal.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteActivity(target)
                        deletingActivity = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = bi.negative)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingActivity = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // Confirm Delete Custom Category Dialog
    deletingCustomCategory?.let { cat ->
        AlertDialog(
            onDismissRequest = { deletingCustomCategory = null },
            title = { Text("Hapus Kategori Kustom?") },
            text = {
                Text("Kategori \"${cat.label}\" akan dihapus dari pilihan baru. Aktivitas yang sudah pernah tercatat tetap aman tersimpan.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedCategoryCode.equals(cat.code, ignoreCase = true)) {
                            selectedCategoryCode = null
                        }
                        onDeleteCustomCategory(cat.code)
                        deletingCustomCategory = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = bi.negative)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCustomCategory = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // Add Custom Category Dialog
    if (showAddCategoryDialog) {
        AddCustomCategoryDialog(
            onConfirm = { label, tone ->
                onAddCustomCategory(label, tone)
                showAddCategoryDialog = false
            },
            onDismiss = { showAddCategoryDialog = false }
        )
    }

    // Fullscreen Multi-Photo Lightbox
    previewPhotoRequest?.let { (paths, startIndex) ->
        DailyActivityPhotoLightboxDialog(
            photoPaths = paths,
            initialIndex = startIndex,
            onDismiss = { previewPhotoRequest = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyActivityCard(
    activity: DailyActivityEntity,
    tone: DailyActivityTone,
    isSharing: Boolean,
    onEdit: () -> Unit,
    onQuickShareSingle: () -> Unit,
    onShareSingleOptions: () -> Unit,
    onDelete: () -> Unit,
    onPhotoClick: (List<String>, Int) -> Unit
) {
    val bi = LocalBiColors.current
    val (fg, bg) = dailyActivityToneColors(tone)
    val resultStatus = DailyActivityResultStatus.fromCode(activity.resultStatus)
    val (statusFg, statusBg) = when (resultStatus) {
        DailyActivityResultStatus.SELESAI -> bi.positive to bi.positiveContainer
        DailyActivityResultStatus.TINDAK_LANJUT -> bi.warning to bi.warningContainer
        DailyActivityResultStatus.TERTUNDA -> bi.negative to bi.negativeContainer
    }
    val photoPaths = remember(activity.photoPathsJson) {
        DailyActivityAnalytics.existingPhotoPaths(activity)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_activity_card_${activity.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Top badges: category + date/time + status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = dailyActivityCategoryIcon(activity.categoryCode),
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = activity.categoryLabel.ifBlank { activity.categoryCode },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val timeTxt = if (activity.activityTime.isNotBlank()) " · ${activity.activityTime}" else ""
                    Text(
                        text = "${DailyActivityAnalytics.formatDateIndo(activity.activityDate)}$timeTxt",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = statusBg,
                        shape = CircleShape
                    ) {
                        Text(
                            text = resultStatus.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Title (Nama aktifitas)
            Text(
                text = activity.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Context pills (Salesman / Toko(Channel) / Rayon / GPS / Billing)
            val tokoDisplay = DailyActivityAnalytics.formatOutletWithChannel(activity.outletName, activity.outletChannel)
            val hasGps = DailyActivityAnalytics.hasGpsProof(activity)
            val hasContext = activity.salesman.isNotBlank() ||
                tokoDisplay.isNotBlank() ||
                activity.rayon.isNotBlank() ||
                hasGps ||
                activity.billingTargetAmount > 0.0 ||
                activity.billingCollectedAmount > 0.0
            if (hasContext) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (activity.salesman.isNotBlank()) {
                        ContextTagPill(icon = Icons.Default.Person, text = activity.salesman)
                    }
                    if (tokoDisplay.isNotBlank()) {
                        ContextTagPill(icon = Icons.Default.Storefront, text = tokoDisplay)
                    }
                    if (activity.rayon.isNotBlank()) {
                        ContextTagPill(icon = Icons.Default.Place, text = activity.rayon)
                    }
                    if (hasGps) {
                        ContextTagPill(
                            icon = Icons.Default.GpsFixed,
                            text = activity.gpsAddress.ifBlank { "GPS Maps Valid" },
                            tint = bi.positive,
                            container = bi.positiveContainer
                        )
                    }
                    if (activity.billingTargetAmount > 0.0 || activity.billingCollectedAmount > 0.0) {
                        val bLabel = DailyActivityBillingStatus.fromCode(activity.billingStatus)?.label?.let { " · $it" }.orEmpty()
                        ContextTagPill(
                            icon = Icons.Default.Payments,
                            text = "${M245Formatters.compactRp(activity.billingCollectedAmount)} / ${M245Formatters.compactRp(activity.billingTargetAmount)}$bLabel",
                            tint = bi.warning,
                            container = bi.warningContainer
                        )
                    }
                }
            }

            // Details (Rincian aktifitas)
            if (activity.details.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "RINCIAN AKTIVITAS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = activity.details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Result (Hasil + Structured Order SKU items) callout
            val orderItems = remember(activity.orderItemsJson) {
                DailyActivityAnalytics.parseOrderItems(activity.orderItemsJson)
            }
            val outcomeHeadline = DailyActivityAnalytics.formatActivityOutcomeHeadline(activity)
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (orderItems.isNotEmpty()) "HASIL : ${outcomeHeadline.uppercase(Locale.ROOT)}" else "HASIL",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (orderItems.isNotEmpty()) {
                        orderItems.forEach { item ->
                            Text(
                                text = "• ${item.formatLine()}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (activity.resultText.isNotBlank() &&
                            !activity.resultText.trim().equals(outcomeHeadline, ignoreCase = true)
                        ) {
                            Text(
                                text = activity.resultText.trim(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val mergedResult = listOf(activity.resultOutcome.trim(), activity.resultText.trim())
                            .filter { it.isNotBlank() }
                            .distinctBy { it.lowercase(Locale.ROOT) }
                            .joinToString(" — ")
                            .ifBlank { "—" }
                        Text(
                            text = mergedResult,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Multi-Photo Thumbnail Strip
            if (photoPaths.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Bukti Foto (${photoPaths.size})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        photoPaths.forEachIndexed { idx, path ->
                            val bmp by loadDailyActivityBitmapState(path, maxDim = 256)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, bi.borderSubtle),
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onPhotoClick(photoPaths, idx) }
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp!!,
                                        contentDescription = "Bukti foto ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.PhotoLibrary,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))

            // Footer actions: 1-tap Share WA Otomatis + Atur/PDF + Edit + Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(enabled = !isSharing) { onQuickShareSingle() }
                        .testTag("daily_quick_share_single_${activity.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Share WA Grid",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onShareSingleOptions,
                        modifier = Modifier.testTag("daily_share_single_${activity.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Atur format share & PDF",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    TextButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("daily_edit_${activity.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Edit")
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("daily_delete_${activity.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Hapus aktivitas",
                            tint = bi.negative,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextTagPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLow
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddCustomCategoryDialog(
    onConfirm: (label: String, tone: DailyActivityTone) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedTone by remember { mutableStateOf(DailyActivityTone.POSITIVE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Kategori Aktivitas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Kategori Baru") },
                    placeholder = { Text("Contoh: Meeting Cabang, Audit Stok") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_category_name_input")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Warna Aksen",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DailyActivityTone.entries.forEach { tone ->
                            val (fg, bg) = dailyActivityToneColors(tone)
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { selectedTone = tone },
                                label = { Text(tone.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = bg,
                                    selectedLabelColor = fg
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = name.trim()
                    if (clean.isNotEmpty()) {
                        onConfirm(clean, selectedTone)
                    }
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_custom_category_button")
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

@Composable
private fun DailyActivityPhotoLightboxDialog(
    photoPaths: List<String>,
    initialIndex: Int,
    onDismiss: () -> Unit
) {
    var currentIdx by remember(photoPaths, initialIndex) {
        mutableIntStateOf(initialIndex.coerceIn(0, (photoPaths.size - 1).coerceAtLeast(0)))
    }
    val activePath = photoPaths.getOrNull(currentIdx).orEmpty()
    val bmp by loadDailyActivityBitmapState(activePath, maxDim = 1280)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .padding(16.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bukti Foto ${currentIdx + 1} / ${photoPaths.size}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontFamily = JetBrainsMono
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup pratinjau foto",
                        tint = Color.White
                    )
                }
            }

            // Photo
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(vertical = 56.dp),
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp!!,
                        contentDescription = "Foto bukti aktivitas",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Prev / Next controls when >1 photo
            if (photoPaths.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    OutlinedButton(
                        onClick = { if (currentIdx > 0) currentIdx-- },
                        enabled = currentIdx > 0
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = Color.White)
                        Text("Sebelumnya", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = { if (currentIdx < photoPaths.lastIndex) currentIdx++ },
                        enabled = currentIdx < photoPaths.lastIndex
                    ) {
                        Text("Berikutnya", color = Color.White)
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White)
                    }
                }
            }
        }
    }
}
