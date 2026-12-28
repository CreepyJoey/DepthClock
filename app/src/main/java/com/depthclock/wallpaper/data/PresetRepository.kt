package com.depthclock.wallpaper.data

import com.depthclock.wallpaper.data.bundle.PresetBundleManager
import com.depthclock.wallpaper.data.local.AssetStorageManager
import com.depthclock.wallpaper.data.local.PresetDao
import com.depthclock.wallpaper.data.local.PresetEntity
import com.depthclock.wallpaper.data.local.SettingsStore
import com.depthclock.wallpaper.domain.model.StarterPresets
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class PresetRepository(
    private val presetDao: PresetDao,
    private val settingsStore: SettingsStore,
    val assetStorage: AssetStorageManager,
    private val bundleManager: PresetBundleManager
) {
    private val json = PresetBundleManager.DefaultJson

    suspend fun ensureStarterPresetsSeeded() {
        val starters = StarterPresets.all().mapIndexed { idx, preset ->
            val ts = 1_700_000_000_000L + (100 - idx) * 1000L
            toEntity(preset.copy(updatedAtEpochMs = ts))
        }
        presetDao.insertAllIgnore(starters)
    }

    fun observePresets(): Flow<List<WallpaperConfig>> =
        presetDao.observeAll().map { entities ->
            entities.mapNotNull { entity ->
                runCatching { json.decodeFromString<WallpaperConfig>(entity.configJson) }.getOrNull()
            }
        }

    fun observeActivePreset(): Flow<WallpaperConfig> =
        combine(observePresets(), settingsStore.settingsFlow) { presets, settings ->
            presets.firstOrNull { it.id == settings.activePresetId }
                ?: presets.firstOrNull()
                ?: StarterPresets.mountainDusk()
        }

    suspend fun getPreset(id: String): WallpaperConfig? {
        val entity = presetDao.getById(id) ?: return null
        return runCatching { json.decodeFromString<WallpaperConfig>(entity.configJson) }.getOrNull()
    }

    suspend fun getActivePresetOnce(): WallpaperConfig {
        ensureStarterPresetsSeeded()
        val activeId = settingsStore.settingsFlow.first().activePresetId
        return getPreset(activeId) ?: StarterPresets.mountainDusk()
    }

    suspend fun savePreset(config: WallpaperConfig): WallpaperConfig {
        val updated = config.copy(updatedAtEpochMs = System.currentTimeMillis())
        presetDao.upsert(toEntity(updated))
        return updated
    }

    suspend fun duplicateAsUserPreset(source: WallpaperConfig, newName: String = "${source.name} Copy"): WallpaperConfig {
        val newId = "user_${UUID.randomUUID().toString().take(10)}"
        assetStorage.copyPresetAssets(source.id, newId)
        val copy = source.copy(
            id = newId,
            name = newName,
            isBuiltIn = false,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        presetDao.upsert(toEntity(copy))
        return copy
    }

    suspend fun deleteUserPreset(presetId: String) {
        presetDao.deleteUserPreset(presetId)
        assetStorage.deletePresetAssets(presetId)
        val activeId = settingsStore.settingsFlow.first().activePresetId
        if (activeId == presetId) {
            settingsStore.setActivePresetId(StarterPresets.mountainDusk().id)
        }
    }

    suspend fun setActivePreset(presetId: String) {
        settingsStore.setActivePresetId(presetId)
    }

    suspend fun exportPresetBundle(presetId: String, outputStream: OutputStream) {
        val config = getPreset(presetId) ?: throw IllegalArgumentException("Preset not found: $presetId")
        bundleManager.exportPreset(config, outputStream)
    }

    suspend fun importPresetBundle(inputStream: InputStream): WallpaperConfig {
        val imported = bundleManager.importPreset(inputStream)
        presetDao.upsert(toEntity(imported))
        return imported
    }

    private fun toEntity(config: WallpaperConfig): PresetEntity = PresetEntity(
        id = config.id,
        name = config.name,
        isBuiltIn = config.isBuiltIn,
        configJson = json.encodeToString(config),
        updatedAtEpochMs = config.updatedAtEpochMs
    )
}
