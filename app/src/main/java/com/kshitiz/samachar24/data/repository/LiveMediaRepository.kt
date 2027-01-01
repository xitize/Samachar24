package com.kshitiz.samachar24.data.repository

import com.google.gson.Gson
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.util.SharedPrefManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.ProtocolException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LiveMediaRepository @Inject constructor(
    private val prefs: SharedPrefManager,
    private val okHttpClient: OkHttpClient
) {
    companion object {
        const val REMOTE_CATALOG_URL =
            "https://raw.githubusercontent.com/xitize/Samachar24New/master/live_media_catalog.json"
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val HTTP_UNAVAILABLE = 503
    }

    private data class CatalogPayload(
        val version: Int = 1,
        val radio: List<CatalogEntry> = emptyList(),
        val tv: List<CatalogEntry> = emptyList()
    )

    private data class CatalogEntry(
        val id: String = "",
        val title: String = "",
        val subtitle: String = "",
        val streamUrl: String = "",
        val logoUrl: String = "",
        val isHls: Boolean = false,
        val category: String = "General"
    )

    private val gson = Gson()

    @Volatile
    private var remoteRadio: List<LiveMediaSource>? = null

    @Volatile
    private var remoteTv: List<LiveMediaSource>? = null

    fun loadCachedCatalog() {
        val json = prefs.getCachedLiveMediaCatalogJson() ?: return
        applyCatalogJson(json)
    }

    suspend fun refreshRemoteCatalog(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(REMOTE_CATALOG_URL).build()
            val json = okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching false
                response.body.string()
            }
            val applied = applyCatalogJson(json)
            if (applied) {
                prefs.saveCachedLiveMediaCatalogJson(json)
            }
            applied
        }.getOrDefault(false)
    }

    private fun applyCatalogJson(json: String): Boolean {
        return runCatching {
            val payload = gson.fromJson(json, CatalogPayload::class.java) ?: return false
            val radio = payload.radio
                .filter { it.id.isNotBlank() && it.title.isNotBlank() && it.streamUrl.startsWith("http") }
                .map {
                    LiveMediaSource(
                        id = it.id,
                        title = it.title,
                        subtitle = it.subtitle,
                        streamUrl = it.streamUrl,
                        logoUrl = it.logoUrl,
                        type = MediaType.FM_RADIO,
                        isHls = it.isHls,
                        category = it.category
                    )
                }
            val tv = payload.tv
                .filter { it.id.isNotBlank() && it.title.isNotBlank() && it.streamUrl.startsWith("http") }
                .map {
                    LiveMediaSource(
                        id = it.id,
                        title = it.title,
                        subtitle = it.subtitle,
                        streamUrl = it.streamUrl,
                        logoUrl = it.logoUrl,
                        type = MediaType.LIVE_TV,
                        isHls = it.isHls,
                        category = it.category
                    )
                }
            if (radio.isNotEmpty()) remoteRadio = radio
            if (tv.isNotEmpty()) remoteTv = tv
            radio.isNotEmpty() || tv.isNotEmpty()
        }.getOrDefault(false)
    }

    fun getRadioStations(): List<LiveMediaSource> {
        val removed = prefs.getRemovedLiveMediaIds()
        val customRadio = prefs.getCustomLiveMedia().filter { it.type == MediaType.FM_RADIO && it.id !in removed }
        val base = remoteRadio?.takeIf { it.isNotEmpty() } ?: builtinRadioStations
        val builtin = base.filterNot { it.id in removed }
        return customRadio + builtin
    }

    fun getTvChannels(): List<LiveMediaSource> {
        val removed = prefs.getRemovedLiveMediaIds()
        val customTv = prefs.getCustomLiveMedia().filter { it.type == MediaType.LIVE_TV && it.id !in removed }
        val base = remoteTv?.takeIf { it.isNotEmpty() } ?: builtinTvChannels
        val builtin = base.filterNot { it.id in removed }
        return customTv + builtin
    }

    /**
     * Opens the stream as a player would, since many radio servers refuse HEAD requests.
     *
     * @return whether the stream is available, or null if the server's answer doesn't say.
     */
    suspend fun verifyStreamHealth(url: String): Boolean? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .cacheControl(CacheControl.Builder().noStore().build())
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> true
                    response.code == HTTP_TOO_MANY_REQUESTS || response.code == HTTP_UNAVAILABLE -> null // busy
                    else -> false
                }
            }
        } catch (_: ProtocolException) {
            null // old Shoutcast servers answer "ICY 200 OK", which the player understands but OkHttp doesn't
        } catch (_: IOException) {
            false
        } catch (_: IllegalArgumentException) {
            false // not a valid address
        }
    }

    private val builtinRadioStations = listOf(
            LiveMediaSource(
                id = "radio_kantipur",
                title = "Radio Kantipur",
                subtitle = "96.1 MHz • Kathmandu",
                streamUrl = "https://radio-broadcast.ekantipur.com/stream",
                logoUrl = "https://www.google.com/s2/favicons?domain=radiokantipur.com&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "News"
            ),
            LiveMediaSource(
                id = "radio_nepal",
                title = "Radio Nepal",
                subtitle = "100.0 MHz • National Broadcaster",
                streamUrl = "https://stream1.radionepal.gov.np/live/",
                logoUrl = "https://www.google.com/s2/favicons?domain=radionepal.gov.np&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "National"
            ),
            LiveMediaSource(
                id = "bbc_nepali",
                title = "BBC Nepali",
                subtitle = "103.0 MHz • World Service",
                streamUrl = "https://stream.live.vc.bbcmedia.co.uk/bbc_nepali_radio",
                logoUrl = "https://www.google.com/s2/favicons?domain=bbc.com&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "News"
            ),
            LiveMediaSource(
                id = "hits_fm",
                title = "Hits FM 91.2",
                subtitle = "91.2 MHz • Kathmandu",
                streamUrl = "https://usa15.fastcast4u.com/proxy/hitsfm912?mp=/1",
                logoUrl = "https://www.google.com/s2/favicons?domain=hitsfm.com.np&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "General"
            ),
            LiveMediaSource(
                id = "cin_khabar",
                title = "CIN Khabar",
                subtitle = "ACORAB • Community Info Network",
                streamUrl = "https://streaming.softnep.net:10996/;stream.nsv&type=mp3&volume=60",
                logoUrl = "https://www.google.com/s2/favicons?domain=cindaily.com&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "News"
            ),
            LiveMediaSource(
                id = "kalika_fm",
                title = "Kalika FM 95.2",
                subtitle = "95.2 MHz • Chitwan",
                streamUrl = "https://streaming.softnep.net:10828/stream",
                logoUrl = "https://www.google.com/s2/favicons?domain=kalikafm.com.np&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "General"
            ),
            LiveMediaSource(
                id = "capital_fm",
                title = "Capital FM 92.4",
                subtitle = "92.4 MHz • Kathmandu",
                streamUrl = "https://streaming.softnep.net:10982/stream.nsv&type=mp3&volume=10",
                logoUrl = "https://www.google.com/s2/favicons?domain=capitalfm.com.np&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "General"
            ),
            LiveMediaSource(
                id = "radio_thaha_sanchar",
                title = "Radio Thaha Sanchar",
                subtitle = "99.6 MHz • Kathmandu",
                streamUrl = "https://streaming.softnep.net:10988/;stream.nsv&type=mp3",
                logoUrl = "https://www.google.com/s2/favicons?domain=thahakhabar.com&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "News"
            ),
            LiveMediaSource(
                id = "radio_himalaya",
                title = "Radio Himalaya",
                subtitle = "Evergreen Nepali Radio",
                streamUrl = "https://live.itech.host/himalayaradio",
                logoUrl = "https://www.google.com/s2/favicons?domain=radiohimalaya.com&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "General"
            ),
            LiveMediaSource(
                id = "butwal_fm",
                title = "Butwal FM",
                subtitle = "94.4 MHz • Butwal",
                streamUrl = "https://streaming.softnep.net:10994/;stream.nsv",
                logoUrl = "https://www.google.com/s2/favicons?domain=butwalfm.org.np&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "Community"
            ),
            LiveMediaSource(
                id = "krishnasar_fm",
                title = "Krishnasar FM",
                subtitle = "94.0 MHz • Nepalgunj",
                streamUrl = "https://live.itech.host:8434/stream",
                logoUrl = "https://www.google.com/s2/favicons?domain=krishnasarfm.com.np&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "Community"
            ),
            LiveMediaSource(
                id = "vijaya_fm",
                title = "Vijaya FM",
                subtitle = "101.6 MHz • Nawalparasi",
                streamUrl = "https://live.itech.host:3320/stream",
                logoUrl = "https://www.google.com/s2/favicons?domain=vijayafm.org.np&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "Community"
            ),
            LiveMediaSource(
                id = "swadesh_fm",
                title = "Swadesh FM",
                subtitle = "93.2 MHz • Chitwan",
                streamUrl = "http://216.55.141.189:8653/stream?type=http",
                logoUrl = "https://www.google.com/s2/favicons?domain=swadeshfm.com&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "General"
            ),
            LiveMediaSource(
                id = "bfbs_gurkha",
                title = "BFBS Gurkha Radio",
                subtitle = "Gurkha Forces Radio • AAC",
                streamUrl = "https://listen-ssvcbfbs.sharp-stream.com/ssvcbfbs3.aac",
                logoUrl = "https://www.google.com/s2/favicons?domain=radio.bfbs.com&sz=128",
                type = MediaType.FM_RADIO,
                isHls = false,
                category = "General"
            )
        )

    private val builtinTvChannels = listOf(
            LiveMediaSource(
                id = "capital_tv",
                title = "Capital TV HD",
                subtitle = "Live News & Current Affairs • Adaptive",
                streamUrl = "https://streaming.tvnepal.com:19360/capitaltv/capitaltv.m3u8",
                logoUrl = "https://i.imgur.com/hb4bq1t.png",
                type = MediaType.LIVE_TV,
                isHls = true,
                category = "News"
            ),
            LiveMediaSource(
                id = "indigenous_tv",
                title = "Indigenous Television",
                subtitle = "News & Cultural Affairs • 720p",
                streamUrl = "https://np.truestreamz.com/broadcaster/INDIGENOUSmob.stream/playlist.m3u8",
                logoUrl = "https://i.ibb.co/2MByL1X/indigenous-television.png",
                type = MediaType.LIVE_TV,
                isHls = true,
                category = "General"
            ),
            LiveMediaSource(
                id = "tv_today_janakpur",
                title = "TV Today Janakpur",
                subtitle = "Regional News & Entertainment",
                streamUrl = "https://tvtoday.rpmc.com.np/hls/bipashatech/1_2/index.m3u8",
                logoUrl = "https://i.imgur.com/5fZF69m.png",
                type = MediaType.LIVE_TV,
                isHls = true,
                category = "Regional News"
            ),
            LiveMediaSource(
                id = "nepal_1",
                title = "Nepal 1",
                subtitle = "Nepali Entertainment & News • 576p",
                streamUrl = "https://cdn.pishow.tv/ott/live/1490/master.m3u8",
                logoUrl = "https://i.ibb.co/bMZpdbYJ/Nepal-1.png",
                type = MediaType.LIVE_TV,
                isHls = true,
                category = "Entertainment"
            ),
            LiveMediaSource(
                id = "mithila_nepal_tv",
                title = "Mithila Nepal TV",
                subtitle = "Regional News & Culture • 1080p",
                streamUrl = "http://150.107.205.212:1935/live/mithila/playlist.m3u8?DVR=",
                logoUrl = "https://i.ibb.co/CWn3fH9/1689333550464.jpg",
                type = MediaType.LIVE_TV,
                isHls = true,
                category = "Regional News"
            ),
            LiveMediaSource(
                id = "divya_darshan_tv",
                title = "Divya Darshan TV HD",
                subtitle = "Spiritual & Cultural • 1080p",
                streamUrl = "https://live.divyadarshantv.com/hls/0/stream.m3u8",
                logoUrl = "https://i.ibb.co/WWn5gFnp/Divya-Darshan-TV-HD.png",
                type = MediaType.LIVE_TV,
                isHls = true,
                category = "Cultural"
            )
        )
}
