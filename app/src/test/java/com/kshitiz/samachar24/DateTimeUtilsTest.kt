package com.kshitiz.samachar24

import com.kshitiz.samachar24.util.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DateTimeUtilsTest {

    @Test
    fun parsesRfc822Date() {
        val ms = DateTimeUtils.getTimeFromRssDate("Wed, 30 Dec 2026 17:00:00 +0000")
        assertTrue("Expected positive epoch millis, got $ms", ms > 1_700_000_000_000L)
    }

    @Test
    fun parsesRfc822WithNamedTimezone() {
        val ms = DateTimeUtils.getTimeFromRssDate("Wed, 30 Dec 2026 17:00:00 GMT")
        assertTrue("Expected positive epoch millis, got $ms", ms > 1_700_000_000_000L)
    }

    @Test
    fun parsesIso8601Date() {
        val ms = DateTimeUtils.getTimeFromRssDate("2026-12-30T17:00:00Z")
        assertTrue("Expected positive epoch millis, got $ms", ms > 1_700_000_000_000L)
    }

    @Test
    fun returnsZeroForInvalidOrBlankDate() {
        assertEquals(0L, DateTimeUtils.getTimeFromRssDate(""))
        assertEquals(0L, DateTimeUtils.getTimeFromRssDate("   "))
        assertEquals(0L, DateTimeUtils.getTimeFromRssDate("not-a-date"))
    }
}
