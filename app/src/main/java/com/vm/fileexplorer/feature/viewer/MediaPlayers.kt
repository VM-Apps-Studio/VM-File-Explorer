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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@Composable
fun AudioPlayerView(
    file: File,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    var isPlaying by remember(file.absolutePath) { mutableStateOf(false) }
    var isLooping by remember(file.absolutePath) { mutableStateOf(false) }
    var playbackSpeed by remember(file.absolutePath) { mutableFloatStateOf(1f) }
    var durationMs by remember(file.absolutePath) { mutableIntStateOf(0) }
    var positionMs by remember(file.absolutePath) { mutableIntStateOf(0) }
    var player by remember(file.absolutePath) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(file.absolutePath) {
        val mp = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            setOnPreparedListener {
                durationMs = it.duration.coerceAtLeast(0)
                it.start()
                isPlaying = true
            }
            setOnCompletionListener {
                if (!it.isLooping) {
                    isPlaying = false
                    positionMs = 0
                }
            }
            prepareAsync()
        }
        player = mp
        onDispose {
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
            player = null
        }
    }

    LaunchedEffect(player, isPlaying) {
        while (isPlaying && player != null) {
            runCatching { positionMs = player?.currentPosition ?: 0 }
            delay(300L)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(VmDimens.space5),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = VmShapes.large,
            colors = CardDefaults.cardColors(containerColor = colors.surface)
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
                        .size(VmDimens.space12 * 2)
                        .clip(CircleShape)
                        .background(colors.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AudioFile,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(VmDimens.space8)
                    )
                }

                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    Slider(
                        value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                        onValueChange = { frac ->
                            val target = (frac * durationMs).toInt().coerceIn(0, durationMs)
                            positionMs = target
                            runCatching { player?.seekTo(target) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatMediaTime(positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = formatMediaTime(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
                ) {
                    IconButton(onClick = {
                        isLooping = !isLooping
                        runCatching { player?.isLooping = isLooping }
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Repeat,
                            contentDescription = stringResource(R.string.player_loop),
                            tint = if (isLooping) colors.primary else colors.textSecondary
                        )
                    }
                    IconButton(onClick = {
                        val target = (positionMs - 10_000).coerceAtLeast(0)
                        positionMs = target
                        runCatching { player?.seekTo(target) }
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Replay10,
                            contentDescription = stringResource(R.string.player_rewind)
                        )
                    }
                    FilledIconButton(
                        onClick = {
                            val mp = player ?: return@FilledIconButton
                            if (isPlaying) {
                                runCatching { mp.pause() }
                                isPlaying = false
                            } else {
                                runCatching { mp.start() }
                                isPlaying = true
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
                    IconButton(onClick = {
                        val target = (positionMs + 10_000).coerceAtMost(durationMs)
                        positionMs = target
                        runCatching { player?.seekTo(target) }
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Forward10,
                            contentDescription = stringResource(R.string.player_forward)
                        )
                    }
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
                                    player?.let { mp ->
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
                Slider(
                    value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                    onValueChange = { frac ->
                        val target = (frac * durationMs).toInt().coerceIn(0, durationMs)
                        positionMs = target
                        runCatching { videoViewRef?.seekTo(target) }
                    },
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
