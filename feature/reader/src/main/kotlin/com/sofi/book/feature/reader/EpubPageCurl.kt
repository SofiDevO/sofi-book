package com.sofi.book.feature.reader

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.Window
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Estado del page-curl del lector EPUB.
 *
 * La imagen es una captura de la página *anterior* al cambio: Readium ya ha
 * pintado la siguiente debajo, así que durante el arrastre solo se dibuja la
 * solapa que se despega. El progreso se lee en fase de dibujo, no en
 * composición, para que seguir el dedo no dispare recomposiciones.
 */
internal class PageCurlState {
    var progress by mutableFloatStateOf(0f)
        private set
    var active by mutableStateOf(false)
        private set
    var direction by mutableIntStateOf(1)
        private set

    private var bitmap: Bitmap? = null
    var image: ImageBitmap? = null
        private set
    private var busy = false

    val canStart: Boolean get() = !busy

    /**
     * Captura la ventana antes de navegar. Es asíncrona (PixelCopy), así que
     * el gesto puede terminar antes: los llamadores deben comprobar [busy].
     */
    suspend fun capture(window: Window?, view: View): Boolean {
        if (busy) return false
        // Si un curl anterior quedó a medias, el nuevo gesto lo recupera.
        if (active) cancel()
        if (view.width <= 0 || view.height <= 0) return false
        busy = true
        release()
        val captured = runCatching {
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: run {
            busy = false
            return false
        }

        val copied = if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    PixelCopy.request(window, captured, { result ->
                        if (cont.isActive) cont.resume(result == PixelCopy.SUCCESS)
                    }, Handler(Looper.getMainLooper()))
                }.onFailure {
                    if (cont.isActive) cont.resume(false)
                }
            }
        } else {
            // Fallback: captura por software (puede fallar con WebView acelerado).
            runCatching { view.draw(android.graphics.Canvas(captured)); true }.getOrDefault(false)
        }

        if (!copied || !busy) {
            captured.recycle()
            if (busy) busy = false else release()
            return false
        }
        bitmap = captured
        image = captured.asImageBitmap()
        return true
    }

    fun begin(direction: Int) {
        if (!busy || active) return
        this.direction = direction
        progress = 0f
        active = true
    }

    fun drag(value: Float) {
        if (!active) return
        progress = value.coerceIn(0f, 1f)
    }

    /**
     * Cierra el gesto animando hasta 1 (confirmado) o 0 (cancelado).
     * El `finally` garantiza que una cancelación del coroutine (salir del
     * lector, gesto del sistema) nunca deje la solapa congelada en pantalla.
     */
    suspend fun finish(commit: Boolean) {
        try {
            if (active) {
                Animatable(progress).animateTo(
                    targetValue = if (commit) 1f else 0f,
                    animationSpec = tween(durationMillis = if (commit) 240 else 200),
                ) { progress = value }
            }
        } finally {
            cancel()
        }
    }

    /**
     * Animación completa para un cambio disparado por toque o botón: la
     * captura ya cubre la pantalla, así que se recorre 0→1 y se libera.
     */
    suspend fun playThrough(durationMillis: Int = 320) {
        try {
            if (active) {
                Animatable(progress).animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = durationMillis),
                ) { progress = value }
            }
        } finally {
            cancel()
        }
    }

    fun cancel() {
        active = false
        busy = false
        release()
    }

    private fun release() {
        image = null
        bitmap?.let { if (!it.isRecycled) it.recycle() }
        bitmap = null
    }
}

@Composable
internal fun rememberPageCurlState(): PageCurlState {
    val state = remember { PageCurlState() }
    DisposableEffect(state) {
        onDispose { state.cancel() }
    }
    return state
}

/**
 * Capa que dibuja el page-curl sobre el contenido del lector.
 *
 * Primero se pinta el contenido real (la página nueva ya renderizada por
 * Readium) y encima la captura de la página anterior, recortada para dejar ver
 * la nueva donde el pliegue ya avanzó.
 */
internal fun Modifier.pageCurl(state: PageCurlState): Modifier = drawWithCache {
    val fold = Path()
    onDrawWithContent {
        drawContent()
        val image = state.image
        if (!state.active || image == null) return@onDrawWithContent
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@onDrawWithContent
        drawCurl(
            image = image,
            progress = state.progress,
            width = width,
            height = height,
            fromRight = state.direction > 0,
            fold = fold,
        )
    }
}

/**
 * @param fromRight true cuando la página se despega desde el borde derecho
 *   (avanzar); false cuando se despega desde el izquierdo (retroceder).
 */
private fun DrawScope.drawCurl(
    image: ImageBitmap,
    progress: Float,
    width: Float,
    height: Float,
    fromRight: Boolean,
    fold: Path,
) {
    val p = progress.coerceIn(0f, 1f)
    val edge = if (fromRight) width * (1f - p) else width * p
    // La solapa crece hasta la mitad del gesto y se estrecha al terminar.
    val flap = (width * 0.34f * (1f - abs(2f * p - 1f))).coerceAtLeast(0f)
    val shadow = 24.dp.toPx()

    if (fromRight) {
        // La página anterior sigue cubriendo lo aún no revelado (izquierda).
        clipRect(right = edge) {
            drawImage(image = image, topLeft = Offset.Zero)
        }
        if (flap > 1f) {
            fold.rewind()
            fold.moveTo(edge, 0f)
            fold.lineTo(edge + flap, 0f)
            fold.quadraticTo(edge + flap, height / 2f, edge + flap * 0.6f, height)
            fold.lineTo(edge, height)
            fold.close()
            drawPath(fold, brush = foldBrush(edge, edge + flap))
            drawFoldShadow(fromX = edge - shadow, toX = edge, height = height)
        }
    } else {
        // Retroceder: la página anterior se despega desde la izquierda.
        clipRect(left = edge) {
            drawImage(image = image, topLeft = Offset.Zero)
        }
        if (flap > 1f) {
            fold.rewind()
            fold.moveTo(edge, 0f)
            fold.lineTo(edge - flap, 0f)
            fold.quadraticTo(edge - flap, height / 2f, edge - flap * 0.6f, height)
            fold.lineTo(edge, height)
            fold.close()
            drawPath(fold, brush = foldBrush(edge - flap, edge))
            drawFoldShadow(fromX = edge, toX = edge + shadow, height = height)
        }
    }
}

private fun foldBrush(fromX: Float, toX: Float): Brush = Brush.horizontalGradient(
    colors = listOf(
        Color(0xFFF7F5F0),
        Color(0xFFD6D2C8),
        Color(0xFF9C988F),
    ),
    startX = fromX,
    endX = toX,
)

private fun DrawScope.drawFoldShadow(fromX: Float, toX: Float, height: Float) {
    val colors = if (fromX < toX) {
        listOf(Color.Transparent, Color(0x66000000))
    } else {
        listOf(Color(0x66000000), Color.Transparent)
    }
    drawRect(
        brush = Brush.horizontalGradient(colors = colors, startX = fromX, endX = toX),
        topLeft = Offset(fromX, 0f),
        size = Size(abs(toX - fromX), height),
    )
}
