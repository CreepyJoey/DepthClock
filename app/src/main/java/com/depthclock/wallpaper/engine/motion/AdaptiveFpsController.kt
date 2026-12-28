package com.depthclock.wallpaper.engine.motion

import com.depthclock.wallpaper.domain.model.FpsMode

/**
 * Computes the ideal frame interval (ms) based on user FPS mode, display refresh rate,
 * sensor motion, animated shader/particles state, and clock seconds visibility.
 */
class AdaptiveFpsController(
    private val idleTimeoutMs: Long = 2_500L
) {
    private var lastActivityMs: Long = 0L

    fun markActive(nowMs: Long) {
        lastActivityMs = nowMs
    }

    /**
     * Returns target frame delay in milliseconds, or [SLEEP_UNTIL_WAKE] when stationary
     * with no active animations (only waking on sensor movement or next clock tick).
     */
    fun computeFrameDelayMs(
        mode: FpsMode,
        displayRefreshHz: Float,
        nowMs: Long,
        isMoving: Boolean,
        hasContinuousAnimation: Boolean,
        showsSeconds: Boolean,
        smoothAnalogSweep: Boolean
    ): Long {
        if (isMoving) {
            lastActivityMs = nowMs
        }
        val safeRefresh = displayRefreshHz.coerceIn(30f, 120f)
        val recentlyActive = (nowMs - lastActivityMs) < idleTimeoutMs

        return when (mode) {
            FpsMode.MAX_REFRESH -> (1000f / safeRefresh).toLong().coerceAtLeast(8L)
            FpsMode.BALANCED_60 -> (1000f / safeRefresh.coerceAtMost(60f)).toLong().coerceAtLeast(16L)
            FpsMode.LOW_POWER_30 -> {
                when {
                    recentlyActive || smoothAnalogSweep -> 33L // ~30 fps
                    hasContinuousAnimation -> 66L // ~15 fps gentle ambient
                    showsSeconds -> 1000L // 1 fps tick
                    else -> SLEEP_UNTIL_WAKE
                }
            }
            FpsMode.ADAPTIVE -> {
                when {
                    recentlyActive -> (1000f / safeRefresh).toLong().coerceAtLeast(8L)
                    smoothAnalogSweep -> 16L // 60 fps smooth sweep
                    hasContinuousAnimation -> 33L // 30 fps idle ambient shader/particles
                    showsSeconds -> 1000L // 1 fps for digital/ticking seconds
                    else -> SLEEP_UNTIL_WAKE // 0 fps until minute tick or tilt
                }
            }
        }
    }

    companion object {
        /** Indicates engine can sleep up to next minute boundary or wake event. */
        const val SLEEP_UNTIL_WAKE = -1L
    }
}
