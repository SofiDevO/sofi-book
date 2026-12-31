package com.sofi.book.core.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.sofi.book.core.common.AppMessages
import com.sofi.book.core.common.AppError
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.common.DispatchersProvider
import com.sofi.book.core.database.AchievementDao
import com.sofi.book.core.database.BookDao
import com.sofi.book.core.database.BookFileDao
import com.sofi.book.core.database.DashboardCacheDao
import com.sofi.book.core.database.DashboardCacheEntity
import com.sofi.book.core.database.DownloadDao
import com.sofi.book.core.database.DownloadEntity
import com.sofi.book.core.database.LibraryDao
import com.sofi.book.core.database.ProgressDao
import com.sofi.book.core.database.ReadingSessionEntity
import com.sofi.book.core.database.SessionDao
import com.sofi.book.core.database.UserStatsDao
import com.sofi.book.core.domain.AuthRepository
import com.sofi.book.core.domain.BookRepository
import com.sofi.book.core.domain.ConnectivityRepository
import com.sofi.book.core.domain.DashboardRepository
import com.sofi.book.core.domain.DownloadRepository
import com.sofi.book.core.domain.LibraryRepository
import com.sofi.book.core.domain.ProgressRepository
import com.sofi.book.core.domain.ReadingMarksRepository
import com.sofi.book.core.domain.SessionRepository
import com.sofi.book.core.domain.StatsRepository
import com.sofi.book.core.model.Achievement
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BookDetail
import com.sofi.book.core.model.BookMetadataUpdate
import com.sofi.book.core.model.Bookmark
import com.sofi.book.core.model.DashboardData
import com.sofi.book.core.model.DashboardShelf
import com.sofi.book.core.model.DiversitySummary
import com.sofi.book.core.model.HighlightSummary
import com.sofi.book.core.model.Library
import com.sofi.book.core.model.LibraryOverviewSummary
import com.sofi.book.core.model.LongWaitSummary
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.MonthlyChallengeSummary
import com.sofi.book.core.model.NeglectedGemSummary
import com.sofi.book.core.model.ReadStatus
import com.sofi.book.core.model.ReadingDnaSummary
import com.sofi.book.core.model.ReadingGoalSummary
import com.sofi.book.core.model.ReadingProgress
import com.sofi.book.core.model.ReadingRhythmDay
import com.sofi.book.core.model.ReadingRhythmSummary
import com.sofi.book.core.model.ReadingSession
import com.sofi.book.core.model.ReadingStreakSummary
import com.sofi.book.core.model.User
import com.sofi.book.core.model.UserStats
import com.sofi.book.core.model.YearProjectionSummary
import com.sofi.book.core.network.ApiProvider
import com.sofi.book.core.network.BooksQueryRequest
import com.sofi.book.core.network.BrowseCountsDto
import com.sofi.book.core.network.CreateAnnotationRequest
import com.sofi.book.core.network.CreateBookmarkRequest
import com.sofi.book.core.network.CurrentlyReadingWidgetDto
import com.sofi.book.core.network.DeleteBooksRequest
import com.sofi.book.core.network.DashboardScrollerBatchRequest
import com.sofi.book.core.network.DashboardScrollerBatchResponse
import com.sofi.book.core.network.DashboardScrollerItemRequest
import com.sofi.book.core.network.DashboardWidgetBatchRequest
import com.sofi.book.core.network.DashboardWidgetBatchResponse
import com.sofi.book.core.network.DiversityScoreDto
import com.sofi.book.core.network.HighlightOfTheDayDto
import com.sofi.book.core.network.LibraryDto
import com.sofi.book.core.network.LibraryOverviewDto
import com.sofi.book.core.network.LoginRequest
import com.sofi.book.core.network.LongWaitDto
import com.sofi.book.core.network.MonthlyChallengeDto
import com.sofi.book.core.network.NeglectedGemsDto
import com.sofi.book.core.network.PaginationDto
import com.sofi.book.core.network.PersonalRatingRequest
import com.sofi.book.core.network.ReadingDnaDto
import com.sofi.book.core.network.ReadingGoalDto
import com.sofi.book.core.network.ReadingRhythmDto
import com.sofi.book.core.network.ReadingSessionRequest
import com.sofi.book.core.network.ReadingStreakDto
import com.sofi.book.core.network.SetReadStatusRequest
import com.sofi.book.core.network.UpdateUserSettingsRequest
import com.sofi.book.core.network.SaveProgressRequest
import com.sofi.book.core.network.SessionStore
import com.sofi.book.core.network.YearProjectionDto
import com.sofi.book.core.network.normalizeServerUrl
import com.sofi.book.core.network.toAppError
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine as combineFlows
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import android.util.Log

