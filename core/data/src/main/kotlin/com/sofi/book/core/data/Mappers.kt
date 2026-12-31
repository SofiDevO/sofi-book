package com.sofi.book.core.data

import com.sofi.book.core.database.AchievementEntity
import com.sofi.book.core.database.BookEntity
import com.sofi.book.core.database.BookFileEntity
import com.sofi.book.core.database.ReadingProgressEntity
import com.sofi.book.core.database.UserStatsEntity
import com.sofi.book.core.common.AppMessages
import com.sofi.book.core.model.Achievement
import com.sofi.book.core.model.AuthorSummary
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BookCollection
import com.sofi.book.core.model.BookFile
import com.sofi.book.core.model.Bookmark
import com.sofi.book.core.model.BrowseCounts
import com.sofi.book.core.model.GenreSummary
import com.sofi.book.core.model.Library
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.ReadStatus
import com.sofi.book.core.model.ReadingProgress
import com.sofi.book.core.model.SeriesSummary
import com.sofi.book.core.model.SmartScopeSummary
import com.sofi.book.core.model.User
import com.sofi.book.core.model.UserStats
import com.sofi.book.core.network.AchievementItemDto
import com.sofi.book.core.network.AuthorSummaryDto
import com.sofi.book.core.network.BookCardDto
import com.sofi.book.core.network.BookDto
import com.sofi.book.core.network.BookFileDto
import com.sofi.book.core.network.BookmarkDto
import com.sofi.book.core.network.BrowseCountsDto
import com.sofi.book.core.network.CollectionDto
import com.sofi.book.core.network.CurrentlyReadingBookDto
import com.sofi.book.core.network.LibraryDto
import com.sofi.book.core.network.ProgressDto
import com.sofi.book.core.network.SeriesSummaryDto
import com.sofi.book.core.network.SmartScopeDto
import com.sofi.book.core.network.TaxonomySummaryDto
import com.sofi.book.core.network.UserDto
import com.sofi.book.core.network.UserStatsSummaryDto
import java.time.Instant

private const val AUTHORS_SEPARATOR = "\u001F"
private const val LIST_SEPARATOR = "\u001F"

private fun List<String>.joinToEntity(): String =
    map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(LIST_SEPARATOR)

private fun String?.splitFromEntity(): List<String> =
    this?.split(LIST_SEPARATOR)?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

fun UserDto.toDomain(): User = User(
    id = id,
    username = username,
    displayName = displayName ?: name,
    email = email,
)

fun LibraryDto.toDomain(): Library = Library(
    id = id,
    name = name,
    coverAspectRatio = coverAspectRatio,
    icon = icon,
    bookCount = bookCount ?: workCount,
)

fun AuthorSummaryDto.toDomain(serverUrl: String): AuthorSummary = AuthorSummary(
    id = id,
    name = name,
    sortName = sortName,
    imageUrl = resolveUrl(serverUrl, imageUrl),
    bookCount = bookCount,
    lastAddedAt = lastAddedAt,
)

fun SeriesSummaryDto.toDomain(serverUrl: String): SeriesSummary = SeriesSummary(
    id = id,
    name = name,
    bookCount = bookCount,
    readCount = readCount,
    readingCount = readingCount,
    authors = authors,
    coverUrls = coverBookIds.mapNotNull { resolveUrl(serverUrl, "api/v1/books/$it/cover") },
    lastAddedAt = lastAddedAt,
    libraryNames = libraryNames,
    kind = kind,
)

fun TaxonomySummaryDto.toDomain(serverUrl: String): GenreSummary = GenreSummary(
    id = id,
    name = name,
    bookCount = bookCount,
    readCount = readCount,
    readingCount = readingCount,
    libraryCount = libraryCount,
    lastAddedAt = lastAddedAt,
    coverUrls = coverBookIds.mapNotNull { resolveUrl(serverUrl, "api/v1/books/$it/cover") },
)

fun BrowseCountsDto.toDomain(): BrowseCounts = BrowseCounts(
    authors = authors,
    series = series,
    bookSeries = bookSeries,
    magazines = magazines,
    annotations = annotations,
    genres = genres,
)

/** BookOrbit mezcla fracciones (0–1) y porcentajes (0–100) según el endpoint. */
private fun Double?.normalizedProgress(): Double {
    val value = this ?: return 0.0
    val fraction = if (value > 1.0) value / 100.0 else value
    return fraction.coerceIn(0.0, 1.0)
}

