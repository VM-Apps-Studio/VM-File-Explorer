package com.vm.fileexplorer.feature.viewer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.vm.fileexplorer.MainActivity
import com.vm.fileexplorer.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class AudioRepeatMode {
    AUTO_NEXT,
    REPEAT_ALL,
    REPEAT_ONE
}

data class AudioPlaybackState(
    val currentPath: String = "",
    val title: String = "",
    val queue: List<String> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isPrepared: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val playbackSpeed: Float = 1f,
    val repeatMode: AudioRepeatMode = AudioRepeatMode.AUTO_NEXT,
    val ignoreOtherAppsFocus: Boolean = false,
    val isActive: Boolean = false
)

/**
 * Lightweight, zero-dependency foreground audio playback service.
 * Keeps audio playing when minimized or with the screen off, shows notification
 * controls (Prev, Play/Pause, Next, Close), manages context-aware folder or
 * Audio-filter queues, respects phone calls, and optionally ignores focus loss
 * from other media apps via the user's Focus Lock toggle.
 */
class AudioPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var autoResumeCheckJob: Job? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var pendingAutoResumeAfterFocusLoss = false
    private var noisyReceiverRegistered = false
    private var playbackCallbackRegistered = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && _state.value.isPlaying) {
                cancelPendingAutoResume()
                pauseInternal()
            }
        }
    }

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            if (!pendingAutoResumeAfterFocusLoss || _state.value.isPlaying || !_state.value.isActive) return
            if (!isInCallOrRing() && !isOtherAudioActive(configs)) {
                scheduleAutoResumeCheck()
            } else {
                autoResumeCheckJob?.cancel()
                autoResumeCheckJob = null
            }
        }
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        val inCall = isInCallOrRing()
        val ignoreOthers = _state.value.ignoreOtherAppsFocus

        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (inCall || !ignoreOthers) {
                    if (_state.value.isPlaying) {
                        pendingAutoResumeAfterFocusLoss = true
                        pauseInternal()
                        if (focusChange == AudioManager.AUDIOFOCUS_LOSS) {
                            scheduleAutoResumeCheck(delayMs = 2500L)
                        }
                    }
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (inCall || !ignoreOthers) {
                    runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { mediaPlayer?.setVolume(1f, 1f) }
                if (pendingAutoResumeAfterFocusLoss && !isInCallOrRing()) {
                    cancelPendingAutoResume()
                    resumeInternal()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        ensureNotificationChannel()
        if (!noisyReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                becomingNoisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !playbackCallbackRegistered) {
            runCatching {
                audioManager?.registerAudioPlaybackCallback(playbackCallback, mainHandler)
                playbackCallbackRegistered = true
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PATH -> {
                val path = intent.getStringExtra(EXTRA_PATH).orEmpty()
                if (path.isNotBlank()) {
                    val queue = pendingQueue.ifEmpty { listOf(path) }
                    pendingQueue = emptyList()
                    val idx = queue.indexOf(path).takeIf { it >= 0 } ?: 0
                    playTrackAt(queue, idx)
                }
            }
            ACTION_TOGGLE_PLAY -> {
                if (_state.value.isPlaying) {
                    cancelPendingAutoResume()
                    pauseInternal()
                } else {
                    cancelPendingAutoResume()
                    resumeInternal()
                }
            }
            ACTION_PREV -> playPrevious()
            ACTION_NEXT -> playNext(manual = true)
            ACTION_SEEK -> {
                val pos = intent.getIntExtra(EXTRA_POSITION_MS, 0)
                seekInternal(pos)
            }
            ACTION_SKIP_BY -> {
                val delta = intent.getIntExtra(EXTRA_DELTA_MS, 0)
                val target = (_state.value.positionMs + delta).coerceIn(0, _state.value.durationMs.coerceAtLeast(0))
                seekInternal(target)
            }
            ACTION_CYCLE_SPEED -> cycleSpeedInternal()
            ACTION_CYCLE_REPEAT -> cycleRepeatInternal()
            ACTION_TOGGLE_FOCUS_LOCK -> toggleFocusLockInternal()
            ACTION_STOP -> stopServiceCompletely()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        stopServiceCompletely()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        cancelPendingAutoResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && playbackCallbackRegistered) {
            runCatching { audioManager?.unregisterAudioPlaybackCallback(playbackCallback) }
            playbackCallbackRegistered = false
        }
        if (noisyReceiverRegistered) {
            runCatching { unregisterReceiver(becomingNoisyReceiver) }
            noisyReceiverRegistered = false
        }
        stopProgressUpdates()
        releasePlayer()
        abandonAudioFocus()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun playTrackAt(queue: List<String>, index: Int) {
        if (queue.isEmpty() || index !in queue.indices) {
            stopServiceCompletely()
            return
        }
        val path = queue[index]
        val file = File(path)
        if (!file.exists()) {
            // Skip missing track safely
            if (index + 1 < queue.size) playTrackAt(queue, index + 1)
            else stopServiceCompletely()
            return
        }

        cancelPendingAutoResume()
        releasePlayer()
        requestAudioFocus()

        val title = file.nameWithoutExtension.ifBlank { file.name }
        _state.update {
            it.copy(
                currentPath = path,
                title = title,
                queue = queue,
                currentIndex = index,
                isPlaying = false,
                isPrepared = false,
                positionMs = 0,
                durationMs = 0,
                isActive = true
            )
        }

        startForeground(NOTIFICATION_ID, buildNotification())

        val mp = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            setDataSource(path)
            setOnPreparedListener { ready ->
                val speed = _state.value.playbackSpeed
                if (speed != 1f) {
                    runCatching { ready.playbackParams = ready.playbackParams.setSpeed(speed) }
                }
                runCatching { ready.start() }
                _state.update {
                    it.copy(
                        isPrepared = true,
                        isPlaying = true,
                        durationMs = ready.duration.coerceAtLeast(0),
                        positionMs = 0
                    )
                }
                startProgressUpdates()
                updateNotification()
            }
            setOnCompletionListener {
                handleTrackCompleted()
            }
            setOnErrorListener { _, _, _ ->
                handleTrackCompleted()
                true
            }
            prepareAsync()
        }
        mediaPlayer = mp
    }

    private fun handleTrackCompleted() {
        val s = _state.value
        when (s.repeatMode) {
            AudioRepeatMode.REPEAT_ONE -> {
                playTrackAt(s.queue, s.currentIndex)
            }
            AudioRepeatMode.AUTO_NEXT -> {
                if (s.currentIndex + 1 < s.queue.size) {
                    playTrackAt(s.queue, s.currentIndex + 1)
                } else {
                    _state.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
                    stopProgressUpdates()
                    updateNotification()
                }
            }
            AudioRepeatMode.REPEAT_ALL -> {
                if (s.queue.isNotEmpty()) {
                    val nextIdx = (s.currentIndex + 1) % s.queue.size
                    playTrackAt(s.queue, nextIdx)
                }
            }
        }
    }

    private fun playPrevious() {
        val s = _state.value
        if (s.queue.isEmpty()) return
        if (s.positionMs > 4_000) {
            seekInternal(0)
            return
        }
        val prevIdx = if (s.currentIndex > 0) s.currentIndex - 1 else s.queue.lastIndex
        playTrackAt(s.queue, prevIdx)
    }

    private fun playNext(manual: Boolean) {
        val s = _state.value
        if (s.queue.isEmpty()) return
        val nextIdx = if (s.currentIndex + 1 < s.queue.size) {
            s.currentIndex + 1
        } else if (manual || s.repeatMode == AudioRepeatMode.REPEAT_ALL) {
            0
        } else {
            return
        }
        playTrackAt(s.queue, nextIdx)
    }

    private fun pauseInternal() {
        runCatching { mediaPlayer?.pause() }
        _state.update { it.copy(isPlaying = false) }
        stopProgressUpdates()
        updateNotification()
    }

    private fun resumeInternal() {
        val mp = mediaPlayer ?: return
        requestAudioFocus()
        runCatching {
            mp.setVolume(1f, 1f)
            mp.start()
        }
        _state.update { it.copy(isPlaying = true) }
        startProgressUpdates()
        updateNotification()
    }

    private fun seekInternal(positionMs: Int) {
        val mp = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0, _state.value.durationMs.coerceAtLeast(0))
        runCatching { mp.seekTo(clamped) }
        _state.update { it.copy(positionMs = clamped) }
        updateNotification()
    }

    private fun cycleSpeedInternal() {
        val next = when (_state.value.playbackSpeed) {
            1f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 2f
            else -> 1f
        }
        _state.update { it.copy(playbackSpeed = next) }
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) {
                    mp.playbackParams = mp.playbackParams.setSpeed(next)
                }
            }
        }
    }

    private fun cycleRepeatInternal() {
        val next = when (_state.value.repeatMode) {
            AudioRepeatMode.AUTO_NEXT -> AudioRepeatMode.REPEAT_ALL
            AudioRepeatMode.REPEAT_ALL -> AudioRepeatMode.REPEAT_ONE
            AudioRepeatMode.REPEAT_ONE -> AudioRepeatMode.AUTO_NEXT
        }
        _state.update { it.copy(repeatMode = next) }
    }

    private fun toggleFocusLockInternal() {
        val next = !_state.value.ignoreOtherAppsFocus
        _state.update { it.copy(ignoreOtherAppsFocus = next) }
        if (next && _state.value.isPlaying) {
            requestAudioFocus()
        }
    }

    private fun stopServiceCompletely() {
        cancelPendingAutoResume()
        stopProgressUpdates()
        releasePlayer()
        abandonAudioFocus()
        _state.value = AudioPlaybackState(
            repeatMode = _state.value.repeatMode,
            playbackSpeed = _state.value.playbackSpeed,
            ignoreOtherAppsFocus = _state.value.ignoreOtherAppsFocus
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releasePlayer() {
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
    }

    private fun startProgressUpdates() {
        progressJob?.cancel()
        progressJob = serviceScope.launch {
            while (true) {
                val mp = mediaPlayer
                if (mp != null && runCatching { mp.isPlaying }.getOrDefault(false)) {
                    val pos = runCatching { mp.currentPosition }.getOrDefault(_state.value.positionMs)
                    val dur = runCatching { mp.duration }.getOrDefault(_state.value.durationMs).coerceAtLeast(0)
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                delay(400L)
            }
        }
    }

    private fun stopProgressUpdates() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
            focusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(focusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(focusChangeListener)
        }
    }

    private fun isInCallOrRing(): Boolean {
        val am = audioManager ?: return false
        return am.mode == AudioManager.MODE_IN_CALL ||
            am.mode == AudioManager.MODE_RINGTONE ||
            am.mode == AudioManager.MODE_IN_COMMUNICATION
    }

    private fun isOtherAudioActive(configs: List<AudioPlaybackConfiguration>?): Boolean {
        if (configs.isNullOrEmpty()) return false
        return configs.any { cfg ->
            val usage = cfg.audioAttributes?.usage ?: return@any false
            usage == AudioAttributes.USAGE_MEDIA ||
                usage == AudioAttributes.USAGE_GAME ||
                usage == AudioAttributes.USAGE_VOICE_COMMUNICATION ||
                usage == AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING ||
                usage == AudioAttributes.USAGE_ALARM ||
                usage == AudioAttributes.USAGE_ASSISTANT
        }
    }

    private fun scheduleAutoResumeCheck(delayMs: Long = 2000L) {
        autoResumeCheckJob?.cancel()
        autoResumeCheckJob = serviceScope.launch {
            delay(delayMs)
            val s = _state.value
            if (!pendingAutoResumeAfterFocusLoss || !s.isActive || s.isPlaying) return@launch
            if (isInCallOrRing()) return@launch
            val configs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { audioManager?.activePlaybackConfigurations }.getOrNull()
            } else {
                null
            }
            if (!isOtherAudioActive(configs)) {
                cancelPendingAutoResume()
                resumeInternal()
            }
        }
    }

    private fun cancelPendingAutoResume() {
        pendingAutoResumeAfterFocusLoss = false
        autoResumeCheckJob?.cancel()
        autoResumeCheckJob = null
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.audio_notif_channel),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.audio_notif_channel)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, AudioPlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNotification(): Notification {
        val s = _state.value
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseDrawable = if (s.isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
        val playPauseDesc = getString(if (s.isPlaying) R.string.player_pause else R.string.player_play)
        val titleText = s.title.ifBlank { getString(R.string.app_name) }

        val customView = RemoteViews(packageName, R.layout.notification_audio_controls).apply {
            setTextViewText(R.id.notif_track_title, titleText)
            if (s.queue.size > 1 && s.currentIndex >= 0) {
                setTextViewText(R.id.notif_queue_index, "${s.currentIndex + 1}/${s.queue.size}")
                setViewVisibility(R.id.notif_queue_index, View.VISIBLE)
            } else {
                setViewVisibility(R.id.notif_queue_index, View.GONE)
            }
            setImageViewResource(R.id.notif_btn_play_pause, playPauseDrawable)
            setContentDescription(R.id.notif_btn_play_pause, playPauseDesc)
            setOnClickPendingIntent(R.id.notif_btn_prev, serviceActionPendingIntent(ACTION_PREV, 1))
            setOnClickPendingIntent(R.id.notif_btn_play_pause, serviceActionPendingIntent(ACTION_TOGGLE_PLAY, 2))
            setOnClickPendingIntent(R.id.notif_btn_next, serviceActionPendingIntent(ACTION_NEXT, 3))
            setOnClickPendingIntent(R.id.notif_btn_close, serviceActionPendingIntent(ACTION_STOP, 4))
        }

        val queueSummary = if (s.queue.size > 1 && s.currentIndex >= 0) {
            " (${s.currentIndex + 1}/${s.queue.size})"
        } else {
            ""
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_play)
            .setContentTitle(titleText)
            .setContentText(getString(R.string.app_name) + queueSummary)
            .setContentIntent(openAppIntent)
            .setOngoing(s.isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(customView)
            .setCustomBigContentView(customView)
            .build()
    }

    private fun updateNotification() {
        if (!_state.value.isActive) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    companion object {
        private const val CHANNEL_ID = "vm_audio_playback"
        private const val NOTIFICATION_ID = 4102

        const val ACTION_PLAY_PATH = "com.vm.fileexplorer.audio.PLAY_PATH"
        const val ACTION_TOGGLE_PLAY = "com.vm.fileexplorer.audio.TOGGLE_PLAY"
        const val ACTION_PREV = "com.vm.fileexplorer.audio.PREV"
        const val ACTION_NEXT = "com.vm.fileexplorer.audio.NEXT"
        const val ACTION_SEEK = "com.vm.fileexplorer.audio.SEEK"
        const val ACTION_SKIP_BY = "com.vm.fileexplorer.audio.SKIP_BY"
        const val ACTION_CYCLE_SPEED = "com.vm.fileexplorer.audio.CYCLE_SPEED"
        const val ACTION_CYCLE_REPEAT = "com.vm.fileexplorer.audio.CYCLE_REPEAT"
        const val ACTION_TOGGLE_FOCUS_LOCK = "com.vm.fileexplorer.audio.TOGGLE_FOCUS_LOCK"
        const val ACTION_STOP = "com.vm.fileexplorer.audio.STOP"

        const val EXTRA_PATH = "extra_path"
        const val EXTRA_POSITION_MS = "extra_position_ms"
        const val EXTRA_DELTA_MS = "extra_delta_ms"

        private val _state = MutableStateFlow(AudioPlaybackState())
        val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

        @Volatile
        private var pendingQueue: List<String> = emptyList()

        fun setPendingQueue(paths: List<String>) {
            pendingQueue = paths
        }

        fun play(context: Context, path: String) {
            val intent = Intent(context, AudioPlaybackService::class.java).apply {
                action = ACTION_PLAY_PATH
                putExtra(EXTRA_PATH, path)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, AudioPlaybackService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }

        fun seekTo(context: Context, positionMs: Int) {
            val intent = Intent(context, AudioPlaybackService::class.java).apply {
                action = ACTION_SEEK
                putExtra(EXTRA_POSITION_MS, positionMs)
            }
            context.startService(intent)
        }

        fun skipBy(context: Context, deltaMs: Int) {
            val intent = Intent(context, AudioPlaybackService::class.java).apply {
                action = ACTION_SKIP_BY
                putExtra(EXTRA_DELTA_MS, deltaMs)
            }
            context.startService(intent)
        }
    }
}
