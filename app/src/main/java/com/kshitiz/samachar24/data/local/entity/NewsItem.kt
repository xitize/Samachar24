package com.kshitiz.samachar24.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.google.gson.Gson
import com.prof18.rssparser.model.RssItem

@Entity(
    tableName = "news_items",
    indices = [Index(value = ["publishedAt"])]
)
@TypeConverters(RssItemConverter::class)
data class NewsItem(
    @PrimaryKey val id: String,
    val rssItem: RssItem? = null,
    val source: String? = null,
    val sourceImg: String? = null,
    val publishedAt: Long = 0L,
    val title: String = "",
    val link: String = "",
    val imageUrl: String = "",
    val fullContent: String? = null
) {
    /** The best known picture; a larger one from the article page replaces the feed's own in [imageUrl]. */
    val picture: String?
        get() = imageUrl.ifBlank { rssItem?.image.orEmpty() }.ifBlank { null }
}

/** The columns that change when an article's date is found after it was stored. */
@TypeConverters(RssItemConverter::class)
data class NewsItemDate(
    val id: String,
    val rssItem: RssItem?,
    val publishedAt: Long,
    val link: String
)

object RssItemConverter {
    private val gson = Gson()

    @TypeConverter
    fun fromRssItem(rssItem: RssItem?): String? {
        return rssItem?.let { gson.toJson(it) }
    }

    @TypeConverter
    fun toRssItem(json: String?): RssItem? {
        return json?.let { gson.fromJson(it, RssItem::class.java) }
    }
}
