package com.sofi.book.core.data

import android.content.Context
import com.sofi.book.core.common.AppError
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.common.DispatchersProvider
import com.sofi.book.core.database.AchievementDao
import com.sofi.book.core.database.BookDao
import com.sofi.book.core.database.BookFileDao
import com.sofi.book.core.database.DownloadDao
import com.sofi.book.core.database.DownloadEntity
import com.sofi.book.core.database.LibraryDao
import com.sofi.book.core.database.ProgressDao
import com.sofi.book.core.database.ReadingProgressEntity
import com.sofi.book.core.database.ReadingSessionEntity
import com.sofi.book.core.database.SessionDao
import com.sofi.book.core.database.UserStatsDao
import com.sofi.book.core.domain.AuthRepository
import com.sofi.book.core.domain.BookRepository
import com.sofi.book.core.domain.DownloadRepository
import com.sofi.book.core.domain.LibraryRepository
import com.sofi.book.core.domain.ProgressRepository
import com.sofi.book.core.domain.SessionRepository
import com.sofi.book.core.domain.StatsRepository
import com.sofi.book.core.model.Achievement
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BookDetail
import com.sofi.book.core.model.Library
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.ReadingProgress
import com.sofi.book.core.model.ReadingSession
import com.sofi.book.core.model.User
import com.sofi.book.core.model.UserStats
import com.sofi.book.core.network.ApiProvider
import com.sofi.book.core.network.BooksQueryRequest
import com.sofi.book.core.network.LoginRequest
import com.sofi.book.core.network.PaginationDto
import com.sofi.book.core.network.ReadingSessionRequest
import com.sofi.book.core.network.SaveProgressRequest
import com.sofi.book.core.network.SessionStore
import com.sofi.book.core.network.toAppError
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private suspend fun <T> safeCall(block: suspend () -> T): AppResult<T> = try {
    AppResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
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
            sessionStore.saveServerUrl(serverUrl)
            val response = apiProvider.api().login(LoginRequest(username, password))
            val token = response.accessToken
                ?: throw IllegalStateException("El servidor no devolvió un token")
            sessionStore.saveSession(token, response.refreshToken)
            response.user?.toDomain() ?: User(id = null, username = username)
        }
    }

    override suspend fun logout() = withContext(dispatchers.io) {
        sessionStore.clear()
    }

    override suspend fun refreshSession(): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            val response = apiProvider.api().refresh()
            response.accessToken?.let { sessionStore.saveSession(it, response.refreshToken) }
            Unit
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
            libraries.map { Library(it.id, it.name, it.coverAspectRatio) }
        }

    override fun observeBooks(): Flow<List<Book>> =
        combine(bookDao.observeAll(), downloadDao.observeAll()) { books, downloads ->
            val downloadedIds = downloads.map { it.bookId }.toSet()
            books.map { it.toDomain(downloaded = it.id in downloadedIds) }
        }

    override suspend fun refresh(libraryId: Long?): AppResult<Unit> = withContext(dispatchers.io) {
        safeCall {
            val api = apiProvider.api()
            val serverUrl = sessionStore.serverUrl()
            val libraries = api.libraries()
            libraryDao.upsertAll(
                libraries.map {
                    com.sofi.book.core.database.LibraryEntity(it.id, it.name, it.coverAspectRatio)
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
    private val dispatchers: DispatchersProvider,
) : BookRepository {

    override suspend fun getBook(bookId: Long): AppResult<BookDetail> =
        withContext(dispatchers.io) {
            safeCall {
                val dto = apiProvider.api().book(bookId)
                val entity = dto.toEntity(libraryId = null, serverUrl = sessionStore.serverUrl())
                bookDao.upsertAll(listOf(entity))
                val files = dto.files.map { it.toEntity(dto.id) }
                bookFileDao.upsertAll(files)
                val downloaded = downloadDao.getByBook(bookId).isNotEmpty()
                BookDetail(
                    book = entity.toDomain(downloaded = downloaded),
                    files = files.map { it.toDomain() },
                )
            }
        }
}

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
        downloadDao.observeAll().map { rows ->
            rows.mapNotNull { row -> bookDao.getById(row.bookId)?.toDomain(downloaded = true) }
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

    override suspend fun save(progress: ReadingProgress) = withContext(dispatchers.io) {
        val now = System.currentTimeMillis()
        progressDao.upsert(
            ReadingProgressEntity(
                fileId = progress.fileId,
                bookId = progress.bookId,
                percentage = progress.percentage,
                pageNumber = progress.pageNumber,
                locatorHref = progress.locatorHref,
                locatorProgression = progress.locatorProgression,
                locatorPosition = progress.locatorPosition,
                locatorTitle = progress.locatorTitle,
                updatedAt = now,
                pendingSync = true,
            )
        )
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
                apiProvider.api().bookProgress(bookId).map { it.toDomain(bookId) }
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
            achievementDao.replaceAll(api.achievements().map { it.toEntity() })
            userStatsDao.upsert(api.statsSummary().toEntity())
        }
    }
}

internal fun AppError.asFailure(): AppResult.Failure = AppResult.Failure(this)
