package com.kshitiz.samachar24.ui.screen

import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.method.LinkMovementMethod
import android.util.TypedValue
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.view.ContextThemeWrapper
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.res.ResourcesCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.android.material.chip.Chip
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.snackbar.Snackbar
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.repository.NewsRepository
import com.kshitiz.samachar24.databinding.ActivityDetailBinding
import com.kshitiz.samachar24.databinding.ItemRelatedSourceBinding
import com.kshitiz.samachar24.usecase.FeedsUrl
import com.kshitiz.samachar24.util.DateTimeUtils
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
    }

    @Inject
    lateinit var newsRepository: NewsRepository

    private val binding: ActivityDetailBinding by lazy {
        ActivityDetailBinding.inflate(layoutInflater)
    }

    private var currentNewsItem: NewsItem? = null
    private var fullArticleText: String? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var isSpeaking = false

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
        initTts()
        loadNewsItem()
    }

    private fun initTts() {
        tts = TextToSpeech(this) { status ->
            isTtsReady = status == TextToSpeech.SUCCESS
            if (isTtsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        runOnUiThread {
                            isSpeaking = true
                            updateListenIcon()
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        runOnUiThread {
                            isSpeaking = false
                            updateListenIcon()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
                    override fun onError(utteranceId: String?) {
                        runOnUiThread {
                            isSpeaking = false
                            updateListenIcon()
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        runOnUiThread {
                            isSpeaking = false
                            updateListenIcon()
                        }
                    }
                })
            }
        }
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
            } else {
                Snackbar.make(binding.root, "Article not found.", Snackbar.LENGTH_SHORT).show()
            }
        }
    }

    private fun populateUi(newsItem: NewsItem) {
        binding.apply {
            tvTitle.text = TextUtils.parseHtml(newsItem.rssItem?.title.orEmpty()).trim()
            val relTime = newsItem.rssItem?.pubDate
                ?.takeIf { it.isNotBlank() }
                ?.let { DateTimeUtils.getRelativeTime(it) }
                .orEmpty()
            dateDetail.text = if (relTime.isNotBlank()) "· $relTime" else ""
            Glide.with(this@DetailFeed)
                .load(newsItem.rssItem?.image)
                .placeholder(R.drawable.ic_img_placeholder)
                .error(Glide.with(this@DetailFeed).load(newsItem.sourceImg))
                .into(detailImageView)

            val initialFallbackText = buildRichFallbackText(newsItem)
            contentDetail.text = initialFallbackText
            contentDetail.setTextSize(TypedValue.COMPLEX_UNIT_SP, newsRepository.getArticleFontSize())
            val useSerif = newsRepository.getReadingFont() == SharedPrefManager.FONT_STYLE_SERIF
            val bodyFont = ResourcesCompat.getFont(
                this@DetailFeed,
                if (useSerif) R.font.noto_serif_devanagari else R.font.mukta_regular
            )
            val titleFont = ResourcesCompat.getFont(
                this@DetailFeed,
                if (useSerif) R.font.noto_serif_devanagari else R.font.mukta_semibold
            )
            if (bodyFont != null) contentDetail.typeface = bodyFont
            if (titleFont != null) tvTitle.typeface = titleFont
            contentDetail.movementMethod = LinkMovementMethod.getInstance()
            authorTv.text = newsItem.rssItem?.author?.takeIf { it.isNotBlank() } ?: newsItem.source

            btnReadFull.isVisible = !newsItem.rssItem?.link.isNullOrBlank()
            btnReadFull.setOnClickListener { openCurrentArticleInReader() }

            // Use cached full article text if present, otherwise show shimmer and fetch in background
            val preCachedFullText = newsItem.fullContent
            if (!preCachedFullText.isNullOrBlank()) {
                fullArticleText = preCachedFullText
                contentDetail.text = preCachedFullText
                detailShimmerContainer.isVisible = false
            } else {
                val articleUrl = newsItem.rssItem?.link?.takeIf { it.isNotBlank() }
                if (articleUrl != null) {
                    detailShimmerContainer.isVisible = true
                    val shimmerAnim = android.animation.ObjectAnimator.ofFloat(
                        detailShimmerContainer, android.view.View.ALPHA, 0.4f, 1f
                    ).apply {
                        duration = 750L
                        repeatCount = android.animation.ValueAnimator.INFINITE
                        repeatMode = android.animation.ValueAnimator.REVERSE
                        start()
                    }

                    lifecycleScope.launch {
                        val result = newsRepository.fetchFullArticleText(articleUrl, newsItem.id)
                        shimmerAnim.cancel()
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
                R.id.menu_detail_listen -> {
                    toggleListen()
                    true
                }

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
        val engine = tts
        if (!isTtsReady || engine == null) {
            Snackbar.make(binding.root, "Speech engine not ready yet.", Snackbar.LENGTH_SHORT).show()
            return
        }
        if (isSpeaking) {
            engine.stop()
            isSpeaking = false
            updateListenIcon()
            return
        }
        val item = currentNewsItem ?: return
        val sourceLang = FeedsUrl.languageForSource(item.source)
        val locale = if (sourceLang == "EN") Locale.ENGLISH else Locale.forLanguageTag("ne-NP")
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.getDefault())
        }

        val titleText = TextUtils.parseHtml(item.rssItem?.title.orEmpty()).toString().trim()
        val bodyText = fullArticleText ?: TextUtils.parseHtml(
            (item.rssItem?.content ?: item.rssItem?.description).orEmpty()
        ).toString().trim()
        val spokenText = listOf(titleText, bodyText).filter { it.isNotBlank() }.joinToString(". ")
        if (spokenText.isBlank()) return

        engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "samachar_article_${item.id}")
    }

    private fun updateListenIcon() {
        val listenItem = binding.toolbar.menu.findItem(R.id.menu_detail_listen) ?: return
        listenItem.setIcon(if (isSpeaking) R.drawable.ic_stop else R.drawable.ic_volume_up)
        listenItem.title = if (isSpeaking) "Stop" else "Listen"
    }

    private fun toggleBookmark() {
        val newsId = currentNewsItem?.id ?: return
        val saved = newsRepository.toggleBookmark(newsId)
        updateBookmarkIcon(saved)
        val message = if (saved) "Saved to bookmarks" else "Removed from bookmarks"
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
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
                Snackbar.make(binding.root, "No browser app found.", Snackbar.LENGTH_SHORT).show()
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
            val container = binding.alsoCoveredContainer
            container.removeAllViews()
            related.forEachIndexed { index, item ->
                val rowBinding = ItemRelatedSourceBinding.inflate(layoutInflater, container, false)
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
                    .placeholder(R.drawable.ic_news)
                    .error(R.drawable.ic_news)
                    .into(rowBinding.relatedSourceLogo)

                rowBinding.root.setOnClickListener {
                    val intent = Intent(this@DetailFeed, DetailFeed::class.java).apply {
                        putExtra(EXTRA_NEWS_ID, item.id)
                    }
                    startActivity(intent)
                }

                container.addView(rowBinding.root)
                if (index < related.lastIndex) {
                    container.addView(MaterialDivider(this@DetailFeed).apply {
                        dividerInsetStart = (16 * resources.displayMetrics.density).toInt()
                        dividerInsetEnd = (16 * resources.displayMetrics.density).toInt()
                    })
                }
            }
        }
    }

    private fun buildRichFallbackText(newsItem: NewsItem): String {
        val rawContent = newsItem.rssItem?.content?.takeIf { it.isNotBlank() }
            ?: newsItem.rssItem?.description?.takeIf { it.isNotBlank() }
            .orEmpty()
        val parsed = TextUtils.parseHtml(rawContent).toString().trim()
        if (parsed.isBlank()) return "No content preview available."
        if (parsed.contains("\n\n")) return parsed

        val sentences = parsed.split(Regex("(?<=[.।!?])\\s+")).filter { it.isNotBlank() }
        return if (sentences.size >= 3) {
            sentences.chunked(3).joinToString("\n\n") { it.joinToString(" ") }
        } else {
            parsed
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}
