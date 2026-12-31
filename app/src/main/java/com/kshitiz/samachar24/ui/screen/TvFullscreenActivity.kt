package com.kshitiz.samachar24.ui.screen

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import com.kshitiz.samachar24.data.model.LiveMediaSource
import com.kshitiz.samachar24.data.model.MediaType
import com.kshitiz.samachar24.databinding.ActivityTvFullscreenBinding
import com.kshitiz.samachar24.service.PlaybackState
import com.kshitiz.samachar24.service.RadioPlayerManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
@OptIn(UnstableApi::class)
class TvFullscreenActivity : AppCompatActivity() {

    @Inject
    lateinit var playerManager: RadioPlayerManager

    private lateinit var binding: ActivityTvFullscreenBinding
    private var currentSource: LiveMediaSource? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTvFullscreenBinding.inflate(layoutInflater)
        setContentView(binding.root)

        hideSystemBars()

        val source = readSourceFromIntent() ?: run {
            finish()
            return
        }
        currentSource = source

        binding.txtTvTitle.text = source.title
        binding.txtTvSubtitle.text = source.subtitle

        binding.btnBack.setOnClickListener { finish() }
        binding.btnExitFullscreen.setOnClickListener { finish() }

        binding.btnTvRetry.setOnClickListener {
            binding.layoutTvError.isVisible = false
            binding.progressTvLoading.isVisible = true
            playerManager.play(source)
        }

        binding.playerView.player = playerManager.exoPlayer
        binding.playerView.setControllerVisibilityListener(
            androidx.media3.ui.PlayerView.ControllerVisibilityListener { visibility ->
                binding.topOverlay.isVisible = visibility == android.view.View.VISIBLE
            }
        )

        if (playerManager.currentSource.value?.id != source.id ||
            playerManager.playbackState.value is PlaybackState.Idle ||
            playerManager.playbackState.value is PlaybackState.Error
        ) {
            playerManager.play(source)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                playerManager.playbackState.collect { state ->
                    if (state is PlaybackState.Buffering && state.source.id == source.id) {
                        binding.progressTvLoading.isVisible = true
                        binding.layoutTvError.isVisible = false
                    } else if (state is PlaybackState.Error && state.source.id == source.id) {
                        binding.progressTvLoading.isVisible = false
                        binding.layoutTvError.isVisible = true
                        binding.topOverlay.isVisible = true
                        binding.txtTvError.text = "Unable to play ${source.title}.\n${state.message}"
                    } else if (state is PlaybackState.Playing && state.source.id == source.id) {
                        binding.progressTvLoading.isVisible = false
                        binding.layoutTvError.isVisible = false
                    } else if (state is PlaybackState.Paused && state.source.id == source.id) {
                        binding.progressTvLoading.isVisible = false
                    }
                }
            }
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onDestroy() {
        binding.playerView.player = null
        if (isFinishing && !isChangingConfigurations &&
            playerManager.currentSource.value?.id == currentSource?.id
        ) {
            playerManager.stop()
        }
        super.onDestroy()
    }

    private fun readSourceFromIntent(): LiveMediaSource? {
        val id = intent.getStringExtra(EXTRA_ID) ?: return null
        val streamUrl = intent.getStringExtra(EXTRA_STREAM_URL) ?: return null
        return LiveMediaSource(
            id = id,
            title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
            subtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty(),
            streamUrl = streamUrl,
            logoUrl = intent.getStringExtra(EXTRA_LOGO_URL).orEmpty(),
            type = MediaType.LIVE_TV,
            isHls = intent.getBooleanExtra(EXTRA_IS_HLS, true),
            category = intent.getStringExtra(EXTRA_CATEGORY).orEmpty()
        )
    }

    companion object {
        private const val EXTRA_ID = "extra_id"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_STREAM_URL = "extra_stream_url"
        private const val EXTRA_LOGO_URL = "extra_logo_url"
        private const val EXTRA_IS_HLS = "extra_is_hls"
        private const val EXTRA_CATEGORY = "extra_category"

        fun createIntent(context: Context, source: LiveMediaSource): Intent {
            return Intent(context, TvFullscreenActivity::class.java).apply {
                putExtra(EXTRA_ID, source.id)
                putExtra(EXTRA_TITLE, source.title)
                putExtra(EXTRA_SUBTITLE, source.subtitle)
                putExtra(EXTRA_STREAM_URL, source.streamUrl)
                putExtra(EXTRA_LOGO_URL, source.logoUrl)
                putExtra(EXTRA_IS_HLS, source.isHls)
                putExtra(EXTRA_CATEGORY, source.category)
            }
        }
    }
}
