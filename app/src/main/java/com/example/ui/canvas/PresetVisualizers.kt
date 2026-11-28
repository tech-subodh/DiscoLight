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
import com.example.data.PresetLightPattern
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val presetScratchPath = Path()
private val AURORA_BG_COLORS = listOf(Color(0xFF020410), Color(0xFF060B22), Color(0xFF030510))
private val AURORA_CURTAIN_COLORS = listOf(
    Color(0xFF00FF87),
    Color(0xFF00E5FF),
    Color(0xFF8C00FF),
    Color(0xFF00FFA3)
)
private val OCEAN_BG_COLORS = listOf(
    Color(0xFF001133),
    Color(0xFF003380),
    Color(0xFF0077CC),
    Color(0xFF002244)
)
private val CYBER_STROBE_PALETTE = listOf(
    Color(0xFFFFEA00),
    Color(0xFF00F0FF),
    Color(0xFFFF00AA),
    Color(0xFF76FF03)
)

/**
 * 60 FPS bespoke Canvas visualizers for each curated PresetLightPattern
 * ('Police', 'Fire', 'Sunset', 'Neon Pulse', 'Aurora', 'Ocean Wave', 'Cyber Strobe', 'Candlelight').
 */
fun DrawScope.drawPresetLightPattern(
    preset: PresetLightPattern,
    timeSec: Float,
    frame: AudioAnalysisFrame,
    speedFactor: Float
) {
    if (size.width <= 1f || size.height <= 1f) return
    when (preset) {
        PresetLightPattern.POLICE -> drawPolicePreset(timeSec, frame, speedFactor)
        PresetLightPattern.FIRE -> drawFirePreset(timeSec, frame, speedFactor)
        PresetLightPattern.SUNSET -> drawSunsetPreset(timeSec, frame, speedFactor)
        PresetLightPattern.NEON_PULSE -> drawNeonPulsePreset(timeSec, frame, speedFactor)
        PresetLightPattern.AURORA -> drawAuroraPreset(timeSec, frame, speedFactor)
        PresetLightPattern.OCEAN_WAVE -> drawOceanWavePreset(timeSec, frame, speedFactor)
        PresetLightPattern.CYBER_STROBE -> drawCyberStrobePreset(timeSec, frame, speedFactor)
        PresetLightPattern.CANDLELIGHT -> drawCandlelightPreset(timeSec, frame, speedFactor)
    }
}

/**
 * Smoothly interpolates between two preset color palettes during a preset cross-fade transition
 * so custom visualizer shapes also transition without abrupt color jumps.
 */
fun blendPresetPaletteColors(
    fromPreset: PresetLightPattern?,
    toPreset: PresetLightPattern,
    progress: Float
): List<Color> {
    if (fromPreset == null || fromPreset == toPreset || progress >= 0.999f) {
        return toPreset.previewColors
    }
    val t = progress.coerceIn(0f, 1f)
    val fromColors = fromPreset.previewColors
    val toColors = toPreset.previewColors
    val count = maxOf(fromColors.size, toColors.size)
    return List(count) { idx ->
        val cFrom = fromColors[idx % fromColors.size]
        val cTo = toColors[idx % toColors.size]
        lerp(cFrom, cTo, t)
    }
}

