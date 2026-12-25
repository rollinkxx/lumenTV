package com.rollinkxx.lumentv

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.rollinkxx.lumentv.core.DeviceMode
import com.rollinkxx.lumentv.core.ViewModelFactory
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.player.PlayerDeviceControls
import com.rollinkxx.lumentv.ui.player.PlayerScreen
import com.rollinkxx.lumentv.ui.player.PlayerViewModel
import com.rollinkxx.lumentv.ui.theme.LumenAppTheme

@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    val viewModel: PlayerViewModel by viewModels {
        val container = (application as LumenTvApp).container
        ViewModelFactory {
            PlayerViewModel(
                container = container,
                channelId = intent.getStringExtra(EXTRA_CHANNEL_ID),
                directUrl = intent.getStringExtra(EXTRA_STREAM_URL),
                directUrls = intent.getStringArrayListExtra(EXTRA_STREAM_URLS).orEmpty(),
                directTitle = intent.getStringExtra(EXTRA_TITLE),
                preferredStreamIndex = intent.getIntExtra(EXTRA_STREAM_INDEX, 0),
            )
        }
    }

    private val deviceControls by lazy { PlayerDeviceControls(this) }
    private val pictureInPicture = mutableStateOf(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var playerView: PlayerView
    private lateinit var overlayView: ComposeView
    private var immersive = true

    private val stopRunnable = Runnable {
        if (!isInPictureInPictureMode && !pictureInPicture.value) viewModel.onHostStop()
    }

    private val failedAutoEnterRunnable = Runnable {
        if (!isInPictureInPictureMode) {
            pictureInPicture.value = false
            showOverlay()
            viewModel.onHostStop()
        }
    }

    private val canMinimize: Boolean
        get() = packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    /** True while the overlay is hidden because the activity is in PiP. */
    val isOverlayHiddenForPictureInPicture: Boolean
        get() = pictureInPicture.value

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isTv = DeviceMode.isTelevision(this)
        requestedOrientation = if (isTv) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            // SENSOR follows the device even when the user locked rotation in
            // the system settings; USER would honour that lock.
            ActivityInfo.SCREEN_ORIENTATION_SENSOR
        }
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.BLACK))
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        // The video surface lives outside Compose so PiP can show it while the
        // control overlay is hidden with a plain View visibility change.
        playerView = PlayerView(this).apply {
            useController = false
            setShutterBackgroundColor(android.graphics.Color.BLACK)
        }
        overlayView = ComposeView(this).apply {
            setContent {
                LumenAppTheme(isTv = isTv) {
                    PlayerScreen(
                        viewModel = viewModel,
                        isTv = isTv,
                        isInPictureInPicture = pictureInPicture.value,
                        onMinimize = if (canMinimize) ::enterMinimized else null,
                        onReadyForPictureInPicture = ::refreshPictureInPictureParams,
                        onToggleFullscreen = ::toggleImmersive,
                        onClose = { finish() },
                    )
                }
            }
        }
        val root = FrameLayout(this)
        root.addView(
            playerView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        root.addView(
            overlayView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        setContentView(root)
        viewModel.bindPlayerView(playerView)
        refreshPictureInPictureParams()
    }

    override fun onStart() {
        super.onStart()
        mainHandler.removeCallbacks(stopRunnable)
        viewModel.onHostStart()
    }

    override fun onStop() {
        super.onStop()
        mainHandler.removeCallbacks(stopRunnable)
        // Entering PiP stops the activity; keep playback alive in that case.
        mainHandler.postDelayed(stopRunnable, STOP_GRACE_MS)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pictureInPicture.value = isInPictureInPictureMode
        if (isInPictureInPictureMode) hideOverlay() else showOverlay()
    }

    /** Shrinks the player into the system picture-in-picture window. */
    fun enterMinimized() {
        if (!canMinimize || !viewModel.hasActivePlayback()) return
        // Hide the overlay before the PiP snapshot; composition stops in PiP.
        pictureInPicture.value = true
        hideOverlay()
        mainHandler.postDelayed({ enterMinimizedNow() }, PIP_ENTER_DELAY_MS)
    }

    private fun enterMinimizedNow() {
        if (!canMinimize) {
            pictureInPicture.value = false
            showOverlay()
            return
        }
        val entered: Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterPictureInPictureMode(pictureInPictureParams())
        } else {
            @Suppress("DEPRECATION")
            enterPictureInPictureMode()
            true
        }
        if (!entered) {
            pictureInPicture.value = false
            showOverlay()
            if (!isInPictureInPictureMode) viewModel.onHostStop()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!canMinimize || !viewModel.hasActivePlayback()) return
        pictureInPicture.value = true
        hideOverlay()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            mainHandler.postDelayed({ enterMinimizedNow() }, PIP_ENTER_DELAY_MS)
        } else {
            mainHandler.removeCallbacks(failedAutoEnterRunnable)
            mainHandler.postDelayed(failedAutoEnterRunnable, AUTO_ENTER_CHECK_MS)
        }
    }

    private fun refreshPictureInPictureParams() {
        if (!canMinimize || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching { setPictureInPictureParams(pictureInPictureParams()) }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
    private fun pictureInPictureParams(): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(PIP_ASPECT_RATIO)
        viewModel.videoSourceRectHint()?.let { builder.setSourceRectHint(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(true)
        }
        return builder.build()
    }

    /** Switches between immersive full screen and visible system bars. */
    private fun toggleImmersive() {
        immersive = !immersive
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (immersive) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun hideOverlay() {
        overlayView.visibility = View.INVISIBLE
    }

    private fun showOverlay() {
        overlayView.visibility = View.VISIBLE
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        viewModel.onHostStop()
        deviceControls.restoreBrightness()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_STREAM_URLS = "stream_urls"
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
        const val EXTRA_STREAM_URL = "extra_stream_url"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_STREAM_INDEX = "extra_stream_index"
        private val PIP_ASPECT_RATIO = Rational(16, 9)
        private const val PIP_ENTER_DELAY_MS = 150L
        private const val AUTO_ENTER_CHECK_MS = 1_200L
        private const val STOP_GRACE_MS = 600L

        fun intent(context: Context, channel: Channel, streamIndex: Int = 0): Intent =
            Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_CHANNEL_ID, channel.id)
                .putExtra(EXTRA_TITLE, channel.name)
                .putExtra(EXTRA_STREAM_INDEX, streamIndex)
    }
}
