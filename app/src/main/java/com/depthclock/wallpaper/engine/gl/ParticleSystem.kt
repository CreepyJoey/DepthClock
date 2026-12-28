package com.depthclock.wallpaper.engine.gl

import com.depthclock.wallpaper.domain.model.ParticleStyle
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-allocation particle pool for atmospheric depth bokeh, stardust, fireflies, and snow.
 * Packed float stride: [x, y, zDepth, sizePx, alpha] (5 floats per particle).
 */
class ParticleSystem(private val maxParticles: Int = 84) {

    private val posX = FloatArray(maxParticles)
    private val posY = FloatArray(maxParticles)
    private val depthZ = FloatArray(maxParticles)
    private val baseSize = FloatArray(maxParticles)
    private val phase = FloatArray(maxParticles)
    private val speedX = FloatArray(maxParticles)
    private val speedY = FloatArray(maxParticles)

    val vertexData = FloatArray(maxParticles * FLOATS_PER_PARTICLE)

    init {
        val rng = Random(42_1337)
        for (i in 0 until maxParticles) {
            posX[i] = rng.nextFloat() * 2.4f - 1.2f
            posY[i] = rng.nextFloat() * 2.4f - 1.2f
            depthZ[i] = 0.25f + rng.nextFloat() * 0.75f
            baseSize[i] = 0.45f + rng.nextFloat() * 0.95f
            phase[i] = rng.nextFloat() * 6.28318f
            speedX[i] = (rng.nextFloat() - 0.5f) * 0.06f
            speedY[i] = 0.02f + rng.nextFloat() * 0.08f
        }
    }

    fun update(
        dtSeconds: Float,
        elapsedSeconds: Float,
        style: ParticleStyle,
        density: Float,
        parallaxX: Float,
        parallaxY: Float,
        viewportScale: Float
    ): Int {
        val activeCount = (maxParticles * density.coerceIn(0.05f, 1f)).toInt().coerceIn(4, maxParticles)
        val dt = dtSeconds.coerceIn(0f, 0.08f)

        for (i in 0 until activeCount) {
            val z = depthZ[i]
            when (style) {
                ParticleStyle.BOKEH -> {
                    posX[i] += speedX[i] * dt * 0.6f
                    posY[i] += speedY[i] * dt * 0.45f
                }
                ParticleStyle.STARDUST -> {
                    posX[i] += speedX[i] * dt * 0.35f
                    posY[i] += speedY[i] * dt * 0.22f
                }
                ParticleStyle.FIREFLIES -> {
                    posX[i] += (speedX[i] + sin(elapsedSeconds * 1.1f + phase[i]) * 0.04f) * dt
                    posY[i] += (speedY[i] * 0.55f + sin(elapsedSeconds * 0.8f + phase[i] * 1.7f) * 0.03f) * dt
                }
                ParticleStyle.SNOW -> {
                    posX[i] += (sin(elapsedSeconds * 0.9f + phase[i]) * 0.05f) * dt
                    posY[i] -= speedY[i] * dt * 1.35f
                }
            }

            // Wrap seamlessly outside viewport margins
            if (posX[i] > 1.25f) posX[i] = -1.25f
            if (posX[i] < -1.25f) posX[i] = 1.25f
            if (posY[i] > 1.25f) posY[i] = -1.25f
            if (posY[i] < -1.25f) posY[i] = 1.25f

            val depthShift = 0.16f * (0.3f + z * 1.1f)
            val screenX = posX[i] + parallaxX * depthShift
            val screenY = posY[i] + parallaxY * depthShift

            val twinkle = 0.55f + 0.45f * sin(elapsedSeconds * (1.2f + z) + phase[i])
            val sizePx = when (style) {
                ParticleStyle.BOKEH -> (22f + baseSize[i] * 48f * z) * viewportScale
                ParticleStyle.STARDUST -> (4f + baseSize[i] * 8f * z) * viewportScale
                ParticleStyle.FIREFLIES -> (9f + baseSize[i] * 14f * z) * viewportScale
                ParticleStyle.SNOW -> (7f + baseSize[i] * 13f * z) * viewportScale
            }
            val alpha = when (style) {
                ParticleStyle.BOKEH -> (0.12f + 0.18f * z) * twinkle
                ParticleStyle.STARDUST -> (0.28f + 0.62f * z) * twinkle
                ParticleStyle.FIREFLIES -> (0.32f + 0.65f * z) * twinkle
                ParticleStyle.SNOW -> (0.35f + 0.5f * z)
            }

            val baseIdx = i * FLOATS_PER_PARTICLE
            vertexData[baseIdx] = screenX
            vertexData[baseIdx + 1] = screenY
            vertexData[baseIdx + 2] = z
            vertexData[baseIdx + 3] = sizePx
            vertexData[baseIdx + 4] = alpha
        }
        return activeCount
    }

    companion object {
        const val FLOATS_PER_PARTICLE = 5
    }
}
