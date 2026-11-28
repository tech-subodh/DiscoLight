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
import com.example.data.ActiveAudioSource
import com.example.data.AudioAnalysisFrame
import com.example.data.ColorPaletteConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val coreScratchPath = Path()

private val DEFAULT_RAINBOW_COLORS = listOf(
    Color(0xFFFF0033),
    Color(0xFFFF9100),
    Color(0xFFFFEA00),
    Color(0xFF00FF66),
    Color(0xFF00F0FF),
    Color(0xFF7C4DFF),
    Color(0xFFFF00AA),
    Color(0xFFFF0033)
)

private val DEFAULT_GRAD_SWEEP_COLORS = listOf(
    Color.Magenta,
    Color.Cyan,
    Color.Yellow,
    Color.Magenta
)

fun resolveColorFromPalette(
    colors: List<Color>,
    indexFloat: Float,
    useAllShades: Boolean
): Color {
    if (colors.isEmpty()) return Color(0xFF00F0FF)
    if (colors.size == 1) return colors[0]
    val wrapped = ((indexFloat % colors.size) + colors.size) % colors.size
    val i0 = wrapped.toInt() % colors.size
    if (!useAllShades) return colors[i0]
    val i1 = (i0 + 1) % colors.size
    val frac = wrapped - wrapped.toInt()
    return lerp(colors[i0], colors[i1], frac)
}

class StrobeFlashState {
    var primaryColor: Color = Color(0xFFFF00AA)
        private set
    var secondaryColor: Color = Color(0xFF00F0FF)
        private set
    var flashEnergy: Float = 1f
        private set
    var flashCount: Long = 0L
        private set
    var activeFlashHz: Float = 0f
        private set
    var isBpmSynced: Boolean = false
        private set

    private var phaseAcc: Float = 0f
    private var lastBeatCount: Long = -1L
    private var lastColorIndex: Int = -1
    private val rng = kotlin.random.Random.Default

    fun update(
        dt: Float,
        frame: AudioAnalysisFrame,
        colors: List<Color>,
        multiColor: Boolean,
        speedFactor: Float,
        autoBpmSync: Boolean = false,
        bpmMultiplier: Float = 1f
    ): Boolean {
        if (colors.isEmpty()) return false

        val useLiveMicBpm = autoBpmSync &&
            frame.source == ActiveAudioSource.MICROPHONE &&
            frame.isBpmLocked &&
            frame.detectedBpm >= 55f
        isBpmSynced = useLiveMicBpm

        val flashesPerSec = if (useLiveMicBpm) {
            ((frame.detectedBpm / 60f) * bpmMultiplier).coerceIn(0.6f, 14.0f)
        } else {
            (1.6f + speedFactor * 3.8f).coerceIn(1.8f, 10.5f)
        }
        activeFlashHz = flashesPerSec
        phaseAcc += dt * flashesPerSec

        val beatTriggered = frame.isBeat && frame.beatCount != lastBeatCount
        if (beatTriggered) {
            lastBeatCount = frame.beatCount
        }

        var phaseSnapTriggered = false
        if (useLiveMicBpm && beatTriggered) {
            // Gently align strobe oscillator phase to live kick/onset beats without double-flashing
            if (phaseAcc >= 0.72f) {
                phaseSnapTriggered = true
                phaseAcc = 0f
            } else if (phaseAcc <= 0.22f) {
                phaseAcc *= 0.5f
            }
        }

        val cycleTriggered = phaseAcc >= 1f
        if (cycleTriggered) {
            phaseAcc -= phaseAcc.toInt().toFloat()
        }

        val shouldFlash = if (useLiveMicBpm) {
            cycleTriggered || phaseSnapTriggered
        } else {
            beatTriggered || cycleTriggered
        }

        if (shouldFlash) {
            flashCount++
            flashEnergy = 1f
            if (multiColor) {
                val nextIdx = pickRandomIndex(colors.size, exclude = lastColorIndex)
                lastColorIndex = nextIdx
                primaryColor = colors[nextIdx]
                val altIdx = pickRandomIndex(colors.size, exclude = nextIdx)
                secondaryColor = colors[altIdx]
            } else {
                val singleIdx = if (lastColorIndex in colors.indices) lastColorIndex else 0
                lastColorIndex = singleIdx
                primaryColor = colors[singleIdx]
                secondaryColor = colors[singleIdx]
            }
            return true
        } else {
            if (!multiColor) {
                if (lastColorIndex !in colors.indices) {
                    lastColorIndex = 0
                }
                primaryColor = colors[lastColorIndex]
                secondaryColor = colors[lastColorIndex]
            } else if (primaryColor !in colors) {
                val idx = pickRandomIndex(colors.size, exclude = -1)
                lastColorIndex = idx
                primaryColor = colors[idx]
                secondaryColor = colors[pickRandomIndex(colors.size, exclude = idx)]
            }
            val decayRate = if (useLiveMicBpm) {
                (activeFlashHz * 1.55f).coerceIn(2.6f, 15f)
            } else {
                3.4f + speedFactor * 2.2f
            }
            flashEnergy = (flashEnergy - dt * decayRate).coerceAtLeast(0.06f)
            return false
        }
    }

