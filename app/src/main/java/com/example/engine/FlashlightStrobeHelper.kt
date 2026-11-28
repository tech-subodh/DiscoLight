package com.example.engine

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class FlashlightStrobeState(
    val isStrobeRunning: Boolean = false,
    val isLedLit: Boolean = false,
    val frequencyHz: Float = 0f,
    val dutyCycle: Float = 0.28f,
    val intensity: Float = 1f,
    val hasRearFlash: Boolean = false,
    val isTorchAvailable: Boolean = true,
    val maxStrengthLevel: Int = 1,
    val pulseCount: Long = 0L,
    val syncSourceLabel: String = "VISUALIZER"
)

/**
 * Dedicated rear-camera LED flashlight controller supporting:
 * - Rear flash discovery (`LENS_FACING_BACK` + `FLASH_INFO_AVAILABLE`) with safe fallback
 * - Real-time hardware availability tracking via [CameraManager.TorchCallback]
 * - Variable LED brightness on Android 13+ (API 33+) via `turnOnTorchWithStrengthLevel`
 * - Drift-compensated monotonic-clock frequency strobe oscillator (`0.5 Hz .. 12.0 Hz`)
 *   synchronized dynamically with the active visualizer frequency
 * - Exclusive hardware lock so Emergency SOS Morse strobing always overrides visualizer strobes
 */
class FlashlightStrobeHelper(context: Context) {

    companion object {
        const val MIN_STROBE_HZ = 0.5f
        const val MAX_STROBE_HZ = 12.0f
        const val MIN_DUTY_CYCLE = 0.14f
        const val MAX_DUTY_CYCLE = 0.55f
        private const val MIN_ON_DURATION_MS = 24L
        private const val MAX_ON_DURATION_MS = 140L
        private const val MIN_OFF_DURATION_MS = 35L
    }

    private val cameraManager: CameraManager? =
        context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val rearFlashCameraId: String? = findRearFlashCameraId()
    private val maxTorchStrengthLevel: Int = queryMaxTorchStrengthLevel(rearFlashCameraId)

    private val _state = MutableStateFlow(
        FlashlightStrobeState(
            hasRearFlash = rearFlashCameraId != null,
            isTorchAvailable = rearFlashCameraId != null,
            maxStrengthLevel = maxTorchStrengthLevel
        )
    )
    val state: StateFlow<FlashlightStrobeState> = _state.asStateFlow()

    val hasRearFlash: Boolean
        get() = rearFlashCameraId != null

    val isStrobeRunning: Boolean
        get() = strobeJob?.isActive == true

    @Volatile
    private var torchCurrentlyOn: Boolean = false

    @Volatile
    private var lastTorchToggleMs: Long = 0L

    @Volatile
    private var exclusiveLockHeld: Boolean = false

    @Volatile
    private var targetFrequencyHz: Float = 2.0f

    @Volatile
    private var targetIntensity: Float = 1.0f

    @Volatile
    private var targetDutyCycle: Float = 0.28f

    @Volatile
    private var targetSyncSourceLabel: String = "VISUALIZER"

