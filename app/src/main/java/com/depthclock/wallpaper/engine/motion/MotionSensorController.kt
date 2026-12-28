package com.depthclock.wallpaper.engine.motion

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.atan2

/**
 * Listens to Android Rotation Vector (with Gravity / Accelerometer fallback)
 * and feeds normalized pitch/roll angles into [MotionDampingFilter].
 */
class MotionSensorController(
    context: Context,
    private val filter: MotionDampingFilter = MotionDampingFilter()
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private var isRegistered = false

    fun start(highRate: Boolean = true) {
        if (isRegistered || rotationSensor == null) return
        val delay = if (highRate) SensorManager.SENSOR_DELAY_GAME else SensorManager.SENSOR_DELAY_UI
        isRegistered = sensorManager?.registerListener(this, rotationSensor, delay) == true
    }

    fun stop() {
        if (!isRegistered) return
        sensorManager?.unregisterListener(this)
        isRegistered = false
    }

    fun resetPose() {
        filter.reset()
    }

    fun onLauncherSwipe(xOffset: Float) {
        filter.onLauncherSwipeOffset(xOffset)
    }

    fun step(
        dtSeconds: Float,
        elapsedSeconds: Float,
        damping: Float,
        enableAmbient: Boolean,
        ambientAmount: Float
    ): MotionState = filter.step(dtSeconds, elapsedSeconds, damping, enableAmbient, ambientAmount)

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                // orientationAngles[1] = pitch, orientationAngles[2] = roll
                val roll = orientationAngles[2]
                val pitch = orientationAngles[1]
                filter.onRawTilt(roll, pitch)
            }
            Sensor.TYPE_GRAVITY,
            Sensor.TYPE_ACCELEROMETER -> {
                val gx = event.values[0]
                val gy = event.values[1]
                val gz = event.values[2]
                val roll = atan2(-gx, gz)
                val pitch = atan2(gy, gz)
                filter.onRawTilt(roll, pitch)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
