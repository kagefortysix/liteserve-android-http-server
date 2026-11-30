package com.liteserve.http.i18n

import com.liteserve.http.model.AppLanguage
import java.util.Locale

class AppStrings {
    var langCode: String = "en"

    // Tabs & Top bar
    var tabDashboard: String = "Dashboard"
    var tabSettings: String = "Settings"
    var tabLogs: String = "Logs"
    var tabFiles: String = "Files"
    var titleSettings: String = "Server Settings"
    var titleLogsPrefix: String = "Access Logs"
    var titleFiles: String = "Root Files"

    // Common buttons & labels
    var save: String = "Save"
    var cancel: String = "Cancel"
    var close: String = "Close"
    var delete: String = "Delete"
    var add: String = "Add"
    var reset: String = "Reset"
    var refresh: String = "Refresh"
    var copy: String = "Copy"
    var share: String = "Share"
    var openBrowser: String = "Open Browser"
    var copyUrl: String = "Copy URL"
    var enabled: String = "Enabled"
    var disabled: String = "Disabled"
    var unlimited: String = "Unlimited"
    var systemDefault: String = "System Default"

    // Dashboard
    var serverRunning: String = "Server Running"
    var serverStopped: String = "Server Stopped"
    var readyOnPort: String = "Ready to start on port"
    var startServer: String = "Start Server"
    var stopServer: String = "Stop Server"
    var restart: String = "Restart"
    var accessUrlsTitle: String = "Browser Access URLs"
    var accessUrlsHint: String = "Open any URL below on another phone or PC on the same network."
    var statActiveConn: String = "Active Connections"
    var statTotalReq: String = "Total Requests"
    var statSent: String = "Data Sent"
    var statReceived: String = "Data Received"
    var configSummaryTitle: String = "Configuration Summary"
    var summaryRoot: String = "Root Folder"
    var summaryNetwork: String = "Network"
    var summaryBrowser: String = "Browser Access"
    var summarySecurity: String = "Security"
    var summaryHttp: String = "HTTP & UI"
    var pickFolder: String = "Pick Folder"
    var scanQrTitle: String = "Scan QR to Open"
    var urlCopied: String = "URL copied"
    var noBrowserFound: String = "No browser app found"
    var shareUrlTitle: String = "Share server address"
    var listingOn: String = "Listing on"
    var listingOff: String = "Listing off"
    var forcedReadOnly: String = "Forced Read-Only"
    var readOnly: String = "Read-Only"
    var writeCapsPrefix: String = "Write"
    var noPassword: String = "No password"
    var allIps: String = "All IPs"
    var themePrefix: String = "Theme"

    // Settings banner & section titles
    var restartRequiredTitle: String = "Server Restart Needed"
    var restartRequiredBody: String = "Changes to port, bind IP, or root folder apply after restarting the server."
    var secGeneral: String = "Language & General"
    var secNetwork: String = "Network & Server"
    var secStorage: String = "Root Folder & Routing"
    var secWriteOps: String = "File Operations & ZIP"
    var secSecurity: String = "Security & Access Control"
    var secHttp: String = "HTTP, Performance & Headers"
    var secBrowserUi: String = "Browser UI (Minimalist)"
    var secLogsBackup: String = "Logs & Config Backup"

