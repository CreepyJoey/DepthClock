package com.depthclock.wallpaper

import com.depthclock.wallpaper.engine.motion.MotionDampingFilter
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MotionDampingTest {

    @Test
    fun tiltSmoothlyFollowsAndRecenterDriftsBackTowardZero() {
        val filter = MotionDampingFilter(recenterRate = 0.05f)
        filter.onRawTilt(0f, 0f) // establish initial reference
        filter.onRawTilt(0.30f, -0.20f)

        val s1 = filter.step(0.016f, 0.016f, damping = 0.25f, enableAmbient = false, ambientAmount = 0f)
        assertTrue(s1.tiltX > 0.05f)
        assertTrue(s1.tiltY < -0.03f)
        assertTrue(s1.isMoving)

        // Holding steady at new angle should gradually auto-recenter reference
        repeat(80) {
            filter.onRawTilt(0.30f, -0.20f)
            filter.step(0.016f, it * 0.016f, damping = 0.2f, enableAmbient = false, ambientAmount = 0f)
        }
        assertTrue("Expected recentered tiltX near 0, got ${filter.currentX}", abs(filter.currentX) < 0.15f)
    }

    @Test
    fun launcherSwipeOffsetMapsToSignedParallax() {
        val filter = MotionDampingFilter()
        filter.onLauncherSwipeOffset(1.0f)
        var state = filter.step(0.016f, 0.1f, damping = 0.4f, enableAmbient = false, ambientAmount = 0f)
        repeat(15) {
            state = filter.step(0.016f, 0.1f + it * 0.016f, damping = 0.4f, enableAmbient = false, ambientAmount = 0f)
        }
        assertTrue(state.swipeOffsetX > 0.85f)

        val inverted = state.combinedX(gyroWeight = 0f, swipeWeight = 1f, ambientWeight = 0f, invert = true)
        assertTrue(inverted < -0.85f)
    }
}
