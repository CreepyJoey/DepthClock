package com.depthclock.wallpaper

import com.depthclock.wallpaper.domain.model.FpsMode
import com.depthclock.wallpaper.engine.motion.AdaptiveFpsController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveFpsControllerTest {

    @Test
    fun adaptiveModeMatches120HzWhileMovingAndSleepsWhenIdleStatic() {
        val ctrl = AdaptiveFpsController(idleTimeoutMs = 2_000L)

        // Active motion at 120Hz -> ~8ms frame interval
        val activeDelay = ctrl.computeFrameDelayMs(
            mode = FpsMode.ADAPTIVE,
            displayRefreshHz = 120f,
            nowMs = 1_000L,
            isMoving = true,
            hasContinuousAnimation = false,
            showsSeconds = false,
            smoothAnalogSweep = false
        )
        assertEquals(8L, activeDelay)

        // Still after idle timeout with no animations or seconds -> sleep until next wake/minute
        val idleStaticDelay = ctrl.computeFrameDelayMs(
            mode = FpsMode.ADAPTIVE,
            displayRefreshHz = 120f,
            nowMs = 5_000L,
            isMoving = false,
            hasContinuousAnimation = false,
            showsSeconds = false,
            smoothAnalogSweep = false
        )
        assertEquals(AdaptiveFpsController.SLEEP_UNTIL_WAKE, idleStaticDelay)

        // Still with digital seconds shown -> 1fps tick
        val secondsDelay = ctrl.computeFrameDelayMs(
            mode = FpsMode.ADAPTIVE,
            displayRefreshHz = 120f,
            nowMs = 5_000L,
            isMoving = false,
            hasContinuousAnimation = false,
            showsSeconds = true,
            smoothAnalogSweep = false
        )
        assertEquals(1000L, secondsDelay)
    }

    @Test
    fun lowPowerModeCapsAt30FpsWhenMoving() {
        val ctrl = AdaptiveFpsController(idleTimeoutMs = 2_000L)
        val delay = ctrl.computeFrameDelayMs(
            mode = FpsMode.LOW_POWER_30,
            displayRefreshHz = 120f,
            nowMs = 1_000L,
            isMoving = true,
            hasContinuousAnimation = true,
            showsSeconds = false,
            smoothAnalogSweep = false
        )
        assertTrue(delay >= 33L)
    }
}
