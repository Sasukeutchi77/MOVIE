package com.example.data.catalog

import android.content.Context
import androidx.core.content.edit
import com.example.data.model.CatalogMedia
import com.example.data.model.UpcomingRelease
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class LoadedCatalogBundle(
    val items: List<CatalogMedia>,
    val upcomingReleases: List<UpcomingRelease>,
    val sourceName: String
)

class DynamicCatalogRepository(
    private val context: Context
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getSavedFeedUrl(): String =
        prefs.getString(KEY_FEED_URL, "")?.trim().orEmpty()

    fun saveFeedUrl(url: String) {
        prefs.edit { putString(KEY_FEED_URL, url.trim()) }
    }

    suspend fun loadDemoAssetCatalog(): Result<LoadedCatalogBundle> = withContext(Dispatchers.IO) {
        try {
            val rawJson = context.assets.open(DEMO_ASSET_FILE).bufferedReader().use { it.readText() }
            val feed = json.decodeFromString<CatalogFeedDto>(rawJson)
            Result.success(
                LoadedCatalogBundle(
                    items = feed.items.map { it.toDomain(bundledOnly = true) },
                    upcomingReleases = feed.upcomingReleases.map { it.toDomain() },
                    sourceName = feed.sourceName
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchRemoteCatalog(feedUrl: String): Result<LoadedCatalogBundle> = withContext(Dispatchers.IO) {
        val cleaned = feedUrl.trim()
        if (!cleaned.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalArgumentException("L'URL du catalogue doit commencer par https://")
            )
        }
        try {
            val request = Request.Builder().url(cleaned).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Serveur catalogue indisponible (HTTP ${response.code})")
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Réponse catalogue vide")
                    )
                }
                parseCatalogPayload(body, bundledOnly = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Erreur réseau lors de la synchronisation : ${e.localizedMessage ?: "vérifiez votre connexion"}", e)
            )
        }
    }

    fun parseCatalogPayload(rawJson: String, bundledOnly: Boolean = false): Result<LoadedCatalogBundle> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Le JSON est vide."))
        }
        return try {
            when {
                trimmed.startsWith("[") -> {
                    val list = json.decodeFromString<List<CatalogMediaDto>>(trimmed)
                    Result.success(
                        LoadedCatalogBundle(
                            items = list.map { it.toDomain(bundledOnly = bundledOnly) },
                            upcomingReleases = emptyList(),
                            sourceName = "Import JSON (${list.size} titre(s))"
                        )
                    )
                }
                trimmed.contains("\"items\"") -> {
                    val feed = json.decodeFromString<CatalogFeedDto>(trimmed)
                    Result.success(
                        LoadedCatalogBundle(
                            items = feed.items.map { it.toDomain(bundledOnly = bundledOnly) },
                            upcomingReleases = feed.upcomingReleases.map { it.toDomain() },
                            sourceName = feed.sourceName
                        )
                    )
                }
                else -> {
                    val single = json.decodeFromString<CatalogMediaDto>(trimmed)
                    Result.success(
                        LoadedCatalogBundle(
                            items = listOf(single.toDomain(bundledOnly = bundledOnly)),
                            upcomingReleases = emptyList(),
                            sourceName = "Import JSON"
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalArgumentException("Format JSON invalide : ${e.localizedMessage ?: "vérifiez la syntaxe"}")
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "faso_cinema_catalog_prefs"
        private const val KEY_FEED_URL = "remote_catalog_feed_url"
        private const val DEMO_ASSET_FILE = "catalog_demo.json"

        val sampleJsonTemplate: String = """
{
  "title": "Nouveau Film Faso",
  "synopsis": "Un récit inédit ajouté dynamiquement sans modifier le code.",
  "section": "FILMS",
  "category": "Action",
  "genres": ["Action", "Drame"],
  "releaseYear": 2026,
  "durationMinutes": 92,
  "maturityRating": "+12",
  "posterUrl": "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/Sintel.jpg",
  "videoUrl": "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
  "variants": [
    { "quality": "480p", "url": "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4", "estimatedSizeMb": 52 },
    { "quality": "720p", "url": "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4", "estimatedSizeMb": 118 },
    { "quality": "1080p", "url": "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4", "estimatedSizeMb": 215 }
  ]
}
        """.trimIndent()
    }
}
