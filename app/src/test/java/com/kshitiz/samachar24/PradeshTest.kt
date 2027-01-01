package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.util.Pradesh
import com.kshitiz.samachar24.util.Pradesh.BAGMATI
import com.kshitiz.samachar24.util.Pradesh.GANDAKI
import com.kshitiz.samachar24.util.Pradesh.KARNALI
import com.kshitiz.samachar24.util.Pradesh.KOSHI
import com.kshitiz.samachar24.util.Pradesh.LUMBINI
import com.kshitiz.samachar24.util.Pradesh.MADHESH
import com.kshitiz.samachar24.util.Pradesh.SUDURPASHCHIM
import com.prof18.rssparser.model.RssItem
import org.junit.Assert.assertEquals
import org.junit.Test

class PradeshTest {

    private fun detect(title: String, story: String = ""): Set<Pradesh> = Pradesh.detect(
        NewsItem(id = "1", title = title, rssItem = rssItem(title, story))
    )

    private fun rssItem(title: String, story: String) = RssItem(
        guid = null, title = title, author = null, link = null, pubDate = null, description = story,
        content = null, image = null, audio = null, video = null, sourceName = null, sourceUrl = null,
        categories = emptyList(), itunesItemData = null, commentsUrl = null, youtubeItemData = null,
        rawEnclosure = null
    )

    private fun assertDetects(expected: Pradesh, vararg titles: String) =
        titles.forEach { assertEquals(it, setOf(expected), detect(it)) }

    private fun assertDetectsNone(vararg titles: String) =
        titles.forEach { assertEquals(it, emptySet<Pradesh>(), detect(it)) }

    @Test
    fun ignoresPlaceNamesInsideOtherWords() {
        assertDetectsNone("Flood danger rises", "Banker arrested", "दोबारा निर्वाचन हुने")
    }

    @Test
    fun matchesWholeWords() {
        assertDetects(LUMBINI, "Bus accident in Dang, two injured")
        assertDetects(MADHESH, "बारा: कारखानामा आगलागी")
        assertDetects(KOSHI, "प्रदेश १ को बजेट")
    }

    @Test
    fun matchesPlaceNamesWithNepaliSuffixes() {
        assertDetects(GANDAKI, "पोखरामा पर्यटक बढे")
        assertDetects(BAGMATI, "काठमाडौँबाट उडान")
        assertDetects(MADHESH, "जनकपुरवासीलाई राहत")
        assertDetects(KARNALI, "सुर्खेतसम्मको सडक")
    }

    @Test
    fun matchesTownsAndLandmarks() {
        assertDetects(KOSHI, "बिर्तामोडमा आगलागी", "Flights to Lukla resume")
        assertDetects(MADHESH, "राजविराजमा प्रदर्शन", "लहानका किसान")
        assertDetects(BAGMATI, "मुग्लिङ-नारायणगढ सडकमा ट्रकको ठक्कर", "पनौतीमा टिपर दुर्घटना")
        assertDetects(GANDAKI, "फेवातालमा डुबेर मृत्यु", "जोमसोममा हिमपात")
        assertDetects(LUMBINI, "घोराहीमा बस दुर्घटना", "तम्घास बजार")
        assertDetects(KARNALI, "सिमकोटमा खाद्यान्न अभाव", "रारामा पर्यटक")
        assertDetects(SUDURPASHCHIM, "टीकापुरमा सभा", "दिपायलमा अस्पताल")
    }

    @Test
    fun matchesSpellingVariants() {
        assertDetects(GANDAKI, "स्यांजामा पहिरो", "स्याङ्जामा पहिरो", "गैंडाकोट", "गैँडाकोट")
        assertDetects(MADHESH, "बीरगंजमा व्यापार", "वीरगञ्जमा व्यापार", "बीरगन्ज")
        assertDetects(KOSHI, "पांचथरमा भेला", "पाँचथरमा भेला")
    }

    @Test
    fun separatesDistrictsSplitBetweenProvinces() {
        assertDetects(LUMBINI, "रुकुम पूर्वमा पहिरो", "पश्चिम नवलपरासीमा धान")
        assertDetects(KARNALI, "रुकुम पश्चिममा भूकम्प")
        assertDetects(GANDAKI, "नवलपरासी पूर्वका किसान")
        assertDetectsNone("रुकुममा भूकम्प")
    }

    @Test
    fun ignoresCompaniesAndTeamsNamedAfterPlaces() {
        assertDetectsNone(
            "मुक्तिनाथ विकास बैंकको लाभांश", "Lumbini Bikas Bank announces dividend",
            "Janakpur Bolts beat Karnali Yaks", "Ford Mustang launched"
        )
        assertDetects(GANDAKI, "पोखराको विकासमा जोड")
    }

    @Test
    fun headlineNamingTwoProvincesBelongsToBoth() {
        assertEquals(setOf(KOSHI, GANDAKI), detect("कोशी र गण्डकीमा वर्षाको सम्भावना"))
    }

    @Test
    fun headlineOutweighsPlacesInTheStory() {
        assertEquals(
            setOf(SUDURPASHCHIM),
            detect("धनगढीमा सडक निर्माण", "काठमाडौंका ठेकेदार र ललितपुरका इन्जिनियर काठमाडौं फर्किए")
        )
    }

    @Test
    fun usesTheTownThatOpensTheStory() {
        assertEquals(setOf(KOSHI), detect("आयात र निर्यात बढ्यो", "झापा : भन्सार कार्यालयका अनुसार"))
    }

    @Test
    fun nationalNewsFiledFromKathmanduHasNoProvince() {
        assertEquals(emptySet<Pradesh>(), detect("सुनको मूल्य बढ्यो", "काठमाडौं : नेपाली बजारमा सुन"))
        assertEquals(emptySet<Pradesh>(), detect("सुनको मूल्य बढ्यो", "१७ पुस, काठमाडौं । नेपाली बजारमा सुन"))
        assertEquals(emptySet<Pradesh>(), detect("Record tourists in 2026", "Kathmandu, January 1 Nepal has recorded its highest"))
        assertEquals(setOf(KARNALI), detect("अस्पताल बन्ने", "काठमाडौं : जुम्लामा नयाँ अस्पताल बन्ने भएको छ"))
    }

    @Test
    fun parbatIsADistrictOnlyInContext() {
        assertEquals(setOf(GANDAKI), detect("गाउँमै रोजगारी", "पर्वत : लप्सी प्रशोधनबाट आम्दानी"))
        assertDetects(GANDAKI, "पर्वतमा जिप दुर्घटना")
        assertDetectsNone("पर्वत आरोहणका नियम फेरिए")
    }

    @Test
    fun placesDeepInTheStoryAreNotEnough() {
        val story = "काठमाडौं : सरकारले नयाँ अध्यक्ष नियुक्त गरेको छ। " + "उनले काम सुरु गरे। ".repeat(20) + "उनी रुपन्देहीका हुन्।"
        assertEquals(emptySet<Pradesh>(), detect("अध्यक्ष नियुक्त", story))
    }
}
