package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.data.AudioAnalysisFrame
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Selectable dynamic-shape geometry styles for [MicReactiveMusicVisualizer].
 */
enum class DynamicShapePreset(
    val displayName: String,
    val shortLabel: String,
    val subtitle: String
) {
    ORBIT_GEOMETRY(
        displayName = "Orbit Geometry",
        shortLabel = "Orbit Geo",
        subtitle = "Morphing polygon core + orbiting shapes"
    ),
    LIQUID_POLYGON(
        displayName = "Liquid Polygon",
        shortLabel = "Liquid Poly",
        subtitle = "Harmonic organic audio-reactive waves"
    ),
    KALEIDOSCOPE_SHARDS(
        displayName = "Crystal Shards",
        shortLabel = "Crystal",
        subtitle = "6-fold mirrored crystal geometry"
    ),
    PULSE_GALAXY(
        displayName = "Pulse Galaxy",
        shortLabel = "Galaxy",
        subtitle = "Reactive geometric constellation"
    );

    fun next(): DynamicShapePreset = entries[(ordinal + 1) % entries.size]
}

/**
 * Geometric primitive types spawned and animated in the 60 FPS shape pool.
 */
enum class DynamicShapeKind {
    TRIANGLE,
    DIAMOND,
    HEXAGON,
    STAR,
    RING
}

/**
 * Pre-allocated mutable entity inside [MicVisualizerPhysicsState] to keep frame updates
 * completely allocation-free at 60 FPS.
 */
class DynamicShapeEntity(
    var kind: DynamicShapeKind = DynamicShapeKind.HEXAGON,
    var angleRad: Float = 0f,
    var radiusNorm: Float = 0.25f,
    var angularSpeed: Float = 0.45f,
    var radialVelocity: Float = 0f,
    var rotationRad: Float = 0f,
    var spinSpeed: Float = 0.8f,
    var baseScale: Float = 0.045f,
    var pulseScale: Float = 1f,
    var bandIndex: Int = 0,
    var colorIndex: Int = 0,
    var alpha: Float = 0.7f,
    var active: Boolean = true,
    var burstLife: Float = 0f
)

/**
 * Expanding beat-triggered geometric shockwave ring.
 */
class BeatShockwave(
    var radiusNorm: Float = 0.1f,
    var alpha: Float = 0f,
    var sides: Int = 6,
    var rotationRad: Float = 0f,
    var colorIndex: Int = 0,
    var active: Boolean = false
)

/**
 * Zero-allocation 60 FPS physics and FFT smoothing engine driving [MicReactiveMusicVisualizer].
 * Pure Kotlin state (except lazy Compose scratch [Path] instances) so it can be unit tested
 * directly on the JVM.
 */
class MicVisualizerPhysicsState {

    companion object {
        const val BAND_COUNT = 24
        const val SHAPE_POOL_SIZE = 36
        const val SHOCKWAVE_POOL_SIZE = 8
        private const val TWO_PI = (PI * 2.0).toFloat()
    }

    val smoothedBands = FloatArray(BAND_COUNT)
    val peakBands = FloatArray(BAND_COUNT)
    val shapes: Array<DynamicShapeEntity> = Array(SHAPE_POOL_SIZE) { index ->
        createInitialShape(index)
    }
    val shockwaves: Array<BeatShockwave> = Array(SHOCKWAVE_POOL_SIZE) { BeatShockwave() }

    // Scratch Compose Paths reused every frame without reallocating
    val primaryPath: Path by lazy { Path() }
    val secondaryPath: Path by lazy { Path() }
    val shapePath: Path by lazy { Path() }

    var timeSec: Float = 0f
        private set
    var smoothedBass: Float = 0f
        private set
    var smoothedMid: Float = 0f
        private set
    var smoothedHigh: Float = 0f
        private set
    var smoothedEnergy: Float = 0f
        private set
    var smoothedMicLevel: Float = 0f
        private set
    var beatFlash: Float = 0f
        private set
    var coreRotationRad: Float = 0f
        private set
    var measuredFps: Int = 60
        private set

    private var smoothedDt: Float = 1f / 60f
    private var lastProcessedBeatCount: Long = -1L
    private var shockwaveCursor: Int = 0
    private var colorCursor: Int = 0

    // Pre-allocated constellation node screen positions to avoid allocations in Galaxy mode
    val nodeX = FloatArray(SHAPE_POOL_SIZE)
    val nodeY = FloatArray(SHAPE_POOL_SIZE)

