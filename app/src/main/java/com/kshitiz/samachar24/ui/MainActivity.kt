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
import com.kshitiz.samachar24.ui.viewmodel.LiveMediaVM
import com.kshitiz.samachar24.ui.viewmodel.MainVM
import com.kshitiz.samachar24.util.NepaliDateConverter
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainContainer) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(0, insets.top, 0, 0)
            windowInsets
        }

        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController
        binding.bottomNav.setupWithNavController(navController)

        setupToolbarSearch()
        setupMiniPlayer()

        navController.addOnDestinationChangedListener { _, destination, _ ->
            val isSettings = destination.id == R.id.nav_settings
            val isLive = destination.id == R.id.nav_live
            val searchItem = binding.toolbar.menu.findItem(R.id.action_search)
            searchItem?.isVisible = !isSettings && !isLive
            when (destination.id) {
                R.id.nav_trending -> {
                    binding.toolbar.title = "Trending"
                    binding.toolbar.subtitle = "Most covered across Nepal"
                }

                R.id.nav_saved -> {
                    binding.toolbar.title = "Saved"
                    binding.toolbar.subtitle = null
                }

                R.id.nav_live -> {
                    binding.toolbar.title = "Live TV & Radio"
                    binding.toolbar.subtitle = "Nepali FM & TV News Streams"
                }

                R.id.nav_settings -> {
                    binding.toolbar.title = "Settings"
                    binding.toolbar.subtitle = null
                }

                else -> {
                    binding.toolbar.title = styledAppTitle()
                    binding.toolbar.subtitle = NepaliDateConverter.getTodayBsString().takeIf { it.isNotBlank() }
                }
            }
            if ((isSettings || isLive) && searchItem?.isActionViewExpanded == true) {
                searchItem.collapseActionView()
            }
        }

        binding.bottomNav.setOnItemReselectedListener { item ->
            if (item.itemId != R.id.nav_settings && item.itemId != R.id.nav_live) {
                val homeFragment =
                    navHostFragment.childFragmentManager.fragments.firstOrNull() as? HomeFrag
                homeFragment?.scrollToTop()
            }
        }

        // Double-back to exit on the root News destination
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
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
                    Toast.makeText(this@MainActivity, "Press back again to exit", Toast.LENGTH_SHORT).show()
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

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                liveMediaVM.playbackState.collect { state ->
                    val isRadioState = when (state) {
                        is PlaybackState.Playing -> state.source.type == MediaType.FM_RADIO
                        is PlaybackState.Buffering -> state.source.type == MediaType.FM_RADIO
                        is PlaybackState.Paused -> state.source.type == MediaType.FM_RADIO
                        is PlaybackState.Error -> state.source.type == MediaType.FM_RADIO
                        PlaybackState.Idle -> false
                    }
                    if (!isRadioState) {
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
                            binding.layoutMiniPlayer.txtMiniSubtitle.text = "Loading stream..."
                            binding.layoutMiniPlayer.progressMiniLoading.visibility = View.VISIBLE
                            Glide.with(this@MainActivity)
                                .load(state.source.logoUrl)
                                .placeholder(R.drawable.ic_radio)
                                .into(binding.layoutMiniPlayer.imgMiniLogo)
                        }
                        is PlaybackState.Paused -> {
                            binding.layoutMiniPlayer.cardMiniPlayer.visibility = View.VISIBLE
                            binding.layoutMiniPlayer.txtMiniTitle.text = state.source.title
                            binding.layoutMiniPlayer.txtMiniSubtitle.text = "Paused"
                            binding.layoutMiniPlayer.btnMiniPlayPause.setImageResource(R.drawable.ic_play_arrow)
                            binding.layoutMiniPlayer.progressMiniLoading.visibility = View.GONE
                        }
                        is PlaybackState.Error -> {
                            binding.layoutMiniPlayer.cardMiniPlayer.visibility = View.VISIBLE
                            binding.layoutMiniPlayer.txtMiniTitle.text = state.source.title
                            binding.layoutMiniPlayer.txtMiniSubtitle.text = "Stream offline or error. Tap to retry."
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

    private fun styledAppTitle(): CharSequence {
        val raw = getString(R.string.app_name)
        val idx = raw.indexOf("24")
        if (idx < 0) return raw
        return SpannableString(raw).apply {
            setSpan(
                ForegroundColorSpan(ContextCompat.getColor(this@MainActivity, R.color.brand_primary)),
                idx,
                idx + 2,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun setupToolbarSearch() {
        binding.toolbar.inflateMenu(R.menu.home_toolbar_menu)
        val searchItem = binding.toolbar.menu.findItem(R.id.action_search) ?: return
        val searchView = searchItem.actionView as? SearchView ?: return

        searchView.queryHint = "Search Nepali news, sources..."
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
            override fun onMenuItemActionExpand(item: MenuItem): Boolean = true

            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                mainVM.setSearchQuery("")
                return true
            }
        })

        val existingQuery = mainVM.searchQuery.value
        if (existingQuery.isNotBlank()) {
            searchItem.expandActionView()
            searchView.setQuery(existingQuery, false)
        }
    }
}
