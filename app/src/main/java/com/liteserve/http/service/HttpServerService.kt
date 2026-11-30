package com.liteserve.http.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.liteserve.http.LiteServeApp
import com.liteserve.http.MainActivity
import com.liteserve.http.data.ServerRuntimeStore
import com.liteserve.http.i18n.AppStrings
import com.liteserve.http.i18n.StringsRegistry
import com.liteserve.http.model.AccessLogEntry
import com.liteserve.http.server.HttpServerEngine
import com.liteserve.http.server.ServerEventListener
import com.liteserve.http.util.NetworkUtils

class HttpServerService : Service() {

    private var engine: HttpServerEngine? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopServerInternal()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RESTART -> {
                stopServerInternal()
                startServerInternal()
                return START_STICKY
            }
            ACTION_START, null -> {
                if (engine?.isRunning != true) {
                    startServerInternal()
                }
                return START_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    override fun onDestroy() {
        stopServerInternal()
        super.onDestroy()
    }

    private fun currentStrings(): AppStrings {
        val cfg = LiteServeApp.instance.configRepository.config.value
        return StringsRegistry.resolve(cfg.appLanguage)
    }

    private fun startServerInternal() {
        val repo = LiteServeApp.instance.configRepository
        val cfg = repo.config.value.sanitized()
        val strings = StringsRegistry.resolve(cfg.appLanguage)
        val bindHost = NetworkUtils.resolveBindHost(cfg)
        val fileSystem = repo.createActiveFileSystem(cfg)
        val rootLabel = repo.activeRootLabel(cfg, strings)

        val initialNotif = buildNotification("${strings.notifStartingOnPort} ${cfg.port}...", strings)
        startForegroundCompat(initialNotif)

        val newEngine = HttpServerEngine(
            configProvider = { repo.config.value },
            fileSystem = fileSystem,
            listener = object : ServerEventListener {
                override fun onLog(entry: AccessLogEntry) {
                    ServerRuntimeStore.appendLog(entry, repo.config.value.maxLogEntries)
                }

                override fun onStatsUpdated(
                    activeConnections: Int,
                    totalRequests: Long,
                    bytesSent: Long,
                    bytesReceived: Long
                ) {
                    ServerRuntimeStore.updateCounters(
                        activeConnections, totalRequests, bytesSent, bytesReceived
                    )
                }

                override fun onServerError(message: String) {
                    ServerRuntimeStore.setError(message)
                }
            }
        )

        try {
            newEngine.start(bindHost, cfg.port)
            engine = newEngine
            if (cfg.keepWakeLock) {
                acquireLocks()
            }
            ServerRuntimeStore.markStarted(bindHost, newEngine.boundPort, rootLabel)
            val primaryUrl = NetworkUtils.buildAccessUrls(cfg, bindHost, newEngine.boundPort)
                .firstOrNull()?.second ?: "http://$bindHost:${newEngine.boundPort}"
            updateNotification("${strings.notifActivePrefix} • $primaryUrl", strings)
        } catch (e: Exception) {
            val reason = e.message ?: "Failed to start server on $bindHost:${cfg.port}"
            ServerRuntimeStore.markStopped(reason)
            releaseLocks()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun stopServerInternal() {
        runCatching { engine?.stop() }
        engine = null
        releaseLocks()
        ServerRuntimeStore.markStopped(null)
    }

    private fun acquireLocks() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            if (wakeLock == null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LiteServe::ServerWakeLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(12 * 60 * 60 * 1000L)
            }
        }
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            if (wifiLock == null) {
                @Suppress("DEPRECATION")
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(mode, "LiteServe::WifiLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(text: String, strings: AppStrings) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(text, strings))
    }

    private fun buildNotification(contentText: String, strings: AppStrings): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, HttpServerService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle("LiteServe HTTP Server")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, strings.notifStopAction, stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val s = currentStrings()
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                s.notifChannelName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = s.notifChannelDesc
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "liteserve_server_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.liteserve.http.action.START"
        const val ACTION_STOP = "com.liteserve.http.action.STOP"
        const val ACTION_RESTART = "com.liteserve.http.action.RESTART"

        fun start(context: Context) {
            val intent = Intent(context, HttpServerService::class.java).apply { action = ACTION_START }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, HttpServerService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }

        fun restart(context: Context) {
            val intent = Intent(context, HttpServerService::class.java).apply { action = ACTION_RESTART }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
