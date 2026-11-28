package com.example.ui.canvas

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import com.example.data.AudioAnalysisFrame
import com.example.data.ColorPaletteConfig
import com.example.data.PartyLightScene
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class ConfettiPiece(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var width: Float,
    var height: Float,
    var angleDeg: Float,
    var spinSpeed: Float,
    var color: Color,
    var life: Float
)

class PartyOrb(
    var xFrac: Float,
    var yFrac: Float,
    var radiusFrac: Float,
    var riseSpeed: Float,
    var swayPhase: Float,
    var colorIndex: Int
)

private val CRYSTAL_RING_COUNTS = intArrayOf(10, 14, 18)
private val CRYSTAL_RING_DIST = floatArrayOf(0.28f, 0.54f, 0.80f)
private val CRYSTAL_RING_SPEED = floatArrayOf(1.0f, -0.78f, 0.62f)
private val FALLBACK_BULB_COLORS = listOf(
    Color(0xFFFF1E8E),
    Color(0xFF00F0FF),
    Color(0xFFFFEA00),
    Color(0xFFFF1E8E)
)

class PartyLightState {
    var spinAngleDeg: Float = 0f
        private set
    var beatStep: Long = 0L
        private set
    var flashEnergy: Float = 0f
        private set

    val confetti: MutableList<ConfettiPiece> = mutableListOf()
    val orbs: List<PartyOrb>
    val scratchPath: Path = Path()

    private var lastBeatCount: Long = -1L
    private var autoBeatAcc: Float = 0f
    private val rng = Random.Default

    init {
        orbs = List(16) { idx ->
            PartyOrb(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radiusFrac = 0.055f + rng.nextFloat() * 0.085f,
                riseSpeed = 0.08f + rng.nextFloat() * 0.14f,
                swayPhase = rng.nextFloat() * 2f * PI.toFloat(),
                colorIndex = idx
            )
        }
    }

    fun update(
        dt: Float,
        scene: PartyLightScene,
        width: Float,
        height: Float,
        frame: AudioAnalysisFrame,
        colors: List<Color>,
        speedFactor: Float
    ) {
        val spinRate = 55f + speedFactor * 85f + frame.bass * 130f + frame.beatIntensity * 90f
        spinAngleDeg = (spinAngleDeg + dt * spinRate) % 360f

        autoBeatAcc += dt * (1.35f + speedFactor * 1.15f)
        val beatTriggered = frame.isBeat && frame.beatCount != lastBeatCount
        val autoTriggered = autoBeatAcc >= 1f

        if (beatTriggered) {
            lastBeatCount = frame.beatCount
            autoBeatAcc = 0f
        } else if (autoTriggered) {
            autoBeatAcc -= 1f
        }

        if (beatTriggered || autoTriggered) {
            beatStep++
            flashEnergy = if (beatTriggered) 1f else max(flashEnergy, 0.78f)
            if (scene == PartyLightScene.CONFETTI_POP && width > 10f && height > 10f) {
                spawnConfettiBurst(width, height, colors, count = if (beatTriggered) 26 else 16)
            }
        } else {
            flashEnergy = (flashEnergy - dt * (2.5f + speedFactor * 1.3f)).coerceAtLeast(0f)
        }

        if (scene == PartyLightScene.CONFETTI_POP) {
            if (confetti.size < 22 && width > 10f && height > 10f) {
                spawnConfettiBurst(width, height, colors, count = 18)
            }
            val gravity = height * 0.36f
            val iter = confetti.iterator()
            while (iter.hasNext()) {
                val p = iter.next()
                p.vy += gravity * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.angleDeg = (p.angleDeg + p.spinSpeed * dt) % 360f
                p.life -= dt * 0.42f
                if (p.life <= 0f || p.y > height + 80f) {
                    iter.remove()
                }
            }
        }

        if (scene == PartyLightScene.GLOW_BALLOONS) {
            val boost = 1f + frame.bass * 1.35f + speedFactor * 0.55f
            orbs.forEach { orb ->
                orb.yFrac -= dt * orb.riseSpeed * boost
                if (orb.yFrac < -0.18f) {
                    orb.yFrac = 1.16f
                    orb.xFrac = 0.08f + rng.nextFloat() * 0.84f
                }
            }
        }
    }

