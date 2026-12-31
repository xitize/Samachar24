package com.kshitiz.samachar24.util

import com.kshitiz.samachar24.data.local.entity.NewsItem

enum class Pradesh(
    val id: String,
    val nepaliName: String,
    val englishName: String,
    val keywords: List<String>
) {
    ALL("all", "सबै नेपाल", "All Nepal", emptyList()),

    KOSHI(
        "koshi",
        "कोशी प्रदेश",
        "Koshi",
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
        "मधेस प्रदेश",
        "Madhesh",
        listOf(
            "मधेस", "मधेश", "madhesh", "प्रदेश २", "pradesh 2", "जनकपुर", "janakpur",
            "वीरगन्ज", "वीरगञ्ज", "birgunj", "पर्सा", "parsa", "बारा", "bara", "रौतहट",
            "rautahat", "सर्लाही", "sarlahi", "महोत्तरी", "mahottari", "धनुषा", "dhanusha",
            "सिरहा", "siraha", "सप्तरी", "saptari"
        )
    ),

    BAGMATI(
        "bagmati",
        "बागमती प्रदेश",
        "Bagmati",
        listOf(
            "बागमती", "bagmati", "प्रदेश ३", "pradesh 3", "काठमाडौँ", "काठमाडौं",
            "kathmandu", "ललितपुर", "lalitpur", "भक्तपुर", "bhaktapur", "हेटौँडा",
            "hetauda", "चितवन", "chitwan", "काभ्रे", "काभ्रेपलाञ्चोक", "सिन्धुपाल्चोक",
            "धादिङ", "नुवाकोट", "रसुवा", "सिन्धुली", "रामेछाप", "दोलखा", "मकवानपुर"
        )
    ),

    GANDAKI(
        "gandaki",
        "गण्डकी प्रदेश",
        "Gandaki",
        listOf(
            "गण्डकी", "gandaki", "प्रदेश ४", "pradesh 4", "पोखरा", "pokhara", "कास्की",
            "kaski", "गोरखा", "gorkha", "स्याङ्जा", "syangja", "तनहुँ", "tanahun",
            "लमजुङ", "मनाङ", "मुस्ताङ", "mustang", "पर्वत", "बागलुङ", "म्याग्दी", "नवलपुर"
        )
    ),

    LUMBINI(
        "lumbini",
        "लुम्बिनी प्रदेश",
        "Lumbini",
        listOf(
            "लुम्बिनी", "lumbini", "प्रदेश ५", "pradesh 5", "बुटवल", "butwal", "भैरहवा",
            "bhairahawa", "दाङ", "dang", "नेपालगन्ज", "नेपालगञ्ज", "nepalgunj", "बाँके",
            "banke", "बर्दिया", "bardia", "रुपंदेही", "रुपन्देही", "rupatdehi", "कपिलवस्तु",
            "kapilvastu", "पाल्पा", "palpa", "अर्घाखाँची", "गुल्मी", "प्युठान", "रोल्पा"
        )
    ),

    KARNALI(
        "karnali",
        "कर्णाली प्रदेश",
        "Karnali",
        listOf(
            "कर्णाली", "karnali", "प्रदेश ६", "pradesh 6", "सुर्खेत", "surkhet",
            "वीरेन्द्रनगर", "birendranagar", "जुम्ला", "jumla", "हुम्ला", "humla",
            "डोल्पा", "dolpa", "मुगु", "mugu", "कालिकोट", "जाजरकोट", "jajarkot",
            "दैलेख", "सल्यान", "रुकुम पश्चिम"
        )
    ),

    SUDURPASHCHIM(
        "sudurpashchim",
        "सुदूरपश्चिम",
        "Sudurpashchim",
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

        fun detectPradesh(item: NewsItem): Pradesh {
            val fullText = (item.title + " " + item.rssItem?.description.orEmpty() + " " + item.rssItem?.categories?.joinToString(" ").orEmpty() + " " + item.fullContent.orEmpty()).lowercase()
            for (pradesh in entries) {
                if (pradesh == ALL) continue
                if (pradesh.keywords.any { it in fullText }) {
                    return pradesh
                }
            }
            return ALL
        }

        fun detectLocationLabel(item: NewsItem): String? {
            val titleText = item.title.lowercase()
            for (pradesh in entries) {
                if (pradesh == ALL) continue
                val match = pradesh.keywords.firstOrNull { it in titleText }
                if (match != null) {
                    val formattedKeyword = match.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                    return "📍 $formattedKeyword · ${pradesh.nepaliName}"
                }
            }
            return null
        }
    }
}
