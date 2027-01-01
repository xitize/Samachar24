package com.kshitiz.samachar24.ui.screen

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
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
import com.kshitiz.samachar24.usecase.FeedItem
import com.kshitiz.samachar24.usecase.FeedsUrl
import com.kshitiz.samachar24.util.DateTimeUtils
import com.kshitiz.samachar24.util.Pradesh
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
    private var renderedFilters: Any? = null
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
        binding.filterScrollView.isVisible = isFeedMode
        if (isFeedMode) {
            setupCategoryChips()
            setupLocationDropdown()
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
                            renderClusters(
                                list,
                                R.string.empty_trending_title,
                                R.string.empty_trending_subtitle
                            )
                        }
                        return@launch
                    }
                    if (screenMode == "saved") {
                        mainVM.savedClusters.collectLatest { list ->
                            if (list == null) {
                                setShimmerVisible(true)
                            } else {
                                renderClusters(
                                    list,
                                    R.string.empty_saved_title,
                                    R.string.empty_saved_subtitle
                                )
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
                                binding.emptyTitle.text = getString(R.string.error_load_title)
                                val message = state.message.ifBlank { getString(R.string.error_load_title) }
                                binding.emptySubtitle.text = message
                                Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG)
                                    .setAction(R.string.action_retry) { mainVM.refresh(forceRefresh = true) }
                                    .show()
                            }

                            UiState.Loading -> {
                                hasRenderedSuccess = false
                                setShimmerVisible(true)
                                binding.emptyState.isVisible = false
                            }

                            is UiState.Success -> {
                                renderClusters(
                                    state.data,
                                    R.string.empty_feed_title,
                                    R.string.empty_feed_subtitle,
                                    showShimmerIfEmpty = mainVM.isRefreshing.value
                                )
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
                        if (message != null) {
                            val text = message.ifBlank { getString(R.string.error_load_title) }
                            Snackbar.make(binding.root, text, Snackbar.LENGTH_LONG)
                                .setAction(R.string.action_retry) { mainVM.refresh(forceRefresh = true) }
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

    private fun renderClusters(
        list: List<StoryCluster>,
        @StringRes emptyTitle: Int,
        @StringRes emptySubtitle: Int,
        showShimmerIfEmpty: Boolean = false
    ) {
        hasRenderedSuccess = true
        lastRenderedListEmpty = list.isEmpty()
        val filters = Triple(
            mainVM.selectedCategory.value,
            mainVM.selectedPradesh.value,
            mainVM.searchQuery.value
        )
        val filtersChanged = renderedFilters != null && renderedFilters != filters
        renderedFilters = filters
        if (list.isNotEmpty()) {
            adapter.submitList(list) {
                // Only now is the new list in place; earlier, the old scroll position would win
                if (filtersChanged) _binding?.recyclerView?.scrollToPosition(0)
                setShimmerVisible(false)
                _binding?.emptyState?.isVisible = false
            }
            return
        }
        val isSearching = mainVM.searchQuery.value.isNotBlank()
        adapter.submitList(emptyList())
        setShimmerVisible(showShimmerIfEmpty)
        binding.emptyState.isVisible = !showShimmerIfEmpty
        binding.emptyTitle.setText(if (isSearching) R.string.empty_search_title else emptyTitle)
        binding.emptySubtitle.setText(
            if (isSearching) R.string.empty_search_subtitle else emptySubtitle
        )
    }

    private fun getCategoryIconRes(category: String): Int {
        return when (category) {
            MainVM.CATEGORY_ALL -> R.drawable.ic_filter_all
            FeedItem.CATEGORY_GENERAL -> R.drawable.ic_news
            FeedItem.CATEGORY_ENGLISH -> R.drawable.ic_filter_language
            FeedItem.CATEGORY_BUSINESS -> R.drawable.ic_filter_business
            FeedItem.CATEGORY_SPORTS -> R.drawable.ic_filter_sports
            FeedItem.CATEGORY_TECH -> R.drawable.ic_filter_tech
            FeedItem.CATEGORY_HEALTH -> R.drawable.ic_filter_health
            else -> R.drawable.ic_news
        }
    }

    private fun setupCategoryChips() {
        val chipGroup = binding.categoryChipGroup
        chipGroup.removeAllViews()

        val categories = buildList {
            add(MainVM.CATEGORY_ALL)
            addAll(FeedsUrl.allCategories)
        }
        val current = mainVM.selectedCategory.value
        val density = resources.displayMetrics.density
        val iconTintList = android.content.res.ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf()
            ),
            intArrayOf(
                com.google.android.material.color.MaterialColors.getColor(
                    chipGroup,
                    com.google.android.material.R.attr.colorOnPrimaryContainer
                ),
                com.google.android.material.color.MaterialColors.getColor(
                    chipGroup,
                    com.google.android.material.R.attr.colorOnSurfaceVariant
                )
            )
        )

        categories.forEach { category ->
            val chip = Chip(
                ContextThemeWrapper(requireContext(), R.style.Widget_App_FilterChip),
                null,
                0
            ).apply {
                id = View.generateViewId()
                setText(categoryLabel(category))
                chipIcon = androidx.core.content.ContextCompat.getDrawable(
                    requireContext(),
                    getCategoryIconRes(category)
                )
                isChipIconVisible = true
                chipIconSize = 16f * density
                chipIconTint = iconTintList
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

    private fun setupLocationDropdown() {
        val dropdownBtn = binding.btnLocationDropdown
        fun updateButtonStyle(pradeshId: String) {
            val pradesh = Pradesh.fromId(pradeshId)
            val isFiltered = pradesh != Pradesh.ALL
            dropdownBtn.setText(pradesh.nameRes)
            dropdownBtn.isChecked = isFiltered

            val bgColor = com.google.android.material.color.MaterialColors.getColor(
                dropdownBtn,
                if (isFiltered) {
                    com.google.android.material.R.attr.colorPrimaryContainer
                } else {
                    com.google.android.material.R.attr.colorSurfaceContainerHigh
                }
            )
            val fgColor = com.google.android.material.color.MaterialColors.getColor(
                dropdownBtn,
                if (isFiltered) {
                    com.google.android.material.R.attr.colorOnPrimaryContainer
                } else {
                    com.google.android.material.R.attr.colorOnSurface
                }
            )
            val iconColor = com.google.android.material.color.MaterialColors.getColor(
                dropdownBtn,
                if (isFiltered) {
                    com.google.android.material.R.attr.colorOnPrimaryContainer
                } else {
                    androidx.appcompat.R.attr.colorPrimary
                }
            )
            val strokeColor = com.google.android.material.color.MaterialColors.getColor(
                dropdownBtn,
                if (isFiltered) {
                    androidx.appcompat.R.attr.colorPrimary
                } else {
                    com.google.android.material.R.attr.colorOutlineVariant
                }
            )

            dropdownBtn.chipBackgroundColor = android.content.res.ColorStateList.valueOf(bgColor)
            dropdownBtn.setTextColor(fgColor)
            dropdownBtn.chipIconTint = android.content.res.ColorStateList.valueOf(iconColor)
            dropdownBtn.closeIconTint = android.content.res.ColorStateList.valueOf(fgColor)
            dropdownBtn.chipStrokeColor = android.content.res.ColorStateList.valueOf(strokeColor)
            dropdownBtn.chipStrokeWidth = (if (isFiltered) 1.4f else 1f) * resources.displayMetrics.density
        }

        updateButtonStyle(mainVM.selectedPradesh.value)

        val openSheet = {
            PradeshPickerSheet.show(requireContext(), mainVM.selectedPradesh.value) { pradesh ->
                mainVM.selectPradesh(pradesh.id)
                updateButtonStyle(pradesh.id)
                binding.recyclerView.post { _binding?.recyclerView?.scrollToPosition(0) }
            }
        }

        dropdownBtn.setOnClickListener { openSheet() }
        dropdownBtn.setOnCloseIconClickListener { openSheet() }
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
        sheetBinding.sheetTitle.text = resources.getQuantityString(
            R.plurals.covered_by, cluster.totalSourceCount, cluster.totalSourceCount
        )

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
