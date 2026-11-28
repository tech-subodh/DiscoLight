package com.example.ui.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.data.AudioAnalysisFrame
import com.example.data.ColorPaletteConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private val fxScratchPath = Path()
private val FALLBACK_TUNNEL_COLORS = listOf(
    Color(0xFFFF1744),
    Color(0xFFFF6D00),
    Color(0xFFFFEA00),
    Color(0xFF00F0FF),
    Color(0xFFFF00AA)
)

class SpecialFxState {
    private val rng = Random(42)

    // 3D Starfield
    val starCount = 200
    val starX = FloatArray(starCount)
    val starY = FloatArray(starCount)
    val starZ = FloatArray(starCount)
    val starColorIdx = FloatArray(starCount)

    // Preallocated disco ball glint slots (zero per-frame list/Pair allocations)
    val sparkleX = FloatArray(10)
    val sparkleY = FloatArray(10)
    val sparkleColor = Array(10) { Color.White }

    // Fireworks particles & shockwave rings
    data class FireworkParticle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var life: Float,
        var maxLife: Float,
        var color: Color,
        var size: Float
    )

    data class ShockwaveRing(
        var x: Float,
        var y: Float,
        var radius: Float,
        var maxRadius: Float,
        var color: Color,
        var alpha: Float
    )

    val particles = mutableListOf<FireworkParticle>()
    val rings = mutableListOf<ShockwaveRing>()
    var lastFireworkBeat: Long = -1L

    // Disco ball concentric rings
    data class DiscoRing(
        var radius: Float,
        var alpha: Float,
        var color: Color
    )

    val discoRings = mutableListOf<DiscoRing>()
    var lastDiscoBeat: Long = -1L

    init {
        for (i in 0 until starCount) {
            starX[i] = rng.nextFloat() * 2f - 1f
            starY[i] = rng.nextFloat() * 2f - 1f
            starZ[i] = rng.nextFloat().coerceIn(0.05f, 1f)
            starColorIdx[i] = rng.nextFloat() * 12f
        }
    }

    fun updateStarfield(dt: Float, speedFactor: Float, bass: Float) {
        val velocity = (0.55f + speedFactor * 0.75f + bass * 2.1f) * dt
        for (i in 0 until starCount) {
            starZ[i] -= velocity
            if (starZ[i] <= 0.02f) {
                starZ[i] = 1f
                starX[i] = rng.nextFloat() * 2f - 1f
                starY[i] = rng.nextFloat() * 2f - 1f
            }
        }
    }

    fun updateDiscoRings(
        dt: Float,
        maxRadius: Float,
        frame: AudioAnalysisFrame,
        colors: List<Color>,
        monochrome: Boolean
    ) {
        if (frame.isBeat && frame.beatCount != lastDiscoBeat) {
            lastDiscoBeat = frame.beatCount
            val ringColor = if (monochrome) {
                if (frame.beatCount % 2L == 0L) Color.White else Color(0xFFB8E2FF)
            } else {
                resolveColorFromPalette(colors, frame.beatCount.toFloat(), true)
            }
            discoRings.add(DiscoRing(radius = maxRadius * 0.14f, alpha = 0.95f, color = ringColor))
            if (discoRings.size > 12) discoRings.removeAt(0)
        }
        val iter = discoRings.iterator()
        while (iter.hasNext()) {
            val r = iter.next()
            r.radius += maxRadius * 0.75f * dt * (1f + frame.bass * 0.6f)
            r.alpha -= dt * 0.85f
            if (r.alpha <= 0.02f || r.radius > maxRadius * 1.3f) {
                iter.remove()
            }
        }
    }

    fun updateFireworks(
        dt: Float,
        width: Float,
        height: Float,
        frame: AudioAnalysisFrame,
        colors: List<Color>,
        paletteConfig: ColorPaletteConfig
    ) {
        if (width <= 1f || height <= 1f) return
        if (frame.isBeat && frame.beatCount != lastFireworkBeat) {
            lastFireworkBeat = frame.beatCount
            val cx = width * (0.18f + rng.nextFloat() * 0.64f)
            val cy = height * (0.16f + rng.nextFloat() * 0.56f)
            val mainColor = resolveColorFromPalette(colors, frame.beatCount.toFloat(), paletteConfig.useAllShades)
            val secondColor = resolveColorFromPalette(colors, frame.beatCount + 1.5f, paletteConfig.useAllShades)

            rings.add(
                ShockwaveRing(
                    x = cx,
                    y = cy,
                    radius = 12f,
                    maxRadius = minOf(width, height) * (0.34f + frame.beatIntensity * 0.26f),
                    color = mainColor,
                    alpha = 1f
                )
            )

            val burstCount = 46
            for (k in 0 until burstCount) {
                val angle = (k.toFloat() / burstCount) * 2f * PI.toFloat() + rng.nextFloat() * 0.18f
                val spd = (180f + rng.nextFloat() * 440f) * (0.75f + frame.beatIntensity * 0.6f)
                val pColor = if (k % 3 == 0) Color.White else if (k % 2 == 0) mainColor else secondColor
                particles.add(
                    FireworkParticle(
                        x = cx,
                        y = cy,
                        vx = cos(angle) * spd,
                        vy = sin(angle) * spd,
                        life = 1f,
                        maxLife = 0.75f + rng.nextFloat() * 0.55f,
                        color = pColor,
                        size = 4f + rng.nextFloat() * 5.5f
                    )
                )
            }
            if (particles.size > 360) {
                particles.subList(0, particles.size - 360).clear()
            }
        }

        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vx *= 0.97f
            p.vy = p.vy * 0.97f + 220f * dt // gravity arc
            p.life -= dt / p.maxLife
            if (p.life <= 0f) pIter.remove()
        }

        val rIter = rings.iterator()
        while (rIter.hasNext()) {
            val ring = rIter.next()
            ring.radius += ring.maxRadius * 1.9f * dt
            ring.alpha = (1f - ring.radius / ring.maxRadius).coerceIn(0f, 1f)
            if (ring.alpha <= 0.02f) rIter.remove()
        }
    }
}

