package com.kshitiz.samachar24.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.data.repository.LiveMediaRepository
import com.kshitiz.samachar24.service.PlaybackState
import com.kshitiz.samachar24.service.RadioPlayerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class LiveMediaVM @Inject constructor(
    private val repository: LiveMediaRepository,
    val playerManager: RadioPlayerManager
) : ViewModel() {

    private val _radioStations = MutableStateFlow<List<LiveMediaSource>>(emptyList())
    val radioStations: StateFlow<List<LiveMediaSource>> = _radioStations.asStateFlow()

    private val _tvChannels = MutableStateFlow<List<LiveMediaSource>>(emptyList())
    val tvChannels: StateFlow<List<LiveMediaSource>> = _tvChannels.asStateFlow()

    private val _selectedFilter = MutableStateFlow("ALL")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerManager.playbackState
    val currentSource: StateFlow<LiveMediaSource?> = playerManager.currentSource

    init {
        loadMediaSources()
    }

    fun loadMediaSources() {
        _radioStations.value = repository.getRadioStations()
        _tvChannels.value = repository.getTvChannels()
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

    fun togglePlayPause() {
        playerManager.togglePlayPause()
    }

    fun stopMedia() {
        playerManager.stop()
    }
}
