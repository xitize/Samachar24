package com.kshitiz.samachar24.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.data.repository.LiveMediaRepository
import com.kshitiz.samachar24.service.ArticleTtsManager
import com.kshitiz.samachar24.service.PlaybackState
import com.kshitiz.samachar24.service.RadioPlayerManager
import com.kshitiz.samachar24.util.SharedPrefManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LiveMediaVM @Inject constructor(
    private val repository: LiveMediaRepository,
    val playerManager: RadioPlayerManager,
    val articleTtsManager: ArticleTtsManager,
    private val sharedPrefManager: SharedPrefManager
) : ViewModel() {

    private val _radioStations = MutableStateFlow<List<LiveMediaSource>>(emptyList())
    val radioStations: StateFlow<List<LiveMediaSource>> = _radioStations.asStateFlow()

    private val _tvChannels = MutableStateFlow<List<LiveMediaSource>>(emptyList())
    val tvChannels: StateFlow<List<LiveMediaSource>> = _tvChannels.asStateFlow()

    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    private val _selectedFilter = MutableStateFlow("ALL")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerManager.playbackState
    val currentSource: StateFlow<LiveMediaSource?> = playerManager.currentSource
    val sleepTimerRemainingSec: StateFlow<Int?> = playerManager.sleepTimerRemainingSec

    init {
        repository.loadCachedCatalog()
        loadMediaSources()
        refreshRemoteCatalog()
    }

    private fun refreshRemoteCatalog() {
        viewModelScope.launch {
            if (repository.refreshRemoteCatalog()) {
                loadMediaSources()
            }
        }
    }

    fun loadMediaSources() {
        val favorites = sharedPrefManager.getFavoriteLiveMediaIds()
        _favoriteIds.value = favorites
        _radioStations.value = sortFavoritesFirst(repository.getRadioStations(), favorites)
        _tvChannels.value = sortFavoritesFirst(repository.getTvChannels(), favorites)
    }

    fun toggleFavorite(sourceId: String) {
        sharedPrefManager.toggleFavoriteLiveMedia(sourceId)
        loadMediaSources()
    }

    private fun sortFavoritesFirst(
        items: List<LiveMediaSource>,
        favorites: Set<String>
    ): List<LiveMediaSource> {
        val (fav, rest) = items.partition { it.id in favorites }
        return fav + rest
    }

    fun setFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun playMedia(source: LiveMediaSource) {
        playerManager.play(source)
    }

    fun toggleOrPlay(source: LiveMediaSource) {
        playerManager.toggleOrPlay(source)
    }

    fun retry() {
        playerManager.retry()
    }

    fun startSleepTimer(minutes: Int) {
        playerManager.startSleepTimer(minutes)
    }

    fun cancelSleepTimer() {
        playerManager.cancelSleepTimer()
    }

    fun speakArticle(articleId: String, title: String, sourceName: String, logoUrl: String, content: String) {
        articleTtsManager.speakArticle(articleId, title, sourceName, logoUrl, content)
    }

    fun togglePlayPause() {
        if (playerManager.currentSource?.value?.type == MediaType.AUDIO_ARTICLE) {
            articleTtsManager.togglePlayPause()
        } else {
            playerManager.togglePlayPause()
        }
    }

    fun stopMedia() {
        if (playerManager.currentSource?.value?.type == MediaType.AUDIO_ARTICLE) {
            articleTtsManager.stop()
        } else {
            playerManager.stop()
        }
    }

    private val _streamHealthMap = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val streamHealthMap: StateFlow<Map<String, Boolean>> = _streamHealthMap.asStateFlow()

    fun addCustomStream(source: LiveMediaSource) {
        sharedPrefManager.addCustomLiveMedia(source)
        loadMediaSources()
    }

    fun removeStream(sourceId: String) {
        val customIds = sharedPrefManager.getCustomLiveMedia().map { it.id }.toSet()
        if (sourceId in customIds) {
            sharedPrefManager.removeCustomLiveMedia(sourceId)
        } else {
            sharedPrefManager.removeBuiltInLiveMedia(sourceId)
        }
        loadMediaSources()
    }

    fun checkHealthForAllStreams() {
        viewModelScope.launch {
            val allSources = _radioStations.value + _tvChannels.value
            val results = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
            allSources.map { source ->
                async(Dispatchers.IO) {
                    val isHealthy = repository.verifyStreamHealth(source.streamUrl)
                    results[source.id] = isHealthy
                }
            }.awaitAll()
            _streamHealthMap.value = results
        }
    }
}