internal suspend fun <T> safeCall(block: suspend () -> T): AppResult<T> = try {
    AppResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.e("SofiBook", "Fallo en operación de datos", e)
    AppResult.Failure(e.toAppError())
}

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val apiProvider: ApiProvider,
    private val sessionStore: SessionStore,
    private val dispatchers: DispatchersProvider,
) : AuthRepository {

    override fun observeSession(): Flow<Boolean> = sessionStore.observeAuthenticated()

    override suspend fun login(
        serverUrl: String,
        username: String,
        password: String,
    ): AppResult<User> = withContext(dispatchers.io) {
        safeCall {
            val normalizedUrl = serverUrl.normalizeServerUrl()
            require(normalizedUrl.isNotEmpty()) {
                AppMessages.text("Introduce la URL del servidor", "Enter the server URL")
            }
            sessionStore.saveServerUrl(normalizedUrl)
            val response = apiProvider.api().login(LoginRequest(username, password))
            val token = response.accessToken
                ?: throw IllegalStateException(
                    AppMessages.text("El servidor no devolvió un token", "The server returned no token"),
                )
            sessionStore.saveSession(token, response.refreshToken)
            response.user?.toDomain() ?: User(id = null, username = username)
        }
    }

    override suspend fun logout() = withContext(dispatchers.io) {
        sessionStore.clear()
    }

    override suspend fun currentUser(): AppResult<User> = withContext(dispatchers.io) {
        safeCall { apiProvider.api().me().toDomain() }
    }

    override suspend fun refreshSession(): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            val response = apiProvider.api().refresh()
            response.accessToken?.let { sessionStore.saveSession(it, response.refreshToken) }
            Unit
        }
    }

    override suspend fun setReadingGoal(goalBooks: Int?): AppResult<Unit> =
        withContext(dispatchers.io) {
            safeCall {
                apiProvider.api().updateUserSettings(
                    UpdateUserSettingsRequest(
                        settings = buildJsonObject {
                            put(
                                "dashboardConfig",
                                buildJsonObject { put("readingGoal", goalBooks) },
                            )
                        },
                    ),
                )
            }
        }
}

@Singleton
class LibraryRepositoryImpl @Inject constructor(
    private val apiProvider: ApiProvider,
    private val sessionStore: SessionStore,
    private val libraryDao: LibraryDao,
    private val bookDao: BookDao,
    private val bookFileDao: BookFileDao,
    private val downloadDao: DownloadDao,
    private val dispatchers: DispatchersProvider,
) : LibraryRepository {

    override fun observeLibraries(): Flow<List<Library>> =
        libraryDao.observeAll().map { libraries ->
            libraries.map {
                Library(it.id, it.name, it.coverAspectRatio, it.icon, it.bookCount)
            }
        }

    override fun observeBooks(): Flow<List<Book>> =
        combine(bookDao.observeAll(), downloadDao.observeAll()) { books, downloads ->
            val downloadedIds = downloads.map { it.bookId }.toSet()
            books.map { it.toDomain(downloaded = it.id in downloadedIds) }
        }

    override suspend fun scan(libraryId: Long): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall { apiProvider.api().scanLibrary(libraryId) }
    }

    override suspend fun refresh(libraryId: Long?): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            val api = apiProvider.api()
            val serverUrl = sessionStore.serverUrl()
            val libraries = api.libraries()
            libraryDao.upsertAll(
                libraries.map {
                    com.sofi.book.core.database.LibraryEntity(
                        id = it.id,
                        name = it.name,
                        coverAspectRatio = it.coverAspectRatio,
                        icon = it.icon,
                        bookCount = it.bookCount ?: it.workCount,
                    )
                }
            )

            val targets = libraryId?.let { listOf(it) } ?: libraries.map { it.id }
            targets.forEach { id -> fetchLibrary(api, id, serverUrl) }
        }
    }

    private suspend fun fetchLibrary(
        api: com.sofi.book.core.network.BookOrbitApi,
        libraryId: Long,
        serverUrl: String,
    ) {
        val pageSize = 100
        var page = 0
        var fetched = 0
        while (page < 100) {
            val result = api.libraryBooks(
                libraryId = libraryId,
                body = BooksQueryRequest(pagination = PaginationDto(page = page, size = pageSize)),
            )
            if (result.items.isEmpty()) break

            bookDao.upsertAll(result.items.map { it.toEntity(libraryId, serverUrl) })
            bookFileDao.upsertAll(
                result.items.flatMap { book -> book.files.map { it.toEntity(book.id) } }
            )

            fetched += result.items.size
            if (result.total > 0 && fetched >= result.total) break
            if (result.items.size < pageSize) break
            page++
        }
    }
}

