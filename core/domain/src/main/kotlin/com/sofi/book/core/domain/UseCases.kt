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
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class LoginUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(serverUrl: String, username: String, password: String): AppResult<User> =
        repository.login(serverUrl, username, password)
}

class LogoutUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke() = repository.logout()
}

class GetCurrentUserUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(): AppResult<User> = repository.currentUser()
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

class SetBookRatingUseCase @Inject constructor(private val repository: BookRepository) {
    suspend operator fun invoke(bookId: Long, rating: Double?): AppResult<Unit> =
        repository.setRating(bookId, rating)
}

class SetBookStatusUseCase @Inject constructor(private val repository: BookRepository) {
    suspend operator fun invoke(bookId: Long, status: ReadStatus): AppResult<Unit> =
        repository.setStatus(bookId, status)
}

class ScanLibraryUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(libraryId: Long): AppResult<Unit> = repository.scan(libraryId)
}

class SetReadingGoalUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(goalBooks: Int?): AppResult<Unit> =
        repository.setReadingGoal(goalBooks)
}

class GetSimilarBooksUseCase @Inject constructor(private val repository: BookRepository) {
    suspend operator fun invoke(book: Book): AppResult<List<Book>> =
        repository.similarBooks(book)
}

class UpdateBookMetadataUseCase @Inject constructor(private val repository: BookRepository) {
    suspend operator fun invoke(bookId: Long, update: BookMetadataUpdate): AppResult<Unit> =
        repository.updateMetadata(bookId, update)
}

class DeleteBookFromServerUseCase @Inject constructor(private val repository: BookRepository) {
    suspend operator fun invoke(bookId: Long): AppResult<Unit> =
        repository.deleteFromServer(bookId)
}

class SendBookByEmailUseCase @Inject constructor(private val repository: BookRepository) {
    suspend operator fun invoke(bookId: Long): AppResult<Unit> =
        repository.sendByEmail(bookId)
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

class LoadDashboardUseCase @Inject constructor(private val repository: DashboardRepository) {
    suspend operator fun invoke(): AppResult<DashboardData> = repository.load()
}

class ObserveDashboardCacheUseCase @Inject constructor(private val repository: DashboardRepository) {
    operator fun invoke(): Flow<DashboardData?> = repository.observeCached()
}

class ObserveConnectivityUseCase @Inject constructor(private val repository: ConnectivityRepository) {
    operator fun invoke(): Flow<Boolean> = repository.observeOnline()
}

class LoadBrowseCountsUseCase @Inject constructor(private val repository: ExploreRepository) {
    suspend operator fun invoke(): AppResult<BrowseCounts> = repository.counts()
}

class LoadAuthorsUseCase @Inject constructor(private val repository: ExploreRepository) {
    suspend operator fun invoke(query: BrowseQuery): AppResult<Paged<AuthorSummary>> =
        repository.authors(query)
}

class LoadSeriesUseCase @Inject constructor(private val repository: ExploreRepository) {
    suspend operator fun invoke(query: BrowseQuery): AppResult<Paged<SeriesSummary>> =
        repository.series(query)
}

class LoadGenresUseCase @Inject constructor(private val repository: ExploreRepository) {
    suspend operator fun invoke(query: BrowseQuery): AppResult<Paged<GenreSummary>> =
        repository.genres(query)
}

class LoadExploreBooksUseCase @Inject constructor(private val repository: ExploreRepository) {
    suspend operator fun invoke(kind: ExploreKind, id: Long): AppResult<Paged<Book>> =
        repository.books(kind, id)
}

class LoadCollectionsUseCase @Inject constructor(private val repository: ExploreRepository) {
    suspend operator fun invoke(bookId: Long? = null): AppResult<List<BookCollection>> =
        repository.collections(bookId)
}

class CreateCollectionUseCase @Inject constructor(private val repository: ExploreRepository) {
    suspend operator fun invoke(name: String, description: String? = null): AppResult<BookCollection> =
        repository.createCollection(name, description)
}

class AddBookToCollectionUseCase @Inject constructor(private val repository: ExploreRepository) {
    suspend operator fun invoke(collectionId: Long, bookId: Long): AppResult<Unit> =
        repository.addBookToCollection(collectionId, bookId)
}

class LoadSmartScopesUseCase @Inject constructor(private val repository: ExploreRepository) {
    suspend operator fun invoke(): AppResult<List<SmartScopeSummary>> = repository.smartScopes()
}

class LoadBookmarksUseCase @Inject constructor(private val repository: ReadingMarksRepository) {
    suspend operator fun invoke(bookId: Long): AppResult<List<Bookmark>> = repository.bookmarks(bookId)
}

class UpdateBookmarkUseCase @Inject constructor(private val repository: ReadingMarksRepository) {
    suspend operator fun invoke(
        bookId: Long,
        bookmarkId: Long,
        title: String,
        note: String?,
    ): AppResult<Unit> = repository.updateBookmark(bookId, bookmarkId, title, note)
}

class DeleteBookmarkUseCase @Inject constructor(private val repository: ReadingMarksRepository) {
    suspend operator fun invoke(bookId: Long, bookmarkId: Long): AppResult<Unit> =
        repository.deleteBookmark(bookId, bookmarkId)
}

class CreateBookmarkUseCase @Inject constructor(private val repository: ReadingMarksRepository) {
    suspend operator fun invoke(
        bookId: Long,
        fileId: Long,
        locator: String,
        title: String,
    ): AppResult<Unit> = repository.createBookmark(bookId, fileId, locator, title)
}

class CreateHighlightUseCase @Inject constructor(private val repository: ReadingMarksRepository) {
    suspend operator fun invoke(
        bookId: Long,
        fileId: Long,
        locator: String,
        text: String,
        chapterTitle: String?,
    ): AppResult<Unit> = repository.createHighlight(bookId, fileId, locator, text, chapterTitle)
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

class ObserveThemeModeUseCase @Inject constructor(private val repository: PreferencesRepository) {
    operator fun invoke(): Flow<ThemeMode> = repository.observeThemeMode()
}

class SetThemeModeUseCase @Inject constructor(private val repository: PreferencesRepository) {
    suspend operator fun invoke(mode: ThemeMode) = repository.setThemeMode(mode)
}

class ObserveAppearanceUseCase @Inject constructor(private val repository: PreferencesRepository) {
    operator fun invoke(): Flow<AppAppearance> = repository.observeAppearance()
}

class SetAppearanceUseCase @Inject constructor(private val repository: PreferencesRepository) {
    suspend operator fun invoke(appearance: AppAppearance) = repository.setAppearance(appearance)
}
