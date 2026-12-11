package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.CompetitorSurveyEntity
import com.example.domain.CompetitorSurveyAnalytics
import com.example.domain.CompetitorSurveyFilter
import com.example.domain.CompetitorSurveyShareFormatter
import com.example.domain.CompetitorSurveySummary
import com.example.domain.M245Formatters
import com.example.domain.SurveyPriceUnit
import com.example.domain.SurveyPromoType
import com.example.domain.SurveyShelfVisibility
import com.example.domain.SurveyStockStatus
import com.example.domain.SurveyThreatLevel
import com.example.ui.components.BiKpiCard
import com.example.ui.components.KpiAccent
import com.example.ui.components.LazyLoadMoreFooter
import com.example.ui.components.loadSurveyBitmapState
import com.example.ui.components.rememberAutoInfiniteScroll
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale
import kotlin.math.max

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompetitorSurveyScreen(
    surveys: List<CompetitorSurveyEntity>,
    summary: CompetitorSurveySummary,
    onAddSurvey: () -> Unit,
    onEditSurvey: (CompetitorSurveyEntity) -> Unit,
    onDeleteSurvey: (CompetitorSurveyEntity) -> Unit,
    onShareSingleWhatsApp: (CompetitorSurveyEntity) -> Unit,
    onShareRecapWhatsApp: (List<CompetitorSurveyEntity>) -> Unit,
    onExportCsv: (List<CompetitorSurveyEntity>) -> Unit
) {
    val bi = LocalBiColors.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(CompetitorSurveyFilter.ALL) }
    var deletingSurvey by remember { mutableStateOf<CompetitorSurveyEntity?>(null) }
    var previewPhotoSurvey by remember { mutableStateOf<CompetitorSurveyEntity?>(null) }

    val filteredSurveys = remember(surveys, searchQuery, activeFilter) {
        val term = searchQuery.trim().lowercase(Locale.ROOT)
        surveys.filter { row ->
            val matchFilter = when (activeFilter) {
                CompetitorSurveyFilter.ALL -> true
                CompetitorSurveyFilter.HIGH_THREAT ->
                    row.threatLevel.equals(SurveyThreatLevel.TINGGI.code, ignoreCase = true)
                CompetitorSurveyFilter.WITH_PROMO ->
                    CompetitorSurveyAnalytics.hasActivePromo(row)
                CompetitorSurveyFilter.CHEAPER ->
                    CompetitorSurveyAnalytics.isCompetitorCheaper(row)
                CompetitorSurveyFilter.WITH_PHOTO ->
                    row.photoPath.isNotBlank()
            }
            val matchQuery = if (term.isEmpty()) true else {
                row.competitorBrand.lowercase(Locale.ROOT).contains(term) ||
                    row.competitorProduct.lowercase(Locale.ROOT).contains(term) ||
                    row.outletName.lowercase(Locale.ROOT).contains(term) ||
                    row.salesman.lowercase(Locale.ROOT).contains(term) ||
                    row.rayon.lowercase(Locale.ROOT).contains(term) ||
                    row.promoDetail.lowercase(Locale.ROOT).contains(term) ||
                    row.ownProductRef.lowercase(Locale.ROOT).contains(term)
            }
            matchFilter && matchQuery
        }
    }

    val listState = rememberLazyListState()
    val paging = rememberAutoInfiniteScroll(
        listState = listState,
        totalCount = filteredSurveys.size,
        resetKey = Triple(activeFilter, searchQuery, filteredSurveys.size),
        initialPageSize = 30,
        pageSize = 30
    )
    val visibleSurveys = remember(filteredSurveys, paging.visibleCount) {
        filteredSurveys.take(paging.visibleCount)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header & Primary Actions
            item {
                SurveySurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.FactCheck,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.survey_screen_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pantau harga, promo, stok, display & bukti foto kompetitor",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onAddSurvey,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("survey_add_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Catat Survey", maxLines = 1, fontSize = 12.5.sp)
                            }
                            OutlinedButton(
                                onClick = { onShareRecapWhatsApp(filteredSurveys) },
                                enabled = filteredSurveys.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("survey_share_wa_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Rekap WA", maxLines = 1, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { onExportCsv(filteredSurveys) },
                                enabled = filteredSurveys.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .height(48.dp)
                                    .testTag("survey_export_csv_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("CSV", maxLines = 1, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // KPI Summary Grid (2x2)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BiKpiCard(
                            label = "Total Survey",
                            value = "${summary.totalSurveys}",
                            subtitle = "${summary.uniqueOutlets} outlet · ${summary.withPhotoCount} foto",
                            accent = KpiAccent.BRAND,
                            modifier = Modifier.weight(1f)
                        )
                        BiKpiCard(
                            label = "Brand Terpantau",
                            value = "${summary.uniqueBrands}",
                            subtitle = "Kompetitor aktif",
                            accent = KpiAccent.INFO,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BiKpiCard(
                            label = "Promo Aktif",
                            value = "${summary.activePromoCount}",
                            subtitle = "Temuan berpromo",
                            accent = KpiAccent.WARNING,
                            modifier = Modifier.weight(1f)
                        )
                        BiKpiCard(
                            label = "Ancaman Tinggi",
                            value = "${summary.highThreatCount}",
                            subtitle = "${summary.cheaperCount} harga lebih murah",
                            accent = KpiAccent.NEGATIVE,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Top Competitor Brands Breakdown
            if (summary.topBrands.isNotEmpty()) {
                item {
                    SurveySurfaceCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Brand Kompetitor Paling Aktif",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Ketuk brand untuk filter",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val maxCount = max(1, summary.topBrands.maxOf { it.count })
                            summary.topBrands.forEach { stat ->
                                val progress = (stat.count.toFloat() / maxCount.toFloat()).coerceIn(0.08f, 1f)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            searchQuery = if (searchQuery.equals(stat.brand, ignoreCase = true)) "" else stat.brand
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stat.brand,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (stat.activePromoCount > 0) {
                                                Surface(color = bi.warningContainer, shape = CircleShape) {
                                                    Text(
                                                        text = "Promo ${stat.activePromoCount}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = bi.warning,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            stat.avgPriceGapPct?.let { gap ->
                                                val sign = if (gap > 0) "+" else ""
                                                val gapColor = if (gap < -0.5) bi.negative else if (gap > 0.5) bi.positive else MaterialTheme.colorScheme.onSurfaceVariant
                                                Text(
                                                    text = "$sign${String.format(Locale.US, "%.1f%%", gap)}",
                                                    fontFamily = JetBrainsMono,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = gapColor
                                                )
                                            }
                                            Text(
                                                text = "${stat.count}x",
                                                fontFamily = JetBrainsMono,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape),
                                        color = if (stat.highThreatCount > 0) bi.negative else MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Search & Filter Bar
            item {
                SurveySurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari brand, SKU, outlet, salesman, atau promo…") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Hapus pencarian", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("survey_search_input")
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            CompetitorSurveyFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = activeFilter == filter,
                                    onClick = { activeFilter = filter },
                                    label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("survey_filter_${filter.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "Menampilkan ${filteredSurveys.size} dari ${surveys.size} catatan survey",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Empty State or Survey Cards
            if (filteredSurveys.isEmpty()) {
                item {
                    SurveySurfaceCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FactCheck,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (surveys.isEmpty()) {
                                    "Belum Ada Data Survey Kompetitor"
                                } else {
                                    "Tidak Ada Temuan Sesuai Filter"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (surveys.isEmpty()) {
                                    "Mulai catat harga, promo, stok, dan foto bukti kompetitor saat kunjungan toko."
                                } else {
                                    "Coba ubah kata kunci pencarian atau pilih filter 'Semua'."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (surveys.isEmpty()) {
                                Button(
                                    onClick = onAddSurvey,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("survey_empty_add_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Catat Survey Pertama")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        searchQuery = ""
                                        activeFilter = CompetitorSurveyFilter.ALL
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Reset Filter Survey")
                                }
                            }
                        }
                    }
                }
            } else {
                items(visibleSurveys, key = { it.id }) { survey ->
                    CompetitorSurveyCard(
                        survey = survey,
                        onEdit = { onEditSurvey(survey) },
                        onShareWhatsApp = { onShareSingleWhatsApp(survey) },
                        onDelete = { deletingSurvey = survey },
                        onPreviewPhoto = { previewPhotoSurvey = survey }
                    )
                }
                item(key = "survey_load_more") {
                    LazyLoadMoreFooter(
                        loadedCount = visibleSurveys.size,
                        totalCount = filteredSurveys.size,
                        isLoadingMore = paging.isLoadingMore,
                        itemLabel = "survey"
                    )
                }
            }
        }
    }

    deletingSurvey?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSurvey = null },
            title = { Text("Hapus Catatan Survey?") },
            text = {
                Text("Survey ${target.competitorBrand} (${target.competitorProduct}) di ${target.outletName} akan dihapus permanen dari database.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSurvey(target)
                        deletingSurvey = null
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSurvey = null }) {
                    Text("Batal")
                }
            }
        )
    }

    previewPhotoSurvey?.let { target ->
        SurveyPhotoViewerDialog(
            survey = target,
            onDismiss = { previewPhotoSurvey = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompetitorSurveyCard(
    survey: CompetitorSurveyEntity,
    onEdit: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onDelete: () -> Unit,
    onPreviewPhoto: () -> Unit
) {
    val bi = LocalBiColors.current
    val threat = SurveyThreatLevel.fromCode(survey.threatLevel)
    val promo = SurveyPromoType.fromCode(survey.promoType)
    val unit = SurveyPriceUnit.fromCode(survey.priceUnit)
    val stock = SurveyStockStatus.fromCode(survey.stockStatus)
    val shelf = SurveyShelfVisibility.fromCode(survey.shelfVisibility)
    val gapLabel = CompetitorSurveyShareFormatter.formatGapLabel(survey.competitorPrice, survey.ownPrice)
    val gapRp = CompetitorSurveyAnalytics.priceGapRp(survey.competitorPrice, survey.ownPrice)

    val (threatBg, threatFg) = when (threat) {
        SurveyThreatLevel.TINGGI -> bi.negativeContainer to bi.negative
        SurveyThreatLevel.SEDANG -> bi.warningContainer to bi.warning
        SurveyThreatLevel.RENDAH -> bi.positiveContainer to bi.positive
    }

    SurveySurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Top Badges & Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = threatBg, shape = CircleShape) {
                        Text(
                            text = "Ancaman ${threat.label}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = threatFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (promo != SurveyPromoType.TIDAK_ADA) {
                        Surface(color = bi.purpleContainer, shape = CircleShape) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalOffer,
                                    contentDescription = null,
                                    tint = bi.purple,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = promo.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = bi.purple
                                )
                            }
                        }
                    }
                }
                Text(
                    text = M245Formatters.fmtDateId(survey.surveyDate),
                    fontFamily = JetBrainsMono,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Main Row: Info + Optional Thumbnail
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "${survey.competitorBrand} — ${survey.competitorProduct}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (survey.ownProductRef.isNotBlank()) {
                        Text(
                            text = "Vs Produk Kita: ${survey.ownProductRef}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${survey.outletName} · ${survey.salesman}${if (survey.rayon != "—") " (${survey.rayon})" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (survey.photoPath.isNotBlank()) {
                    val thumb by loadSurveyBitmapState(survey.photoPath, maxDim = 240)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, bi.borderSubtle),
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onPreviewPhoto)
                            .testTag("survey_card_photo_${survey.id}")
                    ) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb!!,
                                contentDescription = stringResource(R.string.survey_photo_preview_desc),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = "Foto bukti",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Price Strip
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Harga Kompetitor / ${unit.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CompetitorSurveyShareFormatter.formatRupiah(survey.competitorPrice),
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (survey.ownPrice > 0.0) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Harga Kita / ${unit.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = CompetitorSurveyShareFormatter.formatRupiah(survey.ownPrice),
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (gapLabel != null && gapRp != null) {
                        val gapColor = when {
                            gapRp < -0.5 -> bi.negative
                            gapRp > 0.5 -> bi.positive
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = "Selisih: $gapLabel",
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = gapColor
                        )
                    }
                }
            }

            // Promo detail, Stock, Shelf & Notes
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MiniInfoBadge("Stok: ${stock.label}")
                MiniInfoBadge("Display: ${shelf.label}")
                if (survey.photoPath.isNotBlank()) MiniInfoBadge("Ada Foto Bukti")
            }

            if (survey.promoDetail.isNotBlank()) {
                Text(
                    text = "Promo: ${survey.promoDetail}",
                    style = MaterialTheme.typography.bodySmall,
                    color = bi.purple,
                    fontWeight = FontWeight.Medium
                )
            }
            if (survey.notes.isNotBlank()) {
                Text(
                    text = "Catatan: ${survey.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.7f))

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("survey_edit_${survey.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
                TextButton(
                    onClick = onShareWhatsApp,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("survey_share_${survey.id}")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (survey.photoPath.isNotBlank()) "Kirim WA + Foto" else "Kirim WA")
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("survey_delete_${survey.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Hapus survey",
                        tint = bi.negative
                    )
                }
            }
        }
    }
}

@Composable
private fun SurveySurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.75.dp, LocalBiColors.current.borderSubtle.copy(alpha = 0.85f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            content = content
        )
    }
}

@Composable
private fun MiniInfoBadge(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SurveyPhotoViewerDialog(
    survey: CompetitorSurveyEntity,
    onDismiss: () -> Unit
) {
    val fullBitmap by loadSurveyBitmapState(survey.photoPath, maxDim = 1280)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 600.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${survey.competitorBrand} — ${survey.competitorProduct}",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${survey.outletName} · ${M245Formatters.fmtDateId(survey.surveyDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }
                if (fullBitmap != null) {
                    Image(
                        bitmap = fullBitmap!!,
                        contentDescription = stringResource(R.string.survey_photo_preview_desc),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                } else {
                    Text(
                        text = "Foto bukti tidak tersedia di penyimpanan perangkat ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
