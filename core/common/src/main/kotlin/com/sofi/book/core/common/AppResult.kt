package com.sofi.book.core.common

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

fun AppError.userMessage(): String = when (this) {
    is AppError.Network -> "No se pudo conectar con el servidor."
    AppError.Unauthorized -> "La sesión ha caducado. Vuelve a iniciar sesión."
    AppError.NotFound -> "El contenido ya no está disponible."
    AppError.Conflict -> "El servidor rechazó el cambio por un conflicto."
    is AppError.Server -> message ?: "El servidor respondió con un error ($code)."
    is AppError.Local -> "No se pudo acceder al archivo local."
    is AppError.Unsupported -> message ?: "Formato no soportado."
    is AppError.Unknown -> "Ha ocurrido un error inesperado."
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
