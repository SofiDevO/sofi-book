package com.sofi.book.reader.comic

import android.content.Context
import android.net.Uri
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.davemorrissey.labs.subscaleview.ImageSource
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView
import kotlin.math.abs
import com.sofi.book.core.common.AppError
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.ReaderLocator
import com.sofi.book.core.model.ReaderMetadata
import com.sofi.book.core.model.ReaderSettings
import com.sofi.book.core.model.TocEntry
import com.sofi.book.reader.api.ReaderEngine
import com.sofi.book.reader.api.ReaderRequest
import com.sofi.book.reader.api.ReaderSession
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Singleton
class ComicReaderEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) : ReaderEngine {

    override fun supports(format: MediaType): Boolean = when (format) {
        MediaType.CBZ, MediaType.CBR, MediaType.CB7 -> true
        else -> false
    }

    override suspend fun open(request: ReaderRequest): AppResult<ReaderSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val archive = ComicArchives.open(request.file, request.format)
                val cacheKey = "${request.file.nameWithoutExtension}_${request.file.length()}"
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                val cacheDir = File(context.cacheDir, "comics/$cacheKey")
                ComicReaderSession(
                    store = ComicPageStore(archive, cacheDir),
                    title = request.file.nameWithoutExtension,
                    request = request,
                )
            }.fold(
                onSuccess = { AppResult.Success(it) },
                onFailure = { AppResult.Failure(AppError.Local(it)) },
            )
        }

    @Composable
    override fun Content(session: ReaderSession, modifier: Modifier) {
        val comicSession = session as? ComicReaderSession ?: return
        comicSession.Content(modifier)
    }
}

class ComicPageStore(
    private val archive: ComicArchive,
    private val directory: File,
) {
    val pageCount: Int = archive.pageNames.size

    @Synchronized
    fun page(index: Int): File {
        val name = archive.pageNames[index]
        val extension = name.substringAfterLast('.', "img").lowercase()
        val target = File(directory, "%05d.%s".format(index, extension))
        if (target.length() > 0L) return target

        directory.mkdirs()
        val temp = File(directory, "%05d.tmp".format(index))
        archive.openPage(index).use { input ->
            temp.outputStream().use { output -> input.copyTo(output) }
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        return target
    }

    fun close() = archive.close()
}

class ComicReaderSession(
    private val store: ComicPageStore,
    private val title: String,
    request: ReaderRequest,
) : ReaderSession {

    override val metadata: ReaderMetadata = ReaderMetadata(
        title = title,
        pageCount = store.pageCount.takeIf { it > 0 },
    )

    override val toc: List<TocEntry> = emptyList()

    private val startPage: Int = request.initialLocator?.pageIndex
        ?.coerceIn(0, (store.pageCount - 1).coerceAtLeast(0))
        ?: 0

    private val _locator = MutableStateFlow(locatorFor(startPage))
    override val locator: StateFlow<ReaderLocator> = _locator.asStateFlow()

    private val _ready = MutableStateFlow(store.pageCount > 0)
    override val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _settings = MutableStateFlow(request.settings)

    fun pageFile(index: Int): File = store.page(index)

    override suspend fun goTo(locator: ReaderLocator) {
        val index = locator.pageIndex
            ?: locator.position?.minus(1)
            ?: ((locator.progression * (store.pageCount - 1)).toInt())
        val clamped = index.coerceIn(0, (store.pageCount - 1).coerceAtLeast(0))
        _locator.value = locatorFor(clamped)
    }

    override suspend fun goForward(): Boolean {
        val next = (_locator.value.pageIndex ?: 0) + 1
        if (next >= store.pageCount) return false
        _locator.value = locatorFor(next)
        return true
    }

    override suspend fun goBackward(): Boolean {
        val previous = (_locator.value.pageIndex ?: 0) - 1
        if (previous < 0) return false
        _locator.value = locatorFor(previous)
        return true
    }

    override suspend fun applySettings(settings: ReaderSettings) {
        _settings.value = settings
    }

    override fun close() {
        store.close()
    }

    @Composable
    fun Content(modifier: Modifier) {
        if (store.pageCount == 0) {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.comic_no_pages))
            }
            return
        }

        val pagerState = rememberPagerState(
            initialPage = _locator.value.pageIndex ?: 0,
            pageCount = { store.pageCount },
        )

        val currentLocator by locator.collectAsState()
        val settings by _settings.collectAsState()

        LaunchedEffect(currentLocator.pageIndex, settings.pageTurnAnimation) {
            val target = (currentLocator.pageIndex ?: 0).coerceIn(0, store.pageCount - 1)
            if (target == pagerState.currentPage) return@LaunchedEffect
            // Solo se animan los cambios contiguos (toque, deslizamiento o
            // botones). Un salto largo de la barra de progreso es instantáneo:
            // animateScrollToPage haría un pre-salto que actualizaría
            // currentPage y reiniciaría este efecto a mitad de camino.
            if (settings.pageTurnAnimation && abs(target - pagerState.currentPage) == 1) {
                pagerState.animateScrollToPage(
                    page = target,
                    animationSpec = tween(
                        durationMillis = 280,
                        easing = FastOutSlowInEasing,
                    ),
                )
            } else {
                pagerState.scrollToPage(target)
            }
        }

        LaunchedEffect(pagerState.currentPage) {
            _locator.value = locatorFor(pagerState.currentPage)
        }

        // Pre-extrae la página anterior y la siguiente para que el pase de
        // página no espere a la descompresión del archivo.
        LaunchedEffect(pagerState.currentPage) {
            val neighbours = listOf(pagerState.currentPage - 1, pagerState.currentPage + 1)
                .filter { it in 0 until store.pageCount }
            if (neighbours.isEmpty()) return@LaunchedEffect
            withContext(Dispatchers.IO) {
                neighbours.forEach { index -> runCatching { store.page(index) } }
            }
        }

        val scope = rememberCoroutineScope()

        // El visor nativo consume el deslizamiento, así que el pager no se
        // arrastra con el dedo: las páginas cambian con el gesto observado en
        // ComicPage, con los toques en los bordes o con los botones, y el pager
        // se desliza animado entre páginas contiguas. Se dejan compuestas las
        // páginas vecinas para que el slide muestre la imagen ya cargada.
        HorizontalPager(
            state = pagerState,
            modifier = modifier
                .fillMaxSize()
                // Deja libre la zona de las barras flotantes del lector.
                .padding(top = 104.dp, bottom = 100.dp),
            userScrollEnabled = false,
            beyondViewportPageCount = if (settings.pageTurnAnimation) 1 else 0,
        ) { index ->
            ComicPage(
                index = index,
                session = this@ComicReaderSession,
                // Misma ruta que los botones de la barra inferior: el locator
                // actualiza el pager vía LaunchedEffect.
                onNext = { scope.launch { this@ComicReaderSession.goForward() } },
                onPrevious = { scope.launch { this@ComicReaderSession.goBackward() } },
            )
        }
    }

    private fun locatorFor(index: Int): ReaderLocator {
        val total = store.pageCount.coerceAtLeast(1)
        return ReaderLocator(
            progression = (index + 1).toDouble() / total,
            position = index + 1,
            pageIndex = index,
        )
    }
}

