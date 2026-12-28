package com.depthclock.wallpaper

import com.depthclock.wallpaper.depth.DepthFieldSynthesizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DepthFieldSynthesizerTest {

    @Test
    fun synthesizedDepthPlacesForegroundNearerThanBackground() {
        val w = 32
        val h = 32
        val mask = FloatArray(w * h)
        // Put foreground subject block in center
        for (y in 10 until 22) {
            for (x in 10 until 22) {
                mask[y * w + x] = 1f
            }
        }

        val depth = DepthFieldSynthesizer.synthesize(mask, w, h, blurPasses = 2)
        assertEquals(w * h, depth.size)
        assertTrue(depth.all { it in 0f..1f })

        val fgCenter = depth[16 * w + 16]
        val bgTopSky = depth[1 * w + 1]
        assertTrue("Expected foreground ($fgCenter) > background ($bgTopSky)", fgCenter > bgTopSky + 0.4f)
    }

    @Test
    fun fallbackSaliencyMaskProducesValidConfidenceRange() {
        val mask = DepthFieldSynthesizer.fallbackCenterSaliencyMask(40, 60)
        assertEquals(2400, mask.size)
        assertTrue(mask.all { it in 0f..1f })
        assertTrue(mask[43 * 40 + 20] > 0.8f) // bottom-center foreground
        assertTrue(mask[2 * 40 + 2] < 0.05f)   // top-left corner background
    }
}
