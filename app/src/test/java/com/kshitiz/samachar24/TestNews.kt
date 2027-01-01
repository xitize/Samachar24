package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.local.entity.NewsItem

fun newsItem(id: String, source: String, title: String = "शीर्षक $id") =
    NewsItem(id = id, source = source, title = title, publishedAt = 1000L)
