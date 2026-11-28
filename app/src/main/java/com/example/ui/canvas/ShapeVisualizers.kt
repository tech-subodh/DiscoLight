package com.example.ui.canvas

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.data.AudioAnalysisFrame
import com.example.data.ColorPaletteConfig
import com.example.data.VisualizerShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-allocation frame-locked state driving selectable screen light visualizer shapes:
 * Circle Wave, Vertical Bars, Particle Burst, Mirror Wave, and Prism Rings.
 */
private val DEFAULT_SHAPE_COLORS = listOf(
    Color(0xFF00F0FF),
    Color(0xFFFF1E8E),
    Color(0xFFA6FF00)
)

class VisualizerShapeState {

    class BurstParticle(
        var x: Float = 0f,
        var y: Float = 0f,
        var prevX: Float = 0f,
        var prevY: Float = 0f,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var radius: Float = 6f,
        var life: Float = 0f,
        var maxLife: Float = 1f,
        var color: Color = Color(0xFF00F0FF)
    )

    class WaveShockRing(
        var radius: Float = 0f,
        var speed: Float = 420f,
        var alpha: Float = 0f,
        var strokeWidth: Float = 8f,
        var color: Color = Color(0xFFFF1E8E)
    )

    val particles = Array(140) { BurstParticle() }
    val shockRings = Array(10) { WaveShockRing() }
    val smoothBands = FloatArray(24)
    val barPeaks = FloatArray(24)

    // Preallocated scratch paths & geometry caches for zero-allocation 60 FPS Canvas rendering
    val scratchPathA = Path()
    val scratchPathB = Path()
    val scratchPathC = Path()
    val mirrorDispCache = FloatArray(49)
    val prismXCache = FloatArray(6)
    val prismYCache = FloatArray(6)

    var burstFlashEnergy: Float = 0f
        private set

    private var lastBeatCount: Long = -1L
    private var ambientBurstTimer: Float = 0f
    private var nextParticleIndex: Int = 0
    private var nextRingIndex: Int = 0
    private var ringColorCursor: Int = 0
    private val rng = Random.Default

