package com.example.listenyourmusic.ui

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.listenyourmusic.databinding.ItemTrackRowBinding
import com.example.listenyourmusic.domain.MusicSource
import com.example.listenyourmusic.domain.UnifiedTrack

class TrackAdapter(
    private val onTrackClick: (UnifiedTrack) -> Unit
) : RecyclerView.Adapter<TrackAdapter.TrackViewHolder>() {

    private val items = mutableListOf<UnifiedTrack>()

    fun submitList(newItems: List<UnifiedTrack>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    inner class TrackViewHolder(private val binding: ItemTrackRowBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(track: UnifiedTrack) {
            binding.tvTrackTitle.text = track.title
            binding.tvTrackArtist.text = track.artist
            binding.ivTrackArtwork.load(track.artworkUrl)

            // Warna badge sesuai asal API
            when (track.source) {
                MusicSource.SPOTIFY -> {
                    binding.tvSourceTag.text = "SPOTIFY"
                    binding.tvSourceTag.setBackgroundColor(Color.parseColor("#1DB954"))
                    binding.tvSourceTag.setTextColor(Color.BLACK)
                }
                MusicSource.YOUTUBE -> {
                    binding.tvSourceTag.text = "YOUTUBE"
                    binding.tvSourceTag.setBackgroundColor(Color.parseColor("#FF0033"))
                    binding.tvSourceTag.setTextColor(Color.WHITE)
                }
                MusicSource.LOCAL -> {
                    binding.tvSourceTag.text = "LOCAL"
                    binding.tvSourceTag.setBackgroundColor(Color.parseColor("#8E8E93"))
                    binding.tvSourceTag.setTextColor(Color.WHITE)
                }
                MusicSource.APPLE_MUSIC -> {
                    binding.tvSourceTag.text = "APPLE MUSIC"
                    binding.tvSourceTag.setBackgroundColor(Color.parseColor("#FA243C"))
                    binding.tvSourceTag.setTextColor(Color.WHITE)
                }
            }

            binding.root.setOnClickListener { onTrackClick(track) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TrackViewHolder {
        val binding = ItemTrackRowBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return TrackViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TrackViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size
}