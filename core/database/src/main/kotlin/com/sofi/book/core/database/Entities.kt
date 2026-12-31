package com.sofi.book.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "libraries")
data class LibraryEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val coverAspectRatio: String? = null,
    val icon: String? = null,
    val bookCount: Int? = null,
)

@Entity(
    tableName = "books",
    indices = [Index("libraryId"), Index("lastReadAt")],
)
data class BookEntity(
    @PrimaryKey val id: Long,
    val libraryId: Long? = null,
    val title: String,
    val subtitle: String? = null,
    val authors: String = "",
    val seriesName: String? = null,
    val seriesIndex: Double? = null,
    val description: String? = null,
    val coverUrl: String? = null,
    val fileId: Long? = null,
    val format: String = "UNKNOWN",
    val sizeBytes: Long? = null,
    val progressPercent: Double = 0.0,
    val pageNumber: Int? = null,
    val lastReadAt: String? = null,
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val language: String? = null,
    val isbn10: String? = null,
    val isbn13: String? = null,
    val pageCount: Int? = null,
    val genres: String? = null,
    val tags: String? = null,
    /** Última calificación y estado conocidos del servidor (para abrir sin red). */
    val rating: Double? = null,
    val readStatus: String? = null,
    val detailCachedAt: Long? = null,
)

@Entity(tableName = "book_files", indices = [Index("bookId")])
data class BookFileEntity(
    @PrimaryKey val id: Long,
    val bookId: Long,
    val format: String,
    val role: String? = null,
    val filename: String? = null,
    val sizeBytes: Long? = null,
)

@Entity(tableName = "reading_progress")
data class ReadingProgressEntity(
    @PrimaryKey val fileId: Long,
    val bookId: Long,
    val percentage: Double = 0.0,
    val pageNumber: Int? = null,
    val locatorHref: String? = null,
    val locatorProgression: Double? = null,
    val locatorPosition: Int? = null,
    val locatorTitle: String? = null,
    val updatedAt: Long = 0L,
    val pendingSync: Boolean = true,
)

@Entity(tableName = "reading_sessions")
data class ReadingSessionEntity(
    @PrimaryKey val sessionId: String,
    val fileId: Long,
    val startedAt: String,
    val endedAt: String,
    val durationSeconds: Int,
    val progressDelta: Double? = null,
    val endProgress: Double? = null,
    val synced: Boolean = false,
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val description: String? = null,
    val iconName: String? = null,
    val category: String? = null,
    val earnedAt: String? = null,
    val progressCurrent: Int? = null,
    val progressTarget: Int? = null,
    val secret: Boolean = false,
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val fileId: Long,
    val bookId: Long,
    val format: String,
    val localPath: String,
    val sizeBytes: Long,
    val downloadedAt: Long,
)

@Entity(tableName = "user_stats")
data class UserStatsEntity(
    @PrimaryKey val id: Int = 1,
    val trackedBooks: Int = 0,
    val startedBooks: Int = 0,
    val inProgressBooks: Int = 0,
    val completedBooks: Int = 0,
    val meanProgressPercent: Double = 0.0,
    val readingSeconds: Long = 0L,
)

/**
 * Última respuesta del dashboard serializada, para poder pintar Inicio sin
 * conexión. Se guarda una sola fila (`id = 1`).
 */
@Entity(tableName = "dashboard_cache")
data class DashboardCacheEntity(
    @PrimaryKey val id: Int = 1,
    val payload: String,
    val updatedAt: Long,
)