    private fun pickRandomIndex(size: Int, exclude: Int): Int {
        if (size <= 1) return 0
        var candidate = rng.nextInt(size)
        if (candidate == exclude) {
            candidate = (candidate + 1 + rng.nextInt(size - 1)) % size
        }
        return candidate
    }
}

fun DrawScope.drawStrobeMode(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float,
    strobeState: StrobeFlashState? = null,
    multiColor: Boolean = true
) {
    if (size.width <= 1f || size.height <= 1f) return
    val pulse = max(
        strobeState?.flashEnergy ?: 0f,
        max(frame.beatIntensity, frame.bass * 0.92f)
    ).coerceIn(0f, 1f)

    val c1: Color
    val c2: Color
    if (strobeState != null) {
        c1 = strobeState.primaryColor
        c2 = if (multiColor) strobeState.secondaryColor else strobeState.primaryColor
    } else {
        val beatIdx = frame.beatCount.toFloat()
        c1 = if (multiColor) {
            resolveColorFromPalette(
                colors,
                if (paletteConfig.useAllShades) beatIdx + timeSec * speedFactor * 0.35f else beatIdx,
                paletteConfig.useAllShades
            )
        } else {
            colors.firstOrNull() ?: Color(0xFFFF00AA)
        }
        c2 = if (multiColor) {
            resolveColorFromPalette(
                colors,
                beatIdx + max(1f, colors.size / 2f),
                paletteConfig.useAllShades
            )
        } else {
            c1
        }
    }

    // Crisp peak-luminance strobe flash envelope
    val flashAlpha = (0.08f + pulse * 0.92f).coerceIn(0.08f, 1f)
    val whitePunch = if (frame.isBeat || pulse > 0.86f) 0.44f else 0f

    if (paletteConfig.alternateLeftRight) {
        val leftHot = ((strobeState?.flashCount ?: frame.beatCount) % 2L == 0L)
        val halfW = size.width / 2f
        val leftColor = lerp(c1, Color.White, if (leftHot) whitePunch else 0f)
        val rightColor = lerp(c2, Color.White, if (!leftHot) whitePunch else 0f)
        drawRect(
            color = leftColor.copy(alpha = if (leftHot) flashAlpha else flashAlpha * 0.28f),
            topLeft = Offset.Zero,
            size = Size(halfW, size.height)
        )
        drawRect(
            color = rightColor.copy(alpha = if (!leftHot) flashAlpha else flashAlpha * 0.28f),
            topLeft = Offset(halfW, 0f),
            size = Size(halfW, size.height)
        )
        // Bright center split beam
        drawLine(
            color = Color.White.copy(alpha = 0.65f * pulse),
            start = Offset(halfW, 0f),
            end = Offset(halfW, size.height),
            strokeWidth = 6f + 12f * pulse
        )
    } else {
        val mainColor = lerp(c1, Color.White, whitePunch)
        drawRect(color = mainColor.copy(alpha = flashAlpha))
        // Peak-bright center bloom
        val bloomR = (size.maxDimension * (0.45f + pulse * 0.42f)).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.48f * pulse), Color.Transparent),
                center = center,
                radius = bloomR
            ),
            radius = (size.maxDimension * 0.85f).coerceAtLeast(1f),
            center = center
        )
    }
}

