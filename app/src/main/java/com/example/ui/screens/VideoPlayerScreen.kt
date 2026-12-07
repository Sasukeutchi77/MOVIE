package com.example.ui.screens

import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAndroidRectF
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.toRect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.local.DownloadStatus
import com.example.data.local.OfflineDownloadEntity
import com.example.data.model.CatalogMedia
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.io.File

private enum class SubtitleLanguage(val label: String) {
    OFF("Désactivés"),
    FR("Français (VF / STFR)"),
    EN("English (VOST)")
}

private enum class SubtitleSizeOption(val label: String, val sizeSp: Int) {
    SMALL("Petit", 13),
    MEDIUM("Moyen", 16),
    LARGE("Grand", 20)
}

private enum class AudioPreference(val label: String, val langCode: String) {
    VF("Français (VF)", "fr"),
    VOSTFR("Version Originale", "en")
}

internal fun Context.findActivity(): ComponentActivity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is ComponentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    media: CatalogMedia,
    initialEpisodeNumber: Int,
    initialPositionSeconds: Long = 0L,
    downloads: List<OfflineDownloadEntity>,
    isOfflineMode: Boolean,
    isInPipMode: Boolean = false,
    onProgressUpdate: (episodeNumber: Int, positionSec: Long, durationSec: Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val episodes = remember(media) { media.parsedEpisodes() }
    var currentEpisode by remember(media.id, initialEpisodeNumber) {
        mutableStateOf(episodes.firstOrNull { it.number == initialEpisodeNumber } ?: episodes.first())
    }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var isControlsLocked by remember { mutableStateOf(false) }
    var showTrackDialog by remember { mutableStateOf(false) }
    var subtitleLanguage by remember { mutableStateOf(SubtitleLanguage.FR) }
    var subtitleSize by remember { mutableStateOf(SubtitleSizeOption.MEDIUM) }
    var audioPreference by remember { mutableStateOf(AudioPreference.VF) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var playbackEnded by remember { mutableStateOf(false) }
    var initialSeekApplied by remember(media.id, initialEpisodeNumber) { mutableStateOf(false) }

    val nextEpisode = remember(episodes, currentEpisode.number) {
        episodes.firstOrNull { it.number > currentEpisode.number }
    }

    val localDownload = remember(downloads, media.id, currentEpisode.number) {
        downloads.firstOrNull {
            it.mediaId == media.id &&
                it.episodeNumber == currentEpisode.number &&
                it.status == DownloadStatus.COMPLETED.name &&
                File(it.localFilePath).exists() &&
                File(it.localFilePath).length() > 0L
        }
    }

    val isPlayingOffline = localDownload != null
    val cannotStreamBecauseOffline = isOfflineMode && !isPlayingOffline

    val streamUri = remember(localDownload, currentEpisode, media) {
        if (localDownload != null) {
            Uri.fromFile(File(localDownload.localFilePath))
        } else {
            Uri.parse(currentEpisode.videoUrl.ifBlank { media.videoUrl })
        }
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    // Apply Audio/Subtitle TrackSelectionParameters whenever changed
    LaunchedEffect(audioPreference, subtitleLanguage) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(audioPreference.langCode)
        if (subtitleLanguage == SubtitleLanguage.OFF) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setPreferredTextLanguage(if (subtitleLanguage == SubtitleLanguage.FR) "fr" else "en")
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    // PiP onUserLeaveHint for API 26..30
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        DisposableEffect(activity, cannotStreamBecauseOffline) {
            val act = activity
            val onLeave = Runnable {
                if (!cannotStreamBecauseOffline && act != null) {
                    act.enterPictureInPictureMode(PictureInPictureParams.Builder().build())
                }
            }
            act?.addOnUserLeaveHintListener(onLeave)
            onDispose {
                act?.removeOnUserLeaveHintListener(onLeave)
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                playbackEnded = playbackState == Player.STATE_ENDED
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activity != null) {
                activity.setPictureInPictureParams(
                    PictureInPictureParams.Builder().setAutoEnterEnabled(false).build()
                )
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            val posSec = (exoPlayer.currentPosition / 1000L).coerceAtLeast(0L)
            val durSec = (exoPlayer.duration / 1000L).coerceAtLeast(currentEpisode.durationMinutes * 60L)
            onProgressUpdate(currentEpisode.number, posSec, durSec)
            exoPlayer.release()
        }
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(streamUri, cannotStreamBecauseOffline) {
        playbackEnded = false
        if (!cannotStreamBecauseOffline) {
            exoPlayer.setMediaItem(MediaItem.fromUri(streamUri))
            exoPlayer.prepare()
            if (!initialSeekApplied && currentEpisode.number == initialEpisodeNumber && initialPositionSeconds > 3L) {
                exoPlayer.seekTo(initialPositionSeconds * 1000L)
                initialSeekApplied = true
            }
            exoPlayer.playWhenReady = true
        } else {
            exoPlayer.stop()
        }
    }

    // Sync position every 1s for live subtitles + save progress every 5s
    LaunchedEffect(exoPlayer, currentEpisode.number) {
        var tick = 0
        while (true) {
            delay(1000L)
            tick++
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (tick % 5 == 0) {
                val posSec = currentPosMs / 1000L
                val durSec = (exoPlayer.duration / 1000L).coerceAtLeast(currentEpisode.durationMinutes * 60L)
                if (posSec > 0L) {
                    onProgressUpdate(currentEpisode.number, posSec, durSec)
                }
            }
        }
    }

    BackHandler(enabled = !isInPipMode) {
        if (isControlsLocked) {
            isControlsLocked = false
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            onBack()
        }
    }

    val liveSubtitleText = remember(currentPosMs, subtitleLanguage, media.title, currentEpisode.title) {
        buildTimedSubtitleLine(
            posSeconds = (currentPosMs / 1000L),
            language = subtitleLanguage,
            mediaTitle = media.title,
            episodeTitle = currentEpisode.title
        )
    }

    val pipModifier = Modifier.onGloballyPositioned { layoutCoordinates ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            val builder = PictureInPictureParams.Builder()
            val vSize = exoPlayer.videoSize
            if (!cannotStreamBecauseOffline && vSize != VideoSize.UNKNOWN && vSize.width > 0 && vSize.height > 0) {
                val ratio = vSize.width.toFloat() / vSize.height.toFloat()
                if (ratio in 0.42f..2.38f) {
                    builder.setAspectRatio(Rational(vSize.width, vSize.height))
                } else {
                    builder.setAspectRatio(Rational(16, 9))
                }
                val sourceRect = layoutCoordinates.boundsInWindow().toAndroidRectF().toRect()
                builder.setSourceRectHint(sourceRect)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(!cannotStreamBecauseOffline)
            }
            activity.setPictureInPictureParams(builder.build())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(if (isInPipMode) Modifier else Modifier.statusBarsPadding().navigationBarsPadding())
    ) {
        // Top Player Bar (hidden when in PiP mode or touch-locked)
        if (!isInPipMode && !isControlsLocked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBlack)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = {
                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            onBack()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quitter le lecteur",
                            tint = TextPrimary
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text(
                            text = media.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentEpisode.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Subtitles & Audio Tracks button
                    IconButton(
                        onClick = { showTrackDialog = true },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("player_subtitles_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ClosedCaption,
                            contentDescription = "Sous-titres et audio",
                            tint = if (subtitleLanguage != SubtitleLanguage.OFF) CinemaGold else TextSecondary
                        )
                    }

                    // Playback speed control
                    Box {
                        Surface(
                            color = ObsidianCard,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clickable { showSpeedMenu = true }
                                .testTag("player_speed_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.Filled.Speed, contentDescription = "Vitesse", tint = CinemaGold, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "${playbackSpeed}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showSpeedMenu,
                            onDismissRequest = { showSpeedMenu = false },
                            containerColor = ObsidianCard
                        ) {
                            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (speed == 1.0f) "1.0x (Normal)" else "${speed}x",
                                            color = if (playbackSpeed == speed) CinemaGold else TextPrimary,
                                            fontWeight = if (playbackSpeed == speed) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        playbackSpeed = speed
                                        showSpeedMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Picture-in-Picture button
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null && !cannotStreamBecauseOffline) {
                        IconButton(
                            onClick = {
                                activity.enterPictureInPictureMode(PictureInPictureParams.Builder().build())
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("player_pip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureInPictureAlt,
                                contentDescription = "Picture-in-Picture",
                                tint = TextPrimary
                            )
                        }
                    }

                    // Touch Lock button
                    IconButton(
                        onClick = { isControlsLocked = true },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("player_lock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LockOpen,
                            contentDescription = "Verrouiller l'écran",
                            tint = TextPrimary
                        )
                    }

                    // Landscape / Fullscreen toggle
                    IconButton(
                        onClick = {
                            isLandscape = !isLandscape
                            activity?.requestedOrientation = if (isLandscape) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            }
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isLandscape) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = "Plein écran",
                            tint = TextPrimary
                        )
                    }
                }
            }
        }

        // Media3 PlayerView + Synchronized Subtitles + Lock Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black)
                .then(pipModifier),
            contentAlignment = Alignment.Center
        ) {
            if (cannotStreamBecauseOffline) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Épisode non téléchargé",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Vous êtes actuellement hors connexion. Téléchargez ce titre ou sélectionnez une vidéo déjà téléchargée dans l'onglet Hors-ligne.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                    ) {
                        Text("Retour")
                    }
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = !isControlsLocked && !isInPipMode
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { view ->
                        view.useController = !isControlsLocked && !isInPipMode
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("exo_player_view")
                )

                // Synchronized Subtitle Overlay
                if (liveSubtitleText != null && !isInPipMode) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = if (isControlsLocked) 24.dp else 56.dp)
                    ) {
                        Text(
                            text = liveSubtitleText,
                            fontSize = subtitleSize.sizeSp.sp,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // Floating Unlock Pill when Touch Locked
                if (isControlsLocked && !isInPipMode) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .border(1.dp, CinemaGold, RoundedCornerShape(20.dp))
                            .clickable { isControlsLocked = false }
                            .testTag("player_unlock_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Déverrouiller", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Online/Offline subtle source badge on top-left when unlocked & not in PiP
                if (!isInPipMode && !isControlsLocked) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlayingOffline) Icons.Filled.CloudDone else Icons.Filled.Wifi,
                                contentDescription = null,
                                tint = if (isPlayingOffline) EmeraldOffline else CrimsonPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${if (isPlayingOffline) "Hors-ligne" else "Streaming HD"} • ${audioPreference.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPlayingOffline) EmeraldOffline else TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (playbackEnded && nextEpisode != null && !isInPipMode) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp)
                    ) {
                        Button(
                            onClick = { currentEpisode = nextEpisode },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(4.dp)
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Épisode suivant (${nextEpisode.number})", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Quick Seek & Next Episode Controls Bar
        if (!cannotStreamBecauseOffline && !isInPipMode && !isControlsLocked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBlack)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        color = ObsidianCard,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Replay10, contentDescription = "Reculer 10s", tint = TextPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("-10s", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                    Surface(
                        color = ObsidianCard,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable {
                            val dur = exoPlayer.duration
                            val target = exoPlayer.currentPosition + 10_000L
                            exoPlayer.seekTo(if (dur > 0L) target.coerceAtMost(dur) else target)
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("+10s", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Filled.Forward10, contentDescription = "Avancer 10s", tint = TextPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (nextEpisode != null) {
                    Surface(
                        color = CrimsonPrimary.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable { currentEpisode = nextEpisode }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Ep. suivant", style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Filled.SkipNext, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Episode Switcher Bar (if Series / Manga)
        if (episodes.size > 1 && !isInPipMode && !isControlsLocked) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBlack)
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = "Épisodes",
                    style = MaterialTheme.typography.labelLarge,
                    color = CinemaGold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(episodes, key = { it.number }) { ep ->
                        val active = ep.number == currentEpisode.number
                        val epDownloaded = downloads.any {
                            it.mediaId == media.id &&
                                it.episodeNumber == ep.number &&
                                it.status == DownloadStatus.COMPLETED.name
                        }
                        Surface(
                            color = if (active) CrimsonPrimary else ObsidianCard,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable { currentEpisode = ep }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                if (epDownloaded) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudDone,
                                        contentDescription = "Hors-ligne",
                                        tint = EmeraldOffline,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                }
                                Text(
                                    text = "Ep. ${ep.number} • ${ep.durationMinutes}m",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTrackDialog) {
        AlertDialog(
            onDismissRequest = { showTrackDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Audio & Sous-titres", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Piste Audio", style = MaterialTheme.typography.labelLarge, color = CinemaGold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioPreference.entries.forEach { pref ->
                            FilterChip(
                                selected = audioPreference == pref,
                                onClick = { audioPreference = pref },
                                label = { Text(pref.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonPrimary,
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }

                    Text("Sous-titres", style = MaterialTheme.typography.labelLarge, color = CinemaGold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = subtitleLanguage == lang,
                                onClick = { subtitleLanguage = lang },
                                label = { Text(lang.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonPrimary,
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }

                    if (subtitleLanguage != SubtitleLanguage.OFF) {
                        Text("Taille du texte", style = MaterialTheme.typography.labelLarge, color = CinemaGold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SubtitleSizeOption.entries.forEach { opt ->
                                FilterChip(
                                    selected = subtitleSize == opt,
                                    onClick = { subtitleSize = opt },
                                    label = { Text(opt.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CinemaGold.copy(alpha = 0.25f),
                                        selectedLabelColor = CinemaGold
                                    )
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTrackDialog = false }) {
                    Text("Appliquer", color = CinemaGold)
                }
            }
        )
    }
}

private fun buildTimedSubtitleLine(
    posSeconds: Long,
    language: SubtitleLanguage,
    mediaTitle: String,
    episodeTitle: String
): String? {
    if (language == SubtitleLanguage.OFF) return null
    val slot = (posSeconds / 6L).toInt() % 5
    return when (language) {
        SubtitleLanguage.FR -> when (slot) {
            0 -> "$mediaTitle — $episodeTitle"
            1 -> "[Ambiance cinématographique Faso.cinema]"
            2 -> "« Restons vigilants, la mission commence maintenant. »"
            3 -> "« Le temps joue contre nous, avançons sans hésiter. »"
            else -> "« Chaque choix forge notre destinée. »"
        }
        SubtitleLanguage.EN -> when (slot) {
            0 -> "$mediaTitle — $episodeTitle"
            1 -> "[Cinematic score playing — Faso.cinema]"
            2 -> "\"Stay sharp, the mission begins right now.\""
            3 -> "\"Time is running out, let's move forward.\""
            else -> "\"Every decision shapes our destiny.\""
        }
        SubtitleLanguage.OFF -> null
    }
}
