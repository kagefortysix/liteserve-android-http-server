package com.liteserve.http.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.liteserve.http.AppMetadata
import com.liteserve.http.i18n.LocalStrings
import com.liteserve.http.util.FormatUtils
import com.liteserve.http.util.UpdateInfo
import java.io.File

sealed interface UpdateDialogState {
    data object Hidden : UpdateDialogState
    data object Checking : UpdateDialogState
    data class UpToDate(val currentVersion: String) : UpdateDialogState
    data class Available(val info: UpdateInfo) : UpdateDialogState
    data class Downloading(
        val info: UpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateDialogState
    data class ReadyToInstall(
        val info: UpdateInfo,
        val apkFile: File,
        val needsPermission: Boolean
    ) : UpdateDialogState
    data class Error(val message: String) : UpdateDialogState
}

@Composable
fun InAppUpdateDialog(
    state: UpdateDialogState,
    onDismiss: () -> Unit,
    onStartDownload: (UpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallNow: (UpdateInfo, File) -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onRetryCheck: () -> Unit
) {
    val s = LocalStrings.current

    when (state) {
        UpdateDialogState.Hidden -> Unit

        UpdateDialogState.Checking -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(s.aboutCheckUpdates) },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    Text(s.updateChecking, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(s.cancel) }
            }
        )

        is UpdateDialogState.UpToDate -> AlertDialog(
            onDismissRequest = onDismiss,
            icon = {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
            },
            title = { Text(s.updateUpToDateTitle) },
            text = {
                Column {
                    Text(s.updateUpToDateBody, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${AppMetadata.APP_NAME} v${state.currentVersion}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(s.close) }
            }
        )

        is UpdateDialogState.Available -> AlertDialog(
            onDismissRequest = onDismiss,
            icon = {
                Icon(
                    Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("${s.updateAvailableTitle} (${state.info.tagName})") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "v${AppMetadata.VERSION_NAME} → ${state.info.tagName}" +
                            if (state.info.sizeBytes > 0L) " • ${FormatUtils.formatBytes(state.info.sizeBytes)}" else "",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (state.info.releaseNotes.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = state.info.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onStartDownload(state.info) }) {
                    Text(s.updateDownloadInstall)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(s.updateLater) }
            }
        )

        is UpdateDialogState.Downloading -> {
            val hasTotal = state.totalBytes > 0L
            val fraction = if (hasTotal) {
                (state.downloadedBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
            } else 0f
            val pct = (fraction * 100).toInt()

            AlertDialog(
                onDismissRequest = { /* Keep modal open while downloading; use Cancel button */ },
                title = { Text("${s.updateDownloading} (${state.info.tagName})") },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (hasTotal) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (hasTotal) {
                                    "${FormatUtils.formatBytes(state.downloadedBytes)} / ${FormatUtils.formatBytes(state.totalBytes)}"
                                } else {
                                    FormatUtils.formatBytes(state.downloadedBytes)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (hasTotal) {
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = onCancelDownload) { Text(s.cancel) }
                }
            )
        }

        is UpdateDialogState.ReadyToInstall -> AlertDialog(
            onDismissRequest = onDismiss,
            icon = {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
            },
            title = { Text("${s.updateReadyTitle} (${state.info.tagName})") },
            text = {
                Column {
                    Text(
                        text = if (state.needsPermission) s.updatePermNeeded else s.updateReadyBody,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (state.needsPermission) {
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = onOpenPermissionSettings) {
                            Text(s.tabSettings)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onInstallNow(state.info, state.apkFile) }) {
                    Text(s.updateInstallNow)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(s.close) }
            }
        )

        is UpdateDialogState.Error -> AlertDialog(
            onDismissRequest = onDismiss,
            icon = {
                Icon(
                    Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(s.updateFailedTitle) },
            text = {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = onRetryCheck) { Text(s.updateRetry) }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(s.close) }
            }
        )
    }
}