fun DrawScope.drawRainbowGradientMode(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    val angle = (timeSec * 65f * speedFactor + frame.beatCount * 22f) % 360f
    val gradientColors = if (colors.size >= 3) {
        colors + colors.first()
    } else {
        DEFAULT_RAINBOW_COLORS
    }

    val diag = hypot(size.width, size.height)
    rotate(degrees = angle, pivot = center) {
        drawRect(
            brush = Brush.sweepGradient(colors = gradientColors, center = center),
            topLeft = Offset(center.x - diag, center.y - diag),
            size = Size(diag * 2f, diag * 2f)
        )
    }

    if (paletteConfig.alternateLeftRight) {
        val leftSide = frame.beatCount % 2L == 0L
        val glowX = if (leftSide) size.width * 0.25f else size.width * 0.75f
        val glowR = (size.maxDimension * 0.55f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.55f * frame.bass), Color.Transparent),
                center = Offset(glowX, center.y),
                radius = glowR
            ),
            radius = glowR,
            center = Offset(glowX, center.y)
        )
    } else {
        // Bass-reactive central luminance pulse
        val pulseR = (size.minDimension * (0.28f + frame.bass * 0.48f)).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.55f * frame.beatIntensity), Color.Transparent),
                center = center,
                radius = pulseR
            ),
            radius = pulseR,
            center = center
        )
    }
}

fun DrawScope.drawEclipsePulseMode(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    drawRect(color = Color.Black)
    val c1 = resolveColorFromPalette(colors, frame.beatCount.toFloat() + timeSec * 0.5f, paletteConfig.useAllShades)
    val c2 = resolveColorFromPalette(colors, frame.beatCount.toFloat() + 1.5f + timeSec * 0.5f, paletteConfig.useAllShades)

    val baseRadius = (size.minDimension * 0.25f).coerceAtLeast(1f)
    val pulseRadius = (baseRadius * (1f + frame.bass * 0.55f + frame.beatIntensity * 0.25f)).coerceAtLeast(1f)

    // Outer vivid corona bloom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White,
                c1,
                c2.copy(alpha = 0.75f),
                c1.copy(alpha = 0.15f),
                Color.Transparent
            ),
            center = center,
            radius = pulseRadius * 2.15f
        ),
        radius = pulseRadius * 2.15f,
        center = center
    )

    // Expanding beat echo rings
    for (ring in 1..4) {
        val phase = ((timeSec * 1.4f * speedFactor + ring * 0.25f) % 1f)
        val r = baseRadius * 0.9f + phase * size.maxDimension * 0.6f
        val ringColor = resolveColorFromPalette(colors, frame.beatCount + ring.toFloat(), paletteConfig.useAllShades)
        drawCircle(
            color = ringColor.copy(alpha = (1f - phase) * (0.55f + frame.bass * 0.45f)),
            radius = r,
            center = center,
            style = Stroke(width = (10f - phase * 7f).coerceAtLeast(2f))
        )
    }

    // Rotating eclipse crescent core
    val offsetAngle = timeSec * 1.1f * speedFactor
    val shift = baseRadius * 0.16f
    val darkCoreCenter = Offset(
        center.x + cos(offsetAngle) * shift,
        center.y + sin(offsetAngle) * shift
    )
    drawCircle(
        color = Color(0xFF04040A),
        radius = baseRadius * (0.94f - frame.beatIntensity * 0.08f),
        center = darkCoreCenter
    )

    // Diamond-ring flare on eclipse edge
    val flarePos = Offset(
        center.x - cos(offsetAngle) * baseRadius * 0.96f,
        center.y - sin(offsetAngle) * baseRadius * 0.96f
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, c1.copy(alpha = 0.85f), Color.Transparent),
            center = flarePos,
            radius = baseRadius * (0.45f + frame.beatIntensity * 0.55f)
        ),
        radius = baseRadius * (0.45f + frame.beatIntensity * 0.55f),
        center = flarePos
    )
}

