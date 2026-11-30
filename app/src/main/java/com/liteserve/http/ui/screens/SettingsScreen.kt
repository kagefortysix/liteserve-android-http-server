package com.liteserve.http.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Translate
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
import com.liteserve.http.AppMetadata
import com.liteserve.http.BuildConfig
import com.liteserve.http.i18n.LocalStrings
import com.liteserve.http.i18n.StringsRegistry
import com.liteserve.http.model.AppLanguage
import com.liteserve.http.model.AppThemeMode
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
import java.util.Locale

private enum class ActiveDialog {
    NONE,
    APP_LANGUAGE,
    APP_THEME,
    PORT,
    BIND_MODE,
    CUSTOM_BIND_IP,
    MAX_CONNECTIONS,
    SOCKET_TIMEOUT,
    STORAGE_MODE,
    DIRECT_PATH,
    INDEX_FILES,
    SPA_FALLBACK_FILE,
    MAX_ZIP_MB,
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
    onResetConfig: () -> Unit,
    onCheckForUpdates: () -> Unit
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    var dialog by remember { mutableStateOf(ActiveDialog.NONE) }
    var expandedSections by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun toggleSection(id: String) {
        expandedSections = if (expandedSections.contains(id)) {
            expandedSections - id
        } else {
            expandedSections + id
        }
    }

    val hasAllFilesPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else true

