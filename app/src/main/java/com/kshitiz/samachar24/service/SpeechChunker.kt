package com.kshitiz.samachar24.service

/** Splits article text into pieces that Android's speech engine accepts (it rejects long input). */
internal object SpeechChunker {
    const val MAX_CHUNK_LENGTH = 1000

    private val sentenceBreak = Regex("(?<=[.।!?])\\s+|\\n+")

    fun split(text: String, maxLength: Int = MAX_CHUNK_LENGTH): List<String> {
        val chunks = mutableListOf<String>()
        val current = StringBuilder()

        fun flush() {
            if (current.isNotEmpty()) chunks.add(current.toString())
            current.clear()
        }

        text.split(sentenceBreak)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .flatMap { splitLongSentence(it, maxLength) }
            .forEach { piece ->
                if (current.isNotEmpty() && current.length + 1 + piece.length > maxLength) flush()
                if (current.isNotEmpty()) current.append(' ')
                current.append(piece)
            }
        flush()
        return chunks
    }

    private fun splitLongSentence(sentence: String, maxLength: Int): List<String> {
        val pieces = mutableListOf<String>()
        var rest = sentence
        while (rest.length > maxLength) {
            val cut = rest.lastIndexOf(' ', maxLength).takeIf { it > 0 } ?: maxLength
            pieces.add(rest.substring(0, cut).trim())
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty()) pieces.add(rest)
        return pieces
    }
}
