package com.kshitiz.samachar24

import com.kshitiz.samachar24.util.NepaliDateConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NepaliDateConverterTest {

    @Test
    fun convertsDigitsToNepali() {
        assertEquals("२०८३", NepaliDateConverter.toNepaliDigits(2083))
        assertEquals("१५", NepaliDateConverter.toNepaliDigits(15))
        assertEquals("०", NepaliDateConverter.toNepaliDigits(0))
    }

    @Test
    fun returnsNonEmptyBsDateForToday() {
        val todayBs = NepaliDateConverter.getTodayBsString()
        assertTrue("Expected formatted BS date, got '$todayBs'", todayBs.contains(",") && todayBs.isNotBlank())
    }
}
