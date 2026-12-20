package com.sofi.book.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sofi.book.core.model.ReaderTheme

// Paleta de la app: noche azulada con acentos turquesa, guiño a BookOrbit
// sin copiar su marca.
private val Ink = Color(0xFF0B1220)
private val InkSurface = Color(0xFF131C2E)
private val InkSurfaceHigh = Color(0xFF1C2740)
private val Turquoise = Color(0xFF2DD4BF)
private val Sand = Color(0xFFF2B880)
private val Paper = Color(0xFFFBF7F0)
private val PaperSurface = Color(0xFFFFFFFF)
private val Teal = Color(0xFF0F766E)
private val Clay = Color(0xFFB45309)

val SofiDarkColors = darkColorScheme(
    primary = Turquoise,
    onPrimary = Ink,
    primaryContainer = Color(0xFF0F3D3A),
    onPrimaryContainer = Color(0xFFB8F5EC),
    secondary = Sand,
    onSecondary = Ink,
    background = Ink,
    onBackground = Color(0xFFE8EDF5),
    surface = InkSurface,
    onSurface = Color(0xFFE8EDF5),
    surfaceVariant = InkSurfaceHigh,
    onSurfaceVariant = Color(0xFFA9B6C9),
    outline = Color(0xFF3A4A63),
)

val SofiLightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEFEA),
    onPrimaryContainer = Color(0xFF073B36),
    secondary = Clay,
    onSecondary = Color.White,
    background = Paper,
    onBackground = Color(0xFF231F1A),
    surface = PaperSurface,
    onSurface = Color(0xFF231F1A),
    surfaceVariant = Color(0xFFF0E9DD),
    onSurfaceVariant = Color(0xFF5C554C),
    outline = Color(0xFFD5CBBB),
)

val SofiSepiaColors = lightColorScheme(
    primary = Color(0xFF8B5E34),
    onPrimary = Color(0xFFFFF8EC),
    primaryContainer = Color(0xFFEBD9BC),
    onPrimaryContainer = Color(0xFF3F2A16),
    secondary = Color(0xFF7A6A4F),
    background = Color(0xFFF4ECD8),
    onBackground = Color(0xFF4A3728),
    surface = Color(0xFFFBF3E2),
    onSurface = Color(0xFF4A3728),
    surfaceVariant = Color(0xFFE9DEC6),
    onSurfaceVariant = Color(0xFF6B5947),
    outline = Color(0xFFC9B99B),
)

private val SofiTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun SofiBookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) SofiDarkColors else SofiLightColors,
        typography = SofiTypography,
        content = content,
    )
}

fun ReaderTheme.colors(): androidx.compose.material3.ColorScheme = when (this) {
    ReaderTheme.LIGHT -> SofiLightColors
    ReaderTheme.DARK -> SofiDarkColors
    ReaderTheme.SEPIA -> SofiSepiaColors
}
