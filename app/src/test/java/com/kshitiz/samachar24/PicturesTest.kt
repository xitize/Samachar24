package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.local.dao.NewsDao
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.repository.PictureRepository
import com.kshitiz.samachar24.ui.model.StoryCluster
import com.kshitiz.samachar24.ui.model.WideStories
import com.kshitiz.samachar24.util.PreviewPicture
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class PicturesTest {

    private val pageUrl = "https://example.com/news/1"

    private fun page(image: String) = "<html><head><meta property='og:image' content='$image'></head></html>"

    @Test
    fun findsThePreviewPicture() {
        assertEquals("https://cdn.example.com/a.jpg", PreviewPicture.find(page("https://cdn.example.com/a.jpg"), pageUrl))
        assertEquals("https://example.com/b.jpg", PreviewPicture.find(page("/b.jpg"), pageUrl))
        assertEquals("https://example.com/c.jpg", PreviewPicture.find(page("http://example.com/c.jpg"), pageUrl))
    }

    @Test
    fun ignoresMissingAndPlaceholderPictures() {
        assertNull(PreviewPicture.find("<html><head></head></html>", pageUrl))
        assertNull(PreviewPicture.find(page(""), pageUrl))
        assertNull(PreviewPicture.find(page("https://example.com/site-logo.png"), pageUrl))
    }

    private var requests = 0

    private fun repository(dao: NewsDao) = PictureRepository(
        dao,
        OkHttpClient.Builder().addInterceptor { chain ->
            requests++
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("")
                .body(page("https://example.com/found.jpg").toResponseBody()).build()
        }.build(),
        mock()
    )

    private fun story(id: String, source: String = "Ukeraa", image: String = "") =
        newsItem(id, source).copy(link = pageUrl, imageUrl = image)

    @Test
    fun looksUpOnlyStoriesWithoutAPictureAndOnlyOnce() = runTest {
        val dao: NewsDao = mock { onBlocking { isPictureUsedByAnother(any(), any(), any()) } doReturn false }
        val clusters = listOf(StoryCluster(story("1")), StoryCluster(story("2", image = "https://example.com/own.jpg")))
        val pictures = repository(dao)

        pictures.findMissing(clusters)
        pictures.findMissing(clusters)

        verify(dao).updateImageUrls(mapOf("1" to "https://example.com/found.jpg"))
        assertEquals(1, requests)
    }

    @Test
    fun skipsAPictureTheOutletUsesForEveryArticle() = runTest {
        val dao: NewsDao = mock { onBlocking { isPictureUsedByAnother(any(), any(), any()) } doReturn true }
        repository(dao).findMissing(listOf(StoryCluster(story("1"))))
        verify(dao, never()).updateImageUrls(any())
    }

    @Test
    fun refreshReplacesPicturesButKeepsLargerOnesFoundOnPages() = runTest {
        val dao: NewsDao = mock()
        repository(dao).updateReplaced(
            listOf(
                story("1", image = "https://example.com/new.jpg"),
                story("2"),
                story("3", source = "BBC Nepali", image = "https://example.com/small.jpg")
            )
        )
        verify(dao).updateImageUrls(mapOf("1" to "https://example.com/new.jpg"))
    }

    private fun cluster(id: Int, sources: Int, image: String = "https://example.com/$id.jpg") = StoryCluster(
        lead = story("$id", image = image),
        related = (1 until sources).map { story("$id-$it") }
    )

    private fun wideIndexes(clusters: List<StoryCluster>, wide: Set<String>? = null) =
        WideStories.mark(clusters, wide ?: clusters.mapNotNull { it.lead.picture }.toSet())
            .withIndex().filter { it.value.isWide }.map { it.index }

    @Test
    fun bigStoriesAreWideButNeverMoreThanOneInSix() {
        assertEquals(listOf(0, 6, 12), wideIndexes((0..14).map { cluster(it, sources = 4) }))
    }

    @Test
    fun onlyBigStoriesWithLargePicturesAreWide() {
        val clusters = listOf(cluster(0, 1, image = ""), cluster(1, 2), cluster(2, 3), cluster(3, 5))
        assertEquals(listOf(2), wideIndexes(clusters))
        assertEquals(listOf(3), wideIndexes(clusters, setOf("https://example.com/3.jpg")))
    }
}
