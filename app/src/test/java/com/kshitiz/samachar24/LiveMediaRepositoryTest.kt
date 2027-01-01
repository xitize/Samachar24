import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.data.repository.LiveMediaRepository
import com.kshitiz.samachar24.util.SharedPrefManager
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class LiveMediaRepositoryTest {

    private lateinit var mockPrefs: SharedPrefManager
    private lateinit var mockOkHttpClient: OkHttpClient
    private lateinit var repository: LiveMediaRepository

    @Before
    fun setup() {
        mockPrefs = mock()
        mockOkHttpClient = mock()
        whenever(mockPrefs.getRemovedLiveMediaIds()).thenReturn(emptySet())
        whenever(mockPrefs.getCustomLiveMedia()).thenReturn(emptyList())
        repository = LiveMediaRepository(mockPrefs, mockOkHttpClient)
    }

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

    /** A radio server that, like many real ones, refuses HEAD requests. */
    private fun healthWhenServerAnswers(code: Int): Boolean? {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(if (chain.request().method == "HEAD") 400 else code)
                .message("")
                .body("".toResponseBody())
                .build()
        }.build()
        return runBlocking { LiveMediaRepository(mockPrefs, client).verifyStreamHealth("https://example.com/stream") }
    }

    @Test
    fun streamHealthFollowsWhatAPlayerWouldGet() {
        assertEquals(true, healthWhenServerAnswers(200))
        assertEquals(false, healthWhenServerAnswers(404))
        assertNull("A busy server isn't offline", healthWhenServerAnswers(503))
    }
}
