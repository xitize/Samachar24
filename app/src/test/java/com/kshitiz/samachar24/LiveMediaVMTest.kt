package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.data.repository.LiveMediaRepository
import com.kshitiz.samachar24.service.RadioPlayerManager
import com.kshitiz.samachar24.ui.viewmodel.LiveMediaVM
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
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
    private lateinit var viewModel: LiveMediaVM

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

        whenever(mockRepository.getRadioStations()).thenReturn(listOf(sampleRadio))
        whenever(mockRepository.getTvChannels()).thenReturn(listOf(sampleTv))

        viewModel = LiveMediaVM(mockRepository, mockPlayerManager)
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
}
