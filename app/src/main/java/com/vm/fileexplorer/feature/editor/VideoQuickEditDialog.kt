package com.vm.fileexplorer.feature.editor

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.VmSlimSlider
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

private enum class VideoEditTab { TRIM, MERGE }

@Composable
fun VideoQuickEditDialog(
    sourcePath: String,
    onDismiss: () -> Unit,
    onSaved: (File) -> Unit,
    onError: (String) -> Unit
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sourceFile = remember(sourcePath) { File(sourcePath) }

    var activeTab by remember { mutableStateOf(VideoEditTab.TRIM) }
    var durationMs by remember(sourcePath) { mutableLongStateOf(0L) }
    var startMs by remember(sourcePath) { mutableFloatStateOf(0f) }
    var endMs by remember(sourcePath) { mutableFloatStateOf(0f) }
    var secondClipUri by remember { mutableStateOf<Uri?>(null) }
    var secondClipName by remember { mutableStateOf<String?>(null) }
    var processing by remember { mutableStateOf(false) }

    val clipPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            secondClipUri = uri
            secondClipName = queryDisplayName(context, uri) ?: uri.lastPathSegment ?: "video"
        }
    }

    LaunchedEffect(sourcePath) {
        val dur = withContext(Dispatchers.IO) { readMediaDurationMs(sourcePath) }
        durationMs = dur
        startMs = 0f
        endMs = dur.toFloat()
    }

    Dialog(onDismissRequest = { if (!processing) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = VmGlass.surfaceColor(colors),
            border = VmGlass.borderStroke(colors),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(VmDimens.space4),
                verticalArrangement = Arrangement.spacedBy(VmDimens.space3)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.video_edit_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { if (!processing) onDismiss() }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close), tint = colors.textSecondary)
                    }
                }

                // Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                ) {
                    listOf(
                        Triple(VideoEditTab.TRIM, R.string.media_edit_tab_trim, Icons.Outlined.ContentCut),
                        Triple(VideoEditTab.MERGE, R.string.media_edit_tab_merge, Icons.Outlined.MergeType)
                    ).forEach { (tab, labelRes, icon) ->
                        val selected = activeTab == tab
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) colors.primary.copy(alpha = 0.14f) else colors.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { activeTab = tab }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (selected) colors.primary else colors.textSecondary)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.primary else colors.textSecondary
                                )
                            }
                        }
                    }
                }

                when (activeTab) {
                    VideoEditTab.TRIM -> {
                        if (durationMs <= 0L) {
                            Text(
                                text = stringResource(R.string.media_edit_loading_duration),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        } else {
                            val selectedDur = (endMs - startMs).toLong().coerceAtLeast(0L)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(stringResource(R.string.media_edit_start), style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                    Text(formatDurationMs(startMs.toLong()), style = MaterialTheme.typography.labelMedium, color = colors.primary)
                                }
                                VmSlimSlider(
                                    value = startMs,
                                    onValueChange = { startMs = it.coerceAtMost((endMs - 500f).coerceAtLeast(0f)) },
                                    valueRange = 0f..durationMs.toFloat()
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(stringResource(R.string.media_edit_end), style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                    Text(formatDurationMs(endMs.toLong()), style = MaterialTheme.typography.labelMedium, color = colors.primary)
                                }
                                VmSlimSlider(
                                    value = endMs,
                                    onValueChange = { endMs = it.coerceAtLeast((startMs + 500f).coerceAtMost(durationMs.toFloat())) },
                                    valueRange = 0f..durationMs.toFloat()
                                )
                                Text(
                                    text = stringResource(R.string.media_edit_selected_duration, formatDurationMs(selectedDur)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                    VideoEditTab.MERGE -> {
                        VideoClipRow(index = 1, name = sourceFile.name)
                        if (secondClipName != null) {
                            VideoClipRow(index = 2, name = secondClipName.orEmpty())
                        }
                        TextButton(
                            enabled = !processing,
                            onClick = { clipPicker.launch("video/*") }
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(
                                    if (secondClipName == null) R.string.media_edit_add_clip
                                    else R.string.media_edit_change_clip
                                )
                            )
                        }
                        Text(
                            text = stringResource(R.string.video_edit_merge_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                // Footer buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(enabled = !processing, onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = !processing && (
                            (activeTab == VideoEditTab.TRIM && durationMs > 500L && endMs - startMs >= 500f) ||
                                (activeTab == VideoEditTab.MERGE && secondClipUri != null)
                            ),
                        shape = RoundedCornerShape(10.dp),
                        onClick = {
                            processing = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    if (activeTab == VideoEditTab.TRIM) {
                                        trimVideoFile(
                                            context = context,
                                            sourcePath = sourcePath,
                                            startUs = (startMs * 1000f).toLong(),
                                            endUs = (endMs * 1000f).toLong()
                                        )
                                    } else {
                                        val uri = secondClipUri
                                        if (uri == null) {
                                            MediaEditResult.Error(context.getString(R.string.media_edit_error_generic))
                                        } else {
                                            mergeVideoFiles(context, sourcePath, uri)
                                        }
                                    }
                                }
                                processing = false
                                when (result) {
                                    is MediaEditResult.Success -> onSaved(result.file)
                                    is MediaEditResult.Error -> onError(result.message)
                                }
                            }
                        }
                    ) {
                        if (processing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.onPrimary)
                        } else {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.photo_edit_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoClipRow(index: Int, name: String) {
    val colors = LocalVmColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.VideoFile, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$index. $name",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun readRotationHint(path: String): Int = runCatching {
    val mmr = MediaMetadataRetriever()
    try {
        mmr.setDataSource(path)
        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
    } finally {
        runCatching { mmr.release() }
    }
}.getOrDefault(0)

private fun findTrackIndexByPrefix(extractor: MediaExtractor, prefix: String): Pair<Int, MediaFormat>? {
    for (i in 0 until extractor.trackCount) {
        val fmt = extractor.getTrackFormat(i)
        if (fmt.getString(MediaFormat.KEY_MIME).orEmpty().startsWith(prefix)) return i to fmt
    }
    return null
}

private fun trimVideoFile(context: Context, sourcePath: String, startUs: Long, endUs: Long): MediaEditResult {
    val srcFile = File(sourcePath)
    val parent = srcFile.parentFile ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_generic))
    val outFile = uniqueOutputFile(parent, srcFile.nameWithoutExtension, "trimmed", "mp4")

    val extractor = MediaExtractor()
    var muxer: MediaMuxer? = null
    return try {
        extractor.setDataSource(sourcePath)
        val videoPair = findTrackIndexByPrefix(extractor, "video/")
            ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_unsupported))
        val audioPair = findTrackIndexByPrefix(extractor, "audio/")

        muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val rotation = readRotationHint(sourcePath)
        if (rotation != 0) muxer.setOrientationHint(rotation)

        val videoOutTrack = muxer.addTrack(videoPair.second)
        val audioOutTrack = audioPair?.let { muxer.addTrack(it.second) }

        val buffer = ByteBuffer.allocate(2 * 1024 * 1024)
        val info = MediaCodec.BufferInfo()
        muxer.start()

        // Write video track (aligned to previous keyframe for smooth playback)
        extractor.selectTrack(videoPair.first)
        extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        val firstVideoPts = extractor.sampleTime.coerceAtLeast(0L)
        while (true) {
            val sz = extractor.readSampleData(buffer, 0)
            if (sz < 0) break
            val pts = extractor.sampleTime
            if (pts > endUs) break
            info.set(
                0,
                sz,
                (pts - firstVideoPts).coerceAtLeast(0L),
                if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
            )
            muxer.writeSampleData(videoOutTrack, buffer, info)
            extractor.advance()
        }
        extractor.unselectTrack(videoPair.first)

        // Write audio track aligned to same base PTS
        if (audioPair != null && audioOutTrack != null) {
            extractor.selectTrack(audioPair.first)
            extractor.seekTo(firstVideoPts, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            while (true) {
                val sz = extractor.readSampleData(buffer, 0)
                if (sz < 0) break
                val pts = extractor.sampleTime
                if (pts > endUs) break
                if (pts >= firstVideoPts) {
                    info.set(0, sz, (pts - firstVideoPts).coerceAtLeast(0L), 0)
                    muxer.writeSampleData(audioOutTrack, buffer, info)
                }
                extractor.advance()
            }
        }

        MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("video/mp4"), null)
        MediaEditResult.Success(outFile)
    } catch (_: Exception) {
        runCatching { outFile.delete() }
        MediaEditResult.Error(context.getString(R.string.media_edit_error_generic))
    } finally {
        runCatching { muxer?.stop() }
        runCatching { muxer?.release() }
        runCatching { extractor.release() }
    }
}

private fun mergeVideoFiles(context: Context, firstPath: String, secondUri: Uri): MediaEditResult {
    val firstFile = File(firstPath)
    val parent = firstFile.parentFile ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_generic))
    val tempSecond = copyUriToTempFile(context, secondUri, "merge_video")
        ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_generic))
    val outFile = uniqueOutputFile(parent, firstFile.nameWithoutExtension, "merged", "mp4")

    val ext1 = MediaExtractor()
    val ext2 = MediaExtractor()
    var muxer: MediaMuxer? = null
    return try {
        ext1.setDataSource(firstPath)
        ext2.setDataSource(tempSecond.absolutePath)

        val v1 = findTrackIndexByPrefix(ext1, "video/") ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_unsupported))
        val v2 = findTrackIndexByPrefix(ext2, "video/") ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_unsupported))
        val a1 = findTrackIndexByPrefix(ext1, "audio/")
        val a2 = findTrackIndexByPrefix(ext2, "audio/")

        // Verify matching video codec & dimensions so output stays valid
        val mime1 = v1.second.getString(MediaFormat.KEY_MIME).orEmpty()
        val mime2 = v2.second.getString(MediaFormat.KEY_MIME).orEmpty()
        val w1 = v1.second.getInteger(MediaFormat.KEY_WIDTH)
        val h1 = v1.second.getInteger(MediaFormat.KEY_HEIGHT)
        val w2 = v2.second.getInteger(MediaFormat.KEY_WIDTH)
        val h2 = v2.second.getInteger(MediaFormat.KEY_HEIGHT)
        if (mime1 != mime2 || w1 != w2 || h1 != h2) {
            return MediaEditResult.Error(context.getString(R.string.video_edit_error_mismatch))
        }

        muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val rotation = readRotationHint(firstPath)
        if (rotation != 0) muxer.setOrientationHint(rotation)

        val videoOut = muxer.addTrack(v1.second)
        val includeAudio = a1 != null && a2 != null &&
            a1.second.getString(MediaFormat.KEY_MIME) == a2.second.getString(MediaFormat.KEY_MIME)
        val audioOut = if (includeAudio) muxer.addTrack(a1.second) else null

        val buffer = ByteBuffer.allocate(2 * 1024 * 1024)
        val info = MediaCodec.BufferInfo()
        muxer.start()

        // Copy video 1 + video 2 sequentially
        ext1.selectTrack(v1.first)
        var lastVideoPts = 0L
        while (true) {
            val sz = ext1.readSampleData(buffer, 0)
            if (sz < 0) break
            val pts = ext1.sampleTime.coerceAtLeast(0L)
            lastVideoPts = maxOf(lastVideoPts, pts)
            info.set(0, sz, pts, if ((ext1.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
            muxer.writeSampleData(videoOut, buffer, info)
            ext1.advance()
        }
        ext1.unselectTrack(v1.first)

        val videoOffset = lastVideoPts + 33_333L
        ext2.selectTrack(v2.first)
        while (true) {
            val sz = ext2.readSampleData(buffer, 0)
            if (sz < 0) break
            val pts = ext2.sampleTime.coerceAtLeast(0L) + videoOffset
            info.set(0, sz, pts, if ((ext2.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
            muxer.writeSampleData(videoOut, buffer, info)
            ext2.advance()
        }
        ext2.unselectTrack(v2.first)

        // Copy matching audio tracks sequentially
        if (includeAudio && a1 != null && a2 != null && audioOut != null) {
            ext1.selectTrack(a1.first)
            var lastAudioPts = 0L
            while (true) {
                val sz = ext1.readSampleData(buffer, 0)
                if (sz < 0) break
                val pts = ext1.sampleTime.coerceAtLeast(0L)
                lastAudioPts = maxOf(lastAudioPts, pts)
                info.set(0, sz, pts, 0)
                muxer.writeSampleData(audioOut, buffer, info)
                ext1.advance()
            }
            val audioOffset = maxOf(lastAudioPts + 23_220L, videoOffset)
            ext2.selectTrack(a2.first)
            while (true) {
                val sz = ext2.readSampleData(buffer, 0)
                if (sz < 0) break
                val pts = ext2.sampleTime.coerceAtLeast(0L) + audioOffset
                info.set(0, sz, pts, 0)
                muxer.writeSampleData(audioOut, buffer, info)
                ext2.advance()
            }
        }

        MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("video/mp4"), null)
        MediaEditResult.Success(outFile)
    } catch (_: Exception) {
        runCatching { outFile.delete() }
        MediaEditResult.Error(context.getString(R.string.media_edit_error_generic))
    } finally {
        runCatching { muxer?.stop() }
        runCatching { muxer?.release() }
        runCatching { ext1.release() }
        runCatching { ext2.release() }
        runCatching { tempSecond.delete() }
    }
}
