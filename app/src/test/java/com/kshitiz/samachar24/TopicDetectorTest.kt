package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.usecase.FeedItem
import com.kshitiz.samachar24.util.TopicDetector
import com.prof18.rssparser.model.RssItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** Headlines are from real feeds. */
class TopicDetectorTest {

    private fun topics(
        title: String,
        story: String = "",
        labels: List<String> = emptyList(),
        outlet: String = FeedItem.CATEGORY_GENERAL
    ) = TopicDetector.detect(
        NewsItem(
            id = title,
            title = title,
            rssItem = RssItem(
                guid = null, title = title, author = null, link = null, pubDate = null, description = story,
                content = null, image = null, audio = null, video = null, sourceName = null, sourceUrl = null,
                categories = labels, itunesItemData = null, commentsUrl = null, youtubeItemData = null,
                rawEnclosure = null
            )
        ),
        outlet
    )

    @Test
    fun matchesWholeWordsOnly() {
        // हकप्रद contains कप
        assertEquals(
            setOf(FeedItem.CATEGORY_BUSINESS),
            topics("एनआईसी एसिया बैंकको ७ करोड ४५ लाख कित्ता हकप्रद सेयर निष्कासन खुला")
        )
    }

    @Test
    fun findsEachTopicFromTheHeadline() {
        assertEquals(setOf(FeedItem.CATEGORY_SPORTS), topics("कोशी प्रदेश पालिकास्तरीय अध्यक्ष कप भलिबल हुने"))
        assertEquals(setOf(FeedItem.CATEGORY_BUSINESS), topics("१९.९८ अंक घट्यो सेयर बजार"))
        assertEquals(setOf(FeedItem.CATEGORY_TECH), topics("AI is our nuclear moment"))
        assertEquals(setOf(FeedItem.CATEGORY_HEALTH), topics("आईसीयू सेवा बन्द हुँदा बिरामीको बिचल्ली"))
    }

    @Test
    fun usesTheOutletsOwnLabels() {
        assertEquals(setOf(FeedItem.CATEGORY_SPORTS), topics("धरान र ललितपुर भिड्ने", labels = listOf("खेलकुद - Home")))
    }

    @Test
    fun passingMentionsAreNotEnough() {
        assertEquals(
            setOf(FeedItem.CATEGORY_GENERAL),
            topics("फेवातालमा डुबेर चिनियाँ युवकको मृत्यु", "उनको उपचारका क्रममा अस्पतालमा मृत्यु भएको प्रहरीले जनायो ।")
        )
        assertEquals(setOf(FeedItem.CATEGORY_GENERAL), topics("विशेष अदालतले माग्यो एक करोड धरौटी"))
    }

    @Test
    fun businessPapersAlsoReportGeneralNews() {
        assertEquals(
            setOf(FeedItem.CATEGORY_GENERAL),
            topics("२० बाढीपीडित परिवारलाई घर हस्तान्तरण", outlet = FeedItem.CATEGORY_BUSINESS)
        )
        assertEquals(
            setOf(FeedItem.CATEGORY_BUSINESS),
            topics("‘होन्डा एलिभेट’ नेपाली बजारमा", outlet = FeedItem.CATEGORY_BUSINESS)
        )
    }

    @Test
    fun specialistOutletsKeepTheirTabUnlessTheStoryIsClearlyAboutSomethingElse() {
        assertEquals(
            setOf(FeedItem.CATEGORY_TECH),
            topics("Motorola Signature 27 Set for November 5 Launch", outlet = FeedItem.CATEGORY_TECH)
        )
        assertEquals(
            setOf(FeedItem.CATEGORY_BUSINESS),
            topics("Gold Price Drops by NPR 600 per Tola on Friday", outlet = FeedItem.CATEGORY_TECH)
        )
    }
}
