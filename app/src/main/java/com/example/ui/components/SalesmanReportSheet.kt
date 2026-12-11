package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SalesmanReportLogEntity
import com.example.domain.DashboardUiState
import com.example.domain.M245Formatters
import com.example.domain.SalesmanDailyTargetPayload
import com.example.domain.SalesmanDailyTargetPosterRenderer
import com.example.domain.SalesmanReportBuilder
import com.example.domain.SalesmanReportConfig
import com.example.domain.SalesmanReportPayload
import com.example.domain.SalesmanReportPreset
import com.example.domain.SalesmanReportScope
import com.example.domain.SalesmanReportSection
import com.example.domain.ShareReportFormat
import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SalesmanReportSheet(
    uiState: DashboardUiState,
    initialSalesman: String?,
    executiveSummary: ExecutiveDashboardSummary,
    getRayonsForSalesman: (String) -> List<String>,
    buildDailyTargetPreview: (String, String) -> SalesmanDailyTargetPayload,
    buildPayload: (SalesmanReportConfig) -> SalesmanReportPayload,
    isExporting: Boolean,
    onExport: (SalesmanReportConfig) -> Unit,
    onDeleteLog: (Long) -> Unit,
    onCopiedMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val bi = LocalBiColors.current
    val clipboard = LocalClipboardManager.current

    val salesmanList = remember(uiState.computed.salesmanTable) {
        uiState.computed.salesmanTable.sortedByDescending { it.omset }
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Buat Laporan, 1 = Riwayat
    var scope by remember(initialSalesman) {
        mutableStateOf(
            if (!initialSalesman.isNullOrBlank()) SalesmanReportScope.SINGLE
            else if (salesmanList.isNotEmpty()) SalesmanReportScope.SINGLE
            else SalesmanReportScope.TEAM
        )
    }
    var selectedSalesman by remember(initialSalesman, salesmanList) {
        mutableStateOf(
            initialSalesman?.takeIf { it.isNotBlank() }
                ?: salesmanList.firstOrNull()?.salesman.orEmpty()
        )
    }
    var selectedRayon by remember { mutableStateOf("") } // "" = Semua Rayon
    var selectedFormat by remember { mutableStateOf(ShareReportFormat.IMAGE_PNG) }
    var useDailyTargetPoster by remember { mutableStateOf(true) }
    var selectedSections by remember { mutableStateOf(SalesmanReportPreset.LENGKAP.sections) }
    var reportTitle by remember { mutableStateOf("") }
    var supervisorNote by remember { mutableStateOf("") }
    var showPreviewText by remember { mutableStateOf(false) }

    val availableRayons = remember(selectedSalesman, uiState.computed) {
        if (selectedSalesman.isBlank()) emptyList() else getRayonsForSalesman(selectedSalesman)
    }
    LaunchedEffect(selectedSalesman, availableRayons) {
        if (selectedRayon.isNotBlank() && availableRayons.none { it.equals(selectedRayon, ignoreCase = true) }) {
            selectedRayon = ""
        }
    }

    val isDailyPosterActive = scope == SalesmanReportScope.SINGLE &&
        selectedFormat == ShareReportFormat.IMAGE_PNG &&
        useDailyTargetPoster

    val defaultTitle = remember(scope, selectedSalesman, uiState.filterState.activeMonths, uiState.computed.allMonths) {
        SalesmanReportBuilder.defaultTitle(scope, selectedSalesman, uiState)
    }
    LaunchedEffect(defaultTitle) {
        if (reportTitle.isBlank() || reportTitle.startsWith("Laporan Salesman") || reportTitle.startsWith("Laporan Rekap Tim")) {
            reportTitle = defaultTitle
        }
    }

    val activeConfig = remember(
        scope,
        selectedSalesman,
        selectedRayon,
        reportTitle,
        supervisorNote,
        selectedFormat,
        useDailyTargetPoster,
        selectedSections
    ) {
        SalesmanReportConfig(
            scope = scope,
            salesmanName = selectedSalesman,
            rayonFilter = if (scope == SalesmanReportScope.SINGLE) selectedRayon else "",
            title = reportTitle,
            supervisorNote = supervisorNote,
            format = selectedFormat,
            useDailyTargetPoster = useDailyTargetPoster,
            selectedSections = selectedSections
        )
    }

    val payload = remember(
        uiState.computed,
        uiState.filterState,
        uiState.localFilters,
        uiState.outletFollowUps,
        executiveSummary,
        activeConfig
    ) {
        buildPayload(activeConfig)
    }

    val dailyTargetPreview = remember(
        scope,
        selectedSalesman,
        selectedRayon,
        uiState.computed,
        uiState.filterState,
        executiveSummary
    ) {
        if (scope == SalesmanReportScope.SINGLE && selectedSalesman.isNotBlank()) {
            buildDailyTargetPreview(selectedSalesman, selectedRayon)
        } else {
            null
        }
    }

    val previewWaText = remember(payload, activeConfig, isDailyPosterActive, dailyTargetPreview, supervisorNote) {
        if (isDailyPosterActive && dailyTargetPreview != null) {
            SalesmanDailyTargetPosterRenderer.buildWhatsAppCaption(dailyTargetPreview, supervisorNote)
        } else {
            SalesmanReportBuilder.buildWhatsAppText(payload, activeConfig)
        }
    }

    val lastNoteForSubject = remember(uiState.salesmanReportLogs, scope, selectedSalesman) {
        val targetName = if (scope == SalesmanReportScope.SINGLE) selectedSalesman else "Semua Tim"
        uiState.salesmanReportLogs.firstOrNull {
            it.salesmanName.equals(targetName, ignoreCase = true) && it.supervisorNote.isNotBlank()
        }?.supervisorNote
    }

    LockedModalBottomSheet(
        onDismissRequest = { if (!isExporting) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 14.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.salesman_report_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${payload.displaySubject} · ${payload.rayonLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { if (!isExporting) onDismiss() },
                    modifier = Modifier.testTag("salesman_report_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup laporan salesman"
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Sub-tabs: Buat Laporan | Riwayat DB
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportSubTabPill(
                    label = "Buat Laporan",
                    icon = Icons.Default.Description,
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("salesman_report_tab_compose")
                )
                ReportSubTabPill(
                    label = "Riwayat (${uiState.salesmanReportLogs.size})",
                    icon = Icons.Default.History,
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("salesman_report_tab_history")
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (activeTab == 0) {
                // Compose Report Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 540.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Scope selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionLabel("Cakupan Laporan")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ScopeToggleCard(
                                label = "Per Salesman",
                                sub = "Tabel & rincian 1 salesman",
                                icon = Icons.Default.Person,
                                selected = scope == SalesmanReportScope.SINGLE,
                                onClick = {
                                    scope = SalesmanReportScope.SINGLE
                                    if (selectedSalesman.isBlank() && salesmanList.isNotEmpty()) {
                                        selectedSalesman = salesmanList.first().salesman
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("salesman_report_scope_single")
                            )
                            ScopeToggleCard(
                                label = "Rekap Tim",
                                sub = "${salesmanList.size} salesman aktif",
                                icon = Icons.Default.Groups,
                                selected = scope == SalesmanReportScope.TEAM,
                                onClick = { scope = SalesmanReportScope.TEAM },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("salesman_report_scope_team")
                            )
                        }
                    }

                    // Salesman & Rayon picker when SINGLE (auto-populates outlets)
                    if (scope == SalesmanReportScope.SINGLE && salesmanList.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionLabel("Pilih Salesman (${salesmanList.size})")
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(end = 4.dp)
                            ) {
                                items(salesmanList, key = { it.salesman }) { sm ->
                                    val isSelected = sm.salesman.equals(selectedSalesman, ignoreCase = true)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .clickable { selectedSalesman = sm.salesman }
                                            .testTag("salesman_report_pick_${sm.salesman}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = sm.salesman,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${M245Formatters.compactRp(sm.omset)} · ${sm.oa} OA",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMono,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Automatic Rayon filter chips for the selected salesman
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val callCount = dailyTargetPreview?.callOutletCount ?: (payload.oaCount + payload.notYetCount)
                            SectionLabel("Pilih Rayon — Otomatis Muat Toko ($callCount Toko)")
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(end = 4.dp)
                            ) {
                                item(key = "rayon_all") {
                                    val allSelected = selectedRayon.isBlank()
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (allSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (allSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .clickable { selectedRayon = "" }
                                            .testTag("salesman_report_rayon_all")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = "Semua Rayon",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (allSelected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                items(availableRayons, key = { "rayon_$it" }) { rayon ->
                                    val isSel = rayon.equals(selectedRayon, ignoreCase = true)
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (isSel) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (isSel) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .clickable { selectedRayon = rayon }
                                            .testTag("salesman_report_rayon_$rayon")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = rayon,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSel) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Live KPI snapshot strip
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MiniStat("Omset", M245Formatters.compactRp(payload.totalOmset))
                            MiniStat("Karton", M245Formatters.fmtKtn(payload.totalCarton))
                            MiniStat("OA", "${payload.oaCount}")
                            MiniStat("Blm Beli", "${payload.notYetCount}", highlight = payload.notYetCount > 0)
                            MiniStat("SKU", "${payload.productRows.size}")
                        }
                    }

                    // 2. Format Selection (2x2)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionLabel("Format Ekspor")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FormatChoiceCard(
                                label = if (scope == SalesmanReportScope.SINGLE) "Poster Target" else "Gambar PNG",
                                sub = if (scope == SalesmanReportScope.SINGLE) "Grid 3-Kolom WA" else "Poster tabel HD",
                                icon = Icons.Default.Image,
                                selected = selectedFormat == ShareReportFormat.IMAGE_PNG,
                                onClick = { selectedFormat = ShareReportFormat.IMAGE_PNG },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("salesman_report_fmt_png")
                            )
                            FormatChoiceCard(
                                label = "PDF Rapi",
                                sub = "Tabel A4 multi-hal",
                                icon = Icons.Default.PictureAsPdf,
                                selected = selectedFormat == ShareReportFormat.PDF,
                                onClick = { selectedFormat = ShareReportFormat.PDF },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("salesman_report_fmt_pdf")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FormatChoiceCard(
                                label = "Teks WA",
                                sub = "Ringkas siap kirim",
                                icon = Icons.Default.Chat,
                                selected = selectedFormat == ShareReportFormat.WHATSAPP_TEXT,
                                onClick = { selectedFormat = ShareReportFormat.WHATSAPP_TEXT },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("salesman_report_fmt_wa")
                            )
                            FormatChoiceCard(
                                label = "CSV Excel",
                                sub = "Semua baris rincian",
                                icon = Icons.Default.TableChart,
                                selected = selectedFormat == ShareReportFormat.CSV,
                                onClick = { selectedFormat = ShareReportFormat.CSV },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("salesman_report_fmt_csv")
                            )
                        }
                    }

                    // 2b. PNG Poster Style Toggle + Live Daily Target Preview Card (when SINGLE + PNG)
                    if (scope == SalesmanReportScope.SINGLE && selectedFormat == ShareReportFormat.IMAGE_PNG) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReportSubTabPill(
                                    label = "Target Harian (3-Kolom)",
                                    icon = Icons.Default.Image,
                                    selected = useDailyTargetPoster,
                                    onClick = { useDailyTargetPoster = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("salesman_report_png_mode_daily")
                                )
                                ReportSubTabPill(
                                    label = "Tabel KPI Lengkap",
                                    icon = Icons.Default.TableChart,
                                    selected = !useDailyTargetPoster,
                                    onClick = { useDailyTargetPoster = false },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("salesman_report_png_mode_table")
                                )
                            }

                            if (useDailyTargetPoster && dailyTargetPreview != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("salesman_daily_poster_preview_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "POSTER TARGET ${dailyTargetPreview.salesmanName.uppercase(Locale.ROOT)} HARI INI",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = buildString {
                                                append("Tema Forest Slate & Linen · 1440px HD · ")
                                                if (dailyTargetPreview.rayonFilter.isNotBlank()) {
                                                    append("Rayon ${dailyTargetPreview.rayonFilter}")
                                                } else {
                                                    append("Semua Rayon")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            MiniStat("CALL", "${dailyTargetPreview.callOutletCount} Toko")
                                            MiniStat(
                                                "TGT EC",
                                                dailyTargetPreview.targetEc?.let {
                                                    if (it % 1.0 == 0.0) it.toInt().toString() else M245Formatters.fmtDec1(it)
                                                } ?: "-"
                                            )
                                            MiniStat("TGT OMSET", M245Formatters.compactRp(dailyTargetPreview.targetOmsetRp))
                                            MiniStat("OA", "${dailyTargetPreview.oaCount}")
                                        }
                                        Text(
                                            text = "Isi Kartu: Fokus (${dailyTargetPreview.focusNotYetList.size} aturan) · NPL (${dailyTargetPreview.nplNotYetList.size}) · Program (${dailyTargetPreview.programNotYetList.size}) · Rincian W5/W13/MTD per toko",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Preset & Checkable Table Sections (shown for PDF, WA Text, CSV, or Table PNG)
                    if (!isDailyPosterActive) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel("Isi Tabel & Rincian (${selectedSections.size}/${SalesmanReportSection.entries.size})")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SalesmanReportPreset.entries.forEach { preset ->
                                val isPresetActive = selectedSections == preset.sections
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (isPresetActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .clickable { selectedSections = preset.sections }
                                        .testTag("salesman_report_preset_${preset.name.lowercase(Locale.US)}")
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isPresetActive) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column {
                                SalesmanReportSection.entries.forEachIndexed { idx, section ->
                                    val checked = section in selectedSections
                                    val countBadge = sectionCountBadge(section, payload)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedSections = if (checked) {
                                                    if (selectedSections.size > 1) selectedSections - section else selectedSections
                                                } else {
                                                    selectedSections + section
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("salesman_report_sec_${section.code.lowercase(Locale.US)}"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { isChecked ->
                                                selectedSections = if (isChecked) {
                                                    selectedSections + section
                                                } else if (selectedSections.size > 1) {
                                                    selectedSections - section
                                                } else {
                                                    selectedSections
                                                }
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = section.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = section.description,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = countBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMono,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    if (idx < SalesmanReportSection.entries.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        }
                    }
                    } // end if (!isDailyPosterActive)

                    // 4. Supervisor Note + Quick Chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionLabel("Arahan & Catatan Supervisor (Tersimpan di DB)")
                        OutlinedTextField(
                            value = supervisorNote,
                            onValueChange = { supervisorNote = it },
                            placeholder = {
                                Text(
                                    "Tulis arahan target, fokus outlet belum beli, atau promo SKU…",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("salesman_report_note_input")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!lastNoteForSubject.isNullOrBlank()) {
                                QuickNoteChip(
                                    label = "Pakai arahan terakhir",
                                    highlighted = true,
                                    onClick = { supervisorNote = lastNoteForSubject }
                                )
                            }
                            QuickNoteChip(
                                label = "Fokus follow-up outlet belum beli prioritas",
                                onClick = {
                                    supervisorNote = "Prioritaskan kunjungan & follow-up outlet belum beli minggu ini untuk kejar coverage."
                                }
                            )
                            QuickNoteChip(
                                label = "Kejar gap target & dorong SKU utama",
                                onClick = {
                                    supervisorNote = "Kejar gap target harian dan pastikan SKU unggulan masuk di setiap faktur."
                                }
                            )
                        }
                    }

                    // 5. Collapsible WA Text Preview
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showPreviewText = !showPreviewText },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (showPreviewText) "Sembunyikan Pratinjau Teks WA" else "Lihat Pratinjau Teks WA",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${previewWaText.length} karakter",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (showPreviewText) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = previewWaText,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Bottom Action Bar
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(previewWaText))
                            onCopiedMessage("Ringkasan WA untuk ${payload.displaySubject} disalin")
                        },
                        enabled = !isExporting,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("salesman_report_copy_wa_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Salin teks WA",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Salin WA")
                    }
                    Button(
                        onClick = { onExport(activeConfig) },
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("salesman_report_export_btn")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Menyiapkan…")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Ekspor dan bagikan laporan",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isDailyPosterActive) "Kirim Poster ke WA"
                                else "Ekspor ${formatShortLabel(selectedFormat)}"
                            )
                        }
                    }
                }
            } else {
                // Tab 2: History from Room DB
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 280.dp, max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (uiState.salesmanReportLogs.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "Belum ada riwayat ekspor laporan",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Setiap laporan PDF, PNG, WA, atau CSV beserta arahan supervisor akan tercatat otomatis di database lokal.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        uiState.salesmanReportLogs.forEach { log ->
                            SalesmanReportHistoryCard(
                                log = log,
                                biWarning = bi.warning,
                                biWarningContainer = bi.warningContainer,
                                onReuse = {
                                    val restoredScope = SalesmanReportScope.fromCode(log.scopeType)
                                    scope = restoredScope
                                    if (restoredScope == SalesmanReportScope.SINGLE) {
                                        selectedSalesman = log.salesmanName
                                    }
                                    if (log.reportFormat.equals("POSTER_TARGET", ignoreCase = true)) {
                                        selectedFormat = ShareReportFormat.IMAGE_PNG
                                        useDailyTargetPoster = true
                                    } else {
                                        selectedFormat = ShareReportFormat.entries.firstOrNull {
                                            it.name.equals(log.reportFormat, ignoreCase = true)
                                        } ?: ShareReportFormat.PDF
                                        useDailyTargetPoster = false
                                    }
                                    val restoredSections = log.sectionsCsv
                                        .split(",")
                                        .mapNotNull { code ->
                                            SalesmanReportSection.entries.firstOrNull {
                                                it.code.equals(code.trim(), ignoreCase = true)
                                            }
                                        }
                                        .toSet()
                                    if (restoredSections.isNotEmpty()) {
                                        selectedSections = restoredSections
                                    }
                                    supervisorNote = log.supervisorNote
                                    activeTab = 0
                                },
                                onDelete = { onDeleteLog(log.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SalesmanReportHistoryCard(
    log: SalesmanReportLogEntity,
    biWarning: androidx.compose.ui.graphics.Color,
    biWarningContainer: androidx.compose.ui.graphics.Color,
    onReuse: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = remember(log.createdAt) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(log.createdAt))
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("salesman_report_log_${log.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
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
                            text = log.salesmanName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = log.reportFormat
                                    .replace("POSTER_TARGET", "POSTER")
                                    .replace("WHATSAPP_TEXT", "WA")
                                    .replace("IMAGE_PNG", "PNG"),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "$dateLabel · ${log.periodSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("salesman_report_log_delete_${log.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Hapus riwayat laporan",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MiniStat("Omset", M245Formatters.compactRp(log.omsetValue))
                MiniStat("Karton", M245Formatters.fmtKtn(log.cartonValue))
                MiniStat("OA", "${log.oaCount}")
                MiniStat("Blm Beli", "${log.notYetCount}", highlight = log.notYetCount > 0)
            }

            if (log.supervisorNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = biWarningContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Arahan: ${log.supervisorNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = biWarning,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onReuse,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("salesman_report_log_reuse_${log.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = "Pakai konfigurasi dan arahan ini",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Pakai Arahan & Format", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ReportSubTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
            .heightIn(min = 42.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScopeToggleCard(
    label: String,
    sub: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FormatChoiceCard(
    label: String,
    sub: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniStat(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    val bi = LocalBiColors.current
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            color = if (highlight) bi.warning else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun QuickNoteChip(
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlighted) MaterialTheme.colorScheme.tertiaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) MaterialTheme.colorScheme.onTertiaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

private fun sectionCountBadge(section: SalesmanReportSection, payload: SalesmanReportPayload): String = when (section) {
    SalesmanReportSection.KPI_SUMMARY -> "${payload.kpiItems.size} KPI"
    SalesmanReportSection.TARGET_BENCHMARK -> if (payload.targetSummary.hasTarget) M245Formatters.pct(payload.targetSummary.achievementPct) else "5W/13W"
    SalesmanReportSection.TEAM_TABLE -> "${payload.teamRows.size} sales"
    SalesmanReportSection.ACTIVE_OUTLETS -> "${payload.activeOutlets.size} toko"
    SalesmanReportSection.NOT_YET_OUTLETS -> "${payload.notYetOutlets.size} blm"
    SalesmanReportSection.PRODUCT_TABLE -> "${payload.productRows.size} SKU"
    SalesmanReportSection.INVOICE_DETAIL -> "${payload.invoiceRows.size} fkt"
}

private fun formatShortLabel(format: ShareReportFormat): String = when (format) {
    ShareReportFormat.PDF -> "PDF"
    ShareReportFormat.IMAGE_PNG -> "PNG"
    ShareReportFormat.WHATSAPP_TEXT -> "Teks WA"
    ShareReportFormat.CSV -> "CSV"
}
