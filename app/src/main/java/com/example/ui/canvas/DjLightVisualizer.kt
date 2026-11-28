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
import com.example.data.DjLightScene
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class DjPulseRing(
    var radius: Float,
    var maxRadius: Float,
    var alpha: Float,
    var color: Color
)

private val PLATTER_GROOVE_FRACTIONS = floatArrayOf(0.68f, 0.50f)

class DjLightState {
    var blinderEnergy: Float = 0f
        private set
    var deckRotationDeg: Float = 0f
        private set
    var beatStep: Long = 0L
        private set
    val pulseRings: MutableList<DjPulseRing> = mutableListOf()
    val scratchBeamPath: Path = Path()

    private var lastBeatCount: Long = -1L
    private var autoBeatAccum: Float = 0f

    fun update(
        dt: Float,
        canvasMaxDim: Float,
        frame: AudioAnalysisFrame,
        colors: List<Color>,
        speedFactor: Float
    ) {
        val baseSpin = 75f + speedFactor * 95f + frame.bass * 180f + frame.beatIntensity * 120f
        deckRotationDeg = (deckRotationDeg + dt * baseSpin) % 360f

        autoBeatAccum += dt * (1.25f + speedFactor * 1.15f)
        val beatTriggered = frame.isBeat && frame.beatCount != lastBeatCount
        val autoTriggered = autoBeatAccum >= 1f

        if (beatTriggered) {
            lastBeatCount = frame.beatCount
            autoBeatAccum = 0f
        } else if (autoTriggered) {
            autoBeatAccum -= 1f
        }

        if (beatTriggered || autoTriggered) {
            beatStep++
            blinderEnergy = if (beatTriggered) 1f else max(blinderEnergy, 0.78f)
            val ringColor = resolveColorFromPalette(colors, beatStep.toFloat(), useAllShades = false)
            if (pulseRings.size < 10) {
                pulseRings.add(
                    DjPulseRing(
                        radius = canvasMaxDim * 0.06f,
                        maxRadius = canvasMaxDim * 0.68f,
                        alpha = 0.95f,
                        color = ringColor
                    )
                )
            }
        } else {
            blinderEnergy = (blinderEnergy - dt * (2.6f + speedFactor * 1.4f)).coerceAtLeast(0f)
        }

        val ringSpeed = canvasMaxDim * (0.58f + speedFactor * 0.35f + frame.bass * 0.3f)
        val iterator = pulseRings.iterator()
        while (iterator.hasNext()) {
            val ring = iterator.next()
            ring.radius += dt * ringSpeed
            val progress = (ring.radius / ring.maxRadius).coerceIn(0f, 1f)
            ring.alpha = (1f - progress) * 0.92f
            if (progress >= 1f) {
                iterator.remove()
            }
        }
    }
}

fun DrawScope.drawDjLightMode(
    timeSec: Float,
    scene: DjLightScene,
    state: DjLightState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    when (scene) {
        DjLightScene.CLUB_RIG -> drawDjClubRigScene(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = colors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor
        )

        DjLightScene.MOVING_HEADS -> drawDjMovingHeadsScene(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = colors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor
        )

        DjLightScene.DUAL_DECKS -> drawDjDualDecksScene(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = colors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor
        )

        DjLightScene.STROBE_WASH -> drawDjStrobeWashScene(
            timeSec = timeSec,
            state = state,
            frame = frame,
            colors = colors,
            paletteConfig = paletteConfig,
            speedFactor = speedFactor
        )
    }
}

