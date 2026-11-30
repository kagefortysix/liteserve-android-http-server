package com.liteserve.http.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.liteserve.http.data.ConfigRepository

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val repo = ConfigRepository(context.applicationContext)
        if (repo.config.value.autoStartOnBoot) {
            HttpServerService.start(context.applicationContext)
        }
    }
}
