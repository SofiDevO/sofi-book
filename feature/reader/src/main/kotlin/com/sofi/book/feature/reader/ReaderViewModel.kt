package com.sofi.book.feature.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sofi.book.core.common.AppMessages
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.common.userMessage
import com.sofi.book.core.domain.CreateBookmarkUseCase
import com.sofi.book.core.domain.CreateHighlightUseCase
import com.sofi.book.core.domain.DownloadBookUseCase
import com.sofi.book.core.domain.LocalBookFileUseCase
import com.sofi.book.core.domain.ObserveProgressUseCase
import com.sofi.book.core.domain.ObserveReaderSettingsUseCase
import com.sofi.book.core.domain.RecordSessionUseCase
import com.sofi.book.core.domain.SaveProgressUseCase
import com.sofi.book.core.domain.SyncProgressUseCase
import com.sofi.book.core.domain.SyncSessionsUseCase
import com.sofi.book.core.domain.UpdateReaderSettingsUseCase
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.ReaderLocator
import com.sofi.book.core.model.ReaderSettings
import com.sofi.book.core.model.ReadingProgress
import com.sofi.book.core.model.ReadingSession
import com.sofi.book.core.model.TocEntry
import com.sofi.book.reader.api.ReaderEngine
import com.sofi.book.reader.api.ReaderEngineRegistry
import com.sofi.book.reader.api.ReaderRequest
import com.sofi.book.reader.api.ReaderSelection
import com.sofi.book.reader.api.ReaderSession
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReaderUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val engine: ReaderEngine? = null,
    val session: ReaderSession? = null,
    val title: String = "",
    val format: MediaType = MediaType.UNKNOWN,
    val settings: ReaderSettings = ReaderSettings(),
    val toc: List<TocEntry> = emptyList(),
    val showSettings: Boolean = false,
    val showToc: Boolean = false,
    /** Mantiene la pantalla encendida mientras se lee. */
    val keepScreenOn: Boolean = false,
    /** Barras del lector visibles (se alternan con un toque central). */
    val chromeVisible: Boolean = true,
    /** Brillo de ventana (-1 = el del sistema). */
    val screenBrightness: Float = -1f,
)

