package com.kshitiz.samachar24.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Marks an article in `news_items` as saved. Saved articles are never pruned or cleared. */
@Entity(tableName = "bookmarks")
data class Bookmark(
    @PrimaryKey val articleId: String,
    val savedAt: Long
)
