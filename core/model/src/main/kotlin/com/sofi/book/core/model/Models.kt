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
    val icon: String? = null,
    val bookCount: Int? = null,
)

/** Totales de la barra lateral de Explorar (mismos campos que `/api/v1/browse-counts`). */
data class BrowseCounts(
    val authors: Int = 0,
    val series: Int = 0,
    val bookSeries: Int? = null,
    val magazines: Int? = null,
    val annotations: Int = 0,
    val genres: Int? = null,
) {
    val bookSeriesCount: Int get() = bookSeries ?: (series - (magazines ?: 0)).coerceAtLeast(0)
    val magazineCount: Int get() = magazines ?: 0
    val genreCount: Int get() = genres ?: 0
}

data class AuthorSummary(
    val id: Long,
    val name: String,
    val sortName: String? = null,
    val imageUrl: String? = null,
    val coverUrl: String? = null,
    val bookCount: Int = 0,
    val lastAddedAt: String? = null,
)

data class SeriesSummary(
    val id: Long,
    val name: String,
    val bookCount: Int = 0,
    val readCount: Int = 0,
    val readingCount: Int = 0,
    val authors: List<String> = emptyList(),
    val coverUrls: List<String> = emptyList(),
    val lastAddedAt: String? = null,
    val libraryNames: List<String> = emptyList(),
    val kind: String? = null,
) {
    val isPeriodical: Boolean get() = kind.equals("periodical", ignoreCase = true)
}

data class GenreSummary(
    val id: Long,
    val name: String,
    val bookCount: Int = 0,
    val readCount: Int = 0,
    val readingCount: Int = 0,
    val libraryCount: Int = 0,
    val lastAddedAt: String? = null,
    val coverUrls: List<String> = emptyList(),
)

data class JumpBucket(
    val key: String,
    val label: String,
    val index: Int = 0,
)

data class Paged<T>(
    val items: List<T>,
    val total: Int = items.size,
    val page: Int = 0,
    val size: Int = items.size,
)

/** Consulta común para las pantallas de Explorar (autores, series, magazines y géneros). */
data class BrowseQuery(
    val q: String = "",
    val page: Int = 0,
    val size: Int = 50,
    val sort: String = "name",
    val order: String = "asc",
    val libraryId: Long? = null,
    val kind: String? = null,
    val addedWithinDays: Int? = null,
    val minBookCount: Int? = null,
)

/** Tipo de entrada de Explorar y clave usada por la navegación. */
enum class ExploreKind(val routeKey: String) {
    AUTHOR("author"),
    SERIES("series"),
    MAGAZINE("magazine"),
    GENRE("genre"),
    COLLECTION("collection"),
    SMART_SCOPE("smart_scope");

    companion object {
        fun fromKey(key: String?): ExploreKind =
            entries.firstOrNull { it.routeKey == key } ?: AUTHOR
    }
}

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
    val addedAt: String? = null,
    val downloaded: Boolean = false,
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val language: String? = null,
    val isbn10: String? = null,
    val isbn13: String? = null,
    val pageCount: Int? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
) {
    val readable: Boolean get() = fileId != null && format.isReadable
    val authorLine: String get() = authors.joinToString(", ")
    val isbn: String? get() = isbn13?.takeIf { it.isNotBlank() } ?: isbn10?.takeIf { it.isNotBlank() }
}

/** Datos editables de la ficha de un libro (`PATCH /books/{id}/metadata`). */
data class BookMetadataUpdate(
    val title: String,
    val subtitle: String? = null,
    val authors: List<String> = emptyList(),
    val description: String? = null,
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val language: String? = null,
    val seriesName: String? = null,
    val seriesIndex: String? = null,
    val isbn: String? = null,
    val pageCount: Int? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
)