private fun DrawScope.drawVolumetricBeam(
    scratchPath: Path,
    origin: Offset,
    angleRad: Float,
    length: Float,
    spreadRad: Float,
    color: Color,
    intensity: Float
) {
    val leftTip = Offset(
        origin.x + cos(angleRad - spreadRad) * length,
        origin.y + sin(angleRad - spreadRad) * length
    )
    val rightTip = Offset(
        origin.x + cos(angleRad + spreadRad) * length,
        origin.y + sin(angleRad + spreadRad) * length
    )
    val midTip = Offset(
        origin.x + cos(angleRad) * length,
        origin.y + sin(angleRad) * length
    )

    scratchPath.reset()
    scratchPath.moveTo(origin.x, origin.y)
    scratchPath.lineTo(leftTip.x, leftTip.y)
    scratchPath.lineTo(rightTip.x, rightTip.y)
    scratchPath.close()

    drawPath(
        path = scratchPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (0.94f * intensity).coerceIn(0f, 1f)),
                color.copy(alpha = (0.72f * intensity).coerceIn(0f, 1f)),
                color.copy(alpha = (0.24f * intensity).coerceIn(0f, 1f)),
                Color.Transparent
            ),
            start = origin,
            end = midTip
        )
    )

    // Razor-bright inner laser filament
    drawLine(
        color = Color.White.copy(alpha = (0.68f * intensity).coerceIn(0f, 1f)),
        start = origin,
        end = Offset(
            origin.x + cos(angleRad) * length * 0.84f,
            origin.y + sin(angleRad) * length * 0.84f
        ),
        strokeWidth = 3.5f + 4f * intensity,
        cap = StrokeCap.Round
    )

    // Fixture lens head bloom
    val lensRadius = (size.minDimension * (0.045f + 0.025f * intensity)).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White,
                color.copy(alpha = 0.92f),
                color.copy(alpha = 0.25f),
                Color.Transparent
            ),
            center = origin,
            radius = lensRadius * 2.2f
        ),
        radius = lensRadius * 2.2f,
        center = origin
    )
}

