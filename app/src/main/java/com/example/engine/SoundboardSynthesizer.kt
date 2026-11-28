package com.example.engine

import com.example.data.SoundboardEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Pure-Kotlin high-intensity PCM sound effect pre-renderer.
 *
 * Pre-generates rich, loud, club-ready 16-bit mono PCM waveforms for every [SoundboardEffect]
 * so pads trigger with near-zero latency and can overlap polyphonically through the speakers.
 */
object SoundboardSynthesizer {
    const val SAMPLE_RATE: Int = 22050

    fun renderEffect(effect: SoundboardEffect): ShortArray {
        val sampleCount = ((effect.durationMs / 1000.0) * SAMPLE_RATE).toInt().coerceAtLeast(1024)
        val raw = when (effect) {
            SoundboardEffect.AIR_HORN -> synthesizeAirHorn(sampleCount)
            SoundboardEffect.POLICE_SIREN -> synthesizePoliceSiren(sampleCount)
            SoundboardEffect.CLAPPING -> synthesizeClapping(sampleCount)
            SoundboardEffect.CROWD_CHEER -> synthesizeCrowdCheer(sampleCount)
            SoundboardEffect.BASS_DROP -> synthesizeBassDrop(sampleCount)
            SoundboardEffect.LASER_ZAP -> synthesizeLaserZap(sampleCount)
            SoundboardEffect.DJ_SCRATCH -> synthesizeDjScratch(sampleCount)
            SoundboardEffect.ALARM_KLAXON -> synthesizeAlarmKlaxon(sampleCount)
            SoundboardEffect.PARTY_WHISTLE -> synthesizePartyWhistle(sampleCount)
            SoundboardEffect.DRUM_ROLL -> synthesizeDrumRoll(sampleCount)
        }
        return normalizeAndLimit(raw, targetPeak = 0.94f)
    }

    private fun synthesizeAirHorn(n: Int): FloatArray {
        val out = FloatArray(n)
        // Classic dancehall / stadium triple-reed air horn chord (G4, B4, D5 + detuned shimmer)
        val freqs = doubleArrayOf(392.0, 493.88, 587.33, 783.99, 396.5, 591.2)
        val amps = doubleArrayOf(0.36, 0.30, 0.34, 0.22, 0.20, 0.18)
        val phases = DoubleArray(freqs.size)
        val dt = 1.0 / SAMPLE_RATE
        val rng = Random(101)
        val dur = n * dt

        for (i in 0 until n) {
            val t = i * dt
            // Sharp punchy horn onset + subtle upward pitch scoop + stadium decay tail
            val pitchScoop = 1.0 - 0.055 * exp(-t * 28.0) + 0.008 * sin(2.0 * PI * 7.5 * t)
            val attack = (t / 0.018).coerceIn(0.0, 1.0)
            val sustain = if (t < dur * 0.72) 1.0 else exp(-(t - dur * 0.72) * 7.5)
            val env = attack * sustain

            var s = 0.0
            for (k in freqs.indices) {
                phases[k] += 2.0 * PI * freqs[k] * pitchScoop * dt
                val p = phases[k]
                // Brassy additive sawtooth harmonics (1st..5th) for unmistakable air-horn bite
                val reed = sin(p) + 0.58 * sin(2.0 * p) + 0.38 * sin(3.0 * p) +
                    0.24 * sin(4.0 * p) + 0.14 * sin(5.0 * p)
                s += reed * amps[k]
            }
            // Compressed air blast noise on initial attack
            val airBurst = (rng.nextDouble() * 2.0 - 1.0) * 0.28 * exp(-t * 24.0)
            // Soft brass overdrive saturation
            out[i] = (tanh((s + airBurst) * 1.65) * env).toFloat()
        }
        applySimpleReverb(out, delayMs = 68, decay = 0.32f)
        applySimpleReverb(out, delayMs = 123, decay = 0.22f)
        return out
    }

