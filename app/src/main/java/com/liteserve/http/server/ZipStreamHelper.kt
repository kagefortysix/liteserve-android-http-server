package com.liteserve.http.server

import com.liteserve.http.storage.PathUtils
import com.liteserve.http.storage.VirtualFile
import com.liteserve.http.storage.VirtualFileSystem
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ZipStreamHelper {

    data class ResolvedSelection(
        val items: List<VirtualFile>,
        val totalUncompressedBytes: Long
    )

    fun resolveSelection(
        fileSystem: VirtualFileSystem,
        parentRelativePath: String,
        requestedNames: List<String>,
        showHiddenFiles: Boolean
    ): ResolvedSelection {
        val uniqueNames = requestedNames
            .mapNotNull { PathUtils.sanitizeSingleName(it) }
            .filter { showHiddenFiles || !it.startsWith(".") }
            .distinct()

        val resolved = mutableListOf<VirtualFile>()
        var totalBytes = 0L

        for (name in uniqueNames) {
            val childRel = if (parentRelativePath.isEmpty()) name else "$parentRelativePath/$name"
            val vf = fileSystem.resolve(childRel) ?: continue
            if (!vf.exists) continue
            resolved.add(vf)
            totalBytes += estimateBytes(vf, showHiddenFiles, depth = 0)
        }
        return ResolvedSelection(resolved, totalBytes)
    }

    private fun estimateBytes(file: VirtualFile, showHiddenFiles: Boolean, depth: Int): Long {
        if (depth > 32) return 0L
        if (!file.isDirectory) return file.size.coerceAtLeast(0L)
        var sum = 0L
        for (child in file.listChildren()) {
            if (!showHiddenFiles && child.name.startsWith(".")) continue
            sum += estimateBytes(child, showHiddenFiles, depth + 1)
        }
        return sum
    }

    fun writeZip(
        items: List<VirtualFile>,
        output: OutputStream,
        showHiddenFiles: Boolean
    ) {
        val zos = ZipOutputStream(output)
        zos.setLevel(Deflater.BEST_SPEED)
        try {
            val buffer = ByteArray(32768)
            for (item in items) {
                addEntryRecursive(zos, item, item.name, showHiddenFiles, buffer, depth = 0)
            }
            zos.finish()
            zos.flush()
        } finally {
            // Note: callers managing underlying socket stream should control closing output
        }
    }

    private fun addEntryRecursive(
        zos: ZipOutputStream,
        file: VirtualFile,
        entryPath: String,
        showHiddenFiles: Boolean,
        buffer: ByteArray,
        depth: Int
    ) {
        if (depth > 32) return
        if (file.isDirectory) {
            val dirEntryName = if (entryPath.endsWith("/")) entryPath else "$entryPath/"
            val children = file.listChildren().filter { showHiddenFiles || !it.name.startsWith(".") }
            if (children.isEmpty()) {
                val entry = ZipEntry(dirEntryName).apply {
                    if (file.lastModified > 0L) time = file.lastModified
                }
                zos.putNextEntry(entry)
                zos.closeEntry()
            } else {
                for (child in children) {
                    addEntryRecursive(
                        zos = zos,
                        file = child,
                        entryPath = "$dirEntryName${child.name}",
                        showHiddenFiles = showHiddenFiles,
                        buffer = buffer,
                        depth = depth + 1
                    )
                }
            }
        } else {
            val stream = file.openInputStream() ?: return
            stream.use { input ->
                val entry = ZipEntry(entryPath).apply {
                    if (file.lastModified > 0L) time = file.lastModified
                }
                zos.putNextEntry(entry)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    zos.write(buffer, 0, n)
                }
                zos.closeEntry()
            }
        }
    }

    fun suggestArchiveName(parentRelativePath: String, selectedNames: List<String>): String {
        val base = when {
            selectedNames.size == 1 -> selectedNames.first().substringBeforeLast('.').ifBlank { selectedNames.first() }
            parentRelativePath.isNotEmpty() -> parentRelativePath.substringAfterLast('/')
            else -> "liteserve-selected"
        }
        val clean = base.replace(Regex("[^a-zA-Z0-9._-]"), "_").trim('_').ifBlank { "archive" }
        return if (clean.endsWith(".zip", ignoreCase = true)) clean else "$clean.zip"
    }
}

class ChunkedOutputStream(private val target: OutputStream) : OutputStream() {
    var totalPayloadBytes: Long = 0L
        private set

    private val singleByte = ByteArray(1)

    override fun write(b: Int) {
        singleByte[0] = b.toByte()
        write(singleByte, 0, 1)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        if (len <= 0) return
        val header = "${Integer.toHexString(len)}\r\n".toByteArray(StandardCharsets.ISO_8859_1)
        target.write(header)
        target.write(b, off, len)
        target.write(CRLF)
        totalPayloadBytes += len
    }

    override fun flush() {
        target.flush()
    }

    fun finish() {
        target.write(END_CHUNK)
        target.flush()
    }

    companion object {
        private val CRLF = "\r\n".toByteArray(StandardCharsets.ISO_8859_1)
        private val END_CHUNK = "0\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1)
    }
}
