package com.example.listenyourmusic.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import coil.load
import com.example.listenyourmusic.MainActivity
import com.example.listenyourmusic.databinding.FragmentQueueSheetBinding
import com.example.listenyourmusic.domain.UnifiedTrack
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class QueueBottomSheetFragment : BottomSheetDialogFragment() {

    private var activeTrack: UnifiedTrack? = null
    private var playlist: List<UnifiedTrack> = emptyList()

    companion object {
        fun newInstance(activeTrack: UnifiedTrack?, playlist: List<UnifiedTrack>): QueueBottomSheetFragment {
            val fragment = QueueBottomSheetFragment()
            fragment.activeTrack = activeTrack
            fragment.playlist = playlist
            return fragment
        }
    }

    private var _binding: FragmentQueueSheetBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentQueueSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvQueueSubtitle.text = "${playlist.size} lagu dalam antrean"

        val current = activeTrack
        if (current != null) {
            binding.tvQueueActiveTitle.text = current.title
            binding.tvQueueActiveArtist.text = "${current.artist} • ${current.source.name}"
            binding.ivQueueActiveArt.load(current.artworkUrl)
        }

        val adapter = TrackAdapter { selectedTrack ->
            (activity as? MainActivity)?.playResolvedTrack(selectedTrack, playlist)
            dismiss()
        }
        binding.rvQueueTracks.adapter = adapter
        adapter.submitList(playlist)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}