package com.depthclock.wallpaper.engine.gl

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.depthclock.wallpaper.data.local.AssetStorageManager
import com.depthclock.wallpaper.domain.model.ClockBlendMode
import com.depthclock.wallpaper.domain.model.ClockZLayer
import com.depthclock.wallpaper.domain.model.ParticleStyle
import com.depthclock.wallpaper.domain.model.SceneSourceType
import com.depthclock.wallpaper.domain.model.StarterPresets
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import com.depthclock.wallpaper.engine.clock.ClockTextureRenderer
import com.depthclock.wallpaper.engine.clock.DeviceComplicationsProvider
import com.depthclock.wallpaper.engine.motion.MotionState
import java.io.File
import java.nio.FloatBuffer
import java.util.Calendar
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos

/**
 * Unified OpenGL ES 3.0 multi-layer 3D parallax renderer shared between:
 *  - [com.depthclock.wallpaper.service.DepthClockWallpaperService] (via EglWallpaperThread)
 *  - [com.depthclock.wallpaper.engine.preview.DepthClockPreviewView] (via GLSurfaceView)
 */
class DepthClockRenderer(
    private val assetStorage: AssetStorageManager,
    private val complicationsProvider: DeviceComplicationsProvider
) : GLSurfaceView.Renderer {

    @Volatile
    private var config: WallpaperConfig = StarterPresets.mountainDusk()

    @Volatile
    private var motionState: MotionState = MotionState()

    @Volatile
    private var isLockScreenLocked: Boolean = false

    @Volatile
    private var assetsDirty: Boolean = true

    @Volatile
    private var maskDirty: Boolean = false

    private var viewportWidth = 1080
    private var viewportHeight = 2400
    private var elapsedSeconds = 0f
    private var lastFrameNanos = 0L
    private var lockScreenFadeAlpha = 1f

    // GL shader programs
    private var proceduralProgram = 0
    private var photoProgram = 0
    private var clockProgram = 0
    private var particleProgram = 0
    private var vignetteProgram = 0

    // Textures
    private var photoTexId = 0
    private var bgTexId = 0
    private var maskTexId = 0
    private var depthTexId = 0
    private var clockTexId = 0
    private var photoAspect = 9f / 16f
    private var hasPhotoTex = false
    private var hasBgTex = false
    private var hasMaskTex = false
    private var hasDepthTex = false
    private var loadedAssetKey = ""

    // Geometry buffers
    private val fullscreenQuadBuffer: FloatBuffer = GlUtils.createFloatBuffer(
        floatArrayOf(
            -1f, -1f, 0f, 0f,
            1f, -1f, 1f, 0f,
            -1f, 1f, 0f, 1f,
            1f, 1f, 1f, 1f
        )
    )
    private val particleSystem = ParticleSystem(maxParticles = 84)
    private val particleBuffer: FloatBuffer = GlUtils.createFloatBuffer(particleSystem.vertexData)
    private val clockTextureRenderer = ClockTextureRenderer(textureSize = 1024)

    // Reusable scratch matrices & color arrays (zero per-frame allocations)
    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val rgbPrimary = FloatArray(3)
    private val rgbSecondary = FloatArray(3)
    private val rgbAccent = FloatArray(3)
    private val rgbGlow = FloatArray(3)

    fun updateConfig(newConfig: WallpaperConfig, forceAssetReload: Boolean = false) {
        val assetKey = "${newConfig.id}:${newConfig.scene.sourceType}:${newConfig.scene.photoAssetName}:${newConfig.scene.backgroundAssetName}:${newConfig.scene.maskAssetName}:${newConfig.scene.depthMapAssetName}"
        config = newConfig
        if (forceAssetReload || assetKey != loadedAssetKey) {
            assetsDirty = true
        }
    }

    fun markMaskDirty() {
        maskDirty = true
    }

    fun updateMotion(state: MotionState) {
        motionState = state
    }

    fun updateLockScreenLocked(locked: Boolean) {
        isLockScreenLocked = locked
    }

    override fun onSurfaceCreated(gl: GL10?, eglConfig: EGLConfig?) {
        initGlResources()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        resize(width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        renderFrame()
    }

    fun initGlResources() {
        GLES30.glClearColor(0.03f, 0.04f, 0.07f, 1f)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)

        proceduralProgram = GlUtils.linkProgram(GlShaderPrograms.FULLSCREEN_VS, GlShaderPrograms.PROCEDURAL_SCENE_FS)
        photoProgram = GlUtils.linkProgram(GlShaderPrograms.FULLSCREEN_VS, GlShaderPrograms.PHOTO_DEPTH_FS)
        clockProgram = GlUtils.linkProgram(GlShaderPrograms.CLOCK_QUAD_VS, GlShaderPrograms.CLOCK_QUAD_FS)
        particleProgram = GlUtils.linkProgram(GlShaderPrograms.PARTICLE_VS, GlShaderPrograms.PARTICLE_FS)
        vignetteProgram = GlUtils.linkProgram(GlShaderPrograms.FULLSCREEN_VS, GlShaderPrograms.VIGNETTE_FS)

        assetsDirty = true
        lastFrameNanos = System.nanoTime()
    }

    fun resize(width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
    }

    fun renderFrame() {
        val nowNanos = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0.016f else ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.08f)
        lastFrameNanos = nowNanos

        val cfg = config
        elapsedSeconds += dt * cfg.scene.animationSpeed.coerceIn(0f, 2.5f)

        if (assetsDirty || maskDirty) {
            reloadPhotoAssetsIfNeeded(cfg)
            assetsDirty = false
            maskDirty = false
        }

        // Smooth Lock Screen fade alpha
        val targetLockAlpha = if (isLockScreenLocked && cfg.lockScreen.behavior == com.depthclock.wallpaper.domain.model.LockScreenBehavior.HIDE_CLOCK) {
            0f
        } else {
            1f
        }
        lockScreenFadeAlpha += (targetLockAlpha - lockScreenFadeAlpha) * (dt * 10f).coerceIn(0.08f, 1f)

        val motion = motionState
        val gyroW = if (cfg.motion.enableGyroscope) cfg.motion.gyroSensitivity else 0f
        val swipeW = if (cfg.motion.enableLauncherSwipe) cfg.motion.swipeSensitivity else 0f
        val ambW = if (cfg.motion.enableAmbientDrift) cfg.motion.ambientDriftAmount else 0f
        val baseStrength = cfg.depth.parallaxStrength

        val px = motion.combinedX(gyroW, swipeW, ambW, cfg.motion.invertAxes) * baseStrength
        val py = motion.combinedY(gyroW, ambW, cfg.motion.invertAxes) * baseStrength
        val subjectPx = px * cfg.depth.subjectParallaxMultiplier
        val subjectPy = py * cfg.depth.subjectParallaxMultiplier

        val dayNight = computeDayNightFactor(cfg.scene.dayNightAdaptive)
        val usePhoto = cfg.scene.sourceType == SceneSourceType.USER_PHOTO && hasPhotoTex

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        setStandardBlend()

        // 1. Background Pass
        if (usePhoto) {
            drawPhotoLayer(cfg, pass = 0, px = px, py = py, subjectPx = subjectPx, subjectPy = subjectPy, dayNight = dayNight)
        } else {
            drawProceduralLayer(cfg, pass = 0, px = px, py = py, subjectPx = subjectPx, subjectPy = subjectPy, dayNight = dayNight)
        }

        // 2. Optional Particles behind clock/subject
        val showParticles = cfg.fx.enableParticles
        if (showParticles && cfg.depth.clockZLayer == ClockZLayer.IN_FRONT) {
            drawParticles(cfg, dt, px, py)
        }

        // 3. Clock Pass when BEHIND_SUBJECT or BETWEEN_LAYERS
        val clockInFront = cfg.depth.clockZLayer == ClockZLayer.IN_FRONT
        if (!clockInFront) {
            drawClockLayer(cfg, px, py)
        }

        // 4. Particles between clock and foreground subject
        if (showParticles && !clockInFront && cfg.fx.particleBehindSubject) {
            drawParticles(cfg, dt, px, py)
        }

        // 5. Foreground Subject Cutout Pass (occludes clock when ClockZLayer != IN_FRONT)
        val enableCutout = cfg.depth.enableSubjectCutout && cfg.depth.clockZLayer != ClockZLayer.IN_FRONT
        if (enableCutout) {
            setStandardBlend()
            if (usePhoto && hasMaskTex) {
                drawPhotoLayer(cfg, pass = 1, px = px, py = py, subjectPx = subjectPx, subjectPy = subjectPy, dayNight = dayNight)
            } else if (!usePhoto && cfg.scene.shaderPreset.hasBuiltInForeground) {
                drawProceduralLayer(cfg, pass = 1, px = px, py = py, subjectPx = subjectPx, subjectPy = subjectPy, dayNight = dayNight)
            }
        }

        // 6. Particles in front of foreground subject
        if (showParticles && !clockInFront && !cfg.fx.particleBehindSubject) {
            drawParticles(cfg, dt, px, py)
        }

        // 7. Clock Pass when explicitly placed IN_FRONT
        if (clockInFront) {
            drawClockLayer(cfg, px, py)
        }

        // 8. Post-FX Vignette
        if (cfg.fx.vignetteIntensity > 0.01f) {
            setStandardBlend()
            drawVignette(cfg.fx.vignetteIntensity)
        }
    }

    fun release() {
        GlUtils.deleteTexture(photoTexId)
        GlUtils.deleteTexture(bgTexId)
        GlUtils.deleteTexture(maskTexId)
        GlUtils.deleteTexture(depthTexId)
        GlUtils.deleteTexture(clockTexId)
        photoTexId = 0
        bgTexId = 0
        maskTexId = 0
        depthTexId = 0
        clockTexId = 0
        clockTextureRenderer.release()
    }

    private fun reloadPhotoAssetsIfNeeded(cfg: WallpaperConfig) {
        loadedAssetKey = "${cfg.id}:${cfg.scene.sourceType}:${cfg.scene.photoAssetName}:${cfg.scene.backgroundAssetName}:${cfg.scene.maskAssetName}:${cfg.scene.depthMapAssetName}"
        if (cfg.scene.sourceType != SceneSourceType.USER_PHOTO) {
            hasPhotoTex = false
            hasBgTex = false
            hasMaskTex = false
            hasDepthTex = false
            return
        }

        val photoBmp = assetStorage.loadBitmap(cfg.id, cfg.scene.photoAssetName, maxDimension = 2048)
        if (photoBmp != null) {
            photoAspect = photoBmp.width.toFloat() / photoBmp.height.coerceAtLeast(1).toFloat()
            photoTexId = GlUtils.uploadTexture(photoBmp, photoTexId)
            photoBmp.recycle()
            hasPhotoTex = true
        } else {
            hasPhotoTex = false
        }

        val bgBmp = assetStorage.loadBitmap(cfg.id, cfg.scene.backgroundAssetName, maxDimension = 1024)
        if (bgBmp != null) {
            bgTexId = GlUtils.uploadTexture(bgBmp, bgTexId)
            bgBmp.recycle()
            hasBgTex = true
        } else {
            hasBgTex = false
        }

        val maskBmp = assetStorage.loadBitmap(cfg.id, cfg.scene.maskAssetName, maxDimension = 1024)
        if (maskBmp != null) {
            maskTexId = GlUtils.uploadTexture(maskBmp, maskTexId)
            maskBmp.recycle()
            hasMaskTex = true
        } else {
            hasMaskTex = false
        }

        val depthBmp = assetStorage.loadBitmap(cfg.id, cfg.scene.depthMapAssetName, maxDimension = 1024)
        if (depthBmp != null) {
            depthTexId = GlUtils.uploadTexture(depthBmp, depthTexId)
            depthBmp.recycle()
            hasDepthTex = true
        } else {
            hasDepthTex = false
        }
    }

    private fun drawProceduralLayer(
        cfg: WallpaperConfig,
        pass: Int,
        px: Float,
        py: Float,
        subjectPx: Float,
        subjectPy: Float,
        dayNight: Float
    ) {
        GLES30.glUseProgram(proceduralProgram)
        GlUtils.argbToRgbFloat(cfg.scene.primaryColor, rgbPrimary)
        GlUtils.argbToRgbFloat(cfg.scene.secondaryColor, rgbSecondary)
        GlUtils.argbToRgbFloat(cfg.scene.accentColor, rgbAccent)

        GLES30.glUniform1i(GLES30.glGetUniformLocation(proceduralProgram, "uPreset"), cfg.scene.shaderPreset.ordinal)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(proceduralProgram, "uPass"), pass)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(proceduralProgram, "uTime"), elapsedSeconds)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(proceduralProgram, "uResolution"), viewportWidth.toFloat(), viewportHeight.toFloat())
        GLES30.glUniform2f(GLES30.glGetUniformLocation(proceduralProgram, "uParallax"), px, py)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(proceduralProgram, "uSubjectParallax"), subjectPx, subjectPy)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(proceduralProgram, "uPrimaryColor"), 1, rgbPrimary, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(proceduralProgram, "uSecondaryColor"), 1, rgbSecondary, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(proceduralProgram, "uAccentColor"), 1, rgbAccent, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(proceduralProgram, "uDayNight"), dayNight)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(proceduralProgram, "uBlur"), cfg.fx.backgroundBlur)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(proceduralProgram, "uDimming"), cfg.fx.dimming)

        drawFullscreenQuad()
    }

    private fun drawPhotoLayer(
        cfg: WallpaperConfig,
        pass: Int,
        px: Float,
        py: Float,
        subjectPx: Float,
        subjectPy: Float,
        dayNight: Float
    ) {
        val useCutout = cfg.depth.enableSubjectCutout && cfg.depth.clockZLayer != ClockZLayer.IN_FRONT && hasMaskTex
        val useInpaintedBg = useCutout && hasBgTex

        GLES30.glUseProgram(photoProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, photoTexId)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(photoProgram, "uPhotoTex"), 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (hasBgTex) bgTexId else photoTexId)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(photoProgram, "uBgTex"), 1)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (hasDepthTex) depthTexId else photoTexId)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(photoProgram, "uDepthTex"), 2)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (hasMaskTex) maskTexId else photoTexId)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(photoProgram, "uMaskTex"), 3)

        GLES30.glUniform1i(GLES30.glGetUniformLocation(photoProgram, "uPass"), pass)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(photoProgram, "uUseInpaintedBg"), if (useInpaintedBg) 1 else 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(photoProgram, "uPhotoAspect"), photoAspect)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(photoProgram, "uViewportAspect"), viewportWidth.toFloat() / viewportHeight.toFloat())
        GLES30.glUniform2f(GLES30.glGetUniformLocation(photoProgram, "uParallax"), px, py)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(photoProgram, "uSubjectParallax"), subjectPx, subjectPy)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(photoProgram, "uDisplacementStrength"), cfg.depth.displacementStrength)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(photoProgram, "uBackgroundBlur"), cfg.fx.backgroundBlur)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(photoProgram, "uMaskThreshold"), cfg.depth.maskThreshold)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(photoProgram, "uMaskFeather"), cfg.depth.maskFeather)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(photoProgram, "uDayNight"), dayNight)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(photoProgram, "uDimming"), cfg.fx.dimming)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(photoProgram, "uHasDepth"), if (hasDepthTex) 1 else 0)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(photoProgram, "uHasMask"), if (hasMaskTex) 1 else 0)

        drawFullscreenQuad()
    }

    private fun drawClockLayer(cfg: WallpaperConfig, px: Float, py: Float) {
        val effectiveOpacity = cfg.style.opacity * lockScreenFadeAlpha
        if (!cfg.clock.enabled || effectiveOpacity < 0.01f) return

        val nowMs = System.currentTimeMillis()
        val complications = complicationsProvider.readSnapshot(cfg.complications, nowMs)
        val fontFile: File? = assetStorage.resolveAsset(cfg.id, cfg.style.customFontAssetName)
        val rendered = clockTextureRenderer.renderIfNeeded(cfg, complications, fontFile, nowMs)
        if (rendered.changed || clockTexId == 0) {
            clockTexId = GlUtils.uploadTexture(rendered.bitmap, clockTexId)
        }

        // Compute Lock Screen override position/scale if enabled
        val useLockOverride = isLockScreenLocked &&
            cfg.lockScreen.behavior == com.depthclock.wallpaper.domain.model.LockScreenBehavior.CUSTOM_POSITION
        val posX = if (useLockOverride) cfg.lockScreen.customPosX else cfg.clock.posX
        val posY = if (useLockOverride) cfg.lockScreen.customPosY else cfg.clock.posY
        val scale = if (useLockOverride) cfg.lockScreen.customScale else cfg.clock.scale

        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        Matrix.perspectiveM(projectionMatrix, 0, 42f, aspect, 0.5f, 12f)
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0f, 3.2f, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projectionMatrix, 0, viewMatrix, 0)

        // Convert normalized [0..1] screen coords to world coords at z=0
        val frustumHalfH = 3.2f * kotlin.math.tan(Math.toRadians(21.0)).toFloat()
        val frustumHalfW = frustumHalfH * aspect
        val worldX = (posX - 0.5f) * 2f * frustumHalfW + px * 0.14f * cfg.depth.clockParallaxMultiplier
        val worldY = (0.5f - posY) * 2f * frustumHalfH - py * 0.14f * cfg.depth.clockParallaxMultiplier

        val quadHalfSize = frustumHalfW * 0.92f * scale

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, worldX, worldY, 0f)
        // Combine user 3D perspective tilt + subtle dynamic gyro tilt response
        val dynamicTiltY = cfg.clock.tiltY + px * 7.5f
        val dynamicTiltX = cfg.clock.tiltX - py * 6.5f
        Matrix.rotateM(modelMatrix, 0, dynamicTiltX, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, dynamicTiltY, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, -cfg.clock.rotationZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, quadHalfSize, quadHalfSize, 1f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        applyBlendMode(cfg.style.blendMode)

        GLES30.glUseProgram(clockProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, clockTexId)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(clockProgram, "uClockTex"), 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(clockProgram, "uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(clockProgram, "uOpacity"), effectiveOpacity)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(clockProgram, "uGlowIntensity"), cfg.style.glowIntensity)
        GlUtils.argbToRgbFloat(cfg.style.glowColor, rgbGlow)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(clockProgram, "uGlowColor"), 1, rgbGlow, 0)

        drawFullscreenQuad()
        setStandardBlend()
    }

    private fun drawParticles(cfg: WallpaperConfig, dt: Float, px: Float, py: Float) {
        val count = particleSystem.update(
            dtSeconds = dt,
            elapsedSeconds = elapsedSeconds,
            style = cfg.fx.particleStyle,
            density = cfg.fx.particleDensity,
            parallaxX = px,
            parallaxY = py,
            viewportScale = viewportWidth / 1080f
        )

        particleBuffer.position(0)
        particleBuffer.put(particleSystem.vertexData, 0, count * ParticleSystem.FLOATS_PER_PARTICLE)
        particleBuffer.position(0)

        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glUseProgram(particleProgram)
        GlUtils.argbToRgbFloat(cfg.scene.accentColor, rgbAccent)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(particleProgram, "uColor"), 1, rgbAccent, 0)
        GLES30.glUniform1i(
            GLES30.glGetUniformLocation(particleProgram, "uSoftBokeh"),
            if (cfg.fx.particleStyle == ParticleStyle.BOKEH) 1 else 0
        )

        val strideBytes = ParticleSystem.FLOATS_PER_PARTICLE * 4
        particleBuffer.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, strideBytes, particleBuffer)

        particleBuffer.position(2)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, strideBytes, particleBuffer)

        particleBuffer.position(3)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, strideBytes, particleBuffer)

        particleBuffer.position(4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, strideBytes, particleBuffer)

        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, count)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDisableVertexAttribArray(2)
        GLES30.glDisableVertexAttribArray(3)
        setStandardBlend()
    }

    private fun drawVignette(intensity: Float) {
        GLES30.glUseProgram(vignetteProgram)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(vignetteProgram, "uVignette"), intensity)
        drawFullscreenQuad()
    }

    private fun drawFullscreenQuad() {
        val stride = 4 * 4
        fullscreenQuadBuffer.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, stride, fullscreenQuadBuffer)

        fullscreenQuadBuffer.position(2)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, stride, fullscreenQuadBuffer)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
    }

    private fun setStandardBlend() {
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun applyBlendMode(mode: ClockBlendMode) {
        when (mode) {
            ClockBlendMode.NORMAL -> GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            ClockBlendMode.SCREEN -> GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_COLOR)
            ClockBlendMode.ADDITIVE -> GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            ClockBlendMode.OVERLAY -> GLES30.glBlendFunc(GLES30.GL_DST_COLOR, GLES30.GL_ONE)
            ClockBlendMode.MULTIPLY -> GLES30.glBlendFunc(GLES30.GL_DST_COLOR, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        }
    }

    private fun computeDayNightFactor(adaptive: Boolean): Float {
        if (!adaptive) return 0.65f
        val cal = Calendar.getInstance()
        val hourFrac = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
        // Smooth cosine wave peaking at 14:00 (1.0) and trough at 02:00 (0.0)
        return ((cos((hourFrac - 14.0) * PI / 12.0) + 1.0) * 0.5).toFloat().coerceIn(0f, 1f)
    }
}
