package com.deeper.hirz.lock

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock

/**
 * Whether the phone lies screen down, from the gravity sensor (the accelerometer where
 * there is none). The z axis reads about +9.8 screen up and -9.8 screen down. It counts
 * as down below [DOWN] for [HOLD_MS], and as picked up again above [UP].
 */
class FaceDown(private val clock: () -> Long = SystemClock::elapsedRealtime) : SensorEventListener {

    var isDown = false
        private set
    private var since: Long? = null
    private var manager: SensorManager? = null

    fun reading(z: Float) {
        when {
            isDown -> if (z > UP) {
                isDown = false
                since = null
            }
            z < DOWN -> {
                val start = since ?: clock().also { since = it }
                if (clock() - start >= HOLD_MS) isDown = true
            }
            else -> since = null
        }
    }

    fun start(context: Context) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return
        sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        manager = sensors
    }

    fun stop() {
        manager?.unregisterListener(this)
        manager = null
        isDown = false
        since = null
    }

    override fun onSensorChanged(event: SensorEvent) = reading(event.values[2])

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        const val DOWN = -8.5f
        const val UP = -7f
        const val HOLD_MS = 500L
    }
}