/** Marcador de posición guardado en BookOrbit. */
data class Bookmark(
    val id: Long,
    val bookId: Long = 0L,
    val cfi: String? = null,
    val title: String = "",
    val note: String? = null,
    val bookFileId: Long? = null,
    val pageIndex: Int? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

/** Colección manual de libros del usuario en BookOrbit. */
data class BookCollection(
    val id: Long,
    val name: String,
    val icon: String? = null,
    val description: String? = null,
    val bookCount: Int = 0,
    val memberCount: Int? = null,
    val isPublic: Boolean = false,
)

/** Alcance inteligente (filtro guardado) de BookOrbit. */
data class SmartScopeSummary(
    val id: Long,
    val name: String,
    val icon: String? = null,
    val bookCount: Int = 0,
    val isPublic: Boolean = false,
)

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
    /** Calificación personal (0,5–5) y estado de lectura del servidor. */
    val rating: Double? = null,
    val readStatus: ReadStatus? = null,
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

/**
 * Temas del lector. Los colores van en ARGB para que `core:model` siga
 * siendo JVM puro; `core:designsystem` los convierte a Color y `reader:epub`
 * a las preferencias de Readium.
 */
enum class ReaderTheme(
    val dark: Boolean,
    val background: Int,
    val foreground: Int,
    val accent: Int,
) {
    LIGHT(false, 0xFFF7F6FB.toInt(), 0xFF1A1B29.toInt(), 0xFF4F58D6.toInt()),
    DARK(true, 0xFF090C17.toInt(), 0xFFE9ECF8.toInt(), 0xFF8E97FF.toInt()),
    SEPIA(false, 0xFFF4ECD8.toInt(), 0xFF4A3728.toInt(), 0xFF8B5E34.toInt()),
    OBSIDIAN(true, 0xFF0E0E10.toInt(), 0xFFD6D6D6.toInt(), 0xFFA78BFA.toInt()),
    CATPPUCCIN(true, 0xFF1E1E2E.toInt(), 0xFFCDD6F4.toInt(), 0xFFCBA6F7.toInt()),
    NORD(true, 0xFF2E3440.toInt(), 0xFFD8DEE9.toInt(), 0xFF88C0D0.toInt()),
    GRUVBOX(true, 0xFF282828.toInt(), 0xFFEBDBB2.toInt(), 0xFFD79921.toInt()),
    DRACULA(true, 0xFF282A36.toInt(), 0xFFF8F8F2.toInt(), 0xFFBD93F9.toInt()),
    ROSE_PINE(true, 0xFF191724.toInt(), 0xFFE0DEF4.toInt(), 0xFFC4A7E7.toInt()),
}

/** Preferencia de tema de la app (no del lector). */
enum class ThemeMode { SYSTEM, LIGHT, DARK, AUTO }

/**
 * Estado de lectura de un libro en BookOrbit (`unread`, `want_to_read`,
 * `reading`, `on_hold`, `rereading`, `read`, `skimmed`, `abandoned`).
 */
enum class ReadStatus(val key: String) {
    UNREAD("unread"),
    WANT_TO_READ("want_to_read"),
    READING("reading"),
    ON_HOLD("on_hold"),
    REREADING("rereading"),
    READ("read"),
    SKIMMED("skimmed"),
    ABANDONED("abandoned");

    companion object {
        fun fromKey(raw: String?): ReadStatus? =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) }
    }
}

/**
 * Idioma de la interfaz. [SYSTEM] sigue el idioma del dispositivo; el resto
 * fija el locale de la app (y la cabecera Accept-Language hacia BookOrbit).
 */
enum class AppLanguage { SYSTEM, SPANISH, ENGLISH }

/**
 * Color de fondo elegido por el usuario para la UI de la app (no del lector).
 * `light`/`dark` son ARGB con `0` = sin anular (usar el tema base).
 */
enum class AppBackground(val light: Int, val dark: Int) {
    DEFAULT(0, 0),
    MIDNIGHT(0xFFF8F6FD.toInt(), 0xFF0B0620.toInt()),
    GRAPHITE(0xFFF3F3F4.toInt(), 0xFF101012.toInt()),
    FOREST(0xFFF0F5F1.toInt(), 0xFF0A140F.toInt()),
    PLUM(0xFFF7F1F6.toInt(), 0xFF150A13.toInt()),
    SAND(0xFFF6F1E8.toInt(), 0xFF16110A.toInt()),
}

/** Color de acento de la app. Mismo convenio que [AppBackground]. */
enum class AppAccent(val light: Int, val dark: Int) {
    DEFAULT(0, 0),
    PERIWINKLE(0xFF6D28D9.toInt(), 0xFFB69CFF.toInt()),
    NEON(0xFF0E7490.toInt(), 0xFF3FE3F2.toInt()),
    MINT(0xFF0F766E.toInt(), 0xFF5EEAD4.toInt()),
    ROSE(0xFFBE185D.toInt(), 0xFFF9A8D4.toInt()),
    AMBER(0xFFB45309.toInt(), 0xFFFCD34D.toInt()),
    SKY(0xFF0369A1.toInt(), 0xFF7DD3FC.toInt()),
}

data class AppAppearance(
    val background: AppBackground = AppBackground.DEFAULT,
    val accent: AppAccent = AppAccent.DEFAULT,
    /** Hora (0–23) a la que empieza el modo oscuro automático. */
    val autoDarkStartHour: Int = 19,
    /** Hora (0–23) a la que vuelve el modo claro automático. */
    val autoLightStartHour: Int = 7,
)

