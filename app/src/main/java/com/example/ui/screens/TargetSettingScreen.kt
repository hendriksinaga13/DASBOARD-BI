package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.SettingsHubUiState
import com.example.domain.settings.DivisionTargetEntry
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.HkCalendarEngine
import com.example.domain.settings.HkRangeSummary
import com.example.domain.settings.MustHaveRule
import com.example.domain.settings.NplRule
import com.example.domain.settings.PromoProgramRule
import com.example.domain.settings.SettingModule
import com.example.domain.settings.SharedCatalog
import com.example.domain.settings.TargetRule
import com.example.domain.settings.TargetType
import com.example.ui.components.BiSectionCard
import com.example.ui.components.ProductivityDynamicColumnsCard
import com.example.ui.components.SharedCascadingProductHierarchy
import com.example.ui.components.SharedDatePickerField
import com.example.ui.components.SharedSalesmanDropdown
import com.example.ui.components.TargetDateRangeHkBanner
import com.example.ui.components.TargetDivisionOmsetCard
import com.example.ui.components.TargetProductivityFivePillarCard
import com.example.ui.components.TargetTypeSwitcher
import com.example.ui.components.formatCompactMetric
import com.example.ui.components.formatDivLabel
import com.example.ui.components.isPercentMetricName
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import kotlin.math.roundToLong

/**
 * Layar Pengaturan Modul Target Setting:
 * Mendukung Target Salesman Terpadu (Salesman + Periode, Omset per Divisi dengan Total Otomatis,
 * dan Produktivitas 5-Pilar: Global, Produk Fokus, NPL, Must Have SKU, Program Berjalan)
 * serta aturan khusus Omset SKU / Productivity.
 */
@Composable
fun TargetSettingScreen(
    settingsState: SettingsHubUiState,
    onBack: () -> Unit,
    onStartCreate: () -> Unit,
    onStartEdit: (TargetRule) -> Unit,
    onCancelEdit: () -> Unit,
    onUpdateDraft: ((TargetRule) -> TargetRule) -> Unit,
    onSaveDraft: () -> Unit,
    onToggleActive: (TargetRule) -> Unit,
    onDeleteRule: (TargetRule) -> Unit,
    onExportConfigCsv: () -> Unit,
    onOpenLinkedModule: (SettingModule) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val editingRule = settingsState.editingTargetRule
    if (editingRule != null) {
        TargetRuleEditorForm(
            draft = editingRule,
            catalog = settingsState.catalog,
            hkConfig = settingsState.hkConfig,
            focusRules = settingsState.focusRules,
            nplRules = settingsState.nplRules,
            mustHaveRules = settingsState.mustHaveRules,
            programRules = settingsState.programRules,
            dynamicKpiRules = settingsState.dynamicKpiRules,
            isEditMode = settingsState.targetRules.any { it.id == editingRule.id },
            onUpdateDraft = onUpdateDraft,
            onSave = onSaveDraft,
            onCancel = onCancelEdit,
            onOpenLinkedModule = onOpenLinkedModule,
            modifier = modifier
        )
    } else {
        TargetRuleConfigListView(
            rules = settingsState.targetRules,
            hkConfig = settingsState.hkConfig,
            currentMonthHkSummary = settingsState.currentMonthHkSummary,
            onBack = onBack,
            onStartCreate = onStartCreate,
            onStartEdit = onStartEdit,
            onToggleActive = onToggleActive,
            onDeleteRule = onDeleteRule,
            onExportConfigCsv = onExportConfigCsv,
            modifier = modifier
        )
    }
}