private fun DrawScope.drawPolicePreset(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    speedFactor: Float
) {
    // Classic rapid double-burst alternating red / blue cruiser lightbar
    val tempo = timeSec * (3.2f + speedFactor * 3.8f)
    val phase = (tempo.toInt() % 6 + 6) % 6
    val frac = tempo - tempo.toInt()
    val redHot = phase == 0 || phase == 2
    val blueHot = phase == 3 || phase == 5
    val burstAlpha = (0.72f + 0.28f * (1f - frac) + frame.beatIntensity * 0.25f).coerceIn(0f, 1f)
    val halfH = size.height / 2f

    // Top crimson bank
    drawRect(
        color = if (redHot) Color(0xFFFF0026).copy(alpha = burstAlpha) else Color(0xFF180006),
        topLeft = Offset.Zero,
        size = Size(size.width, halfH)
    )
    // Bottom cobalt bank
    drawRect(
        color = if (blueHot) Color(0xFF0055FF).copy(alpha = burstAlpha) else Color(0xFF000B24),
        topLeft = Offset(0f, halfH),
        size = Size(size.width, halfH)
    )

    // Twin optical reflector flares
    if (redHot) {
        val cTop = Offset(size.width * 0.5f, halfH * 0.5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.92f), Color(0xFFFF1744).copy(alpha = 0.7f), Color.Transparent),
                center = cTop,
                radius = size.minDimension * 0.72f
            ),
            radius = size.minDimension * 0.72f,
            center = cTop
        )
    }
    if (blueHot) {
        val cBot = Offset(size.width * 0.5f, halfH * 1.5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.92f), Color(0xFF2979FF).copy(alpha = 0.72f), Color.Transparent),
                center = cBot,
                radius = size.minDimension * 0.72f
            ),
            radius = size.minDimension * 0.72f,
            center = cBot
        )
    }

    // Center white divider flash on transitions
    val dividerAlpha = if (redHot || blueHot) 0.55f else 0.14f
    drawLine(
        color = Color.White.copy(alpha = dividerAlpha),
        start = Offset(0f, halfH),
        end = Offset(size.width, halfH),
        strokeWidth = 5f + frame.bass * 10f
    )
}

private fun DrawScope.drawFirePreset(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    speedFactor: Float
) {
    val t = timeSec * (1.2f + speedFactor * 1.4f)
    val flicker = (0.76f + 0.14f * sin(t * 7.3f) + 0.10f * cos(t * 13.1f) + frame.bass * 0.22f)
        .coerceIn(0.48f, 1f)

    // Deep charred amber-to-crimson hearth backdrop
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0A0200),
                Color(0xFF420A00),
                Color(0xFFB71C1C).copy(alpha = 0.85f * flicker),
                Color(0xFFFF5500).copy(alpha = flicker),
                Color(0xFFFFB703).copy(alpha = flicker)
            )
        )
    )

    // Multi-layered dancing flame tongues rising from the bottom
    val flameCount = 7
    for (i in 0 until flameCount) {
        val normX = (i + 0.5f) / flameCount.toFloat()
        val sway = sin(t * (2.6f + i * 0.45f) + i * 1.7f) * size.width * 0.08f
        val flameH = size.height * (0.48f + 0.22f * abs(sin(t * 2.1f + i * 1.3f)) + frame.bass * 0.18f)
        val baseX = normX * size.width
        val tip = Offset(baseX + sway, size.height - flameH)
        val width = size.width * (0.24f + (i % 3) * 0.06f)

        presetScratchPath.reset()
        presetScratchPath.moveTo(baseX - width * 0.55f, size.height + 20f)
        presetScratchPath.quadraticTo(
            baseX - width * 0.35f + sway * 0.4f,
            size.height - flameH * 0.52f,
            tip.x,
            tip.y
        )
        presetScratchPath.quadraticTo(
            baseX + width * 0.35f + sway * 0.4f,
            size.height - flameH * 0.48f,
            baseX + width * 0.55f,
            size.height + 20f
        )
        presetScratchPath.close()

        val flameColor = when (i % 3) {
            0 -> Color(0xFFFF3D00)
            1 -> Color(0xFFFF8F00)
            else -> Color(0xFFFFEA00)
        }
        drawPath(
            path = presetScratchPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    flameColor.copy(alpha = 0.08f),
                    flameColor.copy(alpha = 0.78f * flicker),
                    Color(0xFFFFF59D).copy(alpha = 0.90f * flicker)
                ),
                startY = tip.y,
                endY = size.height
            )
        )
    }

    // Glowing white-gold heart at bottom center
    val coreCenter = Offset(size.width * 0.5f, size.height * 0.92f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF9C4).copy(alpha = 0.92f * flicker),
                Color(0xFFFF9100).copy(alpha = 0.70f * flicker),
                Color.Transparent
            ),
            center = coreCenter,
            radius = size.maxDimension * (0.48f + frame.bass * 0.14f)
        ),
        radius = size.maxDimension * 0.62f,
        center = coreCenter
    )

    // Rising glowing sparks / embers
    val sparkCount = 18
    for (s in 0 until sparkCount) {
        val progress = ((t * (0.35f + (s % 5) * 0.09f) + s * 0.19f) % 1f)
        val sx = size.width * ((s * 0.37f + 0.12f) % 0.88f + 0.06f) +
            sin(progress * 8f + s) * size.width * 0.045f
        val sy = size.height * (1.02f - progress * 0.95f)
        val alpha = ((1f - progress) * flicker).coerceIn(0f, 1f)
        val r = (3.5f + (s % 3) * 2.2f) * (1f - progress * 0.5f)
        drawCircle(
            color = lerp(Color(0xFFFFEA00), Color(0xFFFF3D00), progress).copy(alpha = alpha),
            radius = r,
            center = Offset(sx, sy)
        )
    }
}

