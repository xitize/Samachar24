package com.kshitiz.samachar24.data.model

/** A breaking news alert that was shown, stored as one line of text. */
data class PastAlert(val shownAtMs: Long, val sourceCount: Int, val articleId: String) {

    fun encode(): String = "$shownAtMs|$sourceCount|$articleId"

    companion object {
        /** The ID comes last because it can hold any character. */
        fun decode(line: String): PastAlert? {
            val parts = line.split("|", limit = 3)
            return PastAlert(
                shownAtMs = parts[0].toLongOrNull() ?: return null,
                sourceCount = parts.getOrNull(1)?.toIntOrNull() ?: return null,
                articleId = parts.getOrNull(2)?.takeIf { it.isNotEmpty() } ?: return null
            )
        }
    }
}
