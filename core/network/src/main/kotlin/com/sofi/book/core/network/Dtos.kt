package com.sofi.book.core.network

import com.sofi.book.core.common.AppMessages
import com.sofi.book.core.model.ReadStatus
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
    /** Login nativo: la respuesta trae refreshToken en el cuerpo. */
    val clientKind: String = "native",
    val deviceLabel: String = "sofi-book",
)

@Serializable
data class LoginResponse(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val user: UserDto? = null,
)

@Serializable
data class UserDto(
    val id: Long? = null,
    val username: String? = null,
    val name: String? = null,
    val displayName: String? = null,
    val email: String? = null,
)

@Serializable
data class UpdateUserSettingsRequest(val settings: JsonObject)

/** `rating` en pasos de 0,5 (0.5..5) o `null` para borrar la calificación. */
@Serializable
data class PersonalRatingRequest(val rating: JsonElement)

@Serializable
data class LibraryDto(
    val id: Long,
    val name: String,
    val coverAspectRatio: String? = null,
    val icon: String? = null,
    val displayOrder: Int? = null,
    val bookCount: Int? = null,
    val workCount: Int? = null,
)

@Serializable
data class SortDto(
    val field: String,
    val dir: String = "asc",
)

@Serializable
data class PaginationDto(
    val page: Int = 0,
    val size: Int = 100,
)

@Serializable
data class BooksQueryRequest(
    val q: String? = null,
    val sort: List<SortDto> = emptyList(),
    val pagination: PaginationDto = PaginationDto(),
)

@Serializable
data class BookFileDto(
    val id: Long,
    val format: String? = null,
    val role: String? = null,
    val filename: String? = null,
    val sizeBytes: Long? = null,
)

@Serializable
data class ProgressTextDto(
    val page: Int? = null,
    val cfi: String? = null,
)

@Serializable
data class ProgressDto(
    val fileId: Long? = null,
    val percentage: Double? = null,
    val pageNumber: Int? = null,
    val updatedAt: String? = null,
    /** `/reading-progress` anida la página aquí; `/books/{id}/progress` la manda suelta. */
    val text: ProgressTextDto? = null,
)

@Serializable
data class BookDto(
    val id: Long,
    val libraryId: Long? = null,
    val title: String = "",
    val subtitle: String? = null,
    @Serializable(with = StringListSerializer::class)
    val authors: List<String> = emptyList(),
    val seriesName: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val seriesIndex: Double? = null,
    val description: String? = null,
    val files: List<BookFileDto> = emptyList(),
    @Serializable(with = ProgressFieldSerializer::class)
    val readingProgress: ProgressDto? = null,
    val lastReadAt: String? = null,
    val addedAt: String? = null,
    val hasCover: Boolean? = null,
    val coverUrl: String? = null,
    /** Calificación personal del usuario (pasos de 0,5) y estado de lectura. */
    val rating: Double? = null,
    /** v3.11+: media estrella exacta; `rating` viene redondeado. */
    val ratingExact: Double? = null,
    @Serializable(with = UserReadStatusSerializer::class)
    val readStatus: ReadStatus? = null,
    // Metadatos bibliográficos de la ficha (`GET /books/{id}`).
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val publishedDate: String? = null,
    val language: String? = null,
    val isbn10: String? = null,
    val isbn13: String? = null,
    val pageCount: Int? = null,
    @Serializable(with = StringListSerializer::class)
    val genres: List<String> = emptyList(),
    @Serializable(with = StringListSerializer::class)
    val tags: List<String> = emptyList(),
)

/**
 * `readStatus` llega como objeto `{status, source, ...}`, como string en
 * respuestas antiguas o como `null`.
 */
object UserReadStatusSerializer : KSerializer<ReadStatus?> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

    override fun deserialize(decoder: Decoder): ReadStatus? {
        val jsonDecoder = decoder as? JsonDecoder ?: return null
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonPrimitive -> ReadStatus.fromKey(element.contentOrNull)
            is JsonObject -> ReadStatus.fromKey(
                element["status"]?.jsonPrimitive?.contentOrNull,
            )
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: ReadStatus?) {
        val jsonEncoder = encoder as? JsonEncoder ?: return
        jsonEncoder.encodeJsonElement(
            value?.let { JsonPrimitive(it.key) } ?: JsonNull,
        )
    }
}

