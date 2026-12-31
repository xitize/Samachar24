package com.kshitiz.samachar24.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kshitiz.samachar24.data.local.entity.NewsItem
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

    @Query("UPDATE news_items SET fullContent = :fullContent WHERE id = :id")
    suspend fun updateFullContent(id: String, fullContent: String)

    @Query("SELECT id FROM news_items WHERE publishedAt > 0 AND publishedAt < :cutoffMs")
    suspend fun getIdsOlderThan(cutoffMs: Long): List<String>

    @Query("DELETE FROM news_items WHERE publishedAt > 0 AND publishedAt < :cutoffMs AND id NOT IN (:keepIds)")
    suspend fun pruneOlderThan(cutoffMs: Long, keepIds: List<String>)

    @Query("DELETE FROM news_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM news_items")
    suspend fun deleteAll()
}