    private fun createInitialShape(index: Int): DynamicShapeEntity {
        val kinds = DynamicShapeKind.entries
        val ringTier = index % 3
        val frac = index.toFloat() / SHAPE_POOL_SIZE.toFloat()
        val baseRadius = when (ringTier) {
            0 -> 0.22f + (index % 7) * 0.014f
            1 -> 0.34f + (index % 5) * 0.018f
            else -> 0.45f + (index % 4) * 0.020f
        }
        val dir = if (index % 2 == 0) 1f else -1f
        return DynamicShapeEntity(
            kind = kinds[index % kinds.size],
            angleRad = frac * TWO_PI,
            radiusNorm = baseRadius,
            angularSpeed = dir * (0.28f + (index % 6) * 0.11f),
            radialVelocity = 0f,
            rotationRad = frac * TWO_PI,
            spinSpeed = dir * (0.65f + (index % 5) * 0.26f),
            baseScale = 0.028f + (index % 4) * 0.009f,
            pulseScale = 1f,
            bandIndex = index % BAND_COUNT,
            colorIndex = index % 6,
            alpha = 0.72f,
            active = true,
            burstLife = 0f
        )
    }

    /**
     * Advances all audio envelopes, FFT bands, dynamic shapes, and shockwaves by [dt] seconds.
     * Safe against NaN/infinite/out-of-range values.
     */
    fun step(
        dt: Float,
        frame: AudioAnalysisFrame,
        speedFactor: Float
    ): Boolean {
        val safeDt = if (dt.isFinite()) dt.coerceIn(0.001f, 0.05f) else 0.016f
        val safeSpeed = if (speedFactor.isFinite()) speedFactor.coerceIn(0.25f, 2.5f) else 1f
        timeSec += safeDt

        // Exponentially smoothed FPS readout
        smoothedDt += (safeDt - smoothedDt) * 0.12f
        measuredFps = (1f / smoothedDt.coerceAtLeast(0.008f)).roundToInt().coerceIn(24, 120)

        val targetBass = frame.bass.safeUnit()
        val targetMid = frame.mid.safeUnit()
        val targetHigh = frame.high.safeUnit()
        val targetEnergy = frame.energy.safeUnit()
        val targetMic = frame.micInputLevel.safeUnit()

        // Fast attack / smooth release envelope tracking
        val attackRate = (safeDt * 24f).coerceIn(0.15f, 0.85f)
        val decayRate = (safeDt * 7.5f).coerceIn(0.06f, 0.45f)

        smoothedBass = approachEnvelope(smoothedBass, targetBass, attackRate, decayRate)
        smoothedMid = approachEnvelope(smoothedMid, targetMid, attackRate, decayRate)
        smoothedHigh = approachEnvelope(smoothedHigh, targetHigh, attackRate, decayRate)
        smoothedEnergy = approachEnvelope(smoothedEnergy, targetEnergy, attackRate, decayRate)
        smoothedMicLevel = approachEnvelope(smoothedMicLevel, targetMic, attackRate, decayRate)

        val bandCount = min(BAND_COUNT, frame.bands.size)
        for (i in 0 until BAND_COUNT) {
            val raw = if (i < bandCount) frame.bands[i].safeUnit() else 0f
            val cur = smoothedBands[i]
            val rate = if (raw > cur) attackRate else decayRate
            val next = (cur + (raw - cur) * rate).coerceIn(0f, 1f)
            smoothedBands[i] = next
            if (next > peakBands[i]) {
                peakBands[i] = next
            } else {
                peakBands[i] = (peakBands[i] - safeDt * 0.48f).coerceAtLeast(next)
            }
        }

        // Detect new beat event from frame counter or sharp energy hit
        val isNewBeat = (frame.isBeat && frame.beatCount != lastProcessedBeatCount) ||
            (frame.isBeat && beatFlash < 0.25f)
        if (isNewBeat) {
            lastProcessedBeatCount = frame.beatCount
            val intensity = max(frame.beatIntensity.safeUnit(), max(targetBass, 0.55f))
            beatFlash = max(beatFlash, intensity.coerceIn(0.4f, 1f))
            spawnShockwave(intensity)
            propelShapesOnBeat(intensity)
        } else {
            beatFlash = (beatFlash - safeDt * 2.9f).coerceAtLeast(0f)
        }

        // Core angular motion speeds up smoothly with mid & treble energy
        coreRotationRad = (coreRotationRad + safeDt * safeSpeed * (0.35f + smoothedMid * 1.35f + smoothedHigh * 0.9f)) % TWO_PI

        // Update pooled dynamic geometric shapes
        for (i in 0 until SHAPE_POOL_SIZE) {
            val s = shapes[i]
            val bandVal = smoothedBands[s.bandIndex]
            val orbitBoost = 1f + smoothedEnergy * 1.4f + bandVal * 1.1f
            s.angleRad = (s.angleRad + s.angularSpeed * orbitBoost * safeSpeed * safeDt) % TWO_PI
            if (s.angleRad < 0f) s.angleRad += TWO_PI

            s.rotationRad = (s.rotationRad + s.spinSpeed * (1f + smoothedHigh * 2.2f + beatFlash * 1.5f) * safeSpeed * safeDt) % TWO_PI

            // Spring-like orbital radius that expands outward on bass/band energy and beat bursts
            val targetOrbit = (0.19f + (i % 3) * 0.125f) + bandVal * 0.11f + smoothedBass * 0.08f
            val springForce = (targetOrbit - s.radiusNorm) * 5.2f
            s.radialVelocity = (s.radialVelocity + springForce * safeDt) * (1f - (safeDt * 3.8f).coerceAtMost(0.6f))
            s.radiusNorm = (s.radiusNorm + s.radialVelocity * safeDt).coerceIn(0.11f, 0.72f)

            val targetScale = 0.78f + bandVal * 1.35f + beatFlash * 0.45f
            s.pulseScale += (targetScale - s.pulseScale) * (safeDt * 14f).coerceIn(0.1f, 0.75f)
            s.burstLife = (s.burstLife - safeDt * 1.6f).coerceAtLeast(0f)
            s.alpha = (0.42f + bandVal * 0.46f + s.burstLife * 0.22f).coerceIn(0.28f, 1f)
        }

        // Update expanding geometric shockwaves
        for (i in 0 until SHOCKWAVE_POOL_SIZE) {
            val w = shockwaves[i]
            if (!w.active) continue
            w.radiusNorm += safeDt * safeSpeed * (0.48f + smoothedBass * 0.35f)
            w.rotationRad = (w.rotationRad + safeDt * 0.65f) % TWO_PI
            w.alpha -= safeDt * 0.92f
            if (w.alpha <= 0.01f || w.radiusNorm > 0.95f) {
                w.active = false
                w.alpha = 0f
            }
        }

        return isNewBeat
    }

