package com.sofi.book.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.sofi.book.core.model.AppAccent
import com.sofi.book.core.model.AppAppearance
import com.sofi.book.core.model.AppBackground

/**
 * Aplica la apariencia elegida por el usuario sobre el esquema base.
 *
 * Solo anula los roles necesarios: fondo/superficies cuando se elige un fondo,
 * y primario/secundario cuando se elige un acento. El resto del esquema
 * (errores, terciario, tipografía…) se mantiene.
 */
fun ColorScheme.withAppearance(appearance: AppAppearance, dark: Boolean): ColorScheme {
    var scheme = this

    appearance.background.resolve(dark)?.let { bg ->
        val toward = if (dark) Color.White else Color.Black
        scheme = scheme.copy(
            background = bg,
            surface = lerp(bg, Color.White, if (dark) 0.05f else 0.55f),
            surfaceVariant = lerp(bg, toward, if (dark) 0.13f else 0.07f),
            surfaceDim = lerp(bg, Color.Black, if (dark) 0.15f else 0.04f),
            surfaceBright = lerp(bg, Color.White, if (dark) 0.18f else 0.6f),
            surfaceContainerLowest = lerp(bg, if (dark) Color.Black else Color.White, if (dark) 0.2f else 1f),
            surfaceContainerLow = lerp(bg, toward, if (dark) 0.02f else 0.35f),
            surfaceContainer = lerp(bg, toward, if (dark) 0.05f else 0.55f),
            surfaceContainerHigh = lerp(bg, toward, if (dark) 0.09f else 0.65f),
            surfaceContainerHighest = lerp(bg, toward, if (dark) 0.13f else 0.75f),
            outlineVariant = lerp(bg, toward, if (dark) 0.2f else 0.12f),
            outline = lerp(bg, toward, if (dark) 0.32f else 0.28f),
        )
    }

    appearance.accent.resolve(dark)?.let { accent ->
        val onAccent = if (accent.luminance() > 0.55f) Color(0xFF0A0F22) else Color.White
        val base = scheme.background
        scheme = scheme.copy(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = lerp(accent, base, if (dark) 0.68f else 0.82f),
            onPrimaryContainer = lerp(accent, if (dark) Color.White else Color.Black, 0.6f),
            secondary = lerp(accent, if (dark) Color.White else Color.Black, 0.22f),
            onSecondary = onAccent,
            secondaryContainer = lerp(accent, base, if (dark) 0.76f else 0.88f),
            onSecondaryContainer = lerp(accent, if (dark) Color.White else Color.Black, 0.55f),
        )
    }

    return scheme
}

/** Color de muestra del fondo para los chips de Ajustes. */
fun AppBackground.previewColor(dark: Boolean): Color =
    resolve(dark) ?: if (dark) SofiDarkColors.background else SofiLightColors.background

/** Color de muestra del acento para los chips de Ajustes. */
fun AppAccent.previewColor(dark: Boolean): Color =
    resolve(dark) ?: if (dark) SofiDarkColors.primary else SofiLightColors.primary

/** true si el esquema actual es oscuro (para muestras y contrastes en UI). */
fun ColorScheme.isDarkScheme(): Boolean = background.luminance() < 0.5f

private fun AppBackground.resolve(dark: Boolean): Color? =
    (if (dark) this.dark else this.light).takeIf { it != 0 }?.let(::Color)

private fun AppAccent.resolve(dark: Boolean): Color? =
    (if (dark) this.dark else this.light).takeIf { it != 0 }?.let(::Color)

internal fun Color.luminance(): Float =
    0.2126f * red + 0.7152f * green + 0.0722f * blue
