package com.vm.fileexplorer.feature.editor

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Save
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
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.Locale

private enum class AudioEditTab { TRIM, MERGE }

@Composable
fun AudioQuickEditDialog(
    sourcePath: String,
    onDismiss: () -> Unit,
    onSaved: (File) -> Unit,
    onError: (String) -> Unit
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sourceFile = remember(sourcePath) { File(sourcePath) }

    var activeTab by remember { mutableStateOf(AudioEditTab.TRIM) }
    var durationMs by remember(sourcePath) { mutableLongStateOf(0L) }
    var startMs by remember(sourcePath) { mutableFloatStateOf(0f) }
    var endMs by remember(sourcePath) { mutableFloatStateOf(0f) }
    var secondClipUri by remember { mutableStateOf<Uri?>(null) }
    var secondClipName by remember { mutableStateOf<String?>(null) }
    var processing by remember { mutableStateOf(false) }

    val clipPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            secondClipUri = uri
            secondClipName = queryDisplayName(context, uri) ?: uri.lastPathSegment ?: "audio"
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
                        text = stringResource(R.string.audio_edit_title),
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
                        Triple(AudioEditTab.TRIM, R.string.media_edit_tab_trim, Icons.Outlined.ContentCut),
                        Triple(AudioEditTab.MERGE, R.string.media_edit_tab_merge, Icons.Outlined.MergeType)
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
                    AudioEditTab.TRIM -> {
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
                    AudioEditTab.MERGE -> {
                        ClipRow(index = 1, name = sourceFile.name)
                        if (secondClipName != null) {
                            ClipRow(index = 2, name = secondClipName.orEmpty())
                        }
                        TextButton(
                            enabled = !processing,
                            onClick = { clipPicker.launch("audio/*") }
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
                            text = stringResource(R.string.media_edit_same_format_hint),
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
                            (activeTab == AudioEditTab.TRIM && durationMs > 500L && endMs - startMs >= 500f) ||
                                (activeTab == AudioEditTab.MERGE && secondClipUri != null)
                            ),
                        shape = RoundedCornerShape(10.dp),
                        onClick = {
                            processing = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    if (activeTab == AudioEditTab.TRIM) {
                                        trimAudioFile(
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
                                            mergeAudioFiles(context, sourcePath, uri)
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
private fun ClipRow(index: Int, name: String) {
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
            Icon(Icons.Outlined.AudioFile, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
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

internal sealed interface MediaEditResult {
    data class Success(val file: File) : MediaEditResult
    data class Error(val message: String) : MediaEditResult
}

internal fun readMediaDurationMs(path: String): Long = runCatching {
    val mmr = MediaMetadataRetriever()
    try {
        mmr.setDataSource(path)
        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } finally {
        runCatching { mmr.release() }
    }
}.getOrDefault(0L)

internal fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

internal fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()

internal fun copyUriToTempFile(context: Context, uri: Uri, prefix: String): File? = runCatching {
    val ext = queryDisplayName(context, uri)?.substringAfterLast('.', "tmp") ?: "tmp"
    val out = File(context.cacheDir, "${prefix}_${System.currentTimeMillis()}.$ext")
    context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(out).use { output -> input.copyTo(output) }
    } ?: return@runCatching null
    out
}.getOrNull()

internal fun uniqueOutputFile(parent: File, baseName: String, suffix: String, ext: String): File {
    var f = File(parent, "${baseName}_${suffix}.$ext")
    var idx = 2
    while (f.exists()) {
        f = File(parent, "${baseName}_${suffix}_${idx++}.$ext")
    }
    return f
}

private fun findAudioTrack(extractor: MediaExtractor): Pair<Int, MediaFormat>? {
    for (i in 0 until extractor.trackCount) {
        val fmt = extractor.getTrackFormat(i)
        val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
        if (mime.startsWith("audio/")) return i to fmt
    }
    return null
}

private fun trimAudioFile(context: Context, sourcePath: String, startUs: Long, endUs: Long): MediaEditResult {
    val srcFile = File(sourcePath)
    val parent = srcFile.parentFile ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_generic))
    val extractor = MediaExtractor()
    return try {
        extractor.setDataSource(sourcePath)
        val (trackIdx, format) = findAudioTrack(extractor)
            ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_unsupported))
        val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
        extractor.selectTrack(trackIdx)
        extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        val buffer = ByteBuffer.allocate(512 * 1024)
        val info = MediaCodec.BufferInfo()

        if (mime == "audio/mpeg") {
            val outFile = uniqueOutputFile(parent, srcFile.nameWithoutExtension, "trimmed", "mp3")
            FileOutputStream(outFile).use { fos ->
                while (true) {
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    val sampleTime = extractor.sampleTime
                    if (sampleTime > endUs) break
                    if (sampleTime >= startUs) {
                        val bytes = ByteArray(sampleSize)
                        buffer.position(0)
                        buffer.get(bytes, 0, sampleSize)
                        fos.write(bytes)
                    }
                    extractor.advance()
                }
            }
            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("audio/mpeg"), null)
            MediaEditResult.Success(outFile)
        } else if (mime.contains("mp4a") || mime.contains("aac")) {
            val outFile = uniqueOutputFile(parent, srcFile.nameWithoutExtension, "trimmed", "m4a")
            val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(format)
            muxer.start()
            try {
                while (true) {
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    val sampleTime = extractor.sampleTime
                    if (sampleTime > endUs) break
                    if (sampleTime >= startUs) {
                        info.offset = 0
                        info.size = sampleSize
                        info.presentationTimeUs = (sampleTime - startUs).coerceAtLeast(0L)
                        info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0)
                            MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                        muxer.writeSampleData(muxTrack, buffer, info)
                    }
                    extractor.advance()
                }
            } finally {
                runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }
            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("audio/mp4"), null)
            MediaEditResult.Success(outFile)
        } else {
            MediaEditResult.Error(context.getString(R.string.media_edit_error_unsupported))
        }
    } catch (_: Exception) {
        MediaEditResult.Error(context.getString(R.string.media_edit_error_generic))
    } finally {
        runCatching { extractor.release() }
    }
}

