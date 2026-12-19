package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import com.example.domain.ActivePageExportFormat
import com.example.domain.AppTab
import com.example.domain.AppThemeMode
import com.example.domain.DashboardUiState
import com.example.domain.M245Formatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

private val ANALYTICS_TABS = listOf(
    AppTab.OVERVIEW,
    AppTab.OUTLET,
    AppTab.SALESMAN,
    AppTab.PRODUK,
    AppTab.INSIGHT
)

private val OPERATIONS_TABS = listOf(
    AppTab.MORNING_BRIEFING,
    AppTab.DAILY_ACTIVITY,
    AppTab.STOCK_CARD,
    AppTab.SURVEY
)

private val SYSTEM_TABS = listOf(
    AppTab.DATA,
    AppTab.PENGATURAN
)

@Composable
fun M245NavigationDrawerSheet(
    uiState: DashboardUiState,
    activeCommercialCount: Int,
    onSelectTab: (AppTab) -> Unit,
    onCloseDrawer: () -> Unit,
    onImportFiles: () -> Unit,
    onOpenFullShareReport: () -> Unit,
    onOpenRayonAudit: () -> Unit,
    onExportDatabaseBackup: () -> Unit,
    onResetFilters: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit
) {
    val bi = LocalBiColors.current
    val hasActiveFilters = uiState.filterState.activeFilterCount > 0 || uiState.localFilters.isNotEmpty()

    ModalDrawerSheet(
        drawerShape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerTonalElevation = 0.dp,
        modifier = Modifier
            .widthIn(min = 276.dp, max = 312.dp)
            .fillMaxHeight()
            .testTag("navigation_drawer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // 1. Clean Editorial Brand Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "M2",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.brand_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onCloseDrawer,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("drawer_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close_drawer),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Compact Dataset Status Strip
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.75.dp, bi.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (uiState.computed.totalRowCount > 0) bi.positive else MaterialTheme.colorScheme.outline
                            )
                    )
                    Text(
                        text = if (uiState.computed.totalRowCount > 0) {
                            "${M245Formatters.fmtInt(uiState.computed.filteredRowCount)} baris · ${uiState.files.size} file · ${uiState.workingDaysHk} HK"
                        } else {
                            "Offline BI · Siap impor data LBP/DMP"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = bi.borderSubtle.copy(alpha = 0.75f))

            // 2. Scrollable Grouped Menu Items
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                DrawerSectionLabel(stringResource(R.string.drawer_section_analytics))
                ANALYTICS_TABS.forEach { tab ->
                    val badge = drawerBadgeForTab(tab, uiState, activeCommercialCount)
                    M245DrawerMenuItem(
                        tab = tab,
                        selected = uiState.activeTab == tab,
                        badgeText = badge?.first,
                        isCriticalBadge = badge?.second == true,
                        onClick = { onSelectTab(tab) }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                DrawerSectionLabel(stringResource(R.string.drawer_section_operations))
                OPERATIONS_TABS.forEach { tab ->
                    val badge = drawerBadgeForTab(tab, uiState, activeCommercialCount)
                    M245DrawerMenuItem(
                        tab = tab,
                        selected = uiState.activeTab == tab,
                        badgeText = badge?.first,
                        isCriticalBadge = badge?.second == true,
                        onClick = { onSelectTab(tab) }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                DrawerSectionLabel(stringResource(R.string.drawer_section_system))
                SYSTEM_TABS.forEach { tab ->
                    val badge = drawerBadgeForTab(tab, uiState, activeCommercialCount)
                    M245DrawerMenuItem(
                        tab = tab,
                        selected = uiState.activeTab == tab,
                        badgeText = badge?.first,
                        isCriticalBadge = badge?.second == true,
                        onClick = { onSelectTab(tab) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(
                    color = bi.borderSubtle.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))

                // 3. Quick Actions Grid (replaces old top-right QuickActionsSheet)
                DrawerSectionLabel(stringResource(R.string.drawer_section_quick))
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DrawerQuickActionTile(
                        icon = Icons.Default.FolderOpen,
                        label = "Impor File",
                        badge = null,
                        onClick = onImportFiles,
                        testTag = "drawer_quick_import",
                        modifier = Modifier.weight(1f)
                    )
                    DrawerQuickActionTile(
                        icon = Icons.Default.Description,
                        label = "Laporan Pro",
                        badge = null,
                        onClick = onOpenFullShareReport,
                        testTag = "drawer_quick_report",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val auditIssues = uiState.rayonAuditReport.totalFindingsBadgeCount
                    DrawerQuickActionTile(
                        icon = Icons.Default.VerifiedUser,
                        label = "Audit Rayon",
                        badge = if (auditIssues > 0) auditIssues.toString() else null,
                        onClick = onOpenRayonAudit,
                        testTag = "drawer_quick_rayon_audit",
                        modifier = Modifier.weight(1f)
                    )
                    DrawerQuickActionTile(
                        icon = Icons.Default.Backup,
                        label = "Backup DB",
                        badge = null,
                        onClick = onExportDatabaseBackup,
                        testTag = "drawer_quick_backup_db",
                        modifier = Modifier.weight(1f)
                    )
                }

                if (hasActiveFilters) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = bi.warningContainer.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, bi.warning.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onResetFilters)
                            .testTag("drawer_quick_reset_filter")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.action_reset_filter),
                                tint = bi.warning,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_reset_filter),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = bi.warning
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Compact Theme Selector Row
                DrawerThemeToggleRow(
                    themeMode = uiState.themeMode,
                    onSelectThemeMode = onSelectThemeMode
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.9.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
private fun M245DrawerMenuItem(
    tab: AppTab,
    selected: Boolean,
    badgeText: String?,
    isCriticalBadge: Boolean,
    onClick: () -> Unit
) {
    val bi = LocalBiColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        label = "drawer_item_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        label = "drawer_item_fg"
    )

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("drawer_tab_${tab.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Left active accent indicator
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(20.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                    )
            )

            Icon(
                imageVector = drawerIconForTab(tab),
                contentDescription = drawerTitleForTab(tab),
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )

            Text(
                text = drawerTitleForTab(tab),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (!badgeText.isNullOrBlank()) {
                Surface(
                    color = when {
                        isCriticalBadge -> bi.negativeContainer
                        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = CircleShape
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = when {
                            isCriticalBadge -> bi.negative
                            selected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerQuickActionTile(
    icon: ImageVector,
    label: String,
    badge: String?,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!badge.isNullOrBlank()) {
                Surface(
                    color = bi.warningContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = badge,
                        fontFamily = JetBrainsMono,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = bi.warning,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerThemeToggleRow(
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AppThemeMode.entries.forEach { mode ->
                val isSelected = mode == themeMode
                val icon = when (mode) {
                    AppThemeMode.LIGHT -> Icons.Default.LightMode
                    AppThemeMode.DARK -> Icons.Default.DarkMode
                    AppThemeMode.SYSTEM -> Icons.Default.SettingsBrightness
                }
                Surface(
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shape = RoundedCornerShape(9.dp),
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelectThemeMode(mode) }
                        .testTag("drawer_theme_${mode.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.label,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = mode.label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun drawerTitleForTab(tab: AppTab): String = when (tab) {
    AppTab.OVERVIEW -> "Beranda"
    AppTab.OUTLET -> "Outlet"
    AppTab.SALESMAN -> "Salesman"
    AppTab.PRODUK -> "Produk"
    AppTab.INSIGHT -> "Insight"
    AppTab.MORNING_BRIEFING -> "Pusat Harian"
    AppTab.DAILY_ACTIVITY -> "Daily Activity"
    AppTab.STOCK_CARD -> "Kartu Stok"
    AppTab.SURVEY -> "Survey Kompetitor"
    AppTab.DATA -> "Data & File"
    AppTab.PENGATURAN -> "Pengaturan"
}

private fun drawerIconForTab(tab: AppTab): ImageVector = when (tab) {
    AppTab.OVERVIEW -> Icons.Default.Dashboard
    AppTab.OUTLET -> Icons.Default.Storefront
    AppTab.SALESMAN -> Icons.Default.Badge
    AppTab.PRODUK -> Icons.Default.Inventory2
    AppTab.PENGATURAN -> Icons.Default.Tune
    AppTab.INSIGHT -> Icons.Default.AutoAwesome
    AppTab.SURVEY -> Icons.Default.FactCheck
    AppTab.MORNING_BRIEFING -> Icons.Default.Campaign
    AppTab.DAILY_ACTIVITY -> Icons.Default.AssignmentTurnedIn
    AppTab.STOCK_CARD -> Icons.Default.Inventory
    AppTab.DATA -> Icons.Default.Storage
}

private fun drawerBadgeForTab(
    tab: AppTab,
    uiState: DashboardUiState,
    activeCommercialCount: Int
): Pair<String, Boolean>? = when (tab) {
    AppTab.INSIGHT -> {
        val active = uiState.insightSummary.activeCount
        if (active > 0) active.toString() to (uiState.insightSummary.criticalCount > 0) else null
    }
    AppTab.MORNING_BRIEFING -> {
        val total = uiState.computed.salesmanTable.size
        val sent = uiState.morningBriefingSentToday.size.coerceAtMost(total)
        when {
            uiState.eveningRecapSentToday && total > 0 && sent >= total -> "Pagi+Sore" to false
            total > 0 -> "$sent/$total" to (sent < total)
            uiState.eveningRecapSentToday -> "Sore ✓" to false
            else -> null
        }
    }
    AppTab.DAILY_ACTIVITY -> {
        val count = uiState.dailyActivitySummary.todayCount
        if (count > 0) count.toString() to false else null
    }
    AppTab.STOCK_CARD -> {
        val count = uiState.stockCardSummary.totalCards
        if (count > 0) count.toString() to false else null
    }
    AppTab.SURVEY -> {
        val count = uiState.competitorSurveys.size
        if (count > 0) count.toString() to false else null
    }
    AppTab.DATA -> {
        val count = uiState.files.size
        if (count > 0) count.toString() to false else null
    }
    AppTab.PENGATURAN -> {
        if (activeCommercialCount > 0) activeCommercialCount.toString() to false else null
    }
    else -> null
}

// ===================== BOTTOM-CENTER FLOATING ACTIVE-PAGE SHARE =====================

@Composable
fun FloatingCenterShareOverlay(
    activePageName: String,
    expanded: Boolean,
    isSharing: Boolean,
    onToggleExpanded: () -> Unit,
    onDismiss: () -> Unit,
    onSelectFormat: (ActivePageExportFormat) -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val iconRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "share_icon_rotation"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle dismissible backdrop scrim when format pill is open
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(140))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.24f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .testTag("floating_share_scrim")
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Animated 3-option pill tray: PDF · Gambar · Excel
            AnimatedVisibility(
                visible = expanded && !isSharing,
                enter = fadeIn(tween(150)) +
                    slideInVertically(
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        initialOffsetY = { it / 2 }
                    ) +
                    scaleIn(initialScale = 0.9f, animationSpec = tween(160)),
                exit = fadeOut(tween(120)) +
                    slideOutVertically(targetOffsetY = { it / 3 }, animationSpec = tween(120)) +
                    scaleOut(targetScale = 0.92f, animationSpec = tween(120))
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, bi.borderSubtle),
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .testTag("floating_share_format_tray")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Bagikan Halaman · $activePageName",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ShareFormatPillOption(
                                icon = Icons.Default.PictureAsPdf,
                                label = stringResource(R.string.action_share_pdf),
                                containerColor = bi.negativeContainer,
                                contentColor = bi.negative,
                                onClick = { onSelectFormat(ActivePageExportFormat.PDF) },
                                testTag = "floating_share_pdf_button"
                            )
                            ShareFormatPillOption(
                                icon = Icons.Default.Image,
                                label = stringResource(R.string.action_share_image),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                                onClick = { onSelectFormat(ActivePageExportFormat.IMAGE_PNG) },
                                testTag = "floating_share_image_button"
                            )
                            ShareFormatPillOption(
                                icon = Icons.Default.TableChart,
                                label = stringResource(R.string.action_share_excel),
                                containerColor = bi.positiveContainer,
                                contentColor = bi.positive,
                                onClick = { onSelectFormat(ActivePageExportFormat.EXCEL_XLSX) },
                                testTag = "floating_share_excel_button"
                            )
                        }
                    }
                }
            }

            // Single Bottom-Center Floating Share Pill Button
            val fabBg by animateColorAsState(
                targetValue = if (expanded) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.primary
                },
                label = "share_fab_bg"
            )
            val fabFg by animateColorAsState(
                targetValue = if (expanded) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onPrimary
                },
                label = "share_fab_fg"
            )

            Surface(
                color = fabBg,
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 7.dp,
                border = BorderStroke(
                    width = if (expanded) 1.dp else 0.75.dp,
                    color = if (expanded) bi.borderSubtle else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .heightIn(min = 50.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .clickable(enabled = !isSharing, onClick = onToggleExpanded)
                    .testTag("floating_center_share_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isSharing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = fabFg
                        )
                        Text(
                            text = stringResource(R.string.share_report_generating),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = fabFg
                        )
                    } else {
                        Icon(
                            imageVector = if (expanded) Icons.Default.Close else Icons.Default.Share,
                            contentDescription = stringResource(R.string.action_share_active_page),
                            tint = fabFg,
                            modifier = Modifier
                                .size(19.dp)
                                .rotate(iconRotation)
                        )
                        Text(
                            text = if (expanded) stringResource(R.string.action_close) else "Share",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = fabFg
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareFormatPillOption(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.75.dp, contentColor.copy(alpha = 0.24f)),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