    private fun spawnShockwave(intensity: Float) {
        val w = shockwaves[shockwaveCursor]
        shockwaveCursor = (shockwaveCursor + 1) % SHOCKWAVE_POOL_SIZE
        colorCursor = (colorCursor + 1) % 12
        w.radiusNorm = 0.11f + smoothedBass * 0.05f
        w.alpha = (0.62f + intensity * 0.38f).coerceIn(0.55f, 1f)
        w.sides = when (shockwaveCursor % 3) {
            0 -> 6
            1 -> 0 // smooth circle
            else -> 8
        }
        w.rotationRad = coreRotationRad
        w.colorIndex = colorCursor
        w.active = true
    }

    private fun propelShapesOnBeat(intensity: Float) {
        val impulse = (0.28f + intensity * 0.46f)
        for (i in 0 until SHAPE_POOL_SIZE) {
            val s = shapes[i]
            if (i % 2 == colorCursor % 2 || smoothedBands[s.bandIndex] > 0.35f) {
                s.radialVelocity = (s.radialVelocity + impulse * (0.65f + (i % 4) * 0.15f)).coerceAtMost(1.35f)
                s.burstLife = 1f
                if (intensity > 0.72f && i % 3 == 0) {
                    s.colorIndex = (s.colorIndex + 1) % 12
                }
            }
        }
    }

    private fun approachEnvelope(current: Float, target: Float, attack: Float, decay: Float): Float {
        val rate = if (target > current) attack else decay
        return (current + (target - current) * rate).coerceIn(0f, 1f)
    }

    private fun Float.safeUnit(): Float = if (isFinite()) coerceIn(0f, 1f) else 0f
}

/**
 * Reusable 60 FPS Jetpack Compose Music Visualizer component that reacts to real-time
 * microphone FFT audio frames by drawing layered dynamic geometric shapes on Canvas.
 *
 * Designed for zero per-frame allocations and full responsiveness across phones, foldables,
 * and tablets by computing all coordinates from [DrawScope.size].
 */