@Singleton
class BookRepositoryImpl @Inject constructor(
    private val apiProvider: ApiProvider,
    private val sessionStore: SessionStore,
    private val bookDao: BookDao,
    private val bookFileDao: BookFileDao,
    private val downloadDao: DownloadDao,
    private val progressRepository: ProgressRepository,
    private val dispatchers: DispatchersProvider,
) : BookRepository {

    override suspend fun getBook(bookId: Long): AppResult<BookDetail> =
        withContext(dispatchers.io) {
            val networkResult = safeCall {
                val api = apiProvider.api()
                val dto = api.book(bookId)

                // `GET /books/{id}` no incluye readingProgress en BookOrbit v3.13.
                // La fuente real es /books/{id}/progress; se combina con la
                // posición local para no perder una lectura reciente sin sincronizar.
                val serverProgress = when (val result = progressRepository.fetchServerProgress(bookId)) {
                    is AppResult.Success -> result.value
                    is AppResult.Failure -> emptyList()
                }
                val best = listOfNotNull(
                    progressRepository.latestForBook(bookId),
                    serverProgress.maxByOrNull { it.updatedAt },
                ).maxByOrNull { it.updatedAt }

                val entity = dto.toEntity(libraryId = null, serverUrl = sessionStore.serverUrl())
                    .let { base ->
                        val progress = best?.takeIf { it.updatedAt > 0L || it.percentage > 0.0 }
                        val withProgress = if (progress == null) base else base.copy(
                            progressPercent = progress.percentage,
                            pageNumber = progress.pageNumber,
                            lastReadAt = Instant.ofEpochMilli(progress.updatedAt).toString(),
                        )
                        withProgress.copy(
                            rating = dto.rating ?: dto.ratingExact,
                            readStatus = dto.readStatus?.key,
                            detailCachedAt = System.currentTimeMillis(),
                        )
                    }
                bookDao.upsertAll(listOf(entity))
                val files = dto.files.map { it.toEntity(dto.id) }
                bookFileDao.upsertAll(files)
                val downloaded = downloadDao.getByBook(bookId).isNotEmpty()
                BookDetail(
                    book = entity.toDomain(downloaded = downloaded),
                    files = files.map { it.toDomain() },
                    rating = dto.rating ?: dto.ratingExact,
                    readStatus = dto.readStatus,
                )
            }
            if (networkResult is AppResult.Success) {
                networkResult
            } else {
                cachedBookDetail(bookId)?.let { AppResult.Success(it) } ?: networkResult
            }
        }

    /** Ficha cacheada en Room para abrir libros descargados sin conexión. */
    private suspend fun cachedBookDetail(bookId: Long): BookDetail? {
        val entity = bookDao.getById(bookId) ?: return null
        val files = bookFileDao.getByBook(bookId)
        val localProgress = progressRepository.latestForBook(bookId)
        val bookEntity = if (localProgress != null &&
            (localProgress.updatedAt > 0L || localProgress.percentage > 0.0)
        ) {
            entity.copy(
                progressPercent = localProgress.percentage,
                pageNumber = localProgress.pageNumber ?: entity.pageNumber,
                lastReadAt = if (localProgress.updatedAt > 0L) {
                    Instant.ofEpochMilli(localProgress.updatedAt).toString()
                } else {
                    entity.lastReadAt
                },
            )
        } else {
            entity
        }
        val downloaded = downloadDao.getByBook(bookId).isNotEmpty()
        return BookDetail(
            book = bookEntity.toDomain(downloaded = downloaded),
            files = files.map { it.toDomain() },
            rating = entity.rating,
            readStatus = ReadStatus.fromKey(entity.readStatus),
        )
    }

    override suspend fun setRating(bookId: Long, rating: Double?): AppResult<Unit> =
        withContext(dispatchers.io) {
            safeCall {
                apiProvider.api().setPersonalRating(
                    bookId,
                    PersonalRatingRequest(rating?.let { JsonPrimitive(it) } ?: JsonNull),
                )
                bookDao.updateRating(bookId, rating)
            }
        }

    override suspend fun setStatus(bookId: Long, status: ReadStatus): AppResult<Unit> =
        withContext(dispatchers.io) {
            safeCall {
                apiProvider.api().setReadStatus(bookId, SetReadStatusRequest(status.key))
                bookDao.updateReadStatus(bookId, status.key)
            }
        }

    override suspend fun similarBooks(book: Book, limit: Int): AppResult<List<Book>> =
        withContext(dispatchers.io) {
            safeCall {
                val libraryId = book.libraryId ?: return@safeCall emptyList()
                // `q` busca por título/autor: con el autor se obtienen libros
                // del mismo estante temático sin necesitar su id.
                val query = book.authors.firstOrNull()
                    ?: book.seriesName
                    ?: book.title
                val serverUrl = sessionStore.serverUrl()
                apiProvider.api()
                    .libraryBooks(
                        libraryId = libraryId,
                        body = BooksQueryRequest(
                            q = query,
                            pagination = PaginationDto(page = 0, size = limit + 1),
                        ),
                    )
                    .items
                    .filter { it.id != book.id }
                    .take(limit)
                    .map { it.toEntity(libraryId, serverUrl).toDomain() }
            }
        }

    override suspend fun updateMetadata(
        bookId: Long,
        update: BookMetadataUpdate,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            val isbn = update.isbn
                ?.filter { it.isDigit() || it == 'X' || it == 'x' }
                ?.ifBlank { null }
            val body = buildJsonObject {
                put("title", update.title.trim())
                put("subtitle", update.subtitle.nullableJsonText())
                put("authors", update.authors.toJsonStringArray())
                put("description", update.description.nullableJsonText(trim = false))
                put("publisher", update.publisher.nullableJsonText())
                put("publishedYear", update.publishedYear?.let { JsonPrimitive(it) } ?: JsonNull)
                put("language", update.language.nullableJsonText())
                put("seriesName", update.seriesName.nullableJsonText())
                put("seriesIndex", update.seriesIndex.nullableJsonText())
                put(
                    "isbn10",
                    when {
                        isbn == null -> JsonNull
                        isbn.length == 10 -> JsonPrimitive(isbn)
                        else -> JsonNull
                    },
                )
                put(
                    "isbn13",
                    when {
                        isbn == null -> JsonNull
                        isbn.length == 13 -> JsonPrimitive(isbn)
                        isbn.length != 10 -> JsonPrimitive(isbn)
                        else -> JsonNull
                    },
                )
                put("pageCount", update.pageCount?.takeIf { it > 0 }?.let { JsonPrimitive(it) } ?: JsonNull)
                put("genres", update.genres.toJsonStringArray())
                put("tags", update.tags.toJsonStringArray())
            }
            val response = apiProvider.api().updateBookMetadata(bookId, body)
            val existing = bookDao.getById(bookId)
            val serverUrl = sessionStore.serverUrl()
            val base = response.toEntity(existing?.libraryId, serverUrl)
            val saved = base.copy(
                libraryId = existing?.libraryId ?: base.libraryId,
                progressPercent = existing?.progressPercent ?: base.progressPercent,
                pageNumber = existing?.pageNumber ?: base.pageNumber,
                lastReadAt = existing?.lastReadAt ?: base.lastReadAt,
                rating = response.rating ?: response.ratingExact,
                readStatus = response.readStatus?.key,
                detailCachedAt = System.currentTimeMillis(),
            )
            bookDao.upsertAll(listOf(saved))
            bookFileDao.upsertAll(response.files.map { it.toEntity(response.id) })
            Unit
        }
    }

    override suspend fun deleteFromServer(bookId: Long): AppResult<Unit> =
        withContext(dispatchers.io) {
            safeCall {
                apiProvider.api().deleteBooks(DeleteBooksRequest(listOf(bookId)))
                downloadDao.getByBook(bookId).forEach { row ->
                    runCatching { File(row.localPath).delete() }
                }
                downloadDao.deleteByBook(bookId)
                bookFileDao.deleteByBook(bookId)
                bookDao.deleteById(bookId)
                Unit
            }
        }

    override suspend fun sendByEmail(bookId: Long): AppResult<Unit> =
        withContext(dispatchers.io) {
            safeCall {
                apiProvider.api().quickSendBook(bookId)
                Unit
            }
        }
}

