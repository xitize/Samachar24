package com.kshitiz.samachar24.data.repository

import com.kshitiz.samachar24.util.NepaliDateConverter
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

/**
 * Publication dates of outlets whose feeds have none. Results are in Nepal time:
 * `2027-01-01T20:06:54+05:45`, or `2027-01-01` if the outlet only gives the day.
 */
object ArticleDates {
    private const val NAYA_PATRIKA = "nayapatrikadaily.com"
    private const val NEPAL_KHABAR = "nepalkhabar.com"

    /** Groups 1 and 2 of [regex] are the day and the month, or the other way round; 3 is the year, 4 the time. */
    private class PageDate(val regex: Regex, val monthFirst: Boolean = false)

    /** Pages also show today's date and the dates of other stories, so each pattern starts at the article's own. */
    private val pageDates = mapOf(
        // पुष १७, २०८३ शुक्रबार २०:०६:५४ मा प्रकाशित
        "ukeraa.com" to PageDate(
            Regex(
                """detail__para-date">(?:\s|<[^>]*>)*([\u0900-\u097F]+)\s+([०-९]+),\s*([०-९]{4})""" +
                    """(?:\s+[\u0900-\u097F]+\s+([०-९]{1,2}:[०-९]{2}:[०-९]{2})\s)?"""
            ),
            monthFirst = true
        ),
        // शुक्रबार, १७ पुष, २०८३
        NAYA_PATRIKA to PageDate(
            Regex("""news-detail-time-text">\s*[\u0900-\u097F]+,\s*([०-९]+)\s+([\u0900-\u097F]+),\s*([०-९]{4})""")
        ),
        "abhiyandaily.com" to PageDate(
            Regex("""ph-clock"></i>(?:\s|<[^>]*>)*[\u0900-\u097F]+,\s*([०-९]+)\s+([\u0900-\u097F]+),\s*([०-९]{4})""")
        )
    )

    /** Nepal Khabar ends its addresses with the time in UTC, such as `295306-2027-1-1-15-10-28`. */
    private val dateInAddress = Regex("""-(20\d{2})-(\d{1,2})-(\d{1,2})-(\d{1,2})-(\d{1,2})-(\d{1,2})/?$""")

    fun isOnPage(link: String): Boolean = outlet(link) in pageDates

    fun fromLink(link: String): String? {
        if (outlet(link) != NEPAL_KHABAR) return null
        val parts = dateInAddress.find(link)?.groupValues?.drop(1)?.map { it.toInt() } ?: return null
        val (year, month, day, hour, minute) = parts
        if (month !in 1..12 || day !in 1..31 || hour > 23 || minute > 59 || parts[5] > 59) return null
        return String.format(Locale.ROOT, "%04d-%02d-%02dT%02d:%02d:%02dZ", year, month, day, hour, minute, parts[5])
    }

    fun fromPage(html: String, link: String): String? {
        val pattern = pageDates[outlet(link)] ?: return null
        val groups = pattern.regex.find(html)?.groupValues ?: return null
        val (day, month) = if (pattern.monthFirst) groups[2] to groups[1] else groups[1] to groups[2]
        val date = NepaliDateConverter.toAdDate(groups[3], month, day) ?: return null
        val time = groups.getOrNull(4).orEmpty()
        if (time.isEmpty()) return date
        return "${date}T${NepaliDateConverter.toLatinDigits(time).padStart(8, '0')}+05:45"
    }

    /** Naya Patrika's feed links to another site, where its articles don't exist. */
    fun repairLink(feedUrl: String, link: String): String {
        if (outlet(feedUrl) != NAYA_PATRIKA) return link
        val url = link.toHttpUrlOrNull()?.takeIf { it.outlet() == "janaaastha.com" } ?: return link
        return url.newBuilder().scheme("https").host("www.$NAYA_PATRIKA").build().toString()
    }

    private fun outlet(link: String): String? = link.toHttpUrlOrNull()?.outlet()

    private fun HttpUrl.outlet(): String = host.removePrefix("www.")
}
