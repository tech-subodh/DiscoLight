package com.example.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.NoiseSuppressor
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class MegaphonePhase {
    OFF,
    LISTENING,
    CAPTURING,
    PLAYING_BACK
}

data class MegaphoneState(
    val isEnabled: Boolean = false,
    val phase: MegaphonePhase = MegaphonePhase.OFF,
    val audioLevel: Float = 0f,
    val noiseSuppressionEnabled: Boolean = true,
    val aggressiveness: Int = 55 // 0..100%
)

class SirenAndMegaphoneEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _megaphoneState = MutableStateFlow(MegaphoneState())
    val megaphoneState: StateFlow<MegaphoneState> = _megaphoneState.asStateFlow()

    private val _isPoliceAudioPlaying = MutableStateFlow(false)
    val isPoliceAudioPlaying: StateFlow<Boolean> = _isPoliceAudioPlaying.asStateFlow()

    private var policeSirenJob: Job? = null
    private val policeTrackLock = Any()
    private var policeAudioTrack: AudioTrack? = null

    private var megaphoneJob: Job? = null

    fun setNoiseSuppression(enabled: Boolean) {
        _megaphoneState.update { it.copy(noiseSuppressionEnabled = enabled) }
    }

    fun setAggressiveness(value: Int) {
        _megaphoneState.update { it.copy(aggressiveness = value.coerceIn(0, 100)) }
    }

    fun togglePoliceSirenAudio() {
        if (_isPoliceAudioPlaying.value) {
            stopPoliceSirenAudio()
        } else {
            startPoliceSirenAudio()
        }
    }

    fun startPoliceSirenAudio() {
        if (_isPoliceAudioPlaying.value) return
        _isPoliceAudioPlaying.value = true
        policeSirenJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 22050
            val chunkSize = 512
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSize * 4)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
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
            synchronized(policeTrackLock) {
                policeAudioTrack = track
            }
            try {
                track?.play()

                val buffer = ShortArray(chunkSize)
                var phase = 0.0
                var sweepTime = 0.0
                val dt = 1.0 / sampleRate

                while (isActive && _isPoliceAudioPlaying.value) {
                    for (i in 0 until chunkSize) {
                        // Authentic wail + yelp emergency siren sweep (620 Hz -> 1480 Hz)
                        val sweep = 0.5 - 0.5 * kotlin.math.cos(2.0 * PI * 0.72 * sweepTime)
                        val freq = 620.0 + 860.0 * sweep
                        phase += 2.0 * PI * freq * dt
                        val fundamental = sin(phase)
                        val harmonic = 0.25 * sin(phase * 3.0)
                        val sample = ((fundamental + harmonic) * 0.42).coerceIn(-0.95, 0.95)
                        buffer[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                        sweepTime += dt
                    }
                    if (track != null) {
                        try {
                            track.write(buffer, 0, buffer.size)
                        } catch (_: Exception) {
                            delay(20)
                        }
                    } else {
                        delay(24)
                    }
                }
            } finally {
                synchronized(policeTrackLock) {
                    if (policeAudioTrack === track) {
                        policeAudioTrack = null
                    }
                    try {
                        track?.pause()
                        track?.flush()
                        track?.release()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    fun stopPoliceSirenAudio() {
        _isPoliceAudioPlaying.value = false
        policeSirenJob?.cancel()
        policeSirenJob = null
        synchronized(policeTrackLock) {
            try {
                policeAudioTrack?.pause()
                policeAudioTrack?.flush()
            } catch (_: Exception) {
            }
        }
    }

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startMegaphone(): Boolean {
        if (!hasMicPermission()) return false
        if (_megaphoneState.value.isEnabled && megaphoneJob?.isActive == true) return true
        megaphoneJob?.cancel()
        _megaphoneState.update {
            it.copy(
                isEnabled = true,
                phase = MegaphonePhase.LISTENING,
                audioLevel = 0f
            )
        }
        megaphoneJob = scope.launch(Dispatchers.IO) {
            runMegaphoneLoop()
        }
        return true
    }

    fun stopMegaphone() {
        _megaphoneState.update {
            it.copy(
                isEnabled = false,
                phase = MegaphonePhase.OFF,
                audioLevel = 0f
            )
        }
        megaphoneJob?.cancel()
        megaphoneJob = null
    }

    private suspend fun runMegaphoneLoop() {
        val sampleRate = 16000
        val chunkSize = 512
        val maxPhraseSamples = sampleRate * 7 // up to 7 seconds per phrase

        while (currentCoroutineContext().isActive && _megaphoneState.value.isEnabled) {
            val minRecBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSize * 4)

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minRecBuf * 2
                )
            } catch (_: Exception) {
                null
            }

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder?.release()
                _megaphoneState.value = _megaphoneState.value.copy(
                    isEnabled = false,
                    phase = MegaphonePhase.OFF,
                    audioLevel = 0f
                )
                return
            }

            var noiseSuppressor: NoiseSuppressor? = null
            if (_megaphoneState.value.noiseSuppressionEnabled && NoiseSuppressor.isAvailable()) {
                try {
                    noiseSuppressor = NoiseSuppressor.create(recorder.audioSessionId)?.apply {
                        enabled = true
                    }
                } catch (_: Exception) {
                    noiseSuppressor = null
                }
            }

            val phraseBuffer = ShortArray(maxPhraseSamples)
            var phraseLength = 0
            val chunk = ShortArray(chunkSize)
            var isCapturingVoice = false
            var silenceFrames = 0
            val silenceFramesToTriggerPlayback = 14 // ~450ms pause to avoid feedback echo

            try {
                recorder.startRecording()
                _megaphoneState.update { it.copy(phase = MegaphonePhase.LISTENING) }

                while (currentCoroutineContext().isActive && _megaphoneState.value.isEnabled) {
                    val read = recorder.read(chunk, 0, chunkSize)
                    if (read <= 0) {
                        delay(15)
                        continue
                    }

                    // Update noise suppressor state live if toggled
                    try {
                        noiseSuppressor?.enabled = _megaphoneState.value.noiseSuppressionEnabled
                    } catch (_: Exception) {
                    }

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val n = chunk[i] / 32768.0
                        sumSq += n * n
                    }
                    val rms = sqrt(sumSq / read).toFloat()
                    val level = (rms * 4.8f).coerceIn(0f, 1f)
                    _megaphoneState.value = _megaphoneState.value.copy(audioLevel = level)

                    // Aggressiveness (0..100%) controls noise gate threshold
                    val agg = _megaphoneState.value.aggressiveness / 100f
                    val voiceThreshold = 0.03f + agg * 0.14f
                    val speechDetected = rms >= voiceThreshold

                    if (speechDetected) {
                        if (!isCapturingVoice) {
                            isCapturingVoice = true
                            phraseLength = 0
                            _megaphoneState.value = _megaphoneState.value.copy(
                                phase = MegaphonePhase.CAPTURING
                            )
                        }
                        silenceFrames = 0
                        val copyLen = min(read, maxPhraseSamples - phraseLength)
                        if (copyLen > 0) {
                            System.arraycopy(chunk, 0, phraseBuffer, phraseLength, copyLen)
                            phraseLength += copyLen
                        }
                        if (phraseLength >= maxPhraseSamples) {
                            break
                        }
                    } else if (isCapturingVoice) {
                        silenceFrames++
                        val copyLen = min(read, maxPhraseSamples - phraseLength)
                        if (copyLen > 0) {
                            System.arraycopy(chunk, 0, phraseBuffer, phraseLength, copyLen)
                            phraseLength += copyLen
                        }
                        if (silenceFrames >= silenceFramesToTriggerPlayback) {
                            break
                        }
                    }
                }
            } catch (_: Exception) {
                break
            } finally {
                try {
                    noiseSuppressor?.release()
                } catch (_: Exception) {
                }
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                recorder.release()
            }

            // Play back captured voice phrase while mic is completely closed (prevents speaker echo!)
            if (phraseLength > sampleRate / 6 && currentCoroutineContext().isActive && _megaphoneState.value.isEnabled) {
                playMegaphonePhrase(phraseBuffer, phraseLength, sampleRate)
            }
            delay(80L)
        }
    }

    private suspend fun playMegaphonePhrase(samples: ShortArray, length: Int, sampleRate: Int) {
        _megaphoneState.value = _megaphoneState.value.copy(phase = MegaphonePhase.PLAYING_BACK)

        // Apply crisp megaphone gain & soft saturation limiter + mild high-pass clarity
        val processed = ShortArray(length)
        var prevIn = 0f
        var prevOut = 0f
        val gain = 2.4f
        for (i in 0 until length) {
            val cur = samples[i] / 32768f
            // Simple 1st-order high-pass filter for vocal punch
            val hp = 0.88f * (prevOut + cur - prevIn)
            prevIn = cur
            prevOut = hp
            val boosted = (hp * gain).coerceIn(-0.96f, 0.96f)
            processed[i] = (boosted * Short.MAX_VALUE).toInt().toShort()
        }

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val player = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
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
        } ?: return

        try {
            player.play()
            var offset = 0
            val step = 1024
            while (offset < length && currentCoroutineContext().isActive && _megaphoneState.value.isEnabled) {
                val toWrite = min(step, length - offset)
                player.write(processed, offset, toWrite)
                // Animate playback meter
                var peak = 0f
                for (k in offset until offset + toWrite step 8) {
                    val v = abs(processed[k] / 32768f)
                    if (v > peak) peak = v
                }
                _megaphoneState.update { it.copy(audioLevel = peak.coerceIn(0f, 1f)) }
                offset += toWrite
            }
            delay(120L)
        } catch (_: Exception) {
        } finally {
            try {
                player.stop()
                player.release()
            } catch (_: Exception) {
            }
            _megaphoneState.update { it.copy(audioLevel = 0f) }
        }
    }

    fun stopAll() {
        stopPoliceSirenAudio()
        stopMegaphone()
    }
}
