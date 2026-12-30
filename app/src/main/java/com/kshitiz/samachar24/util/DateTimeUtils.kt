package com.kshitiz.samachar24.util

import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateTimeUtils {

    private val datePatterns = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, dd MMM yyyy HH:mm Z",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd HH:mm:ss"
    )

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
        return parseRssDate(pubDate)?.time ?: 0L
    }

    fun getRelativeTime(pubDate: String): String {
        val date = parseRssDate(pubDate) ?: return pubDate.substringBefore(" ")
        return DateUtils.getRelativeTimeSpanString(
            date.time,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        ).toString()
    }
}