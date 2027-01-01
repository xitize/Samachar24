import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.data.repository.LiveMediaRepository
import com.kshitiz.samachar24.service.ArticleTtsManager
import com.kshitiz.samachar24.service.PlaybackState
import com.kshitiz.samachar24.service.RadioPlayerManager
import com.kshitiz.samachar24.ui.viewmodel.LiveMediaVM
import com.kshitiz.samachar24.util.SharedPrefManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class LiveMediaVMTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var mockRepository: LiveMediaRepository
    private lateinit var mockPlayerManager: RadioPlayerManager
    private lateinit var mockArticleTtsManager: ArticleTtsManager
    private lateinit var mockPrefs: SharedPrefManager
    private lateinit var viewModel: LiveMediaVM
    private val playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)

    private val sampleRadio = LiveMediaSource(
        id = "test_radio",
        title = "Test Radio",
        subtitle = "90.0 MHz",
        streamUrl = "https://example.com/radio.mp3",
        logoUrl = "https://example.com/logo.png",
        type = MediaType.FM_RADIO
    )

    private val sampleTv = LiveMediaSource(
        id = "test_tv",
        title = "Test TV",
        subtitle = "Live News",
        streamUrl = "https://example.com/tv.m3u8",
        logoUrl = "https://example.com/logo.png",
        type = MediaType.LIVE_TV,
        isHls = true
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        mockRepository = mock()
        mockPlayerManager = mock()
        mockArticleTtsManager = mock()
        mockPrefs = mock()

        whenever(mockPlayerManager.currentSource).thenReturn(kotlinx.coroutines.flow.MutableStateFlow(null))
        whenever(mockPlayerManager.playbackState).thenReturn(playbackState)
        whenever(mockRepository.getRadioStations()).thenReturn(listOf(sampleRadio))
        whenever(mockRepository.getTvChannels()).thenReturn(listOf(sampleTv))
        kotlinx.coroutines.runBlocking {
            whenever(mockRepository.refreshRemoteCatalog()).thenReturn(false)
        }
        whenever(mockPrefs.getFavoriteLiveMediaIds()).thenReturn(emptySet())

        viewModel = LiveMediaVM(mockRepository, mockPlayerManager, mockArticleTtsManager, mockPrefs)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadMediaSources_populatesRadioAndTvFlows() {
        assertEquals(1, viewModel.radioStations.value.size)
        assertEquals("Test Radio", viewModel.radioStations.value.first().title)

        assertEquals(1, viewModel.tvChannels.value.size)
        assertEquals("Test TV", viewModel.tvChannels.value.first().title)
    }

    @Test
    fun setFilter_updatesSelectedFilterFlow() {
        assertEquals("ALL", viewModel.selectedFilter.value)

        viewModel.setFilter("RADIO")
        assertEquals("RADIO", viewModel.selectedFilter.value)

        viewModel.setFilter("TV")
        assertEquals("TV", viewModel.selectedFilter.value)
    }

    @Test
    fun playMedia_delegatesToPlayerManager() {
        viewModel.playMedia(sampleRadio)
        verify(mockPlayerManager).play(sampleRadio)
    }

    @Test
    fun togglePlayPause_delegatesToPlayerManager() {
        viewModel.togglePlayPause()
        verify(mockPlayerManager).togglePlayPause()
    }

    @Test
    fun stopMedia_delegatesToPlayerManager() {
        viewModel.stopMedia()
        verify(mockPlayerManager).stop()
    }

    @Test
    fun toggleFavorite_floatsFavoriteStationToTop() {
        val radio2 = sampleRadio.copy(id = "radio_2", title = "Second Radio")
        whenever(mockRepository.getRadioStations()).thenReturn(listOf(sampleRadio, radio2))
        whenever(mockPrefs.getFavoriteLiveMediaIds()).thenReturn(setOf("radio_2"))

        viewModel.toggleFavorite("radio_2")

        verify(mockPrefs).toggleFavoriteLiveMedia("radio_2")
        assertEquals("radio_2", viewModel.radioStations.value.first().id)
    }

    @Test
    fun sleepTimer_delegatesToPlayerManager() {
        viewModel.startSleepTimer(30)
        verify(mockPlayerManager).startSleepTimer(30)

        viewModel.cancelSleepTimer()
        verify(mockPlayerManager).cancelSleepTimer()
    }

    @Test
    fun streamHealth_showsOnlyKnownResults() = runTest(testDispatcher) {
        whenever(mockRepository.verifyStreamHealth(sampleRadio.streamUrl)).thenReturn(false)
        whenever(mockRepository.verifyStreamHealth(sampleTv.streamUrl)).thenReturn(null)

        viewModel.checkHealthForAllStreams()
        advanceUntilIdle()

        assertEquals(mapOf("test_radio" to false), viewModel.streamHealthMap.value)
    }

    @Test
    fun streamHealth_neverMarksAPlayingStationOffline() = runTest(testDispatcher) {
        whenever(mockRepository.verifyStreamHealth(sampleRadio.streamUrl)).thenReturn(false)
        viewModel.checkHealthForAllStreams()
        advanceUntilIdle()

        playbackState.value = PlaybackState.Playing(sampleRadio)

        assertEquals(true, viewModel.streamHealthMap.value["test_radio"])
    }
}
