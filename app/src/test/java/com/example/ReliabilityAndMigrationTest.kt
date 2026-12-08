package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.catalog.DynamicCatalogRepository
import com.example.data.local.DownloadStatus
import com.example.data.local.FasoCinemaDatabase
import com.example.data.local.FasoCinemaLocalRepository
import com.example.data.local.OfflineDownloadEntity
import com.example.data.local.OfflineDownloadManager
import com.example.data.model.CatalogMedia
import com.example.data.model.DownloadQuality
import com.example.data.remote.GoogleSignInHelper
import com.example.data.model.MangaChapter
import com.example.data.model.MangaPage
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaSection
import com.example.ui.FasoCinemaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import androidx.lifecycle.viewModelScope
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowStatFs
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReliabilityAndMigrationTest {

    private lateinit var context: Context
    private lateinit var db: FasoCinemaDatabase
    private lateinit var repository: FasoCinemaLocalRepository
    private lateinit var offlineManager: OfflineDownloadManager
    private lateinit var dynamicCatalogRepository: DynamicCatalogRepository
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        val offlineDir = File(context.filesDir, "offline_media").apply { mkdirs() }
        val mangaDir = File(context.filesDir, "offline_manga").apply { mkdirs() }
        ShadowStatFs.registerStats(offlineDir.absolutePath, 1_000_000, 500_000, 500_000)
        ShadowStatFs.registerStats(mangaDir.absolutePath, 1_000_000, 500_000, 500_000)
        db = Room.inMemoryDatabaseBuilder(context, FasoCinemaDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        repository = FasoCinemaLocalRepository(db.offlineDao())
        offlineManager = OfflineDownloadManager(context, db.offlineDao())
        dynamicCatalogRepository = DynamicCatalogRepository(context)
    }

    @After
    fun tearDown() {
        offlineManager.shutdown()
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `room migration 2 to 3 preserves legacy rows and stores collectionTag and mangaChapters`() = runTest {
        val dbFile = context.getDatabasePath("migration_test_v2_v3.db")
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS cached_catalog (
                id TEXT NOT NULL PRIMARY KEY,
                creatorId TEXT NOT NULL,
                creatorName TEXT NOT NULL,
                title TEXT NOT NULL,
                synopsis TEXT NOT NULL,
                section TEXT NOT NULL,
                category TEXT NOT NULL,
                genresCsv TEXT NOT NULL,
                releaseYear INTEGER NOT NULL,
                durationMinutes INTEGER NOT NULL,
                maturityRating TEXT NOT NULL,
                posterUrl TEXT NOT NULL,
                backdropUrl TEXT NOT NULL,
                videoUrl TEXT NOT NULL,
                requiredPlan TEXT NOT NULL,
                rating REAL NOT NULL,
                featured INTEGER NOT NULL,
                episodesJson TEXT NOT NULL,
                cachedAtMillis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS published_media (
                id TEXT NOT NULL PRIMARY KEY,
                creatorId TEXT NOT NULL,
                creatorName TEXT NOT NULL,
                title TEXT NOT NULL,
                synopsis TEXT NOT NULL,
                section TEXT NOT NULL,
                category TEXT NOT NULL,
                genresCsv TEXT NOT NULL,
                releaseYear INTEGER NOT NULL,
                durationMinutes INTEGER NOT NULL,
                maturityRating TEXT NOT NULL,
                posterUrl TEXT NOT NULL,
                backdropUrl TEXT NOT NULL,
                videoUrl TEXT NOT NULL,
                requiredPlan TEXT NOT NULL,
                rating REAL NOT NULL,
                viewsCount INTEGER NOT NULL,
                downloadsCount INTEGER NOT NULL,
                featured INTEGER NOT NULL,
                episodesJson TEXT NOT NULL,
                createdAtMillis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS offline_downloads (
                downloadKey TEXT NOT NULL PRIMARY KEY,
                mediaId TEXT NOT NULL,
                episodeNumber INTEGER NOT NULL,
                episodeTitle TEXT NOT NULL,
                mediaTitle TEXT NOT NULL,
                section TEXT NOT NULL,
                category TEXT NOT NULL,
                posterUrl TEXT NOT NULL,
                localFilePath TEXT NOT NULL,
                totalBytes INTEGER NOT NULL,
                downloadedBytes INTEGER NOT NULL,
                status TEXT NOT NULL,
                durationMinutes INTEGER NOT NULL,
                qualityLabel TEXT NOT NULL DEFAULT 'STANDARD',
                createdAtMillis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS local_users (
                userId TEXT NOT NULL PRIMARY KEY,
                displayName TEXT NOT NULL,
                accountRole TEXT NOT NULL,
                cinemaName TEXT NOT NULL,
                subscriptionPlan TEXT NOT NULL,
                subscriptionStatus TEXT NOT NULL,
                paymentMethod TEXT NOT NULL,
                favoriteGenresCsv TEXT NOT NULL,
                subscriptionRenewsAtMillis INTEGER NOT NULL,
                downloadQuality TEXT NOT NULL DEFAULT 'STANDARD',
                wifiOnlyDownloads INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS viewer_profiles (
                id TEXT NOT NULL PRIMARY KEY,
                userId TEXT NOT NULL,
                name TEXT NOT NULL,
                kidsProfile INTEGER NOT NULL,
                avatarColorHex TEXT NOT NULL,
                pinCode TEXT NOT NULL,
                createdAtMillis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS watch_history (
                mediaId TEXT NOT NULL PRIMARY KEY,
                userId TEXT NOT NULL,
                title TEXT NOT NULL,
                section TEXT NOT NULL,
                category TEXT NOT NULL,
                genresCsv TEXT NOT NULL,
                progressSeconds INTEGER NOT NULL,
                durationSeconds INTEGER NOT NULL,
                liked INTEGER NOT NULL,
                episodeNumber INTEGER NOT NULL,
                updatedAtMillis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS watchlist (
                mediaId TEXT NOT NULL PRIMARY KEY,
                userId TEXT NOT NULL,
                title TEXT NOT NULL,
                section TEXT NOT NULL,
                createdAtMillis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS media_reviews (
                id TEXT NOT NULL PRIMARY KEY,
                mediaId TEXT NOT NULL,
                authorName TEXT NOT NULL,
                ratingStars INTEGER NOT NULL,
                comment TEXT NOT NULL,
                createdAtMillis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS upcoming_reminders (
                releaseId TEXT NOT NULL PRIMARY KEY,
                title TEXT NOT NULL,
                releaseDateLabel TEXT NOT NULL,
                createdAtMillis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO published_media (
                id, creatorId, creatorName, title, synopsis, section, category, genresCsv,
                releaseYear, durationMinutes, maturityRating, posterUrl, backdropUrl, videoUrl,
                requiredPlan, rating, viewsCount, downloadsCount, featured, episodesJson, createdAtMillis
            ) VALUES (
                'legacy_1', 'c1', 'Studio Ouaga', 'Film Hérité', 'Synopsis', 'FILMS', 'Drame', 'Drame',
                2025, 90, '+12', 'https://example.com/p.jpg', 'https://example.com/b.jpg',
                'https://example.com/v.mp4', 'FREE', 8.2, 10, 2, 1, '[]', 1000
            )
            """.trimIndent()
        )
        rawDb.version = 2
        rawDb.close()

        val migratedDb = Room.databaseBuilder(context, FasoCinemaDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .addMigrations(FasoCinemaDatabase.MIGRATION_1_2, FasoCinemaDatabase.MIGRATION_2_3)
            .build()

        val migratedRepo = FasoCinemaLocalRepository(migratedDb.offlineDao())
        val loadedLegacy = migratedRepo.observePublishedCatalog().first()
        assertEquals(1, loadedLegacy.size)
        assertEquals("Film Hérité", loadedLegacy.first().title)
        assertEquals("", loadedLegacy.first().collectionTag)
        assertTrue(loadedLegacy.first().mangaChapters.isEmpty())

        val mangaMedia = CatalogMedia(
            id = "manga_v3",
            title = "Chroniques de Bobo",
            section = MediaSection.MANGA.name,
            category = "Shonen",
            collectionTag = "Sélection Burkina",
            mangaChapters = listOf(
                MangaChapter(
                    number = 1,
                    title = "Chapitre 1",
                    pages = listOf(
                        MangaPage(1, "https://example.com/p1.jpg", "Ouverture", "Scène 1")
                    )
                )
            )
        )
        migratedRepo.publishCatalogMedia(mangaMedia)
        val afterPublish = migratedRepo.observePublishedCatalog().first()
        val restored = afterPublish.first { it.id == "manga_v3" }
        assertEquals("Sélection Burkina", restored.collectionTag)
        assertEquals(1, restored.mangaChapters.size)
        assertEquals("Chapitre 1", restored.mangaChapters.first().title)

        migratedDb.close()
        dbFile.delete()
    }

    @Test
    fun `markInterruptedDownloadsPaused only pauses active DOWNLOADING and QUEUED items`() = runTest {
        val dao = db.offlineDao()
        dao.upsertDownload(sampleDownload("k_dl", DownloadStatus.DOWNLOADING))
        dao.upsertDownload(sampleDownload("k_q", DownloadStatus.QUEUED))
        dao.upsertDownload(sampleDownload("k_ok", DownloadStatus.COMPLETED))
        dao.upsertDownload(sampleDownload("k_err", DownloadStatus.FAILED))

        dao.markInterruptedDownloadsPaused()

        assertEquals(DownloadStatus.PAUSED.name, dao.getDownload("k_dl")?.status)
        assertEquals(DownloadStatus.PAUSED.name, dao.getDownload("k_q")?.status)
        assertEquals(DownloadStatus.COMPLETED.name, dao.getDownload("k_ok")?.status)
        assertEquals(DownloadStatus.FAILED.name, dao.getDownload("k_err")?.status)
    }

    @Test
    fun `startDownload and startMangaChapterDownload reject insecure http urls`() = runTest {
        val latch = CountDownLatch(1)
        var capturedError: String? = null
        val insecureMedia = CatalogMedia(
            id = "m_http",
            title = "Test HTTP",
            videoUrl = "http://insecure.example.com/video.mp4",
            durationMinutes = 5
        )
        offlineManager.startDownload(
            media = insecureMedia,
            episode = MediaEpisode(1, "Ep 1", 5, "http://insecure.example.com/video.mp4"),
            quality = DownloadQuality.ECO,
            onError = {
                capturedError = it
                latch.countDown()
            }
        )
        assertTrue(latch.await(5, TimeUnit.SECONDS))
        assertNotNull(capturedError)
        assertTrue(capturedError!!.contains("HTTPS", ignoreCase = true))

        var mangaError: String? = null
        val insecureChapter = MangaChapter(
            number = 1,
            title = "Chapitre HTTP",
            pages = listOf(MangaPage(1, "http://insecure.example.com/p1.jpg", "Test", "Scene"))
        )
        offlineManager.startMangaChapterDownload(
            media = insecureMedia.copy(section = MediaSection.MANGA.name),
            chapter = insecureChapter,
            onError = { mangaError = it }
        )
        assertNotNull(mangaError)
        assertTrue(mangaError!!.contains("HTTPS", ignoreCase = true))
    }

    @Test
    fun `cancelDownload recursively deletes offline manga directory and db entry`() = runTest {
        val chapterDir = offlineManager.getOfflineMangaChapterDir("manga_del", 2).apply { mkdirs() }
        val pageFile = File(chapterDir, "page_1.jpg").apply { writeText("fake_jpg_bytes") }
        assertTrue(pageFile.exists())

        val key = "manga:manga_del:2"
        db.offlineDao().upsertDownload(
            OfflineDownloadEntity(
                downloadKey = key,
                mediaId = "manga_del",
                episodeNumber = 2,
                episodeTitle = "Ch 2",
                mediaTitle = "Manga Del",
                section = MediaSection.MANGA.name,
                category = "Manga Scans",
                posterUrl = "",
                localFilePath = chapterDir.absolutePath,
                totalBytes = 100L,
                downloadedBytes = 100L,
                status = DownloadStatus.COMPLETED.name,
                durationMinutes = 1
            )
        )

        offlineManager.cancelDownload(key)
        // Allow IO coroutine on OfflineDownloadManager scope to complete both directory and DB cleanup
        val deadline = System.currentTimeMillis() + 5000L
        while ((chapterDir.exists() || db.offlineDao().getDownload(key) != null) && System.currentTimeMillis() < deadline) {
            Thread.sleep(25L)
        }
        assertFalse("Manga chapter directory should be recursively deleted", chapterDir.exists())
        assertNull(db.offlineDao().getDownload(key))
    }

    @Test
    fun `dynamic catalog repository enforces https and validates json payloads`() = runTest {
        val httpResult = dynamicCatalogRepository.fetchRemoteCatalog("http://example.com/feed.json")
        assertTrue(httpResult.isFailure)
        assertTrue(httpResult.exceptionOrNull()?.message?.contains("https://") == true)

        val emptyResult = dynamicCatalogRepository.parseCatalogPayload("   ")
        assertTrue(emptyResult.isFailure)

        val singleItemResult = dynamicCatalogRepository.parseCatalogPayload(DynamicCatalogRepository.sampleJsonTemplate)
        assertTrue(singleItemResult.isSuccess)
        assertEquals("Nouveau Film Faso", singleItemResult.getOrThrow().items.first().title)
    }

    @Test
    fun `viewModel recordPlaybackProgress ignores trailers but saves regular titles`() = runTest(testDispatcher) {
        repository.ensureInitialized()
        val viewModel = FasoCinemaViewModel(
            repository = repository,
            offlineManager = offlineManager,
            dynamicCatalogRepository = dynamicCatalogRepository
        )

        val trailerMedia = CatalogMedia(id = "trailer_film_1", title = "Bande-annonce")
        viewModel.recordPlaybackProgress(trailerMedia, episodeNumber = 1, progressSeconds = 30L, durationSeconds = 90L)
        testDispatcher.scheduler.advanceUntilIdle()
        assertNull(db.offlineDao().getWatchHistoryEntry("trailer_film_1"))

        val mainMedia = CatalogMedia(id = "film_1", title = "Film Principal", durationMinutes = 90L)
        viewModel.recordPlaybackProgress(mainMedia, episodeNumber = 1, progressSeconds = 45L, durationSeconds = 5400L)
        testDispatcher.scheduler.advanceUntilIdle()
        val saved = db.offlineDao().getWatchHistoryEntry("film_1")
        assertNotNull(saved)
        assertEquals(45L, saved?.progressSeconds)
        viewModel.viewModelScope.cancel()
        offlineManager.shutdown()
        Thread.sleep(100L)
    }

    @Test
    fun `manga chapter directory download is never mistaken for a playable offline video`() {
        val chapterDir = offlineManager.getOfflineMangaChapterDir("manga_collision", 1).apply { mkdirs() }
        File(chapterDir, "page_1.jpg").writeText("scan_bytes")

        val mangaDownload = OfflineDownloadEntity(
            downloadKey = "manga:manga_collision:1",
            mediaId = "manga_collision",
            episodeNumber = 1,
            episodeTitle = "Chapitre 1",
            mediaTitle = "La Lame du Soleil",
            section = MediaSection.MANGA.name,
            category = "Manga Scans",
            posterUrl = "",
            localFilePath = chapterDir.absolutePath,
            totalBytes = 1024L,
            downloadedBytes = 1024L,
            status = DownloadStatus.COMPLETED.name,
            durationMinutes = 4,
            qualityLabel = "SCANS"
        )
        assertTrue(mangaDownload.isMangaChapterDownload)
        assertFalse(mangaDownload.isPlayableOfflineVideoFile())

        val videoFile = File(context.filesDir, "offline_media/manga_collision_1.mp4").apply {
            parentFile?.mkdirs()
            writeText("mp4_bytes")
        }
        val videoDownload = OfflineDownloadEntity(
            downloadKey = "manga_collision:1",
            mediaId = "manga_collision",
            episodeNumber = 1,
            episodeTitle = "Épisode 1",
            mediaTitle = "La Lame du Soleil",
            section = MediaSection.MANGA.name,
            category = "Shonen",
            posterUrl = "",
            localFilePath = videoFile.absolutePath,
            totalBytes = 1024L,
            downloadedBytes = 1024L,
            status = DownloadStatus.COMPLETED.name,
            durationMinutes = 24,
            qualityLabel = "720p"
        )
        assertFalse(videoDownload.isMangaChapterDownload)
        assertTrue(videoDownload.isPlayableOfflineVideoFile())
    }

    @Test
    fun `viewModel resumeDownload routes failed manga chapter to manga download and rejects http publish`() = runTest(testDispatcher) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val caps = org.robolectric.shadows.ShadowNetworkCapabilities.newInstance()
        org.robolectric.Shadows.shadowOf(caps).addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
        org.robolectric.Shadows.shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, caps)

        repository.ensureInitialized()
        val mangaMedia = CatalogMedia(
            id = "manga_resume_test",
            title = "Manga Test",
            section = MediaSection.MANGA.name,
            category = "Shonen",
            videoUrl = "https://example.com/anime.mp4",
            mangaChapters = listOf(
                MangaChapter(
                    number = 1,
                    title = "Chapitre 1",
                    pages = listOf(MangaPage(1, "http://insecure.example.com/p1.jpg", "Ouverture", "Scène"))
                )
            )
        )
        repository.publishCatalogMedia(mangaMedia)
        val viewModel = FasoCinemaViewModel(
            repository = repository,
            offlineManager = offlineManager,
            dynamicCatalogRepository = dynamicCatalogRepository
        )
        viewModel.catalog.first { items -> items.any { it.id == "manga_resume_test" } }

        val chapterDir = offlineManager.getOfflineMangaChapterDir("manga_resume_test", 1)
        val failedMangaDl = OfflineDownloadEntity(
            downloadKey = "manga:manga_resume_test:1",
            mediaId = "manga_resume_test",
            episodeNumber = 1,
            episodeTitle = "Chapitre 1",
            mediaTitle = "Manga Test",
            section = MediaSection.MANGA.name,
            category = "Manga Scans",
            posterUrl = "",
            localFilePath = chapterDir.absolutePath,
            totalBytes = 1000L,
            downloadedBytes = 0L,
            status = DownloadStatus.FAILED.name,
            durationMinutes = 1,
            qualityLabel = "SCANS"
        )
        viewModel.resumeDownload(failedMangaDl)
        testDispatcher.scheduler.advanceUntilIdle()
        // Routed to startMangaChapterDownload: rejects insecure chapter pages with "planches du manga" message
        // instead of creating a video download entry.
        assertTrue(
            "Unexpected statusMessage: ${viewModel.statusMessage.value}",
            viewModel.statusMessage.value?.contains("planches", ignoreCase = true) == true
        )
        assertNull(db.offlineDao().getDownload("manga_resume_test:1"))

        var publishCalled = false
        viewModel.publishCinemaMedia(
            CatalogMedia(
                id = "http_pub",
                title = "HTTP Film",
                synopsis = "Un synopsis suffisamment long",
                videoUrl = "http://insecure.example.com/movie.mp4"
            )
        ) {
            publishCalled = true
        }
        testDispatcher.scheduler.advanceUntilIdle()
        assertFalse(publishCalled)
        assertTrue(viewModel.statusMessage.value?.contains("https://", ignoreCase = true) == true)

        viewModel.viewModelScope.cancel()
        offlineManager.shutdown()
        Thread.sleep(100L)
    }

    @Test
    fun `googleSignInHelper handles optional Firebase web client id and missing resource gracefully`() = runTest {
        // Firebase configuration is intentionally optional for a local Debug build.
        // When google-services.json is supplied, validate the generated Web OAuth client ID.
        // When it is absent, Google Sign-In must fail gracefully instead of breaking the build.
        val resolved = GoogleSignInHelper.resolveWebClientId(context)
        if (resolved != null) {
            assertTrue(
                "default_web_client_id doit être un OAuth Web Client ID valide",
                resolved.endsWith(".apps.googleusercontent.com")
            )
        } else {
            val signInWithoutFirebaseConfig = GoogleSignInHelper.signInWithGoogle(context)
            assertTrue(signInWithoutFirebaseConfig.isFailure)
            assertTrue(
                signInWithoutFirebaseConfig.exceptionOrNull()?.message
                    ?.contains("default_web_client_id", ignoreCase = true) == true
            )
        }

        val emptyResContext = object : ContextWrapper(context) {
            override fun getPackageName(): String = "com.example.missing.firebase"
            override fun getResources(): Resources = super.getResources()
        }
        assertNull(GoogleSignInHelper.resolveWebClientId(emptyResContext))
        val signInResult = GoogleSignInHelper.signInWithGoogle(emptyResContext)
        assertTrue(signInResult.isFailure)
        assertTrue(
            signInResult.exceptionOrNull()?.message?.contains("default_web_client_id", ignoreCase = true) == true
        )
    }

    private fun sampleDownload(key: String, status: DownloadStatus) = OfflineDownloadEntity(
        downloadKey = key,
        mediaId = "m1",
        episodeNumber = 1,
        episodeTitle = "Ep 1",
        mediaTitle = "Titre",
        section = MediaSection.FILMS.name,
        category = "Action",
        posterUrl = "",
        localFilePath = "/tmp/$key.mp4",
        totalBytes = 1000L,
        downloadedBytes = 250L,
        status = status.name,
        durationMinutes = 90
    )
}
