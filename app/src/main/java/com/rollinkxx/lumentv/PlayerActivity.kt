package com.rollinkxx.lumentv

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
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
                    onClose = { finish() },
                )
            }
        }
    }

    override fun onDestroy() {
        deviceControls.restoreBrightness()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
        const val EXTRA_STREAM_URL = "extra_stream_url"
        const val EXTRA_TITLE = "extra_title"

        fun intent(context: Context, channel: Channel): Intent =
            Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_CHANNEL_ID, channel.id)
                .putExtra(EXTRA_TITLE, channel.name)
    }
}
