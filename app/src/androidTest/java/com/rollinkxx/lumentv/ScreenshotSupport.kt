package com.rollinkxx.lumentv

import androidx.test.platform.app.InstrumentationRegistry

/**
 * Saves screenshots with the shell screencap command so they survive the app
 * uninstall that connectedAndroidTest performs before the CI artifact upload.
 */
object ScreenshotSupport {
    private const val DIRECTORY = "/sdcard/Download/lumentv/screenshots"

    fun capture(name: String) {
        runCatching {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            instrumentation.uiAutomation.executeShellCommand(
                "sh -c 'mkdir -p $DIRECTORY && screencap -p $DIRECTORY/$name.png'",
            ).close()
        }
    }
}
