package com.kshitiz.samachar24.data.repository

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import com.bumptech.glide.Glide
import com.kshitiz.samachar24.data.local.dao.NewsDao
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.ui.model.StoryCluster
import com.kshitiz.samachar24.util.PreviewPicture
import com.kshitiz.samachar24.util.SharedPrefManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Finds pictures for stories whose feed has none or only a small one, and learns which are large. */
@Singleton
class PictureRepository @Inject constructor(
    private val dao: NewsDao,
    okHttpClient: OkHttpClient,
    @param:ApplicationContext private val context: Context
) {
    private companion object {
        /** Their feeds only carry thumbnails of 150 to 400 pixels. */
        val sourcesWithSmallPictures = setOf("BBC Nepali", "Karobar Daily", "Khabarhub", "Khabarhub EN")

        /** Pages name their picture near the top, so the rest isn't downloaded. */
        const val PAGE_START_BYTES = 64L * 1024L
        const val PARALLEL_LOOKUPS = 6

        /** After this many pages without a picture, a source is left alone until the app restarts. */
        const val MAX_MISSES = 4
        const val MIN_WIDE_PIXELS = 600
        const val MEASURE_TIMEOUT_SECONDS = 15L
    }

    private val client by lazy { okHttpClient.newBuilder().callTimeout(6, TimeUnit.SECONDS).build() }
    private val prefs by lazy { SharedPrefManager(context) }

    private val triedArticles = ConcurrentHashMap.newKeySet<String>()
    private val missesBySource = ConcurrentHashMap<String, Int>()
    private val measured = ConcurrentHashMap.newKeySet<String>()

    private val _widePictures by lazy { MutableStateFlow(prefs.getWidePictures()) }

    /** Addresses of pictures that are sharp enough to fill the width of the screen. */
    val widePictures: StateFlow<Set<String>> get() = _widePictures.asStateFlow()

    /** Looks at the article pages of stories that need a picture. Each article is tried once. */
    suspend fun findMissing(clusters: List<StoryCluster>) = withContext(Dispatchers.IO) {
        // Small groups, so that one slow site doesn't hold back the other pictures
        clusters.filter { needsPicture(it.lead) }.chunked(PARALLEL_LOOKUPS).forEach { group ->
            val found = coroutineScope {
                group.map { async { findForCluster(it) } }.awaitAll().filterNotNull().toMap()
            }
            if (found.isNotEmpty()) dao.updateImageUrls(found)
        }
    }

    /**
     * Outlets sometimes replace a picture after publishing, and the old address stops working.
     * Feeds with small pictures are left out, because a larger one may have been found since.
     */
    suspend fun updateReplaced(fromFeeds: List<NewsItem>) {
        val current = fromFeeds
            .filter { it.imageUrl.isNotBlank() && it.source !in sourcesWithSmallPictures }
            .associate { it.id to it.imageUrl }
        dao.updateImageUrls(current)
    }

    /** Uses a page that was downloaded anyway. */
    suspend fun saveFromPage(articleId: String, html: String, url: String) {
        val item = dao.getNewsItemById(articleId)?.takeIf(::needsPicture) ?: return
        triedArticles.add(articleId)
        pictureFromPage(item, html, url)?.let { dao.updateImageUrl(articleId, it) }
    }

    /** Downloads pictures into Glide's cache, where the list loads them from, and reads their size. */
    suspend fun measure(pictures: List<String>) = withContext(Dispatchers.IO) {
        val wide = coroutineScope {
            pictures.distinct()
                .filter { it !in _widePictures.value && measured.add(it) }
                .map { url -> async { url.takeIf(::isWide) } }
                .awaitAll()
                .filterNotNull()
        }
        if (wide.isNotEmpty()) {
            prefs.addWidePictures(wide)
            _widePictures.update { it + wide }
        }
    }

    private fun needsPicture(item: NewsItem): Boolean =
        item.picture == null ||
            item.source in sourcesWithSmallPictures && item.picture == item.rssItem?.image

    private suspend fun findForCluster(cluster: StoryCluster): Pair<String, String>? {
        // Another outlet's picture will do when the lead has none at all
        val candidates = if (cluster.lead.picture == null) cluster.allItems else listOf(cluster.lead)
        return candidates.firstNotNullOfOrNull { item -> lookUp(item)?.let { item.id to it } }
    }

    private suspend fun lookUp(item: NewsItem): String? {
        val source = item.source.orEmpty()
        if (item.link.isBlank() || (missesBySource[source] ?: 0) >= MAX_MISSES) return null
        if (!triedArticles.add(item.id)) return null
        return try {
            val request = Request.Builder()
                .url(item.link)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                .cacheControl(CacheControl.Builder().noStore().build())
                .build()
            val pageStart = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body.source()
                body.request(PAGE_START_BYTES)
                body.buffer.readUtf8(minOf(body.buffer.size, PAGE_START_BYTES))
            }
            pictureFromPage(item, pageStart, item.link).also { picture ->
                if (picture == null) missesBySource.merge(source, 1, Int::plus) else missesBySource.remove(source)
            }
        } catch (e: IOException) {
            Log.w("PictureRepository", "No picture from ${item.source}: ${e.message}")
            triedArticles.remove(item.id) // offline or slow: try again when it's next on screen
            null
        } catch (_: IllegalArgumentException) {
            null // not a valid address
        }
    }

    /** A picture shared by several articles is the outlet's own default, not a news picture. */
    private suspend fun pictureFromPage(item: NewsItem, html: String, url: String): String? =
        PreviewPicture.find(html, url)
            ?.takeUnless { dao.isPictureUsedByAnother(it, item.source.orEmpty(), item.id) }

    private fun isWide(url: String): Boolean = runCatching {
        val file = Glide.with(context).asFile().load(url).submit().get(MEASURE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, size)
        size.outWidth >= MIN_WIDE_PIXELS && size.outWidth > size.outHeight
    }.getOrElse {
        measured.remove(url)
        false
    }
}