fun DrawScope.drawStarfieldFx(
    state: SpecialFxState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig
) {
    if (size.width <= 1f || size.height <= 1f) return
    drawRect(color = Color(0xFF020208))

    // Warp center glow on bass hit
    val coreColor = resolveColorFromPalette(colors, frame.beatCount.toFloat(), paletteConfig.useAllShades)
    val coreRadius = (size.minDimension * (0.25f + frame.bass * 0.3f)).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(coreColor.copy(alpha = 0.35f * frame.bass), Color.Transparent),
            center = center,
            radius = coreRadius
        ),
        radius = (size.minDimension * 0.55f).coerceAtLeast(1f),
        center = center
    )

    val halfW = size.width / 2f
    val halfH = size.height / 2f
    val scale = size.maxDimension * 0.65f

    for (i in 0 until state.starCount) {
        val z = state.starZ[i].coerceAtLeast(0.02f)
        val prevZ = (z + 0.06f + frame.bass * 0.08f).coerceAtMost(1f)
        val sx = halfW + (state.starX[i] / z) * scale
        val sy = halfH + (state.starY[i] / z) * scale
        val px = halfW + (state.starX[i] / prevZ) * scale
        val py = halfH + (state.starY[i] / prevZ) * scale

        if (sx < -40f || sx > size.width + 40f || sy < -40f || sy > size.height + 40f) continue

        val depthAlpha = (1f - z).coerceIn(0.15f, 1f)
        val starCol = lerp(
            resolveColorFromPalette(colors, state.starColorIdx[i] + frame.beatCount * 0.3f, paletteConfig.useAllShades),
            Color.White,
            0.55f
        )
        val strokeW = (1.5f + (1f - z) * (5.5f + frame.bass * 4f))

        drawLine(
            color = starCol.copy(alpha = depthAlpha),
            start = Offset(px, py),
            end = Offset(sx, sy),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color.White.copy(alpha = depthAlpha),
            radius = strokeW * 0.62f,
            center = Offset(sx, sy)
        )
    }
}