    fun update(
        dt: Float,
        shape: VisualizerShape,
        width: Float,
        height: Float,
        frame: AudioAnalysisFrame,
        colors: List<Color>,
        speedFactor: Float,
        flashBoost: Float = 0f
    ) {
        if (shape == VisualizerShape.DEFAULT || width <= 1f || height <= 1f) return
        val safeColors = colors.ifEmpty { DEFAULT_SHAPE_COLORS }

        // Smooth 24-band spectrum & falling peak caps
        val bandLerp = (dt * 15f).coerceIn(0.08f, 0.72f)
        val peakFall = dt * (0.48f + speedFactor * 0.22f)
        for (i in 0 until 24) {
            val raw = if (i < frame.bands.size) frame.bands[i] else frame.energy
            val boosted = (raw * 1.15f + flashBoost * 0.28f).coerceIn(0.04f, 1f)
            smoothBands[i] += (boosted - smoothBands[i]) * bandLerp
            if (smoothBands[i] >= barPeaks[i]) {
                barPeaks[i] = smoothBands[i]
            } else {
                barPeaks[i] = max(smoothBands[i], barPeaks[i] - peakFall)
            }
        }

        val beatHit = frame.isBeat && frame.beatCount != lastBeatCount
        if (beatHit) {
            lastBeatCount = frame.beatCount
        }
        val strongFlash = flashBoost > 0.88f && burstFlashEnergy < 0.45f

        ambientBurstTimer += dt * (0.85f + speedFactor * 0.75f)
        val periodicTrigger = ambientBurstTimer >= 0.72f
        if (periodicTrigger) {
            ambientBurstTimer = 0f
        }

        val cx = width * 0.5f
        val cy = height * 0.5f
        val maxDim = max(width, height)

        if (beatHit || strongFlash) {
            burstFlashEnergy = 1f
            spawnShockRing(
                color = safeColors[ringColorCursor % safeColors.size],
                maxDim = maxDim,
                speedFactor = speedFactor,
                intensity = max(frame.beatIntensity, max(flashBoost, 0.75f))
            )
            ringColorCursor++

            if (shape == VisualizerShape.PARTICLE_BURST) {
                spawnParticleBurst(
                    cx = cx,
                    cy = cy,
                    count = 26,
                    maxDim = maxDim,
                    speedFactor = speedFactor,
                    intensity = max(frame.beatIntensity, max(flashBoost, 0.78f)),
                    colors = safeColors
                )
            }
        } else if (periodicTrigger) {
            if (shape == VisualizerShape.CIRCLE_WAVE || shape == VisualizerShape.PRISM_RINGS) {
                spawnShockRing(
                    color = safeColors[ringColorCursor % safeColors.size],
                    maxDim = maxDim,
                    speedFactor = speedFactor,
                    intensity = max(frame.energy, 0.48f)
                )
                ringColorCursor++
            }
            if (shape == VisualizerShape.PARTICLE_BURST) {
                spawnParticleBurst(
                    cx = cx,
                    cy = cy,
                    count = 14,
                    maxDim = maxDim,
                    speedFactor = speedFactor,
                    intensity = max(frame.energy, 0.55f),
                    colors = safeColors
                )
            }
        }

        burstFlashEnergy = (burstFlashEnergy - dt * (2.6f + speedFactor * 0.8f)).coerceAtLeast(0f)

        // Advance shockwave rings
        val ringMaxRadius = maxDim * 0.82f
        for (ring in shockRings) {
            if (ring.alpha <= 0.01f) continue
            ring.radius += ring.speed * dt
            val progress = (ring.radius / ringMaxRadius).coerceIn(0f, 1f)
            ring.alpha = (1f - progress) * (1f - progress * 0.35f)
            if (progress >= 1f) {
                ring.alpha = 0f
            }
        }

        // Advance burst particles with smooth drag & trail tracking
        if (shape == VisualizerShape.PARTICLE_BURST) {
            val drag = (1f - dt * 1.18f).coerceIn(0.84f, 0.99f)
            for (p in particles) {
                if (p.life <= 0f) continue
                p.prevX = p.x
                p.prevY = p.y
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vx *= drag
                p.vy *= drag
                p.life -= dt
                if (p.life < 0f) p.life = 0f
            }
        }
    }

    private fun spawnShockRing(
        color: Color,
        maxDim: Float,
        speedFactor: Float,
        intensity: Float
    ) {
        val ring = shockRings[nextRingIndex]
        nextRingIndex = (nextRingIndex + 1) % shockRings.size
        ring.radius = maxDim * 0.06f
        ring.speed = maxDim * (0.48f + speedFactor * 0.28f + intensity * 0.25f)
        ring.alpha = 0.92f
        ring.strokeWidth = 6f + intensity * 12f
        ring.color = color
    }

    private fun spawnParticleBurst(
        cx: Float,
        cy: Float,
        count: Int,
        maxDim: Float,
        speedFactor: Float,
        intensity: Float,
        colors: List<Color>
    ) {
        val baseAngleOffset = rng.nextFloat() * (2f * PI.toFloat())
        val baseSpeed = maxDim * (0.34f + speedFactor * 0.24f + intensity * 0.36f)
        for (i in 0 until count) {
            val p = particles[nextParticleIndex]
            nextParticleIndex = (nextParticleIndex + 1) % particles.size

            val angle = baseAngleOffset + (i.toFloat() / count) * (2f * PI.toFloat()) + (rng.nextFloat() - 0.5f) * 0.28f
            val speed = baseSpeed * (0.42f + rng.nextFloat() * 0.88f)
            val spawnJitter = maxDim * 0.018f * rng.nextFloat()
            val sx = cx + cos(angle) * spawnJitter
            val sy = cy + sin(angle) * spawnJitter

            p.x = sx
            p.y = sy
            p.prevX = sx
            p.prevY = sy
            p.vx = cos(angle) * speed
            p.vy = sin(angle) * speed
            p.radius = 4.5f + rng.nextFloat() * (8.5f + intensity * 6f)
            p.maxLife = 0.75f + rng.nextFloat() * 0.85f
            p.life = p.maxLife
            p.color = colors[rng.nextInt(colors.size)]
        }
    }
}