@Composable
fun MicReactiveMusicVisualizer(
    audioFrame: AudioAnalysisFrame,
    isMicActive: Boolean,
    paletteColors: List<Color>,
    shapePreset: DynamicShapePreset = DynamicShapePreset.ORBIT_GEOMETRY,
    speedFactor: Float = 1f,
    modifier: Modifier = Modifier,
    onFrameTelemetry: ((fps: Int, energy: Float, beatHit: Boolean) -> Unit)? = null
) {
    val physics = remember { MicVisualizerPhysicsState() }
    var frameTick by remember { mutableLongStateOf(0L) }

    val latestAudioFrame by rememberUpdatedState(audioFrame)
    val latestSpeedFactor by rememberUpdatedState(speedFactor)
    val latestPalette by rememberUpdatedState(
        if (paletteColors.isNotEmpty()) paletteColors else DefaultVisualizerPalette
    )
    val latestPreset by rememberUpdatedState(shapePreset)
    val latestMicActive by rememberUpdatedState(isMicActive)
    val latestTelemetry by rememberUpdatedState(onFrameTelemetry)

    // Frame-locked 60 FPS animation loop decoupled from composition
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        var lastTelemetryNanos = 0L
        var pendingBeatHit = false

        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) {
                    1f / 60f
                } else {
                    ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                }
                lastNanos = frameNanos

                val beatHit = physics.step(
                    dt = dt,
                    frame = latestAudioFrame,
                    speedFactor = latestSpeedFactor
                )
                if (beatHit) pendingBeatHit = true

                // Only invalidate Canvas draw pass at 60 FPS
                frameTick = frameNanos

                // Emit HUD telemetry at ~15 Hz to keep Compose UI chrome feather-light
                val telemetryCb = latestTelemetry
                if (telemetryCb != null &&
                    (pendingBeatHit || frameNanos - lastTelemetryNanos >= 66_000_000L)
                ) {
                    lastTelemetryNanos = frameNanos
                    telemetryCb(physics.measuredFps, physics.smoothedEnergy, pendingBeatHit)
                    pendingBeatHit = false
                }
            }
        }
    }

    val accessibilityLabel = if (isMicActive) {
        "Live microphone 60 FPS music visualizer displaying ${shapePreset.displayName}"
    } else {
        "Music visualizer displaying ${shapePreset.displayName}"
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("mic_reactive_visualizer_canvas")
            .semantics { contentDescription = accessibilityLabel }
    ) {
        // Subscribe this Canvas draw pass to the 60 FPS frame ticker
        val tick = frameTick
        if (tick < 0L || size.width <= 1f || size.height <= 1f) return@Canvas

        val colors = latestPalette
        val preset = latestPreset
        val micLive = latestMicActive

        drawBackgroundGlow(physics, colors, micLive)
        drawBeatShockwaves(physics, colors)

        when (preset) {
            DynamicShapePreset.ORBIT_GEOMETRY -> drawOrbitGeometryScene(physics, colors)
            DynamicShapePreset.LIQUID_POLYGON -> drawLiquidPolygonScene(physics, colors)
            DynamicShapePreset.KALEIDOSCOPE_SHARDS -> drawKaleidoscopeShardsScene(physics, colors)
            DynamicShapePreset.PULSE_GALAXY -> drawPulseGalaxyScene(physics, colors)
        }
    }
}

private val DefaultVisualizerPalette = listOf(
    Color(0xFF00F0FF),
    Color(0xFFFF1E8E),
    Color(0xFFA855F7),
    Color(0xFF00FFA3),
    Color(0xFFFFB800),
    Color(0xFF2979FF)
)

private fun List<Color>.colorAt(index: Int): Color =
    this[((index % size) + size) % size]

private fun DrawScope.drawBackgroundGlow(
    physics: MicVisualizerPhysicsState,
    colors: List<Color>,
    isMicActive: Boolean
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val maxDim = max(size.width, size.height)
    val minDim = size.minDimension

    // True AMOLED pitch-black base
    drawRect(color = Color.Black)

    val primary = colors.colorAt((physics.timeSec * 0.35f).toInt())
    val secondary = colors.colorAt((physics.timeSec * 0.35f).toInt() + 1)

    // Reactive radial bass nebula behind dynamic shapes
    val glowRadius = (minDim * (0.42f + physics.smoothedBass * 0.34f + physics.beatFlash * 0.16f))
        .coerceAtLeast(16f)
    val glowAlpha = (0.14f + physics.smoothedEnergy * 0.28f + physics.beatFlash * 0.18f)
        .coerceIn(0.10f, 0.60f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = glowAlpha),
                secondary.copy(alpha = glowAlpha * 0.42f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = glowRadius
        ),
        radius = glowRadius,
        center = Offset(cx, cy)
    )

    // Subtle edge vignette flash on strong bass hits
    if (physics.beatFlash > 0.08f) {
        val edgeRadius = (maxDim * 0.72f).coerceAtLeast(32f)
        val flashColor = if (isMicActive) primary else secondary
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    flashColor.copy(alpha = physics.beatFlash * 0.14f)
                ),
                center = Offset(cx, cy),
                radius = edgeRadius
            ),
            radius = edgeRadius,
            center = Offset(cx, cy)
        )
    }
}

