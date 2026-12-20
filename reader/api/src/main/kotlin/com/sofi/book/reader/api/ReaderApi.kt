package com.sofi.book.reader.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.ReaderLocator
import com.sofi.book.core.model.ReaderMetadata
import com.sofi.book.core.model.ReaderSettings
import com.sofi.book.core.model.TocEntry
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.StateFlow

data class ReaderRequest(
    val file: File,
    val format: MediaType,
    val initialLocator: ReaderLocator? = null,
    val settings: ReaderSettings = ReaderSettings(),
)

/**
 * Sesión de lectura independiente del motor.
 *
 * La UI solo conoce esta interfaz; cada motor decide si pinta con Readium
 * (EPUB/PDF) o con Compose (cómics).
 */
interface ReaderSession {
    val metadata: ReaderMetadata
    val toc: List<TocEntry>
    val locator: StateFlow<ReaderLocator>
    val ready: StateFlow<Boolean>

    suspend fun goTo(locator: ReaderLocator)
    suspend fun goForward(): Boolean
    suspend fun goBackward(): Boolean
    suspend fun applySettings(settings: ReaderSettings)
    fun close()
}

/**
 * Motor de lectura. Es un singleton de Hilt y aporta tanto el parseo como el
 * render de su formato, para que `feature:reader` no dependa de Readium.
 */
interface ReaderEngine {
    fun supports(format: MediaType): Boolean

    suspend fun open(request: ReaderRequest): AppResult<ReaderSession>

    @Composable
    fun Content(session: ReaderSession, modifier: Modifier)
}

@Singleton
class ReaderEngineRegistry @Inject constructor(
    private val engines: Set<@JvmSuppressWildcards ReaderEngine>,
) {
    fun engineFor(format: MediaType): ReaderEngine? =
        engines.firstOrNull { it.supports(format) }

    fun canRead(format: MediaType): Boolean = engineFor(format) != null
}
