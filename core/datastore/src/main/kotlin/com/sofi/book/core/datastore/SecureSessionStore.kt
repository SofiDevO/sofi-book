package com.sofi.book.core.datastore

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import com.sofi.book.core.network.DEFAULT_SERVER_URL
import com.sofi.book.core.network.SessionStore
import com.sofi.book.core.network.normalizeServerUrl
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking

@Singleton
class SecureSessionStore @Inject constructor(
    @ApplicationContext context: Context,
    private val dataStore: DataStore<Preferences>,
) : SessionStore {

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "sofi_book_session",
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    private val authenticated = MutableStateFlow(prefs.contains(KEY_ACCESS_TOKEN))

    @Volatile
    private var cachedServerUrl: String? = null

    override fun serverUrl(): String {
        cachedServerUrl?.let { return it }
        val stored = runBlocking {
            dataStore.data.first()[SettingsKeys.serverUrl]
        } ?: DEFAULT_SERVER_URL
        val normalized = stored.normalizeServerUrl()
        cachedServerUrl = normalized
        return normalized
    }

    override fun accessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)

    override fun refreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)

    override fun observeAuthenticated(): Flow<Boolean> = authenticated.asStateFlow()

    override suspend fun saveServerUrl(url: String) {
        val normalized = url.normalizeServerUrl()
        dataStore.edit { it[SettingsKeys.serverUrl] = normalized }
        cachedServerUrl = normalized
    }

    override suspend fun saveSession(accessToken: String, refreshToken: String?) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .apply { refreshToken?.let { putString(KEY_REFRESH_TOKEN, it) } }
            .apply()
        authenticated.value = true
    }

    override suspend fun clear() {
        prefs.edit().clear().apply()
        authenticated.value = false
    }

    override fun saveAccessTokenBlocking(accessToken: String) {
        prefs.edit().putString(KEY_ACCESS_TOKEN, accessToken).apply()
        authenticated.value = true
    }

    override fun saveRefreshTokenBlocking(refreshToken: String) {
        prefs.edit().putString(KEY_REFRESH_TOKEN, refreshToken).apply()
    }

    override fun clearBlocking() {
        prefs.edit().clear().apply()
        authenticated.value = false
    }

    private companion object {
        const val KEY_ACCESS_TOKEN = "access_token"
        const val KEY_REFRESH_TOKEN = "refresh_token"
    }
}