@Serializable
data class SetReadStatusRequest(val status: String)

/**
 * BookOrbit devuelve `readingProgress` como objeto en algunos endpoints y
 * como porcentaje numérico (p. ej. `2.3255813`) en el listado de biblioteca.
 * Aceptamos ambas formas.
 */
object ProgressFieldSerializer : KSerializer<ProgressDto?> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

    override fun deserialize(decoder: Decoder): ProgressDto? {
        val jsonDecoder = decoder as? JsonDecoder ?: return null
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> element.doubleOrNull?.let { ProgressDto(percentage = it) }
            is JsonObject -> runCatching {
                jsonDecoder.json.decodeFromJsonElement(ProgressDto.serializer(), element)
            }.getOrNull()
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: ProgressDto?) {
        val jsonEncoder = encoder as? JsonEncoder ?: return
        if (value == null) {
            jsonEncoder.encodeJsonElement(JsonNull)
        } else {
            jsonEncoder.encodeJsonElement(
                jsonEncoder.json.encodeToJsonElement(ProgressDto.serializer(), value),
            )
        }
    }
}

@Serializable
data class BooksPageDto(
    val items: List<BookDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 0,
    val size: Int = 0,
)

@Serializable
data class SaveProgressRequest(
    val percentage: Double,
    val pageNumber: Int? = null,
    val cfi: String? = null,
    val positionSeconds: Double? = null,
)

@Serializable
data class ReadingSessionRequest(
    val sessionId: String,
    val startedAt: String,
    val endedAt: String,
    val durationSeconds: Int,
    val progressDelta: Double? = null,
    val endProgress: Double? = null,
)

/**
 * BookOrbit v3.13 identifica los logros por `key` (string) y los agrupa en
 * categorías; versiones anteriores devolvían un array plano con `id` numérico.
 * Se aceptan ambos shape en el serializador del catálogo.
 */
@Serializable
data class AchievementItemDto(
    val key: String? = null,
    val id: Long? = null,
    val name: String = "",
    val description: String? = null,
    val iconName: String? = null,
    val category: String? = null,
    val rarity: String? = null,
    val tier: Int? = null,
    val groupKey: String? = null,
    val threshold: Int? = null,
    val hidden: Boolean = false,
    val secret: Boolean = false,
    val earned: Boolean = false,
    val earnedAt: String? = null,
    val awardedAt: String? = null,
    val currentProgress: Int? = null,
    val progressCurrent: Int? = null,
    val progressTarget: Int? = null,
    val sortOrder: Int = 0,
)

@Serializable(with = AchievementCatalogueSerializer::class)
data class AchievementCatalogueDto(
    val achievements: List<AchievementItemDto> = emptyList(),
)

object AchievementCatalogueSerializer : KSerializer<AchievementCatalogueDto> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

    override fun deserialize(decoder: Decoder): AchievementCatalogueDto {
        val jsonDecoder = decoder as? JsonDecoder ?: return AchievementCatalogueDto()
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonArray -> AchievementCatalogueDto(
                parseItems(jsonDecoder.json, element),
            )
            is JsonObject -> {
                val items = mutableListOf<AchievementItemDto>()
                element["achievements"]?.let { parseItems(jsonDecoder.json, it, items) }
                element["categories"]?.let { categories ->
                    if (categories is JsonArray) {
                        categories.forEach { category ->
                            (category as? JsonObject)?.get("achievements")
                                ?.let { parseItems(jsonDecoder.json, it, items) }
                        }
                    }
                }
                AchievementCatalogueDto(items)
            }
            else -> AchievementCatalogueDto()
        }
    }

    override fun serialize(encoder: Encoder, value: AchievementCatalogueDto) {
        val jsonEncoder = encoder as? JsonEncoder ?: return
        jsonEncoder.encodeJsonElement(
            jsonEncoder.json.encodeToJsonElement(
                ListSerializer(AchievementItemDto.serializer()),
                value.achievements,
            ),
        )
    }

    private fun parseItems(
        json: Json,
        element: JsonElement,
        target: MutableList<AchievementItemDto> = mutableListOf(),
    ): List<AchievementItemDto> {
        if (element is JsonArray) {
            element.forEach { node ->
                runCatching {
                    json.decodeFromJsonElement(AchievementItemDto.serializer(), node)
                }.getOrNull()?.let(target::add)
            }
        }
        return target
    }
}

