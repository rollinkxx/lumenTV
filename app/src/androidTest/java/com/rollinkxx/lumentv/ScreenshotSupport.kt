package com.rollinkxx.lumentv

import androidx.test.platform.app.InstrumentationRegistry

/**
 * Saves screenshots through MediaStore so they survive the app uninstall that
 * connectedAndroidTest performs before the CI artifact upload.
 */
object ScreenshotSupport {
    fun capture(name: String) {
        runCatching {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val bitmap = instrumentation.uiAutomation.takeScreenshot()
            EvidenceStore.writePng(name, bitmap)
        }
    }
}
