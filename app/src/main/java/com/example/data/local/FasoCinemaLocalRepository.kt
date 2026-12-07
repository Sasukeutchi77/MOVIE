package com.example.data.local

import com.example.data.model.AccountRole
import com.example.data.model.CatalogMedia
import com.example.data.model.DownloadQuality
import com.example.data.model.MangaChapter
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaReview
import com.example.data.model.UpcomingRelease
import com.example.data.model.UserAccount
import com.example.data.model.VideoVariant
import com.example.data.model.ViewerProfile
import com.example.data.model.WatchHistoryEntry
import com.example.data.model.WatchlistEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
private data class LocalEpisodeDto(
    val number: Int,
    val seasonNumber: Int = 1,
    val title: String,
    val durationMinutes: Int,
    val videoUrl: String,
    val variants: List<VideoVariant> = emptyList(),
    val introStartSec: Int = 0,
    val introEndSec: Int = 0
)

class FasoCinemaLocalRepository(
    private val dao: OfflineDao
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val localUid = "local_user"

    fun observeUserAccount(): Flow<UserAccount?> =
        dao.observeUser(localUid).map { entity ->
            entity?.let {
                UserAccount(
                    id = it.userId,
                    userId = it.userId,
                    displayName = it.displayName,
                    email = "Espace gratuit Faso.cinema",
                    accountRole = it.accountRole,
                    cinemaName = it.cinemaName,
                    favoriteGenres = it.favoriteGenresCsv.split(",").map { g -> g.trim() }.filter { g -> g.isNotEmpty() },
                    downloadQuality = it.downloadQuality,
                    wifiOnlyDownloads = it.wifiOnlyDownloads
                )
            }
        }

    suspend fun ensureInitialized() {
        val existing = dao.getUser(localUid)
        if (existing == null) {
            dao.upsertUser(
                LocalUserEntity(
                    userId = localUid,
                    displayName = "Cinéphile Faso",
                    accountRole = AccountRole.NORMAL.name,
                    cinemaName = "Ciné Faso",
                    subscriptionPlan = "FREE",
                    subscriptionStatus = "ACTIVE",
                    paymentMethod = "NONE",
                    favoriteGenresCsv = "Drame,Action,Shonen",
                    subscriptionRenewsAtMillis = 0L,
                    downloadQuality = DownloadQuality.STANDARD.name,
                    wifiOnlyDownloads = false
                )
            )
            dao.upsertProfile(
                ViewerProfileEntity(
                    id = "principal",
                    userId = localUid,
                    name = "Principal",
                    kidsProfile = false,
                    avatarColorHex = "#E50914",
                    pinCode = ""
                )
            )
        }
    }

    suspend fun updateDisplayName(name: String) {
        val current = dao.getUser(localUid) ?: return
        val clean = name.trim().ifBlank { "Cinéphile Faso" }.take(60)
        dao.upsertUser(current.copy(displayName = clean))
    }

    suspend fun updateDownloadPreferences(quality: DownloadQuality, wifiOnly: Boolean) {
        val current = dao.getUser(localUid) ?: return
        dao.upsertUser(
            current.copy(
                downloadQuality = quality.name,
                wifiOnlyDownloads = wifiOnly
            )
        )
    }

    suspend fun updateAccountRole(role: AccountRole, cinemaName: String) {
        val current = dao.getUser(localUid) ?: return
        dao.upsertUser(
            current.copy(
                accountRole = role.name,
                cinemaName = cinemaName.trim().ifBlank { current.cinemaName }.take(80)
            )
        )
    }

    suspend fun updateFavoriteGenres(genres: List<String>) {
        val current = dao.getUser(localUid) ?: return
        dao.upsertUser(current.copy(favoriteGenresCsv = genres.take(10).joinToString(",")))
    }

    fun observeProfiles(): Flow<List<ViewerProfile>> =
        dao.observeProfiles(localUid).map { list ->
            list.map {
                ViewerProfile(
                    id = it.id,
                    userId = it.userId,
                    name = it.name,
                    kidsProfile = it.kidsProfile,
                    avatarColorHex = it.avatarColorHex,
                    pinCode = it.pinCode
                )
            }
        }

    suspend fun saveProfile(
        profileId: String?,
        name: String,
        kidsProfile: Boolean,
        avatarColorHex: String,
        pinCode: String
    ) {
        val id = profileId?.takeIf { it.isNotBlank() } ?: "prof_${UUID.randomUUID().toString().take(8)}"
        dao.upsertProfile(
            ViewerProfileEntity(
                id = id,
                userId = localUid,
                name = name.trim().take(30),
                kidsProfile = kidsProfile,
                avatarColorHex = avatarColorHex,
                pinCode = pinCode.trim().take(8)
            )
        )
    }

    suspend fun deleteProfile(profileId: String) {
        dao.deleteProfile(profileId)
    }

    fun observeWatchHistory(): Flow<List<WatchHistoryEntry>> =
        dao.observeWatchHistory(localUid).map { list ->
            list.map {
                WatchHistoryEntry(
                    id = it.mediaId,
                    userId = it.userId,
                    mediaId = it.mediaId,
                    title = it.title,
                    section = it.section,
                    category = it.category,
                    genres = it.genresCsv.split(",").map { g -> g.trim() }.filter { g -> g.isNotEmpty() },
                    progressSeconds = it.progressSeconds,
                    durationSeconds = it.durationSeconds,
                    liked = it.liked,
                    episodeNumber = it.episodeNumber,
                    updatedAtMillis = it.updatedAtMillis
                )
            }
        }

    suspend fun recordWatchProgress(
        media: CatalogMedia,
        episodeNumber: Int,
        progressSeconds: Long,
        durationSeconds: Long,
        likedOverride: Boolean? = null
    ) {
        val existing = dao.getWatchHistoryEntry(media.id)
        dao.upsertWatchHistory(
            WatchHistoryEntity(
                mediaId = media.id,
                userId = localUid,
                title = media.title.take(120),
                section = media.sectionEnum().name,
                category = media.category.ifBlank { "Drame" }.take(50),
                genresCsv = media.genres.take(8).joinToString(","),
                progressSeconds = progressSeconds.coerceIn(0L, 86400L),
                durationSeconds = durationSeconds.coerceIn(1L, 86400L),
                liked = likedOverride ?: existing?.liked ?: false,
                episodeNumber = episodeNumber.coerceIn(1, 5000).toLong(),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun observeWatchlist(): Flow<List<WatchlistEntry>> =
        dao.observeWatchlist(localUid).map { list ->
            list.map {
                WatchlistEntry(
                    id = it.mediaId,
                    userId = it.userId,
                    mediaId = it.mediaId,
                    title = it.title,
                    section = it.section
                )
            }
        }

    suspend fun toggleWatchlist(media: CatalogMedia, isCurrentlySaved: Boolean) {
        if (isCurrentlySaved) {
            dao.deleteWatchlist(media.id)
        } else {
            dao.upsertWatchlist(
                WatchlistEntity(
                    mediaId = media.id,
                    userId = localUid,
                    title = media.title.take(120),
                    section = media.sectionEnum().name
                )
            )
        }
    }

    fun observePublishedCatalog(): Flow<List<CatalogMedia>> =
        dao.observePublishedMedia().map { list ->
            list.map { entity ->
                val episodes = try {
                    json.decodeFromString<List<LocalEpisodeDto>>(entity.episodesJson).map { ep ->
                        MediaEpisode(
                            number = ep.number,
                            seasonNumber = ep.seasonNumber,
                            title = ep.title,
                            durationMinutes = ep.durationMinutes,
                            videoUrl = ep.videoUrl,
                            variants = ep.variants,
                            introStartSec = ep.introStartSec,
                            introEndSec = ep.introEndSec
                        ).toMap()
                    }
                } catch (_: Exception) {
                    emptyList()
                }
                val chapters = try {
                    json.decodeFromString<List<MangaChapter>>(entity.mangaChaptersJson)
                } catch (_: Exception) {
                    emptyList()
                }
                CatalogMedia(
                    id = entity.id,
                    creatorId = entity.creatorId,
                    creatorName = entity.creatorName,
                    title = entity.title,
                    synopsis = entity.synopsis,
                    section = entity.section,
                    category = entity.category,
                    genres = entity.genresCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    releaseYear = entity.releaseYear,
                    durationMinutes = entity.durationMinutes,
                    maturityRating = entity.maturityRating,
                    posterUrl = entity.posterUrl,
                    backdropUrl = entity.backdropUrl,
                    videoUrl = entity.videoUrl,
                    trailerUrl = entity.videoUrl,
                    rating = entity.rating,
                    viewsCount = entity.viewsCount,
                    downloadsCount = entity.downloadsCount,
                    featured = entity.featured,
                    variants = jsonToVariantsOrEmpty(episodes),
                    episodes = episodes,
                    mangaChapters = chapters,
                    bundledOnly = false,
                    collectionTag = entity.collectionTag
                )
            }
        }

    private fun jsonToVariantsOrEmpty(episodes: List<Map<String, Any>>): List<VideoVariant> {
        val first = episodes.firstOrNull() ?: return emptyList()
        return MediaEpisode.fromMap(first).variants
    }

    suspend fun publishCatalogMedia(media: CatalogMedia): String {
        val docId = media.id.takeIf { it.isNotBlank() }
            ?: "pub_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val epDtos = media.parsedEpisodes().map {
            LocalEpisodeDto(
                number = it.number,
                seasonNumber = it.seasonNumber,
                title = it.title,
                durationMinutes = it.durationMinutes,
                videoUrl = it.videoUrl,
                variants = it.variants.ifEmpty { media.variants },
                introStartSec = it.introStartSec,
                introEndSec = it.introEndSec
            )
        }
        dao.upsertPublishedMedia(
            PublishedMediaEntity(
                id = docId,
                creatorId = media.creatorId.ifBlank { localUid },
                creatorName = media.creatorName.ifBlank { "Studio Faso" }.take(80),
                title = media.title.trim().take(120),
                synopsis = media.synopsis.trim().take(1200),
                section = media.sectionEnum().name,
                category = media.category.ifBlank { "Drame" }.take(50),
                genresCsv = (media.genres.ifEmpty { listOf(media.category) }).take(8).joinToString(","),
                releaseYear = media.releaseYear.coerceIn(1950L, 2035L),
                durationMinutes = media.durationMinutes.coerceIn(1L, 600L),
                maturityRating = media.maturityRating.ifBlank { "+12" },
                posterUrl = media.posterUrl.take(500),
                backdropUrl = media.backdropUrl.take(500),
                videoUrl = media.videoUrl.trim().take(500),
                requiredPlan = "FREE",
                rating = media.rating.coerceIn(0.0, 10.0),
                viewsCount = media.viewsCount,
                downloadsCount = media.downloadsCount,
                featured = media.featured,
                episodesJson = json.encodeToString(epDtos),
                collectionTag = media.collectionTag.take(60),
                mangaChaptersJson = json.encodeToString(media.mangaChapters)
            )
        )
        return docId
    }

    suspend fun deletePublishedMedia(mediaId: String) {
        dao.deletePublishedMedia(mediaId)
    }

    suspend fun incrementViews(mediaId: String) {
        dao.incrementPublishedViews(mediaId)
    }

    suspend fun incrementDownloads(mediaId: String) {
        dao.incrementPublishedDownloads(mediaId)
    }

    fun observeAllReviews(): Flow<List<MediaReview>> =
        dao.observeAllReviews().map { list ->
            list.map {
                MediaReview(
                    id = it.id,
                    mediaId = it.mediaId,
                    authorName = it.authorName,
                    ratingStars = it.ratingStars,
                    comment = it.comment,
                    createdAtMillis = it.createdAtMillis
                )
            }
        }

    suspend fun submitReview(mediaId: String, authorName: String, ratingStars: Int, comment: String) {
        val reviewId = "rev_${UUID.randomUUID().toString().take(10)}"
        dao.upsertReview(
            MediaReviewEntity(
                id = reviewId,
                mediaId = mediaId,
                authorName = authorName.trim().ifBlank { "Spectateur Faso" }.take(40),
                ratingStars = ratingStars.coerceIn(1, 5),
                comment = comment.trim().take(400),
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteReview(reviewId: String) {
        dao.deleteReview(reviewId)
    }

    fun observeReminderIds(): Flow<Set<String>> =
        dao.observeUpcomingReminders().map { list -> list.map { it.releaseId }.toSet() }

    suspend fun toggleReminder(release: UpcomingRelease, isCurrentlyActive: Boolean): Boolean {
        return if (isCurrentlyActive) {
            dao.deleteReminder(release.id)
            false
        } else {
            dao.upsertReminder(
                UpcomingReminderEntity(
                    releaseId = release.id,
                    title = release.title,
                    releaseDateLabel = release.releaseDateLabel
                )
            )
            true
        }
    }
}
