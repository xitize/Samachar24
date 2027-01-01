package com.kshitiz.samachar24.util

import org.jsoup.Jsoup

/** Finds the picture an article page offers for link previews. */
internal object PreviewPicture {

    private val placeholder = Regex("logo|default|placeholder|no-?image|favicon", RegexOption.IGNORE_CASE)

    fun find(html: String, pageUrl: String): String? {
        val page = Jsoup.parse(html, pageUrl)
        return page.select("meta[property=og:image], meta[name=og:image], meta[name=twitter:image], meta[property=twitter:image]")
            .asSequence()
            .filter { it.attr("content").isNotBlank() }
            .map { it.absUrl("content").replaceFirst("http://", "https://") } // the app only loads secure pictures
            .firstOrNull { it.startsWith("https://") && !placeholder.containsMatchIn(it.substringAfterLast('/')) }
    }
}