private fun mergeAudioFiles(context: Context, firstPath: String, secondUri: Uri): MediaEditResult {
    val firstFile = File(firstPath)
    val parent = firstFile.parentFile ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_generic))
    val tempSecond = copyUriToTempFile(context, secondUri, "merge_audio")
        ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_generic))

    val ext1 = MediaExtractor()
    val ext2 = MediaExtractor()
    return try {
        ext1.setDataSource(firstPath)
        ext2.setDataSource(tempSecond.absolutePath)
        val (t1, f1) = findAudioTrack(ext1) ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_unsupported))
        val (t2, f2) = findAudioTrack(ext2) ?: return MediaEditResult.Error(context.getString(R.string.media_edit_error_unsupported))
        val m1 = f1.getString(MediaFormat.KEY_MIME).orEmpty()
        val m2 = f2.getString(MediaFormat.KEY_MIME).orEmpty()
        if (m1 != m2) {
            return MediaEditResult.Error(context.getString(R.string.media_edit_error_mismatch))
        }

        ext1.selectTrack(t1)
        ext2.selectTrack(t2)
        val buffer = ByteBuffer.allocate(512 * 1024)

        if (m1 == "audio/mpeg") {
            val outFile = uniqueOutputFile(parent, firstFile.nameWithoutExtension, "merged", "mp3")
            FileOutputStream(outFile).use { fos ->
                listOf(ext1, ext2).forEach { ex ->
                    while (true) {
                        val sz = ex.readSampleData(buffer, 0)
                        if (sz < 0) break
                        val bytes = ByteArray(sz)
                        buffer.position(0)
                        buffer.get(bytes, 0, sz)
                        fos.write(bytes)
                        ex.advance()
                    }
                }
            }
            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("audio/mpeg"), null)
            MediaEditResult.Success(outFile)
        } else if (m1.contains("mp4a") || m1.contains("aac")) {
            val outFile = uniqueOutputFile(parent, firstFile.nameWithoutExtension, "merged", "m4a")
            val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(f1)
            val info = MediaCodec.BufferInfo()
            muxer.start()
            try {
                var lastPts = 0L
                while (true) {
                    val sz = ext1.readSampleData(buffer, 0)
                    if (sz < 0) break
                    val pts = ext1.sampleTime.coerceAtLeast(0L)
                    lastPts = maxOf(lastPts, pts)
                    info.set(0, sz, pts, if ((ext1.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                    muxer.writeSampleData(muxTrack, buffer, info)
                    ext1.advance()
                }
                val offset = lastPts + 23_220L // ~1 AAC frame gap
                while (true) {
                    val sz = ext2.readSampleData(buffer, 0)
                    if (sz < 0) break
                    val pts = ext2.sampleTime.coerceAtLeast(0L) + offset
                    info.set(0, sz, pts, if ((ext2.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                    muxer.writeSampleData(muxTrack, buffer, info)
                    ext2.advance()
                }
            } finally {
                runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }
            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("audio/mp4"), null)
            MediaEditResult.Success(outFile)
        } else {
            MediaEditResult.Error(context.getString(R.string.media_edit_error_unsupported))
        }
    } catch (_: Exception) {
        MediaEditResult.Error(context.getString(R.string.media_edit_error_generic))
    } finally {
        runCatching { ext1.release() }
        runCatching { ext2.release() }
        runCatching { tempSecond.delete() }
    }
}