    // Settings items
    var setLanguage: String = "Language (App & Browser)"
    var setLanguageSub: String = "Follows your device language by default"
    var setAppTheme: String = "App Theme (Dark Mode)"
    var setAppThemeSub: String = "Choose Auto (System), Light, or Dark appearance"
    var setPort: String = "Server Port"
    var setPortSub: String = "Range 1024 – 65535 (default 8080)"
    var setPortHelper: String = "Android restricts ports below 1024 on non-rooted devices."
    var setPortInvalid: String = "Port must be between 1024 and 65535"
    var setBindMode: String = "Bind Address (Interface)"
    var bindAll: String = "All Networks (Wi-Fi & LAN)"
    var bindWifi: String = "Wi-Fi / LAN Only"
    var bindLocalhost: String = "Localhost Only (127.0.0.1)"
    var bindCustom: String = "Custom IP"
    var setCustomBindIp: String = "Custom Bind IP"
    var setMaxConn: String = "Max Concurrent Connections"
    var connSuffix: String = "connections"
    var setSocketTimeout: String = "Socket Timeout"
    var secSuffix: String = "seconds"
    var setKeepAlive: String = "HTTP Keep-Alive"
    var setKeepAliveSub: String = "Reuse TCP connections for faster page and file loading"
    var setWakeLock: String = "WakeLock & Wi-Fi Lock"
    var setWakeLockSub: String = "Keep server responsive while screen is off"
    var setBootStart: String = "Auto-Start on Device Boot"
    var setBootStartSub: String = "Start the server automatically after reboot"
    var setLaunchStart: String = "Auto-Start on App Launch"
    var setLaunchStartSub: String = "Start the server automatically when LiteServe opens"

    var setStorageMode: String = "Root Storage Mode"
    var storageAppDefault: String = "App Default Folder (www)"
    var storageSaf: String = "Picked Device Folder (SAF)"
    var storageDirect: String = "Direct Filesystem Path"
    var activePrefix: String = "Active"
    var setPickSaf: String = "Choose Device Folder (SAF)"
    var tapToPickFolder: String = "Tap to choose a folder..."
    var setPickSafSub: String = "Works safely on all Android versions without special permissions"
    var setDirectPath: String = "Direct Directory Path"
    var setDirectPathHelper: String = "Example: /storage/emulated/0/Download. Requires All Files Access on Android 11+."
    var setAllFilesPerm: String = "All Files Access Permission"
    var permGranted: String = "Granted"
    var permNotGranted: String = "Not granted — tap to open settings"
    var setAllFilesPermSub: String = "Required for Direct Path mode on Android 11+"
    var setIndexFiles: String = "Index File Names"
    var indexEmptyLabel: String = "(Empty — always show directory listing)"
    var setIndexFilesSub: String = "Comma-separated. Leave empty to always show the simple file browser."
    var setDirListing: String = "Directory Listing"
    var setDirListingSub: String = "Show the minimalist file list when no index file exists"
    var setShowHidden: String = "Show Hidden Files"
    var setShowHiddenSub: String = "Allow listing and serving dotfiles (.env, .git, etc.)"
    var setSpaFallback: String = "SPA Fallback Mode (React / Vue)"
    var setSpaFallbackSub: String = "Route 404 paths to the fallback file for client-side routing"
    var setSpaFile: String = "SPA Fallback File"

    var setAllowZip: String = "Allow Multi-Select & ZIP Download"
    var setAllowZipSub: String = "Show checkboxes in browser to select files/folders and download as a ZIP"
    var setMaxZipMb: String = "Max ZIP Download Size"
    var setMaxZipMbSub: String = "Set 0 for unlimited (streams directly without high RAM usage)"
    var setReadOnly: String = "Force Read-Only Mode"
    var setReadOnlySub: String = "Master lock to disable upload, folder creation, and deletion"
    var setAllowUpload: String = "Allow Browser File Upload"
    var setAllowUploadSub: String = "Show Upload button and drag-and-drop upload in browser"
    var setAllowMkdir: String = "Allow Create New Folder"
    var setAllowMkdirSub: String = "Show + Folder button in browser"
    var setAllowDelete: String = "Allow File Deletion"
    var setAllowDeleteSub: String = "Show delete action (×) for items in browser"
    var setMaxUploadMb: String = "Max Upload Size"
    var setMaxUploadMbSub: String = "Set 0 for unlimited"
    var setOverwriteUpload: String = "Overwrite Existing Files on Upload"
    var setOverwriteUploadSub: String = "When off, duplicates are renamed automatically as (1), (2), etc."

