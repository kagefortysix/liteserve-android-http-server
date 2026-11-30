package com.liteserve.http.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val dateTimeFormat = SimpleDateFormat("dd MMM, HH:mm", Locale.US)

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatUptime(startedAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (startedAtMillis <= 0L) return "00:00:00"
        val totalSec = ((nowMillis - startedAtMillis) / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
    }

    fun formatTime(millis: Long): String = synchronized(timeFormat) {
        timeFormat.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String = synchronized(dateTimeFormat) {
        if (millis <= 0L) "—" else dateTimeFormat.format(Date(millis))
    }
}
