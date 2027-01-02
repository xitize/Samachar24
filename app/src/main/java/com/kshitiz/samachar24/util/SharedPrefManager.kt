package com.kshitiz.samachar24.util

import android.content.Context
import android.content.Context.MODE_PRIVATE
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import com.kshitiz.samachar24.data.model.PastAlert
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.kshitiz.samachar24.usecase.FeedItem

class SharedPrefManager(context: Context) {

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, MODE_PRIVATE)

    companion object {
        private const val PREF_NAME = "Samachar24Pref"
        private const val KEY_LAST_UPDATE_TIMESTAMP = "last_update_timestamp"
        private const val KEY_DISABLED_SOURCES = "disabled_sources"
        private const val KEY_BOOKMARKS = "bookmarked_article_ids"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_FONT_SIZE = "article_font_size"
        private const val KEY_READING_FONT = "reading_font_style"
        private const val KEY_REFRESH_INTERVAL_MINUTES = "refresh_interval_minutes"
        private const val KEY_SCHEDULED_SYNC_MINUTES = "scheduled_sync_minutes"
        private const val KEY_READ_ARTICLES = "read_article_ids"
        private const val KEY_READ_ARTICLES_ORDERED = "read_article_ids_ordered"
        private const val KEY_LANGUAGE_FILTER = "language_filter"
        private const val KEY_PRADESH_FILTER = "pradesh_location_filter"
        private const val KEY_CUSTOM_SOURCES = "custom_rss_sources"
        private const val KEY_REMOVED_SOURCES = "removed_builtin_sources"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color_enabled"
        private const val KEY_BREAKING_NOTIFS = "breaking_notifications_enabled"
        private const val KEY_PAST_ALERTS = "past_alerts"
        private const val MAX_PAST_ALERTS = 50
        private const val KEY_ALERTS_ASKED = "alert_permission_asked"
        private const val KEY_ALERT_BANNER_CLOSED_AT = "alert_banner_closed_at"
        private const val KEY_WIFI_PREFETCH = "wifi_prefetch_enabled"
        private const val KEY_NOTIFIED_CLUSTERS = "notified_cluster_keys"
        private const val KEY_NOTIFIED_ARTICLES = "notified_article_ids_ordered"
        private const val KEY_SOURCE_HEALTH = "source_health_map"
        private const val KEY_FAVORITE_LIVE_MEDIA = "favorite_live_media_ids"
        private const val KEY_LIVE_MEDIA_CATALOG_JSON = "live_media_catalog_json"
        private const val KEY_RSS_CATALOG_JSON = "rss_sources_catalog_json"
        private const val KEY_RSS_CATALOG_FETCHED_AT = "rss_sources_catalog_fetched_at"
        private const val KEY_CUSTOM_LIVE_MEDIA = "custom_live_media_sources"
        private const val KEY_REMOVED_LIVE_MEDIA = "removed_builtin_live_media_ids"

        const val THEME_SYSTEM = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        const val THEME_LIGHT = AppCompatDelegate.MODE_NIGHT_NO
        const val THEME_DARK = AppCompatDelegate.MODE_NIGHT_YES

        const val FONT_SMALL = 15f
        const val FONT_MEDIUM = 17f
        const val FONT_LARGE = 20f

        const val FONT_STYLE_SANS = "sans"
        const val FONT_STYLE_SERIF = "serif"

        const val REFRESH_15_MIN = 15
        const val REFRESH_30_MIN = 30
        const val REFRESH_60_MIN = 60
        const val REFRESH_MANUAL = 0

        const val LANG_ALL = "ALL"
        const val LANG_NP = "NP"
        const val LANG_EN = "EN"

        private const val MAX_READ_IDS = 500
        private const val MAX_NOTIFIED_IDS = 500
        private const val KEY_WIDE_PICTURES = "wide_pictures"
        private const val MAX_WIDE_PICTURES = 300

        /** Appends [ids] as the newest entries, then drops the oldest beyond [max]. */
        internal fun appendBounded(current: List<String>, ids: Collection<String>, max: Int): List<String> {
            val added = ids.toSet()
            return (current.filterNot { it in added } + added).takeLast(max)
        }
    }

    private val gson = Gson()

    fun saveString(key: String, value: String) {
        sharedPreferences.edit { putString(key, value) }
    }

    fun getString(key: String, defaultValue: String? = null): String? {
        return sharedPreferences.getString(key, defaultValue)
    }

    fun saveBoolean(key: String, value: Boolean) {
        sharedPreferences.edit { putBoolean(key, value) }
    }

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean {
        return sharedPreferences.getBoolean(key, defaultValue)
    }

    fun saveLong(key: String, value: Long) = sharedPreferences.edit { putLong(key, value) }

    fun getLong(key: String, defaultValue: Long = 0L): Long =
        sharedPreferences.getLong(key, defaultValue)

    fun getLastUpdateTimestamp(): Long = getLong(KEY_LAST_UPDATE_TIMESTAMP, 0L)

    fun setLastUpdateTimestamp(timestamp: Long) = saveLong(KEY_LAST_UPDATE_TIMESTAMP, timestamp)

    // Sources
    fun getDisabledSourceIds(): Set<String> {
        return sharedPreferences.getStringSet(KEY_DISABLED_SOURCES, emptySet())?.toSet() ?: emptySet()
    }

    fun setSourceEnabled(sourceId: String, enabled: Boolean) {
        val current = getDisabledSourceIds().toMutableSet()
        if (enabled) {
            current.remove(sourceId)
        } else {
            current.add(sourceId)
        }
        sharedPreferences.edit { putStringSet(KEY_DISABLED_SOURCES, current) }
    }

    fun setAllSourcesEnabled(allSourceIds: Collection<String>, enabled: Boolean) {
        val next = if (enabled) emptySet() else allSourceIds.toSet()
        sharedPreferences.edit { putStringSet(KEY_DISABLED_SOURCES, next) }
    }

    // Bookmarks live in Room. These only hand over IDs saved by older versions.
    fun getLegacyBookmarkIds(): Set<String> {
        return sharedPreferences.getStringSet(KEY_BOOKMARKS, emptySet())?.toSet() ?: emptySet()
    }

    fun clearLegacyBookmarkIds() = sharedPreferences.edit { remove(KEY_BOOKMARKS) }

    // Appearance
    fun getThemeMode(): Int = sharedPreferences.getInt(KEY_THEME_MODE, THEME_SYSTEM)

    fun setThemeMode(mode: Int) {
        sharedPreferences.edit { putInt(KEY_THEME_MODE, mode) }
    }

    fun getArticleFontSize(): Float = sharedPreferences.getFloat(KEY_FONT_SIZE, FONT_MEDIUM)

    fun setArticleFontSize(sizeSp: Float) {
        sharedPreferences.edit { putFloat(KEY_FONT_SIZE, sizeSp) }
    }

    fun getReadingFont(): String =
        sharedPreferences.getString(KEY_READING_FONT, FONT_STYLE_SANS) ?: FONT_STYLE_SANS

    fun setReadingFont(style: String) {
        sharedPreferences.edit { putString(KEY_READING_FONT, style) }
    }

    // Sync
    fun getRefreshIntervalMinutes(): Int =
        sharedPreferences.getInt(KEY_REFRESH_INTERVAL_MINUTES, REFRESH_30_MIN)

    fun setRefreshIntervalMinutes(minutes: Int) {
        sharedPreferences.edit { putInt(KEY_REFRESH_INTERVAL_MINUTES, minutes) }
    }

    /** The interval WorkManager was last given, or null if sync was never scheduled. */
    fun getScheduledSyncMinutes(): Int? =
        if (sharedPreferences.contains(KEY_SCHEDULED_SYNC_MINUTES)) {
            sharedPreferences.getInt(KEY_SCHEDULED_SYNC_MINUTES, REFRESH_30_MIN)
        } else {
            null
        }

    fun setScheduledSyncMinutes(minutes: Int) {
        sharedPreferences.edit { putInt(KEY_SCHEDULED_SYNC_MINUTES, minutes) }
    }

    // Read / Unread state
    fun getReadArticleIds(): Set<String> =
        getOrderedIds(KEY_READ_ARTICLES_ORDERED, KEY_READ_ARTICLES).toSet()

    fun markArticleRead(articleId: String) {
        appendOrderedIds(KEY_READ_ARTICLES_ORDERED, KEY_READ_ARTICLES, listOf(articleId), MAX_READ_IDS)
    }

    // A StringSet has no order, so trimming one drops arbitrary entries. These lists run oldest
    // to newest. legacyKey is the StringSet that older versions wrote.
    private fun getOrderedIds(key: String, legacyKey: String): List<String> {
        val json = sharedPreferences.getString(key, null)
            ?: return sharedPreferences.getStringSet(legacyKey, emptySet())?.toList().orEmpty()
        return runCatching { gson.fromJson(json, Array<String>::class.java).toList() }
            .getOrDefault(emptyList())
    }

    private fun appendOrderedIds(key: String, legacyKey: String, ids: Collection<String>, max: Int) {
        val updated = appendBounded(getOrderedIds(key, legacyKey), ids, max)
        sharedPreferences.edit {
            putString(key, gson.toJson(updated))
            remove(legacyKey)
        }
    }

    // Language filter (Default to Nepali for a clean, pure Devanagari main feed)
    fun getLanguageFilter(): String =
        sharedPreferences.getString(KEY_LANGUAGE_FILTER, LANG_NP) ?: LANG_NP

    fun setLanguageFilter(lang: String) {
        sharedPreferences.edit { putString(KEY_LANGUAGE_FILTER, lang) }
    }

    // Pradesh / Location filter
    fun getPradeshFilter(): String =
        sharedPreferences.getString(KEY_PRADESH_FILTER, "all") ?: "all"

    fun setPradeshFilter(pradeshId: String) {
        sharedPreferences.edit { putString(KEY_PRADESH_FILTER, pradeshId) }
    }

    // Custom RSS sources
    fun getCustomSources(): List<FeedItem> {
        val json = sharedPreferences.getString(KEY_CUSTOM_SOURCES, null) ?: return emptyList()
        return runCatching {
            val type = object : TypeToken<List<FeedItem>>() {}.type
            gson.fromJson<List<FeedItem>>(json, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun addCustomSource(source: FeedItem) {
        val current = getCustomSources().toMutableList()
        current.removeAll { it.url.equals(source.url, ignoreCase = true) || it.id == source.id }
        current.add(0, source)
        sharedPreferences.edit { putString(KEY_CUSTOM_SOURCES, gson.toJson(current)) }
    }

    fun removeCustomSource(sourceId: String) {
        val current = getCustomSources().filterNot { it.id == sourceId }
        sharedPreferences.edit { putString(KEY_CUSTOM_SOURCES, gson.toJson(current)) }
        setSourceEnabled(sourceId, true) // clean disabled set
    }

    // Removed Built-in Sources
    fun getRemovedSourceIds(): Set<String> {
        return sharedPreferences.getStringSet(KEY_REMOVED_SOURCES, emptySet())?.toSet() ?: emptySet()
    }

    fun removeBuiltInSource(sourceId: String) {
        val current = getRemovedSourceIds().toMutableSet()
        current.add(sourceId)
        sharedPreferences.edit { putStringSet(KEY_REMOVED_SOURCES, current) }
        setSourceEnabled(sourceId, false)
    }

    fun restoreBuiltInSources() {
        sharedPreferences.edit { remove(KEY_REMOVED_SOURCES) }
    }

    // Dynamic Color (Material You)
    fun isDynamicColorEnabled(): Boolean =
        sharedPreferences.getBoolean(KEY_DYNAMIC_COLOR, false)

    fun setDynamicColorEnabled(enabled: Boolean) {
        sharedPreferences.edit { putBoolean(KEY_DYNAMIC_COLOR, enabled) }
    }

    // Breaking News Notifications. On unless switched off; Android's own permission still applies.
    fun isBreakingNotificationsEnabled(): Boolean =
        sharedPreferences.getBoolean(KEY_BREAKING_NOTIFS, true)

    fun setBreakingNotificationsEnabled(enabled: Boolean) {
        sharedPreferences.edit { putBoolean(KEY_BREAKING_NOTIFS, enabled) }
    }

    fun wasAskedForAlerts(): Boolean = sharedPreferences.getBoolean(KEY_ALERTS_ASKED, false)

    fun setAskedForAlerts() {
        sharedPreferences.edit { putBoolean(KEY_ALERTS_ASKED, true) }
    }

    fun getAlertBannerClosedAt(): Long = sharedPreferences.getLong(KEY_ALERT_BANNER_CLOSED_AT, 0L)

    fun setAlertBannerClosedAt(timeMs: Long) {
        sharedPreferences.edit { putLong(KEY_ALERT_BANNER_CLOSED_AT, timeMs) }
    }

    // Smart Wi-Fi Pre-fetching
    fun isWifiPrefetchEnabled(): Boolean =
        sharedPreferences.getBoolean(KEY_WIFI_PREFETCH, true)

    fun setWifiPrefetchEnabled(enabled: Boolean) {
        sharedPreferences.edit { putBoolean(KEY_WIFI_PREFETCH, enabled) }
    }

    fun getNotifiedArticleIds(): Set<String> =
        getOrderedIds(KEY_NOTIFIED_ARTICLES, KEY_NOTIFIED_CLUSTERS).toSet()

    fun markArticlesNotified(articleIds: Collection<String>) {
        appendOrderedIds(KEY_NOTIFIED_ARTICLES, KEY_NOTIFIED_CLUSTERS, articleIds, MAX_NOTIFIED_IDS)
    }

    /** Newest first. */
    fun getPastAlerts(): List<PastAlert> =
        getStringList(KEY_PAST_ALERTS).mapNotNull(PastAlert::decode).asReversed()

    fun addPastAlert(alert: PastAlert) {
        val updated = appendBounded(getStringList(KEY_PAST_ALERTS), listOf(alert.encode()), MAX_PAST_ALERTS)
        sharedPreferences.edit { putString(KEY_PAST_ALERTS, gson.toJson(updated)) }
    }

    // Addresses of pictures known to be large enough for the full width, oldest first
    fun getWidePictures(): Set<String> = widePictureList().toSet()

    fun addWidePictures(pictures: Collection<String>) {
        val updated = appendBounded(widePictureList(), pictures, MAX_WIDE_PICTURES)
        sharedPreferences.edit { putString(KEY_WIDE_PICTURES, gson.toJson(updated)) }
    }

    private fun widePictureList(): List<String> = getStringList(KEY_WIDE_PICTURES)

    private fun getStringList(key: String): List<String> = sharedPreferences.getString(key, null)
        ?.let { json -> runCatching { gson.fromJson(json, Array<String>::class.java).toList() }.getOrNull() }
        .orEmpty()

    // Per-source health status
    data class SourceHealth(
        val lastSuccessMs: Long = 0L,
        val lastAttemptMs: Long = 0L,
        val itemCount: Int = 0,
        val lastError: String? = null
    )

    fun getSourceHealthMap(): Map<String, SourceHealth> {
        val json = sharedPreferences.getString(KEY_SOURCE_HEALTH, null) ?: return emptyMap()
        return runCatching {
            val type = object : TypeToken<Map<String, SourceHealth>>() {}.type
            gson.fromJson<Map<String, SourceHealth>>(json, type) ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    fun saveSourceHealthMap(healthMap: Map<String, SourceHealth>) {
        sharedPreferences.edit { putString(KEY_SOURCE_HEALTH, gson.toJson(healthMap)) }
    }

    // Favorites for Live FM & TV
    fun getFavoriteLiveMediaIds(): Set<String> {
        return sharedPreferences.getStringSet(KEY_FAVORITE_LIVE_MEDIA, emptySet())?.toSet() ?: emptySet()
    }

    fun toggleFavoriteLiveMedia(mediaId: String): Boolean {
        val current = getFavoriteLiveMediaIds().toMutableSet()
        val added = if (current.contains(mediaId)) {
            current.remove(mediaId)
            false
        } else {
            current.add(mediaId)
            true
        }
        sharedPreferences.edit { putStringSet(KEY_FAVORITE_LIVE_MEDIA, current) }
        return added
    }

    // Custom Live Media Streams
    fun getCustomLiveMedia(): List<com.kshitiz.samachar24.data.model.LiveMediaSource> {
        val json = sharedPreferences.getString(KEY_CUSTOM_LIVE_MEDIA, null) ?: return emptyList()
        return runCatching {
            val type = object : TypeToken<List<com.kshitiz.samachar24.data.model.LiveMediaSource>>() {}.type
            gson.fromJson<List<com.kshitiz.samachar24.data.model.LiveMediaSource>>(json, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun addCustomLiveMedia(source: com.kshitiz.samachar24.data.model.LiveMediaSource) {
        val current = getCustomLiveMedia().toMutableList()
        current.removeAll { it.id == source.id || it.streamUrl.equals(source.streamUrl, ignoreCase = true) }
        current.add(0, source)
        sharedPreferences.edit { putString(KEY_CUSTOM_LIVE_MEDIA, gson.toJson(current)) }
    }

    fun removeCustomLiveMedia(sourceId: String) {
        val current = getCustomLiveMedia().filterNot { it.id == sourceId }
        sharedPreferences.edit { putString(KEY_CUSTOM_LIVE_MEDIA, gson.toJson(current)) }
    }

    fun getRemovedLiveMediaIds(): Set<String> {
        return sharedPreferences.getStringSet(KEY_REMOVED_LIVE_MEDIA, emptySet())?.toSet() ?: emptySet()
    }

    fun removeBuiltInLiveMedia(sourceId: String) {
        val current = getRemovedLiveMediaIds().toMutableSet()
        current.add(sourceId)
        sharedPreferences.edit { putStringSet(KEY_REMOVED_LIVE_MEDIA, current) }
    }

    fun getCachedLiveMediaCatalogJson(): String? =
        sharedPreferences.getString(KEY_LIVE_MEDIA_CATALOG_JSON, null)

    fun saveCachedLiveMediaCatalogJson(json: String) {
        sharedPreferences.edit { putString(KEY_LIVE_MEDIA_CATALOG_JSON, json) }
    }

    fun getCachedRssCatalogJson(): String? =
        sharedPreferences.getString(KEY_RSS_CATALOG_JSON, null)

    fun saveCachedRssCatalogJson(json: String) {
        sharedPreferences.edit { putString(KEY_RSS_CATALOG_JSON, json) }
    }

    fun getRssCatalogFetchedAt(): Long = getLong(KEY_RSS_CATALOG_FETCHED_AT, 0L)

    fun setRssCatalogFetchedAt(timestamp: Long) = saveLong(KEY_RSS_CATALOG_FETCHED_AT, timestamp)

    fun clear() = sharedPreferences.edit { clear() }
}
