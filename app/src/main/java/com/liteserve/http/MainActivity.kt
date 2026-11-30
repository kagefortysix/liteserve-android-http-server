package com.liteserve.http

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.liteserve.http.model.AppThemeMode
import com.liteserve.http.model.StorageMode
import com.liteserve.http.service.HttpServerService
import com.liteserve.http.ui.components.InAppUpdateDialog
import com.liteserve.http.ui.components.UpdateDialogState
import com.liteserve.http.ui.screens.DashboardScreen
import com.liteserve.http.ui.screens.FilesScreen
import com.liteserve.http.ui.screens.LogsScreen
import com.liteserve.http.ui.screens.SettingsScreen
import com.liteserve.http.ui.theme.LiteServeTheme
import com.liteserve.http.util.AppUpdater
import com.liteserve.http.util.UpdateCheckResult
import com.liteserve.http.util.UpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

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
            val config by repo.config.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (config.appTheme) {
                AppThemeMode.AUTO -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            SideEffect {
                val barStyle = if (useDarkTheme) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            LiteServeTheme(darkTheme = useDarkTheme) {
                MainRoot(
                    useDarkTheme = useDarkTheme,
                    onToggleQuickDarkMode = {
                        val next = if (useDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK
                        repo.update { it.copy(appTheme = next) }
                    },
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
        useDarkTheme: Boolean,
        onToggleQuickDarkMode: () -> Unit,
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

        // In-App Update state
        val scope = rememberCoroutineScope()
        var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
        var updateDialogState by remember { mutableStateOf<UpdateDialogState>(UpdateDialogState.Hidden) }
        var downloadJob by remember { mutableStateOf<Job?>(null) }
        val cancelFlag = remember { AtomicBoolean(false) }

        fun checkUpdatesManually() {
            if (!BuildConfig.ENABLE_IN_APP_UPDATER) return
            updateDialogState = UpdateDialogState.Checking
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    AppUpdater.checkLatestRelease()
                }
                when (result) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        availableUpdate = result.info
                        updateDialogState = UpdateDialogState.Available(result.info)
                    }
                    is UpdateCheckResult.UpToDate -> {
                        availableUpdate = null
                        updateDialogState = UpdateDialogState.UpToDate(result.currentVersion)
                    }
                    is UpdateCheckResult.Error -> {
                        updateDialogState = UpdateDialogState.Error(result.message)
                    }
                }
            }
        }

        fun tryInstallApk(info: UpdateInfo, apkFile: File) {
            val launched = runCatching {
                AppUpdater.launchApkInstaller(this@MainActivity, apkFile)
            }.getOrDefault(false)
            if (launched) {
                updateDialogState = UpdateDialogState.ReadyToInstall(info, apkFile, needsPermission = false)
            } else {
                updateDialogState = UpdateDialogState.ReadyToInstall(info, apkFile, needsPermission = true)
                Toast.makeText(this@MainActivity, strings.updatePermNeeded, Toast.LENGTH_LONG).show()
                runCatching { AppUpdater.openUnknownSourcesSettings(this@MainActivity) }
            }
        }

        fun startDownloadUpdate(info: UpdateInfo) {
            downloadJob?.cancel()
            cancelFlag.set(false)
            updateDialogState = UpdateDialogState.Downloading(info, 0L, info.sizeBytes)
            downloadJob = scope.launch {
                try {
                    val updatesDir = File(cacheDir, "updates")
                    val apkFile = withContext(Dispatchers.IO) {
                        AppUpdater.downloadApk(
                            info = info,
                            updatesDir = updatesDir,
                            isCancelled = { cancelFlag.get() },
                            onProgress = { downloaded, total ->
                                launch(Dispatchers.Main) {
                                    if (!cancelFlag.get()) {
                                        updateDialogState = UpdateDialogState.Downloading(info, downloaded, total)
                                    }
                                }
                            }
                        )
                    }
                    if (!cancelFlag.get()) {
                        tryInstallApk(info, apkFile)
                    }
                } catch (_: CancellationException) {
                    updateDialogState = UpdateDialogState.Hidden
                } catch (e: Exception) {
                    updateDialogState = UpdateDialogState.Error(e.message ?: "Download error")
                }
            }
        }

        // Silent background update check on launch (github flavor only; disabled in F-Droid builds)
        LaunchedEffect(Unit) {
            if (BuildConfig.ENABLE_IN_APP_UPDATER && config.autoCheckUpdates) {
                val res = withContext(Dispatchers.IO) {
                    AppUpdater.checkLatestRelease()
                }
                if (res is UpdateCheckResult.UpdateAvailable) {
                    availableUpdate = res.info
                }
            }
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
                        },
                        actions = {
                            IconButton(onClick = onToggleQuickDarkMode) {
                                Icon(
                                    imageVector = if (useDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = strings.setAppTheme
                                )
                            }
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
                            availableUpdate = availableUpdate,
                            onOpenUpdate = {
                                availableUpdate?.let { info ->
                                    updateDialogState = UpdateDialogState.Available(info)
                                }
                            },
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
                            },
                            onCheckForUpdates = { checkUpdatesManually() }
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

            if (BuildConfig.ENABLE_IN_APP_UPDATER) {
                InAppUpdateDialog(
                    state = updateDialogState,
                    onDismiss = { updateDialogState = UpdateDialogState.Hidden },
                    onStartDownload = { info -> startDownloadUpdate(info) },
                    onCancelDownload = {
                        cancelFlag.set(true)
                        downloadJob?.cancel()
                        updateDialogState = UpdateDialogState.Hidden
                    },
                    onInstallNow = { info, file -> tryInstallApk(info, file) },
                    onOpenPermissionSettings = {
                        runCatching { AppUpdater.openUnknownSourcesSettings(this@MainActivity) }
                    },
                    onRetryCheck = { checkUpdatesManually() }
                )
            }
        }
    }
}
