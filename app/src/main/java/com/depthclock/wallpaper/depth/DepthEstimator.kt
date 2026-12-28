package com.depthclock.wallpaper.depth

import android.graphics.Bitmap

data class DepthEstimationResult(
    val foregroundMask: Bitmap,
    val depthMap: Bitmap,
    val inpaintedBackground: Bitmap?,
    val hasValidSubject: Boolean,
    val usedMlSegmentation: Boolean
)

/**
 * Pluggable depth & foreground cutout estimator.
 * Default implementation uses ML Kit Subject Segmentation + feathered depth synthesis + background inpainting;
 * a quantized TFLite monocular depth model can be swapped in behind this interface cleanly.
 */
interface DepthEstimator {
    suspend fun estimate(sourcePhoto: Bitmap): DepthEstimationResult
}
