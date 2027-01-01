package com.kshitiz.samachar24.worker

import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.newsItem
import com.kshitiz.samachar24.ui.model.StoryCluster
import com.kshitiz.samachar24.ui.model.StoryClusterer
import com.prof18.rssparser.model.RssItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BreakingNewsTest {
    private val flood = "काठमाडौंमा भारी वर्षापछि बाढी, सयौं घर डुबानमा"

    private fun story(vararg ids: String): StoryCluster {
        val items = ids.map { newsItem(it, source = "Source $it") }
        return StoryCluster(lead = items.first(), related = items.drop(1))
    }

    /** Stories are matched by the headline in the feed. */
    private fun report(id: String, source: String, title: String): NewsItem =
        newsItem(id, source = source, title = title).copy(
            rssItem = RssItem(
                guid = id, title = title, author = null, link = null, pubDate = null, description = null,
                content = null, image = null, audio = null, video = null, sourceName = null, sourceUrl = null,
                categories = emptyList(), itunesItemData = null, commentsUrl = null, youtubeItemData = null,
                rawEnclosure = null
            )
        )

    private fun floodReports() = StoryClusterer.cluster(
        listOf("Online Khabar", "Gorkhapatra", "Lokaantar").map { report("new $it", it, flood) }
    )

    @Test
    fun picksMostCoveredStory() {
        val biggest = story("d", "e", "f", "g")
        assertEquals(biggest, BreakingNews.select(listOf(story("a", "b", "c"), biggest), emptyList()))
    }

    @Test
    fun ignoresStoriesWithFewerThanThreeSources() {
        assertNull(BreakingNews.select(listOf(story("a", "b")), emptyList()))
    }

    @Test
    fun doesNotRepeatAlertWhenLeadArticleChanges() {
        assertNull(BreakingNews.select(listOf(story("new lead", "a", "b")), listOf(newsItem("a", source = "Source a"))))
    }

    @Test
    fun picksTheNextStoryWhenTheBiggestWasOpenedAtAnyOutlet() {
        val opened = story("d", "e", "f", "g")
        val unseen = story("a", "b", "c")
        assertEquals(unseen, BreakingNews.select(listOf(opened, unseen), listOf(newsItem("f", source = "Source f"))))
    }

    @Test
    fun laterReportsOfAnOpenedStoryDoNotAlert() {
        assertEquals(3, BreakingNews.select(floodReports(), emptyList())?.totalSourceCount)
        assertNull(BreakingNews.select(floodReports(), listOf(report("old", "Ukeraa", flood))))
        // The outlet's newer article took the place of the opened one
        assertNull(BreakingNews.select(floodReports(), listOf(report("old", "Online Khabar", flood))))
    }

    @Test
    fun openingAnotherStoryDoesNotStopTheAlert() {
        val other = report("old", "Ukeraa", "पोखरामा २२.६९ प्रतिशत सवारीसाधन प्रदूषण मापदण्डविपरीत")
        assertEquals(3, BreakingNews.select(floodReports(), listOf(other))?.totalSourceCount)
    }
}
