package com.example.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.data.model.CatalogMedia
import com.example.data.model.DownloadQuality
import com.example.data.model.MediaEpisode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Serializable
private data class EpisodeJsonDto(
    val number: Int,
    val title: String,
    val durationMinutes: Int,
    val videoUrl: String
)

class OfflineDownloadManager(
    private val context: Context,
    private val offlineDao: OfflineDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pausedKeys = ConcurrentHashMap.newKeySet<String>()
    private val json = Json { ignoreUnknownKeys = true }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val offlineDir: File
        get() = File(context.filesDir, "offline_media").apply { if (!exists()) mkdirs() }

    val downloadsFlow: Flow<List<OfflineDownloadEntity>> = offlineDao.observeAllDownloads()

    val cachedCatalogFlow: Flow<List<CatalogMedia>> = offlineDao.observeCachedCatalog().map { list ->
        list.map { entity ->
            val episodes = try {
                json.decodeFromString<List<EpisodeJsonDto>>(entity.episodesJson).map { ep ->
                    MediaEpisode(ep.number, ep.title, ep.durationMinutes, ep.videoUrl).toMap()
                }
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
                requiredPlan = entity.requiredPlan,
                rating = entity.rating,
                featured = entity.featured,
                episodes = episodes,
                bundledOnly = true
            )
        }
    }

    fun isWifiConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    suspend fun cacheCatalog(items: List<CatalogMedia>) {
        withContext(Dispatchers.IO) {
            val entities = items.map { media ->
                val epDtos = media.parsedEpisodes().map {
                    EpisodeJsonDto(it.number, it.title, it.durationMinutes, it.videoUrl)
                }
                CachedCatalogEntity(
                    id = media.id,
                    creatorId = media.creatorId,
                    creatorName = media.creatorName,
                    title = media.title,
                    synopsis = media.synopsis,
                    section = media.section,
                    category = media.category,
                    genresCsv = media.genres.joinToString(","),
                    releaseYear = media.releaseYear,
                    durationMinutes = media.durationMinutes,
                    maturityRating = media.maturityRating,
                    posterUrl = media.posterUrl,
                    backdropUrl = media.backdropUrl,
                    videoUrl = media.videoUrl,
                    requiredPlan = media.requiredPlan,
                    rating = media.rating,
                    featured = media.featured,
                    episodesJson = json.encodeToString(epDtos)
                )
            }
            offlineDao.upsertCatalogItems(entities)
        }
    }

    fun pauseDownload(downloadKey: String) {
        pausedKeys.add(downloadKey)
        activeJobs.remove(downloadKey)?.cancel()
        scope.launch {
            val existing = offlineDao.getDownload(downloadKey) ?: return@launch
            if (existing.status == DownloadStatus.DOWNLOADING.name || existing.status == DownloadStatus.QUEUED.name) {
                offlineDao.upsertDownload(existing.copy(status = DownloadStatus.PAUSED.name))
            }
        }
    }

    fun startDownload(
        media: CatalogMedia,
        episode: MediaEpisode,
        quality: DownloadQuality = DownloadQuality.STANDARD,
        onCompleted: () -> Unit = {}
    ) {
        val key = "${media.id}:${episode.number}"
        if (activeJobs.containsKey(key)) return
        pausedKeys.remove(key)

        val safeName = key.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val targetFile = File(offlineDir, "$safeName.mp4")

        val job = scope.launch {
            try {
                val existingBytes = if (targetFile.exists()) targetFile.length() else 0L
                val existingRecord = offlineDao.getDownload(key)
                val initialTotal = existingRecord?.totalBytes ?: 0L

                offlineDao.upsertDownload(
                    OfflineDownloadEntity(
                        downloadKey = key,
                        mediaId = media.id,
                        episodeNumber = episode.number,
                        episodeTitle = episode.title,
                        mediaTitle = media.title,
                        section = media.section,
                        category = media.category,
                        posterUrl = media.posterUrl,
                        localFilePath = targetFile.absolutePath,
                        totalBytes = initialTotal,
                        downloadedBytes = existingBytes,
                        status = DownloadStatus.DOWNLOADING.name,
                        durationMinutes = episode.durationMinutes,
                        qualityLabel = quality.name
                    )
                )

                val url = episode.videoUrl.ifBlank { media.videoUrl }
                val reqBuilder = Request.Builder().url(url)
                if (existingBytes > 0L) {
                    reqBuilder.addHeader("Range", "bytes=$existingBytes-")
                }
                val response = okHttpClient.newCall(reqBuilder.build()).execute()
                if (!response.isSuccessful && response.code != 206) {
                    throw IllegalStateException("HTTP ${response.code}")
                }
                val body = response.body ?: throw IllegalStateException("Flux vidéo vide")
                val isPartial = response.code == 206 && existingBytes > 0L
                val remainingLen = body.contentLength().coerceAtLeast(0L)
                val totalLength = if (isPartial && remainingLen > 0L) existingBytes + remainingLen else remainingLen

                if (!isPartial && targetFile.exists()) {
                    targetFile.delete()
                }

                body.byteStream().use { input ->
                    FileOutputStream(targetFile, isPartial).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var bytesRead: Int
                        var downloaded = if (isPartial) existingBytes else 0L
                        var lastNotifyTime = 0L

                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            downloaded += bytesRead
                            val now = System.currentTimeMillis()
                            if (now - lastNotifyTime > 350L) {
                                lastNotifyTime = now
                                offlineDao.upsertDownload(
                                    OfflineDownloadEntity(
                                        downloadKey = key,
                                        mediaId = media.id,
                                        episodeNumber = episode.number,
                                        episodeTitle = episode.title,
                                        mediaTitle = media.title,
                                        section = media.section,
                                        category = media.category,
                                        posterUrl = media.posterUrl,
                                        localFilePath = targetFile.absolutePath,
                                        totalBytes = totalLength,
                                        downloadedBytes = downloaded,
                                        status = DownloadStatus.DOWNLOADING.name,
                                        durationMinutes = episode.durationMinutes,
                                        qualityLabel = quality.name
                                    )
                                )
                            }
                        }

                        offlineDao.upsertDownload(
                            OfflineDownloadEntity(
                                downloadKey = key,
                                mediaId = media.id,
                                episodeNumber = episode.number,
                                episodeTitle = episode.title,
                                mediaTitle = media.title,
                                section = media.section,
                                category = media.category,
                                posterUrl = media.posterUrl,
                                localFilePath = targetFile.absolutePath,
                                totalBytes = if (totalLength > 0L) totalLength else downloaded,
                                downloadedBytes = downloaded,
                                status = DownloadStatus.COMPLETED.name,
                                durationMinutes = episode.durationMinutes,
                                qualityLabel = quality.name
                            )
                        )
                    }
                }
                onCompleted()
            } catch (e: CancellationException) {
                if (pausedKeys.contains(key)) {
                    val existing = offlineDao.getDownload(key)
                    if (existing != null) {
                        val partialLen = if (targetFile.exists()) targetFile.length() else existing.downloadedBytes
                        offlineDao.upsertDownload(
                            existing.copy(
                                downloadedBytes = partialLen,
                                status = DownloadStatus.PAUSED.name
                            )
                        )
                    }
                } else {
                    targetFile.delete()
                    offlineDao.deleteDownload(key)
                }
                throw e
            } catch (_: Exception) {
                targetFile.delete()
                offlineDao.upsertDownload(
                    OfflineDownloadEntity(
                        downloadKey = key,
                        mediaId = media.id,
                        episodeNumber = episode.number,
                        episodeTitle = episode.title,
                        mediaTitle = media.title,
                        section = media.section,
                        category = media.category,
                        posterUrl = media.posterUrl,
                        localFilePath = targetFile.absolutePath,
                        totalBytes = 0L,
                        downloadedBytes = 0L,
                        status = DownloadStatus.FAILED.name,
                        durationMinutes = episode.durationMinutes,
                        qualityLabel = quality.name
                    )
                )
            } finally {
                activeJobs.remove(key)
                pausedKeys.remove(key)
            }
        }
        activeJobs[key] = job
    }

    suspend fun removeDownload(downloadKey: String) {
        withContext(Dispatchers.IO) {
            pausedKeys.remove(downloadKey)
            activeJobs.remove(downloadKey)?.cancel()
            val existing = offlineDao.getDownload(downloadKey)
            if (existing != null) {
                File(existing.localFilePath).delete()
            }
            offlineDao.deleteDownload(downloadKey)
        }
    }

    fun observeNetworkConnected(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        fun checkConnected(): Boolean {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        trySend(checkConnected())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(checkConnected())
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        cm.registerNetworkCallback(request, callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
