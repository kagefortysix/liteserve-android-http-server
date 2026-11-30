package com.liteserve.http.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.liteserve.http.model.BindMode
import com.liteserve.http.model.BrowserSortBy
import com.liteserve.http.model.BrowserTheme
import com.liteserve.http.model.IpFilterMode
import com.liteserve.http.model.ServerConfig
import com.liteserve.http.model.StorageMode
import com.liteserve.http.ui.components.ClickableSettingRow
import com.liteserve.http.ui.components.KeyValueMapEditorDialog
import com.liteserve.http.ui.components.SettingDivider
import com.liteserve.http.ui.components.SettingsSectionCard
import com.liteserve.http.ui.components.SingleChoiceDialog
import com.liteserve.http.ui.components.StringListEditorDialog
import com.liteserve.http.ui.components.SwitchSettingRow
import com.liteserve.http.ui.components.TextInputDialog

private enum class ActiveDialog {
    NONE,
    PORT,
    BIND_MODE,
    CUSTOM_BIND_IP,
    MAX_CONNECTIONS,
    SOCKET_TIMEOUT,
    STORAGE_MODE,
    DIRECT_PATH,
    INDEX_FILES,
    SPA_FALLBACK_FILE,
    MAX_UPLOAD_MB,
    BASIC_AUTH_USER,
    BASIC_AUTH_PASS,
    BASIC_AUTH_REALM,
    IP_FILTER_MODE,
    IP_FILTER_RULES,
    CACHE_CONTROL,
    CORS_ORIGIN,
    CORS_METHODS,
    CORS_HEADERS,
    CUSTOM_HEADERS,
    CUSTOM_MIME_TYPES,
    SERVER_HEADER,
    BROWSER_TITLE,
    BROWSER_THEME,
    BROWSER_SORT,
    MAX_LOG_ENTRIES,
    IMPORT_JSON,
    RESET_CONFIRM
}