private fun DrawScope.drawSunsetPreset(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    speedFactor: Float
) {
    val t = timeSec * (0.35f + speedFactor * 0.45f)
    val drift = 0.5f + 0.5f * sin(t)

    val duskTop = lerp(Color(0xFF240046), Color(0xFF4A0E5C), drift)
    val midViolet = lerp(Color(0xFF7B2CBF), Color(0xFFC9184A), drift)
    val coralBand = lerp(Color(0xFFFF007F), Color(0xFFFF4D6D), 1f - drift)
    val horizonOrange = lerp(Color(0xFFFF6B35), Color(0xFFFF9E00), drift)
    val goldenGlow = Color(0xFFFFD166)

    // Lush horizon sky gradient
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                duskTop,
                midViolet,
                coralBand,
                horizonOrange,
                goldenGlow,
                Color(0xFF2B0A3D)
            )
        )
    )

    // Radiant setting sun orb resting near horizon with beat breath
    val horizonY = size.height * (0.58f + 0.03f * sin(t * 0.7f))
    val sunCenter = Offset(size.width * 0.5f, horizonY - size.minDimension * 0.08f)
    val sunRadius = size.minDimension * (0.24f + frame.bass * 0.06f)

    // Solar atmospheric bloom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF3B0).copy(alpha = 0.92f),
                Color(0xFFFF9F1C).copy(alpha = 0.65f),
                Color(0xFFFF007F).copy(alpha = 0.24f),
                Color.Transparent
            ),
            center = sunCenter,
            radius = sunRadius * 2.6f
        ),
        radius = sunRadius * 2.6f,
        center = sunCenter
    )

    // Warm sun disc with subtle synthwave horizontal shimmer bands
    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFF8D6), Color(0xFFFFB703), Color(0xFFFF4D6D)),
            startY = sunCenter.y - sunRadius,
            endY = sunCenter.y + sunRadius
        ),
        radius = sunRadius,
        center = sunCenter
    )

    // Horizon water shimmer reflection below horizonY
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFF4D6D).copy(alpha = 0.45f),
                Color(0xFF3C096C).copy(alpha = 0.85f),
                Color(0xFF10002B)
            ),
            startY = horizonY,
            endY = size.height
        ),
        topLeft = Offset(0f, horizonY),
        size = Size(size.width, size.height - horizonY)
    )

    val waveLines = 10
    for (w in 0 until waveLines) {
        val frac = (w + 0.5f) / waveLines
        val y = horizonY + frac * (size.height - horizonY) * 0.9f
        val halfSpan = size.width * (0.42f * (1f - frac * 0.55f) + 0.04f * sin(t * 2.4f + w))
        val shift = sin(t * 1.9f + w * 0.9f) * size.width * 0.04f
        drawLine(
            color = lerp(Color(0xFFFFE599), Color(0xFFFF4D6D), frac).copy(alpha = (0.72f - frac * 0.45f).coerceIn(0.15f, 0.85f)),
            start = Offset(center.x - halfSpan + shift, y),
            end = Offset(center.x + halfSpan + shift, y),
            strokeWidth = (9f * (1f - frac * 0.5f) + frame.bass * 4f).coerceAtLeast(2.5f),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawNeonPulsePreset(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    speedFactor: Float
) {
    drawRect(color = Color(0xFF04020C))
    val t = timeSec * (1.1f + speedFactor * 1.6f)
    val pulse = (0.55f + 0.45f * sin(t * 2.4f) + frame.beatIntensity * 0.45f).coerceIn(0f, 1f)

    // Ambient plasma backdrop
    val primary = lerp(Color(0xFF00F0FF), Color(0xFFFF1E8E), 0.5f + 0.5f * sin(t * 0.65f))
    val secondary = lerp(Color(0xFFA855F7), Color(0xFF00F0FF), 0.5f + 0.5f * cos(t * 0.55f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.52f * pulse),
                secondary.copy(alpha = 0.24f),
                Color.Transparent
            ),
            center = center,
            radius = size.maxDimension * (0.58f + frame.bass * 0.22f)
        ),
        radius = size.maxDimension * 0.85f,
        center = center
    )

    // Concentric expanding neon shockwave rings
    val ringCount = 6
    val maxR = size.maxDimension * 0.76f
    for (i in 0 until ringCount) {
        val phase = ((t * 0.55f + i.toFloat() / ringCount) % 1f)
        val r = size.minDimension * 0.08f + phase * maxR
        val ringColor = when (i % 3) {
            0 -> Color(0xFF00F0FF)
            1 -> Color(0xFFFF1E8E)
            else -> Color(0xFFA855F7)
        }
        val alpha = ((1f - phase) * (0.72f + frame.beatIntensity * 0.28f)).coerceIn(0f, 1f)

        // Outer bloom stroke
        drawCircle(
            color = ringColor.copy(alpha = alpha * 0.38f),
            radius = r,
            center = center,
            style = Stroke(width = 24f * (1f - phase * 0.5f) + frame.bass * 12f)
        )
        // Sharp neon core stroke
        drawCircle(
            color = lerp(ringColor, Color.White, 0.35f).copy(alpha = alpha),
            radius = r,
            center = center,
            style = Stroke(width = 6f + frame.bass * 6f)
        )
    }

    // Incandescent electric center orb
    val coreR = size.minDimension * (0.14f + frame.bass * 0.12f + pulse * 0.06f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, primary, secondary.copy(alpha = 0.35f), Color.Transparent),
            center = center,
            radius = coreR * 2.1f
        ),
        radius = coreR * 2.1f,
        center = center
    )
}

