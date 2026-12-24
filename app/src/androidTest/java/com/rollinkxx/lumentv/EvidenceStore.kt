package com.rollinkxx.lumentv

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/**
 * Stores screenshots and reports in the public Download/lumentv folder so the
 * CI runner can pull them after connectedAndroidTest uninstalls the app.
 * MediaStore inserts into Downloads need no storage permission on API 29+.
 */
object EvidenceStore {
    private const val FOLDER = "lumentv"

    fun writePng(name: String, bitmap: Bitmap): Boolean = runCatching {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.png")
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER")
            }
            val uri = context.contentResolver
                .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
            context.contentResolver.openOutputStream(uri)?.use { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, output)
            }
            true
        } else {
            writeLegacy("$name.png") { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, output)
            }
        }
    }.getOrDefault(false)

    fun writeText(name: String, text: String): Boolean = runCatching {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER")
            }
            val uri = context.contentResolver
                .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(text.toByteArray())
            }
            true
        } else {
            writeLegacy(name) { output -> output.write(text.toByteArray()) }
        }
    }.getOrDefault(false)

    private fun writeLegacy(name: String, write: (java.io.OutputStream) -> Unit): Boolean {
        val directory = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            FOLDER,
        )
        if (!directory.mkdirs() && !directory.isDirectory) return false
        File(directory, name).outputStream().use(write)
        return true
    }
}
