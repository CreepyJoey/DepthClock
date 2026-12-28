package com.depthclock.wallpaper.service

import android.app.WallpaperColors
import android.content.Context
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.service.wallpaper.WallpaperService
import android.view.Display
import android.view.SurfaceHolder
import com.depthclock.wallpaper.DepthClockApplication
import com.depthclock.wallpaper.domain.model.StarterPresets
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import com.depthclock.wallpaper.engine.gl.DepthClockRenderer
import com.depthclock.wallpaper.engine.motion.MotionSensorController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Android Live Wallpaper service supporting both Home Screen and Lock Screen,
 * live configuration hot-reloading, Material You WallpaperColors, launcher scroll parallax,
 * gyroscope tilt, and Lock Screen clock overlap prevention.
 */
class DepthClockWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = DepthClockEngine()

    inner class DepthClockEngine : Engine() {

        private val container by lazy { (application as DepthClockApplication).container }
        private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        private lateinit var motionController: MotionSensorController
        private lateinit var renderer: DepthClockRenderer
        private lateinit var lockScreenMonitor: LockScreenMonitor

        private var renderThread: EglWallpaperThread? = null
        private var weatherJob: Job? = null
        private var activeConfig: WallpaperConfig = StarterPresets.mountainDusk()
        private var isVisible = false

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setOffsetNotificationsEnabled(true)

            motionController = MotionSensorController(this@DepthClockWallpaperService)
            renderer = DepthClockRenderer(
                assetStorage = container.assetStorage,
                complicationsProvider = container.complicationsProvider
            )
            lockScreenMonitor = LockScreenMonitor(this@DepthClockWallpaperService) { locked ->
                renderThread?.updateLockScreenLocked(locked)
            }

            engineScope.launch {
                container.presetRepository.ensureStarterPresetsSeeded()
                container.presetRepository.observeActivePreset().collectLatest { cfg ->
                    activeConfig = cfg
                    renderThread?.updateConfig(cfg)
                    runCatching { notifyColorsChanged() }
                }
            }

            engineScope.launch {
                container.settingsStore.settingsFlow.collectLatest { settings ->
                    renderThread?.updateFpsMode(settings.fpsMode)
                    refreshWeatherIfNeeded(settings.weatherUseFahrenheit)
                }
            }
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            renderThread?.shutdown()
            renderThread = EglWallpaperThread(
                surfaceHolder = holder,
                renderer = renderer,
                motionController = motionController,
                displayRefreshHzProvider = { resolveDisplayRefreshHz() }
            ).also { thread ->
                thread.updateConfig(activeConfig)
                thread.updateLockScreenLocked(lockScreenMonitor.isLocked())
                thread.setVisible(isVisible)
                thread.start()
            }
            lockScreenMonitor.start()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            renderThread?.onSurfaceSizeChanged(width, height)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            isVisible = visible
            if (visible) {
                motionController.resetPose()
                if (activeConfig.motion.enableGyroscope) {
                    motionController.start(highRate = true)
                }
                renderThread?.updateLockScreenLocked(lockScreenMonitor.isLocked())
                renderThread?.setVisible(true)
            } else {
                motionController.stop()
                renderThread?.setVisible(false)
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int
        ) {
            super.onOffsetsChanged(xOffset, yOffset, xOffsetStep, yOffsetStep, xPixelOffset, yPixelOffset)
            motionController.onLauncherSwipe(xOffset)
            renderThread?.requestWake()
        }

        override fun onComputeColors(): WallpaperColors {
            val primary = Color.valueOf(activeConfig.scene.primaryColor.toInt())
            val secondary = Color.valueOf(activeConfig.scene.secondaryColor.toInt())
            val accent = Color.valueOf(activeConfig.scene.accentColor.toInt())
            return WallpaperColors(primary, secondary, accent)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            motionController.stop()
            lockScreenMonitor.stop()
            renderThread?.shutdown()
            renderThread = null
        }

        override fun onDestroy() {
            super.onDestroy()
            motionController.stop()
            lockScreenMonitor.stop()
            renderThread?.shutdown()
            renderThread = null
            engineScope.cancel()
        }

        private fun refreshWeatherIfNeeded(useFahrenheit: Boolean) {
            weatherJob?.cancel()
            weatherJob = engineScope.launch(Dispatchers.IO) {
                val snapshot = container.openMeteoClient.getWeather(forceRefresh = false)
                container.complicationsProvider.updateWeather(snapshot, useFahrenheit)
                renderThread?.requestWake()
            }
        }

        private fun resolveDisplayRefreshHz(): Float {
            val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
            return display?.refreshRate?.coerceIn(30f, 120f) ?: 60f
        }
    }
}
