package com.kshitiz.samachar24.util

import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateTimeUtils {
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    private val datePatterns = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, dd MMM yyyy HH:mm Z",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd HH:mm:ss"
    )

    /** What [com.kshitiz.samachar24.data.repository.ArticleDates] gives when an outlet only shows the day. */
    private val dayOnly = Regex("""\d{4}-\d{2}-\d{2}""")
    private val nepalTime: TimeZone = TimeZone.getTimeZone("Asia/Kathmandu")

    // SimpleDateFormat is not thread-safe; keep one list of formatters per thread.
    private val threadLocalFormatters = object : ThreadLocal<List<SimpleDateFormat>>() {
        override fun initialValue(): List<SimpleDateFormat> {
            return datePatterns.map { pattern ->
                SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    isLenient = true
                    if (pattern.endsWith("'Z'")) {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                }
            }
        }
    }

    private fun parseRssDate(pubDate: String): Date? {
        val trimmed = pubDate.trim()
        if (trimmed.isEmpty()) return null
        val formatters = threadLocalFormatters.get() ?: return null
        for (formatter in formatters) {
            try {
                val parsed = formatter.parse(trimmed)
                if (parsed != null) return parsed
            } catch (_: Exception) {
                // Try next format
            }
        }
        return null
    }

    /**
     * Parses an RSS/ISO date string.
     * @return The time in milliseconds since the epoch, or 0L on failure.
     */
    fun getTimeFromRssDate(pubDate: String): Long {
        return dayWithoutTime(pubDate.trim()) ?: parseRssDate(pubDate)?.time ?: 0L
    }

    /** The start of the day in Nepal if [pubDate] has no time of day, otherwise null. */
    fun dayWithoutTime(pubDate: String): Long? {
        if (!dayOnly.matches(pubDate)) return null
        return SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply { timeZone = nepalTime }.parse(pubDate)?.time
    }

    private fun daysAgoInNepal(dayStartMs: Long): Long =
        ((System.currentTimeMillis() - dayStartMs).coerceAtLeast(0L)) / DAY_MS

    fun getRelativeTime(pubDate: String): String {
        dayWithoutTime(pubDate)?.let { dayStart ->
            // Noon stays on the same day in the time zones where the app is mostly used
            return DateUtils.getRelativeTimeSpanString(
                dayStart + DAY_MS / 2,
                System.currentTimeMillis(),
                DateUtils.DAY_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE
            ).toString()
        }
        val date = parseRssDate(pubDate) ?: return pubDate.substringBefore(" ")
        return DateUtils.getRelativeTimeSpanString(
            date.time,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        ).toString()
    }

    fun getRelativeTime(pubDate: String, useNepali: Boolean): String {
        if (!useNepali) return getRelativeTime(pubDate)
        dayWithoutTime(pubDate)?.let { dayStart ->
            return when (val days = daysAgoInNepal(dayStart)) {
                0L -> "आज"
                1L -> "हिजो"
                in 2L..6L -> "${toNepaliDigits(days)} दिन अघि"
                else -> getRelativeTime(pubDate)
            }
        }
        val date = parseRssDate(pubDate) ?: return pubDate.substringBefore(" ")
        val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1L -> "भर्खरै"
            minutes < 60L -> "${toNepaliDigits(minutes)} मिनेट अघि"
            hours < 24L -> "${toNepaliDigits(hours)} घण्टा अघि"
            days < 7L -> "${toNepaliDigits(days)} दिन अघि"
            else -> getRelativeTime(pubDate)
        }
    }

    private fun toNepaliDigits(value: Long): String {
        val nepaliDigits = charArrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')
        return value.toString().map { ch ->
            if (ch in '0'..'9') nepaliDigits[ch - '0'] else ch
        }.joinToString("")
    }
}