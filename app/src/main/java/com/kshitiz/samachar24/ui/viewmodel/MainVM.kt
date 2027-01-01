package com.kshitiz.samachar24.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.repository.NewsRepository
import com.kshitiz.samachar24.ui.model.StoryCluster
import com.kshitiz.samachar24.ui.model.StoryClusterer
import com.kshitiz.samachar24.ui.state.UiState
import com.kshitiz.samachar24.usecase.FeedItem
import com.kshitiz.samachar24.util.Pradesh
import com.kshitiz.samachar24.util.SharedPrefManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class TopicTag(
    val keyword: String,
    val name: String,
    val count: Int
)

@HiltViewModel
class MainVM @Inject constructor(private val repository: NewsRepository) : ViewModel() {

    companion object {
        const val CATEGORY_ALL = "All"
    }

    private val _allArticles = MutableStateFlow<List<NewsItem>>(emptyList())
    private val _loadError = MutableStateFlow<String?>(null)
    private val _hasLoadedOnce = MutableStateFlow(false)

    private val _selectedCategory = MutableStateFlow(CATEGORY_ALL)
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedPradesh = MutableStateFlow(repository.getPradeshFilter() ?: "all")
    val selectedPradesh: StateFlow<String> = _selectedPradesh.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _filterVersion = MutableStateFlow(0)

    // Start with _isRefreshing = true because init {} calls refresh() immediately on startup.
    private val _isRefreshing = MutableStateFlow(true)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _cachedCount = MutableStateFlow(0)
    val cachedCount: StateFlow<Int> = _cachedCount.asStateFlow()

    private val _readIds = MutableStateFlow(repository.getReadArticleIds())
    val readIds: StateFlow<Set<String>> = _readIds.asStateFlow()

