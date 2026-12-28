package com.depthclock.wallpaper.depth

/**
 * Fast pure-Kotlin hierarchical pull-push (mipmap pyramid) background inpainter.
 * Removes foreground subject pixels (with a small edge dilation halo) from the background pass
 * and seamlessly fills the region from surrounding background pixels so 3D foreground parallax
 * never reveals a ghosted duplicate subject underneath.
 */
object BackgroundInpainter {

    /**
     * Inpaints ARGB [pixels] (size width * height) wherever [maskConfidence] >= [maskThreshold]
     * (dilated by [dilateRadius] pixels to swallow semi-transparent subject fringes).
     */
    fun inpaint(
        pixels: IntArray,
        maskConfidence: FloatArray,
        width: Int,
        height: Int,
        maskThreshold: Float = 0.25f,
        dilateRadius: Int = 4
    ): IntArray {
        val size = width * height
        require(pixels.size == size && maskConfidence.size == size)

        val hole = BooleanArray(size) { i -> maskConfidence[i] >= maskThreshold }
        val dilatedHole = dilateMask(hole, width, height, dilateRadius)

        var holeCount = 0
        for (b in dilatedHole) if (b) holeCount++
        if (holeCount == 0 || holeCount == size) {
            return pixels.copyOf()
        }

        // Convert to premultiplied RGBA float buffers (alpha = 1 for known bg, 0 for hole)
        val r0 = FloatArray(size)
        val g0 = FloatArray(size)
        val b0 = FloatArray(size)
        val w0 = FloatArray(size)

        for (i in 0 until size) {
            if (!dilatedHole[i]) {
                val c = pixels[i]
                r0[i] = ((c shr 16) and 0xFF).toFloat()
                g0[i] = ((c shr 8) and 0xFF).toFloat()
                b0[i] = (c and 0xFF).toFloat()
                w0[i] = 1f
            }
        }

        // Build pull pyramid down to 1x1 or 2x2
        val levels = mutableListOf<Level>()
        levels += Level(width, height, r0, g0, b0, w0)

        var cur = levels.last()
        while (cur.w > 2 || cur.h > 2) {
            cur = downsample(cur)
            levels += cur
        }

        // Push back up: fill unknown pixels from coarser level
        for (lvlIdx in levels.lastIndex downTo 1) {
            val coarse = levels[lvlIdx]
            val fine = levels[lvlIdx - 1]
            upsampleFill(coarse, fine)
        }

        // Blend filled region gently into output while preserving unmasked background pixels verbatim
        val fine = levels[0]
        // Run 2 quick smoothing passes strictly inside the hole for seamless transitions
        val tmpR = fine.r.copyOf()
        val tmpG = fine.g.copyOf()
        val tmpB = fine.b.copyOf()
        repeat(2) {
            smoothHolePixels(fine.r, fine.g, fine.b, tmpR, tmpG, tmpB, dilatedHole, width, height)
            System.arraycopy(tmpR, 0, fine.r, 0, size)
            System.arraycopy(tmpG, 0, fine.g, 0, size)
            System.arraycopy(tmpB, 0, fine.b, 0, size)
        }

        return IntArray(size) { i ->
            if (!dilatedHole[i]) {
                pixels[i]
            } else {
                val r = fine.r[i].toInt().coerceIn(0, 255)
                val g = fine.g[i].toInt().coerceIn(0, 255)
                val b = fine.b[i].toInt().coerceIn(0, 255)
                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private class Level(
        val w: Int,
        val h: Int,
        val r: FloatArray,
        val g: FloatArray,
        val b: FloatArray,
        val a: FloatArray
    )

    private fun downsample(src: Level): Level {
        val nw = (src.w + 1) / 2
        val nh = (src.h + 1) / 2
        val nSize = nw * nh
        val nr = FloatArray(nSize)
        val ng = FloatArray(nSize)
        val nb = FloatArray(nSize)
        val na = FloatArray(nSize)

        for (y in 0 until nh) {
            val sy0 = y * 2
            val sy1 = (sy0 + 1).coerceAtMost(src.h - 1)
            for (x in 0 until nw) {
                val sx0 = x * 2
                val sx1 = (sx0 + 1).coerceAtMost(src.w - 1)

                val i00 = sy0 * src.w + sx0
                val i10 = sy0 * src.w + sx1
                val i01 = sy1 * src.w + sx0
                val i11 = sy1 * src.w + sx1

                val wSum = src.a[i00] + src.a[i10] + src.a[i01] + src.a[i11]
                val dstIdx = y * nw + x
                if (wSum > 0.0001f) {
                    nr[dstIdx] = (src.r[i00] * src.a[i00] + src.r[i10] * src.a[i10] + src.r[i01] * src.a[i01] + src.r[i11] * src.a[i11]) / wSum
                    ng[dstIdx] = (src.g[i00] * src.a[i00] + src.g[i10] * src.a[i10] + src.g[i01] * src.a[i01] + src.g[i11] * src.a[i11]) / wSum
                    nb[dstIdx] = (src.b[i00] * src.a[i00] + src.b[i10] * src.a[i10] + src.b[i01] * src.a[i01] + src.b[i11] * src.a[i11]) / wSum
                    na[dstIdx] = 1f
                }
            }
        }
        return Level(nw, nh, nr, ng, nb, na)
    }

    private fun upsampleFill(coarse: Level, fine: Level) {
        for (y in 0 until fine.h) {
            val cy = (y / 2).coerceAtMost(coarse.h - 1)
            val cy2 = (cy + 1).coerceAtMost(coarse.h - 1)
            val fy = (y and 1) * 0.5f
            val row = y * fine.w
            for (x in 0 until fine.w) {
                val idx = row + x
                if (fine.a[idx] > 0.5f) continue
                val cx = (x / 2).coerceAtMost(coarse.w - 1)
                val cx2 = (cx + 1).coerceAtMost(coarse.w - 1)
                val fx = (x and 1) * 0.5f

                val c00 = cy * coarse.w + cx
                val c10 = cy * coarse.w + cx2
                val c01 = cy2 * coarse.w + cx
                val c11 = cy2 * coarse.w + cx2

                val w00 = (1f - fx) * (1f - fy) * coarse.a[c00]
                val w10 = fx * (1f - fy) * coarse.a[c10]
                val w01 = (1f - fx) * fy * coarse.a[c01]
                val w11 = fx * fy * coarse.a[c11]
                val total = w00 + w10 + w01 + w11
                if (total > 0.0001f) {
                    fine.r[idx] = (coarse.r[c00] * w00 + coarse.r[c10] * w10 + coarse.r[c01] * w01 + coarse.r[c11] * w11) / total
                    fine.g[idx] = (coarse.g[c00] * w00 + coarse.g[c10] * w10 + coarse.g[c01] * w01 + coarse.g[c11] * w11) / total
                    fine.b[idx] = (coarse.b[c00] * w00 + coarse.b[c10] * w10 + coarse.b[c01] * w01 + coarse.b[c11] * w11) / total
                    fine.a[idx] = 1f
                }
            }
        }
    }

    private fun smoothHolePixels(
        r: FloatArray, g: FloatArray, b: FloatArray,
        outR: FloatArray, outG: FloatArray, outB: FloatArray,
        hole: BooleanArray, w: Int, h: Int
    ) {
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                if (!hole[i]) continue
                outR[i] = (r[i] * 2f + r[i - 1] + r[i + 1] + r[i - w] + r[i + w]) / 6f
                outG[i] = (g[i] * 2f + g[i - 1] + g[i + 1] + g[i - w] + g[i + w]) / 6f
                outB[i] = (b[i] * 2f + b[i - 1] + b[i + 1] + b[i - w] + b[i + w]) / 6f
            }
        }
    }

    private fun dilateMask(mask: BooleanArray, w: Int, h: Int, radius: Int): BooleanArray {
        if (radius <= 0) return mask
        val horiz = BooleanArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            var count = 0
            for (k in 0..radius.coerceAtMost(w - 1)) {
                if (mask[row + k]) count++
            }
            for (x in 0 until w) {
                horiz[row + x] = count > 0
                val removeX = x - radius
                if (removeX >= 0 && mask[row + removeX]) count--
                val addX = x + radius + 1
                if (addX < w && mask[row + addX]) count++
            }
        }
        val out = BooleanArray(w * h)
        for (x in 0 until w) {
            var count = 0
            for (k in 0..radius.coerceAtMost(h - 1)) {
                if (horiz[k * w + x]) count++
            }
            for (y in 0 until h) {
                out[y * w + x] = count > 0
                val removeY = y - radius
                if (removeY >= 0 && horiz[removeY * w + x]) count--
                val addY = y + radius + 1
                if (addY < h && horiz[addY * w + x]) count++
            }
        }
        return out
    }
}