@Serializable
data class UserStatsSummaryDto(
    val trackedBooks: Int = 0,
    val startedBooks: Int = 0,
    val inProgressBooks: Int = 0,
    val completedBooks: Int = 0,
    val meanProgressPercent: Double = 0.0,
    val readingSeconds: Long = 0L,
)

/**
 * BookOrbit devuelve `authors` como array de strings en la biblioteca, pero
 * algunas respuestas de detalle usan objetos con `name`. Este serializador
 * acepta ambas formas para no romper el parseo.
 */
object StringListSerializer : KSerializer<List<String>> {
    override val descriptor: SerialDescriptor = ListSerializer(String.serializer()).descriptor

    override fun deserialize(decoder: Decoder): List<String> {
        val jsonDecoder = decoder as? JsonDecoder ?: return emptyList()
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonArray -> element.mapNotNull { item ->
                when (item) {
                    is JsonPrimitive -> item.contentOrNull
                    is JsonObject -> item["name"]?.jsonPrimitive?.contentOrNull
                        ?: item["displayName"]?.jsonPrimitive?.contentOrNull
                    else -> null
                }
            }
            is JsonPrimitive -> listOfNotNull(element.contentOrNull)
            else -> emptyList()
        }
    }

    override fun serialize(encoder: Encoder, value: List<String>) {
        encoder.encodeSerializableValue(ListSerializer(String.serializer()), value)
    }
}

internal fun String?.asLongOrNull(): Long? = this?.toLongOrNull()

internal fun SerializationException.describe(): String =
    message ?: AppMessages.text("Respuesta ilegible del servidor", "Unreadable server response")


// ── Explorar (autores, series, revistas, géneros) y bibliotecas ─────────────

@Serializable
data class BrowseCountsDto(
    val authors: Int = 0,
    val series: Int = 0,
    val bookSeries: Int? = null,
    val magazines: Int? = null,
    val annotations: Int = 0,
    val genres: Int? = null,
    val tags: Int? = null,
)

@Serializable
data class AuthorSummaryDto(
    val id: Long,
    val name: String = "",
    val sortName: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val bookCount: Int = 0,
    val lastAddedAt: String? = null,
)

@Serializable
data class AuthorsPageDto(
    val items: List<AuthorSummaryDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 0,
    val size: Int = 0,
)

@Serializable
data class JumpBucketDto(
    val key: String = "",
    val label: String = "",
    val index: Int = 0,
    val isUnknown: Boolean? = null,
)

@Serializable
data class JumpBucketsResponseDto(
    val buckets: List<JumpBucketDto> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class SeriesSummaryDto(
    val id: Long,
    val name: String = "",
    val bookCount: Int = 0,
    val workCount: Int? = null,
    val readCount: Int = 0,
    val readingCount: Int = 0,
    @Serializable(with = StringListSerializer::class)
    val authors: List<String> = emptyList(),
    val coverBookIds: List<Long> = emptyList(),
    val lastAddedAt: String? = null,
    val libraryNames: List<String> = emptyList(),
    val kind: String? = null,
    val expectedBookCount: Int? = null,
    val firstYear: Int? = null,
    val lastYear: Int? = null,
)

@Serializable
data class SeriesFacetsDto(
    val all: Int = 0,
    val notStarted: Int = 0,
    val inProgress: Int = 0,
    val complete: Int = 0,
    val hasGaps: Int = 0,
)

@Serializable
data class SeriesPageDto(
    val items: List<SeriesSummaryDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 0,
    val size: Int = 0,
    val facets: SeriesFacetsDto? = null,
)

@Serializable
data class TaxonomySummaryDto(
    val id: Long,
    val name: String = "",
    val bookCount: Int = 0,
    val readCount: Int = 0,
    val readingCount: Int = 0,
    val libraryCount: Int = 0,
    val lastAddedAt: String? = null,
    val coverBookIds: List<Long> = emptyList(),
)

@Serializable
data class TaxonomyTotalsDto(
    val genre: Int = 0,
    val tag: Int = 0,
)

@Serializable
data class TaxonomyPageDto(
    val items: List<TaxonomySummaryDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 0,
    val size: Int = 0,
    val totals: TaxonomyTotalsDto? = null,
)

/** Tarjeta de libro (`BookCard`): la usan scrollers, autores, series y géneros. */
@Serializable
data class BookCardDto(
    val id: Long,
    val libraryId: Long? = null,
    val title: String? = null,
    val subtitle: String? = null,
    @Serializable(with = StringListSerializer::class)
    val authors: List<String> = emptyList(),
    val seriesId: Long? = null,
    val seriesName: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val seriesIndex: Double? = null,
    val files: List<BookFileDto> = emptyList(),
    @Serializable(with = StringListSerializer::class)
    val genres: List<String> = emptyList(),
    val rating: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val readingProgress: Double? = null,
    @Serializable(with = ReadStatusSerializer::class)
    val readStatus: String? = null,
    val addedAt: String? = null,
    val updatedAt: String? = null,
    val coverVersion: String? = null,
    val hasCover: Boolean? = null,
    val pageCount: Int? = null,
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val language: String? = null,
)

@Serializable
data class BookCardsPageDto(
    val items: List<BookCardDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 0,
    val size: Int = 0,
)

/**
 * `readStatus` llega como string en unos endpoints y como objeto
 * `{status, source, ...}` en las tarjetas de libro. Se queda el status.
 */
object ReadStatusSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

    override fun deserialize(decoder: Decoder): String? {
        val jsonDecoder = decoder as? JsonDecoder ?: return null
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> element.contentOrNull
            is JsonObject -> element["status"]?.jsonPrimitive?.contentOrNull
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value)
    }
}