fun DrawScope.drawVisualizerShape(
    shape: VisualizerShape,
    timeSec: Float,
    state: VisualizerShapeState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float,
    flashBoost: Float = 0f
) {
    if (size.width <= 1f || size.height <= 1f) return
    val safeColors = colors.ifEmpty { DEFAULT_SHAPE_COLORS }
    when (shape) {
        VisualizerShape.DEFAULT -> Unit
        VisualizerShape.CIRCLE_WAVE -> drawCircleWaveShape(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = safeColors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor,
            flashBoost = flashBoost
        )

        VisualizerShape.VERTICAL_BARS -> drawVerticalBarsShape(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = safeColors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor,
            flashBoost = flashBoost
        )

        VisualizerShape.PARTICLE_BURST -> drawParticleBurstShape(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = safeColors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor,
            flashBoost = flashBoost
        )

        VisualizerShape.MIRROR_WAVE -> drawMirrorWaveShape(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = safeColors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor,
            flashBoost = flashBoost
        )

        VisualizerShape.PRISM_RINGS -> drawPrismRingsShape(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = safeColors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor,
            flashBoost = flashBoost
        )
    }
}

private fun DrawScope.drawCircleWaveShape(
    timeSec: Float,
    state: VisualizerShapeState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float,
    flashBoost: Float
) {
    drawRect(color = Color.Black)

    val minDim = min(size.width, size.height)
    val pulse = max(max(frame.bass, frame.beatIntensity), max(state.burstFlashEnergy, flashBoost)).coerceIn(0f, 1f)
    val colorShift = timeSec * speedFactor * 0.42f
    val primary = resolveColorFromPalette(colors, colorShift, paletteConfig.useAllShades)
    val secondary = resolveColorFromPalette(colors, colorShift + max(1f, colors.size * 0.45f), paletteConfig.useAllShades)

    // Atmospheric radial backing wash
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.30f + pulse * 0.34f),
                secondary.copy(alpha = 0.14f + frame.mid * 0.14f),
                Color.Black
            ),
            center = center,
            radius = (minDim * (0.62f + pulse * 0.34f)).coerceAtLeast(1f)
        )
    )

    // Expanding harmonic beat shockwave rings
    for (ring in state.shockRings) {
        if (ring.alpha <= 0.02f) continue
        drawCircle(
            color = ring.color.copy(alpha = ring.alpha * 0.32f),
            radius = ring.radius,
            center = center,
            style = Stroke(width = ring.strokeWidth * 2.4f)
        )
        drawCircle(
            color = lerp(ring.color, Color.White, 0.45f).copy(alpha = ring.alpha * 0.85f),
            radius = ring.radius,
            center = center,
            style = Stroke(width = ring.strokeWidth * 0.7f)
        )
    }

    // Two layered polar audio-reactive circular waveforms (reusing scratch Paths)
    val pointCount = 72
    val baseRadiusOuter = minDim * (0.25f + pulse * 0.08f)
    val baseRadiusInner = minDim * (0.16f + frame.mid * 0.05f)
    val outerPath = state.scratchPathA.apply { reset() }
    val innerPath = state.scratchPathB.apply { reset() }
    val angleStep = (2.0 * PI / pointCount).toFloat()

    for (i in 0..pointCount) {
        val idx = i % pointCount
        val angle = idx * angleStep + timeSec * speedFactor * 0.35f
        val mirroredBandIdx = if (idx < pointCount / 2) {
            (idx * 24) / (pointCount / 2)
        } else {
            ((pointCount - idx) * 24) / (pointCount / 2)
        }.coerceIn(0, 23)
        val bandVal = state.smoothBands[mirroredBandIdx]
        val ripple = sin(angle * 6f - timeSec * speedFactor * 4.5f) * (0.018f + frame.high * 0.025f)
        val rOuter = baseRadiusOuter + minDim * (bandVal * 0.17f + ripple)
        val rInner = baseRadiusInner + minDim * (bandVal * 0.09f - ripple * 0.8f)

        val ox = center.x + cos(angle) * rOuter
        val oy = center.y + sin(angle) * rOuter
        val ix = center.x + cos(-angle * 1.2f) * rInner
        val iy = center.y + sin(-angle * 1.2f) * rInner

        if (i == 0) {
            outerPath.moveTo(ox, oy)
            innerPath.moveTo(ix, iy)
        } else {
            outerPath.lineTo(ox, oy)
            innerPath.lineTo(ix, iy)
        }
    }
    outerPath.close()
    innerPath.close()

    // Outer circular wave neon bloom + core
    drawPath(
        path = outerPath,
        color = primary.copy(alpha = 0.32f),
        style = Stroke(width = 22f + pulse * 14f, join = StrokeJoin.Round)
    )
    drawPath(
        path = outerPath,
        brush = Brush.sweepGradient(
            colors = listOf(primary, secondary, lerp(primary, Color.White, 0.35f), primary),
            center = center
        ),
        style = Stroke(width = 7f + pulse * 5f, join = StrokeJoin.Round)
    )
    drawPath(
        path = outerPath,
        color = Color.White.copy(alpha = 0.65f + pulse * 0.3f),
        style = Stroke(width = 2.4f, join = StrokeJoin.Round)
    )

    // Inner counter-rotating harmonic circle wave
    drawPath(
        path = innerPath,
        color = secondary.copy(alpha = 0.28f),
        style = Stroke(width = 14f, join = StrokeJoin.Round)
    )
    drawPath(
        path = innerPath,
        color = lerp(secondary, Color.White, 0.3f),
        style = Stroke(width = 4.2f, join = StrokeJoin.Round)
    )

    // Radial frequency ticks around the outer crest
    for (b in 0 until 24) {
        val angle = (b.toFloat() / 24f) * (2f * PI.toFloat()) + timeSec * speedFactor * 0.2f
        val level = state.smoothBands[b]
        val startR = baseRadiusOuter + minDim * 0.01f
        val endR = startR + minDim * (0.04f + level * 0.16f)
        val barColor = resolveColorFromPalette(colors, b * 0.35f + colorShift, paletteConfig.useAllShades)
        drawLine(
            color = barColor.copy(alpha = 0.88f),
            start = Offset(center.x + cos(angle) * startR, center.y + sin(angle) * startR),
            end = Offset(center.x + cos(angle) * endR, center.y + sin(angle) * endR),
            strokeWidth = 5f + level * 5f,
            cap = StrokeCap.Round
        )
    }

    // Center pulsing luminous orb
    val coreRadius = minDim * (0.07f + pulse * 0.05f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, primary, primary.copy(alpha = 0f)),
            center = center,
            radius = (coreRadius * 1.9f).coerceAtLeast(1f)
        ),
        radius = coreRadius * 1.9f,
        center = center
    )
}

