package com.kshitiz.samachar24.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.kshitiz.samachar24.data.local.entity.Bookmark
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.local.entity.NewsItemDate
import kotlinx.coroutines.flow.Flow

@Dao
interface NewsDao {
    @Query("SELECT * FROM news_items ORDER BY publishedAt DESC LIMIT 250")
    fun getAllNewsItems(): Flow<List<NewsItem>>

    @Query("SELECT * FROM news_items ORDER BY publishedAt DESC LIMIT :limit")
    suspend fun getTopLatest(limit: Int): List<NewsItem>

    @Query("SELECT * FROM news_items WHERE id = :id LIMIT 1")
    suspend fun getNewsItemById(id: String): NewsItem?

    @Query("SELECT * FROM news_items WHERE source = :sourceName ORDER BY publishedAt DESC LIMIT 50")
    suspend fun getArticlesBySource(sourceName: String): List<NewsItem>

    @Query("SELECT * FROM news_items WHERE publishedAt >= :sinceMs ORDER BY publishedAt DESC LIMIT 250")
    suspend fun getItemsSince(sinceMs: Long): List<NewsItem>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(newsItems: List<NewsItem>)

    @Query("SELECT * FROM news_items WHERE id IN (:ids)")
    suspend fun getNewsItemsByIds(ids: List<String>): List<NewsItem>

    @Update(entity = NewsItem::class)
    suspend fun updateDates(dates: List<NewsItemDate>)

    @Query("UPDATE news_items SET fullContent = :fullContent WHERE id = :id")
    suspend fun updateFullContent(id: String, fullContent: String)

    @Query("UPDATE news_items SET imageUrl = :imageUrl WHERE id = :id AND imageUrl != :imageUrl")
    suspend fun updateImageUrl(id: String, imageUrl: String)

    /** One transaction, so that the lists reload once. */
    @Transaction
    suspend fun updateImageUrls(imageUrlsById: Map<String, String>) {
        imageUrlsById.forEach { (id, imageUrl) -> updateImageUrl(id, imageUrl) }
    }

    @Query("SELECT EXISTS(SELECT 1 FROM news_items WHERE imageUrl = :imageUrl AND source = :source AND id != :id)")
    suspend fun isPictureUsedByAnother(imageUrl: String, source: String, id: String): Boolean

    // Cleanup never touches bookmarked articles. The subqueries keep this free of bind-variable limits.
    @Query(
        "DELETE FROM news_items WHERE publishedAt < :cutoffMs " +
            "AND id NOT IN (SELECT articleId FROM bookmarks)"
    )
    suspend fun deleteUnsavedOlderThan(cutoffMs: Long)

    @Query("DELETE FROM news_items WHERE id NOT IN (SELECT articleId FROM bookmarks)")
    suspend fun deleteUnsaved()

    // Bookmarks
    @Query(
        "SELECT news_items.* FROM news_items INNER JOIN bookmarks ON bookmarks.articleId = news_items.id " +
            "ORDER BY bookmarks.savedAt DESC"
    )
    fun getSavedItems(): Flow<List<NewsItem>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE articleId = :articleId)")
    suspend fun isBookmarked(articleId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBookmark(bookmark: Bookmark)

    @Query("DELETE FROM bookmarks WHERE articleId = :articleId")
    suspend fun deleteBookmark(articleId: String): Int

    /** Imports bookmark IDs from older app versions, skipping articles that no longer exist. */
    @Query(
        "INSERT OR IGNORE INTO bookmarks (articleId, savedAt) " +
            "SELECT id, publishedAt FROM news_items WHERE id IN (:articleIds)"
    )
    suspend fun importBookmarks(articleIds: List<String>)
}