/** Acepta números, strings numéricos/null u objetos con porcentaje. */
object FlexibleDoubleSerializer : KSerializer<Double?> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

    override fun deserialize(decoder: Decoder): Double? {
        val jsonDecoder = decoder as? JsonDecoder ?: return null
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> element.doubleOrNull ?: element.contentOrNull?.toDoubleOrNull()
            is JsonObject -> {
                val raw = element["percentage"] ?: element["progress"] ?: element["value"]
                (raw as? JsonPrimitive)?.doubleOrNull
            }
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: Double?) {
        if (value == null) encoder.encodeNull() else encoder.encodeDouble(value)
    }
}

// ── Dashboard (Inicio) ──────────────────────────────────────────────────────

@Serializable
data class DashboardScrollerItemRequest(
    val id: String,
    val type: String,
    val limit: Int = 20,
    val smartScopeId: Long? = null,
)

@Serializable
data class DashboardScrollerBatchRequest(
    val items: List<DashboardScrollerItemRequest>,
)

@Serializable
data class DashboardScrollerItemResponse(
    val id: String = "",
    val books: List<BookCardDto> = emptyList(),
    val failed: Boolean = false,
)

@Serializable
data class DashboardScrollerBatchResponse(
    val items: List<DashboardScrollerItemResponse> = emptyList(),
)

@Serializable
data class DashboardWidgetBatchRequest(
    val widgets: List<String>,
)

@Serializable
data class DashboardWidgetItemDto(
    val type: String = "",
    val data: JsonElement? = null,
    val failed: Boolean = false,
)

@Serializable
data class DashboardWidgetBatchResponse(
    val items: List<DashboardWidgetItemDto> = emptyList(),
)

@Serializable
data class ReadingStreakDto(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastSevenDays: List<Boolean> = emptyList(),
    val dailyMinutes: List<Int> = emptyList(),
    val startDate: String? = null,
)

@Serializable
data class CurrentlyReadingBookDto(
    val bookId: Long,
    val title: String? = null,
    @Serializable(with = StringListSerializer::class)
    val authors: List<String> = emptyList(),
    val progress: Double = 0.0,
    val hasCover: Boolean = true,
    val fileId: Long? = null,
    val fileFormat: String? = null,
)

@Serializable
data class CurrentlyReadingWidgetDto(
    val books: List<CurrentlyReadingBookDto> = emptyList(),
)

@Serializable
data class ReadingGoalDto(
    val goalBooks: Int? = null,
    val completedBooks: Int = 0,
    val year: Int = 0,
)

@Serializable
data class LibraryOverviewDto(
    val totalBooks: Int = 0,
    val totalAuthors: Int = 0,
    val totalSeries: Int = 0,
    val totalStorageBytes: Long = 0L,
    val booksAddedThisYear: Int = 0,
)