fun BookCardDto.toDomain(serverUrl: String): Book {
    val primary = files.firstOrNull { it.role.equals("primary", ignoreCase = true) }
        ?: files.firstOrNull { MediaType.fromFormat(it.format ?: it.filename).isReadable }
    return Book(
        id = id,
        libraryId = libraryId,
        title = title?.ifBlank { null } ?: AppMessages.text("Sin título", "Untitled"),
        subtitle = subtitle,
        authors = authors,
        seriesName = seriesName,
        seriesIndex = seriesIndex,
        coverUrl = if (hasCover == false) {
            null
        } else {
            resolveUrl(serverUrl, "api/v1/books/$id/cover")
        },
        fileId = primary?.id,
        format = MediaType.fromFormat(primary?.format ?: primary?.filename),
        sizeBytes = primary?.sizeBytes,
        progressPercent = readingProgress.normalizedProgress(),
        addedAt = addedAt,
        publisher = publisher,
        publishedYear = publishedYear,
        language = language,
        pageCount = pageCount,
        genres = genres,
    )
}

fun CurrentlyReadingBookDto.toDomain(serverUrl: String): Book = Book(
    id = bookId,
    title = title?.ifBlank { null } ?: "Sin título",
    authors = authors,
    coverUrl = if (hasCover) resolveUrl(serverUrl, "api/v1/books/$bookId/cover") else null,
    fileId = fileId,
    format = MediaType.fromFormat(fileFormat),
    progressPercent = progress.normalizedProgress(),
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
        title = title.ifBlank { AppMessages.text("Sin título", "Untitled") },
        subtitle = subtitle,
        authors = authors.joinToString(AUTHORS_SEPARATOR),
        seriesName = seriesName,
        seriesIndex = seriesIndex,
        description = description,
        coverUrl = resolveUrl(serverUrl, coverUrl ?: "api/v1/books/$id/cover"),
        fileId = primary?.id,
        format = MediaType.fromFormat(primary?.format ?: primary?.filename).name,
        sizeBytes = primary?.sizeBytes,
        // `GET /books/{id}` no trae readingProgress en v3.13; cuando viene,
        // puede ser fracción (0..1) o porcentaje (0..100) según el endpoint.
        progressPercent = readingProgress?.percentage.normalizedProgress(),
        pageNumber = readingProgress?.pageNumber ?: readingProgress?.text?.page,
        lastReadAt = lastReadAt,
        publisher = publisher,
        publishedYear = publishedYear,
        language = language,
        isbn10 = isbn10,
        isbn13 = isbn13,
        pageCount = pageCount,
        genres = genres.joinToEntity(),
        tags = tags.joinToEntity(),
        rating = rating,
        readStatus = readStatus?.key,
        detailCachedAt = System.currentTimeMillis(),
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
    publisher = publisher,
    publishedYear = publishedYear,
    language = language,
    isbn10 = isbn10,
    isbn13 = isbn13,
    pageCount = pageCount,
    genres = genres.splitFromEntity(),
    tags = tags.splitFromEntity(),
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

private fun String?.asEpochMillis(): Long = this?.let {
    runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
} ?: 0L

fun ProgressDto.toDomain(bookId: Long): ReadingProgress = ReadingProgress(
    fileId = fileId ?: 0L,
    bookId = bookId,
    percentage = percentage.normalizedProgress(),
    pageNumber = pageNumber ?: text?.page,
    updatedAt = updatedAt.asEpochMillis(),
)

fun ReadingProgress.toEntity(): ReadingProgressEntity = ReadingProgressEntity(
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

/**
 * El catálogo de v3.13 usa `key` como identificador estable; la caché local
 * guarda un Long derivado de esa clave (o el `id` numérico de versiones
 * anteriores) para no romper la primary key de Room.
 */
fun AchievementItemDto.toEntity(): AchievementEntity = AchievementEntity(
    id = key?.let { "achievement:$it".hashCode().toLong() } ?: id ?: name.hashCode().toLong(),
    name = name.ifBlank { key ?: AppMessages.text("Logro", "Achievement") },
    description = description,
    iconName = iconName,
    category = category,
    earnedAt = awardedAt ?: earnedAt ?: if (earned) "earned" else null,
    progressCurrent = currentProgress ?: progressCurrent,
    progressTarget = threshold ?: progressTarget,
    secret = hidden || secret,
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

internal fun resolveUrl(serverUrl: String, path: String?): String? {
    if (path.isNullOrBlank()) return null
    if (path.startsWith("http://") || path.startsWith("https://")) return path
    return serverUrl.trimEnd('/') + "/" + path.trimStart('/')
}


fun BookmarkDto.toDomain(): Bookmark = Bookmark(
    id = id,
    bookId = bookId,
    cfi = cfi,
    title = title,
    note = note,
    bookFileId = bookFileId,
    pageIndex = pageIndex,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun CollectionDto.toDomain(): BookCollection = BookCollection(
    id = id,
    name = name,
    icon = icon,
    description = description,
    bookCount = bookCount,
    memberCount = memberCount,
    isPublic = isPublic,
)

fun SmartScopeDto.toDomain(): SmartScopeSummary = SmartScopeSummary(
    id = id,
    name = name,
    icon = icon,
    bookCount = bookCount ?: workCount ?: 0,
    isPublic = isPublic,
)