private fun String?.nullableJsonText(trim: Boolean = true): JsonElement {
    val value = if (trim) this?.trim() else this?.trim()?.takeIf { it.isNotEmpty() } ?: return JsonNull
    return if (value.isNullOrEmpty()) JsonNull else JsonPrimitive(value)
}

private fun List<String>.toJsonStringArray(): JsonArray = JsonArray(
    map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .map { JsonPrimitive(it) }
)

@Singleton
class DownloadRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
    private val apiProvider: ApiProvider,
    private val bookDao: BookDao,
    private val downloadDao: DownloadDao,
    private val dispatchers: DispatchersProvider,
) : DownloadRepository {

    private val booksDir = File(context.filesDir, "books")

    override fun observeDownloads(): Flow<List<Book>> =
        combine(downloadDao.observeAll(), bookDao.observeAll()) { rows, books ->
            val byId = books.associateBy { it.id }
            rows.mapNotNull { row -> byId[row.bookId]?.toDomain(downloaded = true) }
        }

    override suspend fun download(
        bookId: Long,
        fileId: Long,
        format: MediaType,
    ): AppResult<File> = withContext(dispatchers.io) {
        val existing = downloadDao.get(fileId)
        if (existing != null) {
            val file = File(existing.localPath)
            if (file.exists()) return@withContext AppResult.Success(file)
        }

        safeCall {
            booksDir.mkdirs()
            val extension = format.extension.ifBlank { "bin" }
            val target = File(booksDir, "$fileId.$extension")
            val temp = File(booksDir, "$fileId.part")

            apiProvider.api().download(fileId).use { body ->
                temp.outputStream().use { output ->
                    body.byteStream().use { input -> input.copyTo(output) }
                }
            }

            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }

            downloadDao.upsert(
                DownloadEntity(
                    fileId = fileId,
                    bookId = bookId,
                    format = format.name,
                    localPath = target.absolutePath,
                    sizeBytes = target.length(),
                    downloadedAt = System.currentTimeMillis(),
                )
            )
            target
        }
    }

    override suspend fun localFile(fileId: Long): File? = withContext(dispatchers.io) {
        downloadDao.get(fileId)?.let { row ->
            File(row.localPath).takeIf { it.exists() }
        }
    }

    override suspend fun delete(fileId: Long): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            downloadDao.get(fileId)?.let { row -> File(row.localPath).delete() }
            downloadDao.delete(fileId)
        }
    }
}