private fun DrawScope.drawAuroraPreset(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    speedFactor: Float
) {
    val t = timeSec * (0.45f + speedFactor * 0.55f)
    drawRect(
        brush = Brush.verticalGradient(colors = AURORA_BG_COLORS)
    )

    // Flowing northern-lights ribbons (reusing single scratch Path)
    for (c in AURORA_CURTAIN_COLORS.indices) {
        val baseY = size.height * (0.24f + c * 0.16f)
        val bandH = size.height * (0.24f + frame.bass * 0.10f)
        presetScratchPath.reset()
        val steps = 18
        for (s in 0..steps) {
            val x = (s.toFloat() / steps) * size.width
            val wave = sin(s * 0.42f + t * (1.2f + c * 0.25f) + c * 1.4f) * size.height * 0.08f
            val y = baseY + wave
            if (s == 0) presetScratchPath.moveTo(x, y) else presetScratchPath.lineTo(x, y)
        }
        for (s in steps downTo 0) {
            val x = (s.toFloat() / steps) * size.width
            val wave = cos(s * 0.36f - t * (1.0f + c * 0.2f) + c) * size.height * 0.06f
            presetScratchPath.lineTo(x, baseY + bandH + wave)
        }
        presetScratchPath.close()
        drawPath(
            path = presetScratchPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    AURORA_CURTAIN_COLORS[c].copy(alpha = 0.55f + frame.energy * 0.28f),
                    Color.Transparent
                ),
                startY = baseY - size.height * 0.1f,
                endY = baseY + bandH + size.height * 0.1f
            )
        )
    }
}

