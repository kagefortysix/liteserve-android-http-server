package com.liteserve.http

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liteserve.http.data.ServerRuntimeStore
import com.liteserve.http.i18n.LocalStrings
import com.liteserve.http.i18n.StringsRegistry
import com.liteserve.http.model.StorageMode
import com.liteserve.http.service.HttpServerService
import com.liteserve.http.ui.screens.DashboardScreen
import com.liteserve.http.ui.screens.FilesScreen
import com.liteserve.http.ui.screens.LogsScreen
import com.liteserve.http.ui.screens.SettingsScreen
import com.liteserve.http.ui.theme.LiteServeTheme
import java.util.Locale

private enum class MainTab(val icon: ImageVector) {
    DASHBOARD(Icons.Default.Dashboard),
    SETTINGS(Icons.Default.Tune),
    LOGS(Icons.AutoMirrored.Filled.ReceiptLong),
    FILES(Icons.Default.Folder)
}

class MainActivity : ComponentActivity() {

    private val repo by lazy { LiteServeApp.instance.configRepository }
    private val needsRestartState = mutableStateOf(false)

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Server still works even if notification permission denied */ }

    private val safTreeLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching {
                contentResolver.takePersistableUriPermission(uri, flags)
            }
            val displayName = DocumentFile.fromTreeUri(this, uri)?.name
                ?: uri.lastPathSegment
                ?: "Selected Folder"
            repo.update {
                it.copy(
                    storageMode = StorageMode.SAF_TREE,
                    safTreeUri = uri.toString(),
                    safDisplayName = displayName
                )
            }
            val s = StringsRegistry.resolve(repo.config.value.appLanguage)
            if (ServerRuntimeStore.stats.value.isRunning) {
                needsRestartState.value = true
                Toast.makeText(this, "$displayName — ${s.folderSelectedRestart}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "${s.summaryRoot}: $displayName", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (repo.config.value.autoStartOnAppLaunch && !ServerRuntimeStore.stats.value.isRunning) {
            HttpServerService.start(this)
        }

        setContent {
            LiteServeTheme {
                MainRoot(
                    needsRestart = needsRestartState.value,
                    onMarkNeedsRestart = { needsRestartState.value = it },
                    onPickSafFolder = { safTreeLauncher.launch(null) },
                    onRequestAllFilesAccess = { openAllFilesAccessSettings() }
                )
            }
        }
    }

    private fun openAllFilesAccessSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }.onFailure {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun MainRoot(
        needsRestart: Boolean,
        onMarkNeedsRestart: (Boolean) -> Unit,
        onPickSafFolder: () -> Unit,
        onRequestAllFilesAccess: () -> Unit
    ) {
        val config by repo.config.collectAsStateWithLifecycle()
        val stats by ServerRuntimeStore.stats.collectAsStateWithLifecycle()
        val logs by ServerRuntimeStore.logs.collectAsStateWithLifecycle()
        val logsPaused by ServerRuntimeStore.logsPaused.collectAsStateWithLifecycle()

        val systemLocale = Locale.getDefault()
        val strings = remember(config.appLanguage, systemLocale) {
            StringsRegistry.resolve(config.appLanguage, systemLocale)
        }

        var selectedTab by remember { mutableStateOf(MainTab.DASHBOARD) }
        val rootLabel = remember(config.storageMode, config.safDisplayName, config.directPath, strings) {
            repo.activeRootLabel(config, strings)
        }

        CompositionLocalProvider(LocalStrings provides strings) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = when (selectedTab) {
                                    MainTab.DASHBOARD -> "LiteServe"
                                    MainTab.SETTINGS -> strings.titleSettings
                                    MainTab.LOGS -> "${strings.titleLogsPrefix} (${logs.size})"
                                    MainTab.FILES -> strings.titleFiles
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                },
                bottomBar = {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val label = when (tab) {
                                MainTab.DASHBOARD -> strings.tabDashboard
                                MainTab.SETTINGS -> strings.tabSettings
                                MainTab.LOGS -> strings.tabLogs
                                MainTab.FILES -> strings.tabFiles
                            }
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (selectedTab) {
                        MainTab.DASHBOARD -> DashboardScreen(
                            config = config,
                            stats = stats,
                            rootLabel = rootLabel,
                            onStartServer = {
                                onMarkNeedsRestart(false)
                                HttpServerService.start(this@MainActivity)
                            },
                            onStopServer = {
                                onMarkNeedsRestart(false)
                                HttpServerService.stop(this@MainActivity)
                            },
                            onRestartServer = {
                                onMarkNeedsRestart(false)
                                HttpServerService.restart(this@MainActivity)
                            },
                            onPickSafFolder = onPickSafFolder,
                            onOpenSettings = { selectedTab = MainTab.SETTINGS }
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            config = config,
                            isServerRunning = stats.isRunning,
                            needsRestart = needsRestart,
                            rootLabel = rootLabel,
                            onUpdateConfig = { requiresRestart, transform ->
                                repo.update(transform)
                                if (requiresRestart && stats.isRunning) {
                                    onMarkNeedsRestart(true)
                                }
                            },
                            onRestartServer = {
                                onMarkNeedsRestart(false)
                                HttpServerService.restart(this@MainActivity)
                            },
                            onPickSafFolder = onPickSafFolder,
                            onRequestAllFilesAccess = onRequestAllFilesAccess,
                            onExportJson = { repo.exportJson() },
                            onImportJson = { raw ->
                                val res = repo.importJson(raw)
                                if (res.isSuccess && stats.isRunning) {
                                    onMarkNeedsRestart(true)
                                }
                                res
                            },
                            onResetConfig = {
                                repo.resetToDefault()
                                if (stats.isRunning) {
                                    onMarkNeedsRestart(true)
                                }
                            }
                        )

                        MainTab.LOGS -> LogsScreen(
                            logs = logs,
                            isPaused = logsPaused,
                            loggingEnabled = config.loggingEnabled,
                            onTogglePause = { ServerRuntimeStore.toggleLogsPaused() },
                            onClearLogs = { ServerRuntimeStore.clearLogs() }
                        )

                        MainTab.FILES -> FilesScreen(
                            config = config,
                            rootLabel = rootLabel,
                            fileSystemProvider = { repo.createActiveFileSystem(config) },
                            onPickSafFolder = onPickSafFolder
                        )
                    }
                }
            }
        }
    }
}
