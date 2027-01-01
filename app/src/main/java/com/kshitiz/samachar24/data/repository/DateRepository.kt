package com.kshitiz.samachar24.data.repository

import android.util.Log
import com.kshitiz.samachar24.data.local.dao.NewsDao
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.local.entity.NewsItemDate
import com.kshitiz.samachar24.util.DateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.Buffer
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/** Stores articles whose date is only on their own page, once that date is known. */
@Singleton
class DateRepository @Inject constructor(
    private val dao: NewsDao,
    private val pictures: PictureRepository,
    okHttpClient: OkHttpClient
) {
    companion object {
        private const val PARALLEL_LOOKUPS = 6

        /** Articles are stored in groups, so that the list fills without reloading for each one. */
        private const val GROUP_SIZE = 18

        /** The date is rarely near the top, so read on in steps and stop once it is found. */
        private const val PAGE_STEP_BYTES = 64L * 1024L
        private const val MAX_PAGE_BYTES = 512L * 1024L

        private val DAY_MS = 1.days.inWholeMilliseconds
        private val MINUTE_MS = 1.minutes.inWholeMilliseconds

        /**
         * When to sort an article by. If only the day is known, [estimateMs] decides the order within it,
         * and [index], the position in the feed, where the newest comes first, keeps earlier days in order.
         */
        internal fun sortTime(pubDate: String, estimateMs: Long, index: Int): Long {
            val dayStart = DateTimeUtils.dayWithoutTime(pubDate) ?: return DateTimeUtils.getTimeFromRssDate(pubDate)
            val dayEnd = dayStart + DAY_MS - MINUTE_MS
            return if (estimateMs > dayEnd) dayEnd - index * MINUTE_MS else estimateMs.coerceAtLeast(dayStart)
        }
    }

    private class Page(val html: String, val pubDate: String?)

    private val client by lazy { okHttpClient.newBuilder().callTimeout(10, TimeUnit.SECONDS).build() }
    private val running = Mutex()

    /** Pages that loaded but had no date. They aren't tried again until the app restarts. */
    private val withoutDate = ConcurrentHashMap.newKeySet<String>()

    /** [fromFeeds] are articles of outlets in [ArticleDates], with the estimated time in `publishedAt`. */
    suspend fun addMissing(fromFeeds: List<NewsItem>, cutoffMs: Long) = withContext(Dispatchers.IO) {
        if (!running.tryLock()) return@withContext
        try {
            val stored = fromFeeds.map { it.id }.chunked(800)
                .flatMap { dao.getNewsItemsByIds(it) }
                .associateBy { it.id }
            val missing = fromFeeds.withIndex().filter { (_, item) ->
                stored[item.id]?.rssItem?.pubDate.isNullOrBlank() && item.id !in withoutDate
            }
            var found = 0
            missing.chunked(GROUP_SIZE).forEach { group ->
                found += addGroup(group, stored, cutoffMs)
            }
            if (missing.isNotEmpty()) Log.i("DateRepository", "Found dates for $found of ${missing.size} articles.")
        } finally {
            running.unlock()
        }
    }

    private suspend fun addGroup(group: List<IndexedValue<NewsItem>>, stored: Map<String, NewsItem>, cutoffMs: Long): Int {
        val pages = group.chunked(PARALLEL_LOOKUPS).flatMap { part ->
            coroutineScope {
                part.map { (index, item) -> async { lookUp(item)?.let { Triple(index, item, it) } } }.awaitAll()
            }
        }.filterNotNull()
        val dated = pages.mapNotNull { (index, item, page) ->
            val pubDate = page.pubDate ?: return@mapNotNull null
            item.copy(
                rssItem = item.rssItem?.copy(pubDate = pubDate),
                // A stored article keeps the time it was first seen
                publishedAt = sortTime(pubDate, (stored[item.id] ?: item).publishedAt, index)
            )
        }
        val (known, new) = dated.partition { it.id in stored }
        dao.insertAll(new.filter { it.publishedAt >= cutoffMs })
        dao.updateDates(known.map { NewsItemDate(it.id, it.rssItem, it.publishedAt, it.link) })
        pages.forEach { (_, item, page) -> if (page.html.isNotEmpty()) pictures.saveFromPage(item.id, page.html, item.link) }
        return dated.size
    }

    private fun lookUp(item: NewsItem): Page? {
        item.rssItem?.pubDate?.takeIf { it.isNotBlank() }?.let { return Page("", it) }
        return try {
            val request = Request.Builder()
                .url(item.link)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                .cacheControl(CacheControl.Builder().noStore().build())
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val source = response.body.source()
                val page = Buffer()
                var pubDate: String? = null
                while (pubDate == null && page.size < MAX_PAGE_BYTES) {
                    val isMore = source.request(PAGE_STEP_BYTES)
                    page.write(source.buffer, minOf(source.buffer.size, PAGE_STEP_BYTES))
                    pubDate = ArticleDates.fromPage(page.peek().readUtf8(), item.link)
                    if (!isMore) break
                }
                if (pubDate == null) {
                    withoutDate.add(item.id)
                    Log.w("DateRepository", "No date on ${item.link}")
                }
                Page(page.readUtf8(), pubDate)
            }
        } catch (e: IOException) {
            Log.w("DateRepository", "No date from ${item.source}: ${e.message}") // tried again at the next refresh
            null
        }
    }
}