    private fun synthesizePoliceSiren(n: Int): FloatArray {
        val out = FloatArray(n)
        val dt = 1.0 / SAMPLE_RATE
        val dur = n * dt
        var phase = 0.0

        for (i in 0 until n) {
            val t = i * dt
            // First half: fast piercing yelp; second half: wide high-intensity wail
            val sweep = if (t < dur * 0.45) {
                0.5 - 0.5 * cos(2.0 * PI * 2.4 * t)
            } else {
                0.5 - 0.5 * cos(2.0 * PI * 0.92 * (t - dur * 0.45))
            }
            val freq = 640.0 + 910.0 * sweep
            phase += 2.0 * PI * freq * dt

            val fadeIn = (t / 0.03).coerceIn(0.0, 1.0)
            val fadeOut = ((dur - t) / 0.12).coerceIn(0.0, 1.0)
            val horn = sin(phase) + 0.36 * sin(3.0 * phase) + 0.16 * sin(5.0 * phase)
            out[i] = (tanh(horn * 1.4) * fadeIn * fadeOut).toFloat()
        }
        applySimpleReverb(out, delayMs = 52, decay = 0.20f)
        return out
    }

    private fun synthesizeClapping(n: Int): FloatArray {
        val out = FloatArray(n)
        val dt = 1.0 / SAMPLE_RATE
        val dur = n * dt
        val rng = Random(303)

        // Generate 58 overlapping individual hand claps across a live audience
        val clapCount = 58
        for (c in 0 until clapCount) {
            val startSec = (c.toDouble() / clapCount) * (dur - 0.22) + rng.nextDouble() * 0.08
            val startIdx = (startSec * SAMPLE_RATE).toInt().coerceIn(0, n - 1)
            val clapLen = (SAMPLE_RATE * (0.042 + rng.nextDouble() * 0.032)).toInt()
            val centerFreq = 950.0 + rng.nextDouble() * 1400.0
            val amp = (0.35 + rng.nextDouble() * 0.55) *
                (0.55 + 0.45 * sin(PI * (startSec / dur).coerceIn(0.0, 1.0)))

            // 2-pole resonant bandpass filter coefficients for organic cupped-palm snap
            val w0 = 2.0 * PI * centerFreq / SAMPLE_RATE
            val q = 1.35 + rng.nextDouble() * 1.1
            val alpha = sin(w0) / (2.0 * q)
            val b0 = alpha
            val b2 = -alpha
            val a0 = 1.0 + alpha
            val a1 = -2.0 * cos(w0)
            val a2 = 1.0 - alpha

            var x1 = 0.0
            var x2 = 0.0
            var y1 = 0.0
            var y2 = 0.0

            for (j in 0 until clapLen) {
                val idx = startIdx + j
                if (idx >= n) break
                val tj = j * dt
                // Multi-slap palm transient (double micro-peak) + sharp decay
                val env = (exp(-tj * 78.0) + 0.55 * exp(-abs(tj - 0.008) * 140.0))
                val x0 = (rng.nextDouble() * 2.0 - 1.0) * env
                val y0 = (b0 * x0 + b2 * x2 - a1 * y1 - a2 * y2) / a0
                x2 = x1
                x1 = x0
                y2 = y1
                y1 = y0
                out[idx] += (y0 * amp * 2.4).toFloat()
            }
        }

        // Smooth room tail envelope
        for (i in 0 until n) {
            val t = i * dt
            val fadeIn = (t / 0.08).coerceIn(0.0, 1.0)
            val fadeOut = ((dur - t) / 0.35).coerceIn(0.0, 1.0)
            out[i] *= (fadeIn * fadeOut).toFloat()
        }
        applySimpleReverb(out, delayMs = 43, decay = 0.28f)
        applySimpleReverb(out, delayMs = 89, decay = 0.18f)
        return out
    }

