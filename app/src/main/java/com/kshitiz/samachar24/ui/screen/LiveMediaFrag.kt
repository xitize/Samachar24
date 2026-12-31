package com.kshitiz.samachar24.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.model.LiveMediaSource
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

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun setupRecyclerViews() {
        radioAdapter = RadioAdapter(
            onPlayClicked = { source ->
                checkNotificationPermission()
                viewModel.toggleOrPlay(source)
            },
            onFavoriteClicked = { source -> viewModel.toggleFavorite(source.id) },
            onLongClick = { source -> confirmRemoveStream(source) }
        )
        binding.rvRadioStations.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRadioStations.adapter = radioAdapter

        tvAdapter = TvAdapter(
            onWatchClicked = { source ->
                checkNotificationPermission()
                val dialog = TvPlayerDialogFragment.newInstance(source)
                dialog.show(childFragmentManager, TvPlayerDialogFragment.TAG)
            },
            onFavoriteClicked = { source -> viewModel.toggleFavorite(source.id) },
            onLongClick = { source -> confirmRemoveStream(source) }
        )
        binding.rvTvChannels.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTvChannels.adapter = tvAdapter

        binding.btnSleepTimer.setOnClickListener {
            showSleepTimerDialog()
        }

        binding.btnAddStream.setOnClickListener {
            showAddCustomStreamDialog()
        }

        viewModel.checkHealthForAllStreams()
    }

    private fun showAddCustomStreamDialog() {
        val dialogBinding = com.kshitiz.samachar24.databinding.DialogAddStreamBinding.inflate(layoutInflater)
        dialogBinding.streamTypeToggleGroup.check(R.id.btn_type_radio)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add custom live stream")
            .setView(dialogBinding.root)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add") { _, _ ->
                val name = dialogBinding.inputStreamName.text?.toString()?.trim().orEmpty()
                val subtitle = dialogBinding.inputStreamSubtitle.text?.toString()?.trim()?.ifEmpty { "Custom Stream" } ?: "Custom Stream"
                val rawUrl = dialogBinding.inputStreamUrl.text?.toString()?.trim().orEmpty()
                val isTv = dialogBinding.streamTypeToggleGroup.checkedButtonId == R.id.btn_type_tv
                if (name.isBlank() || !(rawUrl.startsWith("http://") || rawUrl.startsWith("https://"))) {
                    Snackbar.make(binding.root, "Enter a valid stream name and URL.", Snackbar.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val host = runCatching { java.net.URI(rawUrl).host }.getOrNull().orEmpty()
                val logo = if (host.isNotBlank()) "https://www.google.com/s2/favicons?domain=$host&sz=128" else ""
                val type = if (isTv) MediaType.LIVE_TV else MediaType.FM_RADIO
                val isHls = rawUrl.endsWith(".m3u8", ignoreCase = true) || isTv
                val newSource = LiveMediaSource(
                    id = "custom_live_${System.currentTimeMillis()}",
                    title = name,
                    subtitle = subtitle,
                    streamUrl = rawUrl,
                    logoUrl = logo,
                    type = type,
                    isHls = isHls
                )
                viewModel.addCustomStream(newSource)
                Snackbar.make(binding.root, "Added $name", Snackbar.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun confirmRemoveStream(source: LiveMediaSource) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Remove ${source.title}?")
            .setMessage("Are you sure you want to remove ${source.title} from your streams?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Remove") { _, _ ->
                viewModel.removeStream(source.id)
                Snackbar.make(binding.root, "Removed ${source.title}", Snackbar.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun showSleepTimerDialog() {
        val hasActiveTimer = viewModel.sleepTimerRemainingSec.value != null
        val options = buildList {
            add("15 minutes")
            add("30 minutes")
            add("45 minutes")
            add("60 minutes")
            if (hasActiveTimer) add("Turn off timer")
        }.toTypedArray()

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Sleep timer")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> viewModel.startSleepTimer(15)
                    1 -> viewModel.startSleepTimer(30)
                    2 -> viewModel.startSleepTimer(45)
                    3 -> viewModel.startSleepTimer(60)
                    4 -> viewModel.cancelSleepTimer()
                }
            }
            .show()
    }

    private fun formatRemaining(seconds: Int): String {
        val mins = seconds / 60
        val secs = seconds % 60
        return String.format(java.util.Locale.US, "%d:%02d", mins, secs)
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
                    viewModel.favoriteIds.collect { favorites ->
                        radioAdapter.setFavoriteIds(favorites)
                        tvAdapter.setFavoriteIds(favorites)
                    }
                }
                launch {
                    viewModel.streamHealthMap.collect { health ->
                        radioAdapter.setHealthMap(health)
                        tvAdapter.setHealthMap(health)
                    }
                }
                launch {
                    viewModel.sleepTimerRemainingSec.collect { remaining ->
                        val isActive = remaining != null
                        binding.btnSleepTimer.text =
                            if (remaining != null) formatRemaining(remaining) else "Sleep"
                        val bgColor = if (isActive) {
                            com.google.android.material.color.MaterialColors.getColor(
                                binding.btnSleepTimer,
                                com.google.android.material.R.attr.colorPrimaryContainer
                            )
                        } else {
                            android.graphics.Color.TRANSPARENT
                        }
                        val fgColor = if (isActive) {
                            com.google.android.material.color.MaterialColors.getColor(
                                binding.btnSleepTimer,
                                com.google.android.material.R.attr.colorOnPrimaryContainer
                            )
                        } else {
                            com.google.android.material.color.MaterialColors.getColor(
                                binding.btnSleepTimer,
                                androidx.appcompat.R.attr.colorPrimary
                            )
                        }
                        binding.btnSleepTimer.backgroundTintList =
                            android.content.res.ColorStateList.valueOf(bgColor)
                        binding.btnSleepTimer.setTextColor(fgColor)
                        binding.btnSleepTimer.iconTint =
                            android.content.res.ColorStateList.valueOf(fgColor)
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
