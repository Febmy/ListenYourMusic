package com.example.listenyourmusic.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.listenyourmusic.MainActivity
import com.example.listenyourmusic.R
import com.example.listenyourmusic.data.repository.AggregatorRepository
import com.example.listenyourmusic.databinding.FragmentHomeBinding
import com.example.listenyourmusic.databinding.ItemSonoraCardBinding
import com.example.listenyourmusic.domain.UnifiedTrack
import kotlinx.coroutines.launch

data class SonoraMixItem(
    val title: String,
    val subtitle: String,
    val query: String,
    val artworkUrl: String
)

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val repository = AggregatorRepository()
    private lateinit var trackAdapter: TrackAdapter
    private var homeTracks: List<UnifiedTrack> = emptyList()

    private val curatedMixes = listOf(
        SonoraMixItem(
            title = "Midnight Drive",
            subtitle = "Playlist • Sonora",
            query = "Indie Indonesia Malam",
            artworkUrl = "https://images.unsplash.com/photo-1614613535308-eb5fbd3d2c17?w=600&q=80"
        ),
        SonoraMixItem(
            title = "Ruang Tenang",
            subtitle = "Fokus & Akustik",
            query = "Acoustic Chill Indonesia",
            artworkUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=600&q=80"
        ),
        SonoraMixItem(
            title = "Sisi Kota",
            subtitle = "Indie Pop Hangat",
            query = "Tulus Hindia Nadin Amizah",
            artworkUrl = "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=600&q=80"
        )
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.ivHeroCover.load(curatedMixes.first().artworkUrl)

        // Setup Adapter Horizontal "Dibuat untukmu"
        binding.rvMadeForYou.adapter = SonoraMixAdapter(curatedMixes) { mix ->
            loadAndPlayMix(mix.query, autoPlayFirst = true)
        }
        binding.btnHomeSettings.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, SettingsFragment())
                .addToBackStack(null)
                .commit()
        }
        // Setup Adapter Daftar Lagu Vertikal
        trackAdapter = TrackAdapter { selectedTrack ->
            (activity as? MainActivity)?.playResolvedTrack(selectedTrack, homeTracks)
        }
        binding.rvHomeTracks.adapter = trackAdapter

        // Tombol "Putar mix" di kartu Hero
        binding.btnPlayHeroMix.setOnClickListener {
            if (homeTracks.isNotEmpty()) {
                (activity as? MainActivity)?.playResolvedTrack(homeTracks.first(), homeTracks)
            } else {
                loadAndPlayMix("Pop Indie Indonesia", autoPlayFirst = true)
            }
        }

        // Filter Chip di Beranda
        binding.chipGroupHome.setOnCheckedStateChangeListener { _, checkedIds ->
            val query = when (checkedIds.firstOrNull()) {
                R.id.chipHomeMusic -> "Top Hits Pop"
                R.id.chipHomeChill -> "Lagu Santai Malam"
                else -> "Indie Indonesia"
            }
            loadAndPlayMix(query, autoPlayFirst = false)
        }

        // Muat rekomendasi awal
        loadAndPlayMix("Indie Indonesia", autoPlayFirst = false)
    }

    private fun loadAndPlayMix(query: String, autoPlayFirst: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            if (autoPlayFirst) {
                Toast.makeText(requireContext(), "Menyiapkan mix: $query...", Toast.LENGTH_SHORT).show()
            }
            val results = repository.searchAllSources(query)
            if (_binding == null) return@launch

            homeTracks = results.take(8)
            trackAdapter.submitList(homeTracks)

            if (autoPlayFirst && homeTracks.isNotEmpty()) {
                (activity as? MainActivity)?.playResolvedTrack(homeTracks.first(), homeTracks)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class SonoraMixAdapter(
        private val items: List<SonoraMixItem>,
        private val onClick: (SonoraMixItem) -> Unit
    ) : RecyclerView.Adapter<SonoraMixAdapter.MixViewHolder>() {

        inner class MixViewHolder(val binding: ItemSonoraCardBinding) :
            RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MixViewHolder {
            val binding = ItemSonoraCardBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            return MixViewHolder(binding)
        }

        override fun onBindViewHolder(holder: MixViewHolder, position: Int) {
            val item = items[position]
            holder.binding.tvCardTitle.text = item.title
            holder.binding.tvCardSubtitle.text = item.subtitle
            holder.binding.ivCardArtwork.load(item.artworkUrl)
            holder.binding.root.setOnClickListener { onClick(item) }
        }

        override fun getItemCount(): Int = items.size
    }
}