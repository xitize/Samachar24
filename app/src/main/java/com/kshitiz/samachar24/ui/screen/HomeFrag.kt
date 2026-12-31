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
import com.kshitiz.samachar24.databinding.BottomSheetPradeshPickerBinding
import com.kshitiz.samachar24.databinding.BottomSheetRelatedSourcesBinding
import com.kshitiz.samachar24.databinding.HomeFragBinding
import com.kshitiz.samachar24.databinding.ItemPradeshOptionBinding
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

    private fun getCategoryLabel(category: String): String {
        return when (category) {
            MainVM.CATEGORY_ALL -> "सबै"
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_GENERAL -> "समाचार"
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_ENGLISH -> "English"
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_BUSINESS -> "अर्थ-वाणिज्य"
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_SPORTS -> "खेलकुद"
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_TECH -> "प्रविधि"
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_HEALTH -> "स्वास्थ्य"
            else -> category
        }
    }

    private fun getCategoryIconRes(category: String): Int {
        return when (category) {
            MainVM.CATEGORY_ALL -> R.drawable.ic_filter_all
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_GENERAL -> R.drawable.ic_news
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_ENGLISH -> R.drawable.ic_filter_language
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_BUSINESS -> R.drawable.ic_filter_business
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_SPORTS -> R.drawable.ic_filter_sports
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_TECH -> R.drawable.ic_filter_tech
            com.kshitiz.samachar24.usecase.FeedItem.CATEGORY_HEALTH -> R.drawable.ic_filter_health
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
                text = getCategoryLabel(category)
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
        val pradeshNumbers = arrayOf("", "१", "२", "३", "४", "५", "६", "७")
        val pradeshCities = mapOf(
            com.kshitiz.samachar24.util.Pradesh.ALL to "All Nepal · देशभरका प्रमुख समाचार",
            com.kshitiz.samachar24.util.Pradesh.KOSHI to "Koshi · विराटनगर, धरान, इटहरी, झापा",
            com.kshitiz.samachar24.util.Pradesh.MADHESH to "Madhesh · जनकपुर, वीरगञ्ज, बारा, सिरहा",
            com.kshitiz.samachar24.util.Pradesh.BAGMATI to "Bagmati · काठमाडौँ, ललितपुर, भक्तपुर, चितवन",
            com.kshitiz.samachar24.util.Pradesh.GANDAKI to "Gandaki · पोखरा, कास्की, गोरखा, तनहुँ",
            com.kshitiz.samachar24.util.Pradesh.LUMBINI to "Lumbini · बुटवल, भैरहवा, दाङ, नेपालगञ्ज",
            com.kshitiz.samachar24.util.Pradesh.KARNALI to "Karnali · सुर्खेत, जुम्ला, हुम्ला, डोल्पा",
            com.kshitiz.samachar24.util.Pradesh.SUDURPASHCHIM to "Sudurpashchim · धनगढी, कैलाली, कञ्चनपुर"
        )

        fun updateButtonStyle(pradeshId: String) {
            val pradesh = com.kshitiz.samachar24.util.Pradesh.fromId(pradeshId)
            val isFiltered = pradesh != com.kshitiz.samachar24.util.Pradesh.ALL
            dropdownBtn.text = pradesh.nepaliName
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
            val dialog = BottomSheetDialog(requireContext())
            val sheetBinding = BottomSheetPradeshPickerBinding.inflate(layoutInflater)
            val currentId = mainVM.selectedPradesh.value
            val density = resources.displayMetrics.density

            com.kshitiz.samachar24.util.Pradesh.entries.forEachIndexed { index, pradesh ->
                val rowBinding = ItemPradeshOptionBinding.inflate(
                    layoutInflater,
                    sheetBinding.pradeshListContainer,
                    false
                )
                val isSelected = pradesh.id == currentId
                val isAll = pradesh == com.kshitiz.samachar24.util.Pradesh.ALL

                rowBinding.txtPradeshName.text = pradesh.nepaliName
                rowBinding.txtPradeshSubtitle.text = pradeshCities[pradesh] ?: pradesh.englishName
                rowBinding.txtPradeshBadge.isVisible = !isAll
                rowBinding.imgPradeshAll.isVisible = isAll
                if (!isAll) {
                    rowBinding.txtPradeshBadge.text = pradeshNumbers.getOrElse(index) { "" }
                }
                rowBinding.imgSelectedCheck.visibility =
                    if (isSelected) View.VISIBLE else View.INVISIBLE

                val cardBg = com.google.android.material.color.MaterialColors.getColor(
                    rowBinding.cardPradesh,
                    if (isSelected) {
                        com.google.android.material.R.attr.colorPrimaryContainer
                    } else {
                        com.google.android.material.R.attr.colorSurfaceContainerLow
                    }
                )
                val cardStroke = com.google.android.material.color.MaterialColors.getColor(
                    rowBinding.cardPradesh,
                    if (isSelected) {
                        androidx.appcompat.R.attr.colorPrimary
                    } else {
                        com.google.android.material.R.attr.colorOutlineVariant
                    }
                )
                val badgeBg = com.google.android.material.color.MaterialColors.getColor(
                    rowBinding.cardPradesh,
                    if (isSelected) {
                        androidx.appcompat.R.attr.colorPrimary
                    } else {
                        com.google.android.material.R.attr.colorSurfaceContainerHighest
                    }
                )
                val badgeFg = com.google.android.material.color.MaterialColors.getColor(
                    rowBinding.cardPradesh,
                    if (isSelected) {
                        com.google.android.material.R.attr.colorOnPrimary
                    } else {
                        com.google.android.material.R.attr.colorOnSurfaceVariant
                    }
                )

                rowBinding.cardPradesh.setCardBackgroundColor(cardBg)
                rowBinding.cardPradesh.strokeColor = cardStroke
                rowBinding.cardPradesh.strokeWidth = ((if (isSelected) 1.6f else 0.8f) * density).toInt()
                rowBinding.txtPradeshBadge.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(badgeBg)
                rowBinding.txtPradeshBadge.setTextColor(badgeFg)
                rowBinding.imgPradeshAll.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(badgeBg)
                rowBinding.imgPradeshAll.imageTintList =
                    android.content.res.ColorStateList.valueOf(badgeFg)

                rowBinding.cardPradesh.setOnClickListener {
                    mainVM.selectPradesh(pradesh.id)
                    updateButtonStyle(pradesh.id)
                    binding.recyclerView.scrollToPosition(0)
                    dialog.dismiss()
                }
                sheetBinding.pradeshListContainer.addView(rowBinding.root)
            }

            dialog.setContentView(sheetBinding.root)
            dialog.show()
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
