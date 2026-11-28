package com.example.engine

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.AudioAnalysisFrame
import com.example.data.HapticPattern
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SosStrobeState(
    val isActive: Boolean = false,
    val isLightOn: Boolean = false,
    val activeSymbolIndex: Int = -1,
    val currentLetter: String = "S",
    val cycleCount: Int = 0,
    val hasHardwareFlash: Boolean = false,
    val screenBeaconEnabled: Boolean = true
)

private data class MorseSymbol(
    val index: Int,
    val letter: String,
    val onDurationMs: Long,
    val offDurationMs: Long
)

class HardwareController(private val context: Context) {

    val flashlightHelper = FlashlightStrobeHelper(context)
    val flashlightStrobeState: StateFlow<FlashlightStrobeState> = flashlightHelper.state

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    @Volatile
    private var lastHapticTriggerMs: Long = 0L

    private var sosJob: Job? = null

    @Volatile
    private var sosExclusiveTorchLock: Boolean = false

    @Volatile
    private var sosScreenBeaconEnabled: Boolean = true

    private val _sosState = MutableStateFlow(SosStrobeState())
    val sosState: StateFlow<SosStrobeState> = _sosState.asStateFlow()

    val hasHardwareFlash: Boolean
        get() = flashlightHelper.hasRearFlash

    val isFlashlightFrequencyStrobeRunning: Boolean
        get() = flashlightHelper.isStrobeRunning

    val isSosActive: Boolean
        get() = _sosState.value.isActive

    val hasVibratorHardware: Boolean
        get() = vibrator?.hasVibrator() == true

