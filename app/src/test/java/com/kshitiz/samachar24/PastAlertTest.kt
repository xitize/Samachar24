package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.model.PastAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PastAlertTest {

    @Test
    fun keepsIdsThatHoldTheSeparator() {
        val alert = PastAlert(1798861000000L, 7, "https://example.com/?a=1|2")
        assertEquals(alert, PastAlert.decode(alert.encode()))
    }

    @Test
    fun skipsDamagedLines() {
        listOf("", "x|3|id", "1|x|id", "1|3", "1|3|").forEach { assertNull(it, PastAlert.decode(it)) }
    }
}
