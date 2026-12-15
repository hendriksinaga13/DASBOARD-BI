package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ChecklistRtl
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.AppThemeMode
import com.example.domain.M245Formatters
import com.example.domain.SettingsHubUiState
import com.example.domain.settings.SettingModule
import com.example.domain.settings.SettingModuleSummary
import com.example.domain.settings.WorkWeekPattern
import com.example.ui.components.BiSectionCard
import com.example.ui.components.HkCalendarSettingsCard
import com.example.ui.components.ThemeModeSelector
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

@Composable
fun SettingsHubScreen(
    settingsState: SettingsHubUiState,
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onOpenModule: (SettingModule) -> Unit,
    onSelectWorkWeekPattern: (WorkWeekPattern) -> Unit,
    onToggleHolidayDate: (String) -> Unit,
    onAddHoliday: (String, String) -> Unit,
    onRemoveHoliday: (String) -> Unit,
    onSaveDynamicHkPeriod: (String, String, String, Int?) -> Unit = { _, _, _, _ -> },
    onActivateDynamicHkPeriod: (String?) -> Unit = {},
    onDeleteDynamicHkPeriod: (String) -> Unit = {},
    onNavigateData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val catalog = settingsState.catalog

    val summaries = settingsState.moduleSummaries.ifEmpty {
        SettingModule.entries.map {
            SettingModuleSummary(
                module = it,
                configCount = 0,
                activeCount = 0,
                latestPeriod = null,
                lastUpdatedAt = null,
                statusText = if (it.isImplemented) "Belum ada konfigurasi tersimpan" else "Siap di mesin bersama"
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_hub_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "shared_engine_hero") {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                                shape = CircleShape,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Hub,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_engine_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Text(
                                    text = stringResource(R.string.settings_engine_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EngineCatalogChip("Periode", "${catalog.periodKeys.size}", Modifier.weight(1f))
                            EngineCatalogChip("Salesman", "${catalog.salesmen.size}", Modifier.weight(1f))
                            EngineCatalogChip("Subbrand", "${catalog.subbrands.size}", Modifier.weight(1f))
                            EngineCatalogChip("SKU", "${catalog.products.size}", Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (catalog.salesmen.isEmpty()) {
            item(key = "no_catalog_hint") {
                Surface(
                    color = bi.warningContainer,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, bi.warning.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Katalog Data Masih Kosong",
                                style = MaterialTheme.typography.titleSmall,
                                color = bi.warning
                            )
                            Text(
                                text = "Muat file LBP/DMP atau data contoh agar salesman, divisi, subbrand & SKU otomatis terdeteksi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onNavigateData,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Data")
                        }
                    }
                }
            }
        }

        item(key = "appearance_theme_card") {
            BiSectionCard(
                title = stringResource(R.string.theme_section_title),
                subtitle = stringResource(R.string.theme_section_subtitle)
            ) {
                ThemeModeSelector(
                    selected = themeMode,
                    onSelect = onSelectThemeMode
                )
            }
        }

        item(key = "shared_hk_parameter") {
            HkCalendarSettingsCard(
                hkConfig = settingsState.hkConfig,
                currentMonthSummary = settingsState.currentMonthHkSummary,
                onSelectPattern = onSelectWorkWeekPattern,
                onToggleHolidayDate = onToggleHolidayDate,
                onAddHoliday = onAddHoliday,
                onRemoveHoliday = onRemoveHoliday,
                onSaveDynamicPeriod = onSaveDynamicHkPeriod,
                onActivateDynamicPeriod = onActivateDynamicHkPeriod,
                onDeleteDynamicPeriod = onDeleteDynamicHkPeriod
            )
        }

        item(key = "modules_section_header") {
            Text(
                text = "Studio KPI Dinamis & 6 Modul Standar",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        itemsIndexed(summaries, key = { _, item -> item.module.key }) { idx, summary ->
            SettingModuleCard(
                stepNumber = idx + 1,
                summary = summary,
                onClick = { onOpenModule(summary.module) }
            )
        }
    }
}

@Composable
private fun EngineCatalogChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SettingModuleCard(
    stepNumber: Int,
    summary: SettingModuleSummary,
    onClick: () -> Unit
) {
    val bi = LocalBiColors.current
    val mod = summary.module
    val isReady = mod.isImplemented

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("setting_module_${mod.key.lowercase()}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isReady) 1.5.dp else 1.dp,
            color = if (isReady) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else bi.borderSubtle
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isReady) 2.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (isReady) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = iconForSettingModule(mod),
                        contentDescription = mod.title,
                        tint = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$stepNumber. ${mod.title}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    val isDynamicStudio = mod == SettingModule.DYNAMIC_KPI
                    Surface(
                        color = when {
                            isDynamicStudio -> bi.purpleContainer
                            isReady -> bi.positiveContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = CircleShape
                    ) {
                        Text(
                            text = when {
                                isDynamicStudio -> "DINAMIS"
                                isReady -> "AKTIF"
                                else -> "TAHAP $stepNumber"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isDynamicStudio -> bi.purple
                                isReady -> bi.positive
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = mod.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = if (summary.configCount > 0) {
                        "${M245Formatters.fmtInt(summary.activeCount)} aktif dari ${M245Formatters.fmtInt(summary.configCount)} aturan tersimpan"
                    } else {
                        summary.statusText
                    },
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = "Buka ${mod.title}",
                tint = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private fun iconForSettingModule(module: SettingModule): ImageVector = when (module) {
    SettingModule.DYNAMIC_KPI -> Icons.Default.AutoAwesome
    SettingModule.TARGET -> Icons.Default.TrackChanges
    SettingModule.INSENTIF -> Icons.Default.Payments
    SettingModule.NPL -> Icons.Default.RocketLaunch
    SettingModule.MUST_HAVE -> Icons.Default.ChecklistRtl
    SettingModule.PRODUK_FOKUS -> Icons.Default.CenterFocusStrong
    SettingModule.PROGRAM_BERJALAN -> Icons.Default.Campaign
}
