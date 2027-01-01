package com.kshitiz.samachar24.util

import com.kshitiz.samachar24.data.local.entity.NewsItem

enum class Pradesh(
    val id: String,
    val keywords: List<String>
) {
    ALL("all", emptyList()),

    KOSHI(
        "koshi",
        listOf(
            "कोशी", "koshi", "प्रदेश १", "pradesh 1", "विराटनगर", "biratnagar",
            "धरान", "dharan", "इटहरी", "itahari", "झापा", "jhapa", "इलाम", "ilam",
            "मोरङ", "morang", "सुनसरी", "sunsari", "सोलुखुम्बु", "solukhumbu", "उदयपुर",
            "udayapur", "धनकुटा", "dhankuta", "ताप्लेजुङ", "पाँचथर", "सङ्खुवासभा",
            "तेह्रथुम", "ओखलढुङ्गा", "खोटाङ", "भोजपुर"
        )
    ),

    MADHESH(
        "madhesh",
        listOf(
            "मधेस", "मधेश", "madhesh", "प्रदेश २", "pradesh 2", "जनकपुर", "janakpur",
            "वीरगन्ज", "वीरगञ्ज", "birgunj", "पर्सा", "parsa", "बारा", "bara", "रौतहट",
            "rautahat", "सर्लाही", "sarlahi", "महोत्तरी", "mahottari", "धनुषा", "dhanusha",
            "सिरहा", "siraha", "सप्तरी", "saptari"
        )
    ),

    BAGMATI(
        "bagmati",
        listOf(
            "बागमती", "bagmati", "प्रदेश ३", "pradesh 3", "काठमाडौँ", "काठमाडौं",
            "kathmandu", "ललितपुर", "lalitpur", "भक्तपुर", "bhaktapur", "हेटौँडा",
            "hetauda", "चितवन", "chitwan", "काभ्रे", "काभ्रेपलाञ्चोक", "सिन्धुपाल्चोक",
            "धादिङ", "नुवाकोट", "रसुवा", "सिन्धुली", "रामेछाप", "दोलखा", "मकवानपुर"
        )
    ),

    GANDAKI(
        "gandaki",
        listOf(
            "गण्डकी", "gandaki", "प्रदेश ४", "pradesh 4", "पोखरा", "pokhara", "कास्की",
            "kaski", "गोरखा", "gorkha", "स्याङ्जा", "syangja", "तनहुँ", "tanahun",
            "लमजुङ", "मनाङ", "मुस्ताङ", "mustang", "पर्वत", "बागलुङ", "म्याग्दी", "नवलपुर"
        )
    ),

    LUMBINI(
        "lumbini",
        listOf(
            "लुम्बिनी", "lumbini", "प्रदेश ५", "pradesh 5", "बुटवल", "butwal", "भैरहवा",
            "bhairahawa", "दाङ", "dang", "नेपालगन्ज", "नेपालगञ्ज", "nepalgunj", "बाँके",
            "banke", "बर्दिया", "bardia", "रुपंदेही", "रुपन्देही", "rupatdehi", "कपिलवस्तु",
            "kapilvastu", "पाल्पा", "palpa", "अर्घाखाँची", "गुल्मी", "प्युठान", "रोल्पा"
        )
    ),

    KARNALI(
        "karnali",
        listOf(
            "कर्णाली", "karnali", "प्रदेश ६", "pradesh 6", "सुर्खेत", "surkhet",
            "वीरेन्द्रनगर", "birendranagar", "जुम्ला", "jumla", "हुम्ला", "humla",
            "डोल्पा", "dolpa", "मुगु", "mugu", "कालिकोट", "जाजरकोट", "jajarkot",
            "दैलेख", "सल्यान", "रुकुम पश्चिम"
        )
    ),

    SUDURPASHCHIM(
        "sudurpashchim",
        listOf(
            "सुदूरपश्चिम", "sudurpashchim", "प्रदेश ७", "pradesh 7", "धनगढी", "dhangadhi",
            "कैलाली", "kailali", "कञ्चनपुर", "kanchanpur", "महेन्द्रनगर", "डडेलधुरा",
            "dadeldhura", "डोटी", "doti", "अछाम", "achham", "बैतडी", "baitadi", "दार्चुला",
            "बझाङ", "बाजुरा"
        )
    );

    companion object {
        fun fromId(id: String?): Pradesh {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ALL
        }

        // Case endings and similar suffixes that attach directly to Nepali place names
        private val placeSuffixes = listOf(
            "स्थित", "सम्म", "देखि", "बाट", "लाई", "सँग", "सित", "तर्फ", "तिर", "भित्र", "बाहिर",
            "भन्दा", "द्वारा", "हरू", "हरु", "वासी", "बासी", "ली", "को", "का", "की", "मा", "ले", "नै"
        ).joinToString("|")

        /** Matches a keyword only as a whole word, so "danger" isn't Dang and "दोबारा" isn't Bara. */
        private val patterns: Map<Pradesh, Regex> by lazy {
            entries.filter { it != ALL }.associateWith { pradesh ->
                val names = pradesh.keywords
                    .sortedByDescending { it.length }
                    .joinToString("|") { Regex.escape(it.lowercase()) }
                Regex("(?<![\\p{L}\\p{M}\\p{N}])(?:$names)(?:$placeSuffixes)*(?![\\p{L}\\p{M}\\p{N}])")
            }
        }

        fun detectPradesh(item: NewsItem): Pradesh {
            val fullText = (item.title + " " + item.rssItem?.description.orEmpty() + " " + item.rssItem?.categories?.joinToString(" ").orEmpty() + " " + item.fullContent.orEmpty()).lowercase()
            return patterns.entries.firstOrNull { it.value.containsMatchIn(fullText) }?.key ?: ALL
        }
    }
}
