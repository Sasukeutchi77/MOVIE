package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.catalog.CuratedCatalog
import com.example.data.catalog.DynamicCatalogRepository
import com.example.data.model.AccountRole
import com.example.data.model.CatalogMedia
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaReview
import com.example.data.model.MediaSection
import com.example.data.model.UserAccount
import com.example.data.remote.MuxAssetSummary
import com.example.data.remote.MuxMediaHelper
import com.example.ui.components.AddEpisodeDialog
import com.example.ui.components.CloudSyncAccountCard
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.auth.FirebaseUser

@Composable
fun CinemaStudioScreen(
    userAccount: UserAccount?,
    firebaseUser: FirebaseUser? = null,
    currentUserId: String,
    catalog: List<CatalogMedia>,
    reviews: List<MediaReview>,
    isActionLoading: Boolean,
    catalogFeedUrl: String,
    catalogSourceName: String,
    isMuxApiConfigured: Boolean,
    muxAssets: List<MuxAssetSummary>,
    isMuxLoading: Boolean,
    muxUploadStage: String?,
    muxUploadProgress: Float?,
    onSignInGoogle: () -> Unit = {},
    onSignOutGoogle: () -> Unit = {},
    onUpdateCatalogFeedUrl: (String) -> Unit,
    onImportCatalogJson: (String, () -> Unit) -> Unit,
    onRefreshMuxAssets: () -> Unit,
    onUploadVideoToMux: (Uri, (MuxAssetSummary) -> Unit) -> Unit,
    onActivateCinemaAccount: (String) -> Unit,
    onPublishMedia: (CatalogMedia, () -> Unit) -> Unit,
    onAddEpisodeToSeries: (CatalogMedia, Int, String, Int, String, Int, Int, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteMedia: (String) -> Unit,
    onSelectMedia: (CatalogMedia) -> Unit
) {
    val isCinema = userAccount?.roleEnum() == AccountRole.CINEMA
    val myPublications = remember(catalog, currentUserId) {
        catalog.filter { (it.creatorId == currentUserId || it.creatorId == "local_user") && !it.bundledOnly }
    }
    val myPubIds = remember(myPublications) { myPublications.map { it.id }.toSet() }
    val studioReviews = remember(reviews, myPubIds) {
        reviews.filter { it.mediaId in myPubIds }
    }

    var cinemaNameInput by remember(userAccount?.cinemaName) {
        mutableStateOf(userAccount?.cinemaName?.ifBlank { "Studio ${userAccount.displayName}" } ?: "Cinéma Faso")
    }
    var showPublishDialog by remember { mutableStateOf(false) }
    var episodeTargetMedia by remember { mutableStateOf<CatalogMedia?>(null) }
    var preselectedMuxAsset by remember { mutableStateOf<MuxAssetSummary?>(null) }
    var feedUrlInput by remember(catalogFeedUrl) { mutableStateOf(catalogFeedUrl) }
    var showJsonImportDialog by remember { mutableStateOf(false) }
    var showDbGuideDialog by remember { mutableStateOf(false) }
    var jsonImportInput by remember { mutableStateOf(DynamicCatalogRepository.sampleJsonTemplate) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Studio Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_banner),
                    contentDescription = "Studio Cinéma",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(ObsidianBlack.copy(alpha = 0.25f), ObsidianBlack)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Surface(color = CinemaGold, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = "ESPACE CRÉATEUR • HÉBERGEMENT MUX",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianBlack,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isCinema) userAccount?.cinemaName?.ifBlank { "Studio Faso.cinema" } ?: "Studio Faso"
                        else "Devenez Partenaire Cinéma",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Hébergez vos vidéos sur Mux et diffusez gratuitement pour tous les spectateurs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        // Cloud Firestore Sync Account Card
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                CloudSyncAccountCard(
                    firebaseUser = firebaseUser,
                    isLoading = isActionLoading,
                    onSignIn = onSignInGoogle,
                    onSignOut = onSignOutGoogle
                )
            }
        }

        if (!isCinema) {
            item {
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .border(1.dp, CinemaGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Compte Normal détecté",
                            style = MaterialTheme.typography.titleLarge,
                            color = CinemaGold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Passez en Compte Cinéma pour héberger vos vidéos sur Mux et publier films, séries et mangas gratuitement dans Faso.cinema.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = cinemaNameInput,
                            onValueChange = { cinemaNameInput = it },
                            label = { Text("Nom de votre Cinéma / Studio") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { onActivateCinemaAccount(cinemaNameInput) },
                            enabled = !isActionLoading && cinemaNameInput.trim().length >= 2,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaGold,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("activate_cinema_account_button")
                        ) {
                            Icon(Icons.Filled.MovieCreation, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Activer mon Compte Cinéma", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // Analytics Cards
            item {
                val totalViews = myPublications.sumOf { it.viewsCount }
                val totalDownloads = myPublications.sumOf { it.downloadsCount }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioStatCard("Publications", "${myPublications.size}", CinemaGold, Modifier.weight(1f))
                    StudioStatCard("Vues", "$totalViews", CrimsonPrimary, Modifier.weight(1f))
                    StudioStatCard("Hors-ligne", "$totalDownloads", EmeraldOffline, Modifier.weight(1f))
                }
            }

            // Mux Hosting Configuration Card
            item {
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .border(
                            1.dp,
                            if (isMuxApiConfigured) EmeraldOffline.copy(alpha = 0.45f) else CinemaGold.copy(alpha = 0.4f),
                            RoundedCornerShape(16.dp)
                        )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = if (isMuxApiConfigured) Icons.Filled.CloudDone else Icons.Filled.CloudUpload,
                                    contentDescription = null,
                                    tint = if (isMuxApiConfigured) EmeraldOffline else CinemaGold
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Hébergement Vidéo Mux",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isMuxApiConfigured) {
                                            "API Mux active • Streaming HLS (.m3u8) & Direct Upload prêts"
                                        } else {
                                            "Playback ID / URL stream.mux.com actifs • Ajoutez MUX_TOKEN_ID & MUX_TOKEN_SECRET dans Secrets pour l'envoi direct"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            if (isMuxApiConfigured) {
                                IconButton(
                                    onClick = onRefreshMuxAssets,
                                    enabled = !isMuxLoading
                                ) {
                                    if (isMuxLoading) {
                                        CircularProgressIndicator(Modifier.size(18.dp), color = CinemaGold, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Filled.Refresh, contentDescription = "Actualiser Mux", tint = CinemaGold)
                                    }
                                }
                            }
                        }

                        if (muxAssets.isNotEmpty()) {
                            Text(
                                text = "Vidéos prêtes sur votre compte Mux (${muxAssets.size}) :",
                                style = MaterialTheme.typography.labelSmall,
                                color = CinemaGold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(muxAssets, key = { it.assetId }) { asset ->
                                    Surface(
                                        color = ObsidianElevated,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .width(170.dp)
                                            .border(1.dp, OutlineSubtle, RoundedCornerShape(12.dp))
                                            .clickable {
                                                preselectedMuxAsset = asset
                                                showPublishDialog = true
                                            }
                                    ) {
                                        Column {
                                            AsyncImage(
                                                model = ImageRequest.Builder(LocalContext.current)
                                                    .data(asset.thumbnailUrl)
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = asset.playbackId,
                                                contentScale = ContentScale.Crop,
                                                placeholder = painterResource(id = R.drawable.img_studio_banner),
                                                error = painterResource(id = R.drawable.img_studio_banner),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(82.dp)
                                            )
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                Text(
                                                    text = "Mux • ${asset.durationMinutes} min",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CinemaGold,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = asset.playbackId,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Publish CTA
            item {
                Button(
                    onClick = {
                        preselectedMuxAsset = null
                        showPublishDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(52.dp)
                        .testTag("studio_publish_cta")
                ) {
                    Icon(Icons.Filled.Publish, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Publier un Film, Série ou Manga", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            item {
                Text(
                    text = "Vos œuvres publiées (${myPublications.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            if (myPublications.isEmpty()) {
                item {
                    Surface(
                        color = ObsidianCard,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(38.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("Aucune publication pour l'instant", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Appuyez sur « Publier un Film, Série ou Manga » pour héberger sur Mux et diffuser gratuitement.",
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else {
                items(myPublications, key = { it.id }) { item ->
                    val pubReviews = studioReviews.filter { it.mediaId == item.id }
                    val isMuxHosted = MuxMediaHelper.isMuxSource(item.videoUrl)
                    Surface(
                        color = ObsidianCard,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                            .clickable { onSelectMedia(item) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(item.posterUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                placeholder = painterResource(id = R.drawable.img_studio_banner),
                                error = painterResource(id = R.drawable.img_studio_banner),
                                modifier = Modifier
                                    .size(width = 74.dp, height = 56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.sectionEnum().label} • ${item.category}" + if (isMuxHosted) " • Mux HLS" else " • Gratuit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinemaGold
                                )
                                Text(
                                    text = "${item.viewsCount} vues • ${item.episodes.size.coerceAtLeast(1)} ép. • ${pubReviews.size} avis",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            if (item.sectionEnum() != MediaSection.FILMS) {
                                IconButton(
                                    onClick = { episodeTargetMedia = item },
                                    modifier = Modifier.testTag("studio_add_episode_${item.id}")
                                ) {
                                    Icon(Icons.Filled.PlaylistAdd, contentDescription = "Ajouter épisode", tint = CinemaGold)
                                }
                            }
                            IconButton(onClick = { onDeleteMedia(item.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Supprimer", tint = CrimsonPrimary)
                            }
                        }
                    }
                }
            }

            if (studioReviews.isNotEmpty()) {
                item {
                    Text(
                        text = "Avis des spectateurs reçus (${studioReviews.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
                items(studioReviews.take(10), key = { "st_rev_${it.id}" }) { rev ->
                    val pubTitle = myPublications.firstOrNull { it.id == rev.mediaId }?.title ?: ""
                    Surface(
                        color = ObsidianCard,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${rev.authorName} • $pubTitle", color = CinemaGold, style = MaterialTheme.typography.labelLarge)
                                Row {
                                    repeat(rev.ratingStars) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(rev.comment, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Dynamic Catalog JSON & Database Feed Card (always accessible)
        item {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Catalogue Dynamique (JSON / Base de données)",
                        style = MaterialTheme.typography.titleMedium,
                        color = CinemaGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Source active : $catalogSourceName • Ajoutez films, séries, saisons et variantes sans recompiler l'application.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = feedUrlInput,
                        onValueChange = { feedUrlInput = it },
                        label = { Text("URL flux JSON distant (HTTPS / API / GitHub Raw)") },
                        placeholder = { Text("https://exemple.com/catalog.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onUpdateCatalogFeedUrl(feedUrlInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Synchroniser URL", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showJsonImportDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Importer JSON", color = CinemaGold, maxLines = 1)
                        }
                    }
                    TextButton(
                        onClick = { showDbGuideDialog = true },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Voir le guide Base de données & Script API", color = CinemaGold)
                    }
                }
            }
        }
    }

    episodeTargetMedia?.let { target ->
        AddEpisodeDialog(
            media = target,
            isLoading = isActionLoading,
            onSubmit = { seasonNum, epTitle, durMin, rawUrl, introStart, introEnd ->
                onAddEpisodeToSeries(target, seasonNum, epTitle, durMin, rawUrl, introStart, introEnd) {
                    episodeTargetMedia = null
                }
            },
            onDismiss = { episodeTargetMedia = null }
        )
    }

    if (showJsonImportDialog) {
        AlertDialog(
            onDismissRequest = { showJsonImportDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Importer un JSON dynamique", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Collez un objet film/série ou un flux complet {\"items\": [...]} avec variantes 480p/720p/1080p.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = jsonImportInput,
                        onValueChange = { jsonImportInput = it },
                        minLines = 8,
                        maxLines = 14,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportCatalogJson(jsonImportInput) {
                            showJsonImportDialog = false
                        }
                    },
                    enabled = !isActionLoading && jsonImportInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) {
                    Text("Ajouter au catalogue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJsonImportDialog = false }) {
                    Text("Fermer", color = TextSecondary)
                }
            }
        )
    }

    if (showDbGuideDialog) {
        AlertDialog(
            onDismissRequest = { showDbGuideDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Brancher une Base & Script d'ajout", color = CinemaGold) },
            text = {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "1. Structure JSON / Firestore",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Chaque document contient id, title, synopsis, section (FILMS/SERIES/MANGA), category, posterUrl, videoUrl, variants [{quality: \"480p\"|\"720p\"|\"1080p\", url, estimatedSizeMb}] et seasons [{seasonNumber, episodes: [...]}].",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    item {
                        Text(
                            text = "2. Brancher une source distante sans recompiler",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Hébergez votre JSON (Firebase Hosting, Supabase Storage, API REST ou GitHub Raw), collez l'URL HTTPS dans le champ « URL flux JSON distant » puis appuyez sur Synchroniser. L'application met en cache hors-ligne automatiquement dans Room.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    item {
                        Text(
                            text = "3. Automatisation (Script & Guide complet)",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Un jeu d'exemple complet se trouve dans assets/catalog_demo.json et le guide + script Python automatisé (push vers Firestore REST / JSON + Mux) est fourni dans docs/CATALOG_DATABASE_GUIDE.md et docs/push_catalog_item.py.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CinemaGold
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDbGuideDialog = false }) {
                    Text("Compris", color = CinemaGold)
                }
            }
        )
    }

    if (showPublishDialog) {
        PublishMediaDialog(
            creatorName = userAccount?.cinemaName?.ifBlank { userAccount.displayName } ?: "Studio Faso",
            isLoading = isActionLoading,
            isMuxApiConfigured = isMuxApiConfigured,
            muxAssets = muxAssets,
            initialMuxAsset = preselectedMuxAsset,
            muxUploadStage = muxUploadStage,
            muxUploadProgress = muxUploadProgress,
            onUploadVideoToMux = onUploadVideoToMux,
            onDismiss = {
                showPublishDialog = false
                preselectedMuxAsset = null
            },
            onSubmit = { media ->
                onPublishMedia(media) {
                    showPublishDialog = false
                    preselectedMuxAsset = null
                }
            }
        )
    }
}

@Composable
private fun StudioStatCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianCard,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = accent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PublishMediaDialog(
    creatorName: String,
    isLoading: Boolean,
    isMuxApiConfigured: Boolean,
    muxAssets: List<MuxAssetSummary>,
    initialMuxAsset: MuxAssetSummary?,
    muxUploadStage: String?,
    muxUploadProgress: Float?,
    onUploadVideoToMux: (Uri, (MuxAssetSummary) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (CatalogMedia) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var synopsis by remember { mutableStateOf("") }
    var section by remember { mutableStateOf(MediaSection.FILMS) }
    var category by remember { mutableStateOf("Drame") }
    var releaseYearText by remember { mutableStateOf("2026") }
    var durationText by remember(initialMuxAsset) {
        mutableStateOf((initialMuxAsset?.durationMinutes ?: 95).toString())
    }
    var maturityRating by remember { mutableStateOf("+12") }
    var videoUrl by remember(initialMuxAsset) {
        mutableStateOf(initialMuxAsset?.hlsUrl ?: CuratedCatalog.sampleStreams.first().second)
    }
    var posterUrl by remember(initialMuxAsset) {
        mutableStateOf(initialMuxAsset?.thumbnailUrl ?: CuratedCatalog.samplePosters.first().second)
    }
    var featured by remember { mutableStateOf(false) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadVideoToMux(uri) { asset ->
                videoUrl = asset.hlsUrl
                posterUrl = asset.thumbnailUrl
                durationText = asset.durationMinutes.toString()
            }
        }
    }

    val episodeUrls = remember {
        mutableStateListOf(
            MediaEpisode(1, "Épisode 1 : Commencement", 24, CuratedCatalog.sampleStreams.first().second),
            MediaEpisode(2, "Épisode 2 : Révélation", 25, CuratedCatalog.sampleStreams[1].second)
        )
    }

    val detectedMuxPlaybackId = remember(videoUrl) { MuxMediaHelper.extractPlaybackId(videoUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Publier sur Faso.cinema", color = TextPrimary) },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.height(470.dp)
            ) {
                item {
                    Text("Type de contenu", style = MaterialTheme.typography.labelLarge, color = CinemaGold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MediaSection.entries.forEach { sec ->
                            FilterChip(
                                selected = section == sec,
                                onClick = {
                                    section = sec
                                    category = sec.categories.drop(1).first()
                                },
                                label = { Text(sec.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonPrimary,
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }
                }

                // Mux Video Hosting Upload & Source Block
                item {
                    Surface(
                        color = ObsidianElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CinemaGold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Hébergement vidéo Mux", style = MaterialTheme.typography.labelLarge, color = CinemaGold)

                            if (isMuxApiConfigured) {
                                OutlinedButton(
                                    onClick = {
                                        videoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    enabled = muxUploadStage == null,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("mux_upload_video_button")
                                ) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = CinemaGold)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (muxUploadStage == null) "Téléverser une vidéo sur Mux" else "Envoi en cours...",
                                        color = CinemaGold
                                    )
                                }
                            } else {
                                Text(
                                    text = "Collez un Playback ID Mux (ou URL stream.mux.com). Pour téléverser directement depuis le téléphone, configurez MUX_TOKEN_ID et MUX_TOKEN_SECRET dans les Secrets.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }

                            if (muxUploadStage != null) {
                                Text(muxUploadStage, style = MaterialTheme.typography.labelSmall, color = EmeraldOffline)
                                LinearProgressIndicator(
                                    progress = { muxUploadProgress ?: 0.5f },
                                    color = EmeraldOffline,
                                    trackColor = ObsidianCard,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (muxAssets.isNotEmpty()) {
                                Text("Ou choisir une vidéo déjà sur Mux :", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    muxAssets.take(4).forEach { asset ->
                                        val selected = videoUrl == asset.hlsUrl
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                videoUrl = asset.hlsUrl
                                                posterUrl = asset.thumbnailUrl
                                                durationText = asset.durationMinutes.toString()
                                            },
                                            label = { Text("Mux ${asset.playbackId.take(8)}…", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = videoUrl,
                                onValueChange = { videoUrl = it },
                                label = { Text("Mux Playback ID ou URL (.m3u8 / MP4)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (detectedMuxPlaybackId != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Mux HLS prêt : $detectedMuxPlaybackId",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldOffline,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    TextButton(
                                        onClick = {
                                            posterUrl = MuxMediaHelper.resolveThumbnailUrl(detectedMuxPlaybackId) ?: posterUrl
                                        }
                                    ) {
                                        Text("Miniature Mux", color = CinemaGold)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Titre (min. 2 car.)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = synopsis,
                        onValueChange = { synopsis = it },
                        label = { Text("Synopsis (min. 10 car.)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Text("Affiche / Miniature", style = MaterialTheme.typography.labelLarge, color = CinemaGold)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CuratedCatalog.samplePosters) { (label, url) ->
                            val isSelected = posterUrl == url
                            Box(
                                modifier = Modifier
                                    .size(width = 86.dp, height = 58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) CinemaGold else OutlineSubtle,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { posterUrl = url }
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).build(),
                                    contentDescription = label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = CinemaGold,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = posterUrl,
                        onValueChange = { posterUrl = it },
                        label = { Text("URL d'affiche personnalisée") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Text("Catégorie", style = MaterialTheme.typography.labelLarge, color = CinemaGold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        section.categories.filter { it != "Tous" }.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = releaseYearText,
                            onValueChange = { releaseYearText = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Année") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { durationText = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("Durée (min)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Text("Classification (Accès Gratuit pour tous)", style = MaterialTheme.typography.labelLarge, color = CinemaGold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("TP", "+12", "+16", "+18").forEach { m ->
                            FilterChip(
                                selected = maturityRating == m,
                                onClick = { maturityRating = m },
                                label = { Text(m, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                item {
                    Text("Flux de démonstration rapide :", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CuratedCatalog.sampleStreams.take(3).forEach { (label, url) ->
                            FilterChip(
                                selected = videoUrl == url,
                                onClick = { videoUrl = url },
                                label = { Text(label.substringBefore(" ("), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                if (section != MediaSection.FILMS) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Épisodes (${episodeUrls.size})", style = MaterialTheme.typography.labelLarge, color = CinemaGold)
                            OutlinedButton(
                                onClick = {
                                    val nextNum = episodeUrls.size + 1
                                    episodeUrls.add(
                                        MediaEpisode(
                                            number = nextNum,
                                            title = "Épisode $nextNum",
                                            durationMinutes = 24,
                                            videoUrl = videoUrl
                                        )
                                    )
                                }
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Épisode")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            episodeUrls.forEachIndexed { idx, ep ->
                                OutlinedTextField(
                                    value = ep.title,
                                    onValueChange = { newTitle ->
                                        episodeUrls[idx] = ep.copy(title = newTitle)
                                    },
                                    label = { Text("Titre Épisode ${ep.number}") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mettre à l'affiche (Hero)", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = featured, onCheckedChange = { featured = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val year = (releaseYearText.toLongOrNull() ?: 2026L).coerceIn(1950L, 2035L)
                    val dur = (durationText.toLongOrNull() ?: 90L).coerceIn(1L, 600L)
                    val normalizedMain = MuxMediaHelper.resolveStreamUrl(videoUrl)
                    val episodesMap = if (section == MediaSection.FILMS) {
                        emptyList()
                    } else {
                        episodeUrls.map {
                            it.copy(videoUrl = MuxMediaHelper.resolveStreamUrl(it.videoUrl.ifBlank { normalizedMain })).toMap()
                        }
                    }
                    val finalPoster = posterUrl.trim().ifBlank {
                        MuxMediaHelper.resolveThumbnailUrl(normalizedMain).orEmpty()
                    }
                    onSubmit(
                        CatalogMedia(
                            creatorName = creatorName,
                            title = title.trim(),
                            synopsis = synopsis.trim(),
                            section = section.name,
                            category = category,
                            genres = listOf(category, section.label),
                            releaseYear = year,
                            durationMinutes = dur,
                            maturityRating = maturityRating,
                            posterUrl = finalPoster,
                            backdropUrl = finalPoster,
                            videoUrl = normalizedMain,
                            trailerUrl = normalizedMain,
                            rating = 8.8,
                            featured = featured,
                            episodes = episodesMap
                        )
                    )
                },
                enabled = !isLoading && muxUploadStage == null && title.trim().length >= 2 && synopsis.trim().length >= 10 && videoUrl.trim().length >= 5,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
            ) {
                if (isLoading) CircularProgressIndicator(Modifier.size(18.dp), color = TextPrimary)
                else Text("Publier maintenant")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = TextSecondary)
            }
        }
    )
}