    private var strobeJob: Job? = null
    private var pulseJob: Job? = null
    private var torchCallbackRegistered: Boolean = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == rearFlashCameraId) {
                torchCurrentlyOn = false
                _state.update { it.copy(isTorchAvailable = false, isLedLit = false) }
            }
        }

        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == rearFlashCameraId) {
                torchCurrentlyOn = enabled
                _state.update { it.copy(isTorchAvailable = true, isLedLit = enabled) }
            }
        }
    }

    init {
        if (rearFlashCameraId != null && cameraManager != null) {
            try {
                cameraManager.registerTorchCallback(
                    torchCallback,
                    Handler(Looper.getMainLooper())
                )
                torchCallbackRegistered = true
            } catch (_: Exception) {
                torchCallbackRegistered = false
            }
        }
    }

    private fun findRearFlashCameraId(): String? {
        val mgr = cameraManager ?: return null
        return try {
            mgr.cameraIdList.firstOrNull { id ->
                val chars = mgr.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: mgr.cameraIdList.firstOrNull { id ->
                val chars = mgr.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryMaxTorchStrengthLevel(cameraId: String?): Int {
        if (cameraId == null || cameraManager == null) return 1
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return 1
        return try {
            val chars = cameraManager.getCameraCharacteristics(cameraId)
            (chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1)
                .coerceAtLeast(1)
        } catch (_: Exception) {
            1
        }
    }

    /**
     * Starts a continuous, drift-compensated rear LED strobe oscillator locked to [frequencyHz].
     * Subsequent frequency adjustments can be pushed smoothly via [updateFrequency] without
     * interrupting or restarting the running oscillator loop.
     */
    fun startFrequencyStrobe(
        scope: CoroutineScope,
        frequencyHz: Float,
        intensity: Float = 1f,
        dutyCycle: Float = 0.28f,
        syncSourceLabel: String = "VISUALIZER"
    ): Boolean {
        if (exclusiveLockHeld || !hasRearFlash) return false

        targetFrequencyHz = frequencyHz.coerceIn(MIN_STROBE_HZ, MAX_STROBE_HZ)
        targetIntensity = intensity.coerceIn(0.25f, 1f)
        targetDutyCycle = dutyCycle.coerceIn(MIN_DUTY_CYCLE, MAX_DUTY_CYCLE)
        targetSyncSourceLabel = syncSourceLabel

        if (strobeJob?.isActive == true) {
            _state.update {
                it.copy(
                    isStrobeRunning = true,
                    frequencyHz = targetFrequencyHz,
                    dutyCycle = targetDutyCycle,
                    intensity = targetIntensity,
                    syncSourceLabel = targetSyncSourceLabel
                )
            }
            return true
        }

        pulseJob?.cancel()
        pulseJob = null

        _state.update {
            it.copy(
                isStrobeRunning = true,
                frequencyHz = targetFrequencyHz,
                dutyCycle = targetDutyCycle,
                intensity = targetIntensity,
                syncSourceLabel = targetSyncSourceLabel
            )
        }

        strobeJob = scope.launch(Dispatchers.Default) {
            var localPulseCount = _state.value.pulseCount
            try {
                while (isActive && !exclusiveLockHeld) {
                    val cycleStartMs = SystemClock.elapsedRealtime()
                    val hz = targetFrequencyHz.coerceIn(MIN_STROBE_HZ, MAX_STROBE_HZ)
                    val duty = targetDutyCycle.coerceIn(MIN_DUTY_CYCLE, MAX_DUTY_CYCLE)
                    val curIntensity = targetIntensity.coerceIn(0.25f, 1f)
                    val source = targetSyncSourceLabel

                    val periodMs = (1000f / hz).roundToLong().coerceIn(83L, 2000L)
                    val onMs = (periodMs * duty)
                        .roundToLong()
                        .coerceIn(MIN_ON_DURATION_MS, MAX_ON_DURATION_MS)

                    val turnedOn = applyTorchHardware(on = true, intensity = curIntensity, enforceDebounce = false)
                    if (turnedOn) {
                        localPulseCount++
                    }
                    _state.update {
                        it.copy(
                            isStrobeRunning = true,
                            isLedLit = turnedOn,
                            frequencyHz = hz,
                            dutyCycle = duty,
                            intensity = curIntensity,
                            pulseCount = localPulseCount,
                            syncSourceLabel = source
                        )
                    }

                    delay(onMs)
                    if (!isActive || exclusiveLockHeld) break

                    applyTorchHardware(on = false, intensity = 0f, enforceDebounce = false)
                    _state.update {
                        it.copy(
                            isStrobeRunning = true,
                            isLedLit = false,
                            frequencyHz = targetFrequencyHz,
                            intensity = targetIntensity,
                            syncSourceLabel = targetSyncSourceLabel
                        )
                    }

                    val elapsedMs = SystemClock.elapsedRealtime() - cycleStartMs
                    val offMs = (periodMs - elapsedMs).coerceAtLeast(MIN_OFF_DURATION_MS)
                    delay(offMs)
                }
            } finally {
                if (!exclusiveLockHeld) {
                    applyTorchHardware(on = false, intensity = 0f, enforceDebounce = false)
                }
                _state.update {
                    it.copy(
                        isStrobeRunning = false,
                        isLedLit = if (exclusiveLockHeld) it.isLedLit else false
                    )
                }
            }
        }
        return true
    }

    /**
     * Smoothly updates the running frequency-synchronized strobe oscillator in real time.
     */
    fun updateFrequency(
        frequencyHz: Float,
        intensity: Float = targetIntensity,
        syncSourceLabel: String? = null
    ) {
        val clampedHz = frequencyHz.coerceIn(MIN_STROBE_HZ, MAX_STROBE_HZ)
        val clampedIntensity = intensity.coerceIn(0.25f, 1f)
        targetFrequencyHz = clampedHz
        targetIntensity = clampedIntensity
        if (syncSourceLabel != null) {
            targetSyncSourceLabel = syncSourceLabel
        }
        if (strobeJob?.isActive == true) {
            _state.update {
                it.copy(
                    frequencyHz = clampedHz,
                    intensity = clampedIntensity,
                    syncSourceLabel = targetSyncSourceLabel
                )
            }
        }
    }

    fun setTorch(on: Boolean, intensity: Float = 1f): Boolean {
        if (exclusiveLockHeld) return false
        return applyTorchHardware(on = on, intensity = intensity, enforceDebounce = true)
    }

    fun pulseOnce(
        scope: CoroutineScope,
        durationMs: Long = 55L,
        intensity: Float = 1f
    ): Boolean {
        if (exclusiveLockHeld || !hasRearFlash) return false
        val now = SystemClock.elapsedRealtime()
        if (now - lastTorchToggleMs < 40L) return true
        val ok = applyTorchHardware(on = true, intensity = intensity, enforceDebounce = true)
        if (!ok) return false
        pulseJob?.cancel()
        pulseJob = scope.launch(Dispatchers.Default) {
            delay(durationMs.coerceIn(30L, 180L))
            if (!exclusiveLockHeld) {
                applyTorchHardware(on = false, intensity = 0f, enforceDebounce = true)
            }
        }
        return true
    }

    fun pulseDouble(scope: CoroutineScope, intensity: Float = 1f): Boolean {
        if (exclusiveLockHeld || !hasRearFlash) return false
        pulseJob?.cancel()
        pulseJob = scope.launch(Dispatchers.Default) {
            if (!exclusiveLockHeld) applyTorchHardware(true, intensity, enforceDebounce = false)
            delay(44L)
            if (!exclusiveLockHeld) applyTorchHardware(false, 0f, enforceDebounce = false)
            delay(62L)
            if (!exclusiveLockHeld) applyTorchHardware(true, intensity, enforceDebounce = false)
            delay(44L)
            if (!exclusiveLockHeld) applyTorchHardware(false, 0f, enforceDebounce = false)
        }
        return true
    }

    fun stopStrobeAndTurnOff() {
        if (exclusiveLockHeld) return
        strobeJob?.cancel()
        strobeJob = null
        pulseJob?.cancel()
        pulseJob = null
        if (torchCurrentlyOn) {
            applyTorchHardware(on = false, intensity = 0f, enforceDebounce = false)
        }
        _state.update { it.copy(isStrobeRunning = false, isLedLit = false) }
    }

    /**
     * Grants exclusive ownership of the rear LED flashlight (used by Emergency SOS Morse override).
     */
    fun acquireExclusiveLock() {
        exclusiveLockHeld = true
        strobeJob?.cancel()
        strobeJob = null
        pulseJob?.cancel()
        pulseJob = null
        applyTorchHardware(on = false, intensity = 0f, enforceDebounce = false)
        _state.update { it.copy(isStrobeRunning = false, isLedLit = false) }
    }

    /**
     * Direct hardware torch control reserved for the exclusive lock holder (e.g., SOS Morse beacon).
     */
    fun setTorchDirect(on: Boolean, intensity: Float = 1f): Boolean {
        return applyTorchHardware(on = on, intensity = intensity, enforceDebounce = false)
    }

    fun releaseExclusiveLock() {
        applyTorchHardware(on = false, intensity = 0f, enforceDebounce = false)
        exclusiveLockHeld = false
        _state.update { it.copy(isStrobeRunning = false, isLedLit = false) }
    }

    private fun applyTorchHardware(
        on: Boolean,
        intensity: Float,
        enforceDebounce: Boolean
    ): Boolean {
        val camId = rearFlashCameraId ?: return false
        val mgr = cameraManager ?: return false
        val now = SystemClock.elapsedRealtime()
        if (enforceDebounce && on == torchCurrentlyOn && (now - lastTorchToggleMs) < 30L) {
            return true
        }
        return try {
            if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxTorchStrengthLevel > 1) {
                val clamped = intensity.coerceIn(0.25f, 1f)
                val strengthLevel = (clamped * maxTorchStrengthLevel)
                    .roundToInt()
                    .coerceIn(1, maxTorchStrengthLevel)
                mgr.turnOnTorchWithStrengthLevel(camId, strengthLevel)
            } else {
                mgr.setTorchMode(camId, on)
            }
            torchCurrentlyOn = on
            lastTorchToggleMs = now
            _state.update { it.copy(isLedLit = on, isTorchAvailable = true) }
            true
        } catch (_: Exception) {
            torchCurrentlyOn = false
            _state.update { it.copy(isLedLit = false) }
            false
        }
    }

    fun release() {
        exclusiveLockHeld = false
        strobeJob?.cancel()
        strobeJob = null
        pulseJob?.cancel()
        pulseJob = null
        if (torchCurrentlyOn) {
            applyTorchHardware(on = false, intensity = 0f, enforceDebounce = false)
        }
        if (torchCallbackRegistered && cameraManager != null) {
            try {
                cameraManager.unregisterTorchCallback(torchCallback)
            } catch (_: Exception) {
            }
            torchCallbackRegistered = false
        }
        _state.update { it.copy(isStrobeRunning = false, isLedLit = false) }
    }
}
