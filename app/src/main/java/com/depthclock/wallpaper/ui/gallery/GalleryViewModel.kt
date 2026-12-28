package com.depthclock.wallpaper.ui.gallery

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.depthclock.wallpaper.data.local.AppSettings
import com.depthclock.wallpaper.data.weather.CitySearchResult
import com.depthclock.wallpaper.depth.PaletteExtractor
import com.depthclock.wallpaper.di.AppContainer
import com.depthclock.wallpaper.domain.model.ClockZLayer
import com.depthclock.wallpaper.domain.model.FpsMode
import com.depthclock.wallpaper.domain.model.SceneSourceType
import com.depthclock.wallpaper.domain.model.StarterPresets
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class GalleryViewModel(private val container: AppContainer) : ViewModel() {

    val presets: StateFlow<List<WallpaperConfig>> = container.presetRepository.observePresets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StarterPresets.all())

    val activePreset: StateFlow<WallpaperConfig> = container.presetRepository.observeActivePreset()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StarterPresets.mountainDusk())

    val settings: StateFlow<AppSettings> = container.settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _busyMessage = MutableStateFlow<String?>(null)
    val busyMessage: StateFlow<String?> = _busyMessage.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        viewModelScope.launch {
            container.presetRepository.ensureStarterPresetsSeeded()
            val weather = container.openMeteoClient.getWeather(forceRefresh = false)
            container.complicationsProvider.updateWeather(weather, settings.value.weatherUseFahrenheit)
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun activatePreset(presetId: String) {
        viewModelScope.launch {
            container.presetRepository.setActivePreset(presetId)
            _statusBanner.value = "Active wallpaper preset updated"
        }
    }

    fun duplicatePreset(config: WallpaperConfig) {
        viewModelScope.launch {
            container.presetRepository.duplicateAsUserPreset(config)
            _statusBanner.value = "Created editable copy of ${config.name}"
        }
    }

    fun deletePreset(presetId: String) {
        viewModelScope.launch {
            container.presetRepository.deleteUserPreset(presetId)
            _statusBanner.value = "Preset deleted"
        }
    }

    fun createPresetFromPhoto(context: Context, photoUri: Uri, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            _busyMessage.value = "Segmenting subject & generating 3D depth map…"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bitmap = context.contentResolver.openInputStream(photoUri)?.use { input ->
                        BitmapFactory.decodeStream(input)
                    } ?: error("Could not decode selected image")

                    val presetId = "photo_${UUID.randomUUID().toString().take(10)}"
                    val photoName = container.assetStorage.saveBitmap(presetId, "photo.png", bitmap)
                    val depthResult = container.depthEstimator.estimate(bitmap)
                    val maskName = container.assetStorage.saveBitmap(presetId, "mask.png", depthResult.foregroundMask)
                    val depthName = container.assetStorage.saveBitmap(presetId, "depth.png", depthResult.depthMap)
                    val bgName = depthResult.inpaintedBackground?.let { bgBmp ->
                        container.assetStorage.saveBitmap(presetId, "bg_inpainted.png", bgBmp).also {
                            bgBmp.recycle()
                        }
                    }
                    val palette = PaletteExtractor.extract(bitmap)

                    depthResult.foregroundMask.recycle()
                    depthResult.depthMap.recycle()
                    bitmap.recycle()

                    val base = StarterPresets.mountainDusk()
                    val newPreset = base.copy(
                        id = presetId,
                        name = "Photo Depth ${presetId.takeLast(4).uppercase()}",
                        isBuiltIn = false,
                        scene = base.scene.copy(
                            sourceType = SceneSourceType.USER_PHOTO,
                            primaryColor = palette.primaryBackground,
                            secondaryColor = palette.secondaryBackground,
                            accentColor = palette.accent,
                            photoAssetName = photoName,
                            backgroundAssetName = bgName,
                            maskAssetName = maskName,
                            depthMapAssetName = depthName
                        ),
                        depth = base.depth.copy(
                            clockZLayer = if (depthResult.hasValidSubject) ClockZLayer.BEHIND_SUBJECT else ClockZLayer.IN_FRONT,
                            enableSubjectCutout = depthResult.hasValidSubject
                        ),
                        style = base.style.copy(
                            primaryColor = palette.clockPrimary,
                            secondaryColor = palette.clockSecondary,
                            glowColor = palette.accent
                        )
                    )
                    container.presetRepository.savePreset(newPreset)
                    presetId
                }
            }
            _busyMessage.value = null
            result.onSuccess { newId ->
                onCreated(newId)
            }.onFailure { err ->
                _statusBanner.value = "Photo import failed: ${err.message ?: "unknown error"}"
            }
        }
    }

    fun importBundle(context: Context, zipUri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch {
            _busyMessage.value = "Importing preset bundle…"
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(zipUri)?.use { input ->
                        container.presetRepository.importPresetBundle(input)
                    } ?: error("Cannot read selected file")
                }
            }
            _busyMessage.value = null
            res.onSuccess { imported ->
                _statusBanner.value = "Imported \"${imported.name}\""
                onImported(imported.id)
            }.onFailure { err ->
                _statusBanner.value = "Import failed: ${err.message ?: "invalid bundle"}"
            }
        }
    }

    fun exportBundle(context: Context, presetId: String, destUri: Uri) {
        viewModelScope.launch {
            _busyMessage.value = "Packaging portable .zip bundle…"
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(destUri)?.use { out ->
                        container.presetRepository.exportPresetBundle(presetId, out)
                    } ?: error("Cannot open destination file")
                }
            }
            _busyMessage.value = null
            res.onSuccess {
                _statusBanner.value = "Preset exported as portable .zip bundle"
            }.onFailure { err ->
                _statusBanner.value = "Export failed: ${err.message}"
            }
        }
    }

    fun setFpsMode(mode: FpsMode) {
        viewModelScope.launch { container.settingsStore.setFpsMode(mode) }
    }

    fun setWeatherCity(city: CitySearchResult) {
        viewModelScope.launch {
            container.settingsStore.setWeatherLocation(city.name, city.latitude, city.longitude)
            val fresh = container.openMeteoClient.getWeather(forceRefresh = true)
            container.complicationsProvider.updateWeather(fresh, settings.value.weatherUseFahrenheit)
            _statusBanner.value = "Weather set to ${city.name}"
        }
    }

    fun setWeatherFahrenheit(fahrenheit: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setWeatherFahrenheit(fahrenheit)
            val cached = container.openMeteoClient.getWeather(forceRefresh = false)
            container.complicationsProvider.updateWeather(cached, fahrenheit)
        }
    }

    fun setFollowSystemTheme(follow: Boolean) {
        viewModelScope.launch { container.settingsStore.setFollowSystemTheme(follow) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = GalleryViewModel(container) as T
    }
}
