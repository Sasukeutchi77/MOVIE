package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadStatus
import com.example.data.local.OfflineDownloadEntity
import com.example.data.model.CatalogMedia
import com.example.data.model.DownloadQuality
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
import com.google.firebase.auth.FirebaseUser

@Composable
fun CloudSyncAccountCard(
    firebaseUser: FirebaseUser?,
    isLoading: Boolean,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    Surface(
        color = ObsidianCard,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (firebaseUser != null) EmeraldOffline.copy(alpha = 0.5f) else CinemaGold.copy(alpha = 0.45f),
                RoundedCornerShape(16.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        color = if (firebaseUser != null) EmeraldOffline.copy(alpha = 0.18f) else CinemaGold.copy(alpha = 0.18f),
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (firebaseUser != null) Icons.Filled.CloudDone else Icons.Filled.CloudSync,
                                contentDescription = null,
                                tint = if (firebaseUser != null) EmeraldOffline else CinemaGold
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (firebaseUser != null) "Synchronisation Cloud Active" else "Connexion Google & Cloud",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (firebaseUser != null) {
                                firebaseUser.email ?: firebaseUser.displayName ?: "Compte Google connecté"
                            } else {
                                "Active le catalogue Firestore en temps réel et les salons Watch Party."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (firebaseUser != null) EmeraldOffline else TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (firebaseUser == null) {
                Button(
                    onClick = onSignIn,
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = ObsidianBlack),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = ObsidianBlack, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Continuer avec Google", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("google_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Se déconnecter du Cloud", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
fun BilanCineStatsCard(
    watchHistory: List<WatchHistoryEntry>,
    downloads: List<OfflineDownloadEntity>,
    catalog: List<CatalogMedia>,
    mangaTitlesStarted: Int
) {
    val totalMinutesWatched = remember(watchHistory) {
        (watchHistory.sumOf { it.progressSeconds } / 60L).coerceAtLeast(0L)
    }
    val completedTitlesCount = remember(watchHistory) {
        watchHistory.count { it.progressFraction >= 0.85f }
    }
    val mediaById = remember(catalog) { catalog.associateBy { it.id } }

    val topGenres = remember(watchHistory, mediaById) {
        val counts = linkedMapOf<String, Int>()
        watchHistory.forEach { entry ->
            val media = mediaById[entry.mediaId]
            val genres = media?.genres?.ifEmpty { listOf(media.category) } ?: listOf(entry.section)
            genres.forEach { g ->
                if (g.isNotBlank()) counts[g] = (counts[g] ?: 0) + 1
            }
        }
        val maxVal = (counts.values.maxOrNull() ?: 1).coerceAtLeast(1)
        counts.entries.sortedByDescending { it.value }.take(3).map { (genre, count) ->
            Triple(genre, count, count.toFloat() / maxVal.toFloat())
        }
    }

    val estimatedMbSaved = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED.name }.sumOf { dl ->
            val q = DownloadQuality.fromRaw(dl.qualityLabel)
            val savedPerMin = when (q) {
                DownloadQuality.ECO -> 13 // 480p (~5 MB/min) vs 1080p (~18 MB/min)
                DownloadQuality.STANDARD -> 9 // 720p (~9 MB/min) vs 1080p (~18 MB/min)
                DownloadQuality.HD -> 0
            }
            savedPerMin * dl.durationMinutes.coerceAtLeast(1)
        }
    }

    Surface(
        color = ObsidianCard,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CinemaGold.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .testTag("bilan_cine_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.BarChart, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Mon Bilan Ciné",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "$completedTitlesCount terminé(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldOffline,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Visionnage", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Spacer(Modifier.height(4.dp))
                        val durationText = if (totalMinutesWatched >= 60L) {
                            "${totalMinutesWatched / 60L}h ${totalMinutesWatched % 60L}m"
                        } else {
                            "$totalMinutesWatched min"
                        }
                        Text(durationText, style = MaterialTheme.typography.titleMedium, color = CinemaGold, fontWeight = FontWeight.Bold)
                    }
                }

                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Savings, contentDescription = null, tint = EmeraldOffline, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Data éco.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (estimatedMbSaved > 0) "$estimatedMbSaved Mo" else "0 Mo",
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldOffline,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Mangas lus", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$mangaTitlesStarted",
                            style = MaterialTheme.typography.titleMedium,
                            color = CrimsonPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (topGenres.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Top genres regardés :",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    topGenres.forEach { (genre, count, progress) ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(genre, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                Text("$count titre(s)", style = MaterialTheme.typography.labelSmall, color = CinemaGold)
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                color = CrimsonPrimary,
                                trackColor = ObsidianElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WatchPartyLobbyDialog(
    catalog: List<CatalogMedia>,
    firebaseUser: FirebaseUser?,
    isLoading: Boolean,
    preselectedMedia: CatalogMedia?,
    preselectedEpisodeNumber: Int,
    onSignIn: () -> Unit,
    onCreateRoom: (CatalogMedia, Int) -> Unit,
    onJoinRoom: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var joinCode by remember { mutableStateOf("") }
    var chosenMedia by remember(preselectedMedia, catalog) {
        mutableStateOf(preselectedMedia ?: catalog.firstOrNull())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Groups, contentDescription = null, tint = CinemaGold)
                Spacer(Modifier.width(8.dp))
                Text("Watch Party (Ciné Ensemble)", color = TextPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Regardez un film ou un épisode en synchronisation temps réel avec vos amis grâce à un code d'invitation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                if (firebaseUser == null) {
                    Surface(
                        color = CinemaGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CinemaGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Connexion Google requise pour créer ou rejoindre un salon Watch Party en direct.",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                            Button(
                                onClick = onSignIn,
                                enabled = !isLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = ObsidianBlack),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Se connecter avec Google", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Text("Rejoindre avec un code :", style = MaterialTheme.typography.labelLarge, color = CinemaGold)
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it.uppercase().take(12) },
                        label = { Text("Code salon (ex: FASO-4821)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watch_party_join_code_input")
                    )
                    Button(
                        onClick = { onJoinRoom(joinCode) },
                        enabled = !isLoading && joinCode.trim().length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldOffline, contentColor = ObsidianBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watch_party_join_button")
                    ) {
                        Text("Rejoindre le salon", fontWeight = FontWeight.Bold)
                    }

                    if (catalog.isNotEmpty()) {
                        Text("Ou créer un nouveau salon :", style = MaterialTheme.typography.labelLarge, color = CinemaGold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(catalog.take(8), key = { "wp_${it.id}" }) { item ->
                                val selected = chosenMedia?.id == item.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { chosenMedia = item },
                                    label = { Text(item.title, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = ObsidianElevated,
                                        selectedContainerColor = CrimsonPrimary,
                                        selectedLabelColor = TextPrimary
                                    )
                                )
                            }
                        }
                        Button(
                            onClick = {
                                chosenMedia?.let { media ->
                                    val ep = if (media.id == preselectedMedia?.id) preselectedEpisodeNumber else 1
                                    onCreateRoom(media, ep)
                                }
                            },
                            enabled = !isLoading && chosenMedia != null,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("watch_party_create_button")
                        ) {
                            Text("Créer un salon Watch Party", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer", color = TextSecondary)
            }
        }
    )
}

@Composable
fun AddEpisodeDialog(
    media: CatalogMedia,
    isLoading: Boolean,
    onSubmit: (
        seasonNumber: Int,
        title: String,
        durationMinutes: Int,
        videoUrl: String,
        introStartSec: Int,
        introEndSec: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val nextSeasonDefault = remember(media) { (media.seasons().maxOrNull() ?: 1) }
    val nextEpNum = remember(media) { (media.parsedEpisodes().maxOfOrNull { it.number } ?: 0) + 1 }

    var seasonText by remember { mutableIntStateOf(nextSeasonDefault) }
    var title by remember { mutableStateOf("Épisode $nextEpNum") }
    var durationText by remember { mutableStateOf("24") }
    var videoUrl by remember { mutableStateOf(media.videoUrl) }
    var introStartText by remember { mutableStateOf("3") }
    var introEndText by remember { mutableStateOf("18") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Text("Ajouter un épisode — ${media.title}", color = TextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Saison", style = MaterialTheme.typography.labelLarge, color = CinemaGold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(nextSeasonDefault, nextSeasonDefault + 1).distinct().forEach { s ->
                        FilterChip(
                            selected = seasonText == s,
                            onClick = { seasonText = s },
                            label = {
                                Text(if (s > nextSeasonDefault) "+ Saison $s" else "Saison $s")
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ObsidianElevated,
                                selectedContainerColor = CrimsonPrimary,
                                selectedLabelColor = TextPrimary
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titre de l'épisode") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val isHttpsEpisodeUrl = videoUrl.trim().startsWith("https://", ignoreCase = true)
                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = { videoUrl = it },
                    label = { Text("URL vidéo MP4 ou HLS (.m3u8)") },
                    isError = videoUrl.isNotBlank() && !isHttpsEpisodeUrl,
                    supportingText = if (videoUrl.isNotBlank() && !isHttpsEpisodeUrl) {
                        { Text("Le lien doit commencer par https://", color = CrimsonPrimary) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Durée (min)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = introStartText,
                        onValueChange = { introStartText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Intro début (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = introEndText,
                        onValueChange = { introEndText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Intro fin (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        seasonText,
                        title,
                        (durationText.toIntOrNull() ?: 24).coerceIn(1, 300),
                        videoUrl,
                        introStartText.toIntOrNull() ?: 0,
                        introEndText.toIntOrNull() ?: 0
                    )
                },
                enabled = !isLoading && title.isNotBlank() && videoUrl.trim().startsWith("https://", ignoreCase = true),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
            ) {
                Text("Ajouter l'épisode")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = TextSecondary)
            }
        }
    )
}