    private fun spawnConfettiBurst(width: Float, height: Float, colors: List<Color>, count: Int) {
        if (confetti.size > 150) return
        val originX = width * (0.18f + rng.nextFloat() * 0.64f)
        val originY = height * (0.16f + rng.nextFloat() * 0.46f)
        val minDim = min(width, height)
        for (i in 0 until count) {
            val angle = rng.nextFloat() * 2f * PI.toFloat()
            val speed = minDim * (0.28f + rng.nextFloat() * 0.68f)
            val color = if (colors.isNotEmpty()) colors[rng.nextInt(colors.size)] else Color(0xFFFFEA00)
            confetti.add(
                ConfettiPiece(
                    x = originX,
                    y = originY,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - minDim * 0.22f,
                    width = 14f + rng.nextFloat() * 18f,
                    height = 8f + rng.nextFloat() * 10f,
                    angleDeg = rng.nextFloat() * 360f,
                    spinSpeed = (if (rng.nextBoolean()) 1f else -1f) * (140f + rng.nextFloat() * 280f),
                    color = color,
                    life = 1f
                )
            )
        }
    }
}

fun DrawScope.drawPartyLightMode(
    timeSec: Float,
    scene: PartyLightScene,
    state: PartyLightState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    when (scene) {
        PartyLightScene.CRYSTAL_BULB -> drawCrystalBulbScene(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = colors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor
        )

        PartyLightScene.CONFETTI_POP -> drawConfettiPopScene(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = colors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor
        )

        PartyLightScene.STRING_LIGHTS -> drawStringLightsScene(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = colors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor
        )

        PartyLightScene.GLOW_BALLOONS -> drawGlowBalloonsScene(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = colors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor
        )
    }
}

