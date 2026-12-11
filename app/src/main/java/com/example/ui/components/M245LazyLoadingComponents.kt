package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.M245Formatters
import com.example.ui.theme.LocalBiColors
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Warm Linen & Forest Slate shimmer brush derived purely from MaterialTheme color tokens.
 */
@Composable
fun rememberWarmShimmerBrush(): Brush {
    val baseColor = MaterialTheme.colorScheme.surfaceContainerLow
    val highlightColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val shimmerColors = listOf(
        baseColor,
        highlightColor,
        baseColor
    )
    val transition = rememberInfiniteTransition(label = "m245_warm_shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "m245_shimmer_offset"
    )
    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(translateAnim - 300f, 0f),
        end = Offset(translateAnim, 240f)
    )
}

@Composable
fun M245SkeletonBlock(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    brush: Brush = rememberWarmShimmerBrush()
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

@Composable
fun M245HydrationProgressPill(
    visible: Boolean,
    progress: Float,
    loadedRows: Int,
    totalRows: Int,
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(180)),
        exit = fadeOut(animationSpec = tween(220)),
        modifier = modifier
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(0.75.dp, bi.borderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .testTag("hydration_progress_pill")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Memuat riwayat LBP di latar belakang…",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    val pct = (progress.coerceIn(0f, 1f) * 100f).roundToInt()
                    Text(
                        text = if (totalRows > 0) {
                            "$pct% (${M245Formatters.fmtInt(loadedRows)}/${M245Formatters.fmtInt(totalRows)})"
                        } else {
                            "$pct%"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
fun M245DashboardSkeleton(
    subtitle: String = "Menyiapkan ringkasan performa…",
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val brush = rememberWarmShimmerBrush()
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("m245_dashboard_skeleton"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(2) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(0.75.dp, bi.borderSubtle),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    M245SkeletonBlock(
                                        modifier = Modifier.fillMaxWidth(0.55f).height(10.dp),
                                        brush = brush
                                    )
                                    M245SkeletonBlock(
                                        modifier = Modifier.fillMaxWidth(0.8f).height(22.dp),
                                        brush = brush
                                    )
                                    M245SkeletonBlock(
                                        modifier = Modifier.fillMaxWidth(0.65f).height(10.dp),
                                        brush = brush
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            M245ChartSkeletonCard(height = 175.dp, brush = brush)
        }
        item {
            M245ChartSkeletonCard(height = 155.dp, brush = brush)
        }
    }
}

@Composable
fun M245TableScreenSkeleton(
    subtitle: String = "Menyiapkan daftar & analitik…",
    modifier: Modifier = Modifier
) {
    val bi = LocalBiColors.current
    val brush = rememberWarmShimmerBrush()
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("m245_table_skeleton"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        userScrollEnabled = false
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(2) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.75.dp, bi.borderSubtle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            M245SkeletonBlock(modifier = Modifier.fillMaxWidth(0.5f).height(10.dp), brush = brush)
                            M245SkeletonBlock(modifier = Modifier.fillMaxWidth(0.75f).height(20.dp), brush = brush)
                        }
                    }
                }
            }
        }
        items(6) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.75.dp, bi.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        M245SkeletonBlock(modifier = Modifier.fillMaxWidth(0.55f).height(14.dp), brush = brush)
                        M245SkeletonBlock(modifier = Modifier.width(68.dp).height(14.dp), brush = brush)
                    }
                    M245SkeletonBlock(modifier = Modifier.fillMaxWidth(0.82f).height(10.dp), brush = brush)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        M245SkeletonBlock(modifier = Modifier.weight(1f).height(22.dp), shape = RoundedCornerShape(8.dp), brush = brush)
                        M245SkeletonBlock(modifier = Modifier.weight(1f).height(22.dp), shape = RoundedCornerShape(8.dp), brush = brush)
                        M245SkeletonBlock(modifier = Modifier.weight(1f).height(22.dp), shape = RoundedCornerShape(8.dp), brush = brush)
                    }
                }
            }
        }
    }
}

