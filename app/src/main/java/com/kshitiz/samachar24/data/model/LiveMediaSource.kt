package com.kshitiz.samachar24.data.model

import javax.annotation.concurrent.Immutable

enum class MediaType {
    FM_RADIO,
    LIVE_TV,
    AUDIO_ARTICLE
}

@Immutable
data class LiveMediaSource(
    val id: String,
    val title: String,
    val subtitle: String,
    val streamUrl: String,
    val logoUrl: String,
    val type: MediaType,
    val isHls: Boolean = false,
    val category: String = "General"
)
