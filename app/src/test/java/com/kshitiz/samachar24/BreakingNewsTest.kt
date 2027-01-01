package com.kshitiz.samachar24.worker

import com.kshitiz.samachar24.newsItem
import com.kshitiz.samachar24.ui.model.StoryCluster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BreakingNewsTest {

    private fun story(vararg ids: String): StoryCluster {
        val items = ids.map { newsItem(it, source = "Source $it") }
        return StoryCluster(lead = items.first(), related = items.drop(1))
    }

    @Test
    fun picksMostCoveredStory() {
        val biggest = story("d", "e", "f", "g")
        assertEquals(biggest, BreakingNews.select(listOf(story("a", "b", "c"), biggest), emptySet()))
    }

    @Test
    fun ignoresStoriesWithFewerThanThreeSources() {
        assertNull(BreakingNews.select(listOf(story("a", "b")), emptySet()))
    }

    @Test
    fun doesNotRepeatAlertWhenLeadArticleChanges() {
        assertNull(BreakingNews.select(listOf(story("new lead", "a", "b")), setOf("a")))
    }
}
