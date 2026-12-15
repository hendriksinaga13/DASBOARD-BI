package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.ui.theme.LocalBiColors

/**
 * Horizontal scrollable quick-select month pill bar.
 * Displays only periods/months present in the imported dataset, always multi-toggle on single tap,
 * and auto-scrolls to reveal the latest (MTD) period on dataset load.
 */
@Composable
fun QuickMonthPillStrip(
    allMonths: List<String>,
    activeMonths: Set<String>,
    onToggleMonth: (String) -> Unit,
    onToggleAllMonths: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (allMonths.isEmpty()) return

    val bi = LocalBiColors.current
    val listState = rememberLazyListState()
    val includeYear = remember(allMonths) { M245Formatters.hasMultipleYears(allMonths) }
    val allSelected = allMonths.isNotEmpty() && allMonths.all { activeMonths.contains(it) }
    val latestMonth = allMonths.lastOrNull()

    // Scroll so the latest MTD period (at the right end) is immediately visible on load
    LaunchedEffect(allMonths) {
        if (allMonths.size > 4) {
            listState.scrollToItem(allMonths.size)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .testTag("quick_month_pill_strip")
    ) {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (allMonths.size > 1) {
                item(key = "__all_months__") {
                    MonthTogglePill(
                        label = "Semua",
                        isSelected = allSelected,
                        isMtd = false,
                        isAllChip = true,
                        borderColor = bi.borderSubtle,
                        onClick = onToggleAllMonths,
                        modifier = Modifier.testTag("quick_month_all")
                    )
                }
            }

            itemsIndexed(
                items = allMonths,
                key = { _, month -> month }
            ) { _, month ->
                val isSelected = activeMonths.contains(month)
                val label = remember(month, includeYear) {
                    M245Formatters.formatShortMonthPillLabel(month, includeYear)
                }
                MonthTogglePill(
                    label = label,
                    isSelected = isSelected,
                    isMtd = month == latestMonth,
                    isAllChip = false,
                    borderColor = bi.borderSubtle,
                    onClick = { onToggleMonth(month) },
                    modifier = Modifier.testTag("quick_month_pill_$month")
                )
            }
        }
    }
}

@Composable
private fun MonthTogglePill(
    label: String,
    isSelected: Boolean,
    isMtd: Boolean,
    isAllChip: Boolean,
    borderColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }
    val contentColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = containerColor,
            shape = RoundedCornerShape(10.dp),
            border = if (isSelected) null else BorderStroke(0.75.dp, borderColor),
            shadowElevation = if (isSelected) 1.dp else 0.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isAllChip) {
                    Icon(
                        imageVector = Icons.Default.DoneAll,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(14.dp)
                    )
                } else if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1
                )
                if (isMtd) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                    )
                }
            }
        }
    }
}
