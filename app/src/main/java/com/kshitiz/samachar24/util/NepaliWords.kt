package com.kshitiz.samachar24.util

/** Splits Nepali and English text into words that can be compared whatever spelling or case ending they use. */
internal object NepaliWords {

    private val word = Regex("[\\p{L}\\p{M}\\p{N}]+")
    private val htmlTag = Regex("<[^>]*>")
    private val joiners = Regex("[\\u200B-\\u200D\\uFEFF]")

    fun split(text: String): List<String> = word.findAll(normalize(text)).map { it.value }.toList()

    fun plain(html: String?): String =
        html.orEmpty().replace(htmlTag, " ").replace("&nbsp;", " ").trim()

    /** Each form of the word with one more suffix removed: "जनकपुरवासीलाई" gives "जनकपुरवासी", "जनकपुर". */
    fun withoutSuffixes(word: String, suffixes: List<String>): Sequence<String> = generateSequence(word) { current ->
        suffixes.firstOrNull { current.length > it.length + 1 && current.endsWith(it) }
            ?.let { current.dropLast(it.length) }
    }.drop(1)

    /** Folds spellings that outlets use interchangeably, such as ङ्ग/ंग, ञ्ज/न्ज/ंज, ी/ि and व/ब. */
    fun normalize(text: String): String = text.lowercase()
        .replace(joiners, "")
        .replace("ाै", "ौ")
        .replace("ङ्", "ं").replace("ञ्", "ं").replace("ण्", "ं").replace("न्", "ं")
        .replace('ँ', 'ं').replace('ी', 'ि').replace('ू', 'ु').replace('व', 'ब')
        .replace('श', 'स').replace('ष', 'स')
}
