package com.example.ui.screens

import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAndroidRectF
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.toRect
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.local.DownloadStatus
import com.example.data.local.OfflineDownloadEntity
import com.example.data.model.CatalogMedia
import com.example.data.model.DownloadQuality
import com.example.data.model.VideoVariantHelper
import com.example.data.remote.WatchPartyMessage
import com.example.data.remote.WatchPartyRoom
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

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
    initialQuality: DownloadQuality = DownloadQuality.STANDARD,
    initialPositionSeconds: Long = 0L,
    downloads: List<OfflineDownloadEntity>,
    isOfflineMode: Boolean,
    isInPipMode: Boolean = false,
    watchPartyRoom: WatchPartyRoom? = null,
    currentUserId: String = "",
    watchPartyMessages: List<WatchPartyMessage> = emptyList(),
    onSyncWatchParty: (playing: Boolean, positionMs: Long, episodeNumber: Int) -> Unit = { _, _, _ -> },
    onSendWatchPartyMessage: (String) -> Unit = {},
    onLeaveWatchParty: () -> Unit = {},
    onProgressUpdate: (episodeNumber: Int, positionSec: Long, durationSec: Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val supportsPip = remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    val episodes = remember(media) { media.parsedEpisodes() }
    var currentEpisode by remember(media.id, initialEpisodeNumber) {
        mutableStateOf(episodes.firstOrNull { it.number == initialEpisodeNumber } ?: episodes.first())
    }
    var selectedQuality by remember(media.id, initialQuality) { mutableStateOf(initialQuality) }
    var showQualityMenu by remember { mutableStateOf(false) }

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
    var isBuffering by remember { mutableStateOf(true) }
    var playerErrorMessage by remember { mutableStateOf<String?>(null) }
    var retryToken by remember { mutableIntStateOf(0) }
    var resumePositionMs by remember(media.id, initialEpisodeNumber) {
        mutableLongStateOf(if (initialPositionSeconds > 3L) initialPositionSeconds * 1000L else 0L)
    }
    var gestureHudLabel by remember { mutableStateOf<String?>(null) }
    var gestureHudToken by remember { mutableIntStateOf(0) }
    var autoNextSecondsLeft by remember(currentEpisode.number) { mutableIntStateOf(5) }
    var autoNextCancelled by remember(currentEpisode.number) { mutableStateOf(false) }
    var showWatchPartyChat by remember(watchPartyRoom?.id) { mutableStateOf(watchPartyRoom != null) }
    var chatInputText by remember { mutableStateOf("") }
    var playerBoxWidthPx by remember { mutableFloatStateOf(1f) }
    var playerBoxHeightPx by remember { mutableFloatStateOf(1f) }
    val initialBrightness = remember(activity) { activity?.window?.attributes?.screenBrightness ?: -1f }
    var currentBrightness by remember {
        mutableFloatStateOf(if (initialBrightness in 0.05f..1f) initialBrightness else 0.5f)
    }
    var accumulatedVolumeDelta by remember { mutableFloatStateOf(0f) }

    val episodeVariants = remember(media, currentEpisode) {
        media.variantsFor(currentEpisode)
    }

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

    val streamUri = remember(localDownload, currentEpisode, media, selectedQuality, episodeVariants) {
        if (localDownload != null) {
            Uri.fromFile(File(localDownload.localFilePath))
        } else {
            val chosenVariantUrl = episodeVariants
                .firstOrNull { it.qualityEnum() == selectedQuality }
                ?.url
                ?.takeIf { it.isNotBlank() }
            val raw = chosenVariantUrl ?: currentEpisode.videoUrl.ifBlank { media.videoUrl }
            VideoVariantHelper.resolveStreamUrl(raw).toUri()
        }
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    // Apply Audio, Subtitle & Quality (ABR max resolution) TrackSelectionParameters whenever changed
    LaunchedEffect(audioPreference, subtitleLanguage, selectedQuality, isPlayingOffline) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(audioPreference.langCode)
        if (!isPlayingOffline) {
            when (selectedQuality) {
                DownloadQuality.ECO -> builder.setMaxVideoSize(854, 480)
                DownloadQuality.STANDARD -> builder.setMaxVideoSize(1280, 720)
                DownloadQuality.HD -> builder.clearVideoSizeConstraints()
            }
        } else {
            builder.clearVideoSizeConstraints()
        }
        if (subtitleLanguage == SubtitleLanguage.OFF) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setPreferredTextLanguage(if (subtitleLanguage == SubtitleLanguage.FR) "fr" else "en")
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    // PiP onUserLeaveHint for API 26..30
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Build.VERSION.SDK_INT < Build.VERSION_CODES.S && supportsPip) {
        DisposableEffect(activity, cannotStreamBecauseOffline) {
            val act = activity
            val onLeave = Runnable {
                if (!cannotStreamBecauseOffline && act != null) {
                    runCatching {
                        act.enterPictureInPictureMode(PictureInPictureParams.Builder().build())
                    }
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
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playerErrorMessage = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerErrorMessage = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        "Connexion réseau instable ou perdue. Vérifiez internet ou utilisez le mode Hors-ligne."
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                        "Ce lien vidéo est temporairement indisponible. Essayez une autre qualité ou réessayez."
                    else ->
                        "Impossible de lire cette vidéo (${error.errorCodeName})."
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsPip && activity != null) {
                runCatching {
                    activity.setPictureInPictureParams(
                        PictureInPictureParams.Builder().setAutoEnterEnabled(false).build()
                    )
                }
            }
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = initialBrightness
                win.attributes = lp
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

    LaunchedEffect(streamUri, cannotStreamBecauseOffline, retryToken) {
        playbackEnded = false
        playerErrorMessage = null
        if (!cannotStreamBecauseOffline) {
            isBuffering = true
            exoPlayer.setMediaItem(MediaItem.fromUri(streamUri))
            exoPlayer.prepare()
            if (resumePositionMs > 1000L) {
                exoPlayer.seekTo(resumePositionMs)
            }
            exoPlayer.playWhenReady = true
        } else {
            isBuffering = false
            exoPlayer.stop()
        }
    }

    // Sync position every 1s for live subtitles + save progress every 5s + throttled Watch Party host sync
    LaunchedEffect(exoPlayer, currentEpisode.number, watchPartyRoom?.id, watchPartyRoom?.hostUid, currentUserId) {
        var tick = 0
        var lastSyncedPlaying: Boolean? = null
        var lastSyncedPosMs = -1L
        var lastSyncedEpisode = -1
        while (true) {
            delay(1000L)
            tick++
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            currentPosMs = pos
            if (tick % 5 == 0) {
                val posSec = pos / 1000L
                val durSec = (exoPlayer.duration / 1000L).coerceAtLeast(currentEpisode.durationMinutes * 60L)
                if (posSec > 0L) {
                    onProgressUpdate(currentEpisode.number, posSec, durSec)
                }
            }
            val room = watchPartyRoom
            if (room != null && room.active && room.hostUid == currentUserId) {
                val nowPlaying = exoPlayer.isPlaying
                val stateChanged = lastSyncedPlaying != nowPlaying || lastSyncedEpisode != currentEpisode.number
                val seekJumped = abs(pos - lastSyncedPosMs) >= 3500L
                val periodicPlaying = nowPlaying && tick % 4 == 0
                if (stateChanged || seekJumped || periodicPlaying) {
                    lastSyncedPlaying = nowPlaying
                    lastSyncedPosMs = pos
                    lastSyncedEpisode = currentEpisode.number
                    onSyncWatchParty(nowPlaying, pos, currentEpisode.number)
                }
            }
        }
    }

    // Watch Party Guest Sync Listener
    LaunchedEffect(
        watchPartyRoom?.active,
        watchPartyRoom?.playing,
        watchPartyRoom?.positionMs,
        watchPartyRoom?.episodeNumber,
        currentUserId
    ) {
        val room = watchPartyRoom ?: return@LaunchedEffect
        if (room.hostUid == currentUserId || currentUserId.isBlank()) return@LaunchedEffect
        if (!room.active) {
            exoPlayer.playWhenReady = false
            return@LaunchedEffect
        }
        if (room.episodeNumber != currentEpisode.number) {
            episodes.firstOrNull { it.number == room.episodeNumber }?.let { targetEp ->
                resumePositionMs = room.positionMs
                currentEpisode = targetEp
            }
        }
        exoPlayer.playWhenReady = room.playing
        val diff = abs(exoPlayer.currentPosition - room.positionMs)
        if (diff > 2800L) {
            exoPlayer.seekTo(room.positionMs)
        }
    }

    // Gesture HUD auto-hide
    LaunchedEffect(gestureHudToken) {
        if (gestureHudToken > 0) {
            delay(950L)
            gestureHudLabel = null
        }
    }

    // Auto-play next episode 5-second countdown
    LaunchedEffect(playbackEnded, nextEpisode?.number, autoNextCancelled, watchPartyRoom?.id) {
        if (playbackEnded && nextEpisode != null && !autoNextCancelled && watchPartyRoom == null) {
            autoNextSecondsLeft = 5
            for (sec in 5 downTo 1) {
                autoNextSecondsLeft = sec
                delay(1000L)
                if (!playbackEnded || autoNextCancelled) return@LaunchedEffect
            }
            resumePositionMs = 0L
            currentEpisode = nextEpisode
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && supportsPip && activity != null) {
            runCatching {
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
                    // Online Quality Selector (480p / 720p / 1080p)
                    if (!isPlayingOffline && !cannotStreamBecauseOffline) {
                        Box {
                            Surface(
                                color = ObsidianCard,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .clickable { showQualityMenu = true }
                                    .testTag("player_quality_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                                ) {
                                    Icon(Icons.Filled.Hd, contentDescription = "Qualité", tint = CinemaGold, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = selectedQuality.resolutionTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showQualityMenu,
                                onDismissRequest = { showQualityMenu = false },
                                containerColor = ObsidianCard
                            ) {
                                episodeVariants.forEach { variant ->
                                    val qEnum = variant.qualityEnum()
                                    val isCurrent = qEnum == selectedQuality
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${qEnum.resolutionTag} (~${variant.estimatedSizeMb} Mo)",
                                                color = if (isCurrent) CinemaGold else TextPrimary,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                            selectedQuality = qEnum
                                            showQualityMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Subtitles & Audio Tracks button
                    IconButton(
                        onClick = { showTrackDialog = true },
                        modifier = Modifier
                            .size(38.dp)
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
                            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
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
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && supportsPip && activity != null && !cannotStreamBecauseOffline) {
                        IconButton(
                            onClick = {
                                runCatching {
                                    activity.enterPictureInPictureMode(PictureInPictureParams.Builder().build())
                                }
                            },
                            modifier = Modifier
                                .size(38.dp)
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
                            .size(38.dp)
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
                        modifier = Modifier.size(38.dp)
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

        // Watch Party Banner Bar when connected to a Watch Party room
        if (watchPartyRoom != null && !isInPipMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianCard)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.Groups,
                        contentDescription = null,
                        tint = if (watchPartyRoom.active) CinemaGold else CrimsonPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (!watchPartyRoom.active) {
                            "Salon ${watchPartyRoom.roomCode} terminé par l'hôte"
                        } else {
                            "Watch Party ${watchPartyRoom.roomCode} • ${watchPartyRoom.memberUids.size} spectateur(s)" +
                                if (watchPartyRoom.hostUid == currentUserId) " (Hôte)" else " (Synchro)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (watchPartyRoom.active) CinemaGold else CrimsonPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (showWatchPartyChat) CrimsonPrimary else ObsidianElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable { showWatchPartyChat = !showWatchPartyChat }
                            .testTag("watch_party_chat_toggle")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Chat", tint = TextPrimary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Chat (${watchPartyMessages.size})", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                    TextButton(
                        onClick = {
                            onLeaveWatchParty()
                            onBack()
                        }
                    ) {
                        Text("Quitter", color = CrimsonPrimary, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Media3 PlayerView + Gesture Layer + Buffering / Error Overlays + Skip Intro + Auto-Next + Subtitles
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black)
                .onSizeChanged { size ->
                    playerBoxWidthPx = size.width.toFloat().coerceAtLeast(1f)
                    playerBoxHeightPx = size.height.toFloat().coerceAtLeast(1f)
                }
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
                        text = "Vous êtes actuellement hors connexion. Téléchargez ce titre ou lancez une vidéo enregistrée dans l'onglet Téléchargements.",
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
                            useController = !isControlsLocked && !isInPipMode && playerErrorMessage == null
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { view ->
                        view.useController = !isControlsLocked && !isInPipMode && playerErrorMessage == null
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("exo_player_view")
                )

                // Buffering Spinner
                if (isBuffering && playerErrorMessage == null && !isInPipMode) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = CinemaGold,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Chargement du flux (${selectedQuality.resolutionTag})...",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }

                // Network / Unavailable Stream Error Overlay
                if (playerErrorMessage != null && !isInPipMode) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .padding(24.dp)
                            .border(1.dp, CrimsonPrimary.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = CrimsonPrimary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Erreur de lecture",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = playerErrorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(resumePositionMs)
                                        retryToken++
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Réessayer")
                                }
                                if (!isPlayingOffline) {
                                    OutlinedButton(onClick = { showQualityMenu = true }) {
                                        Text("Qualité", color = CinemaGold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Synchronized Subtitle Overlay
                if (liveSubtitleText != null && !isInPipMode && playerErrorMessage == null) {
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
                if (!isInPipMode && !isControlsLocked && playerErrorMessage == null) {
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
                            val activeLabel = if (isPlayingOffline) {
                                "Hors-ligne (${localDownload.qualityLabel})"
                            } else {
                                "Streaming ${selectedQuality.resolutionTag}"
                            }
                            Text(
                                text = "$activeLabel • ${audioPreference.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPlayingOffline) EmeraldOffline else TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Gesture Detection Overlay (Double-tap -10s / +10s + Vertical Drag Brightness Left / Volume Right)
                if (!isInPipMode && !isControlsLocked && playerErrorMessage == null) {
                    var dragStartX by remember { mutableFloatStateOf(0f) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 84.dp)
                            .pointerInput(exoPlayer, playerBoxWidthPx) {
                                detectTapGestures(
                                    onDoubleTap = { offset ->
                                        if (offset.x < playerBoxWidthPx / 2f) {
                                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                            exoPlayer.seekTo(target)
                                            gestureHudLabel = "⏪ -10s"
                                        } else {
                                            val dur = exoPlayer.duration
                                            val target = exoPlayer.currentPosition + 10_000L
                                            exoPlayer.seekTo(if (dur > 0L) target.coerceAtMost(dur) else target)
                                            gestureHudLabel = "⏩ +10s"
                                        }
                                        gestureHudToken++
                                    }
                                )
                            }
                            .pointerInput(playerBoxWidthPx, playerBoxHeightPx) {
                                detectVerticalDragGestures(
                                    onDragStart = { startOffset ->
                                        dragStartX = startOffset.x
                                        accumulatedVolumeDelta = 0f
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        val normalizedDelta = -dragAmount / (playerBoxHeightPx * 0.7f)
                                        if (dragStartX < playerBoxWidthPx / 2f) {
                                            currentBrightness = (currentBrightness + normalizedDelta).coerceIn(0.05f, 1.0f)
                                            activity?.window?.let { win ->
                                                val lp = win.attributes
                                                lp.screenBrightness = currentBrightness
                                                win.attributes = lp
                                            }
                                            gestureHudLabel = "Luminosité : ${(currentBrightness * 100).roundToInt()}%"
                                            gestureHudToken++
                                        } else if (audioManager != null) {
                                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                            accumulatedVolumeDelta += normalizedDelta * maxVol
                                            val steps = accumulatedVolumeDelta.toInt()
                                            if (steps != 0) {
                                                accumulatedVolumeDelta -= steps
                                                val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                                val nextVol = (curVol + steps).coerceIn(0, maxVol)
                                                runCatching {
                                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                                }
                                                val pct = ((nextVol * 100f) / maxVol).roundToInt()
                                                gestureHudLabel = "Volume : $pct%"
                                                gestureHudToken++
                                            } else if (gestureHudLabel == null) {
                                                val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                                val pct = ((curVol * 100f) / maxVol).roundToInt()
                                                gestureHudLabel = "Volume : $pct%"
                                                gestureHudToken++
                                            }
                                        }
                                    }
                                )
                            }
                    )
                }

                // Gesture HUD Indicator Pill (Seek +/-10s, Brightness, Volume)
                if (gestureHudLabel != null && !isInPipMode) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .border(1.dp, CinemaGold.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            val labelText = gestureHudLabel.orEmpty()
                            if (labelText.startsWith("Luminosité")) {
                                Icon(Icons.Filled.BrightnessHigh, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                            } else if (labelText.startsWith("Volume")) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // "Passer l'intro" Button when position is inside intro timestamps
                val posSec = currentPosMs / 1000L
                val showSkipIntro = currentEpisode.introEndSec > currentEpisode.introStartSec &&
                    posSec in currentEpisode.introStartSec.toLong()..currentEpisode.introEndSec.toLong() &&
                    !isInPipMode &&
                    !isControlsLocked &&
                    playerErrorMessage == null
                if (showSkipIntro) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 76.dp)
                            .border(1.dp, CinemaGold, RoundedCornerShape(12.dp))
                            .clickable {
                                exoPlayer.seekTo(currentEpisode.introEndSec * 1000L)
                            }
                            .testTag("player_skip_intro_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = "Passer l'intro",
                                style = MaterialTheme.typography.labelLarge,
                                color = CinemaGold,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Filled.SkipNext, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Auto-play Next Episode 5s Countdown Banner
                if (playbackEnded && nextEpisode != null && !isInPipMode && watchPartyRoom == null) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp)
                            .border(1.dp, CinemaGold.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (!autoNextCancelled) {
                                    "Épisode suivant dans ${autoNextSecondsLeft}s • ${nextEpisode.title}"
                                } else {
                                    "Suivant : ${nextEpisode.title}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = CinemaGold,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!autoNextCancelled) {
                                    OutlinedButton(
                                        onClick = { autoNextCancelled = true },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Annuler", color = TextSecondary)
                                    }
                                }
                                Button(
                                    onClick = {
                                        resumePositionMs = 0L
                                        currentEpisode = nextEpisode
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("player_next_episode_now")
                                ) {
                                    Icon(Icons.Filled.SkipNext, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Lire maintenant", fontWeight = FontWeight.Bold)
                                }
                            }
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
                        modifier = Modifier.clickable {
                            resumePositionMs = 0L
                            currentEpisode = nextEpisode
                        }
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
                    items(episodes, key = { "player_s${it.seasonNumber}_e${it.number}" }) { ep ->
                        val active = ep.number == currentEpisode.number
                        val epDownloaded = downloads.any {
                            it.mediaId == media.id &&
                                it.episodeNumber == ep.number &&
                                it.status == DownloadStatus.COMPLETED.name
                        }
                        Surface(
                            color = if (active) CrimsonPrimary else ObsidianCard,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable {
                                resumePositionMs = 0L
                                currentEpisode = ep
                            }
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
                                    text = "S${ep.seasonNumber}•E${ep.number} • ${ep.durationMinutes}m",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Collapsible Watch Party Live Chat Drawer
        if (watchPartyRoom != null && showWatchPartyChat && !isInPipMode) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 70.dp, max = 145.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (watchPartyMessages.isEmpty()) {
                            item {
                                Text(
                                    text = "Partagez le code ${watchPartyRoom.roomCode} à vos amis et discutez en direct !",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        } else {
                            items(watchPartyMessages, key = { it.id }) { msg ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "${msg.senderName} :",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CinemaGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = chatInputText,
                            onValueChange = { chatInputText = it.take(300) },
                            placeholder = { Text("Écrire un message Watch Party...", style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("watch_party_chat_input")
                        )
                        IconButton(
                            onClick = {
                                if (chatInputText.isNotBlank()) {
                                    onSendWatchPartyMessage(chatInputText)
                                    chatInputText = ""
                                }
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CrimsonPrimary)
                                .testTag("watch_party_chat_send")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Envoyer", tint = TextPrimary)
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
