package com.kshitiz.samachar24.ui.screen

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import android.content.Intent
import android.view.Gravity
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textview.MaterialTextView
import com.kshitiz.samachar24.BuildConfig
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.databinding.BottomSheetRelatedSourcesBinding
import com.kshitiz.samachar24.databinding.DialogAddSourceBinding
import com.kshitiz.samachar24.databinding.ItemRelatedSourceBinding
import com.kshitiz.samachar24.databinding.ItemSourceToggleBinding
import com.kshitiz.samachar24.databinding.ProfileFragBinding
import com.kshitiz.samachar24.ui.viewmodel.MainVM
import com.kshitiz.samachar24.usecase.FeedItem
import com.kshitiz.samachar24.util.DateTimeUtils
import com.kshitiz.samachar24.util.Pradesh
import com.kshitiz.samachar24.util.SharedPrefManager
import com.kshitiz.samachar24.util.TextUtils
import com.kshitiz.samachar24.util.canShowAlerts
import com.kshitiz.samachar24.util.openNotificationSettings
import com.kshitiz.samachar24.worker.FeedSyncWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.net.URI

@AndroidEntryPoint
class ProfileFrag : Fragment() {
    private companion object {
        const val PRIVACY_POLICY_URL = "https://xitize.github.io/Samachar24/privacy-policy"
        const val CONTACT_URL = "https://xitize.github.io/Samachar24/contact"
        const val CONTACT_EMAIL = "apptric.support@gmail.com"
    }

    private var _binding: ProfileFragBinding? = null
    private val binding get() = _binding!!

