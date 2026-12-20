package com.sofi.book.reader.comic

import android.content.Context
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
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

    private var settings: ReaderSettings = request.settings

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
        this.settings = settings
    }

    override fun close() {
        store.close()
    }

    @Composable
    fun Content(modifier: Modifier) {
        if (store.pageCount == 0) {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Este cómic no contiene páginas legibles.")
            }
            return
        }

        val pagerState = rememberPagerState(
            initialPage = _locator.value.pageIndex ?: 0,
            pageCount = { store.pageCount },
        )

        val currentLocator by locator.collectAsState()

        LaunchedEffect(currentLocator.pageIndex) {
            val target = (currentLocator.pageIndex ?: 0).coerceIn(0, store.pageCount - 1)
            if (target != pagerState.currentPage) pagerState.scrollToPage(target)
        }

        LaunchedEffect(pagerState.currentPage) {
            _locator.value = locatorFor(pagerState.currentPage)
        }

        HorizontalPager(
            state = pagerState,
            modifier = modifier.fillMaxSize(),
        ) { index ->
            ComicPage(index, this@ComicReaderSession)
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
private fun ComicPage(index: Int, session: ComicReaderSession) {
    val page by produceState<File?>(initialValue = null, index) {
        value = withContext(Dispatchers.IO) {
            runCatching { session.pageFile(index) }.getOrNull()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val file = page
        if (file == null) {
            CircularProgressIndicator()
        } else {
            var scale by remember(file) { mutableFloatStateOf(1f) }
            AsyncImage(
                model = file,
                contentDescription = "Página ${index + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = scale, scaleY = scale)
                    .pointerInput(file) {
                        detectTapGestures(
                            onDoubleTap = { scale = if (scale > 1f) 1f else 2.5f },
                        )
                    },
            )
        }
    }
}
