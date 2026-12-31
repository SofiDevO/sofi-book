package com.sofi.book.core.domain

import com.sofi.book.core.common.AppResult
import com.sofi.book.core.model.AppAppearance
import com.sofi.book.core.model.Achievement
import com.sofi.book.core.model.AuthorSummary
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BookCollection
import com.sofi.book.core.model.BookDetail
import com.sofi.book.core.model.BookMetadataUpdate
import com.sofi.book.core.model.Bookmark
import com.sofi.book.core.model.BrowseCounts
import com.sofi.book.core.model.BrowseQuery
import com.sofi.book.core.model.DashboardData
import com.sofi.book.core.model.ExploreKind
import com.sofi.book.core.model.GenreSummary
import com.sofi.book.core.model.Library
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.Paged
import com.sofi.book.core.model.ReadStatus
import com.sofi.book.core.model.ReaderSettings
import com.sofi.book.core.model.ReadingProgress
import com.sofi.book.core.model.ReadingSession
import com.sofi.book.core.model.SeriesSummary
import com.sofi.book.core.model.SmartScopeSummary
import com.sofi.book.core.model.ThemeMode
import com.sofi.book.core.model.User
import com.sofi.book.core.model.UserStats
import java.io.File
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    fun observeSession(): Flow<Boolean>
    suspend fun login(serverUrl: String, username: String, password: String): AppResult<User>
    suspend fun currentUser(): AppResult<User>
    suspend fun logout()
    suspend fun refreshSession(): AppResult<Unit>

    /** Meta de lectura anual en los ajustes de usuario de BookOrbit (`null` la quita). */
    suspend fun setReadingGoal(goalBooks: Int?): AppResult<Unit>
}

interface LibraryRepository {
    fun observeLibraries(): Flow<List<Library>>
    fun observeBooks(): Flow<List<Book>>
    suspend fun refresh(libraryId: Long? = null): AppResult<Unit>

    /** Lanza el escaneo de una biblioteca en el servidor. */
    suspend fun scan(libraryId: Long): AppResult<Unit>
}

interface BookRepository {
    suspend fun getBook(bookId: Long): AppResult<BookDetail>

    /** Calificación personal del usuario, en pasos de 0,5; `null` la borra. */
    suspend fun setRating(bookId: Long, rating: Double?): AppResult<Unit>

    /** Estado de lectura en BookOrbit (leído, leyendo, abandonado…). */
    suspend fun setStatus(bookId: Long, status: ReadStatus): AppResult<Unit>

    /** Recomendaciones simples: mismo autor (o mismo estante) dentro de la biblioteca. */
    suspend fun similarBooks(book: Book, limit: Int = 12): AppResult<List<Book>>

    /** Edita los metadatos bibliográficos del libro en BookOrbit. */
    suspend fun updateMetadata(bookId: Long, update: BookMetadataUpdate): AppResult<Unit>

    /** Elimina el libro del servidor. */
    suspend fun deleteFromServer(bookId: Long): AppResult<Unit>

    /** Envía el libro por correo usando el destinatario rápido configurado. */
    suspend fun sendByEmail(bookId: Long): AppResult<Unit>
}

interface DownloadRepository {
    fun observeDownloads(): Flow<List<Book>>
    suspend fun download(bookId: Long, fileId: Long, format: MediaType): AppResult<File>
    suspend fun localFile(fileId: Long): File?
    suspend fun delete(fileId: Long): AppResult<Unit>
}

interface ProgressRepository {
    fun observeProgress(fileId: Long): Flow<ReadingProgress?>
    suspend fun latestForBook(bookId: Long): ReadingProgress?
    suspend fun save(progress: ReadingProgress)
    suspend fun syncPending(): AppResult<Unit>
    suspend fun fetchServerProgress(bookId: Long): AppResult<List<ReadingProgress>>
}

interface SessionRepository {
    suspend fun record(session: ReadingSession)
    suspend fun syncPending(): AppResult<Unit>
}

interface StatsRepository {
    fun observeAchievements(): Flow<List<Achievement>>
    fun observeStats(): Flow<UserStats?>
    suspend fun refresh(): AppResult<Unit>
}

interface DashboardRepository {
    /** Último dashboard guardado en Room, disponible sin conexión. */
    fun observeCached(): Flow<DashboardData?>

    /** Descarga el dashboard; si falla devuelve la caché marcada como local. */
    suspend fun load(): AppResult<DashboardData>
}

interface ConnectivityRepository {
    fun isOnline(): Boolean
    fun observeOnline(): Flow<Boolean>
}

interface ExploreRepository {
    suspend fun counts(): AppResult<BrowseCounts>
    suspend fun authors(query: BrowseQuery): AppResult<Paged<AuthorSummary>>
    suspend fun series(query: BrowseQuery): AppResult<Paged<SeriesSummary>>
    suspend fun genres(query: BrowseQuery): AppResult<Paged<GenreSummary>>
    suspend fun books(
        kind: ExploreKind,
        id: Long,
        page: Int = 0,
        size: Int = 100,
    ): AppResult<Paged<Book>>

    /** Colecciones del usuario; si se pasa [bookId], incluye `memberCount`. */
    suspend fun collections(bookId: Long? = null): AppResult<List<BookCollection>>

    suspend fun createCollection(name: String, description: String? = null): AppResult<BookCollection>

    suspend fun addBookToCollection(collectionId: Long, bookId: Long): AppResult<Unit>

    suspend fun smartScopes(): AppResult<List<SmartScopeSummary>>
}

/**
 * Marcadores y subrayados guardados en BookOrbit.
 *
 * La posición viaja como texto opaco en el campo `cfi` del servidor: el
 * lector Readium serializa ahí su locator (href, progreso, posición).
 */
interface ReadingMarksRepository {
    suspend fun bookmarks(bookId: Long): AppResult<List<Bookmark>>

    suspend fun createBookmark(
        bookId: Long,
        fileId: Long,
        locator: String,
        title: String,
    ): AppResult<Unit>

    suspend fun updateBookmark(
        bookId: Long,
        bookmarkId: Long,
        title: String,
        note: String?,
    ): AppResult<Unit>

    suspend fun deleteBookmark(bookId: Long, bookmarkId: Long): AppResult<Unit>

    suspend fun createHighlight(
        bookId: Long,
        fileId: Long,
        locator: String,
        text: String,
        chapterTitle: String?,
    ): AppResult<Unit>
}

interface PreferencesRepository {
    fun observeReaderSettings(): Flow<ReaderSettings>
    suspend fun updateReaderSettings(settings: ReaderSettings)
    fun observeServerUrl(): Flow<String>
    suspend fun setServerUrl(url: String)
    fun observeThemeMode(): Flow<ThemeMode>
    suspend fun setThemeMode(mode: ThemeMode)
    fun observeAppearance(): Flow<AppAppearance>
    suspend fun setAppearance(appearance: AppAppearance)
}
