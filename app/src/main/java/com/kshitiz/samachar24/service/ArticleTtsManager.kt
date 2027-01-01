package com.kshitiz.samachar24.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.usecase.FeedsUrl
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads articles aloud. All state is confined to the main thread; engine callbacks are posted there.
 */
@Singleton
class ArticleTtsManager @Inject constructor(
    @ApplicationContext context: Context,
    private val radioPlayerManager: RadioPlayerManager
) {
    private enum class EngineState { STARTING, READY, FAILED }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var engineState = EngineState.STARTING

    private var chunks: List<String> = emptyList()
    private var currentChunk = 0

    // Identifies the latest speak request, so late callbacks from a stopped one are ignored.
    private var session = 0

    private val _currentArticleSource = MutableStateFlow<LiveMediaSource?>(null)
    val currentArticleSource: StateFlow<LiveMediaSource?> = _currentArticleSource.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _failures = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits when the engine gives up on an article, for example when a voice isn't downloaded. */
    val failures: SharedFlow<Unit> = _failures.asSharedFlow()

    private val tts: TextToSpeech = TextToSpeech(context) { status ->
        mainHandler.post { onEngineStarted(status) }
    }

    init {
        radioPlayerManager.onArticlePlayWhenReadyChanged = { play ->
            if (play != _isSpeaking.value) togglePlayPause()
        }
        radioPlayerManager.onArticleReplaced = ::endSpeech
    }

    private fun onEngineStarted(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            engineState = EngineState.FAILED
            if (_currentArticleSource.value != null) fail()
            return
        }
        engineState = EngineState.READY
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = postForChunk(utteranceId) { currentChunk = it }

            override fun onDone(utteranceId: String?) = postForChunk(utteranceId) { chunk ->
                if (chunk == chunks.lastIndex) stop()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = postForChunk(utteranceId) { fail() }

            override fun onError(utteranceId: String?, errorCode: Int) =
                postForChunk(utteranceId) { fail() }
        })
        // Play was tapped while the engine was still starting
        if (_isSpeaking.value) speakFromCurrentChunk()
    }

    private fun postForChunk(utteranceId: String?, action: (Int) -> Unit) {
        val parts = utteranceId?.split(':') ?: return
        val utteranceSession = parts.getOrNull(0)?.toIntOrNull() ?: return
        val chunk = parts.getOrNull(1)?.toIntOrNull() ?: return
        mainHandler.post { if (utteranceSession == session) action(chunk) }
    }

    /** @return false if this device can't read the article aloud. */
    fun speakArticle(
        articleId: String,
        title: String,
        sourceName: String,
        logoUrl: String,
        content: String
    ): Boolean {
        if (engineState == EngineState.FAILED) return false
        radioPlayerManager.stop()

        val source = LiveMediaSource(
            id = articleId,
            title = title,
            subtitle = sourceName,
            streamUrl = "",
            logoUrl = logoUrl,
            type = MediaType.AUDIO_ARTICLE
        )
        chunks = SpeechChunker.split("$title\n$content")
        currentChunk = 0
        _currentArticleSource.value = source
        _isSpeaking.value = true
        radioPlayerManager.setArticleAudioState(source, isPlaying = true)
        return engineState == EngineState.STARTING || speakFromCurrentChunk()
    }

    private fun speakFromCurrentChunk(): Boolean {
        val source = _currentArticleSource.value ?: return false
        session++
        val locale = if (FeedsUrl.languageForSource(source.subtitle) == "EN") {
            Locale.ENGLISH
        } else {
            Locale.forLanguageTag("ne-NP")
        }
        val result = tts.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.getDefault())
        }

        val accepted = chunks.isNotEmpty() && (currentChunk..chunks.lastIndex).all { index ->
            val queueMode = if (index == currentChunk) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts.speak(chunks[index], queueMode, null, "$session:$index") == TextToSpeech.SUCCESS
        }
        if (!accepted) stop()
        return accepted
    }

    /** Pauses, or resumes from the start of the passage that was being read. */
    fun togglePlayPause() {
        val source = _currentArticleSource.value ?: return
        if (_isSpeaking.value) {
            session++
            tts.stop()
            _isSpeaking.value = false
            radioPlayerManager.setArticleAudioState(source, isPlaying = false)
        } else {
            _isSpeaking.value = true
            radioPlayerManager.setArticleAudioState(source, isPlaying = true)
            if (engineState == EngineState.READY) speakFromCurrentChunk()
        }
    }

    private fun fail() {
        stop()
        _failures.tryEmit(Unit)
    }

    fun stop() {
        endSpeech()
        radioPlayerManager.clearArticleAudioState()
    }

    private fun endSpeech() {
        session++
        tts.stop()
        chunks = emptyList()
        currentChunk = 0
        _isSpeaking.value = false
        _currentArticleSource.value = null
    }
}
