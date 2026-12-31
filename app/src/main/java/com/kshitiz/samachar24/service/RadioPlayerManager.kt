package com.kshitiz.samachar24.service

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.data.model.MediaType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

sealed class PlaybackState {
    object Idle : PlaybackState()
    data class Playing(val source: LiveMediaSource) : PlaybackState()
    data class Buffering(val source: LiveMediaSource) : PlaybackState()
    data class Paused(val source: LiveMediaSource) : PlaybackState()
    data class Error(val source: LiveMediaSource, val message: String) : PlaybackState()
}

@Singleton
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class RadioPlayerManager @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val httpDataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36 Samachar24/1.0")
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15000)
        .setReadTimeoutMs(15000)

    private val mediaSourceFactory = DefaultMediaSourceFactory(context)
        .setDataSourceFactory(httpDataSourceFactory)

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(mediaSourceFactory)
        .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _currentSource = MutableStateFlow<LiveMediaSource?>(null)
    val currentSource: StateFlow<LiveMediaSource?> = _currentSource.asStateFlow()

    private val timerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sleepTimerJob: Job? = null

    private val _sleepTimerRemainingSec = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSec: StateFlow<Int?> = _sleepTimerRemainingSec.asStateFlow()

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                val current = _currentSource.value ?: return
                when (state) {
                    Player.STATE_BUFFERING -> {
                        _playbackState.value = PlaybackState.Buffering(current)
                    }
                    Player.STATE_READY -> {
                        if (exoPlayer.isPlaying) {
                            _playbackState.value = PlaybackState.Playing(current)
                        } else {
                            _playbackState.value = PlaybackState.Paused(current)
                        }
                    }
                    Player.STATE_ENDED -> {
                        _playbackState.value = PlaybackState.Idle
                    }
                    Player.STATE_IDLE -> {
                        // Handled separately on stop/error
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val current = _currentSource.value ?: return
                if (isPlaying) {
                    _playbackState.value = PlaybackState.Playing(current)
                } else if (exoPlayer.playbackState == Player.STATE_READY) {
                    _playbackState.value = PlaybackState.Paused(current)
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                val current = _currentSource.value ?: return
                val message = error.cause?.localizedMessage
                    ?.takeIf { it.isNotBlank() }
                    ?: error.localizedMessage
                    ?.takeIf { it.isNotBlank() }
                    ?: "Stream is currently unavailable."
                _playbackState.value = PlaybackState.Error(current, message)
            }
        })
    }

    private fun ensureServiceStarted() {
        runCatching {
            val intent = android.content.Intent(context, RadioMediaService::class.java)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                androidx.core.content.ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private fun stopService() {
        runCatching {
            val intent = android.content.Intent(context, RadioMediaService::class.java)
            context.stopService(intent)
        }
    }

    fun play(source: LiveMediaSource) {
        ensureServiceStarted()
        _currentSource.value = source
        _playbackState.value = PlaybackState.Buffering(source)

        val metadata = MediaMetadata.Builder()
            .setTitle(source.title)
            .setArtist(source.subtitle)
            .setArtworkUri(if (source.logoUrl.isNotBlank()) Uri.parse(source.logoUrl) else null)
            .build()

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(source.streamUrl)
            .setMediaMetadata(metadata)

        if (source.isHls) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

        exoPlayer.repeatMode = Player.REPEAT_MODE_OFF
        exoPlayer.setMediaItem(mediaItemBuilder.build())
        exoPlayer.prepare()
        exoPlayer.play()
    }

    fun toggleOrPlay(source: LiveMediaSource) {
        val current = _currentSource.value
        if (current?.id == source.id) {
            when (_playbackState.value) {
                is PlaybackState.Error, is PlaybackState.Idle -> play(source)
                else -> togglePlayPause()
            }
        } else {
            play(source)
        }
    }

    fun retry() {
        _currentSource.value?.let { play(it) }
    }

    fun togglePlayPause() {
        val current = _currentSource.value
        if (_playbackState.value is PlaybackState.Error && current != null) {
            play(current)
            return
        }
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
    }

    fun startSleepTimer(minutes: Int) {
        cancelSleepTimer()
        if (minutes <= 0) return
        val totalSeconds = minutes * 60
        _sleepTimerRemainingSec.value = totalSeconds
        sleepTimerJob = timerScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _sleepTimerRemainingSec.value = remaining
            }
            _sleepTimerRemainingSec.value = null
            stop()
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerRemainingSec.value = null
    }

    fun setArticleAudioState(source: LiveMediaSource, isPlaying: Boolean) {
        cancelSleepTimer()
        ensureServiceStarted()
        _currentSource.value = source

        val metadata = MediaMetadata.Builder()
            .setTitle(source.title)
            .setArtist(source.subtitle)
            .setArtworkUri(if (source.logoUrl.isNotBlank()) Uri.parse(source.logoUrl) else null)
            .build()

        val silentWavUri = Uri.parse("data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEARKwAAIhYAQACABAAZGF0YQAAAAA=")
        val mediaItem = MediaItem.Builder()
            .setUri(silentWavUri)
            .setMediaMetadata(metadata)
            .build()

        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.repeatMode = Player.REPEAT_MODE_ALL
        exoPlayer.prepare()

        if (isPlaying) {
            exoPlayer.play()
            _playbackState.value = PlaybackState.Playing(source)
        } else {
            exoPlayer.pause()
            _playbackState.value = PlaybackState.Paused(source)
        }
    }

    fun clearArticleAudioState() {
        if (_currentSource.value?.type == MediaType.AUDIO_ARTICLE) {
            _currentSource.value = null
            _playbackState.value = PlaybackState.Idle
            stopService()
        }
    }

    fun stop() {
        cancelSleepTimer()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        _currentSource.value = null
        _playbackState.value = PlaybackState.Idle
        stopService()
    }

    fun release() {
        cancelSleepTimer()
        exoPlayer.release()
    }
}
