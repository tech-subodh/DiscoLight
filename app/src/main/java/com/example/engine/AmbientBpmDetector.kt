package com.example.engine

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class BpmEstimate(
    val bpm: Float = 0f,
    val confidence: Float = 0f,
    val isLocked: Boolean = false
)

/**
 * Real-time ambient music BPM detector operating on microphone FFT frames.
 *
 * Uses weighted multi-band positive spectral flux to build an onset-strength envelope,
 * followed by windowed autocorrelation with perceptual tempo weighting, harmonic
 * reinforcement, and parabolic peak interpolation across 60–190 BPM.
 */
class AmbientBpmDetector(
    private val sampleRate: Int = 44100,
    private val frameSize: Int = 512
) {
    private val framesPerSec: Float = sampleRate.toFloat() / frameSize.toFloat() // ~86.13 Hz
    private val bufferCapacity: Int = (framesPerSec * 6.5f).roundToInt().coerceAtLeast(512)
    private val minFramesForEstimate: Int = (framesPerSec * 2.2f).roundToInt()

    private val onsetRing = FloatArray(bufferCapacity)
    private var ringWriteIdx: Int = 0
    private var filledFrames: Int = 0

    private val prevBands = FloatArray(24)
    private var hasPrevBands: Boolean = false
    private var rollingFluxMean: Float = 0.04f
    private var rollingRms: Float = 0f

    private var framesSinceLastEstimate: Int = 0
    private val estimateIntervalFrames: Int = (framesPerSec * 0.25f).roundToInt().coerceAtLeast(12)
    private var silentFrames: Int = 0
    private val silenceResetFrames: Int = (framesPerSec * 3.5f).roundToInt()

    private val recentBpms = ArrayDeque<Float>(7)
    private var smoothedBpm: Float = 0f
    private var smoothedConfidence: Float = 0f

    private val minBpm: Float = 60f
    private val maxBpm: Float = 190f
    private val minLag: Int = max(16, (framesPerSec * 60f / maxBpm).roundToInt())
    private val maxLag: Int = min(bufferCapacity / 2 - 2, (framesPerSec * 60f / minBpm).roundToInt())

    // Preallocated scratch buffers & perceptual tempo prior table (zero per-frame heap allocations)
    private val envBuffer = FloatArray(bufferCapacity)
    private val scoreBuffer = FloatArray(maxLag + 1)
    private val medianScratch = FloatArray(7)
    private val tempoPriorTable = FloatArray(maxLag + 1) { lag ->
        if (lag < minLag) {
            0f
        } else {
            val candidateBpm = framesPerSec * 60f / lag.toFloat()
            val logRatio = ln((candidateBpm / 120f).toDouble()).toFloat()
            val prior = exp((-0.5f * (logRatio / 0.52f) * (logRatio / 0.52f)).toDouble()).toFloat()
            0.45f + 0.55f * prior
        }
    }

    fun reset() {
        onsetRing.fill(0f)
        prevBands.fill(0f)
        hasPrevBands = false
        ringWriteIdx = 0
        filledFrames = 0
        rollingFluxMean = 0.04f
        rollingRms = 0f
        framesSinceLastEstimate = 0
        silentFrames = 0
        recentBpms.clear()
        smoothedBpm = 0f
        smoothedConfidence = 0f
    }

    /**
     * Feeds one 24-band FFT frame and normalized frame RMS (0..1) into the onset tracker.
     */
    fun processFrame(bands: FloatArray, frameRms: Float): BpmEstimate {
        rollingRms = rollingRms * 0.90f + frameRms * 0.10f

        if (frameRms < 0.008f) {
            silentFrames++
            if (silentFrames >= silenceResetFrames) {
                smoothedConfidence = (smoothedConfidence * 0.85f).coerceAtLeast(0f)
                if (smoothedConfidence < 0.12f) {
                    smoothedBpm = 0f
                    recentBpms.clear()
                }
            }
        } else {
            silentFrames = 0
        }

        // Compute rhythm-weighted positive spectral flux (emphasizing kick, bass, and snare bands)
        var flux = 0f
        if (hasPrevBands && bands.size >= 24) {
            for (b in 0 until 24) {
                val diff = bands[b] - prevBands[b]
                if (diff > 0f) {
                    val weight = when {
                        b < 5 -> 2.1f   // Kick & sub-bass punch
                        b < 12 -> 1.35f // Snare & low-mid percussive attack
                        else -> 0.65f   // Hi-hat & crisp upper transients
                    }
                    flux += diff * weight
                }
                prevBands[b] = bands[b]
            }
        } else if (bands.size >= 24) {
            for (b in 0 until 24) {
                prevBands[b] = bands[b]
            }
            hasPrevBands = true
        }

        rollingFluxMean = rollingFluxMean * 0.96f + flux * 0.04f
        val onsetStrength = if (frameRms < 0.007f) {
            0f
        } else {
            max(0f, flux - rollingFluxMean * 1.05f)
        }

        onsetRing[ringWriteIdx] = onsetStrength
        ringWriteIdx = (ringWriteIdx + 1) % bufferCapacity
        if (filledFrames < bufferCapacity) {
            filledFrames++
        }

        framesSinceLastEstimate++
        if (filledFrames >= minFramesForEstimate && framesSinceLastEstimate >= estimateIntervalFrames) {
            framesSinceLastEstimate = 0
            if (rollingRms >= 0.010f) {
                evaluateTempoAutocorrelation()
            } else {
                smoothedConfidence *= 0.80f
            }
        }

        val locked = smoothedBpm in minBpm..maxBpm && smoothedConfidence >= 0.30f
        return BpmEstimate(
            bpm = if (locked) smoothedBpm else 0f,
            confidence = smoothedConfidence.coerceIn(0f, 1f),
            isLocked = locked
        )
    }

    private fun evaluateTempoAutocorrelation() {
        val n = filledFrames
        if (n <= 0) return
        // Copy ring buffer into preallocated scratch array in chronological order
        val env = envBuffer
        val startIdx = if (filledFrames == bufferCapacity) ringWriteIdx else 0
        var mean = 0f
        var energySq = 0f
        for (i in 0 until n) {
            val idx = startIdx + i
            val v = onsetRing[if (idx >= bufferCapacity) idx - bufferCapacity else idx]
            env[i] = v
            mean += v
        }
        mean /= n.toFloat()
        for (i in 0 until n) {
            val centered = env[i] - mean
            env[i] = centered
            energySq += centered * centered
        }
        if (energySq < 1e-4f) {
            smoothedConfidence *= 0.78f
            return
        }

        val effectiveMaxLag = min(maxLag, n / 2 - 2)
        if (effectiveMaxLag <= minLag + 2) return

        val scores = scoreBuffer
        val invEnergySq = 1f / energySq
        var scoreSum = 0f
        var scoreCount = 0

        for (lag in minLag..effectiveMaxLag) {
            var corr = 0f
            val limit = n - lag
            for (i in 0 until limit) {
                corr += env[i] * env[i + lag]
            }
            val normalized = (corr * invEnergySq).coerceAtLeast(0f)
            val weighted = normalized * tempoPriorTable[lag]
            scores[lag] = weighted
            scoreSum += weighted
            scoreCount++
        }

        // Harmonic reinforcement: combine lag with half-tempo (2*lag) when in range
        var bestLag = minLag
        var bestScore = -1f
        for (lag in minLag..effectiveMaxLag) {
            var combined = scores[lag]
            val doubleLag = lag * 2
            if (doubleLag <= effectiveMaxLag) {
                combined += scores[doubleLag] * 0.42f
            }
            val halfLag = lag / 2
            if (halfLag >= minLag) {
                combined += scores[halfLag] * 0.18f
            }
            if (combined > bestScore) {
                bestScore = combined
                bestLag = lag
            }
        }

        val avgScore = if (scoreCount > 0) scoreSum / scoreCount.toFloat() else 0.001f
        val prominence = (bestScore / max(avgScore * 1.45f, 0.005f)).coerceIn(0f, 4f)
        val rawConfidence = ((prominence - 0.9f) / 1.85f).coerceIn(0f, 1f)

        if (rawConfidence < 0.22f) {
            smoothedConfidence = smoothedConfidence * 0.85f + rawConfidence * 0.15f
            return
        }

        // Parabolic peak interpolation around bestLag for sub-frame BPM accuracy
        var refinedLag = bestLag.toFloat()
        if (bestLag in (minLag + 1) until effectiveMaxLag) {
            val y0 = scores[bestLag - 1]
            val y1 = scores[bestLag]
            val y2 = scores[bestLag + 1]
            val denom = (y0 - 2f * y1 + y2)
            if (kotlin.math.abs(denom) > 1e-6f) {
                val delta = (0.5f * (y0 - y2) / denom).coerceIn(-0.5f, 0.5f)
                refinedLag += delta
            }
        }
        if (refinedLag <= 1f) return

        var detectedBpm = (framesPerSec * 60f / refinedLag).coerceIn(minBpm, maxBpm)

        // Fold occasional octave jumps smoothly toward currently locked tempo
        if (smoothedBpm in minBpm..maxBpm && smoothedConfidence >= 0.40f) {
            if (detectedBpm * 2f in minBpm..maxBpm &&
                kotlin.math.abs(detectedBpm * 2f - smoothedBpm) < kotlin.math.abs(detectedBpm - smoothedBpm) * 0.55f
            ) {
                detectedBpm *= 2f
            } else if (detectedBpm * 0.5f in minBpm..maxBpm &&
                kotlin.math.abs(detectedBpm * 0.5f - smoothedBpm) < kotlin.math.abs(detectedBpm - smoothedBpm) * 0.55f
            ) {
                detectedBpm *= 0.5f
            }
        }

        if (recentBpms.size >= 7) {
            recentBpms.removeFirst()
        }
        recentBpms.addLast(detectedBpm)

        // Zero-allocation insertion sort on up to 7 samples for median BPM
        val count = recentBpms.size
        for (i in 0 until count) {
            val v = recentBpms[i]
            var j = i - 1
            while (j >= 0 && medianScratch[j] > v) {
                medianScratch[j + 1] = medianScratch[j]
                j--
            }
            medianScratch[j + 1] = v
        }
        val medianBpm = medianScratch[count / 2]

        smoothedBpm = if (smoothedBpm < minBpm) {
            medianBpm
        } else {
            smoothedBpm * 0.72f + medianBpm * 0.28f
        }
        smoothedConfidence = smoothedConfidence * 0.65f + rawConfidence * 0.35f
    }
}
