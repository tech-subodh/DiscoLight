package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.DiscoMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NeonModeIcon(
    mode: DiscoMode,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp
) {
    Canvas(modifier = modifier.size(size)) {
        if (this.size.width <= 1f || this.size.height <= 1f) return@Canvas
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = (this.size.minDimension * 0.40f).coerceAtLeast(1f)
        val haloRadius = (this.size.minDimension * 0.56f).coerceAtLeast(1f)

        // Layered AMOLED neon bloom halo behind icon
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    mode.accentColor.copy(alpha = 0.44f),
                    mode.accentColor.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = haloRadius
            ),
            radius = haloRadius,
            center = Offset(cx, cy)
        )

        when (mode) {
            DiscoMode.MIC_VISUALIZER -> drawMicVisualizerIcon(cx, cy, r)
            DiscoMode.STROBE -> drawStrobeIcon(cx, cy, r)
            DiscoMode.PRESETS -> drawPresetsIcon(cx, cy, r)
            DiscoMode.SOUNDBOARD -> drawSoundboardIcon(cx, cy, r)
            DiscoMode.DJ_LIGHT -> drawDjLightIcon(cx, cy, r)
            DiscoMode.PARTY_LIGHT -> drawPartyLightIcon(cx, cy, r)
            DiscoMode.PATTERN_EDITOR -> drawPatternEditorIcon(cx, cy, r)
            DiscoMode.RAINBOW -> drawRainbowOrbIcon(cx, cy, r)
            DiscoMode.ECLIPSE -> drawEclipseIcon(cx, cy, r)
            DiscoMode.SPECIAL_FX -> drawStarburstIcon(cx, cy, r)
            DiscoMode.RAVE -> drawRaveBeamsIcon(cx, cy, r)
            DiscoMode.SPECTRUM -> drawSpectrumBarsIcon(cx, cy, r)
            DiscoMode.GRAD -> drawSpiralIcon(cx, cy, r)
            DiscoMode.TILES -> drawTilesCubeIcon(cx, cy, r)
            DiscoMode.SHAKE -> drawShakeIcon(cx, cy, r)
            DiscoMode.SYNC -> drawSyncPhonesIcon(cx, cy, r)
            DiscoMode.SIREN -> drawSirenIcon(cx, cy, r)
            DiscoMode.OPTIONS -> drawOptionsGearIcon(cx, cy, r)
        }
    }
}

private fun DrawScope.drawNeonLine(
    color: Color,
    start: Offset,
    end: Offset,
    coreWidth: Float
) {
    drawLine(
        color = color.copy(alpha = 0.35f),
        start = start,
        end = end,
        strokeWidth = coreWidth * 2.5f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = start,
        end = end,
        strokeWidth = coreWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.White.copy(alpha = 0.8f),
        start = start,
        end = end,
        strokeWidth = coreWidth * 0.35f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawStrobeIcon(cx: Float, cy: Float, r: Float) {
    // Glowing outer neon halo ring
    drawCircle(
        color = Color(0xFFFF1E8E).copy(alpha = 0.35f),
        radius = r * 1.04f,
        center = Offset(cx, cy),
        style = Stroke(width = 10f)
    )
    drawCircle(
        color = Color(0xFFFF4DA6),
        radius = r * 1.04f,
        center = Offset(cx, cy),
        style = Stroke(width = 3.5f)
    )
    // Bright incandescent strobe orb core
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFFF6EC7), Color(0xFFFF1E8E)),
            center = Offset(cx, cy),
            radius = r * 0.72f
        ),
        radius = r * 0.72f,
        center = Offset(cx, cy)
    )
    // 4 strobe star spikes
    for (i in 0 until 4) {
        val a = i * (PI / 2.0)
        drawNeonLine(
            color = Color(0xFFFF77C6),
            start = Offset(cx + cos(a).toFloat() * r * 0.82f, cy + sin(a).toFloat() * r * 0.82f),
            end = Offset(cx + cos(a).toFloat() * r * 1.22f, cy + sin(a).toFloat() * r * 1.22f),
            coreWidth = 3.2f
        )
    }
}

