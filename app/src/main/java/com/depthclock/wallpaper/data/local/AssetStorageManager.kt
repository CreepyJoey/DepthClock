package com.depthclock.wallpaper.data.local

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * Manages binary assets (photos, foreground cutout masks, depth maps, custom fonts)
 * scoped per preset ID under [rootDir]/presets/<presetId>/.
 */
class AssetStorageManager(private val rootDir: File) {

    fun presetDir(presetId: String): File {
        val safeId = sanitizeSegment(presetId)
        return File(File(rootDir, "presets"), safeId).apply { mkdirs() }
    }

    fun resolveAsset(presetId: String, assetName: String?): File? {
        if (assetName.isNullOrBlank()) return null
        val safeName = sanitizeSegment(assetName)
        val file = File(presetDir(presetId), safeName)
        return if (file.exists()) file else null
    }

    fun saveBitmap(
        presetId: String,
        assetName: String,
        bitmap: Bitmap,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
        quality: Int = 95
    ): String {
        val safeName = sanitizeSegment(assetName)
        val outFile = File(presetDir(presetId), safeName)
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(format, quality, fos)
        }
        return safeName
    }

    fun loadBitmap(presetId: String, assetName: String?, maxDimension: Int = 2048): Bitmap? {
        val file = resolveAsset(presetId, assetName) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    fun saveStream(presetId: String, assetName: String, input: InputStream): String {
        val safeName = sanitizeSegment(assetName)
        val outFile = File(presetDir(presetId), safeName)
        FileOutputStream(outFile).use { out ->
            input.copyTo(out)
        }
        return safeName
    }

    fun copyPresetAssets(sourcePresetId: String, targetPresetId: String) {
        val src = presetDir(sourcePresetId)
        val dst = presetDir(targetPresetId)
        src.listFiles()?.forEach { file ->
            if (file.isFile) {
                file.copyTo(File(dst, file.name), overwrite = true)
            }
        }
    }

    fun deletePresetAssets(presetId: String) {
        val dir = presetDir(presetId)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    companion object {
        fun sanitizeSegment(raw: String): String =
            raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").trimStart('.').ifBlank { "asset" }
    }
}
