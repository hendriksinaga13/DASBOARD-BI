package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.M245Formatters
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.HkCalendarDayCell
import com.example.domain.settings.HkCalendarEngine
import com.example.domain.settings.HkDayStatus
import com.example.domain.settings.HkRangeSummary
import com.example.domain.settings.WorkWeekPattern
import com.example.domain.settings.todayIso
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors

private val WEEKDAY_LABELS = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HkCalendarSettingsCard(
    hkConfig: HkCalendarConfig,
    currentMonthSummary: HkRangeSummary,
    onSelectPattern: (WorkWeekPattern) -> Unit,
    onToggleHolidayDate: (String) -> Unit,
    onAddHoliday: (String, String) -> Unit,
    onRemoveHoliday: (String) -> Unit,
    onSaveDynamicPeriod: (String, String, String, Int?) -> Unit = { _, _, _, _ -> },
    onActivateDynamicPeriod: (String?) -> Unit = {},
    onDeleteDynamicPeriod: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val initialYm = remember(currentMonthSummary.startDate) {
        currentMonthSummary.startDate.takeIf { it.length >= 7 }?.substring(0, 7)
            ?: todayIso().substring(0, 7)
    }
    var visibleYearMonth by remember(initialYm) { mutableStateOf(initialYm) }
    var showAddHolidayDialog by remember { mutableStateOf(false) }

    val monthGrid = remember(visibleYearMonth, hkConfig) {
        HkCalendarEngine.calculateMonthGrid(visibleYearMonth, hkConfig)
    }

    BiSectionCard(
        title = "Mesin HK by Calendar",
        subtitle = "Ketuk tanggal di kalender untuk menandai/menghapus hari libur · Otomatis sinkron ke Target, Executive & Outlet",
        modifier = modifier.testTag("hk_calendar_settings_card")
    ) {
        // 1. Pilihan Pola Hari Kerja
        Text(
            text = "POLA HARI KERJA",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WorkWeekPattern.entries.forEach { pattern ->
                val isSelected = hkConfig.pattern == pattern
                val tag = if (pattern == WorkWeekPattern.MON_SAT) "hk_pattern_mon_sat" else "hk_pattern_mon_fri"
                Surface(
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else bi.borderSubtle
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectPattern(pattern) }
                        .testTag(tag)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Terpilih",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pattern.shortLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (pattern == WorkWeekPattern.MON_SAT) "Minggu libur" else "Sabtu & Minggu libur",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 2. Kalender Bulanan Interaktif (ketuk tanggal untuk toggle libur)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, bi.borderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hk_interactive_calendar_grid")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Navigasi Bulan + Badge HK Bulan Tampil
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            visibleYearMonth = HkCalendarEngine.shiftYearMonth(visibleYearMonth, -1)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hk_calendar_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Bulan sebelumnya"
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = monthGrid.monthTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${monthGrid.summary.workingDays} HK · −${monthGrid.summary.weekendDays} akhir pekan · −${monthGrid.summary.holidayDays} libur",
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = {
                            visibleYearMonth = HkCalendarEngine.shiftYearMonth(visibleYearMonth, 1)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hk_calendar_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Bulan berikutnya"
                        )
                    }
                }

                // Header Hari (Sen - Min)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WEEKDAY_LABELS.forEachIndexed { idx, dayName ->
                        val isWeekendCol = idx == 6 || (idx == 5 && hkConfig.pattern == WorkWeekPattern.MON_FRI)
                        Text(
                            text = dayName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = if (isWeekendCol) bi.negative.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Grid 7 kolom tanggal
                val totalSlots = monthGrid.leadingEmptySlots + monthGrid.cells.size
                val rowCount = (totalSlots + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (c in 0 until 7) {
                                val slotIdx = r * 7 + c
                                val cellIdx = slotIdx - monthGrid.leadingEmptySlots
                                if (cellIdx in monthGrid.cells.indices) {
                                    val cell = monthGrid.cells[cellIdx]
                                    CalendarDayTile(
                                        cell = cell,
                                        onToggle = { onToggleHolidayDate(cell.isoDate) },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).height(44.dp))
                                }
                            }
                        }
                    }
                }

                // Legenda Kalender
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CalendarLegendDot(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            label = "Hari Kerja"
                        )
                        CalendarLegendDot(
                            color = bi.negativeContainer,
                            borderColor = bi.negative,
                            label = "Tgl Merah"
                        )
                        CalendarLegendDot(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            borderColor = bi.borderSubtle,
                            label = "Akhir Pekan"
                        )
                    }
                    Text(
                        text = "Ketuk tgl",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3. Ringkasan HK Bulan Aktif Data
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${currentMonthSummary.workingDays} HK",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            currentMonthSummary.isCustomPeriod && currentMonthSummary.periodLabel.isNotBlank() ->
                                "Periode HK Dinamis: ${currentMonthSummary.periodLabel}"
                            currentMonthSummary.isValidRange ->
                                "HK Bulan Data Aktif (${M245Formatters.fmtDateId(currentMonthSummary.startDate)} – ${M245Formatters.fmtDateId(currentMonthSummary.endDate)})"
                            else -> "HK Bulan Data Aktif"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (currentMonthSummary.isCustomPeriod) {
                            "${M245Formatters.fmtDateId(currentMonthSummary.startDate)} – ${M245Formatters.fmtDateId(currentMonthSummary.endDate)} · ${currentMonthSummary.totalCalendarDays}h (−${currentMonthSummary.weekendDays} wknd, −${currentMonthSummary.holidayDays} libur)"
                        } else {
                            "${currentMonthSummary.totalCalendarDays} hari − ${currentMonthSummary.weekendDays} akhir pekan − ${currentMonthSummary.holidayDays} tgl merah"
                        },
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = bi.borderSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        // 3B. Rentang Tanggal HK Dinamis & Daftar Periode Tersimpan
        HkDynamicPeriodSection(
            hkConfig = hkConfig,
            activeSummary = currentMonthSummary,
            onSaveDynamicPeriod = onSaveDynamicPeriod,
            onActivateDynamicPeriod = onActivateDynamicPeriod,
            onDeleteDynamicPeriod = onDeleteDynamicPeriod
        )

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = bi.borderSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        // 4. Daftar Tanggal Merah Bersama (+ Tambah dengan Keterangan)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Daftar Tanggal Merah (${hkConfig.holidays.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Ketuk chip untuk menghapus atau tambah dengan keterangan",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = { showAddHolidayDialog = true },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("hk_add_holiday_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Ket.")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (hkConfig.holidays.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.EventBusy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Belum ada tanggal merah. Ketuk langsung tanggal pada kalender di atas untuk menandai libur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                hkConfig.holidays.forEach { holiday ->
                    val labelText = if (holiday.label.isNotBlank()) {
                        "${M245Formatters.fmtDateId(holiday.date)} · ${holiday.label}"
                    } else {
                        M245Formatters.fmtDateId(holiday.date)
                    }
                    InputChip(
                        selected = false,
                        onClick = { onRemoveHoliday(holiday.date) },
                        label = {
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Hapus tanggal merah ${holiday.date}",
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        colors = InputChipDefaults.inputChipColors(
                            containerColor = bi.negativeContainer.copy(alpha = 0.55f),
                            labelColor = bi.negative,
                            trailingIconColor = bi.negative
                        ),
                        modifier = Modifier.testTag("hk_holiday_chip_${holiday.date}")
                    )
                }
            }
        }
    }

    if (showAddHolidayDialog) {
        AddHolidayDialog(
            onConfirm = { dateIso, label ->
                onAddHoliday(dateIso, label)
                showAddHolidayDialog = false
            },
            onDismiss = { showAddHolidayDialog = false }
        )
    }
}