private fun DrawScope.drawVerticalBarsShape(
    timeSec: Float,
    state: VisualizerShapeState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float,
    flashBoost: Float
) {
    drawRect(color = Color.Black)

    val pulse = max(max(frame.bass, frame.beatIntensity), max(state.burstFlashEnergy, flashBoost)).coerceIn(0f, 1f)
    val colorShift = timeSec * speedFactor * 0.45f
    val accent = resolveColorFromPalette(colors, colorShift, paletteConfig.useAllShades)

    // Subtle glowing horizon wash behind vertical equalizer bars
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Black,
                accent.copy(alpha = 0.18f + pulse * 0.24f),
                Color.Black
            )
        )
    )

    val barCount = 24
    val horizontalPad = size.width * 0.04f
    val usableWidth = size.width - horizontalPad * 2f
    val slotWidth = usableWidth / barCount
    val barWidth = (slotWidth * 0.66f).coerceAtLeast(4f)
    val maxHalfHeight = size.height * 0.40f
    val centerY = size.height * 0.5f

    for (i in 0 until barCount) {
        // Mirror low/high bands symmetrically from center outward for club equalizer balance
        val symIdx = abs(i - (barCount / 2)) * 2
        val bandIdx = symIdx.coerceIn(0, 23)
        val level = (state.smoothBands[bandIdx] * 0.85f + state.smoothBands[i] * 0.25f)
            .coerceIn(0.05f, 1f)
        val peak = max(level, state.barPeaks[bandIdx]).coerceIn(0.06f, 1f)

        val halfH = max(14f, level * maxHalfHeight)
        val peakOffset = max(18f, peak * maxHalfHeight)
        val left = horizontalPad + i * slotWidth + (slotWidth - barWidth) * 0.5f
        val barColor = resolveColorFromPalette(colors, i * 0.28f + colorShift, paletteConfig.useAllShades)
        val topColor = lerp(barColor, Color.White, 0.42f + pulse * 0.22f)

        // Soft outer neon halo behind each bar
        drawRoundRect(
            color = barColor.copy(alpha = 0.24f + pulse * 0.16f),
            topLeft = Offset(left - barWidth * 0.25f, centerY - halfH - 6f),
            size = Size(barWidth * 1.5f, halfH * 2f + 12f),
            cornerRadius = CornerRadius(barWidth, barWidth)
        )

        // Mirrored vertical neon bar body (rises both above & below center horizon)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(topColor, barColor, topColor),
                startY = centerY - halfH,
                endY = centerY + halfH
            ),
            topLeft = Offset(left, centerY - halfH),
            size = Size(barWidth, halfH * 2f),
            cornerRadius = CornerRadius(barWidth * 0.45f, barWidth * 0.45f)
        )

        // Crisp glowing peak-hold caps (top & bottom)
        val capHeight = max(5f, barWidth * 0.34f)
        drawRoundRect(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(left, centerY - peakOffset - capHeight - 4f),
            size = Size(barWidth, capHeight),
            cornerRadius = CornerRadius(capHeight, capHeight)
        )
        drawRoundRect(
            color = barColor.copy(alpha = 0.85f),
            topLeft = Offset(left, centerY + peakOffset + 4f),
            size = Size(barWidth, capHeight),
            cornerRadius = CornerRadius(capHeight, capHeight)
        )
    }

    // Center luminous horizon laser line
    drawLine(
        color = Color.White.copy(alpha = 0.35f + pulse * 0.55f),
        start = Offset(horizontalPad, centerY),
        end = Offset(size.width - horizontalPad, centerY),
        strokeWidth = 2.5f + pulse * 3f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawParticleBurstShape(
    timeSec: Float,
    state: VisualizerShapeState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float,
    flashBoost: Float
) {
    drawRect(color = Color.Black)

    val minDim = min(size.width, size.height)
    val pulse = max(max(frame.bass, frame.beatIntensity), max(state.burstFlashEnergy, flashBoost)).coerceIn(0f, 1f)
    val colorShift = timeSec * speedFactor * 0.5f
    val coreColor = resolveColorFromPalette(colors, colorShift, paletteConfig.useAllShades)
    val rimColor = resolveColorFromPalette(colors, colorShift + max(1f, colors.size * 0.5f), paletteConfig.useAllShades)

    // Supernova radial background glow
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                lerp(coreColor, Color.White, pulse * 0.4f).copy(alpha = 0.32f + pulse * 0.38f),
                rimColor.copy(alpha = 0.14f + frame.energy * 0.16f),
                Color.Black
            ),
            center = center,
            radius = (minDim * (0.48f + pulse * 0.42f)).coerceAtLeast(1f)
        )
    )

    // Expanding burst shockwave rings
    for (ring in state.shockRings) {
        if (ring.alpha <= 0.02f) continue
        drawCircle(
            color = ring.color.copy(alpha = ring.alpha * 0.35f),
            radius = ring.radius,
            center = center,
            style = Stroke(width = ring.strokeWidth * 2f)
        )
        drawCircle(
            color = Color.White.copy(alpha = ring.alpha * 0.7f),
            radius = ring.radius,
            center = center,
            style = Stroke(width = ring.strokeWidth * 0.45f)
        )
    }

    // Explosive velocity particles with glowing trails & white-hot cores (zero per-particle shaders)
    for (p in state.particles) {
        if (p.life <= 0f) continue
        val lifeRatio = (p.life / p.maxLife).coerceIn(0f, 1f)
        val curRadius = p.radius * (0.35f + lifeRatio * 0.85f)
        val pos = Offset(p.x, p.y)

        // Two-stage tapered luminous streak trail without allocating linearGradient shaders
        val dx = p.x - p.prevX
        val dy = p.y - p.prevY
        val tailFar = Offset(p.x - dx * 3.2f, p.y - dy * 3.2f)
        val tailMid = Offset(p.x - dx * 1.4f, p.y - dy * 1.4f)
        drawLine(
            color = p.color.copy(alpha = lifeRatio * 0.34f),
            start = pos,
            end = tailFar,
            strokeWidth = (curRadius * 1.15f).coerceAtLeast(2f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = p.color.copy(alpha = lifeRatio * 0.72f),
            start = pos,
            end = tailMid,
            strokeWidth = (curRadius * 0.85f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round
        )

        // Outer neon halo
        drawCircle(
            color = p.color.copy(alpha = lifeRatio * 0.34f),
            radius = curRadius * 2.15f,
            center = pos
        )
        // Bright colored body
        drawCircle(
            color = p.color.copy(alpha = lifeRatio * 0.95f),
            radius = curRadius,
            center = pos
        )
        // Crisp white star core
        drawCircle(
            color = Color.White.copy(alpha = lifeRatio * 0.9f),
            radius = curRadius * 0.42f,
            center = pos
        )
    }

    // Center supernova core orb & halo ring
    val coreR = minDim * (0.055f + pulse * 0.065f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, coreColor, Color.Transparent),
            center = center,
            radius = (coreR * 2.4f).coerceAtLeast(1f)
        ),
        radius = coreR * 2.4f,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.55f + pulse * 0.4f),
        radius = coreR * 1.2f,
        center = center,
        style = Stroke(width = 3.5f + pulse * 4f)
    )
}

