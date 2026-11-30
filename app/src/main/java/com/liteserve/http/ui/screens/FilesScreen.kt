package com.liteserve.http.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.liteserve.http.model.ServerConfig
import com.liteserve.http.model.VirtualFileItem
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
    val scope = rememberCoroutineScope()

    var currentRelPath by remember(config.storageMode, config.safTreeUri, config.directPath) {
        mutableStateOf("")
    }
    var entries by remember { mutableStateOf<List<VirtualFileItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var showMkdirDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<VirtualFileItem?>(null) }

    LaunchedEffect(config.storageMode, config.safTreeUri, config.directPath, currentRelPath, refreshTick) {
        isLoading = true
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
        // Root banner
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Folder Root Aktif",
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
                    IconButton(onClick = { refreshTick++ }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Segarkan")
                    }
                }
                Spacer(Modifier.height(10.dp))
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
                        Text("Ganti Folder", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { showMkdirDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Folder")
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
                                    Toast.makeText(context, "index.html contoh dibuat", Toast.LENGTH_SHORT).show()
                                    refreshTick++
                                } else {
                                    Toast.makeText(context, "Folder tidak dapat ditulis", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("index.html")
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Naik", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Kembali ke folder induk", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Memuat isi folder...", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Folder kosong", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(entries, key = { "${it.isDirectory}:${it.name}" }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = item.isDirectory) {
                                currentRelPath = if (currentRelPath.isEmpty()) item.name else "$currentRelPath/${item.name}"
                            }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                                    "Folder • ${FormatUtils.formatDateTime(item.lastModified)}"
                                } else {
                                    "${FormatUtils.formatBytes(item.size)} • ${FormatUtils.formatDateTime(item.lastModified)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { deleteTarget = item }) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Hapus",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
            title = "Buat Folder Baru",
            initialValue = "",
            label = "Nama folder",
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
                            if (ok) "Folder '$clean' dibuat" else "Gagal membuat folder",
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
            title = { Text("Hapus ${target.name}?") },
            text = { Text("Item ini akan dihapus permanen dari penyimpanan.") },
            confirmButton = {
                TextButton(onClick = {
                    val rel = if (currentRelPath.isEmpty()) target.name else "$currentRelPath/${target.name}"
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching { fileSystemProvider().delete(rel) }.getOrDefault(false)
                        }
                        Toast.makeText(
                            context,
                            if (ok) "${target.name} dihapus" else "Gagal menghapus",
                            Toast.LENGTH_SHORT
                        ).show()
                        refreshTick++
                    }
                    deleteTarget = null
                }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Batal") }
            }
        )
    }
}

private val SAMPLE_INDEX_HTML = """
<!doctype html>
<html lang="id">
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
  <h1>LiteServe Aktif</h1>
  <p>Halaman <code>index.html</code> contoh ini ditayangkan langsung dari perangkat Android Anda.</p>
  <p>Hapus file <code>index.html</code> ini jika ingin kembali melihat tampilan daftar berkas otomatis.</p>
</body>
</html>
""".trimIndent() + "\n"
