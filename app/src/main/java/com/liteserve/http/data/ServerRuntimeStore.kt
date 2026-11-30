package com.liteserve.http.data

import com.liteserve.http.model.AccessLogEntry
import com.liteserve.http.model.ServerStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.ArrayDeque

object ServerRuntimeStore {

    private val _stats = MutableStateFlow(ServerStats())
    val stats: StateFlow<ServerStats> = _stats.asStateFlow()

    private val _logs = MutableStateFlow<List<AccessLogEntry>>(emptyList())
    val logs: StateFlow<List<AccessLogEntry>> = _logs.asStateFlow()

    private val _logsPaused = MutableStateFlow(false)
    val logsPaused: StateFlow<Boolean> = _logsPaused.asStateFlow()

    private val logLock = Any()
    private val logDeque = ArrayDeque<AccessLogEntry>()

    fun markStarted(boundAddress: String, boundPort: Int, rootDescription: String) {
        _stats.value = ServerStats(
            isRunning = true,
            startedAtMillis = System.currentTimeMillis(),
            activeConnections = 0,
            totalRequests = 0,
            bytesSent = 0,
            bytesReceived = 0,
            boundAddress = boundAddress,
            boundPort = boundPort,
            rootDescription = rootDescription,
            lastError = null
        )
    }

    fun markStopped(error: String? = null) {
        _stats.update {
            it.copy(
                isRunning = false,
                activeConnections = 0,
                lastError = error
            )
        }
    }

    fun updateCounters(activeConnections: Int, totalRequests: Long, bytesSent: Long, bytesReceived: Long) {
        _stats.update {
            it.copy(
                activeConnections = activeConnections,
                totalRequests = totalRequests,
                bytesSent = bytesSent,
                bytesReceived = bytesReceived
            )
        }
    }

    fun setError(message: String) {
        _stats.update { it.copy(lastError = message) }
    }

    fun appendLog(entry: AccessLogEntry, maxEntries: Int) {
        if (_logsPaused.value) return
        val snapshot: List<AccessLogEntry>
        synchronized(logLock) {
            logDeque.addFirst(entry)
            while (logDeque.size > maxEntries.coerceAtLeast(50)) {
                logDeque.removeLast()
            }
            snapshot = ArrayList(logDeque)
        }
        _logs.value = snapshot
    }

    fun clearLogs() {
        synchronized(logLock) {
            logDeque.clear()
        }
        _logs.value = emptyList()
    }

    fun toggleLogsPaused() {
        _logsPaused.update { !it }
    }
}
