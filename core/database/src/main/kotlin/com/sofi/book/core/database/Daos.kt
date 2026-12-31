package com.sofi.book.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Query("SELECT * FROM libraries ORDER BY name")
    fun observeAll(): Flow<List<LibraryEntity>>

    @Upsert
    suspend fun upsertAll(libraries: List<LibraryEntity>)

    @Query("DELETE FROM libraries")
    suspend fun clear()
}

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY COALESCE(lastReadAt, '') DESC, title")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId")
    fun observeById(bookId: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :bookId")
    suspend fun getById(bookId: Long): BookEntity?

    @Upsert
    suspend fun upsertAll(books: List<BookEntity>)

    @Query(
        """
        UPDATE books SET progressPercent = :percentage, pageNumber = :pageNumber
        WHERE id = :bookId
        """
    )
    suspend fun updateProgress(bookId: Long, percentage: Double, pageNumber: Int?)

    @Query("UPDATE books SET lastReadAt = :lastReadAt WHERE id = :bookId")
    suspend fun markRead(bookId: Long, lastReadAt: String)

    @Query("UPDATE books SET rating = :rating WHERE id = :bookId")
    suspend fun updateRating(bookId: Long, rating: Double?)

    @Query("UPDATE books SET readStatus = :readStatus WHERE id = :bookId")
    suspend fun updateReadStatus(bookId: Long, readStatus: String?)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteById(bookId: Long)

    @Query("DELETE FROM books WHERE libraryId = :libraryId")
    suspend fun deleteByLibrary(libraryId: Long)
}

@Dao
interface BookFileDao {
    @Query("SELECT * FROM book_files WHERE bookId = :bookId")
    suspend fun getByBook(bookId: Long): List<BookFileEntity>

    @Query("SELECT * FROM book_files WHERE id = :fileId")
    suspend fun getById(fileId: Long): BookFileEntity?

    @Upsert
    suspend fun upsertAll(files: List<BookFileEntity>)

    @Query("DELETE FROM book_files WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM reading_progress WHERE fileId = :fileId")
    fun observe(fileId: Long): Flow<ReadingProgressEntity?>

    @Query("SELECT * FROM reading_progress WHERE fileId = :fileId")
    suspend fun get(fileId: Long): ReadingProgressEntity?

    @Query("SELECT * FROM reading_progress WHERE bookId = :bookId ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latestForBook(bookId: Long): ReadingProgressEntity?

    @Query("SELECT * FROM reading_progress WHERE pendingSync = 1")
    suspend fun pending(): List<ReadingProgressEntity>

    @Upsert
    suspend fun upsert(progress: ReadingProgressEntity)

    @Query("UPDATE reading_progress SET pendingSync = 0 WHERE fileId = :fileId AND updatedAt = :updatedAt")
    suspend fun markSynced(fileId: Long, updatedAt: Long)

    @Query("DELETE FROM reading_progress WHERE fileId = :fileId")
    suspend fun delete(fileId: Long)
}

@Dao
interface SessionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(session: ReadingSessionEntity)

    @Query("SELECT * FROM reading_sessions WHERE synced = 0 ORDER BY startedAt")
    suspend fun pending(): List<ReadingSessionEntity>

    @Query("UPDATE reading_sessions SET synced = 1 WHERE sessionId = :sessionId")
    suspend fun markSynced(sessionId: String)
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements ORDER BY (earnedAt IS NULL), name")
    fun observeAll(): Flow<List<AchievementEntity>>

    @Transaction
    suspend fun replaceAll(achievements: List<AchievementEntity>) {
        clear()
        insertAll(achievements)
    }

    @Query("DELETE FROM achievements")
    suspend fun clear()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(achievements: List<AchievementEntity>)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE fileId = :fileId")
    suspend fun get(fileId: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE bookId = :bookId")
    suspend fun getByBook(bookId: Long): List<DownloadEntity>

    @Upsert
    suspend fun upsert(download: DownloadEntity)

    @Query("DELETE FROM downloads WHERE fileId = :fileId")
    suspend fun delete(fileId: Long)

    @Query("DELETE FROM downloads WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)
}

@Dao
interface UserStatsDao {
    @Query("SELECT * FROM user_stats WHERE id = 1")
    fun observe(): Flow<UserStatsEntity?>

    @Upsert
    suspend fun upsert(stats: UserStatsEntity)
}

@Dao
interface DashboardCacheDao {
    @Query("SELECT * FROM dashboard_cache WHERE id = 1")
    fun observe(): Flow<DashboardCacheEntity?>

    @Query("SELECT * FROM dashboard_cache WHERE id = 1")
    suspend fun get(): DashboardCacheEntity?

    @Upsert
    suspend fun upsert(cache: DashboardCacheEntity)
}
