package com.liteserve.http

import android.app.Application
import com.liteserve.http.data.ConfigRepository

class LiteServeApp : Application() {

    lateinit var configRepository: ConfigRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        configRepository = ConfigRepository(this)
        // Ensure default root folder and README.txt exist on first launch
        configRepository.defaultRootDir
    }

    companion object {
        lateinit var instance: LiteServeApp
            private set
    }
}
