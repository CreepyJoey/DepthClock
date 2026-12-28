package com.depthclock.wallpaper

import android.app.Application
import com.depthclock.wallpaper.di.AppContainer

class DepthClockApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
