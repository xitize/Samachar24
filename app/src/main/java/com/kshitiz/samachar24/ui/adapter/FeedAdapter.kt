package com.kshitiz.samachar24.ui.adapter

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.databinding.ItemFeedBinding
import com.kshitiz.samachar24.databinding.ItemFeedHeroBinding
import com.kshitiz.samachar24.ui.model.StoryCluster
import com.kshitiz.samachar24.usecase.FeedItem
import com.kshitiz.samachar24.usecase.FeedsUrl
import com.kshitiz.samachar24.util.DateTimeUtils
import com.kshitiz.samachar24.util.TextUtils

class FeedAdapter(
    private val onItemClicked: (NewsItem) -> Unit,
    private val onMoreSourcesClicked: (StoryCluster) -> Unit
) : ListAdapter<StoryCluster, RecyclerView.ViewHolder>(ClusterDiffCallback()) {

    companion object {
        private const val VIEW_TYPE_HERO = 0
        private const val VIEW_TYPE_COMPACT = 1
    }

    private var readIds: Set<String> = emptySet()

    fun setReadIds(ids: Set<String>) {
        if (readIds == ids) return
        val oldIds = readIds
        readIds = ids
        currentList.forEachIndexed { index, cluster ->
            val id = cluster.lead.id
            if ((id in oldIds) != (id in ids)) {
                notifyItemChanged(index)
            }
        }
    }

    override fun getItemViewType(position: Int): Int {
        val lead = getItem(0).lead
        val hasImage = !lead.rssItem?.image.isNullOrBlank() || lead.imageUrl.isNotBlank()
        return if (position == 0 && hasImage) {
            VIEW_TYPE_HERO
        } else {
            VIEW_TYPE_COMPACT
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_HERO) {
            HeroViewHolder(ItemFeedHeroBinding.inflate(inflater, parent, false))
        } else {
            CompactViewHolder(ItemFeedBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val cluster = getItem(position)
        val isRead = cluster.lead.id in readIds
        when (holder) {
            is HeroViewHolder -> holder.bind(cluster, isRead)
            is CompactViewHolder -> holder.bind(cluster, isRead)
        }
        holder.itemView.setOnClickListener {
            onItemClicked(cluster.lead)
        }
    }

    class ClusterDiffCallback : DiffUtil.ItemCallback<StoryCluster>() {
        override fun areItemsTheSame(oldItem: StoryCluster, newItem: StoryCluster): Boolean {
            return oldItem.lead.id == newItem.lead.id
        }

        override fun areContentsTheSame(oldItem: StoryCluster, newItem: StoryCluster): Boolean {
            return oldItem == newItem
        }
    }

    private fun formatMoreLabel(context: Context, extraCount: Int): String {
        val base = context.resources.getQuantityString(R.plurals.more_sources, extraCount, extraCount)
        return if (extraCount >= 3) context.getString(R.string.trending_prefix, base) else base
    }

    private fun buildMetaSuffix(
        source: String?,
        pubDate: String?,
        hasOfflineCopy: Boolean
    ): String {
        val isNepali = FeedsUrl.languageForSource(source) == FeedItem.LANG_NP
        val relTime = pubDate
            ?.takeIf { it.isNotBlank() }
            ?.let { DateTimeUtils.getRelativeTime(it, useNepali = isNepali) }
            .orEmpty()
        val categoryLabel = TextUtils.localizedCategory(FeedsUrl.categoryForSource(source), isNepali)
        val parts = buildList {
            if (categoryLabel.isNotBlank() && categoryLabel != "General") add(categoryLabel)
            if (relTime.isNotBlank()) add(relTime)
            if (hasOfflineCopy) add(if (isNepali) "अफलाइन" else "Offline")
        }
        return if (parts.isNotEmpty()) "· ${parts.joinToString(" · ")}" else ""
    }

    private fun extractSummary(item: NewsItem): String {
        val raw = item.rssItem?.description?.takeIf { it.isNotBlank() }
            ?: item.rssItem?.content?.takeIf { it.isNotBlank() }
            ?: return ""
        return TextUtils.parseHtml(raw).toString().replace(Regex("\\s+"), " ").trim()
    }

    inner class HeroViewHolder(private val binding: ItemFeedHeroBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(cluster: StoryCluster, isRead: Boolean) {
            val item = cluster.lead
            binding.apply {
                val rssItem = item.rssItem
                title.text = TextUtils.parseHtml(rssItem?.title.orEmpty()).trim()
                title.alpha = if (isRead) 0.6f else 1f
                source.text = item.source.orEmpty()
                date.text = buildMetaSuffix(item.source, rssItem?.pubDate, !item.fullContent.isNullOrBlank())

                val excerpt = extractSummary(item)
                summary.isVisible = excerpt.isNotBlank()
                summary.text = excerpt

                val extraCount = cluster.extraSourceCount
                tvMoreSources.isVisible = extraCount > 0
                if (extraCount > 0) {
                    tvMoreSources.text = "${formatMoreLabel(root.context, extraCount)} ›"
                    tvMoreSources.setOnClickListener { onMoreSourcesClicked(cluster) }
                } else {
                    tvMoreSources.setOnClickListener(null)
                }

                val monogram = TextUtils.createMonogramDrawable(item.source)
                Glide.with(root.context)
                    .load(item.sourceImg)
                    .placeholder(monogram)
                    .error(monogram)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .into(sourceLogo)

                val imageUrl = rssItem?.image?.takeIf { it.isNotBlank() }
                    ?: item.imageUrl.takeIf { it.isNotBlank() }
                heroImageContainer.isVisible = imageUrl != null
                if (imageUrl != null) {
                    Glide.with(root.context)
                        .load(imageUrl)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .listener(hideOnFailListener(heroImageContainer))
                        .into(imageView)
                } else {
                    Glide.with(root.context).clear(imageView)
                }
            }
        }
    }

    private fun hideOnFailListener(view: android.view.View): RequestListener<Drawable> {
        return object : RequestListener<Drawable> {
            override fun onLoadFailed(
                e: GlideException?,
                model: Any?,
                target: Target<Drawable>,
                isFirstResource: Boolean
            ): Boolean {
                view.isVisible = false
                return true
            }

            override fun onResourceReady(
                resource: Drawable,
                model: Any,
                target: Target<Drawable>?,
                dataSource: DataSource,
                isFirstResource: Boolean
            ): Boolean = false
        }
    }

    inner class CompactViewHolder(private val binding: ItemFeedBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(cluster: StoryCluster, isRead: Boolean) {
            val item = cluster.lead
            binding.apply {
                val rssItem = item.rssItem
                title.text = TextUtils.parseHtml(rssItem?.title.orEmpty()).trim()
                title.alpha = if (isRead) 0.58f else 1f
                source.text = item.source.orEmpty()
                date.text = buildMetaSuffix(item.source, rssItem?.pubDate, !item.fullContent.isNullOrBlank())

                val extraCount = cluster.extraSourceCount
                tvMoreSources.isVisible = extraCount > 0
                if (extraCount > 0) {
                    tvMoreSources.text = "${formatMoreLabel(root.context, extraCount)} ›"
                    tvMoreSources.setOnClickListener { onMoreSourcesClicked(cluster) }
                } else {
                    tvMoreSources.setOnClickListener(null)
                }

                val monogram = TextUtils.createMonogramDrawable(item.source)
                Glide.with(root.context)
                    .load(item.sourceImg)
                    .placeholder(monogram)
                    .error(monogram)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .into(sourceLogo)

                val imageUrl = rssItem?.image?.takeIf { it.isNotBlank() }
                    ?: item.imageUrl.takeIf { it.isNotBlank() }
                imageView.isVisible = imageUrl != null
                summary.isVisible = imageUrl == null && extractSummary(item).isNotBlank()
                if (imageUrl == null) {
                    summary.text = extractSummary(item)
                }
                if (imageUrl != null) {
                    Glide.with(root.context)
                        .load(imageUrl)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .listener(hideOnFailListener(imageView))
                        .into(imageView)
                } else {
                    Glide.with(root.context).clear(imageView)
                }
            }
        }
    }
}
