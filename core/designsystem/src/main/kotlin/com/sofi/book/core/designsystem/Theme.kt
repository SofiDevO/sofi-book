package com.sofi.book.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sofi.book.core.model.AppAppearance
import com.sofi.book.core.model.ReaderTheme

// Identidad sofi-book: morado profundo (tecnología y elegancia), cian neón
// (modernidad y conectividad), libro abierto y órbita (BookOrbit/sincronización).
// Estética futurista: minimalismo con volumen. Versión clara en papel lila.
private val DeepPurple = Color(0xFF0B0620)
private val PurpleSurface = Color(0xFF140C33)
private val PurpleSurfaceHigh = Color(0xFF221847)
private val NeonCyan = Color(0xFF3FE3F2)
private val Lavender = Color(0xFFB69CFF)
private val LilacPaper = Color(0xFFF8F6FD)
private val DeepViolet = Color(0xFF6D28D9)
private val CyanInk = Color(0xFF0E7490)
private val Magenta = Color(0xFFF472B6)

val SofiDarkColors = darkColorScheme(
    primary = NeonCyan,
    onPrimary = Color(0xFF04202A),
    primaryContainer = Color(0xFF0C3B4A),
    onPrimaryContainer = Color(0xFFB8F4FF),
    secondary = Lavender,
    onSecondary = Color(0xFF1A0F3D),
    secondaryContainer = Color(0xFF33245E),
    onSecondaryContainer = Color(0xFFE9E1FF),
    tertiary = Magenta,
    onTertiary = Color(0xFF3B0A22),
    background = DeepPurple,
    onBackground = Color(0xFFECE8F8),
    surface = PurpleSurface,
    onSurface = Color(0xFFECE8F8),
    surfaceVariant = PurpleSurfaceHigh,
    onSurfaceVariant = Color(0xFFB3AAD0),
    outline = Color(0xFF4A3E75),
    outlineVariant = Color(0xFF2A2150),
    surfaceDim = Color(0xFF090418),
    surfaceBright = Color(0xFF2A2054),
    surfaceContainerLowest = Color(0xFF070314),
    surfaceContainerLow = Color(0xFF100827),
    surfaceContainer = PurpleSurface,
    surfaceContainerHigh = PurpleSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2C2158),
)

val SofiLightColors = lightColorScheme(
    primary = DeepViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E0FF),
    onPrimaryContainer = Color(0xFF2A1060),
    secondary = CyanInk,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFF7FF),
    onSecondaryContainer = Color(0xFF003544),
    tertiary = Color(0xFFBE185D),
    onTertiary = Color.White,
    background = LilacPaper,
    onBackground = Color(0xFF1B1430),
    surface = Color.White,
    onSurface = Color(0xFF1B1430),
    surfaceVariant = Color(0xFFEFEBFA),
    onSurfaceVariant = Color(0xFF5E5678),
    outline = Color(0xFFD6CFF0),
    outlineVariant = Color(0xFFE8E3F7),
    surfaceDim = Color(0xFFEDE9F7),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LilacPaper,
    surfaceContainer = Color(0xFFF2EEFB),
    surfaceContainerHigh = Color(0xFFECE7F8),
    surfaceContainerHighest = Color(0xFFE5DFF3),
)

/**
 * Tipografía de la UI de la app (Inter). El lector es independiente y aplica
 * sus propias fuentes desde sus ajustes.
 */
private val SofiUiFont = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private fun Typography.withUiFont(family: FontFamily): Typography = copy(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

private val SofiTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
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
).withUiFont(SofiUiFont)

@Composable
fun SofiBookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    appearance: AppAppearance = AppAppearance(),
    content: @Composable () -> Unit,
) {
    val base = if (darkTheme) SofiDarkColors else SofiLightColors
    MaterialTheme(
        colorScheme = base.withAppearance(appearance, darkTheme),
        typography = SofiTypography,
        content = content,
    )
}

/**
 * Esquema del lector derivado de su paleta: conserva los roles semánticos del
 * tema base y sustituye fondo, texto y acento.
 */
fun ReaderTheme.colors(): androidx.compose.material3.ColorScheme {
    val base = if (dark) SofiDarkColors else SofiLightColors
    val bg = Color(background)
    val fg = Color(foreground)
    val accent = Color(accent)
    return base.copy(
        background = bg,
        surface = bg,
        surfaceVariant = lerp(bg, fg, 0.10f),
        onBackground = fg,
        onSurface = fg,
        onSurfaceVariant = lerp(fg, bg, 0.30f),
        primary = accent,
        onPrimary = if (accent.luminance() > 0.55f) Color(0xFF0A0F22) else Color.White,
        secondary = lerp(accent, fg, 0.35f),
        outline = lerp(bg, fg, 0.30f),
        outlineVariant = lerp(bg, fg, 0.16f),
    )
}
