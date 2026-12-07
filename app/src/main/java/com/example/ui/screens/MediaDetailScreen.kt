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
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.model.DownloadQuality
import com.example.data.model.MangaChapter
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaReview
import com.example.data.model.WatchHistoryEntry
import com.example.ui.components.PosterMediaCard
import com.example.ui.components.QualityPickerPurpose
import com.example.ui.components.QualitySelectionDialog
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaDetailScreen(
    media: CatalogMedia,
    similarMedia: List<CatalogMedia>,
    reviews: List<MediaReview>,
    inWatchlist: Boolean,
    isLiked: Boolean,
    watchProgress: WatchHistoryEntry?,
    downloads: List<OfflineDownloadEntity>,
    defaultQuality: DownloadQuality,
    availableStorageLabel: String,
    savedMangaProgress: Pair<Int, Int>? = null,
    onBack: () -> Unit,
    onPlayEpisode: (MediaEpisode, DownloadQuality) -> Unit,
    onPlayTrailer: () -> Unit,
    onStartWatchParty: (MediaEpisode) -> Unit = {},
    onOpenMangaChapter: (Int) -> Unit,
    onDownloadMangaChapter: (MangaChapter) -> Unit = {},
    onDownloadEpisode: (MediaEpisode, DownloadQuality) -> Unit,
    onDownloadSeasonEpisodes: (List<MediaEpisode>, DownloadQuality) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onToggleWatchlist: () -> Unit,
    onToggleLike: () -> Unit,
    onSubmitReview: (Int, String) -> Unit,
    onDeleteReview: (String) -> Unit,
    onSelectSimilar: (CatalogMedia) -> Unit
) {
    BackHandler { onBack() }

    val allEpisodes = remember(media) { media.parsedEpisodes() }
    val seasons = remember(media) { media.seasons() }
    var selectedSeason by remember(media.id) { mutableIntStateOf(seasons.first()) }
    val seasonEpisodes = remember(media, selectedSeason) { media.episodesForSeason(selectedSeason) }
    val chapters = remember(media) { media.mangaChapters }

    var selectedQuality by remember(media.id, defaultQuality) { mutableStateOf(defaultQuality) }
    var pendingQualityPicker by remember { mutableStateOf<Pair<MediaEpisode, QualityPickerPurpose>?>(null) }

    var reviewStars by remember { mutableIntStateOf(5) }
    var reviewComment by remember { mutableStateOf("") }

    val downloadsMap = remember(downloads, media.id) {
        downloads.filter { it.mediaId == media.id }.associateBy { it.episodeNumber }
    }
    val allSeasonDownloaded = remember(seasonEpisodes, downloadsMap) {
        seasonEpisodes.isNotEmpty() && seasonEpisodes.all {
            downloadsMap[it.number]?.status == DownloadStatus.COMPLETED.name
        }
    }

    val resumeEpisode = remember(allEpisodes, watchProgress) {
        if (watchProgress != null && watchProgress.progressFraction in 0.02f..0.95f) {
            allEpisodes.firstOrNull { it.number == watchProgress.episodeNumber.toInt() } ?: allEpisodes.first()
        } else {
            allEpisodes.first()
        }
    }
    val currentVariants = remember(media, resumeEpisode) { media.variantsFor(resumeEpisode) }
    val selectedVariant = remember(currentVariants, selectedQuality) {
        currentVariants.firstOrNull { it.qualityEnum() == selectedQuality } ?: currentVariants.first()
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
                    .height(300.dp)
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
                            color = EmeraldOffline.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Accès Gratuit",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldOffline,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (seasons.size > 1) {
                            Surface(
                                color = CinemaGold.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${seasons.size} saisons",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinemaGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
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

        // Metadata, Quality Selector & Actions
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(String.format(Locale.FRANCE, "%.1f", media.rating), color = CinemaGold, fontWeight = FontWeight.Bold)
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

                // Quality Variant Selector Chips (480p / 720p / 1080p with estimated MB)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Qualité sélectionnée (lecture & téléchargement) :",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    currentVariants.forEach { variant ->
                        val qEnum = variant.qualityEnum()
                        val isSelected = qEnum == selectedQuality
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedQuality = qEnum },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Hd,
                                    contentDescription = null,
                                    tint = if (isSelected) ObsidianBlack else CinemaGold,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "${qEnum.resolutionTag} (~${variant.estimatedSizeMb} Mo)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ObsidianCard,
                                labelColor = TextPrimary,
                                selectedContainerColor = CinemaGold,
                                selectedLabelColor = ObsidianBlack
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = OutlineSubtle,
                                selectedBorderColor = CinemaGold
                            ),
                            modifier = Modifier.testTag("detail_quality_${qEnum.resolutionTag}")
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Primary Play CTA
                val firstDl = downloadsMap[resumeEpisode.number]
                val resumeDownloaded = firstDl?.status == DownloadStatus.COMPLETED.name
                val hasPartialProgress = watchProgress != null && watchProgress.progressFraction in 0.02f..0.95f

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onPlayEpisode(resumeEpisode, selectedQuality) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonPrimary,
                            contentColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("detail_play_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                resumeDownloaded && hasPartialProgress -> "Reprendre Hors-Ligne"
                                resumeDownloaded -> "Regarder Hors-Ligne"
                                hasPartialProgress -> if (allEpisodes.size > 1) {
                                    "Reprendre Ep. ${resumeEpisode.number} (${selectedQuality.resolutionTag})"
                                } else {
                                    "Reprendre (${selectedQuality.resolutionTag})"
                                }
                                else -> if (allEpisodes.size > 1) {
                                    "Lire Ep. 1 (${selectedQuality.resolutionTag})"
                                } else {
                                    "Regarder (${selectedQuality.resolutionTag})"
                                }
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (!resumeDownloaded) {
                        OutlinedButton(
                            onClick = {
                                pendingQualityPicker = resumeEpisode to QualityPickerPurpose.PLAY_ONLINE
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaGold.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("detail_choose_play_quality")
                        ) {
                            Icon(Icons.Filled.Hd, contentDescription = "Choisir la qualité", tint = CinemaGold)
                        }
                    }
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

                    if (allEpisodes.size == 1) {
                        OutlinedButton(
                            onClick = {
                                if (resumeDownloaded && firstDl != null) {
                                    onDeleteDownload(firstDl.downloadKey)
                                } else {
                                    pendingQualityPicker = resumeEpisode to QualityPickerPurpose.DOWNLOAD_OFFLINE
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
                                    else -> "${selectedVariant.estimatedSizeMb} Mo"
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

                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onStartWatchParty(resumeEpisode) },
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CinemaGold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("detail_watch_party_button")
                ) {
                    Icon(Icons.Filled.Groups, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Regarder ensemble (Watch Party)", color = CinemaGold, fontWeight = FontWeight.SemiBold)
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

        // Manga Chapters (Scans Reader + Offline Chapter Downloads) Section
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
                if (savedMangaProgress != null) {
                    Surface(
                        color = CinemaGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 4.dp)
                            .border(1.dp, CinemaGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .clickable { onOpenMangaChapter(savedMangaProgress.first) }
                            .testTag("manga_resume_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Reprendre Ch. ${savedMangaProgress.first} • Page ${savedMangaProgress.second + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = CinemaGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Ouvrir →", color = TextPrimary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            items(chapters, key = { "chap_${it.number}" }) { chap ->
                val chapKey = "manga:${media.id}:${chap.number}"
                val chapDl = downloads.firstOrNull { it.downloadKey == chapKey }
                val isChapDone = chapDl?.status == DownloadStatus.COMPLETED.name
                val isChapBusy = chapDl?.status == DownloadStatus.DOWNLOADING.name
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 5.dp)
                        .border(
                            1.dp,
                            if (isChapDone) EmeraldOffline.copy(alpha = 0.55f) else CinemaGold.copy(alpha = 0.35f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onOpenMangaChapter(chap.number) }
                        .testTag("open_manga_chapter_${chap.number}")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(
                                    color = if (isChapDone) EmeraldOffline.copy(alpha = 0.18f) else CinemaGold.copy(alpha = 0.18f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                            contentDescription = null,
                                            tint = if (isChapDone) EmeraldOffline else CinemaGold
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(chap.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        text = if (isChapDone) {
                                            "${chap.pages.size} planches • Hors-ligne (${chapDl?.sizeMbLabel})"
                                        } else {
                                            "${chap.pages.size} planches • Webtoon / Page à page"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isChapDone) EmeraldOffline else TextSecondary
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (isChapDone && chapDl != null) {
                                            onDeleteDownload(chapDl.downloadKey)
                                        } else if (!isChapBusy) {
                                            onDownloadMangaChapter(chap)
                                        }
                                    },
                                    modifier = Modifier.testTag("download_manga_chapter_${chap.number}")
                                ) {
                                    Icon(
                                        imageVector = if (isChapDone) Icons.Filled.Delete else Icons.Filled.CloudDownload,
                                        contentDescription = if (isChapDone) "Supprimer chapitre" else "Télécharger chapitre",
                                        tint = if (isChapDone) EmeraldOffline else CinemaGold
                                    )
                                }
                                Text("Lire", color = CinemaGold, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (isChapBusy && chapDl != null) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { chapDl.progressPercent / 100f },
                                color = EmeraldOffline,
                                trackColor = ObsidianElevated,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Seasons & Episodes List (Series / Animé)
        if (allEpisodes.size > 1) {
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
                        text = if (seasons.size > 1) "Saison $selectedSeason (${seasonEpisodes.size} ép.)"
                        else "Épisodes (${seasonEpisodes.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = if (allSeasonDownloaded) EmeraldOffline.copy(alpha = 0.16f) else CinemaGold.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (allSeasonDownloaded) EmeraldOffline.copy(alpha = 0.5f) else CinemaGold.copy(alpha = 0.5f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable(enabled = !allSeasonDownloaded) {
                                onDownloadSeasonEpisodes(seasonEpisodes, selectedQuality)
                            }
                            .testTag("detail_download_all_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (allSeasonDownloaded) Icons.Filled.CloudDone else Icons.Filled.CloudDownload,
                                contentDescription = null,
                                tint = if (allSeasonDownloaded) EmeraldOffline else CinemaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (allSeasonDownloaded) "Tout hors-ligne" else "Tout (${selectedQuality.resolutionTag})",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (allSeasonDownloaded) EmeraldOffline else CinemaGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (seasons.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(seasons) { seasonNum ->
                            val isSelected = selectedSeason == seasonNum
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedSeason = seasonNum },
                                label = {
                                    Text(
                                        text = "Saison $seasonNum",
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianCard,
                                    labelColor = TextSecondary,
                                    selectedContainerColor = CrimsonPrimary,
                                    selectedLabelColor = TextPrimary
                                ),
                                modifier = Modifier.testTag("season_chip_$seasonNum")
                            )
                        }
                    }
                }
            }

            items(seasonEpisodes, key = { "s${it.seasonNumber}_e${it.number}" }) { ep ->
                val dl = downloadsMap[ep.number]
                val isCompleted = dl?.status == DownloadStatus.COMPLETED.name
                val isDownloading = dl?.status == DownloadStatus.DOWNLOADING.name
                val epVariant = remember(media, ep, selectedQuality) {
                    val list = media.variantsFor(ep)
                    list.firstOrNull { it.qualityEnum() == selectedQuality } ?: list.first()
                }

                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 5.dp)
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                        .clickable { onPlayEpisode(ep, selectedQuality) }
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
                                        text = if (isCompleted) {
                                            "${ep.durationMinutes} min • Hors-ligne (${dl?.sizeMbLabel} • ${dl?.qualityLabel})"
                                        } else {
                                            "${ep.durationMinutes} min • ${epVariant.quality} (~${epVariant.estimatedSizeMb} Mo)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isCompleted) EmeraldOffline else TextSecondary
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (isCompleted && dl != null) {
                                        onDeleteDownload(dl.downloadKey)
                                    } else if (!isDownloading) {
                                        pendingQualityPicker = ep to QualityPickerPurpose.DOWNLOAD_OFFLINE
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
                                text = String.format(Locale.FRANCE, "%.1f / 5", avgStars),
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

    pendingQualityPicker?.let { (episode, purpose) ->
        val variants = remember(media, episode) { media.variantsFor(episode) }
        QualitySelectionDialog(
            title = media.title,
            subtitle = episode.title,
            purpose = purpose,
            variants = variants,
            selectedQuality = selectedQuality,
            availableStorageLabel = if (purpose == QualityPickerPurpose.DOWNLOAD_OFFLINE) availableStorageLabel else null,
            onConfirmVariant = { chosen ->
                val qEnum = chosen.qualityEnum()
                selectedQuality = qEnum
                pendingQualityPicker = null
                when (purpose) {
                    QualityPickerPurpose.PLAY_ONLINE -> onPlayEpisode(episode, qEnum)
                    QualityPickerPurpose.DOWNLOAD_OFFLINE -> onDownloadEpisode(episode, qEnum)
                }
            },
            onDismiss = { pendingQualityPicker = null }
        )
    }
}