private fun DrawScope.drawOceanWavePreset(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    speedFactor: Float
) {
    val t = timeSec * (0.75f + speedFactor * 0.95f)
    drawRect(
        brush = Brush.verticalGradient(colors = OCEAN_BG_COLORS)
    )

    val layers = 6
    for (l in 0 until layers) {
        val frac = l.toFloat() / layers
        val baseY = size.height * (0.22f + frac * 0.68f)
        val amp = size.height * (0.045f + frame.bass * 0.045f)
        presetScratchPath.reset()
        presetScratchPath.moveTo(0f, size.height)
        val steps = 20
        for (s in 0..steps) {
            val x = (s.toFloat() / steps) * size.width
            val y = baseY + sin(s * 0.48f + t * (1.3f + l * 0.22f) + l * 1.1f) * amp
            presetScratchPath.lineTo(x, y)
        }
        presetScratchPath.lineTo(size.width, size.height)
        presetScratchPath.close()

        val waveCol = lerp(Color(0xFF00FFC8), Color(0xFF0038FF), frac)
        drawPath(
            path = presetScratchPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.35f + frame.beatIntensity * 0.25f),
                    waveCol.copy(alpha = 0.72f),
                    Color(0xFF000C26).copy(alpha = 0.85f)
                ),
                startY = baseY - amp,
                endY = size.height
            )
        )
    }
}

private fun DrawScope.drawCyberStrobePreset(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    speedFactor: Float
) {
    val stepRate = 2.6f + speedFactor * 4.4f
    val step = (timeSec * stepRate).toInt()
    val frac = (timeSec * stepRate) - step
    val punch = ((1f - frac * 1.35f).coerceIn(0.12f, 1f) + frame.beatIntensity * 0.35f).coerceIn(0f, 1f)

    val cA = CYBER_STROBE_PALETTE[(step % CYBER_STROBE_PALETTE.size + CYBER_STROBE_PALETTE.size) % CYBER_STROBE_PALETTE.size]
    val cB = CYBER_STROBE_PALETTE[((step + 1) % CYBER_STROBE_PALETTE.size + CYBER_STROBE_PALETTE.size) % CYBER_STROBE_PALETTE.size]

    drawRect(color = Color(0xFF05050C))
    presetScratchPath.reset()
    presetScratchPath.moveTo(0f, 0f)
    presetScratchPath.lineTo(size.width, 0f)
    presetScratchPath.lineTo(0f, size.height)
    presetScratchPath.close()
    drawPath(presetScratchPath, color = lerp(cA, Color.White, if (punch > 0.85f) 0.45f else 0f).copy(alpha = punch))

    presetScratchPath.reset()
    presetScratchPath.moveTo(size.width, 0f)
    presetScratchPath.lineTo(size.width, size.height)
    presetScratchPath.lineTo(0f, size.height)
    presetScratchPath.close()
    drawPath(presetScratchPath, color = cB.copy(alpha = punch * 0.78f))

    drawLine(
        color = Color.White.copy(alpha = 0.9f * punch),
        start = Offset(size.width, 0f),
        end = Offset(0f, size.height),
        strokeWidth = 8f + 14f * punch
    )
}

private fun DrawScope.drawCandlelightPreset(
    timeSec: Float,
    frame: AudioAnalysisFrame,
    speedFactor: Float
) {
    val t = timeSec * (0.9f + speedFactor * 0.65f)
    val breath = (0.78f +
        0.09f * sin(t * 4.7f) +
        0.06f * sin(t * 9.3f + 0.8f) +
        0.04f * cos(t * 15.1f) +
        frame.energy * 0.14f).coerceIn(0.55f, 1f)

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF120600),
                Color(0xFF4F1D00).copy(alpha = breath),
                Color(0xFFD95D00).copy(alpha = breath),
                Color(0xFFFFB703).copy(alpha = breath)
            )
        )
    )

    val swayX = sin(t * 2.8f) * size.width * 0.035f
    val flameCenter = Offset(center.x + swayX, size.height * 0.56f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFBE6).copy(alpha = 0.96f * breath),
                Color(0xFFFFD166).copy(alpha = 0.82f * breath),
                Color(0xFFFF7B00).copy(alpha = 0.42f * breath),
                Color.Transparent
            ),
            center = flameCenter,
            radius = size.maxDimension * (0.55f + 0.06f * breath)
        ),
        radius = size.maxDimension * 0.68f,
        center = flameCenter
    )
}
