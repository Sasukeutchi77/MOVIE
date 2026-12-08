package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.catalog.DynamicCatalogRepository
import com.example.data.local.DownloadStatus
import com.example.data.local.FasoCinemaDatabase
import com.example.data.local.FasoCinemaLocalRepository
import com.example.data.local.OfflineDownloadManager
import com.example.data.model.AccountRole
import com.example.data.model.CatalogMedia
import com.example.data.model.DownloadQuality
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaSection
import com.example.data.model.UiState
import com.example.data.model.UpcomingRelease
import com.example.data.remote.FirestoreCloudRepository
import com.example.notifications.ReminderNotificationHelper
import com.example.ui.FasoCinemaViewModel
import com.example.ui.components.WatchPartyLobbyDialog
import com.example.ui.screens.CinemaStudioScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MangaReaderScreen
import com.example.ui.screens.MediaDetailScreen
import com.example.ui.screens.OfflineScreen
import com.example.ui.screens.ProfileAndSubscriptionScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.findActivity
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.FasoCinemaTheme
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FasoCinemaTheme {
                FasoCinemaAppShell()
            }
        }
    }
}

private enum class MainTab(
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    EXPLORE(R.string.nav_explore, Icons.Filled.Explore, Icons.Outlined.Explore),
    OFFLINE(R.string.nav_offline, Icons.Filled.CloudDownload, Icons.Outlined.CloudDownload),
    STUDIO(R.string.nav_studio, Icons.Filled.MovieCreation, Icons.Outlined.MovieCreation),
    PROFILE(R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person)
}

private data class ActivePlayRequest(
    val media: CatalogMedia,
    val episodeNumber: Int,
    val quality: DownloadQuality
)

