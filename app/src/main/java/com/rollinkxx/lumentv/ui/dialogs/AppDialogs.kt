package com.rollinkxx.lumentv.ui.dialogs

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.data.model.CategoryInfo
import com.rollinkxx.lumentv.ui.components.LumenChip
import com.rollinkxx.lumentv.ui.theme.LumenColors
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

sealed interface AppDialog {
    data object Categories : AppDialog
    data object About : AppDialog
    data object Settings : AppDialog
    data object Exit : AppDialog
}

data class ReleaseInfo(val version: String, val url: String)

/** Reads the latest published release from the public GitHub API. */
object UpdateChecker {
    private const val ENDPOINT = "https://api.github.com/repos/rollinkxx/lumenTV/releases/latest"
    private const val TIMEOUT_MS = 5_000
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun latest(): ReleaseInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "LumenTV-Android")
            }
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val root = json.parseToJsonElement(body).jsonObject
                val tag = root["tag_name"]?.jsonPrimitive?.content ?: return@runCatching null
                val url = root["html_url"]?.jsonPrimitive?.content ?: return@runCatching null
                ReleaseInfo(version = tag.removePrefix("v"), url = url)
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    /** True when [candidate] is a newer semantic version than [current]. */
    fun isNewer(candidate: String, current: String): Boolean {
        val left = candidate.split('.').mapNotNull { it.toIntOrNull() }
        val right = current.split('.').mapNotNull { it.toIntOrNull() }
        for (index in 0 until maxOf(left.size, right.size)) {
            val a = left.getOrElse(index) { 0 }
            val b = right.getOrElse(index) { 0 }
            if (a != b) return a > b
        }
        return false
    }
}

@Composable
private fun LumenDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String = stringResource(R.string.dialog_close),
    onConfirm: (() -> Unit)? = null,
    dismissLabel: String? = null,
    onDismissAction: (() -> Unit)? = null,
    text: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LumenColors.Panel,
        titleContentColor = LumenColors.TextPrimary,
        textContentColor = LumenColors.TextSecondary,
        title = { Text(text = title) },
        text = text,
        confirmButton = {
            TextButton(onClick = { onConfirm?.invoke() ?: onDismiss() }) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = if (dismissLabel != null) {
            {
                TextButton(onClick = { onDismissAction?.invoke() ?: onDismiss() }) {
                    Text(text = dismissLabel)
                }
            }
        } else {
            null
        },
    )
}

@Composable
fun AppDialogHost(
    dialog: AppDialog?,
    categories: List<CategoryInfo>,
    channelCount: Int,
    verifiedCount: Int,
    geoCount: Int,
    versionName: String,
    versionCode: Long,
    onDismiss: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onConfirmExit: () -> Unit,
    onClearHistory: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var checkFinished by remember { mutableStateOf(false) }
    var updateVisible by remember { mutableStateOf(false) }

    val update = release
    if (updateVisible && update != null) {
        LumenDialog(
            title = stringResource(R.string.dialog_update_title),
            onDismiss = { updateVisible = false },
            confirmLabel = stringResource(R.string.dialog_update_open),
            onConfirm = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.url)))
                }
                updateVisible = false
            },
            dismissLabel = stringResource(R.string.dialog_close),
            onDismissAction = { updateVisible = false },
        ) {
            Text(
                text = stringResource(R.string.dialog_update_body, update.version, versionName),
            )
        }
        return
    }

    when (dialog) {
        null -> Unit

        AppDialog.Categories -> LumenDialog(
            title = stringResource(R.string.dialog_categories_title),
            onDismiss = onDismiss,
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(categories, key = { it.id }) { category ->
                    LumenChip(
                        text = "${category.name}  ${category.count}",
                        selected = false,
                        isTv = false,
                        onClick = {
                            onOpenCategory(category.id)
                            onDismiss()
                        },
                        accent = LumenColors.Accent,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        }

        AppDialog.About -> LumenDialog(
            title = stringResource(R.string.dialog_about_title),
            onDismiss = onDismiss,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = stringResource(R.string.dialog_about_body))
                Text(
                    text = stringResource(
                        R.string.dialog_about_stats,
                        channelCount,
                        verifiedCount,
                        geoCount,
                    ),
                    color = LumenColors.Accent,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.dialog_version, versionName, versionCode),
                    fontSize = 12.sp,
                )
            }
        }

        AppDialog.Settings -> LumenDialog(
            title = stringResource(R.string.dialog_settings_title),
            onDismiss = onDismiss,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = stringResource(R.string.dialog_settings_catalog))
                Text(
                    text = stringResource(R.string.dialog_version, versionName, versionCode),
                    color = LumenColors.TextLight,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        enabled = !checking,
                        onClick = {
                            checking = true
                            checkFinished = false
                            scope.launch {
                                val found = UpdateChecker.latest()
                                release = found
                                checking = false
                                checkFinished = true
                                if (found != null &&
                                    UpdateChecker.isNewer(found.version, versionName)
                                ) {
                                    updateVisible = true
                                }
                            }
                        },
                    ) {
                        Text(text = stringResource(R.string.dialog_update_check))
                    }
                    when {
                        checking -> CircularProgressIndicator(
                            color = LumenColors.Accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )

                        checkFinished && release == null -> Text(
                            text = stringResource(R.string.update_check_failed),
                            color = LumenColors.SoftRed,
                            fontSize = 11.sp,
                        )

                        checkFinished -> Text(
                            text = stringResource(R.string.dialog_up_to_date),
                            color = LumenColors.Green,
                            fontSize = 11.sp,
                        )
                    }
                }
                Spacer(Modifier.size(2.dp))
                TextButton(
                    onClick = {
                        onClearHistory()
                        onDismiss()
                    },
                ) {
                    Text(text = stringResource(R.string.clear_history))
                }
            }
        }

        AppDialog.Exit -> LumenDialog(
            title = stringResource(R.string.dialog_exit_title),
            onDismiss = onDismiss,
            confirmLabel = stringResource(R.string.dialog_exit_confirm),
            onConfirm = {
                onDismiss()
                onConfirmExit()
            },
            dismissLabel = stringResource(R.string.dialog_cancel),
        ) {
            Text(text = stringResource(R.string.dialog_exit_body))
        }
    }
}
