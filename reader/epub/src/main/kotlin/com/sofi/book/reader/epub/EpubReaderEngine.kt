@file:OptIn(ExperimentalReadiumApi::class)

package com.sofi.book.reader.epub

import android.content.Context
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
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
import com.sofi.book.reader.api.ReaderSelection
import com.sofi.book.reader.api.ReaderSession
import com.sofi.book.reader.api.SelectionAction
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import org.readium.r2.navigator.Decoration
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.Color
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
                val source = patchEpub(request.file, context.cacheDir)
                val asset = assetRetriever.retrieve(source.toUrl())
                    .getOrNull()
                    ?: error(
                        com.sofi.book.core.common.AppMessages.text(
                            "No se pudo abrir el archivo EPUB",
                            "Couldn't open the EPUB file",
                        ),
                    )
                val publication = opener.open(asset, allowUserInteraction = false)
                    .getOrNull()
                    ?: error(
                        com.sofi.book.core.common.AppMessages.text(
                            "No se pudo leer la publicación EPUB",
                            "Couldn't read the EPUB publication",
                        ),
                    )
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

    // Solo se aplica la última preferencia pendiente: arrastrar un slider
    // dispara muchos envíos y Readium recompone el libro entero en cada uno.
    private val settingsRequests = MutableSharedFlow<ReaderSettings>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    init {
        scope.launch {
            settingsRequests.collect { pending ->
                navigator?.submitPreferences(pending.toEpubPreferences())
            }
        }
    }

    private val initialLocator: Locator? = request.initialLocator?.let(::resolve)

    override var onSelectionAction: ((SelectionAction, ReaderSelection) -> Unit)? = null

    /**
     * Menú propio al seleccionar texto: Copiar y Resaltar. El resaltado se
     * aplica como decoración del documento y se notifica a la capa superior
     * para guardarlo en BookOrbit.
     */
    fun handleSelection(action: SelectionAction) {
        val nav = navigator ?: return
        scope.launch {
            val selection = nav.currentSelection() ?: return@launch
            val locator = selection.locator
            if (action == SelectionAction.HIGHLIGHT) {
                runCatching {
                    nav.applyDecorations(
                        listOf(
                            Decoration(
                                id = "sofi-hl-${locator.hashCode()}",
                                locator = locator,
                                style = Decoration.Style.Highlight(tint = 0x66FFEB3B.toInt()),
                            ),
                        ),
                        group = "sofi-highlights",
                    )
                }
            }
            onSelectionAction?.invoke(
                action,
                ReaderSelection(
                    text = locator.text.highlight.orEmpty(),
                    locator = locator.toReaderLocator(),
                ),
            )
            nav.clearSelection()
        }
    }

    val fragmentFactory = EpubNavigatorFactory(publication).createFragmentFactory(
        initialLocator = initialLocator,
        initialPreferences = settings.toEpubPreferences(),
        listener = null,
        configuration = EpubNavigatorFragment.Configuration(
            selectionActionModeCallback = SelectionActionModeCallback(this),
        ),
    )

    fun attach(fragment: EpubNavigatorFragment) {
        navigator = fragment
        _ready.value = true
        fragment.view?.findWebView()?.let { webView ->
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                runCatching {
                    WebViewCompat.addDocumentStartJavaScript(
                        webView,
                        CONSTRAINT_JS,
                        setOf("*"),
                    )
                }
            }
        }

        scope.launch {
            // El DOM puede no estar listo al adjuntar; si la imagen desborda
            // la paginación se queda atascada y no habría cambio de locator
            // que dispare otra inyección. Se reintenta unos segundos.
            repeat(6) { attempt ->
                if (attempt > 0) delay(400)
                constrainMedia(fragment)
            }
            fragment.currentLocator.collect { locator ->
                _locator.value = locator.toReaderLocator()
                // El CSS inyectado vive en el documento actual: se reinyecta
                // al cambiar de recurso para que ninguna imagen desborde.
                constrainMedia(fragment)
            }
        }
    }

    /**
     * Las imágenes del EPUB pueden ser más anchas que la columna y bloquear
     * la paginación. Se limitan al 50 % del viewport (y nunca más que su
     * contenedor, 100 %, para no desbordar columnas estrechas), centradas y
     * con altura automática. No se usa 100vw a secas: el body tiene márgenes
     * de página y la imagen desbordaría dejando a Readium sin avanzar.
     */
    private suspend fun constrainMedia(fragment: EpubNavigatorFragment) {
        runCatching {
            fragment.evaluateJavascript(
                """
                (function() {
                  var id = 'sofi-fit-media';
                  var style = document.getElementById(id);
                  if (!style) {
                    style = document.createElement('style');
                    style.id = id;
                    document.head.appendChild(style);
                  }
                  style.textContent = '$FIT_MEDIA_CSS';
                })();
                """.trimIndent(),
            )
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
        settingsRequests.tryEmit(settings)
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

private const val MENU_COPY = 1
private const val MENU_HIGHLIGHT = 2

/** Reemplaza el menú de selección de Readium por Copiar y Resaltar. */
private class SelectionActionModeCallback(
    private val session: EpubReaderSession,
) : ActionMode.Callback {

    override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
        menu.add(Menu.NONE, MENU_COPY, 0, "Copiar")
        menu.add(Menu.NONE, MENU_HIGHLIGHT, 1, "Resaltar")
        return true
    }

    override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean = false

    override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
        val action = when (item.itemId) {
            MENU_COPY -> SelectionAction.COPY
            MENU_HIGHLIGHT -> SelectionAction.HIGHLIGHT
            else -> return false
        }
        session.handleSelection(action)
        mode.finish()
        return true
    }

    override fun onDestroyActionMode(mode: ActionMode) = Unit
}