    var setBasicAuth: String = "HTTP Basic Authentication"
    var setBasicAuthSub: String = "Require username and password in the browser"
    var setUsername: String = "Username"
    var setPassword: String = "Password"
    var passwordEmptyWarn: String = "(Empty — recommended to set)"
    var setRealm: String = "Auth Realm"
    var setIpFilterMode: String = "IP Filter Mode"
    var ipAllowAll: String = "Allow All IPs"
    var ipWhitelist: String = "Whitelist (Only Listed IPs)"
    var ipBlacklist: String = "Blacklist (Block Listed IPs)"
    var setIpRules: String = "IP Filter Rules"
    var noRulesYet: String = "No rules configured"
    var setIpRulesSub: String = "Supports single IP, wildcard (192.168.1.*), and CIDR (192.168.1.0/24)"
    var setSecurityHeaders: String = "Basic Security Headers"
    var setSecurityHeadersSub: String = "Send X-Content-Type-Options: nosniff and Referrer-Policy"

    var setGzip: String = "GZIP Compression"
    var setGzipSub: String = "Compress HTML, CSS, JS, JSON, SVG, and text responses automatically"
    var setRange: String = "HTTP Range / Resume Downloads"
    var setRangeSub: String = "Enable media seeking and resumable downloads (206 Partial Content)"
    var setEtag: String = "ETag & Cache Validation (304)"
    var setEtagSub: String = "Save bandwidth when files have not changed"
    var setCacheControl: String = "Cache-Control Header"
    var notSent: String = "(Not sent)"
    var setCacheControlSub: String = "Examples: no-cache, no-store, public, max-age=3600"
    var setCors: String = "Enable CORS"
    var setCorsSub: String = "Allow cross-origin fetch/XHR requests"
    var setCorsOrigin: String = "CORS Allow-Origin"
    var setCorsMethods: String = "CORS Allow-Methods"
    var setCorsHeaders: String = "CORS Allow-Headers"
    var setCustomHeaders: String = "Custom Response Headers"
    var customHeadersZero: String = "0 custom headers"
    var customHeadersCountSuffix: String = "active headers"
    var setCustomHeadersSub: String = "Append custom HTTP headers to every response"
    var setCustomMime: String = "Custom MIME Types"
    var customMimeDefault: String = "Built-in table (50+ extensions)"
    var customMimeCountSuffix: String = "custom overrides"
    var setCustomMimeSub: String = "Override or add MIME types for file extensions"
    var setServerHeader: String = "Server Header"
    var hiddenLabel: String = "(Hidden)"

    var setBrowserTitle: String = "Browser Page Title"
    var setBrowserTheme: String = "Browser Theme"
    var themeAuto: String = "Auto (Follow Browser/OS)"
    var themeLight: String = "Light"
    var themeDark: String = "Dark"
    var setBrowserSort: String = "Default File Sort Order"
    var sortNameAsc: String = "Name (A – Z)"
    var sortNameDesc: String = "Name (Z – A)"
    var sortSizeDesc: String = "Largest First"
    var sortModDesc: String = "Recently Modified"
    var setBrowserSearch: String = "Quick Search Filter Box"
    var setBrowserSearchSub: String = "Show lightweight search input above the file list"
    var setBrowserFooter: String = "Minimal Footer"
    var setBrowserFooterSub: String = "Show a single info line below the file list"