@Composable
private fun M245ChartSkeletonCard(
    height: Dp,
    brush: Brush
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            M245SkeletonBlock(modifier = Modifier.fillMaxWidth(0.45f).height(14.dp), brush = brush)
            M245SkeletonBlock(modifier = Modifier.fillMaxWidth(0.7f).height(10.dp), brush = brush)
            M245SkeletonBlock(
                modifier = Modifier.fillMaxWidth().height(height - 56.dp),
                shape = RoundedCornerShape(12.dp),
                brush = brush
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
// AUTOMATIC INFINITE-SCROLL PAGINATION CONTROLLER + FOOTER
// ═════════════════════════════════════════════════════════════════════════

@Stable
data class AutoInfiniteScrollState(
    val visibleCount: Int,
    val isLoadingMore: Boolean,
    val hasMore: Boolean
)

/**
 * Automatically advances [visibleCount] in smooth batches whenever the user scrolls
 * within [prefetchDistance] items of the bottom of a LazyColumn.
 */
@Composable
fun rememberAutoInfiniteScroll(
    listState: LazyListState,
    totalCount: Int,
    resetKey: Any?,
    initialPageSize: Int = 35,
    pageSize: Int = 35,
    prefetchDistance: Int = 6
): AutoInfiniteScrollState {
    var visibleCount by remember(resetKey) {
        mutableIntStateOf(min(initialPageSize, totalCount.coerceAtLeast(initialPageSize)))
    }
    var isLoadingMore by remember(resetKey) { mutableStateOf(false) }

    // Ensure visibleCount shrinks cleanly if totalCount drops below it, or restores to initialPageSize
    val effectiveVisible = if (totalCount <= 0) 0 else min(visibleCount, totalCount)
    val hasMore = effectiveVisible < totalCount

    val shouldLoadMore by remember(listState, effectiveVisible, totalCount, prefetchDistance) {
        derivedStateOf {
            if (effectiveVisible >= totalCount || totalCount <= 0) return@derivedStateOf false
            val layoutInfo = listState.layoutInfo
            val totalItemsInLazyList = layoutInfo.totalItemsCount
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            totalItemsInLazyList > 0 && lastVisibleIndex >= (totalItemsInLazyList - 1 - prefetchDistance)
        }
    }

    LaunchedEffect(shouldLoadMore, effectiveVisible, totalCount, resetKey) {
        if (shouldLoadMore && !isLoadingMore && effectiveVisible < totalCount) {
            isLoadingMore = true
            delay(85L)
            visibleCount = min(totalCount, effectiveVisible + pageSize)
            isLoadingMore = false
        }
    }

    return AutoInfiniteScrollState(
        visibleCount = effectiveVisible,
        isLoadingMore = isLoadingMore,
        hasMore = hasMore
    )
}

@Composable
fun LazyLoadMoreFooter(
    loadedCount: Int,
    totalCount: Int,
    isLoadingMore: Boolean,
    itemLabel: String = "data",
    modifier: Modifier = Modifier
) {
    if (totalCount <= 0) return
    val bi = LocalBiColors.current
    val hasMore = loadedCount < totalCount

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("lazy_load_more_footer"),
        contentAlignment = Alignment.Center
    ) {
        if (hasMore || isLoadingMore) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.75.dp, bi.borderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Memuat $itemLabel berikutnya… (${M245Formatters.fmtInt(loadedCount)} / ${M245Formatters.fmtInt(totalCount)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else if (totalCount > 25) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Semua ${M245Formatters.fmtInt(totalCount)} $itemLabel ditampilkan",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
// ASYNC DOWNSAMPLED PHOTO THUMBNAIL LOADER WITH MEMORY LRU CACHE
// ═════════════════════════════════════════════════════════════════════════

internal object M245ThumbCache {
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        cache.put(key, bitmap)
    }

    fun getImageBitmap(path: String, maxDim: Int): androidx.compose.ui.graphics.ImageBitmap? {
        if (path.isBlank()) return null
        return cache.get("$path#$maxDim")?.asImageBitmap()
    }

    fun loadOrDecode(path: String, reqSizePx: Int): Bitmap? {
        if (path.isBlank()) return null
        val key = "$path#$reqSizePx"
        cache.get(key)?.let { return it }
        return decodeSampled(path, reqSizePx)?.also { cache.put(key, it) }
    }

    fun decodeSampled(path: String, reqSizePx: Int): Bitmap? {
        val file = File(path)
        if (!file.exists() || !file.isFile || file.length() == 0L) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        val rawW = opts.outWidth
        val rawH = opts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var inSampleSize = 1
        while ((rawW / (inSampleSize * 2)) >= reqSizePx && (rawH / (inSampleSize * 2)) >= reqSizePx) {
            inSampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return runCatching { BitmapFactory.decodeFile(path, decodeOpts) }.getOrNull()
    }
}

@Composable
fun M245AsyncThumbImage(
    photoPath: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    targetSizePx: Int = 240,
    contentScale: ContentScale = ContentScale.Crop
) {
    val cacheKey = remember(photoPath, targetSizePx) { "$photoPath#$targetSizePx" }
    val bitmap by produceState<Bitmap?>(
        initialValue = M245ThumbCache.get(cacheKey),
        key1 = cacheKey
    ) {
        if (value == null && photoPath.isNotBlank()) {
            value = withContext(Dispatchers.IO) {
                M245ThumbCache.get(cacheKey)
                    ?: M245ThumbCache.decodeSampled(photoPath, targetSizePx)?.also {
                        M245ThumbCache.put(cacheKey, it)
                    }
            }
        }
    }

    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Photo,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
