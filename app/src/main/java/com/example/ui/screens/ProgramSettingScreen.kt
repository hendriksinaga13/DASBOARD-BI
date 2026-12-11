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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.SettingsHubUiState
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.HkCalendarEngine
import com.example.domain.settings.ProgramBasisUnit
import com.example.domain.settings.ProgramRewardType
import com.example.domain.settings.PromoProgramRule
import com.example.domain.settings.PromoStrataTier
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
import com.example.ui.components.SegmentedSelector
import com.example.ui.components.SharedCascadingProductHierarchy
import com.example.ui.components.SharedDatePickerField
import com.example.ui.components.SharedMultiCheckDropdownField
import com.example.ui.components.SharedSalesmanDropdown
import com.example.ui.components.TargetDateRangeHkBanner
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

@Composable
fun ProgramSettingScreen(
    settingsState: SettingsHubUiState,
    onBack: () -> Unit,
    onStartCreate: () -> Unit,
    onStartEdit: (PromoProgramRule) -> Unit,
    onCancelEdit: () -> Unit,
    onUpdateDraft: ((PromoProgramRule) -> PromoProgramRule) -> Unit,
    onSaveDraft: () -> Unit,
    onToggleActive: (PromoProgramRule) -> Unit,
    onDeleteRule: (PromoProgramRule) -> Unit,
    onExportConfigCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val editing = settingsState.editingProgramRule
    if (editing != null) {
        ProgramEditorForm(
            draft = editing,
            catalog = settingsState.catalog,
            hkConfig = settingsState.hkConfig,
            isEditMode = settingsState.programRules.any { it.id == editing.id },
            onUpdateDraft = onUpdateDraft,
            onSave = onSaveDraft,
            onCancel = onCancelEdit,
            modifier = modifier
        )
    } else {
        ProgramConfigListView(
            rules = settingsState.programRules,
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

@Composable
private fun ProgramConfigListView(
    rules: List<PromoProgramRule>,
    hkConfig: HkCalendarConfig,
    onBack: () -> Unit,
    onStartCreate: () -> Unit,
    onStartEdit: (PromoProgramRule) -> Unit,
    onToggleActive: (PromoProgramRule) -> Unit,
    onDeleteRule: (PromoProgramRule) -> Unit,
    onExportConfigCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    var pendingDelete by remember { mutableStateOf<PromoProgramRule?>(null) }
    val activeCount = remember(rules) { rules.count { it.isActive } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("program_setting_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "prg_header") {
            CommercialModuleHeader(
                title = "Program Berjalan",
                subtitle = "$activeCount program aktif · Strata Diskon, Cashback & Hadiah",
                hasItems = rules.isNotEmpty(),
                testTagPrefix = "program",
                onBack = onBack,
                onExportCsv = onExportConfigCsv,
                onStartCreate = onStartCreate
            )
        }

        if (rules.isEmpty()) {
            item(key = "prg_empty") {
                CommercialEmptyStateCard(
                    icon = Icons.Default.Campaign,
                    accent = bi.info,
                    accentContainer = bi.infoContainer,
                    title = "Belum Ada Program Berjalan",
                    description = "Rancang program strata pembelian outlet (Diskon %, Cashback Rp, atau Hadiah). Sistem otomatis mengelompokkan outlet lolos strata dan mendeteksi outlet hampir lolos di Dashboard Executive.",
                    buttonLabel = "Buat Program Berjalan",
                    buttonTestTag = "program_empty_create_button",
                    onCreate = onStartCreate
                )
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                ProgramRuleCard(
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
            title = { Text("Hapus Program \"${target.name}\"?") },
            text = { Text("Aturan Program Berjalan ini akan dihapus permanen.") },
            confirmButton = {
                Button(onClick = { onDeleteRule(target); pendingDelete = null }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgramRuleCard(
    rule: PromoProgramRule,
    hkConfig: HkCalendarConfig,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    val bi = LocalBiColors.current
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (rule.isActive) bi.info.copy(alpha = 0.45f) else bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("program_rule_card_${rule.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CommercialRuleHeaderRow(
                badgeText = "PROGRAM",
                badgeColor = bi.info,
                badgeContainer = bi.infoContainer,
                name = rule.name,
                startDate = rule.startDate,
                endDate = rule.endDate,
                hkConfig = hkConfig,
                isActive = rule.isActive,
                onToggleActive = onToggleActive
            )
            CommercialScopePillRow(
                salesman = rule.salesman,
                divisi = rule.divisi,
                subbrands = rule.subbrands,
                products = rule.products,
                extraPills = buildList {
                    add("Basis: ${rule.basisUnit.label}")
                    if (rule.channels.isNotEmpty()) add("Channel: ${rule.channels.size}")
                    if (rule.outletTypes.isNotEmpty()) add("Tipe: ${rule.outletTypes.size}")
                }
            )
            HorizontalDivider(color = bi.borderSubtle)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rule.strata.sortedBy { it.minValue }.forEach { s ->
                    val minTxt = if (rule.basisUnit == ProgramBasisUnit.OMSET_RP) {
                        M245Formatters.compactRp(s.minValue, false)
                    } else {
                        "${M245Formatters.fmtDec1(s.minValue)} Ctn"
                    }
                    Surface(
                        color = bi.infoContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Text(
                            text = "${s.label} (≥$minTxt) → ${s.rewardDisplayText()}",
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = bi.info,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            CommercialRuleFooterRow(
                isActive = rule.isActive,
                ruleName = rule.name,
                onEdit = onEdit,
                onDelete = onDelete
            )
        }
    }
}

@Composable
private fun ProgramEditorForm(
    draft: PromoProgramRule,
    catalog: SharedCatalog,
    hkConfig: HkCalendarConfig,
    isEditMode: Boolean,
    onUpdateDraft: ((PromoProgramRule) -> PromoProgramRule) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val dateInvalid = draft.startDate.isNotBlank() && draft.endDate.isNotBlank() && draft.endDate < draft.startDate
    val draftHk = remember(draft.startDate, draft.endDate, hkConfig) {
        HkCalendarEngine.calculateRange(draft.startDate, draft.endDate, hkConfig)
    }

    val channelOptions = remember(catalog.channels) {
        catalog.channels.map { MultiCheckOption(it, it) }
    }
    val typeOptions = remember(catalog.outletTypes) {
        catalog.outletTypes.map { MultiCheckOption(it, it) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("program_editor_form"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "prg_form_header") {
            CommercialEditorHeader(
                title = if (isEditMode) "Edit Program Berjalan" else "Buat Program Berjalan",
                subtitle = "${draft.strata.size} Strata · ${draft.basisUnit.label} · ${if (draftHk.isValidRange) "${draftHk.workingDays} HK" else "— HK"}",
                saveEnabled = !dateInvalid,
                testTagPrefix = "program",
                onCancel = onCancel,
                onSave = onSave
            )
        }

        item(key = "prg_basic") {
            BiSectionCard(
                title = "Identitas & Masa Berlaku Program",
                subtitle = "Tetapkan periode program dan filter peserta (Salesman, Channel, Tipe Outlet)"
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { v -> onUpdateDraft { it.copy(name = v) } },
                    label = { Text("Nama Program Berjalan") },
                    placeholder = { Text("Contoh: Promo Strata Grosir Q1") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("program_name_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SharedDatePickerField(
                        label = "Start Date",
                        isoDate = draft.startDate,
                        onDateSelected = { sel ->
                            onUpdateDraft { cur ->
                                val nextEnd = if (cur.endDate.isNotBlank() && cur.endDate < sel) sel else cur.endDate
                                cur.copy(startDate = sel, endDate = nextEnd)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SharedDatePickerField(
                        label = "End Date",
                        isoDate = draft.endDate,
                        onDateSelected = { sel -> onUpdateDraft { it.copy(endDate = sel) } },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (dateInvalid) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("End date tidak boleh lebih awal dari Start date.", style = MaterialTheme.typography.bodySmall, color = bi.negative)
                } else if (draft.startDate.isNotBlank() && draft.endDate.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    TargetDateRangeHkBanner(draft.startDate, draft.endDate, hkConfig)
                }
                Spacer(modifier = Modifier.height(10.dp))
                SharedSalesmanDropdown(
                    selectedSalesman = draft.salesman,
                    salesmen = catalog.salesmen,
                    onSelect = { sm -> onUpdateDraft { it.copy(salesman = sm) } },
                    allowAllOption = true,
                    label = "Salesman"
                )
                Spacer(modifier = Modifier.height(10.dp))
                SharedMultiCheckDropdownField(
                    label = "Channel (Opsional)",
                    placeholder = "Semua Channel",
                    options = channelOptions,
                    selectedValues = draft.channels,
                    enabled = channelOptions.isNotEmpty(),
                    onApplySelection = { ch -> onUpdateDraft { it.copy(channels = ch) } }
                )
                Spacer(modifier = Modifier.height(10.dp))
                SharedMultiCheckDropdownField(
                    label = "Tipe Outlet (Opsional)",
                    placeholder = "Semua Tipe Outlet",
                    options = typeOptions,
                    selectedValues = draft.outletTypes,
                    enabled = typeOptions.isNotEmpty(),
                    onApplySelection = { tp -> onUpdateDraft { it.copy(outletTypes = tp) } }
                )
            }
        }

        item(key = "prg_products") {
            BiSectionCard(
                title = "Cakupan Produk Program (Opsional)",
                subtitle = "Kosongkan jika berlaku untuk semua produk"
            ) {
                SharedCascadingProductHierarchy(
                    catalog = catalog,
                    selectedDivisi = draft.divisi,
                    selectedSubbrands = draft.subbrands,
                    selectedProducts = draft.products,
                    onHierarchyChanged = { d, s, p ->
                        onUpdateDraft { it.copy(divisi = d, subbrands = s, products = p) }
                    }
                )
            }
        }

        item(key = "prg_strata") {
            BiSectionCard(
                title = "Skema Strata Diskon / Cashback / Hadiah",
                subtitle = "Pilih basis akumulasi pembelian outlet dan atur setiap tingkat strata"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Basis Strata",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    SegmentedSelector(
                        options = ProgramBasisUnit.entries,
                        selected = draft.basisUnit,
                        labelOf = { it.label },
                        onSelect = { unit -> onUpdateDraft { it.copy(basisUnit = unit) } }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    draft.strata.forEachIndexed { idx, tier ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, bi.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = tier.label,
                                        onValueChange = { v ->
                                            onUpdateDraft { cur ->
                                                cur.copy(strata = cur.strata.map { if (it.id == tier.id) it.copy(label = v) else it })
                                            }
                                        },
                                        label = { Text("Nama Strata #${idx + 1}", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            onUpdateDraft { cur -> cur.copy(strata = cur.strata.filterNot { it.id == tier.id }) }
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Strata", tint = bi.negative)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ProgramRewardType.entries.forEach { rType ->
                                        FilterChip(
                                            selected = tier.rewardType == rType,
                                            onClick = {
                                                onUpdateDraft { cur ->
                                                    cur.copy(strata = cur.strata.map { if (it.id == tier.id) it.copy(rewardType = rType) else it })
                                                }
                                            },
                                            label = { Text(rType.label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CommercialNumberInput(
                                        fieldKey = "${tier.id}_min",
                                        label = if (draft.basisUnit == ProgramBasisUnit.OMSET_RP) "Min Omset (Rp)" else "Min Karton",
                                        initialValue = tier.minValue,
                                        isDecimal = draft.basisUnit == ProgramBasisUnit.CARTON,
                                        onValueChange = { v ->
                                            onUpdateDraft { cur ->
                                                cur.copy(strata = cur.strata.map { if (it.id == tier.id) it.copy(minValue = v) else it })
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (tier.rewardType == ProgramRewardType.GIFT_ITEM) {
                                        OutlinedTextField(
                                            value = tier.giftDescription,
                                            onValueChange = { v ->
                                                onUpdateDraft { cur ->
                                                    cur.copy(strata = cur.strata.map { if (it.id == tier.id) it.copy(giftDescription = v) else it })
                                                }
                                            },
                                            label = { Text("Nama Hadiah", fontSize = 11.sp) },
                                            placeholder = { Text("Mis: 1 Ctn Bonus") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        CommercialNumberInput(
                                            fieldKey = "${tier.id}_rval",
                                            label = if (tier.rewardType == ProgramRewardType.DISCOUNT_PCT) "Diskon (%)" else "Cashback (Rp)",
                                            initialValue = tier.rewardValue,
                                            isDecimal = tier.rewardType == ProgramRewardType.DISCOUNT_PCT,
                                            onValueChange = { v ->
                                                onUpdateDraft { cur ->
                                                    cur.copy(strata = cur.strata.map { if (it.id == tier.id) it.copy(rewardValue = v) else it })
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val nextIdx = draft.strata.size + 1
                            val lastMin = draft.strata.maxOfOrNull { it.minValue } ?: 0.0
                            val step = if (draft.basisUnit == ProgramBasisUnit.OMSET_RP) 5_000_000.0 else 25.0
                            onUpdateDraft { cur ->
                                cur.copy(
                                    strata = cur.strata + PromoStrataTier(
                                        label = "Strata $nextIdx",
                                        minValue = lastMin + step,
                                        rewardType = ProgramRewardType.DISCOUNT_PCT,
                                        rewardValue = 2.0 + nextIdx
                                    )
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("program_add_strata_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Tingkat Strata")
                    }
                }
            }
        }

        item(key = "prg_bottom") {
            CommercialEditorBottomActions(
                saveEnabled = !dateInvalid,
                saveLabel = "Simpan Program Berjalan",
                onCancel = onCancel,
                onSave = onSave
            )
        }
    }
}
