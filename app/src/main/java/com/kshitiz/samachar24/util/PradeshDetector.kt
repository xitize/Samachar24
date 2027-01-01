package com.kshitiz.samachar24.util

import com.kshitiz.samachar24.data.local.entity.NewsItem
import java.util.concurrent.ConcurrentHashMap

/** Works out which provinces a story is about from the places it names. */
internal object PradeshDetector {

    private const val TITLE_WEIGHT = 6
    private const val DATELINE_WEIGHT = 4
    private const val LEAD_WEIGHT = 2
    private const val BODY_WEIGHT = 1

    /** More than [BODY_WEIGHT], so places named only deep in the story aren't enough. */
    private const val MIN_SCORE = 2

    private const val LEAD_LENGTH = 250
    private const val BODY_LENGTH = 3000

    /** The town that opens a story. */
    private val datelines = listOf(
        // "Kathmandu, January 1 ..." and "By Our Correspondent, Makawanpur, Jan,1: ..."
        Regex(
            "^[^.:।]{2,60}?,\\s*(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\.?,?\\s*\\d{1,2}\\b",
            RegexOption.IGNORE_CASE
        ),
        // "1st January 2027, Kathmandu ..."
        Regex("^\\d{1,2}(?:st|nd|rd|th)?\\s+[a-z]+\\s+\\d{4},\\s*[a-z]+", RegexOption.IGNORE_CASE),
        // "झापा : ...", "काठमाडौं – ..." and "१७ पुस, काठमाडौं । ..."
        Regex("^.{2,45}?(?=\\s*(?:[:।–—]|\\s-|/))")
    )
    private val word = Regex("[\\p{L}\\p{M}\\p{N}]+")
    private val htmlTag = Regex("<[^>]*>")
    private val joiners = Regex("[\\u200B-\\u200D\\uFEFF]")

    // Case endings and similar suffixes that attach directly to Nepali place names
    private val placeSuffixes = listOf(
        "स्थित", "सम्म", "देखि", "बाट", "लाई", "सँग", "सँगै", "सित", "तर्फ", "तिर", "भित्र", "बाहिर",
        "भन्दा", "द्वारा", "हरू", "वासी", "ली", "को", "का", "की", "कै", "मा", "मै", "ले", "नै", "लगायत", "लगायतका"
    ).map(::normalize).distinct().sortedByDescending { it.length }

    /** A place name before one of these is a company, newspaper or cricket team. */
    private val organisationWords = listOf(
        "bank", "insurance", "finance", "cement", "post", "capital", "laghubitta", "hydropower",
        "kings", "bolts", "gorkhas", "gurkhas", "avengers", "rhinos", "lions", "yaks", "royals",
        "बैंक", "बैङ्क", "इन्स्योरेन्स", "इन्सोरेन्स", "फाइनान्स", "सिमेन्ट", "पोस्ट", "क्यापिटल",
        "लघुवित्त", "हाइड्रोपावर", "किङ्स", "बोल्ट्स", "गोर्खाज", "गुर्खाज", "एभेन्जर्स", "राइनोज",
        "लायन्स", "याक्स", "रोयल्स"
    ).map(::normalize).toSet()

    /** Comes before "bank" in company names, as in "मुक्तिनाथ विकास बैंक". */
    private val developmentWords = setOf("bikas", normalize("विकास"))

    /** Words that make the name after them something else, like a Ford Mustang. */
    private val wordsBefore = setOf("ford", normalize("फोर्ड"))

    private val places: Map<String, Pradesh> by lazy {
        buildMap {
            Pradesh.entries.forEach { pradesh ->
                pradesh.keywords.forEach { name -> put(words(name).joinToString(" "), pradesh) }
            }
        }
    }
    private val longestName by lazy { places.keys.maxOf { it.count { char -> char == ' ' } + 1 } }

    /** Everything that can change the result for an article. Its full text is added when it's first opened. */
    private data class CacheKey(val id: String, val title: String, val description: String?, val fullTextLength: Int)

    private const val MAX_CACHED = 5000
    private val cache = ConcurrentHashMap<CacheKey, Set<Pradesh>>()

    /** Remembers results, since the feed is filtered again on every change. */
    fun detect(item: NewsItem): Set<Pradesh> {
        val key = CacheKey(item.id, item.title, item.rssItem?.description, item.fullContent?.length ?: 0)
        cache[key]?.let { return it }
        if (cache.size >= MAX_CACHED) cache.clear()
        return findProvinces(item).also { cache[key] = it }
    }

