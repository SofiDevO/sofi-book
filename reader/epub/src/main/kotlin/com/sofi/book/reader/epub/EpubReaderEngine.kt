@file:OptIn(ExperimentalReadiumApi::class)

package com.sofi.book.reader.epub

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.sofi.book.core.common.AppError
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.ReaderLocator
import com.sofi.book.core.model.ReaderMetadata
import com.sofi.book.core.model.ReaderSettings
import com.sofi.book.core.model.ReaderTheme
import com.sofi.book.core.model.TocEntry
import com.sofi.book.reader.api.FragmentReaderHost
import com.sofi.book.reader.api.ReaderEngine
import com.sofi.book.reader.api.ReaderRequest
import com.sofi.book.reader.api.ReaderSession
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.shared.util.toUrl
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser

@Singleton
class EpubReaderEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) : ReaderEngine {

    override fun supports(format: MediaType): Boolean =
        format == MediaType.EPUB || format == MediaType.KEPUB

    override suspend fun open(request: ReaderRequest): AppResult<ReaderSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val httpClient = DefaultHttpClient()
                val assetRetriever = AssetRetriever(context.contentResolver, httpClient)
                val opener = PublicationOpener(
                    DefaultPublicationParser(
                        context = context,
                        httpClient = httpClient,
                        assetRetriever = assetRetriever,
                        pdfFactory = null,
                    )
                )
                val asset = assetRetriever.retrieve(request.file.toUrl())
                    .getOrNull()
                    ?: error("No se pudo abrir el archivo EPUB")
                val publication = opener.open(asset, allowUserInteraction = false)
                    .getOrNull()
                    ?: error("No se pudo leer la publicación EPUB")
                val positions = publication.positions()
                EpubReaderSession(publication, positions, request)
            }.fold(
                onSuccess = { AppResult.Success(it) },
                onFailure = { AppResult.Failure(AppError.Local(it)) },
            )
        }

    @Composable
    override fun Content(session: ReaderSession, modifier: Modifier) {
        val epubSession = session as? EpubReaderSession ?: return
        FragmentReaderHost(
            fragmentClass = EpubNavigatorFragment::class.java,
            factory = epubSession.fragmentFactory,
            onFragmentReady = epubSession::attach,
            modifier = modifier,
        )
    }
}

class EpubReaderSession(
    private val publication: Publication,
    private val positions: List<Locator>,
    request: ReaderRequest,
) : ReaderSession {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val metadata: ReaderMetadata = ReaderMetadata(
        title = publication.metadata.title,
        authors = publication.metadata.authors.map { it.name },
        pageCount = positions.size.takeIf { it > 0 },
    )

    override val toc: List<TocEntry> = publication.tableOfContents.flattenToc()

    private val _locator = MutableStateFlow(request.initialLocator ?: ReaderLocator())
    override val locator: StateFlow<ReaderLocator> = _locator.asStateFlow()

    private val _ready = MutableStateFlow(false)
    override val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private var settings: ReaderSettings = request.settings
    private var navigator: EpubNavigatorFragment? = null

    private val initialLocator: Locator? = request.initialLocator?.let(::resolve)

    val fragmentFactory = EpubNavigatorFactory(publication).createFragmentFactory(
        initialLocator = initialLocator,
        initialPreferences = settings.toEpubPreferences(),
        listener = null,
    )

    fun attach(fragment: EpubNavigatorFragment) {
        navigator = fragment
        _ready.value = true
        scope.launch {
            fragment.currentLocator.collect { locator ->
                _locator.value = locator.toReaderLocator()
            }
        }
    }

    override suspend fun goTo(locator: ReaderLocator) {
        _locator.value = locator
        navigator?.go(resolve(locator) ?: return, animated = true)
    }

    override suspend fun goForward(): Boolean = navigator?.goForward(animated = true) ?: false

    override suspend fun goBackward(): Boolean = navigator?.goBackward(animated = true) ?: false

    override suspend fun applySettings(settings: ReaderSettings) {
        this.settings = settings
        navigator?.submitPreferences(settings.toEpubPreferences())
    }

    override fun close() {
        navigator = null
        scope.cancel()
    }

    private fun resolve(locator: ReaderLocator): Locator? {
        locator.position?.let { position ->
            positions.getOrNull(position - 1)?.let { return it }
        }
        if (locator.href != null) {
            positions.firstOrNull { it.href.toString() == locator.href }?.let { return it }
        }
        val target = locator.progression
        return positions.minByOrNull { position ->
            abs((position.locations.totalProgression ?: 0.0) - target)
        }
    }
}

private fun Locator.toReaderLocator(): ReaderLocator = ReaderLocator(
    progression = locations.totalProgression ?: locations.progression ?: 0.0,
    position = locations.position,
    href = href.toString(),
    title = title,
)

private fun ReaderSettings.toEpubPreferences(): EpubPreferences = EpubPreferences(
    fontSize = fontSize.toDouble(),
    lineHeight = lineHeight.toDouble(),
    pageMargins = margins.toDouble(),
    theme = when (theme) {
        ReaderTheme.LIGHT -> Theme.LIGHT
        ReaderTheme.DARK -> Theme.DARK
        ReaderTheme.SEPIA -> Theme.SEPIA
    },
    publisherStyles = false,
)

private fun List<Link>.flattenToc(level: Int = 0): List<TocEntry> = flatMap { link ->
    listOf(TocEntry(link.title.orEmpty(), link.href.toString(), level)) +
        link.children.flattenToc(level + 1)
}
