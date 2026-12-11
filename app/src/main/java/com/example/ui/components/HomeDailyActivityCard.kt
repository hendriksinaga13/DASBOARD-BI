package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BuiltInDailyActivityCategory
import com.example.domain.DailyActivityAnalytics
import com.example.domain.DailyActivityCategoryOption
import com.example.domain.DailyActivitySummary
import com.example.domain.DailyActivityTone
import com.example.domain.M245Formatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun dailyActivityToneColors(tone: DailyActivityTone): Pair<Color, Color> {
    val bi = LocalBiColors.current
    return when (tone) {
        DailyActivityTone.INFO -> bi.info to bi.infoContainer
        DailyActivityTone.PURPLE -> bi.purple to bi.purpleContainer
        DailyActivityTone.PRIMARY -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
        DailyActivityTone.WARNING -> bi.warning to bi.warningContainer
        DailyActivityTone.POSITIVE -> bi.positive to bi.positiveContainer
    }
}

fun dailyActivityCategoryIcon(categoryCode: String): ImageVector =
    when (BuiltInDailyActivityCategory.fromCode(categoryCode)) {
        BuiltInDailyActivityCategory.DATA -> Icons.Default.Analytics
        BuiltInDailyActivityCategory.TRAINING_CALL -> Icons.Default.Groups
        BuiltInDailyActivityCategory.SUPERVISOR_CALL -> Icons.Default.SupervisorAccount
        BuiltInDailyActivityCategory.TAGIH_TAGIHAN -> Icons.Default.Payments
        null -> Icons.Default.Label
    }

@Composable
fun loadDailyActivityBitmapState(photoPath: String, maxDim: Int = 512): State<ImageBitmap?> {
    return produceState<ImageBitmap?>(
        initialValue = M245ThumbCache.getImageBitmap(photoPath, maxDim),
        key1 = photoPath,
        key2 = maxDim
    ) {
        if (value == null && photoPath.isNotBlank()) {
            value = withContext(Dispatchers.IO) {
                M245ThumbCache.loadOrDecode(photoPath, maxDim)?.asImageBitmap()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDailyActivityCard(
    summary: DailyActivitySummary,
    categories: List<DailyActivityCategoryOption>,
    onOpenDailyActivity: () -> Unit,
    onAddActivity: (String?) -> Unit,
    onShareToBoss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val todayLabel = DailyActivityAnalytics.formatDateIndo(
        summary.todayDate.ifBlank { DailyActivityAnalytics.todayIso() }
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, bi.borderSubtle),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_daily_activity_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top clickable header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenDailyActivity() }
                    .padding(vertical = 2.dp)
                    .testTag("home_daily_activity_open"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AssignmentTurnedIn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Daily Activity Supervisor",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = if (summary.todayCount > 0) bi.positiveContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${summary.todayCount} hari ini",
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (summary.todayCount > 0) bi.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append(todayLabel)
                            if (summary.todayPhotoCount > 0) {
                                append(" · ${summary.todayPhotoCount} foto")
                            }
                            if (summary.todayBillingCollected > 0.0) {
                                append(" · Tagih ${M245Formatters.compactRp(summary.todayBillingCollected)}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Buka Daily Activity",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Quick category chips (shows count today or quick-add pills)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.take(5).forEach { cat ->
                    val count = summary.todayByCategory[cat.code] ?: 0
                    val (fg, bg) = dailyActivityToneColors(cat.tone)
                    Surface(
                        color = if (count > 0) bg else MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (count > 0) fg.copy(alpha = 0.4f) else bi.borderSubtle
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onAddActivity(cat.code) }
                            .testTag("home_daily_cat_${cat.code.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = dailyActivityCategoryIcon(cat.code),
                                contentDescription = null,
                                tint = if (count > 0) fg else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (count > 0) "${cat.label} ($count)" else cat.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (count > 0) FontWeight.Bold else FontWeight.Medium,
                                color = if (count > 0) fg else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onAddActivity(null) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("home_daily_activity_add")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Catat Aktivitas", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        if (summary.totalCount > 0) onShareToBoss() else onOpenDailyActivity()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("home_daily_activity_share")
                ) {
                    Icon(
                        imageVector = if (summary.totalCount > 0) Icons.Default.Send else Icons.Default.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (summary.totalCount > 0) "Share WA Grid" else "Buka Jurnal",
                        maxLines = 1
                    )
                }
            }
        }
    }
}
