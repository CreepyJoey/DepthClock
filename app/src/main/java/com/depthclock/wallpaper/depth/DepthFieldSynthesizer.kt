package com.depthclock.wallpaper.depth

import kotlin.math.sqrt

/**
 * Pure-Kotlin fast multi-plane feathered depth-field synthesizer.
 * Converts a foreground subject confidence mask [0f..1f] + vertical perspective prior
 * into a smooth continuous depth map [0f..1f] (0 = far background, 1 = close foreground)
 * for continuous 3D parallax displacement without bundling heavy TFLite model weights.
 */
object DepthFieldSynthesizer {

    /**
     * Synthesizes a smooth continuous depth map in [0f..1f] from [maskConfidence] (size width * height).
     */
    fun synthesize(
        maskConfidence: FloatArray,
        width: Int,
        height: Int,
        blurPasses: Int = 2
    ): FloatArray {
        require(maskConfidence.size == width * height) {
            "maskConfidence length (${maskConfidence.size}) must equal width*height (${width * height})"
        }
        val size = width * height
        val depth = FloatArray(size)

        // Combine foreground confidence with natural vertical ground-to-sky depth prior:
        // lower portion of frame tends to be nearer than upper sky region.
        for (y in 0 until height) {
            val verticalPrior = (y.toFloat() / (height - 1).coerceAtLeast(1)) * 0.34f
            val rowOffset = y * width
            for (x in 0 until width) {
                val fg = maskConfidence[rowOffset + x].coerceIn(0f, 1f)
                val bgDepth = (0.12f + verticalPrior).coerceIn(0.05f, 0.48f)
                val fgDepth = 0.72f + fg * 0.28f
                depth[rowOffset + x] = bgDepth * (1f - fg) + fgDepth * fg
            }
        }

        // Fast separable box-blur passes to soften depth discontinuities and prevent UV tearing
        var src = depth
        var dst = FloatArray(size)
        val radius = 3
        repeat(blurPasses.coerceIn(0, 4)) {
            horizontalBoxBlur(src, dst, width, height, radius)
            verticalBoxBlur(dst, src, width, height, radius)
        }
        return src
    }

    /**
     * Fallback saliency confidence mask when ML Kit Subject Segmentation is unavailable
     * (e.g. emulator without Play Services or non-subject abstract photo):
     * soft bottom-center foreground silhouette prior.
     */
    fun fallbackCenterSaliencyMask(width: Int, height: Int): FloatArray {
        val out = FloatArray(width * height)
        val cx = width * 0.5f
        val cy = height * 0.72f
        val rx = width * 0.36f
        val ry = height * 0.38f

        for (y in 0 until height) {
            val dy = (y - cy) / ry.coerceAtLeast(1f)
            val rowOffset = y * width
            for (x in 0 until width) {
                val dx = (x - cx) / rx.coerceAtLeast(1f)
                val dist = sqrt(dx * dx + dy * dy)
                val conf = ((1.05f - dist) / 0.35f).coerceIn(0f, 1f)
                out[rowOffset + x] = conf
            }
        }
        return out
    }

    private fun horizontalBoxBlur(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int) {
        val inv = 1f / (2 * r + 1)
        for (y in 0 until h) {
            val row = y * w
            var sum = 0f
            for (k in -r..r) {
                sum += src[row + k.coerceIn(0, w - 1)]
            }
            for (x in 0 until w) {
                dst[row + x] = sum * inv
                val removeIdx = (x - r).coerceIn(0, w - 1)
                val addIdx = (x + r + 1).coerceIn(0, w - 1)
                sum += src[row + addIdx] - src[row + removeIdx]
            }
        }
    }

    private fun verticalBoxBlur(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int) {
        val inv = 1f / (2 * r + 1)
        for (x in 0 until w) {
            var sum = 0f
            for (k in -r..r) {
                sum += src[k.coerceIn(0, h - 1) * w + x]
            }
            for (y in 0 until h) {
                dst[y * w + x] = sum * inv
                val removeY = (y - r).coerceIn(0, h - 1)
                val addY = (y + r + 1).coerceIn(0, h - 1)
                sum += src[addY * w + x] - src[removeY * w + x]
            }
        }
    }
}
