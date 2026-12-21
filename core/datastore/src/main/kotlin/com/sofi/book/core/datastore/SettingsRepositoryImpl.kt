package com.sofi.book.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sofi.book.core.domain.PreferencesRepository
import com.sofi.book.core.model.AppAccent
import com.sofi.book.core.model.AppAppearance
import com.sofi.book.core.model.AppBackground
import com.sofi.book.core.model.ReaderSettings
import com.sofi.book.core.model.ReaderTheme
import com.sofi.book.core.model.ThemeMode
import com.sofi.book.core.network.DEFAULT_SERVER_URL
import com.sofi.book.core.network.normalizeServerUrl
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

internal object SettingsKeys {
    val serverUrl = stringPreferencesKey("server_url")
    val appTheme = stringPreferencesKey("app_theme")
    val appBackground = stringPreferencesKey("app_background")
    val appAccent = stringPreferencesKey("app_accent")
    val autoDarkStart = intPreferencesKey("auto_dark_start_hour")
    val autoLightStart = intPreferencesKey("auto_light_start_hour")
    val theme = stringPreferencesKey("reader_theme")
    val fontSize = floatPreferencesKey("reader_font_size")
    val lineHeight = floatPreferencesKey("reader_line_height")
    val margins = floatPreferencesKey("reader_margins")
    val fontFamily = stringPreferencesKey("reader_font_family")
    val pageTurnAnimation = booleanPreferencesKey("reader_page_turn_animation")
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
            pageTurnAnimation = prefs[SettingsKeys.pageTurnAnimation] ?: true,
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
            prefs[SettingsKeys.pageTurnAnimation] = settings.pageTurnAnimation
        }
    }

    override fun observeServerUrl(): Flow<String> = dataStore.data.map { prefs ->
        prefs[SettingsKeys.serverUrl] ?: DEFAULT_SERVER_URL
    }

    override suspend fun setServerUrl(url: String) {
        dataStore.edit { prefs -> prefs[SettingsKeys.serverUrl] = url.normalizeServerUrl() }
    }

    override fun observeThemeMode(): Flow<ThemeMode> = dataStore.data.map { prefs ->
        prefs[SettingsKeys.appTheme]
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[SettingsKeys.appTheme] = mode.name }
    }

    override fun observeAppearance(): Flow<AppAppearance> = dataStore.data.map { prefs ->
        AppAppearance(
            background = prefs[SettingsKeys.appBackground]
                ?.let { runCatching { AppBackground.valueOf(it) }.getOrNull() }
                ?: AppBackground.DEFAULT,
            accent = prefs[SettingsKeys.appAccent]
                ?.let { runCatching { AppAccent.valueOf(it) }.getOrNull() }
                ?: AppAccent.DEFAULT,
            autoDarkStartHour = prefs[SettingsKeys.autoDarkStart] ?: 19,
            autoLightStartHour = prefs[SettingsKeys.autoLightStart] ?: 7,
        )
    }

    override suspend fun setAppearance(appearance: AppAppearance) {
        dataStore.edit { prefs ->
            prefs[SettingsKeys.appBackground] = appearance.background.name
            prefs[SettingsKeys.appAccent] = appearance.accent.name
            prefs[SettingsKeys.autoDarkStart] = appearance.autoDarkStartHour
            prefs[SettingsKeys.autoLightStart] = appearance.autoLightStartHour
        }
    }
}
