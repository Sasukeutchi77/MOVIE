package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineDao {
    // Offline Downloads
    @Query("SELECT * FROM offline_downloads ORDER BY createdAtMillis DESC")
    fun observeAllDownloads(): Flow<List<OfflineDownloadEntity>>

    @Query("SELECT * FROM offline_downloads WHERE downloadKey = :downloadKey LIMIT 1")
    suspend fun getDownload(downloadKey: String): OfflineDownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(entity: OfflineDownloadEntity)

    @Query("DELETE FROM offline_downloads WHERE downloadKey = :downloadKey")
    suspend fun deleteDownload(downloadKey: String)

    @Query("UPDATE offline_downloads SET status = 'PAUSED' WHERE status IN ('DOWNLOADING', 'QUEUED')")
    suspend fun markInterruptedDownloadsPaused()

    // Offline Catalog Cache
    @Query("SELECT * FROM cached_catalog ORDER BY featured DESC, rating DESC")
    fun observeCachedCatalog(): Flow<List<CachedCatalogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCatalogItems(items: List<CachedCatalogEntity>)

    // Local User Account
    @Query("SELECT * FROM local_users WHERE userId = :userId LIMIT 1")
    fun observeUser(userId: String): Flow<LocalUserEntity?>

    @Query("SELECT * FROM local_users WHERE userId = :userId LIMIT 1")
    suspend fun getUser(userId: String): LocalUserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: LocalUserEntity)

    // Sub-Profiles
    @Query("SELECT * FROM viewer_profiles WHERE userId = :userId ORDER BY createdAtMillis ASC")
    fun observeProfiles(userId: String): Flow<List<ViewerProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: ViewerProfileEntity)

    @Query("DELETE FROM viewer_profiles WHERE id = :profileId")
    suspend fun deleteProfile(profileId: String)

    // Watch History
    @Query("SELECT * FROM watch_history WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeWatchHistory(userId: String): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getWatchHistoryEntry(mediaId: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchHistory(entry: WatchHistoryEntity)

    // Watchlist
    @Query("SELECT * FROM watchlist WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeWatchlist(userId: String): Flow<List<WatchlistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchlist(entry: WatchlistEntity)

    @Query("DELETE FROM watchlist WHERE mediaId = :mediaId")
    suspend fun deleteWatchlist(mediaId: String)

    // Cinema Studio Publications
    @Query("SELECT * FROM published_media ORDER BY createdAtMillis DESC")
    fun observePublishedMedia(): Flow<List<PublishedMediaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPublishedMedia(entity: PublishedMediaEntity)

    @Query("DELETE FROM published_media WHERE id = :mediaId")
    suspend fun deletePublishedMedia(mediaId: String)

    @Query("UPDATE published_media SET viewsCount = viewsCount + 1 WHERE id = :mediaId")
    suspend fun incrementPublishedViews(mediaId: String)

    @Query("UPDATE published_media SET downloadsCount = downloadsCount + 1 WHERE id = :mediaId")
    suspend fun incrementPublishedDownloads(mediaId: String)

    // Media Reviews
    @Query("SELECT * FROM media_reviews ORDER BY createdAtMillis DESC")
    fun observeAllReviews(): Flow<List<MediaReviewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReview(review: MediaReviewEntity)

    @Query("DELETE FROM media_reviews WHERE id = :reviewId")
    suspend fun deleteReview(reviewId: String)

    // Upcoming Reminders
    @Query("SELECT * FROM upcoming_reminders ORDER BY createdAtMillis DESC")
    fun observeUpcomingReminders(): Flow<List<UpcomingReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: UpcomingReminderEntity)

    @Query("DELETE FROM upcoming_reminders WHERE releaseId = :releaseId")
    suspend fun deleteReminder(releaseId: String)
}
