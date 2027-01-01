package com.kshitiz.samachar24.data.repository

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.local.dao.NewsDao
import com.kshitiz.samachar24.data.local.entity.Bookmark
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.ui.model.StoryClusterer
import com.kshitiz.samachar24.usecase.FeedItem
import com.kshitiz.samachar24.usecase.FeedsUrl
import com.kshitiz.samachar24.usecase.SourceFilter
import com.kshitiz.samachar24.util.DateTimeUtils
import com.kshitiz.samachar24.util.SharedPrefManager
import com.kshitiz.samachar24.util.localized
import com.prof18.rssparser.RssParserBuilder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

@Singleton
class NewsRepository @Inject constructor(
    private val dao: NewsDao,
    private val okHttpClient: OkHttpClient,
    @param:ApplicationContext private val applicationContext: Context
) {
    companion object {
        const val REMOTE_RSS_CATALOG_URL =
            "https://raw.githubusercontent.com/xitize/Samachar24New/master/rss_sources_catalog.json"

        private val CATALOG_MAX_AGE_MS = 1.days.inWholeMilliseconds
        private val gson = Gson()

        private val UNDATED_ITEM_SPACING_MS = 15.minutes.inWholeMilliseconds

        /**
         * Some outlets publish no dates, which would sort their articles below everything else.
         * Feeds list the newest item first, so estimate from the position and the time first seen.
         * Stored rows keep their first estimate, because inserts ignore existing IDs.
         */
        internal fun publishedAtOrEstimate(pubDate: String?, index: Int, nowMs: Long): Long =
            DateTimeUtils.getTimeFromRssDate(pubDate.orEmpty()).takeIf { it > 0L }
                ?: (nowMs - index * UNDATED_ITEM_SPACING_MS)

        /** Returns the valid feeds in a catalog file, or an empty list if it can't be read. */
        internal fun parseRssCatalog(json: String): List<FeedItem> = runCatching {
            gson.fromJson(json, RssCatalogPayload::class.java)?.feeds.orEmpty()
                .filter { it.id.isNotBlank() && it.name.isNotBlank() && it.url.trim().startsWith("http") }
                .distinctBy { it.id.trim() }
                .map { entry ->
                    FeedItem(
                        id = entry.id.trim(),
                        name = entry.name.trim(),
                        url = entry.url.trim(),
                        image = entry.image.trim(),
                        category = entry.category.ifBlank { FeedItem.CATEGORY_GENERAL },
                        language = entry.language.ifBlank { FeedItem.LANG_NP }
                    )
                }
        }.getOrDefault(emptyList())
    }

    // Field names are read by Gson, so proguard-rules.pro must keep these classes.
    private data class RssCatalogPayload(
        val version: Int = 1,
        val feeds: List<RssCatalogEntry> = emptyList()
    )

    private data class RssCatalogEntry(
        val id: String = "",
        val name: String = "",
        val url: String = "",
        val image: String = "",
        val category: String = FeedItem.CATEGORY_GENERAL,
        val language: String = FeedItem.LANG_NP
    )

    private val sharePref by lazy { SharedPrefManager(applicationContext) }
    private val rssParser by lazy { RssParserBuilder(callFactory = okHttpClient).build() }

    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isCatalogRefreshing = AtomicBoolean(false)

    private val bookmarkImportMutex = Mutex()
    private val refreshMutex = Mutex()
    private var lastRefreshedFeedIds: Set<String> = emptySet() // guarded by refreshMutex

    @Volatile
    private var bookmarksImported = false

    @Volatile
    private var remoteBuiltinFeeds: List<FeedItem>? = null

    @Volatile
    private var hasLoadedCachedRssCatalog = false

    private fun loadCachedRssCatalogIfNeeded() {
        if (hasLoadedCachedRssCatalog) return
        hasLoadedCachedRssCatalog = true
        runCatching {
            sharePref.getCachedRssCatalogJson()?.let { applyRssCatalogJson(it) }
        }
    }

    private fun applyRssCatalogJson(json: String): Boolean {
        val parsed = parseRssCatalog(json)
        if (parsed.isEmpty()) return false
        remoteBuiltinFeeds = parsed
        return true
    }

    /** Updates the source catalog at most once a day, without holding up the news refresh. */
    private fun refreshRemoteRssCatalogIfStale() {
        val age = System.currentTimeMillis() - sharePref.getRssCatalogFetchedAt()
        if (age in 0 until CATALOG_MAX_AGE_MS) return
        if (!isCatalogRefreshing.compareAndSet(false, true)) return
        backgroundScope.launch {
            try {
                refreshRemoteRssCatalog()
            } catch (e: IOException) {
                Log.w("NewsRepository", "Could not update the source catalog", e)
            } finally {
                isCatalogRefreshing.set(false)
            }
        }
    }

    private fun refreshRemoteRssCatalog() {
        val request = Request.Builder().url(REMOTE_RSS_CATALOG_URL).build()
        val json = okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return
            response.body.string()
        }
        if (applyRssCatalogJson(json)) {
            sharePref.saveCachedRssCatalogJson(json)
            sharePref.setRssCatalogFetchedAt(System.currentTimeMillis())
        }
    }

    /** Moves bookmarks saved by older versions into Room. Must run before any cleanup. */
    private suspend fun importLegacyBookmarks() {
        if (bookmarksImported) return
        bookmarkImportMutex.withLock {
            if (bookmarksImported) return
            val legacyIds = sharePref.getLegacyBookmarkIds()
            if (legacyIds.isNotEmpty()) {
                legacyIds.chunked(800).forEach { dao.importBookmarks(it) }
                sharePref.clearLegacyBookmarkIds()
            }
            bookmarksImported = true
        }
    }

    suspend fun refreshFeeds(forceRefresh: Boolean = false): Result<Int> =
        withContext(Dispatchers.IO) {
            val requestedAt = System.currentTimeMillis()
            refreshRemoteRssCatalogIfStale()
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
                    IllegalStateException(applicationContext.localized(R.string.error_no_sources_enabled))
                )
            }

            // The open app and the background sync often refresh together; download only once
            val activeIds = activeFeeds.map { it.id }.toSet()
            refreshMutex.withLock {
                if (sharePref.getLastUpdateTimestamp() >= requestedAt &&
                    lastRefreshedFeedIds.containsAll(activeIds)
                ) {
                    Log.i("NewsRepository", "Skipping refresh, another one just finished.")
                    Result.success(0)
                } else {
                    fetchFeeds(activeFeeds).onSuccess { lastRefreshedFeedIds = activeIds }
                }
            }
        }

    private suspend fun fetchFeeds(activeFeeds: List<FeedItem>): Result<Int> =
        withContext(Dispatchers.IO) {
            Log.i("NewsRepository", "Refreshing ${activeFeeds.size} feeds...")
            var failedCount = 0
            val healthUpdates = java.util.concurrent.ConcurrentHashMap<String, SharedPrefManager.SourceHealth>()
            val existingHealth = sharePref.getSourceHealthMap()
            val semaphore = Semaphore(6)
            val allItems = coroutineScope {
                activeFeeds.map { feedItem ->
                    async {
                        semaphore.withPermit {
                            val now = System.currentTimeMillis()
                            runCatching {
                                val channel = rssParser.getRssChannel(feedItem.url)
                                Log.i("refreshFeeds", "Fetched RSS feed from ${feedItem.name}")
                                val mapped = channel.items
                                    .mapIndexedNotNull { index, rssItem ->
                                        val id = rssItem.guid?.takeIf { it.isNotBlank() }
                                            ?: rssItem.link?.takeIf { it.isNotBlank() }
                                            ?: return@mapIndexedNotNull null
                                        val pubMs = publishedAtOrEstimate(rssItem.pubDate, index, now)
                                        // Keep each cached row compact to avoid Android CursorWindow (2MB) overflows
                                        val compactRssItem = rssItem.copy(
                                            description = rssItem.description?.take(600),
                                            content = rssItem.content?.take(2500),
                                            rawEnclosure = null
                                        )
                                        NewsItem(
                                            id = id,
                                            rssItem = compactRssItem,
                                            source = feedItem.name,
                                            sourceImg = feedItem.image,
                                            publishedAt = pubMs,
                                            title = rssItem.title.orEmpty().take(300),
                                            link = rssItem.link.orEmpty(),
                                            imageUrl = rssItem.image.orEmpty()
                                        )
                                    }
                                healthUpdates[feedItem.id] = SharedPrefManager.SourceHealth(
                                    lastSuccessMs = now,
                                    lastAttemptMs = now,
                                    itemCount = mapped.size,
                                    lastError = null
                                )
                                mapped
                            }.getOrElse { throwable ->
                                if (throwable is CancellationException) throw throwable
                                failedCount++
                                val prev = existingHealth[feedItem.id]
                                healthUpdates[feedItem.id] = SharedPrefManager.SourceHealth(
                                    lastSuccessMs = prev?.lastSuccessMs ?: 0L,
                                    lastAttemptMs = now,
                                    itemCount = 0,
                                    lastError = throwable.message ?: "Fetch failed"
                                )
                                Log.e(
                                    "NewsRepository",
                                    "Failed to fetch or parse RSS feed from ${feedItem.name}",
                                    throwable
                                )
                                emptyList()
                            }
                        }
                    }
                }.awaitAll().flatten()
            }

            if (healthUpdates.isNotEmpty()) {
                val merged = existingHealth.toMutableMap().apply { putAll(healthUpdates) }
                sharePref.saveSourceHealthMap(merged)
            }

            if (allItems.isNotEmpty()) {
                // Keep a week of articles, plus bookmarked ones. Pruning first also replaces rows
                // that older versions stored without a date.
                importLegacyBookmarks()
                val cutoffMs = System.currentTimeMillis() - 7.days.inWholeMilliseconds
                dao.deleteUnsavedOlderThan(cutoffMs)
                dao.insertAll(allItems.filter { it.publishedAt >= cutoffMs })
                sharePref.setLastUpdateTimestamp(System.currentTimeMillis())

                Log.i("NewsRepository", "Refreshed ${allItems.size} items ($failedCount feeds failed).")
                Result.success(allItems.size)
            } else {
                Log.w("NewsRepository", "No items fetched; keeping previous refresh timestamp.")
                Result.failure(
                    IllegalStateException(applicationContext.localized(R.string.error_feeds_unreachable))
                )
            }
        }

    fun getAllNewsFromDb(): Flow<List<NewsItem>> = dao.getAllNewsItems()

    suspend fun getTopLatest(limit: Int): List<NewsItem> = withContext(Dispatchers.IO) {
        dao.getTopLatest(limit)
    }

    suspend fun getNewsItemById(id: String): NewsItem? = withContext(Dispatchers.IO) {
        dao.getNewsItemById(id)
    }

    suspend fun getRelatedArticles(target: NewsItem): List<NewsItem> {
        val sinceMs = System.currentTimeMillis() - 2.days.inWholeMilliseconds
        val candidates = withContext(Dispatchers.IO) { dao.getItemsSince(sinceMs) }
        return withContext(Dispatchers.Default) {
            val clusters = StoryClusterer.cluster(candidates)
            val matchingCluster = clusters.firstOrNull { cluster ->
                cluster.allItems.any { it.id == target.id }
            }
            matchingCluster?.allItems?.filterNot { it.id == target.id }.orEmpty()
        }
    }

    suspend fun fetchFullArticleText(url: String, articleId: String? = null): Result<String> = withContext(Dispatchers.IO) {
        if (!articleId.isNullOrBlank()) {
            val cachedText = dao.getNewsItemById(articleId)?.fullContent
            if (!cachedText.isNullOrBlank()) {
                return@withContext Result.success(cachedText)
            }
        }

        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                .build()
            val html = okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                if (contentType.isNotEmpty() && "html" !in contentType) {
                    error("Unsupported content type: $contentType")
                }
                val contentLength = response.body.contentLength()
                val maxBytes = 2L * 1024L * 1024L
                if (contentLength > maxBytes) {
                    error("Article page is too large")
                }
                response.body.source().use { source ->
                    source.request(maxBytes)
                    val buffer = source.buffer
                    val readLen = minOf(buffer.size, maxBytes)
                    buffer.readUtf8(readLen)
                }
            }
            val doc = Jsoup.parse(html, url)
            doc.select(
                "script, style, nav, header, footer, aside, form, iframe, noscript, " +
                    ".ads, .advertisement, .ad-box, .share, .social-share, .related, " +
                    ".related-news, .comments, .comment-section, .breadcrumb, .tags, " +
                    ".ok-post-meta, .ok-share, .newsletter, figure figcaption"
            ).remove()

            // Site-specific selectors for top Nepali news outlets
            val lowerUrl = url.lowercase()
            val siteSelector = when {
                "onlinekhabar.com" in lowerUrl -> ".ok18-single-post-content-wrap, .entry-content"
                "setopati.com" in lowerUrl -> ".editor-box, .detail-box"
                "ratopati.com" in lowerUrl -> ".the-content, .content-area"
                "kathmandupost.com" in lowerUrl -> ".story-section, section.story-section"
                "annapurnapost.com" in lowerUrl -> ".news__details, .detail-content"
                "nagariknetwork.com" in lowerUrl -> ".ok-news-post-hour, article .content, .news-content"
                "baahrakhari.com" in lowerUrl -> ".description, .detail-content"
                "bbc.com/nepali" in lowerUrl -> "main article, [role='main']"
                "ukaalo.com" in lowerUrl -> ".news-detail, .entry-content"
                "khabarhub.com" in lowerUrl -> ".detail-entry, .entry-content"
                "lokaantar.com" in lowerUrl -> ".details-content, .entry-content"
                else -> null
            }

            val container = (siteSelector?.let { doc.selectFirst(it) })
                ?: doc.selectFirst("article, .entry-content, .post-content, .article-content, .news-details, .detail-box, main")
                ?: doc.body()

            var paragraphs = container.select("p")
                .map { it.text().trim() }
                .filter { it.length >= 30 }
                .distinct()

            // Fallback readability heuristic if <p> tags yield too few lines
            if (paragraphs.isEmpty()) {
                val textNodes = container.select("div, section, article")
                    .map { elem ->
                        val linkLength = elem.select("a").text().length
                        val totalText = elem.ownText().trim()
                        val textLength = totalText.length
                        if (textLength >= 40 && (linkLength.toDouble() / textLength.toDouble()) < 0.4) {
                            totalText
                        } else ""
                    }
                    .filter { it.isNotBlank() }
                    .distinct()
                paragraphs = textNodes
            }

            if (paragraphs.isEmpty()) error("Could not extract full article text.")
            val fullText = paragraphs.joinToString("\n\n").take(15000)

            if (!articleId.isNullOrBlank()) {
                dao.updateFullContent(articleId, fullText)
            }
            fullText
        }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        importLegacyBookmarks()
        dao.deleteUnsaved()
        sharePref.setLastUpdateTimestamp(0L)
    }

    fun getAllSources(): List<FeedItem> {
        loadCachedRssCatalogIfNeeded()
        val removedIds = sharePref.getRemovedSourceIds()
        val custom = sharePref.getCustomSources().filterNot { it.id in removedIds }
        val baseBuiltin = remoteBuiltinFeeds?.takeIf { it.isNotEmpty() } ?: FeedsUrl.nepaliFeeds
        val builtin = baseBuiltin.filterNot { it.id in removedIds }
        return custom + builtin
    }

    fun getSourceFilter(): SourceFilter =
        SourceFilter(getAllSources(), getDisabledSourceIds(), getLanguageFilter())

    suspend fun getArticlesBySource(sourceName: String): List<NewsItem> = withContext(Dispatchers.IO) {
        dao.getArticlesBySource(sourceName)
    }

    fun getCustomSources(): List<FeedItem> = sharePref.getCustomSources()

    fun getDisabledSourceIds(): Set<String> = sharePref.getDisabledSourceIds()

    fun getSavedArticles(): Flow<List<NewsItem>> = flow {
        importLegacyBookmarks()
        emitAll(dao.getSavedItems())
    }.flowOn(Dispatchers.IO)

    suspend fun isBookmarked(articleId: String): Boolean = withContext(Dispatchers.IO) {
        importLegacyBookmarks()
        dao.isBookmarked(articleId)
    }

    /** @return true if the article is saved after the call. */
    suspend fun toggleBookmark(articleId: String): Boolean = withContext(Dispatchers.IO) {
        importLegacyBookmarks()
        val removed = dao.deleteBookmark(articleId) > 0
        if (!removed) dao.insertBookmark(Bookmark(articleId, System.currentTimeMillis()))
        !removed
    }

    fun getReadArticleIds(): Set<String> = sharePref.getReadArticleIds()

    fun markArticleRead(articleId: String) = sharePref.markArticleRead(articleId)

    fun getLanguageFilter(): String = sharePref.getLanguageFilter() ?: SharedPrefManager.LANG_NP

    fun getPradeshFilter(): String = sharePref.getPradeshFilter() ?: "all"

    fun setPradeshFilter(pradeshId: String) = sharePref.setPradeshFilter(pradeshId)

    fun getArticleFontSize(): Float = sharePref.getArticleFontSize()

    fun getReadingFont(): String = sharePref.getReadingFont()

    suspend fun prefetchTopArticles(limit: Int = 15): Int = withContext(Dispatchers.IO) {
        val candidates = dao.getTopLatest(40)
            .filter { it.fullContent.isNullOrBlank() && it.link.isNotBlank() }
            .take(limit)
        val semaphore = Semaphore(3)
        val results = coroutineScope {
            candidates.map { item ->
                async {
                    semaphore.withPermit {
                        fetchFullArticleText(item.link, item.id).isSuccess
                    }
                }
            }.awaitAll()
        }
        results.count { it }
    }
}