fun DrawScope.drawRaveMode(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    val bgColor = resolveColorFromPalette(colors, frame.beatCount.toFloat(), paletteConfig.useAllShades)
    drawRect(color = bgColor.copy(alpha = 0.22f + frame.beatIntensity * 0.35f))

    val beamCount = 16
    val maxDist = (hypot(size.width, size.height) * 0.65f).coerceAtLeast(1f)
    val rotOffset = timeSec * 1.9f * speedFactor + frame.beatCount * 0.35f

    for (i in 0 until beamCount) {
        val bandEnergy = frame.bands[i % frame.bands.size]
        val startAngle = rotOffset + i * (2f * PI.toFloat() / beamCount)
        val spread = (0.06f + bandEnergy * 0.11f + frame.bass * 0.05f)
        val beamColor = resolveColorFromPalette(
            colors,
            i.toFloat() + frame.beatCount.toFloat(),
            paletteConfig.useAllShades
        )

        val p1x = center.x + cos(startAngle - spread) * maxDist
        val p1y = center.y + sin(startAngle - spread) * maxDist
        val p2x = center.x + cos(startAngle + spread) * maxDist
        val p2y = center.y + sin(startAngle + spread) * maxDist

        coreScratchPath.reset()
        coreScratchPath.moveTo(center.x, center.y)
        coreScratchPath.lineTo(p1x, p1y)
        coreScratchPath.lineTo(p2x, p2y)
        coreScratchPath.close()

        drawPath(
            path = coreScratchPath,
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.95f),
                    beamColor.copy(alpha = 0.88f),
                    beamColor.copy(alpha = 0.15f)
                ),
                center = center,
                radius = maxDist
            )
        )
    }

    // Center strobe core
    val coreR = (size.minDimension * (0.12f + frame.bass * 0.24f)).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, bgColor, Color.Transparent),
            center = center,
            radius = coreR * 1.8f
        ),
        radius = coreR * 1.8f,
        center = center
    )
}

fun DrawScope.drawSpectrumMode(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    peaks: FloatArray
) {
    if (size.width <= 1f || size.height <= 1f) return
    drawRect(color = Color(0xFF030308))
    val bands = frame.bands
    val count = bands.size
    if (count <= 0) return
    val sidePad = size.width * 0.04f
    val gap = 6f
    val barW = (((size.width - sidePad * 2f) - gap * (count - 1)) / count).coerceAtLeast(2f)
    val baselineY = size.height * 0.64f
    val maxBarH = size.height * 0.46f
    val mirrorMaxH = size.height * 0.20f

    // Subtle glowing bass backdrop
    val glowColor = resolveColorFromPalette(colors, frame.beatCount.toFloat() + timeSec * 0.3f, paletteConfig.useAllShades)
    val backdropR = (size.maxDimension * 0.65f).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glowColor.copy(alpha = 0.35f * frame.bass), Color.Transparent),
            center = Offset(center.x, baselineY),
            radius = backdropR
        ),
        radius = backdropR,
        center = Offset(center.x, baselineY)
    )

    for (i in 0 until count) {
        val raw = bands[i].coerceIn(0.05f, 1f)
        val peakVal = if (i < peaks.size) {
            if (raw > peaks[i]) {
                peaks[i] = raw
            } else {
                peaks[i] = max(raw, peaks[i] - 0.015f)
            }
            peaks[i]
        } else {
            raw
        }

        val x = sidePad + i * (barW + gap)
        val barH = (raw * maxBarH).coerceAtLeast(2f)
        val barColorTop = resolveColorFromPalette(
            colors,
            (i.toFloat() / count) * colors.size + timeSec * 0.4f,
            paletteConfig.useAllShades
        )
        val barColorBottom = resolveColorFromPalette(
            colors,
            (i.toFloat() / count) * colors.size + 1.5f + timeSec * 0.4f,
            paletteConfig.useAllShades
        )

        // Main rising glowing bar
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White, barColorTop, barColorBottom),
                startY = baselineY - barH,
                endY = baselineY
            ),
            topLeft = Offset(x, baselineY - barH),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(barW * 0.35f, barW * 0.35f)
        )

        // Peak-hold cap
        val peakY = baselineY - peakVal * maxBarH - 8f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(x, peakY),
            size = Size(barW, 6f),
            cornerRadius = CornerRadius(3f, 3f)
        )

        // Mirror floor reflection
        val mirrorH = (raw * mirrorMaxH).coerceAtLeast(2f)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(barColorBottom.copy(alpha = 0.55f), Color.Transparent),
                startY = baselineY + 4f,
                endY = baselineY + 4f + mirrorH
            ),
            topLeft = Offset(x, baselineY + 4f),
            size = Size(barW, mirrorH),
            cornerRadius = CornerRadius(barW * 0.25f, barW * 0.25f)
        )
    }

    // Glowing horizon rail
    drawLine(
        color = Color.White.copy(alpha = 0.55f + frame.bass * 0.45f),
        start = Offset(sidePad, baselineY + 2f),
        end = Offset(size.width - sidePad, baselineY + 2f),
        strokeWidth = 3f
    )
}

