package com.kshitiz.samachar24.ui.screen

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.color.MaterialColors
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.divider.MaterialDividerItemDecoration
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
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
import com.kshitiz.samachar24.util.NepaliDateConverter
import com.kshitiz.samachar24.util.Pradesh
import com.kshitiz.samachar24.util.SharedPrefManager
import com.kshitiz.samachar24.util.TextUtils
import com.kshitiz.samachar24.util.canShowAlerts
import com.kshitiz.samachar24.util.openNotificationSettings
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.days

@AndroidEntryPoint
class HomeFrag : Fragment() {
    private companion object {
        /** About two screens, so that most pictures are there before the story is. */
        const val STORIES_TO_PREPARE = 14

        /** How long the alert banner stays away after it was closed. */
        val BANNER_PAUSE_MS = 7.days.inWholeMilliseconds

        const val SLIDE_MS = 220L

        /** Slides anyway after this, as tabs with equal lists don't render again. */
        const val MAX_SLIDE_WAIT_MS = 300L
    }

    private var _binding: HomeFragBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: FeedAdapter
    private val mainVM: MainVM by activityViewModels()
    private var shimmerAnimator: ObjectAnimator? = null
    private var hasRenderedSuccess = false
    private var lastRenderedListEmpty = true
    private var renderedFilters: Any? = null
    private var lastPreparedPosition = RecyclerView.NO_POSITION

    /** Where the next tab comes in from after a swipe: 1 right, -1 left, 0 when nothing waits. */
    private var pendingSlide = 0
    private val slideAnyway = Runnable { slideIn() }
    private val screenMode: String
        get() = arguments?.getString("mode") ?: "feed"

