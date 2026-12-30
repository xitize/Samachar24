package com.kshitiz.samachar24.ui.model

import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.util.DateTimeUtils
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class StoryCluster(
    val lead: NewsItem,
    val related: List<NewsItem> = emptyList()
) {
    val allItems: List<NewsItem>
        get() = listOf(lead) + related

    val extraSourceCount: Int
        get() = related.size

    val totalSourceCount: Int
        get() = 1 + related.size
}

object StoryClusterer {
    private const val TIME_WINDOW_MS = 48L * 60L * 60L * 1000L // 48 hours

    private val stopwords = setOf(
        // English
        "the", "a", "an", "in", "on", "at", "to", "for", "of", "and", "or", "is", "are",
        "was", "were", "be", "by", "with", "from", "as", "that", "this", "it", "after",
        "over", "into", "has", "have", "had", "will", "says", "said", "amid", "new",
        "more", "than", "about", "also",
        // Nepali common postpositions / auxiliaries / filler
        "को", "का", "की", "मा", "र", "तथा", "पनि", "ले", "लाई", "बाट", "सँग", "ने",
        "लागि", "भएको", "गरेको", "गर्न", "हुने", "छ", "छन्", "थियो", "थिए", "भने", "अब",
        "आज", "हिजो", "यो", "ती", "यस्तो", "एक", "गरी", "भई", "हुन", "गर्ने", "भएका",
        "गरे", "गरेका", "रहेको", "रहेका", "सके", "सक्ने", "भए", "गरिएको", "गरिने",
        "हुनेछ", "छैन", "छैनन्", "पर्ने", "परेको", "दिएको", "लिएको", "भनेर", "भन्दै",
        "बारे", "समेत", "मात्र", "अझ", "त", "नै", "वा", "कि", "जस्ता", "यहाँ", "त्यहाँ",
        "बढी", "भन्दा"
    )

    // Longest suffixes first so compound endings strip cleanly
    private val nepaliSuffixes = listOf(
        "द्वारा", "हरूसँग", "हरुको", "हरुमा", "हरुले", "हरुलाई", "हरुबाट",
        "हरूमा", "हरूले", "हरू", "हरु", "माथि", "भित्र", "तर्फ", "तिर",
        "बाट", "लाई", "सँग", "को", "का", "की", "मा", "ले", "ने"
    )

    private val stripRegex = Regex("[।‘’“”–—|:;,!?.\\-()\\[\\]\"'/]+")
    private val spaceRegex = Regex("\\s+")

    private class TitleFeatures(
        val item: NewsItem,
        val normalized: String,
        val stems: Set<String>,
        val ngrams4: Set<String>,
        val pubTimeMs: Long
    )

    private fun normalizeNepali(text: String): String {
        return text.lowercase()
            // Normalize common Devanagari spelling variants (hraswa/dirgha, sibilants, va/ba)
            .replace('ी', 'ि')
            .replace('ू', 'ु')
            .replace('ष', 'स')
            .replace('श', 'स')
            .replace('व', 'ब')
            .replace(stripRegex, " ")
            .replace(spaceRegex, " ")
            .trim()
    }

    private fun stemNepali(word: String): String {
        for (suffix in nepaliSuffixes) {
            if (word.endsWith(suffix) && word.length - suffix.length >= 3) {
                return word.removeSuffix(suffix)
            }
        }
        return word
    }

    private fun extractFeatures(item: NewsItem): TitleFeatures {
        val rawTitle = item.rssItem?.title.orEmpty()
        val normalized = normalizeNepali(rawTitle)
        val rawWords = normalized.split(" ").filter { it.length >= 2 && it !in stopwords }
        val stems = rawWords.map { stemNepali(it) }.filter { it.length >= 2 && it !in stopwords }.toSet()

        val compact = rawWords.joinToString("")
        val ngrams4 = if (compact.length >= 4) {
            (0..compact.length - 4).mapTo(HashSet()) { compact.substring(it, it + 4) }
        } else {
            emptySet()
        }
        val pubTimeMs = DateTimeUtils.getTimeFromRssDate(item.rssItem?.pubDate.orEmpty())
        return TitleFeatures(item, normalized, stems, ngrams4, pubTimeMs)
    }

    private fun areSimilar(a: TitleFeatures, b: TitleFeatures): Boolean {
        if (a.normalized.isEmpty() || b.normalized.isEmpty()) return false
        if (a.normalized == b.normalized) return true

        // Only cluster within a 48h window when both timestamps are known
        if (a.pubTimeMs > 0L && b.pubTimeMs > 0L && abs(a.pubTimeMs - b.pubTimeMs) > TIME_WINDOW_MS) {
            return false
        }

        if (a.stems.isEmpty() || b.stems.isEmpty()) return false

        val minStemSize = min(a.stems.size, b.stems.size)
        val maxStemSize = max(a.stems.size, b.stems.size)
        // Avoid merging short headlines into giant multi-topic roundup digests
        if (maxStemSize > minStemSize * 3 + 4) return false

        val sharedStems = a.stems.count { it in b.stems }
        if (sharedStems < 2) return false

        val stemUnion = a.stems.size + b.stems.size - sharedStems
        val stemJaccard = sharedStems.toDouble() / stemUnion.toDouble()
        val stemContainment = sharedStems.toDouble() / minStemSize.toDouble()

        var ngramJaccard = 0.0
        var ngramContainment = 0.0
        if (a.ngrams4.isNotEmpty() && b.ngrams4.isNotEmpty()) {
            val sharedNgrams = a.ngrams4.count { it in b.ngrams4 }
            val ngramUnion = a.ngrams4.size + b.ngrams4.size - sharedNgrams
            val minNgram = min(a.ngrams4.size, b.ngrams4.size)
            ngramJaccard = sharedNgrams.toDouble() / ngramUnion.toDouble()
            ngramContainment = sharedNgrams.toDouble() / minNgram.toDouble()
        }

        return stemJaccard >= 0.34 ||
            (sharedStems >= 3 && stemContainment >= 0.55) ||
            ngramContainment >= 0.42 ||
            ngramJaccard >= 0.30
    }

    private fun scoreLead(item: NewsItem): Int {
        var score = 0
        if (!item.rssItem?.image.isNullOrBlank()) score += 10
        if (item.source in com.kshitiz.samachar24.usecase.FeedsUrl.topPrioritySources) score += 6
        val textLen = (item.rssItem?.content ?: item.rssItem?.description).orEmpty().length
        score += (textLen / 100).coerceAtMost(5)
        return score
    }

    fun cluster(items: List<NewsItem>): List<StoryCluster> {
        if (items.isEmpty()) return emptyList()

        val groups = mutableListOf<MutableList<TitleFeatures>>()

        for (item in items) {
            val features = extractFeatures(item)
            val matchingGroup = groups.firstOrNull { group ->
                group.any { member -> areSimilar(features, member) }
            }

            if (matchingGroup != null) {
                // Keep one representative per source inside the same story cluster
                val alreadyHasSource = matchingGroup.any {
                    it.item.source.equals(item.source, ignoreCase = true)
                }
                if (!alreadyHasSource) {
                    matchingGroup.add(features)
                }
            } else {
                groups.add(mutableListOf(features))
            }
        }

        return groups.map { group ->
            val members = group.map { it.item }
            val bestLead = members.maxByOrNull { scoreLead(it) } ?: members.first()
            val related = members.filterNot { it.id == bestLead.id }
            StoryCluster(lead = bestLead, related = related)
        }.sortedByDescending { cluster ->
            cluster.allItems.maxOfOrNull { it.publishedAt } ?: 0L
        }
    }
}