@Composable
private fun ComicPage(
    index: Int,
    session: ComicReaderSession,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
) {
    val page by produceState<File?>(initialValue = null, index) {
        value = withContext(Dispatchers.IO) {
            runCatching { session.pageFile(index) }.getOrNull()
        }
    }
    val viewHolder = remember { arrayOfNulls<ComicImageView>(1) }
    val currentOnNext by rememberUpdatedState(onNext)
    val currentOnPrevious by rememberUpdatedState(onPrevious)

    Box(
        modifier = Modifier
            .fillMaxSize()
            // El visor nativo cancela el gesto en cuanto detecta el deslizamiento
            // (avisa al padre para que cambie de página), así que el swipe se
            // observa aquí, en Initial y antes de que nadie consuma el evento,
            // sin consumir nada para no romper zoom, paneo ni toques.
            .pointerInput(Unit) {
                val swipeThreshold = maxOf(32.dp.toPx(), viewConfiguration.touchSlop * 2f)
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    val pointerId = down.id
                    val downX = down.position.x
                    val downY = down.position.y
                    var lastX = downX
                    var lastY = downY
                    var multiTouch = false
                    var active = true
                    while (active) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.size > 1) multiTouch = true
                        val change = event.changes.firstOrNull { it.id == pointerId }
                        if (change == null) {
                            multiTouch = true
                            break
                        }
                        lastX = change.position.x
                        lastY = change.position.y
                        when {
                            change.changedToUpIgnoreConsumed() -> active = false
                            !change.pressed -> {
                                multiTouch = true
                                active = false
                            }
                        }
                    }
                    if (multiTouch) return@awaitEachGesture
                    val dx = lastX - downX
                    val dy = lastY - downY
                    val atFitScale = viewHolder[0]?.isAtFitScale() == true
                    if (atFitScale &&
                        abs(dx) >= swipeThreshold &&
                        abs(dx) > abs(dy) * 1.3f
                    ) {
                        if (dx < 0f) currentOnNext() else currentOnPrevious()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val file = page
        if (file == null) {
            CircularProgressIndicator()
        } else {
            key(file) {
                AndroidView(
                    factory = { context ->
                        ComicImageView(context).apply {
                            setMaxScale(6f)
                            setDoubleTapZoomScale(2.5f)
                            setMinimumScaleType(SubsamplingScaleImageView.SCALE_TYPE_CENTER_INSIDE)
                            setPanLimit(SubsamplingScaleImageView.PAN_LIMIT_INSIDE)
                            this.onNext = currentOnNext
                            this.onPrevious = currentOnPrevious
                            setImage(ImageSource.uri(Uri.fromFile(file)))
                            viewHolder[0] = this
                        }
                    },
                    update = { view ->
                        view.onNext = currentOnNext
                        view.onPrevious = currentOnPrevious
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * Vista nativa de imagen con zoom/paneo (matriz de bitmap, como el visor PDF).
 * El cambio de página por deslizamiento lo observa [ComicPage] en Compose; aquí
 * solo se resuelven los toques en los bordes (izquierdo = anterior, derecho =
 * siguiente) y se deja que la vista gestione zoom y paneo.
 */
private class ComicImageView(context: Context) : SubsamplingScaleImageView(context) {

    var onNext: (() -> Unit)? = null
    var onPrevious: (() -> Unit)? = null

    private val detector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (!isAtFitScale()) return false
                when {
                    e.x < width / 3f -> onPrevious?.invoke()
                    e.x > width * 2f / 3f -> onNext?.invoke()
                    else -> return false
                }
                return true
            }
        },
    )

    fun isAtFitScale(): Boolean = minScale > 0f && scale <= minScale * 1.05f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        detector.onTouchEvent(event)
        return super.onTouchEvent(event)
    }
}
