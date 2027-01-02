package com.kshitiz.samachar24.data.repository

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/** Finds the story text in an outlet's article page. */
object ArticleExtractor {

    private const val MAX_LENGTH = 15000

    /** Contact details, legal notices and prompts that outlets put among the story's paragraphs. */
    private val boilerplate = listOf(
        // Jsoup reads addresses hidden by Cloudflare as "[email protected]"
        "\\[email.protected]",
        "[\\w.+-]+@[\\w-]+\\.[\\w.]+.*(?:पठाउनु|पठाउन सक्नु)",
        "^(?:e-?mail us|contact us|write to us|इमेल|ईमेल|ठेगाना|फोन)\\s*(?:at\\b|[:：])",
        "^सूचना विभाग दर्ता",
        "[०-९]:[०-९]{2} मा प्रकाशित$",
        "^(?:copyright|©)",
        "all rights reserved",
        "सर्वाधिकार सुरक्षित",
        "सब्स्क्राइब गर्न",
        "^subscribe to\\b",
        "^last updated on\\b",
        "^follow us on facebook\\b",
        "^welcome back to\\b",
        "^टिप्पणी.*लगइन गर्नु",
        "^अहिलेसम्म कुनै प्रतिक्रिया छैन",
        "^the page you are looking for",
        "^what we do is costly",
        "^ignorance isn.t always bliss"
    ).map { Regex(it, RegexOption.IGNORE_CASE) }

    /** Longer paragraphs are part of the story, even if they quote an address. */
    private const val MAX_BOILERPLATE_LENGTH = 400

    /** WordPress adds this to the end of feed text. */
    private val feedFooter = Regex("\\s*The post .{1,400}? appeared first on .{1,200}$", RegexOption.DOT_MATCHES_ALL)

    /** Also used on stored articles, which older versions saved with these lines included. */
    fun removeBoilerplate(text: String): String = text.split("\n\n")
        .filterNot { paragraph ->
            paragraph.length <= MAX_BOILERPLATE_LENGTH && boilerplate.any { it.containsMatchIn(paragraph.trim()) }
        }
        .joinToString("\n\n")

    fun removeFeedFooter(text: String): String = text.replace(feedFooter, "")

    /** Returns null if the page has no readable story text. */
    fun extract(html: String, url: String): String? {
        val doc = Jsoup.parse(html, url)
        doc.select(
            "script, style, nav, header, footer, aside, form, iframe, noscript, " +
                ".ads, .advertisement, .ad-box, .share, .social-share, .related, " +
                ".related-news, .comments, .comment-section, .breadcrumb, .tags, " +
                ".ok-post-meta, .ok-share, .newsletter, figure figcaption, " +
                // Links to other stories, Farsight's menu and Ukeraa's contact line
                ".related-posts, .sp-related, .news-secondary, .mobile-drawer, .detail__less-imp"
        ).remove()

        // Nagarik's page goes on with other stories, and separates paragraphs with line breaks
        doc.selectFirst(".nag-article-body")?.let { return lines(it) }

        // Site-specific selectors for top Nepali news outlets
        val lowerUrl = url.lowercase()
        val siteSelector = when {
            "onlinekhabar.com" in lowerUrl -> ".ok18-single-post-content-wrap, .entry-content"
            "setopati.com" in lowerUrl -> ".editor-box, .detail-box"
            "ratopati.com" in lowerUrl -> ".the-content, .content-area"
            "kathmandupost.com" in lowerUrl -> ".story-section, section.story-section"
            "annapurnapost.com" in lowerUrl -> ".news__details, .detail-content"
            "nagariknetwork.com" in lowerUrl -> ".ok-news-post-hour, article .content, .news-content"
            "baahrakhari.com" in lowerUrl -> ".description, .detail-content"
            "bbc.com/nepali" in lowerUrl -> "main article, [role='main']"
            "khabarhub.com" in lowerUrl -> ".detail-entry, .entry-content"
            "lokaantar.com" in lowerUrl -> ".details-content, .entry-content"
            else -> null
        }

        val container = (siteSelector?.let { doc.selectFirst(it) })
            ?: doc.selectFirst("article, .entry-content, .post-content, .article-content, .news-details, .detail-box, main")
            ?: doc.body()

        var paragraphs = container.select("p")
            .map { it.text().trim() }
            .filter { it.length >= 30 }
            .distinct()

        // Fallback readability heuristic if <p> tags yield too few lines
        if (paragraphs.isEmpty()) {
            val textNodes = container.select("div, section, article")
                .map { elem ->
                    val linkLength = elem.select("a").text().length
                    val totalText = elem.ownText().trim()
                    val textLength = totalText.length
                    if (textLength >= 40 && (linkLength.toDouble() / textLength.toDouble()) < 0.4) {
                        totalText
                    } else ""
                }
                .filter { it.isNotBlank() }
                .distinct()
            paragraphs = textNodes
        }

        return toStory(paragraphs)
    }

    /** Reads text that is split by line breaks and nested blocks rather than paragraphs. */
    private fun lines(container: Element): String? {
        container.select("br, p, div").forEach { it.before("\n").after("\n") }
        return toStory(container.wholeText().lines().map { it.replace('\u00A0', ' ').trim() }.filter { it.isNotEmpty() })
    }

    private fun toStory(paragraphs: List<String>): String? =
        removeBoilerplate(paragraphs.joinToString("\n\n")).take(MAX_LENGTH).ifBlank { null }
}