    private val prefs by lazy { SharedPrefManager(requireContext().applicationContext) }
    private val alertPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { updateAlertBanner() }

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
        binding.recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) = preparePictures()
        })
        binding.recyclerView.addItemDecoration(
            MaterialDividerItemDecoration(requireContext(), MaterialDividerItemDecoration.VERTICAL).apply {
                val inset = (20 * resources.displayMetrics.density).toInt()
                dividerInsetStart = inset
                dividerInsetEnd = inset
                isLastItemDecorated = false
            }
        )
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val isFeedMode = screenMode == "feed"
        binding.filterBar.isVisible = isFeedMode
        if (isFeedMode) {
            setupCategoryTabs()
            binding.feedContent.onSwipe = ::moveTab
            setupLocationPicker()
            setupAlertBanner()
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
        binding.todayDate.text = NepaliDateConverter.getTodayBsString()
        // Reflect any source or bookmark changes made in Settings / DetailFeed
        mainVM.notifyFiltersChanged()
        if (screenMode == "feed") askForAlertsOnce()
    }

    private fun setupAlertBanner() {
        binding.btnAlertBannerTurnOn.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
            ) {
                alertPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                requireContext().openNotificationSettings()
            }
        }
        binding.btnAlertBannerClose.setOnClickListener {
            prefs.setAlertBannerClosedAt(System.currentTimeMillis())
            updateAlertBanner()
        }
    }

    /** Older Android versions allow notifications from the start, so there is nothing to ask. */
    private fun askForAlertsOnce() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !prefs.wasAskedForAlerts() &&
            prefs.isBreakingNotificationsEnabled() && !requireContext().canShowAlerts()
        ) {
            prefs.setAskedForAlerts()
            alertPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            updateAlertBanner()
        }
    }

    /** Stays hidden for people who switched alerts off in Settings themselves. */
    private fun updateAlertBanner() {
        val banner = _binding?.alertBanner ?: return
        val sinceClosed = System.currentTimeMillis() - prefs.getAlertBannerClosedAt()
        banner.isVisible = screenMode == "feed" && prefs.isBreakingNotificationsEnabled() &&
            !requireContext().canShowAlerts() && sinceClosed !in 0 until BANNER_PAUSE_MS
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
        if (filtersChanged) {
            // Another tab is a new list; moving rows would leave gaps for a moment
            binding.recyclerView.itemAnimator = null
        } else if (binding.recyclerView.itemAnimator == null) {
            binding.recyclerView.itemAnimator = DefaultItemAnimator()
        }
        if (list.isNotEmpty()) {
            adapter.submitList(list) {
                // Only now is the new list in place; earlier, the old scroll position would win
                if (filtersChanged) _binding?.recyclerView?.scrollToPosition(0)
                setShimmerVisible(false)
                _binding?.emptyState?.isVisible = false
                if (filtersChanged) slideIn()
                lastPreparedPosition = RecyclerView.NO_POSITION
                _binding?.recyclerView?.post { preparePictures() }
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
        if (filtersChanged) slideIn()
    }

    private fun preparePictures() {
        val layout = _binding?.recyclerView?.layoutManager as? LinearLayoutManager ?: return
        val first = layout.findFirstVisibleItemPosition()
        if (first == RecyclerView.NO_POSITION || first == lastPreparedPosition) return
        lastPreparedPosition = first
        mainVM.preparePictures(adapter.currentList, first..first + STORIES_TO_PREPARE)
    }

    private fun setupCategoryTabs() {
        val tabs = binding.categoryTabs
        val current = mainVM.selectedCategory.value
        val categories = listOf(MainVM.CATEGORY_ALL) + FeedsUrl.allCategories
        categories.forEach { category ->
            tabs.addTab(
                tabs.newTab().setText(categoryLabel(category)).setTag(category),
                category == current
            )
        }
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                mainVM.selectCategory(tab.tag as String)
                scrollToTop()
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit

            override fun onTabReselected(tab: TabLayout.Tab) = scrollToTop()
        })
    }

    private fun moveTab(direction: Int) {
        val tabs = binding.categoryTabs
        val next = tabs.getTabAt(tabs.selectedTabPosition + direction) ?: return
        pendingSlide = direction
        tabs.selectTab(next)
        binding.feedContent.removeCallbacks(slideAnyway)
        binding.feedContent.postDelayed(slideAnyway, MAX_SLIDE_WAIT_MS)
    }

    /** Waits for the new list, so the old one doesn't slide in first. */
    private fun slideIn() {
        val content = _binding?.feedContent ?: return
        if (pendingSlide == 0) return
        content.translationX = pendingSlide * content.width / 3f
        content.alpha = 0f
        pendingSlide = 0
        content.animate().translationX(0f).alpha(1f).setDuration(SLIDE_MS).start()
    }

    private fun setupLocationPicker() {
        val picker = binding.btnLocationDropdown
        fun showSelection(pradeshId: String) {
            val pradesh = Pradesh.fromId(pradeshId)
            picker.setText(pradesh.nameRes)
            // Blue marks an active filter; the crimson is kept for the selected tab
            val color = MaterialColors.getColor(
                picker,
                if (pradesh == Pradesh.ALL) {
                    com.google.android.material.R.attr.colorOnSurface
                } else {
                    com.google.android.material.R.attr.colorSecondary
                }
            )
            picker.setTextColor(color)
            TextViewCompat.setCompoundDrawableTintList(picker, ColorStateList.valueOf(color))
        }

        showSelection(mainVM.selectedPradesh.value)
        picker.setOnClickListener {
            PradeshPickerSheet.show(requireContext(), mainVM.selectedPradesh.value) { pradesh ->
                mainVM.selectPradesh(pradesh.id)
                showSelection(pradesh.id)
                binding.recyclerView.post { scrollToTop() }
            }
        }
    }

    private fun openArticle(newsItem: NewsItem) {
        val intent = Intent(requireContext(), DetailFeed::class.java).apply {
            putExtra(DetailFeed.EXTRA_NEWS_ID, newsItem.id)
            putExtra(DetailFeed.EXTRA_IMAGE_URL, newsItem.picture)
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
                .placeholder(TextUtils.createMonogramDrawable(item.source))
                .error(TextUtils.createMonogramDrawable(item.source))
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
        pendingSlide = 0
        hasRenderedSuccess = false
        lastRenderedListEmpty = true
        super.onDestroyView()
        _binding = null
    }
}