@Singleton
class ProgressRepositoryImpl @Inject constructor(
    private val apiProvider: ApiProvider,
    private val progressDao: ProgressDao,
    private val bookDao: BookDao,
    private val dispatchers: DispatchersProvider,
) : ProgressRepository {

    override fun observeProgress(fileId: Long): Flow<ReadingProgress?> =
        progressDao.observe(fileId).map { it?.toDomain() }

    override suspend fun latestForBook(bookId: Long): ReadingProgress? = withContext(dispatchers.io) {
        progressDao.latestForBook(bookId)?.toDomain()
    }

    override suspend fun save(progress: ReadingProgress) = withContext(dispatchers.io) {
        val now = System.currentTimeMillis()
        progressDao.upsert(progress.toEntity().copy(updatedAt = now, pendingSync = true))
        bookDao.updateProgress(progress.bookId, progress.percentage, progress.pageNumber)
        bookDao.markRead(progress.bookId, Instant.now().toString())
    }

    override suspend fun syncPending(): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            val api = apiProvider.api()
            progressDao.pending().forEach { progress ->
                api.saveProgress(
                    fileId = progress.fileId,
                    body = SaveProgressRequest(
                        percentage = progress.percentage * 100.0,
                        pageNumber = progress.pageNumber,
                    ),
                )
                progressDao.markSynced(progress.fileId, progress.updatedAt)
            }
        }
    }

    override suspend fun fetchServerProgress(bookId: Long): AppResult<List<ReadingProgress>> =
        withContext(dispatchers.io) {
            safeCall {
                val remote = apiProvider.api().bookProgress(bookId).map { it.toDomain(bookId) }
                remote.forEach { progress ->
                    val local = progressDao.get(progress.fileId)
                    // Gana la posición más reciente: un progreso local recién
                    // escrito no debe ser pisado por una respuesta del servidor.
                    if (local == null || progress.updatedAt > local.updatedAt) {
                        progressDao.upsert(
                            progress.toEntity().copy(
                                locatorHref = local?.locatorHref,
                                locatorProgression = local?.locatorProgression,
                                locatorPosition = local?.locatorPosition,
                                locatorTitle = local?.locatorTitle,
                                pendingSync = false,
                            ),
                        )
                    }
                }
                val best = listOfNotNull(
                    remote.maxByOrNull { it.updatedAt },
                    progressDao.latestForBook(bookId)?.toDomain(),
                ).maxByOrNull { it.updatedAt }
                if (best != null && (best.updatedAt > 0L || best.percentage > 0.0)) {
                    bookDao.updateProgress(bookId, best.percentage, best.pageNumber)
                    if (best.updatedAt > 0L) {
                        bookDao.markRead(bookId, Instant.ofEpochMilli(best.updatedAt).toString())
                    }
                }
                remote
            }
        }
}

@Singleton
class SessionRepositoryImpl @Inject constructor(
    private val apiProvider: ApiProvider,
    private val sessionDao: SessionDao,
    private val dispatchers: DispatchersProvider,
) : SessionRepository {

    override suspend fun record(session: ReadingSession) = withContext(dispatchers.io) {
        sessionDao.insert(
            ReadingSessionEntity(
                sessionId = session.sessionId,
                fileId = session.fileId,
                startedAt = session.startedAt,
                endedAt = session.endedAt,
                durationSeconds = session.durationSeconds,
                progressDelta = session.progressDelta,
                endProgress = session.endProgress,
            )
        )
    }

    override suspend fun syncPending(): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            val api = apiProvider.api()
            sessionDao.pending().forEach { session ->
                api.saveSession(
                    fileId = session.fileId,
                    body = ReadingSessionRequest(
                        sessionId = session.sessionId,
                        startedAt = session.startedAt,
                        endedAt = session.endedAt,
                        durationSeconds = session.durationSeconds,
                        progressDelta = session.progressDelta,
                        endProgress = session.endProgress,
                    ),
                )
                sessionDao.markSynced(session.sessionId)
            }
        }
    }
}

@Singleton
class StatsRepositoryImpl @Inject constructor(
    private val apiProvider: ApiProvider,
    private val achievementDao: AchievementDao,
    private val userStatsDao: UserStatsDao,
    private val dispatchers: DispatchersProvider,
) : StatsRepository {

    override fun observeAchievements(): Flow<List<Achievement>> =
        achievementDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeStats(): Flow<UserStats?> =
        userStatsDao.observe().map { it?.toDomain() }

    override suspend fun refresh(): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            val api = apiProvider.api()
            var loaded = false
            var lastError: Throwable? = null

            // Un endpoint caído no debe dejar la pantalla vacía: se conserva
            // lo que ya hubiera en caché del otro.
            runCatching { api.achievements() }
                .onSuccess { catalogue ->
                    achievementDao.replaceAll(catalogue.achievements.map { it.toEntity() })
                    loaded = true
                }
                .onFailure { lastError = it }

            runCatching { api.statsSummary() }
                .onSuccess { summary ->
                    userStatsDao.upsert(summary.toEntity())
                    loaded = true
                }
                .onFailure { lastError = it }

            if (!loaded) {
                throw lastError ?: IllegalStateException(
                    AppMessages.text(
                        "No se pudieron cargar las estadísticas",
                        "Couldn't load your stats",
                    ),
                )
            }
        }
    }
}

