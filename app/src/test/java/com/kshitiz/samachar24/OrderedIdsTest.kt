package com.kshitiz.samachar24

import com.kshitiz.samachar24.util.SharedPrefManager
import org.junit.Assert.assertEquals
import org.junit.Test

class OrderedIdsTest {

    @Test
    fun dropsOldestIdsFirst() {
        assertEquals(listOf("c", "d"), SharedPrefManager.appendBounded(listOf("a", "b", "c"), listOf("d"), 2))
    }

    @Test
    fun readingAgainMakesAnIdNewest() {
        assertEquals(listOf("b", "a"), SharedPrefManager.appendBounded(listOf("a", "b"), listOf("a"), 5))
    }
}
