package com.depthclock.wallpaper.di

import android.content.Context
import com.depthclock.wallpaper.data.PresetRepository
import com.depthclock.wallpaper.data.bundle.PresetBundleManager
import com.depthclock.wallpaper.data.local.AssetStorageManager
import com.depthclock.wallpaper.data.local.DepthClockDatabase
import com.depthclock.wallpaper.data.local.SettingsStore
import com.depthclock.wallpaper.data.weather.OpenMeteoClient
import com.depthclock.wallpaper.depth.DepthEstimator
import com.depthclock.wallpaper.depth.HybridDepthEstimator
import com.depthclock.wallpaper.engine.clock.DeviceComplicationsProvider

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: DepthClockDatabase by lazy { DepthClockDatabase.build(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val assetStorage: AssetStorageManager by lazy { AssetStorageManager(appContext.filesDir) }
    val bundleManager: PresetBundleManager by lazy { PresetBundleManager(assetStorage) }

    val presetRepository: PresetRepository by lazy {
        PresetRepository(
            presetDao = database.presetDao(),
            settingsStore = settingsStore,
            assetStorage = assetStorage,
            bundleManager = bundleManager
        )
    }

    val openMeteoClient: OpenMeteoClient by lazy { OpenMeteoClient(settingsStore) }
    val depthEstimator: DepthEstimator by lazy { HybridDepthEstimator(appContext) }
    val complicationsProvider: DeviceComplicationsProvider by lazy {
        DeviceComplicationsProvider(appContext)
    }
}
