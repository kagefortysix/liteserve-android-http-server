package com.liteserve.http.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.liteserve.http.i18n.LocalStrings
import com.liteserve.http.model.AccessLogEntry
import com.liteserve.http.util.FormatUtils

private enum class LogFilter {
    ALL,
    GET,
    POST,
    DELETE,
    ERRORS
}

@Composable
fun LogsScreen(
    logs: List<AccessLogEntry>,
    isPaused: Boolean,
    loggingEnabled: Boolean,
    onTogglePause: () -> Unit,
    onClearLogs: () -> Unit
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LogFilter.ALL) }

    val filtered = remember(logs, query, filter) {
        logs.filter { entry ->
            val matchFilter = when (filter) {
                LogFilter.ALL -> true
                LogFilter.GET -> entry.method == "GET" || entry.method == "HEAD"
                LogFilter.POST -> entry.method == "POST"
                LogFilter.DELETE -> entry.method == "DELETE"
                LogFilter.ERRORS -> entry.statusCode >= 400
            }
            val q = query.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                entry.path.lowercase().contains(q) ||
                entry.clientIp.lowercase().contains(q) ||
                entry.statusCode.toString().contains(q) ||
                entry.note.lowercase().contains(q)
            matchFilter && matchQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(s.searchLogsPlaceholder) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onTogglePause) {
                Icon(
                    imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = null
                )
            }
            IconButton(
                onClick = {
                    val dump = filtered.joinToString("\n") { e ->
                        "[${FormatUtils.formatTime(e.timestampMillis)}] ${e.clientIp} ${e.method} ${e.path} -> ${e.statusCode} (${FormatUtils.formatBytes(e.responseBytes)}, ${e.durationMs}ms) ${e.note}".trim()
                    }
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("LiteServe Logs", dump))
                    Toast.makeText(context, "${filtered.size} ${s.logsCopiedSuffix}", Toast.LENGTH_SHORT).show()
                },
                enabled = filtered.isNotEmpty()
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = s.copy)
            }
            IconButton(onClick = onClearLogs, enabled = logs.isNotEmpty()) {
                Icon(Icons.Default.DeleteSweep, contentDescription = s.delete)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LogFilter.entries.forEach { f ->
                val label = when (f) {
                    LogFilter.ALL -> s.filterAll
                    LogFilter.GET -> "GET"
                    LogFilter.POST -> "POST"
                    LogFilter.DELETE -> "DELETE"
                    LogFilter.ERRORS -> s.filterErrors
                }
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text(label) }
                )
            }
        }

        if (!loggingEnabled) {
            Text(
                text = s.logsDisabledBanner,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        } else if (isPaused) {
            Text(
                text = s.logsPausedBanner,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (logs.isEmpty()) s.logsEmpty else s.logsNoMatch,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(filtered, key = { it.id }) { entry ->
                    LogRow(entry)
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun LogRow(entry: AccessLogEntry) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val badgeBg = when (entry.statusCode) {
        in 200..299 -> Color(0xFF10B981).copy(alpha = if (isDark) 0.22f else 0.16f)
        in 300..399 -> Color(0xFF3B82F6).copy(alpha = if (isDark) 0.22f else 0.16f)
        in 400..499 -> Color(0xFFF59E0B).copy(alpha = if (isDark) 0.24f else 0.20f)
        else -> Color(0xFFEF4444).copy(alpha = if (isDark) 0.24f else 0.18f)
    }
    val badgeFg = when (entry.statusCode) {
        in 200..299 -> if (isDark) Color(0xFF34D399) else Color(0xFF059669)
        in 300..399 -> if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
        in 400..499 -> if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
        else -> if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeBg)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = entry.statusCode.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = entry.method,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = entry.path,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${FormatUtils.formatTime(entry.timestampMillis)} • ${entry.clientIp}" +
                    if (entry.note.isNotBlank()) " • ${entry.note}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${FormatUtils.formatBytes(entry.responseBytes)} • ${entry.durationMs}ms",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
