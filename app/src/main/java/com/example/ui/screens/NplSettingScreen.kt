package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.SettingsHubUiState
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.HkCalendarEngine
import com.example.domain.settings.NplRule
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
import kotlin.math.roundToInt

@Composable
fun NplSettingScreen(
    settingsState: SettingsHubUiState,
    onBack: () -> Unit,
    onStartCreate: () -> Unit,
    onStartEdit: (NplRule) -> Unit,
    onCancelEdit: () -> Unit,
    onUpdateDraft: ((NplRule) -> NplRule) -> Unit,
    onSaveDraft: () -> Unit,
    onToggleActive: (NplRule) -> Unit,
    onDeleteRule: (NplRule) -> Unit,
    onExportConfigCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val editing = settingsState.editingNplRule
    if (editing != null) {
        NplEditorForm(
            draft = editing,
            catalog = settingsState.catalog,
            hkConfig = settingsState.hkConfig,
            isEditMode = settingsState.nplRules.any { it.id == editing.id },
            onUpdateDraft = onUpdateDraft,
            onSave = onSaveDraft,
            onCancel = onCancelEdit,
            modifier = modifier
        )
    } else {
        NplConfigListView(
            rules = settingsState.nplRules,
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
private fun NplConfigListView(
    rules: List<NplRule>,
    hkConfig: HkCalendarConfig,
    onBack: () -> Unit,
    onStartCreate: () -> Unit,
    onStartEdit: (NplRule) -> Unit,
    onToggleActive: (NplRule) -> Unit,
    onDeleteRule: (NplRule) -> Unit,
    onExportConfigCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    var pendingDelete by remember { mutableStateOf<NplRule?>(null) }
    val activeCount = remember(rules) { rules.count { it.isActive } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("npl_setting_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "npl_header") {
            CommercialModuleHeader(
                title = "New Produk Launching",
                subtitle = "$activeCount launching aktif · Distribusi OA, Repeat Order & Karton",
                hasItems = rules.isNotEmpty(),
                testTagPrefix = "npl",
                onBack = onBack,
                onExportCsv = onExportConfigCsv,
                onStartCreate = onStartCreate
            )
        }

        if (rules.isEmpty()) {
            item(key = "npl_empty") {
                CommercialEmptyStateCard(
                    icon = Icons.Default.RocketLaunch,
                    accent = bi.purple,
                    accentContainer = bi.purpleContainer,
                    title = "Belum Ada Pengaturan NPL",
                    description = "Pantau keberhasilan produk baru lewat 3 metrik otomatis: Distribusi Toko Baru (OA & % cakupan DMP), Repeat Order (≥2 faktur), dan Volume Karton.",
                    buttonLabel = "Buat Target NPL",
                    buttonTestTag = "npl_empty_create_button",
                    onCreate = onStartCreate
                )
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (rule.isActive) bi.purple.copy(alpha = 0.4f) else bi.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("npl_rule_card_${rule.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CommercialRuleHeaderRow(
                            badgeText = "NPL",
                            badgeColor = bi.purple,
                            badgeContainer = bi.purpleContainer,
                            name = rule.name,
                            startDate = rule.startDate,
                            endDate = rule.endDate,
                            hkConfig = hkConfig,
                            isActive = rule.isActive,
                            onToggleActive = { onToggleActive(rule) }
                        )
                        CommercialScopePillRow(
                            salesman = rule.salesman,
                            divisi = rule.divisi,
                            subbrands = rule.subbrands,
                            products = rule.products,
                            extraPills = if (rule.minCartonPerOutlet > 0.0) {
                                listOf("Min ${M245Formatters.fmtDec1(rule.minCartonPerOutlet)} Ctn/toko")
                            } else {
                                emptyList()
                            }
                        )
                        HorizontalDivider(color = bi.borderSubtle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NplTargetCol("TARGET OA", if (rule.targetOa > 0) "${rule.targetOa} toko" else "—", Modifier.weight(1f))
                            NplTargetCol("REPEAT ORDER", if (rule.targetRepeatOrder > 0) "${rule.targetRepeatOrder} toko" else "—", Modifier.weight(1f))
                            NplTargetCol("TARGET KARTON", if (rule.targetCarton > 0.0) M245Formatters.fmtKtn(rule.targetCarton) else "—", Modifier.weight(1f))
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

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus NPL \"${target.name}\"?") },
            text = { Text("Aturan New Produk Launching ini akan dihapus permanen.") },
            confirmButton = {
                Button(onClick = { onDeleteRule(target); pendingDelete = null }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun NplTargetCol(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun NplEditorForm(
    draft: NplRule,
    catalog: SharedCatalog,
    hkConfig: HkCalendarConfig,
    isEditMode: Boolean,
    onUpdateDraft: ((NplRule) -> NplRule) -> Unit,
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
            .testTag("npl_editor_form"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "npl_form_header") {
            CommercialEditorHeader(
                title = if (isEditMode) "Edit Target NPL" else "Buat Target NPL",
                subtitle = "Distribusi OA · Repeat Order · Karton · ${if (draftHk.isValidRange) "${draftHk.workingDays} HK" else "— HK"}",
                saveEnabled = !dateInvalid,
                testTagPrefix = "npl",
                onCancel = onCancel,
                onSave = onSave
            )
        }

        item(key = "npl_basic") {
            BiSectionCard(
                title = "Identitas & Periode Launching",
                subtitle = "Tetapkan masa launching dan salesman yang dipantau"
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { v -> onUpdateDraft { it.copy(name = v) } },
                    label = { Text("Nama Program Launching") },
                    placeholder = { Text("Contoh: Launching Varian Rasa Baru Q1") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("npl_name_input")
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
            }
        }

        item(key = "npl_products") {
            BiSectionCard(
                title = "Pilih SKU New Produk Launching",
                subtitle = "Divisi → Subrandname → Produk baru yang dipantau distribusinya"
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

        item(key = "npl_targets") {
            BiSectionCard(
                title = "Target 3 Pilar NPL",
                subtitle = "Realisasi Distribusi OA, Repeat Order (≥2 faktur) & Karton dihitung otomatis dari LBP & DMP"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CommercialNumberInput(
                        fieldKey = "${draft.id}_oa",
                        label = "Target Distribusi OA",
                        initialValue = draft.targetOa.toDouble(),
                        isDecimal = false,
                        onValueChange = { v -> onUpdateDraft { it.copy(targetOa = v.roundToInt()) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("npl_target_oa_input")
                    )
                    CommercialNumberInput(
                        fieldKey = "${draft.id}_ro",
                        label = "Target Repeat Order",
                        initialValue = draft.targetRepeatOrder.toDouble(),
                        isDecimal = false,
                        onValueChange = { v -> onUpdateDraft { it.copy(targetRepeatOrder = v.roundToInt()) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("npl_target_ro_input")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CommercialNumberInput(
                        fieldKey = "${draft.id}_ctn",
                        label = "Target Volume Karton",
                        initialValue = draft.targetCarton,
                        isDecimal = true,
                        onValueChange = { v -> onUpdateDraft { it.copy(targetCarton = v) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("npl_target_carton_input")
                    )
                    CommercialNumberInput(
                        fieldKey = "${draft.id}_min_ctn",
                        label = "Min Ctn/Toko (Opsional)",
                        initialValue = draft.minCartonPerOutlet,
                        isDecimal = true,
                        onValueChange = { v -> onUpdateDraft { it.copy(minCartonPerOutlet = v) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "npl_bottom") {
            CommercialEditorBottomActions(
                saveEnabled = !dateInvalid,
                saveLabel = "Simpan Target NPL",
                onCancel = onCancel,
                onSave = onSave
            )
        }
    }
}
