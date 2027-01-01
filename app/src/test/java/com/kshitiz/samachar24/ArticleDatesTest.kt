package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.local.dao.NewsDao
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.local.entity.NewsItemDate
import com.kshitiz.samachar24.data.repository.ArticleDates
import com.kshitiz.samachar24.data.repository.DateRepository
import com.kshitiz.samachar24.util.DateTimeUtils
import com.kshitiz.samachar24.util.NepaliDateConverter
import com.prof18.rssparser.model.RssItem
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class ArticleDatesTest {
    private val ukeraa = "https://ukeraa.com/news/detail/183790"
    private val nayaPatrika = "https://www.nayapatrikadaily.com/story/211868"
    private val abhiyan = "https://abhiyandaily.com/story/465356/"

    private val ukeraaPage = """
        <div class="post__date"><span> शनिबार १८ पुस, २०८३ </span></div>
        <p class="detail__para-date">
          <i class="ph ph-clock"></i>  पुष १७, २०८३ शुक्रबार ११:२३:४८ मा प्रकाशित
        </p>
        <div class="post__meta mt-1"><div class="date"> पुष १६, २०८३ बिहीबार २०:०६:५४ </div></div>"""

    private fun item(link: String, pubDate: String? = null, publishedAt: Long = 0L) = NewsItem(
        id = link,
        rssItem = emptyRssItem().copy(link = link, pubDate = pubDate),
        source = "Test",
        publishedAt = publishedAt,
        link = link
    )

    private fun emptyRssItem() = RssItem(
        guid = null, title = "T", author = null, link = null, pubDate = null, description = null, content = null,
        image = null, audio = null, video = null, sourceName = null, sourceUrl = null, categories = emptyList(),
        itunesItemData = null, commentsUrl = null, youtubeItemData = null, rawEnclosure = null
    )

    @Test
    fun readsTheArticlesOwnDateAndTime() {
        assertEquals("2027-01-01T11:23:48+05:45", ArticleDates.fromPage(ukeraaPage, ukeraa))
    }

    @Test
    fun readsTheDayWhenThereIsNoTime() {
        val page = """
            <div class="navbar-time" lang="ne">१८ पौष २०८३, शनिबार</div>
            <span class="news-detail-time-text">शुक्रबार, १७ पुष, २०८३</span>"""
        assertEquals("2027-01-01", ArticleDates.fromPage(page, nayaPatrika))

        val abhiyanPage = """
            <span><i class="ph ph-clock"></i></span> ७ घण्टा अघि
            <span><i class="ph ph-clock"></i>
            </span>

            शुक्रबार, १७ पुष, २०८३
            """
        assertEquals("2027-01-01", ArticleDates.fromPage(abhiyanPage, abhiyan))
    }

    @Test
    fun givesNothingForOtherPages() {
        assertNull(ArticleDates.fromPage("<p>शुक्रबार १७ पुस, २०८३</p>", ukeraa))
        assertNull(ArticleDates.fromPage(ukeraaPage, "https://example.com/1"))
        assertFalse(ArticleDates.isOnPage("https://example.com/1"))
        assertTrue(ArticleDates.isOnPage(nayaPatrika))
    }

    @Test
    fun readsNepalKhabarsDateFromTheAddress() {
        val date = ArticleDates.fromLink("https://nepalkhabar.com/society/295306-2027-1-1-15-10-28")
        assertEquals("2027-01-01T15:10:28Z", date)
        assertEquals(
            DateTimeUtils.getTimeFromRssDate("2027-01-01T20:55:28+05:45"),
            DateTimeUtils.getTimeFromRssDate(date.orEmpty())
        )
        assertNull(ArticleDates.fromLink("https://nepalkhabar.com/society/295306"))
        assertNull(ArticleDates.fromLink("https://nepalkhabar.com/society/295306-2027-13-1-15-10-28"))
        assertNull(ArticleDates.fromLink("https://example.com/295306-2027-1-1-15-10-28"))
    }

    @Test
    fun repairsNayaPatrikasLinksOnly() {
        val feed = "https://www.nayapatrikadaily.com/feed"
        assertEquals(nayaPatrika, ArticleDates.repairLink(feed, "http://janaaastha.com/story/211868"))
        assertEquals(nayaPatrika, ArticleDates.repairLink(feed, nayaPatrika))
        assertEquals("", ArticleDates.repairLink(feed, ""))
        val other = "http://janaaastha.com/story/1"
        assertEquals(other, ArticleDates.repairLink("https://janaaastha.com/feed", other))
    }

    @Test
    fun convertsNepaliDates() {
        assertEquals("2020-04-13", NepaliDateConverter.toAdDate("२०७७", "वैशाख", "१"))
        assertEquals("2024-04-13", NepaliDateConverter.toAdDate("२०८१", "बैशाख", "१"))
        assertEquals("2026-12-31", NepaliDateConverter.toAdDate("२०८३", "पुस", "१६"))
        assertEquals("2027-04-14", NepaliDateConverter.toAdDate("२०८४", "वैशाख", "१"))
        assertNull(NepaliDateConverter.toAdDate("२०८३", "पुस", "३०"))
        assertNull(NepaliDateConverter.toAdDate("२०८३", "गते", "१"))
    }

    @Test
    fun dayOnlyArticlesStayOnTheirDay() {
        val dayStart = DateTimeUtils.getTimeFromRssDate("2027-01-01T00:00:00+05:45")
        val dayEnd = DateTimeUtils.getTimeFromRssDate("2027-01-02T00:00:00+05:45")
        assertEquals(dayStart, DateTimeUtils.getTimeFromRssDate("2027-01-01"))

        val sameDay = dayStart + 3_600_000L
        assertEquals(sameDay, DateRepository.sortTime("2027-01-01", sameDay, 3))
        assertEquals(dayStart, DateRepository.sortTime("2027-01-01", dayStart - 1, 3))
        val first = DateRepository.sortTime("2027-01-01", dayEnd + 1, 0)
        val later = DateRepository.sortTime("2027-01-01", dayEnd + 1, 5)
        assertTrue(later in dayStart until first && first < dayEnd)
    }

    @Test
    fun storesNewArticlesAndUpdatesOldOnesOnceDated() = runTest {
        val old = "https://ukeraa.com/news/detail/1"
        val gone = "https://ukeraa.com/news/detail/2"
        val alreadyDated = "https://ukeraa.com/news/detail/3"
        val undated = "https://ukeraa.com/news/detail/4"
        val requested = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        val client = OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
            val url = chain.request().url.toString()
            requested.add(url)
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).message("")
                .code(if (url == gone) 404 else 200)
                .body((if (url == undated) "<p></p>" else ukeraaPage).toResponseBody())
                .build()
        }).build()
        val dao = mock<NewsDao> {
            onBlocking { getNewsItemsByIds(any()) } doReturn
                listOf(item(old), item(alreadyDated, pubDate = "2027-01-01T10:00:00+05:45"))
        }

        DateRepository(dao, mock(), client)
            .addMissing(listOf(ukeraa, old, gone, alreadyDated, undated).map { item(it) }, cutoffMs = 0L)

        val inserted = argumentCaptor<List<NewsItem>>()
        val updated = argumentCaptor<List<NewsItemDate>>()
        verify(dao).insertAll(inserted.capture())
        verify(dao).updateDates(updated.capture())
        assertEquals(listOf(ukeraa), inserted.firstValue.map { it.id })
        assertEquals("2027-01-01T11:23:48+05:45", inserted.firstValue.single().rssItem?.pubDate)
        assertEquals(listOf(old), updated.firstValue.map { it.id })
        assertEquals(setOf(ukeraa, old, gone, undated), requested)
    }
}
