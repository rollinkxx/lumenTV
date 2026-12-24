package com.rollinkxx.lumentv

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.rollinkxx.lumentv.core.DeviceMode
import com.rollinkxx.lumentv.core.ViewModelFactory
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.player.PlayerDeviceControls
import com.rollinkxx.lumentv.ui.player.PlayerScreen
import com.rollinkxx.lumentv.ui.player.PlayerViewModel
import com.rollinkxx.lumentv.ui.theme.LumenAppTheme

class PlayerActivity : ComponentActivity() {

    val viewModel: PlayerViewModel by viewModels {
        val container = (application as LumenTvApp).container
        ViewModelFactory {
            PlayerViewModel(
                container = container,
                channelId = intent.getStringExtra(EXTRA_CHANNEL_ID),
                directUrl = intent.getStringExtra(EXTRA_STREAM_URL),
                directTitle = intent.getStringExtra(EXTRA_TITLE),
            )
        }
    }

    private val deviceControls by lazy { PlayerDeviceControls(this) }
    private val pictureInPicture = mutableStateOf(false)

    private val canMinimize: Boolean
        get() = !DeviceMode.isTelevision(this) &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    /** True while the overlay is hidden because the activity is in PiP. */
    val isOverlayHiddenForPictureInPicture: Boolean
        get() = pictureInPicture.value

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isTv = DeviceMode.isTelevision(this)
        if (isTv) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            LumenAppTheme(isTv = isTv) {
                PlayerScreen(
                    viewModel = viewModel,
                    isTv = isTv,
                    isInPictureInPicture = pictureInPicture.value,
                    onMinimize = if (canMinimize) ::enterMinimized else null,
                    onReadyForPictureInPicture = ::refreshPictureInPictureParams,
                    isInPictureInPictureNow = { pictureInPicture.value || isInPictureInPictureMode },
                    onClose = { finish() },
                )
            }
        }
        refreshPictureInPictureParams()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pictureInPicture.value = isInPictureInPictureMode
    }

    /** Shrinks the player into the system picture-in-picture window. */
    fun enterMinimized() {
        if (!canMinimize || !viewModel.hasActivePlayback()) return
        // Hide the overlay for one frame before the PiP snapshot is taken, otherwise
        // the PiP window keeps showing stale controls (recomposition stops in PiP).
        pictureInPicture.value = true
        window.decorView.postDelayed({ enterMinimizedNow() }, PIP_ENTER_DELAY_MS)
    }

    private fun enterMinimizedNow() {
        if (!canMinimize) {
            pictureInPicture.value = false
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
            if (!isInPictureInPictureMode) viewModel.onHostStop()
        }
    }

    private fun refreshPictureInPictureParams() {
        if (!canMinimize || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching { setPictureInPictureParams(pictureInPictureParams()) }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun pictureInPictureParams(): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(PIP_ASPECT_RATIO)
        viewModel.videoSourceRectHint()?.let { builder.setSourceRectHint(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(true)
        }
        return builder.build()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!canMinimize || !viewModel.hasActivePlayback()) return
        // Hide the overlay before Home pauses the activity so it is already gone
        // from the PiP snapshot.
        pictureInPicture.value = true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            window.decorView.postDelayed({ enterMinimizedNow() }, PIP_ENTER_DELAY_MS)
        } else {
            // Auto-enter handles Home from API 31. If the system did not enter PiP,
            // restore the overlay and stop playback like a normal background app.
            window.decorView.postDelayed({
                if (!isInPictureInPictureMode) {
                    pictureInPicture.value = false
                    viewModel.onHostStop()
                }
            }, PIP_AUTO_ENTER_CHECK_MS)
        }
    }

    override fun onDestroy() {
        viewModel.onHostStop()
        deviceControls.restoreBrightness()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
        const val EXTRA_STREAM_URL = "extra_stream_url"
        const val EXTRA_TITLE = "extra_title"
        private val PIP_ASPECT_RATIO = Rational(16, 9)
        private const val PIP_ENTER_DELAY_MS = 100L
        private const val PIP_AUTO_ENTER_CHECK_MS = 1_200L

        fun intent(context: Context, channel: Channel): Intent =
            Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_CHANNEL_ID, channel.id)
                .putExtra(EXTRA_TITLE, channel.name)
    }
}
