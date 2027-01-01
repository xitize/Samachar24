package com.kshitiz.samachar24.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechChunkerTest {

    private fun String.withoutSpaces() = filterNot { it.isWhitespace() }

    @Test
    fun longArticleIsSplitWithoutLosingText() {
        val article = "यो एउटा परीक्षण वाक्य हो। ".repeat(600)
        val chunks = SpeechChunker.split(article)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= SpeechChunker.MAX_CHUNK_LENGTH && it.endsWith("।") })
        assertEquals(article.withoutSpaces(), chunks.joinToString("").withoutSpaces())
    }

    @Test
    fun textWithoutSentenceBreaksIsStillSplit() {
        val words = "word ".repeat(50).trim()
        val chunks = SpeechChunker.split(words, maxLength = 20)
        assertTrue(chunks.all { it.length <= 20 })
        assertEquals(words, chunks.joinToString(" "))

        val unbroken = "a".repeat(45)
        assertEquals(listOf(20, 20, 5), SpeechChunker.split(unbroken, maxLength = 20).map { it.length })
    }

    @Test
    fun blankTextHasNothingToRead() {
        assertTrue(SpeechChunker.split(" \n ").isEmpty())
    }
}