private fun DrawScope.drawMirrorWaveShape(
    timeSec: Float,
    state: VisualizerShapeState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float,
    flashBoost: Float
) {
    drawRect(color = Color.Black)

    val pulse = max(max(frame.bass, frame.beatIntensity), max(state.burstFlashEnergy, flashBoost)).coerceIn(0f, 1f)
    val colorShift = timeSec * speedFactor * 0.4f
    val c1 = resolveColorFromPalette(colors, colorShift, paletteConfig.useAllShades)
    val c2 = resolveColorFromPalette(colors, colorShift + max(1f, colors.size * 0.45f), paletteConfig.useAllShades)

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Black,
                c1.copy(alpha = 0.16f + pulse * 0.24f),
                c2.copy(alpha = 0.16f + pulse * 0.24f),
                Color.Black
            )
        )
    )

    val samples = 48
    val centerY = size.height * 0.5f
    val maxAmp = size.height * (0.18f + pulse * 0.17f)
    val upperPath = state.scratchPathA.apply { reset() }
    val lowerPath = state.scratchPathB.apply { reset() }
    val fillPath = state.scratchPathC.apply { reset() }
    val dispCache = state.mirrorDispCache

    for (i in 0..samples) {
        val t = i.toFloat() / samples
        val x = t * size.width
        val bandIdx = (t * 23f).toInt().coerceIn(0, 23)
        val env = sin(t * PI.toFloat())
        val wave = sin(t * 14f - timeSec * speedFactor * 6.2f) * 0.45f +
            cos(t * 26f + timeSec * speedFactor * 3.8f) * 0.25f
        val disp = (state.smoothBands[bandIdx] * 0.72f + abs(wave) * 0.48f) * maxAmp * (0.25f + env * 0.85f)
        dispCache[i] = disp

        val uy = centerY - disp
        val ly = centerY + disp
        if (i == 0) {
            upperPath.moveTo(x, uy)
            lowerPath.moveTo(x, ly)
            fillPath.moveTo(x, uy)
        } else {
            upperPath.lineTo(x, uy)
            lowerPath.lineTo(x, ly)
            fillPath.lineTo(x, uy)
        }
    }
    for (i in samples downTo 0) {
        val x = (i.toFloat() / samples) * size.width
        fillPath.lineTo(x, centerY + dispCache[i])
    }
    fillPath.close()

    drawPath(
        path = fillPath,
        brush = Brush.horizontalGradient(
            colors = listOf(c1.copy(alpha = 0.26f), c2.copy(alpha = 0.34f), c1.copy(alpha = 0.26f))
        )
    )

    val ribbonBrush = Brush.horizontalGradient(listOf(c1, c2, lerp(c1, Color.White, 0.3f), c2))
    drawPath(path = upperPath, brush = ribbonBrush, style = Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round), alpha = 0.35f)
    drawPath(path = lowerPath, brush = ribbonBrush, style = Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round), alpha = 0.35f)
    drawPath(path = upperPath, brush = ribbonBrush, style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path = lowerPath, brush = ribbonBrush, style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path = upperPath, color = Color.White.copy(alpha = 0.8f), style = Stroke(width = 2f, cap = StrokeCap.Round))
    drawPath(path = lowerPath, color = Color.White.copy(alpha = 0.8f), style = Stroke(width = 2f, cap = StrokeCap.Round))
}

