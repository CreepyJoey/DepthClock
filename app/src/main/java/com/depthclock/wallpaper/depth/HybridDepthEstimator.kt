package com.depthclock.wallpaper.depth

import android.graphics.Bitmap
import android.graphics.Color
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Hybrid on-device depth & foreground cutout pipeline:
 *  1. Runs ML Kit Subject Segmentation to obtain a crisp per-pixel foreground confidence mask.
 *  2. Synthesizes a continuous feathered depth map for smooth 3D parallax displacement.
 *  3. Gracefully falls back to a center-saliency mask if Play Services ML Kit is unavailable.
 */
class HybridDepthEstimator : DepthEstimator {

    override suspend fun estimate(sourcePhoto: Bitmap): DepthEstimationResult = withContext(Dispatchers.Default) {
        // Work at a clean bounded resolution for fast <400ms mask & depth generation
        val scaled = scaleForProcessing(sourcePhoto, maxDim = 640)
        val w = scaled.width
        val h = scaled.height

        var usedMl = false
        val maskConfidence: FloatArray = runCatching {
            val options = SubjectSegmenterOptions.Builder()
                .enableForegroundConfidenceMask()
                .build()
            val segmenter = SubjectSegmentation.getClient(options)
            val result = segmenter.process(InputImage.fromBitmap(scaled, 0)).await()
            val buffer = result.foregroundConfidenceMask
            if (buffer != null && buffer.capacity() >= w * h) {
                buffer.rewind()
                usedMl = true
                FloatArray(w * h) { buffer.get().coerceIn(0f, 1f) }
            } else {
                DepthFieldSynthesizer.fallbackCenterSaliencyMask(w, h)
            }
        }.getOrElse {
            DepthFieldSynthesizer.fallbackCenterSaliencyMask(w, h)
        }

        val depthField = DepthFieldSynthesizer.synthesize(maskConfidence, w, h, blurPasses = 2)

        val maskBitmap = floatArrayToGrayscaleBitmap(maskConfidence, w, h)
        val depthBitmap = floatArrayToGrayscaleBitmap(depthField, w, h)

        if (scaled !== sourcePhoto) {
            scaled.recycle()
        }

        DepthEstimationResult(
            foregroundMask = maskBitmap,
            depthMap = depthBitmap,
            usedMlSegmentation = usedMl
        )
    }

    private fun scaleForProcessing(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val targetW = (src.width * ratio).toInt().coerceAtLeast(64)
        val targetH = (src.height * ratio).toInt().coerceAtLeast(64)
        return Bitmap.createScaledBitmap(src, targetW, targetH, true)
    }

    private fun floatArrayToGrayscaleBitmap(values: FloatArray, width: Int, height: Int): Bitmap {
        val pixels = IntArray(width * height) { i ->
            val v = (values[i].coerceIn(0f, 1f) * 255f).toInt()
            Color.argb(255, v, v, v)
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }
}
