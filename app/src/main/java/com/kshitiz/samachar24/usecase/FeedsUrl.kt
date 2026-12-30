package com.kshitiz.samachar24.usecase

import javax.annotation.concurrent.Immutable

@Immutable
data class FeedItem(
    val id: String,
    val name: String,
    val url: String,
    val image: String,
    val category: String = CATEGORY_GENERAL,
    val language: String = LANG_NP,
    val isEnabled: Boolean = true
) {
    companion object {
        const val CATEGORY_GENERAL = "General"
        const val CATEGORY_ENGLISH = "English"
        const val CATEGORY_BUSINESS = "Business"
        const val CATEGORY_SPORTS = "Sports"
        const val CATEGORY_TECH = "Tech"

        const val LANG_NP = "NP"
        const val LANG_EN = "EN"
    }
}

object FeedsUrl {
    val allCategories = listOf(
        FeedItem.CATEGORY_GENERAL,
        FeedItem.CATEGORY_ENGLISH,
        FeedItem.CATEGORY_BUSINESS,
        FeedItem.CATEGORY_SPORTS,
        FeedItem.CATEGORY_TECH
    )

    // Curated & live-verified list of Nepal's most prominent, reliable news sources.
    val nepaliFeeds = listOf(
        // Top National (Nepali)
        FeedItem(
            id = "onlinekhabar",
            name = "Online Khabar",
            url = "https://www.onlinekhabar.com/feed",
            image = "https://www.google.com/s2/favicons?domain=onlinekhabar.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "setopati",
            name = "Setopati",
            url = "https://www.setopati.com/feed",
            image = "https://www.google.com/s2/favicons?domain=setopati.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "ratopati",
            name = "Ratopati",
            url = "https://www.ratopati.com/feed",
            image = "https://www.google.com/s2/favicons?domain=ratopati.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "bbc_nepali",
            name = "BBC Nepali",
            url = "https://feeds.bbci.co.uk/nepali/rss.xml",
            image = "https://www.google.com/s2/favicons?domain=bbc.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "gorkhapatra",
            name = "Gorkhapatra",
            url = "https://gorkhapatraonline.com/rss",
            image = "https://www.google.com/s2/favicons?domain=gorkhapatraonline.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "nayapatrika",
            name = "Naya Patrika",
            url = "https://www.nayapatrikadaily.com/feed",
            image = "https://www.google.com/s2/favicons?domain=nayapatrikadaily.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "annapurnapost",
            name = "Annapurna Post",
            url = "https://annapurnapost.com/rss",
            image = "https://www.google.com/s2/favicons?domain=annapurnapost.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "nagariknews",
            name = "Nagarik News",
            url = "https://nagariknetwork.com/feed/",
            image = "https://jscss.nagariknewscdn.com/images/nrm-new-logo.png?v=2025-10-05",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "baahrakhari",
            name = "Baahrakhari",
            url = "https://baahrakhari.com/feed",
            image = "https://www.google.com/s2/favicons?domain=baahrakhari.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "nepalkhabar",
            name = "Nepal Khabar",
            url = "https://nepalkhabar.com/feed",
            image = "https://www.google.com/s2/favicons?domain=nepalkhabar.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "deshsanchar",
            name = "Desh Sanchar",
            url = "https://deshsanchar.com/feed/",
            image = "https://www.google.com/s2/favicons?domain=deshsanchar.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "khabarhub_np",
            name = "Khabarhub",
            url = "https://khabarhub.com/feed/",
            image = "https://www.google.com/s2/favicons?domain=khabarhub.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "nepalnews",
            name = "NepalNews",
            url = "https://nepalnews.com/feed/",
            image = "https://www.google.com/s2/favicons?domain=nepalnews.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "nepallive",
            name = "Nepal Live",
            url = "https://nepallive.com/feed",
            image = "https://www.google.com/s2/favicons?domain=nepallive.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "lokaantar",
            name = "Lokaantar",
            url = "https://lokaantar.com/rss/",
            image = "https://lktcdn2.prixacdn.net/media/3bd6fbeb-e251-426c-9889-bd3881893610_klNg90Tp41.jpeg",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "ukaalo",
            name = "Ukaalo",
            url = "https://www.ukaalo.com/rss/",
            image = "https://www.google.com/s2/favicons?domain=ukaalo.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "ukeraa",
            name = "Ukeraa",
            url = "https://ukeraa.com/feed/",
            image = "https://www.google.com/s2/favicons?domain=ukeraa.com&sz=128",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "rajdhanidaily",
            name = "Rajdhani Daily",
            url = "https://rajdhanidaily.com/feed",
            image = "https://rajdhanidaily.com/wp-content/uploads/2022/04/rajdhani-author-small-120x120.png",
            category = FeedItem.CATEGORY_GENERAL,
            language = FeedItem.LANG_NP
        ),

        // Top English Dailies & Portals
        FeedItem(
            id = "risingnepal",
            name = "The Rising Nepal",
            url = "https://risingnepaldaily.com/rss",
            image = "https://www.google.com/s2/favicons?domain=risingnepaldaily.com&sz=128",
            category = FeedItem.CATEGORY_ENGLISH,
            language = FeedItem.LANG_EN
        ),
        FeedItem(
            id = "onlinekhabar_en",
            name = "Online Khabar EN",
            url = "https://english.onlinekhabar.com/feed",
            image = "https://www.google.com/s2/favicons?domain=onlinekhabar.com&sz=128",
            category = FeedItem.CATEGORY_ENGLISH,
            language = FeedItem.LANG_EN
        ),
        FeedItem(
            id = "khabarhub_en",
            name = "Khabarhub EN",
            url = "https://english.khabarhub.com/feed/",
            image = "https://www.google.com/s2/favicons?domain=khabarhub.com&sz=128",
            category = FeedItem.CATEGORY_ENGLISH,
            language = FeedItem.LANG_EN
        ),
        FeedItem(
            id = "farsightnepal",
            name = "Farsight Nepal",
            url = "https://farsightnepal.com/feed/",
            image = "https://www.google.com/s2/favicons?domain=farsightnepal.com&sz=128",
            category = FeedItem.CATEGORY_ENGLISH,
            language = FeedItem.LANG_EN
        ),

        // Business & Economy
        FeedItem(
            id = "abhiyandaily",
            name = "Abhiyan Daily",
            url = "https://www.abhiyandaily.com/rss/",
            image = "https://www.google.com/s2/favicons?domain=abhiyandaily.com&sz=128",
            category = FeedItem.CATEGORY_BUSINESS,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "karobardaily",
            name = "Karobar Daily",
            url = "https://karobardaily.com/feed",
            image = "https://www.google.com/s2/favicons?domain=karobardaily.com&sz=128",
            category = FeedItem.CATEGORY_BUSINESS,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "clickmandu",
            name = "Clickmandu",
            url = "https://clickmandu.com/feed",
            image = "https://www.google.com/s2/favicons?domain=clickmandu.com&sz=128",
            category = FeedItem.CATEGORY_BUSINESS,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "arthasarokar",
            name = "Artha Sarokar",
            url = "https://arthasarokar.com/feed",
            image = "https://media.arthasarokar.com/uploads/2021/07/artha-sarokar-favicon-150x150.png",
            category = FeedItem.CATEGORY_BUSINESS,
            language = FeedItem.LANG_NP
        ),
        FeedItem(
            id = "bizpati",
            name = "Bizpati",
            url = "https://bizpati.com/feed/",
            image = "https://www.google.com/s2/favicons?domain=bizpati.com&sz=128",
            category = FeedItem.CATEGORY_BUSINESS,
            language = FeedItem.LANG_NP
        ),

        // Sports
        FeedItem(
            id = "hamrokhelkud",
            name = "HamroKhelkud",
            url = "https://www.hamrokhelkud.com/feed",
            image = "https://www.hamrokhelkud.com/wp-content/uploads/2023/08/Branding-1-1-1-3.png",
            category = FeedItem.CATEGORY_SPORTS,
            language = FeedItem.LANG_NP
        ),

        // Tech
        FeedItem(
            id = "techmandu",
            name = "Techmandu",
            url = "https://techmandu.com/feed",
            image = "https://www.google.com/s2/favicons?domain=techmandu.com&sz=128",
            category = FeedItem.CATEGORY_TECH,
            language = FeedItem.LANG_EN
        ),
        FeedItem(
            id = "techsathi",
            name = "TechSathi",
            url = "https://techsathi.com/feed/",
            image = "https://www.google.com/s2/favicons?domain=techsathi.com&sz=128",
            category = FeedItem.CATEGORY_TECH,
            language = FeedItem.LANG_EN
        ),
        FeedItem(
            id = "ictframe",
            name = "ICT Frame",
            url = "https://ictframe.com/feed/",
            image = "https://www.google.com/s2/favicons?domain=ictframe.com&sz=128",
            category = FeedItem.CATEGORY_TECH,
            language = FeedItem.LANG_EN
        )
    )

    val topPrioritySources = setOf(
        "Online Khabar",
        "Setopati",
        "BBC Nepali",
        "Gorkhapatra",
        "Naya Patrika",
        "Ratopati",
        "Annapurna Post",
        "Nagarik News",
        "Baahrakhari",
        "Nepal Khabar",
        "The Rising Nepal",
        "Ukaalo"
    )

    private val feedByName = nepaliFeeds.associateBy { it.name }

    fun categoryForSource(sourceName: String?): String {
        return feedByName[sourceName]?.category ?: FeedItem.CATEGORY_GENERAL
    }

    fun idForSource(sourceName: String?): String? {
        return feedByName[sourceName]?.id
    }

    fun languageForSource(sourceName: String?): String {
        return feedByName[sourceName]?.language ?: FeedItem.LANG_NP
    }
}
