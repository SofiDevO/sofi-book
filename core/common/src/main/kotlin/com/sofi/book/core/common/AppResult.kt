package com.sofi.book.core.common

import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>
}

sealed interface AppError {
    data class Network(val cause: Throwable? = null) : AppError
    data object Unauthorized : AppError
    data object NotFound : AppError
    data object Conflict : AppError
    data class Server(val code: Int, val message: String? = null) : AppError
    data class Local(val cause: Throwable? = null) : AppError
    data class Unsupported(val message: String? = null) : AppError
    data class Unknown(val cause: Throwable? = null) : AppError
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(value))
    is AppResult.Failure -> this
}

inline fun <T> AppResult<T>.onSuccess(action: (T) -> Unit): AppResult<T> = apply {
    if (this is AppResult.Success) action(value)
}

inline fun <T> AppResult<T>.onFailure(action: (AppError) -> Unit): AppResult<T> = apply {
    if (this is AppResult.Failure) action(error)
}

fun <T> AppResult<T>.getOrNull(): T? = (this as? AppResult.Success)?.value

/**
 * Idioma activo para los textos que se generan fuera de Compose
 * (ViewModels, capa de datos). La UI de Compose usa recursos de Android;
 * esto es el respaldo para los módulos JVM puros.
 */
object AppMessages {
    @Volatile
    var language: String = Locale.getDefault().language

    fun text(es: String, en: String): String =
        if (language.equals("en", ignoreCase = true)) en else es
}

fun AppError.userMessage(): String = when (this) {
    is AppError.Network -> AppMessages.text(
        es = "No se pudo conectar con el servidor.",
        en = "Couldn't reach the server.",
    )
    AppError.Unauthorized -> AppMessages.text(
        es = "La sesión ha caducado. Vuelve a iniciar sesión.",
        en = "Your session expired. Please sign in again.",
    )
    AppError.NotFound -> AppMessages.text(
        es = "El contenido ya no está disponible.",
        en = "This content is no longer available.",
    )
    AppError.Conflict -> AppMessages.text(
        es = "El servidor rechazó el cambio por un conflicto.",
        en = "The server rejected the change because of a conflict.",
    )
    is AppError.Server -> message ?: AppMessages.text(
        es = "El servidor respondió con un error ($code).",
        en = "The server responded with an error ($code).",
    )
    is AppError.Local -> AppMessages.text(
        es = "No se pudo acceder al archivo local.",
        en = "Couldn't access the local file.",
    )
    is AppError.Unsupported -> message ?: AppMessages.text(
        es = "Formato no soportado.",
        en = "Unsupported format.",
    )
    is AppError.Unknown -> AppMessages.text(
        es = "Ha ocurrido un error inesperado.",
        en = "Something unexpected happened.",
    )
}

interface DispatchersProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}

class DefaultDispatchersProvider : DispatchersProvider {
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
    override val main: CoroutineDispatcher = Dispatchers.Main
}
