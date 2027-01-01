package com.kshitiz.samachar24.ui.adapter

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.R as AppCompatR
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.R as MaterialR
import com.google.android.material.color.MaterialColors
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.databinding.ItemFmStationBinding

class RadioAdapter(
    private val onPlayClicked: (LiveMediaSource) -> Unit,
    private val onFavoriteClicked: (LiveMediaSource) -> Unit = {},
    private val onLongClick: (LiveMediaSource) -> Unit = {}
) : ListAdapter<LiveMediaSource, RadioAdapter.RadioViewHolder>(DiffCallback) {

    private var currentPlayingId: String? = null
    private var isPlaying: Boolean = false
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

    fun setPlaybackStatus(playingId: String?, playing: Boolean) {
        if (currentPlayingId == playingId && isPlaying == playing) return
        val oldId = currentPlayingId
        currentPlayingId = playingId
        this.isPlaying = playing

        currentList.forEachIndexed { index, item ->
            if (item.id == oldId || item.id == playingId) {
                notifyItemChanged(index)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RadioViewHolder {
        val binding = ItemFmStationBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return RadioViewHolder(binding)
    }

    override fun onBindViewHolder(holder: RadioViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class RadioViewHolder(private val binding: ItemFmStationBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private fun color(attr: Int) = MaterialColors.getColor(binding.root, attr)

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
                .placeholder(R.drawable.ic_radio)
                .error(R.drawable.ic_radio)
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

            val isCurrentItemPlaying = (source.id == currentPlayingId) && isPlaying
            binding.cardStation.setCardBackgroundColor(
                if (isCurrentItemPlaying) color(MaterialR.attr.colorSurfaceContainerHigh) else Color.TRANSPARENT
            )
            binding.btnPlay.setIconResource(
                if (isCurrentItemPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow
            )
            binding.btnPlay.backgroundTintList = ColorStateList.valueOf(
                color(if (isCurrentItemPlaying) AppCompatR.attr.colorPrimary else MaterialR.attr.colorSurfaceContainerHigh)
            )
            binding.btnPlay.iconTint = ColorStateList.valueOf(
                color(if (isCurrentItemPlaying) MaterialR.attr.colorOnPrimary else MaterialR.attr.colorOnSurface)
            )

            binding.btnPlay.setOnClickListener {
                onPlayClicked(source)
            }
            binding.root.setOnClickListener {
                onPlayClicked(source)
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
