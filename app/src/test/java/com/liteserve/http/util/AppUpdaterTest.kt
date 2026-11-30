package com.liteserve.http.util

import com.liteserve.http.model.ServerConfig
import com.liteserve.http.server.HttpServerEngine
import com.liteserve.http.storage.LocalFileSystem
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AppUpdaterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun compareVersions_handlesSemanticVersionsCorrectly() {
        assertTrue(AppUpdater.compareVersions("v1.3.0", "1.2.1") > 0)
        assertTrue(AppUpdater.compareVersions("1.10.0", "1.2.9") > 0)
        assertTrue(AppUpdater.compareVersions("v2.0.0-beta", "1.9.9") > 0)
        assertEquals(0, AppUpdater.compareVersions("v1.3.0", "1.3.0"))
        assertTrue(AppUpdater.compareVersions("v1.2.0", "1.2.1") < 0)
    }

    @Test
    fun parseReleaseJson_selectsReleaseApkOverDebugApk() {
        val sampleJson = """
            {
              "tag_name": "v1.4.0",
              "name": "LiteServe v1.4.0",
              "body": "Added new features.",
              "html_url": "https://github.com/kagefortysix/liteserve-android-http-server/releases/tag/v1.4.0",
              "assets": [
                {
                  "name": "LiteServe-v1.4.0-debug.apk",
                  "size": 17000000,
                  "browser_download_url": "https://example.com/LiteServe-v1.4.0-debug.apk"
                },
                {
                  "name": "LiteServe-v1.4.0-release.apk",
                  "size": 11500000,
                  "browser_download_url": "https://example.com/LiteServe-v1.4.0-release.apk"
                }
              ]
            }
        """.trimIndent()

        val info = AppUpdater.parseReleaseJson(sampleJson)
        assertNotNull(info)
        assertEquals("v1.4.0", info!!.tagName)
        assertEquals("1.4.0", info.versionName)
        assertEquals("LiteServe-v1.4.0-release.apk", info.assetName)
        assertEquals("https://example.com/LiteServe-v1.4.0-release.apk", info.downloadUrl)
        assertEquals(11500000L, info.sizeBytes)
    }

    @Test
    fun downloadApk_streamsWithProgressAndCleansOldCache() {
        val wwwDir = tempFolder.newFolder("www")
        val fakeApkData = ByteArray(128_000) { (it % 251).toByte() }
        File(wwwDir, "LiteServe-v1.4.0-release.apk").writeBytes(fakeApkData)

        val engine = HttpServerEngine(
            configProvider = { ServerConfig(port = 0, gzipEnabled = false) },
            fileSystem = LocalFileSystem(wwwDir)
        )
        engine.start("127.0.0.1", 0)
        try {
            val updatesDir = tempFolder.newFolder("updates")
            val staleFile = File(updatesDir, "old-v1.0.0.apk").apply { writeText("stale") }

            val info = UpdateInfo(
                tagName = "v1.4.0",
                versionName = "1.4.0",
                title = "LiteServe v1.4.0",
                releaseNotes = "Test",
                assetName = "LiteServe-v1.4.0-release.apk",
                downloadUrl = "http://127.0.0.1:${engine.boundPort}/LiteServe-v1.4.0-release.apk",
                sizeBytes = fakeApkData.size.toLong(),
                htmlUrl = ""
            )

            var lastDownloaded = 0L
            var lastTotal = 0L
            val downloadedFile = AppUpdater.downloadApk(
                info = info,
                updatesDir = updatesDir,
                isCancelled = { false },
                onProgress = { dl, total ->
                    lastDownloaded = dl
                    lastTotal = total
                }
            )

            assertFalse(staleFile.exists())
            assertTrue(downloadedFile.exists())
            assertEquals("LiteServe-v1.4.0-release.apk", downloadedFile.name)
            assertEquals(fakeApkData.size.toLong(), lastDownloaded)
            assertEquals(fakeApkData.size.toLong(), lastTotal)
            assertArrayEquals(fakeApkData, downloadedFile.readBytes())
        } finally {
            engine.stop()
        }
    }
}
