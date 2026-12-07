package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.DownloadStatus
import com.example.data.local.OfflineDownloadEntity
import com.example.data.model.CatalogMedia
import com.example.data.model.DownloadQuality
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaSection
import com.example.data.model.WatchHistoryEntry
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineScreen(
    downloads: List<OfflineDownloadEntity>,
    catalog: List<CatalogMedia>,
    watchHistory: List<WatchHistoryEntry>,
    downloadQuality: DownloadQuality,
    wifiOnlyDownloads: Boolean,
    smartDownloadsEnabled: Boolean = true,
    deleteWatchedAfterSmartDownload: Boolean = false,
    availableStorageLabel: String,
    isNetworkConnected: Boolean,
    manualOfflineMode: Boolean,
    onToggleManualOffline: (Boolean) -> Unit,
    onUpdateDownloadPreferences: (DownloadQuality, Boolean) -> Unit,
    onToggleSmartDownloads: (Boolean) -> Unit = {},
    onToggleDeleteWatched: (Boolean) -> Unit = {},
    onPlayOffline: (CatalogMedia, Int) -> Unit,
    onOpenMangaChapter: (CatalogMedia, Int) -> Unit,
    onQuickDownload: (CatalogMedia, MediaEpisode) -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (OfflineDownloadEntity) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryDownload: (OfflineDownloadEntity) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onBrowseCatalog: () -> Unit
) {
    var selectedSection by remember { mutableStateOf<MediaSection?>(null) }

    val totalMb = remember(downloads) {
        val bytes = downloads.sumOf { if (it.downloadedBytes > 0L) it.downloadedBytes else it.totalBytes }
        String.format(Locale.FRANCE, "%.1f Mo", bytes / (1024.0 * 1024.0))
    }
    val completedCount = remember(downloads) {
        downloads.count { it.status == DownloadStatus.COMPLETED.name }
    }

    val filteredDownloads = remember(downloads, selectedSection) {
        if (selectedSection == null) downloads
        else downloads.filter { MediaSection.fromRaw(it.section) == selectedSection }
    }

    val historyByMedia = remember(watchHistory) {
        watchHistory.associateBy { it.mediaId }
    }

    val offlineMangaWithChapters = remember(catalog) {
        catalog.filter { it.sectionEnum() == MediaSection.MANGA && it.mangaChapters.isNotEmpty() }
    }

    val quickSuggestions = remember(catalog, downloads) {
        val alreadyKeys = downloads.map { it.mediaId }.toSet()
        listOfNotNull(
            catalog.firstOrNull { it.sectionEnum() == MediaSection.FILMS && it.id !in alreadyKeys },
            catalog.firstOrNull { it.sectionEnum() == MediaSection.SERIES && it.id !in alreadyKeys },
            catalog.firstOrNull { it.sectionEnum() == MediaSection.MANGA && it.id !in alreadyKeys }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Téléchargements",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Vidéos enregistrées dans le stockage privé de l'application (invisibles dans la galerie) pour lecture hors connexion.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Offline Mode, Private Storage, Quality & Wi-Fi Settings Card
        item {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                color = if (manualOfflineMode || !isNetworkConnected) EmeraldOffline.copy(alpha = 0.2f) else CinemaGold.copy(alpha = 0.2f),
                                shape = CircleShape,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (manualOfflineMode || !isNetworkConnected) Icons.Filled.CloudOff else Icons.Filled.Wifi,
                                        contentDescription = null,
                                        tint = if (manualOfflineMode || !isNetworkConnected) EmeraldOffline else CinemaGold
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Mode Hors-Ligne",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (!isNetworkConnected) "Réseau déconnecté — Lecteur privé actif"
                                    else if (manualOfflineMode) "Lecture locale uniquement"
                                    else "Connecté • Téléchargements prêts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (manualOfflineMode || !isNetworkConnected) EmeraldOffline else TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = manualOfflineMode,
                            onCheckedChange = onToggleManualOffline,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBlack,
                                checkedTrackColor = EmeraldOffline
                            ),
                            modifier = Modifier.testTag("offline_mode_switch")
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Wi-Fi Only Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Télécharger en Wi-Fi uniquement",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Switch(
                            checked = wifiOnlyDownloads,
                            onCheckedChange = { checked ->
                                onUpdateDownloadPreferences(downloadQuality, checked)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBlack,
                                checkedTrackColor = CinemaGold
                            ),
                            modifier = Modifier.testTag("offline_wifi_only_switch")
                        )
                    }

                    // Smart Downloads (Auto-download next episode on Wi-Fi)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Téléchargement intelligent (Wi-Fi)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Précharge l'épisode suivant à 85% de lecture",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = smartDownloadsEnabled,
                            onCheckedChange = onToggleSmartDownloads,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBlack,
                                checkedTrackColor = EmeraldOffline
                            ),
                            modifier = Modifier.testTag("offline_smart_downloads_switch")
                        )
                    }

                    if (smartDownloadsEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Supprimer l'épisode déjà regardé",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = deleteWatchedAfterSmartDownload,
                                onCheckedChange = onToggleDeleteWatched,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = CinemaGold
                                ),
                                modifier = Modifier.testTag("offline_delete_watched_switch")
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("Qualité par défaut :", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        DownloadQuality.entries.forEach { q ->
                            val selected = downloadQuality == q
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateDownloadPreferences(q, wifiOnlyDownloads) },
                                label = { Text(q.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianElevated,
                                    selectedContainerColor = CinemaGold.copy(alpha = 0.25f),
                                    selectedLabelColor = CinemaGold
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = ObsidianElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Storage, contentDescription = null, tint = EmeraldOffline, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Espace libre : $availableStorageLabel",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EmeraldOffline
                                    )
                                }
                                Text(
                                    text = "Utilisé : $totalMb ($completedCount prêt(s))",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinemaGold
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "Répertoire interne privé • Lecture exclusivement dans Faso.cinema",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section Filter Chips inside Offline Tab
        if (downloads.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSection == null,
                            onClick = { selectedSection = null },
                            label = { Text("Tout (${downloads.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ObsidianCard,
                                selectedContainerColor = CrimsonPrimary,
                                selectedLabelColor = TextPrimary
                            )
                        )
                    }
                    items(MediaSection.entries) { sec ->
                        val count = downloads.count { MediaSection.fromRaw(it.section) == sec }
                        FilterChip(
                            selected = selectedSection == sec,
                            onClick = { selectedSection = if (selectedSection == sec) null else sec },
                            label = { Text("${sec.label} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ObsidianCard,
                                selectedContainerColor = CrimsonPrimary,
                                selectedLabelColor = TextPrimary
                            ),
                            modifier = Modifier.testTag("offline_filter_${sec.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (filteredDownloads.isEmpty()) {
            item {
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(22.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_offline_cinema),
                            contentDescription = "Aucun téléchargement",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (downloads.isEmpty()) "Aucun titre téléchargé" else "Aucun téléchargement dans cette catégorie",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Téléchargez vos films, séries ou mangas préférés en 480p, 720p ou 1080p et regardez-les ici sans connexion.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onBrowseCatalog,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("offline_browse_button")
                        ) {
                            Text("Explorer le catalogue")
                        }
                    }
                }
            }
        } else {
            items(filteredDownloads, key = { it.downloadKey }) { dl ->
                val matchingMedia = remember(catalog, dl) {
                    catalog.firstOrNull { it.id == dl.mediaId } ?: CatalogMedia(
                        id = dl.mediaId,
                        title = dl.mediaTitle,
                        section = dl.section,
                        category = dl.category,
                        posterUrl = dl.posterUrl,
                        backdropUrl = dl.posterUrl,
                        durationMinutes = dl.durationMinutes.toLong(),
                        videoUrl = dl.localFilePath
                    )
                }
                val isMangaChapter = remember(dl.downloadKey, dl.qualityLabel) {
                    dl.downloadKey.startsWith("manga:") || dl.qualityLabel == "SCANS"
                }
                val fileReady = remember(dl.localFilePath, dl.status) {
                    if (dl.status != DownloadStatus.COMPLETED.name) false
                    else {
                        val target = File(dl.localFilePath)
                        target.exists() && ((target.isDirectory && !target.listFiles().isNullOrEmpty()) || (target.isFile && target.length() > 0L))
                    }
                }
                val isDownloading = dl.status == DownloadStatus.DOWNLOADING.name
                val isPaused = dl.status == DownloadStatus.PAUSED.name
                val isFailed = dl.status == DownloadStatus.FAILED.name
                val resolutionText = if (isMangaChapter) "Scans Manga" else DownloadQuality.fromRaw(dl.qualityLabel).resolutionTag

                val watchProgress = if (!isMangaChapter) {
                    historyByMedia[dl.mediaId]?.takeIf {
                        it.episodeNumber.toInt() == dl.episodeNumber && it.progressFraction in 0.02f..0.95f
                    }
                } else null

                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (fileReady) EmeraldOffline.copy(alpha = 0.35f) else OutlineSubtle, RoundedCornerShape(16.dp))
                        .clickable(enabled = fileReady) {
                            if (isMangaChapter) {
                                onOpenMangaChapter(matchingMedia, dl.episodeNumber)
                            } else {
                                onPlayOffline(matchingMedia, dl.episodeNumber)
                            }
                        }
                        .testTag("offline_item_${dl.downloadKey}")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(dl.posterUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = dl.mediaTitle,
                                contentScale = ContentScale.Crop,
                                placeholder = painterResource(id = R.drawable.img_offline_cinema),
                                error = painterResource(id = R.drawable.img_offline_cinema),
                                modifier = Modifier
                                    .size(width = 96.dp, height = 66.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dl.mediaTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${MediaSection.fromRaw(dl.section).label} • ${dl.episodeTitle}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    when {
                                        fileReady -> {
                                            Icon(
                                                imageVector = Icons.Filled.CloudDone,
                                                contentDescription = null,
                                                tint = EmeraldOffline,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "$resolutionText • ${dl.sizeMbLabel} • 100%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldOffline,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        isDownloading -> {
                                            Text(
                                                text = "$resolutionText • ${dl.downloadedMbLabel} / ${dl.totalMbLabel} (${dl.progressPercent}%)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CinemaGold
                                            )
                                        }
                                        isPaused -> {
                                            Text(
                                                text = "En pause • $resolutionText • ${dl.progressPercent}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CinemaGold
                                            )
                                        }
                                        else -> {
                                            Text(
                                                text = if (isFailed) "Échec du téléchargement ($resolutionText)" else "Fichier indisponible",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CrimsonPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            if (isDownloading) {
                                IconButton(onClick = { onPauseDownload(dl.downloadKey) }) {
                                    Icon(Icons.Filled.Pause, contentDescription = "Mettre en pause", tint = CinemaGold)
                                }
                                IconButton(onClick = { onCancelDownload(dl.downloadKey) }) {
                                    Icon(Icons.Filled.Cancel, contentDescription = "Annuler", tint = CrimsonPrimary)
                                }
                            } else if (isPaused) {
                                IconButton(onClick = { onCancelDownload(dl.downloadKey) }) {
                                    Icon(Icons.Filled.Cancel, contentDescription = "Annuler", tint = CrimsonPrimary)
                                }
                            } else {
                                IconButton(
                                    onClick = { onDeleteDownload(dl.downloadKey) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Supprimer pour libérer l'espace",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        }

                        if (watchProgress != null && fileReady) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { watchProgress.progressFraction },
                                color = CinemaGold,
                                trackColor = ObsidianElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }

                        if (fileReady) {
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    if (isMangaChapter) {
                                        onOpenMangaChapter(matchingMedia, dl.episodeNumber)
                                    } else {
                                        onPlayOffline(matchingMedia, dl.episodeNumber)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isMangaChapter) CinemaGold else CrimsonPrimary,
                                    contentColor = if (isMangaChapter) ObsidianBlack else TextPrimary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("play_offline_${dl.downloadKey}")
                            ) {
                                Icon(
                                    imageVector = if (isMangaChapter) Icons.AutoMirrored.Filled.MenuBook else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isMangaChapter -> "Lire le chapitre hors connexion"
                                        watchProgress != null -> "Reprendre hors connexion (${(watchProgress.progressFraction * 100).toInt()}%)"
                                        else -> "Lire dans Faso.cinema"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else if (isDownloading) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { dl.progressPercent / 100f },
                                color = EmeraldOffline,
                                trackColor = ObsidianElevated,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (isPaused && isNetworkConnected && !manualOfflineMode) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { onResumeDownload(dl) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reprendre le téléchargement", color = CinemaGold)
                            }
                        } else if (isFailed && isNetworkConnected && !manualOfflineMode) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { onRetryDownload(dl) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Réessayer le téléchargement", color = CinemaGold)
                            }
                        }
                    }
                }
            }
        }

        // Offline Readable Manga Chapters Quick Section
        if (offlineMangaWithChapters.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Chapitres Manga disponibles",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            items(offlineMangaWithChapters.take(3), key = { "off_manga_${it.id}" }) { manga ->
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                        .clickable { onOpenMangaChapter(manga, 1) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = CinemaGold)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(manga.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = "${manga.mangaChapters.size} chapitre(s) • Lecture Webtoon / Scans",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Text("Lire", color = CinemaGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (quickSuggestions.isNotEmpty() && isNetworkConnected && !manualOfflineMode) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (downloads.isEmpty()) "Téléchargements rapides" else "Ajouter d'autres titres hors-ligne",
                    style = MaterialTheme.typography.titleMedium,
                    color = CinemaGold,
                    fontWeight = FontWeight.Bold
                )
            }
            items(quickSuggestions, key = { "quick_${it.id}" }) { media ->
                val ep = media.parsedEpisodes().first()
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(media.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "${media.sectionEnum().label} • ${media.category} • ${ep.durationMinutes} min",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        OutlinedButton(
                            onClick = { onQuickDownload(media, ep) },
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaGold)
                        ) {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Télécharger", color = CinemaGold)
                        }
                    }
                }
            }
        }
    }
}