fun DrawScope.drawFractalTunnelFx(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    drawRect(color = Color(0xFF040208))

    val layers = 18
    val sides = 6
    val maxR = hypot(size.width, size.height) * 0.72f
    val tunnelColors = if (colors.size >= 3) colors else FALLBACK_TUNNEL_COLORS

    val pullSpeed = timeSec * (1.25f * speedFactor + frame.bass * 0.45f)

    for (i in 0 until layers) {
        // Pull inward: depth decreases from 1 -> 0
        val rawT = 1f - ((i.toFloat() / layers + pullSpeed) % 1f)
        val perspective = rawT * rawT
        val radius = maxR * perspective
        if (radius < 6f) continue

        val rot = timeSec * 1.15f * speedFactor + (1f - rawT) * 2.4f + frame.beatCount * 0.12f
        val layerColor = resolveColorFromPalette(
            tunnelColors,
            i.toFloat() * 0.6f + frame.beatCount * 0.4f,
            paletteConfig.useAllShades
        )

        fxScratchPath.reset()
        for (s in 0 until sides) {
            val angle = rot + s * (2f * PI.toFloat() / sides)
            val vx = center.x + cos(angle) * radius
            val vy = center.y + sin(angle) * radius
            if (s == 0) fxScratchPath.moveTo(vx, vy) else fxScratchPath.lineTo(vx, vy)
        }
        fxScratchPath.close()

        val alpha = (0.25f + rawT * 0.75f).coerceIn(0f, 1f)
        val strokeW = (2f + rawT * (9f + frame.bass * 7f))

        // Glow stroke
        drawPath(
            path = fxScratchPath,
            color = layerColor.copy(alpha = alpha * 0.45f),
            style = Stroke(width = strokeW * 2.4f)
        )
        // Sharp neon core wireframe
        drawPath(
            path = fxScratchPath,
            color = lerp(layerColor, Color.White, frame.beatIntensity * 0.35f).copy(alpha = alpha),
            style = Stroke(width = strokeW)
        )
    }

    // Radial perspective struts
    for (s in 0 until sides) {
        val angle = timeSec * 1.15f * speedFactor + s * (2f * PI.toFloat() / sides)
        val strutColor = resolveColorFromPalette(tunnelColors, s.toFloat(), paletteConfig.useAllShades)
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, strutColor.copy(alpha = 0.75f), Color.White),
                start = center,
                end = Offset(center.x + cos(angle) * maxR, center.y + sin(angle) * maxR)
            ),
            start = center,
            end = Offset(center.x + cos(angle) * maxR, center.y + sin(angle) * maxR),
            strokeWidth = 3f + frame.bass * 3f
        )
    }
}