data class ReaderSettings(
    val theme: ReaderTheme = ReaderTheme.LIGHT,
    val fontSize: Float = 18f,
    val lineHeight: Float = 1.5f,
    val margins: Float = 1.0f,
    val fontFamily: String? = null,
    val pageTurnAnimation: Boolean = true,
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

// ── Dashboard (Inicio) ──────────────────────────────────────────────────────

data class DashboardShelf(
    val id: String,
    val type: String,
    val books: List<Book> = emptyList(),
)

data class ReadingGoalSummary(
    val goalBooks: Int? = null,
    val completedBooks: Int = 0,
    val year: Int = 0,
)

data class ReadingStreakSummary(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastSevenDays: List<Boolean> = emptyList(),
    val dailyMinutes: List<Int> = emptyList(),
    val startDate: String? = null,
)

data class LibraryOverviewSummary(
    val totalBooks: Int = 0,
    val totalAuthors: Int = 0,
    val totalSeries: Int = 0,
    val totalStorageBytes: Long = 0L,
    val booksAddedThisYear: Int = 0,
)

data class MonthlyChallengeSummary(
    val challengeType: String? = null,
    val title: String = "",
    val description: String = "",
    val progress: Int = 0,
    val target: Int = 0,
    val completed: Boolean = false,
    val month: Int = 0,
    val year: Int = 0,
)

data class YearProjectionSummary(
    val projectedBooks: Int = 0,
    val projectedPages: Int = 0,
    val projectedHours: Int = 0,
    val booksCompletedYtd: Int = 0,
    val daysRemaining: Int = 0,
    val trend: String? = null,
)

data class ReadingDnaSummary(
    val archetype: String = "",
    val lengthLabel: String = "",
    val varietyLabel: String = "",
    val rhythmLabel: String = "",
    val timeLabel: String = "",
    val speedLabel: String = "",
    val lengthScore: Int = 0,
    val varietyScore: Int = 0,
    val rhythmScore: Int = 0,
    val timeScore: Int = 0,
    val speedScore: Int = 0,
    val booksAnalyzed: Int = 0,
)

data class ReadingRhythmDay(
    val date: String = "",
    val readingSeconds: Long = 0L,
)

data class ReadingRhythmSummary(
    val days: List<ReadingRhythmDay> = emptyList(),
    val consistencyPercent: Int = 0,
    val avgSecondsPerDay: Long = 0L,
    val activeDays: Int = 0,
    val totalDays: Int = 0,
)

data class DiversitySummary(
    val score: Int = 0,
    val label: String = "",
    val genreScore: Int = 0,
    val authorScore: Int = 0,
    val eraScore: Int = 0,
    val languageScore: Int = 0,
    val booksAnalyzed: Int = 0,
)

data class HighlightSummary(
    val text: String = "",
    val note: String? = null,
    val bookTitle: String? = null,
    val bookId: Long = 0L,
    val hasCover: Boolean = false,
    val chapterTitle: String? = null,
)

data class NeglectedGemSummary(
    val bookId: Long,
    val title: String? = null,
    val rating: Double = 0.0,
    val waitingDays: Int = 0,
    val genre: String? = null,
)

data class LongWaitSummary(
    val bookId: Long,
    val title: String? = null,
    val coverUrl: String? = null,
    val waitingDays: Int = 0,
    val pageCount: Int? = null,
    val genre: String? = null,
    val fileId: Long? = null,
    val format: MediaType = MediaType.UNKNOWN,
)

data class DashboardData(
    val shelves: List<DashboardShelf> = emptyList(),
    val browseCounts: BrowseCounts? = null,
    val libraries: List<Library> = emptyList(),
    val currentlyReading: List<Book> = emptyList(),
    val readingGoal: ReadingGoalSummary? = null,
    val streak: ReadingStreakSummary? = null,
    val libraryOverview: LibraryOverviewSummary? = null,
    val monthlyChallenge: MonthlyChallengeSummary? = null,
    val yearProjection: YearProjectionSummary? = null,
    val readingDna: ReadingDnaSummary? = null,
    val readingRhythm: ReadingRhythmSummary? = null,
    val diversity: DiversitySummary? = null,
    val highlight: HighlightSummary? = null,
    val neglectedGems: List<NeglectedGemSummary> = emptyList(),
    val longWait: LongWaitSummary? = null,
    val fromLocalCache: Boolean = false,
)
