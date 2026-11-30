package com.liteserve.http.storage

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

class LocalFileSystem(private val rootDir: File) : VirtualFileSystem {

    private val canonicalRoot: File = rootDir.canonicalFile

    override val description: String
        get() = rootDir.absolutePath

    override val isWritable: Boolean
        get() = rootDir.exists() && rootDir.canWrite()

    private fun resolveSafeFile(relativePath: String): File? {
        val target = if (relativePath.isEmpty()) canonicalRoot else File(canonicalRoot, relativePath)
        val canonical = try {
            target.canonicalFile
        } catch (_: Exception) {
            return null
        }
        val rootPath = canonicalRoot.path
        val targetPath = canonical.path
        if (targetPath != rootPath && !targetPath.startsWith(rootPath + File.separator)) {
            return null
        }
        return canonical
    }

    override fun resolve(relativePath: String): VirtualFile? {
        val file = resolveSafeFile(relativePath) ?: return null
        if (!file.exists()) return null
        return LocalVirtualFile(file)
    }

    override fun createDirectory(parentRelativePath: String, dirName: String): Boolean {
        val safeName = PathUtils.sanitizeSingleName(dirName) ?: return false
        val parent = resolveSafeFile(parentRelativePath) ?: return false
        if (!parent.exists() || !parent.isDirectory) return false
        val target = File(parent, safeName)
        val canonical = try {
            target.canonicalFile
        } catch (_: Exception) {
            return false
        }
        if (!canonical.path.startsWith(canonicalRoot.path + File.separator)) return false
        return if (canonical.exists()) canonical.isDirectory else canonical.mkdir()
    }

    override fun openOutputStreamForUpload(
        parentRelativePath: String,
        requestedName: String,
        overwrite: Boolean
    ): Pair<String, OutputStream>? {
        val safeName = PathUtils.sanitizeSingleName(requestedName) ?: return null
        val parent = resolveSafeFile(parentRelativePath) ?: return null
        if (!parent.exists() || !parent.isDirectory) return null
        val finalName = if (overwrite) {
            safeName
        } else {
            PathUtils.generateUniqueName(safeName) { File(parent, it).exists() }
        }
        val target = File(parent, finalName)
        val canonical = try {
            target.canonicalFile
        } catch (_: Exception) {
            return null
        }
        if (!canonical.path.startsWith(canonicalRoot.path + File.separator)) return null
        return try {
            finalName to FileOutputStream(canonical, false)
        } catch (_: Exception) {
            null
        }
    }

    override fun delete(relativePath: String): Boolean {
        if (relativePath.isEmpty()) return false
        val target = resolveSafeFile(relativePath) ?: return false
        if (!target.exists() || target == canonicalRoot) return false
        return target.deleteRecursively()
    }

    private class LocalVirtualFile(private val file: File) : VirtualFile {
        override val name: String get() = file.name
        override val isDirectory: Boolean get() = file.isDirectory
        override val size: Long get() = if (file.isDirectory) 0L else file.length()
        override val lastModified: Long get() = file.lastModified()
        override val exists: Boolean get() = file.exists()

        override fun listChildren(): List<VirtualFile> {
            val list = file.listFiles() ?: return emptyList()
            return list.map { LocalVirtualFile(it) }
        }

        override fun openInputStream(): InputStream? {
            if (!file.exists() || file.isDirectory) return null
            return try {
                FileInputStream(file)
            } catch (_: Exception) {
                null
            }
        }
    }
}