fun DrawScope.drawDiscoBallFx(
    timeSec: Float,
    state: SpecialFxState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    monochrome: Boolean,
    speedFactor: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    drawRect(color = Color(0xFF03030A))

    val ballRadius = (size.minDimension * 0.25f).coerceAtLeast(1f)
    val ballCenter = Offset(size.width * 0.5f, size.height * 0.40f)

    // 1. Glowing concentric beat rings radiating behind the disco ball
    state.discoRings.forEach { ring ->
        drawCircle(
            color = ring.color.copy(alpha = ring.alpha * 0.35f),
            radius = ring.radius,
            center = ballCenter,
            style = Stroke(width = 22f)
        )
        drawCircle(
            color = lerp(ring.color, Color.White, 0.4f).copy(alpha = ring.alpha),
            radius = ring.radius,
            center = ballCenter,
            style = Stroke(width = 6f)
        )
    }

    // 2. Ambient halo behind mirror ball
    val haloColor = if (monochrome) Color(0xFFD8ECFF)
    else resolveColorFromPalette(colors, frame.beatCount.toFloat() + timeSec * 0.5f, true)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                haloColor.copy(alpha = 0.48f + frame.bass * 0.35f),
                haloColor.copy(alpha = 0.12f),
                Color.Transparent
            ),
            center = ballCenter,
            radius = ballRadius * (1.75f + frame.bass * 0.45f)
        ),
        radius = ballRadius * 2.2f,
        center = ballCenter
    )

    // 3. Hanging metal string / rod from top of screen
    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF667085), Color.White, Color(0xFFB0BEC5)),
            startY = 0f,
            endY = ballCenter.y - ballRadius
        ),
        start = Offset(ballCenter.x, 0f),
        end = Offset(ballCenter.x, ballCenter.y - ballRadius + 4f),
        strokeWidth = 5.5f
    )
    // Top cap ring on ball
    drawCircle(
        color = Color(0xFFE0E6F0),
        radius = 10f,
        center = Offset(ballCenter.x, ballCenter.y - ballRadius + 2f)
    )

    // 4. 3D Shaded Sphere Base
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF3A3D52), Color(0xFF151726), Color(0xFF06060E)),
            center = Offset(ballCenter.x - ballRadius * 0.3f, ballCenter.y - ballRadius * 0.3f),
            radius = ballRadius * 1.25f
        ),
        radius = ballRadius,
        center = ballCenter
    )

    // 5. Rotating 3D Faceted Mirror Tiles on sphere surface
    val latBands = 11
    val lonSegments = 18
    val spinLon = timeSec * 1.35f * speedFactor
    var sparkleCount = 0

    for (lat in 0 until latBands) {
        val phi1 = -PI / 2.0 + lat * (PI / latBands)
        val phi2 = -PI / 2.0 + (lat + 1) * (PI / latBands)
        val phiMid = (phi1 + phi2) * 0.5
        val rBand = cos(phiMid).toFloat()

        for (lon in 0 until lonSegments) {
            val theta = lon * (2.0 * PI / lonSegments) + spinLon
            val zNorm = (cos(theta) * rBand).toFloat()
            if (zNorm <= -0.05f) continue // back hemisphere hidden

            val xNorm = (sin(theta) * rBand).toFloat()
            val yNorm = sin(phiMid).toFloat()

            val px = ballCenter.x + xNorm * ballRadius
            val py = ballCenter.y + yNorm * ballRadius

            // Specular highlight direction (top-left light source + dynamic beat glint)
            val lightDot = max(0f, xNorm * -0.45f + yNorm * -0.52f + zNorm * 0.72f)
            val facetShimmer = 0.5f + 0.5f * sin((lat * 7 + lon * 13 + timeSec * 6f).toDouble()).toFloat()
            val brightness = (0.28f + lightDot * 0.72f + facetShimmer * frame.beatIntensity * 0.45f).coerceIn(0.18f, 1f)

            val tileW = (ballRadius * 2f * PI.toFloat() / lonSegments) * max(0.25f, zNorm) * rBand * 0.86f
            val tileH = (ballRadius * PI.toFloat() / latBands) * 0.84f

            val baseFacetColor = if (monochrome) {
                lerp(Color(0xFF4F5A6E), Color.White, brightness)
            } else {
                val c = resolveColorFromPalette(colors, (lat * 3 + lon + frame.beatCount).toFloat(), true)
                lerp(c, Color.White, (brightness * 0.65f).coerceIn(0f, 0.85f))
            }

            drawRect(
                color = baseFacetColor.copy(alpha = (0.55f + zNorm * 0.45f).coerceIn(0f, 1f)),
                topLeft = Offset(px - tileW / 2f, py - tileH / 2f),
                size = Size(tileW.coerceAtLeast(2f), tileH.coerceAtLeast(2f))
            )

            // Collect brightest mirror glints into preallocated slots (zero heap allocation)
            if (sparkleCount < state.sparkleX.size && brightness > 0.86f && zNorm > 0.45f && ((lat + lon) % 3 == 0)) {
                state.sparkleX[sparkleCount] = px
                state.sparkleY[sparkleCount] = py
                state.sparkleColor[sparkleCount] = baseFacetColor
                sparkleCount++
            }
        }
    }

    // 6. Crisp Rim Light around sphere
    drawCircle(
        color = Color.White.copy(alpha = 0.35f + frame.beatIntensity * 0.4f),
        radius = ballRadius,
        center = ballCenter,
        style = Stroke(width = 3f)
    )

    // 7. Sparkling Light Flares across mirror tiles on beats (layered circles, zero shaders)
    val flareScale = 12f + frame.beatIntensity * 28f + frame.bass * 16f
    for (s in 0 until sparkleCount) {
        val sx = state.sparkleX[s]
        val sy = state.sparkleY[s]
        val col = state.sparkleColor[s]
        val pos = Offset(sx, sy)
        drawCircle(
            color = col.copy(alpha = 0.30f),
            radius = flareScale,
            center = pos
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = flareScale * 0.34f,
            center = pos
        )
        drawLine(
            color = Color.White,
            start = Offset(sx - flareScale, sy),
            end = Offset(sx + flareScale, sy),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(sx, sy - flareScale),
            end = Offset(sx, sy + flareScale),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
    }
}

