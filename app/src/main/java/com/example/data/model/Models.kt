package com.example.data.model

enum class AccountRole(val label: String, val subtitle: String) {
    NORMAL("Compte Normal", "Regardez et téléchargez films, séries et mangas"),
    CINEMA("Compte Cinéma", "Publiez vos films, séries et mangas sur Faso.cinema");

    companion object {
        fun fromRaw(raw: String?): AccountRole =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class SubscriptionPlan(
    val title: String,
    val priceLabel: String,
    val qualityLabel: String,
    val maxDownloads: Int,
    val maxProfiles: Int,
    val level: Int
) {
    FREE("Découverte", "0 FCFA / mois", "SD • 3 Hors-ligne", 3, 2, 0),
    ESSENTIAL("Essentiel", "2 500 FCFA / mois", "Full HD • 15 Hors-ligne", 15, 3, 1),
    VIP("Faso VIP", "5 000 FCFA / mois", "4K UHD • Hors-ligne illimité", 999, 4, 2);

    fun canAccess(required: SubscriptionPlan): Boolean = level >= required.level

    companion object {
        fun fromRaw(raw: String?): SubscriptionPlan =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class PaymentMethod(val label: String) {
    NONE("Aucun"),
    ORANGE_MONEY("Orange Money"),
    MOOV_MONEY("Moov Money"),
    CARD("Carte Bancaire");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class DownloadQuality(val label: String, val description: String) {
    ECO("Éco (480p)", "Économise ~50% d'espace"),
    STANDARD("Standard (720p)", "Équilibre qualité / taille"),
    HD("Haute Définition (1080p)", "Qualité cinéma optimale");

    companion object {
        fun fromRaw(raw: String?): DownloadQuality =
            entries.firstOrNull { it.name == raw } ?: STANDARD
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
    val videoUrl: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "number" to number,
        "title" to title,
        "durationMinutes" to durationMinutes,
        "videoUrl" to videoUrl
    )

    companion object {
        fun fromMap(map: Map<*, *>): MediaEpisode = MediaEpisode(
            number = (map["number"] as? Number)?.toInt() ?: 1,
            title = map["title"] as? String ?: "Épisode 1",
            durationMinutes = (map["durationMinutes"] as? Number)?.toInt() ?: 24,
            videoUrl = map["videoUrl"] as? String ?: ""
        )
    }
}

data class MangaPage(
    val pageNumber: Int,
    val imageUrl: String,
    val caption: String,
    val sceneTitle: String
)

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
    val requiredPlan: String = SubscriptionPlan.FREE.name,
    val rating: Double = 8.5,
    val viewsCount: Long = 0L,
    val downloadsCount: Long = 0L,
    val featured: Boolean = false,
    val episodes: List<Map<String, Any>> = emptyList(),
    val mangaChapters: List<MangaChapter> = emptyList(),
    val bundledOnly: Boolean = false
) {
    fun sectionEnum(): MediaSection = MediaSection.fromRaw(section)
    fun requiredPlanEnum(): SubscriptionPlan = SubscriptionPlan.fromRaw(requiredPlan)

    fun parsedEpisodes(): List<MediaEpisode> {
        val parsed = episodes.map { MediaEpisode.fromMap(it) }.sortedBy { it.number }
        return if (parsed.isNotEmpty()) parsed else listOf(
            MediaEpisode(
                number = 1,
                title = if (sectionEnum() == MediaSection.FILMS) title else "Épisode 1",
                durationMinutes = durationMinutes.toInt().coerceAtLeast(1),
                videoUrl = videoUrl
            )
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
    val trailerUrl: String,
    val requiredPlan: SubscriptionPlan = SubscriptionPlan.FREE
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
    val subscriptionPlan: String = SubscriptionPlan.FREE.name,
    val subscriptionStatus: String = "ACTIVE",
    val paymentMethod: String = PaymentMethod.NONE.name,
    val favoriteGenres: List<String> = listOf("Drame", "Action", "Shonen"),
    val subscriptionRenewsAtMillis: Long = 0L,
    val downloadQuality: String = DownloadQuality.STANDARD.name,
    val wifiOnlyDownloads: Boolean = false
) {
    fun roleEnum(): AccountRole = AccountRole.fromRaw(accountRole)
    fun planEnum(): SubscriptionPlan = SubscriptionPlan.fromRaw(subscriptionPlan)
    fun paymentEnum(): PaymentMethod = PaymentMethod.fromRaw(paymentMethod)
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