@Composable
private fun TargetRuleConfigListView(
    rules: List<TargetRule>,
    hkConfig: HkCalendarConfig,
    currentMonthHkSummary: HkRangeSummary,
    onBack: () -> Unit,
    onStartCreate: () -> Unit,
    onStartEdit: (TargetRule) -> Unit,
    onToggleActive: (TargetRule) -> Unit,
    onDeleteRule: (TargetRule) -> Unit,
    onExportConfigCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    var pendingDelete by remember { mutableStateOf<TargetRule?>(null) }

    val activeRules = remember(rules) { rules.filter { it.isActive } }
    val unifiedCount = remember(activeRules) { activeRules.count { it.type == TargetType.UNIFIED } }
    val omsetCount = remember(activeRules) { activeRules.count { it.type == TargetType.OMSET } }
    val prodCount = remember(activeRules) { activeRules.count { it.type == TargetType.PRODUCTIVITY } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("target_setting_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "target_list_header") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, bi.borderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("target_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Pengaturan"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Modul Target Setting",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${activeRules.size} aktif ($unifiedCount Terpadu · $omsetCount Omset · $prodCount Prod) · ${currentMonthHkSummary.workingDays} HK",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (rules.isNotEmpty()) {
                        IconButton(
                            onClick = onExportConfigCsv,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("target_export_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Ekspor Konfigurasi Target CSV"
                            )
                        }
                    }
                    Button(
                        onClick = onStartCreate,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("target_create_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Buat")
                    }
                }
            }
        }

        item(key = "config_only_info") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, bi.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Pengaturan target murni hanya menyimpan definisi & angka target. Perhitungan aktual dan pencapaian berjalan otomatis di Dashboard Executive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }

        if (rules.isEmpty()) {
            item(key = "target_empty_state") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TrackChanges,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Belum Ada Pengaturan Target",
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tambahkan target tipe Omset (Divisi → Subrandname → Produk) atau Productivity (EC, IPT, OA, HHT, VIR, MUST HAVE SKU) agar Dashboard Executive menghitung pencapaian secara otomatis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = onStartCreate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("target_empty_create_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buat Pengaturan Target")
                        }
                    }
                }
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                TargetRuleConfigCard(
                    rule = rule,
                    hkConfig = hkConfig,
                    onEdit = { onStartEdit(rule) },
                    onToggleActive = { onToggleActive(rule) },
                    onDelete = { pendingDelete = rule }
                )
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus Target \"${target.name}\"?") },
            text = { Text("Pengaturan target ini akan dihapus permanen dari database lokal.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRule(target)
                        pendingDelete = null
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TargetRuleEditorForm(
    draft: TargetRule,
    catalog: SharedCatalog,
    hkConfig: HkCalendarConfig,
    focusRules: List<FocusProductRule>,
    nplRules: List<NplRule>,
    mustHaveRules: List<MustHaveRule>,
    programRules: List<PromoProgramRule>,
    dynamicKpiRules: List<com.example.domain.settings.DynamicKpiRule>,
    isEditMode: Boolean,
    onUpdateDraft: ((TargetRule) -> TargetRule) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onOpenLinkedModule: (SettingModule) -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val dateInvalid = draft.startDate.isNotBlank() && draft.endDate.isNotBlank() && draft.endDate < draft.startDate
    val draftHk = remember(draft.startDate, draft.endDate, hkConfig) {
        HkCalendarEngine.calculateRange(draft.startDate, draft.endDate, hkConfig)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("target_rule_form_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "form_header") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, bi.borderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("target_form_cancel_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke daftar target"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEditMode) "Edit Target Setting" else "Modul Target Setting",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${draft.type.label} · ${if (draftHk.isValidRange) "${draftHk.workingDays} HK" else "— HK"} (${hkConfig.pattern.shortLabel})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onSave,
                        enabled = !dateInvalid,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("target_rule_save_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan")
                    }
                }
            }
        }

        // 0. Mode Selector (Target Salesman Terpadu vs Mode Spesifik SKU/Productivity)
        item(key = "form_target_type") {
            BiSectionCard(
                title = "Mode Pengaturan Target",
                subtitle = "Terpadu (Divisi Omset + Produktivitas 5-Pilar) atau mode spesifik"
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        TargetType.UNIFIED to "Target Terpadu (Salesman)",
                        TargetType.OMSET to "Omset SKU Khusus",
                        TargetType.PRODUCTIVITY to "Productivity Bebas"
                    ).forEach { (typeOption, label) ->
                        val isSel = draft.type == typeOption
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.testTag("target_mode_${typeOption.key.lowercase()}")
                        ) {
                            TextButton(
                                onClick = {
                                    onUpdateDraft { cur ->
                                        val nextDivs = if (typeOption == TargetType.UNIFIED && cur.divisionTargets.isEmpty()) {
                                            val catDivs = catalog.divisi.filter { it.isNotBlank() && it != "—" }
                                            (if (catDivs.isNotEmpty()) catDivs else listOf("5", "6", "8", "16"))
                                                .map { DivisionTargetEntry(division = it, targetOmset = 0.0) }
                                        } else {
                                            cur.divisionTargets
                                        }
                                        cur.copy(type = typeOption, divisionTargets = nextDivs)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1. Target Setting : Salesman, Periode
        item(key = "form_basic_fields") {
            BiSectionCard(
                title = "Target Setting : Salesman & Periode",
                subtitle = "Pilih salesman, rentang tanggal / periode HK, dan nama target"
            ) {
                SharedSalesmanDropdown(
                    selectedSalesman = draft.salesman,
                    salesmen = catalog.salesmen,
                    onSelect = { sm -> onUpdateDraft { it.copy(salesman = sm) } },
                    allowAllOption = true,
                    label = "Salesman (dari data salesman)"
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Quick pick saved dynamic HK periods if configured
                if (hkConfig.customPeriods.isNotEmpty()) {
                    Text(
                        text = "Pilih Cepat Periode HK Tersimpan:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        hkConfig.customPeriods.forEach { period ->
                            val isActivePeriod = draft.startDate == period.startDate && draft.endDate == period.endDate
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isActivePeriod) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isActivePeriod) MaterialTheme.colorScheme.primary else bi.borderSubtle
                                )
                            ) {
                                TextButton(
                                    onClick = {
                                        onUpdateDraft { cur ->
                                            cur.copy(startDate = period.startDate, endDate = period.endDate)
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = period.name.ifBlank { "${period.startDate} – ${period.endDate}" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isActivePeriod) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SharedDatePickerField(
                        label = "Start Date",
                        isoDate = draft.startDate,
                        onDateSelected = { selected ->
                            onUpdateDraft { cur ->
                                val nextEnd = if (cur.endDate.isNotBlank() && cur.endDate < selected) selected else cur.endDate
                                cur.copy(startDate = selected, endDate = nextEnd)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTagName = "target_start_date_field"
                    )
                    SharedDatePickerField(
                        label = "End Date",
                        isoDate = draft.endDate,
                        onDateSelected = { selected ->
                            onUpdateDraft { it.copy(endDate = selected) }
                        },
                        modifier = Modifier.weight(1f),
                        testTagName = "target_end_date_field"
                    )
                }

                if (dateInvalid) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "End date tidak boleh lebih awal dari Start date.",
                        style = MaterialTheme.typography.bodySmall,
                        color = bi.negative
                    )
                } else if (draft.startDate.isNotBlank() && draft.endDate.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    TargetDateRangeHkBanner(
                        startDate = draft.startDate,
                        endDate = draft.endDate,
                        hkConfig = hkConfig
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { newName -> onUpdateDraft { it.copy(name = newName) } },
                    label = {
                        Text(
                            if (draft.type == TargetType.UNIFIED) "Nama Target (Opsional — Otomatis)" else "Isi Nama Target"
                        )
                    },
                    placeholder = {
                        Text(
                            when (draft.type) {
                                TargetType.UNIFIED -> "Contoh: Target ${draft.salesman.ifBlank { "Marjo" }} Bulan Ini"
                                TargetType.OMSET -> "Contoh: Target Omset Minuman Maret"
                                TargetType.PRODUCTIVITY -> "Contoh: Target Productivity Tim A Maret"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("target_name_input")
                )
            }
        }

        // Branch by TargetType
        when (draft.type) {
            TargetType.UNIFIED -> {
                item(key = "form_unified_division_omset") {
                    TargetDivisionOmsetCard(
                        ruleId = draft.id,
                        divisionTargets = draft.divisionTargets,
                        availableDivisions = catalog.divisi,
                        onUpdateDivisions = { nextDivs ->
                            onUpdateDraft { cur ->
                                cur.copy(
                                    divisionTargets = nextDivs,
                                    targetOmset = nextDivs.sumOf { d -> if (d.targetOmset > 0.0) d.targetOmset else 0.0 }
                                )
                            }
                        }
                    )
                }
                item(key = "form_unified_productivity_5pillar") {
                    TargetProductivityFivePillarCard(
                        ruleId = draft.id,
                        globalMetrics = draft.productivityMetrics,
                        linkedTargets = draft.linkedSettingTargets,
                        focusRules = focusRules,
                        nplRules = nplRules,
                        mustHaveRules = mustHaveRules,
                        programRules = programRules,
                        dynamicKpiRules = dynamicKpiRules,
                        onUpdateGlobalMetrics = { nextMetrics ->
                            onUpdateDraft { it.copy(productivityMetrics = nextMetrics) }
                        },
                        onUpdateLinkedTargets = { nextLinked ->
                            onUpdateDraft { it.copy(linkedSettingTargets = nextLinked) }
                        },
                        onOpenLinkedModule = onOpenLinkedModule
                    )
                }
            }

            TargetType.OMSET -> {
                item(key = "form_cascading_hierarchy") {
                    BiSectionCard(
                        title = "Cakupan Produk Bertingkat",
                        subtitle = "Divisi → Subrandname (sesuai Divisi) → Produk (turunan Subrandname)"
                    ) {
                        SharedCascadingProductHierarchy(
                            catalog = catalog,
                            selectedDivisi = draft.divisi,
                            selectedSubbrands = draft.subbrands,
                            selectedProducts = draft.products,
                            onHierarchyChanged = { newDivisi, newSubs, newProds ->
                                onUpdateDraft {
                                    it.copy(
                                        divisi = newDivisi,
                                        subbrands = newSubs,
                                        products = newProds
                                    )
                                }
                            }
                        )
                    }
                }

                item(key = "form_target_values_omset") {
                    BiSectionCard(
                        title = "Angka Target Omset",
                        subtitle = "Masukkan angka target Rp dan/atau Karton · Pencapaian dihitung otomatis"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TargetNumberInput(
                                fieldKey = "${draft.id}_omset",
                                label = "Target Omset (Rp)",
                                initialValue = draft.targetOmset,
                                isDecimal = false,
                                onValueChange = { v -> onUpdateDraft { it.copy(targetOmset = v) } },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("target_omset_input")
                            )
                            TargetNumberInput(
                                fieldKey = "${draft.id}_carton",
                                label = "Target Karton",
                                initialValue = draft.targetCarton,
                                isDecimal = true,
                                onValueChange = { v -> onUpdateDraft { it.copy(targetCarton = v) } },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("target_carton_input")
                            )
                        }
                    }
                }
            }

            TargetType.PRODUCTIVITY -> {
                item(key = "form_productivity_columns") {
                    ProductivityDynamicColumnsCard(
                        metrics = draft.productivityMetrics,
                        onUpdateMetrics = { nextMetrics ->
                            onUpdateDraft { it.copy(productivityMetrics = nextMetrics) }
                        }
                    )
                }
            }
        }

        item(key = "form_bottom_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = onSave,
                    enabled = !dateInvalid,
                    modifier = Modifier
                        .weight(1.6f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan Pengaturan")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TargetRuleConfigCard(
    rule: TargetRule,
    hkConfig: HkCalendarConfig,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    val bi = LocalBiColors.current
    val isOmset = rule.type == TargetType.OMSET
    val isUnified = rule.type == TargetType.UNIFIED
    val ruleHk = remember(rule.startDate, rule.endDate, hkConfig) {
        HkCalendarEngine.calculateRange(rule.startDate, rule.endDate, hkConfig)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (rule.isActive) {
                if (isOmset || isUnified) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else bi.purple.copy(alpha = 0.35f)
            } else {
                bi.borderSubtle
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("target_rule_card_${rule.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = if (isOmset || isUnified) MaterialTheme.colorScheme.primaryContainer else bi.purpleContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isUnified) "TERPADU" else rule.type.key,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isOmset || isUnified) MaterialTheme.colorScheme.primary else bi.purple,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${M245Formatters.fmtDateId(rule.startDate)} – ${M245Formatters.fmtDateId(rule.endDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (ruleHk.isValidRange) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${ruleHk.workingDays} HK",
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
                Switch(
                    checked = rule.isActive,
                    onCheckedChange = { onToggleActive() }
                )
            }

            // Scope pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                ScopeMiniPill(
                    icon = Icons.Default.Person,
                    text = rule.salesman.ifBlank { "Semua Salesman" }
                )
                if (isUnified) {
                    val activeDivCount = rule.divisionTargets.count { it.targetOmset > 0.0 }
                    if (activeDivCount > 0) {
                        ScopeMiniPill(text = "$activeDivCount Divisi Omset")
                    }
                    val activeGlobalCount = rule.productivityMetrics.count { it.targetValue > 0.0 }
                    if (activeGlobalCount > 0) {
                        ScopeMiniPill(text = "$activeGlobalCount Global KPI")
                    }
                    val activeLinkedCount = rule.linkedSettingTargets.count { it.hasAnyTarget }
                    if (activeLinkedCount > 0) {
                        ScopeMiniPill(text = "$activeLinkedCount Setting Terhubung")
                    }
                } else if (isOmset) {
                    if (rule.divisi.isNotEmpty()) {
                        ScopeMiniPill(
                            text = "Divisi: ${rule.divisi.size} (${rule.divisi.take(2).joinToString(", ")})"
                        )
                    }
                    if (rule.subbrands.isNotEmpty()) {
                        ScopeMiniPill(
                            text = "Subrand: ${rule.subbrands.size} (${rule.subbrands.take(2).joinToString(", ")})"
                        )
                    }
                    if (rule.products.isNotEmpty()) {
                        ScopeMiniPill(
                            text = "Produk: ${rule.products.size} SKU"
                        )
                    }
                } else {
                    ScopeMiniPill(
                        text = "${rule.productivityMetrics.size} kolom target"
                    )
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            // Pure configured target values
            if (isUnified) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (rule.effectiveTotalOmset > 0.0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TOTAL OMSET (OTOMATIS)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = M245Formatters.fullRp(rule.effectiveTotalOmset),
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rule.divisionTargets.filter { it.targetOmset > 0.0 }.forEach { d ->
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(7.dp)
                                ) {
                                    Text(
                                        text = "${formatDivLabel(d.division)}: ${M245Formatters.compactRp(d.targetOmset)}",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    val filledGlobal = rule.productivityMetrics.filter { it.targetValue > 0.0 }
                    val filledLinked = rule.linkedSettingTargets.filter { it.hasAnyTarget }
                    if (filledGlobal.isNotEmpty() || filledLinked.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filledGlobal.forEach { m ->
                                Surface(
                                    color = bi.purpleContainer.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(7.dp)
                                ) {
                                    Text(
                                        text = "${m.name}: ${formatCompactMetric(m.targetValue, isPercentMetricName(m.name))}",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = bi.purple,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            filledLinked.groupBy { it.category }.forEach { (cat, list) ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(7.dp)
                                ) {
                                    Text(
                                        text = "${cat.label} (${list.size})",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (isOmset) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TARGET OMSET",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (rule.targetOmset > 0.0) M245Formatters.compactRp(rule.targetOmset) else "—",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TARGET KARTON",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (rule.targetCarton > 0.0) M245Formatters.fmtKtn(rule.targetCarton) else "—",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rule.productivityMetrics.forEach { m ->
                        Surface(
                            color = bi.purpleContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text(
                                text = "${m.name}: ${formatCompactMetric(m.targetValue, isPercentMetricName(m.name))}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = bi.purple,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (rule.isActive) "Status: Aktif di Dashboard Executive" else "Status: Nonaktif",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (rule.isActive) bi.positive else MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit ${rule.name}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Hapus ${rule.name}",
                            tint = bi.negative
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeMiniPill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(7.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TargetNumberInput(
    fieldKey: String,
    label: String,
    initialValue: Double,
    isDecimal: Boolean,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember(fieldKey) {
        mutableStateOf(
            when {
                initialValue <= 0.0 -> ""
                isDecimal -> if (initialValue % 1.0 == 0.0) initialValue.roundToLong().toString() else initialValue.toString()
                else -> initialValue.roundToLong().toString()
            }
        )
    }

    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val cleaned = if (isDecimal) {
                var dotSeen = false
                buildString {
                    for (ch in raw.replace(',', '.')) {
                        if (ch.isDigit()) append(ch)
                        else if (ch == '.' && !dotSeen) {
                            dotSeen = true
                            append(ch)
                        }
                    }
                }
            } else {
                raw.filter { it.isDigit() }
            }
            text = cleaned
            onValueChange(cleaned.toDoubleOrNull() ?: 0.0)
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        modifier = modifier
    )
}
