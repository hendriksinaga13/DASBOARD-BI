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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.M245Formatters
import com.example.ui.theme.LocalBiColors

/**
 * Bar tombol Periode (Jan–Des) sebagai penentu tunggal periode aktif / MTD.
 * - Multi-select: ketuk 1..3 (Jan–Mar) maka seluruh Jan–Mar menjadi periode aktif/MTD.
 * - Hanya menampilkan periode murni 1–12 yang ada di dataset (periode 0 diabaikan).
 * - Saat Rentang Tanggal Lintas Periode aktif, tampilkan badge tanggal di depan;
 *   mengetuk periode mana pun akan langsung kembali ke mode Bar Periode.
 */
@Composable
fun QuickMonthPillStrip(
    allMonths: List<String>,
    activeMonths: Set<String>,
    onToggleMonth: (String) -> Unit,
    onToggleAllMonths: () -> Unit,
    isDateRangeActive: Boolean = false,
    dateRangeLabel: String = "",
    onClearDateRange: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (allMonths.isEmpty() && !isDateRangeActive) return

    val bi = LocalBiColors.current
    val listState = rememberLazyListState()
    val allSelected = !isDateRangeActive && allMonths.isNotEmpty() && allMonths.all { activeMonths.contains(it) }
    val latestMonth = allMonths.lastOrNull()

    // Gulir ke periode terbaru di sisi kanan saat awal muat, atau ke kiri saat mode Rentang Tanggal aktif
    LaunchedEffect(allMonths, isDateRangeActive) {
        if (isDateRangeActive) {
            listState.scrollToItem(0)
        } else if (allMonths.size > 4) {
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
            if (isDateRangeActive) {
                item(key = "__active_date_range__") {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onClearDateRange)
                            .testTag("quick_month_clear_date_range"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = bi.warningContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, bi.warning.copy(alpha = 0.5f)),
                            shadowElevation = 1.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DateRange,
                                    contentDescription = null,
                                    tint = bi.warning,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (dateRangeLabel.isNotBlank()) "Tgl: $dateRangeLabel" else "Rentang Tgl",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = bi.warning,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Keluar dari rentang tanggal",
                                    tint = bi.warning,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (allMonths.size > 1) {
                item(key = "__all_months__") {
                    MonthTogglePill(
                        label = "Semua",
                        isSelected = allSelected,
                        isMtd = false,
                        isAllChip = true,
                        isDimmed = isDateRangeActive,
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
                val isSelected = !isDateRangeActive && activeMonths.contains(month)
                val label = remember(month) {
                    M245Formatters.formatShortMonthPillLabel(month, includeYear = false)
                }
                MonthTogglePill(
                    label = label,
                    isSelected = isSelected,
                    isMtd = !isDateRangeActive && month == latestMonth,
                    isAllChip = false,
                    isDimmed = isDateRangeActive,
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
    isDimmed: Boolean,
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
            .clickable(onClick = onClick)
            .alpha(if (isDimmed && !isSelected) 0.65f else 1f),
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
