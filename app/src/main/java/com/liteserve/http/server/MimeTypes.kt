package com.liteserve.http.server

object MimeTypes {
    private val defaultMap = mapOf(
        // Web & Text
        "html" to "text/html; charset=utf-8",
        "htm" to "text/html; charset=utf-8",
        "css" to "text/css; charset=utf-8",
        "js" to "application/javascript; charset=utf-8",
        "mjs" to "application/javascript; charset=utf-8",
        "json" to "application/json; charset=utf-8",
        "xml" to "application/xml; charset=utf-8",
        "txt" to "text/plain; charset=utf-8",
        "md" to "text/markdown; charset=utf-8",
        "csv" to "text/csv; charset=utf-8",
        "yaml" to "text/yaml; charset=utf-8",
        "yml" to "text/yaml; charset=utf-8",
        "toml" to "text/plain; charset=utf-8",
        "ini" to "text/plain; charset=utf-8",
        "log" to "text/plain; charset=utf-8",
        "wasm" to "application/wasm",

        // Images
        "png" to "image/png",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "gif" to "image/gif",
        "webp" to "image/webp",
        "svg" to "image/svg+xml",
        "ico" to "image/x-icon",
        "bmp" to "image/bmp",
        "avif" to "image/avif",

        // Audio
        "mp3" to "audio/mpeg",
        "wav" to "audio/wav",
        "ogg" to "audio/ogg",
        "m4a" to "audio/mp4",
        "flac" to "audio/flac",
        "aac" to "audio/aac",
        "opus" to "audio/opus",

        // Video
        "mp4" to "video/mp4",
        "webm" to "video/webm",
        "mkv" to "video/x-matroska",
        "mov" to "video/quicktime",
        "avi" to "video/x-msvideo",
        "m3u8" to "application/vnd.apple.mpegurl",
        "ts" to "video/mp2t",

        // Fonts
        "woff" to "font/woff",
        "woff2" to "font/woff2",
        "ttf" to "font/ttf",
        "otf" to "font/otf",

        // Documents & Archives
        "pdf" to "application/pdf",
        "zip" to "application/zip",
        "gz" to "application/gzip",
        "tar" to "application/x-tar",
        "7z" to "application/x-7z-compressed",
        "rar" to "application/vnd.rar",
        "apk" to "application/vnd.android.package-archive",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    )

    fun resolve(fileName: String, customMimeTypes: Map<String, String> = emptyMap()): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty()) return "application/octet-stream"
        for ((k, v) in customMimeTypes) {
            if (k.trimStart('.').lowercase() == ext && v.isNotBlank()) {
                return v.trim()
            }
        }
        return defaultMap[ext] ?: "application/octet-stream"
    }

    fun isCompressible(mimeType: String): Boolean {
        val lower = mimeType.lowercase().substringBefore(';').trim()
        return lower.startsWith("text/") ||
            lower == "application/javascript" ||
            lower == "application/json" ||
            lower == "application/xml" ||
            lower == "image/svg+xml" ||
            lower == "application/wasm"
    }
}
