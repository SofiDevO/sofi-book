package com.sofi.book.core.network

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/**
 * Crea (y cachea) el cliente Retrofit para el servidor configurado.
 * BookOrbit vive en una URL configurable, así que no podemos fijar `baseUrl`
 * en un único Retrofit construido al arrancar.
 */
@Singleton
class ApiProvider @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val sessionStore: SessionStore,
) {
    @Volatile
    private var cached: Pair<String, BookOrbitApi>? = null

    fun api(): BookOrbitApi {
        val baseUrl = sessionStore.serverUrl().normalizeServerUrl()
        require(baseUrl.isNotEmpty()) { "Configura primero la URL del servidor" }
        cached?.let { (url, api) -> if (url == baseUrl) return api }

        val api = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(BookOrbitApi::class.java)

        cached = baseUrl to api
        return api
    }
}
