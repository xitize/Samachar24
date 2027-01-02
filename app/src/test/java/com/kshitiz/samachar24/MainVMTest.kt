package com.kshitiz.samachar24

import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.repository.NewsRepository
import com.kshitiz.samachar24.data.repository.PictureRepository
import com.kshitiz.samachar24.ui.state.UiState
import com.kshitiz.samachar24.ui.viewmodel.MainVM
import com.kshitiz.samachar24.usecase.FeedItem
import com.kshitiz.samachar24.usecase.FeedsUrl
import com.kshitiz.samachar24.usecase.SourceFilter
import com.prof18.rssparser.model.RssItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
    private val pictures: PictureRepository = mock {
        on { widePictures } doReturn MutableStateFlow(emptySet())
    }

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
            on { getSourceFilter() } doReturn SourceFilter(emptyList(), emptySet(), "ALL")
            on { getSavedArticles() } doReturn flowOf(emptyList())
            on { getReadArticleIds() } doReturn emptySet()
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
        val vm = MainVM(mockRepository, pictures)
        assertEquals(MainVM.CATEGORY_ALL, vm.selectedCategory.value)

        vm.selectCategory("Sports")
        assertEquals("Sports", vm.selectedCategory.value)
    }

    @Test
    fun setSearchQueryUpdatesQueryState() = runTest {
        val vm = MainVM(mockRepository, pictures)
        assertEquals("", vm.searchQuery.value)

        vm.setSearchQuery("काठमाडौँ")
        assertEquals("काठमाडौँ", vm.searchQuery.value)
    }

    @Test
    fun selectPradeshUpdatesPradeshState() = runTest {
        val vm = MainVM(mockRepository, pictures)
        assertEquals("all", vm.selectedPradesh.value)

        vm.selectPradesh("gandaki")
        assertEquals("gandaki", vm.selectedPradesh.value)
    }

    @Test
    fun newsFlowEmitsSuccessAfterDbLoads() = runTest {
        val vm = MainVM(mockRepository, pictures)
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
            on { getSourceFilter() } doReturn SourceFilter(emptyList(), emptySet(), "ALL")
            on { getSavedArticles() } doReturn flowOf(emptyList())
            on { getReadArticleIds() } doReturn emptySet()
            onBlocking { refreshFeeds(any()) } doReturn Result.success(0)
        }
        val vm = MainVM(emptyRepo, pictures)
        backgroundScope.launch { vm.news.collect {} }
        vm.refresh(forceRefresh = true)
        val state = vm.news.value
        assertTrue("Expected UiState.Loading while refreshing empty DB but got $state", state is UiState.Loading)
    }

    private fun repositoryWith(
        articles: List<NewsItem>,
        saved: List<NewsItem> = emptyList(),
        disabledIds: Set<String> = emptySet()
    ): NewsRepository = mock {
        on { getAllNewsFromDb() } doReturn flowOf(articles)
        on { getSavedArticles() } doReturn flowOf(saved)
        on { getSourceFilter() } doReturn SourceFilter(FeedsUrl.nepaliFeeds, disabledIds, FeedItem.LANG_NP)
        on { getReadArticleIds() } doReturn emptySet()
        on { getPradeshFilter() } doReturn "all"
        onBlocking { refreshFeeds(any()) } doReturn Result.success(0)
    }

    private suspend fun MainVM.sourcesIn(category: String): Set<String?> {
        selectCategory(category)
        val state = news.first { it is UiState.Success } as UiState.Success
        return state.data.flatMap { it.allItems }.map { it.source }.toSet()
    }

    @Test
    fun techTabShowsEnglishTechSourcesWhenLanguageIsNepali() = runTest {
        val articles = listOf(newsItem("1", "Techmandu"), newsItem("2", "The Rising Nepal"))
        assertEquals(setOf("Techmandu"), MainVM(repositoryWith(articles), pictures).sourcesIn(FeedItem.CATEGORY_TECH))
        assertEquals(emptySet<String>(), MainVM(repositoryWith(articles), pictures).sourcesIn(MainVM.CATEGORY_ALL))
    }

    @Test
    fun techTabHidesDisabledSources() = runTest {
        val repository = repositoryWith(listOf(newsItem("1", "Techmandu")), disabledIds = setOf("techmandu"))
        assertEquals(emptySet<String>(), MainVM(repository, pictures).sourcesIn(FeedItem.CATEGORY_TECH))
    }

    @Test
    fun savedArticlesDoNotDependOnTheRecentFeed() = runTest {
        val vm = MainVM(repositoryWith(articles = emptyList(), saved = listOf(newsItem("old", "Lokaantar", "पुरानो"))), pictures)
        assertEquals(listOf("old"), vm.savedClusters.first { it != null }?.map { it.lead.id })

        vm.setSearchQuery("नभेटिने")
        assertTrue(vm.savedClusters.first { it?.isEmpty() == true }!!.isEmpty())
    }

    @Test
    fun searchTagsCountTheStoriesTheyFind() = runTest {
        val articles = listOf(
            newsItem("1", "Online Khabar", "नेपाली क्रिकेट टोली घोषणा"),
            newsItem("2", "Nepal Khabar", "क्रिकेटमा नेपालको जित"),
            newsItem("3", "Lokaantar", "क्रिकेट मैदान निर्माण")
        )
        val vm = MainVM(repositoryWith(articles, disabledIds = setOf("lokaantar")), pictures)
        val tag = vm.trendingTags.first { it.isNotEmpty() }.single()
        assertEquals("#क्रिकेट", tag.name)
        assertEquals(2, tag.count)

        vm.setSearchQuery(tag.keyword)
        val state = vm.news.first { it is UiState.Success } as UiState.Success
        assertEquals(setOf("1", "2"), state.data.flatMap { it.allItems }.map { it.id }.toSet())
    }
}
