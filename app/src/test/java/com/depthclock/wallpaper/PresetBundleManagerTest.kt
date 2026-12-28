package com.depthclock.wallpaper

import com.depthclock.wallpaper.data.bundle.PresetBundleManager
import com.depthclock.wallpaper.data.local.AssetStorageManager
import com.depthclock.wallpaper.domain.model.FontPreset
import com.depthclock.wallpaper.domain.model.SceneSourceType
import com.depthclock.wallpaper.domain.model.StarterPresets
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files

class PresetBundleManagerTest {

    @Test
    fun exportAndImportRoundTripsConfigAndEmbeddedAssets() {
        val tempDir = Files.createTempDirectory("depthclock_bundle_test").toFile()
        try {
            val storage = AssetStorageManager(tempDir)
            val manager = PresetBundleManager(storage)

            val fakePhotoBytes = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
            val fakeFontBytes = "FAKE_TTF_DATA".toByteArray()

            val original = StarterPresets.mountainDusk().copy(
                id = "user_test_1",
                name = "Sunset Portrait",
                isBuiltIn = false,
                scene = StarterPresets.mountainDusk().scene.copy(
                    sourceType = SceneSourceType.USER_PHOTO,
                    photoAssetName = "photo.png"
                ),
                style = StarterPresets.mountainDusk().style.copy(
                    fontPreset = FontPreset.CUSTOM,
                    customFontAssetName = "custom_font.ttf",
                    customFontLabel = "EditorialBold"
                )
            )

            storage.saveStream(original.id, "photo.png", ByteArrayInputStream(fakePhotoBytes))
            storage.saveStream(original.id, "custom_font.ttf", ByteArrayInputStream(fakeFontBytes))

            val zipOut = ByteArrayOutputStream()
            manager.exportPreset(original, zipOut)

            val imported = manager.importPreset(ByteArrayInputStream(zipOut.toByteArray()))
            assertEquals("Sunset Portrait", imported.name)
            assertFalse(imported.isBuiltIn)
            assertEquals("photo.png", imported.scene.photoAssetName)
            assertEquals("custom_font.ttf", imported.style.customFontAssetName)

            val importedPhoto = storage.resolveAsset(imported.id, "photo.png")
            val importedFont = storage.resolveAsset(imported.id, "custom_font.ttf")
            assertNotNull(importedPhoto)
            assertNotNull(importedFont)
            assertArrayEquals(fakePhotoBytes, importedPhoto!!.readBytes())
            assertArrayEquals(fakeFontBytes, importedFont!!.readBytes())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
