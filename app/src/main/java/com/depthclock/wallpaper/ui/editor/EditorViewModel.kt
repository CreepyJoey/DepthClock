package com.depthclock.wallpaper.ui.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.depthclock.wallpaper.depth.DepthFieldSynthesizer
import com.depthclock.wallpaper.depth.PaletteExtractor
import com.depthclock.wallpaper.di.AppContainer
import com.depthclock.wallpaper.domain.model.ClockZLayer
import com.depthclock.wallpaper.domain.model.FontPreset
import com.depthclock.wallpaper.domain.model.SceneSourceType
import com.depthclock.wallpaper.domain.model.StarterPresets
import com.depthclock.wallpaper.domain.model.UndoHistory
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MaskStroke(
    val points: List<Pair<Float, Float>>, // normalized [0..1] in image space
    val radiusNormalized: Float,
    val isForeground: Boolean // true = paint subject (in front of clock), false = erase to background
)

data class EditorUiState(
    val history: UndoHistory<WallpaperConfig> = UndoHistory(current = StarterPresets.mountainDusk()),
    val isLoading: Boolean = true,
    val busyMessage: String? = null,
    val snackbarMessage: String? = null,
    val assetRevision: Int = 0,
    val simulateLockScreen: Boolean = false,
    val isMaskRefineMode: Boolean = false
) {
    val config: WallpaperConfig get() = history.current
}

