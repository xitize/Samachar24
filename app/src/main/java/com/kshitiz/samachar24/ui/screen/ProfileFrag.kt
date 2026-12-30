package com.kshitiz.samachar24.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.snackbar.Snackbar
import com.kshitiz.samachar24.BuildConfig
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.databinding.DialogAddSourceBinding
import com.kshitiz.samachar24.databinding.ItemSourceToggleBinding
import com.kshitiz.samachar24.databinding.ProfileFragBinding
import com.kshitiz.samachar24.ui.viewmodel.MainVM
import com.kshitiz.samachar24.usecase.FeedItem
import com.kshitiz.samachar24.usecase.FeedsUrl
import com.kshitiz.samachar24.util.SharedPrefManager
import com.kshitiz.samachar24.worker.FeedSyncWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.net.URI

@AndroidEntryPoint
class ProfileFrag : Fragment() {
    private var _binding: ProfileFragBinding? = null
    private val binding get() = _binding!!

    private val mainVM: MainVM by activityViewModels()
    private lateinit var prefs: SharedPrefManager

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            prefs.setBreakingNotificationsEnabled(false)
            _binding?.switchBreakingAlerts?.isChecked = false
            Snackbar.make(
                binding.root,
                "Notification permission denied.",
                Snackbar.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = ProfileFragBinding.inflate(inflater, container, false)
        prefs = SharedPrefManager(requireContext().applicationContext)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupThemeControls()
        setupFontSizeControls()
        setupLanguageControls()
        setupSyncControls()
        populateSourcesList()
        updateAboutLabel()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    mainVM.cachedCount.collectLatest { count ->
                        binding.cacheStatusTv.text = "Cached articles: $count"
                    }
                }
                launch {
                    var wasRefreshing = false
                    mainVM.isRefreshing.collectLatest { refreshing ->
                        binding.btnRefreshNow.isEnabled = !refreshing
                        binding.btnRefreshNow.text = if (refreshing) "Refreshing..." else "Refresh Now"
                        if (wasRefreshing && !refreshing) {
                            populateSourcesList()
                        }
                        wasRefreshing = refreshing
                    }
                }
            }
        }
    }

    private fun updateAboutLabel() {
        val totalSources = FeedsUrl.nepaliFeeds.size + prefs.getCustomSources().size
        binding.aboutVersionTv.text =
            "Samachar24 v${BuildConfig.VERSION_NAME} · $totalSources news sources"
    }

    private fun setupThemeControls() {
        val checkedId = when (prefs.getThemeMode()) {
            SharedPrefManager.THEME_LIGHT -> R.id.btn_theme_light
            SharedPrefManager.THEME_DARK -> R.id.btn_theme_dark
            else -> R.id.btn_theme_system
        }
        binding.themeToggleGroup.check(checkedId)

        binding.themeToggleGroup.addOnButtonCheckedListener { _, id, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val mode = when (id) {
                R.id.btn_theme_light -> SharedPrefManager.THEME_LIGHT
                R.id.btn_theme_dark -> SharedPrefManager.THEME_DARK
                else -> SharedPrefManager.THEME_SYSTEM
            }
            if (prefs.getThemeMode() != mode) {
                prefs.setThemeMode(mode)
                AppCompatDelegate.setDefaultNightMode(mode)
            }
        }
    }

    private fun setupFontSizeControls() {
        val checkedId = when (prefs.getArticleFontSize()) {
            SharedPrefManager.FONT_SMALL -> R.id.btn_font_small
            SharedPrefManager.FONT_LARGE -> R.id.btn_font_large
            else -> R.id.btn_font_medium
        }
        binding.fontSizeToggleGroup.check(checkedId)

        binding.fontSizeToggleGroup.addOnButtonCheckedListener { _, id, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val sizeSp = when (id) {
                R.id.btn_font_small -> SharedPrefManager.FONT_SMALL
                R.id.btn_font_large -> SharedPrefManager.FONT_LARGE
                else -> SharedPrefManager.FONT_MEDIUM
            }
            prefs.setArticleFontSize(sizeSp)
        }

        val fontStyleId = if (prefs.getReadingFont() == SharedPrefManager.FONT_STYLE_SERIF) {
            R.id.btn_font_serif
        } else {
            R.id.btn_font_sans
        }
        binding.readingFontToggleGroup.check(fontStyleId)
        binding.readingFontToggleGroup.addOnButtonCheckedListener { _, id, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val style = if (id == R.id.btn_font_serif) {
                SharedPrefManager.FONT_STYLE_SERIF
            } else {
                SharedPrefManager.FONT_STYLE_SANS
            }
            prefs.setReadingFont(style)
        }
    }

    private fun setupLanguageControls() {
        val checkedId = when (prefs.getLanguageFilter()) {
            SharedPrefManager.LANG_NP -> R.id.btn_lang_np
            SharedPrefManager.LANG_EN -> R.id.btn_lang_en
            else -> R.id.btn_lang_all
        }
        binding.languageToggleGroup.check(checkedId)

        binding.languageToggleGroup.addOnButtonCheckedListener { _, id, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val lang = when (id) {
                R.id.btn_lang_np -> SharedPrefManager.LANG_NP
                R.id.btn_lang_en -> SharedPrefManager.LANG_EN
                else -> SharedPrefManager.LANG_ALL
            }
            prefs.setLanguageFilter(lang)
            mainVM.notifyFiltersChanged()
        }

        binding.switchDynamicColor.isChecked = prefs.isDynamicColorEnabled()
        binding.switchDynamicColor.setOnCheckedChangeListener { _, isChecked ->
            prefs.setDynamicColorEnabled(isChecked)
            Snackbar.make(
                binding.root,
                "Restart the app to apply Dynamic Color changes.",
                Snackbar.LENGTH_SHORT
            ).show()
        }
    }

    private fun setupSyncControls() {
        val checkedId = when (prefs.getRefreshIntervalMinutes()) {
            SharedPrefManager.REFRESH_30_MIN -> R.id.btn_refresh_30
            SharedPrefManager.REFRESH_60_MIN -> R.id.btn_refresh_60
            SharedPrefManager.REFRESH_MANUAL -> R.id.btn_refresh_manual
            else -> R.id.btn_refresh_15
        }
        binding.refreshIntervalGroup.check(checkedId)

        binding.refreshIntervalGroup.addOnButtonCheckedListener { _, id, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val interval = when (id) {
                R.id.btn_refresh_30 -> SharedPrefManager.REFRESH_30_MIN
                R.id.btn_refresh_60 -> SharedPrefManager.REFRESH_60_MIN
                R.id.btn_refresh_manual -> SharedPrefManager.REFRESH_MANUAL
                else -> SharedPrefManager.REFRESH_15_MIN
            }
            prefs.setRefreshIntervalMinutes(interval)
            FeedSyncWorker.schedule(requireContext(), interval)
        }

        binding.switchBreakingAlerts.isChecked = prefs.isBreakingNotificationsEnabled()
        binding.switchBreakingAlerts.setOnCheckedChangeListener { _, isChecked ->
            prefs.setBreakingNotificationsEnabled(isChecked)
            if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    requireContext(),
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        binding.btnRefreshNow.setOnClickListener {
            mainVM.refresh(forceRefresh = true)
            Snackbar.make(binding.root, "Refreshing enabled news sources...", Snackbar.LENGTH_SHORT)
                .show()
        }

        binding.btnClearCache.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Clear cached news?")
                .setMessage("All downloaded articles will be removed from local storage. Your bookmarks and settings will be kept.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear") { _, _ ->
                    mainVM.clearCache {
                        Snackbar.make(binding.root, "Cache cleared", Snackbar.LENGTH_SHORT).show()
                    }
                }
                .show()
        }

        binding.btnAddSource.setOnClickListener {
            showAddCustomSourceDialog()
        }

        binding.btnEnableAll.setOnClickListener {
            val allIds = (prefs.getCustomSources() + FeedsUrl.nepaliFeeds).map { it.id }
            prefs.setAllSourcesEnabled(allIds, true)
            mainVM.notifyFiltersChanged()
            populateSourcesList()
        }

        binding.btnDisableAll.setOnClickListener {
            val allIds = (prefs.getCustomSources() + FeedsUrl.nepaliFeeds).map { it.id }
            prefs.setAllSourcesEnabled(allIds, false)
            mainVM.notifyFiltersChanged()
            populateSourcesList()
        }
    }

    private fun showAddCustomSourceDialog() {
        val dialogBinding = DialogAddSourceBinding.inflate(layoutInflater)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add custom RSS source")
            .setView(dialogBinding.root)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add") { _, _ ->
                val name = dialogBinding.inputSourceName.text?.toString()?.trim().orEmpty()
                val rawUrl = dialogBinding.inputSourceUrl.text?.toString()?.trim().orEmpty()
                if (name.isBlank() || !(rawUrl.startsWith("https://") || rawUrl.startsWith("http://"))) {
                    Snackbar.make(
                        binding.root,
                        "Enter a valid source name and http(s) RSS URL.",
                        Snackbar.LENGTH_LONG
                    ).show()
                    return@setPositiveButton
                }
                val host = runCatching { URI(rawUrl).host }.getOrNull().orEmpty()
                val faviconUrl = if (host.isNotBlank()) {
                    "https://www.google.com/s2/favicons?domain=$host&sz=128"
                } else {
                    ""
                }
                val newSource = FeedItem(
                    id = "custom_${System.currentTimeMillis()}",
                    name = name,
                    url = rawUrl,
                    image = faviconUrl,
                    category = FeedItem.CATEGORY_GENERAL,
                    language = FeedItem.LANG_NP
                )
                prefs.addCustomSource(newSource)
                mainVM.notifyFiltersChanged()
                mainVM.refresh(forceRefresh = true)
                populateSourcesList()
                updateAboutLabel()
                Snackbar.make(binding.root, "Added $name", Snackbar.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun populateSourcesList() {
        val container = binding.sourcesContainer
        container.removeAllViews()
        val customSources = prefs.getCustomSources()
        val customIds = customSources.map { it.id }.toSet()
        val allSources = customSources + FeedsUrl.nepaliFeeds
        val disabledIds = prefs.getDisabledSourceIds()
        val healthMap = prefs.getSourceHealthMap()
        val total = allSources.size
        val enabledCount = allSources.count { it.id !in disabledIds }
        binding.sourcesHeaderTv.text = "Sources ($enabledCount/$total)"

        val inflater = LayoutInflater.from(requireContext())
        allSources.forEachIndexed { index, feed ->
            val rowBinding = ItemSourceToggleBinding.inflate(inflater, container, false)
            val isCustom = feed.id in customIds
            val baseMeta = if (isCustom) "Custom · ${feed.language}" else "${feed.category} · ${feed.language}"
            val health = healthMap[feed.id]
            val healthBadge = when {
                health == null -> " · Not synced yet"
                health.lastError != null -> " · ⚠ Failed"
                health.lastSuccessMs > 0L -> {
                    val ago = android.text.format.DateUtils.getRelativeTimeSpanString(
                        health.lastSuccessMs,
                        System.currentTimeMillis(),
                        android.text.format.DateUtils.MINUTE_IN_MILLIS,
                        android.text.format.DateUtils.FORMAT_ABBREV_RELATIVE
                    )
                    " · ✓ $ago (${health.itemCount})"
                }
                else -> ""
            }
            rowBinding.sourceName.text = feed.name
            rowBinding.sourceMeta.text = "$baseMeta$healthBadge"
            rowBinding.sourceSwitch.setOnCheckedChangeListener(null)
            rowBinding.sourceSwitch.isChecked = feed.id !in disabledIds

            rowBinding.btnRemoveSource.isVisible = isCustom
            if (isCustom) {
                rowBinding.btnRemoveSource.setOnClickListener {
                    prefs.removeCustomSource(feed.id)
                    mainVM.notifyFiltersChanged()
                    populateSourcesList()
                    updateAboutLabel()
                    Snackbar.make(binding.root, "Removed ${feed.name}", Snackbar.LENGTH_SHORT).show()
                }
            }

            Glide.with(this)
                .load(feed.image)
                .placeholder(R.drawable.ic_news)
                .error(R.drawable.ic_news)
                .into(rowBinding.sourceIcon)

            rowBinding.sourceSwitch.setOnCheckedChangeListener { _, isChecked ->
                prefs.setSourceEnabled(feed.id, isChecked)
                mainVM.notifyFiltersChanged()
                val updatedEnabled = allSources.count { it.id !in prefs.getDisabledSourceIds() }
                binding.sourcesHeaderTv.text = "Sources ($updatedEnabled/$total)"
            }

            rowBinding.root.setOnClickListener {
                rowBinding.sourceSwitch.toggle()
            }

            container.addView(rowBinding.root)
            if (index < allSources.lastIndex) {
                val divider = MaterialDivider(requireContext()).apply {
                    dividerInsetStart = (16 * resources.displayMetrics.density).toInt()
                    dividerInsetEnd = (16 * resources.displayMetrics.density).toInt()
                }
                container.addView(divider)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
