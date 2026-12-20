package com.sofi.book.core.data

import com.sofi.book.core.database.AchievementEntity
import com.sofi.book.core.database.BookEntity
import com.sofi.book.core.database.BookFileEntity
import com.sofi.book.core.database.ReadingProgressEntity
import com.sofi.book.core.database.UserStatsEntity
import com.sofi.book.core.model.Achievement
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BookFile
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.ReadingProgress
import com.sofi.book.core.model.User
import com.sofi.book.core.model.UserStats
import com.sofi.book.core.network.AchievementDto
import com.sofi.book.core.network.BookDto
import com.sofi.book.core.network.BookFileDto
import com.sofi.book.core.network.ProgressDto
import com.sofi.book.core.network.UserDto
import com.sofi.book.core.network.UserStatsSummaryDto

private const val AUTHORS_SEPARATOR = "\u001F"

fun UserDto.toDomain(): User = User(
    id = id,
    username = username,
    displayName = displayName ?: name,
    email = email,
)

fun BookFileDto.toEntity(bookId: Long): BookFileEntity = BookFileEntity(
    id = id,
    bookId = bookId,
    format = MediaType.fromFormat(format ?: filename).name,
    role = role,
    filename = filename,
    sizeBytes = sizeBytes,
)

fun BookFileEntity.toDomain(): BookFile = BookFile(
    id = id,
    bookId = bookId,
    format = runCatching { MediaType.valueOf(format) }.getOrDefault(MediaType.UNKNOWN),
    role = role,
    filename = filename,
    sizeBytes = sizeBytes,
)

fun BookDto.toEntity(libraryId: Long?, serverUrl: String): BookEntity {
    val primary = files.firstOrNull { it.role.equals("primary", ignoreCase = true) }
        ?: files.firstOrNull { MediaType.fromFormat(it.format ?: it.filename).isReadable }
    return BookEntity(
        id = id,
        libraryId = libraryId ?: this.libraryId,
        title = title.ifBlank { "Sin título" },
        subtitle = subtitle,
        authors = authors.joinToString(AUTHORS_SEPARATOR),
        seriesName = seriesName,
        seriesIndex = seriesIndex,
        description = description,
        coverUrl = resolveUrl(serverUrl, coverUrl ?: "api/v1/books/$id/cover"),
        fileId = primary?.id,
        format = MediaType.fromFormat(primary?.format ?: primary?.filename).name,
        sizeBytes = primary?.sizeBytes,
        progressPercent = (readingProgress?.percentage ?: 0.0) / 100.0,
        pageNumber = readingProgress?.pageNumber,
        lastReadAt = lastReadAt,
    )
}

fun BookEntity.toDomain(downloaded: Boolean = false): Book = Book(
    id = id,
    libraryId = libraryId,
    title = title,
    subtitle = subtitle,
    authors = authors.split(AUTHORS_SEPARATOR).filter { it.isNotBlank() },
    seriesName = seriesName,
    seriesIndex = seriesIndex,
    description = description,
    coverUrl = coverUrl,
    fileId = fileId,
    format = runCatching { MediaType.valueOf(format) }.getOrDefault(MediaType.UNKNOWN),
    sizeBytes = sizeBytes,
    progressPercent = progressPercent,
    pageNumber = pageNumber,
    lastReadAt = lastReadAt,
    downloaded = downloaded,
)

fun ReadingProgressEntity.toDomain(): ReadingProgress = ReadingProgress(
    fileId = fileId,
    bookId = bookId,
    percentage = percentage,
    pageNumber = pageNumber,
    locatorHref = locatorHref,
    locatorProgression = locatorProgression,
    locatorPosition = locatorPosition,
    locatorTitle = locatorTitle,
    updatedAt = updatedAt,
    pendingSync = pendingSync,
)

fun ProgressDto.toDomain(bookId: Long): ReadingProgress = ReadingProgress(
    fileId = fileId ?: 0L,
    bookId = bookId,
    percentage = (percentage ?: 0.0) / 100.0,
    pageNumber = pageNumber,
)

fun AchievementDto.toEntity(): AchievementEntity = AchievementEntity(
    id = id,
    name = name,
    description = description,
    iconName = iconName,
    category = category,
    earnedAt = earnedAt,
    progressCurrent = progressCurrent,
    progressTarget = progressTarget,
    secret = secret,
)

fun AchievementEntity.toDomain(): Achievement = Achievement(
    id = id,
    name = name,
    description = description,
    iconName = iconName,
    category = category,
    earnedAt = earnedAt,
    progressCurrent = progressCurrent,
    progressTarget = progressTarget,
    secret = secret,
)

fun UserStatsSummaryDto.toEntity(): UserStatsEntity = UserStatsEntity(
    trackedBooks = trackedBooks,
    startedBooks = startedBooks,
    inProgressBooks = inProgressBooks,
    completedBooks = completedBooks,
    meanProgressPercent = meanProgressPercent,
    readingSeconds = readingSeconds,
)

fun UserStatsEntity.toDomain(): UserStats = UserStats(
    trackedBooks = trackedBooks,
    startedBooks = startedBooks,
    inProgressBooks = inProgressBooks,
    completedBooks = completedBooks,
    meanProgressPercent = meanProgressPercent,
    readingSeconds = readingSeconds,
)

private fun resolveUrl(serverUrl: String, path: String?): String? {
    if (path.isNullOrBlank()) return null
    if (path.startsWith("http://") || path.startsWith("https://")) return path
    return serverUrl.trimEnd('/') + "/" + path.trimStart('/')
}
