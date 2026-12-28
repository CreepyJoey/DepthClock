package com.depthclock.wallpaper.engine.motion

import kotlin.math.abs
import kotlin.math.sin

/**
 * Immutable snapshot of normalized 3D parallax inputs for a single rendered frame.
 * All tilt/offset coordinates are normalized to approximately [-1f, 1f].
 */
data class MotionState(
    val tiltX: Float = 0f,
    val tiltY: Float = 0f,
    val swipeOffsetX: Float = 0f,
    val ambientX: Float = 0f,
    val ambientY: Float = 0f,
    val isMoving: Boolean = false
) {
    /** Combined horizontal parallax vector in [-1.5, 1.5]. */
    fun combinedX(
        gyroWeight: Float,
        swipeWeight: Float,
        ambientWeight: Float,
        invert: Boolean
    ): Float {
        val raw = (tiltX * gyroWeight) + (swipeOffsetX * swipeWeight) + (ambientX * ambientWeight)
        return (if (invert) -raw else raw).coerceIn(-1.5f, 1.5f)
    }

    /** Combined vertical parallax vector in [-1.5, 1.5]. */
    fun combinedY(
        gyroWeight: Float,
        ambientWeight: Float,
        invert: Boolean
    ): Float {
        val raw = (tiltY * gyroWeight) + (ambientY * ambientWeight)
        return (if (invert) -raw else raw).coerceIn(-1.5f, 1.5f)
    }
}

/**
 * Pure-Kotlin damped spring / low-pass smoother for gyroscope tilt with gradual neutral auto-recentering.
 * Easily unit-testable without Android sensor hardware.
 */
class MotionDampingFilter(
    private val recenterRate: Float = 0.015f,
    private val motionEpsilon: Float = 0.0025f
) {
    private var referenceX: Float = 0f
    private var referenceY: Float = 0f
    private var initialized: Boolean = false

    var currentX: Float = 0f
        private set
    var currentY: Float = 0f
        private set
    var targetX: Float = 0f
        private set
    var targetY: Float = 0f
        private set
    var swipeX: Float = 0f
        private set
    private var targetSwipeX: Float = 0f

    fun reset() {
        initialized = false
        referenceX = 0f
        referenceY = 0f
        currentX = 0f
        currentY = 0f
        targetX = 0f
        targetY = 0f
    }

    /** Feed raw normalized device pitch/roll angles in radians. */
    fun onRawTilt(rawX: Float, rawY: Float) {
        if (!initialized) {
            referenceX = rawX
            referenceY = rawY
            initialized = true
        } else {
            // Slowly drift neutral pose toward current holding angle so wallpaper stays centered
            referenceX += (rawX - referenceX) * recenterRate
            referenceY += (rawY - referenceY) * recenterRate
        }
        // ~25 deg (~0.44 rad) corresponds to full parallax excursion
        targetX = ((rawX - referenceX) / 0.44f).coerceIn(-1f, 1f)
        targetY = ((rawY - referenceY) / 0.44f).coerceIn(-1f, 1f)
    }

    /** Feed Android launcher horizontal scroll offset in [0f, 1f]. */
    fun onLauncherSwipeOffset(xOffset: Float) {
        targetSwipeX = ((xOffset.coerceIn(0f, 1f) - 0.5f) * 2f)
    }

    /** Advance filter by [dtSeconds] using smoothing factor [damping] in (0, 1]. */
    fun step(
        dtSeconds: Float,
        elapsedSeconds: Float,
        damping: Float,
        enableAmbient: Boolean,
        ambientAmount: Float
    ): MotionState {
        val alpha = (damping.coerceIn(0.02f, 0.5f) * (dtSeconds * 60f).coerceIn(0.25f, 3.0f))
            .coerceIn(0.01f, 1f)

        val prevX = currentX
        val prevY = currentY
        val prevSwipe = swipeX

        currentX += (targetX - currentX) * alpha
        currentY += (targetY - currentY) * alpha
        swipeX += (targetSwipeX - swipeX) * (alpha * 1.25f).coerceAtMost(1f)

        val ambX = if (enableAmbient) sin(elapsedSeconds * 0.45f) * 0.35f * ambientAmount else 0f
        val ambY = if (enableAmbient) sin(elapsedSeconds * 0.31f + 1.1f) * 0.25f * ambientAmount else 0f

        val moving = abs(currentX - prevX) > motionEpsilon ||
            abs(currentY - prevY) > motionEpsilon ||
            abs(swipeX - prevSwipe) > motionEpsilon ||
            abs(targetX - currentX) > motionEpsilon * 2f ||
            abs(targetY - currentY) > motionEpsilon * 2f

        return MotionState(
            tiltX = currentX,
            tiltY = currentY,
            swipeOffsetX = swipeX,
            ambientX = ambX,
            ambientY = ambY,
            isMoving = moving
        )
    }
}
