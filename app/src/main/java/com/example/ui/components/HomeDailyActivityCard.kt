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