private fun DrawScope.drawPrismRingsShape(
    timeSec: Float,
    state: VisualizerShapeState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float,
    flashBoost: Float
) {
    drawRect(color = Color.Black)

    val minDim = min(size.width, size.height)
    val pulse = max(max(frame.bass, frame.beatIntensity), max(state.burstFlashEnergy, flashBoost)).coerceIn(0f, 1f)
    val colorShift = timeSec * speedFactor * 0.48f
    val bgColor = resolveColorFromPalette(colors, colorShift, paletteConfig.useAllShades)

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                bgColor.copy(alpha = 0.26f + pulse * 0.3f),
                Color.Black
            ),
            center = center,
            radius = (minDim * (0.55f + pulse * 0.35f)).coerceAtLeast(1f)
        )
    )

    val ringCount = 7
    val sides = 6
    val poly = state.scratchPathA
    val vxCache = state.prismXCache
    val vyCache = state.prismYCache

    for (layer in 0 until ringCount) {
        val frac = (layer + 1).toFloat() / ringCount
        val bandVal = state.smoothBands[(layer * 3).coerceIn(0, 23)]
        val radius = minDim * (0.09f + frac * 0.42f + bandVal * 0.08f + pulse * 0.04f)
        val dir = if (layer % 2 == 0) 1f else -1f
        val rot = timeSec * speedFactor * (0.35f + layer * 0.12f) * dir
        val col = resolveColorFromPalette(colors, colorShift + layer * 0.7f, paletteConfig.useAllShades)

        poly.reset()
        for (s in 0 until sides) {
            val angle = rot + (s.toFloat() / sides) * (2f * PI.toFloat())
            val vx = center.x + cos(angle) * radius
            val vy = center.y + sin(angle) * radius
            vxCache[s] = vx
            vyCache[s] = vy
            if (s == 0) poly.moveTo(vx, vy) else poly.lineTo(vx, vy)
        }
        poly.close()

        drawPath(
            path = poly,
            color = col.copy(alpha = 0.24f + bandVal * 0.24f),
            style = Stroke(width = 16f + pulse * 8f, join = StrokeJoin.Round)
        )
        drawPath(
            path = poly,
            color = lerp(col, Color.White, 0.28f),
            style = Stroke(width = 4.2f + bandVal * 3f, join = StrokeJoin.Round)
        )

        // Glowing vertex nodes (reusing cached vertex positions)
        val nodeR = 3.5f + bandVal * 4.5f
        val nodeColor = Color.White.copy(alpha = 0.65f + pulse * 0.35f)
        for (s in 0 until sides) {
            drawCircle(
                color = nodeColor,
                radius = nodeR,
                center = Offset(vxCache[s], vyCache[s])
            )
        }
    }
}
