package com.sofi.book.core.network

import com.sofi.book.core.common.AppError
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Authenticator
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import retrofit2.HttpException

@Singleton
class AuthInterceptor @Inject constructor(
    private val sessionStore: SessionStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = sessionStore.accessToken()
        val request = if (token.isNullOrBlank()) {
            chain.request()
        } else {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }
        return chain.proceed(request)
    }
}

/**
 * Cookie jar en memoria: BookOrbit usa cookies para el refresh token.
 * Al no persistirlas, tras reiniciar la app puede hacer falta volver a
 * iniciar sesión (documentado en la arquitectura).
 */
@Singleton
class MemoryCookieJar @Inject constructor() : CookieJar {
    private val store = mutableMapOf<String, MutableList<Cookie>>()

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val list = store.getOrPut(url.host) { mutableListOf() }
        cookies.forEach { cookie ->
            list.removeAll { it.name == cookie.name && it.path == cookie.path }
            list.add(cookie)
        }
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        store[url.host].orEmpty().filter { it.matches(url) }
}

/**
 * Renueva el access token cuando el servidor responde 401.
 * Usa un cliente propio para no entrar en recursión con el autenticador.
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val sessionStore: SessionStore,
    private val cookieJar: CookieJar,
    private val json: Json,
) : Authenticator {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .build()
    }

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.url.encodedPath.endsWith("/auth/refresh")) return null
        if (response.responseCount() >= 2) return null

        val token = refresh()
        if (token == null) {
            // Sin cookie ni refresh token válido: la sesión ya no sirve.
            // Se cierra para que la UI vuelva al login en vez de quedarse en 401.
            sessionStore.clearBlocking()
            return null
        }
        return response.request.newBuilder()
            .header("Authorization", "Bearer $token")
            .build()
    }

    private fun refresh(): String? = refreshWithCookie() ?: refreshWithStoredToken()

    /**
     * Flujo de navegador: la cookie httpOnly `refresh_token` viaja con la
     * petición. Solo funciona mientras el proceso conserva la cookie.
     */
    private fun refreshWithCookie(): String? {
        val baseUrl = sessionStore.serverUrl().normalizeServerUrl()
        if (baseUrl.isEmpty()) return null
        val url = baseUrl + "api/v1/auth/refresh"
        val request = Request.Builder()
            .url(url)
            .post("{}".toRequestBody("application/json".toMediaType()))
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                val element = json.parseToJsonElement(body).jsonObject
                element["accessToken"]?.jsonPrimitive?.contentOrNull?.also {
                    sessionStore.saveAccessTokenBlocking(it)
                    element["refreshToken"]?.jsonPrimitive?.contentOrNull?.let { rotated ->
                        sessionStore.saveRefreshTokenBlocking(rotated)
                    }
                }
            }
        }.getOrNull()
    }

    /**
     * Flujo nativo: `POST /auth/refresh` con el refresh token guardado en el
     * cuerpo. Sobrevive a reinicios de la app. El servidor rota el token.
     */
    private fun refreshWithStoredToken(): String? {
        val stored = sessionStore.refreshToken() ?: return null
        val baseUrl = sessionStore.serverUrl().normalizeServerUrl()
        if (baseUrl.isEmpty()) return null
        val url = baseUrl + "api/v1/auth/refresh"
        val payload = buildJsonObject { put("refreshToken", stored) }.toString()
        val request = Request.Builder()
            .url(url)
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                val element = json.parseToJsonElement(body).jsonObject
                element["accessToken"]?.jsonPrimitive?.contentOrNull?.also {
                    sessionStore.saveAccessTokenBlocking(it)
                    element["refreshToken"]?.jsonPrimitive?.contentOrNull?.let { rotated ->
                        sessionStore.saveRefreshTokenBlocking(rotated)
                    }
                }
            }
        }.getOrNull()
    }
}

internal fun Response.responseCount(): Int {
    var count = 0
    var current: Response? = this
    while (current != null) {
        count++
        current = current.priorResponse
    }
    return count
}

fun Throwable.toAppError(): AppError = when (this) {
    is HttpException -> when (code()) {
        401, 403 -> AppError.Unauthorized
        404 -> AppError.NotFound
        409 -> AppError.Conflict
        else -> AppError.Server(code(), message())
    }
    is IOException -> AppError.Network(this)
    else -> AppError.Unknown(this)
}