    private fun synthesizeCrowdCheer(n: Int): FloatArray {
        val out = FloatArray(n)
        val dt = 1.0 / SAMPLE_RATE
        val dur = n * dt
        val rng = Random(404)

        // Formant-filtered pink-ish crowd roar (3 resonant vocal formants + excited whistles)
        var b0 = 0.0
        var b1 = 0.0
        var b2 = 0.0
        val whistleStart1 = 0.25
        val whistleStart2 = 0.85
        var wPhase1 = 0.0
        var wPhase2 = 0.0

        // Simple low-mid resonant formant states
        var f1y1 = 0.0
        var f1y2 = 0.0
        var f2y1 = 0.0
        var f2y2 = 0.0

        for (i in 0 until n) {
            val t = i * dt
            val white = rng.nextDouble() * 2.0 - 1.0
            // Pink noise approximation for lush arena roar
            b0 = 0.997 * b0 + white * 0.029
            b1 = 0.985 * b1 + white * 0.032
            b2 = 0.950 * b2 + white * 0.048
            val pink = (b0 + b1 + b2 + white * 0.18)

            // Vocal crowd formants around ~680 Hz and ~1650 Hz
            val f1 = 0.18 * pink + 1.55 * f1y1 - 0.72 * f1y2
            f1y2 = f1y1
            f1y1 = f1

            val f2 = 0.14 * white + 1.12 * f2y1 - 0.64 * f2y2
            f2y2 = f2y1
            f2y1 = f2

            // Swell envelope with excited shimmer
            val swell = sin(PI * (t / dur).coerceIn(0.0, 1.0))
            val shimmer = 0.86 + 0.14 * sin(2.0 * PI * 6.5 * t)
            var sample = (f1 * 0.75 + f2 * 0.55 + pink * 0.65) * swell * shimmer

            // Two excited arena cheer whistles rising in pitch
            if (t in whistleStart1..(whistleStart1 + 0.55)) {
                val wt = t - whistleStart1
                val wFreq = 1650.0 + 720.0 * sin(PI * (wt / 0.55))
                wPhase1 += 2.0 * PI * wFreq * dt
                val wEnv = sin(PI * (wt / 0.55)) * 0.22
                sample += sin(wPhase1) * wEnv
            }
            if (t in whistleStart2..(whistleStart2 + 0.65)) {
                val wt = t - whistleStart2
                val wFreq = 1920.0 + 640.0 * (wt / 0.65)
                wPhase2 += 2.0 * PI * wFreq * dt
                val wEnv = sin(PI * (wt / 0.65)) * 0.19
                sample += sin(wPhase2) * wEnv
            }

            out[i] = sample.toFloat()
        }

        // Layer light applause underneath the cheer
        val claps = synthesizeClapping(n)
        for (i in 0 until n) {
            out[i] = out[i] * 0.75f + claps[i] * 0.35f
        }
        return out
    }

    private fun synthesizeBassDrop(n: Int): FloatArray {
        val out = FloatArray(n)
        val dt = 1.0 / SAMPLE_RATE
        val dur = n * dt
        var phase = 0.0
        var subPhase = 0.0
        val rng = Random(505)

        for (i in 0 until n) {
            val t = i * dt
            // Punchy exponential pitch dive: 210 Hz -> 38 Hz over 1.3s
            val freq = 38.0 + 172.0 * exp(-t * 3.8)
            phase += 2.0 * PI * freq * dt
            subPhase += 2.0 * PI * (freq * 0.5) * dt

            val attack = (t / 0.006).coerceIn(0.0, 1.0)
            val bodyEnv = exp(-t * 1.45) * ((dur - t) / 0.15).coerceIn(0.0, 1.0)
            // Initial cinematic impact transient
            val punchNoise = (rng.nextDouble() * 2.0 - 1.0) * 0.65 * exp(-t * 35.0)
            val sub = sin(phase) * 0.92 + sin(subPhase) * 0.35 + 0.24 * sin(2.0 * phase)
            out[i] = (tanh((sub * 1.65 + punchNoise) * attack) * bodyEnv).toFloat()
        }
        return out
    }

    private fun synthesizeLaserZap(n: Int): FloatArray {
        val out = FloatArray(n)
        val dt = 1.0 / SAMPLE_RATE
        val dur = n * dt
        var phase = 0.0
        var modPhase = 0.0

        // Double rapid sci-fi laser zap ("PEW-PEW!")
        val half = dur * 0.48
        for (i in 0 until n) {
            val t = i * dt
            val localT = if (t < half) t else (t - half)
            val segDur = if (t < half) half else (dur - half)
            val norm = (localT / segDur).coerceIn(0.0, 1.0)

            // Steep exponential downward sweep 3400 Hz -> 140 Hz
            val freq = 140.0 * exp(ln(3400.0 / 140.0) * (1.0 - norm))
            modPhase += 2.0 * PI * (freq * 0.5) * dt
            phase += 2.0 * PI * (freq + 140.0 * sin(modPhase)) * dt

            val env = (localT / 0.005).coerceIn(0.0, 1.0) * exp(-localT * 6.5)
            val wave = sin(phase) + 0.35 * sin(2.0 * phase)
            out[i] = (tanh(wave * 1.5) * env).toFloat()
        }
        applySimpleReverb(out, delayMs = 36, decay = 0.25f)
        return out
    }

