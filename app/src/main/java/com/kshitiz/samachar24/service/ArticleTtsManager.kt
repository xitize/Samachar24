package com.kshitiz.samachar24.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.usecase.FeedsUrl
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ArticleTtsManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val radioPlayerManager: RadioPlayerManager
) {
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private val _currentArticleSource = MutableStateFlow<LiveMediaSource?>(null)
    val currentArticleSource: StateFlow<LiveMediaSource?> = _currentArticleSource.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        tts = TextToSpeech(context) { status ->
            isTtsReady = status == TextToSpeech.SUCCESS
            if (isTtsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        _currentArticleSource.value = null
                        radioPlayerManager.clearArticleAudioState()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        _currentArticleSource.value = null
                        radioPlayerManager.clearArticleAudioState()
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                        _currentArticleSource.value = null
                        radioPlayerManager.clearArticleAudioState()
                    }
                })
            }
        }
    }

    fun speakArticle(articleId: String, title: String, sourceName: String, logoUrl: String, content: String) {
        val engine = tts ?: return
        if (!isTtsReady) return

        radioPlayerManager.stop()

        val lang = FeedsUrl.languageForSource(sourceName)
        val locale = if (lang == "EN") Locale.ENGLISH else Locale.forLanguageTag("ne-NP")
        val result = engine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.getDefault())
        }

        val textToSpeak = "$title. $content"
        val mediaSource = LiveMediaSource(
            id = articleId,
            title = title,
            subtitle = sourceName,
            streamUrl = "",
            logoUrl = logoUrl,
            type = MediaType.AUDIO_ARTICLE
        )
        _currentArticleSource.value = mediaSource
        _isSpeaking.value = true

        radioPlayerManager.setArticleAudioState(mediaSource, isPlaying = true)
        engine.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "article_$articleId")
    }

    fun togglePlayPause() {
        val engine = tts ?: return
        if (_isSpeaking.value) {
            engine.stop()
            _isSpeaking.value = false
            _currentArticleSource.value?.let { source ->
                radioPlayerManager.setArticleAudioState(source, isPlaying = false)
            }
        } else {
            _currentArticleSource.value?.let { source ->
                radioPlayerManager.setArticleAudioState(source, isPlaying = true)
            }
        }
    }

    fun stop() {
        tts?.stop()
        _isSpeaking.value = false
        _currentArticleSource.value = null
        radioPlayerManager.clearArticleAudioState()
    }
}