fun DrawScope.drawLasersFx(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    drawRect(color = Color(0xFF020207))

    // Background glowing circular beat pulses
    for (p in 0 until 3) {
        val phase = ((timeSec * 0.9f * speedFactor + p * 0.33f) % 1f)
        val c = resolveColorFromPalette(colors, frame.beatCount.toFloat() + p, paletteConfig.useAllShades)
        val rad = size.minDimension * (0.12f + phase * 0.72f)
        drawCircle(
            color = c.copy(alpha = (1f - phase) * (0.32f + frame.bass * 0.48f)),
            radius = rad,
            center = Offset(size.width * 0.5f, size.height * 0.48f),
            style = Stroke(width = 14f * (1f - phase) + 3f)
        )
    }

    // Two top concert laser emitters sweeping across the entire viewport
    val beamsPerEmitter = 6
    val beamLen = hypot(size.width, size.height) * 1.15f

    for (eIdx in 0..1) {
        val origin = Offset(size.width * (if (eIdx == 0) 0.22f else 0.78f), size.height * 0.04f)
        val sweep = sin(timeSec * (2.2f + eIdx * 0.45f) * speedFactor) * 0.58f
        val baseAngle = (PI / 2.0).toFloat() + (if (eIdx == 0) 0.16f else -0.16f) + sweep

        for (b in 0 until beamsPerEmitter) {
            val spreadOffset = (b - (beamsPerEmitter - 1) / 2f) * (0.17f + frame.mid * 0.09f)
            val angle = baseAngle + spreadOffset
            val end = Offset(
                origin.x + cos(angle) * beamLen,
                origin.y + sin(angle) * beamLen
            )
            val col = resolveColorFromPalette(
                colors,
                (b + eIdx * 3 + frame.beatCount).toFloat(),
                paletteConfig.useAllShades
            )
            val beamWidth = 4f + frame.bass * 7f

            // Outer volumetric laser haze
            drawLine(
                color = col.copy(alpha = 0.28f + frame.beatIntensity * 0.28f),
                start = origin,
                end = end,
                strokeWidth = beamWidth * 4.5f,
                cap = StrokeCap.Round
            )
            // Intense inner neon beam
            drawLine(
                color = col.copy(alpha = 0.92f),
                start = origin,
                end = end,
                strokeWidth = beamWidth * 1.6f,
                cap = StrokeCap.Round
            )
            // White-hot laser core
            drawLine(
                color = Color.White.copy(alpha = 0.95f),
                start = origin,
                end = end,
                strokeWidth = beamWidth * 0.55f,
                cap = StrokeCap.Round
            )
        }

        // Emitter lens flare
        val flareR = (36f + frame.bass * 24f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color(0xFF00F0FF).copy(alpha = 0.8f), Color.Transparent),
                center = origin,
                radius = flareR
            ),
            radius = flareR,
            center = origin
        )
    }
}

fun DrawScope.drawFireworksFx(
    state: SpecialFxState,
    frame: AudioAnalysisFrame
) {
    if (size.width <= 1f || size.height <= 1f) return
    drawRect(color = Color(0xFF020208))

    // Expanding shockwave rings
    state.rings.forEach { ring ->
        drawCircle(
            color = ring.color.copy(alpha = ring.alpha * 0.35f),
            radius = ring.radius,
            center = Offset(ring.x, ring.y),
            style = Stroke(width = 16f * ring.alpha + 2f)
        )
        drawCircle(
            color = lerp(ring.color, Color.White, 0.5f).copy(alpha = ring.alpha),
            radius = ring.radius,
            center = Offset(ring.x, ring.y),
            style = Stroke(width = 4.5f)
        )
    }

    // Neon explosion particles with glowing comet tails
    state.particles.forEach { p ->
        val alpha = p.life.coerceIn(0f, 1f)
        val tail = Offset(p.x - p.vx * 0.032f, p.y - p.vy * 0.032f)
        drawLine(
            color = p.color.copy(alpha = alpha * 0.72f),
            start = tail,
            end = Offset(p.x, p.y),
            strokeWidth = p.size * alpha,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = (p.size * 0.65f * alpha).coerceAtLeast(1.5f),
            center = Offset(p.x, p.y)
        )
    }

    // Subtle beat flash glow
    if (frame.beatIntensity > 0.75f) {
        drawRect(color = Color.White.copy(alpha = (frame.beatIntensity - 0.75f) * 0.45f))
    }
}