private fun DrawScope.drawDjLightIcon(cx: Float, cy: Float, r: Float) {
    val trussY = cy - r * 0.82f
    // Crossing volumetric DJ spotlight cones
    val leftOrigin = Offset(cx - r * 0.68f, trussY + r * 0.08f)
    val rightOrigin = Offset(cx + r * 0.68f, trussY + r * 0.08f)

    val leftBeam = Path().apply {
        moveTo(leftOrigin.x, leftOrigin.y)
        lineTo(cx + r * 0.08f, cy + r * 0.92f)
        lineTo(cx + r * 0.66f, cy + r * 0.72f)
        close()
    }
    drawPath(
        path = leftBeam,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF00F0FF).copy(alpha = 0.85f), Color(0xFF00F0FF).copy(alpha = 0.08f)),
            start = leftOrigin,
            end = Offset(cx + r * 0.35f, cy + r * 0.82f)
        )
    )

    val rightBeam = Path().apply {
        moveTo(rightOrigin.x, rightOrigin.y)
        lineTo(cx - r * 0.66f, cy + r * 0.72f)
        lineTo(cx - r * 0.08f, cy + r * 0.92f)
        close()
    }
    drawPath(
        path = rightBeam,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFF2EE6).copy(alpha = 0.88f), Color(0xFFFF2EE6).copy(alpha = 0.08f)),
            start = rightOrigin,
            end = Offset(cx - r * 0.35f, cy + r * 0.82f)
        )
    )

    // Overhead DJ truss rail
    drawNeonLine(
        color = Color(0xFF00F0FF),
        start = Offset(cx - r * 0.95f, trussY),
        end = Offset(cx + r * 0.95f, trussY),
        coreWidth = 3.6f
    )

    // 3 glowing moving-head lenses on the truss
    val lenses = listOf(
        Pair(leftOrigin, Color(0xFF00F0FF)),
        Pair(Offset(cx, trussY + r * 0.08f), Color(0xFFFFEA00)),
        Pair(rightOrigin, Color(0xFFFF2EE6))
    )
    lenses.forEach { (pos, col) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, col, Color.Transparent),
                center = pos,
                radius = r * 0.28f
            ),
            radius = r * 0.28f,
            center = pos
        )
    }

    // Illuminated DJ turntable deck ring at bottom center
    val deckCenter = Offset(cx, cy + r * 0.44f)
    val deckR = r * 0.52f
    drawCircle(
        color = Color(0xFF090914),
        radius = deckR,
        center = deckCenter
    )
    drawCircle(
        brush = Brush.sweepGradient(
            colors = listOf(Color(0xFFFF2EE6), Color(0xFF00F0FF), Color(0xFFFFEA00), Color(0xFFFF2EE6)),
            center = deckCenter
        ),
        radius = deckR,
        center = deckCenter,
        style = Stroke(width = 4.6f)
    )
    drawCircle(
        color = Color.White,
        radius = deckR * 0.24f,
        center = deckCenter
    )
}

