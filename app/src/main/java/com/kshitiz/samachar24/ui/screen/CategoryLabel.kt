package com.kshitiz.samachar24.ui.screen

import androidx.annotation.StringRes
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.usecase.FeedItem

@StringRes
internal fun categoryLabel(category: String): Int = when (category) {
    FeedItem.CATEGORY_GENERAL -> R.string.category_general
    FeedItem.CATEGORY_ENGLISH -> R.string.category_english
    FeedItem.CATEGORY_BUSINESS -> R.string.category_business
    FeedItem.CATEGORY_SPORTS -> R.string.category_sports
    FeedItem.CATEGORY_TECH -> R.string.category_tech
    FeedItem.CATEGORY_HEALTH -> R.string.category_health
    else -> R.string.category_all
}
