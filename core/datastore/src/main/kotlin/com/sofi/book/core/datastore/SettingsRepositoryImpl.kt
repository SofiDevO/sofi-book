package com.sofi.book.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sofi.book.core.domain.PreferencesRepository
import com.sofi.book.core.model.ReaderSettings
import com.sofi.book.core.model.ReaderTheme
import com.sofi.book.core.network.DEFAULT_SERVER_URL
import com.sofi.book.core.network.normalizeServerUrl
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

internal object SettingsKeys {
    val serverUrl = stringPreferencesKey("server_url")
    val theme = stringPreferencesKey("reader_theme")
    val fontSize = floatPreferencesKey("reader_font_size")
    val lineHeight = floatPreferencesKey("reader_line_height")
    val margins = floatPreferencesKey("reader_margins")
    val fontFamily = stringPreferencesKey("reader_font_family")
}

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : PreferencesRepository {

    override fun observeReaderSettings(): Flow<ReaderSettings> = dataStore.data.map { prefs ->
        ReaderSettings(
            theme = prefs[SettingsKeys.theme]?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() }
                ?: ReaderTheme.LIGHT,
            fontSize = prefs[SettingsKeys.fontSize] ?: 18f,
            lineHeight = prefs[SettingsKeys.lineHeight] ?: 1.5f,
            margins = prefs[SettingsKeys.margins] ?: 1.0f,
            fontFamily = prefs[SettingsKeys.fontFamily],
        )
    }

    override suspend fun updateReaderSettings(settings: ReaderSettings) {
        dataStore.edit { prefs ->
            prefs[SettingsKeys.theme] = settings.theme.name
            prefs[SettingsKeys.fontSize] = settings.fontSize
            prefs[SettingsKeys.lineHeight] = settings.lineHeight
            prefs[SettingsKeys.margins] = settings.margins
            settings.fontFamily?.let { prefs[SettingsKeys.fontFamily] = it }
                ?: prefs.remove(SettingsKeys.fontFamily)
        }
    }

    override fun observeServerUrl(): Flow<String> = dataStore.data.map { prefs ->
        prefs[SettingsKeys.serverUrl] ?: DEFAULT_SERVER_URL
    }

    override suspend fun setServerUrl(url: String) {
        dataStore.edit { prefs -> prefs[SettingsKeys.serverUrl] = url.normalizeServerUrl() }
    }
}
