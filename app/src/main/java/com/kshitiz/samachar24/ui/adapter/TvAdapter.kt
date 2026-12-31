package com.kshitiz.samachar24.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.databinding.ItemTvChannelBinding

class TvAdapter(
    private val onWatchClicked: (LiveMediaSource) -> Unit
) : ListAdapter<LiveMediaSource, TvAdapter.TvViewHolder>(DiffCallback) {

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
            binding.txtSubtitle.text = source.subtitle

            Glide.with(binding.imgLogo)
                .load(source.logoUrl)
                .placeholder(R.drawable.ic_tv)
                .error(R.drawable.ic_tv)
                .into(binding.imgLogo)

            binding.btnWatch.setOnClickListener {
                onWatchClicked(source)
            }
            binding.root.setOnClickListener {
                onWatchClicked(source)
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
