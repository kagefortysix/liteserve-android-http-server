package com.liteserve.http.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.liteserve.http.i18n.LocalStrings
import com.liteserve.http.model.ServerConfig
import com.liteserve.http.model.VirtualFileItem
import com.liteserve.http.server.ZipStreamHelper
import com.liteserve.http.storage.VirtualFileSystem
import com.liteserve.http.ui.components.TextInputDialog
import com.liteserve.http.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

@Composable
fun FilesScreen(
    config: ServerConfig,
    rootLabel: String,
    fileSystemProvider: () -> VirtualFileSystem,
    onPickSafFolder: () -> Unit
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()

    var currentRelPath by remember(config.storageMode, config.safTreeUri, config.directPath) {
        mutableStateOf("")
    }
    var entries by remember { mutableStateOf<List<VirtualFileItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isZipping by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var showMkdirDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<VirtualFileItem?>(null) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedNames by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(config.storageMode, config.safTreeUri, config.directPath, currentRelPath, refreshTick) {
        isLoading = true
        selectedNames = emptySet()
        selectionMode = false
        entries = withContext(Dispatchers.IO) {
            runCatching {
                val fs = fileSystemProvider()
                val dir = fs.resolve(currentRelPath)
                if (dir != null && dir.isDirectory) {
                    dir.listChildren()
                        .map { it.toItem() }
                        .sortedWith(compareBy<VirtualFileItem>({ !it.isDirectory }, { it.name.lowercase() }))
                } else {
                    emptyList()
                }
            }.getOrDefault(emptyList())
        }
        isLoading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Root banner & actions
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.activeRootFolder,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = rootLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (currentRelPath.isEmpty()) "/" else "/$currentRelPath/",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (entries.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                if (selectionMode) {
                                    selectionMode = false
                                    selectedNames = emptySet()
                                } else {
                                    selectionMode = true
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (selectionMode) Icons.Default.Close else Icons.Default.Checklist,
                                contentDescription = s.selectItems
                            )
                        }
                    }
                    IconButton(onClick = { refreshTick++ }) {
                        Icon(Icons.Default.Refresh, contentDescription = s.refresh)
                    }
                }
                Spacer(Modifier.height(10.dp))

                if (selectionMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedNames = if (selectedNames.size == entries.size) {
                                    emptySet()
                                } else {
                                    entries.map { it.name }.toSet()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.CheckBox, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (selectedNames.size == entries.size) s.clearSelection else s.selectAll)
                        }
                        Button(
                            enabled = selectedNames.isNotEmpty() && !isZipping,
                            onClick = {
                                val chosen = selectedNames.toList()
                                scope.launch {
                                    isZipping = true
                                    Toast.makeText(context, s.creatingZip, Toast.LENGTH_SHORT).show()
                                    val createdName = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val fs = fileSystemProvider()
                                            val sel = ZipStreamHelper.resolveSelection(
                                                fs, currentRelPath, chosen, showHiddenFiles = true
                                            )
                                            if (sel.items.isEmpty()) return@runCatching null
                                            val archiveName = ZipStreamHelper.suggestArchiveName(currentRelPath, chosen)
                                            val target = fs.openOutputStreamForUpload(currentRelPath, archiveName, overwrite = false)
                                                ?: return@runCatching null
                                            val (finalName, outStream) = target
                                            outStream.use { out ->
                                                ZipStreamHelper.writeZip(sel.items, out, showHiddenFiles = true)
                                            }
                                            finalName
                                        }.getOrNull()
                                    }
                                    isZipping = false
                                    if (createdName != null) {
                                        Toast.makeText(context, "${s.zipCreatedPrefix}: $createdName", Toast.LENGTH_SHORT).show()
                                        refreshTick++
                                    } else {
                                        Toast.makeText(context, s.zipCreateFailed, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${s.zipSelected} (${selectedNames.size})", maxLines = 1)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickSafFolder,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.changeFolder, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { showMkdirDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.folderLabel, maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = {
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val fs = fileSystemProvider()
                                            val pair = fs.openOutputStreamForUpload(currentRelPath, "index.html", overwrite = true)
                                                ?: return@runCatching false
                                            pair.second.use { out ->
                                                out.write(SAMPLE_INDEX_HTML.toByteArray(StandardCharsets.UTF_8))
                                            }
                                            true
                                        }.getOrDefault(false)
                                    }
                                    if (ok) {
                                        Toast.makeText(context, s.sampleIndexCreated, Toast.LENGTH_SHORT).show()
                                        refreshTick++
                                    } else {
                                        Toast.makeText(context, s.folderNotWritable, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("index.html", maxLines = 1)
                        }
                    }
                }
            }
        }

        if (currentRelPath.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        currentRelPath = currentRelPath.substringBeforeLast('/', "")
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(s.backToParent, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(s.loadingFolder, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(s.emptyFolder, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(entries, key = { "${it.isDirectory}:${it.name}" }) { item ->
                    val isChecked = selectedNames.contains(item.name)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = selectionMode || item.isDirectory) {
                                if (selectionMode) {
                                    selectedNames = if (isChecked) {
                                        selectedNames - item.name
                                    } else {
                                        selectedNames + item.name
                                    }
                                } else if (item.isDirectory) {
                                    currentRelPath = if (currentRelPath.isEmpty()) item.name else "$currentRelPath/${item.name}"
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selectionMode) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selectedNames = if (checked) {
                                        selectedNames + item.name
                                    } else {
                                        selectedNames - item.name
                                    }
                                }
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Icon(
                            imageVector = if (item.isDirectory) Icons.Default.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                            contentDescription = null,
                            tint = if (item.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (item.isDirectory) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (item.isDirectory) {
                                    "${s.folderLabel} • ${FormatUtils.formatDateTime(item.lastModified)}"
                                } else {
                                    "${FormatUtils.formatBytes(item.size)} • ${FormatUtils.formatDateTime(item.lastModified)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!selectionMode) {
                            IconButton(onClick = { deleteTarget = item }) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = s.delete,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }

    if (showMkdirDialog) {
        TextInputDialog(
            title = s.newFolder,
            initialValue = "",
            label = s.folderNameLabel,
            onDismiss = { showMkdirDialog = false },
            onConfirm = { name ->
                val clean = name.trim()
                if (clean.isNotEmpty()) {
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching { fileSystemProvider().createDirectory(currentRelPath, clean) }
                                .getOrDefault(false)
                        }
                        Toast.makeText(
                            context,
                            if (ok) "${s.folderCreated}: $clean" else s.folderCreateFailed,
                            Toast.LENGTH_SHORT
                        ).show()
                        refreshTick++
                    }
                }
                showMkdirDialog = false
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("${s.deleteConfirmPrefix} ${target.name}?") },
            text = { Text(s.deleteConfirmBody) },
            confirmButton = {
                TextButton(onClick = {
                    val rel = if (currentRelPath.isEmpty()) target.name else "$currentRelPath/${target.name}"
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching { fileSystemProvider().delete(rel) }.getOrDefault(false)
                        }
                        Toast.makeText(
                            context,
                            if (ok) "${s.deletedMsg}: ${target.name}" else s.deleteFailed,
                            Toast.LENGTH_SHORT
                        ).show()
                        refreshTick++
                    }
                    deleteTarget = null
                }) { Text(s.delete) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(s.cancel) }
            }
        )
    }
}

private val SAMPLE_INDEX_HTML = """
<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>LiteServe</title>
  <style>
    body{font:15px/1.6 system-ui,-apple-system,sans-serif;max-width:640px;margin:48px auto;padding:0 20px;color:#18181b}
    h1{font-size:22px;margin:0 0 8px}
    p{color:#52525b}
    code{background:#f4f4f5;padding:2px 6px;border-radius:4px}
  </style>
</head>
<body>
  <h1>LiteServe is Running</h1>
  <p>This sample <code>index.html</code> page is served directly from your Android device.</p>
  <p>Delete <code>index.html</code> to return to the automatic minimalist directory listing.</p>
</body>
</html>
""".trimIndent() + "\n"
