package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.catalog.CuratedCatalog
import com.example.data.catalog.RecommendationEngine
import com.example.data.local.DownloadStatus
import com.example.data.local.FasoCinemaLocalRepository
import com.example.data.local.OfflineDownloadEntity
import com.example.data.local.OfflineDownloadManager
import com.example.data.model.AccountRole
import com.example.data.model.CatalogMedia
import com.example.data.model.DownloadQuality
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaReview
import com.example.data.model.PaymentMethod
import com.example.data.model.RecommendedMedia
import com.example.data.model.SubscriptionPlan
import com.example.data.model.UiState
import com.example.data.model.UpcomingRelease
import com.example.data.model.UserAccount
import com.example.data.model.ViewerProfile
import com.example.data.model.WatchHistoryEntry
import com.example.data.model.WatchlistEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FasoCinemaViewModel(
    private val repository: FasoCinemaLocalRepository,
    private val offlineManager: OfflineDownloadManager
) : ViewModel() {

    private val _manualOfflineMode = MutableStateFlow(false)
    val manualOfflineMode: StateFlow<Boolean> = _manualOfflineMode.asStateFlow()

    private val _activeProfileId = MutableStateFlow("principal")
    val activeProfileId: StateFlow<String> = _activeProfileId.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isActionLoading = MutableStateFlow(false)
    val isActionLoading: StateFlow<Boolean> = _isActionLoading.asStateFlow()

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

    val upcomingReleases: List<UpcomingRelease> = CuratedCatalog.upcomingReleases

    private val publishedCatalogFlow = repository.observePublishedCatalog()
        .onEach { published ->
            offlineManager.cacheCatalog(mergeCatalog(published, CuratedCatalog.items))
        }

    val catalog: StateFlow<List<CatalogMedia>> = combine(
        publishedCatalogFlow,
        offlineManager.cachedCatalogFlow,
        isNetworkConnected,
        manualOfflineMode
    ) { published, cached, connected, manualOffline ->
        if (!connected || manualOffline) {
            mergeCatalog(published, mergeCatalog(cached, CuratedCatalog.items))
        } else {
            mergeCatalog(published, CuratedCatalog.items)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
        initialValue = CuratedCatalog.items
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
            offlineManager.cacheCatalog(CuratedCatalog.items)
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
            "Mode Hors-Ligne activé : lecture depuis vos téléchargements locaux"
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
            _statusMessage.value = "Nom du profil mis à jour"
        }
    }

    fun updateDownloadPreferences(quality: DownloadQuality, wifiOnly: Boolean) {
        viewModelScope.launch {
            repository.updateDownloadPreferences(quality, wifiOnly)
            _statusMessage.value = "Préférences Hors-ligne : ${quality.label}" + if (wifiOnly) " • Wi-Fi uniquement" else ""
        }
    }

    fun updateAccountRole(role: AccountRole, cinemaName: String) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.updateAccountRole(role, cinemaName)
            _isActionLoading.value = false
            _statusMessage.value = if (role == AccountRole.CINEMA) {
                "Compte Cinéma activé ! Vous pouvez publier dans le Studio."
            } else {
                "Compte Normal activé."
            }
        }
    }

    fun updateSubscription(plan: SubscriptionPlan, paymentMethod: PaymentMethod) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.updateSubscription(plan, paymentMethod)
            _isActionLoading.value = false
            _statusMessage.value = "Abonnement ${plan.title} activé pour 30 jours !"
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
        viewModelScope.launch {
            repository.recordWatchProgress(media, episodeNumber, progressSeconds, durationSeconds)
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
        userPlan: SubscriptionPlan,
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
        val activeCount = downloads.value.count {
            it.status == DownloadStatus.COMPLETED.name ||
                it.status == DownloadStatus.DOWNLOADING.name ||
                it.status == DownloadStatus.PAUSED.name
        }
        val alreadyExists = downloads.value.any { it.downloadKey == "${media.id}:${episode.number}" }
        if (!alreadyExists && activeCount >= userPlan.maxDownloads) {
            _statusMessage.value = "Limite atteinte (${userPlan.maxDownloads}) pour le forfait ${userPlan.title}. Passez à un forfait supérieur !"
            return
        }
        if (!userPlan.canAccess(media.requiredPlanEnum())) {
            _statusMessage.value = "Forfait ${media.requiredPlanEnum().title} requis pour télécharger ce titre"
            return
        }

        _statusMessage.value = "Téléchargement (${quality.label}) : ${media.title}"
        offlineManager.startDownload(media, episode, quality) {
            viewModelScope.launch {
                repository.incrementDownloads(media.id)
            }
        }
    }

    fun pauseDownload(downloadKey: String) {
        offlineManager.pauseDownload(downloadKey)
        _statusMessage.value = "Téléchargement mis en pause"
    }

    fun resumeDownload(download: OfflineDownloadEntity, userPlan: SubscriptionPlan) {
        val matching = catalog.value.firstOrNull { it.id == download.mediaId } ?: return
        val episode = matching.parsedEpisodes().firstOrNull { it.number == download.episodeNumber }
            ?: MediaEpisode(
                number = download.episodeNumber,
                title = download.episodeTitle,
                durationMinutes = download.durationMinutes,
                videoUrl = matching.videoUrl
            )
        val quality = DownloadQuality.fromRaw(download.qualityLabel)
        downloadEpisode(matching, episode, userPlan, qualityOverride = quality)
    }

    fun downloadAllEpisodes(media: CatalogMedia, userPlan: SubscriptionPlan) {
        val account = (userAccountState.value as? UiState.Success)?.data
        val wifiOnly = account?.wifiOnlyDownloads ?: false
        val quality = account?.downloadQualityEnum() ?: DownloadQuality.STANDARD

        if (_manualOfflineMode.value || !isNetworkConnected.value) {
            _statusMessage.value = "Désactivez le Mode Hors-Ligne et connectez-vous pour télécharger"
            return
        }
        if (wifiOnly && !offlineManager.isWifiConnected()) {
            _statusMessage.value = "Option Wi-Fi uniquement activée : connectez-vous au Wi-Fi pour télécharger"
            return
        }
        if (!userPlan.canAccess(media.requiredPlanEnum())) {
            _statusMessage.value = "Forfait ${media.requiredPlanEnum().title} requis pour télécharger ce titre"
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
        val episodesToFetch = media.parsedEpisodes().filter { ep ->
            "${media.id}:${ep.number}" !in existingKeys
        }
        if (episodesToFetch.isEmpty()) {
            _statusMessage.value = "Tous les épisodes sont déjà téléchargés"
            return
        }
        val remainingQuota = (userPlan.maxDownloads - existingKeys.size).coerceAtLeast(0)
        if (remainingQuota <= 0) {
            _statusMessage.value = "Limite atteinte (${userPlan.maxDownloads}) pour le forfait ${userPlan.title}"
            return
        }
        val queued = episodesToFetch.take(remainingQuota)
        queued.forEach { ep ->
            offlineManager.startDownload(media, ep, quality) {
                viewModelScope.launch {
                    repository.incrementDownloads(media.id)
                }
            }
        }
        _statusMessage.value = if (queued.size < episodesToFetch.size) {
            "${queued.size} épisode(s) en téléchargement (quota ${userPlan.title} atteint)"
        } else {
            "${queued.size} épisode(s) en cours de téléchargement (${quality.label})"
        }
    }

    fun retryDownload(download: OfflineDownloadEntity, userPlan: SubscriptionPlan) {
        resumeDownload(download, userPlan)
    }

    fun removeDownload(downloadKey: String) {
        viewModelScope.launch {
            offlineManager.removeDownload(downloadKey)
            _statusMessage.value = "Téléchargement supprimé du stockage local"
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

    fun publishCinemaMedia(media: CatalogMedia, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isActionLoading.value = true
            repository.publishCatalogMedia(media)
            _isActionLoading.value = false
            _statusMessage.value = "« ${media.title} » publié sur Faso.cinema !"
            onSuccess()
        }
    }

    fun deletePublishedMedia(mediaId: String) {
        viewModelScope.launch {
            repository.deletePublishedMedia(mediaId)
            _statusMessage.value = "Titre retiré du catalogue"
        }
    }

    private companion object {
        const val STOP_TIMEOUT = 5000L
    }
}
