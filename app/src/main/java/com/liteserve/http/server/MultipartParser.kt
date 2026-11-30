package com.liteserve.http.server

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class PayloadTooLargeException(message: String) : IOException(message)

data class UploadedFileResult(
    val originalName: String,
    val savedName: String,
    val bytesWritten: Long
)

object MultipartParser {

    fun extractBoundary(contentType: String): String? {
        val parts = contentType.split(';')
        for (part in parts) {
            val trimmed = part.trim()
            if (trimmed.startsWith("boundary=", ignoreCase = true)) {
                return trimmed.substring(9).trim().trim('"').ifEmpty { null }
            }
        }
        return null
    }

    fun parseAndSave(
        input: InputStream,
        contentLength: Long,
        boundary: String,
        maxTotalBytes: Long,
        openTarget: (filename: String) -> Pair<String, OutputStream>?,
        onFailedFile: (savedName: String) -> Unit
    ): List<UploadedFileResult> {
        val limited = LimitedInputStream(input, contentLength)
        val reader = BufferedStreamReader(limited)
        val results = mutableListOf<UploadedFileResult>()
        val openMarker = "--$boundary"
        val closeMarker = "--$boundary--"
        val bodyDelimiter = "\r\n--$boundary".toByteArray(StandardCharsets.ISO_8859_1)

        var totalWritten = 0L

        // Advance to first opening boundary line
        var line: String?
        var foundStart = false
        while (true) {
            line = reader.readLine() ?: break
            if (line == openMarker) {
                foundStart = true
                break
            }
            if (line == closeMarker) {
                return results
            }
        }
        if (!foundStart) return results

        while (true) {
            // Read part headers
            val headers = mutableMapOf<String, String>()
            while (true) {
                val hLine = reader.readLine() ?: return results
                if (hLine.isEmpty()) break
                val colon = hLine.indexOf(':')
                if (colon > 0) {
                    val key = hLine.substring(0, colon).trim().lowercase()
                    val value = hLine.substring(colon + 1).trim()
                    headers[key] = value
                }
            }

            val disposition = headers["content-disposition"].orEmpty()
            val filename = extractFilename(disposition)

            if (filename != null) {
                val target = openTarget(filename)
                    ?: throw IOException("Gagal membuka file tujuan untuk $filename")
                val (savedName, outStream) = target
                var fileBytes = 0L
                try {
                    outStream.use { out ->
                        fileBytes = reader.copyUntilDelimiter(bodyDelimiter, out) { chunkBytes ->
                            totalWritten += chunkBytes
                            if (totalWritten > maxTotalBytes) {
                                throw PayloadTooLargeException("Ukuran upload melebihi batas maksimal")
                            }
                        }
                    }
                    results.add(UploadedFileResult(filename, savedName, fileBytes))
                } catch (e: Exception) {
                    runCatching { onFailedFile(savedName) }
                    throw e
                }
            } else {
                // Non-file form field: discard until boundary
                reader.copyUntilDelimiter(bodyDelimiter, NullOutputStream) {}
            }

            // Right after "\r\n--boundary", check if "--" (end) or "\r\n" (next part)
            val tail = reader.readExact(2) ?: break
            if (tail[0] == '-'.code.toByte() && tail[1] == '-'.code.toByte()) {
                // Consume any trailing CRLF cleanly
                reader.drainRemaining()
                break
            } else if (tail[0] == '\r'.code.toByte() && tail[1] == '\n'.code.toByte()) {
                continue
            } else {
                // Handle unexpected LF-only ending or trailing spaces
                reader.readLine()
                continue
            }
        }

        return results
    }

    internal fun extractFilename(contentDisposition: String): String? {
        if (contentDisposition.isEmpty()) return null
        val params = contentDisposition.split(';')
        var fallback: String? = null
        for (raw in params) {
            val part = raw.trim()
            if (part.startsWith("filename*=", ignoreCase = true)) {
                val value = part.substring(10).trim().trim('"')
                val encoded = value.substringAfter("''", value)
                val decoded = runCatching {
                    URLDecoder.decode(encoded, "UTF-8")
                }.getOrDefault(encoded)
                if (decoded.isNotBlank()) return decoded
            } else if (part.startsWith("filename=", ignoreCase = true)) {
                val value = part.substring(9).trim().trim('"')
                if (value.isNotBlank()) fallback = value
            }
        }
        return fallback
    }

