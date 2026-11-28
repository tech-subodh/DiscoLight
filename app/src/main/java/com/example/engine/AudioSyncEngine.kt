package com.example.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.audiofx.Visualizer
import android.net.Uri
import androidx.core.content.ContextCompat
import com.example.data.ActiveAudioSource
import com.example.data.AudioAnalysisFrame
import com.example.data.AudioInputMode
import com.example.data.BUILT_IN_DEMO_TRACKS
import com.example.data.DemoTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class AudioSyncEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _analysisFlow = MutableStateFlow(AudioAnalysisFrame())
    val analysisFlow: StateFlow<AudioAnalysisFrame> = _analysisFlow.asStateFlow()

    private val _isPlayingMusic = MutableStateFlow(false)
    val isPlayingMusic: StateFlow<Boolean> = _isPlayingMusic.asStateFlow()

    private val _isMicActive = MutableStateFlow(false)
    val isMicActive: StateFlow<Boolean> = _isMicActive.asStateFlow()

    private val _currentTrackTitle = MutableStateFlow(BUILT_IN_DEMO_TRACKS.first().title)
    val currentTrackTitle: StateFlow<String> = _currentTrackTitle.asStateFlow()

    private var currentDemoIndex: Int = 0
    private var localTrackUri: Uri? = null
    private var localTrackName: String? = null
    private var usingLocalTrack: Boolean = false

    @Volatile
    private var sensitivity: Int = 50

    @Volatile
    private var beatDetectionSensitivity: Int = 55

    @Volatile
    private var micInputSensitivity: Int = 55 // 1 = Loud Club (-11 dB) .. 100 = Quiet Room (+12.5 dB)

    @Volatile
    private var bassTrebleBalance: Int = 25 // 0 = Bass Focus, 50 = Balanced, 100 = Treble Focus

    @Volatile
    private var audioInputMode: AudioInputMode = AudioInputMode.MUSIC_PLAYER

    @Volatile
    private var micManualOverride: Boolean = false

    @Volatile
    private var engineRunning: Boolean = false

    private var beatCounter: Long = 0L
    private var lastBeatTimeMs: Long = 0L

    // Demo synth playback job
    private var demoSynthJob: Job? = null
    private val synthTrackLock = Any()
    private var synthAudioTrack: AudioTrack? = null

    // Local MediaPlayer & Visualizer
    private var mediaPlayer: MediaPlayer? = null
    private var mediaVisualizer: Visualizer? = null
    private val latestVisualizerBands = FloatArray(24)

    // Live Microphone AudioRecord job & Ambient BPM Detector
    private var micJob: Job? = null
    private val audioRecordLock = Any()
    private var audioRecord: AudioRecord? = null
    private val ambientBpmDetector = AmbientBpmDetector(sampleRate = 44100, frameSize = 512)

    // Precomputed DSP lookup tables for zero-allocation 86 Hz microphone FFT processing
    private val micFftSize = 512
    private val hannWindow = FloatArray(micFftSize) { i ->
        0.5f * (1f - cos(2.0 * PI * i / (micFftSize - 1)).toFloat())
    }
    private val fftBinStarts = IntArray(24) { b ->
        val half = micFftSize / 2
        (1 + (b.toFloat() / 24f).pow(1.6f) * (half - 2)).toInt().coerceIn(1, half - 1)
    }
    private val fftBinEnds = IntArray(24) { b ->
        val half = micFftSize / 2
        val start = fftBinStarts[b]
        max(
            start + 1,
            (1 + ((b + 1).toFloat() / 24f).pow(1.6f) * (half - 1)).toInt()
        ).coerceAtMost(half)
    }

    // Master analysis loop (for Auto / Local music / Synth telemetry)
    private var analysisLoopJob: Job? = null

    // Shared reactive energy buffers from synth
    @Volatile
    private var synthBass = 0f

    @Volatile
    private var synthMid = 0f

    @Volatile
    private var synthHigh = 0f

    @Volatile
    private var synthBeatPulse = 0f

    private val synthBands = FloatArray(24)

    fun setSensitivity(value: Int) {
        sensitivity = value.coerceIn(1, 100)
    }

    fun setBeatCalibration(sensitivityPercent: Int, bassTreblePercent: Int) {
        beatDetectionSensitivity = sensitivityPercent.coerceIn(1, 100)
        bassTrebleBalance = bassTreblePercent.coerceIn(0, 100)
    }

    fun setMicInputSensitivity(percent: Int) {
        micInputSensitivity = percent.coerceIn(1, 100)
    }

    /**
     * Combines bass, mid, and treble band energies according to the user's
     * global Bass <-> Treble balance (0 = heavy bass kick focus, 50 = balanced, 100 = crisp treble/hi-hat focus).
     */
    private fun computeWeightedPeakSignal(bass: Float, mid: Float, high: Float): Float {
        val t = bassTrebleBalance / 100f
        val bassWeight = (1f - t).pow(1.25f) * 0.85f + 0.08f
        val trebleWeight = t.pow(1.25f) * 0.85f + 0.08f
        val midWeight = 0.28f * (1f - kotlin.math.abs(t - 0.5f) * 1.3f).coerceIn(0.12f, 1f)
        val totalWeight = bassWeight + midWeight + trebleWeight
        return ((bass * bassWeight + mid * midWeight + high * trebleWeight) / totalWeight)
            .coerceIn(0f, 1f)
    }

    /**
     * Returns dynamic (thresholdMultiplier, minFloor, debounceMs) calibrated by the global
     * Beat Detection Sensitivity slider (1..100%).
     */
    private fun computeBeatCalibrationParams(): Triple<Float, Float, Long> {
        val s = beatDetectionSensitivity / 100f
        // Aggressive (high s) -> lower multiplier (1.06x), lower floor (0.09), shorter debounce (105ms)
        // Calm (low s) -> higher multiplier (1.82x), higher floor (0.28), longer debounce (245ms)
        val thresholdMultiplier = (1.82f - s * 0.76f).coerceIn(1.06f, 1.82f)
        val minFloor = (0.28f - s * 0.19f).coerceIn(0.09f, 0.28f)
        val debounceMs = (245L - (s * 140f).toLong()).coerceIn(105L, 245L)
        return Triple(thresholdMultiplier, minFloor, debounceMs)
    }

    fun setAudioInputMode(mode: AudioInputMode, masterMicEnabled: Boolean) {
        audioInputMode = mode
        if (!masterMicEnabled && mode != AudioInputMode.MICROPHONE) {
            micManualOverride = false
            stopMicrophone()
        } else if (engineRunning) {
            syncActiveSource()
        }
    }

    fun setMicOverride(enabled: Boolean): Boolean {
        if (enabled && !hasMicPermission()) {
            return false
        }
        micManualOverride = enabled
        if (enabled) {
            if (engineRunning) startMicrophone()
        } else {
            stopMicrophone()
        }
        return true
    }

    fun forceStopMicrophone() {
        micManualOverride = false
        stopMicrophone()
    }

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startEngine() {
        if (engineRunning) return
        engineRunning = true
        syncActiveSource()
        startMasterAnalysisLoop()
    }

    fun stopEngine(keepMusicPlaying: Boolean = false) {
        engineRunning = false
        stopMicrophone()
        analysisLoopJob?.cancel()
        analysisLoopJob = null
        if (!keepMusicPlaying) {
            pauseMusic()
        }
    }

    private fun syncActiveSource() {
        val shouldRunMic = micManualOverride || audioInputMode == AudioInputMode.MICROPHONE
        if (shouldRunMic && hasMicPermission()) {
            startMicrophone()
        } else {
            stopMicrophone()
        }
    }

    fun selectLocalAudio(uri: Uri, displayName: String) {
        localTrackUri = uri
        localTrackName = displayName
        usingLocalTrack = true
        _currentTrackTitle.value = displayName
        if (_isPlayingMusic.value) {
            stopMusicInternal()
            startMusicInternal()
        }
    }

    fun togglePlayPause() {
        if (_isPlayingMusic.value) {
            pauseMusic()
        } else {
            playMusic()
        }
    }

    fun playMusic() {
        if (_isPlayingMusic.value) return
        _isPlayingMusic.value = true
        startMusicInternal()
    }

    fun pauseMusic() {
        _isPlayingMusic.value = false
        stopMusicInternal()
    }

    fun nextTrack() {
        if (usingLocalTrack) {
            usingLocalTrack = false
            currentDemoIndex = 0
        } else {
            currentDemoIndex = (currentDemoIndex + 1) % BUILT_IN_DEMO_TRACKS.size
        }
        updateTrackTitle()
        if (_isPlayingMusic.value) {
            stopMusicInternal()
            startMusicInternal()
        }
    }

    fun previousTrack() {
        if (usingLocalTrack) {
            usingLocalTrack = false
            currentDemoIndex = BUILT_IN_DEMO_TRACKS.lastIndex
        } else {
            currentDemoIndex =
                (currentDemoIndex - 1 + BUILT_IN_DEMO_TRACKS.size) % BUILT_IN_DEMO_TRACKS.size
        }
        updateTrackTitle()
        if (_isPlayingMusic.value) {
            stopMusicInternal()
            startMusicInternal()
        }
    }

    private fun updateTrackTitle() {
        _currentTrackTitle.value = if (usingLocalTrack && localTrackName != null) {
            localTrackName!!
        } else {
            val track = BUILT_IN_DEMO_TRACKS[currentDemoIndex]
            "${track.title} · ${track.bpm} BPM"
        }
    }

    private fun startMusicInternal() {
        if (usingLocalTrack && localTrackUri != null) {
            startLocalMediaPlayer(localTrackUri!!)
        } else {
            updateTrackTitle()
            startDemoSynthTrack(BUILT_IN_DEMO_TRACKS[currentDemoIndex])
        }
    }

    private fun stopMusicInternal() {
        demoSynthJob?.cancel()
        demoSynthJob = null
        synchronized(synthTrackLock) {
            try {
                synthAudioTrack?.pause()
                synthAudioTrack?.flush()
            } catch (_: Exception) {
            }
        }
        synthBass = 0f
        synthMid = 0f
        synthHigh = 0f
        synthBeatPulse = 0f

        try {
            mediaVisualizer?.enabled = false
            mediaVisualizer?.release()
        } catch (_: Exception) {
        }
        mediaVisualizer = null

        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun startLocalMediaPlayer(uri: Uri) {
        stopMusicInternal()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = true
                prepare()
                start()
            }
            mediaPlayer = mp
            attachVisualizer(mp.audioSessionId)
        } catch (_: Exception) {
            // Fallback to built-in synth if file cannot be decoded
            usingLocalTrack = false
            updateTrackTitle()
            startDemoSynthTrack(BUILT_IN_DEMO_TRACKS[currentDemoIndex])
        }
    }

    private fun attachVisualizer(audioSessionId: Int) {
        if (!hasMicPermission()) return
        try {
            val viz = Visualizer(audioSessionId).apply {
                captureSize = Visualizer.getCaptureSizeRange()[0].coerceAtLeast(128)
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 4) return
                            val bins = fft.size / 2
                            val groupSize = max(1, bins / 24)
                            for (b in 0 until 24) {
                                var sum = 0f
                                val start = 1 + b * groupSize
                                val end = min(bins - 1, start + groupSize)
                                for (k in start until end) {
                                    val idx = 2 * k
                                    if (idx + 1 >= fft.size) break
                                    val re = fft[idx].toFloat()
                                    val im = fft[idx + 1].toFloat()
                                    sum += hypot(re, im) / 128f
                                }
                                val avg = (sum / max(1, end - start)).coerceIn(0f, 1f)
                                latestVisualizerBands[b] =
                                    latestVisualizerBands[b] * 0.45f + avg * 0.55f
                            }
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                enabled = true
            }
            mediaVisualizer = viz
        } catch (_: Exception) {
            mediaVisualizer = null
        }
    }

    private fun startDemoSynthTrack(track: DemoTrack) {
        demoSynthJob?.cancel()
        demoSynthJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 22050
            val chunkSamples = 512
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 4)

            val audioTrack = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                null
            }
            synchronized(synthTrackLock) {
                synthAudioTrack = audioTrack
            }

            try {
                audioTrack?.play()

                val buffer = ShortArray(chunkSamples)
                val beatDurationSec = 60.0 / track.bpm.toDouble()
                val bassNotes = when (track.id) {
                    0 -> doubleArrayOf(55.0, 55.0, 65.41, 73.42, 55.0, 55.0, 82.41, 73.42)
                    1 -> doubleArrayOf(61.74, 61.74, 73.42, 82.41, 92.50, 82.41, 73.42, 65.41)
                    else -> doubleArrayOf(49.0, 49.0, 58.27, 65.41, 49.0, 43.65, 55.0, 49.0)
                }
                val leadNotes = when (track.id) {
                    0 -> doubleArrayOf(220.0, 261.63, 329.63, 392.0, 329.63, 293.66, 261.63, 220.0)
                    1 -> doubleArrayOf(246.94, 293.66, 369.99, 440.0, 493.88, 369.99, 329.63, 293.66)
                    else -> doubleArrayOf(196.0, 233.08, 293.66, 349.23, 293.66, 261.63, 233.08, 196.0)
                }

                var sampleIndex = 0L
                var noiseSeed = 1337
                var prevBeatNum = -1L

                while (isActive && _isPlayingMusic.value) {
                    var chunkKick = 0f
                    var chunkMid = 0f
                    var chunkHigh = 0f
                    var beatTriggered = false

                    for (i in 0 until chunkSamples) {
                        val t = sampleIndex.toDouble() / sampleRate.toDouble()
                        val beatPos = t / beatDurationSec
                        val beatNum = beatPos.toLong()
                        val frac = beatPos - beatNum
                        val step16 = ((beatPos * 4.0).toLong() % 16).toInt()
                        val barNote = ((beatNum / 2) % bassNotes.size).toInt()

                        if (beatNum != prevBeatNum) {
                            prevBeatNum = beatNum
                            beatTriggered = true
                        }

                        // 808 Punchy Kick Drum (4-on-the-floor)
                        val kickEnv = exp(-frac * 14.0)
                        val kickFreq = 46.0 + 135.0 * exp(-frac * 28.0)
                        val kick = sin(2.0 * PI * kickFreq * (frac * beatDurationSec)) * kickEnv * 0.72

                        // Offbeat Acid Bassline
                        val subFrac = (beatPos * 2.0) - (beatPos * 2.0).toLong()
                        val bassEnv = if (step16 % 2 == 1) exp(-subFrac * 5.0) else exp(-subFrac * 8.0) * 0.45
                        val bassFreq = bassNotes[barNote]
                        val bassWave = (sin(2.0 * PI * bassFreq * t) + 0.35 * sin(4.0 * PI * bassFreq * t)) * bassEnv * 0.38

                        // Arpeggio Synth Lead
                        val arpFrac = (beatPos * 4.0) - (beatPos * 4.0).toLong()
                        val leadFreq = leadNotes[step16 % leadNotes.size]
                        val leadEnv = exp(-arpFrac * 6.5) * if (step16 % 3 != 0) 0.22 else 0.10
                        val lead = sin(2.0 * PI * leadFreq * t) * leadEnv

                        // Crisp Hi-Hat & Clap noise
                        noiseSeed = noiseSeed * 1664525 + 1013904223
                        val whiteNoise = ((noiseSeed ushr 16) and 0xFFFF) / 32768.0 - 1.0
                        val hatFrac = (beatPos * 2.0 + 0.5) - (beatPos * 2.0 + 0.5).toLong()
                        val hatEnv = exp(-hatFrac * 42.0) * 0.24
                        val clapEnv = if (beatNum % 2 == 1L) exp(-frac * 22.0) * 0.28 else 0.0
                        val hiHat = whiteNoise * (hatEnv + clapEnv)

                        val mix = (kick + bassWave + lead + hiHat).coerceIn(-0.98, 0.98)
                        buffer[i] = (mix * Short.MAX_VALUE).toInt().toShort()

                        chunkKick = max(chunkKick, (kickEnv * 0.95).toFloat())
                        chunkMid = max(chunkMid, (leadEnv * 3.8 + bassEnv * 0.5).toFloat())
                        chunkHigh = max(chunkHigh, ((hatEnv + clapEnv) * 3.2).toFloat())

                        sampleIndex++
                    }

                    synthBass = chunkKick.coerceIn(0f, 1f)
                    synthMid = chunkMid.coerceIn(0f, 1f)
                    synthHigh = chunkHigh.coerceIn(0f, 1f)
                    synthBeatPulse = if (beatTriggered) 1f else (synthBeatPulse * 0.82f)

                    // Populate 24 musical frequency bands from synth voices
                    for (b in 0 until 24) {
                        val target = when {
                            b < 6 -> synthBass * (1.0f - b * 0.08f)
                            b < 15 -> synthMid * (0.65f + 0.35f * sin(sampleIndex * 0.0005 + b).toFloat())
                            else -> synthHigh * (0.75f + 0.25f * cos(sampleIndex * 0.0008 + b).toFloat())
                        }.coerceIn(0f, 1f)
                        synthBands[b] = synthBands[b] * 0.55f + target * 0.45f
                    }

                    if (audioTrack != null) {
                        try {
                            audioTrack.write(buffer, 0, buffer.size)
                        } catch (_: Exception) {
                            delay(20)
                        }
                    } else {
                        delay((chunkSamples * 1000L) / sampleRate)
                    }
                }
            } finally {
                synchronized(synthTrackLock) {
                    if (synthAudioTrack === audioTrack) {
                        synthAudioTrack = null
                    }
                    try {
                        audioTrack?.pause()
                        audioTrack?.flush()
                        audioTrack?.release()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun startMicrophone() {
        if (micJob?.isActive == true) return
        if (!hasMicPermission()) {
            _isMicActive.value = false
            return
        }
        _isMicActive.value = true
        micJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 44100
            val fftSize = 512
            val minBuffer = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(fftSize * 2)

            val record = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuffer * 2
                )
            } catch (_: SecurityException) {
                null
            } catch (_: Exception) {
                null
            }

            if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
                record?.release()
                _isMicActive.value = false
                return@launch
            }

            synchronized(audioRecordLock) {
                audioRecord = record
            }
            val pcm = ShortArray(fftSize)
            val re = FloatArray(fftSize)
            val im = FloatArray(fftSize)
            val smoothedBands = FloatArray(24)
            var rollingPeakAvg = 0.06f

            try {
                ambientBpmDetector.reset()
                record.startRecording()
                while (isActive && _isMicActive.value && engineRunning) {
                    val read = record.read(pcm, 0, fftSize)
                    if (read <= 0) {
                        delay(12)
                        continue
                    }

                    // Compute raw frame RMS for silence gating, then apply precomputed Hann window
                    var sumSq = 0f
                    for (i in 0 until fftSize) {
                        val s = if (i < read) pcm[i] / 32768f else 0f
                        if (i < read) {
                            sumSq += s * s
                        }
                        re[i] = s * hannWindow[i]
                        im[i] = 0f
                    }
                    val frameRms = sqrt(sumSq / read.toFloat()).coerceIn(0f, 1f)

                    fftRadix2(re, im)

                    // Acoustic pre-amp gain & adaptive noise gate driven by Microphone Input Sensitivity (1..100%)
                    val micNorm = (micInputSensitivity.coerceIn(1, 100) - 1) / 99f
                    // Exponential curve: 0.28x (Loud Club, -11 dB) -> ~1.09x (50%) -> 4.20x (Quiet Room, +12.5 dB)
                    val micGainScale = 0.28f * (15.0f).pow(micNorm)
                    // Adaptive noise floor gate: stricter in loud rooms to reject rumble, gentler in quiet rooms
                    val noiseGateRms = (0.018f - micNorm * 0.0155f).coerceIn(0.002f, 0.018f)
                    val gatedFrameRms = if (frameRms <= noiseGateRms) {
                        0f
                    } else {
                        ((frameRms - noiseGateRms) / (1f - noiseGateRms)).coerceIn(0f, 1f)
                    }
                    val gateAttenuation = if (frameRms <= noiseGateRms) {
                        (frameRms / max(0.0001f, noiseGateRms)).pow(2f) * 0.22f
                    } else {
                        1f
                    }
                    val calibratedMicLevel = (gatedFrameRms * 5.2f * micGainScale).coerceIn(0f, 1f)

                    val sensNorm = 0.65f + (sensitivity / 100f) * 0.70f
                    val beatBoost = 0.76f + (beatDetectionSensitivity / 100f) * 0.48f
                    val gain = 2.4f * micGainScale * sensNorm * beatBoost * gateAttenuation

                    // Map 256 FFT bins logarithmically into 24 spectrum bands using precomputed ranges
                    val invFftNorm = 1f / (fftSize * 0.22f)
                    for (b in 0 until 24) {
                        val startBin = fftBinStarts[b]
                        val endBin = fftBinEnds[b]
                        var magSum = 0f
                        for (k in startBin until endBin) {
                            magSum += hypot(re[k], im[k]) * invFftNorm
                        }
                        val bandVal = (magSum / (endBin - startBin) * gain).coerceIn(0f, 1f)
                        smoothedBands[b] = smoothedBands[b] * 0.42f + bandVal * 0.58f
                    }

                    val bass = averageRange(smoothedBands, 0, 5)
                    val mid = averageRange(smoothedBands, 5, 14)
                    val high = averageRange(smoothedBands, 14, 24)
                    val weightedSignal = computeWeightedPeakSignal(bass, mid, high)
                    val energy = (weightedSignal * 0.65f + (bass * 0.5f + mid * 0.35f + high * 0.15f) * 0.35f)
                        .coerceIn(0f, 1f)

                    rollingPeakAvg = rollingPeakAvg * 0.91f + weightedSignal * 0.09f
                    val (thresholdFactor, minFloor, debounceMs) = computeBeatCalibrationParams()
                    val now = System.currentTimeMillis()
                    val isBeat = weightedSignal > max(minFloor, rollingPeakAvg * thresholdFactor) &&
                        (now - lastBeatTimeMs) > debounceMs
                    if (isBeat) {
                        beatCounter++
                        lastBeatTimeMs = now
                    }

                    val calibratedBpmRms = (gatedFrameRms * micGainScale).coerceIn(0f, 1f)
                    val bpmEstimate = ambientBpmDetector.processFrame(smoothedBands, calibratedBpmRms)

                    _analysisFlow.value = AudioAnalysisFrame(
                        bass = bass,
                        mid = mid,
                        high = high,
                        energy = energy,
                        isBeat = isBeat,
                        beatIntensity = if (isBeat) weightedSignal.coerceIn(0.48f, 1f) else (weightedSignal * 0.72f),
                        beatCount = beatCounter,
                        bands = smoothedBands.copyOf(),
                        source = ActiveAudioSource.MICROPHONE,
                        detectedBpm = bpmEstimate.bpm,
                        bpmConfidence = bpmEstimate.confidence,
                        isBpmLocked = bpmEstimate.isLocked,
                        micInputLevel = calibratedMicLevel
                    )
                }
            } catch (_: Exception) {
                // Clean exit on release
            } finally {
                ambientBpmDetector.reset()
                synchronized(audioRecordLock) {
                    if (audioRecord === record) {
                        audioRecord = null
                    }
                    try {
                        record.stop()
                    } catch (_: Exception) {
                    }
                    try {
                        record.release()
                    } catch (_: Exception) {
                    }
                }
                _isMicActive.value = false
            }
        }
    }

    private fun stopMicrophone() {
        _isMicActive.value = false
        micJob?.cancel()
        micJob = null
        // Safely interrupt any blocking AudioRecord.read(); release() is owned exclusively by micJob's finally block
        synchronized(audioRecordLock) {
            try {
                audioRecord?.stop()
            } catch (_: Exception) {
            }
        }
    }

    private fun startMasterAnalysisLoop() {
        analysisLoopJob?.cancel()
        analysisLoopJob = scope.launch(Dispatchers.Default) {
            val autoBands = FloatArray(24)
            var phase = 0.0
            var lastAutoBeatStep = -1L
            var rollingSynthAvg = 0.32f
            var rollingLocalAvg = 0.25f

            while (isActive && engineRunning) {
                if (!_isMicActive.value) {
                    val now = System.currentTimeMillis()
                    val playing = _isPlayingMusic.value
                    val (thresholdFactor, minFloor, debounceMs) = computeBeatCalibrationParams()
                    val beatAggressionScale = (0.72f + (beatDetectionSensitivity / 100f) * 0.62f)

                    if (playing && !usingLocalTrack && audioInputMode != AudioInputMode.AUTO) {
                        // Drive directly from internal Synth Beat Engine calibrated by Beat Sensitivity & Bass/Treble
                        val sensScale = (0.55f + (sensitivity / 100f) * 0.9f) * beatAggressionScale
                        val bass = (synthBass * sensScale).coerceIn(0f, 1f)
                        val mid = (synthMid * sensScale).coerceIn(0f, 1f)
                        val high = (synthHigh * sensScale).coerceIn(0f, 1f)
                        val weightedSignal = computeWeightedPeakSignal(bass, mid, high)
                        rollingSynthAvg = rollingSynthAvg * 0.90f + weightedSignal * 0.10f

                        // Respect both primary kick beats (when bass-leaning) and treble/hi-hat peaks (when treble-leaning)
                        val kickTriggered = bassTrebleBalance <= 60 && synthBeatPulse > (0.94f - (beatDetectionSensitivity / 100f) * 0.22f)
                        val peakTriggered = weightedSignal > max(minFloor + 0.12f, rollingSynthAvg * thresholdFactor)
                        val isBeat = (kickTriggered || peakTriggered) && (now - lastBeatTimeMs) > debounceMs
                        if (isBeat) {
                            beatCounter++
                            lastBeatTimeMs = now
                        }
                        _analysisFlow.value = AudioAnalysisFrame(
                            bass = bass,
                            mid = mid,
                            high = high,
                            energy = (weightedSignal * 0.65f + (bass * 0.5f + mid * 0.3f + high * 0.2f) * 0.35f)
                                .coerceIn(0f, 1f),
                            isBeat = isBeat,
                            beatIntensity = if (isBeat) max(weightedSignal, synthBeatPulse).coerceIn(0.55f, 1f)
                            else max(weightedSignal * 0.72f, synthBeatPulse * 0.65f),
                            beatCount = beatCounter,
                            bands = FloatArray(24) { (synthBands[it] * sensScale).coerceIn(0f, 1f) },
                            source = ActiveAudioSource.DEMO_SYNTH
                        )
                    } else if (playing && usingLocalTrack && audioInputMode != AudioInputMode.AUTO) {
                        // Local MediaPlayer track (Visualizer FFT if available, else rhythmic beat envelope)
                        val sensScale = (0.6f + (sensitivity / 100f) * 1.1f) * beatAggressionScale
                        val hasVizSignal = latestVisualizerBands.any { it > 0.02f }
                        val bands = if (hasVizSignal) {
                            FloatArray(24) { (latestVisualizerBands[it] * sensScale).coerceIn(0f, 1f) }
                        } else {
                            phase += 0.14
                            FloatArray(24) { b ->
                                (0.35f + 0.55f * absSin(phase * (1.0 + b * 0.11) + b * 0.4)).coerceIn(0f, 1f)
                            }
                        }
                        val bass = averageRange(bands, 0, 5)
                        val mid = averageRange(bands, 5, 14)
                        val high = averageRange(bands, 14, 24)
                        val weightedSignal = computeWeightedPeakSignal(bass, mid, high)
                        rollingLocalAvg = rollingLocalAvg * 0.90f + weightedSignal * 0.10f

                        val isBeat = weightedSignal > max(minFloor + 0.10f, rollingLocalAvg * thresholdFactor) &&
                            (now - lastBeatTimeMs) > debounceMs
                        if (isBeat) {
                            beatCounter++
                            lastBeatTimeMs = now
                        }
                        _analysisFlow.value = AudioAnalysisFrame(
                            bass = bass,
                            mid = mid,
                            high = high,
                            energy = (weightedSignal * 0.65f + (bass * 0.5f + mid * 0.35f + high * 0.15f) * 0.35f)
                                .coerceIn(0f, 1f),
                            isBeat = isBeat,
                            beatIntensity = if (isBeat) weightedSignal.coerceIn(0.6f, 1f) else weightedSignal * 0.7f,
                            beatCount = beatCounter,
                            bands = bands,
                            source = ActiveAudioSource.LOCAL_MUSIC
                        )
                    } else {
                        // Always On (Auto Mode) — smooth automatic animation driven by Speed (1..100) + Calibration
                        val bpm = 58.0 + (sensitivity / 100.0) * 132.0 // 58 BPM .. 190 BPM
                        val beatsPerSec = bpm / 60.0
                        val dt = 0.016
                        phase += dt * beatsPerSec
                        val beatIndex = phase.toLong()
                        val beatFrac = (phase - beatIndex).toFloat()
                        val isBeat = beatIndex != lastAutoBeatStep
                        if (isBeat) {
                            lastAutoBeatStep = beatIndex
                            beatCounter++
                            lastBeatTimeMs = now
                        }
                        val pulse = exp((-beatFrac * (6.2f - (beatDetectionSensitivity / 100f) * 2.4f)).toDouble())
                            .toFloat()
                        val trebleFocus = bassTrebleBalance / 100f
                        val bass = ((0.20f + 0.80f * pulse) * (1.12f - trebleFocus * 0.35f)).coerceIn(0f, 1f)
                        val mid = (0.28f + 0.62f * absSin(phase * PI * 1.5)).coerceIn(0f, 1f)
                        val high = ((0.20f + 0.72f * absSin(phase * PI * 3.0 + 0.7)) * (0.78f + trebleFocus * 0.45f))
                            .coerceIn(0f, 1f)

                        for (b in 0 until 24) {
                            val wave = 0.5f + 0.5f * sin(phase * 4.5 + b * 0.42).toFloat()
                            val profile = when {
                                b < 6 -> bass * (0.85f + 0.15f * wave)
                                b < 16 -> mid * (0.6f + 0.4f * wave)
                                else -> high * (0.5f + 0.5f * wave)
                            }
                            autoBands[b] = autoBands[b] * 0.45f + profile.coerceIn(0f, 1f) * 0.55f
                        }

                        val weightedSignal = computeWeightedPeakSignal(bass, mid, high)
                        _analysisFlow.value = AudioAnalysisFrame(
                            bass = bass,
                            mid = mid,
                            high = high,
                            energy = weightedSignal,
                            isBeat = isBeat,
                            beatIntensity = (pulse * beatAggressionScale).coerceIn(0f, 1f),
                            beatCount = beatCounter,
                            bands = autoBands.copyOf(),
                            source = ActiveAudioSource.AUTO
                        )
                    }
                }
                delay(16L)
            }
        }
    }

    private fun averageRange(arr: FloatArray, startInclusive: Int, endExclusive: Int): Float {
        var sum = 0f
        for (i in startInclusive until endExclusive) {
            sum += arr[i]
        }
        return sum / (endExclusive - startInclusive).coerceAtLeast(1)
    }

    private fun absSin(x: Double): Float {
        val v = sin(x).toFloat()
        return if (v < 0f) -v else v
    }

    // In-place radix-2 Cooley-Tukey FFT
    private fun fftRadix2(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = (-2.0 * PI / len).toFloat()
            val wLenRe = cos(ang.toDouble()).toFloat()
            val wLenIm = sin(ang.toDouble()).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                for (k in 0 until len / 2) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + len / 2] * wRe - im[i + k + len / 2] * wIm
                    val vIm = re[i + k + len / 2] * wIm + im[i + k + len / 2] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + len / 2] = uRe - vRe
                    im[i + k + len / 2] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }

    fun release() {
        stopEngine(keepMusicPlaying = false)
    }
}
