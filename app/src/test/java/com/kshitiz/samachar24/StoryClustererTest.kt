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
        image: String? = "https://example.com/img.jpg",
        content: String? = null
    ): NewsItem {
        return NewsItem(
            id = id,
            source = source,
            publishedAt = pubDateMs,
            title = title,
            imageUrl = image.orEmpty(),
            fullContent = content,
            rssItem = RssItem(
                guid = id,
                title = title,
                author = null,
                link = "https://example.com/$id",
                pubDate = "Wed, 15 Nov 2023 10:00:00 +0545",
                description = "Summary for $id",
                content = content,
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
    fun prefersArticleWithLongerContentAsLead() {
        val shortNews = article("1", "Online Khabar", "त्रिभुवन विमानस्थलमा उडान प्रभावित", content = "छोटो विवरण")
        val detailedNews = article(
            "2",
            "Setopati",
            "त्रिभुवन विमानस्थलमा उडान प्रभावित भयो",
            content = "त्रिभुवन अन्तर्राष्ट्रिय विमानस्थलमा बाक्लो कुहिरोका कारण आज बिहानैदेखि आन्तरिक तथा अन्तर्राष्ट्रिय उडानहरू प्रभावित भएका छन्। मौसम सुधार नभएसम्म उडान तालिका प्रभावित रहनेछ।"
        )

        val clusters = StoryClusterer.cluster(listOf(shortNews, detailedNews))
        assertEquals(1, clusters.size)
        assertEquals("Setopati", clusters.first().lead.source)
    }

    @Test
    fun borrowsImageFromClusterMemberIfLeadLacksImage() {
        val detailedNoImage = article(
            "1",
            "Naya Patrika",
            "काठमाडौँमा नयाँ चक्रपथ निर्माण सुरु",
            image = null,
            content = "काठमाडौँ उपत्यकामा बढ्दो सवारी चापलाई व्यवस्थापन गर्न नयाँ चक्रपथ निर्माण कार्य तीव्र पारिएको छ।"
        )
        val shortWithImage = article(
            "2",
            "Online Khabar",
            "काठमाडौँमा नयाँ चक्रपथ निर्माण सुरु",
            image = "https://example.com/ringroad.jpg"
        )

        val clusters = StoryClusterer.cluster(listOf(detailedNoImage, shortWithImage))
        assertEquals(1, clusters.size)
        val lead = clusters.first().lead
        assertEquals("Naya Patrika", lead.source)
        assertEquals("https://example.com/ringroad.jpg", lead.imageUrl)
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
    fun doesNotClusterUnrelatedNewsSharingGenericWords() {
        val news1 = article("1", "Online Khabar", "नेपाल प्रहरीद्वारा सुनसरीमा लागुऔषधसहित एक जना पक्राउ")
        val news2 = article("2", "Naya Patrika", "नेपाल प्रहरीका प्रहरी नायब महानिरीक्षकको सरुवा भयो")

        val clusters = StoryClusterer.cluster(listOf(news1, news2))
        assertEquals(2, clusters.size)
    }

    @Test
    fun deduplicatesMultipleArticlesFromSameSourceOnSameStory() {
        val initialReport = article("1", "Online Khabar", "पोखरामा बस दुर्घटना, ५ जना घाइते", content = "छोटो विवरण")
        val updatedReport = article("2", "Online Khabar", "पोखरा bus दुर्घटना अपडेट: ५ जना घाइते, २ को अवस्था गम्भीर", content = "विस्तृत विवरणसहित")

        val clusters = StoryClusterer.cluster(listOf(initialReport, updatedReport))
        assertEquals(1, clusters.size)
        assertEquals(1, clusters.first().totalSourceCount)
        assertEquals("2", clusters.first().lead.id) // detailed update selected as lead
    }

    @Test
    fun clustersGoldAndMarketNewsFromDifferentOutletsWithSynonyms() {
        val news1 = article("1", "Online Khabar", "सुनको मूल्य तोलामा रु २००० ले बढ्यो")
        val news2 = article("2", "Naya Patrika", "आज सुनचाँदीको भाउ उकालो, तोलामा कति?")
        val news3 = article("3", "Annapurna Post", "छापावाल सुनको भाउ प्रतितोला १ लाख ६० हजार पुग्यो")

        val clusters = StoryClusterer.cluster(listOf(news1, news2, news3))
        assertEquals(1, clusters.size)
        assertEquals(3, clusters.first().totalSourceCount)
    }

    @Test
    fun keepsEnglishAndNepaliGoldNewsInSeparateClusters() {
        val nepaliGold = article("1", "Online Khabar", "सुनको मूल्य तोलामा रु २००० ले बढ्यो")
        val englishGold = article("2", "Online Khabar EN", "Gold price up by Rs 2,000 per tola")

        val clusters = StoryClusterer.cluster(listOf(nepaliGold, englishGold))
        assertEquals(2, clusters.size)
    }

    @Test
    fun clustersEnglishGoldNewsFromDifferentOutlets() {
        val news1 = article("1", "Online Khabar EN", "Gold price up by Rs 2,000 per tola, silver by Rs 75")
        val news2 = article("2", "Khabarhub EN", "Gold and silver prices rise in Nepali market")

        val clusters = StoryClusterer.cluster(listOf(news1, news2))
        assertEquals(1, clusters.size)
        assertEquals(2, clusters.first().totalSourceCount)
    }

    @Test
    fun emptyInputReturnsEmptyList() {
        assertTrue(StoryClusterer.cluster(emptyList()).isEmpty())
    }
}
