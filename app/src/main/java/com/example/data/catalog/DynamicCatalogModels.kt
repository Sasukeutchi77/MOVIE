package com.example.data.catalog

import com.example.data.model.CatalogMedia
import com.example.data.model.MangaChapter
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaSection
import com.example.data.model.UpcomingRelease
import com.example.data.model.VideoVariant
import kotlinx.serialization.Serializable

@Serializable
data class CatalogFeedDto(
    val catalogVersion: Int = 1,
    val sourceName: String = "Faso.cinema Catalogue",
    val updatedAt: String = "",
    val items: List<CatalogMediaDto> = emptyList(),
    val upcomingReleases: List<UpcomingReleaseDto> = emptyList()
)

@Serializable
data class CatalogMediaDto(
    val id: String = "",
    val creatorId: String = "studio_ouaga_official",
    val creatorName: String = "Ciné Faso Studios",
    val title: String,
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
    val seasons: List<CatalogSeasonDto> = emptyList(),
    val episodes: List<CatalogEpisodeDto> = emptyList(),
    val mangaChapters: List<MangaChapter> = emptyList(),
    val collectionTag: String = ""
)

@Serializable
data class CatalogSeasonDto(
    val seasonNumber: Int = 1,
    val title: String = "Saison 1",
    val episodes: List<CatalogEpisodeDto> = emptyList()
)

@Serializable
data class CatalogEpisodeDto(
    val number: Int = 1,
    val seasonNumber: Int = 1,
    val title: String = "Épisode 1",
    val durationMinutes: Int = 24,
    val videoUrl: String = "",
    val variants: List<VideoVariant> = emptyList(),
    val introStartSec: Int = 0,
    val introEndSec: Int = 0
)

@Serializable
data class UpcomingReleaseDto(
    val id: String,
    val title: String,
    val synopsis: String = "",
    val section: String = MediaSection.FILMS.name,
    val category: String = "Drame",
    val releaseDateLabel: String = "Bientôt",
    val studioName: String = "Ciné Faso Studios",
    val posterUrl: String = "",
    val trailerUrl: String = ""
)

fun CatalogMediaDto.toDomain(bundledOnly: Boolean = false): CatalogMedia {
    val flattenedEpisodes: List<MediaEpisode> = if (seasons.isNotEmpty()) {
        seasons.flatMap { season ->
            season.episodes.map { ep ->
                MediaEpisode(
                    number = ep.number,
                    seasonNumber = if (ep.seasonNumber > 1) ep.seasonNumber else season.seasonNumber,
                    title = ep.title,
                    durationMinutes = ep.durationMinutes,
                    videoUrl = ep.videoUrl.ifBlank { ep.variants.firstOrNull()?.url.orEmpty() }.ifBlank { videoUrl },
                    variants = ep.variants,
                    introStartSec = ep.introStartSec,
                    introEndSec = ep.introEndSec
                )
            }
        }
    } else {
        episodes.map { ep ->
            MediaEpisode(
                number = ep.number,
                seasonNumber = ep.seasonNumber.coerceAtLeast(1),
                title = ep.title,
                durationMinutes = ep.durationMinutes,
                videoUrl = ep.videoUrl.ifBlank { ep.variants.firstOrNull()?.url.orEmpty() }.ifBlank { videoUrl },
                variants = ep.variants,
                introStartSec = ep.introStartSec,
                introEndSec = ep.introEndSec
            )
        }
    }

    val primaryStream = videoUrl.ifBlank {
        variants.firstOrNull()?.url.orEmpty()
    }.ifBlank {
        flattenedEpisodes.firstOrNull()?.videoUrl.orEmpty()
    }

    return CatalogMedia(
        id = id.ifBlank { "media_${title.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(24)}" },
        creatorId = creatorId,
        creatorName = creatorName,
        title = title,
        synopsis = synopsis,
        section = MediaSection.fromRaw(section).name,
        category = category,
        genres = genres.ifEmpty { listOf(category) },
        releaseYear = releaseYear,
        durationMinutes = durationMinutes,
        maturityRating = maturityRating,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl.ifBlank { posterUrl },
        videoUrl = primaryStream,
        trailerUrl = trailerUrl.ifBlank { primaryStream },
        rating = rating,
        viewsCount = viewsCount,
        downloadsCount = downloadsCount,
        featured = featured,
        variants = variants,
        episodes = flattenedEpisodes.map { it.toMap() },
        mangaChapters = mangaChapters,
        bundledOnly = bundledOnly,
        collectionTag = collectionTag
    )
}

fun UpcomingReleaseDto.toDomain(): UpcomingRelease = UpcomingRelease(
    id = id,
    title = title,
    synopsis = synopsis,
    section = MediaSection.fromRaw(section),
    category = category,
    releaseDateLabel = releaseDateLabel,
    studioName = studioName,
    posterUrl = posterUrl,
    trailerUrl = trailerUrl
)