@OptIn(FlowPreview::class)
@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val localFile: LocalBookFileUseCase,
    private val downloadBook: DownloadBookUseCase,
    observeSettings: ObserveReaderSettingsUseCase,
    private val persistSettings: UpdateReaderSettingsUseCase,
    observeProgress: ObserveProgressUseCase,
    private val saveProgress: SaveProgressUseCase,
    private val syncProgress: SyncProgressUseCase,
    private val recordSession: RecordSessionUseCase,
    private val syncSessions: SyncSessionsUseCase,
    private val registry: ReaderEngineRegistry,
    private val createBookmark: CreateBookmarkUseCase,
    private val createHighlight: CreateHighlightUseCase,
) : ViewModel() {

    private val bookId: Long = checkNotNull(savedStateHandle["bookId"])
    private val fileId: Long = checkNotNull(savedStateHandle["fileId"])
    private val format: MediaType = MediaType.valueOf(checkNotNull(savedStateHandle["format"]))

    private val _state = MutableStateFlow(ReaderUiState(format = format))
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    private val closed = AtomicBoolean(false)
    private val finalizeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionId = UUID.randomUUID().toString()
    private var startedAt: Instant = Instant.now()
    private var startProgress: Double = 0.0
    private var lastProgress: Double = 0.0

    // Los sliders emiten en cada frame. El motor recibe el último valor en
    // cuanto puede (en vivo, coalescido por la sesión) y DataStore se escribe
    // con debounce para no castigar el disco.
    private val pendingApply = MutableStateFlow<ReaderSettings?>(null)
    private val pendingPersist = MutableStateFlow<ReaderSettings?>(null)

    init {
        viewModelScope.launch { open(observeSettings, observeProgress) }
        viewModelScope.launch {
            pendingApply
                .filterNotNull()
                .collect { settings -> _state.value.session?.applySettings(settings) }
        }
        viewModelScope.launch {
            pendingPersist
                .filterNotNull()
                .debounce(400)
                .collect { settings -> persistSettings(settings) }
        }
    }

    private suspend fun open(
        observeSettings: ObserveReaderSettingsUseCase,
        observeProgress: ObserveProgressUseCase,
    ) {
        try {
            val settings = observeSettings().first()
            val savedProgress = observeProgress(fileId).first()
            startProgress = savedProgress?.percentage ?: 0.0
            lastProgress = startProgress

            val file = localFile(fileId) ?: run {
                when (val download = downloadBook(bookId, fileId, format)) {
                    is AppResult.Success -> download.value
                    is AppResult.Failure -> {
                        _state.update {
                            it.copy(loading = false, error = download.error.userMessage())
                        }
                        return
                    }
                }
            }

            val engine = registry.engineFor(format)
            if (engine == null) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = AppMessages.text(
                            es = "No hay motor para el formato ${format.name}.",
                            en = "No reader engine for format ${format.name}.",
                        ),
                    )
                }
                return
            }

            val session = when (
                val result = engine.open(
                    ReaderRequest(
                        file = file,
                        format = format,
                        initialLocator = savedProgress?.toLocator(),
                        settings = settings,
                    )
                )
            ) {
                is AppResult.Success -> result.value
                is AppResult.Failure -> {
                    _state.update {
                        it.copy(loading = false, error = result.error.userMessage())
                    }
                    return
                }
            }

            startedAt = Instant.now()
            _state.update {
                it.copy(
                    loading = false,
                    engine = engine,
                    session = session,
                    title = session.metadata.title.orEmpty(),
                    settings = settings,
                    toc = session.toc,
                )
            }

            viewModelScope.launch {
                session.locator
                    .debounce(1_500)
                    .collect { locator -> persistProgress(locator, pendingSync = true) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    loading = false,
                    error = e.message ?: AppMessages.text(
                        "Error al abrir el libro",
                        "Error opening the book",
                    ),
                )
            }
        }
    }

    private suspend fun persistProgress(locator: ReaderLocator, pendingSync: Boolean) {
        lastProgress = locator.progression
        saveProgress(
            ReadingProgress(
                fileId = fileId,
                bookId = bookId,
                percentage = locator.progression,
                pageNumber = locator.position,
                locatorHref = locator.href,
                locatorProgression = locator.progression,
                locatorPosition = locator.position,
                locatorTitle = locator.title,
                pendingSync = pendingSync,
            )
        )
    }

    fun showSettings(show: Boolean) = _state.update { it.copy(showSettings = show) }

    fun toggleCaffeine() = _state.update { it.copy(keepScreenOn = !it.keepScreenOn) }

    fun toggleChrome() = _state.update { it.copy(chromeVisible = !it.chromeVisible) }

    fun setBrightness(value: Float) {
        _state.update { it.copy(screenBrightness = value.coerceIn(0.05f, 1f)) }
    }

    fun setFontSize(size: Float) {
        updateSettings(_state.value.settings.copy(fontSize = size.coerceIn(12f, 32f)))
    }

    fun showToc(show: Boolean) = _state.update { it.copy(showToc = show) }

    fun goForward() {
        viewModelScope.launch { _state.value.session?.goForward() }
    }

    fun goBackward() {
        viewModelScope.launch { _state.value.session?.goBackward() }
    }

    fun goToProgression(progression: Double) {
        viewModelScope.launch {
            _state.value.session?.goTo(ReaderLocator(progression = progression))
        }
    }

    fun goToEntry(entry: TocEntry) {
        viewModelScope.launch {
            _state.value.session?.goTo(ReaderLocator(href = entry.href, title = entry.title))
            _state.update { it.copy(showToc = false) }
        }
    }

    /** Guarda un marcador de la posición actual en BookOrbit. */
    fun addBookmark(onResult: (Boolean) -> Unit) {
        val locator = _state.value.session?.locator?.value ?: return onResult(false)
        viewModelScope.launch {
            val result = createBookmark(
                bookId = bookId,
                fileId = fileId,
                locator = locator.toBookOrbitPosition(),
                title = locator.title ?: AppMessages.text(
                    "Página ${locator.position ?: 1}",
                    "Page ${locator.position ?: 1}",
                ),
            )
            onResult(result is AppResult.Success)
        }
    }

    /** Guarda en BookOrbit el subrayado de la selección actual. */
    fun saveHighlight(selection: ReaderSelection, onResult: (Boolean) -> Unit = {}) {
        if (selection.text.isBlank()) return onResult(false)
        viewModelScope.launch {
            val result = createHighlight(
                bookId = bookId,
                fileId = fileId,
                locator = selection.locator.toBookOrbitPosition(),
                text = selection.text,
                chapterTitle = selection.locator.title,
            )
            onResult(result is AppResult.Success)
        }
    }

    fun updateSettings(settings: ReaderSettings) {
        // En caliente: el panel ya aplica al mover el slider; aquí solo se
        // guarda la intención y se coalesce antes de escribir en DataStore.
        _state.update { it.copy(settings = settings) }
        pendingApply.value = settings
        pendingPersist.value = settings
    }

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        val session = _state.value.session
        val locator = session?.locator?.value

        // No usamos viewModelScope: onCleared lo cancela justo después de
        // llamar a close(), y necesitamos terminar de guardar progreso y
        // cerrar la sesión de lectura.
        finalizeScope.launch {
            runCatching {
                if (locator != null) persistProgress(locator, pendingSync = true)
                val endedAt = Instant.now()
                val duration = java.time.Duration.between(startedAt, endedAt).seconds.toInt()
                if (duration >= 30) {
                    recordSession(
                        ReadingSession(
                            sessionId = sessionId,
                            fileId = fileId,
                            startedAt = startedAt.toString(),
                            endedAt = endedAt.toString(),
                            durationSeconds = duration,
                            progressDelta = (lastProgress - startProgress) * 100.0,
                            endProgress = lastProgress * 100.0,
                        )
                    )
                }
                syncProgress()
                syncSessions()
            }
            runCatching { session?.close() }
            finalizeScope.cancel()
        }
    }

    override fun onCleared() {
        close()
        super.onCleared()
    }
}

/**
 * Posición que se envía a BookOrbit en el campo `cfi`: el servidor la trata
 * como texto opaco ligado al archivo, y aquí serializamos el locator de
 * Readium para poder resolverla al reabrir el libro en esta app.
 */
private fun ReaderLocator.toBookOrbitPosition(): String = buildString {
    append("readium:")
    append(href.orEmpty())
    append('#')
    append(progression)
    position?.let { append(":p").append(it) }
}
