package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrackChanges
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.SettingsHubUiState
import com.example.domain.settings.DynamicKpiAccent
import com.example.domain.settings.DynamicKpiEvaluation
import com.example.domain.settings.DynamicKpiMetric
import com.example.domain.settings.DynamicKpiPreset
import com.example.domain.settings.DynamicKpiRule
import com.example.domain.settings.DynamicKpiRuleEngine
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.OutletQualifyMetric
import com.example.domain.settings.QualifyOperator
import com.example.domain.settings.SharedCatalog
import com.example.ui.components.BiSectionCard
import com.example.ui.components.MultiCheckOption
import com.example.ui.components.SharedCascadingProductHierarchy
import com.example.ui.components.SharedDatePickerField
import com.example.ui.components.SharedMultiCheckDropdownField
import com.example.ui.components.SharedSalesmanDropdown
import com.example.ui.components.TargetDateRangeHkBanner
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DynamicKpiSettingScreen(
    settingsState: SettingsHubUiState,
    onBack: () -> Unit,
    onStartCreate: (DynamicKpiPreset) -> Unit,
    onStartEdit: (DynamicKpiRule) -> Unit,
    onDuplicate: (DynamicKpiRule) -> Unit,
    onCancelEdit: () -> Unit,
    onUpdateDraft: ((DynamicKpiRule) -> DynamicKpiRule) -> Unit,
    onSaveDraft: () -> Unit,
    onToggleActive: (DynamicKpiRule) -> Unit,
    onDeleteRule: (DynamicKpiRule) -> Unit,
    onExportTemplateJson: () -> Unit,
    onImportTemplateJson: () -> Unit,
    onOpenTargetSetting: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draft = settingsState.editingDynamicKpiRule
    var showPresetDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<DynamicKpiRule?>(null) }

    BackHandler(enabled = true) {
        if (draft != null) {
            onCancelEdit()
        } else {
            onBack()
        }
    }

    if (draft != null) {
        DynamicKpiEditorScreen(
            draft = draft,
            previewEval = settingsState.previewDynamicKpiEvaluation,
            catalog = settingsState.catalog,
            hkConfig = settingsState.hkConfig,
            onCancel = onCancelEdit,
            onUpdateDraft = onUpdateDraft,
            onSave = onSaveDraft,
            modifier = modifier
        )
    } else {
        DynamicKpiListScreen(
            rules = settingsState.dynamicKpiRules,
            onBack = onBack,
            onOpenPresetPicker = { showPresetDialog = true },
            onSelectPresetQuick = onStartCreate,
            onEdit = onStartEdit,
            onDuplicate = onDuplicate,
            onToggleActive = onToggleActive,
            onRequestDelete = { deleteCandidate = it },
            onExportTemplateJson = onExportTemplateJson,
            onImportTemplateJson = onImportTemplateJson,
            onOpenTargetSetting = onOpenTargetSetting,
            modifier = modifier
        )
    }

    if (showPresetDialog) {
        DynamicKpiPresetDialog(
            onDismiss = { showPresetDialog = false },
            onSelectPreset = { preset ->
                showPresetDialog = false
                onStartCreate(preset)
            }
        )
    }

    deleteCandidate?.let { rule ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Hapus KPI Dinamis?") },
            text = {
                Text("Aturan \"${rule.name}\" akan dihapus dari Dashboard Executive, Misi Outlet, dan Target Setting.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRule(rule)
                        deleteCandidate = null
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DynamicKpiListScreen(
    rules: List<DynamicKpiRule>,
    onBack: () -> Unit,
    onOpenPresetPicker: () -> Unit,
    onSelectPresetQuick: (DynamicKpiPreset) -> Unit,
    onEdit: (DynamicKpiRule) -> Unit,
    onDuplicate: (DynamicKpiRule) -> Unit,
    onToggleActive: (DynamicKpiRule) -> Unit,
    onRequestDelete: (DynamicKpiRule) -> Unit,
    onExportTemplateJson: () -> Unit,
    onImportTemplateJson: () -> Unit,
    onOpenTargetSetting: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val activeWeightTotal = rules.filter { it.isActive }.sumOf { it.weightPct }

    Column(modifier = modifier.fillMaxSize()) {
        // Header bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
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
                        .testTag("dynamic_kpi_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Studio KPI Dinamis",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${rules.count { it.isActive }} aktif · Total bobot ${activeWeightTotal.roundToInt()}%",
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onImportTemplateJson,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dynamic_kpi_import_json_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FileOpen,
                        contentDescription = "Impor Template JSON",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onExportTemplateJson,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dynamic_kpi_export_json_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Ekspor Template JSON",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("dynamic_kpi_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "studio_banner") {
                Surface(
                    color = bi.purpleContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, bi.purple.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = bi.purple,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Ubah Aturan KPI Tanpa Ubah Kode",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = bi.purple
                            )
                        }
                        Text(
                            text = "Setiap KPI baru otomatis tersambung ke Executive Dashboard, Misi Outlet (+ Poster 2-Kolom), Salesman Intelligence, dan Target Setting tanpa menghitung dobel omset.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenPresetPicker,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dynamic_kpi_create_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buat KPI Baru")
                            }
                            OutlinedButton(
                                onClick = onOpenTargetSetting,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("dynamic_kpi_open_target_button")
                            ) {
                                Icon(Icons.Default.TrackChanges, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Target")
                            }
                        }
                    }
                }
            }

            if (rules.isEmpty()) {
                item(key = "dynamic_kpi_empty_presets") {
                    BiSectionCard(
                        title = "Mulai Cepat dari Preset Populer",
                        subtitle = "Pilih 1 template di bawah — langsung bisa disesuaikan lalu simpan."
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DynamicKpiPreset.entries.forEach { preset ->
                                val (fg, bg) = resolveDynamicAccentColors(preset.accent)
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, fg.copy(alpha = 0.3f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectPresetQuick(preset) }
                                        .testTag("dynamic_kpi_quick_preset_${preset.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(color = bg, shape = RoundedCornerShape(7.dp)) {
                                            Text(
                                                text = preset.shortBadge,
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = fg,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = preset.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = preset.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Buat dari ${preset.title}",
                                            tint = fg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(rules, key = { it.id }) { rule ->
                    DynamicKpiRuleCard(
                        rule = rule,
                        onToggleActive = { onToggleActive(rule) },
                        onEdit = { onEdit(rule) },
                        onDuplicate = { onDuplicate(rule) },
                        onDelete = { onRequestDelete(rule) },
                        onOpenTargetSetting = onOpenTargetSetting
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DynamicKpiRuleCard(
    rule: DynamicKpiRule,
    onToggleActive: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onOpenTargetSetting: () -> Unit
) {
    val bi = LocalBiColors.current
    val (accent, container) = resolveDynamicAccentColors(rule.accentToken)

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (rule.isActive) accent.copy(alpha = 0.45f) else bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dynamic_kpi_rule_card_${rule.id}")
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
                Surface(color = container, shape = RoundedCornerShape(7.dp)) {
                    Text(
                        text = rule.cleanBadge,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${M245Formatters.fmtDateId(rule.startDate)} – ${M245Formatters.fmtDateId(rule.endDate)} · ${rule.salesman.ifBlank { "Semua Salesman" }}",
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = rule.isActive,
                    onCheckedChange = { onToggleActive() },
                    modifier = Modifier.testTag("dynamic_kpi_switch_${rule.id}")
                )
            }

            if (rule.description.isNotBlank()) {
                Text(
                    text = rule.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                RuleMetaPill("Metrik: ${rule.primaryMetric.label}", accent, container)
                RuleMetaPill("Syarat: ${rule.outletQualifyRule.formatCondition()}", MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.surfaceVariant)
                if (rule.weightPct > 0.0) {
                    RuleMetaPill("Bobot ${rule.weightPct.roundToInt()}%", bi.positive, bi.positiveContainer)
                }
                if (rule.subbrands.isNotEmpty()) {
                    RuleMetaPill("${rule.subbrands.size} Subbrand", bi.info, bi.infoContainer)
                }
                if (rule.products.isNotEmpty()) {
                    RuleMetaPill("${rule.products.size} SKU", bi.info, bi.infoContainer)
                }
            }

            // Placement summary chips
            val placements = buildList {
                if (rule.showInExecutive) add("Executive")
                if (rule.showInOutletMission) add("Outlet & PNG")
                if (rule.showInTargetSetting) add("Target Setting")
                if (rule.showInSalesmanIntel) add("Salesman")
            }
            Text(
                text = "Aktif di: ${placements.joinToString(" · ").ifEmpty { "Tidak tampil di layar mana pun" }}",
                fontFamily = JetBrainsMono,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = bi.borderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (rule.showInTargetSetting) {
                    TextButton(
                        onClick = onOpenTargetSetting,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.TrackChanges, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Atur Target", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onDuplicate,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dynamic_kpi_duplicate_${rule.id}")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplikasi KPI", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dynamic_kpi_edit_${rule.id}")
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Ubah KPI",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dynamic_kpi_delete_${rule.id}")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Hapus KPI",
                            tint = bi.negative,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DynamicKpiEditorScreen(
    draft: DynamicKpiRule,
    previewEval: DynamicKpiEvaluation?,
    catalog: SharedCatalog,
    hkConfig: HkCalendarConfig,
    onCancel: () -> Unit,
    onUpdateDraft: ((DynamicKpiRule) -> DynamicKpiRule) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val (accent, container) = resolveDynamicAccentColors(draft.accentToken)

    var thresholdInput by remember(draft.id, draft.outletQualifyRule.metric) {
        val raw = draft.outletQualifyRule.threshold
        mutableStateOf(
            if (raw == 0.0) "" else if (raw % 1.0 == 0.0) raw.toLong().toString() else String.format(Locale.US, "%.1f", raw)
        )
    }
    var weightInput by remember(draft.id) {
        mutableStateOf(if (draft.weightPct <= 0.0) "" else draft.weightPct.roundToInt().toString())
    }
    var roMinInput by remember(draft.id) {
        mutableStateOf(draft.effectiveRoMin.toString())
    }

    val channelOptions = remember(catalog.channels) {
        catalog.channels.map { MultiCheckOption(value = it, label = it) }
    }
    val outletTypeOptions = remember(catalog.outletTypes) {
        catalog.outletTypes.map { MultiCheckOption(value = it, label = it) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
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
                        .testTag("dynamic_kpi_editor_cancel_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Batal")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (draft.name.isBlank()) "Buat KPI Dinamis" else "Edit KPI Dinamis",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Konfigurasi visual tanpa ubah kode",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("dynamic_kpi_editor_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan")
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("dynamic_kpi_editor_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Card 1: Identity & Color
            item(key = "dkpi_card_identity") {
                BiSectionCard(
                    title = "1. Identitas & Warna KPI",
                    subtitle = "Nama, badge singkat (maks. 6 huruf), dan warna identitas pada kartu."
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = draft.name,
                            onValueChange = { v -> onUpdateDraft { it.copy(name = v) } },
                            label = { Text("Nama KPI Dinamis") },
                            placeholder = { Text("Misal: Repeat Order 3x, Min Omset 500rb") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dynamic_kpi_name_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = draft.shortBadge,
                                onValueChange = { v ->
                                    val clean = v.uppercase(Locale.ROOT).take(6)
                                    onUpdateDraft { it.copy(shortBadge = clean) }
                                },
                                label = { Text("Badge (≤6)") },
                                placeholder = { Text("RO3X") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(0.4f)
                                    .testTag("dynamic_kpi_badge_input")
                            )
                            OutlinedTextField(
                                value = weightInput,
                                onValueChange = { v ->
                                    val digits = v.filter { it.isDigit() }.take(3)
                                    weightInput = digits
                                    val num = digits.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                                    onUpdateDraft { it.copy(weightPct = num) }
                                },
                                label = { Text("Bobot KPI (%)") },
                                placeholder = { Text("0 - 100") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(0.6f)
                                    .testTag("dynamic_kpi_weight_input")
                            )
                        }
                        OutlinedTextField(
                            value = draft.description,
                            onValueChange = { v -> onUpdateDraft { it.copy(description = v) } },
                            label = { Text("Deskripsi / Catatan (Opsional)") },
                            placeholder = { Text("Ringkasan tujuan KPI untuk tim lapangan") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Warna Identitas Kartu",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DynamicKpiAccent.entries.forEach { token ->
                                val (fg, bg) = resolveDynamicAccentColors(token)
                                val selected = draft.accentToken == token
                                Surface(
                                    color = if (selected) bg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    shape = CircleShape,
                                    border = BorderStroke(if (selected) 1.8.dp else 1.dp, if (selected) fg else bi.borderSubtle),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onUpdateDraft { it.copy(accentToken = token) } }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(fg)
                                        )
                                        Text(
                                            text = token.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) fg else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (selected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Card 2: Primary Metric & Outlet Qualification Rule
            item(key = "dkpi_card_logic") {
                BiSectionCard(
                    title = "2. Metrik Utama & Syarat Lulus Toko",
                    subtitle = "Pilih apa yang dihitung pada dashboard & syarat agar setiap toko dinyatakan tuntas."
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Metrik Utama KPI (Skor Cabang / Salesman)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DynamicKpiMetric.entries.forEach { metric ->
                                val isSel = draft.primaryMetric == metric
                                FilterChip(
                                    selected = isSel,
                                    onClick = { onUpdateDraft { it.copy(primaryMetric = metric) } },
                                    label = {
                                        Text(
                                            text = metric.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = container,
                                        selectedLabelColor = accent
                                    ),
                                    modifier = Modifier.testTag("dynamic_kpi_metric_${metric.key.lowercase()}")
                                )
                            }
                        }

                        if (draft.primaryMetric == DynamicKpiMetric.REPEAT_ORDER) {
                            OutlinedTextField(
                                value = roMinInput,
                                onValueChange = { v ->
                                    val digits = v.filter { it.isDigit() }.take(2)
                                    roMinInput = digits
                                    val parsed = (digits.toIntOrNull() ?: 2).coerceIn(2, 30)
                                    onUpdateDraft { it.copy(minInvoiceForRo = parsed) }
                                },
                                label = { Text("Minimal Faktur untuk Repeat Order (RO)") },
                                supportingText = { Text("Default 2 faktur. Isi 3 untuk Repeat Order 3x, dst.") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dynamic_kpi_ro_min_input")
                            )
                        }

                        HorizontalDivider(color = bi.borderSubtle)

                        Text(
                            text = "Syarat Lulus Per Outlet (untuk Kartu Misi Outlet & PNG 2-Kolom)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutletQualifyMetric.entries.forEach { qMetric ->
                                val isSel = draft.outletQualifyRule.metric == qMetric
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        onUpdateDraft {
                                            it.copy(outletQualifyRule = it.outletQualifyRule.copy(metric = qMetric))
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = qMetric.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                QualifyOperator.entries.forEach { op ->
                                    val isSel = draft.outletQualifyRule.operator == op
                                    FilterChip(
                                        selected = isSel,
                                        onClick = {
                                            onUpdateDraft {
                                                it.copy(outletQualifyRule = it.outletQualifyRule.copy(operator = op))
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = op.symbol,
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = thresholdInput,
                                onValueChange = { v ->
                                    val clean = v.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
                                    thresholdInput = clean
                                    val parsed = clean.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                    onUpdateDraft {
                                        it.copy(outletQualifyRule = it.outletQualifyRule.copy(threshold = parsed))
                                    }
                                },
                                label = { Text("Ambang (${draft.outletQualifyRule.metric.shortUnit})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dynamic_kpi_threshold_input")
                            )
                        }

                        Surface(
                            color = container.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Aturan Outlet: Lulus jika ${draft.outletQualifyRule.formatCondition()}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Card 3: Period & Outlet Scope
            item(key = "dkpi_card_period_outlet") {
                BiSectionCard(
                    title = "3. Periode & Cakupan Outlet",
                    subtitle = "Tentukan rentang tanggal, salesman, channel, dan tipe outlet sasaran."
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SharedDatePickerField(
                                label = "Start Date",
                                isoDate = draft.startDate,
                                onDateSelected = { d -> onUpdateDraft { it.copy(startDate = d) } },
                                modifier = Modifier.weight(1f),
                                testTagName = "dynamic_kpi_start_date"
                            )
                            SharedDatePickerField(
                                label = "End Date",
                                isoDate = draft.endDate,
                                onDateSelected = { d -> onUpdateDraft { it.copy(endDate = d) } },
                                modifier = Modifier.weight(1f),
                                testTagName = "dynamic_kpi_end_date"
                            )
                        }
                        TargetDateRangeHkBanner(
                            startDate = draft.startDate,
                            endDate = draft.endDate,
                            hkConfig = hkConfig
                        )
                        SharedSalesmanDropdown(
                            selectedSalesman = draft.salesman,
                            salesmen = catalog.salesmen,
                            onSelect = { sm -> onUpdateDraft { it.copy(salesman = sm) } }
                        )
                        SharedMultiCheckDropdownField(
                            label = "Channel Outlet (Opsional)",
                            placeholder = "Semua Channel",
                            options = channelOptions,
                            selectedValues = draft.channels,
                            enabled = channelOptions.isNotEmpty(),
                            onApplySelection = { sel -> onUpdateDraft { it.copy(channels = sel) } },
                            testTagName = "dynamic_kpi_channels_dropdown"
                        )
                        SharedMultiCheckDropdownField(
                            label = "Tipe Outlet (Opsional)",
                            placeholder = "Semua Tipe Outlet",
                            options = outletTypeOptions,
                            selectedValues = draft.outletTypes,
                            enabled = outletTypeOptions.isNotEmpty(),
                            onApplySelection = { sel -> onUpdateDraft { it.copy(outletTypes = sel) } },
                            testTagName = "dynamic_kpi_outlet_types_dropdown"
                        )
                    }
                }
            }

            // Card 4: Product Scope (Optional, using subrandname)
            item(key = "dkpi_card_product") {
                BiSectionCard(
                    title = "4. Cakupan Produk (Opsional)",
                    subtitle = "Kosongkan untuk menghitung seluruh produk, atau saring berdasarkan Divisi → Subrandname → SKU."
                ) {
                    SharedCascadingProductHierarchy(
                        catalog = catalog,
                        selectedDivisi = draft.divisi,
                        selectedSubbrands = draft.subbrands,
                        selectedProducts = draft.products,
                        onHierarchyChanged = { divs, subs, prods ->
                            onUpdateDraft { it.copy(divisi = divs, subbrands = subs, products = prods) }
                        }
                    )
                }
            }

            // Card 5: Automatic Screen Placements
            item(key = "dkpi_card_placements") {
                BiSectionCard(
                    title = "5. Penempatan Layar Otomatis",
                    subtitle = "Pilih di modul mana saja KPI ini langsung tampil dan dievaluasi."
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlacementToggleRow(
                            title = "Dashboard Executive",
                            subtitle = "Tampilkan kartu pencapaian & bobot KPI di Executive",
                            checked = draft.showInExecutive,
                            onCheckedChange = { c -> onUpdateDraft { it.copy(showInExecutive = c) } }
                        )
                        HorizontalDivider(color = bi.borderSubtle)
                        PlacementToggleRow(
                            title = "Misi Outlet & Poster PNG 2-Kolom",
                            subtitle = "Muncul sebagai chip filter, baris misi toko & ekspor PNG",
                            checked = draft.showInOutletMission,
                            onCheckedChange = { c -> onUpdateDraft { it.copy(showInOutletMission = c) } }
                        )
                        HorizontalDivider(color = bi.borderSubtle)
                        PlacementToggleRow(
                            title = "Target Setting (Anti-Double)",
                            subtitle = "Muncul di tab KPI Dinamis untuk atur target per salesman",
                            checked = draft.showInTargetSetting,
                            onCheckedChange = { c -> onUpdateDraft { it.copy(showInTargetSetting = c) } }
                        )
                        HorizontalDivider(color = bi.borderSubtle)
                        PlacementToggleRow(
                            title = "Salesman Intelligence",
                            subtitle = "Tampilkan pencapaian per salesman di profil salesman",
                            checked = draft.showInSalesmanIntel,
                            onCheckedChange = { c -> onUpdateDraft { it.copy(showInSalesmanIntel = c) } }
                        )
                    }
                }
            }

            // Card 6: Real-time Live Preview
            item(key = "dkpi_card_live_preview") {
                BiSectionCard(
                    title = "Live Preview Perhitungan",
                    subtitle = "Simulasi real-time langsung dari data transaksi & DMP aktif Anda."
                ) {
                    if (previewEval == null) {
                        Text(
                            text = "Pastikan rentang tanggal valid untuk melihat hasil evaluasi langsung.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val actualStr = DynamicKpiRuleEngine.formatMetricValue(draft.primaryMetric, previewEval.actualValue)
                        val targetStr = if (previewEval.targetValue > 0.0) {
                            DynamicKpiRuleEngine.formatMetricValue(draft.primaryMetric, previewEval.targetValue)
                        } else {
                            "Belum diatur di Target Setting"
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = draft.primaryMetric.label.uppercase(Locale.ROOT),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = actualStr,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 20.sp,
                                        color = accent
                                    )
                                }
                                Surface(color = container, shape = CircleShape) {
                                    Text(
                                        text = M245Formatters.pct(previewEval.overallPct),
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { (previewEval.overallPct / 100.0).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = accent,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Text(
                                text = "Target: $targetStr · HK ${previewEval.hkRealized}/${previewEval.targetHk}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PreviewStatBox(
                                    label = "TOKO LULUS",
                                    value = "${previewEval.qualifiedOutletsCount}/${previewEval.baseOutletCount}",
                                    tint = bi.positive,
                                    modifier = Modifier.weight(1f)
                                )
                                PreviewStatBox(
                                    label = "BELUM LULUS",
                                    value = "${previewEval.unqualifiedOutletsCount} toko",
                                    tint = bi.warning,
                                    modifier = Modifier.weight(1f)
                                )
                                PreviewStatBox(
                                    label = "BARIS LBP",
                                    value = M245Formatters.fmtInt(previewEval.matchedLines),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(0.9f)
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
private fun DynamicKpiPresetDialog(
    onDismiss: () -> Unit,
    onSelectPreset: (DynamicKpiPreset) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Template KPI Dinamis") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DynamicKpiPreset.entries.forEach { preset ->
                    val (fg, bg) = resolveDynamicAccentColors(preset.accent)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectPreset(preset) }
                            .testTag("dynamic_kpi_dialog_preset_${preset.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = preset.shortBadge,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = fg,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun PlacementToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun RuleMetaPill(text: String, fg: Color, bg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = text,
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun PreviewStatBox(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = tint,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun resolveDynamicAccentColors(accent: DynamicKpiAccent): Pair<Color, Color> {
    val bi = LocalBiColors.current
    return when (accent) {
        DynamicKpiAccent.PRIMARY -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
        DynamicKpiAccent.POSITIVE -> bi.positive to bi.positiveContainer
        DynamicKpiAccent.WARNING -> bi.warning to bi.warningContainer
        DynamicKpiAccent.PURPLE -> bi.purple to bi.purpleContainer
        DynamicKpiAccent.CYAN -> bi.info to bi.infoContainer
        DynamicKpiAccent.NEGATIVE -> bi.negative to bi.negativeContainer
    }
}
