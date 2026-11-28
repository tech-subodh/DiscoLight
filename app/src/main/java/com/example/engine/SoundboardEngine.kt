package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.SoundboardEffect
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
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.tanh

data class SoundboardState(
    val isReady: Boolean = false,
    val activeEffects: Set<SoundboardEffect> = emptySet(),
    val loopingEffects: Set<SoundboardEffect> = emptySet(),
    val effectProgress: Map<SoundboardEffect, Float> = emptyMap(),
    val masterLevel: Float = 0f,
    val masterVolume: Float = 0.92f,
    val loopModeEnabled: Boolean = false,
    val flashSyncEnabled: Boolean = true,
    val lastTriggeredEffect: SoundboardEffect? = null,
    val triggerNonce: Long = 0L
)

private class ActiveSoundVoice(
    val effect: SoundboardEffect,
    val samples: ShortArray,
    var position: Int = 0,
    val loop: Boolean = false,
    val createdNanos: Long = System.nanoTime()
)

/**
 * High-intensity polyphonic soundboard engine built on pre-rendered 16-bit PCM buffers
 * and an on-demand low-latency [AudioTrack] mixer.
 */
class SoundboardEngine(
    private val scope: CoroutineScope
) {
    private val sampleCache = ConcurrentHashMap<SoundboardEffect, ShortArray>()
    private val voiceLock = Any()
    private val activeVoices = ArrayList<ActiveSoundVoice>(MAX_VOICES)

    private val trackLock = Any()
    private var audioTrack: AudioTrack? = null
    private var mixerJob: Job? = null
    private var preloadJob: Job? = null

    private val _state = MutableStateFlow(SoundboardState())
    val state: StateFlow<SoundboardState> = _state.asStateFlow()

    @Volatile
    private var masterVolume: Float = 0.92f

    fun preloadAllEffects() {
        if (sampleCache.size == SoundboardEffect.entries.size) {
            _state.update { it.copy(isReady = true) }
            return
        }
        if (preloadJob?.isActive == true) return
        preloadJob = scope.launch(Dispatchers.Default) {
            for (effect in SoundboardEffect.entries) {
                if (!isActive) break
                sampleCache.computeIfAbsent(effect) { SoundboardSynthesizer.renderEffect(it) }
            }
            _state.update { it.copy(isReady = true) }
        }
    }

    fun setMasterVolume(volume: Float) {
        val clamped = volume.coerceIn(0.05f, 1.0f)
        masterVolume = clamped
        _state.update { it.copy(masterVolume = clamped) }
    }

    fun setLoopModeEnabled(enabled: Boolean) {
        _state.update { it.copy(loopModeEnabled = enabled) }
        if (!enabled) {
            synchronized(voiceLock) {
                activeVoices.removeAll { it.loop }
            }
            publishVoiceSnapshot(level = _state.value.masterLevel)
        }
    }

    fun setFlashSyncEnabled(enabled: Boolean) {
        _state.update { it.copy(flashSyncEnabled = enabled) }
    }

    /**
     * Triggers a high-intensity sound effect through the device speakers.
     *
     * - When [forceLoopToggle] is true (e.g., long-press) or global loop mode is active,
     *   toggles a continuous looping voice for [effect].
     * - Otherwise fires an immediate one-shot voice that supports polyphonic layering
     *   and rapid DJ stutter re-triggering.
     *
     * @return true if sound playback started, false if an existing loop was toggled off.
     */
    fun triggerEffect(effect: SoundboardEffect, forceLoopToggle: Boolean = false): Boolean {
        val shouldLoop = forceLoopToggle || _state.value.loopModeEnabled

        if (shouldLoop) {
            val removedExistingLoop = synchronized(voiceLock) {
                val hadLoop = activeVoices.any { it.effect == effect && it.loop }
                if (hadLoop) {
                    activeVoices.removeAll { it.effect == effect }
                }
                hadLoop
            }
            if (removedExistingLoop) {
                publishVoiceSnapshot(level = _state.value.masterLevel)
                return false
            }
        }

        val samples = sampleCache.computeIfAbsent(effect) { SoundboardSynthesizer.renderEffect(it) }
        synchronized(voiceLock) {
            if (shouldLoop) {
                activeVoices.removeAll { it.effect == effect }
            }
            if (activeVoices.size >= MAX_VOICES) {
                // Evict oldest non-looping voice first, or oldest overall
                val evictIdx = activeVoices.indexOfFirst { !it.loop }.takeIf { it >= 0 } ?: 0
                activeVoices.removeAt(evictIdx)
            }
            activeVoices.add(ActiveSoundVoice(effect = effect, samples = samples, loop = shouldLoop))
        }

        _state.update { s ->
            s.copy(
                isReady = true,
                lastTriggeredEffect = effect,
                triggerNonce = s.triggerNonce + 1L
            )
        }
        publishVoiceSnapshot(level = 0.85f)
        ensureMixerRunning()
        return true
    }

    fun stopEffect(effect: SoundboardEffect) {
        synchronized(voiceLock) {
            activeVoices.removeAll { it.effect == effect }
        }
        publishVoiceSnapshot(level = if (hasActiveVoices()) _state.value.masterLevel else 0f)
    }

    fun stopAll() {
        synchronized(voiceLock) {
            activeVoices.clear()
        }
        mixerJob?.cancel()
        mixerJob = null
        synchronized(trackLock) {
            try {
                audioTrack?.pause()
                audioTrack?.flush()
            } catch (_: Exception) {
            }
        }
        _state.update {
            it.copy(
                activeEffects = emptySet(),
                loopingEffects = emptySet(),
                effectProgress = emptyMap(),
                masterLevel = 0f
            )
        }
    }

    fun release() {
        preloadJob?.cancel()
        preloadJob = null
        stopAll()
        sampleCache.clear()
    }

    private fun hasActiveVoices(): Boolean = synchronized(voiceLock) { activeVoices.isNotEmpty() }

    private fun ensureMixerRunning() {
        if (mixerJob?.isActive == true) return
        mixerJob = scope.launch(Dispatchers.IO) {
            val sampleRate = SoundboardSynthesizer.SAMPLE_RATE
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

            synchronized(trackLock) {
                audioTrack = track
            }

            val mixFloat = FloatArray(chunkSize)
            val pcmOut = ShortArray(chunkSize)
            var silentChunks = 0
            var smoothedLevel = 0f

            try {
                track?.play()

                while (isActive) {
                    mixFloat.fill(0f)
                    var anyVoiceActive = false

                    synchronized(voiceLock) {
                        var idx = activeVoices.size - 1
                        while (idx >= 0) {
                            val voice = activeVoices[idx]
                            val src = voice.samples
                            val srcLen = src.size
                            if (srcLen == 0) {
                                activeVoices.removeAt(idx)
                                idx--
                                continue
                            }

                            var written = 0
                            while (written < chunkSize) {
                                val remainingInSample = srcLen - voice.position
                                if (remainingInSample <= 0) {
                                    if (voice.loop) {
                                        voice.position = 0
                                    } else {
                                        break
                                    }
                                }
                                val toMix = min(chunkSize - written, srcLen - voice.position)
                                val basePos = voice.position
                                for (k in 0 until toMix) {
                                    mixFloat[written + k] += src[basePos + k] / 32768f
                                }
                                voice.position += toMix
                                written += toMix
                            }

                            if (!voice.loop && voice.position >= srcLen) {
                                activeVoices.removeAt(idx)
                            } else {
                                anyVoiceActive = true
                            }
                            idx--
                        }
                    }

                    val vol = masterVolume
                    var peak = 0f
                    for (i in 0 until chunkSize) {
                        // Soft studio limiter prevents harsh distortion even with 4+ stacked SFX
                        val driven = mixFloat[i] * vol * 1.12f
                        val limited = if (abs(driven) > 0.72f) {
                            tanh(driven.toDouble()).toFloat()
                        } else {
                            driven
                        }.coerceIn(-0.98f, 0.98f)
                        val a = abs(limited)
                        if (a > peak) peak = a
                        pcmOut[i] = (limited * Short.MAX_VALUE).toInt().toShort()
                    }

                    smoothedLevel = if (peak > smoothedLevel) {
                        smoothedLevel * 0.35f + peak * 0.65f
                    } else {
                        smoothedLevel * 0.80f + peak * 0.20f
                    }

                    if (anyVoiceActive || peak > 0.002f) {
                        silentChunks = 0
                        publishVoiceSnapshot(level = smoothedLevel.coerceIn(0f, 1f))
                        if (track != null) {
                            try {
                                track.write(pcmOut, 0, chunkSize)
                            } catch (_: Exception) {
                                delay(20)
                            }
                        } else {
                            delay(23)
                        }
                    } else {
                        silentChunks++
                        if (silentChunks == 1) {
                            publishVoiceSnapshot(level = 0f)
                        }
                        if (track != null) {
                            try {
                                track.write(pcmOut, 0, chunkSize)
                            } catch (_: Exception) {
                                delay(20)
                            }
                        } else {
                            delay(23)
                        }
                        if (silentChunks >= IDLE_CHUNKS_BEFORE_SHUTDOWN) {
                            break
                        }
                    }
                }
            } finally {
                synchronized(trackLock) {
                    if (audioTrack === track) {
                        audioTrack = null
                    }
                    try {
                        track?.pause()
                        track?.flush()
                        track?.release()
                    } catch (_: Exception) {
                    }
                }
                if (!hasActiveVoices()) {
                    _state.update {
                        it.copy(
                            activeEffects = emptySet(),
                            loopingEffects = emptySet(),
                            effectProgress = emptyMap(),
                            masterLevel = 0f
                        )
                    }
                }
            }
        }
    }

    private fun publishVoiceSnapshot(level: Float) {
        val activeSet = LinkedHashSet<SoundboardEffect>()
        val loopingSet = LinkedHashSet<SoundboardEffect>()
        val progressMap = HashMap<SoundboardEffect, Float>()

        synchronized(voiceLock) {
            for (v in activeVoices) {
                activeSet.add(v.effect)
                if (v.loop) loopingSet.add(v.effect)
                val p = if (v.samples.isNotEmpty()) {
                    (v.position.toFloat() / v.samples.size.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val existing = progressMap[v.effect]
                if (existing == null || p < existing) {
                    progressMap[v.effect] = p
                }
            }
        }

        _state.update { s ->
            s.copy(
                activeEffects = activeSet,
                loopingEffects = loopingSet,
                effectProgress = progressMap,
                masterLevel = level
            )
        }
    }

    companion object {
        private const val MAX_VOICES = 8
        private const val IDLE_CHUNKS_BEFORE_SHUTDOWN = 18 // ~415ms tail before releasing AudioTrack
    }
}
