package com.example.ui.theme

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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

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

val MaroonBrand = Color(0xFF800000)
val MaroonDark = Color(0xFF5D0000)
val MaroonSoft = Color(0xFFFFF0F0)
val MaroonLightDarkMode = Color(0xFFFFB4AB)

val SlateBg = Color(0xFFF5F7FB)
val SlateInk = Color(0xFF0F172A)
val SlateInkSecondary = Color(0xFF334155)
val SlateMuted = Color(0xFF64748B)
val SlateLine = Color(0xFFE5EAF1)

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
    positive = Color(0xFF059669),
    positiveContainer = Color(0xFFECFDF5),
    negative = Color(0xFFDC2626),
    negativeContainer = Color(0xFFFEF2F2),
    warning = Color(0xFFD97706),
    warningContainer = Color(0xFFFFFBEB),
    purple = Color(0xFF7C3AED),
    purpleContainer = Color(0xFFF3E8FF),
    info = Color(0xFF1D4ED8),
    infoContainer = Color(0xFFEFF6FF),
    tableHeaderBg = Color(0xFFF8FAFC),
    tableAltRowBg = Color(0xFFF1F5F9),
    borderSubtle = SlateLine,
    chartPalette = listOf(
        Color(0xFF800000),
        Color(0xFF1D4ED8),
        Color(0xFF059669),
        Color(0xFFD97706),
        Color(0xFF7C3AED),
        Color(0xFF0891B2)
    )
)

private val DarkBiSemanticColors = BiSemanticColors(
    positive = Color(0xFF34D399),
    positiveContainer = Color(0xFF064E3B),
    negative = Color(0xFFF87171),
    negativeContainer = Color(0xFF7F1D1D),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF78350F),
    purple = Color(0xFFC084FC),
    purpleContainer = Color(0xFF4C1D95),
    info = Color(0xFF60A5FA),
    infoContainer = Color(0xFF1E3A8A),
    tableHeaderBg = Color(0xFF1E293B),
    tableAltRowBg = Color(0xFF0F172A),
    borderSubtle = Color(0xFF334155),
    chartPalette = listOf(
        Color(0xFFF87171),
        Color(0xFF60A5FA),
        Color(0xFF34D399),
        Color(0xFFFBBF24),
        Color(0xFFC084FC),
        Color(0xFF22D3EE)
    )
)

val LocalBiColors = staticCompositionLocalOf { LightBiSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = MaroonBrand,
    onPrimary = Color.White,
    primaryContainer = MaroonSoft,
    onPrimaryContainer = MaroonDark,
    secondary = Color(0xFF1D4ED8),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEFF6FF),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color.White,
    background = SlateBg,
    onBackground = SlateInk,
    surface = Color.White,
    onSurface = SlateInk,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = SlateInkSecondary,
    outline = SlateLine,
    outlineVariant = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = MaroonLightDarkMode,
    onPrimary = MaroonDark,
    primaryContainer = MaroonBrand,
    onPrimaryContainer = MaroonSoft,
    secondary = Color(0xFF93C5FD),
    onSecondary = Color(0xFF1E3A8A),
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = Color(0xFFC084FC),
    onTertiary = Color(0xFF3B0764),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF131E33),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF475569),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.5.sp
    )
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp)
)

@Composable
fun M245Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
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