private fun DrawScope.drawDjClubRigScene(
    timeSec: Float,
    state: DjLightState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    val pulse = max(state.blinderEnergy, max(frame.beatIntensity, frame.bass)).coerceIn(0f, 1f)
    val cPrimary = resolveColorFromPalette(colors, state.beatStep.toFloat(), paletteConfig.useAllShades)
    val cSecondary = resolveColorFromPalette(colors, state.beatStep.toFloat() + 2f, paletteConfig.useAllShades)

    // Atmospheric club haze backdrop
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                cPrimary.copy(alpha = 0.22f + pulse * 0.22f),
                Color(0xFF05040D),
                cSecondary.copy(alpha = 0.26f + frame.bass * 0.28f)
            )
        )
    )

    // Expanding beat shockwave rings from center booth
    state.pulseRings.forEach { ring ->
        drawCircle(
            color = ring.color.copy(alpha = ring.alpha * 0.85f),
            radius = ring.radius,
            center = center,
            style = Stroke(width = 5f + 9f * ring.alpha)
        )
    }

    // Overhead lighting truss beam
    val trussY = size.height * 0.055f
    drawLine(
        color = Color.White.copy(alpha = 0.22f),
        start = Offset(size.width * 0.06f, trussY),
        end = Offset(size.width * 0.94f, trussY),
        strokeWidth = 6f,
        cap = StrokeCap.Round
    )

    // 4 synchronized moving-head spotlights sweeping across the dancefloor
    val fixtureCount = 4
    val beamLen = hypot(size.width, size.height) * 0.95f
    val sweepRate = timeSec * (1.85f * speedFactor)

    for (i in 0 until fixtureCount) {
        val frac = (i + 0.5f) / fixtureCount
        val origin = Offset(size.width * (0.10f + frac * 0.80f), trussY)
        val isLeftFixture = i < fixtureCount / 2
        val sideShift = if (paletteConfig.alternateLeftRight && !isLeftFixture) colors.size / 2f else i * 0.9f
        val beamColor = resolveColorFromPalette(
            colors,
            state.beatStep.toFloat() + sideShift,
            paletteConfig.useAllShades
        )

        val dirSign = if (i % 2 == 0) 1f else -1f
        val beatFlip = if ((state.beatStep / 2L) % 2L == 0L) 1f else -1f
        val baseAngle = (PI / 2.0).toFloat()
        val swing = sin(sweepRate + i * 0.85f) * 0.56f * dirSign * beatFlip
        val angle = baseAngle + swing

        val bandEnergy = frame.bands[(i * 5) % frame.bands.size]
        val spread = 0.11f + bandEnergy * 0.08f + pulse * 0.04f
        val intensity = (0.68f + bandEnergy * 0.22f + pulse * 0.28f).coerceIn(0.45f, 1f)

        drawVolumetricBeam(
            scratchPath = state.scratchBeamPath,
            origin = origin,
            angleRad = angle,
            length = beamLen,
            spreadRad = spread,
            color = beamColor,
            intensity = intensity
        )

        // Glowing spotlight pool cast on the lower stage floor
        val poolY = size.height * (0.74f + (i % 2) * 0.09f)
        val dy = poolY - origin.y
        val poolX = (origin.x + cos(angle) / sin(angle).coerceAtLeast(0.25f) * dy)
            .coerceIn(0f, size.width)
        val poolR = size.minDimension * (0.13f + pulse * 0.08f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.55f * intensity),
                    beamColor.copy(alpha = 0.45f * intensity),
                    Color.Transparent
                ),
                center = Offset(poolX, poolY),
                radius = poolR
            ),
            radius = poolR,
            center = Offset(poolX, poolY)
        )
    }

    // Side floor uplights pulsing on bass hits
    val leftHot = state.beatStep % 2L == 0L
    val sideGlowR = size.maxDimension * (0.34f + frame.bass * 0.22f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                lerp(cPrimary, Color.White, if (leftHot) 0.4f * pulse else 0f)
                    .copy(alpha = if (leftHot) 0.65f * pulse + 0.18f else 0.18f),
                Color.Transparent
            ),
            center = Offset(0f, size.height * 0.88f),
            radius = sideGlowR
        ),
        radius = sideGlowR,
        center = Offset(0f, size.height * 0.88f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                lerp(cSecondary, Color.White, if (!leftHot) 0.4f * pulse else 0f)
                    .copy(alpha = if (!leftHot) 0.65f * pulse + 0.18f else 0.18f),
                Color.Transparent
            ),
            center = Offset(size.width, size.height * 0.88f),
            radius = sideGlowR
        ),
        radius = sideGlowR,
        center = Offset(size.width, size.height * 0.88f)
    )

    // Central DJ Booth Rotating Turntable & 24-Band Radial Spectrum Halo
    val deckR = size.minDimension * (0.22f + frame.bass * 0.04f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                cPrimary.copy(alpha = 0.55f + pulse * 0.35f),
                cSecondary.copy(alpha = 0.22f),
                Color.Transparent
            ),
            center = center,
            radius = deckR * 1.95f
        ),
        radius = deckR * 1.95f,
        center = center
    )

    // Radial frequency bars around the DJ platter
    val bandCount = frame.bands.size
    for (b in 0 until bandCount) {
        val angle = (b.toFloat() / bandCount) * 2f * PI.toFloat() + state.deckRotationDeg * (PI.toFloat() / 180f) * 0.35f
        val energy = frame.bands[b].coerceIn(0.08f, 1f)
        val innerR = deckR * 1.05f
        val outerR = innerR + deckR * (0.18f + energy * 0.68f)
        val barColor = resolveColorFromPalette(
            colors,
            (b.toFloat() / bandCount) * colors.size + state.beatStep * 0.5f,
            paletteConfig.useAllShades
        )
        drawLine(
            color = lerp(barColor, Color.White, if (energy > 0.78f) 0.45f else 0f),
            start = Offset(center.x + cos(angle) * innerR, center.y + sin(angle) * innerR),
            end = Offset(center.x + cos(angle) * outerR, center.y + sin(angle) * outerR),
            strokeWidth = 7f,
            cap = StrokeCap.Round
        )
    }

    // Dark vinyl platter with illuminated neon grooves
    drawCircle(
        color = Color(0xFF090912),
        radius = deckR,
        center = center
    )
    drawCircle(
        color = lerp(cPrimary, Color.White, 0.35f * pulse),
        radius = deckR,
        center = center,
        style = Stroke(width = 6f + 4f * pulse)
    )

    rotate(degrees = state.deckRotationDeg, pivot = center) {
        // Illuminated groove arcs
        for (ringIdx in 1..3) {
            val gr = deckR * (0.38f + ringIdx * 0.16f)
            val arcColor = resolveColorFromPalette(colors, state.beatStep + ringIdx.toFloat(), paletteConfig.useAllShades)
            drawArc(
                color = arcColor.copy(alpha = 0.72f),
                startAngle = ringIdx * 55f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(center.x - gr, center.y - gr),
                size = Size(gr * 2f, gr * 2f),
                style = Stroke(width = 4.5f, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color.White.copy(alpha = 0.45f),
                startAngle = ringIdx * 55f + 180f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - gr, center.y - gr),
                size = Size(gr * 2f, gr * 2f),
                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
            )
        }
        // Cue marker line on spinning platter
        drawLine(
            color = Color.White,
            start = Offset(center.x + deckR * 0.26f, center.y),
            end = Offset(center.x + deckR * 0.88f, center.y),
            strokeWidth = 6f,
            cap = StrokeCap.Round
        )
    }

    // Incandescent center spindle cap
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, cSecondary, cPrimary),
            center = center,
            radius = deckR * 0.28f
        ),
        radius = deckR * 0.28f,
        center = center
    )

    // Full-frame incandescent blinder punch on peak kick
    if (state.blinderEnergy > 0.76f) {
        drawRect(color = Color.White.copy(alpha = (state.blinderEnergy - 0.76f) * 0.9f))
    }
}

