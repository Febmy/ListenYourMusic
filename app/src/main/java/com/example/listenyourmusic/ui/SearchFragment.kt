package com.example.listenyourmusic.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.listenyourmusic.MainActivity
import com.example.listenyourmusic.data.repository.AggregatorRepository
import com.example.listenyourmusic.databinding.FragmentSearchBinding
import com.example.listenyourmusic.domain.MusicSource
import com.example.listenyourmusic.domain.UnifiedTrack
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!

    private lateinit var trackAdapter: TrackAdapter
    private val repository = AggregatorRepository()

    private var currentResults: List<UnifiedTrack> = emptyList()
    private var selectedSource: MusicSource? = MusicSource.YOUTUBE
    private var searchJob: Job? = null
    private var apiSearchJob: Job? = null
    private var lastSearchedQuery: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupSearchAndFilter()

        // Muat rekomendasi awal hanya jika daftar masih kosong
        if (currentResults.isEmpty()) {
            performApiSearch("Lofi Chill Beats")
        } else {
            applySourceFilter()
        }
    }

    private fun setupRecyclerView() {
        trackAdapter = TrackAdapter { selectedTrack ->
            // Kirim lagu ke MainActivity untuk langsung diputar dari cache / resolver
            (activity as? MainActivity)?.playResolvedTrack(selectedTrack, currentResults)
        }
        binding.rvTracks.adapter = trackAdapter
    }

    private fun setupSearchAndFilter() {
        // Karena semua lagu khusus YouTube Music, sembunyikan filter sumber lain
        binding.chipGroupSource.visibility = View.GONE
        selectedSource = MusicSource.YOUTUBE

        binding.etSearchQuery.doAfterTextChanged { editable ->
            val query = editable?.toString()?.trim().orEmpty()
            searchJob?.cancel()
            if (query.isNotEmpty() && query != lastSearchedQuery) {
                searchJob = viewLifecycleOwner.lifecycleScope.launch {
                    delay(300) // Lebih responsif (300ms)
                    performApiSearch(query)
                }
            }
        }
    }

    private fun performApiSearch(query: String) {
        val currentBinding = _binding ?: return
        lastSearchedQuery = query
        apiSearchJob?.cancel() // Batalkan pencarian & pra-resolusi lama agar tidak menumpuk

        currentBinding.progressSearch.visibility = View.VISIBLE
        apiSearchJob = viewLifecycleOwner.lifecycleScope.launch {
            val results = repository.searchAllSources(query)
            val b = _binding ?: return@launch
            currentResults = results
            b.progressSearch.visibility = View.GONE
            applySourceFilter()

            // Pra-resolusi link audio 5 lagu teratas di latar belakang agar instan 0ms saat diklik
            repository.preResolveTopTracks(currentResults)
        }
    }

    private fun applySourceFilter() {
        if (_binding == null) return
        val filtered = if (selectedSource == null) {
            currentResults
        } else {
            currentResults.filter { it.source == selectedSource }
        }
        trackAdapter.submitList(filtered)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        searchJob?.cancel()
        apiSearchJob?.cancel()
        _binding = null
    }
}