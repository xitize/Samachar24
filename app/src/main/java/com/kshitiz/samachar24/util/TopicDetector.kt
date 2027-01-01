package com.kshitiz.samachar24.util

import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.usecase.FeedItem
import java.util.concurrent.ConcurrentHashMap

/** Works out which category tabs a story belongs in from its headline, its outlet's labels and its opening. */
internal object TopicDetector {

    private const val STRONG_TITLE = 4
    private const val WEAK_TITLE = 2
    private const val LABEL = 4
    private const val STRONG_LEAD = 2
    private const val WEAK_LEAD = 1

    /** What an outlet usually covers is a hint, since business papers also report floods and politics. */
    private const val OUTLET = 2

    /** A clear headline or label is enough. */
    private const val MIN_SCORE = 4

    /** With neither, several words in the opening must support each other. */
    private const val MIN_LEAD_SCORE = 5
    private const val LEAD_LENGTH = 300
    private const val MAX_CACHED = 5000

    /**
     * [strong] words name the topic. [weak] words often have another meaning, like खेल in politics,
     * so they only count together with others. [labels] are what outlets file such stories under.
     */
    private class Topic(strong: String, weak: String, labels: String) {
        val strong = phrases(strong)
        val weak = phrases(weak)
        val labels = phrases(labels)
    }

    private val suffixes = listOf(
        "सम्म", "देखि", "बाट", "लाई", "सँग", "सँगै", "सित", "तर्फ", "भित्र", "भन्दा", "द्वारा", "हरू", "हरु",
        "को", "का", "की", "कै", "मा", "मै", "ले", "नै", "लगायत"
    ).map(NepaliWords::normalize).distinct().sortedByDescending { it.length }

