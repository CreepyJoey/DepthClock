package com.depthclock.wallpaper.depth

import android.graphics.Bitmap
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ExtractedWallpaperPalette(
    val primaryBackground: Long,
    val secondaryBackground: Long,
    val accent: Long,
    val clockPrimary: Long,
    val clockSecondary: Long
)

object PaletteExtractor {

    suspend fun extract(bitmap: Bitmap): ExtractedWallpaperPalette = withContext(Dispatchers.Default) {
        val palette = Palette.from(bitmap).maximumColorCount(12).generate()
        val darkMuted = palette.getDarkMutedColor(0xFF0F172A.toInt())
        val darkVibrant = palette.getDarkVibrantColor(0xFF1E3A8A.toInt())
        val vibrant = palette.getVibrantColor(0xFF38BDF8.toInt())
        val lightVibrant = palette.getLightVibrantColor(0xFFF8FAFC.toInt())
        val lightMuted = palette.getLightMutedColor(0xFFE2E8F0.toInt())

        ExtractedWallpaperPalette(
            primaryBackground = darkMuted.toLong() and 0xFFFFFFFFL,
            secondaryBackground = darkVibrant.toLong() and 0xFFFFFFFFL,
            accent = vibrant.toLong() and 0xFFFFFFFFL,
            clockPrimary = lightVibrant.toLong() and 0xFFFFFFFFL,
            clockSecondary = lightMuted.toLong() and 0xFFFFFFFFL
        )
    }
}
