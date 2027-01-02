package com.kshitiz.samachar24.ui.screen

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.databinding.DialogTvPlayerBinding
import com.kshitiz.samachar24.service.PlaybackState
import com.kshitiz.samachar24.service.RadioPlayerManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class TvPlayerDialogFragment : BottomSheetDialogFragment() {

    @Inject
    lateinit var playerManager: RadioPlayerManager

    private var _binding: DialogTvPlayerBinding? = null
    private val binding get() = _binding!!

    private var currentSource: LiveMediaSource? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogTvPlayerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // After a rotation in full screen, the channel may not be the one this was opened with
        val playing = playerManager.currentSource.value?.takeIf {
            savedInstanceState != null && it.type == MediaType.LIVE_TV
        }
        val source = playing ?: readSourceFromArgs() ?: run {
            dismiss()
            return
        }
        bindSource(source)

        // Stays open behind full screen, so that leaving it continues here
        binding.btnFullscreen.setOnClickListener {
            val active = currentSource ?: return@setOnClickListener
            startActivity(TvFullscreenActivity.createIntent(requireContext(), active))
        }

        binding.btnCloseDialog.setOnClickListener {
            playerManager.stop()
            dismiss()
        }

        binding.btnTvRetry.setOnClickListener {
            val active = currentSource ?: return@setOnClickListener
            binding.layoutTvError.isVisible = false
            binding.progressTvLoading.isVisible = true
            playerManager.play(active)
        }

        if (playerManager.currentSource.value?.id != source.id ||
            playerManager.playbackState.value is PlaybackState.Idle ||
            playerManager.playbackState.value is PlaybackState.Error
        ) {
            playerManager.play(source)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    // Full screen can switch channels
                    playerManager.currentSource.collect { playing ->
                        if (playing?.type == MediaType.LIVE_TV && playing.id != currentSource?.id) {
                            bindSource(playing)
                        }
                    }
                }
                playerManager.playbackState.collect { state ->
                    val active = currentSource ?: return@collect
                    if (state is PlaybackState.Buffering && state.source.id == active.id) {
                        binding.progressTvLoading.isVisible = true
                        binding.layoutTvError.isVisible = false
                    } else if (state is PlaybackState.Error && state.source.id == active.id) {
                        binding.progressTvLoading.isVisible = false
                        binding.layoutTvError.isVisible = true
                        binding.txtTvError.text = getString(R.string.stream_play_error, active.title, state.message)
                    } else if (state is PlaybackState.Playing && state.source.id == active.id) {
                        binding.progressTvLoading.isVisible = false
                        binding.layoutTvError.isVisible = false
                    } else if (state is PlaybackState.Paused && state.source.id == active.id) {
                        binding.progressTvLoading.isVisible = false
                    }
                }
            }
        }
    }

    private fun bindSource(source: LiveMediaSource) {
        currentSource = source
        binding.txtTvTitle.text = source.title
        binding.txtTvSubtitle.text = source.subtitle
        Glide.with(binding.imgTvLogo)
            .load(source.logoUrl)
            .placeholder(R.drawable.ic_tv)
            .error(R.drawable.ic_tv)
            .into(binding.imgTvLogo)
    }

    // Full screen shows the same player, and only one view at a time can have its picture
    override fun onStart() {
        super.onStart()
        _binding?.playerView?.player = playerManager.exoPlayer
    }

    override fun onStop() {
        _binding?.playerView?.player = null
        super.onStop()
    }

    override fun onDismiss(dialog: DialogInterface) {
        val isConfigChange = activity?.isChangingConfigurations == true
        if (!isConfigChange &&
            playerManager.currentSource.value?.id == currentSource?.id
        ) {
            playerManager.stop()
        }
        super.onDismiss(dialog)
    }

    override fun onDestroyView() {
        binding.playerView.player = null
        super.onDestroyView()
        _binding = null
    }

    private fun readSourceFromArgs(): LiveMediaSource? {
        val args = arguments ?: return null
        val id = args.getString(ARG_ID) ?: return null
        val streamUrl = args.getString(ARG_STREAM_URL) ?: return null
        return LiveMediaSource(
            id = id,
            title = args.getString(ARG_TITLE).orEmpty(),
            subtitle = args.getString(ARG_SUBTITLE).orEmpty(),
            streamUrl = streamUrl,
            logoUrl = args.getString(ARG_LOGO_URL).orEmpty(),
            type = MediaType.LIVE_TV,
            isHls = args.getBoolean(ARG_IS_HLS, true),
            category = args.getString(ARG_CATEGORY).orEmpty()
        )
    }

    companion object {
        const val TAG = "TvPlayerDialogFragment"
        private const val ARG_ID = "arg_id"
        private const val ARG_TITLE = "arg_title"
        private const val ARG_SUBTITLE = "arg_subtitle"
        private const val ARG_STREAM_URL = "arg_stream_url"
        private const val ARG_LOGO_URL = "arg_logo_url"
        private const val ARG_IS_HLS = "arg_is_hls"
        private const val ARG_CATEGORY = "arg_category"

        fun newInstance(source: LiveMediaSource): TvPlayerDialogFragment {
            return TvPlayerDialogFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_ID, source.id)
                    putString(ARG_TITLE, source.title)
                    putString(ARG_SUBTITLE, source.subtitle)
                    putString(ARG_STREAM_URL, source.streamUrl)
                    putString(ARG_LOGO_URL, source.logoUrl)
                    putBoolean(ARG_IS_HLS, source.isHls)
                    putString(ARG_CATEGORY, source.category)
                }
            }
        }
    }
}