    private val topics = mapOf(
        FeedItem.CATEGORY_SPORTS to Topic(
            strong = """
                खेलकुद, खेलाडी, क्रिकेट, क्रिकेटर, फुटबल, फुटबलर, भलिबल, बास्केटबल, ब्याडमिन्टन, टेबलटेनिस, टेबल टेनिस,
                एथलेटिक्स, म्याराथन, बक्सिङ, कराते, तेक्वान्दो, उसु, हकी, कबड्डी, ओलम्पिक, विश्वकप, विश्व कप, एसिया कप,
                गोल्डकप, गोल्ड कप, च्याम्पियन्स लिग, प्रिमियर लिग, एनपीएल, आईपीएल, साग, एन्फा, फिफा, क्यान, विकेट, ह्याट्रिक,
                सेमिफाइनल, क्वार्टरफाइनल, साफ च्याम्पियनसिप, एकदिवसीय, टी ट्वान्टी, टी२०, रंगशाला, जुडो, पौडी खेल,
                म्यान्चेस्टर, रियल मड्रिड, बार्सिलोना, लिभरपुल, आर्सनल, चेल्सी, रोनाल्डो, मेस्सी, एमबाप्पे,
                sport, sports, cricket, cricketer, football, footballer, volleyball, basketball, badminton, athletics,
                marathon, boxing, karate, taekwondo, olympic, olympics, world cup, asia cup, premier league,
                champions league, npl, ipl, t20, t20i, odi, wicket, wickets, hat trick, semifinal, semi final, anfa, fifa, icc
            """,
            weak = """
                खेल, कप, लिग, म्याच, कप्तान, गोल, फाइनल, उपाधि, प्रतियोगिता, च्याम्पियन, टोली, प्रशिक्षक, पदक, रन, ब्याटिङ, बलिङ, क्लब,
                टेनिस, साइक्लिङ, match, cup, league, captain, goal, goals, final, title, tournament, champion, champions, team, coach,
                medal, runs, club, tennis, player, players
            """,
            labels = "खेलकुद, खेल, खेलकुद समाचार, फुटबल, क्रिकेट, sport, sports, cricket, football"
        ),
        FeedItem.CATEGORY_BUSINESS to Topic(
            strong = """
                नेप्से, सेयर बजार, शेयर बजार, सेयर, आईपीओ, आइपीओ, एफपीओ, हकप्रद, लाभांश, बोनस सेयर, ऋणपत्र, डिबेञ्चर, लगानीकर्ता,
                राष्ट्र बैंक, वाणिज्य बैंक, विकास बैंक, बैंक, बैंकिङ, लघुवित्त, इन्स्योरेन्स, इन्सोरेन्स, बीमा, फाइनान्स, ब्याजदर, ब्याज दर, कर्जा,
                मौद्रिक नीति, विप्रेषण, रेमिट्यान्स, विदेशी मुद्रा, मुद्रास्फीति, मूल्यवृद्धि, महँगी, अर्थतन्त्र, अर्थ मन्त्रालय, अर्थमन्त्री, राजस्व,
                उद्योग वाणिज्य, उद्योगी, व्यापार, व्यापार घाटा, निजी क्षेत्र, निर्यात, आयात, भन्सार, चेम्बर, सुनको भाउ, सुनको मूल्य,
                सुनचाँदी, सुन चाँदी, विनिमयदर, कर्पोरेट, साधारणसभा, साधारण सभा, नाफा, धितोपत्र, सेबोन, उद्योग, उद्यमी,
                आयल निगम,
                nepse, share market, stock market, stock exchange, ipo, fpo, right share, rights share, dividend, bonus share,
                debenture, investor, investors, nrb, rastra bank, bank, banks, banking, microfinance, insurance, interest rate,
                interest rates, remittance, monetary policy, inflation, economy, economic, business, businesses, trade deficit,
                export, exports, import, imports, customs, revenue, gold price, fncci, cni, startup, startups, entrepreneur, entrepreneurs
            """,
            weak = """
                बजार, मूल्य, भाउ, लगानी, बजेट, कम्पनी, व्यवसायी, व्यापारी, कारोबार, उत्पादन, बिक्री, पर्यटन, आर्थिक, कर, जलविद्युत, हाइड्रोपावर, ग्राहक, होटल, गाडी, कार, एसयूभी, स्कुटर, मोटरसाइकल, अटो, होन्डा,
                market, markets, price, prices, investment, budget, company, companies, trade, tax, car, cars, scooter, motorcycle, suv, ev,
                hydropower, tourism, sales, customers, industry, financial
            """,
            labels = """
                अर्थ, अर्थ वाणिज्य, अर्थतन्त्र, आर्थिक, बिजनेस, विजनेश, विजनेस, बैंक, उद्योग, वाणिज्य, कर्पोरेट, मार्केट, सेयर बजार, सेयर, आईपीओ, लगानी, बीमा,
                business, economy, economic, corporate, banking, insurance, share market, stock, ipo, dividend, agm, market,
                private sector, finance
            """
        ),
        FeedItem.CATEGORY_TECH to Topic(
            strong = """
                सूचना प्रविधि, स्मार्टफोन, एन्ड्रोइड, एन्ड्रोइड फोन, आईफोन, आइफोन, एआई, एआइ, कृत्रिम बुद्धिमत्ता, च्याटजीपीटी, सफ्टवेयर, हार्डवेयर,
                ल्यापटप, कम्प्युटर, साइबर, इन्टरनेट, फाइभजी, फाइभ जी, दूरसञ्चार, टिकटक, फेसबुक, इन्स्टाग्राम, युट्युब, ह्वाट्सएप, गुगल, माइक्रोसफ्ट, एप्पल,
                स्टारलिंक, स्याटेलाइट, भूउपग्रह, रोबोट, रोबोटिक्स, मोबाइल एप, सामाजिक सञ्जाल, डेटा सेन्टर, डिजिटल, अन्तरिक्षयान,
                tech, technology, smartphone, smartphones, android, iphone, ai, artificial intelligence, chatgpt, software,
                hardware, laptop, laptops, computer, cyber, cybersecurity, internet, 5g, tiktok, facebook, instagram, youtube,
                whatsapp, google, microsoft, starlink, satellite, robot, robotics, app, apps, data center, gadget, gadgets, digital
            """,
            weak = "प्रविधि, मोबाइल, अनलाइन, एप, टेलिकम, एनसेल, mobile, online, telecom, ncell, phone, platform, innovation, ict",
            labels = """
                प्रविधि, सूचना प्रविधि, विज्ञान प्रविधि, टेक, tech, technology, apps, gadgets, mobile, science technology, digital nepal
            """
        ),
        FeedItem.CATEGORY_HEALTH to Topic(
            strong = """
                अस्पताल, चिकित्सक, चिकित्सा, चिकित्सालय, डाक्टर, औषधि, औषधी, बिरामी, उपचार विधि, शल्यक्रिया, एमबीबीएस, स्वास्थ्य, मातृ, खोप, भाइरस, सङ्क्रमण, संक्रमण,
                क्यान्सर, मधुमेह, डायबिटिज, रक्तचाप, मुटुरोग, मृगौला, कलेजो, डेंगु, डेंगी, कोभिड, कोरोना, हैजा, झाडापखाला, रेबिज, निमोनिया,
                क्षयरोग, एचआईभी, मानसिक स्वास्थ्य, स्वास्थ्य बीमा, स्वास्थ्यकर्मी, स्वास्थ्य चौकी, स्वास्थ्य सेवा, स्वास्थ्य मन्त्रालय,
                पाठेघर, सुत्केरी, कुपोषण, सरुवा रोग, फोक्सो, प्रत्यारोपण, नर्स,
                hospital, hospitals, doctor, doctors, medicine, medicines, medical, patient, patients, surgery, vaccine, vaccines,
                vaccination, virus, infection, cancer, diabetes, blood pressure, kidney, liver transplant, dengue, covid, cholera,
                rabies, tuberculosis, hiv, mental health, maternal, health, healthcare, nurse, nurses, malnutrition
            """,
            weak = "स्वास्थ्यमन्त्री, रोग, रोगी, उपचार, मुटु, पोषण, आयुर्वेद, disease, diseases, treatment, clinic, nutrition, heart",
            labels = "स्वास्थ्य, हेल्थ, health, medical, सरूवा रोग"
        )
    )

