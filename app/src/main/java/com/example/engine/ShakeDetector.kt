package com.example.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.math.sqrt

data class ShakeState(
    val sensorAvailable: Boolean = false,
    val isListening: Boolean = false,
    val currentGForce: Float = 0f,
    val shakeCount: Long = 0L,
    val lastShakeTimestampMs: Long = 0L
)

class ShakeDetector(
    context: Context,
    private val onShakeDetected: (intensity: Float) -> Unit
) : SensorEventListener {

    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _state = MutableStateFlow(
        ShakeState(sensorAvailable = accelerometer != null)
    )
    val state: StateFlow<ShakeState> = _state.asStateFlow()

    @Volatile
    private var sensitivity: Int = 50

    private var lastShakeTimeMs: Long = 0L
    private var lastUiEmitTimeMs: Long = 0L
    private var lastEmittedGForce: Float = 0f
    private var lastTotalMag: Float = SensorManager.GRAVITY_EARTH
    private var gravityBaseline: Float = SensorManager.GRAVITY_EARTH

    fun setSensitivity(value: Int) {
        sensitivity = value.coerceIn(1, 100)
    }

    fun start() {
        val accel = accelerometer ?: return
        sensorManager?.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME)
        _state.update { it.copy(isListening = true, sensorAvailable = true) }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
        lastEmittedGForce = 0f
        _state.update { it.copy(isListening = false, currentGForce = 0f) }
    }

    fun calibrate() {
        // Capture measured resting gravity magnitude when within realistic bounds
        gravityBaseline = if (lastTotalMag in 5f..15f) lastTotalMag else SensorManager.GRAVITY_EARTH
        lastEmittedGForce = 0f
        _state.update { it.copy(currentGForce = 0f) }
    }

    fun triggerSimulatedShake() {
        val now = System.currentTimeMillis()
        lastShakeTimeMs = now
        lastUiEmitTimeMs = now
        lastEmittedGForce = 3.2f
        _state.update {
            it.copy(
                currentGForce = 3.2f,
                shakeCount = it.shakeCount + 1,
                lastShakeTimestampMs = now
            )
        }
        onShakeDetected(1.0f)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val totalMag = sqrt(x * x + y * y + z * z)
        lastTotalMag = totalMag
        val linearAccel = abs(totalMag - gravityBaseline)
        val gForce = linearAccel / SensorManager.GRAVITY_EARTH

        // Higher sensitivity -> lower G-force threshold (0.65G .. 2.2G)
        val thresholdG = 2.2f - (sensitivity / 100f) * 1.55f
        val now = System.currentTimeMillis()

        if (gForce >= thresholdG && (now - lastShakeTimeMs) > 160L) {
            lastShakeTimeMs = now
            lastUiEmitTimeMs = now
            lastEmittedGForce = gForce
            val intensity = ((gForce - thresholdG) / 2.2f + 0.55f).coerceIn(0.5f, 1f)
            _state.update {
                it.copy(
                    currentGForce = gForce,
                    shakeCount = it.shakeCount + 1,
                    lastShakeTimestampMs = now
                )
            }
            onShakeDetected(intensity)
        } else if (now - lastUiEmitTimeMs >= 50L && abs(gForce - lastEmittedGForce) >= 0.04f) {
            // Throttle idle meter emissions (~20 Hz max, only on visible delta) to avoid 50 Hz UI churn
            lastUiEmitTimeMs = now
            lastEmittedGForce = gForce
            _state.update { it.copy(currentGForce = gForce) }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
