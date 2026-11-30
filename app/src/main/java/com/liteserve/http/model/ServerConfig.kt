package com.liteserve.http.model

import com.liteserve.http.AppMetadata
import kotlinx.serialization.Serializable

@Serializable
enum class BindMode {
    ALL_INTERFACES,
    WIFI_ONLY,
    LOCALHOST,
    CUSTOM
}

@Serializable
enum class StorageMode {
    APP_DEFAULT,
    SAF_TREE,
    DIRECT_PATH
}

@Serializable
enum class IpFilterMode {
    ALLOW_ALL,
    WHITELIST,
    BLACKLIST
}

@Serializable
enum class BrowserTheme {
    AUTO,
    LIGHT,
    DARK
}

@Serializable
enum class AppThemeMode {
    AUTO,
    LIGHT,
    DARK
}

@Serializable
enum class BrowserSortBy {
    NAME_ASC,
    NAME_DESC,
    SIZE_DESC,
    MODIFIED_DESC
}

@Serializable
enum class AppLanguage(val code: String, val nativeName: String) {
    SYSTEM("system", "System Default"),
    EN("en", "English"),
    ID("id", "Bahasa Indonesia"),
    ES("es", "Español"),
    ZH("zh", "中文 (简体)"),
    JA("ja", "日本語"),
    DE("de", "Deutsch"),
    FR("fr", "Français"),
    PT("pt", "Português"),
    KO("ko", "한국어")
}

@Serializable
data class ServerConfig(
    // Network & Server
    val port: Int = 8080,
    val bindMode: BindMode = BindMode.ALL_INTERFACES,
    val customBindAddress: String = "0.0.0.0",
    val maxConnections: Int = 32,
    val socketTimeoutSeconds: Int = 30,
    val keepAliveEnabled: Boolean = true,
    val keepWakeLock: Boolean = true,
    val autoStartOnBoot: Boolean = false,
    val autoStartOnAppLaunch: Boolean = false,

    // Storage & Routing
    val storageMode: StorageMode = StorageMode.APP_DEFAULT,
    val safTreeUri: String = "",
    val safDisplayName: String = "",
    val directPath: String = "",
    val indexFiles: List<String> = listOf("index.html", "index.htm"),
    val directoryListingEnabled: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val spaFallbackEnabled: Boolean = false,
    val spaFallbackFile: String = "index.html",

    // Write & File Operations
    val readOnlyMode: Boolean = false,
    val allowUpload: Boolean = false,
    val allowCreateFolder: Boolean = false,
    val allowDelete: Boolean = false,
    val maxUploadSizeMb: Int = 200,
    val overwriteOnUpload: Boolean = false,
    val allowZipDownload: Boolean = true,
    val maxZipSizeMb: Int = 500,

    // Security & Access Control
    val basicAuthEnabled: Boolean = false,
    val basicAuthUsername: String = "admin",
    val basicAuthPassword: String = "",
    val basicAuthRealm: String = "LiteServe",
    val ipFilterMode: IpFilterMode = IpFilterMode.ALLOW_ALL,
    val ipFilterRules: List<String> = emptyList(),
    val securityHeadersEnabled: Boolean = true,

    // HTTP, Performance & Headers
    val gzipEnabled: Boolean = true,
    val rangeRequestsEnabled: Boolean = true,
    val etagEnabled: Boolean = true,
    val cacheControlHeader: String = "no-cache",
    val corsEnabled: Boolean = false,
    val corsAllowOrigin: String = "*",
    val corsAllowMethods: String = "GET, HEAD, POST, DELETE, OPTIONS",
    val corsAllowHeaders: String = "Content-Type, Authorization, Range",
    val customHeaders: Map<String, String> = emptyMap(),
    val customMimeTypes: Map<String, String> = emptyMap(),
    val serverHeaderValue: String = AppMetadata.DEFAULT_SERVER_HEADER,

    // Minimalist Browser UI
    val browserTitle: String = "LiteServe",
    val browserTheme: BrowserTheme = BrowserTheme.AUTO,
    val browserSortBy: BrowserSortBy = BrowserSortBy.NAME_ASC,
    val browserShowSearch: Boolean = true,
    val browserShowFooter: Boolean = true,

    // Logging & App
    val loggingEnabled: Boolean = true,
    val maxLogEntries: Int = 500,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val appTheme: AppThemeMode = AppThemeMode.AUTO,
    val autoCheckUpdates: Boolean = true
) {
    val effectiveAllowUpload: Boolean
        get() = !readOnlyMode && allowUpload

    val effectiveAllowCreateFolder: Boolean
        get() = !readOnlyMode && allowCreateFolder

    val effectiveAllowDelete: Boolean
        get() = !readOnlyMode && allowDelete

    val maxUploadSizeBytes: Long
        get() = if (maxUploadSizeMb <= 0) Long.MAX_VALUE else maxUploadSizeMb.toLong() * 1024L * 1024L

    val maxZipSizeBytes: Long
        get() = if (maxZipSizeMb <= 0) Long.MAX_VALUE else maxZipSizeMb.toLong() * 1024L * 1024L

    fun sanitized(): ServerConfig = copy(
        port = port.coerceIn(1024, 65535),
        maxConnections = maxConnections.coerceIn(1, 256),
        socketTimeoutSeconds = socketTimeoutSeconds.coerceIn(5, 300),
        maxUploadSizeMb = maxUploadSizeMb.coerceIn(0, 10240),
        maxZipSizeMb = maxZipSizeMb.coerceIn(0, 10240),
        maxLogEntries = maxLogEntries.coerceIn(50, 5000),
        browserTitle = browserTitle.ifBlank { "LiteServe" },
        basicAuthRealm = basicAuthRealm.ifBlank { "LiteServe" },
        spaFallbackFile = spaFallbackFile.ifBlank { "index.html" },
        indexFiles = indexFiles.map { it.trim() }.filter { it.isNotEmpty() }
    )
}