private fun DrawScope.drawBeatShockwaves(
    physics: MicVisualizerPhysicsState,
    colors: List<Color>
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val minDim = size.minDimension
    val strokeBase = (minDim * 0.0055f).coerceIn(2f, 6f)

    for (i in 0 until MicVisualizerPhysicsState.SHOCKWAVE_POOL_SIZE) {
        val w = physics.shockwaves[i]
        if (!w.active || w.alpha <= 0.01f) continue
        val radius = w.radiusNorm * minDim
        if (radius <= 2f) continue
        val col = colors.colorAt(w.colorIndex)

        if (w.sides == 0) {
            drawCircle(
                color = col.copy(alpha = w.alpha * 0.32f),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = strokeBase * 2.8f)
            )
            drawCircle(
                color = col.copy(alpha = w.alpha),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = strokeBase)
            )
        } else {
            buildRegularPolygonPath(
                path = physics.shapePath,
                cx = cx,
                cy = cy,
                radius = radius,
                sides = w.sides,
                rotationRad = w.rotationRad
            )
            drawPath(
                path = physics.shapePath,
                color = col.copy(alpha = w.alpha * 0.30f),
                style = Stroke(width = strokeBase * 2.8f, join = StrokeJoin.Round)
            )
            drawPath(
                path = physics.shapePath,
                color = col.copy(alpha = w.alpha),
                style = Stroke(width = strokeBase, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Preset 1: Morphing central audio-reactive harmonic polygon core surrounded by 36 orbiting
 * dynamic geometric primitives (triangles, diamonds, hexagons, stars, neon rings) that expand,
 * spin, and launch outward on microphone beats.
 */
private fun DrawScope.drawOrbitGeometryScene(
    physics: MicVisualizerPhysicsState,
    colors: List<Color>
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val minDim = size.minDimension
    val strokeUnit = (minDim * 0.0045f).coerceIn(1.8f, 5f)

    // 1. Outer FFT radial petal bars around the core
    val bandCount = MicVisualizerPhysicsState.BAND_COUNT
    val innerRing = minDim * (0.155f + physics.smoothedBass * 0.045f)
    val maxSpike = minDim * 0.135f
    val stepAngle = (PI * 2.0 / bandCount).toFloat()

    for (i in 0 until bandCount) {
        val band = physics.smoothedBands[i]
        val peak = physics.peakBands[i]
        val angle = i * stepAngle + physics.coreRotationRad * 0.5f
        val cosA = cos(angle)
        val sinA = sin(angle)
        val len = innerRing + maxSpike * (0.14f + band * 0.86f)
        val col = colors.colorAt(i)

        val start = Offset(cx + cosA * innerRing, cy + sinA * innerRing)
        val end = Offset(cx + cosA * len, cy + sinA * len)

        drawLine(
            color = col.copy(alpha = 0.28f + band * 0.35f),
            start = start,
            end = end,
            strokeWidth = strokeUnit * 3.0f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = col.copy(alpha = 0.85f),
            start = start,
            end = end,
            strokeWidth = strokeUnit * 1.15f,
            cap = StrokeCap.Round
        )

        // Floating peak diamond dot
        val peakR = innerRing + maxSpike * (0.16f + peak * 0.88f)
        drawCircle(
            color = Color.White.copy(alpha = (0.45f + peak * 0.55f).coerceIn(0f, 1f)),
            radius = strokeUnit * 0.9f,
            center = Offset(cx + cosA * peakR, cy + sinA * peakR)
        )
    }

    // 2. Central audio-deformed morphing harmonic polygon
    drawHarmonicBlob(
        physics = physics,
        cx = cx,
        cy = cy,
        baseRadius = minDim * (0.135f + physics.smoothedBass * 0.055f + physics.beatFlash * 0.025f),
        amplitude = minDim * (0.048f + physics.smoothedMid * 0.042f),
        colorOuter = colors.colorAt(0),
        colorInner = colors.colorAt(1),
        strokeWidth = strokeUnit * 1.3f,
        harmonics = 6
    )

    // 3. Orbiting dynamic geometric shapes reacting to individual FFT bands
    for (i in 0 until MicVisualizerPhysicsState.SHAPE_POOL_SIZE) {
        val s = physics.shapes[i]
        val orbitR = s.radiusNorm * minDim
        val sx = cx + cos(s.angleRad) * orbitR
        val sy = cy + sin(s.angleRad) * orbitR
        val shapeR = (s.baseScale * s.pulseScale * minDim).coerceIn(4f, minDim * 0.095f)
        val col = colors.colorAt(s.colorIndex)

        drawDynamicShapeEntity(
            path = physics.shapePath,
            kind = s.kind,
            cx = sx,
            cy = sy,
            radius = shapeR,
            rotationRad = s.rotationRad,
            color = col,
            alpha = s.alpha,
            strokeWidth = strokeUnit * 0.95f,
            filled = s.burstLife > 0.35f
        )
    }
}

/**
 * Preset 2: Multi-layered silky organic liquid polygons driven by bass, mid, and high frequency
 * Fourier harmonics plus floating harmonic rings.
 */
private fun DrawScope.drawLiquidPolygonScene(
    physics: MicVisualizerPhysicsState,
    colors: List<Color>
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val minDim = size.minDimension
    val strokeUnit = (minDim * 0.005f).coerceIn(2f, 5.5f)

    // Outer Bass Liquid Shell
    drawHarmonicBlob(
        physics = physics,
        cx = cx,
        cy = cy,
        baseRadius = minDim * (0.31f + physics.smoothedBass * 0.11f + physics.beatFlash * 0.04f),
        amplitude = minDim * (0.055f + physics.smoothedBass * 0.065f),
        colorOuter = colors.colorAt(0),
        colorInner = colors.colorAt(2),
        strokeWidth = strokeUnit * 1.5f,
        harmonics = 5,
        phaseOffset = 0f
    )

    // Mid-Range Counter-Rotating Organic Ribbon
    drawHarmonicBlob(
        physics = physics,
        cx = cx,
        cy = cy,
        baseRadius = minDim * (0.22f + physics.smoothedMid * 0.085f),
        amplitude = minDim * (0.042f + physics.smoothedMid * 0.055f),
        colorOuter = colors.colorAt(1),
        colorInner = colors.colorAt(3),
        strokeWidth = strokeUnit * 1.25f,
        harmonics = 7,
        phaseOffset = -physics.timeSec * 1.8f
    )

    // High-Frequency Crisp Star-Blob Core
    drawHarmonicBlob(
        physics = physics,
        cx = cx,
        cy = cy,
        baseRadius = minDim * (0.125f + physics.smoothedHigh * 0.065f + physics.beatFlash * 0.025f),
        amplitude = minDim * (0.026f + physics.smoothedHigh * 0.045f),
        colorOuter = colors.colorAt(3),
        colorInner = Color.White,
        strokeWidth = strokeUnit,
        harmonics = 9,
        phaseOffset = physics.timeSec * 2.9f
    )

    // Floating orbiting bubbles & rings accenting the liquid silhouette
    for (i in 0 until MicVisualizerPhysicsState.SHAPE_POOL_SIZE step 2) {
        val s = physics.shapes[i]
        val orbitR = (0.32f + s.radiusNorm * 0.42f) * minDim
        val sx = cx + cos(s.angleRad) * orbitR
        val sy = cy + sin(s.angleRad) * orbitR
        val shapeR = (s.baseScale * s.pulseScale * minDim * 0.72f).coerceIn(3.5f, minDim * 0.06f)
        val col = colors.colorAt(s.colorIndex + 1)
        drawCircle(
            color = col.copy(alpha = s.alpha * 0.28f),
            radius = shapeR * 1.55f,
            center = Offset(sx, sy)
        )
        drawCircle(
            color = col.copy(alpha = s.alpha),
            radius = shapeR,
            center = Offset(sx, sy),
            style = Stroke(width = strokeUnit * 0.85f)
        )
    }
}

/**
 * Preset 3: 6-fold symmetrical kaleidoscope of reactive crystal shards and mirrored geometric
 * polygons spinning and pulsing to live microphone frequencies.
 */
private fun DrawScope.drawKaleidoscopeShardsScene(
    physics: MicVisualizerPhysicsState,
    colors: List<Color>
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val minDim = size.minDimension
    val strokeUnit = (minDim * 0.0045f).coerceIn(1.8f, 5f)
    val symmetry = 6
    val sectorStep = (PI * 2.0 / symmetry).toFloat()

    // Draw 12 mirrored shard petals across 6 rotational axes
    for (bandIdx in 0 until 12) {
        val band = physics.smoothedBands[bandIdx * 2]
        val radialDist = minDim * (0.11f + (bandIdx / 12f) * 0.34f + band * 0.08f)
        val shardSize = minDim * (0.025f + band * 0.055f + physics.beatFlash * 0.015f)
        val col = colors.colorAt(bandIdx)
        val localAngle = physics.coreRotationRad + bandIdx * 0.24f + sin(physics.timeSec * 1.4f + bandIdx) * 0.25f

        for (fold in 0 until symmetry) {
            val foldAngle = localAngle + fold * sectorStep
            val px = cx + cos(foldAngle) * radialDist
            val py = cy + sin(foldAngle) * radialDist

            val kind = when (bandIdx % 3) {
                0 -> DynamicShapeKind.DIAMOND
                1 -> DynamicShapeKind.TRIANGLE
                else -> DynamicShapeKind.HEXAGON
            }

            drawDynamicShapeEntity(
                path = physics.shapePath,
                kind = kind,
                cx = px,
                cy = py,
                radius = shardSize,
                rotationRad = foldAngle + physics.timeSec * 0.9f,
                color = col,
                alpha = (0.38f + band * 0.62f).coerceIn(0.3f, 1f),
                strokeWidth = strokeUnit * 0.9f,
                filled = band > 0.45f
            )
        }
    }

    // Center crystal prism core
    val coreR = minDim * (0.105f + physics.smoothedBass * 0.065f + physics.beatFlash * 0.03f)
    buildRegularPolygonPath(
        path = physics.primaryPath,
        cx = cx,
        cy = cy,
        radius = coreR,
        sides = 6,
        rotationRad = physics.coreRotationRad
    )
    val coreColor = colors.colorAt(0)
    drawPath(
        path = physics.primaryPath,
        color = coreColor.copy(alpha = 0.24f + physics.smoothedEnergy * 0.35f)
    )
    drawPath(
        path = physics.primaryPath,
        color = coreColor.copy(alpha = 0.95f),
        style = Stroke(width = strokeUnit * 1.5f, join = StrokeJoin.Round)
    )

    buildRegularPolygonPath(
        path = physics.secondaryPath,
        cx = cx,
        cy = cy,
        radius = coreR * 0.56f,
        sides = 6,
        rotationRad = -physics.coreRotationRad * 1.5f
    )
    drawPath(
        path = physics.secondaryPath,
        color = Color.White.copy(alpha = 0.85f),
        style = Stroke(width = strokeUnit, join = StrokeJoin.Round)
    )
}

/**
 * Preset 4: Audio-reactive geometric constellation where dynamic shapes float in orbital lanes
 * and connect with glowing harmonic energy filaments whenever neighboring shapes come within
 * resonance distance.
 */
private fun DrawScope.drawPulseGalaxyScene(
    physics: MicVisualizerPhysicsState,
    colors: List<Color>
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val minDim = size.minDimension
    val strokeUnit = (minDim * 0.0042f).coerceIn(1.6f, 4.5f)
    val count = MicVisualizerPhysicsState.SHAPE_POOL_SIZE

    // Compute node positions into pre-allocated float arrays
    for (i in 0 until count) {
        val s = physics.shapes[i]
        val r = (s.radiusNorm * 1.18f) * minDim
        physics.nodeX[i] = cx + cos(s.angleRad) * r
        physics.nodeY[i] = cy + sin(s.angleRad) * r
    }

    // Draw harmonic energy filaments between nearby resonating nodes
    val connectThreshold = minDim * (0.22f + physics.smoothedEnergy * 0.08f)
    for (i in 0 until count) {
        val x1 = physics.nodeX[i]
        val y1 = physics.nodeY[i]
        val c1 = colors.colorAt(physics.shapes[i].colorIndex)
        for (j in i + 1 until count) {
            val dx = physics.nodeX[j] - x1
            val dy = physics.nodeY[j] - y1
            val dist = hypot(dx, dy)
            if (dist < connectThreshold) {
                val closeness = 1f - (dist / connectThreshold)
                val lineAlpha = (closeness * (0.28f + physics.smoothedEnergy * 0.52f)).coerceIn(0f, 0.85f)
                drawLine(
                    color = c1.copy(alpha = lineAlpha),
                    start = Offset(x1, y1),
                    end = Offset(physics.nodeX[j], physics.nodeY[j]),
                    strokeWidth = strokeUnit * (0.55f + closeness * 0.9f),
                    cap = StrokeCap.Round
                )
            }
        }
    }

    // Draw constellation nodes as glowing geometric shapes
    for (i in 0 until count) {
        val s = physics.shapes[i]
        val shapeR = (s.baseScale * s.pulseScale * minDim * 0.88f).coerceIn(4f, minDim * 0.08f)
        val col = colors.colorAt(s.colorIndex)
        drawDynamicShapeEntity(
            path = physics.shapePath,
            kind = s.kind,
            cx = physics.nodeX[i],
            cy = physics.nodeY[i],
            radius = shapeR,
            rotationRad = s.rotationRad,
            color = col,
            alpha = s.alpha,
            strokeWidth = strokeUnit,
            filled = s.burstLife > 0.25f || physics.smoothedBands[s.bandIndex] > 0.55f
        )
    }

    // Central pulsing star anchor
    val coreR = minDim * (0.075f + physics.smoothedBass * 0.055f + physics.beatFlash * 0.03f)
    drawDynamicShapeEntity(
        path = physics.primaryPath,
        kind = DynamicShapeKind.STAR,
        cx = cx,
        cy = cy,
        radius = coreR,
        rotationRad = physics.coreRotationRad,
        color = colors.colorAt(0),
        alpha = 0.96f,
        strokeWidth = strokeUnit * 1.4f,
        filled = true
    )
}

private fun DrawScope.drawHarmonicBlob(
    physics: MicVisualizerPhysicsState,
    cx: Float,
    cy: Float,
    baseRadius: Float,
    amplitude: Float,
    colorOuter: Color,
    colorInner: Color,
    strokeWidth: Float,
    harmonics: Int,
    phaseOffset: Float = 0f
) {
    val segments = 64
    val step = (PI * 2.0 / segments).toFloat()
    val path = physics.primaryPath
    path.reset()

    for (i in 0 until segments) {
        val angle = i * step
        val bandPos = ((i.toFloat() / segments) * MicVisualizerPhysicsState.BAND_COUNT).toInt()
            .coerceIn(0, MicVisualizerPhysicsState.BAND_COUNT - 1)
        val bandEnergy = physics.smoothedBands[bandPos]
        val wave1 = sin(angle * harmonics + physics.timeSec * 2.6f + phaseOffset)
        val wave2 = cos(angle * (harmonics - 2).coerceAtLeast(3) - physics.timeSec * 1.9f)
        val radius = (baseRadius + amplitude * (bandEnergy * 0.95f + wave1 * 0.32f + wave2 * 0.18f))
            .coerceAtLeast(baseRadius * 0.45f)
        val px = cx + cos(angle) * radius
        val py = cy + sin(angle) * radius
        if (i == 0) {
            path.moveTo(px, py)
        } else {
            path.lineTo(px, py)
        }
    }
    path.close()

    // Translucent neon fill
    drawPath(
        path = path,
        brush = Brush.radialGradient(
            colors = listOf(
                colorInner.copy(alpha = 0.24f + physics.smoothedEnergy * 0.25f),
                colorOuter.copy(alpha = 0.14f + physics.smoothedBass * 0.18f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = (baseRadius + amplitude * 1.2f).coerceAtLeast(12f)
        )
    )

    // Wide neon bloom stroke + crisp inner highlight
    drawPath(
        path = path,
        color = colorOuter.copy(alpha = 0.34f),
        style = Stroke(width = strokeWidth * 2.8f, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        color = colorOuter.copy(alpha = 0.95f),
        style = Stroke(width = strokeWidth, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        color = Color.White.copy(alpha = (0.45f + physics.beatFlash * 0.45f).coerceIn(0f, 1f)),
        style = Stroke(width = strokeWidth * 0.38f, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawDynamicShapeEntity(
    path: Path,
    kind: DynamicShapeKind,
    cx: Float,
    cy: Float,
    radius: Float,
    rotationRad: Float,
    color: Color,
    alpha: Float,
    strokeWidth: Float,
    filled: Boolean
) {
    if (radius <= 1f || alpha <= 0.01f) return

    if (kind == DynamicShapeKind.RING) {
        if (filled) {
            drawCircle(
                color = color.copy(alpha = alpha * 0.28f),
                radius = radius,
                center = Offset(cx, cy)
            )
        }
        drawCircle(
            color = color.copy(alpha = alpha * 0.32f),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = strokeWidth * 2.4f)
        )
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = strokeWidth)
        )
        return
    }

    when (kind) {
        DynamicShapeKind.TRIANGLE -> buildRegularPolygonPath(path, cx, cy, radius, 3, rotationRad)
        DynamicShapeKind.DIAMOND -> buildRegularPolygonPath(path, cx, cy, radius, 4, rotationRad)
        DynamicShapeKind.HEXAGON -> buildRegularPolygonPath(path, cx, cy, radius, 6, rotationRad)
        DynamicShapeKind.STAR -> buildStarPath(path, cx, cy, radius, radius * 0.44f, 4, rotationRad)
        DynamicShapeKind.RING -> Unit
    }

    if (filled) {
        drawPath(
            path = path,
            color = color.copy(alpha = alpha * 0.32f)
        )
    }
    drawPath(
        path = path,
        color = color.copy(alpha = alpha * 0.30f),
        style = Stroke(width = strokeWidth * 2.4f, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        color = color.copy(alpha = alpha),
        style = Stroke(width = strokeWidth, join = StrokeJoin.Round)
    )
}

private fun buildRegularPolygonPath(
    path: Path,
    cx: Float,
    cy: Float,
    radius: Float,
    sides: Int,
    rotationRad: Float
) {
    path.reset()
    val safeSides = sides.coerceAtLeast(3)
    val step = (PI * 2.0 / safeSides).toFloat()
    for (i in 0 until safeSides) {
        val angle = rotationRad + i * step
        val px = cx + cos(angle) * radius
        val py = cy + sin(angle) * radius
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
}

private fun buildStarPath(
    path: Path,
    cx: Float,
    cy: Float,
    outerRadius: Float,
    innerRadius: Float,
    points: Int,
    rotationRad: Float
) {
    path.reset()
    val totalVerts = points.coerceAtLeast(3) * 2
    val step = (PI * 2.0 / totalVerts).toFloat()
    for (i in 0 until totalVerts) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angle = rotationRad + i * step
        val px = cx + cos(angle) * r
        val py = cy + sin(angle) * r
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
}
