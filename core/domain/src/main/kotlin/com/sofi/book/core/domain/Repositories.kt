package com.sofi.book.core.domain

import com.sofi.book.core.common.AppResult
import com.sofi.book.core.model.Achievement
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BookDetail
import com.sofi.book.core.model.Library
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.ReaderSettings
import com.sofi.book.core.model.ReadingProgress
import com.sofi.book.core.model.ReadingSession
import com.sofi.book.core.model.User
import com.sofi.book.core.model.UserStats
import java.io.File
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    fun observeSession(): Flow<Boolean>
    suspend fun login(serverUrl: String, username: String, password: String): AppResult<User>
    suspend fun logout()
    suspend fun refreshSession(): AppResult<Unit>
}

interface LibraryRepository {
    fun observeLibraries(): Flow<List<Library>>
    fun observeBooks(): Flow<List<Book>>
    suspend fun refresh(libraryId: Long? = null): AppResult<Unit>
}

interface BookRepository {
    suspend fun getBook(bookId: Long): AppResult<BookDetail>
}

interface DownloadRepository {
    fun observeDownloads(): Flow<List<Book>>
    suspend fun download(bookId: Long, fileId: Long, format: MediaType): AppResult<File>
    suspend fun localFile(fileId: Long): File?
    suspend fun delete(fileId: Long): AppResult<Unit>
}

interface ProgressRepository {
    fun observeProgress(fileId: Long): Flow<ReadingProgress?>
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

interface PreferencesRepository {
    fun observeReaderSettings(): Flow<ReaderSettings>
    suspend fun updateReaderSettings(settings: ReaderSettings)
    fun observeServerUrl(): Flow<String>
    suspend fun setServerUrl(url: String)
}