@Composable
fun SettingsScreen(
    config: ServerConfig,
    isServerRunning: Boolean,
    needsRestart: Boolean,
    rootLabel: String,
    onUpdateConfig: (requiresRestart: Boolean, transform: (ServerConfig) -> ServerConfig) -> Unit,
    onRestartServer: () -> Unit,
    onPickSafFolder: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Result<ServerConfig>,
    onResetConfig: () -> Unit
) {
    val context = LocalContext.current
    var dialog by remember { mutableStateOf(ActiveDialog.NONE) }

    val hasAllFilesPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else true

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isServerRunning && needsRestart) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Perlu Restart Server",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "Perubahan port, bind IP, atau folder aktif setelah server di-restart.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = onRestartServer) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Restart")
                        }
                    }
                }
            }
        }

        // 1. Jaringan & Server
        item {
            SettingsSectionCard(
                title = "Jaringan & Server",
                icon = Icons.Default.Router,
                initiallyExpanded = true
            ) {
                ClickableSettingRow(
                    title = "Port Server",
                    value = config.port.toString(),
                    subtitle = "Rentang 1024 – 65535 (default 8080)",
                    onClick = { dialog = ActiveDialog.PORT }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Alamat Bind (Interface)",
                    value = when (config.bindMode) {
                        BindMode.ALL_INTERFACES -> "Semua Jaringan (0.0.0.0)"
                        BindMode.WIFI_ONLY -> "Hanya Wi-Fi / LAN"
                        BindMode.LOCALHOST -> "Hanya Localhost (127.0.0.1)"
                        BindMode.CUSTOM -> "Kustom (${config.customBindAddress})"
                    },
                    onClick = { dialog = ActiveDialog.BIND_MODE }
                )
                if (config.bindMode == BindMode.CUSTOM) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = "IP Bind Kustom",
                        value = config.customBindAddress,
                        onClick = { dialog = ActiveDialog.CUSTOM_BIND_IP }
                    )
                }
                SettingDivider()
                ClickableSettingRow(
                    title = "Batas Koneksi Maksimal",
                    value = "${config.maxConnections} koneksi bersamaan",
                    onClick = { dialog = ActiveDialog.MAX_CONNECTIONS }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Timeout Koneksi",
                    value = "${config.socketTimeoutSeconds} detik",
                    onClick = { dialog = ActiveDialog.SOCKET_TIMEOUT }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "HTTP Keep-Alive",
                    subtitle = "Pertahankan koneksi TCP agar halaman & file lebih cepat dimuat",
                    checked = config.keepAliveEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(keepAliveEnabled = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "WakeLock & Wi-Fi Lock",
                    subtitle = "Jaga server tetap responsif meski layar HP dimatikan",
                    checked = config.keepWakeLock,
                    onCheckedChange = { v -> onUpdateConfig(true) { it.copy(keepWakeLock = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Jalankan Otomatis Saat HP Menyala",
                    subtitle = "Auto-start server setelah perangkat selesai boot",
                    checked = config.autoStartOnBoot,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(autoStartOnBoot = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Jalankan Otomatis Saat Buka Aplikasi",
                    subtitle = "Langsung aktifkan server begitu LiteServe dibuka",
                    checked = config.autoStartOnAppLaunch,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(autoStartOnAppLaunch = v) } }
                )
            }
        }

        // 2. Folder & Routing
        item {
            SettingsSectionCard(
                title = "Folder Root & Routing",
                icon = Icons.Default.Folder,
                initiallyExpanded = true
            ) {
                ClickableSettingRow(
                    title = "Mode Penyimpanan Root",
                    value = when (config.storageMode) {
                        StorageMode.APP_DEFAULT -> "Folder Bawaan Aplikasi (www)"
                        StorageMode.SAF_TREE -> "Folder Pilihan HP (SAF)"
                        StorageMode.DIRECT_PATH -> "Path Langsung (Direct Filesystem)"
                    },
                    subtitle = "Aktif: $rootLabel",
                    onClick = { dialog = ActiveDialog.STORAGE_MODE }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Pilih Folder HP (SAF)",
                    value = config.safDisplayName.ifBlank { "Ketuk untuk memilih folder..." },
                    subtitle = "Aman untuk semua versi Android tanpa izin khusus",
                    onClick = onPickSafFolder
                )
                if (config.storageMode == StorageMode.DIRECT_PATH) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = "Path Direktori Langsung",
                        value = config.directPath.ifBlank { "/storage/emulated/0/Download" },
                        onClick = { dialog = ActiveDialog.DIRECT_PATH }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        SettingDivider()
                        ClickableSettingRow(
                            title = "Izin Akses Semua File",
                            value = if (hasAllFilesPermission) "Sudah diizinkan" else "Belum diizinkan — ketuk untuk buka pengaturan",
                            subtitle = "Diperlukan jika memakai mode Path Langsung di Android 11+",
                            onClick = onRequestAllFilesAccess
                        )
                    }
                }
                SettingDivider()
                ClickableSettingRow(
                    title = "Daftar File Index",
                    value = if (config.indexFiles.isEmpty()) "(Kosong — selalu tampilkan daftar file)" else config.indexFiles.joinToString(", "),
                    subtitle = "Pisahkan dengan koma. Kosongkan jika ingin selalu menampilkan daftar berkas.",
                    onClick = { dialog = ActiveDialog.INDEX_FILES }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Tampilkan Daftar Direktori",
                    subtitle = "Tampilkan daftar berkas simpel di browser jika tidak ada file index",
                    checked = config.directoryListingEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(directoryListingEnabled = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Tampilkan File Tersembunyi",
                    subtitle = "Izinkan akses ke berkas/folder berawalan titik (.env, .git, dll.)",
                    checked = config.showHiddenFiles,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(showHiddenFiles = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Mode SPA Fallback (React / Vue / Angular)",
                    subtitle = "Arahkan rute 404 ke file fallback agar client-side routing bekerja",
                    checked = config.spaFallbackEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(spaFallbackEnabled = v) } }
                )
                if (config.spaFallbackEnabled) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = "File Fallback SPA",
                        value = config.spaFallbackFile,
                        onClick = { dialog = ActiveDialog.SPA_FALLBACK_FILE }
                    )
                }
            }
        }

        // 3. Akses Tulis & Upload
        item {
            SettingsSectionCard(
                title = "Akses Tulis & Upload",
                icon = Icons.Default.CloudUpload,
                initiallyExpanded = false
            ) {
                SwitchSettingRow(
                    title = "Mode Read-Only Paksa",
                    subtitle = "Kunci cepat untuk mematikan semua upload, buat folder, dan hapus",
                    checked = config.readOnlyMode,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(readOnlyMode = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Izinkan Upload dari Browser",
                    subtitle = "Tampilkan tombol Upload & dukungan drag-and-drop di browser",
                    checked = config.allowUpload,
                    enabled = !config.readOnlyMode,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(allowUpload = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Izinkan Buat Folder Baru",
                    subtitle = "Tampilkan tombol + Folder di browser",
                    checked = config.allowCreateFolder,
                    enabled = !config.readOnlyMode,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(allowCreateFolder = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Izinkan Hapus Berkas",
                    subtitle = "Tampilkan tombol hapus (×) pada tiap item di browser",
                    checked = config.allowDelete,
                    enabled = !config.readOnlyMode,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(allowDelete = v) } }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Batas Ukuran Upload Maksimal",
                    value = if (config.maxUploadSizeMb <= 0) "Tanpa batas" else "${config.maxUploadSizeMb} MB",
                    subtitle = "Isi 0 untuk tanpa batas ukuran",
                    enabled = !config.readOnlyMode,
                    onClick = { dialog = ActiveDialog.MAX_UPLOAD_MB }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Timpa File Jika Nama Sama",
                    subtitle = "Jika mati, file baru otomatis diberi akhiran (1), (2), dst.",
                    checked = config.overwriteOnUpload,
                    enabled = !config.readOnlyMode,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(overwriteOnUpload = v) } }
                )
            }
        }

        // 4. Keamanan & Kontrol Akses
        item {
            SettingsSectionCard(
                title = "Keamanan & Kontrol Akses",
                icon = Icons.Default.Security,
                initiallyExpanded = false
            ) {
                SwitchSettingRow(
                    title = "Autentikasi HTTP Basic Auth",
                    subtitle = "Minta username & password sebelum browser bisa mengakses server",
                    checked = config.basicAuthEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(basicAuthEnabled = v) } }
                )
                if (config.basicAuthEnabled) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = "Username",
                        value = config.basicAuthUsername,
                        onClick = { dialog = ActiveDialog.BASIC_AUTH_USER }
                    )
                    SettingDivider()
                    ClickableSettingRow(
                        title = "Password",
                        value = if (config.basicAuthPassword.isEmpty()) "(Kosong — disarankan diisi)" else "••••••••",
                        onClick = { dialog = ActiveDialog.BASIC_AUTH_PASS }
                    )
                    SettingDivider()
                    ClickableSettingRow(
                        title = "Realm Autentikasi",
                        value = config.basicAuthRealm,
                        onClick = { dialog = ActiveDialog.BASIC_AUTH_REALM }
                    )
                }
                SettingDivider()
                ClickableSettingRow(
                    title = "Mode Filter IP",
                    value = when (config.ipFilterMode) {
                        IpFilterMode.ALLOW_ALL -> "Izinkan Semua IP"
                        IpFilterMode.WHITELIST -> "Whitelist (Hanya IP di Daftar)"
                        IpFilterMode.BLACKLIST -> "Blacklist (Blokir IP di Daftar)"
                    },
                    onClick = { dialog = ActiveDialog.IP_FILTER_MODE }
                )
                if (config.ipFilterMode != IpFilterMode.ALLOW_ALL) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = "Daftar Aturan IP",
                        value = if (config.ipFilterRules.isEmpty()) "Belum ada aturan" else config.ipFilterRules.joinToString(", "),
                        subtitle = "Mendukung IP tunggal, wildcard (192.168.1.*), dan CIDR (192.168.1.0/24)",
                        onClick = { dialog = ActiveDialog.IP_FILTER_RULES }
                    )
                }
                SettingDivider()
                SwitchSettingRow(
                    title = "Header Keamanan Dasar",
                    subtitle = "Tambahkan X-Content-Type-Options: nosniff dan Referrer-Policy",
                    checked = config.securityHeadersEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(securityHeadersEnabled = v) } }
                )
            }
        }

        // 5. HTTP, Performa & Header
        item {
            SettingsSectionCard(
                title = "HTTP, Performa & Header",
                icon = Icons.Default.Speed,
                initiallyExpanded = false
            ) {
                SwitchSettingRow(
                    title = "Kompresi GZIP",
                    subtitle = "Kompres otomatis HTML, CSS, JS, JSON, SVG, dan teks",
                    checked = config.gzipEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(gzipEnabled = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "HTTP Range / Resume Download",
                    subtitle = "Aktifkan streaming video/audio seek & resume unduhan (206 Partial)",
                    checked = config.rangeRequestsEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(rangeRequestsEnabled = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "ETag & Cache Validation (304)",
                    subtitle = "Hemat bandwidth jika file belum berubah",
                    checked = config.etagEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(etagEnabled = v) } }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Header Cache-Control",
                    value = config.cacheControlHeader.ifBlank { "(Tidak dikirim)" },
                    subtitle = "Contoh: no-cache, no-store, public, max-age=3600",
                    onClick = { dialog = ActiveDialog.CACHE_CONTROL }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Aktifkan CORS",
                    subtitle = "Izinkan fetch/XHR lintas domain (berguna untuk pengembangan web)",
                    checked = config.corsEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(corsEnabled = v) } }
                )
                if (config.corsEnabled) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = "CORS Allow-Origin",
                        value = config.corsAllowOrigin,
                        onClick = { dialog = ActiveDialog.CORS_ORIGIN }
                    )
                    SettingDivider()
                    ClickableSettingRow(
                        title = "CORS Allow-Methods",
                        value = config.corsAllowMethods,
                        onClick = { dialog = ActiveDialog.CORS_METHODS }
                    )
                    SettingDivider()
                    ClickableSettingRow(
                        title = "CORS Allow-Headers",
                        value = config.corsAllowHeaders,
                        onClick = { dialog = ActiveDialog.CORS_HEADERS }
                    )
                }
                SettingDivider()
                ClickableSettingRow(
                    title = "Custom Response Headers",
                    value = if (config.customHeaders.isEmpty()) "0 header kustom" else "${config.customHeaders.size} header aktif",
                    subtitle = "Tambahkan header HTTP bebas ke setiap respons",
                    onClick = { dialog = ActiveDialog.CUSTOM_HEADERS }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Custom MIME Types",
                    value = if (config.customMimeTypes.isEmpty()) "Bawaan lengkap (50+ ekstensi)" else "${config.customMimeTypes.size} override aktif",
                    subtitle = "Atur tipe konten khusus untuk ekstensi tertentu",
                    onClick = { dialog = ActiveDialog.CUSTOM_MIME_TYPES }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Header Server",
                    value = config.serverHeaderValue.ifBlank { "(Disembunyikan)" },
                    onClick = { dialog = ActiveDialog.SERVER_HEADER }
                )
            }
        }

        // 6. Tampilan Browser (Simpel)
        item {
            SettingsSectionCard(
                title = "Tampilan Browser (Simpel)",
                icon = Icons.Default.Language,
                initiallyExpanded = false
            ) {
                ClickableSettingRow(
                    title = "Judul Halaman Browser",
                    value = config.browserTitle,
                    onClick = { dialog = ActiveDialog.BROWSER_TITLE }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Tema Tampilan Browser",
                    value = when (config.browserTheme) {
                        BrowserTheme.AUTO -> "Otomatis (Ikuti Browser/OS)"
                        BrowserTheme.LIGHT -> "Terang (Light)"
                        BrowserTheme.DARK -> "Gelap (Dark)"
                    },
                    onClick = { dialog = ActiveDialog.BROWSER_THEME }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Urutan Default Berkas",
                    value = when (config.browserSortBy) {
                        BrowserSortBy.NAME_ASC -> "Nama (A – Z)"
                        BrowserSortBy.NAME_DESC -> "Nama (Z – A)"
                        BrowserSortBy.SIZE_DESC -> "Ukuran Terbesar"
                        BrowserSortBy.MODIFIED_DESC -> "Terakhir Diubah"
                    },
                    onClick = { dialog = ActiveDialog.BROWSER_SORT }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Kotak Filter Pencarian Cepat",
                    subtitle = "Tampilkan kolom pencarian ringan di bagian atas daftar file",
                    checked = config.browserShowSearch,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(browserShowSearch = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = "Tampilkan Footer Minimalis",
                    subtitle = "Tampilkan satu baris info server di bawah daftar file",
                    checked = config.browserShowFooter,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(browserShowFooter = v) } }
                )
            }
        }

        // 7. Log & Pengelolaan Konfigurasi
        item {
            SettingsSectionCard(
                title = "Log & Cadangan Konfigurasi",
                icon = Icons.Default.Backup,
                initiallyExpanded = false
            ) {
                SwitchSettingRow(
                    title = "Catat Log Akses HTTP",
                    subtitle = "Rekam setiap permintaan masuk di tab Log",
                    checked = config.loggingEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(loggingEnabled = v) } }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Batas Maksimal Baris Log",
                    value = "${config.maxLogEntries} baris",
                    onClick = { dialog = ActiveDialog.MAX_LOG_ENTRIES }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Export Konfigurasi (Salin JSON)",
                    value = "Salin seluruh pengaturan ke clipboard",
                    onClick = {
                        val exported = onExportJson()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("LiteServe Config", exported))
                        Toast.makeText(context, "Konfigurasi JSON disalin ke clipboard", Toast.LENGTH_SHORT).show()
                    }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Import Konfigurasi (Tempel JSON)",
                    value = "Muat ulang pengaturan dari JSON",
                    onClick = { dialog = ActiveDialog.IMPORT_JSON }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = "Reset ke Pengaturan Default",
                    value = "Kembalikan semua pengaturan ke awal",
                    onClick = { dialog = ActiveDialog.RESET_CONFIRM }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    // Dialog Handlers
    when (dialog) {
        ActiveDialog.PORT -> TextInputDialog(
            title = "Port Server",
            initialValue = config.port.toString(),
            label = "Port (1024 - 65535)",
            keyboardType = KeyboardType.Number,
            helperText = "Android tidak mengizinkan port di bawah 1024 tanpa root.",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { raw ->
                val p = raw.trim().toIntOrNull()
                if (p != null && p in 1024..65535) {
                    onUpdateConfig(true) { it.copy(port = p) }
                    dialog = ActiveDialog.NONE
                } else {
                    Toast.makeText(context, "Port harus antara 1024 dan 65535", Toast.LENGTH_SHORT).show()
                }
            }
        )

        ActiveDialog.BIND_MODE -> SingleChoiceDialog(
            title = "Alamat Bind (Interface)",
            options = listOf(
                BindMode.ALL_INTERFACES to "Semua Jaringan (0.0.0.0)",
                BindMode.WIFI_ONLY to "Hanya Wi-Fi / LAN",
                BindMode.LOCALHOST to "Hanya Localhost (127.0.0.1)",
                BindMode.CUSTOM to "Alamat IP Kustom"
            ),
            selected = config.bindMode,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSelect = { mode -> onUpdateConfig(true) { it.copy(bindMode = mode) } }
        )

        ActiveDialog.CUSTOM_BIND_IP -> TextInputDialog(
            title = "IP Bind Kustom",
            initialValue = config.customBindAddress,
            label = "Alamat IPv4",
            hint = "0.0.0.0",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(true) { it.copy(customBindAddress = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.MAX_CONNECTIONS -> TextInputDialog(
            title = "Batas Koneksi Maksimal",
            initialValue = config.maxConnections.toString(),
            label = "Jumlah koneksi (1 - 256)",
            keyboardType = KeyboardType.Number,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { raw ->
                raw.trim().toIntOrNull()?.let { n ->
                    onUpdateConfig(true) { it.copy(maxConnections = n) }
                }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.SOCKET_TIMEOUT -> TextInputDialog(
            title = "Timeout Koneksi",
            initialValue = config.socketTimeoutSeconds.toString(),
            label = "Detik (5 - 300)",
            keyboardType = KeyboardType.Number,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { raw ->
                raw.trim().toIntOrNull()?.let { n ->
                    onUpdateConfig(false) { it.copy(socketTimeoutSeconds = n) }
                }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.STORAGE_MODE -> SingleChoiceDialog(
            title = "Mode Penyimpanan Root",
            options = listOf(
                StorageMode.APP_DEFAULT to "Folder Bawaan Aplikasi (www)",
                StorageMode.SAF_TREE to "Folder Pilihan HP (SAF)",
                StorageMode.DIRECT_PATH to "Path Langsung (Direct Filesystem)"
            ),
            selected = config.storageMode,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSelect = { mode ->
                if (mode == StorageMode.SAF_TREE && config.safTreeUri.isBlank()) {
                    onPickSafFolder()
                } else {
                    onUpdateConfig(true) { it.copy(storageMode = mode) }
                }
            }
        )

        ActiveDialog.DIRECT_PATH -> TextInputDialog(
            title = "Path Direktori Langsung",
            initialValue = config.directPath.ifBlank { "/storage/emulated/0/Download" },
            label = "Path absolut",
            helperText = "Contoh: /storage/emulated/0/Download. Pastikan izin Akses Semua File aktif.",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { path ->
                onUpdateConfig(true) { it.copy(directPath = path.trim(), storageMode = StorageMode.DIRECT_PATH) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.INDEX_FILES -> TextInputDialog(
            title = "Daftar File Index",
            initialValue = config.indexFiles.joinToString(", "),
            label = "Nama file (pisahkan koma)",
            hint = "index.html, index.htm",
            helperText = "Kosongkan agar folder selalu menampilkan tampilan daftar file simpel.",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { raw ->
                val list = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                onUpdateConfig(false) { it.copy(indexFiles = list) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.SPA_FALLBACK_FILE -> TextInputDialog(
            title = "File Fallback SPA",
            initialValue = config.spaFallbackFile,
            label = "Path relatif dari root",
            hint = "index.html",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(spaFallbackFile = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.MAX_UPLOAD_MB -> TextInputDialog(
            title = "Batas Ukuran Upload (MB)",
            initialValue = config.maxUploadSizeMb.toString(),
            label = "Megabyte (0 = tanpa batas)",
            keyboardType = KeyboardType.Number,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { raw ->
                raw.trim().toIntOrNull()?.let { n ->
                    onUpdateConfig(false) { it.copy(maxUploadSizeMb = n) }
                }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.BASIC_AUTH_USER -> TextInputDialog(
            title = "Username Basic Auth",
            initialValue = config.basicAuthUsername,
            label = "Username",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(basicAuthUsername = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.BASIC_AUTH_PASS -> TextInputDialog(
            title = "Password Basic Auth",
            initialValue = config.basicAuthPassword,
            label = "Password",
            isPassword = true,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(basicAuthPassword = v) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.BASIC_AUTH_REALM -> TextInputDialog(
            title = "Realm Basic Auth",
            initialValue = config.basicAuthRealm,
            label = "Realm",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(basicAuthRealm = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.IP_FILTER_MODE -> SingleChoiceDialog(
            title = "Mode Filter IP",
            options = listOf(
                IpFilterMode.ALLOW_ALL to "Izinkan Semua IP",
                IpFilterMode.WHITELIST to "Whitelist (Hanya IP Terdaftar)",
                IpFilterMode.BLACKLIST to "Blacklist (Blokir IP Terdaftar)"
            ),
            selected = config.ipFilterMode,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSelect = { m -> onUpdateConfig(false) { it.copy(ipFilterMode = m) } }
        )

        ActiveDialog.IP_FILTER_RULES -> StringListEditorDialog(
            title = "Daftar Aturan IP",
            helperText = "Masukkan IP tunggal (192.168.1.5), wildcard (192.168.1.*), atau CIDR (192.168.1.0/24).",
            placeholder = "192.168.1.*",
            items = config.ipFilterRules,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSave = { rules ->
                onUpdateConfig(false) { it.copy(ipFilterRules = rules) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CACHE_CONTROL -> TextInputDialog(
            title = "Header Cache-Control",
            initialValue = config.cacheControlHeader,
            label = "Nilai Cache-Control",
            hint = "no-cache",
            helperText = "Contoh umum: no-cache, no-store, public, max-age=3600, public, max-age=86400",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(cacheControlHeader = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CORS_ORIGIN -> TextInputDialog(
            title = "CORS Allow-Origin",
            initialValue = config.corsAllowOrigin,
            label = "Origin (* atau https://domain.com)",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(corsAllowOrigin = v.trim().ifEmpty { "*" }) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CORS_METHODS -> TextInputDialog(
            title = "CORS Allow-Methods",
            initialValue = config.corsAllowMethods,
            label = "Methods",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(corsAllowMethods = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CORS_HEADERS -> TextInputDialog(
            title = "CORS Allow-Headers",
            initialValue = config.corsAllowHeaders,
            label = "Headers",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(corsAllowHeaders = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CUSTOM_HEADERS -> KeyValueMapEditorDialog(
            title = "Custom HTTP Headers",
            keyLabel = "Nama Header (mis. X-Custom-App)",
            valueLabel = "Nilai Header",
            helperText = "Header ini akan dikirim di setiap respons HTTP server.",
            entries = config.customHeaders,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSave = { map ->
                onUpdateConfig(false) { it.copy(customHeaders = map) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CUSTOM_MIME_TYPES -> KeyValueMapEditorDialog(
            title = "Custom MIME Types",
            keyLabel = "Ekstensi (mis. apk atau .dat)",
            valueLabel = "MIME Type (mis. application/octet-stream)",
            helperText = "Override atau tambahkan MIME type untuk ekstensi berkas tertentu.",
            entries = config.customMimeTypes,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSave = { map ->
                onUpdateConfig(false) { it.copy(customMimeTypes = map) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.SERVER_HEADER -> TextInputDialog(
            title = "Header Server",
            initialValue = config.serverHeaderValue,
            label = "Nilai header Server",
            helperText = "Kosongkan untuk menyembunyikan header Server.",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(serverHeaderValue = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.BROWSER_TITLE -> TextInputDialog(
            title = "Judul Halaman Browser",
            initialValue = config.browserTitle,
            label = "Judul",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(browserTitle = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.BROWSER_THEME -> SingleChoiceDialog(
            title = "Tema Tampilan Browser",
            options = listOf(
                BrowserTheme.AUTO to "Otomatis (Ikuti Sistem)",
                BrowserTheme.LIGHT to "Terang (Light)",
                BrowserTheme.DARK to "Gelap (Dark)"
            ),
            selected = config.browserTheme,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSelect = { t -> onUpdateConfig(false) { it.copy(browserTheme = t) } }
        )

        ActiveDialog.BROWSER_SORT -> SingleChoiceDialog(
            title = "Urutan Default Berkas",
            options = listOf(
                BrowserSortBy.NAME_ASC to "Nama (A – Z)",
                BrowserSortBy.NAME_DESC to "Nama (Z – A)",
                BrowserSortBy.SIZE_DESC to "Ukuran Terbesar",
                BrowserSortBy.MODIFIED_DESC to "Terakhir Diubah"
            ),
            selected = config.browserSortBy,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSelect = { s -> onUpdateConfig(false) { it.copy(browserSortBy = s) } }
        )

        ActiveDialog.MAX_LOG_ENTRIES -> TextInputDialog(
            title = "Batas Maksimal Baris Log",
            initialValue = config.maxLogEntries.toString(),
            label = "Jumlah baris (50 - 5000)",
            keyboardType = KeyboardType.Number,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { raw ->
                raw.trim().toIntOrNull()?.let { n ->
                    onUpdateConfig(false) { it.copy(maxLogEntries = n) }
                }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.IMPORT_JSON -> TextInputDialog(
            title = "Import Konfigurasi JSON",
            initialValue = "",
            label = "Tempel JSON di sini",
            singleLine = false,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { raw ->
                val res = onImportJson(raw)
                if (res.isSuccess) {
                    Toast.makeText(context, "Konfigurasi berhasil diimpor", Toast.LENGTH_SHORT).show()
                    dialog = ActiveDialog.NONE
                } else {
                    Toast.makeText(context, "JSON tidak valid: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                }
            }
        )

        ActiveDialog.RESET_CONFIRM -> AlertDialog(
            onDismissRequest = { dialog = ActiveDialog.NONE },
            title = { Text("Reset Pengaturan?") },
            text = { Text("Semua pengaturan server akan dikembalikan ke nilai bawaan.") },
            confirmButton = {
                TextButton(onClick = {
                    onResetConfig()
                    Toast.makeText(context, "Pengaturan direset", Toast.LENGTH_SHORT).show()
                    dialog = ActiveDialog.NONE
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { dialog = ActiveDialog.NONE }) { Text("Batal") }
            }
        )

        ActiveDialog.NONE -> Unit
    }
}
