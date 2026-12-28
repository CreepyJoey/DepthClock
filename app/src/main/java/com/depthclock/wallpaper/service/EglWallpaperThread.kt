package com.depthclock.wallpaper.service

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.view.SurfaceHolder
import com.depthclock.wallpaper.domain.model.ClockType
import com.depthclock.wallpaper.domain.model.FpsMode
import com.depthclock.wallpaper.domain.model.SceneSourceType
import com.depthclock.wallpaper.domain.model.StarterPresets
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import com.depthclock.wallpaper.engine.gl.DepthClockRenderer
import com.depthclock.wallpaper.engine.motion.AdaptiveFpsController
import com.depthclock.wallpaper.engine.motion.MotionSensorController

/**
 * Dedicated EGL14 + OpenGL ES 3.0 render thread for [DepthClockWallpaperService].
 * Sleeps with zero CPU/GPU wakeups when invisible and throttles intelligently using [AdaptiveFpsController].
 */
class EglWallpaperThread(
    private val surfaceHolder: SurfaceHolder,
    private val renderer: DepthClockRenderer,
    private val motionController: MotionSensorController,
    private val displayRefreshHzProvider: () -> Float
) : Thread("DepthClock-EGL") {

    private val lock = Object()
    private val fpsController = AdaptiveFpsController()

    @Volatile private var running = true
    @Volatile private var visible = false
    @Volatile private var pendingWidth = 0
    @Volatile private var pendingHeight = 0
    @Volatile private var sizeDirty = false
    @Volatile private var currentConfig: WallpaperConfig = StarterPresets.mountainDusk()
    @Volatile private var fpsMode: FpsMode = FpsMode.ADAPTIVE

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    fun setVisible(isVisible: Boolean) {
        synchronized(lock) {
            visible = isVisible
            if (isVisible) {
                fpsController.markActive(System.currentTimeMillis())
                lock.notifyAll()
            }
        }
    }

    fun onSurfaceSizeChanged(width: Int, height: Int) {
        synchronized(lock) {
            pendingWidth = width
            pendingHeight = height
            sizeDirty = true
            fpsController.markActive(System.currentTimeMillis())
            lock.notifyAll()
        }
    }

    fun updateConfig(config: WallpaperConfig) {
        synchronized(lock) {
            currentConfig = config
            renderer.updateConfig(config)
            fpsController.markActive(System.currentTimeMillis())
            lock.notifyAll()
        }
    }

    fun updateFpsMode(mode: FpsMode) {
        synchronized(lock) {
            fpsMode = mode
            fpsController.markActive(System.currentTimeMillis())
            lock.notifyAll()
        }
    }

    fun updateLockScreenLocked(locked: Boolean) {
        synchronized(lock) {
            renderer.updateLockScreenLocked(locked)
            fpsController.markActive(System.currentTimeMillis())
            lock.notifyAll()
        }
    }

    fun requestWake() {
        synchronized(lock) {
            fpsController.markActive(System.currentTimeMillis())
            lock.notifyAll()
        }
    }

    fun shutdown() {
        synchronized(lock) {
            running = false
            lock.notifyAll()
        }
        runCatching { join(1500) }
    }

    override fun run() {
        if (!initEgl()) {
            releaseEgl()
            return
        }

        try {
            renderer.initGlResources()
            var lastStepMs = System.currentTimeMillis()
            var elapsedMotionSec = 0f

            while (running) {
                synchronized(lock) {
                    while (running && !visible) {
                        runCatching { lock.wait() }
                    }
                    if (running && sizeDirty && pendingWidth > 0 && pendingHeight > 0) {
                        renderer.resize(pendingWidth, pendingHeight)
                        sizeDirty = false
                    }
                }
                if (!running) break

                val nowMs = System.currentTimeMillis()
                val dtSec = ((nowMs - lastStepMs) / 1000f).coerceIn(0.004f, 0.08f)
                lastStepMs = nowMs
                elapsedMotionSec += dtSec

                val cfg = currentConfig
                val motion = motionController.step(
                    dtSeconds = dtSec,
                    elapsedSeconds = elapsedMotionSec,
                    damping = cfg.motion.damping,
                    enableAmbient = cfg.motion.enableAmbientDrift,
                    ambientAmount = cfg.motion.ambientDriftAmount
                )
                renderer.updateMotion(motion)
                renderer.renderFrame()
                EGL14.eglSwapBuffers(eglDisplay, eglSurface)

                val hasContinuousAnim = (cfg.scene.sourceType == SceneSourceType.PROCEDURAL_SHADER && cfg.scene.animationSpeed > 0.02f) ||
                    cfg.fx.enableParticles ||
                    (cfg.motion.enableAmbientDrift && cfg.motion.ambientDriftAmount > 0.02f)

                val smoothSweep = cfg.clock.enabled &&
                    cfg.clock.type == ClockType.ANALOG &&
                    cfg.clock.showSeconds &&
                    cfg.clock.smoothAnalogSweep

                val frameDelayMs = fpsController.computeFrameDelayMs(
                    mode = fpsMode,
                    displayRefreshHz = displayRefreshHzProvider(),
                    nowMs = nowMs,
                    isMoving = motion.isMoving,
                    hasContinuousAnimation = hasContinuousAnim,
                    showsSeconds = cfg.clock.enabled && cfg.clock.showSeconds,
                    smoothAnalogSweep = smoothSweep
                )

                val sleepMs = if (frameDelayMs == AdaptiveFpsController.SLEEP_UNTIL_WAKE) {
                    // Wake exactly at next minute boundary so digital/analog clock never lags
                    val msPastMinute = nowMs % 60_000L
                    (60_000L - msPastMinute + 30L).coerceIn(250L, 60_000L)
                } else {
                    val spent = System.currentTimeMillis() - nowMs
                    (frameDelayMs - spent).coerceAtLeast(1L)
                }

                synchronized(lock) {
                    if (running && visible) {
                        runCatching { lock.wait(sleepMs) }
                    }
                }
            }
        } finally {
            renderer.release()
            releaseEgl()
        }
    }

    private fun initEgl(): Boolean {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false

        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

        val configAttribs = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT or 0x00000040, // EGL_OPENGL_ES3_BIT_KHR
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_NONE
        )

        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] <= 0) {
            return false
        }
        val eglConfig = configs[0] ?: return false

        val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
        if (eglContext == EGL14.EGL_NO_CONTEXT) return false

        val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, surfaceHolder, surfaceAttribs, 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) return false

        return EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
    }

    private fun releaseEgl() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, eglSurface)
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext)
            }
            EGL14.eglTerminate(eglDisplay)
        }
        eglSurface = EGL14.EGL_NO_SURFACE
        eglContext = EGL14.EGL_NO_CONTEXT
        eglDisplay = EGL14.EGL_NO_DISPLAY
    }
}
