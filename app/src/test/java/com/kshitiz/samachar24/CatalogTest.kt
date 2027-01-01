package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.repository.NewsRepository
import com.kshitiz.samachar24.usecase.FeedItem
import com.kshitiz.samachar24.usecase.FeedsUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards the catalog file that installed apps download from the master branch. */
class CatalogTest {

    private val feeds = NewsRepository.parseRssCatalog(File("../rss_sources_catalog.json").readText())

    @Test
    fun publishedCatalogMatchesBuiltInSources() {
        assertEquals(FeedsUrl.nepaliFeeds.map { it.id }.toSet(), feeds.map { it.id }.toSet())
    }

    @Test
    fun everyFeedIsUsableByTheApp() {
        feeds.forEach {
            assertTrue("${it.id} must use https", it.url.startsWith("https://"))
            assertTrue("${it.id}: ${it.category}", it.category in FeedsUrl.allCategories)
            assertTrue("${it.id}: ${it.language}", it.language in setOf(FeedItem.LANG_NP, FeedItem.LANG_EN))
        }
    }

    @Test
    fun invalidEntriesAreSkipped() {
        val json = """{"feeds":[
            {"id":"a","name":"A","url":"https://a.com/feed"},
            {"id":"a","name":"Duplicate","url":"https://a.com/2"},
            {"id":"b","name":"","url":"https://b.com"},
            {"id":"c","name":"C","url":"ftp://c.com"}]}"""
        assertEquals(listOf("A"), NewsRepository.parseRssCatalog(json).map { it.name })
        assertTrue(NewsRepository.parseRssCatalog("not json").isEmpty())
    }
}