private fun DrawScope.drawPartyLightIcon(cx: Float, cy: Float, r: Float) {
    val domeCenter = Offset(cx, cy - r * 0.08f)
    val domeR = r * 0.66f

    // Festive colorful rays shooting out of crystal party bulb
    val rayColors = listOf(
        Color(0xFFFF1E8E),
        Color(0xFFFF9E00),
        Color(0xFFFFEA00),
        Color(0xFF00FFA3),
        Color(0xFF00F0FF),
        Color(0xFFA855F7)
    )
    for (i in 0 until 6) {
        val deg = -165.0 + i * 30.0
        val rad = deg * PI / 180.0
        drawNeonLine(
            color = rayColors[i],
            start = Offset(
                domeCenter.x + cos(rad).toFloat() * domeR * 1.04f,
                domeCenter.y + sin(rad).toFloat() * domeR * 1.04f
            ),
            end = Offset(
                domeCenter.x + cos(rad).toFloat() * r * 1.18f,
                domeCenter.y + sin(rad).toFloat() * r * 1.18f
            ),
            coreWidth = 3.2f
        )
    }

    // Glowing RGB crystal bulb dome
    drawCircle(
        brush = Brush.sweepGradient(
            colors = listOf(
                Color(0xFFFF1E8E),
                Color(0xFFFF9E00),
                Color(0xFFFFEA00),
                Color(0xFF00F0FF),
                Color(0xFFA855F7),
                Color(0xFFFF1E8E)
            ),
            center = domeCenter
        ),
        radius = domeR,
        center = domeCenter
    )
    // Crystal facet sparkle lines
    for (i in 0 until 3) {
        val rad = i * (PI / 3.0)
        drawLine(
            color = Color.White.copy(alpha = 0.72f),
            start = Offset(
                domeCenter.x - cos(rad).toFloat() * domeR * 0.85f,
                domeCenter.y - sin(rad).toFloat() * domeR * 0.85f
            ),
            end = Offset(
                domeCenter.x + cos(rad).toFloat() * domeR * 0.85f,
                domeCenter.y + sin(rad).toFloat() * domeR * 0.85f
            ),
            strokeWidth = 2.4f
        )
    }
    drawCircle(
        color = Color.White,
        radius = domeR * 0.28f,
        center = domeCenter
    )

    // Sleek party bulb base socket
    drawRoundRect(
        color = Color(0xFFFFD600),
        topLeft = Offset(cx - r * 0.44f, cy + r * 0.52f),
        size = Size(r * 0.88f, r * 0.28f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.85f),
        topLeft = Offset(cx - r * 0.30f, cy + r * 0.78f),
        size = Size(r * 0.60f, r * 0.16f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Floating neon confetti dots
    drawCircle(color = Color(0xFF00F0FF), radius = 3.6f, center = Offset(cx - r * 0.92f, cy + r * 0.38f))
    drawCircle(color = Color(0xFFFF1E8E), radius = 3.6f, center = Offset(cx + r * 0.92f, cy + r * 0.32f))
    drawCircle(color = Color(0xFFFFEA00), radius = 3.2f, center = Offset(cx + r * 0.78f, cy + r * 0.78f))
}

private fun DrawScope.drawRainbowOrbIcon(cx: Float, cy: Float, r: Float) {
    // Outer prismatic halo
    drawCircle(
        brush = Brush.sweepGradient(
            colors = listOf(
                Color(0xFFFF1744),
                Color(0xFFFF9100),
                Color(0xFFFFEA00),
                Color(0xFF00E676),
                Color(0xFF00F0FF),
                Color(0xFF7C4DFF),
                Color(0xFFFF1E8E),
                Color(0xFFFF1744)
            ),
            center = Offset(cx, cy)
        ),
        radius = r * 1.02f,
        center = Offset(cx, cy),
        alpha = 0.38f
    )
    // Vivid multi-color orb
    drawCircle(
        brush = Brush.sweepGradient(
            colors = listOf(
                Color(0xFFFF1744),
                Color(0xFFFF9100),
                Color(0xFFFFEA00),
                Color(0xFF00E676),
                Color(0xFF00F0FF),
                Color(0xFF7C4DFF),
                Color(0xFFFF1E8E),
                Color(0xFFFF1744)
            ),
            center = Offset(cx, cy)
        ),
        radius = r * 0.88f,
        center = Offset(cx, cy)
    )
    // Glass specular highlight
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.92f), Color.Transparent),
            center = Offset(cx - r * 0.28f, cy - r * 0.28f),
            radius = r * 0.54f
        ),
        radius = r * 0.88f,
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawEclipseIcon(cx: Float, cy: Float, r: Float) {
    // Glowing outer corona ring
    drawCircle(
        brush = Brush.sweepGradient(
            colors = listOf(Color(0xFFA855F7), Color(0xFF00F0FF), Color(0xFFFF1E8E), Color(0xFFA855F7)),
            center = Offset(cx, cy)
        ),
        radius = r * 0.95f,
        center = Offset(cx, cy),
        style = Stroke(width = 12f),
        alpha = 0.4f
    )
    drawCircle(
        brush = Brush.sweepGradient(
            colors = listOf(Color(0xFFA855F7), Color(0xFF00F0FF), Color(0xFFFF1E8E), Color(0xFFA855F7)),
            center = Offset(cx, cy)
        ),
        radius = r * 0.94f,
        center = Offset(cx, cy),
        style = Stroke(width = 5.5f)
    )
    // Pure AMOLED shadow disc creating crescent glow
    drawCircle(
        color = Color(0xFF05050A),
        radius = r * 0.74f,
        center = Offset(cx - r * 0.16f, cy - r * 0.08f)
    )
    // Diamond-ring flare
    val flare = Offset(cx + r * 0.66f, cy - r * 0.46f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFF00F0FF), Color.Transparent),
            center = flare,
            radius = r * 0.44f
        ),
        radius = r * 0.44f,
        center = flare
    )
}