@Serializable
data class MonthlyChallengeDto(
    val challengeType: String? = null,
    val title: String = "",
    val description: String = "",
    val progress: Int = 0,
    val target: Int = 0,
    val completed: Boolean = false,
    val month: Int = 0,
    val year: Int = 0,
)

@Serializable
data class YearProjectionDto(
    val projectedBooks: Int = 0,
    val projectedPages: Int = 0,
    val projectedHours: Int = 0,
    val booksCompletedYtd: Int = 0,
    val daysRemaining: Int = 0,
    val trend: String? = null,
)

@Serializable
data class ReadingDnaDto(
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

@Serializable
data class ReadingRhythmDayDto(
    val date: String = "",
    val readingSeconds: Long = 0L,
)

@Serializable
data class ReadingRhythmDto(
    val days: List<ReadingRhythmDayDto> = emptyList(),
    val consistencyPercent: Int = 0,
    val avgSecondsPerDay: Long = 0L,
    val activeDays: Int = 0,
    val totalDays: Int = 0,
)

@Serializable
data class DiversityScoreDto(
    val score: Int = 0,
    val label: String = "",
    val genreScore: Int = 0,
    val authorScore: Int = 0,
    val eraScore: Int = 0,
    val languageScore: Int = 0,
    val booksAnalyzed: Int = 0,
)

@Serializable
data class HighlightOfTheDayDto(
    val text: String = "",
    val note: String? = null,
    val bookTitle: String? = null,
    val bookId: Long = 0L,
    val hasCover: Boolean = false,
    val chapterTitle: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class NeglectedGemDto(
    val bookId: Long,
    val title: String? = null,
    val hasCover: Boolean = true,
    val rating: Double? = null,
    val waitingDays: Int = 0,
    val genre: String? = null,
)

@Serializable
data class NeglectedGemsDto(
    val gems: List<NeglectedGemDto> = emptyList(),
)

@Serializable
data class LongWaitDto(
    val bookId: Long,
    val title: String? = null,
    val hasCover: Boolean = true,
    val addedAt: String? = null,
    val waitingDays: Int = 0,
    val pageCount: Int? = null,
    val genre: String? = null,
    val fileId: Long? = null,
    val fileFormat: String? = null,
)

// --- Marcadores y anotaciones (subrayados) ---
// El servidor guarda la posición como texto opaco ("cfi"); desde el lector
// Readium enviamos nuestro locator serializado en ese campo.

@Serializable
data class BookmarkDto(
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

@Serializable
data class CreateBookmarkRequest(
    val bookFileId: Long? = null,
    val cfi: String,
    val title: String,
)

@Serializable
data class UpdateBookmarkRequest(
    val title: String? = null,
    val note: String? = null,
)

@Serializable
data class DeleteBooksRequest(val bookIds: List<Long>)

@Serializable
data class CollectionDto(
    val id: Long,
    val name: String = "",
    val icon: String? = null,
    val description: String? = null,
    val isPublic: Boolean = false,
    val isOwner: Boolean = true,
    val bookCount: Int = 0,
    val memberCount: Int? = null,
    val displayOrder: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class CreateCollectionRequest(
    val name: String,
    val icon: String = "FolderOpen",
    val description: String? = null,
    val isPublic: Boolean = false,
)

@Serializable
data class CollectionBooksRequest(val bookIds: List<Long>)

@Serializable
data class SmartScopeDto(
    val id: Long,
    val name: String = "",
    val icon: String? = null,
    val bookCount: Int? = null,
    val workCount: Int? = null,
    val isPublic: Boolean = false,
    val isOwner: Boolean = true,
    val displayOrder: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class AnnotationDto(
    val id: Long,
    val bookId: Long = 0L,
    val cfi: String? = null,
    val text: String = "",
    val note: String? = null,
    val color: String? = null,
    val style: String? = null,
    val chapterTitle: String? = null,
    val bookFileId: Long? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class CreateAnnotationRequest(
    val bookFileId: Long? = null,
    val cfi: String,
    val text: String,
    val color: String? = null,
    val style: String? = null,
    val note: String? = null,
    val chapterTitle: String? = null,
)