fun DrawScope.drawGradSpiralMode(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    // Rotating full-screen vivid conic backdrop
    val diag = hypot(size.width, size.height)
    val sweepColors = if (colors.size >= 2) colors + colors.first() else DEFAULT_GRAD_SWEEP_COLORS
    rotate(degrees = (timeSec * 50f * speedFactor) % 360f, pivot = center) {
        drawRect(
            brush = Brush.sweepGradient(colors = sweepColors, center = center),
            topLeft = Offset(center.x - diag, center.y - diag),
            size = Size(diag * 2f, diag * 2f)
        )
    }

    // Hypnotic multi-arm neon spirals spinning rapidly on beat
    val arms = 6
    val maxR = diag * 0.58f
    val spin = timeSec * 4.2f * speedFactor + frame.beatCount * 0.35f

    for (arm in 0 until arms) {
        coreScratchPath.reset()
        val armAngleOffset = arm * (2f * PI.toFloat() / arms)
        val steps = 60
        for (s in 0..steps) {
            val t = s.toFloat() / steps
            val r = t * maxR
            val theta = armAngleOffset + t * 9.5f - spin
            val x = center.x + cos(theta) * r
            val y = center.y + sin(theta) * r
            if (s == 0) coreScratchPath.moveTo(x, y) else coreScratchPath.lineTo(x, y)
        }
        val armColor = resolveColorFromPalette(colors, arm.toFloat() + frame.beatCount * 0.5f, paletteConfig.useAllShades)
        drawPath(
            path = coreScratchPath,
            color = lerp(armColor, Color.White, 0.35f + frame.beatIntensity * 0.4f),
            style = Stroke(width = 14f + frame.bass * 18f, cap = StrokeCap.Round)
        )
    }

    // Hypnotic center vortex
    val vortexR = (size.minDimension * (0.15f + frame.bass * 0.16f)).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color.White.copy(alpha = 0.25f), Color.Transparent),
            center = center,
            radius = vortexR
        ),
        radius = vortexR,
        center = center
    )
}

fun DrawScope.drawTilesMode(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    colors: List<Color>,
    paletteConfig: ColorPaletteConfig,
    speedFactor: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    drawRect(color = Color.Black)
    val cols = 6
    val rows = max(8, ((size.height / size.width) * cols).toInt().coerceIn(7, 14))
    val gap = 6f
    val tileW = ((size.width - gap * (cols + 1)) / cols).coerceAtLeast(2f)
    val tileH = ((size.height - gap * (rows + 1)) / rows).coerceAtLeast(2f)
    val bevelW = (tileW - 6f).coerceAtLeast(1f)
    val topBevelH = (tileH * 0.22f).coerceAtLeast(1f)
    val bottomBevelH = (tileH * 0.18f).coerceAtLeast(1f)
    val tileCorner = CornerRadius(10f, 10f)
    val bevelCorner = CornerRadius(6f, 6f)

    val waveT = timeSec * 3.8f * speedFactor
    val beatShift = frame.beatCount.toFloat()
    val bandCount = frame.bands.size.coerceAtLeast(1)

    for (r in 0 until rows) {
        val dy = r - (rows - 1) / 2f
        val y = gap + r * (tileH + gap)
        for (c in 0 until cols) {
            val x = gap + c * (tileW + gap)
            val dx = c - (cols - 1) / 2f
            val dist = hypot(dx, dy)

            val wave = 0.5f + 0.5f * sin(dist * 0.85f - waveT)
            val bandIdx = (r * cols + c) % bandCount
            val energy = (0.35f + wave * 0.4f + frame.bands[bandIdx] * 0.45f + frame.beatIntensity * 0.3f).coerceIn(0.18f, 1f)

            val sideOffset = if (paletteConfig.alternateLeftRight && c >= cols / 2) colors.size / 2f else 0f
            val tileColor = resolveColorFromPalette(
                colors,
                (c + r) * 0.45f + beatShift + sideOffset,
                paletteConfig.useAllShades
            )
            val litColor = lerp(tileColor, Color.White, if (energy > 0.88f) 0.45f else 0f)

            // High-FPS solid tile body + 3D top specular bevel & bottom depth edge (zero per-tile shaders)
            drawRoundRect(
                color = litColor.copy(alpha = energy),
                topLeft = Offset(x, y),
                size = Size(tileW, tileH),
                cornerRadius = tileCorner
            )
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.22f),
                topLeft = Offset(x + 3f, y + tileH - bottomBevelH - 2f),
                size = Size(bevelW, bottomBevelH),
                cornerRadius = bevelCorner
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.30f * energy),
                topLeft = Offset(x + 3f, y + 3f),
                size = Size(bevelW, topBevelH),
                cornerRadius = bevelCorner
            )
        }
    }
}
