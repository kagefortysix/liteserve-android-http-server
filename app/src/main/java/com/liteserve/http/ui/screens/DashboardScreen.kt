package com.liteserve.http.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.liteserve.http.model.BindMode
import com.liteserve.http.model.BrowserTheme
import com.liteserve.http.model.IpFilterMode
import com.liteserve.http.model.ServerConfig
import com.liteserve.http.model.ServerStats
import com.liteserve.http.ui.components.QrCodeDialog
import com.liteserve.http.util.FormatUtils
import com.liteserve.http.util.NetworkUtils
import com.liteserve.http.util.QrCodeUtils
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    config: ServerConfig,
    stats: ServerStats,
    rootLabel: String,
    onStartServer: () -> Unit,
    onStopServer: () -> Unit,
    onRestartServer: () -> Unit,
    onPickSafFolder: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var qrTargetUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(stats.isRunning) {
        while (stats.isRunning) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val accessUrls = remember(stats.isRunning, stats.boundAddress, stats.boundPort, config.bindMode, config.port) {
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
        // 1. Server Status & Control Hero Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (stats.isRunning) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(if (stats.isRunning) Color(0xFF10B981) else Color(0xFF94A3B8))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (stats.isRunning) "Server Aktif" else "Server Berhenti",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (stats.isRunning) {
                                        "Port ${stats.boundPort} • Uptime ${FormatUtils.formatUptime(stats.startedAtMillis, nowMillis)}"
                                    } else {
                                        "Siap dijalankan di port ${config.port}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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
                                Text("Jalankan Server", fontWeight = FontWeight.SemiBold)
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
                                Text("Hentikan", fontWeight = FontWeight.SemiBold)
                            }
                            FilledTonalButton(
                                onClick = onRestartServer,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Restart")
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
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Alamat Akses Browser",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Buka salah satu alamat ini di browser HP lain atau PC dalam jaringan yang sama.",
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
                                IconButton(onClick = { copyToClipboard(context, url) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Salin", modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { qrTargetUrl = url }) {
                                    Icon(Icons.Default.QrCode2, contentDescription = "QR", modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { openInBrowser(context, url) }) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = "Buka", modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { shareUrl(context, url) }) {
                                    Icon(Icons.Default.Share, contentDescription = "Bagikan", modifier = Modifier.size(20.dp))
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
                    label = "Koneksi Aktif",
                    value = stats.activeConnections.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Total Request",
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
                    label = "Data Terkirim",
                    value = FormatUtils.formatBytes(stats.bytesSent),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Data Diterima",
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
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Ringkasan Konfigurasi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))

                    SummaryLine("Folder Root", rootLabel)
                    SummaryLine(
                        "Jaringan",
                        "${bindModeLabel(config.bindMode)} • Port ${config.port} • Maks ${config.maxConnections} koneksi"
                    )
                    SummaryLine(
                        "Akses Browser",
                        buildString {
                            append(if (config.directoryListingEnabled) "Daftar file aktif" else "Daftar file mati")
                            append(" • ")
                            append(
                                when {
                                    config.readOnlyMode -> "Read-Only Paksa"
                                    config.effectiveAllowUpload || config.effectiveAllowCreateFolder || config.effectiveAllowDelete -> {
                                        val caps = buildList {
                                            if (config.effectiveAllowUpload) add("Upload")
                                            if (config.effectiveAllowCreateFolder) add("Folder")
                                            if (config.effectiveAllowDelete) add("Hapus")
                                        }
                                        "Tulis: ${caps.joinToString(", ")}"
                                    }
                                    else -> "Read-Only"
                                }
                            )
                        }
                    )
                    SummaryLine(
                        "Keamanan",
                        buildString {
                            append(if (config.basicAuthEnabled) "Basic Auth (${config.basicAuthUsername})" else "Tanpa password")
                            append(" • ")
                            append(
                                when (config.ipFilterMode) {
                                    IpFilterMode.ALLOW_ALL -> "Semua IP"
                                    IpFilterMode.WHITELIST -> "Whitelist (${config.ipFilterRules.size})"
                                    IpFilterMode.BLACKLIST -> "Blacklist (${config.ipFilterRules.size})"
                                }
                            )
                        }
                    )
                    SummaryLine(
                        "HTTP & Browser",
                        buildString {
                            val feats = buildList {
                                if (config.gzipEnabled) add("GZIP")
                                if (config.rangeRequestsEnabled) add("Range")
                                if (config.etagEnabled) add("ETag")
                                if (config.corsEnabled) add("CORS")
                                if (config.spaFallbackEnabled) add("SPA")
                            }
                            append(feats.joinToString(", ").ifEmpty { "Standar" })
                            append(" • Tema ")
                            append(
                                when (config.browserTheme) {
                                    BrowserTheme.AUTO -> "Otomatis"
                                    BrowserTheme.LIGHT -> "Terang"
                                    BrowserTheme.DARK -> "Gelap"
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
                            Text("Pilih Folder")
                        }
                        FilledTonalButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pengaturan")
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
            onCopy = { copyToClipboard(context, url) },
            onOpenBrowser = { openInBrowser(context, url) },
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
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
            modifier = Modifier.width(104.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun bindModeLabel(mode: BindMode): String = when (mode) {
    BindMode.ALL_INTERFACES -> "Semua (0.0.0.0)"
    BindMode.WIFI_ONLY -> "Wi-Fi Saja"
    BindMode.LOCALHOST -> "Localhost"
    BindMode.CUSTOM -> "IP Kustom"
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("LiteServe URL", text))
    Toast.makeText(context, "URL disalin: $text", Toast.LENGTH_SHORT).show()
}

private fun openInBrowser(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(context, "Tidak ada browser ditemukan", Toast.LENGTH_SHORT).show()
    }
}

private fun shareUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(intent, "Bagikan alamat server"))
}