    fun applyWindowConfig(
        activity: Activity,
        isActiveLightMode: Boolean,
        lowBrightness: Boolean,
        keepScreenAwake: Boolean,
        hideNavButtons: Boolean,
        rotateScreen: Boolean
    ) {
        val window = activity.window ?: return
        val params = window.attributes

        // Automatic Full Brightness Behavior:
        // Home/Options = system brightness (-1f); Active Light Modes = 1.0f (100% peak) unless lowBrightness is ON
        params.screenBrightness = when {
            !isActiveLightMode -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            lowBrightness -> 0.25f
            else -> 1.0f
        }
        window.attributes = params

        // Keep Screen Awake (Wake Lock via window flag)
        if (isActiveLightMode && keepScreenAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        // Fullscreen / Immersive mode
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isActiveLightMode && hideNavButtons) {
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }

        // Orientation lock
        val desiredOrientation = if (rotateScreen) {
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (activity.requestedOrientation != desiredOrientation) {
            activity.requestedOrientation = desiredOrientation
        }
    }

    fun setTorch(on: Boolean, intensity: Float = 1f): Boolean {
        if (sosExclusiveTorchLock) return false
        return flashlightHelper.setTorch(on = on, intensity = intensity)
    }

    fun startFlashlightFrequencyStrobe(
        scope: CoroutineScope,
        frequencyHz: Float,
        intensity: Float = 1f,
        dutyCycle: Float = 0.28f,
        syncSourceLabel: String = "VISUALIZER"
    ): Boolean {
        if (sosExclusiveTorchLock) return false
        return flashlightHelper.startFrequencyStrobe(
            scope = scope,
            frequencyHz = frequencyHz,
            intensity = intensity,
            dutyCycle = dutyCycle,
            syncSourceLabel = syncSourceLabel
        )
    }

    fun updateFlashlightFrequency(
        frequencyHz: Float,
        intensity: Float = 1f,
        syncSourceLabel: String? = null
    ) {
        if (sosExclusiveTorchLock) return
        flashlightHelper.updateFrequency(
            frequencyHz = frequencyHz,
            intensity = intensity,
            syncSourceLabel = syncSourceLabel
        )
    }

    fun stopFlashlightFrequencyStrobe() {
        if (sosExclusiveTorchLock) return
        flashlightHelper.stopStrobeAndTurnOff()
    }

    fun pulseTorch(scope: CoroutineScope, durationMs: Long = 55L, intensity: Float = 1f): Boolean {
        if (sosExclusiveTorchLock) return false
        return flashlightHelper.pulseOnce(scope = scope, durationMs = durationMs, intensity = intensity)
    }

    fun pulseDoubleTorch(scope: CoroutineScope, intensity: Float = 1f): Boolean {
        if (sosExclusiveTorchLock) return false
        return flashlightHelper.pulseDouble(scope = scope, intensity = intensity)
    }

    fun forceTorchOff() {
        if (sosExclusiveTorchLock) return
        flashlightHelper.stopStrobeAndTurnOff()
    }

    /**
     * Activates an International Morse Code SOS emergency pattern (··· --- ···)
     * with exclusive hardware LED flashlight lock, overriding all active visualizer torch pulses.
     */
    fun startSosEmergency(
        scope: CoroutineScope,
        screenBeaconEnabled: Boolean = true,
        shouldVibrateOnPulse: () -> Boolean = { false }
    ) {
        sosJob?.cancel()

        val hardwareFlashAvailable = hasHardwareFlash
        sosExclusiveTorchLock = true
        flashlightHelper.acquireExclusiveLock()
        sosScreenBeaconEnabled = screenBeaconEnabled

        // Standard International Morse Code unit (180ms): dot=1u, dash=3u, intra=1u, inter-letter=3u, cycle-gap=7u
        val unitMs = 180L
        val sosSequence = listOf(
            MorseSymbol(0, "S", unitMs, unitMs),
            MorseSymbol(1, "S", unitMs, unitMs),
            MorseSymbol(2, "S", unitMs, unitMs * 3L),
            MorseSymbol(3, "O", unitMs * 3L, unitMs),
            MorseSymbol(4, "O", unitMs * 3L, unitMs),
            MorseSymbol(5, "O", unitMs * 3L, unitMs * 3L),
            MorseSymbol(6, "S", unitMs, unitMs),
            MorseSymbol(7, "S", unitMs, unitMs),
            MorseSymbol(8, "S", unitMs, unitMs * 7L)
        )

        _sosState.value = SosStrobeState(
            isActive = true,
            isLightOn = false,
            activeSymbolIndex = -1,
            currentLetter = "S",
            cycleCount = 1,
            hasHardwareFlash = hardwareFlashAvailable,
            screenBeaconEnabled = screenBeaconEnabled
        )

        sosJob = scope.launch(Dispatchers.Default) {
            var cycle = 1
            try {
                while (isActive && sosExclusiveTorchLock) {
                    for (symbol in sosSequence) {
                        if (!isActive || !sosExclusiveTorchLock) break

                        flashlightHelper.setTorchDirect(true, intensity = 1f)
                        _sosState.value = SosStrobeState(
                            isActive = true,
                            isLightOn = true,
                            activeSymbolIndex = symbol.index,
                            currentLetter = symbol.letter,
                            cycleCount = cycle,
                            hasHardwareFlash = hardwareFlashAvailable,
                            screenBeaconEnabled = sosScreenBeaconEnabled
                        )

                        if (shouldVibrateOnPulse()) {
                            val vibDur = if (symbol.onDurationMs > unitMs) 70L else 28L
                            vibratePulse(durationMs = vibDur, amplitude = 240)
                        }

                        delay(symbol.onDurationMs)

                        flashlightHelper.setTorchDirect(false)
                        _sosState.value = _sosState.value.copy(
                            isLightOn = false,
                            screenBeaconEnabled = sosScreenBeaconEnabled
                        )

                        delay(symbol.offDurationMs)
                    }
                    cycle++
                }
            } finally {
                flashlightHelper.releaseExclusiveLock()
                sosExclusiveTorchLock = false
                _sosState.value = SosStrobeState(
                    isActive = false,
                    isLightOn = false,
                    activeSymbolIndex = -1,
                    currentLetter = "S",
                    cycleCount = 0,
                    hasHardwareFlash = hardwareFlashAvailable,
                    screenBeaconEnabled = sosScreenBeaconEnabled
                )
            }
        }
    }

    fun setSosScreenBeacon(enabled: Boolean) {
        sosScreenBeaconEnabled = enabled
        if (_sosState.value.isActive) {
            _sosState.value = _sosState.value.copy(screenBeaconEnabled = enabled)
        }
    }

    fun stopSosEmergency() {
        sosExclusiveTorchLock = false
        sosJob?.cancel()
        sosJob = null
        flashlightHelper.releaseExclusiveLock()
        _sosState.value = SosStrobeState(
            isActive = false,
            isLightOn = false,
            activeSymbolIndex = -1,
            currentLetter = "S",
            cycleCount = 0,
            hasHardwareFlash = hasHardwareFlash,
            screenBeaconEnabled = sosScreenBeaconEnabled
        )
    }

    /**
     * Triggers sculpted, beat-synced haptic waveforms modulated by live audio bass/mid/high energy
     * and 4/4 bar position so users feel the pulse of the music in sync with the screen lights.
     */
    fun triggerBeatHaptic(
        frame: AudioAnalysisFrame,
        pattern: HapticPattern,
        strengthPercent: Int = 80
    ) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return

        val now = System.currentTimeMillis()
        val minCooldownMs = when (pattern) {
            HapticPattern.CRISP_STROBE -> 85L
            HapticPattern.DOUBLE_PULSE -> 130L
            else -> 105L
        }
        if (now - lastHapticTriggerMs < minCooldownMs) return
        lastHapticTriggerMs = now

        val strengthScale = (strengthPercent.coerceIn(20, 100) / 100f)
        val beatEnergy = (frame.beatIntensity * 0.65f + frame.bass * 0.35f).coerceIn(0.35f, 1f)
        val peakAmp = (beatEnergy * strengthScale * 255f).toInt().coerceIn(45, 255)
        val midAmp = ((frame.mid * 0.5f + beatEnergy * 0.5f) * strengthScale * 210f).toInt().coerceIn(30, 235)
        val softAmp = (peakAmp * 0.45f).toInt().coerceIn(25, 160)

        when (pattern) {
            HapticPattern.KICK_THUMP -> {
                // Punchy bass kick attack with smooth sub-bass decay
                val timings = longArrayOf(0L, 24L, 18L, 14L)
                val amps = intArrayOf(0, peakAmp, (peakAmp * 0.62f).toInt().coerceAtLeast(25), softAmp)
                playWaveform(vib, timings, amps)
            }

            HapticPattern.DOUBLE_PULSE -> {
                // Club heartbeat double-thump ("ba-dum!")
                val timings = longArrayOf(0L, 20L, 48L, 32L)
                val amps = intArrayOf(0, (peakAmp * 0.72f).toInt().coerceAtLeast(35), 0, peakAmp)
                playWaveform(vib, timings, amps)
            }

            HapticPattern.CLUB_GROOVE -> {
                // Musical 4/4 bar accenting: Beat 1 heavy drop, Beats 2 & 4 crisp snare double-tap, Beat 3 punchy kick
                when ((frame.beatCount % 4L).toInt()) {
                    0 -> {
                        val timings = longArrayOf(0L, 34L, 16L, 20L)
                        val amps = intArrayOf(0, peakAmp, (peakAmp * 0.65f).toInt().coerceAtLeast(30), softAmp)
                        playWaveform(vib, timings, amps)
                    }
                    1, 3 -> {
                        val timings = longArrayOf(0L, 16L, 32L, 14L)
                        val amps = intArrayOf(0, midAmp, 0, (peakAmp * 0.85f).toInt().coerceAtLeast(35))
                        playWaveform(vib, timings, amps)
                    }
                    else -> {
                        val timings = longArrayOf(0L, 24L, 14L)
                        val amps = intArrayOf(0, (peakAmp * 0.88f).toInt().coerceAtLeast(35), softAmp)
                        playWaveform(vib, timings, amps)
                    }
                }
            }

            HapticPattern.BASS_RIPPLE -> {
                // Multi-stage bass-to-high energy wave envelope
                val riseAmp = ((0.4f + frame.mid * 0.6f) * strengthScale * 175f).toInt().coerceIn(30, 200)
                val tailAmp = ((0.3f + frame.high * 0.7f) * strengthScale * 145f).toInt().coerceIn(25, 175)
                val timings = longArrayOf(0L, 14L, 24L, 22L, 18L)
                val amps = intArrayOf(0, riseAmp, peakAmp, midAmp, tailAmp)
                playWaveform(vib, timings, amps)
            }

            HapticPattern.CRISP_STROBE -> {
                // Ultra-crisp staccato transient snap synced to fast strobes
                val timings = longArrayOf(0L, 16L)
                val amps = intArrayOf(0, peakAmp)
                playWaveform(vib, timings, amps)
            }
        }
    }