class EditorViewModel(
    private val container: AppContainer,
    private val initialPresetId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            container.presetRepository.ensureStarterPresetsSeeded()
            val loaded = container.presetRepository.getPreset(initialPresetId) ?: StarterPresets.mountainDusk()
            _uiState.value = _uiState.value.copy(
                history = UndoHistory(current = loaded),
                isLoading = false,
                assetRevision = 1
            )
        }
    }

    fun updateConfig(recordHistory: Boolean = true, transform: (WallpaperConfig) -> WallpaperConfig) {
        val current = _uiState.value.history
        val next = transform(current.current)
        val updatedHistory = if (recordHistory) current.push(next) else current.replaceCurrent(next)
        _uiState.value = _uiState.value.copy(history = updatedHistory)
    }

    fun commitUndoSnapshot() {
        val current = _uiState.value.history
        val lastPast = current.past.lastOrNull()
        if (lastPast != current.current) {
            // Snapshot current state cleanly into past if needed on slider end
            _uiState.value = _uiState.value.copy(
                history = current.copy(past = (current.past + current.current).takeLast(current.maxDepth))
            )
        }
    }

    fun undo() {
        _uiState.value = _uiState.value.copy(history = _uiState.value.history.undo())
    }

    fun redo() {
        _uiState.value = _uiState.value.copy(history = _uiState.value.history.redo())
    }

    fun toggleSimulateLockScreen() {
        _uiState.value = _uiState.value.copy(simulateLockScreen = !_uiState.value.simulateLockScreen)
    }

    fun setMaskRefineMode(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(isMaskRefineMode = enabled)
    }

    fun clearSnackbar() {
        _uiState.value = _uiState.value.copy(snackbarMessage = null)
    }

    fun importPhotoForCurrentPreset(context: Context, photoUri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busyMessage = "Segmenting subject & building depth map…")
            val currentCfg = _uiState.value.config
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bitmap = context.contentResolver.openInputStream(photoUri)?.use { input ->
                        BitmapFactory.decodeStream(input)
                    } ?: error("Could not decode image")

                    val photoName = container.assetStorage.saveBitmap(currentCfg.id, "photo.png", bitmap)
                    val depth = container.depthEstimator.estimate(bitmap)
                    val maskName = container.assetStorage.saveBitmap(currentCfg.id, "mask.png", depth.foregroundMask)
                    val depthName = container.assetStorage.saveBitmap(currentCfg.id, "depth.png", depth.depthMap)
                    val palette = PaletteExtractor.extract(bitmap)

                    depth.foregroundMask.recycle()
                    depth.depthMap.recycle()
                    bitmap.recycle()

                    Triple(Triple(photoName, maskName, depthName), palette, depth.usedMlSegmentation)
                }
            }

            result.onSuccess { (names, palette, usedMl) ->
                val (photoName, maskName, depthName) = names
                updateConfig(recordHistory = true) { cfg ->
                    cfg.copy(
                        scene = cfg.scene.copy(
                            sourceType = SceneSourceType.USER_PHOTO,
                            photoAssetName = photoName,
                            maskAssetName = maskName,
                            depthMapAssetName = depthName,
                            primaryColor = if (cfg.scene.useDynamicPalette) palette.primaryBackground else cfg.scene.primaryColor,
                            secondaryColor = if (cfg.scene.useDynamicPalette) palette.secondaryBackground else cfg.scene.secondaryColor,
                            accentColor = if (cfg.scene.useDynamicPalette) palette.accent else cfg.scene.accentColor
                        ),
                        depth = cfg.depth.copy(
                            clockZLayer = ClockZLayer.BEHIND_SUBJECT,
                            enableSubjectCutout = true
                        ),
                        style = if (cfg.scene.useDynamicPalette) {
                            cfg.style.copy(
                                primaryColor = palette.clockPrimary,
                                secondaryColor = palette.clockSecondary,
                                glowColor = palette.accent
                            )
                        } else cfg.style
                    )
                }
                _uiState.value = _uiState.value.copy(
                    busyMessage = null,
                    assetRevision = _uiState.value.assetRevision + 1,
                    snackbarMessage = if (usedMl) "Subject segmented & depth map ready" else "Depth map synthesized (refine anytime with Brush)"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    busyMessage = null,
                    snackbarMessage = "Photo processing failed: ${err.message}"
                )
            }
        }
    }

    fun extractDynamicPaletteFromPhoto() {
        viewModelScope.launch {
            val cfg = _uiState.value.config
            val palette = withContext(Dispatchers.IO) {
                val bmp = container.assetStorage.loadBitmap(cfg.id, cfg.scene.photoAssetName, maxDimension = 512)
                    ?: return@withContext null
                val extracted = PaletteExtractor.extract(bmp)
                bmp.recycle()
                extracted
            } ?: run {
                _uiState.value = _uiState.value.copy(snackbarMessage = "Import a photo first to extract its palette")
                return@launch
            }

            updateConfig(recordHistory = true) { current ->
                current.copy(
                    scene = current.scene.copy(
                        primaryColor = palette.primaryBackground,
                        secondaryColor = palette.secondaryBackground,
                        accentColor = palette.accent
                    ),
                    style = current.style.copy(
                        primaryColor = palette.clockPrimary,
                        secondaryColor = palette.clockSecondary,
                        glowColor = palette.accent
                    )
                )
            }
            _uiState.value = _uiState.value.copy(snackbarMessage = "Applied dynamic palette from photo")
        }
    }

    fun importCustomFont(context: Context, fontUri: Uri) {
        viewModelScope.launch {
            val currentCfg = _uiState.value.config
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val label = queryDisplayName(context, fontUri) ?: "CustomFont.ttf"
                    val ext = if (label.lowercase().endsWith(".otf")) "otf" else "ttf"
                    val assetName = "custom_font.$ext"
                    context.contentResolver.openInputStream(fontUri)?.use { input ->
                        container.assetStorage.saveStream(currentCfg.id, assetName, input)
                    } ?: error("Cannot read font file")
                    assetName to label.substringBeforeLast('.')
                }
            }
            res.onSuccess { (assetName, label) ->
                updateConfig(recordHistory = true) { cfg ->
                    cfg.copy(
                        style = cfg.style.copy(
                            fontPreset = FontPreset.CUSTOM,
                            customFontAssetName = assetName,
                            customFontLabel = label
                        )
                    )
                }
                _uiState.value = _uiState.value.copy(
                    assetRevision = _uiState.value.assetRevision + 1,
                    snackbarMessage = "Loaded custom font: $label"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(snackbarMessage = "Font import failed: ${err.message}")
            }
        }
    }

    fun applyManualMaskStrokes(strokes: List<MaskStroke>) {
        if (strokes.isEmpty()) {
            setMaskRefineMode(false)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busyMessage = "Updating cutout mask & 3D depth map…")
            val cfg = _uiState.value.config
            withContext(Dispatchers.IO) {
                val loadedMask = container.assetStorage.loadBitmap(cfg.id, cfg.scene.maskAssetName, maxDimension = 640)
                val mutableMask = if (loadedMask != null) {
                    loadedMask.copy(Bitmap.Config.ARGB_8888, true).also { loadedMask.recycle() }
                } else {
                    Bitmap.createBitmap(512, 640, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
                }

                val canvas = Canvas(mutableMask)
                val w = mutableMask.width.toFloat()
                val h = mutableMask.height.toFloat()
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }

                for (stroke in strokes) {
                    if (stroke.points.isEmpty()) continue
                    paint.color = if (stroke.isForeground) Color.WHITE else Color.BLACK
                    paint.strokeWidth = (stroke.radiusNormalized * minOf(w, h) * 2f).coerceAtLeast(8f)
                    if (stroke.points.size == 1) {
                        val (nx, ny) = stroke.points.first()
                        paint.style = Paint.Style.FILL
                        canvas.drawCircle(nx * w, ny * h, paint.strokeWidth * 0.5f, paint)
                        paint.style = Paint.Style.STROKE
                    } else {
                        for (i in 0 until stroke.points.lastIndex) {
                            val (x1, y1) = stroke.points[i]
                            val (x2, y2) = stroke.points[i + 1]
                            canvas.drawLine(x1 * w, y1 * h, x2 * w, y2 * h, paint)
                        }
                    }
                }

                // Re-synthesize smooth depth map from refined mask
                val mw = mutableMask.width
                val mh = mutableMask.height
                val pixels = IntArray(mw * mh)
                mutableMask.getPixels(pixels, 0, mw, 0, 0, mw, mh)
                val maskConf = FloatArray(mw * mh) { i -> Color.red(pixels[i]) / 255f }
                val depthField = DepthFieldSynthesizer.synthesize(maskConf, mw, mh, blurPasses = 2)
                val depthPixels = IntArray(mw * mh) { i ->
                    val v = (depthField[i].coerceIn(0f, 1f) * 255f).toInt()
                    Color.argb(255, v, v, v)
                }
                val depthBmp = Bitmap.createBitmap(depthPixels, mw, mh, Bitmap.Config.ARGB_8888)

                container.assetStorage.saveBitmap(cfg.id, cfg.scene.maskAssetName ?: "mask.png", mutableMask)
                container.assetStorage.saveBitmap(cfg.id, cfg.scene.depthMapAssetName ?: "depth.png", depthBmp)
                mutableMask.recycle()
                depthBmp.recycle()
            }

            _uiState.value = _uiState.value.copy(
                busyMessage = null,
                isMaskRefineMode = false,
                assetRevision = _uiState.value.assetRevision + 1,
                snackbarMessage = "Cutout mask & 3D depth refined"
            )
        }
    }

    fun saveAndApply(onApplied: () -> Unit = {}) {
        viewModelScope.launch {
            val cfg = _uiState.value.config
            val saved = container.presetRepository.savePreset(cfg)
            container.presetRepository.setActivePreset(saved.id)
            _uiState.value = _uiState.value.copy(
                history = _uiState.value.history.replaceCurrent(saved),
                snackbarMessage = "Saved & applied \"${saved.name}\""
            )
            onApplied()
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    class Factory(
        private val container: AppContainer,
        private val presetId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EditorViewModel(container, presetId) as T
    }
}
