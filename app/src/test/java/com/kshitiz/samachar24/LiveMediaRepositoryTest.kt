package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.data.repository.LiveMediaRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveMediaRepositoryTest {

    private val repository = LiveMediaRepository()

    private val placeholderHosts = listOf(
        "test-streams.mux.dev",
        "content.jwplatform.com",
        "cph-p2p-msl.akamaized.net",
        "playertest.longtailvideo.com",
        "stream.zenolive.com"
    )

    @Test
    fun radioStationsAreUniqueAndContainNoPlaceholderUrls() {
        val stations = repository.getRadioStations()
        assertTrue(stations.isNotEmpty())
        assertEquals(stations.size, stations.map { it.id }.distinct().size)
        assertEquals(stations.size, stations.map { it.streamUrl }.distinct().size)
        stations.forEach { station ->
            assertEquals(MediaType.FM_RADIO, station.type)
            assertTrue(station.streamUrl.startsWith("http"))
            placeholderHosts.forEach { host ->
                assertFalse("Placeholder host $host found in ${station.title}", station.streamUrl.contains(host))
            }
        }
    }

    @Test
    fun tvChannelsAreUniqueHlsAndContainNoPlaceholderUrls() {
        val channels = repository.getTvChannels()
        assertTrue(channels.isNotEmpty())
        assertEquals(channels.size, channels.map { it.id }.distinct().size)
        assertEquals(channels.size, channels.map { it.streamUrl }.distinct().size)
        channels.forEach { channel ->
            assertEquals(MediaType.LIVE_TV, channel.type)
            assertTrue(channel.isHls)
            assertTrue(channel.streamUrl.contains(".m3u8"))
            placeholderHosts.forEach { host ->
                assertFalse("Placeholder host $host found in ${channel.title}", channel.streamUrl.contains(host))
            }
        }
    }
}
