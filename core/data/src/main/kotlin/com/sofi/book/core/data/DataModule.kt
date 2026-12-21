package com.sofi.book.core.data

import com.sofi.book.core.common.DefaultDispatchersProvider
import com.sofi.book.core.common.DispatchersProvider
import com.sofi.book.core.domain.AuthRepository
import com.sofi.book.core.domain.BookRepository
import com.sofi.book.core.domain.ConnectivityRepository
import com.sofi.book.core.domain.DashboardRepository
import com.sofi.book.core.domain.DownloadRepository
import com.sofi.book.core.domain.ExploreRepository
import com.sofi.book.core.domain.LibraryRepository
import com.sofi.book.core.domain.ProgressRepository
import com.sofi.book.core.domain.ReadingMarksRepository
import com.sofi.book.core.domain.SessionRepository
import com.sofi.book.core.domain.StatsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindLibraryRepository(impl: LibraryRepositoryImpl): LibraryRepository

    @Binds
    @Singleton
    abstract fun bindBookRepository(impl: BookRepositoryImpl): BookRepository

    @Binds
    @Singleton
    abstract fun bindDownloadRepository(impl: DownloadRepositoryImpl): DownloadRepository

    @Binds
    @Singleton
    abstract fun bindProgressRepository(impl: ProgressRepositoryImpl): ProgressRepository

    @Binds
    @Singleton
    abstract fun bindReadingMarksRepository(impl: ReadingMarksRepositoryImpl): ReadingMarksRepository

    @Binds
    @Singleton
    abstract fun bindSessionRepository(impl: SessionRepositoryImpl): SessionRepository

    @Binds
    @Singleton
    abstract fun bindStatsRepository(impl: StatsRepositoryImpl): StatsRepository

    @Binds
    @Singleton
    abstract fun bindDashboardRepository(impl: DashboardRepositoryImpl): DashboardRepository

    @Binds
    @Singleton
    abstract fun bindConnectivityRepository(impl: ConnectivityRepositoryImpl): ConnectivityRepository

    @Binds
    @Singleton
    abstract fun bindExploreRepository(impl: ExploreRepositoryImpl): ExploreRepository

    companion object {
        @Provides
        @Singleton
        fun provideDispatchers(): DispatchersProvider = DefaultDispatchersProvider()
    }
}