    /**
     * Triggers crisp, speed-adaptive haptic pulses locked 1:1 to visual strobe flash cycles.
     */
    fun triggerStrobeRhythmHaptic(
        flashIndex: Long,
        intensity: Float,
        speedFactor: Float,
        pattern: HapticPattern,
        strengthPercent: Int = 80
    ) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return

        val now = System.currentTimeMillis()
        // Tighten cooldown dynamically at higher strobe speeds while preventing motor buzz
        val adaptiveCooldownMs = (118L - (speedFactor.coerceIn(0.35f, 2.0f) * 32L))
            .toLong()
            .coerceIn(58L, 125L)
        if (now - lastHapticTriggerMs < adaptiveCooldownMs) return
        lastHapticTriggerMs = now

        val strengthScale = strengthPercent.coerceIn(20, 100) / 100f
        val energy = intensity.coerceIn(0.45f, 1.0f)
        val peakAmp = (energy * strengthScale * 255f).toInt().coerceIn(50, 255)
        val accentAmp = (peakAmp * 0.7f).toInt().coerceIn(32, 220)
        val fastMode = speedFactor > 1.35f

        when (pattern) {
            HapticPattern.CRISP_STROBE -> {
                val dur = if (fastMode) 12L else 18L
                playWaveform(vib, longArrayOf(0L, dur), intArrayOf(0, peakAmp))
            }

            HapticPattern.CLUB_GROOVE -> {
                val isDownbeat = (flashIndex % 4L) == 0L
                if (isDownbeat) {
                    val dur = if (fastMode) 22L else 30L
                    playWaveform(vib, longArrayOf(0L, dur), intArrayOf(0, peakAmp))
                } else {
                    val dur = if (fastMode) 12L else 18L
                    playWaveform(vib, longArrayOf(0L, dur), intArrayOf(0, accentAmp))
                }
            }

            HapticPattern.DOUBLE_PULSE -> {
                if (fastMode) {
                    playWaveform(vib, longArrayOf(0L, 15L), intArrayOf(0, peakAmp))
                } else {
                    playWaveform(
                        vib,
                        longArrayOf(0L, 14L, 26L, 20L),
                        intArrayOf(0, accentAmp, 0, peakAmp)
                    )
                }
            }

            HapticPattern.KICK_THUMP -> {
                val dur = if (fastMode) 18L else 26L
                playWaveform(vib, longArrayOf(0L, dur, 12L), intArrayOf(0, peakAmp, accentAmp))
            }

            HapticPattern.BASS_RIPPLE -> {
                val dur = if (fastMode) 16L else 22L
                playWaveform(
                    vib,
                    longArrayOf(0L, dur / 2, dur),
                    intArrayOf(0, accentAmp, peakAmp)
                )
            }
        }
    }

    /**
     * Immediate tactile demo pulse when selecting a pattern in Options or cycling live.
     */
    fun playHapticPatternPreview(pattern: HapticPattern, strengthPercent: Int = 80) {
        lastHapticTriggerMs = 0L
        val previewFrame = AudioAnalysisFrame(
            bass = 0.92f,
            mid = 0.75f,
            high = 0.65f,
            energy = 0.88f,
            isBeat = true,
            beatIntensity = 0.95f,
            beatCount = 0L
        )
        triggerBeatHaptic(previewFrame, pattern, strengthPercent)
    }

    /**
     * High-impact shockwave burst for SHAKE mode triggers.
     */
    fun triggerShakeImpactHaptic(intensity: Float, strengthPercent: Int = 90) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val scale = (intensity.coerceIn(0.5f, 1f) * (strengthPercent.coerceIn(20, 100) / 100f))
        val maxAmp = (scale * 255f).toInt().coerceIn(90, 255)
        val echoAmp = (maxAmp * 0.55f).toInt().coerceIn(40, 180)
        val timings = longArrayOf(0L, 38L, 32L, 22L)
        val amps = intArrayOf(0, maxAmp, 0, echoAmp)
        playWaveform(vib, timings, amps)
    }

    fun vibratePulse(durationMs: Long = 35L, amplitude: Int = 180) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amp = if (vib.hasAmplitudeControl()) {
                    amplitude.coerceIn(1, 255)
                } else {
                    VibrationEffect.DEFAULT_AMPLITUDE
                }
                vib.vibrate(
                    VibrationEffect.createOneShot(durationMs.coerceIn(15L, 180L), amp)
                )
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        } catch (_: Exception) {
            // Gracefully ignore if vibration unavailable
        }
    }

    private fun playWaveform(vib: Vibrator, timings: LongArray, amplitudes: IntArray) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (vib.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(timings, amplitudes, -1)
                } else {
                    // Convert amplitude-only envelope into crisp on/off timings for basic motors
                    val fallbackTimings = timings.mapIndexed { idx, ms ->
                        if (idx == 0) 0L else ms.coerceIn(12L, 50L)
                    }.toLongArray()
                    VibrationEffect.createWaveform(fallbackTimings, -1)
                }
                vib.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(timings, -1)
            }
        } catch (_: Exception) {
            // Gracefully ignore if vibration hardware unavailable
        }
    }

    fun cancelVibration() {
        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
    }

    fun release() {
        stopSosEmergency()
        flashlightHelper.release()
        cancelVibration()
    }
}
