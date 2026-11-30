package com.liteserve.http.data

import android.content.Context
import android.net.Uri
import com.liteserve.http.model.ServerConfig
import com.liteserve.http.model.StorageMode
import com.liteserve.http.storage.LocalFileSystem
import com.liteserve.http.storage.SafFileSystem
import com.liteserve.http.storage.VirtualFileSystem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class ConfigRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<ServerConfig> = _config.asStateFlow()

    val defaultRootDir: File by lazy {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        File(base, "www").apply {
            if (!exists()) {
                mkdirs()
                val readme = File(this, "README.txt")
                if (!readme.exists()) {
                    readme.writeText(
                        """
                        Selamat datang di LiteServe HTTP Server!

                        Ini adalah folder bawaan server.
                        Anda dapat:
                        1. Mengganti folder root ke folder HP mana pun lewat menu Pengaturan atau Berkas.
                        2. Mengaktifkan fitur Upload / Buat Folder / Hapus di Pengaturan jika ingin mengelola file dari browser.
                        3. Membuat file index.html untuk menayangkan situs web statis.
                        """.trimIndent() + "\n"
                    )
                }
            }
        }
    }

    private fun loadConfig(): ServerConfig {
        val raw = prefs.getString(KEY_CONFIG_JSON, null) ?: return ServerConfig()
        return runCatching {
            json.decodeFromString<ServerConfig>(raw).sanitized()
        }.getOrDefault(ServerConfig())
    }

    fun update(transform: (ServerConfig) -> ServerConfig) {
        val next = transform(_config.value).sanitized()
        save(next)
    }

    fun save(newConfig: ServerConfig) {
        val clean = newConfig.sanitized()
        _config.value = clean
        prefs.edit().putString(KEY_CONFIG_JSON, json.encodeToString(clean)).apply()
    }

    fun resetToDefault() {
        save(ServerConfig())
    }

    fun exportJson(): String = json.encodeToString(_config.value)

    fun importJson(rawJson: String): Result<ServerConfig> = runCatching {
        val parsed = json.decodeFromString<ServerConfig>(rawJson).sanitized()
        save(parsed)
        parsed
    }

    fun createActiveFileSystem(cfg: ServerConfig = _config.value): VirtualFileSystem {
        return when (cfg.storageMode) {
            StorageMode.SAF_TREE -> {
                if (cfg.safTreeUri.isNotBlank()) {
                    SafFileSystem(context, Uri.parse(cfg.safTreeUri), cfg.safDisplayName)
                } else {
                    LocalFileSystem(defaultRootDir)
                }
            }
            StorageMode.DIRECT_PATH -> {
                val dir = File(cfg.directPath.trim())
                if (cfg.directPath.isNotBlank() && dir.exists() && dir.isDirectory) {
                    LocalFileSystem(dir)
                } else {
                    LocalFileSystem(defaultRootDir)
                }
            }
            StorageMode.APP_DEFAULT -> LocalFileSystem(defaultRootDir)
        }
    }

    fun activeRootLabel(cfg: ServerConfig = _config.value): String {
        return when (cfg.storageMode) {
            StorageMode.APP_DEFAULT -> "Folder Bawaan (www)"
            StorageMode.SAF_TREE -> cfg.safDisplayName.ifBlank { "Folder SAF" }
            StorageMode.DIRECT_PATH -> cfg.directPath.ifBlank { defaultRootDir.absolutePath }
        }
    }

    companion object {
        private const val PREFS_NAME = "liteserve_config_prefs"
        private const val KEY_CONFIG_JSON = "server_config_v1"
    }
}
