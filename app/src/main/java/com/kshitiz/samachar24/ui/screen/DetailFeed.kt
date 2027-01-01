package com.kshitiz.samachar24.ui.screen

import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.util.TypedValue
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.view.ContextThemeWrapper
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.res.ResourcesCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.google.android.material.chip.Chip
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.snackbar.Snackbar
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.repository.ArticleExtractor
import com.kshitiz.samachar24.data.repository.NewsRepository
import com.kshitiz.samachar24.databinding.ActivityDetailBinding
import com.kshitiz.samachar24.databinding.ItemRelatedSourceBinding
import com.kshitiz.samachar24.ui.adapter.hideOnFailListener
import com.kshitiz.samachar24.usecase.FeedsUrl
import com.kshitiz.samachar24.util.DateTimeUtils
import com.kshitiz.samachar24.service.ArticleTtsManager
import com.kshitiz.samachar24.util.SharedPrefManager
import com.kshitiz.samachar24.util.TextUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class DetailFeed : AppCompatActivity() {

    companion object {
        const val EXTRA_NEWS_ID = "NEWS_ID"

        /** The photo the list showed, which may come from another outlet covering the same story */
        const val EXTRA_IMAGE_URL = "IMAGE_URL"
    }

    @Inject
    lateinit var newsRepository: NewsRepository

    @Inject
    lateinit var articleTtsManager: ArticleTtsManager

    private val binding: ActivityDetailBinding by lazy {
        ActivityDetailBinding.inflate(layoutInflater)
    }

    private val notifPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private fun checkNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private var currentNewsItem: NewsItem? = null
    private var fullArticleText: String? = null
    private var shimmerAnim: ObjectAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val inset = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, inset.top, 0, inset.bottom)
            insets
        }
        setupToolbar()
        setupArticleBar()
        setupReadingProgress()
        observeTtsState()
        loadNewsItem()
    }

    private fun setupArticleBar() {
        binding.btnListen.setOnClickListener { toggleListen() }
        binding.btnTextSize.setOnClickListener { showReaderFontDialog() }
        binding.btnOtherSources.setOnClickListener {
            binding.detailScrollView.smoothScrollTo(0, binding.alsoCoveredSection.top)
        }
    }

    private fun showMessage(@StringRes message: Int, duration: Int = Snackbar.LENGTH_SHORT) {
        Snackbar.make(binding.root, message, duration).setAnchorView(binding.articleBar).show()
    }

    private fun setupReadingProgress() {
        binding.detailScrollView.setOnScrollChangeListener { v, _, scrollY, _, _ ->
            val scrollView = v as? androidx.core.widget.NestedScrollView ?: return@setOnScrollChangeListener
            val child = scrollView.getChildAt(0) ?: return@setOnScrollChangeListener
            val maxScroll = (child.height - scrollView.height).coerceAtLeast(1)
            val progress = ((scrollY.toFloat() / maxScroll.toFloat()) * 100f).toInt().coerceIn(0, 100)
            binding.readingProgress.setProgressCompat(progress, false)
        }
    }

    private fun showReaderFontDialog() {
        val prefs = SharedPrefManager(this)
        val currentSize = prefs.getArticleFontSize()
        val currentFont = prefs.getReadingFont()
        fun label(textRes: Int, isSelected: Boolean): String {
            val text = getString(textRes)
            return if (isSelected) getString(R.string.option_selected, text) else text
        }
        val options = arrayOf(
            label(R.string.text_small, currentSize == SharedPrefManager.FONT_SMALL),
            label(R.string.text_medium, currentSize == SharedPrefManager.FONT_MEDIUM),
            label(R.string.text_large, currentSize == SharedPrefManager.FONT_LARGE),
            getString(
                if (currentFont == SharedPrefManager.FONT_STYLE_SERIF) {
                    R.string.font_switch_to_sans
                } else {
                    R.string.font_switch_to_serif
                }
            )
        )
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(R.string.reading_appearance)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> prefs.setArticleFontSize(SharedPrefManager.FONT_SMALL)
                    1 -> prefs.setArticleFontSize(SharedPrefManager.FONT_MEDIUM)
                    2 -> prefs.setArticleFontSize(SharedPrefManager.FONT_LARGE)
                    3 -> {
                        val nextFont = if (currentFont == SharedPrefManager.FONT_STYLE_SERIF) {
                            SharedPrefManager.FONT_STYLE_SANS
                        } else {
                            SharedPrefManager.FONT_STYLE_SERIF
                        }
                        prefs.setReadingFont(nextFont)
                    }
                }
                applyReaderTypography(prefs.getArticleFontSize(), prefs.getReadingFont())
            }
            .show()
    }

    private fun applyReaderTypography(sizeSp: Float, fontStyle: String) {
        binding.contentDetail.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        val useSerif = fontStyle == SharedPrefManager.FONT_STYLE_SERIF
        ResourcesCompat.getFont(
            this,
            if (useSerif) R.font.noto_serif_devanagari else R.font.mukta_regular
        )?.let { binding.contentDetail.typeface = it }
    }

    private fun observeTtsState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    articleTtsManager.failures.collect {
                        showMessage(R.string.article_listen_unavailable, Snackbar.LENGTH_LONG)
                    }
                }
                articleTtsManager.isSpeaking.collect { speaking ->
                    val isThisArticle =
                        articleTtsManager.currentArticleSource.value?.id == currentNewsItem?.id
                    updateListenIcon(speaking && isThisArticle)
                }
            }
        }
    }

    override fun onDestroy() {
        shimmerAnim?.cancel()
        shimmerAnim = null
        super.onDestroy()
    }

    private fun loadNewsItem() {
        val newsId = intent.getStringExtra(EXTRA_NEWS_ID)
        if (newsId.isNullOrBlank()) {
            finish()
            return
        }
        newsRepository.markArticleRead(newsId)
        lifecycleScope.launch {
            val newsItem = newsRepository.getNewsItemById(newsId)
            if (newsItem != null) {
                currentNewsItem = newsItem
                populateUi(newsItem)
                updateBookmarkIcon(newsRepository.isBookmarked(newsItem.id))
                loadRelatedSources(newsItem)
                loadMoreFromSource(newsItem)
            } else {
                showMessage(R.string.article_not_found)
            }
        }
    }

    private fun populateUi(newsItem: NewsItem) {
        binding.apply {
            tvTitle.text = TextUtils.parseHtml(newsItem.rssItem?.title.orEmpty()).trim()
            val isNepali = FeedsUrl.languageForSource(newsItem.source) == com.kshitiz.samachar24.usecase.FeedItem.LANG_NP
            val relTime = newsItem.rssItem?.pubDate
                ?.takeIf { it.isNotBlank() }
                ?.let { DateTimeUtils.getRelativeTime(it, useNepali = isNepali) }
                .orEmpty()
            val bodyForEstimate = newsItem.fullContent ?: newsItem.rssItem?.content ?: newsItem.rssItem?.description.orEmpty()
            val readTime = TextUtils.estimateReadingTime(bodyForEstimate, isNepali)
            articleMeta.text = listOf(newsItem.source, newsItem.rssItem?.author, relTime, readTime)
                .filterNot { it.isNullOrBlank() }
                .distinct()
                .joinToString(" · ")
            listenSubtitle.text = readTime
            val imageUrl = listOf(newsItem.rssItem?.image, newsItem.imageUrl, intent.getStringExtra(EXTRA_IMAGE_URL))
                .firstOrNull { !it.isNullOrBlank() }
            detailImageView.isVisible = imageUrl != null
            if (imageUrl != null) {
                Glide.with(this@DetailFeed)
                    .load(imageUrl)
                    .placeholder(R.drawable.ic_img_placeholder)
                    .listener(hideOnFailListener(detailImageView))
                    .into(detailImageView)
            }

            val initialFallbackText = buildRichFallbackText(newsItem)
            contentDetail.text = initialFallbackText
            applyReaderTypography(newsRepository.getArticleFontSize(), newsRepository.getReadingFont())
            contentDetail.movementMethod = LinkMovementMethod.getInstance()

            btnReadFull.isVisible = !newsItem.rssItem?.link.isNullOrBlank()
            btnReadFull.setOnClickListener { openCurrentArticleInReader() }

            // Use cached full article text if present, otherwise show shimmer and fetch in background
            val preCachedFullText = newsItem.fullContent?.let(ArticleExtractor::removeBoilerplate)
            if (!preCachedFullText.isNullOrBlank()) {
                fullArticleText = preCachedFullText
                contentDetail.text = preCachedFullText
                detailShimmerContainer.isVisible = false
            } else {
                val articleUrl = newsItem.rssItem?.link?.takeIf { it.isNotBlank() }
                if (articleUrl != null) {
                    detailShimmerContainer.isVisible = true
                    shimmerAnim?.cancel()
                    shimmerAnim = ObjectAnimator.ofFloat(
                        detailShimmerContainer, android.view.View.ALPHA, 0.4f, 1f
                    ).apply {
                        duration = 750L
                        repeatCount = android.animation.ValueAnimator.INFINITE
                        repeatMode = android.animation.ValueAnimator.REVERSE
                        start()
                    }

                    lifecycleScope.launch {
                        val result = newsRepository.fetchFullArticleText(articleUrl, newsItem.id)
                        shimmerAnim?.cancel()
                        shimmerAnim = null
                        detailShimmerContainer.isVisible = false
                        detailShimmerContainer.alpha = 1f

                        result.onSuccess { fullText ->
                            if (fullText.length >= initialFallbackText.length) {
                                fullArticleText = fullText
                                contentDetail.text = fullText
                            } else {
                                fullArticleText = initialFallbackText
                            }
                        }.onFailure {
                            fullArticleText = initialFallbackText
                        }
                    }
                } else {
                    detailShimmerContainer.isVisible = false
                    fullArticleText = initialFallbackText
                }
            }

            val categories = newsItem.rssItem?.categories
            if (!categories.isNullOrEmpty()) {
                categoryChipGroup.isVisible = true
                categoryChipGroup.removeAllViews()

                categories.take(6).forEach { category ->
                    val chip = Chip(
                        ContextThemeWrapper(
                            this@DetailFeed,
                            R.style.Widget_App_SmallChip
                        ), null, 0
                    )
                    chip.isClickable = false
                    chip.isCheckable = false
                    chip.isFocusable = false
                    chip.text = category
                    categoryChipGroup.addView(chip)
                }
            } else {
                categoryChipGroup.isVisible = false
            }
        }
    }

    private fun setupToolbar() {
        binding.toolbar.title = ""
        binding.toolbar.inflateMenu(R.menu.detail_feed_menu)
        binding.toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.menu_detail_bookmark -> {
                    toggleBookmark()
                    true
                }

                R.id.menu_detail_share -> {
                    shareCurrentArticle()
                    true
                }

                R.id.menu_detail_open_in_web -> {
                    openCurrentArticleInReader()
                    true
                }

                else -> false
            }
        }
    }

    private fun toggleListen() {
        val item = currentNewsItem ?: return
        val currentId = articleTtsManager.currentArticleSource.value?.id
        if (currentId == item.id) {
            if (articleTtsManager.isSpeaking.value) {
                articleTtsManager.stop()
            } else {
                articleTtsManager.togglePlayPause() // paused from the mini player
            }
            return
        }
        checkNotificationPermission()

        val titleText = TextUtils.parseHtml(item.rssItem?.title.orEmpty()).toString().trim()
        val bodyText = fullArticleText ?: ArticleExtractor.removeFeedFooter(
            TextUtils.parseHtml((item.rssItem?.content ?: item.rssItem?.description).orEmpty()).toString().trim()
        )

        if (bodyText.isBlank() && titleText.isBlank()) {
            showMessage(R.string.article_no_text)
            return
        }

        val started = articleTtsManager.speakArticle(
            articleId = item.id,
            title = titleText,
            sourceName = item.source.orEmpty(),
            logoUrl = item.sourceImg.orEmpty(),
            content = bodyText
        )
        if (!started) {
            showMessage(R.string.article_listen_unavailable, Snackbar.LENGTH_LONG)
            return
        }
        updateListenIcon(true)
        showMessage(R.string.article_playing)
    }

    private fun updateListenIcon(isSpeaking: Boolean = articleTtsManager.isSpeaking.value) {
        binding.listenIcon.setImageResource(if (isSpeaking) R.drawable.ic_stop else R.drawable.ic_volume_up)
        binding.listenTitle.setText(
            if (isSpeaking) R.string.article_listening else R.string.article_listen_title
        )
        ViewCompat.replaceAccessibilityAction(
            binding.btnListen,
            AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK,
            getString(if (isSpeaking) R.string.article_stop_listening else R.string.article_listen),
            null
        )
    }

    private fun toggleBookmark() {
        val newsId = currentNewsItem?.id ?: return
        lifecycleScope.launch {
            val saved = newsRepository.toggleBookmark(newsId)
            updateBookmarkIcon(saved)
            val message = if (saved) R.string.article_saved else R.string.article_unsaved
            showMessage(message)
        }
    }

    private fun updateBookmarkIcon(isSaved: Boolean) {
        val bookmarkItem = binding.toolbar.menu.findItem(R.id.menu_detail_bookmark) ?: return
        bookmarkItem.setIcon(
            if (isSaved) R.drawable.ic_bookmark else R.drawable.ic_bookmark_border
        )
    }

    private fun shareCurrentArticle() {
        val rssItem = currentNewsItem?.rssItem ?: return
        val link = rssItem.link?.takeIf { it.isNotBlank() } ?: return
        val title = TextUtils.parseHtml(rssItem.title.orEmpty()).toString().trim()
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$title\n$link")
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.send_to)))
    }

    private fun openCurrentArticleInReader() {
        val link = currentNewsItem?.rssItem?.link?.takeIf { it.isNotBlank() } ?: return
        val uri = link.toUri()
        runCatching {
            val customTabsIntent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
            customTabsIntent.launchUrl(this, uri)
        }.onFailure {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            }.onFailure {
                showMessage(R.string.no_browser)
            }
        }
    }

    private fun loadRelatedSources(target: NewsItem) {
        lifecycleScope.launch {
            val related = newsRepository.getRelatedArticles(target)
            if (related.isEmpty()) {
                binding.alsoCoveredSection.isVisible = false
                return@launch
            }
            binding.alsoCoveredSection.isVisible = true
            binding.btnOtherSources.isVisible = true
            binding.btnOtherSources.text =
                resources.getQuantityString(R.plurals.more_sources, related.size, related.size)
            val container = binding.alsoCoveredContainer
            container.removeAllViews()
            related.forEachIndexed { index, item ->
                val rowBinding = ItemRelatedSourceBinding.inflate(layoutInflater, container, false)
                rowBinding.root.updatePadding(left = 0, right = 0)
                rowBinding.relatedSourceName.text = item.source.orEmpty()
                val relTime = item.rssItem?.pubDate
                    ?.takeIf { it.isNotBlank() }
                    ?.let { DateTimeUtils.getRelativeTime(it) }
                    .orEmpty()
                rowBinding.relatedSourceDate.text = if (relTime.isNotBlank()) "· $relTime" else ""
                rowBinding.relatedSourceTitle.text =
                    TextUtils.parseHtml(item.rssItem?.title.orEmpty()).trim()

                Glide.with(this@DetailFeed)
                    .load(item.sourceImg)
                    .placeholder(TextUtils.createMonogramDrawable(item.source))
                    .error(TextUtils.createMonogramDrawable(item.source))
                    .into(rowBinding.relatedSourceLogo)

                rowBinding.root.setOnClickListener {
                    val intent = Intent(this@DetailFeed, DetailFeed::class.java).apply {
                        putExtra(EXTRA_NEWS_ID, item.id)
                    }
                    startActivity(intent)
                }

                container.addView(rowBinding.root)
                if (index < related.lastIndex) {
                    container.addView(MaterialDivider(this@DetailFeed))
                }
            }
        }
    }

    private fun loadMoreFromSource(target: NewsItem) {
        val sourceName = target.source?.takeIf { it.isNotBlank() } ?: return
        lifecycleScope.launch {
            val items = newsRepository.getArticlesBySource(sourceName)
                .filterNot { it.id == target.id }
                .take(4)
            if (items.isEmpty()) {
                binding.moreFromSourceSection.isVisible = false
                return@launch
            }
            binding.moreFromSourceSection.isVisible = true
            binding.txtMoreFromSourceTitle.text = getString(R.string.article_more_from, sourceName)
            val container = binding.moreFromSourceContainer
            container.removeAllViews()
            val isNepali = FeedsUrl.languageForSource(sourceName) == com.kshitiz.samachar24.usecase.FeedItem.LANG_NP
            items.forEachIndexed { index, item ->
                val rowBinding = ItemRelatedSourceBinding.inflate(layoutInflater, container, false)
                rowBinding.root.updatePadding(left = 0, right = 0)
                rowBinding.relatedSourceName.text = sourceName
                val relTime = item.rssItem?.pubDate
                    ?.takeIf { it.isNotBlank() }
                    ?.let { DateTimeUtils.getRelativeTime(it, useNepali = isNepali) }
                    .orEmpty()
                rowBinding.relatedSourceDate.text = if (relTime.isNotBlank()) "· $relTime" else ""
                rowBinding.relatedSourceTitle.text =
                    TextUtils.parseHtml(item.rssItem?.title.orEmpty()).trim()

                val monogram = TextUtils.createMonogramDrawable(sourceName)
                Glide.with(this@DetailFeed)
                    .load(item.sourceImg)
                    .placeholder(monogram)
                    .error(monogram)
                    .into(rowBinding.relatedSourceLogo)

                rowBinding.root.setOnClickListener {
                    val intent = Intent(this@DetailFeed, DetailFeed::class.java).apply {
                        putExtra(EXTRA_NEWS_ID, item.id)
                    }
                    startActivity(intent)
                }

                container.addView(rowBinding.root)
                if (index < items.lastIndex) {
                    container.addView(MaterialDivider(this@DetailFeed))
                }
            }
        }
    }

    private fun buildRichFallbackText(newsItem: NewsItem): String {
        val rawContent = newsItem.rssItem?.content?.takeIf { it.isNotBlank() }
            ?: newsItem.rssItem?.description?.takeIf { it.isNotBlank() }
            .orEmpty()
        val parsed = ArticleExtractor.removeFeedFooter(TextUtils.parseHtml(rawContent).toString().trim())
        if (parsed.isBlank()) return getString(R.string.article_no_preview)
        if (parsed.contains("\n\n")) return parsed

        val sentences = parsed.split(Regex("(?<=[.।!?])\\s+")).filter { it.isNotBlank() }
        return if (sentences.size >= 3) {
            sentences.chunked(3).joinToString("\n\n") { it.joinToString(" ") }
        } else {
            parsed
        }
    }
}
