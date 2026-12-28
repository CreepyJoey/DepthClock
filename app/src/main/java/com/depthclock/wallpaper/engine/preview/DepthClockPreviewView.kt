package com.depthclock.wallpaper.engine.preview

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.depthclock.wallpaper.data.local.AssetStorageManager
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import com.depthclock.wallpaper.engine.clock.DeviceComplicationsProvider
import com.depthclock.wallpaper.engine.gl.DepthClockRenderer
import com.depthclock.wallpaper.engine.motion.MotionSensorController
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Interactive full-screen OpenGL ES 3.0 live preview composable used inside the Editor.
 * Renders the exact same [DepthClockRenderer] pipeline as the live wallpaper service,
 * responds to real device gyroscope tilt, and supports direct-manipulation drag, pinch-to-scale,
 * and two-finger rotate on the clock!
 */
@Composable
fun DepthClockPreviewView(
    config: WallpaperConfig,
    assetStorage: AssetStorageManager,
    complicationsProvider: DeviceComplicationsProvider,
    modifier: Modifier = Modifier,
    assetRevision: Int = 0,
    simulateLockScreen: Boolean = false,
    enableDirectTouchEdit: Boolean = true,
    onClockTransformChanged: (posX: Float, posY: Float, scale: Float, rotationZ: Float) -> Unit = { _, _, _, _ -> }
) {
    val context = LocalContext.current
    val motionController = remember { MotionSensorController(context) }
    val coreRenderer = remember { DepthClockRenderer(assetStorage, complicationsProvider) }

    val glWrapper = remember {
        PreviewGlRenderer(coreRenderer, motionController)
    }

    LaunchedEffect(config, assetRevision, simulateLockScreen) {
        glWrapper.activeConfig = config
        coreRenderer.updateConfig(config, forceAssetReload = assetRevision > 0)
        coreRenderer.updateLockScreenLocked(simulateLockScreen)
    }

    DisposableEffect(Unit) {
        motionController.start(highRate = true)
        onDispose {
            motionController.stop()
        }
    }

    Box(
        modifier = modifier.then(
            if (enableDirectTouchEdit) {
                Modifier.pointerInput(config.id, config.clock.posX, config.clock.posY, config.clock.scale, config.clock.rotationZ) {
                    var posX = config.clock.posX
                    var posY = config.clock.posY
                    var scale = config.clock.scale
                    var rotation = config.clock.rotationZ

                    detectTransformGestures { _, pan, zoom, rotate ->
                        val w = size.width.coerceAtLeast(1).toFloat()
                        val h = size.height.coerceAtLeast(1).toFloat()
                        posX = (posX + pan.x / w).coerceIn(0.08f, 0.92f)
                        posY = (posY + pan.y / h).coerceIn(0.08f, 0.92f)
                        scale = (scale * zoom).coerceIn(0.35f, 2.4f)
                        rotation = (rotation + rotate).coerceIn(-45f, 45f)
                        onClockTransformChanged(posX, posY, scale, rotation)
                    }
                }
            } else {
                Modifier
            }
        )
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                DepthClockGlSurfaceView(ctx, glWrapper)
            }
        )
    }
}

@SuppressLint("ViewConstructor")
private class DepthClockGlSurfaceView(
    context: Context,
    renderer: GLSurfaceView.Renderer
) : GLSurfaceView(context) {
    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 0, 0)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean = false
}

private class PreviewGlRenderer(
    private val delegate: DepthClockRenderer,
    private val motionController: MotionSensorController
) : GLSurfaceView.Renderer {

    @Volatile
    var activeConfig: WallpaperConfig? = null

    private var lastFrameMs = System.currentTimeMillis()
    private var elapsedSec = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        delegate.onSurfaceCreated(gl, config)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        delegate.onSurfaceChanged(gl, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.currentTimeMillis()
        val dt = ((now - lastFrameMs) / 1000f).coerceIn(0.004f, 0.06f)
        lastFrameMs = now
        elapsedSec += dt

        val cfg = activeConfig
        val motion = motionController.step(
            dtSeconds = dt,
            elapsedSeconds = elapsedSec,
            damping = cfg?.motion?.damping ?: 0.12f,
            enableAmbient = cfg?.motion?.enableAmbientDrift ?: true,
            ambientAmount = cfg?.motion?.ambientDriftAmount ?: 0.35f
        )
        delegate.updateMotion(motion)
        delegate.onDrawFrame(gl)
    }
}
