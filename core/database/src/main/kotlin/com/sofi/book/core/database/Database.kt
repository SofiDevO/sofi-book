package com.sofi.book.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [
        LibraryEntity::class,
        BookEntity::class,
        BookFileEntity::class,
        ReadingProgressEntity::class,
        ReadingSessionEntity::class,
        AchievementEntity::class,
        DownloadEntity::class,
        UserStatsEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SofiBookDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
    abstract fun bookDao(): BookDao
    abstract fun bookFileDao(): BookFileDao
    abstract fun progressDao(): ProgressDao
    abstract fun sessionDao(): SessionDao
    abstract fun achievementDao(): AchievementDao
    abstract fun downloadDao(): DownloadDao
    abstract fun userStatsDao(): UserStatsDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): SofiBookDatabase = Room.databaseBuilder(
        context,
        SofiBookDatabase::class.java,
        "sofi-book.db",
    ).build()

    @Provides
    fun provideLibraryDao(db: SofiBookDatabase): LibraryDao = db.libraryDao()

    @Provides
    fun provideBookDao(db: SofiBookDatabase): BookDao = db.bookDao()

    @Provides
    fun provideBookFileDao(db: SofiBookDatabase): BookFileDao = db.bookFileDao()

    @Provides
    fun provideProgressDao(db: SofiBookDatabase): ProgressDao = db.progressDao()

    @Provides
    fun provideSessionDao(db: SofiBookDatabase): SessionDao = db.sessionDao()

    @Provides
    fun provideAchievementDao(db: SofiBookDatabase): AchievementDao = db.achievementDao()

    @Provides
    fun provideDownloadDao(db: SofiBookDatabase): DownloadDao = db.downloadDao()

    @Provides
    fun provideUserStatsDao(db: SofiBookDatabase): UserStatsDao = db.userStatsDao()
}
