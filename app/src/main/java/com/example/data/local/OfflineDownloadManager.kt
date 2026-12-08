package com.example.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.StatFs
import androidx.core.content.edit
import com.example.data.model.CatalogMedia
import com.example.data.model.DownloadQuality
import com.example.data.model.MangaChapter
import com.example.data.model.MediaEpisode
import com.example.data.model.VideoVariant
import com.example.data.model.VideoVariantHelper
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
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Serializable
private data class EpisodeJsonDto(
    val number: Int,
    val seasonNumber: Int = 1,
    val title: String,
    val durationMinutes: Int,
    val videoUrl: String,
    val variants: List<VideoVariant> = emptyList(),
    val introStartSec: Int = 0,
    val introEndSec: Int = 0
)

class OfflineDownloadManager(
    private val context: Context,
    private val offlineDao: OfflineDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pausedKeys = ConcurrentHashMap.newKeySet<String>()
    private val cancelledKeys = ConcurrentHashMap.newKeySet<String>()
    private val json = Json { ignoreUnknownKeys = true }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val smartPrefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // Stockage interne strictement privé à l'application (jamais dans la galerie publique ni Downloads)
    private val offlineDir: File
        get() = File(context.filesDir, "offline_media").apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) {
                runCatching { nomedia.createNewFile() }
            }
        }

    private val offlineMangaDir: File
        get() = File(context.filesDir, "offline_manga").apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) {
                runCatching { nomedia.createNewFile() }
            }
        }

    init {
        scope.launch {
            runCatching { offlineDao.markInterruptedDownloadsPaused() }
        }
    }

    fun isSmartDownloadsEnabled(): Boolean = smartPrefs.getBoolean(KEY_SMART_DOWNLOADS, false)
    fun setSmartDownloadsEnabled(enabled: Boolean) {
        smartPrefs.edit { putBoolean(KEY_SMART_DOWNLOADS, enabled) }
    }

    fun isDeleteWatchedEnabled(): Boolean = smartPrefs.getBoolean(KEY_DELETE_WATCHED, false)
    fun setDeleteWatchedEnabled(enabled: Boolean) {
        smartPrefs.edit { putBoolean(KEY_DELETE_WATCHED, enabled) }
    }

    fun saveMangaProgress(mediaId: String, chapterNumber: Int, pageIndex: Int) {
        smartPrefs.edit {
            putInt("manga_last_ch_$mediaId", chapterNumber)
            putInt("manga_page_${mediaId}_$chapterNumber", pageIndex.coerceAtLeast(0))
        }
    }

    fun getSavedMangaProgress(mediaId: String): Pair<Int, Int>? {
        val ch = smartPrefs.getInt("manga_last_ch_$mediaId", -1)
        if (ch <= 0) return null
        val page = smartPrefs.getInt("manga_page_${mediaId}_$ch", 0)
        return ch to page
    }

    fun getSavedMangaPageForChapter(mediaId: String, chapterNumber: Int): Int {
        return smartPrefs.getInt("manga_page_${mediaId}_$chapterNumber", 0).coerceAtLeast(0)
    }

    fun getOfflineMangaChapterDir(mediaId: String, chapterNumber: Int): File {
        val safeMedia = mediaId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(offlineMangaDir, "${safeMedia}_ch_${chapterNumber}")
    }

    fun getOfflineMangaPageFile(mediaId: String, chapterNumber: Int, pageNumber: Int): File? {
        val file = File(getOfflineMangaChapterDir(mediaId, chapterNumber), "page_${pageNumber}.jpg")
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    val downloadsFlow: Flow<List<OfflineDownloadEntity>> = offlineDao.observeAllDownloads()

    val cachedCatalogFlow: Flow<List<CatalogMedia>> = offlineDao.observeCachedCatalog().map { list ->
        list.map { entity ->
            val episodes = try {
                json.decodeFromString<List<EpisodeJsonDto>>(entity.episodesJson).map { ep ->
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
            val topVariants = episodes.firstOrNull()?.let { MediaEpisode.fromMap(it).variants }.orEmpty()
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
                featured = entity.featured,
                variants = topVariants,
                episodes = episodes,
                mangaChapters = chapters,
                bundledOnly = true,
                collectionTag = entity.collectionTag
            )
        }
    }

    fun getAvailableStorageBytes(): Long {
        return try {
            val stat = StatFs(offlineDir.absolutePath)
            stat.availableBytes
        } catch (_: Exception) {
            0L
        }
    }

    fun hasEnoughStorageFor(estimatedSizeMb: Long): Boolean {
        val available = getAvailableStorageBytes()
        if (available <= 0L) return false
        val requiredBytes = (estimatedSizeMb.coerceAtLeast(10L) * 1024L * 1024L) + SAFETY_BUFFER_BYTES
        return available >= requiredBytes
    }

    fun formatStorageSize(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1.0) {
            String.format(Locale.FRANCE, "%.2f Go", gb)
        } else {
            String.format(Locale.FRANCE, "%.0f Mo", bytes / (1024.0 * 1024.0))
        }
    }

    fun isWifiConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    suspend fun cacheCatalog(items: List<CatalogMedia>) {
        withContext(Dispatchers.IO) {
            val entities = items.map { media ->
                val epDtos = media.parsedEpisodes().map { ep ->
                    EpisodeJsonDto(
                        number = ep.number,
                        seasonNumber = ep.seasonNumber,
                        title = ep.title,
                        durationMinutes = ep.durationMinutes,
                        videoUrl = ep.videoUrl,
                        variants = ep.variants.ifEmpty { media.variantsFor(ep) },
                        introStartSec = ep.introStartSec,
                        introEndSec = ep.introEndSec
                    )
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
                    requiredPlan = "FREE",
                    rating = media.rating,
                    featured = media.featured,
                    episodesJson = json.encodeToString(epDtos),
                    collectionTag = media.collectionTag.take(60),
                    mangaChaptersJson = json.encodeToString(media.mangaChapters)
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

    fun cancelDownload(downloadKey: String) {
        cancelledKeys.add(downloadKey)
        pausedKeys.remove(downloadKey)
        activeJobs.remove(downloadKey)?.cancel()
        scope.launch {
            val existing = offlineDao.getDownload(downloadKey)
            offlineDao.deleteDownload(downloadKey)
            if (existing != null) {
                val target = File(existing.localFilePath)
                if (target.isDirectory) {
                    target.deleteRecursively()
                } else {
                    target.delete()
                }
            }
        }
    }

    fun startDownload(
        media: CatalogMedia,
        episode: MediaEpisode,
        quality: DownloadQuality = DownloadQuality.STANDARD,
        onError: (String) -> Unit = {},
        onCompleted: () -> Unit = {}
    ) {
        val key = "${media.id}:${episode.number}"
        if (activeJobs.containsKey(key)) return
        pausedKeys.remove(key)
        cancelledKeys.remove(key)

        val variants = media.variantsFor(episode)
        val chosenVariant = variants.firstOrNull { it.qualityEnum() == quality }
            ?: variants.firstOrNull()
        val rawUrl = chosenVariant?.url?.ifBlank { episode.videoUrl }
            ?: episode.videoUrl.ifBlank { media.videoUrl }
        val candidateUrls = VideoVariantHelper.candidateDownloadUrls(rawUrl)
            .filter { it.startsWith("https://", ignoreCase = true) }
        if (candidateUrls.isEmpty()) {
            onError("Lien vidéo invalide ou non sécurisé (HTTPS requis).")
            return
        }

        val estimatedMb = chosenVariant?.estimatedSizeMb
            ?: VideoVariantHelper.estimateSizeMb(episode.durationMinutes, quality)

        if (!hasEnoughStorageFor(estimatedMb)) {
            val freeLabel = formatStorageSize(getAvailableStorageBytes())
            onError("Espace insuffisant : ~${estimatedMb} Mo requis ($freeLabel disponibles).")
            return
        }

        val safeName = key.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val targetFile = File(offlineDir, "$safeName.mp4")
        val episodeDisplayTitle = if (media.seasons().size > 1) {
            "S${episode.seasonNumber} • ${episode.title}"
        } else {
            episode.title
        }

        val job = scope.launch {
            try {
                val existingBytes = if (targetFile.exists()) targetFile.length() else 0L
                val existingRecord = offlineDao.getDownload(key)
                val initialTotal = existingRecord?.totalBytes?.takeIf { it > 0L }
                    ?: (estimatedMb * 1024L * 1024L)

                offlineDao.upsertDownload(
                    OfflineDownloadEntity(
                        downloadKey = key,
                        mediaId = media.id,
                        episodeNumber = episode.number,
                        episodeTitle = episodeDisplayTitle,
                        mediaTitle = media.title,
                        section = media.section,
                        category = media.category,
                        posterUrl = media.posterUrl,
                        localFilePath = targetFile.absolutePath,
                        totalBytes = initialTotal,
                        downloadedBytes = existingBytes,
                        status = DownloadStatus.DOWNLOADING.name,
                        durationMinutes = episode.durationMinutes,
                        qualityLabel = quality.resolutionTag
                    )
                )

                var effectiveExistingBytes = existingBytes
                var openedResponse: okhttp3.Response? = null
                var lastCode = 0
                for (candidate in candidateUrls) {
                    val reqBuilder = Request.Builder().url(candidate)
                    if (effectiveExistingBytes > 0L) {
                        reqBuilder.addHeader("Range", "bytes=$effectiveExistingBytes-")
                    }
                    val resp = okHttpClient.newCall(reqBuilder.build()).execute()
                    if (resp.isSuccessful || resp.code == 206) {
                        openedResponse = resp
                        break
                    } else if (resp.code == 416 && effectiveExistingBytes > 0L) {
                        resp.close()
                        targetFile.delete()
                        effectiveExistingBytes = 0L
                        val retryResp = okHttpClient.newCall(Request.Builder().url(candidate).build()).execute()
                        if (retryResp.isSuccessful || retryResp.code == 206) {
                            openedResponse = retryResp
                            break
                        } else {
                            lastCode = retryResp.code
                            retryResp.close()
                        }
                    } else {
                        lastCode = resp.code
                        resp.close()
                    }
                }
                val response = openedResponse
                    ?: throw IllegalStateException("Lien vidéo indisponible (HTTP $lastCode)")
                response.use { okResp ->
                    val body = okResp.body ?: throw IllegalStateException("Flux vidéo vide")
                    val isPartial = okResp.code == 206 && effectiveExistingBytes > 0L
                    val remainingLen = body.contentLength().coerceAtLeast(0L)
                    val totalLength = if (isPartial && remainingLen > 0L) effectiveExistingBytes + remainingLen else remainingLen

                    val freeNow = getAvailableStorageBytes()
                    if (remainingLen > 0L && freeNow < remainingLen + MIN_SAFE_FREE_BYTES) {
                        throw IllegalStateException("Espace disque insuffisant pour terminer le téléchargement")
                    }

                    if (!isPartial && targetFile.exists()) {
                        targetFile.delete()
                    }

                    body.byteStream().use { input ->
                        FileOutputStream(targetFile, isPartial).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var bytesRead: Int
                            var downloaded = if (isPartial) effectiveExistingBytes else 0L
                            var lastNotifyTime = 0L

                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                downloaded += bytesRead
                                val now = System.currentTimeMillis()
                                if (now - lastNotifyTime > 300L) {
                                    lastNotifyTime = now
                                    offlineDao.upsertDownload(
                                        OfflineDownloadEntity(
                                            downloadKey = key,
                                            mediaId = media.id,
                                            episodeNumber = episode.number,
                                            episodeTitle = episodeDisplayTitle,
                                            mediaTitle = media.title,
                                            section = media.section,
                                            category = media.category,
                                            posterUrl = media.posterUrl,
                                            localFilePath = targetFile.absolutePath,
                                            totalBytes = if (totalLength > 0L) totalLength else initialTotal,
                                            downloadedBytes = downloaded,
                                            status = DownloadStatus.DOWNLOADING.name,
                                            durationMinutes = episode.durationMinutes,
                                            qualityLabel = quality.resolutionTag
                                        )
                                    )
                                }
                            }

                            offlineDao.upsertDownload(
                                OfflineDownloadEntity(
                                    downloadKey = key,
                                    mediaId = media.id,
                                    episodeNumber = episode.number,
                                    episodeTitle = episodeDisplayTitle,
                                    mediaTitle = media.title,
                                    section = media.section,
                                    category = media.category,
                                    posterUrl = media.posterUrl,
                                    localFilePath = targetFile.absolutePath,
                                    totalBytes = if (totalLength > 0L) totalLength else downloaded,
                                    downloadedBytes = downloaded,
                                    status = DownloadStatus.COMPLETED.name,
                                    durationMinutes = episode.durationMinutes,
                                    qualityLabel = quality.resolutionTag
                                )
                            )
                        }
                    }
                }
                onCompleted()
            } catch (e: CancellationException) {
                when {
                    cancelledKeys.contains(key) -> {
                        targetFile.delete()
                        offlineDao.deleteDownload(key)
                    }
                    pausedKeys.contains(key) -> {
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
                    }
                    else -> {
                        targetFile.delete()
                        offlineDao.deleteDownload(key)
                    }
                }
                throw e
            } catch (err: Exception) {
                val partialLen = if (targetFile.exists()) targetFile.length() else 0L
                val existingRecord = offlineDao.getDownload(key)
                val preservedTotal = maxOf(
                    existingRecord?.totalBytes ?: 0L,
                    partialLen,
                    estimatedMb * 1024L * 1024L
                )
                offlineDao.upsertDownload(
                    OfflineDownloadEntity(
                        downloadKey = key,
                        mediaId = media.id,
                        episodeNumber = episode.number,
                        episodeTitle = episodeDisplayTitle,
                        mediaTitle = media.title,
                        section = media.section,
                        category = media.category,
                        posterUrl = media.posterUrl,
                        localFilePath = targetFile.absolutePath,
                        totalBytes = preservedTotal,
                        downloadedBytes = partialLen,
                        status = DownloadStatus.FAILED.name,
                        durationMinutes = episode.durationMinutes,
                        qualityLabel = quality.resolutionTag
                    )
                )
                onError(err.localizedMessage ?: "Échec du téléchargement")
            } finally {
                activeJobs.remove(key)
                pausedKeys.remove(key)
                cancelledKeys.remove(key)
            }
        }
        activeJobs[key] = job
    }

    fun startMangaChapterDownload(
        media: CatalogMedia,
        chapter: MangaChapter,
        onError: (String) -> Unit = {},
        onCompleted: () -> Unit = {}
    ) {
        val key = "manga:${media.id}:${chapter.number}"
        if (activeJobs.containsKey(key)) return
        pausedKeys.remove(key)
        cancelledKeys.remove(key)

        if (chapter.pages.isEmpty()) {
            onError("Ce chapitre ne contient aucune planche à télécharger.")
            return
        }
        if (chapter.pages.any { !it.imageUrl.trim().startsWith("https://", ignoreCase = true) }) {
            onError("Les planches du manga doivent utiliser des liens HTTPS sécurisés.")
            return
        }
        val estimatedMb = (chapter.pages.size * 2L).coerceAtLeast(2L)
        if (!hasEnoughStorageFor(estimatedMb)) {
            onError("Espace disque insuffisant pour télécharger ce chapitre.")
            return
        }
        val chapterDir = getOfflineMangaChapterDir(media.id, chapter.number).apply {
            if (!exists()) mkdirs()
        }
        val job = scope.launch {
            try {
                val estTotalBytes = (chapter.pages.size * 350_000L).coerceAtLeast(100_000L)
                var downloadedBytesTotal = 0L
                offlineDao.upsertDownload(
                    OfflineDownloadEntity(
                        downloadKey = key,
                        mediaId = media.id,
                        episodeNumber = chapter.number,
                        episodeTitle = chapter.title,
                        mediaTitle = media.title,
                        section = media.section,
                        category = "Manga Scans",
                        posterUrl = media.posterUrl,
                        localFilePath = chapterDir.absolutePath,
                        totalBytes = estTotalBytes,
                        downloadedBytes = 0L,
                        status = DownloadStatus.DOWNLOADING.name,
                        durationMinutes = chapter.pages.size,
                        qualityLabel = "SCANS"
                    )
                )

                for ((index, page) in chapter.pages.withIndex()) {
                    val targetPageFile = File(chapterDir, "page_${page.pageNumber}.jpg")
                    if (!targetPageFile.exists() || targetPageFile.length() == 0L) {
                        val req = Request.Builder().url(page.imageUrl.trim()).build()
                        val resp = okHttpClient.newCall(req).execute()
                        resp.use { okResp ->
                            if (!okResp.isSuccessful) {
                                throw IllegalStateException("Planche ${page.pageNumber} inaccessible (HTTP ${okResp.code})")
                            }
                            val body = okResp.body ?: throw IllegalStateException("Planche vide")
                            val tempPageFile = File(chapterDir, "page_${page.pageNumber}.tmp")
                            body.byteStream().use { input ->
                                FileOutputStream(tempPageFile).use { output ->
                                    input.copyTo(output)
                                }
                            }
                            if (!tempPageFile.renameTo(targetPageFile)) {
                                tempPageFile.copyTo(targetPageFile, overwrite = true)
                                tempPageFile.delete()
                            }
                        }
                    }
                    downloadedBytesTotal += targetPageFile.length().coerceAtLeast(1L)
                    val proportionalTotal = ((downloadedBytesTotal.toDouble() / (index + 1)) * chapter.pages.size).toLong()
                        .coerceAtLeast(downloadedBytesTotal)
                    offlineDao.upsertDownload(
                        OfflineDownloadEntity(
                            downloadKey = key,
                            mediaId = media.id,
                            episodeNumber = chapter.number,
                            episodeTitle = chapter.title,
                            mediaTitle = media.title,
                            section = media.section,
                            category = "Manga Scans",
                            posterUrl = media.posterUrl,
                            localFilePath = chapterDir.absolutePath,
                            totalBytes = proportionalTotal,
                            downloadedBytes = downloadedBytesTotal,
                            status = DownloadStatus.DOWNLOADING.name,
                            durationMinutes = chapter.pages.size,
                            qualityLabel = "SCANS"
                        )
                    )
                }

                offlineDao.upsertDownload(
                    OfflineDownloadEntity(
                        downloadKey = key,
                        mediaId = media.id,
                        episodeNumber = chapter.number,
                        episodeTitle = chapter.title,
                        mediaTitle = media.title,
                        section = media.section,
                        category = "Manga Scans",
                        posterUrl = media.posterUrl,
                        localFilePath = chapterDir.absolutePath,
                        totalBytes = downloadedBytesTotal.coerceAtLeast(1L),
                        downloadedBytes = downloadedBytesTotal.coerceAtLeast(1L),
                        status = DownloadStatus.COMPLETED.name,
                        durationMinutes = chapter.pages.size,
                        qualityLabel = "SCANS"
                    )
                )
                onCompleted()
            } catch (e: CancellationException) {
                when {
                    cancelledKeys.contains(key) -> {
                        chapterDir.deleteRecursively()
                        offlineDao.deleteDownload(key)
                    }
                    pausedKeys.contains(key) -> {
                        val existing = offlineDao.getDownload(key)
                        if (existing != null) {
                            val partialBytes = chapterDir.listFiles()
                                ?.filter { it.isFile && it.name.endsWith(".jpg") }
                                ?.sumOf { it.length() }
                                ?: existing.downloadedBytes
                            offlineDao.upsertDownload(
                                existing.copy(
                                    downloadedBytes = partialBytes,
                                    status = DownloadStatus.PAUSED.name
                                )
                            )
                        }
                    }
                    else -> {
                        chapterDir.deleteRecursively()
                        offlineDao.deleteDownload(key)
                    }
                }
                throw e
            } catch (err: Exception) {
                val partialBytes = chapterDir.listFiles()
                    ?.filter { it.isFile && it.name.endsWith(".jpg") }
                    ?.sumOf { it.length() }
                    ?: 0L
                val existing = offlineDao.getDownload(key)
                offlineDao.upsertDownload(
                    OfflineDownloadEntity(
                        downloadKey = key,
                        mediaId = media.id,
                        episodeNumber = chapter.number,
                        episodeTitle = chapter.title,
                        mediaTitle = media.title,
                        section = media.section,
                        category = "Manga Scans",
                        posterUrl = media.posterUrl,
                        localFilePath = chapterDir.absolutePath,
                        totalBytes = existing?.totalBytes ?: (chapter.pages.size * 350_000L),
                        downloadedBytes = partialBytes,
                        status = DownloadStatus.FAILED.name,
                        durationMinutes = chapter.pages.size,
                        qualityLabel = "SCANS"
                    )
                )
                onError(err.localizedMessage ?: "Échec du téléchargement des planches")
            } finally {
                activeJobs.remove(key)
                pausedKeys.remove(key)
                cancelledKeys.remove(key)
            }
        }
        activeJobs[key] = job
    }

    suspend fun removeDownload(downloadKey: String): Long = withContext(Dispatchers.IO) {
        pausedKeys.remove(downloadKey)
        cancelledKeys.remove(downloadKey)
        activeJobs.remove(downloadKey)?.cancel()
        val existing = offlineDao.getDownload(downloadKey)
        var freedBytes = 0L
        if (existing != null) {
            val file = File(existing.localFilePath)
            if (file.exists()) {
                freedBytes = if (file.isDirectory) {
                    file.walkTopDown().filter { it.isFile }.sumOf { it.length() }.also {
                        file.deleteRecursively()
                    }
                } else {
                    file.length().also { file.delete() }
                }
            } else {
                freedBytes = existing.downloadedBytes
            }
        }
        offlineDao.deleteDownload(downloadKey)
        freedBytes
    }

    fun shutdown() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        scope.coroutineContext[Job]?.cancel()
    }

    fun observeNetworkConnected(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(false)
            close()
            return@callbackFlow
        }

        fun checkConnected(): Boolean {
            return runCatching {
                val active = cm.activeNetwork ?: return@runCatching false
                val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }.getOrDefault(false)
        }

        trySend(checkConnected())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(checkConnected())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(checkConnected())
            }

            override fun onLost(network: Network) {
                trySend(checkConnected())
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching { cm.registerNetworkCallback(request, callback) }
        awaitClose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }.distinctUntilChanged()

    private companion object {
        const val PREFS_NAME = "faso_cinema_smart_prefs"
        const val KEY_SMART_DOWNLOADS = "smart_downloads_enabled"
        const val KEY_DELETE_WATCHED = "delete_watched_enabled"
        const val SAFETY_BUFFER_BYTES = 25L * 1024L * 1024L
        const val MIN_SAFE_FREE_BYTES = 10L * 1024L * 1024L
    }
}
