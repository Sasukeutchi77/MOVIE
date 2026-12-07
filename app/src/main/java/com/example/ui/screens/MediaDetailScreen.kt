package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.DownloadStatus
import com.example.data.local.OfflineDownloadEntity
import com.example.data.model.CatalogMedia
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaReview
import com.example.data.model.SubscriptionPlan
import com.example.data.model.WatchHistoryEntry
import com.example.ui.components.PosterMediaCard
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaDetailScreen(
    media: CatalogMedia,
    similarMedia: List<CatalogMedia>,
    reviews: List<MediaReview>,
    userPlan: SubscriptionPlan,
    inWatchlist: Boolean,
    isLiked: Boolean,
    watchProgress: WatchHistoryEntry?,
    downloads: List<OfflineDownloadEntity>,
    onBack: () -> Unit,
    onPlayEpisode: (MediaEpisode) -> Unit,
    onPlayTrailer: () -> Unit,
    onOpenMangaChapter: (Int) -> Unit,
    onDownloadEpisode: (MediaEpisode) -> Unit,
    onDownloadAllEpisodes: () -> Unit,
    onDeleteDownload: (String) -> Unit,
    onToggleWatchlist: () -> Unit,
    onToggleLike: () -> Unit,
    onSubmitReview: (Int, String) -> Unit,
    onDeleteReview: (String) -> Unit,
    onSelectSimilar: (CatalogMedia) -> Unit,
    onNavigateToSubscription: () -> Unit
) {
    BackHandler { onBack() }

    val episodes = remember(media) { media.parsedEpisodes() }
    val chapters = remember(media) { media.mangaChapters }
    val hasSubscriptionAccess = userPlan.canAccess(media.requiredPlanEnum())
    var showUpgradeDialog by remember { mutableStateOf(false) }

    var reviewStars by remember { mutableIntStateOf(5) }
    var reviewComment by remember { mutableStateOf("") }

    val downloadsMap = remember(downloads, media.id) {
        downloads.filter { it.mediaId == media.id }.associateBy { it.episodeNumber }
    }
    val allEpisodesDownloaded = remember(episodes, downloadsMap) {
        episodes.isNotEmpty() && episodes.all { downloadsMap[it.number]?.status == DownloadStatus.COMPLETED.name }
    }

    val resumeEpisode = remember(episodes, watchProgress) {
        if (watchProgress != null && watchProgress.progressFraction in 0.02f..0.95f) {
            episodes.firstOrNull { it.number == watchProgress.episodeNumber.toInt() } ?: episodes.first()
        } else {
            episodes.first()
        }
    }

    val mediaReviews = remember(reviews, media.id) {
        reviews.filter { it.mediaId == media.id }
    }
    val avgStars = remember(mediaReviews) {
        if (mediaReviews.isEmpty()) null else mediaReviews.map { it.ratingStars }.average()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        // Backdrop Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(media.backdropUrl.ifBlank { media.posterUrl })
                        .crossfade(true)
                        .build(),
                    contentDescription = media.title,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(id = R.drawable.img_hero_cinema),
                    error = painterResource(id = R.drawable.img_hero_cinema),
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    ObsidianBlack.copy(alpha = 0.4f),
                                    ObsidianBlack.copy(alpha = 0.25f),
                                    ObsidianBlack
                                )
                            )
                        )
                )

                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(12.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ObsidianBlack.copy(alpha = 0.65f))
                        .testTag("detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Retour",
                        tint = TextPrimary
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = CrimsonPrimary, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = media.sectionEnum().label,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = if (media.requiredPlanEnum() == SubscriptionPlan.FREE) EmeraldOffline.copy(alpha = 0.2f) else CinemaGold.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (media.requiredPlanEnum() == SubscriptionPlan.FREE) "Gratuit" else "Forfait ${media.requiredPlanEnum().title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (media.requiredPlanEnum() == SubscriptionPlan.FREE) EmeraldOffline else CinemaGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = media.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Metadata & Actions
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(String.format("%.1f", media.rating), color = CinemaGold, fontWeight = FontWeight.Bold)
                    }
                    Text("${media.releaseYear}", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text("${media.durationMinutes} min", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Surface(
                        color = ObsidianElevated,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = media.maturityRating,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Publié par ${media.creatorName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = CinemaGold
                )

                Spacer(Modifier.height(14.dp))

                // Primary Play CTA
                val firstDl = downloadsMap[resumeEpisode.number]
                val resumeDownloaded = firstDl?.status == DownloadStatus.COMPLETED.name
                val hasPartialProgress = watchProgress != null && watchProgress.progressFraction in 0.02f..0.95f

                Button(
                    onClick = {
                        if (hasSubscriptionAccess || resumeDownloaded) {
                            onPlayEpisode(resumeEpisode)
                        } else {
                            showUpgradeDialog = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hasSubscriptionAccess || resumeDownloaded) CrimsonPrimary else CinemaGold,
                        contentColor = if (hasSubscriptionAccess || resumeDownloaded) TextPrimary else ObsidianBlack
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("detail_play_button")
                ) {
                    Icon(
                        imageVector = if (hasSubscriptionAccess || resumeDownloaded) Icons.Filled.PlayArrow else Icons.Filled.Lock,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            resumeDownloaded && hasPartialProgress -> "Reprendre Hors-Ligne"
                            resumeDownloaded -> "Regarder Hors-Ligne"
                            hasSubscriptionAccess && hasPartialProgress -> if (episodes.size > 1) "Reprendre Ep. ${resumeEpisode.number}" else "Reprendre la lecture"
                            hasSubscriptionAccess -> if (episodes.size > 1) "Lire l'Épisode 1" else "Regarder maintenant"
                            else -> "Débloquer avec ${media.requiredPlanEnum().title}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Secondary Actions Row: Trailer, Download (for single film), Ma Liste, J'aime
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (media.trailerUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = onPlayTrailer,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaGold.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("detail_trailer_button")
                        ) {
                            Icon(Icons.Filled.Theaters, contentDescription = "Bande-annonce", tint = CinemaGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Extrait", color = CinemaGold)
                        }
                    }

                    if (episodes.size == 1) {
                        OutlinedButton(
                            onClick = {
                                if (!hasSubscriptionAccess) {
                                    showUpgradeDialog = true
                                } else if (resumeDownloaded && firstDl != null) {
                                    onDeleteDownload(firstDl.downloadKey)
                                } else {
                                    onDownloadEpisode(resumeEpisode)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, OutlineSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_download_button")
                        ) {
                            Icon(
                                imageVector = if (resumeDownloaded) Icons.Filled.CloudDone else Icons.Filled.CloudDownload,
                                contentDescription = null,
                                tint = if (resumeDownloaded) EmeraldOffline else TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = when {
                                    firstDl?.status == DownloadStatus.DOWNLOADING.name -> "${firstDl.progressPercent}%"
                                    resumeDownloaded -> "Hors-ligne"
                                    else -> "Télécharger"
                                },
                                color = if (resumeDownloaded) EmeraldOffline else TextPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onToggleWatchlist,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("detail_watchlist_button")
                    ) {
                        Icon(
                            imageVector = if (inWatchlist) Icons.Filled.Check else Icons.Filled.Add,
                            contentDescription = null,
                            tint = if (inWatchlist) CinemaGold else TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (inWatchlist) "Enregistré" else "Ma Liste",
                            color = TextPrimary,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onToggleLike,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("detail_like_button")
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "J'aime",
                            tint = if (isLiked) CrimsonPrimary else TextPrimary
                        )
                    }
                }

                if (firstDl?.status == DownloadStatus.DOWNLOADING.name) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { firstDl.progressPercent / 100f },
                        color = EmeraldOffline,
                        trackColor = ObsidianElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = media.synopsis,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )

                Spacer(Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (listOf(media.category) + media.genres).distinct().forEach { genre ->
                        Surface(
                            color = ObsidianCard,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.border(1.dp, OutlineSubtle, RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Manga Chapters (Scans Reader) Section
        if (chapters.isNotEmpty()) {
            item {
                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chapitres Manga (Scans)",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${chapters.size} chapitre(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinemaGold
                    )
                }
            }

            items(chapters, key = { "chap_${it.number}" }) { chap ->
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 5.dp)
                        .border(1.dp, CinemaGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .clickable {
                            if (hasSubscriptionAccess) onOpenMangaChapter(chap.number)
                            else showUpgradeDialog = true
                        }
                        .testTag("open_manga_chapter_${chap.number}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                color = CinemaGold.copy(alpha = 0.18f),
                                shape = CircleShape,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = CinemaGold
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(chap.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = "${chap.pages.size} planches • Lecture Webtoon / Page à page",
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

        // Episodes List (Series / Animé) with Batch Download CTA
        if (episodes.size > 1) {
            item {
                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Épisodes (${episodes.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = if (allEpisodesDownloaded) EmeraldOffline.copy(alpha = 0.16f) else CinemaGold.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (allEpisodesDownloaded) EmeraldOffline.copy(alpha = 0.5f) else CinemaGold.copy(alpha = 0.5f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable(enabled = !allEpisodesDownloaded) {
                                if (!hasSubscriptionAccess) showUpgradeDialog = true
                                else onDownloadAllEpisodes()
                            }
                            .testTag("detail_download_all_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (allEpisodesDownloaded) Icons.Filled.CloudDone else Icons.Filled.CloudDownload,
                                contentDescription = null,
                                tint = if (allEpisodesDownloaded) EmeraldOffline else CinemaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (allEpisodesDownloaded) "Tout hors-ligne" else "Tout télécharger",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (allEpisodesDownloaded) EmeraldOffline else CinemaGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            items(episodes, key = { it.number }) { ep ->
                val dl = downloadsMap[ep.number]
                val isCompleted = dl?.status == DownloadStatus.COMPLETED.name
                val isDownloading = dl?.status == DownloadStatus.DOWNLOADING.name

                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 5.dp)
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                        .clickable {
                            if (hasSubscriptionAccess || isCompleted) onPlayEpisode(ep)
                            else showUpgradeDialog = true
                        }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = CrimsonPrimary.copy(alpha = 0.2f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Lire",
                                            tint = CrimsonPrimary
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = ep.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${ep.durationMinutes} min" + if (isCompleted) " • Prêt hors-ligne (${dl?.sizeMbLabel})" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isCompleted) EmeraldOffline else TextSecondary
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (!hasSubscriptionAccess) {
                                        showUpgradeDialog = true
                                    } else if (isCompleted && dl != null) {
                                        onDeleteDownload(dl.downloadKey)
                                    } else if (!isDownloading) {
                                        onDownloadEpisode(ep)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = when {
                                        isCompleted -> Icons.Filled.Delete
                                        else -> Icons.Filled.CloudDownload
                                    },
                                    contentDescription = if (isCompleted) "Supprimer" else "Télécharger",
                                    tint = if (isCompleted) EmeraldOffline else CinemaGold
                                )
                            }
                        }
                        if (isDownloading && dl != null) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { dl.progressPercent / 100f },
                                color = EmeraldOffline,
                                trackColor = ObsidianElevated,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Community Ratings & Reviews Section
        item {
            Spacer(Modifier.height(24.dp))
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Notes & Avis (${mediaReviews.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    if (avgStars != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = String.format("%.1f / 5", avgStars),
                                style = MaterialTheme.typography.titleMedium,
                                color = CinemaGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Laisser votre avis", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..5).forEach { star ->
                                IconButton(
                                    onClick = { reviewStars = star },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = if (star <= reviewStars) Icons.Filled.Star else Icons.Filled.StarBorder,
                                        contentDescription = "$star étoile(s)",
                                        tint = CinemaGold
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = reviewComment,
                            onValueChange = { reviewComment = it.take(400) },
                            label = { Text("Votre commentaire sur ce titre...") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                onSubmitReview(reviewStars, reviewComment)
                                reviewComment = ""
                            },
                            enabled = reviewComment.trim().length >= 3,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("submit_review_button")
                        ) {
                            Text("Publier mon avis", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (mediaReviews.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        mediaReviews.forEach { rev ->
                            Surface(
                                color = ObsidianCard,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, OutlineSubtle, RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(rev.authorName, color = TextPrimary, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(8.dp))
                                            Row {
                                                repeat(rev.ratingStars) {
                                                    Icon(Icons.Filled.Star, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(13.dp))
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(rev.comment, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    IconButton(onClick = { onDeleteReview(rev.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Supprimer avis", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Similar Titles
        if (similarMedia.isNotEmpty()) {
            item {
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "Titres similaires recommandés",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(similarMedia, key = { "sim_${it.id}" }) { sim ->
                        PosterMediaCard(
                            media = sim,
                            onClick = { onSelectSimilar(sim) }
                        )
                    }
                }
            }
        }
    }

    if (showUpgradeDialog) {
        AlertDialog(
            onDismissRequest = { showUpgradeDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Abonnement ${media.requiredPlanEnum().title} requis", color = CinemaGold) },
            text = {
                Text(
                    text = "Ce titre fait partie du forfait mensuel ${media.requiredPlanEnum().title} (${media.requiredPlanEnum().priceLabel}). Activez votre abonnement pour regarder et télécharger en illimité.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUpgradeDialog = false
                        onNavigateToSubscription()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) {
                    Text("Voir les abonnements")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpgradeDialog = false }) {
                    Text("Plus tard", color = TextSecondary)
                }
            }
        )
    }
}
