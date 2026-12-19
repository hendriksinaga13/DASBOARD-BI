package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.WbTwilight
import com.example.domain.BriefingPaceStatus
import com.example.domain.DailyHubTab
import com.example.domain.EveningRecapOptions
import com.example.domain.EveningRecapSummary
import com.example.domain.M245Formatters
import com.example.domain.MorningBriefingFilter
import com.example.domain.MorningBriefingSummary
import com.example.domain.PriorityVisitOutlet
import com.example.domain.SalesmanBriefingCardData
import com.example.ui.components.EmptyDashboardState
import com.example.ui.components.EveningRecapTabContent
import com.example.ui.components.LockedModalBottomSheet
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

/**
 * Layar khusus Pusat Briefing Pagi & Rute Kunjungan Prioritas untuk Supervisor/ASM.
 * - Progress kirim harian per salesman (terceklis otomatis saat Poster PNG / Teks WA dikirim)
 * - Pilihan cepat Poster PNG atau Teks WA per salesman
 * - Rute Kunjungan Prioritas berbasis Skor Gabungan (Gap, Belum Beli, NPL, Fokus, KPI Dinamis, Program)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MorningBriefingScreen(
    activeHubTab: DailyHubTab = DailyHubTab.PAGI,
    onSelectHubTab: (DailyHubTab) -> Unit = {},
    summary: MorningBriefingSummary,
    eveningSummary: EveningRecapSummary = EveningRecapSummary(),
    supervisorNote: String,
    sendingSalesman: String?,
    eveningNote: String = "",
    eveningOptions: EveningRecapOptions = EveningRecapOptions(),
    isSendingEveningRecap: Boolean = false,
    onNoteChange: (String) -> Unit,
    onSelectSalesmanRayon: (String, String) -> Unit,
    onToggleSent: (String) -> Unit,
    onResetSentToday: () -> Unit,
    onSendPosterPng: (SalesmanBriefingCardData) -> Unit,
    onSendWhatsAppText: (SalesmanBriefingCardData) -> Unit,
    onShareTeamRecap: (MorningBriefingSummary) -> Unit,
    onEveningNoteChange: (String) -> Unit = {},
    onEveningOptionsChange: (EveningRecapOptions) -> Unit = {},
    onToggleEveningSentToday: () -> Unit = {},
    onSendEveningPosterPng: () -> Unit = {},
    onSendEveningWhatsAppText: () -> Unit = {},
    onOpenDailyActivity: () -> Unit = {},
    onOpenStockCard: () -> Unit = {},
    onOpenCompetitorSurvey: () -> Unit = {},
    onOpenOutletDetail: (String) -> Unit,
    onOpenFilePicker: () -> Unit,
    onLoadDemoData: () -> Unit,
    onBackToExecutive: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToExecutive)

    val bi = LocalBiColors.current
    var activeFilter by remember { mutableStateOf(MorningBriefingFilter.SEMUA) }
    var searchQuery by remember { mutableStateOf("") }
    var routeSheetSalesman by remember { mutableStateOf<String?>(null) }

    val filteredSalesmen = remember(summary.salesmen, activeFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        summary.salesmen.filter { item ->
            val matchesFilter = when (activeFilter) {
                MorningBriefingFilter.SEMUA -> true
                MorningBriefingFilter.BELUM_KIRIM -> !item.isSentToday
                MorningBriefingFilter.BUTUH_KEJAR ->
                    item.paceStatus == BriefingPaceStatus.KRITIS || item.paceStatus == BriefingPaceStatus.KEJAR
                MorningBriefingFilter.SUDAH_KIRIM -> item.isSentToday
            }
            val matchesQuery = q.isEmpty() ||
                item.salesmanName.lowercase().contains(q) ||
                item.availableRayons.any { it.lowercase().contains(q) }
            matchesFilter && matchesQuery
        }
    }

    val activeRouteCard = remember(routeSheetSalesman, summary.salesmen) {
        val target = routeSheetSalesman ?: return@remember null
        summary.salesmen.firstOrNull { it.salesmanName.equals(target, ignoreCase = true) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        DailyHubTabSwitcherBar(
            selected = activeHubTab,
            morningSentCount = summary.sentSalesmenCount,
            morningTotalCount = summary.totalSalesmen,
            eveningSentToday = eveningSummary.isSentToday,
            onSelect = onSelectHubTab
        )
        HorizontalDivider(color = bi.borderSubtle)

        if (activeHubTab == DailyHubTab.SORE) {
            EveningRecapTabContent(
                summary = eveningSummary,
                supervisorNote = eveningNote,
                options = eveningOptions,
                isSending = isSendingEveningRecap,
                onNoteChange = onEveningNoteChange,
                onOptionsChange = onEveningOptionsChange,
                onToggleSentToday = onToggleEveningSentToday,
                onSendPosterPng = onSendEveningPosterPng,
                onSendWhatsAppText = onSendEveningWhatsAppText,
                onOpenDailyActivity = onOpenDailyActivity,
                onOpenStockCard = onOpenStockCard,
                onOpenCompetitorSurvey = onOpenCompetitorSurvey,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("morning_briefing_screen_list"),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
        if (summary.totalSalesmen == 0) {
            item(key = "briefing_empty") {
                EmptyDashboardState(
                    onOpenFilePicker = onOpenFilePicker,
                    onLoadDemoData = onLoadDemoData
                )
            }
            return@LazyColumn
        }

        // 1. Hero Progress & Supervisor Note Card
        item(key = "briefing_hero") {
            MorningBriefingHeroCard(
                summary = summary,
                supervisorNote = supervisorNote,
                onNoteChange = onNoteChange,
                onResetSentToday = onResetSentToday,
                onShareTeamRecap = { onShareTeamRecap(summary) }
            )
        }

        // 2. Filter Strip + Search
        item(key = "briefing_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MorningBriefingFilter.entries.forEach { filter ->
                        val count = when (filter) {
                            MorningBriefingFilter.SEMUA -> summary.totalSalesmen
                            MorningBriefingFilter.BELUM_KIRIM -> summary.totalSalesmen - summary.sentSalesmenCount
                            MorningBriefingFilter.BUTUH_KEJAR -> summary.criticalOrBehindCount
                            MorningBriefingFilter.SUDAH_KIRIM -> summary.sentSalesmenCount
                        }
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = {
                                Text(
                                    text = "${filter.label} ($count)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (activeFilter == filter) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("briefing_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                if (summary.totalSalesmen > 4) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Cari salesman atau rayon…",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Cari salesman",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Hapus pencarian",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("briefing_search_input")
                    )
                }
            }
        }

        if (filteredSalesmen.isEmpty()) {
            item(key = "briefing_no_match") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (activeFilter == MorningBriefingFilter.BELUM_KIRIM) {
                                "Semua salesman sudah dikirim briefing hari ini!"
                            } else {
                                "Tidak ada salesman yang cocok dengan filter ini."
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = {
                            activeFilter = MorningBriefingFilter.SEMUA
                            searchQuery = ""
                        }) {
                            Text("Tampilkan Semua Salesman")
                        }
                    }
                }
            }
        } else {
            items(
                items = filteredSalesmen,
                key = { it.salesmanName }
            ) { card ->
                SalesmanMorningBriefingCard(
                    card = card,
                    isSending = sendingSalesman?.equals(card.salesmanName, ignoreCase = true) == true,
                    anySending = sendingSalesman != null,
                    onSelectRayon = { rayon -> onSelectSalesmanRayon(card.salesmanName, rayon) },
                    onToggleSent = { onToggleSent(card.salesmanName) },
                    onSendPosterPng = { onSendPosterPng(card) },
                    onSendWhatsAppText = { onSendWhatsAppText(card) },
                    onOpenOutletDetail = onOpenOutletDetail,
                    onOpenFullRoute = { routeSheetSalesman = card.salesmanName }
                )
            }
        }
            }
        }
    }

    if (activeRouteCard != null) {
        PriorityRouteBottomSheet(
            card = activeRouteCard,
            isSending = sendingSalesman?.equals(activeRouteCard.salesmanName, ignoreCase = true) == true,
            anySending = sendingSalesman != null,
            onOpenOutletDetail = { outletKey ->
                routeSheetSalesman = null
                onOpenOutletDetail(outletKey)
            },
            onSendPosterPng = { onSendPosterPng(activeRouteCard) },
            onSendWhatsAppText = { onSendWhatsAppText(activeRouteCard) },
            onDismiss = { routeSheetSalesman = null }
        )
    }
}

@Composable
private fun DailyHubTabSwitcherBar(
    selected: DailyHubTab,
    morningSentCount: Int,
    morningTotalCount: Int,
    eveningSentToday: Boolean,
    onSelect: (DailyHubTab) -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DailyHubTab.entries.forEach { tab ->
                val isSelected = selected == tab
                val badgeText = when (tab) {
                    DailyHubTab.PAGI -> if (morningTotalCount > 0) "$morningSentCount/$morningTotalCount" else null
                    DailyHubTab.SORE -> if (eveningSentToday) "✓" else "Atasan"
                }
                val isPositiveBadge = when (tab) {
                    DailyHubTab.PAGI -> morningTotalCount > 0 && morningSentCount >= morningTotalCount
                    DailyHubTab.SORE -> eveningSentToday
                }
                Surface(
                    onClick = { onSelect(tab) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = if (isSelected) null else BorderStroke(0.75.dp, bi.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(if (tab == DailyHubTab.PAGI) "daily_hub_tab_pagi" else "daily_hub_tab_sore")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (tab == DailyHubTab.PAGI) Icons.Default.Campaign else Icons.Default.WbTwilight,
                            contentDescription = tab.label,
                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (badgeText != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                                    isPositiveBadge -> bi.positiveContainer
                                    else -> MaterialTheme.colorScheme.surface
                                }
                            ) {
                                Text(
                                    text = badgeText,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        isPositiveBadge -> bi.positive
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MorningBriefingHeroCard(
    summary: MorningBriefingSummary,
    supervisorNote: String,
    onNoteChange: (String) -> Unit,
    onResetSentToday: () -> Unit,
    onShareTeamRecap: () -> Unit
) {
    val bi = LocalBiColors.current
    val progress = (summary.sentSalesmenCount.toFloat() / summary.totalSalesmen.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)
    val allSent = summary.sentSalesmenCount >= summary.totalSalesmen && summary.totalSalesmen > 0

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("morning_briefing_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = "Briefing Pagi",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Briefing Pagi · ${summary.dateDisplay}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Periode ${summary.periodLabel} · ${summary.sentSalesmenCount}/${summary.totalSalesmen} salesman terkirim",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (summary.sentSalesmenCount > 0) {
                    IconButton(
                        onClick = onResetSentToday,
                        modifier = Modifier.testTag("briefing_reset_sent_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset status kirim hari ini",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = if (allSent) bi.positive else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
            )

            OutlinedTextField(
                value = supervisorNote,
                onValueChange = onNoteChange,
                label = { Text("Arahan / Catatan Pagi (otomatis ikut ke WA & Poster)") },
                placeholder = { Text("Contoh: Fokus kejar NPL & outlet belum beli sebelum jam 14.00") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("briefing_supervisor_note_input")
            )

            OutlinedButton(
                onClick = onShareTeamRecap,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("briefing_share_team_recap_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Kirim Rekap Briefing Seluruh Tim ke WA",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SalesmanMorningBriefingCard(
    card: SalesmanBriefingCardData,
    isSending: Boolean,
    anySending: Boolean,
    onSelectRayon: (String) -> Unit,
    onToggleSent: () -> Unit,
    onSendPosterPng: () -> Unit,
    onSendWhatsAppText: () -> Unit,
    onOpenOutletDetail: (String) -> Unit,
    onOpenFullRoute: () -> Unit
) {
    val bi = LocalBiColors.current
    val (paceBg, paceInk) = when (card.paceStatus) {
        BriefingPaceStatus.KRITIS -> bi.negativeContainer to bi.negative
        BriefingPaceStatus.KEJAR -> bi.warningContainer to bi.warning
        BriefingPaceStatus.ON_TRACK -> bi.positiveContainer to bi.positive
        BriefingPaceStatus.TANPA_TARGET -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (card.isSentToday) bi.positive.copy(alpha = 0.45f) else bi.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("briefing_salesman_card_${card.salesmanName}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Salesman Name + Pace Pill + Manual Sent Toggle (48dp touch height)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = card.salesmanName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = paceBg,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = card.paceStatus.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = paceInk,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append("OA ${card.oaCount}/${card.callOutletCount}")
                            append(" · Belum Beli ${card.zeroOrderCount}")
                            if (card.selectedRayon.isNotBlank()) append(" · Rayon ${card.selectedRayon}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleSent)
                        .padding(horizontal = 4.dp)
                        .testTag("briefing_toggle_sent_${card.salesmanName}")
                ) {
                    Surface(
                        color = if (card.isSentToday) bi.positiveContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (card.isSentToday) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (card.isSentToday) "Sudah dikirim hari ini" else "Tandai sudah dikirim",
                                tint = if (card.isSentToday) bi.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (card.isSentToday) "Terkirim" else "Belum",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (card.isSentToday) bi.positive else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Compact Target vs MTD + Gap Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)) {
                        Text(
                            text = "MTD (${card.periodLabel})",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = M245Formatters.compactRp(card.mtdOmsetRp),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)) {
                        Text(
                            text = if (card.targetOmsetRp > 0.0) {
                                "Gap (${M245Formatters.pct(card.achievementPct)})"
                            } else "Avg 5W/mgg",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (card.targetOmsetRp > 0.0) {
                                M245Formatters.compactRp(card.gapOmsetRp)
                            } else {
                                card.avg5wOmset?.let { M245Formatters.compactRp(it) } ?: "—"
                            },
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (card.gapOmsetRp > 0.0) bi.negative else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            // Mission Pending Summary Badges (NPL, Fokus, KPI Dinamis, Program)
            val missionBadges = buildList {
                if (card.nplNotYetCount > 0) add("NPL: ${card.nplNotYetCount} toko")
                if (card.focusNotYetCount > 0) add("Fokus: ${card.focusNotYetCount} toko")
                if (card.dynamicKpiNotYetCount > 0) add("KPI Dinamis: ${card.dynamicKpiNotYetCount} toko")
                if (card.programNotYetCount > 0) add("Program: ${card.programNotYetCount} toko")
            }
            if (missionBadges.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    missionBadges.forEach { badge ->
                        Surface(
                            color = bi.warningContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = bi.warning,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Quick Rayon Filter Row (if salesman has >1 rayon)
            if (card.availableRayons.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = card.selectedRayon.isBlank(),
                        onClick = { onSelectRayon("") },
                        label = { Text("Semua Rayon", style = MaterialTheme.typography.labelSmall) }
                    )
                    card.availableRayons.forEach { rayon ->
                        FilterChip(
                            selected = card.selectedRayon.equals(rayon, ignoreCase = true),
                            onClick = { onSelectRayon(rayon) },
                            label = { Text(rayon, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            // Top 3 Priority Visit Route Preview
            if (card.priorityRoute.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Route,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "RUTE PRIORITAS HARI INI",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (card.priorityRoute.size > 3) {
                            TextButton(
                                onClick = onOpenFullRoute,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("briefing_full_route_${card.salesmanName}")
                            ) {
                                Text(
                                    text = "Lihat ${card.priorityRoute.size} Toko",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    card.priorityRoute.take(3).forEach { outlet ->
                        PriorityOutletCompactRow(
                            outlet = outlet,
                            onClick = { onOpenOutletDetail(outlet.outletKey) }
                        )
                    }
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            // Dual 1-Tap Send Buttons: Poster PNG or Teks WA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSendPosterPng,
                    enabled = !anySending,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("briefing_send_poster_${card.salesmanName}")
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Poster PNG",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onSendWhatsAppText,
                    enabled = !anySending,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("briefing_send_wa_text_${card.salesmanName}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Teks WA",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PriorityOutletCompactRow(
    outlet: PriorityVisitOutlet,
    onClick: () -> Unit,
    showFullPitch: Boolean = false
) {
    val bi = LocalBiColors.current
    val (scoreBg, scoreInk) = when {
        outlet.priorityScore >= 65 -> bi.negativeContainer to bi.negative
        outlet.priorityScore >= 40 -> bi.warningContainer to bi.warning
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Surface(
                color = scoreBg,
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "#${outlet.rank}",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = scoreInk
                    )
                    Text(
                        text = "${outlet.priorityScore}",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        color = scoreInk
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = outlet.outletName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (outlet.rayon.isNotBlank() && outlet.rayon != "—") {
                        Text(
                            text = outlet.rayon,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = if (showFullPitch) {
                        outlet.pitchSummary
                    } else {
                        outlet.reasonTags.take(3).joinToString(" · ").ifBlank { outlet.pitchSummary }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (showFullPitch) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PriorityRouteBottomSheet(
    card: SalesmanBriefingCardData,
    isSending: Boolean,
    anySending: Boolean,
    onOpenOutletDetail: (String) -> Unit,
    onSendPosterPng: () -> Unit,
    onSendWhatsAppText: () -> Unit,
    onDismiss: () -> Unit
) {
    val bi = LocalBiColors.current
    var routeFilter by remember { mutableStateOf(0) } // 0 = Semua, 1 = Prioritas 1, 2 = Belum Beli

    val visibleOutlets = remember(card.priorityRoute, routeFilter) {
        when (routeFilter) {
            1 -> card.priorityRoute.filter { it.priorityScore >= 65 }
            2 -> card.priorityRoute.filter { !it.isOa }
            else -> card.priorityRoute
        }
    }

    LockedModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("priority_route_bottom_sheet")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rute Prioritas · ${card.salesmanName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${card.priorityRoute.size} toko diurutkan dari Skor Gabungan tertinggi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup rute prioritas"
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = routeFilter == 0,
                    onClick = { routeFilter = 0 },
                    label = { Text("Semua (${card.priorityRoute.size})", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = routeFilter == 1,
                    onClick = { routeFilter = 1 },
                    label = {
                        Text(
                            "Prioritas 1 (${card.priorityRoute.count { it.priorityScore >= 65 }})",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                FilterChip(
                    selected = routeFilter == 2,
                    onClick = { routeFilter = 2 },
                    label = { Text("Belum Beli (${card.zeroOrderCount})", style = MaterialTheme.typography.labelSmall) }
                )
            }

            HorizontalDivider(color = bi.borderSubtle)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = visibleOutlets, key = { "${it.rank}_${it.identityKey}" }) { outlet ->
                    PriorityOutletCompactRow(
                        outlet = outlet,
                        showFullPitch = true,
                        onClick = { onOpenOutletDetail(outlet.outletKey) }
                    )
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSendPosterPng,
                    enabled = !anySending,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(imageVector = Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Poster PNG", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onSendWhatsAppText,
                    enabled = !anySending,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(imageVector = Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Teks WA", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
