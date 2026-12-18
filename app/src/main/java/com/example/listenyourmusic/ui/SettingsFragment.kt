package com.example.listenyourmusic.ui

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.listenyourmusic.databinding.FragmentSettingsBinding

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireContext().getSharedPreferences("sonora_prefs", Context.MODE_PRIVATE)
        binding.switchAutoPlay.isChecked = prefs.getBoolean("autoplay_enabled", true)

        binding.switchAutoPlay.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("autoplay_enabled", isChecked).apply()
            Toast.makeText(
                requireContext(),
                if (isChecked) "Putar otomatis diaktifkan" else "Putar otomatis dimatikan",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.btnSettingsBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}