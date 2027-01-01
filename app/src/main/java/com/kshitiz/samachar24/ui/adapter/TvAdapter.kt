package com.kshitiz.samachar24.ui.adapter

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.color.MaterialColors
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.databinding.ItemTvChannelBinding

class TvAdapter(
    private val onWatchClicked: (LiveMediaSource) -> Unit,
    private val onFavoriteClicked: (LiveMediaSource) -> Unit = {},
    private val onLongClick: (LiveMediaSource) -> Unit = {}
) : ListAdapter<LiveMediaSource, TvAdapter.TvViewHolder>(DiffCallback) {

    private var favoriteIds: Set<String> = emptySet()
    private var healthMap: Map<String, Boolean> = emptyMap()

    fun setHealthMap(map: Map<String, Boolean>) {
        val oldMap = healthMap
        healthMap = map
        currentList.forEachIndexed { index, item ->
            if (oldMap[item.id] != map[item.id]) notifyItemChanged(index)
        }
    }

    fun setFavoriteIds(ids: Set<String>) {
        if (favoriteIds == ids) return
        val oldIds = favoriteIds
        favoriteIds = ids
        currentList.forEachIndexed { index, item ->
            if ((item.id in oldIds) != (item.id in ids)) {
                notifyItemChanged(index)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TvViewHolder {
        val binding = ItemTvChannelBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TvViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TvViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TvViewHolder(private val binding: ItemTvChannelBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(source: LiveMediaSource) {
            binding.txtTitle.text = source.title
            val isHealthy = healthMap[source.id]
            if (isHealthy == false) {
                binding.txtSubtitle.text = binding.root.context.getString(R.string.live_offline, source.subtitle)
            } else {
                binding.txtSubtitle.text = source.subtitle
            }

            Glide.with(binding.imgLogo)
                .load(source.logoUrl)
                .placeholder(R.drawable.ic_tv)
                .error(R.drawable.ic_tv)
                .into(binding.imgLogo)

            val isFavorite = source.id in favoriteIds
            binding.btnFavorite.setImageResource(
                if (isFavorite) R.drawable.ic_star_filled else R.drawable.ic_star_outline
            )
            val tintColor = if (isFavorite) {
                ContextCompat.getColor(binding.root.context, R.color.brand_primary)
            } else {
                MaterialColors.getColor(
                    binding.btnFavorite,
                    com.google.android.material.R.attr.colorOnSurfaceVariant
                )
            }
            binding.btnFavorite.imageTintList = ColorStateList.valueOf(tintColor)
            binding.btnFavorite.setOnClickListener {
                onFavoriteClicked(source)
            }

            binding.btnWatch.setOnClickListener {
                onWatchClicked(source)
            }
            binding.root.setOnClickListener {
                onWatchClicked(source)
            }
            binding.root.setOnLongClickListener {
                onLongClick(source)
                true
            }
        }
    }

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<LiveMediaSource>() {
            override fun areItemsTheSame(oldItem: LiveMediaSource, newItem: LiveMediaSource): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: LiveMediaSource, newItem: LiveMediaSource): Boolean {
                return oldItem == newItem
            }
        }
    }
}
