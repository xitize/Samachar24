package com.kshitiz.samachar24.data.repository

import android.content.Context
import android.util.Log
import com.kshitiz.samachar24.data.local.dao.NewsDao
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.usecase.FeedsUrl
import com.kshitiz.samachar24.util.DateTimeUtils
import com.kshitiz.samachar24.util.SharedPrefManager
import com.prof18.rssparser.RssParserBuilder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes

@Singleton
class NewsRepository @Inject constructor(
    private val dao: NewsDao,
    private val okHttpClient: OkHttpClient,
    @param:ApplicationContext private val applicationContext: Context
) {
    private val sharePref by lazy { SharedPrefManager(applicationContext) }
    private val rssParser by lazy { RssParserBuilder(callFactory = okHttpClient).build() }

    suspend fun refreshFeeds(forceRefresh: Boolean = false): Result<Int> =
        withContext(Dispatchers.IO) {
            val intervalMinutes = sharePref.getRefreshIntervalMinutes()
            if (!forceRefresh) {
                if (intervalMinutes == SharedPrefManager.REFRESH_MANUAL) {
                    Log.i("NewsRepository", "Auto-refresh is set to manual; skipping.")
                    return@withContext Result.success(0)
                }
                val lastUpdate = sharePref.getLastUpdateTimestamp()
                val intervalMs = intervalMinutes.minutes.inWholeMilliseconds
                if (System.currentTimeMillis() - lastUpdate < intervalMs) {
                    Log.i("NewsRepository", "Skipping refresh, data is recent enough.")
                    return@withContext Result.success(0)
                }
            }

            val disabledIds = sharePref.getDisabledSourceIds()
            val allFeeds = getAllSources()
            val activeFeeds = allFeeds.filter { it.isEnabled && it.id !in disabledIds }
            if (activeFeeds.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("No news sources enabled. Enable sources in Settings.")
                )
            }

            Log.i("NewsRepository", "Refreshing ${activeFeeds.size} feeds (force=$forceRefresh)...")
            var failedCount = 0
            val allItems = coroutineScope {
                activeFeeds.map { feedItem ->
                    async {
                        runCatching {
                            val channel = rssParser.getRssChannel(feedItem.url)
                            Log.i("refreshFeeds", "Fetched RSS feed from ${feedItem.name}")
                            channel.items
                                .mapNotNull { rssItem ->
                                    val id = rssItem.guid?.takeIf { it.isNotBlank() }
                                        ?: rssItem.link?.takeIf { it.isNotBlank() }
                                        ?: return@mapNotNull null
                                    NewsItem(
                                        id = id,
                                        rssItem = rssItem,
                                        source = feedItem.name,
                                        sourceImg = feedItem.image
                                    )
                                }
                        }.getOrElse { throwable ->
                            failedCount++
                            Log.e(
                                "NewsRepository",
                                "Failed to fetch or parse RSS feed from ${feedItem.name}",
                                throwable
                            )
                            emptyList()
                        }
                    }
                }.awaitAll().flatten()
            }

            if (allItems.isNotEmpty()) {
                dao.insertAll(allItems)
                sharePref.setLastUpdateTimestamp(System.currentTimeMillis())
                Log.i("NewsRepository", "Refreshed ${allItems.size} items ($failedCount feeds failed).")
                Result.success(allItems.size)
            } else {
                Log.w("NewsRepository", "No items fetched; keeping previous refresh timestamp.")
                Result.failure(
                    IllegalStateException("Unable to load news feeds. Please check your connection.")
                )
            }
        }

    fun getAllNewsFromDb(): Flow<List<NewsItem>> {
        return dao.getAllNewsItems()
            .map { items ->
                items.sortedByDescending {
                    DateTimeUtils.getTimeFromRssDate(it.rssItem?.pubDate.orEmpty())
                }
            }
            .flowOn(Dispatchers.IO)
    }

    suspend fun getNewsItemById(id: String): NewsItem? = withContext(Dispatchers.IO) {
        dao.getNewsItemById(id)
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        dao.deleteAll()
        sharePref.setLastUpdateTimestamp(0L)
    }

    fun getAllSources(): List<com.kshitiz.samachar24.usecase.FeedItem> {
        return sharePref.getCustomSources() + FeedsUrl.nepaliFeeds
    }

    fun getCustomSources(): List<com.kshitiz.samachar24.usecase.FeedItem> {
        return sharePref.getCustomSources()
    }

    fun getDisabledSourceIds(): Set<String> = sharePref.getDisabledSourceIds()

    fun getBookmarkedIds(): Set<String> = sharePref.getBookmarkedIds()

    fun isBookmarked(articleId: String): Boolean = sharePref.isBookmarked(articleId)

    fun toggleBookmark(articleId: String): Boolean = sharePref.toggleBookmark(articleId)

    fun getReadArticleIds(): Set<String> = sharePref.getReadArticleIds()

    fun markArticleRead(articleId: String) = sharePref.markArticleRead(articleId)

    fun getLanguageFilter(): String = sharePref.getLanguageFilter()

    fun getArticleFontSize(): Float = sharePref.getArticleFontSize()
}
