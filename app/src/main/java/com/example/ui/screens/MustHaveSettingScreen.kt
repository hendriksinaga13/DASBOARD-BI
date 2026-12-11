package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.SettingsHubUiState
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.HkCalendarEngine
import com.example.domain.settings.MustHaveRule
import com.example.domain.settings.MustHaveRuleEvaluation
import com.example.domain.settings.MustHaveSlot
import com.example.domain.settings.MustHaveUnit
import com.example.domain.settings.SharedCatalog
import com.example.ui.components.BiSectionCard
import com.example.ui.components.CommercialEditorBottomActions
import com.example.ui.components.CommercialEditorHeader
import com.example.ui.components.CommercialEmptyStateCard
import com.example.ui.components.CommercialModuleHeader
import com.example.ui.components.CommercialNumberInput
import com.example.ui.components.CommercialRuleFooterRow
import com.example.ui.components.CommercialRuleHeaderRow
import com.example.ui.components.CommercialScopePillRow
import com.example.ui.components.MultiCheckOption
import com.example.ui.components.SharedDatePickerField
import com.example.ui.components.SharedMultiCheckDropdownField
import com.example.ui.components.SharedSalesmanDropdown
import com.example.ui.components.TargetDateRangeHkBanner
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun MustHaveSettingScreen(
    settingsState: SettingsHubUiState,
    onBack: () -> Unit,
    onStartCreate: () -> Unit,
    onStartEdit: (MustHaveRule) -> Unit,
    onCancelEdit: () -> Unit,
    onUpdateDraft: ((MustHaveRule) -> MustHaveRule) -> Unit,
    onSaveDraft: () -> Unit,
    onToggleActive: (MustHaveRule) -> Unit,
    onDeleteRule: (MustHaveRule) -> Unit,
    onExportConfigCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val editing = settingsState.editingMustHaveRule
    if (editing != null) {
        MustHaveEditorForm(
            draft = editing,
            catalog = settingsState.catalog,
            hkConfig = settingsState.hkConfig,
            previewEval = settingsState.previewMustHaveEvaluation,
            isEditMode = settingsState.mustHaveRules.any { it.id == editing.id },
            onUpdateDraft = onUpdateDraft,
            onSave = onSaveDraft,
            onCancel = onCancelEdit,
            modifier = modifier
        )
    } else {
        MustHaveConfigListView(
            rules = settingsState.mustHaveRules,
            activeEvaluations = settingsState.executiveSummary.activeMustHaveEvals,
            hkConfig = settingsState.hkConfig,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MustHaveConfigListView(
    rules: List<MustHaveRule>,
    activeEvaluations: List<MustHaveRuleEvaluation>,
    hkConfig: HkCalendarConfig,
    onBack: () -> Unit,
    onStartCreate: () -> Unit,
    onStartEdit: (MustHaveRule) -> Unit,
    onToggleActive: (MustHaveRule) -> Unit,
    onDeleteRule: (MustHaveRule) -> Unit,
    onExportConfigCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    var pendingDelete by remember { mutableStateOf<MustHaveRule?>(null) }
    val activeCount = remember(rules) { rules.count { it.isActive } }
    val evalById = remember(activeEvaluations) { activeEvaluations.associateBy { it.rule.id } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("must_have_setting_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "mh_header") {
            CommercialModuleHeader(
                title = "Must Have SKU",
                subtitle = "$activeCount aturan aktif · Min N dari M slot, Merge PCode & CTN/RCG/PCS/Rp",
                hasItems = rules.isNotEmpty(),
                testTagPrefix = "must_have",
                onBack = onBack,
                onExportCsv = onExportConfigCsv,
                onStartCreate = onStartCreate
            )
        }

        if (rules.isEmpty()) {
            item(key = "mh_empty") {
                CommercialEmptyStateCard(
                    icon = Icons.Default.Checklist,
                    accent = bi.info,
                    accentContainer = bi.infoContainer,
                    title = "Belum Ada Pengaturan Must Have SKU",
                    description = "Susun daftar slot wajib per tipe outlet/channel dengan dukungan Merge PCode (gabung beberapa SKU dalam 1 slot), syarat minimal N dari M slot, dan satuan CTN, RCG, PCS, atau Omset (Rp).",
                    buttonLabel = "Buat Aturan Must Have",
                    buttonTestTag = "must_have_empty_create_button",
                    onCreate = onStartCreate
                )
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                val eval = evalById[rule.id]
                val mergedCount = rule.slots.count { it.isMergedPcode }
                val extraPills = buildList {
                    if (rule.outletTypes.isNotEmpty()) add("Tipe: ${rule.outletTypes.size}")
                    if (rule.channels.isNotEmpty()) add("Channel: ${rule.channels.size}")
                    if (mergedCount > 0) add("Merge: $mergedCount slot")
                }

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (rule.isActive) bi.info.copy(alpha = 0.42f) else bi.borderSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("must_have_rule_card_${rule.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CommercialRuleHeaderRow(
                            badgeText = "MUST HAVE",
                            badgeColor = bi.info,
                            badgeContainer = bi.infoContainer,
                            name = rule.name,
                            startDate = rule.startDate,
                            endDate = rule.endDate,
                            hkConfig = hkConfig,
                            isActive = rule.isActive,
                            onToggleActive = { onToggleActive(rule) }
                        )
                        CommercialScopePillRow(
                            salesman = rule.salesman,
                            extraPills = extraPills
                        )

                        if (rule.slots.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                rule.slots.take(6).forEach { slot ->
                                    Surface(
                                        color = if (slot.isMergedPcode) bi.purpleContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(7.dp)
                                    ) {
                                        Text(
                                            text = "${slot.displayTitle} · ≥${formatMustHaveValue(slot.minValue, slot.unit)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (slot.isMergedPcode) bi.purple else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (rule.slots.size > 6) {
                                    Text(
                                        text = "+${rule.slots.size - 6} slot",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = bi.info,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = bi.borderSubtle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MustHaveRuleMetricCol(
                                label = "SYARAT LULUS",
                                value = "Min ${rule.effectiveRequiredSlots}/${rule.slots.size} slot",
                                modifier = Modifier.weight(1f)
                            )
                            MustHaveRuleMetricCol(
                                label = "TARGET PATUH",
                                value = "${rule.targetCompliancePct.roundToLong()}%",
                                modifier = Modifier.weight(1f)
                            )
                            MustHaveRuleMetricCol(
                                label = "REALISASI",
                                value = if (eval != null) {
                                    "${eval.compliantCount}/${eval.baseOutletCount} (${String.format(Locale.US, "%.0f%%", eval.compliancePct)})"
                                } else {
                                    "Nonaktif"
                                },
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                        CommercialRuleFooterRow(
                            isActive = rule.isActive,
                            ruleName = rule.name,
                            onEdit = { onStartEdit(rule) },
                            onDelete = { pendingDelete = rule }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { rule ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus Must Have SKU?") },
            text = { Text("Aturan \"${rule.name}\" akan dihapus dari database lokal.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRule(rule)
                        pendingDelete = null
                    }
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun MustHaveRuleMetricCol(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MustHaveEditorForm(
    draft: MustHaveRule,
    catalog: SharedCatalog,
    hkConfig: HkCalendarConfig,
    previewEval: MustHaveRuleEvaluation?,
    isEditMode: Boolean,
    onUpdateDraft: ((MustHaveRule) -> MustHaveRule) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val hkRange = remember(draft.startDate, draft.endDate, hkConfig) {
        HkCalendarEngine.calculateRange(draft.startDate, draft.endDate, hkConfig)
    }
    val hasValidSlots = draft.slots.isNotEmpty() && draft.slots.all {
        it.products.isNotEmpty() || it.subbrands.isNotEmpty()
    }
    val saveEnabled = draft.name.isNotBlank() && hkRange.isValidRange && hasValidSlots

    val productOptions = remember(catalog.products) {
        catalog.products.map { p ->
            val value = p.pcode.ifBlank { p.name }
            MultiCheckOption(
                value = value,
                label = p.name,
                subtitle = listOfNotNull(
                    p.pcode.takeIf { it.isNotBlank() },
                    p.subbrand.takeIf { it.isNotBlank() },
                    p.kemasan.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
            )
        }
    }
    val subbrandOptions = remember(catalog.subbrands) {
        catalog.subbrands.map { MultiCheckOption(value = it, label = it) }
    }
    val outletTypeOptions = remember(catalog.outletTypes) {
        catalog.outletTypes.map { MultiCheckOption(value = it, label = it) }
    }
    val channelOptions = remember(catalog.channels) {
        catalog.channels.map { MultiCheckOption(value = it, label = it) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("must_have_editor_form"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "mh_edit_header") {
            CommercialEditorHeader(
                title = if (isEditMode) "Edit Must Have SKU" else "Buat Must Have SKU",
                subtitle = "Syarat minimal N dari M slot · Merge PCode · CTN/RCG/PCS/Rp",
                saveEnabled = saveEnabled,
                testTagPrefix = "must_have",
                onCancel = onCancel,
                onSave = onSave
            )
        }

        item(key = "mh_edit_identity") {
            BiSectionCard(
                title = "1. Identitas & Rentang Waktu",
                subtitle = "Periode aktif terhubung otomatis ke Mesin Kalender HK Bersama"
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { v -> onUpdateDraft { it.copy(name = v) } },
                    label = { Text("Judul Aturan Must Have") },
                    placeholder = { Text("cth: Must Have GT Reguler Maret") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("must_have_name_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SharedDatePickerField(
                        label = "Start Date",
                        isoDate = draft.startDate,
                        onDateSelected = { d -> onUpdateDraft { it.copy(startDate = d) } },
                        modifier = Modifier.weight(1f),
                        testTagName = "must_have_start_date"
                    )
                    SharedDatePickerField(
                        label = "End Date",
                        isoDate = draft.endDate,
                        onDateSelected = { d -> onUpdateDraft { it.copy(endDate = d) } },
                        modifier = Modifier.weight(1f),
                        testTagName = "must_have_end_date"
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                TargetDateRangeHkBanner(
                    startDate = draft.startDate,
                    endDate = draft.endDate,
                    hkConfig = hkConfig
                )
            }
        }

        item(key = "mh_edit_scope") {
            BiSectionCard(
                title = "2. Cakupan Salesman, Tipe Outlet & Channel",
                subtitle = "Kosongkan bila berlaku untuk semua tipe outlet / channel"
            ) {
                SharedSalesmanDropdown(
                    selectedSalesman = draft.salesman,
                    salesmen = catalog.salesmen,
                    onSelect = { sm -> onUpdateDraft { it.copy(salesman = sm) } }
                )
                Spacer(modifier = Modifier.height(10.dp))
                SharedMultiCheckDropdownField(
                    label = "Tipe Outlet",
                    placeholder = "Semua Tipe Outlet",
                    options = outletTypeOptions,
                    selectedValues = draft.outletTypes,
                    onApplySelection = { sel -> onUpdateDraft { it.copy(outletTypes = sel) } },
                    testTagName = "must_have_outlet_types_picker"
                )
                Spacer(modifier = Modifier.height(10.dp))
                SharedMultiCheckDropdownField(
                    label = "Channel",
                    placeholder = "Semua Channel",
                    options = channelOptions,
                    selectedValues = draft.channels,
                    onApplySelection = { sel -> onUpdateDraft { it.copy(channels = sel) } },
                    testTagName = "must_have_channels_picker"
                )
            }
        }

        item(key = "mh_edit_threshold") {
            val totalSlots = draft.slots.size
            val effectiveMin = draft.effectiveRequiredSlots
            BiSectionCard(
                title = "3. Syarat Kelulusan (Minimal N dari M Slot)",
                subtitle = "Tentukan berapa slot wajib yang harus dipenuhi agar outlet dinyatakan lolos"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Minimal Slot Wajib Terpenuhi",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (totalSlots > 0) {
                                "Outlet lolos jika memenuhi ≥ $effectiveMin dari $totalSlots slot wajib"
                            } else {
                                "Tambahkan minimal 1 slot wajib di bawah"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                onUpdateDraft { cur ->
                                    val next = (cur.effectiveRequiredSlots - 1).coerceAtLeast(1)
                                    cur.copy(minRequiredSlots = next)
                                }
                            },
                            enabled = effectiveMin > 1,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("must_have_min_slots_dec")
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Kurangi minimal slot")
                        }
                        Surface(
                            color = bi.infoContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "$effectiveMin / $totalSlots",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = bi.info,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                onUpdateDraft { cur ->
                                    val maxVal = cur.slots.size.coerceAtLeast(1)
                                    val next = (cur.effectiveRequiredSlots + 1).coerceAtMost(maxVal)
                                    cur.copy(minRequiredSlots = next)
                                }
                            },
                            enabled = effectiveMin < totalSlots,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("must_have_min_slots_inc")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Tambah minimal slot")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                CommercialNumberInput(
                    fieldKey = "${draft.id}_target_pct",
                    label = "Target Kepatuhan Outlet (%)",
                    initialValue = draft.targetCompliancePct,
                    isDecimal = false,
                    onValueChange = { v -> onUpdateDraft { it.copy(targetCompliancePct = v.coerceIn(1.0, 100.0)) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("must_have_target_pct_input")
                )
            }
        }

        item(key = "mh_edit_slots_header") {
            BiSectionCard(
                title = "4. Daftar Slot Wajib & Merge PCode (${draft.slots.size} Slot)",
                subtitle = "Pilih lebih dari 1 PCode/SKU dalam 1 slot untuk mengaktifkan Merge PCode"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    draft.slots.forEachIndexed { idx, slot ->
                        MustHaveSlotEditorCard(
                            index = idx,
                            slot = slot,
                            canDelete = draft.slots.size > 1,
                            productOptions = productOptions,
                            subbrandOptions = subbrandOptions,
                            onChange = { updated ->
                                onUpdateDraft { cur ->
                                    val list = cur.slots.toMutableList()
                                    if (idx in list.indices) list[idx] = updated
                                    cur.copy(slots = list)
                                }
                            },
                            onDelete = {
                                onUpdateDraft { cur ->
                                    val list = cur.slots.filterIndexed { i, _ -> i != idx }
                                    cur.copy(
                                        slots = list,
                                        minRequiredSlots = cur.minRequiredSlots.coerceIn(1, list.size.coerceAtLeast(1))
                                    )
                                }
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            onUpdateDraft { cur ->
                                val nextList = cur.slots + MustHaveSlot()
                                cur.copy(slots = nextList)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("must_have_add_slot_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Slot Wajib / Grup Merge PCode")
                    }
                }
            }
        }

        if (previewEval != null) {
            item(key = "mh_edit_live_preview") {
                BiSectionCard(
                    title = "Pratinjau Evaluasi Langsung",
                    subtitle = if (previewEval.usedDmpPopulation) {
                        "Basis ${previewEval.baseOutletCount} outlet (DMP + transaksi aktif)"
                    } else {
                        "Basis ${previewEval.baseOutletCount} outlet aktif transaksi"
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MustHavePreviewPill(
                            label = "Lolos",
                            value = "${previewEval.compliantCount} (${String.format(Locale.US, "%.1f%%", previewEval.compliancePct)})",
                            color = bi.positive,
                            container = bi.positiveContainer,
                            modifier = Modifier.weight(1f)
                        )
                        MustHavePreviewPill(
                            label = "Hampir Lolos",
                            value = "${previewEval.nearMissCount} toko",
                            color = bi.warning,
                            container = bi.warningContainer,
                            modifier = Modifier.weight(1f)
                        )
                        MustHavePreviewPill(
                            label = "Rata Slot",
                            value = "${String.format(Locale.US, "%.1f", previewEval.avgFulfilledSlots)}/${draft.slots.size}",
                            color = bi.info,
                            container = bi.infoContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item(key = "mh_edit_bottom_actions") {
            CommercialEditorBottomActions(
                saveEnabled = saveEnabled,
                saveLabel = "Simpan Must Have SKU",
                onCancel = onCancel,
                onSave = onSave
            )
        }
    }
}

@Composable
private fun MustHaveSlotEditorCard(
    index: Int,
    slot: MustHaveSlot,
    canDelete: Boolean,
    productOptions: List<MultiCheckOption>,
    subbrandOptions: List<MultiCheckOption>,
    onChange: (MustHaveSlot) -> Unit,
    onDelete: () -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        color = bi.tableHeaderBg,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, if (slot.isMergedPcode) bi.purple.copy(alpha = 0.45f) else bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("must_have_slot_card_$index")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = bi.infoContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "SLOT #${index + 1}",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = bi.info,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    if (slot.isMergedPcode) {
                        Surface(
                            color = bi.purpleContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MergeType,
                                    contentDescription = "Merge PCode",
                                    tint = bi.purple,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Merge ${slot.products.size} PCode",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = bi.purple
                                )
                            }
                        }
                    }
                }
                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("must_have_delete_slot_$index")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Hapus slot ${index + 1}",
                            tint = bi.negative
                        )
                    }
                }
            }

            OutlinedTextField(
                value = slot.label,
                onValueChange = { v -> onChange(slot.copy(label = v)) },
                label = { Text("Nama Slot / Grup SKU") },
                placeholder = { Text("cth: Mie Kuah All Varian (Merge)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SharedMultiCheckDropdownField(
                label = "SKU / Merge PCode",
                placeholder = "Pilih 1 SKU atau >1 PCode untuk digabung",
                options = productOptions,
                selectedValues = slot.products,
                helperText = if (slot.products.size > 1) {
                    "Mode Merge PCode aktif: pembelian ${slot.products.size} SKU ini dijumlahkan menjadi 1 syarat wajib."
                } else {
                    ""
                },
                onApplySelection = { sel ->
                    val autoLabel = if (slot.label.isBlank() && sel.isNotEmpty()) {
                        if (sel.size == 1) {
                            productOptions.firstOrNull { it.value == sel.first() }?.label ?: sel.first()
                        } else {
                            "Merge ${sel.size} PCode"
                        }
                    } else {
                        slot.label
                    }
                    onChange(slot.copy(products = sel, label = autoLabel))
                },
                testTagName = "must_have_slot_products_$index"
            )

            SharedMultiCheckDropdownField(
                label = "Atau Subbrand (Opsional)",
                placeholder = "Kosongkan bila sudah memilih SKU/PCode",
                options = subbrandOptions,
                selectedValues = slot.subbrands,
                onApplySelection = { sel ->
                    val autoLabel = if (slot.label.isBlank() && sel.isNotEmpty()) {
                        sel.joinToString(" / ")
                    } else {
                        slot.label
                    }
                    onChange(slot.copy(subbrands = sel, label = autoLabel))
                },
                testTagName = "must_have_slot_subbrands_$index"
            )

            // Satuan fleksibel: CTN, RCG, PCS, atau Omset (Rp)
            Text(
                text = "Satuan & Batas Minimal Pembelian",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MustHaveUnit.entries.forEach { unit ->
                    val selected = slot.unit == unit
                    FilterChip(
                        selected = selected,
                        onClick = { onChange(slot.copy(unit = unit)) },
                        label = { Text(unit.fullLabel, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = bi.infoContainer,
                            selectedLabelColor = bi.info
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("must_have_slot_${index}_unit_${unit.code.lowercase(Locale.US)}")
                    )
                }
            }

            CommercialNumberInput(
                fieldKey = "${slot.id}_${slot.unit.code}",
                label = "Minimal Pembelian (${slot.unit.shortLabel})",
                initialValue = slot.minValue,
                isDecimal = slot.unit == MustHaveUnit.CARTON || slot.unit == MustHaveUnit.RCG,
                onValueChange = { v -> onChange(slot.copy(minValue = v.coerceAtLeast(0.0))) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("must_have_slot_min_input_$index")
            )
        }
    }
}

@Composable
private fun MustHavePreviewPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    container: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal fun formatMustHaveValue(value: Double, unit: MustHaveUnit): String {
    if (value <= 0.0) return "1x"
    return when (unit) {
        MustHaveUnit.RP -> M245Formatters.compactRp(value)
        MustHaveUnit.PCS -> "${value.roundToLong()} PCS"
        MustHaveUnit.CARTON -> "${if (value % 1.0 == 0.0) value.roundToLong().toString() else String.format(Locale.US, "%.1f", value)} CTN"
        MustHaveUnit.RCG -> "${if (value % 1.0 == 0.0) value.roundToLong().toString() else String.format(Locale.US, "%.1f", value)} RCG"
    }
}