    private fun synthesizeDjScratch(n: Int): FloatArray {
        val out = FloatArray(n)
        val dt = 1.0 / SAMPLE_RATE
        val dur = n * dt
        val rng = Random(707)
        var phase = 0.0

        for (i in 0 until n) {
            val t = i * dt
            val norm = t / dur
            // 4 rhythmic forward/backward vinyl velocity arcs ("wikka-wikka-wah")
            val scrubVel = sin(2.0 * PI * 3.5 * norm) * (1.0 + 0.35 * cos(2.0 * PI * 7.0 * norm))
            val speed = abs(scrubVel)
            val baseFreq = 260.0 + 1350.0 * speed * speed
            phase += 2.0 * PI * baseFreq * dt

            // Formant-like vocal vinyl harmonic texture + stylus crackle
            val vinylHarm = sin(phase) + 0.65 * sin(2.0 * phase) + 0.42 * sin(3.0 * phase) +
                0.28 * sin(5.0 * phase)
            val needleNoise = (rng.nextDouble() * 2.0 - 1.0) * 0.18 * speed
            val env = (0.18 + 0.82 * sqrt(speed)) * ((dur - t) / 0.08).coerceIn(0.0, 1.0)
            out[i] = (tanh((vinylHarm * 0.65 + needleNoise) * 1.55) * env).toFloat()
        }
        return out
    }

    private fun synthesizeAlarmKlaxon(n: Int): FloatArray {
        val out = FloatArray(n)
        val dt = 1.0 / SAMPLE_RATE
        var p1 = 0.0
        var p2 = 0.0

        // 3 urgent industrial warning blasts
        for (i in 0 until n) {
            val t = i * dt
            val cycle = (t % 0.62)
            val gate = when {
                cycle < 0.02 -> cycle / 0.02
                cycle < 0.40 -> 1.0
                cycle < 0.46 -> 1.0 - (cycle - 0.40) / 0.06
                else -> 0.0
            }
            // Gritty dissonant industrial tritone horn (440 Hz + 622 Hz) with slight pitch drop
            val pitchMod = 1.0 - 0.07 * (cycle / 0.46).coerceIn(0.0, 1.0)
            p1 += 2.0 * PI * 440.0 * pitchMod * dt
            p2 += 2.0 * PI * 622.25 * pitchMod * dt

            val sq1 = sin(p1) + 0.45 * sin(3.0 * p1) + 0.28 * sin(5.0 * p1)
            val sq2 = sin(p2) + 0.40 * sin(3.0 * p2) + 0.22 * sin(5.0 * p2)
            out[i] = (tanh((sq1 + sq2 * 0.85) * 1.55) * gate).toFloat()
        }
        applySimpleReverb(out, delayMs = 64, decay = 0.24f)
        return out
    }

    private fun synthesizePartyWhistle(n: Int): FloatArray {
        val out = FloatArray(n)
        val dt = 1.0 / SAMPLE_RATE
        val dur = n * dt
        val rng = Random(909)
        var phase = 0.0

        // Two sharp referee rave whistle bursts with authentic pea-trill AM/FM modulation
        for (i in 0 until n) {
            val t = i * dt
            val gate = when {
                t < 0.36 -> (t / 0.015).coerceIn(0.0, 1.0) * ((0.36 - t) / 0.04).coerceIn(0.0, 1.0)
                t in 0.46..dur -> ((t - 0.46) / 0.015).coerceIn(0.0, 1.0) * ((dur - t) / 0.09).coerceIn(0.0, 1.0)
                else -> 0.0
            }
            val trill = sin(2.0 * PI * 36.0 * t)
            val freq = 2780.0 + 185.0 * trill
            phase += 2.0 * PI * freq * dt

            val am = 0.72 + 0.28 * trill
            val breath = (rng.nextDouble() * 2.0 - 1.0) * 0.14
            val tone = sin(phase) + 0.22 * sin(2.0 * phase)
            out[i] = ((tone * am + breath) * gate).toFloat()
        }
        applySimpleReverb(out, delayMs = 45, decay = 0.22f)
        return out
    }

