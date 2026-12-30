package com.kshitiz.samachar24.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kshitiz.samachar24.data.local.entity.NewsItem
import kotlinx.coroutines.flow.Flow


@Dao
interface NewsDao {
    @Query("SELECT * FROM news_items")
    fun getAllNewsItems(): Flow<List<NewsItem>>

    @Query("SELECT * FROM news_items WHERE id = :id LIMIT 1")
    suspend fun getNewsItemById(id: String): NewsItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(newsItems: List<NewsItem>)

    @Query("DELETE FROM news_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM news_items")
    suspend fun deleteAll()

}