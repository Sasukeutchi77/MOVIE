package com.example.data.catalog

import com.example.data.model.CatalogMedia
import com.example.data.model.RecommendedMedia
import com.example.data.model.WatchHistoryEntry
import kotlin.math.roundToInt

object RecommendationEngine {

    fun computeRecommendations(
        catalog: List<CatalogMedia>,
        favoriteGenres: List<String>,
        watchHistory: List<WatchHistoryEntry>,
        watchlistIds: Set<String>
    ): List<RecommendedMedia> {
        if (catalog.isEmpty()) return emptyList()

        // Build genre & section affinity map from user signals
        val genreWeights = mutableMapOf<String, Double>()
        val sectionWeights = mutableMapOf<String, Double>()

        favoriteGenres.forEach { genre ->
            genreWeights[genre.lowercase()] = (genreWeights[genre.lowercase()] ?: 0.0) + 3.0
        }

        val watchedIds = mutableSetOf<String>()
        watchHistory.forEach { entry ->
            watchedIds.add(entry.mediaId)
            val signalBoost = if (entry.liked) 4.0 else 2.0 + entry.progressFraction
            sectionWeights[entry.section] = (sectionWeights[entry.section] ?: 0.0) + signalBoost * 0.6
            entry.genres.forEach { genre ->
                genreWeights[genre.lowercase()] = (genreWeights[genre.lowercase()] ?: 0.0) + signalBoost
            }
            if (entry.category.isNotBlank()) {
                genreWeights[entry.category.lowercase()] = (genreWeights[entry.category.lowercase()] ?: 0.0) + signalBoost * 0.8
            }
        }

        catalog.filter { it.id in watchlistIds }.forEach { saved ->
            saved.genres.forEach { genre ->
                genreWeights[genre.lowercase()] = (genreWeights[genre.lowercase()] ?: 0.0) + 1.8
            }
            sectionWeights[saved.section] = (sectionWeights[saved.section] ?: 0.0) + 1.2
        }

        val hasPersonalSignals = genreWeights.isNotEmpty() || sectionWeights.isNotEmpty()

        return catalog.map { media ->
            var score = media.rating * 5.5 + (media.viewsCount.coerceAtMost(50000L) / 5000.0)
            var topReason = "Tendance sur Faso.cinema"

            if (hasPersonalSignals) {
                var bestGenreMatch = ""
                var bestGenreWeight = 0.0
                (media.genres + media.category).distinct().forEach { g ->
                    val w = genreWeights[g.lowercase()] ?: 0.0
                    score += w * 4.2
                    if (w > bestGenreWeight) {
                        bestGenreWeight = w
                        bestGenreMatch = g
                    }
                }
                val secWeight = sectionWeights[media.section] ?: 0.0
                score += secWeight * 2.0

                if (media.id in watchedIds) {
                    // Slight nudge down for already completed items unless still in progress
                    val history = watchHistory.firstOrNull { it.mediaId == media.id }
                    if (history != null && history.progressFraction > 0.9f) {
                        score -= 8.0
                    }
                }

                topReason = when {
                    bestGenreMatch.isNotBlank() && watchHistory.any { it.liked } ->
                        "Recommandé • Vous aimez $bestGenreMatch"
                    bestGenreMatch.isNotBlank() ->
                        "Affinité $bestGenreMatch"
                    secWeight > 0 ->
                        "Dans votre univers ${media.sectionEnum().label}"
                    else ->
                        "Sélection éditoriale • ${media.category}"
                }
            } else {
                topReason = if (media.featured) {
                    "À l'affiche • ${media.category}"
                } else {
                    "Populaire en ${media.sectionEnum().label}"
                }
            }

            val normalizedPercent = (score.coerceIn(68.0, 99.0)).roundToInt()
            RecommendedMedia(
                media = media,
                matchPercent = normalizedPercent,
                reason = topReason
            )
        }.sortedByDescending { it.matchPercent }
    }
}