    var setEnableLogs: String = "Record HTTP Access Logs"
    var setEnableLogsSub: String = "Log incoming requests in the Logs tab"
    var setMaxLogEntries: String = "Max Log Entries"
    var entriesSuffix: String = "entries"
    var setExportJson: String = "Export Config (Copy JSON)"
    var setExportJsonSub: String = "Copy all settings as JSON to clipboard"
    var configCopied: String = "Config JSON copied to clipboard"
    var setImportJson: String = "Import Config (Paste JSON)"
    var setImportJsonSub: String = "Restore settings from JSON"
    var configImported: String = "Configuration imported"
    var invalidJsonPrefix: String = "Invalid JSON"
    var setResetConfig: String = "Reset to Defaults"
    var setResetConfigSub: String = "Restore all settings to factory defaults"
    var resetConfirmTitle: String = "Reset Settings?"
    var resetConfirmBody: String = "All server settings will be restored to default values."
    var configResetDone: String = "Settings reset to defaults"

    // Dialog helpers
    var noCustomEntries: String = "No entries yet."
    var headerNameLabel: String = "Header Name (e.g. X-App)"
    var headerValueLabel: String = "Header Value"
    var extLabel: String = "Extension (e.g. apk or .dat)"
    var mimeLabel: String = "MIME Type (e.g. application/octet-stream)"
    var pasteJsonLabel: String = "Paste JSON here"

    // Logs screen
    var searchLogsPlaceholder: String = "Search path / IP / status..."
    var filterAll: String = "All"
    var filterErrors: String = "Errors 4xx/5xx"
    var logsDisabledBanner: String = "Access logging is disabled in Settings."
    var logsPausedBanner: String = "Logs paused — new requests are hidden until resumed."
    var logsEmpty: String = "No HTTP requests recorded yet."
    var logsNoMatch: String = "No matching log entries."
    var logsCopiedSuffix: String = "log lines copied"

    // Files screen
    var activeRootFolder: String = "Active Root Folder"
    var changeFolder: String = "Change Folder"
    var newFolder: String = "New Folder"
    var folderNameLabel: String = "Folder name"
    var selectItems: String = "Select"
    var selectAll: String = "All"
    var clearSelection: String = "Clear"
    var zipSelected: String = "Zip"
    var creatingZip: String = "Creating ZIP archive..."
    var zipCreatedPrefix: String = "ZIP created"
    var zipCreateFailed: String = "Failed to create ZIP archive"
    var backToParent: String = "Back to parent folder"
    var loadingFolder: String = "Loading folder..."
    var emptyFolder: String = "Folder is empty"
    var folderLabel: String = "Folder"
    var deleteConfirmPrefix: String = "Delete"
    var deleteConfirmBody: String = "This item will be permanently removed from storage."
    var folderCreated: String = "Folder created"
    var folderCreateFailed: String = "Failed to create folder"
    var deletedMsg: String = "Deleted"
    var deleteFailed: String = "Failed to delete"
    var sampleIndexCreated: String = "Sample index.html created"
    var folderNotWritable: String = "Folder is not writable"
    var folderSelectedRestart: String = "Restart server to apply the new folder."

    // Service notification
    var notifStartingOnPort: String = "Starting server on port"
    var notifActivePrefix: String = "Active"
    var notifChannelName: String = "HTTP Server Status"
    var notifChannelDesc: String = "Shows running status of LiteServe HTTP Server"
    var notifStopAction: String = "Stop"

    // Minimalist Browser UI strings
    var webItemsSuffix: String = "items"
    var webItemSingular: String = "item"
    var webSearchPlaceholder: String = "Filter files..."
    var webBtnFolder: String = "+ Folder"
    var webBtnUpload: String = "Upload"
    var webBtnZip: String = "Download ZIP"
    var webBtnClear: String = "Clear"
    var webColName: String = "Name"
    var webColSize: String = "Size"
    var webColModified: String = "Modified"
    var webEmptyFolder: String = "Empty folder"
    var webBackHome: String = "Back to Home"
    var webPromptFolder: String = "New folder name:"
    var webConfirmDeletePrefix: String = "Delete"
    var webUploading: String = "Uploading..."
    var webUploadFailed: String = "Upload failed"
    var webActionFailed: String = "Operation failed"
    var webConnError: String = "Connection error"
    var webSelectAllAria: String = "Select all"
    var webDeleteTitle: String = "Delete"

