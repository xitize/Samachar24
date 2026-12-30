package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.ui.model.StoryClusterer
import com.prof18.rssparser.model.RssItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryClustererTest {

    private fun article(
        id: String,
        source: String,
        title: String,
        pubDateMs: Long = 1_700_000_000_000L,
        image: String? = "https://example.com/img.jpg"
    ): NewsItem {
        return NewsItem(
            id = id,
            source = source,
            publishedAt = pubDateMs,
            title = title,
            imageUrl = image.orEmpty(),
            rssItem = RssItem(
                guid = id,
                title = title,
                author = null,
                link = "https://example.com/$id",
                pubDate = "Wed, 15 Nov 2023 10:00:00 +0545",
                description = "Summary for $id",
                content = null,
                image = image,
                audio = null,
                video = null,
                sourceName = source,
                sourceUrl = null,
                categories = emptyList(),
                commentsUrl = null,
                rawEnclosure = null,
                itunesItemData = null,
                youtubeItemData = null
            )
        )
    }

    @Test
    fun groupsSimilarNepaliHeadlinesWithSuffixVariations() {
        val a = article("1", "Online Khabar", "अवैध व्यापार रोक्न सरकार कठोर बन्छ : अर्थमन्त्री वाग्ले")
        val b = article("2", "Baahrakhari", "अवैध व्यापार नियन्त्रणमा सरकार कठोर हुन्छ : अर्थमन्त्री वाग्ले")
        val c = article("3", "Setopati", "पोखरामा २२.६९ प्रतिशत सवारीसाधन प्रदूषण मापदण्डविपरीत")

        val clusters = StoryClusterer.cluster(listOf(a, b, c))
        assertEquals(2, clusters.size)
        val tradeCluster = clusters.first { it.totalSourceCount == 2 }
        assertTrue(tradeCluster.allItems.any { it.source == "Online Khabar" })
        assertTrue(tradeCluster.allItems.any { it.source == "Baahrakhari" })
    }

    @Test
    fun prefersPrioritySourceAndImageAsLead() {
        val low = article("1", "Rajdhani Daily", "नेपालले जित्यो क्रिकेट खेल", image = null)
        val top = article("2", "BBC Nepali", "नेपालले जित्यो क्रिकेट खेल", image = "https://example.com/cricket.jpg")

        val clusters = StoryClusterer.cluster(listOf(low, top))
        assertEquals(1, clusters.size)
        assertEquals("BBC Nepali", clusters.first().lead.source)
        assertEquals(1, clusters.first().extraSourceCount)
    }

    @Test
    fun keepsOneRepresentativePerSource() {
        val a = article("1", "Online Khabar", "पोखरामा सवारी प्रदूषण जाँच सुरु")
        val b = article("2", "Online Khabar", "पोखरामा सवारी प्रदूषण जाँच सुरु भयो")

        val clusters = StoryClusterer.cluster(listOf(a, b))
        assertEquals(1, clusters.size)
        assertEquals(1, clusters.first().totalSourceCount)
    }

    @Test
    fun doesNotClusterGiantDigestWithSingleStory() {
        val single = article("1", "Online Khabar", "समस्याग्रस्त सहकारीका साना बचतकर्तालाई ६७ लाख फिर्ता")
        val digest = article(
            "2",
            "Khabarhub",
            "अर्थ समाचार : भन्सार सुधार्ने प्रतिवद्धता, समस्याग्रस्त सहकारीका साना बचतकर्ताको ६७ लाख फिर्ता, बाढीपीडितलाई राहत, लघुवित्तमा ऋण नियम परिवर्तन, सुनको भाउ घट्यो, शेयर बजार उकालो, नयाँ बजेट तयारी"
        )

        val clusters = StoryClusterer.cluster(listOf(single, digest))
        assertEquals(2, clusters.size)
    }

    @Test
    fun emptyInputReturnsEmptyList() {
        assertTrue(StoryClusterer.cluster(emptyList()).isEmpty())
    }
}