    val news: StateFlow<UiState> = combine(
        _allArticles,
        _selectedCategory,
        _selectedPradesh,
        _searchQuery,
        _isRefreshing,
        _loadError,
        _filterVersion
    ) { flows ->
        @Suppress("UNCHECKED_CAST")
        val articles = (flows[0] as? List<NewsItem>).orEmpty()
        val category = (flows[1] as? String) ?: CATEGORY_ALL
        val pradeshId = (flows[2] as? String) ?: "all"
        val query = (flows[3] as? String).orEmpty()
        val isRefreshing = (flows[4] as? Boolean) ?: false
        val loadError = flows[5] as? String

        if (loadError != null && articles.isEmpty() && !isRefreshing) {
            UiState.Error(loadError)
        } else if (!_hasLoadedOnce.value || (articles.isEmpty() && isRefreshing)) {
            UiState.Loading
        } else {
            withContext(Dispatchers.Default) {
                val sources = repository.getSourceFilter()
                val targetPradesh = Pradesh.fromId(pradeshId)
                val trimmedQuery = query.trim().lowercase()

                val filtered = articles.filter { item ->
                    if (!sources.isEnabled(item.source)) return@filter false
                    val sourceCategory = sources.category(item.source)

                    val matchesCategory = when (category) {
                        FeedItem.CATEGORY_ENGLISH ->
                            sources.language(item.source) == SharedPrefManager.LANG_EN ||
                                sourceCategory == FeedItem.CATEGORY_ENGLISH

                        CATEGORY_ALL -> sources.matchesLanguage(item.source)

                        // Nepal's tech outlets publish in English, so the Nepali-only setting
                        // would otherwise hide every dedicated source in this tab.
                        FeedItem.CATEGORY_TECH ->
                            sourceCategory == FeedItem.CATEGORY_TECH ||
                                (sources.matchesLanguage(item.source) &&
                                    matchesCategorySmart(item, category, sourceCategory))

                        else -> sources.matchesLanguage(item.source) &&
                            matchesCategorySmart(item, category, sourceCategory)
                    }
                    if (!matchesCategory) return@filter false

                    if (targetPradesh != Pradesh.ALL) {
                        val detected = Pradesh.detectPradesh(item)
                        if (detected != targetPradesh) return@filter false
                    }

                    if (trimmedQuery.isNotEmpty()) {
                        val title = item.rssItem?.title.orEmpty().lowercase()
                        val source = item.source.orEmpty().lowercase()
                        val desc = item.rssItem?.description.orEmpty().lowercase()
                        val fullContent = item.fullContent.orEmpty().lowercase()
                        if (!(title.contains(trimmedQuery) || source.contains(trimmedQuery) || desc.contains(trimmedQuery) || fullContent.contains(trimmedQuery))) {
                            return@filter false
                        }
                    }
                    true
                }
                UiState.Success(StoryClusterer.cluster(filtered))
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    init {
        getNews()
        refresh(forceRefresh = false)
    }

    private fun getNews() = viewModelScope.launch {
        repository.getAllNewsFromDb()
            .catch { throwable ->
                _loadError.value = throwable.message.orEmpty()
            }
            .collect { items ->
                _hasLoadedOnce.value = true
                _loadError.value = null
                _cachedCount.value = items.size
                _allArticles.value = items
            }
    }

    private val savedArticles: StateFlow<List<NewsItem>?> = repository.getSavedArticles()
        .catch { throwable ->
            _errorMessage.value = throwable.message
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Saved articles matching the search, newest save first. Null until they have loaded. */
    val savedClusters: StateFlow<List<StoryCluster>?> = combine(savedArticles, _searchQuery) { saved, query ->
        val trimmedQuery = query.trim().lowercase()
        saved?.filter { item ->
            trimmedQuery.isEmpty() ||
                item.title.lowercase().contains(trimmedQuery) ||
                item.source.orEmpty().lowercase().contains(trimmedQuery)
        }?.map { StoryCluster(lead = it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val savedCount: StateFlow<Int> = savedArticles
        .map { it?.size ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun selectPradesh(pradeshId: String) {
        _selectedPradesh.value = pradeshId
        repository.setPradeshFilter(pradeshId)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun notifyFiltersChanged() {
        _readIds.value = repository.getReadArticleIds()
        _filterVersion.value += 1
    }

    fun refresh(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _isRefreshing.value = true
            val result = repository.refreshFeeds(forceRefresh = forceRefresh)
            result.onSuccess { count ->
                if (count > 0) {
                    val latest = repository.getTopLatest(250)
                    if (!latest.isNullOrEmpty()) {
                        _allArticles.value = latest
                    }
                }
            }
            result.onFailure { throwable ->
                _errorMessage.value = throwable.message.orEmpty()
            }
            _isRefreshing.value = false
        }
    }

    fun clearCache(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.clearCache()
            onDone()
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    /** Every source in use: custom ones plus the remote or built-in catalog. */
    fun getAllSources(): List<FeedItem> = repository.getAllSources()

    suspend fun getArticlesBySource(sourceName: String): List<NewsItem> {
        return repository.getArticlesBySource(sourceName)
    }

    val trendingClusters: StateFlow<List<StoryCluster>> = combine(
        _allArticles,
        _searchQuery,
        _filterVersion
    ) { articles, query, _ ->
        withContext(Dispatchers.Default) {
            val sources = repository.getSourceFilter()
            val trimmedQuery = query.trim().lowercase()
            val eligible = articles.filter { item ->
                val matchesQuery = trimmedQuery.isEmpty() ||
                    item.title.lowercase().contains(trimmedQuery) ||
                    item.source.orEmpty().lowercase().contains(trimmedQuery)
                sources.isVisible(item.source) && matchesQuery
            }
            StoryClusterer.cluster(eligible)
                .filter { it.totalSourceCount >= 2 }
                .sortedWith(
                    compareByDescending<StoryCluster> { it.totalSourceCount }
                        .thenByDescending { it.lead.publishedAt }
                )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trendingTags: StateFlow<List<TopicTag>> = combine(_allArticles, _filterVersion) { articles, _ ->
        withContext(Dispatchers.Default) {
            val predefined = mapOf(
                "नेप्से" to "#नेप्से",
                "सेयर" to "#सेयर बजार",
                "बजेट" to "#बजेट",
                "क्रिकेट" to "#क्रिकेट",
                "फुटबल" to "#फुटबल",
                "चुनाव" to "#चुनाव",
                "मौसम" to "#मौसम",
                "पर्यटन" to "#पर्यटन",
                "स्वास्थ्य" to "#स्वास्थ्य",
                "अदालत" to "#अदालत",
                "खेल" to "#खेलकुद",
                "प्रविधि" to "#प्रविधि"
            )
            val counts = mutableMapOf<String, Int>()
            val keyToDisplay = mutableMapOf<String, String>()
            articles.forEach { item ->
                val text = (item.title + " " + item.rssItem?.description.orEmpty()).lowercase()
                predefined.forEach { (keyword, display) ->
                    if (keyword in text) {
                        counts[keyword] = (counts[keyword] ?: 0) + 1
                        keyToDisplay[keyword] = display
                    }
                }
            }
            counts.entries
                .filter { it.value >= 1 }
                .sortedByDescending { it.value }
                .take(8)
                .map { TopicTag(keyword = it.key, name = keyToDisplay[it.key] ?: it.key, count = it.value) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun matchesCategorySmart(item: NewsItem, targetCategory: String, sourceCategory: String): Boolean {
        if (sourceCategory == targetCategory) return true

        val text = (item.title + " " + item.rssItem?.description.orEmpty() + " " + item.rssItem?.categories?.joinToString(" ").orEmpty()).lowercase()

        return when (targetCategory) {
            FeedItem.CATEGORY_BUSINESS -> {
                text.contains("अर्थ") || text.contains("वाणिज्य") ||
                text.contains("बजार") || text.contains("सेयर") ||
                text.contains("शेयर") || text.contains("नेप्से") ||
                text.contains("बैंक") || text.contains("करोड") ||
                text.contains("अर्ब") || text.contains("business") ||
                text.contains("economy") || text.contains("market")
            }
            FeedItem.CATEGORY_SPORTS -> {
                text.contains("खेल") || text.contains("खेलकुद") ||
                text.contains("क्रिकेट") || text.contains("फुटबल") ||
                text.contains("म्याच") || text.contains("कप्तान") ||
                text.contains("कप") || text.contains("प्रतियोगिता") ||
                text.contains("sports") || text.contains("cricket") ||
                text.contains("football")
            }
            FeedItem.CATEGORY_TECH -> {
                text.contains("प्रविधि") || text.contains("स्मार्टफोन") ||
                text.contains("एन्ड्रोइड") || text.contains("एआई") ||
                text.contains("सफ्टवेयर") || text.contains("आइटी") ||
                text.contains("सूचना प्रविधि") || text.contains("tech") ||
                text.contains("gadgets")
            }
            FeedItem.CATEGORY_HEALTH -> {
                text.contains("स्वास्थ्य") || text.contains("अस्पताल") ||
                text.contains("चिकित्सा") || text.contains("डाक्टर") ||
                text.contains("औषधि") || text.contains("रोग") ||
                text.contains("खोप") || text.contains("health") ||
                text.contains("medical") || text.contains("hospital")
            }
            FeedItem.CATEGORY_GENERAL -> true
            else -> false
        }
    }
}
