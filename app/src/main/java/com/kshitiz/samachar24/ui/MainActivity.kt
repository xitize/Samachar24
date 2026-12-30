package com.kshitiz.samachar24.ui

import android.os.Bundle
import android.view.MenuItem
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.databinding.ActivityMainBinding
import com.kshitiz.samachar24.ui.screen.HomeFrag
import com.kshitiz.samachar24.ui.viewmodel.MainVM
import com.kshitiz.samachar24.util.NepaliDateConverter
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    val binding: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }

    private val mainVM: MainVM by viewModels()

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

        navController.addOnDestinationChangedListener { _, destination, _ ->
            val isSettings = destination.id == R.id.nav_settings
            val searchItem = binding.toolbar.menu.findItem(R.id.action_search)
            searchItem?.isVisible = !isSettings
            when (destination.id) {
                R.id.nav_trending -> {
                    binding.toolbar.title = "Trending"
                    binding.toolbar.subtitle = "Most covered across Nepal"
                }

                R.id.nav_saved -> {
                    binding.toolbar.title = "Saved"
                    binding.toolbar.subtitle = null
                }

                R.id.nav_settings -> {
                    binding.toolbar.title = "Settings"
                    binding.toolbar.subtitle = null
                }

                else -> {
                    binding.toolbar.title = getString(R.string.app_name)
                    binding.toolbar.subtitle = NepaliDateConverter.getTodayBsString().takeIf { it.isNotBlank() }
                }
            }
            if (isSettings && searchItem?.isActionViewExpanded == true) {
                searchItem.collapseActionView()
            }
        }

        binding.bottomNav.setOnItemReselectedListener { item ->
            if (item.itemId != R.id.nav_settings) {
                val homeFragment =
                    navHostFragment.childFragmentManager.fragments.firstOrNull() as? HomeFrag
                homeFragment?.scrollToTop()
            }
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
