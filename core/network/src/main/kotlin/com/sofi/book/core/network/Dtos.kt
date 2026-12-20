package com.sofi.book.core.network

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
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
data class LibraryDto(
    val id: Long,
    val name: String,
    val coverAspectRatio: String? = null,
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
data class ProgressDto(
    val fileId: Long? = null,
    val percentage: Double? = null,
    val pageNumber: Int? = null,
    val updatedAt: String? = null,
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
    val seriesIndex: Double? = null,
    val description: String? = null,
    val files: List<BookFileDto> = emptyList(),
    val readingProgress: ProgressDto? = null,
    val lastReadAt: String? = null,
    val hasCover: Boolean? = null,
    val coverUrl: String? = null,
)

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

@Serializable
data class AchievementDto(
    val id: Long,
    val name: String = "",
    val description: String? = null,
    val iconName: String? = null,
    val category: String? = null,
    val earnedAt: String? = null,
    val progressCurrent: Int? = null,
    val progressTarget: Int? = null,
    val secret: Boolean = false,
)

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

internal fun SerializationException.describe(): String = message ?: "Respuesta ilegible del servidor"