    private val mainVM: MainVM by activityViewModels()
    private lateinit var prefs: SharedPrefManager

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            showAlertSwitch()
            Snackbar.make(
                binding.root,
                R.string.settings_notifications_denied,
                Snackbar.LENGTH_SHORT
            ).show()
        }
    }

    override fun onResume() {
        super.onResume()
        showAlertSwitch() // may have changed in the phone's settings
    }

    /** On only when alerts can really arrive. */
    private fun showAlertSwitch() {
        val switch = _binding?.switchBreakingAlerts ?: return
        switch.setOnCheckedChangeListener(null)
        switch.isChecked = prefs.isBreakingNotificationsEnabled() && requireContext().canShowAlerts()
        switch.setOnCheckedChangeListener { _, isChecked ->
            prefs.setBreakingNotificationsEnabled(isChecked)
            if (isChecked && !requireContext().canShowAlerts()) turnOnNotifications()
        }
    }

    private fun turnOnNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (!prefs.wasAskedForAlerts() ||
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
        ) {
            prefs.setAskedForAlerts()
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            requireContext().openNotificationSettings()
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

        setupAppLanguageControls()
        setupThemeControls()
        setupFontSizeControls()
        setupLanguageControls()
        setupPradeshControls()
        setupSyncControls()
        setupAboutControls()
        populateSourcesList()
        updateAboutLabel()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    mainVM.cachedCount.collectLatest { count ->
                        binding.cacheStatusTv.text = getString(R.string.settings_cached_count, count)
                    }
                }
                launch {
                    var wasRefreshing = false
                    mainVM.isRefreshing.collectLatest { refreshing ->
                        binding.btnRefreshNow.isEnabled = !refreshing
                        binding.btnRefreshNow.text = getString(
                            if (refreshing) R.string.settings_refreshing else R.string.settings_refresh_now
                        )
                        if (wasRefreshing && !refreshing) {
                            populateSourcesList()
                        }
                        wasRefreshing = refreshing
                    }
                }
            }
        }
    }

    private fun setupAboutControls() {
        binding.rowAboutGithub.setOnClickListener {
            runCatching {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://github.com/xitize/Samachar24")
                    )
                )
            }
        }
        binding.rowReportIssue.setOnClickListener {
            runCatching {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://github.com/xitize/Samachar24/issues")
                    )
                )
            }
        }
        binding.rowContact.setOnClickListener { showContact() }
        binding.rowDisclaimer.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_disclaimer_title)
                .setMessage(R.string.settings_disclaimer_message)
                .setPositiveButton(R.string.action_close, null)
                .setNeutralButton(R.string.settings_privacy_policy) { _, _ ->
                    runCatching {
                        startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(PRIVACY_POLICY_URL)))
                    }
                }
                .show()
        }
    }

    private fun showContact() {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_contact)
            .setMessage(getString(R.string.contact_message, CONTACT_EMAIL))
            .setPositiveButton(R.string.contact_send_email) { _, _ ->
                openContact(Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:$CONTACT_EMAIL")))
            }
            .setNeutralButton(R.string.contact_website) { _, _ ->
                openContact(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(CONTACT_URL)))
            }
            .setNegativeButton(R.string.action_close, null)
            .show()
        // Lets people copy the address when they have no email app.
        dialog.findViewById<android.widget.TextView>(android.R.id.message)?.setTextIsSelectable(true)
    }

    private fun openContact(intent: Intent) {
        runCatching { startActivity(intent) }.onFailure {
            _binding?.let { Snackbar.make(it.root, R.string.contact_no_app, Snackbar.LENGTH_SHORT).show() }
        }
    }

    private fun updateFontPreview() {
        val sizeSp = prefs.getArticleFontSize()
        val useSerif = prefs.getReadingFont() == SharedPrefManager.FONT_STYLE_SERIF
        binding.txtFontPreview.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sizeSp)
        val typeface = androidx.core.content.res.ResourcesCompat.getFont(
            requireContext(),
            if (useSerif) R.font.noto_serif_devanagari else R.font.mukta_regular
        )
        if (typeface != null) binding.txtFontPreview.typeface = typeface
    }

    private fun updateAboutLabel() {
        val totalSources = mainVM.getAllSources().size
        binding.aboutVersionTv.text = resources.getQuantityString(
            R.plurals.about_version, totalSources, totalSources, BuildConfig.VERSION_NAME
        )
    }

    private fun setupAppLanguageControls() {
        val current = AppCompatDelegate.getApplicationLocales()
        binding.appLanguageToggleGroup.check(
            when (current[0]?.language) {
                "ne" -> R.id.btn_app_lang_ne
                "en" -> R.id.btn_app_lang_en
                else -> R.id.btn_app_lang_system
            }
        )
        binding.appLanguageToggleGroup.addOnButtonCheckedListener { _, id, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val tag = when (id) {
                R.id.btn_app_lang_ne -> "ne"
                R.id.btn_app_lang_en -> "en"
                else -> ""
            }
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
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

        updateFontPreview()

        binding.fontSizeToggleGroup.addOnButtonCheckedListener { _, id, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val sizeSp = when (id) {
                R.id.btn_font_small -> SharedPrefManager.FONT_SMALL
                R.id.btn_font_large -> SharedPrefManager.FONT_LARGE
                else -> SharedPrefManager.FONT_MEDIUM
            }
            prefs.setArticleFontSize(sizeSp)
            updateFontPreview()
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
            updateFontPreview()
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
                R.string.settings_dynamic_color_restart,
                Snackbar.LENGTH_SHORT
            ).show()
        }
    }

    private fun setupPradeshControls() {
        fun updateSelectedText(pradeshId: String) {
            binding.selectedPradeshTv.setText(Pradesh.fromId(pradeshId).nameRes)
        }

        updateSelectedText(mainVM.selectedPradesh.value)

        binding.rowMyProvince.setOnClickListener {
            PradeshPickerSheet.show(requireContext(), mainVM.selectedPradesh.value) { pradesh ->
                mainVM.selectPradesh(pradesh.id)
                updateSelectedText(pradesh.id)
            }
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

        showAlertSwitch()

        binding.switchWifiPrefetch.isChecked = prefs.isWifiPrefetchEnabled()
        binding.switchWifiPrefetch.setOnCheckedChangeListener { _, isChecked ->
            prefs.setWifiPrefetchEnabled(isChecked)
        }

        binding.btnRefreshNow.setOnClickListener {
            mainVM.refresh(forceRefresh = true)
            Snackbar.make(binding.root, R.string.settings_refreshing_sources, Snackbar.LENGTH_SHORT)
                .show()
        }

        binding.btnClearCache.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_clear_cache_title)
                .setMessage(R.string.settings_clear_cache_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_clear) { _, _ ->
                    mainVM.clearCache {
                        Snackbar.make(binding.root, R.string.settings_cache_cleared, Snackbar.LENGTH_SHORT).show()
                    }
                }
                .show()
        }

        binding.btnAddSource.setOnClickListener {
            showAddCustomSourceDialog()
        }

        binding.btnEnableAll.setOnClickListener {
            val allIds = mainVM.getAllSources().map { it.id }
            prefs.setAllSourcesEnabled(allIds, true)
            mainVM.notifyFiltersChanged()
            populateSourcesList()
        }

        binding.btnDisableAll.setOnClickListener {
            val allIds = mainVM.getAllSources().map { it.id }
            prefs.setAllSourcesEnabled(allIds, false)
            mainVM.notifyFiltersChanged()
            populateSourcesList()
        }
    }

    private fun showAddCustomSourceDialog() {
        val dialogBinding = DialogAddSourceBinding.inflate(layoutInflater)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.source_add_title)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_add) { _, _ ->
                val name = dialogBinding.inputSourceName.text?.toString()?.trim().orEmpty()
                val rawUrl = dialogBinding.inputSourceUrl.text?.toString()?.trim().orEmpty()
                if (name.isBlank() || !rawUrl.startsWith("https://", ignoreCase = true)) {
                    Snackbar.make(
                        binding.root,
                        R.string.source_invalid,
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
                Snackbar.make(binding.root, getString(R.string.added_item, name), Snackbar.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun populateSourcesList() {
        val container = binding.sourcesContainer
        container.removeAllViews()
        val removedIds = prefs.getRemovedSourceIds()
        val customIds = prefs.getCustomSources().map { it.id }.toSet()
        val allSources = mainVM.getAllSources()
        val disabledIds = prefs.getDisabledSourceIds()
        val healthMap = prefs.getSourceHealthMap()
        val total = allSources.size
        val enabledCount = allSources.count { it.id !in disabledIds }
        binding.sourcesHeaderTv.text = getString(R.string.settings_sources_count, enabledCount, total)

        val inflater = LayoutInflater.from(requireContext())
        allSources.forEachIndexed { index, feed ->
            val rowBinding = ItemSourceToggleBinding.inflate(inflater, container, false)
            val isCustom = feed.id in customIds
            val baseMeta = if (isCustom) {
                getString(R.string.source_custom, feed.language)
            } else {
                "${getString(categoryLabel(feed.category))} · ${feed.language}"
            }
            val health = healthMap[feed.id]
            rowBinding.sourceMeta.text = when {
                health == null -> getString(R.string.source_not_synced, baseMeta)
                health.lastError != null -> getString(R.string.source_failed, baseMeta)
                health.lastSuccessMs > 0L -> {
                    val ago = android.text.format.DateUtils.getRelativeTimeSpanString(
                        health.lastSuccessMs,
                        System.currentTimeMillis(),
                        android.text.format.DateUtils.MINUTE_IN_MILLIS,
                        android.text.format.DateUtils.FORMAT_ABBREV_RELATIVE
                    )
                    getString(R.string.source_synced, baseMeta, ago, health.itemCount)
                }
                else -> baseMeta
            }
            rowBinding.sourceName.text = feed.name
            rowBinding.sourceSwitch.setOnCheckedChangeListener(null)
            rowBinding.sourceSwitch.isChecked = feed.id !in disabledIds

            // Option to remove ANY source (custom or built-in)
            rowBinding.btnRemoveSource.isVisible = true
            rowBinding.btnRemoveSource.setOnClickListener {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(getString(R.string.remove_item_title, feed.name))
                    .setMessage(getString(R.string.source_remove_message, feed.name))
                    .setNegativeButton(R.string.action_cancel, null)
                    .setPositiveButton(R.string.action_remove) { _, _ ->
                        if (isCustom) {
                            prefs.removeCustomSource(feed.id)
                        } else {
                            prefs.removeBuiltInSource(feed.id)
                        }
                        mainVM.notifyFiltersChanged()
                        populateSourcesList()
                        updateAboutLabel()
                        Snackbar.make(binding.root, getString(R.string.removed_item, feed.name), Snackbar.LENGTH_SHORT).show()
                    }
                    .show()
            }

            Glide.with(this)
                .load(feed.image)
                .placeholder(TextUtils.createMonogramDrawable(feed.name))
                .error(TextUtils.createMonogramDrawable(feed.name))
                .into(rowBinding.sourceIcon)

            rowBinding.sourceSwitch.setOnCheckedChangeListener { _, isChecked ->
                prefs.setSourceEnabled(feed.id, isChecked)
                mainVM.notifyFiltersChanged()
                val updatedEnabled = allSources.count { it.id !in prefs.getDisabledSourceIds() }
                binding.sourcesHeaderTv.text = getString(R.string.settings_sources_count, updatedEnabled, total)
            }

            // Tapping on source row opens bottom sheet to check/view news from that source
            rowBinding.root.setOnClickListener {
                showSourceNewsSheet(feed)
            }

            container.addView(rowBinding.root)
            if (index < allSources.lastIndex) {
                val divider = MaterialDivider(requireContext())
                container.addView(divider)
            }
        }

        if (removedIds.isNotEmpty()) {
            val restoreBtn = com.google.android.material.button.MaterialButton(
                requireContext(),
                null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle
            ).apply {
                text = getString(R.string.source_restore, removedIds.size)
                setOnClickListener {
                    prefs.restoreBuiltInSources()
                    mainVM.notifyFiltersChanged()
                    populateSourcesList()
                    updateAboutLabel()
                    Snackbar.make(binding.root, R.string.source_restored, Snackbar.LENGTH_SHORT).show()
                }
            }
            container.addView(restoreBtn)
        }
    }

    private fun showSourceNewsSheet(feed: FeedItem) {
        val dialog = BottomSheetDialog(requireContext())
        val sheetBinding = BottomSheetRelatedSourcesBinding.inflate(layoutInflater)
        sheetBinding.sheetTitle.text = getString(R.string.source_news_title, feed.name)

        viewLifecycleOwner.lifecycleScope.launch {
            val articles = mainVM.getArticlesBySource(feed.name)
            val container = sheetBinding.relatedSourcesContainer
            container.removeAllViews()

            if (articles.isEmpty()) {
                val emptyTv = MaterialTextView(requireContext()).apply {
                    text = getString(R.string.source_no_articles, feed.name)
                    setPadding(48, 48, 48, 48)
                    gravity = Gravity.CENTER
                    setTextAppearance(R.style.TextAppearance_App_BodyMedium)
                }
                container.addView(emptyTv)
            } else {
                articles.forEachIndexed { index, item ->
                    val rowBinding = ItemRelatedSourceBinding.inflate(layoutInflater, container, false)
                    rowBinding.relatedSourceName.text = item.source.orEmpty()
                    val relTime = item.rssItem?.pubDate
                        ?.takeIf { it.isNotBlank() }
                        ?.let { DateTimeUtils.getRelativeTime(it) }
                        .orEmpty()
                    rowBinding.relatedSourceDate.text = if (relTime.isNotBlank()) "· $relTime" else ""
                    rowBinding.relatedSourceTitle.text = TextUtils.parseHtml(item.rssItem?.title.orEmpty()).trim()

                    Glide.with(this@ProfileFrag)
                        .load(item.sourceImg)
                        .placeholder(TextUtils.createMonogramDrawable(item.source))
                        .error(TextUtils.createMonogramDrawable(item.source))
                        .into(rowBinding.relatedSourceLogo)

                    rowBinding.root.setOnClickListener {
                        dialog.dismiss()
                        val intent = Intent(requireContext(), DetailFeed::class.java).apply {
                            putExtra(DetailFeed.EXTRA_NEWS_ID, item.id)
                        }
                        startActivity(intent)
                    }

                    container.addView(rowBinding.root)
                    if (index < articles.lastIndex) {
                        container.addView(MaterialDivider(requireContext()).apply {
                            dividerInsetStart = (16 * resources.displayMetrics.density).toInt()
                            dividerInsetEnd = (16 * resources.displayMetrics.density).toInt()
                        })
                    }
                }
            }
        }

        dialog.setContentView(sheetBinding.root)
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
