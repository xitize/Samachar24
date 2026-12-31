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
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    @ApplicationContext private val context: Context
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

    fun play(source: LiveMediaSource) {
        _currentSource.value = source
        _playbackState.value = PlaybackState.Buffering(source)

        val metadata = MediaMetadata.Builder()
            .setTitle(source.title)
            .setArtist(source.subtitle)
            .setArtworkUri(Uri.parse(source.logoUrl))
            .build()

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(source.streamUrl)
            .setMediaMetadata(metadata)

        if (source.isHls) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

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

    fun stop() {
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        _currentSource.value = null
        _playbackState.value = PlaybackState.Idle
    }

    fun release() {
        exoPlayer.release()
    }
}
