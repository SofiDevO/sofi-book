package com.sofi.book.core.network

import kotlinx.coroutines.flow.Flow

/**
 * Acceso a la sesión actual (servidor + tokens).
 *
 * Vive en `core:network` para que la capa HTTP no dependa de DataStore ni de
 * EncryptedSharedPreferences; `core:datastore` implementa la interfaz.
 */
interface SessionStore {
    fun serverUrl(): String
    fun accessToken(): String?
    fun refreshToken(): String?
    fun observeAuthenticated(): Flow<Boolean>

    suspend fun saveServerUrl(url: String)
    suspend fun saveSession(accessToken: String, refreshToken: String?)
    suspend fun clear()

    /** Usado por [TokenAuthenticator] desde un hilo de OkHttp. */
    fun saveAccessTokenBlocking(accessToken: String)

    /** Guarda el refresh token rotado que devuelve el servidor. */
    fun saveRefreshTokenBlocking(refreshToken: String)

    /** Cierra la sesión desde un hilo de OkHttp (token caducado sin refresh). */
    fun clearBlocking()
}

fun String.normalizeServerUrl(): String {
    val trimmed = trim().ifBlank { DEFAULT_SERVER_URL }
    val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        trimmed
    } else {
        "https://$trimmed"
    }
    return withScheme.trimEnd('/') + "/"
}

const val DEFAULT_SERVER_URL: String = "https://books.sofidev.top/"
