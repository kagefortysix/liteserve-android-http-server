package com.liteserve.http.storage

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.liteserve.http.server.MimeTypes
import java.io.InputStream
import java.io.OutputStream

class SafFileSystem(
    private val context: Context,
    private val treeUri: Uri,
    private val displayName: String
) : VirtualFileSystem {

    override val description: String
        get() = displayName.ifBlank { treeUri.lastPathSegment ?: treeUri.toString() }

    private fun rootDoc(): DocumentFile? = DocumentFile.fromTreeUri(context, treeUri)

    override val isWritable: Boolean
        get() = rootDoc()?.canWrite() == true

    private fun resolveDocument(relativePath: String): DocumentFile? {
        var current = rootDoc() ?: return null
        if (relativePath.isEmpty()) return current
        val segments = relativePath.split('/').filter { it.isNotEmpty() }
        for (seg in segments) {
            if (seg == "." || seg == "..") return null
            current = current.findFile(seg) ?: return null
        }
        return current
    }

    override fun resolve(relativePath: String): VirtualFile? {
        val doc = resolveDocument(relativePath) ?: return null
        if (!doc.exists()) return null
        return SafVirtualFile(context, doc)
    }

    override fun createDirectory(parentRelativePath: String, dirName: String): Boolean {
        val safeName = PathUtils.sanitizeSingleName(dirName) ?: return false
        val parent = resolveDocument(parentRelativePath) ?: return false
        if (!parent.isDirectory) return false
        val existing = parent.findFile(safeName)
        if (existing != null) return existing.isDirectory
        return parent.createDirectory(safeName) != null
    }

    override fun openOutputStreamForUpload(
        parentRelativePath: String,
        requestedName: String,
        overwrite: Boolean
    ): Pair<String, OutputStream>? {
        val safeName = PathUtils.sanitizeSingleName(requestedName) ?: return null
        val parent = resolveDocument(parentRelativePath) ?: return null
        if (!parent.isDirectory) return null

        val finalName = if (overwrite) {
            parent.findFile(safeName)?.delete()
            safeName
        } else {
            PathUtils.generateUniqueName(safeName) { parent.findFile(it) != null }
        }

        val mime = MimeTypes.resolve(finalName).substringBefore(';').trim()
        // Using application/octet-stream prevents Android SAF from auto-appending duplicate extensions
        val createMime = if (mime.contains('/')) "application/octet-stream" else "*/*"
        val created = parent.createFile(createMime, finalName) ?: return null
        val out = try {
            context.contentResolver.openOutputStream(created.uri, "wt")
        } catch (_: Exception) {
            created.delete()
            null
        } ?: return null
        return (created.name ?: finalName) to out
    }

    override fun delete(relativePath: String): Boolean {
        if (relativePath.isEmpty()) return false
        val doc = resolveDocument(relativePath) ?: return false
        return doc.delete()
    }

    private class SafVirtualFile(
        private val context: Context,
        private val doc: DocumentFile
    ) : VirtualFile {
        override val name: String get() = doc.name ?: "unnamed"
        override val isDirectory: Boolean get() = doc.isDirectory
        override val size: Long get() = if (doc.isDirectory) 0L else doc.length()
        override val lastModified: Long get() = doc.lastModified()
        override val exists: Boolean get() = doc.exists()

        override fun listChildren(): List<VirtualFile> {
            return doc.listFiles().map { SafVirtualFile(context, it) }
        }

        override fun openInputStream(): InputStream? {
            if (!doc.exists() || doc.isDirectory) return null
            return try {
                context.contentResolver.openInputStream(doc.uri)
            } catch (_: Exception) {
                null
            }
        }
    }
}
