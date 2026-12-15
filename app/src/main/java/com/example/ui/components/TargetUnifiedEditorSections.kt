package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.settings.DivisionTargetEntry
import com.example.domain.settings.DynamicKpiRule
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.LinkedSettingCategory
import com.example.domain.settings.LinkedSettingTargetEntry
import com.example.domain.settings.MustHaveRule
import com.example.domain.settings.NplRule
import com.example.domain.settings.ProductivityMetricEntry
import com.example.domain.settings.PromoProgramRule
import com.example.domain.settings.SettingModule
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Pilar 1 Modul Target Setting:
 * Target Omset per Divisi (Div 5, 6, 8, 16 / otomatis dari data LBP) dengan
 * penjumlahan Total Omset otomatis ([total; automate total]).
 */
@Composable
fun TargetDivisionOmsetCard(
    ruleId: String,
    divisionTargets: List<DivisionTargetEntry>,
    availableDivisions: List<String>,
    onUpdateDivisions: (List<DivisionTargetEntry>) -> Unit
) {
    val bi = LocalBiColors.current
    var showAddDivisionDialog by remember { mutableStateOf(false) }
    var customDivisionName by remember { mutableStateOf("") }

    val totalAutoOmset = remember(divisionTargets) {
        divisionTargets.sumOf { if (it.targetOmset.isFinite() && it.targetOmset > 0.0) it.targetOmset else 0.0 }
    }

    BiSectionCard(
        title = "OMSET PER DIVISI",
        subtitle = "Isi target per divisi — Total Omset dihitung otomatis"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            divisionTargets.forEachIndexed { idx, entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.width(86.dp)
                    ) {
                        Text(
                            text = formatDivLabel(entry.division),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                        )
                    }
                    UnifiedNumericField(
                        fieldKey = "${ruleId}_div_${entry.division}",
                        label = "Target Omset (Rp)",
                        initialValue = entry.targetOmset,
                        isDecimal = false,
                        onValueChange = { nextVal ->
                            val next = divisionTargets.toMutableList()
                            next[idx] = entry.copy(targetOmset = nextVal)
                            onUpdateDivisions(next)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("target_div_input_${entry.division}")
                    )
                    if (divisionTargets.size > 1) {
                        IconButton(
                            onClick = {
                                onUpdateDivisions(divisionTargets.filterIndexed { i, _ -> i != idx })
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Hapus divisi ${entry.division}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Quick add division button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = {
                        customDivisionName = ""
                        showAddDivisionDialog = true
                    },
                    modifier = Modifier.testTag("target_add_division_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah Divisi")
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            // Auto-calculated Total Omset banner ([total; automate total])
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("target_auto_total_omset_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TOTAL OMSET (OTOMATIS)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "${divisionTargets.count { it.targetOmset > 0.0 }} dari ${divisionTargets.size} divisi terisi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = M245Formatters.fullRp(totalAutoOmset),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        if (totalAutoOmset >= 1_000_000.0) {
                            Text(
                                text = M245Formatters.compactRp(totalAutoOmset),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDivisionDialog) {
        val existingLower = divisionTargets.map { it.division.trim().lowercase() }.toSet()
        val suggestions = availableDivisions.filter { it.trim().lowercase() !in existingLower }
        AlertDialog(
            onDismissRequest = { showAddDivisionDialog = false },
            title = { Text("Tambah Divisi Omset") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (suggestions.isNotEmpty()) {
                        Text(
                            text = "Pilih dari data LBP/Produk:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(suggestions) { div ->
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.clickable {
                                        onUpdateDivisions(divisionTargets + DivisionTargetEntry(division = div, targetOmset = 0.0))
                                        showAddDivisionDialog = false
                                    }
                                ) {
                                    Text(
                                        text = formatDivLabel(div),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customDivisionName,
                        onValueChange = { customDivisionName = it },
                        label = { Text("Atau ketik kode/nama Divisi") },
                        placeholder = { Text("Contoh: 5, 6, 8, 16") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = customDivisionName.trim()
                        if (clean.isNotEmpty() && clean.lowercase() !in existingLower) {
                            onUpdateDivisions(divisionTargets + DivisionTargetEntry(division = clean, targetOmset = 0.0))
                        }
                        showAddDivisionDialog = false
                    },
                    enabled = customDivisionName.trim().isNotEmpty()
                ) {
                    Text("Tambahkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDivisionDialog = false }) { Text("Batal") }
            }
        )
    }
}

/**
 * Pilar 2 Modul Target Setting:
 * PRODUKTIVITAS dengan 5 kelompok terintegrasi:
 * 1. GLOBAL (EC, OA, IPT, HHT)
 * 2. PRODUK FOKUS (Liat Setting -> OMSET, EC, OA)
 * 3. NPL (Liat Setting -> OA, EC)
 * 4. MUST HAVE SKU (Liat Setting -> OA, EC)
 * 5. PROGRAM BERJALAN (Liat Setting -> OA, EC)
 */
@Composable
fun TargetProductivityFivePillarCard(
    ruleId: String,
    globalMetrics: List<ProductivityMetricEntry>,
    linkedTargets: List<LinkedSettingTargetEntry>,
    focusRules: List<FocusProductRule>,
    nplRules: List<NplRule>,
    mustHaveRules: List<MustHaveRule>,
    programRules: List<PromoProgramRule>,
    dynamicKpiRules: List<DynamicKpiRule> = emptyList(),
    onUpdateGlobalMetrics: (List<ProductivityMetricEntry>) -> Unit,
    onUpdateLinkedTargets: (List<LinkedSettingTargetEntry>) -> Unit,
    onOpenLinkedModule: (SettingModule) -> Unit
) {
    val bi = LocalBiColors.current
    var activePillar by remember { mutableIntStateOf(0) } // 0=GLOBAL, 1=FOKUS, 2=NPL, 3=MUST_HAVE, 4=PROGRAM, 5=DYNAMIC_KPI

    val activeFocus = remember(focusRules) { focusRules.filter { it.isActive } }
    val activeNpl = remember(nplRules) { nplRules.filter { it.isActive } }
    val activeMustHave = remember(mustHaveRules) { mustHaveRules.filter { it.isActive } }
    val activePrograms = remember(programRules) { programRules.filter { it.isActive } }
    val activeDynamicKpis = remember(dynamicKpiRules) { dynamicKpiRules.filter { it.isActive && it.showInTargetSetting } }

    fun getGlobalMetricVal(name: String): Double =
        globalMetrics.firstOrNull { it.name.equals(name, ignoreCase = true) }?.targetValue ?: 0.0

    fun setGlobalMetricVal(name: String, value: Double) {
        val list = globalMetrics.toMutableList()
        val idx = list.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (idx >= 0) {
            list[idx] = list[idx].copy(targetValue = value)
        } else {
            list.add(ProductivityMetricEntry(name = name, targetValue = value))
        }
        onUpdateGlobalMetrics(list)
    }

    fun getLinkedEntry(cat: LinkedSettingCategory, rId: String, rName: String): LinkedSettingTargetEntry {
        return linkedTargets.firstOrNull { it.category == cat && it.ruleId == rId }
            ?: LinkedSettingTargetEntry(category = cat, ruleId = rId, ruleName = rName)
    }

    fun upsertLinkedEntry(updated: LinkedSettingTargetEntry) {
        val list = linkedTargets.toMutableList()
        val idx = list.indexOfFirst { it.category == updated.category && it.ruleId == updated.ruleId }
        if (idx >= 0) {
            list[idx] = updated
        } else {
            list.add(updated)
        }
        onUpdateLinkedTargets(list)
    }

    val pillarTabs = listOf(
        Triple(0, "GLOBAL", globalMetrics.count { it.targetValue > 0.0 }),
        Triple(1, "PRODUK FOKUS", linkedTargets.count { it.category == LinkedSettingCategory.PRODUK_FOKUS && it.hasAnyTarget }),
        Triple(2, "NPL", linkedTargets.count { it.category == LinkedSettingCategory.NPL && it.hasAnyTarget }),
        Triple(3, "MUST HAVE SKU", linkedTargets.count { it.category == LinkedSettingCategory.MUST_HAVE && it.hasAnyTarget }),
        Triple(4, "PROGRAM BERJALAN", linkedTargets.count { it.category == LinkedSettingCategory.PROGRAM_BERJALAN && it.hasAnyTarget }),
        Triple(5, "KPI DINAMIS", linkedTargets.count { it.category == LinkedSettingCategory.DYNAMIC_KPI && it.hasAnyTarget })
    )

    BiSectionCard(
        title = "PRODUKTIVITAS",
        subtitle = "Global (EC, OA, IPT, HHT) + terhubung langsung ke Fokus, NPL, Must Have, Program & KPI Dinamis"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 5-pillar horizontal pill selector
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(pillarTabs, key = { it.first }) { (idx, label, filledCount) ->
                    val selected = activePillar == idx
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else bi.borderSubtle
                        ),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clickable { activePillar = idx }
                            .testTag("target_prod_tab_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (filledCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "$filledCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            when (activePillar) {
                0 -> {
                    // GLOBAL: EC, OA, IPT, HHT
                    Text(
                        text = "Target Produktivitas Global Salesman",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UnifiedNumericField(
                            fieldKey = "${ruleId}_global_ec",
                            label = "EC (Efektif Call/HK)",
                            initialValue = getGlobalMetricVal("EC"),
                            isDecimal = true,
                            onValueChange = { setGlobalMetricVal("EC", it) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("target_global_ec_input")
                        )
                        UnifiedNumericField(
                            fieldKey = "${ruleId}_global_oa",
                            label = "OA (Outlet Aktif)",
                            initialValue = getGlobalMetricVal("OA"),
                            isDecimal = false,
                            onValueChange = { setGlobalMetricVal("OA", it) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("target_global_oa_input")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UnifiedNumericField(
                            fieldKey = "${ruleId}_global_ipt",
                            label = "IPT (SKU/Faktur)",
                            initialValue = getGlobalMetricVal("IPT"),
                            isDecimal = true,
                            onValueChange = { setGlobalMetricVal("IPT", it) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("target_global_ipt_input")
                        )
                        UnifiedNumericField(
                            fieldKey = "${ruleId}_global_hht",
                            label = "HHT (Coverage %)",
                            initialValue = getGlobalMetricVal("HHT"),
                            isDecimal = true,
                            onValueChange = { setGlobalMetricVal("HHT", it) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("target_global_hht_input")
                        )
                    }
                }

                1 -> {
                    // PRODUK FOKUS (Sub-Target Per Salesman -> Omset, Karton, OA, EC — tidak menambah Total Target Omset)
                    LinkedSettingHeaderBanner(
                        title = "Produk Fokus (Sub-Target)",
                        count = activeFocus.size,
                        buttonLabel = "Definisi Fokus",
                        onOpen = { onOpenLinkedModule(SettingModule.PRODUK_FOKUS) }
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Sub-target per salesman · tidak menambah Total Target Omset Divisi (anti-double).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    if (activeFocus.isEmpty()) {
                        EmptyLinkedModuleNote(
                            message = "Belum ada definisi Produk Fokus aktif. Buka modul Produk Fokus untuk memilih Divisi / Subrandname / SKU terlebih dahulu."
                        )
                    } else {
                        activeFocus.forEach { fRule ->
                            val cur = getLinkedEntry(LinkedSettingCategory.PRODUK_FOKUS, fRule.id, fRule.name)
                            val scopeText = buildString {
                                if (fRule.products.isNotEmpty()) append("${fRule.products.size} SKU")
                                else if (fRule.subbrands.isNotEmpty()) append(fRule.subbrands.take(2).joinToString(", "))
                                else if (fRule.divisi.isNotEmpty()) append("Div ${fRule.divisi.joinToString(", ")}")
                                else append("Semua Produk")
                            }
                            LinkedRuleTargetSubCard(
                                title = fRule.name.ifBlank { "Produk Fokus" },
                                subtitle = scopeText
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_fks_${fRule.id}_oms",
                                        label = "Target Omset (Rp)",
                                        initialValue = cur.targetOmset,
                                        isDecimal = false,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetOmset = it)) },
                                        modifier = Modifier
                                            .weight(1.25f)
                                            .testTag("target_focus_${fRule.id}_omset")
                                    )
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_fks_${fRule.id}_ctn",
                                        label = "Target Karton",
                                        initialValue = cur.targetCarton,
                                        isDecimal = true,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetCarton = it)) },
                                        modifier = Modifier
                                            .weight(0.95f)
                                            .testTag("target_focus_${fRule.id}_carton")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_fks_${fRule.id}_oa",
                                        label = "Target OA",
                                        initialValue = cur.targetOa,
                                        isDecimal = false,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetOa = it)) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("target_focus_${fRule.id}_oa")
                                    )
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_fks_${fRule.id}_ec",
                                        label = "Target EC",
                                        initialValue = cur.targetEc,
                                        isDecimal = true,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetEc = it)) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("target_focus_${fRule.id}_ec")
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // NPL (Sub-Target Per Salesman -> OA, Repeat Order, Karton, EC — tidak menambah Total Target Omset)
                    LinkedSettingHeaderBanner(
                        title = "NPL (Sub-Target)",
                        count = activeNpl.size,
                        buttonLabel = "Definisi NPL",
                        onOpen = { onOpenLinkedModule(SettingModule.NPL) }
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Sub-target distribusi NPL per salesman · tidak menambah Total Target Omset Divisi (anti-double).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    if (activeNpl.isEmpty()) {
                        EmptyLinkedModuleNote(
                            message = "Belum ada definisi NPL aktif. Buka modul New Produk Launching untuk memilih SKU launching terlebih dahulu."
                        )
                    } else {
                        activeNpl.forEach { nRule ->
                            val cur = getLinkedEntry(LinkedSettingCategory.NPL, nRule.id, nRule.name)
                            val scopeText = if (nRule.products.isNotEmpty()) {
                                "${nRule.products.size} SKU · Min ${M245Formatters.fmtDec1(nRule.minCartonPerOutlet)} ktn"
                            } else {
                                nRule.subbrands.take(2).joinToString(", ").ifBlank { "Semua Produk NPL" }
                            }
                            LinkedRuleTargetSubCard(
                                title = nRule.name.ifBlank { "NPL" },
                                subtitle = scopeText
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_npl_${nRule.id}_oa",
                                        label = "Target OA",
                                        initialValue = cur.targetOa,
                                        isDecimal = false,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetOa = it)) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("target_npl_${nRule.id}_oa")
                                    )
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_npl_${nRule.id}_ro",
                                        label = "Target RO",
                                        initialValue = cur.targetRepeatOrder.toDouble(),
                                        isDecimal = false,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetRepeatOrder = it.roundToInt())) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("target_npl_${nRule.id}_ro")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_npl_${nRule.id}_ctn",
                                        label = "Target Karton",
                                        initialValue = cur.targetCarton,
                                        isDecimal = true,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetCarton = it)) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("target_npl_${nRule.id}_carton")
                                    )
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_npl_${nRule.id}_ec",
                                        label = "Target EC",
                                        initialValue = cur.targetEc,
                                        isDecimal = true,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetEc = it)) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("target_npl_${nRule.id}_ec")
                                    )
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // MUST HAVE SKU (LIAT SETTING -> OA, EC)
                    LinkedSettingHeaderBanner(
                        title = "Must Have SKU (Liat Setting)",
                        count = activeMustHave.size,
                        buttonLabel = "Buka Must Have",
                        onOpen = { onOpenLinkedModule(SettingModule.MUST_HAVE) }
                    )
                    if (activeMustHave.isEmpty()) {
                        EmptyLinkedModuleNote(
                            message = "Belum ada aturan Must Have SKU aktif. Buka modul Must Have SKU untuk menyusun daftar wajib SKU."
                        )
                    } else {
                        activeMustHave.forEach { mRule ->
                            val cur = getLinkedEntry(LinkedSettingCategory.MUST_HAVE, mRule.id, mRule.name)
                            val scopeText = "Wajib ${mRule.effectiveRequiredSlots}/${mRule.slots.size} slot · ${
                                mRule.outletTypes.take(2).joinToString(", ").ifBlank { "Semua Tipe Toko" }
                            }"
                            LinkedRuleTargetSubCard(
                                title = mRule.name.ifBlank { "Must Have SKU" },
                                subtitle = scopeText
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_mh_${mRule.id}_oa",
                                        label = "Target OA",
                                        initialValue = cur.targetOa,
                                        isDecimal = false,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetOa = it)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_mh_${mRule.id}_ec",
                                        label = "Target EC",
                                        initialValue = cur.targetEc,
                                        isDecimal = true,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetEc = it)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                4 -> {
                    // PROGRAM BERJALAN (LIAT SETTING -> OA, EC)
                    LinkedSettingHeaderBanner(
                        title = "Program Berjalan (Liat Setting)",
                        count = activePrograms.size,
                        buttonLabel = "Buka Program",
                        onOpen = { onOpenLinkedModule(SettingModule.PROGRAM_BERJALAN) }
                    )
                    if (activePrograms.isEmpty()) {
                        EmptyLinkedModuleNote(
                            message = "Belum ada aturan Program Berjalan aktif. Buka modul Program Berjalan untuk menambahkan program promo."
                        )
                    } else {
                        activePrograms.forEach { pRule ->
                            val cur = getLinkedEntry(LinkedSettingCategory.PROGRAM_BERJALAN, pRule.id, pRule.name)
                            val scopeText = "${pRule.strata.size} strata (${pRule.basisUnit.label})"
                            LinkedRuleTargetSubCard(
                                title = pRule.name.ifBlank { "Program Berjalan" },
                                subtitle = scopeText
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_prg_${pRule.id}_oa",
                                        label = "Target OA",
                                        initialValue = cur.targetOa,
                                        isDecimal = false,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetOa = it)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    UnifiedNumericField(
                                        fieldKey = "${ruleId}_prg_${pRule.id}_ec",
                                        label = "Target EC",
                                        initialValue = cur.targetEc,
                                        isDecimal = true,
                                        onValueChange = { upsertLinkedEntry(cur.copy(targetEc = it)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    // KPI DINAMIS (Studio KPI -> Sub-target per salesman anti-double)
                    LinkedSettingHeaderBanner(
                        title = "KPI Dinamis (Sub-Target)",
                        count = activeDynamicKpis.size,
                        buttonLabel = "Studio KPI",
                        onOpen = { onOpenLinkedModule(SettingModule.DYNAMIC_KPI) }
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Sub-target KPI Dinamis per salesman · tidak menambah Total Target Omset Divisi (anti-double).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    if (activeDynamicKpis.isEmpty()) {
                        EmptyLinkedModuleNote(
                            message = "Belum ada KPI Dinamis aktif. Buka Studio KPI Dinamis untuk membuat aturan KPI visual tanpa coding."
                        )
                    } else {
                        activeDynamicKpis.forEach { dRule ->
                            val cur = getLinkedEntry(LinkedSettingCategory.DYNAMIC_KPI, dRule.id, dRule.name)
                            val weightTxt = if (dRule.weightPct > 0.0) " · Bobot ${dRule.weightPct.roundToInt()}%" else ""
                            val scopeText = "${dRule.primaryMetric.label} · ${dRule.outletQualifyRule.formatCondition()}$weightTxt"
                            LinkedRuleTargetSubCard(
                                title = "[${dRule.cleanBadge}] ${dRule.name.ifBlank { "KPI Dinamis" }}",
                                subtitle = scopeText
                            ) {
                                UnifiedNumericField(
                                    fieldKey = "${ruleId}_dkpi_${dRule.id}_val",
                                    label = "Target ${dRule.primaryMetric.label} (${dRule.primaryMetric.unitLabel})",
                                    initialValue = cur.targetValue,
                                    isDecimal = dRule.primaryMetric.isDecimal,
                                    onValueChange = { upsertLinkedEntry(cur.copy(targetValue = it)) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("target_dkpi_${dRule.id}_value")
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
private fun LinkedSettingHeaderBanner(
    title: String,
    count: Int,
    buttonLabel: String,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "$count aturan aktif terbaca dari setting",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedButton(
            onClick = onOpen,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.heightIn(min = 38.dp)
        ) {
            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(buttonLabel, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun EmptyLinkedModuleNote(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun LinkedRuleTargetSubCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            content()
        }
    }
}

@Composable
private fun UnifiedNumericField(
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

fun formatDivLabel(rawDiv: String): String {
    val clean = rawDiv.trim()
    if (clean.isEmpty()) return "Div"
    return if (clean.startsWith("Div", ignoreCase = true)) clean else "Div $clean"
}
