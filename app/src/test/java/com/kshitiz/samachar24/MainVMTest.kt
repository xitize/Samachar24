package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.repository.NewsRepository
import com.kshitiz.samachar24.ui.state.UiState
import com.kshitiz.samachar24.ui.viewmodel.MainVM
import com.prof18.rssparser.model.RssItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@OptIn(ExperimentalCoroutinesApi::class)
class MainVMTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var mockRepository: NewsRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val newsItem1 = NewsItem(
            id = "1",
            source = "Online Khabar",
            title = "काठमाडौँमा नयाँ पार्क उद्घाटन",
            publishedAt = 1000L,
            rssItem = RssItem(
                guid = "1",
                title = "काठमाडौँमा नयाँ पार्क उद्घाटन",
                author = null,
                link = "https://example.com/1",
                pubDate = null,
                description = "विवरण",
                content = null,
                image = null,
                audio = null,
                video = null,
                sourceName = "Online Khabar",
                sourceUrl = null,
                categories = emptyList(),
                commentsUrl = null,
                rawEnclosure = null,
                itunesItemData = null,
                youtubeItemData = null
            )
        )
        mockRepository = mock {
            on { getAllNewsFromDb() } doReturn flowOf(listOf(newsItem1))
            on { getAllSources() } doReturn emptyList()
            on { getDisabledSourceIds() } doReturn emptySet()
            on { getBookmarkedIds() } doReturn emptySet()
            on { getReadArticleIds() } doReturn emptySet()
            on { getLanguageFilter() } doReturn "ALL"
            on { getPradeshFilter() } doReturn "all"
            onBlocking { refreshFeeds(any()) } doReturn Result.success(1)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun selectCategoryUpdatesSelectedCategoryState() = runTest {
        val vm = MainVM(mockRepository)
        assertEquals(MainVM.CATEGORY_ALL, vm.selectedCategory.value)

        vm.selectCategory("Sports")
        assertEquals("Sports", vm.selectedCategory.value)
    }

    @Test
    fun setSearchQueryUpdatesQueryState() = runTest {
        val vm = MainVM(mockRepository)
        assertEquals("", vm.searchQuery.value)

        vm.setSearchQuery("काठमाडौँ")
        assertEquals("काठमाडौँ", vm.searchQuery.value)
    }

    @Test
    fun selectPradeshUpdatesPradeshState() = runTest {
        val vm = MainVM(mockRepository)
        assertEquals("all", vm.selectedPradesh.value)

        vm.selectPradesh("gandaki")
        assertEquals("gandaki", vm.selectedPradesh.value)
    }

    @Test
    fun newsFlowEmitsSuccessAfterDbLoads() = runTest {
        val vm = MainVM(mockRepository)
        backgroundScope.launch { vm.news.collect {} }
        val state = vm.news.first { it is UiState.Success }
        assertTrue("Expected UiState.Success but got $state", state is UiState.Success)
        val successState = state as UiState.Success
        assertEquals(1, successState.data.size)
        assertEquals("Online Khabar", successState.data.first().lead.source)
    }

    @Test
    fun newsFlowEmitsLoadingWhenDbIsEmptyAndRefreshing() = runTest {
        val emptyRepo: NewsRepository = mock {
            on { getAllNewsFromDb() } doReturn flowOf(emptyList())
            on { getAllSources() } doReturn emptyList()
            on { getDisabledSourceIds() } doReturn emptySet()
            on { getBookmarkedIds() } doReturn emptySet()
            on { getReadArticleIds() } doReturn emptySet()
            on { getLanguageFilter() } doReturn "ALL"
            onBlocking { refreshFeeds(any()) } doReturn Result.success(0)
        }
        val vm = MainVM(emptyRepo)
        backgroundScope.launch { vm.news.collect {} }
        vm.refresh(forceRefresh = true)
        val state = vm.news.value
        assertTrue("Expected UiState.Loading while refreshing empty DB but got $state", state is UiState.Loading)
    }
}
