package com.sofi.book.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.sofi.book.core.domain.PreferencesRepository
import com.sofi.book.core.network.SessionStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {

    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = context.settingsDataStore
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DataStoreBindings {

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(impl: SettingsRepositoryImpl): PreferencesRepository

    @Binds
    @Singleton
    abstract fun bindSessionStore(impl: SecureSessionStore): SessionStore
}
