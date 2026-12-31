package com.sofi.book.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
        DashboardCacheEntity::class,
    ],
    version = 4,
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

    abstract fun dashboardCacheDao(): DashboardCacheDao
}

/**
 * v4: metadatos bibliográficos, calificación/estado y caché de detalle en
 * `books` para poder abrir la ficha sin conexión.
 */
val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `books` ADD COLUMN `publisher` TEXT")
        db.execSQL("ALTER TABLE `books` ADD COLUMN `publishedYear` INTEGER")
        db.execSQL("ALTER TABLE `books` ADD COLUMN `language` TEXT")
        db.execSQL("ALTER TABLE `books` ADD COLUMN `isbn10` TEXT")
        db.execSQL("ALTER TABLE `books` ADD COLUMN `isbn13` TEXT")
        db.execSQL("ALTER TABLE `books` ADD COLUMN `pageCount` INTEGER")
        db.execSQL("ALTER TABLE `books` ADD COLUMN `genres` TEXT")
        db.execSQL("ALTER TABLE `books` ADD COLUMN `tags` TEXT")
        db.execSQL("ALTER TABLE `books` ADD COLUMN `rating` REAL")
        db.execSQL("ALTER TABLE `books` ADD COLUMN `readStatus` TEXT")
        db.execSQL("ALTER TABLE `books` ADD COLUMN `detailCachedAt` INTEGER")
    }
}

/**
 * v3: icono y número de libros en `libraries` (chips de la biblioteca).
 */
val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `libraries` ADD COLUMN `icon` TEXT")
        db.execSQL("ALTER TABLE `libraries` ADD COLUMN `bookCount` INTEGER")
    }
}

/**
 * v2: tabla `dashboard_cache` para pintar Inicio sin conexión.
 * No se usa `fallbackToDestructiveMigration` para no perder descargas,
 * progreso ni sesiones pendientes en instalaciones existentes.
 */
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `dashboard_cache` (" +
                "`id` INTEGER NOT NULL, " +
                "`payload` TEXT NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
    }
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
    ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()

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

    @Provides
    fun provideDashboardCacheDao(db: SofiBookDatabase): DashboardCacheDao = db.dashboardCacheDao()
}