private fun DrawScope.drawDjMovingHeadsScene(
    timeSec: Float,
    state: DjLightState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    val pulse = max(state.blinderEnergy, max(frame.beatIntensity, frame.bass)).coerceIn(0f, 1f)
    val baseColor = resolveColorFromPalette(colors, state.beatStep.toFloat(), paletteConfig.useAllShades)
    drawRect(color = Color(0xFF04030A))
    drawRect(color = baseColor.copy(alpha = 0.14f + pulse * 0.22f))

    val diag = hypot(size.width, size.height)
    val formation = ((state.beatStep / 4L) % 3L).toInt()
    val t = timeSec * (2.2f * speedFactor)

    // Top 4 moving heads pointing downward
    val topCount = 4
    for (i in 0 until topCount) {
        val origin = Offset(size.width * ((i + 0.5f) / topCount), size.height * 0.03f)
        val angle = when (formation) {
            0 -> (PI / 2.0).toFloat() + sin(t + i * 0.7f) * 0.68f
            1 -> {
                // Converge onto dancing focal point
                val targetX = center.x + sin(t * 1.15f) * size.width * 0.32f
                val targetY = center.y + cos(t * 0.9f) * size.height * 0.18f
                kotlin.math.atan2(targetY - origin.y, targetX - origin.x)
            }
            else -> {
                // Synchronized scissor criss-cross
                val side = if (i < 2) 1f else -1f
                (PI / 2.0).toFloat() + side * (0.28f + 0.36f * sin(t * 1.4f))
            }
        }
        val beamColor = resolveColorFromPalette(
            colors,
            state.beatStep.toFloat() + i * 1.1f,
            paletteConfig.useAllShades
        )
        drawVolumetricBeam(
            scratchPath = state.scratchBeamPath,
            origin = origin,
            angleRad = angle,
            length = diag * 0.98f,
            spreadRad = 0.095f + frame.bass * 0.06f,
            color = beamColor,
            intensity = (0.76f + pulse * 0.24f).coerceIn(0.55f, 1f)
        )
    }

    // Bottom 4 stage floor moving heads pointing upward
    for (i in 0 until topCount) {
        val origin = Offset(size.width * ((i + 0.5f) / topCount), size.height * 0.97f)
        val angle = when (formation) {
            0 -> -(PI / 2.0).toFloat() - sin(t + i * 0.7f + 1.2f) * 0.68f
            1 -> {
                val targetX = center.x - sin(t * 1.15f) * size.width * 0.32f
                val targetY = center.y - cos(t * 0.9f) * size.height * 0.18f
                kotlin.math.atan2(targetY - origin.y, targetX - origin.x)
            }
            else -> {
                val side = if (i < 2) -1f else 1f
                -(PI / 2.0).toFloat() + side * (0.28f + 0.36f * cos(t * 1.4f))
            }
        }
        val beamColor = resolveColorFromPalette(
            colors,
            state.beatStep.toFloat() + i * 1.1f + 3f,
            paletteConfig.useAllShades
        )
        drawVolumetricBeam(
            scratchPath = state.scratchBeamPath,
            origin = origin,
            angleRad = angle,
            length = diag * 0.95f,
            spreadRad = 0.09f + frame.mid * 0.06f,
            color = beamColor,
            intensity = (0.72f + pulse * 0.28f).coerceIn(0.5f, 1f)
        )
    }

    // Center convergence lens flare on strong beats
    val flareR = size.minDimension * (0.18f + pulse * 0.26f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.85f * pulse), baseColor.copy(alpha = 0.4f * pulse), Color.Transparent),
            center = center,
            radius = flareR
        ),
        radius = flareR,
        center = center
    )
}

