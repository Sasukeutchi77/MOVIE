package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        OfflineDownloadEntity::class,
        CachedCatalogEntity::class,
        LocalUserEntity::class,
        ViewerProfileEntity::class,
        WatchHistoryEntity::class,
        WatchlistEntity::class,
        PublishedMediaEntity::class,
        MediaReviewEntity::class,
        UpcomingReminderEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class FasoCinemaDatabase : RoomDatabase() {
    abstract fun offlineDao(): OfflineDao

    companion object {
        @Volatile
        private var INSTANCE: FasoCinemaDatabase? = null

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE offline_downloads ADD COLUMN qualityLabel TEXT NOT NULL DEFAULT 'STANDARD'")
                db.execSQL("ALTER TABLE local_users ADD COLUMN downloadQuality TEXT NOT NULL DEFAULT 'STANDARD'")
                db.execSQL("ALTER TABLE local_users ADD COLUMN wifiOnlyDownloads INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS media_reviews (
                        id TEXT NOT NULL PRIMARY KEY,
                        mediaId TEXT NOT NULL,
                        authorName TEXT NOT NULL,
                        ratingStars INTEGER NOT NULL,
                        comment TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS upcoming_reminders (
                        releaseId TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        releaseDateLabel TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_catalog ADD COLUMN collectionTag TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cached_catalog ADD COLUMN mangaChaptersJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE published_media ADD COLUMN collectionTag TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE published_media ADD COLUMN mangaChaptersJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        fun getInstance(context: Context): FasoCinemaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FasoCinemaDatabase::class.java,
                    "faso_cinema_local_v2.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
