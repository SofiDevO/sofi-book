package com.sofi.book.core.network

import androidx.appcompat.app.AppCompatDelegate
import java.util.Locale
import javax.inject.Inject
import okhttp3.Interceptor
import okhttp3.Response

/**
 * BookOrbit localiza los textos que genera el servidor (logros, reto mensual,
 * descripciones de estantes…) según la cabecera `Accept-Language`. Enviamos el
 * idioma activo de la app: el elegido en Ajustes o, con «Sistema», el del
 * dispositivo.
 */
class AcceptLanguageInterceptor @Inject constructor() : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header(ACCEPT_LANGUAGE, activeLanguageTag())
            .build()
        return chain.proceed(request)
    }

    private fun activeLanguageTag(): String {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val language = if (!appLocales.isEmpty) {
            appLocales[0]?.language
        } else {
            Locale.getDefault().language
        }
        // BookOrbit soporta en/es; cualquier otro idioma cae al inglés.
        return if (language.equals("es", ignoreCase = true)) "es" else "en"
    }

    private companion object {
        const val ACCEPT_LANGUAGE = "Accept-Language"
    }
}
