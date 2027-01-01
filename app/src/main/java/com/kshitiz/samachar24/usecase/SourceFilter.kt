package com.kshitiz.samachar24.usecase

import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.util.SharedPrefManager

/** Answers which sources the user wants to see, for the feed, Trending, breaking alerts and the widget alike. */
class SourceFilter(
    sources: List<FeedItem>,
    private val disabledIds: Set<String>,
    private val languageFilter: String
) {
    private val byName = sources.associateBy { it.name }

    fun language(source: String?): String =
        byName[source]?.language ?: FeedsUrl.languageForSource(source)

    fun category(source: String?): String =
        byName[source]?.category ?: FeedsUrl.categoryForSource(source)

    fun isEnabled(source: String?): Boolean {
        val id = byName[source]?.id ?: FeedsUrl.idForSource(source)
        return id == null || id !in disabledIds
    }

    fun matchesLanguage(source: String?): Boolean =
        languageFilter == SharedPrefManager.LANG_ALL || language(source) == languageFilter

    fun isVisible(source: String?): Boolean = isEnabled(source) && matchesLanguage(source)

    /** The first [limit] articles the user wants to see, in the given order. */
    fun headlines(articles: List<NewsItem>, limit: Int): List<NewsItem> =
        articles.asSequence().filter { isVisible(it.source) }.take(limit).toList()
}
