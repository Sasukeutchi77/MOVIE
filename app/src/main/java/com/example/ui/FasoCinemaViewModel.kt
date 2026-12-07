package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.catalog.CuratedCatalog
import com.example.data.catalog.DynamicCatalogRepository
import com.example.data.catalog.RecommendationEngine
import com.example.data.local.DownloadStatus
import com.example.data.local.FasoCinemaLocalRepository
import com.example.data.local.OfflineDownloadEntity
import com.example.data.local.OfflineDownloadManager
import com.example.data.model.AccountRole
import com.example.data.model.CatalogMedia
import com.example.data.model.DownloadQuality
import com.example.data.model.MangaChapter
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaReview
import com.example.data.model.RecommendedMedia
import com.example.data.model.UiState
import com.example.data.model.UpcomingRelease
import com.example.data.model.UserAccount
import com.example.data.model.ViewerProfile
import com.example.data.model.WatchHistoryEntry
import com.example.data.model.WatchlistEntry
import com.example.data.remote.FirestoreCloudRepository
import com.example.data.remote.GoogleSignInHelper
import com.example.data.remote.MuxApiService
import com.example.data.remote.MuxAssetSummary
import com.example.data.remote.MuxMediaHelper
import com.example.data.remote.WatchPartyMessage
import com.example.data.remote.WatchPartyRoom
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@OptIn(ExperimentalCoroutinesApi::class)
class FasoCinemaViewModel(
    private val repository: FasoCinemaLocalRepository,
    private val offlineManager: OfflineDownloadManager,
    private val dynamicCatalogRepository: DynamicCatalogRepository,
    private val muxApiService: MuxApiService = MuxApiService(),
    private val cloudRepository: FirestoreCloudRepository? = null
) : ViewModel() {

    private val _manualOfflineMode = MutableStateFlow(false)
    val manualOfflineMode: StateFlow<Boolean> = _manualOfflineMode.asStateFlow()

    private val _activeProfileId = MutableStateFlow("principal")
    val activeProfileId: StateFlow<String> = _activeProfileId.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isActionLoading = MutableStateFlow(false)
    val isActionLoading: StateFlow<Boolean> = _isActionLoading.asStateFlow()

    private val _isCatalogLoading = MutableStateFlow(true)
    val isCatalogLoading: StateFlow<Boolean> = _isCatalogLoading.asStateFlow()

    private val _catalogError = MutableStateFlow<String?>(null)
    val catalogError: StateFlow<String?> = _catalogError.asStateFlow()

    private val _catalogSourceName = MutableStateFlow("Catalogue JSON Faso.cinema")
    val catalogSourceName: StateFlow<String> = _catalogSourceName.asStateFlow()

    private val _catalogFeedUrl = MutableStateFlow(dynamicCatalogRepository.getSavedFeedUrl())
    val catalogFeedUrl: StateFlow<String> = _catalogFeedUrl.asStateFlow()

    private val _dynamicCatalogItems = MutableStateFlow<List<CatalogMedia>>(emptyList())
    private val _dynamicUpcoming = MutableStateFlow<List<UpcomingRelease>>(CuratedCatalog.upcomingReleases)
    val upcomingReleases: StateFlow<List<UpcomingRelease>> = _dynamicUpcoming.asStateFlow()

    private val _availableStorageBytes = MutableStateFlow(offlineManager.getAvailableStorageBytes())
    val availableStorageBytes: StateFlow<Long> = _availableStorageBytes.asStateFlow()

    private val _smartDownloadsEnabled = MutableStateFlow(offlineManager.isSmartDownloadsEnabled())
    val smartDownloadsEnabled: StateFlow<Boolean> = _smartDownloadsEnabled.asStateFlow()

    private val _deleteWatchedAfterSmartDownload = MutableStateFlow(offlineManager.isDeleteWatchedEnabled())
    val deleteWatchedAfterSmartDownload: StateFlow<Boolean> = _deleteWatchedAfterSmartDownload.asStateFlow()

    private val smartTriggeredKeys = ConcurrentHashMap.newKeySet<String>()

    val isMuxApiConfigured: Boolean = muxApiService.isConfigured()

    private val _muxAssets = MutableStateFlow<List<MuxAssetSummary>>(emptyList())
    val muxAssets: StateFlow<List<MuxAssetSummary>> = _muxAssets.asStateFlow()

    private val _isMuxLoading = MutableStateFlow(false)
    val isMuxLoading: StateFlow<Boolean> = _isMuxLoading.asStateFlow()

    private val _muxUploadStage = MutableStateFlow<String?>(null)
    val muxUploadStage: StateFlow<String?> = _muxUploadStage.asStateFlow()

    private val _muxUploadProgress = MutableStateFlow<Float?>(null)
    val muxUploadProgress: StateFlow<Float?> = _muxUploadProgress.asStateFlow()

    val firebaseUser: StateFlow<FirebaseUser?> = GoogleSignInHelper.authStateFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            initialValue = GoogleSignInHelper.currentUser()
        )

    private val cloudCatalogFlow = firebaseUser.flatMapLatest { user ->
        if (user == null || cloudRepository == null) {
            flowOf(emptyList())
        } else {
            cloudRepository.observeCloudCatalog()
        }
    }

    private val _activeWatchPartyRoomId = MutableStateFlow<String?>(null)
    val activeWatchPartyRoom: StateFlow<WatchPartyRoom?> = combine(
        _activeWatchPartyRoomId,
        firebaseUser
    ) { roomId, user ->
        roomId to user
    }.flatMapLatest { (roomId, user) ->
        if (roomId.isNullOrBlank() || user == null || cloudRepository == null) {
            flowOf(null)
        } else {
            cloudRepository.observeWatchPartyRoom(roomId)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
        initialValue = null
    )

    val watchPartyMessages: StateFlow<List<WatchPartyMessage>> = combine(
        _activeWatchPartyRoomId,
        firebaseUser
    ) { roomId, user ->
        roomId to user
    }.flatMapLatest { (roomId, user) ->
        if (roomId.isNullOrBlank() || user == null || cloudRepository == null) {
            flowOf(emptyList())
        } else {
            cloudRepository.observeWatchPartyMessages(roomId, user.uid)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
        initialValue = emptyList()
    )

    val isNetworkConnected: StateFlow<Boolean> = offlineManager.observeNetworkConnected()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            initialValue = true
        )

    val userAccountState: StateFlow<UiState<UserAccount?>> = repository.observeUserAccount()
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            initialValue = UiState.Loading
        )

    val profiles: StateFlow<List<ViewerProfile>> = repository.observeProfiles()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            initialValue = emptyList()
        )

    val watchHistory: StateFlow<List<WatchHistoryEntry>> = repository.observeWatchHistory()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            initialValue = emptyList()
        )

    val watchlist: StateFlow<List<WatchlistEntry>> = repository.observeWatchlist()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            initialValue = emptyList()
        )

    val downloads: StateFlow<List<OfflineDownloadEntity>> = offlineManager.downloadsFlow
        .onEach { _availableStorageBytes.value = offlineManager.getAvailableStorageBytes() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            initialValue = emptyList()
        )

    val reviews: StateFlow<List<MediaReview>> = repository.observeAllReviews()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            initialValue = emptyList()
        )

    val reminderIds: StateFlow<Set<String>> = repository.observeReminderIds()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            initialValue = emptySet()
        )

    private val publishedCatalogFlow = repository.observePublishedCatalog()
        .onEach { published ->
            val base = _dynamicCatalogItems.value.ifEmpty { CuratedCatalog.items }
            offlineManager.cacheCatalog(mergeCatalog(published, base))
        }

    val catalog: StateFlow<List<CatalogMedia>> = combine(
        publishedCatalogFlow,
        cloudCatalogFlow,
        _dynamicCatalogItems,
        offlineManager.cachedCatalogFlow,
        isNetworkConnected,
        manualOfflineMode
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val published = arr[0] as List<CatalogMedia>
        @Suppress("UNCHECKED_CAST")
        val cloud = arr[1] as List<CatalogMedia>
        @Suppress("UNCHECKED_CAST")
        val dynamicBase = arr[2] as List<CatalogMedia>
        @Suppress("UNCHECKED_CAST")
        val cached = arr[3] as List<CatalogMedia>
        val connected = arr[4] as Boolean
        val manualOffline = arr[5] as Boolean

        val base = dynamicBase.ifEmpty { CuratedCatalog.items }
        val localAndCloud = mergeCatalog(cloud, published)
        if (!connected || manualOffline) {
            mergeCatalog(localAndCloud, mergeCatalog(cached, base))
        } else {
            mergeCatalog(localAndCloud, base)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
        initialValue = emptyList()
    )

    val recommendations: StateFlow<List<RecommendedMedia>> = combine(
        catalog,
        userAccountState,
        watchHistory,
        watchlist
    ) { items, accountState, history, saved ->
        val genres = (accountState as? UiState.Success)?.data?.favoriteGenres ?: emptyList()
        val savedIds = saved.map { it.mediaId }.toSet()
        RecommendationEngine.computeRecommendations(items, genres, history, savedIds)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            refreshDynamicCatalog(silent = true)
        }
        if (isMuxApiConfigured) {
            refreshMuxAssets(silent = true)
        }
    }

    fun formatStorageSize(bytes: Long): String = offlineManager.formatStorageSize(bytes)

    fun refreshAvailableStorage() {
        _availableStorageBytes.value = offlineManager.getAvailableStorageBytes()
    }

    fun dismissCatalogError() {
        _catalogError.value = null
    }

    fun signInWithGoogle(activityContext: Context, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val result = GoogleSignInHelper.signInWithGoogle(activityContext)
            result.onSuccess { user ->
                val current = (userAccountState.value as? UiState.Success)?.data ?: UserAccount()
                val updatedAccount = if (!user.displayName.isNullOrBlank() && current.displayName == "Cinéphile Faso") {
                    repository.updateDisplayName(user.displayName!!)
                    current.copy(displayName = user.displayName!!)
                } else current
                runCatching {
                    cloudRepository?.ensureUserDocument(user.uid, updatedAccount, user.email)
                }
                _statusMessage.value = "Connecté en tant que ${user.displayName ?: user.email ?: "Cinéphile"} • Cloud actif !"
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Connexion Google impossible"
            }
            _isActionLoading.value = false
        }
    }

    fun signOutGoogle(context: Context) {
        viewModelScope.launch {
            _activeWatchPartyRoomId.value = null
            GoogleSignInHelper.signOut(context)
            _statusMessage.value = "Déconnecté du Cloud Firebase (accès local toujours disponible)"
        }
    }

    fun setSmartDownloadsEnabled(enabled: Boolean) {
        offlineManager.setSmartDownloadsEnabled(enabled)
        _smartDownloadsEnabled.value = enabled
        _statusMessage.value = if (enabled) {
            "Téléchargement intelligent activé (prochain épisode auto en Wi-Fi)"
        } else {
            "Téléchargement intelligent désactivé"
        }
    }

    fun setDeleteWatchedAfterSmartDownload(enabled: Boolean) {
        offlineManager.setDeleteWatchedEnabled(enabled)
        _deleteWatchedAfterSmartDownload.value = enabled
    }

    fun saveMangaProgress(mediaId: String, chapterNumber: Int, pageIndex: Int) {
        offlineManager.saveMangaProgress(mediaId, chapterNumber, pageIndex)
    }

    fun getSavedMangaProgress(mediaId: String): Pair<Int, Int>? =
        offlineManager.getSavedMangaProgress(mediaId)

    fun getSavedMangaPageForChapter(mediaId: String, chapterNumber: Int): Int =
        offlineManager.getSavedMangaPageForChapter(mediaId, chapterNumber)

    fun getOfflineMangaPageFile(mediaId: String, chapterNumber: Int, pageNumber: Int): File? =
        offlineManager.getOfflineMangaPageFile(mediaId, chapterNumber, pageNumber)

    fun downloadMangaChapter(media: CatalogMedia, chapter: MangaChapter) {
        val account = (userAccountState.value as? UiState.Success)?.data
        val wifiOnly = account?.wifiOnlyDownloads ?: false
        if (_manualOfflineMode.value || !isNetworkConnected.value) {
            _statusMessage.value = "Désactivez le Mode Hors-Ligne et connectez-vous pour télécharger ce chapitre"
            return
        }
        if (wifiOnly && !offlineManager.isWifiConnected()) {
            _statusMessage.value = "Option Wi-Fi uniquement activée"
            return
        }
        _statusMessage.value = "Téléchargement des scans : ${chapter.title}..."
        offlineManager.startMangaChapterDownload(
            media = media,
            chapter = chapter,
            onError = { err -> _statusMessage.value = err },
            onCompleted = {
                viewModelScope.launch {
                    repository.incrementDownloads(media.id)
                    refreshAvailableStorage()
                    _statusMessage.value = "Chapitre « ${chapter.title} » disponible hors connexion !"
                }
            }
        )
    }

    fun refreshDynamicCatalog(silent: Boolean = false) {
        viewModelScope.launch {
            _isCatalogLoading.value = true
            _catalogError.value = null

            val demoResult = dynamicCatalogRepository.loadDemoAssetCatalog()
            demoResult.onSuccess { bundle ->
                _dynamicCatalogItems.value = bundle.items
                if (bundle.upcomingReleases.isNotEmpty()) {
                    _dynamicUpcoming.value = bundle.upcomingReleases
                }
                _catalogSourceName.value = bundle.sourceName
                offlineManager.cacheCatalog(bundle.items)
            }.onFailure {
                _dynamicCatalogItems.value = CuratedCatalog.items
                offlineManager.cacheCatalog(CuratedCatalog.items)
            }

            val remoteUrl = _catalogFeedUrl.value.trim()
            if (remoteUrl.isNotEmpty()) {
                val remoteResult = dynamicCatalogRepository.fetchRemoteCatalog(remoteUrl)
                remoteResult.onSuccess { remoteBundle ->
                    if (remoteBundle.items.isNotEmpty()) {
                        _dynamicCatalogItems.value = mergeCatalog(remoteBundle.items, _dynamicCatalogItems.value)
                        if (remoteBundle.upcomingReleases.isNotEmpty()) {
                            _dynamicUpcoming.value = remoteBundle.upcomingReleases
                        }
                        _catalogSourceName.value = remoteBundle.sourceName
                        offlineManager.cacheCatalog(_dynamicCatalogItems.value)
                        if (!silent) {
                            _statusMessage.value = "Catalogue synchronisé (${remoteBundle.items.size} titres)"
                        }
                    }
                }.onFailure { err ->
                    _catalogError.value = err.message ?: "Impossible de synchroniser le catalogue distant"
                    if (!silent) {
                        _statusMessage.value = _catalogError.value
                    }
                }
            } else if (!silent) {
                _statusMessage.value = "Catalogue JSON local actualisé"
            }

            _isCatalogLoading.value = false
        }
    }

    fun updateCatalogFeedUrl(url: String) {
        val cleaned = url.trim()
        dynamicCatalogRepository.saveFeedUrl(cleaned)
        _catalogFeedUrl.value = cleaned
        if (cleaned.isNotEmpty()) {
            refreshDynamicCatalog(silent = false)
        } else {
            _catalogError.value = null
            _statusMessage.value = "Source JSON locale activée"
        }
    }

    fun importCatalogFromJson(rawJson: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val parsed = dynamicCatalogRepository.parseCatalogPayload(rawJson, bundledOnly = false)
            parsed.onSuccess { bundle ->
                if (bundle.items.isEmpty()) {
                    _statusMessage.value = "Aucun titre trouvé dans le JSON"
                } else {
                    val user = firebaseUser.value
                    bundle.items.forEach { item ->
                        val localItem = item.copy(bundledOnly = false)
                        repository.publishCatalogMedia(localItem)
                        if (user != null && cloudRepository != null) {
                            runCatching { cloudRepository.publishCatalogMedia(user.uid, localItem) }
                        }
                    }
                    _statusMessage.value = "${bundle.items.size} titre(s) importé(s) dynamiquement !"
                    onSuccess()
                }
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "JSON invalide"
            }
            _isActionLoading.value = false
        }
    }

    private fun mergeCatalog(primary: List<CatalogMedia>, fallback: List<CatalogMedia>): List<CatalogMedia> {
        val byId = LinkedHashMap<String, CatalogMedia>()
        primary.forEach { byId[it.id] = it }
        fallback.forEach { if (!byId.containsKey(it.id)) byId[it.id] = it }
        return byId.values.toList()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun toggleManualOfflineMode(enabled: Boolean) {
        _manualOfflineMode.value = enabled
        _statusMessage.value = if (enabled) {
            "Mode Hors-Ligne activé : lecture depuis vos téléchargements privés"
        } else {
            "Mode en ligne restauré"
        }
    }

    fun switchActiveProfile(profileId: String) {
        _activeProfileId.value = profileId
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            repository.updateDisplayName(name)
            val user = firebaseUser.value
            val updated = (userAccountState.value as? UiState.Success)?.data?.copy(displayName = name) ?: UserAccount(displayName = name)
            if (user != null && cloudRepository != null) {
                runCatching { cloudRepository.ensureUserDocument(user.uid, updated, user.email) }
            }
            _statusMessage.value = "Nom du profil mis à jour"
        }
    }

    fun updateDownloadPreferences(quality: DownloadQuality, wifiOnly: Boolean) {
        viewModelScope.launch {
            repository.updateDownloadPreferences(quality, wifiOnly)
            _statusMessage.value = "Qualité par défaut : ${quality.label}" + if (wifiOnly) " • Wi-Fi uniquement" else ""
        }
    }

    fun updateAccountRole(role: AccountRole, cinemaName: String) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.updateAccountRole(role, cinemaName)
            val user = firebaseUser.value
            val current = (userAccountState.value as? UiState.Success)?.data ?: UserAccount()
            if (user != null && cloudRepository != null) {
                runCatching {
                    cloudRepository.ensureUserDocument(
                        user.uid,
                        current.copy(accountRole = role.name, cinemaName = cinemaName),
                        user.email
                    )
                }
            }
            _isActionLoading.value = false
            _statusMessage.value = if (role == AccountRole.CINEMA) {
                "Compte Cinéma activé ! Vous pouvez héberger sur Mux et publier dans le Studio."
            } else {
                "Compte Normal activé."
            }
        }
    }

    fun toggleFavoriteGenre(genre: String, currentGenres: List<String>) {
        val updated = if (genre in currentGenres) {
            currentGenres.filterNot { it == genre }
        } else {
            (currentGenres + genre).take(10)
        }
        viewModelScope.launch {
            repository.updateFavoriteGenres(updated)
            val user = firebaseUser.value
            val current = (userAccountState.value as? UiState.Success)?.data ?: UserAccount()
            if (user != null && cloudRepository != null) {
                runCatching {
                    cloudRepository.ensureUserDocument(user.uid, current.copy(favoriteGenres = updated), user.email)
                }
            }
        }
    }

    fun saveSubProfile(
        profileId: String?,
        name: String,
        kidsProfile: Boolean,
        avatarColorHex: String,
        pinCode: String
    ) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.saveProfile(profileId, name, kidsProfile, avatarColorHex, pinCode)
            _isActionLoading.value = false
            _statusMessage.value = "Profil enregistré avec succès"
        }
    }

    fun deleteSubProfile(profileId: String) {
        if (profileId == "principal") {
            _statusMessage.value = "Le profil principal ne peut pas être supprimé"
            return
        }
        viewModelScope.launch {
            repository.deleteProfile(profileId)
            if (_activeProfileId.value == profileId) {
                _activeProfileId.value = "principal"
            }
            _statusMessage.value = "Profil supprimé"
        }
    }

    fun toggleWatchlist(media: CatalogMedia) {
        val isSaved = watchlist.value.any { it.mediaId == media.id }
        viewModelScope.launch {
            repository.toggleWatchlist(media, isSaved)
            _statusMessage.value = if (isSaved) "Retiré de Ma Liste" else "Ajouté à Ma Liste"
        }
    }

    fun toggleLike(media: CatalogMedia) {
        val existing = watchHistory.value.firstOrNull { it.mediaId == media.id }
        val newLiked = !(existing?.liked ?: false)
        viewModelScope.launch {
            repository.recordWatchProgress(
                media = media,
                episodeNumber = (existing?.episodeNumber ?: 1L).toInt(),
                progressSeconds = existing?.progressSeconds ?: 0L,
                durationSeconds = existing?.durationSeconds ?: (media.durationMinutes * 60L).coerceAtLeast(60L),
                likedOverride = newLiked
            )
            _statusMessage.value = if (newLiked) {
                "Ajouté aux coups de cœur — recommandations affinées !"
            } else {
                "Retiré des coups de cœur"
            }
        }
    }

    fun recordPlaybackProgress(media: CatalogMedia, episodeNumber: Int, progressSeconds: Long, durationSeconds: Long) {
        if (media.id.startsWith("trailer_")) return
        viewModelScope.launch {
            repository.recordWatchProgress(media, episodeNumber, progressSeconds, durationSeconds)

            // Smart Downloads (Auto-download next episode on Wi-Fi >= 85% + optional cleanup of watched episode)
            val fraction = if (durationSeconds > 0L) progressSeconds.toFloat() / durationSeconds.toFloat() else 0f
            if (fraction >= 0.85f && _smartDownloadsEnabled.value) {
                val nextEp = media.parsedEpisodes().firstOrNull { it.number > episodeNumber }
                if (nextEp != null && !_manualOfflineMode.value && offlineManager.isWifiConnected()) {
                    val nextKey = "${media.id}:${nextEp.number}"
                    val alreadyPresent = downloads.value.any { it.downloadKey == nextKey }
                    if (!alreadyPresent && smartTriggeredKeys.add(nextKey)) {
                        val account = (userAccountState.value as? UiState.Success)?.data
                        val quality = account?.downloadQualityEnum() ?: DownloadQuality.STANDARD
                        offlineManager.startDownload(
                            media = media,
                            episode = nextEp,
                            quality = quality,
                            onError = { smartTriggeredKeys.remove(nextKey) },
                            onCompleted = {
                                viewModelScope.launch {
                                    repository.incrementDownloads(media.id)
                                    refreshAvailableStorage()
                                    _statusMessage.value = "Téléchargement intelligent : ${nextEp.title} prêt hors-ligne !"
                                }
                            }
                        )
                    }
                }
                if (_deleteWatchedAfterSmartDownload.value) {
                    val currentKey = "${media.id}:$episodeNumber"
                    val completedCurrent = downloads.value.firstOrNull {
                        it.downloadKey == currentKey && it.status == DownloadStatus.COMPLETED.name
                    }
                    if (completedCurrent != null) {
                        offlineManager.removeDownload(currentKey)
                        refreshAvailableStorage()
                    }
                }
            }
        }
    }

    fun markMediaViewed(mediaId: String) {
        viewModelScope.launch {
            repository.incrementViews(mediaId)
        }
    }

    fun downloadEpisode(
        media: CatalogMedia,
        episode: MediaEpisode,
        qualityOverride: DownloadQuality? = null
    ) {
        val account = (userAccountState.value as? UiState.Success)?.data
        val wifiOnly = account?.wifiOnlyDownloads ?: false
        val quality = qualityOverride ?: account?.downloadQualityEnum() ?: DownloadQuality.STANDARD

        if (_manualOfflineMode.value || !isNetworkConnected.value) {
            _statusMessage.value = "Désactivez le Mode Hors-Ligne et connectez-vous pour télécharger"
            return
        }
        if (wifiOnly && !offlineManager.isWifiConnected()) {
            _statusMessage.value = "Option Wi-Fi uniquement activée : connectez-vous au Wi-Fi pour télécharger"
            return
        }

        val variant = media.variantsFor(episode).firstOrNull { it.qualityEnum() == quality }
        val estMb = variant?.estimatedSizeMb ?: MuxMediaHelper.estimateSizeMb(episode.durationMinutes, quality)
        if (!offlineManager.hasEnoughStorageFor(estMb)) {
            val freeLabel = offlineManager.formatStorageSize(offlineManager.getAvailableStorageBytes())
            _statusMessage.value = "Espace disque insuffisant (~$estMb Mo requis, $freeLabel libres)."
            return
        }

        _statusMessage.value = "Téléchargement (${quality.resolutionTag} • ~$estMb Mo) : ${media.title}"
        offlineManager.startDownload(
            media = media,
            episode = episode,
            quality = quality,
            onError = { errMsg ->
                _statusMessage.value = errMsg
            },
            onCompleted = {
                viewModelScope.launch {
                    repository.incrementDownloads(media.id)
                    refreshAvailableStorage()
                }
            }
        )
    }

    fun pauseDownload(downloadKey: String) {
        offlineManager.pauseDownload(downloadKey)
        _statusMessage.value = "Téléchargement mis en pause"
    }

    fun cancelDownload(downloadKey: String) {
        offlineManager.cancelDownload(downloadKey)
        refreshAvailableStorage()
        _statusMessage.value = "Téléchargement annulé"
    }

    fun resumeDownload(download: OfflineDownloadEntity) {
        val matching = catalog.value.firstOrNull { it.id == download.mediaId } ?: return
        val episode = matching.parsedEpisodes().firstOrNull { it.number == download.episodeNumber }
            ?: MediaEpisode(
                number = download.episodeNumber,
                title = download.episodeTitle,
                durationMinutes = download.durationMinutes,
                videoUrl = matching.videoUrl
            )
        val quality = DownloadQuality.fromRaw(download.qualityLabel)
        downloadEpisode(matching, episode, qualityOverride = quality)
    }

    fun downloadSeasonEpisodes(
        media: CatalogMedia,
        episodesToDownload: List<MediaEpisode>,
        qualityOverride: DownloadQuality? = null
    ) {
        val account = (userAccountState.value as? UiState.Success)?.data
        val wifiOnly = account?.wifiOnlyDownloads ?: false
        val quality = qualityOverride ?: account?.downloadQualityEnum() ?: DownloadQuality.STANDARD

        if (_manualOfflineMode.value || !isNetworkConnected.value) {
            _statusMessage.value = "Désactivez le Mode Hors-Ligne et connectez-vous pour télécharger"
            return
        }
        if (wifiOnly && !offlineManager.isWifiConnected()) {
            _statusMessage.value = "Option Wi-Fi uniquement activée : connectez-vous au Wi-Fi pour télécharger"
            return
        }
        val existingKeys = downloads.value
            .filter {
                it.status == DownloadStatus.COMPLETED.name ||
                    it.status == DownloadStatus.DOWNLOADING.name ||
                    it.status == DownloadStatus.PAUSED.name
            }
            .map { it.downloadKey }
            .toSet()
        val episodesToFetch = episodesToDownload.filter { ep ->
            "${media.id}:${ep.number}" !in existingKeys
        }
        if (episodesToFetch.isEmpty()) {
            _statusMessage.value = "Tous ces épisodes sont déjà téléchargés"
            return
        }
        val totalEstMb = episodesToFetch.sumOf { ep ->
            media.variantsFor(ep).firstOrNull { it.qualityEnum() == quality }?.estimatedSizeMb
                ?: MuxMediaHelper.estimateSizeMb(ep.durationMinutes, quality)
        }
        if (!offlineManager.hasEnoughStorageFor(totalEstMb)) {
            val freeLabel = offlineManager.formatStorageSize(offlineManager.getAvailableStorageBytes())
            _statusMessage.value = "Espace disque insuffisant pour la saison (~$totalEstMb Mo requis, $freeLabel libres)."
            return
        }

        episodesToFetch.forEach { ep ->
            offlineManager.startDownload(
                media = media,
                episode = ep,
                quality = quality,
                onError = { err -> _statusMessage.value = err },
                onCompleted = {
                    viewModelScope.launch {
                        repository.incrementDownloads(media.id)
                        refreshAvailableStorage()
                    }
                }
            )
        }
        _statusMessage.value = "${episodesToFetch.size} épisode(s) en téléchargement (${quality.resolutionTag})"
    }

    fun retryDownload(download: OfflineDownloadEntity) {
        resumeDownload(download)
    }

    fun removeDownload(downloadKey: String) {
        viewModelScope.launch {
            val freed = offlineManager.removeDownload(downloadKey)
            refreshAvailableStorage()
            val freedLabel = offlineManager.formatStorageSize(freed)
            _statusMessage.value = if (freed > 0L) {
                "Supprimé — $freedLabel libérés dans le stockage interne"
            } else {
                "Téléchargement supprimé du stockage interne"
            }
        }
    }

    fun submitReview(mediaId: String, ratingStars: Int, comment: String) {
        val activeName = profiles.value.firstOrNull { it.id == _activeProfileId.value }?.name
            ?: (userAccountState.value as? UiState.Success)?.data?.displayName
            ?: "Cinéphile Faso"
        viewModelScope.launch {
            repository.submitReview(mediaId, activeName, ratingStars, comment)
            _statusMessage.value = "Merci pour votre avis ($ratingStars★) !"
        }
    }

    fun deleteReview(reviewId: String) {
        viewModelScope.launch {
            repository.deleteReview(reviewId)
            _statusMessage.value = "Avis supprimé"
        }
    }

    fun toggleUpcomingReminder(release: UpcomingRelease, onActivated: () -> Unit = {}) {
        val isActive = release.id in reminderIds.value
        viewModelScope.launch {
            val nowActive = repository.toggleReminder(release, isActive)
            if (nowActive) {
                _statusMessage.value = "Rappel activé pour « ${release.title} » (${release.releaseDateLabel})"
                onActivated()
            } else {
                _statusMessage.value = "Rappel annulé pour « ${release.title} »"
            }
        }
    }

    fun refreshMuxAssets(silent: Boolean = false) {
        viewModelScope.launch {
            _isMuxLoading.value = true
            val result = muxApiService.fetchReadyAssets()
            _isMuxLoading.value = false
            result.onSuccess { list ->
                _muxAssets.value = list
                if (!silent) {
                    _statusMessage.value = "${list.size} vidéo(s) chargée(s) depuis Mux"
                }
            }.onFailure { err ->
                if (!silent) {
                    _statusMessage.value = err.message ?: "Impossible de charger vos vidéos Mux"
                }
            }
        }
    }

    fun uploadVideoToMux(
        context: Context,
        videoUri: Uri,
        onUploaded: (MuxAssetSummary) -> Unit
    ) {
        viewModelScope.launch {
            _muxUploadStage.value = "Préparation de l'envoi vers Mux..."
            _muxUploadProgress.value = 0.02f
            val result = muxApiService.uploadVideoToMux(context, videoUri) { label, progress ->
                _muxUploadStage.value = label
                _muxUploadProgress.value = progress
            }
            _muxUploadStage.value = null
            _muxUploadProgress.value = null
            result.onSuccess { asset ->
                _muxAssets.value = listOf(asset) + _muxAssets.value.filterNot { it.assetId == asset.assetId }
                _statusMessage.value = "Vidéo hébergée sur Mux (${asset.playbackId}) !"
                onUploaded(asset)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Échec du téléversement sur Mux"
            }
        }
    }

    fun publishCinemaMedia(media: CatalogMedia, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val resolvedStream = MuxMediaHelper.resolveStreamUrl(media.videoUrl)
            val resolvedPoster = media.posterUrl.ifBlank {
                MuxMediaHelper.resolveThumbnailUrl(media.videoUrl).orEmpty()
            }
            val normalizedEpisodes = media.episodes.map { epMap ->
                val ep = MediaEpisode.fromMap(epMap)
                val epStream = MuxMediaHelper.resolveStreamUrl(ep.videoUrl.ifBlank { resolvedStream })
                ep.copy(
                    videoUrl = epStream,
                    variants = MuxMediaHelper.buildQualityVariants(epStream, ep.durationMinutes, ep.variants)
                ).toMap()
            }
            val uid = firebaseUser.value?.uid ?: "local_user"
            val normalizedMedia = media.copy(
                creatorId = uid,
                videoUrl = resolvedStream,
                trailerUrl = MuxMediaHelper.resolveStreamUrl(media.trailerUrl.ifBlank { resolvedStream }),
                posterUrl = resolvedPoster,
                backdropUrl = media.backdropUrl.ifBlank { resolvedPoster },
                variants = MuxMediaHelper.buildQualityVariants(
                    resolvedStream,
                    media.durationMinutes.toInt().coerceAtLeast(1),
                    media.variants
                ),
                episodes = normalizedEpisodes,
                bundledOnly = false
            )
            repository.publishCatalogMedia(normalizedMedia)
            var cloudFailureMsg: String? = null
            if (firebaseUser.value != null && cloudRepository != null) {
                val account = (userAccountState.value as? UiState.Success)?.data ?: UserAccount(accountRole = AccountRole.CINEMA.name)
                runCatching {
                    cloudRepository.ensureUserDocument(uid, account.copy(accountRole = AccountRole.CINEMA.name), firebaseUser.value?.email)
                    cloudRepository.publishCatalogMedia(uid, normalizedMedia)
                }.onFailure { err ->
                    cloudFailureMsg = "Publié localement (Cloud : ${err.message})"
                }
            }
            _isActionLoading.value = false
            _statusMessage.value = cloudFailureMsg ?: "« ${normalizedMedia.title} » publié sur Faso.cinema !"
            onSuccess()
        }
    }

    fun addEpisodeToSeries(
        media: CatalogMedia,
        seasonNumber: Int,
        episodeTitle: String,
        durationMinutes: Int,
        rawVideoUrl: String,
        introStartSec: Int,
        introEndSec: Int,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val existingEpisodes = media.parsedEpisodes()
            val nextNumber = (existingEpisodes.maxOfOrNull { it.number } ?: 0) + 1
            val resolvedStream = MuxMediaHelper.resolveStreamUrl(rawVideoUrl.ifBlank { media.videoUrl })
            val newEp = MediaEpisode(
                number = nextNumber,
                seasonNumber = seasonNumber.coerceAtLeast(1),
                title = episodeTitle.trim().ifBlank { "Épisode $nextNumber" },
                durationMinutes = durationMinutes.coerceIn(1, 300),
                videoUrl = resolvedStream,
                variants = MuxMediaHelper.buildQualityVariants(resolvedStream, durationMinutes.coerceIn(1, 300)),
                introStartSec = introStartSec.coerceAtLeast(0),
                introEndSec = introEndSec.coerceAtLeast(0)
            )
            val updatedList = (existingEpisodes + newEp).map { it.toMap() }
            val uid = firebaseUser.value?.uid ?: media.creatorId.ifBlank { "local_user" }
            val updatedMedia = media.copy(
                creatorId = uid,
                episodes = updatedList,
                bundledOnly = false
            )
            repository.publishCatalogMedia(updatedMedia)
            if (firebaseUser.value != null && cloudRepository != null && updatedMedia.creatorId == firebaseUser.value?.uid) {
                runCatching { cloudRepository.publishCatalogMedia(uid, updatedMedia) }
            }
            _isActionLoading.value = false
            _statusMessage.value = "Épisode ajouté (S${newEp.seasonNumber}•E${newEp.number}) à « ${media.title} » !"
            onSuccess()
        }
    }

    fun deletePublishedMedia(mediaId: String) {
        viewModelScope.launch {
            repository.deletePublishedMedia(mediaId)
            if (firebaseUser.value != null && cloudRepository != null) {
                runCatching { cloudRepository.deleteCloudCatalogMedia(mediaId) }
            }
            _statusMessage.value = "Titre retiré du catalogue"
        }
    }

    fun createWatchParty(
        media: CatalogMedia,
        episodeNumber: Int,
        onCreated: (WatchPartyRoom) -> Unit
    ) {
        val user = firebaseUser.value
        if (user == null || cloudRepository == null) {
            _statusMessage.value = "Connectez-vous avec Google pour créer un salon Watch Party"
            return
        }
        viewModelScope.launch {
            _isActionLoading.value = true
            val displayName = (userAccountState.value as? UiState.Success)?.data?.displayName
                ?: user.displayName ?: "Cinéphile"
            runCatching {
                cloudRepository.createWatchPartyRoom(user.uid, displayName, media, episodeNumber)
            }.onSuccess { room ->
                _activeWatchPartyRoomId.value = room.id
                _statusMessage.value = "Salon Watch Party créé : code ${room.roomCode}"
                onCreated(room)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Impossible de créer le salon Watch Party"
            }
            _isActionLoading.value = false
        }
    }

    fun joinWatchParty(
        roomCode: String,
        onJoined: (WatchPartyRoom, CatalogMedia?) -> Unit
    ) {
        val user = firebaseUser.value
        if (user == null || cloudRepository == null) {
            _statusMessage.value = "Connectez-vous avec Google pour rejoindre un salon Watch Party"
            return
        }
        viewModelScope.launch {
            _isActionLoading.value = true
            runCatching {
                cloudRepository.joinWatchPartyRoom(user.uid, roomCode)
            }.onSuccess { room ->
                _activeWatchPartyRoomId.value = room.id
                val media = catalog.value.firstOrNull { it.id == room.mediaId }
                _statusMessage.value = "Salon ${room.roomCode} rejoint avec ${room.hostName} !"
                onJoined(room, media)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Code Watch Party invalide ou expiré"
            }
            _isActionLoading.value = false
        }
    }

    fun syncWatchPartyPlayback(playing: Boolean, positionMs: Long, episodeNumber: Int) {
        val room = activeWatchPartyRoom.value ?: return
        val uid = firebaseUser.value?.uid ?: return
        if (room.hostUid != uid || cloudRepository == null) return
        viewModelScope.launch {
            cloudRepository.syncWatchPartyPlayback(room.id, playing, positionMs, episodeNumber)
        }
    }

    fun sendWatchPartyMessage(text: String) {
        val room = activeWatchPartyRoom.value ?: return
        val user = firebaseUser.value ?: return
        if (cloudRepository == null || text.isBlank()) return
        val senderName = (userAccountState.value as? UiState.Success)?.data?.displayName
            ?: user.displayName ?: "Cinéphile"
        viewModelScope.launch {
            runCatching {
                cloudRepository.sendWatchPartyMessage(
                    roomId = room.id,
                    senderUid = user.uid,
                    senderName = senderName,
                    text = text,
                    memberUids = room.memberUids
                )
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Message non envoyé"
            }
        }
    }

    fun leaveOrEndWatchParty() {
        val room = activeWatchPartyRoom.value
        val uid = firebaseUser.value?.uid
        _activeWatchPartyRoomId.value = null
        if (room != null && uid != null && room.hostUid == uid && cloudRepository != null) {
            viewModelScope.launch {
                cloudRepository.endWatchPartyRoom(room.id)
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT = 5000L
    }
}
