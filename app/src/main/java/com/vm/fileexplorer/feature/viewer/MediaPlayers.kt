package com.vm.fileexplorer.feature.viewer

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.VmSlimSlider
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import com.vm.fileexplorer.core.ui.components.SmartAutoScrollTitle

@Composable
fun AudioPlayerView(
    file: File,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val svcState by AudioPlaybackService.state.collectAsState()

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(file.absolutePath) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val active = AudioPlaybackService.state.value
        if (!active.isActive || active.currentPath != file.absolutePath) {
            AudioPlaybackService.play(context, file.absolutePath)
        }
    }

    val isCurrentTrack = svcState.isActive && svcState.currentPath == file.absolutePath
    val displayTitle = if (svcState.isActive && svcState.title.isNotBlank()) svcState.title else file.nameWithoutExtension.ifBlank { file.name }
    val posMs = if (svcState.isActive) svcState.positionMs else 0
    val durMs = if (svcState.isActive) svcState.durationMs else 0
    val isPlaying = svcState.isActive && svcState.isPlaying
    val playbackSpeed = svcState.playbackSpeed
    val repeatMode = svcState.repeatMode
    val ignoreOthers = svcState.ignoreOtherAppsFocus

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(VmDimens.space5),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = colors.surface,
            shape = VmShapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(VmDimens.space5),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(VmDimens.space4)
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AudioFile,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SmartAutoScrollTitle(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (svcState.queue.size > 1 && svcState.currentIndex >= 0) {
                        Text(
                            text = "${svcState.currentIndex + 1} / ${svcState.queue.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    val fraction = if (durMs > 0) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f
                    VmSlimSlider(
                        value = fraction,
                        onValueChange = { f ->
                            if (durMs > 0) {
                                AudioPlaybackService.seekTo(context, (f * durMs).toInt())
                            }
                        },
                        valueRange = 0f..1f,
                        enabled = durMs > 0,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatMediaTime(posMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = formatMediaTime(durMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                // Balanced 5-button row: [Repeat] [Prev] [Play/Pause] [Next] [Speed]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                ) {
                    IconButton(onClick = {
                        AudioPlaybackService.sendAction(context, AudioPlaybackService.ACTION_CYCLE_REPEAT)
                    }) {
                        val iconVec = when (repeatMode) {
                            AudioRepeatMode.REPEAT_ONE -> Icons.Outlined.RepeatOne
                            else -> Icons.Outlined.Repeat
                        }
                        val descRes = when (repeatMode) {
                            AudioRepeatMode.AUTO_NEXT -> R.string.player_repeat_auto
                            AudioRepeatMode.REPEAT_ALL -> R.string.player_repeat_all
                            AudioRepeatMode.REPEAT_ONE -> R.string.player_repeat_one
                        }
                        Icon(
                            imageVector = iconVec,
                            contentDescription = stringResource(descRes),
                            tint = if (repeatMode != AudioRepeatMode.AUTO_NEXT) colors.primary else colors.textSecondary
                        )
                    }
                    IconButton(
                        onClick = { AudioPlaybackService.sendAction(context, AudioPlaybackService.ACTION_PREV) },
                        enabled = svcState.queue.size > 1 || posMs > 4_000
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SkipPrevious,
                            contentDescription = stringResource(R.string.player_prev)
                        )
                    }
                    FilledIconButton(
                        onClick = {
                            if (svcState.isActive && isCurrentTrack) {
                                AudioPlaybackService.sendAction(context, AudioPlaybackService.ACTION_TOGGLE_PLAY)
                            } else if (svcState.isActive) {
                                AudioPlaybackService.sendAction(context, AudioPlaybackService.ACTION_TOGGLE_PLAY)
                            } else {
                                AudioPlaybackService.play(context, file.absolutePath)
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        modifier = Modifier.size(VmDimens.space12)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play)
                        )
                    }
                    IconButton(
                        onClick = { AudioPlaybackService.sendAction(context, AudioPlaybackService.ACTION_NEXT) },
                        enabled = svcState.queue.size > 1
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SkipNext,
                            contentDescription = stringResource(R.string.player_next)
                        )
                    }
                    Surface(
                        color = if (playbackSpeed != 1f) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                AudioPlaybackService.sendAction(context, AudioPlaybackService.ACTION_CYCLE_SPEED)
                            }
                    ) {
                        Text(
                            text = if (playbackSpeed == playbackSpeed.toInt().toFloat()) "${playbackSpeed.toInt()}x" else "${playbackSpeed}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (playbackSpeed != 1f) colors.primary else colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }

                // Compact secondary row: [-10s] [Focus Lock toggle] [+10s]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                ) {
                    IconButton(onClick = { AudioPlaybackService.skipBy(context, -10_000) }) {
                        Icon(
                            imageVector = Icons.Outlined.Replay10,
                            contentDescription = stringResource(R.string.player_rewind),
                            tint = colors.textSecondary
                        )
                    }
                    Surface(
                        color = if (ignoreOthers) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                AudioPlaybackService.sendAction(context, AudioPlaybackService.ACTION_TOGGLE_FOCUS_LOCK)
                            }
                    ) {
                        Text(
                            text = stringResource(
                                if (ignoreOthers) R.string.player_focus_lock_on else R.string.player_focus_lock_off
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ignoreOthers) colors.primary else colors.textSecondary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = { AudioPlaybackService.skipBy(context, 10_000) }) {
                        Icon(
                            imageVector = Icons.Outlined.Forward10,
                            contentDescription = stringResource(R.string.player_forward),
                            tint = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPlayerView(
    file: File,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    var videoViewRef by remember(file.absolutePath) { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(file.absolutePath) { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember(file.absolutePath) { mutableStateOf(false) }
    var isMuted by remember(file.absolutePath) { mutableStateOf(false) }
    var playbackSpeed by remember(file.absolutePath) { mutableFloatStateOf(1f) }
    var durationMs by remember(file.absolutePath) { mutableIntStateOf(0) }
    var positionMs by remember(file.absolutePath) { mutableIntStateOf(0) }

    LaunchedEffect(videoViewRef, isPlaying) {
        while (isPlaying && videoViewRef != null) {
            runCatching { positionMs = videoViewRef?.currentPosition ?: 0 }
            delay(300L)
        }
    }

    DisposableEffect(file.absolutePath) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            videoViewRef = null
            mediaPlayerRef = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.fromFile(file))
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            durationMs = mp.duration.coerceAtLeast(0)
                            start()
                            isPlaying = true
                        }
                        setOnCompletionListener {
                            isPlaying = false
                            positionMs = 0
                        }
                        videoViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        Surface(
            color = colors.surface,
            tonalElevation = VmDimens.space1
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VmDimens.space4, vertical = VmDimens.space3)
            ) {
                VmSlimSlider(
                    value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                    onValueChange = { frac ->
                        val target = (frac * durationMs).toInt().coerceIn(0, durationMs)
                        positionMs = target
                        runCatching { videoViewRef?.seekTo(target) }
                    },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${formatMediaTime(positionMs)} / ${formatMediaTime(durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VmDimens.space1)
                    ) {
                        Surface(
                            color = if (playbackSpeed != 1f) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    val next = when (playbackSpeed) {
                                        1f -> 1.25f
                                        1.25f -> 1.5f
                                        1.5f -> 2f
                                        else -> 1f
                                    }
                                    playbackSpeed = next
                                    runCatching {
                                        mediaPlayerRef?.let { mp ->
                                            mp.playbackParams = mp.playbackParams.setSpeed(next)
                                        }
                                    }
                                }
                        ) {
                            Text(
                                text = if (playbackSpeed == playbackSpeed.toInt().toFloat()) "${playbackSpeed.toInt()}x" else "${playbackSpeed}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (playbackSpeed != 1f) colors.primary else colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                        IconButton(onClick = {
                            val target = (positionMs - 10_000).coerceAtLeast(0)
                            positionMs = target
                            runCatching { videoViewRef?.seekTo(target) }
                        }) {
                            Icon(Icons.Outlined.Replay10, contentDescription = stringResource(R.string.player_rewind))
                        }
                        FilledIconButton(
                            onClick = {
                                val vv = videoViewRef ?: return@FilledIconButton
                                if (isPlaying) {
                                    vv.pause()
                                    isPlaying = false
                                } else {
                                    vv.start()
                                    isPlaying = true
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play)
                            )
                        }
                        IconButton(onClick = {
                            val target = (positionMs + 10_000).coerceAtMost(durationMs)
                            positionMs = target
                            runCatching { videoViewRef?.seekTo(target) }
                        }) {
                            Icon(Icons.Outlined.Forward10, contentDescription = stringResource(R.string.player_forward))
                        }
                        IconButton(onClick = {
                            isMuted = !isMuted
                            val vol = if (isMuted) 0f else 1f
                            runCatching { mediaPlayerRef?.setVolume(vol, vol) }
                        }) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = stringResource(R.string.player_mute)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatMediaTime(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val hrs = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
