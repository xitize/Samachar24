package com.kshitiz.samachar24.ui.screen

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.snackbar.Snackbar
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.databinding.BottomSheetRelatedSourcesBinding
import com.kshitiz.samachar24.databinding.HomeFragBinding
import com.kshitiz.samachar24.databinding.ItemRelatedSourceBinding
import com.kshitiz.samachar24.ui.adapter.FeedAdapter
import com.kshitiz.samachar24.ui.model.StoryCluster
import com.kshitiz.samachar24.ui.state.UiState
import com.kshitiz.samachar24.ui.viewmodel.MainVM
import com.kshitiz.samachar24.usecase.FeedsUrl
import com.kshitiz.samachar24.util.DateTimeUtils
import com.kshitiz.samachar24.util.TextUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HomeFrag : Fragment() {
    private var _binding: HomeFragBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: FeedAdapter
    private val mainVM: MainVM by activityViewModels()
    private var shimmerAnimator: ObjectAnimator? = null
    private var hasRenderedSuccess = false
    private var lastRenderedListEmpty = true
    private val screenMode: String
        get() = arguments?.getString("mode") ?: "feed"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = HomeFragBinding.inflate(inflater, container, false)
        adapter = FeedAdapter(
            onItemClicked = { newsItem -> openArticle(newsItem) },
            onMoreSourcesClicked = { cluster -> showRelatedSourcesSheet(cluster) }
        )
        binding.recyclerView.adapter = adapter
        binding.recyclerView.setHasFixedSize(true)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val isFeedMode = screenMode == "feed"
        (binding.categoryChipGroup.parent as? View)?.isVisible = isFeedMode
        binding.pradeshScrollView.isVisible = isFeedMode
        if (isFeedMode) {
            setupCategoryChips()
            setupPradeshChips()
            if (adapter.itemCount == 0) {
                setShimmerVisible(true)
                binding.emptyState.isVisible = false
            }
        }

        binding.srlHome.setOnRefreshListener {
            mainVM.refresh(forceRefresh = true)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    if (screenMode == "trending") {
                        mainVM.trendingClusters.collectLatest { list ->
                            val isEmpty = list.isEmpty()
                            hasRenderedSuccess = true
                            lastRenderedListEmpty = isEmpty
                            if (isEmpty) {
                                adapter.submitList(emptyList())
                                setShimmerVisible(false)
                                binding.emptyState.isVisible = true
                                binding.emptyTitle.text = "No trending clusters yet"
                                binding.emptySubtitle.text =
                                    "Stories covered by multiple outlets will appear here."
                            } else {
                                adapter.submitList(list) {
                                    setShimmerVisible(false)
                                    binding.emptyState.isVisible = false
                                }
                            }
                        }
                        return@launch
                    }
                    mainVM.news.collectLatest { state ->
                        when (state) {
                            is UiState.Error -> {
                                hasRenderedSuccess = false
                                lastRenderedListEmpty = true
                                binding.srlHome.isRefreshing = false
                                setShimmerVisible(false)
                                binding.emptyState.isVisible = true
                                binding.emptyTitle.text = "Unable to load news"
                                binding.emptySubtitle.text = state.message
                                Snackbar.make(binding.root, state.message, Snackbar.LENGTH_LONG)
                                    .setAction("Retry") { mainVM.refresh(forceRefresh = true) }
                                    .show()
                            }

                            UiState.Loading -> {
                                hasRenderedSuccess = false
                                setShimmerVisible(true)
                                binding.emptyState.isVisible = false
                            }

                            is UiState.Success -> {
                                val list = mainVM.getClustersForMode(screenMode, state)
                                val isEmpty = list.isEmpty()
                                hasRenderedSuccess = true
                                lastRenderedListEmpty = isEmpty
                                val showShimmer = isEmpty && mainVM.isRefreshing.value && screenMode == "feed"

                                if (isEmpty) {
                                    adapter.submitList(emptyList())
                                    setShimmerVisible(showShimmer)
                                    binding.emptyState.isVisible = !showShimmer
                                    when {
                                        screenMode == "saved" -> {
                                            binding.emptyTitle.text = "No saved articles yet"
                                            binding.emptySubtitle.text =
                                                "Tap the bookmark icon on any article to save it here."
                                        }

                                        screenMode == "trending" -> {
                                            binding.emptyTitle.text = "No trending clusters yet"
                                            binding.emptySubtitle.text =
                                                "Stories covered by multiple outlets will appear here."
                                        }

                                        mainVM.searchQuery.value.isNotBlank() -> {
                                            binding.emptyTitle.text = "No matching articles"
                                            binding.emptySubtitle.text =
                                                "Try a different search keyword."
                                        }

                                        else -> {
                                            binding.emptyTitle.text = "No articles available"
                                            binding.emptySubtitle.text =
                                                "Pull down to refresh or enable sources in Settings."
                                        }
                                    }
                                } else {
                                    adapter.submitList(list) {
                                        setShimmerVisible(false)
                                        binding.emptyState.isVisible = false
                                    }
                                }
                            }
                        }
                    }
                }

                launch {
                    mainVM.readIds.collectLatest { ids ->
                        adapter.setReadIds(ids)
                    }
                }

                launch {
                    mainVM.isRefreshing.collectLatest { refreshing ->
                        binding.srlHome.isRefreshing = refreshing && adapter.itemCount > 0
                        if (refreshing && (!hasRenderedSuccess || lastRenderedListEmpty) && screenMode == "feed") {
                            setShimmerVisible(true)
                            binding.emptyState.isVisible = false
                        } else if (!refreshing && hasRenderedSuccess && lastRenderedListEmpty && binding.shimmerContainer.isVisible && adapter.itemCount == 0) {
                            setShimmerVisible(false)
                            binding.emptyState.isVisible = true
                        }
                    }
                }

                launch {
                    mainVM.errorMessage.collectLatest { message ->
                        if (!message.isNullOrBlank()) {
                            Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG)
                                .setAction("Retry") { mainVM.refresh(forceRefresh = true) }
                                .show()
                            mainVM.clearError()
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Reflect any source or bookmark changes made in Settings / DetailFeed
        mainVM.notifyFiltersChanged()
    }

    private fun setupCategoryChips() {
        val chipGroup = binding.categoryChipGroup
        chipGroup.removeAllViews()

        val categories = buildList {
            add(MainVM.CATEGORY_ALL)
            addAll(FeedsUrl.allCategories)
        }
        val current = mainVM.selectedCategory.value

        categories.forEach { category ->
            val chip = Chip(
                ContextThemeWrapper(requireContext(), R.style.Widget_App_FilterChip),
                null,
                0
            ).apply {
                id = View.generateViewId()
                text = category
                isCheckable = true
                isCheckedIconVisible = false
                isChecked = category == current
                setOnClickListener {
                    mainVM.selectCategory(category)
                    binding.recyclerView.scrollToPosition(0)
                }
            }
            chipGroup.addView(chip)
        }
    }

    private fun setupPradeshChips() {
        val chipGroup = binding.pradeshChipGroup
        chipGroup.removeAllViews()

        val current = mainVM.selectedPradesh.value

        com.kshitiz.samachar24.util.Pradesh.entries.forEach { pradesh ->
            val chip = Chip(
                ContextThemeWrapper(requireContext(), R.style.Widget_App_FilterChip),
                null,
                0
            ).apply {
                id = View.generateViewId()
                text = if (pradesh == com.kshitiz.samachar24.util.Pradesh.ALL) "📍 All Nepal" else "📍 ${pradesh.nepaliName}"
                isCheckable = true
                isCheckedIconVisible = false
                isChecked = pradesh.id == current
                setOnClickListener {
                    mainVM.selectPradesh(pradesh.id)
                    binding.recyclerView.scrollToPosition(0)
                }
            }
            chipGroup.addView(chip)
        }
    }

    private fun openArticle(newsItem: NewsItem) {
        val intent = Intent(requireContext(), DetailFeed::class.java).apply {
            putExtra(DetailFeed.EXTRA_NEWS_ID, newsItem.id)
        }
        startActivity(intent)
    }

    private fun showRelatedSourcesSheet(cluster: StoryCluster) {
        val dialog = BottomSheetDialog(requireContext())
        val sheetBinding = BottomSheetRelatedSourcesBinding.inflate(layoutInflater)
        sheetBinding.sheetTitle.text = "Covered by ${cluster.totalSourceCount} sources"

        val container = sheetBinding.relatedSourcesContainer
        val items = cluster.allItems
        items.forEachIndexed { index, item ->
            val rowBinding = ItemRelatedSourceBinding.inflate(layoutInflater, container, false)
            rowBinding.relatedSourceName.text = item.source.orEmpty()
            val relTime = item.rssItem?.pubDate
                ?.takeIf { it.isNotBlank() }
                ?.let { DateTimeUtils.getRelativeTime(it) }
                .orEmpty()
            rowBinding.relatedSourceDate.text = if (relTime.isNotBlank()) "· $relTime" else ""
            rowBinding.relatedSourceTitle.text = TextUtils.parseHtml(item.rssItem?.title.orEmpty()).trim()

            Glide.with(this)
                .load(item.sourceImg)
                .placeholder(R.drawable.ic_news)
                .error(R.drawable.ic_news)
                .into(rowBinding.relatedSourceLogo)

            rowBinding.root.setOnClickListener {
                dialog.dismiss()
                openArticle(item)
            }

            container.addView(rowBinding.root)
            if (index < items.lastIndex) {
                container.addView(MaterialDivider(requireContext()).apply {
                    dividerInsetStart = (16 * resources.displayMetrics.density).toInt()
                    dividerInsetEnd = (16 * resources.displayMetrics.density).toInt()
                })
            }
        }

        dialog.setContentView(sheetBinding.root)
        dialog.show()
    }

    private fun setShimmerVisible(visible: Boolean) {
        val shimmer = _binding?.shimmerContainer ?: return
        shimmer.isVisible = visible
        _binding?.srlHome?.isVisible = !visible
        if (visible) {
            if (shimmerAnimator == null) {
                shimmerAnimator = ObjectAnimator.ofFloat(shimmer, View.ALPHA, 0.35f, 1f).apply {
                    duration = 800L
                    repeatCount = ValueAnimator.INFINITE
                    repeatMode = ValueAnimator.REVERSE
                }
            }
            if (shimmerAnimator?.isRunning != true) shimmerAnimator?.start()
        } else {
            shimmerAnimator?.cancel()
            shimmer.alpha = 1f
        }
    }

    fun scrollToTop() {
        _binding?.recyclerView?.scrollToPosition(0)
    }

    override fun onDestroyView() {
        shimmerAnimator?.cancel()
        shimmerAnimator = null
        hasRenderedSuccess = false
        lastRenderedListEmpty = true
        super.onDestroyView()
        _binding = null
    }
}
