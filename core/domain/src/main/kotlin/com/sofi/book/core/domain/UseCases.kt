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
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class LoginUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(serverUrl: String, username: String, password: String): AppResult<User> =
        repository.login(serverUrl, username, password)
}

class LogoutUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke() = repository.logout()
}

class ObserveSessionUseCase @Inject constructor(private val repository: AuthRepository) {
    operator fun invoke(): Flow<Boolean> = repository.observeSession()
}

class ObserveLibraryUseCase @Inject constructor(private val repository: LibraryRepository) {
    operator fun invoke(): Flow<List<Book>> = repository.observeBooks()
}

class ObserveLibrariesUseCase @Inject constructor(private val repository: LibraryRepository) {
    operator fun invoke(): Flow<List<Library>> = repository.observeLibraries()
}

class RefreshLibraryUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(libraryId: Long? = null): AppResult<Unit> =
        repository.refresh(libraryId)
}

class GetBookUseCase @Inject constructor(private val repository: BookRepository) {
    suspend operator fun invoke(bookId: Long): AppResult<BookDetail> = repository.getBook(bookId)
}

class ObserveDownloadsUseCase @Inject constructor(private val repository: DownloadRepository) {
    operator fun invoke(): Flow<List<Book>> = repository.observeDownloads()
}

class DownloadBookUseCase @Inject constructor(private val repository: DownloadRepository) {
    suspend operator fun invoke(bookId: Long, fileId: Long, format: MediaType): AppResult<File> =
        repository.download(bookId, fileId, format)
}

class DeleteDownloadUseCase @Inject constructor(private val repository: DownloadRepository) {
    suspend operator fun invoke(fileId: Long): AppResult<Unit> = repository.delete(fileId)
}

class LocalBookFileUseCase @Inject constructor(private val repository: DownloadRepository) {
    suspend operator fun invoke(fileId: Long): File? = repository.localFile(fileId)
}

class ObserveProgressUseCase @Inject constructor(private val repository: ProgressRepository) {
    operator fun invoke(fileId: Long): Flow<ReadingProgress?> = repository.observeProgress(fileId)
}

class SaveProgressUseCase @Inject constructor(private val repository: ProgressRepository) {
    suspend operator fun invoke(progress: ReadingProgress) = repository.save(progress)
}

class SyncProgressUseCase @Inject constructor(private val repository: ProgressRepository) {
    suspend operator fun invoke(): AppResult<Unit> = repository.syncPending()
}

class ServerProgressUseCase @Inject constructor(private val repository: ProgressRepository) {
    suspend operator fun invoke(bookId: Long): AppResult<List<ReadingProgress>> =
        repository.fetchServerProgress(bookId)
}

class RecordSessionUseCase @Inject constructor(private val repository: SessionRepository) {
    suspend operator fun invoke(session: ReadingSession) = repository.record(session)
}

class SyncSessionsUseCase @Inject constructor(private val repository: SessionRepository) {
    suspend operator fun invoke(): AppResult<Unit> = repository.syncPending()
}

class ObserveAchievementsUseCase @Inject constructor(private val repository: StatsRepository) {
    operator fun invoke(): Flow<List<Achievement>> = repository.observeAchievements()
}

class ObserveStatsUseCase @Inject constructor(private val repository: StatsRepository) {
    operator fun invoke(): Flow<UserStats?> = repository.observeStats()
}

class RefreshStatsUseCase @Inject constructor(private val repository: StatsRepository) {
    suspend operator fun invoke(): AppResult<Unit> = repository.refresh()
}

class ObserveReaderSettingsUseCase @Inject constructor(private val repository: PreferencesRepository) {
    operator fun invoke(): Flow<ReaderSettings> = repository.observeReaderSettings()
}

class UpdateReaderSettingsUseCase @Inject constructor(private val repository: PreferencesRepository) {
    suspend operator fun invoke(settings: ReaderSettings) = repository.updateReaderSettings(settings)
}

class ObserveServerUrlUseCase @Inject constructor(private val repository: PreferencesRepository) {
    operator fun invoke(): Flow<String> = repository.observeServerUrl()
}

class SetServerUrlUseCase @Inject constructor(private val repository: PreferencesRepository) {
    suspend operator fun invoke(url: String) = repository.setServerUrl(url)
}
