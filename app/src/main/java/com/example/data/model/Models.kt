package com.example.data.model

import com.example.data.remote.MuxMediaHelper
import kotlinx.serialization.Serializable

enum class AccountRole(val label: String, val subtitle: String) {
    NORMAL("Compte Normal", "Regardez et téléchargez films, séries et mangas gratuitement"),
    CINEMA("Compte Cinéma", "Hébergez sur Mux et publiez vos films, séries et mangas sur Faso.cinema");

    companion object {
        fun fromRaw(raw: String?): AccountRole =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class DownloadQuality(
    val label: String,
    val resolutionTag: String,
    val description: String
) {
    ECO("Éco (480p)", "480p", "Économise ~55% d'espace"),
    STANDARD("Standard (720p)", "720p", "Équilibre qualité / taille"),
    HD("Full HD (1080p)", "1080p", "Qualité cinéma optimale");

    companion object {
        fun fromRaw(raw: String?): DownloadQuality {
            val cleaned = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.name.equals(cleaned, ignoreCase = true) ||
                    it.resolutionTag.equals(cleaned, ignoreCase = true)
            } ?: STANDARD
        }
    }
}

@Serializable
data class VideoVariant(
    val quality: String = "720p",
    val url: String = "",
    val estimatedSizeMb: Long = 0L,
    val format: String = "MP4"
) {
    fun qualityEnum(): DownloadQuality = DownloadQuality.fromRaw(quality)

    fun toMap(): Map<String, Any> = mapOf(
        "quality" to quality,
        "url" to url,
        "estimatedSizeMb" to estimatedSizeMb,
        "format" to format
    )

    companion object {
        fun fromMap(map: Map<*, *>): VideoVariant = VideoVariant(
            quality = map["quality"] as? String ?: "720p",
            url = map["url"] as? String ?: "",
            estimatedSizeMb = (map["estimatedSizeMb"] as? Number)?.toLong() ?: 0L,
            format = map["format"] as? String ?: "MP4"
        )
    }
}

enum class MediaSection(val label: String, val categories: List<String>) {
    FILMS(
        "Films",
        listOf("Tous", "Comédie", "Horreur", "Drame", "Action", "Science-Fiction", "Thriller", "Documentaire")
    ),
    SERIES(
        "Séries",
        listOf("Tous", "Drame", "Thriller", "Comédie", "Action", "Policier", "Fantastique", "Historique")
    ),
    MANGA(
        "Manga & Animé",
        listOf("Tous", "Shonen", "Seinen", "Action", "Fantaisie", "Aventure", "Sci-Fi", "Isekai")
    );