private fun DrawScope.drawDjDualDecksScene(
    timeSec: Float,
    state: DjLightState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    val pulse = max(state.blinderEnergy, max(frame.beatIntensity, frame.bass)).coerceIn(0f, 1f)
    val deckAColor = resolveColorFromPalette(colors, state.beatStep.toFloat(), paletteConfig.useAllShades)
    val deckBColor = resolveColorFromPalette(
        colors,
        state.beatStep.toFloat() + max(1f, colors.size / 2f),
        paletteConfig.useAllShades
    )
    val isLandscape = size.width > size.height
    val deckAIsHot = state.beatStep % 2L == 0L

    // Split neon booth wash
    drawRect(
        brush = if (isLandscape) {
            Brush.horizontalGradient(
                listOf(
                    deckAColor.copy(alpha = if (deckAIsHot) 0.42f + pulse * 0.35f else 0.16f),
                    Color(0xFF04040C),
                    deckBColor.copy(alpha = if (!deckAIsHot) 0.42f + pulse * 0.35f else 0.16f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    deckAColor.copy(alpha = if (deckAIsHot) 0.42f + pulse * 0.35f else 0.16f),
                    Color(0xFF04040C),
                    deckBColor.copy(alpha = if (!deckAIsHot) 0.42f + pulse * 0.35f else 0.16f)
                )
            )
        }
    )

    val centerA = if (isLandscape) Offset(size.width * 0.26f, center.y) else Offset(center.x, size.height * 0.27f)
    val centerB = if (isLandscape) Offset(size.width * 0.74f, center.y) else Offset(center.x, size.height * 0.73f)
    val platterR = min(size.width, size.height) * (if (isLandscape) 0.29f else 0.26f)

    // Draw both illuminated spinning DJ platters
    drawDjPlatter(
        platterCenter = centerA,
        radius = platterR * (1f + if (deckAIsHot) pulse * 0.08f else 0f),
        rotationDeg = state.deckRotationDeg,
        accentColor = deckAColor,
        energy = if (deckAIsHot) (0.7f + pulse * 0.3f) else (0.45f + frame.mid * 0.35f)
    )
    drawDjPlatter(
        platterCenter = centerB,
        radius = platterR * (1f + if (!deckAIsHot) pulse * 0.08f else 0f),
        rotationDeg = -state.deckRotationDeg * 1.06f,
        accentColor = deckBColor,
        energy = if (!deckAIsHot) (0.7f + pulse * 0.3f) else (0.45f + frame.high * 0.35f)
    )

    // Central crossfader & live VU mixer strip between Deck A and Deck B
    val mixerW = if (isLandscape) size.width * 0.14f else size.width * 0.78f
    val mixerH = if (isLandscape) size.height * 0.52f else size.height * 0.085f
    val mixerLeft = center.x - mixerW / 2f
    val mixerTop = center.y - mixerH / 2f

    val bars = 12
    for (i in 0 until bars) {
        val bandVal = frame.bands[(i * 2) % frame.bands.size].coerceIn(0.12f, 1f)
        val frac = i.toFloat() / (bars - 1)
        val barColor = lerp(deckAColor, deckBColor, frac)
        if (isLandscape) {
            val slotH = mixerH / bars
            val bw = mixerW * bandVal
            drawRoundRect(
                color = lerp(barColor, Color.White, if (bandVal > 0.8f) 0.45f else 0f),
                topLeft = Offset(center.x - bw / 2f, mixerTop + i * slotH + 3f),
                size = Size(bw, (slotH - 6f).coerceAtLeast(4f)),
                cornerRadius = CornerRadius(6f, 6f)
            )
        } else {
            val slotW = mixerW / bars
            val bh = mixerH * (0.28f + bandVal * 0.88f)
            drawRoundRect(
                color = lerp(barColor, Color.White, if (bandVal > 0.8f) 0.45f else 0f),
                topLeft = Offset(mixerLeft + i * slotW + 4f, center.y - bh / 2f),
                size = Size((slotW - 8f).coerceAtLeast(4f), bh),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
    }

    // Sweeping crossfader beam indicator
    val faderPos = 0.5f + 0.44f * sin(timeSec * 2.4f * speedFactor + state.beatStep * 0.4f)
    val faderOffset = if (isLandscape) {
        Offset(center.x, mixerTop + mixerH * faderPos)
    } else {
        Offset(mixerLeft + mixerW * faderPos, center.y)
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, lerp(deckAColor, deckBColor, faderPos), Color.Transparent),
            center = faderOffset,
            radius = 42f + 26f * pulse
        ),
        radius = 42f + 26f * pulse,
        center = faderOffset
    )
}

private fun DrawScope.drawDjPlatter(
    platterCenter: Offset,
    radius: Float,
    rotationDeg: Float,
    accentColor: Color,
    energy: Float
) {
    // Outer neon bloom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accentColor.copy(alpha = 0.55f * energy), Color.Transparent),
            center = platterCenter,
            radius = radius * 1.55f
        ),
        radius = radius * 1.55f,
        center = platterCenter
    )
    // Platter body
    drawCircle(
        color = Color(0xFF0A0A14),
        radius = radius,
        center = platterCenter
    )
    // Outer neon strobe ring
    drawCircle(
        color = lerp(accentColor, Color.White, 0.35f * energy),
        radius = radius,
        center = platterCenter,
        style = Stroke(width = 6f + 4f * energy)
    )

    // Rotating pitch strobe dots around rim & vinyl cue arcs
    rotate(degrees = rotationDeg, pivot = platterCenter) {
        val dotCount = 24
        val dotRingR = radius * 0.88f
        for (d in 0 until dotCount) {
            val a = d * (2f * PI.toFloat() / dotCount)
            val isAccentDot = d % 3 == 0
            drawCircle(
                color = if (isAccentDot) Color.White else accentColor.copy(alpha = 0.8f),
                radius = if (isAccentDot) 4.2f else 2.6f,
                center = Offset(
                    platterCenter.x + cos(a) * dotRingR,
                    platterCenter.y + sin(a) * dotRingR
                )
            )
        }

        // Dual vinyl groove rings
        for (g in PLATTER_GROOVE_FRACTIONS) {
            val gr = radius * g
            drawArc(
                color = accentColor.copy(alpha = 0.82f),
                startAngle = 0f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(platterCenter.x - gr, platterCenter.y - gr),
                size = Size(gr * 2f, gr * 2f),
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color.White.copy(alpha = 0.65f),
                startAngle = 180f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(platterCenter.x - gr, platterCenter.y - gr),
                size = Size(gr * 2f, gr * 2f),
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
        }
    }

    // Bright center jog display
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, accentColor, Color(0xFF10101D)),
            center = platterCenter,
            radius = radius * 0.30f
        ),
        radius = radius * 0.30f,
        center = platterCenter
    )
}

