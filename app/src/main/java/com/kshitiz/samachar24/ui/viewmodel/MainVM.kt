package com.kshitiz.samachar24.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.repository.NewsRepository
import com.kshitiz.samachar24.ui.model.StoryCluster
import com.kshitiz.samachar24.ui.model.StoryClusterer
import com.kshitiz.samachar24.ui.state.UiState
import com.kshitiz.samachar24.usecase.FeedItem
import com.kshitiz.samachar24.usecase.FeedsUrl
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class MainVM @Inject constructor(private val repository: NewsRepository) : ViewModel() {

    companion object {
        const val CATEGORY_ALL = "All"
        const val CATEGORY_SAVED = "Saved"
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
                val allSourcesByName = repository.getAllSources().associateBy { it.name }
                val disabledIds = repository.getDisabledSourceIds()
                val bookmarkedIds = repository.getBookmarkedIds()
                val langFilter = repository.getLanguageFilter()
                val targetPradesh = Pradesh.fromId(pradeshId)
                val trimmedQuery = query.trim().lowercase()

                val filtered = articles.filter { item ->
                    val feedDef = allSourcesByName[item.source]
                    val sourceId = feedDef?.id ?: FeedsUrl.idForSource(item.source)
                    val sourceLang = feedDef?.language ?: FeedsUrl.languageForSource(item.source)
                    val sourceCategory = feedDef?.category ?: FeedsUrl.categoryForSource(item.source)

                    val matchesCategory = when (category) {
                        CATEGORY_SAVED -> item.id in bookmarkedIds
                        FeedItem.CATEGORY_ENGLISH -> {
                            val enabled = sourceId == null || sourceId !in disabledIds
                            enabled && (sourceLang == SharedPrefManager.LANG_EN || sourceCategory == FeedItem.CATEGORY_ENGLISH)
                        }

                        CATEGORY_ALL -> {
                            val enabled = sourceId == null || sourceId !in disabledIds
                            val matchesLang = langFilter == SharedPrefManager.LANG_ALL || sourceLang == langFilter
                            enabled && matchesLang
                        }

                        else -> {
                            val enabled = sourceId == null || sourceId !in disabledIds
                            val matchesLang = langFilter == SharedPrefManager.LANG_ALL || sourceLang == langFilter
                            enabled && matchesLang && sourceCategory == category
                        }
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
                        if (!(title.contains(trimmedQuery) || source.contains(trimmedQuery) || desc.contains(trimmedQuery))) {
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
                _loadError.value = throwable.message ?: "Failed to load cached news."
            }
            .collect { items ->
                _hasLoadedOnce.value = true
                _loadError.value = null
                _cachedCount.value = items.size
                _allArticles.value = items
            }
    }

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
                    val latest = repository.getTopLatest(500)
                    if (!latest.isNullOrEmpty()) {
                        _allArticles.value = latest
                    }
                }
            }
            result.onFailure { throwable ->
                _errorMessage.value = throwable.message ?: "Failed to refresh feeds."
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

    suspend fun getArticlesBySource(sourceName: String): List<NewsItem> {
        return repository.getArticlesBySource(sourceName)
    }

    val trendingClusters: StateFlow<List<StoryCluster>> = combine(
        _allArticles,
        _searchQuery,
        _filterVersion
    ) { articles, query, _ ->
        withContext(Dispatchers.Default) {
            val allSourcesByName = repository.getAllSources().associateBy { it.name }
            val disabledIds = repository.getDisabledSourceIds()
            val langFilter = repository.getLanguageFilter()
            val trimmedQuery = query.trim().lowercase()
            val eligible = articles.filter { item ->
                val feedDef = allSourcesByName[item.source]
                val sourceId = feedDef?.id ?: FeedsUrl.idForSource(item.source)
                val sourceLang = feedDef?.language ?: FeedsUrl.languageForSource(item.source)
                val enabled = sourceId == null || sourceId !in disabledIds
                val matchesLang = langFilter == SharedPrefManager.LANG_ALL || sourceLang == langFilter
                val matchesQuery = trimmedQuery.isEmpty() ||
                    item.title.lowercase().contains(trimmedQuery) ||
                    item.source.orEmpty().lowercase().contains(trimmedQuery)
                enabled && matchesLang && matchesQuery
            }
            StoryClusterer.cluster(eligible)
                .filter { it.totalSourceCount >= 2 }
                .sortedWith(
                    compareByDescending<StoryCluster> { it.totalSourceCount }
                        .thenByDescending { it.lead.publishedAt }
                )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun getClustersForMode(mode: String, state: UiState): List<StoryCluster> {
        val current = (state as? UiState.Success)?.data ?: return emptyList()
        return when (mode) {
            "trending" -> trendingClusters.value

            "saved" -> {
                val bookmarkedIds = repository.getBookmarkedIds()
                val query = _searchQuery.value.trim().lowercase()
                _allArticles.value
                    .filter { it.id in bookmarkedIds }
                    .filter {
                        query.isEmpty() ||
                            it.title.lowercase().contains(query) ||
                            it.source.orEmpty().lowercase().contains(query)
                    }
                    .map { StoryCluster(lead = it) }
            }

            else -> current
        }
    }
}