    // HTTP error messages
    var errBadRequest: String = "Invalid HTTP request."
    var errHeaderTooLarge: String = "HTTP headers are too large or malformed."
    var errIpBlocked: String = "Access from your IP is blocked."
    var errAuthRequired: String = "Authentication is required to access this server."
    var errBadUrl: String = "Invalid URL."
    var errPathForbidden: String = "Path access is not allowed."
    var errNotFound: String = "File or directory not found."
    var errListingDisabled: String = "Directory listing is disabled."
    var errPayloadTooLarge: String = "Request size exceeds the configured limit."
    var errInternal: String = "Internal server error."
    var errMethodNotAllowed: String = "HTTP method not allowed."
    var errZipDisabled: String = "ZIP download is disabled in server settings."
    var errZipNoSelection: String = "No valid files or folders selected."
    var errZipTooLarge: String = "Selected files exceed the maximum ZIP size limit."

    // About & Developer
    var secAbout: String = "About & Developer"
    var aboutVersion: String = "App Version"
    var aboutDeveloper: String = "Developer"
    var aboutSourceCode: String = "GitHub Repository"
    var aboutCheckUpdates: String = "Check for Updates"
    var aboutCheckUpdatesSub: String = "Check and download updates directly inside the app"
    var aboutAutoUpdate: String = "Auto-Check for Updates"
    var aboutAutoUpdateSub: String = "Silently check GitHub Releases when opening the app"
    var webFooterBy: String = "by"

    // In-App Updater
    var updateChecking: String = "Checking for updates..."
    var updateAvailableTitle: String = "Update Available"
    var updateUpToDateTitle: String = "You're Up to Date"
    var updateUpToDateBody: String = "You are already running the latest version."
    var updateDownloadInstall: String = "Download & Install"
    var updateDownloading: String = "Downloading update..."
    var updateReadyTitle: String = "Ready to Install"
    var updateReadyBody: String = "Download complete. Tap Install Now to update in-place without losing your settings."
    var updateInstallNow: String = "Install Now"
    var updatePermNeeded: String = "Please allow 'Install unknown apps' for LiteServe, then tap Install Now."
    var updateLater: String = "Later"
    var updateRetry: String = "Retry"
    var updateFailedTitle: String = "Update Failed"
    var updateBannerTitle: String = "Update available"
    var updateBannerAction: String = "Update"
}

internal fun appStrings(block: AppStrings.() -> Unit): AppStrings = AppStrings().apply(block)

object StringsRegistry {
    val english = AppStrings()

    fun resolve(appLanguage: AppLanguage, systemLocale: Locale = Locale.getDefault()): AppStrings {
        val target = if (appLanguage == AppLanguage.SYSTEM) {
            fromLocale(systemLocale)
        } else {
            appLanguage
        }
        return when (target) {
            AppLanguage.EN, AppLanguage.SYSTEM -> english
            AppLanguage.ID -> indonesianStrings
            AppLanguage.ES -> spanishStrings
            AppLanguage.PT -> portugueseStrings
            AppLanguage.DE -> germanStrings
            AppLanguage.FR -> frenchStrings
            AppLanguage.ZH -> chineseStrings
            AppLanguage.JA -> japaneseStrings
            AppLanguage.KO -> koreanStrings
        }
    }

    fun fromLocale(locale: Locale): AppLanguage {
        return when (locale.language.lowercase(Locale.US)) {
            "id", "in" -> AppLanguage.ID
            "es" -> AppLanguage.ES
            "zh" -> AppLanguage.ZH
            "ja" -> AppLanguage.JA
            "de" -> AppLanguage.DE
            "fr" -> AppLanguage.FR
            "pt" -> AppLanguage.PT
            "ko" -> AppLanguage.KO
            else -> AppLanguage.EN
        }
    }
}
