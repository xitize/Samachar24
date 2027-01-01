package com.kshitiz.samachar24.ui.model

import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.util.DateTimeUtils
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class StoryCluster(
    val lead: NewsItem,
    val related: List<NewsItem> = emptyList(),
    /** Shown with its picture across the full width. */
    val isWide: Boolean = false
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
        "more", "than", "about", "also", "latest", "update", "news",
        // Nepali common postpositions / auxiliaries / filler
        "को", "का", "की", "मा", "र", "तथा", "पनि", "ले", "लाई", "बाट", "सँग", "ने",
        "लागि", "भएको", "गरेको", "गर्न", "हुने", "छ", "छन्", "थियो", "थिए", "भने", "अब",
        "आज", "हिजो", "यो", "ती", "यस्तो", "एक", "गरी", "भई", "हुन", "गर्ने", "भएका",
        "गरे", "गरेका", "रहेको", "रहेका", "सके", "सक्ने", "भए", "गरिएको", "गरिने",
        "हुनेछ", "छैन", "छैनन्", "पर्ने", "परेको", "दिएको", "लिएको", "भनेर", "भन्दै",
        "बारे", "समेत", "मात्र", "अझ", "त", "नै", "वा", "कि", "जस्ता", "यहाँ", "त्यहाँ",
        "बढी", "भन्दा", "जना", "हुँदै", "सम्म", "पछि", "अघि", "भनिएको", "बीच",
        // Generic Devanagari news terms & locations that cause false positives when combined
        "नेपाल", "नेपाली", "सरकार", "काठमाडौँ", "काठमाडौं", "प्रहरी", "मन्त्री", "अध्यक्ष",
        "प्रधानमन्त्री", "जिल्ला", "क्षेत्र", "प्रमुख", "आयोग", "बैठक", "नेपालका", "नेपालमा",
        "गर्नुभएको", "कार्यालय", "सूचना", "खबर", "विज्ञप्ति", "अनुसार"
    )

    // Longest suffixes first so compound endings strip cleanly
    private val nepaliSuffixes = listOf(
        "द्वारा", "हरूसँग", "हरुको", "हरुमा", "हरुले", "हरुलाई", "हरुबाट",
        "हरूमा", "हरूले", "हरू", "हरु", "माथि", "भित्र", "तर्फ", "तिर",
        "बाट", "लाई", "सँग", "को", "का", "की", "मा", "ले", "ने"
    )

    private val compoundTerms = listOf(
        "सुनचाँदी", "सुनचाँदि", "सुनचादि", "सुनचादी",
        "शेयरबजार", "सेयरबजार", "सेयरबाजार", "शेयरबाजार"
    )

    private val stripRegex = Regex("[।‘’“”–—|:;,!?.\\-()\\[\\]\"'/]+")
    private val spaceRegex = Regex("\\s+")

    private class TitleFeatures(
        val item: NewsItem,
        val language: String,
        val normalized: String,
        val stems: Set<String>,
        val ngrams4: Set<String>,
        val pubTimeMs: Long
    )

    private fun normalizeNepali(text: String): String {
        var result = text.lowercase()

        // Decompose compound terms BEFORE vowel/consonant normalization
        for (term in compoundTerms) {
            if (term in result) {
                result = if ("सुन" in term) {
                    result.replace(term, "सुन चाँदी")
                } else {
                    result.replace(term, "सेयर बजार")
                }
            }
        }

        result = result
            .replace("प्रतितोला", "तोलामा")
            .replace("प्रतिटोला", "तोलामा")
            .replace("शेयर", "सेयर")

        // Normalize common Devanagari spelling variants (hraswa/dirgha, sibilants, va/ba)
        result = result
            .replace('ी', 'ि')
            .replace('ू', 'ु')
            .replace('ष', 'स')
            .replace('श', 'स')
            .replace('व', 'ब')

        result = result.replace(stripRegex, " ").replace(spaceRegex, " ").trim()

        // Normalize market & action synonyms so headlines match across different news outlets
        val words = result.split(" ").map { word ->
            when (word) {
                // Nepali market synonyms
                "भाउ", "मुल्य" -> "मूल्य"
                "उकालो", "वृद्धि", "बृद्धि", "महँगियो", "महंगियो" -> "बढ्यो"
                "ओरालो", "गिरावट", "सस्तियो" -> "घट्यो"
                "रुपैयाँ", "रुपैया" -> "रु"
                // English market synonyms & plurals
                "prices", "rate", "rates" -> "price"
                "rise", "rises", "increased", "hike", "hikes", "soar", "soars", "gains", "up" -> "up"
                "fall", "falls", "dropped", "drops", "slips", "decline", "declines", "down" -> "down"
                else -> word
            }
        }
        return words.joinToString(" ")
    }

    private fun stemWord(word: String): String {
        var stemmed = word
        for (suffix in nepaliSuffixes) {
            if (stemmed.endsWith(suffix) && stemmed.length - suffix.length >= 3) {
                stemmed = stemmed.removeSuffix(suffix)
                break
            }
        }
        // English simple plural stemming
        if (stemmed.length >= 4 && stemmed.endsWith("s") && !stemmed.endsWith("ss")) {
            stemmed = stemmed.dropLast(1)
        }
        return stemmed
    }

    private fun extractFeatures(item: NewsItem): TitleFeatures {
        val rawTitle = item.rssItem?.title.orEmpty()
        val language = com.kshitiz.samachar24.usecase.FeedsUrl.languageForSource(item.source)
        val normalized = normalizeNepali(rawTitle)
        val rawWords = normalized.split(" ").filter { it.length >= 2 && it !in stopwords }
        val stems = rawWords.map { stemWord(it) }.filter { it.length >= 2 && it !in stopwords }.toSet()

        val compact = rawWords.joinToString("")
        val ngrams4 = if (compact.length >= 4) {
            (0..compact.length - 4).mapTo(HashSet()) { compact.substring(it, it + 4) }
        } else {
            emptySet()
        }
        val pubTimeMs = item.publishedAt.takeIf { it > 0L }
            ?: DateTimeUtils.getTimeFromRssDate(item.rssItem?.pubDate.orEmpty())
        return TitleFeatures(item, language, normalized, stems, ngrams4, pubTimeMs)
    }

    private fun areSimilar(a: TitleFeatures, b: TitleFeatures): Boolean {
        if (a.language != b.language) return false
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
        if (maxStemSize > minStemSize * 2.5 + 3) return false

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

        return stemJaccard >= 0.35 ||
            (sharedStems >= 3 && stemContainment >= 0.45) ||
            ngramContainment >= 0.50 ||
            ngramJaccard >= 0.35
    }

    private fun scoreLead(item: NewsItem): Int {
        var score = 0
        // Heavily weight text length (fullContent > content > description) to prefer stories with detailed news context
        val textLen = (item.fullContent ?: item.rssItem?.content ?: item.rssItem?.description).orEmpty().length
        score += (textLen / 15).coerceAtMost(50)

        // Valid image bonus
        val hasImage = item.picture != null
        if (hasImage) score += 6

        // Top priority source bonus
        if (item.source in com.kshitiz.samachar24.usecase.FeedsUrl.topPrioritySources) score += 6
        return score
    }

    /** Whether any of [items] reports the same story. A cluster keeps one article per outlet, so IDs can't tell. */
    fun coversAny(cluster: StoryCluster, items: List<NewsItem>): Boolean {
        val members = cluster.allItems.map(::extractFeatures)
        return items.any { item ->
            val features = extractFeatures(item)
            members.any { areSimilar(features, it) }
        }
    }

    fun cluster(items: List<NewsItem>): List<StoryCluster> {
        if (items.isEmpty()) return emptyList()

        val groups = mutableListOf<MutableList<TitleFeatures>>()

        for (item in items) {
            val features = extractFeatures(item)
            val matchingGroups = groups.filter { group ->
                group.any { member -> areSimilar(features, member) }
            }

            if (matchingGroups.isNotEmpty()) {
                val targetGroup = matchingGroups.first()

                // Merge all matching groups together (transitive story matching)
                for (otherGroup in matchingGroups.drop(1)) {
                    for (otherMember in otherGroup) {
                        val sameSourceIdx = targetGroup.indexOfFirst {
                            it.item.source.equals(otherMember.item.source, ignoreCase = true)
                        }
                        if (sameSourceIdx >= 0) {
                            val existing = targetGroup[sameSourceIdx]
                            if (scoreLead(otherMember.item) > scoreLead(existing.item) ||
                                (scoreLead(otherMember.item) == scoreLead(existing.item) && otherMember.pubTimeMs > existing.pubTimeMs)
                            ) {
                                targetGroup[sameSourceIdx] = otherMember
                            }
                        } else {
                            targetGroup.add(otherMember)
                        }
                    }
                    groups.remove(otherGroup)
                }

                val existingSameSourceIndex = targetGroup.indexOfFirst {
                    it.item.source.equals(item.source, ignoreCase = true)
                }
                if (existingSameSourceIndex >= 0) {
                    val existing = targetGroup[existingSameSourceIndex]
                    if (scoreLead(item) > scoreLead(existing.item) ||
                        (scoreLead(item) == scoreLead(existing.item) && features.pubTimeMs > existing.pubTimeMs)
                    ) {
                        targetGroup[existingSameSourceIndex] = features
                    }
                } else {
                    targetGroup.add(features)
                }
            } else {
                groups.add(mutableListOf(features))
            }
        }

        return groups.map { group ->
            val members = group.map { it.item }
            val bestLead = members.maxByOrNull { scoreLead(it) } ?: members.first()

            // If the best detailed lead lacks an image, borrow a valid image from another story cluster member
            val leadHasImage = bestLead.picture != null
            val finalLead = if (!leadHasImage) {
                val donorImage = members.firstNotNullOfOrNull { it.picture }

                if (donorImage != null) {
                    bestLead.copy(
                        imageUrl = donorImage,
                        rssItem = bestLead.rssItem?.copy(image = donorImage)
                    )
                } else {
                    bestLead
                }
            } else {
                bestLead
            }

            val related = members.filterNot { it.id == bestLead.id }
            StoryCluster(lead = finalLead, related = related)
        }.sortedByDescending { cluster ->
            cluster.allItems.maxOfOrNull { it.publishedAt } ?: 0L
        }
    }
}
