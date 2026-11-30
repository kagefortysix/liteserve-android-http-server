package com.liteserve.http.model

data class AccessLogEntry(
    val id: Long,
    val timestampMillis: Long,
    val clientIp: String,
    val method: String,
    val path: String,
    val statusCode: Int,
    val responseBytes: Long,
    val durationMs: Long,
    val userAgent: String = "",
    val note: String = ""
)

data class ServerStats(
    val isRunning: Boolean = false,
    val startedAtMillis: Long = 0L,
    val activeConnections: Int = 0,
    val totalRequests: Long = 0L,
    val bytesSent: Long = 0L,
    val bytesReceived: Long = 0L,
    val boundAddress: String = "",
    val boundPort: Int = 8080,
    val rootDescription: String = "",
    val lastError: String? = null
)

data class VirtualFileItem(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long
)
