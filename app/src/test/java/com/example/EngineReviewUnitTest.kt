package com.example

import com.example.data.ActiveAudioSource
import com.example.data.AudioAnalysisFrame
import com.example.data.DiscoMode
import com.example.data.SoundboardEffect
import com.example.data.VisualizerShape
import com.example.engine.AmbientBpmDetector
import com.example.engine.SoundboardSynthesizer
import com.example.engine.VoiceCommandAction
import com.example.engine.VoiceCommandEngine
import com.example.ui.components.DynamicShapePreset
import com.example.ui.components.MicVisualizerPhysicsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EngineReviewUnitTest {

    @Test
    fun ambientBpmDetector_locksOnto120BpmAndResetsCleanly() {
        val detector = AmbientBpmDetector(sampleRate = 44100, frameSize = 512)
        val framesPerSec = 44100f / 512f
        val beatIntervalFrames = (framesPerSec * 0.5f) // 120 BPM -> 2 beats/sec
        val silentBands = FloatArray(24) { 0.02f }
        val kickBands = FloatArray(24) { idx -> if (idx < 6) 0.95f else 0.15f }

        var lastEstimate = detector.processFrame(silentBands, 0.02f)
        for (frame in 0 until 420) {
            val phase = frame % beatIntervalFrames
            val isKick = phase < 2.0f
            lastEstimate = detector.processFrame(
                bands = if (isKick) kickBands else silentBands,
                frameRms = if (isKick) 0.65f else 0.04f
            )
        }

        assertTrue("Expected BPM detector to lock onto 120 BPM stream", lastEstimate.isLocked)
        assertTrue(
            "Expected detected BPM near 120, got ${lastEstimate.bpm}",
            abs(lastEstimate.bpm - 120f) < 6f
        )

        // Reset should clear lock and handle short band arrays gracefully
        detector.reset()
        val afterReset = detector.processFrame(FloatArray(4), 0f)
        assertFalse(afterReset.isLocked)
        assertEquals(0f, afterReset.bpm, 0.001f)
    }

    @Test
    fun voiceCommandParser_prioritizesTorchAndSosCorrectly() {
        assertEquals(
            VoiceCommandAction.SetTorch(true),
            VoiceCommandEngine.parseVoiceCommand("Hey Disco turn on flashlight strobe")
        )
        assertEquals(
            VoiceCommandAction.SetTorch(false),
            VoiceCommandEngine.parseVoiceCommand("stop torch")
        )
        assertEquals(
            VoiceCommandAction.SetSos(true),
            VoiceCommandEngine.parseVoiceCommand("activate SOS")
        )
        assertEquals(
            VoiceCommandAction.OpenMode(DiscoMode.STROBE),
            VoiceCommandEngine.parseVoiceCommand("Hey Disco enable strobe mode")
        )
        assertEquals(
            VoiceCommandAction.SetVisualizerShape(VisualizerShape.CIRCLE_WAVE),
            VoiceCommandEngine.parseVoiceCommand("switch to circle wave")
        )
        assertEquals(
            VoiceCommandAction.PlaySoundEffect(SoundboardEffect.AIR_HORN),
            VoiceCommandEngine.parseVoiceCommand("Hey Disco air horn")
        )
        assertEquals(
            VoiceCommandAction.PlaySoundEffect(SoundboardEffect.CLAPPING),
            VoiceCommandEngine.parseVoiceCommand("play clapping")
        )
        assertEquals(
            VoiceCommandAction.OpenMode(DiscoMode.SOUNDBOARD),
            VoiceCommandEngine.parseVoiceCommand("open soundboard")
        )
    }

    @Test
    fun soundboardSynthesizer_rendersHighIntensityWaveformsForAllEffects() {
        for (effect in SoundboardEffect.entries) {
            val pcm = SoundboardSynthesizer.renderEffect(effect)
            assertTrue("Expected non-empty PCM buffer for ${effect.id}", pcm.size >= 1024)
            var peak = 0
            for (sample in pcm) {
                val a = abs(sample.toInt())
                if (a > peak) peak = a
            }
            assertTrue(
                "Expected high-intensity peak (> 20000) for ${effect.id}, got $peak",
                peak > 20_000
            )
        }
    }

    @Test
    fun micVisualizerPhysics_reactsToBeatsAt60FpsAndHandlesInvalidInputs() {
        val physics = MicVisualizerPhysicsState()
        val dt60 = 1f / 60f

        // Verify voice command opens Mic Shapes mode
        assertEquals(
            VoiceCommandAction.OpenMode(DiscoMode.MIC_VISUALIZER),
            VoiceCommandEngine.parseVoiceCommand("Hey Disco open mic shapes")
        )
        assertTrue(DynamicShapePreset.entries.size >= 4)

        val quietFrame = AudioAnalysisFrame(
            bass = 0.05f,
            mid = 0.05f,
            high = 0.05f,
            energy = 0.05f,
            isBeat = false,
            beatIntensity = 0f,
            beatCount = 0L,
            bands = FloatArray(24) { 0.05f },
            source = ActiveAudioSource.MICROPHONE,
            micInputLevel = 0.05f
        )
        repeat(15) {
            physics.step(dt60, quietFrame, speedFactor = 1f)
        }
        assertEquals(60, physics.measuredFps)
        assertTrue(physics.smoothedBass < 0.15f)

        // Trigger a strong microphone beat frame
        val beatFrame = AudioAnalysisFrame(
            bass = 0.92f,
            mid = 0.78f,
            high = 0.65f,
            energy = 0.88f,
            isBeat = true,
            beatIntensity = 0.95f,
            beatCount = 1L,
            bands = FloatArray(24) { 0.85f },
            source = ActiveAudioSource.MICROPHONE,
            micInputLevel = 0.9f
        )
        val beatTriggered = physics.step(dt60, beatFrame, speedFactor = 1.2f)
        assertTrue("Expected beat trigger on new microphone beat", beatTriggered)
        assertTrue("Expected beatFlash impulse > 0.5", physics.beatFlash > 0.5f)
        assertTrue(
            "Expected at least one active shockwave after beat",
            physics.shockwaves.any { it.active && it.alpha > 0.5f }
        )

        // Advance 60 frames and ensure all geometry remains finite and bounded
        repeat(60) {
            physics.step(dt60, quietFrame, speedFactor = 1f)
        }
        for (shape in physics.shapes) {
            assertTrue(shape.angleRad.isFinite())
            assertTrue(shape.radiusNorm.isFinite() && shape.radiusNorm in 0.10f..0.75f)
            assertTrue(shape.pulseScale.isFinite() && shape.pulseScale > 0f)
            assertTrue(shape.alpha.isFinite() && shape.alpha in 0f..1f)
        }

        // Guard against NaN / Infinity inputs
        val nanFrame = AudioAnalysisFrame(
            bass = Float.NaN,
            mid = Float.POSITIVE_INFINITY,
            high = Float.NEGATIVE_INFINITY,
            energy = Float.NaN,
            isBeat = true,
            beatIntensity = Float.NaN,
            beatCount = 2L,
            bands = FloatArray(24) { Float.NaN },
            source = ActiveAudioSource.MICROPHONE,
            micInputLevel = Float.NaN
        )
        physics.step(Float.NaN, nanFrame, speedFactor = Float.NaN)
        assertTrue(physics.smoothedBass.isFinite())
        assertTrue(physics.smoothedMid.isFinite())
        assertTrue(physics.smoothedHigh.isFinite())
        assertTrue(physics.smoothedEnergy.isFinite())
    }
}