private fun DrawScope.drawCrystalBulbScene(
    timeSec: Float,
    state: PartyLightState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    val pulse = max(state.flashEnergy, max(frame.beatIntensity, frame.bass)).coerceIn(0f, 1f)
    val c1 = resolveColorFromPalette(colors, state.beatStep.toFloat(), paletteConfig.useAllShades)
    val c2 = resolveColorFromPalette(colors, state.beatStep.toFloat() + 2f, paletteConfig.useAllShades)
    val c3 = resolveColorFromPalette(colors, state.beatStep.toFloat() + 4f, paletteConfig.useAllShades)

    // Vivid festive party room color wash
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                c1.copy(alpha = 0.55f + pulse * 0.35f),
                c2.copy(alpha = 0.30f + frame.mid * 0.25f),
                Color(0xFF06030F)
            ),
            center = center,
            radius = (size.maxDimension * 0.85f).coerceAtLeast(1f)
        )
    )

    val maxDiag = (hypot(size.width, size.height) * 0.62f).coerceAtLeast(1f)
    val rotRad = state.spinAngleDeg * (PI.toFloat() / 180f)
    val scratch = state.scratchPath

    // Sweeping prism rays cast from crystal party bulb (reusing single scratch Path)
    val rayCount = 12
    for (r in 0 until rayCount) {
        val a = rotRad + r * (2f * PI.toFloat() / rayCount)
        val band = frame.bands[(r * 2) % frame.bands.size]
        val spread = 0.055f + band * 0.055f
        val rayColor = resolveColorFromPalette(colors, r.toFloat() + state.beatStep * 0.5f, paletteConfig.useAllShades)
        val p1x = center.x + cos(a - spread) * maxDiag
        val p1y = center.y + sin(a - spread) * maxDiag
        val p2x = center.x + cos(a + spread) * maxDiag
        val p2y = center.y + sin(a + spread) * maxDiag

        scratch.reset()
        scratch.moveTo(center.x, center.y)
        scratch.lineTo(p1x, p1y)
        scratch.lineTo(p2x, p2y)
        scratch.close()

        drawPath(
            path = scratch,
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.72f),
                    rayColor.copy(alpha = 0.58f + pulse * 0.25f),
                    Color.Transparent
                ),
                center = center,
                radius = maxDiag
            )
        )
    }

    // 3 concentric orbits of rotating RGB crystal bulb light spots (layered bloom circles + reused diamond Path)
    for (ringIdx in CRYSTAL_RING_COUNTS.indices) {
        val dotCount = CRYSTAL_RING_COUNTS[ringIdx]
        val distFrac = CRYSTAL_RING_DIST[ringIdx]
        val dirSpeed = CRYSTAL_RING_SPEED[ringIdx]
        val orbitR = maxDiag * distFrac * (0.94f + pulse * 0.14f)
        for (i in 0 until dotCount) {
            val angle = rotRad * dirSpeed + i * (2f * PI.toFloat() / dotCount) + ringIdx * 0.4f
            val wobble = sin(timeSec * 2.5f * speedFactor + i * 1.1f) * size.minDimension * 0.03f
            val px = center.x + cos(angle) * (orbitR + wobble)
            val py = center.y + sin(angle) * (orbitR + wobble)
            val spotCenter = Offset(px, py)
            val spotColor = resolveColorFromPalette(
                colors,
                (i + ringIdx * 2).toFloat() + state.beatStep.toFloat(),
                paletteConfig.useAllShades
            )
            val bandEnergy = frame.bands[(i + ringIdx * 5) % frame.bands.size]
            val spotR = size.minDimension * (0.042f + bandEnergy * 0.048f + pulse * 0.025f)

            // Concentric neon bloom halos (zero per-spot shader allocations)
            drawCircle(
                color = spotColor.copy(alpha = 0.20f),
                radius = spotR * 1.85f,
                center = spotCenter
            )
            drawCircle(
                color = spotColor.copy(alpha = 0.56f),
                radius = spotR * 1.12f,
                center = spotCenter
            )

            // Faceted crystal diamond core
            val d = spotR * 0.62f
            scratch.reset()
            scratch.moveTo(px, py - d)
            scratch.lineTo(px + d * 0.82f, py)
            scratch.lineTo(px, py + d)
            scratch.lineTo(px - d * 0.82f, py)
            scratch.close()
            drawPath(path = scratch, color = lerp(spotColor, Color.White, 0.68f))
        }
    }

    // Center crystal LED bulb dome
    val bulbR = (size.minDimension * (0.14f + pulse * 0.04f)).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, c3, c1.copy(alpha = 0.7f), Color.Transparent),
            center = center,
            radius = bulbR * 2.1f
        ),
        radius = bulbR * 2.1f,
        center = center
    )
    rotate(degrees = state.spinAngleDeg * 1.3f, pivot = center) {
        drawCircle(
            brush = Brush.sweepGradient(
                colors = if (colors.size >= 3) colors + colors.first() else FALLBACK_BULB_COLORS,
                center = center
            ),
            radius = bulbR,
            center = center
        )
        // Crystal dome facet grid
        val facetCount = 6
        for (f in 0 until facetCount) {
            val a = f * (PI.toFloat() / facetCount)
            drawLine(
                color = Color.White.copy(alpha = 0.75f),
                start = Offset(center.x - cos(a) * bulbR, center.y - sin(a) * bulbR),
                end = Offset(center.x + cos(a) * bulbR, center.y + sin(a) * bulbR),
                strokeWidth = 3f
            )
        }
    }
    drawCircle(
        color = Color.White,
        radius = bulbR * 0.34f,
        center = center
    )
}

