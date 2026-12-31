package com.kshitiz.samachar24.ui.screen

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.databinding.FragmentLiveMediaBinding
import com.kshitiz.samachar24.service.PlaybackState
import com.kshitiz.samachar24.ui.adapter.RadioAdapter
import com.kshitiz.samachar24.ui.adapter.TvAdapter
import com.kshitiz.samachar24.ui.viewmodel.LiveMediaVM
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class LiveMediaFrag : Fragment() {

    private var _binding: FragmentLiveMediaBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LiveMediaVM by activityViewModels()

    private lateinit var radioAdapter: RadioAdapter
    private lateinit var tvAdapter: TvAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLiveMediaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerViews()
        setupChips()
        observeViewModel()
    }

    private fun setupRecyclerViews() {
        radioAdapter = RadioAdapter { source ->
            viewModel.toggleOrPlay(source)
        }
        binding.rvRadioStations.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRadioStations.adapter = radioAdapter

        tvAdapter = TvAdapter { source ->
            val dialog = TvPlayerDialogFragment.newInstance(source)
            dialog.show(childFragmentManager, TvPlayerDialogFragment.TAG)
        }
        binding.rvTvChannels.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTvChannels.adapter = tvAdapter
    }

    private fun setupChips() {
        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            val filter = when (checkedIds.firstOrNull()) {
                R.id.chip_radio -> "RADIO"
                R.id.chip_tv -> "TV"
                else -> "ALL"
            }
            viewModel.setFilter(filter)
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.radioStations.collect { stations ->
                        radioAdapter.submitList(stations)
                    }
                }
                launch {
                    viewModel.tvChannels.collect { tvChannels ->
                        tvAdapter.submitList(tvChannels)
                    }
                }
                launch {
                    viewModel.selectedFilter.collect { filter ->
                        when (filter) {
                            "RADIO" -> {
                                binding.sectionRadioHeader.visibility = View.VISIBLE
                                binding.rvRadioStations.visibility = View.VISIBLE
                                binding.sectionTvHeader.visibility = View.GONE
                                binding.rvTvChannels.visibility = View.GONE
                            }
                            "TV" -> {
                                binding.sectionRadioHeader.visibility = View.GONE
                                binding.rvRadioStations.visibility = View.GONE
                                binding.sectionTvHeader.visibility = View.VISIBLE
                                binding.rvTvChannels.visibility = View.VISIBLE
                            }
                            else -> {
                                binding.sectionRadioHeader.visibility = View.VISIBLE
                                binding.rvRadioStations.visibility = View.VISIBLE
                                binding.sectionTvHeader.visibility = View.VISIBLE
                                binding.rvTvChannels.visibility = View.VISIBLE
                            }
                        }
                    }
                }
                launch {
                    viewModel.playbackState.collect { state ->
                        when (state) {
                            is PlaybackState.Playing -> {
                                radioAdapter.setPlaybackStatus(state.source.id, true)
                            }
                            is PlaybackState.Buffering -> {
                                radioAdapter.setPlaybackStatus(state.source.id, true)
                            }
                            is PlaybackState.Paused -> {
                                radioAdapter.setPlaybackStatus(state.source.id, false)
                            }
                            is PlaybackState.Error -> {
                                radioAdapter.setPlaybackStatus(null, false)
                                if (state.source.type == MediaType.FM_RADIO) {
                                    Snackbar.make(
                                        binding.root,
                                        "Couldn't play ${state.source.title}",
                                        Snackbar.LENGTH_LONG
                                    ).setAction("Retry") {
                                        viewModel.playMedia(state.source)
                                    }.show()
                                }
                            }
                            else -> {
                                radioAdapter.setPlaybackStatus(null, false)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
