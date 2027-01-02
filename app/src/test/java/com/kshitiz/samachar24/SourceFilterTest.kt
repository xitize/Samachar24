package com.kshitiz.samachar24

import com.kshitiz.samachar24.usecase.FeedItem
import com.kshitiz.samachar24.usecase.FeedsUrl
import com.kshitiz.samachar24.usecase.SourceFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class SourceFilterTest {

    private val articles = listOf(
        newsItem("1", "The Rising Nepal"),
        newsItem("2", "Lokaantar"),
        newsItem("3", "BBC Nepali"),
        newsItem("4", "Gorkhapatra")
    )

    private fun headlines(disabledIds: Set<String>, language: String, limit: Int = 3) =
        SourceFilter(FeedsUrl.nepaliFeeds, disabledIds, language).headlines(articles, limit).map { it.id }

    @Test
    fun headlinesSkipOtherLanguagesAndFillTheLimit() {
        assertEquals(listOf("2", "3", "4"), headlines(emptySet(), FeedItem.LANG_NP))
        assertEquals(listOf("1"), headlines(emptySet(), FeedItem.LANG_EN))
    }

    @Test
    fun headlinesSkipDisabledSources() {
        val lokaantar = FeedsUrl.nepaliFeeds.first { it.name == "Lokaantar" }.id
        assertEquals(listOf("1", "3", "4"), headlines(setOf(lokaantar), "ALL"))
    }
}
