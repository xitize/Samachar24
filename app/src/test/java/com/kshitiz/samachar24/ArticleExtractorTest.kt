package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.repository.ArticleExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArticleExtractorTest {

    private val story = "काठमाडौं : राष्ट्रिय सभाको बैठक आज दिउँसो एक बजे बस्ने भएको छ।"

    private fun extract(vararg paragraphs: String, url: String = "https://example.com/1") =
        ArticleExtractor.extract(paragraphs.joinToString("", "<article>", "</article>") { "<p>$it</p>" }, url)

    @Test
    fun dropsContactLineFromUkeraa() {
        val contact = "उकेरामा प्रकाशित सामाग्रीबारे प्रतिक्रिया, सल्लाह, सुझाव र कुनै सामाग्री भए " +
            "<a href=\"/cdn-cgi/l/email-protection\">[email&#160;protected]</a> मा पठाउनु होला।"
        val published = "पुष १७, २०८३ शुक्रबार ११:०४:०३ मा प्रकाशित"
        assertEquals(story, extract(story, published, contact))
    }

    @Test
    fun dropsLegalNoticesAndPrompts() {
        assertEquals(
            story,
            extract(
                "सूचना विभाग दर्ता नं.: १५०५/०७६-७७ काठमाडौँ",
                "Copyright © 2025 Nepal News. सर्वाधिकार सुरक्षित",
                story,
                "टिप्पणीहरू थप्न कृपया लगइन गर्नुहोस्।",
                "Subscribe to Onlinekhabar English to get notified of exclusive news stories.",
                "Last Updated on January 1, 2027",
                "Follow us on Facebook, Google News, and Viber to get the latest news."
            )
        )
    }

    @Test
    fun readsOnlyTheOpenedStoryFromNagarik() {
        val html = """<main>
            <div class="nag-article-body w-full"><strong>काठमाडौं ।</strong> पहिलो अनुच्छेद<br><br>दोस्रो अनुच्छेद<div>तेस्रो अनुच्छेद</div></div>
            <div class="nag-article-body w-full"><p>$story</p></div></main>"""
        assertEquals(
            "काठमाडौं । पहिलो अनुच्छेद\n\nदोस्रो अनुच्छेद\n\nतेस्रो अनुच्छेद",
            ArticleExtractor.extract(html, "https://nagariknews.com/politics/1.html")
        )
    }

    @Test
    fun missingPageIsNotAStory() {
        assertNull(extract("The page you are looking for doesn't exist or might have been moved."))
    }

    @Test
    fun keepsStoriesThatMentionEmailOrSubscribers() {
        val email = "The bank can be reached at 01-4545424 or via email at info@example.com for details."
        val offer = "Google is rolling out the model to subscribers through its app and AI Mode in Search."
        val nepali = "मन्त्रालयले इमेलमार्फत प्रतिक्रिया र सुझाव माग गरेको जानकारी दिएको छ।"
        assertEquals(listOf(email, offer, nepali).joinToString("\n\n"), extract(email, offer, nepali))
    }

    @Test
    fun cleansArticlesStoredByOlderVersions() {
        val stored = "$story\n\nसामाग्री भए [email protected] मा पठाउनु होला।"
        assertEquals(story, ArticleExtractor.removeBoilerplate(stored))
    }

    @Test
    fun dropsFeedFooter() {
        assertEquals(
            "The dividend […]",
            ArticleExtractor.removeFeedFooter("The dividend […] The post Firm pays dividend appeared first on OnlineKhabar English News .")
        )
        assertEquals("The post office reopened.", ArticleExtractor.removeFeedFooter("The post office reopened."))
    }
}
