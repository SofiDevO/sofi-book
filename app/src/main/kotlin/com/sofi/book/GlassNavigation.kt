package com.sofi.book

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.annotation.StringRes
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

internal data class BottomTab(
    @StringRes val label: Int,
    val route: String,
    val icon: ImageVector,
)

/**
 * Menú inferior flotante con efecto «liquid glass»:
 * - Haze captura el contenido que queda detrás (hazeSource en el NavHost) y lo
 *   difumina con RenderEffect en Android 12+ y RenderScript en Android 10/11.
 * - Encima se pinta un cristal tintado, un borde especular y una pequeña línea
 *   de brillo superior para dar sensación de lente.
 * - Si el dispositivo no puede difuminar, Haze cae a un scrim casi opaco.
 */
@Composable
internal fun FloatingGlassNavBar(
    tabs: List<BottomTab>,
    currentRoute: String?,
    onSelect: (BottomTab) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(34.dp)

    val glassTop = if (dark) Color(0xFF1C1240) else Color(0xFFFFFFFF)
    val glassBottom = if (dark) Color(0xFF0E0824) else Color(0xFFF3F0FB)
    val topAlpha = if (dark) 0.62f else 0.62f
    val bottomAlpha = if (dark) 0.44f else 0.46f
    val borderTop = Color.White.copy(alpha = if (dark) 0.42f else 0.92f)
    val borderMid = Color.White.copy(alpha = if (dark) 0.07f else 0.22f)
    val borderBottom = Color.White.copy(alpha = if (dark) 0.20f else 0.52f)
    val fallback = if (dark) Color(0xFF140C33).copy(alpha = 0.94f) else Color(0xFFF8F6FD).copy(alpha = 0.94f)
    val specular = Color.White.copy(alpha = if (dark) 0.55f else 0.95f)
    val sheen = if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.20f)

    Box(
        modifier = modifier
            .shadow(
                elevation = 18.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.30f),
                spotColor = Color.Black.copy(alpha = 0.38f),
            )
            .clip(shape)
            .hazeEffect(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = glassTop.copy(alpha = topAlpha),
                    tints = listOf(
                        HazeTint(sheen),
                        HazeTint(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (dark) 0.10f else 0.24f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                    ),
                    blurRadius = 22.dp,
                    noiseFactor = 0.07f,
                    fallbackTint = HazeTint(fallback),
                ),
            ) {
                // En Android 10/11 el valor por defecto de Haze es false; lo
                // forzamos para usar RenderScript y tener blur real también ahí.
                blurEnabled = true
            }
            .background(
                Brush.verticalGradient(
                    listOf(
                        glassTop.copy(alpha = topAlpha),
                        glassBottom.copy(alpha = bottomAlpha),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(borderTop, borderMid, borderBottom),
                ),
                shape = shape,
            )
            .height(68.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                GlassNavItem(
                    tab = tab,
                    selected = currentRoute == tab.route,
                    onClick = { onSelect(tab) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        // Brillo especular en el borde superior del cristal.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.55f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, specular, Color.Transparent),
                    ),
                ),
        )
    }
}

@Composable
private fun GlassNavItem(
    tab: BottomTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val contentColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else scheme.onSurfaceVariant,
        label = "glass-nav-color",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.95f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "glass-nav-scale",
    )
    val shape = RoundedCornerShape(26.dp)
    val interactionSource = remember { MutableInteractionSource() }

    val selectedModifier = if (selected) {
        Modifier
            .background(
                Brush.verticalGradient(
                    listOf(
                        scheme.primary.copy(alpha = 0.28f),
                        scheme.primary.copy(alpha = 0.10f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        scheme.primary.copy(alpha = 0.70f),
                        scheme.primary.copy(alpha = 0.18f),
                    ),
                ),
                shape = shape,
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 2.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(selectedModifier)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = null,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(23.dp),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = stringResource(tab.label),
                color = contentColor,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.1.sp,
                maxLines = 1,
            )
        }
    }
}

private fun Color.luminance(): Float =
    0.2126f * red + 0.7152f * green + 0.0722f * blue
