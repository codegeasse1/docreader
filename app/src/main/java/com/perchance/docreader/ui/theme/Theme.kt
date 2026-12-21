package com.perchance.docreader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Semantic accent tokens used across tool cards, badges and status pills. */
object BrandColors {
    val Crimson = Color(0xFFD92D3A)
    val CrimsonBright = Color(0xFFFF5C68)
    val CrimsonSoftLight = Color(0xFFFDECEC)
    val CrimsonSoftDark = Color(0xFF3A1A1E)

    val Blue = Color(0xFF2563EB)
    val BlueSoft = Color(0xFFEFF4FF)
    val Indigo = Color(0xFF4F46E5)
    val IndigoSoft = Color(0xFFEEF2FF)
    val Teal = Color(0xFF0D9488)
    val TealSoft = Color(0xFFF0FDFA)
    val Amber = Color(0xFFD97706)
    val AmberSoft = Color(0xFFFFFBEB)
    val Emerald = Color(0xFF059669)
    val EmeraldSoft = Color(0xFFECFDF5)
    val Violet = Color(0xFF7C3AED)
    val VioletSoft = Color(0xFFF5F3FF)
    val Slate = Color(0xFF475569)
    val SlateSoft = Color(0xFFF1F5F9)
    val GoldStar = Color(0xFFF59E0B)

    val ReaderDarkBg = Color(0xFF14161B)
    val ReaderLightBg = Color(0xFFE4E6EC)
    val ReaderSepiaBg = Color(0xFFE8DFCE)
}

private val LightColors = lightColorScheme(
    primary = BrandColors.Crimson,
    onPrimary = Color.White,
    primaryContainer = BrandColors.CrimsonSoftLight,
    onPrimaryContainer = Color(0xFF5A0D13),
    secondary = BrandColors.Indigo,
    onSecondary = Color.White,
    secondaryContainer = BrandColors.IndigoSoft,
    onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = BrandColors.Teal,
    onTertiary = Color.White,
    background = Color(0xFFF5F6F9),
    onBackground = Color(0xFF14161D),
    surface = Color.White,
    onSurface = Color(0xFF14161D),
    surfaceVariant = Color(0xFFECEEF3),
    onSurfaceVariant = Color(0xFF5F687B),
    outline = Color(0xFFD6DAE4),
    outlineVariant = Color(0xFFE7EAF0),
    error = Color(0xFFB42318),
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = BrandColors.CrimsonBright,
    onPrimary = Color(0xFF3E0006),
    primaryContainer = BrandColors.CrimsonSoftDark,
    onPrimaryContainer = Color(0xFFFFDADF),
    secondary = Color(0xFF818CF8),
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = Color(0xFF232744),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF042F2E),
    background = Color(0xFF0E1015),
    onBackground = Color(0xFFF2F4F8),
    surface = Color(0xFF161922),
    onSurface = Color(0xFFF2F4F8),
    surfaceVariant = Color(0xFF222634),
    onSurfaceVariant = Color(0xFF969EB2),
    outline = Color(0xFF343A4D),
    outlineVariant = Color(0xFF242938),
    error = Color(0xFFF97066),
    onError = Color(0xFF450A0A),
)

private val DocReaderTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
    ),
)

val LocalIsDarkTheme = staticCompositionLocalOf { false }

@Composable
fun DocReaderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = DocReaderTypography,
            content = content,
        )
    }
}

/** Returns a subtle tinted surface color appropriate for light or dark mode. */
@Composable
fun tintSurface(accent: Color, lightAlpha: Float = 0.12f, darkAlpha: Float = 0.20f): Color {
    val dark = LocalIsDarkTheme.current
    return accent.copy(alpha = if (dark) darkAlpha else lightAlpha)
}
