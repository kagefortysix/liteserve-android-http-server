package com.liteserve.http.server

import com.liteserve.http.i18n.StringsRegistry
import com.liteserve.http.model.AppLanguage
import com.liteserve.http.model.BrowserTheme
import com.liteserve.http.model.IpFilterMode
import com.liteserve.http.model.ServerConfig
import com.liteserve.http.storage.LocalFileSystem
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

class HttpServerEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var rootDir: File
    private lateinit var config: ServerConfig
    private var engine: HttpServerEngine? = null

    @Before
    fun setUp() {
        rootDir = tempFolder.newFolder("www")
        config = ServerConfig(
            port = 0,
            loggingEnabled = true,
            gzipEnabled = true,
            rangeRequestsEnabled = true,
            etagEnabled = true
        )
    }

    @After
    fun tearDown() {
        engine?.stop()
        engine = null
    }

    private fun startServer(): Int {
        val srv = HttpServerEngine(
            configProvider = { config },
            fileSystem = LocalFileSystem(rootDir)
        )
        srv.start("127.0.0.1", 0)
        engine = srv
        return srv.boundPort
    }

    private fun openConn(port: Int, path: String, method: String = "GET"): HttpURLConnection {
        val conn = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        return conn
    }

    @Test
    fun simpleDirectoryListing_hidesDotfiles_andRespectsReadOnlyButtons() {
        File(rootDir, "hello.txt").writeText("halo dunia")
        File(rootDir, ".secret").writeText("hidden")
        File(rootDir, "docs").mkdir()

        config = config.copy(
            browserTitle = "MySimpleServer",
            browserTheme = BrowserTheme.LIGHT,
            showHiddenFiles = false,
            allowUpload = false,
            allowCreateFolder = false,
            allowDelete = false
        )
        val port = startServer()

        val conn = openConn(port, "/")
        assertEquals(200, conn.responseCode)
        val html = conn.inputStream.bufferedReader().readText()

        assertTrue(html.contains("MySimpleServer"))
        assertTrue(html.contains("data-theme=\"light\""))
        assertTrue(html.contains("hello.txt"))
        assertTrue(html.contains("docs/"))
        assertFalse(html.contains(".secret"))
        // Minimalist read-only UI must not render upload/mkdir/delete controls
        assertFalse(html.contains("id=\"btn-upload\""))
        assertFalse(html.contains("id=\"btn-mkdir\""))
        assertFalse(html.contains("class=\"del-btn\""))

        // Attempting to fetch hidden file directly returns 404
        val hiddenConn = openConn(port, "/.secret")
        assertEquals(404, hiddenConn.responseCode)
    }

    @Test
    fun indexFile_andSpaFallback_workCorrectly() {
        File(rootDir, "index.html").writeText("<h1>SPA HOME</h1>")
        config = config.copy(spaFallbackEnabled = true, spaFallbackFile = "index.html")
        val port = startServer()

        val rootConn = openConn(port, "/")
        assertEquals(200, rootConn.responseCode)
        assertTrue(rootConn.inputStream.bufferedReader().readText().contains("SPA HOME"))

        val spaRouteConn = openConn(port, "/dashboard/settings")
        assertEquals(200, spaRouteConn.responseCode)
        assertTrue(spaRouteConn.inputStream.bufferedReader().readText().contains("SPA HOME"))
    }

    @Test
    fun rangeRequests_andEtag304_workCorrectly() {
        val data = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        File(rootDir, "sample.bin").writeText(data)
        val port = startServer()

        // Range request
        val rangeConn = openConn(port, "/sample.bin")
        rangeConn.setRequestProperty("Range", "bytes=10-15")
        assertEquals(206, rangeConn.responseCode)
        assertEquals("bytes 10-15/${data.length}", rangeConn.getHeaderField("Content-Range"))
        assertEquals("ABCDEF", rangeConn.inputStream.bufferedReader().readText())

        // Invalid range -> 416
        val badRange = openConn(port, "/sample.bin")
        badRange.setRequestProperty("Range", "bytes=999-1200")
        assertEquals(416, badRange.responseCode)

        // ETag & 304 Not Modified
        val first = openConn(port, "/sample.bin")
        assertEquals(200, first.responseCode)
        val etag = first.getHeaderField("ETag")
        assertFalse(etag.isNullOrBlank())

        val conditional = openConn(port, "/sample.bin")
        conditional.setRequestProperty("If-None-Match", etag)
        assertEquals(304, conditional.responseCode)
    }

    @Test
    fun gzipCompression_compressesLargeTextFile() {
        val text = "LiteServe HTTP Server Compression Test! ".repeat(50)
        File(rootDir, "notes.txt").writeText(text)
        val port = startServer()

        val conn = openConn(port, "/notes.txt")
        conn.setRequestProperty("Accept-Encoding", "gzip")
        assertEquals(200, conn.responseCode)
        assertEquals("gzip", conn.getHeaderField("Content-Encoding"))

        val rawGz = conn.inputStream.readBytes()
        assertTrue(rawGz.size < text.length)
        val decompressed = GZIPInputStream(ByteArrayInputStream(rawGz)).bufferedReader().readText()
        assertEquals(text, decompressed)
    }

    @Test
    fun basicAuth_protectsServer() {
        File(rootDir, "data.txt").writeText("secret-payload")
        config = config.copy(
            basicAuthEnabled = true,
            basicAuthUsername = "admin",
            basicAuthPassword = "p@ssword123"
        )
        val port = startServer()

        // Without credentials -> 401
        val unauth = openConn(port, "/data.txt")
        assertEquals(401, unauth.responseCode)
        assertTrue(unauth.getHeaderField("WWW-Authenticate").orEmpty().startsWith("Basic "))

        // With valid credentials -> 200
        val token = Base64.getEncoder().encodeToString("admin:p@ssword123".toByteArray(StandardCharsets.UTF_8))
        val authed = openConn(port, "/data.txt")
        authed.setRequestProperty("Authorization", "Basic $token")
        assertEquals(200, authed.responseCode)
        assertEquals("secret-payload", authed.inputStream.bufferedReader().readText())
    }

    @Test
    fun ipFilter_blocksAndAllowsCorrectly() {
        assertTrue(IpFilter.isAllowed("192.168.1.42", IpFilterMode.WHITELIST, listOf("192.168.1.*")))
        assertTrue(IpFilter.isAllowed("192.168.1.42", IpFilterMode.WHITELIST, listOf("192.168.1.0/24")))
        assertFalse(IpFilter.isAllowed("192.168.2.42", IpFilterMode.WHITELIST, listOf("192.168.1.0/24")))
        assertFalse(IpFilter.isAllowed("10.0.0.5", IpFilterMode.BLACKLIST, listOf("10.0.0.5")))

        File(rootDir, "a.txt").writeText("ok")
        config = config.copy(
            ipFilterMode = IpFilterMode.BLACKLIST,
            ipFilterRules = listOf("127.0.0.0/8")
        )
        val port = startServer()

        val conn = openConn(port, "/a.txt")
        assertEquals(403, conn.responseCode)
    }

    @Test
    fun cors_customHeaders_andCustomMimeTypes_areApplied() {
        File(rootDir, "app.customext").writeText("hello")
        config = config.copy(
            corsEnabled = true,
            corsAllowOrigin = "https://example.com",
            customHeaders = mapOf("X-App-Test" to "LiteServe-OK"),
            customMimeTypes = mapOf(".customext" to "application/x-liteserve-custom")
        )
        val port = startServer()

        val opt = openConn(port, "/app.customext", "OPTIONS")
        assertEquals(204, opt.responseCode)
        assertEquals("https://example.com", opt.getHeaderField("Access-Control-Allow-Origin"))

        val get = openConn(port, "/app.customext")
        assertEquals(200, get.responseCode)
        assertEquals("application/x-liteserve-custom", get.getHeaderField("Content-Type"))
        assertEquals("LiteServe-OK", get.getHeaderField("X-App-Test"))
        assertEquals("https://example.com", get.getHeaderField("Access-Control-Allow-Origin"))
    }

    @Test
    fun pathTraversal_isBlocked() {
        val secretOutside = File(rootDir.parentFile, "outside.txt")
        secretOutside.writeText("TOP SECRET")
        val port = startServer()

        // Send raw socket request so HttpURLConnection doesn't normalize /../ before sending
        Socket("127.0.0.1", port).use { sock ->
            val req = "GET /../outside.txt HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n"
            sock.getOutputStream().write(req.toByteArray(StandardCharsets.ISO_8859_1))
            sock.getOutputStream().flush()
            val resp = sock.getInputStream().bufferedReader().readText()
            assertTrue("Expected 403 Forbidden, got: $resp", resp.startsWith("HTTP/1.1 403"))
            assertFalse(resp.contains("TOP SECRET"))
        }
    }

    @Test
    fun multipartUpload_mkdir_delete_andReadOnlyLock() {
        config = config.copy(
            allowUpload = true,
            allowCreateFolder = true,
            allowDelete = true,
            overwriteOnUpload = false
        )
        val port = startServer()

        // 1. Create folder
        val mkConn = openConn(port, "/?action=mkdir&name=uploads", "POST")
        mkConn.setFixedLengthStreamingMode(0)
        mkConn.doOutput = true
        mkConn.outputStream.close()
        assertEquals(201, mkConn.responseCode)
        assertTrue(File(rootDir, "uploads").isDirectory)

        // 2. Multipart upload twice -> second gets renamed to test (1).bin
        val payloadBytes = ByteArray(100_000) { (it % 251).toByte() }
        val boundary = "----LiteServeBoundary123"
        val body = buildMultipartBody(boundary, "test.bin", payloadBytes)

        fun uploadOnce(): Int {
            val up = openConn(port, "/uploads/?action=upload", "POST")
            up.doOutput = true
            up.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            up.setFixedLengthStreamingMode(body.size)
            up.outputStream.use { it.write(body) }
            return up.responseCode
        }

        assertEquals(201, uploadOnce())
        assertEquals(201, uploadOnce())

        val firstFile = File(rootDir, "uploads/test.bin")
        val secondFile = File(rootDir, "uploads/test (1).bin")
        assertTrue(firstFile.exists())
        assertTrue(secondFile.exists())
        assertArrayEquals(payloadBytes, firstFile.readBytes())
        assertArrayEquals(payloadBytes, secondFile.readBytes())

        // 3. Delete file
        val delConn = openConn(port, "/uploads/test.bin", "DELETE")
        assertEquals(200, delConn.responseCode)
        assertFalse(firstFile.exists())

        // 4. Enable readOnlyMode -> live override blocks mkdir & delete immediately!
        config = config.copy(readOnlyMode = true)
        val blockedDel = openConn(port, "/uploads/test%20(1).bin", "DELETE")
        assertEquals(403, blockedDel.responseCode)
        assertTrue(secondFile.exists())
    }

    @Test
    fun zipDownloadSelection_streamsFilesAndFolders_andRespectsSettings() {
        File(rootDir, "alpha.txt").writeText("alpha-content")
        val sub = File(rootDir, "docs").apply { mkdir() }
        File(sub, "guide.md").writeText("# LiteServe Guide")
        File(sub, ".hidden").writeText("secret")

        config = config.copy(allowZipDownload = true, showHiddenFiles = false)
        val port = startServer()

        // Browser directory HTML includes selection checkboxes & Download ZIP button
        val html = openConn(port, "/").inputStream.bufferedReader().readText()
        assertTrue(html.contains("id=\"btn-zip\""))
        assertTrue(html.contains("class=\"row-chk\""))

        // POST ?action=zip with form-encoded selected items
        val formBody = "item=alpha.txt&item=docs".toByteArray(StandardCharsets.UTF_8)
        val zipConn = openConn(port, "/?action=zip", "POST")
        zipConn.doOutput = true
        zipConn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        zipConn.setFixedLengthStreamingMode(formBody.size)
        zipConn.outputStream.use { it.write(formBody) }

        assertEquals(200, zipConn.responseCode)
        assertEquals("application/zip", zipConn.getHeaderField("Content-Type"))
        assertTrue(zipConn.getHeaderField("Content-Disposition").orEmpty().contains(".zip"))

        val zipBytes = zipConn.inputStream.readBytes()
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entries[entry.name] = zis.readBytes().toString(StandardCharsets.UTF_8)
                zis.closeEntry()
            }
        }

        assertEquals("alpha-content", entries["alpha.txt"])
        assertEquals("# LiteServe Guide", entries["docs/guide.md"])
        assertFalse(entries.containsKey("docs/.hidden"))

        // Empty selection returns 400
        val emptyConn = openConn(port, "/?action=zip", "GET")
        assertEquals(400, emptyConn.responseCode)

        // Disabled setting returns 403
        config = config.copy(allowZipDownload = false)
        val disabledConn = openConn(port, "/?action=zip&item=alpha.txt", "GET")
        assertEquals(403, disabledConn.responseCode)
    }

    @Test
    fun i18n_systemLocaleDetectionAndBrowserLocalization() {
        assertEquals("id", StringsRegistry.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("in-ID")).langCode)
        assertEquals("id", StringsRegistry.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("id-ID")).langCode)
        assertEquals("ja", StringsRegistry.resolve(AppLanguage.SYSTEM, Locale.JAPANESE).langCode)
        assertEquals("es", StringsRegistry.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("es-ES")).langCode)
        assertEquals("zh", StringsRegistry.resolve(AppLanguage.SYSTEM, Locale.SIMPLIFIED_CHINESE).langCode)
        assertEquals("en", StringsRegistry.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("sv-SE")).langCode)

        File(rootDir, "readme.txt").writeText("hello")
        config = config.copy(appLanguage = AppLanguage.JA)
        val port = startServer()

        val html = openConn(port, "/").inputStream.bufferedReader().readText()
        assertTrue(html.contains("<html lang=\"ja\""))
        assertTrue(html.contains("ZIPダウンロード"))
        assertTrue(html.contains("kagefortysix"))
        assertTrue(html.contains("https://github.com/kagefortysix/liteserve-android-http-server"))

        // Disabling footer hides developer info cleanly
        config = config.copy(browserShowFooter = false)
        val noFooterHtml = openConn(port, "/").inputStream.bufferedReader().readText()
        assertFalse(noFooterHtml.contains("kagefortysix"))
    }

    private fun buildMultipartBody(boundary: String, filename: String, content: ByteArray): ByteArray {
        val header = (
            "--$boundary\r\n" +
                "Content-Disposition: form-data; name=\"file\"; filename=\"$filename\"\r\n" +
                "Content-Type: application/octet-stream\r\n\r\n"
            ).toByteArray(StandardCharsets.UTF_8)
        val footer = "\r\n--$boundary--\r\n".toByteArray(StandardCharsets.UTF_8)
        return header + content + footer
    }
}
