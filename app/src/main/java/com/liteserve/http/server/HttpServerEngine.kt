package com.liteserve.http.server

import com.liteserve.http.i18n.AppStrings
import com.liteserve.http.i18n.StringsRegistry
import com.liteserve.http.model.AccessLogEntry
import com.liteserve.http.model.ServerConfig
import com.liteserve.http.storage.PathUtils
import com.liteserve.http.storage.VirtualFile
import com.liteserve.http.storage.VirtualFileSystem
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPOutputStream

interface ServerEventListener {
    fun onLog(entry: AccessLogEntry) {}
    fun onStatsUpdated(activeConnections: Int, totalRequests: Long, bytesSent: Long, bytesReceived: Long) {}
    fun onServerError(message: String) {}
}

class HttpServerEngine(
    private val configProvider: () -> ServerConfig,
    private val fileSystem: VirtualFileSystem,
    private val listener: ServerEventListener = object : ServerEventListener {}
) {
    private val running = AtomicBoolean(false)
    private val activeConnections = AtomicInteger(0)
    private val totalRequests = AtomicLong(0)
    private val bytesSent = AtomicLong(0)
    private val bytesReceived = AtomicLong(0)
    private val logIdSeq = AtomicLong(1)

    @Volatile
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var acceptThread: Thread? = null
    @Volatile
    private var executor: ExecutorService? = null
    @Volatile
    private var connectionPermits: Semaphore? = null

    val isRunning: Boolean get() = running.get()
    val boundPort: Int get() = serverSocket?.localPort ?: -1
    val boundAddress: String get() = serverSocket?.inetAddress?.hostAddress ?: ""

    private val httpDateFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat {
            return SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("GMT")
            }
        }
    }

    @Throws(IOException::class)
    fun start(bindHost: String, port: Int) {
        if (!running.compareAndSet(false, true)) return
        val cfg = configProvider()
        val socket = ServerSocket()
        try {
            socket.reuseAddress = true
            val inet = InetAddress.getByName(bindHost)
            socket.bind(InetSocketAddress(inet, port), 64)
            serverSocket = socket
            connectionPermits = Semaphore(cfg.maxConnections.coerceAtLeast(1), true)
            executor = Executors.newCachedThreadPool { r ->
                Thread(r, "LiteServe-Worker").apply { isDaemon = true }
            }
            val thread = Thread({ acceptLoop(socket) }, "LiteServe-Accept").apply { isDaemon = true }
            acceptThread = thread
            thread.start()
        } catch (e: Exception) {
            running.set(false)
            runCatching { socket.close() }
            serverSocket = null
            throw e
        }
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread?.interrupt()
        acceptThread = null
        executor?.shutdownNow()
        executor = null
        activeConnections.set(0)
        notifyStats()
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (running.get() && !socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (_: SocketException) {
                break
            } catch (e: IOException) {
                if (running.get()) {
                    listener.onServerError(e.message ?: "Accept error")
                }
                break
            }

            val permits = connectionPermits
            if (permits != null && !permits.tryAcquire()) {
                runCatching {
                    client.soTimeout = 3000
                    val out = client.getOutputStream()
                    val body = "503 Too Many Connections".toByteArray(StandardCharsets.UTF_8)
                    val header = "HTTP/1.1 503 Service Unavailable\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                    out.write(header.toByteArray(StandardCharsets.ISO_8859_1))
                    out.write(body)
                    out.flush()
                    client.close()
                }
                continue
            }

            val pool = executor
            if (pool == null || pool.isShutdown) {
                permits?.release()
                runCatching { client.close() }
                break
            }

            pool.execute {
                activeConnections.incrementAndGet()
                notifyStats()
                try {
                    handleConnection(client)
                } finally {
                    runCatching { client.close() }
                    permits?.release()
                    activeConnections.decrementAndGet()
                    notifyStats()
                }
            }
        }
    }

    private fun handleConnection(socket: Socket) {
        val clientIp = socket.inetAddress?.hostAddress ?: "unknown"
        val input = BufferedInputStream(socket.getInputStream(), 16384)
        val output = BufferedOutputStream(socket.getOutputStream(), 65536)

        var requestsOnSocket = 0
        while (running.get() && !socket.isClosed) {
            socket.soTimeout = configProvider().socketTimeoutSeconds.coerceIn(5, 300) * 1000

            val requestLine = try {
                readAsciiLine(input)
            } catch (_: SocketTimeoutException) {
                break
            } catch (_: IOException) {
                break
            } ?: break

            if (requestLine.isEmpty()) continue
            val cfg = configProvider()
            val strings = StringsRegistry.resolve(cfg.appLanguage)
            val startedAt = System.currentTimeMillis()
            requestsOnSocket++

            val tokens = requestLine.split(' ')
            if (tokens.size < 2) {
                writeError(output, 400, "Bad Request", strings.errBadRequest, cfg, strings, keepAlive = false)
                logRequest(cfg, startedAt, clientIp, "?", requestLine, 400, 0, "", "Malformed")
                break
            }

            val method = tokens[0].uppercase(Locale.US)
            val rawTarget = tokens[1]
            val httpVersion = if (tokens.size >= 3) tokens[2].uppercase(Locale.US) else "HTTP/1.1"

            val headers = LinkedHashMap<String, String>()
            var headerBytes = requestLine.length.toLong() + 2
            var malformedHeader = false
            while (true) {
                val hLine = try {
                    readAsciiLine(input)
                } catch (_: IOException) {
                    malformedHeader = true
                    break
                } ?: run {
                    malformedHeader = true
                    break
                }
                if (hLine.isEmpty()) break
                headerBytes += hLine.length + 2
                if (headers.size > 100 || headerBytes > 32768) {
                    malformedHeader = true
                    break
                }
                val colon = hLine.indexOf(':')
                if (colon > 0) {
                    val name = hLine.substring(0, colon).trim().lowercase(Locale.US)
                    val value = hLine.substring(colon + 1).trim()
                    headers[name] = value
                }
            }
            bytesReceived.addAndGet(headerBytes)
            totalRequests.incrementAndGet()

            if (malformedHeader) {
                writeError(output, 400, "Bad Request", strings.errHeaderTooLarge, cfg, strings, keepAlive = false)
                break
            }

            val connHeader = headers["connection"]?.lowercase(Locale.US).orEmpty()
            val wantKeepAlive = cfg.keepAliveEnabled &&
                requestsOnSocket < 100 &&
                ((httpVersion == "HTTP/1.1" && !connHeader.contains("close")) ||
                    (httpVersion == "HTTP/1.0" && connHeader.contains("keep-alive")))

            val userAgent = headers["user-agent"].orEmpty()
            val (rawPathPart, rawQueryPart) = splitTarget(rawTarget)
            val decodedPath = decodeUrlPath(rawPathPart)
            val queryMulti = parseParamsMulti(rawQueryPart)
            val queryParams = queryMulti.mapValues { it.value.firstOrNull().orEmpty() }

            var shouldKeepAlive = wantKeepAlive
            val outcome = try {
                dispatchRequest(
                    method = method,
                    rawPath = rawPathPart,
                    decodedPath = decodedPath,
                    queryParams = queryParams,
                    queryMulti = queryMulti,
                    headers = headers,
                    input = input,
                    output = output,
                    clientIp = clientIp,
                    cfg = cfg,
                    strings = strings,
                    keepAlive = wantKeepAlive
                )
            } catch (e: PayloadTooLargeException) {
                shouldKeepAlive = false
                val sent = writeError(
                    output, 413, "Payload Too Large",
                    "${strings.errPayloadTooLarge} (${cfg.maxUploadSizeMb} MB)",
                    cfg, strings, keepAlive = false
                )
                RequestOutcome(413, sent, e.message.orEmpty())
            } catch (e: IOException) {
                shouldKeepAlive = false
                RequestOutcome(500, 0L, e.message ?: "I/O error", connectionBroken = true)
            } catch (e: Exception) {
                shouldKeepAlive = false
                val sent = runCatching {
                    writeError(output, 500, "Internal Server Error", strings.errInternal, cfg, strings, keepAlive = false)
                }.getOrDefault(0L)
                RequestOutcome(500, sent, e.message ?: "Internal error")
            }

            logRequest(
                cfg = cfg,
                startedAt = startedAt,
                clientIp = clientIp,
                method = method,
                path = rawTarget,
                statusCode = outcome.statusCode,
                responseBytes = outcome.bytesSent,
                userAgent = userAgent,
                note = outcome.note
            )
            notifyStats()

            if (!shouldKeepAlive || outcome.connectionBroken || outcome.forceClose) break
        }
    }

    private data class RequestOutcome(
        val statusCode: Int,
        val bytesSent: Long,
        val note: String = "",
        val forceClose: Boolean = false,
        val connectionBroken: Boolean = false
    )

    private fun dispatchRequest(
        method: String,
        rawPath: String,
        decodedPath: String?,
        queryParams: Map<String, String>,
        queryMulti: Map<String, List<String>>,
        headers: Map<String, String>,
        input: InputStream,
        output: OutputStream,
        clientIp: String,
        cfg: ServerConfig,
        strings: AppStrings,
        keepAlive: Boolean
    ): RequestOutcome {
        // 1. IP Filter
        if (!IpFilter.isAllowed(clientIp, cfg.ipFilterMode, cfg.ipFilterRules)) {
            val sent = writeError(output, 403, "Forbidden", "${strings.errIpBlocked} ($clientIp)", cfg, strings, keepAlive = false)
            return RequestOutcome(403, sent, "IP blocked", forceClose = true)
        }

        // 2. CORS preflight OPTIONS
        if (method == "OPTIONS") {
            val extra = LinkedHashMap<String, String>()
            extra["Allow"] = "GET, HEAD, POST, DELETE, OPTIONS"
            if (cfg.corsEnabled) {
                extra["Access-Control-Allow-Origin"] = cfg.corsAllowOrigin
                extra["Access-Control-Allow-Methods"] = cfg.corsAllowMethods
                extra["Access-Control-Allow-Headers"] = cfg.corsAllowHeaders
                extra["Access-Control-Max-Age"] = "86400"
            }
            writeResponseHeaders(output, 204, "No Content", 0L, null, extra, cfg, keepAlive)
            output.flush()
            return RequestOutcome(204, 0L)
        }

        // 3. Basic Authentication
        if (cfg.basicAuthEnabled) {
            val authHeader = headers["authorization"]
            if (!verifyBasicAuth(authHeader, cfg.basicAuthUsername, cfg.basicAuthPassword)) {
                val safeRealm = cfg.basicAuthRealm.replace("\"", "")
                val extra = mapOf("WWW-Authenticate" to "Basic realm=\"$safeRealm\", charset=\"UTF-8\"")
                val sent = writeError(
                    output, 401, "Unauthorized",
                    strings.errAuthRequired,
                    cfg, strings, keepAlive = keepAlive, extraHeaders = extra
                )
                return RequestOutcome(401, sent, "Auth required")
            }
        }

        // 4. Path Normalization & Traversal Protection
        if (decodedPath == null) {
            val sent = writeError(output, 400, "Bad Request", strings.errBadUrl, cfg, strings, keepAlive = false)
            return RequestOutcome(400, sent, "Bad URL", forceClose = true)
        }
        val relativePath = PathUtils.normalizeRelativePath(decodedPath)
        if (relativePath == null) {
            val sent = writeError(output, 403, "Forbidden", strings.errPathForbidden, cfg, strings, keepAlive = false)
            return RequestOutcome(403, sent, "Path traversal blocked", forceClose = true)
        }

        if (!cfg.showHiddenFiles && hasHiddenSegment(relativePath)) {
            val sent = writeError(output, 404, "Not Found", strings.errNotFound, cfg, strings, keepAlive = keepAlive)
            return RequestOutcome(404, sent, "Hidden file blocked")
        }

        // 5. Handle write methods & ZIP action
        when (method) {
            "POST" -> return handlePost(relativePath, queryParams, queryMulti, headers, input, output, cfg, strings, keepAlive)
            "DELETE" -> return handleDelete(relativePath, output, cfg, keepAlive)
            "GET" -> {
                if (queryParams["action"]?.equals("zip", ignoreCase = true) == true) {
                    val items = queryMulti["item"].orEmpty()
                    return handleZipDownload(relativePath, items, output, cfg, strings, keepAlive)
                }
            }
            "HEAD" -> Unit
            else -> {
                val sent = writeError(
                    output, 405, "Method Not Allowed",
                    "${strings.errMethodNotAllowed} ($method)",
                    cfg, strings, keepAlive = keepAlive,
                    extraHeaders = mapOf("Allow" to "GET, HEAD, POST, DELETE, OPTIONS")
                )
                return RequestOutcome(405, sent)
            }
        }

        val isHead = (method == "HEAD")

        // 6. Resolve resource
        val target = fileSystem.resolve(relativePath)
        if (target == null || !target.exists) {
            if (cfg.spaFallbackEnabled && relativePath.isNotEmpty() && !rawPath.endsWith("/")) {
                val fallbackPath = PathUtils.normalizeRelativePath(cfg.spaFallbackFile)
                val fallbackFile = fallbackPath?.let { fileSystem.resolve(it) }
                if (fallbackFile != null && fallbackFile.exists && !fallbackFile.isDirectory) {
                    return serveFile(fallbackFile, headers, output, cfg, strings, isHead, keepAlive, note = "SPA fallback")
                }
            }
            val sent = writeError(output, 404, "Not Found", strings.errNotFound, cfg, strings, keepAlive = keepAlive)
            return RequestOutcome(404, sent)
        }

        if (target.isDirectory) {
            if (relativePath.isNotEmpty() && !rawPath.endsWith("/")) {
                val location = "$rawPath/"
                writeResponseHeaders(
                    output, 301, "Moved Permanently", 0L, null,
                    mapOf("Location" to location), cfg, keepAlive
                )
                output.flush()
                return RequestOutcome(301, 0L, "Redirect slash")
            }

            for (indexName in cfg.indexFiles) {
                val childRel = if (relativePath.isEmpty()) indexName else "$relativePath/$indexName"
                val indexFile = fileSystem.resolve(childRel)
                if (indexFile != null && indexFile.exists && !indexFile.isDirectory) {
                    return serveFile(indexFile, headers, output, cfg, strings, isHead, keepAlive)
                }
            }

            if (!cfg.directoryListingEnabled) {
                val sent = writeError(output, 403, "Forbidden", strings.errListingDisabled, cfg, strings, keepAlive = keepAlive)
                return RequestOutcome(403, sent, "Listing disabled")
            }

            val children = target.listChildren()
                .filter { cfg.showHiddenFiles || !it.name.startsWith(".") }
                .map { it.toItem() }

            val html = BrowserHtmlRenderer.renderDirectory(relativePath, children, cfg, strings)
            val htmlBytes = html.toByteArray(StandardCharsets.UTF_8)
            val sent = writeBytesResponse(
                output = output,
                statusCode = 200,
                statusText = "OK",
                contentType = "text/html; charset=utf-8",
                rawBody = htmlBytes,
                requestHeaders = headers,
                extraHeaders = mapOf("Cache-Control" to "no-store"),
                cfg = cfg,
                isHead = isHead,
                keepAlive = keepAlive,
                allowGzip = true
            )
            return RequestOutcome(200, sent)
        }

        return serveFile(target, headers, output, cfg, strings, isHead, keepAlive)
    }

    private fun handlePost(
        relativePath: String,
        queryParams: Map<String, String>,
        queryMulti: Map<String, List<String>>,
        headers: Map<String, String>,
        input: InputStream,
        output: OutputStream,
        cfg: ServerConfig,
        strings: AppStrings,
        keepAlive: Boolean
    ): RequestOutcome {
        val action = queryParams["action"]?.lowercase(Locale.US).orEmpty()
        val contentLength = headers["content-length"]?.toLongOrNull() ?: 0L

        when (action) {
            "zip" -> {
                val bodyItems = if (contentLength in 1..(1024 * 1024)) {
                    val rawBody = readFixedBody(input, contentLength.toInt())
                    bytesReceived.addAndGet(rawBody.size.toLong())
                    parseParamsMulti(String(rawBody, StandardCharsets.UTF_8))["item"].orEmpty()
                } else {
                    drainRequestBody(input, contentLength)
                    emptyList()
                }
                val selectedNames = (bodyItems + queryMulti["item"].orEmpty()).distinct()
                return handleZipDownload(relativePath, selectedNames, output, cfg, strings, keepAlive)
            }

            "mkdir" -> {
                drainRequestBody(input, contentLength)
                if (!cfg.effectiveAllowCreateFolder) {
                    val sent = writePlainResponse(output, 403, "Forbidden", "Folder creation is disabled.", cfg, keepAlive)
                    return RequestOutcome(403, sent, "Mkdir disabled")
                }
                val dirName = queryParams["name"]?.trim().orEmpty()
                val safeName = PathUtils.sanitizeSingleName(dirName)
                if (safeName == null) {
                    val sent = writePlainResponse(output, 400, "Bad Request", "Invalid folder name.", cfg, keepAlive)
                    return RequestOutcome(400, sent)
                }
                val ok = fileSystem.createDirectory(relativePath, safeName)
                return if (ok) {
                    val sent = writePlainResponse(output, 201, "Created", "Folder '$safeName' created.", cfg, keepAlive)
                    RequestOutcome(201, sent, "mkdir $safeName")
                } else {
                    val sent = writePlainResponse(output, 500, "Internal Server Error", "Failed to create folder.", cfg, keepAlive)
                    RequestOutcome(500, sent)
                }
            }

            "delete" -> {
                drainRequestBody(input, contentLength)
                val name = queryParams["name"]?.trim().orEmpty()
                val safeName = PathUtils.sanitizeSingleName(name)
                    ?: return RequestOutcome(
                        400,
                        writePlainResponse(output, 400, "Bad Request", "Invalid file name.", cfg, keepAlive)
                    )
                val targetPath = if (relativePath.isEmpty()) safeName else "$relativePath/$safeName"
                return handleDelete(targetPath, output, cfg, keepAlive)
            }

            "upload", "" -> {
                if (!cfg.effectiveAllowUpload) {
                    val sent = writePlainResponse(output, 403, "Forbidden", "File upload is disabled.", cfg, keepAlive = false)
                    return RequestOutcome(403, sent, "Upload disabled", forceClose = true)
                }
                if (contentLength <= 0L) {
                    val sent = writePlainResponse(output, 400, "Bad Request", "Empty upload body or missing Content-Length.", cfg, keepAlive = false)
                    return RequestOutcome(400, sent, forceClose = true)
                }
                if (contentLength > cfg.maxUploadSizeBytes) {
                    val sent = writePlainResponse(
                        output, 413, "Payload Too Large",
                        "Upload size exceeds limit (${cfg.maxUploadSizeMb} MB).",
                        cfg, keepAlive = false
                    )
                    return RequestOutcome(413, sent, "Payload too large", forceClose = true)
                }

                val dir = fileSystem.resolve(relativePath)
                if (dir == null || !dir.isDirectory) {
                    val sent = writePlainResponse(output, 404, "Not Found", "Target folder not found.", cfg, keepAlive = false)
                    return RequestOutcome(404, sent, forceClose = true)
                }

                val contentType = headers["content-type"].orEmpty()
                val boundary = MultipartParser.extractBoundary(contentType)
                return if (boundary != null) {
                    val uploaded = MultipartParser.parseAndSave(
                        input = input,
                        contentLength = contentLength,
                        boundary = boundary,
                        maxTotalBytes = cfg.maxUploadSizeBytes,
                        openTarget = { filename ->
                            fileSystem.openOutputStreamForUpload(relativePath, filename, cfg.overwriteOnUpload)
                        },
                        onFailedFile = { savedName ->
                            val failPath = if (relativePath.isEmpty()) savedName else "$relativePath/$savedName"
                            fileSystem.delete(failPath)
                        }
                    )
                    bytesReceived.addAndGet(contentLength)
                    val summary = if (uploaded.isEmpty()) {
                        "No files uploaded."
                    } else {
                        "Uploaded ${uploaded.size} file(s): ${uploaded.joinToString { it.savedName }}"
                    }
                    val status = if (uploaded.isEmpty()) 400 else 201
                    val statusText = if (uploaded.isEmpty()) "Bad Request" else "Created"
                    val sent = writePlainResponse(output, status, statusText, summary, cfg, keepAlive)
                    RequestOutcome(status, sent, "Uploaded ${uploaded.size} file(s)")
                } else {
                    val rawName = queryParams["name"]?.trim().orEmpty()
                    val safeName = PathUtils.sanitizeSingleName(rawName)
                    if (safeName == null) {
                        val sent = writePlainResponse(output, 400, "Bad Request", "Use multipart/form-data or provide ?name=...", cfg, keepAlive = false)
                        return RequestOutcome(400, sent, forceClose = true)
                    }
                    val target = fileSystem.openOutputStreamForUpload(relativePath, safeName, cfg.overwriteOnUpload)
                        ?: return RequestOutcome(
                            500,
                            writePlainResponse(output, 500, "Internal Server Error", "Failed to save file.", cfg, keepAlive = false),
                            forceClose = true
                        )
                    val (savedName, fileOut) = target
                    var remaining = contentLength
                    val buffer = ByteArray(65536)
                    try {
                        fileOut.use { out ->
                            while (remaining > 0) {
                                val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                                val n = input.read(buffer, 0, toRead)
                                if (n < 0) break
                                out.write(buffer, 0, n)
                                remaining -= n
                                bytesReceived.addAndGet(n.toLong())
                            }
                        }
                    } catch (e: Exception) {
                        val failPath = if (relativePath.isEmpty()) savedName else "$relativePath/$savedName"
                        fileSystem.delete(failPath)
                        throw e
                    }
                    val sent = writePlainResponse(output, 201, "Created", "Uploaded $savedName", cfg, keepAlive)
                    RequestOutcome(201, sent, "Raw upload $savedName")
                }
            }

            else -> {
                drainRequestBody(input, contentLength)
                val sent = writePlainResponse(output, 400, "Bad Request", "Unknown POST action.", cfg, keepAlive)
                return RequestOutcome(400, sent)
            }
        }
    }

    private fun handleZipDownload(
        relativePath: String,
        selectedNames: List<String>,
        output: OutputStream,
        cfg: ServerConfig,
        strings: AppStrings,
        keepAlive: Boolean
    ): RequestOutcome {
        if (!cfg.allowZipDownload) {
            val sent = writeError(output, 403, "Forbidden", strings.errZipDisabled, cfg, strings, keepAlive)
            return RequestOutcome(403, sent, "ZIP disabled")
        }
        val selection = ZipStreamHelper.resolveSelection(
            fileSystem = fileSystem,
            parentRelativePath = relativePath,
            requestedNames = selectedNames,
            showHiddenFiles = cfg.showHiddenFiles
        )
        if (selection.items.isEmpty()) {
            val sent = writeError(output, 400, "Bad Request", strings.errZipNoSelection, cfg, strings, keepAlive)
            return RequestOutcome(400, sent, "ZIP empty selection")
        }
        if (selection.totalUncompressedBytes > cfg.maxZipSizeBytes) {
            val sent = writeError(
                output, 413, "Payload Too Large",
                "${strings.errZipTooLarge} (${cfg.maxZipSizeMb} MB)",
                cfg, strings, keepAlive
            )
            return RequestOutcome(413, sent, "ZIP too large")
        }

        val archiveName = ZipStreamHelper.suggestArchiveName(relativePath, selection.items.map { it.name })
        val extra = linkedMapOf(
            "Content-Disposition" to "attachment; filename=\"$archiveName\"",
            "Transfer-Encoding" to "chunked",
            "Cache-Control" to "no-store"
        )
        writeResponseHeaders(
            output = output,
            statusCode = 200,
            statusText = "OK",
            contentLength = null,
            contentType = "application/zip",
            extraHeaders = extra,
            cfg = cfg,
            keepAlive = keepAlive
        )
        val chunked = ChunkedOutputStream(output)
        ZipStreamHelper.writeZip(selection.items, chunked, cfg.showHiddenFiles)
        chunked.finish()
        bytesSent.addAndGet(chunked.totalPayloadBytes)
        return RequestOutcome(200, chunked.totalPayloadBytes, "ZIP ${selection.items.size} item(s)")
    }

    private fun handleDelete(
        relativePath: String,
        output: OutputStream,
        cfg: ServerConfig,
        keepAlive: Boolean
    ): RequestOutcome {
        if (!cfg.effectiveAllowDelete) {
            val sent = writePlainResponse(output, 403, "Forbidden", "File deletion is disabled.", cfg, keepAlive)
            return RequestOutcome(403, sent, "Delete disabled")
        }
        if (relativePath.isEmpty()) {
            val sent = writePlainResponse(output, 403, "Forbidden", "Cannot delete root folder.", cfg, keepAlive)
            return RequestOutcome(403, sent)
        }
        val ok = fileSystem.delete(relativePath)
        return if (ok) {
            val sent = writePlainResponse(output, 200, "OK", "Deleted successfully.", cfg, keepAlive)
            RequestOutcome(200, sent, "Deleted $relativePath")
        } else {
            val sent = writePlainResponse(output, 404, "Not Found", "File not found or failed to delete.", cfg, keepAlive)
            RequestOutcome(404, sent)
        }
    }

    private fun serveFile(
        file: VirtualFile,
        requestHeaders: Map<String, String>,
        output: OutputStream,
        cfg: ServerConfig,
        strings: AppStrings,
        isHead: Boolean,
        keepAlive: Boolean,
        note: String = ""
    ): RequestOutcome {
        val fileLength = file.size.coerceAtLeast(0L)
        val lastMod = file.lastModified
        val mimeType = MimeTypes.resolve(file.name, cfg.customMimeTypes)
        val extra = LinkedHashMap<String, String>()

        if (lastMod > 0L) {
            extra["Last-Modified"] = formatHttpDate(lastMod)
        }
        if (cfg.cacheControlHeader.isNotBlank()) {
            extra["Cache-Control"] = cfg.cacheControlHeader
        }
        if (cfg.rangeRequestsEnabled) {
            extra["Accept-Ranges"] = "bytes"
        }

        val etag = if (cfg.etagEnabled) {
            "W/\"${fileLength.toString(16)}-${lastMod.toString(16)}\""
        } else null

        if (etag != null) {
            extra["ETag"] = etag
            val ifNoneMatch = requestHeaders["if-none-match"]?.trim()
            if (ifNoneMatch != null && (ifNoneMatch == etag || ifNoneMatch == "*")) {
                writeResponseHeaders(output, 304, "Not Modified", 0L, null, extra, cfg, keepAlive)
                output.flush()
                return RequestOutcome(304, 0L, "Not Modified")
            }
        }

        val rangeHeader = if (cfg.rangeRequestsEnabled && fileLength > 0L) {
            requestHeaders["range"]
        } else null

        if (rangeHeader != null && rangeHeader.startsWith("bytes=", ignoreCase = true)) {
            val parsedRange = parseSingleRange(rangeHeader.substring(6).trim(), fileLength)
            if (parsedRange == null) {
                extra["Content-Range"] = "bytes */$fileLength"
                writeResponseHeaders(output, 416, "Range Not Satisfiable", 0L, null, extra, cfg, keepAlive)
                output.flush()
                return RequestOutcome(416, 0L, "Invalid range")
            }
            val (start, end) = parsedRange
            val partLen = end - start + 1L
            extra["Content-Range"] = "bytes $start-$end/$fileLength"
            writeResponseHeaders(output, 206, "Partial Content", partLen, mimeType, extra, cfg, keepAlive)
            if (isHead) {
                output.flush()
                return RequestOutcome(206, 0L, "Range HEAD")
            }
            val sent = streamFileRange(file, start, partLen, output)
            output.flush()
            bytesSent.addAndGet(sent)
            return RequestOutcome(206, sent, "Range $start-$end")
        }

        val acceptEncoding = requestHeaders["accept-encoding"]?.lowercase(Locale.US).orEmpty()
        val shouldGzip = cfg.gzipEnabled &&
            !isHead &&
            fileLength in 256L..(4L * 1024L * 1024L) &&
            acceptEncoding.contains("gzip") &&
            MimeTypes.isCompressible(mimeType)

        if (shouldGzip) {
            val rawStream = file.openInputStream()
                ?: return RequestOutcome(
                    500,
                    writeError(output, 500, "Internal Server Error", strings.errInternal, cfg, strings, keepAlive)
                )
            val compressed = ByteArrayOutputStream()
            rawStream.use { input ->
                GZIPOutputStream(compressed).use { gz ->
                    input.copyTo(gz, 16384)
                }
            }
            val gzBytes = compressed.toByteArray()
            extra["Content-Encoding"] = "gzip"
            extra["Vary"] = "Accept-Encoding"
            writeResponseHeaders(output, 200, "OK", gzBytes.size.toLong(), mimeType, extra, cfg, keepAlive)
            output.write(gzBytes)
            output.flush()
            bytesSent.addAndGet(gzBytes.size.toLong())
            return RequestOutcome(200, gzBytes.size.toLong(), if (note.isNotEmpty()) "$note (gzip)" else "gzip")
        }

        writeResponseHeaders(output, 200, "OK", fileLength, mimeType, extra, cfg, keepAlive)
        if (isHead || fileLength == 0L) {
            output.flush()
            return RequestOutcome(200, 0L, note)
        }
        val sent = streamFileRange(file, 0L, fileLength, output)
        output.flush()
        bytesSent.addAndGet(sent)
        return RequestOutcome(200, sent, note)
    }

    private fun streamFileRange(file: VirtualFile, start: Long, length: Long, output: OutputStream): Long {
        val stream = file.openInputStream() ?: throw IOException("Failed to open file stream for ${file.name}")
        stream.use { input ->
            if (start > 0L) {
                skipFully(input, start)
            }
            val buffer = ByteArray(65536)
            var remaining = length
            var totalSent = 0L
            while (remaining > 0L) {
                val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                val n = input.read(buffer, 0, toRead)
                if (n < 0) break
                output.write(buffer, 0, n)
                remaining -= n
                totalSent += n
            }
            return totalSent
        }
    }

    private fun skipFully(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val discard = ByteArray(8192)
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val n = input.read(discard, 0, minOf(discard.size.toLong(), remaining).toInt())
                if (n < 0) break
                remaining -= n
            }
        }
    }

    private fun writeBytesResponse(
        output: OutputStream,
        statusCode: Int,
        statusText: String,
        contentType: String,
        rawBody: ByteArray,
        requestHeaders: Map<String, String>,
        extraHeaders: Map<String, String>,
        cfg: ServerConfig,
        isHead: Boolean,
        keepAlive: Boolean,
        allowGzip: Boolean
    ): Long {
        val extra = LinkedHashMap<String, String>(extraHeaders)
        val acceptEncoding = requestHeaders["accept-encoding"]?.lowercase(Locale.US).orEmpty()
        val bodyToSend = if (allowGzip && cfg.gzipEnabled && !isHead && rawBody.size >= 256 && acceptEncoding.contains("gzip")) {
            extra["Content-Encoding"] = "gzip"
            extra["Vary"] = "Accept-Encoding"
            gzipBytes(rawBody)
        } else {
            rawBody
        }

        writeResponseHeaders(output, statusCode, statusText, bodyToSend.size.toLong(), contentType, extra, cfg, keepAlive)
        if (!isHead) {
            output.write(bodyToSend)
        }
        output.flush()
        val sent = if (isHead) 0L else bodyToSend.size.toLong()
        bytesSent.addAndGet(sent)
        return sent
    }

    private fun writePlainResponse(
        output: OutputStream,
        statusCode: Int,
        statusText: String,
        text: String,
        cfg: ServerConfig,
        keepAlive: Boolean
    ): Long {
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        writeResponseHeaders(
            output, statusCode, statusText, bytes.size.toLong(),
            "text/plain; charset=utf-8",
            mapOf("Cache-Control" to "no-store"),
            cfg, keepAlive
        )
        output.write(bytes)
        output.flush()
        bytesSent.addAndGet(bytes.size.toLong())
        return bytes.size.toLong()
    }

    private fun writeError(
        output: OutputStream,
        statusCode: Int,
        statusText: String,
        message: String,
        cfg: ServerConfig,
        strings: AppStrings,
        keepAlive: Boolean,
        extraHeaders: Map<String, String> = emptyMap()
    ): Long {
        val html = BrowserHtmlRenderer.renderError(statusCode, statusText, message, cfg, strings)
        val bytes = html.toByteArray(StandardCharsets.UTF_8)
        val extra = LinkedHashMap<String, String>(extraHeaders)
        extra["Cache-Control"] = "no-store"
        writeResponseHeaders(
            output, statusCode, statusText, bytes.size.toLong(),
            "text/html; charset=utf-8", extra, cfg, keepAlive
        )
        output.write(bytes)
        output.flush()
        bytesSent.addAndGet(bytes.size.toLong())
        return bytes.size.toLong()
    }

    private fun writeResponseHeaders(
        output: OutputStream,
        statusCode: Int,
        statusText: String,
        contentLength: Long?,
        contentType: String?,
        extraHeaders: Map<String, String>,
        cfg: ServerConfig,
        keepAlive: Boolean
    ) {
        val sb = StringBuilder(512)
        sb.append("HTTP/1.1 ").append(statusCode).append(' ').append(statusText).append("\r\n")
        sb.append("Date: ").append(formatHttpDate(System.currentTimeMillis())).append("\r\n")
        if (cfg.serverHeaderValue.isNotBlank()) {
            sb.append("Server: ").append(sanitizeHeaderValue(cfg.serverHeaderValue)).append("\r\n")
        }
        if (contentType != null) {
            sb.append("Content-Type: ").append(contentType).append("\r\n")
        }
        if (contentLength != null) {
            sb.append("Content-Length: ").append(contentLength).append("\r\n")
        }
        sb.append("Connection: ").append(if (keepAlive) "keep-alive" else "close").append("\r\n")
        if (keepAlive) {
            sb.append("Keep-Alive: timeout=").append(cfg.socketTimeoutSeconds).append(", max=100\r\n")
        }
        if (cfg.securityHeadersEnabled) {
            sb.append("X-Content-Type-Options: nosniff\r\n")
            sb.append("Referrer-Policy: no-referrer\r\n")
        }
        if (cfg.corsEnabled && !extraHeaders.containsKey("Access-Control-Allow-Origin")) {
            sb.append("Access-Control-Allow-Origin: ").append(sanitizeHeaderValue(cfg.corsAllowOrigin)).append("\r\n")
        }
        for ((k, v) in cfg.customHeaders) {
            val cleanKey = sanitizeHeaderName(k)
            if (cleanKey.isNotEmpty()) {
                sb.append(cleanKey).append(": ").append(sanitizeHeaderValue(v)).append("\r\n")
            }
        }
        for ((k, v) in extraHeaders) {
            sb.append(k).append(": ").append(sanitizeHeaderValue(v)).append("\r\n")
        }
        sb.append("\r\n")
        val headerBytes = sb.toString().toByteArray(StandardCharsets.ISO_8859_1)
        output.write(headerBytes)
    }

    private fun verifyBasicAuth(authHeader: String?, expectedUser: String, expectedPass: String): Boolean {
        if (authHeader == null || !authHeader.startsWith("Basic ", ignoreCase = true)) return false
        val encoded = authHeader.substring(6).trim()
        val decoded = try {
            String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            return false
        }
        val expected = "$expectedUser:$expectedPass"
        return MessageDigest.isEqual(
            decoded.toByteArray(StandardCharsets.UTF_8),
            expected.toByteArray(StandardCharsets.UTF_8)
        )
    }

    private fun parseSingleRange(spec: String, fileLength: Long): Pair<Long, Long>? {
        val firstRange = spec.substringBefore(',').trim()
        val dash = firstRange.indexOf('-')
        if (dash < 0) return null
        val startPart = firstRange.substring(0, dash).trim()
        val endPart = firstRange.substring(dash + 1).trim()
        return if (startPart.isEmpty()) {
            val suffix = endPart.toLongOrNull() ?: return null
            if (suffix <= 0L) return null
            val start = (fileLength - suffix).coerceAtLeast(0L)
            start to (fileLength - 1L)
        } else {
            val start = startPart.toLongOrNull() ?: return null
            if (start < 0L || start >= fileLength) return null
            val end = if (endPart.isEmpty()) {
                fileLength - 1L
            } else {
                (endPart.toLongOrNull() ?: return null).coerceAtMost(fileLength - 1L)
            }
            if (end < start) return null
            start to end
        }
    }

    private fun gzipBytes(raw: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream(raw.size / 2)
        GZIPOutputStream(baos).use { it.write(raw) }
        return baos.toByteArray()
    }

    private fun readFixedBody(input: InputStream, length: Int): ByteArray {
        val buf = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val n = input.read(buf, offset, length - offset)
            if (n < 0) break
            offset += n
        }
        return if (offset == length) buf else buf.copyOf(offset)
    }

    private fun drainRequestBody(input: InputStream, contentLength: Long) {
        if (contentLength <= 0L || contentLength > 1024 * 1024) return
        var remaining = contentLength
        val buf = ByteArray(4096)
        while (remaining > 0L) {
            val n = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
            if (n < 0) break
            remaining -= n
        }
    }

    private fun readAsciiLine(input: InputStream, maxLen: Int = 8192): String? {
        val sb = StringBuilder(128)
        var sawAny = false
        while (true) {
            val b = input.read()
            if (b == -1) return if (sawAny) sb.toString() else null
            sawAny = true
            if (b == '\n'.code) {
                if (sb.isNotEmpty() && sb[sb.length - 1] == '\r') {
                    sb.setLength(sb.length - 1)
                }
                return sb.toString()
            }
            if (sb.length < maxLen) {
                sb.append(b.toChar())
            }
        }
    }

    private fun splitTarget(rawTarget: String): Pair<String, String> {
        val qIdx = rawTarget.indexOf('?')
        return if (qIdx >= 0) {
            rawTarget.substring(0, qIdx) to rawTarget.substring(qIdx + 1)
        } else {
            rawTarget to ""
        }
    }

    private fun decodeUrlPath(rawPath: String): String? {
        return try {
            URLDecoder.decode(rawPath.replace("+", "%2B"), "UTF-8")
        } catch (_: Exception) {
            null
        }
    }

    private fun parseParamsMulti(raw: String): Map<String, List<String>> {
        if (raw.isEmpty()) return emptyMap()
        val map = LinkedHashMap<String, MutableList<String>>()
        for (pair in raw.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val key = if (eq >= 0) pair.substring(0, eq) else pair
            val value = if (eq >= 0) pair.substring(eq + 1) else ""
            val decodedKey = runCatching { URLDecoder.decode(key, "UTF-8") }.getOrDefault(key)
            val decodedVal = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
            map.getOrPut(decodedKey) { mutableListOf() }.add(decodedVal)
        }
        return map
    }

    private fun hasHiddenSegment(relativePath: String): Boolean {
        if (relativePath.isEmpty()) return false
        return relativePath.split('/').any { it.startsWith(".") }
    }

    private fun formatHttpDate(millis: Long): String = httpDateFormat.get()!!.format(Date(millis))

    private fun sanitizeHeaderName(name: String): String =
        name.trim().filter { it in '!'..'~' && it != ':' }

    private fun sanitizeHeaderValue(value: String): String =
        value.replace("\r", "").replace("\n", "").trim()

    private fun logRequest(
        cfg: ServerConfig,
        startedAt: Long,
        clientIp: String,
        method: String,
        path: String,
        statusCode: Int,
        responseBytes: Long,
        userAgent: String,
        note: String
    ) {
        if (!cfg.loggingEnabled) return
        val duration = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
        listener.onLog(
            AccessLogEntry(
                id = logIdSeq.getAndIncrement(),
                timestampMillis = startedAt,
                clientIp = clientIp,
                method = method,
                path = path,
                statusCode = statusCode,
                responseBytes = responseBytes,
                durationMs = duration,
                userAgent = userAgent,
                note = note
            )
        )
    }

    private fun notifyStats() {
        listener.onStatsUpdated(
            activeConnections = activeConnections.get(),
            totalRequests = totalRequests.get(),
            bytesSent = bytesSent.get(),
            bytesReceived = bytesReceived.get()
        )
    }
}
