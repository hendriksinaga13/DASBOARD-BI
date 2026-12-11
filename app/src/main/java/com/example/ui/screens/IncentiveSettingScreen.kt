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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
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
import com.example.domain.settings.IncentiveKpiBonus
import com.example.domain.settings.IncentiveRule
import com.example.domain.settings.IncentiveRuleEngine
import com.example.domain.settings.IncentiveTierItem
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
import com.example.ui.components.SharedCascadingProductHierarchy
import com.example.ui.components.SharedDatePickerField
import com.example.ui.components.SharedSalesmanDropdown
import com.example.ui.components.TargetDateRangeHkBanner
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

@Composable
fun IncentiveSettingScreen(
    settingsState: SettingsHubUiState,
    onBack: () -> Unit,
    onStartCreate: () -> Unit,
    onStartEdit: (IncentiveRule) -> Unit,
    onCancelEdit: () -> Unit,
    onUpdateDraft: ((IncentiveRule) -> IncentiveRule) -> Unit,
    onSaveDraft: () -> Unit,
    onToggleActive: (IncentiveRule) -> Unit,
    onDeleteRule: (IncentiveRule) -> Unit,
    onExportConfigCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val editing = settingsState.editingIncentiveRule
    if (editing != null) {
        IncentiveEditorForm(
            draft = editing,
            catalog = settingsState.catalog,
            hkConfig = settingsState.hkConfig,
            isEditMode = settingsState.incentiveRules.any { it.id == editing.id },
            onUpdateDraft = onUpdateDraft,
            onSave = onSaveDraft,
            onCancel = onCancelEdit,
            modifier = modifier
        )
    } else {
        IncentiveConfigListView(
            rules = settingsState.incentiveRules,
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
private fun IncentiveConfigListView(
    rules: List<IncentiveRule>,
    hkConfig: HkCalendarConfig,
    onBack: () -> Unit,
    onStartCreate: () -> Unit,
    onStartEdit: (IncentiveRule) -> Unit,
    onToggleActive: (IncentiveRule) -> Unit,
    onDeleteRule: (IncentiveRule) -> Unit,
    onExportConfigCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    var pendingDelete by remember { mutableStateOf<IncentiveRule?>(null) }
    val activeCount = remember(rules) { rules.count { it.isActive } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("incentive_setting_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "inc_header") {
            CommercialModuleHeader(
                title = "Insentif Setting",
                subtitle = "$activeCount skema aktif · Tier % Target + Bonus KPI",
                hasItems = rules.isNotEmpty(),
                testTagPrefix = "incentive",
                onBack = onBack,
                onExportCsv = onExportConfigCsv,
                onStartCreate = onStartCreate
            )
        }

        if (rules.isEmpty()) {
            item(key = "inc_empty") {
                CommercialEmptyStateCard(
                    icon = Icons.Default.Payments,
                    accent = bi.positive,
                    accentContainer = bi.positiveContainer,
                    title = "Belum Ada Skema Insentif",
                    description = "Atur kombinasi tier persentase pencapaian target omset dan bonus nominal per KPI (OA, EC, IPT, HHT, Karton). Estimasi payout per salesman otomatis dihitung di Dashboard Executive.",
                    buttonLabel = "Buat Skema Insentif",
                    buttonTestTag = "incentive_empty_create_button",
                    onCreate = onStartCreate
                )
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                IncentiveRuleCard(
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
            title = { Text("Hapus Skema \"${target.name}\"?") },
            text = { Text("Skema insentif ini akan dihapus permanen dari penyimpanan lokal.") },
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
private fun IncentiveRuleCard(
    rule: IncentiveRule,
    hkConfig: HkCalendarConfig,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    val bi = LocalBiColors.current
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (rule.isActive) bi.positive.copy(alpha = 0.4f) else bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("incentive_rule_card_${rule.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CommercialRuleHeaderRow(
                badgeText = "INSENTIF",
                badgeColor = bi.positive,
                badgeContainer = bi.positiveContainer,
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
                    add("${rule.tiers.size} Tier %")
                    add("${rule.kpiBonuses.size} Bonus KPI")
                    if (rule.referenceTargetOmset > 0.0) {
                        add("Acuan: ${M245Formatters.compactRp(rule.referenceTargetOmset, false)}")
                    }
                }
            )

            HorizontalDivider(color = bi.borderSubtle)

            if (rule.tiers.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rule.tiers.sortedBy { it.minPct }.forEach { t ->
                        val rangeTxt = if (t.maxPct != null) "${t.minPct.toInt()}–${t.maxPct.toInt()}%" else "≥${t.minPct.toInt()}%"
                        val valTxt = if (t.isPercentOfOmset) "${t.rewardValue}% Oms" else M245Formatters.compactRp(t.rewardValue, false)
                        Surface(
                            color = bi.positiveContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text(
                                text = "$rangeTxt → $valTxt",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = bi.positive,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (rule.kpiBonuses.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rule.kpiBonuses.forEach { k ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text(
                                text = "${k.metricName} ≥${M245Formatters.fmtDec1(k.minTarget)}: +${M245Formatters.compactRp(k.bonusRp, false)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IncentiveEditorForm(
    draft: IncentiveRule,
    catalog: SharedCatalog,
    hkConfig: HkCalendarConfig,
    isEditMode: Boolean,
    onUpdateDraft: ((IncentiveRule) -> IncentiveRule) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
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
            .testTag("incentive_editor_form"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "inc_form_header") {
            CommercialEditorHeader(
                title = if (isEditMode) "Edit Skema Insentif" else "Buat Skema Insentif",
                subtitle = "${draft.tiers.size} Tier % · ${draft.kpiBonuses.size} KPI · ${if (draftHk.isValidRange) "${draftHk.workingDays} HK" else "— HK"}",
                saveEnabled = !dateInvalid,
                testTagPrefix = "incentive",
                onCancel = onCancel,
                onSave = onSave
            )
        }

        item(key = "inc_basic") {
            BiSectionCard(
                title = "Identitas & Periode Insentif",
                subtitle = "Otomatis sinkron dengan Target Omset salesman (atau isi target acuan cadangan)"
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { v -> onUpdateDraft { it.copy(name = v) } },
                    label = { Text("Nama Skema Insentif") },
                    placeholder = { Text("Contoh: Skema Insentif Reguler Maret") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("incentive_name_input")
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
                CommercialNumberInput(
                    fieldKey = "${draft.id}_ref_target",
                    label = "Target Omset Acuan / Salesman (Opsional jika Target Setting kosong)",
                    initialValue = draft.referenceTargetOmset,
                    isDecimal = false,
                    onValueChange = { v -> onUpdateDraft { it.copy(referenceTargetOmset = v) } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 1. Tier Persentase Pencapaian Target
        item(key = "inc_tiers") {
            BiSectionCard(
                title = "Tier Persentase Pencapaian Target",
                subtitle = "Atur rentang % capaian omset dan hadiah (Nominal Rp atau % dari Omset)"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    draft.tiers.forEachIndexed { idx, tier ->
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
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Tier #${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = bi.positive
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = !tier.isPercentOfOmset,
                                            onClick = {
                                                onUpdateDraft { cur ->
                                                    cur.copy(tiers = cur.tiers.map { if (it.id == tier.id) it.copy(isPercentOfOmset = false) else it })
                                                }
                                            },
                                            label = { Text("Rp", style = MaterialTheme.typography.labelSmall) }
                                        )
                                        FilterChip(
                                            selected = tier.isPercentOfOmset,
                                            onClick = {
                                                onUpdateDraft { cur ->
                                                    cur.copy(tiers = cur.tiers.map { if (it.id == tier.id) it.copy(isPercentOfOmset = true) else it })
                                                }
                                            },
                                            label = { Text("% Oms", style = MaterialTheme.typography.labelSmall) }
                                        )
                                        IconButton(
                                            onClick = {
                                                onUpdateDraft { cur -> cur.copy(tiers = cur.tiers.filterNot { it.id == tier.id }) }
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Tier", tint = bi.negative)
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CommercialNumberInput(
                                        fieldKey = "${tier.id}_min",
                                        label = "Min %",
                                        initialValue = tier.minPct,
                                        isDecimal = true,
                                        onValueChange = { v ->
                                            onUpdateDraft { cur ->
                                                cur.copy(tiers = cur.tiers.map { if (it.id == tier.id) it.copy(minPct = v) else it })
                                            }
                                        },
                                        modifier = Modifier.weight(0.9f)
                                    )
                                    CommercialNumberInput(
                                        fieldKey = "${tier.id}_max",
                                        label = "Max % (kosong=∞)",
                                        initialValue = tier.maxPct ?: 0.0,
                                        isDecimal = true,
                                        onValueChange = { v ->
                                            onUpdateDraft { cur ->
                                                cur.copy(tiers = cur.tiers.map { if (it.id == tier.id) it.copy(maxPct = if (v > 0.0) v else null) else it })
                                            }
                                        },
                                        modifier = Modifier.weight(0.95f)
                                    )
                                    CommercialNumberInput(
                                        fieldKey = "${tier.id}_val",
                                        label = if (tier.isPercentOfOmset) "Komisi %" else "Nominal Rp",
                                        initialValue = tier.rewardValue,
                                        isDecimal = tier.isPercentOfOmset,
                                        onValueChange = { v ->
                                            onUpdateDraft { cur ->
                                                cur.copy(tiers = cur.tiers.map { if (it.id == tier.id) it.copy(rewardValue = v) else it })
                                            }
                                        },
                                        modifier = Modifier.weight(1.25f)
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val nextMin = (draft.tiers.maxOfOrNull { it.minPct } ?: 80.0) + 15.0
                            onUpdateDraft { cur ->
                                cur.copy(tiers = cur.tiers + IncentiveTierItem(minPct = nextMin, maxPct = null, rewardValue = 500_000.0))
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("incentive_add_tier_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Baris Tier % Target")
                    }
                }
            }
        }

        // 2. Bonus Nominal per KPI
        item(key = "inc_kpi_bonuses") {
            BiSectionCard(
                title = "Bonus Nominal per KPI",
                subtitle = "Tambahkan bonus Rp tetap jika salesman mencapai target KPI (OA, EC, IPT, HHT, Karton, RO)"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IncentiveRuleEngine.KPI_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = draft.kpiBonuses.any { it.metricName.equals(preset, ignoreCase = true) },
                                onClick = {
                                    onUpdateDraft { cur ->
                                        cur.copy(
                                            kpiBonuses = cur.kpiBonuses + IncentiveKpiBonus(
                                                metricName = preset,
                                                minTarget = if (preset == "HHT") 60.0 else 10.0,
                                                bonusRp = 200_000.0
                                            )
                                        )
                                    }
                                },
                                label = { Text("+ $preset", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("incentive_kpi_preset_${preset.lowercase()}")
                            )
                        }
                    }

                    draft.kpiBonuses.forEach { bonus ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, bi.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = bonus.metricName,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.width(56.dp)
                                )
                                CommercialNumberInput(
                                    fieldKey = "${bonus.id}_min",
                                    label = if (bonus.metricName == "HHT") "Min %" else "Min KPI",
                                    initialValue = bonus.minTarget,
                                    isDecimal = true,
                                    onValueChange = { v ->
                                        onUpdateDraft { cur ->
                                            cur.copy(kpiBonuses = cur.kpiBonuses.map { if (it.id == bonus.id) it.copy(minTarget = v) else it })
                                        }
                                    },
                                    modifier = Modifier.weight(0.95f)
                                )
                                CommercialNumberInput(
                                    fieldKey = "${bonus.id}_rp",
                                    label = "Bonus Rp",
                                    initialValue = bonus.bonusRp,
                                    isDecimal = false,
                                    onValueChange = { v ->
                                        onUpdateDraft { cur ->
                                            cur.copy(kpiBonuses = cur.kpiBonuses.map { if (it.id == bonus.id) it.copy(bonusRp = v) else it })
                                        }
                                    },
                                    modifier = Modifier.weight(1.2f)
                                )
                                IconButton(
                                    onClick = {
                                        onUpdateDraft { cur -> cur.copy(kpiBonuses = cur.kpiBonuses.filterNot { it.id == bonus.id }) }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Bonus KPI", tint = bi.negative)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Cakupan Produk Opsional
        item(key = "inc_products") {
            BiSectionCard(
                title = "Cakupan Produk (Opsional)",
                subtitle = "Kosongkan bila insentif berlaku untuk seluruh produk"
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

        item(key = "inc_bottom") {
            CommercialEditorBottomActions(
                saveEnabled = !dateInvalid,
                saveLabel = "Simpan Skema Insentif",
                onCancel = onCancel,
                onSave = onSave
            )
        }
    }
}
