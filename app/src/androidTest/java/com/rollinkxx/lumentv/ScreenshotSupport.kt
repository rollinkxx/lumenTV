package com.rollinkxx.lumentv

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import java.io.FileInputStream

/**
 * Saves screenshots through MediaStore so they survive the app uninstall that
 * connectedAndroidTest performs before the CI artifact upload.
 *
 * A frame is only accepted when no system crash/ANR dialog is on screen and,
 * for app screens, our package owns the window focus. A leftover "isn't
 * responding" dialog over the launcher otherwise makes every later screenshot
 * useless.
 */
object ScreenshotSupport {
    private const val TAG = "LumenEvidence"
    private const val APP_PACKAGE = "com.rollinkxx.lumentv"
    private const val MAX_ATTEMPTS = 3
    private const val RETRY_DELAY_MS = 2_000L
    private const val DISMISS_SETTLE_MS = 500L

    private val DIALOG_MARKERS = listOf(
        "Application Not Responding",
        "isn't responding",
        "Application Error",
        "has stopped",
    )

    fun capture(name: String, requireAppFocus: Boolean = true) {
        var lastState = ScreenState("", dialogVisible = false)
        for (attempt in 1..MAX_ATTEMPTS) {
            if (attempt > 1) Thread.sleep(RETRY_DELAY_MS)
            var state = readScreenState()
            if (state.dialogVisible) {
                dismissSystemDialog(attempt)
                Thread.sleep(DISMISS_SETTLE_MS)
                state = readScreenState()
            }
            lastState = state
            val acceptable = !state.dialogVisible && (!requireAppFocus || state.appFocused)
            if (acceptable) {
                val saved = save(name)
                Log.i(
                    TAG,
                    "capture=$name attempt=$attempt dialog=false saved=$saved focus=${state.focus}",
                )
                return
            }
            Log.w(
                TAG,
                "capture=$name attempt=$attempt dialog=${state.dialogVisible} " +
                    "appFocused=${state.appFocused} focus=${state.focus}",
            )
        }
        save("$name-dirty")
        throw AssertionError(
            "screenshot $name tidak bersih setelah $MAX_ATTEMPTS percobaan " +
                "(dialog=${lastState.dialogVisible}, focus=${lastState.focus})",
        )
    }

    private fun save(name: String): Boolean = runCatching {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        EvidenceStore.writePng(name, instrumentation.uiAutomation.takeScreenshot())
    }.getOrDefault(false)

    private fun dismissSystemDialog(attempt: Int) {
        shell("input keyevent 4")
        if (attempt >= 2) {
            shell("am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS")
        }
        if (attempt >= MAX_ATTEMPTS) {
            // ANR dialogs expose a "Wait" button; OK dismisses it when BACK does not.
            shell("input keyevent 66")
        }
    }

    private fun readScreenState(): ScreenState {
        val dump = shell("dumpsys window")
        val focus = dump.lineSequence()
            .firstOrNull { it.contains("mCurrentFocus") }
            ?.trim()
            .orEmpty()
        val dialogVisible = dump.lineSequence().any { line ->
            line.contains("Window{") &&
                DIALOG_MARKERS.any { marker -> line.contains(marker, ignoreCase = true) }
        }
        return ScreenState(focus = focus, dialogVisible = dialogVisible)
    }

    private fun shell(command: String): String = runCatching {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.executeShellCommand(command).use { descriptor ->
            FileInputStream(descriptor.fileDescriptor).use { stream ->
                stream.readBytes().decodeToString()
            }
        }
    }.getOrDefault("")

    private data class ScreenState(
        val focus: String,
        val dialogVisible: Boolean,
    ) {
        val appFocused: Boolean get() = focus.contains(APP_PACKAGE)
    }
}