@Composable
fun FasoCinemaAppShell() {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val viewModel: FasoCinemaViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val roomDb = FasoCinemaDatabase.getInstance(app)
                val dao = roomDb.offlineDao()
                val repository = FasoCinemaLocalRepository(dao)
                val offlineManager = OfflineDownloadManager(app, dao)
                val dynamicCatalogRepository = DynamicCatalogRepository(app)
                val cloudRepository = FirestoreCloudRepository(app)
                FasoCinemaViewModel(
                    repository = repository,
                    offlineManager = offlineManager,
                    dynamicCatalogRepository = dynamicCatalogRepository,
                    cloudRepository = cloudRepository
                )
            }
        }
    )

    val userAccountState by viewModel.userAccountState.collectAsStateWithLifecycle()
    val userAccount = (userAccountState as? UiState.Success)?.data
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val activeProfileId by viewModel.activeProfileId.collectAsStateWithLifecycle()
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val isCatalogLoading by viewModel.isCatalogLoading.collectAsStateWithLifecycle()
    val catalogError by viewModel.catalogError.collectAsStateWithLifecycle()
    val catalogSourceName by viewModel.catalogSourceName.collectAsStateWithLifecycle()
    val catalogFeedUrl by viewModel.catalogFeedUrl.collectAsStateWithLifecycle()
    val upcomingReleases by viewModel.upcomingReleases.collectAsStateWithLifecycle()
    val recommendations by viewModel.recommendations.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val availableStorageBytes by viewModel.availableStorageBytes.collectAsStateWithLifecycle()
    val smartDownloadsEnabled by viewModel.smartDownloadsEnabled.collectAsStateWithLifecycle()
    val deleteWatchedAfterSmartDownload by viewModel.deleteWatchedAfterSmartDownload.collectAsStateWithLifecycle()
    val activeWatchPartyRoom by viewModel.activeWatchPartyRoom.collectAsStateWithLifecycle()
    val watchPartyMessages by viewModel.watchPartyMessages.collectAsStateWithLifecycle()
    val reviews by viewModel.reviews.collectAsStateWithLifecycle()
    val reminderIds by viewModel.reminderIds.collectAsStateWithLifecycle()
    val isNetworkConnected by viewModel.isNetworkConnected.collectAsStateWithLifecycle()
    val manualOfflineMode by viewModel.manualOfflineMode.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isActionLoading by viewModel.isActionLoading.collectAsStateWithLifecycle()

    val isOfflineActive = manualOfflineMode || !isNetworkConnected
    val downloadQuality = userAccount?.downloadQualityEnum() ?: DownloadQuality.STANDARD
    val wifiOnlyDownloads = userAccount?.wifiOnlyDownloads ?: false
    val availableStorageLabel = remember(availableStorageBytes) {
        viewModel.formatStorageSize(availableStorageBytes)
    }
    val watchlistIds = remember(watchlist) { watchlist.map { it.mediaId }.toSet() }
    val watchlistMedia = remember(catalog, watchlistIds) { catalog.filter { it.id in watchlistIds } }
    val completedDownloadsCount = remember(downloads) {
        downloads.count { it.status == DownloadStatus.COMPLETED.name }
    }
    var selectedTab by remember { mutableStateOf(MainTab.HOME) }
    var detailMedia by remember { mutableStateOf<CatalogMedia?>(null) }
    var playingState by remember { mutableStateOf<ActivePlayRequest?>(null) }
    var mangaReaderState by remember { mutableStateOf<Pair<CatalogMedia, Int>?>(null) }
    var showWatchPartyLobby by remember { mutableStateOf(false) }
    var watchPartyPreselected by remember { mutableStateOf<Pair<CatalogMedia?, Int>>(null to 1) }
    var isInPipMode by remember { mutableStateOf(false) }

    val mangaTitlesStarted = remember(catalog, mangaReaderState, downloads) {
        catalog.count { it.sectionEnum() == MediaSection.MANGA && viewModel.getSavedMangaProgress(it.id) != null }
    }

    // Track Pending Reminder Notification after POST_NOTIFICATIONS runtime request
    var pendingNotificationRelease by remember { mutableStateOf<UpcomingRelease?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingNotificationRelease
        pendingNotificationRelease = null
        if (granted && pending != null) {
            ReminderNotificationHelper.showReminderConfirmation(
                context = context,
                releaseId = pending.id,
                title = pending.title,
                releaseDateLabel = pending.releaseDateLabel
            )
        }
    }

    val handleToggleReminder: (UpcomingRelease) -> Unit = { release ->
        viewModel.toggleUpcomingReminder(release) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !ReminderNotificationHelper.hasNotificationPermission(context)
            ) {
                pendingNotificationRelease = release
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                ReminderNotificationHelper.showReminderConfirmation(
                    context = context,
                    releaseId = release.id,
                    title = release.title,
                    releaseDateLabel = release.releaseDateLabel
                )
            }
        }
    }

    // Track Picture-in-Picture mode changes
    DisposableEffect(activity) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { info ->
            isInPipMode = info.isInPictureInPictureMode
        }
        activity?.addOnPictureInPictureModeChangedListener(listener)
        onDispose {
            activity?.removeOnPictureInPictureModeChangedListener(listener)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // 1. Fullscreen Video Player Screen (supports HLS/MP4, 480p/720p/1080p switch, PiP, Touch Lock, Gestures, Auto-Next, Watch Party)
    val activePlay = playingState
    if (activePlay != null) {
        val savedEntry = watchHistory.firstOrNull {
            it.mediaId == activePlay.media.id && it.episodeNumber.toInt() == activePlay.episodeNumber
        }
        val initialPosSec = if (savedEntry != null && savedEntry.progressFraction in 0.02f..0.95f) {
            savedEntry.progressSeconds
        } else {
            0L
        }
        VideoPlayerScreen(
            media = activePlay.media,
            initialEpisodeNumber = activePlay.episodeNumber,
            initialQuality = activePlay.quality,
            initialPositionSeconds = initialPosSec,
            downloads = downloads,
            isOfflineMode = isOfflineActive,
            isInPipMode = isInPipMode,
            watchPartyRoom = activeWatchPartyRoom,
            currentUserId = firebaseUser?.uid.orEmpty(),
            watchPartyMessages = watchPartyMessages,
            onSyncWatchParty = { playing, posMs, epNum ->
                viewModel.syncWatchPartyPlayback(playing, posMs, epNum)
            },
            onSendWatchPartyMessage = { text -> viewModel.sendWatchPartyMessage(text) },
            onLeaveWatchParty = { viewModel.leaveOrEndWatchParty() },
            onProgressUpdate = { epNum, posSec, durSec ->
                viewModel.recordPlaybackProgress(activePlay.media, epNum, posSec, durSec)
            },
            onBack = {
                if (activeWatchPartyRoom != null) viewModel.leaveOrEndWatchParty()
                playingState = null
            }
        )
        return
    }

    // 2. Manga Scan / Chapter Reader Screen
    val activeManga = mangaReaderState
    if (activeManga != null) {
        val initialMangaPage = remember(activeManga.first.id, activeManga.second) {
            viewModel.getSavedMangaPageForChapter(activeManga.first.id, activeManga.second)
        }
        val isOfflineReady = downloads.any {
            it.downloadKey == "manga:${activeManga.first.id}:${activeManga.second}" &&
                it.status == DownloadStatus.COMPLETED.name
        }
        MangaReaderScreen(
            media = activeManga.first,
            initialChapterNumber = activeManga.second,
            initialPageIndex = initialMangaPage,
            isOfflineReady = isOfflineReady,
            resolveLocalPageFile = { chNum, pgNum ->
                viewModel.getOfflineMangaPageFile(activeManga.first.id, chNum, pgNum)
            },
            onPageProgressChanged = { chNum, pgIdx ->
                viewModel.saveMangaProgress(activeManga.first.id, chNum, pgIdx)
            },
            onBack = { mangaReaderState = null }
        )
        return
    }

    // 3. Detail Screen when a title is selected
    val activeDetail = detailMedia
    if (activeDetail != null) {
        val freshMedia = catalog.firstOrNull { it.id == activeDetail.id } ?: activeDetail
        val historyEntry = watchHistory.firstOrNull { it.mediaId == freshMedia.id }
        val isLiked = historyEntry?.liked ?: false
        val savedMangaProgress = remember(freshMedia.id, mangaReaderState) {
            viewModel.getSavedMangaProgress(freshMedia.id)
        }
        val similar = remember(catalog, freshMedia) {
            catalog.filter {
                it.id != freshMedia.id &&
                    (it.section == freshMedia.section || it.category == freshMedia.category)
            }.take(8)
        }
        MediaDetailScreen(
            media = freshMedia,
            similarMedia = similar,
            reviews = reviews,
            inWatchlist = freshMedia.id in watchlistIds,
            isLiked = isLiked,
            watchProgress = historyEntry,
            downloads = downloads,
            defaultQuality = downloadQuality,
            availableStorageLabel = availableStorageLabel,
            savedMangaProgress = savedMangaProgress,
            onBack = { detailMedia = null },
            onPlayEpisode = { ep, quality ->
                viewModel.markMediaViewed(freshMedia.id)
                playingState = ActivePlayRequest(freshMedia, ep.number, quality)
            },
            onPlayTrailer = {
                val trailerMedia = freshMedia.copy(
                    id = "trailer_${freshMedia.id}",
                    title = "${freshMedia.title} (Extrait)",
                    episodes = listOf(
                        MediaEpisode(1, "Bande-annonce officielle", 2, freshMedia.trailerUrl).toMap()
                    )
                )
                playingState = ActivePlayRequest(trailerMedia, 1, downloadQuality)
            },
            onStartWatchParty = { ep ->
                watchPartyPreselected = freshMedia to ep.number
                showWatchPartyLobby = true
            },
            onOpenMangaChapter = { chapterNum ->
                mangaReaderState = freshMedia to chapterNum
            },
            onDownloadMangaChapter = { chap ->
                viewModel.downloadMangaChapter(freshMedia, chap)
            },
            onDownloadEpisode = { ep, quality ->
                viewModel.downloadEpisode(freshMedia, ep, qualityOverride = quality)
            },
            onDownloadSeasonEpisodes = { eps, quality ->
                viewModel.downloadSeasonEpisodes(freshMedia, eps, qualityOverride = quality)
            },
            onDeleteDownload = { key -> viewModel.removeDownload(key) },
            onToggleWatchlist = { viewModel.toggleWatchlist(freshMedia) },
            onToggleLike = { viewModel.toggleLike(freshMedia) },
            onSubmitReview = { stars, comment ->
                viewModel.submitReview(freshMedia.id, stars, comment)
            },
            onDeleteReview = { reviewId -> viewModel.deleteReview(reviewId) },
            onSelectSimilar = { sim -> detailMedia = sim }
        )
        if (showWatchPartyLobby) {
            WatchPartyLobbyDialog(
                catalog = catalog,
                firebaseUser = firebaseUser,
                isLoading = isActionLoading,
                preselectedMedia = watchPartyPreselected.first,
                preselectedEpisodeNumber = watchPartyPreselected.second,
                onSignIn = { activity?.let { viewModel.signInWithGoogle(it) } },
                onCreateRoom = { media, epNum ->
                    viewModel.createWatchParty(media, epNum) {
                        showWatchPartyLobby = false
                        detailMedia = null
                        playingState = ActivePlayRequest(media, epNum, downloadQuality)
                    }
                },
                onJoinRoom = { code ->
                    viewModel.joinWatchParty(code) { room, found ->
                        showWatchPartyLobby = false
                        detailMedia = null
                        val fallbackStream = com.example.data.catalog.CuratedCatalog.sampleStreams.first().second
                        val epNum = room.episodeNumber.coerceAtLeast(1)
                        val target = found ?: CatalogMedia(
                            id = room.mediaId,
                            title = room.mediaTitle,
                            posterUrl = room.posterUrl,
                            videoUrl = fallbackStream,
                            episodes = listOf(
                                MediaEpisode(
                                    number = epNum,
                                    title = "Épisode $epNum",
                                    durationMinutes = 24,
                                    videoUrl = fallbackStream
                                ).toMap()
                            )
                        )
                        playingState = ActivePlayRequest(target, epNum, downloadQuality)
                    }
                },
                onDismiss = { showWatchPartyLobby = false }
            )
        }
        return
    }

    // 4. Adaptive Main Navigation Shell (100% Free Access)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        contentColor = TextPrimary
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val tabLabel = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    selectedTab = tab
                                    if (tab == MainTab.OFFLINE) viewModel.refreshAvailableStorage()
                                },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        tabLabel = tabLabel,
                                        selected = selected,
                                        completedDownloadsCount = completedDownloadsCount
                                    )
                                },
                                label = { Text(tabLabel, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CrimsonPrimary,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = CrimsonPrimary.copy(alpha = 0.16f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        contentColor = TextPrimary
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val tabLabel = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    selectedTab = tab
                                    if (tab == MainTab.OFFLINE) viewModel.refreshAvailableStorage()
                                },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        tabLabel = tabLabel,
                                        selected = selected,
                                        completedDownloadsCount = completedDownloadsCount
                                    )
                                },
                                label = { Text(tabLabel) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CrimsonPrimary,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = CrimsonPrimary.copy(alpha = 0.16f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                    },
                    label = "tab_content"
                ) { currentTab ->
                    when (currentTab) {
                        MainTab.HOME -> HomeScreen(
                            userAccount = userAccount,
                            profiles = profiles,
                            activeProfileId = activeProfileId,
                            catalog = catalog,
                            isCatalogLoading = isCatalogLoading,
                            catalogError = catalogError,
                            upcomingReleases = upcomingReleases,
                            reminderIds = reminderIds,
                            recommendations = recommendations,
                            watchHistory = watchHistory,
                            watchlistIds = watchlistIds,
                            downloads = downloads,
                            isOfflineMode = isOfflineActive,
                            onRetryCatalog = { viewModel.refreshDynamicCatalog() },
                            onSelectMedia = { media -> detailMedia = media },
                            onPlayMedia = { media, epNum ->
                                viewModel.markMediaViewed(media.id)
                                playingState = ActivePlayRequest(media, epNum, downloadQuality)
                            },
                            onPlayUpcomingTrailer = { release ->
                                playingState = ActivePlayRequest(release.toTrailerMedia(), 1, downloadQuality)
                            },
                            onToggleUpcomingReminder = handleToggleReminder,
                            onToggleWatchlist = { viewModel.toggleWatchlist(it) },
                            onSwitchProfile = { viewModel.switchActiveProfile(it) },
                            onOpenSubscriptions = { selectedTab = MainTab.PROFILE },
                            onOpenOfflineTab = {
                                viewModel.refreshAvailableStorage()
                                selectedTab = MainTab.OFFLINE
                            },
                            onOpenSearch = { selectedTab = MainTab.EXPLORE },
                            onOpenWatchPartyLobby = {
                                watchPartyPreselected = catalog.firstOrNull() to 1
                                showWatchPartyLobby = true
                            }
                        )

                        MainTab.EXPLORE -> ExploreScreen(
                            catalog = catalog,
                            isCatalogLoading = isCatalogLoading,
                            catalogError = catalogError,
                            upcomingReleases = upcomingReleases,
                            reminderIds = reminderIds,
                            downloads = downloads,
                            onRefreshCatalog = { viewModel.refreshDynamicCatalog() },
                            onSelectMedia = { detailMedia = it },
                            onPlayUpcomingTrailer = { release ->
                                playingState = ActivePlayRequest(release.toTrailerMedia(), 1, downloadQuality)
                            },
                            onToggleUpcomingReminder = handleToggleReminder
                        )

                        MainTab.OFFLINE -> OfflineScreen(
                            downloads = downloads,
                            catalog = catalog,
                            watchHistory = watchHistory,
                            downloadQuality = downloadQuality,
                            wifiOnlyDownloads = wifiOnlyDownloads,
                            smartDownloadsEnabled = smartDownloadsEnabled,
                            deleteWatchedAfterSmartDownload = deleteWatchedAfterSmartDownload,
                            availableStorageLabel = availableStorageLabel,
                            isNetworkConnected = isNetworkConnected,
                            manualOfflineMode = manualOfflineMode,
                            onToggleManualOffline = { viewModel.toggleManualOfflineMode(it) },
                            onUpdateDownloadPreferences = { q, wifi -> viewModel.updateDownloadPreferences(q, wifi) },
                            onToggleSmartDownloads = { viewModel.setSmartDownloadsEnabled(it) },
                            onToggleDeleteWatched = { viewModel.setDeleteWatchedAfterSmartDownload(it) },
                            onPlayOffline = { media, epNum ->
                                playingState = ActivePlayRequest(media, epNum, downloadQuality)
                            },
                            onOpenMangaChapter = { media, chNum -> mangaReaderState = media to chNum },
                            onQuickDownload = { media, ep -> viewModel.downloadEpisode(media, ep) },
                            onPauseDownload = { viewModel.pauseDownload(it) },
                            onResumeDownload = { viewModel.resumeDownload(it) },
                            onCancelDownload = { viewModel.cancelDownload(it) },
                            onRetryDownload = { dl -> viewModel.retryDownload(dl) },
                            onDeleteDownload = { viewModel.removeDownload(it) },
                            onBrowseCatalog = { selectedTab = MainTab.EXPLORE }
                        )

                        MainTab.STUDIO -> CinemaStudioScreen(
                            userAccount = userAccount,
                            firebaseUser = firebaseUser,
                            currentUserId = firebaseUser?.uid ?: "local_user",
                            catalog = catalog,
                            reviews = reviews,
                            isActionLoading = isActionLoading,
                            catalogFeedUrl = catalogFeedUrl,
                            catalogSourceName = catalogSourceName,
                            onSignInGoogle = { activity?.let { viewModel.signInWithGoogle(it) } },
                            onSignOutGoogle = { viewModel.signOutGoogle(context) },
                            onUpdateCatalogFeedUrl = { viewModel.updateCatalogFeedUrl(it) },
                            onImportCatalogJson = { rawJson, onDone ->
                                viewModel.importCatalogFromJson(rawJson, onDone)
                            },
                            onActivateCinemaAccount = { studioName ->
                                viewModel.updateAccountRole(AccountRole.CINEMA, studioName)
                            },
                            onPublishMedia = { media, onDone ->
                                viewModel.publishCinemaMedia(media, onDone)
                            },
                            onAddEpisodeToSeries = { media, seasonNum, epTitle, durMin, rawUrl, introStart, introEnd, onDone ->
                                viewModel.addEpisodeToSeries(
                                    media = media,
                                    seasonNumber = seasonNum,
                                    episodeTitle = epTitle,
                                    durationMinutes = durMin,
                                    rawVideoUrl = rawUrl,
                                    introStartSec = introStart,
                                    introEndSec = introEnd,
                                    onSuccess = onDone
                                )
                            },
                            onDeleteMedia = { viewModel.deletePublishedMedia(it) },
                            onSelectMedia = { detailMedia = it }
                        )

                        MainTab.PROFILE -> ProfileAndSubscriptionScreen(
                            userAccount = userAccount,
                            firebaseUser = firebaseUser,
                            isAuthLoading = isActionLoading,
                            profiles = profiles,
                            activeProfileId = activeProfileId,
                            watchlistItems = watchlistMedia,
                            watchHistory = watchHistory,
                            downloads = downloads,
                            catalog = catalog,
                            mangaTitlesStarted = mangaTitlesStarted,
                            completedDownloadsCount = completedDownloadsCount,
                            onSignInGoogle = { activity?.let { viewModel.signInWithGoogle(it) } },
                            onSignOutGoogle = { viewModel.signOutGoogle(context) },
                            onUpdateDisplayName = { viewModel.updateDisplayName(it) },
                            onUpdateRole = { role, studioName -> viewModel.updateAccountRole(role, studioName) },
                            onToggleFavoriteGenre = { genre, current -> viewModel.toggleFavoriteGenre(genre, current) },
                            onSaveSubProfile = { id, name, kids, color, pin ->
                                viewModel.saveSubProfile(id, name, kids, color, pin)
                            },
                            onDeleteSubProfile = { viewModel.deleteSubProfile(it) },
                            onSwitchProfile = { viewModel.switchActiveProfile(it) },
                            onSelectMedia = { detailMedia = it }
                        )
                    }
                }
            }
        }

        if (showWatchPartyLobby) {
            WatchPartyLobbyDialog(
                catalog = catalog,
                firebaseUser = firebaseUser,
                isLoading = isActionLoading,
                preselectedMedia = watchPartyPreselected.first,
                preselectedEpisodeNumber = watchPartyPreselected.second,
                onSignIn = { activity?.let { viewModel.signInWithGoogle(it) } },
                onCreateRoom = { media, epNum ->
                    viewModel.createWatchParty(media, epNum) {
                        showWatchPartyLobby = false
                        playingState = ActivePlayRequest(media, epNum, downloadQuality)
                    }
                },
                onJoinRoom = { code ->
                    viewModel.joinWatchParty(code) { room, found ->
                        showWatchPartyLobby = false
                        val fallbackStream = com.example.data.catalog.CuratedCatalog.sampleStreams.first().second
                        val epNum = room.episodeNumber.coerceAtLeast(1)
                        val target = found ?: CatalogMedia(
                            id = room.mediaId,
                            title = room.mediaTitle,
                            posterUrl = room.posterUrl,
                            videoUrl = fallbackStream,
                            episodes = listOf(
                                MediaEpisode(
                                    number = epNum,
                                    title = "Épisode $epNum",
                                    durationMinutes = 24,
                                    videoUrl = fallbackStream
                                ).toMap()
                            )
                        )
                        playingState = ActivePlayRequest(target, epNum, downloadQuality)
                    }
                },
                onDismiss = { showWatchPartyLobby = false }
            )
        }
    }
}

private fun UpcomingRelease.toTrailerMedia(): CatalogMedia = CatalogMedia(
    id = "trailer_$id",
    creatorName = studioName,
    title = "$title (Bande-annonce)",
    synopsis = synopsis,
    section = section.name,
    category = category,
    posterUrl = posterUrl,
    backdropUrl = posterUrl,
    videoUrl = trailerUrl,
    trailerUrl = trailerUrl,
    episodes = listOf(MediaEpisode(1, "Bande-annonce officielle", 2, trailerUrl).toMap())
)

@Composable
private fun TabIconWithBadge(
    tab: MainTab,
    tabLabel: String,
    selected: Boolean,
    completedDownloadsCount: Int
) {
    if (tab == MainTab.OFFLINE && completedDownloadsCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = EmeraldOffline, contentColor = ObsidianBlack) {
                    Text("$completedDownloadsCount")
                }
            }
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tabLabel
            )
        }
    } else {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tabLabel
        )
    }
}