private fun DrawScope.drawStarburstIcon(cx: Float, cy: Float, r: Float) {
    val path = Path()
    val spikes = 8
    for (i in 0 until spikes * 2) {
        val rad = if (i % 2 == 0) r * 1.08f else r * 0.34f
        val angle = i * PI / spikes - PI / 2.0
        val x = cx + cos(angle).toFloat() * rad
        val y = cy + sin(angle).toFloat() * rad
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(
        path = path,
        color = Color(0xFFFFEA00).copy(alpha = 0.35f),
        style = Stroke(width = 8f, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFFFEA00), Color(0xFFFF6D00)),
            center = Offset(cx, cy),
            radius = r * 1.08f
        )
    )
}

private fun DrawScope.drawRaveBeamsIcon(cx: Float, cy: Float, r: Float) {
    val beamColors = listOf(Color(0xFF00FFA3), Color(0xFF00F0FF), Color(0xFFFF1E8E), Color(0xFFFFEA00))
    for (i in 0 until 8) {
        val a = i * (PI / 4.0)
        drawNeonLine(
            color = beamColors[i % beamColors.size],
            start = Offset(cx + cos(a).toFloat() * r * 0.24f, cy + sin(a).toFloat() * r * 0.24f),
            end = Offset(cx + cos(a).toFloat() * r * 1.1f, cy + sin(a).toFloat() * r * 1.1f),
            coreWidth = 4.5f
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFF00FFA3), Color.Transparent),
            center = Offset(cx, cy),
            radius = r * 0.42f
        ),
        radius = r * 0.42f,
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawSpectrumBarsIcon(cx: Float, cy: Float, r: Float) {
    val heights = floatArrayOf(0.55f, 0.94f, 0.70f, 1.0f, 0.62f)
    val colors = listOf(
        Color(0xFF00F0FF),
        Color(0xFF2979FF),
        Color(0xFFA855F7),
        Color(0xFFFF1E8E),
        Color(0xFFFFEA00)
    )
    val barWidth = r * 0.26f
    val gap = r * 0.14f
    val totalW = heights.size * barWidth + (heights.size - 1) * gap
    val startX = cx - totalW / 2f
    val bottomY = cy + r * 0.80f

    heights.forEachIndexed { idx, hFrac ->
        val h = r * 1.52f * hFrac
        val x = startX + idx * (barWidth + gap)
        drawRoundRect(
            color = colors[idx].copy(alpha = 0.35f),
            topLeft = Offset(x - 2f, bottomY - h - 2f),
            size = Size(barWidth + 4f, h + 4f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White, colors[idx]),
                startY = bottomY - h,
                endY = bottomY
            ),
            topLeft = Offset(x, bottomY - h),
            size = Size(barWidth, h),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}

private fun DrawScope.drawSpiralIcon(cx: Float, cy: Float, r: Float) {
    val path = Path()
    val turns = 2.65f
    val steps = 68
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val angle = t * turns * 2f * PI.toFloat()
        val rad = t * r * 1.04f
        val x = cx + cos(angle) * rad
        val y = cy + sin(angle) * rad
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    val sweep = Brush.sweepGradient(
        colors = listOf(Color(0xFFFF6D00), Color(0xFFFF1E8E), Color(0xFF00F0FF), Color(0xFFFFEA00), Color(0xFFFF6D00)),
        center = Offset(cx, cy)
    )
    drawPath(
        path = path,
        brush = sweep,
        alpha = 0.38f,
        style = Stroke(width = 13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        brush = sweep,
        style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawTilesCubeIcon(cx: Float, cy: Float, r: Float) {
    val grid = 3
    val cell = r * 0.52f
    val gap = r * 0.11f
    val total = grid * cell + (grid - 1) * gap
    val sx = cx - total / 2f
    val sy = cy - total / 2f
    val palette = listOf(
        Color(0xFFA6FF00), Color(0xFF00F0FF), Color(0xFFFF1E8E),
        Color(0xFFFFEA00), Color(0xFFFFFFFF), Color(0xFF7C4DFF),
        Color(0xFF00FFA3), Color(0xFFFF6D00), Color(0xFF2979FF)
    )
    for (row in 0 until grid) {
        for (col in 0 until grid) {
            val idx = row * grid + col
            val tx = sx + col * (cell + gap)
            val ty = sy + row * (cell + gap)
            drawRoundRect(
                color = palette[idx],
                topLeft = Offset(tx, ty),
                size = Size(cell, cell),
                cornerRadius = CornerRadius(4.5f, 4.5f)
            )
            // Subtle 3D top-edge highlight
            drawRoundRect(
                color = Color.White.copy(alpha = 0.35f),
                topLeft = Offset(tx + 1.5f, ty + 1.5f),
                size = Size((cell - 3f).coerceAtLeast(1f), (cell * 0.28f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
    }
}

private fun DrawScope.drawShakeIcon(cx: Float, cy: Float, r: Float) {
    val phoneW = r * 0.84f
    val phoneH = r * 1.38f
    drawRoundRect(
        color = Color(0xFFFF2442).copy(alpha = 0.35f),
        topLeft = Offset(cx - phoneW / 2f, cy - phoneH / 2f),
        size = Size(phoneW, phoneH),
        cornerRadius = CornerRadius(9f, 9f),
        style = Stroke(width = 11f)
    )
    drawRoundRect(
        color = Color(0xFFFF2442),
        topLeft = Offset(cx - phoneW / 2f, cy - phoneH / 2f),
        size = Size(phoneW, phoneH),
        cornerRadius = CornerRadius(9f, 9f),
        style = Stroke(width = 4.5f)
    )
    drawLine(
        color = Color.White,
        start = Offset(cx - phoneW * 0.18f, cy + phoneH * 0.34f),
        end = Offset(cx + phoneW * 0.18f, cy + phoneH * 0.34f),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )
    // Motion shockwaves on both sides
    for (side in listOf(-1f, 1f)) {
        val x1 = cx + side * (phoneW * 0.72f)
        val x2 = cx + side * (phoneW * 1.02f)
        drawNeonLine(
            color = Color(0xFFFFEA00),
            start = Offset(x1, cy - r * 0.44f),
            end = Offset(x1 + side * r * 0.14f, cy),
            coreWidth = 3.6f
        )
        drawNeonLine(
            color = Color(0xFFFFEA00),
            start = Offset(x1 + side * r * 0.14f, cy),
            end = Offset(x1, cy + r * 0.44f),
            coreWidth = 3.6f
        )
        drawCircle(
            color = Color(0xFFFF6D00),
            radius = 3.8f,
            center = Offset(x2, cy)
        )
    }
}

private fun DrawScope.drawSyncPhonesIcon(cx: Float, cy: Float, r: Float) {
    val phoneW = r * 0.64f
    val phoneH = r * 1.14f
    // Left neon cyan phone
    drawRoundRect(
        color = Color(0xFF00E5FF).copy(alpha = 0.35f),
        topLeft = Offset(cx - r * 0.94f, cy - phoneH / 2f),
        size = Size(phoneW, phoneH),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(width = 10f)
    )
    drawRoundRect(
        color = Color(0xFF00E5FF),
        topLeft = Offset(cx - r * 0.94f, cy - phoneH / 2f),
        size = Size(phoneW, phoneH),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(width = 4.2f)
    )
    // Right neon magenta phone
    drawRoundRect(
        color = Color(0xFFFF1E8E).copy(alpha = 0.35f),
        topLeft = Offset(cx + r * 0.30f, cy - phoneH / 2f),
        size = Size(phoneW, phoneH),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(width = 10f)
    )
    drawRoundRect(
        color = Color(0xFFFF1E8E),
        topLeft = Offset(cx + r * 0.30f, cy - phoneH / 2f),
        size = Size(phoneW, phoneH),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(width = 4.2f)
    )
    // Sync energy links
    drawNeonLine(
        color = Color(0xFF00F0FF),
        start = Offset(cx - r * 0.18f, cy - r * 0.18f),
        end = Offset(cx + r * 0.18f, cy - r * 0.18f),
        coreWidth = 3.8f
    )
    drawNeonLine(
        color = Color(0xFFFFEA00),
        start = Offset(cx - r * 0.18f, cy + r * 0.18f),
        end = Offset(cx + r * 0.18f, cy + r * 0.18f),
        coreWidth = 3.8f
    )
}

private fun DrawScope.drawSirenIcon(cx: Float, cy: Float, r: Float) {
    // Red/Blue glowing dome
    drawArc(
        brush = Brush.horizontalGradient(listOf(Color(0xFFFF1744), Color(0xFF2979FF))),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(cx - r * 0.72f, cy - r * 0.58f),
        size = Size(r * 1.44f, r * 1.38f)
    )
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(cx - r * 0.86f, cy + r * 0.10f),
        size = Size(r * 1.72f, r * 0.34f),
        cornerRadius = CornerRadius(5f, 5f)
    )
    // Radiant alarm beams
    for (deg in listOf(-135.0, -90.0, -45.0)) {
        val rad = deg * PI / 180.0
        val col = when {
            deg < -90.0 -> Color(0xFFFF1744)
            deg > -90.0 -> Color(0xFF2979FF)
            else -> Color.White
        }
        drawNeonLine(
            color = col,
            start = Offset(cx + cos(rad).toFloat() * r * 0.84f, cy + sin(rad).toFloat() * r * 0.84f),
            end = Offset(cx + cos(rad).toFloat() * r * 1.18f, cy + sin(rad).toFloat() * r * 1.18f),
            coreWidth = 4.2f
        )
    }
}

private fun DrawScope.drawOptionsGearIcon(cx: Float, cy: Float, r: Float) {
    val teeth = 8
    for (i in 0 until teeth) {
        val a = i * (2.0 * PI / teeth)
        drawNeonLine(
            color = Color(0xFFB388FF),
            start = Offset(cx + cos(a).toFloat() * r * 0.58f, cy + sin(a).toFloat() * r * 0.58f),
            end = Offset(cx + cos(a).toFloat() * r * 0.98f, cy + sin(a).toFloat() * r * 0.98f),
            coreWidth = 6.2f
        )
    }
    drawCircle(
        color = Color(0xFF0A0A14),
        radius = r * 0.68f,
        center = Offset(cx, cy)
    )
    drawCircle(
        color = Color(0xFF00F0FF).copy(alpha = 0.35f),
        radius = r * 0.68f,
        center = Offset(cx, cy),
        style = Stroke(width = 11f)
    )
    drawCircle(
        color = Color(0xFF00F0FF),
        radius = r * 0.68f,
        center = Offset(cx, cy),
        style = Stroke(width = 4.8f)
    )
    drawCircle(
        color = Color.White,
        radius = r * 0.24f,
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawPatternEditorIcon(cx: Float, cy: Float, r: Float) {
    // Luminous touch-pad outer frame
    drawRoundRect(
        color = Color(0xFF00FFA3).copy(alpha = 0.34f),
        topLeft = Offset(cx - r * 0.96f, cy - r * 0.84f),
        size = Size(r * 1.92f, r * 1.68f),
        cornerRadius = CornerRadius(12f, 12f),
        style = Stroke(width = 10f)
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF00FFA3), Color(0xFF00F0FF), Color(0xFFFF1E8E)),
            start = Offset(cx - r, cy - r),
            end = Offset(cx + r, cy + r)
        ),
        topLeft = Offset(cx - r * 0.96f, cy - r * 0.84f),
        size = Size(r * 1.92f, r * 1.68f),
        cornerRadius = CornerRadius(12f, 12f),
        style = Stroke(width = 4.2f)
    )

    // Custom recorded pulse waveform zigzag across pad
    val pts = listOf(
        Offset(cx - r * 0.68f, cy + r * 0.14f),
        Offset(cx - r * 0.38f, cy + r * 0.14f),
        Offset(cx - r * 0.18f, cy - r * 0.44f),
        Offset(cx + r * 0.06f, cy + r * 0.40f),
        Offset(cx + r * 0.32f, cy - r * 0.26f),
        Offset(cx + r * 0.50f, cy + r * 0.14f),
        Offset(cx + r * 0.70f, cy + r * 0.14f)
    )
    for (i in 0 until pts.lastIndex) {
        val segColor = if (i % 2 == 0) Color(0xFF00FFA3) else Color(0xFF00F0FF)
        drawNeonLine(
            color = segColor,
            start = pts[i],
            end = pts[i + 1],
            coreWidth = 3.8f
        )
    }

    // Glowing red REC indicator badge top-right
    val recCenter = Offset(cx + r * 0.58f, cy - r * 0.48f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFFF1E8E), Color.Transparent),
            center = recCenter,
            radius = r * 0.30f
        ),
        radius = r * 0.30f,
        center = recCenter
    )
}

private fun DrawScope.drawPresetsIcon(cx: Float, cy: Float, r: Float) {
    // 4 luminous preset tiles representing Police, Fire, Sunset, and Neon Pulse
    val cell = r * 0.78f
    val gap = r * 0.16f
    val halfSpan = cell + gap * 0.5f

    val tiles = listOf(
        Pair(Offset(cx - halfSpan, cy - halfSpan), listOf(Color(0xFFFF0026), Color(0xFF0055FF))), // Police
        Pair(Offset(cx + gap * 0.5f, cy - halfSpan), listOf(Color(0xFFFF3D00), Color(0xFFFFEA00))), // Fire
        Pair(Offset(cx - halfSpan, cy + gap * 0.5f), listOf(Color(0xFFFF0099), Color(0xFFFF9E00))), // Sunset
        Pair(Offset(cx + gap * 0.5f, cy + gap * 0.5f), listOf(Color(0xFF00F0FF), Color(0xFFA855F7))) // Neon Pulse
    )

    tiles.forEach { (topLeft, gradColors) ->
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = gradColors,
                start = topLeft,
                end = Offset(topLeft.x + cell, topLeft.y + cell)
            ),
            topLeft = topLeft,
            size = Size(cell, cell),
            cornerRadius = CornerRadius(10f, 10f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.42f),
            topLeft = topLeft,
            size = Size(cell, cell),
            cornerRadius = CornerRadius(10f, 10f),
            style = Stroke(width = 2.4f)
        )
    }

    // Center white spark badge tying all presets together
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFFF6B35).copy(alpha = 0.8f), Color.Transparent),
            center = Offset(cx, cy),
            radius = r * 0.36f
        ),
        radius = r * 0.36f,
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawSoundboardIcon(cx: Float, cy: Float, r: Float) {
    // 2x2 luminous DJ trigger pads with sound blast arcs above
    val padSize = r * 0.66f
    val gap = r * 0.16f
    val startX = cx - padSize - gap * 0.5f
    val startY = cy - padSize * 0.72f

    val pads = listOf(
        Pair(Offset(startX, startY), Color(0xFFFF5500)),
        Pair(Offset(cx + gap * 0.5f, startY), Color(0xFF2979FF)),
        Pair(Offset(startX, startY + padSize + gap), Color(0xFF00FFA3)),
        Pair(Offset(cx + gap * 0.5f, startY + padSize + gap), Color(0xFFFF1E8E))
    )

    pads.forEachIndexed { idx, (pos, col) ->
        drawRoundRect(
            color = col.copy(alpha = if (idx == 0) 0.92f else 0.75f),
            topLeft = pos,
            size = Size(padSize, padSize),
            cornerRadius = CornerRadius(8f, 8f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.55f),
            topLeft = pos,
            size = Size(padSize, padSize),
            cornerRadius = CornerRadius(8f, 8f),
            style = Stroke(width = 2.2f)
        )
        drawCircle(
            color = Color.White.copy(alpha = if (idx == 0) 0.95f else 0.55f),
            radius = padSize * 0.16f,
            center = Offset(pos.x + padSize * 0.5f, pos.y + padSize * 0.5f)
        )
    }

    // Soundwave blast lines bursting from the top edge
    val waveY = startY - r * 0.18f
    drawNeonLine(
        color = Color(0xFFFFEA00),
        start = Offset(cx - r * 0.36f, waveY),
        end = Offset(cx - r * 0.58f, waveY - r * 0.24f),
        coreWidth = 3.2f
    )
    drawNeonLine(
        color = Color(0xFFFFB800),
        start = Offset(cx, waveY - r * 0.04f),
        end = Offset(cx, waveY - r * 0.34f),
        coreWidth = 3.6f
    )
    drawNeonLine(
        color = Color(0xFF00F0FF),
        start = Offset(cx + r * 0.36f, waveY),
        end = Offset(cx + r * 0.58f, waveY - r * 0.24f),
        coreWidth = 3.2f
    )
}

