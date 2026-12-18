package com.example.listenyourmusic.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.listenyourmusic.MainActivity
import com.example.listenyourmusic.data.local.AppDatabase
import com.example.listenyourmusic.databinding.FragmentLibraryBinding
import com.example.listenyourmusic.domain.UnifiedTrack
import kotlinx.coroutines.launch

class LibraryFragment : Fragment() {

    private var _binding: FragmentLibraryBinding? = null
    private val binding get() = _binding!!

    private lateinit var trackAdapter: TrackAdapter
    private var favoriteTracks: List<UnifiedTrack> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLibraryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        trackAdapter = TrackAdapter { selectedTrack ->
            // Putar lagu dari daftar favorit (tombol Next/Prev akan mengikuti antrean favorit!)
            (activity as? MainActivity)?.playResolvedTrack(selectedTrack, favoriteTracks)
        }
        binding.rvFavorites.adapter = trackAdapter

        observeFavorites()
    }

    private fun observeFavorites() {
        val ctx = context ?: return
        val dao = AppDatabase.getInstance(ctx).favoriteDao()
        viewLifecycleOwner.lifecycleScope.launch {
            dao.getAllFavorites().collect { entities ->
                val b = _binding
                if (b != null) {
                    favoriteTracks = entities.map { it.toUnifiedTrack() }
                    trackAdapter.submitList(favoriteTracks)

                    b.tvFavoriteCount.text = "${favoriteTracks.size} lagu tersimpan"
                    b.tvEmptyLibrary.visibility = if (favoriteTracks.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}