private fun Locator.toReaderLocator(): ReaderLocator = ReaderLocator(
    progression = locations.totalProgression ?: locations.progression ?: 0.0,
    position = locations.position,
    href = href.toString(),
    title = title,
)

private fun ReaderSettings.toEpubPreferences(): EpubPreferences = EpubPreferences(
    // Readium usa un multiplicador: 1.0 = 100 %. Nuestro slider va en
    // "puntos" (12..32, por defecto 18), así que se normaliza.
    fontSize = (fontSize / 18.0).coerceIn(0.6, 2.2),
    lineHeight = lineHeight.toDouble(),
    pageMargins = margins.toDouble(),
    theme = when {
        theme == ReaderTheme.SEPIA -> Theme.SEPIA
        theme.dark -> Theme.DARK
        else -> Theme.LIGHT
    },
    // Los temas propios (Obsidian, Catppuccin, Nord…) se aplican como
    // colores explícitos sobre la base claro/oscuro de Readium.
    backgroundColor = Color(theme.background),
    textColor = Color(theme.foreground),
    publisherStyles = false,
)

private fun List<Link>.flattenToc(level: Int = 0): List<TocEntry> = flatMap { link ->
    listOf(TocEntry(link.title.orEmpty(), link.href.toString(), level)) +
        link.children.flattenToc(level + 1)
}

/**
 * Reescribe el EPUB insertando la hoja de estilo de ajuste en el <head> de
 * cada documento XHTML. Injectar CSS en el WebView no era fiable: Readium
 * recarga el documento y la regla desaparece, y las imágenes con tamaño fijo
 * del publicador vuelven a desbordar y bloquean la paginación.
 */
private fun patchEpub(source: File, cacheDir: File): File {
    fun isXhtml(name: String) =
        name.endsWith(".xhtml", true) || name.endsWith(".html", true) || name.endsWith(".htm", true)

    // La versión en el nombre invalida los EPUB ya parcheados en caché con
    // reglas anteriores (100vw/100vh y luego 100%).
    val patched = File(cacheDir, "fit-v3-${source.nameWithoutExtension}-${source.lastModified()}.epub")
    if (patched.exists() && patched.length() > 0) return patched

    val buffer = ByteArray(64 * 1024)
    ZipInputStream(source.inputStream().buffered()).use { zin ->
        ZipOutputStream(patched.outputStream().buffered()).use { zout ->
            while (true) {
                val entry = zin.nextEntry ?: break
                zout.putNextEntry(ZipEntry(entry.name))
                if (!entry.isDirectory && isXhtml(entry.name)) {
                    val text = zin.readBytes().toString(Charsets.UTF_8)
                    zout.write(text.injectFitStyle().toByteArray(Charsets.UTF_8))
                } else {
                    while (true) {
                        val read = zin.read(buffer)
                        if (read <= 0) break
                        zout.write(buffer, 0, read)
                    }
                }
                zout.closeEntry()
                zin.closeEntry()
            }
        }
    }
    return patched
}

/**
 * Imágenes y contenedores de solo imagen limitados a 50vw (sin superar su
 * contenedor), centrados y con altura automática. El viewport puede ser más
 * ancho que la columna por los márgenes de página; limitar al 100 % del
 * contenedor evita desbordes que impiden a Readium pasar de recurso.
 */
private const val FIT_MEDIA_CSS: String =
    "img,svg,image,video,object,embed,canvas{" +
        "max-width:min(50vw,100%)!important;max-height:100%!important;" +
        "height:auto!important;object-fit:contain!important;" +
        "margin-left:auto!important;margin-right:auto!important}" +
    "img[alt=\"cover\"]{display:block!important;width:100%!important;" +
        "max-width:min(50vw,100%)!important;height:auto!important;" +
        "margin-left:auto!important;margin-right:auto!important}" +
    "div:has(>img:only-child),div:has(>svg:only-child),div:has(>video:only-child)," +
        "div:has(>object:only-child),div:has(>embed:only-child),div:has(>canvas:only-child)," +
        "figure:has(>img:only-child),figure:has(>svg:only-child)," +
        "p:has(>img:only-child),p:has(>svg:only-child),.imagepage{" +
        "max-width:min(50vw,100%)!important;height:auto!important;" +
        "margin-left:auto!important;margin-right:auto!important;" +
        "text-align:center!important;box-sizing:border-box!important}"

private fun String.injectFitStyle(): String {
    val style = "<style id=\"sofi-fit-media\">$FIT_MEDIA_CSS</style>"
    return when {
        contains("<head", true) -> replace(Regex("<head[^>]*>", RegexOption.IGNORE_CASE)) {
            "${it.value}$style"
        }
        contains("<html", true) -> replace(Regex("<html[^>]*>", RegexOption.IGNORE_CASE)) {
            "${it.value}<head>$style</head>"
        }
        else -> this
    }
}

private val CONSTRAINT_JS: String = """
(function() {
  function apply() {
    var id = 'sofi-fit-media';
    var style = document.getElementById(id);
    if (!style) {
      style = document.createElement('style');
      style.id = id;
      (document.head || document.documentElement).appendChild(style);
    }
    style.textContent = '$FIT_MEDIA_CSS';
  }
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', apply);
  } else {
    apply();
  }
})();
"""

private fun android.view.View.findWebView(): android.webkit.WebView? = when (this) {
    is android.webkit.WebView -> this
    is android.view.ViewGroup ->
        (0 until childCount).firstNotNullOfOrNull { getChildAt(it).findWebView() }
    else -> null
}