private fun DrawScope.drawMicVisualizerIcon(cx: Float, cy: Float, r: Float) {
    // Glowing outer reactive hexagon ring
    val hexPath = Path()
    for (i in 0 until 6) {
        val angle = (i * 60f - 30f) * (PI / 180.0)
        val px = cx + (cos(angle) * r * 0.94f).toFloat()
        val py = cy + (sin(angle) * r * 0.94f).toFloat()
        if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
    }
    hexPath.close()
    drawPath(
        path = hexPath,
        color = Color(0xFF00F0FF).copy(alpha = 0.28f),
        style = Stroke(width = 7f, join = StrokeJoin.Round)
    )
    drawPath(
        path = hexPath,
        color = Color(0xFF00F0FF),
        style = Stroke(width = 2.6f, join = StrokeJoin.Round)
    )

    // Orbiting dynamic diamond accents
    val diamondOffsets = listOf(
        Pair(Offset(cx - r * 0.72f, cy - r * 0.56f), Color(0xFFFF1E8E)),
        Pair(Offset(cx + r * 0.74f, cy - r * 0.42f), Color(0xFF00FFA3)),
        Pair(Offset(cx + r * 0.66f, cy + r * 0.62f), Color(0xFFA855F7))
    )
    diamondOffsets.forEach { (pt, col) ->
        val dr = r * 0.17f
        val dPath = Path().apply {
            moveTo(pt.x, pt.y - dr)
            lineTo(pt.x + dr, pt.y)
            lineTo(pt.x, pt.y + dr)
            lineTo(pt.x - dr, pt.y)
            close()
        }
        drawPath(path = dPath, color = col.copy(alpha = 0.38f))
        drawPath(path = dPath, color = col, style = Stroke(width = 2f, join = StrokeJoin.Round))
    }

    // Center neon microphone capsule
    val micW = r * 0.44f
    val micH = r * 0.68f
    drawRoundRect(
        color = Color(0xFFFF1E8E).copy(alpha = 0.35f),
        topLeft = Offset(cx - micW * 0.5f, cy - micH * 0.65f),
        size = Size(micW, micH),
        cornerRadius = CornerRadius(micW * 0.5f, micW * 0.5f)
    )
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(cx - micW * 0.5f, cy - micH * 0.65f),
        size = Size(micW, micH),
        cornerRadius = CornerRadius(micW * 0.5f, micW * 0.5f),
        style = Stroke(width = 2.6f)
    )
    // Mic stand stem + base
    drawNeonLine(
        color = Color(0xFF00F0FF),
        start = Offset(cx, cy + micH * 0.42f),
        end = Offset(cx, cy + r * 0.62f),
        coreWidth = 2.6f
    )
    drawNeonLine(
        color = Color(0xFF00F0FF),
        start = Offset(cx - r * 0.26f, cy + r * 0.62f),
        end = Offset(cx + r * 0.26f, cy + r * 0.62f),
        coreWidth = 2.6f
    )
}