    private fun synthesizeDrumRoll(n: Int): FloatArray {
        val out = FloatArray(n)
        val dt = 1.0 / SAMPLE_RATE
        val dur = n * dt
        val rng = Random(1010)

        // Accelerating snare hits up to 74% of duration, then a bright crash cymbal impact
        val crashTime = dur * 0.74
        var hitTime = 0.02
        var hitStep = 0.115
        while (hitTime < crashTime - 0.03) {
            val progress = (hitTime / crashTime).coerceIn(0.0, 1.0)
            val startIdx = (hitTime * SAMPLE_RATE).toInt().coerceIn(0, n - 1)
            val hitLen = (SAMPLE_RATE * 0.095).toInt()
            val gain = 0.38 + 0.62 * progress
            var drumPhase = 0.0

            for (j in 0 until hitLen) {
                val idx = startIdx + j
                if (idx >= n) break
                val tj = j * dt
                val bodyFreq = 195.0 + 70.0 * exp(-tj * 45.0)
                drumPhase += 2.0 * PI * bodyFreq * dt
                val body = sin(drumPhase) * exp(-tj * 32.0) * 0.55
                val snareWire = (rng.nextDouble() * 2.0 - 1.0) * exp(-tj * 42.0) * 0.85
                out[idx] += ((body + snareWire) * gain).toFloat()
            }
            hitTime += hitStep
            hitStep = max(0.042, hitStep * 0.90)
        }

        // Final metallic crash cymbal + kick punch
        val crashIdx = (crashTime * SAMPLE_RATE).toInt().coerceIn(0, n - 1)
        val metallicFreqs = doubleArrayOf(3110.0, 4180.0, 5240.0, 6430.0, 7820.0)
        val mPhases = DoubleArray(metallicFreqs.size)
        var kickPhase = 0.0
        for (i in crashIdx until n) {
            val tc = (i - crashIdx) * dt
            val kickFreq = 52.0 + 115.0 * exp(-tc * 28.0)
            kickPhase += 2.0 * PI * kickFreq * dt
            val kick = sin(kickPhase) * exp(-tc * 11.0) * 0.95

            var shimmer = 0.0
            for (m in metallicFreqs.indices) {
                mPhases[m] += 2.0 * PI * metallicFreqs[m] * dt
                shimmer += sin(mPhases[m]) * 0.18
            }
            val cymbalNoise = (rng.nextDouble() * 2.0 - 1.0) * 0.72
            val cymbalEnv = (tc / 0.004).coerceIn(0.0, 1.0) * exp(-tc * 3.6)
            val fadeEnd = ((dur - i * dt) / 0.08).coerceIn(0.0, 1.0)
            out[i] += ((kick + (cymbalNoise + shimmer) * cymbalEnv) * fadeEnd).toFloat()
        }

        return out
    }

    private fun applySimpleReverb(buffer: FloatArray, delayMs: Int, decay: Float) {
        val delaySamples = ((delayMs / 1000.0) * SAMPLE_RATE).toInt().coerceIn(1, buffer.size / 2)
        for (i in delaySamples until buffer.size) {
            buffer[i] += buffer[i - delaySamples] * decay
        }
    }

    private fun normalizeAndLimit(raw: FloatArray, targetPeak: Float): ShortArray {
        var maxAbs = 0.0001f
        for (v in raw) {
            val a = abs(v)
            if (a > maxAbs) maxAbs = a
        }
        val gain = targetPeak / maxAbs
        val pcm = ShortArray(raw.size)
        for (i in raw.indices) {
            val limited = tanh((raw[i] * gain * 1.15).toDouble()).toFloat().coerceIn(-0.98f, 0.98f)
            pcm[i] = (limited * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }
}
