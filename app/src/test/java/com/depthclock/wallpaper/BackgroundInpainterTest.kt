package com.depthclock.wallpaper

import com.depthclock.wallpaper.depth.BackgroundInpainter
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundInpainterTest {

    @Test
    fun inpaintsMaskedSubjectWithSurroundingBackgroundColor() {
        val w = 32
        val h = 32
        val bgColor = (0xFF shl 24) or (16 shl 16) or (96 shl 8) or 120 // dark teal
        val fgColor = (0xFF shl 24) or (240 shl 16) or (30 shl 8) or 30 // bright red subject

        val pixels = IntArray(w * h) { bgColor }
        val mask = FloatArray(w * h) { 0f }

        // Place bright red subject box in center
        for (y in 10 until 22) {
            for (x in 10 until 22) {
                pixels[y * w + x] = fgColor
                mask[y * w + x] = 1f
            }
        }

        val inpainted = BackgroundInpainter.inpaint(
            pixels = pixels,
            maskConfidence = mask,
            width = w,
            height = h,
            maskThreshold = 0.25f,
            dilateRadius = 2
        )

        // Center pixel should now closely match surrounding dark teal background, not bright red!
        val center = inpainted[16 * w + 16]
        val r = (center shr 16) and 0xFF
        val g = (center shr 8) and 0xFF
        val b = center and 0xFF
        assertTrue("Expected red channel near 16, got $r", r < 35)
        assertTrue("Expected green channel near 96, got $g", g in 75..115)
        assertTrue("Expected blue channel near 120, got $b", b in 100..140)
    }
}
