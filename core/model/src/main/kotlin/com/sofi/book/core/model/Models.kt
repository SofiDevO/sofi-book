package com.sofi.book.core.model

import java.io.File

/**
 * Familia de formato. Agrupa los formatos que comparten motor de lectura
 * y preferencias, y deja sitio para el futuro audiolibro.
 */
enum class FormatGroup { TEXT, PDF, COMIC, AUDIOBOOK, UNKNOWN }

/**
 * Formatos que sofi-book sabe abrir.
 *
 * El formato se deduce del campo `format` que devuelve BookOrbit o, si no
 * viene, de la extensión del archivo.
 */
enum class MediaType(val extension: String, val group: FormatGroup) {
    EPUB("epub", FormatGroup.TEXT),
    KEPUB("kepub", FormatGroup.TEXT),
    PDF("pdf", FormatGroup.PDF),
    CBZ("cbz", FormatGroup.COMIC),
    CBR("cbr", FormatGroup.COMIC),
    CB7("cb7", FormatGroup.COMIC),
    UNKNOWN("", FormatGroup.UNKNOWN);

    val isReadable: Boolean get() = this != UNKNOWN

    companion object {
        fun fromFormat(raw: String?): MediaType =
            when (raw?.lowercase()?.trim()?.removePrefix(".")) {
                "epub" -> EPUB
                "kepub" -> KEPUB
                "pdf" -> PDF
                "cbz" -> CBZ
                "cbr" -> CBR
                "cb7" -> CB7
                else -> UNKNOWN
            }

        fun fromFileName(fileName: String?): MediaType =
            fromFormat(fileName?.substringAfterLast('.', missingDelimiterValue = ""))
    }
}

data class Library(
    val id: Long,
    val name: String,
    val coverAspectRatio: String? = null,
)

data class User(
    val id: Long?,
    val username: String?,
    val displayName: String? = null,
    val email: String? = null,
)

/**
 * Libro tal y como lo consume la UI. `fileId` y `format` apuntan al archivo
 * primario; los archivos alternativos viven en [BookDetail.files].
 */
data class Book(
    val id: Long,
    val libraryId: Long? = null,
    val title: String,
    val subtitle: String? = null,
    val authors: List<String> = emptyList(),
    val seriesName: String? = null,
    val seriesIndex: Double? = null,
    val description: String? = null,
    val coverUrl: String? = null,
    val fileId: Long? = null,
    val format: MediaType = MediaType.UNKNOWN,
    val sizeBytes: Long? = null,
    val progressPercent: Double = 0.0,
    val pageNumber: Int? = null,
    val lastReadAt: String? = null,
    val downloaded: Boolean = false,
) {
    val readable: Boolean get() = fileId != null && format.isReadable
    val authorLine: String get() = authors.joinToString(", ")
}

data class BookFile(
    val id: Long,
    val bookId: Long,
    val format: MediaType,
    val role: String? = null,
    val filename: String? = null,
    val sizeBytes: Long? = null,
) {
    val isPrimary: Boolean get() = role.equals("primary", ignoreCase = true)
}

data class BookDetail(
    val book: Book,
    val files: List<BookFile> = emptyList(),
) {
    val primaryFile: BookFile? =
        files.firstOrNull { it.isPrimary } ?: files.firstOrNull { it.format.isReadable }
}

/**
 * Posición de lectura local. Se guarda completa en Room para reanudar con
 * precisión en el mismo dispositivo; a BookOrbit solo se le envía el
 * porcentaje y el número de página.
 */
data class ReadingProgress(
    val fileId: Long,
    val bookId: Long,
    val percentage: Double = 0.0,
    val pageNumber: Int? = null,
    val locatorHref: String? = null,
    val locatorProgression: Double? = null,
    val locatorPosition: Int? = null,
    val locatorTitle: String? = null,
    val updatedAt: Long = 0L,
    val pendingSync: Boolean = false,
) {
    fun toLocator(): ReaderLocator = ReaderLocator(
        progression = locatorProgression ?: percentage,
        position = locatorPosition,
        href = locatorHref,
        title = locatorTitle,
        pageIndex = pageNumber?.let { (it - 1).coerceAtLeast(0) },
    )
}

data class ReaderLocator(
    val progression: Double = 0.0,
    val position: Int? = null,
    val href: String? = null,
    val title: String? = null,
    val pageIndex: Int? = null,
)

enum class ReaderTheme { LIGHT, DARK, SEPIA }

data class ReaderSettings(
    val theme: ReaderTheme = ReaderTheme.LIGHT,
    val fontSize: Float = 18f,
    val lineHeight: Float = 1.5f,
    val margins: Float = 1.0f,
    val fontFamily: String? = null,
)

data class TocEntry(
    val title: String,
    val href: String? = null,
    val level: Int = 0,
)

data class ReaderMetadata(
    val title: String?,
    val authors: List<String> = emptyList(),
    val pageCount: Int? = null,
)

data class ReadingSession(
    val sessionId: String,
    val fileId: Long,
    val startedAt: String,
    val endedAt: String,
    val durationSeconds: Int,
    val progressDelta: Double? = null,
    val endProgress: Double? = null,
)

data class Achievement(
    val id: Long,
    val name: String,
    val description: String? = null,
    val iconName: String? = null,
    val category: String? = null,
    val earnedAt: String? = null,
    val progressCurrent: Int? = null,
    val progressTarget: Int? = null,
    val secret: Boolean = false,
) {
    val earned: Boolean get() = earnedAt != null
}

data class UserStats(
    val trackedBooks: Int = 0,
    val startedBooks: Int = 0,
    val inProgressBooks: Int = 0,
    val completedBooks: Int = 0,
    val meanProgressPercent: Double = 0.0,
    val readingSeconds: Long = 0L,
)

/** Archivo local listo para abrir con un motor de lectura. */
data class BookSource(
    val file: File,
    val format: MediaType,
)
