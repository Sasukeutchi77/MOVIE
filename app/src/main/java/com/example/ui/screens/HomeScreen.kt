package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.DownloadStatus
import com.example.data.local.OfflineDownloadEntity
import com.example.data.model.CatalogMedia
import com.example.data.model.MediaSection
import com.example.data.model.RecommendedMedia
import com.example.data.model.UpcomingRelease
import com.example.data.model.UserAccount
import com.example.data.model.ViewerProfile
import com.example.data.model.WatchHistoryEntry
import com.example.ui.components.ContinueWatchingCard
import com.example.ui.components.HeroCarousel
import com.example.ui.components.HomeCatalogSkeleton
import com.example.ui.components.PosterMediaCard
import com.example.ui.components.TopRankedMediaCard
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    userAccount: UserAccount?,
    profiles: List<ViewerProfile>,
    activeProfileId: String,
    catalog: List<CatalogMedia>,
    isCatalogLoading: Boolean,
    catalogError: String?,
    upcomingReleases: List<UpcomingRelease>,
    reminderIds: Set<String>,
    recommendations: List<RecommendedMedia>,
    watchHistory: List<WatchHistoryEntry>,
    watchlistIds: Set<String>,
    downloads: List<OfflineDownloadEntity>,
    isOfflineMode: Boolean,
    onRetryCatalog: () -> Unit,
    onSelectMedia: (CatalogMedia) -> Unit,
    onPlayMedia: (CatalogMedia, Int) -> Unit,
    onPlayUpcomingTrailer: (UpcomingRelease) -> Unit,
    onToggleUpcomingReminder: (UpcomingRelease) -> Unit,
    onToggleWatchlist: (CatalogMedia) -> Unit,
    onSwitchProfile: (String) -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenOfflineTab: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenWatchPartyLobby: () -> Unit = {}
) {
    var selectedSectionFilter by remember { mutableStateOf<MediaSection?>(null) }
    var showProfilePicker by remember { mutableStateOf(false) }
    var pinPromptProfile by remember { mutableStateOf<ViewerProfile?>(null) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val activeProfile = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()
    val completedDownloads = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED.name }
    }
    val downloadedMediaIds = remember(completedDownloads) {
        completedDownloads.map { it.mediaId }.toSet()
    }

    val filteredCatalog = remember(catalog, selectedSectionFilter, activeProfile) {
        catalog.filter { item ->
            val sectionOk = selectedSectionFilter == null || item.sectionEnum() == selectedSectionFilter
            val kidsOk = if (activeProfile?.kidsProfile == true) item.maturityRating == "TP" else true
            sectionOk && kidsOk
        }
    }

    val heroItems = remember(filteredCatalog) {
        val featured = filteredCatalog.filter { it.featured }
        if (featured.isNotEmpty()) featured else filteredCatalog.sortedByDescending { it.rating }.take(4)
    }

    val topTenList = remember(filteredCatalog) {
        filteredCatalog.sortedByDescending { it.viewsCount + (it.rating * 1500.0).toLong() }.take(10)
    }

    val filteredRecs = remember(recommendations, selectedSectionFilter, activeProfile) {
        recommendations.filter { rec ->
            val sectionOk = selectedSectionFilter == null || rec.media.sectionEnum() == selectedSectionFilter
            val kidsOk = if (activeProfile?.kidsProfile == true) rec.media.maturityRating == "TP" else true
            sectionOk && kidsOk
        }
    }

    val continueWatching = remember(watchHistory, filteredCatalog) {
        watchHistory.sortedByDescending { it.updatedAtMillis }.mapNotNull { entry ->
            val media = filteredCatalog.firstOrNull { it.id == entry.mediaId }
            if (media != null && entry.progressFraction > 0.01f && entry.progressFraction < 0.96f) {
                media to entry
            } else null
        }
    }

    val myWatchlistMedia = remember(filteredCatalog, watchlistIds) {
        filteredCatalog.filter { it.id in watchlistIds }
    }

    val cinemaPublished = remember(filteredCatalog) {
        filteredCatalog.filter { !it.bundledOnly }
    }

    val filmsList = remember(filteredCatalog) { filteredCatalog.filter { it.sectionEnum() == MediaSection.FILMS } }
    val seriesList = remember(filteredCatalog) { filteredCatalog.filter { it.sectionEnum() == MediaSection.SERIES } }
    val mangaList = remember(filteredCatalog) { filteredCatalog.filter { it.sectionEnum() == MediaSection.MANGA } }
    val collectionsMap = remember(filteredCatalog) {
        filteredCatalog
            .filter { it.collectionTag.isNotBlank() }
            .groupBy { it.collectionTag.trim() }
            .filter { it.value.isNotEmpty() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "FASO.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "CINEMA",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CrimsonPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isOfflineMode) {
                        Surface(
                            color = EmeraldOffline.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clickable { onOpenOfflineTab() }
                                .testTag("offline_status_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudOff,
                                    contentDescription = "Hors-ligne",
                                    tint = EmeraldOffline,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Hors-ligne",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldOffline,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Surface(
                        color = EmeraldOffline.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                EmeraldOffline.copy(alpha = 0.45f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onOpenSubscriptions() }
                            .testTag("home_free_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = EmeraldOffline,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Gratuit",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldOffline,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("home_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Rechercher",
                            tint = TextPrimary
                        )
                    }

                    Surface(
                        color = ObsidianElevated,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(40.dp)
                            .border(1.dp, CinemaGold.copy(alpha = 0.6f), CircleShape)
                            .clickable { showProfilePicker = true }
                            .testTag("home_profile_switcher")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = (activeProfile?.name?.firstOrNull() ?: userAccount?.displayName?.firstOrNull() ?: 'F').uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = CinemaGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Section Filter Row
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                item {
                    SectionFilterChip(
                        label = "Tout",
                        selected = selectedSectionFilter == null,
                        onClick = { selectedSectionFilter = null },
                        tag = "filter_all"
                    )
                }
                items(MediaSection.entries) { section ->
                    SectionFilterChip(
                        label = section.label,
                        selected = selectedSectionFilter == section,
                        onClick = {
                            selectedSectionFilter = if (selectedSectionFilter == section) null else section
                        },
                        tag = "filter_${section.name.lowercase()}"
                    )
                }
                item {
                    Surface(
                        color = CinemaGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(1.dp, CinemaGold.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .clickable { onOpenWatchPartyLobby() }
                            .testTag("home_watch_party_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Groups,
                                contentDescription = "Watch Party",
                                tint = CinemaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Watch Party",
                                style = MaterialTheme.typography.labelMedium,
                                color = CinemaGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (catalogError != null) {
            item {
                Surface(
                    color = CrimsonPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .border(1.dp, CrimsonPrimary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = catalogError,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRetryCatalog) {
                            Text("Réessayer", color = CinemaGold)
                        }
                    }
                }
            }
        }

        if (isCatalogLoading && filteredCatalog.isEmpty()) {
            item {
                HomeCatalogSkeleton()
            }
        }

        // Auto-advancing Hero Carousel
        if (heroItems.isNotEmpty()) {
            item {
                HeroCarousel(
                    featuredItems = heroItems,
                    watchlistIds = watchlistIds,
                    downloadedMediaIds = downloadedMediaIds,
                    onPlayClick = { media -> onPlayMedia(media, 1) },
                    onDetailsClick = { media -> onSelectMedia(media) },
                    onToggleWatchlist = { media -> onToggleWatchlist(media) }
                )
            }
        }

        // Offline Library Quick Banner when downloads exist
        if (completedDownloads.isNotEmpty()) {
            item {
                Surface(
                    color = EmeraldOffline.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .border(1.dp, EmeraldOffline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .clickable { onOpenOfflineTab() }
                        .testTag("home_offline_shortcut")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.CloudDone, contentDescription = null, tint = EmeraldOffline)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Mes Téléchargements Hors-Ligne",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${completedDownloads.size} vidéo(s) prête(s) sans connexion",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldOffline
                                )
                            }
                        }
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Ouvrir", tint = EmeraldOffline)
                    }
                }
            }
        }

        // Continue Watching Row
        if (continueWatching.isNotEmpty()) {
            item {
                SectionHeader(title = "Continuer à regarder", accentText = "${continueWatching.size} en cours")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(continueWatching, key = { it.first.id }) { (media, entry) ->
                        ContinueWatchingCard(
                            media = media,
                            history = entry,
                            onPlayClick = { onPlayMedia(media, entry.episodeNumber.toInt().coerceAtLeast(1)) }
                        )
                    }
                }
            }
        }

        // Personalized Recommendations Row
        if (filteredRecs.isNotEmpty()) {
            item {
                val topReason = filteredRecs.firstOrNull()?.reason ?: "Adapté à votre profil"
                SectionHeader(title = "Recommandé pour vous", accentText = topReason)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredRecs.take(10), key = { "rec_${it.media.id}" }) { rec ->
                        PosterMediaCard(
                            media = rec.media,
                            matchPercent = rec.matchPercent,
                            isDownloaded = rec.media.id in downloadedMediaIds,
                            onClick = { onSelectMedia(rec.media) }
                        )
                    }
                }
            }
        }

        // Top 10 Ranked Row
        if (topTenList.isNotEmpty()) {
            item {
                SectionHeader(title = "Top 10 sur Faso.cinema", accentText = "Les plus populaires")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(topTenList, key = { _, item -> "top_${item.id}" }) { index, media ->
                        TopRankedMediaCard(
                            rank = index + 1,
                            media = media,
                            isDownloaded = media.id in downloadedMediaIds,
                            onClick = { onSelectMedia(media) }
                        )
                    }
                }
            }
        }

        // Upcoming Releases ("Prochainement & Bandes-annonces") Row
        if (upcomingReleases.isNotEmpty()) {
            item {
                SectionHeader(title = "Prochainement", accentText = "Bandes-annonces & Rappels")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(upcomingReleases, key = { it.id }) { release ->
                        val isReminded = release.id in reminderIds
                        Surface(
                            color = ObsidianCard,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(275.dp)
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(132.dp)
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(release.posterUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = release.title,
                                        contentScale = ContentScale.Crop,
                                        placeholder = painterResource(id = R.drawable.img_hero_cinema),
                                        error = painterResource(id = R.drawable.img_hero_cinema),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = CinemaGold,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "Sortie ${release.releaseDateLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianBlack,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = release.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${release.section.label} • ${release.category} • ${release.studioName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CinemaGold
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = release.synopsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onPlayUpcomingTrailer(release) },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Theaters, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Extrait", color = TextPrimary, maxLines = 1)
                                        }
                                        Button(
                                            onClick = { onToggleUpcomingReminder(release) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isReminded) EmeraldOffline else CrimsonPrimary,
                                                contentColor = if (isReminded) ObsidianBlack else TextPrimary
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = if (isReminded) Icons.Filled.NotificationsActive else Icons.Filled.Notifications,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isReminded) "Rappel OK" else "Me rappeler", maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Ma Liste Row (when saved)
        if (myWatchlistMedia.isNotEmpty()) {
            item {
                SectionHeader(title = "Ma Liste", accentText = "${myWatchlistMedia.size} titre(s)")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(myWatchlistMedia, key = { "wl_${it.id}" }) { media ->
                        PosterMediaCard(
                            media = media,
                            isDownloaded = media.id in downloadedMediaIds,
                            onClick = { onSelectMedia(media) }
                        )
                    }
                }
            }
        }

        // Cinema Published Row
        if (cinemaPublished.isNotEmpty()) {
            item {
                SectionHeader(title = "Sorties des Comptes Cinéma", accentText = "Nouveautés créateurs")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(cinemaPublished, key = { "pub_${it.id}" }) { media ->
                        PosterMediaCard(
                            media = media,
                            isDownloaded = media.id in downloadedMediaIds,
                            onClick = { onSelectMedia(media) }
                        )
                    }
                }
            }
        }

        // Films Row
        if (filmsList.isNotEmpty()) {
            item {
                SectionHeader(title = "Films à l'affiche", accentText = "Comédie, Horreur, Drame...")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filmsList, key = { "film_${it.id}" }) { media ->
                        PosterMediaCard(
                            media = media,
                            isDownloaded = media.id in downloadedMediaIds,
                            onClick = { onSelectMedia(media) }
                        )
                    }
                }
            }
        }

        // Series Row
        if (seriesList.isNotEmpty()) {
            item {
                SectionHeader(title = "Séries incontournables", accentText = "Saisons complètes")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(seriesList, key = { "serie_${it.id}" }) { media ->
                        PosterMediaCard(
                            media = media,
                            isDownloaded = media.id in downloadedMediaIds,
                            onClick = { onSelectMedia(media) }
                        )
                    }
                }
            }
        }

        // Manga Row
        if (mangaList.isNotEmpty()) {
            item {
                SectionHeader(title = "Manga & Animé", accentText = "Shonen, Seinen, Isekai")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(mangaList, key = { "manga_${it.id}" }) { media ->
                        PosterMediaCard(
                            media = media,
                            isDownloaded = media.id in downloadedMediaIds,
                            onClick = { onSelectMedia(media) }
                        )
                    }
                }
            }
        }

        // Editorial Collections ("Collections & Sagas")
        collectionsMap.forEach { (collectionName, itemsInCollection) ->
            item(key = "col_$collectionName") {
                SectionHeader(title = collectionName, accentText = "Collection • ${itemsInCollection.size} titres")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(itemsInCollection, key = { "col_${collectionName}_${it.id}" }) { media ->
                        PosterMediaCard(
                            media = media,
                            isDownloaded = media.id in downloadedMediaIds,
                            onClick = { onSelectMedia(media) }
                        )
                    }
                }
            }
        }
    }

    // Sub-profile Switcher Dialog
    if (showProfilePicker) {
        AlertDialog(
            onDismissRequest = { showProfilePicker = false },
            containerColor = ObsidianCard,
            title = { Text("Changer de profil", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (profiles.isEmpty()) {
                        Text("Profil principal actif", color = TextSecondary)
                    } else {
                        profiles.forEach { profile ->
                            val isSelected = profile.id == activeProfileId
                            Surface(
                                color = if (isSelected) CrimsonPrimary.copy(alpha = 0.2f) else ObsidianElevated,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (profile.pinCode.isNotBlank() && profile.id != activeProfileId) {
                                            showProfilePicker = false
                                            pinInput = ""
                                            pinError = null
                                            pinPromptProfile = profile
                                        } else {
                                            onSwitchProfile(profile.id)
                                            showProfilePicker = false
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Person,
                                            contentDescription = null,
                                            tint = if (profile.kidsProfile) CinemaGold else TextPrimary
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(profile.name, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = if (profile.kidsProfile) "Mode Jeunesse (TP)" else "Profil Standard",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                    if (profile.pinCode.isNotBlank()) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = "Protégé par PIN",
                                            tint = CinemaGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProfilePicker = false }) {
                    Text("Fermer", color = CinemaGold)
                }
            }
        )
    }

    // PIN Verification Dialog
    if (pinPromptProfile != null) {
        val target = pinPromptProfile!!
        AlertDialog(
            onDismissRequest = { pinPromptProfile = null },
            containerColor = ObsidianCard,
            title = { Text("Code PIN — ${target.name}", color = TextPrimary) },
            text = {
                Column {
                    Text(
                        text = "Entrez le code PIN de sécurité pour accéder à ce profil.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.take(8) },
                        label = { Text("Code PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(pinError!!, color = CrimsonPrimary, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinInput == target.pinCode) {
                            onSwitchProfile(target.id)
                            pinPromptProfile = null
                        } else {
                            pinError = "Code PIN incorrect"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) {
                    Text("Déverrouiller")
                }
            },
            dismissButton = {
                TextButton(onClick = { pinPromptProfile = null }) {
                    Text("Annuler", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = ObsidianCard,
            labelColor = TextSecondary,
            selectedContainerColor = CrimsonPrimary,
            selectedLabelColor = TextPrimary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = OutlineSubtle,
            selectedBorderColor = CrimsonPrimary
        ),
        modifier = Modifier.testTag(tag)
    )
}

@Composable
private fun SectionHeader(title: String, accentText: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = accentText,
            style = MaterialTheme.typography.labelSmall,
            color = CinemaGold
        )
    }
}
