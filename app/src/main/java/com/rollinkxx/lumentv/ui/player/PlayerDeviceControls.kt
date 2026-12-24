package com.rollinkxx.lumentv.ui.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.view.WindowManager

/**
 * Bridges the player overlay to device state: window brightness and the music
 * volume stream. Brightness is restored when the host activity goes away.
 */
class PlayerDeviceControls(private val activity: Activity) {

    private val audioManager: AudioManager? =
        activity.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    val initialBrightness: Float
        get() {
            val current = activity.window.attributes.screenBrightness
            return if (current in 0.01f..1f) current else DEFAULT_BRIGHTNESS
        }

    val maxVolume: Int
        get() = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0).coerceAtLeast(1)

    fun volume(): Int = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0

    fun setVolume(index: Int) {
        val manager = audioManager ?: return
        val bounded = index.coerceIn(0, maxVolume)
        runCatching {
            manager.setStreamVolume(AudioManager.STREAM_MUSIC, bounded, 0)
        }
    }

    fun setBrightness(value: Float) {
        val attributes = activity.window.attributes
        attributes.screenBrightness = value.coerceIn(MIN_BRIGHTNESS, 1f)
        activity.window.attributes = attributes
    }

    fun restoreBrightness() {
        val attributes = activity.window.attributes
        attributes.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        activity.window.attributes = attributes
    }

    private companion object {
        const val DEFAULT_BRIGHTNESS = 0.5f
        const val MIN_BRIGHTNESS = 0.02f
    }
}