private fun DrawScope.drawDjStrobeWashScene(
    timeSec: Float,
    state: DjLightState,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    val pulse = max(state.blinderEnergy, max(frame.beatIntensity, frame.bass)).coerceIn(0f, 1f)
    val bgTint = resolveColorFromPalette(colors, state.beatStep.toFloat(), paletteConfig.useAllShades)
    drawRect(color = Color(0xFF030308))
    drawRect(color = bgTint.copy(alpha = 0.18f + pulse * 0.30f))

    // Sweeping horizontal arena laser fans behind pods
    val laserCount = 6
    for (l in 0 until laserCount) {
        val frac = (l + 0.5f) / laserCount
        val yLeft = size.height * frac + sin(timeSec * 3.1f * speedFactor + l) * size.height * 0.14f
        val yRight = size.height * (1f - frac) + cos(timeSec * 2.7f * speedFactor + l) * size.height * 0.14f
        val lColor = resolveColorFromPalette(colors, state.beatStep + l.toFloat(), paletteConfig.useAllShades)
        drawLine(
            color = lColor.copy(alpha = 0.35f + frame.high * 0.45f),
            start = Offset(0f, yLeft),
            end = Offset(size.width, yRight),
            strokeWidth = 14f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = 0.72f),
            start = Offset(0f, yLeft),
            end = Offset(size.width, yRight),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
    }

    // 6 massive mainstage blinder / LED par-can pods
    val isLandscape = size.width > size.height
    val cols = if (isLandscape) 3 else 2
    val rows = if (isLandscape) 2 else 3
    val podRadius = min(size.width / cols, size.height / rows) * 0.32f
    val chaseIndex = (state.beatStep % (cols * rows).toLong()).toInt()

    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val idx = r * cols + c
            val px = size.width * ((c + 0.5f) / cols)
            val py = size.height * ((r + 0.5f) / rows)
            val podCenter = Offset(px, py)

            val isChased = idx == chaseIndex || idx == ((chaseIndex + 3) % (cols * rows))
            val isSideHot = !paletteConfig.alternateLeftRight ||
                ((state.beatStep % 2L == 0L) == (c < cols / 2 || (cols == 3 && c == 1)))
            val bandEnergy = frame.bands[(idx * 4) % frame.bands.size]
            val podEnergy = when {
                state.blinderEnergy > 0.8f -> 1f
                isChased && isSideHot -> (0.78f + pulse * 0.22f).coerceIn(0f, 1f)
                else -> (0.28f + bandEnergy * 0.52f).coerceIn(0.2f, 0.9f)
            }

            val podColor = resolveColorFromPalette(
                colors,
                state.beatStep.toFloat() + idx * 0.85f,
                paletteConfig.useAllShades
            )

            // Wide stadium wash bloom
            val bloomR = podRadius * (1.85f + podEnergy * 0.95f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f * podEnergy),
                        podColor.copy(alpha = 0.82f * podEnergy),
                        podColor.copy(alpha = 0.22f * podEnergy),
                        Color.Transparent
                    ),
                    center = podCenter,
                    radius = bloomR
                ),
                radius = bloomR,
                center = podCenter
            )

            // Par-can housing bezel
            drawCircle(
                color = Color.White.copy(alpha = 0.35f + 0.55f * podEnergy),
                radius = podRadius * 0.72f,
                center = podCenter,
                style = Stroke(width = 5f)
            )

            // Incandescent starburst cross-flare on active pods
            if (podEnergy > 0.65f) {
                val rayLen = podRadius * (1.35f + podEnergy * 0.85f)
                val rotOffset = timeSec * 1.4f * speedFactor + idx * 0.5f
                for (ray in 0 until 4) {
                    val a = rotOffset + ray * (PI.toFloat() / 2f)
                    drawLine(
                        color = lerp(podColor, Color.White, 0.65f).copy(alpha = podEnergy * 0.88f),
                        start = Offset(px - cos(a) * rayLen, py - sin(a) * rayLen),
                        end = Offset(px + cos(a) * rayLen, py + sin(a) * rayLen),
                        strokeWidth = 4f + 5f * podEnergy,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }

    // Peak strobe flash
    if (state.blinderEnergy > 0.84f) {
        drawRect(color = Color.White.copy(alpha = (state.blinderEnergy - 0.84f) * 1.5f))
    }
}
