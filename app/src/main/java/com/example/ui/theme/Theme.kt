package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.R
import com.example.domain.AppThemeMode

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold)
)

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

// Warm Linen & Forest Slate — Calm, Warm, Executive Palette
val ForestSlatePrimary = Color(0xFF1F4E46)
val ForestSlateDark = Color(0xFF12332D)
val SoftSageMist = Color(0xFFE2EFEA)
val SageMintDarkMode = Color(0xFF7DC4B3)

val WarmTerracotta = Color(0xFF8C5E3C)
val WarmSandContainer = Color(0xFFF5EAE1)
val MutedSlateTeal = Color(0xFF4B5D67)

val WarmLinenBg = Color(0xFFF6F4EF)
val WarmIvorySurface = Color(0xFFFFFDF9)
val WarmOatVariant = Color(0xFFEFECE4)
val DeepPineInk = Color(0xFF1C2321)
val WarmMossSecondary = Color(0xFF55615D)
val WarmLinenBorder = Color(0xFFE6E1D6)

@Immutable
data class BiSemanticColors(
    val positive: Color,
    val positiveContainer: Color,
    val negative: Color,
    val negativeContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val purple: Color,
    val purpleContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val tableHeaderBg: Color,
    val tableAltRowBg: Color,
    val borderSubtle: Color,
    val chartPalette: List<Color>
)

private val LightBiSemanticColors = BiSemanticColors(
    positive = Color(0xFF1B7A5A),
    positiveContainer = Color(0xFFE4F4ED),
    negative = Color(0xFFB83B3B),
    negativeContainer = Color(0xFFFCEAEA),
    warning = Color(0xFFB86B1D),
    warningContainer = Color(0xFFFDF2E2),
    purple = Color(0xFF6A4E85),
    purpleContainer = Color(0xFFF1ECF6),
    info = Color(0xFF2B627A),
    infoContainer = Color(0xFFE6F1F5),
    tableHeaderBg = Color(0xFFF2EFE7),
    tableAltRowBg = Color(0xFFFAF8F3),
    borderSubtle = WarmLinenBorder,
    chartPalette = listOf(
        Color(0xFF1F4E46), // Forest Slate
        Color(0xFFC26D4A), // Warm Terracotta
        Color(0xFF2D8A68), // Sage Emerald
        Color(0xFFC88428), // Warm Amber
        Color(0xFF3B6E8C), // Slate Teal
        Color(0xFF7A5C93)  // Muted Plum
    )
)

private val DarkBiSemanticColors = BiSemanticColors(
    positive = Color(0xFF4CC39B),
    positiveContainer = Color(0xFF15382C),
    negative = Color(0xFFE57B7B),
    negativeContainer = Color(0xFF3E1F1F),
    warning = Color(0xFFE8AD5C),
    warningContainer = Color(0xFF3D2C16),
    purple = Color(0xFFC0A3DB),
    purpleContainer = Color(0xFF2F233B),
    info = Color(0xFF72B5CF),
    infoContainer = Color(0xFF19323D),
    tableHeaderBg = Color(0xFF232C28),
    tableAltRowBg = Color(0xFF181F1C),
    borderSubtle = Color(0xFF2F3A35),
    chartPalette = listOf(
        Color(0xFF7DC4B3),
        Color(0xFFE09A79),
        Color(0xFF5AD0A5),
        Color(0xFFEBB666),
        Color(0xFF7BB8D4),
        Color(0xFFC2A3DB)
    )
)

val LocalBiColors = staticCompositionLocalOf { LightBiSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = ForestSlatePrimary,
    onPrimary = WarmIvorySurface,
    primaryContainer = SoftSageMist,
    onPrimaryContainer = ForestSlateDark,
    secondary = WarmTerracotta,
    onSecondary = WarmIvorySurface,
    secondaryContainer = WarmSandContainer,
    onSecondaryContainer = Color(0xFF4A2E1A),
    tertiary = MutedSlateTeal,
    onTertiary = WarmIvorySurface,
    background = WarmLinenBg,
    onBackground = DeepPineInk,
    surface = WarmIvorySurface,
    onSurface = DeepPineInk,
    surfaceVariant = WarmOatVariant,
    onSurfaceVariant = WarmMossSecondary,
    outline = WarmLinenBorder,
    outlineVariant = Color(0xFFD6CFC2),
    error = Color(0xFFB83B3B),
    onError = WarmIvorySurface
)

private val DarkColorScheme = darkColorScheme(
    primary = SageMintDarkMode,
    onPrimary = Color(0xFF0E2B25),
    primaryContainer = Color(0xFF1E4039),
    onPrimaryContainer = Color(0xFFD7F0E8),
    secondary = Color(0xFFE0B089),
    onSecondary = Color(0xFF3B2413),
    secondaryContainer = Color(0xFF3E2C1F),
    onSecondaryContainer = Color(0xFFF6E3D2),
    tertiary = Color(0xFFA6BDC8),
    onTertiary = Color(0xFF1D2C33),
    background = Color(0xFF141917),
    onBackground = Color(0xFFF2EFE9),
    surface = Color(0xFF1C2320),
    onSurface = Color(0xFFF2EFE9),
    surfaceVariant = Color(0xFF262F2B),
    onSurfaceVariant = Color(0xFFB5BEB9),
    outline = Color(0xFF2F3A35),
    outlineVariant = Color(0xFF3F4C46),
    error = Color(0xFFE57B7B),
    onError = Color(0xFF441313)
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 21.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.25.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.35.sp
    )
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun M245Theme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val biColors = if (darkTheme) DarkBiSemanticColors else LightBiSemanticColors
    CompositionLocalProvider(LocalBiColors provides biColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