    companion object {
        fun fromRaw(raw: String?): MediaSection =
            entries.firstOrNull { it.name == raw } ?: FILMS
    }
}

data class MediaEpisode(
    val number: Int = 1,
    val title: String = "",
    val durationMinutes: Int = 24,
    val videoUrl: String = "",
    val seasonNumber: Int = 1,
    val variants: List<VideoVariant> = emptyList(),
    val introStartSec: Int = 0,
    val introEndSec: Int = 0
) {
    val uniqueEpisodeKey: String
        get() = "S${seasonNumber}E${number}"

    fun toMap(): Map<String, Any> = mapOf(
        "number" to number,
        "seasonNumber" to seasonNumber,
        "title" to title,
        "durationMinutes" to durationMinutes,
        "videoUrl" to videoUrl,
        "variants" to variants.map { it.toMap() },
        "introStartSec" to introStartSec,
        "introEndSec" to introEndSec
    )

    companion object {
        fun fromMap(map: Map<*, *>): MediaEpisode {
            val rawVariants = (map["variants"] as? List<*>)
                ?.mapNotNull { entry ->
                    when (entry) {
                        is VideoVariant -> entry
                        is Map<*, *> -> VideoVariant.fromMap(entry)
                        else -> null
                    }
                } ?: emptyList()

            return MediaEpisode(
                number = (map["number"] as? Number)?.toInt() ?: 1,
                seasonNumber = (map["seasonNumber"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1,
                title = map["title"] as? String ?: "Épisode 1",
                durationMinutes = (map["durationMinutes"] as? Number)?.toInt() ?: 24,
                videoUrl = map["videoUrl"] as? String ?: "",
                variants = rawVariants,
                introStartSec = (map["introStartSec"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
                introEndSec = (map["introEndSec"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
            )
        }
    }
}

@Serializable
data class MangaPage(
    val pageNumber: Int,
    val imageUrl: String,
    val caption: String,
    val sceneTitle: String
)

@Serializable
data class MangaChapter(
    val number: Int,
    val title: String,
    val pages: List<MangaPage>
)

data class CatalogMedia(
    val id: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val visibility: String = "PUBLIC",
    val title: String = "",
    val synopsis: String = "",
    val section: String = MediaSection.FILMS.name,
    val category: String = "Drame",
    val genres: List<String> = emptyList(),
    val releaseYear: Long = 2026L,
    val durationMinutes: Long = 90L,
    val maturityRating: String = "+12",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val videoUrl: String = "",
    val trailerUrl: String = "",
    val rating: Double = 8.5,
    val viewsCount: Long = 0L,
    val downloadsCount: Long = 0L,
    val featured: Boolean = false,
    val variants: List<VideoVariant> = emptyList(),
    val episodes: List<Map<String, Any>> = emptyList(),
    val mangaChapters: List<MangaChapter> = emptyList(),
    val bundledOnly: Boolean = false,
    val collectionTag: String = ""
) {
    fun sectionEnum(): MediaSection = MediaSection.fromRaw(section)

    fun parsedEpisodes(): List<MediaEpisode> {
        val parsed = episodes
            .map { MediaEpisode.fromMap(it) }
            .sortedWith(compareBy<MediaEpisode> { it.seasonNumber }.thenBy { it.number })
        return if (parsed.isNotEmpty()) parsed else listOf(
            MediaEpisode(
                number = 1,
                seasonNumber = 1,
                title = if (sectionEnum() == MediaSection.FILMS) title else "Épisode 1",
                durationMinutes = durationMinutes.toInt().coerceAtLeast(1),
                videoUrl = videoUrl,
                variants = variants
            )
        )
    }

    fun seasons(): List<Int> {
        val distinct = parsedEpisodes().map { it.seasonNumber }.distinct().sorted()
        return if (distinct.isNotEmpty()) distinct else listOf(1)
    }

    fun episodesForSeason(seasonNumber: Int): List<MediaEpisode> {
        val matching = parsedEpisodes().filter { it.seasonNumber == seasonNumber }
        return if (matching.isNotEmpty()) matching else parsedEpisodes()
    }

    fun variantsFor(episode: MediaEpisode? = null): List<VideoVariant> {
        val targetEpisode = episode ?: parsedEpisodes().firstOrNull()
        val explicit = targetEpisode?.variants?.takeIf { it.isNotEmpty() } ?: variants
        val rawUrl = targetEpisode?.videoUrl?.ifBlank { videoUrl } ?: videoUrl
        val duration = (targetEpisode?.durationMinutes ?: durationMinutes.toInt()).coerceAtLeast(1)
        return MuxMediaHelper.buildQualityVariants(
            rawUrl = rawUrl,
            durationMinutes = duration,
            explicitVariants = explicit
        )
    }
}

data class UpcomingRelease(
    val id: String,
    val title: String,
    val synopsis: String,
    val section: MediaSection,
    val category: String,
    val releaseDateLabel: String,
    val studioName: String,
    val posterUrl: String,
    val trailerUrl: String
)

data class MediaReview(
    val id: String,
    val mediaId: String,
    val authorName: String,
    val ratingStars: Int,
    val comment: String,
    val createdAtMillis: Long
)

data class UserAccount(
    val id: String = "local_user",
    val userId: String = "local_user",
    val displayName: String = "Cinéphile Faso",
    val email: String = "compte@faso.cinema",
    val accountRole: String = AccountRole.NORMAL.name,
    val cinemaName: String = "Ciné Faso",
    val favoriteGenres: List<String> = listOf("Drame", "Action", "Shonen"),
    val downloadQuality: String = DownloadQuality.STANDARD.name,
    val wifiOnlyDownloads: Boolean = false
) {
    fun roleEnum(): AccountRole = AccountRole.fromRaw(accountRole)
    fun downloadQualityEnum(): DownloadQuality = DownloadQuality.fromRaw(downloadQuality)
}

data class ViewerProfile(
    val id: String = "",
    val userId: String = "local_user",
    val name: String = "",
    val kidsProfile: Boolean = false,
    val avatarColorHex: String = "#E50914",
    val pinCode: String = ""
)

data class WatchHistoryEntry(
    val id: String = "",
    val userId: String = "local_user",
    val mediaId: String = "",
    val title: String = "",
    val section: String = MediaSection.FILMS.name,
    val category: String = "",
    val genres: List<String> = emptyList(),
    val progressSeconds: Long = 0L,
    val durationSeconds: Long = 0L,
    val liked: Boolean = false,
    val episodeNumber: Long = 1L,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationSeconds > 0L) {
            (progressSeconds.toFloat() / durationSeconds.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

data class WatchlistEntry(
    val id: String = "",
    val userId: String = "local_user",
    val mediaId: String = "",
    val title: String = "",
    val section: String = MediaSection.FILMS.name
)

data class RecommendedMedia(
    val media: CatalogMedia,
    val matchPercent: Int,
    val reason: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