    private object NullOutputStream : OutputStream() {
        override fun write(b: Int) {}
        override fun write(b: ByteArray, off: Int, len: Int) {}
    }

    private class LimitedInputStream(
        private val delegate: InputStream,
        private var remaining: Long
    ) : InputStream() {
        override fun read(): Int {
            if (remaining <= 0) return -1
            val v = delegate.read()
            if (v >= 0) remaining--
            return v
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (remaining <= 0) return -1
            val toRead = minOf(len.toLong(), remaining).toInt()
            val n = delegate.read(b, off, toRead)
            if (n > 0) remaining -= n
            return n
        }
    }

    private class BufferedStreamReader(
        private val input: InputStream,
        bufferSize: Int = 65536
    ) {
        private val buf = ByteArray(bufferSize)
        private var pos = 0
        private var limit = 0
        private var eof = false

        private fun fill(minNeeded: Int = 1): Boolean {
            if (limit - pos >= minNeeded) return true
            if (eof) return (limit - pos) > 0
            // Compact unread bytes to front
            val unread = limit - pos
            if (unread > 0 && pos > 0) {
                System.arraycopy(buf, pos, buf, 0, unread)
            }
            pos = 0
            limit = unread
            while (limit < minNeeded && limit < buf.size) {
                val n = input.read(buf, limit, buf.size - limit)
                if (n < 0) {
                    eof = true
                    break
                }
                limit += n
            }
            return (limit - pos) >= minNeeded
        }

        fun readLine(maxLength: Int = 8192): String? {
            val out = java.io.ByteArrayOutputStream(128)
            var sawAny = false
            while (true) {
                if (pos >= limit) {
                    if (!fill(1) || pos >= limit) {
                        return if (sawAny) out.toString("UTF-8") else null
                    }
                }
                sawAny = true
                val b = buf[pos++].toInt() and 0xFF
                if (b == '\n'.code) {
                    val bytes = out.toByteArray()
                    val len = if (bytes.isNotEmpty() && bytes.last() == '\r'.code.toByte()) {
                        bytes.size - 1
                    } else {
                        bytes.size
                    }
                    return String(bytes, 0, len, StandardCharsets.UTF_8)
                }
                if (out.size() < maxLength) {
                    out.write(b)
                }
            }
        }

        fun readExact(count: Int): ByteArray? {
            if (!fill(count)) return null
            val out = ByteArray(count)
            System.arraycopy(buf, pos, out, 0, count)
            pos += count
            return out
        }

        fun copyUntilDelimiter(
            delimiter: ByteArray,
            out: OutputStream,
            onChunkWritten: (Int) -> Unit
        ): Long {
            var written = 0L
            val dLen = delimiter.size
            while (true) {
                if (limit - pos < dLen) {
                    fill(dLen)
                }
                val available = limit - pos
                if (available <= 0) {
                    throw IOException("Multipart stream berakhir sebelum boundary penutup")
                }

                val matchIdx = indexOf(buf, pos, limit, delimiter)
                if (matchIdx >= 0) {
                    val toWrite = matchIdx - pos
                    if (toWrite > 0) {
                        onChunkWritten(toWrite)
                        out.write(buf, pos, toWrite)
                        written += toWrite
                    }
                    pos = matchIdx + dLen
                    return written
                }

                if (eof) {
                    throw IOException("Boundary penutup multipart tidak ditemukan")
                }

                // Safe to flush everything except the last (dLen - 1) bytes
                val safeFlush = available - (dLen - 1)
                if (safeFlush > 0) {
                    onChunkWritten(safeFlush)
                    out.write(buf, pos, safeFlush)
                    written += safeFlush
                    pos += safeFlush
                } else {
                    // Fill more bytes
                    if (!fill(dLen + 1) && eof) {
                        throw IOException("Boundary penutup multipart tidak ditemukan")
                    }
                }
            }
        }

        fun drainRemaining() {
            while (!eof) {
                pos = limit
                if (!fill(1)) break
            }
        }

        private fun indexOf(haystack: ByteArray, from: Int, to: Int, needle: ByteArray): Int {
            val nLen = needle.size
            val lastStart = to - nLen
            if (lastStart < from) return -1
            val first = needle[0]
            var i = from
            while (i <= lastStart) {
                if (haystack[i] == first) {
                    var j = 1
                    while (j < nLen && haystack[i + j] == needle[j]) {
                        j++
                    }
                    if (j == nLen) return i
                }
                i++
            }
            return -1
        }
    }
}