    private fun findProvinces(item: NewsItem): Set<Pradesh> {
        val inTitle = findPlaces(item.title)
        // A headline that names two provinces belongs to both
        if (inTitle.isNotEmpty() && inTitle.toSet().size > 1) return inTitle.toSet()

        val rss = item.rssItem
        val story = plain(rss?.description?.takeIf { it.isNotBlank() } ?: rss?.content ?: item.fullContent)
        val town = datelines.firstNotNullOfOrNull { it.find(story)?.value }.orEmpty()
        val datelinePlaces = findPlaces(town) + if (isParbat(town)) listOf(Pradesh.GANDAKI) else emptyList()
        // Newsrooms file national news from Kathmandu, so that dateline says nothing about the story
        val localDateline = datelinePlaces.filter { it != Pradesh.BAGMATI || !isKathmandu(town) }
        val lead = story.drop(town.length).take(LEAD_LENGTH)
        val body = plain(item.fullContent ?: rss?.content).drop(town.length + LEAD_LENGTH).take(BODY_LENGTH)

        val scores = mutableMapOf<Pradesh, Int>()
        fun add(found: List<Pradesh>, weight: Int) = found.forEach { scores[it] = (scores[it] ?: 0) + weight }
        add(inTitle, TITLE_WEIGHT)
        add(localDateline, DATELINE_WEIGHT)
        add(findPlaces(lead), LEAD_WEIGHT)
        add(findPlaces(rss?.categories.orEmpty().joinToString(" , ")), LEAD_WEIGHT)
        // Long stories mention many places, so the body only settles close calls
        add(findPlaces(body).distinct(), BODY_WEIGHT)

        // The map keeps the order found, so a tie goes to the place named first
        val best = scores.maxByOrNull { it.value } ?: return emptySet()
        return if (best.value >= MIN_SCORE) setOf(best.key) else emptySet()
    }

    private fun isKathmandu(town: String): Boolean =
        words(town).any { it == "kathmandu" || it.startsWith(normalize("काठमा")) }

    /** Elsewhere पर्वत usually means a mountain, but as a dateline it is the district. */
    private fun isParbat(town: String): Boolean =
        words(town).any { it == "parbat" || it == normalize("पर्वत") }

    private fun plain(html: String?): String =
        html.orEmpty().replace(htmlTag, " ").replace("&nbsp;", " ").trim()

    private fun findPlaces(text: String): List<Pradesh> {
        val words = words(text)
        val found = mutableListOf<Pradesh>()
        var index = 0
        while (index < words.size) {
            var matchedWords = 0
            for (length in minOf(longestName, words.size - index) downTo 1) {
                val pradesh = placeNamed(words.subList(index, index + length)) ?: continue
                matchedWords = length
                if (!isSomethingElse(words, index, index + length)) found += pradesh
                break
            }
            index += maxOf(matchedWords, 1)
        }
        return found
    }

    private fun isSomethingElse(words: List<String>, start: Int, end: Int): Boolean {
        if (words.getOrNull(start - 1) in wordsBefore) return true
        val next = words.getOrNull(end) ?: return false
        val afterNext = words.getOrNull(end + 1)
        return if (next in developmentWords) isOrganisation(afterNext) else isOrganisation(next)
    }

    private fun isOrganisation(word: String?): Boolean =
        word != null && (word in organisationWords || withoutSuffixes(word).any { it in organisationWords })

    /** Only the last word of a name can carry a suffix, as in "रुकुम पश्चिममा". */
    private fun placeNamed(name: List<String>): Pradesh? {
        val start = name.dropLast(1).joinToString("") { "$it " }
        places[start + name.last()]?.let { return it }
        return withoutSuffixes(name.last()).firstNotNullOfOrNull { places[start + it] }
    }

    /** Each form of the word with one more suffix removed: "जनकपुरवासीलाई" gives "जनकपुरवासी", "जनकपुर". */
    private fun withoutSuffixes(word: String): Sequence<String> = generateSequence(word) { current ->
        placeSuffixes.firstOrNull { current.length > it.length + 1 && current.endsWith(it) }
            ?.let { current.dropLast(it.length) }
    }.drop(1)

    private fun words(text: String): List<String> = word.findAll(normalize(text)).map { it.value }.toList()

    /** Folds spellings that outlets use interchangeably, such as ङ्ग/ंग, ञ्ज/न्ज/ंज, ी/ि and व/ब. */
    private fun normalize(text: String): String = text.lowercase()
        .replace(joiners, "")
        .replace("ाै", "ौ")
        .replace("ङ्", "ं").replace("ञ्", "ं").replace("ण्", "ं").replace("न्", "ं")
        .replace('ँ', 'ं').replace('ी', 'ि').replace('ू', 'ु').replace('व', 'ब')
        .replace('श', 'स').replace('ष', 'स')
}