internal fun AppError.asFailure(): AppResult.Failure = AppResult.Failure(this)

// ── Dashboard (Inicio) ─────────────────────────────────────────────────────

private val DASHBOARD_WIDGETS = listOf(
    "currently-reading",
    "reading-streak",
    "reading-goal",
    "monthly-challenge",
    "reading-rhythm",
    "reading-dna",
    "diversity-score",
    "library-overview",
    "year-projection",
    "highlight-of-the-day",
    "neglected-gems",
    "long-wait",
)

private val DASHBOARD_SCROLLERS = listOf(
    DashboardScrollerItemRequest(id = "recent", type = "recently-added", limit = 20),
    DashboardScrollerItemRequest(id = "continue", type = "continue-reading", limit = 20),
    DashboardScrollerItemRequest(id = "up-next", type = "up-next-in-series", limit = 20),
    DashboardScrollerItemRequest(id = "random", type = "random", limit = 12),
)

@Singleton
class DashboardRepositoryImpl @Inject constructor(
    private val apiProvider: ApiProvider,
    private val sessionStore: SessionStore,
    private val json: Json,
    private val cacheDao: DashboardCacheDao,
    private val dispatchers: DispatchersProvider,
) : DashboardRepository {

    override fun observeCached(): Flow<DashboardData?> =
        cacheDao.observe().map { row ->
            row?.let { decodePayload(sessionStore.serverUrl(), it.payload) }
        }

    override suspend fun load(): AppResult<DashboardData> = withContext(dispatchers.io) {
        val serverUrl = sessionStore.serverUrl()
        try {
            val api = apiProvider.api()

            // El dashboard es tolerante a fallos parciales: si un widget o la
            // lista de bibliotecas falla, el resto sigue pintándose.
            val libraries = runCatching { api.libraries() }.getOrDefault(emptyList())
            val counts = runCatching { api.browseCounts() }.getOrNull()
            val widgets = runCatching {
                api.dashboardWidgets(DashboardWidgetBatchRequest(DASHBOARD_WIDGETS))
            }.getOrNull()
            val scrollers = runCatching {
                api.dashboardScrollers(DashboardScrollerBatchRequest(DASHBOARD_SCROLLERS))
            }.getOrNull()

            val hasNetworkData = widgets != null || scrollers != null || counts != null
            if (!hasNetworkData) {
                cacheDao.get()?.let { row ->
                    decodePayload(serverUrl, row.payload)?.let { cached ->
                        return@withContext AppResult.Success(cached.copy(fromLocalCache = true))
                    }
                }
                // Ni red ni caché: mejor un error con reintento que un Inicio vacío.
                return@withContext AppResult.Failure(AppError.Network())
            }

            val data = mapDashboard(serverUrl, counts, libraries, widgets, scrollers)
            if (widgets != null || scrollers != null) {
                cacheDao.upsert(
                    DashboardCacheEntity(
                        payload = encodePayload(counts, libraries, widgets, scrollers),
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
            AppResult.Success(data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("SofiBook", "Dashboard sin red; usando caché", e)
            val cached = cacheDao.get()?.let { decodePayload(serverUrl, it.payload) }
            if (cached != null) {
                AppResult.Success(cached.copy(fromLocalCache = true))
            } else {
                AppResult.Failure(e.toAppError())
            }
        }
    }

    private fun encodePayload(
        counts: BrowseCountsDto?,
        libraries: List<LibraryDto>,
        widgets: DashboardWidgetBatchResponse?,
        scrollers: DashboardScrollerBatchResponse?,
    ): String = buildJsonObject {
        counts?.let { put("counts", json.encodeToJsonElement(BrowseCountsDto.serializer(), it)) }
        put("libraries", json.encodeToJsonElement(ListSerializer(LibraryDto.serializer()), libraries))
        widgets?.let {
            put("widgets", json.encodeToJsonElement(DashboardWidgetBatchResponse.serializer(), it))
        }
        scrollers?.let {
            put("scrollers", json.encodeToJsonElement(DashboardScrollerBatchResponse.serializer(), it))
        }
    }.toString()

    private fun decodePayload(serverUrl: String, payload: String): DashboardData? = runCatching {
        val root = json.parseToJsonElement(payload).jsonObject
        root["counts"]?.let { element ->
            json.decodeFromJsonElement(BrowseCountsDto.serializer(), element)
        }.let { counts ->
            val libraries = root["libraries"]?.let {
                json.decodeFromJsonElement(ListSerializer(LibraryDto.serializer()), it)
            }.orEmpty()
            val widgets = root["widgets"]?.let {
                json.decodeFromJsonElement(DashboardWidgetBatchResponse.serializer(), it)
            }
            val scrollers = root["scrollers"]?.let {
                json.decodeFromJsonElement(DashboardScrollerBatchResponse.serializer(), it)
            }
            mapDashboard(serverUrl, counts, libraries, widgets, scrollers)
        }
    }.getOrNull()

    private fun mapDashboard(
        serverUrl: String,
        counts: BrowseCountsDto?,
        libraries: List<LibraryDto>,
        widgets: DashboardWidgetBatchResponse?,
        scrollers: DashboardScrollerBatchResponse?,
    ): DashboardData {
        var data = DashboardData(
            browseCounts = counts?.toDomain(),
            libraries = libraries.map { it.toDomain() },
        )

        widgets?.items?.forEach { item ->
            val element = item.data ?: return@forEach
            if (item.failed) return@forEach
            data = when (item.type) {
                "currently-reading" -> decode(element, CurrentlyReadingWidgetDto.serializer())
                    ?.let { dto ->
                        data.copy(currentlyReading = dto.books.map { it.toDomain(serverUrl) })
                    } ?: data

                "reading-streak" -> decode(element, ReadingStreakDto.serializer())
                    ?.let { dto ->
                        data.copy(
                            streak = ReadingStreakSummary(
                                currentStreak = dto.currentStreak,
                                longestStreak = dto.longestStreak,
                                lastSevenDays = dto.lastSevenDays,
                                dailyMinutes = dto.dailyMinutes,
                                startDate = dto.startDate,
                            ),
                        )
                    } ?: data

                "reading-goal" -> decode(element, ReadingGoalDto.serializer())
                    ?.let { dto ->
                        data.copy(
                            readingGoal = ReadingGoalSummary(
                                goalBooks = dto.goalBooks,
                                completedBooks = dto.completedBooks,
                                year = dto.year,
                            ),
                        )
                    } ?: data

                "monthly-challenge" -> decode(element, MonthlyChallengeDto.serializer())
                    ?.let { dto ->
                        data.copy(
                            monthlyChallenge = MonthlyChallengeSummary(
                                challengeType = dto.challengeType,
                                title = dto.title,
                                description = dto.description,
                                progress = dto.progress,
                                target = dto.target,
                                completed = dto.completed,
                                month = dto.month,
                                year = dto.year,
                            ),
                        )
                    } ?: data

                "reading-rhythm" -> decode(element, ReadingRhythmDto.serializer())
                    ?.let { dto ->
                        data.copy(
                            readingRhythm = ReadingRhythmSummary(
                                days = dto.days.map { ReadingRhythmDay(it.date, it.readingSeconds) },
                                consistencyPercent = dto.consistencyPercent,
                                avgSecondsPerDay = dto.avgSecondsPerDay,
                                activeDays = dto.activeDays,
                                totalDays = dto.totalDays,
                            ),
                        )
                    } ?: data

                "reading-dna" -> decode(element, ReadingDnaDto.serializer())
                    ?.let { dto ->
                        data.copy(
                            readingDna = ReadingDnaSummary(
                                archetype = dto.archetype,
                                lengthLabel = dto.lengthLabel,
                                varietyLabel = dto.varietyLabel,
                                rhythmLabel = dto.rhythmLabel,
                                timeLabel = dto.timeLabel,
                                speedLabel = dto.speedLabel,
                                lengthScore = dto.lengthScore,
                                varietyScore = dto.varietyScore,
                                rhythmScore = dto.rhythmScore,
                                timeScore = dto.timeScore,
                                speedScore = dto.speedScore,
                                booksAnalyzed = dto.booksAnalyzed,
                            ),
                        )
                    } ?: data

                "diversity-score" -> decode(element, DiversityScoreDto.serializer())
                    ?.let { dto ->
                        data.copy(
                            diversity = DiversitySummary(
                                score = dto.score,
                                label = dto.label,
                                genreScore = dto.genreScore,
                                authorScore = dto.authorScore,
                                eraScore = dto.eraScore,
                                languageScore = dto.languageScore,
                                booksAnalyzed = dto.booksAnalyzed,
                            ),
                        )
                    } ?: data

                "library-overview" -> decode(element, LibraryOverviewDto.serializer())
                    ?.let { dto ->
                        data.copy(
                            libraryOverview = LibraryOverviewSummary(
                                totalBooks = dto.totalBooks,
                                totalAuthors = dto.totalAuthors,
                                totalSeries = dto.totalSeries,
                                totalStorageBytes = dto.totalStorageBytes,
                                booksAddedThisYear = dto.booksAddedThisYear,
                            ),
                        )
                    } ?: data

                "year-projection" -> decode(element, YearProjectionDto.serializer())
                    ?.let { dto ->
                        data.copy(
                            yearProjection = YearProjectionSummary(
                                projectedBooks = dto.projectedBooks,
                                projectedPages = dto.projectedPages,
                                projectedHours = dto.projectedHours,
                                booksCompletedYtd = dto.booksCompletedYtd,
                                daysRemaining = dto.daysRemaining,
                                trend = dto.trend,
                            ),
                        )
                    } ?: data

                "highlight-of-the-day" -> decode(element, HighlightOfTheDayDto.serializer())
                    ?.let { dto ->
                        data.copy(
                            highlight = HighlightSummary(
                                text = dto.text,
                                note = dto.note,
                                bookTitle = dto.bookTitle,
                                bookId = dto.bookId,
                                hasCover = dto.hasCover,
                                chapterTitle = dto.chapterTitle,
                            ),
                        )
                    } ?: data

                "neglected-gems" -> decode(element, NeglectedGemsDto.serializer())
                    ?.let { dto ->
                        data.copy(
                            neglectedGems = dto.gems.map {
                                NeglectedGemSummary(
                                    bookId = it.bookId,
                                    title = it.title,
                                    rating = it.rating ?: 0.0,
                                    waitingDays = it.waitingDays,
                                    genre = it.genre,
                                )
                            },
                        )
                    } ?: data

                "long-wait" -> decode(element, LongWaitDto.serializer())
                    ?.let { dto ->
                        data.copy(
                            longWait = LongWaitSummary(
                                bookId = dto.bookId,
                                title = dto.title,
                                coverUrl = if (dto.hasCover == false) {
                                    null
                                } else {
                                    resolveUrl(serverUrl, "api/v1/books/${dto.bookId}/cover")
                                },
                                waitingDays = dto.waitingDays,
                                pageCount = dto.pageCount,
                                genre = dto.genre,
                                fileId = dto.fileId,
                                format = MediaType.fromFormat(dto.fileFormat),
                            ),
                        )
                    } ?: data

                else -> data
            }
        }

        val requested = DASHBOARD_SCROLLERS.associateBy { it.id }
        val shelves = scrollers?.items.orEmpty()
            .filter { !it.failed && it.books.isNotEmpty() }
            .map { item ->
                val type = requested[item.id]?.type ?: item.id
                DashboardShelf(
                    id = item.id,
                    type = type,
                    books = item.books.map { it.toDomain(serverUrl) },
                )
            }

        return data.copy(shelves = shelves)
    }

    private fun <T> decode(element: JsonElement, serializer: KSerializer<T>): T? =
        runCatching { json.decodeFromJsonElement(serializer, element) }.getOrNull()
}

@Singleton
class ConnectivityRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
) : ConnectivityRepository {

    private val manager = context.getSystemService(ConnectivityManager::class.java)

    override fun isOnline(): Boolean =
        manager?.activeNetworkInfo?.isConnected == true

    override fun observeOnline(): Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(isOnline())
            }

            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities,
            ) {
                trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
        }
        trySend(isOnline())
        manager?.registerDefaultNetworkCallback(callback)
        awaitClose { manager?.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}

@Singleton
class ReadingMarksRepositoryImpl @Inject constructor(
    private val apiProvider: ApiProvider,
    private val dispatchers: DispatchersProvider,
) : ReadingMarksRepository {

    override suspend fun bookmarks(bookId: Long): AppResult<List<Bookmark>> =
        withContext(dispatchers.io) {
            safeCall { apiProvider.api().bookmarks(bookId).map { it.toDomain() } }
        }

    override suspend fun createBookmark(
        bookId: Long,
        fileId: Long,
        locator: String,
        title: String,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            apiProvider.api().createBookmark(
                bookId = bookId,
                body = CreateBookmarkRequest(
                    bookFileId = fileId,
                    cfi = locator,
                    title = title,
                ),
            )
            Unit
        }
    }

    override suspend fun updateBookmark(
        bookId: Long,
        bookmarkId: Long,
        title: String,
        note: String?,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            val body = buildJsonObject {
                put("title", JsonPrimitive(title.trim()))
                put(
                    "note",
                    note?.trim()?.takeIf { it.isNotEmpty() }?.let { JsonPrimitive(it) } ?: JsonNull,
                )
            }
            apiProvider.api().updateBookmark(bookId, bookmarkId, body)
            Unit
        }
    }

    override suspend fun deleteBookmark(bookId: Long, bookmarkId: Long): AppResult<Unit> =
        withContext(dispatchers.io) {
            safeCall {
                apiProvider.api().deleteBookmark(bookId, bookmarkId)
                Unit
            }
        }

    override suspend fun createHighlight(
        bookId: Long,
        fileId: Long,
        locator: String,
        text: String,
        chapterTitle: String?,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            apiProvider.api().createAnnotation(
                bookId = bookId,
                body = CreateAnnotationRequest(
                    bookFileId = fileId,
                    cfi = locator,
                    text = text,
                    color = "yellow",
                    style = "highlight",
                    chapterTitle = chapterTitle,
                ),
            )
            Unit
        }
    }
}
