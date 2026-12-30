package com.kshitiz.samachar24.ui.state

import com.kshitiz.samachar24.ui.model.StoryCluster

sealed interface UiState {
    object Loading : UiState
    data class Success(val data: List<StoryCluster>) : UiState
    data class Error(val message: String) : UiState
}