    private fun phrases(list: String): Set<String> =
        list.split(',').map { NepaliWords.split(it).joinToString(" ") }.filter { it.isNotEmpty() }.toSet()

    private data class CacheKey(val id: String, val title: String, val description: String?, val outletCategory: String)

    private val cache = ConcurrentHashMap<CacheKey, Set<String>>()

    /** The categories a story belongs in, or General when it's about none of them. */
    fun detect(item: NewsItem, outletCategory: String): Set<String> {
        val key = CacheKey(item.id, item.title, item.rssItem?.description, outletCategory)
        cache[key]?.let { return it }
        if (cache.size >= MAX_CACHED) cache.clear()
        return findTopics(item, outletCategory).also { cache[key] = it }
    }

    private fun findTopics(item: NewsItem, outletCategory: String): Set<String> {
        val rss = item.rssItem
        val title = phrasesIn(item.title)
        val labels = rss?.categories.orEmpty().flatMap(::phrasesIn).toSet()
        val story = NepaliWords.plain(rss?.description?.takeIf { it.isNotBlank() } ?: rss?.content ?: item.fullContent)
        val lead = phrasesIn(story.take(LEAD_LENGTH)) - title

        val found = topics.filter { (category, topic) ->
            val clear = title.count { it in topic.strong } * STRONG_TITLE +
                title.count { it in topic.weak } * WEAK_TITLE +
                (if (labels.any { it in topic.labels }) LABEL else 0)
            val score = clear +
                lead.count { it in topic.strong } * STRONG_LEAD +
                lead.count { it in topic.weak } * WEAK_LEAD +
                (if (category == outletCategory) OUTLET else 0)
            score >= if (clear > 0) MIN_SCORE else MIN_LEAD_SCORE
        }.keys
        if (found.isNotEmpty()) return found
        // Sports and tech outlets write about little else
        val isSpecialist = outletCategory == FeedItem.CATEGORY_SPORTS || outletCategory == FeedItem.CATEGORY_TECH
        return setOf(if (isSpecialist) outletCategory else FeedItem.CATEGORY_GENERAL)
    }

    /** Every run of one or two words, with and without the case ending of the last one. */
    private fun phrasesIn(text: String): Set<String> {
        val words = NepaliWords.split(text)
        return buildSet {
            words.forEachIndexed { index, word ->
                val forms = sequenceOf(word) + NepaliWords.withoutSuffixes(word, suffixes)
                forms.forEach { form ->
                    add(form)
                    if (index > 0) add("${words[index - 1]} $form")
                }
            }
        }
    }
}
