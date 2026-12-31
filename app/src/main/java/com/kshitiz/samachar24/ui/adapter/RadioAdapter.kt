package com.kshitiz.samachar24.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.databinding.ItemFmStationBinding

class RadioAdapter(
    private val onPlayClicked: (LiveMediaSource) -> Unit
) : ListAdapter<LiveMediaSource, RadioAdapter.RadioViewHolder>(DiffCallback) {

    private var currentPlayingId: String? = null
    private var isPlaying: Boolean = false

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

        fun bind(source: LiveMediaSource) {
            binding.txtTitle.text = source.title
            binding.txtSubtitle.text = source.subtitle

            Glide.with(binding.imgLogo)
                .load(source.logoUrl)
                .placeholder(R.drawable.ic_radio)
                .error(R.drawable.ic_radio)
                .into(binding.imgLogo)

            val isCurrentItemPlaying = (source.id == currentPlayingId) && isPlaying

            if (isCurrentItemPlaying) {
                binding.btnPlay.setIconResource(R.drawable.ic_pause)
            } else {
                binding.btnPlay.setIconResource(R.drawable.ic_play_arrow)
            }

            binding.btnPlay.setOnClickListener {
                onPlayClicked(source)
            }
            binding.root.setOnClickListener {
                onPlayClicked(source)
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
