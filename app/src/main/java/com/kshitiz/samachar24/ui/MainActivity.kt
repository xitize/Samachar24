package com.kshitiz.samachar24.ui

import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.bumptech.glide.Glide
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.databinding.ActivityMainBinding
import com.kshitiz.samachar24.service.PlaybackState
import com.kshitiz.samachar24.ui.screen.HomeFrag
import com.kshitiz.samachar24.ui.screen.PastAlertsSheet
import com.kshitiz.samachar24.ui.viewmodel.LiveMediaVM
import com.kshitiz.samachar24.ui.viewmodel.MainVM
import com.kshitiz.samachar24.widget.SamacharWidgetProvider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    val binding: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }

    private val mainVM: MainVM by viewModels()
    private val liveMediaVM: LiveMediaVM by viewModels()
    private var lastBackPressedMs: Long = 0L

    override fun onStop() {
        super.onStop()
        // Show new articles and settings changes on the widget without waiting for the next sync
        SamacharWidgetProvider.updateAllWidgets(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainContainer) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            // The bottom bar keeps clear of the system bar itself; without it the content has to
            view.updatePadding(0, insets.top, 0, if (binding.bottomNav.isVisible) 0 else insets.bottom)
            windowInsets
        }

        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController
        binding.bottomNav.setupWithNavController(navController)

        setupToolbarSearch()
        setupMiniPlayer()

        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_settings -> {
                    if (navController.currentDestination?.id != R.id.nav_settings) {
                        navController.navigate(R.id.nav_settings)
                    }
                    true
                }

                R.id.action_alerts -> {
                    lifecycleScope.launch { PastAlertsSheet.show(this@MainActivity, mainVM.pastAlerts()) }
                    true
                }

                else -> false
            }
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            val isSettings = destination.id == R.id.nav_settings
            val isLive = destination.id == R.id.nav_live
            val searchItem = binding.toolbar.menu.findItem(R.id.action_search)
            searchItem?.isVisible = !isSettings && !isLive
            showToolbarButtons(!isSettings && searchItem?.isActionViewExpanded != true)
            binding.bottomNav.isVisible = !isSettings
            binding.bottomNavDivider.isVisible = !isSettings
            ViewCompat.requestApplyInsets(binding.mainContainer)
            if (isSettings) {
                binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_left)
                binding.toolbar.setNavigationContentDescription(R.string.action_back)
            } else {
                binding.toolbar.navigationIcon = null
            }
            when (destination.id) {
                R.id.nav_trending -> {
                    binding.toolbar.setTitle(R.string.nav_trending)
                    binding.toolbar.setSubtitle(R.string.nav_trending_subtitle)
                }

                R.id.nav_saved -> {
                    binding.toolbar.setTitle(R.string.nav_saved)
                    binding.toolbar.subtitle = null
                }

                R.id.nav_live -> {
                    binding.toolbar.setTitle(R.string.nav_live_title)
                    binding.toolbar.setSubtitle(R.string.nav_live_subtitle)
                }

                R.id.nav_settings -> {
                    binding.toolbar.setTitle(R.string.nav_settings)
                    binding.toolbar.subtitle = null
                }

                else -> {
                    binding.toolbar.title = styledAppTitle()
                    binding.toolbar.subtitle = null // the date is beside the province picker
                }
            }
            if ((isSettings || isLive) && searchItem?.isActionViewExpanded == true) {
                searchItem.collapseActionView()
            }
        }

        binding.bottomNav.setOnItemReselectedListener { item ->
            if (item.itemId != R.id.nav_live) {
                val homeFragment =
                    navHostFragment.childFragmentManager.fragments.firstOrNull() as? HomeFrag
                homeFragment?.scrollToTop()
            }
        }

        // Back closes the keyboard, then search, then settings, then returns to News, then exits on a double press
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val searchItem = binding.toolbar.menu.findItem(R.id.action_search)
                if (searchItem?.isActionViewExpanded == true) {
                    val isKeyboardOpen = ViewCompat.getRootWindowInsets(binding.root)
                        ?.isVisible(WindowInsetsCompat.Type.ime()) == true
                    if (isKeyboardOpen) {
                        searchItem.actionView?.clearFocus() // keeps the query and its results
                    } else {
                        searchItem.collapseActionView()
                    }
                    return
                }
                if (navController.currentDestination?.id == R.id.nav_settings) {
                    navController.popBackStack() // to the tab it was opened from
                    return
                }
                if (navController.currentDestination?.id != R.id.nav_feeds) {
                    navController.popBackStack(R.id.nav_feeds, false)
                    return
                }
                val now = System.currentTimeMillis()
                if (now - lastBackPressedMs < 2000L) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                } else {
                    lastBackPressedMs = now
                    Toast.makeText(this@MainActivity, R.string.press_back_again, Toast.LENGTH_SHORT).show()
                }
            }
        })
    }

    private fun setupMiniPlayer() {
        binding.layoutMiniPlayer.btnMiniPlayPause.setOnClickListener {
            liveMediaVM.togglePlayPause()
        }

        binding.layoutMiniPlayer.btnMiniStop.setOnClickListener {
            liveMediaVM.stopMedia()
        }

        binding.layoutMiniPlayer.btnMiniSleepTimer.setOnClickListener {
            val hasActiveTimer = liveMediaVM.sleepTimerRemainingSec.value != null
            val minutes = listOf(15, 30, 45, 60)
            val options = buildList {
                minutes.forEach { add(getString(R.string.sleep_minutes, it)) }
                if (hasActiveTimer) add(getString(R.string.sleep_turn_off))
            }.toTypedArray()
            com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sleep_timer)
                .setItems(options) { _, which ->
                    minutes.getOrNull(which)?.let(liveMediaVM::startSleepTimer)
                        ?: liveMediaVM.cancelSleepTimer()
                }
                .show()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    liveMediaVM.sleepTimerRemainingSec.collect { remaining ->
                        val tint = if (remaining != null) {
                            ContextCompat.getColor(this@MainActivity, R.color.brand_primary)
                        } else {
                            com.google.android.material.color.MaterialColors.getColor(
                                binding.layoutMiniPlayer.btnMiniSleepTimer,
                                com.google.android.material.R.attr.colorOnSurfaceVariant
                            )
                        }
                        binding.layoutMiniPlayer.btnMiniSleepTimer.imageTintList =
                            android.content.res.ColorStateList.valueOf(tint)
                    }
                }
                launch {
                    liveMediaVM.playbackState.collect { state ->
                    val isAudioMediaState = when (state) {
                        is PlaybackState.Playing -> state.source.type == MediaType.FM_RADIO || state.source.type == MediaType.AUDIO_ARTICLE
                        is PlaybackState.Buffering -> state.source.type == MediaType.FM_RADIO || state.source.type == MediaType.AUDIO_ARTICLE
                        is PlaybackState.Paused -> state.source.type == MediaType.FM_RADIO || state.source.type == MediaType.AUDIO_ARTICLE
                        is PlaybackState.Error -> state.source.type == MediaType.FM_RADIO || state.source.type == MediaType.AUDIO_ARTICLE
                        PlaybackState.Idle -> false
                    }
                    if (!isAudioMediaState) {
                        binding.layoutMiniPlayer.cardMiniPlayer.visibility = View.GONE
                        return@collect
                    }
                    when (state) {
                        is PlaybackState.Playing -> {
                            binding.layoutMiniPlayer.cardMiniPlayer.visibility = View.VISIBLE
                            binding.layoutMiniPlayer.txtMiniTitle.text = state.source.title
                            binding.layoutMiniPlayer.txtMiniSubtitle.text = state.source.subtitle
                            binding.layoutMiniPlayer.btnMiniPlayPause.setImageResource(R.drawable.ic_pause)
                            binding.layoutMiniPlayer.progressMiniLoading.visibility = View.GONE
                            Glide.with(this@MainActivity)
                                .load(state.source.logoUrl)
                                .placeholder(R.drawable.ic_radio)
                                .into(binding.layoutMiniPlayer.imgMiniLogo)
                        }
                        is PlaybackState.Buffering -> {
                            binding.layoutMiniPlayer.cardMiniPlayer.visibility = View.VISIBLE
                            binding.layoutMiniPlayer.txtMiniTitle.text = state.source.title
                            binding.layoutMiniPlayer.txtMiniSubtitle.setText(R.string.player_loading)
                            binding.layoutMiniPlayer.progressMiniLoading.visibility = View.VISIBLE
                            Glide.with(this@MainActivity)
                                .load(state.source.logoUrl)
                                .placeholder(R.drawable.ic_radio)
                                .into(binding.layoutMiniPlayer.imgMiniLogo)
                        }
                        is PlaybackState.Paused -> {
                            binding.layoutMiniPlayer.cardMiniPlayer.visibility = View.VISIBLE
                            binding.layoutMiniPlayer.txtMiniTitle.text = state.source.title
                            binding.layoutMiniPlayer.txtMiniSubtitle.setText(R.string.player_paused)
                            binding.layoutMiniPlayer.btnMiniPlayPause.setImageResource(R.drawable.ic_play_arrow)
                            binding.layoutMiniPlayer.progressMiniLoading.visibility = View.GONE
                        }
                        is PlaybackState.Error -> {
                            binding.layoutMiniPlayer.cardMiniPlayer.visibility = View.VISIBLE
                            binding.layoutMiniPlayer.txtMiniTitle.text = state.source.title
                            binding.layoutMiniPlayer.txtMiniSubtitle.setText(R.string.player_error)
                            binding.layoutMiniPlayer.btnMiniPlayPause.setImageResource(R.drawable.ic_play_arrow)
                            binding.layoutMiniPlayer.progressMiniLoading.visibility = View.GONE
                        }
                        else -> {
                            binding.layoutMiniPlayer.cardMiniPlayer.visibility = View.GONE
                        }
                    }
                }
                }
            }
        }
    }

    private fun styledAppTitle(): CharSequence {
        val raw = getString(R.string.app_name)
        val idx = raw.indexOfFirst { it.isDigit() } // "24" or "२४"
        if (idx < 0) return raw
        return SpannableString(raw).apply {
            setSpan(
                ForegroundColorSpan(ContextCompat.getColor(this@MainActivity, R.color.brand_primary)),
                idx,
                raw.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun showToolbarButtons(isVisible: Boolean) {
        binding.toolbar.menu.findItem(R.id.action_alerts)?.isVisible = isVisible
        binding.toolbar.menu.findItem(R.id.action_settings)?.isVisible = isVisible
    }

    private fun setupToolbarSearch() {
        binding.toolbar.inflateMenu(R.menu.home_toolbar_menu)
        val searchItem = binding.toolbar.menu.findItem(R.id.action_search) ?: return
        val searchView = searchItem.actionView as? SearchView ?: return

        searchView.queryHint = getString(R.string.search_hint)
        searchView.maxWidth = Int.MAX_VALUE

        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                mainVM.setSearchQuery(query.orEmpty())
                searchView.clearFocus()
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                mainVM.setSearchQuery(newText.orEmpty())
                return true
            }
        })

        searchItem.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem): Boolean {
                binding.layoutSearchSuggestions.isVisible = mainVM.trendingTags.value.isNotEmpty()
                showToolbarButtons(false) // leaves the width to the search box
                return true
            }

            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                binding.layoutSearchSuggestions.isVisible = false
                showToolbarButtons(true)
                mainVM.setSearchQuery("")
                return true
            }
        })

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    mainVM.trendingTags.collect { tags ->
                        setupSearchTags(tags, searchView)
                        if (searchItem.isActionViewExpanded) {
                            binding.layoutSearchSuggestions.isVisible = tags.isNotEmpty()
                        }
                    }
                }
            }
        }

        val existingQuery = mainVM.searchQuery.value
        if (existingQuery.isNotBlank()) {
            searchItem.expandActionView()
            searchView.setQuery(existingQuery, false)
        }
    }

    private fun setupSearchTags(tags: List<com.kshitiz.samachar24.ui.viewmodel.TopicTag>, searchView: SearchView) {
        val chipGroup = binding.searchTagsChipGroup
        chipGroup.removeAllViews()
        tags.forEach { tag ->
            val chip = com.google.android.material.chip.Chip(
                androidx.appcompat.view.ContextThemeWrapper(this, R.style.Widget_App_SmallChip),
                null,
                0
            ).apply {
                id = View.generateViewId()
                text = "${tag.name} (${tag.count})"
                isCheckable = false
                isClickable = true
                setOnClickListener {
                    searchView.setQuery(tag.keyword, true)
                }
            }
            chipGroup.addView(chip)
        }
    }
}