@Composable
private fun CalendarDayTile(
    cell: HkCalendarDayCell,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val isWeekend = cell.status == HkDayStatus.WEEKEND
    val isHoliday = cell.status == HkDayStatus.HOLIDAY

    val bgColor = when (cell.status) {
        HkDayStatus.WORKING -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        HkDayStatus.HOLIDAY -> bi.negativeContainer
        HkDayStatus.WEEKEND -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val textColor = when (cell.status) {
        HkDayStatus.WORKING -> MaterialTheme.colorScheme.onSurface
        HkDayStatus.HOLIDAY -> bi.negative
        HkDayStatus.WEEKEND -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
    val borderColor = when {
        isHoliday -> bi.negative
        cell.isToday -> MaterialTheme.colorScheme.primary
        cell.status == HkDayStatus.WORKING -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        else -> Color.Transparent
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        border = if (borderColor != Color.Transparent) {
            BorderStroke(if (isHoliday || cell.isToday) 1.5.dp else 1.dp, borderColor)
        } else {
            null
        },
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (!isWeekend) {
                    Modifier.clickable(onClick = onToggle)
                } else {
                    Modifier
                }
            )
            .testTag("hk_cal_day_${cell.isoDate}")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = cell.dayOfMonth.toString(),
                fontFamily = JetBrainsMono,
                fontWeight = if (isHoliday || cell.isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                fontSize = 12.sp,
                color = textColor
            )
            if (isHoliday) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(bi.negative)
                )
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(
    color: Color,
    borderColor: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            color = color,
            shape = CircleShape,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.size(9.dp)
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AddHolidayDialog(
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var pickedDate by remember { mutableStateOf(todayIso()) }
    var labelText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Tanggal Merah") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Tanggal ini akan otomatis mengurangi HK di seluruh target yang mencakup rentang tanggal tersebut.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SharedDatePickerField(
                    label = "Tanggal Libur",
                    isoDate = pickedDate,
                    onDateSelected = { pickedDate = it },
                    modifier = Modifier.fillMaxWidth(),
                    testTagName = "hk_holiday_date_picker"
                )
                OutlinedTextField(
                    value = labelText,
                    onValueChange = { labelText = it.take(40) },
                    label = { Text("Keterangan (opsional)") },
                    placeholder = { Text("Contoh: Cuti Bersama / Libur Nasional") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hk_holiday_label_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pickedDate, labelText.trim()) },
                enabled = pickedDate.length >= 10,
                modifier = Modifier.testTag("hk_holiday_save_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

/**
 * Banner real-time HK otomatis tepat di bawah Start Date & End Date pada form target.
 */
@Composable
fun TargetDateRangeHkBanner(
    startDate: String,
    endDate: String,
    hkConfig: HkCalendarConfig,
    modifier: Modifier = Modifier
) {
    val summary = remember(startDate, endDate, hkConfig) {
        HkCalendarEngine.calculateRange(startDate, endDate, hkConfig)
    }
    if (!summary.isValidRange) return

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("target_range_hk_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "HK Otomatis Periode Target",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape
                ) {
                    Text(
                        text = "${summary.workingDays} HK",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = "${summary.totalCalendarDays} hari kalender · −${summary.weekendDays} akhir pekan · −${summary.holidayDays} tgl merah · ${summary.pattern.shortLabel}",
                fontFamily = JetBrainsMono,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (summary.matchedHolidays.isNotEmpty()) {
                val holidayList = summary.matchedHolidays.joinToString(", ") { h ->
                    val d = M245Formatters.fmtDateId(h.date)
                    if (h.label.isNotBlank()) "$d (${h.label})" else d
                }
                Text(
                    text = "Libur terpotong: $holidayList",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalBiColors.current.negative,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
