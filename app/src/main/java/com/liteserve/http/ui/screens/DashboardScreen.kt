package com.liteserve.http.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.liteserve.http.i18n.LocalStrings
import com.liteserve.http.model.BrowserTheme
import com.liteserve.http.model.IpFilterMode
import com.liteserve.http.model.ServerConfig
import com.liteserve.http.model.ServerStats
import com.liteserve.http.ui.components.QrCodeDialog
import com.liteserve.http.util.FormatUtils
import com.liteserve.http.util.NetworkUtils
import com.liteserve.http.util.QrCodeUtils
import com.liteserve.http.util.UpdateInfo
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    config: ServerConfig,
    stats: ServerStats,
    rootLabel: String,
    availableUpdate: UpdateInfo? = null,
    onOpenUpdate: () -> Unit = {},
    onStartServer: () -> Unit,
    onStopServer: () -> Unit,
    onRestartServer: () -> Unit,
    onPickSafFolder: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var qrTargetUrl by remember { mutableStateOf<String?>(null) }
    var urlRefreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(stats.isRunning) {
        while (stats.isRunning) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val accessUrls = remember(stats.isRunning, stats.boundAddress, stats.boundPort, config.bindMode, config.port, urlRefreshTick) {
        if (stats.isRunning) {
            NetworkUtils.buildAccessUrls(config, stats.boundAddress, stats.boundPort)
        } else {
            emptyList()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0. Optional Subtle In-App Update Available Banner
        if (availableUpdate != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${s.updateBannerTitle} (${availableUpdate.tagName})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = availableUpdate.assetName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = onOpenUpdate, shape = RoundedCornerShape(10.dp)) {
                            Text(s.updateBannerAction)
                        }
                    }
                }
            }
        }

        // 1. Server Status & Control Hero Card
        item {
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val runningAccent = if (isDark) Color(0xFF34D399) else Color(0xFF10B981)
            val heroContainerColor = if (stats.isRunning) {
                lerp(MaterialTheme.colorScheme.surface, runningAccent, if (isDark) 0.11f else 0.07f)
            } else {
                MaterialTheme.colorScheme.surface
            }
            val heroBorderColor = if (stats.isRunning) {
                runningAccent.copy(alpha = if (isDark) 0.40f else 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = heroContainerColor,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = heroBorderColor
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (stats.isRunning) runningAccent else Color(0xFF94A3B8))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (stats.isRunning) s.serverRunning else s.serverStopped,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (stats.isRunning) {
                                    "Port ${stats.boundPort} • ${FormatUtils.formatUptime(stats.startedAtMillis, nowMillis)}"
                                } else {
                                    "${s.readyOnPort} ${config.port}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!stats.lastError.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Error: ${stats.lastError}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!stats.isRunning) {
                            Button(
                                onClick = onStartServer,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(s.startServer, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Button(
                                onClick = onStopServer,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                )
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(s.stopServer, fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = onRestartServer,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = s.restart)
                            }
                        }
                    }
                }
            }
        }

        // 2. Active Access URLs Card
        if (stats.isRunning && accessUrls.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = s.accessUrlsTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(
                                onClick = { urlRefreshTick++ },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = s.refresh,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = s.accessUrlsHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        accessUrls.forEachIndexed { idx, (label, url) ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = url,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { copyToClipboard(context, url, s.urlCopied) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = s.copy, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { qrTargetUrl = url }) {
                                    Icon(Icons.Default.QrCode2, contentDescription = "QR", modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { openInBrowser(context, url, s.noBrowserFound) }) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = s.openBrowser, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { shareUrl(context, url, s.shareUrlTitle) }) {
                                    Icon(Icons.Default.Share, contentDescription = s.share, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Live Traffic Stats
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    label = s.statActiveConn,
                    value = stats.activeConnections.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = s.statTotalReq,
                    value = stats.totalRequests.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    label = s.statSent,
                    value = FormatUtils.formatBytes(stats.bytesSent),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = s.statReceived,
                    value = FormatUtils.formatBytes(stats.bytesReceived),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4. Active Configuration Summary
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = s.configSummaryTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))

                    SummaryLine(s.summaryRoot, rootLabel)
                    SummaryLine(
                        s.summaryBrowser,
                        buildString {
                            append(if (config.directoryListingEnabled) s.listingOn else s.listingOff)
                            if (config.allowZipDownload) append(" • ZIP")
                            append(" • ")
                            append(
                                when {
                                    config.readOnlyMode -> s.forcedReadOnly
                                    config.effectiveAllowUpload || config.effectiveAllowCreateFolder || config.effectiveAllowDelete -> {
                                        val caps = buildList {
                                            if (config.effectiveAllowUpload) add("Upload")
                                            if (config.effectiveAllowCreateFolder) add("Mkdir")
                                            if (config.effectiveAllowDelete) add("Delete")
                                        }
                                        "${s.writeCapsPrefix}: ${caps.joinToString(", ")}"
                                    }
                                    else -> s.readOnly
                                }
                            )
                        }
                    )
                    SummaryLine(
                        s.summarySecurity,
                        buildString {
                            append(if (config.basicAuthEnabled) "Basic Auth (${config.basicAuthUsername})" else s.noPassword)
                            append(" • ")
                            append(
                                when (config.ipFilterMode) {
                                    IpFilterMode.ALLOW_ALL -> s.allIps
                                    IpFilterMode.WHITELIST -> "Whitelist (${config.ipFilterRules.size})"
                                    IpFilterMode.BLACKLIST -> "Blacklist (${config.ipFilterRules.size})"
                                }
                            )
                        }
                    )
                    SummaryLine(
                        s.summaryHttp,
                        buildString {
                            val feats = buildList {
                                if (config.gzipEnabled) add("GZIP")
                                if (config.rangeRequestsEnabled) add("Range")
                                if (config.etagEnabled) add("ETag")
                                if (config.corsEnabled) add("CORS")
                                if (config.spaFallbackEnabled) add("SPA")
                            }
                            append(feats.joinToString(", ").ifEmpty { "HTTP/1.1" })
                            append(" • ${s.themePrefix}: ")
                            append(
                                when (config.browserTheme) {
                                    BrowserTheme.AUTO -> s.themeAuto
                                    BrowserTheme.LIGHT -> s.themeLight
                                    BrowserTheme.DARK -> s.themeDark
                                }
                            )
                        }
                    )

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickSafFolder,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.pickFolder, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.tabSettings, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    qrTargetUrl?.let { url ->
        val bmp = remember(url) { QrCodeUtils.generate(url, 512) }
        QrCodeDialog(
            url = url,
            bitmap = bmp,
            onCopy = { copyToClipboard(context, url, s.urlCopied) },
            onOpenBrowser = { openInBrowser(context, url, s.noBrowserFound) },
            onDismiss = { qrTargetUrl = null }
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(108.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun copyToClipboard(context: Context, text: String, prefix: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("LiteServe URL", text))
    Toast.makeText(context, "$prefix: $text", Toast.LENGTH_SHORT).show()
}

private fun openInBrowser(context: Context, url: String, errMsg: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
    }
}

private fun shareUrl(context: Context, url: String, title: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(intent, title))
}
