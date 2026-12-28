package com.depthclock.wallpaper.data.bundle

import com.depthclock.wallpaper.data.local.AssetStorageManager
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Exports and imports self-contained portable `.zip` preset bundles containing:
 *  - `preset.json` (serialized WallpaperConfig)
 *  - `assets/<filename>` (optional embedded photo, cutout mask, depth map, custom TTF/OTF font)
 */
class PresetBundleManager(
    private val assetStorage: AssetStorageManager,
    private val json: Json = DefaultJson
) {
    fun exportPreset(config: WallpaperConfig, outputStream: OutputStream) {
        val exportConfig = config.copy(isBuiltIn = false)
        val jsonBytes = json.encodeToString(exportConfig).toByteArray(Charsets.UTF_8)

        val referencedAssets = listOfNotNull(
            config.scene.photoAssetName,
            config.scene.backgroundAssetName,
            config.scene.maskAssetName,
            config.scene.depthMapAssetName,
            config.style.customFontAssetName
        ).distinct()

        ZipOutputStream(outputStream).use { zos ->
            zos.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            zos.write(jsonBytes)
            zos.closeEntry()

            for (assetName in referencedAssets) {
                val file = assetStorage.resolveAsset(config.id, assetName) ?: continue
                if (file.isFile) {
                    val safeName = AssetStorageManager.sanitizeSegment(assetName)
                    zos.putNextEntry(ZipEntry("$ASSETS_PREFIX$safeName"))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
    }

    fun importPreset(inputStream: InputStream): WallpaperConfig {
        val newPresetId = "imported_${UUID.randomUUID().toString().take(10)}"
        var parsedConfig: WallpaperConfig? = null
        val pendingAssets = mutableMapOf<String, ByteArray>()

        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val entryName = entry.name
                if (!entry.isDirectory && !entryName.contains("..")) {
                    val bytes = readBounded(zis, MAX_ENTRY_BYTES)
                    when {
                        entryName == MANIFEST_ENTRY -> {
                            parsedConfig = json.decodeFromString<WallpaperConfig>(
                                bytes.toString(Charsets.UTF_8)
                            )
                        }
                        entryName.startsWith(ASSETS_PREFIX) -> {
                            val rawName = entryName.removePrefix(ASSETS_PREFIX)
                            if (rawName.isNotBlank() && !rawName.contains("/") && !rawName.contains("\\")) {
                                pendingAssets[AssetStorageManager.sanitizeSegment(rawName)] = bytes
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val config = parsedConfig
            ?: throw IllegalArgumentException("Invalid preset bundle: missing $MANIFEST_ENTRY")

        val destDir: File = assetStorage.presetDir(newPresetId)
        for ((name, bytes) in pendingAssets) {
            File(destDir, name).writeBytes(bytes)
        }

        return config.copy(
            id = newPresetId,
            isBuiltIn = false,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    private fun readBounded(input: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(chunk)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Preset bundle entry exceeds $maxBytes bytes limit")
            }
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }

    companion object {
        const val MANIFEST_ENTRY = "preset.json"
        const val ASSETS_PREFIX = "assets/"
        private const val MAX_ENTRY_BYTES = 25 * 1024 * 1024 // 25 MB safety cap per asset

        val DefaultJson: Json = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
