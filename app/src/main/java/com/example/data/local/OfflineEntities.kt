package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.File
import java.util.Locale

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED
}

@Entity(tableName = "offline_downloads")
data class OfflineDownloadEntity(
    @PrimaryKey val downloadKey: String, // "$mediaId:$episodeNumber" or "manga:$mediaId:$chapterNumber"
    val mediaId: String,
    val episodeNumber: Int,
    val episodeTitle: String,
    val mediaTitle: String,
    val section: String,
    val category: String,
    val posterUrl: String,
    val localFilePath: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val status: String,
    val durationMinutes: Int,
    val qualityLabel: String = "STANDARD",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val progressPercent: Int
        get() = if (totalBytes > 0L) {
            ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
        } else if (status == DownloadStatus.COMPLETED.name) 100 else 0

    val sizeMbLabel: String
        get() {
            val bytes = if (downloadedBytes > 0L) downloadedBytes else totalBytes
            val mb = bytes / (1024.0 * 1024.0)
            return String.format(Locale.FRANCE, "%.1f Mo", mb)
        }

    val downloadedMbLabel: String
        get() = String.format(Locale.FRANCE, "%.1f Mo", downloadedBytes / (1024.0 * 1024.0))

    val totalMbLabel: String
        get() = String.format(Locale.FRANCE, "%.1f Mo", totalBytes / (1024.0 * 1024.0))

    val isMangaChapterDownload: Boolean
        get() = downloadKey.startsWith("manga:") || qualityLabel.equals("SCANS", ignoreCase = true)

    fun isPlayableOfflineVideoFile(): Boolean {
        if (status != DownloadStatus.COMPLETED.name || isMangaChapterDownload) return false
        val target = File(localFilePath)
        return target.exists() && target.isFile && target.length() > 0L
    }
}

@Entity(tableName = "cached_catalog")
data class CachedCatalogEntity(
    @PrimaryKey val id: String,
    val creatorId: String,
    val creatorName: String,
    val title: String,
    val synopsis: String,
    val section: String,
    val category: String,
    val genresCsv: String,
    val releaseYear: Long,
    val durationMinutes: Long,
    val maturityRating: String,
    val posterUrl: String,
    val backdropUrl: String,
    val videoUrl: String,
    val requiredPlan: String,
    val rating: Double,
    val featured: Boolean,
    val episodesJson: String,
    val collectionTag: String = "",
    val mangaChaptersJson: String = "[]",
    val cachedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_users")
data class LocalUserEntity(
    @PrimaryKey val userId: String = "local_user",
    val displayName: String,
    val accountRole: String,
    val cinemaName: String,
    val subscriptionPlan: String,
    val subscriptionStatus: String,
    val paymentMethod: String,
    val favoriteGenresCsv: String,
    val subscriptionRenewsAtMillis: Long,
    val downloadQuality: String = "STANDARD",
    val wifiOnlyDownloads: Boolean = false
)

@Entity(tableName = "viewer_profiles")
data class ViewerProfileEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val kidsProfile: Boolean,
    val avatarColorHex: String,
    val pinCode: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val mediaId: String,
    val userId: String,
    val title: String,
    val section: String,
    val category: String,
    val genresCsv: String,
    val progressSeconds: Long,
    val durationSeconds: Long,
    val liked: Boolean,
    val episodeNumber: Long,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey val mediaId: String,
    val userId: String,
    val title: String,
    val section: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "published_media")
data class PublishedMediaEntity(
    @PrimaryKey val id: String,
    val creatorId: String,
    val creatorName: String,
    val title: String,
    val synopsis: String,
    val section: String,
    val category: String,
    val genresCsv: String,
    val releaseYear: Long,
    val durationMinutes: Long,
    val maturityRating: String,
    val posterUrl: String,
    val backdropUrl: String,
    val videoUrl: String,
    val requiredPlan: String,
    val rating: Double,
    val viewsCount: Long,
    val downloadsCount: Long,
    val featured: Boolean,
    val episodesJson: String,
    val collectionTag: String = "",
    val mangaChaptersJson: String = "[]",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "media_reviews")
data class MediaReviewEntity(
    @PrimaryKey val id: String,
    val mediaId: String,
    val authorName: String,
    val ratingStars: Int,
    val comment: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "upcoming_reminders")
data class UpcomingReminderEntity(
    @PrimaryKey val releaseId: String,
    val title: String,
    val releaseDateLabel: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
