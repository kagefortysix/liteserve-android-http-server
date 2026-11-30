package com.liteserve.http.storage

import com.liteserve.http.model.VirtualFileItem
import java.io.InputStream
import java.io.OutputStream

interface VirtualFile {
    val name: String
    val isDirectory: Boolean
    val size: Long
    val lastModified: Long
    val exists: Boolean

    fun listChildren(): List<VirtualFile>
    fun openInputStream(): InputStream?
    fun toItem(): VirtualFileItem = VirtualFileItem(
        name = name,
        isDirectory = isDirectory,
        size = size,
        lastModified = lastModified
    )
}

interface VirtualFileSystem {
    val description: String
    val isWritable: Boolean

    /**
     * Resolves a normalized relative path (e.g. "", "docs", "docs/readme.txt").
     * Returns null if not found or invalid.
     */
    fun resolve(relativePath: String): VirtualFile?

    /**
     * Creates a new directory under [parentRelativePath].
     */
    fun createDirectory(parentRelativePath: String, dirName: String): Boolean

    /**
     * Opens an output stream for creating/overwriting a file inside [parentRelativePath].
     * Returns the final created filename and stream, or null on failure.
     */
    fun openOutputStreamForUpload(
        parentRelativePath: String,
        requestedName: String,
        overwrite: Boolean
    ): Pair<String, OutputStream>?

    /**
     * Deletes a file or directory at [relativePath]. Cannot delete root ("").
     */
    fun delete(relativePath: String): Boolean
}

object PathUtils {
    /**
     * Normalizes an HTTP request path into safe relative segments.
     * Returns null if path traversal ("..") or illegal characters are detected.
     */
    fun normalizeRelativePath(rawPath: String): String? {
        if (rawPath.contains('\u0000') || rawPath.contains('\\')) return null
        val trimmed = rawPath.trimStart('/')
        if (trimmed.isEmpty()) return ""
        val parts = trimmed.split('/')
        val clean = ArrayList<String>(parts.size)
        for (part in parts) {
            when (part) {
                "", "." -> continue
                ".." -> return null
                else -> clean.add(part)
            }
        }
        return clean.joinToString("/")
    }

    fun sanitizeSingleName(rawName: String): String? {
        val base = rawName.substringAfterLast('/').substringAfterLast('\\').trim()
        if (base.isEmpty() || base == "." || base == "..") return null
        if (base.contains('\u0000')) return null
        return base
    }

    fun generateUniqueName(requestedName: String, existsCheck: (String) -> Boolean): String {
        if (!existsCheck(requestedName)) return requestedName
        val dotIndex = requestedName.lastIndexOf('.')
        val (stem, ext) = if (dotIndex > 0) {
            requestedName.substring(0, dotIndex) to requestedName.substring(dotIndex)
        } else {
            requestedName to ""
        }
        var counter = 1
        while (counter < 10_000) {
            val candidate = "$stem ($counter)$ext"
            if (!existsCheck(candidate)) return candidate
            counter++
        }
        return "${stem}_${System.currentTimeMillis()}$ext"
    }
}