private fun DrawScope.drawConfettiPopScene(
    timeSec: Float,
    state: PartyLightState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    val pulse = max(state.flashEnergy, max(frame.beatIntensity, frame.bass)).coerceIn(0f, 1f)
    val c1 = resolveColorFromPalette(colors, state.beatStep.toFloat(), paletteConfig.useAllShades)
    val c2 = resolveColorFromPalette(colors, state.beatStep.toFloat() + 2.5f, paletteConfig.useAllShades)

    // Joyful pulsing club wash
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                c1.copy(alpha = 0.38f + pulse * 0.36f),
                Color(0xFF090414),
                c2.copy(alpha = 0.38f + pulse * 0.34f)
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
    )

    // Celebration expanding glow rings on beat
    for (ring in 0 until 3) {
        val phase = ((timeSec * 1.2f * speedFactor + ring * 0.33f) % 1f)
        val r = size.minDimension * 0.12f + phase * size.maxDimension * 0.65f
        val col = resolveColorFromPalette(colors, state.beatStep + ring.toFloat(), paletteConfig.useAllShades)
        drawCircle(
            color = col.copy(alpha = (1f - phase) * (0.55f + pulse * 0.4f)),
            radius = r,
            center = center,
            style = Stroke(width = 6f + (1f - phase) * 10f)
        )
    }

    // Soft glowing party bokeh lights in background (layered concentric circles for 60 FPS)
    for (i in 0 until 10) {
        val bx = size.width * (0.1f + ((i * 37) % 81) / 100f) + sin(timeSec * 1.1f + i) * 32f
        val by = size.height * (0.12f + ((i * 53) % 76) / 100f) + cos(timeSec * 0.9f + i) * 28f
        val bCol = resolveColorFromPalette(colors, i.toFloat() + state.beatStep * 0.4f, paletteConfig.useAllShades)
        val bR = size.minDimension * (0.08f + (i % 3) * 0.03f + frame.bass * 0.04f)
        val bokehCenter = Offset(bx, by)
        val bokehAlpha = 0.24f + pulse * 0.14f
        drawCircle(color = bCol.copy(alpha = bokehAlpha * 0.55f), radius = bR, center = bokehCenter)
        drawCircle(color = bCol.copy(alpha = bokehAlpha), radius = bR * 0.55f, center = bokehCenter)
    }

    // Active flying neon confetti pieces
    state.confetti.forEach { piece ->
        val alpha = piece.life.coerceIn(0f, 1f)
        val litColor = lerp(piece.color, Color.White, if (pulse > 0.72f) 0.45f else 0.15f)
        rotate(degrees = piece.angleDeg, pivot = Offset(piece.x, piece.y)) {
            // Soft neon glow behind confetti
            drawRoundRect(
                color = piece.color.copy(alpha = alpha * 0.35f),
                topLeft = Offset(piece.x - piece.width * 0.75f, piece.y - piece.height * 0.75f),
                size = Size(piece.width * 1.5f, piece.height * 1.5f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            // Crisp bright confetti ribbon
            drawRoundRect(
                color = litColor.copy(alpha = alpha),
                topLeft = Offset(piece.x - piece.width / 2f, piece.y - piece.height / 2f),
                size = Size(piece.width, piece.height),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }

    if (state.flashEnergy > 0.85f) {
        drawRect(color = Color.White.copy(alpha = (state.flashEnergy - 0.85f) * 1.4f))
    }
}

private fun DrawScope.drawStringLightsScene(
    timeSec: Float,
    state: PartyLightState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    val pulse = max(state.flashEnergy, max(frame.beatIntensity, frame.bass)).coerceIn(0f, 1f)
    val ambientColor = resolveColorFromPalette(colors, state.beatStep.toFloat(), paletteConfig.useAllShades)
    drawRect(color = Color(0xFF04030A))
    drawRect(color = ambientColor.copy(alpha = 0.16f + pulse * 0.22f))

    val strandCount = 5
    val bulbsPerStrand = 7
    val chasePos = (timeSec * 4.5f * speedFactor + state.beatStep).toInt()
    val scratch = state.scratchPath

    for (s in 0 until strandCount) {
        val baseY = size.height * (0.14f + s * 0.175f)
        val sag = size.height * 0.075f * (if (s % 2 == 0) 1f else 0.82f)
        val leftY = baseY - size.height * (if (s % 2 == 0) 0.03f else -0.02f)
        val rightY = baseY + size.height * (if (s % 2 == 0) 0.03f else -0.02f)

        // Draw draped wire curve reusing scratch Path
        scratch.reset()
        scratch.moveTo(0f, leftY)
        scratch.quadraticTo(size.width * 0.5f, baseY + sag * 2f, size.width, rightY)
        drawPath(
            path = scratch,
            color = Color.White.copy(alpha = 0.28f),
            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
        )

        // Glowing festival bulbs along the quadratic curve
        for (b in 0 until bulbsPerStrand) {
            val t = (b + 0.5f) / bulbsPerStrand
            val oneMinusT = 1f - t
            val bx = 2f * oneMinusT * t * (size.width * 0.5f) + t * t * size.width
            val by = oneMinusT * oneMinusT * leftY + 2f * oneMinusT * t * (baseY + sag * 2f) + t * t * rightY

            val bulbIndex = s * bulbsPerStrand + b
            val isLit = (bulbIndex + chasePos) % 2 == 0 || pulse > 0.72f
            val bandEnergy = frame.bands[bulbIndex % frame.bands.size]
            val bulbEnergy = if (isLit) (0.78f + pulse * 0.22f).coerceIn(0f, 1f) else (0.28f + bandEnergy * 0.45f)

            val bulbColor = resolveColorFromPalette(
                colors,
                bulbIndex * 0.65f + state.beatStep.toFloat(),
                paletteConfig.useAllShades
            )
            val bulbR = size.minDimension * (0.028f + bulbEnergy * 0.018f)
            val glowR = bulbR * (3.2f + bulbEnergy * 2.2f)
            val bulbCenter = Offset(bx, by + bulbR * 0.8f)

            // Wide festive layered bloom halo (zero per-bulb radial shaders)
            drawCircle(
                color = bulbColor.copy(alpha = 0.14f * bulbEnergy),
                radius = glowR,
                center = bulbCenter
            )
            drawCircle(
                color = bulbColor.copy(alpha = 0.34f * bulbEnergy),
                radius = glowR * 0.56f,
                center = bulbCenter
            )
            // Crisp glowing bulb glass & hot filament core
            drawCircle(
                color = lerp(bulbColor, Color.White, 0.55f * bulbEnergy),
                radius = bulbR,
                center = bulbCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.82f * bulbEnergy),
                radius = bulbR * 0.46f,
                center = bulbCenter
            )
        }
    }
}

private fun DrawScope.drawGlowBalloonsScene(
    timeSec: Float,
    state: PartyLightState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    val pulse = max(state.flashEnergy, max(frame.beatIntensity, frame.bass)).coerceIn(0f, 1f)
    val c1 = resolveColorFromPalette(colors, state.beatStep.toFloat(), paletteConfig.useAllShades)
    val c2 = resolveColorFromPalette(colors, state.beatStep.toFloat() + 3f, paletteConfig.useAllShades)

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                c1.copy(alpha = 0.34f + pulse * 0.28f),
                Color(0xFF070412),
                c2.copy(alpha = 0.38f + frame.bass * 0.32f)
            )
        )
    )

    // Criss-crossing upbeat party beams in background
    val diag = hypot(size.width, size.height)
    for (i in 0 until 4) {
        val origin = if (i % 2 == 0) Offset(0f, size.height * 0.15f) else Offset(size.width, size.height * 0.15f)
        val baseA = if (i % 2 == 0) 0.55f else (PI.toFloat() - 0.55f)
        val angle = baseA + sin(timeSec * 2.1f * speedFactor + i * 1.3f) * 0.45f
        val beamCol = resolveColorFromPalette(colors, i + state.beatStep.toFloat(), paletteConfig.useAllShades)
        val end = Offset(origin.x + cos(angle) * diag, origin.y + sin(angle) * diag)
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(beamCol.copy(alpha = 0.65f), Color.Transparent),
                start = origin,
                end = end
            ),
            start = origin,
            end = end,
            strokeWidth = 34f + pulse * 26f,
            cap = StrokeCap.Round
        )
    }

    // Floating, pulsing translucent neon party orbs
    state.orbs.forEachIndexed { idx, orb ->
        val sway = sin(timeSec * 1.9f * speedFactor + orb.swayPhase) * size.width * 0.05f
        val cx = (orb.xFrac * size.width + sway).coerceIn(0f, size.width)
        val cy = orb.yFrac * size.height
        val band = frame.bands[idx % frame.bands.size]
        val r = size.minDimension * orb.radiusFrac * (0.95f + band * 0.35f + pulse * 0.22f)
        val orbColor = resolveColorFromPalette(
            colors,
            orb.colorIndex.toFloat() + state.beatStep * 0.5f,
            paletteConfig.useAllShades
        )

        // Outer neon glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    orbColor.copy(alpha = 0.68f),
                    orbColor.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r * 1.9f
            ),
            radius = r * 1.9f,
            center = Offset(cx, cy)
        )

        // Translucent illuminated party orb body
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    orbColor.copy(alpha = 0.88f),
                    orbColor.copy(alpha = 0.45f)
                ),
                center = Offset(cx - r * 0.28f, cy - r * 0.28f),
                radius = r * 1.15f
            ),
            radius = r,
            center = Offset(cx, cy)
        )

        // Crisp rim highlight
        drawCircle(
            color = Color.White.copy(alpha = 0.55f + pulse * 0.35f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 3f)
        )
    }
}
