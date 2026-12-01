package com.xiaomi.vela.hapticmusic

import android.app.Application
import com.jakewharton.timber.Timber

class HapticMusicApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // 初始化日志
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
    }
}