    val detectedLang = remember { StringsRegistry.fromLocale(Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isServerRunning && needsRestart) {
            item(key = "restart_banner") {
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
                                text = s.restartRequiredTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = s.restartRequiredBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = onRestartServer) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(s.restart)
                        }
                    }
                }
            }
        }

        // 0. Language & General
        item(key = "sec_general") {
            SettingsSectionCard(
                title = s.secGeneral,
                icon = Icons.Default.Translate,
                expanded = expandedSections.contains("general"),
                onToggle = { toggleSection("general") }
            ) {
                ClickableSettingRow(
                    title = s.setLanguage,
                    value = if (config.appLanguage == AppLanguage.SYSTEM) {
                        "${s.systemDefault} (${detectedLang.nativeName})"
                    } else {
                        config.appLanguage.nativeName
                    },
                    subtitle = s.setLanguageSub,
                    onClick = { dialog = ActiveDialog.APP_LANGUAGE }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setAppTheme,
                    value = when (config.appTheme) {
                        AppThemeMode.AUTO -> s.themeAuto
                        AppThemeMode.LIGHT -> s.themeLight
                        AppThemeMode.DARK -> s.themeDark
                    },
                    subtitle = s.setAppThemeSub,
                    onClick = { dialog = ActiveDialog.APP_THEME }
                )
            }
        }

        // 1. Network & Server
        item(key = "sec_network") {
            SettingsSectionCard(
                title = s.secNetwork,
                icon = Icons.Default.Router,
                expanded = expandedSections.contains("network"),
                onToggle = { toggleSection("network") }
            ) {
                ClickableSettingRow(
                    title = s.setPort,
                    value = config.port.toString(),
                    subtitle = s.setPortSub,
                    onClick = { dialog = ActiveDialog.PORT }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setBindMode,
                    value = when (config.bindMode) {
                        BindMode.ALL_INTERFACES -> s.bindAll
                        BindMode.WIFI_ONLY -> s.bindWifi
                        BindMode.LOCALHOST -> s.bindLocalhost
                        BindMode.CUSTOM -> "${s.bindCustom} (${config.customBindAddress})"
                    },
                    onClick = { dialog = ActiveDialog.BIND_MODE }
                )
                if (config.bindMode == BindMode.CUSTOM) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.setCustomBindIp,
                        value = config.customBindAddress,
                        onClick = { dialog = ActiveDialog.CUSTOM_BIND_IP }
                    )
                }
                SettingDivider()
                ClickableSettingRow(
                    title = s.setMaxConn,
                    value = "${config.maxConnections} ${s.connSuffix}",
                    onClick = { dialog = ActiveDialog.MAX_CONNECTIONS }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setSocketTimeout,
                    value = "${config.socketTimeoutSeconds} ${s.secSuffix}",
                    onClick = { dialog = ActiveDialog.SOCKET_TIMEOUT }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setKeepAlive,
                    subtitle = s.setKeepAliveSub,
                    checked = config.keepAliveEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(keepAliveEnabled = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setWakeLock,
                    subtitle = s.setWakeLockSub,
                    checked = config.keepWakeLock,
                    onCheckedChange = { v -> onUpdateConfig(true) { it.copy(keepWakeLock = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setBootStart,
                    subtitle = s.setBootStartSub,
                    checked = config.autoStartOnBoot,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(autoStartOnBoot = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setLaunchStart,
                    subtitle = s.setLaunchStartSub,
                    checked = config.autoStartOnAppLaunch,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(autoStartOnAppLaunch = v) } }
                )
            }
        }

        // 2. Root Folder & Routing
        item(key = "sec_storage") {
            SettingsSectionCard(
                title = s.secStorage,
                icon = Icons.Default.Folder,
                expanded = expandedSections.contains("storage"),
                onToggle = { toggleSection("storage") }
            ) {
                ClickableSettingRow(
                    title = s.setStorageMode,
                    value = when (config.storageMode) {
                        StorageMode.APP_DEFAULT -> s.storageAppDefault
                        StorageMode.SAF_TREE -> s.storageSaf
                        StorageMode.DIRECT_PATH -> s.storageDirect
                    },
                    subtitle = "${s.activePrefix}: $rootLabel",
                    onClick = { dialog = ActiveDialog.STORAGE_MODE }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setPickSaf,
                    value = config.safDisplayName.ifBlank { s.tapToPickFolder },
                    subtitle = s.setPickSafSub,
                    onClick = onPickSafFolder
                )
                if (config.storageMode == StorageMode.DIRECT_PATH) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.setDirectPath,
                        value = config.directPath.ifBlank { "/storage/emulated/0/Download" },
                        onClick = { dialog = ActiveDialog.DIRECT_PATH }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        SettingDivider()
                        ClickableSettingRow(
                            title = s.setAllFilesPerm,
                            value = if (hasAllFilesPermission) s.permGranted else s.permNotGranted,
                            subtitle = s.setAllFilesPermSub,
                            onClick = onRequestAllFilesAccess
                        )
                    }
                }
                SettingDivider()
                ClickableSettingRow(
                    title = s.setIndexFiles,
                    value = if (config.indexFiles.isEmpty()) s.indexEmptyLabel else config.indexFiles.joinToString(", "),
                    subtitle = s.setIndexFilesSub,
                    onClick = { dialog = ActiveDialog.INDEX_FILES }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setDirListing,
                    subtitle = s.setDirListingSub,
                    checked = config.directoryListingEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(directoryListingEnabled = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setShowHidden,
                    subtitle = s.setShowHiddenSub,
                    checked = config.showHiddenFiles,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(showHiddenFiles = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setSpaFallback,
                    subtitle = s.setSpaFallbackSub,
                    checked = config.spaFallbackEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(spaFallbackEnabled = v) } }
                )
                if (config.spaFallbackEnabled) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.setSpaFile,
                        value = config.spaFallbackFile,
                        onClick = { dialog = ActiveDialog.SPA_FALLBACK_FILE }
                    )
                }
            }
        }

        // 3. File Operations & ZIP
        item(key = "sec_write_ops") {
            SettingsSectionCard(
                title = s.secWriteOps,
                icon = Icons.Default.CloudUpload,
                expanded = expandedSections.contains("write_ops"),
                onToggle = { toggleSection("write_ops") }
            ) {
                SwitchSettingRow(
                    title = s.setAllowZip,
                    subtitle = s.setAllowZipSub,
                    checked = config.allowZipDownload,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(allowZipDownload = v) } }
                )
                if (config.allowZipDownload) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.setMaxZipMb,
                        value = if (config.maxZipSizeMb <= 0) s.unlimited else "${config.maxZipSizeMb} MB",
                        subtitle = s.setMaxZipMbSub,
                        onClick = { dialog = ActiveDialog.MAX_ZIP_MB }
                    )
                }
                SettingDivider()
                SwitchSettingRow(
                    title = s.setReadOnly,
                    subtitle = s.setReadOnlySub,
                    checked = config.readOnlyMode,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(readOnlyMode = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setAllowUpload,
                    subtitle = s.setAllowUploadSub,
                    checked = config.allowUpload,
                    enabled = !config.readOnlyMode,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(allowUpload = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setAllowMkdir,
                    subtitle = s.setAllowMkdirSub,
                    checked = config.allowCreateFolder,
                    enabled = !config.readOnlyMode,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(allowCreateFolder = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setAllowDelete,
                    subtitle = s.setAllowDeleteSub,
                    checked = config.allowDelete,
                    enabled = !config.readOnlyMode,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(allowDelete = v) } }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setMaxUploadMb,
                    value = if (config.maxUploadSizeMb <= 0) s.unlimited else "${config.maxUploadSizeMb} MB",
                    subtitle = s.setMaxUploadMbSub,
                    enabled = !config.readOnlyMode,
                    onClick = { dialog = ActiveDialog.MAX_UPLOAD_MB }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setOverwriteUpload,
                    subtitle = s.setOverwriteUploadSub,
                    checked = config.overwriteOnUpload,
                    enabled = !config.readOnlyMode,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(overwriteOnUpload = v) } }
                )
            }
        }

        // 4. Security & Access Control
        item(key = "sec_security") {
            SettingsSectionCard(
                title = s.secSecurity,
                icon = Icons.Default.Security,
                expanded = expandedSections.contains("security"),
                onToggle = { toggleSection("security") }
            ) {
                SwitchSettingRow(
                    title = s.setBasicAuth,
                    subtitle = s.setBasicAuthSub,
                    checked = config.basicAuthEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(basicAuthEnabled = v) } }
                )
                if (config.basicAuthEnabled) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.setUsername,
                        value = config.basicAuthUsername,
                        onClick = { dialog = ActiveDialog.BASIC_AUTH_USER }
                    )
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.setPassword,
                        value = if (config.basicAuthPassword.isEmpty()) s.passwordEmptyWarn else "••••••••",
                        onClick = { dialog = ActiveDialog.BASIC_AUTH_PASS }
                    )
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.setRealm,
                        value = config.basicAuthRealm,
                        onClick = { dialog = ActiveDialog.BASIC_AUTH_REALM }
                    )
                }
                SettingDivider()
                ClickableSettingRow(
                    title = s.setIpFilterMode,
                    value = when (config.ipFilterMode) {
                        IpFilterMode.ALLOW_ALL -> s.ipAllowAll
                        IpFilterMode.WHITELIST -> s.ipWhitelist
                        IpFilterMode.BLACKLIST -> s.ipBlacklist
                    },
                    onClick = { dialog = ActiveDialog.IP_FILTER_MODE }
                )
                if (config.ipFilterMode != IpFilterMode.ALLOW_ALL) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.setIpRules,
                        value = if (config.ipFilterRules.isEmpty()) s.noRulesYet else config.ipFilterRules.joinToString(", "),
                        subtitle = s.setIpRulesSub,
                        onClick = { dialog = ActiveDialog.IP_FILTER_RULES }
                    )
                }
                SettingDivider()
                SwitchSettingRow(
                    title = s.setSecurityHeaders,
                    subtitle = s.setSecurityHeadersSub,
                    checked = config.securityHeadersEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(securityHeadersEnabled = v) } }
                )
            }
        }

        // 5. HTTP, Performance & Headers
        item(key = "sec_http") {
            SettingsSectionCard(
                title = s.secHttp,
                icon = Icons.Default.Speed,
                expanded = expandedSections.contains("http"),
                onToggle = { toggleSection("http") }
            ) {
                SwitchSettingRow(
                    title = s.setGzip,
                    subtitle = s.setGzipSub,
                    checked = config.gzipEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(gzipEnabled = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setRange,
                    subtitle = s.setRangeSub,
                    checked = config.rangeRequestsEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(rangeRequestsEnabled = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setEtag,
                    subtitle = s.setEtagSub,
                    checked = config.etagEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(etagEnabled = v) } }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setCacheControl,
                    value = config.cacheControlHeader.ifBlank { s.notSent },
                    subtitle = s.setCacheControlSub,
                    onClick = { dialog = ActiveDialog.CACHE_CONTROL }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setCors,
                    subtitle = s.setCorsSub,
                    checked = config.corsEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(corsEnabled = v) } }
                )
                if (config.corsEnabled) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.setCorsOrigin,
                        value = config.corsAllowOrigin,
                        onClick = { dialog = ActiveDialog.CORS_ORIGIN }
                    )
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.setCorsMethods,
                        value = config.corsAllowMethods,
                        onClick = { dialog = ActiveDialog.CORS_METHODS }
                    )
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.setCorsHeaders,
                        value = config.corsAllowHeaders,
                        onClick = { dialog = ActiveDialog.CORS_HEADERS }
                    )
                }
                SettingDivider()
                ClickableSettingRow(
                    title = s.setCustomHeaders,
                    value = if (config.customHeaders.isEmpty()) s.customHeadersZero else "${config.customHeaders.size} ${s.customHeadersCountSuffix}",
                    subtitle = s.setCustomHeadersSub,
                    onClick = { dialog = ActiveDialog.CUSTOM_HEADERS }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setCustomMime,
                    value = if (config.customMimeTypes.isEmpty()) s.customMimeDefault else "${config.customMimeTypes.size} ${s.customMimeCountSuffix}",
                    subtitle = s.setCustomMimeSub,
                    onClick = { dialog = ActiveDialog.CUSTOM_MIME_TYPES }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setServerHeader,
                    value = config.serverHeaderValue.ifBlank { s.hiddenLabel },
                    onClick = { dialog = ActiveDialog.SERVER_HEADER }
                )
            }
        }

        // 6. Minimalist Browser UI
        item(key = "sec_browser_ui") {
            SettingsSectionCard(
                title = s.secBrowserUi,
                icon = Icons.Default.Language,
                expanded = expandedSections.contains("browser_ui"),
                onToggle = { toggleSection("browser_ui") }
            ) {
                ClickableSettingRow(
                    title = s.setBrowserTitle,
                    value = config.browserTitle,
                    onClick = { dialog = ActiveDialog.BROWSER_TITLE }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setBrowserTheme,
                    value = when (config.browserTheme) {
                        BrowserTheme.AUTO -> s.themeAuto
                        BrowserTheme.LIGHT -> s.themeLight
                        BrowserTheme.DARK -> s.themeDark
                    },
                    onClick = { dialog = ActiveDialog.BROWSER_THEME }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setBrowserSort,
                    value = when (config.browserSortBy) {
                        BrowserSortBy.NAME_ASC -> s.sortNameAsc
                        BrowserSortBy.NAME_DESC -> s.sortNameDesc
                        BrowserSortBy.SIZE_DESC -> s.sortSizeDesc
                        BrowserSortBy.MODIFIED_DESC -> s.sortModDesc
                    },
                    onClick = { dialog = ActiveDialog.BROWSER_SORT }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setBrowserSearch,
                    subtitle = s.setBrowserSearchSub,
                    checked = config.browserShowSearch,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(browserShowSearch = v) } }
                )
                SettingDivider()
                SwitchSettingRow(
                    title = s.setBrowserFooter,
                    subtitle = s.setBrowserFooterSub,
                    checked = config.browserShowFooter,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(browserShowFooter = v) } }
                )
            }
        }

        // 7. Logs & Config Backup
        item(key = "sec_logs_backup") {
            SettingsSectionCard(
                title = s.secLogsBackup,
                icon = Icons.Default.Backup,
                expanded = expandedSections.contains("logs_backup"),
                onToggle = { toggleSection("logs_backup") }
            ) {
                SwitchSettingRow(
                    title = s.setEnableLogs,
                    subtitle = s.setEnableLogsSub,
                    checked = config.loggingEnabled,
                    onCheckedChange = { v -> onUpdateConfig(false) { it.copy(loggingEnabled = v) } }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setMaxLogEntries,
                    value = "${config.maxLogEntries} ${s.entriesSuffix}",
                    onClick = { dialog = ActiveDialog.MAX_LOG_ENTRIES }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setExportJson,
                    value = s.setExportJsonSub,
                    onClick = {
                        val exported = onExportJson()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("LiteServe Config", exported))
                        Toast.makeText(context, s.configCopied, Toast.LENGTH_SHORT).show()
                    }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setImportJson,
                    value = s.setImportJsonSub,
                    onClick = { dialog = ActiveDialog.IMPORT_JSON }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.setResetConfig,
                    value = s.setResetConfigSub,
                    onClick = { dialog = ActiveDialog.RESET_CONFIRM }
                )
            }
        }

        // 8. About & Developer
        item(key = "sec_about") {
            SettingsSectionCard(
                title = s.secAbout,
                icon = Icons.Default.Info,
                expanded = expandedSections.contains("about"),
                onToggle = { toggleSection("about") }
            ) {
                ClickableSettingRow(
                    title = s.aboutVersion,
                    value = "${AppMetadata.APP_NAME} v${AppMetadata.VERSION_NAME} (build ${AppMetadata.VERSION_CODE})",
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Version", "${AppMetadata.APP_NAME} v${AppMetadata.VERSION_NAME}"))
                        Toast.makeText(context, "${AppMetadata.APP_NAME} v${AppMetadata.VERSION_NAME}", Toast.LENGTH_SHORT).show()
                    }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.aboutDeveloper,
                    value = AppMetadata.DEVELOPER_NAME,
                    subtitle = AppMetadata.DEVELOPER_URL,
                    onClick = { openExternalUrl(context, AppMetadata.DEVELOPER_URL, s.noBrowserFound) }
                )
                SettingDivider()
                ClickableSettingRow(
                    title = s.aboutSourceCode,
                    value = AppMetadata.REPO_SLUG,
                    subtitle = AppMetadata.REPO_URL,
                    onClick = { openExternalUrl(context, AppMetadata.REPO_URL, s.noBrowserFound) }
                )
                if (BuildConfig.ENABLE_IN_APP_UPDATER) {
                    SettingDivider()
                    ClickableSettingRow(
                        title = s.aboutCheckUpdates,
                        value = s.aboutCheckUpdatesSub,
                        onClick = onCheckForUpdates
                    )
                    SettingDivider()
                    SwitchSettingRow(
                        title = s.aboutAutoUpdate,
                        subtitle = s.aboutAutoUpdateSub,
                        checked = config.autoCheckUpdates,
                        onCheckedChange = { v -> onUpdateConfig(false) { it.copy(autoCheckUpdates = v) } }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    // Dialog Handlers
    when (dialog) {
        ActiveDialog.APP_LANGUAGE -> SingleChoiceDialog(
            title = s.setLanguage,
            options = AppLanguage.entries.map { lang ->
                val label = if (lang == AppLanguage.SYSTEM) {
                    "${s.systemDefault} (${detectedLang.nativeName})"
                } else {
                    lang.nativeName
                }
                lang to label
            },
            selected = config.appLanguage,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSelect = { lang -> onUpdateConfig(false) { it.copy(appLanguage = lang) } }
        )

        ActiveDialog.APP_THEME -> SingleChoiceDialog(
            title = s.setAppTheme,
            options = listOf(
                AppThemeMode.AUTO to s.themeAuto,
                AppThemeMode.LIGHT to s.themeLight,
                AppThemeMode.DARK to s.themeDark
            ),
            selected = config.appTheme,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSelect = { mode -> onUpdateConfig(false) { it.copy(appTheme = mode) } }
        )

        ActiveDialog.PORT -> TextInputDialog(
            title = s.setPort,
            initialValue = config.port.toString(),
            label = "Port (1024 - 65535)",
            keyboardType = KeyboardType.Number,
            helperText = s.setPortHelper,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { raw ->
                val p = raw.trim().toIntOrNull()
                if (p != null && p in 1024..65535) {
                    onUpdateConfig(true) { it.copy(port = p) }
                    dialog = ActiveDialog.NONE
                } else {
                    Toast.makeText(context, s.setPortInvalid, Toast.LENGTH_SHORT).show()
                }
            }
        )

        ActiveDialog.BIND_MODE -> SingleChoiceDialog(
            title = s.setBindMode,
            options = listOf(
                BindMode.ALL_INTERFACES to s.bindAll,
                BindMode.WIFI_ONLY to s.bindWifi,
                BindMode.LOCALHOST to s.bindLocalhost,
                BindMode.CUSTOM to s.bindCustom
            ),
            selected = config.bindMode,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSelect = { mode -> onUpdateConfig(true) { it.copy(bindMode = mode) } }
        )

        ActiveDialog.CUSTOM_BIND_IP -> TextInputDialog(
            title = s.setCustomBindIp,
            initialValue = config.customBindAddress,
            label = "IPv4",
            hint = "0.0.0.0",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(true) { it.copy(customBindAddress = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.MAX_CONNECTIONS -> TextInputDialog(
            title = s.setMaxConn,
            initialValue = config.maxConnections.toString(),
            label = "1 - 256",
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
            title = s.setSocketTimeout,
            initialValue = config.socketTimeoutSeconds.toString(),
            label = "5 - 300",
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
            title = s.setStorageMode,
            options = listOf(
                StorageMode.APP_DEFAULT to s.storageAppDefault,
                StorageMode.SAF_TREE to s.storageSaf,
                StorageMode.DIRECT_PATH to s.storageDirect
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
            title = s.setDirectPath,
            initialValue = config.directPath.ifBlank { "/storage/emulated/0/Download" },
            label = "Path",
            helperText = s.setDirectPathHelper,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { path ->
                onUpdateConfig(true) { it.copy(directPath = path.trim(), storageMode = StorageMode.DIRECT_PATH) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.INDEX_FILES -> TextInputDialog(
            title = s.setIndexFiles,
            initialValue = config.indexFiles.joinToString(", "),
            label = "index.html, index.htm",
            hint = "index.html, index.htm",
            helperText = s.setIndexFilesSub,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { raw ->
                val list = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                onUpdateConfig(false) { it.copy(indexFiles = list) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.SPA_FALLBACK_FILE -> TextInputDialog(
            title = s.setSpaFile,
            initialValue = config.spaFallbackFile,
            label = "index.html",
            hint = "index.html",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(spaFallbackFile = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.MAX_ZIP_MB -> TextInputDialog(
            title = s.setMaxZipMb,
            initialValue = config.maxZipSizeMb.toString(),
            label = "MB (0 = ${s.unlimited})",
            keyboardType = KeyboardType.Number,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { raw ->
                raw.trim().toIntOrNull()?.let { n ->
                    onUpdateConfig(false) { it.copy(maxZipSizeMb = n) }
                }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.MAX_UPLOAD_MB -> TextInputDialog(
            title = s.setMaxUploadMb,
            initialValue = config.maxUploadSizeMb.toString(),
            label = "MB (0 = ${s.unlimited})",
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
            title = s.setUsername,
            initialValue = config.basicAuthUsername,
            label = s.setUsername,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(basicAuthUsername = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.BASIC_AUTH_PASS -> TextInputDialog(
            title = s.setPassword,
            initialValue = config.basicAuthPassword,
            label = s.setPassword,
            isPassword = true,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(basicAuthPassword = v) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.BASIC_AUTH_REALM -> TextInputDialog(
            title = s.setRealm,
            initialValue = config.basicAuthRealm,
            label = s.setRealm,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(basicAuthRealm = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.IP_FILTER_MODE -> SingleChoiceDialog(
            title = s.setIpFilterMode,
            options = listOf(
                IpFilterMode.ALLOW_ALL to s.ipAllowAll,
                IpFilterMode.WHITELIST to s.ipWhitelist,
                IpFilterMode.BLACKLIST to s.ipBlacklist
            ),
            selected = config.ipFilterMode,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSelect = { m -> onUpdateConfig(false) { it.copy(ipFilterMode = m) } }
        )

        ActiveDialog.IP_FILTER_RULES -> StringListEditorDialog(
            title = s.setIpRules,
            helperText = s.setIpRulesSub,
            placeholder = "192.168.1.*",
            items = config.ipFilterRules,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSave = { rules ->
                onUpdateConfig(false) { it.copy(ipFilterRules = rules) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CACHE_CONTROL -> TextInputDialog(
            title = s.setCacheControl,
            initialValue = config.cacheControlHeader,
            label = "Cache-Control",
            hint = "no-cache",
            helperText = s.setCacheControlSub,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(cacheControlHeader = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CORS_ORIGIN -> TextInputDialog(
            title = s.setCorsOrigin,
            initialValue = config.corsAllowOrigin,
            label = "Origin",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(corsAllowOrigin = v.trim().ifEmpty { "*" }) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CORS_METHODS -> TextInputDialog(
            title = s.setCorsMethods,
            initialValue = config.corsAllowMethods,
            label = "Methods",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(corsAllowMethods = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CORS_HEADERS -> TextInputDialog(
            title = s.setCorsHeaders,
            initialValue = config.corsAllowHeaders,
            label = "Headers",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(corsAllowHeaders = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CUSTOM_HEADERS -> KeyValueMapEditorDialog(
            title = s.setCustomHeaders,
            keyLabel = s.headerNameLabel,
            valueLabel = s.headerValueLabel,
            helperText = s.setCustomHeadersSub,
            entries = config.customHeaders,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSave = { map ->
                onUpdateConfig(false) { it.copy(customHeaders = map) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.CUSTOM_MIME_TYPES -> KeyValueMapEditorDialog(
            title = s.setCustomMime,
            keyLabel = s.extLabel,
            valueLabel = s.mimeLabel,
            helperText = s.setCustomMimeSub,
            entries = config.customMimeTypes,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSave = { map ->
                onUpdateConfig(false) { it.copy(customMimeTypes = map) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.SERVER_HEADER -> TextInputDialog(
            title = s.setServerHeader,
            initialValue = config.serverHeaderValue,
            label = "Server",
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(serverHeaderValue = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.BROWSER_TITLE -> TextInputDialog(
            title = s.setBrowserTitle,
            initialValue = config.browserTitle,
            label = s.setBrowserTitle,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { v ->
                onUpdateConfig(false) { it.copy(browserTitle = v.trim()) }
                dialog = ActiveDialog.NONE
            }
        )

        ActiveDialog.BROWSER_THEME -> SingleChoiceDialog(
            title = s.setBrowserTheme,
            options = listOf(
                BrowserTheme.AUTO to s.themeAuto,
                BrowserTheme.LIGHT to s.themeLight,
                BrowserTheme.DARK to s.themeDark
            ),
            selected = config.browserTheme,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSelect = { t -> onUpdateConfig(false) { it.copy(browserTheme = t) } }
        )

        ActiveDialog.BROWSER_SORT -> SingleChoiceDialog(
            title = s.setBrowserSort,
            options = listOf(
                BrowserSortBy.NAME_ASC to s.sortNameAsc,
                BrowserSortBy.NAME_DESC to s.sortNameDesc,
                BrowserSortBy.SIZE_DESC to s.sortSizeDesc,
                BrowserSortBy.MODIFIED_DESC to s.sortModDesc
            ),
            selected = config.browserSortBy,
            onDismiss = { dialog = ActiveDialog.NONE },
            onSelect = { sort -> onUpdateConfig(false) { it.copy(browserSortBy = sort) } }
        )

        ActiveDialog.MAX_LOG_ENTRIES -> TextInputDialog(
            title = s.setMaxLogEntries,
            initialValue = config.maxLogEntries.toString(),
            label = "50 - 5000",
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
            title = s.setImportJson,
            initialValue = "",
            label = s.pasteJsonLabel,
            singleLine = false,
            onDismiss = { dialog = ActiveDialog.NONE },
            onConfirm = { raw ->
                val res = onImportJson(raw)
                if (res.isSuccess) {
                    Toast.makeText(context, s.configImported, Toast.LENGTH_SHORT).show()
                    dialog = ActiveDialog.NONE
                } else {
                    Toast.makeText(context, "${s.invalidJsonPrefix}: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                }
            }
        )

        ActiveDialog.RESET_CONFIRM -> AlertDialog(
            onDismissRequest = { dialog = ActiveDialog.NONE },
            title = { Text(s.resetConfirmTitle) },
            text = { Text(s.resetConfirmBody) },
            confirmButton = {
                TextButton(onClick = {
                    onResetConfig()
                    Toast.makeText(context, s.configResetDone, Toast.LENGTH_SHORT).show()
                    dialog = ActiveDialog.NONE
                }) { Text(s.reset) }
            },
            dismissButton = {
                TextButton(onClick = { dialog = ActiveDialog.NONE }) { Text(s.cancel) }
            }
        )

        ActiveDialog.NONE -> Unit
    }
}

private fun openExternalUrl(context: Context, url: String, errMsg: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
    }
}
