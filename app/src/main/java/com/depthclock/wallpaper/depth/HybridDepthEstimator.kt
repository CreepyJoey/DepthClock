package com.depthclock.wallpaper.depth

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Hybrid on-device depth & foreground cutout pipeline:
 *  1. Ensures the Google Play Services ML Kit Subject Segmentation optional module is installed.
 *  2. Extracts the crisp per-pixel foreground confidence mask (without any fake oval fallback).
 *  3. Synthesizes a continuous feathered depth map and cleanly inpaints the background behind
 *     the segmented subject so 3D foreground parallax never produces ghosted double-edges.
 */
class HybridDepthEstimator(private val context: Context) : DepthEstimator {

    override suspend fun estimate(sourcePhoto: Bitmap): DepthEstimationResult = withContext(Dispatchers.Default) {
        val scaled = scaleForProcessing(sourcePhoto, maxDim = 640)
        val w = scaled.width
        val h = scaled.height
        val size = w * h

        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundConfidenceMask()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)

        var usedMl = false
        val maskConfidence: FloatArray = try {
            ensureModuleInstalled(segmenter)
            val buffer = processWithRetry(segmenter, scaled)
            if (buffer != null && buffer.capacity() >= size) {
                buffer.rewind()
                usedMl = true
                FloatArray(size) { buffer.get().coerceIn(0f, 1f) }
            } else {
                FloatArray(size)
            }
        } catch (_: Throwable) {
            FloatArray(size)
        } finally {
            runCatching { segmenter.close() }
        }

        // Verify a meaningful subject was actually found (avoid degenerate empty or full-frame masks)
        var fgPixels = 0
        for (v in maskConfidence) {
            if (v >= 0.45f) fgPixels++
        }
        val fgRatio = fgPixels.toFloat() / size.coerceAtLeast(1)
        val hasValidSubject = usedMl && fgRatio in 0.015f..0.92f
        val effectiveMask = if (hasValidSubject) maskConfidence else FloatArray(size)

        val depthField = DepthFieldSynthesizer.synthesize(effectiveMask, w, h, blurPasses = 2)
        val maskBitmap = floatArrayToGrayscaleBitmap(effectiveMask, w, h)
        val depthBitmap = floatArrayToGrayscaleBitmap(depthField, w, h)

        val inpaintedBg: Bitmap? = if (hasValidSubject) {
            val srcPixels = IntArray(size)
            scaled.getPixels(srcPixels, 0, w, 0, 0, w, h)
            val filledPixels = BackgroundInpainter.inpaint(
                pixels = srcPixels,
                maskConfidence = effectiveMask,
                width = w,
                height = h,
                maskThreshold = 0.25f,
                dilateRadius = 5
            )
            Bitmap.createBitmap(filledPixels, w, h, Bitmap.Config.ARGB_8888)
        } else {
            null
        }

        if (scaled !== sourcePhoto) {
            scaled.recycle()
        }

        DepthEstimationResult(
            foregroundMask = maskBitmap,
            depthMap = depthBitmap,
            inpaintedBackground = inpaintedBg,
            hasValidSubject = hasValidSubject,
            usedMlSegmentation = usedMl
        )
    }

    private suspend fun ensureModuleInstalled(segmenter: SubjectSegmenter) {
        runCatching {
            val client = ModuleInstall.getClient(context)
            val availability = client.areModulesAvailable(segmenter).await()
            if (!availability.areModulesAvailable()) {
                val request = ModuleInstallRequest.newBuilder()
                    .addApi(segmenter)
                    .build()
                client.installModules(request).await()
                // Poll briefly while Play Services finishes unpacking the optional ~4MB model
                repeat(12) {
                    delay(750L)
                    val ready = runCatching { client.areModulesAvailable(segmenter).await().areModulesAvailable() }
                        .getOrDefault(false)
                    if (ready) return
                }
            }
        }
    }

    private suspend fun processWithRetry(segmenter: SubjectSegmenter, bitmap: Bitmap): java.nio.FloatBuffer? {
        val image = InputImage.fromBitmap(bitmap, 0)
        repeat(3) { attempt ->
            val result = runCatching { segmenter.process(image).await() }
            if (result.isSuccess) {
                return result.getOrNull()?.foregroundConfidenceMask
            }
            if (attempt < 2) {
                delay(1_200L)
            }
        }
        return null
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
